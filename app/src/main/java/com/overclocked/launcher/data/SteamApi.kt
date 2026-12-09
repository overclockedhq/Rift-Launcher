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
 * Steam friends over Steam's OAuth endpoints (B47+).
 *
 * Signs in with [SteamAuth] (QR token login, no Web API key, no
 * SteamID64 to type). The access token travels as a query param, so
 * log lines here carry only the endpoint and status, never the URL.
 * A private friends list answers 401 like a dead token; the user's
 * own summary call tells the two apart.
 */
object SteamApi {
    private const val TAG = "SteamApi"
    private const val BASE = "https://api.steampowered.com"
    private val json = Json { ignoreUnknownKeys = true }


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

    /** What a friends fetch produced. Callers report these separately:
     * an expired session is not "no friends", and a private list is not
     * a dead session. */
    sealed interface SteamFriendsResult {
        /** Friends, sorted in-game first, then online, then away/busy,
         * then offline, alphabetical within each group. [selfName] is
         * the user's own persona name (null when it could not be read). */
        data class Ok(val friends: List<SteamFriend>, val selfName: String?) : SteamFriendsResult
        /** No Steam sign-in on this device: show the QR. */
        data object NotSignedIn : SteamFriendsResult
        /** Steam rejected the token and a refresh failed: sign in again. */
        data object SessionExpired : SteamFriendsResult
        /** The token works but the friends list is not readable. */
        data object ProfileNotPublic : SteamFriendsResult
        /** The request never reached Steam (offline / DNS / timeout). */
        data object NetworkError : SteamFriendsResult
        /** Some other HTTP status came back. */
        data class HttpError(val code: Int) : SteamFriendsResult
    }

    /** One HTTP result: a body, or the failure class (never the token). */
    private sealed interface GetResult {
        data class Ok(val body: String) : GetResult
        data object AuthFailed : GetResult
        data object NetworkError : GetResult
        data class HttpError(val code: Int) : GetResult
    }

    /** Steam's mobile client headers; the OAuth endpoints expect them. */
    private val OAUTH_HEADERS = mapOf(
        "User-Agent" to "okhttp/4.9.2",
        "Cookie" to "mobileClient=android; mobileClientVersion=777777 3.10.3",
    )

    private fun get(url: String, headers: Map<String, String> = OAUTH_HEADERS): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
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
            Log.w(TAG, "Steam OAuth request failed: ${e.javaClass.simpleName}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Raw user summaries for a batch of SteamID64s (at most 100 per call). */
    private fun getUserSummaries(accessToken: String, steamIds: List<String>): GetResult =
        get("$BASE/ISteamUserOAuth/GetUserSummaries/v1/?access_token=${encode(accessToken)}&steamids=${steamIds.joinToString(",")}")

    /** Parse players[] into SteamFriend rows keyed by steamid. The OAuth
     * endpoint returns players at the TOP level; response.players (the
     * Web API shape) is accepted too. */
    internal fun parsePlayers(body: String): Map<String, SteamFriend> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val players = root["players"]?.jsonArray
            ?: root["response"]?.jsonObject?.get("players")?.jsonArray
            ?: return emptyMap()
        players.mapNotNull { element ->
            val obj = element.jsonObject
            val steamId = obj["steamid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val gameId = obj["gameid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "0" }
            SteamFriend(
                steamId = steamId,
                name = obj["personaname"]?.jsonPrimitive?.contentOrNull ?: steamId,
                avatarUrl = obj["avatarmedium"]?.jsonPrimitive?.contentOrNull ?: "",
                personaState = obj["personastate"]?.jsonPrimitive?.intOrNull ?: 0,
                gameId = gameId,
                gameName = obj["gameextrainfo"]?.jsonPrimitive?.contentOrNull,
            )
        }.associateBy { it.steamId }
    }.getOrDefault(emptyMap())

    /** friendslist.friends[] (or a top-level friends[]) into SteamID64s. */
    internal fun parseFriendIds(body: String): List<String> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val array = root["friendslist"]?.jsonObject?.get("friends")?.jsonArray
            ?: root["friends"]?.jsonArray
            ?: return emptyList()
        array.mapNotNull { it.jsonObject["steamid"]?.jsonPrimitive?.contentOrNull }
    }.getOrDefault(emptyList())

    /** Sort rank: in-game first, then online, then away/busy/snooze/
     * looking-to-trade/looking-to-play, then offline. */
    private fun sortRank(friend: SteamFriend): Int = when {
        friend.isInGame -> 0
        friend.personaState == 1 -> 1
        friend.personaState != 0 -> 2
        else -> 3
    }

    /**
     * Fetch the signed-in user's friends with presence and current game
     * over Steam's OAuth endpoints (QR sign-in token, no Web API key).
     * A 401/403 on the friend list is ambiguous, so the user's own
     * summary decides: it working means the list is private
     * ([SteamFriendsResult.ProfileNotPublic]); it failing too means the
     * token is dead ([SteamFriendsResult.SessionExpired]).
     */
    suspend fun getFriendsWithToken(accessToken: String, steamId: String): SteamFriendsResult =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank() || steamId.isBlank()) return@withContext SteamFriendsResult.NotSignedIn
            val selfId = steamId.trim()
            val friendIds: List<String> = when (
                val list = get(
                    "$BASE/ISteamUserOAuth/GetFriendList/v1/?access_token=${encode(accessToken)}" +
                        "&steamid=${encode(selfId)}&origin=SteamMobile"
                )
            ) {
                is GetResult.Ok -> parseFriendIds(list.body)
                GetResult.AuthFailed -> {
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
            val allIds = (friendIds + selfId).distinct()
            val summaries = mutableMapOf<String, SteamFriend>()
            for (batch in allIds.chunked(100)) {
                when (val result = getUserSummaries(accessToken, batch)) {
                    is GetResult.Ok -> summaries.putAll(parsePlayers(result.body))
                    GetResult.AuthFailed -> return@withContext SteamFriendsResult.SessionExpired
                    GetResult.NetworkError -> return@withContext SteamFriendsResult.NetworkError
                    is GetResult.HttpError -> return@withContext SteamFriendsResult.HttpError(result.code)
                }
            }
            val selfName = summaries[selfId]?.name?.takeIf { it != selfId }
            val friends = friendIds.map { id ->
                summaries[id] ?: SteamFriend(id, id, "", 0, null, null)
            }.sortedWith(compareBy({ sortRank(it) }, { it.name.lowercase() }))
            SteamFriendsResult.Ok(friends, selfName)
        }

    /**
     * Friends for the stored sign-in, refreshing the access token once
     * when Steam rejects it. Returns NotSignedIn with no tokens.
     */
    suspend fun getFriendsForSignedInUser(context: Context): SteamFriendsResult {
        SteamAuth.init(context)
        val t = SteamAuth.tokens.value ?: return SteamFriendsResult.NotSignedIn
        val first = getFriendsWithToken(t.accessToken, t.steamId)
        if (first !is SteamFriendsResult.SessionExpired) return first
        val fresh = SteamAuth.refreshAccessToken(context) ?: return SteamFriendsResult.SessionExpired
        return getFriendsWithToken(fresh, t.steamId)
    }

    /** The user's own persona name, or null. */
    suspend fun getPersonaNameWithToken(accessToken: String, steamId: String): String? =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank() || steamId.isBlank()) return@withContext null
            when (val r = getUserSummaries(accessToken, listOf(steamId))) {
                is GetResult.Ok -> parsePlayers(r.body)[steamId]?.name?.takeIf { it != steamId }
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
