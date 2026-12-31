package com.overclocked.launcher.ui.components

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sally's split-edge fractures. Geometry is generated in the item's
 * local pixels, with every mockup length scaled by [unit] so a
 * 1920x1080 reference value lands on the current screen. The
 * generator matches resume-cracks part1.js, including the seeded
 * mulberry32 stream, so the same seed always draws the same fissure.
 */
internal object SplitEdgeFracture {

    enum class TierName { HERO, TILE, ICON, MINI }

    data class Tier(
        val name: TierName,
        val pad: Float,
        val step: Float,
        val amp: Float,
        val outer: Float,
        val width: Float,
        val branches: Int,
        val blur: Float,
        val lip: Float,
        val chipStroke: Float,
    )

    data class Pt(
        var x: Float,
        var y: Float,
        var nx: Float = 0f,
        var ny: Float = 0f,
        var d: Float = 0f,
        var normal: Float = 0f,
    )

    data class Line(
        val points: List<Pt>,
        val widths: FloatArray,
        val dist: FloatArray,
        val len: Float,
        var start: Float,
        var end: Float,
        val kind: String,
        val width: Float,
    )

    data class Shard(
        val pts: List<Pt>,
        val dx: Float,
        val dy: Float,
        val start: Float,
        val move: Float,
    )

    data class Geometry(
        val lines: List<Line>,
        val shards: List<Shard>,
        val perimeter: Perimeter,
        val tier: Tier,
        val w: Float,
        val h: Float,
        val radius: Float,
        val unit: Float,
    )

    data class Sample(val x: Float, val y: Float, val nx: Float, val ny: Float, val d: Float)

    class Perimeter(
        val total: Float,
        val corners: FloatArray,
        private val parts: List<Part>,
        private val shift: Float,
    ) {
        class Part(val len: Float, val at: (Float) -> Sample)

        fun at(distance: Float): Sample {
            var d = ((distance + shift) % total + total) % total
            for (p in parts) {
                if (d <= p.len) return p.at(if (p.len == 0f) 0f else d / p.len)
                d -= p.len
            }
            return parts[0].at(0f)
        }
    }

    private data class CacheKey(
        val w: Int,
        val h: Int,
        val r: Int,
        val tier: TierName,
        val seed: String,
        val unit: Int,
    )

