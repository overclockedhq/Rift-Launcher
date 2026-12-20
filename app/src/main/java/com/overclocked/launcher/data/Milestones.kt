package com.overclocked.launcher.data

/**
 * Rift-native Milestones — the launcher's own achievement layer
 * for everything RetroAchievements does not cover, computed ONLY
 * from data Rift actually tracks: playtime, sessions, played
 * days, beaten flags, favorites, playlists, library size,
 * metadata (genres, release years), RA counts, captures, and
 * session events detected at session end.
 *
 * 0.6.0 expansion (Chris, Dec 14, 2026): the catalogue grows
 * from the shipped 23 to 62 — the 41 mockup milestones plus the
 * 6 parked ones (Night Owl / Early Bird split into two) —
 * regrouped into Tonight's Chase + Easy / Medium / Hard /
 * Legendary tiers. The 9 mockup milestones that overlap shipped
 * ones keep their shipped IDs, so nobody loses an earned badge;
 * shipped points rescale to the mockup's 50–1,500 scale (IDs and
 * badges unchanged, totals only rise).
 *
 * Pure logic, no Android types, so it is unit tested
 * (MilestonesTest). Nothing here is ever faked: a milestone is
 * unlocked only when the underlying tracked data meets its
 * threshold. Event milestones (Comeback Kid, Night Owl, …) are
 * detected at session end by [MilestoneEvents] and persisted as
 * flags; earned badges persist in the earned store
 * ([MilestoneTracker]) so a broken streak never un-earns one.
 *
 * Points: milestones pay on the 50–1,500 scale. RetroAchievements
 * unlocks still earn Rift points on the 5 / 10 / 25 / 50
 * conversion (see [riftPointsForRa]) — they accumulate across
 * hundreds of achievements, and rescaling them needs a per-game
 * re-sync to recompute honestly.
 */
object Milestones {

    enum class Category(val label: String) {
        PER_GAME("Per game"),
        HABIT("Habits"),
        LIBRARY("Library")
    }

    /** 0.6.0: the mockup's tier sections. CHASE is Tonight's Chase. */
    enum class Tier(val label: String) {
        CHASE("Tonight's Chase"),
        EASY("Easy"),
        MEDIUM("Medium"),
        HARD("Hard"),
        LEGENDARY("Legendary"),
        /** Sixth tier (owner decision, Dec 16 2026). */
        FINISHER("The Finisher")
    }

    /** How a milestone's progress is measured. */
    enum class Kind {
        /** Sessions of one game (best game wins). */
        SESSIONS_ONE_GAME,
        /** Total minutes in one game (best game wins). */
        MINUTES_ONE_GAME,
        /** Longest single session in one game, minutes (best game wins). */
        LONGEST_SESSION_ONE_GAME,
        /** Consecutive qualifying days played, any game (10+ min days). */
        STREAK_DAYS,
        /** Different games played (any finished session — shipped rule). */
        GAMES_PLAYED,
        /** Different games with 15+ minutes played (0.6.0 honesty rule). */
        GAMES_15MIN,
        /** Different systems played. */
        SYSTEMS_PLAYED,
        /** Systems with at least [Def.minMinutes] total minutes. */
        SYSTEMS_WITH_MINUTES,
        /** Total minutes across all games. */
        TOTAL_MINUTES,
        /** Games manually marked as beaten. */
        BEATEN_COUNT,
        /** A beaten game with at least [Def.threshold] minutes played. */
        BEATEN_MINUTES,
        /** A game beaten on a system never finished before. */
        BEATEN_SYSTEM_FIRST,
        /** Games in the visible library. */
        LIBRARY_SIZE,
        /** Games marked as favorites. */
        FAVORITES,
        /** User playlists created. */
        PLAYLISTS,
        /** Different qualifying days played (10+ min days). */
        DISTINCT_DAYS,
        /** Most different games played in one day. */
        DAY_GAMES,
        /** Best Saturday+Sunday minutes. */
        WEEKEND_MINUTES,
        /** Distinct release decades among played games. */
        DECADES,
        /** Decades with at least [Def.minMinutes] minutes played. */
        DECADE_MINUTES,
        /** Distinct genres with at least one beaten game. */
        GENRE_BEATEN,
        /** RetroAchievements earned (awarded count). */
        RA_COUNT,
        /** Captures in the capture folders (unknown without permission). */
        CAPTURES,
        /** Games with user-picked custom art. */
        CUSTOM_ART,
        /** Seasons (winter/spring/summer/autumn) played in. */
        SEASONS,
        /** Cumulative minutes inside a daily window, keyed by milestone id. */
        WINDOW_MINUTES,
        /** A session-end event flag (see [MilestoneEvents]). */
        EVENT_FLAG
    }

    data class Def(
        val id: String,
        val title: String,
        val description: String,
        val points: Int,
        val category: Category,
        val tier: Tier,
        val kind: Kind,
        /** Threshold in the kind's unit (sessions, minutes, days, games, systems). */
        val threshold: Int,
        /** Per-unit minute floor for SYSTEMS_WITH_MINUTES / DECADE_MINUTES. */
        val minMinutes: Int = 0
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
        val bestGameTitle: String? = null,
        /** True when the live data alone meets the threshold. */
        val liveUnlocked: Boolean = unlocked,
        /** Remaining-progress text, e.g. "13.0 hrs to go" (empty when earned). */
        val remainingText: String = ""
    )

