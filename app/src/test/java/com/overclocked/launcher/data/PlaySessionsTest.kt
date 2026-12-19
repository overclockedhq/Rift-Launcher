package com.overclocked.launcher.data

import com.overclocked.launcher.data.PlaySessions.Event
import com.overclocked.launcher.data.PlaySessions.PAUSED
import com.overclocked.launcher.data.PlaySessions.RESUMED
import com.overclocked.launcher.data.PlaySessions.SCREEN_OFF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.3.4: playtime session math. */
class PlaySessionsTest {
    private val emu = "come.nanodata.armsx2"
    private val min = 60_000L

    @Test fun noEventsForPackageFallsBackToWallClock() {
        val events = listOf(Event(RESUMED, 0, "other.app"))
        assertNull(PlaySessions.foregroundMs(events, emu, 0, 10 * min))
        assertNull(PlaySessions.foregroundMs(emptyList(), emu, 0, 10 * min))
    }

    @Test fun simpleForegroundInterval() {
        val events = listOf(Event(RESUMED, 1 * min, emu), Event(PAUSED, 31 * min, emu))
        assertEquals(30 * min, PlaySessions.foregroundMs(events, emu, 0, 40 * min))
    }

    @Test fun screenOffTimeIsNotCounted() {
        val events = listOf(
            Event(RESUMED, 0, emu),
            Event(SCREEN_OFF, 10 * min, null),
            Event(RESUMED, 70 * min, emu), // screen back on, game resumes
            Event(PAUSED, 80 * min, emu)
        )
        assertEquals(20 * min, PlaySessions.foregroundMs(events, emu, 0, 90 * min))
    }

    @Test fun stillInForegroundAtSessionEndCountsToEnd() {
        val events = listOf(Event(RESUMED, 5 * min, emu))
        assertEquals(15 * min, PlaySessions.foregroundMs(events, emu, 0, 20 * min))
    }

    // 0.5.6: the Today widget's per-day bucket.
    @Test fun dayBucketAccumulatesWithinADayAndResetsOnANewDay() {
        val dayMs = 86_400_000L
        val dayOne = 20_000 * dayMs + 12 * 60 * min
        var entry = PlaySessions.apply(null, 30 * min, dayOne)
        assertEquals(30, entry.dayMinutes)
        assertEquals(30, entry.dayLongestMinutes)
        assertEquals(20_000L, entry.dayEpochDay)

        entry = PlaySessions.apply(entry, 10 * min, dayOne + 60 * min)
        assertEquals(40, entry.dayMinutes)
        assertEquals(30, entry.dayLongestMinutes)
        assertEquals(40, entry.totalMinutes)

        // Next day: the bucket resets, the total keeps growing.
        entry = PlaySessions.apply(entry, 5 * min, dayOne + dayMs)
        assertEquals(5, entry.dayMinutes)
        assertEquals(5, entry.dayLongestMinutes)
        assertEquals(20_001L, entry.dayEpochDay)
        assertEquals(45, entry.totalMinutes)
        assertEquals(30, entry.longestSessionMinutes)
    }

    @Test fun intervalIsClippedToSessionWindow() {
        val events = listOf(Event(RESUMED, 0, emu), Event(PAUSED, 50 * min, emu))
        assertEquals(30 * min, PlaySessions.foregroundMs(events, emu, 20 * min, 60 * min))
    }

    @Test fun activitySwitchInsideEmulatorKeepsCounting() {
        val events = listOf(
            Event(RESUMED, 0, emu), Event(PAUSED, 2 * min, emu),
            Event(RESUMED, 2 * min, emu), Event(PAUSED, 12 * min, emu)
        )
        assertEquals(12 * min, PlaySessions.foregroundMs(events, emu, 0, 20 * min))
    }

    @Test fun otherAppsTimeIsNotCounted() {
        val events = listOf(
            Event(RESUMED, 0, emu), Event(PAUSED, 5 * min, emu),
            Event(RESUMED, 5 * min, "com.youtube"), Event(PAUSED, 25 * min, "com.youtube"),
            Event(RESUMED, 25 * min, emu), Event(PAUSED, 30 * min, emu)
        )
        assertEquals(10 * min, PlaySessions.foregroundMs(events, emu, 0, 40 * min))
    }

    @Test fun sessionIsCappedAt12Hours() {
        val events = listOf(Event(RESUMED, 0, emu))
        assertEquals(PlaySessions.MAX_SESSION_MS, PlaySessions.foregroundMs(events, emu, 0, 48 * 60 * min))
        assertEquals(PlaySessions.MAX_SESSION_MS, PlaySessions.wallClockMs(PlaySession("game:x", 0), 48 * 60 * min))
    }

    @Test fun wallClockNeverNegative() {
        assertEquals(0L, PlaySessions.wallClockMs(PlaySession("game:x", 10_000), 5_000))
    }

