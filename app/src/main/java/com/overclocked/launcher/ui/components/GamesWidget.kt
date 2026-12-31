package com.overclocked.launcher.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.compositeOver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GamesWidgetStyle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.HomeGlassBorder
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.homeGlassBackground
import com.overclocked.launcher.ui.theme.homeGlassBorderOverlay
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.cellRows
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.ui.theme.clickable

/** v0.3.3: the home Games widget style (Settings > Games), provided by MainActivity. */
val LocalGamesWidgetStyle = compositionLocalOf { GamesWidgetStyle.BOX_ART }
val LocalFavoriteGameIds = compositionLocalOf { emptySet<String>() }
val LocalFavoriteAppPackages = compositionLocalOf { emptySet<String>() }

/**
 * v0.3.3: the home Games widget with a Steam Deck library feel.
 *
 * - BOX_ART (default): portrait grid capsules (SteamGridDB grid art)
 *   gliding endlessly — a straight-across row at Small/Medium, a
 *   dense upward-scrolling cover wall at Large (Dec 19, 2026).
 * - HERO: one wide hero at a time, crossfading through your library.
 * - COLLAGE: 2 to 4 heroes tiled, rotating to the next set every few seconds.
 *
 * Fallback per game: the style's preferred art, then the other art, then a
 * title placeholder. Rotation only runs while the screen is STARTED, so it
 * pauses when home is not visible. Render tests (inspection mode) stay still.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GamesLibraryWidgetCard(
    style: GamesWidgetStyle,
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameArtworkFit: Map<String, ArtworkFit>,
    size: TileSize,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val glass = com.overclocked.launcher.ui.theme.isGlassTheme()
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val firstCoverFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    // Home refresh (Dec 19, 2026): the box-art motion (row and
    // wall) holds still while the card itself is focused, so a
    // cover can be picked without chasing it.
    var cardFocused by remember { mutableStateOf(false) }
    // Games with art first, so the widget shows covers, not blanks.
    val ordered = remember(games, gameArtwork, gameHeroArtwork, style) {
        fun score(g: GameEntry): Int {
            val grid = gameArtwork[g.id] != null
            val hero = gameHeroArtwork[g.id] != null
            return when (style) {
                GamesWidgetStyle.BOX_ART -> if (grid) 0 else if (hero) 1 else 2
                else -> if (hero) 0 else if (grid) 1 else 2
            }
        }
        games.sortedWith(compareBy({ score(it) }, { it.title.lowercase() }))
    }
    // Bug 17 / W1 (Dec 20, 2026): sole edit ring — the
    // card clears its focused state on edit entry and
    // draws no outline while editing; the frame ring is
    // the only one.
    LaunchedEffect(editing) {
        if (editing && cardFocused) cardFocused = false
    }
    val density = LocalDensity.current
    val liftPx = with(density) { 2.dp.toPx() }
    val lifted = cardFocused && !editing
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(glass && ordered.isNotEmpty())
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .graphicsLayer { clip = false },
    ) {
    Card(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = if (lifted) -liftPx else 0f
                clip = false
            }
            .clip(RoundedCornerShape(12.dp))
            .focusProperties { canFocus = !editing && !(glass && ordered.isNotEmpty()) }
            .then(
                if (primaryFocusRequester != null && !(glass && ordered.isNotEmpty())) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                cardFocused = it.isFocused || (glass && it.hasFocus)
                primaryFocusReporter(it.isFocused || (glass && it.hasFocus))
                if (it.isFocused || (glass && it.hasFocus)) onFocused()
            }
            .then(
                if (glass && ordered.isNotEmpty()) Modifier
                else Modifier.combinedClickable(onClick = { if (!editing) onTap() }, onLongClick = onLongPress)
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = HomeGlassBorder,
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(Modifier.fillMaxSize().then(if (com.overclocked.launcher.ui.theme.isGlassTheme()) Modifier.homeKitSurface() else Modifier.homeGlassBackground())) {
            if (com.overclocked.launcher.ui.theme.isGlassTheme()) {
                val covers = ordered.map { rememberArtworkBitmap(LocalContext.current, gameArtwork[it.id] ?: gameHeroArtwork[it.id], 240) }
                KitGamesFace(
                    cols = size.spanCols(),
                    // Content receives the rendered tile, so the
                    // wall/row switch counts square cells, matching
                    // the Dec 19 box-art rule below.
                    rows = size.cellRows(LocalHomeCellDp.current),
                    count = games.size,
                    covers = covers,
                    games = ordered,
                    artwork = gameArtwork,
                    heroArtwork = gameHeroArtwork,
                    editing = editing,
                    focused = cardFocused,
                    firstCoverFocus = primaryFocusRequester ?: firstCoverFocus,
                    onCoverFocused = {
                        cardFocused = true
                        onFocused()
                    },
                    onCoverActivate = { if (!editing) onTap() },
                )
                return@Box
            }
            when (style) {
                GamesWidgetStyle.BOX_ART -> Column(Modifier.fillMaxSize().padding(10.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { WidgetTitle("All games") }
                        Text("${games.size} in library", style = sans(10.5f, 800, OverclockedColors.TextMuted))
                    }
                    Spacer(Modifier.height(6.dp))
                    // Home refresh (Dec 19, 2026): Large earns its
                    // space — the straight-across row becomes a
                    // Steam-Deck-style cover wall (dense columns
                    // gliding upward at slightly varied speeds, no
                    // dead space). Small/Medium keep the row. The
                    // wall is the Large presentation of the box-art
                    // face only; HERO/COLLAGE are unchanged.
                    // Square-grid re-derivation: the wall is the
                    // stat Large presentation (4x3 cells); Medium
                    // (4x2) and Small keep the row.
                    if (size.cellRows(LocalHomeCellDp.current) >= 3 && size.spanCols() >= 4) {
                        BoxArtWall(
                            entries = ordered, gameArtwork = gameArtwork, gameHeroArtwork = gameHeroArtwork,
                            // Square grid (Note 16): one wall column
                            // per grid column keeps the cover density
                            // the old preview's span*2 rule produced
                            // (the stat Large footprint, 4 columns,
                            // reads as the mockup's 4-column wall).
                            columns = size.spanCols().coerceIn(4, 12),
                            focused = cardFocused,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                    } else {
                        BoxArtCarousel(
                            entries = ordered, gameArtwork = gameArtwork, gameHeroArtwork = gameHeroArtwork,
                            focused = cardFocused,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                    }
                }
                GamesWidgetStyle.HERO -> {
                    val idx = rememberRotation(count = ordered.size, periodMs = 5_000L, step = 1)
                    Crossfade(targetState = idx, animationSpec = tween(900), label = "games-hero") { i ->
                        val g = ordered.getOrNull(i % ordered.size.coerceAtLeast(1))
                        ArtTile(g, gameHeroArtwork[g?.id] ?: gameArtwork[g?.id], gameArtworkFit, Modifier.fillMaxSize(), accent)
                    }
                    Scrim()
                    val g = ordered.getOrNull(idx % ordered.size.coerceAtLeast(1))
                    Header(games.size, g?.title, Modifier.align(Alignment.BottomStart))
                }
                GamesWidgetStyle.COLLAGE -> {
                    val per = if (size.heightDp >= 120f) 4 else 3
                    val offset = rememberRotation(count = ordered.size, periodMs = 6_000L, step = per)
                    Crossfade(targetState = offset, animationSpec = tween(900), label = "games-collage") { o ->
                        val n = ordered.size.coerceAtLeast(1)
                        val set = (0 until minOf(per, ordered.size)).map { ordered[(o + it) % n] }
                        Collage(set, gameArtwork, gameHeroArtwork, gameArtworkFit, accent)
                    }
                    Scrim()
                    Header(games.size, null, Modifier.align(Alignment.BottomStart))
                }
                GamesWidgetStyle.OFF -> Unit
            }
            if (style == GamesWidgetStyle.HERO || style == GamesWidgetStyle.COLLAGE) {
                Box(Modifier.fillMaxSize().homeGlassBorderOverlay())
            }
        }
    }
        if (!editing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (lifted) -liftPx else 0f
                        clip = false
                    }
                    .focusOutline(12.dp, focused = lifted),
            )
        }
    }
}

@Composable
private fun Scrim() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(0f to Color(0x33121116), 0.5f to Color(0x00121116), 1f to Color(0xD9121116))
        )
    )
}

@Composable
private fun Header(count: Int, title: String?, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        WidgetTitle("All games · $count in library")
        if (title != null) {
            Text(
                title, style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, OverclockedColors.TextPrimary),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A rotating index that ticks while the screen is STARTED (pauses when home is hidden). */
