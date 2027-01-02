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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.screens.LibraryArtMode
import com.overclocked.launcher.ui.screens.LibrarySortMode
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable

internal data class GamesConsolePageModel(
    val systems: List<GamesConsoleRow>,
    val system: GameSystem,
    val games: List<GameEntry>,
    val playtime: Map<String, PlaytimeEntry>,
    val gameArtwork: Map<String, String>,
    val gameHeroArtwork: Map<String, String>,
    val gameLogoArtwork: Map<String, String>,
    val foldersLinked: Int,
    val driveMode: ClusterTune.DriveMode?,
    val tileSpan: Int,
    val emulator: String,
)

/**
 * Per-console page from Sally's mockup: setup hairlines, console
 * switcher, Jump back in shelf, and the collection.
 */
@Composable
internal fun GamesConsolePage(
    model: GamesConsolePageModel,
    sortMode: LibrarySortMode,
    artMode: LibraryArtMode,
    viewMode: String,
    preview: GamesTabPreview? = null,
    onSort: (LibrarySortMode) -> Unit,
    onArt: (LibraryArtMode) -> Unit,
    onView: (String) -> Unit,
    onSwitchConsole: (GameSystem) -> Unit,
    onLaunch: (GameEntry) -> Unit,
    onDetails: (GameEntry) -> Unit,
    onOpenOptions: () -> Unit,
    onPickFolder: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current
    var shown by remember { mutableStateOf(model) }
    var outgoing by remember { mutableStateOf<GamesConsolePageModel?>(null) }
    var switchDir by remember { mutableIntStateOf(1) }
    val switchT = remember { Animatable(1f) }
    LaunchedEffect(model.system, preview?.timeMs, preview?.settled, reduce) {
        if (preview?.timeMs != null && preview.settled != true && preview.overlayConsole) {
            val from = model.systems.getOrNull(1) ?: model.systems.firstOrNull()
            if (from != null && from.system != model.system) {
                outgoing = model.copy(system = from.system, games = from.games, emulator = from.emulator)
                switchDir = 1
            }
            shown = model
            switchT.snapTo(gamesTabEaseProgress(preview.timeMs ?: 0f, 320f, false))
            return@LaunchedEffect
        }
        if (model.system != shown.system) {
            val from = model.systems.indexOfFirst { it.system == shown.system }
            val to = model.systems.indexOfFirst { it.system == model.system }
            switchDir = if (to >= from) 1 else -1
            outgoing = shown
            shown = model
            switchT.snapTo(0f)
            switchT.animateTo(1f, tween(if (reduce) 0 else 320, easing = GamesTabEase))
            outgoing = null
        } else {
            shown = model
        }
    }
    Box(modifier.fillMaxSize()) {
        outgoing?.let { previous ->
            GamesConsolePageBody(
                model = previous,
                sortMode = sortMode,
                artMode = artMode,
                viewMode = viewMode,
                preview = preview,
                switchT = { 1f - switchT.value },
                switchDir = switchDir,
                outgoing = true,
                onSort = onSort,
                onArt = onArt,
                onView = onView,
                onSwitchConsole = onSwitchConsole,
                onLaunch = onLaunch,
                onDetails = onDetails,
                onOpenOptions = onOpenOptions,
                onPickFolder = onPickFolder,
                onClose = onClose,
                modifier = Modifier.fillMaxSize(),
            )
        }
        GamesConsolePageBody(
            model = shown,
            sortMode = sortMode,
            artMode = artMode,
            viewMode = viewMode,
            preview = preview,
            switchT = { switchT.value },
            switchDir = switchDir,
            outgoing = false,
            onSort = onSort,
            onArt = onArt,
            onView = onView,
            onSwitchConsole = onSwitchConsole,
            onLaunch = onLaunch,
            onDetails = onDetails,
            onOpenOptions = onOpenOptions,
            onPickFolder = onPickFolder,
            onClose = onClose,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun GamesConsolePageBody(
    model: GamesConsolePageModel,
    sortMode: LibrarySortMode,
    artMode: LibraryArtMode,
    viewMode: String,
    preview: GamesTabPreview?,
    switchT: () -> Float,
    switchDir: Int,
    outgoing: Boolean,
    onSort: (LibrarySortMode) -> Unit,
    onArt: (LibraryArtMode) -> Unit,
    onView: (String) -> Unit,
    onSwitchConsole: (GameSystem) -> Unit,
    onLaunch: (GameEntry) -> Unit,
    onDetails: (GameEntry) -> Unit,
    onOpenOptions: () -> Unit,
    onPickFolder: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current
    val accent = LocalAccentColor.current
    val row = model.systems.firstOrNull { it.system == model.system } ?: return
    var gameIndex by remember(model.system) { mutableIntStateOf(0) }
    val firstGameFocus = remember { FocusRequester() }
    val sorted = remember(model.games, sortMode, model.playtime) {
        when (sortMode) {
            LibrarySortMode.AZ -> model.games.sortedBy { it.title.lowercase() }
            LibrarySortMode.NEWEST -> model.games.reversed()
            else -> model.games.sortedByDescending { model.playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
        }
    }
    val recents = remember(model.games, model.playtime) {
        model.games
            .filter { (model.playtime["game:${it.id}"]?.sessions ?: 0) > 0 || (model.playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L) > 0L }
            .sortedByDescending { model.playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
            .ifEmpty { model.games }
            .take(3)
    }
    val switchScale = canvasScale()
    val switchDensity = androidx.compose.ui.platform.LocalDensity.current.density
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val u = switchT()
                alpha = u
                translationX = if (outgoing) {
                    -(1f - u) * 24f * switchDir * switchScale * switchDensity
                } else {
                    (1f - u) * 24f * switchDir * switchScale * switchDensity
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> { onClose(); true }
                    Key.ButtonY -> {
                        sorted.getOrNull(gameIndex)?.let(onDetails); true
                    }
                    Key.ButtonX -> {
                        val order = LibrarySortMode.entries
                        onSort(order[(order.indexOf(sortMode) + 1) % order.size]); true
                    }
                    Key.ButtonL1 -> {
                        val i = model.systems.indexOfFirst { it.system == model.system }
                        model.systems.getOrNull((i - 1 + model.systems.size) % model.systems.size)?.let { onSwitchConsole(it.system) }
                        true
                    }
                    Key.ButtonR1 -> {
                        val i = model.systems.indexOfFirst { it.system == model.system }
                        model.systems.getOrNull((i + 1) % model.systems.size)?.let { onSwitchConsole(it.system) }
                        true
                    }
                    else -> false
                }
            },
    ) {
        GamesConsoleArtPanel(
            row = row,
            playtime = model.playtime,
            gameArtwork = model.gameArtwork,
            gameHeroArtwork = model.gameHeroArtwork,
            detail = true,
            entrance = 1f,
            openFocus = null,
            openFocused = false,
            onOpenFocused = {},
            onOpen = {},
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(canvasPx(570f))
                .height(canvasPx(208f))
                .graphicsLayer {
                    val u = switchT()
                    translationX = if (outgoing) {
                        -(1f - u) * 28f * switchDir * switchScale * switchDensity
                    } else {
                        (1f - u) * 48f * switchDir * switchScale * switchDensity
                    }
                    val s = 0.96f + 0.04f * u
                    scaleX = s
                    scaleY = s
                    rotationZ = (1f - u) * 2f * switchDir
                },
        )
        GamesConsoleSetupColumn(
            model = model,
            onOpenOptions = onOpenOptions,
            onPickFolder = onPickFolder,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = canvasPx(GamesSidePx), top = canvasPx(208f))
                .width(canvasPx(456f)),
        )
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = canvasPx(556f), end = canvasPx(GamesSidePx), top = canvasPx(4f))
                .fillMaxSize(),
        ) {
            GamesUnderlineTabs(
                labels = model.systems.map { it.system.label },
                selected = model.systems.indexOfFirst { it.system == model.system }.coerceAtLeast(0),
                enabled = true,
                accent = accent,
                firstFocus = null,
                onSelected = { index -> model.systems.getOrNull(index)?.let { onSwitchConsole(it.system) } },
                onDown = {},
                modifier = Modifier.fillMaxWidth().height(canvasPx(62f)),
            )
            Spacer(Modifier.height(canvasPx(20f)))
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), verticalAlignment = Alignment.CenterVertically) {
                Text("Jump back in", style = redesignTitle(32f, 600, GamesTabText))
                Spacer(Modifier.width(canvasPx(18f)))
                Text("RECENTLY PLAYED", style = redesignMono(20f, 600, GamesTabMuted))
                Spacer(Modifier.weight(1f))
                val play = recents.firstOrNull()
                if (play != null) {
                    Row(
                        Modifier
                            .height(canvasPx(52f))
                            .background(accent, RoundedCornerShape(canvasPx(8f)))
                            .clickable { onLaunch(play) }
                            .padding(horizontal = canvasPx(24f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(10f)),
                    ) {
                        Text("A", style = redesignBody(20f, 700, Color(0xFF161016)))
                        Text("Play ${play.title.substringBefore(" ")}", style = redesignTitle(26f, 700, Color(0xFF161016)), maxLines = 1)
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(158f))
                    .drawBehind {
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.16f), Color.Transparent)),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1f,
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                verticalAlignment = Alignment.Bottom,
            ) {
                recents.forEachIndexed { index, game ->
                    GamesRecentShelfItem(
                        game = game,
                        playtime = model.playtime[ "game:${game.id}" ],
                        artPath = model.gameArtwork[game.id] ?: model.gameHeroArtwork[game.id],
                        wide = index == 0,
                        onLaunch = { onLaunch(game) },
                        modifier = Modifier.weight(if (index == 0) 1.35f else 1f),
                    )
                }
            }
            Spacer(Modifier.height(canvasPx(16f)))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("The collection", style = redesignTitle(32f, 600, GamesTabText))
                Spacer(Modifier.width(canvasPx(18f)))
                Text("${model.games.size} GAMES", style = redesignMono(20f, 600, GamesTabMuted))
            }
            Spacer(Modifier.height(canvasPx(6f)))
            Row(
                Modifier.fillMaxWidth().height(canvasPx(58f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(canvasPx(32f)),
            ) {
                GamesControlGroup("VIEW", listOf("Grid", "List", "Cover Flow"), viewMode, onView)
                GamesControlGroup("SORT", LibrarySortMode.entries.map { it.label }, sortMode.label) { label ->
                    LibrarySortMode.entries.firstOrNull { it.label == label }?.let(onSort)
                }
                GamesControlGroup("ART", LibraryArtMode.entries.map { it.label }, artMode.label) { label ->
                    LibraryArtMode.entries.firstOrNull { it.label == label }?.let(onArt)
                }
            }
            Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
            if (sorted.isEmpty()) {
                Column(Modifier.padding(top = canvasPx(40f))) {
                    Text("No games here yet", style = redesignTitle(40f, 600, GamesTabText))
                    Spacer(Modifier.height(canvasPx(12f)))
                    Text("Add a game folder to bring your ${model.system.label} games into Rift.", style = redesignBody(28f, 500, GamesTabMuted))
                    Spacer(Modifier.height(canvasPx(20f)))
                    Text("Add folder", style = redesignTitle(28f, 700, Color(0xFF161016)), modifier = Modifier.background(accent, RoundedCornerShape(canvasPx(8f))).clickable(onClick = onPickFolder).padding(horizontal = canvasPx(30f), vertical = canvasPx(16f)))
                }
            } else if (viewMode == "Cover Flow") {
                CoverFlowLibrary(
                    games = sorted,
                    gameArtwork = model.gameArtwork,
                    gameHeroArtwork = model.gameHeroArtwork,
                    gameMetadata = emptyMap(),
                    emulatorLabelFor = { model.emulator },
                    playtime = model.playtime,
                    isFavorite = { false },
                    onLaunchGame = onLaunch,
                    onToggleFavorite = {},
                    onFetchMetadata = {},
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (viewMode == "List") {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    sorted.forEachIndexed { index, game ->
                        GamesCollectionListRow(index, game, model, gameIndex == index, firstGameFocus.takeIf { index == 0 }, onLaunch, onDetails) {
                            gameIndex = index
                        }
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val shelfPx = canvasPx(210f)
                    sorted.chunked(5).forEachIndexed { shelf, group ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(canvasPx(365f))
                                .drawBehind {
                                    val y = shelfPx.toPx()
                                    drawLine(
                                        brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)),
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1f,
                                    )
                                },
                            horizontalArrangement = Arrangement.spacedBy(canvasPx(26f)),
                        ) {
                            group.forEachIndexed { col, game ->
                                val index = shelf * 5 + col
                                GamesCollectionCover(
                                    game = game,
                                    artPath = collectionArtPath(game, artMode, model),
                                    focusedHint = gameIndex == index,
                                    focusRequester = firstGameFocus.takeIf { index == 0 },
                                    onFocused = { gameIndex = index },
                                    onLaunch = { onLaunch(game) },
                                    onDetails = { onDetails(game) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(5 - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(model.system, preview) {
        if (preview == null) runCatching { firstGameFocus.requestFocus() }
    }
}

private fun collectionArtPath(game: GameEntry, artMode: LibraryArtMode, model: GamesConsolePageModel): String? = when (artMode) {
    LibraryArtMode.BOXART -> model.gameArtwork[game.id]
    LibraryArtMode.HERO -> model.gameHeroArtwork[game.id] ?: model.gameArtwork[game.id]
    LibraryArtMode.LOGO -> model.gameLogoArtwork[game.id] ?: model.gameArtwork[game.id]
    else -> model.gameArtwork[game.id] ?: model.gameHeroArtwork[game.id]
}

@Composable
private fun GamesConsoleSetupColumn(
    model: GamesConsolePageModel,
    onOpenOptions: () -> Unit,
    onPickFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val folders = if (model.foldersLinked <= 0) "None" else "${model.foldersLinked} linked"
    val drive = model.driveMode?.label ?: "Default"
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(canvasPx(46f)), verticalAlignment = Alignment.CenterVertically) {
            Text("CONSOLE SETUP", style = redesignMono(20f, 600, accent))
            Spacer(Modifier.weight(1f))
            Text("Y to edit", style = redesignBody(26f, 500, GamesTabMuted), modifier = Modifier.clickable(onClick = onOpenOptions))
        }
        Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
        GamesSetupRow("Default emulator", model.emulator, "Default emulator launches every game on this console", onOpenOptions)
        GamesSetupRow("Drive mode", drive, "Drive mode Sport is one step below full power", onOpenOptions)
        GamesSetupRow("Game folders", folders, "Game folders are scanned for games and art", onOpenOptions)
        GamesSetupRow("Tile width", "${model.tileSpan}×", "Tile width controls grid density", onOpenOptions)
        Text(
            "+ Add folder",
            style = redesignBody(27f, 600, accent),
            modifier = Modifier.height(canvasPx(52f)).clickable(onClick = onPickFolder).padding(top = canvasPx(12f)),
        )
        Spacer(Modifier.height(canvasPx(12f)))
        Text("RECOMMENDED DRIVERS", style = redesignMono(20f, 600, accent), modifier = Modifier.height(canvasPx(42f)))
        Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
        val driverContext = androidx.compose.ui.platform.LocalContext.current
        val driverCache by com.overclocked.launcher.data.DownloadsHub.drivers(driverContext).collectAsState(initial = null)
        val drivers = com.overclocked.launcher.data.DownloadsHub.recommendedDrivers(model.system)
        if (drivers.isEmpty()) {
            Text("No recommended drivers for this console", style = redesignBody(27f, 500, GamesTabMuted), modifier = Modifier.padding(vertical = canvasPx(12f)))
        } else {
            drivers.forEach { rec ->
                val driver = driverCache?.drivers?.let { com.overclocked.launcher.data.DownloadsHub.driverById(it, rec.driverId) }
                val label = com.overclocked.launcher.data.DownloadsHub.recommendedDisplayName(rec, driver, null)
                Row(
                    Modifier.fillMaxWidth().height(canvasPx(48f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(10f)),
                ) {
                    Text("✓", style = redesignBody(26f, 700, GamesTabOk))
                    Text(label, style = redesignBody(26f, 500, GamesTabText))
                }
            }
        }
    }
}

@Composable
private fun GamesSetupRow(label: String, value: String, description: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(68f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$label. $description" }
            .drawBehind {
                drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)
                if (focused) drawRect(accent, topLeft = Offset(0f, size.height - 3f), size = androidx.compose.ui.geometry.Size(size.width, 3f))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = redesignBody(27f, 500, GamesTabText), maxLines = 1)
        }
        Text("$value ›", style = redesignBody(27f, 600, accent), maxLines = 1)
    }
}

@Composable
private fun GamesControlGroup(label: String, options: List<String>, selected: String, onSelected: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(14f))) {
        Text(label, style = redesignMono(20f, 600, GamesTabMuted))
        GamesUnderlineTabs(
            labels = options,
            selected = options.indexOf(selected).coerceAtLeast(0),
            enabled = true,
            accent = LocalAccentColor.current,
            firstFocus = null,
            onSelected = { onSelected(options[it]) },
            onDown = {},
            modifier = Modifier.height(canvasPx(58f)),
        )
    }
}

@Composable
private fun GamesRecentShelfItem(
    game: GameEntry,
    playtime: PlaytimeEntry?,
    artPath: String?,
    wide: Boolean,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, maxDim = 320)
    var focused by remember { mutableStateOf(false) }
    val t by animateFloatAsState(if (focused) 1f else 0f, tween(180, easing = GamesTabEase), label = "recent-focus")
    val accent = LocalAccentColor.current
    Row(
        modifier
            .fillMaxHeight()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onLaunch)
            .drawBehind {
                if (t > 0f) drawRect(accent, topLeft = Offset(0f, size.height - 3f), size = androidx.compose.ui.geometry.Size(size.width * t, 3f))
            },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(18f)),
    ) {
        Box(
            Modifier
                .size(canvasPx(if (wide) 124f else 110f), canvasPx(140f))
                .graphicsLayer {
                    translationY = -10f * t
                    scaleX = 1f + 0.05f * t
                    scaleY = 1f + 0.05f * t
                    rotationY = -6f * t
                    rotationX = 3f * t
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Box(Modifier.fillMaxSize().background(Color(0xFF1B1A20)))
        }
        Column(Modifier.weight(1f).padding(bottom = canvasPx(28f))) {
            Text(game.title, style = redesignTitle(29f, 600, GamesTabText), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(canvasPx(9f)))
            val minutes = playtime?.totalMinutes ?: 0
            val meta = if (minutes > 0) "${minutes / 60}h ${minutes % 60}m" else "Last played"
            Text(meta, style = redesignBody(26f, 500, GamesTabMuted), maxLines = 1)
        }
    }
}

@Composable
private fun GamesCollectionCover(
    game: GameEntry,
    artPath: String?,
    focusedHint: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onLaunch: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, maxDim = 512)
    var focused by remember { mutableStateOf(focusedHint) }
    val t by animateFloatAsState(if (focused) 1f else 0f, tween(180, easing = GamesTabEase), label = "cover-focus")
    val accent = LocalAccentColor.current
    Column(
        modifier
            .fillMaxHeight()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.ButtonY && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    onDetails(); true
                } else false
            }
            .foundationClickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onLaunch),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(canvasPx(210f)), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier
                    .fillMaxWidth(0.86f)
                    .height(canvasPx(196f))
                    .graphicsLayer {
                        translationY = -12f * t
                        scaleX = 1f + 0.05f * t
                        scaleY = 1f + 0.05f * t
                        rotationY = -6f * t
                        rotationX = 3f * t
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Box(Modifier.fillMaxSize().background(Color(0xFF1B1A20), RoundedCornerShape(canvasPx(6f))), contentAlignment = Alignment.Center) {
                    Text(game.title, style = redesignTitle(26f, 600, GamesTabText), maxLines = 3)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(canvasPx(3f)).background(if (t > 0f) accent else Color.Transparent))
        Spacer(Modifier.height(canvasPx(13f)))
        Text(game.title, style = redesignTitle(27f, 600, if (focused) Color.White else Color(0xFFD9D7E0)), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(canvasPx(6f)))
        HqCompatBadge(game)
    }
}

@Composable
private fun GamesCollectionListRow(
    index: Int,
    game: GameEntry,
    model: GamesConsolePageModel,
    focusedHint: Boolean,
    focusRequester: FocusRequester?,
    onLaunch: (GameEntry) -> Unit,
    onDetails: (GameEntry) -> Unit,
    onFocused: () -> Unit,
) {
    var focused by remember { mutableStateOf(focusedHint) }
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(72f))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
            .clickable { onLaunch(game) }
            .drawBehind {
                drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                if (focused) drawRect(accent, topLeft = Offset(0f, size.height - 3f), size = androidx.compose.ui.geometry.Size(size.width, 3f))
            }
            .padding(horizontal = canvasPx(12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("%02d".format(index + 1), style = redesignMono(20f, 600, accent), modifier = Modifier.width(canvasPx(30f)))
        Spacer(Modifier.width(canvasPx(22f)))
        Text(game.title, style = redesignTitle(28f, 600, GamesTabText), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        HqCompatBadge(game)
    }
}
