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
 * own publish). Polls are ETag conditional requests. Note (0.5.7
 * correction): unauthenticated 304s DO count against GitHub's
 * 60/hour limit — the conditional-request exemption applies only
 * to authorized requests. Every poll therefore runs through
 * [GitHubBudget]: one shared budget across the alert poll, the
 * Downloads refresh, and Rift's own update check, with automatic
 * polls stopping at a reserve floor. Since 0.5.7 this poll is
 * also the Downloads refresh: the same per-repo fetch feeds the
 * alert diff, the live driver heads, and the emulator live
 * states (APK pick included), so a Refresh costs one request per
 * repo (~35), not the poll plus a second emulator sweep (~49).
 * Multi-stream repos (StevenMXZ's Turnip + Qualcomm, K11MCH1,
 * whitebelyash stu/tu, ...) are matched by tag pattern into
 * streams and tracked per stream, never by bare "latest".
 *
 * A changed tag vs last-seen raises: the Blade First toast, a
 * Notification Center entry, and the Downloads badge (unseen
 * count, cleared when Downloads opens). Emulator alerts raise
 * only for emulators actually installed on this device (Chris,
 * Jan 1 2027: no Xbox emulator downloaded, no Xbox update Blade);
 * the catalog poll, Downloads listing, and last-seen bookkeeping
 * still cover every emulator, so installing one later starts
 * from the then-current tag instead of a backlog. Driver alerts
 * are unchanged (drivers are files, not installed packages).
 * Checks run daily in the background ([UpdateAlertsWorker], at the user's chosen time
 * when set — see [UpdateSchedule]), on launch, and when
 * Downloads opens. The first run seeds last-seen silently — no
 * toast storm for everything already current — and a catalog key
 * that appears later seeds silently too. The settings toggle
 * ([setEnabled]) silences checks, toasts, and the badge together;
 * the Downloads refresh still runs the poll for live versions
 * while alerts are off, but leaves the alert bookkeeping
 * untouched so re-enabling alerts on releases published meanwhile.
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

    /**
     * Downloads-open / launch checks inside this window are
     * skipped unless forced. 60 minutes (0.5.7, was 30): every
     * poll request counts against the 60/hour budget, so the
     * automatic floor matches the budget window.
     */
    const val MIN_CHECK_INTERVAL_MS: Long = 60L * 60L * 1000L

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

    /** One [pollAndApply] run's outcome. */
    data class PollOutcome(
        val raised: List<AlertEntry>,
        /** Non-null when GitHub's budget blocked part or all of the poll; when it refills. */
        val rateLimitedResetAtMs: Long?,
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

    /**
     * Schedules the daily alerts check at the user's chosen time
     * (0.5.7; Automatic = no initial delay). REPLACE with a
     * recomputed delay keeps the daily target stable across
     * relaunches.
     */
    suspend fun scheduleDailyCheck(context: Context) {
        val delayMs = UpdateSchedule.initialDelayMs(UpdateSchedule.current(context))
        val request = PeriodicWorkRequestBuilder<UpdateAlertsWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, request
        )
    }

    // ---- The check ----

    /**
     * One alert check across the whole catalog. Returns the
     * alerts this check raised (empty when seeding, disabled,
     * inside the minimum interval, or nothing changed).
     */
    suspend fun check(context: Context, force: Boolean = false): List<AlertEntry> {
        val prefs = context.downloadsDataStore.data.first()
        if (!(prefs[ALERTS_ENABLED_KEY] ?: true)) return emptyList()
        val now = System.currentTimeMillis()
        if (!force && now - (prefs[ALERTS_LAST_CHECK_KEY] ?: 0L) < MIN_CHECK_INTERVAL_MS) {
            return emptyList()
        }
        return pollAndApply(context, force = force, manual = force).raised
    }

    /**
     * The shared catalog poll (0.5.7): one request per repo feeds
     * the alert diff, the live driver heads, and the Downloads
     * emulator states. [force] fetches unconditionally (manual
     * Refresh re-reads GitHub instead of re-confirming ETags);
     * [manual] lets the poll spend the budget reserve. While
     * alerts are disabled the poll still refreshes Downloads
     * live data but writes no alert bookkeeping (last-seen,
     * ETags, seed flag, check clock), so turning alerts back on
     * still toasts releases published in between.
     */
    suspend fun pollAndApply(context: Context, force: Boolean, manual: Boolean): PollOutcome =
        withContext(Dispatchers.IO) {
            val prefs = context.downloadsDataStore.data.first()
            val alertsEnabled = prefs[ALERTS_ENABLED_KEY] ?: true
            val now = System.currentTimeMillis()
            val seeded = prefs[ALERTS_SEEDED_KEY] ?: false
            val lastSeen = decodeMap(prefs[ALERTS_LAST_SEEN_KEY])
            val etags = decodeMap(prefs[ALERTS_ETAGS_KEY]).toMutableMap()
            val storedHeads = decodeLiveHeads(prefs[LIVE_DRIVERS_KEY])

            val poll = pollCatalog(context, etags, force, manual, storedHeads, now)
            // Live driver heads feed the Downloads display merge
            // (DownloadsHub.drivers): persist them whenever a poll
            // brought fresh ones, independent of whether any alert
            // fired — a first-run seed must still show T31v2 even
            // though it raises no toast.
            if (poll.liveHeads.isNotEmpty()) persistLiveHeads(context, poll.liveHeads)
            DownloadsHub.applyEmulatorOutcomes(
                context, poll.emulatorFresh, poll.emulatorFailed, poll.emulatorAnswered, now
            )
            if (!alertsEnabled) {
                return@withContext PollOutcome(emptyList(), poll.rateLimitedResetAtMs)
            }

            val currents = poll.currents
            if (currents.isEmpty()) {
                if (poll.sawResponse) {
                    // Steady state: every repo answered 304 (or an
                    // HTTP error we can see). Persist fresh ETags;
                    // advance the check clock only when the budget
                    // didn't block part of the poll, so a
                    // rate-limited poll retries after the reset
                    // instead of sleeping a full interval.
                    context.downloadsDataStore.edit { p ->
                        p[ALERTS_ETAGS_KEY] = json.encodeToString(etags)
                        if (poll.rateLimitedResetAtMs == null) p[ALERTS_LAST_CHECK_KEY] = now
                    }
                    Log.i(TAG, "Update check: catalog unchanged (all conditional hits)")
                } else {
                    Log.w(TAG, "Update check polled nothing (offline or rate limited); keeping last-seen")
                }
                return@withContext PollOutcome(emptyList(), poll.rateLimitedResetAtMs)
            }

            val raised = mutableListOf<AlertEntry>()
            val nextSeen = lastSeen.toMutableMap()
            // Installed-only emulator Blades (Chris, Jan 1 2027):
            // resolve the catalog once so each changed emulator
            // can be checked against the packages on this device.
            val catalogById = DownloadsHub.currentEmulatorCatalog(context)
                .associateBy { it.id }
            for ((key, current) in currents) {
                val previous = lastSeen[key]
                nextSeen[key] = current.tag
                // First run, or a catalog key that is new to us:
                // seed silently. Only a CHANGED tag alerts.
                if (!seeded || previous == null || previous == current.tag) continue
                // An emulator the user has not downloaded never
                // raises a Blade, Notification Center entry, or
                // badge. nextSeen above still advances, so a
                // later install does not replay old releases.
                if (current.kind == "emulator" &&
                    !emulatorInstalled(context, catalogById[key.removePrefix("emu:")])
                ) {
                    Log.i(TAG, "Update alert skipped, emulator not installed: $key@${current.tag}")
                    continue
                }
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
                if (poll.rateLimitedResetAtMs == null) p[ALERTS_LAST_CHECK_KEY] = now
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
            PollOutcome(raised, poll.rateLimitedResetAtMs)
        }

    /**
     * True when any package id Rift knows for [entry] (catalog
     * package/altPackage, hub packages, and the built-in
     * [EmulatorPackages] map, via [knownPackages]) is installed
     * on this device. A null entry or an entry with no known
     * package id counts as NOT installed: no Blade rather than a
     * Blade for something Rift cannot prove is on the device.
     * The Downloads listing still shows the emulator either way.
     */
    private fun emulatorInstalled(context: Context, entry: EmulatorEntry?): Boolean {
        val packages = entry?.knownPackages().orEmpty()
        if (packages.isEmpty()) return false
        val pm = context.packageManager
        return packages.any { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    private data class Current(val kind: String, val name: String, val tag: String)

    private data class PollResult(
        val currents: Map<String, Current>,
        /** True when at least one repo answered HTTP (200/304/error), as opposed to every request failing offline. */
        val sawResponse: Boolean,
        /** Newest live release per stream per driver id, for drivers whose repo answered 200 this poll. */
        val liveHeads: Map<String, List<LiveDriverRelease>> = emptyMap(),
        /** Fresh emulator live states from repos that answered 200 with a usable APK. */
        val emulatorFresh: Map<String, EmulatorLiveState> = emptyMap(),
        /** Emulator ids whose fetch failed (HTTP/network/parse/no usable APK). */
        val emulatorFailed: Set<String> = emptySet(),
        /** Emulator ids whose repo answered 200 or 304 (not budget-blocked). */
        val emulatorAnswered: Set<String> = emptySet(),
        /** Non-null when the GitHub budget blocked part or all of the poll. */
        val rateLimitedResetAtMs: Long? = null,
    )

    private data class ReleaseFetch(
        val releases: List<DownloadsHub.GhRelease>?,
        val responded: Boolean,
        val notModified: Boolean = false,
        val rateLimitedResetAtMs: Long? = null,
    )

    /**
     * Polls every catalog repo once and returns the current
     * version per tracked key plus the Downloads emulator
     * outcomes. Polls are ETag-conditional in steady state: repos
     * that fail or 304 contribute their last-known tag via
     * [etags] bookkeeping — a 304 means "unchanged", so the key
     * is simply absent from currents and last-seen stands.
     *
     * Budget (0.5.7): the whole GitHub side is gated up front —
     * an automatic poll needs its full cost plus the reserve, a
     * manual poll needs a non-empty budget — so a poll never
     * spends itself into a half-updated catalog. Eden's Forgejo
     * is not GitHub and always runs. Per-request pacing and
     * rate-limit header recording live in [GitHubBudget.get].
     *
     * Three cases fetch unconditionally (no If-None-Match):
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
     * - An emulator whose cached state has a build-stamp tag and
     *   no release title yet: a 304 would never store the SemVer
     *   Downloads needs to clear Xendroid+ after install.
     */
    private suspend fun pollCatalog(
        context: Context,
        etags: MutableMap<String, String>,
        force: Boolean,
        manual: Boolean,
        storedHeads: Map<String, List<LiveDriverRelease>>,
        now: Long,
    ): PollResult {
        val out = mutableMapOf<String, Current>()
        val liveHeads = mutableMapOf<String, List<LiveDriverRelease>>()
        val emulatorFresh = mutableMapOf<String, EmulatorLiveState>()
        val emulatorFailed = mutableSetOf<String>()
        val emulatorAnswered = mutableSetOf<String>()
        var sawResponse = false
        var rateLimitedResetAtMs: Long? = null

        // Drivers: catalog from drivers.json, versions from the
        // devs' GitHub. If drivers.json has never landed, fetch
        // it first (drivers only — refreshAll would recurse into
        // this poll) so a first alert check does not seed with
        // drivers silently absent.
        var driversCache = DownloadsHub.drivers(context).first()
        if (driversCache.drivers == null) {
            DownloadsHub.refreshDriversOnly(context)
            driversCache = DownloadsHub.drivers(context).first()
        }
        val drivers = driversCache.drivers.orEmpty()
        val catalog = DownloadsHub.currentEmulatorCatalog(context)

        val githubCost = catalog.count { it.githubRepo != null } +
            drivers.count { it.repo.isNotBlank() }
        val budgetGate = GitHubBudget.canAfford(context, githubCost, manual)
        if (!budgetGate) {
            rateLimitedResetAtMs = GitHubBudget.state(context).resetAtMs
            Log.i(TAG, "Catalog poll held by GitHub budget (cost $githubCost, manual=$manual); reset at $rateLimitedResetAtMs")
        }

        coroutineScope {
            val jobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()

            // Emulators: one stream each, latest stable release.
            // The same fetch picks the Downloads APK (0.5.7 merge).
            val storedEmuStates = DownloadsHub.emulatorStates(context).first()
            for (entry in catalog.filter { it.hasDirectDownload }) {
                jobs += async(Dispatchers.IO) {
                    val repo = entry.githubRepo ?: entry.forgejoRepo ?: return@async
                    if (entry.githubRepo != null && !budgetGate) return@async
                    val url = entry.releasesApiUrl(latestOnly = false) ?: return@async
                    // Pre-releaseName caches 304 forever, so the
                    // Xendroid+ SemVer in the release title would
                    // never land. One unconditional fetch fills it.
                    val stored = storedEmuStates[entry.id]
                    val needsReleaseName = stored != null &&
                        stored.apkUrl.isNotBlank() &&
                        stored.releaseName.isBlank() &&
                        !looksLikeAppVersion(stored.tag)
                    val fetch = fetchReleases(
                        context, url, repo, etags,
                        unconditional = force || needsReleaseName,
                        manual = manual
                    )
                    synchronized(out) {
                        if (fetch.responded) sawResponse = true
                        fetch.rateLimitedResetAtMs?.let { rateLimitedResetAtMs = it }
                        if (fetch.notModified) emulatorAnswered += entry.id
                    }
                    if (fetch.notModified) return@async
                    val releases = fetch.releases ?: run {
                        // A rate-limited fetch is not a repo failure;
                        // anything else (HTTP, network, parse) is.
                        if (fetch.rateLimitedResetAtMs == null) {
                            synchronized(out) { emulatorFailed += entry.id }
                        }
                        return@async
                    }
                    synchronized(out) { emulatorAnswered += entry.id }
                    val latest = pickCatalogRelease(releases, entry.includePrerelease)
                        ?: run {
                            synchronized(out) { emulatorFailed += entry.id }
                            return@async
                        }
                    val apk = DownloadsHub.pickApkAsset(entry, latest.assets)
                    synchronized(out) {
                        out["emu:${entry.id}"] = Current("emulator", entry.name, latest.tag_name)
                        if (apk != null) {
                            emulatorFresh[entry.id] = EmulatorLiveState(
                                tag = latest.tag_name,
                                apkUrl = apk.browser_download_url,
                                apkName = apk.name,
                                apkSize = apk.size,
                                fetchedAt = now,
                                error = false,
                                publishedAt = latest.published_at,
                                releaseName = latest.name,
                            )
                        } else {
                            Log.w(TAG, "Latest ${entry.name} release ${latest.tag_name} has no usable APK asset")
                            emulatorFailed += entry.id
                        }
                    }
                }
            }

            // Drivers: one poll per repo, streams by tag pattern.
            for (driver in drivers) {
                if (driver.repo.isBlank()) continue
                jobs += async(Dispatchers.IO) {
                    if (!budgetGate) return@async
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
                    val fetch = fetchReleases(context, url, driver.repo, etags, unconditional = unconditional, manual = manual)
                    synchronized(out) {
                        if (fetch.responded) sawResponse = true
                        fetch.rateLimitedResetAtMs?.let { rateLimitedResetAtMs = it }
                    }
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
        return PollResult(
            currents = out,
            sawResponse = sawResponse,
            liveHeads = liveHeads,
            emulatorFresh = emulatorFresh,
            emulatorFailed = emulatorFailed,
            emulatorAnswered = emulatorAnswered,
            rateLimitedResetAtMs = rateLimitedResetAtMs,
        )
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
     * One GET through [GitHubBudget] (pacing, budget gate,
     * rate-limit header recording). Conditional by default:
     * returns the release list on 200, null on 304 (unchanged —
     * [etags] already holds the current ETag) or any failure.
     * With [unconditional], no If-None-Match is sent, so GitHub
     * always answers with the release list (see pollCatalog for
     * when that is required). A fresh ETag is stored for the
     * next poll either way. 304s count against the unauthenticated
     * rate limit like any other request (0.5.7 correction — the
     * exemption is for authorized requests only).
     */
    private suspend fun fetchReleases(
        context: Context,
        url: String,
        repo: String,
        etags: MutableMap<String, String>,
        unconditional: Boolean = false,
        manual: Boolean = false,
    ): ReleaseFetch {
        val etag = if (unconditional) null else synchronized(etags) { etags[repo] }
        return when (val result = GitHubBudget.get(context, url, etag, manual)) {
            is GitHubBudget.GhResult.Ok -> {
                result.etag?.let { fresh -> synchronized(etags) { etags[repo] = fresh } }
                val releases = runCatching {
                    json.decodeFromString<List<DownloadsHub.GhRelease>>(result.body)
                }.getOrElse {
                    Log.w(TAG, "Releases poll parse failed for $repo: ${it.message}")
                    return ReleaseFetch(null, responded = true)
                }
                ReleaseFetch(releases, responded = true)
            }
            GitHubBudget.GhResult.NotModified ->
                ReleaseFetch(null, responded = true, notModified = true)
            is GitHubBudget.GhResult.RateLimited ->
                ReleaseFetch(null, responded = result.spent, rateLimitedResetAtMs = result.resetAtMs)
            is GitHubBudget.GhResult.HttpError -> {
                Log.w(TAG, "Releases poll HTTP ${result.code} for $repo")
                ReleaseFetch(null, responded = true)
            }
            GitHubBudget.GhResult.NetworkError -> {
                Log.w(TAG, "Releases poll failed for $repo (network)")
                ReleaseFetch(null, responded = false)
            }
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
 * AppUpdate's UpdateCheckWorker: once a day (at the user's
 * chosen time when set), network-constrained, never wakes the
 * device. A find here toasts when Rift next comes to the
 * foreground (the queue holds it) and lands in the Notification
 * Center + Downloads badge immediately. Never fails the work
 * itself.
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
