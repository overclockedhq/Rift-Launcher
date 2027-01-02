package com.overclocked.launcher.ui.components

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GamesViewMode
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.screens.LibraryArtMode
import com.overclocked.launcher.ui.screens.LibrarySortMode
import com.overclocked.launcher.ui.screens.LibrarySubTab

@Composable
internal fun rememberGamesContentMotion(key: Any, direction: Int, reduce: Boolean): Modifier {
    var primed by remember { mutableStateOf(false) }
    val progress = remember(key) { Animatable(if (!primed || reduce) 1f else 0f) }
    LaunchedEffect(key, reduce) {
        if (reduce || !primed) {
            progress.snapTo(1f)
            primed = true
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(260, easing = GamesTabEase))
        }
    }
    val scale = canvasScale()
    val density = LocalDensity.current.density
    return Modifier.graphicsLayer {
        val u = progress.value
        alpha = u
        translationX = (1f - u) * 24f * direction * scale * density
    }
}

/**
 * 260 ms crossfade plus a 24 px directional slide. The outgoing pane
 * stays composed and slides out the opposite way. [direction] is +1
 * when moving right and -1 when moving left.
 */
@Composable
internal fun GamesTabCrossfade(
    key: Any,
    direction: Int,
    reduce: Boolean,
    previewMs: Float? = null,
    outgoing: (@Composable () -> Unit)? = null,
    content: @Composable (Any) -> Unit,
) {
    val scale = canvasScale()
    val density = LocalDensity.current.density
    val slide = (24f * scale * density).toInt().coerceAtLeast(1)
    if (previewMs != null) {
        val u = gamesTabEaseProgress(previewMs, 260f, false)
        Box(Modifier.fillMaxSize()) {
            if (outgoing != null) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = 1f - u
                        translationX = -direction * slide * u
                    },
                ) { outgoing() }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = u
                    translationX = (1f - u) * direction * slide
                },
            ) { content(key) }
        }
        return
    }
    androidx.compose.animation.AnimatedContent(
        targetState = key,
        transitionSpec = {
            val dir = direction
            val enter = androidx.compose.animation.fadeIn(tween(if (reduce) 0 else 260, easing = GamesTabEase)) +
                androidx.compose.animation.slideInHorizontally(tween(if (reduce) 0 else 260, easing = GamesTabEase)) { dir * slide }
            val exit = androidx.compose.animation.fadeOut(tween(if (reduce) 0 else 260, easing = GamesTabEase)) +
                androidx.compose.animation.slideOutHorizontally(tween(if (reduce) 0 else 260, easing = GamesTabEase)) { -dir * slide }
            enter.togetherWith(exit)
        },
        label = "games-tab-crossfade",
    ) { shown ->
        content(shown)
    }
}

internal data class GamesTabHeaderModel(
    val title: String,
    val subtitle: String,
    val counts: List<GamesHeaderCount>,
    val hints: List<Pair<String, String>>,
)

