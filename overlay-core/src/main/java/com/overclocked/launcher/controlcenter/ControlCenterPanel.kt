package com.overclocked.launcher.controlcenter

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.composed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.fillMaxHeight
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.platform.LocalDensity

internal val PERF_LABELS = listOf(0 to "Standard", 1 to "Performance", 2 to "High")
internal val FAN_LABELS = listOf(0 to "Off", 1 to "Quiet", 4 to "Smart", 5 to "Sport")
internal const val PERF_HIGH = 2
internal val HIGH_PERF_DISABLED_FANS = setOf(0, 1)

fun fanLabel(v: Int?) = FAN_LABELS.firstOrNull { it.first == v }?.second ?: "–"
fun perfLabel(v: Int?) = PERF_LABELS.firstOrNull { it.first == v }?.second ?: "–"

/**
 * The glass panel itself (no veil, no window). All sizes are mockup CSS px
 * (see [Cc]); wrap in [ControlCenterScale] when hosting on a device.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ControlCenterPanel(ui: CcUi, actions: CcActions, modifier: Modifier = Modifier, drawHandle: Boolean = true, handleInside: Boolean = false, showStatusPill: Boolean = true) {
    val accent = ui.accent
    val cfg = ui.config
    val glass by OverlayRuntime.host().glassTheme.collectAsState(CcRefreshFlags.glass)
    val reduceHost by OverlayRuntime.host().reduceEffects.collectAsState(CcRefreshFlags.reduceMotion)
    val refresh = glass
    val right = cfg.panelSide == PanelSide.RIGHT
    val shape = if (refresh) {
        if (right) RoundedCornerShape(topStart = 36.dp) else RoundedCornerShape(topEnd = 36.dp)
    } else if (right) RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
    else RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    val sign = if (right) -1f else 1f
    val panelW = if (refresh) CcRefreshWidth else cfg.panelWidth.px

    // Top-right overlay options dropdown: open state lives in CcPanelState so B / Back can close it.
    val menuOpen by CcPanelState.overlayMenuOpenFlow.collectAsState()
    val gamerCardOpen by CcPanelState.ccGamerCardOpenFlow.collectAsState()
    val menuAllowed = ui.view == CcView.OPEN && !ui.wifiDetail && !ui.stickDetail && !gamerCardOpen
    var menuMounted by remember { mutableStateOf(false) }
    val showMenu = menuOpen && menuAllowed
    LaunchedEffect(showMenu) { if (showMenu) menuMounted = true }
    var menuAnchor by remember { mutableStateOf<Rect?>(null) }
    var panelRoot by remember { mutableStateOf(Offset.Zero) }
    // Dec 16: tapping the live overlay opens the panel with its overlay options open.
    LaunchedEffect(ui.overlayOptionsOpen) { if (ui.overlayOptionsOpen) CcPanelState.overlayMenuOpen = true }
    LaunchedEffect(menuAllowed) { if (!menuAllowed) CcPanelState.overlayMenuOpen = false }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { CcPanelState.overlayMenuOpen = false } }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalCcAccent provides accent,
        LocalCcShowStatusPill provides showStatusPill,
        LocalCcRefresh provides refresh,
        LocalCcReduceMotion provides reduceHost,
        LocalCcOverlayMenuAnchor provides { r: Rect -> menuAnchor = r.translate(-panelRoot) },
    ) {
        Box(modifier.width(panelW.dp).fillMaxHeight().onGloballyPositioned { panelRoot = it.positionInRoot() }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (refresh) Modifier else Modifier.glow(Color.Black.copy(alpha = 0.55f), 80.dp, shape, dx = (24 * sign).dp).glow(accent.copy(alpha = 0.18f), 40.dp, shape, dx = (8 * sign).dp))
                    .clip(shape)
                    .drawBehind {
                        if (refresh) drawRefreshGlass(accent, right)
                        else drawGlass(accent, if (ui.solidTiles) 0.97f else (ui.launcherTileOpacity ?: cfg.glass).coerceIn(0.2f, 1f), right)
                    }
            )
            Box(
                Modifier.fillMaxSize()
                    // While the dropdown is open, focus stays inside it (the panel underneath cannot take focus).
                    .focusProperties { enter = { if (showMenu) androidx.compose.ui.focus.FocusRequester.Cancel else androidx.compose.ui.focus.FocusRequester.Default } }
                    .focusGroup()
            ) {
                val bodyPad = if (refresh) Modifier.fillMaxSize()
                else Modifier
                    .fillMaxSize()
                    .padding(start = if (right) 26.dp else 24.dp, end = if (right) 24.dp else 26.dp, top = 22.dp, bottom = 14.dp)
                androidx.compose.animation.Crossfade(
                    targetState = gamerCardOpen,
                    animationSpec = tween(180),
                    label = "ccGamerCard",
                ) { cardOpen ->
                    if (cardOpen) {
                        Box(bodyPad) {
                            OverlayRuntime.host().GamerCardPanel(accent) { CcPanelState.ccGamerCardOpen = false }
                        }
                    } else {
                        ScrollingPanelBody(ui, actions, bodyPad)
                    }
                }
            }
            if (menuMounted) {
                if (refresh) RefreshOverlayPopover(ui, actions, accent, closing = !showMenu) { menuMounted = false }
                else if (showMenu) OverlayOptionsDropdown(ui, actions, if (cfg.hidden(CcSection.HEADER)) null else menuAnchor)
                else menuMounted = false
            }
            // If the header module was removed in edit mode, keep the options reachable at the top right.
            if (cfg.hidden(CcSection.HEADER) && !showMenu && menuAllowed) {
                Box(Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 18.dp)) { OverlayOptionsMenuButton(accent) }
            }
            if (drawHandle && !refresh) {
                Box(
                    Modifier
                        .align(if (right) Alignment.CenterStart else Alignment.CenterEnd)
                        .offset(x = if (handleInside) 0.dp else if (right) (-7).dp else 7.dp)
                        .size(7.dp, 88.dp)
                        .glow(accent.copy(alpha = 0.8f), 16.dp, Pill)
                        .background(accent, Pill)
                )
            }
        }
    }
}

/** Dec 16: room kept free at the bottom so a Blade toast never collides with the panel content. */
private val BladeToastClearance = 56.dp

/**
 * v0.3.3: the panel is bigger (the activity scales the whole panel up) and the
 * content scrolls when it is taller than the screen: touch, D-pad, stick (the
 * focused control scrolls into view) all work. The footer hint bar stays
 * pinned at the bottom. The fan curve view does not scroll: its chart flexes
 * to the space that is left.
 */
@Composable
private fun ScrollingPanelBody(ui: CcUi, actions: CcActions, modifier: Modifier) {
    androidx.compose.runtime.key(ui.view) {
        val refresh = LocalCcRefresh.current
        Column(modifier) {
            val scroll = androidx.compose.foundation.rememberScrollState(ui.previewScroll)
            CcScrollFollow.scroll = scroll
            CcScrollFollow.editHighlight = if (ui.view == CcView.EDIT) ui.editHighlight else null
            if (refresh && ui.view != CcView.CURVE && !ui.stickDetail && !ui.wifiDetail && !ui.config.hidden(CcSection.HEADER)) {
                RefreshHeader(ui, ui.view == CcView.EDIT, ui.accent) { actions.tile(TileId.FPS) }
            }
            val scrollMod = Modifier.then(
                if (ui.view == CcView.CURVE) Modifier else Modifier.verticalScroll(scroll)
            ).then(if (refresh) Modifier.padding(horizontal = 36.dp) else Modifier)
            if (refresh) {
                Box(Modifier.weight(1f)) {
                    RefreshScrollFade {
                        Column(scrollMod.fillMaxSize()) {
                            when (ui.view) {
                                CcView.OPEN -> if (ui.stickDetail) StickLightView(ui, actions) else if (ui.wifiDetail) WifiDetailView(ui, actions) else OpenView(ui, actions)
                                CcView.EDIT -> EditView(ui, actions)
                                CcView.CURVE -> CurveView(ui, actions)
                            }
                        }
                    }
                    RefreshScrollBar(scroll)
                }
            } else {
                Column(Modifier.weight(1f).then(if (ui.view == CcView.CURVE) Modifier else Modifier.verticalScroll(scroll))) {
                    when (ui.view) {
                        CcView.OPEN -> if (ui.stickDetail) StickLightView(ui, actions) else if (ui.wifiDetail) WifiDetailView(ui, actions) else OpenView(ui, actions)
                        CcView.EDIT -> EditView(ui, actions)
                        CcView.CURVE -> CurveView(ui, actions)
                    }
                }
            }
            if (!refresh) Spacer(Modifier.height(8.dp))
            when (ui.view) {
                CcView.OPEN -> if (refresh) Box(Modifier.padding(horizontal = 36.dp)) { RefreshFooter(actions, false) } else OpenFooter(actions)
                CcView.EDIT -> if (refresh) Box(Modifier.padding(horizontal = 36.dp)) { RefreshFooter(actions, true) } else EditFooter(actions)
                CcView.CURVE -> CurveFooter(actions)
            }
        }
    }
}

/** `.panel` background: two elliptical pink radial washes over rgba(18,17,22,glass) + 1px accent edge. */
private fun DrawScope.drawGlass(accent: Color, glass: Float, right: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF121116).copy(alpha = glass))
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, c: Color, stop: Float) {
        scale(1f, ry / rx, pivot = Offset(cx, cy)) {
            drawCircle(
                Brush.radialGradient(0f to c, stop to Color.Transparent, 1f to Color.Transparent, center = Offset(cx, cy), radius = rx),
                radius = rx, center = Offset(cx, cy),
            )
        }
    }
    val nearX = if (right) 0f else w
    val farX = if (right) w else 0f
    ellipse(farX, h, 0.8f * w, 0.4f * h, accent.copy(alpha = 0.10f), 0.50f)
    ellipse(nearX, 0f, 1.2f * w, 0.6f * h, accent.copy(alpha = 0.22f), 0.55f)
    // border-left 1px rgba(accent,.38) following the 28px corners
    val r = 28.dp.toPx()
    val sw = 1.dp.toPx()
    val c = accent.copy(alpha = 0.38f)
    val x = if (right) sw / 2 else w - sw / 2
    drawLine(c, Offset(x, r), Offset(x, h - r), sw)
    val left = if (right) sw / 2 else w - 2 * r + sw / 2
    drawArc(c, if (right) 180f else 270f, 90f, false, Offset(left, sw / 2), Size(2 * r - sw, 2 * r - sw), style = Stroke(sw))
    drawArc(c, if (right) 90f else 0f, 90f, false, Offset(left, h - 2 * r + sw / 2), Size(2 * r - sw, 2 * r - sw), style = Stroke(sw))
}

private fun DrawScope.drawRefreshGlass(accent: Color, right: Boolean) {
    drawRect(Color(0xFF121116))
    val cx = if (right) 0f else size.width
    drawRect(
        Brush.radialGradient(
            0f to accent.copy(alpha = 0.10f),
            0.75f to Color.Transparent,
            center = Offset(cx, 0f),
            radius = 650.dp.toPx(),
        ),
    )
    val sw = 1.dp.toPx()
    val x = if (right) sw / 2 else size.width - sw / 2
    drawLine(CcHairline, Offset(x, 36.dp.toPx()), Offset(x, size.height), sw)
    drawLine(CcHairline, Offset(if (right) 36.dp.toPx() else 0f, sw / 2), Offset(if (right) size.width else size.width - 36.dp.toPx(), sw / 2), sw)
}

// ---------------------------------------------------------------- headers

