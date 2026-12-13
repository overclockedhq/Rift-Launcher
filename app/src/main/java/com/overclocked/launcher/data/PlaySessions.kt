package com.overclocked.launcher.data

/**
 * v0.3.4: the pure playtime session math, kept free of Android so it is unit
 * tested (PlaySessionsTest).
 *
 * A session starts when the launcher launches a game (ROM through its
 * emulator, a Steam / PC entry through its front-end, or a game-classified
 * app) and ends when the launcher comes back to the foreground.
 *
 * - With Usage access, the time counted is the launched package's real
 *   foreground time inside the session window (screen off and other apps
 *   do not count).
 * - Without it, the wall-clock window is used, capped at 12 hours.
 * - Seconds under a minute carry over instead of being dropped, and the
 *   last played time is ALWAYS updated, so a short session still moves
 *   the game to the front of Jump back in.
 */
object PlaySessions {
    const val MAX_SESSION_MS = 12L * 60 * 60 * 1000

    /** Usage event kinds the math cares about (mirrors UsageEvents.Event constants). */
    const val RESUMED = 1
    const val PAUSED = 2
    const val SCREEN_OFF = 16
    const val SCREEN_ON = 15

    data class Event(val type: Int, val timeMs: Long, val packageName: String?)

    /**
     * Foreground milliseconds of [pkg] between [startMs] and [endMs], from a
     * time-ordered usage event list. Returns null when there are no events for
     * the package at all (no usage access, or the list is empty), so the caller
     * falls back to wall clock.
     */
    fun foregroundMs(events: List<Event>, pkg: String, startMs: Long, endMs: Long): Long? {
        if (events.none { it.packageName == pkg }) return null
        var total = 0L
        var since: Long? = null
        for (e in events.sortedBy { it.timeMs }) {
            if (e.timeMs > endMs) break
            when {
                e.packageName == pkg && e.type == RESUMED -> if (since == null) since = maxOf(e.timeMs, startMs)
                (e.packageName == pkg && e.type == PAUSED) || e.type == SCREEN_OFF -> {
                    since?.let { s -> if (e.timeMs > s) total += e.timeMs - maxOf(s, startMs) }
                    since = null
                }
            }
        }
        since?.let { s -> if (endMs > s) total += endMs - s }
        return total.coerceIn(0, MAX_SESSION_MS)
    }

    /** Fold one finished session into the running entry. */
    fun apply(previous: PlaytimeEntry?, playedMs: Long, nowMs: Long): PlaytimeEntry {
        val prev = previous ?: PlaytimeEntry()
        val seconds = (playedMs.coerceIn(0, MAX_SESSION_MS) / 1000).toInt() + prev.carrySeconds
        // v0.4.5 (wave 1): one finished session = one session count, one
        // played day, and possibly a new longest session. Played days are
        // capped to the last 90 so the stored list stays small.
        val today = nowMs / 86_400_000L
        val days = (prev.playedDays + today).distinct()
            .filter { it >= today - 89 }.sorted()
        // 0.5.6: the daily bucket behind the Today widget. The
        // minutes added here are the same whole minutes the total
        // gains, so the day bucket always sums with the total; a
        // session is attributed to the day it ended on (the same
        // day [playedDays] records). A new day resets the bucket.
        val addedMinutes = seconds / 60
        val sessionMinutes = (playedMs / 60_000).toInt()
        val sameDay = prev.dayEpochDay == today
        return prev.copy(
            totalMinutes = prev.totalMinutes + addedMinutes,
            carrySeconds = seconds % 60,
            lastPlayedEpochMs = nowMs,
            sessions = prev.sessions + 1,
            playedDays = days,
            longestSessionMinutes = maxOf(prev.longestSessionMinutes, sessionMinutes),
            dayMinutes = if (sameDay) prev.dayMinutes + addedMinutes else addedMinutes,
            dayLongestMinutes = if (sameDay) maxOf(prev.dayLongestMinutes, sessionMinutes) else sessionMinutes,
            dayEpochDay = today
        )
    }

    /** Wall-clock length of a session, capped, never negative. */
    fun wallClockMs(session: PlaySession, nowMs: Long): Long =
        (nowMs - session.startedEpochMs).coerceIn(0, MAX_SESSION_MS)

    /**
     * v0.4.5 (wave 1): consecutive days played, ending today — or
     * yesterday, when today has not been played yet (the streak is
     * still alive). 0 when the last played day is older than yesterday.
     * [today] is the epoch-day number (epochMs / 86400000).
     */
    fun currentStreak(playedDays: Collection<Long>, today: Long): Int {
        val days = playedDays.toSet()
        var anchor = when {
            today in days -> today
            today - 1 in days -> today - 1
            else -> return 0
        }
        var streak = 0
        while (anchor in days) {
            streak++
            anchor--
        }
        return streak
    }

    /**
     * The most recently played entry key among [keys] (e.g. "game:<id>"),
     * or null when nothing has ever been played.
     */
    fun mostRecent(playtime: Map<String, PlaytimeEntry>, keys: Collection<String>): String? =
        keys.mapNotNull { k -> playtime[k]?.lastPlayedEpochMs?.takeIf { it > 0 }?.let { k to it } }
            .maxByOrNull { it.second }?.first
}
