package com.overclocked.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** 0.5.6: Thermals widget status resolution + session peak tracking. */
class ThermalsTrackerTest {

    @Before fun resetPeak() {
        ThermalsTracker.reset()
    }

    @Test fun peakKeepsTheHighestSample() {
        ThermalsTracker.record(61)
        ThermalsTracker.record(74)
        ThermalsTracker.record(70)
        assertEquals(74, ThermalsTracker.peakCpuTemp)
    }

    @Test fun peakIgnoresMissingSamples() {
        ThermalsTracker.record(null)
        assertNull(ThermalsTracker.peakCpuTemp)
        ThermalsTracker.record(58)
        ThermalsTracker.record(null)
        assertEquals(58, ThermalsTracker.peakCpuTemp)
    }

    @Test fun thermalStatusNoneAndLightAreOk() {
        assertEquals(ThermalLevel.OK, thermalLevel(0, 60))
        assertEquals(ThermalLevel.OK, thermalLevel(1, 60))
    }

    @Test fun thermalStatusModerateIsWarmSevereIsThrottling() {
        assertEquals(ThermalLevel.WARM, thermalLevel(2, 60))
        assertEquals(ThermalLevel.THROTTLING, thermalLevel(3, 60))
        assertEquals(ThermalLevel.THROTTLING, thermalLevel(6, 60))
    }

    @Test fun cpuTempThresholdsApplyWithoutThermalStatus() {
        assertEquals(ThermalLevel.OK, thermalLevel(0, 84))
        assertEquals(ThermalLevel.WARM, thermalLevel(0, 85))
        assertEquals(ThermalLevel.WARM, thermalLevel(0, 94))
        assertEquals(ThermalLevel.THROTTLING, thermalLevel(0, 95))
    }

    @Test fun worseOfTheTwoSignalsWins() {
        // System says fine, CPU says hot: hot wins.
        assertEquals(ThermalLevel.THROTTLING, thermalLevel(0, 99))
        // System says throttling, CPU reads cool: throttling wins.
        assertEquals(ThermalLevel.THROTTLING, thermalLevel(4, 55))
        assertEquals(ThermalLevel.WARM, thermalLevel(2, 55))
    }

    @Test fun missingCpuTempContributesNothing() {
        assertEquals(ThermalLevel.OK, thermalLevel(0, null))
        assertEquals(ThermalLevel.WARM, thermalLevel(2, null))
    }

    @Test fun batteryTempConvertsTenths() {
        assertEquals(31, batteryTempC(312))
        assertEquals(25, batteryTempC(250))
    }

    @Test fun batteryTempMissingOrImplausibleIsNull() {
        assertNull(batteryTempC(-1))
        assertNull(batteryTempC(0))
        assertNull(batteryTempC(999))
    }
}
