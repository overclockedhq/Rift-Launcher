package com.overclocked.launcher.controlcenter

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log

/**
 * AYN joystick light ("Joystick light" panel on the Odin), behind one small abstraction.
 *
 * Device format, from Pulse's RgbController (keiretrogaming/pulse), which reads the Odin 3 with
 * `settings list system` ("Confirmed identical on both the Retroid Pocket 6 and the AYN Odin 3"):
 *  - Settings.System "joystick_light_enabled" = "1,1" / "0,0" (on/off per stick, left,right).
 *  - Settings.System "joystick_led_light_picker_color" = "#AARRGGBB,#AARRGGBB" (one ARGB hex color per stick).
 *  - Settings.System "led_light_brightness_percent" = float 0..1 (Odin default 0.08).
 *  - Settings.System "joystick_handle_light_enabled" = "1,1,1,1" / "0,0,0,0" where present (console-switcher).
 * #143 wrote the color as a signed decimal Int, which the vendor service cannot parse as a color.
 *
 * Every write goes through [OdinControl.write] (whitelist, read-back check) and is logged under
 * `adb logcat -s RiftJoystickLight`. Nothing here throws: failures are logged and reported as false.
 */
object JoystickLight {
    const val TAG = "RiftJoystickLight"
    private const val PREFS = "rift_joystick_light"
    private const val PREF_COLOR = "orig_color"
    private const val PREF_BRIGHT = "orig_brightness"

    enum class Target { BOTH, LEFT, RIGHT }

    data class Preset(val label: String, val rgb: Int)

    val presets = listOf(
        Preset("White", 0xFFFFFF),
        Preset("Yellow", 0xFFEB3B),
        Preset("Orange", 0xFF8C1A),
        Preset("Pink", 0xFF3FC4),
        Preset("Red", 0xFF2A2A),
        Preset("Blue", 0x2A6BFF),
        Preset("Green", 0x2ECC40),
    )

    data class State(
        val on: Boolean,
        val target: Target,
        /** 0..1 */
        val brightness: Float,
        /** 0xRRGGBB, null when unknown. Left stick when the device stores a pair. */
        val color: Int?,
        /** True when the color key exists and holds (or held) a format Rift can write back. */
        val colorSupported: Boolean,
        val brightnessSupported: Boolean,
        /** 0xRRGGBB for the right stick; same as [color] when the key is a single value. */
        val rightColor: Int? = color,
        val leftOn: Boolean = on,
        val rightOn: Boolean = on,
        /** 0..1, Rift-side when AYN has no separate key. */
        val saturation: Float = 1f,
        /** 0..1 HSV value, kept separate from [brightness]. */
        val vividness: Float = 1f,
        /** Base (pre sat/viv) left color shown in the picker. */
        val leftBase: Int? = color,
        val rightBase: Int? = rightColor,
        /**
         * Color-picker target (Both / Left / Right). Independent of which
         * sticks are lit: both sticks on used to make [read] report BOTH,
         * and the panel copied that after every color write.
         */
        val editTarget: Target = Target.BOTH,
    )

    /** Firmware effects stay hidden until device support is confirmed. */
    const val EFFECTS_ENABLED = false