@Composable
private fun rememberRotation(count: Int, periodMs: Long, step: Int): Int {
    var idx by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = LocalInspectionMode.current
    val paused = LocalHomeAnimationsPaused.current
    LaunchedEffect(count, paused) {
        if (still || paused || count <= 1) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                kotlinx.coroutines.delay(periodMs)
                idx = (idx + step) % count
            }
        }
    }
    return idx
}

/** One piece of art for a game: art, else an accent-washed title placeholder. */
@Composable
private fun ArtTile(
    game: GameEntry?,
    path: String?,
    fits: Map<String, ArtworkFit>,
    modifier: Modifier,
    accent: Color
) {
    val bmp = rememberArtworkBitmap(LocalContext.current, path, maxDim = 320)
    Box(modifier) {
        if (bmp != null) {
            ArtworkImage(bitmap = bmp, fit = fits[game?.id] ?: ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
        } else {
            GamePlaceholderArt(game, accent, Modifier.fillMaxSize())
        }
    }
}

/**
 * v0.3.4, item 3: the no-art placeholder. Accent gradient, the console as a
 * small label, and the title wrapped on whole words only: the text auto-fits
 * (largest size where the longest word fits on one line and the title fits
 * in three lines), then ellipsizes. No more "Castlev / ania".
 */
@Composable
fun GamePlaceholderArt(game: GameEntry?, accent: Color, modifier: Modifier = Modifier) {
    val title = game?.title.orEmpty()
    val console = game?.let { if (it.id.startsWith("app:")) "ANDROID" else if (it.system == com.overclocked.launcher.data.GameSystem.PC) "STEAM / PC" else it.system.label.uppercase() }
    Box(
        modifier
            .background(
                Brush.linearGradient(
                    0f to accent.copy(alpha = 0.55f),
                    0.55f to accent.copy(alpha = 0.16f).compositeOver(Color(0xFF1A1920)),
                    1f to Color(0xFF141318)
                )
            )
            .background(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset.Zero, radius = 260f
                )
            )
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 7.dp)) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
            val labelRoom = if (console != null) 14.dp else 0.dp
            val hPx = with(density) { (maxHeight - labelRoom).roundToPx() }.coerceAtLeast(1)
            val words = remember(title) { title.split(Regex("\\s+")).filter { it.isNotEmpty() } }
            val sizeSp = remember(title, wPx, hPx) {
                var chosen = 8f
                var size = 14f
                while (size >= 8f) {
                    val st = placeholderStyle(size)
                    val longestFits = words.all { w ->
                        measurer.measure(w, st, maxLines = 1, softWrap = false).size.width <= wPx
                    }
                    val r = measurer.measure(
                        title, st, maxLines = 3,
                        constraints = androidx.compose.ui.unit.Constraints(maxWidth = wPx)
                    )
                    if (longestFits && !r.hasVisualOverflow && r.size.height <= hPx) { chosen = size; break }
                    size -= 0.5f
                }
                chosen
            }
            Column(Modifier.fillMaxSize()) {
                if (console != null) {
                    Text(
                        console,
                        style = com.overclocked.launcher.controlcenter.mono(7.5f, 700, Color.White.copy(alpha = 0.72f), 0.12f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        style = placeholderStyle(sizeSp),
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun placeholderStyle(sizeSp: Float) = sans(sizeSp, 800, Color(0xFFF1EFF6)).copy(
    lineHeight = (sizeSp * 1.12f).sp,
    hyphens = androidx.compose.ui.text.style.Hyphens.None,
    lineBreak = androidx.compose.ui.text.style.LineBreak.Heading
)

@Composable
private fun Collage(
    set: List<GameEntry>,
    grid: Map<String, String>,
    hero: Map<String, String>,
    fits: Map<String, ArtworkFit>,
    accent: Color
) {
    val gap = 3.dp
    fun tile(g: GameEntry, m: Modifier) = @Composable { ArtTile(g, hero[g.id] ?: grid[g.id], fits, m, accent) }
    when (set.size) {
        0 -> Unit
        1 -> ArtTile(set[0], hero[set[0].id] ?: grid[set[0].id], fits, Modifier.fillMaxSize(), accent)
        2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            set.forEach { tile(it, Modifier.weight(1f).fillMaxHeight())() }
        }
        3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            tile(set[0], Modifier.weight(1.4f).fillMaxHeight())()
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                tile(set[1], Modifier.weight(1f).fillMaxWidth())()
                tile(set[2], Modifier.weight(1f).fillMaxWidth())()
            }
        }
        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(set[0], Modifier.weight(1f).fillMaxHeight())()
                tile(set[1], Modifier.weight(1f).fillMaxHeight())()
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(set[2], Modifier.weight(1f).fillMaxHeight())()
                tile(set[3], Modifier.weight(1f).fillMaxHeight())()
            }
        }
    }
}

