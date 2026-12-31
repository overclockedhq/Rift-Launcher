package com.overclocked.launcher.controlcenter

import androidx.compose.ui.graphics.Color

enum class CcView { OPEN, EDIT, CURVE }

/** GAME_FRAMES = the foreground app's presented frames; LAUNCHER_UI = Rift's own UI cadence. */
enum class FpsSource { GAME_FRAMES, LAUNCHER_UI }

data class CcStats(
    val cpuTemp: Int? = null,
    val gpuTemp: Int? = null,
    val cpuLoad: Int? = null,
    val gpuLoad: Int? = null,
    /** Fan duty in percent, only when the device actually reports one. */
    val fanPct: Int? = null,
    val fps: Int? = null,
    /** Where [fps] came from, so the UI can label it honestly. Null when fps is null. */
    val fpsSource: FpsSource? = null,
    val displayRefreshHz: Int = 60,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    /** Reclaimable page cache (Buffers + Cached); DroidDeck-style readouts count it as used. */
    val ramCachedGb: Float = 0f,
    val batteryPct: Int = 0,
    val batteryNote: String? = null,
    /** Power the system is pulling, in watts — null when the device does not expose current/voltage. */
    val batteryWatts: Float? = null,
)

/** One quick-toggle orb as rendered. */
data class TileUi(
    val id: TileId,
    val label: String,
    val on: Boolean,
    /** `.glow-ring` treatment (stick lights: ring in the LED color). */
    val glowRing: Boolean = false,
    val ringColor: Color? = null,
    /** A write was attempted but the read-back did not match. */
    val failed: Boolean = false,
    /** Layout tile: the current choice (Xbox, Odin, Off) shown under the label instead of On/Off. */
    val stateText: String? = null,
)

/** Where the ClusterTune section stands (build 34). */
enum class ClusterPhase { CHECKING, NOT_INSTALLED, PENDING, DENIED, UNAVAILABLE, READY }

/** ClusterTune section state: [mode] is the ClusterTune.DriveMode ordinal (Chill, Balanced, Sport, Beast) or null for custom values. */
data class ClusterUi(
    val phase: ClusterPhase = ClusterPhase.CHECKING,
    val mode: Int? = null,
    val failed: Boolean = false,
    /** ClusterTune's own reason when tuning is unavailable. */
    val detail: String? = null,
)

data class CcUi(
    val view: CcView = CcView.OPEN,
    val clock: String = "",
    val stats: CcStats = CcStats(),
    val nowPlaying: String? = null,
    val perf: Int? = null,
    val fan: Int? = null,
    val cluster: ClusterUi = ClusterUi(),
    val perfFailed: Boolean = false,
    val fanFailed: Boolean = false,
    val brightness: Float = 0.5f,
    val volume: Float = 0.5f,
    val tiles: List<TileUi> = emptyList(),
    val config: CcConfig = CcConfig(),
    /** v0.4.0 (31): render-only edit highlight (tile or section name) for previews. */
    val editHighlight: String? = null,
    /** Dec 16: the Wi-Fi network name when it can be read (tile shows "On · <name>"). */
    val wifiSsid: String? = null,
    /** Dec 16: set when the live metrics overlay was tapped, so its options open expanded. */
    val overlayOptionsOpen: Boolean = false,
    /** Set while a tile is picked up in edit mode. */
    val picked: TileId? = null,
    /** Build 35: a section (RAM, battery, performance, fan, ClusterTune) picked up with Y. */
    val pickedSection: CcSection? = null,
    val pickedMeter: CcMeter? = null,
    val isAyn: Boolean = true,
    /** Transient status line (permission needed, write failed, RAM freed …). */
    val message: String? = null,
    /** Curve view: index of the point being adjusted. */
    val curveSel: Int = 3,
    /** Edit mode shows hidden/addable tiles + sections. */
    val addable: List<String> = emptyList(),
    /** v0.3.2: the launcher's accent from Settings (the panel follows it). */
    val launcherAccent: Long? = null,
    /** Render-test hook: initial scroll offset of the panel body (px). */
    val previewScroll: Int = 0,
    /** Dec 16: Rift Radio now-playing row (null title = radio off / nothing loaded). */
    val radioTitle: String? = null,
    val radioArtist: String? = null,
    val radioPlaying: Boolean = false,
    /** 0..1 progress of the current Radio track, null when unknown. */
    val radioProgress: Float? = null,
    /** Wi-Fi detail view open. */
    val wifiDetail: Boolean = false,
    val wifiSignalPct: Int? = null,
    val wifiNetworks: List<String> = emptyList(),
    val wifiScanAllowed: Boolean = false,
    /** Joystick light panel open (long press or hold A on the Joystick light tile). */
    val stickDetail: Boolean = false,
    val stick: JoystickLight.State? = null,
    /** Dec 16: Settings tile transparency (LauncherRepository.tileOpacity); the panel glass follows it. */
    val launcherTileOpacity: Float? = null,
    /** Dec 16: Settings Solid tiles. */
    val solidTiles: Boolean = false,
    /** Live play-session length for the battery strip. Null keeps the untracked copy. */
    val sessionLabel: String? = null,
) {
    val accent: Color get() = Color(launcherAccent ?: config.accent)
}

