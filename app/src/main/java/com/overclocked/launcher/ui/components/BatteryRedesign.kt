package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.FinishedPlaySession
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BatteryWidgetDetail(
    widget: HomeWidget,
    samples: List<BatterySample>,
    sessions: List<FinishedPlaySession>,
    wallpaperPath: String?,
    onOpenFullView: () -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    previewSettled: Boolean = false,
    previewFocus: String? = null,
    previewModel: BatteryUiModel? = null,
    previewElapsedMs: Long? = null,
) {
    val live = rememberBatteryUiModel(samples, sessions, active = previewModel == null)
    val model = previewModel ?: live
    val openFocus = remember { FocusRequester() }
    val optionsFocus = remember { FocusRequester() }
    val tab0 = remember { FocusRequester() }
    val tab1 = remember { FocusRequester() }
    val ids = listOf("now", "forecast", "chart", "power", "drain", "charge")
    val req = remember { ids.associateWith { FocusRequester() } }
    var focusedId by remember { mutableStateOf(previewFocus ?: "open") }
    var tab by remember { mutableIntStateOf(if (focusedId in listOf("forecast", "charge", "options", "tab1")) 1 else 0) }
    var cursor by remember { mutableIntStateOf(-1) }
    val reduce = widgetReduceMotion(previewSettled)

    fun requester(id: String) = when (id) {
        "open" -> openFocus
        "options" -> optionsFocus
        "tab0" -> tab0
        "tab1" -> tab1
        else -> req[id]
    }

    val nav = mapOf(
        "tab0" to mapOf(Key.DirectionRight to "tab1", Key.DirectionDown to "open"),
        "tab1" to mapOf(Key.DirectionLeft to "tab0", Key.DirectionDown to "options"),
        "open" to mapOf(Key.DirectionRight to "options", Key.DirectionDown to "now", Key.DirectionUp to "tab0"),
        "options" to mapOf(Key.DirectionLeft to "open", Key.DirectionDown to "forecast", Key.DirectionUp to "tab1"),
        "now" to mapOf(Key.DirectionRight to "forecast", Key.DirectionDown to "chart", Key.DirectionUp to "open"),
        "forecast" to mapOf(Key.DirectionLeft to "now", Key.DirectionDown to "chart", Key.DirectionUp to "options"),
        "chart" to mapOf(Key.DirectionDown to "power", Key.DirectionUp to "now"),
        "power" to mapOf(Key.DirectionRight to "drain", Key.DirectionDown to "drain", Key.DirectionUp to "chart"),
        "drain" to mapOf(Key.DirectionLeft to "power", Key.DirectionRight to "charge", Key.DirectionDown to "charge", Key.DirectionUp to "chart"),
        "charge" to mapOf(Key.DirectionLeft to "drain", Key.DirectionUp to "chart"),
    )

    fun move(dir: Key): Boolean {
        if (focusedId == "chart" && (dir == Key.DirectionLeft || dir == Key.DirectionRight) && model.samples.isNotEmpty()) {
            val base = if (cursor < 0) model.samples.lastIndex else cursor
            cursor = (base + if (dir == Key.DirectionLeft) -1 else 1).coerceIn(0, model.samples.lastIndex)
            return true
        }
        val next = nav[focusedId]?.get(dir) ?: return true
        focusedId = next
        tab = if (next in listOf("tab1", "options", "forecast", "charge")) 1 else 0
        runCatching { requester(next)?.requestFocus() }
        return true
    }

    fun activate() {
        when (focusedId) {
            "open" -> onOpenFullView()
            "options" -> onWidgetOptions()
            "tab0" -> { focusedId = "now"; runCatching { req["now"]?.requestFocus() } }
            "tab1" -> { focusedId = "forecast"; runCatching { req["forecast"]?.requestFocus() } }
        }
    }

    WidgetDetailShell(
        title = "Battery forecast",
        subtitle = "Widget · Page ${widget.page + 1}",
        pageLabel = "Page ${widget.page + 1}",
        tabLeft = "Now",
        tabRight = "Forecast",
        selectedTab = tab,
        onTab = { i ->
            tab = i
            focusedId = if (i == 0) "now" else "forecast"
            runCatching { requester(focusedId)?.requestFocus() }
        },
        preview = { BatteryLivePreview(model, reduce) },
        body = {
            BatteryPanelBody(model, focusedId, req, { focusedId = it }, cursor, reduce, previewElapsedMs)
        },
        hints = listOf(
            WidgetDetailHint("X", "Widget options", WidgetHintX),
            WidgetDetailHint("B", "Back", LocalAccentColor.current),
            WidgetDetailHint("D-pad", if (focusedId == "chart") "Inspect history" else "Navigate", null),
        ),
        footerNote = "Battery",
        wallpaperPath = wallpaperPath,
        onOpenFullView = onOpenFullView,
        onWidgetOptions = onWidgetOptions,
        onDismiss = onDismiss,
        onPreviewKey = { key ->
            when (key) {
                Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> move(key)
                Key.DirectionCenter, Key.Enter, Key.ButtonA -> { activate(); true }
                else -> false
            }
        },
        previewSettled = previewSettled,
        previewFocus = previewFocus,
        openFocus = openFocus,
        optionsFocus = optionsFocus,
        tabLeftFocus = tab0,
        tabRightFocus = tab1,
        focusedId = focusedId,
        onFocusedId = { focusedId = it },
        aHint = when (focusedId) {
            "open" -> "Open full view"
            "options", "tab0", "tab1" -> "Select"
            else -> null
        },
    )
}

