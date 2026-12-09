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
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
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
 * 0.5.0: Cover Flow, the whole game library as an iPod-style flip
 * carousel (the Games tab's second view, next to Console).
 *
 * - The selected game is always the one fully face-on. Every other
 *   game stands as a thin SPINE, stacked side by side.
 * - Each game is drawn as a box: a front face (the box art) and a
 *   spine face sharing one edge (the hinge). Scrolling turns the
 *   box on its Y axis (graphicsLayer rotationY + cameraDistance):
 *   the outgoing game turns to show its spine, the incoming game
 *   turns from spine to front cover.
 * - The rotation is driven CONTINUOUSLY by the scroll position (a
 *   float, in games), so it tracks the finger, a fling, the stick
 *   and the D-pad frame by frame, not just on the snap.
 * - No separate spine art exists anywhere, so the spine is an edge
 *   slice of the box art, darkened, with a hairline highlight on
 *   the edge facing the centre and the title running down it.
 * - Only the covers on screen are composed; the scroll position is
 *   read in layout/draw lambdas only, so scrolling never recomposes
 *   the row. Artwork comes through ArtworkLoader (memory LRU + the
 *   decoded-size cache).
 *
 * Selecting a game (tap, or A) never launches it: the cover slides
 * to the left into [CoverFlowDetail] (full box art), and the right
 * side shows Launch, Favorite, the ScreenScraper description and a
 * muted looping video preview. B / Back / a tap outside returns.
 */
private const val ROT_SIGN = 1f
private const val SPINE_SLICE = 0.11f

private class CfGeo(
    val cx: Float, val top: Float, val coverW: Float, val coverH: Float,
    val spineW: Float, val step: Float, val gap: Float, val reflH: Float
) {
    /** X of the hinge (the edge the front face and the spine share), relative to the centre. */
    fun hinge(d: Float): Float {
        val a = abs(d)
        val s = if (d >= 0f) 1f else -1f
        val t = min(a, 1f)
        val h = -coverW / 2f + t * (coverW + gap + spineW)
        return s * (h + max(0f, a - 1f) * step)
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
    isFavorite: (GameEntry) -> Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onToggleFavorite: (GameEntry) -> Unit,
    onFetchMetadata: (GameEntry) -> Unit,
    modifier: Modifier = Modifier,
    onYPressGame: (GameEntry) -> Unit = {},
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

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        // B76: a tighter caption and a shorter reflection leave the art most of the height.
        val captionPx = with(density) { 64.dp.toPx() }
        val areaH = (hPx - captionPx).coerceAtLeast(with(density) { 160.dp.toPx() })
        // Cover + its reflection fit the area; the cover never takes more than ~44% of the width.
        val coverH = min(areaH / 1.11f, wPx * 0.44f / 0.72f)
        val coverW = coverH * 0.72f
        val spineW = (coverW * 0.12f).coerceIn(with(density) { 16.dp.toPx() }, with(density) { 30.dp.toPx() })
        val geo = CfGeo(
            cx = wPx / 2f,
            top = (areaH - coverH * 1.09f).coerceAtLeast(0f) / 2f,
            coverW = coverW, coverH = coverH, spineW = spineW,
            step = spineW + with(density) { 3.dp.toPx() },
            gap = with(density) { 10.dp.toPx() },
            reflH = coverH * 0.09f
        )
        // Pixels of drag per game: about one spine, so the stack moves under the finger.
        val dragPerGame = geo.step * 1.6f
        val side = ceil(((wPx / 2f - coverW / 2f) / geo.step).toDouble()).toInt() + 2
        val base by remember { derivedStateOf { position.value.roundToInt() } }
        val centered by remember { derivedStateOf { position.value.roundToInt().coerceIn(0, last) } }

        Column(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - 0.92f * open.value }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { areaH.toDp() })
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
                            val rel = tap.x - geo.cx
                            val p = position.value
                            if (abs(rel) <= geo.coverW / 2f && abs(p - p.roundToInt()) < 0.2f) {
                                select(p.roundToInt().coerceIn(0, last))
                            } else {
                                // Tap a spine: turn that game to the front.
                                val lo = (p.roundToInt() - side).coerceAtLeast(0)
                                val hi = (p.roundToInt() + side).coerceAtMost(last)
                                val hit = (lo..hi).minByOrNull { i ->
                                    val d = i - p
                                    val center = geo.hinge(d) + if (d >= 0f) -geo.spineW / 2f else geo.spineW / 2f
                                    abs(center - rel)
                                }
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
                            spineUrl = gameMetadata[game.id]?.spineUrl,
                            spinePath = gameSpineArtwork[game.id],
                            position = { position.value },
                            geo = geo,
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
                    style = sans(18f, 800, OverclockedColors.TextPrimary),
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

        // ---- Detail: the cover slides left, the panel comes in from the right ----
        val sel = selected
        if (sel != null) {
            val game = games[sel]
            val p = open.value
            val padPx = with(density) { 24.dp.toPx() }
            val endH = hPx - padPx * 2f
            val endW = min(endH * 0.72f, wPx * 0.38f)
            val startX = geo.cx - geo.coverW / 2f
            val left = startX + (padPx - startX) * p
            val topY = geo.top + (padPx - geo.top) * p
            val w = geo.coverW + (endW - geo.coverW) * p
            val h = geo.coverH + (endH - geo.coverH) * p
            // Tap outside (the scrim) returns to the carousel.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f * p))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { closeDetail() }
            )
            CoverFlowDetailArt(
                artworkPath = gameArtwork[game.id],
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), topY.roundToInt()) }
                    .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            )
            val panelLeft = with(density) { (padPx + endW + padPx * 1.2f).toDp() }
            CoverFlowDetailPanel(
                game = game,
                metadata = gameMetadata[game.id],
                emulatorLabel = emulatorLabelFor(game),
                favorite = isFavorite(game),
                onLaunch = { onLaunchGame(game) },
                onToggleFavorite = { onToggleFavorite(game) },
                onFetchMetadata = { onFetchMetadata(game) },
                onBack = { closeDetail() },
                modifier = Modifier
                    .padding(start = panelLeft, end = 24.dp, top = 24.dp, bottom = 24.dp)
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = p
                        translationX = (1f - p) * 64.dp.toPx()
                    }
            )
        }
    }
}

