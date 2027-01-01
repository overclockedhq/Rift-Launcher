package com.overclocked.launcher.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.data.RadioDisplay
import com.overclocked.launcher.data.RadioPanelLogic
import com.overclocked.launcher.data.RadioRepeat
import com.overclocked.launcher.data.RadioTrack
import com.overclocked.launcher.data.RiftRadio
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Rift Radio dropdown panel — Sally's Dec 31, 2026 spec + prototype,
 * copied exactly: a 1320x988 sheet dropping from beneath the 64px
 * status bar under the equalizer icon, now-playing left, station
 * list right. All sizes are canvas px on the 1920x1080 mockup via
 * [canvasPx]/[canvasSp], so they land 1:1 on the Odin.
 *
 * This replaces the old RadioSheet presentation; the engine
 * (packs, downloads, pause semantics) is untouched. Music keeps
 * playing when the panel closes.
 */

// ---- Tokens (spec) ----
private val PanelBg = Color(0xFF121116)
private val PanelText = Color(0xFFF2F1F5)
private val PanelMuted = Color(0xFF8F8D99)
private val PanelLine = Color.White.copy(alpha = 0.08f)
private val PlayInk = Color(0xFF171115)
private val ScrimColor = Color(0xFF08070B).copy(alpha = 0.62f)

// ---- Easings (spec) ----
private val EaseDefault = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val EaseOpen = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val EaseClose = CubicBezierEasing(0.4f, 0f, 0.8f, 0.4f)

private enum class RadioTab { STATION, DOWNLOADED }

private sealed interface PanelFocus {
    data object Close : PanelFocus
    data object Progress : PanelFocus
    data object Prev : PanelFocus
    data object Play : PanelFocus
    data object Next : PanelFocus
    data object Shuffle : PanelFocus
    data object Repeat : PanelFocus
    data class Tab(val tab: RadioTab) : PanelFocus
    data class Row(val trackId: String) : PanelFocus
}

/**
 * Retained panel state (spec fix 2): scroll position and focused
 * track per tab survive tab switches, playback ticks, download
 * updates, and panel close/reopen. Lives outside composition so
 * closing the panel never resets it.
 */
private object RadioPanelRetained {
    var stationIndex = 0
    var stationOffset = 0
    var downloadedIndex = 0
    var downloadedOffset = 0
    var stationFocusId: String? = null
    var downloadedFocusId: String? = null
    var tab = RadioTab.STATION
}

/**
 * Host: always composed so the close slide and retained state
 * work. Chris Jan 1: status bar stays normal and the panel
 * opens flush right beneath it — clip/top at the real bar
 * bottom (WhisperHome.barHeight), no strip between. Sally's
 * 64px canvas assumed a shorter bar than Rift's 40dp one,
 * which left an empty strip above the panel.
 */
@Composable
fun RadioPanelHost() {
    val open by RiftRadio.sheetOpen.collectAsState()
    val reduced = LocalReduceEffects.current
    var composed by remember { mutableStateOf(false) }
    // Slide state starts hidden (-1) and is driven explicitly:
    // animateFloatAsState initialised at the target on first
    // composition, so the first open popped in fully-formed and
    // only the content entrance moved. Close keeps its exact
    // 240ms EaseClose; open is 360ms EaseOpen, no overshoot.
    val slideAnim = remember { Animatable(-1f) }
    LaunchedEffect(open) {
        if (open) {
            composed = true
            slideAnim.snapTo(-1f)
            slideAnim.animateTo(
                0f,
                tween(durationMillis = if (reduced) 0 else 360, easing = EaseOpen),
            )
        } else if (composed) {
            slideAnim.animateTo(
                -1f,
                tween(durationMillis = if (reduced) 0 else 240, easing = EaseClose),
            )
            composed = false
        }
    }
    if (!composed) return
    val slide = slideAnim.value
    // Scrim: 300ms in / 240ms out, below the status bar.
    val scrimAlpha by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduced) 0 else if (open) 300 else 240),
        label = "radioPanelScrim",
    )

    Box(Modifier.fillMaxSize().focusProperties { canFocus = false }) {
        // Scrim + clip region below the status bar.
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = WhisperHome.barHeight)
                .clipToBounds()
        ) {
            if (scrimAlpha > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .alpha(scrimAlpha)
                        .background(ScrimColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { RiftRadio.closeSheet() }
                )
            }
            // Panel: 1320 wide, x=568 (32 from right), top flush
            // under the status bar, 28px canvas bottom margin;
            // height fills between (body is weight-flexible).
            val panelHeightPx = with(LocalDensity.current) {
                (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp -
                    WhisperHome.barHeight - canvasPx(28f)).toPx()
            }
            val slideExtraPx = with(LocalDensity.current) { canvasPx(100f).toPx() }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = canvasPx(32f), bottom = canvasPx(28f))
                    .offset { IntOffset(0, (slide * (panelHeightPx + slideExtraPx)).roundToInt()) }
                    .width(canvasPx(1320f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(bottomStart = canvasPx(10f), bottomEnd = canvasPx(10f)))
                    .background(PanelBg)
            ) {
                RadioPanelContent(open = open)
            }
        }
    }
}

