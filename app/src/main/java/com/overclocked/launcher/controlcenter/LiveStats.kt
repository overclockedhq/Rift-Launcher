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
    private var lastPageFlips = -1L
    private var lastPageFlipNs = 0L
    private var lastFps: Int? = null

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

    private fun screenFps(): Int? {
        val sysfsNodes = listOf(
            "/sys/class/drm/sde-crtc-0/measured_fps",
            "/sys/class/drm/card0/sde-crtc-0/measured_fps",
            "/sys/class/graphics/fb0/measured_fps",
            "/sys/kernel/debug/dri/0/sde-crtc-0/measured_fps",
        )
        for (node in sysfsNodes) {
            val raw = readText(File(node)) ?: OdinControl.pserverRead("cat $node")
            if (!raw.isNullOrBlank()) {
                val match = Regex("([0-9]+(?:\\.[0-9]+)?)").find(raw)
                val parsed = match?.groupValues?.get(1)?.toFloatOrNull()?.roundToInt()
                if (parsed != null && parsed in 1..240) return parsed
            }
        }
        // v0.4.2: the process-wide warm sampler (started when the launcher
        // opens) — a value is ready the moment the panel opens instead of
        // waiting for a fresh 500 ms window. The stable 500 ms value wins;
        // the estimate (first few frames) covers the first ~50 ms.
        FpsSampler.latestFps?.let { return it }
        FpsSampler.latestEstimate?.let { return it }
        val parcel = OdinControl.pserverRead("service call SurfaceFlinger 1013")
        if (!parcel.isNullOrBlank()) {
            val hexMatch = Regex("Parcel\\(\\s*[0-9a-fA-F]+\\s+([0-9a-fA-F]+)").find(parcel)
            val flips = hexMatch?.groupValues?.get(1)?.toLongOrNull(16)
            if (flips != null) {
                val nowNs = System.nanoTime()
                if (lastPageFlips >= 0 && nowNs > lastPageFlipNs) {
                    val dtSec = (nowNs - lastPageFlipNs) / 1_000_000_000.0
                    val delta = flips - lastPageFlips
                    if (delta >= 0 && dtSec >= 0.2) {
                        lastFps = (delta / dtSec).roundToInt().coerceIn(0, 240)
                    }
                }
                lastPageFlips = flips
                lastPageFlipNs = nowNs
                if (lastFps != null) return lastFps
            }
        }
        // Last resort: make sure the warm sampler is running (a no-op
        // once started) and return whatever it has so far.
        FpsSampler.start()
        return FpsSampler.latestFps ?: FpsSampler.latestEstimate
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
        return CcStats(
            cpuTemp = maxTemp(cpuZones),
            gpuTemp = maxTemp(gpuZones),
            cpuLoad = cpuLoad(),
            gpuLoad = gpuLoad(),
            fanPct = null, // no verified fan-duty source on the Odin 3 yet
            fps = screenFps(),
            displayRefreshHz = displayRefreshHz(),
            ramUsedGb = (mi.totalMem - mi.availMem) / gb,
            ramTotalGb = mi.totalMem / gb,
            batteryPct = pct.coerceIn(0, 100),
            batteryNote = note,
            batteryWatts = watts,
        )
    }

    private fun hm(mins: Long) = "${mins / 60}h ${mins % 60}m"
}