    private val cache = object : LinkedHashMap<CacheKey, Geometry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, Geometry>?): Boolean = size > 48
    }

    fun tierFor(variant: IndicatorVariant, minSidePx: Float, unit: Float): Tier {
        val ref = if (unit > 0f) minSidePx / unit else minSidePx
        val name = when {
            variant == IndicatorVariant.BANNER -> TierName.HERO
            variant == IndicatorVariant.ICON && ref < 80f -> TierName.MINI
            variant == IndicatorVariant.ICON -> TierName.ICON
            ref < 80f -> TierName.MINI
            ref < 140f -> TierName.ICON
            else -> TierName.TILE
        }
        return tier(name, unit)
    }

    fun tier(name: TierName, unit: Float): Tier {
        val u = unit.coerceAtLeast(0.01f)
        return when (name) {
            TierName.HERO -> Tier(name, 64f * u, 76f * u, 10f * u, 32f * u, 6.2f * u, 2, 9f * u, 0.8f * u, 1.2f * u)
            TierName.TILE -> Tier(name, 44f * u, 36f * u, 5.5f * u, 18f * u, 4.0f * u, 1, 6f * u, 0.6f * u, 0.9f * u)
            TierName.ICON -> Tier(name, 30f * u, 17f * u, 2.6f * u, 10f * u, 2.5f * u, 0, 3.5f * u, 0.6f * u, 0.9f * u)
            TierName.MINI -> Tier(name, 24f * u, 12f * u, 1.8f * u, 7f * u, 1.9f * u, 0, 3.5f * u, 0.6f * u, 0.9f * u)
        }
    }

    fun geometry(w: Float, h: Float, radius: Float, tier: Tier, seed: String, unit: Float): Geometry {
        val key = CacheKey(
            (w * 10f).roundToInt(),
            (h * 10f).roundToInt(),
            (radius * 10f).roundToInt(),
            tier.name,
            seed,
            (unit * 1000f).roundToInt(),
        )
        synchronized(cache) {
            cache[key]?.let { return it }
            val geo = generate(w, h, radius, tier, seed, unit)
            cache[key] = geo
            return geo
        }
    }

    fun perimeter(w: Float, h: Float, r: Float): Perimeter {
        val parts = ArrayList<Perimeter.Part>()
        var total = 0f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, nx: Float, ny: Float) {
            val len = hypot(x2 - x1, y2 - y1)
            parts += Perimeter.Part(len) { t -> Sample(lerp(x1, x2, t), lerp(y1, y2, t), nx, ny, 0f) }
            total += len
        }
        fun arc(cx: Float, cy: Float, a0: Float) {
            val len = (PI * r / 2.0).toFloat()
            parts += Perimeter.Part(len) { t ->
                val a = a0 + t * (PI.toFloat() / 2f)
                Sample(cx + r * cos(a), cy + r * sin(a), cos(a), sin(a), 0f)
            }
            total += len
        }
        val radius = r.coerceAtLeast(0.01f)
        arc(radius, radius, PI.toFloat())
        line(radius, 0f, w - radius, 0f, 0f, -1f)
        arc(w - radius, radius, -PI.toFloat() / 2f)
        line(w, radius, w, h - radius, 1f, 0f)
        arc(w - radius, h - radius, 0f)
        line(w - radius, h, radius, h, 0f, 1f)
        arc(radius, h - radius, PI.toFloat() / 2f)
        line(0f, h - radius, 0f, radius, -1f, 0f)
        val shift = (PI * radius / 4.0).toFloat()
        val arcLen = (PI * radius / 2.0).toFloat()
        val corners = floatArrayOf(
            0f,
            -shift + arcLen + (w - 2f * radius) + arcLen / 2f,
            -shift + arcLen + (w - 2f * radius) + arcLen + (h - 2f * radius) + arcLen / 2f,
            -shift + arcLen + (w - 2f * radius) + arcLen + (h - 2f * radius) + arcLen + (w - 2f * radius) + arcLen / 2f,
            total,
        )
        return Perimeter(total, corners, parts, shift)
    }

    fun generate(w: Float, h: Float, radius: Float, tier: Tier, seed: String, unit: Float): Geometry {
        val rand = rng(seed)
        val r = radius.coerceIn(0.01f, min(w, h) / 2f)
        val p = perimeter(w, h, r)
        val lines = ArrayList<Line>()
        val shards = ArrayList<Shard>()
        val small = tier.name == TierName.ICON || tier.name == TierName.MINI
        fun point(d: Float, n: Float): Pt {
            val s = p.at(d)
            return Pt(s.x + s.nx * n, s.y + s.ny * n, s.nx, s.ny, d, n)
        }
        fun add(points: List<Pt>, width: Float, start: Float, end: Float, kind: String): Line {
            val dist = FloatArray(points.size)
            for (i in 1 until points.size) {
                dist[i] = dist[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            }
            val len = if (dist.isEmpty()) 1f else dist.last().coerceAtLeast(0.0001f)
            val widths = FloatArray(points.size) { i ->
                val f = dist[i] / len
                if (i == 0 || i == points.lastIndex) 0.15f * unit
                else width * (0.28f + 0.72f * sin(PI.toFloat() * f).pow(0.65f)) * (0.75f + rand() * 0.45f)
            }
            val line = Line(points, widths, dist, len, start, end, kind, width)
            lines += line
            return line
        }
        fun fissure(d0: Float, d1: Float): Line {
            val length = abs(d1 - d0)
            val n = max(3, (length / tier.step).roundToInt())
            val pts = ArrayList<Pt>(n + 1)
            for (i in 0..n) {
                val f = i / n.toFloat()
                val d = lerp(d0, d1, f) + if (i > 0 && i < n) (rand() - 0.5f) * tier.step * 0.85f else 0f
                val jagSign = if (rand() < 0.22f) {
                    if (i % 2 != 0) -1f else 1f
                } else {
                    if (i % 2 != 0) 1f else -1f
                }
                val jag = jagSign * tier.amp * (0.15f + rand().pow(1.4f) * 1.45f)
                val bulge = sin(PI.toFloat() * f) * tier.amp * 0.8f
                val normal = if (i == 0 || i == n) 0f else jag + bulge
                pts += point(d, normal)
            }
            fun near(d: Float) = min(abs(d), abs(p.total - abs(d)))
            val nearMin = min(near(d0), near(d1))
            val delay = 0.03f + 0.48f * clamp(nearMin / (p.total / 2f))
            val end = min(0.88f, delay + 0.25f + if (small) 0f else 0.12f)
            val width = tier.width * if (small) 1f else (0.85f + rand() * 0.35f)
            return add(pts, width, delay, end, "main")
        }
        val c = p.corners
        for (cornerIndex in 0 until 4) {
            val from = c[cornerIndex]
            val to = c[cornerIndex + 1]
            val span = to - from
            if (small && (cornerIndex == 1 || cornerIndex == 3)) continue
            if (small) {
                val corner = if (cornerIndex == 0) c[0] else c[2]
                val reach = span * 0.96f
                val a = fissure(corner, corner + reach)
                val b = fissure(corner, corner - reach * 0.88f)
                for (m in listOf(a, b)) {
                    m.start = if (cornerIndex == 0) 0.03f else 0.40f
                    m.end = if (cornerIndex == 0) 0.48f else 0.94f
                }
                val origin = point(corner, 0f)
                val s = tier.outer
                add(
                    listOf(origin, point(corner - 2f * unit, s * 0.45f), point(corner + 4f * unit, s * 0.7f), point(corner + 1f * unit, s)),
                    tier.width * 0.65f,
                    if (cornerIndex == 0) 0.15f else 0.58f,
                    if (cornerIndex == 0) 0.62f else 1f,
                    "branch",
                )
            } else {
                val gap = if (tier.name == TierName.HERO) {
                    if (cornerIndex % 2 != 0) 0.12f else 0.08f
                } else {
                    if (cornerIndex % 2 != 0) 0.18f else 0.14f
                }
                val split = 0.48f + (rand() - 0.5f) * 0.16f
                val a = fissure(from, from + span * (split - gap / 2f))
                val b = fissure(to, from + span * (split + gap / 2f))
                if (tier.name == TierName.HERO && (cornerIndex == 0 || cornerIndex == 2)) {
                    val d0 = from + span * 0.12f
                    val d1 = from + span * 0.35f
                    val pts = ArrayList<Pt>()
                    for (i in 0..6) {
                        val f = i / 6f
                        pts += point(lerp(d0, d1, f), sin(f * PI.toFloat()) * (14f + if (i % 2 != 0) 7f else 0f) * unit)
                    }
                    add(pts, tier.width * 0.42f, min(0.7f, a.start + 0.12f), min(0.96f, a.end + 0.1f), "branch")
                }
                for (m in listOf(a, b)) {
                    val count = tier.branches
                    for (k in 0 until count) {
                        val alongFrac = if (count == 1) 0.45f else if (k == 0) 0.3f else 0.7f
                        val idx = clamp(
                            ((m.points.size - 1) * alongFrac).roundToInt().toFloat(),
                            1f,
                            (m.points.size - 2).toFloat(),
                        ).toInt()
                        val pt = m.points[idx]
                        val d = pt.d
                        val outward = !(tier.name == TierName.HERO && k == 1 && cornerIndex % 2 != 0)
                        val sign = if (outward) 1f else -1f
                        val reach = tier.outer * (0.55f + rand() * 0.65f) * if (outward) 1f else 0.65f
                        val along = (if (rand() > 0.5f) 1f else -1f) * reach * (0.7f + rand() * 0.8f)
                        val bp = listOf(
                            pt,
                            point(d + along * 0.22f, pt.normal + sign * reach * 0.35f),
                            point(d + along * 0.52f, pt.normal + sign * reach * 0.46f),
                            point(d + along * 0.62f, pt.normal + sign * reach * 0.78f),
                            point(d + along, pt.normal + sign * reach),
                        )
                        val whenAt = lerp(m.start, m.end, idx / (m.points.size - 1).toFloat())
                        val br = add(bp, tier.width * if (outward) 0.48f else 0.36f, min(0.8f, whenAt), min(1f, whenAt + 0.28f), "branch")
                        if (tier.name == TierName.HERO && k == 0) {
                            val q = bp[2]
                            add(
                                listOf(q, point(d + along * 0.9f, pt.normal + sign * reach * 0.58f), point(d + along * 1.2f, pt.normal + sign * reach * 0.5f)),
                                tier.width * 0.25f,
                                min(0.85f, br.start + 0.08f),
                                1f,
                                "hair",
                            )
                        }
                    }
                }
            }
        }
        val shardCorners = when {
            tier.name == TierName.MINI -> intArrayOf(0)
            small -> intArrayOf(0, 2)
            else -> intArrayOf(0, 1, 2, 3)
        }
        for (cornerIndex in shardCorners) {
            val count = when (tier.name) {
                TierName.HERO -> if (cornerIndex == 0 || cornerIndex == 2) 3 else 2
                TierName.TILE -> if (cornerIndex == 0 || cornerIndex == 2) 2 else 1
                else -> 1
            }
            for (k in 0 until count) {
                val s = p.at(c[cornerIndex])
                val angle = atan2(s.ny, s.nx) + (k - 1) * 0.35f + (rand() - 0.5f) * 0.2f
                val dist = (
                    when (tier.name) {
                        TierName.HERO -> 22f + k * 11f
                        TierName.TILE -> 15f + k * 9f
                        TierName.ICON -> 12f
                        TierName.MINI -> 8f
                    }
                    ) * unit + rand() * 4f * unit
                val size = (
                    when (tier.name) {
                        TierName.HERO -> if (k == 0) 12f else 7f
                        TierName.TILE -> if (k == 0) 7f else 4.5f
                        TierName.ICON -> 4.2f
                        TierName.MINI -> 3f
                    }
                    ) * unit * (0.8f + rand() * 0.4f)
                val cx = s.x + cos(angle) * dist
                val cy = s.y + sin(angle) * dist
                val rot = rand() * PI.toFloat() * 2f
                val raw = arrayOf(
                    floatArrayOf(-1f, -0.35f),
                    floatArrayOf(0.35f, -0.8f),
                    floatArrayOf(1.05f, 0.1f),
                    floatArrayOf(-0.25f, 0.8f),
                )
                val pts = raw.map { xy ->
                    Pt(
                        cx + (xy[0] * cos(rot) - xy[1] * sin(rot)) * size,
                        cy + (xy[0] * sin(rot) + xy[1] * cos(rot)) * size,
                    )
                }
                shards += Shard(
                    pts, cos(angle), sin(angle),
                    when (cornerIndex) {
                        0 -> 0.18f
                        2 -> 0.62f
                        3 -> 0.47f
                        else -> 0.35f
                    },
                    when (tier.name) {
                        TierName.HERO -> 6f * unit
                        TierName.TILE -> 4f * unit
                        else -> 2f * unit
                    },
                )
            }
        }
        return Geometry(lines, shards, p, tier, w, h, r, unit)
    }

    data class Partial(val points: List<Pt>, val widths: FloatArray)

    fun partial(line: Line, f: Float): Partial {
        if (f >= 1f) return Partial(line.points, line.widths)
        val target = line.len * f
        val pts = ArrayList<Pt>()
        val ws = ArrayList<Float>()
        pts += line.points[0]
        ws += line.widths[0]
        for (i in 1 until line.points.size) {
            if (line.dist[i] <= target) {
                pts += line.points[i]
                ws += line.widths[i]
                continue
            }
            val span = (line.dist[i] - line.dist[i - 1]).let { if (it == 0f) 1f else it }
            val t = (target - line.dist[i - 1]) / span
            val a = line.points[i - 1]
            val b = line.points[i]
            pts += Pt(lerp(a.x, b.x, t), lerp(a.y, b.y, t))
            ws += lerp(line.widths[i - 1], line.widths[i], t)
            break
        }
        return Partial(pts, ws.toFloatArray())
    }

    fun ribbon(line: Line, scale: Float, f: Float = 1f, dx: Float = 0f, dy: Float = 0f): Path {
        val part = partial(line, f)
        val path = Path()
        if (part.points.size < 2) return path
        val left = ArrayList<Offset>(part.points.size)
        val right = ArrayList<Offset>(part.points.size)
        for (i in part.points.indices) {
            val a = part.points[max(0, i - 1)]
            val b = part.points[min(part.points.lastIndex, i + 1)]
            val vx = b.x - a.x
            val vy = b.y - a.y
            val n = hypot(vx, vy).let { if (it == 0f) 1f else it }
            var width = part.widths[i] * scale / 2f
            if (f < 1f && i == part.points.lastIndex) width = 0.1f
            val p = part.points[i]
            left += Offset(p.x - vy / n * width + dx, p.y + vx / n * width + dy)
            right += Offset(p.x + vy / n * width + dx, p.y - vx / n * width + dy)
        }
        path.moveTo(left[0].x, left[0].y)
        for (i in 1 until left.size) path.lineTo(left[i].x, left[i].y)
        for (i in right.lastIndex downTo 0) path.lineTo(right[i].x, right[i].y)
        path.close()
        return path
    }

    fun centerline(line: Line, a: Float, b: Float, dx: Float = 0f, dy: Float = 0f): Path {
        fun at(f: Float): Pt {
            val target = clamp(f) * line.len
            for (i in 1 until line.points.size) {
                if (line.dist[i] >= target) {
                    val span = line.dist[i] - line.dist[i - 1]
                    val t = if (span == 0f) 0f else (target - line.dist[i - 1]) / span
                    return Pt(
                        lerp(line.points[i - 1].x, line.points[i].x, t),
                        lerp(line.points[i - 1].y, line.points[i].y, t),
                    )
                }
            }
            return line.points.last()
        }
        val path = Path()
        val start = at(a)
        path.moveTo(start.x + dx, start.y + dy)
        for (i in 1 until line.points.lastIndex) {
            val f = line.dist[i] / line.len
            if (f > a && f < b) path.lineTo(line.points[i].x + dx, line.points[i].y + dy)
        }
        val end = at(b)
        path.lineTo(end.x + dx, end.y + dy)
        return path
    }

    fun lineProgress(line: Line, progress: Float): Float {
        if (progress >= 1f) return 1f
        val span = (line.end - line.start).let { if (it == 0f) 1f else it }
        return outCubic(clamp((progress - line.start) / span))
    }

    fun drawIdle(
        scope: DrawScope,
        geo: Geometry,
        colors: RiftResumePalette,
        progress: Float,
        focus: Float,
        timeSec: Float,
        phase: Float,
        reduced: Boolean,
        pulseEnabled: Boolean,
        originX: Float,
        originY: Float,
        closing: Boolean,
    ) = with(scope) {
        if (progress <= 0.0001f) return
        val appear = if (closing) clamp(progress * 1.8f) else 1f
        val breathe = if (reduced) 0.55f else 0.5f - 0.5f * cos((timeSec / 4f + phase * 0.07f) * PI.toFloat() * 2f)
        val glowAlpha = clamp(0.40f + 0.18f * breathe + 0.40f * focus) * appear
        val edgeAlpha = (0.65f + 0.15f * breathe) * appear
        val dark = Color(0xFF0D0B10)
        val chipFill = Color(0xFF242028)

        drawSeep(geo, colors.Energy, appear, breathe, focus, originX, originY)

        val glowPath = Path()
        val darkPath = Path()
        val basePath = Path()
        val edgePath = Path()
        val widePath = Path()
        val corePath = Path()
        for (line in geo.lines) {
            val f = lineProgress(line, progress)
            if (f <= 0.001f) continue
            darkPath.addPath(ribbon(line, 2.25f, f, originX, originY))
            glowPath.addPath(ribbon(line, 2.8f, f, originX, originY))
            basePath.addPath(ribbon(line, 1f, f, originX, originY))
            edgePath.addPath(ribbon(line, if (line.kind == "main") 0.38f else 0.3f, f, originX, originY))
            widePath.addPath(ribbon(line, 1.65f, f, originX, originY))
            corePath.addPath(ribbon(line, if (line.kind == "main") 0.52f else 0.34f, f, originX, originY))
        }
        drawPath(darkPath, dark.copy(alpha = 0.90f * appear))
        drawGlow(glowPath, colors.Energy, glowAlpha, geo.tier.blur)
        drawPath(basePath, colors.Energy.copy(alpha = appear))
        drawPath(edgePath, colors.Edge.copy(alpha = edgeAlpha))
        if (focus > 0.001f) {
            drawPath(widePath, colors.Energy.copy(alpha = focus * appear))
            drawPath(corePath, colors.Hot.copy(alpha = focus * appear))
        }

        geo.shards.forEachIndexed { i, shard ->
            val a = if (progress >= 1f) 1f else outCubic(clamp((progress - shard.start) / 0.3f))
            val move = shard.move * focus - (1f - a) * 5f * geo.unit
            val drift = if (reduced) 0f else sin(timeSec * PI.toFloat() / 2f + i) * 0.7f * geo.unit
            val path = Path()
            shard.pts.forEachIndexed { index, pt ->
                val x = pt.x + shard.dx * (move + drift) + originX
                val y = pt.y + shard.dy * (move + drift) + originY
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val alpha = a * (0.55f + 0.4f * focus) * appear
            drawPath(path, chipFill.copy(alpha = alpha))
            drawPath(path, colors.Edge.copy(alpha = alpha), style = Stroke(geo.tier.chipStroke, join = StrokeJoin.Miter))
        }

        if (!reduced && pulseEnabled && progress >= 0.999f) {
            val period = 4f
            val local = ((timeSec + phase) % period + period) % period
            val duration = 1.5f
            if (local < duration) {
                val mains = geo.lines.filter { it.kind == "main" }
                if (mains.isNotEmpty()) {
                    val cycle = kotlin.math.floor((timeSec + phase) / period).toInt()
                    val line = mains[((cycle % mains.size) + mains.size) % mains.size]
                    val u = local / duration
                    val head = inOut(u)
                    val tail = max(0f, head - 0.38f)
                    val pulse = centerline(line, tail, head, originX, originY)
                    val alpha = sin(PI.toFloat() * u)
                    drawGlowStroke(pulse, colors.Energy, geo.tier.width * 2.8f, alpha * (0.6f + 0.3f * focus) * appear, geo.tier.blur)
                    drawPath(
                        pulse,
                        colors.Hot.copy(alpha = alpha * (0.75f + 0.25f * focus) * appear),
                        style = Stroke(max(1.1f * geo.unit, geo.tier.width * 0.38f), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val end = pointOn(line, head)
                    drawCircle(
                        colors.Hot.copy(alpha = alpha * appear),
                        max(1.2f * geo.unit, geo.tier.width * 0.48f),
                        Offset(end.x + originX, end.y + originY),
                    )
                }
            }
        }
    }

    fun DrawScope.drawSeep(
        geo: Geometry,
        accent: Color,
        appear: Float,
        breathe: Float,
        focus: Float,
        ox: Float,
        oy: Float,
    ) {
        val seep = appear * (0.16f + 0.10f * breathe + 0.74f * focus)
        val edge = appear * focus * 0.85f
        if (seep <= 0.001f && edge <= 0.001f) return
        val clip = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    ox, oy, ox + geo.w, oy + geo.h,
                    androidx.compose.ui.geometry.CornerRadius(geo.radius, geo.radius),
                ),
            )
        }
        clipPath(clip) {
            if (seep > 0.001f) {
                fun blob(cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float, fade: Float) {
                    drawOval(
                        brush = androidx.compose.ui.graphics.Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to accent.copy(alpha = alpha * seep),
                                fade to Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = max(rx, ry),
                        ),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                    )
                }
                blob(ox, oy, geo.w * 0.15f, geo.h * 0.65f, 0.40f, 0.75f)
                blob(ox + geo.w, oy + geo.h * 0.12f, geo.w * 0.18f, geo.h * 0.60f, 0.36f, 0.78f)
                blob(ox + geo.w * 0.94f, oy + geo.h, geo.w * 0.18f, geo.h * 0.65f, 0.38f, 0.75f)
                blob(ox, oy + geo.h * 0.92f, geo.w * 0.16f, geo.h * 0.60f, 0.30f, 0.75f)
            }
            if (edge > 0.001f) {
                val inset = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            ox, oy, ox + geo.w, oy + geo.h,
                            androidx.compose.ui.geometry.CornerRadius(geo.radius, geo.radius),
                        ),
                    )
                }
                drawGlowStroke(inset, accent, 8f * geo.unit, 0.35f * edge, 70f * geo.unit)
            }
        }
    }

    /**
     * SVG feGaussianBlur stdDeviation is a Gaussian sigma. Android's
     * BlurMaskFilter takes a radius, and Skia converts that radius with
     * sigma = 0.57735 * radius + 0.5. Pass the prototype sigma through
     * this so the crack glow matches the filter.
     */
    fun maskRadius(sigma: Float): Float =
        ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.35f)

    fun DrawScope.drawGlow(path: Path, color: Color, alpha: Float, blur: Float) {
        if (alpha <= 0.001f) return
        if (blur > 0.4f && Build.VERSION.SDK_INT >= 31) {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color.copy(alpha = alpha).toArgb()
                    style = android.graphics.Paint.Style.FILL
                    maskFilter = BlurMaskFilter(maskRadius(blur), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            }
        } else {
            drawPath(path, color.copy(alpha = alpha * 0.55f))
            drawPath(path, color.copy(alpha = alpha * 0.22f), style = Stroke(width = blur * 1.6f))
        }
    }

    fun DrawScope.drawGlowStroke(path: Path, color: Color, width: Float, alpha: Float, blur: Float) {
        if (alpha <= 0.001f) return
        if (blur > 0.4f && Build.VERSION.SDK_INT >= 31) {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color.copy(alpha = alpha).toArgb()
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = width
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                    maskFilter = BlurMaskFilter(maskRadius(blur), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            }
        } else {
            drawPath(path, color.copy(alpha = alpha * 0.45f), style = Stroke(width * 1.8f, cap = StrokeCap.Round))
            drawPath(path, color.copy(alpha = alpha), style = Stroke(width, cap = StrokeCap.Round))
        }
    }

    fun pointOn(line: Line, f: Float): Pt {
        val target = clamp(f) * line.len
        for (i in 1 until line.points.size) {
            if (line.dist[i] >= target) {
                val span = line.dist[i] - line.dist[i - 1]
                val t = if (span == 0f) 0f else (target - line.dist[i - 1]) / span
                return Pt(
                    lerp(line.points[i - 1].x, line.points[i].x, t),
                    lerp(line.points[i - 1].y, line.points[i].y, t),
                )
            }
        }
        return line.points.last()
    }

    fun rng(seed: String): () -> Float {
        var a = 0
        for (c in seed) {
            a = (a * 31 + c.code)
        }
        return {
            a += 0x6D2B79F5
            var t = a xor (a ushr 15)
            t *= (1 or a)
            t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
            ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
        }
    }

    fun clamp(v: Float, a: Float = 0f, b: Float = 1f) = max(a, min(b, v))
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    fun outCubic(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
    fun inOut(t: Float) = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
}
