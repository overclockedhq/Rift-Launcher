package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home refresh phase 6 (Dec 19, 2026): dual-source widget
 * placement — uniqueness keyed by widget + source (per game +
 * source for the per-game widget), the offered-source order
 * (Achievements first, then Milestones; block only when both
 * are placed), the Y-sheet source swap, and the weekly
 * Rift-points math (award log + milestone achieved dates;
 * pre-tracking awards carry no dates and never count toward
 * the week).
 */
class WidgetSourcesTest {

    private fun widget(
        id: String,
        type: HomeWidgetType,
        target: String,
        page: Int = 0
    ) = HomeWidget(id, type, id, target, 0, TileSize(2f / 6f, 192f), page = page)

    @Test fun achievementGameTargetRoundTrips() {
        assertEquals("SNES:game1", achievementGameTarget("SNES:game1", false))
        assertEquals(
            "SNES:game1|milestones", achievementGameTarget("SNES:game1", true)
        )
        assertEquals(
            "SNES:game1" to false, parseAchievementGameTarget("SNES:game1")
        )
        assertEquals(
            "SNES:game1" to true, parseAchievementGameTarget("SNES:game1|milestones")
        )
        // A "|" elsewhere in the id survives the suffix strip.
        assertEquals(
            "SNES:a|b" to true, parseAchievementGameTarget("SNES:a|b|milestones")
        )
    }

    @Test fun dualSourceKeysSeparateSources() {
        // Next unlock: achievements vs milestones.
        assertTrue(
            dualSourceKey(HomeWidgetType.RA_NEXT_UNLOCK, "") !=
                dualSourceKey(HomeWidgetType.RA_NEXT_UNLOCK, "milestones")
        )
        // Points: RA vs Rift.
        assertTrue(
            dualSourceKey(HomeWidgetType.ACHIEVEMENT_POINTS, "") !=
                dualSourceKey(HomeWidgetType.ACHIEVEMENT_POINTS, "rift")
        )
        // Per game: same game, both sources differ; different
        // games never collide.
        assertTrue(
            dualSourceKey(HomeWidgetType.ACHIEVEMENT_GAME, "g1") !=
                dualSourceKey(HomeWidgetType.ACHIEVEMENT_GAME, "g1|milestones")
        )
        assertTrue(
            dualSourceKey(HomeWidgetType.ACHIEVEMENT_GAME, "g1") !=
                dualSourceKey(HomeWidgetType.ACHIEVEMENT_GAME, "g2")
        )
        // Non-dual widgets have no source key.
        assertNull(dualSourceKey(HomeWidgetType.CLOCK, ""))
        assertNull(dualSourceKey(HomeWidgetType.GAME, "g1"))
    }

    @Test fun offeredSourceOrderAndBlock() {
        // Next unlock: achievements first, then milestones,
        // then blocked (the mockup's third attempt).
        assertEquals(
            "", missingDualSourceTarget(HomeWidgetType.RA_NEXT_UNLOCK, emptyList())
        )
        assertEquals(
            "milestones",
            missingDualSourceTarget(HomeWidgetType.RA_NEXT_UNLOCK, listOf(""))
        )
        assertNull(
            missingDualSourceTarget(
                HomeWidgetType.RA_NEXT_UNLOCK, listOf("", "milestones")
            )
        )
        // Placing milestones first (via Y) offers achievements.
        assertEquals(
            "",
            missingDualSourceTarget(HomeWidgetType.RA_NEXT_UNLOCK, listOf("milestones"))
        )
        // Points: RA first, then Rift, then blocked.
        assertEquals(
            "", missingDualSourceTarget(HomeWidgetType.ACHIEVEMENT_POINTS, emptyList())
        )
        assertEquals(
            "rift",
            missingDualSourceTarget(HomeWidgetType.ACHIEVEMENT_POINTS, listOf(""))
        )
        assertNull(
            missingDualSourceTarget(
                HomeWidgetType.ACHIEVEMENT_POINTS, listOf("", "rift")
            )
        )
        // Per game: keyed by game + source.
        assertEquals(
            "g1",
            missingDualSourceTarget(HomeWidgetType.ACHIEVEMENT_GAME, emptyList(), "g1")
        )
        assertEquals(
            "g1|milestones",
            missingDualSourceTarget(
                HomeWidgetType.ACHIEVEMENT_GAME, listOf("g1"), "g1"
            )
        )
        assertNull(
            missingDualSourceTarget(
                HomeWidgetType.ACHIEVEMENT_GAME, listOf("g1", "g1|milestones"), "g1"
            )
        )
        // Another game's placements never block this game.
        assertEquals(
            "g2",
            missingDualSourceTarget(
                HomeWidgetType.ACHIEVEMENT_GAME, listOf("g1", "g1|milestones"), "g2"
            )
        )
    }

