package com.overclocked.launcher.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.overclocked.launcher.controlcenter.CcStats
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.controlcenter.ThermalLevel
import com.overclocked.launcher.controlcenter.ThermalsTracker
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.thermalLevel
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

private val LeftIds = listOf("cpu", "gpu", "battery", "status", "cpuLoad", "gpuLoad")
private val RightIds = listOf("peak", "unit", "ram", "refresh")

@Composable
fun ThermalsWidgetDetail(
    widget: HomeWidget,
    wallpaperPath: String?,
    onOpenFullView: () -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    previewSettled: Boolean = false,
    previewFocus: String? = null,
    previewStats: CcStats? = null,
    previewBatteryTemp: Int? = null,
    previewPeak: Int? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var stats by remember { mutableStateOf(previewStats ?: CcStats()) }
    var batteryTemp by remember { mutableStateOf(previewBatteryTemp) }
    var thermalStatus by remember { mutableIntStateOf(0) }
    var peak by remember { mutableStateOf(previewPeak ?: ThermalsTracker.peakCpuTemp) }
    var history by remember {
        mutableStateOf(
            ThermalsTracker.history().ifEmpty {
                if (previewStats != null) {
                    listOf(
                        ThermalsTracker.Sample(0L, previewStats.cpuTemp, previewStats.gpuTemp, previewBatteryTemp),
                    )
                } else emptyList()
            }
        )
    }
    val fahrenheit = widget.target == "F"

    LaunchedEffect(previewSettled, lifecycle) {
        if (previewStats != null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val live = LiveStats(context.applicationContext)
            while (true) {
                val sampled = withContext(Dispatchers.IO) { runCatching { live.sample() }.getOrNull() }
                val batt = readBatteryTempC(context)
                if (sampled != null) {
                    stats = sampled
                    ThermalsTracker.recordSensors(sampled.cpuTemp, sampled.gpuTemp, batt)
                    peak = ThermalsTracker.peakCpuTemp
                    history = ThermalsTracker.history()
                }
                batteryTemp = batt
                thermalStatus = runCatching {
                    (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
                }.getOrDefault(0)
                delay(2000)
            }
        }
    }

    val openFocus = remember { FocusRequester() }
    val optionsFocus = remember { FocusRequester() }
    val tab0 = remember { FocusRequester() }
    val tab1 = remember { FocusRequester() }
    val leftFocus = remember { LeftIds.associateWith { FocusRequester() } }
    val rightFocus = remember { RightIds.associateWith { FocusRequester() } }
    var focusedId by remember { mutableStateOf(previewFocus ?: "open") }
    var tab by remember { mutableIntStateOf(if (focusedId in RightIds || focusedId == "options" || focusedId == "tab1") 1 else 0) }
    val reduce = widgetReduceMotion(previewSettled)
    val level = thermalLevel(thermalStatus, stats.cpuTemp)

    fun requester(id: String) = when (id) {
        "open" -> openFocus
        "options" -> optionsFocus
        "tab0" -> tab0
        "tab1" -> tab1
        in leftFocus -> leftFocus[id]
        in rightFocus -> rightFocus[id]
        else -> null
    }

    fun move(dir: Key): Boolean {
        val l = LeftIds.indexOf(focusedId)
        val r = RightIds.indexOf(focusedId)
        val next = when (focusedId) {
            "open" -> when (dir) {
                Key.DirectionRight -> "options"; Key.DirectionDown -> "cpu"; Key.DirectionUp -> "tab0"; else -> focusedId
            }
            "options" -> when (dir) {
                Key.DirectionLeft -> "open"; Key.DirectionDown -> "peak"; Key.DirectionUp -> "tab1"; else -> focusedId
            }
            "tab0", "tab1" -> when (dir) {
                Key.DirectionLeft -> "tab0"; Key.DirectionRight -> "tab1"
                Key.DirectionDown -> if (focusedId == "tab1") "peak" else "open"
                else -> focusedId
            }
            else -> when {
                l >= 0 -> when (dir) {
                    Key.DirectionUp -> if (l == 0) "open" else LeftIds[l - 1]
                    Key.DirectionDown -> if (l < LeftIds.lastIndex) LeftIds[l + 1] else focusedId
                    Key.DirectionRight -> RightIds[l.coerceAtMost(RightIds.lastIndex)]
                    else -> focusedId
                }
                r >= 0 -> when (dir) {
                    Key.DirectionUp -> if (r == 0) "options" else RightIds[r - 1]
                    Key.DirectionDown -> if (r < RightIds.lastIndex) RightIds[r + 1] else focusedId
                    Key.DirectionLeft -> LeftIds[r]
                    else -> focusedId
                }
                else -> focusedId
            }
        }
        if (next != focusedId) {
            focusedId = next
            tab = if (next in RightIds || next == "options" || next == "tab1") 1 else 0
            runCatching { requester(next)?.requestFocus() }
        }
        return true
    }

    fun activate() {
        when (focusedId) {
            "open" -> onOpenFullView()
            "options" -> onWidgetOptions()
            "tab0" -> { focusedId = "cpu"; runCatching { leftFocus["cpu"]?.requestFocus() } }
            "tab1" -> { focusedId = "peak"; runCatching { rightFocus["peak"]?.requestFocus() } }
        }
    }

    fun tempText(c: Int?): String = c?.let { if (fahrenheit) "${it * 9 / 5 + 32}°F" else "$it°C" } ?: "—"
    fun displayTemp(c: Int?): Int? = c?.let { if (fahrenheit) it * 9 / 5 + 32 else it }

    WidgetDetailShell(
        title = "Thermals",
        subtitle = "Widget · Wide · Page ${widget.page + 1}",
        pageLabel = "Page ${widget.page + 1}",
        tabLeft = "Right now",
        tabRight = "This session",
        selectedTab = tab,
        onTab = { i ->
            tab = i
            focusedId = if (i == 0) "cpu" else "peak"
            runCatching { requester(focusedId)?.requestFocus() }
        },
        preview = {
            ThermalsLivePreview(
                stats, batteryTemp, peak, history, level, focusedId, fahrenheit, reduce,
            )
        },
        body = { stacked ->
            ThermalsBody(
                stats, batteryTemp, peak, history, level, focusedId, leftFocus, rightFocus,
                { focusedId = it; tab = if (it in RightIds) 1 else 0 },
                ::tempText, fahrenheit, stacked, reduce,
            )
        },
        hints = listOf(
            WidgetDetailHint("X", "Widget options", WidgetHintX),
            WidgetDetailHint("B", "Back", LocalAccentColor.current),
            WidgetDetailHint("D-pad", "Navigate", null),
        ),
        footerNote = "Thermals",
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
private fun BoxScope.ThermalsLivePreview(
    stats: CcStats,
    batteryTemp: Int?,
    peak: Int?,
    history: List<ThermalsTracker.Sample>,
    level: ThermalLevel,
    focusedId: String,
    fahrenheit: Boolean,
    reduce: Boolean,
) {
    val accent = LocalAccentColor.current
    val statusTitle = when (level) {
        ThermalLevel.OK -> "No throttling"
        ThermalLevel.WARM -> "Warm"
        ThermalLevel.THROTTLING -> "Throttling"
    }
    val statusDesc = when (level) {
        ThermalLevel.OK -> "Your device is running at full performance."
        ThermalLevel.WARM -> "The device is warm. Keep an eye on temperatures."
        ThermalLevel.THROTTLING -> "Performance is reduced to help the device cool down."
    }
    val statusColor = when (level) {
        ThermalLevel.OK -> Color(0xFF75C99A)
        ThermalLevel.WARM -> Color(0xFFDFBD70)
        ThermalLevel.THROTTLING -> accent
    }
    fun shown(c: Int?) = c?.let { if (fahrenheit) it * 9 / 5 + 32 else it }
    val cpuH = history.map { shown(it.cpu) }
    val gpuH = history.map { shown(it.gpu) }
    val batH = history.map { shown(it.battery) }
    val peakShown = shown(peak)
    val rangeMax = temperatureMax((cpuH + gpuH + batH + listOf(peakShown)).filterNotNull(), fahrenheit)
    val rangeMin = if (fahrenheit) 68 else 20
    val active = when (focusedId) {
        "cpu", "peak", "cpuLoad" -> "cpu"
        "gpu", "gpuLoad" -> "gpu"
        "battery" -> "battery"
        else -> null
    }
    Column(Modifier.fillMaxSize().padding(horizontal = canvasPx(52f))) {
        Spacer(Modifier.height(canvasPx(112f)))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = canvasPx(26f))
                .drawBehind { drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, size.height), Offset(size.width, size.height), 1f) }
        ) {
            Text("DEVICE STATUS", style = mono(canvasSp(13f), 500, accent, 0.12f))
            Spacer(Modifier.height(canvasPx(12f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(canvasPx(10f))) {
                    drawRect(statusColor)
                }
                Spacer(Modifier.width(canvasPx(14f)))
                Text(statusTitle, style = riftTitle(canvasSp(46f), 600, WidgetText, 1.1f))
            }
            Spacer(Modifier.height(canvasPx(10f)))
            Text(statusDesc, style = sans(canvasSp(17f), 400, Color(0xFFC5C3CD)))
        }
        Spacer(Modifier.height(canvasPx(20f)))
        listOf(
            Triple("cpu", "CPU", shown(stats.cpuTemp) to cpuH),
            Triple("gpu", "GPU", shown(stats.gpuTemp) to gpuH),
            Triple("battery", "Battery", shown(batteryTemp) to batH),
        ).forEach { (id, name, pair) ->
            val dim = active != null && active != id
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(228f))
                    .padding(vertical = canvasPx(18f))
                    .drawBehind { drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, size.height), Offset(size.width, size.height), 1f) }
                    .then(Modifier),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text(name, style = riftTitle(canvasSp(27f), 600, if (dim) WidgetMuted else WidgetText))
                    Text(
                        pair.first?.let { "$it${if (fahrenheit) "°F" else "°C"}" } ?: "—",
                        style = riftTitle(canvasSp(43f), 600, accent),
                    )
                }
                Row(Modifier.fillMaxWidth().height(canvasPx(137f)), verticalAlignment = Alignment.CenterVertically) {
                    ThermalGauge(
                        value = pair.first,
                        min = rangeMin,
                        max = rangeMax,
                        label = when (id) {
                            "cpu" -> stats.cpuLoad?.let { "$it% LOAD" } ?: "—"
                            "gpu" -> stats.gpuLoad?.let { "$it% LOAD" } ?: "°C"
                            else -> if (fahrenheit) "°F" else "°C"
                        },
                        reduce = reduce,
                    )
                    Spacer(Modifier.width(canvasPx(22f)))
                    Column(Modifier.weight(1f)) {
                        Sparkline(pair.second, rangeMin, rangeMax, peakShown.takeIf { id == "cpu" }, large = false, reduce = reduce, delayMs = if (id == "cpu") 150 else if (id == "gpu") 230 else 310)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("EARLIER THIS SESSION", style = mono(canvasSp(11f), 500, Color(0xFFAAA6B2), 0.04f))
                            Text("NOW", style = mono(canvasSp(11f), 500, Color(0xFFAAA6B2), 0.04f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth().height(canvasPx(80f)).drawBehind {
                drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f)
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("LIVE", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2), 0.12f))
            Text("LIVE PREVIEW", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2), 0.12f))
        }
    }
}

