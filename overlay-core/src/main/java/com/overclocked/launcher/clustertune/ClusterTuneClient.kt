package com.overclocked.launcher.clustertune

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.aure.clustertune.api.contract.ClusterTuneApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thin client for ClusterTune's documented public API v1
 * (see `research/clustertune.md` §2.1 and the contract port in
 * `com.aure.clustertune.api.contract.ClusterTuneApi`).
 *
 * Every call is a synchronous Binder call through
 * `ContentResolver.call()` on `content://com.aure.clustertune.api`, so all
 * public functions here are `suspend` and run on [Dispatchers.IO]. The first
 * call from this app can block up to 60 seconds while ClusterTune asks the
 * user "Allow <launcher> to control ClusterTune?" — never call these from
 * the main thread.
 *
 * Replies are JSON objects in the reply Bundle's `data` key. Unknown reply
 * fields are ignored and unknown error codes are treated as failures, per
 * the wiki's good-practice notes.
 */

/** A failed ClusterTune API call. [code] is one of [ClusterTuneApi.ErrorCode]. */
class ClusterTuneException(val code: String, message: String?) :
    Exception("$code${message?.let { ": $it" } ?: ""}")

/** One profile from `profile.list`. `maxCpuKhz` is the highest CPU max across its policies (null if unknown). */
data class ClusterTuneProfile(
    val id: String,
    val name: String,
    val source: String,
    val maxCpuKhz: Long?
)

/** Result of `profile.list`. */
data class ClusterTuneProfileList(
    val available: Boolean,
    val unavailableReason: String?,
    val executionMethod: String?,
    val profiles: List<ClusterTuneProfile>
)

/** One CPU policy from `device.get`. */
data class ClusterTuneCpuPolicy(
    val id: Int,
    val stockMaxKhz: Long?,
    val maxStepsKhz: List<Long>,
    val governors: List<String>
)

/** Result of `device.get`. */
data class ClusterTuneDevice(
    val available: Boolean,
    val unavailableReason: String?,
    val executionMethod: String?,
    val cpuPolicies: List<ClusterTuneCpuPolicy>,
    val hasGpu: Boolean
)

/** Result of `state.get` — what is actually applied right now. */
data class ClusterTuneState(
    /** The live profile, when the applied values match one; null for custom values or while Auto Tune is active. */
    val profileId: String?,
    val profileName: String?,
    val executionMethod: String?,
    /** Who applied the settings: `normal`, `app`, `combined`, `sleep`, `manual`, `stock`. */
    val effectiveSource: String?,
    val appDetectionConnected: Boolean?
)

/** One per-app assignment from `app.list` / `app.set`. */
data class ClusterTuneAppAssignment(
    val packageName: String,
    val label: String?,
    /** `profile`, `custom` or `auto_tune`. */
    val type: String,
    val profileId: String?,
    val profileName: String?,
    val autoTuneFps: Int?,
    val active: Boolean
)

object ClusterTuneClient {

    private const val TAG = "ClusterTuneClient"

    private val API_URI: Uri = Uri.parse(ClusterTuneApi.URI)

    /**
     * True when ClusterTune's API provider (`content://com.aure.clustertune.api`)
     * can be reached on this device. False when ClusterTune is not installed,
     * the provider is missing/disabled, or the OS hides it from us — never
     * throws. Call this before any [ContentResolver] call on the ClusterTune
     * authority so devices without ClusterTune never touch the provider at
     * all (touching a missing provider throws
     * `SecurityException: Failed to find provider com.aure.clustertune.api`
     * and crashes the app at startup).
     */
    fun isClusterTuneAvailable(context: Context): Boolean = try {
        context.packageManager.resolveContentProvider(ClusterTuneApi.AUTHORITY, 0) != null
    } catch (_: Exception) {
        false
    }

    /**
     * Raw provider call. Returns null when the provider does not exist
     * (ClusterTune not installed, or the `<queries>` declaration missing),
     * when the OS denies the call, or when the provider vanishes between
     * the availability check and the call. Passes `api_version=1` so a
     * future incompatible API fails clearly instead of misbehaving (see
     * the wiki's good-practice notes).
     */
    private fun callRaw(
        context: Context,
        method: String,
        arg: String?,
        extras: Bundle? = null
    ): Bundle? {
        // Never touch the provider on a device that doesn't have it.
        if (!isClusterTuneAvailable(context)) return null
        val requestExtras = Bundle().apply {
            putInt(ClusterTuneApi.Extra.API_VERSION, ClusterTuneApi.VERSION)
            extras?.let { putAll(it) }
        }
        return try {
            context.contentResolver.call(API_URI, method, arg, requestExtras)
        } catch (_: IllegalArgumentException) {
            // Provider not found: ClusterTune isn't installed, or the
            // manifest <queries> for its provider is missing.
            null
        } catch (_: SecurityException) {
            // Provider exists but the OS denied the call, or it vanished
            // between the availability check and the call.
            null
        }
    }

