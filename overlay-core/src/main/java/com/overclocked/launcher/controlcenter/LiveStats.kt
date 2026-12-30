package com.overclocked.launcher.controlcenter

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Live stats from sysfs / framework APIs. Anything the device does not expose
 * stays null and the gauge shows "—" (nothing is invented).
 */
class LiveStats(private val context: Context) {
    private var cpuZones: List<File>? = null
    private var gpuZones: List<File>? = null
    private var lastIdle = 0L
    private var lastTotal = 0L
    private companion object {
        /** Below this the cached layer is treated as suspect and candidates are re-probed. */
        const val LOW_FPS = 5
        const val MAX_PROBE = 10
    }

    private fun readText(f: File): String? = runCatching { f.readText().trim() }.getOrNull()

    private fun scanZones() {
        val zones = File("/sys/class/thermal").listFiles { f -> f.name.startsWith("thermal_zone") }.orEmpty()
        val typed = zones.mapNotNull { z -> readText(File(z, "type"))?.lowercase()?.let { it to File(z, "temp") } }
            .filter { (_, t) -> readText(t)?.toLongOrNull() != null }
        cpuZones = typed.filter { (n, _) -> n.startsWith("cpu") || "cpuss" in n || n.startsWith("cpu-") }.map { it.second }
        gpuZones = typed.filter { (n, _) -> "gpu" in n }.map { it.second }
    }

    private fun maxTemp(files: List<File>?): Int? {
        val v = files.orEmpty().mapNotNull { readText(it)?.toLongOrNull() }.maxOrNull() ?: return null
        val c = if (abs(v) > 1000) v / 1000f else v.toFloat()
        return c.roundToInt().takeIf { it in 1..150 }
    }

    private fun cpuLoad(): Int? {
        val line = readText(File("/proc/stat"))?.lineSequence()?.firstOrNull()
            ?: OdinControl.pserverRead("cat /proc/stat")?.lineSequence()?.firstOrNull()
            ?: return null
        val n = line.split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (n.size < 5) return null
        val idle = n[3] + n[4]
        val total = n.sum()
        val first = lastTotal == 0L
        val dI = idle - lastIdle; val dT = total - lastTotal
        lastIdle = idle; lastTotal = total
        if (first || dT <= 0) return null
        return ((1f - dI.toFloat() / dT) * 100).roundToInt().coerceIn(0, 100)
    }

    private fun gpuLoad(): Int? {
        val p = "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage"
        val raw = readText(File(p)) ?: OdinControl.pserverRead("cat $p") ?: return null
        return raw.trim().removeSuffix("%").trim().toIntOrNull()?.coerceIn(0, 100)
    }

    private fun displayRefreshHz(): Int {
        val dm = context.getSystemService(android.hardware.display.DisplayManager::class.java)
        val hz = dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.refreshRate?.roundToInt() ?: 60
        return hz.coerceIn(30, 240)
    }

    /**
     * Real frame rate, in priority order:
     * 1. SurfaceFlinger per-layer frame timestamps for the foreground
     *    app (via AYN's PServer) — the game's actual presented frames.
     * 2. A sysfs measured_fps node, when the kernel exposes one.
     * 3. [FpsSampler]'s Choreographer count — but ONLY while Rift's own
     *    UI is in the foreground. Choreographer ticks on Rift's vsync
     *    cadence, so over a game it reports the panel refresh (120 Hz)
     *    no matter how fast the game renders; that was the "120 FPS in
     *    RDR2 at 43 fps" bug. The old SurfaceFlinger page-flip counter
     *    path was removed: it counted compositor presents (the overlay
     *    itself keeps those at vsync) and its PServer command was never
     *    whitelisted, so it never ran.
     * With no real source the value stays null and the UI shows "—"
     * next to the panel's Hz, never a refresh rate labelled as FPS.
     */
    private fun screenFps(): Pair<Int?, FpsSource?> {
        sfFps()?.let { return it to FpsSource.GAME_FRAMES }
        val sysfsNodes = listOf(
            "/sys/class/drm/sde-crtc-0/measured_fps",
            "/sys/class/drm/card0/sde-crtc-0/measured_fps",
            "/sys/class/graphics/fb0/measured_fps",
            "/sys/kernel/debug/dri/0/sde-crtc-0/measured_fps",
        )
        for (node in sysfsNodes) {
            val raw = readText(File(node))
            if (!raw.isNullOrBlank()) {
                val match = Regex("([0-9]+(?:\\.[0-9]+)?)").find(raw)
                val parsed = match?.groupValues?.get(1)?.toFloatOrNull()?.roundToInt()
                if (parsed != null && parsed in 1..240) return parsed to FpsSource.GAME_FRAMES
            }
        }
        if (riftUiForeground()) {
            FpsSampler.start()
            (FpsSampler.latestFps ?: FpsSampler.latestEstimate)?.let { return it to FpsSource.LAUNCHER_UI }
        }
        return null to null
    }

