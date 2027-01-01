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
import androidx.compose.ui.graphics.graphicsLayer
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
    var cursor by remember { mutableIntStateOf((model.samples.size - 1).coerceAtLeast(0)) }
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
            cursor = (cursor + if (dir == Key.DirectionLeft) -1 else 1).coerceIn(0, model.samples.lastIndex)
            return true
        }
        val next = nav[focusedId]?.get(dir) ?: return true
        focusedId = next
        tab = if (next in listOf("tab1", "options", "forecast", "charge")) 1 else 0
        if (next == "chart") cursor = (model.samples.size - 1).coerceAtLeast(0)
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
            BatteryPanelBody(model, focusedId, req, { focusedId = it }, cursor, reduce)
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
    val accent = LocalAccentColor.current
    val fill = remember { Animatable(if (reduce) model.level / 100f else 0f) }
    val count = remember { Animatable(if (reduce) model.level.toFloat() else 0f) }
    LaunchedEffect(model.level) {
        if (reduce) {
            fill.snapTo(model.level / 100f); count.snapTo(model.level.toFloat())
        } else {
            delay(120); fill.animateTo(model.level / 100f, tween(1100, easing = WidgetEase))
        }
    }
    LaunchedEffect(model.level) {
        if (!reduce && count.value == 0f) {
            delay(100); count.animateTo(model.level.toFloat(), tween(950, easing = WidgetEase))
        } else if (!reduce) {
            count.animateTo(model.level.toFloat(), tween(400, easing = WidgetEase))
        }
    }
    val pulse = rememberInfiniteTransition(label = "batt")
    val t by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(if (model.charging) 1600 else 2800, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Canvas(Modifier.fillMaxSize().padding(top = canvasPx(95f)).height(canvasPx(670f))) {
        val l = size.width * 0.22f
        val top = size.height * 0.08f
        val bw = size.width * 0.54f
        val bh = size.height * 0.78f
        val r = 28f
        drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(l + bw / 2 - 40f, top - 18f), Size(80f, 18f), CornerRadius(8f, 8f))
        val outline = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(l, top, l + bw, top + bh, CornerRadius(r, r))) }
        drawPath(outline, Color(0xC2121116))
        clipPath(outline) {
            val level = fill.value
            val surface = top + bh - bh * level
            val path = Path()
            path.moveTo(l, top + bh)
            var x = l
            while (x <= l + bw) {
                val wave = if (reduce) 0f else sin((x - l) / bw * Math.PI.toFloat() * 2f + t * 6f) * (2.5f + if (model.charging) 5.5f else 0f)
                path.lineTo(x, surface + wave)
                x += 6f
            }
            path.lineTo(l + bw, top + bh)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.48f)), surface, top + bh))
        }
        drawPath(outline, if (model.charging) accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.30f), style = Stroke(2f))
        val shown = count.value.roundToInt().toString()
        // Numerals are drawn as Compose text overlays below.
    }
    Column(
        Modifier.align(Alignment.Center).padding(top = canvasPx(40f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${count.value.roundToInt()}%", style = riftTitle(canvasSp(92f), 600, if (fill.value > 0.48f) WidgetOnAccent else WidgetText))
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
) {
    val accent = LocalAccentColor.current
    val count = remember { Animatable(if (reduce) model.level.toFloat() else 0f) }
    LaunchedEffect(model.level) {
        if (reduce) count.snapTo(model.level.toFloat())
        else {
            if (count.value == 0f) { delay(100); count.animateTo(model.level.toFloat(), tween(950, easing = WidgetEase)) }
            else count.animateTo(model.level.toFloat(), tween(400))
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(canvasPx(137f))) {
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
                        Text("${count.value.roundToInt()}", style = riftTitle(canvasSp(88f), 600, accent))
                        Text("%", style = riftTitle(canvasSp(42f), 600, accent))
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
                        style = riftTitle(canvasSp(if (model.forecastKnown) 64f else 34f), 600, accent),
                        maxLines = 2,
                    )
                    Text(model.forecastShort, style = sans(canvasSp(17f), 400, WidgetMuted), maxLines = 2)
                }
            }
        }
        WidgetFocusWash(focusedId == "chart", Modifier.fillMaxWidth().weight(1f).padding(top = canvasPx(8f))) {
            Column(Modifier.fillMaxSize().widgetRowFocus(req["chart"]!!, { onFocused("chart") }) {}) {
                BatteryChart(model, full = false, cursor = if (focusedId == "chart") cursor else null, reduce = reduce)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(canvasPx(97f)).drawBehind {
                drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
            }
        ) {
            ReadingCell("power", "Power", model.powerText, if (model.charging) "Charging power · 25W scale" else "Power draw · 25W scale", focusedId, req, onFocused, Modifier.weight(1.2f), bar = model.powerFraction, reduce = reduce)
            ReadingCell("drain", "Drain rate", model.drainText, "On-battery periods · last 6 hours", focusedId, req, onFocused, Modifier.weight(1f))
            ReadingCell("charge", "Charge rate", model.chargeText, "Previous charging · last 24 hours", focusedId, req, onFocused, Modifier.weight(1f))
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
) {
    val accent = LocalAccentColor.current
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
) {
    val accent = LocalAccentColor.current
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    val future = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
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
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = canvasPx(8f)),
        ) {
            val left = if (full) 76f else 70f
            val right = size.width - 30f
            val top = if (full) 55f else 52f
            val bottom = size.height - if (full) 104f else 96f
            val split = left + (right - left) * if (full) 0.72f else 0.70f
            val startT = live.firstOrNull()?.epochMs ?: model.nowMs
            val endT = model.nowMs.coerceAtLeast(startT + 1)
            fun xOf(t: Long) = left + (t - startT).toFloat() / (endT - startT).toFloat() * (split - left)
            fun yOf(v: Int) = bottom - (v - low).toFloat() / (high - low).coerceAtLeast(1) * (bottom - top)
            drawRect(Color.White.copy(alpha = 0.018f), Offset(split, top - 12f), Size(right - split, bottom - top + 12f))
            model.sessions.forEach { s ->
                val a = xOf(s.startedEpochMs.coerceIn(startT, endT))
                val b = xOf(s.endedEpochMs.coerceIn(startT, endT))
                if (b > a) drawRect(Color.White.copy(alpha = 0.035f), Offset(a, top), Size(b - a, bottom - top))
            }
            var tick = ((low + 9) / 10) * 10
            while (tick <= high) {
                val y = yOf(tick)
                drawLine(Color.White.copy(alpha = 0.08f), Offset(left, y), Offset(right, y), 1f)
                tick += 10
            }
            drawLine(Color.White.copy(alpha = 0.22f), Offset(split, top - 16f), Offset(split, bottom + 8f), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
            if (live.size >= 2) {
                val pts = live.map { Offset(xOf(it.epochMs), yOf(it.level)) }
                val path = Path()
                pts.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(p.x, p.y) else {
                        val prev = live[i - 1]
                        if (live[i].epochMs - prev.epochMs > 45 * 60_000L) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                }
                val clipW = (split - left) * reveal.value
                drawContext.canvas.save()
                drawContext.canvas.clipRect(left - 2f, 0f, left + clipW, size.height)
                val area = Path().apply {
                    addPath(path)
                    lineTo(pts.last().x, bottom)
                    lineTo(pts.first().x, bottom)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), Color.Transparent), top, bottom))
                for (i in 1 until live.size) {
                    if (live[i].epochMs - live[i - 1].epochMs > 45 * 60_000L) continue
                    val chargingSeg = live[i].level > live[i - 1].level
                    drawLine(
                        if (chargingSeg) accent else Color(0xFFC4B2B6),
                        pts[i - 1], pts[i],
                        if (full) 3.5f else 3f,
                        cap = StrokeCap.Round,
                    )
                }
                drawContext.canvas.restore()
            }
            val nx = split
            val ny = yOf(model.level)
            if (future.value > 0f) {
                if (!model.forecastKnown && !model.full) {
                    drawLine(Color.White.copy(alpha = 0.20f), Offset(nx + 12f, ny), Offset(right - 8f, ny), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 7f)))
                } else if (model.full) {
                    drawLine(accent, Offset(nx, yOf(100)), Offset(right - 8f, yOf(100)), 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                } else {
                    val endY = if (model.charging) yOf(100) else yOf(max(low, model.level - 17))
                    val endX = if (model.charging) split + (right - split) * 0.70f else right - 15f
                    drawLine(accent.copy(alpha = 0.95f), Offset(nx, ny), Offset(endX, endY), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f)))
                }
            }
            if (reveal.value > 0.96f) {
                drawCircle(Color(0xFF121116), 8f, Offset(nx, ny))
                drawCircle(accent, 5.5f, Offset(nx, ny))
            }
            if (cursor != null && live.isNotEmpty()) {
                val i = cursor.coerceIn(0, live.lastIndex)
                val p = Offset(xOf(live[i].epochMs), yOf(live[i].level))
                drawLine(Color(0x73F2F1F5), Offset(p.x, top), Offset(p.x, bottom), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f)))
                drawCircle(WidgetText, 6f, p)
            }
        }
        val spanH = if (samples.size >= 2) ((samples.last().epochMs - samples.first().epochMs) / 3_600_000.0) else 0.0
        Row(Modifier.fillMaxWidth().padding(horizontal = canvasPx(20f)), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (samples.isEmpty()) "—" else "${samples.first().level}% · ${"%.1f".format(spanH)}h ago",
                style = mono(canvasSp(12f), 500, WidgetMuted),
            )
            Text("NOW", style = mono(canvasSp(12f), 500, accent))
            Text(if (model.charging) "LATER" else if (model.forecastKnown) "LATER" else "WAITING", style = mono(canvasSp(12f), 500, WidgetMuted))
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
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val body: @Composable () -> Unit = {
        BatteryFullBody(samples, sessions, onClose, onOpenBatterySettings, onOpenBatterySaverSettings, settled, previewModel)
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
) {
    val live = rememberBatteryUiModel(samples, sessions, active = previewModel == null)
    val model = previewModel ?: live
    val accent = LocalAccentColor.current
    val reduce = widgetReduceMotion(settled)
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    val enterShift = canvasPxValue(36f)
    val root = remember { FocusRequester() }
    var focused by remember { mutableStateOf("chart") }
    var cursor by remember { mutableIntStateOf((model.samples.size - 1).coerceAtLeast(0)) }
    val req = remember {
        listOf("close", "level", "forecast", "power", "drain", "charge", "chart", "saver", "settings").associateWith { FocusRequester() }
    }
    LaunchedEffect(Unit) {
        if (!reduce) enter.animateTo(1f, tween(360, easing = WidgetEase))
        runCatching { req["chart"]?.requestFocus() }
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
                alpha = enter.value
                translationX = if (reduce) 0f else (1f - enter.value) * enterShift
            }
            .focusRequester(root)
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> { onClose(); true }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        when (focused) {
                            "close" -> onClose()
                            "saver" -> onOpenBatterySaverSettings()
                            "settings" -> onOpenBatterySettings()
                        }
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (focused == "chart" && model.samples.isNotEmpty()) {
                            cursor = (cursor + if (e.key == Key.DirectionLeft) -1 else 1).coerceIn(0, model.samples.lastIndex)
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
                modifier = Modifier.widgetRowFocus(req["close"]!!, { focused = "close" }, onClose),
            )
        }
        Row(
            Modifier.padding(top = canvasPx(153f), start = canvasPx(72f), end = canvasPx(72f)).fillMaxWidth().height(canvasPx(260f)),
        ) {
            WidgetFocusWash(focused == "level", Modifier.width(canvasPx(570f)).fillMaxHeight()) {
                Column(Modifier.fillMaxSize().widgetRowFocus(req["level"]!!, { focused = "level" }) {}, verticalArrangement = Arrangement.Center) {
                    Text("CURRENT LEVEL", style = mono(canvasSp(13f), 500, WidgetMuted, 0.10f))
                    Text("${model.level}%", style = riftTitle(canvasSp(196f), 600, WidgetText, 0.95f))
                    Text(model.stateLabel, style = sans(canvasSp(24f), 600, accent))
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
                FullStat("power", "Power", model.powerText, focused, req) { focused = it }
                FullStat("drain", "Drain rate", model.drainText, focused, req) { focused = it }
                FullStat("charge", "Charge rate", model.chargeText, focused, req) { focused = it }
            }
        }
        Box(
            Modifier.padding(top = canvasPx(433f), start = canvasPx(52f), end = canvasPx(52f)).fillMaxWidth().height(canvasPx(455f))
        ) {
            WidgetFocusWash(focused == "chart", Modifier.fillMaxSize()) {
                BatteryChart(model, full = true, cursor = if (focused == "chart") cursor else null, reduce = reduce, modifier = Modifier.widgetRowFocus(req["chart"]!!, { focused = "chart" }) {})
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
    onFocused: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    WidgetFocusWash(focused == id, Modifier.fillMaxWidth().height(canvasPx(72f))) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = canvasPx(16f)).widgetRowFocus(req[id]!!, { onFocused(id) }) {}
                .drawBehind { drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = sans(canvasSp(20f), 600, WidgetText))
            Text(value, style = riftTitle(canvasSp(31f), 600, accent))
        }
    }
}
