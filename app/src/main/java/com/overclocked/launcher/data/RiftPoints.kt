package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Rift points from RetroAchievements (0.5.6, Chris): unlocking a
 * RetroAchievements achievement also earns Rift points, on Rift's own
 * 5 / 10 / 25 / 50 scale (see [Milestones.riftPointsForRa] for the
 * conversion). Milestone points stay computed live from tracked play
 * data; this object only owns the RetroAchievements side.
 *
 * Awarding is once per achievement, ever: every awarded RA
 * achievement ID is persisted, so re-syncing a set never pays twice.
 * The first sync after this update therefore awards every achievement
 * the user had already earned, exactly once — retroactive by design,
 * so nobody loses points for having played before 0.5.6.
 *
 * Awards belong to one RA account: if the signed-in username changes,
 * the awarded set and total reset, so a different account never
 * inherits (or is blocked by) the previous account's awards.
 */
object RiftPoints {

    private const val PREFS_NAME = "rift_points"
    private const val KEY_OWNER = "ra_owner"
    private const val KEY_AWARDED_IDS = "ra_awarded_ids"
    private const val KEY_RA_POINTS = "ra_rift_points"

    /** Rift points earned from RetroAchievements unlocks so far. */
    private val _raPoints = MutableStateFlow(0)
    val raPoints: StateFlow<Int> = _raPoints.asStateFlow()

    /** How many RA achievements have been awarded Rift points. */
    private val _awardedCount = MutableStateFlow(0)
    val awardedCount: StateFlow<Int> = _awardedCount.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Loads the persisted totals. Safe to call repeatedly. */
    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = prefs(context)
            _raPoints.value = prefs.getInt(KEY_RA_POINTS, 0)
            _awardedCount.value = prefs.getStringSet(KEY_AWARDED_IDS, emptySet())?.size ?: 0
            loaded = true
        }
    }

    /**
     * The RA achievement IDs already awarded Rift points for
     * [username] (empty for a different account — awards reset on
     * account change, see [award]). The exit-refresh diffs a fresh
     * pull against this set to name exactly which unlocks are new.
     */
    fun awardedIds(context: Context, username: String): Set<Int> {
        init(context)
        synchronized(this) {
            val prefs = prefs(context)
            if (prefs.getString(KEY_OWNER, null) != username) return emptySet()
            return (prefs.getStringSet(KEY_AWARDED_IDS, emptySet()) ?: emptySet())
                .mapNotNull { it.toIntOrNull() }.toSet()
        }
    }

    /**
     * Awards Rift points for every unlocked achievement in [progress]
     * that has not been awarded before. Returns the points newly
     * awarded by this call (0 when the set was already fully awarded).
     * Safe to call on every sync — the persisted ID set is the guard.
     */
    fun award(context: Context, username: String, progress: RetroAchievements.RaGameProgress): Int {
        init(context)
        synchronized(this) {
            val prefs = prefs(context)
            val owner = prefs.getString(KEY_OWNER, null)
            val awarded = if (owner == username) {
                (prefs.getStringSet(KEY_AWARDED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            } else {
                // Different RA account than the one these awards belong
                // to: start clean rather than mixing two accounts.
                mutableSetOf()
            }
            var total = if (owner == username) prefs.getInt(KEY_RA_POINTS, 0) else 0
            var newlyAwarded = 0
            for (achievement in progress.achievements) {
                if (!achievement.unlocked) continue
                if (awarded.add(achievement.id.toString())) {
                    newlyAwarded += Milestones.riftPointsForRa(achievement.points)
                }
            }
            if (newlyAwarded > 0 || owner != username) {
                total += newlyAwarded
                prefs.edit()
                    .putString(KEY_OWNER, username)
                    .putStringSet(KEY_AWARDED_IDS, awarded)
                    .putInt(KEY_RA_POINTS, total)
                    .apply()
            }
            _raPoints.value = total
            _awardedCount.value = awarded.size
            return newlyAwarded
        }
    }
}
