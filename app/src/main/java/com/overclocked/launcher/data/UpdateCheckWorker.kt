package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first

/**
 * Daily update check (v0.4.2): runs once a day while auto-check is on,
 * checks the Rift-Launcher GitHub releases, and posts a notification
 * when a newer build is available. Silent when up to date or when the
 * check fails — the next run retries. Never fails the work itself, so
 * WorkManager doesn't back off aggressively on a bad-network day.
 */
class UpdateCheckWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val repository = LauncherRepository(applicationContext)
            if (!repository.updatePrefs.first().autoCheckEnabled) return Result.success()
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
