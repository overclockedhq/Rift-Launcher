package com.overclocked.launcher.data

/**
 * v0.4.5 (wave 1): Rift-native Milestones — the launcher's own
 * achievement layer for everything RetroAchievements does not cover
 * (X360, PS3, Switch, and every other system), computed ONLY from
 * data Rift actually tracks: playtime, sessions, played days, and
 * the manual "Mark as beaten" flag.
 *
 * Pure logic, no Android types, so it is unit tested (MilestonesTest).
 * Nothing here is ever faked: a milestone is unlocked only when the
 * underlying tracked data meets its threshold. No boss-kill or
 * collectible milestones exist — Rift cannot see inside a game, and
 * the UI copy must say so honestly.
 *
 * Points are Rift's own scale (5 / 10 / 25 / 50 by tier). Since
 * 0.5.6 RetroAchievements unlocks also earn Rift points on the same
 * scale (see [riftPointsForRa] and RiftPoints) — the two sources are
 * shown as a breakdown wherever the combined total appears, so it is
 * always clear where a point came from.
 */
object Milestones {

    enum class Category(val label: String) {
        PER_GAME("Per game"),
        HABIT("Habits"),
        LIBRARY("Library")
    }

    /** How a milestone's progress is measured. */
    enum class Kind {
        /** Sessions of one game (best game wins). */
        SESSIONS_ONE_GAME,
        /** Total minutes in one game (best game wins). */
        MINUTES_ONE_GAME,
        /** Longest single session in one game, minutes (best game wins). */
        LONGEST_SESSION_ONE_GAME,
        /** Consecutive days played, any game. */
        STREAK_DAYS,
        /** Different games played. */
        GAMES_PLAYED,
        /** Different systems played. */
        SYSTEMS_PLAYED,
        /** Total minutes across all games. */
        TOTAL_MINUTES,
        /** Games manually marked as beaten. */
        BEATEN_COUNT
    }

    data class Def(
        val id: String,
        val title: String,
        val description: String,
        val points: Int,
        val category: Category,
        val kind: Kind,
        /** Threshold in the kind's unit (sessions, minutes, days, games, systems). */
        val threshold: Int
    )

    /** One milestone with its live state for this library. */
    data class State(
        val def: Def,
        val unlocked: Boolean,
        /** Human progress, e.g. "7.2 / 10 hrs" or "3 / 10 sessions". */
        val progressText: String,
        /** 0..1 progress toward the threshold. */
        val progressFraction: Float,
        /** The game the progress belongs to, for per-game milestones. */
        val bestGameTitle: String? = null
    )

    /** The v1 catalogue: 25 milestones across the three categories. */
    val CATALOGUE: List<Def> = listOf(
        // Per-game
        Def("first-launch", "First Launch", "Launch a game for the first time", 5, Category.PER_GAME, Kind.SESSIONS_ONE_GAME, 1),
        Def("getting-into-it", "Getting Into It", "1 hour total in one game", 5, Category.PER_GAME, Kind.MINUTES_ONE_GAME, 60),
        Def("dedicated", "Dedicated", "10 hours in one game", 10, Category.PER_GAME, Kind.MINUTES_ONE_GAME, 600),
        Def("obsessed", "Obsessed", "25 hours in one game", 25, Category.PER_GAME, Kind.MINUTES_ONE_GAME, 1500),
        Def("hardcore", "Hardcore", "50 hours in one game", 25, Category.PER_GAME, Kind.MINUTES_ONE_GAME, 3000),
        Def("legend", "Legend", "100 hours in one game", 50, Category.PER_GAME, Kind.MINUTES_ONE_GAME, 6000),
        Def("marathon", "Marathon", "One session of 3+ hours", 25, Category.PER_GAME, Kind.LONGEST_SESSION_ONE_GAME, 180),
        Def("regular", "Regular", "10 sessions of the same game", 10, Category.PER_GAME, Kind.SESSIONS_ONE_GAME, 10),
        Def("devoted", "Devoted", "25 sessions of the same game", 25, Category.PER_GAME, Kind.SESSIONS_ONE_GAME, 25),
        // Habits
        Def("streak-3", "Three-Day Streak", "Played on 3 days in a row", 10, Category.HABIT, Kind.STREAK_DAYS, 3),
        Def("streak-7", "Week Warrior", "Played 7 days in a row", 25, Category.HABIT, Kind.STREAK_DAYS, 7),
        Def("streak-30", "Month of Play", "Played 30 days in a row", 50, Category.HABIT, Kind.STREAK_DAYS, 30),
        // Library
        Def("first-steps", "First Steps", "Play your first game in Rift", 5, Category.LIBRARY, Kind.GAMES_PLAYED, 1),
        Def("collector-10", "Collector", "10 different games played", 10, Category.LIBRARY, Kind.GAMES_PLAYED, 10),
        Def("collector-25", "Collector II", "25 different games played", 25, Category.LIBRARY, Kind.GAMES_PLAYED, 25),
        Def("collector-50", "Collector III", "50 different games played", 25, Category.LIBRARY, Kind.GAMES_PLAYED, 50),
        Def("collector-100", "Century Club", "100 different games played", 50, Category.LIBRARY, Kind.GAMES_PLAYED, 100),
        Def("tourist", "Console Tourist", "Played games on 5 different systems", 25, Category.LIBRARY, Kind.SYSTEMS_PLAYED, 5),
        Def("total-10", "Time Well Spent", "10 hours played in total", 10, Category.LIBRARY, Kind.TOTAL_MINUTES, 600),
        Def("total-50", "Time Sink", "50 hours played in total", 25, Category.LIBRARY, Kind.TOTAL_MINUTES, 3000),
        Def("total-100", "Century Hours", "100 hours played in total", 50, Category.LIBRARY, Kind.TOTAL_MINUTES, 6000),
        Def("beaten-1", "Completionist", "Mark a game as beaten", 10, Category.LIBRARY, Kind.BEATEN_COUNT, 1),
        Def("beaten-5", "Completionist II", "Beat 5 games", 25, Category.LIBRARY, Kind.BEATEN_COUNT, 5)
    )