@Composable
private fun Header(
    title: String, sub: String, clock: String, accent: Color,
    /** v0.4.2: quick overlay toggle in the header (main view only) — null hides the button. */
    overlayOn: Boolean? = null,
    onOverlayToggle: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = riftTitle(29f, 800, Cc.Ink, 1.1f).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.3f, androidx.compose.ui.unit.TextUnitType.Sp)))
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(sub, style = sans(14f, 700, Cc.Muted))
            }
        }
        if (overlayOn != null && onOverlayToggle != null) {
            // v0.4.2: overlay on/off right in the header, between the title and the clock.
            Row(
                Modifier
                    .padding(top = 2.dp, end = 10.dp)
                    .background(if (overlayOn) accent else Cc.Card2, Pill)
                    .border(1.dp, if (overlayOn) accent else Cc.Line, Pill)
                    .ccClick { onOverlayToggle() }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CcIcon(CcIcons.Fps, if (overlayOn) Color.White else Cc.Muted, 14.dp)
                Spacer(Modifier.width(6.dp))
                Text("Overlay", style = sans(12.5f, 800, if (overlayOn) Color.White else Cc.Ink))
            }
        }
        Clock(clock, accent)
    }
}

@Composable
private fun Clock(clock: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Box(Modifier.size(8.dp).glow(accent.copy(alpha = 0.35f), 6.dp).background(accent, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(clock, style = mono(13.5f, 700, Cc.Muted))
    }
}

// ---------------------------------------------------------------- open view

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.OpenView(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val cfg = ui.config
    if (cfg.hidden(CcSection.HEADER) || LocalCcRefresh.current) {
        OverlayRuntime.host().GamerCardStrip(accent, Modifier.padding(bottom = if (LocalCcRefresh.current) 12.dp else 14.dp).refreshEnter(0), compact = false)
    }
    // Dec 16: every control is a movable module in the saved order.
    FreeLayout(ui, a, edit = false)
    ui.message?.let {
        Text(it, style = sans(12f, 700, Cc.Warn), modifier = Modifier.padding(top = 8.dp), maxLines = 2)
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun OpenFooter(a: CcActions) {
    HintRow(
        listOf(Triple("A", Cc.Ok, "Select"), Triple("B", Cc.Bad, "Close"), Triple("Y", Cc.Warn, "Edit tiles"))
    ) { g -> when (g) { "B" -> a.close(); "Y" -> a.enterEdit() } }
}

@Composable
internal fun Presets(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Preset.entries.forEach { p ->
            val on = ui.config.preset == p
            Row(
                Modifier
                    .then(if (on) Modifier.glow(accent.copy(alpha = 0.4f), 18.dp, Pill) else Modifier)
                    .background(if (on) accent else Cc.Card2.copy(alpha = 0.7f), Pill)
                    .border(1.dp, if (on) accent else Cc.Line, Pill)
                    .ccClick { a.preset(p) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.mini.uppercase(), style = mono(10f, 600, (if (on) Color.White else Cc.Ink).copy(alpha = 0.85f), 0.1f))
                Spacer(Modifier.width(6.dp))
                Text(p.label, style = sans(14f, 800, if (on) Color.White else Cc.Ink))
            }
        }
        Spacer(Modifier.weight(1f))
        val g = ui.config.games.firstOrNull { it.name == ui.nowPlaying } ?: ui.config.games.firstOrNull()
        if (g != null) {
            val preset = Preset.entries.firstOrNull { it.name == g.preset }
            Text(
                "Per game · ${g.name} uses ${preset?.label ?: "Balanced"}".uppercase(),
                style = mono(10f, 600, accent, 0.1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(accent.copy(alpha = 0.12f), Pill)
                    .border(1.dp, accent.copy(alpha = 0.3f), Pill)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Tools(drag: Boolean = true, minus: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp).offset(y = (-11).dp), horizontalArrangement = Arrangement.SpaceBetween) {
        if (drag) {
            Box(
                Modifier.size(22.dp).glow(Color.Black.copy(alpha = 0.45f), 12.dp).background(Color(0xFF0E0D12), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(2) { Box(Modifier.size(3.dp).background(Color.White, CircleShape)) }
                        }
                    }
                }
            }
        } else Spacer(Modifier.size(22.dp))
        if (minus != null) {
            Box(
                // v0.4.0 (31): touch only, so the d-pad highlight stays on whole tiles (X removes).
                Modifier.size(22.dp).glow(Color.Black.copy(alpha = 0.45f), 12.dp).background(Color(0xFFA03434), CircleShape)
                    .pointerInput(minus) { detectTapGestures { minus() } },
                contentAlignment = Alignment.Center,
            ) { Text("−", style = sans(11f, 800, Color.White)) }
        }
    }
}

@Composable
private fun Editable(
    edit: Boolean, accent: Color, radius: Int = 16, minus: (() -> Unit)? = null, drag: Boolean = true,
    a: CcActions? = null, section: CcSection? = null, highlighted: Boolean = false, picked: Boolean = false, content: @Composable () -> Unit,
) {
    if (!edit) { content(); return }
    // v0.4.0 (31): in edit mode a section is one whole focusable tile. Its
    // inner options (Standard / High, fan modes) are locked, so the highlight
    // outlines the whole tile and nothing inside can be selected.
    var focused by remember { mutableStateOf(false) }
    val lit = focused || highlighted
    Box(
        Modifier
            .then(if (picked) Modifier.scale(1.03f) else Modifier)
            .then(if (lit) Modifier.glow(accent.copy(alpha = if (picked) 0.55f else 0.30f), 18.dp, RoundedCornerShape(radius.dp)) else Modifier)
            .dashedOutline(if (lit) Color.White else accent.copy(alpha = 0.75f), radius.dp, if (lit) 2.dp else 1.5.dp, solid = lit)
            .onFocusChanged { focused = it.isFocused; a?.focusSection(section, it.isFocused) }
            .focusable()
    ) {
        // v0.4.2: the inner options are locked by LocalCcEditLock (ccClick
        // is a no-op under it), so there is no blanket pointer consumer
        // here anymore — the old one swallowed every touch in the Initial
        // pass, which also killed the panel's scroll for any drag starting
        // on a section (the deadzone between the meters and the toggles).
        androidx.compose.runtime.CompositionLocalProvider(LocalCcEditLock provides true) {
            content()
        }
        // Dec 16: a remove button on every module in edit mode (X on the controller still works).
        if (minus != null) Tools(false, minus, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun StatsSection(ui: CcUi, a: CcActions, edit: Boolean) {
    val accent = ui.accent
    val s = ui.stats
    val cfg = ui.config
    val visibleMeters = cfg.orderedMeters.filter { !cfg.hiddenMeter(it) }
    val hiddenMeters = CcMeter.entries.filter { cfg.hiddenMeter(it) }
    Column(Modifier.padding(bottom = if (edit) 12.dp else 14.dp)) {
        Kicker("Live stats", accent, ui.nowPlaying?.let { "Now playing · $it" })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ring = if (edit) 104 else 118
            val inner = if (edit) 80 else 90
            val gv = if (edit) 20f else 23f
            fun tc(t: Int?) = when { t == null -> Cc.Muted; t >= 80 -> Cc.Bad; t >= 70 -> Cc.Warn; else -> Cc.Ok }
            visibleMeters.forEach { meter ->
                val isHighlighted = edit && ui.editHighlight == "METER_${meter.name}"
                val isPicked = edit && ui.pickedMeter == meter
                val borderModifier = if (edit) {
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isPicked) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .border(
                            width = if (isHighlighted || isPicked) 2.dp else 1.dp,
                            color = if (isHighlighted || isPicked) accent else Cc.Line,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            if (ui.pickedMeter == meter) a.pickMeter(null) else a.pickMeter(meter)
                        }
                        .padding(vertical = 4.dp)
                } else {
                    Modifier.weight(1f)
                }
                Box(modifier = borderModifier) {
                    Row(Modifier.fillMaxWidth()) {
                        when (meter) {
                            CcMeter.CPU_TEMP -> SquareMeter("CPU", s.cpuTemp?.let { "$it°C" } ?: "–", s.cpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.weight(1f), fill = tempRing(s.cpuTemp).first, ringColor = tempRing(s.cpuTemp).second)
                            CcMeter.GPU_TEMP -> SquareMeter("GPU", s.gpuTemp?.let { "$it°C" } ?: "–", s.gpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.weight(1f), fill = tempRing(s.gpuTemp).first, ringColor = tempRing(s.gpuTemp).second)
                            CcMeter.CPU_LOAD -> SquareMeter("CPU", s.cpuTemp?.let { "$it°C" } ?: "–", s.cpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.weight(1f), fill = tempRing(s.cpuTemp).first, ringColor = tempRing(s.cpuTemp).second)
                            CcMeter.GPU_LOAD -> SquareMeter("GPU", s.gpuTemp?.let { "$it°C" } ?: "–", s.gpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.weight(1f), fill = tempRing(s.gpuTemp).first, ringColor = tempRing(s.gpuTemp).second)
                            CcMeter.FPS -> SquareMeter("FPS", s.fps?.toString() ?: "–", when (s.fpsSource) { FpsSource.GAME_FRAMES -> "game"; FpsSource.LAUNCHER_UI -> "launcher UI"; null -> "panel" }, null, Cc.Ok, Modifier.weight(1f), fill = fpsRing(s.fps).first, ringColor = fpsRing(s.fps).second)
                        }
                    }
                    if (edit) {
                        Row(
                            Modifier.align(Alignment.TopEnd).padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Cc.Card2)
                                    .clickable { a.moveMeter(meter, -1) },
                                contentAlignment = Alignment.Center
                            ) { Text("‹", style = sans(12f, 800, Cc.Ink)) }
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Cc.Card2)
                                    .clickable { a.moveMeter(meter, 1) },
                                contentAlignment = Alignment.Center
                            ) { Text("›", style = sans(12f, 800, Cc.Ink)) }
                            if (visibleMeters.size > 1) {
                                Box(
                                    Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Cc.Bad.copy(alpha = 0.85f))
                                        .clickable { a.removeMeter(meter) },
                                    contentAlignment = Alignment.Center
                                ) { Text("−", style = sans(12f, 800, Color.White)) }
                            }
                        }
                    }
                }
            }
        }
        if (edit && hiddenMeters.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                hiddenMeters.forEach { m ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Cc.Card2)
                            .border(1.dp, Cc.Line, RoundedCornerShape(999.dp))
                            .clickable { a.addMeter(m) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ ${m.label}", style = sans(11f, 700, accent))
                    }
                }
            }
        }
    }
}

