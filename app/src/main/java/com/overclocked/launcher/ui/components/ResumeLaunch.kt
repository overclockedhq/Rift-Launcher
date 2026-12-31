package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.overclocked.launcher.data.ResumeMath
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

internal object ResumeLaunch {
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val Split = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
    val Expand = CubicBezierEasing(0.42f, 0f, 0.3f, 1f)
    val Reveal = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val FloodEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val VanishEase = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

    fun phase(ms: Float, start: Float, end: Float, easing: androidx.compose.animation.core.Easing): Float =
        easing.transform(((ms - start) / (end - start)).coerceIn(0f, 1f))

    data class Anchor(val d: Float, val n: Float, val t: Float)

    data class Bridge(
        val line: SplitEdgeFracture.Line,
        val anchors: List<Anchor>,
        val delay: Float,
    )

    data class Prepared(
        val geo: SplitEdgeFracture.Geometry,
        val anchors: List<List<Anchor>>,
        val bridges: List<Bridge>,
        val shardAnchors: List<Anchor>,
        val shardCenters: List<Offset>,
    )

    fun prepare(geo: SplitEdgeFracture.Geometry, seed: String): Prepared {
        val samples = sample(geo.perimeter)
        val anchors = geo.lines.map { line -> line.points.map { project(geo.perimeter, samples, it) } }
        val bridges = bridges(geo, seed, samples)
        val centers = geo.shards.map { shard ->
            Offset(
                shard.pts.map { it.x }.average().toFloat(),
                shard.pts.map { it.y }.average().toFloat(),
            )
        }
        val shardAnchors = centers.map { c ->
            project(geo.perimeter, samples, SplitEdgeFracture.Pt(c.x, c.y))
        }
        return Prepared(geo, anchors, bridges, shardAnchors, centers)
    }

    private fun sample(p: SplitEdgeFracture.Perimeter): List<SplitEdgeFracture.Sample> {
        val count = kotlin.math.ceil(p.total / 10f).toInt().coerceAtLeast(8)
        return (0..count).map { k ->
            val d = p.total * k / count
            val s = p.at(d)
            SplitEdgeFracture.Sample(s.x, s.y, s.nx, s.ny, d)
        }
    }

    private fun project(
        p: SplitEdgeFracture.Perimeter,
        samples: List<SplitEdgeFracture.Sample>,
        pt: SplitEdgeFracture.Pt,
    ): Anchor {
        var best = pt.d
        if (pt.d == 0f && pt.normal == 0f) {
            var score = Float.POSITIVE_INFINITY
            for (i in 0 until samples.lastIndex) {
                val a = samples[i]
                val b = samples[i + 1]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val f = SplitEdgeFracture.clamp(((pt.x - a.x) * dx + (pt.y - a.y) * dy) / (dx * dx + dy * dy).coerceAtLeast(0.0001f))
                val x = a.x + dx * f - pt.x
                val y = a.y + dy * f - pt.y
                val s = x * x + y * y
                if (s < score) {
                    score = s
                    best = SplitEdgeFracture.lerp(a.d, b.d, f)
                }
            }
        }
        val q = p.at(best)
        val dx = pt.x - q.x
        val dy = pt.y - q.y
        return Anchor(best, dx * q.nx + dy * q.ny, -dx * q.ny + dy * q.nx)
    }