@Composable
private fun RadioPanelContent(open: Boolean) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val reduced = LocalReduceEffects.current
    val scope = rememberCoroutineScope()
    val state by RiftRadio.state.collectAsState()
    val shuffle by RiftRadio.shuffleFlow(context).collectAsState(initial = true)
    val repeat by RiftRadio.repeat.collectAsState()
    val detectedBpm by RiftRadio.detectedBpm.collectAsState()
    val ready = state as? RiftRadio.State.Ready
    val playing = ready?.playing == true
    val current = ready?.current

    var tab by remember { mutableStateOf(RadioPanelRetained.tab) }
    var focus by remember { mutableStateOf<PanelFocus>(PanelFocus.Play) }
    // Initial focus is Play/Pause every time the panel opens.
    LaunchedEffect(open) { if (open) focus = PanelFocus.Play }

    // Station list: deduped by stable track ID (spec fix 1).
    // Recomputed only when the engine state identity changes —
    // playback ticks never rebuild rows or reset scroll.
    val stationTracks = remember(state) { RadioPanelLogic.dedupe(RiftRadio.sourceTracks()) }
    val downloadedTracks = remember(state) {
        val ids = ready?.downloadedIds ?: emptySet()
        stationTracks.filter { it.id in ids }
    }
    val visibleTracks = if (tab == RadioTab.STATION) stationTracks else downloadedTracks

    // BPM detection for manifest-null tracks (spec fix 3).
    LaunchedEffect(visibleTracks) {
        visibleTracks.forEach { track ->
            if (track.id in (ready?.downloadedIds ?: emptySet())) RiftRadio.detectBpm(track)
        }
    }

    // Progress tick: 250ms poll, panel-local; never touches list state.
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(open, current?.id, playing) {
        while (open) {
            progress = RiftRadio.progress()
            delay(250)
        }
    }

    fun enterList() {
        if (visibleTracks.isEmpty()) return
        val retained = if (tab == RadioTab.STATION) {
            RadioPanelRetained.stationFocusId
        } else {
            RadioPanelRetained.downloadedFocusId
        }
        val target = visibleTracks.firstOrNull { it.id == retained }
            ?: visibleTracks.firstOrNull { it.id == current?.id }
            ?: visibleTracks.first()
        focus = PanelFocus.Row(target.id)
    }

    fun setTab(next: RadioTab) {
        if (tab == next) return
        tab = next
        RadioPanelRetained.tab = next
    }

    fun activate(target: PanelFocus) {
        when (target) {
            PanelFocus.Close -> RiftRadio.closeSheet()
            PanelFocus.Progress, PanelFocus.Play -> when (state) {
                is RiftRadio.State.Off -> scope.launch { RiftRadio.setEnabled(context, true) }
                is RiftRadio.State.Failed -> RiftRadio.retryDownload()
                else -> RiftRadio.togglePlayPause()
            }
            PanelFocus.Prev -> RiftRadio.previous()
            PanelFocus.Next -> RiftRadio.next()
            PanelFocus.Shuffle -> scope.launch { RiftRadio.setShuffle(context, !shuffle) }
            PanelFocus.Repeat -> RiftRadio.cycleRepeat()
            is PanelFocus.Tab -> setTab(target.tab)
            is PanelFocus.Row -> RiftRadio.playTrackById(target.trackId)
        }
    }

    // Controller map, exactly per spec.
    fun move(direction: Key) {
        val transports = listOf(PanelFocus.Prev, PanelFocus.Play, PanelFocus.Next)
        when (direction) {
            Key.DirectionLeft, Key.DirectionRight -> {
                val d = if (direction == Key.DirectionLeft) -1 else 1
                when (val f = focus) {
                    PanelFocus.Progress -> RiftRadio.seekBy(d * 5_000)
                    in transports -> {
                        val j = transports.indexOf(f) + d
                        if (j in transports.indices) focus = transports[j]
                        else if (d > 0) enterList()
                    }
                    PanelFocus.Shuffle -> if (d > 0) focus = PanelFocus.Repeat
                    PanelFocus.Repeat -> if (d < 0) focus = PanelFocus.Shuffle else enterList()
                    is PanelFocus.Tab -> when {
                        d > 0 && f.tab == RadioTab.STATION -> {
                            focus = PanelFocus.Tab(RadioTab.DOWNLOADED); setTab(RadioTab.DOWNLOADED)
                        }
                        d < 0 && f.tab == RadioTab.DOWNLOADED -> {
                            focus = PanelFocus.Tab(RadioTab.STATION); setTab(RadioTab.STATION)
                        }
                        d < 0 -> focus = PanelFocus.Play
                    }
                    is PanelFocus.Row -> if (d < 0) focus = PanelFocus.Play
                    else -> Unit
                }
            }
            Key.DirectionDown -> when (val f = focus) {
                PanelFocus.Close -> focus = PanelFocus.Tab(tab)
                PanelFocus.Progress -> focus = PanelFocus.Play
                in transports -> focus = if (f == PanelFocus.Next) PanelFocus.Repeat else PanelFocus.Shuffle
                PanelFocus.Shuffle, PanelFocus.Repeat -> enterList()
                is PanelFocus.Tab -> {
                    setTab(f.tab)
                    val list = if (f.tab == RadioTab.STATION) stationTracks else downloadedTracks
                    if (list.isNotEmpty()) focus = PanelFocus.Row(list.first().id)
                }
                is PanelFocus.Row -> {
                    val i = visibleTracks.indexOfFirst { it.id == f.trackId }
                    if (i >= 0 && i < visibleTracks.lastIndex) {
                        focus = PanelFocus.Row(visibleTracks[i + 1].id)
                    }
                }
                else -> Unit
            }
            Key.DirectionUp -> when (val f = focus) {
                PanelFocus.Progress -> focus = PanelFocus.Close
                in transports -> focus = PanelFocus.Progress
                PanelFocus.Shuffle -> focus = PanelFocus.Prev
                PanelFocus.Repeat -> focus = PanelFocus.Next
                is PanelFocus.Tab -> focus = PanelFocus.Close
                is PanelFocus.Row -> {
                    val i = visibleTracks.indexOfFirst { it.id == f.trackId }
                    if (i > 0) focus = PanelFocus.Row(visibleTracks[i - 1].id)
                    else focus = PanelFocus.Tab(tab)
                }
                else -> Unit
            }
            else -> Unit
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (!open || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown -> {
                        move(event.key); true
                    }
                    Key.ButtonA, Key.Enter, Key.NumPadEnter -> { activate(focus); true }
                    Key.ButtonB, Key.Escape, Key.Back -> { RiftRadio.closeSheet(); true }
                    else -> false
                }
            }
    ) {
        // Ambient accent glow (prototype .ambient), dimmer paused.
        val ambientAlpha by animateFloatAsState(
            targetValue = if (playing) 1f else 0.45f,
            animationSpec = tween(if (reduced) 0 else 320),
            label = "radioAmbient",
        )
        Box(
            Modifier
                .fillMaxSize()
                .alpha(ambientAlpha)
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.15f), Color.Transparent),
                        center = Offset(290f, 296f),
                        radius = 850f,
                    )
                )
        )

        Column(Modifier.fillMaxSize()) {
            // Header: 100px, 56 side padding, bottom hairline.
            Entrance(open, delayMs = 40, reduced = reduced) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(100f))
                        .padding(horizontal = canvasPx(56f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Rift Radio",
                        style = TextStyle(
                            fontFamily = RiftTitleFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = canvasSp(42f).sp,
                            letterSpacing = (-1.05f).sp,
                            color = PanelText,
                        ),
                    )
                    Spacer(Modifier.width(canvasPx(28f)))
                    Text(
                        when (state) {
                            is RiftRadio.State.Downloading ->
                                "DOWNLOADING ${(state as RiftRadio.State.Downloading).percent}%"
                            is RiftRadio.State.Failed -> "DOWNLOAD FAILED"
                            is RiftRadio.State.Off -> "OFF"
                            is RiftRadio.State.Ready -> if (playing) "NOW PLAYING" else "PAUSED"
                        },
                        style = monoStyle(13f, PanelMuted),
                        modifier = Modifier.padding(top = canvasPx(6f)),
                    )
                    Spacer(Modifier.weight(1f))
                    val closeFocused = focus == PanelFocus.Close
                    Row(
                        Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { focus = PanelFocus.Close; activate(PanelFocus.Close) }
                            .padding(vertical = canvasPx(12f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
                    ) {
                        Text(
                            "Close",
                            style = TextStyle(
                                fontFamily = RiftBodyFont,
                                fontSize = canvasSp(18f).sp,
                                color = if (closeFocused) PanelText else PanelMuted,
                            ),
                        )
                        Canvas(Modifier.size(canvasPx(26f))) {
                            val sw = size.width * 1.7f / 24f
                            drawLine(
                                if (closeFocused) PanelText else PanelMuted,
                                Offset(size.width * 6 / 24f, size.height * 6 / 24f),
                                Offset(size.width * 18 / 24f, size.height * 18 / 24f),
                                strokeWidth = sw,
                            )
                            drawLine(
                                if (closeFocused) PanelText else PanelMuted,
                                Offset(size.width * 18 / 24f, size.height * 6 / 24f),
                                Offset(size.width * 6 / 24f, size.height * 18 / 24f),
                                strokeWidth = sw,
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(PanelLine))
            }

            // Body: player left (x56 w536), station right (x648 w616).
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = canvasPx(56f), end = canvasPx(56f)),
            ) {
                Entrance(open, delayMs = 60, reduced = reduced) {
                    PlayerColumn(
                        track = current,
                        playing = playing,
                        progress = progress,
                        focus = focus,
                        shuffle = shuffle,
                        repeat = repeat,
                        bpm = current?.let { RadioPanelLogic.bpmFor(it, detectedBpm) },
                        trackIndex = stationTracks.indexOfFirst { it.id == current?.id },
                        trackCount = stationTracks.size,
                        onFocus = { focus = it },
                        onActivate = { activate(it) },
                    )
                }
                // Vertical hairline between columns.
                Box(
                    Modifier
                        .padding(top = canvasPx(28f), bottom = canvasPx(16f))
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(PanelLine)
                )
                Spacer(Modifier.width(canvasPx(55f)))
                Entrance(open, delayMs = 120, reduced = reduced) {
                    StationColumn(
                        tab = tab,
                        tracks = visibleTracks,
                        currentId = current?.id,
                        playing = playing,
                        downloadedIds = ready?.downloadedIds ?: emptySet(),
                        downloadingPercent = (state as? RiftRadio.State.Downloading)?.percent,
                        detectedBpm = detectedBpm,
                        focus = focus,
                        onFocus = { focus = it },
                        onTab = { setTab(it) },
                        onRow = { activate(PanelFocus.Row(it)) },
                    )
                }
            }

            // Footer: 68px, top hairline, controller hints.
            Entrance(open, delayMs = 180, reduced = reduced) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(PanelLine))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(68f))
                        .padding(horizontal = canvasPx(56f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(32f)),
                ) {
                    FooterHint("A", Color(0xFF88C99A), when (focus) {
                        PanelFocus.Play -> if (playing) "PAUSE" else "PLAY"
                        is PanelFocus.Row -> "PLAY TRACK"
                        else -> "SELECT"
                    })
                    FooterHint("B", accent, "CLOSE")
                    Text("D-PAD  MOVE", style = monoStyle(13f, PanelMuted))
                    Spacer(Modifier.weight(1f))
                    Text("MUSIC KEEPS PLAYING WHEN CLOSED", style = monoStyle(13f, PanelMuted))
                }
            }
        }
    }
}

