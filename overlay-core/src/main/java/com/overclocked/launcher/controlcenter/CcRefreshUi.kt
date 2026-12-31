package com.overclocked.launcher.controlcenter

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val CcEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal val CcCloseEase = CubicBezierEasing(0.4f, 0f, 0.8f, 0.4f)
internal const val CcRefreshWidth = 870
internal val CcHairline = Color.White.copy(alpha = 0.08f)
internal val CcStatBorder = Color.White.copy(alpha = 0.11f)
internal val CcMutedRefresh = Color(0xFF8F8D99)
internal val CcInkRefresh = Color(0xFFF2F1F5)

@Composable
internal fun ccMotionMs(base: Int): Int = if (LocalCcReduceMotion.current) 0 else base

@Composable
internal fun RefreshHeader(
    ui: CcUi,
    edit: Boolean,
    accent: Color,
    onOverlayToggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(120.dp).padding(start = 36.dp, end = 36.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (edit) "Arrange" else "Control Center",
            style = riftTitle(44f, 600, CcInkRefresh).copy(letterSpacing = (-1.1f).sp),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.weight(1f))
        if (LocalCcShowStatusPill.current) {
            RefreshStatusRow()
        }
        if (!ui.config.hidden(CcSection.OVERLAY_TOGGLE)) {
            RefreshOvl(ui.config.overlayOn, accent, edit, onOverlayToggle)
        }
        if (!edit && ui.view == CcView.OPEN) RefreshSettingsButton(accent)
    }
}

@Composable
internal fun RefreshOvl(on: Boolean, accent: Color, edit: Boolean, onTap: () -> Unit) {
    Box(
        Modifier
            .then(if (edit) Modifier else Modifier.ccClick(6.dp) { onTap() })
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .semantics { contentDescription = "Overlay on/off" },
        contentAlignment = Alignment.Center,
    ) {
        Text("OVL", style = mono(14f, 500, if (on) accent else CcMutedRefresh, 0.06f), maxLines = 1)
    }
}

@Composable
internal fun RefreshSettingsButton(accent: Color) {
    val open by CcPanelState.overlayMenuOpenFlow.collectAsState()
    val report = LocalCcOverlayMenuAnchor.current
    Box(
        Modifier
            .size(42.dp)
            .onGloballyPositioned { report(it.boundsInRoot()) }
            .then(if (open) Modifier.background(accent.copy(alpha = 0.10f), RoundedCornerShape(6.dp)) else Modifier)
            .ccClick(6.dp) { CcPanelState.overlayMenuOpen = !open }
            .semantics { contentDescription = if (open) "Hide overlay options" else "Overlay options" },
        contentAlignment = Alignment.Center,
    ) {
        CcIcon(CcIcons.Sliders, if (open) accent else Color(0xFFD9D7DF), 26.dp)
    }
}

@Composable
private fun RefreshStatusRow() {
    val context = LocalContext.current
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            clock = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            delay(15_000)
        }
    }
    val wifi = remember {
        runCatching {
            val wm = context.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
            wm?.isWifiEnabled == true
        }.getOrDefault(false)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            listOf(6, 9, 12, 15).forEachIndexed { i, h ->
                Box(Modifier.width(3.dp).height(h.dp).background(if (wifi || i < 3) CcInkRefresh else CcMutedRefresh, RoundedCornerShape(1.dp)))
            }
        }
        Text(clock, style = riftTitle(18f, 500, CcInkRefresh))
        CcIcon(CcIcons.Wifi, if (wifi) CcInkRefresh else CcMutedRefresh, 18.dp)
        CcIcon(CcIcons.Bluetooth, CcMutedRefresh, 18.dp)
    }
}

