package com.overclocked.launcher.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Seeded split-edge fractures for a running game or app.
 * Geometry stays stable for a given size, radius, variant and seed.
 */
internal object SplitEdgeFracture {
    data class Tier(val width: Float, val amp: Float, val outer: Float, val chips: Int)

    fun tier(variant: IndicatorVariant, minSide: Float): Tier = when {
        variant == IndicatorVariant.BANNER -> Tier(6.2f, 10f, 32f, 8)
        minSide < 80f -> Tier(1.9f, 1.8f, 7f, 1)
        minSide < 140f -> Tier(2.5f, 2.6f, 10f, 2)
        else -> Tier(4f, 5.5f, 18f, 6)
    }

    fun draw(
        scope: DrawScope,
        colors: RiftResumePalette,
        variant: IndicatorVariant,
        seed: String,
        progress: Float,
        focus: Float,
        pulse: Float,
    ) = with(scope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f || progress <= 0f) return
        val t = tier(variant, min(w, h))
        val radius = min(18f, min(w, h) * 0.12f)
        val rand = rng(seed)
        val accent = colors.Energy
        val edge = colors.Edge
        val width = t.width * (1f + 0.65f * focus)
        val paths = fissures(w, h, radius, t, rand, progress)
        paths.forEach { path ->
            drawPath(path, Color(0xFF0D0B10).copy(alpha = 0.90f * progress), style = Stroke(width * 2.25f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, accent.copy(alpha = (0.40f + 0.18f * pulse) * progress), style = Stroke(width * 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, accent.copy(alpha = 0.95f * progress), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, edge.copy(alpha = 0.85f * progress), style = Stroke(width * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        chips(w, h, t, rand).forEach { (c, r) ->
            val outward = Offset(c.x + (c.x - w / 2f) * 0.02f * focus, c.y + (c.y - h / 2f) * 0.02f * focus)
            drawCircle(Color(0xFF242028), r, outward)
            drawCircle(edge, r, outward, style = Stroke(1.2f))
        }
    }

    private fun fissures(w: Float, h: Float, radius: Float, tier: Tier, rand: () -> Float, progress: Float): List<Path> {
        val corners = listOf(
            Offset(radius, radius),
            Offset(w - radius, radius),
            Offset(w - radius, h - radius),
            Offset(radius, h - radius),
        )
        val out = mutableListOf<Path>()
        val count = if (tier.chips <= 2) 2 else 4
        for (i in 0 until count) {
            val corner = corners[if (count == 2) i * 2 else i]
            val reach = (if (tier.width > 5f) 0.42f else 0.28f) * progress
            out += jag(corner, Offset(if (corner.x < w / 2f) corner.x + w * reach else corner.x - w * reach, corner.y), tier, rand)
            out += jag(corner, Offset(corner.x, if (corner.y < h / 2f) corner.y + h * reach else corner.y - h * reach), tier, rand)
        }
        return out
    }

    private fun jag(from: Offset, to: Offset, tier: Tier, rand: () -> Float): Path {
        val path = Path()
        path.moveTo(from.x, from.y)
        val steps = 6
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            val x = from.x + (to.x - from.x) * f
            val y = from.y + (to.y - from.y) * f
            val nx = -(to.y - from.y)
            val ny = to.x - from.x
            val len = hypot(nx, ny).coerceAtLeast(1f)
            val jag = (rand() - 0.5f) * tier.amp * 2f * sin(PI.toFloat() * f)
            path.lineTo(x + nx / len * jag, y + ny / len * jag)
        }
        return path
    }

    private fun chips(w: Float, h: Float, tier: Tier, rand: () -> Float): List<Pair<Offset, Float>> {
        val spots = listOf(Offset(-6f, -6f), Offset(w + 6f, -6f), Offset(w + 6f, h + 6f), Offset(-6f, h + 6f))
        return spots.take(tier.chips.coerceAtMost(4)).map { it to (3.2f + rand() * 2.4f) }
    }

    private fun rng(seed: String): () -> Float {
        var a = 0
        seed.forEach { a = (a * 31 + it.code) }
        return {
            a = a * 1664525 + 1013904223
            ((a ushr 8) and 0xFFFFFF) / 16777215f
        }
    }
}
