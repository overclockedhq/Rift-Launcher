package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable as foundationClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable

internal data class GamesConsoleRow(
    val system: GameSystem,
    val games: List<GameEntry>,
    val emulator: String,
    val artworkPath: String?,
    val artworkFit: ArtworkFit,
)

/**
 * Consoles overview from Sally's Jan 2027 mockup: fading console art,
 * fanned covers, and two columns of hairline rows.
 */
@Composable
internal fun GamesConsolesOverview(
    rows: List<GamesConsoleRow>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    focusRequesters: MutableMap<String, FocusRequester>,
    initialSystem: GameSystem?,
    preview: GamesTabPreview? = null,
    onOpen: (GameSystem) -> Unit,
    onOpenOptions: (GameSystem) -> Unit,
    onRowFocused: (GameSystem) -> Unit = {},
    upTarget: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    val reduce = LocalReduceEffects.current
    val accent = LocalAccentColor.current
    var focusedIndex by remember(initialSystem, rows) {
        mutableIntStateOf(rows.indexOfFirst { it.system == initialSystem }.coerceAtLeast(0))
    }
    var openFocused by remember { mutableStateOf(false) }
    val openFocus = remember { FocusRequester() }
    val artShift = remember { Animatable(if (preview != null || reduce) 1f else 0f) }
    LaunchedEffect(preview?.timeMs, reduce) {
        if (preview?.timeMs != null) {
            artShift.snapTo(gamesTabEaseProgress(preview.timeMs, 420f, preview.settled))
        } else if (reduce || preview != null) {
            artShift.snapTo(1f)
        } else {
            artShift.snapTo(0f)
            artShift.animateTo(1f, tween(420, easing = GamesTabEase))
        }
    }
    val selected = rows[focusedIndex.coerceIn(0, rows.lastIndex)]
    val scale = canvasScale()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    Box(modifier.fillMaxSize()) {
        GamesConsoleArtPanel(
            row = selected,
            playtime = playtime,
            gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork,
            detail = false,
            entrance = artShift.value,
            openFocus = openFocus,
            openFocused = openFocused,
            onOpenFocused = { openFocused = it },
            onOpen = { onOpen(selected.system) },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(canvasPx(650f))
                .fillMaxHeight(),
        )
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(start = canvasPx(610f), end = canvasPx(GamesSidePx), top = canvasPx(30f), bottom = canvasPx(26f))
                .fillMaxSize(),
        ) {
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), verticalAlignment = Alignment.Bottom) {
                Text("Your consoles", style = redesignTitle(32f, 600, GamesTabText))
                Spacer(Modifier.width(canvasPx(18f)))
                Text("${rows.size} CONSOLES", style = redesignMono(20f, 600, GamesTabMuted))
                Spacer(Modifier.weight(1f))
                val withGames = rows.count { it.games.isNotEmpty() }
                Text("$withGames consoles with games", style = redesignBody(26f, 500, GamesTabMuted))
            }
            Spacer(Modifier.height(canvasPx(12f)))
            Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
            val columns = 2
            rows.chunked(columns).forEachIndexed { rowIndex, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(52f))) {
                    pair.forEachIndexed { col, row ->
                        val index = rowIndex * columns + col
                        val requester = remember(row.system.name) {
                            focusRequesters.getOrPut(row.system.name) { FocusRequester() }
                        }
                        GamesConsoleHairlineRow(
                            row = row,
                            playtime = playtime,
                            focused = !openFocused && focusedIndex == index,
                            entranceIndex = index,
                            preview = preview,
                            reduce = reduce,
                            accent = accent,
                            focusRequester = requester,
                            upTarget = if (rowIndex == 0) upTarget else null,
                            leftToOpen = col == 0,
                            onLeftToOpen = {
                                openFocused = true
                                runCatching { openFocus.requestFocus() }
                            },
                            onFocused = {
                                focusedIndex = index
                                openFocused = false
                                onRowFocused(row.system)
                            },
                            onOpen = { onOpen(row.system) },
                            onOptions = { onOpenOptions(row.system) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    LaunchedEffect(rows, initialSystem, preview) {
        if (preview != null) return@LaunchedEffect
        val target = initialSystem ?: rows.first().system
        runCatching { focusRequesters[target.name]?.requestFocus() }
    }
}

@Composable
internal fun GamesConsoleArtPanel(
    row: GamesConsoleRow,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    detail: Boolean,
    entrance: Float,
    openFocus: FocusRequester?,
    openFocused: Boolean,
    onOpenFocused: (Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, row.artworkPath, maxDim = 900)
    val (tint1, tint2) = gamesTabTint(row.system)
    val scale = canvasScale()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val last = gamesTabLastPlayedShort(gamesTabLastPlayedMs(row.games, playtime))
    val accent = LocalAccentColor.current
    Box(
        modifier.graphicsLayer {
            alpha = entrance
            translationX = (1f - entrance) * -24f * scale * density
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tint1, tint2, Color.Transparent),
                    ),
                )
                .graphicsLayer { alpha = 0.95f },
        )
        Box(
            Modifier
                .align(if (detail) Alignment.TopStart else Alignment.TopStart)
                .padding(
                    start = canvasPx(if (detail) 64f else 92f),
                    top = canvasPx(if (detail) 8f else 62f),
                )
                .size(canvasPx(if (detail) 190f else 376f), canvasPx(if (detail) 190f else 326f)),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                ArtworkImage(bitmap = art, fit = row.artworkFit, modifier = Modifier.fillMaxSize())
            } else {
                PackIconImage(system = row.system, modifier = Modifier.fillMaxSize()) {
                    ConsoleLineArt(system = row.system, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(
                    start = canvasPx(if (detail) 278f else 72f),
                    top = canvasPx(if (detail) 55f else 414f),
                )
                .width(canvasPx(if (detail) 250f else 450f)),
        ) {
            Text("CONSOLE · ${row.emulator.uppercase()}", style = redesignMono(20f, 600, accent))
            Spacer(Modifier.height(canvasPx(10f)))
            Text(row.system.label, style = redesignTitle(if (detail) 40f else 58f, 650, GamesTabText), maxLines = 1)
            Spacer(Modifier.height(canvasPx(10f)))
            val countText = "${row.games.size} ${if (row.games.size == 1) "game" else "games"}"
            Text(
                if (detail) countText else "$countText · $last",
                style = redesignBody(if (detail) 26f else 28f, 500, GamesTabMuted),
                maxLines = 1,
            )
        }
        if (!detail) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = canvasPx(72f), top = canvasPx(580f))
                    .width(canvasPx(454f))
                    .height(canvasPx(128f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GamesCoverFan(
                    games = row.games,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    modifier = Modifier.width(canvasPx(210f)).height(canvasPx(132f)),
                )
                Spacer(Modifier.weight(1f))
                val label = if (row.games.isEmpty()) "Add folder" else "Open"
                Row(
                    Modifier
                        .height(canvasPx(64f))
                        .background(accent, RoundedCornerShape(canvasPx(8f)))
                        .then(if (openFocus != null) Modifier.focusRequester(openFocus) else Modifier)
                        .onFocusChanged { onOpenFocused(it.isFocused) }
                        .clickable(onClick = onOpen)
                        .padding(horizontal = canvasPx(30f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(14f)),
                ) {
                    Text("A", style = redesignBody(20f, 700, Color(0xFF161016)))
                    Text(label, style = redesignTitle(28f, 700, Color(0xFF161016)))
                }
            }
        }
    }
}

@Composable
private fun GamesCoverFan(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val fan = listOfNotNull(games.getOrNull(1), games.getOrNull(2), games.getOrNull(0)).ifEmpty { games.take(3) }
    Box(modifier) {
        fan.forEachIndexed { index, game ->
            val path = gameArtwork[game.id] ?: gameHeroArtwork[game.id]
            val bmp = rememberArtworkBitmap(context, path, maxDim = 256)
            val rot = when (index) { 0 -> -14f; 1 -> 14f; else -> 0f }
            val dx = when (index) { 0 -> -57f; 1 -> 57f; else -> 0f }
            val dy = when (index) { 2 -> -5f; else -> -1f }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = canvasPx(dx), y = canvasPx(dy))
                    .size(canvasPx(88f), canvasPx(128f))
                    .graphicsLayer {
                        rotationZ = rot
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (bmp != null) {
                    Image(bmp, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFF1B1A20), RoundedCornerShape(canvasPx(4f))))
                }
            }
        }
    }
}