/** Every user intent the panel can raise. Defaults are no-ops (renders/previews). */
open class CcActions {
    open fun close() {}
    open fun preset(p: Preset) {}
    open fun perf(v: Int) {}
    open fun fan(v: Int) {}
    open fun openCurve() {}
    open fun brightness(v: Float) {}
    open fun volume(v: Float) {}
    open fun tile(id: TileId) {}
    open fun clearRam() {}
    open fun screenshot() {}
    /** Dec 16 full tile freedom: pick up / drop any layout element by key; move the picked element by one step. */
    open fun pickLayout(key: String?) {}
    open fun moveLayout(by: Int) {}
    /** Round 3: touch drag dropped [key] onto [target]: move it to the target's place (live reflow). */
    open fun moveLayoutTo(key: String, target: String) {}
    /** Round 3: persist the layout after a touch drag ends. */
    open fun saveLayoutEdits() {}
    /** Four-square meters: remove one square (CPU / GPU / FPS). */
    open fun removeMeterSquare(key: String) {}
    /** Dec 16: overlay background opacity (1 opaque .. 0 transparent). */
    open fun setOverlayOpacity(v: Float) {}
    /** Top bar HUD text size (fraction of the default; clamped to 60%..100%, 100% = current default = max). */
    open fun setOverlayTopBarScale(v: Float) {}
    /** Dec 16: Rift Radio row. */
    open fun radioToggle() {}
    open fun radioNext() {}
    open fun radioPrev() {}
    /** Round 2: Wi-Fi detail view inside the control center. */
    open fun openWifiDetail() {}
    open fun closeWifiDetail() {}
    open fun openStickDetail() {}
    open fun closeStickDetail() {}
    open fun stickPower(on: Boolean) {}
    open fun stickTarget(t: JoystickLight.Target) {}
    open fun stickEditTarget(t: JoystickLight.Target) {}
    open fun stickColor(rgb: Int) {}
    open fun stickBrightness(v: Float) {}
    open fun stickColors(left: Int, right: Int, target: JoystickLight.Target) {}
    open fun stickSaturation(v: Float) {}
    open fun stickVividness(v: Float) {}
    open fun enterEdit() {}
    open fun cancelEdit() {}
    open fun doneEdit() {}
    open fun pick(id: TileId?) {}
    open fun moveTile(id: TileId, to: Int) {}
    open fun pickMeter(m: CcMeter?) {}
    open fun moveMeter(m: CcMeter, by: Int) {}
    open fun removeMeter(m: CcMeter) {}
    open fun addMeter(m: CcMeter) {}
    /** v0.4.0 (31): move the picked tile by a grid step (Y held + stick or d-pad). */
    open fun movePickedBy(delta: Int) {}
    /** v0.4.0 (31): which tile or section holds the edit highlight. */
    open fun focusTile(id: TileId?, focused: Boolean) {}
    open fun focusSection(s: CcSection?, focused: Boolean) {}
    open fun removeTile(id: TileId) {}
    open fun removeSection(s: CcSection) {}
    open fun add(key: String) {}
    open fun accent(c: Long) {}
    open fun glass(v: Float) {}
    open fun side(s: PanelSide) {}
    open fun width(w: PanelWidth) {}
    open fun backFromCurve() {}
    open fun curveSelect(i: Int) {}
    open fun curveSet(i: Int, pct: Int) {}
    open fun curveReset() {}
    open fun curveSave() {}
    open fun follow(f: CurveFollow) {}
    open fun addGameProfile() {}
    open fun gamePreset(pkg: String) {}
    open fun edgeHandle(on: Boolean) {}
    open fun pickSection(s: CcSection?) {}
    open fun moveSection(s: CcSection, by: Int) {}
    /** Metrics overlay picker: toggle one metric, or restore the default set. */
    open fun toggleOverlayMetric(m: OverlayMetric) {}
    open fun resetOverlayMetrics() {}
    /** Metrics overlay style/size/background/alignment (v0.4.2): Pill vs top bar, pill size preset, opaque/transparent background, top-bar metric alignment. */
    open fun setOverlayStyle(style: OverlayStyle) {}
    open fun setOverlayPillSize(size: OverlayPillSize) {}
    open fun setOverlayBackground(background: OverlayBackground) {}
    open fun setOverlayAlignment(alignment: OverlayAlignment) {}
    /** ClusterTune section: apply a drive mode (index into ClusterTune.DriveMode), open the app, or open its download page. */
    open fun clusterMode(index: Int) {}
    open fun openClusterTune() {}
    open fun getClusterTune() {}
}