    /**
     * v0.4.5 (wave 1): the per-game milestones for ONE game, from its
     * own [PlaytimeEntry] — used by the Y game-detail menu to show
     * that game's next milestone. Returns only the per-game defs.
     */
    fun forGame(entry: PlaytimeEntry?, title: String): List<State> {
        val e = entry ?: PlaytimeEntry()
        fun hoursText(valueMinutes: Int, thresholdMinutes: Int): String =
            "${formatHours(valueMinutes)} / ${formatHours(thresholdMinutes)} hrs"
        return CATALOGUE.filter { it.category == Category.PER_GAME }.map { def ->
            when (def.kind) {
                Kind.SESSIONS_ONE_GAME -> State(
                    def, e.sessions >= def.threshold, "${e.sessions} / ${def.threshold} sessions",
                    (e.sessions.toFloat() / def.threshold).coerceIn(0f, 1f), title
                )
                Kind.MINUTES_ONE_GAME -> State(
                    def, e.totalMinutes >= def.threshold, hoursText(e.totalMinutes, def.threshold),
                    (e.totalMinutes.toFloat() / def.threshold).coerceIn(0f, 1f), title
                )
                Kind.LONGEST_SESSION_ONE_GAME -> State(
                    def, e.longestSessionMinutes >= def.threshold, hoursText(e.longestSessionMinutes, def.threshold),
                    (e.longestSessionMinutes.toFloat() / def.threshold).coerceIn(0f, 1f), title
                )
                else -> State(def, false, "", 0f, title)
            }
        }
    }

    /**
     * 0.5.7: the playtime map as it will look once the in-progress
     * session of [gameId] is folded in — one more session, today
     * added to the played days, and [elapsedMinutes] of play so
     * far. Evaluating milestones against this projection lets
     * launch-time milestones (first launch, session counts, games
     * and systems played, streaks) fire the moment a game starts,
     * and lets time-based ones (1h / 10h / 100h, Marathon) fire
     * mid-session from the toast overlay's tick, instead of
     * everything waiting for the session to end. The projection
     * mirrors [PlaySessions.apply] for the fields milestones read;
     * the real fold at session end uses the same measurements, so
     * a projected crossing is a real crossing.
     */
    fun projectSession(
        playtime: Map<String, PlaytimeEntry>,
        gameId: String,
        elapsedMinutes: Int,
        today: Long,
    ): Map<String, PlaytimeEntry> {
        val key = "game:$gameId"
        val prev = playtime[key] ?: PlaytimeEntry()
        val days = (prev.playedDays + today).distinct()
            .filter { it >= today - 89 }.sorted()
        val projected = prev.copy(
            totalMinutes = prev.totalMinutes + elapsedMinutes.coerceAtLeast(0),
            sessions = prev.sessions + 1,
            playedDays = days,
            longestSessionMinutes = maxOf(prev.longestSessionMinutes, elapsedMinutes.coerceAtLeast(0)),
        )
        return playtime + (key to projected)
    }

    /** Total Rift points from the unlocked milestones in [states]. */
    fun totalPoints(states: List<State>): Int = states.filter { it.unlocked }.sumOf { it.def.points }

