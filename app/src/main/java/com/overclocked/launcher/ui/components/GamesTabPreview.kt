package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry

/** Paparazzi host for the Sally Games tab at the 832 x 468 glass canvas. */
@Composable
internal fun GamesTabPreviewHost(
    preview: GamesTabPreview,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    wallpaper: (@Composable () -> Unit)? = null,
) {
    val systems = listOf(
        GameSystem.SWITCH, GameSystem.PS2, GameSystem.PSP, GameSystem.GAMECUBE,
        GameSystem.PS3, GameSystem.XBOX360, GameSystem.PC, GameSystem.MAC,
    )
    val rows = systems.map { system ->
        GamesConsoleRow(
            system = system,
            games = games.filter { it.system == system },
            emulator = system.defaultEmulator,
            artworkPath = null,
            artworkFit = ArtworkFit.DEFAULT,
        )
    }
    val sectionFocus = remember { FocusRequester() }
    val viewFocus = remember { FocusRequester() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    CompositionLocalProvider(LocalCanvasScale provides (832f / 1920f)) {
        Box(Modifier.fillMaxSize().background(GamesTabBg)) {
            if (wallpaper != null) {
                wallpaper()
            } else {
                val context = LocalContext.current
                val wall = rememberArtworkBitmap(
                    context,
                    File("src/test/resources/preview/games-tab-wallpaper.jpg").absolutePath,
                    maxDim = 1920,
                )
                if (wall != null) {
                    Image(wall, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            GamesListHazeLayer()
            val contentKey = "${preview.section}-${preview.view}-${preview.overlayConsole}"
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = canvasPx(GamesContentTopPx), bottom = canvasPx(GamesFooterHeightPx)),
            ) {
                GamesContentTransition(
                    key = contentKey,
                    direction = 1,
                    reduce = false,
                    previewMs = preview.timeMs,
                ) {
                    when {
                        preview.overlayConsole -> {
                            val row = rows.first()
                            GamesConsolePage(
                                model = GamesConsolePageModel(
                                    systems = rows,
                                    system = row.system,
                                    games = row.games.ifEmpty { games.take(5) },
                                    playtime = playtime,
                                    gameArtwork = gameArtwork,
                                    gameHeroArtwork = gameArtwork,
                                    gameLogoArtwork = emptyMap(),
                                    foldersLinked = 3,
                                    driveMode = null,
                                    tileSpan = 1,
                                    emulator = row.emulator,
                                ),
                                sortMode = com.overclocked.launcher.ui.screens.LibrarySortMode.RECENT,
                                artMode = com.overclocked.launcher.ui.screens.LibraryArtMode.AUTO,
                                viewMode = "Grid",
                                preview = preview,
                                onSort = {},
                                onArt = {},
                                onView = {},
                                onSwitchConsole = {},
                                onLaunch = {},
                                onDetails = {},
                                onOpenOptions = {},
                                onPickFolder = {},
                                onClose = {},
                            )
                        }
                        preview.view == 2 -> {
                            Box(Modifier.fillMaxSize().background(Color.Transparent))
                            CoverFlowLibrary(
                                games = games.sortedBy { it.title.lowercase() },
                                gameArtwork = gameArtwork,
                                gameMetadata = emptyMap(),
                                emulatorLabelFor = { it.system.defaultEmulator },
                                playtime = playtime,
                                isFavorite = { false },
                                onLaunchGame = {},
                                onToggleFavorite = {},
                                onFetchMetadata = {},
                            )
                        }
                        preview.section == 1 -> {
                            val fade = if (preview.timeMs != null) 1f - gamesTabEaseProgress(preview.timeMs, 260f, false) else 0f
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade }) {
                                GamesConsolesOverview(
                                    rows = rows,
                                    playtime = playtime,
                                    gameArtwork = gameArtwork,
                                    gameHeroArtwork = gameArtwork,
                                    focusRequesters = requesters,
                                    initialSystem = rows.first().system,
                                    preview = preview.copy(settled = true, section = 0, timeMs = null),
                                    onOpen = {},
                                    onOpenOptions = {},
                                )
                            }
                        }
                        preview.view == 3 -> {
                            Box(Modifier.fillMaxSize().background(Color.Transparent))
                        }
                        else -> GamesConsolesOverview(
                            rows = rows,
                            playtime = playtime,
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameArtwork,
                            focusRequesters = requesters,
                            initialSystem = rows.getOrNull(preview.focusedConsole)?.system,
                            preview = preview,
                            onOpen = {},
                            onOpenOptions = {},
                        )
                    }
                }
            }
            val title = when {
                preview.overlayConsole -> rows.first().system.label
                preview.section == 1 -> "ReFORGE"
                preview.view == 1 -> "List"
                preview.view == 2 -> "Cover Flow"
                preview.view == 3 -> "Playlists"
                else -> "Consoles"
            }
            val subtitle = when {
                preview.overlayConsole -> "All games · 3 game folders · via ${rows.first().emulator}"
                preview.section == 1 -> "Native recomp downloads for Android · bring your own copy"
                preview.view == 1 -> "Every game, A to Z"
                preview.view == 2 -> "Box art, one cover at a time"
                preview.view == 3 -> "Every playlist is an issue"
                else -> "Consoles in your library"
            }
            val counts = when {
                preview.overlayConsole -> listOf(
                    GamesHeaderCount("${rows.first().games.size}", "Games"),
                    GamesHeaderCount("3", "Game folders"),
                    GamesHeaderCount(rows.first().emulator, "Emulator"),
                )
                preview.section == 1 -> listOf(
                    GamesHeaderCount("142", "Titles"),
                    GamesHeaderCount("1", "You have this"),
                    GamesHeaderCount("6", "Game patches"),
                    GamesHeaderCount("24", "Platforms"),
                )
                preview.view == 3 -> listOf(
                    GamesHeaderCount("${games.take(5).size}", "Games"),
                    GamesHeaderCount(gamesPlaylistTimeLabel(playtime.values.sumOf { it.totalMinutes }), "Total time"),
                    GamesHeaderCount("Today", "Last played"),
                )
                else -> listOf(
                    GamesHeaderCount("${games.size}", "Games"),
                    GamesHeaderCount("${rows.size}", "Consoles"),
                    GamesHeaderCount("2", "Played today"),
                )
            }
            GamesSharedChrome(
                section = preview.section,
                view = preview.view,
                reforgeViews = preview.section == 1,
                title = title,
                subtitle = subtitle,
                counts = counts,
                hints = when {
                    preview.overlayConsole -> listOf("+" to "Navigate", "A" to "Launch", "Y" to "Details", "X" to "Sort", "B" to "Back", "LT RT" to "Tabs")
                    preview.view == 3 && preview.playlistOpen -> listOf("+" to "Navigate", "A" to "Details", "Y" to "Options", "B" to "Back to cover", "LT RT" to "Tabs")
                    preview.view == 3 -> listOf("+" to "Flip issues", "A" to "Open issue", "Y" to "Options", "B" to "Back", "LT RT" to "Tabs")
                    else -> listOf("+" to "Navigate", "A" to "Open", "Y" to "Options", "B" to "Back", "LT RT" to "Tabs")
                },
                onSection = {},
                onView = {},
                onDown = {},
                sectionFocus = sectionFocus,
                viewFocus = viewFocus,
                preview = preview,
                tightCounts = preview.view == 3,
            )
            if (preview.view == 3 && preview.section == 0) {
                GamesPlaylistsMagazine(
                    games = games,
                    playtime = playtime,
                    playlists = emptyList(),
                    installedApps = emptyList(),
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameArtwork,
                    userName = "TournamentChris",
                    preview = preview,
                    onOpenGame = {},
                    onLaunchGame = {},
                    onNewPlaylist = {},
                    onBack = {},
                )
            }
        }
    }
}
