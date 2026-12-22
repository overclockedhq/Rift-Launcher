package com.overclocked.launcher.controlcenter

import kotlin.math.roundToInt

/**
 * Pure parsers for real foreground frame-rate and RAM numbers (no Android
 * imports, unit-tested in SfFrameStatsTest).
 *
 * Why this exists: the overlay used to show [FpsSampler]'s Choreographer
 * count. Choreographer callbacks fire on *Rift's own* vsync cadence, so
 * while a game ran at ~43 fps the overlay happily reported the panel's
 * 120 Hz refresh as "120 FPS". The only honest source for another app's
 * frame rate is SurfaceFlinger's per-layer frame timestamps
 * (`dumpsys SurfaceFlinger --latency <layer>`), read through AYN's
 * PServer shell on the Odin. When that is unavailable the FPS value is
 * null ("—"), never the refresh rate dressed up as FPS.
 */
object SfFrameStats {

    /**
     * Layer names, one per line, from `dumpsys SurfaceFlinger
     * --list` (0.5.6; the old `--latency` no-arg list is the
     * fallback). Android 14+ wraps each entry as
     * `RequestedLayerState{<name> parentId=... ...}` — unwrap it
     * back to the plain layer name the `--latency <layer>` call
     * expects. The name itself can contain spaces ("Splash Screen
     * ..."), so the cut is at the first known field marker, never
     * at the first space.
     */
    fun parseLayerList(dump: String): List<String> =
        dump.lineSequence()
            .map { unwrapLayerName(it.trim()) }
            .filter { it.isNotEmpty() && it.length <= 250 }
            .filter { !it.endsWith(":") }
            .toList()

    private fun unwrapLayerName(line: String): String {
        if (!line.startsWith("RequestedLayerState{")) return line
        var inner = line.removePrefix("RequestedLayerState{")
        if (inner.endsWith("}")) inner = inner.dropLast(1)
        for (marker in listOf(" parentId=", " z=", " zOrder=", " layerStack=", " bufferId=", " flags=")) {
            val cut = inner.indexOf(marker)
            if (cut >= 0) inner = inner.substring(0, cut)
        }
        return inner.trim()
    }

    /**
     * The focused window's package from `dumpsys window windows`
     * (`mCurrentFocus=Window{... u0 com.example/.MainActivity}`), with
     * `mFocusedApp` as a fallback. Null when neither is present.
     */
    fun parseFocusedPackage(windowDump: String): String? {
        fun extract(pattern: Regex): String? {
            val match = pattern.find(windowDump) ?: return null
            return match.groupValues[1].substringBefore('/').takeIf { it.contains('.') }
        }
        return extract(Regex("""mCurrentFocus=Window\{[0-9a-fA-F]+ u\d+ ([^}\s]+)"""))
            ?: extract(Regex("""mFocusedApp=ActivityRecord\{[0-9a-fA-F]+ u\d+ ([^}\s]+)"""))
    }

    /** True when [pkg] is DroidDeck (com.droiddeck, com.droiddeck.launcher, etc.). */
    fun isDroidDeckPackage(pkg: String?): Boolean =
        pkg != null && pkg.contains("droiddeck", ignoreCase = true)

    /**
     * True for DroidDeck's Wayland/Vulkan compositor ASurfaceControl game layer
     * (`droiddeck_wayland_game#<id>`). DroidDeck presents PC game frames on this
     * child surface rather than its Activity window or a BLAST SurfaceView.
     */
    fun isDroidDeckGameLayer(layer: String): Boolean =
        layer.startsWith("droiddeck_wayland_game#") || layer == "droiddeck_wayland_game"

    private val systemLayerHints = listOf(
        "StatusBar", "NavigationBar", "Wallpaper", "Splash Screen",
        "com.android.systemui", "NotificationShade", "InputMethod",
        // Rift's own overlay windows: when the control center opens over a game it can
        // take focus, and its once-a-second redraw pinned the readout at ~2 FPS.
        "RiftMetricsOverlay", "RiftControlCenter", "RiftToastOverlay",
    )

    /**
     * Pick the layer that carries the foreground app's frames. Games
     * render into a SurfaceView, so a `SurfaceView[<pkg>...]` layer wins
     * over the app's window layer when both exist. Rift's own layers are
     * only chosen when Rift itself is the focused app.
     */
    fun chooseLayer(layers: List<String>, focusedPkg: String?, ownPkg: String): String? {
        val candidates = layers.filter { layer ->
            systemLayerHints.none { it in layer } &&
                (focusedPkg == ownPkg || ownPkg !in layer)
        }
        if (focusedPkg != null) {
            val mine = candidates.filter { focusedPkg in it }
            if (mine.isNotEmpty()) {
                return mine.firstOrNull { it.startsWith("SurfaceView[") } ?: mine.first()
            }
        }
        return candidates.firstOrNull { it.startsWith("SurfaceView[") }
            ?: candidates.firstOrNull { '/' in it }
    }

