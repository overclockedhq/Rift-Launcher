package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameFanMode
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.SpineArt
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Shelf Shift open/close easing: the mockup's cubic-bezier(.22, 1, .36, 1). */
internal val ShelfShiftEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** The mockup's star yellow. */
private val ShelfStarYellow = Color(0xFFF2D06B)

/**
 * Shelf Shift (0.5.9, Chris's Dec 19 lock: "copy it exactly
 * to the T"): the console-view and playlist-view game detail.
 * The library behind it slides left and dims (LibraryScreen
 * drives that with the same [progress]); what remains is a
 * spine column — cover, context label, title, last played —
 * and a detail panel taking the right three quarters: spine
 * art down its left edge, About → Milestones scrolling in
 * the middle, actions pinned under the scroll, a gameplay
 * strip bottom-right when a real video exists, and the
 * favorites star circle pinned top-right in both states.
 *
 * Y shifts details into options (Performance profile: Drive
 * mode + Fan mode; Manage: Change emulator, Pin to home,
 * Change artwork, Scrape artwork, Browse artwork, Hide
 * game); Y again (or B at the details) closes; B steps
 * back. Y/B are handled at this screen's root and focus is
 * trapped in the panel, so scrolling the metadata can never
 * kill Y (the 0.5.9 Cover Flow fix, applied here from the
 * start). The spine slot shows ScreenScraper spine art
 * (user-picked first, then the scraped box-2D-side), with
 * box art as the fallback when no spine exists.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun ShelfShiftDetail(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    gameDriveMode: ClusterTune.DriveMode?,
    gameFanMode: GameFanMode?,
    beaten: Boolean,
    playlists: List<Playlist>,
    artworkPath: String?,
    spineArtworkPath: String?,
    contextLabel: String,
    progress: Float,
    onPlay: () -> Unit,
    onOpenFullDetails: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onHideGame: () -> Unit,
    onChangeArtwork: () -> Unit = {},
    onScrapeArtwork: () -> Unit = {},
    onBrowseArtwork: () -> Unit = {},
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit = {},
    onFanModeSelected: (GameFanMode?) -> Unit = {},
    onToggleBeaten: () -> Unit = {},
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onFetchMetadata: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onCloseRequest: () -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val context = LocalContext.current
    val density = LocalDensity.current
    val favorite = if (game.id.startsWith("app:")) {
        game.id.removePrefix("app:") in LocalFavoriteAppPackages.current
    } else {
        game.id in LocalFavoriteGameIds.current
    }
    var optionsOpen by remember(game.id) { mutableStateOf(false) }
    val menuAnim = remember(game.id) { Animatable(0f) }
    LaunchedEffect(optionsOpen) {
        menuAnim.animateTo(if (optionsOpen) 1f else 0f, tween(550, easing = ShelfShiftEasing))
    }
    val m = menuAnim.value
    var playlistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistName by remember(game.id) { mutableStateOf("") }
    // No pinned-state hook reaches this screen yet (the pin
    // action adds a home widget); the pill reflects this
    // session's tap, same as the Cover Flow detail.
    var pinnedLocal by remember(game.id) { mutableStateOf(false) }
    val detailsScroll = rememberScrollState()
    val optionsScroll = rememberScrollState()
    val scrollScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val scrollStep = with(density) { 120.dp.toPx() }
    val playFocus = remember { FocusRequester() }
    val firstChipFocus = remember { FocusRequester() }
    val optionsOpenState = rememberUpdatedState(optionsOpen)
    val playlistOpenState = rememberUpdatedState(playlistOpen)

    LaunchedEffect(game.id) {
        if (metadata == null) onFetchMetadata()
        kotlinx.coroutines.delay(160)
        runCatching { playFocus.requestFocus() }
    }
    LaunchedEffect(optionsOpen) {
        kotlinx.coroutines.delay(90)
        runCatching { if (optionsOpen) firstChipFocus.requestFocus() else playFocus.requestFocus() }
    }
    BackHandler {
        when {
            playlistOpen -> playlistOpen = false
            optionsOpen -> optionsOpen = false
            else -> onCloseRequest()
        }
    }

    val boxArt = rememberArtworkLoad(context, artworkPath, 900).bitmap
    val userSpine = rememberArtworkLoad(context, spineArtworkPath, 900).bitmap
    val scrapedSpine by produceState<ImageBitmap?>(null, metadata?.spineUrl) {
        val url = metadata?.spineUrl
        value = if (url == null) null else withContext(Dispatchers.IO) {
            SpineArt.bitmap(context, url, 900)?.asImageBitmap()
        }
    }
    val spine = userSpine ?: scrapedSpine
    val video = metadata?.videoUrl?.takeIf { !it.contains("youtube.com") && !it.contains("youtu.be") }
    val playtimeMinutes = playtime?.totalMinutes ?: 0
    val lastPlayedText = remember(playtime?.lastPlayedEpochMs) {
        val ms = playtime?.lastPlayedEpochMs ?: 0L
        if (ms <= 0L) "Never played" else {
            val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
            when {
                days <= 0 -> "Last played today"
                days == 1 -> "Last played yesterday"
                else -> "Last played ${days}d ago"
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // Y/B at the root, whatever holds focus (0.5.9
            // Y-after-scroll fix): scrolling can move focus,
            // it can never take Y away.
            .onPreviewKeyEvent { e ->
                val down = e.type == KeyEventType.KeyDown
                when {
                    down && e.key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        when {
                            playlistOpenState.value -> playlistOpen = false
                            optionsOpenState.value -> onCloseRequest()
                            else -> optionsOpen = true
                        }
                        true
                    }
                    down && e.key == Key.ButtonB -> {
                        when {
                            playlistOpenState.value -> playlistOpen = false
                            optionsOpenState.value -> optionsOpen = false
                            else -> onCloseRequest()
                        }
                        true
                    }
                    e.key == Key.DirectionDown || e.key == Key.DirectionUp -> {
                        val forward = e.key == Key.DirectionDown
                        val active = if (optionsOpenState.value) optionsScroll else detailsScroll
                        val canScroll = if (forward) active.canScrollForward else active.canScrollBackward
                        val moved = down && focusManager.moveFocus(
                            if (forward) androidx.compose.ui.focus.FocusDirection.Down
                            else androidx.compose.ui.focus.FocusDirection.Up
                        )
                        if (moved) true
                        else if (canScroll) {
                            if (down) scrollScope.launch {
                                active.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else false
                    }
                    else -> false
                }
            }
            // Right-stick wheel scrolls land at screen centre;
            // catch them here (initial pass) and scroll the
            // active column, same as the Cover Flow detail.
            .pointerInput(detailsScroll, optionsScroll) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Scroll) {
                            val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (dy != 0f) {
                                ev.changes.forEach { it.consume() }
                                val active = if (optionsOpenState.value) optionsScroll else detailsScroll
                                scrollScope.launch { active.scrollBy(dy * 120f) }
                            }
                        }
                    }
                }
            }
    ) {
        val unit = maxWidth / 100f
        // Captured here, in BoxWithConstraintsScope: nested
        // Box/Row/Column scopes shadow the implicit receiver,
        // so maxWidth/maxHeight can't be read deeper down.
        val screenMaxWidth = maxWidth
        val screenMaxHeight = maxHeight
        val unitPx = with(density) { unit.toPx() }
        val p = progress.coerceIn(0f, 1f)
        val spineP = ((p - 0.13f) / 0.87f).coerceIn(0f, 1f)
        fun rise(delay: Float) = ((p - delay) / 0.7f).coerceIn(0f, 1f)

        // Backdrop wash: the game's art, blurred and darkened
        // over the shifted library (mockup: blur, brightness
        // .5, opacity .55). Tap closes.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = p }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onCloseRequest() }
        ) {
            if (boxArt != null) {
                Image(
                    bitmap = boxArt, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(28.dp)
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
            Box(Modifier.fillMaxSize().background(OverclockedColors.Background.copy(alpha = 0.35f)))
        }

        // Spine column: what the grid collapses to.
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = unit * 2.6f, top = unit * 5.2f)
                .width(unit * 15.5f)
                .graphicsLayer {
                    alpha = spineP
                    translationX = -1.5f * unitPx * (1f - spineP)
                }
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(unit * 1.2f))
                    .background(Color(0xFF1B1B23))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(unit * 1.2f)),
                contentAlignment = Alignment.Center
            ) {
                if (boxArt != null) {
                    Image(
                        bitmap = boxArt, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.7f),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // No cover art: fallback tile + title.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent))
                        )
                    )
                    Text(
                        game.title,
                        style = sans(13f, 800, OverclockedColors.TextPrimary),
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Spacer(Modifier.height(unit * 1.1f))
            Text(
                contextLabel,
                style = mono(10f, 600, lightAccent, spacingEm = 0.24f),
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.5f))
            Text(
                game.title,
                style = riftTitle(15f, 800, OverclockedColors.TextPrimary, lineHeight = 1.1f),
                maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.4f))
            Text(lastPlayedText, style = sans(12f, 600, OverclockedColors.TextMuted), maxLines = 1)
        }

        // Detail panel: the right three quarters.
        val panelShape = RoundedCornerShape(topStart = unit * 2.4f, bottomStart = unit * 2.4f)
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = screenMaxWidth * 0.235f)
                .graphicsLayer {
                    translationX = (1f - p) * 7f * unitPx
                    alpha = (p * 1.35f).coerceIn(0f, 1f)
                }
                .clip(panelShape)
                .background(Color(0xE614141A))
                .border(1.dp, Color.White.copy(alpha = 0.10f), panelShape)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            Row(Modifier.fillMaxSize()) {
                // Tall spine-art slot (26% of the panel): real
                // spine art when ScreenScraper has one, box
                // art otherwise.
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.26f)
                        .background(Color(0xFF101016))
                ) {
                    when {
                        spine != null -> ShelfSpineArt(spine, Modifier.fillMaxSize())
                        boxArt != null -> Image(
                            bitmap = boxArt, contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.56f),
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> {
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent))
                                )
                            )
                            Text(
                                game.title,
                                style = riftTitle(18f, 800, OverclockedColors.TextPrimary),
                                maxLines = 4, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.Center).padding(16.dp)
                            )
                        }
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0.6f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = unit * 2.4f, end = unit * 2.4f, top = unit * 6.4f, bottom = unit * 1.2f)
                    ) {
                        if (m < 1f) {
                            Box(
                                Modifier.fillMaxSize().graphicsLayer {
                                    alpha = 1f - m
                                    translationX = -24.dp.toPx() * m
                                }
                            ) {
                                ShelfDetails(
                                    game = game,
                                    metadata = metadata,
                                    emulatorLabel = emulatorLabel,
                                    playtime = playtime,
                                    playtimeMinutes = playtimeMinutes,
                                    beaten = beaten,
                                    pinned = pinnedLocal,
                                    playlists = playlists,
                                    playlistOpen = playlistOpen,
                                    newPlaylistOpen = newPlaylistOpen,
                                    newPlaylistName = newPlaylistName,
                                    scrollState = detailsScroll,
                                    playFocus = playFocus,
                                    rise = { rise(it) },
                                    unitPx = unitPx,
                                    onPlay = onPlay,
                                    onOpenFullDetails = onOpenFullDetails,
                                    onToggleBeaten = onToggleBeaten,
                                    onPlaylistToggle = { playlistOpen = !playlistOpen },
                                    onAddToPlaylist = { id -> onAddToPlaylist(id); playlistOpen = false },
                                    onNewPlaylistOpen = { newPlaylistOpen = true },
                                    onNewPlaylistName = { newPlaylistName = it },
                                    onCreatePlaylist = {
                                        if (newPlaylistName.isNotBlank()) {
                                            onCreatePlaylist(newPlaylistName.trim())
                                            newPlaylistName = ""
                                            newPlaylistOpen = false
                                            playlistOpen = false
                                        }
                                    },
                                    onChangeEmulator = onChangeEmulator,
                                    onPinGame = { pinnedLocal = true; onPinGame() }
                                )
                            }
                        }
                        if (m > 0f) {
                            Box(
                                Modifier.fillMaxSize().graphicsLayer {
                                    alpha = m
                                    translationX = 40.dp.toPx() * (1f - m)
                                }
                            ) {
                                ShelfOptions(
                                    game = game,
                                    emulatorLabel = emulatorLabel,
                                    driveMode = gameDriveMode,
                                    fanMode = gameFanMode,
                                    pinned = pinnedLocal,
                                    scrollState = optionsScroll,
                                    firstChipFocus = firstChipFocus,
                                    onDriveModeSelected = onDriveModeSelected,
                                    onFanModeSelected = onFanModeSelected,
                                    onChangeEmulator = onChangeEmulator,
                                    onPinGame = { pinnedLocal = true; onPinGame() },
                                    onHideGame = onHideGame,
                                    onChangeArtwork = onChangeArtwork,
                                    onScrapeArtwork = onScrapeArtwork,
                                    onBrowseArtwork = onBrowseArtwork
                                )
                            }
                        }
                    }
                    // Gameplay strip (bottom-right, 23%): only
                    // when a real video exists — no fake
                    // placeholder; the scroll takes the space.
                    if (video != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(screenMaxHeight * 0.23f)
                                .padding(end = unit * 2.4f, bottom = unit * 2f)
                                .clip(RoundedCornerShape(unit * 1.2f))
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(unit * 1.2f))
                        ) {
                            GamePreviewVideo(url = video, gameId = game.id, modifier = Modifier.fillMaxSize())
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(
                                        0.45f to Color.Black.copy(alpha = 0.35f),
                                        0.7f to Color.Transparent
                                    )
                                )
                            )
                            Text(
                                "GAMEPLAY",
                                style = mono(9.5f, 600, Color.White.copy(alpha = 0.85f), spacingEm = 0.2f),
                                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                            )
                        }
                    }
                }
            }
            // Favorites star circle, pinned top-right in both
            // states (below the status pill's zone).
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = unit * 5.5f, end = unit * 2.4f)
                    .size(maxOf(unit * 3.4f, 42.dp))
                    .then(
                        if (favorite) Modifier.glow(ShelfStarYellow.copy(alpha = 0.35f), 12.dp, CircleShape)
                        else Modifier
                    )
                    .clip(CircleShape)
                    .background(if (favorite) ShelfStarYellow.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
                    .border(
                        1.dp,
                        if (favorite) ShelfStarYellow.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                        CircleShape
                    )
                    .clickable(onClick = onToggleFavorite)
                    .focusOutline(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Star, contentDescription = null,
                    tint = if (favorite) ShelfStarYellow else OverclockedColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        ModalHints(
            if (optionsOpen) listOf(
                ControllerHint("A", "Select", MenuSheetColors.Green),
                ControllerHint("B", "Back to details", OverclockedColors.Bad),
                ControllerHint("Y", "Close", Color(0xFFF2D38A))
            ) else listOf(
                ControllerHint("A", "Select", MenuSheetColors.Green),
                ControllerHint("Y", "Options", Color(0xFFF2D38A)),
                ControllerHint("B", "Back to grid", OverclockedColors.Bad)
            ),
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = unit * 2.6f, bottom = unit * 1.7f)
                .graphicsLayer { alpha = p }
        )
    }
}

/** The details state: eyebrow, title, About → Milestones scroll, meta row, action pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfDetails(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    playtimeMinutes: Int,
    beaten: Boolean,
    pinned: Boolean,
    playlists: List<Playlist>,
    playlistOpen: Boolean,
    newPlaylistOpen: Boolean,
    newPlaylistName: String,
    scrollState: androidx.compose.foundation.ScrollState,
    playFocus: FocusRequester,
    rise: (Float) -> Float,
    unitPx: Float,
    onPlay: () -> Unit,
    onOpenFullDetails: () -> Unit,
    onToggleBeaten: () -> Unit,
    onPlaylistToggle: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onNewPlaylistOpen: () -> Unit,
    onNewPlaylistName: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.graphicsLayer {
                val a = rise(0.1f)
                alpha = a
                translationY = (1f - a) * unitPx
            }
        ) {
            Text(
                "GAME DETAILS  ·  ${game.system.label.uppercase()}",
                style = mono(11f, 600, lightAccent, spacingEm = 0.26f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
            Text(
                game.title,
                style = riftTitle(27f, 800, OverclockedColors.TextPrimary, lineHeight = 1.05f),
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${game.system.label} · via $emulatorLabel",
                style = sans(13.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(12.dp))
        // About → Milestones in one scroll; actions pinned
        // below it (the mockup's fixed description becomes a
        // scroll region so long About text and milestones
        // stay reachable without moving the actions).
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    val a = rise(0.2f)
                    alpha = a
                    translationY = (1f - a) * unitPx
                }
        ) {
            ShelfScrollBody(game, metadata, playtime, playtimeMinutes, scrollState)
            if (scrollState.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xFF14141A))
                            )
                        )
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.graphicsLayer {
                val a = rise(0.3f)
                alpha = a
                translationY = (1f - a) * unitPx
            }
        ) {
            // Meta row (mockup: Genre / Released / Developer).
            val genre = metadata?.displayGenres?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() }
            val released = metadata?.releaseYear?.toString() ?: metadata?.releaseDate?.take(4)
            val meta = listOfNotNull(
                genre?.let { "Genre" to it },
                released?.let { "Released" to it },
                metadata?.developer?.let { "Developer" to it }
            )
            if (meta.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    meta.forEach { (key, value) ->
                        Column {
                            Text(key.uppercase(), style = mono(9.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.18f))
                            Spacer(Modifier.height(3.dp))
                            Text(
                                value,
                                style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    Modifier
                        .focusRequester(playFocus)
                        .glow(accent.copy(alpha = 0.40f), 14.dp, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .clickable(onClick = onPlay)
                        .focusOutline()
                        .padding(horizontal = 22.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play", style = sans(14f, 800, Color.White))
                }
                ShelfPill("Full details", pressed = false, onClick = onOpenFullDetails)
                ShelfPill(
                    if (beaten) "Beaten" else "Mark as beaten",
                    pressed = beaten, onClick = onToggleBeaten
                )
                ShelfPill("Add to playlist", pressed = playlistOpen, onClick = onPlaylistToggle)
                ShelfPill("Change emulator", pressed = false, value = emulatorLabel, onClick = onChangeEmulator)
                ShelfPill(if (pinned) "Pinned to home" else "Pin to home", pressed = pinned, onClick = onPinGame)
            }
            AnimatedVisibility(
                visible = playlistOpen,
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(280, easing = ShelfShiftEasing)),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    shrinkVertically(tween(240, easing = ShelfShiftEasing))
            ) {
                Column(
                    Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .background(Color(0xFF1A1A22).copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text("ADD TO PLAYLIST", style = mono(10f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
                    Spacer(Modifier.height(6.dp))
                    playlists.forEach { playlist ->
                        val inPlaylist = game.id in playlist.gameIds
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { if (!inPlaylist) onAddToPlaylist(playlist.id) }
                                .focusOutline()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                playlist.name,
                                style = sans(13.5f, 700, OverclockedColors.TextPrimary),
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            if (inPlaylist) Icon(CcIcons.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (newPlaylistOpen) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                StableTextField(
                                    value = newPlaylistName,
                                    onValueChange = onNewPlaylistName,
                                    label = "Playlist name"
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (newPlaylistName.isNotBlank()) accent else Color.White.copy(alpha = 0.08f))
                                    .clickable(onClick = onCreatePlaylist)
                                    .focusOutline()
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text("Create", style = sans(13f, 800, Color.White))
                            }
                        }
                    } else {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(onClick = onNewPlaylistOpen)
                                .focusOutline()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(CcIcons.Plus, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("New playlist…", style = sans(13.5f, 700, accent))
                        }
                    }
                }
            }
        }
    }
}

/** About, then Milestones in the same scroll (the Cover Flow detail's scroll, minus its video card). */
@Composable
private fun ShelfScrollBody(
    game: GameEntry,
    metadata: GameMetadata?,
    playtime: PlaytimeEntry?,
    playtimeMinutes: Int,
    scrollState: androidx.compose.foundation.ScrollState
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val aboutText = when {
        metadata?.description != null -> metadata.description
        metadata == null -> "Fetching details from ScreenScraper..."
        else -> "No description yet. Add a ScreenScraper login in Settings, Metadata sources, to fetch one."
    }
    val milestones = remember(game.id, playtime) { Milestones.forGame(playtime, game.title) }
    val next = milestones.firstOrNull { !it.unlocked }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(end = 14.dp)
    ) {
        Text("ABOUT", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
        Spacer(Modifier.height(7.dp))
        Text(
            aboutText,
            style = sans(13.5f, 500, OverclockedColors.TextPrimary.copy(alpha = 0.92f), lineHeight = 1.6f)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            buildAnnotatedString {
                append("MILESTONES")
                next?.let {
                    withStyle(SpanStyle(color = accent)) { append("  ·  NEXT AT ${shelfNextLabel(it)}") }
                }
            },
            style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A22).copy(alpha = 0.70f), RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    when {
                        playtimeMinutes >= 60 -> "${playtimeMinutes / 60}h"
                        playtimeMinutes > 0 -> "${playtimeMinutes}m"
                        else -> "0h"
                    },
                    style = sans(22f, 800, OverclockedColors.TextPrimary)
                )
                Text("played", style = sans(11f, 600, OverclockedColors.TextMuted))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (next != null) "Progress to next milestone" else "All milestones unlocked",
                        style = sans(11.5f, 600, OverclockedColors.TextMuted)
                    )
                    Text(
                        "${((next?.progressFraction ?: 1f) * 100).roundToInt()}%",
                        style = sans(12f, 800, lightAccent)
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.13f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((next?.progressFraction ?: 1f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(listOf(accent.copy(alpha = 0.72f), accent)),
                                RoundedCornerShape(999.dp)
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        milestones.forEach { state ->
            val isNext = state == next
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (isNext) accent.copy(alpha = 0.10f) else Color(0xFF1A1A22).copy(alpha = 0.55f),
                        RoundedCornerShape(11.dp)
                    )
                    .border(
                        1.dp,
                        if (isNext) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.09f),
                        RoundedCornerShape(11.dp)
                    )
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .background(
                            if (state.unlocked || isNext) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp,
                            if (state.unlocked || isNext) accent.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(999.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        when {
                            state.unlocked -> CcIcons.Check
                            isNext -> CcIcons.Star
                            else -> CcIcons.Lock
                        },
                        contentDescription = null,
                        tint = if (state.unlocked || isNext) lightAccent else OverclockedColors.TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Text(
                    state.def.title,
                    style = sans(
                        13.5f, 700,
                        if (state.unlocked || isNext) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
                    ),
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        state.unlocked -> "Unlocked"
                        isNext -> state.remainingText.ifBlank { "Next" }
                        else -> "Locked"
                    },
                    style = sans(12f, 600, if (isNext) lightAccent else OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** "NEXT AT" label for the next per-game milestone, in its own unit. */
private fun shelfNextLabel(state: Milestones.State): String = when (state.def.kind) {
    Milestones.Kind.MINUTES_ONE_GAME, Milestones.Kind.LONGEST_SESSION_ONE_GAME -> {
        val hours = state.def.threshold / 60f
        if (hours % 1f == 0f) "${hours.toInt()}H" else "${(hours * 10).roundToInt() / 10f}H"
    }
    Milestones.Kind.SESSIONS_ONE_GAME -> "${state.def.threshold} SESSIONS"
    else -> state.remainingText.uppercase().ifBlank { state.def.title.uppercase() }
}

/** The options state: Performance profile rows + Manage grid. Art, strip, spine and star persist. */
@Composable
private fun ShelfOptions(
    game: GameEntry,
    emulatorLabel: String,
    driveMode: ClusterTune.DriveMode?,
    fanMode: GameFanMode?,
    pinned: Boolean,
    scrollState: androidx.compose.foundation.ScrollState,
    firstChipFocus: FocusRequester,
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit,
    onFanModeSelected: (GameFanMode?) -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onHideGame: () -> Unit,
    onChangeArtwork: () -> Unit,
    onScrapeArtwork: () -> Unit,
    onBrowseArtwork: () -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(end = 14.dp)
    ) {
        Text(
            "OPTIONS  ·  ${game.system.label.uppercase()}",
            style = mono(11f, 600, lightAccent, spacingEm = 0.26f),
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(5.dp))
        Text(
            game.title,
            style = riftTitle(21f, 800, OverclockedColors.TextPrimary, lineHeight = 1.05f),
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(16.dp))
        Text("PERFORMANCE PROFILE", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
        Spacer(Modifier.height(8.dp))
        ShelfChipRow(
            label = "Drive mode",
            sub = "CPU / GPU profile",
            options = listOf("Default" to null) + ClusterTune.DriveMode.entries.map { it.label to it },
            selected = driveMode,
            firstFocus = firstChipFocus,
            onSelect = onDriveModeSelected
        )
        Spacer(Modifier.height(8.dp))
        ShelfChipRow(
            label = "Fan mode",
            sub = "Cooling profile",
            options = listOf("Global" to null) + GameFanMode.entries.map { it.label to it },
            selected = fanMode,
            firstFocus = null,
            onSelect = onFanModeSelected
        )
        Spacer(Modifier.height(18.dp))
        Text("MANAGE", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
        Spacer(Modifier.height(8.dp))
        val rows = listOf(
            ShelfManageData(CcIcons.Hz, "Change emulator", emulatorLabel.uppercase(), false, onChangeEmulator),
            ShelfManageData(CcIcons.Pin, "Pin to home", if (pinned) "Pinned" else "Off", false, onPinGame),
            ShelfManageData(CcIcons.ImageIcon, "Change artwork", null, false, onChangeArtwork),
            ShelfManageData(Icons.Filled.Search, "Scrape artwork", null, false, onScrapeArtwork),
            ShelfManageData(CcIcons.GridIcon, "Browse artwork", null, false, onBrowseArtwork),
            ShelfManageData(CcIcons.EyeOff, "Hide game", null, true, onHideGame)
        )
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { row -> ShelfManageRow(row, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(14.dp))
    }
}

/** One action pill of the details state (mockup pill language; pressed = accent-tinted). */
@Composable
private fun ShelfPill(
    label: String,
    pressed: Boolean,
    value: String? = null,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .graphicsLayer {
                val s = if (focused) 1.045f else 1f
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(999.dp))
            .background(if (pressed) accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                when {
                    focused -> Color.White
                    pressed -> accent.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.22f)
                },
                RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = sans(13.5f, 800, if (pressed) lightAccent else OverclockedColors.TextPrimary))
        if (value != null) {
            Spacer(Modifier.width(7.dp))
            Text(value, style = sans(13f, 800, lightAccent), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One performance row: label + right-aligned option chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ShelfChipRow(
    label: String,
    sub: String,
    options: List<Pair<String, T?>>,
    selected: T?,
    firstFocus: FocusRequester?,
    onSelect: (T?) -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1A22).copy(alpha = 0.70f), RoundedCornerShape(12.dp))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = sans(14f, 800, OverclockedColors.TextPrimary), maxLines = 1)
            Text(sub, style = sans(11f, 600, OverclockedColors.TextMuted), maxLines = 1)
        }
        Spacer(Modifier.width(12.dp))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { index, (text, value) ->
                val isSelected = value == selected
                var focused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .then(if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                        .graphicsLayer {
                            val s = if (focused) 1.06f else 1f
                            scaleX = s; scaleY = s
                        }
                        .then(if (isSelected) Modifier.glow(accent.copy(alpha = 0.35f), 10.dp, RoundedCornerShape(999.dp)) else Modifier)
                        .background(
                            if (isSelected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                            RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp,
                            when {
                                focused -> Color.White
                                isSelected -> accent.copy(alpha = 0.85f)
                                else -> Color.White.copy(alpha = 0.16f)
                            },
                            RoundedCornerShape(999.dp)
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelect(value) }
                        .onFocusChanged { focused = it.isFocused }
                        .focusOutline()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text,
                        style = sans(12f, 700, if (isSelected) lightAccent else OverclockedColors.TextPrimary.copy(alpha = 0.85f)),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

private class ShelfManageData(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val value: String?,
    val danger: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun ShelfManageRow(data: ShelfManageData, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    var focused by remember { mutableStateOf(false) }
    val dangerColor = Color(0xFFF0A49C)
    Row(
        modifier
            .graphicsLayer { translationX = if (focused) 5.dp.toPx() else 0f }
            .background(
                if (focused) accent.copy(alpha = 0.13f) else Color(0xFF1A1A22).copy(alpha = 0.70f),
                RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                if (focused) accent.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.11f),
                RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = data.onClick)
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            data.icon, contentDescription = null,
            tint = if (data.danger) dangerColor else OverclockedColors.TextMuted,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            data.label,
            style = sans(13.5f, 700, if (data.danger) dangerColor else OverclockedColors.TextPrimary),
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (data.value != null) {
            Box(
                Modifier
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(data.value, style = sans(11f, 700, lightAccent), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Icon(CcIcons.ChevRight, contentDescription = null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(15.dp))
        }
    }
}

/**
 * The tall spine-art slot: a real ScreenScraper spine fitted
 * upright (landscape scans rotated, wider scans centre-
 * cropped — the Cover Flow spine's own rules), full height.
 */
@Composable
private fun ShelfSpineArt(spine: ImageBitmap, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val dw = size.width.roundToInt()
        val dh = size.height.roundToInt()
        if (dw <= 0 || dh <= 0) return@Canvas
        val upright = spine.width <= spine.height
        val sw = if (upright) spine.width else spine.height
        val sh = if (upright) spine.height else spine.width
        val target = dw.toFloat() / dh
        val srcAspect = sw.toFloat() / sh
        val cropW = if (srcAspect > target) (sh * target).roundToInt().coerceIn(1, sw) else sw
        val cropX = (sw - cropW) / 2
        if (upright) {
            drawImage(spine, srcOffset = IntOffset(cropX, 0), srcSize = IntSize(cropW, sh), dstSize = IntSize(dw, dh))
        } else {
            drawContext.canvas.save()
            drawContext.canvas.translate(size.width, 0f)
            drawContext.canvas.rotate(90f)
            drawImage(
                spine,
                srcOffset = IntOffset(0, cropX), srcSize = IntSize(sh, cropW),
                dstSize = IntSize(dh, dw)
            )
            drawContext.canvas.restore()
        }
    }
}