    /**
     * Everything [evaluate] reads, gathered by the caller so the
     * evaluation stays pure. All fields default to "nothing
     * tracked yet" so partial callers (tests, projections) only
     * supply what they have.
     */
    data class MilestoneInputs(
        val playtime: Map<String, PlaytimeEntry> = emptyMap(),
        val games: List<GameEntry> = emptyList(),
        val beatenIds: Set<String> = emptySet(),
        val favoriteIds: Set<String> = emptySet(),
        val playlistCount: Int = 0,
        val metadata: Map<String, GameMetadata> = emptyMap(),
        val raAwardedCount: Int = 0,
        val raLinked: Boolean = false,
        /** Capture count, or null when media permission is missing (unknown, not zero). */
        val capturesCount: Int? = null,
        val customArtGameIds: Set<String> = emptySet(),
        /** Local-day ledger (see [DayLedger]); seeded days qualify for streaks. */
        val dayLedger: Map<Long, DayLedger> = emptyMap(),
        /** Persisted session-event milestone ids (see [MilestoneEvents]). */
        val eventFlags: Set<String> = emptySet(),
        /** Games that have earned Comeback Kid (per-game detail). */
        val comebackGameIds: Set<String> = emptySet(),
        /** Seasons played in: 0 winter, 1 spring, 2 summer, 3 autumn. */
        val seasonsPlayed: Set<Int> = emptySet(),
        /** Cumulative in-window minutes by milestone id (Night Owl / Early Bird). */
        val windowMinutes: Map<String, Int> = emptyMap(),
        val gameFirstSeenMs: Map<String, Long> = emptyMap(),
        /** When 0.6.0 milestone tracking started (Backlog Breaker clock floor). */
        val trackingStartMs: Long = 0L,
        /** Earned-store ids: once earned, always earned. */
        val earnedIds: Set<String> = emptySet(),
        /** Local epoch-day number for "today". */
        val todayLocal: Long = MilestoneDays.localDay(System.currentTimeMillis()),
        val nowMs: Long = System.currentTimeMillis()
    )