/** One game in the carousel: front face + spine, turned by [position] in layout/draw only. */
@Composable
private fun CoverFlowBox(
    index: Int,
    game: GameEntry,
    artworkPath: String?,
    spineUrl: String?,
    spinePath: String?,
    position: () -> Float,
    geo: CfGeo,
    favorite: Boolean,
) {
    val context = LocalContext.current
    val art = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val chosenSpine = rememberArtworkLoad(context, spinePath, 512).bitmap
    // B76: the real ScreenScraper box spine (ScreenScraperDB/Spines) when there is one.
    val spineArt by produceState<ImageBitmap?>(null, spineUrl) {
        value = if (spineUrl == null) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SpineArt.bitmap(context, spineUrl, 512)?.asImageBitmap()
        }
    }
    val showFront by remember(index) { derivedStateOf { abs(index - position()) < 0.985f } }
    val showSpine by remember(index) { derivedStateOf { abs(index - position()) > 0.015f } }
    val density = LocalDensity.current
    val coverWDp = with(density) { geo.coverW.toDp() }
    val coverHDp = with(density) { geo.coverH.toDp() }
    val spineWDp = with(density) { geo.spineW.toDp() }
    val reflHDp = with(density) { geo.reflH.toDp() }
    val totalH = geo.coverH + geo.reflH
    // Stacking order changes only a few times as a game passes the
    // centre, so it is a derived value (no per-frame recomposition).
    val depth by remember(index) { derivedStateOf { (abs(index - position()) * 4f).roundToInt() } }
    if (showSpine) {
        Box(
            Modifier
                .zIndex(-depth.toFloat() - 0.5f)
                .offset {
                    val d = index - position()
                    val h = geo.hinge(d)
                    val x = if (d >= 0f) geo.cx + h - geo.spineW else geo.cx + h
                    IntOffset(x.roundToInt(), geo.top.roundToInt())
                }
                .size(spineWDp, coverHDp)
                .graphicsLayer {
                    val d = index - position()
                    val t = min(abs(d), 1f)
                    transformOrigin = TransformOrigin(if (d >= 0f) 1f else 0f, 0.5f)
                    rotationY = (if (d >= 0f) -1f else 1f) * (1f - t) * 90f * ROT_SIGN
                    cameraDistance = 14f * density.density
                    alpha = if (t < 0.02f) 0f else 1f
                }
        ) {
            CoverSpine(art = art, spine = chosenSpine ?: spineArt, title = game.title, favorite = favorite, rightSide = { index - position() >= 0f }, height = coverHDp)
        }
    }
    if (showFront) {
        Box(
            Modifier
                .zIndex(100f - depth.toFloat())
                .offset {
                    val d = index - position()
                    val h = geo.hinge(d)
                    val x = if (d >= 0f) geo.cx + h else geo.cx + h - geo.coverW
                    IntOffset(x.roundToInt(), geo.top.roundToInt())
                }
                .size(coverWDp, coverHDp + reflHDp)
                .graphicsLayer {
                    val d = index - position()
                    val t = min(abs(d), 1f)
                    transformOrigin = TransformOrigin(if (d >= 0f) 0f else 1f, (geo.coverH / 2f) / totalH)
                    rotationY = (if (d >= 0f) 1f else -1f) * t * 90f * ROT_SIGN
                    cameraDistance = 14f * density.density
                    alpha = if (t > 0.98f) 0f else 1f
                }
        ) {
            Column {
                CoverFace(art = art, title = game.title, modifier = Modifier.size(coverWDp, coverHDp))
                // Reflection: the cover flipped, fading out downward.
                if (art != null) {
                    Box(
                        Modifier
                            .padding(top = 2.dp)
                            .size(coverWDp, reflHDp - 2.dp)
                            .clipToBounds()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = 0.32f }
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

/** The big box art on the left of the detail view (decoded larger than the carousel's). */
@Composable
private fun CoverFlowDetailArt(artworkPath: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val small = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val large = rememberArtworkLoad(context, artworkPath, 1200).bitmap
    val art = large ?: small
    Box(
        modifier
            .glow(Color.Black.copy(alpha = 0.6f), 28.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF16151B))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center
    ) {
        if (art != null) Image(bitmap = art, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
    }
}

/** The right side of the detail view: Launch / Favorite, the ScreenScraper paragraph and the video preview. */
@Composable
internal fun CoverFlowDetailPanel(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    favorite: Boolean,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFetchMetadata: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val launchFocus = remember { FocusRequester() }
    LaunchedEffect(game.id) {
        // Metadata comes from the existing aggregator (ScreenScraper first); fetch once when missing.
        if (metadata == null) onFetchMetadata()
        kotlinx.coroutines.delay(120)
        runCatching { launchFocus.requestFocus() }
    }
    val panelShape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(panelShape)
            .background(Color(0xF21C1B21))
            .border(1.dp, Color.White.copy(alpha = 0.08f), panelShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.ButtonB) { onBack(); true } else false
            }
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "${game.system.label.uppercase()}  ·  ${emulatorLabel.uppercase()}",
            style = mono(10.5f, 600, accent, spacingEm = 0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(game.title, style = sans(24f, 800, OverclockedColors.TextPrimary, lineHeight = 1.15f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        val facts = listOfNotNull(
            metadata?.releaseYear?.toString() ?: metadata?.releaseDate?.take(4),
            metadata?.developer,
            metadata?.genres?.takeIf { it.isNotEmpty() }?.take(2)?.joinToString(", ") ?: metadata?.genre,
            metadata?.players
        )
        if (facts.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(facts.joinToString("  ·  "), style = mono(11f, 500, OverclockedColors.TextMuted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(16.dp))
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
        // Video preview (ScreenScraper mp4 snap), muted and looping. YouTube links (IGDB) are not inline.
        val video = metadata?.videoUrl?.takeIf { !it.contains("youtube.com") && !it.contains("youtu.be") }
        if (video != null) {
            Spacer(Modifier.height(16.dp))
            GamePreviewVideo(
                url = video,
                gameId = game.id,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("ABOUT", style = mono(10f, 600, OverclockedColors.TextMuted, spacingEm = 0.14f))
        Spacer(Modifier.height(6.dp))
        val description = metadata?.description
        Text(
            when {
                description != null -> description
                metadata == null -> "Fetching details from ScreenScraper..."
                else -> "No description yet. Add a ScreenScraper login in Settings, Metadata sources, to fetch one."
            },
            style = sans(13.5f, 500, OverclockedColors.TextPrimary.copy(alpha = 0.88f), lineHeight = 1.5f),
            // Focusable so the D-pad can move down into the text; focus scrolls it into view.
            modifier = Modifier.focusable()
        )
        Spacer(Modifier.height(14.dp))
        Text("B back", style = mono(9.5f, 500, OverclockedColors.TextMuted.copy(alpha = 0.75f), spacingEm = 0.06f))
    }
}