    @Test fun sourceChangeSwapsInsteadOfDuplicating() {
        val widgets = listOf(
            widget("next-a", HomeWidgetType.RA_NEXT_UNLOCK, ""),
            widget("next-b", HomeWidgetType.RA_NEXT_UNLOCK, "milestones")
        )
        // Switching next-a to milestones swaps the pair.
        val swapped = retargetWithSourceSwap(widgets, "next-a", "milestones", "Next unlock")
        assertEquals("milestones", swapped.first { it.id == "next-a" }.target)
        assertEquals("", swapped.first { it.id == "next-b" }.target)
        // No duplicate key ever results.
        val keys = swapped.map { dualSourceKey(it.type, it.target) }
        assertEquals(keys.size, keys.toSet().size)
        // A collision-free change is a plain retarget.
        val single = listOf(widget("next-a", HomeWidgetType.RA_NEXT_UNLOCK, ""))
        val changed = retargetWithSourceSwap(single, "next-a", "milestones", "Next unlock")
        assertEquals("milestones", changed.single().target)
        // The swap is page-scoped: the same source on another
        // page is untouched.
        val twoPages = listOf(
            widget("next-a", HomeWidgetType.RA_NEXT_UNLOCK, "", page = 0),
            widget("next-b", HomeWidgetType.RA_NEXT_UNLOCK, "milestones", page = 1)
        )
        val pageChanged = retargetWithSourceSwap(
            twoPages, "next-a", "milestones", "Next unlock"
        )
        assertEquals("milestones", pageChanged.first { it.id == "next-a" }.target)
        assertEquals("milestones", pageChanged.first { it.id == "next-b" }.target)
        // Per-game: changing game onto a taken game+source
        // swaps the two widgets' games.
        val perGame = listOf(
            widget("ach-a", HomeWidgetType.ACHIEVEMENT_GAME, "g1"),
            widget("ach-b", HomeWidgetType.ACHIEVEMENT_GAME, "g2")
        )
        val gameSwapped = retargetWithSourceSwap(perGame, "ach-a", "g2", "Game g2")
        assertEquals("g2", gameSwapped.first { it.id == "ach-a" }.target)
        assertEquals("g1", gameSwapped.first { it.id == "ach-b" }.target)
    }

    @Test fun awardLogParsesAndWindows() {
        val log = parseRiftAwardLog(
            setOf("101:1000:25", "102:2000:10", "bad-entry", "103:nope:5", "104:3000")
        )
        assertEquals(setOf(101, 102), log.keys)
        assertEquals(RiftAward(1000L, 25), log[101])
        // Window is inclusive at weekStart.
        assertEquals(35, riftWeeklyPoints(log.values, weekStartMs = 1000L))
        assertEquals(10, riftWeeklyPoints(log.values, weekStartMs = 1001L))
        assertEquals(0, riftWeeklyPoints(log.values, weekStartMs = 5000L))
        // Pre-log awards are simply absent — nothing fabricated.
        assertEquals(0, riftWeeklyPoints(emptyList(), weekStartMs = 0L))
    }

    @Test fun awardTimestampUsesEarnedDate() {
        val now = 1_700_000_000_000L
        // RA's "yyyy-MM-dd HH:mm:ss" shape: the award lands on
        // the earned day (local midnight), not sync day.
        val earned = riftAwardEpochMs("2023-11-10 08:30:00", now)
        val zone = java.time.ZoneId.systemDefault()
        assertEquals(
            java.time.LocalDate.of(2023, 11, 10).atStartOfDay(zone)
                .toInstant().toEpochMilli(),
            earned
        )
        // Missing or unparseable dates fall back to award time.
        assertEquals(now, riftAwardEpochMs(null, now))
        assertEquals(now, riftAwardEpochMs("", now))
        assertEquals(now, riftAwardEpochMs("not-a-date", now))
    }

    @Test fun weekStartIsSevenDaysAgoMidnight() {
        val zone = java.time.ZoneId.systemDefault()
        val now = java.time.LocalDate.of(2026, 12, 19)
            .atTime(15, 23).atZone(zone).toInstant().toEpochMilli()
        assertEquals(
            java.time.LocalDate.of(2026, 12, 12).atStartOfDay(zone)
                .toInstant().toEpochMilli(),
            riftWeekStartMs(now)
        )
    }

    @Test fun milestoneWeeklyCountsOnlyTimestampedInWindow() {
        fun state(id: String, points: Int, unlocked: Boolean) = Milestones.State(
            def = Milestones.Def(
                id, id, "", points, Milestones.Category.LIBRARY,
                Milestones.Tier.EASY, Milestones.Kind.TOTAL_MINUTES, 1
            ),
            unlocked = unlocked,
            progressText = "",
            progressFraction = if (unlocked) 1f else 0f
        )
        val states = listOf(
            state("in-window", 100, unlocked = true),
            state("before-window", 200, unlocked = true),
            state("no-timestamp", 300, unlocked = true),
            state("locked", 400, unlocked = false)
        )
        val earnedAt = mapOf(
            "in-window" to 5000L,
            "before-window" to 1000L,
            "locked" to 6000L
        )
        // Only the timestamped, unlocked, in-window milestone
        // pays into the week; lifetime stays exact.
        assertEquals(100, Milestones.weeklyPoints(states, earnedAt, weekStartMs = 2000L))
        assertEquals(600, Milestones.totalPoints(states))
        // The app-wide Rift total: milestones + RA-converted.
        assertEquals(650, Milestones.riftPointsTotal(states, raRiftPoints = 50))
    }
}
