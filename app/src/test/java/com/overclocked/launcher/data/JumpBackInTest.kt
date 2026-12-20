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

    @Test fun liveSessionBeatsNewerFoldStamp() {
        // The 0.5.8 widget bug: the previous game folded most
        // recently (newest stamp) while the running game's
        // session is still open, so stamp ranking picked the
        // folded game. The tracked session must win.
        val pt = mapOf("game:PS2:1" to PlaytimeEntry(10, 1_000), "game:PC:dd:steam:504230" to PlaytimeEntry(5, 9_000))
        val session = PlaySession("game:PS2:1", 5_000, suspendedAtEpochMs = 6_000)
        assertEquals(
            "Okami",
            JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.ALIVE)?.title
        )
        // UNKNOWN (death unproven) keeps the live game too.
        assertEquals(
            "Okami",
            JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.UNKNOWN)?.title
        )
    }

    @Test fun deadSessionFallsBackToStamps() {
        val pt = mapOf("game:PS2:1" to PlaytimeEntry(10, 1_000), "game:PC:dd:steam:504230" to PlaytimeEntry(5, 9_000))
        val session = PlaySession("game:PS2:1", 5_000, suspendedAtEpochMs = 6_000)
        assertEquals(
            "Celeste",
            JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.DEAD)?.title
        )
    }

    @Test fun sessionForRemovedGameFallsBackToStamps() {
        val pt = mapOf("game:PS2:1" to PlaytimeEntry(10, 1_000))
        val session = PlaySession("game:gone", 5_000, suspendedAtEpochMs = 6_000)
        assertEquals(
            "Okami",
            JumpBackIn.resolve(pt, listOf(rom), emptyList(), activeSession = session, activeState = RunningState.ALIVE)?.title
        )
    }

    @Test fun rankedPutsSessionFirstThenRecencyWithoutDuplicates() {
        // The hero's Also-recent rail reads slots 2..5: the live
        // session leads even with an older stamp, the rest follow
        // by recency, and the session game is not repeated.
        val pt = mapOf(
            "game:PS2:1" to PlaytimeEntry(10, 1_000),
            "game:PC:dd:steam:504230" to PlaytimeEntry(5, 9_000),
            "app:com.mihoyo.genshin" to PlaytimeEntry(3, 5_000),
        )
        val session = PlaySession("game:PS2:1", 5_000, suspendedAtEpochMs = 6_000)
        assertEquals(
            listOf("Okami", "Celeste", "Genshin"),
            JumpBackIn.resolveRanked(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.ALIVE).map { it.title }
        )
        // Slot 1 of the ranking is exactly what resolve returns.
        assertEquals(
            JumpBackIn.resolve(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.ALIVE)?.id,
            JumpBackIn.resolveRanked(pt, listOf(rom, pc), listOf(app), activeSession = session, activeState = RunningState.ALIVE).firstOrNull()?.id
        )
        // Without a session the ranking is pure recency.
        assertEquals(
            listOf("Celeste", "Genshin", "Okami"),
            JumpBackIn.resolveRanked(pt, listOf(rom, pc), listOf(app)).map { it.title }
        )
    }

    @Test fun liveAppSessionWins() {
        val pt = mapOf("game:PS2:1" to PlaytimeEntry(10, 9_000))
        val session = PlaySession("app:com.mihoyo.genshin", 5_000, "com.mihoyo.genshin", suspendedAtEpochMs = 6_000)
        assertEquals(
            "app:com.mihoyo.genshin",
            JumpBackIn.resolve(pt, listOf(rom), listOf(app), activeSession = session, activeState = RunningState.ALIVE)?.id
        )
    }
}