    private fun bridges(
        geo: SplitEdgeFracture.Geometry,
        seed: String,
        samples: List<SplitEdgeFracture.Sample>,
    ): List<Bridge> {
        val n = 240
        val covered = BooleanArray(n)
        val total = geo.perimeter.total
        for (line in geo.lines.filter { it.kind == "main" }) {
            val a = line.points.first().d
            val b = line.points.last().d
            val lo = min(a, b)
            val hi = max(a, b)
            for (k in 0 until n) {
                val d = total * (k + 0.5f) / n
                for (off in floatArrayOf(-total, 0f, total)) {
                    if (d + off in lo..hi) covered[k] = true
                }
            }
        }
        val rand = SplitEdgeFracture.rng(seed + "launch")
        var first = covered.indexOfFirst { it }
        if (first < 0) first = 0
        val out = ArrayList<Bridge>()
        val run = ArrayList<Int>()
        fun closeRun() {
            if (run.isEmpty()) return
            val a = (run.first() - 1) * total / n
            val b = (run.last() + 2) * total / n
            val steps = max(3, kotlin.math.ceil((b - a) / geo.tier.step).toInt())
            val pts = ArrayList<SplitEdgeFracture.Pt>()
            for (k in 0..steps) {
                val f = k / steps.toFloat()
                val d = SplitEdgeFracture.lerp(a, b, f)
                val q = geo.perimeter.at(d)
                val normal = if (k == 0 || k == steps) 0f
                else (if (k % 2 != 0) 1f else -1f) * geo.tier.amp * (0.6f + rand() * 0.9f) +
                    sin(PI.toFloat() * f) * geo.tier.amp * 0.8f
                pts += SplitEdgeFracture.Pt(q.x + q.nx * normal, q.y + q.ny * normal, q.nx, q.ny, d, normal)
            }
            val line = makeLine(pts, geo.tier.width * 0.85f, geo.unit)
            val anchors = pts.map { project(geo.perimeter, samples, it) }
            val center = ((a + b) / 2f % total + total) % total
            val delay = 40f + 70f * min(center, total - center) / (total / 2f)
            out += Bridge(line, anchors, delay)
            run.clear()
        }
        for (j in 1..n) {
            val k = (first + j) % n
            if (!covered[k]) run += if (k < first) k + n else k else closeRun()
        }
        closeRun()
        return out
    }