    /** True while one of Rift's activities (launcher or control center) is the foreground UI. */
    private fun riftUiForeground(): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        val mine = am.runningAppProcesses?.firstOrNull { it.pid == android.os.Process.myPid() } ?: return false
        return mine.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    /**
     * Real game FPS from SurfaceFlinger or a measured_fps sysfs node.
     * Null when this device has no real game-frame source. Used by
     * session recording even while the overlay is hidden.
     */
    fun sampleGameFps(): Int? {
        val (fps, source) = screenFps()
        return fps.takeIf { source == FpsSource.GAME_FRAMES }
    }

    private fun sfFps(): Int? = synchronized(SfShared.lock) { sfFpsShared() }

    /**
     * Shared SurfaceFlinger FPS path. ControlCenterController and
     * MetricsOverlayService each own a LiveStats, so the layer choice and the
     * last reading live in [SfShared]: a sample within [SfShared.TTL_MS] reuses
     * the previous reading instead of running a second competing PServer loop.
     */
    private fun sfFpsShared(): Int? {
        if (OdinControl.pserver() == null) return null
        val nowMs = android.os.SystemClock.elapsedRealtime()
        if (SfShared.sampledAtMs != 0L && nowMs - SfShared.sampledAtMs < SfShared.TTL_MS) return SfShared.fps
        val fps = sfFpsUncached(nowMs)
        SfShared.fps = fps
        SfShared.sampledAtMs = android.os.SystemClock.elapsedRealtime()
        return fps
    }

    private fun sfFpsUncached(nowMs: Long): Int? {
        val rawFocused = OdinControl.pserverReadLines("dumpsys window windows")
            ?.let { SfFrameStats.parseFocusedPackage(it) }
            // Odin 3 Pro (Android 14+): `dumpsys window windows` can have no
            // mCurrentFocus/mFocusedApp line, which read as focused=null. The
            // per-display dump carries both, so fall back to it.
            ?: OdinControl.pserverReadLines("dumpsys window displays")
                ?.let { SfFrameStats.parseFocusedPackage(it) }
        // The control center window is focusable now, so while it is open over a game
        // the focused package reads as Rift. Keep measuring the game underneath.
        val focused = if (ControlCenterOverlay.isOpen && rawFocused == context.packageName &&
            SfShared.lastFocusedPkg != null && SfShared.lastFocusedPkg != context.packageName
        ) SfShared.lastFocusedPkg else rawFocused
        val focusChanged = focused != null && focused != SfShared.lastFocusedPkg
        if (focusChanged) {
            // Focus moved (e.g. control center opened or closed): never keep a layer
            // chosen for the previous window.
            SfShared.layer = null
            if (focused != null) SfShared.lastFocusedPkg = focused
            SfShared.resolvedAtMs = 0L
        }
        if (SfShared.layer == null || nowMs - SfShared.resolvedAtMs > 5_000) {
            // 0.5.6: multi-line reads through pserverReadLines -
            // PServer capture returns only the first line, so the
            // old direct reads collapsed every dump to one line and
            // FPS never parsed. Layers come from --list (the
            // dedicated listing), with the old --latency no-arg list
            // as fallback.
            val layersDump = OdinControl.pserverReadLines("dumpsys SurfaceFlinger --list")
                ?: OdinControl.pserverReadLines("dumpsys SurfaceFlinger --latency")
                ?: return null
            SfShared.candidates = SfFrameStats.candidateLayers(
                SfFrameStats.parseLayerList(layersDump), focused, context.packageName,
            ).filter { SfFrameStats.isSafeLayerName(it) }
            // DroidDeck starts on its Steam UI SurfaceView and spawns droiddeck_wayland_game#<id>
            // once a game launches. Drop the cached UI layer when that game surface appears so
            // the re-probe switches straight to the game without affecting any other app.
            if ((focused == null || SfFrameStats.isDroidDeckPackage(focused)) &&
                SfShared.layer != null &&
                !SfFrameStats.isDroidDeckGameLayer(SfShared.layer!!) &&
                SfShared.candidates.any { SfFrameStats.isDroidDeckGameLayer(it) }
            ) {
                SfShared.layer = null
            }
            SfShared.resolvedAtMs = nowMs
            SfShared.misses = 0
            android.util.Log.d(
                "OdinControl",
                "sfFps focused=$focused candidates=${SfShared.candidates.size} first=${SfShared.candidates.firstOrNull()}",
            )
        }
        val candidates = SfShared.candidates
        if (SfShared.layer != null && SfShared.layer !in candidates) SfShared.layer = null

        fun probe(layer: String): Pair<Int, Int>? {
            val dump = OdinControl.pserverReadLines("dumpsys SurfaceFlinger --latency \"$layer\"") ?: return null
            val now = System.nanoTime()
            val frames = SfFrameStats.framesInLastSecond(dump, now) ?: return null
            val fps = SfFrameStats.fpsFromLatency(dump, now) ?: return null
            return frames to fps
        }

        // Fast path: the cached layer, as long as it still reports a plausible rate.
        val cached = SfShared.layer
        if (cached != null) {
            val r = probe(cached)
            if (r != null && r.second >= LOW_FPS) return r.second
        }

        // Resolve or re-check: probe the top candidates and keep the one with the
        // most frames in the trailing second, so Droid Deck's real game surface wins
        // over a sporadic UI/host layer that happens to come first.
        var bestLayer: String? = null
        var bestFrames = 0
        var bestFps: Int? = null
        for (layer in candidates.take(MAX_PROBE)) {
            val r = probe(layer) ?: continue
            if (r.first > bestFrames) { bestFrames = r.first; bestLayer = layer; bestFps = r.second }
        }
        if (bestLayer != null) {
            if (SfShared.layer != bestLayer) android.util.Log.d("OdinControl", "sfFps layer=$bestLayer fps=$bestFps frames=$bestFrames")
            SfShared.layer = bestLayer
            SfShared.misses = 0
            return bestFps
        }
        if (++SfShared.misses >= 3) {
            android.util.Log.d("OdinControl", "sfFps no fresh frames from ${candidates.size} layers")
            SfShared.layer = null; SfShared.misses = 0
            SfShared.resolvedAtMs = 0L
        }
        return null
    }

