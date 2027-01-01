package com.overclocked.launcher.controlcenter

import android.app.ActivityManager
import android.view.KeyEvent
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.lifecycleScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.OdinControl.Key

/** Owns the panel state and performs every action (device writes off the main thread, with read-back). */
class ControlCenterController(
    appContext: Context,
    private val scope: kotlinx.coroutines.CoroutineScope,
    /** Closes whatever hosts the panel (the overlay window, or the legacy activity inside the launcher). */
    private val closeHost: () -> Unit,
    private val onWindowChanged: () -> Unit,
) : CcActions() {
    private val ctx: Context = appContext.applicationContext
    private val repo = CcRepository(ctx)
    private val stats = LiveStats(ctx)
    private val isAyn = OdinControl.isAyn(ctx)
    private var editSnapshot: CcConfig? = null
    private var messageJob: Job? = null
    private var askedWritePermission = false
    private var torchOn = false
    private var torchId: String? = null
    private val failedTiles = mutableSetOf<TileId>()

    private val host = OverlayRuntime.host(ctx)

    var ui by mutableStateOf(CcUi(isAyn = isAyn, launcherAccent = initialLauncherAccent()))
        private set

    /** First-frame accent: a quick blocking DataStore read, so the panel never flashes the old saved color. */
    private fun initialLauncherAccent(): Long? = runCatching {
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeoutOrNull(400) { host.accentArgb.first() }
        }?.let { it.toLong() and 0xFFFFFFFFL }
    }.getOrNull()

    /** Tile under controller focus (for Y-hold drag, A = done, X = remove in edit mode). */
    var focusedTile: TileId? = null

    /** v0.3.2: the controller layout from Launcher Settings, for the button glyphs. */
    var controllerType by mutableStateOf(CcControllerType.XBOX_360)
        private set

    fun start() {
        // v0.4.2: keep the FPS frame counter warm so the meter shows a
        // value the moment the panel opens (a no-op once started).
        FpsSampler.start()
        startClusterObserver()
        scope.launch { host.accentArgb.collect { argb -> ui = ui.copy(launcherAccent = (argb.toLong() and 0xFFFFFFFFL)) } }
        // Dec 16: the panel reads Rift's Settings transparency + Solid tiles instead of its own glass slider.
        scope.launch { host.tileOpacity.collect { o -> ui = ui.copy(launcherTileOpacity = o) } }
        scope.launch { host.solidTiles.collect { s -> ui = ui.copy(solidTiles = s) } }
        scope.launch { host.sessionLabel.collect { s -> ui = ui.copy(sessionLabel = s) } }
        scope.launch { host.glassTheme.collect { g -> CcRefreshFlags.glass = g } }
        scope.launch { host.uiScale.collect { s -> CcRefreshFlags.uiSize = s.coerceAtLeast(0.1f) } }
        scope.launch { host.reduceEffects.collect { r -> CcRefreshFlags.reduceMotion = r } }
        scope.launch { CcPanelState.overlayOptions.collect { o -> ui = ui.copy(overlayOptionsOpen = o); if (o) { CcPanelState.clearOverlayOptions(); scope.launch { kotlinx.coroutines.delay(1500); ui = ui.copy(overlayOptionsOpen = false) } } } }
        scope.launch {
            host.radioState.collect { st ->
                ui = ui.copy(
                    radioTitle = st.title,
                    radioArtist = st.artist,
                    radioPlaying = st.playing,
                )
            }
        }
        // Radio progress for the Radio tile's bar, polled while the panel lives.
        scope.launch {
            while (true) {
                val f = host.radioProgress()
                if (f != ui.radioProgress) ui = ui.copy(radioProgress = f)
                kotlinx.coroutines.delay(1000)
            }
        }
        scope.launch { host.controllerType.collect { controllerType = it } }
        scope.launch {
            val first = repo.config.first()
            if (!first.gamesSeeded) seedGames()
            repo.config.collect { cfg ->
                if (editSnapshot == null) setConfig(cfg)
                // Odin fix: Alerts (NOTIFICATIONS) is new in the redesign default and older saved tile
                // lists never had it. Offer it once; tilesMigrated remembers that, so removing it sticks.
                if ("NOTIFICATIONS" !in cfg.tilesMigrated) {
                    scope.launch {
                        repo.update { c ->
                            if ("NOTIFICATIONS" in c.tilesMigrated) c
                            else c.copy(tiles = if ("NOTIFICATIONS" in c.tiles) c.tiles else c.tiles + "NOTIFICATIONS", tilesMigrated = c.tilesMigrated + "NOTIFICATIONS")
                        }
                    }
                }
            }
        }
        scope.launch {
            while (isActive) {
                val s = withContext(Dispatchers.IO) { runCatching { stats.sample() }.getOrNull() }
                // 0.5.6: the Thermals home widget's "peak this session"
                // tracks from every sampler, not just its own loop.
                ThermalsTracker.recordSensors(s?.cpuTemp, s?.gpuTemp, batteryTemp = null)
                ui = ui.copy(stats = s ?: ui.stats, clock = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()))
                delay(2000)
            }
        }
        // v0.3.3: compute first, THEN copy. `ui.copy(x = withContext(..))` read `ui`
        // before suspending and wrote that stale snapshot back afterwards, which
        // silently reverted the launcher accent (and any config change) whenever
        // the usage-stats lookup finished after them. That was the "control center
        // only sometimes follows the accent" bug.
        scope.launch {
            val playing = withContext(Dispatchers.IO) { nowPlaying() }
            ui = ui.copy(nowPlaying = playing)
        }
        registerTorch()
        refresh()
    }

    private fun setConfig(cfg: CcConfig) {
        val prevSide = ui.config.side; val prevWidth = ui.config.width
        ui = ui.copy(config = cfg, tiles = tilesFor(cfg), addable = addableFor(cfg), wifiSsid = wifiSsid)
        if (cfg.side != prevSide || cfg.width != prevWidth) onWindowChanged()
    }

    private suspend fun seedGames() {
        val pm = ctx.packageManager
        val candidates = listOf(
            GameProfile("dev.eden.eden_emulator", "Eden", "Switch emulation", "SW", 0xFFE60012, Preset.MAX_POWER.name),
            GameProfile("com.droiddeck", "DroidDeck", "PC titles", "ST", 0xFF1B2838, Preset.BALANCED.name),
        ).filter { g -> runCatching { pm.getPackageInfo(g.pkg, 0) }.isSuccess }
        repo.update { it.copy(games = candidates, gamesSeeded = true) }
    }

    private fun nowPlaying(): String? = runCatching {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 3_600_000, now)
        val home = ctx.packageName
        // v0.3.3: Now Playing only reports GAMES, honoring the per-app Game/App override.
        val overrides = kotlinx.coroutines.runBlocking { host.appGameOverrides() }
        val pick = stats.filter { it.packageName != home && it.lastTimeUsed > 0 && it.totalTimeInForeground > 0 }
            .filter { s ->
                val ai = runCatching { ctx.packageManager.getApplicationInfo(s.packageName, 0) }.getOrNull()
                overrides[s.packageName] ?: (
                    ai != null && ai.category == android.content.pm.ApplicationInfo.CATEGORY_GAME ||
                        s.packageName in ui.config.games.map { it.pkg }
                    )
            }
            .maxByOrNull { it.lastTimeUsed } ?: return@runCatching null
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pick.packageName, 0)).toString()
    }.getOrNull()

    // ------------------------------------------------------------ reads

    fun refresh() {
        refreshCluster()
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                val cr = ctx.contentResolver
                val bright = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)
                val am = ctx.getSystemService(AudioManager::class.java)
                val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                Triple(bright, vol, OdinControl.readInt(ctx, Key.PERF_MODE) to OdinControl.readInt(ctx, Key.FAN_MODE))
            }
            ui = ui.copy(
                brightness = r.first, volume = r.second,
                perf = if (isAyn) r.third.first else null, fan = if (isAyn) r.third.second else null,
                tiles = tilesFor(ui.config),
            )
        }
    }

    // ------------------------------------------------------------ ClusterTune (build 34)

    private var clusterJob: Job? = null
    private var clusterObserver: android.database.ContentObserver? = null

    /** Re-reads ClusterTune's state. Never throws; the first call can wait for ClusterTune's one-time approval. */
    private fun refreshCluster() {
        if (ui.config.hidden(CcSection.CLUSTER)) return
        clusterJob?.cancel()
        clusterJob = scope.launch {
            val next = withContext(Dispatchers.IO) {
                runCatching {
                    when (val st = ClusterTune.detect(ctx)) {
                        ClusterTune.Status.NotInstalled -> ClusterUi(ClusterPhase.NOT_INSTALLED)
                        ClusterTune.Status.AccessPending -> ClusterUi(ClusterPhase.PENDING)
                        ClusterTune.Status.AccessDenied -> ClusterUi(ClusterPhase.DENIED)
                        is ClusterTune.Status.Unavailable -> ClusterUi(ClusterPhase.UNAVAILABLE, detail = st.reason)
                        is ClusterTune.Status.Ready -> ClusterUi(ClusterPhase.READY, mode = ClusterTune.currentDriveMode(ctx)?.ordinal)
                    }
                }.getOrElse { ClusterUi(ClusterPhase.UNAVAILABLE, detail = it.message) }
            }
            ui = ui.copy(cluster = next)
        }
    }

    private fun startClusterObserver() {
        if (clusterObserver != null) return
        clusterObserver = runCatching { ClusterTune.registerObserver(ctx) { refreshCluster() } }.getOrNull()
        scope.coroutineContext[Job]?.invokeOnCompletion {
            clusterObserver?.let { o -> runCatching { ctx.contentResolver.unregisterContentObserver(o) } }
            clusterObserver = null
        }
    }

    override fun clusterMode(index: Int) {
        val mode = ClusterTune.DriveMode.entries.getOrNull(index) ?: return
        scope.launch {
            val prev = ui.cluster
            ui = ui.copy(cluster = prev.copy(mode = index, failed = false))
            val res = withContext(Dispatchers.IO) { runCatching { ClusterTune.applyDriveMode(ctx, mode) }.getOrElse { ClusterTune.DriveModeResult.Failed(it.message) } }
            when (res) {
                ClusterTune.DriveModeResult.Applied -> say("${mode.label} applied.")
                ClusterTune.DriveModeResult.NotSupported -> { ui = ui.copy(cluster = prev.copy(failed = true)); say("ClusterTune has no ${mode.label} profile on this device.") }
                ClusterTune.DriveModeResult.NotInstalled -> ui = ui.copy(cluster = ClusterUi(ClusterPhase.NOT_INSTALLED))
                ClusterTune.DriveModeResult.AccessPending -> ui = ui.copy(cluster = ClusterUi(ClusterPhase.PENDING))
                ClusterTune.DriveModeResult.AccessDenied -> ui = ui.copy(cluster = ClusterUi(ClusterPhase.DENIED))
                is ClusterTune.DriveModeResult.Unavailable -> ui = ui.copy(cluster = ClusterUi(ClusterPhase.UNAVAILABLE, detail = res.reason))
                is ClusterTune.DriveModeResult.Failed -> { ui = ui.copy(cluster = prev.copy(failed = true)); say("ClusterTune would not apply ${mode.label}.") }
            }
            refreshCluster()
        }
    }

    /** Starting an Activity from the overlay can be refused by Android; then say how to open it by hand. */
    override fun openClusterTune() {
        val ok = runCatching { ClusterTune.openApp(ctx) }.getOrDefault(false)
        if (ok) closeHost() else say("Android would not open ClusterTune from here. Open it from the app list.")
    }

    override fun getClusterTune() {
        val ok = runCatching { ClusterTune.openInstallPage(ctx) }.getOrDefault(false)
        if (ok) closeHost() else say("Could not open the download page. Search GitHub for AurelioB ClusterTune.")
    }

    private fun tilesFor(cfg: CcConfig): List<TileUi> = cfg.tileIds.filter { !it.aynOnly || isAyn }.map { tileUi(it) }

    private fun addableFor(cfg: CcConfig): List<String> {
        val tiles = TileId.entries.filter { it !in cfg.tileIds && (!it.aynOnly || isAyn) }.map { it.name }
        val squares = if ("STATS" in cfg.hiddenSections) emptyList() else METER_KEYS.filter { cfg.meterHiddenKey(it) }
        return cfg.hiddenSections.filter { it != "TOGGLES" && it != "SLIDERS" && it != "VOLUME" && it != "OVERLAY_TOGGLE" } + squares + tiles
    }

    /** Dec 16: last Wi-Fi network name read, surfaced on CcUi for the tile's state line. */
    private var wifiSsid: String? = null

    /**
     * Dec 16: the connected network name, or null when it cannot be read (no location
     * permission: Android returns "<unknown ssid>"). Never throws.
     */
    @Suppress("DEPRECATION")
    private fun readSsid(): String? = runCatching {
        val raw = ctx.getSystemService(WifiManager::class.java).connectionInfo?.ssid?.trim('"')
        raw?.takeIf { it.isNotBlank() && !it.contains("unknown ssid", ignoreCase = true) && it != "0x" }
    }.getOrNull()

    /** Dec 16: hold A on the Wi-Fi or Bluetooth tile opens its list (the same settings the tap opens), falling back to system settings. */
    fun openTileList(id: TileId) {
        when (id) {
            TileId.WIFI -> runCatching { if (ControlCenterOverlay.isOpen) ControlCenterOverlay.close(); ctx.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { open(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            TileId.BLUETOOTH -> open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            TileId.STICK -> openStickDetail()
            else -> {}
        }
    }

    private fun tileUi(id: TileId): TileUi {
        val cr = ctx.contentResolver
        fun sys(name: String) = runCatching { Settings.System.getString(cr, name) }.getOrNull()
        val failed = id in failedTiles
        return when (id) {
            TileId.WIFI -> {
                val on = runCatching { ctx.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false)
                wifiSsid = if (on) readSsid() else null
                TileUi(id, id.label, on)
            }
            TileId.BLUETOOTH -> TileUi(id, id.label, runCatching { ctx.getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true }.getOrDefault(false))
            TileId.DND -> TileUi(id, id.label, ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL)
            TileId.AIRPLANE -> TileUi(id, id.label, Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1)
            TileId.BYPASS -> TileUi(id, id.label, OdinControl.readInt(ctx, Key.CHARGE_SEPARATION) == 1, failed = failed)
            TileId.XBOX -> {
                // Layout tile: temp_abxy_layout_mode 0 = Xbox, 1 = Odin, 2 = Off (controller disconnected).
                // The old on/off toggle maps straight onto Xbox (0) / Odin (1); nothing is stored by Rift.
                val v = OdinControl.readInt(ctx, Key.ABXY_LAYOUT)
                val choice = when (v) { 1 -> "Odin"; 2 -> "Off"; null -> "–"; else -> "Xbox" }
                TileUi(id, "Layout", v != 2 && v != null, failed = failed, stateText = choice)
            }
            TileId.TRIGGERS -> {
                val v = OdinControl.readInt(ctx, Key.TRIGGER_MODE)
                val l = when (v) { 0 -> "Analog"; 1 -> "Digital"; 2 -> "Both"; else -> "–" }
                TileUi(id, "Triggers · $l", v != null, failed = failed)
            }
            TileId.STICK -> {
                val on = OdinControl.read(ctx, Key.JOYSTICK_LIGHT)?.split(",")?.any { it.trim() == "1" } == true
                val c = runCatching { JoystickLight.read(ctx).color }.getOrNull()?.let { Color(0xFF000000.toInt() or it) }
                TileUi(id, id.label, on, glowRing = true, ringColor = c, failed = failed)
            }
            TileId.HZ120 -> TileUi(id, "120 Hz", (OdinControl.read(ctx, Key.PEAK_REFRESH)?.toFloatOrNull() ?: 60f) >= 119f, failed = failed)
            TileId.SCREENSHOT -> TileUi(id, id.label, false)
            TileId.FLASHLIGHT -> TileUi(id, id.label, torchOn)
            TileId.SCREEN_ON -> TileUi(id, id.label, runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT) }.getOrDefault(0) >= 30 * 60_000, failed = failed)
            TileId.VIBRATION -> TileUi(id, id.label, runCatching { Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED) }.getOrDefault(0) == 1, failed = failed)
            TileId.CHARGE_LIMIT -> TileUi(id, "Charge limit · soon", false)
            TileId.FPS -> TileUi(id, "Metrics overlay", MetricsOverlayService.running)
            TileId.NOTIFICATIONS -> TileUi(id, id.label, false)
            TileId.SCREEN_RECORD -> TileUi(id, if (ScreenRecordService.running) "Recording" else id.label, ScreenRecordService.running)
        }
    }

    // ------------------------------------------------------------ helpers

    private fun say(msg: String) {
        messageJob?.cancel()
        ui = ui.copy(message = msg)
        messageJob = scope.launch { delay(4500); ui = ui.copy(message = null) }
    }

    private fun open(intent: Intent) {
        // Odin fix: the control center overlay window (TYPE_ACCESSIBILITY_OVERLAY or
        // TYPE_APPLICATION_OVERLAY) sits above app activities, so a system panel or settings
        // screen launched from a tile opened behind it. Close the overlay first.
        if (ControlCenterOverlay.isOpen) ControlCenterOverlay.close()
        runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { say("This device has no screen for that setting.") }
    }

    private fun askWriteSettings() {
        say("Allow \u201cModify system settings\u201d for Rift, then try again.")
        if (!askedWritePermission) {
            askedWritePermission = true
            open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName)))
        }
    }

    /** Writes, reads back, and reports. Returns true on a verified write. */
    private suspend fun odin(vararg writes: Pair<Key, String>, tile: TileId? = null): Boolean {
        val results = withContext(Dispatchers.IO) { writes.map { (k, v) -> OdinControl.write(ctx, k, v) } }
        val ok = results.all { it.ok }
        if (tile != null) { if (ok) failedTiles.remove(tile) else failedTiles.add(tile) }
        if (!ok) {
            if (results.any { it.needsWritePermission }) askWriteSettings()
            else say("That setting didn't stick. The device refused the change.")
        }
        return ok
    }

    private fun canWrite(): Boolean = Settings.System.canWrite(ctx).also { if (!it) askWriteSettings() }

    // ------------------------------------------------------------ actions

    override fun close() { closeHost() }

    override fun perf(v: Int) {
        scope.launch {
            // Odin crashes if High Performance (2) runs with fan Off (0) or Quiet (1).
            // Bump the fan to Smart (4) before switching into High Performance.
            val currentFan = ui.fan ?: withContext(Dispatchers.IO) { OdinControl.readInt(ctx, Key.FAN_MODE) }
            val bumpFan = v == 2 && (currentFan == 0 || currentFan == 1)
            val ok = if (bumpFan) {
                odin(Key.FAN_MODE to "4", Key.PERF_MODE to v.toString()).also {
                    if (it) withContext(Dispatchers.IO) { OdinControl.notifyFanUi(ctx) }
                }
            } else {
                odin(Key.PERF_MODE to v.toString())
            }
            ui = ui.copy(perfFailed = !ok)
            repo.update { it.copy(activePreset = null) }
            refresh()
        }
    }

    override fun fan(v: Int) {
        scope.launch {
            val currentPerf = ui.perf ?: withContext(Dispatchers.IO) { OdinControl.readInt(ctx, Key.PERF_MODE) }
            if (currentPerf == 2 && (v == 0 || v == 1)) return@launch
            val ok = odin(Key.FAN_MODE to v.toString())
            if (ok) withContext(Dispatchers.IO) { OdinControl.notifyFanUi(ctx) }
            ui = ui.copy(fanFailed = !ok)
            repo.update { it.copy(activePreset = null) }
            refresh()
        }
    }

    override fun preset(p: Preset) {
        scope.launch {
            val safeFan = if (p.perf == 2 && (p.fan == 0 || p.fan == 1)) 4 else p.fan
            val w = mutableListOf(Key.PERF_MODE to p.perf.toString(), Key.FAN_MODE to safeFan.toString())
            p.hz?.let { hz -> val r = "$hz.0"; w += Key.MIN_REFRESH to r; w += Key.PEAK_REFRESH to r }
            val ok = odin(*w.toTypedArray())
            withContext(Dispatchers.IO) { OdinControl.notifyFanUi(ctx) }
            ui = ui.copy(perfFailed = !ok, fanFailed = !ok)
            if (ok) { repo.update { it.copy(activePreset = p.name) }; say("${p.label} applied.") }
            refresh()
        }
    }

    override fun openCurve() { ui = ui.copy(view = CcView.CURVE) }
    override fun backFromCurve() { ui = ui.copy(view = CcView.OPEN) }

    override fun brightness(v: Float) {
        if (!canWrite()) return
        ui = ui.copy(brightness = v)
        scope.launch(Dispatchers.IO) {
            runCatching {
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).roundToInt().coerceIn(1, 255))
            }
        }
    }

    override fun volume(v: Float) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, (v * max).roundToInt(), 0)
        ui = ui.copy(volume = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max)
    }

    override fun tile(id: TileId) {
        val t = ui.tiles.firstOrNull { it.id == id }
        val on = t?.on == true
        scope.launch {
            when (id) {
                TileId.WIFI -> if (ui.wifiDetail) open(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) else openWifiDetail()
                TileId.BLUETOOTH -> open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                TileId.AIRPLANE -> open(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                TileId.DND -> {
                    val nm = ctx.getSystemService(NotificationManager::class.java)
                    if (nm.isNotificationPolicyAccessGranted) {
                        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    } else {
                        say("Allow Do Not Disturb access for Rift.")
                        open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    }
                }
                TileId.BYPASS -> odin(Key.CHARGE_SEPARATION to if (on) "0" else "1", tile = id)
                // Tap cycles Xbox > Odin > Off > Xbox, writing the same AYN keys as AYN's own control.
                TileId.XBOX -> when (OdinControl.readInt(ctx, Key.ABXY_LAYOUT) ?: 0) {
                    0 -> odin(Key.ABXY_LAYOUT to "1", Key.FLIP_BUTTON_LAYOUT to "0", Key.NO_CREATE_GAMEPAD to "0", tile = id)
                    1 -> odin(Key.ABXY_LAYOUT to "2", Key.NO_CREATE_GAMEPAD to "1", Key.FLIP_BUTTON_LAYOUT to "0", tile = id)
                    else -> odin(Key.ABXY_LAYOUT to "0", Key.FLIP_BUTTON_LAYOUT to "1", Key.NO_CREATE_GAMEPAD to "0", tile = id)
                }
                TileId.TRIGGERS -> {
                    val cur = OdinControl.readInt(ctx, Key.TRIGGER_MODE) ?: 2
                    odin(Key.TRIGGER_MODE to ((cur + 1) % 3).toString(), tile = id)
                }
                TileId.STICK -> {
                    val hasHandle = OdinControl.read(ctx, Key.JOYSTICK_HANDLE_LIGHT) != null
                    val w = mutableListOf(Key.JOYSTICK_LIGHT to if (on) "0,0" else "1,1")
                    if (hasHandle) w += Key.JOYSTICK_HANDLE_LIGHT to if (on) "0,0,0,0" else "1,1,1,1"
                    odin(*w.toTypedArray(), tile = id)
                }
                TileId.HZ120 -> { val r = if (on) "60.0" else "120.0"; odin(Key.MIN_REFRESH to r, Key.PEAK_REFRESH to r, tile = id) }
                TileId.SCREENSHOT -> screenshot()
                TileId.SCREEN_RECORD -> {
                    val wasOn = ScreenRecordService.running
                    ScreenRecordService.toggle(ctx)
                    // Close the panel so the recording shows the game, not Rift.
                    if (!wasOn) closeHost() else { kotlinx.coroutines.delay(300); refresh() }
                }
                TileId.FLASHLIGHT -> torch(!on)
                TileId.SCREEN_ON -> if (canWrite()) withContext(Dispatchers.IO) {
                    val prefs = ctx.getSharedPreferences("cc_misc", Context.MODE_PRIVATE)
                    val cr = ctx.contentResolver
                    runCatching {
                        if (on) Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, prefs.getInt("prev_timeout", 120_000))
                        else {
                            prefs.edit().putInt("prev_timeout", Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 120_000)).apply()
                            Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60 * 60_000)
                        }
                    }
                }
                TileId.VIBRATION -> if (canWrite()) withContext(Dispatchers.IO) {
                    runCatching { Settings.System.putInt(ctx.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, if (on) 0 else 1) }
                }
                TileId.CHARGE_LIMIT -> say("Charge limit is coming soon. No verified AYN setting for it yet.")
                TileId.FPS -> {
                if (!Settings.canDrawOverlays(ctx)) {
                    say("Allow \u201cDisplay over other apps\u201d, then turn the overlay on again.")
                    open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)))
                } else {
                    val on = !MetricsOverlayService.running
                    repo.update { it.copy(overlayOn = on) }
                    MetricsOverlayService.sync(ctx, on)
                    say(if (on) "Metrics overlay on." else "Metrics overlay off.")
                }
            }
                TileId.NOTIFICATIONS -> expandNotifications()
            }
            delay(150)
            refresh()
        }
    }

    private fun expandNotifications() {
        val ok = runCatching {
            val sb = ctx.getSystemService("statusbar")
            sb!!.javaClass.getMethod("expandNotificationsPanel").invoke(sb)
        }.isSuccess
        if (ok) closeHost() else say("This device won't let apps open the notification shade.")
    }

    private fun registerTorch() {
        val cm = ctx.getSystemService(CameraManager::class.java) ?: return
        torchId = runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
        runCatching {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchId) { torchOn = enabled; ui = ui.copy(tiles = tilesFor(ui.config)) }
                }
            }, null)
        }
    }

    private fun torch(on: Boolean) {
        val id = torchId ?: return say("No flashlight on this device.")
        runCatching { ctx.getSystemService(CameraManager::class.java).setTorchMode(id, on) }
            .onFailure { say("The flashlight is busy.") }
    }

    override fun clearRam() {
        scope.launch {
            val freed = withContext(Dispatchers.IO) {
                val am = ctx.getSystemService(ActivityManager::class.java)
                val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                val pm = ctx.packageManager
                pm.getInstalledApplications(0)
                    .filter { it.packageName != ctx.packageName && (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
                    .forEach { runCatching { am.killBackgroundProcesses(it.packageName) } }
                delay(600)
                val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                (after - before) / (1024f * 1024f)
            }
            say(if (freed > 1f) "Freed ${freed.roundToInt()} MB." else "Nothing left to clear.")
        }
    }

    override fun radioToggle() { runCatching { host.radioToggle() } }
    @Suppress("DEPRECATION")
    override fun openWifiDetail() {
        val wm = ctx.getSystemService(WifiManager::class.java)
        val fine = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val signal = runCatching { WifiManager.calculateSignalLevel(wm.connectionInfo.rssi, 100) }.getOrNull()
        val nets = if (fine) runCatching {
            wm.scanResults.mapNotNull { it.SSID?.takeIf { s -> s.isNotBlank() } }.distinct().take(8)
        }.getOrDefault(emptyList()) else emptyList()
        ui = ui.copy(wifiDetail = true, wifiSignalPct = signal, wifiNetworks = nets, wifiScanAllowed = fine)
    }

    override fun closeWifiDetail() { ui = ui.copy(wifiDetail = false) }

    // Joystick light panel (AYN only).
    private fun stickState() = if (isAyn) runCatching { JoystickLight.read(ctx) }.getOrNull() else null

    override fun openStickDetail() {
        if (!isAyn) return
        runCatching { JoystickLight.logAynKeys(ctx) }
        ui = ui.copy(stickDetail = true, wifiDetail = false, stick = stickState())
    }

    override fun closeStickDetail() { ui = ui.copy(stickDetail = false) }

    private fun stickWrite(block: () -> Boolean) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { block() }.getOrDefault(false) }
            if (ok) failedTiles.remove(TileId.STICK) else failedTiles.add(TileId.STICK)
            if (!ok) say("The joystick light setting did not change.")
            kotlinx.coroutines.delay(120)
            ui = ui.copy(stick = stickState(), tiles = tilesFor(ui.config))
        }
    }

    override fun stickPower(on: Boolean) {
        val t = ui.stick?.target ?: JoystickLight.Target.BOTH
        stickWrite { JoystickLight.setPower(ctx, on, t) }
    }

    override fun stickTarget(t: JoystickLight.Target) = stickWrite { JoystickLight.setTarget(ctx, t) }
    override fun stickEditTarget(t: JoystickLight.Target) {
        JoystickLight.setEditTarget(ctx, t)
        ui = ui.copy(stick = stickState())
    }
    override fun stickColor(rgb: Int) = stickWrite { JoystickLight.setColor(ctx, rgb) }
    override fun stickBrightness(v: Float) = stickWrite { JoystickLight.setBrightness(ctx, v) }
    override fun stickColors(left: Int, right: Int, target: JoystickLight.Target) =
        stickWrite { JoystickLight.setStickColors(ctx, left, right, target) }
    override fun stickSaturation(v: Float) = stickWrite { JoystickLight.setSaturation(ctx, v) }
    override fun stickVividness(v: Float) = stickWrite { JoystickLight.setVividness(ctx, v) }

    /** Opens AYN's own settings app (guarded); closes the overlay first so the settings screen is visible. */
    fun openAynLightSettings() {
        runCatching { if (ControlCenterOverlay.isOpen) ControlCenterOverlay.close() }
        if (!JoystickLight.openAynSettings(ctx)) say("AYN settings could not be opened.")
    }

    override fun radioPrev() { runCatching { host.radioPrev() } }
    override fun radioNext() { runCatching { host.radioNext() } }

    override fun screenshot() {
        if (ScreenshotService.instance == null) {
            say("Turn on \u201cRift control center\u201d in Accessibility to use Screenshot.")
            open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        ScreenshotService.takeAfter(450)
        closeHost()
    }

    // ------------------------------------------------------------ edit mode

    override fun enterEdit() {
        if (ui.view == CcView.EDIT) return
        editSnapshot = ui.config
        ui = ui.copy(view = CcView.EDIT, picked = null, pickedSection = null)
        // The edit cursor lives here (not in Compose focus): an overlay window without
        // input focus never reports Compose focus, which is why Y and A did nothing there.
        ui = ui.copy(editHighlight = editItems().firstOrNull())
    }

    private fun editConfig(block: (CcConfig) -> CcConfig) {
        if (editSnapshot == null) editSnapshot = ui.config
        setConfig(block(ui.config))
    }

    override fun cancelEdit() {
        editSnapshot?.let { setConfig(it) }
        editSnapshot = null
        yHeld = false
        ui = ui.copy(view = CcView.OPEN, picked = null, pickedSection = null, editHighlight = null)
    }

    /** Saves the arranged layout (tiles, sections, their order) and returns to the panel. */
    override fun doneEdit() {
        val cfg = ui.config
        editSnapshot = null
        yHeld = false
        ui = ui.copy(view = CcView.OPEN, picked = null, pickedSection = null, editHighlight = null)
        scope.launch {
            repo.update { cfg }
            if (cfg.edgeHandle) EdgeHandleService.sync(ctx, true)
        }
    }

    override fun pick(id: TileId?) {
        ui = ui.copy(picked = id, pickedSection = null, editHighlight = id?.name ?: ui.editHighlight)
    }

    override fun pickSection(s: CcSection?) {
        ui = ui.copy(pickedSection = s, picked = null, pickedMeter = null, editHighlight = s?.name ?: ui.editHighlight)
    }

    override fun pickMeter(m: CcMeter?) {
        ui = ui.copy(pickedMeter = m, picked = null, pickedSection = null, editHighlight = m?.let { "METER_${it.name}" } ?: ui.editHighlight)
    }

    // ---- edit-mode keys (shared by the overlay's key filter and the Activity) ----

    private var yHeld = false

    /** Meter names, then section names, then tile names: the order the cursor walks. */
    fun editItems(): List<String> = freeLayoutItems(ui)

    @Suppress("unused")
    private fun legacyEditItems(): List<String> {
        val cfg = ui.config
        return cfg.orderedMeters.filter { !cfg.hiddenMeter(it) }.map { "METER_${it.name}" } +
            cfg.orderedSections.filter { !cfg.hidden(it) }.map { it.name } +
            ui.tiles.map { it.id.name }
    }

    private fun meterCount() = ui.config.orderedMeters.count { !ui.config.hiddenMeter(it) }
    private fun sectionCount() = meterCount() + ui.config.orderedSections.count { !ui.config.hidden(it) }

    private fun cursorKey(): String? = ui.editHighlight?.takeIf { it in editItems() } ?: editItems().firstOrNull()

    /** Edit cursor grid: row and column of every visible element, with the free layout's real spans. */
    private fun gridPositions(vis: List<String>): Pair<IntArray, IntArray> {
        fun span(k: String) = when {
            k.startsWith("TILE_") || k in METER_KEYS || k == CcSection.RAM.name -> 1
            else -> 4
        }
        val row = IntArray(vis.size); val col = IntArray(vis.size)
        var r = 0; var c = 0
        vis.forEachIndexed { i, k ->
            val sp = span(k)
            if (c + sp > 4) { r++; c = 0 }
            row[i] = r; col[i] = c; c += sp
            if (c >= 4) { r++; c = 0 }
        }
        return row to col
    }

    private fun moveCursor(keyCode: Int) {
        val items = editItems()
        if (items.isEmpty()) return
        val idx = items.indexOf(cursorKey()).coerceAtLeast(0)
        val back = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_UP
        val horizontal = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        if (horizontal) {
            ui = ui.copy(editHighlight = items[(idx + if (back) -1 else 1).coerceIn(0, items.lastIndex)])
            return
        }
        // D-pad down dead zone fix: walk rows of the real grid. The old code split the list into a
        // "blocks" part and a "tiles" part with a step of 5, so down stopped on the last tile row
        // (e.g. Screen record). Down/up go to the next/previous row, nearest column; if that row
        // has nothing in this column (uneven rows), the closest item in it is used.
        val (row, col) = gridPositions(items)
        val targetRow = row[idx] + if (back) -1 else 1
        val candidates = items.indices.filter { row[it] == targetRow }
        if (candidates.isEmpty()) return
        val best = candidates.minByOrNull { kotlin.math.abs(col[it] - col[idx]) } ?: return
        ui = ui.copy(editHighlight = items[best])
    }

    private fun movePicked(keyCode: Int) {
        val back = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_UP
        // Meter drag fix: picked CPU/GPU/FPS squares move through the one free layout (layoutOrder).
        // The old moveMeter only reordered meterOrder, which no longer drives where the squares sit.
        // Dec 16: any picked element moves through the one free layout.
        val vertical = keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        moveLayout(if (vertical) (if (back) -1 else 1) * layoutRowStep(pickedKey(), back) else if (back) -1 else 1)
        return
        @Suppress("UNREACHABLE_CODE")
        ui.pickedSection?.let { moveSection(it, if (back) -1 else 1); return }
        movePickedBy(when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1
            KeyEvent.KEYCODE_DPAD_UP -> -5; else -> 5
        })
    }

    private fun layoutNow(): List<String> = ui.config.layout(ui.tiles.map { it.id.name })

    private fun saveLayout(order: List<String>) = editConfig { c -> c.copy(layoutOrder = order) }

    /** Dec 16 full tile freedom: A picks any element up (touch tap in edit mode does the same). */
    override fun removeMeterSquare(key: String) = editConfig { c ->
        c.copy(
            hiddenMeters = c.hiddenMeters + when (key) {
                "METER_FPS" -> setOf(CcMeter.FPS.name)
                "METER_GPU" -> setOf(CcMeter.GPU_TEMP.name, CcMeter.GPU_LOAD.name)
                else -> setOf(CcMeter.CPU_TEMP.name, CcMeter.CPU_LOAD.name)
            },
            // keep the expanded squares saved so the old Live stats block does not come back
            layoutOrder = layoutNow(),
        )
    }

    override fun pickLayout(key: String?) {
        pick(null); ui = ui.copy(pickedSection = null, pickedMeter = null)
        if (key == null) return
        if (key in METER_KEYS) {
            ui = ui.copy(pickedMeter = if (key == "METER_FPS") CcMeter.FPS else if (key == "METER_GPU") CcMeter.GPU_TEMP else CcMeter.CPU_TEMP, editHighlight = key)
            return
        }
        if (key.startsWith("TILE_")) {
            TileId.entries.firstOrNull { "TILE_" + it.name == key }?.let { pick(it) }
        } else {
            CcSection.entries.firstOrNull { it.name == key }?.let { s -> ui = ui.copy(pickedSection = s, editHighlight = key) }
        }
    }

    private fun pickedKey(): String? = ui.picked?.let { "TILE_" + it.name } ?: ui.pickedSection?.name ?: ui.pickedMeter?.let { m ->
        when (m) { CcMeter.FPS -> "METER_FPS"; CcMeter.GPU_TEMP, CcMeter.GPU_LOAD -> "METER_GPU"; else -> "METER_CPU" }
    }

    /** Moves the picked element one step earlier (-1) or later (+1) in the free layout. */
    override fun moveLayout(by: Int) {
        val key = pickedKey() ?: return
        // four-square meters move through the one free layout like any other tile
        val order = layoutNow().toMutableList()
        val vis = freeLayoutItems(ui)
        val vi = vis.indexOf(key)
        if (vi < 0) return
        val tv = (vi + by).coerceIn(0, vis.lastIndex)
        if (tv == vi) return
        val target = vis[tv]
        order.remove(key)
        order.add(order.indexOf(target) + if (tv > vi) 1 else 0, key)
        saveLayout(order)
    }

    /** Round 3: steps needed to reach the same column in the previous or next grid row (4 columns). */
    private fun layoutRowStep(key: String?, back: Boolean): Int {
        val vis = freeLayoutItems(ui)
        fun span(k: String) = when {
            k.startsWith("TILE_") || k in METER_KEYS || k == CcSection.RAM.name -> 1
            else -> 4
        }
        // row index and column of each item
        val row = IntArray(vis.size); val col = IntArray(vis.size)
        var r = 0; var c = 0
        vis.forEachIndexed { i, k ->
            val sp = span(k)
            if (c + sp > 4) { r++; c = 0 }
            row[i] = r; col[i] = c; c += sp
            if (c >= 4) { r++; c = 0 }
        }
        val i = vis.indexOf(key)
        if (i < 0) return 1
        val targetRow = row[i] + if (back) -1 else 1
        val candidates = vis.indices.filter { row[it] == targetRow }
        if (candidates.isEmpty()) return if (back) i else vis.lastIndex - i
        val best = candidates.minByOrNull { kotlin.math.abs(col[it] - col[i]) } ?: return 1
        return kotlin.math.abs(best - i).coerceAtLeast(1)
    }

    override fun moveLayoutTo(key: String, target: String) {
        if (key == target) return
        val order = layoutNow().toMutableList()
        val from = order.indexOf(key)
        val to = order.indexOf(target)
        if (from < 0 || to < 0) return
        order.removeAt(from)
        order.add(to.coerceIn(0, order.size), key)
        editConfig { c -> c.copy(layoutOrder = order) }
    }

    /** Touch drags edit the live config; persist it so the arrangement survives a restart. */
    override fun saveLayoutEdits() { setConfig(ui.config) }

    override fun setOverlayOpacity(v: Float) {
        scope.launch { repo.update { it.copy(overlayOpacity = v.coerceIn(0f, 1f)) } }
    }

    private fun pickAtCursor() {
        val key = cursorKey() ?: return
        pickLayout(key)
        return
        @Suppress("UNREACHABLE_CODE")
        val key2 = cursorKey() ?: return
        if (key.startsWith("METER_")) {
            CcMeter.entries.firstOrNull { "METER_${it.name}" == key }?.let { pickMeter(it); return }
        }
        TileId.entries.firstOrNull { it.name == key }?.let { pick(it); return }
        CcSection.entries.firstOrNull { it.name == key }?.let { pickSection(it) }
    }

    private fun removeAtCursor() {
        val key = cursorKey() ?: return
        val items = editItems()
        val at = items.indexOf(key)
        if (key in METER_KEYS) {
            removeMeterSquare(key)
        } else {
            TileId.entries.firstOrNull { it.name == key }?.let { removeTile(it) }
                ?: CcSection.entries.firstOrNull { it.name == key }?.let { removeSection(it) }
        }
        val after = editItems()
        ui = ui.copy(editHighlight = after.getOrNull(at.coerceAtMost(after.lastIndex)))
    }

    /**
     * Handles one key while the panel is in edit mode. D-pad walks the blocks and
     * tiles, holding Y picks one up (d-pad moves it, release drops it), X removes,
     * B cancels, A or Start saves. Returns true when the key was used.
     */
    fun handleEditKey(event: KeyEvent): Boolean {
        if (ui.view != CcView.EDIT) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        val first = down && event.repeatCount == 0
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { if (first) cancelEdit(); return true }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (first) { yHeld = true; pickAtCursor() }
                else if (!down && yHeld) { yHeld = false; pick(null); ui = ui.copy(pickedSection = null, pickedMeter = null) }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> { if (first) removeAtCursor(); return true }
            KeyEvent.KEYCODE_BUTTON_START -> { if (first) doneEdit(); return true }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                // Dec 16: A picks the highlighted module up, A again drops it. Start saves.
                if (first) {
                    if (ui.picked != null || ui.pickedSection != null || ui.pickedMeter != null) {
                        pick(null); ui = ui.copy(pickedSection = null, pickedMeter = null)
                    } else pickAtCursor()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (down) { if (ui.picked != null || ui.pickedSection != null || ui.pickedMeter != null) movePicked(event.keyCode) else moveCursor(event.keyCode) }
                return true
            }
        }
        return false
    }

    override fun moveMeter(m: CcMeter, by: Int) = editConfig { c ->
        val order = c.orderedMeters.toMutableList()
        val vis = order.filter { !c.hiddenMeter(it) }
        val vi = vis.indexOf(m)
        if (vi < 0) return@editConfig c
        val tv = (vi + by).coerceIn(0, vis.lastIndex)
        if (tv == vi) return@editConfig c
        val target = vis[tv]
        order.remove(m)
        order.add(order.indexOf(target) + if (tv > vi) 1 else 0, m)
        c.copy(meterOrder = order.map { it.name })
    }

    override fun removeMeter(m: CcMeter) = editConfig { c -> c.copy(hiddenMeters = c.hiddenMeters + m.name) }
    override fun addMeter(m: CcMeter) = editConfig { c -> c.copy(hiddenMeters = c.hiddenMeters - m.name) }

    override fun moveSection(s: CcSection, by: Int) = editConfig { c ->
        val order = c.orderedSections.toMutableList()
        val vis = order.filter { !c.hidden(it) }
        val vi = vis.indexOf(s)
        if (vi < 0) return@editConfig c
        val tv = (vi + by).coerceIn(0, vis.lastIndex)
        if (tv == vi) return@editConfig c
        val target = vis[tv]
        order.remove(s)
        order.add(order.indexOf(target) + if (tv > vi) 1 else 0, s)
        c.copy(sectionOrder = order.map { it.name })
    }

    override fun moveTile(id: TileId, to: Int) = editConfig { c ->
        val visible = c.tileIds.filter { !it.aynOnly || isAyn }
        val list = visible.toMutableList()
        val from = list.indexOf(id)
        if (from < 0) return@editConfig c
        list.removeAt(from); list.add(to.coerceIn(0, list.size), id)
        val hidden = c.tileIds.filter { it !in visible }
        c.copy(tiles = (list + hidden).map { it.name })
    }

    var focusedSection: CcSection? = null
    override fun movePickedBy(delta: Int) = moveFocusedBy(delta)
    override fun focusTile(id: TileId?, focused: Boolean) {
        if (focused) { focusedTile = id; focusedSection = null } else if (focusedTile == id) focusedTile = null
    }
    override fun focusSection(s: CcSection?, focused: Boolean) {
        if (focused) { focusedSection = s; focusedTile = null } else if (focusedSection == s) focusedSection = null
    }

    fun moveFocusedBy(delta: Int) {
        val id = ui.picked ?: return
        val idx = ui.tiles.indexOfFirst { it.id == id }
        if (idx >= 0) moveTile(id, idx + delta)
    }

    override fun removeTile(id: TileId) = editConfig { c -> c.copy(tiles = c.tiles - id.name) }
    override fun removeSection(s: CcSection) = editConfig { c -> c.copy(hiddenSections = (c.hiddenSections + s.name).distinct()) }
    override fun add(key: String) = editConfig { c ->
        when {
            key in METER_KEYS -> {
                val names = when (key) {
                    "METER_FPS" -> setOf(CcMeter.FPS.name)
                    "METER_GPU" -> setOf(CcMeter.GPU_TEMP.name, CcMeter.GPU_LOAD.name)
                    else -> setOf(CcMeter.CPU_TEMP.name, CcMeter.CPU_LOAD.name)
                }
                val order = c.layout(ui.tiles.map { it.id.name }).toMutableList()
                if (key !in order) {
                    val anchor = order.indexOfLast { it in METER_KEYS || it == CcSection.RAM.name }
                    order.add(if (anchor >= 0) anchor + 1 else order.size.coerceAtMost(1), key)
                }
                c.copy(hiddenMeters = c.hiddenMeters - names, hiddenSections = c.hiddenSections - "STATS", layoutOrder = order)
            }
            CcSection.entries.any { it.name == key } -> c.copy(hiddenSections = c.hiddenSections - key)
            else -> c.copy(tiles = c.tiles + key)
        }
    }
    override fun accent(c: Long) = editConfig { it.copy(accent = c) }
    override fun glass(v: Float) = editConfig { it.copy(glass = (v * 100).roundToInt() / 100f) }
    override fun side(s: PanelSide) = editConfig { it.copy(side = s.name) }
    override fun width(w: PanelWidth) = editConfig { it.copy(width = w.name) }

    override fun edgeHandle(on: Boolean) {
        if (on && !Settings.canDrawOverlays(ctx)) {
            say("Allow \u201cDisplay over other apps\u201d, then turn the edge handle on again.")
            open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)))
            return
        }
        ui = ui.copy(config = ui.config.copy(edgeHandle = on))
        editSnapshot = editSnapshot?.copy(edgeHandle = on)
        scope.launch {
            repo.update { it.copy(edgeHandle = on) }
            EdgeHandleService.sync(ctx, on)
        }
    }

    // ------------------------------------------------------------ metrics overlay (v0.4.2)

    override fun toggleOverlayMetric(m: OverlayMetric) {
        scope.launch {
            repo.update { c ->
                val cur = c.overlayMetrics
                c.copy(overlayMetrics = if (m.name in cur) cur - m.name else cur + m.name)
            }
        }
    }

    override fun resetOverlayMetrics() {
        scope.launch { repo.update { it.copy(overlayMetrics = OverlayMetric.Defaults.map { m -> m.name }) } }
        say("Overlay metrics reset.")
    }

    override fun setOverlayStyle(style: OverlayStyle) {
        scope.launch { repo.update { it.copy(overlayStyle = style.name) } }
    }

    override fun setOverlayPillSize(size: OverlayPillSize) {
        scope.launch { repo.update { it.copy(overlayPillSize = size.name) } }
    }

    override fun setOverlayBackground(background: OverlayBackground) {
        scope.launch { repo.update { it.copy(overlayBackground = background.name) } }
    }

    override fun setOverlayTopBarScale(v: Float) {
        scope.launch { repo.update { it.copy(overlayTopBarScale = OverlayTopBarScale.clamp(v)) } }
    }

    override fun setOverlayAlignment(alignment: OverlayAlignment) {
        scope.launch { repo.update { it.copy(overlayAlignment = alignment.name) } }
    }

    // ------------------------------------------------------------ fan curve

    override fun curveSelect(i: Int) { ui = ui.copy(curveSel = i) }

    override fun curveSet(i: Int, pct: Int) {
        val pts = ui.config.curve.toMutableList()
        if (i !in pts.indices) return
        val lo = pts.getOrNull(i - 1)?.pct ?: 0
        val hi = pts.getOrNull(i + 1)?.pct ?: 100
        pts[i] = pts[i].copy(pct = if (i == pts.lastIndex) 100 else pct.coerceIn(lo, hi))
        ui = ui.copy(config = ui.config.copy(curve = pts))
    }

    override fun curveReset() { ui = ui.copy(config = ui.config.copy(curve = CcConfig.DefaultCurve)); say("Curve reset (not saved yet).") }

    override fun curveSave() {
        val cfg = ui.config
        scope.launch {
            repo.update { it.copy(curve = cfg.curve, follow = cfg.follow) }
            say("Curve saved to Balanced. Driving the fan from it is coming soon.")
        }
    }

    override fun follow(f: CurveFollow) { ui = ui.copy(config = ui.config.copy(follow = f.name)) }

    override fun addGameProfile() { say("Adding game profiles is coming soon.") }

    override fun gamePreset(pkg: String) {
        scope.launch {
            repo.update { c ->
                c.copy(games = c.games.map { g ->
                    if (g.pkg != pkg) g else {
                        val cur = Preset.entries.indexOfFirst { it.name == g.preset }.coerceAtLeast(0)
                        g.copy(preset = Preset.entries[(cur + 1) % Preset.entries.size].name)
                    }
                })
            }
        }
    }

    fun hasPackage(pkg: String) = runCatching { ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_META_DATA) }.isSuccess
}