    /**
     * Calls one API method and returns its `data` JSON object.
     * @throws ClusterTuneException with the reply's error code
     *   (`access_denied`, `access_pending`, `profile_not_found`, …) on
     *   failure, or `operation_failed` when the provider cannot be reached
     *   (not installed, unreachable, or access denied).
     */
    suspend fun call(context: Context, method: String, arg: String? = null, extras: Bundle? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val reply = try {
                callRaw(context, method, arg, extras)
            } catch (e: SecurityException) {
                // Second layer (callRaw already guards this): the OS
                // denied the call — a hard failure the caller maps to
                // Unavailable.
                throw ClusterTuneException(
                    ClusterTuneApi.ErrorCode.OPERATION_FAILED,
                    "ClusterTune provider denied access: ${e.message}"
                )
            } ?: throw ClusterTuneException(
                ClusterTuneApi.ErrorCode.OPERATION_FAILED,
                "ClusterTune is not installed or its API provider is unreachable"
            )
            if (!reply.getBoolean(ClusterTuneApi.Result.OK, false)) {
                throw ClusterTuneException(
                    reply.getString(ClusterTuneApi.Result.CODE)?.takeIf { it.isNotEmpty() }
                        ?: ClusterTuneApi.ErrorCode.OPERATION_FAILED,
                    reply.getString(ClusterTuneApi.Result.MESSAGE)?.takeIf { it.isNotEmpty() }
                )
            }
            JSONObject(reply.getString(ClusterTuneApi.Result.DATA)?.takeIf { it.isNotEmpty() } ?: "{}")
        }