    private fun makeLine(points: List<SplitEdgeFracture.Pt>, width: Float, unit: Float): SplitEdgeFracture.Line {
        val dist = FloatArray(points.size)
        for (i in 1 until points.size) {
            dist[i] = dist[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val len = dist.lastOrNull()?.coerceAtLeast(0.0001f) ?: 1f
        val widths = FloatArray(points.size) { i ->
            if (i == 0 || i == points.lastIndex) 0.15f * unit
            else width * sin(PI.toFloat() * dist[i] / len).pow(0.65f)
        }
        return SplitEdgeFracture.Line(points, widths, dist, len, 0f, 1f, "main", width)
    }

    fun mapDistance(d: Float, a: SplitEdgeFracture.Perimeter, b: SplitEdgeFracture.Perimeter): Float {
        var dist = ((d % a.total) + a.total) % a.total
        for (c in 0 until 4) {
            if (dist <= a.corners[c + 1] || c == 3) {
                val span = (a.corners[c + 1] - a.corners[c]).let { if (it == 0f) 1f else it }
                val f = (dist - a.corners[c]) / span
                return SplitEdgeFracture.lerp(b.corners[c], b.corners[c + 1], f)
            }
        }
        return 0f
    }

    fun veilBrush(accent: Color, w: Float, h: Float): Brush {
        val c0 = lerp(Color(0xFFE8DFE5), accent, 0.64f)
        val c1 = lerp(Color(0xFF241A26), accent, 0.76f)
        val c2 = lerp(Color(0xFF1C151F), accent, 0.45f)
        val c3 = lerp(Color(0xFF151119), accent, 0.20f)
        return Brush.radialGradient(
            colorStops = arrayOf(0f to c0, 0.25f to c1, 0.59f to c2, 1f to c3),
            center = Offset(w * 0.50f, h * 0.46f),
            radius = max(w * 0.72f, h * 0.78f),
        )
    }

    fun draw(
        scope: DrawScope,
        ms: Float,
        colors: RiftResumePalette,
        prepared: Prepared,
        start: Rect,
        screen: Size,
        unit: Float,
        focus0: Float,
        home: ImageBitmap?,
        art: ImageBitmap?,
        reduced: Boolean,
        revealApp: Boolean,
    ) = with(scope) {
        if (reduced) {
            home?.let { drawImage(it, dstSize = IntSize(screen.width.roundToInt(), screen.height.roundToInt())) }
            val a = phase(ms, 0f, ResumeMath.REDUCED_MS.toFloat(), FloodEase)
            if (revealApp) drawRect(Color(0xFF121116).copy(alpha = a))
            drawRect(veilBrush(colors.Energy, screen.width, screen.height), alpha = if (revealApp) 0f else a * 0.15f)
            return
        }
        val geo = prepared.geo
        val flare = phase(ms, 0f, 150f, Out)
        val split = phase(ms, 120f, 340f, Split)
        val ex = phase(ms, 210f, 580f, Expand)
        val homeT = phase(ms, 0f, 420f, Split)
        val flood = phase(ms, 330f, 600f, FloodEase)
        val vanish = phase(ms, 470f, 630f, VanishEase)
        val veilIn = phase(ms, 560f, 620f, SplitEdgeFracture.let { e ->
            androidx.compose.animation.core.Easing { u -> SplitEdgeFracture.inOut(u) }
        })
        val press = sin(PI.toFloat() * SplitEdgeFracture.clamp(ms / 220f)) * 0.006f
        var x = SplitEdgeFracture.lerp(start.left, 0f, ex)
        var y = SplitEdgeFracture.lerp(start.top, 0f, ex)
        var w = SplitEdgeFracture.lerp(start.width, screen.width, ex)
        var h = SplitEdgeFracture.lerp(start.height, screen.height, ex)
        if (press > 0f) {
            x += w * press / 2f
            y += h * press / 2f
            w *= 1f - press
            h *= 1f - press
        }
        val s0 = if (geo.w > 0f) start.width / geo.w else 1f
        val radius = SplitEdgeFracture.lerp(geo.radius * s0, 0f, ex)

        home?.let { drawFrozenHome(it, screen, homeT, unit) }
        drawRect(Color(0xFF0C0A10), alpha = 0.64f * homeT)

        val card = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    x, y, x + w, y + h,
                    androidx.compose.ui.geometry.CornerRadius(radius, radius),
                ),
            )
        }
        clipPath(card) {
            val cover = art ?: home
            if (cover != null) {
                val src = if (art != null) {
                    null
                } else {
                    android.graphics.Rect(
                        start.left.roundToInt().coerceAtLeast(0),
                        start.top.roundToInt().coerceAtLeast(0),
                        start.right.roundToInt().coerceAtMost(cover.width),
                        start.bottom.roundToInt().coerceAtMost(cover.height),
                    )
                }
                if (src != null && src.width() > 0 && src.height() > 0) {
                    drawImage(
                        cover,
                        srcOffset = IntOffset(src.left, src.top),
                        srcSize = IntSize(src.width(), src.height()),
                        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                    )
                } else {
                    drawImage(
                        cover,
                        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                    )
                }
            }
            val contentAlpha = 1f - phase(ms, 250f, 510f, androidx.compose.animation.core.Easing { SplitEdgeFracture.inOut(it) })
            if (cover != null && contentAlpha < 1f) {
                drawRect(Color(0xFF17151C).copy(alpha = 1f - contentAlpha), topLeft = Offset(x, y), size = Size(w, h))
            }
            if (contentAlpha > 0.001f) {
                val seepGeo = SplitEdgeFracture.Geometry(
                    geo.lines, geo.shards, geo.perimeter, geo.tier, w, h, radius, unit,
                )
                with(SplitEdgeFracture) {
                    drawSeep(seepGeo, colors.Energy, contentAlpha, 0.55f, focus0, x, y)
                }
            }
            val edgeOpacity = flare * (1f - flood * 0.35f)
            if (edgeOpacity > 0.01f) {
                drawInsetEdge(
                    x, y, w, h, radius,
                    colors.Energy,
                    blurPx = SplitEdgeFracture.lerp(35f, 150f, ex) * unit,
                    spreadPx = SplitEdgeFracture.lerp(2f, 100f, flood) * unit,
                    mix = 0.25f + 0.55f * split,
                    opacity = edgeOpacity,
                )
            }
            if (flood > 0f) {
                drawFlood(colors.Energy, x, y, w, h, flood)
            }
        }

