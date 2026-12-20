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
 *
 * Award log (home refresh phase 6, Dec 19, 2026): every award
 * made from this build on also records when the achievement was
 * earned (the RA earned date when the set reports one, else the
 * award moment) and the Rift points it paid, so "Rift points
 * this week" is real going forward. Awards made before the log
 * existed have no timestamps and are never backfilled with
 * invented dates: the weekly figure counts only timestamped
 * awards, while the lifetime total stays exact.
 */
object RiftPoints {

    private const val PREFS_NAME = "rift_points"
    private const val KEY_OWNER = "ra_owner"
    private const val KEY_AWARDED_IDS = "ra_awarded_ids"
    private const val KEY_RA_POINTS = "ra_rift_points"
    // "achievementId:epochMs:riftPoints" entries (phase 6).
    private const val KEY_AWARD_LOG = "ra_award_log"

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
     * Each new award is stamped into the award log (phase 6) with
     * the achievement's earned date when reported, else [nowMs].
     */
    fun award(
        context: Context,
        username: String,
        progress: RetroAchievements.RaGameProgress,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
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
            val awardLog = if (owner == username) {
                (prefs.getStringSet(KEY_AWARD_LOG, emptySet()) ?: emptySet()).toMutableSet()
            } else {
                mutableSetOf()
            }
            var total = if (owner == username) prefs.getInt(KEY_RA_POINTS, 0) else 0
            var newlyAwarded = 0
            for (achievement in progress.achievements) {
                if (!achievement.unlocked) continue
                if (awarded.add(achievement.id.toString())) {
                    val points = Milestones.riftPointsForRa(achievement.points)
                    newlyAwarded += points
                    awardLog += "${achievement.id}:" +
                        "${riftAwardEpochMs(achievement.earnedDate, nowMs)}:$points"
                }
            }
            if (newlyAwarded > 0 || owner != username) {
                total += newlyAwarded
                prefs.edit()
                    .putString(KEY_OWNER, username)
                    .putStringSet(KEY_AWARDED_IDS, awarded)
                    .putStringSet(KEY_AWARD_LOG, awardLog)
                    .putInt(KEY_RA_POINTS, total)
                    .apply()
            }
            _raPoints.value = total
            _awardedCount.value = awarded.size
            return newlyAwarded
        }
    }

    /**
     * Rift points paid for RA unlocks earned at or after
     * [weekStartMs], from the award log. Only timestamped awards
     * count: achievements awarded before the log existed carry
     * no date and stay out of the weekly figure (their points
     * remain in the lifetime total). Empty for a different
     * account than the awards belong to.
     */
    fun weeklyRaRiftPoints(context: Context, username: String, weekStartMs: Long): Int {
        init(context)
        synchronized(this) {
            val prefs = prefs(context)
            if (prefs.getString(KEY_OWNER, null) != username) return 0
            val log = parseRiftAwardLog(
                prefs.getStringSet(KEY_AWARD_LOG, emptySet()) ?: emptySet()
            )
            return riftWeeklyPoints(log.values, weekStartMs)
        }
    }
}

/** One timestamped Rift-points award for an RA unlock. */
data class RiftAward(val epochMs: Long, val points: Int)

/**
 * Parses the persisted award log ("id:epochMs:points" entries)
 * into achievement id → award. Malformed entries are skipped,
 * never guessed at.
 */
internal fun parseRiftAwardLog(entries: Set<String>): Map<Int, RiftAward> =
    entries.mapNotNull { entry ->
        val parts = entry.split(":")
        if (parts.size != 3) return@mapNotNull null
        val id = parts[0].toIntOrNull() ?: return@mapNotNull null
        val epochMs = parts[1].toLongOrNull() ?: return@mapNotNull null
        val points = parts[2].toIntOrNull() ?: return@mapNotNull null
        id to RiftAward(epochMs, points)
    }.toMap()

/** Points from awards earned at or after [weekStartMs]. */
internal fun riftWeeklyPoints(awards: Collection<RiftAward>, weekStartMs: Long): Int =
    awards.filter { it.epochMs >= weekStartMs }.sumOf { it.points }

/**
 * The timestamp an award carries: the achievement's RA earned
 * date (start of that local day) when the set reports a
 * parseable one, else the award moment [nowMs]. The retroactive
 * first-sync batch therefore lands on the days the achievements
 * were actually earned, not on sync day.
 */
internal fun riftAwardEpochMs(earnedDate: String?, nowMs: Long): Long {
    val date = earnedDate?.take(10)?.let { raw ->
        runCatching { java.time.LocalDate.parse(raw) }.getOrNull()
    } ?: return nowMs
    return date.atStartOfDay(java.time.ZoneId.systemDefault())
        .toInstant().toEpochMilli()
}

/**
 * Start of the rolling 7-day window the points widgets call
 * "this week": local midnight seven days ago, matching the RA
 * side's earned-date window (earned on or after today − 7).
 */
internal fun riftWeekStartMs(nowMs: Long = System.currentTimeMillis()): Long {
    val zone = java.time.ZoneId.systemDefault()
    val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return today.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
}
