package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Downloads update alerts (0.5.6, Chris): Rift watches every
 * emulator and GPU driver in the Downloads catalog and raises the
 * signature toast the moment a developer publishes a new release.
 *
 * Version detection polls each developer's GitHub releases
 * DIRECTLY (Chris's call: never wait on Overclocked updating
 * drivers.json — drivers.json stays the catalog of which drivers
 * exist and where their zips live; the toast fires from the dev's
 * own publish). Polls are ETag conditional requests, so unchanged
 * repos answer 304 and cost nothing against the unauthenticated
 * 60/hour limit. Multi-stream repos (StevenMXZ's Turnip +
 * Qualcomm, K11MCH1, whitebelyash stu/tu, ...) are matched by tag
 * pattern into streams and tracked per stream, never by bare
 * "latest".
 *
 * A changed tag vs last-seen raises: the Blade First toast, a
 * Notification Center entry, and the Downloads badge (unseen
 * count, cleared when Downloads opens). Checks run daily in the
 * background ([UpdateAlertsWorker]), on launch, and when
 * Downloads opens. The first run seeds last-seen silently — no
 * toast storm for everything already current — and a catalog key
 * that appears later seeds silently too. The settings toggle
 * ([setEnabled]) silences checks, toasts, and the badge together.
 */
// Update-alerts state lives in the Downloads DataStore alongside
// the catalog caches it diffs against.
private val ALERTS_ENABLED_KEY = booleanPreferencesKey("update_alerts_enabled")
private val ALERTS_SEEDED_KEY = booleanPreferencesKey("update_alerts_seeded")
private val ALERTS_LAST_SEEN_KEY = stringPreferencesKey("update_alerts_last_seen")
private val ALERTS_ETAGS_KEY = stringPreferencesKey("update_alerts_etags")
private val ALERTS_ENTRIES_KEY = stringPreferencesKey("update_alerts_entries")
private val ALERTS_LAST_CHECK_KEY = longPreferencesKey("update_alerts_last_check")

object UpdateAlerts {

    private const val TAG = "UpdateAlerts"
    private const val WORK_NAME = "rift-update-alerts-daily"

    /** Downloads-open / launch checks inside this window are skipped unless forced. */
    const val MIN_CHECK_INTERVAL_MS: Long = 30L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    @Serializable
    data class AlertEntry(
        val id: String,
        /** "emu:<id>" or "drv:<driverId>:<stream>". */
        val key: String,
        val kind: String, // "emulator" | "driver"
        val name: String,
        val tag: String,
        val atMs: Long,
        val seen: Boolean = false,
    )

    @Serializable
    private data class GhAsset(
        val name: String = "",
        val browser_download_url: String = "",
        val size: Long = 0,
    )

    @Serializable
    private data class GhRelease(
        val tag_name: String = "",
        val name: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val published_at: String = "",
        val html_url: String = "",
        val assets: List<GhAsset> = emptyList(),
    )

    // ---- Settings + state flows ----

    fun enabled(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[ALERTS_ENABLED_KEY] ?: true }

