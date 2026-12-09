package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SteamImportTest {
    @Test fun parsesSteamFile() {
        val g = SteamImport.parse("Hades.steam", "\uFEFF1145360\n")!!
        assertEquals("Hades", g.title); assertEquals("1145360", g.id); assertEquals("STEAM", g.source)
        assertEquals("1145360", SteamImport.steamAppId(g))
        val e = SteamImport.toEntry(g)
        assertEquals("steam:1145360", e.launchSpec)
        assertEquals("PC:dd:steam:1145360", e.id)
        assertEquals(GameSystem.PC, e.system)
    }

    @Test fun otherStoresGoThroughDroidDeck() {
        val g = SteamImport.parse("Alan Wake 2.epic", "  dc9d2e595d0e4650b35d659f90d41059  ")!!
        assertEquals("EPIC", g.source)
        assertNull(SteamImport.steamAppId(g))
        assertEquals("droiddeck:EPIC:dc9d2e595d0e4650b35d659f90d41059", SteamImport.toEntry(g).launchSpec)
    }

    @Test fun ignoresSyncJsonHiddenEmptyAndOtherFiles() {
        assertNull(SteamImport.parse(".droiddeck-sync.json", "{}"))
        assertNull(SteamImport.parse(".hidden.steam", "1"))
        assertNull(SteamImport.parse("Empty.steam", "   \n "))
        assertNull(SteamImport.parse("cover.png", "x"))
        assertNull(SteamImport.parse(".steam", "1"))
    }

    @Test fun dedupsAgainstShortcutsManualAndItself() {
        val existing = listOf(
            GameEntry("PC:m:1", "Hades", GameSystem.PC, emptyList(), launchSpec = null),
            GameEntry("PC:s:1", "Portal 2 (GameNative)", GameSystem.PC, emptyList(), launchSpec = "steam:620"),
        )
        val imported = listOf(
            ImportedPcGame("HADES", "1145360", "STEAM"),
            ImportedPcGame("Portal 2", "620", "STEAM"),
            ImportedPcGame("Celeste", "504230", "STEAM"),
            ImportedPcGame("Celeste", "504230", "STEAM"),
        ).map(SteamImport::toEntry)
        val out = SteamImport.dedup(imported, existing)
        assertEquals(listOf("Celeste"), out.map { it.title })
    }

    @Test fun combineKeepsManualAndAddsImports() {
        val all = PcLibrary.combine(
            emptyList(),
            listOf(ManualPcGame("PC:m:1", "Hades", "1145360")),
            listOf(ImportedPcGame("Hades", "1145360", "STEAM"), ImportedPcGame("Celeste", "504230", "STEAM")),
        )
        assertEquals(listOf("Hades", "Celeste"), all.map { it.title })
    }

    @Test fun matchesImagesByTitleOrId() {
        val g = ImportedPcGame("Hades", "1145360", "STEAM")
        assertEquals("u1", SteamImport.matchImage(g, mapOf("hades" to "u1")))
        assertEquals("u2", SteamImport.matchImage(g, mapOf("1145360" to "u2")))
        assertNull(SteamImport.matchImage(g, mapOf("celeste" to "u3")))
    }
}
