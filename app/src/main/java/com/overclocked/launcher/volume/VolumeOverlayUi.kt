package com.overclocked.launcher.volume

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val Accent = Color(0xFFE05C5C)
private val Ink = Color(0xFFF2F1F5)
private val Muted = Color(0xFF8F8D99)
private val Label = Color(0xFFE4E2E9)
private val Soft = Color(0xFFC9C6D2)
private val Line = Color(0x14FFFFFF)

@Composable
internal fun VolumeOverlayPanel(
    state: VolumeUiState,
    uiScale: Float,
    inApp: Boolean = false,
    previewSettled: Boolean = false,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val screenW: Float
        val screenH: Float
        if (inApp) {
            val dm = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
            screenW = dm.widthPixels.toFloat()
            screenH = dm.heightPixels.toFloat()
        } else {
            val dm = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
            screenW = dm.widthPixels.toFloat()
            screenH = dm.heightPixels.toFloat()
        }
        val scale = overlayPanelScale(screenW.roundToInt(), screenH.roundToInt(), uiScale)
        CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
            VolumeOverlayStage(state = state, previewSettled = previewSettled)
        }
    }
}

@Composable
private fun VolumeOverlayStage(state: VolumeUiState, previewSettled: Boolean = false) {
    val reduced = VolumeSession.reducedMotion()
    val slide = remember { Animatable(if (previewSettled) 0f else 32f) }
    val fade = remember { Animatable(if (previewSettled) 1f else 0f) }
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(state.visible, state.hiding, previewSettled) {
        if (previewSettled) {
            shown = true
            slide.snapTo(0f)
            fade.snapTo(1f)
            return@LaunchedEffect
        }
        if (state.visible && !state.hiding) {
            shown = true
            if (reduced) {
                slide.snapTo(0f)
                fade.snapTo(1f)
            } else {
                if (slide.value > 16f) {
                    slide.snapTo(32f)
                    fade.snapTo(0f)
                }
                launch { slide.animateTo(0f, tween(280, easing = Ease)) }
                fade.animateTo(1f, tween(210, easing = Ease))
            }
        } else if (state.hiding || (!state.visible && shown)) {
            if (reduced) {
                fade.snapTo(0f)
                slide.snapTo(32f)
            } else {
                launch { slide.animateTo(32f, tween(220, easing = Ease)) }
                fade.animateTo(0f, tween(220, easing = Ease))
            }
            shown = false
        }
    }

    if (!state.visible && !state.hiding && fade.value == 0f) return

    val width by animateFloatAsState(
        targetValue = if (state.expanded) VOLUME_EXPANDED_W else VOLUME_COMPACT_W,
        animationSpec = tween(if (reduced) 1 else 300, easing = Ease),
        label = "overlayWidth",
    )
    val level = state.levels[state.stream]
    val percent = level?.percent ?: 0
    val muted = level?.muted == true
    val toneTarget = if (muted) Muted else Accent
    val toneAnim by animateFloatAsState(
        targetValue = if (muted) 1f else 0f,
        animationSpec = tween(if (reduced) 1 else 160, easing = Ease),
        label = "tone",
    )
    val tone = lerpColor(Accent, Muted, toneAnim)
    val shake = remember { Animatable(0f) }
    val dim = remember { Animatable(1f) }
    LaunchedEffect(state.muteTick) {
        if (state.muteTick == 0 || reduced) return@LaunchedEffect
        shake.snapTo(0f)
        dim.snapTo(1f)
        launch {
            dim.animateTo(0.65f, tween(70))
            dim.animateTo(1f, tween(190))
        }
        shake.animateTo(-4f, tween(47))
        shake.animateTo(4f, tween(47))
        shake.animateTo(-2f, tween(47))
        shake.animateTo(1f, tween(47))
        shake.animateTo(-1f, tween(36))
        shake.animateTo(0f, tween(36))
    }

    Box(
        Modifier.fillMaxSize(),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset { IntOffset(slide.value.roundToInt(), 0) }
                .graphicsLayer { alpha = fade.value }
                .width(width.dp)
                .height(VOLUME_HEIGHT.dp)
                .pointerInput(Unit) {
                    detectTapGestures { VolumeSession.bumpInput() }
                },
        ) {
            GlassLayer(
                expanded = state.expanded,
                blur = state.blurEnabled,
                modifier = Modifier.fillMaxSize(),
            )
            Row(Modifier.fillMaxSize()) {
                if (width > 90f) {
                    ExpandedPane(
                        state = state,
                        tone = tone,
                        muted = muted,
                        reduced = reduced,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 18.dp, top = 27.dp, end = 14.dp),
                    )
                    Box(
                        Modifier
                            .padding(top = 32.dp)
                            .width(1.dp)
                            .height(368.dp)
                            .background(Line),
                    )
                }
                MainColumn(
                    state = state,
                    percent = percent,
                    muted = muted,
                    tone = tone,
                    shakeX = shake.value,
                    dim = dim.value,
                    reduced = reduced,
                    modifier = Modifier
                        .width(80.dp)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun GlassLayer(expanded: Boolean, blur: Boolean, modifier: Modifier) {
    val left = when {
        expanded && !blur -> 0.62f
        expanded -> 0.52f
        !blur -> 0.48f
        else -> 0.36f
    }
    val mid = when {
        expanded && !blur -> 0.82f
        expanded -> 0.74f
        !blur -> 0.66f
        else -> 0.55f
    }
    val right = when {
        expanded && !blur -> 0.86f
        expanded -> 0.76f
        !blur -> 0.74f
        else -> 0.62f
    }
    val fade = if (expanded) 14f else 10f
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        (fade / size.width).coerceIn(0.02f, 0.4f) to Color.Black,
                        1f to Color.Black,
                    ),
                    blendMode = BlendMode.DstIn,
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.05f to Color.Black,
                        0.95f to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            .background(
                Brush.horizontalGradient(
                    0f to Color(0xFF121116).copy(alpha = left),
                    0.22f to Color(0xFF121116).copy(alpha = mid),
                    1f to Color(0xFF121116).copy(alpha = right),
                ),
            )
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            },
    )
}