    private val HEX_ONE = Regex("^#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val HEX_PAIR = Regex("^#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})(?:,#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8}))+$")
    /** A bare decimal, the format #143 wrote by mistake. */
    private val DECIMAL = Regex("^-?[0-9]{1,20}$")
    private val ENABLED = Regex("^[01](,[01]){0,3}$")

    private const val PREF_SAT = "saturation"
    private const val PREF_VIV = "vividness"
    private const val PREF_LEFT_BASE = "left_base"
    private const val PREF_RIGHT_BASE = "right_base"
    private const val PREF_EDIT_TARGET = "edit_target"

    /** Candidate AYN keys inspected for Saturation / Vividness. None are in the write whitelist. */
    private val SAT_VIV_CANDIDATES = listOf(
        "joystick_led_saturation",
        "joystick_light_saturation",
        "led_light_saturation",
        "led_saturation",
        "joystick_saturation",
        "joystick_led_vividness",
        "joystick_light_vividness",
        "led_light_vividness",
        "led_vividness",
        "joystick_vividness",
        "joystick_led_value",
        "led_light_value",
        "joystick_led_hsv",
    )

    private fun log(msg: String) = Log.i(TAG, msg)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun saturation(context: Context): Float =
        prefs(context).getFloat(PREF_SAT, 1f).coerceIn(0f, 1f)

    fun vividness(context: Context): Float =
        prefs(context).getFloat(PREF_VIV, 1f).coerceIn(0.05f, 1f)

    /** Apply Rift saturation and vividness (HSV S and V) to a base 0xRRGGBB. */
    fun applySatVivid(rgb: Int, sat: Float, viv: Float): Int {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val mx = maxOf(r, g, b)
        val mn = minOf(r, g, b)
        val d = mx - mn
        var h = 0f
        if (d != 0f) {
            h = when (mx) {
                r -> ((g - b) / d) % 6f
                g -> (b - r) / d + 2f
                else -> (r - g) / d + 4f
            } * 60f
            if (h < 0f) h += 360f
        }
        val s = (if (mx == 0f) 0f else d / mx) * sat.coerceIn(0f, 1f)
        val v = mx * viv.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (rp, gp, bp) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(n: Float) = ((n + m) * 255f).toInt().coerceIn(0, 255)
        return (ch(rp) shl 16) or (ch(gp) shl 8) or ch(bp)
    }

    /**
     * Logs every joystick / LED key Rift knows, plus Settings.System and Settings.Global
     * candidates for saturation and vividness. AYN stock stores color as a pair and
     * brightness as [OdinControl.KEY_LED_BRIGHTNESS]; no separate sat/viv keys have
     * been confirmed, so those sliders bake into the written color.
     */
    fun logAynKeys(context: Context) {
        fun sys(name: String) = runCatching { Settings.System.getString(context.contentResolver, name) }.getOrNull()
        fun glob(name: String) = runCatching { Settings.Global.getString(context.contentResolver, name) }.getOrNull()
        log(
            "AYN keys: enabled=${sys("joystick_light_enabled")} handle=${sys("joystick_handle_light_enabled")} " +
                "color=${sys(OdinControl.KEY_LED_COLOR)} brightness=${sys(OdinControl.KEY_LED_BRIGHTNESS)}",
        )
        for (name in SAT_VIV_CANDIDATES) {
            log("AYN inspect System.$name=${sys(name)} Global.$name=${glob(name)}")
        }
        val satFound = SAT_VIV_CANDIDATES.any { sys(it) != null || glob(it) != null }
        if (!satFound) {
            log("AYN has no separate saturation/vividness keys; applying S and V to the written #AARRGGBB pair")
        }
    }

    private fun raw(context: Context, key: OdinControl.Key): String? =
        runCatching { OdinControl.read(context, key)?.trim() }.getOrNull()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun parts(context: Context): List<String> =
        raw(context, OdinControl.Key.JOYSTICK_LIGHT)?.split(",")?.map { it.trim() } ?: emptyList()

    private fun hexRgb(h: String): Int? = h.removePrefix("#").takeLast(6).toIntOrNull(16)

    fun read(context: Context): State = runCatching {
        val p = parts(context)
        val l = p.getOrNull(0) == "1"
        val r = if (p.size >= 2) p[1] == "1" else l
        val target = when {
            l && !r -> Target.LEFT
            r && !l -> Target.RIGHT
            else -> Target.BOTH
        }
        val rawB = raw(context, OdinControl.Key.LED_BRIGHTNESS)
        val b = rawB?.toFloatOrNull()
        val bright = when {
            b == null || !b.isFinite() -> 0.5f
            rawB!!.contains(".") || b <= 1f -> b.coerceIn(0f, 1f)
            else -> (b / 100f).coerceIn(0f, 1f)
        }
        val rawC = raw(context, OdinControl.Key.LED_COLOR)
        val pair = rawC?.split(",")?.map { it.trim() }.orEmpty()
        val color = when {
            rawC == null -> null
            HEX_ONE.matches(rawC) || HEX_PAIR.matches(rawC) -> hexRgb(pair[0])
            DECIMAL.matches(rawC) -> rawC.toLongOrNull()?.let { (it and 0xFFFFFFL).toInt() }
            else -> null
        }
        val right = when {
            rawC == null -> null
            HEX_PAIR.matches(rawC) -> hexRgb(pair.getOrElse(1) { pair[0] })
            else -> color
        }
        val colorOk = rawC != null && (HEX_ONE.matches(rawC) || HEX_PAIR.matches(rawC) || DECIMAL.matches(rawC))
        val store = prefs(context)
        val sat = store.getFloat(PREF_SAT, 1f).coerceIn(0f, 1f)
        val viv = store.getFloat(PREF_VIV, 1f).coerceIn(0.05f, 1f)
        val leftBase = store.getInt(PREF_LEFT_BASE, color ?: 0xFFFFFF)
        val rightBase = store.getInt(PREF_RIGHT_BASE, right ?: leftBase)
        val editTarget = Target.entries.firstOrNull { it.name == store.getString(PREF_EDIT_TARGET, null) }
            ?: Target.BOTH
        State(
            on = l || r, target = target, brightness = bright, color = color,
            colorSupported = colorOk, brightnessSupported = b != null,
            rightColor = right, leftOn = l, rightOn = r,
            saturation = sat, vividness = viv, leftBase = leftBase, rightBase = rightBase,
            editTarget = editTarget,
        )
    }.getOrElse {
        Log.w(TAG, "read failed: ${it.javaClass.simpleName}")
        State(on = false, target = Target.BOTH, brightness = 0.5f, color = null, colorSupported = false, brightnessSupported = false)
    }

    private fun write(context: Context, key: OdinControl.Key, value: String): Boolean = runCatching {
        val before = raw(context, key)
        val res = OdinControl.write(context, key, value)
        val after = raw(context, key)
        log("write ${key.setting}: before=$before want=$value after=$after ok=${res.ok} path=${res.path} needsWritePermission=${res.needsWritePermission}")
        res.ok
    }.getOrElse {
        Log.w(TAG, "write ${key.setting}=$value threw ${it.javaClass.simpleName}")
        false
    }

    private fun enabledValue(target: Target, count: Int): String {
        val l = if (target != Target.RIGHT) "1" else "0"
        val r = if (target != Target.LEFT) "1" else "0"
        return (listOf(l, r) + List((count - 2).coerceAtLeast(0)) { "1" }).joinToString(",")
    }

    private fun offValue(count: Int) = List(count.coerceAtLeast(2)) { "0" }.joinToString(",")

    /**
     * Turns the light on for [target] or off. Same writes as the pre-#143 "Stick lights" tile for BOTH:
     * "1,1" / "0,0" plus the handle light when that key exists.
     */
    fun setPower(context: Context, on: Boolean, target: Target): Boolean = runCatching {
        log("power on=$on target=$target")
        val count = parts(context).size
        val v = if (!on) offValue(count) else if (target == Target.BOTH) (if (count > 2) enabledValue(target, count) else "1,1") else enabledValue(target, count)
        var ok = write(context, OdinControl.Key.JOYSTICK_LIGHT, v)
        if (raw(context, OdinControl.Key.JOYSTICK_HANDLE_LIGHT) != null) {
            val h = write(context, OdinControl.Key.JOYSTICK_HANDLE_LIGHT, if (on) "1,1,1,1" else "0,0,0,0")
            ok = ok && h
        }
        ok
    }.getOrElse { Log.w(TAG, "power threw ${it.javaClass.simpleName}"); false }

    /** Picks which stick is lit; turns the light on if it was off. */
    fun setTarget(context: Context, target: Target): Boolean = setPower(context, true, target)

    fun editTarget(context: Context): Target =
        Target.entries.firstOrNull { it.name == prefs(context).getString(PREF_EDIT_TARGET, null) }
            ?: Target.BOTH

    /** Remembers the Both / Left / Right color-picker choice across panel reopen. */
    fun setEditTarget(context: Context, target: Target) {
        prefs(context).edit().putString(PREF_EDIT_TARGET, target.name).apply()
    }

    /**
     * After a color write, keep the picker on [picked] even when both sticks
     * stay lit (device power then reads as BOTH).
     */
    fun lockedEditTarget(picked: Target, devicePowerTarget: Target): Target = picked

    private fun rememberOriginal(context: Context, pref: String, value: String?) {
        if (value == null) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.contains(pref)) p.edit().putString(pref, value).apply()
    }

