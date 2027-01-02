package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import android.util.Log
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.ui.theme.cyberGlitchSafe
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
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
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * 0.5.0: Cover Flow, the whole game library as a classic iPod /
 * iTunes Cover Flow carousel (the Games tab's second view, next to
 * Console).
 *
 * B77: the B76 "turning box" (front face + spine hinged together) is
 * replaced by the classic flow:
 * - The selected game faces front, full size, in the middle.
 * - Every other game shows its BOX ART turned about ~62 degrees on
 *   its Y axis toward the centre (graphicsLayer rotationY +
 *   cameraDistance for perspective), pushed back (scaled down and
 *   shaded) and stacked so each one overlaps the next, like a row
 *   of records.
 * - Rotation, position, scale, shade and stacking order are all
 *   interpolated from each game's FRACTIONAL offset from the centre
 *   (the scroll position is a float, in games), so a drag, a fling,
 *   the stick or the D-pad makes the covers flow and turn through
 *   the middle continuously; release springs to the nearest game.
 * - Only the covers on screen are composed; the scroll position is
 *   read in layout/draw lambdas only, so scrolling never recomposes
 *   the row. Artwork comes through ArtworkLoader (memory LRU + the
 *   decoded-size cache).
 * - Spines are no longer drawn here (the turned covers are what the
 *   classic Cover Flow shows). [CoverSpine] stays for other uses.
 *
 * Selecting a game (tap, or A) never launches it: the cover slides
 * to the left into [CoverFlowDetail] (full box art), and the right
 * side shows Launch, Favorite, the ScreenScraper description and a
 * muted looping video preview. B / Back / a tap outside returns.
 */
private const val SPINE_SLICE = 0.11f
/** Angle of a side cover, in degrees (the classic look is about 60 to 70). */
private const val SIDE_ANGLE = 57f
/** How far back a side cover sits (scale), and how much it is shaded. */
private const val SIDE_SCALE = 0.86f
private const val SIDE_SHADE = 0.42f

private class CfGeo(
    val cx: Float, val top: Float, val coverW: Float, val coverH: Float,
    /** Centre-to-centre distance from the front cover to the first side cover. */
    val firstOffset: Float,
    /** Centre-to-centre distance between neighbouring side covers. */
    val sideStep: Float,
    val reflH: Float
) {
    /** 0 at the centre, 1 from one game out; eased so the turn leads the slide, like the iPod. */
    fun turn(d: Float): Float {
        val t = min(abs(d), 1f)
        return 1f - (1f - t) * (1f - t)
    }
    /** X of a cover's centre relative to the screen centre, for a fractional offset [d] in games. */
    fun centerX(d: Float): Float {
        val s = if (d >= 0f) 1f else -1f
        val a = abs(d)
        // Linear in the first game (so the cover tracks the finger), eased turn on top.
        val near = (0.35f * min(a, 1f) + 0.65f * turn(d)) * firstOffset
        return s * (near + max(0f, a - 1f) * sideStep)
    }
}

/**
 * Dec 19 bottom-gap fix (third attempt): the detail's scrim and
 * art used to draw inside Cover Flow's own subtree, measured
 * against the window root — the arithmetic reached the bottom
 * edge on paper, yet on the Odin the backdrop still stopped
 * ~70px short and the carousel/dock strip showed below it
 * (Chris's Dec 19, 12:20 PM PT screenshot). Something between
 * the window root and Cover Flow (the tab-switch AnimatedContent
 * is the prime suspect) clips the overflow, so offset arithmetic
 * inside this subtree cannot win. The backdrop now renders at
 * the window root instead: MainActivity hosts
 * [CoverDetailBackdropHost] as a sibling above the home
 * background and below the tab content, dock and status bar,
 * and Cover Flow drives it through this state. The metadata
 * panel stays in Cover Flow (it draws above the backdrop
 * through the transparent library), and a transparent
 * click-catcher stays in place so taps outside the panel still
 * close the detail exactly as the old scrim did.
 */
class CoverDetailBackdropState {
    var frame by mutableStateOf<CoverDetailBackdropFrame?>(null)
    var onScrimClick: () -> Unit = {}
}

/** One frame of the root-level detail backdrop, in window-root pixels. */
data class CoverDetailBackdropFrame(
    val artworkPath: String?,
    val progress: Float,
    val menuProgress: Float,
    /** Where the travelling cover starts: its frozen carousel rect. */
    val startLeftPx: Float,
    val startTopPx: Float,
    val startWidthPx: Float,
    val startHeightPx: Float
)

val LocalCoverDetailBackdrop = compositionLocalOf<CoverDetailBackdropState?> { null }

/**
 * The detail backdrop at the window root: full-window scrim plus
 * the cover art growing from its carousel rect to the full-height
 * left treatment (41% of the width, Crop with the mockup focal
 * point — aspect preserved, never stretched). Drawn by
 * MainActivity above the home background and below the tab
 * content, so the dock and status bar stay visible over it
 * while the art runs behind them to the physical bottom edge.
 */
@Composable
fun CoverDetailBackdropHost(state: CoverDetailBackdropState) {
    val frame = state.frame ?: return
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hostW = with(density) { maxWidth.toPx() }
        val hostH = with(density) { maxHeight.toPx() }
        val p = frame.progress
        val glass = com.overclocked.launcher.ui.theme.isGlassTheme()
        val scale = min(hostW / 1920f, hostH / 1080f)
        val endLeft = if (glass) 64f * scale else 0f
        val endTop = if (glass) 112f * scale else 0f
        val endW = if (glass) 590f * scale else hostW * 0.41f
        val endH = if (glass) 826f * scale else hostH
        val left = frame.startLeftPx + (endLeft - frame.startLeftPx) * p
        val top = frame.startTopPx + (endTop - frame.startTopPx) * p
        val w = frame.startWidthPx + (endW - frame.startWidthPx) * p
        val h = frame.startHeightPx + (endH - frame.startHeightPx) * p
        // Scrim: covers the whole window behind the dock/status
        // bar. Clicks in the bottom strip land here (the tab
        // content no longer covers it); Cover Flow's in-place
        // click-catcher handles the rest. Never a focus stop.
        // 0.5.9 jump fix: the scrim reaches full opacity by
        // mid-transition (with the carousel fully faded by
        // then), so no frame shows the carousel and the
        // detail stacked at partial alpha.
        Box(
            Modifier
                .fillMaxSize()
                .background(OverclockedColors.Background.copy(alpha = min(1f, p * 1.8f)))
                .pointerInput(Unit) { detectTapGestures { state.onScrimClick() } }
        )
        CoverFlowDetailArt(
            artworkPath = frame.artworkPath,
            progress = p,
            menuProgress = frame.menuProgress,
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .requiredSize(with(density) { w.toDp() }, with(density) { h.toDp() })
                .clipToBounds()
                .then(if (glass) Modifier.clip(RoundedCornerShape(with(density) { (18f * scale).toDp() })) else Modifier)
        )
    }
}

/**
 * Dec 19 layout diagnostics for the bottom-gap fix: shows the
 * measured window geometry on the detail itself so one Odin
 * screenshot settles root height vs clip questions. Chris's
 * Dec 19, 12:36 PM PT test confirmed the gap is closed, so
 * the on-screen readout is off for 0.5.9 (the log line stays).
 */
private const val COVERFLOW_LAYOUT_DEBUG = false

