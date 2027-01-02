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
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.ReforgeCatalog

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
                    .padding(
                        top = canvasPx(if (preview.reforgeDetailId != null) 120f else GamesContentTopPx),
                        bottom = canvasPx(GamesFooterHeightPx),
                    ),
            ) {
                GamesTabCrossfade(
                    key = contentKey,
                    direction = if ((preview.tabFrom ?: 0) <= preview.section) 1 else -1,
                    reduce = false,
                    previewMs = preview.timeMs,
                    outgoing = if (preview.timeMs != null) {
                        {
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
                    } else null,
                ) { _ ->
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
                                preview = if (preview.timeMs != null && preview.overlayConsole) preview else preview.copy(settled = true, timeMs = null),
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
                        preview.coverDetails -> {
                            Box(Modifier.fillMaxSize())
                        }
                        preview.view == 2 -> {
                            val ordered = games.sortedBy { it.title.lowercase() }
                            val alan = ordered.indexOfFirst { it.title == "Alan Wake" }.coerceAtLeast(0)
                            Box(Modifier.fillMaxSize().background(Color.Transparent))
                            CoverFlowLibrary(
                                games = ordered,
                                gameArtwork = gameArtwork,
                                gameMetadata = alanWakeMetadata(),
                                emulatorLabelFor = { it.system.defaultEmulator },
                                playtime = playtime,
                                isFavorite = { false },
                                onLaunchGame = {},
                                onToggleFavorite = {},
                                onFetchMetadata = {},
                                initialIndex = if (preview.coverDetails) alan else 0,
                                initiallySelected = false,
                            )
                        }
                        preview.section == 1 -> {
                            GamesReforgePreview(preview)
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
                view = if (preview.section == 1) 1 else preview.view,
                reforgeViews = preview.section == 1,
                title = title,
                subtitle = subtitle,
                counts = counts,
                hints = when {
                    preview.coverDetails -> listOf("A" to "Launch", "B" to "Back to Cover Flow", "Y" to "Options")
                    preview.reforgeDownloading -> listOf("B" to "Back to shelf", "X" to "Cancel download")
                    preview.reforgeComplete -> listOf("A" to "Play", "B" to "Back", "X" to "Source")
                    preview.reforgeDetailId != null -> listOf("A" to "Download", "B" to "Back", "X" to "Source")
                    preview.section == 1 -> listOf("A" to "Open", "B" to "Back", "X" to "Platform", "Y" to "A–Z / Newest", "LT RT" to "Switch tabs")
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
                headerHidden = preview.coverDetails || preview.reforgeDetailId != null,
                sortLabel = preview.view == 2 && preview.section == 0 && !preview.coverDetails,
            )
            if (preview.coverDetails) {
                val alan = games.first { it.id == "g10" }
                GamesCoverFlowDetails(
                    model = CoverFlowDetailsModel(
                        game = alan,
                        metadata = alanWakeMetadata()[alan.id],
                        artworkPath = gameArtwork[alan.id],
                        emulatorLabel = alan.system.defaultEmulator,
                        favorite = false,
                        beaten = false,
                        playlists = emptyList(),
                        startRect = null,
                        progress = 1f,
                        closing = false,
                        settled = true,
                    ),
                    onLaunch = {},
                    onToggleFavorite = {},
                    onToggleBeaten = {},
                    onAddToPlaylist = {},
                    onCreatePlaylist = {},
                    onOpenOptions = {},
                    onBack = {},
                )
            }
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

private fun alanWakeMetadata(): Map<String, GameMetadata> = mapOf(
    "g10" to GameMetadata(
        description = "IN DARKNESS, FIGHT WITH LIGHT. When the wife of the best-selling writer Alan Wake disappears on their vacation, his search turns up pages from a thriller he doesn''t even remember writing. A dark presence stalks the small town of Bright Falls, pushing Wake to the brink of sanity in his fight to unravel the mystery and save his love. With the body of an action game and the mind of a psychological thriller, Alan Wake's intense atmosphere, deep and multilayered story, and exceptionally tense combat sequences provide players with an entertaining and original gaming experience.",
        releaseYear = 2010,
        publisher = "Microsoft",
        genres = listOf("Adventure / Survival Horror", "Adventure"),
        players = "1 player",
        videoUrl = "preview://alan-wake",
        screenshots = listOf(File("src/test/resources/preview/alan-wake-gameplay.jpg").absolutePath),
    ),
)

@Composable
private fun GamesReforgePreview(preview: GamesTabPreview) {
    val catalog = remember {
        val file = File("src/test/resources/preview/recomps-hub.json")
        if (file.isFile) ReforgeCatalog.parse(file.readText()) else emptyList()
    }
    val artRoot = File("src/test/resources/preview/reforge")
    val entries = catalog.map { entry ->
        val local = File(artRoot, entry.id + ".jpg")
        if (local.isFile) entry.copy(art = local.absolutePath) else entry
    }
    GamesReforgeView(
        model = ReforgeShelfModel(
            entries = entries,
            owned = setOf("riders-rebuilt"),
            installed = if (preview.reforgeComplete && preview.reforgeDetailId != null) setOf(preview.reforgeDetailId) else emptySet(),
            checked = ReforgeCatalog.checked.ifBlank { "2027-01-02" },
            filter = preview.reforgeFilter,
            platform = "",
            sortNewest = true,
            scanLine = "We see you have this — 1 ready to reforge · 40 folder(s) unreadable",
            scanOk = true,
            view = "Cover Flow",
            settled = true,
            previewDetailId = preview.reforgeDetailId,
            previewDownloading = preview.reforgeDownloading,
            previewDetailFlight = if (preview.reforgeComplete) null else preview.motionMs?.let { gamesTabEaseProgress(it, 480f, false) },
            previewDetailMs = if (preview.reforgeComplete) null else preview.motionMs,
            previewCompleteMs = if (preview.reforgeComplete) preview.motionMs else null,
        ),
        onFilter = {},
        onPlatform = {},
        onSort = {},
        onRescan = {},
        onChangeFolder = {},
        onAllowScan = {},
    )
}
