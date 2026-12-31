package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


private val FAN_CYCLE = listOf(0, 1, 4, 5)
private val FAN_CYCLE_HIGH = listOf(4, 5)
private val CLUSTER_CYCLE = listOf(0, 1, 2, 3)

/**
 * Compact two-page Control Center for the physical bottom screen of a dual-screen
 * device (and the simulated bottom view). The regular [ControlCenterPanel] stays
 * on the top screen and on single-screen devices.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun CompactBottomControlCenter(
    ui: CcUi,
    actions: CcActions,
    page: Int,
    onPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = ui.accent
    val menuOpen by CcPanelState.overlayMenuOpenFlow.collectAsState()
    val gamerCardOpen by CcPanelState.ccGamerCardOpenFlow.collectAsState()
    val menuAllowed = ui.view == CcView.OPEN && !ui.wifiDetail && !ui.stickDetail && !gamerCardOpen
    val showMenu = menuOpen && menuAllowed
    var menuAnchor by remember { mutableStateOf<Rect?>(null) }
    var panelRoot by remember { mutableStateOf(Offset.Zero) }
    var fanBumped by remember { mutableStateOf(false) }
    var swipeAcc by remember { mutableFloatStateOf(0f) }
    val rootFocus = remember { FocusRequester() }

    LaunchedEffect(ui.overlayOptionsOpen) { if (ui.overlayOptionsOpen) CcPanelState.overlayMenuOpen = true }
    LaunchedEffect(menuAllowed) { if (!menuAllowed) CcPanelState.overlayMenuOpen = false }
    DisposableEffect(Unit) { onDispose { CcPanelState.overlayMenuOpen = false } }
    LaunchedEffect(ui.perf, ui.fan) {
        if (ui.perf != PERF_HIGH) fanBumped = false
    }
    LaunchedEffect(Unit) { runCatching { rootFocus.requestFocus() } }

    fun go(to: Int) { onPage(to.coerceIn(0, 1)) }

    CompositionLocalProvider(
        LocalCcAccent provides accent,
        LocalCcShowStatusPill provides false,
        LocalCcRefresh provides true,
        LocalCcOverlayMenuAnchor provides { r: Rect -> menuAnchor = r.translate(-panelRoot) },
    ) {
        Box(
            modifier
                .fillMaxSize()
                .onGloballyPositioned { panelRoot = it.positionInRoot() }
                .drawBehind { drawCompactGlass(accent, if (ui.solidTiles) 0.97f else (ui.launcherTileOpacity ?: ui.config.glass).coerceIn(0.2f, 1f)) }
                .focusRequester(rootFocus)
                .focusProperties { enter = { if (showMenu) FocusRequester.Cancel else FocusRequester.Default } }
                .focusGroup()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonL1 -> { if (!showMenu && !gamerCardOpen) go(page - 1); true }
                        Key.ButtonR1 -> { if (!showMenu && !gamerCardOpen) go(page + 1); true }
                        else -> false
                    }
                }
                .focusable()
                .pointerInput(page, showMenu, gamerCardOpen) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeAcc = 0f },
                        onHorizontalDrag = { _, dx -> swipeAcc += dx },
                        onDragEnd = {
                            if (!showMenu && !gamerCardOpen) {
                                if (swipeAcc <= -80f) go(page + 1)
                                else if (swipeAcc >= 80f) go(page - 1)
                            }
                            swipeAcc = 0f
                        },
                    )
                },
        ) {
            androidx.compose.animation.Crossfade(
                targetState = gamerCardOpen,
                animationSpec = androidx.compose.animation.core.tween(180),
                label = "compactCcGamerCard",
            ) { cardOpen ->
                if (cardOpen) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    ) {
                        OverlayRuntime.host().GamerCardPanel(accent) { CcPanelState.ccGamerCardOpen = false }
                    }
                } else Column(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                ) {
                    CompactHeader(ui, actions, page, onPage)
                    Spacer(Modifier.height(14.dp))
                    OverlayRuntime.host().GamerCardStrip(accent, Modifier.padding(bottom = 8.dp), compact = true)
                    CompactMeters(ui, compact = page == 1)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (page == 0) {
                            CompactPageMain(ui, actions, fanBumped) { fanBumped = it }
                        } else {
                            CompactPageMore(ui, actions)
                        }
                    }
                    ui.message?.let {
                        Text(it, style = sans(12f, 700, Cc.Warn), modifier = Modifier.padding(top = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CompactFooter(actions, page)
                }
            }
            if (showMenu) OverlayOptionsDropdown(ui, actions, menuAnchor)
        }
    }
}

@Composable
private fun CompactHeader(ui: CcUi, a: CcActions, page: Int, onPage: (Int) -> Unit) {
    val accent = ui.accent
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Control Center",
            style = riftTitle(36f, 700, Cc.Ink).copy(letterSpacing = (-0.6f).sp),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PageTab("Main", page == 0, accent) { onPage(0) }
            PageTab("More", page == 1, accent) { onPage(1) }
        }
        Spacer(Modifier.width(10.dp))
        OverlayRuntime.host().StatusBar(accent, Modifier)
        Spacer(Modifier.width(10.dp))
        if (!ui.config.hidden(CcSection.OVERLAY_TOGGLE)) {
            OverlayAbbrevToggle(ui.config.overlayOn, accent, edit = false) { a.tile(TileId.FPS) }
        }
        OverlayOptionsMenuButton(accent)
    }
}

@Composable
private fun PageTab(label: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (on) accent else Cc.Card2, Pill)
            .border(1.dp, if (on) accent else Cc.Line, Pill)
            .ccClick { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = mono(13f, 700, if (on) Color.White else Cc.Muted, 0.06f))
    }
}

@Composable
private fun CompactMeters(ui: CcUi, compact: Boolean) {
    val s = ui.stats
    val fpsSub = when (s.fpsSource) {
        FpsSource.GAME_FRAMES -> "game"
        FpsSource.LAUNCHER_UI -> "launcher UI"
        null -> "panel"
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactMeter("FPS", s.fps?.toString() ?: "–", fpsSub, fpsRingColor(s.fps), compact, Modifier.weight(1f))
        CompactMeter("CPU", s.cpuTemp?.let { "$it°C" } ?: "–", s.cpuLoad?.let { "$it% load" } ?: "–", tempColor(s.cpuTemp), compact, Modifier.weight(1f))
        CompactMeter("GPU", s.gpuTemp?.let { "$it°C" } ?: "–", s.gpuLoad?.let { "$it% load" } ?: "–", tempColor(s.gpuTemp), compact, Modifier.weight(1f))
        CompactMeter("RAM", "%.1f GB".format(s.ramUsedGb), "of %.0f GB".format(s.ramTotalGb), ramColor(s), compact, Modifier.weight(1f))
    }
}

@Composable
private fun CompactMeter(label: String, value: String, sub: String, ring: Color, compact: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(if (compact) 16.dp else 18.dp)
    if (compact) {
        Row(
            modifier
                .height(72.dp)
                .background(Cc.Card2.copy(alpha = 0.55f), shape)
                .border(2.dp, ring, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .focusable(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), style = mono(12f, 700, Cc.Muted, 0.1f))
                Text(sub, style = mono(12f, 600, Cc.Muted), maxLines = 1)
            }
            Text(value, style = riftTitle(28f, 800, Cc.Ink, 1f), maxLines = 1)
        }
    } else {
        Column(
            modifier
                .height(112.dp)
                .background(Cc.Card2.copy(alpha = 0.55f), shape)
                .border(2.dp, ring, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .focusable(),
        ) {
            Text(label.uppercase(), style = mono(12f, 700, Cc.Muted, 0.1f))
            Spacer(Modifier.weight(1f))
            Text(value, style = riftTitle(34f, 800, Cc.Ink, 1f), maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(sub, style = mono(12f, 600, Cc.Muted), maxLines = 1)
        }
    }
}

@Composable
private fun CompactPageMain(ui: CcUi, a: CcActions, fanBumped: Boolean, onFanBumped: (Boolean) -> Unit) {
    val accent = ui.accent
    val high = ui.perf == PERF_HIGH
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactBatteryStrip(ui.stats)
        CompactPerfCard(ui, a, fanBumped, onFanBumped)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CompactCycleCard(
                kicker = "ClusterTune",
                value = clusterValue(ui),
                hint = "Tap to cycle",
                icon = CcIcons.Bolt,
                dots = CLUSTER_CYCLE.size,
                selected = ui.cluster.mode,
                disabled = emptySet(),
                accent = accent,
                modifier = Modifier.weight(1f),
                enabled = ui.isAyn && ui.cluster.phase == ClusterPhase.READY,
            ) { cycleCluster(ui, a) }
            CompactCycleCard(
                kicker = "Fan",
                value = fanLabel(ui.fan),
                hint = if (high) "Tap to cycle Smart and Sport" else "Tap to cycle all four",
                icon = CcIcons.Fan,
                dots = FAN_CYCLE.size,
                selected = FAN_CYCLE.indexOf(ui.fan).takeIf { it >= 0 },
                disabled = if (high) setOf(0, 1) else emptySet(),
                accent = accent,
                modifier = Modifier.weight(1f),
                enabled = ui.fan != null || ui.isAyn,
            ) { cycleFan(ui, a) }
        }
        CompactRadio(ui, a)
        SliderRow(CcIcons.Sun, "Bright", ui.brightness, accent, labelWidth = 72) { a.brightness(it) }
        SliderRow(CcIcons.Vol, "Volume", ui.volume, accent, labelWidth = 72) { a.volume(it) }
        CompactActions(ui, a)
    }
}

@Composable
private fun CompactPageMore(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    val high = ui.perf == PERF_HIGH
    val scroll = rememberScrollState()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.weight(0.46f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ui.isAyn) CompactClusterFull(ui, a)
            CompactFanFull(ui, a, high)
            CompactPresets(ui, a)
            CompactActions(ui, a)
        }
        Column(Modifier.weight(0.54f).fillMaxHeight()) {
            Text("QUICK TOGGLES", style = mono(12f, 700, accent, 0.12f), modifier = Modifier.padding(bottom = 8.dp))
            Column(
                Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ui.tiles.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t ->
                            Box(Modifier.weight(1f)) {
                                val track: (Boolean) -> Unit = { f ->
                                    if (f) CcOpenFocus.tile = t.id else if (CcOpenFocus.tile == t.id) CcOpenFocus.tile = null
                                }
                                CompositionLocalProvider(LocalCcFocusHook provides track) {
                                    Tog(
                                        t, accent, edit = false, ssid = ui.wifiSsid,
                                        onLongClick = if (t.id == TileId.STICK) ({ a.openStickDetail() }) else null,
                                    ) { a.tile(t.id) }
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactBatteryStrip(s: CcStats) {
    Row(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .border(1.dp, Cc.Line, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BatteryCell("Battery", "${s.batteryPct}%", null, Alignment.Start)
        BatteryCell("Time left", s.batteryNote?.takeIf { it.isNotBlank() } ?: "n/a", "at this drain", Alignment.CenterHorizontally)
        BatteryCell("Session", "n/a", "not tracked here", Alignment.End)
    }
}

@Composable
private fun BatteryCell(label: String, value: String, note: String?, align: Alignment.Horizontal) {
    Column(horizontalAlignment = align) {
        Text(label.uppercase(), style = mono(11f, 700, Cc.Muted, 0.12f))
        Text(value, style = riftTitle(20f, 800, Cc.Ink, 1f))
        if (note != null) Text(note, style = sans(11f, 600, Cc.Faint))
    }
}

@Composable
private fun CompactPerfCard(ui: CcUi, a: CcActions, fanBumped: Boolean, onFanBumped: (Boolean) -> Unit) {
    val accent = ui.accent
    val trailing = when {
        ui.perfFailed -> "Didn't stick"
        fanBumped && ui.perf == PERF_HIGH -> "Fan bumped to Smart"
        else -> null
    }
    PrimeCard("Performance mode", "Governor and power budget", CcIcons.Bolt, accent, trailing) {
        SegLg(PERF_LABELS, ui.perf, ui.perfFailed, accent) { v ->
            if (v == PERF_HIGH && (ui.fan == 0 || ui.fan == 1)) onFanBumped(true)
            a.perf(v)
        }
    }
}

@Composable
private fun CompactCycleCard(
    kicker: String,
    value: String,
    hint: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    dots: Int,
    selected: Int?,
    disabled: Set<Int>,
    accent: Color,
    modifier: Modifier,
    enabled: Boolean,
    onCycle: () -> Unit,
) {
    Row(
        modifier
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
            .then(if (enabled) Modifier.ccClick(18.dp) { onCycle() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(36.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            CcIcon(icon, accent, 18.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(kicker.uppercase(), style = mono(11f, 700, accent, 0.12f))
            Text(value, style = riftTitle(22f, 800, Cc.Ink, 1.05f), maxLines = 1)
            Text(hint, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(dots) { i ->
                val on = selected == i
                val off = i in disabled
                Box(
                    Modifier.size(10.dp).then(
                        if (off) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        else Modifier.background(if (on) accent else Color.White.copy(alpha = 0.18f), CircleShape)
                    )
                )
            }
        }
        Box(
            Modifier.size(38.dp).background(accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { CcIcon(CcIcons.Refresh, Color.White, 20.dp) }
    }
}

@Composable
private fun CompactRadio(ui: CcUi, a: CcActions) {
    RadioRow(ui, a)
}

@Composable
private fun CompactClusterFull(ui: CcUi, a: CcActions) {
    val c = ui.cluster
    val note = when (c.phase) {
        ClusterPhase.READY -> c.mode?.let { CLUSTER_NOTES.getOrNull(it) } ?: "Custom limits"
        ClusterPhase.CHECKING -> "Checking"
        ClusterPhase.NOT_INSTALLED -> "Device not supported"
        ClusterPhase.PENDING -> "Waiting for approval"
        ClusterPhase.DENIED -> "Access denied"
        ClusterPhase.UNAVAILABLE -> "Unavailable"
    }
    PrimeCard("ClusterTune", "Per-cluster caps", CcIcons.Bolt, ui.accent, if (c.failed) "Didn't stick" else note) {
        when (c.phase) {
            ClusterPhase.READY -> {
                SegLg(CLUSTER_LABELS, c.mode, c.failed, ui.accent) { a.clusterMode(it) }
                ClusterLink("Open ClusterTune", ui.accent) { a.openClusterTune() }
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

@Composable
private fun CompactFanFull(ui: CcUi, a: CcActions, high: Boolean) {
    Column {
        Text("FAN", style = mono(12f, 700, ui.accent, 0.12f), modifier = Modifier.padding(bottom = 6.dp))
        SegLg(
            FAN_LABELS,
            ui.fan,
            ui.fanFailed,
            ui.accent,
            disabledValues = if (high) HIGH_PERF_DISABLED_FANS else emptySet(),
        ) { a.fan(it) }
        ClusterLink("Custom curve", ui.accent) { a.openCurve() }
    }
}

@Composable
private fun CompactPresets(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Preset.entries.forEach { p ->
            val on = ui.config.preset == p
            Row(
                Modifier
                    .background(if (on) accent else Cc.Card2.copy(alpha = 0.7f), Pill)
                    .border(1.dp, if (on) accent else Cc.Line, Pill)
                    .ccClick { a.preset(p) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.mini.uppercase(), style = mono(10f, 600, (if (on) Color.White else Cc.Ink).copy(alpha = 0.85f), 0.1f))
                Spacer(Modifier.width(5.dp))
                Text(p.label, style = sans(13f, 800, if (on) Color.White else Cc.Ink), maxLines = 1)
            }
        }
    }
}

@Composable
private fun CompactActions(ui: CcUi, a: CcActions) {
    val accent = ui.accent
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1.3f).height(46.dp)
                .background(accent, Pill)
                .ccClick { a.clearRam() },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Ram, Color.White, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text("Clear RAM · %.1f GB".format(ui.stats.ramUsedGb), style = riftTitle(16f, 800, Color.White), maxLines = 1)
        }
        Row(
            Modifier.weight(1f).height(46.dp)
                .background(Cc.Card2, Pill).border(1.dp, Cc.Line, Pill)
                .ccClick { a.screenshot() },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Cam, Cc.Ink, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text("Screenshot", style = riftTitle(16f, 800, Cc.Ink), maxLines = 1)
        }
    }
}

@Composable
private fun CompactFooter(a: CcActions, page: Int) {
    val type = LocalCcControllerType.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FooterHint("A", Cc.Ok, "Select") {}
        FooterHint("B", Cc.Bad, "Close") { a.close() }
        FooterHint("Y", Cc.Warn, "Edit tiles") { a.enterEdit() }
        Spacer(Modifier.weight(1f))
        Text(controllerKeyName("L1", type), style = mono(12f, 700, Cc.Ink), modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp))
        PageDot(page == 0, LocalCcAccent.current)
        PageDot(page == 1, LocalCcAccent.current)
        Text(controllerKeyName("R1", type), style = mono(12f, 700, Cc.Ink), modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp))
        Text("Page ${page + 1} of 2 · swipe or L1 / R1", style = mono(12f, 600, Cc.Muted))
    }
}

@Composable
private fun FooterHint(letter: String, color: Color, label: String, onClick: () -> Unit) {
    Row(Modifier.ccClick { onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Glyph(letter, color)
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), style = mono(11f, 600, Cc.Muted, 0.08f))
    }
}

@Composable
private fun PageDot(on: Boolean, accent: Color) {
    Box(
        Modifier
            .height(10.dp)
            .width(if (on) 26.dp else 10.dp)
            .background(if (on) accent else Color.White.copy(alpha = 0.18f), Pill)
    )
}

private fun clusterValue(ui: CcUi): String = when (ui.cluster.phase) {
    ClusterPhase.READY -> CLUSTER_LABELS.firstOrNull { it.first == ui.cluster.mode }?.second ?: "Custom"
    ClusterPhase.CHECKING -> "Checking"
    ClusterPhase.NOT_INSTALLED -> "Not installed"
    ClusterPhase.PENDING -> "Approval"
    ClusterPhase.DENIED -> "Denied"
    ClusterPhase.UNAVAILABLE -> "Unavailable"
}

private fun cycleCluster(ui: CcUi, a: CcActions) {
    if (ui.cluster.phase != ClusterPhase.READY) {
        if (ui.cluster.phase == ClusterPhase.NOT_INSTALLED) a.getClusterTune() else a.openClusterTune()
        return
    }
    val cur = ui.cluster.mode
    val next = if (cur == null) 0 else CLUSTER_CYCLE[(CLUSTER_CYCLE.indexOf(cur).coerceAtLeast(0) + 1) % CLUSTER_CYCLE.size]
    a.clusterMode(next)
}

private fun cycleFan(ui: CcUi, a: CcActions) {
    val order = if (ui.perf == PERF_HIGH) FAN_CYCLE_HIGH else FAN_CYCLE
    val cur = ui.fan
    val idx = order.indexOf(cur)
    val next = if (idx < 0) order.first() else order[(idx + 1) % order.size]
    a.fan(next)
}

private fun tempColor(t: Int?) = when {
    t == null -> Cc.Muted
    t >= 80 -> Cc.Bad
    t >= 70 -> Cc.Warn
    else -> Cc.Ok
}

private fun ramColor(s: CcStats) = when {
    s.ramUsedGb >= 10f -> Cc.Bad
    s.ramUsedGb >= 6f -> Cc.Warn
    else -> Cc.Ok
}

private fun fpsRingColor(fps: Int?) = when {
    fps == null -> Cc.Muted
    fps >= 50 -> Cc.Ok
    fps >= 30 -> Cc.Warn
    else -> Cc.Bad
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCompactGlass(accent: Color, glass: Float) {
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
    ellipse(w, h, 0.8f * w, 0.4f * h, accent.copy(alpha = 0.10f), 0.50f)
    ellipse(0f, 0f, 1.2f * w, 0.6f * h, accent.copy(alpha = 0.22f), 0.55f)
}

/** Hosts the compact panel, or the regular panel for edit / curve / detail views. */
@Composable
fun DualBottomControlCenterHost(ui: CcUi, actions: CcActions, controller: ControlCenterController) {
    var page by remember { mutableIntStateOf(0) }
    val compact = ui.view == CcView.OPEN && !ui.wifiDetail && !ui.stickDetail
    DisposableEffect(compact, page) {
        OverlayDualBus.compactControlPage = if (compact) { step -> page = (page + step).coerceIn(0, 1) } else null
        OverlayDualBus.compactControlActive = compact
        onDispose {
            OverlayDualBus.compactControlPage = null
            OverlayDualBus.compactControlActive = false
        }
    }
    if (compact) {
        CompactBottomControlCenter(ui, actions, page, { page = it }, Modifier.fillMaxSize())
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ControlCenterPanel(ui, actions, Modifier, drawHandle = false, showStatusPill = false)
        }
    }
}