/** Build 35: the movable blocks, in the saved order. RAM and battery share a row only while they sit next to each other. */
@Composable
private fun SectionBlocks(ui: CcUi, a: CcActions, edit: Boolean) {
    val cfg = ui.config
    val order = cfg.orderedSections.filter { !cfg.hidden(it) && (it != CcSection.CLUSTER || ui.isAyn) }
    val accent = ui.accent
    val s = ui.stats
    @Composable fun Module(s: CcSection, content: @Composable () -> Unit) = Editable(edit, accent, 14, minus = { a.removeSection(s) }, a = a, section = s, highlighted = ui.editHighlight == s.name, picked = ui.pickedSection == s) { content() }
    @Composable fun ram() = Editable(edit, accent, 14, minus = { a.removeSection(CcSection.RAM) }, a = a, section = CcSection.RAM, highlighted = ui.editHighlight == "RAM", picked = ui.pickedSection == CcSection.RAM) {
        BarCard(
            "RAM",
            // One number everywhere (Chris, Dec 13): the exact RAM
            // actually in use — MemTotal - MemAvailable, reclaimable
            // page cache excluded — the same ramUsedGb the metrics
            // overlay shows. The Dec 12 cache-inclusive headline
            // (used + cache) read 10 GB here while the overlay read
            // 4.4 GB in the same PS2 session; two honest numbers
            // side by side just look like a bug, so the cache split
            // is gone and every surface agrees.
            "%.1f / %.0f GB · %.0f%%".format(s.ramUsedGb, s.ramTotalGb, if (s.ramTotalGb > 0) s.ramUsedGb / s.ramTotalGb * 100 else 0f),
            if (s.ramTotalGb > 0) s.ramUsedGb / s.ramTotalGb else 0f,
            accent,
        )
    }
    @Composable fun bat() = Editable(edit, accent, 14, minus = { a.removeSection(CcSection.BATTERY) }, a = a, section = CcSection.BATTERY, highlighted = ui.editHighlight == "BATTERY", picked = ui.pickedSection == CcSection.BATTERY) {
        BarCard("Battery", "${s.batteryPct}%" + (s.batteryNote?.let { " · $it" } ?: ""), s.batteryPct / 100f, accent)
    }
    var i = 0
    while (i < order.size) {
        val cur = order[i]
        val next = order.getOrNull(i + 1)
        val pair = (cur == CcSection.RAM && next == CcSection.BATTERY) || (cur == CcSection.BATTERY && next == CcSection.RAM)
        when {
            pair -> {
                Row(Modifier.fillMaxWidth().padding(bottom = if (edit) 12.dp else 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { if (cur == CcSection.RAM) ram() else bat() }
                    Box(Modifier.weight(1f)) { if (cur == CcSection.RAM) bat() else ram() }
                }
                i += 2
            }
            cur == CcSection.RAM -> { Box(Modifier.fillMaxWidth().padding(bottom = if (edit) 12.dp else 14.dp)) { ram() }; i++ }
            cur == CcSection.BATTERY -> { Box(Modifier.fillMaxWidth().padding(bottom = if (edit) 12.dp else 14.dp)) { bat() }; i++ }
            cur == CcSection.PERF -> { PerfSection(ui, a, edit); i++ }
            cur == CcSection.FAN -> { FanSection(ui, a, edit); i++ }
            cur == CcSection.METRICS -> { i++ }
            cur == CcSection.PRESETS -> { Module(cur) { Presets(ui, a) }; i++ }
            cur == CcSection.STATS -> { Module(cur) { StatsSection(ui, a, edit) }; i++ }
            cur == CcSection.SLIDERS -> { Box(Modifier.fillMaxWidth()) { Module(cur) { Sliders(ui, a) } }; i++ }
            cur == CcSection.RADIO -> { Box(Modifier.fillMaxWidth()) { Module(cur) { RadioRow(ui, a) } }; i++ }
            cur == CcSection.TOGGLES -> {
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Module(cur) { Column { Kicker("Quick toggles", accent); Toggles(ui, a, edit) } }
                }
                i++
            }
            cur == CcSection.ACTIONS -> { Box(Modifier.fillMaxWidth().padding(bottom = 8.dp)) { Module(cur) { Actions(ui, a) } }; i++ }
            else -> { ClusterSection(ui, a, edit); i++ }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Gauge(
    p: Float?, color: Color, value: String, label: String, cap: String, ring: Int, inner: Int, gv: Float,
) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .widthIn(max = ring.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .glow(color.copy(alpha = 0.42f), 22.dp)
                .drawBehind {
                    drawCircle(Color(0xFF131217))
                    drawCircle(Color.White.copy(alpha = 0.07f))
                    val sweep = 360f * (p ?: 0f).coerceIn(0f, 1f)
                    drawArc(color, -90f, sweep, useCenter = true)
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxSize(inner.toFloat() / ring).background(Cc.Inner, CircleShape).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(value, style = sans(gv, 800, Cc.Ink, 1f).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(-0.3f, androidx.compose.ui.unit.TextUnitType.Sp)))
                Spacer(Modifier.height(3.dp))
                Text(label.uppercase(), style = mono(10f, 700, Cc.Muted, 0.12f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(cap, style = sans(12.5f, 800, Cc.Muted))
    }
}

@Composable
private fun BarCard(name: String, num: String, frac: Float, accent: Color, detail: String? = null) {
    Column(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .border(1.dp, Cc.Line, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 11.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 7.dp), verticalAlignment = Alignment.Bottom) {
            Text(name, style = sans(15f, 800))
            Spacer(Modifier.weight(1f))
            Text(num, style = mono(13.5f, 700, Cc.Muted))
        }
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(Pill).background(Cc.Track).drawBehind {
                val w = size.width * frac.coerceIn(0f, 1f)
                drawRoundRect(
                    Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.38f), accent), 0f, w.coerceAtLeast(1f)),
                    size = Size(w, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
            }
        )
        if (detail != null) {
            Spacer(Modifier.height(5.dp))
            Text(detail, style = mono(10.5f, 600, Cc.Muted))
        }
    }
}

@Composable
internal fun SegLg(
    options: List<Pair<Int, String>>,
    selected: Int?,
    failed: Boolean,
    accent: Color,
    disabledValues: Set<Int> = emptySet(),
    chamfer: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    val segShape = if (chamfer) ClusterTuneChipShape else Pill
    Row(
        Modifier.fillMaxWidth().background(Cc.SegBg, segShape).border(1.dp, if (failed) Cc.Bad else Cc.Line, segShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (v, label) ->
            val disabled = v in disabledValues
            val on = v == selected && !disabled
            Box(
                Modifier.weight(1f)
                    .then(if (on) Modifier.glow(accent.copy(alpha = 0.4f), 16.dp, segShape) else Modifier)
                    .background(if (on) accent else Color.Transparent, segShape)
                    .then(if (disabled) Modifier else Modifier.ccClick { onSelect(v) })
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = sans(
                        15f,
                        800,
                        when {
                            disabled -> Cc.Muted.copy(alpha = 0.32f)
                            on -> Color.White
                            else -> Cc.Muted
                        },
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Overlay options content (v0.4.2 picker, now in the top-right dropdown beside OVL): the metrics
 * as checkboxes that apply immediately, the style (Pill / Top bar), the pill size preset (pill
 * only), the top bar alignment and HUD text size (top bar only), the background transparency
 * slider, and Reset.
 */
@Composable
private fun OverlayOptionsContent(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val canOverlay = Settings.canDrawOverlays(LocalContext.current)
    val style = ui.config.overlayStyleEnum
    Column {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayMetric.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            MetricCheck(
                                m = m,
                                on = m.name in ui.config.overlayMetrics,
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onToggle = { a.toggleOverlayMetric(m) },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            // Style: Pill or the Steam Deck-style top bar.
            Spacer(Modifier.height(10.dp))
            FieldLab("Style")
            TinySeg(
                OverlayStyle.entries.map { it.label },
                style.ordinal, accent, Modifier.fillMaxWidth(),
            ) { a.setOverlayStyle(OverlayStyle.entries[it]) }
            // Pill size presets (the corner-handle resize was hard to use).
            if (style == OverlayStyle.PILL) {
                Spacer(Modifier.height(10.dp))
                FieldLab("Pill size")
                TinySeg(
                    OverlayPillSize.entries.map { it.label },
                    ui.config.overlayPillSizeEnum.ordinal, accent, Modifier.fillMaxWidth(),
                ) { a.setOverlayPillSize(OverlayPillSize.entries[it]) }
            }
            // Top-bar alignment (Left / Center / Right) — top bar only.
            if (style == OverlayStyle.TOP_BAR) {
                Spacer(Modifier.height(10.dp))
                FieldLab("Alignment")
                TinySeg(
                    OverlayAlignment.entries.map { it.label },
                    ui.config.overlayAlignmentEnum.ordinal, accent, Modifier.fillMaxWidth(),
                ) { a.setOverlayAlignment(OverlayAlignment.entries[it]) }
            }
            // Top bar HUD text size: 60% up to the current default (100%), which is the maximum.
            if (style == OverlayStyle.TOP_BAR) {
                Spacer(Modifier.height(10.dp))
                HudSizeControl(ui.config.overlayTopBarScaleValue, accent) { a.setOverlayTopBarScale(it) }
            }
            // Dec 16: background transparency slider, 0% (fully opaque) to 100% (fully transparent), both styles.
            Spacer(Modifier.height(10.dp))
            val bgOpacity = ui.config.overlayOpacityValue
            FieldLab("Transparency · ${((1f - bgOpacity) * 100).roundToInt()}%")
            var opW by remember { mutableStateOf(1) }
            val setTransparency: (Float) -> Unit = { t -> a.setOverlayOpacity(1f - t.coerceIn(0f, 1f)) }
            SliderTrack(
                1f - bgOpacity, accent, 10.dp,
                Modifier.fillMaxWidth().height(18.dp)
                    .onSizeChanged { opW = it.width.coerceAtLeast(1) }
                    .ccFocus()
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionLeft -> { a.setOverlayOpacity((bgOpacity + 0.05f).coerceIn(0f, 1f)); true }
                            Key.DirectionRight -> { a.setOverlayOpacity((bgOpacity - 0.05f).coerceIn(0f, 1f)); true }
                            else -> false
                        }
                    }
                    .focusable()
                    .pointerInput(Unit) { detectTapGestures { setTransparency(it.x / opW) } }
                    .pointerInput(Unit) { detectDragGestures { ch, _ -> setTransparency(ch.position.x / opW) } },
            )
            Row(
                Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .background(Cc.Card2, Pill)
                        .border(1.dp, Cc.Line, Pill)
                        .ccClick { a.resetOverlayMetrics() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Reset", style = sans(13f, 800, Cc.Ink)) }
                if (!canOverlay) {
                    Text(
                        "Needs “Display over other apps” to show over games.",
                        style = sans(12f, 600, Cc.Muted),
                    )
                }
            }
    }
}

/** Receives the bounds (in the panel Box) of the header overlay options button, so the dropdown opens right under it. */
internal val LocalCcOverlayMenuAnchor = staticCompositionLocalOf<(Rect) -> Unit> { {} }

/**
 * Overlay options toggle in the header, beside the OVL button: an accent-filled pill with a
 * sliders icon and "OPTIONS", so it pops against the dark panel. Tapping it (or A on the
 * controller) drops the overlay options menu down from the top right.
 */
@Composable
internal fun OverlayOptionsMenuButton(accent: Color) {
    val open by CcPanelState.overlayMenuOpenFlow.collectAsState()
    val report = LocalCcOverlayMenuAnchor.current
    Box(
        Modifier.size(46.dp)
            .onGloballyPositioned { report(it.boundsInRoot()) }
            .ccClick(999.dp) { CcPanelState.overlayMenuOpen = !open }
            .semantics { contentDescription = if (open) "Hide overlay options" else "Overlay options" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(46.dp)
                .background(Cc.Card2.copy(alpha = 0.70f), CircleShape)
                .border(1.5.dp, if (open) accent else Color.White.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CcIcon(CcIcons.Sliders, if (open) accent else Color(0xFFC9C6D2), 21.dp)
        }
    }
}

/**
 * The overlay options menu, dropped down from the top right under the header OPTIONS button.
 * Touch outside it closes it; B / Back closes it first (see the panel key handlers).
 */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.OverlayOptionsDropdown(ui: CcUi, a: CcActions, anchor: Rect?) {
    val accent = ui.accent
    val density = LocalDensity.current
    val firstFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60)
        runCatching { firstFocus.requestFocus() }
    }
    // Scrim: catches taps outside the menu.
    Box(
        Modifier.matchParentSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { CcPanelState.overlayMenuOpen = false }
    )
    val shape = RoundedCornerShape(20.dp)
    val right = ui.config.panelSide == PanelSide.RIGHT
    val topPx = anchor?.bottom ?: with(density) { 110.dp.toPx() }
    val endPad = if (right) 24.dp else 26.dp
    val topPad = with(density) { topPx.toDp() } + 4.dp
    BoxWithConstraints(Modifier.matchParentSize()) {
        val maxH = (maxHeight - topPad - 16.dp).coerceAtLeast(120.dp)
        val menuW = (maxWidth - endPad - 22.dp).coerceAtMost(400.dp)
        val scroll = androidx.compose.foundation.rememberScrollState()
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = topPad, end = endPad)
                .width(menuW)
                .heightIn(max = maxH)
                .zIndex(5f)
                .glow(Color.Black.copy(alpha = 0.6f), 30.dp, shape)
                .clip(shape)
                .background(Color(0xFF1A191F), shape)
                .border(1.5.dp, accent.copy(alpha = 0.6f), shape)
                .focusGroup()
                .verticalScroll(scroll)
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Kicker("Overlay options", accent, if (ui.config.overlayOn) "On" else "Off") }
                Box(
                    Modifier.background(Cc.Card2, Pill).border(1.dp, Cc.Line, Pill)
                        .ccClick { CcPanelState.overlayMenuOpen = false }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("Close", style = mono(10.5f, 700, Cc.Ink, 0.08f)) }
            }
            Box(Modifier.focusRequester(firstFocus).focusGroup()) { OverlayOptionsContent(ui, a) }
        }
    }
}

/**
 * Top bar HUD text size: minus / slider / plus, from 60% up to 100%. 100% is the current default
 * size and the hard maximum, so the stat numbers can only shrink and grow back to the default.
 */
@Composable
private fun HudSizeControl(value: Float, accent: Color, onChange: (Float) -> Unit) {
    val v = OverlayTopBarScale.clamp(value)
    val frac = (v - OverlayTopBarScale.MIN) / (OverlayTopBarScale.MAX - OverlayTopBarScale.MIN)
    val step: (Int) -> Unit = { dir -> onChange(OverlayTopBarScale.clamp(((v + dir * OverlayTopBarScale.STEP) * 20f).roundToInt() / 20f)) }
    FieldLab("HUD text size \u00B7 " + (v * 100).roundToInt() + "%")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HudSizeStep("\u2212", enabled = v > OverlayTopBarScale.MIN + 0.001f, accent = accent) { step(-1) }
        var w by remember { mutableStateOf(1) }
        val setFromX: (Float) -> Unit = { x ->
            val f = (x / w).coerceIn(0f, 1f)
            onChange(OverlayTopBarScale.clamp(OverlayTopBarScale.MIN + f * (OverlayTopBarScale.MAX - OverlayTopBarScale.MIN)))
        }
        SliderTrack(
            frac, accent, 10.dp,
            Modifier.weight(1f).height(18.dp)
                .onSizeChanged { w = it.width.coerceAtLeast(1) }
                .ccFocus()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionLeft -> { step(-1); true }
                        Key.DirectionRight -> { step(1); true }
                        else -> false
                    }
                }
                .focusable()
                .pointerInput(Unit) { detectTapGestures { setFromX(it.x) } }
                .pointerInput(Unit) { detectDragGestures { ch, _ -> setFromX(ch.position.x) } },
        )
        HudSizeStep("+", enabled = v < OverlayTopBarScale.MAX - 0.001f, accent = accent) { step(1) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Smaller", style = mono(9.5f, 600, Cc.Muted, 0.08f))
        Text("Default (max)", style = mono(9.5f, 600, Cc.Muted, 0.08f))
    }
}