    @Test fun touchMovesOnlyTheStampForward() {
        val prev = PlaySessions.apply(null, 5 * min, nowMs = 1_000)
        val touched = PlaySessions.touch(prev, atMs = 9_000)
        assertEquals(9_000L, touched.lastPlayedEpochMs)
        // Nothing folds: minutes, sessions, days, buckets intact.
        assertEquals(prev.totalMinutes, touched.totalMinutes)
        assertEquals(prev.sessions, touched.sessions)
        assertEquals(prev.playedDays, touched.playedDays)
        assertEquals(prev.dayMinutes, touched.dayMinutes)
        assertEquals(prev.carrySeconds, touched.carrySeconds)
        // Never moves backward, and a fresh entry just stamps.
        assertEquals(prev, PlaySessions.touch(prev, atMs = 500))
        assertEquals(7_000L, PlaySessions.touch(null, atMs = 7_000).lastPlayedEpochMs)
        assertEquals(0, PlaySessions.touch(null, atMs = 7_000).sessions)
    }

    @Test fun shortSessionStillUpdatesLastPlayedAndCarriesSeconds() {
        val a = PlaySessions.apply(null, 40_000, nowMs = 1_000)
        assertEquals(0, a.totalMinutes)
        assertEquals(40, a.carrySeconds)
        assertEquals(1_000L, a.lastPlayedEpochMs)
        val b = PlaySessions.apply(a, 40_000, nowMs = 2_000)
        assertEquals(1, b.totalMinutes)
        assertEquals(20, b.carrySeconds)
        assertEquals(2_000L, b.lastPlayedEpochMs)
    }

    @Test fun minutesAccumulate() {
        val a = PlaySessions.apply(PlaytimeEntry(totalMinutes = 100), 90 * min + 30_000, nowMs = 5)
        assertEquals(190, a.totalMinutes)
        assertEquals(30, a.carrySeconds)
    }

    @Test fun mostRecentPicksLatestLastPlayed() {
        val pt = mapOf(
            "game:a" to PlaytimeEntry(10, 100),
            "game:b" to PlaytimeEntry(1, 300),
            "game:c" to PlaytimeEntry(50, 200),
            "game:never" to PlaytimeEntry(0, 0)
        )
        assertEquals("game:b", PlaySessions.mostRecent(pt, pt.keys))
        assertEquals("game:c", PlaySessions.mostRecent(pt, listOf("game:a", "game:c")))
        assertNull(PlaySessions.mostRecent(pt, listOf("game:never", "game:missing")))
    }

    @Test fun applyCountsSessionsAndTracksLongestSession() {
        // v0.4.5 (wave 1): one finished session = one session count,
        // one played day, and a longest-session record.
        val dayMs = 86_400_000L
        val a = PlaySessions.apply(null, 90 * min, nowMs = 2 * dayMs + 1_000)
        assertEquals(1, a.sessions)
        assertEquals(90, a.longestSessionMinutes)
        assertEquals(listOf(2L), a.playedDays)
        val b = PlaySessions.apply(a, 30 * min, nowMs = 2 * dayMs + 2_000)
        assertEquals(2, b.sessions)
        assertEquals(90, b.longestSessionMinutes) // the 30-minute session does not beat 90
        assertEquals(listOf(2L), b.playedDays) // same day, no duplicate
        val c = PlaySessions.apply(b, 200 * min, nowMs = 3 * dayMs)
        assertEquals(3, c.sessions)
        assertEquals(200, c.longestSessionMinutes)
        assertEquals(listOf(2L, 3L), c.playedDays)
    }

    @Test fun playedDaysCapAtNinety() {
        val dayMs = 86_400_000L
        var entry: PlaytimeEntry? = null
        for (d in 0L until 100L) {
            entry = PlaySessions.apply(entry, 1 * min, nowMs = d * dayMs)
        }
        assertEquals(90, entry!!.playedDays.size)
        assertEquals(10L, entry.playedDays.first())
        assertEquals(99L, entry.playedDays.last())
    }

    @Test fun currentStreakCountsBackFromTodayOrYesterday() {
        // v0.4.5 (wave 1): streaks end today, or yesterday when today is unplayed.
        assertEquals(3, PlaySessions.currentStreak(listOf(8L, 9L, 10L), today = 10L))
        assertEquals(3, PlaySessions.currentStreak(listOf(8L, 9L, 10L), today = 11L))
        assertEquals(0, PlaySessions.currentStreak(listOf(8L, 9L, 10L), today = 12L))
        assertEquals(1, PlaySessions.currentStreak(listOf(5L, 10L), today = 10L))
        assertEquals(0, PlaySessions.currentStreak(emptyList(), today = 10L))
    }

    @Test fun resumedJustBeforeSessionStartStillCounts() {
        // The emulator resumes a moment before the launcher records the session.
        val events = listOf(Event(RESUMED, 9 * min, emu), Event(PAUSED, 40 * min, emu))
        assertEquals(30 * min, PlaySessions.foregroundMs(events, emu, 10 * min, 50 * min))
    }

    // ---- 0.6.0 milestones: day ledger + session events ----

