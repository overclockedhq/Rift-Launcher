package com.overclocked.launcher.controlcenter

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private val JlEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val JlInk = Color(0xFFF2F1F5)
private val JlMuted = Color(0xFF8F8D99)
private val JlLine = Color.White.copy(alpha = 0.08f)
private val JlOk = Color(0xFF57C785)

internal enum class JlFocus { POWER, TARGET, WHEEL, HEX, PRESETS, BRIGHT, SAT, VIV, EFFECT, AYN }

/**
 * Sally Control Center joystick light panel. Sizes are mockup CSS px.
 * Effect stays hidden unless [JoystickLight.EFFECTS_ENABLED] is true.
 */
@Composable
internal fun JoystickLightPanel(ui: CcUi, a: CcActions, previewFocus: JlFocus? = null, previewSettled: Boolean = false) {
    val accent = ui.accent
    val st = ui.stick
    val reduce = LocalCcReduceMotion.current
    val on = st?.on == true
    var target by remember { mutableStateOf(st?.editTarget ?: JoystickLight.Target.BOTH) }
    var leftBase by remember { mutableIntStateOf(st?.leftBase ?: st?.color ?: 0xFF2A2A) }
    var rightBase by remember { mutableIntStateOf(st?.rightBase ?: st?.rightColor ?: leftBase) }
    var bright by remember { mutableFloatStateOf(st?.brightness ?: 0.12f) }
    var sat by remember { mutableFloatStateOf(st?.saturation ?: 1f) }
    var viv by remember { mutableFloatStateOf(st?.vividness ?: 1f) }
    var hexDraft by remember { mutableStateOf(hexOf(editedBase(target, leftBase, rightBase))) }
    var focus by remember { mutableStateOf(previewFocus ?: JlFocus.POWER) }
    val rootFocus = remember { FocusRequester() }

    LaunchedEffect(st) {
        if (st == null) return@LaunchedEffect
        // Do not copy st.target: that value is which sticks are lit, and
        // both-on reads as BOTH. Copying it after a color write jumped
        // Left / Right back to Both. Keep the picker choice in panel state.
        leftBase = st.leftBase ?: st.color ?: leftBase
        rightBase = st.rightBase ?: st.rightColor ?: rightBase
        bright = st.brightness
        sat = st.saturation
        viv = st.vividness
        hexDraft = hexOf(editedBase(target, leftBase, rightBase))
    }
    LaunchedEffect(Unit) {
        delay(40)
        runCatching { rootFocus.requestFocus() }
    }

    fun writeColor(nextLeft: Int, nextRight: Int, nextTarget: TargetOrKeep = TargetOrKeep.KEEP) {
        leftBase = nextLeft
        rightBase = nextRight
        val t = if (nextTarget == TargetOrKeep.KEEP) target else nextTarget.target
        hexDraft = hexOf(editedBase(t, nextLeft, nextRight))
        a.stickColors(nextLeft, nextRight, t)
    }

    fun applyEdited(rgb: Int) {
        when (target) {
            JoystickLight.Target.BOTH -> writeColor(rgb, rgb)
            JoystickLight.Target.LEFT -> writeColor(rgb, rightBase)
            JoystickLight.Target.RIGHT -> writeColor(leftBase, rgb)
        }
    }

    val order = buildList {
        add(JlFocus.POWER); add(JlFocus.TARGET); add(JlFocus.WHEEL); add(JlFocus.HEX)
        add(JlFocus.PRESETS); add(JlFocus.BRIGHT); add(JlFocus.SAT); add(JlFocus.VIV)
        if (JoystickLight.EFFECTS_ENABLED) add(JlFocus.EFFECT)
        add(JlFocus.AYN)
    }

    val push = remember { Animatable(if (previewSettled || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!previewSettled && !reduce) push.animateTo(1f, tween(280, easing = JlEase))
        else push.snapTo(1f)
    }

    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = push.value
                translationX = (1f - push.value) * 80.dp.toPx()
            }
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionUp -> {
                        val i = order.indexOf(focus).coerceAtLeast(0)
                        focus = order[(i - 1).coerceAtLeast(0)]
                        true
                    }
                    Key.DirectionDown -> {
                        val i = order.indexOf(focus).coerceAtLeast(0)
                        focus = order[(i + 1).coerceAtMost(order.lastIndex)]
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        val dir = if (e.key == Key.DirectionRight) 1 else -1
                        when (focus) {
                            JlFocus.TARGET -> {
                                val all = listOf(JoystickLight.Target.BOTH, JoystickLight.Target.LEFT, JoystickLight.Target.RIGHT)
                                target = all[(all.indexOf(target) + dir).coerceIn(0, 2)]
                                a.stickEditTarget(target)
                                hexDraft = hexOf(editedBase(target, leftBase, rightBase))
                            }
                            JlFocus.PRESETS, JlFocus.WHEEL -> {
                                val cur = editedBase(target, leftBase, rightBase)
                                var i = JoystickLight.presets.indexOfFirst { it.rgb == cur }
                                i = if (i < 0) (if (dir > 0) 0 else JoystickLight.presets.lastIndex)
                                else (i + dir).coerceIn(0, JoystickLight.presets.lastIndex)
                                applyEdited(JoystickLight.presets[i].rgb)
                            }
                            JlFocus.BRIGHT -> {
                                bright = (bright + dir * 0.04f).coerceIn(0f, 1f)
                                a.stickBrightness(bright)
                            }
                            JlFocus.SAT -> {
                                sat = (sat + dir * 0.05f).coerceIn(0f, 1f)
                                a.stickSaturation(sat)
                            }
                            JlFocus.VIV -> {
                                viv = (viv + dir * 0.05f).coerceIn(0.05f, 1f)
                                a.stickVividness(viv)
                            }
                            else -> {}
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        when (focus) {
                            JlFocus.POWER -> a.stickPower(!on)
                            JlFocus.AYN -> (a as? ControlCenterController)?.openAynLightSettings()
                            else -> {}
                        }
                        true
                    }
                    Key.Back, Key.ButtonB, Key.Escape -> {
                        a.closeStickDetail()
                        true
                    }
                    else -> false
                }
            },
    ) {
        JlHeader(on = on, accent = accent, onBack = { a.closeStickDetail() })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 36.dp, end = 40.dp),
        ) {
            Stagger(0, previewSettled || reduce) {
                LivePreview(
                    on = on,
                    leftOn = st?.leftOn != false && on,
                    rightOn = st?.rightOn != false && on,
                    leftRgb = JoystickLight.applySatVivid(leftBase, sat, viv),
                    rightRgb = JoystickLight.applySatVivid(rightBase, sat, viv),
                    bright = bright,
                    leftHex = hexOf(leftBase),
                    rightHex = hexOf(rightBase),
                )
            }
            Stagger(1, previewSettled || reduce) {
                PowerRow(
                    on = on,
                    leftOn = st?.leftOn == true,
                    rightOn = st?.rightOn == true,
                    focused = focus == JlFocus.POWER,
                    accent = accent,
                    onToggle = { a.stickPower(!on) },
                    onFocused = { focus = JlFocus.POWER },
                )
            }
            Stagger(2, previewSettled || reduce) {
                TargetRow(
                    target = target,
                    focused = focus == JlFocus.TARGET,
                    accent = accent,
                    onPick = {
                        target = it
                        a.stickEditTarget(it)
                        hexDraft = hexOf(editedBase(it, leftBase, rightBase))
                    },
                    onFocused = { focus = JlFocus.TARGET },
                )
            }
            Stagger(3, previewSettled || reduce) {
                ColorBlock(
                    target = target,
                    base = editedBase(target, leftBase, rightBase),
                    hexDraft = hexDraft,
                    wheelFocused = focus == JlFocus.WHEEL,
                    hexFocused = focus == JlFocus.HEX,
                    accent = accent,
                    onHex = { raw ->
                        hexDraft = raw
                        parseHex(raw)?.let { applyEdited(it) }
                    },
                    onWheel = { applyEdited(it) },
                    onWheelFocus = { focus = JlFocus.WHEEL },
                    onHexFocus = { focus = JlFocus.HEX },
                )
            }
            Stagger(4, previewSettled || reduce) {
                PresetRow(
                    selected = editedBase(target, leftBase, rightBase),
                    focused = focus == JlFocus.PRESETS,
                    accent = accent,
                    onPick = { applyEdited(it) },
                    onFocused = { focus = JlFocus.PRESETS },
                )
            }
            Stagger(5, previewSettled || reduce) {
                SliderLine("BRIGHTNESS", (bright * 100).roundToInt(), focus == JlFocus.BRIGHT, accent, 0f, 100f) {
                    bright = it / 100f
                    a.stickBrightness(bright)
                }
            }
            Stagger(6, previewSettled || reduce) {
                SliderLine("SATURATION", (sat * 100).roundToInt(), focus == JlFocus.SAT, accent, 0f, 100f) {
                    sat = it / 100f
                    a.stickSaturation(sat)
                }
            }
            Stagger(7, previewSettled || reduce) {
                SliderLine("VIVIDNESS", (viv * 100).roundToInt(), focus == JlFocus.VIV, accent, 5f, 100f) {
                    viv = it / 100f
                    a.stickVividness(viv)
                }
            }
            if (JoystickLight.EFFECTS_ENABLED) {
                Stagger(8, previewSettled || reduce) {
                    Text("EFFECT", style = mono(13f, 500, JlMuted, 0.09f), modifier = Modifier.padding(top = 12.dp))
                }
            }
            Stagger(9, previewSettled || reduce) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .then(if (focus == JlFocus.AYN) Modifier.jlFocusWash(accent) else Modifier)
                        .ccClick(8.dp) { (a as? ControlCenterController)?.openAynLightSettings() }
                        .onFocusChanged { if (it.isFocused) focus = JlFocus.AYN },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Open AYN settings", style = sans(18f, 500, if (focus == JlFocus.AYN) JlInk else JlMuted))
                    Text("STOCK PANEL", style = mono(13f, 500, JlMuted, 0.09f))
                }
            }
        }
        JlFooter(focus == JlFocus.POWER)
    }
}

