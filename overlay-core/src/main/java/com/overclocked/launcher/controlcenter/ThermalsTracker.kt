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
 */
object ThermalsTracker {
    @Volatile
    var peakCpuTemp: Int? = null
        private set

    /** Record one CPU temperature sample (null = sensor missing, ignored). */
    fun record(cpuTemp: Int?) {
        if (cpuTemp == null) return
        val current = peakCpuTemp
        if (current == null || cpuTemp > current) peakCpuTemp = cpuTemp
    }

    /** Test hook: forget the recorded peak. */
    internal fun reset() {
        peakCpuTemp = null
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
