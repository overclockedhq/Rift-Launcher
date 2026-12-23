package com.overclocked.launcher.controlcenter

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.provider.Settings
import android.util.Log

/**
 * AYN (Odin 3) device settings, written with a strict whitelist.
 *
 * Write order for every key:
 *  1. Settings.System via WRITE_SETTINGS ("Modify system settings"). Android
 *     may refuse non-public keys for third-party apps; that throws and we fall
 *     through.
 *  2. AYN's root PServerBinder, with ONE fixed command shape
 *     `settings put system <whitelisted key> <validated value>` — the key comes
 *     from [Key], the value must match the key's regex, so no caller-supplied
 *     string ever reaches the shell.
 * After every write the value is read back; [Result.ok] is only true when the
 * read-back matches.
 */
object OdinControl {
    private const val TAG = "OdinControl"
    const val ACTION_UPDATE_FAN_UI = "settings.notify.update.fan.ui.action"

    enum class Kind(val pattern: Regex) {
        INT(Regex("^[0-9]{1,3}$")),
        RATE(Regex("^[0-9]{2,3}\\.[0-9]{1,5}$")),
        LED(Regex("^[01](,[01]){1,3}$")),
        /** Joystick light brightness: "0.50" (fraction) or "50" (percent), depending on firmware. */
        BRIGHT(Regex("^(0(\\.[0-9]{1,3})?|1(\\.[0]{1,3})?|[0-9]{1,3})$")),
        /** Joystick light color: device format "#ffRRGGBB,#ffRRGGBB" (or a single "#ffRRGGBB"). */
        COLOR(Regex("^#ff[0-9a-f]{6}(,#ff[0-9a-f]{6}){0,3}$")),
    }

    enum class Key(val setting: String, val kind: Kind) {
        FAN_MODE("fan_mode", Kind.INT),
        PERF_MODE("performance_mode", Kind.INT),
        CHARGE_SEPARATION("is_charging_separation", Kind.INT),
        JOYSTICK_LIGHT("joystick_light_enabled", Kind.LED),
        JOYSTICK_HANDLE_LIGHT("joystick_handle_light_enabled", Kind.LED),
        ABXY_LAYOUT("temp_abxy_layout_mode", Kind.INT),
        FLIP_BUTTON_LAYOUT("flip_button_layout", Kind.INT),
        NO_CREATE_GAMEPAD("no_create_gamepad_button_layout", Kind.INT),
        TRIGGER_MODE("trigger_input_mode", Kind.INT),
        MIN_REFRESH("min_refresh_rate", Kind.RATE),
        PEAK_REFRESH("peak_refresh_rate", Kind.RATE),
        /** v0.4.0 (31): AYN's stock side bar ("Floating Icon" in the quick panel), 1 on, 0 off. */
        FLOATING_ICON("is_show_floatingIcon", Kind.INT),
        /** Joystick light color and brightness (read by the Stick lights tile before; written by the Joystick light panel). */
        LED_COLOR("joystick_led_light_picker_color", Kind.COLOR),
        LED_BRIGHTNESS("led_light_brightness_percent", Kind.BRIGHT),
    }

    enum class Path { SETTINGS, PSERVER, NONE }

    data class Result(val ok: Boolean, val path: Path, val needsWritePermission: Boolean = false)

    /** Read-only keys (never written). */
    const val KEY_LED_COLOR = "joystick_led_light_picker_color"
    const val KEY_LED_BRIGHTNESS = "led_light_brightness_percent"

    fun pserver(): IBinder? = runCatching {
        val sm = Class.forName("android.os.ServiceManager")
        sm.getDeclaredMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder?
    }.getOrNull()