@Composable
private fun HudSizeStep(label: String, enabled: Boolean, accent: Color, onTap: () -> Unit) {
    Box(
        Modifier.size(34.dp)
            .background(Cc.Card2, CircleShape)
            .border(1.dp, if (enabled) accent.copy(alpha = 0.55f) else Cc.Line, CircleShape)
            .then(if (enabled) Modifier.ccClick { onTap() } else Modifier),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = sans(18f, 800, if (enabled) Cc.Ink else Cc.Faint)) }
}

@Composable
private fun MetricCheck(m: OverlayMetric, on: Boolean, accent: Color, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Row(
        modifier
            .background(if (on) accent.copy(alpha = 0.12f) else Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .border(1.dp, if (on) accent.copy(alpha = 0.5f) else Cc.Line, RoundedCornerShape(10.dp))
            .ccClick { onToggle() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .background(if (on) accent else Color.Transparent, RoundedCornerShape(5.dp))
                .border(1.5.dp, if (on) accent else Cc.Muted, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (on) CcIcon(CcIcons.Check, Color.White, 12.dp)
        }
        Spacer(Modifier.width(8.dp))
        Text(m.label, style = sans(13.5f, 700, if (on) Cc.Ink else Cc.Muted), maxLines = 1)
    }
}

@Composable
private fun PerfSection(ui: CcUi, a: CcActions, edit: Boolean) {
    Box(Modifier.padding(bottom = if (edit) 12.dp else 14.dp)) {
        Editable(edit, ui.accent, minus = { a.removeSection(CcSection.PERF) }, a = a, section = CcSection.PERF, highlighted = ui.editHighlight == "PERF", picked = ui.pickedSection == CcSection.PERF) {
            PrimeCard("Performance mode", "Governor and power budget", CcIcons.Bolt, ui.accent, if (ui.perfFailed) "Didn't stick" else null) {
                SegLg(PERF_LABELS, ui.perf, ui.perfFailed, ui.accent) { a.perf(it) }
            }
        }
    }
}

@Composable
private fun FanSection(ui: CcUi, a: CcActions, edit: Boolean) {
    Box(Modifier.padding(bottom = if (edit) 12.dp else 14.dp)) {
        Editable(edit, ui.accent, minus = { a.removeSection(CcSection.FAN) }, a = a, section = CcSection.FAN, highlighted = ui.editHighlight == "FAN", picked = ui.pickedSection == CcSection.FAN) {
            Column {
                Kicker("Fan", ui.accent, if (ui.fanFailed) "Didn't stick" else null)
                SegLg(
                    FAN_LABELS,
                    ui.fan,
                    ui.fanFailed,
                    ui.accent,
                    disabledValues = if (ui.perf == PERF_HIGH) HIGH_PERF_DISABLED_FANS else emptySet(),
                ) { a.fan(it) }
                if (!edit) {
                    Row(
                        Modifier.padding(top = 8.dp).ccClick(6.dp) { a.openCurve() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Custom curve", style = sans(14f, 800, ui.accent))
                        Spacer(Modifier.width(6.dp))
                        CcIcon(CcIcons.Chev, ui.accent, 14.dp, Modifier.rotate(180f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshPerf(ui: CcUi, a: CcActions) {
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp).drawBehind { drawLine(CcHairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }) {
        RefreshSectionHead("Performance mode", "Governor and power budget", CcIcons.Bolt, ui.accent, if (ui.perfFailed) "Didn't stick" else null)
        RefreshUnderlineSeg(PERF_LABELS, ui.perf, ui.perfFailed, ui.accent) { a.perf(it) }
    }
}

@Composable
private fun RefreshFan(ui: CcUi, a: CcActions) {
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp).drawBehind { drawLine(CcHairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }) {
        Text("FAN", style = mono(13f, 500, CcMutedRefresh, 0.09f))
        RefreshUnderlineSeg(FAN_LABELS, ui.fan, ui.fanFailed, ui.accent, if (ui.perf == PERF_HIGH) HIGH_PERF_DISABLED_FANS else emptySet()) { a.fan(it) }
        RefreshLink("Custom curve", ui.accent) { a.openCurve() }
    }
}

@Composable
private fun RefreshCluster(ui: CcUi, a: CcActions) {
    val c = ui.cluster
    val note = when (c.phase) {
        ClusterPhase.READY -> c.mode?.let { CLUSTER_NOTES.getOrNull(it) } ?: "Custom limits"
        ClusterPhase.CHECKING -> "Checking"
        ClusterPhase.NOT_INSTALLED -> "Device not supported"
        ClusterPhase.PENDING -> "Waiting for approval"
        ClusterPhase.DENIED -> "Access denied"
        ClusterPhase.UNAVAILABLE -> "Unavailable"
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp).drawBehind { drawLine(CcHairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }) {
        RefreshSectionHead("ClusterTune", "Per-cluster caps", CcIcons.Bolt, ui.accent, if (c.failed) "Didn't stick" else note)
        when (c.phase) {
            ClusterPhase.READY -> {
                RefreshUnderlineSeg(CLUSTER_LABELS, c.mode, c.failed, ui.accent) { a.clusterMode(it) }
                RefreshLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
            }
            ClusterPhase.CHECKING -> Text("Reading ClusterTune.", style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 10.dp))
            ClusterPhase.NOT_INSTALLED -> {
                Text("Device not supported. ClusterTune is not installed.", style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 10.dp))
                RefreshLink("Get ClusterTune", ui.accent) { a.getClusterTune() }
            }
            ClusterPhase.PENDING -> {
                Text("Approve Rift in ClusterTune, then reopen this panel.", style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 10.dp))
                RefreshLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
            }
            ClusterPhase.DENIED -> {
                Text("Allow Rift in ClusterTune, Settings, App access.", style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 10.dp))
                RefreshLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
            }
            ClusterPhase.UNAVAILABLE -> {
                Text(c.detail?.let { "ClusterTune cannot tune right now: $it" } ?: "ClusterTune cannot tune right now. It needs version 1.5 or newer.", style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 10.dp), maxLines = 3)
                RefreshLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
            }
        }
    }
}

internal val CLUSTER_LABELS = listOf(0 to "Chill", 1 to "Balanced", 2 to "Sport", 3 to "Beast")
internal val CLUSTER_NOTES = listOf("Lowest power, coolest", "Everyday gaming", "One step below full", "Full stock clocks")

/**
 * Build 34: CPU cluster caps through ClusterTune's public API (Chill, Balanced,
 * Sport, Beast = the launcher's drive modes). Without ClusterTune the section
 * offers "Get ClusterTune"; when the API is not usable it offers "Open ClusterTune".
 */
@Composable
private fun ClusterSection(ui: CcUi, a: CcActions, edit: Boolean) {
    val c = ui.cluster
    val note = when (c.phase) {
        ClusterPhase.READY -> c.mode?.let { CLUSTER_NOTES.getOrNull(it) } ?: "Custom limits"
        ClusterPhase.CHECKING -> "Checking"
        ClusterPhase.NOT_INSTALLED -> "Device not supported"
        ClusterPhase.PENDING -> "Waiting for approval"
        ClusterPhase.DENIED -> "Access denied"
        ClusterPhase.UNAVAILABLE -> "Unavailable"
    }
    Box(Modifier.padding(bottom = if (edit) 12.dp else 14.dp)) {
        Editable(edit, ui.accent, minus = { a.removeSection(CcSection.CLUSTER) }, a = a, section = CcSection.CLUSTER, highlighted = ui.editHighlight == "CLUSTER", picked = ui.pickedSection == CcSection.CLUSTER) {
            PrimeCard("ClusterTune", "Per-cluster caps", CcIcons.Bolt, ui.accent, if (c.failed) "Didn't stick" else note, chamfer = true) {
                when (c.phase) {
                    ClusterPhase.READY -> {
                        SegLg(CLUSTER_LABELS, c.mode, c.failed, ui.accent, chamfer = true) { a.clusterMode(it) }
                        if (!edit) ClusterLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
                    }
                    ClusterPhase.CHECKING -> Text("Reading ClusterTune.", style = sans(13f, 600, Cc.Muted))
                    ClusterPhase.NOT_INSTALLED -> {
                        Text("Device not supported. ClusterTune is not installed.", style = sans(13f, 600, Cc.Muted))
                        ClusterLink("Get ClusterTune", ui.accent) { a.getClusterTune() }
                    }
                    ClusterPhase.PENDING -> {
                        Text("Approve Rift in ClusterTune, then reopen this panel.", style = sans(13f, 600, Cc.Muted))
                        ClusterLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
                    }
                    ClusterPhase.DENIED -> {
                        Text("Allow Rift in ClusterTune, Settings, App access.", style = sans(13f, 600, Cc.Muted))
                        ClusterLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
                    }
                    ClusterPhase.UNAVAILABLE -> {
                        Text(c.detail?.let { "ClusterTune cannot tune right now: $it" } ?: "ClusterTune cannot tune right now. It needs version 1.5 or newer.", style = sans(13f, 600, Cc.Muted), maxLines = 3)
                        ClusterLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClusterLink(label: String, accent: Color, onClick: () -> Unit) {
    Row(Modifier.padding(top = 8.dp).ccClick(6.dp) { onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = sans(14f, 800, accent))
        Spacer(Modifier.width(6.dp))
        CcIcon(CcIcons.Chev, accent, 14.dp, Modifier.rotate(180f))
    }
}

@Composable
private fun Sliders(ui: CcUi, a: CcActions) {
    // Dec 16 redesign: volume sits next to brightness on one row.
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(1f)) { SliderRow(CcIcons.Sun, "Bright", ui.brightness, ui.accent, labelWidth = 58) { a.brightness(it) } }
        Box(Modifier.weight(1f)) { SliderRow(CcIcons.Vol, "Volume", ui.volume, ui.accent, labelWidth = 58) { a.volume(it) } }
    }
}

/** Dec 16: Rift Radio now playing, wired to the existing RiftRadio player. */
@Composable
internal fun RadioRow(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val enabled = ui.radioTitle != null
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .background(Cc.Card2, RoundedCornerShape(16.dp)).border(1.dp, Cc.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RadioVisualizer(accent, playing = ui.radioPlaying)
            Column(Modifier.weight(1f)) {
                Text("RIFT RADIO", style = mono(10.5f, 700, accent, 0.12f))
                Text(ui.radioTitle ?: "Rift Radio is off", style = riftTitle(16f, 700, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ui.radioArtist?.let { "music by $it" } ?: "Turn it on in Settings", style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RadioBtn("Prev", false, enabled) { a.radioPrev() }
            RadioBtn(if (ui.radioPlaying) "Pause" else "Play", true, enabled, accent) { a.radioToggle() }
            RadioBtn("Next", false, enabled) { a.radioNext() }
        }
        val prog = ui.radioProgress ?: 0f
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.10f), Pill)) {
            Box(Modifier.fillMaxWidth(prog.coerceIn(0f, 1f)).height(4.dp).background(accent, Pill))
        }
    }
}

@Composable
private fun RadioBtn(label: String, primary: Boolean, enabled: Boolean, accent: Color = Color.Transparent, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp)
            .background(if (primary && enabled) accent else Cc.Card2, Pill)
            .then(if (primary) Modifier else Modifier.border(1.dp, Cc.Line, Pill))
            .ccClick { onClick() }.padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = sans(13f, 800, if (primary && enabled) Color.White else if (enabled) Cc.Ink else Cc.Muted)) }
}

/** Small accent square with bars that bounce while the radio plays and rest when paused. */
@Composable
private fun RadioVisualizer(accent: Color, playing: Boolean) {
    val t = rememberInfiniteTransition(label = "radioViz")
    val phase by t.animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "radioVizPhase",
    )
    Row(
        Modifier.size(40.dp).background(accent, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom,
    ) {
        repeat(4) { i ->
            val h = if (playing) 0.35f + 0.65f * ((kotlin.math.sin(phase + i * 1.3f) + 1f) / 2f) else 0.3f
            Box(Modifier.weight(1f).fillMaxHeight(h).background(Color.White, RoundedCornerShape(2.dp)))
        }
    }
}


/** Touch long press that opens a tile's panel; a normal tap still clicks, D-pad A still clicks (focusable). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun Modifier.ccLongClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier = composed {
    if (LocalCcEditLock.current) return@composed this
    val focusHook = LocalCcFocusHook.current
    this.ccFocus(18.dp)
        .then(if (focusHook != null) Modifier.onFocusChanged { focusHook(it.isFocused) } else Modifier)
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/** Joystick light panel: on/off, Both / Left / Right, 7 color presets, brightness. Mirrors AYN's Joystick light panel. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.StickLightView(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val st = ui.stick
    val on = st?.on == true
    val target = st?.target ?: JoystickLight.Target.BOTH
    val failed = ui.tiles.firstOrNull { it.id == TileId.STICK }?.failed == true
    Header("Joystick light", "", ui.clock, accent)
    Row(
        Modifier.fillMaxWidth().background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .border(1.dp, if (on) accent.copy(alpha = 0.55f) else Cc.Line, RoundedCornerShape(16.dp))
            .ccClick(16.dp) { a.stickPower(!on) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = st?.color?.let { Color(0xFF000000.toInt() or it) } ?: accent
        Box(Modifier.size(36.dp).background(if (on) c else Cc.OrbOff, CircleShape), contentAlignment = Alignment.Center) {
            CcIcon(CcIcons.Led, if (on) Color.White else Cc.Muted, 18.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Joystick light", style = riftTitle(18f, 800, Cc.Ink))
            Text(if (failed) "Failed" else if (on) "On" else "Off", style = mono(11f, 700, if (failed) Cc.Bad else if (on) accent else Cc.Muted, 0.08f))
        }
        Box(Modifier.width(52.dp).height(28.dp).background(if (on) accent else Cc.OrbOff, Pill).padding(3.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(22.dp).background(Color.White, CircleShape))
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("CONTROL TARGETS", style = mono(10.5f, 700, accent, 0.12f))
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(JoystickLight.Target.BOTH to "Both", JoystickLight.Target.LEFT to "Left", JoystickLight.Target.RIGHT to "Right").forEach { (t, label) ->
            val sel = target == t && on
            Box(
                Modifier.weight(1f).height(40.dp).background(if (sel) accent else Cc.Card2, Pill)
                    .border(1.dp, if (sel) accent else Cc.Line, Pill).ccClick { a.stickTarget(t) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = sans(13f, 800, if (sel) Color.White else Cc.Ink)) }
        }
    }
    if (st?.colorSupported == true) {
    Spacer(Modifier.height(12.dp))
    Text("COLOR OPTIONS", style = mono(10.5f, 700, accent, 0.12f))
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        JoystickLight.presets.forEach { p ->
            val sel = st?.color == p.rgb
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.ccClick(12.dp) { a.stickColor(p.rgb) }.padding(4.dp)) {
                Box(
                    Modifier.size(34.dp).background(Color(0xFF000000.toInt() or p.rgb), CircleShape)
                        .border(if (sel) 3.dp else 1.dp, if (sel) accent else Color.White.copy(alpha = 0.25f), CircleShape)
                )
                Spacer(Modifier.height(4.dp))
                Text(p.label, style = mono(9f, 600, if (sel) accent else Cc.Muted), maxLines = 1)
            }
        }
    }
    }
    if (st?.brightnessSupported == true) {
        Spacer(Modifier.height(12.dp))
        SliderRow(CcIcons.Led, "Brightness", st.brightness, accent) { a.stickBrightness(it) }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.height(40.dp).background(accent, Pill).ccClick { (a as? ControlCenterController)?.openAynLightSettings() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text("Open AYN settings", style = sans(13f, 800, Color.White))
        }
        Box(Modifier.height(40.dp).background(Cc.Card2, Pill).border(1.dp, Cc.Line, Pill).ccClick { a.closeStickDetail() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text("Back", style = sans(13f, 800, Cc.Ink))
        }
    }
}

/** Wi-Fi detail inside the control center (mockup cc-wifi state). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.WifiDetailView(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val wifiOn = ui.tiles.firstOrNull { it.id == TileId.WIFI }?.on == true
    Header("Wi-Fi", "", ui.clock, accent)
    Column(
        Modifier.fillMaxWidth().background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("CURRENT NETWORK", style = mono(10.5f, 700, accent, 0.12f))
        Text(if (!wifiOn) "Wi-Fi is off" else ui.wifiSsid ?: "Connected, name unavailable", style = riftTitle(20f, 800, Cc.Ink))
        Text(ui.wifiSignalPct?.let { "Signal $it%" } ?: "Signal n/a", style = mono(12f, 700, Cc.Muted))
    }
    Spacer(Modifier.height(10.dp))
    Text("AVAILABLE NETWORKS", style = mono(10.5f, 700, accent, 0.12f))
    Spacer(Modifier.height(6.dp))
    if (ui.wifiScanAllowed && ui.wifiNetworks.isNotEmpty()) {
        ui.wifiNetworks.forEach { n ->
            Text(n, style = sans(14f, 700, if (n == ui.wifiSsid) accent else Cc.Ink), modifier = Modifier.padding(vertical = 5.dp))
        }
    } else {
        Text(
            if (ui.wifiScanAllowed) "No networks found yet." else "Allow location for Rift to list nearby networks here.",
            style = sans(12.5f, 600, Cc.Muted),
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.height(40.dp).background(accent, Pill).ccClick { a.tile(TileId.WIFI) }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text("System Wi-Fi settings", style = sans(13f, 800, Color.White))
        }
        Box(Modifier.height(40.dp).background(Cc.Card2, Pill).border(1.dp, Cc.Line, Pill).ccClick { a.closeWifiDetail() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text("Back", style = sans(13f, 800, Cc.Ink))
        }
    }
}

@Composable
internal fun SliderRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: Float, accent: Color, labelWidth: Int = 92, onChange: (Float) -> Unit) {
    var width by remember { mutableStateOf(1) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(32.dp).background(Cc.Card2, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            CcIcon(icon, Cc.Muted, 16.dp)
        }
        Text(label.uppercase(), style = mono(11f, 700, accent, 0.12f), modifier = Modifier.width(labelWidth.dp), maxLines = 1)
        SliderTrack(
            value, accent, 10.dp,
            Modifier.weight(1f).height(18.dp)
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .ccFocus()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionLeft -> { onChange((value - 0.05f).coerceIn(0f, 1f)); true }
                        Key.DirectionRight -> { onChange((value + 0.05f).coerceIn(0f, 1f)); true }
                        else -> false
                    }
                }
                .focusable()
                .pointerInput(Unit) { detectTapGestures { onChange((it.x / width).coerceIn(0f, 1f)) } }
                .pointerInput(Unit) { detectDragGestures { ch, _ -> onChange((ch.position.x / width).coerceIn(0f, 1f)) } },
        )
        Text("${(value * 100).roundToInt()}%", style = mono(14.5f, 700, Cc.Ink), textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
    }
}


@Composable
private fun Toggles(ui: CcUi, a: CcActions, edit: Boolean) {
    val accent = ui.accent
    var cell by remember { mutableStateOf(IntSize(1, 1)) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val tiles = ui.tiles
    // v0.4.0 (31): one focus requester per slot, so the highlight follows the
    // picked tile as it moves; the left stick arrives here as synthetic d-pad
    // keys (StickNav), so a held Y plus stick moves the tile too.
    val reqs = remember(tiles.size) { List(tiles.size) { androidx.compose.ui.focus.FocusRequester() } }
    val pickedIdx = tiles.indexOfFirst { it.id == ui.picked }
    androidx.compose.runtime.LaunchedEffect(ui.picked, pickedIdx) { if (edit && pickedIdx >= 0) runCatching { reqs[pickedIdx].requestFocus() } }
    Column(
        Modifier.onPreviewKeyEvent { e ->
            if (!edit || ui.picked == null) return@onPreviewKeyEvent false
            val d = when (e.nativeKeyEvent.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_LEFT -> -1; android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                android.view.KeyEvent.KEYCODE_DPAD_UP -> -TilesPerRow; android.view.KeyEvent.KEYCODE_DPAD_DOWN -> TilesPerRow
                else -> return@onPreviewKeyEvent false
            }
            if (e.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) a.movePickedBy(d)
            true
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.chunked(TilesPerRow).forEachIndexed { row, chunk ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEachIndexed { col, t ->
                    val index = row * TilesPerRow + col
                    val picked = edit && ui.picked == t.id
                    Box(
                        Modifier.weight(1f)
                            .onSizeChanged { cell = it }
                            .then(if (picked) Modifier.offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) } else Modifier)
                            .then(
                                if (edit) Modifier.pointerInput(t.id, tiles.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragOffset = Offset.Zero; a.pick(t.id) },
                                        onDrag = { ch, d -> ch.consume(); dragOffset += d },
                                        onDragEnd = {
                                            val dx = (dragOffset.x / (cell.width + 6.dp.toPx())).roundToInt()
                                            val dy = (dragOffset.y / (cell.height + 8.dp.toPx())).roundToInt()
                                            dragOffset = Offset.Zero
                                            a.moveTile(t.id, (index + dx + dy * TilesPerRow).coerceIn(0, tiles.size - 1))
                                            a.pick(null)
                                        },
                                        onDragCancel = { dragOffset = Offset.Zero; a.pick(null) },
                                    )
                                } else Modifier
                            )
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .then(if (picked) Modifier.scale(1.06f) else Modifier)
                                .then(
                                    if (picked) Modifier.glow(Color.Black.copy(alpha = 0.55f), 24.dp, RoundedCornerShape(16.dp))
                                        .dashedOutline(accent, 16.dp, 2.dp, 3.dp, solid = true)
                                    else if (edit) Modifier.dashedOutline(accent.copy(alpha = 0.75f), 16.dp) else Modifier
                                )
                        ) {
                            val trackFocus: (Boolean) -> Unit = { f -> if (f) CcOpenFocus.tile = t.id else if (CcOpenFocus.tile == t.id) CcOpenFocus.tile = null }
                            androidx.compose.runtime.CompositionLocalProvider(LocalCcFocusHook provides (if (edit) null else trackFocus)) {
                            Tog(t, accent, edit, Modifier.focusRequester(reqs[index]), ssid = ui.wifiSsid, lit = edit && ui.editHighlight == t.id.name, onFocus = { f -> a.focusTile(t.id, f) }, onLongClick = if (t.id == TileId.STICK) ({ a.openStickDetail() }) else null) { if (edit) a.pick(if (picked) null else t.id) else a.tile(t.id) }
                            }
                            if (edit) Tools(true, { a.removeTile(t.id) }, Modifier.align(Alignment.TopCenter))
                        }
                    }
                }
                repeat(TilesPerRow - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Dec 16: which quick toggle holds controller focus in the open view (hold A on Wi-Fi / Bluetooth opens its list). */
object CcOpenFocus { var tile: TileId? = null }

/** Dec 16 redesign: 8 large tiles in a 4 x 2 grid. */
private const val TilesPerRow = 4

@Composable
internal fun Tog(t: TileUi, accent: Color, edit: Boolean, modifier: Modifier = Modifier, ssid: String? = null, lit: Boolean = false, onFocus: (Boolean) -> Unit = {}, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val ringC = t.ringColor ?: accent
    // Mockup pass: wide pill tile, icon on the left, name with its state underneath.
    Row(
        modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) }
            .background(if (t.on) accent.copy(alpha = 0.16f) else Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .border(1.dp, if (t.failed) Cc.Bad else if (t.on) accent.copy(alpha = 0.55f) else Cc.Line, RoundedCornerShape(18.dp))
            .then(if (onLongClick != null && !edit) Modifier.ccLongClick(onClick, onLongClick) else Modifier.ccClick(18.dp, onClick = onClick))
            .then(if (lit) Modifier.dashedOutline(Color.White, 18.dp, 2.dp, solid = true) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val orbMod = when {
            t.on && t.glowRing -> Modifier.background(ringC, CircleShape)
            t.on -> Modifier.glow(accent.copy(alpha = 0.55f), 14.dp).background(accent, CircleShape)
            else -> Modifier.background(Cc.OrbOff, CircleShape).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape)
        }
        Box(Modifier.size(40.dp).then(orbMod), contentAlignment = Alignment.Center) {
            CcIcon(t.id.icon(), if (t.on) Color.White else Cc.Muted, 20.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(
                t.label, style = sans(13f, 800, if (t.on) Cc.Ink else Cc.Muted, 1.2f),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    t.failed -> "Failed"
                    t.stateText != null -> t.stateText
                    t.id == TileId.WIFI && t.on && !ssid.isNullOrBlank() -> "On · $ssid"
                    t.on -> "On"
                    else -> "Off"
                },
                style = mono(10.5f, 700, if (t.failed) Cc.Bad else if (t.on) accent else Cc.Muted, 0.08f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun TileId.icon() = when (this) {
    TileId.WIFI -> CcIcons.Wifi
    TileId.BLUETOOTH -> CcIcons.Bluetooth
    TileId.DND -> CcIcons.Moon
    TileId.BYPASS -> CcIcons.Bolt
    TileId.AIRPLANE -> CcIcons.Plane
    TileId.XBOX -> CcIcons.Pad
    TileId.TRIGGERS -> CcIcons.Trig
    TileId.STICK -> CcIcons.Led
    TileId.HZ120 -> CcIcons.Hz
    TileId.SCREENSHOT -> CcIcons.Cam
    TileId.FLASHLIGHT -> CcIcons.Flashlight
    TileId.SCREEN_ON -> CcIcons.ScreenOn
    TileId.VIBRATION -> CcIcons.Vibration
    TileId.CHARGE_LIMIT -> CcIcons.ChargeLimit
    TileId.FPS -> CcIcons.Fps
    TileId.NOTIFICATIONS -> CcIcons.Bell
    TileId.SCREEN_RECORD -> CcIcons.Record
}

@Composable
internal fun Actions(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1.3f).height(46.dp)
                .glow(accent.copy(alpha = 0.45f), 22.dp, Pill)
                .background(accent, Pill)
                .ccClick { a.clearRam() },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Ram, Color.White, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text("Clear RAM · %.1f GB".format(ui.stats.ramUsedGb), style = riftTitle(16f, 800, Color.White))
        }
        Row(
            Modifier.weight(1f).height(46.dp)
                .background(Cc.Card2, Pill).border(1.dp, Cc.Line, Pill)
                .ccClick { a.screenshot() },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Cam, Cc.Ink, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text("Screenshot", style = riftTitle(16f, 800, Cc.Ink))
        }
    }
}

// ---------------------------------------------------------------- edit view

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.EditView(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val cfg = ui.config
    // v0.4.0 (31): edit mode only arranges tiles. Side, width, visibility,
    // the edge handle and the rest live in Launcher Settings > Control Panel.
    Text(
        "Look and behavior settings are in Launcher Settings > Control Panel.",
        style = sans(12f, 700, Cc.Muted),
        modifier = Modifier.padding(bottom = 12.dp),
    )
    if (LocalCcRefresh.current) {
        OverlayRuntime.host().GamerCardStrip(ui.accent, Modifier.padding(bottom = 12.dp), compact = false)
    }
    FreeLayout(ui, a, edit = true)
    // .add-tray
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp)
            .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .dashedBorder(accent.copy(alpha = 0.4f), 16)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)
    ) {
        Kicker("Add control", accent, modifier = Modifier.padding(bottom = 0.dp))
        FlowRow(Modifier.padding(top = 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.addable.isEmpty()) Text("Every control is on the panel.", style = sans(12f, 700, Cc.Muted))
            ui.addable.forEach { key ->
                val label = TileId.entries.firstOrNull { it.name == key }?.label
                    ?: when (key) { "PERF" -> "Performance"; "FAN" -> "Fan"; "RAM" -> "RAM"; "BATTERY" -> "Battery"; "CLUSTER" -> "ClusterTune"; "METRICS" -> "Overlay options"; "PRESETS" -> "Presets"; "STATS" -> "Live stats squares"; "SLIDERS" -> "Sliders"; "BRIGHTNESS" -> "Brightness"; "METER_CPU" -> "CPU"; "METER_GPU" -> "GPU"; "METER_FPS" -> "FPS"; "RADIO" -> "Radio"; "TOGGLES" -> "Quick toggles"; "ACTIONS" -> "Clear RAM and Screenshot"; else -> key }
                Row(
                    Modifier.background(Cc.Card, Pill).border(1.dp, Cc.Line, Pill).ccClick { a.add(key) }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = accent, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)) { append("+ ") }
                            append(label)
                        },
                        style = sans(12f, 700, Cc.Ink),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun EditFooter(a: CcActions) {
    HintRow(
        listOf(Triple("A", Cc.Ok, "Pick up / drop"), Triple("B", Cc.Bad, "Back"), Triple("X", Color(0xFF5AA0E8), "Remove"), Triple("Start", Cc.Warn, "Save"))
    ) { g -> when (g) { "B" -> a.cancelEdit(); "A" -> a.doneEdit() } }
}

private fun Color.toArgbLong(): Long = (toArgb().toLong() and 0xFFFFFFFFL)

@Composable
private fun FieldLab(text: String) {
    Text(text, style = sans(12f, 700, Cc.Muted), modifier = Modifier.padding(bottom = 6.dp))
}

private fun Modifier.dashedBorder(color: Color, radius: Int) = drawBehind {
    drawRoundRect(
        color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.dp.toPx()),
        style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

// ---------------------------------------------------------------- Dec 16 full tile freedom

/** Columns in the free layout grid. Quick tiles take 1, brightness and volume 2, everything else the full width. */
private const val FreeCols = 4

private fun freeSpan(key: String): Int = when {
    key.startsWith("TILE_") || key in METER_KEYS || key == CcSection.RAM.name -> 1
    key == CcSection.BRIGHTNESS.name -> FreeCols
    key == "TILE_HZ120" || key == "TILE_SCREEN_RECORD" -> 2
    else -> FreeCols
}

/** Visible elements of the free layout, in order. A layout with only FPS is valid: anything can be hidden. */
fun freeLayoutItems(ui: CcUi): List<String> {
    val cfg = ui.config
    val tileNames = ui.tiles.map { it.id.name }
    return cfg.layout(tileNames).filter { k ->
        when {
            k == CcSection.TOGGLES.name || k == CcSection.SLIDERS.name -> false
            k.startsWith("TILE_") -> k.removePrefix("TILE_") in tileNames
            k == CcSection.VOLUME.name || k == CcSection.OVERLAY_TOGGLE.name -> false
            k == CcSection.HEADER.name && CcRefreshFlags.glass -> false
            // Overlay options moved to the top-right dropdown beside OVL in the header.
            k == CcSection.METRICS.name -> false
            k in METER_KEYS -> !cfg.meterHiddenKey(k)
            else -> {
                val s = CcSection.entries.firstOrNull { it.name == k } ?: return@filter false
                !cfg.hidden(s) && (s != CcSection.CLUSTER || ui.isAyn)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FreeLayout(ui: CcUi, a: CcActions, edit: Boolean) {
    val items = freeLayoutItems(ui).let { if (LocalCcRefresh.current) it.filter { k -> k != CcSection.HEADER.name } else it }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = if (LocalCcRefresh.current) 12.dp else 6.dp
        val bounds = remember { mutableStateMapOf<String, Rect>() }
        var dragKey by remember { mutableStateOf<String?>(null) }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }
        val curPos = remember { mutableStateMapOf<String, Offset>() }
        val startPos = remember { mutableStateMapOf<String, Offset>() }
        var dragStartBounds by remember { mutableStateOf<Rect?>(null) }
        // Latest ui for the long-lived drag gesture lambdas (never a stale layout or edit flag).
        val uiLatest by androidx.compose.runtime.rememberUpdatedState(ui)
        val editLatest by androidx.compose.runtime.rememberUpdatedState(edit)
        // Odin fix: explicit rows instead of FlowRow with fixed column widths, which wrapped to
        // 3 columns when rounding pushed the 4th tile over. Quick tiles share their row equally.
        val rows = mutableListOf<MutableList<String>>()
        var used = 0
        items.forEach { key ->
            val sp = freeSpan(key)
            if (rows.isEmpty() || used + sp > FreeCols) { rows.add(mutableListOf()); used = 0 }
            rows.last().add(key); used += sp
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (edit) 10.dp else 6.dp)) {
          rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            row.forEach { key ->
              // Intermittent drag fix: key each item by its layout key so a reorder moves the
              // composable (and its running drag gesture) with it instead of re-binding the slot.
              androidx.compose.runtime.key(key) {
                val span = freeSpan(key)
                val dragging = edit && dragKey == key
                val widthMod = if (span == 1) Modifier.weight(1f) else Modifier.weight(span.toFloat())
                Box(
                    widthMod.padding(bottom = if (span == FreeCols) 4.dp else 0.dp)
                        .onGloballyPositioned {
                            curPos[key] = it.positionInRoot(); if (dragKey != key) bounds[key] = it.boundsInRoot()
                            CcScrollFollow.items[key] = it
                        }
                        .onFocusChanged { if (it.hasFocus) CcScrollFollow.focused = key }
                        .bringIntoViewRequester(CcScrollFollow.requesters.getOrPut(key) { androidx.compose.foundation.relocation.BringIntoViewRequester() })
                        .focusRequester(CcScrollFollow.focusRequesters.getOrPut(key) { androidx.compose.ui.focus.FocusRequester() })
                        .then(Modifier)
                        .zIndex(if (dragging) 1f else 0f)
                        .then(if (dragging) Modifier.offset { val cur = curPos[key] ?: Offset.Zero; val st = startPos[key] ?: cur; IntOffset((st.x + dragOffset.x - cur.x).roundToInt(), (st.y + dragOffset.y - cur.y).roundToInt()) }.scale(1.04f) else Modifier)
                        // Press-and-hold never enters edit mode any more: Y is the only edit entry,
                        // so a hold on a tile (e.g. joystick lights) can open its deeper panel.
                        .then(if (!edit) Modifier else Modifier.pointerInput(key, edit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    run {
                                        dragKey = key; dragOffset = Offset.Zero
                                        startPos[key] = curPos[key] ?: Offset.Zero
                                        dragStartBounds = bounds[key]
                                        a.pickLayout(key)
                                    }
                                },
                                onDrag = { ch, d ->
                                    if (dragKey == key) {
                                        ch.consume()
                                        dragOffset += d
                                        val start = dragStartBounds ?: bounds[key]
                                        if (start != null) {
                                            val finger = start.topLeft + Offset(start.width / 2, start.height / 2) + dragOffset
                                            val target = bounds.entries.firstOrNull { (k, r) -> k != key && k in freeLayoutItems(uiLatest) && r.contains(finger) }?.key
                                            if (target != null) {
                                                a.moveLayoutTo(key, target)
                                                // keep the dragged tile under the finger after the reflow
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (dragKey == key) { dragKey = null; dragOffset = Offset.Zero; a.pickLayout(null); a.saveLayoutEdits() }
                                },
                                onDragCancel = { if (dragKey == key) { dragKey = null; dragOffset = Offset.Zero; a.pickLayout(null) } },
                            )
                        }),
                ) {
                    FreeItem(key, ui, a, edit)
                }
              }
            }
            }
          }
        }
    }
}

@Composable
private fun FreeItem(key: String, ui: CcUi, a: CcActions, edit: Boolean) {
    val accent = ui.accent
    val s = ui.stats
    if (key in METER_KEYS) {
        val st = ui.stats
        Box(Modifier.fillMaxWidth()) {
            if (LocalCcRefresh.current) {
                when (key) {
                    "METER_CPU" -> RefreshStatTile("CPU", st.cpuTemp?.toFloat(), "°C", st.cpuLoad?.let { "$it% load" } ?: "load", (st.cpuLoad ?: 0) / 100f, entrance = true)
                    "METER_GPU" -> RefreshStatTile("GPU", st.gpuTemp?.toFloat(), "°C", st.gpuLoad?.let { "$it% load" } ?: "load", (st.gpuLoad ?: 0) / 100f, entrance = true)
                    else -> RefreshStatTile("FPS", st.fps?.toFloat(), "", when (st.fpsSource) { FpsSource.GAME_FRAMES -> "game"; FpsSource.LAUNCHER_UI -> "launcher UI"; null -> "panel" }, ((st.fps ?: 0).toFloat() / st.displayRefreshHz.coerceAtLeast(1)).coerceIn(0f, 1f), entrance = true)
                }
            } else when (key) {
                "METER_CPU" -> SquareMeter("CPU", st.cpuTemp?.let { "$it°C" } ?: "–", st.cpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.fillMaxWidth(), fill = tempRing(st.cpuTemp).first, ringColor = tempRing(st.cpuTemp).second)
                "METER_GPU" -> SquareMeter("GPU", st.gpuTemp?.let { "$it°C" } ?: "–", st.gpuLoad?.let { "$it%" } ?: "–", "load", accent, Modifier.fillMaxWidth(), fill = tempRing(st.gpuTemp).first, ringColor = tempRing(st.gpuTemp).second)
                else -> SquareMeter("FPS", st.fps?.toString() ?: "–", when (st.fpsSource) { FpsSource.GAME_FRAMES -> "game"; FpsSource.LAUNCHER_UI -> "launcher UI"; null -> "panel" }, null, Cc.Ok, Modifier.fillMaxWidth(), fill = fpsRing(st.fps).first, ringColor = fpsRing(st.fps).second)
            }
            if (!edit) {
                // D-pad can land on a meter square, so down never dead-ends on a row of meters.
                Box(Modifier.matchParentSize().focusable())
            }
            if (edit) {
                if (ui.editHighlight == key || ui.pickedMeter?.let { meterKeyOf(it) == key } == true) Box(Modifier.matchParentSize().dashedOutline(if (ui.pickedMeter != null) accent else Color.White, 18.dp, 2.dp, solid = true))
                Tools(true, { a.removeMeterSquare(key) }, Modifier.align(Alignment.TopCenter))
            }
        }
        return
    }
    if (key.startsWith("TILE_")) {
        val id = TileId.entries.firstOrNull { "TILE_" + it.name == key } ?: return
        val t = ui.tiles.firstOrNull { it.id == id } ?: return
        val picked = edit && ui.picked == id
        Box(
            Modifier.fillMaxWidth()
                .then(if (picked) Modifier.scale(1.06f) else Modifier)
                .then(
                    if (picked) Modifier.glow(Color.Black.copy(alpha = 0.55f), 24.dp, RoundedCornerShape(16.dp))
                        .dashedOutline(accent, 16.dp, 2.dp, solid = true)
                    else if (edit) Modifier.dashedOutline(accent.copy(alpha = 0.75f), 16.dp) else Modifier
                )
        ) {
            val trackFocus: (Boolean) -> Unit = { f -> if (f) CcOpenFocus.tile = t.id else if (CcOpenFocus.tile == t.id) CcOpenFocus.tile = null }
            androidx.compose.runtime.CompositionLocalProvider(LocalCcFocusHook provides (if (edit) null else trackFocus)) {
                if (LocalCcRefresh.current) RefreshTile(t, accent, edit, ui.wifiSsid, edit && ui.editHighlight == key, {}, if (t.id == TileId.STICK) ({ a.openStickDetail() }) else null) { if (edit) a.pickLayout(if (picked) null else key) else a.tile(t.id) }
                else Tog(t, accent, edit, ssid = ui.wifiSsid, lit = edit && ui.editHighlight == key, onLongClick = if (t.id == TileId.STICK) ({ a.openStickDetail() }) else null) { if (edit) a.pickLayout(if (picked) null else key) else a.tile(t.id) }
            }
            if (edit) Tools(true, { a.removeTile(t.id) }, Modifier.align(Alignment.TopCenter))
        }
        return
    }
    val sec = CcSection.entries.firstOrNull { it.name == key } ?: return
    Editable(
        edit, accent, 14, minus = { a.removeSection(sec) }, a = a, section = sec,
        highlighted = ui.editHighlight == key, picked = ui.pickedSection == sec,
    ) {
        when (sec) {
            CcSection.HEADER -> Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                Row(
                    Modifier.fillMaxWidth().height(58.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        if (edit) "Arrange" else "Control Center",
                        style = riftTitle(36f, 700, Cc.Ink).copy(letterSpacing = (-0.6f).sp),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (LocalCcShowStatusPill.current) {
                        CcStatusPill(accent)
                    }
                    if (!ui.config.hidden(CcSection.OVERLAY_TOGGLE)) {
                        OverlayAbbrevToggle(ui.config.overlayOn, accent, edit) { if (!edit) a.tile(TileId.FPS) }
                    }
                    if (!edit && ui.view == CcView.OPEN) OverlayOptionsMenuButton(accent)
                }
                if (edit) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "A picks a tile up, the D-pad moves it, A drops it. X removes it, Start saves.",
                        style = sans(14f, 700, Cc.Muted),
                    )
                } else if (ui.view == CcView.OPEN) {
                    Spacer(Modifier.height(14.dp))
                    OverlayRuntime.host().GamerCardStrip(accent, Modifier, compact = false)
                }
            }
            CcSection.PRESETS -> Presets(ui, a)
            CcSection.STATS -> StatsSection(ui, a, edit)
            CcSection.RAM -> Box(Modifier.fillMaxWidth()) {
              if (LocalCcRefresh.current) RefreshStatTile("RAM", s.ramUsedGb, "GB", "of %.0f GB".format(s.ramTotalGb), if (s.ramTotalGb > 0f) s.ramUsedGb / s.ramTotalGb else 0f, decimals = 1, entrance = true)
              else SquareMeter(
                "RAM",
                "%.1f GB".format(s.ramUsedGb),
                "of %.0f GB".format(s.ramTotalGb), null, accent, Modifier.fillMaxWidth(),
                fill = ramRing(s).first, ringColor = ramRing(s).second,
              )
              if (!edit) Box(Modifier.matchParentSize().focusable())
            }
            CcSection.BATTERY -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(5)) { RefreshBattery(s, ui.sessionLabel) } else BatteryReadouts(s, accent)
            CcSection.PERF -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(6)) { RefreshPerf(ui, a) } else PerfSection(ui, a, false)
            CcSection.FAN -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(8)) { RefreshFan(ui, a) } else FanSection(ui, a, false)
            CcSection.CLUSTER -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(7)) { RefreshCluster(ui, a) } else ClusterSection(ui, a, false)
            CcSection.METRICS -> {}
            CcSection.BRIGHTNESS -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(3)) { RefreshBrightness(ui.brightness, accent) { a.brightness(it) } } else SliderRow(CcIcons.Sun, "Bright", ui.brightness, accent, labelWidth = 58) { a.brightness(it) }
            CcSection.RADIO -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(1)) { RefreshRadio(ui, a, accent) } else RadioRow(ui, a)
            CcSection.ACTIONS -> if (LocalCcRefresh.current) Box(Modifier.refreshEnter(10)) { RefreshActions(ui, a, accent) } else Actions(ui, a)
            CcSection.BLADE_SPACE -> if (edit) Box(
                Modifier.fillMaxWidth().height(BladeToastClearance).dashedOutline(accent.copy(alpha = 0.5f), 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("BLADE TOAST SPACE", style = mono(10.5f, 700, Cc.Muted, 0.1f)) }
            else Spacer(Modifier.fillMaxWidth().height(BladeToastClearance))
            else -> {}
        }
    }
}

