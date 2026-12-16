package com.overclocked.launcher.controlcenter

import android.content.Context

/**
 * AYN joystick light ("Joystick light" panel on the Odin), behind one small abstraction.
 *
 * Confirmed from earlier Odin research and Rift's existing Stick lights tile:
 *  - Settings.System "joystick_light_enabled": comma list of 0/1 per stick, e.g. "1,1" / "0,0"
 *    (console-switcher writes "1,1" / "0,0"; the tile already reads "any 1" as on).
 *  - Settings.System "joystick_handle_light_enabled": "1,1,1,1" / "0,0,0,0" where present.
 *  - Settings.System "joystick_led_light_picker_color": the tile already reads it as a decimal color.
 *  - Settings.System "led_light_brightness_percent": brightness.
 *
 * Guessed (not confirmed on a device):
 *  - In "joystick_light_enabled" the first value is the LEFT stick and the second the RIGHT.
 *  - The color is stored as a 32-bit ARGB decimal (written as a signed Int string).
 *  - Brightness is a 0..1 fraction when the stored value has a decimal point or is at most 1,
 *    otherwise 0..100 (research notes disagree: thor.md says 0.0..1.0, sir.md says 0..100).
 *  - Saturation: no key found, so it is not offered.
 * Every write goes through [OdinControl.write] (whitelist, read-back check).
 */
object JoystickLight {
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
        /** 0xRRGGBB, null when unknown. */
        val color: Int?,
    )

    private fun parts(context: Context): List<String> =
        OdinControl.read(context, OdinControl.Key.JOYSTICK_LIGHT)?.split(",")?.map { it.trim() } ?: emptyList()

    fun read(context: Context): State {
        val p = parts(context)
        val l = p.getOrNull(0) == "1"
        val r = if (p.size >= 2) p[1] == "1" else l
        val target = when {
            l && !r -> Target.LEFT
            r && !l -> Target.RIGHT
            else -> Target.BOTH
        }
        val rawB = OdinControl.readRaw(context, OdinControl.KEY_LED_BRIGHTNESS)?.trim()
        val b = rawB?.toFloatOrNull()
        val bright = when {
            b == null -> 0.5f
            rawB.contains(".") || b <= 1f -> b.coerceIn(0f, 1f)
            else -> (b / 100f).coerceIn(0f, 1f)
        }
        val color = OdinControl.readRaw(context, OdinControl.KEY_LED_COLOR)?.trim()?.toLongOrNull()?.let { (it and 0xFFFFFFL).toInt() }
        return State(on = l || r, target = target, brightness = bright, color = color)
    }

    private fun enabledValue(target: Target, count: Int): String {
        val l = if (target != Target.RIGHT) "1" else "0"
        val r = if (target != Target.LEFT) "1" else "0"
        return (listOf(l, r) + List((count - 2).coerceAtLeast(0)) { "1" }).joinToString(",")
    }

    private fun offValue(count: Int) = List(count.coerceAtLeast(2)) { "0" }.joinToString(",")

    /** Turns the light on for [target] or off. Mirrors the tile's existing writes, including the handle light. */
    fun setPower(context: Context, on: Boolean, target: Target): Boolean {
        val count = parts(context).size
        val w = mutableListOf(OdinControl.Key.JOYSTICK_LIGHT to if (on) enabledValue(target, count) else offValue(count))
        if (OdinControl.read(context, OdinControl.Key.JOYSTICK_HANDLE_LIGHT) != null) {
            w += OdinControl.Key.JOYSTICK_HANDLE_LIGHT to if (on) "1,1,1,1" else "0,0,0,0"
        }
        return w.map { (k, v) -> OdinControl.write(context, k, v).ok }.all { it }
    }

    /** Picks which stick is lit; turns the light on if it was off. */
    fun setTarget(context: Context, target: Target): Boolean = setPower(context, true, target)

    fun setColor(context: Context, rgb: Int): Boolean {
        val argb = (0xFF000000L or (rgb.toLong() and 0xFFFFFFL)).toInt()
        return OdinControl.write(context, OdinControl.Key.LED_COLOR, argb.toString()).ok
    }

    /** [v] is 0..1; written in the format the device already stores. */
    fun setBrightness(context: Context, v: Float): Boolean {
        val f = v.coerceIn(0f, 1f)
        val raw = OdinControl.readRaw(context, OdinControl.KEY_LED_BRIGHTNESS)?.trim()
        val cur = raw?.toFloatOrNull()
        val fraction = raw == null || raw.contains(".") || (cur != null && cur <= 1f)
        val value = if (fraction) String.format(java.util.Locale.US, "%.2f", f) else Math.round(f * 100).coerceIn(0, 100).toString()
        return OdinControl.write(context, OdinControl.Key.LED_BRIGHTNESS, value).ok
    }
}
