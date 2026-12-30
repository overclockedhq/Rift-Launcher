package com.overclocked.launcher.ui.screens.setup

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal data class SetupRingSeg(
    val granted: Boolean,
    val skipped: Boolean = false,
    val selected: Boolean = false,
)

@Composable
internal fun SetupHeroPanel(
    label: String,
    count: String,
    hint: String,
    index: String,
    segments: List<SetupRingSeg>,
    progress: Float? = null,
    tall: Boolean,
    reduced: Boolean,
    grantBurst: Boolean,
    modifier: Modifier = Modifier,
    art: @Composable BoxScope.() -> Unit,
) {
    val accent = LocalAccentColor.current
    Box(
        modifier
            .clip(RoundedCornerShape(32.dp))
            .background(SetupCard)
            .border(1.dp, SetupLine, RoundedCornerShape(32.dp))
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(0f, 280f),
                    radius = 620f,
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(470f, 270f),
                    radius = 360f,
                )
            )
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .size(548.dp)
                .then(if (tall) Modifier.graphicsLayer { scaleX = 1.12f; scaleY = 1.12f } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            SetupOrbitDecor(accent, reduced)
            SetupRing(segments, progress, accent, reduced)
            Box(Modifier.size(if (tall) 540.dp else 440.dp, if (tall) 370.dp else 320.dp), contentAlignment = Alignment.Center, content = art)
            if (grantBurst && !reduced) SetupGrantBurst(accent)
        }
        androidx.compose.foundation.layout.Row(
            Modifier.align(Alignment.TopStart).padding(start = 32.dp, end = 32.dp, top = 28.dp).fillMaxWidth(),
        ) {
            androidx.compose.material3.Text(label.uppercase(), style = setupMono(15f, SetupSecondary))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            androidx.compose.material3.Text(count.uppercase(), style = setupMono(15f, SetupSecondary))
        }
        androidx.compose.foundation.layout.Row(
            Modifier.align(Alignment.BottomStart).padding(start = 32.dp, end = 32.dp, bottom = 22.dp).fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            androidx.compose.material3.Text(hint, style = setupSans(16f, 600, SetupSecondary), modifier = Modifier.weight(1f))
            androidx.compose.material3.Text(index, style = setupMono(15f, SetupSecondary))
        }
    }
}

@Composable
private fun SetupOrbitDecor(accent: Color, reduced: Boolean) {
    val spin = rememberInfiniteTransition(label = "orbit")
    val dash by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(if (reduced) 1 else 60000, easing = LinearEasing)), label = "dash")
    val sat by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(if (reduced) 1 else 24000, easing = LinearEasing)), label = "sat")
    Box(Modifier.size(720.dp).border(1.dp, Color.White.copy(alpha = 0.045f), CircleShape))
    Box(
        Modifier
            .size(520.dp)
            .rotate(if (reduced) 0f else dash)
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
    )
    Box(
        Modifier
            .size(438.dp)
            .rotate(if (reduced) 0f else sat)
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-6).dp)
                .size(12.dp)
                .background(accent, CircleShape)
                .border(6.dp, accent.copy(alpha = 0.15f), CircleShape)
        )
    }
    Box(
        Modifier
            .size(358.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.09f).composite(SetupElevated), Color(0xFF1D1C23)))
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
    )
}

private fun Color.composite(over: Color): Color {
    val a = alpha
    return Color(
        red = red * a + over.red * (1 - a),
        green = green * a + over.green * (1 - a),
        blue = blue * a + over.blue * (1 - a),
        alpha = 1f,
    )
}

@Composable
internal fun SetupRing(
    segments: List<SetupRingSeg>,
    progress: Float?,
    accent: Color,
    reduced: Boolean,
    sizeDp: androidx.compose.ui.unit.Dp = 548.dp,
    radiusDp: androidx.compose.ui.unit.Dp = 218.dp,
    startAngle: Float = -90f,
) {
    Canvas(Modifier.size(sizeDp)) {
        val r = radiusDp.toPx()
        val c = Offset(size.width / 2f, size.height / 2f)
        val strokeIdle = 7.dp.toPx()
        val strokeOn = 8.dp.toPx()
        if (progress != null || segments.size > 10) {
            drawCircle(SetupSegIdle, r, c, style = Stroke(strokeIdle, cap = StrokeCap.Round))
            val sweep = 360f * ((progress ?: (segments.count { it.granted }.toFloat() / segments.size.coerceAtLeast(1))) / if (progress != null && progress > 1f) 100f else 1f)
            val amount = when {
                progress != null && progress > 1f -> progress / 100f
                progress != null -> progress
                else -> segments.count { it.granted }.toFloat() / segments.size.coerceAtLeast(1)
            }
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * amount.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(strokeOn, cap = StrokeCap.Round),
            )
            return@Canvas
        }
        val n = segments.size.coerceAtLeast(1)
        val gap = if (n > 10) 3f else 6f
        segments.forEachIndexed { i, seg ->
            val a0 = startAngle + i * 360f / n + gap / 2f
            val a1 = startAngle + (i + 1) * 360f / n - gap / 2f
            val color = when {
                seg.granted -> accent
                seg.skipped -> Color(0xFF777381)
                else -> SetupSegIdle
            }
            val width = when {
                seg.selected -> 11.dp.toPx()
                seg.granted -> strokeOn
                else -> strokeIdle
            }
            drawArc(
                color = color,
                startAngle = a0,
                sweepAngle = (a1 - a0).coerceAtLeast(1f),
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun SetupGrantBurst(accent: Color) {
    val t = rememberInfiniteTransition(label = "burst")
    // One-shot burst is driven by the parent toggling grantBurst; this overlay
    // draws the success check, ripple and dots for the 300ms window.
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.Center)
                .size(78.dp)
                .offset(x = 90.dp, y = 70.dp)
                .background(SetupSuccess, CircleShape)
                .border(5.dp, SetupCard, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SetupGlyph(SetupIcon.Check, Color(0xFF122019), size = 36.dp, stroke = 3f)
        }
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(SetupSuccess.copy(alpha = 0.7f), 179.dp.toPx() * 1.15f, c, style = Stroke(2.dp.toPx()))
            repeat(12) { i ->
                val a = i / 12f * Math.PI.toFloat() * 2f
                val dist = 235.dp.toPx() * 0.7f
                drawCircle(
                    if (i % 3 == 0) accent else SetupSuccess,
                    5.dp.toPx(),
                    Offset(c.x + cos(a) * dist, c.y + sin(a) * dist),
                )
            }
        }
    }
}

/** Small captions grow most; large headings stay put. */
private fun setupTypeScale(size: Float): Float = when {
    size <= 16f -> 1.30f
    size <= 26f -> 1.20f
    size <= 36f -> 1.08f
    else -> 1f
}

internal fun setupSans(size: Float, weight: Int, color: Color, line: Float? = null) =
    com.overclocked.launcher.controlcenter.sans(size * setupTypeScale(size), weight, color, line)

internal fun setupTitle(size: Float, weight: Int, color: Color, line: Float? = null) =
    com.overclocked.launcher.controlcenter.riftTitle(size * setupTypeScale(size), weight, color, line)

internal fun setupMono(size: Float, color: Color) =
    com.overclocked.launcher.controlcenter.mono(size * 1.30f, 600, color, 0.1f)
