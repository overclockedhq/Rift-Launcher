package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryLevelColorTest {
    @Test
    fun levelBandsMatchHistoricalThresholds() {
        assertEquals(BatteryLevelGreen, batteryLevelColor(85))
        assertEquals(BatteryLevelGreen, batteryLevelColor(70))
        assertEquals(BatteryLevelYellow, batteryLevelColor(50))
        assertEquals(BatteryLevelYellow, batteryLevelColor(30))
        assertEquals(BatteryLevelRed, batteryLevelColor(15))
        assertEquals(BatteryLevelRed, batteryLevelColor(29))
    }

    @Test
    fun insideNumberContrastIsAtLeastWcagAa() {
        listOf(BatteryLevelGreen, BatteryLevelYellow, BatteryLevelRed, WhisperChargeFill).forEach { fill ->
            val ink = batteryInkOn(fill)
            assertTrue("$fill contrast ${contrastRatio(ink, fill)}", contrastRatio(ink, fill) >= 4.5f)
        }
        assertEquals(Color(0xFF111111), batteryInkOn(BatteryLevelGreen))
        assertEquals(Color(0xFF111111), batteryInkOn(BatteryLevelYellow))
        assertEquals(Color(0xFF111111), batteryInkOn(BatteryLevelRed))
    }

    @Test
    fun widgetColorsStayReadableOnDarkGlass() {
        val dark = Color(0xFF121116)
        listOf(
            batteryWidgetColor(85, false),
            batteryWidgetColor(50, false),
            batteryWidgetColor(15, false),
            batteryWidgetColor(50, true),
        ).forEach { color ->
            assertTrue(contrastRatio(color, dark) >= 4.5f)
        }
    }
}
