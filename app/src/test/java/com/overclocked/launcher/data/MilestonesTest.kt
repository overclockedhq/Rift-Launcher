package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rift-native Milestones are computed only from tracked play data. */
class MilestonesTest {
    private fun game(id: String, system: GameSystem = GameSystem.PS2) =
        GameEntry(id = id, title = id, system = system, emulatorOptions = listOf("AetherSX2"))

    private fun entry(minutes: Int, sessions: Int = 1, days: List<Long> = listOf(10L), longest: Int = minutes) =
        PlaytimeEntry(totalMinutes = minutes, sessions = sessions, playedDays = days, longestSessionMinutes = longest)

    private fun byId(states: List<Milestones.State>) = states.associateBy { it.def.id }

    @Test fun catalogueIs62WithShippedIdsPreserved() {
        assertEquals(62, Milestones.CATALOGUE.size)
        assertEquals(62, Milestones.CATALOGUE.map { it.id }.toSet().size)
        // The 9 overlaps keep their shipped IDs (nobody loses a badge).
        val overlaps = listOf(
            "getting-into-it", "dedicated", "hardcore", "legend", "tourist",
            "streak-7", "streak-30", "beaten-1", "beaten-5"
        )
        val ids = Milestones.CATALOGUE.map { it.id }.toSet()
        assertTrue(ids.containsAll(overlaps))
        // All 23 shipped milestones survive the merge.
        val shipped = listOf(
            "first-launch", "getting-into-it", "dedicated", "obsessed", "hardcore",
            "legend", "marathon", "regular", "devoted", "streak-3", "streak-7",
            "streak-30", "first-steps", "collector-10", "collector-25", "collector-50",
            "collector-100", "tourist", "total-10", "total-50", "total-100",
            "beaten-1", "beaten-5"
        )
        assertTrue(ids.containsAll(shipped))
        // Rescaled points: shipped 23 land on the 50–1,500 scale.
        val points = Milestones.CATALOGUE.associate { it.id to it.points }
        assertEquals(50, points["first-launch"])
        assertEquals(150, points["dedicated"])
        assertEquals(1000, points["legend"])
        assertEquals(1500, points["rift-legend"])
    }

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
        val byId = byId(states)
        assertTrue(byId.getValue("first-launch").unlocked)
        assertTrue(byId.getValue("getting-into-it").unlocked)
        assertFalse(byId.getValue("dedicated").unlocked)
        assertEquals("1.0 / 10 hrs", byId.getValue("dedicated").progressText)
        assertTrue(byId.getValue("first-steps").unlocked)
    }

    @Test fun marathonNeedsOneLongSession() {
        val games = listOf(game("PS2:1"))
        val split = entry(minutes = 200, sessions = 10, longest = 30)
        assertFalse(Milestones.evaluate(mapOf("game:PS2:1" to split), games, emptySet(), today = 10L)
            .first { it.def.id == "marathon" }.unlocked)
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
        val byId = byId(states)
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
        val byId = byId(states)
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

    @Test fun forGameShowsPerGameMilestonesPlusComebackAndBacklog() {
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        assertTrue(states.all { it.def.category == Milestones.Category.PER_GAME })
        assertTrue(states.first { it.def.id == "getting-into-it" }.unlocked)
        assertEquals("Test Game", states.first().bestGameTitle)
        assertTrue(states.any { it.def.id == "comeback-kid" })
        assertTrue(states.any { it.def.id == "backlog-breaker" })
    }

    @Test fun pointsTotalOnlyCountsUnlocked() {
        val games = listOf(game("PS2:1"))
        val pt = mapOf("game:PS2:1" to entry(minutes = 61))
        val states = Milestones.evaluate(pt, games, emptySet(), today = 10L)
        // Rescaled: first-launch 50 + getting-into-it 50 + first-steps 50
        // + settled-in needs 300 min, so 150 total.
        assertEquals(150, Milestones.totalPoints(states))
    }

    @Test fun raPointsConvertOntoRiftScale() {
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
        // 11 per-game milestones; first-launch + getting-into-it unlocked.
        assertEquals(11, states.size)
        assertEquals(18, Milestones.percentOf(states))
        val none = Milestones.forGame(null, "Test Game")
        assertEquals(0, Milestones.percentOf(none))
    }

    @Test fun nextMilestoneIsClosestLocked() {
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        val next = Milestones.nextMilestone(states)
        assertEquals("marathon", next?.def?.id)
        assertEquals("1.0 / 3.0 hrs", next?.progressText)
        val mastered = Milestones.forGame(
            entry(minutes = 6000, sessions = 25, longest = 180),
            "Test Game",
            Milestones.GameMilestoneExtras(comebackEarned = true, backlogEarned = true)
        )
        assertTrue(mastered.all { it.unlocked })
        assertEquals(null, Milestones.nextMilestone(mastered))
        assertEquals(3000, Milestones.totalPoints(mastered))
        assertEquals(100, Milestones.percentOf(mastered))
    }

    @Test fun nextMilestonesRanksClosestFirst() {
        val states = Milestones.forGame(entry(minutes = 61, sessions = 3, longest = 61), "Test Game")
        val ranked = Milestones.nextMilestones(states, limit = 5)
        // Ranked by progress fraction, highest first; the head
        // is the single next milestone.
        assertEquals(Milestones.nextMilestone(states)?.def?.id, ranked.first().def.id)
        assertTrue(ranked.all { !it.unlocked })
        assertTrue(
            ranked.zipWithNext().all { (a, b) -> a.progressFraction >= b.progressFraction }
        )
        assertEquals(2, Milestones.nextMilestones(states, limit = 2).size)
        assertEquals(0, Milestones.nextMilestones(states, limit = 0).size)
    }

    // ---- 0.6.0 new kinds ----

    @Test fun games15MinUsesTheHonestyRule() {
        val games = listOf(game("PS2:1"), game("PS2:2"), game("PS2:3"), game("PS2:4"))
        val pt = mapOf(
            "game:PS2:1" to entry(minutes = 20),
            "game:PS2:2" to entry(minutes = 15),
            "game:PS2:3" to entry(minutes = 16),
            "game:PS2:4" to entry(minutes = 5) // played, but under 15 min
        )
        val byId = byId(Milestones.evaluate(Milestones.MilestoneInputs(playtime = pt, games = games, todayLocal = 10L)))
        assertTrue(byId.getValue("warming-up").unlocked)
        assertFalse(byId.getValue("rotation-player").unlocked)
        // The shipped Collector ladder still counts the 5-minute game.
        assertEquals("4 / 10 games", byId.getValue("collector-10").progressText)
    }

    @Test fun librarySizeFavoritesAndPlaylists() {
        val games = (1..30).map { game("PS2:$it") }
        val inputs = Milestones.MilestoneInputs(
            games = games,
            favoriteIds = setOf("PS2:1", "PS2:2", "PS2:3", "PS2:4", "PS2:5"),
            playlistCount = 1,
            todayLocal = 10L,
        )
        val byId = byId(Milestones.evaluate(inputs))
        assertTrue(byId.getValue("shelf-builder").unlocked)
        assertFalse(byId.getValue("century-shelf").unlocked)
        assertTrue(byId.getValue("favorite-found").unlocked)
        assertTrue(byId.getValue("curator").unlocked)
    }

    @Test fun ledgerDrivesStreakDistinctDaysAndDoubleFeature() {
        val ledger = mapOf(
            8L to DayLedger(minutes = 30, gameIds = setOf("PS2:1")),
            9L to DayLedger(minutes = 5, gameIds = setOf("PS2:1")), // under 10 min: no streak day
            10L to DayLedger(minutes = 45, gameIds = setOf("PS2:1", "PSP:2")),
        )
        val byId = byId(Milestones.evaluate(Milestones.MilestoneInputs(dayLedger = ledger, todayLocal = 10L)))
        assertTrue(byId.getValue("double-feature").unlocked)
        assertFalse(byId.getValue("streak-3").unlocked) // day 9 breaks the 10-min streak
        assertEquals("2 / 3 days", byId.getValue("back-again").progressText)
        // Seeded legacy days qualify even with unknown minutes.
        val seeded = ledger + (9L to DayLedger(seeded = true))
        val byId2 = byId(Milestones.evaluate(Milestones.MilestoneInputs(dayLedger = seeded, todayLocal = 10L)))
        assertTrue(byId2.getValue("streak-3").unlocked)
    }

    @Test fun weekendWarriorNeedsSaturdayPlusSunday() {
        // Epoch day 19723 = Saturday 2024-01-06.
        val sat = java.time.LocalDate.of(2024, 1, 6).toEpochDay()
        val ledger = mapOf(
            sat to DayLedger(minutes = 200, gameIds = setOf("PS2:1")),
            sat + 1 to DayLedger(minutes = 100, gameIds = setOf("PS2:1")),
        )
        val byId = byId(Milestones.evaluate(Milestones.MilestoneInputs(dayLedger = ledger, todayLocal = sat + 1)))
        assertTrue(byId.getValue("weekend-warrior").unlocked)
        val short = mapOf(sat to DayLedger(minutes = 299, gameIds = setOf("PS2:1")))
        val byId2 = byId(Milestones.evaluate(Milestones.MilestoneInputs(dayLedger = short, todayLocal = sat)))
        assertFalse(byId2.getValue("weekend-warrior").unlocked)
    }

    @Test fun decadesAndGenreMasterFromMetadata() {
        val games = listOf(game("PS2:1"), game("PSP:2", GameSystem.PSP), game("SW:3", GameSystem.SWITCH))
        val pt = games.associate { "game:${it.id}" to entry(minutes = 120) }
        val metadata = mapOf(
            "PS2:1" to GameMetadata(releaseYear = 2001, genres = listOf("Action", "RPG")),
            "PSP:2" to GameMetadata(releaseYear = 2006, genres = listOf("RPG")),
            "SW:3" to GameMetadata(releaseYear = 2019, genres = listOf("Platformer")),
        )
        val inputs = Milestones.MilestoneInputs(
            playtime = pt, games = games, metadata = metadata,
            beatenIds = setOf("PS2:1", "SW:3"), todayLocal = 10L,
        )
        val byId = byId(Milestones.evaluate(inputs))
        // 2000s + 2010s = 2 decades.
        assertFalse(byId.getValue("time-traveler").unlocked)
        assertEquals("2 / 3 decades", byId.getValue("time-traveler").progressText)
        // Beaten genres: Action, RPG, Platformer = 3 of 10.
        assertFalse(byId.getValue("genre-master").unlocked)
        assertTrue(byId.getValue("genre-master").progressText.startsWith("3 of 10 genres"))
        // Finish What You Started needs a beaten 5h+ game: 120 min is not enough.
        assertFalse(byId.getValue("finish-what-you-started").unlocked)
        assertTrue(byId.getValue("unfinished-business").unlocked)
    }

    @Test fun genreMasterUnlocksAtTenBeatenGenres() {
        val games = (1..10).map { game("PS2:$it") }
        val metadata = games.mapIndexed { i, g ->
            g.id to GameMetadata(genres = listOf("genre-$i"))
        }.toMap()
        val inputs = Milestones.MilestoneInputs(
            games = games, metadata = metadata,
            beatenIds = games.map { it.id }.toSet(), todayLocal = 10L,
        )
        assertTrue(byId(Milestones.evaluate(inputs)).getValue("genre-master").unlocked)
    }

    @Test fun systemsWithMinutesNeedsAnHourEach() {
        val games = listOf(game("PS2:1"), game("PSP:2", GameSystem.PSP), game("SW:3", GameSystem.SWITCH))
        val pt = mapOf(
            "game:PS2:1" to entry(minutes = 90),
            "game:PSP:2" to entry(minutes = 61),
            "game:SW:3" to entry(minutes = 30),
        )
        val byId = byId(Milestones.evaluate(Milestones.MilestoneInputs(playtime = pt, games = games, todayLocal = 10L)))
        assertEquals("2 / 10 systems at 1h+", byId.getValue("console-tour").progressText)
        assertTrue(byId.getValue("two-worlds").unlocked)
    }

    @Test fun raHunterShutterbugAndCoverArtist() {
        val games = (1..25).map { game("PS2:$it") }
        val noPerm = Milestones.MilestoneInputs(
            games = games, raAwardedCount = 120, raLinked = true,
            capturesCount = null, customArtGameIds = games.map { it.id }.toSet(),
            todayLocal = 10L,
        )
        val byId = byId(Milestones.evaluate(noPerm))
        assertTrue(byId.getValue("ra-hunter").unlocked)
        assertEquals("Needs captures access", byId.getValue("shutterbug").progressText)
        assertFalse(byId.getValue("shutterbug").unlocked)
        assertTrue(byId.getValue("cover-artist").unlocked)
        val withPerm = noPerm.copy(capturesCount = 50)
        assertTrue(byId(Milestones.evaluate(withPerm)).getValue("shutterbug").unlocked)
        val unlinked = noPerm.copy(raLinked = false, raAwardedCount = 0)
        assertEquals(
            "Link RetroAchievements to chase this",
            byId(Milestones.evaluate(unlinked)).getValue("ra-hunter").progressText
        )
    }

    @Test fun seasonsAndWindowMinutes() {
        val inputs = Milestones.MilestoneInputs(
            seasonsPlayed = setOf(0, 1, 2, 3),
            windowMinutes = mapOf("night-owl" to 20, "early-bird" to 19),
            todayLocal = 10L,
        )
        val byId = byId(Milestones.evaluate(inputs))
        assertTrue(byId.getValue("season-pass").unlocked)
        assertTrue(byId.getValue("night-owl").unlocked)
        assertFalse(byId.getValue("early-bird").unlocked)
        assertEquals("1 min to go", byId.getValue("early-bird").remainingText)
    }

    @Test fun eventFlagsUnlockAndEarnedStoreNeverUnEarns() {
        val games = listOf(game("PS2:1"))
        val inputs = Milestones.MilestoneInputs(
            games = games,
            eventFlags = setOf("comeback-kid", "one-more-world"),
            earnedIds = setOf("streak-7"),
            todayLocal = 10L,
        )
        val byId = byId(Milestones.evaluate(inputs))
        assertTrue(byId.getValue("comeback-kid").unlocked)
        assertTrue(byId.getValue("one-more-world").unlocked)
        // Earned store: streak-7 stays earned with no live streak.
        val streak7 = byId.getValue("streak-7")
        assertTrue(streak7.unlocked)
        assertFalse(streak7.liveUnlocked)
        assertEquals(1f, streak7.progressFraction)
    }

    @Test fun backlogProgressUsesTrackingStartFloor() {
        val games = listOf(game("PS2:1"))
        val dayMs = 86_400_000L
        val inputs = Milestones.MilestoneInputs(
            games = games,
            gameFirstSeenMs = mapOf("PS2:1" to 0L),
            trackingStartMs = 100 * dayMs,
            nowMs = 150 * dayMs,
            todayLocal = 150L,
        )
        val backlog = byId(Milestones.evaluate(inputs)).getValue("backlog-breaker")
        // Clock starts at tracking start (day 100), not first-seen (day 0).
        assertEquals("50 / 90 days unlaunched", backlog.progressText)
        assertFalse(backlog.unlocked)
    }
}
