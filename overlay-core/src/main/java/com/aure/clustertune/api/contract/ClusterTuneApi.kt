package com.aure.clustertune.api.contract

/**
 * Public contract of ClusterTune's external API, version [VERSION].
 *
 * Faithful Kotlin port of `ClusterTuneApi.java` from the ClusterTune repo's
 * `api-contract` module
 * (https://github.com/AurelioB/ClusterTune/blob/main/api-contract/src/main/java/com/aure/clustertune/api/contract/ClusterTuneApi.java),
 * fetched 2026-11-30. The Java file is dependency-free and meant to be copied
 * by client developers; this port keeps the same package, names, and values so
 * it stays traceable to upstream. Names and values never change within an API
 * version. Methods, arguments and replies are documented in the project wiki
 * (https://github.com/AurelioB/ClusterTune/wiki).
 *
 * Methods are named `resource.verb` ([Method]); a bare [Resource] name is
 * accepted for that resource's read method, for example `profile` for
 * `profile.list`. The `clustertune` command line uses the same names with a
 * space: `clustertune profile apply medium`.
 *
 * Entry points:
 * - Apps: `ContentResolver.call(Uri.parse(URI), method, arg, extras)` with a
 *   [Method], optional [Extra] values, and a reply `Bundle` keyed by [Result].
 *   No permission is declared: the first call from an app asks the user to
 *   allow it (like root managers do); the decision is remembered and can be
 *   changed in ClusterTune's Settings. Call from a worker thread: the first
 *   call can wait for the user.
 * - ADB shell: the `clustertune` command line, `content call`, or [Shell].
 * - Automation apps (Tasker, MacroDroid, Automate): ClusterTune's action
 *   plugin, configured in the automation app.
 */
object ClusterTuneApi {

    const val VERSION: Int = 1
    const val PACKAGE: String = "com.aure.clustertune"
    const val AUTHORITY: String = "com.aure.clustertune.api"
    const val URI: String = "content://$AUTHORITY"

    /** CPU frequencies are integer kHz; GPU frequencies are integer Hz. */
    const val CPU_FREQUENCY_UNIT: String = "kHz"
    const val GPU_FREQUENCY_UNIT: String = "Hz"

    /** The things the API acts on; also the bare method names accepted for each resource's read method. */
    object Resource {
        /** What is applied right now and why (read only). */
        const val STATE: String = "state"

        /** The saved CPU/GPU settings ClusterTune applies and restores. */
        const val TUNING: String = "tuning"
        const val PROFILE: String = "profile"

        /** Per-app assignments. */
        const val APP: String = "app"

        /** Hardware capabilities: CPU policies, frequency steps, governors, GPU. */
        const val DEVICE: String = "device"
        const val API: String = "api"
    }

    /** Paths under [URI] for [android.database.ContentObserver]s, one per changing resource; notifications carry no data. */
    const val PATH_STATE: String = Resource.STATE
    const val PATH_TUNING: String = Resource.TUNING
    const val PATH_PROFILE: String = Resource.PROFILE
    const val PATH_APP: String = Resource.APP
    const val URI_STATE: String = "$URI/$PATH_STATE"
    const val URI_TUNING: String = "$URI/$PATH_TUNING"
    const val URI_PROFILE: String = "$URI/$PATH_PROFILE"
    const val URI_APP: String = "$URI/$PATH_APP"

    /** Provider `call` method names, `resource.verb`. */
    object Method {
        /** API version, methods, units, extras and notification URIs. Shortcut: `api`. */
        const val API_INFO: String = "api.info"

        /** Live limits and governors, the effective owner, Auto Tune and app detection. Shortcut: `state`. */
        const val STATE_GET: String = "state.get"

        /** The saved settings and their `revision`. Shortcut: `tuning`. */
        const val TUNING_GET: String = "tuning.get"

        /** `arg`: settings such as `cpu6.max=2.4GHz gpu.max=600` (MHz by default, snapped to supported steps) or a JSON settings object; changes part of the saved settings and applies them. */
        const val TUNING_SET: String = "tuning.set"

        /** Shortcut: `profile`. */
        const val PROFILE_LIST: String = "profile.list"

        /** `arg`: a profile ID, its name, or a unique start of a word in its name. Saves and applies it. */
        const val PROFILE_APPLY: String = "profile.apply"

        /** Shortcut: `app`. */
        const val APP_LIST: String = "app.list"

        /** `arg`: `PACKAGE PROFILE`, `PACKAGE SETTINGS...`, `PACKAGE autotune=FPS` or a JSON assignment object. */
        const val APP_SET: String = "app.set"

        /** `arg`: a package name. */
        const val APP_CLEAR: String = "app.clear"

        /** Policies, frequency steps, governors and GPU. Shortcut: `device`. */
        const val DEVICE_GET: String = "device.get"
    }

    /** Optional request extras for provider calls. */
    object Extra {
        /** Integer; only [VERSION] is accepted. */
        const val API_VERSION: String = "api_version"

        /** String; the `revision` from `tuning.get`. Only for `profile.apply` and `tuning.set`. */
        const val IF_REVISION: String = "if_revision"
    }

    /** Keys of every provider reply `Bundle`. */
    object Result {
        const val API_VERSION: String = "api_version"
        const val OK: String = "ok"
        const val CODE: String = "code"
        const val MESSAGE: String = "message"

        /** A JSON object as a String. */
        const val DATA: String = "data"
    }

    /** Values of [Result.CODE]. Clients should treat unknown codes as failures. */
    object ErrorCode {
        const val OK: String = "ok"
        const val UNKNOWN_METHOD: String = "unknown_method"
        const val INVALID_ARGUMENT: String = "invalid_argument"
        const val UNSUPPORTED_VERSION: String = "unsupported_version"
        const val PROFILE_NOT_FOUND: String = "profile_not_found"

        /** A profile name matched more than one profile; `data.matches` lists them. Use the ID or a longer name. */
        const val AMBIGUOUS_PROFILE: String = "ambiguous_profile"
        const val UNSUPPORTED: String = "unsupported"
        const val UNAVAILABLE: String = "unavailable"
        const val CONFLICT: String = "conflict"
        const val APPLY_FAILED: String = "apply_failed"
        const val SUPERSEDED: String = "superseded"
        const val PERSISTENCE_FAILED: String = "persistence_failed"
        const val OPERATION_FAILED: String = "operation_failed"
        const val RESPONSE_TOO_LARGE: String = "response_too_large"

        /** The user denied this app. Change it in ClusterTune's Settings, under App access. */
        const val ACCESS_DENIED: String = "access_denied"

        /** The user has not answered the access request yet (or dismissed it). Ask again after they approve. */
        const val ACCESS_PENDING: String = "access_pending"
    }

    /** ADB-only broadcast entry point; senders must hold android.permission.DUMP (ADB shell, root). */
    object Shell {
        const val RECEIVER: String = "$PACKAGE/.api.ShellApiReceiver"
        const val EXTRA_METHOD: String = "method"
        const val EXTRA_ARG: String = "arg"
    }
}