    /** The 62-milestone catalogue (0.6.0). Shipped IDs are unchanged. */
    val CATALOGUE: List<Def> = listOf(
        // ---- Tonight's Chase ----
        Def("one-more-world", "One More World", "Play 30 minutes on a system you've never played", 150, Category.LIBRARY, Tier.CHASE, Kind.EVENT_FLAG, 1),
        Def("unfinished-business", "Unfinished Business", "Beat a game on a system you've never finished", 250, Category.LIBRARY, Tier.CHASE, Kind.BEATEN_SYSTEM_FIRST, 1),
        Def("finish-what-you-started", "Finish What You Started", "Beat a game you've played for 5+ hours", 250, Category.LIBRARY, Tier.CHASE, Kind.BEATEN_MINUTES, 300),
        Def("backlog-breaker", "Backlog Breaker", "Play 30 minutes of a game that's sat unlaunched for 90+ days", 150, Category.PER_GAME, Tier.CHASE, Kind.EVENT_FLAG, 1),
        Def("long-return", "The Long Return", "Come back after 14+ days away and play for an hour", 150, Category.HABIT, Tier.CHASE, Kind.EVENT_FLAG, 1),
        // ---- Easy ----
        Def("first-launch", "First Launch", "Launch a game for the first time", 50, Category.PER_GAME, Tier.EASY, Kind.SESSIONS_ONE_GAME, 1),
        Def("getting-into-it", "One Hour Deep", "1 hour total in one game", 50, Category.PER_GAME, Tier.EASY, Kind.MINUTES_ONE_GAME, 60),
        Def("first-steps", "First Steps", "Play your first game in Rift", 50, Category.LIBRARY, Tier.EASY, Kind.GAMES_PLAYED, 1),
        Def("streak-3", "Three-Day Streak", "Played on 3 days in a row", 75, Category.HABIT, Tier.EASY, Kind.STREAK_DAYS, 3),
        Def("collector-10", "Collector", "10 different games played", 50, Category.LIBRARY, Tier.EASY, Kind.GAMES_PLAYED, 10),
        Def("beaten-1", "First Finish", "Beat your first game", 75, Category.LIBRARY, Tier.EASY, Kind.BEATEN_COUNT, 1),
        Def("warming-up", "Warming Up", "Play 3 games for 15+ minutes each", 50, Category.LIBRARY, Tier.EASY, Kind.GAMES_15MIN, 3),
        Def("double-feature", "Double Feature", "Play 2 different games in one day", 50, Category.HABIT, Tier.EASY, Kind.DAY_GAMES, 2),
        Def("two-worlds", "Two Worlds", "Play games on 2 different systems", 50, Category.LIBRARY, Tier.EASY, Kind.SYSTEMS_PLAYED, 2),
        Def("settled-in", "Settled In", "5 hours played in total", 50, Category.LIBRARY, Tier.EASY, Kind.TOTAL_MINUTES, 300),
        Def("back-again", "Back Again", "Play on 3 different days", 50, Category.HABIT, Tier.EASY, Kind.DISTINCT_DAYS, 3),
        Def("shelf-builder", "Shelf Builder", "25 games in your library", 50, Category.LIBRARY, Tier.EASY, Kind.LIBRARY_SIZE, 25),
        Def("favorite-found", "Favorite Found", "Favorite 5 games", 50, Category.LIBRARY, Tier.EASY, Kind.FAVORITES, 5),
        Def("curator", "Curator", "Create your first playlist", 50, Category.LIBRARY, Tier.EASY, Kind.PLAYLISTS, 1),
        Def("night-owl", "Night Owl", "Play 20+ minutes between 11 PM and 4 AM", 50, Category.HABIT, Tier.EASY, Kind.WINDOW_MINUTES, 20),
        Def("early-bird", "Early Bird", "Play 20+ minutes between 5 and 8 AM", 50, Category.HABIT, Tier.EASY, Kind.WINDOW_MINUTES, 20),
        // ---- Medium ----
        Def("dedicated", "Deep Dive", "10 hours in one game", 150, Category.PER_GAME, Tier.MEDIUM, Kind.MINUTES_ONE_GAME, 600),
        Def("tourist", "System Hopper", "Played games on 5 different systems", 150, Category.LIBRARY, Tier.MEDIUM, Kind.SYSTEMS_PLAYED, 5),
        Def("streak-7", "Seven-Day Spark", "Played 7 days in a row", 200, Category.HABIT, Tier.MEDIUM, Kind.STREAK_DAYS, 7),
        Def("beaten-5", "Five Down", "Beat 5 games", 200, Category.LIBRARY, Tier.MEDIUM, Kind.BEATEN_COUNT, 5),
        Def("total-10", "Time Well Spent", "10 hours played in total", 100, Category.LIBRARY, Tier.MEDIUM, Kind.TOTAL_MINUTES, 600),
        Def("regular", "Regular", "10 sessions of the same game", 150, Category.PER_GAME, Tier.MEDIUM, Kind.SESSIONS_ONE_GAME, 10),
        Def("collector-25", "Collector II", "25 different games played", 150, Category.LIBRARY, Tier.MEDIUM, Kind.GAMES_PLAYED, 25),
        Def("total-50", "Time Sink", "50 hours played in total", 200, Category.LIBRARY, Tier.MEDIUM, Kind.TOTAL_MINUTES, 3000),
        Def("rotation-player", "Rotation Player", "Play 15 games for 15+ minutes each", 150, Category.LIBRARY, Tier.MEDIUM, Kind.GAMES_15MIN, 15),
        Def("quarter-century", "Quarter Century", "25 hours played in total", 150, Category.LIBRARY, Tier.MEDIUM, Kind.TOTAL_MINUTES, 1500),
        Def("weekend-warrior", "Weekend Warrior", "Play 5 hours in one weekend", 150, Category.HABIT, Tier.MEDIUM, Kind.WEEKEND_MINUTES, 300),
        Def("century-shelf", "Century Shelf", "100 games in your library", 100, Category.LIBRARY, Tier.MEDIUM, Kind.LIBRARY_SIZE, 100),
        Def("time-traveler", "Time Traveler", "Play games from 3 different decades", 150, Category.LIBRARY, Tier.MEDIUM, Kind.DECADES, 3),
        Def("comeback-kid", "Comeback Kid", "Return to a game untouched for 30+ days and play 15 minutes", 150, Category.PER_GAME, Tier.MEDIUM, Kind.EVENT_FLAG, 1),
        Def("ra-hunter", "RA Hunter", "Earn 100 RetroAchievements", 200, Category.LIBRARY, Tier.MEDIUM, Kind.RA_COUNT, 100),
        Def("shutterbug", "Shutterbug", "Take 50 captures", 150, Category.LIBRARY, Tier.MEDIUM, Kind.CAPTURES, 50),
        Def("cover-artist", "Cover Artist", "Set custom art on 25 games", 150, Category.LIBRARY, Tier.MEDIUM, Kind.CUSTOM_ART, 25),
        // ---- Hard ----
        Def("hardcore", "Ride or Die", "50 hours in one game", 400, Category.PER_GAME, Tier.HARD, Kind.MINUTES_ONE_GAME, 3000),
        Def("streak-30", "Month of Rift", "Played 30 days in a row", 500, Category.HABIT, Tier.HARD, Kind.STREAK_DAYS, 30),
        Def("obsessed", "Obsessed", "25 hours in one game", 300, Category.PER_GAME, Tier.HARD, Kind.MINUTES_ONE_GAME, 1500),
        Def("marathon", "Marathon", "One session of 3+ hours", 300, Category.PER_GAME, Tier.HARD, Kind.LONGEST_SESSION_ONE_GAME, 180),
        Def("devoted", "Devoted", "25 sessions of the same game", 300, Category.PER_GAME, Tier.HARD, Kind.SESSIONS_ONE_GAME, 25),
        Def("collector-50", "Collector III", "50 different games played", 250, Category.LIBRARY, Tier.HARD, Kind.GAMES_PLAYED, 50),
        Def("total-100", "Century Hours", "100 hours played in total", 300, Category.LIBRARY, Tier.HARD, Kind.TOTAL_MINUTES, 6000),
        Def("collector-100", "Century Club", "100 different games played", 500, Category.LIBRARY, Tier.HARD, Kind.GAMES_PLAYED, 100),
        Def("second-nature", "Second Nature", "250 hours played in total", 400, Category.LIBRARY, Tier.HARD, Kind.TOTAL_MINUTES, 15000),
        Def("wide-net", "Wide Net", "Play 50 games for 15+ minutes each", 400, Category.LIBRARY, Tier.HARD, Kind.GAMES_15MIN, 50),
        Def("console-tour", "Console Tour", "Play 1+ hour on 10 different systems", 400, Category.LIBRARY, Tier.HARD, Kind.SYSTEMS_WITH_MINUTES, 10, 60),
        Def("the-regular", "The Regular", "Play on 100 different days", 400, Category.HABIT, Tier.HARD, Kind.DISTINCT_DAYS, 100),
        Def("big-vault-energy", "Big Vault Energy", "500 games in your library", 250, Category.LIBRARY, Tier.HARD, Kind.LIBRARY_SIZE, 500),
        Def("decade-hopper", "Decade Hopper", "Play 1+ hour in games from 5 different decades", 400, Category.LIBRARY, Tier.HARD, Kind.DECADE_MINUTES, 5, 60),
        Def("fifteen-down", "Fifteen Down", "Beat 15 games", 500, Category.LIBRARY, Tier.HARD, Kind.BEATEN_COUNT, 15),
        Def("genre-master", "Genre Master", "Beat a game in 10 different genres", 400, Category.LIBRARY, Tier.HARD, Kind.GENRE_BEATEN, 10),
        Def("season-pass", "Season Pass", "Play in all 4 seasons", 400, Category.HABIT, Tier.HARD, Kind.SEASONS, 4),
        // ---- Legendary ----
        Def("legend", "Devotion", "100 hours in one game", 1000, Category.PER_GAME, Tier.LEGENDARY, Kind.MINUTES_ONE_GAME, 6000),
        Def("half-a-thousand", "Half a Thousand", "500 hours played in total", 1000, Category.LIBRARY, Tier.LEGENDARY, Kind.TOTAL_MINUTES, 30000),
        Def("centurion", "Centurion", "Play 100 games for 15+ minutes each", 1000, Category.LIBRARY, Tier.LEGENDARY, Kind.GAMES_15MIN, 100),
        Def("console-historian", "Console Historian", "Play 1+ hour on 15 different systems", 1000, Category.LIBRARY, Tier.LEGENDARY, Kind.SYSTEMS_WITH_MINUTES, 15, 60),
        Def("the-finisher", "The Finisher", "Beat 50 games", 1250, Category.LIBRARY, Tier.FINISHER, Kind.BEATEN_COUNT, 50),
        Def("vault-keeper", "Vault Keeper", "1,000 games in your library", 500, Category.LIBRARY, Tier.LEGENDARY, Kind.LIBRARY_SIZE, 1000),
        Def("rift-legend", "Rift Legend", "1,000 hours played in total", 1500, Category.LIBRARY, Tier.LEGENDARY, Kind.TOTAL_MINUTES, 60000)
    )

