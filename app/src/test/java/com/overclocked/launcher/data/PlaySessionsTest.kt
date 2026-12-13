package com.overclocked.launcher.data

import com.overclocked.launcher.data.PlaySessions.Event
import com.overclocked.launcher.data.PlaySessions.PAUSED
import com.overclocked.launcher.data.PlaySessions.RESUMED
import com.overclocked.launcher.data.PlaySessions.SCREEN_OFF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
