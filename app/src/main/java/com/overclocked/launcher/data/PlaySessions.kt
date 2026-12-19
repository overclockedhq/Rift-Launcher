package com.overclocked.launcher.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
    /** ACTIVITY_STOPPED / ACTIVITY_DESTROYED (API 29+): Rift Resume's liveness signals. */
    const val STOPPED = 23
    const val DESTROYED = 24

    data class Event(
        val type: Int,
        val timeMs: Long,
        val packageName: String?,
        /** Activity class name (UsageEvents.Event.getClassName), when read. */
        val className: String? = null,
    )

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

    /**
     * Rift Resume: stamp recency for a session that is still
     * running, without folding it. [apply] writes
     * [PlaytimeEntry.lastPlayedEpochMs] only when a session
     * ends, so a kept-alive session ranked by its previous
     * session's stamp in every recency consumer (Jump back in,
     * recently-played sorts) until it folded. Touch moves only
     * the stamp, and only forward: minutes, sessions, played
     * days and day buckets are untouched, so the eventual fold
     * still counts the session exactly once.
     */
    fun touch(previous: PlaytimeEntry?, atMs: Long): PlaytimeEntry {
        val prev = previous ?: PlaytimeEntry()
        return if (atMs > prev.lastPlayedEpochMs) prev.copy(lastPlayedEpochMs = atMs) else prev
    }

    /**
     * Wall-clock length of a session, capped, never negative.
     * Rift Resume: time spent suspended in Rift (game running in
     * the background between resumes) is excluded, so the
     * no-Usage-access fallback measures game time, not
     * game-plus-browsing time.
     */
    fun wallClockMs(session: PlaySession, nowMs: Long): Long =
        (nowMs - session.startedEpochMs - ResumeLogic.suspendedMs(session, nowMs))
            .coerceIn(0, MAX_SESSION_MS)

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

// ---- 0.6.0 milestones expansion: day ledger + session events ----