/** Content entrance: 340ms rise of 12px with per-section delay. */
@Composable
private fun Entrance(open: Boolean, delayMs: Int, reduced: Boolean, content: @Composable () -> Unit) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            anim.snapTo(0f)
            if (!reduced) delay(delayMs.toLong())
            anim.animateTo(1f, tween(if (reduced) 0 else 340, easing = EaseDefault))
        }
    }
    val risePx = with(LocalDensity.current) { canvasPx(12f).toPx() }
    Column(
        Modifier
            .alpha(anim.value)
            .offset { IntOffset(0, ((1f - anim.value) * risePx).roundToInt()) }
    ) { content() }
}

@Composable
private fun monoStyle(sizePx: Float, color: Color): TextStyle = TextStyle(
    fontFamily = RiftMonoFont,
    fontWeight = FontWeight.Normal,
    fontSize = canvasSp(sizePx).sp,
    letterSpacing = (sizePx * 0.12f).sp,
    color = color,
)

@Composable
private fun FooterHint(button: String, color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(10f)),
    ) {
        Box(
            Modifier
                .size(canvasPx(27f))
                .clip(RoundedCornerShape(50))
                .background(Color.Transparent)
                .drawWithContent {
                    drawContent()
                    drawCircle(color.copy(alpha = 0.4f), style = Stroke(width = 1.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                button,
                style = TextStyle(
                    fontFamily = RiftMonoFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = canvasSp(13f).sp,
                    color = color,
                ),
            )
        }
        Text(label, style = monoStyle(13f, PanelMuted))
    }
}

@Composable
private fun PlayerColumn(
    track: RadioTrack?,
    playing: Boolean,
    progress: Pair<Int, Int>?,
    focus: PanelFocus,
    shuffle: Boolean,
    repeat: RadioRepeat,
    bpm: Int?,
    trackIndex: Int,
    trackCount: Int,
    onFocus: (PanelFocus) -> Unit,
    onActivate: (PanelFocus) -> Unit,
) {
    val accent = LocalAccentColor.current
    val reduced = LocalReduceEffects.current
    Column(
        Modifier
            .width(canvasPx(536f))
            .padding(top = canvasPx(28f), bottom = canvasPx(16f))
    ) {
        // Artwork 536x352, 6px corners, 48-bar EQ over lower gradient.
        // No manifest artwork exists, so the fallback cover renders
        // (prototype palettes/rings/RIFT RADIO word); track-change
        // crossfade 350ms.
        Box(
            Modifier
                .size(width = canvasPx(536f), height = canvasPx(352f))
                .clip(RoundedCornerShape(canvasPx(6f)))
                .background(Color(0xFF24191F))
        ) {
            Crossfade(
                targetState = track,
                animationSpec = tween(if (reduced) 0 else 350, easing = EaseDefault),
                label = "radioArtwork",
            ) { shown ->
                FallbackCover(
                    track = shown,
                    index = trackIndex,
                    count = trackCount,
                )
            }
            BigEqualizer(playing = playing, reduced = reduced)
        }

        // Meta: title 46 / artist accent 22 / mono BPM right.
        // Track-change text crossfade 290ms.
        Crossfade(
            targetState = track,
            animationSpec = tween(if (reduced) 0 else 290, easing = EaseDefault),
            label = "radioMeta",
            modifier = Modifier.fillMaxWidth().padding(top = canvasPx(25f), end = canvasPx(8f)),
        ) { shown ->
            Box(Modifier.fillMaxWidth().height(canvasPx(92f))) {
                Column {
                    Text(
                        shown?.let { RadioDisplay.title(it) } ?: "Rift Radio",
                        style = TextStyle(
                            fontFamily = RiftTitleFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = canvasSp(46f).sp,
                            letterSpacing = (-1.15f).sp,
                            color = PanelText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        shown?.let { RadioDisplay.artist(it) } ?: "Music by Rios",
                        style = TextStyle(
                            fontFamily = RiftBodyFont,
                            fontSize = canvasSp(22f).sp,
                            color = accent,
                        ),
                        modifier = Modifier.padding(top = canvasPx(8f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    if (bpm != null) "$bpm BPM" else "— BPM",
                    style = TextStyle(
                        fontFamily = RiftMonoFont,
                        fontSize = canvasSp(15f).sp,
                        color = PanelMuted,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .semantics {
                            contentDescription = if (bpm != null) "$bpm BPM" else "BPM unavailable"
                        },
                )
            }
        }

        // Progress: 4px line, elapsed/total mono.
        val fraction = if (progress != null && progress.second > 0) {
            (progress.first.toFloat() / progress.second).coerceIn(0f, 1f)
        } else {
            0f
        }
        val progressFocused = focus == PanelFocus.Progress
        val outlineStrokePx = with(LocalDensity.current) { canvasPx(2f).toPx() }
        var progressWidthPx by remember { mutableIntStateOf(0) }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = canvasPx(24f))
                .height(canvasPx(28f))
                .onSizeChanged { progressWidthPx = it.width }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        onFocus(PanelFocus.Progress)
                        if (progressWidthPx > 0) {
                            RiftRadio.seekToFraction(offset.x / progressWidthPx)
                        }
                    }
                }
                .semantics { contentDescription = "Playback position" },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(4f))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(accent)
                )
            }
            if (progressFocused) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(20f))
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                accent.copy(alpha = 0.45f),
                                style = Stroke(width = outlineStrokePx),
                            )
                        }
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = canvasPx(1f)),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                RadioPanelLogic.formatTime(progress?.first ?: 0),
                style = TextStyle(fontFamily = RiftMonoFont, fontSize = canvasSp(14f).sp, color = PanelMuted),
            )
            Text(
                RadioPanelLogic.formatTime(progress?.second ?: 0),
                style = TextStyle(fontFamily = RiftMonoFont, fontSize = canvasSp(14f).sp, color = PanelMuted),
            )
        }

        // Transport: Prev / Play-Pause (only filled primary) / Next.
        Row(
            Modifier.fillMaxWidth().padding(top = canvasPx(24f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkipButton("Prev", forward = false, focused = focus == PanelFocus.Prev) {
                onFocus(PanelFocus.Prev); onActivate(PanelFocus.Prev)
            }
            PlayButton(playing = playing, focused = focus == PanelFocus.Play, reduced = reduced) {
                onFocus(PanelFocus.Play); onActivate(PanelFocus.Play)
            }
            SkipButton("Next", forward = true, focused = focus == PanelFocus.Next) {
                onFocus(PanelFocus.Next); onActivate(PanelFocus.Next)
            }
        }

        // Toggles: Shuffle on/off, Repeat Off/All/One, 3px underline.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = canvasPx(24f))
                .height(1.dp)
                .background(PanelLine)
        )
        Row(
            Modifier.fillMaxWidth().padding(top = canvasPx(4f)),
            horizontalArrangement = Arrangement.spacedBy(canvasPx(42f)),
        ) {
            ToggleButton(
                label = "Shuffle",
                state = if (shuffle) "ON" else "OFF",
                on = shuffle,
                focused = focus == PanelFocus.Shuffle,
                reduced = reduced,
            ) { onFocus(PanelFocus.Shuffle); onActivate(PanelFocus.Shuffle) }
            ToggleButton(
                label = "Repeat",
                state = repeat.name,
                on = repeat != RadioRepeat.OFF,
                focused = focus == PanelFocus.Repeat,
                reduced = reduced,
            ) { onFocus(PanelFocus.Repeat); onActivate(PanelFocus.Repeat) }
        }
    }
}