@Composable
fun CoverFlowLibrary(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameMetadata: Map<String, GameMetadata>,
    /** B76: a spine the user picked in Browse artwork wins over the scraped one. */
    gameSpineArtwork: Map<String, String> = emptyMap(),
    emulatorLabelFor: (GameEntry) -> String,
    /** Playtime by "game:<id>" key, for the detail meta line. */
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    isFavorite: (GameEntry) -> Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onToggleFavorite: (GameEntry) -> Unit,
    onFetchMetadata: (GameEntry) -> Unit,
    onOpenGameMenu: (GameEntry) -> Unit = {},
    gameMenuOpen: Boolean = false,
    onFocusedGame: (GameEntry) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Dec 19 Y menu: the detail's own manage layer data + actions (existing app actions, wired through). */
    beatenGameIds: Set<String> = emptySet(),
    playlists: List<Playlist> = emptyList(),
    gameDriveModes: Map<String, ClusterTune.DriveMode> = emptyMap(),
    gameFanModes: Map<String, GameFanMode> = emptyMap(),
    onToggleBeaten: (GameEntry) -> Unit = {},
    onAddToPlaylist: (String, GameEntry) -> Unit = { _, _ -> },
    onCreatePlaylist: (String, GameEntry) -> Unit = { _, _ -> },
    onDriveModeSelected: (GameEntry, ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    onFanModeSelected: (GameEntry, GameFanMode?) -> Unit = { _, _ -> },
    onChangeEmulator: (GameEntry) -> Unit = {},
    onPinGame: (GameEntry) -> Unit = {},
    onHideGame: (GameEntry) -> Unit = {},
    onChangeArtwork: (GameEntry) -> Unit = {},
    onScrapeArtwork: (GameEntry) -> Unit = {},
    onBrowseArtwork: (GameEntry) -> Unit = {},
    /** Dec 12 takeover: reports when a game's detail is open so the library header can hide. */
    onDetailOpenChanged: (Boolean) -> Unit = {},
    onDetailMotion: (Float, Boolean) -> Unit = { _, _ -> },
    /**
     * Dec 19: distance from the screen's bottom edge to the
     * detail hints row. MainActivity sizes it so the hints clear
     * the dock (above it for a centered dock, a small margin
     * otherwise); the scroll viewport takes the rest, so the
     * reclaimed bottom strip shows more About/Milestones text.
     */
    detailBottomClearance: Dp = 26.dp,
    /**
     * Bug 19 (Dec 20): activity-level Y press counter. The
     * detail's Y routes through this counter, not key-event
     * delivery, so Y works even if Compose focus escaped the
     * detail (the dock rescue's requestFocus bypassed the
     * exit trap after metadata scroll, and preview handlers
     * only fire for the focused node's ancestors).
     */
    yPressRequests: Int = 0,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    /** Render-test hooks. */
    initialIndex: Int = 0,
    initiallySelected: Boolean = false,
    initialPosition: Float? = null,
) {
    if (games.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No games yet. Link a ROM folder to fill Cover Flow.", style = sans(14f, 600, OverclockedColors.TextMuted))
        }
        return
    }
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val last = games.lastIndex
    val start = initialIndex.coerceIn(0, last)
    // 0.5.9 RB fix: the carousel target is saveable so leaving
    // for another dock tab and coming back lands on the same
    // game (AnimatedContent disposes this screen on tab
    // switches; plain remember reset the row to the first game).
    var target by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(start) }
    val position = remember { Animatable(initialPosition ?: target.toFloat()) }
    var selected by remember { mutableStateOf<Int?>(if (initiallySelected) start else null) }
    val open = remember { Animatable(if (initiallySelected) 1f else 0f) }
    var detailClosing by remember { mutableStateOf(false) }
    val glassFlow = com.overclocked.launcher.ui.theme.isGlassTheme()
    val reduceFlow = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    val flowScale = canvasScale()
    // Dec 19 Y menu: the detail morphs in place into the manage
    // layer over the same art (.55s mockup morph); B morphs back.
    var detailMenuOpen by remember { mutableStateOf(false) }
    val menuAnim = remember { Animatable(0f) }
    LaunchedEffect(detailMenuOpen) {
            menuAnim.animateTo(
            if (detailMenuOpen) 1f else 0f,
            tween(380, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))
        )
        menuAnim.snapTo(if (detailMenuOpen) 1f else 0f)
    }
    LaunchedEffect(selected != null) { onDetailOpenChanged(selected != null) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { open.value to detailClosing }.collect { (progress, closing) ->
            onDetailMotion(progress, closing)
        }
    }
    // Bug 19 + R2 Bug 1: focus-independent Y fallback.
    // Baseline guards the stale count on first composition;
    // the toggle only acts while a detail is open (browsing
    // Y stays a no-op, Bug 18). This path only fires when
    // focus is outside the detail panel — inside, the
    // panel's preview handler toggles and consumes, so the
    // counter never increments (one toggle per press).
    var lastYPress by remember { mutableIntStateOf(yPressRequests) }
    LaunchedEffect(yPressRequests) {
        if (yPressRequests != lastYPress) {
            lastYPress = yPressRequests
            if (selected != null) {
                games.getOrNull(selected!!)?.let(onOpenGameMenu)
            } else {
                games.getOrNull(target)?.let(onOpenGameMenu)
            }
        }
    }
    // Dec 19 bottom-gap fix: clear the root backdrop once the
    // detail has fully closed (selected clears after the close
    // animation, so the art shrinks back into the carousel
    // before the host lets go of it).
    val backdropState = LocalCoverDetailBackdrop.current
    LaunchedEffect(selected) {
        if (selected == null) backdropState?.frame = null
    }
    // 0.5.9 RB fix: a dock tab switch disposes this screen
    // with the detail still "open" in state, so the effect
    // above never runs and the root backdrop kept painting
    // the game's art behind the next tab until a second RB.
    // Clear the frame on dispose too (MainActivity also
    // clears it whenever the Library tab is not showing).
    androidx.compose.runtime.DisposableEffect(backdropState) {
        onDispose { backdropState?.frame = null }
    }
    // 0.5.9 jump fix: the travelling cover's start rect is
    // frozen at select() time. Opening the detail makes
    // LibraryScreen shrink this view's padding, which moves
    // the live content bounds mid-transition; deriving the
    // backdrop start from live bounds shifted the art's
    // origin under the animation (part of the filmed jump).
    // The frozen rect is in window-root pixels:
    // [left, top, width, height].
    var frozenStartRect by remember { mutableStateOf<FloatArray?>(null) }
    val carouselFocus = remember { FocusRequester() }
    var carouselFocused by remember { mutableStateOf(false) }
    // Dual screen: Cover Flow scrolling publishes the centered game as the hover hero,
    // so the bottom screen shows that game's details instead of the Control Center.
    val dualCoverActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    LaunchedEffect(dualCoverActive, target, games, selected, gameMetadata, beatenGameIds, playlists) {
        if (!dualCoverActive) return@LaunchedEffect
        val idx = (selected ?: target).coerceIn(0, games.lastIndex)
        val g = games.getOrNull(idx) ?: return@LaunchedEffect
        onFocusedGame(g)
        val pt = playtime["game:" + g.id]
        val bus = com.overclocked.launcher.data.DualScreenBus
        bus.hover(
            com.overclocked.launcher.data.DualHero(
                id = g.id,
                title = g.title,
                platform = g.system.label,
                heroArtPath = gameHeroArtwork[g.id],
                boxArtPath = gameArtwork[g.id],
                logoArtPath = null,
                playtimeMinutes = pt?.totalMinutes ?: 0,
                lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
            )
        )
        bus.coverFlowLaunch = { id -> games.firstOrNull { it.id == id }?.let(onLaunchGame) }
        bus.coverFlowFavorite = { id -> games.firstOrNull { it.id == id }?.let(onToggleFavorite) }
        bus.coverFlowBeaten = { id -> games.firstOrNull { it.id == id }?.let(onToggleBeaten) }
        bus.coverFlowPlaylist = { id ->
            val game = games.firstOrNull { it.id == id }
            if (game != null) {
                val first = playlists.firstOrNull()
                if (first != null) onAddToPlaylist(first.id, game) else onCreatePlaylist("Cover Flow", game)
            }
        }
        bus.coverFlowEmulator = { id -> games.firstOrNull { it.id == id }?.let(onChangeEmulator) }
        bus.coverFlowMenu = { id -> games.firstOrNull { it.id == id }?.let(onOpenGameMenu) }
        bus.coverFlowFetchMetadata = { id -> games.firstOrNull { it.id == id }?.let(onFetchMetadata) }
        bus.setCoverFlowDetail(
            com.overclocked.launcher.data.DualScreenBus.CoverFlowDetail(
                game = g,
                emulatorLabel = emulatorLabelFor(g),
                favorite = isFavorite(g),
                beaten = g.id in beatenGameIds,
                playtimeMinutes = pt?.totalMinutes ?: 0,
                lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
                heroArtPath = gameHeroArtwork[g.id],
                boxArtPath = gameArtwork[g.id],
                metadata = gameMetadata[g.id],
                playtimeEntry = pt,
                playlists = playlists,
            )
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            val bus = com.overclocked.launcher.data.DualScreenBus
            if (bus.active.value) {
                bus.clearHover()
                bus.setCoverFlowDetail(null)
            }
        }
    }
    val currentSelected by rememberUpdatedState(selected)
    DisposableEffect(Unit) {
        onRegisterEntryClaim {
            if (currentSelected == null) {
                runCatching { carouselFocus.requestFocus(); true }.getOrDefault(false)
            } else true
        }
        onDispose { onRegisterEntryClaim(null) }
    }
    // A smaller library: keep the position valid.
    LaunchedEffect(last) {
        if (position.value > last) { position.snapTo(last.toFloat()); target = last }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(140)
        runCatching { carouselFocus.requestFocus() }
    }

    fun goTo(index: Int, fast: Boolean = false) {
        target = index.coerceIn(0, last)
        scope.launch {
            position.animateTo(
                target.toFloat(),
                spring(dampingRatio = 0.88f, stiffness = 155f)
            )
        }
    }
    fun select(index: Int) {
        if (selected != null) return
        scope.launch {
            if (abs(position.value - index) > 0.01f) {
                target = index
                position.animateTo(index.toFloat(), spring(dampingRatio = 0.9f, stiffness = 600f))
            }
            detailMenuOpen = false
            detailClosing = false
            selected = index
            if (glassFlow) {
                open.animateTo(1f, tween(if (reduceFlow) 0 else 620, easing = LinearEasing))
            } else {
                open.animateTo(1f, tween(560, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
            }
            if (selected != null) open.snapTo(1f)
        }
    }
    fun closeDetail() {
        detailMenuOpen = false
        scope.launch {
            detailClosing = true
            if (glassFlow) {
                open.animateTo(0f, tween(if (reduceFlow) 0 else 480, easing = LinearEasing))
            } else {
                open.animateTo(0f, tween(440, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
            }
            selected = null
            detailClosing = false
            menuAnim.snapTo(0f)
            kotlinx.coroutines.delay(30)
            runCatching { carouselFocus.requestFocus() }
        }
    }
    // Hide removes the game from the library list, so the detail
    // must close instantly (no animation against a shifting index).
    fun hideGame(game: GameEntry) {
        detailMenuOpen = false
        selected = null
        scope.launch {
            open.snapTo(0f)
            menuAnim.snapTo(0f)
            kotlinx.coroutines.delay(30)
            runCatching { carouselFocus.requestFocus() }
        }
        onHideGame(game)
    }
    BackHandler(enabled = selected != null) {
        if (detailMenuOpen) detailMenuOpen = false else closeDetail()
    }
    // Fix round (Chris's Odin test, Dec 19, 2026): the detail's
    // full-bleed math used to assume LibraryScreen's 56dp/12dp
    // padding was the whole inset story, but the app scaffold
    // insets this view further, so the art and scrim stopped
    // short of the screen's bottom edge (the carousel showed
    // through below). Measure the content area's true position
    // in the window and derive the insets from that instead.
    var contentBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var rootHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // Bug 19 + R2 Bug 1 (Dec 20): Y has exactly one
            // toggle path per press. Focus inside the detail
            // panel: the panel preview handler toggles and
            // consumes. Focus escaped the detail (dock rescue
            // after metadata scroll): the key reaches the
            // activity and the yPressRequests counter toggles.
            // The panel keeps its trap + self-heal as the
            // focus line.
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        // B77: a tighter caption and a shorter reflection give the covers more of the
        // height (the caption sits just above the dock now, see LibraryScreen).
        val captionPx = with(density) { 52.dp.toPx() }
        val areaH = (hPx - captionPx).coerceAtLeast(with(density) { 160.dp.toPx() })
        // About 8% smaller than the previous 235x329 dp cover on 832x468,
        // with a gap under the header hairline and room for the caption.
        val topGapPx = with(density) { 14.dp.toPx() }
        var coverH = areaH * 0.98f * 0.92f
        var coverW = coverH * (380f / 532f)
        val maxW = wPx * 0.46f
        if (coverW > maxW) {
            val shrink = maxW / coverW
            coverH *= shrink
            coverW *= shrink
        }
        val coverScale = coverH / 532f
        val geo = CfGeo(
            cx = wPx / 2f,
            top = topGapPx,
            coverW = coverW, coverH = coverH,
            firstOffset = coverW * (375f / 380f),
            sideStep = coverW * (139f / 380f),
            reflH = coverH * (72f / 532f)
        )
        // 0.5.6 transition fix: opening a detail makes LibraryScreen
        // shrink this view's top/bottom padding (and hide its
        // header), so the container grows and a live-recomputed
        // geometry scaled the whole carousel up behind the opening
        // panel, then shrank it back on B — the zoom Chris filmed.
        // Freeze the carousel geometry (and its area height) at the
        // last settled, no-detail frame and keep using it for the
        // whole open/close transition: the background covers do not
        // move or resize at all. The detail's own end size still
        // comes from the live bounds below, so the approved
        // full-height takeover is unchanged.
        var frozenGeo by remember { mutableStateOf<CfGeo?>(null) }
        var frozenAreaH by remember { mutableStateOf<Float?>(null) }
        SideEffect {
            if (selected == null && !detailClosing) {
                frozenGeo = geo
                frozenAreaH = areaH
                // 0.5.9 jump fix: freeze the travelling cover's
                // window-root rect alongside the geometry, so
                // the padding shrink on open cannot shift the
                // backdrop's start origin mid-transition.
                val bounds = contentBounds
                if (bounds != null) {
                    frozenStartRect = floatArrayOf(
                        bounds.left + (geo.cx - geo.coverW / 2f),
                        bounds.top + geo.top,
                        geo.coverW,
                        geo.coverH
                    )
                }
            }
        }
        val detailActive = selected != null || detailClosing
        val effectiveGeo = if (detailActive) frozenGeo ?: geo else geo
        val effectiveAreaH = if (detailActive) frozenAreaH ?: areaH else areaH
        // Pixels of drag per game: about half a cover, so the row moves under the finger.
        val dragPerGame = effectiveGeo.coverW * 0.45f
        val side = ceil(((wPx / 2f - effectiveGeo.firstOffset) / effectiveGeo.sideStep).toDouble()).toInt().coerceAtLeast(0) + 3
        val base by remember { derivedStateOf { position.value.roundToInt() } }
        val centered by remember { derivedStateOf { position.value.roundToInt().coerceIn(0, last) } }

        Column(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    contentBounds = it.boundsInRoot()
                    rootHeightPx = it.findRootCoordinates().size.height
                }
                // 0.5.9 jump fix: the carousel reaches alpha 0
                // by mid-transition (it used to linger at 3%,
                // ghosting covers and the caption through the
                // detail — the filmed double-exposure frame).
                .graphicsLayer {
                    if (!(glassFlow && (selected != null || detailClosing))) {
                        alpha = (1f - open.value / 0.55f).coerceIn(0f, 1f)
                    }
                }
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { effectiveAreaH.toDp() })
                    .graphicsLayer {
                        if (glassFlow && (selected != null || detailClosing)) {
                            val closing = detailClosing
                            val elapsed = if (closing) (1f - open.value) * 480f else open.value * 620f
                            val raw = if (closing) {
                                ((elapsed - 100f) / 340f).coerceIn(0f, 1f)
                            } else {
                                1f - (elapsed / 280f).coerceIn(0f, 1f)
                            }
                            val fade = GamesTabEase.transform(raw)
                            alpha = fade
                            translationX = (1f - fade) * 36f * flowScale * density.density
                        }
                    }
                    .focusRequester(carouselFocus)
                    .onFocusChanged { carouselFocused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (selected != null) return@onPreviewKeyEvent false
                        val down = e.type == KeyEventType.KeyDown
                        when (e.key) {
                            Key.DirectionLeft -> { if (down) goTo(target - 1, fast = e.nativeKeyEvent.repeatCount > 0); true }
                            Key.DirectionRight -> { if (down) goTo(target + 1, fast = e.nativeKeyEvent.repeatCount > 0); true }
                            // LB / RB are deliberately NOT handled here: they fall through to the activity and switch the top-level tabs.
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> {
                                if (down && e.nativeKeyEvent.repeatCount == 0) select(target); true
                            }
                            Key.ButtonY -> {
                                if (down && e.nativeKeyEvent.repeatCount == 0) {
                                    games.getOrNull(target)?.let(onOpenGameMenu)
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    // Bug 17: the carousel cannot hold focus
                    // behind its own detail.
                    .focusable(enabled = selected == null)
                    .pointerInput(last) {
                        val tracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = { tracker.resetTracking(); scope.launch { position.stop() } },
                            onHorizontalDrag = { change, dx ->
                                tracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                                scope.launch {
                                    position.snapTo((position.value - dx / dragPerGame).coerceIn(-0.45f, last + 0.45f))
                                }
                            },
                            onDragEnd = {
                                val v = -tracker.calculateVelocity().x / dragPerGame
                                val landing = (position.value + v * 0.32f).roundToInt().coerceIn(0, last)
                                target = landing
                                scope.launch {
                                    position.animateTo(
                                        landing.toFloat(),
                                        spring(dampingRatio = 0.88f, stiffness = 155f),
                                        initialVelocity = v
                                    )
                                }
                            },
                            onDragCancel = { goTo(position.value.roundToInt()) }
                        )
                    }
                    .pointerInput(last) {
                        // Right stick (StickNav synthesizes wheel scrolls) and mouse wheels step the row.
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.type == PointerEventType.Scroll) {
                                    val dy = ev.changes.firstOrNull()?.scrollDelta?.let { if (abs(it.y) > abs(it.x)) it.y else it.x } ?: 0f
                                    if (abs(dy) > 0.01f) goTo(target + if (dy > 0) 1 else -1, fast = true)
                                    ev.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                    .pointerInput(last) {
                        detectTapGestures(
                            onLongPress = {
                                games.getOrNull(target)?.let(onOpenGameMenu)
                            },
                            onTap = { tap ->
                            val rel = tap.x - effectiveGeo.cx
                            val p = position.value
                            if (abs(rel) <= effectiveGeo.coverW / 2f && abs(p - p.roundToInt()) < 0.2f) {
                                select(p.roundToInt().coerceIn(0, last))
                            } else {
                                val lo = (p.roundToInt() - side).coerceAtLeast(0)
                                val hi = (p.roundToInt() + side).coerceAtMost(last)
                                // Tap a side cover: flow that game to the front. Side covers
                                // overlap (the one nearer the centre on top), so the hit is the
                                // nearest-to-centre cover whose outer edge is past the tap.
                                val hw = effectiveGeo.coverW / 2f * kotlin.math.cos(Math.toRadians(SIDE_ANGLE.toDouble())).toFloat() * SIDE_SCALE * 1.15f
                                val right = rel >= 0f
                                val order = if (right) (lo..hi).filter { it - p > 0.5f } else (hi downTo lo).filter { it - p < -0.5f }
                                val hit = order.firstOrNull { i ->
                                    val c = effectiveGeo.centerX(i - p)
                                    if (right) c + hw >= rel else c - hw <= rel
                                } ?: order.lastOrNull()
                                if (hit != null) goTo(hit)
                            }
                            },
                        )
                    }
            ) {
                val lo = (base - side).coerceAtLeast(0)
                val hi = (base + side).coerceAtMost(last)
                for (i in lo..hi) {
                    // 0.5.9 jump fix: while a detail is open the
                    // backdrop art IS the selected cover (it
                    // starts at this exact rect), so the carousel
                    // copy is not drawn — one art instance, no
                    // duplicated cover mid-transition. It returns
                    // the frame the close finishes (selected
                    // clears at progress 0, art back at the rect).
                    if (detailActive && i == selected) continue
                    val game = games[i]
                    key(game.id) {
                        CoverFlowBox(
                            index = i,
                            game = game,
                            artworkPath = gameArtwork[game.id],
                            position = { position.value },
                            geo = effectiveGeo,
                            favorite = isFavorite(game),
                            showFocus = carouselFocused && i == centered,
                        )
                    }
                }
            }
            // Caption: the face-on game, and a scrubber across the whole library.
            val game = games[centered]
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 40.dp).graphicsLayer {
                    if (glassFlow && (selected != null || detailClosing)) {
                        val closing = detailClosing
                        val elapsed = if (closing) (1f - open.value) * 480f else open.value * 620f
                        if (closing) {
                            val u = ((elapsed - 160f) / 280f).coerceIn(0f, 1f)
                            alpha = GamesTabEase.transform(u)
                            translationY = (1f - GamesTabEase.transform(u)) * 12f * flowScale * density.density
                            translationX = 0f
                        } else {
                            val u = (elapsed / 180f).coerceIn(0f, 1f)
                            alpha = 1f - GamesTabEase.transform(u)
                            translationY = GamesTabEase.transform(u) * 12f * flowScale * density.density
                            translationX = 0f
                        }
                    } else {
                        alpha = 1f
                        translationY = 0f
                    }
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = game.title,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(tween(300, delayMillis = 65, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) +
                            androidx.compose.animation.slideInVertically(tween(300, delayMillis = 65, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) { it / 2 })
                            .togetherWith(androidx.compose.animation.fadeOut(tween(85)) + androidx.compose.animation.slideOutVertically(tween(85)) { -it / 2 })
                    },
                    label = "cover-title",
                ) { title ->
                    Text(
                        title,
                        style = riftTitle(28f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(2.dp))
                // HQ compat bottom line kept under the title,
                // beside the system/count line (no caption growth).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HqCompatBadge(game)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${game.system.label.uppercase()}  ·  ${centered + 1} / ${games.size}",
                        style = mono(13f, 500, OverclockedColors.TextMuted, spacingEm = 0.08f),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(6.dp))
                Canvas(Modifier.fillMaxWidth(0.42f).height(4.dp)) {
                    val r = size.height / 2f
                    drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
                    val frac = if (last == 0) 0f else (position.value / last).coerceIn(0f, 1f)
                    val thumbW = max(size.width / max(1, games.size) * 3f, 18.dp.toPx()).coerceAtMost(size.width)
                    val x = frac * (size.width - thumbW)
                    drawRoundRect(
                        if (carouselFocused) accent else accent.copy(alpha = 0.7f),
                        topLeft = Offset(x, 0f), size = Size(thumbW, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "A details   Y options",
                    style = mono(9.5f, 500, OverclockedColors.TextMuted.copy(alpha = 0.75f), spacingEm = 0.06f)
                )
            }
        }

        // ---- Detail: the cover slides left into the full-bleed
        // art treatment Chris approved Dec 19, 2026 (the old
        // Metroid Prime mockup): art runs the full screen height
        // on the left, covering the library header zone, and
        // fades out behind the floating metadata column. Browsing
        // and focus behavior above are untouched; only this
        // opened-game view changes.
        val sel = selected
        if (sel != null && glassFlow) {
            val game = games[sel]
            val topInsetPx = contentBounds?.top ?: 0f
            val leftInsetPx = contentBounds?.left ?: 0f
            val rootW = contentBounds?.let { leftInsetPx + it.width } ?: wPx
            val rootH = if (rootHeightPx > 0) rootHeightPx.toFloat() else hPx
            val backdropHost = LocalCoverDetailBackdrop.current
            SideEffect { backdropHost?.frame = null }
            Box(
                Modifier
                    .offset { IntOffset((-leftInsetPx).roundToInt(), (-topInsetPx).roundToInt()) }
                    .requiredSize(with(density) { rootW.toDp() }, with(density) { rootH.toDp() }),
            ) {
                GamesCoverFlowDetails(
                    model = CoverFlowDetailsModel(
                        game = game,
                        metadata = gameMetadata[game.id],
                        artworkPath = gameArtwork[game.id],
                        emulatorLabel = emulatorLabelFor(game),
                        favorite = isFavorite(game),
                        beaten = game.id in beatenGameIds,
                        playlists = playlists,
                        startRect = frozenStartRect,
                        progress = 0f,
                        progressProvider = { open.value },
                        closing = detailClosing,
                        settled = initiallySelected && !detailClosing,
                    ),
                    onLaunch = { onLaunchGame(game) },
                    onToggleFavorite = { onToggleFavorite(game) },
                    onToggleBeaten = { onToggleBeaten(game) },
                    onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, game) },
                    onCreatePlaylist = { name -> onCreatePlaylist(name, game) },
                    onOpenOptions = { onOpenGameMenu(game) },
                    onBack = { closeDetail() },
                    onWatch = { onFetchMetadata(game) },
                )
            }
        } else if (sel != null) {
            val game = games[sel]
            val p = open.value
            // True window insets of this content area, measured
            // above: LibraryScreen's 56dp/12dp detail padding is
            // only part of the inset — the app scaffold adds its
            // own, which is why the art used to stop short of
            // the bottom edge. The art end state is measured
            // against the whole window, so it truly runs
            // top-to-bottom; the carousel behind stays frozen.
            // Falls back to the padding values before the first
            // layout pass lands.
            val topInsetPx = contentBounds?.top ?: with(density) { 56.dp.toPx() }
            val bottomInsetPx = if (contentBounds != null && rootHeightPx > 0)
                (rootHeightPx - contentBounds!!.bottom).coerceAtLeast(0f)
            else with(density) { 12.dp.toPx() }
            val screenH = hPx + topInsetPx + bottomInsetPx
            val glassDetail = com.overclocked.launcher.ui.theme.isGlassTheme()
            val detailScale = min(wPx / 1920f, screenH / 1080f)
            val endW = if (glassDetail) 590f * detailScale else wPx * 0.41f
            val endH = if (glassDetail) 826f * detailScale else screenH
            val endTop = if (glassDetail) 112f * detailScale - topInsetPx else -topInsetPx
            val endLeft = if (glassDetail) 64f * detailScale - (contentBounds?.left ?: 0f) else 0f
            // The detail art starts exactly where the frozen
            // carousel cover sits and grows to the live end size.
            // 0.5.9 jump fix: the start rect comes from the
            // frame frozen before the open (window-root pixels),
            // converted back to this container's coordinates —
            // live bounds move when LibraryScreen shrinks the
            // padding on open, which shifted the art's origin
            // mid-transition.
            val frozen = frozenStartRect
            val startX = if (frozen != null) frozen[0] - (contentBounds?.left ?: 0f)
                else effectiveGeo.cx - effectiveGeo.coverW / 2f
            val startY = if (frozen != null) frozen[1] - topInsetPx else effectiveGeo.top
            val startW = frozen?.get(2) ?: effectiveGeo.coverW
            val startH = frozen?.get(3) ?: effectiveGeo.coverH
            val left = startX + (endLeft - startX) * p
            val topY = startY + (endTop - startY) * p
            val w = startW + (endW - startW) * p
            val h = startH + (endH - startH) * p
            // Dec 19 bottom-gap fix: the scrim and art render at
            // the window root now (see CoverDetailBackdropState)
            // so nothing between here and the window can clip
            // them short of the bottom edge. Cover Flow drives
            // the root host with the frozen cover's rect in root
            // coordinates; the host grows it to the full-height
            // treatment behind the dock and status bar. The
            // in-place Boxes below stay only as the render-test
            // fallback when no host is provided.
            val backdropHost = LocalCoverDetailBackdrop.current
            if (backdropHost != null) {
                SideEffect {
                    backdropHost.onScrimClick = { closeDetail() }
                    backdropHost.frame = CoverDetailBackdropFrame(
                        artworkPath = gameArtwork[game.id],
                        progress = p,
                        menuProgress = menuAnim.value,
                        startLeftPx = frozen?.get(0) ?: ((contentBounds?.left ?: 0f) + startX),
                        startTopPx = frozen?.get(1) ?: (topInsetPx + startY),
                        startWidthPx = startW,
                        startHeightPx = startH
                    )
                }
                // Transparent click-catcher where the scrim used
                // to draw: taps outside the panel still close the
                // detail and never reach the carousel behind it.
                // Taps on the art itself stay inert, exactly as
                // the in-place art's no-op click behaved before
                // the backdrop moved to the root host.
                val artRightState = rememberUpdatedState(left + w)
                Box(
                    Modifier
                        .offset { IntOffset(0, (-topInsetPx).roundToInt()) }
                        .requiredSize(with(density) { wPx.toDp() }, with(density) { screenH.toDp() })
                        .pointerInput(Unit) {
                            detectTapGestures { tap ->
                                if (tap.x > artRightState.value) closeDetail()
                            }
                        }
                )
            } else {
                // Tap outside (the scrim) returns to the carousel.
                Box(
                    Modifier
                        .offset { IntOffset(0, (-topInsetPx).roundToInt()) }
                        .requiredSize(with(density) { wPx.toDp() }, with(density) { screenH.toDp() })
                        .background(OverclockedColors.Background.copy(alpha = p))
                        .pointerInput(Unit) { detectTapGestures { closeDetail() } }
                )
                CoverFlowDetailArt(
                    artworkPath = gameArtwork[game.id],
                    progress = p,
                    menuProgress = menuAnim.value,
                    modifier = Modifier
                        .offset { IntOffset(left.roundToInt(), topY.roundToInt()) }
                        .requiredSize(with(density) { w.toDp() }, with(density) { h.toDp() })
                        .clipToBounds()
                )
            }
            // Floating metadata column: starts at 35.5% of the
            // screen width, inside the art's fade zone, and runs
            // from 9.5% off the top to detailBottomClearance off
            // the bottom (mockup top proportion; the bottom now
            // reaches into the reclaimed strip, Dec 19).
            val panelStart = with(density) { (726f * detailScale).toDp() }
            val panelEnd = with(density) { (wPx * 0.045f).toDp() }
            // The mockup's 9.5% top sits above this container's
            // top edge (the status-pill zone), so the column is
            // offset up into it rather than padded.
            // Dec 19: the column now runs to detailBottomClearance
            // above the screen's bottom edge (sized by
            // MainActivity so the hints clear the dock) instead
            // of stopping at 87.5% — the reclaimed bottom strip
            // goes to the scroll viewport, so more About and
            // Milestones text shows before scrolling. The panel
            // height is required explicitly because it extends
            // past this container's own bottom edge.
            val panelTopPx = screenH * 0.095f - topInsetPx
            val panelBottomMarginPx = with(density) { detailBottomClearance.toPx() }
            val panelHeightPx = (screenH - screenH * 0.095f - panelBottomMarginPx).coerceAtLeast(0f)
            CoverFlowDetailPanel(
                game = game,
                metadata = gameMetadata[game.id],
                emulatorLabel = emulatorLabelFor(game),
                playtimeMinutes = playtime["game:${game.id}"]?.totalMinutes ?: 0,
                artworkPath = gameArtwork[game.id],
                favorite = isFavorite(game),
                beaten = game.id in beatenGameIds,
                playlists = playlists,
                playtimeEntry = playtime["game:${game.id}"],
                driveMode = gameDriveModes[game.id],
                fanMode = gameFanModes[game.id],
                menuOpen = detailMenuOpen,
                menuProgress = menuAnim.value,
                onMenuOpenChange = { detailMenuOpen = it },
                onOpenGameMenu = onOpenGameMenu,
                gameMenuOpen = gameMenuOpen,
                onLaunch = { onLaunchGame(game) },
                onToggleFavorite = { onToggleFavorite(game) },
                onToggleBeaten = { onToggleBeaten(game) },
                onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, game) },
                onCreatePlaylist = { name -> onCreatePlaylist(name, game) },
                onDriveModeSelected = { mode -> onDriveModeSelected(game, mode) },
                onFanModeSelected = { mode -> onFanModeSelected(game, mode) },
                onChangeEmulator = { onChangeEmulator(game) },
                onPinGame = { onPinGame(game) },
                onHideGame = { hideGame(game) },
                onChangeArtwork = { onChangeArtwork(game) },
                onScrapeArtwork = { onScrapeArtwork(game) },
                onBrowseArtwork = { onBrowseArtwork(game) },
                onFetchMetadata = { onFetchMetadata(game) },
                onBack = { closeDetail() },
                modifier = Modifier
                    .offset { IntOffset(0, panelTopPx.roundToInt()) }
                    .padding(start = panelStart, end = panelEnd)
                    .fillMaxWidth()
                    .requiredHeight(with(density) { panelHeightPx.toDp() })
                    .graphicsLayer {
                        alpha = p
                        translationX = (1f - p) * 64.dp.toPx()
                    }
            )
            // Dec 19 layout diagnostics (bottom-gap fix): the
            // measured window geometry, logged once per open and
            // shown on the detail while COVERFLOW_LAYOUT_DEBUG
            // is on, so Chris's test screenshot settles whether
            // the root measurement or an ancestor clip caused
            // the gap. Remove with the flag once verified.
            LaunchedEffect(game.id) {
                Log.d(
                    "RiftCoverFlow",
                    "detail open rootH=$rootHeightPx contentTop=${contentBounds?.top} " +
                        "contentBottom=${contentBounds?.bottom} hPx=$hPx screenH=$screenH " +
                        "topInset=$topInsetPx bottomInset=$bottomInsetPx " +
                        "panelBottomMargin=$panelBottomMarginPx panelHeight=$panelHeightPx " +
                        "backdrop=${if (backdropHost != null) "host" else "inplace"}"
                )
            }
            if (COVERFLOW_LAYOUT_DEBUG) {
                Text(
                    "rootH $rootHeightPx · top ${contentBounds?.top?.roundToInt()} · " +
                        "bottom ${contentBounds?.bottom?.roundToInt()} · hPx ${hPx.roundToInt()} · " +
                        "screenH ${screenH.roundToInt()} · margin ${panelBottomMarginPx.roundToInt()}",
                    style = mono(9f, 500, Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset { IntOffset(0, bottomInsetPx.roundToInt()) }
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** One game in the carousel: its box art, flowed and turned by [position] in layout/draw only. */
@Composable
private fun CoverFlowBox(
    index: Int,
    game: GameEntry,
    artworkPath: String?,
    position: () -> Float,
    geo: CfGeo,
    favorite: Boolean,
    showFocus: Boolean = false,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val art = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val density = LocalDensity.current
    val coverWDp = with(density) { geo.coverW.toDp() }
    val coverHDp = with(density) { geo.coverH.toDp() }
    val reflHDp = with(density) { geo.reflH.toDp() }
    val totalH = geo.coverH + geo.reflH
    // Stacking: the nearer the centre, the higher. Changes only a few
    // times as a game passes, so it is a derived value (no per-frame
    // recomposition). Ties cannot overlap (they sit on opposite sides).
    val depth by remember(index) { derivedStateOf { (abs(index - position()) * 8f).roundToInt() } }
    Box(
        Modifier
            .zIndex(1000f - depth.toFloat())
            .offset { IntOffset((geo.cx - geo.coverW / 2f).roundToInt(), geo.top.roundToInt()) }
            .size(coverWDp, coverHDp + reflHDp)
            .graphicsLayer {
                val d = index - position()
                val e = geo.turn(d)
                val s = if (d >= 0f) 1f else -1f
                translationX = geo.centerX(d)
                // Covers on the right turn their face to the left (toward the centre), and vice versa.
                transformOrigin = TransformOrigin(0.5f, (geo.coverH / 2f) / totalH)
                rotationY = -s * e * SIDE_ANGLE
                val sc = 1f - (1f - SIDE_SCALE) * e
                scaleX = sc
                scaleY = sc
                cameraDistance = 10f * density.density
                // Fade the far ends out instead of popping at the screen edge.
                val far = abs(d) - 1f
                val edge = (geo.cx - geo.firstOffset) / geo.sideStep
                alpha = (1f - ((far - (edge - 1.2f)) / 1.2f).coerceIn(0f, 1f))
            }
    ) {
        Column {
            Box(Modifier.size(coverWDp, coverHDp).then(if (showFocus) Modifier.focusOutline() else Modifier)) {
                CoverFace(art = art, title = game.title, modifier = Modifier.fillMaxSize())
                // Shade: side covers are darker, as if further from the light.
                Canvas(Modifier.fillMaxSize()) {
                    val e = geo.turn(index - position())
                    if (e > 0.001f) drawRect(Color.Black.copy(alpha = SIDE_SHADE * e))
                }
                // HQ compat (Jan 1, Cover Flow only): dot + label
                // ON the cover art, glass chip — same as console.
                HqCompatBadge(
                    game,
                    onArt = true,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                )
                if (favorite) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(7.dp)
                            .background(accent, RoundedCornerShape(50))
                    )
                }
            }
            // Reflection: the cover flipped, fading out downward.
            if (art != null) {
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .size(coverWDp, reflHDp - 2.dp)
                        .clipToBounds()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = 0.30f }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    Image(
                        bitmap = art,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .requiredSize(coverWDp, coverHDp)
                            .align(Alignment.TopCenter)
                            .offset(y = (coverHDp - reflHDp + 2.dp) / 2)
                            .graphicsLayer { scaleY = -1f }
                    )
                }
            }
        }
    }
}

/** The front of the box: the full box art, fitted, on a dark card. */
@Composable
private fun CoverFace(art: ImageBitmap?, title: String, modifier: Modifier = Modifier) {
    val shape = com.overclocked.launcher.ui.theme.themeTileShape(6.dp)
    val cyber = com.overclocked.launcher.ui.theme.themeBaseId() == "cyber"
    Box(
        modifier
            .clip(shape)
            .then(if (cyber) Modifier.cyberGlitchSafe() else Modifier)
            .background(Color(0xFF16151B))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            Image(bitmap = art, contentDescription = title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                title, style = sans(13f, 800, OverclockedColors.TextPrimary),
                textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

/**
 * The spine. There is no spine art, so it is derived from the box art:
 * a narrow edge slice of the cover stretched to the spine, darkened,
 * with a hairline highlight on the edge facing the centre and the
 * title running down it (IBM Plex Mono, like a label).
 */
@Composable
internal fun CoverSpine(art: ImageBitmap?, spine: ImageBitmap?, title: String, favorite: Boolean, rightSide: () -> Boolean, height: Dp) {
    val accent = LocalAccentColor.current
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val dw = size.width.roundToInt()
            val dh = size.height.roundToInt()
            if (spine != null) {
                // B76: the real box spine. A landscape spine scan is turned upright; the image is
                // fitted to the tall-narrow face (full height, width centre-cropped when wider).
                val upright = spine.width <= spine.height
                val sw = if (upright) spine.width else spine.height
                val sh = if (upright) spine.height else spine.width
                val target = dw.toFloat() / dh
                val srcAspect = sw.toFloat() / sh
                // Only crop when the scan is wider than the face; a narrower one is stretched to fill.
                val cropW = if (srcAspect > target) (sh * target).roundToInt().coerceIn(1, sw) else sw
                val cropX = (sw - cropW) / 2
                if (upright) {
                    drawImage(spine, srcOffset = IntOffset(cropX, 0), srcSize = IntSize(cropW, sh), dstSize = IntSize(dw, dh))
                } else {
                    // Rotate the landscape scan 90 degrees to stand it up.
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
            } else if (art != null) {
                val sliceW = max(1, (art.width * SPINE_SLICE).roundToInt())
                val onRight = rightSide()
                // Right-hand games show their left edge (the edge facing the centre), and vice versa.
                val srcX = if (onRight) 0 else art.width - sliceW
                drawImage(
                    art,
                    srcOffset = IntOffset(srcX, 0),
                    srcSize = IntSize(sliceW, art.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(dw, dh)
                )
            } else {
                drawRect(Color(0xFF24232B))
            }
            // Darken + a soft cylinder shade across the spine (lighter over a real spine, which has its own print).
            val shade = if (spine != null) listOf(0.30f, 0.06f, 0.34f) else listOf(0.62f, 0.38f, 0.66f)
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black.copy(alpha = shade[0]), Color.Black.copy(alpha = shade[1]), Color.Black.copy(alpha = shade[2]))
                )
            )
            // Hairline edge highlight on the side facing the centre.
            val hx = if (rightSide()) 0.5f else size.width - 0.5f
            drawLine(Color.White.copy(alpha = 0.28f), Offset(hx, 0f), Offset(hx, size.height), strokeWidth = 1f)
        }
        if (spine == null) Text(
            title,
            style = mono(9f, 600, Color.White.copy(alpha = 0.82f), spacingEm = 0.06f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .requiredWidth(height - 28.dp)
                .graphicsLayer { rotationZ = 90f }
        )
        if (favorite) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(5.dp)
                    .background(accent, RoundedCornerShape(50))
            )
        }
    }
}

/** The full-bleed box art on the left of the detail view (decoded larger than the carousel's). */
@Composable
private fun CoverFlowDetailArt(artworkPath: String?, progress: Float, menuProgress: Float = 0f, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val small = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val large = rememberArtworkLoad(context, artworkPath, 1200).bitmap
    val art = large ?: small
    Box(
        modifier
            .clipToBounds()
            .consumeAllPointers(),
        contentAlignment = Alignment.Center
    ) {
        if (art == null) {
            Box(Modifier.fillMaxSize().background(Color(0xFF1C1B21)))
        }
        if (art != null) Image(
            bitmap = art, contentDescription = null,
            // Mockup crop: the art fills the full height, zoomed
            // like the old Metroid Prime frame (focal point a
            // little above centre), instead of letterboxing the
            // whole box.
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.56f),
            // Y-menu morph (mockup): the art pushes in slightly
            // and desaturates under the manage layer.
            colorFilter = ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(1f - 0.18f * menuProgress) }
            ),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                val s = 1f + 0.06f * menuProgress
                scaleX = s; scaleY = s
            }
        )
        // Vertical darkening, top and bottom (mockup overlay).
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.34f * progress),
                    0.26f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.50f * progress)
                )
            )
        )
        // Extra dim while the Y menu is up (mockup brightness .52).
        if (menuProgress > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f * menuProgress)))
        }
        // The art dissolves into the background on its right
        // side so the metadata floats over the fade with no
        // hard edge (mockup mask: opaque to ~52%, gone by 99%).
        // Fades in with the open transition so the travelling
        // cover still reads as a box at the start.
        // 0.5.9 seam fix: this gradient is drawn LAST, over
        // the vertical darkening and the Y-menu dim, and it
        // reaches the scrim colour before the art box ends.
        // It used to sit under the dim, so in the Y state the
        // art's right edge was dimmed below the scrim colour
        // and stepped visibly at the box edge — the bright
        // slit Chris filmed. Now the edge converges to the
        // exact scrim colour in both states.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0.46f to Color.Transparent,
                    0.86f to OverclockedColors.Background.copy(alpha = progress),
                    1f to OverclockedColors.Background.copy(alpha = progress)
                )
            )
        )
    }
}