/** Odin fix: keeps the focused control (open view) or edit cursor in view when the D-pad moves. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
object CcScrollFollow {
    var scroll: androidx.compose.foundation.ScrollState? = null
    var focused: String? = null
    var editHighlight: String? = null
    val items = mutableMapOf<String, androidx.compose.ui.layout.LayoutCoordinates>()
    val requesters = mutableMapOf<String, androidx.compose.foundation.relocation.BringIntoViewRequester>()
    val focusRequesters = mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>()

    /**
     * Open view D-pad up/down by geometry: go to the nearest row above/below, preferring an item
     * that overlaps the current one horizontally, else the closest one in that row. Fixes down
     * dead-ending (e.g. on Screen record) when Compose focus search finds nothing straight below.
     * Returns true when focus moved.
     */
    fun moveVertical(down: Boolean): Boolean {
        val cur = focused ?: return false
        val c = items[cur]?.takeIf { it.isAttached }?.boundsInRoot() ?: return false
        val all = items.entries.mapNotNull { (k, v) -> if (v.isAttached) k to v.boundsInRoot() else null }
        val cand = all.filter { (k, r) -> k != cur && if (down) r.top >= c.bottom - 2f else r.bottom <= c.top + 2f }
        if (cand.isEmpty()) return false
        val edge = if (down) cand.minOf { it.second.top } else cand.maxOf { it.second.bottom }
        val rowTol = 24f
        val row = cand.filter { if (down) it.second.top <= edge + rowTol else it.second.bottom >= edge - rowTol }
        val overlap = row.filter { it.second.left < c.right - 1f && it.second.right > c.left + 1f }
        val pool = overlap.ifEmpty { row }
        val cx = (c.left + c.right) / 2f
        val best = pool.minByOrNull { kotlin.math.abs((it.second.left + it.second.right) / 2f - cx) } ?: return false
        val moved = runCatching { focusRequesters[best.first]?.requestFocus(); true }.getOrDefault(false)
        if (moved) focused = best.first
        return moved
    }
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate + kotlinx.coroutines.SupervisorJob())

    fun follow(edit: Boolean) {
        val key = (if (edit) editHighlight else focused) ?: return
        val req = requesters[key] ?: return
        scope.launch {
            kotlinx.coroutines.delay(30)
            val sc = scroll
            if (sc != null) {
                val coords = items[key] ?: return@launch
                val y = coords.positionInRoot().y
                val delta = when {
                    y < 140f -> (sc.value + y - 160f).toInt()
                    y > 860f -> (sc.value + y - 700f).toInt()
                    else -> sc.value
                }
                sc.animateScrollTo(delta.coerceIn(0, sc.maxValue), androidx.compose.animation.core.tween(480, easing = CcEase))
            } else {
                runCatching { req.bringIntoView() }
            }
        }
    }
}