@Composable
private fun SkipButton(label: String, forward: Boolean, focused: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    val underlinePx = with(LocalDensity.current) { canvasPx(3f).toPx() }
    Box(
        Modifier
            .size(width = canvasPx(110f), height = canvasPx(72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() }
            .drawWithContent {
                drawContent()
                if (focused) {
                    drawRect(
                        accent,
                        topLeft = Offset(0f, size.height - underlinePx),
                        size = androidx.compose.ui.geometry.Size(size.width, underlinePx),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(10f)),
        ) {
            if (!forward) SkipGlyph(forward = false)
            Text(
                label,
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontSize = canvasSp(19f).sp,
                    color = PanelText,
                ),
            )
            if (forward) SkipGlyph(forward = true)
        }
    }
}

@Composable
private fun SkipGlyph(forward: Boolean) {
    Canvas(Modifier.size(canvasPx(26f))) {
        val w = size.width
        val h = size.height
        fun x(v: Float) = if (forward) w * (24f - v) / 24f else w * v / 24f
        // Bar + triangle, prototype paths.
        drawRect(PanelText, Offset(x(5f).coerceAtMost(x(7.5f)), h * 5 / 24f),
            androidx.compose.ui.geometry.Size(w * 2.5f / 24f, h * 14 / 24f))
        val path = Path().apply {
            moveTo(x(19f), h * 5 / 24f)
            lineTo(x(19f), h * 19 / 24f)
            lineTo(x(8f), h * 12 / 24f)
            close()
        }
        drawPath(path, PanelText)
    }
}

@Composable
private fun PlayButton(playing: Boolean, focused: Boolean, reduced: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    var pressed by remember { mutableStateOf(false) }
    val focusStrokePx = with(LocalDensity.current) { canvasPx(2f).toPx() }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(if (reduced) 0 else 140, easing = EaseDefault),
        label = "radioPlayPress",
    )
    Box(
        Modifier
            .size(width = canvasPx(272f), height = canvasPx(76f))
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(accent)
            .drawWithContent {
                drawContent()
                if (focused) {
                    drawRect(
                        PanelText.copy(alpha = 0.9f),
                        style = Stroke(width = focusStrokePx),
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                pressed = true
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        LaunchedEffect(pressed) {
            if (pressed) { delay(140); pressed = false }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(14f)),
        ) {
            PlayPauseMorph(playing = playing, reduced = reduced)
            Text(
                if (playing) "Pause" else "Play",
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = canvasSp(23f).sp,
                    color = PlayInk,
                ),
            )
        }
    }
}

/** Play/pause icon morph, 220ms, prototype path interpolation. */
@Composable
private fun PlayPauseMorph(playing: Boolean, reduced: Boolean) {
    val t by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(if (reduced) 0 else 220, easing = EaseDefault),
        label = "radioPlayMorph",
    )
    Canvas(Modifier.size(canvasPx(28f))) {
        val play = listOf(
            floatArrayOf(7f, 4f, 13f, 7.8f, 13f, 16.2f, 7f, 20f),
            floatArrayOf(13f, 7.8f, 20f, 12f, 20f, 12f, 13f, 16.2f),
        )
        val pause = listOf(
            floatArrayOf(7f, 4f, 10.5f, 4f, 10.5f, 20f, 7f, 20f),
            floatArrayOf(14f, 4f, 17.5f, 4f, 17.5f, 20f, 14f, 20f),
        )
        for (k in 0..1) {
            val path = Path()
            for (i in 0..3) {
                val x = (play[k][i * 2] + (pause[k][i * 2] - play[k][i * 2]) * t) * size.width / 24f
                val y = (play[k][i * 2 + 1] + (pause[k][i * 2 + 1] - play[k][i * 2 + 1]) * t) * size.height / 24f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, PlayInk)
        }
    }
}