    /** Per-game detail extras (0.6.0): Comeback Kid / Backlog Breaker for one game. */
    data class GameMilestoneExtras(
        val comebackEarned: Boolean = false,
        val backlogEarned: Boolean = false,
        /** Days the game has sat unlaunched (0 when played or unknown). */
        val backlogAgeDays: Int = 0,
        val nowMs: Long = System.currentTimeMillis()
    )

    /**
     * The per-game milestones for ONE game, from its own
     * [PlaytimeEntry] — used by the game-detail badge case.
     * 0.6.0: the per-game set gains Comeback Kid and Backlog
     * Breaker progress for this game.
     */
    fun forGame(
        entry: PlaytimeEntry?,
        title: String,
        extras: GameMilestoneExtras = GameMilestoneExtras()
    ): List<State> {
        val e = entry ?: PlaytimeEntry()
        fun hoursText(valueMinutes: Int, thresholdMinutes: Int): String =
            "${formatHours(valueMinutes)} / ${formatHours(thresholdMinutes)} hrs"
        fun remainingHours(valueMinutes: Int, thresholdMinutes: Int): String =
            if (valueMinutes >= thresholdMinutes) ""
            else "${formatHours(thresholdMinutes - valueMinutes)} hrs to go"
        val perGame = CATALOGUE.filter {
            it.category == Category.PER_GAME && it.kind != Kind.EVENT_FLAG
        }.map { def ->
            when (def.kind) {
                Kind.SESSIONS_ONE_GAME -> State(
                    def, e.sessions >= def.threshold, "${e.sessions} / ${def.threshold} sessions",
                    (e.sessions.toFloat() / def.threshold).coerceIn(0f, 1f), title,
                    remainingText = if (e.sessions >= def.threshold) ""
                    else "${def.threshold - e.sessions} sessions to go"
                )
                Kind.MINUTES_ONE_GAME -> State(
                    def, e.totalMinutes >= def.threshold, hoursText(e.totalMinutes, def.threshold),
                    (e.totalMinutes.toFloat() / def.threshold).coerceIn(0f, 1f), title,
                    remainingText = remainingHours(e.totalMinutes, def.threshold)
                )
                Kind.LONGEST_SESSION_ONE_GAME -> State(
                    def, e.longestSessionMinutes >= def.threshold, hoursText(e.longestSessionMinutes, def.threshold),
                    (e.longestSessionMinutes.toFloat() / def.threshold).coerceIn(0f, 1f), title,
                    remainingText = remainingHours(e.longestSessionMinutes, def.threshold)
                )
                else -> State(def, false, "", 0f, title)
            }
        }
        val comebackDef = CATALOGUE.first { it.id == "comeback-kid" }
        val gapDays = if (e.lastPlayedEpochMs > 0) {
            ((extras.nowMs - e.lastPlayedEpochMs) / 86_400_000L).toInt().coerceAtLeast(0)
        } else 0
        val comeback = State(
            comebackDef,
            extras.comebackEarned,
            when {
                extras.comebackEarned -> "Earned with this game"
                e.sessions == 0 -> "Play it, leave it 30 days, come back"
                gapDays >= 30 -> "Ready — play 15 minutes"
                else -> "$gapDays / 30 days away"
            },
            if (extras.comebackEarned) 1f else (gapDays / 30f).coerceIn(0f, 0.99f),
            title,
            liveUnlocked = extras.comebackEarned,
            remainingText = when {
                extras.comebackEarned -> ""
                gapDays >= 30 -> "15 minutes to go"
                e.sessions == 0 -> ""
                else -> "${30 - gapDays} days to go"
            }
        )
        val backlogDef = CATALOGUE.first { it.id == "backlog-breaker" }
        val backlog = State(
            backlogDef,
            extras.backlogEarned,
            when {
                extras.backlogEarned -> "Earned with this game"
                e.sessions > 0 -> "Already launched — pick an untouched game"
                extras.backlogAgeDays >= 90 -> "Ready — play 30 minutes"
                else -> "${extras.backlogAgeDays} / 90 days unlaunched"
            },
            if (extras.backlogEarned) 1f else (extras.backlogAgeDays / 90f).coerceIn(0f, 0.99f),
            title,
            liveUnlocked = extras.backlogEarned,
            remainingText = when {
                extras.backlogEarned || e.sessions > 0 -> ""
                extras.backlogAgeDays >= 90 -> "30 minutes to go"
                else -> "${90 - extras.backlogAgeDays} days to go"
            }
        )
        return perGame + comeback + backlog
    }