private enum class TargetOrKeep(val target: JoystickLight.Target) {
    KEEP(JoystickLight.Target.BOTH),
}

private fun editedBase(target: JoystickLight.Target, left: Int, right: Int) =
    if (target == JoystickLight.Target.RIGHT) right else left

private fun hexOf(rgb: Int) = "#%06X".format(rgb and 0xFFFFFF)

private fun parseHex(s: String): Int? {
    val m = Regex("^#?([0-9a-fA-F]{6})$").matchEntire(s.trim()) ?: return null
    return m.groupValues[1].toInt(16)
}

@Composable
private fun Stagger(index: Int, settled: Boolean, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (settled) 1f else 0f) }
    LaunchedEffect(settled) {
        if (settled) p.snapTo(1f)
        else {
            delay(80L + index * 45L)
            p.animateTo(1f, tween(420, easing = JlEase))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = p.value
            translationX = (1f - p.value) * 26.dp.toPx()
        },
    ) { content() }
}

@Composable
private fun JlHeader(on: Boolean, accent: Color, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(104.dp).padding(start = 36.dp, end = 40.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).ccClick(8.dp, onClick = onBack), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(28.dp)) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * 15f / 24f, size.height * 5f / 24f)
                    lineTo(size.width * 8f / 24f, size.height * 12f / 24f)
                    lineTo(size.width * 15f / 24f, size.height * 19f / 24f)
                }
                drawPath(p, JlMuted, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Spacer(Modifier.width(18.dp))
        Text("Joystick light", style = riftTitle(38f, 600, JlInk).copy(letterSpacing = (-0.95f).sp), modifier = Modifier.weight(1f))
        Box(Modifier.size(8.dp).background(if (on) JlOk else Color(0xFF55535C), CircleShape))
        Spacer(Modifier.width(9.dp))
        Text(if (on) "ON" else "OFF", style = mono(14f, 500, JlMuted, 0.08f))
    }
}

