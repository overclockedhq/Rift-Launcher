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
 */
object MilestoneTracker {

    private const val PREFS_NAME = "milestone_toasts"
    private const val KEY_SEEDED = "seeded"
    private const val KEY_SEEN = "seen_unlocked_ids"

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
}
