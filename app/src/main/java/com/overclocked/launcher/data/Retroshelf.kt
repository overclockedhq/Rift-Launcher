package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.overclocked.launcher.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Native Retroshelf play-session tracking.
 *
 * Device-code linking, handheld registration, an offline-safe session
 * queue, and unlink. The access token lives in EncryptedSharedPreferences
 * (same Keystore-backed pattern as Discord / RetroAchievements). Queue
 * and match status are plain prefs: they are not credentials.
 */
object Retroshelf {
    private const val TAG = "Retroshelf"
    const val BASE_URL = "https://www.retroshelf.org"
    const val CLIENT_ID = "rs_c5efe1ec0ec9437aadb7fb3cf43ec391"
    const val GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
    const val DEFAULT_INTERVAL_SEC = 5
    private const val BATCH_SIZE = 100
    private const val MAX_HASH_BYTES = 512L * 1024L * 1024L
    private const val MAX_STATUS = 80

    private const val TOKEN_PREFS = "retroshelf_tokens"
    private const val KEY_TOKEN = "access_token"
    private const val STATE_PREFS = "retroshelf_state"
    private const val KEY_CLIENT_ID = "sync_client_id"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_DEVICE_MFR = "device_manufacturer"
    private const val KEY_AUTO_SYNC = "auto_sync"
    private const val KEY_LAST_SYNC = "last_sync_ms"
    private const val KEY_QUEUE = "queue_json"
    private const val KEY_STATUS = "status_json"
    private const val KEY_NEEDS_RELINK = "needs_relink"
    private const val KEY_FINGERPRINT_FALLBACK = "fingerprint_fallback"

