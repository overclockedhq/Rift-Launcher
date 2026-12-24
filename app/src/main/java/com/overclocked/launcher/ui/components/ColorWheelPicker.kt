package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Color wheel plus hex field, matching the Odin joystick light picker:
 * any color, not just preset swatches, and a typed hex code.
 */
@Composable
fun ColorWheelPicker(
    argb: Int,
    onColorChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    resetLabel: String = "Use Rift default",
) {
    val accent = LocalAccentColor.current
    val hsv = remember(argb) { FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) } }
    var hue by remember(argb) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(argb) { mutableFloatStateOf(hsv[1]) }
    var value by remember(argb) { mutableFloatStateOf(hsv[2]) }
    var hex by remember(argb) { mutableStateOf("%06X".format(argb and 0xFFFFFF)) }

    fun emit(h: Float, s: Float, v: Float) {
        hue = h
        sat = s
        value = v
        val next = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
        hex = "%06X".format(next and 0xFFFFFF)
        onColorChanged(next)
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier
                    .size(168.dp)
                    .pointerInput(Unit) {
                        fun pick(offset: Offset) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val radius = min(cx, cy)
                            val dist = hypot(dx, dy).coerceAtMost(radius)
                            val angle = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360.0) % 360.0).toFloat()
                            emit(angle, (dist / radius).coerceIn(0f, 1f), value)
                        }
                        detectTapGestures { pick(it) }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            val radius = min(cx, cy)
                            val dist = hypot(dx, dy).coerceAtMost(radius)
                            val angle = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360.0) % 360.0).toFloat()
                            emit(angle, (dist / radius).coerceIn(0f, 1f), value)
                        }
                    }
            ) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan,
                            Color.Blue, Color.Magenta, Color.Red,
                        ),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White, Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(Color.Black.copy(alpha = 1f - value), radius = radius, center = center)
                val markerR = sat * radius
                val rad = Math.toRadians(hue.toDouble())
                val marker = Offset(
                    center.x + (cos(rad) * markerR).toFloat(),
                    center.y + (sin(rad) * markerR).toFloat(),
                )
                drawCircle(Color.White, radius = 8.dp.toPx(), center = marker, style = Stroke(width = 3.dp.toPx()))
                drawCircle(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))), radius = 5.dp.toPx(), center = marker)
            }
        }
        TextLabel("Brightness")
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = { emit(hue, sat, it) },
            valueRange = 0.05f..1f,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(28.dp)
                    .background(Color(argb), RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            )
            androidx.compose.material3.Text("#", style = sans(14f, 700, OverclockedColors.TextMuted))
            BasicTextField(
                value = hex,
                onValueChange = { typed ->
                    val cleaned = typed.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    hex = cleaned
                    if (cleaned.length == 6) {
                        cleaned.toIntOrNull(16)?.let { rgb ->
                            val next = (0xFF shl 24) or rgb
                            android.graphics.Color.colorToHSV(next, hsv)
                            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                            onColorChanged(next)
                        }
                    }
                },
                singleLine = true,
                textStyle = TextStyle(color = OverclockedColors.TextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = {
                    if (hex.length == 6) hex.toIntOrNull(16)?.let { onColorChanged((0xFF shl 24) or it) }
                }),
                modifier = Modifier
                    .weight(1f)
                    .background(OverclockedColors.Background, RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .focusOutline()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        if (onReset != null) {
            androidx.compose.material3.Text(
                resetLabel,
                style = sans(12.5f, 700, accent),
                modifier = Modifier.focusOutline().clickable(onClick = onReset).padding(vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(2.dp).width(1.dp))
    }
}

@Composable
private fun TextLabel(text: String) {
    androidx.compose.material3.Text(text, style = sans(11.5f, 600, OverclockedColors.TextMuted))
}

fun parseHexColor(raw: String): Int? {
    val cleaned = raw.trim().removePrefix("#")
    val rgb = when (cleaned.length) {
        6 -> cleaned.toIntOrNull(16)
        8 -> cleaned.toLongOrNull(16)?.toInt()
        else -> null
    } ?: return null
    return if (cleaned.length == 6) (0xFF shl 24) or rgb else rgb
}

fun colorToHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

@Suppress("unused")
private fun unusedToArgb(color: Color) = color.toArgb()
