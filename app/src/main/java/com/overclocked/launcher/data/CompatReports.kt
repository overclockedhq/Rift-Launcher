package com.overclocked.launcher.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.overclocked.launcher.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * One-tap compatibility reports for Nexus. Offline or a missing
 * endpoint queues the payload; nothing here crashes the launcher.
 */
object CompatReports {
    const val ENDPOINT = "https://overclockedhq.com/api/rift/compat-report"
    const val MIN_SESSION_MINUTES = 10
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    data class Draft(
        val gameId: String,
        val game: String,
        val platform: String,
        val emulatorLabel: String,
        val packageName: String?,
        val fileUri: String?,
        val sessionMinutes: Int,
        val fps: SessionFpsMath.Summary?,
        val manual: Boolean,
    )

    data class Prepared(
        val draft: Draft,
        val siteEmulator: String,
        val version: String,
        val device: String,
        val soc: String,
        val ram: String,
        val gpu: String,
        val os: String,
        val driver: String,
        val driverChoices: List<String>,
        val settings: Map<String, String>,
        /** pulled_per_game | pulled_global | unknown */
        val settingsSource: String = "unknown",
        val needsFolder: String?,
        val fpsAvg: Double?,
        val fpsPeak: Double?,
        val fpsLow: Double?,
    )

    sealed interface Prompt {
        data object Hidden : Prompt
        data class Ask(
            val prepared: Prepared,
            val restoreRating: String? = null,
            val restoreNotes: String = "",
            val restoreDriver: String? = null,
        ) : Prompt
        data class SignIn(val game: String) : Prompt
        data class Status(
            val message: String,
            val kind: StatusKind = StatusKind.SENT,
            val game: String = "",
            val rating: String? = null,
            val emulator: String = "",
            val notes: String = "",
            val prepared: Prepared? = null,
            val driver: String = "",
        ) : Prompt
    }

    enum class StatusKind { SENT, QUEUED, INVALID }

    private val _prompt = MutableStateFlow<Prompt>(Prompt.Hidden)
    val prompt: StateFlow<Prompt> = _prompt
    @Volatile private var promptEpoch = 0

    @Volatile private var lastSession: Draft? = null
    @Volatile private var active: Draft? = null

    fun init(context: Context) {
        scope.launch { flush(context.applicationContext) }
    }

    fun onSessionStarted(
        context: Context,
        gameId: String,
        game: String,
        platform: String,
        emulatorLabel: String,
        packageName: String?,
        fileUri: String?,
    ) {
        SessionFpsRecorder.start(context)
        active = Draft(gameId, game, platform, emulatorLabel, packageName, fileUri, 0, null, false)
    }

    fun onSessionEnded(context: Context, sessionMinutes: Int, linked: Boolean) {
        val fps = SessionFpsRecorder.stop()
        val draft = active?.copy(sessionMinutes = sessionMinutes, fps = fps) ?: return
        active = null
        lastSession = draft
        if (!linked) return
        if (!CompatReportStore.promptsEnabled(context) || CompatReportStore.neverAsk(context)) return
        if (sessionMinutes < MIN_SESSION_MINUTES) return
        val site = EmulatorSettingsReader.siteName(draft.emulatorLabel, draft.packageName)
        if (CompatReportStore.alreadyReported(context, draft.gameId, site)) return
        scope.launch {
            val prepared = prepare(context, draft)
            _prompt.value = Prompt.Ask(prepared)
        }
    }

    fun openManual(context: Context, draft: Draft, linked: Boolean) {
        if (!linked) {
            _prompt.value = Prompt.SignIn(draft.game)
            return
        }
        val withFps = draft.copy(fps = draft.fps ?: lastSession?.takeIf { it.gameId == draft.gameId }?.fps, manual = true)
        scope.launch {
            deviceAccessEnabled = deviceAccessEnabled
            _prompt.value = Prompt.Ask(prepare(context, withFps))
        }
    }

    fun dismiss() {
        promptEpoch++
        _prompt.value = Prompt.Hidden
    }

    fun submitAsync(
        context: Context,
        prepared: Prepared,
        rating: String,
        driver: String,
        manualFps: Double?,
        notes: String,
        settingsOverride: Map<String, String>? = null,
        settingsSource: String? = null,
    ) {
        val epoch = promptEpoch
        scope.launch { submit(context, prepared, rating, driver, manualFps, notes, epoch, settingsOverride, settingsSource) }
    }

    fun backToReport(prepared: Prepared, rating: String?, notes: String, driver: String) {
        promptEpoch++
        _prompt.value = Prompt.Ask(prepared, rating, notes, driver)
    }

    fun dontAskAgain(context: Context) {
        CompatReportStore.setNeverAsk(context, true)
        CompatReportStore.setPromptsEnabled(context, false)
        dismiss()
    }

    suspend fun submit(
        context: Context,
        prepared: Prepared,
        rating: String,
        driver: String,
        manualFps: Double?,
        notes: String = "",
        epoch: Int = promptEpoch,
        settingsOverride: Map<String, String>? = null,
        settingsSource: String? = null,
    ) {
        val cleanNotes = CompatReportNotes.forPayload(notes)
        val body = payload(prepared, rating, driver, manualFps, cleanNotes, settingsOverride, settingsSource)
        CompatReportStore.setLastDriver(context, prepared.siteEmulator, driver)
        val result = post(context, body)
        when (result) {
            PostResult.OK -> {
                CompatReportStore.markReported(context, prepared.draft.gameId, prepared.siteEmulator)
                publish(epoch, Prompt.Status("Report sent", StatusKind.SENT, prepared.draft.game, rating, prepared.siteEmulator, cleanNotes, prepared, driver))
            }
            PostResult.QUEUED -> {
                CompatReportStore.enqueue(context, body)
                CompatReportStore.markReported(context, prepared.draft.gameId, prepared.siteEmulator)
                publish(epoch, Prompt.Status("Saved. Rift will send this when Nexus is reachable", StatusKind.QUEUED, prepared.draft.game, rating, prepared.siteEmulator, cleanNotes, prepared, driver))
            }
            PostResult.AUTH -> publish(epoch, Prompt.SignIn(prepared.draft.game))
            PostResult.INVALID -> publish(
                epoch,
                Prompt.Status("Could not send that report", StatusKind.INVALID, prepared.draft.game, rating, prepared.siteEmulator, cleanNotes, prepared, driver),
            )
        }
    }

