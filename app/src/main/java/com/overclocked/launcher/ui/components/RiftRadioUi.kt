package com.overclocked.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.RADIO_PACKS
import com.overclocked.launcher.data.RadioDisplay
import com.overclocked.launcher.data.RadioMyPackLogic
import com.overclocked.launcher.data.RadioPackDef
import com.overclocked.launcher.data.RadioSource
import com.overclocked.launcher.data.RadioStarsLogic
import com.overclocked.launcher.data.RadioText
import com.overclocked.launcher.data.RadioTrack
import com.overclocked.launcher.data.RiftRadio
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch

/**
 * Rift Radio UI (0.6.0 track): the status-pill segment (equalizer +
 * scrolling "Rift Radio · <Title> — <Artist>"), the radio sheet
 * (controls live here and in Settings — never in the pill), and
 * the Settings track row.
 *
 * The pill segment is display-only for D-pad purposes: the top bar
 * is never a focus stop, so the segment takes taps only and every
 * control is reachable from the sheet (opened from Settings →
 * Rift Radio → Open radio, or by tapping the segment).
 */

/** The radio segment that grows out of the status pill's left side. */
@Composable
fun RadioPillSegment() {
    val state by RiftRadio.state.collectAsState()
    val accent = LocalAccentColor.current
    AnimatedVisibility(
        visible = state !is RiftRadio.State.Off,
        enter = expandHorizontally(tween(350)) + fadeIn(tween(250)),
        exit = shrinkHorizontally(tween(300)) + fadeOut(tween(200)),
    ) {
        val ready = state as? RiftRadio.State.Ready
        Row(
            Modifier
                .focusProperties { canFocus = false }
                .pointerInput(Unit) { detectTapGestures(onTap = { RiftRadio.openSheet() }) }
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioEqualizer(playing = ready?.playing == true, color = accent)
            Spacer(Modifier.width(7.dp))
            RadioMarquee(
                text = RadioText.pillLine(state),
                style = sans(11.5f, 700, OverclockedColors.TextPrimary),
                scrolling = ready?.playing == true || state is RiftRadio.State.Downloading,
                modifier = Modifier.widthIn(max = 180.dp),
            )
            Spacer(Modifier.width(9.dp))
            Box(
                Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(GlassLine)
            )
            Spacer(Modifier.width(9.dp))
        }
    }
}

