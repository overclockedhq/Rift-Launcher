package com.overclocked.launcher.controlcenter

import kotlin.math.roundToInt

/**
 * 0.5.6: session peak CPU temperature for the Thermals home
 * widget. "This session" means since the Rift process started —
 * the tracker is a process-level object fed by every LiveStats
 * consumer that samples (the control center's 2-second loop and
 * the Thermals widget's own loop), so the peak covers the whole
 * session, not just the time the widget happened to be on screen.
 * It resets when the process dies, which is exactly what the
 * widget's "Peak this session" label promises.
 *
 * Sally widget-detail redesign: a bounded ring of CPU, GPU, and
 * battery samples is recorded alongside the peak so opening the
 * Thermals panel does not start with an empty chart. Missing
 * sensors stay null; older samples are downsampled for the
 * session chart.
 */
object ThermalsTracker {
    @Volatile
    var peakCpuTemp: Int? = null
        private set

    data class Sample(
        val epochMs: Long,
        val cpu: Int?,
        val gpu: Int?,
        val battery: Int?,
    )

    private const val MAX_SAMPLES = 360
    private val lock = Any()
    private val samples = ArrayDeque<Sample>(MAX_SAMPLES)

    /** Record one CPU temperature sample (null = sensor missing, ignored for the peak). */
    fun record(cpuTemp: Int?) {
        recordSensors(cpuTemp, gpuTemp = null, batteryTemp = null, cpuOnly = true)
    }

    /** Record CPU, GPU, and battery together from a live sample. */
    fun recordSensors(cpuTemp: Int?, gpuTemp: Int?, batteryTemp: Int?) {
        recordSensors(cpuTemp, gpuTemp, batteryTemp, cpuOnly = false)
    }

    private fun recordSensors(
        cpuTemp: Int?,
        gpuTemp: Int?,
        batteryTemp: Int?,
        cpuOnly: Boolean,
    ) {
        if (cpuTemp != null) {
            val current = peakCpuTemp
            if (current == null || cpuTemp > current) peakCpuTemp = cpuTemp
        }
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val last = samples.lastOrNull()
            if (cpuOnly && last != null && now - last.epochMs < 400L) {
                samples.removeLast()
                samples.addLast(last.copy(cpu = cpuTemp ?: last.cpu, epochMs = now))
            } else {
                samples.addLast(
                    Sample(
                        epochMs = now,
                        cpu = cpuTemp,
                        gpu = if (cpuOnly) last?.gpu else gpuTemp,
                        battery = if (cpuOnly) last?.battery else batteryTemp,
                    )
                )
            }
            while (samples.size > MAX_SAMPLES) samples.removeFirst()
        }
    }

    fun history(): List<Sample> = synchronized(lock) { samples.toList() }

    fun cpuHistory(): List<Int?> = history().map { it.cpu }
    fun gpuHistory(): List<Int?> = history().map { it.gpu }
    fun batteryHistory(): List<Int?> = history().map { it.battery }

    /** Downsample older session data while keeping the latest points. */
    fun downsample(values: List<Int?>, maxPoints: Int): List<Int?> {
        if (values.size <= maxPoints) return values
        val out = ArrayList<Int?>(maxPoints)
        val last = values.lastIndex
        for (i in 0 until maxPoints) {
            val idx = if (i == maxPoints - 1) last else (i.toLong() * last / (maxPoints - 1)).toInt()
            out += values[idx]
        }
        return out
    }

    /** Test hook: forget the recorded peak and history. */
    fun reset() {
        peakCpuTemp = null
        synchronized(lock) { samples.clear() }
    }
}

/** How hot the device is running, worst-signal-wins. */
enum class ThermalLevel { OK, WARM, THROTTLING }

/**
 * Resolve the Thermals widget's status from Android's thermal
 * status and the live CPU temperature — the worse of the two
 * wins, so the label never understates the heat:
 *
 * - [thermalStatus] is PowerManager's current thermal status
 *   (THERMAL_STATUS_NONE 0, LIGHT 1, MODERATE 2, SEVERE 3,
 *   CRITICAL 4, EMERGENCY 5, SHUTDOWN 6). NONE/LIGHT read as OK,
 *   MODERATE as WARM, SEVERE and above as THROTTLING.
 * - [cpuTemp] is the secondary signal: 85 °C and up reads WARM,
 *   95 °C and up reads THROTTLING. Null (no sensor) contributes
 *   nothing.
 */
fun thermalLevel(thermalStatus: Int, cpuTemp: Int?): ThermalLevel {
    val fromStatus = when {
        thermalStatus >= 3 -> ThermalLevel.THROTTLING
        thermalStatus == 2 -> ThermalLevel.WARM
        else -> ThermalLevel.OK
    }
    val fromTemp = when {
        cpuTemp == null -> ThermalLevel.OK
        cpuTemp >= 95 -> ThermalLevel.THROTTLING
        cpuTemp >= 85 -> ThermalLevel.WARM
        else -> ThermalLevel.OK
    }
    return if (fromTemp.ordinal > fromStatus.ordinal) fromTemp else fromStatus
}

/**
 * Battery temperature in whole °C from BatteryManager's
 * EXTRA_TEMPERATURE (tenths of a degree). The sticky battery
 * intent reports -1 when the device has no battery temperature;
 * anything outside a plausible battery range also reads as
 * missing, so the widget shows "—" instead of inventing a value.
 */
fun batteryTempC(tenthsOfDegree: Int): Int? {
    if (tenthsOfDegree <= 0) return null
    return (tenthsOfDegree / 10f).roundToInt().takeIf { it in 1..80 }
}
