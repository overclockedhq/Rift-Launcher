package com.overclocked.launcher.controlcenter

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Every tile the control center knows. [aynOnly] tiles are hidden on non-AYN devices. */
enum class TileId(val label: String, val aynOnly: Boolean = false) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    DND("Do not disturb"),
    BYPASS("Bypass charge", aynOnly = true),
    AIRPLANE("Airplane"),
    XBOX("Xbox layout", aynOnly = true),
    TRIGGERS("Triggers", aynOnly = true),
    STICK("Stick lights", aynOnly = true),
    HZ120("120 Hz"),
    SCREENSHOT("Screenshot"),
    FLASHLIGHT("Flashlight"),
    SCREEN_ON("Keep screen on"),
    VIBRATION("Vibration"),
    CHARGE_LIMIT("Charge limit 80%", aynOnly = true),
    FPS("Metrics overlay"),
    NOTIFICATIONS("Notifications"),
    /** v0.4.0 (31): MediaProjection recording (Android shows its consent popup). */
    SCREEN_RECORD("Screen record");

    companion object {
        // Dec 16 redesign: 8 large tiles; Bypass charge sits next to Alerts (Notifications).
        // Saved layouts are untouched; this only changes the default for new installs / Reset.
        val DefaultOrder = listOf(WIFI, BLUETOOTH, DND, AIRPLANE, HZ120, XBOX, NOTIFICATIONS, BYPASS)
    }
}

/** Removable blocks of the main view (edit mode "−"). */
/**
 * Movable blocks of the main view (edit mode). Dec 16: every control is a module:
 * presets, live stats, the sliders, the Radio row, the quick toggles and the action
 * buttons join the sections, so any of them can be moved anywhere or removed.
 */
enum class CcSection { PRESETS, STATS, PERF, FAN, RAM, BATTERY, CLUSTER, METRICS, SLIDERS, RADIO, TOGGLES, ACTIONS, BRIGHTNESS, VOLUME, OVERLAY_TOGGLE, HEADER, BLADE_SPACE }

/** Modules added by the full-freedom pass; saved orders that lack them get them at their default place. */
val CcFreedomModules = listOf(CcSection.BRIGHTNESS, CcSection.VOLUME, CcSection.OVERLAY_TOGGLE, CcSection.HEADER, CcSection.BLADE_SPACE)

/** Dec 16 modules added to the section list; older saved orders get them at their default place. */
val CcNewModules = listOf(CcSection.PRESETS, CcSection.STATS, CcSection.SLIDERS, CcSection.RADIO, CcSection.TOGGLES, CcSection.ACTIONS)

enum class PanelSide { LEFT, RIGHT }

enum class PanelWidth(val label: String, val px: Int) { NARROW("Narrow", 600), MEDIUM("Medium", 690), WIDE("Wide", 780) }

enum class CurveFollow(val label: String) { CPU("CPU"), GPU("GPU"), HOTTEST("Hottest") }

/** Presets set performance_mode + fan_mode (+ refresh rate) together. */
enum class Preset(
    val label: String,
    val mini: String,
    val perf: Int,
    val fan: Int,
    val hz: Int?,
    val summary: String,
) {
    BATTERY_SAVER("Battery Saver", "Eco", perf = 0, fan = 1, hz = 60, summary = "Standard · Quiet · 60 Hz"),
    BALANCED("Balanced", "On", perf = 1, fan = 4, hz = null, summary = "Performance · Smart · custom fan"),
    MAX_POWER("Max Power", "Max", perf = 2, fan = 5, hz = 120, summary = "High · Sport · 120 Hz");
}

@Serializable
data class CurvePoint(val temp: Int, val pct: Int)

@Serializable
data class GameProfile(
    val pkg: String,
    val name: String,
    val subtitle: String,
    val badge: String,
    val iconColor: Long,
    val preset: String,
)

enum class CcMeter(val label: String) {
    CPU_TEMP("CPU °"),
    GPU_TEMP("GPU °"),
    CPU_LOAD("CPU %"),
    GPU_LOAD("GPU %"),
    FPS("FPS"),
}

