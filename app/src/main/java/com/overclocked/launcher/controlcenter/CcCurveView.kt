package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

// SVG mapping from the mockup: 40..90 °C → x 40..460, 0..100 % → y 240..30 (viewBox 500x280).
private fun vx(t: Float) = 40f + (t - 40f) * 8.4f
private fun vy(p: Float, vh: Float = 280f) = (vh - 40f) - p * (vh - 70f) / 100f
/** v0.2.5: the viewBox keeps the mockup's 500 width; a taller chart extends the plot height (text stays the same size). */
private fun viewH(w: Float, h: Float) = maxOf(280f, h / (w / 500f))

/** Linear interpolation on the curve (the rule the fan would follow). */
fun curvePercent(points: List<CurvePoint>, temp: Int): Int {
    if (points.isEmpty()) return 0
    if (temp >= 90) return 100
    if (temp <= points.first().temp) return points.first().pct
    points.zipWithNext().forEach { (a, b) ->
        if (temp in a.temp..b.temp) return (a.pct + (b.pct - a.pct) * (temp - a.temp).toFloat() / (b.temp - a.temp)).roundToInt()
    }
    return points.last().pct
}

@Composable
fun ColumnScope.CurveView(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val cfg = ui.config
    val follow = cfg.curveFollow
    // header (.ph.only-curve)
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(bottom = 6.dp).ccClick(6.dp) { a.backFromCurve() }, verticalAlignment = Alignment.CenterVertically) {
                CcIcon(CcIcons.Chev, accent, 16.dp)
                Spacer(Modifier.width(6.dp))
                Text("Control Center", style = sans(13f, 800, accent))
            }
            Text("Fan curve", style = riftTitle(26f, 800, Cc.Ink, 1.1f))
            Spacer(Modifier.height(4.dp))
            val f = when (follow) {
                CurveFollow.CPU -> "Follows the CPU temperature."
                CurveFollow.GPU -> "Follows the GPU temperature."
                CurveFollow.HOTTEST -> "Follows the hottest of CPU and GPU."
            }
            Text("Saved to the Balanced preset. $f", style = sans(12.5f, 600, Cc.Muted))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Box(Modifier.size(8.dp).glow(accent.copy(alpha = 0.35f), 6.dp).background(accent, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(ui.clock, style = mono(12f, 600, Cc.Muted))
        }
    }
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        CurveCard(ui, a, Modifier.weight(1.45f).fillMaxHeight())
        ProfilesCard(ui, a, Modifier.weight(0.9f).fillMaxHeight())
    }
    ui.message?.let { Text(it, style = sans(12f, 700, Cc.Warn), modifier = Modifier.padding(top = 8.dp), maxLines = 2) }
}

@Composable
internal fun CurveFooter(a: CcActions) {
    HintRow(
        listOf(Triple("B", Cc.Bad, "Back"), Triple("X", Cc.Blue, "Reset curve"), Triple("A", Cc.Ok, "Save to Balanced"))
    ) { g -> when (g) { "B" -> a.backFromCurve(); "X" -> a.curveReset(); "A" -> a.curveSave() } }
}

