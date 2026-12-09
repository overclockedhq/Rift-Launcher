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
 * Steam Web API friends lookup (v0.4.3).
 *
 * - Same shape as [SteamGridDb]: plain HttpURLConnection, connectTimeout
 *   15_000, readTimeout 30_000, `Json { ignoreUnknownKeys = true }`,
 *   and sealed outcomes that distinguish an auth rejection from a
 *   network failure from any other HTTP status.
 * - The API key is sent as a `?key=` query param (that is how the Steam
 *   Web API takes it), so it is NEVER logged — log lines here carry
 *   only the endpoint name and the status code, never the URL.
 * - If no key is set, callers must prompt for the key instead of
 *   calling this: [getFriends] returns [SteamFriendsResult.NoApiKey]
 *   immediately on a blank key (or a blank SteamID).
 *
 * What the user needs for this to work (Settings holds both values):
 * a Steam Web API key (free from steamcommunity.com/dev/apikey) and
 * their SteamID64, with their Steam profile AND friends list both set
 * to Public in Steam > Privacy. A private friends list answers the
 * friend-list call with 401, exactly like a bad key — [getFriends]
 * tells the two apart by also calling GetPlayerSummaries for the
 * user's own id (see below).
 */
object SteamApi {
    private const val TAG = "SteamApi"
    private const val BASE = "https://api.steampowered.com"
    private val json = Json { ignoreUnknownKeys = true }

    /** SteamID64 used by [testApiKey]: a known public id, so the call only judges the key. */
    private const val KEY_CHECK_STEAM_ID = "76561197960265728"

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
     * a rejected key is not "no friends", and a private profile is not
     * a bad key. */
    sealed interface SteamFriendsResult {
        /** Friends, sorted in-game first, then online, then away/busy,
         * then offline, alphabetical within each group. [selfName] is
         * the user's own persona name (null when it could not be read). */
        data class Ok(val friends: List<SteamFriend>, val selfName: String?) : SteamFriendsResult
        /** No API key (or no SteamID) is set — prompt in Settings. */
        data object NoApiKey : SteamFriendsResult
        /** Steam rejected the API key (401/403 on both the friend list
         * and the user's own summaries) — check the key in Settings. */
        data object InvalidKey : SteamFriendsResult
        /** The key works but the friends list is not public: the friend
         * list 401s while the user's own summaries succeed. Set the
         * profile and friends list to Public in Steam > Privacy. */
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

    private fun get(url: String): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    GetResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                    // Never log the URL: the key travels in the query string.
                    Log.w(TAG, "Steam Web API $code (auth rejected)")
                    GetResult.AuthFailed
                }
                else -> {
                    Log.w(TAG, "Steam Web API $code")
                    GetResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Steam Web API request failed: ${e.message}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Raw player summaries for a batch of SteamID64s (at most 100 per call). */
    private fun getPlayerSummaries(apiKey: String, steamIds: List<String>): GetResult =
        get("$BASE/ISteamUser/GetPlayerSummaries/v0002/?key=${encode(apiKey)}&steamids=${steamIds.joinToString(",")}")

    /** Parse response.players[] into SteamFriend rows keyed by steamid. */
    private fun parsePlayers(body: String): Map<String, SteamFriend> = runCatching {
        val players = json.parseToJsonElement(body)
            .jsonObject["response"]?.jsonObject?.get("players")?.jsonArray ?: return emptyMap()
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
     * Fetch the user's friends with presence and current game.
     *
     * A 401/403 from GetFriendList is ambiguous on its own — Steam
     * answers a private friends list the same way it answers a bad
     * key — so on auth failure this also calls GetPlayerSummaries for
     * the user's own id: summaries succeeding means the key is fine
     * and the profile/friends list is not public ([ProfileNotPublic]);
     * summaries failing the same way means the key itself is bad
     * ([InvalidKey]). Summaries are fetched in batches of 100 ids.
     */
    suspend fun getFriends(apiKey: String, steamId: String): SteamFriendsResult =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || steamId.isBlank()) return@withContext SteamFriendsResult.NoApiKey
            val selfId = steamId.trim()
            val friendIds: List<String> = when (
                val list = get(
                    "$BASE/ISteamUser/GetFriendList/v0001/?key=${encode(apiKey)}" +
                        "&steamid=${encode(selfId)}&relationship=friend"
                )
            ) {
                is GetResult.Ok -> runCatching {
                    json.parseToJsonElement(list.body)
                        .jsonObject["friendslist"]?.jsonObject?.get("friends")?.jsonArray
                        ?.mapNotNull { it.jsonObject["steamid"]?.jsonPrimitive?.contentOrNull }
                        ?: emptyList()
                }.getOrDefault(emptyList())
                GetResult.AuthFailed -> {
                    // Private friends list, or bad key? The user's own
                    // summaries decide: they need only a valid key.
                    return@withContext when (val self = getPlayerSummaries(apiKey, listOf(selfId))) {
                        is GetResult.Ok -> SteamFriendsResult.ProfileNotPublic
                        GetResult.AuthFailed -> SteamFriendsResult.InvalidKey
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
                when (val result = getPlayerSummaries(apiKey, batch)) {
                    is GetResult.Ok -> summaries.putAll(parsePlayers(result.body))
                    GetResult.AuthFailed -> return@withContext SteamFriendsResult.InvalidKey
                    GetResult.NetworkError -> return@withContext SteamFriendsResult.NetworkError
                    is GetResult.HttpError -> return@withContext SteamFriendsResult.HttpError(result.code)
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

    /**
     * Accept either a raw SteamID64 or a vanity/profile name and return
     * the SteamID64. A 17-digit numeric input is returned as-is; anything
     * else goes through ResolveVanityURL. Null on any failure (unknown
     * vanity name, bad key, network error).
     */
    suspend fun resolveVanity(apiKey: String, nameOrId: String): String? =
        withContext(Dispatchers.IO) {
            val input = nameOrId.trim()
            if (input.isEmpty() || apiKey.isBlank()) return@withContext null
            if (input.length == 17 && input.all(Char::isDigit)) return@withContext input
            when (
                val result = get(
                    "$BASE/ISteamUser/ResolveVanityURL/v0001/?key=${encode(apiKey)}" +
                        "&vanityurl=${encode(input)}"
                )
            ) {
                is GetResult.Ok -> runCatching {
                    val response = json.parseToJsonElement(result.body).jsonObject["response"]?.jsonObject
                    val success = response?.get("success")?.jsonPrimitive?.intOrNull
                    if (success == 1) response?.get("steamid")?.jsonPrimitive?.contentOrNull else null
                }.getOrNull()
                else -> null
            }
        }

    /**
     * Checks the key live against the Steam Web API with one cheap
     * GetPlayerSummaries call for a known public id. VALID means the
     * key works; INVALID means Steam rejected it (401/403 or any other
     * HTTP status — the key is wrong or has been revoked);
     * NETWORK_ERROR means the request never reached Steam, so the key
     * itself is unjudged. Never logs the key.
     */
    suspend fun testApiKey(apiKey: String): SteamGridDb.KeyCheck = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext SteamGridDb.KeyCheck.INVALID
        when (getPlayerSummaries(apiKey, listOf(KEY_CHECK_STEAM_ID))) {
            is GetResult.Ok -> SteamGridDb.KeyCheck.VALID
            GetResult.AuthFailed -> SteamGridDb.KeyCheck.INVALID
            GetResult.NetworkError -> SteamGridDb.KeyCheck.NETWORK_ERROR
            is GetResult.HttpError -> SteamGridDb.KeyCheck.INVALID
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