/** Four little bars that dance while the radio plays and sit flat when paused. */
@Composable
private fun RadioEqualizer(playing: Boolean, color: Color) {
    val transition = rememberInfiniteTransition(label = "radioEq")
    val phases = listOf(0f, 0.35f, 0.65f, 0.2f)
    val heights = phases.map { phase ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, delayMillis = (phase * 260).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "radioEqBar",
        )
    }
    Canvas(Modifier.size(width = 15.dp, height = 12.dp)) {
        val barWidth = size.width / 7f
        heights.forEachIndexed { index, animated ->
            val fraction = if (playing) animated.value else 0.3f
            val barHeight = (size.height * fraction).coerceAtLeast(2f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x = index * barWidth * 2f, y = size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/**
 * Slow single-line marquee. Text that fits sits still; longer text
 * scrolls left at a steady, readable pace with a gap between
 * repeats. [scrolling] false (paused) freezes the line.
 */
@Composable
private fun RadioMarquee(text: String, style: TextStyle, scrolling: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    var containerWidthPx by remember { mutableIntStateOf(0) }
    // Double-text fix (Dec 16): the measured width is in pixels
    // under the density at measure time. UI size scales
    // LocalDensity, so the measurement must be keyed on density —
    // a stale width from a larger scale reads as overflow at a
    // smaller one and the marquee draws its repeat copy inside
    // the clip ("Rift Radio · Paused" twice, offset).
    val textWidthPx = remember(text, style, density.density, density.fontScale) {
        measurer.measure(text, style, maxLines = 1).size.width
    }
    val gapPx = with(density) { 36.dp.roundToPx() }
    val cyclePx = textWidthPx + gapPx
    val overflows = textWidthPx > containerWidthPx && containerWidthPx > 0
    LaunchedEffect(overflows, textWidthPx, containerWidthPx, scrolling) {
        Log.d(
            "RiftPill",
            "marquee density=${density.density} fontScale=${density.fontScale} " +
                "textPx=$textWidthPx containerPx=$containerWidthPx overflows=$overflows scrolling=$scrolling"
        )
    }
    val transition = rememberInfiniteTransition(label = "radioMarquee")
    // ~26dp per second: slow enough to read while cruising.
    val durationMs = if (cyclePx > 0) (cyclePx / with(density) { 26.dp.toPx() } * 1000f).toInt().coerceAtLeast(4000) else 8000
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (overflows && scrolling) -cyclePx.toFloat() else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radioMarqueeOffset",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(2.dp))
            .onSizeChanged { containerWidthPx = it.width },
    ) {
        if (!overflows || !scrolling) {
            // Paused (or fitting) text is a single copy: the repeat
            // copy exists only to fill the gap while scrolling, and
            // drawing it frozen can show the line twice.
            Text(text, style = style, maxLines = 1, overflow = TextOverflow.Clip)
        } else {
            Row {
                Text(
                    text,
                    style = style,
                    maxLines = 1,
                    modifier = Modifier.offset(x = with(density) { offset.toDp() }),
                )
                Spacer(Modifier.width(with(density) { gapPx.toDp() }))
                Text(text, style = style, maxLines = 1)
            }
        }
    }
}

// ---- Radio sheet ----

/** Controls + station list. Opened by tapping the pill segment or from Settings. */
/** Equalizer glyph for the Radio settings tab's now-playing card. */
@Composable
fun RadioEqualizerGlyph(playing: Boolean, color: Color) {
    RadioEqualizer(playing = playing, color = color)
}

/** Marquee line for the Radio settings tab's now-playing card. */
@Composable
fun RadioMarqueeText(text: String, style: TextStyle, scrolling: Boolean, modifier: Modifier = Modifier) {
    RadioMarquee(text = text, style = style, scrolling = scrolling, modifier = modifier)
}

@Composable
fun RadioSheet() {
    val state by RiftRadio.state.collectAsState()
    val context = LocalContext.current
    val shuffle by RiftRadio.shuffleFlow(context).collectAsState(initial = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val ready = state as? RiftRadio.State.Ready
    val tracks = remember(state) { radioSheetTracks(state) }

    MenuSheet(
        onDismiss = { RiftRadio.closeSheet() },
        maxWidth = 760.dp,
        footerRight = "Music by Rios · Rift Radio",
        header = {
            Column {
                Text("Rift Radio", style = sans(20f, 800, MenuSheetColors.Text))
                Spacer(Modifier.height(3.dp))
                Text(
                    when (state) {
                        is RiftRadio.State.Downloading -> "Downloading the station…"
                        is RiftRadio.State.Failed -> "The download didn't finish — retry below."
                        is RiftRadio.State.Ready -> ready?.current?.let { RadioDisplay.line(it) } ?: "Pick a track to start."
                        is RiftRadio.State.Off -> "Turn Rift Radio on in Settings → Appearance."
                    },
                    style = sans(12.5f, 600, MenuSheetColors.Muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            when (state) {
                is RiftRadio.State.Downloading -> {
                    val downloading = state as RiftRadio.State.Downloading
                    Text(
                        "Downloading… ${downloading.percent}%",
                        style = sans(13f, 700, MenuSheetColors.Text),
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MenuSheetColors.Track)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(downloading.percent / 100f)
                                .height(6.dp)
                                .background(LocalAccentColor.current)
                        )
                    }
                }
                is RiftRadio.State.Failed -> {
                    SheetButton(
                        label = "Retry download",
                        icon = Icons.Filled.PlayArrow,
                        primary = true,
                        onClick = { RiftRadio.retryDownload() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                is RiftRadio.State.Ready -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetButton(
                            label = if (ready?.playing == true) "Pause" else "Play",
                            icon = Icons.Filled.PlayArrow,
                            primary = true,
                            onClick = { RiftRadio.togglePlayPause() },
                            modifier = Modifier.weight(1f),
                        )
                        SheetButton(
                            label = "Next",
                            icon = null,
                            onClick = { RiftRadio.next() },
                            modifier = Modifier.weight(1f),
                        )
                        SheetButton(
                            label = if (shuffle) "Shuffle: On" else "Shuffle: Off",
                            icon = null,
                            onClick = { scope.launch { RiftRadio.setShuffle(context, !shuffle) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("STATION", style = sans(11f, 800, MenuSheetColors.Faint))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tracks.forEach { track ->
                            val downloaded = ready?.downloadedIds?.contains(track.id) == true
                            MenuActionRow(
                                icon = if (ready?.current?.id == track.id) Icons.Filled.PlayArrow else Icons.Filled.List,
                                label = RadioDisplay.line(track),
                                sublabel = when {
                                    ready?.current?.id == track.id && ready?.playing == true -> "Playing now"
                                    ready?.current?.id == track.id -> "Paused"
                                    downloaded -> "Downloaded"
                                    else -> "Tap to download"
                                },
                                badge = track.bpm?.let { "$it BPM" },
                                selected = ready?.current?.id == track.id,
                                enabled = true,
                                onClick = { RiftRadio.playTrackById(track.id) },
                            )
                        }
                    }
                }
                is RiftRadio.State.Off -> {
                    SheetButton(
                        label = "Turn on Rift Radio",
                        icon = Icons.Filled.PlayArrow,
                        primary = true,
                        onClick = { scope.launch { RiftRadio.setEnabled(context, true) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Tracks for the sheet list: the current source pool, in manifest order. */
private fun radioSheetTracks(state: RiftRadio.State): List<RadioTrack> = RiftRadio.sourceTracks()

// ---- Settings track row ----

/**
 * One track in Settings → Rift Radio: tap to play, delete button
 * (two-tap confirm) frees both mixes. [deleteArmed] is owned by
 * the caller so only one row arms at a time.
 */
@Composable
fun RadioTrackSettingsRow(
    track: RadioTrack,
    downloaded: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    deleteArmed: Boolean,
    onPlay: () -> Unit,
    onDeleteTap: () -> Unit,
    index: Int = 0,
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) Color(0xFF221312) else Color.Transparent)
            .clickable(enabled = downloaded) { onPlay() }
            .focusOutline()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Number slot — the current track shows the animated
        // equalizer instead of its number (approved mockup).
        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
            if (isCurrent) {
                RadioEqualizer(playing = isPlaying, color = Color(0xFFFF5A4E))
            } else {
                Text(
                    if (index > 0) index.toString() else "·",
                    style = com.overclocked.launcher.controlcenter.mono(11f, 600, Color(0xFF6F6262)),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    RadioDisplay.title(track),
                    style = sans(13.5f, 600, if (isCurrent) Color.White else OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    " · ${RadioDisplay.artist(track)}",
                    style = sans(11.5f, 500, Color(0xFF948989)),
                    maxLines = 1,
                )
            }
            Text(
                when {
                    isCurrent && isPlaying -> "Playing now"
                    isCurrent -> "Paused"
                    downloaded -> "Downloaded · tap to play"
                    else -> "Not downloaded"
                },
                style = sans(11f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        // Suitability stars (tier 5 = calmest) — display only.
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            repeat(5) { i ->
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (i < track.tier) Color(0xFFE8B34B) else Color(0xFF3D3232),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (downloaded) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Downloaded",
                tint = Color(0xFF3FAE74),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (deleteArmed) Color(0xFFC93E35) else Color.Transparent, RoundedCornerShape(999.dp))
                    .clickable { onDeleteTap() }
                    .focusOutline()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (deleteArmed) {
                    Text("Tap again", style = sans(10.5f, 800, Color.White), maxLines = 1)
                } else {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete track",
                        tint = Color(0xFF6F6262),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

// ---- Packs (0.5.9; approved mockup rift-radio-packs-mockup-v2, copied to a T) ----

/** Mockup tokens (960×540 reference; accent maps to the app coral). */
private object RadioPackColors {
    val Card = Color(0xFF241418)
    val Border = Color(0xFF382127)
    val Green = Color(0xFF7DD87D)
    val Gold = Color(0xFFE8A15C)
    val StarOff = Color(0xFF5A4148)
    val Muted = Color(0xFFB9A5A1)
    val Dim = Color(0xFF9C8783)
    val Divider = Color(0xFF2C1A1F)
    val ChipBg = Color.White.copy(alpha = 0.07f)
    val BadgeSoonBg = Color.White.copy(alpha = 0.08f)
    val BadgeOnBg = Green.copy(alpha = 0.16f)
}

@Composable
private fun RadioSectionLabel(text: String) {
    Text(
        text,
        style = sans(10.5f, 800, LocalAccentColor.current),
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
    )
}

/** Screen 1 source chips: All packs / Pack 1 / Pack 2 / My Pack (single-select). */
@Composable
fun RadioSourceChips(selected: RadioSource, onSelect: (RadioSource) -> Unit) {
    val accent = LocalAccentColor.current
    Column {
        RadioSectionLabel("NOW PLAYING SOURCE")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RadioSource.entries.forEach { source ->
                val isSelected = source == selected
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) accent else RadioPackColors.ChipBg, RoundedCornerShape(999.dp))
                        .border(1.dp, if (isSelected) accent else RadioPackColors.Border, RoundedCornerShape(999.dp))
                        .clickable { onSelect(source) }
                        .focusOutline()
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                ) {
                    Text(
                        source.label,
                        style = sans(11.5f, if (isSelected) 700 else 600, if (isSelected) Color.White else OverclockedColors.TextPrimary),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 52dp gradient pack cover with its label (P1 / P2 / P3 / ★). */
@Composable
private fun RadioPackCover(label: String, packId: String) {
    val colors = when (packId) {
        "pack1" -> listOf(Color(0xFFE0655F), Color(0xFF8A3B46))
        "pack2" -> listOf(Color(0xFFE8A15C), Color(0xFFB85C38))
        "pack3" -> listOf(Color(0xFF5C7DE8), Color(0xFF3A4A8A))
        else -> listOf(Color(0xFF7DD87D), Color(0xFF3A7A4A))
    }
    Box(
        Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(colors), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = sans(17f, 900, Color.White), maxLines = 1)
    }
}

private enum class RadioBadgeKind { ON, NEW, SOON }

@Composable
private fun RadioBadge(text: String, kind: RadioBadgeKind) {
    val accent = LocalAccentColor.current
    val (bg, fg) = when (kind) {
        RadioBadgeKind.ON -> RadioPackColors.BadgeOnBg to RadioPackColors.Green
        RadioBadgeKind.NEW -> accent to Color.White
        RadioBadgeKind.SOON -> RadioPackColors.BadgeSoonBg to RadioPackColors.Muted
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text, style = sans(9.5f, 800, fg), maxLines = 1)
    }
}

@Composable
private fun RadioPackButton(label: String, primary: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (primary) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .focusOutline()
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(label, style = sans(12f, 700, if (primary) Color.White else OverclockedColors.TextPrimary), maxLines = 1)
    }
}

/**
 * One pack card (Screen 1): cover, name, tagline, state badge
 * and its action — Open when installed, Download (→
 * "Downloading…") when new, no button while coming soon.
 */
@Composable
fun RadioPackCard(
    pack: RadioPackDef,
    packState: RiftRadio.PackState,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RadioPackColors.Card, RoundedCornerShape(14.dp))
            .border(1.dp, RadioPackColors.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioPackCover(pack.coverLabel, pack.id)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(pack.name, style = sans(15f, 700, OverclockedColors.TextPrimary), maxLines = 1)
            Text(
                pack.tagline,
                style = sans(12f, 500, RadioPackColors.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        when {
            pack.comingSoon -> RadioBadge("COMING SOON", RadioBadgeKind.SOON)
            packState.status == RiftRadio.PackStatus.INSTALLED -> {
                RadioBadge("INSTALLED", RadioBadgeKind.ON)
                Spacer(Modifier.width(8.dp))
                RadioPackButton("Open", primary = false, onClick = onOpen)
            }
            packState.status == RiftRadio.PackStatus.DOWNLOADING -> {
                RadioBadge("NEW", RadioBadgeKind.NEW)
                Spacer(Modifier.width(8.dp))
                RadioPackButton("Downloading… ${packState.percent}%", primary = false, onClick = {})
            }
            packState.status == RiftRadio.PackStatus.FAILED -> {
                RadioBadge("NEW", RadioBadgeKind.NEW)
                Spacer(Modifier.width(8.dp))
                RadioPackButton("Retry", primary = true, onClick = onDownload)
            }
            else -> {
                RadioBadge("NEW", RadioBadgeKind.NEW)
                Spacer(Modifier.width(8.dp))
                RadioPackButton("Download", primary = true, onClick = onDownload)
            }
        }
    }
}

/** My Pack card (Screen 1): green border, YOURS badge, Build opens the builder. */
@Composable
fun RadioMyPackCard(trackCount: Int, useMyStars: Boolean, onBuild: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RadioPackColors.Card, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF3A5A3F), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioPackCover("★", "mypack")
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("My Pack", style = sans(15f, 700, OverclockedColors.TextPrimary), maxLines = 1)
            Text(
                "Your picks across every pack · $trackCount tracks · your stars ${if (useMyStars) "on" else "off"}",
                style = sans(12f, 500, RadioPackColors.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        RadioBadge("YOURS", RadioBadgeKind.ON)
        Spacer(Modifier.width(8.dp))
        RadioPackButton("Build", primary = true, onClick = onBuild)
    }
}

/** Rios's gold tier stars (display only). */
@Composable
private fun RadioRiosStars(tier: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(5) { i ->
            Text(
                if (i < tier) "★" else "☆",
                style = sans(11f, 700, RadioPackColors.Gold),
                maxLines = 1,
            )
        }
    }
}

/**
 * The user's green stars: tap a star to set it, tap it again
 * to clear. Dimmed (but still editable) while "Use my stars"
 * is off — the rotation ignores them until the switch returns.
 */
@Composable
fun RadioUserStars(rating: Int, dimmed: Boolean, onRate: (Int) -> Unit) {
    Row(
        Modifier
            .width(100.dp)
            .alpha(if (dimmed) 0.35f else 1f)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { i ->
            val star = i + 1
            Box(
                Modifier
                    .size(17.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onRate(RadioStarsLogic.ratingAfterTap(rating, star)) }
                    .focusOutline(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "★",
                    style = sans(15f, 700, if (star <= rating) RadioPackColors.Green else RadioPackColors.StarOff),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Circular +/✓ My Pack membership toggle (26dp, mockup). */
@Composable
private fun RadioAddToggle(inMyPack: Boolean, onToggle: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (inMyPack) accent else Color.Transparent, RoundedCornerShape(999.dp))
            .border(1.5.dp, accent, RoundedCornerShape(999.dp))
            .clickable { onToggle() }
            .focusOutline(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (inMyPack) "✓" else "+",
            style = sans(14f, 800, if (inMyPack) Color.White else accent),
            maxLines = 1,
        )
    }
}

/**
 * One track row in a pack detail / My Pack list (Screens 2–3):
 * number, title (tap plays), Rios's gold tier, the user's
 * green stars, and the +/✓ toggle. Y steps the rating on the
 * focused row ("◀ ▶ set your stars · Y: Rate" — the stars are
 * focus stops, so D-pad ◀ ▶ walks them).
 */
@Composable
fun RadioPackTrackRow(
    track: RadioTrack,
    index: Int,
    downloaded: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    rating: Int,
    useMyStars: Boolean,
    inMyPack: Boolean,
    showPackBadge: Boolean,
    deleteArmed: Boolean,
    onPlay: () -> Unit,
    onRate: (Int) -> Unit,
    onToggleMyPack: () -> Unit,
    onDeleteTap: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Y) {
                    onRate(RadioStarsLogic.ratingAfterStep(rating))
                    true
                } else {
                    false
                }
            }
            .padding(horizontal = 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(18.dp), contentAlignment = Alignment.CenterEnd) {
            if (isCurrent) {
                RadioEqualizer(playing = isPlaying, color = accent)
            } else {
                Text(index.toString(), style = sans(11.5f, 600, RadioPackColors.Dim), maxLines = 1)
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onPlay() }
                .focusOutline()
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Text(
                RadioDisplay.title(track),
                style = sans(13.5f, 600, if (isCurrent) Color.White else OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    isCurrent && isPlaying -> "Playing now"
                    isCurrent -> "Paused"
                    downloaded -> "Downloaded"
                    else -> "Tap to download"
                },
                style = sans(10.5f, 500, RadioPackColors.Dim),
                maxLines = 1,
            )
        }
        if (showPackBadge) {
            RadioBadge(
                RADIO_PACKS.firstOrNull { it.id == track.packId }?.name?.uppercase() ?: "",
                RadioBadgeKind.SOON,
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.width(100.dp)) { RadioRiosStars(track.tier) }
        RadioUserStars(rating = rating, dimmed = !useMyStars, onRate = onRate)
        Spacer(Modifier.width(4.dp))
        RadioAddToggle(inMyPack = inMyPack, onToggle = onToggleMyPack)
        if (downloaded) {
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (deleteArmed) Color(0xFFC93E35) else Color.Transparent, RoundedCornerShape(999.dp))
                    .clickable { onDeleteTap() }
                    .focusOutline()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (deleteArmed) {
                    Text("Tap again", style = sans(10.5f, 800, Color.White), maxLines = 1)
                } else {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete track",
                        tint = Color(0xFF6F6262),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioTrackColumnHeader(showPack: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(27.dp))
        Text("TRACK", style = sans(9f, 800, RadioPackColors.Dim), modifier = Modifier.weight(1f), maxLines = 1)
        if (showPack) {
            Text("PACK", style = sans(9f, 800, RadioPackColors.Dim), modifier = Modifier.width(74.dp), maxLines = 1)
        }
        Text("RIOS", style = sans(9f, 800, RadioPackColors.Dim), modifier = Modifier.width(100.dp), maxLines = 1)
        Text(
            if (showPack) "YOURS" else "YOUR STARS",
            style = sans(9f, 800, RadioPackColors.Dim),
            modifier = Modifier.width(100.dp),
            maxLines = 1,
        )
        Spacer(Modifier.width(30.dp))
    }
}

/** Screen 2: one pack's tracks with both star columns and the add toggles. */
@Composable
fun RadioPackDetail(
    pack: RadioPackDef,
    tracks: List<RadioTrack>,
    downloadedIds: Set<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    ratings: Map<String, Int>,
    useMyStars: Boolean,
    myPackIds: List<String>,
    deleteArmedTrackId: String?,
    onPlayPack: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onRate: (String, Int) -> Unit,
    onToggleMyPack: (String) -> Unit,
    onDeleteTap: (String) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioPackCover(pack.coverLabel, pack.id)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(pack.name, style = sans(15f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                Text(
                    "${tracks.size} tracks by Rios · tap + to add to My Pack · rate to tune your rotation",
                    style = sans(12f, 500, RadioPackColors.Muted),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            RadioPackButton("▶ Play pack", primary = true, onClick = onPlayPack)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(RadioPackColors.Card, RoundedCornerShape(14.dp))
                .border(1.dp, RadioPackColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            RadioTrackColumnHeader(showPack = false)
            tracks.forEachIndexed { i, track ->
                if (i > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(RadioPackColors.Divider))
                }
                RadioPackTrackRow(
                    track = track,
                    index = i + 1,
                    downloaded = track.id in downloadedIds,
                    isCurrent = currentTrackId == track.id,
                    isPlaying = isPlaying && currentTrackId == track.id,
                    rating = ratings[track.id] ?: 0,
                    useMyStars = useMyStars,
                    inMyPack = track.id in myPackIds,
                    showPackBadge = false,
                    deleteArmed = deleteArmedTrackId == track.id,
                    onPlay = { onPlayTrack(track.id) },
                    onRate = { stars -> onRate(track.id, stars) },
                    onToggleMyPack = { onToggleMyPack(track.id) },
                    onDeleteTap = { onDeleteTap(track.id) },
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            "Gold = Rios's tier (how often a track surfaces). Green = your stars — unrated tracks keep Rios's tier.",
            style = sans(11.5f, 500, RadioPackColors.Muted),
        )
    }
}

/** Screen 3: My Pack builder — count meter, both ratings side by side. */
@Composable
fun RadioMyPackBuilder(
    tracks: List<RadioTrack>,
    downloadedIds: Set<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    ratings: Map<String, Int>,
    useMyStars: Boolean,
    deleteArmedTrackId: String?,
    onPlayMyPack: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onRate: (String, Int) -> Unit,
    onToggleMyPack: (String) -> Unit,
    onDeleteTap: (String) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("My Pack", style = sans(15f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                Text(
                    "Plays only these tracks · your stars drive the rotation",
                    style = sans(12f, 500, RadioPackColors.Muted),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            RadioPackButton("▶ Play My Pack", primary = true, onClick = onPlayMyPack)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${tracks.size} of ${RadioMyPackLogic.MAX_TRACKS} tracks",
                style = sans(12.5f, 700, OverclockedColors.TextPrimary),
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(999.dp)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(
                            (tracks.size.toFloat() / RadioMyPackLogic.MAX_TRACKS).coerceIn(0f, 1f)
                        )
                        .height(6.dp)
                        .background(RadioPackColors.Green, RoundedCornerShape(999.dp)),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "min ${RadioMyPackLogic.MIN_TRACKS} · max ${RadioMyPackLogic.MAX_TRACKS}",
                style = sans(11.5f, 500, RadioPackColors.Muted),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (tracks.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RadioPackCover("★", "mypack")
                Spacer(Modifier.height(10.dp))
                Text("No tracks yet", style = sans(14f, 600, OverclockedColors.TextPrimary))
                Text(
                    "Tap + on any track in a pack to add it here.",
                    style = sans(11.5f, 500, RadioPackColors.Muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RadioPackColors.Card, RoundedCornerShape(14.dp))
                    .border(1.dp, RadioPackColors.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                RadioTrackColumnHeader(showPack = true)
                tracks.forEachIndexed { i, track ->
                    if (i > 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(RadioPackColors.Divider))
                    }
                    RadioPackTrackRow(
                        track = track,
                        index = i + 1,
                        downloaded = track.id in downloadedIds,
                        isCurrent = currentTrackId == track.id,
                        isPlaying = isPlaying && currentTrackId == track.id,
                        rating = ratings[track.id] ?: 0,
                        useMyStars = useMyStars,
                        inMyPack = true,
                        showPackBadge = true,
                        deleteArmed = deleteArmedTrackId == track.id,
                        onPlay = { onPlayTrack(track.id) },
                        onRate = { stars -> onRate(track.id, stars) },
                        onToggleMyPack = { onToggleMyPack(track.id) },
                        onDeleteTap = { onDeleteTap(track.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            "Unrated tracks still ride Rios's tier — rating is never required. Removing a track from My Pack never deletes the file.",
            style = sans(11.5f, 500, RadioPackColors.Muted),
        )
    }
}
