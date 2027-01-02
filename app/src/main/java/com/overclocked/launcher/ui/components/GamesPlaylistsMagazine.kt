package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.components.LocalFavoriteAppPackages
import com.overclocked.launcher.ui.components.LocalFavoriteGameIds
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val PlaylistFlipEase = CubicBezierEasing(0.4f, 0f, 0.7f, 0.4f)
private val PlaylistOpenEase = CubicBezierEasing(0.35f, 0.05f, 0.25f, 1f)

internal data class GamesPlaylistIssue(
    val key: String,
    val title: String,
    val coverTitle: String,
    val description: String,
    val deck: String,
    val games: List<GameEntry>,
    val auto: Boolean,
    val issue: String,
)

internal data class GamesPlaylistHeader(
    val games: Int,
    val minutes: Int,
    val lastPlayed: String,
    val issue: String,
    val auto: Boolean,
    val favorites: Boolean,
    val open: Boolean,
)

internal fun gamesPlaylistIssues(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    playlists: List<Playlist>,
    favoriteIds: Set<String>,
    favoriteApps: Set<String>,
    installedApps: List<InstalledApp>,
): List<GamesPlaylistIssue> {
    val favoriteGames = games.filter { it.id in favoriteIds } + installedApps
        .filter { it.packageName in favoriteApps }
        .map { GameEntry("app:${it.packageName}", it.label, com.overclocked.launcher.data.GameSystem.ARCADE, emptyList()) }
    val byId = (games + favoriteGames).associateBy { it.id }
    fun played(game: GameEntry) = playlistPlaytimeEntry(playtime, game)
    fun wasPlayed(game: GameEntry): Boolean {
        val entry = played(game) ?: return false
        return entry.sessions > 0 || entry.totalMinutes > 0 || entry.lastPlayedEpochMs > 0L
    }
    val playedGames = games.filter(::wasPlayed)
    fun issueOf(key: String, list: List<GameEntry>): String = when (key) {
        "favorites" -> "036"
        "surprise" -> "109"
        "continue" -> "071"
        "most-played" -> "092"
        else -> {
            val seed = key.fold(17) { acc, ch -> (acc * 33 + ch.code) and 0x7fffffff }
            "%03d".format(Locale.US, 120 + seed % 780)
        }
    }
    fun deckFor(key: String, title: String) = when (key) {
        "favorites" -> "Back to your all-time favorites."
        "surprise" -> "No spoilers. Turn the page!"
        "continue" -> "Pick up right where you left off."
        "most-played" -> "The games you keep coming back to."
        else -> "Your playlist, bound as an issue."
    }
    val built = buildList {
        add(GamesPlaylistIssue("favorites", "Favorites", "FAVORITES", "Your starred games & apps", deckFor("favorites", "Favorites"), favoriteGames, true, issueOf("favorites", favoriteGames)))
        add(GamesPlaylistIssue("surprise", "Surprise me", "SURPRISE ME", "One random game from your whole library", deckFor("surprise", "Surprise me"), games, true, issueOf("surprise", games)))
        add(
            GamesPlaylistIssue(
                "continue", "Continue Playing", "CONTINUE PLAYING", "Pick up where you left off", deckFor("continue", "Continue Playing"),
                playedGames.sortedByDescending { played(it)?.lastPlayedEpochMs ?: 0L }.take(20), true,
                issueOf("continue", playedGames),
            ),
        )
        add(
            GamesPlaylistIssue(
                "most-played", "Most Played", "MOST PLAYED", "Your most-played games", deckFor("most-played", "Most Played"),
                playedGames.sortedByDescending { played(it)?.totalMinutes ?: 0 }.take(20), true,
                issueOf("most-played", playedGames),
            ),
        )
        playlists.forEach { playlist ->
            val list = playlist.gameIds.mapNotNull { byId[it] }
            add(GamesPlaylistIssue("user:${playlist.id}", playlist.name, playlist.name.uppercase(Locale.US), "Your playlist", deckFor(playlist.id, playlist.name), list, false, issueOf("user:${playlist.id}", list)))
        }
    }
    return built
}

internal fun gamesPlaylistHeader(issue: GamesPlaylistIssue, playtime: Map<String, PlaytimeEntry>, open: Boolean): GamesPlaylistHeader {
    val minutes = issue.games.sumOf { playlistPlaytimeEntry(playtime, it)?.totalMinutes ?: 0 }
    val lastMs = issue.games.maxOfOrNull { playlistPlaytimeEntry(playtime, it)?.lastPlayedEpochMs ?: 0L } ?: 0L
    val last = when {
        lastMs <= 0L -> "Never"
        else -> gamesTabLastPlayedShort(lastMs)
    }
    return GamesPlaylistHeader(issue.games.size, minutes, last, issue.issue, issue.auto, issue.key == "favorites", open)
}

/**
 * Rift Monthly Playlists view. Cover is 640x868 on the 1920 canvas
 * and rises into the header, under the fixed filter row.
 */
