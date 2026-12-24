package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.browser.customtabs.CustomTabsIntent
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Discord friends for the Rift social panel (v0.4.5/B51).
 *
 * =====================================================================
 * LITE PATH (this build) — pure Kotlin, NO native Social SDK
 * =====================================================================
 * Sign-in is plain OAuth2 + PKCE, and the friends list comes from
 * Discord's REST API. No NDK, no C++, no SDK download. Verified
 * against Discord's own docs 2026-12-07:
 *
 * - PKCE is mandatory for mobile deep links, and the token endpoint
 *   accepts auth method `none` (client_id + S256 code_verifier, NO
 *   client secret) for the authorization-code exchange. Refresh
 *   requests with `none` are accepted for applications configured
 *   as Public Clients. So the client secret NEVER ships in the app
 *   and no native GetToken() is needed. (The Dec 6 stub assumed the
 *   exchange required the secret — that is only true without PKCE.)
 * - GET /users/@me/relationships with scope `relationships.read`
 *   returns the friends list. That scope is part of the Social SDK
 *   terms — the portal app must have the Social SDK terms accepted
 *   (a checkbox, not a download) or the scope is refused.
 *
 * What lite does NOT have (the full SDK, coming next — Chris is
 * fetching the SDK files 2026-12-08):
 * - Live presence: the REST relationships response carries NO
 *   status/activity, so every friend shows as UNKNOWN until the
 *   native client reports real presence. Presence needs the
 *   gateway, which a third-party app must not drive with a user
 *   token.
 * - Rich Presence publishing ("Playing X") and voice lobbies /
 *   game invites — native SDK only.
 *
 * The native scaffold stays in place below ([DiscordNative] +
 * app/src/main/cpp/discord_jni.cpp): when the SDK lands, the link
 * flow switches to Client::Authorize/GetToken and the friends fetch
 * to GetRelationships(), while this REST path stays as the
 * fallback. Nothing here is thrown away.
 *
 * Security: the Discord client ID is public by design and is the
 * only Discord value stored in plain DataStore (key
 * "discord_client_id", via [LauncherRepository.discordClientIdFlow]).
 * Access/refresh tokens and the PKCE verifier/state live in
 * EncryptedSharedPreferences (AES256-GCM, Keystore-backed), with
 * an in-memory fallback for this process only — same pattern as
 * [SteamAuth]. The client SECRET must never be stored in the app.
 * No Discord value is ever logged.
 */
enum class DiscordStatus {
    ONLINE, IDLE, DND, OFFLINE,
    /** Lite path: the REST friends list carries no presence. */
    UNKNOWN;

    /** True when the friend is online in any form (Online /
     * Idle / Do Not Disturb — Streaming maps to ONLINE in
     * [parseSdkFriend]). OFFLINE and UNKNOWN sort after. */
    val isOnline: Boolean
        get() = this != OFFLINE && this != UNKNOWN

    /** Short label for the friends list ("Online", "Idle", ...). */
    val label: String
        get() = when (this) {
            ONLINE -> "Online"
            IDLE -> "Idle"
            DND -> "Do Not Disturb"
            OFFLINE -> "Offline"
            UNKNOWN -> "Unknown"
        }
}

/** One Discord friend, as shown in the Discord tab. */
data class DiscordFriend(
    val userId: String,
    val username: String,
    /** Full CDN avatar URL, or null (the UI draws a letter placeholder). */
    val avatarUrl: String?,
    val status: DiscordStatus,
    /** Game/app the friend is currently playing, or null. */
    val activityName: String?,
    /** Extra detail line for that activity, or null. */
    val activityDetails: String?,
)

/** The user's own Rich Presence, as shown at the top of the tab. */
data class DiscordActivity(
    val details: String,
    val state: String,
    val largeImageText: String?,
    /** Epoch ms the activity started, or null. */
    val startTimestampMs: Long?,
)

/**
 * One DM message in an open conversation (B59).
 * [recipientId] is the OTHER party in the DM (what the native side
 * reports as MessageHandle::RecipientId for both directions) — the
 * open thread keeps only messages whose recipientId is its friend.
 * [disclosure] is true when the SDK flags the message as its
 * first-message "visible on Discord" disclosure; the UI renders
 * those as a system note, not a chat bubble.
 */
data class DiscordMessage(
    val id: String,
    val authorId: String,
    val recipientId: String,
    val authorName: String,
    val content: String,
    /** Epoch ms the message was sent (MessageHandle::SentTimestamp). */
    val timestampMs: Long,
    val sentFromGame: Boolean,
    val isOwn: Boolean,
    val disclosure: Boolean,
)

/** Where the user stands in the Discord linking flow. */
sealed interface DiscordLinkState {
    /** No client ID stored — the Discord app does not exist yet. */
    data object NotConfigured : DiscordLinkState
    /** Client ID set, but the user has not linked their account yet. */
    data object NotLinked : DiscordLinkState
    /** Linked — [username]/[userId] are the linked Discord account. */
    data class Linked(val username: String, val userId: String) : DiscordLinkState
    data class Error(val message: String) : DiscordLinkState
}

/** What a friends refresh produced. */
sealed interface DiscordFriendsResult {
    data class Ok(val friends: List<DiscordFriend>) : DiscordFriendsResult
    data object NotLinked : DiscordFriendsResult
    data object NotConfigured : DiscordFriendsResult
    data object NetworkError : DiscordFriendsResult
    data class Error(val message: String) : DiscordFriendsResult
}

object DiscordSocial {
    private const val TAG = "DiscordSocial"

    /**
     * The Rift Discord app's Application ID (public by design — it
     * IS the client ID, not a secret). Baked in as the default
     * (v0.4.5/B54) so users just tap Link and approve, like Cocoon:
     * the Settings client-ID field is now only an override for
     * pointing Rift at a different Discord app. Created by Chris
     * in the Developer Portal Dec 8, 2026 (Social SDK enabled,
     * Public Client, redirect
     * discord-1579909283917734060:/authorize/callback).
     */
    const val DEFAULT_CLIENT_ID = "1579909283917734060"

    private const val API_BASE = "https://discord.com/api"
    private const val AUTHORIZE_URL = "https://discord.com/oauth2/authorize"
    private const val TOKEN_URL = "https://discord.com/api/oauth2/token"

    /**
     * REST scopes for the lite path. `identify` lets /users/@me
     * return the linked account; `relationships.read` lets
     * /users/@me/relationships return the friends list. These are
     * NOT the Social SDK scopes (`openid` +
     * `sdk.social_layer_presence`) — those belong to the native
     * client and are used when the full SDK lands.
     */
    private const val OAUTH_SCOPES = "identify relationships.read"

    /**
     * Static deep-link return. The client ID is entered in Settings
     * at runtime, so the manifest cannot filter on the
     * `discord-<clientId>:` scheme the SDK docs show — that scheme
     * only works when the ID is baked into the build. Any URI
     * registered in the portal's OAuth2 redirects is accepted for
     * the plain authorization-code flow, so the launcher uses its
     * own scheme. Register exactly this in the portal.
     */
    private const val REDIRECT_URI = "rift://discord-callback"

    /** On-device store for the LINKED account (not the client ID). */
    private const val PREFS_NAME = "rift_discord"
    private const val PREF_LINKED_USER_ID = "linked_user_id"
    private const val PREF_LINKED_USERNAME = "linked_username"
    /** True when the stored link came from the native SDK (its
     * tokens carry the SDK scopes, not the REST scopes) — the
     * friends fetch routes on this. */
    private const val PREF_LINKED_VIA_SDK = "linked_via_sdk"

    /**
     * V0 crash-fix test build (B56, Dec 8): native Social SDK path
     * RE-ENABLED. Root cause found from the B54/B55 tombstones: the
     * SDK's JNI_OnLoad never runs in Rift — we only ever load
     * libdiscord_social.so via System.loadLibrary, and
     * libdiscord_partner_sdk.so arrives via the linker (DT_NEEDED),
     * so the JVM never invokes its JNI_OnLoad and its internal JNI
     * class map stays null. ~1 s after Client creation the SDK's
     * WebSocketClient thread hits CHECK(s_classMap) and aborts
     * (SIGABRT, verified at tombstone PCs 0x3613b8/0x363a58 in both
     * B54 and B55). V0 fix: load "discord_partner_sdk" from Java
     * BEFORE "discord_social" in DiscordNative.nativeAvailable, so
     * the SDK's JNI_OnLoad runs and the class map is built.
     * If V0 does not take, V1 is calling the SDK's exported
     * JNI_OnLoad directly — a separate step, not improvised here.
     */
    private const val USE_NATIVE_SDK = true

