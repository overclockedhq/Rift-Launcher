package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Thermals gauge scale (Chris, Dec 19, 2026, phase 5):
 * fill = temp/100 with 100 °C as the full gauge and no lower
 * cap; colors run blue under 50 °C, yellow 50–70, red over 70.
 * Proof case from the batch: 85 °C → 85% fill, red.
 */
class ThermalsScaleTest {

    @Test fun fillIsTempOver100() {
        assertEquals(0.85f, thermalTempFraction(85)!!, 0.0001f)
        assertEquals(0.5f, thermalTempFraction(50)!!, 0.0001f)
        assertEquals(1f, thermalTempFraction(100)!!, 0.0001f)
        assertEquals(0f, thermalTempFraction(0)!!, 0.0001f)
        // Above 100 clamps to a full gauge, never past it.
        assertEquals(1f, thermalTempFraction(110)!!, 0.0001f)
        assertNull(thermalTempFraction(null))
    }

    @Test fun bandsAreBlueYellowRedAt50And70() {
        assertEquals(Color(0xFFFF5A4E), tempValueColor(85))
        assertEquals(Color(0xFFFF5A4E), tempValueColor(71))
        assertEquals(Color(0xFFF2C94C), tempValueColor(70))
        assertEquals(Color(0xFFF2C94C), tempValueColor(50))
        assertEquals(Color(0xFF5AA9E6), tempValueColor(49))
    }
}