@Composable
internal fun RefreshStatTile(
    label: String,
    value: Float?,
    unit: String,
    subtitle: String,
    load: Float,
    decimals: Int = 0,
    entrance: Boolean,
) {
    val reduce = LocalCcReduceMotion.current
    val target = value ?: 0f
    var shown by remember { mutableFloatStateOf(if (entrance && !reduce && value != null) 0f else target) }
    var tick by remember { mutableFloatStateOf(0f) }
    var primed by remember { mutableStateOf(false) }
    LaunchedEffect(target, value == null) {
        if (value == null) {
            shown = 0f
            primed = true
            return@LaunchedEffect
        }
        val from = shown
        val dur = when {
            reduce -> 0
            !primed && entrance -> 800
            else -> 650
        }
        if (!primed && entrance && !reduce) {
            val start = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val t = ((now - start) / 1_000_000f / dur.coerceAtLeast(1)).coerceIn(0f, 1f)
                val e = 1f - (1f - t) * (1f - t) * (1f - t)
                shown = from + (target - from) * e
                if (t >= 1f) break
            }
        } else if (dur == 0) {
            shown = target
        } else {
            if (primed && from != target) {
                launch {
                    val start = androidx.compose.runtime.withFrameNanos { it }
                    while (true) {
                        val now = androidx.compose.runtime.withFrameNanos { it }
                        val t = ((now - start) / 1_000_000f / 400f).coerceIn(0f, 1f)
                        tick = if (t < 0.35f) t / 0.35f else 1f - (t - 0.35f) / 0.65f
                        if (t >= 1f) { tick = 0f; break }
                    }
                }
            }
            val start = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val t = ((now - start) / 1_000_000f / dur).coerceIn(0f, 1f)
                val e = 1f - (1f - t) * (1f - t) * (1f - t)
                shown = from + (target - from) * e
                if (t >= 1f) break
            }
        }
        primed = true
    }
    val bar by animateFloatAsState(
        load.coerceIn(0f, 1f),
        tween(if (reduce) 0 else 800, delayMillis = if (!primed && entrance && !reduce) 180 else 0, easing = CcEase),
        label = "statBar",
    )
    val text = when {
        value == null -> "n/a"
        decimals > 0 -> "%.${decimals}f".format(shown)
        else -> shown.roundToInt().toString()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color.White.copy(alpha = 0.022f), RoundedCornerShape(10.dp))
            .border(1.dp, CcStatBorder, RoundedCornerShape(10.dp))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 15.dp),
    ) {
        Text(label.uppercase(), style = mono(13f, 500, CcMutedRefresh, 0.09f), maxLines = 1)
        Row(
            Modifier.padding(top = 17.dp).graphicsLayer { translationY = -5.dp.toPx() * tick; alpha = 1f - 0.45f * tick },
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(text, style = riftTitle(48f, 500, CcInkRefresh).copy(letterSpacing = (-1.6f).sp, fontFeatureSettings = "tnum"), maxLines = 1)
            if (unit.isNotEmpty() && value != null) {
                Text(unit, style = riftTitle(22f, 500, CcInkRefresh), modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
            }
        }
        Text(subtitle, style = sans(14f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 5.dp), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.09f))) {
            Box(Modifier.fillMaxWidth(bar).fillMaxHeight().background(Cc.Ok, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
internal fun RefreshRadio(ui: CcUi, a: CcActions, accent: Color) {
    val enabled = ui.radioTitle != null
    val playing = ui.radioPlaying
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.025f))))
            .border(1.dp, CcHairline, RoundedCornerShape(10.dp))
            .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 17.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RefreshEqualizer(accent, playing)
            Column(Modifier.weight(1f)) {
                Text("RIFT RADIO", style = mono(13f, 500, accent, 0.09f))
                Text(
                    ui.radioTitle ?: "Rift Radio is off",
                    style = riftTitle(29f, 600, CcInkRefresh).copy(letterSpacing = (-0.3f).sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    ui.radioArtist?.let { "music by $it" } ?: "Turn it on in Settings",
                    style = sans(15f, 500, Color(0xFFAAA8B3)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RefreshMediaBtn("Prev", CcIcons.Prev, enabled, CcInkRefresh) { a.radioPrev() }
            RefreshMediaBtn(if (playing) "Pause" else "Play", if (playing) CcIcons.Pause else CcIcons.Play, enabled, if (playing) accent else CcInkRefresh) { a.radioToggle() }
            RefreshMediaBtn("Next", CcIcons.Next, enabled, CcInkRefresh) { a.radioNext() }
        }
        val prog = (ui.radioProgress ?: 0f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().padding(top = 18.dp).height(3.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(prog).fillMaxHeight().background(accent, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
private fun RefreshMediaBtn(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.height(46.dp).ccClick(6.dp, enabled) { onClick() }.padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CcIcon(icon, if (enabled) color else CcMutedRefresh, 18.dp)
        Text(label, style = sans(16f, 600, if (enabled) color else CcMutedRefresh))
    }
}

@Composable
private fun RefreshEqualizer(accent: Color, playing: Boolean) {
    val reduce = LocalCcReduceMotion.current
    val t = rememberInfiniteTransition(label = "eq")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "eqPhase")
    val heights = listOf(18f, 36f, 46f, 30f, 16f)
    Row(
        Modifier.size(64.dp).background(accent.copy(alpha = 0.13f), RoundedCornerShape(8.dp)),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        heights.forEachIndexed { i, h ->
            val scale = when {
                !playing -> 0.45f
                reduce -> 0.85f
                else -> 0.4f + 0.6f * ((phase + i * 0.17f) % 1f)
            }
            Box(Modifier.width(4.dp).height((h * scale).dp).background(accent, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
internal fun RefreshBrightness(value: Float, accent: Color, onChange: (Float) -> Unit) {
    var width by remember { mutableIntStateOf(1) }
    val shown by animateFloatAsState(value.coerceIn(0f, 1f), tween(ccMotionMs(200), easing = CcEase), label = "bright")
    Row(
        Modifier.fillMaxWidth().height(70.dp).ccClick(6.dp) { }.focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { onChange((value - 0.03f).coerceIn(0f, 1f)); true }
                    Key.DirectionRight -> { onChange((value + 0.03f).coerceIn(0f, 1f)); true }
                    else -> false
                }
            }
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectDragGestures { ch, _ -> onChange((ch.position.x / width).coerceIn(0f, 1f)) } },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CcIcon(CcIcons.Sun, accent, 26.dp)
        Text("BRIGHTNESS", style = mono(13f, 500, accent, 0.09f), modifier = Modifier.width(110.dp), maxLines = 1)
        Box(Modifier.weight(1f).height(20.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.12f))) {
                Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(accent))
            }
            Box(
                Modifier
                    .offset { IntOffset(((width - 32.dp.toPx()) * shown).roundToInt(), 0) }
                    .size(20.dp)
                    .background(CcInkRefresh, CircleShape),
            )
        }
        Text("${(value * 100).roundToInt()}%", style = riftTitle(25f, 500, CcInkRefresh), modifier = Modifier.width(66.dp), textAlign = TextAlign.End)
    }
}

@Composable
internal fun RefreshBattery(s: CcStats, session: String?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        RefreshBatCell("Battery", "${s.batteryPct}%", null, Modifier.weight(1f), first = true)
        RefreshBatCell("Time left", s.batteryNote?.takeIf { it.isNotBlank() } ?: "n/a", "at this drain", Modifier.weight(1.35f))
        RefreshBatCell("Session", session ?: "n/a", if (session != null) "this session" else "not tracked here", Modifier.weight(1f))
    }
}

@Composable
private fun RefreshBatCell(label: String, value: String, note: String?, modifier: Modifier, first: Boolean = false) {
    Column(
        modifier
            .then(if (first) Modifier else Modifier.drawBehind { drawLine(CcHairline, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx()) }.padding(start = 24.dp))
            .padding(end = 8.dp),
    ) {
        Text(label.uppercase(), style = mono(13f, 500, CcMutedRefresh, 0.09f))
        Text(value, style = riftTitle(34f, 500, CcInkRefresh).copy(letterSpacing = (-0.6f).sp), modifier = Modifier.padding(top = 8.dp))
        Text(note ?: " ", style = sans(14f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
internal fun RefreshSectionHead(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, trailing: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        CcIcon(icon, accent, 25.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = riftTitle(24f, 500, CcInkRefresh).copy(letterSpacing = (-0.2f).sp))
            Text(subtitle, style = sans(15f, 500, CcMutedRefresh), modifier = Modifier.padding(top = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) Text(trailing.uppercase(), style = mono(13f, 500, accent, 0.09f))
    }
}

@Composable
internal fun RefreshUnderlineSeg(
    options: List<Pair<Int, String>>,
    selected: Int?,
    failed: Boolean,
    accent: Color,
    disabledValues: Set<Int> = emptySet(),
    onSelect: (Int) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val reduce = LocalCcReduceMotion.current
    var rowW by remember { mutableIntStateOf(1) }
    val idx = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val slot = if (options.isEmpty()) 1f else 1f / options.size
    val underlineX by animateFloatAsState(idx * slot, tween(if (reduce) 0 else 300, easing = CcEase), label = "segX")
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .onFocusChanged { focused = it.hasFocus }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val cur = options.indexOfFirst { it.first == selected }
                when (e.key) {
                    Key.DirectionLeft -> {
                        val n = (cur - 1).coerceAtLeast(0)
                        if (n != cur && options[n].first !in disabledValues) onSelect(options[n].first)
                        true
                    }
                    Key.DirectionRight -> {
                        val n = (cur + 1).coerceAtMost(options.lastIndex)
                        if (n != cur && options[n].first !in disabledValues) onSelect(options[n].first)
                        true
                    }
                    else -> false
                }
            }
            .then(
                if (focused) Modifier.background(
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.12f), accent.copy(alpha = 0.025f))),
                    RoundedCornerShape(6.dp),
                ) else Modifier
            )
            .drawWithContent {
                drawContent()
                if (focused) drawCcCornerFocus(accent)
            }
            .onSizeChanged { rowW = it.width.coerceAtLeast(1) },
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            options.forEach { (v, label) ->
                val disabled = v in disabledValues
                val on = v == selected && !disabled
                val color by animateColor(if (on) accent else if (disabled) CcMutedRefresh.copy(alpha = 0.32f) else CcMutedRefresh, reduce)
                Box(
                    Modifier.weight(1f).fillMaxHeight().then(if (disabled) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null) { onSelect(v) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = sans(19f, 600, if (failed && on) Cc.Bad else color), maxLines = 1)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            val label = options.getOrNull(idx)?.second ?: ""
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val measured = measurer.measure(label, style = sans(19f, 600, accent)).size.width.toFloat()
            val underlineW by animateFloatAsState(measured, tween(if (reduce) 0 else 300, easing = CcEase), label = "segW")
            Box(
                Modifier
                    .offset { IntOffset((underlineX * rowW + (rowW * slot - underlineW) / 2f).roundToInt(), 0) }
                    .width(with(androidx.compose.ui.platform.LocalDensity.current) { underlineW.toDp() })
                    .height(3.dp)
                    .background(accent, RoundedCornerShape(1.dp)),
            )
        }
    }
}

@Composable
private fun animateColor(target: Color, reduce: Boolean): androidx.compose.runtime.State<Color> {
    return androidx.compose.animation.animateColorAsState(target, tween(if (reduce) 0 else 250), label = "segColor")
}

@Composable
internal fun RefreshLink(label: String, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier.padding(top = 12.dp).height(30.dp).ccClick(6.dp) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = sans(16f, 600, accent))
        Spacer(Modifier.width(5.dp))
        CcIcon(CcIcons.ChevRight, accent, 18.dp)
    }
}