@Composable
private fun BoxScope.BatteryLivePreview(model: BatteryUiModel, reduce: Boolean) {
    val accent = batteryWidgetColor(model.level, model.charging)
    val fill = remember { Animatable(if (reduce) 1f else 0f) }
    val count = remember { Animatable(if (reduce) model.level.toFloat() else 0f) }
    var wasCharging by remember { mutableStateOf(model.charging) }
    var plugAt by remember { mutableStateOf(0L) }
    LaunchedEffect(model.charging) {
        if (model.charging != wasCharging) {
            plugAt = android.os.SystemClock.uptimeMillis()
            wasCharging = model.charging
        }
    }
    LaunchedEffect(model.level, reduce) {
        if (reduce) fill.snapTo(1f) else {
            delay(120)
            fill.animateTo(1f, tween(1100, easing = WidgetEase))
        }
    }
    LaunchedEffect(model.level, reduce) {
        if (reduce) count.snapTo(model.level.toFloat())
        else if (count.value == 0f) {
            delay(100)
            count.animateTo(model.level.toFloat(), tween(950, easing = WidgetEase))
        } else count.animateTo(model.level.toFloat(), tween(400, easing = WidgetEase))
    }
    val clock = rememberInfiniteTransition(label = "batt-preview")
    val loop by clock.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "loop",
    )
    val nowMs = if (reduce) 0L else android.os.SystemClock.uptimeMillis()
    val changeAge = if (plugAt == 0L) 10_000L else nowMs - plugAt
    Canvas(
        Modifier
            .align(Alignment.TopStart)
            .padding(top = canvasPx(95f))
            .fillMaxWidth()
            .height(canvasPx(670f)),
    ) {
        val s = size.width / 660f
        val t = if (reduce) 0f else loop * 3.2f
        val l = 143f * s
        val top = 78f * s
        val bw = 354f * s
        val bh = 554f * s
        val r = 34f * s
        val fillProgress = fill.value
        val burst = if (!reduce && model.charging && changeAge in 0..1400) 1f - changeAge / 1400f else 0f
        val mix = if (model.charging) 1f else 0f
        drawRect(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.08f + 0.15f * mix + 0.12f * burst), Color.Transparent),
                center = Offset(320f * s, 390f * s),
                radius = 340f * s,
            ),
        )
        for (i in 0..20) {
            val yy = top + bh - 12f * s - (bh - 24f * s) * i / 20f
            val major = i % 5 == 0
            val lit = i / 20f <= model.level / 100f * fillProgress
            drawLine(
                if (lit) accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f),
                Offset(bw + l + 22f * s, yy),
                Offset(bw + l + 22f * s + (if (major) 17f else 8f) * s, yy),
                if (major) 2f * s else 1f * s,
            )
            if (major) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.parseColor("#A6A2AE")
                        textSize = 12f * s
                        isAntiAlias = true
                    }
                    canvas.nativeCanvas.drawText("${i * 5}", bw + l + 49f * s, yy + 4f * s, paint)
                }
            }
        }
        drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(l + bw / 2f - 57f * s, top - 23f * s), Size(114f * s, 25f * s), CornerRadius(7f * s, 7f * s))
        val outline = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(l, top, l + bw, top + bh, CornerRadius(r, r)))
        }
        drawPath(outline, Color(0xC2121116))
        val inner = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(l + 9f * s, top + 9f * s, l + bw - 9f * s, top + bh - 9f * s, CornerRadius(r - 8f * s, r - 8f * s)))
        }
        clipPath(inner) {
            val level = model.level / 100f * fillProgress
            val innerBottom = top + bh - 9f * s
            val innerTop = top + 9f * s
            val surface = innerBottom - (innerBottom - innerTop) * level
            val amp = if (reduce) 0f else (2.5f + 5.5f * mix + 7f * burst) * fillProgress * s
            fun wave(px: Float, phase: Float): Float {
                val u = (px - l) / bw
                return surface + sin(u * Math.PI.toFloat() * 2f + t * (1f + mix * 1.5f) + phase) * amp +
                    sin(u * Math.PI.toFloat() * 4f - t * 1.3f + phase) * amp * 0.32f
            }
            fun fillWave(phase: Float, brush: Brush) {
                val path = Path()
                path.moveTo(l, top + bh)
                var px = l
                while (px <= l + bw) {
                    path.lineTo(px, wave(px, phase))
                    px += 6f * s
                }
                path.lineTo(l + bw, top + bh)
                path.close()
                drawPath(path, brush)
            }
            fillWave(2.2f, androidx.compose.ui.graphics.SolidColor(accent.copy(alpha = 0.25f + 0.15f * mix)))
            fillWave(0f, Brush.verticalGradient(listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.82f), accent.copy(alpha = 0.48f)), surface, innerBottom))
            if (!reduce && model.charging && changeAge in 0..1200) {
                val p = 1f - (1f - changeAge / 1200f) * (1f - changeAge / 1200f) * (1f - changeAge / 1200f)
                val yy = innerBottom + (surface - innerBottom) * p
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x61FFEBE1), Color.Transparent), yy - 65f * s, yy + 65f * s),
                    topLeft = Offset(l, yy - 65f * s),
                    size = Size(bw, 130f * s),
                )
            }
            if (mix > 0.01f && !reduce) {
                val particles = 38
                for (i in 0 until particles) {
                    val a = ((i * 0.61803398875) % 1.0).toFloat()
                    val b = ((i * 0.41421356237 + 0.17) % 1.0).toFloat()
                    val sp = 0.65f + ((i * 7) % 11) / 15f
                    val rad = (1.1f + ((i * 5) % 7) / 3.5f) * s
                    val ph = (b + t * 0.12f * sp) % 1f
                    val px = l + 22f * s + a * (bw - 44f * s) + sin(t * 1.2f + i) * 9f * s
                    val py = innerBottom - 8f * s + (surface - 35f * s - (innerBottom - 8f * s)) * ph
                    val alpha = sin(Math.PI.toFloat() * ph) * mix * 0.85f
                    drawCircle(if (py > surface) Color(0xFFFFEFE5).copy(alpha = alpha) else accent.copy(alpha = alpha), rad, Offset(px, py))
                }
            }
            val edge = Path()
            var px = l
            var first = true
            while (px <= l + bw) {
                val y = wave(px, 0f)
                if (first) { edge.moveTo(px, y); first = false } else edge.lineTo(px, y)
                px += 6f * s
            }
            drawPath(edge, accent.copy(alpha = 0.95f), style = Stroke(2.5f * s))
            val shown = count.value.roundToInt().toString()
            val numeralSize = (if (model.level == 100) 112f else 142f) * s
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.LEFT
                    textSize = numeralSize
                    typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                }
                val nw = paint.measureText(shown)
                paint.textSize = numeralSize * 0.43f
                val pw = paint.measureText("%")
                val start = l + bw / 2f - (nw + pw + 6f * s) / 2f
                val cy = top + bh * 0.49f
                fun drawNumeral(color: Int) {
                    paint.color = color
                    paint.textSize = numeralSize
                    canvas.nativeCanvas.drawText(shown, start, cy + numeralSize * 0.35f, paint)
                    paint.textSize = numeralSize * 0.43f
                    canvas.nativeCanvas.drawText("%", start + nw + 6f * s, cy + numeralSize * 0.35f, paint)
                }
                drawNumeral(android.graphics.Color.parseColor("#F2F1F5"))
                canvas.nativeCanvas.save()
                val clip = android.graphics.Path()
                clip.moveTo(l, top + bh)
                var cx = l
                while (cx <= l + bw) {
                    clip.lineTo(cx, wave(cx, 0f))
                    cx += 6f * s
                }
                clip.lineTo(l + bw, top + bh)
                clip.close()
                canvas.nativeCanvas.clipPath(clip)
                drawNumeral(android.graphics.Color.parseColor("#171116"))
                canvas.nativeCanvas.restore()
            }
        }
        drawPath(outline, if (mix > 0.1f) accent.copy(alpha = 0.5f + 0.4f * mix) else Color.White.copy(alpha = 0.30f), style = Stroke(2f * s))
        if (burst > 0f) {
            val p = (changeAge / 1400f).coerceIn(0f, 1f)
            drawRoundRect(
                accent.copy(alpha = (1f - p) * 0.65f),
                Offset(l - 8f * s - p * 28f * s, top - 8f * s - p * 28f * s),
                Size(bw + 16f * s + p * 56f * s, bh + 16f * s + p * 56f * s),
                CornerRadius(r + p * 20f * s, r + p * 20f * s),
                style = Stroke(2f * s),
            )
        }
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#B9B6C2")
                textSize = 13f * s
                isAntiAlias = true
            }
            canvas.nativeCanvas.drawText("CURRENT CHARGE", l, 26f * s, paint)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            if (model.charging) paint.color = accent.toArgb()
            canvas.nativeCanvas.drawText(if (model.charging) "POWER CONNECTED" else "ON BATTERY", l + bw, 26f * s, paint)
        }
    }
    Column(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = canvasPx(52f), top = canvasPx(770f), end = canvasPx(52f))
    ) {
        Text(model.stateLabel, style = riftTitle(canvasSp(48f), 600, WidgetText))
        Spacer(Modifier.height(canvasPx(15f)))
        Text(
            when {
                model.full -> "Your handheld is fully charged."
                model.charging -> "Charging. Energy flows in as the battery fills."
                model.watts != null -> "On battery. Your handheld is using ${"%.1f".format(model.watts)}W right now."
                else -> "On battery."
            },
            style = sans(canvasSp(20f), 400, Color(0xFFC5C3CD), 1.5f),
        )
    }
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(canvasPx(76f)).padding(horizontal = canvasPx(52f))
            .drawBehind { drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Battery forecast", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2)))
        Text("LIVE PREVIEW", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2), 0.12f))
    }
}