    /** AYN-only tiles show only here: AYN build, or AYN's PServer present, or AYN keys present. */
    fun isAyn(context: Context): Boolean {
        val m = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL).lowercase()
        if ("ayn" in m || "odin" in m) return true
        if (pserver() != null) return true
        return read(context, Key.FAN_MODE) != null && read(context, Key.PERF_MODE) != null
    }

    fun read(context: Context, key: Key): String? =
        runCatching { Settings.System.getString(context.contentResolver, key.setting) }.getOrNull()

    fun readInt(context: Context, key: Key): Int? = read(context, key)?.trim()?.toFloatOrNull()?.toInt()

    fun readRaw(context: Context, name: String): String? =
        runCatching { Settings.System.getString(context.contentResolver, name) }.getOrNull()

    private fun matches(context: Context, key: Key, value: String): Boolean {
        val now = read(context, key)?.trim() ?: return false
        return when (key.kind) {
            Kind.RATE -> {
                val a = now.toFloatOrNull(); val b = value.toFloatOrNull()
                a != null && b != null && kotlin.math.abs(a - b) < 0.5f
            }
            Kind.INT -> now.toFloatOrNull()?.toInt() == value.toInt()
            Kind.LED -> now.replace(" ", "") == value
            Kind.BRIGHT -> {
                val a = now.toFloatOrNull(); val b = value.toFloatOrNull()
                a != null && b != null && kotlin.math.abs(a - b) < 0.011f
            }
            Kind.COLOR -> now.replace(" ", "").lowercase() == value.lowercase()
        }
    }

    /** Blocking; call off the main thread. */
    fun write(context: Context, key: Key, value: String): Result {
        require(key.kind.pattern.matches(value)) { "rejected value for ${key.setting}" }
        val canWrite = Settings.System.canWrite(context)
        if (canWrite) {
            val wrote = runCatching { Settings.System.putString(context.contentResolver, key.setting, value) }
                .onFailure { Log.i(TAG, "Settings.System refused ${key.setting}: ${it.javaClass.simpleName}") }
                .getOrDefault(false)
            if (wrote && matches(context, key, value)) return Result(true, Path.SETTINGS)
        }
        // The color starts with '#', which a shell treats as a comment, so it is single-quoted.
        val shellValue = if (key.kind == Kind.COLOR) "'$value'" else value
        if (pserverExec("settings put system ${key.setting} $shellValue")) {
            Thread.sleep(60)
            if (matches(context, key, value)) return Result(true, Path.PSERVER)
        }
        return Result(false, Path.NONE, needsWritePermission = !canWrite)
    }

    fun writeInt(context: Context, key: Key, value: Int) = write(context, key, value.toString())

    fun notifyFanUi(context: Context) {
        runCatching { context.sendBroadcast(Intent(ACTION_UPDATE_FAN_UI)) }
        pserverExec("am broadcast -a $ACTION_UPDATE_FAN_UI")
    }

    /**
     * Fixed command shapes only: every string passed here is built in this file
     * from [Key] names, validated values, or constants. Returns false when the
     * binder is missing, refuses the app (SELinux), or rejects the call.
     */
    private val allowed = listOf(
        Regex("^settings put system [a-zA-Z_]+ -?[0-9.,]+$"),
        Regex("^settings put system joystick_led_light_picker_color '#ff[0-9a-f]{6}(,#ff[0-9a-f]{6}){0,3}'$"),
        Regex("^am broadcast -a settings\\.notify\\.update\\.fan\\.ui\\.action$"),
        Regex("^cat /proc/stat$"),
        Regex("^cat /proc/meminfo$"),
        Regex("^cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage$"),
        // Real foreground FPS: SurfaceFlinger per-layer frame timestamps.
        // The layer name is validated against the parsed layer list and
        // SfFrameStats.isSafeLayerName before it reaches this shape.
        Regex("^dumpsys SurfaceFlinger --latency$"),
        Regex("^dumpsys SurfaceFlinger --latency \"[A-Za-z0-9 ._/#\\[\\]-]{1,220}\"$"),
        Regex("^dumpsys window windows$"),
    )

    /**
     * Multi-line read shapes (0.5.6): PServer's capture returns only
     * the FIRST line of a command's output, so every multi-line dump
     * Rift read through [pserverRead] collapsed to its first line —
     * the SurfaceFlinger latency dump became just the refresh-period
     * line and FPS parsed to null in every emulator. [pserverReadLines]
     * appends a fixed `tr` join (newline -> 0x1E record separator) so
     * the whole dump arrives as one line, then splits it back. The
     * whitelist below is the exact joined shape of each base command;
     * the layer charset is synced character-for-character with
     * SfFrameStats.isSafeLayerName (BLAST names carry ()@:+~,).
     */
    private val allowedLines = listOf(
        Regex("""^dumpsys SurfaceFlinger --list \| tr '\\n' '\\036'$"""),
        Regex("""^dumpsys SurfaceFlinger --latency \| tr '\\n' '\\036'$"""),
        Regex("""^dumpsys SurfaceFlinger --latency "[A-Za-z0-9 ._/#\[\]\-()@:+~,]{1,220}" \| tr '\\n' '\\036'$"""),
        Regex("""^dumpsys window windows \| tr '\\n' '\\036'$"""),
        // Focus fallback when `dumpsys window windows` has no focus line.
        Regex("""^dumpsys window displays \| tr '\\n' '\\036'$"""),
        Regex("""^cat /proc/meminfo \| tr '\\n' '\\036'$"""),
    )

    @Synchronized
    fun pserverExec(cmd: String, wantOutput: Boolean = false): Boolean = pserverCall(cmd, wantOutput) != null

    @Synchronized
    fun pserverRead(cmd: String): String? = pserverCall(cmd, true)?.takeIf { it.isNotBlank() }

    /**
     * Multi-line variant of [pserverRead] (0.5.6): [cmd] is one of
     * the whitelisted base commands in [allowedLines]; the fixed
     * `tr` join is appended here, never by the caller, and the
     * single-line reply is split back into lines. Returns the full
     * dump text, or null when PServer is unavailable/refuses.
     */
    @Synchronized
    fun pserverReadLines(cmd: String): String? {
        val joined = cmd + " | tr '\\n' '\\036'"
        val raw = pserverCall(joined, true, lines = true) ?: return null
        return raw.split('\u001E').joinToString("\n").takeIf { it.isNotBlank() }
    }

    private fun pserverCall(cmd: String, wantOutput: Boolean, lines: Boolean = false): String? {
        val shapes = if (lines) allowedLines else allowed
        if (shapes.none { it.matches(cmd) }) { Log.w(TAG, "blocked non-whitelisted command"); return null }
        val b = pserver() ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            // Protocol as used by OdinHub's ShellExecutor: String[]{cmd, "1"=capture | "0"}, code 0.
            data.writeStringArray(arrayOf(cmd, if (wantOutput) "1" else "0"))
            if (!b.transact(0, data, reply, 0)) return null
            runCatching { reply.createByteArray()?.toString(Charsets.UTF_8) }.getOrNull() ?: ""
        } catch (t: Throwable) {
            Log.i(TAG, "PServer refused: ${t.javaClass.simpleName}")
            null
        } finally {
            data.recycle(); reply.recycle()
        }
    }
}
