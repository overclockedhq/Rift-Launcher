package com.overclocked.launcher.data

import android.content.Context

/**
 * Milestone-earned detection for the signature toast (0.5.6).
 * Milestones are computed live from tracked play data
 * ([Milestones.evaluate]) and carry no "earned at" timestamp, so
 * "newly earned" means: unlocked in the current evaluation and not
 * in the persisted seen set. The first check after this update
 * seeds the seen set silently — a long history of already-earned
 * milestones must not toast-storm on first launch. After that,
 * each milestone toasts exactly once, when the tracked data first
 * crosses its threshold (a session ending, a game marked beaten).
 *
 * 0.5.7: callers must only check once the playtime and library
 * flows have delivered their first real values. Checking against
 * the flows' initial empty values seeds an empty seen set, and
 * the real data arriving a moment later then reads as a pile of
 * "new" milestones — the bunch Chris saw on first 0.5.6 load.
 * [enqueueMilestoneToasts] also collapses any multi-milestone
 * crossing into one summary toast, so a bunch can never parade
 * even if several thresholds cross in the same evaluation.
 */
object MilestoneTracker {

    private const val PREFS_NAME = "milestone_toasts"
    private const val KEY_SEEDED = "seeded"
    private const val KEY_SEEN = "seen_unlocked_ids"
    private const val KEY_FIRST_LAUNCH_SEEDED = "first_launch_seeded"
    private const val KEY_FIRST_LAUNCH_TOASTED = "first_launch_toasted_game_ids"

    /**
     * Returns the milestones unlocked in [states] that have never
     * been seen before (and records them as seen). Empty on the
     * seeding pass and whenever nothing new crossed a threshold.
     */
    fun check(context: Context, states: List<Milestones.State>): List<Milestones.State> {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unlocked = states.filter { it.unlocked }
        val unlockedIds = unlocked.map { it.def.id }.toSet()
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            prefs.edit()
                .putBoolean(KEY_SEEDED, true)
                .putStringSet(KEY_SEEN, unlockedIds)
                .apply()
            return emptyList()
        }
        val seen = prefs.getStringSet(KEY_SEEN, emptySet()) ?: emptySet()
        val newly = unlocked.filter { it.def.id !in seen }
        if (newly.isNotEmpty()) {
            prefs.edit().putStringSet(KEY_SEEN, seen + unlockedIds).apply()
        }
        return newly
    }

    /**
     * 0.5.7 per-game first launch: true exactly once per game, the
     * first time it launches in Rift. The catalogue's "First
     * Launch" milestone is a one-time global unlock (best game
     * wins), so it cannot celebrate each game's first run; this
     * tracked set can. The first call seeds silently with every
     * game that already has sessions ([alreadyPlayedGameIds]), so
     * an existing library never storms — only a game whose first
     * recorded launch happens after seeding returns true.
     */
    fun checkFirstLaunch(
        context: Context,
        gameId: String,
        alreadyPlayedGameIds: Set<String>,
    ): Boolean {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_FIRST_LAUNCH_SEEDED, false)) {
            prefs.edit()
                .putBoolean(KEY_FIRST_LAUNCH_SEEDED, true)
                .putStringSet(KEY_FIRST_LAUNCH_TOASTED, alreadyPlayedGameIds)
                .apply()
            return false
        }
        val toasted = prefs.getStringSet(KEY_FIRST_LAUNCH_TOASTED, emptySet()) ?: emptySet()
        if (gameId in toasted) return false
        prefs.edit().putStringSet(KEY_FIRST_LAUNCH_TOASTED, toasted + gameId).apply()
        return true
    }
}

/**
 * Fires the milestone toast(s) for one evaluation's newly earned
 * set (0.5.7). One to three toast individually, exactly as 0.5.6
 * did; a larger crossing (first sync, a launch that crosses
 * several thresholds at once) collapses into one summary toast
 * with the combined points — the same burst rule the RA toasts
 * already use, so the queue never becomes a parade.
 */
fun enqueueMilestoneToasts(newly: List<Milestones.State>) {
    if (newly.isEmpty()) return
    if (newly.size > 3) {
        val points = newly.sumOf { it.def.points }
        val names = newly.take(3).joinToString(", ") { it.def.title }
        RiftToastBus.enqueue(
            kind = RiftToastKind.MILESTONE,
            kicker = "MILESTONES EARNED",
            title = "${newly.size} milestones earned",
            body = "$names and ${newly.size - 3} more",
            points = points.takeIf { it > 0 },
            target = RiftToastTarget.Milestones,
            dedupeKey = "milestone-batch:" + newly.joinToString(",") { it.def.id },
        )
        return
    }
    for (state in newly) {
        RiftToastBus.enqueue(
            kind = RiftToastKind.MILESTONE,
            kicker = "MILESTONE EARNED",
            title = state.def.title,
            body = state.bestGameTitle?.let { "$it · ${state.def.description}" }
                ?: state.def.description,
            points = state.def.points,
            target = RiftToastTarget.Milestones,
            dedupeKey = "milestone:${state.def.id}",
        )
    }
}
