package com.overclocked.launcher.controlcenter

/**
 * Metrics the floating overlay can show (v0.4.2). Labels match the
 * concept's "Shown on overlay" picker; the pill shows the short label
 * above each value (CPU 71°, FPS 59, BATTERY 84%).
 */
enum class OverlayMetric(val label: String, val shortLabel: String) {
    CPU_TEMP("CPU temp", "CPU"),
    FPS("FPS", "FPS"),
    GPU_TEMP("GPU temp", "GPU"),
    BATTERY("Battery", "BATTERY"),
    CPU_LOAD("CPU load", "CPU"),
    GPU_LOAD("GPU load", "GPU"),
    /** v0.4.2: how much RAM is in use (used / total). */
    RAM("RAM", "RAM"),
    /** v0.4.2: how much power the system is pulling, in watts. */
    BATTERY_WATTS("Battery watts", "PWR"),
    /** Dec 16: estimated battery time left (charge counter / current draw); hidden when unreadable. */
    BATTERY_LIFE("Battery life", "LEFT");

    /** Formatted value for the pill, or null when the device does not expose it. */
    fun value(stats: CcStats): String? = when (this) {
        CPU_TEMP -> stats.cpuTemp?.let { "$it°" }
        FPS -> stats.fps?.toString()
        GPU_TEMP -> stats.gpuTemp?.let { "$it°" }
        BATTERY -> "${stats.batteryPct}%"
        CPU_LOAD -> stats.cpuLoad?.let { "$it%" }
        GPU_LOAD -> stats.gpuLoad?.let { "$it%" }
        // Headline excludes reclaimable page cache (MemTotal − MemAvailable);
        // the control-center RAM card shows the with-cache figure too.
        RAM -> if (stats.ramTotalGb > 0) "%.1f/%.0f GB · %.0f%%".format(
            stats.ramUsedGb, stats.ramTotalGb, stats.ramUsedGb / stats.ramTotalGb * 100,
        ) else null
        BATTERY_WATTS -> stats.batteryWatts?.let { "%.1f W".format(it) }
        BATTERY_LIFE -> stats.batteryNote?.takeIf { it.isNotBlank() }
    }

    companion object {
        /** The concept's default selection: CPU temp + FPS. */
        val Defaults = listOf(CPU_TEMP, FPS)
    }
}

/** How the overlay is drawn: the floating pill, or a Steam Deck-style bar across the top. */
enum class OverlayStyle(val label: String) {
    PILL("Pill"),
    TOP_BAR("Top bar");
}

/** Pill size presets (v0.4.2): the corner-handle resize was hard to use, so the pill is sized by preset instead. */
enum class OverlayPillSize(val label: String, val scale: Float) {
    SMALL("Small", 0.8f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.25f);
}

/** Overlay background (v0.4.2): one shared setting for both styles — the pill keeps its accent border in transparent mode, only the fill goes away. */
enum class OverlayBackground(val label: String) {
    OPAQUE("Opaque"),
    TRANSPARENT("Transparent");
}

/** Top-bar metric alignment (v0.4.2): where the metric cluster sits in the bar. Left is the default — Chris's original intent; Right is the build he called perfect. */
enum class OverlayAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right");
}

/**
 * Top bar HUD text size range: [MIN] (smallest) up to [MAX] = 1.0, which is the current default
 * size and the hard maximum (never bigger). [STEP] is one D-pad / button press.
 */
object OverlayTopBarScale {
    const val MIN = 0.6f
    const val MAX = 1f
    const val STEP = 0.05f
    fun clamp(v: Float): Float = if (v.isNaN()) MAX else v.coerceIn(MIN, MAX)
}
