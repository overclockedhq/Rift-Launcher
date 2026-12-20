package com.overclocked.launcher.ui.components

import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.5.6: up next queue + pick-for-me pure logic — target
 * formats, default queue order, weighted pick exclusions, and
 * the playtime sub-lines (real time in, never estimated hours
 * left).
 */
class NextWidgetsTest {

    private fun game(id: String) = GameEntry(
        id = id, title = "Game $id", system = GameSystem.SNES,
        emulatorOptions = listOf("Snes9x")
    )

    private fun entry(minutes: Int, lastPlayed: Long = 0L) = PlaytimeEntry(
        totalMinutes = minutes, lastPlayedEpochMs = lastPlayed
    )

    @Test fun upNextTargetRoundTripsAndCapsAtTen() {
        assertEquals(listOf("a", "b"), parseUpNextTarget("a,b"))
        // Eleven ids in, the first ten survive (UP_NEXT_MAX_GAMES).
        assertEquals(
            listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j"),
            parseUpNextTarget("a,b,c,d,e,f,g,h,i,j,k")
        )
        assertEquals(listOf("a"), parseUpNextTarget(" a ,a, "))
        assertEquals(emptyList<String>(), parseUpNextTarget(""))
        assertEquals(
            "a,b,c,d,e,f,g,h,i,j",
            upNextTarget(listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"))
        )
    }

    @Test fun upNextDefaultsContinuePlayingFirst() {
        val games = listOf(game("a"), game("b"), game("c"), game("d"))
        val playtime = mapOf(
            "game:b" to entry(120, lastPlayed = 1000L),
            "game:d" to entry(30, lastPlayed = 2000L)
        )
        // Started games by recency (d, b), then unplayed in
        // library order (a, c) — seeds up to the full queue cap.
        assertEquals(
            listOf("d", "b", "a", "c"),
            upNextDefaults(games, playtime).map { it.id }
        )
    }

    @Test fun upNextSubShowsRealPlaytime() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L
        assertEquals(
            "SNES · not started",
            upNextSub(game("a"), null, now)
        )
        assertEquals(
            "SNES · 11h 5m in · played 2d ago",
            upNextSub(game("a"), entry(665, now - 2 * day), now)
        )
        assertEquals(
            "SNES · 45m in · played today",
            upNextSub(game("a"), entry(45, now), now)
        )
    }

    @Test fun pickTargetRoundTrips() {
        assertEquals("g1" to false, parsePickTarget("g1"))
        assertEquals("g1" to true, parsePickTarget("g1|unplayed"))
        assertEquals(null to false, parsePickTarget(""))
        assertEquals(null to true, parsePickTarget("|unplayed"))
        assertEquals("g1", pickTarget("g1", unplayedOnly = false))
        assertEquals("g1|unplayed", pickTarget("g1", unplayedOnly = true))
    }

    @Test fun pickWeightsFavorUntouchedGames() {
        assertEquals(4, pickWeight(0))
        assertEquals(3, pickWeight(30))
        assertEquals(2, pickWeight(300))
        assertEquals(1, pickWeight(5000))
    }

    @Test fun pickExcludesMostRecentlyPlayed() {
        val games = listOf(game("a"), game("b"))
        val playtime = mapOf("game:a" to entry(600, lastPlayed = 5000L))
        // a is the most recent (and heavily played); b must win.
        repeat(20) { seed ->
            val pick = pickForMeGame(games, playtime, false, null, Random(seed))
            assertEquals("b", pick?.id)
        }
    }

    @Test fun pickRerollAvoidsImmediateRepeat() {
        val games = listOf(game("a"), game("b"))
        repeat(20) { seed ->
            val pick = pickForMeGame(games, emptyMap(), false, "a", Random(seed))
            assertEquals("b", pick?.id)
        }
    }

    @Test fun pickUnplayedOnlyPool() {
        val games = listOf(game("a"), game("b"))
        val playtime = mapOf("game:a" to entry(10, lastPlayed = 1000L))
        repeat(20) { seed ->
            val pick = pickForMeGame(games, playtime, true, null, Random(seed))
            assertEquals("b", pick?.id)
        }
        // Everything played: unplayed-only has nothing to offer.
        val allPlayed = mapOf(
            "game:a" to entry(10), "game:b" to entry(20)
        )
        assertNull(pickForMeGame(games, allPlayed, true, null, Random(1)))
        assertNull(pickForMeGame(emptyList(), emptyMap(), false, null, Random(1)))
    }

    @Test fun pickSingleGamePoolStillPicks() {
        val pick = pickForMeGame(
            listOf(game("a")),
            mapOf("game:a" to entry(600, lastPlayed = 5000L)),
            unplayedOnly = false, excludeId = "a", random = Random(1)
        )
        assertEquals("a", pick?.id)
    }

    @Test fun pickIsWeightedTowardUnplayed() {
        // Three games: "recent" sits out as most recently
        // played, leaving fresh (weight 4) vs sunk (weight 1).
        val games3 = listOf(game("fresh"), game("sunk"), game("recent"))
        val playtime3 = mapOf(
            "game:sunk" to entry(5000, lastPlayed = 1000L),
            "game:recent" to entry(60, lastPlayed = 9000L)
        )
        var freshWins = 0
        repeat(200) { seed ->
            val pick = pickForMeGame(games3, playtime3, false, null, Random(seed))
            assertTrue(pick?.id != "recent")
            if (pick?.id == "fresh") freshWins++
        }
        // 4:1 weighting should land fresh well over half the time.
        assertTrue("fresh won $freshWins/200", freshWins > 120)
        assertEquals("SNES · not started", pickSub(game("x"), null))
        assertEquals("SNES · 2h 15m played", pickSub(game("x"), entry(135)))
    }
}
