package com.overclocked.launcher.clustertune

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.aure.clustertune.api.contract.ClusterTuneApi
import kotlinx.coroutines.CancellationException

/**
 * ClusterTune integration — real API v1 client.
 *
 * VERIFIED FACTS (see `research/clustertune.md`, researched 2026-11-30;
 * contract ported from `ClusterTuneApi.java`, fetched 2026-11-30):
 * - ClusterTune is a third-party open-source app by Aurelio Bernal, NOT
 *   AYN's app. Repo: https://github.com/AurelioB/ClusterTune (MIT).
 * - Package name (verified): `com.aure.clustertune`
 * - It exposes a DOCUMENTED public API v1 via ContentProvider
 *   (`content://com.aure.clustertune.api`, `ContentResolver.call()` with
 *   `resource.verb` method names): `profile.list`, `profile.apply`,
 *   `tuning.get`/`tuning.set`, `state.get`, `device.get`,
 *   `app.list`/`app.set`/`app.clear`, `api.info`. All authority, method,
 *   extra, reply-key, and error-code constants live in
 *   `com.aure.clustertune.api.contract.ClusterTuneApi` — a faithful Kotlin
 *   port of the repo's `api-contract` module — and are used here, never
 *   hand-written strings.
 * - First use requires the user's one-time in-app approval
 *   ("Allow <launcher> to control ClusterTune?"); the first call can wait
 *   up to 60 s for the answer, and calls fail with `access_denied` /
 *   `access_pending` until granted. The decision is remembered under
 *   ClusterTune Settings → App access.
 * - Fan control is NOT part of ClusterTune. Do not promise it here.
 *   (PULSE / OdinHub do fan control but expose no public API.)
 *
 * Drive modes resolve to profile IDs at runtime via `profile.list`
 * (Chill → Large Underclock, Balanced → Medium Underclock,
 * Sport → Small Underclock, Beast → Stock),
 * never hardcoded per-SoC IDs. Resolved IDs are cached in memory and
 * re-resolved whenever a call fails with `profile_not_found` (users can
 * rename profiles; IDs are what get stored).
 *
 * All API calls run off the main thread (see [ClusterTuneClient]); the
 * public functions here are `suspend` for that reason. The one signature
 * change from the fallback-only version is that [applyDriveMode] is now
 * `suspend` — call it from a coroutine scope.
 *
 * Manifest must declare (already present in AndroidManifest.xml):
 * ```xml
 * <queries>
 *     <provider android:authorities="com.aure.clustertune.api" />
 *     <package android:name="com.aure.clustertune" />
 * </queries>
 * ```
 */
object ClusterTune {

    private const val TAG = "ClusterTune"

    /** Verified package name (see research/clustertune.md §1). */
    const val PACKAGE_NAME = "com.aure.clustertune"

    /** ContentProvider authority for the documented API v1. */
    const val API_AUTHORITY = "com.aure.clustertune.api"

    /** ClusterTune releases page — where users install the app from (see research §4). */
    const val RELEASES_URL = "https://github.com/AurelioB/ClusterTune/releases"

    /**
     * Performance profiles — a four-tier ladder.
     *
     * "Sport" is the WORKING LABEL for the third tier (Small Underclock);
     * Chris has not named it yet and may rename it. The label lives only
     * here — the UI reads it from this enum — so renaming it is a one-line
     * change. The mapping to ClusterTune profiles is by runtime name
     * matching (see [resolveProfile]), never hardcoded IDs.
     */
    enum class DriveMode(val label: String, val description: String) {
        CHILL("Chill", "Lowest power, coolest running"),
        BALANCED("Balanced", "Everyday gaming"),
        SPORT("Sport", "One step below full power"),
        BEAST("Beast", "Full stock clocks")
    }

    sealed interface DriveModeResult {
        /** Mode was applied through the ClusterTune API. */
        data object Applied : DriveModeResult

