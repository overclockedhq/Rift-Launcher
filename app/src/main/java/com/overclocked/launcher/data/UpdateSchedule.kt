package com.overclocked.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * When the two daily background update checks run (0.5.7,
 * Chris): Automatic (WorkManager's own inexact daily cadence, as
 * before) or a user-chosen daily time. Both daily workers —
 * Rift's own update check and the Downloads update alerts —
 * share the one schedule, so "check at 7:30 AM" means both.
 * WorkManager periodic work is inexact, so a custom time is
 * "around" that time; launch and Downloads-open checks stay
 * immediate either way.
 */
object UpdateSchedule {

    enum class Mode { AUTO, CUSTOM }

    data class Schedule(
        val mode: Mode = Mode.AUTO,
        val hour: Int = 9,
        val minute: Int = 0,
    )

    private val MODE_KEY = stringPreferencesKey("update_schedule_mode")
    private val HOUR_KEY = intPreferencesKey("update_schedule_hour")
    private val MINUTE_KEY = intPreferencesKey("update_schedule_minute")

    fun flow(context: Context): Flow<Schedule> =
        context.downloadsDataStore.data.map { prefs ->
            Schedule(
                mode = if (prefs[MODE_KEY] == "custom") Mode.CUSTOM else Mode.AUTO,
                hour = (prefs[HOUR_KEY] ?: 9).coerceIn(0, 23),
                minute = (prefs[MINUTE_KEY] ?: 0).coerceIn(0, 59),
            )
        }

    suspend fun current(context: Context): Schedule = flow(context).first()

    /** Persists the schedule and re-aims both daily workers at it. */
    suspend fun setSchedule(context: Context, schedule: Schedule) {
        context.downloadsDataStore.edit { prefs ->
            prefs[MODE_KEY] = if (schedule.mode == Mode.CUSTOM) "custom" else "auto"
            prefs[HOUR_KEY] = schedule.hour.coerceIn(0, 23)
            prefs[MINUTE_KEY] = schedule.minute.coerceIn(0, 59)
        }
        rescheduleAll(context)
    }

    /** Re-enqueues both daily workers with the current schedule (REPLACE). */
    suspend fun rescheduleAll(context: Context) {
        AppUpdate.scheduleDailyCheck(context)
        UpdateAlerts.scheduleDailyCheck(context)
    }

    /**
     * Initial delay for the periodic workers: 0 in Automatic mode,
     * else the time until the next HH:MM (today if still ahead,
     * else tomorrow). Recomputed on every schedule, so the daily
     * target holds even across relaunches.
     */
    fun initialDelayMs(schedule: Schedule, now: Long = System.currentTimeMillis()): Long {
        if (schedule.mode != Mode.CUSTOM) return 0L
        val target = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, schedule.hour)
            set(Calendar.MINUTE, schedule.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now) target.add(Calendar.DAY_OF_YEAR, 1)
        return target.timeInMillis - now
    }
}