    /**
     * Ordered layer candidates for the focused app (big PR): the
     * single-pick [chooseLayer] dashed in Xenia — one wrong pick
     * (window layer instead of the presenting surface, or a layer
     * name the safety gate rejected) meant no FPS at all. Callers
     * try these in order until one yields fresh frames:
     * SurfaceView/BLAST children of the focused package first, then
     * its window layer, then any other SurfaceView.
     */
    fun candidateLayers(layers: List<String>, focusedPkg: String?, ownPkg: String): List<String> {
        val candidates = layers.filter { layer ->
            systemLayerHints.none { it in layer } &&
                (focusedPkg == ownPkg || ownPkg !in layer)
        }
        val out = mutableListOf<String>()
        fun addAll(list: List<String>) { list.forEach { if (it !in out) out += it } }
        val isDroidDeck = isDroidDeckPackage(focusedPkg)
        // Also when focus is unknown (focusedPkg == null): on the Odin 3 Pro,
        // `dumpsys window windows` can carry no mCurrentFocus/mFocusedApp line at all,
        // so DroidDeck reads as unfocused and its game layer used to land after every
        // SurfaceView/BLAST and '/' layer, past MAX_PROBE. Any other *known* focused
        // app is untouched.
        if (isDroidDeck || focusedPkg == null) {
            // DroidDeck's built-in Wayland/Vulkan compositor presents game frames on an
            // ASurfaceControl child layer (droiddeck_wayland_game#<id>) that carries
            // neither the package name, SurfaceView[, BLAST, nor '/'. Probe it first.
            addAll(candidates.filter { isDroidDeckGameLayer(it) })
        }
        if (focusedPkg != null) {
            val mine = candidates.filter { focusedPkg in it }
            if (isDroidDeck) {
                // Android 14+ can prefix SurfaceView names with a hex hash
                // (e.g. "3a8f479 SurfaceView[com.droiddeck.launcher/.SessionActivity](BLAST)#8188").
                addAll(mine.filter {
                    ("SurfaceView[" in it || "BLAST" in it) &&
                        !it.startsWith("Background for ") && !it.startsWith("Bounds for ")
                })
            } else {
                addAll(mine.filter { it.startsWith("SurfaceView[") || "BLAST" in it })
            }
            addAll(mine)
        }
        // Fallback (Droid Deck): its game surface can be a BLAST layer that does not
        // carry the focused package name, so probe BLAST layers too, not only SurfaceView[.
        addAll(candidates.filter { it.startsWith("SurfaceView[") || "BLAST" in it })
        addAll(candidates.filter { '/' in it })
        return out
    }

    /**
     * Layer names are interpolated into a fixed PServer command
     * shape; keep the charset tight but wide enough for real layer
     * names (BLAST-style names carry parentheses/@ — the old
     * charset rejected them outright, one cause of the Xenia
     * dash). Still excludes quotes, $, backticks, and shell
     * metacharacters.
     */
    fun isSafeLayerName(name: String): Boolean =
        name.length in 1..220 && name.all { it.isLetterOrDigit() || it in " ._/#[]-()@:+~," }

    /**
     * FPS from a `dumpsys SurfaceFlinger --latency <layer>` dump.
     *
     * Format: first line is the refresh period (ns); each following row
     * is `desiredPresent actualPresent frameReady` (ns, CLOCK_MONOTONIC,
     * the same base as System.nanoTime on Android). Pending frames carry
     * 0 / Long.MAX_VALUE and are skipped.
     *
     * The trailing 1 s window is anchored to [nowNs], not to the newest
     * frame: anchoring to the newest frame let timestamps up to 3 s old
     * count, and dividing a 2-frame burst by its own tiny span made a
     * sporadic UI layer read 30 FPS one second and 1 FPS the next. The
     * rate is the number of frames presented in that 1 s window, so a
     * burst of two frames reads as 2 FPS. Returns null when fewer than
     * two frames landed in the window, so a paused or wrong layer reads
     * as no number instead of a made-up one.
     */
    fun fpsFromLatency(dump: String, nowNs: Long): Int? {
        val count = framesInLastSecond(dump, nowNs) ?: return null
        if (count < 2) return null
        return (count - 1).coerceIn(1, 240)
    }

    /**
     * Frames presented in the trailing 1 s window ending at [nowNs], used to
     * pick the most active layer among candidates. Null when the dump has no
     * presented frames at all.
     */
    fun framesInLastSecond(dump: String, nowNs: Long): Int? {
        val actuals = dump.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .drop(1) // refresh period line
            .mapNotNull { line ->
                val cols = line.split(Regex("\\s+"))
                if (cols.size < 2) null else cols[1].toLongOrNull()
            }
            .filter { it > 0 && it != Long.MAX_VALUE }
            .distinct()
            .toList()
        if (actuals.isEmpty()) return null
        // Small forward slack: a frame timestamp can land a hair after the sample clock.
        return actuals.count { it >= nowNs - 1_000_000_000L && it <= nowNs + 100_000_000L }
    }

    data class RamBreakdown(
        val totalGb: Float,
        /** MemTotal − MemAvailable: memory apps are actually holding (page cache excluded). */
        val usedGb: Float,
        /** Buffers + Cached: reclaimable page cache, counted as "used" by DroidDeck-style readouts. */
        val cachedGb: Float,
    )

    /**
     * RAM from /proc/meminfo — the same source DroidDeck/Steam-style
     * overlays read, so the numbers reconcile: their "used" is roughly
     * [RamBreakdown.usedGb] + [RamBreakdown.cachedGb] (MemTotal −
     * MemFree), while Rift's headline excludes reclaimable cache
     * (MemTotal − MemAvailable, like Android Settings). Both figures
     * are surfaced so the two readouts can be compared honestly.
     */
    fun parseMeminfo(text: String): RamBreakdown? {
        fun kb(key: String): Long? =
            Regex("""(?m)^$key:\s+(\d+)\s+kB""").find(text)?.groupValues?.get(1)?.toLongOrNull()
        val totalKb = kb("MemTotal") ?: return null
        val availKb = kb("MemAvailable") ?: kb("MemFree") ?: return null
        if (totalKb <= 0) return null
        val cachedKb = (kb("Cached") ?: 0L) + (kb("Buffers") ?: 0L)
        val gb = 1024f * 1024f
        return RamBreakdown(
            totalGb = totalKb / gb,
            usedGb = ((totalKb - availKb).coerceAtLeast(0L)) / gb,
            cachedGb = cachedKb / gb,
        )
    }
}