/**
 * The floating metadata column of the detail view (approved
 * Dec 19, 2026 mockups): eyebrow, title, meta line, the
 * four-pill row (Launch / Favorite / Beaten / Playlist), then
 * one scroll column — gameplay video, About, Milestones —
 * and the A / B / Y hints. No card behind it; the art fades
 * out underneath. Pressing Y morphs the column in place over
 * the same art into the manage layer (performance chips +
 * manage grid) and B morphs back — the old Y sheet never
 * opens from here. The Dec 19 scroll semantics are
 * preserved: D-pad focus travels between controls first,
 * then up/down (and the right stick's wheel scrolls) move
 * the active scroll column, with no line caps.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun CoverFlowDetailPanel(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtimeMinutes: Int = 0,
    artworkPath: String? = null,
    favorite: Boolean,
    beaten: Boolean = false,
    playlists: List<Playlist> = emptyList(),
    playtimeEntry: PlaytimeEntry? = null,
    driveMode: ClusterTune.DriveMode? = null,
    fanMode: GameFanMode? = null,
    menuOpen: Boolean = false,
    menuProgress: Float = 0f,
    onMenuOpenChange: (Boolean) -> Unit = {},
    onOpenGameMenu: (GameEntry) -> Unit = {},
    gameMenuOpen: Boolean = false,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBeaten: () -> Unit = {},
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit = {},
    onFanModeSelected: (GameFanMode?) -> Unit = {},
    onChangeEmulator: () -> Unit = {},
    onPinGame: () -> Unit = {},
    onHideGame: () -> Unit = {},
    onChangeArtwork: () -> Unit = {},
    onScrapeArtwork: () -> Unit = {},
    onBrowseArtwork: () -> Unit = {},
    onFetchMetadata: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val launchFocus = remember { FocusRequester() }
    val firstChipFocus = remember { FocusRequester() }
    // Scroll fix: the About text scrolls, so D-pad up/down and the right stick reach the full description.
    val scrollState = rememberScrollState()
    val menuScrollState = rememberScrollState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    var viewportPx by remember { mutableIntStateOf(0) }
    var playlistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistName by remember(game.id) { mutableStateOf("") }
    // No pinned-state hook reaches this screen yet (the pin
    // action adds a home widget); the pill reflects this
    // session's tap. See the PR deviation list.
    var pinnedLocal by remember(game.id) { mutableStateOf(false) }
    val menuOpenState = androidx.compose.runtime.rememberUpdatedState(menuOpen)
    val m = menuProgress
    val slideDensity = androidx.compose.ui.platform.LocalDensity.current
    val detailSlidePx = with(slideDensity) { canvasPx(100f).toPx() }
    val optionsSlidePx = with(slideDensity) { canvasPx(120f).toPx() }

    var panelHasFocus by remember { mutableStateOf(false) }
    var menuHasFocus by remember { mutableStateOf(false) }
    val panelHasFocusState = androidx.compose.runtime.rememberUpdatedState(panelHasFocus)
    val menuHasFocusState = androidx.compose.runtime.rememberUpdatedState(menuHasFocus)

    suspend fun requestDetailFocusRetrying(targetIsMenu: Boolean) {
        val requester = if (targetIsMenu) firstChipFocus else launchFocus
        repeat(20) {
            if (menuOpenState.value != targetIsMenu) return
            if (if (targetIsMenu) menuHasFocusState.value else (panelHasFocusState.value && !menuHasFocusState.value)) return
            runCatching { requester.requestFocus() }
            kotlinx.coroutines.delay(60)
        }
    }

    LaunchedEffect(game.id) {
        // Metadata comes from the existing aggregator (ScreenScraper first); fetch once when missing.
        if (metadata == null) onFetchMetadata()
        kotlinx.coroutines.delay(80)
        requestDetailFocusRetrying(targetIsMenu = menuOpenState.value)
    }
    LaunchedEffect(menuOpen) {
        // Land focus inside whichever layer is arriving: the
        // first performance chip in the Y menu, Launch back
        // in the detail.
        kotlinx.coroutines.delay(60)
        requestDetailFocusRetrying(targetIsMenu = menuOpen)
    }
    // Bug 19: focus self-heal. If focus leaves the panel while
    // the detail is open (dock rescue bypassing the exit trap,
    // a tap on non-focusable art), pull it back to the layer
    // owner and log the escape. Y itself no longer depends on
    // focus (activity counter), but D-pad travel does.
    LaunchedEffect(panelHasFocus, menuOpen, gameMenuOpen) {
        if (gameMenuOpen) return@LaunchedEffect
        if (!panelHasFocus) {
            kotlinx.coroutines.delay(140)
            if (!panelHasFocusState.value && !gameMenuOpen) {
                requestDetailFocusRetrying(targetIsMenu = menuOpenState.value)
                RiftEditFocus.log("coverflow detail heal menuOpen=${menuOpenState.value}")
            }
        }
    }
    Column(
        modifier
            // 0.5.9 Y-after-scroll fix: trap focus inside the
            // panel (the ModalSurface pattern) so D-pad travel
            // can never escape to the carousel or dock behind
            // it — escaped focus was how scrolling killed Y.
            .focusProperties {
                exit = { if (gameMenuOpen) FocusRequester.Default else FocusRequester.Cancel }
                enter = {
                    if (gameMenuOpen) FocusRequester.Cancel
                    else if (menuOpenState.value) firstChipFocus
                    else launchFocus
                }
            }
            .focusGroup()
            .onFocusChanged { panelHasFocus = it.hasFocus }
            .consumeAllPointers()
            // Fix round (Chris's Odin test, Dec 19, 2026): the
            // right stick's wheel scrolls are dispatched at the
            // screen centre, so with the gameplay video card
            // present they landed on the video and the About
            // text stopped scrolling. Catch wheel events here,
            // on the panel itself (initial pass, before the
            // hit target sees them), and scroll the active
            // column directly. Every wheel event is consumed
            // while the detail is open so none can fall
            // through to the carousel behind it.
            .pointerInput(scrollState, menuScrollState) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Scroll) {
                            val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (dy != 0f) {
                                ev.changes.forEach { it.consume() }
                                val active = if (menuOpenState.value) menuScrollState else scrollState
                                scrollScope.launch { active.scrollBy(dy * 120f) }
                            }
                        }
                    }
                }
            }
            .onPreviewKeyEvent { e ->
                val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                val key = e.key
                when {
                    // R2 Bug 1 (Dec 20): ONE toggle path. While
                    // focus is inside this panel, the preview
                    // handler toggles the manage layer itself
                    // and consumes the key — consuming here is
                    // what starved the activity counter in the
                    // #172 build (the counter only increments
                    // when the focused view declines the key,
                    // so Y died whenever focus was in the
                    // panel, the normal case). When focus is
                    // OUTSIDE the panel this handler never runs,
                    // the key falls through to the activity,
                    // and the counter effect toggles instead.
                    // Exactly one of the two paths can fire per
                    // press, so no double-toggle.
                    down && key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        onOpenGameMenu(game)
                        true
                    }
                    down && key == Key.ButtonB -> {
                        when {
                            playlistOpen -> playlistOpen = false
                            menuOpen -> onMenuOpenChange(false)
                            else -> onBack()
                        }
                        true
                    }
                    key == androidx.compose.ui.input.key.Key.DirectionDown ||
                        key == androidx.compose.ui.input.key.Key.DirectionUp -> {
                        val forward = key == androidx.compose.ui.input.key.Key.DirectionDown
                        val active = if (menuOpen) menuScrollState else scrollState
                        val canScroll = if (forward) active.canScrollForward else active.canScrollBackward
                        // Let D-pad focus travel between controls first; only once focus has
                        // nowhere left to go in that direction does up/down scroll the column.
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
    ) {
        if (m <= 0.5f) {
            Text(
                "${game.system.label.uppercase()}  ·  ${emulatorLabel.uppercase()}",
                style = mono(11f, 600, accent, spacingEm = 0.18f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.dp))
        }
        Text(
            game.title,
            style = riftTitle(if (m > 0.5f) 42f else 30f, 700, OverclockedColors.TextPrimary, lineHeight = 1.05f),
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        // Meta line + button row collapse away as the Y menu
        // morphs in (mockup: meta fades, the row folds up).
        AnimatedVisibility(
            visible = !menuOpen,
            enter = fadeIn(tween(450, easing = FastOutSlowInEasing)) +
                expandVertically(tween(550, easing = CfMorphEasing)),
            exit = fadeOut(tween(400, easing = FastOutSlowInEasing)) +
                shrinkVertically(tween(550, easing = CfMorphEasing))
        ) {
            Column {
                // Meta line: year and playtime bold, the rest muted
                // (mockup: "2010 · Microsoft · Adventure / Survival
                // Horror · 1" / "2002 · Retro Studios · 11h played").
                val year = metadata?.releaseYear?.toString() ?: metadata?.releaseDate?.take(4)
                val playedLabel = when {
                    playtimeMinutes >= 60 -> "${playtimeMinutes / 60}h played"
                    playtimeMinutes > 0 -> "${playtimeMinutes}m played"
                    else -> null
                }
                val metaParts = listOfNotNull(
                    year?.let { it to true },
                    metadata?.developer?.let { it to false },
                    (metadata?.genres?.takeIf { it.isNotEmpty() }?.take(2)?.joinToString(", ") ?: metadata?.genre)?.let { it to false },
                    metadata?.players?.let { it to false },
                    playedLabel?.let { it to true },
                    // R2 Bug 17: folded DLC/update presence.
                    if (game.dlcCount > 0) {
                        "DLC · ${game.dlcTitles.joinToString(", ").ifEmpty { "${game.dlcCount} pack${if (game.dlcCount == 1) "" else "s"}" }}" to true
                    } else null,
                    if (game.hasUpdate) "Update installed" to true else null
                )
                if (metaParts.isNotEmpty()) {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        buildAnnotatedString {
                            metaParts.forEachIndexed { i, (part, bold) ->
                                if (i > 0) withStyle(SpanStyle(color = OverclockedColors.TextMuted)) { append("  ·  ") }
                                if (bold) withStyle(SpanStyle(color = OverclockedColors.TextPrimary, fontWeight = FontWeight.W800)) { append(part) }
                                else append(part)
                            }
                        },
                        style = sans(13f, 600, OverclockedColors.TextMuted), maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(18.dp))
                val inAnyPlaylist = playlists.any { game.id in it.gameIds }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .focusRequester(launchFocus)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent)
                            .focusOutline()
                            .clickable(onClick = onLaunch)
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Launch", style = sans(14f, 800, Color.White))
                    }
                    DetailPill(
                        label = if (favorite) "Favorited" else "Favorite",
                        icon = { tint -> Icon(Icons.Filled.Star, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
                        pressed = favorite,
                        onClick = onToggleFavorite
                    )
                    DetailPill(
                        label = "Beaten",
                        icon = { tint -> Icon(CcIcons.Check, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
                        pressed = beaten,
                        onClick = onToggleBeaten
                    )
                    DetailPill(
                        label = "Playlist",
                        icon = { tint -> Icon(CcIcons.ListIcon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
                        pressed = inAnyPlaylist,
                        onClick = { playlistOpen = !playlistOpen }
                    )
                }
                // Playlist picker (the pill's real action: Rift
                // playlists are a list, so the pill opens the
                // picker instead of toggling one list).
                AnimatedVisibility(
                    visible = playlistOpen,
                    enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        expandVertically(tween(280, easing = CfMorphEasing)),
                    exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        shrinkVertically(tween(240, easing = CfMorphEasing))
                ) {
                    Column(
                        Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .background(Color(0xFF14141C).copy(alpha = 0.78f), RoundedCornerShape(12.dp))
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
                                    .focusOutline()
                                    .clickable {
                                        if (!inPlaylist) onAddToPlaylist(playlist.id)
                                        playlistOpen = false
                                    }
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
                                        onValueChange = { newPlaylistName = it },
                                        label = "Playlist name"
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (newPlaylistName.isNotBlank()) accent else Color.White.copy(alpha = 0.08f))
                                        .focusOutline()
                                        .clickable {
                                            if (newPlaylistName.isNotBlank()) {
                                                onCreatePlaylist(newPlaylistName.trim())
                                                newPlaylistName = ""
                                                newPlaylistOpen = false
                                                playlistOpen = false
                                            }
                                        }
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
                                    .focusOutline()
                                    .clickable { newPlaylistOpen = true }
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
        Spacer(Modifier.height(18.dp))
        // The swappable body: detail scroll (video -> About ->
        // Milestones) cross-slides with the Y menu over the
        // same art (mockup morph, .55s cubic-bezier).
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (!menuOpen || m < 1f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusProperties {
                            enter = { if (menuOpenState.value) FocusRequester.Cancel else FocusRequester.Default }
                            exit = { if (!menuOpenState.value) FocusRequester.Cancel else FocusRequester.Default }
                        }
                        .focusGroup()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = 1f - m
                            translationX = -detailSlidePx * m
                        }
                ) {
                    DetailScrollBody(
                        game = game,
                        metadata = metadata,
                        playtimeEntry = playtimeEntry,
                        playtimeMinutes = playtimeMinutes,
                        artworkPath = artworkPath,
                        scrollState = scrollState,
                        onViewport = { viewportPx = it }
                    )
                }
            }
            if (menuOpen || m > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusProperties {
                            enter = { if (!menuOpenState.value) FocusRequester.Cancel else firstChipFocus }
                            exit = { if (menuOpenState.value) FocusRequester.Cancel else FocusRequester.Default }
                        }
                        .focusGroup()
                        .onFocusChanged { menuHasFocus = it.hasFocus }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = m
                            translationX = optionsSlidePx * (1f - m)
                        }
                ) {
                    DetailYMenu(
                        emulatorLabel = emulatorLabel,
                        driveMode = driveMode,
                        fanMode = fanMode,
                        pinned = pinnedLocal,
                        menuProgress = m,
                        firstChipFocus = firstChipFocus,
                        scrollState = menuScrollState,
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
            // Scrollbar + bottom fade for whichever column is
            // active (mockup: thin accent thumb, soft fade).
            val activeState = if (menuOpen) menuScrollState else scrollState
            if (activeState.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, OverclockedColors.Background)
                            )
                        )
                )
            }
            if (activeState.maxValue > 0 && viewportPx > 0) {
                val density = LocalDensity.current
                val viewportDp = with(density) { viewportPx.toDp() }
                val thumbFraction = viewportPx.toFloat() / (viewportPx + activeState.maxValue)
                val thumbHeight = (viewportDp * thumbFraction).coerceAtLeast(24.dp)
                val thumbOffset = (viewportDp - thumbHeight) * (activeState.value.toFloat() / activeState.maxValue)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = thumbOffset)
                        .width(3.dp)
                        .height(thumbHeight)
                        .background(accent.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                )
            }
        }
        ModalHints(
            if (menuOpen) listOf(
                ControllerHint("A", "Select", MenuSheetColors.Green),
                ControllerHint("B", "Back to detail", OverclockedColors.Bad),
                ControllerHint("Y", "Close options", Color(0xFFF2D38A))
            ) else listOf(
                ControllerHint("A", "Launch", MenuSheetColors.Green),
                ControllerHint("B", "Back to Cover Flow", OverclockedColors.Bad),
                ControllerHint("Y", "Options", Color(0xFFF2D38A))
            ),
            Modifier.padding(top = 8.dp)
        )
    }
}

/** The mockup's morph easing: cubic-bezier(.22, .9, .28, 1). */
private val CfMorphEasing = CubicBezierEasing(0.22f, 0.9f, 0.28f, 1f)