internal fun gamesTabHeaderModel(
    subTab: LibrarySubTab,
    playlistsView: Boolean,
    libraryViewMode: GamesViewMode,
    overlaySystem: GameSystem?,
    games: List<GameEntry>,
    systems: List<GameSystem>,
    playtime: Map<String, PlaytimeEntry>,
    foldersLinked: Int,
    emulator: String,
    playlistCount: Int,
    playlistGames: Int = 0,
    playlistMinutes: Int = 0,
    playlistLastPlayed: String = "Never",
    playlistIssue: String = "001",
    playlistAuto: Boolean = true,
    playlistOpen: Boolean = false,
    favoritesIssue: Boolean = true,
): GamesTabHeaderModel {
    val playedToday = systems.count { system ->
        gamesTabPlayedToday(games.filter { it.system == system }, playtime)
    }
    return when {
        overlaySystem != null -> {
            val systemGames = games.filter { it.system == overlaySystem }
            GamesTabHeaderModel(
                title = overlaySystem.label,
                subtitle = "All games · $foldersLinked game folders · via $emulator",
                counts = listOf(
                    GamesHeaderCount("${systemGames.size}", "Games"),
                    GamesHeaderCount("$foldersLinked", "Game folders"),
                    GamesHeaderCount(emulator, "Emulator"),
                ),
                hints = listOf("+" to "Navigate", "A" to "Launch", "Y" to "Details", "X" to "Sort", "B" to "Back", "LT RT" to "Tabs"),
            )
        }
        subTab == LibrarySubTab.REFORGE -> GamesTabHeaderModel(
            title = "ReFORGE",
            subtitle = "Native recomp downloads for Android · bring your own copy",
            counts = listOf(
                GamesHeaderCount("142", "Titles"),
                GamesHeaderCount("1", "You have this"),
                GamesHeaderCount("6", "Game patches"),
                GamesHeaderCount("24", "Platforms"),
            ),
            hints = listOf("+" to "Navigate", "A" to "Open", "B" to "Back", "LT RT" to "Tabs"),
        )
        subTab == LibrarySubTab.MILESTONES -> GamesTabHeaderModel(
            title = "Milestones",
            subtitle = "Your history, one milestone at a time",
            counts = emptyList(),
            hints = emptyList(),
        )
        subTab == LibrarySubTab.ACHIEVEMENTS -> GamesTabHeaderModel(
            title = "Achievements",
            subtitle = "RetroAchievements",
            counts = emptyList(),
            hints = emptyList(),
        )
        playlistsView -> GamesTabHeaderModel(
            title = "Playlists",
            subtitle = "Every playlist is an issue",
            counts = if (favoritesIssue) {
                listOf(
                    GamesHeaderCount("$playlistGames", "Games"),
                    GamesHeaderCount(gamesPlaylistTimeLabel(playlistMinutes), "Total time"),
                    GamesHeaderCount(playlistLastPlayed, "Last played"),
                )
            } else {
                listOf(
                    GamesHeaderCount("$playlistGames", "Games"),
                    GamesHeaderCount(playlistIssue, "Issue"),
                    GamesHeaderCount(if (playlistAuto) "Auto" else "Yours", "Playlist type"),
                )
            },
            hints = if (playlistOpen) {
                listOf("+" to "Navigate", "A" to "Details", "Y" to "Options", "B" to "Back to cover", "LT RT" to "Tabs")
            } else {
                listOf("+" to "Flip issues", "A" to "Open issue", "Y" to "Options", "B" to "Back", "LT RT" to "Tabs")
            },
        )
        libraryViewMode == GamesViewMode.LIST -> GamesTabHeaderModel(
            title = "List",
            subtitle = "Every game, A to Z",
            counts = listOf(
                GamesHeaderCount("${games.size}", "Games"),
                GamesHeaderCount("${systems.size}", "Consoles"),
                GamesHeaderCount("$playedToday", "Played today"),
            ),
            hints = listOf("+" to "Navigate", "A" to "Open", "B" to "Back", "LT RT" to "Tabs"),
        )
        libraryViewMode == GamesViewMode.COVER_FLOW -> GamesTabHeaderModel(
            title = "Cover Flow",
            subtitle = "Box art, one cover at a time",
            counts = listOf(
                GamesHeaderCount("${games.size}", "Games"),
                GamesHeaderCount("${systems.size}", "Consoles"),
                GamesHeaderCount("$playedToday", "Played today"),
            ),
            hints = listOf("+" to "Navigate", "A" to "Open", "B" to "Back", "LT RT" to "Tabs"),
        )
        else -> GamesTabHeaderModel(
            title = "Consoles",
            subtitle = "Consoles in your library",
            counts = listOf(
                GamesHeaderCount("${games.size}", "Games"),
                GamesHeaderCount("${systems.size}", "Consoles"),
                GamesHeaderCount("$playedToday", "Played today"),
            ),
            hints = listOf("+" to "Navigate", "A" to "Open", "Y" to "Options", "B" to "Back", "LT RT" to "Tabs"),
        )
    }
}