@Composable
private fun MainColumn(
    state: VolumeUiState,
    percent: Int,
    muted: Boolean,
    tone: Color,
    shakeX: Float,
    dim: Float,
    reduced: Boolean,
    modifier: Modifier,
) {
    val label = when {
        muted -> "MUTED"
        state.dir == VolumeDir.UP -> "↑ ${state.stream.compactLabel}"
        state.dir == VolumeDir.DOWN -> "↓ ${state.stream.compactLabel}"
        else -> state.stream.compactLabel
    }
    Column(
        modifier
            .graphicsLayer {
                translationX = shakeX
                alpha = dim
            }
            .padding(top = 27.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = RiftMonoFont,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.2.sp,
                color = Label,
                shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1f), 4f),
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        NumberRoll(percent = percent, color = tone, reduced = reduced)
        Spacer(Modifier.height(20.dp))
        VolumeTrack(
            percent = percent,
            tone = tone,
            muted = muted,
            reduced = reduced,
        )
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .size(30.dp)
                .pointerInput(muted, state.stream) {
                    detectTapGestures {
                        VolumeSession.toggleMute()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            VolumeGlyph(stream = state.stream, muted = muted, percent = percent, color = tone, size = 21f)
        }
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier
                .width(64.dp)
                .height(26.dp)
                .pointerInput(state.expanded) {
                    detectTapGestures { VolumeSession.toggleExpanded() }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Chevron(left = !state.expanded, color = Soft)
            Spacer(Modifier.width(3.dp))
            Text(
                if (state.expanded) "Less" else "More",
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Soft,
                ),
            )
        }
    }
}