@Composable
private fun GamesConsoleHairlineRow(
    row: GamesConsoleRow,
    playtime: Map<String, PlaytimeEntry>,
    focused: Boolean,
    entranceIndex: Int,
    preview: GamesTabPreview?,
    reduce: Boolean,
    accent: Color,
    focusRequester: FocusRequester,
    upTarget: FocusRequester?,
    leftToOpen: Boolean,
    onLeftToOpen: () -> Unit,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, row.artworkPath, maxDim = 256)
    val focusT by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(gamesTabMotionMs(reduce, 180), easing = GamesTabEase),
        label = "console-focus",
    )
    val enter = remember { Animatable(if (preview != null) 1f else 0f) }
    LaunchedEffect(preview?.timeMs, reduce) {
        if (preview?.timeMs != null) {
            val delay = (entranceIndex.coerceAtMost(12) * 35).toFloat()
            enter.snapTo(gamesTabEaseProgress(((preview.timeMs ?: 0f) - delay).coerceAtLeast(0f), 420f, preview.settled))
        } else if (reduce || preview != null) {
            enter.snapTo(1f)
        } else {
            enter.snapTo(0f)
            kotlinx.coroutines.delay(entranceIndex.coerceAtMost(12) * 35L)
            enter.animateTo(1f, tween(420, easing = GamesTabEase))
        }
    }
    val last = gamesTabLastPlayedShort(gamesTabLastPlayedMs(row.games, playtime))
    val scale = canvasScale()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    Row(
        modifier
            .height(canvasPx(154f))
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 26f * scale * density
            }
            .drawBehind {
                drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)
                if (focusT > 0f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.20f * focusT), accent.copy(alpha = 0.05f * focusT), Color.Transparent),
                        ),
                    )
                    drawRect(
                        color = accent,
                        topLeft = Offset(0f, size.height - 3f * scale * density),
                        size = androidx.compose.ui.geometry.Size(size.width * focusT, 3f * scale * density),
                    )
                }
            }
            .focusRequester(focusRequester)
            .then(if (upTarget != null) Modifier.focusProperties { up = upTarget } else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> if (leftToOpen) { onLeftToOpen(); true } else false
                    Key.ButtonY -> { onOptions(); true }
                    else -> false
                }
            }
            .foundationClickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onOpen,
            )
            .padding(horizontal = canvasPx(14f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(canvasPx(126f), canvasPx(104f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = focusT }
                    .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.40f), Color.Transparent))),
            )
            Box(
                Modifier
                    .size(canvasPx(112f), canvasPx(92f))
                    .graphicsLayer {
                        translationY = -8f * focusT * scale * density
                        scaleX = 1f + 0.08f * focusT
                        scaleY = 1f + 0.08f * focusT
                        rotationY = -8f * focusT
                        rotationX = 3f * focusT
                        cameraDistance = 12f * density
                        alpha = if (row.games.isEmpty()) 0.55f else 1f
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) ArtworkImage(art, row.artworkFit, Modifier.fillMaxSize())
                else PackIconImage(row.system, Modifier.fillMaxSize()) { ConsoleLineArt(row.system, Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.width(canvasPx(24f)))
        Column(
            Modifier
                .weight(1f)
                .graphicsLayer { translationX = 6f * focusT * scale * density },
        ) {
            Text(row.system.label, style = redesignTitle(38f, 600, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(canvasPx(12f)))
            Text("${row.emulator} · $last", style = redesignBody(27f, 500, GamesTabMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(canvasPx(66f))) {
            Text("${row.games.size}", style = redesignTitle(48f, 600, accent), maxLines = 1)
            Spacer(Modifier.height(canvasPx(9f)))
            Text("GAMES", style = redesignMono(20f, 600, GamesTabMuted))
        }
    }
}