@Composable
private fun BatteryPanelBody(
    model: BatteryUiModel,
    focusedId: String,
    req: Map<String, FocusRequester>,
    onFocused: (String) -> Unit,
    cursor: Int,
    reduce: Boolean,
    previewElapsedMs: Long? = null,
) {
    val accent = batteryWidgetColor(model.level, model.charging)
    val count = remember { Animatable(if (reduce) model.level.toFloat() else 0f) }
    LaunchedEffect(model.level) {
        if (reduce) count.snapTo(model.level.toFloat())
        else {
            if (count.value == 0f) { delay(100); count.animateTo(model.level.toFloat(), tween(950, easing = WidgetEase)) }
            else count.animateTo(model.level.toFloat(), tween(400))
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(canvasPx(112f))) {
            WidgetFocusWash(focusedId == "now", Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = canvasPx(22f)).widgetRowFocus(req["now"]!!, { onFocused("now") }) {},
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("NOW · LEVEL", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                        Text("CURRENT", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${count.value.roundToInt()}", style = riftTitle(canvasSp(72f), 600, accent))
                        Text("%", style = riftTitle(canvasSp(34f), 600, accent))
                        Spacer(Modifier.width(canvasPx(30f)))
                        Text(model.stateLabel, style = sans(canvasSp(22f), 600, accent))
                    }
                }
            }
            Box(Modifier.width(canvasPx(1f)).fillMaxHeight().background(WidgetLine))
            WidgetFocusWash(focusedId == "forecast", Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    Modifier.fillMaxSize().padding(start = canvasPx(48f), end = canvasPx(22f)).widgetRowFocus(req["forecast"]!!, { onFocused("forecast") }) {},
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (model.charging) "FORECAST · TO FULL" else "FORECAST · TIME LEFT", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                        Text("ESTIMATE", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                    }
                    Text(
                        model.forecastValue,
                        style = riftTitle(canvasSp(if (model.forecastKnown) 52f else 30f), 600, accent),
                        maxLines = 2,
                    )
                    Text(model.forecastShort, style = sans(canvasSp(17f), 400, WidgetMuted), maxLines = 2)
                }
            }
        }
        WidgetFocusWash(focusedId == "chart", Modifier.fillMaxWidth().weight(1f).padding(top = canvasPx(8f))) {
            Column(Modifier.fillMaxSize().widgetRowFocus(req["chart"]!!, { onFocused("chart") }) {}) {
                BatteryChart(model, full = false, cursor = if (focusedId == "chart") cursor else null, reduce = reduce, previewElapsedMs = previewElapsedMs)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(canvasPx(84f)).drawBehind {
                drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
            }
        ) {
            ReadingCell("power", "Power", model.powerText, if (model.charging) "Charging power · 25W scale" else "Power draw · 25W scale", focusedId, req, onFocused, Modifier.weight(1.2f), bar = model.powerFraction, reduce = reduce, accent = accent)
            ReadingCell("drain", "Drain rate", model.drainText, "On-battery periods · last 6 hours", focusedId, req, onFocused, Modifier.weight(1f), accent = accent)
            ReadingCell("charge", "Charge rate", model.chargeText, "Previous charging · last 24 hours", focusedId, req, onFocused, Modifier.weight(1f), accent = accent)
        }
    }
}