@Composable
internal fun GamesPlaylistsMagazine(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    playlists: List<Playlist>,
    installedApps: List<InstalledApp>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    userName: String,
    preview: GamesTabPreview? = null,
    onHeader: (GamesPlaylistHeader) -> Unit = {},
    onOpenGame: (GameEntry) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onNewPlaylist: () -> Unit,
    onOptions: (GameEntry?) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favoriteIds = LocalFavoriteGameIds.current
    val favoriteApps = LocalFavoriteAppPackages.current
    val issues = remember(games, playtime, playlists, favoriteIds, favoriteApps, installedApps) {
        gamesPlaylistIssues(games, playtime, playlists, favoriteIds, favoriteApps, installedApps)
    }
    if (issues.isEmpty()) return
    val reduce = LocalReduceEffects.current || preview?.settled == true
    var index by remember(preview?.playlistFlip) { mutableIntStateOf(if (preview?.playlistFlip == true) 1 else 0) }
    var shownIndex by remember { mutableIntStateOf(0) }
    var leavingIndex by remember { mutableIntStateOf(-1) }
    var flipActive by remember { mutableStateOf(false) }
    var flipDir by remember { mutableIntStateOf(1) }
    var open by remember { mutableStateOf(preview?.playlistOpen == true) }
    var page by remember { mutableIntStateOf(0) }
    var gameIndex by remember { mutableIntStateOf(0) }
    var zone by remember { mutableStateOf("cover") }
    var tocIndex by remember { mutableIntStateOf(0) }
    val issue = issues[index.coerceIn(0, issues.lastIndex)]
    val shown = issues[shownIndex.coerceIn(0, issues.lastIndex)]
    LaunchedEffect(issue, open, playtime) { onHeader(gamesPlaylistHeader(issue, playtime, open)) }
    val enter = remember { Animatable(if (preview != null || reduce) 1f else 0f) }
    val detail = remember { Animatable(if (preview != null || reduce) 1400f else 0f) }
    val previewFlip = preview?.playlistFlip == true && preview.motionMs != null
    val flipOut = remember(previewFlip, preview?.motionMs) { Animatable(if (previewFlip) ((preview?.motionMs ?: 0f) / 300f).coerceIn(0f, 1f) else 0f) }
    val flipIn = remember(previewFlip) { Animatable(if (previewFlip) 0f else 1f) }
    val sideFade = remember { Animatable(if (open) 0f else 1f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reduce, preview) {
        if (preview != null || reduce) {
            enter.snapTo(1f)
            detail.snapTo(1400f)
        } else {
            enter.snapTo(0f)
            detail.snapTo(0f)
            launch {
                delay(60)
                enter.animateTo(1f, tween(680, easing = GamesTabEase))
            }
            detail.animateTo(1400f, tween(1400, easing = LinearEasing))
        }
    }
    LaunchedEffect(index, reduce, preview) {
        if (preview?.playlistFlip == true && preview.motionMs != null) {
            val ms = preview.motionMs
            flipOut.snapTo(PlaylistFlipEase.transform((ms / 300f).coerceIn(0f, 1f)))
            flipActive = true
            if (ms < 130f) {
                leavingIndex = -1
                flipIn.snapTo(0f)
                detail.snapTo(1400f)
            } else {
                leavingIndex = shownIndex
                shownIndex = index
                flipIn.snapTo(GamesTabEase.transform(((ms - 130f) / 480f).coerceIn(0f, 1f)))
                detail.snapTo(ms - 130f)
            }
            return@LaunchedEffect
        }
        if (index == shownIndex) return@LaunchedEffect
        if (leavingIndex >= 0 || flipOut.value > 0f) {
            flipOut.snapTo(0f)
            flipIn.snapTo(1f)
            leavingIndex = -1
        }
        val forward = (index - shownIndex + issues.size) % issues.size
        flipDir = if (forward <= issues.size / 2) 1 else -1
        page = 0
        gameIndex = 0
        tocIndex = 0
        if (preview != null || reduce) {
            shownIndex = index
            flipOut.snapTo(0f)
            flipIn.snapTo(1f)
            detail.snapTo(1400f)
            return@LaunchedEffect
        }
        flipActive = true
        flipIn.snapTo(0f)
        flipOut.snapTo(0f)
        scope.launch { flipOut.animateTo(1f, tween(300, easing = PlaylistFlipEase)) }
        delay(130)
        leavingIndex = shownIndex
        shownIndex = index
        detail.snapTo(0f)
        scope.launch { detail.animateTo(1400f, tween(1400, easing = LinearEasing)) }
        scope.launch { flipIn.animateTo(1f, tween(480, easing = GamesTabEase)) }
        delay(170)
        flipOut.snapTo(0f)
        leavingIndex = -1
        flipActive = false
    }
    val openT = remember { Animatable(if (open) 1f else 0f) }
    val openClock = remember { Animatable(if (open) 560f else 0f) }
    val closeClock = remember { Animatable(220f) }
    LaunchedEffect(open, reduce) {
        if (reduce) {
            openT.snapTo(if (open) 1f else 0f)
            openClock.snapTo(if (open) 560f else 0f)
            closeClock.snapTo(if (open) 220f else 0f)
            sideFade.snapTo(if (open) 0f else 1f)
        } else {
            launch {
                if (!open) delay(120)
                sideFade.animateTo(if (open) 0f else 1f, tween(if (open) 240 else 360, easing = GamesTabEase))
            }
            launch {
                if (open) {
                    closeClock.snapTo(220f)
                    openClock.animateTo(560f, tween(560, easing = LinearEasing))
                } else {
                    openClock.snapTo(560f)
                    closeClock.snapTo(220f)
                    closeClock.animateTo(0f, tween(220, easing = LinearEasing))
                }
            }
            openT.animateTo(if (open) 1f else 0f, tween(if (open) 560 else 500, easing = if (open) PlaylistOpenEase else GamesTabEase))
        }
    }
    val accent = LocalAccentColor.current
    val scale = canvasScale()
    val density = LocalDensity.current.density
    val coverFocus = remember { FocusRequester() }
    Box(
        modifier
            .fillMaxSize()
            .padding(top = canvasPx(GamesTabBarTopPx + GamesTabBarHeightPx))
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> {
                        when {
                            open -> index = (index - 1 + issues.size) % issues.size
                            zone == "toc" -> tocIndex = (tocIndex - 1).coerceAtLeast(0)
                            else -> index = (index - 1 + issues.size) % issues.size
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        when {
                            open -> index = (index + 1) % issues.size
                            zone == "toc" -> tocIndex = (tocIndex + 1).coerceAtMost((issue.games.size.coerceAtMost(5) - 1).coerceAtLeast(0))
                            else -> index = (index + 1) % issues.size
                        }
                        true
                    }
                    Key.DirectionLeft -> {
                        if (open) {
                            gameIndex = (gameIndex - 1).coerceAtLeast(0)
                            page = gameIndex / 6
                        } else zone = "toc"
                        true
                    }
                    Key.DirectionRight -> {
                        if (open) {
                            gameIndex = (gameIndex + 1).coerceAtMost((issue.games.size - 1).coerceAtLeast(0))
                            page = gameIndex / 6
                        } else zone = if (zone == "toc") "cover" else "index"
                        true
                    }
                    Key.ButtonA, Key.DirectionCenter, Key.Enter -> {
                        when {
                            open -> issue.games.getOrNull(gameIndex)?.let(onOpenGame)
                            zone == "toc" -> issue.games.getOrNull(tocIndex)?.let { open = true }
                            else -> open = true
                        }
                        true
                    }
                    Key.ButtonY -> {
                        val target = if (open) issue.games.getOrNull(gameIndex) else issue.games.getOrNull(if (zone == "toc") tocIndex else 0)
                        onOptions(target)
                        true
                    }
                    Key.ButtonB, Key.Back, Key.Escape -> {
                        if (open) open = false else onBack()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val tint = gamesPlaylistTint(issue)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.28f), tint.copy(alpha = 0.10f), Color.Transparent)))
                .graphicsLayer { alpha = enter.value },
        )
        run {
            GamesPlaylistCoverStage(
                issues = issues,
                index = index,
                shown = shown,
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                userName = userName,
                enter = { enter.value },
                detailMs = { detail.value },
                flipOut = { flipOut.value },
                flipIn = { flipIn.value },
                leaving = issues.getOrNull(leavingIndex),
                flipActive = flipActive,
                flipDir = flipDir,
                openT = { openT.value },
                closing = !open,
                sideAlpha = { sideFade.value },
                zone = zone,
                tocIndex = tocIndex,
                accent = accent,
                scale = scale,
                density = density,
                coverFocus = coverFocus,
                onOpen = { open = true },
                onSelect = { index = it; zone = "index" },
                onNewPlaylist = onNewPlaylist,
                onOpenGame = { open = true },
            )
        }
        run {
            GamesPlaylistContents(
                issue = issue,
                others = issues.filterIndexed { i, _ -> i != index },
                playtime = playtime,
                gameArtwork = gameArtwork,
                page = page,
                gameIndex = gameIndex,
                progress = { if (open) openClock.value else closeClock.value },
                closing = !open,
                accent = accent,
                onSelectGame = { gameIndex = it },
                onOpenGame = onOpenGame,
                onBack = { open = false },
                onSwitch = { key ->
                    index = issues.indexOfFirst { it.key == key }.coerceAtLeast(0)
                    page = 0
                    gameIndex = 0
                },
            )
        }
    }
    LaunchedEffect(preview) {
        if (preview == null) runCatching { coverFocus.requestFocus() }
    }
}