    data class LinkState(
        val linked: Boolean = false,
        val deviceName: String? = null,
        val deviceManufacturer: String? = null,
        val autoSync: Boolean = true,
        val lastSyncMs: Long = 0L,
        val pendingCount: Int = 0,
        val needsRelink: Boolean = false,
        val syncing: Boolean = false,
    ) {
        fun linkedLabel(): String {
            if (!linked) return if (needsRelink) "Link again" else "Not linked"
            val name = deviceName?.takeIf { it.isNotBlank() } ?: return "Linked"
            val mfr = deviceManufacturer?.takeIf { it.isNotBlank() }
            return if (mfr != null && !name.startsWith(mfr, ignoreCase = true)) {
                "Linked as $mfr $name"
            } else {
                "Linked as $name"
            }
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
        data class Success(val accessToken: String) : TokenPoll
        data object Pending : TokenPoll
        data object SlowDown : TokenPoll
        data class Stopped(val message: String) : TokenPoll
    }

    enum class MatchStatus { PENDING, MATCHED, UNMATCHED, SKIPPED }

    private data class QueuedSession(
        val id: String,
        val targetKey: String,
        val romPath: String,
        val duration: Long,
        val devicePlayedAt: Long,
        val romName: String? = null,
        val platformHint: String? = null,
        val platform: String? = null,
        val emulator: String? = null,
        val core: String? = null,
        val steamAppId: String? = null,
        val romHash: String? = null,
    )

    private data class StatusRecord(
        val targetKey: String,
        val romPath: String,
        val devicePlayedAt: Long,
        val status: MatchStatus,
        val syncSessionIds: List<String> = emptyList(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    private val _state = MutableStateFlow(LinkState())
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _statusByTarget = MutableStateFlow<Map<String, MatchStatus>>(emptyMap())
    val statusByTarget: StateFlow<Map<String, MatchStatus>> = _statusByTarget.asStateFlow()

    @Volatile private var initialized = false
    @Volatile private var appContext: Context? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (initialized) {
            publish(app)
            return
        }
        initialized = true
        publish(app)
        registerNetwork(app)
        if (isLinked(app)) {
            scope.launch { flush(app, force = false) }
        }
    }

    fun isLinked(context: Context? = appContext): Boolean {
        val ctx = context ?: return false
        val token = loadToken(ctx)
        val clientId = statePrefs(ctx).getString(KEY_CLIENT_ID, null)
        return !token.isNullOrBlank() && !clientId.isNullOrBlank()
    }

    fun setAutoSync(context: Context, enabled: Boolean) {
        statePrefs(context).edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        publish(context)
        if (enabled) scope.launch { flush(context.applicationContext, force = false) }
    }

    fun requestSync(context: Context) {
        scope.launch { flush(context.applicationContext, force = true) }
    }

    fun onForeground(context: Context) {
        val app = context.applicationContext
        if (!initialized) init(app)
        if (isLinked(app)) scope.launch { flush(app, force = false) }
    }

    suspend fun requestDeviceCode(): Result<DeviceCode> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("client_id", CLIENT_ID)
        when (val result = post("/api/auth/device/code", body, token = null, authenticated = false)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body) ?: return@withContext Result.failure(IllegalStateException("Could not read the Retroshelf response"))
                val deviceCode = json.optString("device_code")
                val userCode = json.optString("user_code")
                if (deviceCode.isBlank() || userCode.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Retroshelf did not return a link code"))
                }
                Result.success(
                    DeviceCode(
                        deviceCode = deviceCode,
                        userCode = userCode,
                        verificationUri = json.optString("verification_uri").ifBlank { "https://retroshelf.org/link" },
                        verificationUriComplete = json.optString("verification_uri_complete")
                            .ifBlank { "https://retroshelf.org/link?user_code=$userCode" },
                        expiresIn = json.optInt("expires_in", 86400),
                        interval = json.optInt("interval", DEFAULT_INTERVAL_SEC).coerceAtLeast(1),
                    )
                )
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(result.message))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not reach Retroshelf. Check the connection and try again"))
            HttpResult.Unauthorized -> Result.failure(IllegalStateException("Retroshelf rejected the link request"))
        }
    }

    suspend fun pollDeviceToken(deviceCode: String): TokenPoll = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("grant_type", GRANT_TYPE)
            .put("device_code", deviceCode)
            .put("client_id", CLIENT_ID)
        when (val result = post("/api/auth/device/token", body, token = null, authenticated = false)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                val token = json?.optString("access_token").orEmpty()
                if (token.isNotBlank()) TokenPoll.Success(token)
                else tokenError(json?.optString("error").orEmpty())
            }
            is HttpResult.HttpError -> tokenError(parseObject(result.body)?.optString("error").orEmpty().ifBlank { result.message })
            HttpResult.NetworkError -> TokenPoll.Pending
            HttpResult.Unauthorized -> TokenPoll.Stopped("Retroshelf rejected the link request")
        }
    }

    suspend fun finishLink(context: Context, accessToken: String): Result<LinkState> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        storeToken(app, accessToken)
        val payload = JSONObject()
            .put("fingerprint", fingerprint(app))
            .put("deviceHint", deviceHint())
        when (val result = post("/api/syncClient/completeLink", payload, token = accessToken, authenticated = true)) {
            is HttpResult.Ok -> {
                val json = parseObject(result.body)
                    ?: return@withContext Result.failure(IllegalStateException("Could not read the Retroshelf handheld response"))
                val syncClientId = json.optString("syncClientId")
                if (syncClientId.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Retroshelf did not return a sync client id"))
                }
                val device = json.optJSONObject("device")
                statePrefs(app).edit()
                    .putString(KEY_CLIENT_ID, syncClientId)
                    .putString(KEY_DEVICE_NAME, device?.optString("name")?.takeIf { it.isNotBlank() && it != "null" })
                    .putString(KEY_DEVICE_MFR, device?.optString("manufacturer")?.takeIf { it.isNotBlank() && it != "null" })
                    .putBoolean(KEY_NEEDS_RELINK, false)
                    .putBoolean(KEY_AUTO_SYNC, statePrefs(app).getBoolean(KEY_AUTO_SYNC, true))
                    .apply()
                publish(app)
                scope.launch { flush(app, force = true) }
                Result.success(_state.value)
            }
            HttpResult.Unauthorized -> {
                clearLink(app, needsRelink = true)
                Result.failure(IllegalStateException("Retroshelf rejected the link. Link again"))
            }
            is HttpResult.HttpError -> Result.failure(IllegalStateException(result.message))
            HttpResult.NetworkError -> Result.failure(IllegalStateException("Could not register this handheld with Retroshelf"))
        }
    }

    suspend fun unlink(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val token = loadToken(app)
        val clientId = statePrefs(app).getString(KEY_CLIENT_ID, null)
        if (!token.isNullOrBlank() && !clientId.isNullOrBlank()) {
            post(
                "/api/syncClient/unlink",
                JSONObject().put("syncClientId", clientId),
                token = token,
                authenticated = true,
            )
        }
        clearLink(app, needsRelink = false)
    }

    /**
     * Called from [LauncherRepository.endPlaySession] after a tracked
     * session folds. Only real games with a duration of at least one
     * second are queued.
     */
    suspend fun onPlaySessionEnded(
        context: Context,
        session: PlaySession,
        playedMs: Long,
        games: List<GameEntry>,
    ) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (!initialized) init(app)
        if (!isLinked(app)) return@withContext
        val duration = (playedMs / 1000L).coerceAtLeast(0L)
        if (duration < 1L) return@withContext
        val queued = buildQueuedSession(app, session, duration, games) ?: return@withContext
        enqueue(app, queued)
        markStatus(app, queued.targetKey, queued.romPath, queued.devicePlayedAt, MatchStatus.PENDING, emptyList())
        if (statePrefs(app).getBoolean(KEY_AUTO_SYNC, true)) {
            flush(app, force = false)
        }
    }

    fun statusFor(targetKey: String): MatchStatus? = _statusByTarget.value[targetKey]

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

    private suspend fun flush(context: Context, force: Boolean) {
        if (!isLinked(context)) return
        if (!force && !statePrefs(context).getBoolean(KEY_AUTO_SYNC, true)) return
        if (!isOnline(context) && !force) return
        syncMutex.withLock {
            if (!isLinked(context)) return
            _state.value = _state.value.copy(syncing = true)
            try {
                refreshPendingResults(context)
                while (true) {
                    val queue = loadQueue(context)
                    if (queue.isEmpty()) break
                    val batch = queue.take(BATCH_SIZE)
                    val hasMore = queue.size > batch.size
                    val token = loadToken(context) ?: break
                    val clientId = statePrefs(context).getString(KEY_CLIENT_ID, null) ?: break
                    val sessions = JSONArray()
                    batch.forEach { sessions.put(it.toJson()) }
                    val body = JSONObject()
                        .put("syncClientId", clientId)
                        .put("deviceNow", System.currentTimeMillis() / 1000L)
                        .put("hasMore", hasMore)
                        .put("sessions", sessions)
                    when (val result = post("/api/syncClient/syncSessions", body, token, authenticated = true)) {
                        is HttpResult.Ok -> {
                            applySyncResults(context, batch, parseObject(result.body))
                            val remaining = loadQueue(context).filterNot { queued -> batch.any { it.id == queued.id } }
                            saveQueue(context, remaining)
                            statePrefs(context).edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
                            publish(context)
                        }
                        HttpResult.Unauthorized -> {
                            clearLink(context, needsRelink = true)
                            return
                        }
                        is HttpResult.HttpError, HttpResult.NetworkError -> return
                    }
                }
            } finally {
                publish(context)
                _state.value = _state.value.copy(syncing = false)
            }
        }
    }

    private suspend fun refreshPendingResults(context: Context) {
        val pendingIds = loadStatus(context)
            .filter { it.status == MatchStatus.PENDING }
            .flatMap { it.syncSessionIds }
            .distinct()
            .take(BATCH_SIZE)
        if (pendingIds.isEmpty()) return
        val token = loadToken(context) ?: return
        val clientId = statePrefs(context).getString(KEY_CLIENT_ID, null) ?: return
        val ids = JSONArray()
        pendingIds.forEach { ids.put(it) }
        val body = JSONObject().put("syncClientId", clientId).put("syncSessionIds", ids)
        when (val result = post("/api/syncClient/sessionResults", body, token, authenticated = true)) {
            is HttpResult.Ok -> {
                val results = parseObject(result.body)?.optJSONArray("results") ?: return
                val records = loadStatus(context).toMutableList()
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val status = parseStatus(item.optString("status"))
                    val romPath = item.optString("romPath")
                    val sessionId = item.optString("syncSessionId")
                    val index = records.indexOfFirst { rec ->
                        (sessionId.isNotBlank() && sessionId in rec.syncSessionIds) ||
                            (romPath.isNotBlank() && rec.romPath == romPath && rec.status == MatchStatus.PENDING)
                    }
                    if (index >= 0) records[index] = records[index].copy(status = status)
                }
                saveStatus(context, records)
            }
            HttpResult.Unauthorized -> clearLink(context, needsRelink = true)
            else -> Unit
        }
    }

    private fun applySyncResults(context: Context, batch: List<QueuedSession>, json: JSONObject?) {
        val results = json?.optJSONArray("results")
        val records = loadStatus(context).toMutableList()
        batch.forEach { queued ->
            var status = MatchStatus.PENDING
            var ids = emptyList<String>()
            if (results != null) {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    if (item.optString("romPath") == queued.romPath) {
                        status = parseStatus(item.optString("status"))
                        ids = jsonStringList(item.optJSONArray("syncSessionIds"))
                        break
                    }
                }
            }
            val existing = records.indexOfFirst {
                it.targetKey == queued.targetKey && it.devicePlayedAt == queued.devicePlayedAt && it.romPath == queued.romPath
            }
            val record = StatusRecord(queued.targetKey, queued.romPath, queued.devicePlayedAt, status, ids)
            if (existing >= 0) records[existing] = record else records.add(0, record)
        }
        saveStatus(context, records.take(MAX_STATUS))
    }

    private suspend fun buildQueuedSession(
        context: Context,
        session: PlaySession,
        duration: Long,
        games: List<GameEntry>,
    ): QueuedSession? {
        val started = session.startedEpochMs / 1000L
        val target = session.targetKey
        if (target.startsWith("game:")) {
            val game = games.firstOrNull { it.id == target.removePrefix("game:") } ?: return null
            val romPath = romPathFor(game)
            val platform = platformSlug(game.system)
            val steamAppId = game.launchSpec?.takeIf { it.startsWith("steam:") }?.removePrefix("steam:")
                ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                ?: game.id.takeIf { game.system == GameSystem.PC && it.all(Char::isDigit) }
            val emulatorPkg = session.packageName?.takeIf { it.isNotBlank() }
            val core = if (emulatorPkg != null && emulatorPkg.contains("retroarch")) {
                EmulatorLaunch.retroArchCore(game.system)
            } else null
            val hash = if (game.system.isRomSystem) hashRom(context, game.fileUri) else null
            return QueuedSession(
                id = UUID.randomUUID().toString(),
                targetKey = target,
                romPath = romPath,
                duration = duration,
                devicePlayedAt = started,
                romName = game.title.takeIf { it.isNotBlank() },
                platformHint = platform,
                platform = platform,
                emulator = emulatorPkg,
                core = core,
                steamAppId = steamAppId,
                romHash = hash,
            )
        }
        if (target.startsWith("app:")) {
            val pkg = target.removePrefix("app:")
            if (pkg.isBlank() || isLauncherOrEmulator(pkg)) return null
            val label = runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull()
            return QueuedSession(
                id = UUID.randomUUID().toString(),
                targetKey = target,
                romPath = pkg,
                duration = duration,
                devicePlayedAt = started,
                romName = label?.takeIf { it.isNotBlank() },
                platformHint = "android",
                platform = "android",
                emulator = null,
            )
        }
        return null
    }

    private fun romPathFor(game: GameEntry): String {
        val uri = game.fileUri
        if (!uri.isNullOrBlank()) {
            EmulatorLaunch.safToPath(uri)?.let { return it }
            if (uri.startsWith("/")) return uri
            return uri
        }
        return game.title.ifBlank { game.id }
    }

    private fun platformSlug(system: GameSystem): String = when (system) {
        GameSystem.SWITCH -> "switch"
        GameSystem.PS2 -> "ps2"
        GameSystem.PSP -> "psp"
        GameSystem.GAMECUBE -> "gc"
        GameSystem.WII -> "wii"
        GameSystem.PS1 -> "psx"
        GameSystem.N64 -> "n64"
        GameSystem.GBA -> "gba"
        GameSystem.DS -> "nds"
        GameSystem.N3DS -> "3ds"
        GameSystem.DREAMCAST -> "dc"
        GameSystem.SATURN -> "saturn"
        GameSystem.PS3 -> "ps3"
        GameSystem.XBOX360 -> "xbox360"
        GameSystem.WIIU -> "wiiu"
        GameSystem.XBOX -> "xbox"
        GameSystem.PSVITA -> "psvita"
        GameSystem.NES -> "nes"
        GameSystem.SNES -> "snes"
        GameSystem.GB -> "gb"
        GameSystem.GBC -> "gbc"
        GameSystem.GENESIS -> "genesis"
        GameSystem.MASTER_SYSTEM -> "mastersystem"
        GameSystem.GAME_GEAR -> "gamegear"
        GameSystem.ATARI2600 -> "atari2600"
        GameSystem.NEOGEO -> "neogeo"
        GameSystem.ARCADE -> "arcade"
        GameSystem.PCENGINE -> "pcengine"
        GameSystem.SEGACD -> "segacd"
        GameSystem.SEGA32X -> "sega32x"
        GameSystem.NGPC -> "ngp"
        GameSystem.WONDERSWAN -> "wonderswan"
        GameSystem.C64 -> "c64"
        GameSystem.MSX -> "msx"
        GameSystem.PC -> "pc"
        GameSystem.PS4 -> "ps4"
        GameSystem.PS5 -> "ps5"
        GameSystem.ATARI7800 -> "atari7800"
        GameSystem.ATARI_LYNX -> "atarilynx"
        GameSystem.ATARI_JAGUAR -> "atarijaguar"
        GameSystem.VIRTUAL_BOY -> "virtualboy"
        GameSystem.POKEMON_MINI -> "pokemini"
        GameSystem.THREEDO -> "3do"
        GameSystem.NEOGEO_CD -> "neogeocd"
        GameSystem.DOS -> "dos"
        GameSystem.MAC -> "mac"
    }

    private fun isLauncherOrEmulator(pkg: String): Boolean {
        if (isPcFrontEnd(pkg)) return true
        val haystack = pkg.lowercase()
        return listOf(
            "retroarch", "ppsspp", "dolphin", "aethersx2", "armsx2", "armsx3",
            "duckstation", "melonds", "mupen64", "eden", "sudachi", "azahar",
            "citra", "flycast", "yaba", "cemu", "vita3k", "xendroid", "x360",
            "hakux", "haku_x", "mame", "snes9x", "md.emu", "mdemu", "stella",
            "nestopia", "mgba", "drastic", "nethersx2", "lime3ds",
            "bachata", "capyps5", "machlator", "magicbox", "lynxemu", "lemuroid",
        ).any { it in haystack }
    }

    private fun hashRom(context: Context, fileUri: String?): String? {
        if (fileUri.isNullOrBlank()) return null
        return runCatching {
            val path = EmulatorLaunch.safToPath(fileUri) ?: fileUri.takeIf { it.startsWith("/") }
            if (path != null) {
                val file = File(path)
                if (!file.isFile || !file.canRead()) return@runCatching hashUri(context, fileUri)
                if (file.length() > MAX_HASH_BYTES) return@runCatching null
                file.inputStream().use { md5Hex(it) }.takeIf { it.isNotBlank() }
            } else {
                hashUri(context, fileUri)
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun hashUri(context: Context, fileUri: String): String? {
        val uri = Uri.parse(fileUri)
        val size = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull() ?: -1L
        if (size > MAX_HASH_BYTES) return null
        return context.contentResolver.openInputStream(uri)?.use { md5Hex(it) }?.takeIf { it.isNotBlank() }
    }

    private fun md5Hex(input: java.io.InputStream): String {
        val digest = MessageDigest.getInstance("MD5")
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_HASH_BYTES) return ""
            digest.update(buf, 0, read)
        }
        return digest.digest().joinToString("") { b -> "%02x".format(b) }
    }

    private fun fingerprint(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        val source = androidId.ifBlank {
            val prefs = statePrefs(context)
            prefs.getString(KEY_FINGERPRINT_FALLBACK, null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_FINGERPRINT_FALLBACK, it).apply()
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { b -> "%02x".format(b) }
    }

    private fun deviceHint(): String =
        Build.MODEL?.takeIf { it.isNotBlank() } ?: Build.DEVICE.orEmpty()

    private fun enqueue(context: Context, session: QueuedSession) {
        val queue = loadQueue(context).toMutableList()
        queue.add(session)
        saveQueue(context, queue)
        publish(context)
    }

    private fun markStatus(
        context: Context,
        targetKey: String,
        romPath: String,
        devicePlayedAt: Long,
        status: MatchStatus,
        ids: List<String>,
    ) {
        val records = loadStatus(context).toMutableList()
        records.add(0, StatusRecord(targetKey, romPath, devicePlayedAt, status, ids))
        saveStatus(context, records.take(MAX_STATUS))
    }

    private fun publish(context: Context) {
        val prefs = statePrefs(context)
        val linked = isLinked(context)
        _state.value = LinkState(
            linked = linked,
            deviceName = prefs.getString(KEY_DEVICE_NAME, null),
            deviceManufacturer = prefs.getString(KEY_DEVICE_MFR, null),
            autoSync = prefs.getBoolean(KEY_AUTO_SYNC, true),
            lastSyncMs = prefs.getLong(KEY_LAST_SYNC, 0L),
            pendingCount = loadQueue(context).size,
            needsRelink = prefs.getBoolean(KEY_NEEDS_RELINK, false),
            syncing = _state.value.syncing,
        )
        val latest = linkedMapOf<String, MatchStatus>()
        loadStatus(context).forEach { rec ->
            if (rec.targetKey !in latest) latest[rec.targetKey] = rec.status
        }
        loadQueue(context).forEach { queued ->
            latest[queued.targetKey] = MatchStatus.PENDING
        }
        _statusByTarget.value = latest
    }

    private fun clearLink(context: Context, needsRelink: Boolean) {
        tokenPrefs(context)?.edit()?.remove(KEY_TOKEN)?.apply()
        statePrefs(context).edit()
            .remove(KEY_CLIENT_ID)
            .remove(KEY_DEVICE_NAME)
            .remove(KEY_DEVICE_MFR)
            .putBoolean(KEY_NEEDS_RELINK, needsRelink)
            .apply()
        publish(context)
        if (needsRelink) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Retroshelf link expired. Link again in Settings.", Toast.LENGTH_LONG).show()
            }
        }
    }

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
        Log.w(TAG, "encrypted Retroshelf store unavailable: ${it.message}")
    }.getOrNull()

    private fun statePrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    private fun loadQueue(context: Context): List<QueuedSession> {
        val raw = statePrefs(context).getString(KEY_QUEUE, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val romPath = obj.optString("romPath")
                if (romPath.isBlank()) continue
                add(
                    QueuedSession(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        targetKey = obj.optString("targetKey"),
                        romPath = romPath,
                        duration = obj.optLong("duration"),
                        devicePlayedAt = obj.optLong("devicePlayedAt"),
                        romName = obj.optString("romName").takeIf { it.isNotBlank() },
                        platformHint = obj.optString("platformHint").takeIf { it.isNotBlank() },
                        platform = obj.optString("platform").takeIf { it.isNotBlank() },
                        emulator = obj.optString("emulator").takeIf { it.isNotBlank() },
                        core = obj.optString("core").takeIf { it.isNotBlank() },
                        steamAppId = obj.optString("steamAppId").takeIf { it.isNotBlank() },
                        romHash = obj.optString("romHash").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
    }

    private fun saveQueue(context: Context, queue: List<QueuedSession>) {
        val array = JSONArray()
        queue.forEach { array.put(it.toJson(includeLocal = true)) }
        statePrefs(context).edit().putString(KEY_QUEUE, array.toString()).apply()
    }

    private fun loadStatus(context: Context): List<StatusRecord> {
        val raw = statePrefs(context).getString(KEY_STATUS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(
                    StatusRecord(
                        targetKey = obj.optString("targetKey"),
                        romPath = obj.optString("romPath"),
                        devicePlayedAt = obj.optLong("devicePlayedAt"),
                        status = parseStatus(obj.optString("status")),
                        syncSessionIds = jsonStringList(obj.optJSONArray("syncSessionIds")),
                    )
                )
            }
        }
    }

    private fun saveStatus(context: Context, records: List<StatusRecord>) {
        val array = JSONArray()
        records.forEach { rec ->
            val ids = JSONArray()
            rec.syncSessionIds.forEach { ids.put(it) }
            array.put(
                JSONObject()
                    .put("targetKey", rec.targetKey)
                    .put("romPath", rec.romPath)
                    .put("devicePlayedAt", rec.devicePlayedAt)
                    .put("status", rec.status.name.lowercase())
                    .put("syncSessionIds", ids)
            )
        }
        statePrefs(context).edit().putString(KEY_STATUS, array.toString()).apply()
        publish(context)
    }

    private fun QueuedSession.toJson(includeLocal: Boolean = false): JSONObject {
        val json = JSONObject()
            .put("romPath", romPath)
            .put("duration", duration)
            .put("devicePlayedAt", devicePlayedAt)
        romName?.let { json.put("romName", it) }
        platformHint?.let { json.put("platformHint", it) }
        platform?.let { json.put("platform", it) }
        emulator?.let { json.put("emulator", it) }
        core?.let { json.put("core", it) }
        steamAppId?.let { json.put("steamAppId", it) }
        romHash?.takeIf { it.isNotBlank() }?.let { json.put("romHash", it) }
        if (includeLocal) {
            json.put("id", id)
            json.put("targetKey", targetKey)
        }
        return json
    }

    private fun parseStatus(raw: String): MatchStatus = when (raw.lowercase()) {
        "matched" -> MatchStatus.MATCHED
        "unmatched" -> MatchStatus.UNMATCHED
        "skipped" -> MatchStatus.SKIPPED
        else -> MatchStatus.PENDING
    }

    private fun jsonStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                array.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }

    private fun tokenError(error: String): TokenPoll = when (error) {
        "authorization_pending" -> TokenPoll.Pending
        "slow_down" -> TokenPoll.SlowDown
        "access_denied" -> TokenPoll.Stopped("Link declined. You can try again with a new code")
        "expired_token" -> TokenPoll.Stopped("This code expired. Request a new one")
        "invalid_grant" -> TokenPoll.Stopped("This code is no longer valid. Request a new one")
        else -> if (error.isBlank()) TokenPoll.Pending else TokenPoll.Stopped(error)
    }

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data class HttpError(val code: Int, val body: String, val message: String) : HttpResult
        data object Unauthorized : HttpResult
        data object NetworkError : HttpResult
    }

    private fun post(path: String, body: JSONObject, token: String?, authenticated: Boolean): HttpResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("$BASE_URL$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (authenticated && !token.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("X-RetroShelf-Client-Version", "Rift/${BuildConfig.VERSION_NAME}")
                }
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            when {
                code == 401 -> HttpResult.Unauthorized
                code in 200..299 -> HttpResult.Ok(text)
                else -> HttpResult.HttpError(code, text, parseObject(text)?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "Retroshelf returned $code")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Retroshelf request failed: ${e.message}")
            HttpResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseObject(raw: String): JSONObject? =
        runCatching { JSONObject(raw) }.getOrNull()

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
                if (isLinked(context)) scope.launch { flush(context, force = false) }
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