    /**
     * Rift points one RetroAchievements unlock is worth (0.5.6).
     * RA points are tiered onto Rift's own 5 / 10 / 25 / 50 scale so
     * the two sources stay comparable: a standard 5-point RA
     * achievement earns 5 Rift points, a 25-pointer earns 25, and the
     * rare 50/100-point feats earn 50. Awarded once per achievement
     * ID, persisted — see RiftPoints.
     */
    fun riftPointsForRa(raPoints: Int): Int = when {
        raPoints <= 0 -> 0
        raPoints <= 5 -> 5
        raPoints <= 10 -> 10
        raPoints <= 25 -> 25
        else -> 50
    }

    /** Percent of [states] unlocked, 0-100 (the cover-grid badge). */
    fun percentOf(states: List<State>): Int =
        if (states.isEmpty()) 0
        else (states.count { it.unlocked } * 100f / states.size).let { kotlin.math.round(it).toInt() }

    /**
     * The locked milestone closest to unlocking (highest progress
     * fraction; ties go to the lower threshold), or null when every
     * milestone in [states] is unlocked.
     */
    fun nextMilestone(states: List<State>): State? =
        states.filter { !it.unlocked }
            .maxWithOrNull(compareBy<State> { it.progressFraction }.thenBy { -it.def.threshold })

    /** Hours with one decimal under 10, whole hours at 10+. */
    fun formatHours(minutes: Int): String {
        val hours = minutes / 60.0
        return if (hours < 10) String.format(java.util.Locale.US, "%.1f", hours) else "${hours.toInt()}"
    }

    /**
     * Evaluates the whole catalogue against the tracked data.
     *
     * @param playtime map keyed "game:<id>" (only game: keys are read).
     * @param games the visible library, for titles and systems.
     * @param beatenIds game ids manually marked as beaten.
     * @param today epoch-day number (epochMs / 86400000); defaults to now.
     */
    fun evaluate(
        playtime: Map<String, PlaytimeEntry>,
        games: List<GameEntry>,
        beatenIds: Set<String>,
        today: Long = System.currentTimeMillis() / 86_400_000L
    ): List<State> {
        val byId = games.associateBy { it.id }
        // Only games that have actually been played (a session ended).
        val played = playtime.entries
            .filter { (k, v) -> k.startsWith("game:") && v.sessions > 0 }
            .mapNotNull { (k, v) -> byId[k.removePrefix("game:")]?.let { it to v } }
        val allDays = played.flatMap { it.second.playedDays }.toSet()
        val streak = PlaySessions.currentStreak(allDays, today)
        val totalMinutes = played.sumOf { it.second.totalMinutes }
        val systemsPlayed = played.map { it.first.system }.distinct().size
        val beatenCount = beatenIds.count { byId.containsKey(it) }

        fun hoursText(valueMinutes: Int, thresholdMinutes: Int): String =
            "${formatHours(valueMinutes)} / ${formatHours(thresholdMinutes)} hrs"

        return CATALOGUE.map { def ->
            when (def.kind) {
                Kind.SESSIONS_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.sessions }
                    val value = best?.second?.sessions ?: 0
                    State(def, value >= def.threshold, "$value / ${def.threshold} sessions", (value.toFloat() / def.threshold).coerceIn(0f, 1f), best?.first?.title)
                }
                Kind.MINUTES_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.totalMinutes }
                    val value = best?.second?.totalMinutes ?: 0
                    State(def, value >= def.threshold, hoursText(value, def.threshold), (value.toFloat() / def.threshold).coerceIn(0f, 1f), best?.first?.title)
                }
                Kind.LONGEST_SESSION_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.longestSessionMinutes }
                    val value = best?.second?.longestSessionMinutes ?: 0
                    State(def, value >= def.threshold, hoursText(value, def.threshold), (value.toFloat() / def.threshold).coerceIn(0f, 1f), best?.first?.title)
                }
                Kind.STREAK_DAYS -> State(
                    def, streak >= def.threshold, "$streak / ${def.threshold} days",
                    (streak.toFloat() / def.threshold).coerceIn(0f, 1f)
                )
                Kind.GAMES_PLAYED -> State(
                    def, played.size >= def.threshold, "${played.size} / ${def.threshold} games",
                    (played.size.toFloat() / def.threshold).coerceIn(0f, 1f)
                )
                Kind.SYSTEMS_PLAYED -> State(
                    def, systemsPlayed >= def.threshold, "$systemsPlayed / ${def.threshold} systems",
                    (systemsPlayed.toFloat() / def.threshold).coerceIn(0f, 1f)
                )
                Kind.TOTAL_MINUTES -> State(
                    def, totalMinutes >= def.threshold, hoursText(totalMinutes, def.threshold),
                    (totalMinutes.toFloat() / def.threshold).coerceIn(0f, 1f)
                )
                Kind.BEATEN_COUNT -> State(
                    def, beatenCount >= def.threshold, "$beatenCount / ${def.threshold} beaten",
                    (beatenCount.toFloat() / def.threshold).coerceIn(0f, 1f)
                )
            }
        }
    }
}