        /** No usable profile could be resolved for this mode on this device. */
        data object NotSupported : DriveModeResult

        /** ClusterTune is not installed on this device. */
        data object NotInstalled : DriveModeResult

        /** ClusterTune is waiting for the user to approve this app (notification or dialog). */
        data object AccessPending : DriveModeResult

        /** The user denied this app. It can be re-allowed in ClusterTune Settings → App access. */
        data object AccessDenied : DriveModeResult

        /** ClusterTune answered but tuning is unavailable (e.g. no PServer/root). [reason] is the API's own string, if any. */
        data class Unavailable(val reason: String?) : DriveModeResult

        /** The call failed for another reason (apply error, provider unreachable, …). [message] is user-safe text. */
        data class Failed(val message: String?) : DriveModeResult
    }

    /** Result of assigning a per-game profile via `app.set`. */
    sealed interface GameProfileResult {
        data object Applied : GameProfileResult
        data object NotInstalled : GameProfileResult
        data object AccessPending : GameProfileResult
        data object AccessDenied : GameProfileResult
        data class Failed(val message: String?) : GameProfileResult
    }

    /** What [detect] found about ClusterTune on this device. */
    sealed interface Status {
        /** ClusterTune is not installed. */
        data object NotInstalled : Status

        /** Installed, but the user hasn't answered the one-time approval yet. */
        data object AccessPending : Status

        /** Installed, but the user denied this app (re-allow in ClusterTune Settings → App access). */
        data object AccessDenied : Status

        /** Installed and reachable, but tuning can't run (e.g. no PServer/root). */
        data class Unavailable(val reason: String?) : Status

        /** Installed, approved, and tuning works. */
        data class Ready(
            val executionMethod: String?,
            val profiles: List<ClusterTuneProfile>
        ) : Status
    }

    /** The canonical ClusterTune profile name each drive mode maps to. */
    private val MODE_PROFILE_NAMES = mapOf(
        DriveMode.CHILL to "Large Underclock",
        DriveMode.BALANCED to "Medium Underclock",
        DriveMode.SPORT to "Small Underclock",
        DriveMode.BEAST to "Stock"
    )