    /**
     * 0.5.7: the playtime map as it will look once the in-progress
     * session of [gameId] is folded in — one more session, today
     * added to the played days, and [elapsedMinutes] of play so
     * far. Evaluating milestones against this projection lets
     * launch-time milestones fire the moment a game starts, and
     * lets time-based ones fire mid-session from the toast
     * overlay's tick, instead of everything waiting for the
     * session to end. The projection mirrors [PlaySessions.apply]
     * for the fields milestones read; the real fold at session
     * end uses the same measurements, so a projected crossing is
     * a real crossing.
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
     * The app-wide Rift points total: milestone points (computed
     * live from [states]) plus the Rift points RA unlocks have
     * paid ([RiftPoints.raPoints]) — the exact total the library
     * header pill and the Milestones tab already show. The
     * points widget's Rift source reuses this, never a second
     * definition.
     */
    fun riftPointsTotal(states: List<State>, raRiftPoints: Int): Int =
        totalPoints(states) + raRiftPoints

    /**
     * Milestone points earned at or after [weekStartMs], from
     * the earned store's achieved dates ([MilestoneTracker]
     * .earnedAtMs). Only milestones the store timestamps inside
     * the window count; a milestone unlocked in [states] with
     * no store entry (live-only evaluation) contributes nothing
     * to the weekly figure — its points stay in the lifetime
     * total. Entries seeded by the 0.6.0 earned-store migration
     * carry their seed timestamp, so they count only in the
     * week of that first 0.6.0 check.
     */
    fun weeklyPoints(
        states: List<State>,
        earnedAtMs: Map<String, Long>,
        weekStartMs: Long
    ): Int = states.filter { state ->
        state.unlocked && (earnedAtMs[state.def.id] ?: Long.MIN_VALUE) >= weekStartMs
    }.sumOf { it.def.points }

