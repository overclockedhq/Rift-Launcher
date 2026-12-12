package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first

/**
 * Daily update check (v0.4.2): the background floor under the
 * frequent foreground checks (launch / wake / periodic). Runs once
 * a day while auto-check is on — inexact, network-constrained, never
 * wakes the device on its own — checks the Rift-Launcher GitHub
 * releases, and posts a notification when a newer build is
 * available. Silent when up to date or when the check fails — the
 * next run retries. Never fails the work itself, so WorkManager
 * doesn't back off aggressively on a bad-network day.
 */
class UpdateCheckWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val repository = LauncherRepository(applicationContext)
            val prefs = repository.updatePrefs.first()
            if (!prefs.autoCheckEnabled) return Result.success()
            // A foreground check just ran: don't spend another network
            // check inside the minimum interval. Anything it found
            // already surfaced as the full-screen prompt in Rift.
            if (System.currentTimeMillis() - prefs.lastCheckedAt < AppUpdate.MIN_CHECK_INTERVAL_MS) {
                return Result.success()
            }
            val result = AppUpdate.checkForUpdate(applicationContext, repository)
            if (result.available && result.latestTag != null && result.latestVersionCode != null) {
                AppUpdate.notifyUpdateAvailable(applicationContext, result.latestTag, result.latestVersionCode)
            }
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Daily update check failed: ${e.message}")
            Result.success()
        }
    }

    companion object {
        private const val TAG = "UpdateCheckWorker"
    }
}