        val mappedPerimeter = SplitEdgeFracture.perimeter(w, h, max(0.01f, radius))
        val endThickness = (6.2f * unit) / geo.tier.width * 1.12f
        val th = SplitEdgeFracture.lerp(s0, max(s0, endThickness), ex.pow(0.65f))
        fun map(anchor: Anchor, extra: Float = 0f): Offset {
            val q = mappedPerimeter.at(mapDistance(anchor.d, geo.perimeter, mappedPerimeter))
            val n = anchor.n * th + extra
            return Offset(
                x + q.x + q.nx * n - q.ny * anchor.t * th,
                y + q.y + q.ny * n + q.nx * anchor.t * th,
            )
        }
        fun mappedLine(line: SplitEdgeFracture.Line, anchors: List<Anchor>, f: Float): SplitEdgeFracture.Line {
            val part = SplitEdgeFracture.partial(line, f)
            val mapped = part.points.mapIndexed { index, _ ->
                val anchor = if (index < anchors.size && f >= 1f) anchors[index] else anchors[min(index, anchors.lastIndex)]
                val o = map(anchor)
                SplitEdgeFracture.Pt(o.x, o.y)
            }
            val dist = FloatArray(mapped.size)
            for (i in 1 until mapped.size) {
                dist[i] = dist[i - 1] + hypot(mapped[i].x - mapped[i - 1].x, mapped[i].y - mapped[i - 1].y)
            }
            val len = dist.lastOrNull()?.coerceAtLeast(0.0001f) ?: 1f
            val widths = FloatArray(part.widths.size) { i -> part.widths[i] * th }
            return SplitEdgeFracture.Line(mapped, widths, dist, len, line.start, line.end, line.kind, line.width * th)
        }

