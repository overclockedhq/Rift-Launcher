package com.overclocked.launcher.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.overclocked.launcher.BuildConfig
import com.overclocked.launcher.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-app update checking (v0.4.2): the launcher checks the Rift-Launcher
 * GitHub releases and tells the user when a newer build is out. The
 * install itself stays manual — Android makes the user confirm via the
 * system installer — so the notification is the point: no more trips
 * to GitHub to find out an update exists.
 *
 * When checks run: on launch, on returning to the foreground (device
 * wake / back from a game), every few hours while Rift stays in the
 * foreground, and once a day in the background via WorkManager for
 * devices where Rift isn't opened. Battery: no wakelocks, no exact
 * alarms, nothing wakes the device for a check — foreground triggers
 * ride on activity the user already caused, the daily worker is
 * inexact and network-constrained, offline triggers skip silently,
 * and a minimum interval between network checks (plus an in-flight
 * guard) debounces launch+wake double-fires. One small GitHub API
 * request per check, far under the unauthenticated rate limit.
 *
 * How a newer build is detected: the GitHub API's /releases/latest
 * gives the tag and the APK asset's updated_at. The APK is downloaded
 * to cache ONLY when the tag or the asset's updated_at changed since
 * the last check (tracked in DataStore), then its versionCode is read
 * with PackageManager and compared with BuildConfig.VERSION_CODE.
 * versionName alone is not enough: a same-version rebuild (0.4.1
 * build 38 -> build 39) has the same versionName and a higher
 * versionCode, and must still be detected as an update.
 */
object AppUpdate {
    private const val TAG = "AppUpdate"
    private const val API_URL = "https://api.github.com/repos/overclockedhq/Rift-Launcher/releases/latest"
    private const val CHANNEL_ID = "rift_updates"
    private const val NOTIFICATION_ID = 4102
    private const val UPDATE_DIR = "updates"
    private const val WORK_NAME = "rift-daily-update-check"

    /**
     * Minimum gap between automatic network checks, whatever the
     * trigger (launch, wake/foreground return, foreground periodic,
     * daily worker). Keeps frequent triggers from turning into
     * frequent network use; the manual Settings check ignores it.
     */
    val MIN_CHECK_INTERVAL_MS: Long = TimeUnit.MINUTES.toMillis(45)

    /** Debounces overlapping automatic triggers (launch + resume). */
    private val autoCheckInFlight = AtomicBoolean(false)

    private val json = Json { ignoreUnknownKeys = true }

    fun releasePageUrl(tag: String): String =
        "https://github.com/overclockedhq/Rift-Launcher/releases/tag/$tag"

    /** Display tag without the leading "v" ("v0.4.1" -> "0.4.1"). */
    fun displayTag(tag: String): String = tag.removePrefix("v")

    // ---- Stored state (DataStore, via LauncherRepository) ----

    /** Everything the checker remembers between runs. */
    data class UpdatePrefs(
        val autoCheckEnabled: Boolean = true,
        val lastCheckedAt: Long = 0L,
        val lastSeenTag: String? = null,
        val lastSeenAssetUpdatedAt: String? = null,
        val lastSeenVersionCode: Int? = null,
        /** 0.5.2: build the user last dismissed the full-screen prompt for. */
        val promptDismissedVersionCode: Int? = null,
        /** 0.5.2: don't re-pop the prompt for that build before this time. */
        val promptSnoozedUntil: Long = 0L
    )

    /**
     * 0.5.2: should the full-screen "update available" prompt pop for
     * the latest seen build? Yes when auto-check is on, a newer build
     * is known, and either it's newer than the build the user last
     * dismissed (a fresh release always pops) or the 24h snooze from
     * that dismissal has run out (so "Later" means "ask again
     * tomorrow", not "never" and not "every launch").
     */
    fun shouldPrompt(prefs: UpdatePrefs, now: Long = System.currentTimeMillis()): Boolean {
        if (!prefs.autoCheckEnabled) return false
        val latest = prefs.lastSeenVersionCode ?: return false
        if (latest <= BuildConfig.VERSION_CODE) return false
        val dismissed = prefs.promptDismissedVersionCode ?: return true
        if (latest > dismissed) return true
        return now >= prefs.promptSnoozedUntil
    }

    /** What the Settings Updates section shows. */
    data class UpdateState(
        val autoCheckEnabled: Boolean = true,
        val lastCheckedAt: Long = 0L,
        val latestTag: String? = null,
        val latestVersionCode: Int? = null,
        val apkCached: Boolean = false
    ) {
        /** True when the latest seen build is newer than this install. */
        val available: Boolean get() = latestVersionCode != null && latestVersionCode > BuildConfig.VERSION_CODE
    }