/**
 * Locked meter size: the size of one square when FPS, CPU, RAM and GPU sit side by side in the top
 * row at the panel's normal (Medium, 690) width: (690 - 26 - 24 - 3 * 6) / 4 = 155.5.
 */
private val MeterSquareSize = 155.5.dp

private fun tempRing(t: Int?): Pair<Float, Color> =
    ((t ?: 0) / 100f).coerceIn(0f, 1f) to (if (t != null && t >= 70) Cc.Bad else Cc.Ok)

private fun ramRing(s: CcStats): Pair<Float, Color> {
    val frac = if (s.ramTotalGb > 0f) (s.ramUsedGb / s.ramTotalGb).coerceIn(0f, 1f) else 0f
    val c = when { s.ramUsedGb >= 10f -> Cc.Bad; s.ramUsedGb >= 6f -> Cc.Warn; else -> Cc.Ok }
    return frac to c
}

private fun fpsRing(fps: Int?): Pair<Float, Color> {
    val frac = ((fps ?: 0) / 60f).coerceIn(0f, 1f)
    val c = when { fps == null -> Cc.Muted; fps >= 50 -> Cc.Ok; fps >= 30 -> Cc.Warn; else -> Cc.Bad }
    return frac to c
}

/** Rounded-rect outline path starting at the top center, going clockwise. */
private fun outlinePath(w: Float, h: Float, r: Float, inset: Float): Path {
    val l = inset; val t = inset; val rr = w - inset; val b = h - inset
    val rad = r.coerceAtMost(minOf(rr - l, b - t) / 2f)
    return Path().apply {
        moveTo(w / 2f, t)
        lineTo(rr - rad, t)
        arcTo(Rect(rr - 2 * rad, t, rr, t + 2 * rad), -90f, 90f, false)
        lineTo(rr, b - rad)
        arcTo(Rect(rr - 2 * rad, b - 2 * rad, rr, b), 0f, 90f, false)
        lineTo(l + rad, b)
        arcTo(Rect(l, b - 2 * rad, l + 2 * rad, b), 90f, 90f, false)
        lineTo(l, t + rad)
        arcTo(Rect(l, t, l + 2 * rad, t + 2 * rad), 180f, 90f, false)
        lineTo(w / 2f, t)
    }
}