private val CardShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurveCard(ui: CcUi, a: CcActions, modifier: Modifier) {
    val accent = ui.accent
    val pts = ui.config.curve
    val sel = ui.curveSel.coerceIn(0, pts.lastIndex)
    val s = ui.stats
    val follow = ui.config.curveFollow
    val (who, temp) = when (follow) {
        CurveFollow.CPU -> "CPU" to s.cpuTemp
        CurveFollow.GPU -> "GPU" to s.gpuTemp
        CurveFollow.HOTTEST -> {
            val c = s.cpuTemp ?: -1; val g = s.gpuTemp ?: -1
            if (c < 0 && g < 0) "CPU" to null else if (c >= g) "CPU" to c else "GPU" to g
        }
    }
    Column(
        modifier.background(Cc.Card2.copy(alpha = 0.55f), CardShape).border(1.dp, Cc.Line, CardShape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)
    ) {
        Kicker("Temperature to fan speed", accent, "Applying · coming soon", Modifier.padding(bottom = 0.dp))
        val tm = rememberTextMeasurer()
        Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().weight(1f).heightIn(min = 200.dp)
                .background(Cc.Track, RoundedCornerShape(14.dp))
                .border(1.dp, Cc.Line, RoundedCornerShape(14.dp))
        ) {
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(pts) {
                        fun toView(o: Offset): Offset {
                            val k = min(size.width / 500f, size.height / 280f)
                            val vh = viewH(size.width.toFloat(), size.height.toFloat())
                            val ox = (size.width - 500f * k) / 2; val oy = (size.height - vh * k) / 2
                            return Offset((o.x - ox) / k, (o.y - oy) / k)
                        }
                        fun nearest(v: Offset) = pts.indices.minByOrNull { abs(vx(pts[it].temp.toFloat()) - v.x) } ?: 0
                        fun set(o: Offset) {
                            val v = toView(o); val i = nearest(v)
                            val vh = viewH(size.width.toFloat(), size.height.toFloat())
                            a.curveSelect(i); a.curveSet(i, (((vh - 40f) - v.y) / ((vh - 70f) / 100f)).roundToInt().coerceIn(0, 100))
                        }
                        detectDragGestures(onDragStart = { set(it) }) { ch, _ -> set(ch.position) }
                    }
                    .pointerInput(pts) { detectTapGestures { } }
            ) {
                // grid: lines every 20% both ways (CSS background on .chart)
                for (i in 0 until 5) {
                    drawRect(Color.White.copy(alpha = 0.03f), Offset(0f, size.height * i / 5f), Size(size.width, 1.dp.toPx()))
                    drawRect(Color.White.copy(alpha = 0.03f), Offset(size.width * i / 5f, 0f), Size(1.dp.toPx(), size.height))
                }
                val k = min(size.width / 500f, size.height / 280f)
                val vh = viewH(size.width, size.height)
                val base = vh - 40f
                val ox = (size.width - 500f * k) / 2; val oy = (size.height - vh * k) / 2
                withTransform({ translate(ox, oy); scale(k, k, Offset.Zero) }) {
                    // v0.2.5: text and the marker pill keep their panel size (scaled with the fit), not the viewBox scale.
                    val u = density / k
                    val axis = TextStyle(fontFamily = RiftMonoFont, fontSize = (11f / k).sp, color = Cc.Faint)
                    fun label(t: String, x: Float, baseline: Float, st: TextStyle = axis, center: Boolean = false) {
                        val r = tm.measure(t, st)
                        val w = r.size.width.toFloat()
                        drawText(r, topLeft = Offset(if (center) x - w / 2 else x, baseline - r.firstBaseline))
                    }
                    listOf("40°" to 40f, "50°" to 124f, "60°" to 208f, "70°" to 292f, "80°" to 376f, "90°" to 448f).forEach { (t, x) -> label(t, x, vh - 12f) }
                    listOf("0%" to vy(0f, vh) + 4f, "50%" to vy(50f, vh), "100%" to vy(100f, vh) + 6f).forEach { (t, y) -> label(t, 8f, y) }

                    val p = pts.map { Offset(vx(it.temp.toFloat()), vy(it.pct.toFloat(), vh)) }
                    val path = Path().apply {
                        moveTo(p[0].x, p[0].y)
                        for (i in 0 until p.lastIndex) {
                            val p0 = p.getOrElse(i - 1) { p[i] }; val p1 = p[i]; val p2 = p[i + 1]; val p3 = p.getOrElse(i + 2) { p2 }
                            val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
                            val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
                            cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                        }
                    }
                    val fill = Path().apply { addPath(path); lineTo(p.last().x, base); lineTo(p.first().x, base); close() }
                    val top = p.minOf { it.y }
                    drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0f)), top, base))
                    drawIntoCanvas { c ->
                        val gp = Paint().asFrameworkPaint().apply {
                            isAntiAlias = true; style = android.graphics.Paint.Style.STROKE; strokeWidth = 3.2f
                            strokeCap = android.graphics.Paint.Cap.ROUND
                            color = accent.toArgb()
                            maskFilter = android.graphics.BlurMaskFilter(7f * k, android.graphics.BlurMaskFilter.Blur.NORMAL)
                        }
                        c.nativeCanvas.drawPath(path.asAndroidPath(), gp)
                    }
                    drawPath(path, accent, style = Stroke(3.2f))
                    p.forEachIndexed { i, o ->
                        if (i == sel) {
                            drawCircle(accent, 8f, o); drawCircle(Color.White, 8f, o, style = Stroke(2.5f))
                        } else {
                            drawCircle(Cc.Inner, 7f, o); drawCircle(Color.White, 7f, o, style = Stroke(2.5f))
                        }
                    }
                    if (temp != null) {
                        val mx = vx(temp.coerceIn(40, 90).toFloat())
                        drawLine(Cc.Warn.copy(alpha = 0.85f), Offset(mx, 8f + 16f * u), Offset(mx, base), 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                        drawRoundRect(Cc.Warn, Offset(mx - 42f * u, 8f), Size(84f * u, 18f * u), CornerRadius(9f * u))
                        val st = TextStyle(fontFamily = RiftBodyFont, fontSize = (10f / k).sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = Color(0xFF121116))
                        label("$who $temp°", mx, 8f + 13f * u, st, center = true)
                    }
                }
            }
        }
        val sp = pts[sel]
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note(accent, "Now ", "${sp.pct}% fan", " at ${sp.temp}°")
            Note(accent, "Hold target ", "${sp.temp} C", "")
            Note(accent, "At 90 C the fan always runs at 100%", "", "")
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pts.forEachIndexed { i, pt ->
                Column(
                    Modifier.weight(1f)
                        .background(Cc.SegBg, RoundedCornerShape(12.dp))
                        .border(1.dp, if (i == sel) accent.copy(alpha = 0.55f) else Cc.Line, RoundedCornerShape(12.dp))
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (e.key) {
                                Key.DirectionUp -> { a.curveSelect(i); a.curveSet(i, (pt.pct + 2).coerceAtMost(100)); true }
                                Key.DirectionDown -> { a.curveSelect(i); a.curveSet(i, (pt.pct - 2).coerceAtLeast(0)); true }
                                else -> false
                            }
                        }
                        .ccClick(12.dp) { a.curveSelect(i) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${pt.temp}°", style = mono(11f, 600, accent))
                    Text("${pt.pct}%", style = riftTitle(16f, 800, Cc.Ink))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Follow", style = sans(12f, 700, Cc.Muted), modifier = Modifier.padding(end = 6.dp))
            Spacer(Modifier.width(8.dp))
            TinySeg(CurveFollow.entries.map { it.label }, follow.ordinal, accent, Modifier.weight(1f)) { a.follow(CurveFollow.entries[it]) }
        }
    }
}