    // -- Parsing helpers (org.json; tolerant of missing/unknown fields) ------

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun JSONArray.toLongList(): List<Long> =
        (0 until length()).mapNotNull { optLong(it, Long.MIN_VALUE).takeIf { v -> v != Long.MIN_VALUE } }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }

    private fun parseProfiles(data: JSONObject): List<ClusterTuneProfile> {
        val arr = data.optJSONArray("profiles") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = p.optStringOrNull("id") ?: return@mapNotNull null
            val name = p.optStringOrNull("name") ?: id
            val cpu = p.optJSONArray("cpu")
            var maxKhz: Long? = null
            if (cpu != null) {
                for (j in 0 until cpu.length()) {
                    val policy = cpu.optJSONObject(j) ?: continue
                    if (!policy.isNull("max_khz")) {
                        val v = policy.optLong("max_khz")
                        if (maxKhz == null || v > maxKhz!!) maxKhz = v
                    }
                }
            }
            ClusterTuneProfile(id, name, p.optStringOrNull("source") ?: "", maxKhz)
        }
    }

    // -- API methods ----------------------------------------------------------

    /** `api.info`: API version and method list. Throws if access is not granted. */
    suspend fun apiInfo(context: Context): JSONObject =
        call(context, ClusterTuneApi.Method.API_INFO)

    /** `profile.list`: all profiles plus whether tuning works right now. */
    suspend fun listProfiles(context: Context): ClusterTuneProfileList {
        val data = call(context, ClusterTuneApi.Method.PROFILE_LIST)
        return ClusterTuneProfileList(
            available = data.optBoolean("available", false),
            unavailableReason = data.optStringOrNull("unavailable_reason"),
            executionMethod = data.optStringOrNull("execution_method"),
            profiles = parseProfiles(data)
        )
    }

    /**
     * `profile.apply`: applies a profile by ID (preferred — users can rename
     * profiles, so resolve names to IDs via [listProfiles] first) or by name.
     * Optionally pass the `revision` from `tuning.get` as [ifRevision] so a
     * concurrent change fails with `conflict` instead of clobbering.
     */
    suspend fun applyProfile(
        context: Context,
        profileIdOrName: String,
        ifRevision: String? = null
    ): JSONObject {
        val extras = ifRevision?.let {
            Bundle().apply { putString(ClusterTuneApi.Extra.IF_REVISION, it) }
        }
        return call(context, ClusterTuneApi.Method.PROFILE_APPLY, profileIdOrName, extras)
    }

    /** `state.get`: what is actually applied right now, and who applied it. */
    suspend fun getState(context: Context): ClusterTuneState {
        val data = call(context, ClusterTuneApi.Method.STATE_GET)
        val profile = data.optJSONObject("profile")
        val effective = data.optJSONObject("effective")
        val appDetection = data.optJSONObject("app_detection")
        return ClusterTuneState(
            profileId = profile?.optStringOrNull("id"),
            profileName = profile?.optStringOrNull("name"),
            executionMethod = data.optStringOrNull("execution_method"),
            effectiveSource = effective?.optStringOrNull("source"),
            appDetectionConnected = appDetection?.optBoolean("connected")
        )
    }

    /** `tuning.get`: the saved settings and their `revision` (for conditional writes). */
    suspend fun getTuning(context: Context): JSONObject =
        call(context, ClusterTuneApi.Method.TUNING_GET)

    /** `device.get`: CPU policies, frequency steps, governors, GPU support. */
    suspend fun getDevice(context: Context): ClusterTuneDevice {
        val data = call(context, ClusterTuneApi.Method.DEVICE_GET)
        val cpuArr = data.optJSONArray("cpu")
        val policies = mutableListOf<ClusterTuneCpuPolicy>()
        if (cpuArr != null) {
            for (i in 0 until cpuArr.length()) {
                val p = cpuArr.optJSONObject(i) ?: continue
                policies += ClusterTuneCpuPolicy(
                    id = p.optInt("id", -1),
                    stockMaxKhz = if (p.isNull("stock_max_khz")) null else p.optLong("stock_max_khz"),
                    maxStepsKhz = p.optJSONArray("max_khz")?.toLongList() ?: emptyList(),
                    governors = p.optJSONArray("governors")?.toStringList() ?: emptyList()
                )
            }
        }
        return ClusterTuneDevice(
            available = data.optBoolean("available", false),
            unavailableReason = data.optStringOrNull("unavailable_reason"),
            executionMethod = data.optStringOrNull("execution_method"),
            cpuPolicies = policies,
            hasGpu = !data.isNull("gpu")
        )
    }

    /** `app.list`: current per-app assignments. */
    suspend fun listAppAssignments(context: Context): List<ClusterTuneAppAssignment> {
        val data = call(context, ClusterTuneApi.Method.APP_LIST)
        val arr = data.optJSONArray("assignments") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val a = arr.optJSONObject(i) ?: return@mapNotNull null
            val pkg = a.optStringOrNull("package") ?: return@mapNotNull null
            val profile = a.optJSONObject("profile")
            val autoTune = a.optJSONObject("auto_tune")
            ClusterTuneAppAssignment(
                packageName = pkg,
                label = a.optStringOrNull("label"),
                type = a.optStringOrNull("type") ?: "",
                profileId = profile?.optStringOrNull("id"),
                profileName = profile?.optStringOrNull("name"),
                autoTuneFps = if (autoTune == null || autoTune.isNull("target_fps")) null
                    else autoTune.optInt("target_fps"),
                active = a.optBoolean("active", false)
            )
        }
    }

    /**
     * `app.set`: assign a profile (by ID or name) to a package, so
     * ClusterTune applies it whenever that app is visible and restores the
     * saved tuning when it exits. Replaces any existing assignment.
     */
    suspend fun setAppProfile(
        context: Context,
        packageName: String,
        profileIdOrName: String
    ): JSONObject = call(
        context,
        ClusterTuneApi.Method.APP_SET,
        "$packageName $profileIdOrName"
    )

    /**
     * `app.set` with an Auto Tune FPS target (`autotune=FPS`, 1–1000).
     * Requires Auto Tune enabled in ClusterTune's Settings, otherwise the
     * call fails with `unsupported`. Never exceed the display refresh rate.
     */
    suspend fun setAppAutoTune(context: Context, packageName: String, targetFps: Int): JSONObject =
        call(context, ClusterTuneApi.Method.APP_SET, "$packageName autotune=$targetFps")

    /**
     * `app.set` with custom short-form settings, e.g.
     * `cpu6.max=2.4GHz gpu.max=600`. Values snap to supported steps.
     * `stock` and `default` are rejected here — leave a setting out instead.
     */
    suspend fun setAppCustomSettings(
        context: Context,
        packageName: String,
        settings: String
    ): JSONObject = call(
        context,
        ClusterTuneApi.Method.APP_SET,
        "$packageName $settings"
    )

    /** `app.clear`: removes a package's assignment. Not an error if there was none. */
    suspend fun clearAppAssignment(context: Context, packageName: String): JSONObject =
        call(context, ClusterTuneApi.Method.APP_CLEAR, packageName)

    // -- Change notifications -------------------------------------------------

    /**
     * Registers a [ContentObserver] on `content://com.aure.clustertune.api`
     * (with `notifyForDescendants=true`). Notifications carry no data —
     * [onChange] receives the changed resource URI string (one of
     * [ClusterTuneApi.URI_STATE], [ClusterTuneApi.URI_TUNING],
     * [ClusterTuneApi.URI_PROFILE], [ClusterTuneApi.URI_APP]) and the caller
     * re-reads with the matching method. Observing needs no approval.
     * The caller must unregister the returned observer when done
     * (`contentResolver.unregisterContentObserver(observer)`).
     *
     * On a device without ClusterTune this returns the observer
     * UNREGISTERED (registering on a missing provider throws
     * `SecurityException: Failed to find provider ...` and used to crash
     * the launcher at startup). Unregistering an observer that was never
     * registered is a harmless no-op, so callers need no special case.
     */
    fun registerObserver(context: Context, onChange: (String) -> Unit): ContentObserver {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                uri?.toString()?.let(onChange)
            }
        }
        // No ClusterTune on this device: do not touch the provider.
        if (!isClusterTuneAvailable(context)) return observer
        try {
            context.contentResolver.registerContentObserver(API_URI, true, observer)
        } catch (_: SecurityException) {
            Log.w(TAG, "ClusterTune provider denied observer registration")
        } catch (_: IllegalArgumentException) {
            Log.w(TAG, "ClusterTune provider not found for observer registration")
        } catch (_: Exception) {
            Log.w(TAG, "Could not register ClusterTune observer")
        }
        return observer
    }
}