/**
 * Square meter tile. Fixed [MeterSquareSize], left-aligned in its slot, with a filling outline bar
 * traced around the rounded-rect edge (mockup: conic ring masked to the border). The track stays
 * visible under the fill; fill changes animate smoothly.
 */
@Composable
private fun SquareMeter(label: String, big: String, small: String, smallTag: String?, accent: Color, modifier: Modifier = Modifier, fill: Float = 0f, ringColor: Color = Cc.Ok) {
    val anim by androidx.compose.animation.core.animateFloatAsState(fill.coerceIn(0f, 1f), tween(450), label = "meterFill")
    Box(modifier, contentAlignment = Alignment.TopStart) {
        Column(
            Modifier.size(MeterSquareSize)
                .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .drawBehind {
                    val sw = 3.dp.toPx()
                    val path = outlinePath(size.width, size.height, 18.dp.toPx(), sw / 2f)
                    drawPath(path, Color.White.copy(alpha = 0.08f), style = Stroke(sw, cap = StrokeCap.Round))
                    if (anim > 0f) {
                        val pm = androidx.compose.ui.graphics.PathMeasure()
                        pm.setPath(path, false)
                        val seg = Path()
                        pm.getSegment(0f, pm.length * anim, seg, true)
                        drawPath(seg, ringColor, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                }
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label.uppercase(), style = mono(10.5f, 700, accent, 0.12f), maxLines = 1)
            Text(big, style = riftTitle(26f, 800, Cc.Ink, 1f), maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(small, style = mono(11f, 700, Cc.Muted), maxLines = 1)
                if (smallTag != null) Text(smallTag, style = sans(10f, 600, Cc.Faint), maxLines = 1)
            }
        }
    }
}

/** Mockup battery tile: three spaced readouts instead of one bar. */
@Composable
internal fun BatteryReadouts(s: CcStats, accent: Color) {
    Row(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .border(1.dp, Cc.Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        @Composable fun cell(label: String, value: String, note: String?) = Column {
            Text(label.uppercase(), style = mono(10f, 700, Cc.Muted, 0.12f))
            Spacer(Modifier.height(3.dp))
            Text(value, style = riftTitle(20f, 800, Cc.Ink, 1f))
            if (note != null) Text(note, style = sans(10.5f, 600, Cc.Faint))
        }
        cell("Battery", s.batteryPct.toString() + "%", null)
        cell("Time left", s.batteryNote?.takeIf { it.isNotBlank() } ?: "n/a", "at this drain")
        cell("Session", "n/a", "not tracked here")
    }
}


/** Mockup header status: Wi-Fi, Bluetooth, battery % (and Radio state), then the clock. */
@Composable
private fun HeaderStatus(ui: CcUi, accent: Color) {
    val wifiOn = ui.tiles.firstOrNull { it.id == TileId.WIFI }?.on
        ?: false
    val btOn = ui.tiles.firstOrNull { it.id == TileId.BLUETOOTH }?.on ?: false
    Row(
        Modifier.padding(top = 4.dp).background(Cc.Card2.copy(alpha = 0.55f), Pill).border(1.dp, Cc.Line, Pill)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (ui.radioPlaying) Text("Rift Radio", style = mono(10.5f, 700, accent, 0.06f))
        CcIcon(CcIcons.Wifi, if (wifiOn) Cc.Ink else Cc.Faint, 16.dp)
        CcIcon(CcIcons.Bluetooth, if (btOn) Cc.Ink else Cc.Faint, 16.dp)
        Text(ui.stats.batteryPct.toString() + "%", style = mono(12f, 700, if (ui.stats.batteryPct <= 20) Cc.Warn else Cc.Ink))
    }
}

/** Mockup "prime" card: a titled block with icon, subtitle and the existing controls inside. */
@Composable
internal fun PrimeCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, trailing: String?, chamfer: Boolean = false, content: @Composable () -> Unit) {
    val cardShape = if (chamfer) ClusterTuneCardShape else RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(Cc.Card2.copy(alpha = 0.55f), cardShape)
            .border(1.dp, accent.copy(alpha = 0.30f), cardShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                CcIcon(icon, accent, 18.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = riftTitle(17f, 800, Cc.Ink))
                Text(subtitle, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailing != null) Text(trailing.uppercase(), style = mono(10.5f, 700, accent, 0.1f))
        }
        content()
    }
}

