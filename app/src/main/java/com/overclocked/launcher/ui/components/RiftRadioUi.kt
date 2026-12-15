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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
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
    val textWidthPx = remember(text, style) {
        measurer.measure(text, style, maxLines = 1).size.width
    }
    val gapPx = with(density) { 36.dp.roundToPx() }
    val cyclePx = textWidthPx + gapPx
    val overflows = textWidthPx > containerWidthPx && containerWidthPx > 0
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
        if (!overflows) {
            Text(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        is RiftRadio.State.Ready -> ready?.current?.let { "${it.title} — ${it.artist}" } ?: "Pick a track to start."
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
                                label = "${track.title} — ${track.artist}",
                                sublabel = when {
                                    ready?.current?.id == track.id && ready?.playing == true -> "Playing now"
                                    ready?.current?.id == track.id -> "Paused"
                                    downloaded -> "Downloaded"
                                    else -> "Not downloaded"
                                },
                                badge = track.bpm?.let { "$it BPM" },
                                selected = ready?.current?.id == track.id,
                                enabled = downloaded,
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

/** Tracks for the sheet list, in manifest order. */
private fun radioSheetTracks(state: RiftRadio.State): List<RadioTrack> = RiftRadio.manifestTracks()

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
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(enabled = downloaded) { onPlay() }
            .focusOutline()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = if (downloaded) accent else OverclockedColors.TextMuted,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${track.title} — ${track.artist}",
                style = sans(13f, 700, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
        if (downloaded) {
            Text(
                if (deleteArmed) "Tap again to delete" else "Delete",
                style = sans(11.5f, 800, if (deleteArmed) MenuSheetColors.Danger else OverclockedColors.TextMuted),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onDeleteTap() }
                    .focusOutline()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