/** v0.4.0 (32): true while a full-screen overlay (All Games grid and friends) covers home; the widget animations stop. */
val LocalHomeAnimationsPaused = androidx.compose.runtime.staticCompositionLocalOf { false }

/** v0.4.0 (31): one box cover, shared by the All Games grid. */
@Composable
fun GameCoverArt(game: GameEntry, path: String?, modifier: Modifier) {
    ArtTile(game, path, emptyMap(), modifier, LocalAccentColor.current)
}

/** v0.4.0 (31): cover height used by the All Games grid (the carousel's size on a standard games widget). */
const val GAME_COVER_HEIGHT_DP = 150

/**
 * The Steam Deck style row: portrait capsules gliding right to left,
 * endlessly (modulo the library). Fallback per capsule: grid art, hero, title.
 */
@Composable
internal fun BoxArtCarousel(
    entries: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    focused: Boolean = false,
    modifier: Modifier,
    editing: Boolean = false,
    firstCoverFocus: FocusRequester? = null,
    onCoverFocused: ((GameEntry) -> Unit)? = null,
    onCoverActivate: () -> Unit = {},
    onCoverBlur: () -> Unit = {},
) {
    if (entries.isEmpty()) return
    val n = entries.size
    val accent = LocalAccentColor.current
    val start = (Int.MAX_VALUE / 2).let { it - it % n }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = LocalInspectionMode.current
    val paused = LocalHomeAnimationsPaused.current
    val reduceEffects = LocalReduceEffects.current
    // Paused while an overlay covers home, while the card is
    // focused, or under reduced effects; the row keeps its
    // place and resumes from it.
    val density = LocalDensity.current
    // Bug 1 (Dec 20, 2026): speed in dp/sec, the pre-fixround
    // pace. The Dec 19 re-derivation tied speed to the whole
    // loop's pixel length (content/34s, clamped to 40dp/s),
    // so a 30-game library ran at the clamp — visibly faster
    // than the calm 26dp/s row Chris approved. A fixed
    // dp/sec rate reads the same at any library size or cell
    // size.
    val pxPerSec = with(density) { 26.dp.toPx() }
    LaunchedEffect(n, paused, focused, reduceEffects) {
        if (still || paused || focused || reduceEffects) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                state.scrollBy(pxPerSec * dt)
            }
        }
    }
    val primaryIndex = state.firstVisibleItemIndex
    LazyRow(
        state = state,
        modifier = modifier,
        userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(count = Int.MAX_VALUE, contentType = { "art-tile" }) { i ->
            val g = entries[i % n]
            val shape = RoundedCornerShape(12.dp)
            BoxArtCover(
                game = g,
                path = gameArtwork[g.id] ?: gameHeroArtwork[g.id],
                accent = accent,
                shape = shape,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(2f / 3f),
                editing = editing,
                focusRequester = if (i == primaryIndex) firstCoverFocus else null,
                onCoverFocused = onCoverFocused,
                onCoverActivate = onCoverActivate,
                onCoverBlur = onCoverBlur,
            )
        }
    }
}

