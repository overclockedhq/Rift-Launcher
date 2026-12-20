package com.overclocked.launcher.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 0.5.6: the next-unlock heuristic — highest completion game
 * first (ties to most recently played), then lowest display
 * order (ties to the more commonly earned) — plus streak and
 * last-unlock labels.
 */
class RaNextUnlockTest {

    private fun game(id: String) = GameEntry(
        id = id, title = "Game $id", system = GameSystem.SNES,
        emulatorOptions = listOf("Snes9x")
    )

    private fun ach(
        id: Int,
        unlocked: Boolean,
        displayOrder: Int = id,
        numAwarded: Int = 0,
        earnedDate: String? = null
    ) = RetroAchievements.RaAchievement(
        id = id,
        title = "Achievement $id",
        description = "",
        points = 10,
        unlocked = unlocked,
        earnedDate = earnedDate,
        numAwarded = numAwarded,
        displayOrder = displayOrder
    )

    private fun progress(
        gameId: Int,
        achievements: List<RetroAchievements.RaAchievement>
    ) = RetroAchievements.RaGameProgress(
        gameId = gameId, title = "Set $gameId", achievements = achievements
    )

    @Test fun picksHighestCompletionGame() {
        val nearlyDone = progress(
            1, listOf(ach(1, true), ach(2, true), ach(3, true), ach(4, false))
        )
        val barelyStarted = progress(
            2, listOf(ach(5, true), ach(6, false), ach(7, false), ach(8, false))
        )
        val next = RetroAchievements.closestUnlock(
            listOf(game("a") to barelyStarted, game("b") to nearlyDone)
        ) { 0L }
        assertEquals("b", next?.game?.id)
        assertEquals(4, next?.achievement?.id)
    }

    @Test fun completionTieGoesToMostRecentlyPlayed() {
        val one = progress(1, listOf(ach(1, true), ach(2, false)))
        val two = progress(2, listOf(ach(3, true), ach(4, false)))
        val next = RetroAchievements.closestUnlock(
            listOf(game("a") to one, game("b") to two)
        ) { id -> if (id == "b") 2000L else 1000L }
        assertEquals("b", next?.game?.id)
    }

    @Test fun nextIsLowestDisplayOrderThenMostAwarded() {
        val set = progress(
            1,
            listOf(
                ach(1, true),
                ach(2, false, displayOrder = 5, numAwarded = 900),
                ach(3, false, displayOrder = 3, numAwarded = 10),
                ach(4, false, displayOrder = 3, numAwarded = 50)
            )
        )
        val next = RetroAchievements.closestUnlock(listOf(game("a") to set)) { 0L }
        // Display order 3 beats 5; within order 3, more awarded wins.
        assertEquals(4, next?.achievement?.id)
    }

    @Test fun rankedListIsClosestFirstAndStartsWithClosestUnlock() {
        val nearlyDone = progress(
            1, listOf(ach(1, true), ach(2, true), ach(3, true), ach(4, false))
        )
        val halfway = progress(
            2, listOf(ach(5, true), ach(6, true), ach(7, false), ach(8, false))
        )
        val barelyStarted = progress(
            3, listOf(ach(9, true), ach(10, false), ach(11, false), ach(12, false))
        )
        val matched = listOf(
            game("c") to barelyStarted,
            game("a") to nearlyDone,
            game("b") to halfway
        )
        val ranked = RetroAchievements.closestUnlocks(matched, { 0L }, limit = 5)
        assertEquals(listOf("a", "b", "c"), ranked.map { it.game.id })
        assertEquals(listOf(4, 7, 10), ranked.map { it.achievement.id })
        // The first ranked entry is the single closest unlock.
        assertEquals(
            RetroAchievements.closestUnlock(matched) { 0L }?.achievement?.id,
            ranked.first().achievement.id
        )
        // The limit caps the list (Small 1 / Medium 2 / Large 5).
        assertEquals(2, RetroAchievements.closestUnlocks(matched, { 0L }, limit = 2).size)
        assertEquals(0, RetroAchievements.closestUnlocks(matched, { 0L }, limit = 0).size)
    }

    @Test fun completeSetsHaveNoNextUnlock() {
        val done = progress(1, listOf(ach(1, true), ach(2, true)))
        assertNull(
            RetroAchievements.closestUnlock(listOf(game("a") to done)) { 0L }
        )
        assertNull(RetroAchievements.closestUnlock(emptyList()) { 0L })
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        val today = LocalDate.of(2026, 12, 12)
        val days = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(4))
        assertEquals(3, RetroAchievements.unlockStreakDays(days, today))
        // Nothing today yet: yesterday's streak still stands.
        assertEquals(
            2,
            RetroAchievements.unlockStreakDays(
                setOf(today.minusDays(1), today.minusDays(2)), today
            )
        )
        assertEquals(0, RetroAchievements.unlockStreakDays(setOf(today.minusDays(3)), today))
    }

    @Test fun lastUnlockLabelUsesNewestEarnedDate() {
        val now = java.time.LocalDateTime.of(2026, 12, 12, 12, 0)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val set = progress(
            1,
            listOf(
                ach(1, true, earnedDate = "2026-12-10T09:00:00"),
                ach(2, true, earnedDate = "2026-12-12T10:00:00"),
                ach(3, false)
            )
        )
        assertEquals("2h ago", RetroAchievements.lastUnlockAgoLabel(listOf(set), now))
        assertNull(
            RetroAchievements.lastUnlockAgoLabel(
                listOf(progress(2, listOf(ach(4, false)))), now
            )
        )
    }

    @Test fun badgeUrlUsesLockedVariantWhileLocked() {
        assertEquals(
            "https://media.retroachievements.org/Badge/12345_lock.png",
            RetroAchievements.badgeUrl("12345", unlocked = false)
        )
        assertEquals(
            "https://media.retroachievements.org/Badge/12345.png",
            RetroAchievements.badgeUrl("12345", unlocked = true)
        )
        assertNull(RetroAchievements.badgeUrl(null, unlocked = false))
        assertNull(RetroAchievements.badgeUrl(" ", unlocked = true))
    }
}