@Composable
private fun ToggleButton(
    label: String,
    state: String,
    on: Boolean,
    focused: Boolean,
    reduced: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val underline by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = tween(if (reduced) 0 else 240, easing = EaseDefault),
        label = "radioToggleUnderline",
    )
    Box(
        Modifier
            .width(IntrinsicSize.Max)
            .height(canvasPx(58f))
            .clip(RoundedCornerShape(canvasPx(3f)))
            .background(if (focused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() }
            .padding(horizontal = canvasPx(6f)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(10f)),
        ) {
            Text(
                label,
                style = TextStyle(
                    fontFamily = RiftBodyFont,
                    fontSize = canvasSp(19f).sp,
                    color = if (on || focused) PanelText else PanelMuted,
                ),
            )
            Text(
                state,
                style = TextStyle(
                    fontFamily = RiftMonoFont,
                    fontSize = canvasSp(13f).sp,
                    color = if (on) accent else PanelMuted,
                ),
            )
        }
        // 3px accent underline, scaleX from left, 240ms.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(underline)
                .height(canvasPx(3f))
                .background(accent)
        )
        if (focused && !on) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(canvasPx(3f))
                    .background(PanelText.copy(alpha = 0.65f))
            )
        }
    }
}

@Composable
private fun StationColumn(
    tab: RadioTab,
    tracks: List<RadioTrack>,
    currentId: String?,
    playing: Boolean,
    downloadedIds: Set<String>,
    downloadingPercent: Int?,
    detectedBpm: Map<String, Int>,
    focus: PanelFocus,
    onFocus: (PanelFocus) -> Unit,
    onTab: (RadioTab) -> Unit,
    onRow: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    val reduced = LocalReduceEffects.current
    Column(
        Modifier
            .width(canvasPx(616f))
            .padding(top = canvasPx(16f), bottom = canvasPx(16f))
    ) {
        // Tabs: Station / Downloaded, sliding 3px underline 260ms.
        var stationTabWidth by remember { mutableIntStateOf(0) }
        var downloadedTabWidth by remember { mutableIntStateOf(0) }
        val tabGapPx = with(LocalDensity.current) { canvasPx(34f).toPx() }
        val lineOffset by animateFloatAsState(
            targetValue = if (tab == RadioTab.STATION) 0f else stationTabWidth + tabGapPx,
            animationSpec = tween(if (reduced) 0 else 260, easing = EaseDefault),
            label = "radioTabLineOffset",
        )
        val lineWidth by animateFloatAsState(
            targetValue = (if (tab == RadioTab.STATION) stationTabWidth else downloadedTabWidth).toFloat(),
            animationSpec = tween(if (reduced) 0 else 260, easing = EaseDefault),
            label = "radioTabLineWidth",
        )
        Box(Modifier.fillMaxWidth().height(canvasPx(64f))) {
            Row(
                Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(canvasPx(34f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabLabel(
                    "Station", tab == RadioTab.STATION,
                    focus == PanelFocus.Tab(RadioTab.STATION), accent,
                    Modifier.onSizeChanged { stationTabWidth = it.width },
                ) { onFocus(PanelFocus.Tab(RadioTab.STATION)); onTab(RadioTab.STATION) }
                TabLabel(
                    "Downloaded", tab == RadioTab.DOWNLOADED,
                    focus == PanelFocus.Tab(RadioTab.DOWNLOADED), accent,
                    Modifier.onSizeChanged { downloadedTabWidth = it.width },
                ) { onFocus(PanelFocus.Tab(RadioTab.DOWNLOADED)); onTab(RadioTab.DOWNLOADED) }
            }
            Text(
                // "Downloaded" appears once, in the count/header area.
                if (tab == RadioTab.DOWNLOADED) {
                    "${tracks.size} TRACKS · DOWNLOADED"
                } else {
                    "${tracks.size} TRACKS"
                },
                style = monoStyle(13f, PanelMuted),
                modifier = Modifier.align(Alignment.CenterEnd),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(lineOffset.roundToInt(), 0) }
                    .width(with(LocalDensity.current) { lineWidth.toDp() })
                    .height(canvasPx(3f))
                    .background(accent)
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(PanelLine))

        // Column labels.
        Row(
            Modifier
                .fillMaxWidth()
                .height(canvasPx(49f))
                .padding(horizontal = canvasPx(18f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("TRACK", style = monoStyle(13f, PanelMuted))
            Text("TEMPO", style = monoStyle(13f, PanelMuted))
        }

        // List: retained scroll per tab (fix 2), fade masks (fix 4).
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = if (tab == RadioTab.STATION) {
                RadioPanelRetained.stationIndex
            } else {
                RadioPanelRetained.downloadedIndex
            },
            initialFirstVisibleItemScrollOffset = if (tab == RadioTab.STATION) {
                RadioPanelRetained.stationOffset
            } else {
                RadioPanelRetained.downloadedOffset
            },
        )
        // Save scroll continuously; ticks/updates never reset it.
        LaunchedEffect(listState, tab) {
            snapshotFlow {
                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            }.collect { (index, offset) ->
                if (tab == RadioTab.STATION) {
                    RadioPanelRetained.stationIndex = index
                    RadioPanelRetained.stationOffset = offset
                } else {
                    RadioPanelRetained.downloadedIndex = index
                    RadioPanelRetained.downloadedOffset = offset
                }
            }
        }
        // Tab-change list fade 240ms.
        val listAlpha = remember { Animatable(1f) }
        LaunchedEffect(tab) {
            if (!reduced) {
                listAlpha.snapTo(0f)
                listAlpha.animateTo(1f, tween(240, easing = EaseDefault))
            }
        }
        // Keep focused row clear of the fades (36 top / 54 bottom).
        val rowHeightPx = with(LocalDensity.current) { canvasPx(88f).toPx() }
        LaunchedEffect(focus, tracks) {
            val rowFocus = focus as? PanelFocus.Row ?: return@LaunchedEffect
            if (tab == RadioTab.STATION) {
                RadioPanelRetained.stationFocusId = rowFocus.trackId
            } else {
                RadioPanelRetained.downloadedFocusId = rowFocus.trackId
            }
            val index = tracks.indexOfFirst { it.id == rowFocus.trackId }
            if (index < 0) return@LaunchedEffect
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            val viewport = info.viewportSize.height
            val topFade = rowHeightPx * 36f / 88f
            val bottomFade = rowHeightPx * 54f / 88f
            val target = when {
                item == null -> index
                item.offset < topFade -> index
                item.offset + item.size > viewport - bottomFade -> index
                else -> null
            }
            if (target != null) {
                if (reduced) listState.scrollToItem(target)
                else listState.animateScrollToItem(target)
            }
        }

        val topFadePx = minOf(
            with(LocalDensity.current) { canvasPx(36f).toPx() },
            listState.firstVisibleItemScrollOffset +
                listState.firstVisibleItemIndex * rowHeightPx,
        )
        val bottomFadePx = with(LocalDensity.current) { canvasPx(54f).toPx() }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .alpha(listAlpha.value)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Alpha fade masks, not hard clipping (fix 4).
                    if (topFadePx > 0f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startY = 0f,
                                endY = topFadePx,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height - bottomFadePx,
                            endY = size.height,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            // Sliding focus highlight, 220ms.
            val focusedIndex = (focus as? PanelFocus.Row)?.let { row ->
                tracks.indexOfFirst { it.id == row.trackId }
            } ?: -1
            if (focusedIndex >= 0) {
                val highlightOffset by animateFloatAsState(
                    targetValue = focusedIndex * rowHeightPx -
                        (listState.firstVisibleItemIndex * rowHeightPx +
                            listState.firstVisibleItemScrollOffset),
                    animationSpec = tween(if (reduced) 0 else 220, easing = EaseDefault),
                    label = "radioRowFocus",
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(88f))
                        .offset { IntOffset(0, highlightOffset.roundToInt()) }
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.04f))
                            )
                        )
                ) {
                    Box(
                        Modifier
                            .width(canvasPx(3f))
                            .fillMaxHeight()
                            .background(accent)
                    )
                }
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(tracks, key = { _, track -> RadioPanelLogic.normalizedId(track) }) { index, track ->
                    StationRow(
                        track = track,
                        number = index + 1,
                        isCurrent = track.id == currentId,
                        playing = playing,
                        focused = focus == PanelFocus.Row(track.id),
                        downloaded = track.id in downloadedIds,
                        downloadingPercent = downloadingPercent,
                        bpm = RadioPanelLogic.bpmFor(track, detectedBpm),
                        reduced = reduced,
                        onClick = { onFocus(PanelFocus.Row(track.id)); onRow(track.id) },
                    )
                }
                // Bottom padding so the final row scrolls fully into view.
                item(key = "radio-list-bottom-pad") {
                    Spacer(Modifier.height(canvasPx(38f)))
                }
            }
        }
    }
}