@Composable
private fun ReadingCell(
    id: String,
    name: String,
    value: String,
    sub: String,
    focusedId: String,
    req: Map<String, FocusRequester>,
    onFocused: (String) -> Unit,
    modifier: Modifier,
    bar: Float? = null,
    reduce: Boolean = true,
    accent: Color = LocalAccentColor.current,
) {
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(bar) {
        if (!reduce && bar != null) {
            delay(200)
            grow.animateTo(1f, tween(800, easing = WidgetEase))
        }
    }
    WidgetFocusWash(focusedId == id, modifier.fillMaxHeight()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = canvasPx(22f), vertical = canvasPx(12f))
                .widgetRowFocus(req[id]!!, { onFocused(id) }) {},
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name, style = sans(canvasSp(21f), 600, WidgetText))
                Text(value, style = riftTitle(canvasSp(31f), 600, accent))
            }
            if (bar != null) {
                Spacer(Modifier.height(canvasPx(13f)))
                Box(Modifier.fillMaxWidth().height(canvasPx(4f)).background(Color.White.copy(alpha = 0.10f))) {
                    Box(Modifier.fillMaxWidth((bar * grow.value).coerceIn(0f, 1f)).height(canvasPx(4f)).background(accent))
                }
            }
            Spacer(Modifier.height(canvasPx(9f)))
            Text(sub, style = sans(canvasSp(15f), 400, WidgetMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun BatteryChart(
    model: BatteryUiModel,
    full: Boolean,
    cursor: Int?,
    reduce: Boolean,
    modifier: Modifier = Modifier,
    previewElapsedMs: Long? = null,
) {
    val accent = batteryWidgetColor(model.level, model.charging)
    fun chartEase(elapsed: Long, start: Long, dur: Long): Float {
        val t = ((elapsed - start).toFloat() / dur).coerceIn(0f, 1f)
        return 1f - (1f - t) * (1f - t) * (1f - t)
    }
    val reveal = remember(previewElapsedMs, reduce) {
        Animatable(
            when {
                previewElapsedMs != null -> chartEase(previewElapsedMs, 180, 1000)
                reduce -> 1f
                else -> 0f
            },
        )
    }
    val future = remember(previewElapsedMs, reduce) {
        Animatable(
            when {
                previewElapsedMs != null -> chartEase(previewElapsedMs, 1000, 650)
                reduce -> 1f
                else -> 0f
            },
        )
    }
    LaunchedEffect(Unit, previewElapsedMs) {
        if (previewElapsedMs != null) {
            fun ease(t: Float) = 1f - (1f - t.coerceIn(0f, 1f)).let { it * it * it }
            reveal.snapTo(ease((previewElapsedMs - 180L) / 1000f))
            future.snapTo(ease((previewElapsedMs - 1000L) / 650f))
        } else if (!reduce) {
            delay(180)
            reveal.animateTo(1f, tween(1000, easing = WidgetEase))
            future.animateTo(1f, tween(650, easing = WidgetEase))
        }
    }
    val samples = model.samples
    val live = samples + BatterySample(model.nowMs, model.level)
    val minL = (live.minOfOrNull { it.level } ?: model.level) - 5
    val maxL = (live.maxOfOrNull { it.level } ?: model.level) + 5
    var low = minL.coerceAtLeast(0)
    var high = maxL.coerceAtMost(100)
    if (model.charging) high = 100
    if (high - low < 10) {
        high = (low + 10).coerceAtMost(100)
        low = (high - 10).coerceAtLeast(0)
    }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = canvasPx(20f)), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("BATTERY LEVEL · RECENT", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(18f))) {
                Text("On battery", style = sans(canvasSp(14f), 500, WidgetMuted))
                Text("Charging", style = sans(canvasSp(14f), 500, accent))
                Text("Forecast", style = sans(canvasSp(14f), 500, WidgetMuted))
                if (model.sessions.isNotEmpty()) Text("Game session", style = sans(canvasSp(14f), 500, WidgetMuted))
            }
        }
        val chartClock = rememberInfiniteTransition(label = "chart")
        val chartLoop by chartClock.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "shimmer")
        val pulseLoop by chartClock.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(if (model.charging) 1600 else 2800, easing = LinearEasing), RepeatMode.Restart),
            label = "pulse",
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = canvasPx(8f)),
        ) {
            val protoW = if (full) 1816f else 1176f
            val sc = size.width / protoW
            val left = (if (full) 76f else 70f) * sc
            val right = size.width - 30f * sc
            val top = (if (full) 55f else 52f) * sc
            val bottom = size.height - (if (full) 104f else 96f) * sc
            val split = left + (right - left) * if (full) 0.72f else 0.70f
            val startT = live.firstOrNull()?.epochMs ?: model.nowMs
            val endT = model.nowMs.coerceAtLeast(startT + 1)
            fun xOf(t: Long) = left + (t - startT).toFloat() / (endT - startT).toFloat() * (split - left)
            fun yOf(v: Float) = bottom - (v - low).toFloat() / (high - low).coerceAtLeast(1) * (bottom - top)
            fun label(text: String, x: Float, y: Float, sizePx: Float, color: Int, align: android.graphics.Paint.Align = android.graphics.Paint.Align.LEFT) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        this.color = color
                        textSize = sizePx * sc
                        isAntiAlias = true
                        textAlign = align
                    }
                    canvas.nativeCanvas.drawText(text, x, y, paint)
                }
            }
            val muted = android.graphics.Color.parseColor("#8F8D99")
            val text = android.graphics.Color.parseColor("#F2F1F5")
            drawRect(Color.White.copy(alpha = 0.018f), Offset(split, top - 12f * sc), Size(right - split, bottom - top + 12f * sc))
            model.sessions.forEach { session ->
                val a = xOf(session.startedEpochMs.coerceIn(startT, endT))
                val b = xOf(session.endedEpochMs.coerceIn(startT, endT))
                if (b > a) {
                    drawRect(Color.White.copy(alpha = 0.035f), Offset(a, top), Size(b - a, bottom - top))
                    drawLine(Color.White.copy(alpha = 0.28f), Offset(a, bottom + 39f * sc), Offset(a, bottom + 45f * sc), 1.5f * sc)
                    drawLine(Color.White.copy(alpha = 0.28f), Offset(a, bottom + 45f * sc), Offset(b, bottom + 45f * sc), 1.5f * sc)
                    drawLine(Color.White.copy(alpha = 0.28f), Offset(b, bottom + 45f * sc), Offset(b, bottom + 39f * sc), 1.5f * sc)
                    label(session.title, (a + b) / 2f, bottom + 63f * sc, if (full) 16f else 13f, android.graphics.Color.parseColor("#B7B3BF"), android.graphics.Paint.Align.CENTER)
                }
            }
            var tick = ((low + 9) / 10) * 10
            while (tick <= high) {
                val y = yOf(tick.toFloat())
                drawLine(Color.White.copy(alpha = 0.08f), Offset(left, y), Offset(right, y), 1f)
                label("$tick%", left - 16f * sc, y + 4f * sc, 12f, muted, android.graphics.Paint.Align.RIGHT)
                tick += 10
            }
            drawLine(Color.White.copy(alpha = 0.22f), Offset(split, top - 16f * sc), Offset(split, bottom + 8f * sc), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
            val spanH = spanHours(samples)
            label(if (samples.size >= 2) "LAST ${"%.1f".format(spanH)} HOURS" else "RECENT", left, 15f * sc, 12f, muted)
            label("FORECAST", split + 22f * sc, 15f * sc, 12f, accent.toArgb())
            label("Separate time scale", right, bottom - 12f * sc, 11f, android.graphics.Color.parseColor("#777480"), android.graphics.Paint.Align.RIGHT)
            if (live.size >= 2) {
                val pts = live.map { Offset(xOf(it.epochMs), yOf(it.level.toFloat())) }
                val clipW = (split - left) * reveal.value
                drawContext.canvas.save()
                drawContext.canvas.clipRect(left - 2f, 0f, left + clipW, size.height)
                var runStart = 0
                fun flush(end: Int) {
                    if (end - runStart < 1) return
                    val run = pts.subList(runStart, end + 1)
                    val smooth = smoothOffsets(run)
                    val area = Path()
                    smooth.forEachIndexed { i, p -> if (i == 0) area.moveTo(p.x, p.y) else area.lineTo(p.x, p.y) }
                    area.lineTo(smooth.last().x, bottom)
                    area.lineTo(smooth.first().x, bottom)
                    area.close()
                    drawPath(area, Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), Color.Transparent), top, bottom))
                    for (i in 1 until run.size) {
                        val chargingSeg = live[runStart + i].level > live[runStart + i - 1].level
                        val a = run[i - 1]
                        val b = run[i]
                        if (chargingSeg) drawLine(accent.copy(alpha = 0.18f), a, b, 11f * sc, cap = StrokeCap.Round)
                    }
                    for (i in 1 until run.size) {
                        val chargingSeg = live[runStart + i].level > live[runStart + i - 1].level
                        val slice = smooth.subList((i - 1) * 12, i * 12 + 1)
                        val stroke = Path()
                        slice.forEachIndexed { k, p -> if (k == 0) stroke.moveTo(p.x, p.y) else stroke.lineTo(p.x, p.y) }
                        drawPath(
                            stroke,
                            if (chargingSeg) accent else Color(0xFFC4B2B6),
                            style = Stroke(if (full) 3.5f * sc else 3f * sc, cap = StrokeCap.Round),
                        )
                        if (chargingSeg && model.charging && !reduce) {
                            val mid = (runStart + i).toFloat() / live.size
                            if (kotlin.math.abs(mid - chartLoop) < 0.08f) {
                                drawPath(stroke, Color(0xCCFFF1E6), style = Stroke(if (full) 4.5f * sc else 4f * sc, cap = StrokeCap.Round))
                            }
                        }
                    }
                }
                for (i in 1 until live.size) {
                    if (live[i].epochMs - live[i - 1].epochMs > 45 * 60_000L) {
                        flush(i - 1)
                        runStart = i
                    }
                }
                flush(live.lastIndex)
                val plug = live.indices.firstOrNull { it > 0 && live[it].level > live[it - 1].level }
                if (plug != null && plug > 0) {
                    val p = pts[plug - 1]
                    drawCircle(Color(0xFF121116), 5f * sc, p)
                    drawCircle(accent, 5f * sc, p, style = Stroke(2f * sc))
                    if (full) label("PLUGGED IN", p.x + 14f * sc, p.y + 22f * sc, 12f, accent.toArgb())
                }
                drawContext.canvas.restore()
            } else {
                label("Not enough history yet.", left + (split - left) / 2f, (top + bottom) / 2f, if (full) 30f else 25f, text, android.graphics.Paint.Align.CENTER)
            }
            val nx = split
            val ny = yOf(model.level.toFloat())
            if (future.value > 0f) {
                if (!model.forecastKnown && !model.full) {
                    drawLine(Color.White.copy(alpha = 0.20f), Offset(nx + 12f * sc, ny), Offset(right - 8f * sc, ny), 1.5f * sc, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 7f)))
                    label(if (model.charging) "Charging…" else "Learning…", (split + right) / 2f, ny - 40f * sc, if (full) 29f else 24f, text, android.graphics.Paint.Align.CENTER)
                    label("Forecast comes later", (split + right) / 2f, ny + 30f * sc, if (full) 17f else 14f, muted, android.graphics.Paint.Align.CENTER)
                } else if (model.full) {
                    drawLine(accent, Offset(nx, yOf(100f)), Offset(right - 8f * sc, yOf(100f)), 2.5f * sc, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                    label("Fully charged", (split + right) / 2f, yOf(100f) + 40f * sc, if (full) 27f else 22f, accent.toArgb(), android.graphics.Paint.Align.CENTER)
                } else {
                    val endY = if (model.charging) yOf(100f) else yOf(max(low, model.level - 17).toFloat())
                    val endX = if (model.charging) split + (right - split) * 0.70f else right - 15f * sc
                    val band = Path()
                    band.moveTo(nx, ny - 12f * sc)
                    band.lineTo(endX, endY - 12f * sc)
                    band.lineTo(endX, endY + 12f * sc)
                    band.lineTo(nx, ny + 12f * sc)
                    band.close()
                    drawPath(band, accent.copy(alpha = 0.09f))
                    val dashPhase = if (!reduce && model.charging) -chartLoop * 24f else 0f
                    drawLine(
                        accent.copy(alpha = 0.95f),
                        Offset(nx, ny),
                        Offset(endX, endY),
                        3f * sc,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f), dashPhase),
                    )
                    drawCircle(Color(0xFF121116), 5f * sc, Offset(endX, endY))
                    drawCircle(accent, 5f * sc, Offset(endX, endY), style = Stroke(2f * sc))
                    val lx = (split + right) / 2f + 8f * sc
                    label(model.forecastValue, lx, yOf(if (model.charging) 76f else 91f), if (full) 38f else 30f, accent.toArgb(), android.graphics.Paint.Align.CENTER)
                    label(if (model.charging) "until full" else "time left", lx, yOf(if (model.charging) 76f else 91f) + 29f * sc, if (full) 17f else 14f, android.graphics.Color.parseColor("#B7B3BF"), android.graphics.Paint.Align.CENTER)
                }
            }
            if (reveal.value > 0.96f || reduce) {
                val pulse = if (reduce) 0.35f else pulseLoop
                val radius = (7f + pulse * if (model.charging) 22f else 15f) * sc
                drawCircle(accent.copy(alpha = (1f - pulse) * 0.22f), radius, Offset(nx, ny))
                drawCircle(Color(0xFF121116), 8f * sc, Offset(nx, ny))
                drawCircle(accent, 5.5f * sc, Offset(nx, ny))
                if (model.charging && !reduce) {
                    for (i in 0 until 12) {
                        val a = ((i * 0.61803398875) % 1.0).toFloat()
                        val b = ((i * 0.41421356237 + 0.17) % 1.0).toFloat()
                        val ph = (b + chartLoop * 0.38f) % 1f
                        val px = nx - 80f * sc + a * 160f * sc
                        val py = ny + 38f * sc - ph * 100f * sc
                        drawCircle(accent.copy(alpha = sin(ph * Math.PI.toFloat()) * 0.65f), 2.2f * sc, Offset(px, py))
                    }
                }
            }
            if (cursor != null && cursor >= 0 && live.isNotEmpty()) {
                val i = cursor.coerceIn(0, live.lastIndex)
                val p = Offset(xOf(live[i].epochMs), yOf(live[i].level.toFloat()))
                drawLine(Color(0x73F2F1F5), Offset(p.x, top), Offset(p.x, bottom), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
                drawCircle(WidgetText, 6f * sc, p)
                val prev = live[max(0, i - 1)]
                val session = model.sessions.firstOrNull { live[i].epochMs in it.startedEpochMs..it.endedEpochMs }
                val sub = session?.title ?: if (live[i].level > prev.level) "Charging" else "On battery"
                label("${live[i].level}%  ·  ${clockAt(live[i].epochMs)}", p.x + 18f * sc, p.y - 28f * sc, 17f, text)
                label(sub, p.x + 18f * sc, p.y - 8f * sc, 14f, android.graphics.Color.parseColor("#B7B3BF"))
            }
            label(
                if (samples.isEmpty()) "—" else "${samples.first().level}% · ${"%.1f".format(spanHours(samples))}h ago",
                left, bottom + 19f * sc, 12f, muted,
            )
            label("NOW", split, bottom + 19f * sc, 12f, accent.toArgb(), android.graphics.Paint.Align.CENTER)
            label(if (model.charging) "FULL" else if (model.forecastKnown) "LATER" else "WAITING", right, bottom + 19f * sc, 12f, muted, android.graphics.Paint.Align.RIGHT)
        }
        if (samples.size < 2) {
            Text(
                "Not enough history yet. The launcher records the battery level while it runs, and the graph fills in over the next few hours.",
                style = sans(canvasSp(15f), 400, WidgetMuted),
                modifier = Modifier.padding(canvasPx(20f)),
            )
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun BatteryFullView(
    samples: List<BatterySample>,
    sessions: List<FinishedPlaySession>,
    onClose: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenBatterySaverSettings: () -> Unit,
    previewSettled: Boolean = false,
    previewModel: BatteryUiModel? = null,
    previewElapsedMs: Long? = null,
    previewExit: Float? = null,
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val body: @Composable () -> Unit = {
        BatteryFullBody(samples, sessions, onClose, onOpenBatterySettings, onOpenBatterySaverSettings, settled, previewModel, previewElapsedMs, previewExit)
    }
    if (settled) body() else Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { body() }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun BatteryFullBody(
    samples: List<BatterySample>,
    sessions: List<FinishedPlaySession>,
    onClose: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenBatterySaverSettings: () -> Unit,
    settled: Boolean,
    previewModel: BatteryUiModel?,
    previewElapsedMs: Long? = null,
    previewExit: Float? = null,
) {
    val live = rememberBatteryUiModel(samples, sessions, active = previewModel == null)
    val model = previewModel ?: live
    val accent = LocalAccentColor.current
    val reduce = widgetReduceMotion(settled) && previewExit == null
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    val leave = remember { Animatable(previewExit ?: 1f) }
    var leaving by remember { mutableStateOf(previewExit != null) }
    val enterShift = canvasPxValue(36f)
    val exitShift = canvasPxValue(28f)
    val root = remember { FocusRequester() }
    var focused by remember { mutableStateOf("chart") }
    var cursor by remember { mutableIntStateOf(-1) }
    val req = remember {
        listOf("close", "level", "forecast", "power", "drain", "charge", "chart", "saver", "settings").associateWith { FocusRequester() }
    }
    fun requestClose() {
        if (leaving) return
        leaving = true
    }
    LaunchedEffect(Unit) {
        if (previewExit == null && !reduce) enter.animateTo(1f, tween(360, easing = WidgetEase))
        else if (previewExit == null) enter.snapTo(1f)
        runCatching { req["chart"]?.requestFocus() }
    }
    LaunchedEffect(leaving) {
        if (!leaving || previewExit != null) return@LaunchedEffect
        leave.animateTo(0f, tween(if (reduce) 100 else 220, easing = WidgetEase))
        onClose()
    }
    val nav = mapOf(
        "close" to mapOf(Key.DirectionDown to "power", Key.DirectionLeft to "forecast"),
        "level" to mapOf(Key.DirectionRight to "forecast", Key.DirectionDown to "chart", Key.DirectionUp to "close"),
        "forecast" to mapOf(Key.DirectionLeft to "level", Key.DirectionRight to "power", Key.DirectionDown to "chart", Key.DirectionUp to "close"),
        "power" to mapOf(Key.DirectionLeft to "forecast", Key.DirectionDown to "drain", Key.DirectionUp to "close"),
        "drain" to mapOf(Key.DirectionLeft to "forecast", Key.DirectionRight to "close", Key.DirectionDown to "charge", Key.DirectionUp to "power"),
        "charge" to mapOf(Key.DirectionLeft to "forecast", Key.DirectionDown to "chart", Key.DirectionUp to "drain"),
        "chart" to mapOf(Key.DirectionUp to "forecast", Key.DirectionDown to "saver"),
        "saver" to mapOf(Key.DirectionRight to "settings", Key.DirectionUp to "chart"),
        "settings" to mapOf(Key.DirectionLeft to "saver", Key.DirectionUp to "chart"),
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(WidgetBg)
            .graphicsLayer {
                val shown = if (leaving) leave.value else enter.value
                alpha = shown
                translationX = when {
                    reduce -> 0f
                    leaving -> (1f - leave.value) * exitShift
                    else -> (1f - enter.value) * enterShift
                }
            }
            .focusRequester(root)
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> { requestClose(); true }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        when (focused) {
                            "close" -> requestClose()
                            "saver" -> onOpenBatterySaverSettings()
                            "settings" -> onOpenBatterySettings()
                        }
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (focused == "chart" && model.samples.isNotEmpty()) {
                            val base = if (cursor < 0) model.samples.lastIndex else cursor
                            cursor = (base + if (e.key == Key.DirectionLeft) -1 else 1).coerceIn(0, model.samples.lastIndex)
                            true
                        } else {
                            nav[focused]?.get(e.key)?.let { focused = it; runCatching { req[it]?.requestFocus() } }
                            true
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        nav[focused]?.get(e.key)?.let { focused = it; runCatching { req[it]?.requestFocus() } }
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(
            Modifier.fillMaxWidth().height(canvasPx(132f)).padding(horizontal = canvasPx(72f))
                .drawBehind { drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Battery", style = riftTitle(canvasSp(58f), 600, WidgetText))
            Spacer(Modifier.width(canvasPx(28f)))
            Box(Modifier.width(canvasPx(1f)).height(canvasPx(48f)).background(WidgetLine))
            Spacer(Modifier.width(canvasPx(28f)))
            Text("${model.level}% · ${model.subtitleCharging}", style = sans(canvasSp(20f), 500, WidgetMuted))
            Spacer(Modifier.weight(1f))
            Text(
                "Close  ×",
                style = sans(canvasSp(20f), 600, WidgetText),
                modifier = Modifier.widgetRowFocus(req["close"]!!, { focused = "close" }, { requestClose() }),
            )
        }
        Row(
            Modifier.padding(top = canvasPx(153f), start = canvasPx(72f), end = canvasPx(72f)).fillMaxWidth().height(canvasPx(260f)),
        ) {
            WidgetFocusWash(focused == "level", Modifier.width(canvasPx(570f)).fillMaxHeight()) {
                Row(Modifier.fillMaxSize().widgetRowFocus(req["level"]!!, { focused = "level" }) {}, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text("CURRENT LEVEL", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                        LiquidLevel(model.level, model.charging, reduce)
                        Text(model.stateLabel, style = sans(canvasSp(24f), 600, accent))
                    }
                    SlimChargeMeter(model.level, model.charging, reduce)
                }
            }
            WidgetFocusWash(focused == "forecast", Modifier.weight(1f).fillMaxHeight().padding(horizontal = canvasPx(16f))) {
                Column(Modifier.fillMaxSize().padding(canvasPx(22f)).widgetRowFocus(req["forecast"]!!, { focused = "forecast" }) {}, verticalArrangement = Arrangement.Center) {
                    Text(if (model.charging) "ESTIMATED TIME TO FULL" else "ESTIMATED TIME LEFT", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                    Text(model.forecastValue, style = riftTitle(canvasSp(if (model.forecastKnown) 94f else 43f), 600, accent), maxLines = 2)
                    Text(model.forecastDesc, style = sans(canvasSp(18f), 400, WidgetMuted, 1.5f))
                }
            }
            Column(Modifier.width(canvasPx(470f)).fillMaxHeight().padding(start = canvasPx(42f))) {
                FullStat("power", "Power", model.powerText, focused, req, bar = model.watts?.let { (kotlin.math.abs(it) / 25f).coerceIn(0f, 1f) }) { focused = it }
                FullStat("drain", "Drain rate", model.drainText, focused, req) { focused = it }
                FullStat("charge", "Charge rate", model.chargeText, focused, req) { focused = it }
            }
        }
        Box(
            Modifier.padding(top = canvasPx(433f), start = canvasPx(52f), end = canvasPx(52f)).fillMaxWidth().height(canvasPx(455f))
        ) {
            WidgetFocusWash(focused == "chart", Modifier.fillMaxSize()) {
                BatteryChart(model, full = true, cursor = if (focused == "chart") cursor else null, reduce = reduce, modifier = Modifier.widgetRowFocus(req["chart"]!!, { focused = "chart" }) {}, previewElapsedMs = previewElapsedMs)
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = canvasPx(76f)).fillMaxWidth().height(canvasPx(88f)).padding(horizontal = canvasPx(72f))
                .drawBehind { drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) },
        ) {
            WidgetFocusWash(focused == "saver", Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = canvasPx(18f)).widgetRowFocus(req["saver"]!!, { focused = "saver" }, onOpenBatterySaverSettings),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Low-power mode", style = sans(canvasSp(22f), 600, WidgetText))
                        Text("Battery Saver is a system setting. Opens system settings to turn it on or off.", style = sans(canvasSp(16f), 400, WidgetMuted))
                    }
                    Text(if (model.powerSave) "On  ↗" else "Off  ↗", style = sans(canvasSp(20f), 600, accent))
                }
            }
            Spacer(Modifier.width(canvasPx(48f)))
            WidgetFocusWash(focused == "settings", Modifier.width(canvasPx(520f)).fillMaxHeight()) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = canvasPx(18f)).widgetRowFocus(req["settings"]!!, { focused = "settings" }, onOpenBatterySettings),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Open Battery settings", style = sans(canvasSp(22f), 600, WidgetText))
                        Text("Opens system settings", style = sans(canvasSp(16f), 400, WidgetMuted))
                    }
                    Text("↗", style = sans(canvasSp(27f), 600, accent))
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(canvasPx(76f)).padding(horizontal = canvasPx(72f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("A", style = mono(canvasSp(13f), 700, WidgetHintA))
            Spacer(Modifier.width(canvasPx(8f)))
            Text(if (focused == "close") "CLOSE" else if (focused == "saver" || focused == "settings") "OPEN SETTINGS" else "SELECT", style = mono(canvasSp(13f), 500, Color(0xFFC6C3CE)))
            Spacer(Modifier.width(canvasPx(22f)))
            Text("B", style = mono(canvasSp(13f), 700, accent))
            Spacer(Modifier.width(canvasPx(8f)))
            Text("BACK", style = mono(canvasSp(13f), 500, Color(0xFFC6C3CE)))
            Spacer(Modifier.width(canvasPx(22f)))
            Text("D-PAD", style = mono(canvasSp(13f), 700, WidgetMuted))
            Spacer(Modifier.width(canvasPx(8f)))
            Text(if (focused == "chart") "INSPECT HISTORY" else "NAVIGATE", style = mono(canvasSp(13f), 500, Color(0xFFC6C3CE)))
        }
    }
}

@Composable
private fun FullStat(
    id: String,
    label: String,
    value: String,
    focused: String,
    req: Map<String, FocusRequester>,
    bar: Float? = null,
    onFocused: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    WidgetFocusWash(focused == id, Modifier.fillMaxWidth().height(canvasPx(72f))) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = canvasPx(16f)).widgetRowFocus(req[id]!!, { onFocused(id) }) {}
                .drawBehind { drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f) },
            verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = sans(canvasSp(20f), 600, WidgetText))
                Text(value, style = riftTitle(canvasSp(31f), 600, accent))
            }
            if (bar != null) {
                Spacer(Modifier.height(canvasPx(8f)))
                Box(Modifier.fillMaxWidth().height(canvasPx(3f)).background(Color.White.copy(alpha = 0.10f))) {
                    Box(Modifier.fillMaxWidth(bar).height(canvasPx(3f)).background(accent))
                }
            }
        }
    }
}