@Composable
private fun GamesPlaylistCoverStage(
    issues: List<GamesPlaylistIssue>,
    index: Int,
    shown: GamesPlaylistIssue,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    userName: String,
    enter: () -> Float,
    detailMs: () -> Float,
    flipOut: () -> Float,
    flipIn: () -> Float,
    flipDir: Int,
    openT: () -> Float,
    closing: Boolean,
    sideAlpha: () -> Float,
    leaving: GamesPlaylistIssue? = null,
    flipActive: Boolean = false,
    zone: String,
    tocIndex: Int,
    accent: Color,
    scale: Float,
    density: Float,
    coverFocus: FocusRequester,
    onOpen: () -> Unit,
    onSelect: (Int) -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenGame: (GameEntry) -> Unit,
) {
    val issue = shown
    val next = issues[(issues.indexOfFirst { it.key == shown.key }.coerceAtLeast(0) + 1) % issues.size]
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = if (!closing && openT() >= 0.98f) 0f else 1f
        },
    ) {
        if (leaving != null) {
            GamesPlaylistLeft(
                issue = leaving,
                accent = accent,
                detailMs = { 1400f },
                zone = zone,
                tocIndex = tocIndex,
                onOpen = onOpen,
                onOpenGame = onOpenGame,
                modifier = Modifier
                    .offset(x = canvasPx(56f), y = canvasPx(GamesContentTopPx + 30f - GamesTabBarTopPx - GamesTabBarHeightPx))
                    .width(canvasPx(532f))
                    .height(canvasPx(680f))
                    .graphicsLayer {
                        alpha = sideAlpha() * enter() * (1f - flipOut())
                    },
            )
        }
        GamesPlaylistLeft(
            issue = issue,
            accent = accent,
            detailMs = if (flipActive && leaving == null) ({ 1400f }) else detailMs,
            zone = zone,
            tocIndex = tocIndex,
            onOpen = onOpen,
            onOpenGame = onOpenGame,
            modifier = Modifier
                .offset(x = canvasPx(56f), y = canvasPx(GamesContentTopPx + 30f - GamesTabBarTopPx - GamesTabBarHeightPx))
                .width(canvasPx(532f))
                .height(canvasPx(680f))
                .graphicsLayer {
                    alpha = sideAlpha() * enter() * if (leaving != null) 1f else (1f - flipOut())
                    translationY = (1f - enter()) * 14f * scale * density
                },
        )
            GamesPlaylistNewsstand(
            issues = issues,
            index = index,
            gameArtwork = gameArtwork,
            accent = accent,
            enter = enter,
            onSelect = onSelect,
            onNewPlaylist = onNewPlaylist,
            modifier = Modifier
                .offset(x = canvasPx(1330f), y = canvasPx(GamesContentTopPx + 30f - GamesTabBarTopPx - GamesTabBarHeightPx))
                .width(canvasPx(534f))
                .height(canvasPx(680f))
                .graphicsLayer {
                    alpha = sideAlpha()
                },
        )
        Box(
            Modifier
                .offset(x = canvasPx(640f), y = canvasPx(132f - GamesTabBarTopPx - GamesTabBarHeightPx))
                .size(canvasPx(640f), canvasPx(868f)),
        ) {
            GamesPlaylistBackIssue(
                issue = next,
                gameHeroArtwork = gameHeroArtwork,
                gameArtwork = gameArtwork,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = -2.5f
                        translationX = -17f * scale * density
                        translationY = 7f * scale * density
                        val rise = GamesTabEase.transform(((detailMs() - 150f) / 650f).coerceIn(0f, 1f))
                        alpha = 0.9f * sideAlpha() * (if (leaving != null) 1f else (1f - flipOut())) * flipIn() * rise
                        translationY = ((1f - rise) * 70f + 7f) * scale * density
                    },
            )
            GamesPlaylistBackIssue(
                issue = next,
                gameHeroArtwork = gameHeroArtwork,
                gameArtwork = gameArtwork,
                showArt = true,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = 2.8f
                        translationX = 20f * scale * density
                        translationY = 5f * scale * density
                        val rise = GamesTabEase.transform(((detailMs() - 190f) / 650f).coerceIn(0f, 1f))
                        alpha = sideAlpha() * (if (leaving != null) 1f else (1f - flipOut())) * flipIn() * rise
                        translationY = ((1f - rise) * 70f + 5f) * scale * density
                    },
            )
            GamesPlaylistCover(
                issue = issue,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                userName = userName,
                detailMs = if (flipActive && leaving == null) ({ 1400f }) else detailMs,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(coverFocus)
                    .clickable(onClick = onOpen)
                    .graphicsLayer {
                        val motion = if (leaving != null) {
                            playlistCoverMotion(enter(), openT(), 0f, flipIn(), flipDir, closing)
                        } else {
                            playlistCoverMotion(enter(), openT(), flipOut(), flipIn(), flipDir, closing)
                        }
                        alpha = motion.alpha
                        translationX = motion.tx * scale * density
                        translationY = motion.ty * scale * density
                        rotationZ = motion.rz
                        rotationY = motion.ry
                        transformOrigin = TransformOrigin(if (openT() > 0f) 0f else 0.5f, 0.5f)
                        cameraDistance = 18f * density
                        scaleX = motion.scale
                        scaleY = motion.scale
                    },
            )
            if (leaving != null) {
                GamesPlaylistCover(
                    issue = leaving,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    userName = userName,
                    detailMs = { 1400f },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val motion = playlistCoverMotion(enter(), 0f, flipOut().coerceAtLeast(0.001f), 1f, flipDir, false)
                            alpha = motion.alpha
                            translationX = motion.tx * scale * density
                            translationY = motion.ty * scale * density
                            rotationZ = motion.rz
                            rotationY = motion.ry
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            cameraDistance = 18f * density
                            scaleX = motion.scale
                            scaleY = motion.scale
                        },
                )
            }
        }
    }
}

