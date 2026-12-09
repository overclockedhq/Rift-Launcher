package com.overclocked.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * Discord friends + Rich Presence for the Rift social panel (v0.4.3).
 *
 * =====================================================================
 * NATIVE LIBRARY NOT BUNDLED — READ THIS FIRST
 * =====================================================================
 * The Discord Social SDK is a NATIVE C++ library (discordpp). This
 * environment has no NDK installed and build.gradle.kts has no
 * externalNativeBuild/CMake block, so the native library CANNOT be
 * compiled here and is NOT bundled in the APK. The Kotlin side below
 * is the complete architecture — data model, link state machine,
 * OAuth2 entry point, Rich Presence write path, and a guarded JNI
 * bridge — but until the native library exists it runs entirely in
 * the NotConfigured / NotLinked states and every native call is a
 * guarded no-op. Nothing here will crash on a missing .so: every
 * native call site checks [DiscordNative.nativeAvailable] first.
 *
 * To enable the real thing, follow DISCORD_SETUP_0.4.3.md in the
 * working-copy root: create the Discord app, download the Social SDK
 * from the Developer Portal, install the NDK, wire CMake, and drop
 * the built libdiscord_social.so in. The JNI scaffold lives at
 * app/src/main/cpp/discord_jni.cpp (NOT compiled, NOT wired in).
 *
 * Research notes (verified 2026-12-06):
 * - Current SDK: 1.11.24259 (2026-11-17); supported window 1.7–1.11.
 *   Mobile (Android 7.0+ / iOS 15.1+) is generally available since
 *   1.10 (July 2026). Sources:
 *   https://discord.com/developers/docs/slayer-sdk/release_notes.html
 *   https://docs.discord.com/developers/discord-social-sdk/core-concepts/release-cadence-and-support
 * - The SDK is NOT on public GitHub (github.com/discord/
 *   discord-social-sdk is a 404). Binaries are downloaded from the
 *   Developer Portal after enabling the Social SDK for your app.
 * - C++ entry point is discordpp::Client: Authorize / GetToken /
 *   UpdateToken / Connect, GetRelationships(), UpdateRichPresence().
 * - Scopes for friends + presence are `openid` +
 *   `sdk.social_layer_presence` (Client::GetDefaultPresenceScopes).
 *   The REST scopes `identify` / `relationships.read` are NOT the
 *   Social SDK scopes — do not use them here.
 * - Friends + Rich Presence need NO separate Discord review. Only
 *   the communication features (messaging / voice / lobbies) need a
 *   production rate-limit increase ("Comms Access" in the portal).
 *
 * Security: the Discord client ID is public by design and is the
 * only Discord value stored on-device (DataStore key
 * "discord_client_id", via [LauncherRepository.discordClientIdFlow]).
 * The client SECRET must never be stored in the app — see
 * [onLinkCodeReceived]. No Discord value is ever logged.
 */
enum class DiscordStatus {
    ONLINE, IDLE, DND, OFFLINE;

    /** Short label for the friends list ("Online", "Idle", ...). */
    val label: String
        get() = when (this) {
            ONLINE -> "Online"
            IDLE -> "Idle"
            DND -> "Do Not Disturb"
            OFFLINE -> "Offline"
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
     * Social SDK default presence scopes — friends list + Rich
     * Presence. This is what discordpp::Client::
     * GetDefaultPresenceScopes() returns; keep the string in sync
     * with the SDK version in DISCORD_SETUP_0.4.3.md.
     */
    private const val OAUTH_SCOPES = "openid sdk.social_layer_presence"

    /** On-device store for the LINKED account (not the client ID). */
    private const val PREFS_NAME = "rift_discord"
    private const val PREF_LINKED_USER_ID = "linked_user_id"
    private const val PREF_LINKED_USERNAME = "linked_username"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }

    private val _linkState = MutableStateFlow<DiscordLinkState>(DiscordLinkState.NotConfigured)
    val linkState: StateFlow<DiscordLinkState> = _linkState.asStateFlow()

    private val _friends = MutableStateFlow<List<DiscordFriend>>(emptyList())
    val friends: StateFlow<List<DiscordFriend>> = _friends.asStateFlow()

    private val _ownActivity = MutableStateFlow<DiscordActivity?>(null)
    val ownActivity: StateFlow<DiscordActivity?> = _ownActivity.asStateFlow()

    /** Client ID cached from DataStore by [init]; blank = not configured. */
    private var clientId: String = ""

    @Volatile
    private var initialized = false