/** One glass pill of the detail button row (Favorite's exact styling; pressed = accent-tinted). */
@Composable
private fun DetailPill(
    label: String,
    icon: @Composable (Color) -> Unit,
    pressed: Boolean,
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
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon(if (pressed) lightAccent else OverclockedColors.TextMuted)
        Spacer(Modifier.width(6.dp))
        Text(label, style = sans(16f, 700, if (pressed || focused) accent else OverclockedColors.TextPrimary))
    }
}

/** The detail scroll column: gameplay video, About, then Milestones in the same scroll. */
@Composable
private fun DetailScrollBody(
    game: GameEntry,
    metadata: GameMetadata?,
    playtimeEntry: PlaytimeEntry?,
    playtimeMinutes: Int,
    artworkPath: String?,
    scrollState: androidx.compose.foundation.ScrollState,
    onViewport: (Int) -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    // Gameplay video card (ScreenScraper mp4 snap), muted
    // and looping, carried over from the old mockup. YouTube
    // links (IGDB) are not inline. The card only exists
    // when a real video does — no fake placeholder.
    val video = metadata?.videoUrl?.takeIf { !it.contains("youtube.com") && !it.contains("youtu.be") }
    val description = metadata?.description
    val aboutText = when {
        description != null -> description
        metadata == null -> "Fetching details from ScreenScraper..."
        else -> "No description yet. Add a ScreenScraper login in Settings, Metadata sources, to fetch one."
    }
    val milestones = remember(game.id, playtimeEntry) { Milestones.forGame(playtimeEntry, game.title) }
    val next = milestones.firstOrNull { !it.unlocked }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Fix round (Chris's Odin test, Dec 19, 2026): the
        // video card is capped so it can never crowd out the
        // text below it; it now scrolls with the column.
        val videoH = if (video != null) (maxWidth * 9f / 16f).coerceAtMost(maxHeight * 0.52f) else 0.dp
        Column(
            Modifier
                .fillMaxSize()
                .onSizeChanged { onViewport(it.height) }
                .verticalScroll(scrollState)
                .padding(end = 14.dp)
        ) {
            if (video != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(videoH)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1C1B21))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                ) {
                    val fallback = rememberArtworkLoad(LocalContext.current, artworkPath, 512).bitmap
                    if (fallback != null) {
                        Image(fallback, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    GamePreviewVideo(
                        url = video,
                        gameId = game.id,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Bottom shade + label, as mocked. No play
                    // glyph: the preview autoplays muted on a
                    // loop, so a play button would promise a
                    // tap target that does not exist.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
                    Text(
                        "GAMEPLAY VIDEO",
                        style = mono(10f, 600, Color.White.copy(alpha = 0.85f), spacingEm = 0.2f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
            // HQ compat (Jan 1): how it runs + expandable
            // recommended settings, above About.
            HqCompatDetailSection(game)
            Spacer(Modifier.height(14.dp))
            Text("ABOUT", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
            Spacer(Modifier.height(7.dp))
            Text(
                aboutText,
                style = sans(13.5f, 500, OverclockedColors.TextPrimary.copy(alpha = 0.92f), lineHeight = 1.6f),
            )
            // Milestones live in the same scroll, below About
            // (Chris, Dec 19): scroll past About to reach them.
            Spacer(Modifier.height(22.dp))
            Text(
                buildAnnotatedString {
                    append("MILESTONES")
                    next?.let {
                        withStyle(SpanStyle(color = accent)) { append("  ·  NEXT AT ${milestoneNextLabel(it)}") }
                    }
                },
                style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f)
            )
            Spacer(Modifier.height(8.dp))
            // Summary card: playtime + progress to next.
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14141C).copy(alpha = 0.60f), RoundedCornerShape(12.dp))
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
                            if (isNext) accent.copy(alpha = 0.10f) else Color(0xFF14141C).copy(alpha = 0.45f),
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
            Spacer(Modifier.height(22.dp))
        }
    }
}

/** "NEXT AT" label for the next per-game milestone, in its own unit. */
private fun milestoneNextLabel(state: Milestones.State): String = when (state.def.kind) {
    Milestones.Kind.MINUTES_ONE_GAME, Milestones.Kind.LONGEST_SESSION_ONE_GAME -> {
        val hours = state.def.threshold / 60f
        if (hours % 1f == 0f) "${hours.toInt()}H" else "${(hours * 10).roundToInt() / 10f}H"
    }
    Milestones.Kind.SESSIONS_ONE_GAME -> "${state.def.threshold} SESSIONS"
    else -> state.remainingText.uppercase().ifBlank { state.def.title.uppercase() }
}

/** The Y manage layer: performance chips + manage grid over the same art. */
@Composable
private fun DetailYMenu(
    emulatorLabel: String,
    driveMode: ClusterTune.DriveMode?,
    fanMode: GameFanMode?,
    pinned: Boolean,
    menuProgress: Float,
    firstChipFocus: FocusRequester,
    scrollState: androidx.compose.foundation.ScrollState,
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
    val group2 = ((menuProgress - 0.15f) / 0.85f).coerceIn(0f, 1f)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(end = 14.dp)
    ) {
        Text(
            buildAnnotatedString {
                append("PERFORMANCE  ·  ")
                withStyle(SpanStyle(color = accent)) { append("PROFILE") }
            },
            style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f)
        )
        Spacer(Modifier.height(10.dp))
        PerfChipRow(
            label = "Drive mode",
            sub = "CPU / GPU profile",
            options = listOf("Default" to null) + ClusterTune.DriveMode.entries.map { it.label to it },
            selected = driveMode,
            firstFocus = firstChipFocus,
            onSelect = onDriveModeSelected
        )
        PerfChipRow(
            label = "Fan mode",
            sub = "Cooling profile",
            options = listOf("Global" to null) + GameFanMode.entries.map { it.label to it },
            selected = fanMode,
            firstFocus = null,
            onSelect = onFanModeSelected
        )
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.graphicsLayer {
                alpha = group2
                translationX = 26.dp.toPx() * (1f - group2)
            }
        ) {
            Text("MANAGE", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
            Spacer(Modifier.height(10.dp))
            val rows = listOf(
                ManageRowData(CcIcons.Hz, "Change emulator", emulatorLabel, false, onChangeEmulator),
                ManageRowData(CcIcons.Pin, "Pin to home", if (pinned) "Pinned" else "Off", false, onPinGame),
                ManageRowData(CcIcons.ImageIcon, "Change artwork", null, false, onChangeArtwork),
                ManageRowData(Icons.Filled.Search, "Scrape artwork", null, false, onScrapeArtwork),
                ManageRowData(CcIcons.GridIcon, "Browse artwork", null, false, onBrowseArtwork),
                ManageRowData(CcIcons.EyeOff, "Hide", null, true, onHideGame)
            )
            rows.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    pair.forEach { row ->
                        ManageRow(row, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private class ManageRowData(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val value: String?,
    val danger: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun ManageRow(data: ManageRowData, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    var focused by remember { mutableStateOf(false) }
    val dangerColor = Color(0xFFF0A49C)
    Row(
        modifier
            .background(if (focused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .drawBehind {
                if (focused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                drawLine(Color.White.copy(alpha = 0.08f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height))
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = data.onClick)
            .padding(horizontal = 13.dp, vertical = 16.dp),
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
            style = sans(14f, 500, if (data.danger) dangerColor else OverclockedColors.TextPrimary),
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (data.value != null) {
            Text(data.value, style = sans(14f, 700, accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Icon(CcIcons.ChevRight, contentDescription = null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(15.dp))
        }
    }
}

/** One performance row: label + right-aligned option chips (mockup chip language). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> PerfChipRow(
    label: String,
    sub: String,
    options: List<Pair<String, T?>>,
    selected: T?,
    firstFocus: FocusRequester?,
    onSelect: (T?) -> Unit
) {
    val accent = LocalAccentColor.current
    val lightAccent = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    var rowFocused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .background(if (rowFocused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .drawBehind {
                if (rowFocused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                drawLine(Color.White.copy(alpha = 0.08f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height))
            }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = sans(16f, 700, OverclockedColors.TextPrimary), maxLines = 1)
            Text(sub, style = sans(12f, 500, OverclockedColors.TextMuted), maxLines = 1)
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
                        .onFocusChanged { focused = it.isFocused }
                        .focusOutline()
                        .clickable { onSelect(value) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .drawBehind {
                            if (isSelected) {
                                drawRect(
                                    accent,
                                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 3.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()),
                                )
                            }
                        }
                ) {
                    Text(
                        text,
                        style = sans(13f, 600, if (isSelected) lightAccent else OverclockedColors.TextPrimary.copy(alpha = 0.85f)),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}
