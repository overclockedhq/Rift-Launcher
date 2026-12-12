package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.4.5 (wave 1): Rift-native Milestones are computed only from tracked play data. */
class MilestonesTest {
    private fun game(id: String, system: GameSystem = GameSystem.PS2) =
        GameEntry(id = id, title = id, system = system, emulatorOptions = listOf("AetherSX2"))

    private fun entry(minutes: Int, sessions: Int = 1, days: List<Long> = listOf(10L), longest: Int = minutes) =
        PlaytimeEntry(totalMinutes = minutes, sessions = sessions, playedDays = days, longestSessionMinutes = longest)

    @Test fun emptyLibraryUnlocksNothing() {
        val states = Milestones.evaluate(emptyMap(), emptyList(), emptySet(), today = 10L)
        assertEquals(Milestones.CATALOGUE.size, states.size)
        assertTrue(states.none { it.unlocked })
        assertEquals(0, Milestones.totalPoints(states))
    }

    @Test fun firstLaunchAndGettingIntoItUnlockFromRealSessions() {
        val games = listOf(game("PS2:1"))
        val pt = mapOf("game:PS2:1" to entry(minutes = 61))
        val states = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        val byId = states.associateBy { it.def.id }
        assertTrue(byId.getValue("first-launch").unlocked)
        assertTrue(byId.getValue("getting-into-it").unlocked)
        assertFalse(byId.getValue("dedicated").unlocked)
        assertEquals("1.0 / 10 hrs", byId.getValue("dedicated").progressText)
        assertTrue(byId.getValue("first-steps").unlocked)
    }

    @Test fun marathonNeedsOneLongSession() {
        val games = listOf(game("PS2:1"))
        // 200 minutes across short sessions: no marathon.
        val split = entry(minutes = 200, sessions = 10, longest = 30)
        assertFalse(Milestones.evaluate(mapOf("game:PS2:1" to split), games, emptySet(), today = 10L)
            .first { it.def.id == "marathon" }.unlocked)
        // One 200-minute session: marathon.
        val single = entry(minutes = 200, sessions = 1, longest = 200)
        assertTrue(Milestones.evaluate(mapOf("game:PS2:1" to single), games, emptySet(), today = 10L)
            .first { it.def.id == "marathon" }.unlocked)
    }

    @Test fun streakComesFromPlayedDaysAcrossGames() {
        val games = listOf(game("PS2:1"), game("PSP:2", GameSystem.PSP))
        val pt = mapOf(
            "game:PS2:1" to entry(minutes = 10, days = listOf(8L, 9L)),
            "game:PSP:2" to entry(minutes = 10, days = listOf(10L))
        )
        val states = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        val byId = states.associateBy { it.def.id }
        assertTrue(byId.getValue("streak-3").unlocked)
        assertFalse(byId.getValue("streak-7").unlocked)
        assertEquals("3 / 7 days", byId.getValue("streak-7").progressText)
    }

    @Test fun libraryMilestonesCountDistinctGamesAndSystems() {
        val games = listOf(
            game("PS2:1"), game("PS2:2"), game("PSP:3", GameSystem.PSP),
            game("SW:4", GameSystem.SWITCH), game("GC:5", GameSystem.GAMECUBE),
            game("WII:6", GameSystem.WII)
        )
        val pt = games.associate { "game:${it.id}" to entry(minutes = 5) }
        val states = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        val byId = states.associateBy { it.def.id }
        assertFalse(byId.getValue("collector-10").unlocked)
        assertEquals("6 / 10 games", byId.getValue("collector-10").progressText)
        assertTrue(byId.getValue("tourist").unlocked) // 5 systems
    }

    @Test fun beatenIsManualOnly() {
        val games = listOf(game("PS2:1"))
        val pt = mapOf("game:PS2:1" to entry(minutes = 600))
        val noBeaten = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        assertFalse(noBeaten.first { it.def.id == "beaten-1" }.unlocked)
        val beaten = Milestones.evaluate(pt, games, setOf("PS2:1"), today = 10L)
        assertTrue(beaten.first { it.def.id == "beaten-1" }.unlocked)
    }

    @Test fun forGameShowsOnlyPerGameMilestones() {
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        assertTrue(states.all { it.def.category == Milestones.Category.PER_GAME })
        assertTrue(states.first { it.def.id == "getting-into-it" }.unlocked)
        assertEquals("Test Game", states.first().bestGameTitle)
    }

    @Test fun pointsTotalOnlyCountsUnlocked() {
        val games = listOf(game("PS2:1"))
        val pt = mapOf("game:PS2:1" to entry(minutes = 61))
        val states = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        // first-launch 5 + getting-into-it 5 + first-steps 5 = 15.
        assertEquals(15, Milestones.totalPoints(states))
    }

    @Test fun raPointsConvertOntoRiftScale() {
        // 0.5.6 conversion: RA points tiered onto 5 / 10 / 25 / 50.
        assertEquals(0, Milestones.riftPointsForRa(0))
        assertEquals(0, Milestones.riftPointsForRa(-5))
        assertEquals(5, Milestones.riftPointsForRa(1))
        assertEquals(5, Milestones.riftPointsForRa(5))
        assertEquals(10, Milestones.riftPointsForRa(6))
        assertEquals(10, Milestones.riftPointsForRa(10))
        assertEquals(25, Milestones.riftPointsForRa(11))
        assertEquals(25, Milestones.riftPointsForRa(25))
        assertEquals(50, Milestones.riftPointsForRa(26))
        assertEquals(50, Milestones.riftPointsForRa(100))
    }

    @Test fun percentOfCountsUnlockedShare() {
        assertEquals(0, Milestones.percentOf(emptyList()))
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        // 9 per-game milestones; first-launch + getting-into-it unlocked.
        assertEquals(9, states.size)
        assertEquals(22, Milestones.percentOf(states))
        val none = Milestones.forGame(null, "Test Game")
        assertEquals(0, Milestones.percentOf(none))
    }

    @Test fun nextMilestoneIsClosestLocked() {
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        val next = Milestones.nextMilestone(states)
        // Marathon (61 / 180 longest-session minutes) is proportionally
        // closest, ahead of Regular (3 / 10 sessions).
        assertEquals("marathon", next?.def?.id)
        assertEquals("1.0 / 3.0 hrs", next?.progressText)
        // Everything unlocked: no next milestone.
        val mastered = Milestones.forGame(
            entry(minutes = 6000, sessions = 25, longest = 180),
            "Test Game"
        )
        assertTrue(mastered.all { it.unlocked })
        assertEquals(null, Milestones.nextMilestone(mastered))
        assertEquals(180, Milestones.totalPoints(mastered))
        assertEquals(100, Milestones.percentOf(mastered))
    }
}
