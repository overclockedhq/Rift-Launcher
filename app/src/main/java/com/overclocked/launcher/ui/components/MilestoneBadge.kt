package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects

internal val MilestoneGold = Color(0xFFE0B15A)

internal fun milestoneIcon(def: Milestones.Def): String = when {
    def.kind == Milestones.Kind.SESSIONS_ONE_GAME && def.threshold == 1 -> "play"
    def.kind == Milestones.Kind.SESSIONS_ONE_GAME -> "repeat"
    def.kind.name.contains("MINUTES") || def.kind == Milestones.Kind.LONGEST_SESSION_ONE_GAME ->
        if (def.category == Milestones.Category.PER_GAME) "clock" else "flame"
    def.kind.name.contains("STREAK") || def.kind.name.contains("DAYS") -> "flame"
    def.kind.name.contains("BEATEN") -> "flag"
    def.kind.name.contains("SYSTEM") -> "globe"
    def.kind == Milestones.Kind.PLAYLISTS -> "list"
    def.tier == Milestones.Tier.LEGENDARY -> "crown"
    else -> "trophy"
}

@Composable
internal fun MilestoneBadge(
    def: Milestones.Def?,
    earned: Boolean,
    progress: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    iconOverride: String? = null,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val legendary = def?.tier == Milestones.Tier.LEGENDARY
    val ringColor = when {
        earned -> RedesignOk
        legendary -> MilestoneGold
        else -> accent
    }
    val iconColor = when {
        earned -> RedesignOk
        legendary -> MilestoneGold
        else -> RedesignMuted
    }
    val fillAnim = remember(def?.id) { androidx.compose.animation.core.Animatable(if (reduce) progress.coerceIn(0f, 1f) else 0f) }
    LaunchedEffect(def?.id, progress, earned) {
        val target = if (earned) 1f else progress.coerceIn(0f, 1f)
        if (reduce) fillAnim.snapTo(target)
        else fillAnim.animateTo(target, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
    }
    val fill = fillAnim.value
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.06f
            drawCircle(
                color = if (earned) RedesignOk.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                radius = this.size.minDimension * 0.48f,
            )
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * fill.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawMilestoneIcon(iconOverride ?: def?.let { milestoneIcon(it) } ?: "trophy", iconColor, this.size.minDimension * 0.42f)
        }
        Canvas(Modifier.align(Alignment.BottomEnd).size(size * 0.28f)) {
            drawCircle(Color(0xFF121116))
            drawMilestoneIcon(if (earned) "check" else "lock", if (earned) RedesignOk else iconColor, this.size.minDimension * 0.62f)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMilestoneIcon(name: String, color: Color, iconSize: Float) {
    val stroke = Stroke(width = iconSize * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val left = (size.width - iconSize) / 2f
    val top = (size.height - iconSize) / 2f
    fun p(x: Float, y: Float) = Offset(left + x / 24f * iconSize, top + y / 24f * iconSize)
    val path = Path()
    when (name) {
        "play" -> {
            path.moveTo(p(8f, 5f).x, p(8f, 5f).y)
            path.lineTo(p(19f, 12f).x, p(19f, 12f).y)
            path.lineTo(p(8f, 19f).x, p(8f, 19f).y)
            path.close()
        }
        "check" -> {
            path.moveTo(p(5f, 12f).x, p(5f, 12f).y)
            path.lineTo(p(9f, 16f).x, p(9f, 16f).y)
            path.lineTo(p(19f, 6f).x, p(19f, 6f).y)
        }
        "lock" -> {
            drawRoundRect(color, topLeft = p(6f, 10f), size = androidx.compose.ui.geometry.Size(iconSize * 0.5f, iconSize * 0.42f), style = stroke, cornerRadius = androidx.compose.ui.geometry.CornerRadius(iconSize * 0.08f))
            path.moveTo(p(9f, 10f).x, p(9f, 10f).y)
            path.lineTo(p(9f, 7f).x, p(9f, 7f).y)
            path.cubicTo(p(9f, 4f).x, p(9f, 4f).y, p(15f, 4f).x, p(15f, 4f).y, p(15f, 7f).x, p(15f, 7f).y)
            path.lineTo(p(15f, 10f).x, p(15f, 10f).y)
        }
        "clock" -> {
            drawCircle(color, radius = iconSize * 0.38f, center = p(12f, 12f), style = stroke)
            path.moveTo(p(12f, 7f).x, p(12f, 7f).y)
            path.lineTo(p(12f, 12f).x, p(12f, 12f).y)
            path.lineTo(p(15f, 14f).x, p(15f, 14f).y)
        }
        "flag" -> {
            path.moveTo(p(5f, 21f).x, p(5f, 21f).y)
            path.lineTo(p(5f, 4f).x, p(5f, 4f).y)
            path.moveTo(p(5f, 5f).x, p(5f, 5f).y)
            path.lineTo(p(18f, 5f).x, p(18f, 5f).y)
            path.lineTo(p(15f, 9f).x, p(15f, 9f).y)
            path.lineTo(p(18f, 13f).x, p(18f, 13f).y)
            path.lineTo(p(5f, 13f).x, p(5f, 13f).y)
        }
        "flame" -> {
            path.moveTo(p(13f, 2f).x, p(13f, 2f).y)
            path.cubicTo(p(14f, 7f).x, p(14f, 7f).y, p(19f, 9f).x, p(19f, 9f).y, p(19f, 14f).x, p(19f, 14f).y)
            path.cubicTo(p(19f, 18f).x, p(19f, 18f).y, p(16f, 21f).x, p(16f, 21f).y, p(12f, 21f).x, p(12f, 21f).y)
            path.cubicTo(p(8f, 21f).x, p(8f, 21f).y, p(5f, 18f).x, p(5f, 18f).y, p(5f, 14f).x, p(5f, 14f).y)
            path.cubicTo(p(5f, 11f).x, p(5f, 11f).y, p(7f, 9f).x, p(7f, 9f).y, p(8f, 7f).x, p(8f, 7f).y)
            path.cubicTo(p(8f, 10f).x, p(8f, 10f).y, p(10f, 11f).x, p(10f, 11f).y, p(10f, 11f).x, p(10f, 11f).y)
            path.cubicTo(p(12f, 8f).x, p(12f, 8f).y, p(13f, 6f).x, p(13f, 6f).y, p(13f, 2f).x, p(13f, 2f).y)
        }
        "globe" -> {
            drawCircle(color, radius = iconSize * 0.38f, center = p(12f, 12f), style = stroke)
            path.moveTo(p(3f, 12f).x, p(3f, 12f).y)
            path.lineTo(p(21f, 12f).x, p(21f, 12f).y)
        }
        "crown" -> {
            path.moveTo(p(3f, 7f).x, p(3f, 7f).y)
            path.lineTo(p(7f, 11f).x, p(7f, 11f).y)
            path.lineTo(p(12f, 4f).x, p(12f, 4f).y)
            path.lineTo(p(17f, 11f).x, p(17f, 11f).y)
            path.lineTo(p(21f, 7f).x, p(21f, 7f).y)
            path.lineTo(p(19f, 19f).x, p(19f, 19f).y)
            path.lineTo(p(5f, 19f).x, p(5f, 19f).y)
            path.close()
        }
        else -> {
            path.moveTo(p(8f, 3f).x, p(8f, 3f).y)
            path.lineTo(p(16f, 3f).x, p(16f, 3f).y)
            path.lineTo(p(16f, 9f).x, p(16f, 9f).y)
            path.cubicTo(p(16f, 12f).x, p(16f, 12f).y, p(8f, 12f).x, p(8f, 12f).y, p(8f, 9f).x, p(8f, 9f).y)
            path.close()
            path.moveTo(p(12f, 12f).x, p(12f, 12f).y)
            path.lineTo(p(12f, 17f).x, p(12f, 17f).y)
            path.moveTo(p(8f, 19f).x, p(8f, 19f).y)
            path.lineTo(p(16f, 19f).x, p(16f, 19f).y)
        }
    }
    drawPath(path, color, style = stroke)
}
