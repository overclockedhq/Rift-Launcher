package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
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
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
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
private const val SIDE_ANGLE = 62f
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

@Composable
fun CoverFlowLibrary(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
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
    modifier: Modifier = Modifier,
    onYPressGame: (GameEntry) -> Unit = {},
    /** Dec 12 takeover: reports when a game's detail is open so the library header can hide. */
    onDetailOpenChanged: (Boolean) -> Unit = {},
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
    val position = remember { Animatable(initialPosition ?: start.toFloat()) }
    var target by remember { mutableIntStateOf(start) }
    var selected by remember { mutableStateOf<Int?>(if (initiallySelected) start else null) }
    val open = remember { Animatable(if (initiallySelected) 1f else 0f) }
    LaunchedEffect(selected != null) { onDetailOpenChanged(selected != null) }
    val carouselFocus = remember { FocusRequester() }
    var carouselFocused by remember { mutableStateOf(false) }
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
                spring(dampingRatio = 0.86f, stiffness = if (fast) 520f else 260f)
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
            selected = index
            open.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    fun closeDetail() {
        scope.launch {
            open.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            selected = null
            kotlinx.coroutines.delay(30)
            runCatching { carouselFocus.requestFocus() }
        }
    }
    BackHandler(enabled = selected != null) { closeDetail() }
    // Fix round (Chris's Odin test, Dec 19, 2026): the detail's
    // full-bleed math used to assume LibraryScreen's 56dp/12dp
    // padding was the whole inset story, but the app scaffold
    // insets this view further, so the art and scrim stopped
    // short of the screen's bottom edge (the carousel showed
    // through below). Measure the content area's true position
    // in the window and derive the insets from that instead.
    var contentBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var rootHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        // B77: a tighter caption and a shorter reflection give the covers more of the
        // height (the caption sits just above the dock now, see LibraryScreen).
        val captionPx = with(density) { 58.dp.toPx() }
        val areaH = (hPx - captionPx).coerceAtLeast(with(density) { 160.dp.toPx() })
        // Cover + its reflection fit the area; the cover never takes more than ~40% of the width.
        val coverH = min(areaH / 1.07f, wPx * 0.40f / 0.72f)
        val coverW = coverH * 0.72f
        val geo = CfGeo(
            cx = wPx / 2f,
            top = (areaH - coverH * 1.06f).coerceAtLeast(0f) / 2f,
            coverW = coverW, coverH = coverH,
            firstOffset = coverW * 0.80f,
            sideStep = coverW * 0.24f,
            reflH = coverH * 0.06f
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
            if (selected == null && open.value == 0f) {
                frozenGeo = geo
                frozenAreaH = areaH
            }
        }
        val detailActive = selected != null || open.value > 0f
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
                .graphicsLayer { alpha = 1f - 0.97f * open.value }
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { effectiveAreaH.toDp() })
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
                                if (down && e.nativeKeyEvent.repeatCount == 0) games.getOrNull(target)?.let(onYPressGame); true
                            }
                            else -> false
                        }
                    }
                    .focusable()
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
                                        spring(dampingRatio = 0.88f, stiffness = 180f),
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
                        detectTapGestures { tap ->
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
                        }
                    }
            ) {
                val lo = (base - side).coerceAtLeast(0)
                val hi = (base + side).coerceAtMost(last)
                for (i in lo..hi) {
                    val game = games[i]
                    key(game.id) {
                        CoverFlowBox(
                            index = i,
                            game = game,
                            artworkPath = gameArtwork[game.id],
                            position = { position.value },
                            geo = effectiveGeo,
                            favorite = isFavorite(game),
                        )
                    }
                }
            }
            // Caption: the face-on game, and a scrubber across the whole library.
            val game = games[centered]
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    game.title,
                    style = riftTitle(18f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${game.system.label.uppercase()}  ·  ${centered + 1} / ${games.size}",
                    style = mono(10.5f, 500, OverclockedColors.TextMuted, spacingEm = 0.08f),
                    maxLines = 1
                )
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
        if (sel != null) {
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
            val endW = wPx * 0.41f
            val endH = screenH
            val endTop = -topInsetPx
            // The detail art starts exactly where the frozen
            // carousel cover sits and grows to the live end size.
            val startX = effectiveGeo.cx - effectiveGeo.coverW / 2f
            val left = startX + (0f - startX) * p
            val topY = effectiveGeo.top + (endTop - effectiveGeo.top) * p
            val w = effectiveGeo.coverW + (endW - effectiveGeo.coverW) * p
            val h = effectiveGeo.coverH + (endH - effectiveGeo.coverH) * p
            // Tap outside (the scrim) returns to the carousel.
            Box(
                Modifier
                    .offset { IntOffset(0, (-topInsetPx).roundToInt()) }
                    .requiredSize(with(density) { wPx.toDp() }, with(density) { screenH.toDp() })
                    .background(OverclockedColors.Background.copy(alpha = p))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { closeDetail() }
            )
            CoverFlowDetailArt(
                artworkPath = gameArtwork[game.id],
                progress = p,
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), topY.roundToInt()) }
                    .requiredSize(with(density) { w.toDp() }, with(density) { h.toDp() })
            )
            // Floating metadata column: starts at 35.5% of the
            // screen width, inside the art's fade zone, and runs
            // 9.5% from the top to 12.5% from the bottom (mockup
            // proportions, converted from screen fractions).
            val panelStart = with(density) { (wPx * 0.355f).toDp() }
            val panelEnd = with(density) { (wPx * 0.045f).toDp() }
            // The mockup's 9.5% top sits above this container's
            // top edge (the status-pill zone), so the column is
            // offset up into it rather than padded; the bottom
            // padding then lands the hints at 87.5% of the screen.
            val panelTopPx = screenH * 0.095f - topInsetPx
            val panelBottomPx = (hPx + panelTopPx) - (screenH * 0.875f - topInsetPx)
            val panelBottom = with(density) { panelBottomPx.coerceAtLeast(0f).toDp() }
            CoverFlowDetailPanel(
                game = game,
                metadata = gameMetadata[game.id],
                emulatorLabel = emulatorLabelFor(game),
                playtimeMinutes = playtime["game:${game.id}"]?.totalMinutes ?: 0,
                favorite = isFavorite(game),
                onLaunch = { onLaunchGame(game) },
                onToggleFavorite = { onToggleFavorite(game) },
                onFetchMetadata = { onFetchMetadata(game) },
                onOptions = { onYPressGame(game) },
                onBack = { closeDetail() },
                modifier = Modifier
                    .offset { IntOffset(0, panelTopPx.roundToInt()) }
                    .padding(start = panelStart, end = panelEnd, bottom = panelBottom)
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = p
                        translationX = (1f - p) * 64.dp.toPx()
                    }
            )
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
            Box(Modifier.size(coverWDp, coverHDp)) {
                CoverFace(art = art, title = game.title, modifier = Modifier.fillMaxSize())
                // Shade: side covers are darker, as if further from the light.
                Canvas(Modifier.fillMaxSize()) {
                    val e = geo.turn(index - position())
                    if (e > 0.001f) drawRect(Color.Black.copy(alpha = SIDE_SHADE * e))
                }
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
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .clip(shape)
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
private fun CoverFlowDetailArt(artworkPath: String?, progress: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val small = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val large = rememberArtworkLoad(context, artworkPath, 1200).bitmap
    val art = large ?: small
    Box(
        modifier
            .background(Color(0xFF16151B))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center
    ) {
        if (art != null) Image(
            bitmap = art, contentDescription = null,
            // Mockup crop: the art fills the full height, zoomed
            // like the old Metroid Prime frame (focal point a
            // little above centre), instead of letterboxing the
            // whole box.
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.56f),
            modifier = Modifier.fillMaxSize()
        )
        // The art dissolves into the background on its right
        // side so the metadata floats over the fade with no
        // hard edge (mockup mask: opaque to ~52%, gone by 99%).
        // Fades in with the open transition so the travelling
        // cover still reads as a box at the start.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0.52f to Color.Transparent,
                    0.99f to OverclockedColors.Background.copy(alpha = progress)
                )
            )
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
    }
}