@Composable
private fun LivePreview(
    on: Boolean,
    leftOn: Boolean,
    rightOn: Boolean,
    leftRgb: Int,
    rightRgb: Int,
    bright: Float,
    leftHex: String,
    rightHex: String,
) {
    Box(Modifier.fillMaxWidth().height(222.dp).drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }) {
        Text("LIVE PREVIEW", style = mono(13f, 500, JlMuted, 0.09f), modifier = Modifier.padding(top = 14.dp))
        Column(Modifier.align(Alignment.TopEnd).padding(top = 14.dp), horizontalAlignment = Alignment.End) {
            Text("Left  $leftHex", style = mono(13f, 500, JlInk, 0.06f))
            Text("Right  $rightHex", style = mono(13f, 500, JlInk, 0.06f))
            Text("Brightness  ${(bright * 100).roundToInt()}%", style = mono(13f, 500, JlInk, 0.06f))
        }
        Row(
            Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(120.dp),
        ) {
            StickPreview("LEFT", leftRgb, lit = on && leftOn, bright = bright)
            StickPreview("RIGHT", rightRgb, lit = on && rightOn, bright = bright)
        }
    }
}

@Composable
private fun StickPreview(label: String, rgb: Int, lit: Boolean, bright: Float) {
    val color by animateColorAsState(if (lit) Color(0xFF000000.toInt() or rgb) else Color(0xFF23222A), tween(380), label = "stick")
    val glowA by animateFloatAsState(if (lit) 0.15f + 0.85f * bright else 0.08f, tween(380), label = "glow")
    Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(196.dp)
                .graphicsLayer { alpha = glowA }
                .background(Brush.radialGradient(listOf(color, Color.Transparent)), CircleShape),
        )
        Canvas(Modifier.size(176.dp).graphicsLayer { this.alpha = 0.5f + 0.5f * bright }) {
            val s = size.minDimension / 190f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val ring = if (lit) color else Color(0xFF3A3842)
            val cap = if (lit) color else Color(0xFF23222A)
            drawCircle(Color(0xFF2C2A33), radius = 80f * s, center = Offset(cx, cy), style = Stroke(10f * s))
            drawCircle(ring, radius = 80f * s, center = Offset(cx, cy), style = Stroke(5f * s))
            drawCircle(Color(0xFF1A191F), radius = 58f * s, center = Offset(cx, cy))
            drawCircle(Color(0xFF2C2A33), radius = 58f * s, center = Offset(cx, cy), style = Stroke(1f * s))
            drawCircle(cap, radius = 46f * s, center = Offset(cx, cy))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                    center = Offset(cx, cy - 4f * s),
                    radius = 46f * s,
                ),
                radius = 46f * s,
                center = Offset(cx, cy),
            )
            drawOval(
                Color.White.copy(alpha = 0.22f),
                topLeft = Offset(cx - 29f * s, cy - 26f * s),
                size = androidx.compose.ui.geometry.Size(32f * s, 18f * s),
            )
        }
        Text(label, style = mono(12f, 500, JlMuted, 0.10f), modifier = Modifier.align(Alignment.BottomCenter).background(Color(0xFF121116)).padding(horizontal = 8.dp))
    }
}