@Composable
private fun NumberRoll(percent: Int, color: Color, reduced: Boolean) {
    var shown by remember { mutableIntStateOf(percent) }
    var outgoing by remember { mutableStateOf<Int?>(null) }
    val incomingY = remember { Animatable(0f) }
    val incomingA = remember { Animatable(1f) }
    val outgoingY = remember { Animatable(0f) }
    val outgoingA = remember { Animatable(0f) }
    LaunchedEffect(percent) {
        if (percent == shown) return@LaunchedEffect
        val rising = percent > shown
        outgoing = shown
        shown = percent
        if (reduced) {
            incomingY.snapTo(0f)
            incomingA.snapTo(1f)
            outgoing = null
            return@LaunchedEffect
        }
        incomingY.snapTo(if (rising) 28f else -28f)
        incomingA.snapTo(0f)
        outgoingY.snapTo(0f)
        outgoingA.snapTo(1f)
        launch { incomingY.animateTo(0f, tween(230, easing = Ease)) }
        launch { incomingA.animateTo(1f, tween(230, easing = Ease)) }
        launch { outgoingY.animateTo(if (rising) -22f else 22f, tween(150, easing = Ease)) }
        outgoingA.animateTo(0f, tween(150, easing = Ease))
        outgoing = null
    }
    val hundred = percent >= 100
    Row(
        Modifier.height(43.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .height(43.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            outgoing?.let { old ->
                Text(
                    "$old",
                    modifier = Modifier.graphicsLayer {
                        translationY = outgoingY.value
                        alpha = outgoingA.value
                    },
                    style = numberStyle(hundred, color),
                )
            }
            Text(
                "$shown",
                modifier = Modifier.graphicsLayer {
                    translationY = incomingY.value
                    alpha = incomingA.value
                },
                style = numberStyle(if (shown >= 100) true else hundred, color),
            )
        }
        Text(
            "%",
            modifier = Modifier
                .align(Alignment.Top)
                .padding(top = if (hundred) 10.dp else 7.dp, start = 1.dp),
            style = TextStyle(
                fontFamily = RiftTitleFont,
                fontWeight = FontWeight.Medium,
                fontSize = if (hundred) 11.sp else 13.sp,
                color = color,
            ),
        )
    }
}

private fun numberStyle(hundred: Boolean, color: Color) = TextStyle(
    fontFamily = RiftTitleFont,
    fontWeight = FontWeight.Medium,
    fontSize = if (hundred) 29.sp else 37.sp,
    lineHeight = 43.sp,
    letterSpacing = if (hundred) (-0.065f * 29f).sp else (-0.045f * 37f).sp,
    color = color,
    textAlign = TextAlign.Center,
)

@Composable
private fun VolumeTrack(percent: Int, tone: Color, muted: Boolean, reduced: Boolean) {
    val fill by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(if (reduced) 1 else 240, easing = Ease),
        label = "fill",
    )
    Box(
        Modifier
            .width(60.dp)
            .height(222.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val p = ((1f - offset.y / size.height) * 100f).roundToInt()
                    VolumeSession.setPercent(p)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    val p = ((1f - change.position.y / size.height) * 100f).roundToInt()
                    VolumeSession.setPercent(p)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.width(13.dp).height(222.dp)) {
            val trackW = 3.dp.toPx()
            val left = (size.width - trackW) / 2f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(left, 0f),
                size = Size(trackW, size.height),
            )
            val fillH = size.height * fill
            if (fillH > 0f) {
                if (!muted) {
                    drawRoundRect(
                        color = tone.copy(alpha = 0.45f),
                        topLeft = Offset(left - 2.dp.toPx(), size.height - fillH),
                        size = Size(trackW + 4.dp.toPx(), fillH),
                    )
                }
                drawRoundRect(
                    color = tone,
                    topLeft = Offset(left, size.height - fillH),
                    size = Size(trackW, fillH),
                )
            }
            val markerY = (size.height * (1f - fill) - 1.dp.toPx()).coerceIn(0f, size.height - 2.dp.toPx())
            drawRoundRect(
                color = tone,
                topLeft = Offset(0f, markerY),
                size = Size(13.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun ExpandedPane(
    state: VolumeUiState,
    tone: Color,
    muted: Boolean,
    reduced: Boolean,
    modifier: Modifier,
) {
    val items = 7
    Column(modifier) {
        StaggerItem(0, state.expanded, reduced) {
            Text(
                "SOUND",
                style = TextStyle(
                    fontFamily = RiftMonoFont,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 1.2.sp,
                    color = Soft,
                ),
            )
        }
        StaggerItem(1, state.expanded, reduced) {
            Text(
                "Volume",
                style = TextStyle(
                    fontFamily = RiftTitleFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 30.sp,
                    color = Ink,
                ),
                modifier = Modifier.padding(top = 5.dp),
            )
        }
        StaggerItem(2, state.expanded, reduced) {
            StreamTabs(selected = state.stream, reduced = reduced)
        }
        StaggerItem(3, state.expanded, reduced) {
            Text(
                state.stream.description,
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Soft,
                ),
                modifier = Modifier.padding(top = 14.dp).height(22.dp),
                maxLines = 1,
            )
        }
        StaggerItem(4, state.expanded, reduced) {
            Column(Modifier.padding(top = 14.dp)) {
                VolumeStream.entries.forEach { stream ->
                    StreamRow(
                        stream = stream,
                        level = state.levels[stream],
                        selected = stream == state.stream,
                        tone = tone,
                        reduced = reduced,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        StaggerItem(5, state.expanded, reduced) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val dndOn = VolumeSession.dndEnabled(context)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(dndOn) { detectTapGestures { VolumeSession.toggleDnd(context) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (dndOn) "Do Not Disturb on" else "Do Not Disturb",
                    style = TextStyle(
                        fontFamily = RiftTitleFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (dndOn) Accent else Muted,
                    ),
                )
            }
        }
        StaggerItem(6, state.expanded, reduced) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.pointerInput(muted) { detectTapGestures { VolumeSession.toggleMute() } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VolumeGlyph(
                        stream = state.stream,
                        muted = !muted,
                        percent = state.levels[state.stream]?.percent ?: 0,
                        color = Ink,
                        size = 16f,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (muted) "Unmute" else "Mute",
                        style = TextStyle(
                            fontFamily = RiftTitleFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Ink,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                    KeyHint("M")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { VolumeSession.toggleExpanded(false) }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Collapse",
                            style = TextStyle(
                                fontFamily = RiftTitleFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = Muted,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Chevron(left = false, color = Muted)
                    }
                    Spacer(Modifier.width(6.dp))
                    KeyHint("←")
                    Spacer(Modifier.width(2.dp))
                    KeyHint("→")
                }
            }
        }
        @Suppress("UNUSED_VARIABLE")
        val unusedItems = items
    }
}

@Composable
private fun StaggerItem(
    index: Int,
    expanded: Boolean,
    reduced: Boolean,
    content: @Composable () -> Unit,
) {
    val alpha = remember { Animatable(if (expanded) 1f else 0f) }
    val shift = remember { Animatable(if (expanded) 0f else 10f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            if (reduced) {
                alpha.snapTo(1f)
                shift.snapTo(0f)
            } else {
                alpha.snapTo(0f)
                shift.snapTo(10f)
                delay(50L + index * 28L)
                launch { shift.animateTo(0f, tween(250, easing = Ease)) }
                alpha.animateTo(1f, tween(250, easing = Ease))
            }
        } else {
            if (reduced) {
                alpha.snapTo(0f)
            } else {
                alpha.animateTo(0f, tween(140))
            }
        }
    }
    Box(
        Modifier.graphicsLayer {
            this.alpha = alpha.value
            translationX = shift.value
        },
    ) { content() }
}

@Composable
private fun StreamTabs(selected: VolumeStream, reduced: Boolean) {
    val density = LocalDensity.current
    var underlineX by remember { mutableFloatStateOf(0f) }
    var underlineW by remember { mutableFloatStateOf(36f) }
    val x by animateFloatAsState(underlineX, tween(if (reduced) 1 else 230, easing = Ease), label = "tabX")
    val w by animateFloatAsState(underlineW, tween(if (reduced) 1 else 230, easing = Ease), label = "tabW")
    Column(Modifier.padding(top = 22.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            VolumeStream.entries.forEach { stream ->
                val on = stream == selected
                Text(
                    stream.tabLabel,
                    modifier = Modifier
                        .pointerInput(stream) {
                            detectTapGestures { VolumeSession.selectStream(stream) }
                        }
                        .padding(bottom = 11.dp)
                        .onGloballyPositioned { coords ->
                            if (!on) return@onGloballyPositioned
                            val parent = coords.parentLayoutCoordinates ?: return@onGloballyPositioned
                            val leftPx = parent.localPositionOf(coords, Offset.Zero).x
                            underlineX = with(density) { leftPx.toDp().value }
                            underlineW = with(density) { coords.size.width.toDp().value }
                        },
                    style = TextStyle(
                        fontFamily = RiftTitleFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = if (on) Ink else Muted,
                    ),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            Box(
                Modifier
                    .offset(x.dp, 0.dp)
                    .width(w.dp)
                    .height(2.dp)
                    .background(Accent),
            )
        }
    }
}

@Composable
private fun StreamRow(
    stream: VolumeStream,
    level: StreamLevel?,
    selected: Boolean,
    tone: Color,
    reduced: Boolean,
) {
    val muted = level?.muted == true
    val percent = level?.percent ?: 0
    val fill by animateFloatAsState(
        (percent / 100f).coerceIn(0f, 1f),
        tween(if (reduced) 1 else 240, easing = Ease),
        label = "rowFill",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            listOf(Accent.copy(alpha = 0.16f), Accent.copy(alpha = 0.035f)),
                        ),
                    )
                } else Modifier,
            )
            .pointerInput(stream) { detectTapGestures { VolumeSession.selectStream(stream) } }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(Modifier.width(2.dp).height(52.dp).background(Accent))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            stream.tabLabel,
            modifier = Modifier.width(if (selected) 88.dp else 96.dp),
            style = TextStyle(
                fontFamily = RiftBodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = if (selected) Ink else Soft,
            ),
            maxLines = 1,
        )
        Box(
            Modifier
                .weight(1f)
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill)
                    .background(if (selected && !muted) tone else Muted),
            )
        }
        Text(
            if (muted) "Muted" else "$percent%",
            modifier = Modifier.width(43.dp),
            style = TextStyle(
                fontFamily = if (muted) RiftBodyFont else RiftTitleFont,
                fontWeight = FontWeight.Medium,
                fontSize = if (muted) 11.sp else 15.sp,
                color = if (selected && !muted) tone else Soft,
                textAlign = TextAlign.End,
            ),
        )
    }
}

@Composable
private fun KeyHint(text: String) {
    Box(
        Modifier
            .size(19.dp)
            .background(Color.Transparent, CircleShape)
            .then(Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        Text(
            text,
            style = TextStyle(
                fontFamily = RiftMonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = Muted,
            ),
        )
    }
}

@Composable
private fun Chevron(left: Boolean, color: Color) {
    Canvas(Modifier.size(12.dp)) {
        val p = Path()
        if (left) {
            p.moveTo(size.width * 0.62f, size.height * 0.22f)
            p.lineTo(size.width * 0.32f, size.height * 0.5f)
            p.lineTo(size.width * 0.62f, size.height * 0.78f)
        } else {
            p.moveTo(size.width * 0.38f, size.height * 0.22f)
            p.lineTo(size.width * 0.68f, size.height * 0.5f)
            p.lineTo(size.width * 0.38f, size.height * 0.78f)
        }
        drawPath(p, color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun VolumeGlyph(
    stream: VolumeStream,
    muted: Boolean,
    percent: Int,
    color: Color,
    size: Float,
) {
    Canvas(Modifier.size(size.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx() * (size / 21f).coerceAtLeast(0.7f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        // Sally prototype paths, 24x24 viewBox, stroke 1.7, round caps.
        val protoStroke = Stroke(width = 1.7f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (stream != VolumeStream.MEDIA) {
            val bell = Path().apply {
                moveTo(6f * sx, 8f * sy)
                cubicTo(6f * sx, 4.7f * sy, 8.7f * sx, 2f * sy, 12f * sx, 2f * sy)
                cubicTo(15.3f * sx, 2f * sy, 18f * sx, 4.7f * sy, 18f * sx, 8f * sy)
                cubicTo(18f * sx, 15f * sy, 21f * sx, 15f * sy, 21f * sx, 17f * sy)
                lineTo(3f * sx, 17f * sy)
                cubicTo(3f * sx, 15f * sy, 6f * sx, 15f * sy, 6f * sx, 8f * sy)
            }
            drawPath(bell, color, style = protoStroke)
            val clapper = Path().apply {
                moveTo(10.3f * sx, 21f * sy)
                cubicTo(10.7f * sx, 21.6f * sy, 11.3f * sx, 22f * sy, 12f * sx, 22f * sy)
                cubicTo(12.7f * sx, 22f * sy, 13.3f * sx, 21.6f * sy, 13.7f * sx, 21f * sy)
            }
            drawPath(clapper, color, style = protoStroke)
            if (muted) drawLine(color, p(4f, 4f), p(20f, 20f), strokeWidth = protoStroke.width, cap = StrokeCap.Round)
        } else {
            val speaker = Path().apply {
                moveTo(11f * sx, 5f * sy)
                lineTo(6f * sx, 9f * sy)
                lineTo(2f * sx, 9f * sy)
                lineTo(2f * sx, 15f * sy)
                lineTo(6f * sx, 15f * sy)
                lineTo(11f * sx, 19f * sy)
                close()
            }
            drawPath(speaker, color, style = protoStroke)
            if (muted || percent <= 0) {
                drawLine(color, p(22f, 9f), p(16f, 15f), strokeWidth = protoStroke.width, cap = StrokeCap.Round)
                drawLine(color, p(16f, 9f), p(22f, 15f), strokeWidth = protoStroke.width, cap = StrokeCap.Round)
            } else {
                val wave1 = Path().apply {
                    moveTo(15.5f * sx, 8.5f * sy)
                    cubicTo(16.8f * sx, 9.8f * sy, 16.8f * sx, 14.2f * sy, 15.5f * sx, 15.5f * sy)
                }
                drawPath(wave1, color, style = protoStroke)
                if (percent > 45) {
                    val wave2 = Path().apply {
                        moveTo(19f * sx, 5f * sy)
                        cubicTo(21.5f * sx, 7.5f * sy, 21.5f * sx, 16.5f * sy, 19f * sx, 19f * sy)
                    }
                    drawPath(wave2, color, style = protoStroke)
                }
            }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)
