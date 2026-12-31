package com.overclocked.launcher.data

import com.overclocked.launcher.ui.screens.emulatorSystemType
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDownloadsHubTest {
    @Test
    fun everyCatalogEntryMapsToASystemType() {
        EmulatorCatalog.entries.forEach { entry ->
            val group = emulatorSystemType(entry)
            assertEquals(
                "unexpected group for ${entry.id}: $group",
                true,
                group in listOf("Nintendo", "Sony", "Sega", "Atari", "Arcade", "PC", "Xbox", "Multi-system"),
            )
        }
        assertEquals("Sony", emulatorSystemType(EmulatorCatalog.byId("armsx2")!!))
        assertEquals("Nintendo", emulatorSystemType(EmulatorCatalog.byId("azahar")!!))
        assertEquals("Sega", emulatorSystemType(EmulatorCatalog.byId("md-emu")!!))
        assertEquals("Arcade", emulatorSystemType(EmulatorCatalog.byId("mame4droid")!!))
        assertEquals("PC", emulatorSystemType(EmulatorCatalog.byId("winlator")!!))
        assertEquals("Xbox", emulatorSystemType(EmulatorCatalog.byId("xemu")!!))
        assertEquals("Multi-system", emulatorSystemType(EmulatorCatalog.byId("retroarch")!!))
    }
}