    private fun publish(epoch: Int, prompt: Prompt) {
        if (epoch == promptEpoch) _prompt.value = prompt
    }

    suspend fun flush(context: Context) = withContext(Dispatchers.IO) {
        val token = Ochq.accessToken(context) ?: return@withContext
        val queued = CompatReportStore.queue(context)
        if (queued.length() == 0) return@withContext
        val kept = org.json.JSONArray()
        for (i in 0 until queued.length()) {
            val body = queued.optJSONObject(i) ?: continue
            when (post(context, body, token)) {
                PostResult.OK -> Unit
                else -> kept.put(body)
            }
        }
        CompatReportStore.replaceQueue(context, kept)
    }

    private suspend fun prepare(context: Context, draft: Draft): Prepared = withContext(Dispatchers.IO) {
        val snap = DeviceInfo.snapshot(context)
        val deviceAccess = deviceAccessEnabled
        val read = EmulatorSettingsReader.read(context, draft.emulatorLabel, draft.packageName, draft.fileUri, deviceAccess, draft.platform)
        val drivers = DriverLibrary.all(context)
        val hint = read.driverHint
        val last = CompatReportStore.lastDriver(context, read.siteEmulator)
        val recent = DriverLibrary.mostRecentRift(context)?.label
        val driver = when {
            !hint.isNullOrBlank() -> drivers.firstOrNull { hint.contains(it.fileName, true) || it.label.contains(hint, true) }?.label
                ?: hint
            !last.isNullOrBlank() -> last
            !recent.isNullOrBlank() -> recent
            else -> "Stock"
        }
        val choices = buildList {
            add("Stock")
            addAll(drivers.map { it.label })
            add("Other")
        }.distinct()
        Prepared(
            draft = draft,
            siteEmulator = read.siteEmulator,
            version = read.version,
            device = snap.deviceName,
            soc = snap.chip,
            ram = formatGb(snap.ramTotalBytes),
            gpu = snap.gpu.orEmpty(),
            os = "Android ${snap.androidRelease}",
            driver = driver,
            driverChoices = choices,
            settings = read.settings,
            settingsSource = read.source,
            needsFolder = read.needsFolder,
            fpsAvg = draft.fps?.avg,
            fpsPeak = draft.fps?.peak,
            fpsLow = draft.fps?.low,
        )
    }

    @Volatile var deviceAccessEnabled: Boolean = false

    private fun payload(prepared: Prepared, rating: String, driver: String, manualFps: Double?, notes: String, settingsOverride: Map<String, String>? = null, settingsSource: String? = null): JSONObject {
        val settings = JSONObject()
        (settingsOverride ?: prepared.settings).entries.take(30).forEach { (k, v) ->
            if (k.matches(Regex("^[a-z_]{1,30}$"))) settings.put(k, v.take(200))
        }
        // "Don't know settings": honest marker, no fake values.
        // Rating + comment always send; driver stays separate.
        val source = settingsSource ?: prepared.settingsSource
        if (source == CompatSettingSchemas.UNKNOWN) settings.put("settings_known", "unknown")
        if (driver.isNotBlank() && !settings.has("gpu_driver") && prepared.siteEmulator != "RetroArch") {
            settings.put("gpu_driver", EmulatorSettingsParse.classifyDriver(driver).take(200))
        }
        val fpsAvg = prepared.fpsAvg ?: manualFps
        return JSONObject()
            .put("game", prepared.draft.game.take(200))
            .put("game_ver", "")
            .put("platform", prepared.draft.platform)
            .put("device", prepared.device)
            .put("soc", prepared.soc)
            .put("ram", prepared.ram)
            .put("gpu", prepared.gpu)
            .put("os", prepared.os)
            .put("emulator", prepared.siteEmulator)
            .put("version", prepared.version)
            .put("driver", driver.take(200))
            .put("rating", rating)
            .put("fps_avg", fpsAvg ?: JSONObject.NULL)
            .put("fps_peak", prepared.fpsPeak ?: JSONObject.NULL)
            .put("fps_low", prepared.fpsLow ?: JSONObject.NULL)
            .put("session_minutes", prepared.draft.sessionMinutes)
            .put("notes", notes)
            .put("settings", settings)
            .put("settings_source", source)
    }

    private enum class PostResult { OK, QUEUED, AUTH, INVALID }

    private fun post(context: Context, body: JSONObject, tokenOverride: String? = null): PostResult {
        val token = tokenOverride ?: Ochq.accessToken(context) ?: return PostResult.AUTH
        if (!online(context)) return PostResult.QUEUED
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("X-Rift-Client-Version", "Rift/${BuildConfig.VERSION_NAME}")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            when (connection.responseCode) {
                in 200..299 -> PostResult.OK
                401 -> PostResult.AUTH
                400 -> PostResult.INVALID
                404, 429, 503 -> PostResult.QUEUED
                else -> PostResult.QUEUED
            }
        } catch (_: Exception) {
            PostResult.QUEUED
        } finally {
            connection?.disconnect()
        }
    }

    private fun online(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
