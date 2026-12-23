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
 * How a newer build is detected (0.5.7, tag-first): the GitHub
 * API's /releases/latest gives the tag; a tag newer than
 * BuildConfig.VERSION_NAME is an update, full stop — a check
 * never downloads the APK. The download (with byte-count
 * verification) and the versionCode read happen on the Download
 * tap; a versionCode learned that way is remembered for the tag,
 * so a same-version rebuild (0.4.1 build 38 -> build 39) is
 * still detected once its APK has been downloaded, and a rebuilt
 * asset (new updated_at/size) re-downloads instead of reusing
 * the stale cache. All API traffic rides [GitHubBudget] (shared
 * 60/hour budget, ETag-conditional, reserve floor for manual
 * checks), with a zero-API-cost web fallback when the budget is
 * spent, and failures are typed so the UI can say "rate limited,
 * resumes at 3:42 PM" instead of blaming the connection.
 */
object AppUpdate {
    private const val TAG = "AppUpdate"
    private const val API_URL = "https://api.github.com/repos/overclockedhq/Rift-Launcher/releases/latest"
    private const val CHANNEL_ID = "rift_updates"
    private const val NOTIFICATION_ID = 4102
    private const val UPDATE_DIR = "updates"
    private const val WORK_NAME = "rift-daily-update-check"
    /** Full notes for the summary + expand screen; GitHub bodies with image URLs run long. */
    private const val NOTES_CACHE_CHARS = 48_000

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
        val promptSnoozedUntil: Long = 0L,
        /** 0.5.7: ETag of the last /releases/latest answer, for conditional checks. */
        val lastEtag: String? = null,
        /** 0.5.7: last good release's APK asset, cached so a 304 or a rate-limited check still knows where the update lives. */
        val cachedApkUrl: String? = null,
        val cachedApkName: String? = null,
        val cachedApkSize: Long = 0L,
        /** 0.5.7: last good release-notes body (capped), so the prompt's what's-new survives a rate-limited check. */
        val cachedNotesBody: String? = null,
        /** GitHub published_at of the last good release, for the update screen subtitle. */
        val cachedPublishedAt: String? = null,
        /** 0.5.7: tag the user last dismissed the prompt for (tag-first dismissal; versionCode kept for pre-0.5.7 records). */
        val promptDismissedTag: String? = null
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
        if (!isUpdateAvailable(prefs.lastSeenTag, prefs.lastSeenVersionCode)) return false
        val dismissedTag = prefs.promptDismissedTag
        if (dismissedTag != null) {
            // A tag newer than the dismissed one always pops; the
            // dismissed tag itself waits out the snooze.
            val latestTag = prefs.lastSeenTag
            if (latestTag != null && compareTags(latestTag, dismissedTag) > 0) return true
            return now >= prefs.promptSnoozedUntil
        }
        // Pre-0.5.7 dismissal record (versionCode only).
        val dismissed = prefs.promptDismissedVersionCode ?: return true
        val latest = prefs.lastSeenVersionCode
        if (latest != null && latest > dismissed) return true
        return now >= prefs.promptSnoozedUntil
    }

    /**
     * 0.5.7 tag-first availability: a release tag newer than this
     * install's version name is an update without downloading
     * anything; a known versionCode (read when the APK was last
     * downloaded) still counts for same-tag rebuilds.
     */
    fun isUpdateAvailable(tag: String?, versionCode: Int?): Boolean =
        (tag != null && tagNewerThanCurrent(tag)) ||
            (versionCode != null && versionCode > BuildConfig.VERSION_CODE)

    /** True when [tag] ("v0.5.7") names a newer version than this install. */
    fun tagNewerThanCurrent(tag: String): Boolean =
        compareTags(tag, "v" + BuildConfig.VERSION_NAME) > 0

    /**
     * Compares two release tags by their numeric version parts
     * ("v0.5.7" vs "v0.5.6" -> positive). Non-numeric suffixes are
     * ignored part-wise; unparseable tags compare equal.
     */
    fun compareTags(a: String, b: String): Int {
        fun parts(tag: String): List<Int> =
            displayTag(tag).split('.').map { part ->
                part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
            }
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val diff = (pa.getOrNull(i) ?: 0) - (pb.getOrNull(i) ?: 0)
            if (diff != 0) return diff
        }
        return 0
    }

    /** What the Settings Updates section shows. */
    data class UpdateState(
        val autoCheckEnabled: Boolean = true,
        val lastCheckedAt: Long = 0L,
        val latestTag: String? = null,
        val latestVersionCode: Int? = null,
        val apkCached: Boolean = false
    ) {
        /** True when the latest seen build is newer than this install (tag-first, 0.5.7). */
        val available: Boolean get() = isUpdateAvailable(latestTag, latestVersionCode)
    }

    /** Why a check or download failed (0.5.7: typed, so the UI can say the true thing). */
    sealed interface UpdateErrorKind {
        /** GitHub's hourly budget is spent; checks resume at [resetAtMs]. The connection is fine. */
        data class RateLimited(val resetAtMs: Long) : UpdateErrorKind
        /** No network answer at all. */
        data object Offline : UpdateErrorKind
        /** GitHub answered with an HTTP error. */
        data class Http(val code: Int) : UpdateErrorKind
        /** The answer couldn't be read (bad JSON, unreadable APK). */
        data object Parse : UpdateErrorKind
        /** The latest release has no APK asset. */
        data object NoApk : UpdateErrorKind
        /** The download came down short of its known size. */
        data object Truncated : UpdateErrorKind
        /** The download failed some other way. */
        data object DownloadFailed : UpdateErrorKind
    }

    /** One check's outcome. */
    data class UpdateCheckResult(
        val available: Boolean,
        val latestTag: String?,
        val latestVersionCode: Int?,
        /** 0.5.0: stored location (Rift Launcher/Updates), content URI or path. */
        val apkFile: String?,
        val checkedAt: Long,
        val errorKind: UpdateErrorKind? = null
    ) {
        val error: Boolean get() = errorKind != null
    }

    /** One download attempt's outcome. */
    sealed interface DownloadResult {
        data class Ok(val location: String) : DownloadResult
        data class Failed(val kind: UpdateErrorKind) : DownloadResult
    }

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
        val published_at: String = "",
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

    /** One latest-release fetch's outcome. */
    private sealed interface FetchOutcome {
        data class Found(val release: LatestRelease) : FetchOutcome
        data class Failed(val kind: UpdateErrorKind) : FetchOutcome
    }

    /**
     * Fetches the latest release through [GitHubBudget] (0.5.7):
     * conditional on the stored ETag, budget-gated, and backed by
     * the last-good cache on a 304. When the API is rate-limited
     * or unreachable, falls back to the public web pages (the
     * releases/latest redirect names the tag; expanded_assets
     * names the APK) at zero API cost — so an update still
     * surfaces while the API budget is spent. Every good answer
     * refreshes the cache (ETag, asset, notes body).
     */
    private suspend fun fetchLatest(
        context: Context,
        repository: LauncherRepository,
        manual: Boolean,
    ): FetchOutcome {
        val prefs = repository.updatePrefs.first()
        when (val result = GitHubBudget.get(context, API_URL, prefs.lastEtag, manual)) {
            is GitHubBudget.GhResult.Ok -> {
                val parsed = runCatching { json.decodeFromString<GhRelease>(result.body) }
                    .getOrElse {
                        Log.w(TAG, "GitHub releases parse failed: ${it.message}")
                        return FetchOutcome.Failed(UpdateErrorKind.Parse)
                    }
                val apk = parsed.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?: run {
                        Log.w(TAG, "Latest release ${parsed.tag_name} has no APK asset")
                        return FetchOutcome.Failed(UpdateErrorKind.NoApk)
                    }
                val release = LatestRelease(
                    parsed.tag_name, apk.browser_download_url, apk.updated_at, apk.name, apk.size
                )
                repository.recordUpdateReleaseCache(
                    etag = result.etag ?: prefs.lastEtag,
                    apkUrl = release.apkUrl,
                    apkName = release.apkName,
                    apkSize = release.apkSize,
                    notesBody = parsed.body?.take(NOTES_CACHE_CHARS),
                    publishedAt = parsed.published_at.takeIf { it.isNotBlank() },
                )
                return FetchOutcome.Found(release)
            }
            GitHubBudget.GhResult.NotModified -> {
                // The cached release is still the latest.
                val tag = prefs.lastSeenTag
                val url = prefs.cachedApkUrl
                if (tag != null && url != null) {
                    return FetchOutcome.Found(
                        LatestRelease(
                            tag, url, prefs.lastSeenAssetUpdatedAt ?: "",
                            prefs.cachedApkName ?: "", prefs.cachedApkSize
                        )
                    )
                }
                Log.w(TAG, "304 with no cached release; falling back to web")
                return fetchLatestViaWeb(repository)
                    ?: FetchOutcome.Failed(UpdateErrorKind.Parse)
            }
            is GitHubBudget.GhResult.RateLimited -> {
                Log.i(TAG, "API rate limited until ${result.resetAtMs}; trying web fallback")
                return fetchLatestViaWeb(repository)
                    ?: FetchOutcome.Failed(UpdateErrorKind.RateLimited(result.resetAtMs))
            }
            is GitHubBudget.GhResult.HttpError -> {
                Log.w(TAG, "GitHub releases API HTTP ${result.code}; trying web fallback")
                return fetchLatestViaWeb(repository)
                    ?: FetchOutcome.Failed(UpdateErrorKind.Http(result.code))
            }
            GitHubBudget.GhResult.NetworkError -> {
                return fetchLatestViaWeb(repository)
                    ?: FetchOutcome.Failed(UpdateErrorKind.Offline)
            }
        }
    }

    /**
     * Non-API fallback (0.5.7): github.com's releases/latest
     * redirect names the tag in its Location header, and the
     * release's expanded_assets fragment links the APK. Costs no
     * API budget. Asset size is unknown on this path, so download
     * byte-verification falls back to Content-Length.
     */
    private suspend fun fetchLatestViaWeb(repository: LauncherRepository): FetchOutcome.Found? {
        val tag = fetchLatestTagViaWeb() ?: return null
        val apkUrl = fetchApkUrlViaWeb(tag) ?: return null
        val release = LatestRelease(
            tag = tag,
            apkUrl = apkUrl,
            apkUpdatedAt = "",
            apkName = apkUrl.substringAfterLast('/'),
            apkSize = 0L,
        )
        repository.recordUpdateReleaseCache(
            etag = null,
            apkUrl = release.apkUrl,
            apkName = release.apkName,
            apkSize = 0L,
            notesBody = null,
            publishedAt = null,
        )
        return FetchOutcome.Found(release)
    }

    private fun fetchLatestTagViaWeb(): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("https://github.com/overclockedhq/Rift-Launcher/releases/latest")
                .openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            val location = connection.getHeaderField("Location") ?: return null
            location.substringAfter("/releases/tag/", "").takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "Web latest-tag fetch failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchApkUrlViaWeb(tag: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(
                "https://github.com/overclockedhq/Rift-Launcher/releases/expanded_assets/$tag"
            ).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val html = connection.inputStream.bufferedReader().use { it.readText() }
            val href = Regex("""href="([^"]+\.apk)"""").find(html)?.groupValues?.getOrNull(1)
                ?: return null
            if (href.startsWith("http")) href else "https://github.com$href"
        } catch (e: Exception) {
            Log.w(TAG, "Web APK-asset fetch failed: ${e.message}")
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
    suspend fun fetchReleaseNotesExcerpt(
        context: Context,
        repository: LauncherRepository,
        maxChars: Int = 420,
    ): String? =
        withContext(Dispatchers.IO) {
            // 0.5.7: the cached notes body first (every good check
            // stores it); only a cache miss spends a request, and
            // that request rides the shared budget + ETag.
            var notes = repository.updatePrefs.first().cachedNotesBody
            if (notes == null) {
                fetchLatest(context, repository, manual = false)
                notes = repository.updatePrefs.first().cachedNotesBody
            }
            val notesBody = notes ?: return@withContext null

            try {
                val lines = notesBody.lines()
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
                Log.w(TAG, "Release notes excerpt failed: ${e.message}")
                null
            }
        }

    /**
     * Full cached GitHub release notes for the update screen.
     * Uses the last good body when present; otherwise spends one
     * check so a later expand can render the real changelog.
     */
    suspend fun fetchReleaseNotesBody(
        context: Context,
        repository: LauncherRepository,
    ): String? =
        withContext(Dispatchers.IO) {
            var notes = repository.updatePrefs.first().cachedNotesBody
            if (notes.isNullOrBlank()) {
                fetchLatest(context, repository, manual = false)
                notes = repository.updatePrefs.first().cachedNotesBody
            }
            notes
        }

    /**
     * Downloads to [file], verifying the byte count (0.5.7): the
     * asset's known size when the API provided one, else the
     * response's Content-Length. A short download is Truncated,
     * never a silent success.
     */
    private fun downloadToFile(
        url: String,
        file: File,
        expectedSize: Long = 0L,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): UpdateErrorKind? {
        var connection: HttpURLConnection? = null
        return try {
            file.parentFile?.mkdirs()
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return UpdateErrorKind.Http(connection.responseCode)
            }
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
            val length = file.length()
            when {
                length <= 0 -> UpdateErrorKind.DownloadFailed
                expectedSize > 0 && length != expectedSize -> {
                    Log.w(TAG, "Update APK truncated: $length of $expectedSize bytes")
                    UpdateErrorKind.Truncated
                }
                total > 0 && downloaded != total -> {
                    Log.w(TAG, "Update APK truncated: $downloaded of $total bytes")
                    UpdateErrorKind.Truncated
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Update APK download failed: ${e.message}")
            UpdateErrorKind.DownloadFailed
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
     * install is behind it. Tag-first (0.5.7): a tag newer than
     * this install's version name is an update — the APK is NOT
     * downloaded during a check (pre-0.5.7 checks downloaded it
     * just to read the versionCode); downloading and parsing
     * happen on the Download tap. A versionCode already known for
     * the same tag (from an earlier download) is carried over, so
     * same-tag rebuilds stay detected once downloaded. On a
     * failed check the last-known state is kept (and the attempt
     * time recorded), so a bad network day never wipes a known
     * update, and the failure comes back typed.
     */
    suspend fun checkForUpdate(
        context: Context,
        repository: LauncherRepository,
        manual: Boolean = false,
    ): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val prefs = repository.updatePrefs.first()
            val now = System.currentTimeMillis()
            when (val outcome = fetchLatest(context, repository, manual)) {
                is FetchOutcome.Failed -> {
                    repository.recordUpdateCheck(
                        prefs.lastSeenTag, prefs.lastSeenAssetUpdatedAt, prefs.lastSeenVersionCode, now
                    )
                    val storedAvailable = isUpdateAvailable(prefs.lastSeenTag, prefs.lastSeenVersionCode)
                    UpdateCheckResult(
                        available = storedAvailable,
                        latestTag = prefs.lastSeenTag,
                        latestVersionCode = prefs.lastSeenVersionCode,
                        apkFile = prefs.lastSeenTag
                            ?.let { cachedApkLocation(context, it) }
                            ?.takeIf { storedAvailable },
                        checkedAt = now,
                        errorKind = outcome.kind
                    )
                }
                is FetchOutcome.Found -> {
                    val release = outcome.release
                    // Carry the known versionCode only while the tag
                    // (and asset, when known) is the one it was read
                    // from; a new tag starts unknown until download.
                    val knownVersionCode = if (
                        release.tag == prefs.lastSeenTag &&
                        (release.apkUpdatedAt.isBlank() ||
                            release.apkUpdatedAt == prefs.lastSeenAssetUpdatedAt)
                    ) prefs.lastSeenVersionCode else null
                    repository.recordUpdateCheck(
                        release.tag,
                        release.apkUpdatedAt.ifBlank { prefs.lastSeenAssetUpdatedAt },
                        knownVersionCode,
                        now
                    )
                    val available = isUpdateAvailable(release.tag, knownVersionCode)
                    UpdateCheckResult(
                        available = available,
                        latestTag = release.tag,
                        latestVersionCode = knownVersionCode,
                        apkFile = cachedApkLocation(context, release.tag)
                            ?.takeIf { available },
                        checkedAt = now,
                        errorKind = null
                    )
                }
            }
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
    ): DownloadResult =
        withContext(Dispatchers.IO) {
            val release = when (val outcome = fetchLatest(context, repository, manual = true)) {
                is FetchOutcome.Found -> outcome.release
                is FetchOutcome.Failed -> return@withContext DownloadResult.Failed(outcome.kind)
            }
            val name = apkName(release.tag)
            val prefs = repository.updatePrefs.first()
            cachedApkLocation(context, release.tag)?.let { existing ->
                // Already downloaded: hand it back only when it is
                // still the current asset — a same-tag rebuild (new
                // asset updated_at or size) re-downloads.
                val sameAsset = (release.apkUpdatedAt.isBlank() ||
                    release.apkUpdatedAt == prefs.lastSeenAssetUpdatedAt) &&
                    (release.apkSize <= 0 ||
                        RiftStorage.size(context, existing) == release.apkSize)
                if (sameAsset) return@withContext DownloadResult.Ok(existing)
            }
            deleteStaleCachedApks(context, keepName = name)
            val target = RiftStorage.stagingFile(context, name)
            downloadToFile(release.apkUrl, target, release.apkSize, onProgress)?.let { kind ->
                target.delete()
                return@withContext DownloadResult.Failed(kind)
            }
            val versionCode = readApkVersionCode(context, target) ?: run {
                target.delete()
                return@withContext DownloadResult.Failed(UpdateErrorKind.Parse)
            }
            repository.recordUpdateCheck(
                release.tag,
                release.apkUpdatedAt.ifBlank { prefs.lastSeenAssetUpdatedAt },
                versionCode,
                System.currentTimeMillis()
            )
            val committed = RiftStorage.commit(context, RiftStorage.Folder.UPDATES, name, target)
            if (committed != null) DownloadResult.Ok(committed)
            else DownloadResult.Failed(UpdateErrorKind.DownloadFailed)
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

    /**
     * Schedules the once-a-day check at the user's chosen time
     * (0.5.7; Automatic = no initial delay). REPLACE with a
     * recomputed delay keeps the daily target stable across
     * relaunches.
     */
    suspend fun scheduleDailyCheck(context: Context) {
        val delayMs = UpdateSchedule.initialDelayMs(UpdateSchedule.current(context))
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, request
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
    fun notifyUpdateAvailable(context: Context, tag: String, versionCode: Int?) {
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
            .setContentText(
                "Version ${displayTag(tag)}" +
                    (versionCode?.let { " (build $it)" } ?: "") +
                    " is ready to download"
            )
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
