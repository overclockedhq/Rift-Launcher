package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JumpBackInTest {
    private val rom = GameEntry("PS2:1", "Okami", GameSystem.PS2, emptyList())
    private val pc = GameEntry("PC:dd:steam:504230", "Celeste", GameSystem.PC, emptyList(), launchSpec = "steam:504230")
    private val app = InstalledApp("com.mihoyo.genshin", "Genshin", AppCategory.entries.first())

    @Test fun picksMostRecentAcrossSources() {
        val pt = mapOf("game:PS2:1" to PlaytimeEntry(10, 1_000), "game:PC:dd:steam:504230" to PlaytimeEntry(5, 3_000))
        assertEquals("Celeste", JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), mapOf("com.mihoyo.genshin" to 2_000))?.title)
        assertEquals("app:com.mihoyo.genshin", JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), mapOf("com.mihoyo.genshin" to 9_000))?.id)
    }

    @Test fun skipsGamesNoLongerInLibrary() {
        val pt = mapOf("game:gone" to PlaytimeEntry(1, 9_000), "game:PS2:1" to PlaytimeEntry(1, 1_000))
        assertEquals("Okami", JumpBackIn.resolve(pt, listOf(rom), emptyList())?.title)
        assertNull(JumpBackIn.resolve(emptyMap(), listOf(rom), emptyList()))
    }
}