@Composable
private fun PowerRow(on: Boolean, leftOn: Boolean, rightOn: Boolean, focused: Boolean, accent: Color, onToggle: () -> Unit, onFocused: () -> Unit) {
    val sub = when {
        !on || (!leftOn && !rightOn) -> "Lights are off"
        leftOn && rightOn -> "Both sticks lit"
        leftOn -> "Left stick lit, right off"
        else -> "Right stick lit, left off"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .then(if (focused) Modifier.jlFocusWash(accent) else Modifier)
            .ccClick(8.dp, onClick = onToggle)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Joystick light", style = riftTitle(21f, 600, JlInk))
            Text(sub, style = sans(15f, 400, JlMuted))
        }
        val knobX by animateDpAsState(if (on) 24.dp else 0.dp, tween(250, easing = JlEase), label = "knob")
        Box(Modifier.width(54.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(if (on) accent else Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.offset(x = 4.dp + knobX, y = 4.dp).size(22.dp).background(if (on) Color.White else Color(0xFFC9C7D0), CircleShape))
        }
    }
}

@Composable
private fun TargetRow(
    target: JoystickLight.Target,
    focused: Boolean,
    accent: Color,
    onPick: (JoystickLight.Target) -> Unit,
    onFocused: () -> Unit,
) {
    val items = listOf(JoystickLight.Target.BOTH to "Both", JoystickLight.Target.LEFT to "Left", JoystickLight.Target.RIGHT to "Right")
    Row(
        Modifier
            .fillMaxWidth()
            .height(70.dp)
            .then(if (focused) Modifier.jlFocusWash(accent) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable()
            .drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("CONTROL", style = mono(13f, 500, JlMuted, 0.09f), modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.Bottom) {
            items.forEach { (t, label) ->
                val sel = t == target
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.ccClick(4.dp) { onPick(t) }) {
                    Text(label, style = riftTitle(20f, 600, if (sel) JlInk else JlMuted))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(if (sel) 36.dp else 0.dp).height(3.dp).background(accent, RoundedCornerShape(2.dp)))
                }
            }
        }
    }
}