    /** One check's outcome. */
    data class UpdateCheckResult(
        val available: Boolean,
        val latestTag: String?,
        val latestVersionCode: Int?,
        /** 0.5.0: stored location (Rift Launcher/Updates), content URI or path. */
        val apkFile: String?,
        val checkedAt: Long,
        val error: Boolean
    )

    // ---- GitHub API ----

    @Serializable
    private data class GhAsset(
        val name: String = "",
        val browser_download_url: String = "",
        val updated_at: String = "",
        val size: Long = 0
    )

    @Serializable
    private data class GhRelease(
        val tag_name: String = "",
        val body: String? = null,
        val assets: List<GhAsset> = emptyList()
    )

    /** The latest release's APK asset, or null if the API call failed. */
    private data class LatestRelease(
        val tag: String,
        val apkUrl: String,
        val apkUpdatedAt: String,
        val apkName: String,
        val apkSize: Long
    )

    private fun fetchLatestRelease(): LatestRelease? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(API_URL).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "GitHub releases API ${connection.responseCode}")
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = json.decodeFromString<GhRelease>(body)
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: run {
                Log.w(TAG, "Latest release ${release.tag_name} has no APK asset")
                return null
            }
            LatestRelease(release.tag_name, apk.browser_download_url, apk.updated_at, apk.name, apk.size)
        } catch (e: Exception) {
            Log.w(TAG, "GitHub releases check failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * 0.5.2: a short plain-text excerpt of the latest release notes
     * for the full-screen prompt's "what's new" line. Best-effort:
     * null on any failure, and the prompt simply omits the section.
     * Markdown is stripped down to readable lines (headings, bullets,
     * links, emphasis) and the result is capped so the prompt stays
     * a prompt, not a changelog.
     */
    suspend fun fetchReleaseNotesExcerpt(maxChars: Int = 420): String? =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = URL(API_URL).openConnection() as HttpURLConnection
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "Rift-Launcher")
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val notes = json.decodeFromString<GhRelease>(body).body ?: return@withContext null
                val lines = notes.lines()
                    .map { line ->
                        line.trim()
                            .removePrefix("#").trim()
                            .removePrefix("-").removePrefix("*").trim()
                            .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
                            .replace("**", "").replace("`", "")
                    }
                    .filter { it.isNotBlank() && !it.startsWith("http") }
                val excerpt = lines.joinToString("\n• ", prefix = "• ")
                if (excerpt.length <= maxChars) excerpt
                else excerpt.take(maxChars).substringBeforeLast("\n").trimEnd() + "…"
            } catch (e: Exception) {
                Log.w(TAG, "Release notes fetch failed: ${e.message}")
                null
            } finally {
                connection?.disconnect()
            }
        }

    private fun downloadToFile(
        url: String,
        file: File,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            file.parentFile?.mkdirs()
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            val buffer = ByteArray(8192)
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress?.invoke(downloaded, total)
                    }
                }
            }
            file.length() > 0
        } catch (e: Exception) {
            Log.w(TAG, "Update APK download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    // ---- Cached APK ----

    /** 0.5.0: the update APK for a tag, as stored in Rift Launcher/Updates. */
    fun apkName(tag: String) = "Rift-${RiftStorage.safeName(tag)}.apk"

    /** Where the downloaded APK for a tag lives, or null when not downloaded. IO. */
    fun cachedApkLocation(context: Context, tag: String): String? =
        RiftStorage.find(context, RiftStorage.Folder.UPDATES, apkName(tag))

    /** Keep only [keepName] among the stored update APKs; drop pre-0.5.0 cacheDir/updates. */
    private fun deleteStaleCachedApks(context: Context, keepName: String) {
        runCatching { File(context.cacheDir, UPDATE_DIR).deleteRecursively() }
        RiftStorage.list(context, RiftStorage.Folder.UPDATES)
            .filter { it != keepName && it.startsWith("Rift-") && it.endsWith(".apk", ignoreCase = true) }
            .forEach { RiftStorage.delete(context, RiftStorage.Folder.UPDATES, it) }
    }

    /** versionCode of a downloaded APK, or null if it can't be read. */
    fun readApkVersionCode(context: Context, file: File): Int? = runCatching {
        val info = context.packageManager.getPackageArchiveInfo(
            file.path, PackageManager.PackageInfoFlags.of(0)
        )
        info?.longVersionCode?.toInt()
    }.getOrNull()

    // ---- The check ----

    /**
     * Checks the latest GitHub release and works out whether this
     * install is behind it. Downloads the APK only when the tag or
     * the asset's updated_at changed since the last check — never on
     * every check — then reads its versionCode. On a failed check the
     * last-known state is kept (and the attempt time recorded), so a
     * bad network day never wipes a known update.
     */
    suspend fun checkForUpdate(context: Context, repository: LauncherRepository): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val prefs = repository.updatePrefs.first()
            val now = System.currentTimeMillis()
            val release = fetchLatestRelease()
            if (release == null) {
                repository.recordUpdateCheck(
                    prefs.lastSeenTag, prefs.lastSeenAssetUpdatedAt, prefs.lastSeenVersionCode, now
                )
                val storedAvailable = prefs.lastSeenVersionCode != null &&
                    prefs.lastSeenVersionCode > BuildConfig.VERSION_CODE
                return@withContext UpdateCheckResult(
                    available = storedAvailable,
                    latestTag = prefs.lastSeenTag,
                    latestVersionCode = prefs.lastSeenVersionCode,
                    apkFile = prefs.lastSeenTag
                        ?.let { cachedApkLocation(context, it) }
                        ?.takeIf { storedAvailable },
                    checkedAt = now,
                    error = true
                )
            }
            val changed = release.tag != prefs.lastSeenTag ||
                release.apkUpdatedAt != prefs.lastSeenAssetUpdatedAt
            var newTag = prefs.lastSeenTag
            var newAssetUpdatedAt = prefs.lastSeenAssetUpdatedAt
            var newVersionCode = prefs.lastSeenVersionCode
            var apkFile: String? = cachedApkLocation(context, release.tag)
            var error = false
            if (changed) {
                // New tag or a rebuilt asset: download the APK once so
                // its versionCode can be read (from the staging file),
                // then move it into Rift Launcher/Updates.
                val target = RiftStorage.stagingFile(context, apkName(release.tag))
                deleteStaleCachedApks(context, keepName = apkName(release.tag))
                val ok = downloadToFile(release.apkUrl, target)
                val parsed = if (ok) readApkVersionCode(context, target) else null
                if (parsed != null) {
                    newTag = release.tag
                    newAssetUpdatedAt = release.apkUpdatedAt
                    newVersionCode = parsed
                    apkFile = RiftStorage.commit(context, RiftStorage.Folder.UPDATES, apkName(release.tag), target)
                } else {
                    // Download or parse failed: keep the old record so
                    // the next check retries instead of forgetting it.
                    target.delete()
                    apkFile = null
                    error = true
                }
            }
            repository.recordUpdateCheck(newTag, newAssetUpdatedAt, newVersionCode, now)
            val available = newVersionCode != null && newVersionCode > BuildConfig.VERSION_CODE
            UpdateCheckResult(available, newTag, newVersionCode, apkFile.takeIf { available }, now, error)
        }

    /**
     * Downloads the latest release APK to cache regardless of whether
     * the last check thought anything changed (the Settings
     * "Download" button). Reports progress (downloaded bytes, total
     * bytes, -1 when the size is unknown). Returns the cached file,
     * or null on failure.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        repository: LauncherRepository,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): String? =
        withContext(Dispatchers.IO) {
            val release = fetchLatestRelease() ?: return@withContext null
            val name = apkName(release.tag)
            cachedApkLocation(context, release.tag)?.let { existing ->
                // Already downloaded: re-read nothing, just hand it back.
                return@withContext existing
            }
            deleteStaleCachedApks(context, keepName = name)
            val target = RiftStorage.stagingFile(context, name)
            if (!downloadToFile(release.apkUrl, target, onProgress)) { target.delete(); return@withContext null }
            val versionCode = readApkVersionCode(context, target) ?: run {
                target.delete()
                return@withContext null
            }
            repository.recordUpdateCheck(
                release.tag, release.apkUpdatedAt, versionCode, System.currentTimeMillis()
            )
            RiftStorage.commit(context, RiftStorage.Folder.UPDATES, name, target)
        }

    /** True when a network with internet capability is up. */
    private fun isOnline(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    /**
     * Automatic check for the frequent foreground triggers (launch,
     * wake / return to foreground, periodic while foreground): runs
     * only when auto-check is on, the device is online, no other
     * automatic check is in flight, and the last check was at least
     * [MIN_CHECK_INTERVAL_MS] ago. Skips are silent and record
     * nothing, so the next trigger retries — an offline launch never
     * burns the interval.
     *
     * Returns the result so the caller can pop the full-screen
     * prompt — this only runs while Rift is in the foreground, so no
     * system notification is posted here. The background worker
     * still notifies (that's the path that fires while a game is in
     * front; the prompt then appears when Rift is foregrounded).
     * Null when no check ran. Callers should still re-evaluate the
     * prompt after a null: an update found earlier may have become
     * promptable (snooze expired) without a new network check.
     */
    suspend fun checkNowIfStale(
        context: Context,
        repository: LauncherRepository
    ): UpdateCheckResult? {
        val prefs = repository.updatePrefs.first()
        if (!prefs.autoCheckEnabled) return null
        if (System.currentTimeMillis() - prefs.lastCheckedAt < MIN_CHECK_INTERVAL_MS) return null
        if (!isOnline(context)) return null
        if (!autoCheckInFlight.compareAndSet(false, true)) return null
        return try {
            runCatching { checkForUpdate(context, repository) }.getOrNull()
        } finally {
            autoCheckInFlight.set(false)
        }
    }

    // ---- Daily schedule ----

    /** Schedules the once-a-day check (KEEP: an existing schedule is left alone). */
    fun scheduleDailyCheck(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
        )
    }

    fun cancelDailyCheck(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** Toggles the daily check: sets the flag and schedules/cancels the work. */
    suspend fun setAutoCheck(context: Context, repository: LauncherRepository, enabled: Boolean) {
        repository.setAutoUpdateCheck(enabled)
        if (enabled) scheduleDailyCheck(context) else cancelDailyCheck(context)
    }

    // ---- Notification ----

    /**
     * Intent that opens the launcher straight into Settings > About
     * (the Updates section). [autoDownload] also starts the download
     * as soon as the Updates section opens. The download stays
     * in-launcher — nothing is handed off to a browser.
     */
    fun updateDeepLinkIntent(context: Context, autoDownload: Boolean): Intent {
        return Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_UPDATES, true)
            if (autoDownload) putExtra(MainActivity.EXTRA_AUTO_DOWNLOAD_UPDATE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Posts the "update available" notification. Tapping it opens the
     * launcher's Updates section; the "Download" action opens the
     * same section and starts the in-launcher download right away.
     * If notifications are denied, the update still shows in
     * Settings > About.
     */
    fun notifyUpdateAvailable(context: Context, tag: String, versionCode: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // Denied: the update still shows in Settings > About.
            Log.i(TAG, "Update $tag available but notification permission not granted")
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Rift updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openPending = PendingIntent.getActivity(
            context, 0, updateDeepLinkIntent(context, autoDownload = false),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val downloadPending = PendingIntent.getActivity(
            context, 1, updateDeepLinkIntent(context, autoDownload = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(com.overclocked.launcher.R.drawable.ic_launcher_foreground)
            .setContentTitle("Rift update available")
            .setContentText("Version ${displayTag(tag)} (build $versionCode) is ready to download")
            .setContentIntent(openPending)
            .addAction(
                com.overclocked.launcher.R.drawable.ic_launcher_foreground,
                "Download", downloadPending
            )
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }

    /** Opens the release page in the browser (secondary link from Settings). */
    fun openReleasePage(context: Context, tag: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(releasePageUrl(tag))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    // ---- Install ----

    sealed interface InstallResult {
        /** The system installer was opened. */
        data object Started : InstallResult
        /** "Install unknown apps" isn't allowed yet — the user was sent
         * to the system page to allow it for Rift. */
        data object NeedsUnknownSources : InstallResult
        data object Failed : InstallResult
    }

    /**
     * Opens the system installer for a downloaded APK. Android still
     * makes the user confirm the install — this only gets them there.
     */
    /**
     * 0.5.0: install from a stored location. A private path goes
     * through the FileProvider (files-path "Rift Launcher/"); a
     * document in the shared Rift Launcher folder is handed to the
     * installer as its own content URI with a read grant.
     */
    fun installLocation(context: Context, location: String): InstallResult {
        if (!location.startsWith("content://")) return installUpdate(context, File(location))
        if (!context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                InstallResult.NeedsUnknownSources
            } else InstallResult.Failed
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(location), "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
            InstallResult.Started
        } else InstallResult.Failed
    }

    fun installUpdate(context: Context, apkFile: File): InstallResult {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                InstallResult.NeedsUnknownSources
            } else InstallResult.Failed
        }
        // B67: a file outside the FileProvider's configured roots
        // throws here (that was the emulator-APK install failure:
        // cacheDir/emulators/ wasn't covered) — fail cleanly instead
        // of crashing the calling coroutine.
        val uri = runCatching {
            FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", apkFile
            )
        }.getOrNull() ?: return InstallResult.Failed
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
            InstallResult.Started
        } else InstallResult.Failed
    }

    // ---- Notification permission ----

    /**
     * Asks once for POST_NOTIFICATIONS (Android 13+) so the daily-check
     * alert can actually show. Only when auto-check is on, only if not
     * already granted, and only ever once — a denial is final, and the
     * Settings Updates section still shows the update.
     */
    suspend fun maybeRequestNotificationPermission(
        context: Context,
        repository: LauncherRepository,
        requestPermission: () -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        if (!repository.updatePrefs.first().autoCheckEnabled) return
        if (repository.notificationPermissionAsked.first()) return
        repository.setNotificationPermissionAsked()
        requestPermission()
    }
}