@Composable
private fun Note(accent: Color, pre: String, bold: String, post: String) {
    Text(
        buildAnnotatedString {
            append(pre)
            if (bold.isNotEmpty()) withStyle(SpanStyle(color = accent)) { append(bold) }
            append(post)
        },
        style = sans(12f, 700, Cc.Ink),
        modifier = Modifier.background(Cc.SegBg, Pill).border(1.dp, Cc.Line, Pill).padding(horizontal = 11.dp, vertical = 6.dp),
    )
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color = Color.White) {
    Text(
        text.uppercase(), style = mono(9f, 600, fg, 0.1f),
        modifier = Modifier.background(bg, Pill).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun ProfilesCard(ui: CcUi, a: CcActions, modifier: Modifier) {
    val accent = ui.accent
    Column(
        modifier.background(Cc.Card2.copy(alpha = 0.55f), CardShape).border(1.dp, Cc.Line, CardShape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)
    ) {
        Kicker("Presets", accent, modifier = Modifier.padding(bottom = 0.dp))
        Preset.entries.forEach { p ->
            val on = ui.config.preset == p
            val sh = RoundedCornerShape(14.dp)
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth()
                    .then(if (on) Modifier.glow(accent.copy(alpha = 0.18f), 16.dp, sh) else Modifier)
                    .background(if (on) accent.copy(alpha = 0.12f) else Cc.SegBg, sh)
                    .border(1.dp, if (on) accent.copy(alpha = 0.55f) else Cc.Line, sh)
                    .ccClick(14.dp) { a.preset(p) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.label, style = sans(14f, 800))
                    Spacer(Modifier.height(2.dp))
                    Text(p.summary, style = sans(11.5f, 600, Cc.Muted))
                }
                if (on) Badge("Active", accent)
            }
        }
        Column(Modifier.padding(top = 14.dp)) {
            Kicker("Per-game auto switch", accent, modifier = Modifier.padding(bottom = 0.dp))
            ui.config.games.forEach { g ->
                val preset = Preset.entries.firstOrNull { it.name == g.preset } ?: Preset.BALANCED
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth()
                        .background(Cc.SegBg, RoundedCornerShape(12.dp))
                        .border(1.dp, Cc.Line, RoundedCornerShape(12.dp))
                        .ccClick(12.dp) { a.gamePreset(g.pkg) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(32.dp).background(Color(g.iconColor), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text(g.badge, style = sans(10f, 800, Color.White))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(g.name, style = sans(13f, 800), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(g.subtitle, style = sans(11f, 600, Cc.Muted), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    if (preset == Preset.BALANCED) Badge(preset.label, Cc.OrbOff, Cc.Ink) else Badge(preset.label, accent)
                }
            }
            Text(
                "Add a game profile", style = sans(12.5f, 700, accent),
                modifier = Modifier.padding(top = 12.dp).ccClick(6.dp) { a.addGameProfile() },
            )
        }
    }
}