    /**
     * Rift points one RetroAchievements unlock is worth (0.5.6).
     * RA points are tiered onto Rift's own 5 / 10 / 25 / 50 scale
     * so the two sources stay comparable: a standard 5-point RA
     * achievement earns 5 Rift points, a 25-pointer earns 25, and
     * the rare 50/100-point feats earn 50. Awarded once per
     * achievement ID, persisted — see RiftPoints.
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
        nextMilestones(states, limit = 1).firstOrNull()

    /**
     * The locked milestones closest to unlocking, ranked (home
     * refresh, Dec 19, 2026): highest progress fraction first,
     * ties to the lower threshold — the [nextMilestone] ranking
     * extended to a list. The first entry is exactly
     * [nextMilestone]. At most [limit] entries.
     */
    fun nextMilestones(states: List<State>, limit: Int): List<State> {
        if (limit <= 0) return emptyList()
        return states.filter { !it.unlocked }
            .sortedWith(
                compareByDescending<State> { it.progressFraction }
                    .thenBy { it.def.threshold }
            )
            .take(limit)
    }

    /** Hours with one decimal under 10, whole hours at 10+. */
    fun formatHours(minutes: Int): String {
        val hours = minutes / 60.0
        return if (hours < 10) String.format(java.util.Locale.US, "%.1f", hours) else "${hours.toInt()}"
    }

    /**
     * Evaluates the whole catalogue against the tracked data.
     * Legacy entry point (pre-0.6.0 callers and tests): builds
     * inputs from playtime alone, seeding the day ledger from the
     * legacy played days so streaks keep their old meaning.
     */
    fun evaluate(
        playtime: Map<String, PlaytimeEntry>,
        games: List<GameEntry>,
        beatenIds: Set<String>,
        today: Long = System.currentTimeMillis() / 86_400_000L
    ): List<State> {
        val legacyDays = playtime.entries
            .filter { it.key.startsWith("game:") }
            .flatMap { it.value.playedDays }.toSet()
        return evaluate(
            MilestoneInputs(
                playtime = playtime,
                games = games,
                beatenIds = beatenIds,
                dayLedger = DayLedgerMath.seedFromLegacyDays(legacyDays),
                todayLocal = today,
            )
        )
    }