        val opening = 1f + 1.35f * split
        val crackAlpha = 1f - vanish
        if (crackAlpha > 0.001f) {
            val dark = Path()
            val glow = Path()
            val base = Path()
            val edge = Path()
            val wide = Path()
            val core = Path()
            val outerLip = Path()
            val innerLip = Path()
            fun addLine(line: SplitEdgeFracture.Line, anchors: List<Anchor>, f: Float, bridge: Boolean) {
                if (f <= 0.001f) return
                val m = mappedLine(line, anchors, f)
                val main = line.kind == "main"
                val width = if (main) opening else 1f + 0.65f * split
                dark.addPath(SplitEdgeFracture.ribbon(m, 2.25f * if (main) 1f + 0.35f * split else 1f + 0.2f * split, 1f))
                glow.addPath(SplitEdgeFracture.ribbon(m, 2.8f + if (main) 2.4f * split else 0f, 1f))
                base.addPath(SplitEdgeFracture.ribbon(m, width, 1f))
                wide.addPath(SplitEdgeFracture.ribbon(m, if (main) 1.65f * (1f + 0.9f * split) else 1.65f * (1f + 0.3f * split), 1f))
                edge.addPath(SplitEdgeFracture.ribbon(m, if (main) 0.38f else 0.3f, 1f))
                core.addPath(SplitEdgeFracture.ribbon(m, if (main) 0.52f * (1f + split) else 0.34f, 1f))
                if (main && split > 0.001f) {
                    val part = SplitEdgeFracture.partial(m, f)
                    val left = ArrayList<SplitEdgeFracture.Pt>(part.points.size)
                    val right = ArrayList<SplitEdgeFracture.Pt>(part.points.size)
                    for (j in part.points.indices) {
                        val p = part.points[j]
                        val a = part.points[max(0, j - 1)]
                        val b = part.points[min(part.points.lastIndex, j + 1)]
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val n = hypot(dx, dy).let { if (it == 0f) 1f else it }
                        val off = part.widths[j] * (0.8f + 1.35f * split)
                        left += SplitEdgeFracture.Pt(p.x - dy / n * off, p.y + dx / n * off)
                        right += SplitEdgeFracture.Pt(p.x + dy / n * off, p.y - dx / n * off)
                    }
                    fun lipLine(pts: List<SplitEdgeFracture.Pt>, scale: Float): SplitEdgeFracture.Line {
                        val dist = FloatArray(pts.size)
                        for (i in 1 until pts.size) {
                            dist[i] = dist[i - 1] + hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
                        }
                        val widths = FloatArray(part.widths.size) { i -> part.widths[i] * scale }
                        return SplitEdgeFracture.Line(pts, widths, dist, dist.lastOrNull()?.coerceAtLeast(0.0001f) ?: 1f, 0f, 1f, "lip", scale)
                    }
                    outerLip.addPath(SplitEdgeFracture.ribbon(lipLine(left, 0.17f), 1f))
                    innerLip.addPath(SplitEdgeFracture.ribbon(lipLine(right, 0.12f), 1f))
                }
            }
            geo.lines.forEachIndexed { i, line ->
                addLine(line, prepared.anchors[i], SplitEdgeFracture.lineProgress(line, 1f), false)
            }
            prepared.bridges.forEach { bridge ->
                val f = phase(ms, bridge.delay, bridge.delay + 160f, Out)
                addLine(bridge.line, bridge.anchors, f, true)
            }
            drawPath(dark, Color(0xFF0D0B10).copy(alpha = 0.90f * crackAlpha))
            val glowAlpha = SplitEdgeFracture.lerp(0.80f, 1f, flare) * crackAlpha
            with(SplitEdgeFracture) { drawGlow(glow, colors.Energy, glowAlpha, geo.tier.blur) }
            drawPath(base, colors.Energy.copy(alpha = crackAlpha))
            drawPath(edge, colors.Edge.copy(alpha = 0.8f * crackAlpha))
            drawPath(wide, colors.Energy.copy(alpha = SplitEdgeFracture.lerp(focus0, 1f, flare) * crackAlpha))
            drawPath(core, colors.Hot.copy(alpha = SplitEdgeFracture.lerp(focus0, 1f, flare) * crackAlpha))
            if (split > 0.001f) {
                drawPath(outerLip, colors.Edge.copy(alpha = 0.65f * split * crackAlpha))
                drawPath(innerLip, colors.Edge.copy(alpha = 0.45f * split * crackAlpha))
            }

            val ru = SplitEdgeFracture.clamp(ms / 250f)
            val ra = sin(PI.toFloat() * ru) * crackAlpha
            if (ra > 0.01f && ru < 1f) {
                geo.lines.filter { it.kind == "main" }.forEachIndexed { i, line ->
                    val head = Out.transform(ru)
                    val tail = SplitEdgeFracture.clamp(head - 0.42f)
                    val m = mappedLine(line, prepared.anchors[geo.lines.indexOf(line)], 1f)
                    val pulse = SplitEdgeFracture.centerline(m, tail, head)
                    with(SplitEdgeFracture) {
                        drawGlowStroke(pulse, colors.Energy, geo.tier.width * th * 5f, ra, geo.tier.blur)
                    }
                    drawPath(pulse, colors.Hot.copy(alpha = ra * 0.95f), style = Stroke(max(1.5f * unit, geo.tier.width * th * 0.85f), cap = StrokeCap.Round))
                }
            }

            geo.shards.forEachIndexed { k, shard ->
                val p = map(prepared.shardAnchors[k])
                val delay = 210f + (k % 3) * 12f
                val fly = phase(ms, delay, 630f, Split)
                val distance = (110f + (k % 4) * 28f) * unit * fly
                val angle = atan2(shard.dy, shard.dx) + (if (k % 2 != 0) -0.18f else 0.18f) * fly
                val cx = p.x + shard.dx * shard.move * focus0 * s0 + cos(angle) * distance
                val cy = p.y + shard.dy * shard.move * focus0 * s0 + sin(angle) * distance
                val rot = (if (k % 2 != 0) 1f else -1f) * (45f + k * 9f) * fly * PI.toFloat() / 180f
                val center = prepared.shardCenters[k]
                val path = Path()
                shard.pts.forEachIndexed { index, q ->
                    val dx = (q.x - center.x) * th
                    val dy = (q.y - center.y) * th
                    val px = cx + dx * cos(rot) - dy * sin(rot)
                    val py = cy + dx * sin(rot) + dy * cos(rot)
                    if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                val chipAlpha = crackAlpha * (1f - phase(ms, 420f + (k % 3) * 15f, 630f, androidx.compose.animation.core.Easing { SplitEdgeFracture.inOut(it) }))
                drawPath(path, Color(0xFF242028).copy(alpha = chipAlpha))
                drawPath(path, colors.Edge.copy(alpha = chipAlpha), style = Stroke(geo.tier.chipStroke * th, join = StrokeJoin.Miter))
            }
        }

        if (veilIn > 0f) {
            drawRect(veilBrush(colors.Energy, screen.width, screen.height), alpha = veilIn)
        }
        val reveal = phase(ms, 650f, 880f, Reveal)
        if (reveal > 0f) {
            drawRect(
                veilBrush(colors.Energy, screen.width, screen.height),
                alpha = (1f - reveal) * veilIn.coerceAtLeast(if (ms >= 620f) 1f else veilIn),
            )
        }
    }

