package com.overclocked.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Test

class JoystickLightTargetLockTest {
    @Test
    fun leftStaysSelectedAfterColorWriteWhileBothSticksAreLit() {
        val picked = JoystickLight.Target.LEFT
        val devicePowerTarget = JoystickLight.Target.BOTH
        assertEquals(
            JoystickLight.Target.LEFT,
            JoystickLight.lockedEditTarget(picked, devicePowerTarget),
        )
    }

    @Test
    fun rightStaysSelectedAfterPresetWriteWhileBothSticksAreLit() {
        assertEquals(
            JoystickLight.Target.RIGHT,
            JoystickLight.lockedEditTarget(JoystickLight.Target.RIGHT, JoystickLight.Target.BOTH),
        )
    }

    @Test
    fun bothStaysBothWhenTheUserPickedBoth() {
        assertEquals(
            JoystickLight.Target.BOTH,
            JoystickLight.lockedEditTarget(JoystickLight.Target.BOTH, JoystickLight.Target.BOTH),
        )
    }
}