@Composable
internal fun RefreshTile(
    t: TileUi,
    accent: Color,
    edit: Boolean,
    ssid: String?,
    lit: Boolean,
    onFocus: (Boolean) -> Unit,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val reduce = LocalCcReduceMotion.current
    val scale by animateFloatAsState(if (pressed && !reduce) 0.96f else 1f, tween(if (pressed) 180 else 140, easing = CcEase), label = "tilePress")
    val on = t.on
    val state = when {
        t.failed -> "Failed"
        t.stateText != null -> t.stateText
        t.id == TileId.WIFI && t.on && !ssid.isNullOrBlank() -> "On · $ssid"
        t.on -> "On"
        else -> "Off"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(86.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.018f))
            .then(
                if (on) Modifier.background(Brush.linearGradient(listOf(accent.copy(alpha = 0.105f), accent.copy(alpha = 0.025f))))
                else Modifier
            )
            .border(1.dp, if (t.failed) Cc.Bad else if (on) accent.copy(alpha = 0.30f) else CcHairline, RoundedCornerShape(10.dp))
            .onFocusChanged { onFocus(it.isFocused) }
            .then(
                if (onLongClick != null && !edit) Modifier.ccLongClick(onClick, onLongClick)
                else Modifier.ccClick(10.dp, onClick = {
                    pressed = true
                    onClick()
                })
            )
            .then(if (lit) Modifier.border(2.dp, Color.White, RoundedCornerShape(10.dp)) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LaunchedEffect(pressed) { if (pressed) { delay(140); pressed = false } }
        CcIcon(t.id.icon(), if (on) accent else CcMutedRefresh, 27.dp)
        Column(Modifier.weight(1f)) {
            Text(t.label, style = sans(15.5f, 600, CcInkRefresh), maxLines = 1, overflow = TextOverflow.Ellipsis)
            androidx.compose.animation.Crossfade(targetState = state.uppercase(), animationSpec = tween(if (reduce) 0 else 280), label = "tileState") { shown ->
                Text(shown, style = mono(12f, 500, if (t.failed) Cc.Bad else if (on) Color(0xFFD9B0B0) else CcMutedRefresh, 0.04f), modifier = Modifier.padding(top = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun RefreshActions(ui: CcUi, a: CcActions, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.weight(1.35f).height(56.dp).background(accent, RoundedCornerShape(6.dp)).ccClick(6.dp) { a.clearRam() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Ram, Color(0xFF171116), 22.dp)
            Spacer(Modifier.width(11.dp))
            Text("Clear RAM · %.1f GB".format(ui.stats.ramUsedGb), style = sans(17f, 600, Color(0xFF171116)))
        }
        Row(
            Modifier.weight(1f).height(56.dp).border(1.dp, CcHairline, RoundedCornerShape(6.dp)).ccClick(6.dp) { a.screenshot() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Cam, CcInkRefresh, 22.dp)
            Spacer(Modifier.width(11.dp))
            Text("Screenshot", style = sans(17f, 600, CcInkRefresh))
        }
    }
}

@Composable
internal fun RefreshFooter(a: CcActions, edit: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(68.dp).drawBehind { drawLine(CcHairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) },
        horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RefreshHint("A", Cc.Ok, if (edit) "Swap" else "Select")
        RefreshHint("B", Cc.Bad, if (edit) "Back" else "Close") { if (edit) a.cancelEdit() else a.close() }
        if (edit) {
            RefreshHint("X", Color(0xFF5AA0E8), "Remove")
            RefreshHint("Start", Cc.Warn, "Save") { a.doneEdit() }
        } else {
            RefreshHint("Y", Color(0xFFD9B85E), "Edit tiles") { a.enterEdit() }
        }
    }
}

@Composable
private fun RefreshHint(letter: String, color: Color, label: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.then(if (onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(28.dp).border(1.5.dp, color, CircleShape), contentAlignment = Alignment.Center) {
            Text(letter, style = sans(13f, 600, color))
        }
        Text(label.uppercase(), style = mono(13f, 500, CcMutedRefresh, 0.06f))
    }
}

@Composable
internal fun RefreshScrollBar(scroll: androidx.compose.foundation.ScrollState) {
    val max = scroll.maxValue.coerceAtLeast(1)
    val q = scroll.value / max.toFloat()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(y = ((q - 0.5f) * 240).dp)
                .width(5.dp)
                .height(120.dp)
                .background(LocalCcAccent.current, RoundedCornerShape(5.dp)),
        )
    }
}

@Composable
internal fun RefreshScrollFade(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color(0xFF121116), 0.02f to Color.Transparent, 0.96f to Color.Transparent, 1f to Color(0xFF121116)))
        },
    ) { content() }
}

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.RefreshOverlayPopover(ui: CcUi, a: CcActions, accent: Color, closing: Boolean = false, onClosed: () -> Unit = {}) {
    val reduce = LocalCcReduceMotion.current
    val first = remember { FocusRequester() }
    val appear = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(closing) {
        if (closing) {
            if (!reduce) appear.animateTo(0f, tween(180, easing = CcEase))
            onClosed()
        } else {
            if (!reduce) appear.animateTo(1f, tween(280, easing = CcEase)) else appear.snapTo(1f)
            delay(60)
            runCatching { first.requestFocus() }
        }
    }
    Box(
        Modifier.matchParentSize()
            .background(Color(0xFF0A090D).copy(alpha = 0.48f * appear.value))
            .clickable(remember { MutableInteractionSource() }, null) { CcPanelState.overlayMenuOpen = false },
    )
    val style = ui.config.overlayStyleEnum
    val canOverlay = Settings.canDrawOverlays(LocalContext.current)
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = 108.dp, end = 35.dp)
            .width(604.dp)
            .graphicsLayer {
                alpha = appear.value
                val s = if (closing) 0.95f + 0.05f * appear.value else 0.92f + 0.08f * appear.value
                scaleX = s
                scaleY = s
                translationY = -8.dp.toPx() * (1f - appear.value)
                transformOrigin = TransformOrigin(1f, 0f)
            }
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF211C22), Color(0xFF18171D), Color(0xFF17161C))))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .clickable(remember { MutableInteractionSource() }, null) {}
            .padding(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("OVERLAY OPTIONS", style = mono(14f, 500, CcInkRefresh, 0.10f), modifier = Modifier.weight(1f))
            Text(
                if (ui.config.overlayOn) "ON" else "OFF",
                style = mono(12f, 500, if (ui.config.overlayOn) accent else CcMutedRefresh, 0.08f),
                modifier = Modifier.ccClick(4.dp) { a.tile(TileId.FPS) }.padding(horizontal = 6.dp, vertical = 8.dp),
            )
            Row(
                Modifier.ccClick(4.dp) { CcPanelState.overlayMenuOpen = false }.padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CcIcon(CcIcons.CloseX, CcInkRefresh, 17.dp)
                Text("Close", style = sans(16f, 600, CcInkRefresh))
            }
        }
        OverlayMetric.entries.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEachIndexed { col, m ->
                    val on = m.name in ui.config.overlayMetrics
                    RefreshCheck(
                        label = m.label,
                        on = on,
                        accent = accent,
                        modifier = Modifier.weight(1f).then(if (row == 0 && col == 0) Modifier.focusRequester(first) else Modifier),
                    ) { a.toggleOverlayMetric(m) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
        RefreshPopSeg("Style", OverlayStyle.entries.map { it.label }, style.ordinal, accent) { a.setOverlayStyle(OverlayStyle.entries[it]) }
        if (style == OverlayStyle.PILL) {
            RefreshPopSeg("Pill size", OverlayPillSize.entries.map { it.label }, ui.config.overlayPillSizeEnum.ordinal, accent) { a.setOverlayPillSize(OverlayPillSize.entries[it]) }
        }
        RefreshPopSeg("Alignment", OverlayAlignment.entries.map { it.label }, ui.config.overlayAlignmentEnum.ordinal, accent) { a.setOverlayAlignment(OverlayAlignment.entries[it]) }
        RefreshHudSize(ui.config.overlayTopBarScaleValue, accent) { a.setOverlayTopBarScale(it) }
        val bgOpacity = ui.config.overlayOpacityValue
        val transparency = 1f - bgOpacity
        RefreshPopSlider("Transparency", transparency, accent) { a.setOverlayOpacity(1f - it) }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.ccClick(5.dp) { a.resetOverlayMetrics() }.padding(horizontal = 8.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                CcIcon(CcIcons.Refresh, accent, 18.dp)
                Text("Reset", style = sans(17f, 600, accent))
            }
            if (!canOverlay) {
                Text("Needs Display over other apps to show over games.", style = sans(12f, 500, CcMutedRefresh), modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun RefreshCheck(label: String, on: Boolean, accent: Color, modifier: Modifier, onToggle: () -> Unit) {
    Row(
        modifier
            .height(43.dp)
            .drawBehind { drawLine(CcHairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .ccClick(5.dp) { onToggle() }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(20.dp)
                .border(1.5.dp, if (on) accent else Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                .background(if (on) accent.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (on) CcIcon(CcIcons.Check, accent, 15.dp)
        }
        Text(label, style = sans(17f, 500, if (on) CcInkRefresh else Color(0xFFAAA8B3)), maxLines = 1)
    }
}

@Composable
private fun RefreshPopSeg(label: String, options: List<String>, selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label.uppercase(), style = mono(13f, 500, Color(0xFFAAA8B3), 0.09f), modifier = Modifier.width(145.dp))
        Box(Modifier.weight(1f)) {
            RefreshUnderlineSeg(options.mapIndexed { i, s -> i to s }, selected, false, accent) { onSelect(it) }
        }
    }
}

@Composable
private fun RefreshHudSize(value: Float, accent: Color, onChange: (Float) -> Unit) {
    val v = OverlayTopBarScale.clamp(value)
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp).ccClick(5.dp) {}.focusable()
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionLeft -> { onChange(OverlayTopBarScale.clamp(v - OverlayTopBarScale.STEP)); true }
                Key.DirectionRight -> { onChange(OverlayTopBarScale.clamp(v + OverlayTopBarScale.STEP)); true }
                else -> false
            }
        }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("HUD text size", style = sans(17f, 600, CcInkRefresh))
            Text("${(v * 100).roundToInt()}%", style = riftTitle(23f, 500, accent))
        }
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RefreshStep("-", v > OverlayTopBarScale.MIN + 0.001f) { onChange(OverlayTopBarScale.clamp(v - OverlayTopBarScale.STEP)) }
            RefreshPopSliderTrackFill((v - OverlayTopBarScale.MIN) / (OverlayTopBarScale.MAX - OverlayTopBarScale.MIN), accent) { f ->
                onChange(OverlayTopBarScale.clamp(OverlayTopBarScale.MIN + f * (OverlayTopBarScale.MAX - OverlayTopBarScale.MIN)))
            }
            RefreshStep("+", v < OverlayTopBarScale.MAX - 0.001f) { onChange(OverlayTopBarScale.clamp(v + OverlayTopBarScale.STEP)) }
        }
        Row(Modifier.fillMaxWidth().padding(start = 50.dp, end = 50.dp, top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Smaller", style = mono(12f, 500, CcMutedRefresh))
            Text("Default (max)", style = mono(12f, 500, CcMutedRefresh))
        }
    }
}