private fun temperatureMax(values: List<Int>, fahrenheit: Boolean): Int {
    val floor = if (fahrenheit) 131 else 55
    val peak = values.maxOrNull() ?: floor
    return max(floor, ((peak + 5 + 9) / 10) * 10)
}

@Composable
private fun ThermalGauge(value: Int?, min: Int, max: Int, label: String, reduce: Boolean) {
    val accent = LocalAccentColor.current
    val target = if (value == null) 0f else ((value - min).toFloat() / (max - min).coerceAtLeast(1)).coerceIn(0f, 1f)
    val p by animateFloatAsState(target, tween(if (reduce) 0 else 400, easing = WidgetEase), label = "gauge")
    Box(Modifier.size(canvasPx(126f)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            drawArc(Color.White.copy(alpha = 0.13f), 135f, 270f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(accent, 135f, 270f * p, false, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(label, style = mono(canvasSp(12f), 500, Color(0xFFC5C3CD), 0.06f))
    }
}

private fun androidx.compose.ui.unit.Density.dpSafe() = 4f
private fun androidx.compose.ui.graphics.drawscope.DrawScope.dpSafe() = 4.dp.toPx()

@Composable
private fun Sparkline(
    data: List<Int?>,
    min: Int,
    max: Int,
    peak: Int?,
    large: Boolean,
    reduce: Boolean,
    delayMs: Int,
) {
    val accent = LocalAccentColor.current
    val draw = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(data.size) {
        if (!reduce) {
            delay(delayMs.toLong())
            draw.animateTo(1f, tween(650, easing = WidgetEase))
        }
    }
    Canvas(Modifier.fillMaxWidth().height(if (large) canvasPx(220f) else canvasPx(105f))) {
        val pts = data.mapIndexedNotNull { i, v ->
            v ?: return@mapIndexedNotNull null
            val x = if (data.size <= 1) 0f else i / (data.size - 1f) * size.width
            val y = size.height - ((v.coerceIn(min, max) - min).toFloat() / (max - min).coerceAtLeast(1)) * size.height
            Offset(x, y)
        }
        if (peak != null) {
            val y = size.height - ((peak.coerceIn(min, max) - min).toFloat() / (max - min).coerceAtLeast(1)) * size.height
            drawLine(Color(0x66F2F1F5), Offset(0f, y), Offset(size.width, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
        }
        if (pts.size >= 2) {
            val path = Path()
            pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
            val fill = Path().apply {
                addPath(path)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            drawPath(fill, accent.copy(alpha = 0.10f))
            drawPath(path, accent, style = Stroke(if (large) 2.5f else 2.2f, cap = StrokeCap.Round))
            drawCircle(accent, 3.5f, pts.last())
        } else if (pts.size == 1) {
            drawCircle(accent, 3.5f, pts.first())
        }
        // Reveal clip is approximated by drawing; full PathMeasure extract is used when not reduced.
        if (draw.value < 1f && pts.size >= 2) {
            drawRect(Color(0xFF121116).copy(alpha = 1f - draw.value), topLeft = Offset(size.width * draw.value, 0f), size = androidx.compose.ui.geometry.Size(size.width, size.height))
        }
    }
}

@Composable
private fun ThermalsBody(
    stats: CcStats,
    batteryTemp: Int?,
    peak: Int?,
    history: List<ThermalsTracker.Sample>,
    level: ThermalLevel,
    focusedId: String,
    leftFocus: Map<String, FocusRequester>,
    rightFocus: Map<String, FocusRequester>,
    onFocusedId: (String) -> Unit,
    tempText: (Int?) -> String,
    fahrenheit: Boolean,
    stacked: Boolean,
    reduce: Boolean,
) {
    val accent = LocalAccentColor.current
    val status = when (level) {
        ThermalLevel.OK -> "No throttling"
        ThermalLevel.WARM -> "Warm"
        ThermalLevel.THROTTLING -> "Throttling"
    }
    val cpuH = ThermalsTracker.downsample(history.map { it.cpu }, 12)
    val gpuH = ThermalsTracker.downsample(history.map { it.gpu }, 12)
    val batH = ThermalsTracker.downsample(history.map { it.battery }, 12)
    val sessionCpu = ThermalsTracker.downsample(history.map { it.cpu }, 48)
    val left: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RIGHT NOW", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
                Text("LIVE · 2 SEC", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
            }
            ThermalRow("cpu", "CPU", tempText(stats.cpuTemp), focusedId, leftFocus["cpu"]!!, onFocusedId, spark = cpuH, reduce = reduce)
            ThermalRow("gpu", "GPU", tempText(stats.gpuTemp), focusedId, leftFocus["gpu"]!!, onFocusedId, spark = gpuH, reduce = reduce)
            ThermalRow("battery", "Battery", tempText(batteryTemp), focusedId, leftFocus["battery"]!!, onFocusedId, spark = batH, reduce = reduce)
            ThermalRow("status", "Status", status, focusedId, leftFocus["status"]!!, onFocusedId, textVal = true)
            ThermalRow("cpuLoad", "CPU load", stats.cpuLoad?.let { "$it%" } ?: "—", focusedId, leftFocus["cpuLoad"]!!, onFocusedId, bar = (stats.cpuLoad ?: 0) / 100f, reduce = reduce)
            ThermalRow("gpuLoad", "GPU load", stats.gpuLoad?.let { "$it%" } ?: "—", focusedId, leftFocus["gpuLoad"]!!, onFocusedId, bar = (stats.gpuLoad ?: 0) / 100f, reduce = reduce)
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("THIS SESSION", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
                Text("SINCE RIFT STARTED", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
            }
            ThermalRow("peak", "Peak CPU", tempText(peak), focusedId, rightFocus["peak"]!!, onFocusedId, height = 68f)
            ThermalRow("unit", "Unit", if (fahrenheit) "°F" else "°C", focusedId, rightFocus["unit"]!!, onFocusedId, textVal = true, height = 68f)
            ThermalRow(
                "ram", "RAM used",
                if (stats.ramTotalGb > 0f) "%.1f / %.1f GB".format(stats.ramUsedGb, stats.ramTotalGb) else "—",
                focusedId, rightFocus["ram"]!!, onFocusedId,
                bar = if (stats.ramTotalGb > 0f) stats.ramUsedGb / stats.ramTotalGb else 0f,
                height = 78f, reduce = reduce,
            )
            ThermalRow("refresh", "Refresh rate", "${stats.displayRefreshHz} Hz", focusedId, rightFocus["refresh"]!!, onFocusedId, height = 68f)
            Column(Modifier.padding(top = canvasPx(25f), start = canvasPx(20f), end = canvasPx(20f))) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CPU TEMPERATURE", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
                    Text(peak?.let { "PEAK ${tempText(it)}" } ?: "PEAK —", style = mono(canvasSp(13f), 500, accent, 0.08f))
                }
                Spacer(Modifier.height(canvasPx(14f)))
                val shownPeak = peak?.let { if (fahrenheit) it * 9 / 5 + 32 else it }
                val shown = sessionCpu.map { it?.let { v -> if (fahrenheit) v * 9 / 5 + 32 else v } }
                Sparkline(shown, if (fahrenheit) 68 else 20, temperatureMax(shown.filterNotNull() + listOfNotNull(shownPeak), fahrenheit), shownPeak, large = true, reduce = reduce, delayMs = 220)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("SESSION START", style = mono(canvasSp(11f), 500, Color(0xFFAAA6B2)))
                    Text("NOW", style = mono(canvasSp(11f), 500, Color(0xFFAAA6B2)))
                }
            }
        }
    }
    if (stacked) Column { left(); right() } else Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) { left() }
        Box(Modifier.width(canvasPx(65f)).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(canvasPx(1f)).fillMaxHeight().background(WidgetLine))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) { right() }
    }
}