private fun meterKeyOf(m: CcMeter) = when (m) {
    CcMeter.FPS -> "METER_FPS"
    CcMeter.GPU_TEMP, CcMeter.GPU_LOAD -> "METER_GPU"
    else -> "METER_CPU"
}

/** Overlay toggle in the gap under the header status pill: "OVL" in accent when on, muted when off. */
@Composable
internal fun OverlayAbbrevToggle(on: Boolean, accent: Color, edit: Boolean, onTap: () -> Unit) {
    Box(
        Modifier.size(46.dp)
            .then(if (edit) Modifier else Modifier.ccClick(999.dp) { onTap() })
            .semantics { contentDescription = "Overlay on/off" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(46.dp)
                .background(Cc.Card2.copy(alpha = 0.70f), CircleShape)
                .border(1.5.dp, if (on) accent else Color.White.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("OVL", style = mono(14f, 700, if (on) accent else Cc.Muted, 0.06f), maxLines = 1)
        }
    }
}

/**
 * Control center header status pill in the home-screen status pill style (same glass fill, accent
 * border and glow, same status icons and clock). One cohesive pill: battery, Wi-Fi, Bluetooth,
 * Do Not Disturb and the time, read live from the system. No Rift Radio segment (the Radio tile covers it).
 */
@Composable
private fun CcStatusPill(accent: Color) {
    OverlayRuntime.host().StatusBar(
        accent = accent,
        modifier = Modifier,
    )
}
