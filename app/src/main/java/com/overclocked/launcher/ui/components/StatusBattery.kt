package com.overclocked.launcher.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.data.StatusBarChrome
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlin.math.abs

/** Status bar battery fill: green from 70%, yellow from 30%, red below that. */
/** Status bar battery fill: green from 70%, yellow from 30%, red below that. Values from 9394a2d. */
internal val BatteryLevelGreen = Color(0xFF57C785)
internal val BatteryLevelYellow = Color(0xFFF2C14E)
internal val BatteryLevelRed = Color(0xFFEF5A5A)
internal val BatteryTrack = Color(0xFF2A2932)
internal val BatteryNubIdle = Color(0xFF5C5A66)
internal val BatteryInsideInk = Color(0xFFFFFFFF)

internal const val BATTERY_SLOW_CHARGE_LOOP_MS = 3_000
internal const val BATTERY_FAST_CHARGE_LOOP_MS = 1_500

/** Live charge state used by the status bar battery glyph. */
internal data class BatteryChargeState(
    /** True only while the battery is actively taking charge, not when full or paused. */
    val charging: Boolean,
    val fast: Boolean,
)

internal fun batteryLevelColor(percent: Int): Color = when {
    percent >= 70 -> BatteryLevelGreen
    percent >= 30 -> BatteryLevelYellow
    else -> BatteryLevelRed
}

internal fun batteryWidgetColor(percent: Int, charging: Boolean): Color =
    if (charging) Color(0xFF5FD08A) else batteryLevelColor(percent)

/**
 * Fast vs slow charging from the sticky battery intent plus BatteryManager.
 *
 * Android has no public fast-charging boolean. SettingsLib classifies
 * speed from the charger extras max_charging_current (uA) and
 * max_charging_voltage (uV) on ACTION_BATTERY_CHANGED. Those keys are
 * hidden SDK constants, so they are read by name. USB PD / QC at 9 V
 * or advertised power of 15 W or more counts as fast. If those extras
 * are missing, live watts from CURRENT_NOW times EXTRA_VOLTAGE are
 * used. Anything still unknown falls back to slow charging.
 */
internal fun isFastCharging(
    maxChargingVoltageUv: Int,
    maxChargingCurrentUa: Int,
    currentNowUa: Long,
    voltageMv: Int,
): Boolean {
    val maxVolts = chargingVoltageVolts(maxChargingVoltageUv)
    val maxAmps = chargingCurrentAmps(maxChargingCurrentUa.toLong())
    if (maxVolts != null && maxVolts >= 9f) return true
    if (maxVolts != null && maxAmps != null && maxVolts * maxAmps >= 15f) return true
    val liveAmps = chargingCurrentAmps(currentNowUa)
    val liveVolts = voltageMv.takeIf { it > 0 }?.div(1000f)
    if (liveAmps != null && liveVolts != null && liveAmps * liveVolts >= 10f) return true
    return false
}

/** Hidden ACTION_BATTERY_CHANGED extras used by SettingsLib charging speed. */
internal const val EXTRA_MAX_CHARGING_CURRENT = "max_charging_current"
internal const val EXTRA_MAX_CHARGING_VOLTAGE = "max_charging_voltage"

internal fun chargingVoltageVolts(raw: Int): Float? {
    if (raw <= 0) return null
    // Spec is microvolts. Some kernels report millivolts instead.
    val volts = if (raw < 100_000) raw / 1000f else raw / 1_000_000f
    return volts.takeIf { it in 3f..48f }
}

internal fun chargingCurrentAmps(raw: Long): Float? {
    if (raw == 0L || raw == Long.MIN_VALUE || raw == Int.MIN_VALUE.toLong()) return null
    val absRaw = abs(raw)
    // Spec is microamps. Some kernels report milliamps instead.
    val amps = if (absRaw < 20_000L) absRaw / 1000f else absRaw / 1_000_000f
    return amps.takeIf { it in 0.01f..20f }
}

internal fun readBatteryChargeState(context: Context): BatteryChargeState = runCatching {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return BatteryChargeState(charging = false, fast = false)
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        (plugged != 0 &&
            status != BatteryManager.BATTERY_STATUS_FULL &&
            status != BatteryManager.BATTERY_STATUS_DISCHARGING &&
            status != BatteryManager.BATTERY_STATUS_NOT_CHARGING)
    if (!charging) return BatteryChargeState(charging = false, fast = false)
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val currentNow = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)?.toLong() ?: 0L
    val fast = isFastCharging(
        maxChargingVoltageUv = intent.getIntExtra(EXTRA_MAX_CHARGING_VOLTAGE, -1),
        maxChargingCurrentUa = intent.getIntExtra(EXTRA_MAX_CHARGING_CURRENT, -1),
        currentNowUa = currentNow,
        voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1),
    )
    BatteryChargeState(charging = true, fast = fast)
}.getOrDefault(BatteryChargeState(charging = false, fast = false))