object MilestoneDays {
    /** Local epoch-day number for [epochMs] in [zone]. */
    fun localDay(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toEpochDay()

    fun localDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    /** Season index: 0 winter (Dec–Feb), 1 spring, 2 summer, 3 autumn. */
    fun seasonOf(epochDay: Long): Int = when (localDate(epochDay).monthValue) {
        12, 1, 2 -> 0
        3, 4, 5 -> 1
        6, 7, 8 -> 2
        else -> 3
    }

    /**
     * Whole minutes of [startMs]..[endMs] that overlap the daily
     * local window [startHour]:00–[endHour]:00. A window with
     * startHour > endHour wraps midnight (Night Owl 23:00–04:00).
     * Minutes are floored per overlap segment, matching how play
     * minutes are counted everywhere else.
     */
    fun windowOverlapMinutes(
        startMs: Long,
        endMs: Long,
        startHour: Int,
        endHour: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int {
        if (endMs <= startMs) return 0
        var totalMs = 0L
        var day = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate().minusDays(1)
        val lastDay = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDate()
        while (!day.isAfter(lastDay)) {
            val winStart = day.atTime(startHour, 0).atZone(zone).toInstant().toEpochMilli()
            val winEndDay = if (startHour > endHour) day.plusDays(1) else day
            val winEnd = winEndDay.atTime(endHour, 0).atZone(zone).toInstant().toEpochMilli()
            val overlapStart = maxOf(startMs, winStart)
            val overlapEnd = minOf(endMs, winEnd)
            if (overlapEnd > overlapStart) totalMs += overlapEnd - overlapStart
            day = day.plusDays(1)
        }
        return (totalMs / 60_000L).toInt()
    }
}

/** One local day of tracked play (0.6.0 day ledger). */
@kotlinx.serialization.Serializable
data class DayLedger(
    val minutes: Int = 0,
    val gameIds: Set<String> = emptySet(),
    /** Seeded from pre-0.6.0 playedDays: day known, minutes unknown. */
    val seeded: Boolean = false,
) {
    /** A day counts toward streaks at 10+ minutes, or when seeded. */
    val qualifies: Boolean get() = seeded || minutes >= 10
}

object DayLedgerMath {
    const val KEEP_DAYS = 400L

    /** Seed a ledger from legacy UTC played-day numbers (minutes unknown). */
    fun seedFromLegacyDays(legacyDays: Set<Long>): Map<Long, DayLedger> =
        legacyDays.associateWith { DayLedger(seeded = true) }

    /**
     * Fold one finished session into the ledger. Minutes attribute
     * to the local day the session ended on, matching the existing
     * day-bucket rule in [PlaySessions.apply].
     */
    fun withSession(
        ledger: Map<Long, DayLedger>,
        gameId: String,
        sessionEndMs: Long,
        minutes: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<Long, DayLedger> {
        val day = MilestoneDays.localDay(sessionEndMs, zone)
        val prev = ledger[day] ?: DayLedger()
        val updated = prev.copy(
            minutes = prev.minutes + minutes.coerceAtLeast(0),
            gameIds = prev.gameIds + gameId,
        )
        return (ledger + (day to updated)).filterKeys { it >= day - KEEP_DAYS }
    }

    /** Local days that count toward streaks / distinct-day totals. */
    fun qualifyingDays(ledger: Map<Long, DayLedger>): Set<Long> =
        ledger.filterValues { it.qualifies }.keys

    /** Best Saturday+Sunday minutes pair anywhere in the ledger. */
    fun bestWeekendMinutes(ledger: Map<Long, DayLedger>): Int {
        var best = 0
        for ((day, entry) in ledger) {
            // DayOfWeek: SATURDAY = 6. Pair each Saturday with its Sunday.
            if (MilestoneDays.localDate(day).dayOfWeek.value == 6) {
                val total = entry.minutes + (ledger[day + 1]?.minutes ?: 0)
                if (total > best) best = total
            }
        }
        return best
    }

    /** Most different games played on any single ledger day. */
    fun bestGamesInOneDay(ledger: Map<Long, DayLedger>): Int =
        ledger.values.maxOfOrNull { it.gameIds.size } ?: 0
}

/**
 * 0.6.0 session-event detection: milestones that are true at a
 * moment (a comeback, a late-night session) rather than a running
 * total. Evaluated at session end against pre-session state, so
 * the timestamps [PlaySessions.apply] is about to overwrite are
 * still readable. Returns milestone ids newly earned by this
 * session; the caller persists them as event flags.
 */
object MilestoneEvents {
    const val NIGHT_OWL_MINUTES = 20
    const val EARLY_BIRD_MINUTES = 20
    const val COMEBACK_GAP_DAYS = 30L
    const val COMEBACK_MIN_MINUTES = 15
    const val LONG_RETURN_GAP_DAYS = 14L
    const val LONG_RETURN_MIN_MINUTES = 60
    const val ONE_MORE_WORLD_MINUTES = 30
    const val BACKLOG_AGE_DAYS = 90L
    const val BACKLOG_MIN_MINUTES = 30

    data class SessionFacts(
        val gameId: String,
        val startedMs: Long,
        val endedMs: Long,
        val minutes: Int,
        /** This game's entry before the session folded in (null = never played). */
        val prevEntry: PlaytimeEntry?,
        /** Latest lastPlayed across all games before this session, 0 if none. */
        val globalPrevLastPlayedMs: Long,
        /** Minutes on this game's system accumulated on the session's local day, including this session. */
        val systemMinutesToday: Int,
        /** True when this session's local day is the system's first day of play. */
        val systemFirstDayToday: Boolean,
        /** When the game first appeared in a library scan, 0 if unknown. */
        val gameFirstSeenMs: Long,
        /** When 0.6.0 milestone tracking started on this device. */
        val trackingStartMs: Long,
    )

    fun detect(facts: SessionFacts, zone: ZoneId = ZoneId.systemDefault()): Set<String> {
        val earned = mutableSetOf<String>()
        val prev = facts.prevEntry
        // Night Owl / Early Bird are cumulative-window counters in
        // the repository; detect() only reports this session's
        // window minutes via windowMinutes() below. The gap events:
        if (prev != null && prev.lastPlayedEpochMs > 0 && facts.minutes >= COMEBACK_MIN_MINUTES) {
            val gapDays = (facts.startedMs - prev.lastPlayedEpochMs) / 86_400_000L
            if (gapDays >= COMEBACK_GAP_DAYS) earned += "comeback-kid"
        }
        if (facts.globalPrevLastPlayedMs > 0 && facts.minutes >= LONG_RETURN_MIN_MINUTES) {
            val gapDays = (facts.startedMs - facts.globalPrevLastPlayedMs) / 86_400_000L
            if (gapDays >= LONG_RETURN_GAP_DAYS) earned += "long-return"
        }
        if (facts.systemFirstDayToday && facts.systemMinutesToday >= ONE_MORE_WORLD_MINUTES) {
            earned += "one-more-world"
        }
        val neverPlayed = prev == null || prev.sessions == 0
        if (neverPlayed && facts.minutes >= BACKLOG_MIN_MINUTES && facts.gameFirstSeenMs > 0) {
            val clockStart = maxOf(facts.gameFirstSeenMs, facts.trackingStartMs)
            val ageDays = (facts.startedMs - clockStart) / 86_400_000L
            if (ageDays >= BACKLOG_AGE_DAYS) earned += "backlog-breaker"
        }
        return earned
    }

    /** This session's Night Owl (23:00–04:00) and Early Bird (05:00–08:00) minutes. */
    fun windowMinutes(
        startedMs: Long,
        endedMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<Int, Int> =
        MilestoneDays.windowOverlapMinutes(startedMs, endedMs, 23, 4, zone) to
            MilestoneDays.windowOverlapMinutes(startedMs, endedMs, 5, 8, zone)
}
