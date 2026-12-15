package com.overclocked.launcher.data

import android.content.Context

/**
 * Milestone-earned detection for the signature toast.
 *
 * 0.5.6/0.5.7 model: milestones were computed live and this
 * tracker only remembered which ones had toasted — so a streak
 * badge visually un-earned when the streak broke. 0.6.0 adds an
 * earned store (`milestone_earned`: id → earned-at ms): once
 * earned, always earned ([Milestones.evaluate] ORs the earned
 * set into every state). The first 0.6.0 check seeds the earned
 * store from the old seen set + live evaluation, so every badge
 * earned under 0.5.6/0.5.7 carries over, and retroactive
 * new-catalogue unlocks toast as one batch (the >3-collapse
 * rule in [enqueueMilestoneToasts]) instead of a parade.
 *
 * Callers must only check once the playtime and library flows
 * have delivered their first real values — checking against
 * initial empty values would seed an empty store and the real
 * data arriving a moment later would read as a pile of "new"
 * milestones (the bunch Chris saw on first 0.5.6 load).
 */
object MilestoneTracker {

    private const val PREFS_NAME = "milestone_toasts"
    private const val KEY_SEEDED = "seeded"
    private const val KEY_SEEN = "seen_unlocked_ids"
    private const val KEY_FIRST_LAUNCH_SEEDED = "first_launch_seeded"
    private const val KEY_FIRST_LAUNCH_TOASTED = "first_launch_toasted_game_ids"
    // 0.6.0 earned store.
    private const val KEY_EARNED_SEEDED = "earned_seeded_v2"
    private const val KEY_EARNED = "earned_id_at_ms"

    /** Earned milestone id → earned-at epoch ms (empty before seeding). */
    fun earnedAtMs(context: Context): Map<String, Long> {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getStringSet(KEY_EARNED, emptySet()) ?: emptySet())
            .mapNotNull { entry ->
                val sep = entry.lastIndexOf(':')
                if (sep <= 0) null
                else entry.substring(0, sep) to (entry.substring(sep + 1).toLongOrNull() ?: 0L)
            }.toMap()
    }

    /** Earned milestone ids (feed into [Milestones.MilestoneInputs.earnedIds]). */
    fun earnedIds(context: Context): Set<String> = earnedAtMs(context).keys

    /**
     * Records the unlocked milestones in [states] into the earned
     * store and returns the ones newly earned (to toast). On the
     * seeding pass the store is built from the old seen set plus
     * live evaluation; milestones that were already seen do not
     * re-toast, retroactive new-catalogue unlocks do (as one
     * batch via [enqueueMilestoneToasts]).
     */
    fun record(
        context: Context,
        states: List<Milestones.State>,
        nowMs: Long = System.currentTimeMillis()
    ): List<Milestones.State> {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unlocked = states.filter { it.unlocked }
        val unlockedIds = unlocked.map { it.def.id }.toSet()
        val earned = earnedAtMs(context).toMutableMap()
        if (!prefs.getBoolean(KEY_EARNED_SEEDED, false)) {
            val seen = prefs.getStringSet(KEY_SEEN, emptySet()) ?: emptySet()
            for (id in seen + unlockedIds) {
                if (id !in earned) earned[id] = nowMs
            }
            prefs.edit()
                .putBoolean(KEY_EARNED_SEEDED, true)
                .putBoolean(KEY_SEEDED, true)
                .putStringSet(KEY_SEEN, seen + unlockedIds)
                .putStringSet(KEY_EARNED, earned.map { (id, at) -> "$id:$at" }.toSet())
                .apply()
            return unlocked.filter { it.def.id !in seen }
        }
        val newly = unlocked.filter { it.def.id !in earned }
        if (newly.isNotEmpty()) {
            for (state in newly) earned[state.def.id] = nowMs
            val seen = prefs.getStringSet(KEY_SEEN, emptySet()) ?: emptySet()
            prefs.edit()
                .putStringSet(KEY_SEEN, seen + unlockedIds)
                .putStringSet(KEY_EARNED, earned.map { (id, at) -> "$id:$at" }.toSet())
                .apply()
        }
        return newly
    }

    /**
     * Pre-0.6.0 entry point, kept for existing callers: records
     * into the earned store and returns newly earned milestones.
     */
    fun check(context: Context, states: List<Milestones.State>): List<Milestones.State> =
        record(context, states)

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
