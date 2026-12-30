package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.overclocked.launcher.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Overclocked HQ account, Gamer Card sync, presence, and friends.
 *
 * Device-code linking matches Retroshelf: EncryptedSharedPreferences
 * for the token, a hashed ANDROID_ID device hash, and 401 handling
 * that clears the link. Every network call is failure-tolerant so a
 * missing backend, offline radio, or 5xx never crashes the launcher.
 */
object Ochq {
    private const val TAG = "Ochq"
    const val BASE_URL = "https://overclockedhq.com/api/rift"
    const val DEFAULT_INTERVAL_SEC = 5
    const val SYNC_THROTTLE_MS = 15L * 60L * 1000L
    const val PRESENCE_INTERVAL_MS = 5L * 60L * 1000L
    private const val AVATAR_MAX_DIM = 512
    private const val AVATAR_MAX_BYTES = 512 * 1024

    private const val TOKEN_PREFS = "ochq_tokens"
    private const val KEY_TOKEN = "access_token"
    private const val STATE_PREFS = "ochq_state"
    private const val KEY_USERNAME = "username"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_SYNC_CARD = "sync_gamer_card"
    private const val KEY_LAST_SYNC = "last_sync_ms"
    private const val KEY_NEEDS_RELINK = "needs_relink"
    private const val KEY_CARD_JSON = "card_json"
    private const val KEY_FRIENDS_JSON = "friends_json"
    private const val KEY_FINGERPRINT_FALLBACK = "fingerprint_fallback"
    private const val KEY_LAST_PRESENCE = "last_presence_ms"