    /**
     * Normalizes a profile name for matching: lowercase, non-alphanumerics
     * collapsed to spaces. The runtime names are not guaranteed to be the
     * canonical display names — the API's own examples apply by short names
     * (`"medium"`, `"stock"`), so matching must be tolerant.
     */
    private fun normalizeProfileName(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /**
     * Whether a (normalized) profile name means [mode]: the full display
     * name ("large underclock"), the short name ("large"), or a name
     * carrying the same keywords ("Large Underclock (30W)").
     */
    private fun nameMatchesMode(normalizedName: String, mode: DriveMode): Boolean {
        val words = normalizedName.split(" ").filter { it.isNotEmpty() }.toSet()
        return when (mode) {
            DriveMode.CHILL -> "large" in words && "underclock" in words || normalizedName == "large"
            DriveMode.BALANCED -> "medium" in words && "underclock" in words || normalizedName == "medium"
            DriveMode.SPORT -> "small" in words && "underclock" in words || normalizedName == "small"
            DriveMode.BEAST -> normalizedName == "stock" || normalizedName == "default" ||
                normalizedName == "standard"
        }
    }

    /** Among name-matching profiles, prefer the bundled preset, then virtual, then first. */
    private fun preferBundled(matches: List<ClusterTuneProfile>): ClusterTuneProfile =
        matches.firstOrNull { it.source == "bundled" }
            ?: matches.firstOrNull { it.source == "virtual" }
            ?: matches.first()

    /** In-memory cache of resolved profile IDs (per mode). Re-resolved on `profile_not_found`. */
    private val resolvedProfileIds = mutableMapOf<DriveMode, String>()

    /** True if ClusterTune is installed (PackageManager lookup). */
    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE_NAME, 0)
        true
    }.getOrDefault(false)

    /**
     * True when ClusterTune's API provider is reachable on this device
     * (see [ClusterTuneClient.isClusterTuneAvailable]). The provider is
     * what every API call actually touches, so this is the check the UI
     * and the API functions gate on: false means the ClusterTune controls
     * show "Device not supported" and no provider call is ever attempted.
     */
    fun isClusterTuneAvailable(context: Context): Boolean =
        ClusterTuneClient.isClusterTuneAvailable(context)

    /**
     * Open the ClusterTune app so the user can switch profiles manually.
     * Returns false if ClusterTune is not installed or has no launch intent.
     */
    fun openApp(context: Context): Boolean {
        val intent: Intent = context.packageManager
            .getLaunchIntentForPackage(PACKAGE_NAME) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    /**
     * Open ClusterTune's GitHub releases page so the user can install it.
     * This is the primary fallback when ClusterTune is not installed
     * (research/clustertune.md §4).
     */
    fun openInstallPage(context: Context): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    /**
     * Full detection: installed? approved? can tuning run? Runs one harmless
     * read call (`profile.list`) and maps its outcome. Must be called from a
     * coroutine (the first call can wait up to 60 s for user approval).
     */
    suspend fun detect(context: Context): Status {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return Status.NotInstalled
        return try {
            val list = ClusterTuneClient.listProfiles(context)
            if (!list.available) {
                Status.Unavailable(list.unavailableReason)
            } else {
                Status.Ready(list.executionMethod, list.profiles)
            }
        } catch (e: ClusterTuneException) {
            when (e.code) {
                ClusterTuneApi.ErrorCode.ACCESS_PENDING -> Status.AccessPending
                ClusterTuneApi.ErrorCode.ACCESS_DENIED -> Status.AccessDenied
                ClusterTuneApi.ErrorCode.UNAVAILABLE -> Status.Unavailable(e.message)
                else -> Status.Unavailable(e.message)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A malformed reply must surface as Unavailable, never crash.
            Status.Unavailable(e.message)
        }
    }

    /**
     * Resolves a drive mode to a profile ID on this device via
     * `profile.list`. Exact name match first; if the named profile is
     * absent, [resolveProfile] falls back through keyword and frequency
     * matching — and returns null rather than guessing when nothing
     * matches (the UI then reports "no profile for this mode" instead of
     * silently applying the wrong one; see the v0.1.0 Chill→Medium bug).
     */
    private suspend fun resolveProfileId(
        context: Context,
        mode: DriveMode
    ): String? {
        resolvedProfileIds[mode]?.let { return it }
        val list = ClusterTuneClient.listProfiles(context)
        val profile = resolveProfile(list.profiles, mode) ?: return null
        resolvedProfileIds[mode] = profile.id
        Log.d(TAG, "Drive mode $mode resolved to profile '${profile.name}' (${profile.id})")
        return profile.id
    }

    /**
     * Resolves a drive mode to a profile from a `profile.list` result.
     * Pure logic, testable without a device.
     *
     * Stages, in order — and it NEVER guesses:
     * 1. Exact match on the canonical display name (normalized).
     * 2. Keyword match ("large"+"underclock", short name "large", …).
     * 3. Frequency ordering, only when at least one profile reports a
     *    max CPU frequency: underclocks ascending — Chill takes the lowest
     *    ceiling, Balanced the middle, Sport the highest underclock (only
     *    when three or more underclocks exist, so the tiers stay distinct),
     *    Beast the highest ceiling overall.
     * 4. Otherwise null.
     */
    internal fun resolveProfile(
        profiles: List<ClusterTuneProfile>,
        mode: DriveMode
    ): ClusterTuneProfile? {
        if (profiles.isEmpty()) return null
        val normalized = profiles.map { it to normalizeProfileName(it.name) }
        // 1. Exact canonical name.
        val canonical = normalizeProfileName(MODE_PROFILE_NAMES.getValue(mode))
        normalized.filter { it.second == canonical }.map { it.first }
            .takeIf { it.isNotEmpty() }?.let { return preferBundled(it) }
        // 2. Keyword / short-name match.
        normalized.filter { nameMatchesMode(it.second, mode) }.map { it.first }
            .takeIf { it.isNotEmpty() }?.let { return preferBundled(it) }
        // 3. Frequency ordering — only when the data actually exists.
        if (profiles.none { it.maxCpuKhz != null }) return null
        val underclocks = profiles
            .filter { "underclock" in normalizeProfileName(it.name) }
            .sortedBy { it.maxCpuKhz ?: Long.MAX_VALUE }
        return when (mode) {
            DriveMode.CHILL -> underclocks.firstOrNull()
            DriveMode.BALANCED -> underclocks.getOrNull(underclocks.size / 2)
            DriveMode.SPORT -> underclocks.lastOrNull()?.takeIf { underclocks.size >= 3 }
            DriveMode.BEAST -> profiles.maxByOrNull { it.maxCpuKhz ?: Long.MIN_VALUE }
        }
    }

    /**
     * Applies a drive mode via the documented API v1: resolves the mode to a
     * profile ID at runtime via `profile.list`, then calls `profile.apply`
     * with that ID. If the cached ID no longer exists (`profile_not_found`),
     * the cache is cleared and resolution runs once more from a fresh list.
     * Call from a coroutine — the first call can wait up to 60 s for the
     * user's one-time approval in ClusterTune.
     */
    suspend fun applyDriveMode(context: Context, mode: DriveMode): DriveModeResult {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return DriveModeResult.NotInstalled
        return try {
            val profileId = resolveProfileId(context, mode)
                ?: return DriveModeResult.NotSupported
            try {
                ClusterTuneClient.applyProfile(context, profileId)
            } catch (e: ClusterTuneException) {
                if (e.code == ClusterTuneApi.ErrorCode.PROFILE_NOT_FOUND) {
                    // Profile renamed/deleted since we cached it: re-resolve once.
                    resolvedProfileIds.remove(mode)
                    val freshId = resolveProfileId(context, mode)
                        ?: return DriveModeResult.NotSupported
                    ClusterTuneClient.applyProfile(context, freshId)
                } else {
                    throw e
                }
            }
            DriveModeResult.Applied
        } catch (e: ClusterTuneException) {
            mapError(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A malformed reply must surface as Failed, never crash.
            DriveModeResult.Failed(e.message)
        }
    }

    /**
     * Reads the currently applied drive mode via `state.get`, matching the
     * live profile back to a [DriveMode] by ID (cached resolutions) or by
     * name. Returns null when the live values are custom, Auto Tune is
     * active, ClusterTune is unreachable, or access is not granted — the UI
     * keeps its last known mode in that case.
     */
    suspend fun currentDriveMode(context: Context): DriveMode? {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return null
        return try {
            val state = ClusterTuneClient.getState(context)
            val liveId = state.profileId
            val liveName = state.profileName
            if (liveId == null && liveName == null) return null
            // Match by cached ID first, then by name (same tolerant matching
            // as resolution — the live name may be the short form).
            resolvedProfileIds.entries.firstOrNull { it.value == liveId }?.key
                ?: liveName?.let { name ->
                    val normalized = normalizeProfileName(name)
                    DriveMode.entries.firstOrNull { mode ->
                        normalized == normalizeProfileName(MODE_PROFILE_NAMES.getValue(mode)) ||
                            nameMatchesMode(normalized, mode)
                    }
                }
        } catch (_: ClusterTuneException) {
            null
        } catch (_: Exception) {
            // A malformed reply must never crash the home screen.
            null
        }
    }

    /**
     * Assigns a drive mode to one game package via `app.set`, so ClusterTune
     * applies that profile whenever the game is visible and restores the
     * saved tuning when it exits. No launcher bookkeeping needed. This is
     * exposed for the game library to use later; it is not wired into the
     * library UI yet.
     */
    suspend fun setGameDriveMode(
        context: Context,
        packageName: String,
        mode: DriveMode
    ): GameProfileResult {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return GameProfileResult.NotInstalled
        return try {
            val profileId = resolveProfileId(context, mode)
                ?: return GameProfileResult.Failed("No $mode profile found on this device")
            ClusterTuneClient.setAppProfile(context, packageName, profileId)
            GameProfileResult.Applied
        } catch (e: ClusterTuneException) {
            when (e.code) {
                ClusterTuneApi.ErrorCode.ACCESS_PENDING -> GameProfileResult.AccessPending
                ClusterTuneApi.ErrorCode.ACCESS_DENIED -> GameProfileResult.AccessDenied
                else -> GameProfileResult.Failed(e.message)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GameProfileResult.Failed(e.message)
        }
    }

    /**
     * Assigns an Auto Tune FPS target to one game package via `app.set`
     * (`autotune=FPS`, 1–1000). Requires Auto Tune enabled in ClusterTune's
     * Settings, otherwise the call fails with `unsupported` — surfaced here
     * as [GameProfileResult.Failed]. Never exceed the display refresh rate.
     * Exposed for the game library to use later; not wired into the UI yet.
     */
    suspend fun setGameAutoTune(
        context: Context,
        packageName: String,
        targetFps: Int
    ): GameProfileResult {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return GameProfileResult.NotInstalled
        return try {
            ClusterTuneClient.setAppAutoTune(context, packageName, targetFps)
            GameProfileResult.Applied
        } catch (e: ClusterTuneException) {
            when (e.code) {
                ClusterTuneApi.ErrorCode.ACCESS_PENDING -> GameProfileResult.AccessPending
                ClusterTuneApi.ErrorCode.ACCESS_DENIED -> GameProfileResult.AccessDenied
                else -> GameProfileResult.Failed(e.message)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GameProfileResult.Failed(e.message)
        }
    }

    /** Removes a game's per-app assignment via `app.clear`. Not an error if there was none. */
    suspend fun clearGameProfile(context: Context, packageName: String): GameProfileResult {
        if (!isInstalled(context) || !isClusterTuneAvailable(context)) return GameProfileResult.NotInstalled
        return try {
            ClusterTuneClient.clearAppAssignment(context, packageName)
            GameProfileResult.Applied
        } catch (e: ClusterTuneException) {
            when (e.code) {
                ClusterTuneApi.ErrorCode.ACCESS_PENDING -> GameProfileResult.AccessPending
                ClusterTuneApi.ErrorCode.ACCESS_DENIED -> GameProfileResult.AccessDenied
                else -> GameProfileResult.Failed(e.message)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GameProfileResult.Failed(e.message)
        }
    }

    /**
     * Registers a [android.database.ContentObserver] on the ClusterTune API
     * provider so the UI can re-read `state.get` when something changes
     * (profile applied elsewhere, app assignment fired, …) instead of
     * polling. Observing needs no approval. The caller must unregister the
     * returned observer when done. See [ClusterTuneClient.registerObserver].
     */
    fun registerObserver(
        context: Context,
        onChange: (String) -> Unit
    ): android.database.ContentObserver =
        ClusterTuneClient.registerObserver(context, onChange)

    private fun mapError(e: ClusterTuneException): DriveModeResult = when (e.code) {
        ClusterTuneApi.ErrorCode.ACCESS_PENDING -> DriveModeResult.AccessPending
        ClusterTuneApi.ErrorCode.ACCESS_DENIED -> DriveModeResult.AccessDenied
        ClusterTuneApi.ErrorCode.UNAVAILABLE -> DriveModeResult.Unavailable(e.message)
        else -> DriveModeResult.Failed(e.message)
    }
}
