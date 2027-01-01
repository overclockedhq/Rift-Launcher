package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.readableOn
import com.overclocked.launcher.volume.VolumeSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val WidgetEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal val WidgetBg = Color(0xFF121116)
internal val WidgetText = Color(0xFFF2F1F5)
internal val WidgetMuted = Color(0xFF8F8D99)
internal val WidgetLine = Color.White.copy(alpha = 0.08f)
internal val WidgetHintA = Color(0xFF75C99A)
internal val WidgetHintX = Color(0xFF7CAEE8)
internal val WidgetHintY = Color(0xFFDFBD70)
internal val WidgetOnAccent = Color(0xFF171116)

@Composable
internal fun widgetReduceMotion(settled: Boolean): Boolean {
    val inspection = LocalInspectionMode.current
    return settled || inspection || LocalReduceEffects.current || VolumeSession.reducedMotion()
}

data class WidgetDetailHint(val key: String, val label: String, val color: Color?)

/**
 * Shared wide widget-detail shell used by All Games, Thermals, and
 * Battery forecast. Left live preview, opaque right panel, trapped
 * focus, entrance and exit motion from Sally's mockups.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun WidgetDetailShell(
    title: String,
    subtitle: String,
    pageLabel: String,
    tabLeft: String,
    tabRight: String,
    selectedTab: Int,
    onTab: (Int) -> Unit,
    preview: @Composable BoxScope.() -> Unit,
    body: @Composable (stacked: Boolean) -> Unit,
    hints: List<WidgetDetailHint>,
    footerNote: String,
    wallpaperPath: String?,
    onOpenFullView: () -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    onPreviewKey: (Key) -> Boolean = { false },
    previewSettled: Boolean = false,
    previewFocus: String? = null,
    openFocus: FocusRequester,
    optionsFocus: FocusRequester,
    tabLeftFocus: FocusRequester,
    tabRightFocus: FocusRequester,
    focusedId: String,
    onFocusedId: (String) -> Unit,
    aHint: String?,
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val host: @Composable () -> Unit = {
        WidgetDetailShellBody(
            title = title,
            subtitle = subtitle,
            pageLabel = pageLabel,
            tabLeft = tabLeft,
            tabRight = tabRight,
            selectedTab = selectedTab,
            onTab = onTab,
            preview = preview,
            body = body,
            hints = hints,
            footerNote = footerNote,
            wallpaperPath = wallpaperPath,
            onOpenFullView = onOpenFullView,
            onWidgetOptions = onWidgetOptions,
            onDismiss = onDismiss,
            onPreviewKey = onPreviewKey,
            settled = settled,
            previewFocus = previewFocus,
            openFocus = openFocus,
            optionsFocus = optionsFocus,
            tabLeftFocus = tabLeftFocus,
            tabRightFocus = tabRightFocus,
            focusedId = focusedId,
            onFocusedId = onFocusedId,
            aHint = aHint,
        )
    }
    if (settled) host() else Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) { host() }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun WidgetDetailShellBody(
    title: String,
    subtitle: String,
    pageLabel: String,
    tabLeft: String,
    tabRight: String,
    selectedTab: Int,
    onTab: (Int) -> Unit,
    preview: @Composable BoxScope.() -> Unit,
    body: @Composable (stacked: Boolean) -> Unit,
    hints: List<WidgetDetailHint>,
    footerNote: String,
    wallpaperPath: String?,
    onOpenFullView: () -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    onPreviewKey: (Key) -> Boolean,
    settled: Boolean,
    previewFocus: String?,
    openFocus: FocusRequester,
    optionsFocus: FocusRequester,
    tabLeftFocus: FocusRequester,
    tabRightFocus: FocusRequester,
    focusedId: String,
    onFocusedId: (String) -> Unit,
    aHint: String?,
) {
    val accent = LocalAccentColor.current
    val reduce = widgetReduceMotion(settled)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val wallBmp = rememberArtworkBitmap(context, wallpaperPath, 1080)
    var closing by remember { mutableStateOf(false) }
    val panelProgress = remember { Animatable(if (reduce) 1f else 0f) }
    val dimProgress = remember { Animatable(if (reduce) 1f else 0f) }
    val previewProgress = remember { Animatable(if (reduce) 1f else 0f) }
    val rootFocus = remember { FocusRequester() }

    fun closeThen(after: () -> Unit = onDismiss) {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduce) {
                launch { previewProgress.animateTo(0f, tween(220, easing = WidgetEase)) }
                launch { dimProgress.animateTo(0f, tween(if (reduce) 100 else 220, easing = WidgetEase)) }
                panelProgress.animateTo(0f, tween(220, easing = WidgetEase))
            }
            after()
        }
    }

    LaunchedEffect(Unit) {
        if (!reduce) {
            launch { dimProgress.animateTo(1f, tween(360, easing = WidgetEase)) }
            launch {
                delay(60)
                previewProgress.animateTo(1f, tween(420, easing = WidgetEase))
            }
            panelProgress.animateTo(1f, tween(380, easing = WidgetEase))
        }
        delay(50)
        val target = when (previewFocus) {
            "options" -> optionsFocus
            "tab0" -> tabLeftFocus
            "tab1" -> tabRightFocus
            else -> openFocus
        }
        runCatching { target.requestFocus() }
    }
    LaunchedEffect(closing) {
        if (closing && reduce) {
            delay(100)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoCol = maxWidth > maxHeight
        val previewW = if (twoCol) canvasPx(660f) else 0.dp
        val panelW = if (twoCol) maxWidth - previewW else maxWidth
        val padH = canvasPx(52f)
        val previewShift = canvasPxValue(24f)

        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF08070C).copy(alpha = 0.62f * dimProgress.value))
                .pointerInput(Unit) { detectTapGestures { closeThen() } },
        )

        if (twoCol) {
            Box(
                Modifier
                    .width(previewW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        alpha = previewProgress.value
                        translationX = if (reduce) 0f else (1f - previewProgress.value) * -previewShift
                        val s = if (reduce) 1f else 0.97f + 0.03f * previewProgress.value
                        scaleX = s
                        scaleY = s
                    }
                    .background(WidgetBg),
            ) {
                if (wallBmp != null) {
                    Image(
                        wallBmp,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x52121116),
                                    Color(0x26121116),
                                    Color(0xDB121116),
                                    WidgetBg,
                                )
                            )
                        )
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = canvasPx(52f), end = canvasPx(52f), top = canvasPx(52f)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("ON YOUR HOME", style = mono(canvasSp(13f), 500, Color(0xFFD0CDD6), 0.12f))
                    Text(pageLabel.uppercase(), style = mono(canvasSp(13f), 500, Color(0xFFD0CDD6), 0.12f))
                }
                preview()
            }
        }

        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .width(panelW)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = if (reduce) 0f else (1f - panelProgress.value) * size.width
                    alpha = if (reduce) panelProgress.value else 1f
                }
                .background(WidgetBg)
                .drawBehind {
                    drawLine(WidgetLine, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 1f)
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(rootFocus)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.Back, Key.ButtonB, Key.Escape -> { closeThen(); true }
                        Key.ButtonX -> { onWidgetOptions(); true }
                        Key.ButtonL2 -> { onTab(0); true }
                        Key.ButtonR2 -> { onTab(1); true }
                        else -> onPreviewKey(e.key)
                    }
                },
        ) {
            WidgetEnter(0, reduce) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(164f))
                        .padding(horizontal = padH)
                        .padding(top = canvasPx(12f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = riftTitle(canvasSp(56f), 600, WidgetText, 1.1f), maxLines = 1)
                        Spacer(Modifier.height(canvasPx(8f)))
                        Text(subtitle, style = sans(canvasSp(19f), 500, WidgetMuted), maxLines = 1)
                    }
                    Text(
                        "WIDGET DETAIL",
                        style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f),
                        modifier = Modifier.align(Alignment.Top).padding(top = canvasPx(43f)),
                    )
                }
            }
            WidgetEnter(1, reduce) {
                WidgetSectionTabs(
                    left = tabLeft,
                    right = tabRight,
                    selected = selectedTab,
                    leftFocus = tabLeftFocus,
                    rightFocus = tabRightFocus,
                    focusedId = focusedId,
                    onFocusedId = onFocusedId,
                    onTab = onTab,
                    padH = padH,
                )
            }
            WidgetEnter(2, reduce) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(116f))
                        .padding(horizontal = padH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(48f)),
                ) {
                    WidgetPrimaryButton(
                        label = "Open full view",
                        focusRequester = openFocus,
                        focused = focusedId == "open",
                        onFocused = { onFocusedId("open") },
                        onClick = onOpenFullView,
                    )
                    WidgetTextAction(
                        label = "Widget options",
                        icon = CcIcons.Pencil,
                        keyHint = "X",
                        focusRequester = optionsFocus,
                        focused = focusedId == "options",
                        onFocused = { onFocusedId("options") },
                        onClick = onWidgetOptions,
                    )
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (!twoCol) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = padH),
            ) {
                WidgetEnter(3, reduce) { body(!twoCol) }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(76f))
                    .drawBehind {
                        drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1f)
                    }
                    .padding(horizontal = padH),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val shown = buildList {
                    if (aHint != null) add(WidgetDetailHint("A", aHint, WidgetHintA))
                    addAll(hints)
                }
                shown.forEach { hint ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = canvasPx(28f)),
                    ) {
                        Text(hint.key, style = mono(canvasSp(13f), 700, hint.color ?: WidgetMuted))
                        Spacer(Modifier.width(canvasPx(9f)))
                        Text(hint.label.uppercase(), style = mono(canvasSp(13f), 500, Color(0xFFC6C3CE), 0.04f))
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(footerNote.uppercase(), style = mono(canvasSp(12f), 500, WidgetMuted, 0.08f))
            }
        }
    }
}

@Composable
private fun WidgetSectionTabs(
    left: String,
    right: String,
    selected: Int,
    leftFocus: FocusRequester,
    rightFocus: FocusRequester,
    focusedId: String,
    onFocusedId: (String) -> Unit,
    onTab: (Int) -> Unit,
    padH: androidx.compose.ui.unit.Dp,
) {
    val accent = LocalAccentColor.current
    var leftX by remember { mutableFloatStateOf(0f) }
    var leftW by remember { mutableFloatStateOf(0f) }
    var rightX by remember { mutableFloatStateOf(0f) }
    var rightW by remember { mutableFloatStateOf(0f) }
    val underlineX = remember { Animatable(0f) }
    val underlineW = remember { Animatable(0f) }
    val reduce = widgetReduceMotion(false)
    val underlineH = canvasPxValue(3f)
    LaunchedEffect(selected, leftX, leftW, rightX, rightW) {
        val x = if (selected == 0) leftX else rightX
        val w = if (selected == 0) leftW else rightW
        if (reduce) {
            underlineX.snapTo(x); underlineW.snapTo(w)
        } else {
            launch { underlineX.animateTo(x, tween(260, easing = WidgetEase)) }
            underlineW.animateTo(w, tween(260, easing = WidgetEase))
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(60f))
            .padding(horizontal = padH)
            .drawBehind {
                drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                drawRect(
                    accent,
                    topLeft = Offset(underlineX.value, size.height - underlineH),
                    size = androidx.compose.ui.geometry.Size(underlineW.value, underlineH),
                )
            },
    ) {
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(32f)),
        ) {
            WidgetTab(left, selected == 0, focusedId == "tab0", leftFocus, { onFocusedId("tab0") }, { onTab(0) }) {
                leftX = it.first; leftW = it.second
            }
            WidgetTab(right, selected == 1, focusedId == "tab1", rightFocus, { onFocusedId("tab1") }, { onTab(1) }) {
                rightX = it.first; rightW = it.second
            }
            Spacer(Modifier.weight(1f))
            Text("LT / RT   SWITCH SECTION", style = mono(canvasSp(12f), 500, WidgetMuted, 0.06f))
        }
    }
}

@Composable
private fun WidgetTab(
    label: String,
    selected: Boolean,
    focused: Boolean,
    requester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onGeom: (Pair<Float, Float>) -> Unit,
) {
    val accent = LocalAccentColor.current
    Text(
        label,
        style = sans(canvasSp(20f), 600, if (selected || focused) WidgetText else WidgetMuted),
        modifier = Modifier
            .onGloballyPositioned {
                onGeom(it.positionInParent().x to it.size.width.toFloat())
            }
            .focusRequester(requester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable()
            .clickable(onClick = onClick)
            .then(
                if (focused) Modifier.background(
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent))
                ) else Modifier
            )
            .padding(bottom = canvasPx(3f)),
    )
}

@Composable
fun WidgetPrimaryButton(
    label: String,
    focusRequester: FocusRequester,
    focused: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    widthPx: Float = 320f,
    heightPx: Float = 64f,
    enabled: Boolean = true,
) {
    val accent = LocalAccentColor.current
    val outlineOffset = canvasPxValue(4f)
    val outlineWidth = canvasPxValue(2f)
    Row(
        modifier
            .width(canvasPx(widthPx))
            .height(canvasPx(heightPx))
            .background(if (enabled) accent else accent.copy(alpha = 0.35f), RoundedCornerShape(canvasPx(8f)))
            .then(
                if (focused) Modifier.drawBehind {
                    val o = outlineOffset
                    drawRect(
                        WidgetText,
                        topLeft = Offset(-o, -o),
                        size = androidx.compose.ui.geometry.Size(size.width + o * 2, size.height + o * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = outlineWidth),
                    )
                } else Modifier
            )
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable(enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = canvasPx(28f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = riftTitle(canvasSp(23f), 700, accent.readableOn()))
        Text("→", style = riftTitle(canvasSp(23f), 700, accent.readableOn()))
    }
}

@Composable
fun WidgetTextAction(
    label: String,
    icon: ImageVector,
    keyHint: String?,
    focusRequester: FocusRequester,
    focused: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .height(canvasPx(56f))
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable()
            .clickable(onClick = onClick)
            .then(
                if (focused) Modifier.background(
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent))
                ) else Modifier
            )
            .padding(horizontal = canvasPx(8f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
    ) {
        Icon(icon, null, tint = WidgetText, modifier = Modifier.size(canvasPx(22f)))
        Text(label, style = sans(canvasSp(20f), 600, WidgetText))
        if (keyHint != null) {
            Text(keyHint, style = mono(canvasSp(13f), 700, WidgetHintX))
        }
    }
}

@Composable
internal fun WidgetEnter(index: Int, reduce: Boolean, content: @Composable () -> Unit) {
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    val shift = canvasPxValue(28f)
    LaunchedEffect(Unit) {
        if (!reduce) {
            delay(50L + index * 45L)
            progress.animateTo(1f, tween(340, easing = WidgetEase))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationX = if (reduce) 0f else (1f - progress.value) * shift
        }
    ) { content() }
}

@Composable
internal fun WidgetFocusWash(
    focused: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val accent = LocalAccentColor.current
    val bar = canvasPxValue(3f)
    Box(
        modifier.then(
            if (focused) Modifier
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.03f))))
                .drawBehind {
                    drawRect(accent, size = androidx.compose.ui.geometry.Size(bar, size.height))
                }
            else Modifier
        )
    ) { content() }
}

internal fun Modifier.widgetRowFocus(
    requester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
): Modifier = this
    .focusRequester(requester)
    .onFocusChanged { if (it.isFocused) onFocused() }
    .focusable()
    .clickable(onClick = onClick)