@Composable
private fun ColorBlock(
    target: JoystickLight.Target,
    base: Int,
    hexDraft: String,
    wheelFocused: Boolean,
    hexFocused: Boolean,
    accent: Color,
    onHex: (String) -> Unit,
    onWheel: (Int) -> Unit,
    onWheelFocus: () -> Unit,
    onHexFocus: () -> Unit,
) {
    val hsv = remember(base) { FloatArray(3).also { android.graphics.Color.colorToHSV(0xFF000000.toInt() or base, it) } }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 14.dp).drawBehind {
            drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(184.dp)
                .then(if (wheelFocused) Modifier.border(3.dp, accent, CircleShape) else Modifier)
                .onFocusChanged { if (it.isFocused) onWheelFocus() }
                .focusable()
                .pointerInput(Unit) {
                    fun pick(x: Float, y: Float) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = x - cx
                        val dy = y - cy
                        val rad = min(cx, hypot(dx, dy))
                        var h = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f
                        if (h < 0f) h += 360f
                        val s = (rad / cx).coerceIn(0f, 1f)
                        onWheel(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)) and 0xFFFFFF)
                    }
                    detectTapGestures { pick(it.x, it.y) }
                }
                .pointerInput(Unit) {
                    detectDragGestures { ch, _ ->
                        val x = ch.position.x
                        val y = ch.position.y
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = x - cx
                        val dy = y - cy
                        val rad = min(cx, hypot(dx, dy))
                        var h = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (h < 0f) h += 360f
                        val s = (rad / cx).coerceIn(0f, 1f)
                        onWheel(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)) and 0xFFFFFF)
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                    ),
                    radius = r,
                )
                drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent)), radius = r)
                val rad = hsv[1] * (r - 8.dp.toPx())
                val ang = Math.toRadians((hsv[0] - 90f).toDouble())
                val mx = center.x + cos(ang).toFloat() * rad
                val my = center.y + sin(ang).toFloat() * rad
                drawCircle(Color.White, 11.dp.toPx(), Offset(mx, my), style = Stroke(3.dp.toPx()))
                drawCircle(Color(0xFF000000.toInt() or base), 8.dp.toPx(), Offset(mx, my))
            }
        }
        Spacer(Modifier.width(36.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val label = when (target) {
                JoystickLight.Target.LEFT -> "LEFT COLOR"
                JoystickLight.Target.RIGHT -> "RIGHT COLOR"
                else -> "COLOR"
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .then(if (hexFocused) Modifier.jlFocusWash(accent) else Modifier)
                    .onFocusChanged { if (it.isFocused) onHexFocus() }
                    .drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = mono(13f, 500, JlMuted, 0.09f), modifier = Modifier.width(90.dp))
                BasicTextField(
                    value = hexDraft,
                    onValueChange = { onHex(if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}") },
                    textStyle = TextStyle(fontFamily = RiftMonoFont, fontSize = 24.sp, color = JlInk, letterSpacing = 1.4.sp),
                    cursorBrush = SolidColor(accent),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or base)).border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape))
            }
        }
    }
}