    data class LinkState(
        val linked: Boolean = false,
        val username: String? = null,
        val deviceId: String? = null,
        val deviceName: String? = null,
        val syncGamerCard: Boolean = true,
        val lastSyncMs: Long = 0L,
        val needsRelink: Boolean = false,
        val syncing: Boolean = false,
        val lastError: String? = null,
    ) {
        fun linkedLabel(): String {
            if (!linked) return if (needsRelink) "Sign in again" else "Not signed in"
            val name = username?.takeIf { it.isNotBlank() } ?: return "Signed in"
            return "Signed in as $name"
        }
    }

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val verificationUriComplete: String,
        val expiresIn: Int,
        val interval: Int,
    )

    sealed interface TokenPoll {
        data class Success(
            val accessToken: String,
            val username: String,
            val deviceId: String,
        ) : TokenPoll
        data object Pending : TokenPoll
        data object SlowDown : TokenPoll
        data class Stopped(val message: String) : TokenPoll
    }

    data class NowPlaying(
        val title: String,
        val platform: String,
    )

    data class RecentGame(
        val title: String,
        val platform: String,
        val lastPlayedAt: String,
        val minutes: Int,
    )

    data class DeviceInfoLite(
        val id: String,
        val name: String,
        val lastSeenAt: String,
    )

    data class GamerCard(
        val username: String = "",
        val displayName: String = "",
        val motto: String = "",
        val avatarUrl: String? = null,
        val riftScore: Int = 0,
        val playtimeMinutes: Int = 0,
        val gamesPlayed: Int = 0,
        val raUsername: String? = null,
        val raPoints: Int = 0,
        val raHardcorePoints: Int = 0,
        val retroshelfMinutes: Int = 0,
        val recentGames: List<RecentGame> = emptyList(),
        val devices: List<DeviceInfoLite> = emptyList(),
        val online: Boolean = false,
        val nowPlaying: NowPlaying? = null,
        val updatedAt: String = "",
        val discriminator: String? = null,
        val handle: String? = null,
        val founder: Boolean = false,
        val lastSeenAt: String = "",
    ) {
        fun handleLabel(): String = handle?.takeIf { it.isNotBlank() }
            ?: discriminator?.takeIf { it.isNotBlank() }?.let { "$username#$it" }
            ?: username
    }

    data class FriendLite(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val discriminator: String? = null,
        val handle: String? = null,
    ) {
        fun handleLabel(): String = handle?.takeIf { it.isNotBlank() }
            ?: discriminator?.takeIf { it.isNotBlank() }?.let { "$username#$it" }
            ?: username
    }

    data class FriendsState(
        val friends: List<GamerCard> = emptyList(),
        val incoming: List<FriendLite> = emptyList(),
        val outgoing: List<FriendLite> = emptyList(),
        val loading: Boolean = false,
        val error: String? = null,
    )

    data class SearchUser(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val relationship: String,
        val discriminator: String? = null,
        val handle: String? = null,
    ) {
        fun handleLabel(): String = handle?.takeIf { it.isNotBlank() }
            ?: discriminator?.takeIf { it.isNotBlank() }?.let { "$username#$it" }
            ?: username
    }

    data class SocialPerson(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val discriminator: String? = null,
        val handle: String? = null,
        val online: Boolean = false,
        val nowPlaying: NowPlaying? = null,
        val lastSeenAt: String = "",
        val founder: Boolean = false,
        val riftScore: Int = 0,
        val playtimeMinutes: Int = 0,
        val gamesPlayed: Int = 0,
        val raPoints: Int = 0,
        val recentGames: List<RecentGame> = emptyList(),
    ) {
        fun handleLabel(): String = handle?.takeIf { it.isNotBlank() }
            ?: discriminator?.takeIf { it.isNotBlank() }?.let { "$username#$it" }
            ?: username
    }

    data class FeedEvent(
        val id: String,
        val type: String,
        val username: String,
        val handle: String?,
        val displayName: String,
        val avatarUrl: String?,
        val title: String,
        val platform: String,
        val text: String,
        val at: String,
        val likes: Int,
        val liked: Boolean,
        val minutes: Int = 0,
        val artworkUrl: String? = null,
    )

    data class SocialClip(
        val id: String,
        val username: String,
        val handle: String?,
        val title: String,
        val game: String,
        val url: String,
        val youtubeId: String?,
        val host: String,
        val at: String,
        val mine: Boolean,
    )

    data class MessageThread(
        val username: String,
        val handle: String?,
        val displayName: String,
        val avatarUrl: String?,
        val online: Boolean,
        val nowPlaying: NowPlaying?,
        val unread: Int,
        val lastText: String?,
        val lastAt: String?,
        val lastMine: Boolean,
    )

    data class SocialMessage(
        val id: String,
        val text: String,
        val at: String,
        val mine: Boolean,
    )

    data class SocialState(
        val me: SocialPerson? = null,
        val friends: List<SocialPerson> = emptyList(),
        val global: List<SocialPerson> = emptyList(),
        val feed: List<FeedEvent> = emptyList(),
        val clips: List<SocialClip> = emptyList(),
        val threads: List<MessageThread> = emptyList(),
        val storage: String = "",
        val loading: Boolean = false,
        val error: String? = null,
    ) {
        val unreadTotal: Int get() = threads.sumOf { it.unread }
        val onlineFriends: Int get() = friends.count { it.online }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val presenceMutex = Mutex()

    private val _state = MutableStateFlow(LinkState())
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _card = MutableStateFlow<GamerCard?>(null)
    val card: StateFlow<GamerCard?> = _card.asStateFlow()

    private val _friends = MutableStateFlow(FriendsState())
    val friends: StateFlow<FriendsState> = _friends.asStateFlow()

    private val _social = MutableStateFlow(SocialState())
    val social: StateFlow<SocialState> = _social.asStateFlow()

    @Volatile private var initialized = false
    @Volatile private var appContext: Context? = null
    @Volatile private var nowPlaying: NowPlaying? = null
    @Volatile private var lastPresenceSentMs: Long = 0L
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var heartbeatJob: Job? = null

    fun init(context: Context) {
        runCatching {
            val app = context.applicationContext
            appContext = app
            if (initialized) {
                publish(app)
                return
            }
            initialized = true
            publish(app)
            registerNetwork(app)
            if (isLinked(app) && statePrefs(app).getBoolean(KEY_SYNC_CARD, true)) {
                scope.launch { runCatching { sync(app, force = false) } }
            }
        }.onFailure {
            Log.w(TAG, "OCHQ init failed: ${it.message}")
        }
    }

    fun isLinked(context: Context? = appContext): Boolean {
        val ctx = context ?: return false
        return !loadToken(ctx).isNullOrBlank()
    }

    fun setSyncGamerCard(context: Context, enabled: Boolean) {
        statePrefs(context).edit().putBoolean(KEY_SYNC_CARD, enabled).apply()
        publish(context)
        if (enabled && isLinked(context)) scope.launch { sync(context.applicationContext, force = true) }
    }

    fun requestSync(context: Context) {
        scope.launch { sync(context.applicationContext, force = true) }
    }

    fun onForeground(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        startHeartbeat(app)
        if (!isLinked(app)) return
        scope.launch {
            if (statePrefs(app).getBoolean(KEY_SYNC_CARD, true)) {
                sync(app, force = false)
            }
            sendPresence(app, nowPlaying, force = false)
            refreshFriends(app)
        }
    }

    fun onBackground() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    fun onGameLaunched(context: Context, title: String, platform: String) {
        val app = context.applicationContext
        if (!initialized) init(app)
        nowPlaying = NowPlaying(title.ifBlank { "Game" }, platform.ifBlank { "Rift" })
        if (!isLinked(app)) return
        scope.launch { sendPresence(app, nowPlaying, force = true) }
    }

    fun onGameExited(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        nowPlaying = null
        if (!isLinked(app)) return
        scope.launch {
            sendPresence(app, null, force = true)
            if (statePrefs(app).getBoolean(KEY_SYNC_CARD, true)) {
                sync(app, force = true)
            }
        }
    }

    fun onProfileChanged(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        if (!isLinked(app) || !statePrefs(app).getBoolean(KEY_SYNC_CARD, true)) return
        scope.launch { sync(app, force = true) }
    }

    fun onAvatarChanged(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        if (!isLinked(app)) return
        scope.launch { uploadLocalAvatar(app) }
    }

    fun onAvatarCleared(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        if (!isLinked(app)) return
        scope.launch { deleteAvatar(app) }
    }

    suspend fun requestDeviceCode(context: Context): Result<DeviceCode> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val body = JSONObject()
            .put("device_name", deviceName(app))
            .put("device_hash", deviceHash(app))
        when (val result = request("POST", "/device/code", body, token = null, authenticated = false)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                    ?: return@withContext Result.failure(IllegalStateException("Could not read the Nexus response"))
                val deviceCode = json.optString("device_code")
                val userCode = json.optString("user_code")
                if (deviceCode.isBlank() || userCode.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Nexus did not return a sign-in code"))
                }
                Result.success(
                    DeviceCode(
                        deviceCode = deviceCode,
                        userCode = userCode,
                        verificationUri = json.optString("verification_uri").ifBlank { "https://overclockedhq.com/rift-link" },
                        verificationUriComplete = json.optString("verification_uri_complete")
                            .ifBlank { "https://overclockedhq.com/rift-link?code=$userCode" },
                        expiresIn = json.optInt("expires_in", 600),
                        interval = json.optInt("interval", DEFAULT_INTERVAL_SEC).coerceAtLeast(1),
                    )
                )
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus. Check the connection and try again"))
            HttpResult.Unauthorized -> Result.failure(IllegalStateException("Nexus rejected the sign-in request"))
        }
    }

    suspend fun pollDeviceToken(deviceCode: String): TokenPoll = withContext(Dispatchers.IO) {
        val body = JSONObject().put("device_code", deviceCode)
        when (val result = request("POST", "/device/token", body, token = null, authenticated = false)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                val token = json?.optString("access_token").orEmpty()
                if (token.isNotBlank()) {
                    TokenPoll.Success(
                        accessToken = token,
                        username = json?.optString("username").orEmpty(),
                        deviceId = json?.optString("device_id").orEmpty(),
                    )
                } else {
                    tokenError(machineCode(json, result.body))
                }
            }
            is HttpResult.HttpError -> tokenError(machineCode(parseObject(result.body), result.body).ifBlank { result.message })
            HttpResult.NetworkError -> TokenPoll.Pending
            HttpResult.Unauthorized -> TokenPoll.Stopped("Nexus rejected the sign-in request")
        }
    }

    suspend fun finishLink(context: Context, poll: TokenPoll.Success): Result<LinkState> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        storeToken(app, poll.accessToken)
        statePrefs(app).edit()
            .putString(KEY_USERNAME, poll.username.takeIf { it.isNotBlank() })
            .putString(KEY_DEVICE_ID, poll.deviceId.takeIf { it.isNotBlank() })
            .putString(KEY_DEVICE_NAME, deviceName(app))
            .putBoolean(KEY_NEEDS_RELINK, false)
            .putBoolean(KEY_SYNC_CARD, statePrefs(app).getBoolean(KEY_SYNC_CARD, true))
            .apply()
        publish(app)
        when (val me = request("GET", "/me", body = null, token = poll.accessToken, authenticated = true)) {
            is HttpResult.Ok -> parseCard(me.body)?.let { saveCard(app, it) }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                return@withContext Result.failure(IllegalStateException("Nexus rejected the sign-in. Sign in again"))
            }
            else -> Unit
        }
        if (statePrefs(app).getBoolean(KEY_SYNC_CARD, true)) {
            sync(app, force = true)
        }
        uploadLocalAvatar(app)
        refreshFriends(app)
        Result.success(_state.value)
    }

    suspend fun unlink(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app)
        if (!token.isNullOrBlank()) {
            request("POST", "/unlink", JSONObject(), token = token, authenticated = true)
        }
        clearLink(app, needsRelink = false)
    }

    suspend fun refreshFriends(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (!isLinked(app)) {
            _friends.value = FriendsState()
            return@withContext
        }
        _friends.value = _friends.value.copy(loading = true, error = null)
        val token = loadToken(app) ?: run {
            _friends.value = FriendsState()
            return@withContext
        }
        when (val result = request("GET", "/friends", body = null, token = token, authenticated = true)) {
            is HttpResult.Ok -> {
                val parsed = parseFriends(result.body)
                if (parsed != null) {
                    _friends.value = parsed.copy(loading = false, error = null)
                    statePrefs(app).edit().putString(KEY_FRIENDS_JSON, result.body).apply()
                } else {
                    _friends.value = _friends.value.copy(loading = false, error = "Could not read the friends list")
                }
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                _friends.value = FriendsState()
            }
            is HttpResult.HttpError -> {
                _friends.value = _friends.value.copy(loading = false, error = friendlyHttp(result))
            }
            HttpResult.NetworkError -> {
                _friends.value = _friends.value.copy(
                    loading = false,
                    error = "Could not reach Nexus. Showing the last friends list",
                )
            }
        }
    }

    suspend fun searchUsers(context: Context, query: String): Result<List<SearchUser>> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val raw = query.trim()
        val q = raw.substringBefore('#').trim()
        val wantDisc = raw.substringAfter('#', "").takeIf { it.length == 4 && it.all(Char::isDigit) }
        if (q.length < 2) return@withContext Result.success(emptyList())
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val encoded = URLEncoder.encode(q, "UTF-8")
        when (val result = request("GET", "/users/search?q=$encoded", body = null, token = token, authenticated = true)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                    ?: return@withContext Result.failure(IllegalStateException("Could not read search results"))
                val array = json.optJSONArray("users") ?: JSONArray()
                val users = buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val username = item.optString("username")
                        if (username.isBlank()) continue
                        add(
                            SearchUser(
                                username = username,
                                displayName = item.optString("display_name").ifBlank { username },
                                avatarUrl = item.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                                relationship = item.optString("relationship").ifBlank { "none" },
                                discriminator = item.optString("discriminator").takeIf { it.isNotBlank() && it != "null" },
                                handle = item.optString("handle").takeIf { it.isNotBlank() && it != "null" },
                            )
                        )
                    }
                }
                Result.success(
                    if (wantDisc == null) users
                    else users.filter { it.discriminator == null || it.discriminator == wantDisc },
                )
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    suspend fun sendFriendRequest(context: Context, username: String): Result<String> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val body = JSONObject().put("username", username.substringBefore('#').trim())
        when (val result = request("POST", "/friends/request", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                refreshFriends(app)
                Result.success(parseObject(result.body)?.optString("status").orEmpty().ifBlank { "outgoing" })
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    suspend fun respondFriend(context: Context, username: String, action: String): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val body = JSONObject().put("username", username).put("action", action)
        when (val result = request("POST", "/friends/respond", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                refreshFriends(app)
                Result.success(Unit)
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    suspend fun fetchCard(context: Context, username: String): Result<GamerCard> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val encoded = URLEncoder.encode(username, "UTF-8")
        when (val result = request("GET", "/card/$encoded", body = null, token = token, authenticated = true)) {
            is HttpResult.Ok -> {
                val card = parseCard(result.body)
                    ?: return@withContext Result.failure(IllegalStateException("Could not read that Gamer Card"))
                Result.success(card)
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> {
                val code = parseObject(result.body)?.optString("code").orEmpty()
                val message = when {
                    result.code == 403 || code == "not_friends" -> "You can only open a friend's Gamer Card"
                    else -> friendlyHttp(result)
                }
                Result.failure(IllegalStateException(message))
            }
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    suspend fun refreshSocial(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (!isLinked(app)) {
            _social.value = SocialState()
            return@withContext
        }
        _social.value = _social.value.copy(loading = true, error = null)
        val token = loadToken(app) ?: run {
            _social.value = SocialState()
            return@withContext
        }
        when (val result = request("GET", "/social", body = null, token = token, authenticated = true)) {
            is HttpResult.Ok -> {
                val parsed = parseSocial(result.body)
                if (parsed != null) {
                    _social.value = parsed.copy(loading = false, error = null)
                } else {
                    _social.value = _social.value.copy(loading = false, error = "Could not read Nexus social data")
                }
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                _social.value = SocialState()
            }
            is HttpResult.HttpError -> {
                _social.value = _social.value.copy(loading = false, error = friendlyHttp(result))
            }
            HttpResult.NetworkError -> {
                _social.value = _social.value.copy(loading = false, error = "Could not reach Nexus")
            }
        }
        refreshFriends(app)
    }

    suspend fun fetchDirectory(): Result<List<SocialPerson>> = withContext(Dispatchers.IO) {
        when (val result = request("GET", "/directory", body = null, token = null, authenticated = false)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                    ?: return@withContext Result.failure(IllegalStateException("Could not read the player directory"))
                val array = json.optJSONArray("profiles") ?: JSONArray()
                Result.success(buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        parsePerson(item)?.let { add(it) }
                    }
                })
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            HttpResult.Unauthorized -> Result.failure(IllegalStateException("Could not read the player directory"))
        }
    }

    suspend fun fetchMessages(context: Context, handleOrName: String): Result<Pair<SocialPerson?, List<SocialMessage>>> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
            val encoded = URLEncoder.encode(handleOrName, "UTF-8")
            when (val result = request("GET", "/social/messages?with=$encoded", body = null, token = token, authenticated = true)) {
                is HttpResult.Ok -> {
                    val json = parseObject(result.body)
                        ?: return@withContext Result.failure(IllegalStateException("Could not read that conversation"))
                    val with = json.optJSONObject("with")?.let { parsePerson(it) }
                    val array = json.optJSONArray("messages") ?: JSONArray()
                    val messages = buildList {
                        for (i in 0 until array.length()) {
                            val item = array.optJSONObject(i) ?: continue
                            add(
                                SocialMessage(
                                    id = item.optString("id"),
                                    text = item.optString("text"),
                                    at = item.optString("at"),
                                    mine = item.optBoolean("mine"),
                                )
                            )
                        }
                    }
                    Result.success(with to messages)
                }
                HttpResult.Unauthorized -> {
                    clearLink(app, needsRelink = true)
                    Result.failure(IllegalStateException("Sign in to Nexus again"))
                }
                is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
                HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            }
        }

    suspend fun sendMessage(context: Context, handleOrName: String, text: String): Result<SocialMessage> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
            val body = JSONObject().put("with", handleOrName).put("text", text)
            when (val result = request("POST", "/social/messages", body, token, authenticated = true)) {
                is HttpResult.Ok -> {
                    val msg = parseObject(result.body)?.optJSONObject("message")
                    refreshSocial(app)
                    Result.success(
                        SocialMessage(
                            id = msg?.optString("id").orEmpty(),
                            text = msg?.optString("text") ?: text,
                            at = msg?.optString("at").orEmpty(),
                            mine = true,
                        )
                    )
                }
                HttpResult.Unauthorized -> {
                    clearLink(app, needsRelink = true)
                    Result.failure(IllegalStateException("Sign in to Nexus again"))
                }
                is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
                HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            }
        }

    suspend fun deleteMessage(context: Context, handleOrName: String, id: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
            val body = JSONObject().put("action", "delete").put("with", handleOrName).put("id", id)
            when (val result = request("POST", "/social/messages", body, token, authenticated = true)) {
                is HttpResult.Ok -> Result.success(Unit)
                HttpResult.Unauthorized -> {
                    clearLink(app, needsRelink = true)
                    Result.failure(IllegalStateException("Sign in to Nexus again"))
                }
                is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
                HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            }
        }

    suspend fun likeFeedEvent(context: Context, eventId: String): Result<Pair<Int, Boolean>> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
            val body = JSONObject().put("event_id", eventId)
            when (val result = request("POST", "/social/like", body, token, authenticated = true)) {
                is HttpResult.Ok -> {
                    val json = parseObject(result.body)
                    val likes = json?.optInt("likes") ?: 0
                    val liked = json?.optBoolean("liked") ?: false
                    _social.value = _social.value.copy(
                        feed = _social.value.feed.map {
                            if (it.id == eventId) it.copy(likes = likes, liked = liked) else it
                        },
                    )
                    Result.success(likes to liked)
                }
                HttpResult.Unauthorized -> {
                    clearLink(app, needsRelink = true)
                    Result.failure(IllegalStateException("Sign in to Nexus again"))
                }
                is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
                HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            }
        }

    suspend fun shareClip(context: Context, title: String, game: String, url: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
            val body = JSONObject().put("title", title).put("game", game).put("url", url)
            when (val result = request("POST", "/social/clips", body, token, authenticated = true)) {
                is HttpResult.Ok -> {
                    refreshSocial(app)
                    Result.success(Unit)
                }
                HttpResult.Unauthorized -> {
                    clearLink(app, needsRelink = true)
                    Result.failure(IllegalStateException("Sign in to Nexus again"))
                }
                is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
                HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
            }
        }

    suspend fun deleteClip(context: Context, id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val body = JSONObject().put("action", "delete").put("id", id)
        when (val result = request("POST", "/social/clips", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                refreshSocial(app)
                Result.success(Unit)
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    suspend fun reportSocial(context: Context, kind: String, id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app) ?: return@withContext Result.failure(IllegalStateException("Sign in to Nexus first"))
        val body = JSONObject().put("kind", kind).put("id", id)
        when (val result = request("POST", "/social/report", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                if (kind == "clip") refreshSocial(app)
                Result.success(Unit)
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Sign in to Nexus again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(friendlyHttp(result)))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Nexus"))
        }
    }

    fun lastSyncedLabel(lastSyncMs: Long = _state.value.lastSyncMs): String {
        if (lastSyncMs <= 0L) return "Never"
        val ago = System.currentTimeMillis() - lastSyncMs
        val minutes = ago / 60_000L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            minutes < 60L * 24L -> "${minutes / 60L}h ago"
            else -> "${minutes / (60L * 24L)}d ago"
        }
    }

    fun deviceName(context: Context): String =
        DeviceInfo.snapshot(context.applicationContext).deviceName.ifBlank { "This handheld" }

    private suspend fun sync(context: Context, force: Boolean) {
        if (!isLinked(context)) return
        if (!force && !statePrefs(context).getBoolean(KEY_SYNC_CARD, true)) return
        val last = statePrefs(context).getLong(KEY_LAST_SYNC, 0L)
        if (!force && last > 0L && System.currentTimeMillis() - last < SYNC_THROTTLE_MS) return
        if (!isOnline(context) && !force) return
        syncMutex.withLock {
            if (!isLinked(context)) return
            _state.value = _state.value.copy(syncing = true, lastError = null)
            try {
                val token = loadToken(context) ?: return
                val payload = buildSyncBody(context)
                when (val result = request("POST", "/sync", payload, token, authenticated = true)) {
                    is HttpResult.Ok -> {
                        parseCard(result.body)?.let { saveCard(context, it) }
                        statePrefs(context).edit()
                            .putLong(KEY_LAST_SYNC, System.currentTimeMillis())
                            .apply()
                        publish(context)
                    }
                    HttpResult.Unauthorized -> clearLink(context, needsRelink = true)
                    is HttpResult.HttpError -> {
                        _state.value = _state.value.copy(lastError = friendlyHttp(result))
                    }
                    HttpResult.NetworkError -> {
                        _state.value = _state.value.copy(lastError = "Could not reach Nexus")
                    }
                }
            } finally {
                publish(context)
                _state.value = _state.value.copy(syncing = false)
            }
        }
    }

    private suspend fun buildSyncBody(context: Context): JSONObject {
        GamerCardStore.init(context)
        val profile = GamerCardStore.profile.value
        val stats = GamerCardStats.load(context)
        val displayName = GamerCardStore.resolvedDisplayName(
            profile = profile,
            launcherUserName = stats.launcherUserName,
            raUsername = stats.raUsername,
            context = context,
        )
        val recent = JSONArray()
        stats.recent.take(6).forEach { game ->
            recent.put(
                JSONObject()
                    .put("title", game.title)
                    .put("platform", game.platform)
                    .put("last_played_at", Instant.ofEpochMilli(game.lastPlayedEpochMs.coerceAtLeast(0L)).toString())
                    .put("minutes", game.totalMinutes.coerceAtLeast(0)),
            )
        }
        val device = JSONObject()
            .put("name", stats.deviceLabel.ifBlank { deviceName(context) })
            .put("rift_score", stats.riftScore)
            .put("playtime_minutes", stats.totalPlayMinutes)
            .put("games_played", stats.gamesPlayed)
            .put("ra_username", stats.raUsername ?: JSONObject.NULL)
            .put("ra_points", stats.raPoints ?: 0)
            .put("ra_hardcore_points", stats.raHardcorePoints)
            .put("retroshelf_linked", stats.retroshelfLinked)
            .put("retroshelf_minutes", if (stats.retroshelfLinked) stats.totalPlayMinutes else 0)
            .put("recent_games", recent)
        return JSONObject()
            .put("display_name", displayName)
            .put("motto", profile.motto)
            .put("device", device)
    }

    private suspend fun uploadLocalAvatar(context: Context) {
        val file = GamerCardStore.avatarFile(context)
        if (!file.isFile || file.length() <= 0L) return
        val bytes = compressAvatar(file) ?: return
        val token = loadToken(context) ?: return
        val body = JSONObject()
            .put("content_type", "image/jpeg")
            .put("data_base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
        when (val result = request("POST", "/avatar", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                val url = parseObject(result.body)?.optString("avatar_url")?.takeIf { it.isNotBlank() && it != "null" }
                val current = _card.value
                if (current != null) saveCard(context, current.copy(avatarUrl = url))
            }
            HttpResult.Unauthorized -> clearLink(context, needsRelink = true)
            else -> Unit
        }
    }

    private suspend fun deleteAvatar(context: Context) {
        val token = loadToken(context) ?: return
        when (val result = request("DELETE", "/avatar", body = null, token = token, authenticated = true)) {
            is HttpResult.Ok -> {
                val current = _card.value
                if (current != null) saveCard(context, current.copy(avatarUrl = null))
            }
            HttpResult.Unauthorized -> clearLink(context, needsRelink = true)
            else -> Unit
        }
    }

    private fun compressAvatar(file: File): ByteArray? = runCatching {
        val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        var bitmap = scaleDown(decoded, AVATAR_MAX_DIM)
        var quality = 90
        var bytes: ByteArray
        while (true) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            if (bytes.size <= AVATAR_MAX_BYTES || (quality <= 40 && maxOf(bitmap.width, bitmap.height) <= 256)) break
            if (quality > 40) {
                quality -= 10
            } else {
                val next = scaleDown(bitmap, (maxOf(bitmap.width, bitmap.height) * 3 / 4).coerceAtLeast(128))
                if (next !== bitmap && bitmap !== decoded) bitmap.recycle()
                bitmap = next
                quality = 80
            }
        }
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()
        bytes.takeIf { it.size <= AVATAR_MAX_BYTES }
    }.getOrNull()

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= maxDim) return src
        val scale = maxDim.toFloat() / longEdge.toFloat()
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private suspend fun sendPresence(context: Context, playing: NowPlaying?, force: Boolean) {
        if (!isLinked(context)) return
        presenceMutex.withLock {
            val now = System.currentTimeMillis()
            if (!force && lastPresenceSentMs > 0L && now - lastPresenceSentMs < PRESENCE_INTERVAL_MS) return
            val token = loadToken(context) ?: return
            val body = JSONObject()
            if (playing == null) {
                body.put("now_playing", JSONObject.NULL)
            } else {
                body.put(
                    "now_playing",
                    JSONObject().put("title", playing.title).put("platform", playing.platform),
                )
            }
            when (request("POST", "/presence", body, token, authenticated = true)) {
                is HttpResult.Ok -> {
                    lastPresenceSentMs = now
                    statePrefs(context).edit().putLong(KEY_LAST_PRESENCE, now).apply()
                }
                HttpResult.Unauthorized -> clearLink(context, needsRelink = true)
                else -> Unit
            }
        }
    }

    private fun startHeartbeat(context: Context) {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(PRESENCE_INTERVAL_MS)
                if (isLinked(context)) sendPresence(context, nowPlaying, force = false)
            }
        }
    }

    private fun publish(context: Context) {
        val prefs = statePrefs(context)
        val linked = isLinked(context)
        _state.value = LinkState(
            linked = linked,
            username = prefs.getString(KEY_USERNAME, null),
            deviceId = prefs.getString(KEY_DEVICE_ID, null),
            deviceName = prefs.getString(KEY_DEVICE_NAME, null) ?: deviceName(context),
            syncGamerCard = prefs.getBoolean(KEY_SYNC_CARD, true),
            lastSyncMs = prefs.getLong(KEY_LAST_SYNC, 0L),
            needsRelink = prefs.getBoolean(KEY_NEEDS_RELINK, false),
            syncing = _state.value.syncing,
            lastError = _state.value.lastError,
        )
        if (_card.value == null) {
            prefs.getString(KEY_CARD_JSON, null)?.let { parseCard(it) }?.let { _card.value = it }
        }
        if (_friends.value.friends.isEmpty() && _friends.value.incoming.isEmpty() && _friends.value.outgoing.isEmpty()) {
            prefs.getString(KEY_FRIENDS_JSON, null)?.let { parseFriends(it) }?.let { _friends.value = it }
        }
    }

    private fun saveCard(context: Context, card: GamerCard) {
        _card.value = card
        statePrefs(context).edit().putString(KEY_CARD_JSON, cardToJson(card).toString()).apply()
        if (card.username.isNotBlank()) {
            statePrefs(context).edit().putString(KEY_USERNAME, card.username).apply()
        }
        publish(context)
    }

    private fun clearLink(context: Context, needsRelink: Boolean) {
        tokenPrefs(context)?.edit()?.remove(KEY_TOKEN)?.apply()
        statePrefs(context).edit()
            .remove(KEY_USERNAME)
            .remove(KEY_DEVICE_ID)
            .remove(KEY_DEVICE_NAME)
            .remove(KEY_CARD_JSON)
            .remove(KEY_FRIENDS_JSON)
            .putBoolean(KEY_NEEDS_RELINK, needsRelink)
            .apply()
        _card.value = null
        _friends.value = FriendsState()
        _social.value = SocialState()
        nowPlaying = null
        publish(context)
        if (needsRelink) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Nexus sign-in expired. Sign in again in Settings.", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun accessToken(context: Context): String? = loadToken(context)

    private fun loadToken(context: Context): String? =
        tokenPrefs(context)?.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    private fun storeToken(context: Context, token: String) {
        tokenPrefs(context)?.edit()?.putString(KEY_TOKEN, token)?.apply()
    }

    private fun tokenPrefs(context: Context): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, TOKEN_PREFS, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.onFailure {
        Log.w(TAG, "encrypted OCHQ store unavailable: ${it.message}")
    }.getOrNull()

    private fun statePrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    private fun deviceHash(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        val sourceId = androidId.ifBlank {
            val prefs = statePrefs(context)
            prefs.getString(KEY_FINGERPRINT_FALLBACK, null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_FINGERPRINT_FALLBACK, it).apply()
            }
        }
        val source = sourceId + context.packageName
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { b -> "%02x".format(b) }
    }

    private fun tokenError(error: String): TokenPoll = when (error) {
        "authorization_pending" -> TokenPoll.Pending
        "slow_down" -> TokenPoll.SlowDown
        "access_denied" -> TokenPoll.Stopped("Sign-in declined. You can try again with a new code")
        "expired_token" -> TokenPoll.Stopped("This code expired. Request a new one")
        "invalid_grant" -> TokenPoll.Stopped("This code is no longer valid. Request a new one")
        else -> if (error.isBlank()) TokenPoll.Pending else TokenPoll.Stopped(error)
    }

    private fun machineCode(json: JSONObject?, raw: String): String {
        val fromJson = json?.optString("code").orEmpty().ifBlank { json?.optString("error").orEmpty() }
        if (fromJson.isNotBlank() && fromJson != "null") return fromJson
        return raw
    }

    private fun friendlyHttp(result: HttpResult.HttpError): String {
        val json = parseObject(result.body)
        val message = json?.optString("error")?.takeIf { it.isNotBlank() && it != "null" }
        return when (result.code) {
            404 -> "Nexus is not available yet. Try again later"
            in 500..599 -> "Nexus had a server error. Try again later"
            else -> message ?: "Nexus returned ${result.code}"
        }
    }

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data class HttpError(val code: Int, val body: String, val message: String) : HttpResult
        data object Unauthorized : HttpResult
        data object NetworkError : HttpResult
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        token: String?,
        authenticated: Boolean,
    ): HttpResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("$BASE_URL$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-Rift-Client-Version", "Rift/${BuildConfig.VERSION_NAME}")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                if (authenticated && !token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            when {
                code == 401 -> HttpResult.Unauthorized
                code in 200..299 -> HttpResult.Ok(text)
                else -> HttpResult.HttpError(
                    code,
                    text,
                    parseObject(text)?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Nexus returned $code",
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "OCHQ request failed: ${e.message}")
            HttpResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseObject(raw: String): JSONObject? =
        runCatching { JSONObject(raw) }.getOrNull()

    private fun parseCard(raw: String): GamerCard? {
        val json = parseObject(raw) ?: return null
        return parseCard(json)
    }

    private fun parseCard(json: JSONObject): GamerCard {
        val recent = json.optJSONArray("recent_games")
        val devices = json.optJSONArray("devices")
        val playing = json.optJSONObject("now_playing")
        return GamerCard(
            username = json.optString("username"),
            displayName = json.optString("display_name"),
            motto = json.optString("motto").takeIf { it != "null" }.orEmpty(),
            avatarUrl = json.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
            riftScore = json.optInt("rift_score"),
            playtimeMinutes = json.optInt("playtime_minutes"),
            gamesPlayed = json.optInt("games_played"),
            raUsername = json.optString("ra_username").takeIf { it.isNotBlank() && it != "null" },
            raPoints = json.optInt("ra_points"),
            raHardcorePoints = json.optInt("ra_hardcore_points"),
            retroshelfMinutes = json.optInt("retroshelf_minutes"),
            recentGames = buildList {
                if (recent != null) {
                    for (i in 0 until recent.length()) {
                        val item = recent.optJSONObject(i) ?: continue
                        val title = item.optString("title")
                        if (title.isBlank()) continue
                        add(
                            RecentGame(
                                title = title,
                                platform = item.optString("platform"),
                                lastPlayedAt = item.optString("last_played_at"),
                                minutes = item.optInt("minutes"),
                            )
                        )
                    }
                }
            },
            devices = buildList {
                if (devices != null) {
                    for (i in 0 until devices.length()) {
                        val item = devices.optJSONObject(i) ?: continue
                        add(
                            DeviceInfoLite(
                                id = item.optString("id"),
                                name = item.optString("name"),
                                lastSeenAt = item.optString("last_seen_at"),
                            )
                        )
                    }
                }
            },
            online = json.optBoolean("online"),
            nowPlaying = playing?.let {
                val title = it.optString("title")
                if (title.isBlank()) null else NowPlaying(title, it.optString("platform"))
            },
            updatedAt = json.optString("updated_at"),
            discriminator = json.optString("discriminator").takeIf { it.isNotBlank() && it != "null" },
            handle = json.optString("handle").takeIf { it.isNotBlank() && it != "null" },
            founder = json.optBoolean("founder"),
            lastSeenAt = json.optString("last_seen_at").takeIf { it != "null" }.orEmpty(),
        )
    }

    private fun parsePerson(json: JSONObject): SocialPerson? {
        val username = json.optString("username")
        if (username.isBlank()) return null
        val playing = json.optJSONObject("now_playing")
        val recent = json.optJSONArray("recent_games")
        return SocialPerson(
            username = username,
            displayName = json.optString("display_name").ifBlank { username },
            avatarUrl = json.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
            discriminator = json.optString("discriminator").takeIf { it.isNotBlank() && it != "null" },
            handle = json.optString("handle").takeIf { it.isNotBlank() && it != "null" },
            online = json.optBoolean("online"),
            nowPlaying = playing?.let {
                val title = it.optString("title")
                if (title.isBlank()) null else NowPlaying(title, it.optString("platform"))
            },
            lastSeenAt = json.optString("last_seen_at").takeIf { it != "null" }.orEmpty(),
            founder = json.optBoolean("founder"),
            riftScore = json.optInt("rift_score"),
            playtimeMinutes = json.optInt("playtime_minutes"),
            gamesPlayed = json.optInt("games_played"),
            raPoints = json.optInt("ra_points"),
            recentGames = buildList {
                if (recent != null) {
                    for (i in 0 until recent.length()) {
                        val item = recent.optJSONObject(i) ?: continue
                        val title = item.optString("title")
                        if (title.isBlank()) continue
                        add(
                            RecentGame(
                                title = title,
                                platform = item.optString("platform"),
                                lastPlayedAt = item.optString("last_played_at"),
                                minutes = item.optInt("minutes"),
                            )
                        )
                    }
                }
            },
        )
    }

    private fun parseSocial(raw: String): SocialState? {
        val json = parseObject(raw) ?: return null
        fun people(key: String): List<SocialPerson> {
            val array = json.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    parsePerson(item)?.let { add(it) }
                }
            }
        }
        val feedArray = json.optJSONArray("feed") ?: JSONArray()
        val clipsArray = json.optJSONArray("clips") ?: JSONArray()
        val threadsArray = json.optJSONArray("threads") ?: JSONArray()
        return SocialState(
            me = json.optJSONObject("me")?.let { parsePerson(it) },
            friends = people("friends"),
            global = people("global"),
            feed = buildList {
                for (i in 0 until feedArray.length()) {
                    val item = feedArray.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        FeedEvent(
                            id = id,
                            type = item.optString("type"),
                            username = item.optString("username"),
                            handle = item.optString("handle").takeIf { it.isNotBlank() && it != "null" },
                            displayName = item.optString("display_name").ifBlank { item.optString("username") },
                            avatarUrl = item.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                            title = item.optString("title"),
                            platform = item.optString("platform"),
                            text = item.optString("text"),
                            at = item.optString("at"),
                            likes = item.optInt("likes"),
                            liked = item.optBoolean("liked"),
                            minutes = item.optInt("minutes"),
                            artworkUrl = item.optString("artwork_url").takeIf { it.isNotBlank() && it != "null" },
                        )
                    )
                }
            },
            clips = buildList {
                for (i in 0 until clipsArray.length()) {
                    val item = clipsArray.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        SocialClip(
                            id = id,
                            username = item.optString("username"),
                            handle = item.optString("handle").takeIf { it.isNotBlank() && it != "null" },
                            title = item.optString("title"),
                            game = item.optString("game"),
                            url = item.optString("url"),
                            youtubeId = item.optString("youtube_id").takeIf { it.isNotBlank() && it != "null" },
                            host = item.optString("host"),
                            at = item.optString("at"),
                            mine = item.optBoolean("mine"),
                        )
                    )
                }
            },
            threads = buildList {
                for (i in 0 until threadsArray.length()) {
                    val item = threadsArray.optJSONObject(i) ?: continue
                    val username = item.optString("username")
                    if (username.isBlank()) continue
                    val last = item.optJSONObject("last")
                    val playing = item.optJSONObject("now_playing")
                    add(
                        MessageThread(
                            username = username,
                            handle = item.optString("handle").takeIf { it.isNotBlank() && it != "null" },
                            displayName = item.optString("display_name").ifBlank { username },
                            avatarUrl = item.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                            online = item.optBoolean("online"),
                            nowPlaying = playing?.let {
                                val title = it.optString("title")
                                if (title.isBlank()) null else NowPlaying(title, it.optString("platform"))
                            },
                            unread = item.optInt("unread"),
                            lastText = last?.optString("text")?.takeIf { it.isNotBlank() },
                            lastAt = last?.optString("at")?.takeIf { it.isNotBlank() },
                            lastMine = last?.optBoolean("mine") ?: false,
                        )
                    )
                }
            },
            storage = json.optString("storage"),
        )
    }

    private fun parseFriends(raw: String): FriendsState? {
        val json = parseObject(raw) ?: return null
        fun liteList(key: String): List<FriendLite> {
            val array = json.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val username = item.optString("username")
                    if (username.isBlank()) continue
                    add(
                        FriendLite(
                            username = username,
                            displayName = item.optString("display_name").ifBlank { username },
                            avatarUrl = item.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                            discriminator = item.optString("discriminator").takeIf { it.isNotBlank() && it != "null" },
                            handle = item.optString("handle").takeIf { it.isNotBlank() && it != "null" },
                        )
                    )
                }
            }
        }
        val friendsArray = json.optJSONArray("friends") ?: JSONArray()
        val friends = buildList {
            for (i in 0 until friendsArray.length()) {
                val item = friendsArray.optJSONObject(i) ?: continue
                add(parseCard(item))
            }
        }
        return FriendsState(
            friends = friends,
            incoming = liteList("incoming"),
            outgoing = liteList("outgoing"),
        )
    }

    private fun cardToJson(card: GamerCard): JSONObject {
        val recent = JSONArray()
        card.recentGames.forEach { game ->
            recent.put(
                JSONObject()
                    .put("title", game.title)
                    .put("platform", game.platform)
                    .put("last_played_at", game.lastPlayedAt)
                    .put("minutes", game.minutes),
            )
        }
        val devices = JSONArray()
        card.devices.forEach { device ->
            devices.put(
                JSONObject()
                    .put("id", device.id)
                    .put("name", device.name)
                    .put("last_seen_at", device.lastSeenAt),
            )
        }
        val json = JSONObject()
            .put("username", card.username)
            .put("display_name", card.displayName)
            .put("motto", card.motto)
            .put("avatar_url", card.avatarUrl ?: JSONObject.NULL)
            .put("rift_score", card.riftScore)
            .put("playtime_minutes", card.playtimeMinutes)
            .put("games_played", card.gamesPlayed)
            .put("ra_username", card.raUsername ?: JSONObject.NULL)
            .put("ra_points", card.raPoints)
            .put("ra_hardcore_points", card.raHardcorePoints)
            .put("retroshelf_minutes", card.retroshelfMinutes)
            .put("recent_games", recent)
            .put("devices", devices)
            .put("online", card.online)
            .put("updated_at", card.updatedAt)
            .put("discriminator", card.discriminator ?: JSONObject.NULL)
            .put("handle", card.handle ?: JSONObject.NULL)
            .put("founder", card.founder)
            .put("last_seen_at", card.lastSeenAt)
        if (card.nowPlaying == null) json.put("now_playing", JSONObject.NULL)
        else json.put(
            "now_playing",
            JSONObject().put("title", card.nowPlaying.title).put("platform", card.nowPlaying.platform),
        )
        return json
    }

    private fun isOnline(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    private fun registerNetwork(context: Context) {
        if (networkCallback != null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (isLinked(context) && statePrefs(context).getBoolean(KEY_SYNC_CARD, true)) {
                    scope.launch { sync(context, force = false) }
                }
            }
        }
        networkCallback = callback
        runCatching {
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                callback,
            )
        }
    }
}