    suspend fun setEnabled(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[ALERTS_ENABLED_KEY] = on }
        if (!on) markSeen(context)
    }

    fun entries(context: Context): Flow<List<AlertEntry>> =
        context.downloadsDataStore.data.map { prefs ->
            val raw = prefs[ALERTS_ENTRIES_KEY] ?: return@map emptyList()
            runCatching { json.decodeFromString<List<AlertEntry>>(raw) }.getOrElse {
                Log.w(TAG, "Could not decode update alerts: ${it.message}")
                emptyList()
            }
        }

    /** The Downloads badge: alerts not yet seen on the Downloads page. */
    fun unseenCount(context: Context): Flow<Int> =
        entries(context).map { list -> list.count { !it.seen } }

    /** Downloads opened: the badge clears; entries stay in the Notification Center until dismissed. */
    suspend fun markSeen(context: Context) {
        val current = readEntries(context)
        if (current.none { !it.seen }) return
        writeEntries(context, current.map { it.copy(seen = true) })
    }

    suspend fun dismiss(context: Context, id: String) {
        writeEntries(context, readEntries(context).filterNot { it.id == id })
    }

    suspend fun clearAll(context: Context) {
        writeEntries(context, emptyList())
    }

    private suspend fun readEntries(context: Context): List<AlertEntry> = entries(context).first()

    private suspend fun writeEntries(context: Context, list: List<AlertEntry>) {
        context.downloadsDataStore.edit { it[ALERTS_ENTRIES_KEY] = json.encodeToString(list.take(30)) }
    }

    // ---- Scheduling ----

    fun scheduleDailyCheck(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateAlertsWorker>(24, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
        )
    }

    // ---- The check ----

    /**
     * One poll across the whole catalog. Returns the alerts this
     * check raised (empty when seeding, disabled, inside the
     * minimum interval, or nothing changed).
     */
    suspend fun check(context: Context, force: Boolean = false): List<AlertEntry> =
        withContext(Dispatchers.IO) {
            val prefs = context.downloadsDataStore.data.first()
            if (!(prefs[ALERTS_ENABLED_KEY] ?: true)) return@withContext emptyList()
            val now = System.currentTimeMillis()
            if (!force && now - (prefs[ALERTS_LAST_CHECK_KEY] ?: 0L) < MIN_CHECK_INTERVAL_MS) {
                return@withContext emptyList()
            }
            val seeded = prefs[ALERTS_SEEDED_KEY] ?: false
            val lastSeen = decodeMap(prefs[ALERTS_LAST_SEEN_KEY])
            val etags = decodeMap(prefs[ALERTS_ETAGS_KEY]).toMutableMap()
            val storedHeads = decodeLiveHeads(prefs[LIVE_DRIVERS_KEY])

            val poll = pollCatalog(context, etags, force, storedHeads)
            // Live driver heads feed the Downloads display merge
            // (DownloadsHub.drivers): persist them whenever a poll
            // brought fresh ones, independent of whether any alert
            // fired — a first-run seed must still show T31v2 even
            // though it raises no toast.
            if (poll.liveHeads.isNotEmpty()) persistLiveHeads(context, poll.liveHeads)
            val currents = poll.currents
            if (currents.isEmpty()) {
                if (poll.sawResponse) {
                    // Steady state: every repo answered 304 (or an
                    // HTTP error we can see). Advance the check clock
                    // and persist any fresh ETags so opening Downloads
                    // does not re-poll the whole catalog every time;
                    // last-seen stands because nothing changed.
                    context.downloadsDataStore.edit { p ->
                        p[ALERTS_ETAGS_KEY] = json.encodeToString(etags)
                        p[ALERTS_LAST_CHECK_KEY] = now
                    }
                    Log.i(TAG, "Update check: catalog unchanged (all conditional hits)")
                } else {
                    Log.w(TAG, "Update check polled nothing (offline?); keeping last-seen")
                }
                return@withContext emptyList()
            }

            val raised = mutableListOf<AlertEntry>()
            val nextSeen = lastSeen.toMutableMap()
            for ((key, current) in currents) {
                val previous = lastSeen[key]
                nextSeen[key] = current.tag
                // First run, or a catalog key that is new to us:
                // seed silently. Only a CHANGED tag alerts.
                if (!seeded || previous == null || previous == current.tag) continue
                raised += AlertEntry(
                    id = "$key@${current.tag}",
                    key = key,
                    kind = current.kind,
                    name = current.name,
                    tag = current.tag,
                    atMs = now,
                )
            }

            context.downloadsDataStore.edit { p ->
                p[ALERTS_LAST_SEEN_KEY] = json.encodeToString(nextSeen)
                p[ALERTS_ETAGS_KEY] = json.encodeToString(etags)
                p[ALERTS_LAST_CHECK_KEY] = now
                p[ALERTS_SEEDED_KEY] = true
            }

            if (raised.isNotEmpty()) {
                val merged = (raised + readEntries(context)).distinctBy { it.id }
                writeEntries(context, merged)
                for (alert in raised) {
                    RiftToastBus.enqueue(
                        kind = if (alert.kind == "driver") RiftToastKind.DRIVER_UPDATE else RiftToastKind.EMULATOR_UPDATE,
                        kicker = if (alert.kind == "driver") "DRIVER UPDATE" else "EMULATOR UPDATE",
                        title = alert.name,
                        body = "Version ${alert.tag} is out — open Downloads to grab it",
                        target = RiftToastTarget.Downloads,
                        dedupeKey = alert.id,
                    )
                }
                Log.i(TAG, "Update alerts raised: ${raised.map { it.id }}")
            }
            raised
        }

    private data class Current(val kind: String, val name: String, val tag: String)

    private data class PollResult(
        val currents: Map<String, Current>,
        /** True when at least one repo answered HTTP (200/304/error), as opposed to every request failing offline. */
        val sawResponse: Boolean,
        /** Newest live release per stream per driver id, for drivers whose repo answered 200 this poll. */
        val liveHeads: Map<String, List<LiveDriverRelease>> = emptyMap(),
    )

    private data class ReleaseFetch(
        val releases: List<GhRelease>?,
        val responded: Boolean,
    )

    /**
     * Polls every catalog repo once and returns the current version
     * per tracked key. Polls are ETag-conditional in steady state:
     * repos that fail or 304 contribute their last-known tag via
     * [etags] bookkeeping — a 304 means "unchanged", so the key is
     * simply absent here and last-seen stands.
     *
     * Two cases fetch unconditionally (no If-None-Match):
     * - [force] (the Downloads Refresh button): a manual refresh
     *   re-reads GitHub for real instead of re-confirming ETags.
     * - A driver with no stored live heads ([storedHeads] has no
     *   entry for its id): an ETag stored before live heads existed
     *   (or before this driver entered the catalog) would 304
     *   forever, so the heads the Downloads display merge needs
     *   would never be captured and the catalog snapshot would
     *   show stale versions permanently. One unconditional fetch
     *   captures the heads and refreshes the ETag; steady state
     *   resumes from there. Alert semantics are untouched — the
     *   currents diff against last-seen exactly as on a 200.
     */
    private suspend fun pollCatalog(
        context: Context,
        etags: MutableMap<String, String>,
        force: Boolean,
        storedHeads: Map<String, List<LiveDriverRelease>>,
    ): PollResult {
        val out = mutableMapOf<String, Current>()
        val liveHeads = mutableMapOf<String, List<LiveDriverRelease>>()
        var sawResponse = false
        coroutineScope {
            val jobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()

            // Emulators: one stream each, latest stable release.
            for (entry in EmulatorCatalog.entries.filter { it.hasDirectDownload }) {
                jobs += async(Dispatchers.IO) {
                    val repo = entry.githubRepo ?: entry.forgejoRepo ?: return@async
                    val url = if (entry.githubRepo != null) {
                        "https://api.github.com/repos/$repo/releases?per_page=10"
                    } else {
                        "https://git.eden-emu.dev/api/v1/repos/$repo/releases?limit=10"
                    }
                    val fetch = fetchReleases(url, repo, etags, unconditional = force)
                    if (fetch.responded) synchronized(out) { sawResponse = true }
                    val releases = fetch.releases ?: return@async
                    val latest = releases.firstOrNull { !it.draft && !it.prerelease && it.tag_name.isNotBlank() }
                        ?: return@async
                    synchronized(out) {
                        out["emu:${entry.id}"] = Current("emulator", entry.name, latest.tag_name)
                    }
                }
            }

            // Drivers: catalog from drivers.json, versions from the
            // devs' GitHub. One poll per repo, streams by tag pattern.
            // If drivers.json has never landed, refresh the hub first
            // so a first alert check does not seed with drivers
            // silently absent (their keys would still seed later,
            // but the catalog should exist before we call it seeded).
            var driversCache = DownloadsHub.drivers(context).first()
            if (driversCache.drivers == null) {
                DownloadsHub.refreshIfStale(context)
                driversCache = DownloadsHub.drivers(context).first()
            }
            val drivers = driversCache.drivers.orEmpty()
            for (driver in drivers) {
                if (driver.repo.isBlank()) continue
                jobs += async(Dispatchers.IO) {
                    val url = "https://api.github.com/repos/${driver.repo}/releases?per_page=15"
                    // No stored heads for this driver yet: fetch
                    // unconditionally, or a pre-live-heads ETag
                    // would 304 forever and the heads would never
                    // be captured (Downloads stuck on the catalog
                    // snapshot). See pollCatalog's doc.
                    val unconditional = force || driver.id !in storedHeads
                    if (unconditional && !force) {
                        Log.i(TAG, "Update check: fetching ${driver.repo} unconditionally (no live heads stored for ${driver.id})")
                    }
                    val fetch = fetchReleases(url, driver.repo, etags, unconditional = unconditional)
                    if (fetch.responded) synchronized(out) { sawResponse = true }
                    val releases = fetch.releases ?: return@async
                    val byStream = releases
                        .filter { !it.draft && it.tag_name.isNotBlank() && it.assets.isNotEmpty() }
                        .filter {
                            "nightly" !in it.tag_name.lowercase() &&
                                "nightly" !in it.name.lowercase() &&
                                !DATE_NIGHTLY_TAG.containsMatchIn(it.tag_name)
                        }
                        .groupBy { streamKey(it.tag_name) }
                    synchronized(out) {
                        val heads = mutableListOf<LiveDriverRelease>()
                        for ((stream, streamReleases) in byStream) {
                            // The EOL line (purple-turnip's
                            // -EOL- builds) is end-of-life: never an
                            // alert, never a display promotion.
                            if (stream == "eol") continue
                            // Releases arrive newest-first; the head of
                            // each stream is its current version.
                            val head = streamReleases.first()
                            heads += LiveDriverRelease(
                                stream = stream,
                                release = DriverRelease(
                                    tag = head.tag_name,
                                    name = head.name,
                                    date = head.published_at.take(10),
                                    url = head.html_url,
                                    zips = head.assets
                                        .filter { it.browser_download_url.isNotBlank() }
                                        .map { DriverAsset(it.name, it.browser_download_url, it.size.takeIf { s -> s > 0 }) }
                                )
                            )
                            // Experimental builds (Vauzi -exp) are
                            // listed for display but never toast as
                            // an update.
                            if (stream == "exp") continue
                            out["drv:${driver.id}:$stream"] =
                                Current("driver", driver.name.ifBlank { driver.id }, head.tag_name)
                        }
                        // Record the entry even when empty (a repo
                        // whose every stream is EOL/nightly): the
                        // stored key is what lets the next poll go
                        // back to conditional requests instead of
                        // fetching this repo unconditionally forever.
                        liveHeads[driver.id] = heads
                    }
                }
            }
            jobs.awaitAll()
        }
        return PollResult(out, sawResponse, liveHeads)
    }

    /**
     * Merges fresh live heads into the stored map (drivers whose
     * repo answered 304 or failed keep their stored heads — a 304
     * means the stored heads are still current).
     */
    private suspend fun persistLiveHeads(
        context: Context,
        fresh: Map<String, List<LiveDriverRelease>>,
    ) {
        val prefs = context.downloadsDataStore.data.first()
        val stored = decodeLiveHeads(prefs[LIVE_DRIVERS_KEY])
        val merged = stored + fresh
        context.downloadsDataStore.edit { it[LIVE_DRIVERS_KEY] = json.encodeToString(merged) }
    }

    private fun decodeLiveHeads(raw: String?): Map<String, List<LiveDriverRelease>> =
        runCatching {
            json.decodeFromString<Map<String, List<LiveDriverRelease>>>(raw ?: "{}")
        }.getOrElse { emptyMap() }

    /**
     * The release stream a driver tag belongs to. Multi-stream
     * repos interleave Qualcomm AdrenoTools builds (v840, v886.6,
     * v891.17), Turnip builds (v40, mesa 25.x/26.x), and vendor
     * lines (stu_/tu_, linux-); bare "latest" would flap between
     * them, so each stream is tracked on its own key.
     */
    internal fun streamKey(tag: String): String {
        val t = tag.lowercase()
        return when {
            t.startsWith("linux-") -> "linux"
            t.startsWith("stu_") -> "stu"
            t.startsWith("tu_") -> "tu"
            // purple-turnip's end-of-life line
            // (vturnip_mrpurple-EOL-24.3.4.adpkg) must never read
            // as the main Turnip stream's latest.
            "-eol-" in t || "_eol_" in t || t.startsWith("eol") -> "eol"
            // Vauzi's experimental builds (4.4-exp) are their own
            // stream so an -exp can never shadow the standard
            // stream's latest.
            EXP_TAG.containsMatchIn(t) -> "exp"
            QUALCOMM_TAG.matches(t) -> "qualcomm"
            "turnip" in t -> "turnip"
            MESA_TAG.matches(t) -> "mesa"
            TURNIP_NUMERIC_TAG.matches(t) -> "turnip"
            else -> "main"
        }
    }

    private val QUALCOMM_TAG = Regex("""^v[89]\d\d(\.\d+)?$""")
    private val MESA_TAG = Regex(""".*2[0-9]\..*""")
    private val TURNIP_NUMERIC_TAG = Regex("""^v\d{1,2}$""")
    private val EXP_TAG = Regex("""[-_]exp($|[-_])""")

    /**
     * Date-stamped daily builds (Banner's v27.0.0-20261209-r2
     * family) are nightlies in everything but name — the tag and
     * release name never say "nightly" — so the date stamp itself
     * is the exclusion signal for alerts and display promotion.
     */
    private val DATE_NIGHTLY_TAG = Regex("""-\d{8}(-r\d+)?$""")

    /**
     * One GET. Conditional by default: returns the release list on
     * 200, null on 304 (unchanged — [etags] already holds the
     * current ETag) or any failure. With [unconditional], no
     * If-None-Match is sent, so GitHub always answers with the
     * release list (see pollCatalog for when that is required).
     * A fresh ETag is stored for the next poll either way; 304s
     * do not count against GitHub's unauthenticated rate limit.
     */
    private fun fetchReleases(
        url: String,
        repo: String,
        etags: MutableMap<String, String>,
        unconditional: Boolean = false,
    ): ReleaseFetch {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            if (!unconditional) {
                synchronized(etags) { etags[repo] }?.let {
                    connection.setRequestProperty("If-None-Match", it)
                }
            }
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            when (connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> ReleaseFetch(null, responded = true)
                HttpURLConnection.HTTP_OK -> {
                    connection.getHeaderField("ETag")?.let { etag ->
                        synchronized(etags) { etags[repo] = etag }
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    ReleaseFetch(json.decodeFromString<List<GhRelease>>(body), responded = true)
                }
                else -> {
                    Log.w(TAG, "Releases poll HTTP ${connection.responseCode} for $repo")
                    ReleaseFetch(null, responded = true)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Releases poll failed for $repo: ${e.message}")
            ReleaseFetch(null, responded = false)
        } finally {
            connection?.disconnect()
        }
    }

    private fun decodeMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrElse {
            Log.w(TAG, "Could not decode stored map: ${it.message}")
            emptyMap()
        }
    }
}

/**
 * Daily background floor for [UpdateAlerts] (0.5.6), mirroring
 * AppUpdate's UpdateCheckWorker: once a day, network-constrained,
 * never wakes the device. A find here toasts when Rift next comes
 * to the foreground (the queue holds it) and lands in the
 * Notification Center + Downloads badge immediately. Never fails
 * the work itself.
 */
class UpdateAlertsWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            UpdateAlerts.check(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Log.w("UpdateAlertsWorker", "Daily update-alerts check failed: ${e.message}")
            Result.success()
        }
    }
}
