package com.overclocked.launcher.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Steam friends lookup (v0.4.3, token auth since v0.4.5/B48).
 *
 * Same shape as [SteamGridDb]: plain HttpURLConnection, connectTimeout
 * 15_000, readTimeout 30_000, `Json { ignoreUnknownKeys = true }`,
 * and sealed outcomes that distinguish an expired session from a
 * network failure from any other HTTP status.
 *
 * No Web API key anywhere: the caller passes the access token from
 * [SteamAuth] (Cocoon-style mobile login — QR approval hands the
 * app a login token), and the friends list + summaries come from
 * Steam's token-based endpoints (ISteamUserOAuth), which take
 * `?access_token=` instead of `?key=`. The token is NEVER logged —
 * log lines here carry only the endpoint name and the status code,
 * never the URL.
 *
 * The friends list here is the user's OWN list (the token proves
 * who they are), so it loads even when the profile/friends list
 * are not Public — the [SteamFriendsResult.ProfileNotPublic] case
 * only fires if Steam still 401s the list while summaries succeed.
 */
object SteamApi {
    private const val TAG = "SteamApi"
    private const val BASE = "https://api.steampowered.com"
    private val json = Json { ignoreUnknownKeys = true }

    /** Mobile-app headers for the OAuth calls (same as [SteamAuth]). */
    private val OAUTH_HEADERS = mapOf(
        "User-Agent" to "okhttp/4.9.2",
        "Cookie" to "mobileClient=android; mobileClientVersion=777777 3.10.3",
    )

    /** Avatar cache lifetime: reuse a cached avatar for up to 7 days. */
    private const val AVATAR_CACHE_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    /** One friend, as shown in the Steam tab. */
    data class SteamFriend(
        val steamId: String,
        val name: String,
        val avatarUrl: String,
        val personaState: Int,
        val gameId: String?,
        val gameName: String?,
    ) {
        /** Any state other than offline (0). */
        val isOnline: Boolean get() = personaState != 0

        /** True when Steam reports the friend in a game right now. */
        val isInGame: Boolean get() = gameId != null

        /** Human-readable presence: "Online" / "Away" / "Busy" / "Snooze" /
         * "Looking to trade" / "Looking to play" / "Offline". */
        val statusLabel: String
            get() = when (personaState) {
                1 -> "Online"
                2 -> "Busy"
                3 -> "Away"
                4 -> "Snooze"
                5 -> "Looking to trade"
                6 -> "Looking to play"
                else -> "Offline"
            }
    }

    /** What a friends fetch produced. Callers report these separately —
     * an expired session is not "no friends", and a private profile is
     * not an expired session. */
    sealed interface SteamFriendsResult {
        /** Friends, sorted in-game first, then online, then away/busy,
         * then offline, alphabetical within each group. [selfName] is
         * the user's own persona name (null when it could not be read). */
        data class Ok(val friends: List<SteamFriend>, val selfName: String?) : SteamFriendsResult
        /** No Steam session — show the QR sign-in instead of friends. */
        data object NotSignedIn : SteamFriendsResult
        /** Steam rejected the access token (401/403 on both the friend
         * list and the user's own summaries) — the session expired or
         * was revoked; sign in again (the caller refreshes once
         * first). */
        data object SessionExpired : SteamFriendsResult
        /** The token works but the friends list is not readable: the
         * friend list 401s while the user's own summaries succeed.
         * Set the profile and friends list to Public in Steam >
         * Privacy, then refresh. */
        data object ProfileNotPublic : SteamFriendsResult
        /** The request never reached Steam (offline / DNS / timeout). */
        data object NetworkError : SteamFriendsResult
        /** Some other HTTP status came back. */
        data class HttpError(val code: Int) : SteamFriendsResult
    }

    /** One HTTP result: a body, or the failure class (never the key). */
    private sealed interface GetResult {
        data class Ok(val body: String) : GetResult
        data object AuthFailed : GetResult
        data object NetworkError : GetResult
        data class HttpError(val code: Int) : GetResult
    }