    fun sample(): CcStats {
        if (cpuZones == null) scanZones()
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val gb = 1024f * 1024f * 1024f
        val bm = context.getSystemService(BatteryManager::class.java)
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val charging = status?.getIntExtra(BatteryManager.EXTRA_STATUS, -1).let {
            it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL
        }
        // v0.4.2: power draw in watts — CURRENT_NOW (µA) × voltage (V).
        // CURRENT_NOW has the same mA quirk as the time-remaining math below;
        // voltage comes from the battery intent (EXTRA_VOLTAGE, mV). Either
        // missing means the device does not expose power draw.
        val watts: Float? = run {
            val nowRaw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toLong()
            val mv = status?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
            if (nowRaw == 0L || nowRaw == Long.MIN_VALUE || mv <= 0) null
            else {
                val ua = abs(nowRaw).let { if (it < 20_000) it * 1000 else it }
                (ua.toFloat() * (mv / 1000f) / 1_000_000f).takeIf { it in 0.01f..200f }
            }
        }
        val note = if (charging) {
            val ms = bm.computeChargeTimeRemaining()
            if (ms > 0) "full in " + hm(ms / 60000) else "charging"
        } else {
            val now = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toLong()
            val counter = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).toLong()
            if (now != 0L && now != Long.MIN_VALUE && counter > 0) {
                // CURRENT_NOW is µA (some kernels report mA); charge counter µAh.
                val ua = abs(now).let { if (it < 20_000) it * 1000 else it }
                val mins = (counter.toFloat() / ua * 60f).roundToInt()
                if (mins in 1..(48 * 60)) hm(mins.toLong()) else null
            } else null
        }
        // RAM from /proc/meminfo (same source DroidDeck reads): the
        // one used figure every surface shows excludes reclaimable
        // page cache (MemTotal − MemAvailable, like Android
        // Settings). The cache figure is still parsed into
        // ramCachedGb for diagnostics but no surface displays it —
        // Chris, Dec 13: one exact used number everywhere, no
        // second cache-inclusive total to confuse against the
        // overlay. Falls back to ActivityManager.MemoryInfo when
        // meminfo is unreadable.
        // meminfo is multi-line too: through the first-line-only
        // capture it parsed as MemTotal alone and fell back.
        val ram = (readText(File("/proc/meminfo")) ?: OdinControl.pserverReadLines("cat /proc/meminfo"))
            ?.let { SfFrameStats.parseMeminfo(it) }
        val (fps, fpsSource) = screenFps()
        return CcStats(
            cpuTemp = maxTemp(cpuZones),
            gpuTemp = maxTemp(gpuZones),
            cpuLoad = cpuLoad(),
            gpuLoad = gpuLoad(),
            fanPct = null, // no verified fan-duty source on the Odin 3 yet
            fps = fps,
            fpsSource = fpsSource,
            displayRefreshHz = displayRefreshHz(),
            ramUsedGb = ram?.usedGb ?: (mi.totalMem - mi.availMem) / gb,
            ramTotalGb = ram?.totalGb ?: mi.totalMem / gb,
            ramCachedGb = ram?.cachedGb ?: 0f,
            batteryPct = pct.coerceIn(0, 100),
            batteryNote = note,
            batteryWatts = watts,
        )
    }

    private fun hm(mins: Long) = "${mins / 60}h ${mins % 60}m"
}

/** Process-wide SurfaceFlinger FPS state shared by every [LiveStats] instance. */
private object SfShared {
    const val TTL_MS = 900L
    val lock = Any()
    var layer: String? = null
    var candidates: List<String> = emptyList()
    var resolvedAtMs = 0L
    var misses = 0
    var lastFocusedPkg: String? = null
    var fps: Int? = null
    var sampledAtMs = 0L
}
