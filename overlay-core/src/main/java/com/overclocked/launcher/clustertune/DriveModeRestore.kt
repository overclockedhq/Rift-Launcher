package com.overclocked.launcher.clustertune

import android.content.Context

/**
 * Build 37: keeps a game's drive mode from outliving the game.
 *
 * ClusterTune profiles are system wide: Chill is a large CPU/GPU underclock. Rift applies a
 * game's (or console's) drive mode when the game launches, and before this change never put the
 * previous mode back. After quitting an emulator the launcher then ran on the game's profile, so
 * a game set to Chill left the launcher itself throttled and sluggish.
 *
 * Now the launch remembers the mode that was active before ([arm]) and, when the launcher comes
 * back to the front, [consume] says which mode to put back. It restores only if the live mode is
 * still the one the game launch applied: if the user changed it meanwhile (ClusterTune app,
 * the panel tile, the home card), or the live mode is custom or unknown, nothing is touched.
 * Modes the user sets on purpose from the panel tile or the home card are never changed.
 *
 * When the previous mode is unknown, the restore target is Beast (stock clocks), so the launcher
 * never ends up stuck on an underclock the user did not pick.
 *
 * v0.4.5 (wave 1): the same arm/restore for the per-game FAN mode
 * (AYN fan_mode int, written through OdinControl). Drive and fan
 * restore are tracked independently — a game may set either, both,
 * or neither — and each restores only when the live value is still
 * the one the launch applied.
 */
class DriveModeRestore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("rift_drive_restore", Context.MODE_PRIVATE)

    /** Call when a launch is about to apply [applied]. Keeps the earliest "before" if one is already pending. */
    fun arm(before: ClusterTune.DriveMode?, applied: ClusterTune.DriveMode) {
        arm(before, applied, null, null)
    }

    /**
     * Call when a launch is about to apply a drive mode and/or a fan
     * mode. Either pair may be null (that half is not touched).
     */
    fun arm(
        before: ClusterTune.DriveMode?,
        applied: ClusterTune.DriveMode?,
        beforeFan: Int?,
        appliedFan: Int?
    ) {
        val keepDrive = prefs.getString(KEY_BEFORE, null)
        val keepFan = prefs.getString(KEY_BEFORE_FAN, null)
        prefs.edit().apply {
            if (applied != null) {
                putString(KEY_BEFORE, keepDrive ?: (before ?: ClusterTune.DriveMode.BEAST).name)
                putString(KEY_APPLIED, applied.name)
            }
            if (appliedFan != null) {
                // Only store a "before" when the live fan mode was
                // actually readable — a null before means "do not
                // restore", and must never be stored as the string
                // "null".
                val beforeFanValue = keepFan ?: beforeFan?.toString()
                if (beforeFanValue != null) putString(KEY_BEFORE_FAN, beforeFanValue)
                putString(KEY_APPLIED_FAN, appliedFan.toString())
            }
        }.apply()
    }

    /** True when a game launch has changed the mode and it has not been restored yet. */
    val pending: Boolean get() = prefs.contains(KEY_BEFORE) || prefs.contains(KEY_BEFORE_FAN)

    /**
     * Call when the launcher is back in front with the live mode [live]. Clears the pending state
     * and returns the mode to apply, or null for "leave it alone".
     */
    fun consume(live: ClusterTune.DriveMode?): ClusterTune.DriveMode? {
        val before = prefs.getString(KEY_BEFORE, null)?.let { n -> ClusterTune.DriveMode.entries.firstOrNull { it.name == n } }
        val applied = prefs.getString(KEY_APPLIED, null)?.let { n -> ClusterTune.DriveMode.entries.firstOrNull { it.name == n } }
        if (!prefs.contains(KEY_BEFORE)) return null
        prefs.edit().remove(KEY_BEFORE).remove(KEY_APPLIED).apply()
        if (before == null || applied == null || live == null) return null
        if (live != applied || live == before) return null
        return before
    }

    /**
     * Fan-mode twin of [consume]: with the live fan mode [liveFan]
     * (AYN fan_mode int, null when unreadable), clears the pending
     * fan state and returns the fan mode to put back, or null for
     * "leave it alone". A missing "before" value means the fan mode
     * was unreadable at launch — then nothing is restored, so the
     * launcher never guesses a fan mode.
     */
    fun consumeFan(liveFan: Int?): Int? {
        if (!prefs.contains(KEY_BEFORE_FAN)) return null
        val before = prefs.getString(KEY_BEFORE_FAN, null)?.toIntOrNull()
        val applied = prefs.getString(KEY_APPLIED_FAN, null)?.toIntOrNull()
        prefs.edit().remove(KEY_BEFORE_FAN).remove(KEY_APPLIED_FAN).apply()
        if (before == null || applied == null || liveFan == null) return null
        if (liveFan != applied || liveFan == before) return null
        return before
    }

    private companion object {
        const val KEY_BEFORE = "before"
        const val KEY_APPLIED = "applied"
        const val KEY_BEFORE_FAN = "before_fan"
        const val KEY_APPLIED_FAN = "applied_fan"
    }
}