@Serializable
data class CcConfig(
    val tiles: List<String> = TileId.DefaultOrder.map { it.name },
    /** Odin fix: tile ids already offered to this saved layout by a migration (so a removed tile is not re-added). */
    val tilesMigrated: List<String> = emptyList(),
    /** Dec 16 defaults: Stats, Fan and RAM start hidden (the metrics overlay covers them); add them back in edit mode. */
    val hiddenSections: List<String> = listOf("STATS", "FAN", "RAM"),
    /** Dec 16: overlay background opacity, 1 = fully opaque, 0 = fully transparent (transparency slider 0 to 100%). Null = follow the old Opaque/Transparent switch. */
    val overlayOpacity: Float? = null,
    /** Dec 16 full tile freedom: one ordered list of every element (section names and "TILE_<id>"). Empty = derive from the section and tile orders. */
    val layoutOrder: List<String> = emptyList(),
    val accent: Long = 0xFFC258A0,
    val glass: Float = 0.80f,
    val side: String = PanelSide.RIGHT.name,
    val width: String = PanelWidth.MEDIUM.name,
    val curve: List<CurvePoint> = DefaultCurve,
    val follow: String = CurveFollow.HOTTEST.name,
    val activePreset: String? = null,
    val games: List<GameProfile> = emptyList(),
    val gamesSeeded: Boolean = false,
    val edgeHandle: Boolean = false,
    /** v0.3.4: hold Select + press R3 anywhere (accessibility key filter) opens the control center. */
    val controllerShortcut: Boolean = true,
    /**
     * v0.4.0 (31): edge handle visibility, 1 = fully visible, 0 = invisible.
     * At 0 the handle's touch strip stays live, so a swipe or tap still opens the panel.
     */
    val handleAlpha: Float = 1f,
    /** Build 35: order of the movable blocks (RAM, battery, performance, fan, ClusterTune). */
    val sectionOrder: List<String> = DefaultSectionOrder.map { it.name },
    val meterOrder: List<String> = CcMeter.entries.map { it.name },
    val hiddenMeters: Set<String> = emptySet(),
    /**
     * v0.4.2: floating metrics overlay. [overlayOn] is the toggle state
     * (the service mirrors it); [overlayMetrics] is the picker selection
     * in pill order; [overlayX]/[overlayY] are the pill position in dp;
     * [overlayStyle] is Pill or the Steam Deck-style top bar;
     * [overlayPillSize] is the pill size preset (the corner-handle resize
     * was hard to use, so it was replaced); [overlayBackground] is the
     * shared Opaque/Transparent background for both styles; [overlayAlignment]
     * is where the metric cluster sits in the top bar (Left / Center / Right).
     * [overlayScale] is the legacy corner-handle size (kept so old saved configs still
     * parse; no longer read).
     */
    val overlayOn: Boolean = false,
    val overlayMetrics: List<String> = OverlayMetric.Defaults.map { it.name },
    val overlayX: Int = 32,
    val overlayY: Int = 72,
    val overlayScale: Float = 1f,
    val overlayLocked: Boolean = false,
    val overlayStyle: String = OverlayStyle.PILL.name,
    val overlayPillSize: String = OverlayPillSize.NORMAL.name,
    val overlayBackground: String = OverlayBackground.OPAQUE.name,
    val overlayAlignment: String = OverlayAlignment.LEFT.name,
) {
    /** Saved order first, then any block the saved list lacks (older configs), no duplicates. */
    val orderedSections: List<CcSection> get() {
        val saved = sectionOrder.mapNotNull { n -> CcSection.entries.firstOrNull { it.name == n } }.distinct()
        // Dec 16: a saved pre-redesign order lacks the new modules. Presets and stats
        // were always at the top, so they go first; sliders, Radio, toggles and actions
        // were always below the sections, so they go last (the redesign default).
        // Odin fix: the freedom modules (header, overlay quick toggle, brightness, volume,
        // Blade space) were excluded here, so layouts saved before them never showed them.
        val missing = CcSection.entries.filter { it !in saved }
        if (saved.isEmpty()) return DefaultSectionOrder
        val head = listOf(CcSection.HEADER, CcSection.OVERLAY_TOGGLE, CcSection.PRESETS, CcSection.STATS).filter { it in missing }
        val tail = listOf(CcSection.BRIGHTNESS, CcSection.VOLUME).filter { it in missing }
        val end = listOf(CcSection.BLADE_SPACE).filter { it in missing }
        val mid = missing.filter { it !in head && it !in tail && it !in end }
        val body = saved + mid
        // brightness and volume sit just before Radio (the redesign default), Blade space last
        val ri = body.indexOf(CcSection.RADIO)
        val withSliders: List<CcSection> = if (ri >= 0) body.subList(0, ri) + tail + body.subList(ri, body.size) else body + tail
        return head + withSliders + end
    }

    val orderedMeters: List<CcMeter> get() {
        val saved = meterOrder.mapNotNull { n -> CcMeter.entries.firstOrNull { it.name == n } }.distinct()
        return saved + CcMeter.entries.filter { it !in saved }
    }

    fun hiddenMeter(m: CcMeter) = m.name in hiddenMeters

    /** Parsed overlay picker selection (distinct, in pill order). */
    val overlayMetricList: List<OverlayMetric> get() =
        overlayMetrics.mapNotNull { n -> OverlayMetric.entries.firstOrNull { it.name == n } }.distinct()

    val overlayStyleEnum: OverlayStyle get() =
        OverlayStyle.entries.firstOrNull { it.name == overlayStyle } ?: OverlayStyle.PILL

    val overlayPillSizeEnum: OverlayPillSize get() =
        OverlayPillSize.entries.firstOrNull { it.name == overlayPillSize } ?: OverlayPillSize.NORMAL

    val overlayBackgroundEnum: OverlayBackground get() =
        OverlayBackground.entries.firstOrNull { it.name == overlayBackground } ?: OverlayBackground.OPAQUE

    val overlayAlignmentEnum: OverlayAlignment get() =
        OverlayAlignment.entries.firstOrNull { it.name == overlayAlignment } ?: OverlayAlignment.LEFT

    val tileIds: List<TileId> get() = tiles.mapNotNull { n -> TileId.entries.firstOrNull { it.name == n } }
    val panelSide: PanelSide get() = PanelSide.entries.firstOrNull { it.name == side } ?: PanelSide.RIGHT
    val panelWidth: PanelWidth get() = PanelWidth.entries.firstOrNull { it.name == width } ?: PanelWidth.MEDIUM
    val curveFollow: CurveFollow get() = CurveFollow.entries.firstOrNull { it.name == follow } ?: CurveFollow.HOTTEST
    val preset: Preset? get() = Preset.entries.firstOrNull { it.name == activePreset }
    fun hidden(s: CcSection) = s.name in hiddenSections

    /** Overlay background opacity actually used. */
    val overlayOpacityValue: Float get() = (overlayOpacity ?: if (overlayBackgroundEnum == OverlayBackground.TRANSPARENT) 0f else 1f).coerceIn(0f, 1f)

    /**
     * Dec 16 full tile freedom: every element in one ordered list. Saved layout first; otherwise the
     * saved section order with the quick tiles placed where the toggles module sits.
     */
    fun layout(tileNames: List<String>): List<String> {
        val tiles = tileNames.map { "TILE_$it" }
        val saved = layoutOrder.distinct().filter { k ->
            if (k.startsWith("TILE_")) TileId.entries.any { t -> "TILE_" + t.name == k } else CcSection.entries.any { s -> s.name == k }
        }
        val base = if (saved.isNotEmpty()) saved else orderedSections.flatMap { s ->
            if (s == CcSection.TOGGLES) listOf(s.name) + tiles else listOf(s.name)
        }
        val missingSections = CcSection.entries.map { it.name }.filter { it !in base }
        val missingTiles = tiles.filter { it !in base }
        val withSections = if (saved.isEmpty()) base else base + missingSections
        val lastTile = withSections.indexOfLast { it.startsWith("TILE_") }
        val out = withSections.toMutableList()
        out.addAll(if (lastTile >= 0) lastTile + 1 else out.size, missingTiles)
        return out.distinct()
    }

    companion object {
        val DefaultSectionOrder = listOf(CcSection.HEADER, CcSection.OVERLAY_TOGGLE, CcSection.PRESETS, CcSection.STATS, CcSection.RAM, CcSection.BATTERY, CcSection.PERF, CcSection.FAN, CcSection.CLUSTER, CcSection.SLIDERS, CcSection.BRIGHTNESS, CcSection.VOLUME, CcSection.METRICS, CcSection.RADIO, CcSection.TOGGLES, CcSection.ACTIONS, CcSection.BLADE_SPACE)
        val DefaultCurve = listOf(CurvePoint(45, 0), CurvePoint(55, 18), CurvePoint(68, 42), CurvePoint(78, 70), CurvePoint(90, 100))
    }
}

private val Context.ccDataStore: DataStore<Preferences> by preferencesDataStore(name = "control_center")

/** DataStore-backed persistence for every customization in the panel. */
class CcRepository(private val context: Context) {
    private val key = stringPreferencesKey("config_v1")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val config: Flow<CcConfig> = context.ccDataStore.data.map { p ->
        p[key]?.let { runCatching { json.decodeFromString(CcConfig.serializer(), it) }.getOrNull() } ?: CcConfig()
    }

    suspend fun update(block: (CcConfig) -> CcConfig) {
        context.ccDataStore.edit { p ->
            val cur = p[key]?.let { runCatching { json.decodeFromString(CcConfig.serializer(), it) }.getOrNull() } ?: CcConfig()
            p[key] = json.encodeToString(CcConfig.serializer(), block(cur))
        }
    }
}