    /** Encrypted store for tokens + the in-flight PKCE values. */
    private const val TOKEN_PREFS_NAME = "discord_tokens"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES_AT = "expires_at_ms"
    private const val KEY_VERIFIER = "pkce_verifier"
    private const val KEY_STATE = "oauth_state"
    /**
     * B61: the OAuth scopes the stored SDK session was granted
     * (space-separated, from the native GetToken / RefreshToken
     * callback — see discord_jni.cpp). A pre-B61 link carries
     * `openid sdk.social_layer_presence` only; messaging needs
     * `sdk.social_layer`, and a refresh token cannot gain new
     * scopes, so that session stays messaging-gated until the
     * user resets and re-links (see [isMessagingReady]).
     */
    private const val KEY_SDK_SCOPES = "sdk_scopes"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }

    private val _linkState = MutableStateFlow<DiscordLinkState>(DiscordLinkState.NotConfigured)
    val linkState: StateFlow<DiscordLinkState> = _linkState.asStateFlow()

    private val _friends = MutableStateFlow<List<DiscordFriend>>(emptyList())
    val friends: StateFlow<List<DiscordFriend>> = _friends.asStateFlow()

    private val _ownActivity = MutableStateFlow<DiscordActivity?>(null)
    val ownActivity: StateFlow<DiscordActivity?> = _ownActivity.asStateFlow()

    /**
     * B59: true while a friends refresh is running — set at refresh
     * start and cleared in a `finally` when it FINISHES, on every
     * path (success with an identical list, failure, SDK-skip).
     * The tab reads this instead of local loading state: the old
     * tab-side `LaunchedEffect(friends) { loading = false }` only
     * cleared when the list VALUE changed, so a refresh that
     * returned the identical list left the tab saying
     * "Refreshing…" forever.
     */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /**
     * B59: the open DM conversation, if any. Null = the friends
     * list is showing. Set by [openDm] (even for a lite-linked
     * account, so the tab can show the SDK-required card) and
     * cleared by [closeDm] / [resetDiscord].
     */
    private val _dmRecipient = MutableStateFlow<DiscordFriend?>(null)
    val dmRecipient: StateFlow<DiscordFriend?> = _dmRecipient.asStateFlow()

    /** Messages of the open DM, chronological (oldest first). */
    private val _dmMessages = MutableStateFlow<List<DiscordMessage>>(emptyList())
    val dmMessages: StateFlow<List<DiscordMessage>> = _dmMessages.asStateFlow()

    /** True while the open thread's history is loading. */
    private val _dmLoading = MutableStateFlow(false)
    val dmLoading: StateFlow<Boolean> = _dmLoading.asStateFlow()

    /** Last send/load failure to show in the thread, or null. */
    private val _dmError = MutableStateFlow<String?>(null)
    val dmError: StateFlow<String?> = _dmError.asStateFlow()

    /** True while a send is in flight (send button shows Sending…). */
    private val _dmSending = MutableStateFlow(false)
    val dmSending: StateFlow<Boolean> = _dmSending.asStateFlow()

    /**
     * One incoming Discord DM that arrived while no thread for its
     * sender is open — the Xbox-achievement-style toast in
     * MainActivity shows it while the social panel is hidden.
     * [receivedMs] is when Rift saw it (not the sent time), so the
     * UI can drop a stale event instead of popping a toast for a
     * message that arrived while the panel was open.
     */
    data class IncomingDmToast(
        val messageId: String,
        val friendId: String,
        val friendName: String,
        val preview: String,
        val timestampMs: Long,
        val receivedMs: Long,
    )

    private val _incomingDmToast = MutableStateFlow<IncomingDmToast?>(null)
    val incomingDmToast: StateFlow<IncomingDmToast?> = _incomingDmToast.asStateFlow()

    /** Message ids already raised as a toast (the native queue is
     * drained, so each id is normally seen once — this is the
     * belt-and-braces guard if the poll ever restarts). Capped so
     * a long session can't grow it without bound. */
    private val toastedMessageIds = mutableSetOf<String>()

    /** Dismisses the toast (tap-to-open and the auto-dismiss both
     * call this). */
    fun dismissIncomingDmToast() {
        _incomingDmToast.value = null
    }

    /** The friend behind [userId], if they are in the friends list. */
    fun friendById(userId: String): DiscordFriend? =
        _friends.value.firstOrNull { it.userId == userId }

    /**
     * Background poll for live incoming Discord DMs. It drains the
     * native SetMessageCreatedCallback queue (see
     * [DiscordNative.nativePollIncomingMessages]) every 2 s while
     * the SDK session is live — it used to run only while a DM
     * thread was open ([openDm] owned it), so a DM that arrived
     * while the social panel was hidden sat in the native queue
     * unseen. The poll routes by channel: a message for the open
     * thread goes to the thread ([appendDmMessage]); any other
     * incoming DM raises [_incomingDmToast] instead. Started by
     * [startIncomingPoll] wherever the session comes live
     * ([ensureDiscordReady], the link / restore outcome); stopped
     * by [resetDiscord].
     */
    private var incomingPollJob: kotlinx.coroutines.Job? = null

    /** True when the stored link came from the native SDK AND the
     * account is linked — the only state in which the SDK session
     * exists at all. Messaging needs more than this: a pre-B61
     * SDK session carries presence-only scopes (see
     * [isMessagingReady]); a lite link's REST tokens do not carry
     * any SDK scope. */
    val isSdkLinked: Boolean
        get() = linkedViaSdk && _linkState.value is DiscordLinkState.Linked

    /**
     * B61: true only when the stored SDK session was granted the
     * communication scopes (`sdk.social_layer`) — the only state
     * in which DM messaging works. The scope token is matched
     * exactly (split on spaces): `sdk.social_layer_presence`
     * does NOT count — it merely contains the shorter string as
     * a prefix. Pre-B61 SDK links (presence-only) and lite links
     * are false here; the tab shows a re-link card instead of a
     * send box that would fail with HTTP 400 / 50035.
     */
    val isMessagingReady: Boolean
        get() = isSdkLinked &&
            sdkScopes?.split(" ")?.contains("sdk.social_layer") == true

    /** Voice, lobbies, and activity invites use the same communication scopes as DMs. */
    val isCommsReady: Boolean
        get() = isMessagingReady

    /** The scopes the stored SDK session was granted, if any. */
    @Volatile
    private var sdkScopes: String? = null

    /** Client ID cached from DataStore by [init]; blank = not configured. */
    private var clientId: String = ""

    /** Application context, kept so [refreshFriends] can clear dead
     * tokens without a caller passing a Context. Set by [init]. */
    private var appContext: Context? = null

    @Volatile
    private var initialized = false

    /** True when the stored link came from the native SDK. */
    @Volatile
    private var linkedViaSdk = false

    /** The native client was created this process (nativeInit is
     * idempotent in JNI, but a nativeShutdown destroys it — after
     * an unlink the next link must re-init). */
    @Volatile
    private var nativeInitialized = false

    /** The SDK restore attempt runs once per process. */
    @Volatile
    private var sessionRestoreAttempted = false

    /** Poll loop for an in-flight SDK link / restore. */
    private var authPollJob: kotlinx.coroutines.Job? = null

    /** UsageStats foreground watcher for Rich Presence. */
    private var presenceWatcherJob: kotlinx.coroutines.Job? = null

    /** Access/refresh tokens for the linked account. */
    private data class DiscordTokens(
        val accessToken: String,
        val refreshToken: String,
        /** Epoch ms the access token expires (0 = unknown). */
        val expiresAtMs: Long,
    )

    /** In-memory copy, so linking still works in this process if
     * the encrypted store is ever unavailable. */
    @Volatile
    private var memoryTokens: DiscordTokens? = null

    private fun encryptedPrefs(context: Context): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, TOKEN_PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.onFailure {
        Log.w(TAG, "encrypted token store unavailable: ${it.message}")
    }.getOrNull()

    private fun loadTokens(context: Context): DiscordTokens? {
        memoryTokens?.let { return it }
        val prefs = encryptedPrefs(context) ?: return null
        val access = prefs.getString(KEY_ACCESS, null).orEmpty()
        val refresh = prefs.getString(KEY_REFRESH, null).orEmpty()
        if (access.isBlank() || refresh.isBlank()) return null
        return DiscordTokens(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMs = prefs.getLong(KEY_EXPIRES_AT, 0L),
        ).also { memoryTokens = it }
    }

    private fun saveTokens(context: Context, tokens: DiscordTokens) {
        memoryTokens = tokens
        runCatching {
            encryptedPrefs(context)?.edit()
                ?.putString(KEY_ACCESS, tokens.accessToken)
                ?.putString(KEY_REFRESH, tokens.refreshToken)
                ?.putLong(KEY_EXPIRES_AT, tokens.expiresAtMs)
                ?.apply()
        }.onFailure { Log.w(TAG, "could not save tokens: ${it.message}") }
    }

    private fun clearTokens(context: Context) {
        memoryTokens = null
        sdkScopes = null
        runCatching {
            encryptedPrefs(context)?.edit()
                ?.remove(KEY_ACCESS)
                ?.remove(KEY_REFRESH)
                ?.remove(KEY_EXPIRES_AT)
                ?.remove(KEY_VERIFIER)
                ?.remove(KEY_STATE)
                ?.remove(KEY_SDK_SCOPES)
                ?.apply()
        }.onFailure { Log.w(TAG, "could not clear tokens: ${it.message}") }
    }

    /** B61: persists the granted SDK scopes alongside the tokens
     * (only a non-blank value — a restore that reports none must
     * not wipe the stored set). */
    private fun saveSdkScopes(context: Context, scopes: String) {
        if (scopes.isBlank()) return
        sdkScopes = scopes
        runCatching {
            encryptedPrefs(context)?.edit()
                ?.putString(KEY_SDK_SCOPES, scopes)
                ?.apply()
        }.onFailure { Log.w(TAG, "could not save SDK scopes: ${it.message}") }
    }

    private fun loadSdkScopes(context: Context): String? {
        sdkScopes?.let { return it }
        val scopes = runCatching {
            encryptedPrefs(context)?.getString(KEY_SDK_SCOPES, null)
        }.getOrNull()
        sdkScopes = scopes
        return scopes
    }

    /**
     * Call once at app start (e.g. from MainActivity) with the
     * application context. Observes the stored Discord client ID and
     * drives [linkState]: blank ID -> NotConfigured; ID set but no
     * linked account stored -> NotLinked; linked account stored ->
     * Linked. Safe to call repeatedly — later calls are no-ops.
     * B55: init never touches native code — the native client starts
     * lazily via [ensureDiscordReady] (Discord tab shown / Link
     * tapped). Do not re-add native calls here.
     */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appCtx = context.applicationContext
        appContext = appCtx
        DiscordCalls.init(appCtx)
        val repository = LauncherRepository(appCtx)
        scope.launch {
            repository.discordClientIdFlow.collect { id ->
                // v0.4.5/B54: blank stored ID means "no override" —
                // the baked-in Rift app is the default, so the app
                // is always configured now. A stored ID overrides
                // the default (points Rift at a different app).
                clientId = id.trim().ifBlank { DEFAULT_CLIENT_ID }
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val linkedId = prefs.getString(PREF_LINKED_USER_ID, null)
                val linkedName = prefs.getString(PREF_LINKED_USERNAME, null)
                linkedViaSdk = prefs.getBoolean(PREF_LINKED_VIA_SDK, false)
                // B61: which scopes the stored SDK session carries
                // decides whether messaging is available (see
                // isMessagingReady) — a pre-B61 presence-only
                // session restores for friends/presence but stays
                // messaging-gated until the user re-links.
                loadSdkScopes(appCtx)
                _linkState.value = when {
                    clientId.isBlank() -> DiscordLinkState.NotConfigured
                    linkedId != null && linkedName != null ->
                        DiscordLinkState.Linked(linkedName, linkedId)
                    else -> DiscordLinkState.NotLinked
                }
                // B55: LAZY native init — this collect deliberately
                // does NOT call ensureNativeClient() or attempt the
                // SDK session restore. B54 did both here on every
                // launch (the baked-in app ID made clientId
                // non-blank immediately), so System.loadLibrary +
                // discordpp::Client creation ran on the startup
                // path and the launcher "freaked out" / the home
                // screen failed to load on the Odin. Native startup
                // now happens only from ensureDiscordReady(),
                // called when the user opens the Discord tab or
                // taps Link. Link state above is all startup does.
            }
        }
    }

    /** Creates the native client once per process (re-creates it
     * after an unlink destroyed it). Guarded: no-op without the .so.
     * B58: the native path is live again (USE_NATIVE_SDK on) now
     * that B56's V0 load-order fix lets the SDK's JNI_OnLoad run. */
    private fun ensureNativeClient() {
        if (!USE_NATIVE_SDK) return
        if (!DiscordNative.nativeAvailable || nativeInitialized) return
        nativeInitialized = runCatching { DiscordNative.nativeInit(clientId) }
            .onFailure { Log.w(TAG, "nativeInit failed: ${it.message}") }
            .getOrDefault(false)
    }

    /**
     * B55: user-triggered native startup for an EXISTING SDK-linked
     * session (session restore). Call from the Discord tab being
     * shown — it returns immediately, touching no native code,
     * unless the user is already SDK-linked. A fresh link is
     * started from [beginLink] instead. NEVER from [init] or any
     * startup path (see the B55 note in init). No-op without the
     * .so; safe to call repeatedly (guarded by [nativeInitialized]
     * and [sessionRestoreAttempted]).
     */
    fun ensureDiscordReady() {
        // B58: native path live again (USE_NATIVE_SDK on, V0 fix
        // in place) — restore an existing SDK-linked session here.
        if (!USE_NATIVE_SDK) return
        if (clientId.isBlank()) return
        // B55-strict (still true in B58): from here the native
        // client may start ONLY to restore an existing SDK-linked
        // session. A fresh link is started from beginLink; a
        // not-linked user opening the Discord tab must not touch
        // native code at all. (B54/B55 aborted here because the
        // SDK's JNI_OnLoad never ran; B56's V0 load-order fix
        // resolved that, but the lazy rule stays — no native code
        // on the startup path.)
        if (_linkState.value !is DiscordLinkState.Linked || !linkedViaSdk) return
        ensureNativeClient()
        if (!nativeInitialized) return
        // SDK session restore (was B54's init block): a previous
        // SDK link saved a refresh token — hand it to the native
        // client. Lite-linked accounts keep the REST path (their
        // tokens carry the REST scopes, not the SDK scopes) until
        // the user unlinks and re-links. B61: a restored pre-B61
        // session is presence-only — it restores fine for friends
        // and presence, but messaging stays gated (see
        // isMessagingReady) until the user resets and re-links
        // with the communication scopes.
        if (_linkState.value is DiscordLinkState.Linked && linkedViaSdk &&
            !sessionRestoreAttempted
        ) {
            sessionRestoreAttempted = true
            val ctx = appContext ?: return
            val refresh = loadTokens(ctx)?.refreshToken
            if (!refresh.isNullOrBlank()) {
                if (runCatching { DiscordNative.nativeRestoreSession(refresh) }
                        .getOrDefault(false)) {
                    startAuthPoll(isRestore = true)
                }
            }
            startPresenceWatcher()
            startIncomingPoll()
        }
    }

    /**
     * True only when a Discord client ID is stored. The ID comes from
     * DataStore key "discord_client_id" via
     * [LauncherRepository.discordClientIdFlow] (see [init]); before
     * [init] has run this is false. The client ID is public by design
     * — it is not a secret.
     *
     * v0.4.5/B54: with the app ID baked in as the default, this is
     * true once [init] has run — the override is blank for everyone.
     */
    fun isConfigured(): Boolean = clientId.isNotBlank()

    /** True when the native Social SDK library loaded (B54+) AND
     * the native path is enabled. B56: false while [USE_NATIVE_SDK]
     * is off — the short-circuit also means reading this never
     * loads the .so. The tab copy and the link flow switch on
     * this: SDK link + live presence when true, lite REST when
     * false. */
    val sdkAvailable: Boolean get() = USE_NATIVE_SDK && DiscordNative.nativeAvailable

    // -----------------------------------------------------------------
    // PKCE (RFC 7636) — the lite link flow
    // -----------------------------------------------------------------

    private fun randomBase64Url(bytes: Int): String {
        val buf = ByteArray(bytes)
        SecureRandom().nextBytes(buf)
        return Base64.encodeToString(
            buf, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
    }

    /** S256 code challenge for a verifier (base64url, no padding). */
    private fun codeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(
            digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
    }

    /**
     * Opens the Discord OAuth2 authorize page so the user can link
     * their Discord account. Returns false when the Discord app is
     * not configured yet (no client ID) — the caller should show
     * the setup steps instead. Returns true once the link flow
     * started.
     *
     * v0.4.5/B54: the native SDK is the link path when the .so
     * loaded. Client::Authorize opens the Discord app when it is
     * installed and the SDK's AuthenticationActivity takes the
     * discord-<appId>:/authorize/callback redirect. If the SDK
     * cannot start, Link shows an error instead of completing a
     * lite website sign-in, which has no presence or messaging.
     */
    fun beginLink(context: Context): Boolean {
        if (!isConfigured()) return false
        // Re-bind the SDK Activity in case this tap is the first
        // Discord use after a process start. Authorize needs it to
        // deep-link into the Discord app.
        (context as? android.app.Activity)?.let { activity ->
            runCatching {
                com.discord.socialsdk.DiscordSocialSdkInit.setEngineActivity(activity)
            }
        }
        if (!DiscordNative.nativeAvailable) {
            _linkState.value = DiscordLinkState.Error(
                "Discord Social SDK could not start. Reset Discord, then tap Link Discord again."
            )
            return false
        }
        return beginSdkLink(context)
    }

    /**
     * SDK link (B54): creates the native client if needed, starts
     * Client::Authorize, and polls the native auth state until the
     * chain (GetToken -> UpdateToken -> Connect) finishes. The
     * outcome lands in the link state via [startAuthPoll].
     */
    private fun beginSdkLink(context: Context): Boolean {
        ensureNativeClient()
        if (!nativeInitialized) {
            Log.w(TAG, "SDK link requested but the native client did not start")
            _linkState.value = DiscordLinkState.Error(
                "Discord Social SDK could not start. Reset Discord, then tap Link Discord again."
            )
            return false
        }
        val started = runCatching { DiscordNative.nativeBeginAuthorize() }
            .onFailure { Log.w(TAG, "nativeBeginAuthorize failed: ${it.message}") }
            .getOrDefault(false)
        if (!started) {
            _linkState.value = DiscordLinkState.Error(
                "Discord authorization could not start. Reset Discord, then tap Link Discord again."
            )
            return false
        }
        startAuthPoll(isRestore = false)
        return true
    }

    /**
     * Polls nativePollAuthState() every 500 ms until the SDK link /
     * restore finishes (or 5 minutes pass — the user may take a
     * while in the browser). On "linked": saves the fresh tokens to
     * the encrypted store, records the linked account, refreshes
     * the friends list via the SDK and starts the presence watcher.
     * On "error": if this was a session restore, the saved session
     * is dead — drop it so the tab offers linking again; if it was
     * a fresh link, surface the message.
     */
    private fun startAuthPoll(isRestore: Boolean) {
        authPollJob?.cancel()
        authPollJob = scope.launch {
            val deadline = System.currentTimeMillis() + 5 * 60 * 1_000L
            while (System.currentTimeMillis() < deadline) {
                val raw = runCatching { DiscordNative.nativePollAuthState() }.getOrNull()
                val obj = runCatching { raw?.let { json.parseToJsonElement(it).jsonObject } }.getOrNull()
                val state = obj?.get("state")?.jsonPrimitive?.content
                when (state) {
                    "linked" -> {
                        val ctx = appContext ?: return@launch
                        val access = obj["accessToken"]?.jsonPrimitive?.content.orEmpty()
                        val refresh = obj["refreshToken"]?.jsonPrimitive?.content.orEmpty()
                        val expiresIn = obj["expiresIn"]?.jsonPrimitive?.content
                            ?.toLongOrNull() ?: 0L
                        if (access.isNotBlank() && refresh.isNotBlank()) {
                            saveTokens(
                                ctx,
                                DiscordTokens(
                                    accessToken = access,
                                    refreshToken = refresh,
                                    expiresAtMs = if (expiresIn > 0) {
                                        System.currentTimeMillis() + expiresIn * 1_000
                                    } else 0L,
                                ),
                            )
                        }
                        // B61: the granted scopes ride the poll too —
                        // a fresh link now carries sdk.social_layer;
                        // a restored pre-B61 session reports its
                        // presence-only scopes (or none, and the
                        // stored set is kept). Messaging gates on
                        // these (see isMessagingReady).
                        val scopes = obj["scopes"]?.jsonPrimitive?.content.orEmpty()
                        if (scopes.isNotBlank()) saveSdkScopes(ctx, scopes)
                        val self = runCatching { DiscordNative.nativeGetCurrentUser() }
                            .getOrNull()
                            ?.let { rawUser ->
                                runCatching {
                                    json.parseToJsonElement(rawUser).jsonObject
                                }.getOrNull()
                            }
                        val userId = self?.get("id")?.jsonPrimitive?.content
                        val username = self?.get("username")?.jsonPrimitive?.content
                        if (userId.isNullOrBlank() || username.isNullOrBlank()) {
                            // Native now reports linked only after Ready,
                            // but keep polling if the profile is still empty.
                            kotlinx.coroutines.delay(500)
                            continue
                        }
                        recordLinked(ctx, username, userId, viaSdk = true)
                        startPresenceWatcher()
                        startIncomingPoll()
                        refreshFriends()
                        return@launch
                    }
                    "error" -> {
                        val message = obj["error"]?.jsonPrimitive?.content
                            ?: "Discord sign-in failed."
                        if (isRestore) {
                            // Saved session is dead — drop it quietly
                            // so the tab offers linking again.
                            val ctx = appContext
                            if (ctx != null) {
                                clearTokens(ctx)
                                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                    .edit()
                                    .remove(PREF_LINKED_USER_ID)
                                    .remove(PREF_LINKED_USERNAME)
                                    .remove(PREF_LINKED_VIA_SDK)
                                    .apply()
                            }
                            _friends.value = emptyList()
                            _linkState.value = DiscordLinkState.NotLinked
                        } else {
                            _linkState.value = DiscordLinkState.Error(message)
                        }
                        return@launch
                    }
                    "idle" -> return@launch // native client went away
                    else -> { /* waiting / exchanging / restoring — keep polling */ }
                }
                kotlinx.coroutines.delay(500)
            }
            // Timed out (user still in the browser, or the chain
            // stalled): leave the link state alone — the tab's Try
            // again re-starts the flow.
            Log.w(TAG, "Discord SDK link poll timed out")
        }
    }

    /**
     * Lite link (B51): opens the Discord OAuth2 authorize page in a
     * Custom Tab so the user can link their Discord account. Returns
     * false when the Discord app is not configured yet (no client
     * ID) — the caller should show the setup steps instead. Returns
     * true once the tab was launched.
     *
     * The redirect URI is the static `rift://discord-callback`
     * deep link (see [REDIRECT_URI]); it must be registered in the
     * Developer Portal OAuth2 tab. After approval Discord sends the
     * browser there with `?code=...&state=...`, MainActivity hands
     * the code to [onLinkCodeReceived], and the exchange below runs
     * with PKCE — no client secret anywhere.
     */
    private fun beginLiteLink(context: Context): Boolean {
        if (!isConfigured()) return false
        val verifier = randomBase64Url(64)
        val state = randomBase64Url(32)
        // Persist the one-time values: the app may be killed while
        // the user is in the browser. Cleared after the exchange.
        runCatching {
            encryptedPrefs(context.applicationContext)?.edit()
                ?.putString(KEY_VERIFIER, verifier)
                ?.putString(KEY_STATE, state)
                ?.apply()
        }
        val url = buildString {
            append(AUTHORIZE_URL)
            append("?client_id=").append(encode(clientId))
            append("&response_type=code")
            append("&scope=").append(encode(OAUTH_SCOPES))
            append("&redirect_uri=").append(encode(REDIRECT_URI))
            append("&code_challenge=").append(encode(codeChallenge(verifier)))
            append("&code_challenge_method=S256")
            append("&state=").append(encode(state))
        }
        return runCatching {
            CustomTabsIntent.Builder().build()
                .launchUrl(context, Uri.parse(url))
            true
        }.onFailure {
            // Custom Tabs unavailable — plain browser intent fallback.
            Log.w(TAG, "Custom Tabs failed, falling back to browser: ${it.message}")
            runCatching {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW, Uri.parse(url)
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.onFailure { e2 ->
                Log.w(TAG, "beginLink failed: ${e2.message}")
                false
            }.getOrDefault(false)
        }.getOrDefault(false)
    }

    /**
     * Called by MainActivity when the OAuth2 redirect returns with
     * an authorization code (`rift://discord-callback?code=...`).
     * Validates `state`, exchanges the code for tokens with the
     * stored PKCE verifier (auth method `none` — client_id only,
     * NO client secret), then fetches the linked account and the
     * friends list. The verifier/state are single-use and cleared
     * however the exchange ends.
     */
    fun onLinkCodeReceived(context: Context, code: String, state: String) {
        val appCtx = context.applicationContext
        val prefs = encryptedPrefs(appCtx)
        val storedState = prefs?.getString(KEY_STATE, null)
        val verifier = prefs?.getString(KEY_VERIFIER, null)
        // Single-use: clear before doing anything else.
        runCatching {
            prefs?.edit()?.remove(KEY_VERIFIER)?.remove(KEY_STATE)?.apply()
        }
        if (storedState.isNullOrBlank() || verifier.isNullOrBlank() || storedState != state) {
            Log.w(TAG, "Discord link callback rejected: state mismatch or missing verifier")
            _linkState.value = DiscordLinkState.Error(
                "That Discord sign-in didn't match. Try linking again."
            )
            return
        }
        scope.launch {
            val tokens = withContext(Dispatchers.IO) {
                exchangeCode(appCtx, code, verifier)
            }
            if (tokens == null) {
                _linkState.value = DiscordLinkState.Error(
                    "Couldn't finish linking Discord. Check the app setup and try again."
                )
                return@launch
            }
            saveTokens(appCtx, tokens)
            val self = withContext(Dispatchers.IO) { fetchSelf(appCtx) }
            if (self == null) {
                _linkState.value = DiscordLinkState.Error(
                    "Discord linked, but your profile didn't load. Try refreshing."
                )
                return@launch
            }
            recordLinked(appCtx, self.second, self.first)
            refreshFriends()
        }
    }

    /**
     * POSTs the authorization code to the token endpoint. Public
     * client + PKCE: `client_id` + `code_verifier`, no secret.
     * Never logs the request or response body.
     */
    private fun exchangeCode(
        context: Context,
        code: String,
        verifier: String,
    ): DiscordTokens? {
        val body = buildString {
            append("client_id=").append(encode(clientId))
            append("&grant_type=authorization_code")
            append("&code=").append(encode(code))
            append("&redirect_uri=").append(encode(REDIRECT_URI))
            append("&code_verifier=").append(encode(verifier))
        }
        return postToken(context, body)
    }

    /**
     * POSTs the stored refresh token for a fresh access token.
     * Public client: `client_id` + `refresh_token`, no secret.
     * Discord may rotate the refresh token; keep the new one when
     * it does.
     */
    private fun refreshAccessToken(context: Context): Boolean {
        val current = loadTokens(context) ?: return false
        val body = buildString {
            append("client_id=").append(encode(clientId))
            append("&grant_type=refresh_token")
            append("&refresh_token=").append(encode(current.refreshToken))
        }
        val fresh = postToken(context, body) ?: return false
        saveTokens(context, fresh)
        return true
    }

    /** Shared token-endpoint POST (exchange + refresh). */
    private fun postToken(context: Context, formBody: String): DiscordTokens? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(TOKEN_URL).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty(
                "Content-Type", "application/x-www-form-urlencoded"
            )
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(formBody) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "Discord token endpoint ${connection.responseCode}")
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = json.parseToJsonElement(body).jsonObject
            val access = obj["access_token"]?.jsonPrimitive?.content.orEmpty()
            val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
            if (access.isBlank() || refresh.isBlank()) return null
            val expiresIn = obj["expires_in"]?.jsonPrimitive?.content
                ?.toLongOrNull() ?: 0L
            DiscordTokens(
                accessToken = access,
                refreshToken = refresh,
                expiresAtMs = if (expiresIn > 0) {
                    System.currentTimeMillis() + expiresIn * 1_000
                } else 0L,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Discord token request failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    // -----------------------------------------------------------------
    // REST friends (lite path)
    // -----------------------------------------------------------------

    /** One HTTP result: a body, or the failure class (never a token). */
    private sealed interface ApiResult {
        data class Ok(val body: String) : ApiResult
        data object AuthFailed : ApiResult
        data object NetworkError : ApiResult
        data class HttpError(val code: Int) : ApiResult
    }

    /**
     * GETs a Discord REST path with the stored access token. On a
     * 401 the token is refreshed once (public-client refresh, no
     * secret) and the call retried once.
     */
    private fun apiGet(context: Context, path: String): ApiResult {
        val tokens = loadTokens(context) ?: return ApiResult.AuthFailed
        val first = getWithToken(path, tokens.accessToken)
        if (first !is ApiResult.AuthFailed) return first
        if (!refreshAccessToken(context)) return ApiResult.AuthFailed
        val fresh = loadTokens(context) ?: return ApiResult.AuthFailed
        return getWithToken(path, fresh.accessToken)
    }

    private fun getWithToken(path: String, accessToken: String): ApiResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("$API_BASE$path").openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            // Bearer token in a header — never in the URL, never logged.
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    ApiResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN ->
                    ApiResult.AuthFailed
                else -> {
                    Log.w(TAG, "Discord API $path $code")
                    ApiResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Discord API request failed: ${e.message}")
            ApiResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Reads a string field, treating a JSON null exactly like a
     * missing key. B58: `JsonObject["key"]?.jsonPrimitive?.content`
     * does NOT do this — when the key holds a JSON null the lookup
     * returns JsonNull (not Kotlin null), and JsonNull.content is
     * the literal string "null" (verified in
     * kotlinx-serialization-json 1.7.2: the static `content` field
     * is initialised to "null"). Discord returns `"nickname": null`
     * for almost every friend and `"global_name": null` for
     * accounts without one, so the old reads made the whole
     * friends list (and the LINKED AS header) show "null" as the
     * name. Blank strings are treated the same way.
     */
    private fun JsonObject.optString(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return el.jsonPrimitive.content.takeIf { it.isNotBlank() }
    }

    /** GET /users/@me -> (user id, display name), or null. */
    private fun fetchSelf(context: Context): Pair<String, String>? {
        val result = apiGet(context, "/users/@me")
        if (result !is ApiResult.Ok) return null
        return runCatching {
            val obj = json.parseToJsonElement(result.body).jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: return null
            val name = obj.optString("global_name")
                ?: obj.optString("username")
                ?: return null
            id to name
        }.getOrNull()
    }

    /**
     * GET /users/@me/relationships -> friends (type 1 only).
     * The response carries NO presence: every friend is UNKNOWN
     * until the full SDK reports real status. Sorted by name so
     * the list is stable between refreshes. [FriendsFetch.Failed]
     * covers network/HTTP failures (state untouched — a blip must
     * never unlink the user); only [FriendsFetch.AuthFailed] means
     * the session is dead.
     */
    private sealed interface FriendsFetch {
        data class Ok(val friends: List<DiscordFriend>) : FriendsFetch
        data object AuthFailed : FriendsFetch
        data object Failed : FriendsFetch
    }

    /**
     * B61: online first (alphabetical within), then offline /
     * unknown (alphabetical within). The lite path's friends are
     * all UNKNOWN, so it stays plain alphabetical there — no
     * presence is invented. `sortedWith` is stable and rows are
     * keyed by userId, so the order holds across refreshes and
     * the first-row focus follows the new order (first row =
     * first online friend).
     */
    private fun sortFriends(friends: List<DiscordFriend>): List<DiscordFriend> =
        friends.sortedWith(
            compareByDescending<DiscordFriend> { it.status.isOnline }
                .thenBy { it.username.lowercase() }
        )

    private fun fetchRelationships(context: Context): FriendsFetch {
        val result = apiGet(context, "/users/@me/relationships")
        if (result is ApiResult.AuthFailed) return FriendsFetch.AuthFailed
        if (result !is ApiResult.Ok) return FriendsFetch.Failed
        return runCatching {
            val friends = json.parseToJsonElement(result.body).jsonArray.mapNotNull { element ->
                val rel = element.jsonObject
                if (rel["type"]?.jsonPrimitive?.content != "1") return@mapNotNull null
                val user = rel["user"]?.jsonObject ?: return@mapNotNull null
                val id = user["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val username = rel.optString("nickname")
                    ?: user.optString("global_name")
                    ?: user.optString("username")
                    ?: return@mapNotNull null
                val avatarHash = user.optString("avatar")
                val avatarUrl = when {
                    avatarHash.isNullOrBlank() -> null
                    avatarHash.startsWith("a_") ->
                        "https://cdn.discordapp.com/avatars/$id/$avatarHash.gif"
                    else -> "https://cdn.discordapp.com/avatars/$id/$avatarHash.png"
                }
                DiscordFriend(
                    userId = id,
                    username = username,
                    avatarUrl = avatarUrl,
                    status = DiscordStatus.UNKNOWN,
                    activityName = null,
                    activityDetails = null,
                )
            }.let { sortFriends(it) }
            FriendsFetch.Ok(friends)
        }.getOrDefault(FriendsFetch.Failed)
    }

    /**
     * Re-fetches the friends list. No-op when not linked. A dead
     * session (refresh failed) clears the tokens and drops back to
     * NotLinked so the tab shows the Link card again. A failed link
     * attempt leaves Error state; the tab's Try again routes here,
     * which returns the user to the Link card.
     *
     * v0.4.5/B54: SDK-linked accounts fetch via the native client
     * (live status + activity); lite-linked accounts keep the REST
     * fetch below. An SDK fetch that finds the client not Ready
     * yet keeps the old list — the client reconnects on its own.
     */
    fun refreshFriends() {
        val state = _linkState.value
        if (state is DiscordLinkState.Error) {
            _linkState.value =
                if (clientId.isBlank()) DiscordLinkState.NotConfigured
                else DiscordLinkState.NotLinked
            return
        }
        if (state !is DiscordLinkState.Linked) return
        // B59: a refresh already running stays running — a second
        // tap must not start a second fetch that clears the flag
        // while the first is still going.
        if (_refreshing.value) return
        val ctx = appContext ?: return
        scope.launch {
            // B59: cleared in `finally`, so the spinner clears on
            // EVERY path — success with an identical list (the old
            // bug: nothing changed, so the tab's LaunchedEffect
            // never re-ran), failure, and the SDK-not-ready skip.
            _refreshing.value = true
            try {
                // B56: the SDK branch only runs while USE_NATIVE_SDK
                // is on. With the native path gated off, even an
                // account linked via the SDK (none could complete a
                // link before the abort, but the stored flag could
                // exist) falls through to the REST fetch below — its
                // SDK-scoped tokens will auth-fail there and the
                // session is dropped, offering a fresh lite link.
                // (B55 kept the old list for such an account instead
                // of falling through; that only made sense while the
                // SDK could still start.)
                if (linkedViaSdk && USE_NATIVE_SDK) {
                    if (nativeInitialized) refreshFriendsSdk()
                    else Log.w(TAG, "SDK-linked but native client not started; keeping previous list")
                    return@launch
                }
                when (val fetch = withContext(Dispatchers.IO) { fetchRelationships(ctx) }) {
                    is FriendsFetch.Ok -> _friends.value = fetch.friends
                    // Auth is dead (refresh already retried once inside
                    // apiGet): drop the session, offer linking again.
                    FriendsFetch.AuthFailed -> {
                        clearTokens(ctx)
                        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .remove(PREF_LINKED_USER_ID)
                            .remove(PREF_LINKED_USERNAME)
                            .apply()
                        _friends.value = emptyList()
                        _linkState.value = DiscordLinkState.NotLinked
                    }
                    // Network/HTTP/parse failure: keep the old list and
                    // the Linked state — a blip must never unlink.
                    FriendsFetch.Failed -> {
                        Log.w(TAG, "friends refresh failed; keeping previous list")
                    }
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    /**
     * SDK friends fetch (B54): GetRelationships() via the native
     * client. Runs on the DiscordSocial scope (Default dispatcher);
     * the JNI call itself is a fast local read.
     */
    private fun refreshFriendsSdk() {
        if (!runCatching { DiscordNative.nativeIsReady() }.getOrDefault(false)) {
            Log.w(TAG, "SDK friends refresh skipped: client not Ready yet")
            return
        }
        val lines = runCatching { DiscordNative.nativeGetRelationships() }.getOrNull()
            ?: return
        _friends.value = sortFriends(lines.mapNotNull { parseSdkFriend(it) })
    }

    /** Parses one nativeGetRelationships JSON line. The native side
     * emits status as the SDK's EnumToString(StatusType): "Online",
     * "Idle", "Dnd", "Offline", "Invisible", "Streaming", "Blocked",
     * "Unknown". */
    private fun parseSdkFriend(raw: String): DiscordFriend? = runCatching {
        val obj = json.parseToJsonElement(raw).jsonObject
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val username = obj["username"]?.jsonPrimitive?.content ?: return null
        val avatar = obj["avatar"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val status = when (obj["status"]?.jsonPrimitive?.content) {
            "Online", "Streaming" -> DiscordStatus.ONLINE
            "Idle" -> DiscordStatus.IDLE
            "Dnd" -> DiscordStatus.DND
            "Offline", "Invisible", "Blocked" -> DiscordStatus.OFFLINE
            else -> DiscordStatus.UNKNOWN
        }
        val activity = obj["activity"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val details = obj["activityDetails"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        DiscordFriend(id, username, avatar, status, activity, details)
    }.getOrNull()

    // -----------------------------------------------------------------
    // DM messaging (B59) — native Social SDK only, no REST: Discord's
    // DM REST API needs a bot/user token, which must never ship in
    // the app. SDK surface (discordpp.h, Chat section):
    // - SendUserMessage(recipientId, content, cb) — (ClientResult,
    //   messageId); 2,000 chars max; works when both users are
    //   friends (our case), or both online in-game, or mutual
    //   server + previously DM'd.
    // - GetUserMessagesWithLimit(recipientId, limit, cb) — newest
    //   first, max 200 / 72h. 404 HTTPError when neither user has
    //   played the game = no channel yet = empty thread, not an
    //   error; sending still works for friends.
    // - SetMessageCreatedCallback(cb) — messageId on every new
    //   message (lobby or DM); the native side resolves the
    //   MessageHandle and queues it for nativePollIncomingMessages.
    // - SetShowingChat(bool) — suppresses the duplicate Discord
    //   notifications while the thread is on screen.
    // - MessageHandle::DisclosureType — the first in-game send gets
    //   a "visible on Discord" disclosure message; rendered as a
    //   system note, not a bubble.
    // Caveat (not a build blocker): Discord treats messaging as a
    // limited-access comms feature needing a production rate-limit
    // increase / approval before it works for everyone. This build
    // targets Chris's own account first.
    // -----------------------------------------------------------------

    /**
     * Opens a DM thread with [friend]. Sets the recipient even for
     * a lite-linked account so the tab can show the SDK-required
     * card; history + polling + SetShowingChat only start for a
     * messaging-ready SDK link. A pre-B61 SDK link (presence-only
     * scopes) opens the thread too, so the tab can show the
     * re-link card instead of a send box that would fail. No-op
     * when not linked at all.
     */
    fun openDm(friend: DiscordFriend) {
        if (_linkState.value !is DiscordLinkState.Linked) return
        _dmRecipient.value = friend
        _dmMessages.value = emptyList()
        _dmError.value = null
        if (!isMessagingReady) return
        _dmLoading.value = true
        if (nativeInitialized) {
            runCatching { DiscordNative.nativeSetShowingChat(true) }
                .onFailure { Log.w(TAG, "nativeSetShowingChat failed: ${it.message}") }
        }
        loadDmHistory(friend)
        // The background poll ([startIncomingPoll]) already drains
        // incoming messages — opening a thread only sets the
        // recipient so the poll routes this sender's messages here.
        // A DM that arrived while the panel was hidden also raised
        // a toast; opening its thread clears that toast.
        if (_incomingDmToast.value?.friendId == friend.userId) {
            _incomingDmToast.value = null
        }
    }

    /** Closes the open DM: clears the thread and re-enables Discord
     * notifications (SetShowingChat false). The background incoming
     * poll keeps running — it belongs to the session, not the thread. */
    fun closeDm() {
        _dmRecipient.value = null
        _dmMessages.value = emptyList()
        _dmError.value = null
        _dmLoading.value = false
        if (nativeInitialized) {
            runCatching { DiscordNative.nativeSetShowingChat(false) }
                .onFailure { Log.w(TAG, "nativeSetShowingChat failed: ${it.message}") }
        }
    }

    /** Loads the thread's history (SDK: newest first — reversed
     * to chronological here). A still-empty result is a valid
     * empty thread (including the 404 no-channel case). */
    private fun loadDmHistory(friend: DiscordFriend) {
        scope.launch {
            val lines = withContext(Dispatchers.IO) {
                runCatching {
                    if (!nativeInitialized) emptyArray()
                    else DiscordNative.nativeGetMessages(friend.userId, 50)
                }.getOrDefault(emptyArray())
            }
            // Only apply if this thread is still open — the user
            // may have backed out during the fetch.
            if (_dmRecipient.value?.userId != friend.userId) return@launch
            _dmMessages.value = lines.mapNotNull { parseDmMessage(it, friend) }.reversed()
            _dmLoading.value = false
        }
    }

    /**
     * Sends [content] to the open thread's friend. The native call
     * blocks (max 15 s) on Dispatchers.IO; on success the message
     * is appended locally with the SDK's messageId. The
     * MessageCreated callback may also deliver it — [appendDmMessage]
     * dedups by id, so it never appears twice.
     */
    fun sendDmMessage(content: String) {
        val friend = _dmRecipient.value ?: return
        // B61: gated on the communication scopes, not just the SDK
        // link — a pre-B61 presence-only session would fail every
        // send with HTTP 400 / 50035 (see isMessagingReady).
        if (!isMessagingReady) return
        val text = content.trim()
        if (text.isEmpty() || _dmSending.value) return
        if (text.length > 2_000) {
            _dmError.value = "Messages are limited to 2,000 characters."
            return
        }
        _dmSending.value = true
        _dmError.value = null
        scope.launch {
            val resultJson = withContext(Dispatchers.IO) {
                runCatching { DiscordNative.nativeSendMessage(friend.userId, text) }
                    .getOrNull()
            }
            _dmSending.value = false
            if (_dmRecipient.value?.userId != friend.userId) return@launch
            val obj = runCatching {
                resultJson?.let { json.parseToJsonElement(it).jsonObject }
            }.getOrNull()
            val ok = obj?.get("ok")?.jsonPrimitive?.content
                ?.toBooleanStrictOrNull() ?: false
            if (!ok) {
                // B61: the native send result now carries
                // errorCode + responseBody (Discord's field-level
                // `errors` object). The code goes in the thread
                // error so a failed send names itself; the full
                // body is in logcat (DiscordSocial tag, native).
                val code = obj?.get("errorCode")?.jsonPrimitive?.content
                    ?.toIntOrNull()?.takeIf { it != 0 }
                _dmError.value = (obj?.optString("error")
                    ?: "Couldn't send that message. Try again.")
                    .let { if (code != null) "$it (Discord code $code)" else it }
                return@launch
            }
            val messageId = obj.optString("messageId").orEmpty()
            if (messageId.isNotBlank()) {
                val self = _linkState.value as? DiscordLinkState.Linked
                appendDmMessage(
                    DiscordMessage(
                        id = messageId,
                        authorId = self?.userId.orEmpty(),
                        recipientId = friend.userId,
                        authorName = self?.username ?: "You",
                        content = text,
                        timestampMs = System.currentTimeMillis(),
                        sentFromGame = true,
                        isOwn = true,
                        disclosure = false,
                    )
                )
            }
        }
    }

    /**
     * Drains the native incoming queue. One poll serves both
     * readers: a message whose channel ([DiscordMessage.recipientId])
     * is the open thread goes to that thread ([appendDmMessage]);
     * any other incoming DM raises a toast ([_incomingDmToast]) so
     * the user sees it while the social panel is hidden. Own
     * messages (sent from another device) and the first-message
     * disclosure note never raise a toast. Message content is
     * never logged — only the id when a sender can't be resolved.
     */
    private fun pollIncoming() {
        if (!nativeInitialized) return
        val lines = runCatching { DiscordNative.nativePollIncomingMessages() }
            .getOrNull() ?: return
        val openFriend = _dmRecipient.value
        val selfId = (_linkState.value as? DiscordLinkState.Linked)?.userId
        for (raw in lines) {
            val fields = parseIncomingFields(raw) ?: continue
            if (fields.disclosure) continue
            if (fields.authorId == selfId) continue
            if (DiscordCalls.consumeIncomingCallDm(fields.authorId, fields.content)) continue
            // Open thread: the message belongs here.
            if (openFriend != null && fields.recipientId == openFriend.userId) {
                parseDmMessage(raw, openFriend)?.let { appendDmMessage(it) }
                continue
            }
            // Any other DM: raise a toast for its sender.
            val sender = friendById(fields.authorId) ?: run {
                // The sender may have been added since the last
                // friends refresh — the SDK read is a fast local
                // call, so resolve synchronously and retry once.
                refreshFriendsSdk()
                friendById(fields.authorId)
            }
            if (sender == null) {
                Log.w(TAG, "DM toast skipped: unknown sender ${fields.authorId} for ${fields.id}")
                continue
            }
            if (!toastedMessageIds.add(fields.id)) continue
            if (toastedMessageIds.size > 200) toastedMessageIds.clear()
            val preview = fields.content
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(140)
                .ifBlank { "New message" }
            _incomingDmToast.value = IncomingDmToast(
                messageId = fields.id,
                friendId = sender.userId,
                friendName = sender.username,
                preview = preview,
                timestampMs = fields.timestampMs,
                receivedMs = System.currentTimeMillis(),
            )
        }
    }

    /** The raw fields of one native incoming message line (see
     * messageToJson in the B73 glue). [parseDmMessage] builds the
     * thread's [DiscordMessage] from the same line once the
     * sender's friend is known. */
    private data class IncomingFields(
        val id: String,
        val authorId: String,
        val recipientId: String,
        val content: String,
        val timestampMs: Long,
        val disclosure: Boolean,
    )

    private fun parseIncomingFields(raw: String): IncomingFields? =
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            IncomingFields(
                id = obj["id"]?.jsonPrimitive?.content ?: return null,
                authorId = obj["authorId"]?.jsonPrimitive?.content ?: return null,
                recipientId = obj["recipientId"]?.jsonPrimitive?.content ?: return null,
                content = obj["content"]?.jsonPrimitive?.content ?: return null,
                timestampMs = obj["timestamp"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                disclosure = obj["disclosure"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false,
            )
        }.getOrNull()

    /** Appends a message unless its id is already in the thread
     * (own sends arrive both from the send callback and from
     * MessageCreated — dedup keeps one copy). */
    private fun appendDmMessage(msg: DiscordMessage) {
        val current = _dmMessages.value
        if (current.any { it.id == msg.id }) return
        _dmMessages.value = current + msg
    }

    /** Parses one native message JSON line (see messageToJson in
     * discord_jni.cpp). The author name is the friend's for
     * incoming messages, "You" for the linked account's own. */
    private fun parseDmMessage(raw: String, friend: DiscordFriend): DiscordMessage? =
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: return null
            val authorId = obj["authorId"]?.jsonPrimitive?.content ?: return null
            val recipientId = obj["recipientId"]?.jsonPrimitive?.content ?: return null
            val content = obj["content"]?.jsonPrimitive?.content ?: return null
            if (DiscordCalls.isCallSignalDm(content)) return null
            val timestamp = obj["timestamp"]?.jsonPrimitive?.content
                ?.toLongOrNull() ?: 0L
            val sentFromGame = obj["sentFromGame"]?.jsonPrimitive?.content
                ?.toBooleanStrictOrNull() ?: false
            val disclosure = obj["disclosure"]?.jsonPrimitive?.content
                ?.toBooleanStrictOrNull() ?: false
            val selfId = (_linkState.value as? DiscordLinkState.Linked)?.userId
            val isOwn = selfId != null && authorId == selfId
            DiscordMessage(
                id = id,
                authorId = authorId,
                recipientId = recipientId,
                authorName = if (isOwn) "You" else friend.username,
                content = content,
                timestampMs = timestamp,
                sentFromGame = sentFromGame,
                isOwn = isOwn,
                disclosure = disclosure,
            )
        }.getOrNull()

    /**
     * Sets the user's own Rich Presence ("Playing on Rift" + details /
     * state). Lite path: there is no presence transport without the
     * native SDK, so the local [ownActivity] is updated immediately
     * so the tab's card reflects it, and the publish is a no-op
     * until the full SDK lands. The native call (when the library
     * exists) publishes it to Discord.
     */
    fun setOwnActivity(details: String, state: String) {
        if (_linkState.value !is DiscordLinkState.Linked) return
        _ownActivity.value = DiscordActivity(
            details = details,
            state = state,
            largeImageText = "Rift",
            startTimestampMs = System.currentTimeMillis(),
        )
        // B55: gate on nativeInitialized, not nativeAvailable —
        // this runs from launchGame and (via clearOwnActivity) from
        // onResume, so reading nativeAvailable here would load the
        // .so on the startup/foreground path.
        if (!nativeInitialized) return
        if (DiscordCalls.holdsJoinPresence) return
        runCatching { DiscordNative.nativeSetActivity(details, state) }
            .onFailure { Log.w(TAG, "nativeSetActivity failed: ${it.message}") }
    }

    /** Clears the user's own Rich Presence (game over / back in
     * the launcher). Local card clears immediately; the native
     * call clears it on Discord. Idempotent — safe to call when
     * nothing is published. */
    fun clearOwnActivity() {
        _ownActivity.value = null
        // B55: same gate as setOwnActivity — onResume calls this
        // on every foreground, so it must never touch native code
        // until the user has opened the Discord tab / linked.
        if (!nativeInitialized) return
        if (DiscordCalls.holdsJoinPresence) return
        runCatching { DiscordNative.nativeClearActivity() }
            .onFailure { Log.w(TAG, "nativeClearActivity failed: ${it.message}") }
    }

    /**
     * UsageStats foreground watcher (B54): every 30 s, while linked
     * via the SDK, reconcile Rich Presence with the foreground app.
     * - Foreground is the launcher itself -> clear (game is over).
     * - Foreground is a game-category app -> publish its label.
     * - Anything else (browser, Discord app, ...) -> leave presence
     *   alone, so the watcher never fights the launchGame-set
     *   presence (the emulator may not be category GAME).
     * Silent no-op without usage access — the grant lives in the
     * existing setup flow; this never prompts for it.
     */
    /**
     * Starts the background incoming-DM poll (2 s cadence, same as
     * the old DM-only poll). No-op unless the SDK session is
     * messaging-ready — a presence-only or lite link has no native
     * queue to drain — and unless the native client is up. Safe to
     * call repeatedly; the old job is cancelled first. The poll
     * keeps running while the session is live, not just while a
     * thread is open, so DMs that arrive with the panel hidden
     * still surface (see [pollIncoming]).
     */
    private fun startIncomingPoll() {
        if (!isMessagingReady || !nativeInitialized) return
        incomingPollJob?.cancel()
        incomingPollJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(2_000)
                pollIncoming()
                drainActivityEvents()
            }
        }
    }

    private fun startPresenceWatcher() {
        presenceWatcherJob?.cancel()
        presenceWatcherJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(30_000)
                reconcilePresence()
            }
        }
    }

    private fun reconcilePresence() {
        val ctx = appContext ?: return
        if (_linkState.value !is DiscordLinkState.Linked || !linkedViaSdk) return
        // B55: gate on nativeInitialized, not nativeAvailable (the
        // watcher only starts after ensureDiscordReady, but this
        // keeps the guard honest).
        if (!nativeInitialized) return
        if (!runCatching { DiscordNative.nativeIsReady() }.getOrDefault(false)) return
        if (!LauncherRepository(ctx).hasUsageAccess()) return
        val foreground = foregroundPackage(ctx) ?: return
        if (foreground == ctx.packageName) {
            if (_ownActivity.value != null) clearOwnActivity()
            return
        }
        val label = foregroundGameLabel(ctx, foreground) ?: return
        if (_ownActivity.value?.details == label) return
        setOwnActivity(label, "on Rift")
    }

    /** Most recently used package in the last hour, or null. */
    private fun foregroundPackage(context: Context): String? {
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
            ?: return null
        val now = System.currentTimeMillis()
        val stats = runCatching {
            usm.queryUsageStats(
                android.app.usage.UsageStatsManager.INTERVAL_DAILY,
                now - 3_600_000, now,
            )
        }.getOrNull().orEmpty()
        return stats.filter { it.lastTimeUsed > 0 && it.totalTimeInForeground > 0 }
            .maxByOrNull { it.lastTimeUsed }?.packageName
    }

    /** The package's label when it is a game-category app, else null. */
    private fun foregroundGameLabel(context: Context, pkg: String): String? {
        val ai = runCatching { context.packageManager.getApplicationInfo(pkg, 0) }
            .getOrNull() ?: return null
        if (ai.category != android.content.pm.ApplicationInfo.CATEGORY_GAME) return null
        return runCatching { context.packageManager.getApplicationLabel(ai).toString() }
            .getOrNull()
    }

    /**
     * Clears the stored linked account (Settings "Unlink Discord").
     * Same as [resetDiscord] — unlinking IS a full local reset.
     * Does not touch the client ID.
     */
    fun unlink(context: Context) = resetDiscord(context)

    /**
     * B57 — "Reset Discord": wipes ALL local Discord state and
     * returns the tab to NotLinked, so a stuck link attempt can
     * start completely clean. Local-only: it does NOT revoke
     * anything on Discord's side, it just clears what Rift saved.
     * Reachable without being linked (the tab shows it in the
     * NotLinked / Error states too) — a failed link leaves
     * nothing linked, but it can leave a stored PKCE verifier /
     * state behind, and a half-linked session can leave tokens.
     * Cleared here:
     * - EncryptedSharedPreferences `discord_tokens`: access +
     *   refresh tokens, expiry, and the stored PKCE verifier +
     *   state (via [clearTokens]).
     * - Link prefs in `rift_discord`: linked_user_id,
     *   linked_username, linked_via_sdk.
     * - In-memory friends list + own Rich Presence card.
     * - The native client, if it was ever started:
     *   nativeShutdown() (BEFORE clearing [nativeInitialized] —
     *   the old unlink() cleared the flag first, so the shutdown
     *   never ran) and [sessionRestoreAttempted], so a fresh Link
     *   can restore again in this process.
     * The client ID is NOT touched — the baked-in Rift app (or a
     * Settings override) stays configured. Confirm in the UI
     * before calling this.
     */
    fun resetDiscord(context: Context) {
        authPollJob?.cancel()
        presenceWatcherJob?.cancel()
        // The background incoming-DM poll stops here too — a reset
        // session has no native queue to drain — and any toast
        // showing for it goes away with it.
        incomingPollJob?.cancel()
        incomingPollJob = null
        _incomingDmToast.value = null
        // B59: closing the DM re-enables Discord notifications
        // (SetShowingChat false).
        closeDm()
        linkedViaSdk = false
        sessionRestoreAttempted = false
        val appCtx = context.applicationContext
        clearTokens(appCtx)
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(PREF_LINKED_USER_ID)
            .remove(PREF_LINKED_USERNAME)
            .remove(PREF_LINKED_VIA_SDK)
            .apply()
        _friends.value = emptyList()
        _ownActivity.value = null
        _linkState.value =
            if (clientId.isBlank()) DiscordLinkState.NotConfigured
            else DiscordLinkState.NotLinked
        // Shut the native client down if it was started — BEFORE
        // clearing the flag (the old unlink() cleared it first,
        // so this branch was dead and the client leaked).
        if (nativeInitialized) {
            runCatching { DiscordNative.nativeShutdown() }
                .onFailure { Log.w(TAG, "nativeShutdown failed: ${it.message}") }
        }
        nativeInitialized = false
    }

    /**
     * Records a completed link (called by the token-exchange path
     * once the account is fetched). Persisted so [init] restores
     * the Linked state on the next launch. [viaSdk] records which
     * token set the link carries — SDK links restore through the
     * native client, lite links keep the REST path.
     */
    internal fun recordLinked(context: Context, username: String, userId: String, viaSdk: Boolean = false) {
        linkedViaSdk = viaSdk
        if (!viaSdk) {
            // A lite link carries REST scopes, not SDK scopes —
            // any stored SDK scope set belongs to a previous link
            // and must not survive it (it would wrongly gate
            // messaging on a session that no longer exists).
            sdkScopes = null
            runCatching {
                encryptedPrefs(context.applicationContext)?.edit()
                    ?.remove(KEY_SDK_SCOPES)?.apply()
            }
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_LINKED_USER_ID, userId)
            .putString(PREF_LINKED_USERNAME, username)
            .putBoolean(PREF_LINKED_VIA_SDK, viaSdk)
            .apply()
        _linkState.value = DiscordLinkState.Linked(username, userId)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /**
     * Suspending read of the stored client ID, for callers that
     * cannot wait for the [init] flow (e.g. a Settings screen that
     * needs the value on first composition). Prefer the
     * [LauncherRepository.discordClientIdFlow] / [isConfigured]
     * path; this is a convenience, not a second source of truth.
     */
    suspend fun storedClientId(context: Context): String =
        LauncherRepository(context.applicationContext).discordClientIdFlow.first()

    /**
     * JNI bridge to the Discord Social SDK (discordpp::Client).
     * Implemented in app/src/main/cpp/discord_jni.cpp — live since
     * B54 (the old "scaffold only" note predates the NDK build).
     * Real presence, Rich Presence publishing and (B59) DM
     * messaging go through this bridge; voice lobbies and game
     * invites are still to come. Until then every call site guards
     * on [nativeAvailable] and the lite REST path above does the work.
     *
     * [nativeAvailable] attempts System.loadLibrary("discord_social")
     * once and caches the result. NO native function may ever be
     * called when it is false — every call site in this file guards
     * on it. Calling an external fun with the library absent throws
     * UnsatisfiedLinkError, so the guard is load-bearing, not style.
     */
    private object DiscordNative {
        val nativeAvailable: Boolean = runCatching {
            // V0 crash fix (B56, Dec 8): load the SDK library from
            // Java FIRST, before our wrapper. The SDK's JNI_OnLoad
            // only runs when the JVM loads libdiscord_partner_sdk.so
            // directly — if it only arrives as a DT_NEEDED dependency
            // of libdiscord_social.so, JNI_OnLoad never runs, the
            // SDK's internal JNI class map stays null, and its
            // WebSocketClient thread SIGABRTs ~1 s after Client
            // creation (B54/B55 tombstones). Loading it here makes
            // the JVM invoke JNI_OnLoad and build the class map.
            System.loadLibrary("discord_partner_sdk")
            System.loadLibrary("discord_social")
            true
        }.onFailure {
            Log.i(TAG, "libdiscord_social.so absent. Full Discord Social SDK login cannot start: ${it.message}")
        }.getOrDefault(false)

        /** Creates the discordpp::Client for [clientId]. False on failure. */
        external fun nativeInit(clientId: String): Boolean

        /**
         * Starts the SDK link: creates the PKCE verifier and calls
         * Client::Authorize (the SDK opens the browser itself; its
         * AuthenticationActivity takes the redirect). The token
         * exchange chain (GetToken -> UpdateToken -> Connect) runs
         * inside the native client; poll [nativePollAuthState] for
         * the outcome. False when the client is missing or an
         * authorize is already in flight.
         */
        external fun nativeBeginAuthorize(): Boolean

        /**
         * One JSON object: {"state":"idle"|"waiting"|"exchanging"|
         * "restoring"|"linked"|"error", "error":..., and when linked
         * the fresh tokens ("accessToken", "refreshToken",
         * "expiresIn", "tokenType")}. Kotlin polls this while a link
         * or a session restore is in flight.
         */
        external fun nativePollAuthState(): String

        /** The linked account from GetCurrentUserV2, as JSON
         * {"id","username"}, or "" when not linked. */
        external fun nativeGetCurrentUser(): String

        /** Restores a saved session: RefreshToken -> UpdateToken ->
         * Connect. Outcome arrives via [nativePollAuthState]. */
        external fun nativeRestoreSession(refreshToken: String): Boolean

        /** True once the client reports Status::Ready (relationships
         * and presence work). */
        external fun nativeIsReady(): Boolean

        /**
         * Returns one JSON object string per relationship (see
         * the old parseFriend contract). Empty array when unlinked /
         * on error. Full SDK: implemented by GetRelationships().
         */
        external fun nativeGetRelationships(): Array<String>

        /** Publishes Rich Presence via Client::UpdateRichPresence. */
        external fun nativeSetActivity(details: String, state: String)

        /** Clears Rich Presence via Client::ClearRichPresence. */
        external fun nativeClearActivity()

        /**
         * B59: DM history via Client::GetUserMessagesWithLimit —
         * one JSON line per message (see messageToJson in
         * discord_jni.cpp), newest first. Empty array when
         * unlinked / not Ready / no channel yet (404) / on error.
         * BLOCKS (max 15 s) for the async callback — call only
         * from Dispatchers.IO, never the main thread.
         */
        external fun nativeGetMessages(recipientId: String, limit: Int): Array<String>

        /**
         * B59: sends a DM via Client::SendUserMessage. BLOCKS
         * (max 15 s) for the async callback — Dispatchers.IO only.
         * Returns {"ok":true,"messageId":"..."} or
         * {"ok":false,"error":"..."}.
         */
        external fun nativeSendMessage(recipientId: String, content: String): String

        /**
         * B59: drains messages the SetMessageCreatedCallback queued
         * since the last poll (same JSON lines as
         * [nativeGetMessages]). Non-blocking; Kotlin polls it on a
         * background loop while the session is live (see
         * [startIncomingPoll]) — the open thread and the DM toast
         * both read from this one drain.
         */
        external fun nativePollIncomingMessages(): Array<String>

        /**
         * B59: Client::SetShowingChat — true while a chat thread is
         * on screen (suppresses duplicate Discord notifications),
         * false when it closes.
         */
        external fun nativeSetShowingChat(showing: Boolean)

        /** Tears the native client down (unlink / app shutdown). */
        external fun nativeShutdown()

        external fun nativeCreateOrJoinLobby(secret: String): String
        external fun nativeStartCall(lobbyId: String): String
        external fun nativeEndCall(): String
        external fun nativeSetCallMuted(muted: Boolean): Boolean
        external fun nativeSetCallDeafened(deafened: Boolean): Boolean
        external fun nativePollCallState(): String
        external fun nativeSetJoinableActivity(
            details: String,
            state: String,
            partyId: String,
            joinSecret: String,
            partySize: Int,
            partyMax: Int,
        ): String
        external fun nativeSendActivityInvite(userId: String, content: String): String
        external fun nativePollInvites(): Array<String>
        external fun nativePollJoinSecrets(): Array<String>
        external fun nativeAcceptActivityInvite(messageId: String): String
    }

    internal fun nativeReadyForComms(): Boolean =
        nativeInitialized && runCatching { DiscordNative.nativeIsReady() }.getOrDefault(false)

    internal fun createOrJoinLobby(secret: String): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativeCreateOrJoinLobby(secret) }.getOrNull()
    }

    internal fun startCall(lobbyId: String): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativeStartCall(lobbyId) }.getOrNull()
    }

    internal fun endCall(): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativeEndCall() }.getOrNull()
    }

    internal fun setCallMuted(muted: Boolean): Boolean {
        if (!nativeInitialized) return false
        return runCatching { DiscordNative.nativeSetCallMuted(muted) }.getOrDefault(false)
    }

    internal fun setCallDeafened(deafened: Boolean): Boolean {
        if (!nativeInitialized) return false
        return runCatching { DiscordNative.nativeSetCallDeafened(deafened) }.getOrDefault(false)
    }

    internal fun pollCallState(): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativePollCallState() }.getOrNull()
    }

    internal fun setJoinableActivity(
        details: String,
        state: String,
        partyId: String,
        joinSecret: String,
        partySize: Int,
        partyMax: Int,
    ): String? {
        if (!nativeInitialized) return null
        return runCatching {
            DiscordNative.nativeSetJoinableActivity(details, state, partyId, joinSecret, partySize, partyMax)
        }.getOrNull()
    }

    internal fun sendActivityInvite(userId: String, content: String): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativeSendActivityInvite(userId, content) }.getOrNull()
    }

    internal fun pollInvites(): Array<String> {
        if (!nativeInitialized) return emptyArray()
        return runCatching { DiscordNative.nativePollInvites() }.getOrDefault(emptyArray())
    }

    internal fun pollJoinSecrets(): Array<String> {
        if (!nativeInitialized) return emptyArray()
        return runCatching { DiscordNative.nativePollJoinSecrets() }.getOrDefault(emptyArray())
    }

    internal fun acceptActivityInvite(messageId: String): String? {
        if (!nativeInitialized) return null
        return runCatching { DiscordNative.nativeAcceptActivityInvite(messageId) }.getOrNull()
    }

    /**
     * Drains Discord activity invites and join secrets once, then
     * routes call invites to [DiscordCalls] and game invites to
     * [DiscordInvites]. Both pollers used to swap the same native
     * queues, which dropped events.
     */
    @Synchronized
    internal fun drainActivityEvents() {
        if (!nativeInitialized) return
        pollJoinSecrets().forEach { secret ->
            if (DiscordCalls.consumeJoinSecret(secret)) return@forEach
            DiscordInvites.consumeJoinSecret(secret)
        }
        pollInvites().forEach { raw ->
            if (DiscordCalls.consumeInvite(raw)) return@forEach
            DiscordInvites.consumeInvite(raw)
        }
    }
}