@Composable
private fun GamesPlaylistLeft(
    issue: GamesPlaylistIssue,
    accent: Color,
    detailMs: () -> Float,
    zone: String,
    tocIndex: Int,
    onOpen: () -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            Modifier.graphicsLayer { alpha = playlistTick(detailMs(), 60f, 340f) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(14f)),
        ) {
            Text("ISSUE ${issue.issue}", style = redesignMono(20f, 600, accent))
            Box(Modifier.width(canvasPx(30f)).height(canvasPx(1f)).background(Color.White.copy(alpha = 0.22f)))
            Text(if (issue.auto) "AUTO PLAYLIST" else "YOUR PLAYLIST", style = redesignMono(20f, 600, GamesTabMuted))
        }
        Spacer(Modifier.height(canvasPx(14f)))
        Text(issue.title, style = redesignTitle(62f, 700, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { val tick = playlistTick(detailMs(), 95f, 340f); alpha = tick; translationY = (1f - tick) * 16f })
        Spacer(Modifier.height(canvasPx(10f)))
        Text(issue.description, style = redesignBody(27f, 500, GamesTabMuted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = playlistTick(detailMs(), 130f, 340f) })
        Spacer(Modifier.height(canvasPx(14f)))
        val deckBar = canvasPx(3f)
        Text(
            issue.deck,
            style = redesignTitle(28f, 500, GamesTabText).copy(fontStyle = FontStyle.Italic),
            modifier = Modifier
                .graphicsLayer { alpha = playlistTick(detailMs(), 165f, 340f) }
                .drawBehind { drawRect(accent, size = androidx.compose.ui.geometry.Size(deckBar.toPx(), size.height)) }
                .padding(start = canvasPx(18f), top = canvasPx(6f), bottom = canvasPx(6f)),
        )
        Spacer(Modifier.height(canvasPx(20f)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("In this issue", style = redesignTitle(32f, 600, GamesTabText))
            Spacer(Modifier.weight(1f))
            Text("${issue.games.size} GAMES", style = redesignMono(20f, 600, GamesTabMuted))
        }
        Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(Color.White.copy(alpha = 0.16f)))
        issue.games.take(5).forEachIndexed { i, game ->
            val focused = zone == "toc" && tocIndex == i
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(49f))
                    .graphicsLayer {
                        val tick = playlistTick(detailMs(), 220f + i * 65f, 300f)
                        alpha = tick
                        translationX = (1f - tick) * -26f
                    }
                    .clickable { onOpenGame(game) }
                    .drawBehind {
                        drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                        if (focused) {
                            drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent)))
                            drawRect(accent, topLeft = Offset(0f, size.height - 2f), size = androidx.compose.ui.geometry.Size(size.width, 2f))
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%02d".format(i + 1), style = redesignTitle(32f, 600, accent).copy(fontStyle = FontStyle.Italic), modifier = Modifier.width(canvasPx(38f)))
                Text(game.title, style = redesignBody(27f, 500, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Canvas(Modifier.weight(1f).height(canvasPx(1f)).padding(horizontal = canvasPx(12f))) {
                    var x = 0f
                    while (x < size.width) {
                        drawRect(Color.White.copy(alpha = 0.24f), topLeft = Offset(x, 0f), size = androidx.compose.ui.geometry.Size(2f, size.height))
                        x += 7f
                    }
                }
                Text("p. ${2 + i * 2}", style = redesignMono(20f, 500, GamesTabMuted))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .height(canvasPx(64f))
                    .background(accent, RoundedCornerShape(canvasPx(8f)))
                    .clickable(onClick = onOpen)
                    .padding(horizontal = canvasPx(30f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(canvasPx(14f)),
            ) {
                Text("A", style = redesignBody(20f, 700, Color(0xFF161016)))
                Text("Open issue", style = redesignTitle(28f, 700, Color(0xFF161016)))
            }
            Spacer(Modifier.weight(1f))
            Text("UP / DOWN · FLIP", style = redesignMono(20f, 500, GamesTabMuted))
        }
    }
}