    private fun hex(rgb: Int) = "#ff%02x%02x%02x".format((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)

    /** Writes the preset in the device's "#AARRGGBB,#AARRGGBB" format, keeping the stored shape (pair or single). */
    fun setColor(context: Context, rgb: Int): Boolean = setStickColors(context, rgb, rgb, Target.BOTH)

    /**
     * Writes per-stick colors. [left] and [right] are base 0xRRGGBB; saturation and
     * vividness are applied before the device write. [target] BOTH writes both halves,
     * LEFT / RIGHT rewrite only that half and keep the other stored color.
     */
    fun setStickColors(context: Context, left: Int, right: Int, target: Target = Target.BOTH): Boolean = runCatching {
        val cur = raw(context, OdinControl.Key.LED_COLOR)
        log("color target=$target left=%06x right=%06x current=$cur".format(left and 0xFFFFFF, right and 0xFFFFFF))
        if (cur == null) { log("color key missing; not writing"); return false }
        if (HEX_PAIR.matches(cur) || DECIMAL.matches(cur)) rememberOriginal(context, PREF_COLOR, if (DECIMAL.matches(cur)) null else cur)
        val sat = saturation(context)
        val viv = vividness(context)
        val liveLeft = when (target) {
            Target.RIGHT -> prefs(context).getInt(PREF_LEFT_BASE, left)
            else -> left
        }
        val liveRight = when (target) {
            Target.LEFT -> prefs(context).getInt(PREF_RIGHT_BASE, right)
            else -> right
        }
        prefs(context).edit()
            .putInt(PREF_LEFT_BASE, liveLeft and 0xFFFFFF)
            .putInt(PREF_RIGHT_BASE, liveRight and 0xFFFFFF)
            .putString(PREF_EDIT_TARGET, target.name)
            .apply()
        val hL = hex(applySatVivid(liveLeft, sat, viv))
        val hR = hex(applySatVivid(liveRight, sat, viv))
        val value = when {
            HEX_ONE.matches(cur) -> if (target == Target.RIGHT) hR else hL
            HEX_PAIR.matches(cur) -> {
                val n = cur.split(",").size
                val parts = MutableList(n) { i -> if (i == 0) hL else hR }
                parts.joinToString(",")
            }
            DECIMAL.matches(cur) -> "$hL,$hR" // #143 left a decimal; replace it with the device format
            else -> { log("color key has an unknown format; not writing"); return false }
        }
        write(context, OdinControl.Key.LED_COLOR, value)
    }.getOrElse { Log.w(TAG, "color threw ${it.javaClass.simpleName}"); false }

    fun setSaturation(context: Context, v: Float): Boolean {
        prefs(context).edit().putFloat(PREF_SAT, v.coerceIn(0f, 1f)).apply()
        log("saturation v=${v.coerceIn(0f, 1f)} (no AYN key; baked into color)")
        val st = read(context)
        return setStickColors(context, st.leftBase ?: 0xFFFFFF, st.rightBase ?: 0xFFFFFF, st.editTarget)
    }

    fun setVividness(context: Context, v: Float): Boolean {
        prefs(context).edit().putFloat(PREF_VIV, v.coerceIn(0.05f, 1f)).apply()
        log("vividness v=${v.coerceIn(0.05f, 1f)} (no AYN key; baked into color)")
        val st = read(context)
        return setStickColors(context, st.leftBase ?: 0xFFFFFF, st.rightBase ?: 0xFFFFFF, st.editTarget)
    }

    /** [v] is 0..1; written in the format the device already stores (float 0..1 on the Odin 3). */
    fun setBrightness(context: Context, v: Float): Boolean = runCatching {
        val f = v.coerceIn(0f, 1f)
        val cur = raw(context, OdinControl.Key.LED_BRIGHTNESS)
        log("brightness v=$f current=$cur")
        val n = cur?.toFloatOrNull()
        if (cur == null || n == null) { log("brightness key missing or not numeric; not writing"); return false }
        rememberOriginal(context, PREF_BRIGHT, cur)
        val fraction = cur.contains(".") || n <= 1f
        val value = if (fraction) String.format(java.util.Locale.US, "%.2f", f) else Math.round(f * 100).coerceIn(0, 100).toString()
        write(context, OdinControl.Key.LED_BRIGHTNESS, value)
    }.getOrElse { Log.w(TAG, "brightness threw ${it.javaClass.simpleName}"); false }

    /**
     * Self-repair, run once per process start on a background thread. Only touches values Rift itself
     * could have written in the wrong format:
     *  - color stored as a bare decimal (written by #143): restore the saved original hex value, else white "#ffffffff,#ffffffff".
     *  - brightness outside 0..1 for a fraction (or outside 0..100): restore the saved original, else "1.0".
     *  - joystick_light_enabled / joystick_handle_light_enabled not a 0/1 list: reset to "1,1" / "1,1,1,1".
     * Valid values are never changed.
     */
    fun repair(context: Context) {
        runCatching {
            if (!OdinControl.isAyn(context)) return
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val c = raw(context, OdinControl.Key.LED_COLOR)
            if (c != null && DECIMAL.matches(c)) {
                val saved = p.getString(PREF_COLOR, null)?.takeIf { HEX_ONE.matches(it) || HEX_PAIR.matches(it) }
                val fix = saved ?: "#ffffffff,#ffffffff"
                log("repair color: $c is a decimal, restoring $fix (saved=${saved != null})")
                write(context, OdinControl.Key.LED_COLOR, fix)
            }
            val b = raw(context, OdinControl.Key.LED_BRIGHTNESS)
            if (b != null) {
                val n = b.toFloatOrNull()
                val bad = n == null || !n.isFinite() || n < 0f || n > 100f
                if (bad) {
                    val fix = p.getString(PREF_BRIGHT, null)?.takeIf { it.toFloatOrNull() != null } ?: "1.0"
                    log("repair brightness: $b invalid, restoring $fix")
                    write(context, OdinControl.Key.LED_BRIGHTNESS, fix)
                }
            }
            for ((key, def) in listOf(OdinControl.Key.JOYSTICK_LIGHT to "1,1", OdinControl.Key.JOYSTICK_HANDLE_LIGHT to "1,1,1,1")) {
                val e = raw(context, key)
                if (e != null && !ENABLED.matches(e.replace(" ", ""))) {
                    log("repair ${key.setting}: $e invalid, restoring $def")
                    write(context, key, def)
                }
            }
            logAynKeys(context)
        }.onFailure { Log.w(TAG, "repair threw ${it.javaClass.simpleName}") }
    }

    /**
     * Opens AYN's own settings (com.odin.settings on the Odin 3, per Pulse), falling back to system Settings.
     * Guarded: a missing or unexported activity never crashes Rift. Returns true if something opened.
     */
    fun openAynSettings(context: Context): Boolean {
        for (pkg in listOf("com.odin.settings", "com.android.settings")) {
            val i = runCatching { context.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            val ok = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
                .onFailure { Log.w(TAG, "open $pkg failed: ${it.javaClass.simpleName}") }.getOrDefault(false)
            log("open settings $pkg ok=$ok")
            if (ok) return true
        }
        return false
    }
}
