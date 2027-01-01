package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.ui.theme.LocalReduceEffects

/**
 * Compact home status-bar sizes. On the Odin 1080 canvas these sit with
 * the cluster center near y=42 and about 44px from the screen edge.
 */
object WhisperHome {
    val clusterGap = 11.dp
    val icon = 18.dp
    val clockSp = 16f
    val eqHeight = 15.dp
    val eqGap = 3.dp
    val eqBar = 3.5.dp
    val batteryInsideW = 34.dp
    val batteryInsideH = 18.dp
    val batteryInsideR = 5.dp
    val batteryBesideW = 26.dp
    val batteryBesideH = 14.dp
    val batteryBesideR = 4.dp
    val batteryBorder = 1.6.dp
    val batteryNubW = 2.5.dp
    val batteryNubH = 7.dp
    val batteryNubHBeside = 5.5.dp
    val batteryInsideSp = 11f
    val batteryPctSp = 15f
    val batteryPctGap = 6.dp
    val greetSp = 17f
    val dateSp = 12f
    val trackSp = 16f
    val trackNoteSp = 15f
    val trackGap = 8.dp
    val barHeight = 40.dp
    val edgeInset = 22.dp
}

/** Control Center mockup sizes from the 1920-wide B1 Whisper EQ canvas.
 * Chris Jan 1 (PR #275 verified good on Odin): the CC strip runs a
 * little bigger overall for glance readability — same homepage
 * icons/design, ~20% scale boost on clock, icons, EQ and battery.
 * Homepage (WhisperHome) sizes are untouched. */
object WhisperCc {
    val clusterGap = 15.dp
    val icon = 25.dp
    val clockSp = 20f
    val eqHeight = 20.dp
    val eqGap = 3.5.dp
    val eqBar = 4.dp
    val batteryInsideW = 44.dp
    val batteryInsideH = 24.dp
    val batteryInsideR = 7.dp
    val batteryBesideW = 35.dp
    val batteryBesideH = 19.dp
    val batteryBesideR = 5.dp
    val batteryBorder = 1.9.dp
    val batteryNubW = 3.5.dp
    val batteryNubH = 9.dp
    val batteryNubHBeside = 7.dp
    val batteryInsideSp = 14f
    val batteryPctSp = 19f
    val batteryPctGap = 8.dp
}

val WhisperInk = Color(0xFFF4F2F6)
val WhisperChargeFill = Color(0xFF57C785)
val WhisperChargeEdge = Color(0xFF8FE0B0)
val WhisperLowFill = Color(0xFFEF5A5A)
val WhisperLowEdge = Color(0xFFF28B8B)
const val WHISPER_LOW_PERCENT = 30

/**
 * Three equalizer bars, middle tallest. Playing bars bounce gently;
 * paused bars sit still and dim; the caller omits this when radio is off.
 */
@Composable
fun WhisperEqualizer(
    playing: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    height: Dp = WhisperHome.eqHeight,
    gap: Dp = WhisperHome.eqGap,
    barWidth: Dp = WhisperHome.eqBar,
) {
    val reduceEffects = LocalReduceEffects.current
    val animate = playing && !reduceEffects
    val rest = floatArrayOf(0.48f, 1f, 0.70f)
    val phases = floatArrayOf(0f, 0.28f, 0.56f)
    val animated = if (animate) {
        val transition = rememberInfiniteTransition(label = "whisperEq")
        phases.mapIndexed { index, phase ->
            transition.animateFloat(
                initialValue = rest[index] * 0.72f,
                targetValue = rest[index],
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 640,
                        delayMillis = (phase * 280).toInt(),
                        easing = LinearEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "whisperEqBar$index",
            )
        }
    } else {
        null
    }
    val color = if (playing) accent else accent.copy(alpha = 0.55f)
    val totalW = barWidth * 3 + gap * 2
    Canvas(modifier.width(totalW).height(height)) {
        val barPx = barWidth.toPx()
        val gapPx = gap.toPx()
        val radius = CornerRadius(barPx / 2f, barPx / 2f)
        rest.forEachIndexed { index, restH ->
            val fraction = animated?.get(index)?.value ?: restH
            val barHeight = (size.height * fraction).coerceAtLeast(barPx)
            drawRoundRect(
                color = color,
                topLeft = Offset(x = index * (barPx + gapPx), y = size.height - barHeight),
                size = Size(barPx, barHeight),
                cornerRadius = radius,
            )
        }
    }
}