@Composable
private fun PresetRow(selected: Int, focused: Boolean, accent: Color, onPick: (Int) -> Unit, onFocused: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (focused) Modifier.jlFocusWash(accent) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable()
            .padding(vertical = 8.dp)
            .drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
    ) {
        Text("PRESETS", style = mono(13f, 500, JlMuted, 0.09f))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            JoystickLight.presets.forEach { p ->
                val sel = p.rgb == selected
                val ring by animateFloatAsState(if (sel) 1f else 0.8f, tween(260, easing = JlEase), label = "pring")
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp).ccClick(20.dp) { onPick(p.rgb) }) {
                    Box(contentAlignment = Alignment.Center) {
                        if (sel) Box(Modifier.size(50.dp).graphicsLayer { scaleX = ring; scaleY = ring }.border(2.dp, accent, CircleShape))
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or p.rgb)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape))
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(p.label, style = sans(13f, 500, if (sel) JlInk else JlMuted))
                }
            }
        }
    }
}

@Composable
private fun SliderLine(label: String, value: Int, focused: Boolean, accent: Color, min: Float, max: Float, onChange: (Float) -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .then(if (focused) Modifier.jlFocusWash(accent) else Modifier)
            .focusable()
            .drawBehind { drawLine(JlLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = mono(13f, 500, JlMuted, 0.09f), modifier = Modifier.width(120.dp))
        Box(
            Modifier
                .weight(1f)
                .height(30.dp)
                .onSizeChanged { w = it.width.coerceAtLeast(1) }
                .pointerInput(min, max) {
                    detectTapGestures { onChange(min + (it.x / w) * (max - min)) }
                }
                .pointerInput(min, max) {
                    detectDragGestures { ch, _ -> onChange(min + (ch.position.x / w).coerceIn(0f, 1f) * (max - min)) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.10f))) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(accent))
            }
            Box(
                Modifier
                    .offset { IntOffset(((w - 18.dp.toPx()) * frac).roundToInt(), 0) }
                    .size(18.dp)
                    .background(Color.White, CircleShape)
                    .then(if (focused) Modifier.border(6.dp, accent.copy(alpha = 0.28f), CircleShape) else Modifier),
            )
        }
        Text("$value%", style = riftTitle(22f, 600, accent), modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Right)
    }
}

@Composable
private fun JlFooter(toggle: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 36.dp).drawBehind {
            drawLine(JlLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
    ) {
        Hint("A", if (toggle) "TOGGLE" else "SELECT", JlOk)
        Hint("B", "BACK", Color(0xFFE05C5C))
        Hint("↔", "ADJUST", JlMuted)
    }
}

@Composable
private fun Hint(key: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(28.dp).border(1.5.dp, color.copy(alpha = 0.7f), CircleShape), contentAlignment = Alignment.Center) {
            Text(key, style = sans(13f, 600, color))
        }
        Text(label, style = mono(13f, 500, JlMuted, 0.06f))
    }
}

private fun Modifier.jlFocusWash(accent: Color): Modifier = this
    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.03f))), RoundedCornerShape(8.dp))
    .drawBehind {
        drawRect(accent, topLeft = Offset(-12.dp.toPx(), 12.dp.toPx()), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height - 24.dp.toPx()))
    }