/**
 * The floating metadata column of the detail view (approved
 * Dec 19, 2026 mockup): eyebrow, title, meta line, Launch /
 * Favorite, the gameplay video card, a scrollable About, and
 * the A / B / Y hints — no card behind it; the art fades out
 * underneath. The Dec 19 scroll fix is preserved: D-pad focus
 * travels between controls first, then up/down (and the right
 * stick's wheel scrolls) move the About text, with no line cap.
 */
@Composable
internal fun CoverFlowDetailPanel(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtimeMinutes: Int = 0,
    favorite: Boolean,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFetchMetadata: () -> Unit,
    onOptions: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
        val launchFocus = remember { FocusRequester() }
    // Scroll fix: the About text scrolls, so D-pad up/down and the right stick reach the full description.
    val scrollState = rememberScrollState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    var aboutViewportPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(game.id) {
        // Metadata comes from the existing aggregator (ScreenScraper first); fetch once when missing.
        if (metadata == null) onFetchMetadata()
        kotlinx.coroutines.delay(120)
        runCatching { launchFocus.requestFocus() }
    }
    Column(
        modifier
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            // Fix round (Chris's Odin test, Dec 19, 2026): the
            // right stick's wheel scrolls are dispatched at the
            // screen centre, so with the gameplay video card
            // present they landed on the video and the About
            // text stopped scrolling. Catch wheel events here,
            // on the panel itself (initial pass, before the
            // hit target sees them), and scroll the About text
            // directly. Every wheel event is consumed while
            // the detail is open so none can fall through to
            // the carousel behind it.
            .pointerInput(scrollState) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Scroll) {
                            val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (dy != 0f) {
                                ev.changes.forEach { it.consume() }
                                scrollScope.launch { scrollState.scrollBy(dy * 120f) }
                            }
                        }
                    }
                }
            }
                        .onPreviewKeyEvent { e ->
                    val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                    val key = e.key
                    if (key == androidx.compose.ui.input.key.Key.DirectionDown || key == androidx.compose.ui.input.key.Key.DirectionUp) {
                        val forward = key == androidx.compose.ui.input.key.Key.DirectionDown
                        val canScroll = if (forward) scrollState.canScrollForward else scrollState.canScrollBackward
                        // Let D-pad focus travel between controls first; only once focus has
                        // nowhere left to go in that direction does up/down scroll the text.
                        val moved = down && focusManager.moveFocus(
                            if (forward) androidx.compose.ui.focus.FocusDirection.Down
                            else androidx.compose.ui.focus.FocusDirection.Up
                        )
                        if (moved) true
                        else if (canScroll) {
                            if (down) scrollScope.launch {
                                scrollState.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else false
                    } else if (down && key == Key.ButtonY) {
                        onOptions(); true
                    } else (e.type == KeyEventType.KeyDown && key == Key.ButtonB && run { onBack(); true })
                }
    ) {
        Text(
            "${game.system.label.uppercase()}  ·  ${emulatorLabel.uppercase()}",
            style = mono(11f, 600, accent, spacingEm = 0.18f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(5.dp))
        Text(game.title, style = riftTitle(30f, 800, OverclockedColors.TextPrimary, lineHeight = 1.05f), maxLines = 2, overflow = TextOverflow.Ellipsis)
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
            playedLabel?.let { it to true }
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .focusRequester(launchFocus)
                    .glow(accent.copy(alpha = 0.40f), 14.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
                    .clickable(onClick = onLaunch)
                    .focusOutline()
                    .padding(horizontal = 22.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Launch", style = sans(14f, 800, Color.White))
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, if (favorite) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleFavorite)
                    .focusOutline()
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Star, contentDescription = null,
                    tint = if (favorite) accent else OverclockedColors.TextMuted, modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (favorite) "Favorited" else "Favorite", style = sans(14f, 800, OverclockedColors.TextPrimary))
            }
        }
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
        Spacer(Modifier.height(18.dp))
        // Fix round (Chris's Odin test, Dec 19, 2026): the
        // video card used to size itself 16:9 at full column
        // width with no height budget, so on the Odin it
        // overflowed the column, overlapped the Launch /
        // Favorite row, and squeezed the About viewport away.
        // The card and the About text now share the space
        // below the buttons: the card takes at most 52% of it
        // (the player's zoom crop fills the shorter frame,
        // closer to the mockup's banner), and the About
        // scroll always keeps the rest.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val videoH = if (video != null) (maxWidth * 9f / 16f).coerceAtMost(maxHeight * 0.52f) else 0.dp
            Column(Modifier.fillMaxSize()) {
                if (video != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(videoH)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    ) {
                GamePreviewVideo(
                    url = video,
                    gameId = game.id,
                    modifier = Modifier.fillMaxSize()
                )
                // Bottom shade + label, as mocked. No play
                // glyph: the preview autoplays muted on a loop,
                // so a play button would promise a tap target
                // that does not exist.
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
                Text("ABOUT", style = mono(10.5f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f))
        Spacer(Modifier.height(7.dp))
        // About scrolls in place (Dec 19 scroll fix), with the
        // mockup's bottom fade and a thin accent scrollbar.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { aboutViewportPx = it.height }
                    .verticalScroll(scrollState)
                    .padding(end = 14.dp)
            ) {
                Text(
                    aboutText,
                    style = sans(13.5f, 500, OverclockedColors.TextPrimary.copy(alpha = 0.92f), lineHeight = 1.6f),
                )
                Spacer(Modifier.height(28.dp))
            }
            if (scrollState.canScrollForward) {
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
            if (scrollState.maxValue > 0 && aboutViewportPx > 0) {
                val density = LocalDensity.current
                val viewportDp = with(density) { aboutViewportPx.toDp() }
                val thumbFraction = aboutViewportPx.toFloat() / (aboutViewportPx + scrollState.maxValue)
                val thumbHeight = (viewportDp * thumbFraction).coerceAtLeast(24.dp)
                val thumbOffset = (viewportDp - thumbHeight) * (scrollState.value.toFloat() / scrollState.maxValue)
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
            }
        }
        ModalHints(
            listOf(
                ControllerHint("A", "Launch", MenuSheetColors.Green),
                ControllerHint("B", "Back to Cover Flow", OverclockedColors.Bad),
                ControllerHint("Y", "Options", Color(0xFFF2D38A))
            ),
            Modifier.padding(top = 8.dp)
        )
    }
}