@Composable
internal fun GamesGlassConsoles(
    systems: List<GameSystem>,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    consoleArtwork: Map<String, String>,
    consoleArtworkFit: Map<String, ArtworkFit>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    emulatorLabelForSystem: (GameSystem) -> String,
    focusRequesters: MutableMap<String, FocusRequester>,
    initialSystem: GameSystem?,
    upTarget: FocusRequester?,
    onOpen: (GameSystem) -> Unit,
    onOpenOptions: (GameSystem) -> Unit,
    onRowFocused: (GameSystem) -> Unit,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit,
) {
    val rows = systems.map { system ->
        GamesConsoleRow(
            system = system,
            games = games.filter { it.system == system },
            emulator = emulatorLabelForSystem(system),
            artworkPath = consoleArtwork[system.name],
            artworkFit = consoleArtworkFit[system.name] ?: ArtworkFit.DEFAULT,
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = canvasPx(GamesContentTopPx), bottom = canvasPx(GamesFooterHeightPx))
            .then(
                rememberGamesContentMotion(
                    key = "consoles",
                    direction = 1,
                    reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current,
                ),
            ),
    ) {
        GamesConsolesOverview(
            rows = rows,
            playtime = playtime,
            gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork,
            focusRequesters = focusRequesters,
            initialSystem = initialSystem,
            onOpen = onOpen,
            onOpenOptions = onOpenOptions,
            onRowFocused = onRowFocused,
            upTarget = upTarget,
        )
    }
    onRegisterEntryClaim {
        val target = initialSystem ?: systems.firstOrNull()
        target != null && runCatching { focusRequesters[target.name]?.requestFocus(); true }.getOrDefault(false)
    }
}

@Composable
internal fun GamesGlassConsolePage(
    systems: List<GameSystem>,
    system: GameSystem,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    consoleArtwork: Map<String, String>,
    consoleArtworkFit: Map<String, ArtworkFit>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String>,
    emulatorLabelForSystem: (GameSystem) -> String,
    foldersLinked: Int,
    driveMode: ClusterTune.DriveMode?,
    tileSpan: Int,
    emulator: String,
    sortMode: LibrarySortMode,
    artMode: LibraryArtMode,
    viewMode: String,
    onSort: (LibrarySortMode) -> Unit,
    onArt: (LibraryArtMode) -> Unit,
    onView: (String) -> Unit,
    onSwitchConsole: (GameSystem) -> Unit,
    onLaunch: (GameEntry) -> Unit,
    onDetails: (GameEntry) -> Unit,
    onOpenOptions: () -> Unit,
    onPickFolder: () -> Unit,
    onClose: () -> Unit,
) {
    val rows = systems.map { item ->
        GamesConsoleRow(
            system = item,
            games = games.filter { it.system == item },
            emulator = emulatorLabelForSystem(item),
            artworkPath = consoleArtwork[item.name],
            artworkFit = consoleArtworkFit[item.name] ?: ArtworkFit.DEFAULT,
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = canvasPx(GamesContentTopPx), bottom = canvasPx(GamesFooterHeightPx))
            ,
    ) {
        GamesConsolePage(
            model = GamesConsolePageModel(
                systems = rows,
                system = system,
                games = games.filter { it.system == system },
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                gameLogoArtwork = gameLogoArtwork,
                foldersLinked = foldersLinked,
                driveMode = driveMode,
                tileSpan = tileSpan,
                emulator = emulator,
            ),
            sortMode = sortMode,
            artMode = artMode,
            viewMode = viewMode,
            onSort = onSort,
            onArt = onArt,
            onView = onView,
            onSwitchConsole = onSwitchConsole,
            onLaunch = onLaunch,
            onDetails = onDetails,
            onOpenOptions = onOpenOptions,
            onPickFolder = onPickFolder,
            onClose = onClose,
        )
    }
}
