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

    /**
     * Friends-list cache: one successful fetch per SteamID, reused
     * for 60s, so reopening the Steam tab (or a recomposition) does
     * not fire GetFriendList + summaries at Steam on every open.
     * Manual Refresh bypasses it via [forceRefresh]. Only successful
     * loads are cached — errors and expired sessions always go back
     * to Steam, so a dead token is never hidden behind a stale list.
     */
    private const val FRIENDS_CACHE_MS = 60_000L

    private data class CachedFriends(
        val steamId: String,
        val result: SteamFriendsResult.Ok,
        val fetchedAtMs: Long,
    )

    @Volatile
    private var friendsCache: CachedFriends? = null

    /** Avatar cache lifetime: reuse a cached avatar for up to 7 days. */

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
     * placeholder rows instead of failing the whole load. Successful
     * loads are cached for 60s per SteamID; [forceRefresh] bypasses
     * the cache (manual Refresh).
     */
    suspend fun getFriendsWithToken(
        accessToken: String,
        steamId: String,
        forceRefresh: Boolean = false,
    ): SteamFriendsResult =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank() || steamId.isBlank()) return@withContext SteamFriendsResult.NotSignedIn
            val selfId = steamId.trim()
            if (!forceRefresh) {
                friendsCache?.takeIf {
                    it.steamId == selfId &&
                        System.currentTimeMillis() - it.fetchedAtMs < FRIENDS_CACHE_MS
                }?.let { return@withContext it.result }
            }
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
            SteamFriendsResult.Ok(friends, selfName).also {
                friendsCache = CachedFriends(selfId, it, System.currentTimeMillis())
            }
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

    /**
     * Unread-message sessions for the home-tier badge (hybrid chat
     * design): `IFriendMessagesService/GetActiveMessageSessions`
     * over HTTPS with the same access token as the friends calls.
     * Returns SteamID64 -> unread count, or null on any failure —
     * callers treat null as "no badges", never as an error. Whether
     * this endpoint accepts the OAuth access token (it is documented
     * with `key`, not `access_token`) is unproven until tested
     * on-device; a 401 here is silent by design.
     */
    suspend fun getActiveMessageSessions(accessToken: String): Map<String, Int>? =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) return@withContext null
            when (
                val result = get(
                    "$BASE/IFriendMessagesService/GetActiveMessageSessions/v1/?access_token=${encode(accessToken)}",
                    OAUTH_HEADERS,
                )
            ) {
                is GetResult.Ok -> parseMessageSessions(result.body)
                else -> null
            }
        }

    /** `message_sessions[]` -> SteamID64 -> unread count. The
     * session rows carry the friend's account id (low 32 bits of
     * the SteamID64); individual accounts are base 76561197960265728
     * plus the account id. Sessions with no unread messages are
     * dropped. Empty on any parse failure. */
    private fun parseMessageSessions(body: String): Map<String, Int> = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        val sessions = root["response"]?.jsonObject?.get("message_sessions")?.jsonArray
            ?: return emptyMap()
        sessions.mapNotNull { element ->
            val obj = element.jsonObject
            val accountId = obj["accountid_friend"]?.jsonPrimitive?.intOrNull
                ?: return@mapNotNull null
            val unread = obj["unread_message_count"]?.jsonPrimitive?.intOrNull ?: 0
            if (unread <= 0) return@mapNotNull null
            (76561197960265728L + accountId).toString() to unread
        }.toMap()
    }.getOrDefault(emptyMap())

    /**
     * Download a friend's avatar (avatarmedium) and return it as an
     * [ImageBitmap]. 0.5.0: cached in Rift Launcher/Steam as
     * avatar-<steamId>-<hash of the URL>.jpg. Steam puts the avatar's
     * own hash in its URL, so a changed avatar is a new file and an
     * unchanged one is never downloaded twice. Null on any failure;
     * the caller shows a letter placeholder circle instead.
     */
    suspend fun avatarBitmap(context: Context, url: String, steamId: String): ImageBitmap? =
        withContext(Dispatchers.IO) {
            if (url.isBlank() || steamId.isBlank()) return@withContext null
            val safe = steamId.replace(Regex("[^A-Za-z0-9._-]"), "_")
            RemoteImageCache.bitmap(
                context, url, 184, RiftStorage.Folder.STEAM,
                name = "avatar-$safe-${RiftStorage.hashName(url).take(10)}.jpg"
            )?.asImageBitmap()
        }
}