/** Static data matching the mockup exactly — used by the 1920x1080 renders. */
object CcMockData {
    val stats = CcStats(
        cpuTemp = 71, gpuTemp = 64, cpuLoad = 54, gpuLoad = 61,
        fanPct = 34, fps = 60, displayRefreshHz = 60,
        ramUsedGb = 6.1f, ramTotalGb = 12f, batteryPct = 84, batteryNote = "3h 20m", batteryWatts = 5.2f
    )
    val tiles = listOf(
        TileUi(TileId.WIFI, "Wi-Fi", true),
        TileUi(TileId.BLUETOOTH, "Bluetooth", true),
        TileUi(TileId.DND, "Do not disturb", false),
        TileUi(TileId.BYPASS, "Bypass charge", true),
        TileUi(TileId.AIRPLANE, "Airplane", false),
        TileUi(TileId.XBOX, "Layout", true, stateText = "Xbox"),
        TileUi(TileId.TRIGGERS, "Triggers · Both", true),
        TileUi(TileId.STICK, "Stick lights", true, glowRing = true),
        TileUi(TileId.HZ120, "120 Hz", true),
        TileUi(TileId.SCREENSHOT, "Screenshot", false),
    )
    val games = listOf(
        GameProfile("dev.eden.eden_emulator", "Eden", "Switch emulation", "SW", 0xFFE60012, Preset.MAX_POWER.name),
        GameProfile("com.droiddeck", "DroidDeck", "PC titles", "ST", 0xFF1B2838, Preset.BALANCED.name),
    )
    fun ui(view: CcView) = CcUi(
        view = view,
        clock = "10:02 AM",
        stats = stats,
        nowPlaying = "Astro Chain",
        perf = 1, fan = 4,
        cluster = ClusterUi(ClusterPhase.READY, mode = 1),
        brightness = 0.70f, volume = 0.55f,
        tiles = tiles,
        config = CcConfig(activePreset = Preset.BALANCED.name, games = games, gamesSeeded = true),
        picked = if (view == CcView.EDIT) TileId.BLUETOOTH else null,
        addable = listOf("FLASHLIGHT", "SCREEN_ON", "VIBRATION", "CHARGE_LIMIT", "FPS", "NOTIFICATIONS"),
    )
}