    @Test fun ledgerQualifyingDaysNeedTenMinutesUnlessSeeded() {
        val ledger = mapOf(
            8L to DayLedger(minutes = 30, gameIds = setOf("PS2:1")),
            9L to DayLedger(minutes = 5, gameIds = setOf("PS2:1")),
            10L to DayLedger(seeded = true),
        )
        assertEquals(setOf(8L, 10L), DayLedgerMath.qualifyingDays(ledger))
    }

    @Test fun ledgerWithSessionAccumulatesAndCaps() {
        val zone = java.time.ZoneId.of("America/Los_Angeles")
        val noon = java.time.LocalDate.of(2026, 12, 14).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        var ledger = DayLedgerMath.withSession(emptyMap(), "PS2:1", noon, 20, zone)
        ledger = DayLedgerMath.withSession(ledger, "PSP:2", noon + 3_600_000, 15, zone)
        val day = java.time.LocalDate.of(2026, 12, 14).toEpochDay()
        assertEquals(35, ledger.getValue(day).minutes)
        assertEquals(setOf("PS2:1", "PSP:2"), ledger.getValue(day).gameIds)
        assertEquals(2, DayLedgerMath.bestGamesInOneDay(ledger))
    }

    @Test fun weekendMinutesSumSaturdayAndSunday() {
        val sat = java.time.LocalDate.of(2024, 1, 6).toEpochDay()
        val ledger = mapOf(
            sat to DayLedger(minutes = 200),
            sat + 1 to DayLedger(minutes = 100),
            sat + 7 to DayLedger(minutes = 50),
        )
        assertEquals(300, DayLedgerMath.bestWeekendMinutes(ledger))
    }

    @Test fun windowMinutesSplitNightOwlAndEarlyBird() {
        val zone = java.time.ZoneId.of("America/Los_Angeles")
        fun at(day: Int, hour: Int, minute: Int): Long =
            java.time.LocalDate.of(2026, 12, day).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        // 23:30 → 00:30: all 60 minutes are Night Owl.
        val (owl1, bird1) = MilestoneEvents.windowMinutes(at(14, 23, 30), at(15, 0, 30), zone)
        assertEquals(60, owl1); assertEquals(0, bird1)
        // 04:30 → 05:30: 04:00–05:00 earns neither; 30 min Early Bird.
        val (owl2, bird2) = MilestoneEvents.windowMinutes(at(14, 4, 30), at(14, 5, 30), zone)
        assertEquals(0, owl2); assertEquals(30, bird2)
        // 03:30 → 06:30: 30 owl (03:30–04:00) + 90 bird (05:00–06:30).
        val (owl3, bird3) = MilestoneEvents.windowMinutes(at(14, 3, 30), at(14, 6, 30), zone)
        assertEquals(30, owl3); assertEquals(90, bird3)
    }

    @Test fun sessionEventsDetectComebackLongReturnOneMoreWorldBacklog() {
        val zone = java.time.ZoneId.of("America/Los_Angeles")
        val dayMs = 86_400_000L
        val now = java.time.LocalDate.of(2026, 12, 14).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val prev = PlaytimeEntry(
            totalMinutes = 100, sessions = 5,
            lastPlayedEpochMs = now - 31 * dayMs,
        )
        val facts = MilestoneEvents.SessionFacts(
            gameId = "PS2:1",
            startedMs = now - 20 * 60_000,
            endedMs = now,
            minutes = 20,
            prevEntry = prev,
            globalPrevLastPlayedMs = now - 15 * dayMs,
            systemMinutesToday = 35,
            systemFirstDayToday = true,
            gameFirstSeenMs = now - 100 * dayMs,
            trackingStartMs = now - 100 * dayMs,
        )
        val events = MilestoneEvents.detect(facts, zone)
        assertTrue("comeback-kid" in events)
        assertTrue("one-more-world" in events)
        // Long Return needs 60 minutes; 20 is not enough.
        assertFalse("long-return" in events)
        // Backlog Breaker needs a never-launched game; prev has sessions.
        assertFalse("backlog-breaker" in events)
        val backlogFacts = facts.copy(
            prevEntry = null, minutes = 30, globalPrevLastPlayedMs = now - dayMs,
            systemMinutesToday = 30, systemFirstDayToday = false,
        )
        assertTrue("backlog-breaker" in MilestoneEvents.detect(backlogFacts, zone))
    }

    @Test fun seasonOfMapsMonthsToSeasons() {
        assertEquals(0, MilestoneDays.seasonOf(java.time.LocalDate.of(2026, 1, 15).toEpochDay()))
        assertEquals(1, MilestoneDays.seasonOf(java.time.LocalDate.of(2026, 4, 15).toEpochDay()))
        assertEquals(2, MilestoneDays.seasonOf(java.time.LocalDate.of(2026, 7, 15).toEpochDay()))
        assertEquals(3, MilestoneDays.seasonOf(java.time.LocalDate.of(2026, 10, 15).toEpochDay()))
    }
}