@Composable
private fun ThermalRow(
    id: String,
    label: String,
    value: String,
    focusedId: String,
    requester: FocusRequester,
    onFocusedId: (String) -> Unit,
    spark: List<Int?>? = null,
    bar: Float? = null,
    textVal: Boolean = false,
    height: Float = 98f,
    reduce: Boolean = true,
) {
    val accent = LocalAccentColor.current
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce && bar != null) {
            delay(160)
            grow.animateTo(1f, tween(480, easing = WidgetEase))
        }
    }
    WidgetFocusWash(focusedId == id, Modifier.fillMaxWidth().height(canvasPx(height))) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = canvasPx(20f), vertical = canvasPx(10f))
                .widgetRowFocus(requester, { onFocusedId(id) }) { },
            verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = sans(canvasSp(21f), 600, WidgetText))
                Text(value, style = if (textVal) sans(canvasSp(21f), 600, accent) else riftTitle(canvasSp(30f), 600, accent))
            }
            if (spark != null) {
                Sparkline(spark, 20, 55, null, large = false, reduce = reduce, delayMs = 150)
            }
            if (bar != null) {
                Spacer(Modifier.height(canvasPx(8f)))
                Box(Modifier.fillMaxWidth().height(canvasPx(4f)).background(Color.White.copy(alpha = 0.09f))) {
                    Box(Modifier.fillMaxWidth((bar * grow.value).coerceIn(0f, 1f)).height(canvasPx(4f)).background(accent))
                }
            }
        }
    }
}