    private fun DrawScope.drawFrozenHome(home: ImageBitmap, screen: Size, homeT: Float, unit: Float) {
        val scale = 1f - 0.035f * homeT
        val dw = (screen.width * scale).roundToInt().coerceAtLeast(1)
        val dh = (screen.height * scale).roundToInt().coerceAtLeast(1)
        val dx = ((screen.width - dw) / 2f).roundToInt()
        val dy = ((screen.height - dh) / 2f).roundToInt()
        val blur = 2f * homeT * unit
        if (blur > 0.05f) {
            val drawn = runCatching {
                drawIntoCanvas { canvas ->
                    val node = android.graphics.RenderNode("diveHome")
                    node.setPosition(dx, dy, dx + dw, dy + dh)
                    node.setRenderEffect(
                        android.graphics.RenderEffect.createBlurEffect(
                            blur, blur, android.graphics.Shader.TileMode.CLAMP,
                        ),
                    )
                    val recording = node.beginRecording(dw, dh)
                    recording.drawBitmap(
                        home.asAndroidBitmap(),
                        null,
                        android.graphics.Rect(0, 0, dw, dh),
                        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
                    )
                    node.endRecording()
                    canvas.nativeCanvas.drawRenderNode(node)
                }
            }.isSuccess
            if (drawn) return
        }
        drawImage(
            home,
            dstOffset = IntOffset(dx, dy),
            dstSize = IntSize(dw, dh),
        )
    }

    private fun DrawScope.drawInsetEdge(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        accent: Color,
        blurPx: Float,
        spreadPx: Float,
        mix: Float,
        opacity: Float,
    ) {
        val inset = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    x, y, x + w, y + h,
                    androidx.compose.ui.geometry.CornerRadius(radius, radius),
                ),
            )
        }
        // CSS box-shadow blur radius is twice the Gaussian sigma.
        val sigma = (blurPx / 2f).coerceAtLeast(0.4f)
        with(SplitEdgeFracture) {
            drawGlowStroke(inset, accent, max(1f, spreadPx * 2f), mix * opacity, sigma)
        }
    }

    private fun DrawScope.drawFlood(accent: Color, x: Float, y: Float, w: Float, h: Float, flood: Float) {
        val inner = 0.45f * (1f - flood)
        drawIntoCanvas { canvas ->
            val checkpoint = canvas.nativeCanvas.saveLayer(x, y, x + w, y + h, null)
            drawRect(
                veilBrush(accent, w, h),
                topLeft = Offset(x, y),
                size = Size(w, h),
                alpha = flood,
            )
            val mask = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.RadialGradient(
                    x + w * 0.5f,
                    y + h * 0.5f,
                    max(w, h) * 0.5f,
                    intArrayOf(
                        android.graphics.Color.argb((flood * 255f).roundToInt().coerceIn(0, 255), 0, 0, 0),
                        android.graphics.Color.BLACK,
                    ),
                    floatArrayOf(inner, 1f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            }
            canvas.nativeCanvas.drawRect(x, y, x + w, y + h, mask)
            canvas.nativeCanvas.restoreToCount(checkpoint)
        }
    }
}