@Composable
private fun GamesPlaylistNewsstand(
    issues: List<GamesPlaylistIssue>,
    index: Int,
    gameArtwork: Map<String, String>,
    accent: Color,
    enter: () -> Float,
    onSelect: (Int) -> Unit,
    onNewPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val newsScale = canvasScale()
    val newsDensity = LocalDensity.current.density
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(canvasPx(48f)), verticalAlignment = Alignment.CenterVertically) {
            Text("On the newsstand", style = redesignTitle(32f, 600, GamesTabText))
            Spacer(Modifier.weight(1f))
            Text("${issues.size} ISSUES", style = redesignMono(20f, 600, GamesTabMuted))
        }
        Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(Color.White.copy(alpha = 0.16f)))
        val windowStart = if (issues.size <= 4) 0 else (index - 1).coerceIn(0, issues.size - 4)
        issues.drop(windowStart).take(4).forEachIndexed { slot, issue ->
            val i = windowStart + slot
            val selected = i == index
            val star = issue.games.firstOrNull()
            val art = rememberArtworkBitmap(context, star?.let { gameArtwork[it.id] }, 256)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(137f))
                    .graphicsLayer {
                        val delay = 100f + slot * 55f
                        val u = ((enter() * 680f - delay) / 380f).coerceIn(0f, 1f)
                        val eased = GamesTabEase.transform(u)
                        alpha = eased
                        translationX = (1f - eased) * 28f * newsScale * newsDensity
                    }
                    .clickable { onSelect(i) }
                    .drawBehind {
                        drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                        if (selected) {
                            drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.05f), Color.Transparent)))
                            drawRect(accent, topLeft = Offset(0f, size.height - 3f), size = androidx.compose.ui.geometry.Size(size.width, 3f))
                        }
                    }
                    .padding(horizontal = canvasPx(12f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(canvasPx(20f)),
            ) {
                Box(
                    Modifier
                        .size(canvasPx(68f), canvasPx(96f))
                        .graphicsLayer { if (selected) { rotationZ = -6f; translationY = -3f; scaleX = 1.04f; scaleY = 1.04f } }
                        .clip(RoundedCornerShape(canvasPx(2f)))
                        .background(Color(0xFF1B1A20)),
                ) {
                    if (art != null) Image(art, issue.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f)) {
                    Text(issue.title, style = redesignTitle(35f, 600, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(canvasPx(12f)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("No. ${issue.issue} · ${if (issue.auto) "Auto" else "Yours"}", style = redesignMono(20f, 600, if (selected) accent else GamesTabMuted))
                        Spacer(Modifier.weight(1f))
                        Text("${issue.games.size}", style = redesignTitle(36f, 600, accent))
                        Spacer(Modifier.width(canvasPx(10f)))
                        Text("GAMES", style = redesignMono(20f, 600, GamesTabMuted))
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(canvasPx(78f)).clickable(onClick = onNewPlaylist).padding(horizontal = canvasPx(12f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(18f)),
        ) {
            Text("+", style = redesignTitle(32f, 600, accent))
            Text("New playlist", style = redesignTitle(28f, 500, GamesTabMuted))
        }
    }
}

@Composable
private fun GamesPlaylistBackIssue(
    issue: GamesPlaylistIssue,
    gameHeroArtwork: Map<String, String>,
    gameArtwork: Map<String, String>,
    showArt: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val star = issue.games.firstOrNull()
    val path = star?.let { gameHeroArtwork[it.id] ?: gameArtwork[it.id] }
    val art = rememberArtworkBitmap(context, path, 640)
    Box(
        modifier
            .clip(RoundedCornerShape(canvasPx(3f)))
            .background(if (showArt) Color(0xFF29272E) else Color(0xFFA89C89))
            .border(canvasPx(1f), Color.White.copy(alpha = 0.13f), RoundedCornerShape(canvasPx(3f))),
    ) {
        if (showArt && art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.65f)
    }
}

@Composable
private fun GamesPlaylistCover(
    issue: GamesPlaylistIssue,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    userName: String,
    detailMs: () -> Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val star = issue.games.firstOrNull()
    val hero = rememberArtworkBitmap(context, star?.let { gameHeroArtwork[it.id] ?: gameArtwork[it.id] }, 900)
    val date = remember { SimpleDateFormat("MMMM yyyy", Locale.US).format(Date()) }
    val lines = issue.games.take(3)
    val more = (issue.games.size - lines.size).coerceAtLeast(0)
    Box(
        modifier
            .clip(RoundedCornerShape(canvasPx(3f)))
            .background(Color(0xFF19171C)),
    ) {
        if (hero != null) Image(hero, star?.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x7A0C0B0F),
                    0.12f to Color(0x1F0C0B0F),
                    0.25f to Color.Transparent,
                    0.52f to Color.Transparent,
                    0.63f to Color(0x4D0C0B0F),
                    0.80f to Color(0xC20C0B0F),
                    1f to Color(0xF00C0B0F),
                ),
            ),
        )
        Box(Modifier.fillMaxHeight().width(canvasPx(12f)).background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.White.copy(alpha = 0.12f), Color.Transparent))))
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = canvasPx(28f), end = canvasPx(26f), top = canvasPx(17f))
                .fillMaxWidth()
                .graphicsLayer {
                    val mast = playlistPop(detailMs(), 220f, 320f)
                    alpha = mast
                    translationY = (1f - mast) * 12f
                    scaleX = 0.94f + 0.06f * mast
                    scaleY = 0.94f + 0.06f * mast
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("RIFT", style = redesignTitle(82f, 700, Color.White).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(canvasSp(-0.065f * 82f), androidx.compose.ui.unit.TextUnitType.Sp)))
                Text("MONTHLY", style = redesignMono(20f, 600, Color.White).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(canvasSp(0.32f * 20f), androidx.compose.ui.unit.TextUnitType.Sp)))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Issue ${issue.issue}", style = redesignBody(20f, 700, Color.White), maxLines = 1, softWrap = false)
                Text(date, style = redesignBody(20f, 500, Color.White), maxLines = 1, softWrap = false)
                Text("Free with Rift", style = redesignBody(20f, 500, Color.White), maxLines = 1, softWrap = false)
            }
        }
        GamesPlaylistBurst(
            more,
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = canvasPx(6f), y = canvasPx(190f))
                .size(canvasPx(150f))
                .graphicsLayer {
                    val now = detailMs()
                    val burst = playlistBurst(now)
                    alpha = if (now >= 610f) 1f else 0f
                    rotationZ = burst.rotation
                    scaleX = burst.scale
                    scaleY = burst.scale
                },
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = canvasPx(28f), end = canvasPx(24f), bottom = canvasPx(23f))) {
            Text(
                "COVER STAR · ${gamesPlaylistStar(star?.title).uppercase(Locale.US)}",
                style = redesignMono(20f, 600, Color(0xFFFFD9BD)),
                modifier = Modifier.graphicsLayer {
                    val starPop = playlistPop(detailMs(), 295f, 320f)
                    alpha = starPop
                    translationY = (1f - starPop) * 12f
                },
            )
            Spacer(Modifier.height(canvasPx(9f)))
            Text(
                issue.coverTitle,
                style = redesignTitle(if (issue.coverTitle.length > 11) 59f else 88f, 700, Color.White).copy(fontStyle = FontStyle.Italic),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    val titlePop = playlistPop(detailMs(), 370f, 320f)
                    alpha = titlePop
                    translationY = (1f - titlePop) * 12f
                    scaleX = 0.94f + 0.06f * titlePop
                    scaleY = 0.94f + 0.06f * titlePop
                },
            )
            Spacer(Modifier.height(canvasPx(17f)))
            lines.forEachIndexed { i, game ->
                Row(
                    Modifier.graphicsLayer {
                        val line = playlistTick(detailMs(), 360f + i * 85f, 340f)
                        alpha = line
                        translationX = (1f - line) * -34f
                        rotationZ = (1f - line) * -3f
                    },
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
                ) {
                    Text("%02d".format(i + 1), style = redesignMono(20f, 600, Color(0xFFFFB0A5)))
                    Text(game.title, style = redesignTitle(26f, 600, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(canvasPx(20f)))
            Row(
                Modifier.graphicsLayer {
                    val strip = playlistTick(detailMs(), 340f, 340f)
                    alpha = strip
                    translationY = (1f - strip) * 18f
                },
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(canvasPx(8f)),
            ) {
                issue.games.take(3).forEach { game ->
                    val thumb = rememberArtworkBitmap(context, gameArtwork[game.id], 128)
                    Box(Modifier.size(canvasPx(53f), canvasPx(77f)).border(canvasPx(1f), Color.White.copy(alpha = 0.32f)).background(Color(0xFF1B1A20))) {
                        if (thumb != null) Image(thumb, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                Column(
                    Modifier.weight(1f).height(canvasPx(77f)).background(Color(0xFFEEE9DF)).padding(horizontal = canvasPx(13f), vertical = canvasPx(8f)),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("SUBSCRIBER", style = redesignMono(20f, 700, Color(0xFFA83E3E)))
                    Text(userName.ifBlank { "Rift" }, style = redesignTitle(28f, 700, Color(0xFF211E22)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${issue.games.size} GAMES", style = redesignMono(20f, 600, Color(0xFF57515A)))
                }
                GamesPlaylistBarcode(issue.issue)
            }
        }
    }
}

@Composable
private fun GamesPlaylistBurst(more: Int, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = 10f }) {
            val path = Path()
            val cx = size.width / 2f
            val cy = size.height / 2f
            for (i in 0 until 32) {
                val a = -Math.PI / 2 + i * Math.PI / 16
                val r = if (i % 2 == 0) size.minDimension * 0.495f else size.minDimension * 0.39f
                val x = cx + cos(a).toFloat() * r
                val y = cy + sin(a).toFloat() * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Color(0xFFF0D45C))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.graphicsLayer { rotationZ = 10f }) {
            Text("PLUS!", style = redesignTitle(30f, 700, Color(0xFF19151A)))
            Text("$more more", style = redesignTitle(28f, 700, Color(0xFF19151A)))
            Text("INSIDE", style = redesignMono(20f, 600, Color(0xFF19151A)))
        }
    }
}

@Composable
private fun GamesPlaylistBarcode(issue: String) {
    Column(
        Modifier.size(canvasPx(83f), canvasPx(77f)).background(Color(0xFFF3F0E8)).padding(canvasPx(6f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(canvasPx(39f))) {
            var x = 4f
            var seed = (issue.toIntOrNull() ?: 1) * 17 + 31
            while (x < size.width - 4f) {
                seed = (seed * 9301 + 49297) % 233280
                val w = 1f + (seed % 4)
                drawRect(Color(0xFF17161A), topLeft = Offset(x, 3f), size = androidx.compose.ui.geometry.Size(w, size.height - 6f))
                seed = (seed * 9301 + 49297) % 233280
                x += w + 1f + (seed % 3)
            }
        }
        Text(issue, style = redesignMono(20f, 600, Color(0xFF211E22)))
    }
}

@Composable
private fun GamesPlaylistContents(
    issue: GamesPlaylistIssue,
    others: List<GamesPlaylistIssue>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    page: Int,
    gameIndex: Int,
    progress: () -> Float,
    closing: Boolean,
    accent: Color,
    onSelectGame: (Int) -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onBack: () -> Unit,
    onSwitch: (String) -> Unit,
) {
    val context = LocalContext.current
    val shown = issue.games.drop(page * 6).take(6)
    val date = remember { SimpleDateFormat("MMMM yyyy", Locale.US).format(Date()).uppercase(Locale.US) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = canvasPx(56f), end = canvasPx(56f), top = canvasPx(GamesContentTopPx + 22f - GamesTabBarTopPx - GamesTabBarHeightPx), bottom = canvasPx(GamesFooterHeightPx + 20f))
            .graphicsLayer {
                val ms = progress()
                if (closing) {
                    val u = (ms / 220f).coerceIn(0f, 1f)
                    alpha = u
                    translationX = (1f - u) * 30f
                } else {
                    val u = ((ms - 210f) / 460f).coerceIn(0f, 1f)
                    alpha = if (ms <= 0f) 0f else 1f
                    translationY = (1f - GamesTabEase.transform(u)) * 14f
                }
            },
    ) {
        Row(Modifier.fillMaxWidth().height(canvasPx(88f)), verticalAlignment = Alignment.Bottom) {
            Column {
                Text("RIFT MONTHLY · ISSUE ${issue.issue} · $date", style = redesignMono(20f, 600, accent))
                Spacer(Modifier.height(canvasPx(8f)))
                Text("Inside ${issue.title}", style = redesignTitle(54f, 700, GamesTabText), maxLines = 1)
            }
            Spacer(Modifier.width(canvasPx(32f)))
            Text(issue.description, style = redesignTitle(28f, 500, GamesTabMuted).copy(fontStyle = FontStyle.Italic), modifier = Modifier.padding(bottom = canvasPx(5f)))
            Spacer(Modifier.weight(1f))
            Text("Back to cover", style = redesignTitle(27f, 500, GamesTabText), modifier = Modifier.clickable(onClick = onBack).padding(bottom = canvasPx(8f)))
        }
        Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(Color.White.copy(alpha = 0.16f)))
        Spacer(Modifier.height(canvasPx(36f)))
        val shelfY = canvasPx(350f)
        Row(
            Modifier.fillMaxWidth().weight(1f).drawBehind {
                val y = shelfY.toPx()
                drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 1f)
            },
            horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
        ) {
            shown.forEachIndexed { slot, game ->
                val absolute = page * 6 + slot
                val focused = absolute == gameIndex
                val art = rememberArtworkBitmap(context, gameArtwork[game.id], 512)
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val ms = progress()
                            val enterGame = if (closing) {
                                (ms / 220f).coerceIn(0f, 1f)
                            } else {
                                GamesTabEase.transform(((ms - (210f + slot * 65f)) / 460f).coerceIn(0f, 1f))
                            }
                            alpha = enterGame
                            translationX = (1f - enterGame) * (54f + (slot % 2) * 12f)
                            translationY = (1f - enterGame) * (if (slot < 3) 12f else 24f)
                            scaleX = 0.95f + 0.05f * enterGame
                            scaleY = 0.95f + 0.05f * enterGame
                        }
                        .clickable {
                            onSelectGame(absolute)
                            onOpenGame(game)
                        },
                ) {
                    Box(Modifier.fillMaxWidth().height(canvasPx(350f)), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.86f)
                                .height(canvasPx(330f))
                                .graphicsLayer {
                                    if (focused) {
                                        translationY = -10f
                                        scaleX = 1.025f
                                        scaleY = 1.025f
                                        rotationY = -5f
                                        rotationX = 2f
                                    }
                                },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            else Box(Modifier.fillMaxSize().background(Color(0xFF1B1A20)), contentAlignment = Alignment.Center) {
                                Text(game.title, style = redesignTitle(26f, 600, GamesTabText), maxLines = 3)
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(canvasPx(3f)).background(if (focused) accent else Color.Transparent))
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text(game.title, style = redesignTitle(29f, 600, GamesTabText), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.height(canvasPx(64f)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(absolute + 1), style = redesignTitle(28f, 600, accent).copy(fontStyle = FontStyle.Italic))
                        Spacer(Modifier.width(canvasPx(12f)))
                        Text(game.system.label.uppercase(Locale.US), style = redesignMono(20f, 600, accent))
                        Spacer(Modifier.weight(1f))
                        Text("p. ${2 + absolute * 2}", style = redesignMono(20f, 500, GamesTabMuted))
                    }
                    val lastMs = playlistPlaytimeEntry(playtime, game)?.lastPlayedEpochMs ?: 0L
                    Text(
                        if (lastMs <= 0L) "Not played yet" else "Last played ${gamesTabLastPlayedShort(lastMs).lowercase(Locale.US)}",
                        style = redesignBody(26f, 500, GamesTabMuted),
                        maxLines = 1,
                    )
                }
            }
            repeat((6 - shown.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
        Row(
            Modifier.fillMaxWidth().height(canvasPx(64f)).drawBehind { drawLine(GamesTabLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("OTHER ISSUES", style = redesignMono(20f, 600, GamesTabMuted), modifier = Modifier.padding(end = canvasPx(8f)))
            val issueRule = canvasPx(8f)
            others.take(4).forEach { other ->
                Row(
                    Modifier
                        .weight(1f)
                        .clickable { onSwitch(other.key) }
                        .drawBehind {
                            val inset = issueRule.toPx()
                            drawLine(GamesTabLine, Offset(0f, inset), Offset(0f, size.height - inset), 1f)
                        }
                        .padding(horizontal = canvasPx(22f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                ) {
                    Text(other.issue, style = redesignMono(20f, 600, accent))
                    Text(other.title, style = redesignTitle(27f, 500, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${other.games.size}", style = redesignTitle(28f, 600, accent))
                }
            }
        }
    }
}

private data class PlaylistCoverMotion(
    val alpha: Float,
    val tx: Float,
    val ty: Float,
    val rz: Float,
    val ry: Float,
    val scale: Float,
)

private data class PlaylistBurstMotion(val scale: Float, val rotation: Float)

private fun playlistTick(timeMs: Float, delayMs: Float, durationMs: Float): Float {
    if (timeMs >= 1390f) return 1f
    return GamesTabEase.transform(((timeMs - delayMs) / durationMs).coerceIn(0f, 1f))
}

private fun playlistPop(timeMs: Float, delayMs: Float, durationMs: Float): Float =
    playlistTick(timeMs, delayMs, durationMs)

private fun playlistBurst(timeMs: Float): PlaylistBurstMotion {
    val t = ((timeMs - 610f) / 440f).coerceIn(0f, 1f)
    return if (t < 0.65f) {
        val u = t / 0.65f
        PlaylistBurstMotion(0.15f + 1.00f * u, -38f + 46f * u)
    } else {
        val u = (t - 0.65f) / 0.35f
        PlaylistBurstMotion(1.15f - 0.15f * u, 8f - 8f * u)
    }
}

private fun playlistCoverMotion(enter: Float, openT: Float, flipOut: Float, flipIn: Float, flipDir: Int, closing: Boolean): PlaylistCoverMotion {
    if (openT > 0f && flipOut <= 0f && flipIn >= 1f) {
        val t = openT
        // Close runs the prototype path forward over 500 ms:
        // -240 / -100° / -3° through -80 / -35° at 0.4, easing (.2,.8,.2,1).
        val tx: Float
        val ry: Float
        val rz: Float
        if (closing && t < 1f) {
            // openT still means "open amount". Close progress is 1 - openT.
            val c = 1f - t
            if (c < 0.4f) {
                val u = c / 0.4f
                tx = -240f + 160f * u
                ry = -100f + 65f * u
                rz = -3f
            } else {
                val u = (c - 0.4f) / 0.6f
                tx = -80f + 80f * u
                ry = -35f + 35f * u
                rz = -3f + 3f * u
            }
            val alpha = (c / 0.4f).coerceIn(0f, 1f)
            return PlaylistCoverMotion(alpha, tx, 0f, rz, ry, 1f)
        }
        tx = when {
            t < 0.45f -> -100f * (t / 0.45f)
            else -> -100f + (-230f) * ((t - 0.45f) / 0.55f)
        }
        ry = when {
            t < 0.45f -> -48f * (t / 0.45f)
            else -> -48f + (-57f) * ((t - 0.45f) / 0.55f)
        }
        rz = when {
            t < 0.45f -> -2f * (t / 0.45f)
            else -> -2f + (-2f) * ((t - 0.45f) / 0.55f)
        }
        return PlaylistCoverMotion(1f - t, tx, 0f, rz, ry, 1f)
    }
    if (flipOut > 0f) {
        val t = flipOut
        val dir = flipDir.toFloat()
        val tx = if (t < 0.55f) -45f * dir * (t / 0.55f) else -45f * dir + (-105f * dir) * ((t - 0.55f) / 0.45f)
        val rz = if (t < 0.55f) -3f * dir * (t / 0.55f) else -3f * dir + (-4f * dir) * ((t - 0.55f) / 0.45f)
        val ry = if (t < 0.55f) -45f * dir * (t / 0.55f) else -45f * dir + (-43f * dir) * ((t - 0.55f) / 0.45f)
        val alpha = if (t < 0.55f) 1f else 1f - (t - 0.55f) / 0.45f
        return PlaylistCoverMotion(alpha, tx, 0f, rz, ry, 1f)
    }
    if (flipIn < 1f) {
        val t = flipIn
        val dir = flipDir.toFloat()
        val tx = when {
            t < 0.45f -> 120f * dir + (35f * dir - 120f * dir) * (t / 0.45f)
            t < 0.82f -> 35f * dir + (-5f * dir - 35f * dir) * ((t - 0.45f) / 0.37f)
            else -> -5f * dir + (5f * dir) * ((t - 0.82f) / 0.18f)
        }
        val rz = when {
            t < 0.45f -> 6f * dir + (2f * dir - 6f * dir) * (t / 0.45f)
            t < 0.82f -> 2f * dir + (-1f * dir - 2f * dir) * ((t - 0.45f) / 0.37f)
            else -> -1f * dir + dir * ((t - 0.82f) / 0.18f)
        }
        val ry = when {
            t < 0.45f -> 78f * dir + (25f * dir - 78f * dir) * (t / 0.45f)
            t < 0.82f -> 25f * dir + (-4f * dir - 25f * dir) * ((t - 0.45f) / 0.37f)
            else -> -4f * dir + 4f * dir * ((t - 0.82f) / 0.18f)
        }
        return PlaylistCoverMotion((t / 0.45f).coerceIn(0f, 1f), tx, 0f, rz, ry, 1f)
    }
    val u = enter
    val ty = when {
        u < 0.66f -> 100f + (-108f) * (u / 0.66f)
        u < 0.84f -> -8f + 10f * ((u - 0.66f) / 0.18f)
        else -> 2f + (-2f) * ((u - 0.84f) / 0.16f)
    }
    val rz = when {
        u < 0.66f -> -8f + 9.8f * (u / 0.66f)
        u < 0.84f -> 1.8f + (-2.4f) * ((u - 0.66f) / 0.18f)
        else -> -0.6f + 0.6f * ((u - 0.84f) / 0.16f)
    }
    val tx = (1f - u) * -38f
    val scale = 0.96f + 0.04f * (u / 0.66f).coerceAtMost(1f)
    return PlaylistCoverMotion(0.15f + 0.85f * u.coerceAtMost(1f), tx, if (u >= 1f) 0f else ty, if (u >= 1f) 0f else rz, 0f, if (u >= 1f) 1f else scale)
}

private fun gamesPlaylistStar(title: String?): String {
    if (title.isNullOrBlank()) return "Rift"
    val marker = "Breath of the Wild"
    if (title.contains(marker, ignoreCase = true)) return marker
    return title.substringAfterLast(": ").substringAfter("The Legend of Zelda ").trim().ifBlank { title }
}

private fun gamesPlaylistTint(issue: GamesPlaylistIssue): Color = when (issue.key) {
    "favorites" -> Color(0xFFD3994E)
    "surprise" -> Color(0xFF795BBE)
    "continue" -> Color(0xFF6F9184)
    "most-played" -> Color(0xFFBE4D48)
    else -> Color(0xFFE05C5C)
}