@Composable
private fun RefreshStep(label: String, enabled: Boolean, onTap: () -> Unit) {
    Box(
        Modifier.size(34.dp).border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape).then(if (enabled) Modifier.ccClick { onTap() } else Modifier),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = riftTitle(24f, 400, if (enabled) CcInkRefresh else CcMutedRefresh)) }
}

@Composable
private fun RefreshPopSlider(label: String, value: Float, accent: Color, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).ccClick(5.dp) {}.focusable()
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionLeft -> { onChange((value - 0.05f).coerceIn(0f, 1f)); true }
                Key.DirectionRight -> { onChange((value + 0.05f).coerceIn(0f, 1f)); true }
                else -> false
            }
        }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = sans(17f, 600, CcInkRefresh))
            Text("${(value * 100).roundToInt()}%", style = riftTitle(23f, 500, accent))
        }
        RefreshPopSliderTrack(value, accent, onChange)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RefreshPopSliderTrackFill(value: Float, accent: Color, onChange: (Float) -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    val shown by animateFloatAsState(value.coerceIn(0f, 1f), tween(ccMotionMs(180), easing = CcEase), label = "popSlider")
    Box(
        Modifier.weight(1f).height(30.dp)
            .onSizeChanged { w = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / w).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectDragGestures { ch, _ -> onChange((ch.position.x / w).coerceIn(0f, 1f)) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.13f))) {
            Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(accent))
        }
        Box(Modifier.offset { IntOffset(((w - 14.dp.toPx()) * shown).roundToInt(), 0) }.size(14.dp).background(CcInkRefresh, CircleShape))
    }
}

@Composable
private fun RefreshPopSliderTrack(value: Float, accent: Color, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        RefreshPopSliderTrackFill(value, accent, onChange)
    }
}

@Composable
internal fun Modifier.refreshEnter(index: Int): Modifier {
    val reduce = LocalCcReduceMotion.current
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            delay(100L + minOf(index, 10) * 32L)
            p.animateTo(1f, tween(360, easing = CcEase))
        }
    }
    return this.graphicsLayer {
        alpha = p.value
        translationX = 22.dp.toPx() * (1f - p.value)
    }
}