/** Controller keys for the embedded bottom Control Center. */
fun handleBottomControlCenterKey(controller: ControlCenterController, event: android.view.KeyEvent): Boolean {
    val ui = controller.ui
    if (CcPanelState.ccGamerCardOpen) {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_B || event.keyCode == android.view.KeyEvent.KEYCODE_BACK || event.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) CcPanelState.ccGamerCardOpen = false
            return true
        }
    }
    if (ui.view == CcView.EDIT && controller.handleEditKey(event)) return true
    val down = event.action == android.view.KeyEvent.ACTION_DOWN
    when (event.keyCode) {
        android.view.KeyEvent.KEYCODE_BUTTON_L1 -> {
            if (down && event.repeatCount == 0) OverlayDualBus.compactControlPage?.invoke(-1)
            return OverlayDualBus.compactControlActive
        }
        android.view.KeyEvent.KEYCODE_BUTTON_R1 -> {
            if (down && event.repeatCount == 0) OverlayDualBus.compactControlPage?.invoke(1)
            return OverlayDualBus.compactControlActive
        }
        android.view.KeyEvent.KEYCODE_BUTTON_B, android.view.KeyEvent.KEYCODE_BACK, android.view.KeyEvent.KEYCODE_ESCAPE -> {
            if (down && event.repeatCount == 0) when (ui.view) {
                CcView.OPEN -> if (CcPanelState.overlayMenuOpen) CcPanelState.overlayMenuOpen = false
                else if (ui.stickDetail) controller.closeStickDetail()
                else if (ui.wifiDetail) controller.closeWifiDetail()
                else controller.close()
                CcView.EDIT -> controller.cancelEdit()
                CcView.CURVE -> controller.backFromCurve()
            }
            return true
        }
        android.view.KeyEvent.KEYCODE_BUTTON_Y -> {
            if (down && event.repeatCount == 0 && ui.view == CcView.OPEN) controller.enterEdit()
            return ui.view == CcView.OPEN || ui.view == CcView.EDIT
        }
        android.view.KeyEvent.KEYCODE_BUTTON_X -> {
            if (down && event.repeatCount == 0) when (ui.view) {
                CcView.CURVE -> controller.curveReset()
                CcView.EDIT -> controller.focusedTile?.let { controller.removeTile(it) }
                    ?: controller.focusedSection?.let { controller.removeSection(it) }
                else -> {}
            }
            return ui.view != CcView.OPEN
        }
        android.view.KeyEvent.KEYCODE_BUTTON_START -> {
            if (down && ui.view == CcView.EDIT) controller.doneEdit()
            if (down && ui.view == CcView.CURVE) controller.curveSave()
            return ui.view != CcView.OPEN
        }
    }
    return false
}