private fun smoothOffsets(pts: List<Offset>): List<Offset> {
    if (pts.size < 2) return pts
    val n = pts.size
    val d = FloatArray(n - 1)
    val m = FloatArray(n)
    for (i in 0 until n - 1) {
        val dx = (pts[i + 1].x - pts[i].x).let { if (it == 0f) 1f else it }
        d[i] = (pts[i + 1].y - pts[i].y) / dx
    }
    m[0] = d[0]
    m[n - 1] = d[n - 2]
    for (i in 1 until n - 1) {
        m[i] = if (d[i - 1] * d[i] <= 0f) 0f else 2f * d[i - 1] * d[i] / (d[i - 1] + d[i])
    }
    val out = ArrayList<Offset>()
    for (i in 0 until n - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        val h = b.x - a.x
        for (j in 0 until 12) {
            val t = j / 12f
            val t2 = t * t
            val t3 = t2 * t
            val y = (2 * t3 - 3 * t2 + 1) * a.y + (t3 - 2 * t2 + t) * h * m[i] + (-2 * t3 + 3 * t2) * b.y + (t3 - t2) * h * m[i + 1]
            out.add(Offset(a.x + h * t, y))
        }
    }
    out.add(pts.last())
    return out
}

private fun spanHours(samples: List<BatterySample>): Double =
    if (samples.size < 2) 0.0 else (samples.last().epochMs - samples.first().epochMs) / 3_600_000.0

