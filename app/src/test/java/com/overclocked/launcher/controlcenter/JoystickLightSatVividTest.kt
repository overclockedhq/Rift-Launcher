package com.overclocked.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JoystickLightSatVividTest {
    @Test
    fun fullSatAndVividKeepsBase() {
        val out = JoystickLight.applySatVivid(0xFF2A2A, 1f, 1f)
        fun ch(v: Int, s: Int) = kotlin.math.abs(((v shr s) and 0xFF) - ((out shr s) and 0xFF))
        assertTrue(ch(0xFF2A2A, 16) <= 2 && ch(0xFF2A2A, 8) <= 2 && ch(0xFF2A2A, 0) <= 2)
    }

    @Test
    fun zeroSaturationGoesGray() {
        val out = JoystickLight.applySatVivid(0xFF2A2A, 0f, 1f)
        val r = (out shr 16) and 0xFF
        val g = (out shr 8) and 0xFF
        val b = out and 0xFF
        assertEquals(r, g)
        assertEquals(g, b)
    }

    @Test
    fun halfVividDarkens() {
        val full = JoystickLight.applySatVivid(0xFFFFFF, 1f, 1f)
        val half = JoystickLight.applySatVivid(0xFFFFFF, 1f, 0.5f)
        assertTrue(half < full)
    }
}