    private fun get(url: String, headers: Map<String, String> = emptyMap()): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    GetResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                    // Never log the URL: the token travels in the query string.
                    Log.w(TAG, "Steam OAuth $code (auth rejected)")
                    GetResult.AuthFailed
                }
                else -> {
                    Log.w(TAG, "Steam OAuth $code")
                    GetResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Steam OAuth request failed: ${e.message}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Raw player summaries for a batch of SteamID64s (at most 100 per call). */
    private fun getUserSummaries(accessToken: String, steamIds: List<String>): GetResult =
        get(
            "$BASE/ISteamUserOAuth/GetUserSummaries/v1/?access_token=${encode(accessToken)}" +
                "&steamids=${steamIds.joinToString(",")}&origin=SteamMobile",
            OAUTH_HEADERS,
        )

    /** Parse player summaries into SteamFriend rows keyed by steamid.
     * The key-based GetPlayerSummaries wraps them in
     * `response.players`; the OAuth GetUserSummaries returns a
     * top-level `players` array (same as GetFriendList returning
     * top-level `friends`). Accept both — B48 only read the wrapped
     * shape, so every friend fell back to its raw id as the name. */
    private fun parsePlayers(body: String): Map<String, SteamFriend> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val players = root["response"]?.jsonObject?.get("players")?.jsonArray
            ?: root["players"]?.jsonArray
            ?: return emptyMap()
        players.mapNotNull { element ->
            val obj = element.jsonObject
            val steamId = obj["steamid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val gameId = obj["gameid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            SteamFriend(
                steamId = steamId,
                name = obj["personaname"]?.jsonPrimitive?.contentOrNull ?: steamId,
                avatarUrl = obj["avatarmedium"]?.jsonPrimitive?.contentOrNull ?: "",
                personaState = obj["personastate"]?.jsonPrimitive?.intOrNull ?: 0,
                gameId = gameId,
                // gameextrainfo is the display name; fall back to the raw
                // game id string only if Steam sent no name at all.
                gameName = obj["gameextrainfo"]?.jsonPrimitive?.contentOrNull,
            )
        }.associateBy { it.steamId }
    }.getOrDefault(emptyMap())

    /** Sort rank: in-game first, then online, then away/busy/snooze/
     * looking-to-trade/looking-to-play, then offline. */
    private fun sortRank(friend: SteamFriend): Int = when {
        friend.isInGame -> 0
        friend.personaState == 1 -> 1
        friend.personaState != 0 -> 2
        else -> 3
    }

    /**
     * Fetch the user's friends with presence and current game, using
     * the login token from [SteamAuth] — no API key.
     *
     * A 401/403 from GetFriendList is ambiguous on its own — Steam
     * answers a private friends list the same way it answers a dead
     * token — so on auth failure this also calls GetUserSummaries for
     * the user's own id: summaries succeeding means the token is fine
     * and the friends list is not readable ([ProfileNotPublic]);
     * summaries failing the same way means the session itself is dead
     * ([SessionExpired]). Summaries are fetched in batches of 100 ids.
     * A 404 from the summaries endpoint (shape drift) degrades to
     * placeholder rows instead of failing the whole load.
     */
    suspend fun getFriendsWithToken(accessToken: String, steamId: String): SteamFriendsResult =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank() || steamId.isBlank()) return@withContext SteamFriendsResult.NotSignedIn
            val selfId = steamId.trim()
            val friendIds: List<String> = when (
                val list = get(
                    "$BASE/ISteamUserOAuth/GetFriendList/v1/?access_token=${encode(accessToken)}" +
                        "&steamid=${encode(selfId)}&origin=SteamMobile",
                    OAUTH_HEADERS,
                )
            ) {
                is GetResult.Ok -> parseFriendIds(list.body)
                GetResult.AuthFailed -> {
                    // Private friends list, or dead token? The user's own
                    // summaries decide: they need only a valid token.
                    return@withContext when (val self = getUserSummaries(accessToken, listOf(selfId))) {
                        is GetResult.Ok -> SteamFriendsResult.ProfileNotPublic
                        GetResult.AuthFailed -> SteamFriendsResult.SessionExpired
                        GetResult.NetworkError -> SteamFriendsResult.NetworkError
                        is GetResult.HttpError -> SteamFriendsResult.HttpError(self.code)
                    }
                }
                GetResult.NetworkError -> return@withContext SteamFriendsResult.NetworkError
                is GetResult.HttpError -> return@withContext SteamFriendsResult.HttpError(list.code)
            }
            // Summaries for the friends plus the user (for selfName),
            // in batches of 100 ids per call.
            val allIds = (friendIds + selfId).distinct()
            val summaries = mutableMapOf<String, SteamFriend>()
            for (batch in allIds.chunked(100)) {
                when (val result = getUserSummaries(accessToken, batch)) {
                    is GetResult.Ok -> summaries.putAll(parsePlayers(result.body))
                    GetResult.AuthFailed -> return@withContext SteamFriendsResult.SessionExpired
                    GetResult.NetworkError -> return@withContext SteamFriendsResult.NetworkError
                    // 404 = the summaries endpoint moved: list the
                    // friends by id instead of failing the load.
                    is GetResult.HttpError -> if (result.code != 404) {
                        return@withContext SteamFriendsResult.HttpError(result.code)
                    }
                }
            }
            val selfName = summaries[selfId]?.name
            val friends = friendIds.map { id ->
                summaries[id] ?: SteamFriend(
                    steamId = id,
                    name = id,
                    avatarUrl = "",
                    personaState = 0,
                    gameId = null,
                    gameName = null,
                )
            }.sortedWith(
                compareBy({ sortRank(it) }, { it.name.lowercase() })
            )
            SteamFriendsResult.Ok(friends, selfName)
        }

    /** Friend ids from a GetFriendList body — the OAuth endpoint
     * returns a top-level `friends` array; the key-based one wrapped
     * it in `friendslist`. Accept both. */
    private fun parseFriendIds(body: String): List<String> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val array = root["friendslist"]?.jsonObject?.get("friends")?.jsonArray
            ?: root["friends"]?.jsonArray
            ?: return emptyList()
        array.mapNotNull { it.jsonObject["steamid"]?.jsonPrimitive?.contentOrNull }
    }.getOrDefault(emptyList())

    /**
     * The user's own persona name via GetUserSummaries (v0.4.5):
     * shown in Settings instead of the raw SteamID64. Null when the
     * token is missing or Steam can't be reached — callers treat that
     * as "unknown", never as an error.
     */
    suspend fun getPersonaNameWithToken(accessToken: String, steamId: String): String? =
        withContext(Dispatchers.IO) {
            val id = steamId.trim()
            if (accessToken.isBlank() || id.isEmpty()) return@withContext null
            when (val result = getUserSummaries(accessToken, listOf(id))) {
                is GetResult.Ok -> parsePlayers(result.body)[id]?.name
                else -> null
            }
        }

    /** Local cache file for one friend's avatar. */
    private fun avatarFile(context: Context, steamId: String): File {
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val safe = steamId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "$safe.jpg")
    }

    /**
     * Download a friend's avatar (avatarmedium) and return it as an
     * [ImageBitmap], cached under filesDir/avatars/<steamId>.jpg and
     * reused while it is under 7 days old. Null on any failure (blank
     * URL, download or decode failure) — the caller shows a letter
     * placeholder circle instead. No image-loading library is used:
     * plain HttpURLConnection + BitmapFactory.
     */
    suspend fun avatarBitmap(context: Context, url: String, steamId: String): ImageBitmap? =
        withContext(Dispatchers.IO) {
            if (url.isBlank() || steamId.isBlank()) return@withContext null
            val file = avatarFile(context, steamId)
            val fresh = file.exists() && file.length() > 0 &&
                (System.currentTimeMillis() - file.lastModified() < AVATAR_CACHE_MAX_AGE_MS)
            if (!fresh) {
                var connection: HttpURLConnection? = null
                val downloaded = try {
                    connection = URL(url).openConnection() as HttpURLConnection
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 30_000
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) false
                    else {
                        connection.inputStream.use { input ->
                            FileOutputStream(file).use { output -> input.copyTo(output) }
                        }
                        file.length() > 0
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Avatar download failed: ${e.message}")
                    false
                } finally {
                    connection?.disconnect()
                }
                if (!downloaded) {
                    runCatching { if (file.exists() && file.length() == 0L) file.delete() }
                    return@withContext null
                }
            }
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        }
}