    /** Evaluates the whole catalogue against [inputs]. */
    fun evaluate(inputs: MilestoneInputs): List<State> {
        val byId = inputs.games.associateBy { it.id }
        // Only games that have actually been played (a session ended).
        val played = inputs.playtime.entries
            .filter { (k, v) -> k.startsWith("game:") && v.sessions > 0 }
            .mapNotNull { (k, v) -> byId[k.removePrefix("game:")]?.let { it to v } }
        val qualifyingDays = DayLedgerMath.qualifyingDays(inputs.dayLedger)
        val streak = PlaySessions.currentStreak(qualifyingDays, inputs.todayLocal)
        val totalMinutes = played.sumOf { it.second.totalMinutes }
        val systemsPlayed = played.map { it.first.system }.distinct().size
        val beatenGames = inputs.beatenIds.mapNotNull { byId[it] }
        val beatenCount = beatenGames.size
        val minutesBySystem = played.groupBy { it.first.system }
            .mapValues { (_, v) -> v.sumOf { it.second.totalMinutes } }
        val decadeMinutes = mutableMapOf<Int, Int>()
        for ((game, entry) in played) {
            val year = inputs.metadata[game.id]?.releaseYear
                ?: inputs.metadata[game.id]?.releaseDate?.take(4)?.toIntOrNull()
            if (year != null && year in 1950..2100) {
                val decade = year / 10 * 10
                decadeMinutes[decade] = (decadeMinutes[decade] ?: 0) + entry.totalMinutes
            }
        }
        val beatenGenres = beatenGames.flatMap { game ->
            inputs.metadata[game.id]?.displayGenres.orEmpty()
                .map { it.trim().lowercase(java.util.Locale.US) }
                .filter { it.isNotEmpty() }
        }.toSet()
        val beatenSystems = beatenGames.map { it.system }.toSet()
        val backlogAgeDays = inputs.games
            .filter { (inputs.playtime["game:${it.id}"]?.sessions ?: 0) == 0 }
            .mapNotNull { game ->
                val firstSeen = inputs.gameFirstSeenMs[game.id] ?: return@mapNotNull null
                val clockStart = maxOf(firstSeen, inputs.trackingStartMs)
                ((inputs.nowMs - clockStart) / 86_400_000L).toInt().coerceAtLeast(0)
            }.maxOrNull() ?: 0
        val comebackGapDays = played.maxOfOrNull { (_, entry) ->
            if (entry.lastPlayedEpochMs > 0) {
                ((inputs.nowMs - entry.lastPlayedEpochMs) / 86_400_000L).toInt().coerceAtLeast(0)
            } else 0
        } ?: 0
        val globalLastPlayed = played.maxOfOrNull { it.second.lastPlayedEpochMs } ?: 0L
        val longReturnGapDays = if (globalLastPlayed > 0) {
            ((inputs.nowMs - globalLastPlayed) / 86_400_000L).toInt().coerceAtLeast(0)
        } else 0

        fun hoursText(valueMinutes: Int, thresholdMinutes: Int): String =
            "${formatHours(valueMinutes)} / ${formatHours(thresholdMinutes)} hrs"
        fun hoursRemaining(valueMinutes: Int, thresholdMinutes: Int): String =
            if (valueMinutes >= thresholdMinutes) ""
            else "${formatHours(thresholdMinutes - valueMinutes)} hrs to go"
        fun countRemaining(value: Int, threshold: Int, unit: String): String =
            if (value >= threshold) "" else "${threshold - value} $unit to go"

        fun state(
            def: Def,
            live: Boolean,
            progressText: String,
            fraction: Float,
            bestGameTitle: String? = null,
            remainingText: String = ""
        ): State {
            val unlocked = live || def.id in inputs.earnedIds
            return State(
                def = def,
                unlocked = unlocked,
                progressText = progressText,
                progressFraction = if (unlocked) 1f else fraction.coerceIn(0f, 0.99f),
                bestGameTitle = bestGameTitle,
                liveUnlocked = live,
                remainingText = if (unlocked) "" else remainingText
            )
        }

        return CATALOGUE.map { def ->
            when (def.kind) {
                Kind.SESSIONS_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.sessions }
                    val value = best?.second?.sessions ?: 0
                    state(def, value >= def.threshold, "$value / ${def.threshold} sessions",
                        value.toFloat() / def.threshold, best?.first?.title,
                        countRemaining(value, def.threshold, "sessions"))
                }
                Kind.MINUTES_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.totalMinutes }
                    val value = best?.second?.totalMinutes ?: 0
                    state(def, value >= def.threshold, hoursText(value, def.threshold),
                        value.toFloat() / def.threshold, best?.first?.title,
                        hoursRemaining(value, def.threshold))
                }
                Kind.LONGEST_SESSION_ONE_GAME -> {
                    val best = played.maxByOrNull { it.second.longestSessionMinutes }
                    val value = best?.second?.longestSessionMinutes ?: 0
                    state(def, value >= def.threshold, hoursText(value, def.threshold),
                        value.toFloat() / def.threshold, best?.first?.title,
                        hoursRemaining(value, def.threshold))
                }
                Kind.STREAK_DAYS -> state(
                    def, streak >= def.threshold, "$streak / ${def.threshold} days",
                    streak.toFloat() / def.threshold,
                    remainingText = countRemaining(streak, def.threshold, "days")
                )
                Kind.GAMES_PLAYED -> state(
                    def, played.size >= def.threshold, "${played.size} / ${def.threshold} games",
                    played.size.toFloat() / def.threshold,
                    remainingText = countRemaining(played.size, def.threshold, "games")
                )
                Kind.GAMES_15MIN -> {
                    val value = played.count { it.second.totalMinutes >= 15 }
                    state(def, value >= def.threshold, "$value / ${def.threshold} games at 15+ min",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "games"))
                }
                Kind.SYSTEMS_PLAYED -> state(
                    def, systemsPlayed >= def.threshold, "$systemsPlayed / ${def.threshold} systems",
                    systemsPlayed.toFloat() / def.threshold,
                    remainingText = countRemaining(systemsPlayed, def.threshold, "systems")
                )
                Kind.SYSTEMS_WITH_MINUTES -> {
                    val value = minutesBySystem.values.count { it >= def.minMinutes }
                    state(def, value >= def.threshold, "$value / ${def.threshold} systems at 1h+",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "systems"))
                }
                Kind.TOTAL_MINUTES -> state(
                    def, totalMinutes >= def.threshold, hoursText(totalMinutes, def.threshold),
                    totalMinutes.toFloat() / def.threshold,
                    remainingText = hoursRemaining(totalMinutes, def.threshold)
                )
                Kind.BEATEN_COUNT -> state(
                    def, beatenCount >= def.threshold, "$beatenCount / ${def.threshold} beaten",
                    beatenCount.toFloat() / def.threshold,
                    remainingText = countRemaining(beatenCount, def.threshold, "games")
                )
                Kind.BEATEN_MINUTES -> {
                    val best = beatenGames.mapNotNull { game ->
                        inputs.playtime["game:${game.id}"]?.let { game to it.totalMinutes }
                    }.maxByOrNull { it.second }
                    val value = best?.second ?: 0
                    state(def, value >= def.threshold,
                        if (best == null) "Beat a game you've played 5+ hours"
                        else "${best.first.title} · ${hoursText(value, def.threshold)}",
                        value.toFloat() / def.threshold, best?.first?.title,
                        hoursRemaining(value, def.threshold))
                }
                Kind.BEATEN_SYSTEM_FIRST -> state(
                    def, beatenSystems.isNotEmpty(),
                    if (beatenSystems.isEmpty()) "Beat a game on a new system"
                    else "${beatenSystems.size} systems finished",
                    if (beatenSystems.isEmpty()) 0f else 1f,
                    remainingText = if (beatenSystems.isEmpty()) "1 system to go" else ""
                )
                Kind.LIBRARY_SIZE -> state(
                    def, inputs.games.size >= def.threshold,
                    "${inputs.games.size} / ${def.threshold} games in library",
                    inputs.games.size.toFloat() / def.threshold,
                    remainingText = countRemaining(inputs.games.size, def.threshold, "games")
                )
                Kind.FAVORITES -> {
                    val value = inputs.favoriteIds.count { byId.containsKey(it) }
                    state(def, value >= def.threshold, "$value / ${def.threshold} favorites",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "favorites"))
                }
                Kind.PLAYLISTS -> state(
                    def, inputs.playlistCount >= def.threshold,
                    "${inputs.playlistCount} / ${def.threshold} playlists",
                    inputs.playlistCount.toFloat() / def.threshold,
                    remainingText = countRemaining(inputs.playlistCount, def.threshold, "playlists")
                )
                Kind.DISTINCT_DAYS -> {
                    val value = qualifyingDays.size
                    state(def, value >= def.threshold, "$value / ${def.threshold} days",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "days"))
                }
                Kind.DAY_GAMES -> {
                    val value = DayLedgerMath.bestGamesInOneDay(inputs.dayLedger)
                    state(def, value >= def.threshold, "$value / ${def.threshold} games in a day",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "games"))
                }
                Kind.WEEKEND_MINUTES -> {
                    val value = DayLedgerMath.bestWeekendMinutes(inputs.dayLedger)
                    state(def, value >= def.threshold, hoursText(value, def.threshold),
                        value.toFloat() / def.threshold,
                        remainingText = hoursRemaining(value, def.threshold))
                }
                Kind.DECADES -> {
                    val value = decadeMinutes.size
                    state(def, value >= def.threshold, "$value / ${def.threshold} decades",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "decades"))
                }
                Kind.DECADE_MINUTES -> {
                    val value = decadeMinutes.values.count { it >= def.minMinutes }
                    state(def, value >= def.threshold, "$value / ${def.threshold} decades at 1h+",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "decades"))
                }
                Kind.GENRE_BEATEN -> {
                    val value = beatenGenres.size
                    state(def, value >= def.threshold,
                        "$value of ${def.threshold} genres — beat a game in ${def.threshold - value} more genres",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "genres"))
                }
                Kind.RA_COUNT -> state(
                    def, inputs.raAwardedCount >= def.threshold,
                    if (!inputs.raLinked) "Link RetroAchievements to chase this"
                    else "${inputs.raAwardedCount} / ${def.threshold} achievements",
                    inputs.raAwardedCount.toFloat() / def.threshold,
                    remainingText = if (!inputs.raLinked) ""
                    else countRemaining(inputs.raAwardedCount, def.threshold, "achievements")
                )
                Kind.CAPTURES -> {
                    val count = inputs.capturesCount
                    if (count == null) {
                        state(def, false, "Needs captures access", 0f)
                    } else {
                        state(def, count >= def.threshold, "$count / ${def.threshold} captures",
                            count.toFloat() / def.threshold,
                            remainingText = countRemaining(count, def.threshold, "captures"))
                    }
                }
                Kind.CUSTOM_ART -> {
                    val value = inputs.customArtGameIds.count { byId.containsKey(it) }
                    state(def, value >= def.threshold, "$value / ${def.threshold} games with custom art",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "games"))
                }
                Kind.SEASONS -> {
                    val value = inputs.seasonsPlayed.size
                    val names = listOf("winter", "spring", "summer", "autumn")
                    val missing = names.filterIndexed { i, _ -> i !in inputs.seasonsPlayed }
                    state(def, value >= def.threshold, "$value / ${def.threshold} seasons",
                        value.toFloat() / def.threshold,
                        remainingText = if (missing.isEmpty()) "" else "Still to play: ${missing.joinToString(", ")}")
                }
                Kind.WINDOW_MINUTES -> {
                    val value = inputs.windowMinutes[def.id] ?: 0
                    state(def, value >= def.threshold, "$value / ${def.threshold} min",
                        value.toFloat() / def.threshold,
                        remainingText = countRemaining(value, def.threshold, "min"))
                }
                Kind.EVENT_FLAG -> {
                    val earned = def.id in inputs.eventFlags
                    val (text, fraction, remaining) = when (def.id) {
                        "comeback-kid" -> Triple(
                            if (comebackGapDays >= 30) "Ready — play a game untouched 30+ days for 15 min"
                            else "$comebackGapDays / 30 days away",
                            (comebackGapDays / 30f).coerceIn(0f, 0.99f),
                            if (comebackGapDays >= 30) "15 minutes to go" else "${30 - comebackGapDays} days to go"
                        )
                        "long-return" -> Triple(
                            "$longReturnGapDays / 14 days away",
                            (longReturnGapDays / 14f).coerceIn(0f, 0.99f),
                            if (longReturnGapDays >= 14) "1 hour to go" else "${14 - longReturnGapDays} days to go"
                        )
                        "backlog-breaker" -> Triple(
                            if (backlogAgeDays >= 90) "Ready — play a 90+ day unlaunched game for 30 min"
                            else "$backlogAgeDays / 90 days unlaunched",
                            (backlogAgeDays / 90f).coerceIn(0f, 0.99f),
                            if (backlogAgeDays >= 90) "30 minutes to go" else "${90 - backlogAgeDays} days to go"
                        )
                        "one-more-world" -> Triple(
                            "Play 30 min on a system you've never played",
                            0f,
                            "30 minutes to go"
                        )
                        else -> Triple(def.description, 0f, "")
                    }
                    state(def, earned, if (earned) "Earned" else text, fraction,
                        remainingText = if (earned) "" else remaining)
                }
            }
        }
    }
}
