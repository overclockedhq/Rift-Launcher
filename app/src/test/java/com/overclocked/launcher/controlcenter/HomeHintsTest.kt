package com.overclocked.launcher.controlcenter

import com.overclocked.launcher.ui.components.tabHints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeHintsTest {
    @Test fun homeBarAlwaysShowsXOptions() {
        for (focused in listOf(true, false)) {
            val hints = tabHints(0, gameFocused = focused)
            val x = hints.firstOrNull { it.key == "X" }
            assertTrue("X hint present (gameFocused=$focused)", x != null)
            assertEquals("Options", x!!.label)
        }
    }
}