    /**
     * Call once at app start (e.g. from MainActivity) with the
     * application context. Observes the stored Discord client ID and
     * drives [linkState]: blank ID -> NotConfigured; ID set but no
     * linked account stored -> NotLinked; linked account stored ->
     * Linked. Safe to call repeatedly — later calls are no-ops.
     */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        val repository = LauncherRepository(appContext)
        scope.launch {
            repository.discordClientIdFlow.collect { id ->
                clientId = id.trim()
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val linkedId = prefs.getString(PREF_LINKED_USER_ID, null)
                val linkedName = prefs.getString(PREF_LINKED_USERNAME, null)
                _linkState.value = when {
                    clientId.isBlank() -> DiscordLinkState.NotConfigured
                    linkedId != null && linkedName != null ->
                        DiscordLinkState.Linked(linkedName, linkedId)
                    else -> DiscordLinkState.NotLinked
                }
                // The native client needs the ID before it can do
                // anything; without a .so this is a guarded no-op.
                if (clientId.isNotBlank() && DiscordNative.nativeAvailable) {
                    runCatching { DiscordNative.nativeInit(clientId) }
                        .onFailure { Log.w(TAG, "nativeInit failed: ${it.message}") }
                }
            }
        }
    }

    /**
     * True only when a Discord client ID is stored. The ID comes from
     * DataStore key "discord_client_id" via
     * [LauncherRepository.discordClientIdFlow] (see [init]); before
     * [init] has run this is false. The client ID is public by design
     * — it is not a secret.
     */
    fun isConfigured(): Boolean = clientId.isNotBlank()

    /**
     * Opens the Discord OAuth2 authorize page in the browser so the
     * user can link their Discord account. Returns false when the
     * Discord app is not configured yet (no client ID) — the caller
     * should show the setup steps instead. Returns true once the
     * browser intent was fired.
     *
     * The redirect URI is the mobile deep-link scheme
     * `discord-<clientId>:/authorize/callback`, which the Discord
     * Android app intercepts (browser fallback when the app is not
     * installed). It must be registered in the Developer Portal
     * OAuth2 tab — see DISCORD_SETUP_0.4.3.md.
     *
     * NOTE: androidx.browser (Custom Tabs) is not a dependency of this
     * app, so this uses a plain ACTION_VIEW browser intent. Adding
     * Custom Tabs later is a one-line swap, not a redesign.
     */
    fun beginLink(context: Context): Boolean {
        if (!isConfigured()) return false
        val redirectUri = "discord-$clientId:/authorize/callback"
        val url = buildString {
            append("https://discord.com/oauth2/authorize")
            append("?client_id=").append(URLEncoder.encode(clientId, "UTF-8"))
            append("&response_type=code")
            append("&scope=").append(URLEncoder.encode(OAUTH_SCOPES, "UTF-8"))
            append("&redirect_uri=").append(URLEncoder.encode(redirectUri, "UTF-8"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.onFailure { Log.w(TAG, "beginLink failed: ${it.message}") }.getOrDefault(false)
    }

    /**
     * Re-fetches the friends list. No-op when not linked. With the
     * native library absent this is a no-op too — the friends list
     * stays empty and the tab says so plainly. When the native library
     * is present, parses its JSON relationship lines into [friends].
     */
    fun refreshFriends() {
        if (_linkState.value !is DiscordLinkState.Linked) return
        if (!DiscordNative.nativeAvailable) return
        scope.launch {
            val result = runCatching {
                DiscordNative.nativeGetRelationships().mapNotNull { parseFriend(it) }
            }
            result.onSuccess { _friends.value = it }
                .onFailure { Log.w(TAG, "refreshFriends failed: ${it.message}") }
        }
    }

    /**
     * Sets the user's own Rich Presence ("Playing on Rift" + details /
     * state). No-op when not linked. The local [ownActivity] is
     * updated immediately so the tab's card reflects it; the native
     * call (when the library exists) publishes it to Discord.
     */
    fun setOwnActivity(details: String, state: String) {
        if (_linkState.value !is DiscordLinkState.Linked) return
        _ownActivity.value = DiscordActivity(
            details = details,
            state = state,
            largeImageText = "Rift",
            startTimestampMs = System.currentTimeMillis(),
        )
        if (!DiscordNative.nativeAvailable) return
        runCatching { DiscordNative.nativeSetActivity(details, state) }
            .onFailure { Log.w(TAG, "nativeSetActivity failed: ${it.message}") }
    }

    /**
     * Called when the OAuth2 redirect returns with an authorization
     * code (the coordinator wires the deep-link intent to this).
     *
     * DOCUMENTED STUB — intentionally not implemented in-app: the code
     * must be exchanged for tokens with the client SECRET, and the
     * secret must NEVER ship in the app. The supported paths are:
     *  (a) let the native Social SDK do it — discordpp::Client::
     *      GetToken() performs the exchange inside the SDK with PKCE
     *      (no secret in the app at all); or
     *  (b) a tiny backend that holds the secret and performs the
     *      code -> token exchange server-side.
     * Until one of those exists, a received code is logged (never the
     * code itself) and dropped. Do NOT "fix" this by embedding the
     * secret or calling the token endpoint from the app.
     */
    fun onLinkCodeReceived(code: String) {
        Log.w(
            TAG,
            "OAuth2 code received (${code.length} chars) but no token " +
                "exchange is wired — see DISCORD_SETUP_0.4.3.md step 7. " +
                "The code is dropped, never logged, never sent."
        )
    }

    /**
     * Clears the stored linked account (Settings "Unlink Discord").
     * Does not touch the client ID. With the native library present
     * this also shuts the native client down.
     */
    fun unlink(context: Context) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(PREF_LINKED_USER_ID)
            .remove(PREF_LINKED_USERNAME)
            .apply()
        _friends.value = emptyList()
        _ownActivity.value = null
        _linkState.value =
            if (clientId.isBlank()) DiscordLinkState.NotConfigured
            else DiscordLinkState.NotLinked
        if (DiscordNative.nativeAvailable) {
            runCatching { DiscordNative.nativeShutdown() }
                .onFailure { Log.w(TAG, "nativeShutdown failed: ${it.message}") }
        }
    }

    /**
     * Records a completed link (called by the native callback path
     * once GetToken + Connect succeed). Persisted so [init] restores
     * the Linked state on the next launch.
     */
    internal fun recordLinked(context: Context, username: String, userId: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_LINKED_USER_ID, userId)
            .putString(PREF_LINKED_USERNAME, username)
            .apply()
        _linkState.value = DiscordLinkState.Linked(username, userId)
    }

    /**
     * One native relationship line -> [DiscordFriend]. The native
     * side emits one JSON object per relationship:
     * {"id","username","avatar","status","activity","activityDetails"}
     * where "avatar" is either a full CDN URL or a bare avatar hash
     * (expanded to the CDN URL here), and "status" is one of
     * online / idle / dnd / offline. Malformed lines are skipped, not
     * fatal — one bad friend must not empty the list.
     */
    private fun parseFriend(line: String): DiscordFriend? = runCatching {
        val obj = json.parseToJsonElement(line).jsonObject
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val username = obj["username"]?.jsonPrimitive?.content ?: return null
        val avatar = obj["avatar"]?.jsonPrimitive?.content
        val avatarUrl = when {
            avatar.isNullOrBlank() -> null
            avatar.startsWith("http") -> avatar
            else -> "https://cdn.discordapp.com/avatars/$id/$avatar.png"
        }
        val status = when (obj["status"]?.jsonPrimitive?.content?.lowercase()) {
            "online" -> DiscordStatus.ONLINE
            "idle" -> DiscordStatus.IDLE
            "dnd" -> DiscordStatus.DND
            else -> DiscordStatus.OFFLINE
        }
        DiscordFriend(
            userId = id,
            username = username,
            avatarUrl = avatarUrl,
            status = status,
            activityName = obj["activity"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
            activityDetails = obj["activityDetails"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
        )
    }.getOrNull()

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
     * Implemented in app/src/main/cpp/discord_jni.cpp — SCAFFOLD
     * ONLY, not compiled in this environment (no NDK, no SDK).
     *
     * [nativeAvailable] attempts System.loadLibrary("discord_social")
     * once and caches the result. NO native function may ever be
     * called when it is false — every call site in this file guards
     * on it. Calling an external fun with the library absent throws
     * UnsatisfiedLinkError, so the guard is load-bearing, not style.
     */
    private object DiscordNative {
        val nativeAvailable: Boolean = runCatching {
            System.loadLibrary("discord_social")
            true
        }.onFailure {
            Log.i(TAG, "libdiscord_social.so absent — Discord runs unlinked: ${it.message}")
        }.getOrDefault(false)

        /** Creates the discordpp::Client for [clientId]. False on failure. */
        external fun nativeInit(clientId: String): Boolean

        /**
         * Returns one JSON object string per relationship (see
         * [parseFriend]). Empty array when unlinked / on error.
         */
        external fun nativeGetRelationships(): Array<String>

        /** Publishes Rich Presence via Client::UpdateRichPresence. */
        external fun nativeSetActivity(details: String, state: String)

        /** Tears the native client down (unlink / app shutdown). */
        external fun nativeShutdown()
    }
}