@Composable
private fun LiquidLevel(level: Int, charging: Boolean, reduce: Boolean) {
    val accent = LocalAccentColor.current
    val clock = rememberInfiniteTransition(label = "numeral")
    val loop by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "numeral-loop")
    Box {
        Text("$level%", style = riftTitle(canvasSp(196f), 600, WidgetText, 0.95f))
        if (charging) {
            Text(
                "$level%",
                style = riftTitle(canvasSp(196f), 600, accent, 0.95f),
                modifier = Modifier.drawWithContent {
                    val surface = size.height * (0.88f - 0.76f * level / 100f)
                    val path = Path()
                    path.moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width) {
                        val wave = if (reduce) 0f else sin(x / size.width * Math.PI.toFloat() * 3f + loop * 6f) * 4f
                        path.lineTo(x, surface + wave)
                        x += 8f
                    }
                    path.lineTo(size.width, size.height)
                    path.close()
                    clipPath(path) { this@drawWithContent.drawContent() }
                },
            )
        }
    }
}

@Composable
private fun SlimChargeMeter(level: Int, charging: Boolean, reduce: Boolean) {
    val accent = LocalAccentColor.current
    val fill = remember { Animatable(if (reduce) level / 100f else 0f) }
    LaunchedEffect(level, reduce) {
        if (reduce) fill.snapTo(level / 100f) else fill.animateTo(level / 100f, tween(1100, easing = WidgetEase))
    }
    val clock = rememberInfiniteTransition(label = "meter")
    val loop by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Restart), label = "meter-loop")
    Canvas(Modifier.width(canvasPx(54f)).height(canvasPx(205f))) {
        val s = size.width / 54f
        val bx = 15f * s
        val by = 15f * s
        val bw = 30f * s
        val bh = size.height - 20f * s
        drawRect(Color.White.copy(alpha = 0.35f), Offset(bx + 9f * s, by - 7f * s), Size(12f * s, 5f * s))
        drawRoundRect(
            Color.Transparent,
            Offset(bx, by),
            Size(bw, bh),
            CornerRadius(5f * s, 5f * s),
            style = Stroke(1.5f * s),
        )
        drawRoundRect(Color.White.copy(alpha = 0.30f), Offset(bx, by), Size(bw, bh), CornerRadius(5f * s, 5f * s), style = Stroke(1.5f * s))
        val fh = (bh - 8f * s) * fill.value
        drawRect(accent.copy(alpha = 0.85f), Offset(bx + 4f * s, by + bh - 4f * s - fh), Size(bw - 8f * s, fh))
        if (charging && !reduce) {
            drawRect(Color(0xCCFFF0E6), Offset(bx + 4f * s, by + bh - 4f * s - fh * loop), Size(bw - 8f * s, 3f * s))
        }
    }
}