/**
 * Home refresh (Dec 19, 2026): the Large box-art face — a
 * Steam-Deck-style cover wall. [columns] tight columns of
 * portrait capsules glide slowly upward, endlessly (modulo
 * the library), each column at a slightly varied speed and
 * offset so the wall never moves in lockstep. The wall fills
 * the tile edge to edge: Large shows more games, never the
 * row stretched over open space. Motion gates match the
 * carousel: lifecycle STARTED, paused while an overlay
 * covers home, while the card is focused, or under reduced
 * effects (a still wall still shows the dense grid). Render
 * tests (inspection mode) stay still. Fallback per capsule:
 * grid art, hero, title — same as the row.
 */
@Composable
internal fun BoxArtWall(
    entries: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    columns: Int,
    focused: Boolean,
    modifier: Modifier,
    editing: Boolean = false,
    firstCoverFocus: FocusRequester? = null,
    onCoverFocused: ((GameEntry) -> Unit)? = null,
    onCoverActivate: () -> Unit = {},
    onCoverBlur: () -> Unit = {},
) {
    if (entries.isEmpty()) return
    val n = entries.size
    val accent = LocalAccentColor.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = LocalInspectionMode.current
    val paused = LocalHomeAnimationsPaused.current
    val reduceEffects = LocalReduceEffects.current
    // Bug 1 (Dec 20, 2026): the wall ran ~2x too fast. The
    // Dec 19 re-derivation replaced the wall's fixed dp/sec
    // pace with a whole-loop period (loopPx / 30s): with 30
    // covers per column the loop is thousands of dp, so the
    // effective speed landed at 60-115dp/s against the
    // pre-fixround 15dp/s base Chris approved. Speed is
    // dp/sec again — a fixed rate reads the same whatever
    // the library size or the square cell does to capsule
    // height. Per-column factors keep the varied,
    // never-in-lockstep drift; phases still seed each
    // column at a different point in its loop.
    val basePxPerSec = with(LocalDensity.current) { 15.dp.toPx() }
    val speedFactors = listOf(1.0f, 0.8f, 1.2f, 0.9f, 1.1f, 0.85f, 1.15f, 0.95f)
    val phases = listOf(0f, 0.37f, 0.71f, 0.18f)
    val density = LocalDensity.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (column in 0 until columns) {
            val start = (Int.MAX_VALUE / 2).let { it - it % n } + column * 3
            val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
            val pxPerSec = basePxPerSec * speedFactors[column % speedFactors.size]
            val phase = phases[column % phases.size]
            LaunchedEffect(n, paused, focused, reduceEffects, column) {
                if (still || paused || focused || reduceEffects) return@LaunchedEffect
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    var last = androidx.compose.runtime.withFrameNanos { it }
                    var seeded = false
                    while (true) {
                        val now = androidx.compose.runtime.withFrameNanos { it }
                        val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                        last = now
                        if (!seeded && state.layoutInfo.visibleItemsInfo.isNotEmpty()) {
                            val itemPx = state.layoutInfo.visibleItemsInfo.first().size
                            val loopPx = (itemPx + with(density) { 6.dp.roundToPx() }) * n
                            state.scrollBy(loopPx * phase)
                            seeded = true
                        }
                        state.scrollBy(pxPerSec * dt)
                    }
                }
            }
            val primaryIndex = state.firstVisibleItemIndex
            LazyColumn(
                state = state,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                userScrollEnabled = false,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(count = Int.MAX_VALUE, contentType = { "art-tile" }) { i ->
                    val g = entries[(i + column * 3) % n]
                    val shape = RoundedCornerShape(8.dp)
                    BoxArtCover(
                        game = g,
                        path = gameArtwork[g.id] ?: gameHeroArtwork[g.id],
                        accent = accent,
                        shape = shape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f),
                        editing = editing,
                        focusRequester = if (column == 0 && i == primaryIndex) firstCoverFocus else null,
                        onCoverFocused = onCoverFocused,
                        onCoverActivate = onCoverActivate,
                        onCoverBlur = onCoverBlur,
                    )
                }
            }
        }
    }
}

/** One carousel or wall capsule. Glass kit faces pass cover-focus
 * callbacks so the tile keeps the #253 inner focus stop; the
 * non-glass card stays the single focus target. */
@Composable
private fun BoxArtCover(
    game: GameEntry,
    path: String?,
    accent: Color,
    shape: RoundedCornerShape,
    modifier: Modifier,
    editing: Boolean,
    focusRequester: FocusRequester?,
    onCoverFocused: ((GameEntry) -> Unit)?,
    onCoverActivate: () -> Unit,
    onCoverBlur: () -> Unit,
) {
    val interactive = onCoverFocused != null
    ArtTile(
        game = game,
        path = path,
        fits = emptyMap(),
        modifier = modifier
            .clip(shape)
            .border(1.dp, Color(0x24FFFFFF), shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (interactive) {
                    Modifier
                        .focusProperties { canFocus = !editing }
                        .onFocusChanged {
                            if (it.isFocused) onCoverFocused(game)
                            else if (!it.hasFocus) onCoverBlur()
                        }
                        .then(if (!editing) Modifier.clickable(onClick = onCoverActivate) else Modifier)
                } else Modifier
            ),
        accent = accent,
    )
}