@Composable
private fun TabLabel(
    label: String,
    active: Boolean,
    focused: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(canvasPx(3f)))
            .background(if (focused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() }
            .padding(horizontal = canvasPx(4f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = RiftTitleFont,
                fontWeight = FontWeight.Medium,
                fontSize = canvasSp(25f).sp,
                color = if (active) PanelText else PanelMuted,
            ),
        )
    }
}

@Composable
private fun StationRow(
    track: RadioTrack,
    number: Int,
    isCurrent: Boolean,
    playing: Boolean,
    focused: Boolean,
    downloaded: Boolean,
    downloadingPercent: Int?,
    bpm: Int?,
    reduced: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val shiftUnitPx = with(LocalDensity.current) { canvasPx(1f).toPx() }
    val titleShift by animateFloatAsState(
        targetValue = if (focused) 5f else 0f,
        animationSpec = tween(if (reduced) 0 else 220, easing = EaseDefault),
        label = "radioRowTitleShift",
    )
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(canvasPx(88f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClick() }
                .padding(horizontal = canvasPx(18f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(20f)),
        ) {
            Box(Modifier.width(canvasPx(34f)), contentAlignment = Alignment.CenterStart) {
                if (isCurrent) {
                    MiniEqualizer(playing = playing, reduced = reduced)
                } else {
                    Text(
                        number.toString().padStart(2, '0'),
                        style = TextStyle(
                            fontFamily = RiftMonoFont,
                            fontSize = canvasSp(15f).sp,
                            color = PanelMuted,
                        ),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    RadioDisplay.title(track),
                    style = TextStyle(
                        fontFamily = RiftBodyFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = canvasSp(22f).sp,
                        color = if (isCurrent) accent else PanelText,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset {
                        IntOffset(
                            (titleShift * shiftUnitPx).roundToInt(), 0
                        )
                    },
                )
                Text(
                    buildString {
                        append(RadioDisplay.artist(track))
                        when {
                            !downloaded && downloadingPercent != null ->
                                append(" · Downloading $downloadingPercent%")
                            !downloaded -> append(" · Not downloaded")
                        }
                    },
                    style = TextStyle(
                        fontFamily = RiftBodyFont,
                        fontSize = canvasSp(16f).sp,
                        color = PanelMuted,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = canvasPx(3f)),
                )
            }
            // Right-aligned mono BPM; unknown is a muted dash.
            Row(
                Modifier.width(canvasPx(112f)),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.Bottom,
            ) {
                if (bpm != null) {
                    Text(
                        bpm.toString(),
                        style = TextStyle(
                            fontFamily = RiftMonoFont,
                            fontSize = canvasSp(16f).sp,
                            color = accent,
                        ),
                        modifier = Modifier.semantics { contentDescription = "$bpm BPM" },
                    )
                    Text(
                        "BPM",
                        style = TextStyle(
                            fontFamily = RiftMonoFont,
                            fontSize = canvasSp(11f).sp,
                            color = PanelMuted,
                        ),
                        modifier = Modifier.padding(start = canvasPx(5f)),
                    )
                } else {
                    Text(
                        "—",
                        style = TextStyle(
                            fontFamily = RiftMonoFont,
                            fontSize = canvasSp(16f).sp,
                            color = PanelMuted,
                        ),
                        textAlign = TextAlign.End,
                        modifier = Modifier.semantics { contentDescription = "BPM unavailable" },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(PanelLine))
    }
}

/** 4-bar mini equalizer on the playing row. */
@Composable
private fun MiniEqualizer(playing: Boolean, reduced: Boolean) {
    val accent = LocalAccentColor.current
    val settle by animateFloatAsState(
        targetValue = if (playing) 1f else 0.25f,
        animationSpec = tween(if (reduced) 0 else 280, easing = EaseDefault),
        label = "radioMiniSettle",
    )
    val heights = listOf(0.55f, 0.95f, 0.4f, 0.75f)
    val transition = rememberInfiniteTransition(label = "radioMiniEq")
    val animated = heights.mapIndexed { i, h ->
        transition.animateFloat(
            initialValue = h * 0.35f,
            targetValue = h,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (380 + (i * 7 % 11) * 65),
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "radioMiniBar$i",
        )
    }
    val miniBarPx = with(LocalDensity.current) { canvasPx(4f).toPx() }
    val miniGapPx = with(LocalDensity.current) { canvasPx(3f).toPx() }
    Canvas(Modifier.size(width = canvasPx(26f), height = canvasPx(24f))) {
        val barW = miniBarPx
        val gap = miniGapPx
        heights.indices.forEach { i ->
            val fraction = (if (playing && !reduced) animated[i].value else heights[i]) * settle
            val barH = size.height * fraction
            drawRect(
                accent,
                topLeft = Offset(i * (barW + gap), size.height - barH),
                size = androidx.compose.ui.geometry.Size(barW, barH),
            )
        }
    }
}

/** 48-bar equalizer over the artwork lower gradient. */
@Composable
private fun BigEqualizer(playing: Boolean, reduced: Boolean) {
    val settle by animateFloatAsState(
        targetValue = if (playing) 1f else 0.18f,
        animationSpec = tween(if (reduced) 0 else 280, easing = EaseDefault),
        label = "radioBigSettle",
    )
    val settleAlpha by animateFloatAsState(
        targetValue = if (playing) 1f else 0.5f,
        animationSpec = tween(if (reduced) 0 else 280, easing = EaseDefault),
        label = "radioBigSettleAlpha",
    )
    val baseHeights = remember {
        List(48) { i -> 0.22f + 0.78f * abs(sin(i * 0.73 + 0.6) * cos(i * 0.21 + 0.2)).toFloat() }
    }
    val transition = rememberInfiniteTransition(label = "radioBigEq")
    val animated = baseHeights.mapIndexed { i, h ->
        transition.animateFloat(
            initialValue = h * 0.35f,
            targetValue = h,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    // Staggered 0.38-1.03s per bar (prototype formula).
                    durationMillis = 380 + (i * 7 % 11) * 65,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "radioBigBar$i",
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = canvasPx(28f), end = canvasPx(28f), bottom = canvasPx(25f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val bigGapPx = with(LocalDensity.current) { canvasPx(5f).toPx() }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(canvasPx(74f))
                .alpha(settleAlpha)
        ) {
            val gap = bigGapPx
            val barW = (size.width - gap * 47) / 48f
            baseHeights.indices.forEach { i ->
                val fraction = (if (playing && !reduced) animated[i].value else baseHeights[i]) * settle
                val barH = size.height * fraction
                drawRect(
                    Color(0xFFFFF4ED).copy(alpha = 0.86f),
                    topLeft = Offset(i * (barW + gap), size.height - barH),
                    size = androidx.compose.ui.geometry.Size(barW, barH),
                )
            }
        }
    }
}

/**
 * Fallback cover (prototype): palette by track order, rings,
 * RIFT RADIO word, label row, lower gradient. Used because the
 * radio manifests carry no track artwork.
 */
@Composable
private fun FallbackCover(track: RadioTrack?, index: Int, count: Int) {
    val palettes = listOf(
        listOf(Color(0xFF542C36), Color(0xFFB7544E), Color(0xFFE6A77D), Color(0xFF251C2B)),
        listOf(Color(0xFF252C46), Color(0xFF526B91), Color(0xFFC3B6A1), Color(0xFF171722)),
        listOf(Color(0xFF343B35), Color(0xFF8B7960), Color(0xFFD8B98E), Color(0xFF1C2523)),
        listOf(Color(0xFF3C2948), Color(0xFF885B83), Color(0xFFD39B9B), Color(0xFF211B2C)),
        listOf(Color(0xFF283E45), Color(0xFF477F80), Color(0xFFC6C9AD), Color(0xFF17262B)),
    )
    val order = if (index >= 0) index else 0
    val palette = palettes[order % palettes.size]
    Box(Modifier.fillMaxSize().background(palette[0])) {
        Canvas(Modifier.fillMaxSize()) {
            val sx = size.width / 536f
            val sy = size.height / 352f
            val cx = (382f - (order % 3) * 24f) * sx
            // Sun disc + half.
            drawCircle(palette[1], radius = 132f * sx, center = Offset(cx, 190f * sy))
            drawArc(
                palette[2].copy(alpha = 0.75f),
                startAngle = 180f, sweepAngle = 180f, useCenter = true,
                topLeft = Offset(cx - 132f * sx, (190f - 132f) * sy),
                size = androidx.compose.ui.geometry.Size(264f * sx, 264f * sy),
            )
            // Rings.
            for (i in 0 until 9) {
                drawCircle(
                    (if (i % 2 == 1) palette[2] else palette[0])
                        .copy(alpha = 0.18f + i * 0.035f),
                    radius = (70f + i * 19f) * sx,
                    center = Offset(cx, 207f * sy),
                    style = Stroke(width = 1f),
                )
            }
            // Lower wave field.
            val wave = Path().apply {
                moveTo(0f, 245f * sy)
                quadraticBezierTo(140f * sx, 205f * sy, 270f * sx, 260f * sy)
                quadraticBezierTo(400f * sx, 315f * sy, 536f * sx, 220f * sy)
                lineTo(536f * sx, 352f * sy)
                lineTo(0f, 352f * sy)
                close()
            }
            drawPath(wave, palette[0])
            for (i in 0 until 12) {
                val y = (245f + i * 9f) * sy
                val line = Path().apply {
                    moveTo(0f, y)
                    quadraticBezierTo(140f * sx, (205f + i * 8f) * sy, 270f * sx, (260f + i * 7f) * sy)
                    quadraticBezierTo(400f * sx, (313f + i * 7f) * sy, 536f * sx, (220f + i * 8f) * sy)
                }
                drawPath(line, palette[3].copy(alpha = 0.45f), style = Stroke(width = 1f))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = canvasPx(28f), end = canvasPx(28f), top = canvasPx(25f)),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("RIFT RADIO", style = monoStyle(13f, Color.White.copy(alpha = 0.9f)))
            Text(
                "${(order + 1).toString().padStart(2, '0')} / $count",
                style = monoStyle(13f, Color.White.copy(alpha = 0.9f)),
            )
        }
        Text(
            "RIFT\nRADIO",
            style = TextStyle(
                fontFamily = RiftTitleFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = canvasSp(88f).sp,
                lineHeight = canvasSp(72f).sp,
                letterSpacing = (-5.7f).sp,
                color = Color(0xFFF5E9DF),
            ),
            modifier = Modifier.padding(start = canvasPx(26f), top = canvasPx(72f)),
        )
        // Lower gradient under the equalizer.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(canvasPx(160f))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xFF0C0A0F).copy(alpha = 0.85f))
                    )
                )
        )
    }
}