@Composable
internal fun rememberBatteryChargeState(): BatteryChargeState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(readBatteryChargeState(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                state = readBatteryChargeState(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return state
}

/**
 * Status bar battery: level colors, rising fill while charging, and
 * an optional percentage drawn inside the pill.
 *
 * [accentOverride] is kept for call site compatibility. Fill color
 * now follows the charge level, matching the approved status bar
 * mockups.
 */
@Composable
fun BatteryGlyph(
    percent: Int,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accentOverride: Color? = null,
    insideNumber: Boolean = false,
) {
    val charge = rememberBatteryChargeState()
    val reduceEffects = LocalReduceEffects.current
    val level = percent.coerceIn(0, 100)
    val baseColor = batteryLevelColor(level)
    val fillColor = if (charge.charging && charge.fast) lerp(baseColor, Color.White, 0.22f) else baseColor
    val animate = charge.charging && level < 100 && !reduceEffects
    val startFill = (level / 100f).coerceIn(0f, 1f)
    val fillFraction = if (animate) {
        val duration = if (charge.fast) BATTERY_FAST_CHARGE_LOOP_MS else BATTERY_SLOW_CHARGE_LOOP_MS
        val transition = rememberInfiniteTransition(label = if (charge.fast) "batteryFastRise" else "batterySlowRise")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "batteryRiseProgress",
        )
        startFill + (1f - startFill) * progress
    } else {
        startFill
    }

    val bodyW = if (insideNumber) 27.dp else 22.dp
    val bodyH = if (insideNumber) 14.dp else 12.dp
    val nubW = if (insideNumber) 2.2.dp else 2.dp
    val nubH = if (insideNumber) 6.dp else 5.dp
    val nubGap = if (insideNumber) 0.4.dp else 0.6.dp
    val radius = if (insideNumber) 4.5.dp else 3.dp
    val totalW = bodyW + nubGap + nubW
    val glowShape = RoundedCornerShape(radius)
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .size(width = totalW, height = bodyH)
            .then(
                if (charge.charging && charge.fast && !reduceEffects) {
                    Modifier.glow(fillColor.copy(alpha = 0.55f), 6.dp, glowShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(width = bodyW, height = bodyH)
                .clip(RoundedCornerShape(radius))
                .drawBehind {
                    val r = with(density) { radius.toPx() }
                    drawRoundRect(
                        color = BatteryTrack,
                        cornerRadius = CornerRadius(r, r),
                    )
                    val fillW = size.width * fillFraction.coerceIn(0f, 1f)
                    if (fillW > 0f) {
                        clipRect(right = fillW) {
                            drawRoundRect(
                                color = fillColor,
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (insideNumber) {
                InsideBatteryNumber(percent = level)
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(width = nubW, height = nubH)
                .clip(RoundedCornerShape(topEnd = 1.2.dp, bottomEnd = 1.2.dp))
                .drawBehind {
                    drawRoundRect(
                        color = if (level >= 95) fillColor else BatteryNubIdle,
                        cornerRadius = CornerRadius(size.minDimension / 2f, size.minDimension / 2f),
                    )
                }
        )
    }
}

@Composable
private fun InsideBatteryNumber(percent: Int) {
    val label = percent.coerceIn(0, 100).toString()
    Text(
        text = label,
        style = TextStyle(
            fontSize = if (percent >= 100) 8.5.sp else 9.5.sp,
            fontWeight = FontWeight.W800,
            textAlign = TextAlign.Center,
            letterSpacing = (-0.2).sp,
        ),
        color = BatteryInsideInk,
        maxLines = 1,
        softWrap = false,
    )
}

internal data class WhisperBatteryPaint(
    val fill: Color,
    val edge: Color,
    val percent: Color,
    val charging: Boolean,
)

@Composable
internal fun rememberWhisperBatteryPaint(percent: Int): WhisperBatteryPaint {
    val context = LocalContext.current
    LaunchedEffect(context) { StatusBarChrome.init(context) }
    val charge = rememberBatteryChargeState()
    return rememberWhisperBatteryPaint(percent, charge)
}

@Composable
internal fun rememberWhisperBatteryPaint(percent: Int, charge: BatteryChargeState): WhisperBatteryPaint {
    val context = LocalContext.current
    LaunchedEffect(context) { StatusBarChrome.init(context) }
    val level = percent.coerceIn(0, 100)
    // Level colors are always on, in every theme. Charging keeps its green look.
    // The beside-icon percentage stays light; the inside number uses contrast ink.
    return if (charge.charging) {
        WhisperBatteryPaint(
            fill = WhisperChargeFill,
            edge = WhisperChargeEdge,
            percent = WhisperChargeEdge,
            charging = true,
        )
    } else {
        val c = batteryLevelColor(level)
        WhisperBatteryPaint(fill = c, edge = c, percent = WhisperInk, charging = false)
    }
}

/** Dark ink on green and yellow, white on red, each at least 4.5:1 against the fill. */
internal fun batteryInkOn(fill: Color): Color {
    val dark = Color(0xFF111111)
    val light = Color.White
    return if (contrastRatio(dark, fill) >= contrastRatio(light, fill)) dark else light
}

internal fun contrastRatio(a: Color, b: Color): Float {
    fun channel(c: Float): Double {
        val v = c.toDouble().coerceIn(0.0, 1.0)
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    fun lum(c: Color): Double =
        0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    val l1 = lum(a)
    val l2 = lum(b)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return ((lighter + 0.05) / (darker + 0.05)).toFloat()
}

/**
 * B1 status-bar battery: outlined body, monochrome fill by default,
 * green rising charge, red when low, optional level colors.
 */
@Composable
fun StatusBatteryGlyph(
    percent: Int,
    modifier: Modifier = Modifier,
    insideNumber: Boolean = false,
    controlCenter: Boolean = false,
    chargingOverride: Boolean? = null,
) {
    val charge = rememberBatteryChargeState().let { live ->
        if (chargingOverride == null) live else live.copy(charging = chargingOverride, fast = false)
    }
    val reduceEffects = LocalReduceEffects.current
    val paint = rememberWhisperBatteryPaint(percent, charge)
    val level = percent.coerceIn(0, 100)
    val animate = charge.charging && level < 100 && !reduceEffects
    val startFill = (level / 100f).coerceIn(0f, 1f)
    val fillFraction = if (animate) {
        val duration = if (charge.fast) BATTERY_FAST_CHARGE_LOOP_MS else BATTERY_SLOW_CHARGE_LOOP_MS
        val transition = rememberInfiniteTransition(label = if (charge.fast) "statusBatteryFastRise" else "statusBatterySlowRise")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "statusBatteryRiseProgress",
        )
        startFill + (1f - startFill) * progress
    } else {
        startFill
    }

    val bodyW = when {
        insideNumber && controlCenter -> WhisperCc.batteryInsideW
        insideNumber -> WhisperHome.batteryInsideW
        controlCenter -> WhisperCc.batteryBesideW
        else -> WhisperHome.batteryBesideW
    }
    val bodyH = when {
        insideNumber && controlCenter -> WhisperCc.batteryInsideH
        insideNumber -> WhisperHome.batteryInsideH
        controlCenter -> WhisperCc.batteryBesideH
        else -> WhisperHome.batteryBesideH
    }
    val radius = if (insideNumber) {
        if (controlCenter) WhisperCc.batteryInsideR else WhisperHome.batteryInsideR
    } else {
        if (controlCenter) WhisperCc.batteryBesideR else WhisperHome.batteryBesideR
    }
    val borderW = if (controlCenter) WhisperCc.batteryBorder else WhisperHome.batteryBorder
    val nubW = if (controlCenter) WhisperCc.batteryNubW else WhisperHome.batteryNubW
    val nubH = if (insideNumber) {
        if (controlCenter) WhisperCc.batteryNubH else WhisperHome.batteryNubH
    } else {
        if (controlCenter) WhisperCc.batteryNubHBeside else WhisperHome.batteryNubHBeside
    }
    val nubGap = 2.dp
    val totalW = bodyW + nubGap + nubW
    val density = LocalDensity.current
    val insideSp = if (controlCenter) WhisperCc.batteryInsideSp else WhisperHome.batteryInsideSp

    Box(
        modifier = modifier.size(width = totalW, height = bodyH),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(width = bodyW, height = bodyH)
                .clip(RoundedCornerShape(radius))
                .drawBehind {
                    val r = with(density) { radius.toPx() }
                    val stroke = with(density) { borderW.toPx() }
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.10f),
                        cornerRadius = CornerRadius(r, r),
                    )
                    val fillW = size.width * fillFraction.coerceIn(0f, 1f)
                    if (fillW > 0f) {
                        clipRect(right = fillW) {
                            drawRoundRect(
                                color = paint.fill,
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                    }
                    drawRoundRect(
                        color = paint.edge,
                        cornerRadius = CornerRadius(r, r),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (insideNumber) {
                // Below about half, the centered number sits on the dark
                // track. At higher levels it sits on the fill.
                val ink = if (level < 50) Color.White else batteryInkOn(paint.fill)
                Text(
                    text = level.toString(),
                    style = TextStyle(
                        fontSize = if (level >= 100) (insideSp - 1f).sp else insideSp.sp,
                        fontWeight = FontWeight.W800,
                        textAlign = TextAlign.Center,
                        letterSpacing = (-0.2).sp,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = if (ink == Color.White) Color(0xCC000000) else Color(0x66FFFFFF),
                            blurRadius = 2.2f,
                        ),
                    ),
                    color = ink,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(width = nubW, height = nubH)
                .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                .drawBehind {
                    drawRoundRect(
                        color = paint.edge,
                        cornerRadius = CornerRadius(size.minDimension / 2f, size.minDimension / 2f),
                    )
                },
        )
    }
}
