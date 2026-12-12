package com.overclocked.launcher.ui.components

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.CcStats
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.ShowroomDevice
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.ui.theme.clickable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/*
 * Widget picker with live previews, built to the approved mockup
 * (rift-widget-picker-mockup): a scrollable list on the left where
 * every widget renders a live mini preview of itself, and a bigger
 * preview on the right dropped into the current home screen (current
 * wallpaper, shelf, dock) inside a dashed slot with its grid
 * footprint labelled. S / M / L (or LB / RB) resize the slot in
 * place, A adds, B backs out. There is no wallpaper switcher in the
 * picker header: the Wallpaper settings pill opens the wallpaper
 * settings right there (live wallpaper previews grid, plain colors
 * along the bottom), picking applies to the home preview behind it,
 * and B returns to the picker.
 *
 * Colors, spacing, radii, badges and bars mirror the mockup exactly
 * (coral #E05C5C accent, panel #121116, card #1C1B21, card2 #23222B).
 * The previews are mockup-faithful renderings fed with live data
 * (real time, real last game, real playtime, real battery / storage,
 * real ClusterTune mode and LiveStats numbers, real covers) rather
 * than the home-screen composables themselves: those are interactive,
 * focusable, full-size tiles whose look differs from the approved
 * mockup, and embedding thirteen of them in a scrolling list would
 * steal focus and launch things. Where the app has no data the
 * mockup shows (story progress, per-day playtime minutes, fan state),
 * the preview shows the closest real number instead of inventing one.
 */

private val MockBg = Color(0xFF0D0C10)
private val MockPanel = Color(0xFF121116)
private val MockCard = Color(0xFF1C1B21)
private val MockCard2 = Color(0xFF23222B)
private val MockLine = Color.White.copy(alpha = 0.09f)
private val MockText = Color(0xFFF4F2F7)
private val MockMuted = Color(0xFFA49FB2)
private val MockFaint = Color(0xFF6F6A7E)
private val MockCoral = Color(0xFFE05C5C)
private val MockCoralBright = Color(0xFFFF8585)
private val MockGreen = Color(0xFF4ADE80)
private val MockYellow = Color(0xFFFACC15)
private val MockRed = Color(0xFFF87171)

private enum class PickerStep { MAIN, GAME, HERO, APP }
private enum class FocusZone { LIST, WALLPAPER, SIZE, ADD, PANEL }

/** S / M / L as grid footprints: the mockup labels (2 x 2, 4 x 2, 4 x 3). */
private fun wideSize(index: Int): TileSize = when (index) {
    0 -> TileSize(2f / 6f, 192f)
    2 -> TileSize(4f / 6f, 288f)
    else -> TileSize(4f / 6f, 192f)
}

private fun squareSize(index: Int): TileSize = when (index) {
    0 -> TileSize(1f / 6f, 96f)
    2 -> TileSize(3f / 6f, 288f)
    else -> TileSize(2f / 6f, 192f)
}

private fun statSize(index: Int): TileSize = when (index) {
    0 -> TileSize(1f / 6f, 96f)
    2 -> TileSize(2f / 6f, 192f)
    else -> TileSize(2f / 6f, 96f)
}

private class PickerEntry(
    val id: String,
    val name: String,
    val desc: String,
    val sizeFor: (Int) -> TileSize,
    val defaultSizeIndex: Int = 1,
    val enabled: Boolean = true,
    val disabledText: String? = null,
    val step: PickerStep? = null
) {
    fun footprint(index: Int): String {
        val size = sizeFor(index)
        return "${size.spanCols()} × ${size.gridRows()}"
    }
}

/** Everything the previews need, bundled so the card composables stay short. */
private class PreviewData(
    val games: List<GameEntry>,
    val apps: List<InstalledApp>,
    val playtime: Map<String, PlaytimeEntry>,
    val jumpBackInGame: GameEntry?,
    val device: ShowroomDevice,
    val driveModeUi: DriveModeUi?,
    val gameArtwork: Map<String, String>,
    val gameHeroArtwork: Map<String, String>,
    val batterySamples: List<BatterySample>,
    val stats: CcStats,
    val cpuHistory: List<Int>
)

@Composable
fun AddWidgetPickerSheet(
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    widgets: List<HomeWidget>,
    statsStripVisible: Boolean,
    hiddenStats: Set<String> = emptySet(),
    statOrder: List<String> = listOf("storage", "games"),
    driveModeVisible: Boolean = true,
    controllerType: ControllerType = ControllerType.XBOX_360,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    jumpBackInGame: GameEntry? = null,
    device: ShowroomDevice = ShowroomDevice.ODIN_3,
    driveModeUi: DriveModeUi? = null,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    batterySamples: List<BatterySample> = emptyList(),
    homeBackground: HomeBackground = HomeBackground(),
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit = {},
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit = { _, _ -> },
    onAddClock: (TileSize) -> Unit,
    onPickPhoto: (TileSize) -> Unit,
    onAddGame: (GameEntry, TileSize) -> Unit,
    onAddHero: (GameEntry, TileSize) -> Unit = { _, _ -> },
    onAddDeviceVisual: (TileSize) -> Unit = {},
    onAddJumpBackIn: (TileSize) -> Unit = {},
    onAddFavorites: (TileSize) -> Unit = {},
    onAddApp: (InstalledApp, TileSize) -> Unit,
    onAddPlaytime: (TileSize) -> Unit,
    onAddStatsStrip: (TileSize) -> Unit,
    onAddDriveModes: (TileSize) -> Unit = {},
    onAddQuickSettings: (TileSize) -> Unit = {},
    onAddBattery: (TileSize) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(PickerStep.MAIN) }
    var wallpaperOpen by remember { mutableStateOf(false) }
    var focusZone by remember { mutableStateOf(FocusZone.LIST) }

    fun statOnHome(stat: String) =
        (statsStripVisible && stat in statOrder && stat !in hiddenStats) ||
            widgets.any { it.type == HomeWidgetType.STAT && it.target == stat }

    val entries = remember(widgets, games, apps, statsStripVisible, hiddenStats, statOrder, driveModeVisible) {
        listOf(
            PickerEntry(
                "clock", "Clock", "Time and date, big enough to read across the room.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.CLOCK },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "jump", "Jump Back In", "Your last game, one press from resuming where you left off.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.JUMP_BACK_IN },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "favorites", "Favorites", "Your favorite games and apps on one shelf.",
                ::wideSize, defaultSizeIndex = 2,
                enabled = widgets.none { it.type == HomeWidgetType.FAVORITES },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "playtime", "Playtime", "Your playtime at a glance — total time and your busiest days.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.PLAYTIME },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "performance", "Performance", "CPU, GPU and temps live — the cluster, without opening settings.",
                ::wideSize,
                enabled = !driveModeVisible && widgets.none { it.type == HomeWidgetType.DRIVE_MODES },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "device", "Device", "Your handheld at a glance — battery, storage and what is connected.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.DEVICE_VISUAL },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "hero", "Hero", "Now Playing hero card for a game — big art, one press to play.",
                ::wideSize,
                enabled = games.isNotEmpty(),
                disabledText = if (games.isEmpty()) "No games. Link a ROM folder first" else null,
                step = PickerStep.HERO
            ),
            PickerEntry(
                "game", "Game", "Pin a game from your library, cover and all.",
                ::squareSize,
                enabled = games.isNotEmpty(),
                disabledText = if (games.isEmpty()) "No games. Link a ROM folder first" else null,
                step = PickerStep.GAME
            ),
            PickerEntry(
                "app", "App", "Pin an installed app to your home screen.",
                ::squareSize,
                enabled = apps.isNotEmpty(),
                disabledText = if (apps.isEmpty()) "No apps found" else null,
                step = PickerStep.APP
            ),
            PickerEntry(
                "photo", "Photo", "A picture from your storage, framed on your home screen.",
                ::wideSize
            ),
            PickerEntry(
                "stats", "Stats strip", "Storage and games count, side by side.",
                ::statSize,
                enabled = listOf("storage", "games").any { !statOnHome(it) },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "battery", "Battery", "Battery % and estimated hours left.",
                ::statSize,
                enabled = !statOnHome("battery"),
                disabledText = "Already on home"
            ),
            PickerEntry(
                "quick", "Quick settings", "Wi-Fi, Bluetooth and airplane at a glance.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.QUICK_SETTINGS },
                disabledText = "Already on home"
            )
        )
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var sizeIndex by remember { mutableIntStateOf(entries[0].defaultSizeIndex) }
    var subIndex by remember { mutableIntStateOf(0) }
    val entry = entries[selectedIndex.coerceIn(0, entries.lastIndex)]

    // Live stats for the Performance preview, sampled off the main
    // thread while the picker is open (the control center sampler).
    var stats by remember { mutableStateOf(CcStats()) }
    var cpuHistory by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(Unit) {
        val live = LiveStats(context.applicationContext)
        while (true) {
            val sampled = withContext(Dispatchers.IO) { runCatching { live.sample() }.getOrNull() }
            if (sampled != null) {
                stats = sampled
                sampled.cpuLoad?.let { cpuHistory = (cpuHistory + it).takeLast(24) }
            }
            delay(2000)
        }
    }

    val data = PreviewData(
        games, apps, playtime, jumpBackInGame, device, driveModeUi,
        gameArtwork, gameHeroArtwork, batterySamples, stats, cpuHistory
    )

    val subGames = remember(step, games, widgets) {
        when (step) {
            PickerStep.GAME -> games.filter { g ->
                widgets.none { it.type == HomeWidgetType.GAME && it.target == g.id }
            }
            PickerStep.HERO -> games.filter { g ->
                widgets.none { it.type == HomeWidgetType.HERO && it.target == g.id }
            }
            else -> emptyList()
        }
    }
    val subApps = remember(step, apps, widgets) {
        if (step == PickerStep.APP) apps.filter { a ->
            widgets.none { it.type == HomeWidgetType.APP && it.target == a.packageName }
        } else emptyList()
    }
    val subCount = if (step == PickerStep.APP) subApps.size else subGames.size

    fun selectEntry(index: Int) {
        selectedIndex = index
        sizeIndex = entries[index].defaultSizeIndex
    }

    fun addSelected() {
        if (wallpaperOpen) return
        val size = entry.sizeFor(sizeIndex)
        when (step) {
            PickerStep.GAME -> subGames.getOrNull(subIndex)?.let { onAddGame(it, size); onDismiss() }
            PickerStep.HERO -> subGames.getOrNull(subIndex)?.let { onAddHero(it, size); onDismiss() }
            PickerStep.APP -> subApps.getOrNull(subIndex)?.let { onAddApp(it, size); onDismiss() }
            PickerStep.MAIN -> {
                if (!entry.enabled) return
                entry.step?.let { target ->
                    subIndex = 0
                    step = target
                    return
                }
                when (entry.id) {
                    "clock" -> onAddClock(size)
                    "jump" -> onAddJumpBackIn(size)
                    "favorites" -> onAddFavorites(size)
                    "playtime" -> onAddPlaytime(size)
                    "performance" -> onAddDriveModes(size)
                    "device" -> onAddDeviceVisual(size)
                    "photo" -> onPickPhoto(size)
                    "stats" -> onAddStatsStrip(size)
                    "battery" -> onAddBattery(size)
                    "quick" -> onAddQuickSettings(size)
                }
                onDismiss()
            }
        }
    }

    fun back() {
        when {
            wallpaperOpen -> wallpaperOpen = false
            step != PickerStep.MAIN -> step = PickerStep.MAIN
            else -> onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { back() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MockPanel)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.nativeKeyEvent.repeatCount > 0 &&
                        (event.key == Key.ButtonA || event.key == Key.ButtonB ||
                            event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) return@onPreviewKeyEvent true
                    when (event.key) {
                        Key.ButtonB, Key.Escape -> { back(); true }
                        Key.ButtonL1 -> {
                            if (!wallpaperOpen) sizeIndex = (sizeIndex - 1).coerceAtLeast(0)
                            true
                        }
                        Key.ButtonR1 -> {
                            if (!wallpaperOpen) sizeIndex = (sizeIndex + 1).coerceAtMost(2)
                            true
                        }
                        Key.ButtonA, Key.Enter, Key.NumPadEnter -> {
                            // A / Enter adds from the list (the mockup's
                            // Enter-to-add); on the header, size and
                            // wallpaper controls the focused control
                            // handles its own activation.
                            if (!wallpaperOpen && (focusZone == FocusZone.LIST || focusZone == FocusZone.ADD)) {
                                addSelected()
                                true
                            } else false
                        }
                        else -> false
                    }
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // LEFT: the widget list with live mini previews.
                    Column(
                        modifier = Modifier
                            .weight(0.322f)
                            .fillMaxHeight()
                            .background(MockPanel.copy(alpha = 0.92f))
                    ) {
                        Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 12.dp)) {
                            Text(
                                when (step) {
                                    PickerStep.MAIN -> "Add a widget"
                                    PickerStep.GAME -> "Pick a game"
                                    PickerStep.HERO -> "Pick a game"
                                    PickerStep.APP -> "Pick an app"
                                },
                                style = sans(21f, 700, MockText)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when (step) {
                                    PickerStep.MAIN -> "Every widget previews itself — no guessing."
                                    PickerStep.GAME -> "Pin it to your home screen, cover and all."
                                    PickerStep.HERO -> "The Now Playing hero card for this game."
                                    PickerStep.APP -> "Pin it to your home screen."
                                },
                                style = sans(13f, 500, MockMuted)
                            )
                        }
                        val listState = rememberLazyListState()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (step == PickerStep.MAIN) {
                                itemsIndexed(entries, key = { _, e -> e.id }) { index, e ->
                                    WidgetCard(
                                        entry = e,
                                        selected = index == selectedIndex,
                                        data = data,
                                        autoFocus = index == 0,
                                        onFocused = {
                                            focusZone = FocusZone.LIST
                                            if (index != selectedIndex) selectEntry(index)
                                        },
                                        onClick = { selectEntry(index) }
                                    )
                                }
                            } else if (subCount == 0) {
                                item {
                                    Text(
                                        when (step) {
                                            PickerStep.APP -> "Every app is already pinned."
                                            PickerStep.HERO -> "Every game already has a hero card."
                                            else -> "Every game is already pinned."
                                        },
                                        style = sans(14f, 500, MockMuted),
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else if (step == PickerStep.APP) {
                                itemsIndexed(subApps, key = { _, a -> a.packageName }) { index, app ->
                                    SubCard(
                                        title = app.label,
                                        sub = app.packageName,
                                        selected = index == subIndex,
                                        autoFocus = index == 0,
                                        onFocused = {
                                            focusZone = FocusZone.LIST
                                            subIndex = index
                                        },
                                        onClick = { subIndex = index }
                                    ) {
                                        AppIconTile(app.label, app.icon, 56.dp, packageName = app.packageName)
                                    }
                                }
                            } else {
                                itemsIndexed(subGames, key = { _, g -> g.id }) { index, game ->
                                    SubCard(
                                        title = game.title,
                                        sub = game.system.label,
                                        selected = index == subIndex,
                                        autoFocus = index == 0,
                                        onFocused = {
                                            focusZone = FocusZone.LIST
                                            subIndex = index
                                        },
                                        onClick = { subIndex = index }
                                    ) {
                                        CoverArt(game, data.gameArtwork[game.id], Modifier.width(56.dp).aspectRatio(3f / 4.1f), 8f)
                                    }
                                }
                            }
                        }
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(MockLine))
                    // RIGHT: the home-screen preview and the action bar.
                    Column(modifier = Modifier.weight(0.678f).fillMaxHeight().background(Color(0xFF0A0A0E))) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PREVIEW · ", style = mono(11f, 500, MockMuted, 0.16f))
                            Text("YOUR HOME SCREEN", style = mono(11f, 700, MockText, 0.16f))
                            Spacer(Modifier.weight(1f))
                            WallpaperSettingsButton(
                                refocus = !wallpaperOpen,
                                onFocused = { focusZone = FocusZone.WALLPAPER },
                                onClick = { wallpaperOpen = true }
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(MockLine))
                        HomePreview(
                            entry = entry,
                            step = step,
                            subGame = subGames.getOrNull(subIndex),
                            subApp = subApps.getOrNull(subIndex),
                            sizeIndex = sizeIndex,
                            data = data,
                            homeBackground = homeBackground,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(MockLine))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MockPanel.copy(alpha = 0.95f))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    when (step) {
                                        PickerStep.GAME, PickerStep.HERO ->
                                            subGames.getOrNull(subIndex)?.title ?: entry.name
                                        PickerStep.APP ->
                                            subApps.getOrNull(subIndex)?.label ?: entry.name
                                        PickerStep.MAIN -> entry.name
                                    },
                                    style = sans(16f, 700, MockText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (step == PickerStep.MAIN && !entry.enabled && entry.disabledText != null) {
                                        entry.disabledText
                                    } else entry.desc,
                                    style = sans(12.5f, 500, MockMuted),
                                    maxLines = 2
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            SizeSegmented(
                                sizeIndex = sizeIndex,
                                onFocused = { focusZone = FocusZone.SIZE },
                                onSelect = { sizeIndex = it }
                            )
                            Spacer(Modifier.width(14.dp))
                            AddButton(
                                label = when {
                                    step != PickerStep.MAIN -> "Add to home"
                                    !entry.enabled -> entry.disabledText ?: "Add to home"
                                    entry.step == PickerStep.APP -> "Pick an app"
                                    entry.step != null -> "Pick a game"
                                    entry.id == "photo" -> "Pick a photo"
                                    else -> "Add to home"
                                },
                                enabled = step != PickerStep.MAIN || entry.enabled,
                                controllerType = controllerType,
                                onFocused = { focusZone = FocusZone.ADD },
                                onClick = { addSelected() }
                            )
                        }
                    }
                }
                // Footer hints, full width under both columns.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0A0E))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    HintKey("D-pad ↑↓", "Browse widgets")
                    HintKey(
                        "${controllerType.leftBumper} / ${controllerType.rightBumper}",
                        "Change size"
                    )
                    HintKey(controllerType.bottomButton, "Add widget")
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .onFocusChanged { if (it.isFocused) focusZone = FocusZone.PANEL }
                            .clickable { back() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ButtonChip(controllerType.rightButton, MockRed, Color(0xFF3D0606))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (step == PickerStep.MAIN) "Back to home" else "Back to widgets",
                            style = sans(12.5f, 500, MockMuted)
                        )
                    }
                }
            }
            if (wallpaperOpen) {
                WallpaperSettingsPanel(
                    homeBackground = homeBackground,
                    controllerType = controllerType,
                    onBuiltInBackgroundSelected = onBuiltInBackgroundSelected,
                    onStockBackgroundSelected = onStockBackgroundSelected,
                    onFocused = { focusZone = FocusZone.PANEL },
                    onBack = { wallpaperOpen = false }
                )
            }
        }
    }
}

/** The mockup's selected-card ring: coral border plus a soft outer ring. */
private fun Modifier.selectedRing(selected: Boolean, radius: Float): Modifier =
    if (!selected) this else this.drawWithContent {
        drawContent()
        val o = 3.dp.toPx()
        drawRoundRect(
            color = MockCoral.copy(alpha = 0.25f),
            topLeft = Offset(-o, -o),
            size = Size(size.width + 2 * o, size.height + 2 * o),
            cornerRadius = CornerRadius(radius.dp.toPx() + o),
            style = Stroke(3.dp.toPx())
        )
    }

@Composable
private fun WidgetCard(
    entry: PickerEntry,
    selected: Boolean,
    data: PreviewData,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectedRing(selected, 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MockCard2 else MockCard)
            .border(2.dp, if (selected) MockCoral else MockLine, RoundedCornerShape(16.dp))
            .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.name,
                style = sans(15f, 700, if (entry.enabled) MockText else MockMuted),
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            if (entry.enabled) {
                Text(entry.footprint(entry.defaultSizeIndex), style = mono(10.5f, 500, MockFaint, 0.06f))
            } else {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MockCoral.copy(alpha = 0.16f))
                        .border(1.dp, MockCoral.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("On home", style = sans(10.5f, 800, MockCoralBright), maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(MockCoral),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", style = sans(12f, 800, Color.White))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().alpha(if (entry.enabled) 1f else 0.45f)) {
            WidgetPreview(entry.id, data, fs = 8f)
        }
    }
}

@Composable
private fun SubCard(
    title: String,
    sub: String,
    selected: Boolean,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    thumb: @Composable () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectedRing(selected, 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MockCard2 else MockCard)
            .border(2.dp, if (selected) MockCoral else MockLine, RoundedCornerShape(16.dp))
            .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        thumb()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = sans(15f, 700, MockText), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(sub, style = sans(12.5f, 500, MockMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(MockCoral),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", style = sans(12f, 800, Color.White))
            }
        }
    }
}

@Composable
private fun ButtonChip(label: String, bg: Color, fg: Color) {
    Box(
        Modifier.size(22.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = sans(11f, 800, fg), maxLines = 1)
    }
}

@Composable
private fun HintKey(keys: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MockCard2)
                .border(1.dp, MockLine, RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(keys, style = mono(11.5f, 700, MockText))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = sans(12.5f, 500, MockMuted))
    }
}

@Composable
private fun WallpaperSettingsButton(refocus: Boolean, onFocused: () -> Unit, onClick: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(refocus) {
        if (!refocus) {
            wasOpen = true
        } else if (wasOpen) {
            wasOpen = false
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MockCard)
            .border(1.dp, MockLine, RoundedCornerShape(999.dp))
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable { onClick() }
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(16.dp)) {
            val sw = 1.6.dp.toPx()
            drawRoundRect(
                MockText, cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(sw)
            )
            drawCircle(MockText, radius = 1.6.dp.toPx(), center = Offset(size.width * 0.34f, size.height * 0.36f))
            val path = Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.82f)
                lineTo(size.width * 0.42f, size.height * 0.55f)
                lineTo(size.width * 0.58f, size.height * 0.68f)
                lineTo(size.width * 0.76f, size.height * 0.5f)
                lineTo(size.width * 0.9f, size.height * 0.64f)
            }
            drawPath(path, MockText, style = Stroke(sw))
        }
        Spacer(Modifier.width(8.dp))
        Text("Wallpaper settings", style = sans(13f, 600, MockText))
        Spacer(Modifier.width(6.dp))
        Text("›", style = sans(15f, 600, MockFaint))
    }
}

@Composable
private fun SizeSegmented(sizeIndex: Int, onFocused: () -> Unit, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MockCard)
            .border(1.dp, MockLine, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf("S", "M", "L").forEachIndexed { index, label ->
            val active = index == sizeIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) Color.White else Color.Transparent)
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = sans(13f, 700, if (active) Color(0xFF14131A) else MockMuted))
            }
        }
    }
}

@Composable
private fun AddButton(
    label: String,
    enabled: Boolean,
    controllerType: ControllerType,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) MockCoral else MockCard2)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 22.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ButtonChip(controllerType.bottomButton, MockGreen, Color(0xFF052E12))
        Spacer(Modifier.width(9.dp))
        Text(
            label,
            style = sans(15f, 800, if (enabled) Color.White else MockMuted),
            maxLines = 1
        )
    }
}

/**
 * The right side: the current home screen (wallpaper, status bar,
 * device pill, shelf, dock) with the selected widget dropped into a
 * dashed slot at its grid footprint.
 */
@Composable
private fun HomePreview(
    entry: PickerEntry,
    step: PickerStep,
    subGame: GameEntry?,
    subApp: InstalledApp?,
    sizeIndex: Int,
    data: PreviewData,
    homeBackground: HomeBackground,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tileSize = entry.sizeFor(sizeIndex)
    val cols = tileSize.spanCols()
    val rows = tileSize.gridRows()
    BoxWithConstraints(modifier = modifier.clip(RoundedCornerShape(0.dp))) {
        val boxMaxHeight = maxHeight
        HomeBackgroundLayer(background = homeBackground, modifier = Modifier.fillMaxSize())
        // The mockup's dotted grid over the wallpaper.
        Canvas(Modifier.fillMaxSize().alpha(0.35f)) {
            val stepPx = 34.dp.toPx()
            var y = stepPx / 2
            while (y < size.height) {
                var x = stepPx / 2
                while (x < size.width) {
                    drawCircle(Color.White.copy(alpha = 0.28f), radius = 1.2.dp.toPx(), center = Offset(x, y))
                    x += stepPx
                }
                y += stepPx
            }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // Status bar: time left, Wi-Fi and battery right.
            var now by remember { mutableStateOf(LocalDateTime.now()) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(20000)
                    now = LocalDateTime.now()
                }
            }
            val timeText = now.format(DateTimeFormatter.ofPattern("h:mm a"))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(timeText, style = mono(12.5f, 500, Color.White.copy(alpha = 0.92f)))
                Spacer(Modifier.weight(1f))
                Text("Wi-Fi", style = mono(12.5f, 500, Color.White.copy(alpha = 0.92f)))
                Spacer(Modifier.width(14.dp))
                val battery = batteryPercent(context)
                Text("$battery%", style = mono(12.5f, 500, Color.White.copy(alpha = 0.92f)))
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(width = 26.dp, height = 12.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(3.5.dp))
                        .padding(1.5.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((battery.coerceIn(0, 100)) / 100f)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(MockGreen)
                    )
                }
            }
            // The existing-device pill.
            val freeGb = formatGb(storageStats().second)
            Row(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x730A0A0E))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MockGreen))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${data.device.label} · ${batteryPercent(context)}% · $freeGb free",
                        style = sans(12.5f, 600, MockText),
                        maxLines = 1
                    )
                }
            }
            // The dashed slot with the widget inside.
            val slotWidthFraction = (cols / 6f).coerceIn(0.16f, 1f)
            val slotHeight = when {
                rows >= 3 -> 250.dp
                rows == 2 -> 190.dp
                else -> 130.dp
            }.coerceAtMost(boxMaxHeight * 0.54f)
            val pop = remember(entry.id, step, sizeIndex, subGame?.id, subApp?.packageName) {
                androidx.compose.animation.core.Animatable(0.96f)
            }
            LaunchedEffect(pop) {
                pop.animateTo(1f, androidx.compose.animation.core.tween(220))
            }
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(slotWidthFraction * 0.94f)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                            alpha = 0.4f + 0.6f * ((pop.value - 0.96f) / 0.04f).coerceIn(0f, 1f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(slotHeight)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MockCoral.copy(alpha = 0.10f))
                            .drawWithContent {
                                drawContent()
                                val sw = 2.dp.toPx()
                                drawRoundRect(
                                    color = MockCoralBright,
                                    topLeft = Offset(sw / 2, sw / 2),
                                    size = Size(size.width - sw, size.height - sw),
                                    cornerRadius = CornerRadius(22.dp.toPx()),
                                    style = Stroke(
                                        sw,
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                                        )
                                    )
                                )
                            }
                            .padding(7.dp)
                    ) {
                        SlotWidget(entry, step, subGame, subApp, data, sizeIndex)
                    }
                    // Footprint tag, top-left, overlapping the frame.
                    Box(
                        modifier = Modifier
                            .offset(x = 16.dp, y = (-13).dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MockCoral)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "${entry.footprint(sizeIndex)} · NEW",
                            style = mono(11f, 700, Color.White, 0.08f)
                        )
                    }
                    // Corner handles.
                    listOf(
                        Alignment.TopStart, Alignment.TopEnd,
                        Alignment.BottomStart, Alignment.BottomEnd
                    ).forEach { alignment ->
                        Box(
                            Modifier
                                .align(alignment)
                                .offset(
                                    x = if (alignment == Alignment.TopStart || alignment == Alignment.BottomStart) (-8).dp else 8.dp,
                                    y = if (alignment == Alignment.TopStart || alignment == Alignment.TopEnd) (-8).dp else 8.dp
                                )
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(3.dp, MockCoral, CircleShape)
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            // Shelf of library covers above the dock.
            val shelfGames = data.games.take(5)
            if (shelfGames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    shelfGames.forEachIndexed { index, game ->
                        if (index > 0) Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.width(58.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CoverArt(
                                game, data.gameArtwork[game.id],
                                Modifier.size(58.dp), 8f, square = true
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                game.title,
                                style = sans(10.5f, 600, Color.White.copy(alpha = 0.92f)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            // Dock.
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x8C0A0A0E))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                        .padding(5.dp)
                ) {
                    listOf("Home", "All Games", "All Apps", "Settings").forEachIndexed { index, label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (index == 0) Color.White.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(
                                label,
                                style = sans(
                                    12.5f, 600,
                                    if (index == 0) Color.White else Color.White.copy(alpha = 0.85f)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotWidget(
    entry: PickerEntry,
    step: PickerStep,
    subGame: GameEntry?,
    subApp: InstalledApp?,
    data: PreviewData,
    sizeIndex: Int
) {
    val fs = if (sizeIndex == 0) 10f else 12f
    when {
        step == PickerStep.GAME && subGame != null ->
            CoverArt(subGame, data.gameArtwork[subGame.id], Modifier.fillMaxSize(), fs)
        step == PickerStep.HERO && subGame != null ->
            HeroPreview(subGame, data, fs)
        step == PickerStep.APP && subApp != null ->
            AppPreview(subApp, fs)
        else -> WidgetPreview(entry.id, data, fs = fs, fillHeight = true)
    }
}

/** The mockup widget card: gradient panel, hairline border, mono title row. */
@Composable
private fun MockWidgetCard(
    title: String,
    titleRight: String?,
    fs: Float,
    fillHeight: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .clip(RoundedCornerShape((fs * 1.8f).dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xF5262430), Color(0xF518171F))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp))
            .padding(horizontal = (fs * 1.8f).dp, vertical = (fs * 1.6f).dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title.uppercase(),
                style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (titleRight != null) {
                Text(
                    titleRight,
                    style = mono(fs * 1.05f, 700, MockCoralBright),
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height((fs * 0.9f).dp))
        content()
    }
}

@Composable
private fun WidgetPreview(id: String, data: PreviewData, fs: Float, fillHeight: Boolean = false) {
    when (id) {
        "clock" -> ClockPreview(fs, fillHeight)
        "jump" -> JumpPreview(data, fs, fillHeight)
        "favorites" -> FavoritesPreview(data, fs, fillHeight)
        "playtime" -> PlaytimePreview(data, fs, fillHeight)
        "performance" -> PerformancePreview(data, fs, fillHeight)
        "device" -> DevicePreview(data, fs, fillHeight)
        "hero" -> {
            val game = data.jumpBackInGame ?: data.games.firstOrNull()
            if (game != null) HeroPreview(game, data, fs)
            else MockWidgetCard("Now playing", null, fs, fillHeight) {
                Text(
                    "Pick a game for the hero card.",
                    style = sans(fs * 1.6f, 600, MockMuted)
                )
            }
        }
        "game" -> {
            val game = data.jumpBackInGame ?: data.games.firstOrNull()
            MockWidgetCard("Game", game?.system?.label, fs, fillHeight) {
                if (game != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(game, data.gameArtwork[game.id], Modifier.width((fs * 7f).dp).aspectRatio(3f / 4.1f), fs)
                        Spacer(Modifier.width((fs * 1.5f).dp))
                        Column {
                            Text(game.title, style = sans(fs * 2.1f, 800, MockText), maxLines = 2)
                            Spacer(Modifier.height((fs * 0.3f).dp))
                            Text(
                                "${game.system.label} · Tap to play",
                                style = sans(fs * 1.4f, 500, MockMuted),
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Text("Link a ROM folder first.", style = sans(fs * 1.6f, 600, MockMuted))
                }
            }
        }
        "app" -> MockWidgetCard("Apps", "${data.apps.size}", fs, fillHeight) {
            if (data.apps.isEmpty()) {
                Text("No apps found.", style = sans(fs * 1.6f, 600, MockMuted))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy((fs * 1.2f).dp)) {
                    data.apps.take(4).forEach { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIconTile(app.label, app.icon, (fs * 4.6f).dp, packageName = app.packageName)
                            Spacer(Modifier.height((fs * 0.5f).dp))
                            Text(
                                app.label,
                                style = sans(fs * 1.15f, 600, MockMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width((fs * 6f).dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        "photo" -> MockWidgetCard("Photo", "Your picture", fs, fillHeight) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height((fs * 8f).dp)
                    .clip(RoundedCornerShape((fs * 0.9f).dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF155E75), Color(0xFF2E1065)))
                    )
            ) {
                drawCircle(
                    MockYellow,
                    radius = size.height * 0.16f,
                    center = Offset(size.width * 0.78f, size.height * 0.3f)
                )
                val mountains = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width * 0.34f, size.height * 0.42f)
                    lineTo(size.width * 0.55f, size.height * 0.68f)
                    lineTo(size.width * 0.74f, size.height * 0.36f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(mountains, Color(0xFF121116).copy(alpha = 0.72f))
            }
        }
        "stats" -> StatsPreview(data, fs, fillHeight)
        "battery" -> BatteryPreview(data, fs, fillHeight)
        "quick" -> QuickPreview(fs, fillHeight)
        else -> MockWidgetCard(id, null, fs, fillHeight) {}
    }
}

@Composable
private fun ClockPreview(fs: Float, fillHeight: Boolean) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20000)
            now = LocalDateTime.now()
        }
    }
    val hour = now.format(DateTimeFormatter.ofPattern("h"))
    val minute = now.format(DateTimeFormatter.ofPattern("mm"))
    val amPm = now.format(DateTimeFormatter.ofPattern("a"))
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
    MockWidgetCard("Clock", amPm, fs, fillHeight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(hour, style = sans(fs * 5.2f, 800, MockText), maxLines = 1)
            Text(":", style = sans(fs * 5.2f, 800, MockCoralBright), maxLines = 1)
            Text(minute, style = sans(fs * 5.2f, 800, MockText), maxLines = 1)
        }
        Spacer(Modifier.height((fs * 0.35f).dp))
        Text(date, style = sans(fs * 1.7f, 500, MockMuted), maxLines = 1)
    }
}

private fun lastPlayedLabel(epochMs: Long): String {
    if (epochMs <= 0L) return "Not played yet"
    val days = (System.currentTimeMillis() - epochMs) / 86_400_000L
    return when {
        days <= 0L -> "Last played today"
        days == 1L -> "Last played yesterday"
        days < 7L -> "Last played $days days ago"
        days < 30L -> "Last played ${days / 7} weeks ago"
        else -> "Last played a while ago"
    }
}

@Composable
private fun ProgressBar(fraction: Float, fs: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height((fs * 0.85f).dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.horizontalGradient(listOf(MockCoral, MockCoralBright)))
        )
    }
}

@Composable
private fun JumpPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val game = data.jumpBackInGame
        ?: data.games.maxByOrNull { data.playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
        ?: data.games.firstOrNull()
    MockWidgetCard("Jump back in", if (game != null) "▶ Resume" else null, fs, fillHeight) {
        if (game == null) {
            Text("No games yet. Link a ROM folder.", style = sans(fs * 1.6f, 600, MockMuted))
        } else {
            val entry = data.playtime["game:${game.id}"]
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(game, data.gameArtwork[game.id], Modifier.width((fs * 7f).dp).aspectRatio(3f / 4.1f), fs)
                Spacer(Modifier.width((fs * 1.5f).dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(game.title, style = sans(fs * 2.3f, 800, MockText), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height((fs * 0.3f).dp))
                    Text(
                        "${game.system.label} · ${lastPlayedLabel(entry?.lastPlayedEpochMs ?: 0L)}",
                        style = sans(fs * 1.5f, 500, MockMuted),
                        maxLines = 1
                    )
                    Spacer(Modifier.height((fs * 0.8f).dp))
                    val minutes = entry?.totalMinutes ?: 0
                    ProgressBar((minutes / 600f).coerceIn(0.04f, 1f), fs, Modifier.fillMaxWidth())
                    Spacer(Modifier.height((fs * 0.55f).dp))
                    Text(
                        if (minutes > 0) "${formatPlaytime(minutes).uppercase()} PLAYED" else "READY WHEN YOU ARE",
                        style = mono(fs * 1.25f, 500, MockMuted)
                    )
                }
            }
        }
    }
}

private val CoverGradients = listOf(
    listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
    listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
    listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
    listOf(Color(0xFF10B981), Color(0xFF065F46)),
    listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
)

@Composable
private fun CoverArt(
    game: GameEntry,
    artPath: String?,
    modifier: Modifier,
    fs: Float,
    square: Boolean = false
) {
    val context = LocalContext.current
    val bitmap = rememberArtworkBitmap(context, artPath, maxDim = 384)
    val gradient = CoverGradients[(game.title.hashCode() and 0x7fffffff) % CoverGradients.size]
    Box(
        modifier
            .clip(RoundedCornerShape(if (square) 14.dp else (fs * 0.9f).dp))
            .background(Brush.linearGradient(gradient))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                    )
                )
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    Color.White.copy(alpha = 0.35f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.78f, size.height * 0.18f)
                )
            }
        }
        Text(
            game.title,
            style = sans(if (square) 11f else fs * 1.25f, 800, Color.White),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding((fs * 0.8f).dp)
        )
    }
}

@Composable
private fun FavoritesPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val favGameIds = LocalFavoriteGameIds.current
    val favAppPkgs = LocalFavoriteAppPackages.current
    val favGames = data.games.filter { it.id in favGameIds }
    val favApps = data.apps.filter { it.packageName in favAppPkgs }
    val total = favGames.size + favApps.size
    MockWidgetCard("Favorites", "$total", fs, fillHeight) {
        if (total == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
                data.games.take(4).forEach { game ->
                    CoverArt(game, data.gameArtwork[game.id], Modifier.weight(1f).aspectRatio(3f / 4.1f), fs)
                }
            }
            Spacer(Modifier.height((fs * 1.1f).dp))
            Text(
                "Press Y on any game or app to favorite it",
                style = sans(fs * 1.4f, 500, MockMuted),
                maxLines = 1
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
                favGames.take(4).forEach { game ->
                    CoverArt(game, data.gameArtwork[game.id], Modifier.weight(1f).aspectRatio(3f / 4.1f), fs)
                }
                favApps.take((4 - favGames.size).coerceAtLeast(0)).forEach { app ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(3f / 4.1f)
                            .clip(RoundedCornerShape((fs * 0.9f).dp))
                            .background(MockCard2),
                        contentAlignment = Alignment.Center
                    ) {
                        AppIconTile(app.label, app.icon, (fs * 4.6f).dp, packageName = app.packageName)
                    }
                }
            }
            Spacer(Modifier.height((fs * 1.1f).dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    if (total == 1) "1 favorite" else "$total favorites",
                    style = sans(fs * 2f, 800, MockText)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    favGames.map { it.system.label }.distinct().take(4).joinToString(" · "),
                    style = sans(fs * 1.4f, 500, MockMuted),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlaytimePreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val totalMinutes = data.playtime.values.sumOf { it.totalMinutes }
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    // Per-day minutes are not stored; the bars show how many titles
    // were played on each of the last seven days (playedDays).
    val today = LocalDate.now().toEpochDay()
    val counts = (6 downTo 0).map { back ->
        val day = today - back
        data.playtime.values.count { day in it.playedDays }
    }
    val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
    val dayLetters = (6 downTo 0).map { back ->
        LocalDate.ofEpochDay(today - back).dayOfWeek.name.take(1)
    }
    MockWidgetCard("Playtime", "All time", fs, fillHeight) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$hours", style = sans(fs * 3.6f, 800, MockText))
            Text("h", style = sans(fs * 1.62f, 600, MockMuted))
            Spacer(Modifier.width((fs * 0.6f).dp))
            Text("$minutes", style = sans(fs * 3.6f, 800, MockText))
            Text("m", style = sans(fs * 1.62f, 600, MockMuted))
        }
        Spacer(Modifier.height((fs * 1.1f).dp))
        Row(
            modifier = Modifier.fillMaxWidth().height((fs * 5.2f).dp),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp),
            verticalAlignment = Alignment.Bottom
        ) {
            counts.forEach { count ->
                val fraction = if (count == 0) 0.08f else 0.25f + 0.75f * count / maxCount
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = (fs * 0.5f).dp, topEnd = (fs * 0.5f).dp))
                        .background(
                            Brush.verticalGradient(listOf(MockCoralBright, MockCoral))
                        )
                        .alpha(if (count == maxCount && count > 0) 1f else 0.55f)
                )
            }
        }
        Spacer(Modifier.height((fs * 0.6f).dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp)
        ) {
            dayLetters.forEach { letter ->
                Text(
                    letter,
                    style = mono(fs * 1.05f, 500, MockFaint),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PerfStat(label: String, value: String, unit: String, sub: String, fs: Float, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape((fs * 1.1f).dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = (fs * 1.1f).dp, vertical = (fs * 1f).dp)
    ) {
        Text(label, style = mono(fs * 1.05f, 500, MockFaint, 0.12f), maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = sans(fs * 2.5f, 800, MockText), maxLines = 1)
            if (unit.isNotEmpty()) {
                Text(unit, style = sans(fs * 1.25f, 600, MockMuted), maxLines = 1)
            }
        }
        Text(sub, style = sans(fs * 1.25f, 600, MockGreen), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PerformancePreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val stats = data.stats
    val mode = data.driveModeUi?.currentMode?.label ?: "ClusterTune"
    val fps = stats.fps?.let { "$it FPS" } ?: mode
    MockWidgetCard("Performance", fps, fs, fillHeight) {
        Row(horizontalArrangement = Arrangement.spacedBy((fs * 1.2f).dp)) {
            PerfStat(
                "CPU", stats.cpuLoad?.toString() ?: "—", if (stats.cpuLoad != null) "%" else "",
                mode, fs, Modifier.weight(1f)
            )
            PerfStat(
                "GPU", stats.gpuLoad?.toString() ?: "—", if (stats.gpuLoad != null) "%" else "",
                "${stats.displayRefreshHz} Hz", fs, Modifier.weight(1f)
            )
            val temp = stats.cpuTemp ?: stats.gpuTemp
            PerfStat(
                "TEMP", temp?.toString() ?: "—", if (temp != null) "°C" else "",
                data.device.label, fs, Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height((fs * 1.1f).dp))
        Canvas(Modifier.fillMaxWidth().height((fs * 3.4f).dp)) {
            val history = data.cpuHistory
            val points = if (history.size >= 2) history else listOf(30, 26, 29, 18, 22, 12, 16, 9, 14, 7, 10)
            val path = Path()
            points.forEachIndexed { index, value ->
                val x = size.width * index / (points.size - 1).coerceAtLeast(1)
                val y = size.height * (1f - (value.coerceIn(0, 100) / 100f) * 0.85f - 0.05f)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path, MockCoralBright,
                style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun DevicePreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val battery = batteryPercent(context)
    val (total, free, _) = storageStats()
    val usedFraction = if (total > 0) 1f - free.toFloat() / total else 0f
    MockWidgetCard("Device", data.device.label, fs, fillHeight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The mockup handheld: dark shell, gradient screen, two sticks.
            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .aspectRatio(16f / 7.6f)
                    .clip(RoundedCornerShape((fs * 1.6f).dp))
                    .background(Color(0xFF0A0A0D))
                    .border((fs * 0.45f).dp, Color(0xFF33313E), RoundedCornerShape((fs * 1.6f).dp))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.66f)
                        .fillMaxHeight(0.82f)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape((fs * 0.6f).dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3B0764), MockCoral, Color(0xFFF59E0B))
                            )
                        )
                )
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (fs * 0.7f).dp)
                        .size((fs * 2.1f).dp)
                        .clip(CircleShape)
                        .background(Color(0xFF26242F))
                        .border((fs * 0.35f).dp, Color(0xFF17161D), CircleShape)
                )
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = (fs * 0.7f).dp)
                        .size((fs * 2.1f).dp)
                        .clip(CircleShape)
                        .background(Color(0xFF26242F))
                        .border((fs * 0.35f).dp, Color(0xFF17161D), CircleShape)
                )
            }
            Spacer(Modifier.width((fs * 1.6f).dp))
            Column(
                modifier = Modifier.weight(0.54f),
                verticalArrangement = Arrangement.spacedBy((fs * 1f).dp)
            ) {
                DeviceRow("Battery", battery / 100f, "$battery%", fs)
                DeviceRow("Storage", usedFraction, "${formatGb(free)} free", fs)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Controller", style = sans(fs * 1.45f, 500, MockMuted), modifier = Modifier.weight(1f))
                    val connected = bluetoothConnected(context)
                    Text(
                        if (connected) "Connected" else "Not connected",
                        style = mono(fs * 1.35f, 700, if (connected) MockGreen else MockMuted),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(label: String, fraction: Float, value: String, fs: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = sans(fs * 1.45f, 500, MockMuted))
        Spacer(Modifier.width((fs * 1f).dp))
        ProgressBar(fraction, fs, Modifier.weight(1f))
        Spacer(Modifier.width((fs * 1f).dp))
        Text(value, style = mono(fs * 1.35f, 700, MockText), maxLines = 1)
    }
}

@Composable
private fun HeroPreview(game: GameEntry, data: PreviewData, fs: Float) {
    val context = LocalContext.current
    val bitmap = rememberArtworkBitmap(
        context, data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id], maxDim = 640
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape((fs * 1.8f).dp))
            .background(Brush.linearGradient(CoverGradients[0]))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0x14121116), Color(0x55121116), Color(0xF0121116))
                )
            )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = (fs * 1.8f).dp, vertical = (fs * 1.4f).dp)
        ) {
            Text(
                "NOW PLAYING · ${game.system.label.uppercase()}",
                style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                game.title,
                style = sans(fs * 2.6f, 800, MockText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val played = data.playtime["game:${game.id}"]?.totalMinutes ?: 0
            Text(
                buildString {
                    append(game.system.label)
                    append(" · via ")
                    append(game.system.defaultEmulator)
                    if (played > 0) {
                        append(" · ")
                        append(formatPlaytime(played))
                        append(" played")
                    }
                },
                style = sans(fs * 1.15f, 700, MockMuted),
                maxLines = 1
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding((fs * 1.4f).dp)
                .size((fs * 3.4f).dp)
                .clip(CircleShape)
                .background(MockCoral),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", style = sans(fs * 1.5f, 800, Color.White))
        }
    }
}

@Composable
private fun AppPreview(app: InstalledApp, fs: Float) {
    MockWidgetCard("App", null, fs, fillHeight = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIconTile(app.label, app.icon, (fs * 5.2f).dp, packageName = app.packageName)
            Spacer(Modifier.height((fs * 0.8f).dp))
            Text(app.label, style = sans(fs * 1.7f, 800, MockText), maxLines = 1)
            Text(app.packageName, style = sans(fs * 1.2f, 500, MockMuted), maxLines = 1)
        }
    }
}

@Composable
private fun StatsPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val (total, free, _) = storageStats()
    MockWidgetCard("Stats", null, fs, fillHeight) {
        Row(horizontalArrangement = Arrangement.spacedBy((fs * 1.2f).dp)) {
            PerfStat(
                "STORAGE", formatGb(free).removeSuffix(" GB"), "GB free",
                "of ${formatGb(total)}", fs, Modifier.weight(1f)
            )
            PerfStat(
                "GAMES", "${data.games.size}", "in library",
                data.games.map { it.system.label }.distinct().take(3).joinToString(" · ")
                    .ifEmpty { "Link a ROM folder" },
                fs, Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BatteryPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val battery = batteryPercent(context)
    val charging = isBatteryCharging(context)
    val hoursLeft = if (!charging) estimateBatteryHoursLeft(data.batterySamples, battery) else null
    MockWidgetCard(
        "Battery",
        when {
            charging -> "Charging"
            hoursLeft != null -> "≈ %.1f h left".format(hoursLeft)
            else -> null
        },
        fs, fillHeight
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The mockup ring: colored arc, dark core, percent inside.
            Box(
                modifier = Modifier.size((fs * 9.5f).dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = size.minDimension * 0.14f
                    drawCircle(
                        Color.White.copy(alpha = 0.12f),
                        radius = size.minDimension / 2 - sw / 2,
                        style = Stroke(sw)
                    )
                    drawArc(
                        color = if (battery <= 20) MockRed else MockGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * battery.coerceIn(0, 100) / 100f,
                        useCenter = false,
                        topLeft = Offset(sw / 2, sw / 2),
                        size = Size(size.width - sw, size.height - sw),
                        style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                    drawCircle(
                        Color(0xFF211F29),
                        radius = size.minDimension / 2 - sw - 1f
                    )
                }
                Text("$battery%", style = sans(fs * 2f, 800, MockText))
            }
            Spacer(Modifier.width((fs * 1.6f).dp))
            Column {
                Text(
                    when {
                        charging -> "Charging"
                        hoursLeft != null -> "About %.1f hours left".format(hoursLeft)
                        else -> "Battery"
                    },
                    style = sans(fs * 2.2f, 800, MockText),
                    maxLines = 1
                )
                Spacer(Modifier.height((fs * 0.35f).dp))
                Text(
                    "Tap opens the battery sheet",
                    style = sans(fs * 1.5f, 500, MockMuted),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickPreview(fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val toggles = listOf(
        "Wi-Fi" to wifiEnabled(context),
        "Bluetooth" to bluetoothEnabled(context),
        "Airplane" to airplaneEnabled(context),
        "Do Not Disturb" to isDndOn(context)
    )
    MockWidgetCard("Quick settings", null, fs, fillHeight) {
        Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
            toggles.forEach { (label, on) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape((fs * 1.1f).dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = (fs * 0.8f).dp, vertical = (fs * 0.9f).dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size((fs * 2.8f).dp)
                            .clip(CircleShape)
                            .background(if (on) MockCoral else Color(0xFF2C2B33)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size((fs * 0.9f).dp)
                                .clip(CircleShape)
                                .background(if (on) Color.White else MockMuted)
                        )
                    }
                    Spacer(Modifier.height((fs * 0.6f).dp))
                    Text(
                        label,
                        style = sans(fs * 1.15f, 800, MockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (on) "On" else "Off",
                        style = sans(fs * 1.05f, 700, MockMuted),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Wallpaper settings, opened from the picker preview header and shown
 * right there over the picker (the mockup panel): live wallpaper
 * previews in a grid up top, plain colors along the bottom. Picking
 * applies immediately, so the home preview behind it updates; B (or
 * the back pill) returns to the picker. A stock wallpaper that is
 * not downloaded yet downloads first, then applies.
 */
@Composable
private fun WallpaperSettingsPanel(
    homeBackground: HomeBackground,
    controllerType: ControllerType,
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit,
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit,
    onFocused: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog by StockWallpapers.catalog.collectAsState()
    val revision by StockWallpapers.revision.collectAsState()
    val progress = remember { mutableStateMapOf<String, Float>() }
    LaunchedEffect(Unit) {
        StockWallpapers.refresh(context.applicationContext)
    }
    val downloaded by produceState(emptyMap<String, String>(), catalog, revision) {
        value = withContext(Dispatchers.IO) {
            catalog.mapNotNull { w ->
                StockWallpapers.localLocation(context, w.id)?.let { w.id to it }
            }.toMap()
        }
    }

    fun pick(wallpaper: StockWallpaper) {
        if (wallpaper.id in progress) return
        if (downloaded[wallpaper.id] != null) {
            onStockBackgroundSelected(wallpaper.stockUri, BackgroundTarget.BOTH)
            return
        }
        progress[wallpaper.id] = 0f
        scope.launch {
            val ok = StockWallpapers.download(context.applicationContext, wallpaper) { p ->
                progress[wallpaper.id] = p
            }
            progress.remove(wallpaper.id)
            if (ok) {
                onStockBackgroundSelected(wallpaper.stockUri, BackgroundTarget.BOTH)
            } else {
                Toast.makeText(
                    context,
                    "Could not download ${wallpaper.label}. Check your connection and try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MockPanel)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Wallpaper", style = sans(21f, 700, MockText))
                Spacer(Modifier.height(2.dp))
                Text(
                    "Live wallpapers up top, plain colors along the bottom.",
                    style = sans(13f, 500, MockMuted)
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MockCard)
                    .border(1.dp, MockLine, RoundedCornerShape(999.dp))
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .clickable { onBack() }
                    .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ButtonChip(controllerType.rightButton, MockRed, Color(0xFF3D0606))
                Spacer(Modifier.width(8.dp))
                Text("Back to widgets", style = sans(13f, 600, MockText))
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 20.dp, vertical = 14.dp
            )
        ) {
          item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE WALLPAPERS ", style = mono(11f, 500, MockMuted, 0.16f))
                Text("· animated", style = mono(11f, 700, MockCoralBright))
                Spacer(Modifier.weight(1f))
                Text(StockWallpapers.CREDIT, style = sans(11.5f, 500, MockFaint))
            }
            Spacer(Modifier.height(12.dp))
            if (catalog.isEmpty()) {
                Text(
                    "Loading live wallpapers…",
                    style = sans(13f, 500, MockMuted),
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
          }
            itemsIndexed(catalog.chunked(3)) { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    row.forEachIndexed { colIndex, wallpaper ->
                        val applied = StockWallpapers.normalize(homeBackground.gifUri) == wallpaper.stockUri
                        LiveWallpaperTile(
                            wallpaper = wallpaper,
                            applied = applied,
                            downloadedLocation = downloaded[wallpaper.id],
                            progress = progress[wallpaper.id],
                            autoFocus = rowIndex == 0 && colIndex == 0,
                            onFocused = onFocused,
                            onClick = { pick(wallpaper) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MockLine))
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("COLORS", style = mono(11f, 500, MockMuted, 0.16f))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BuiltInBackground.entries.forEach { bg ->
                    val selected = homeBackground.customImageUri == null &&
                        homeBackground.gifUri == null && homeBackground.builtIn == bg
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .selectedRing(selected, 12f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(bg.argb))
                                .border(
                                    2.dp,
                                    if (selected) MockCoral else Color.White.copy(alpha = 0.18f),
                                    RoundedCornerShape(12.dp)
                                )
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .clickable { onBuiltInBackgroundSelected(bg) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Text("✓", style = sans(16f, 800, Color.White))
                            }
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            bg.label,
                            style = sans(12f, 600, if (selected) MockText else MockMuted),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveWallpaperTile(
    wallpaper: StockWallpaper,
    applied: Boolean,
    downloadedLocation: String?,
    progress: Float?,
    autoFocus: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }
    }
    Box(
        modifier = modifier
            .aspectRatio(16f / 9.6f)
            .selectedRing(applied, 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .border(
                2.dp,
                if (applied) MockCoral else MockLine,
                RoundedCornerShape(16.dp)
            )
            .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .clickable { onClick() }
    ) {
        if (downloadedLocation != null) {
            AnimatedGifView(uriString = downloadedLocation, modifier = Modifier.fillMaxSize())
        } else {
            StockWallpaperStill(wallpaper.id, Modifier.fillMaxSize())
        }
        // LIVE tag, top-left.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x8C0A0A0E))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
                .padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(MockGreen))
            Spacer(Modifier.width(6.dp))
            Text("LIVE", style = mono(10f, 700, Color.White, 0.1f))
        }
        if (applied) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MockCoral),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", style = sans(13f, 800, Color.White))
            }
        }
        Text(
            wallpaper.label,
            style = sans(14f, 700, Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp, end = 12.dp)
        )
        if (downloadedLocation == null && progress == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x8C0A0A0E))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    "Download · ${formatWallpaperSize(wallpaper.bytes)}",
                    style = sans(11f, 700, Color.White),
                    maxLines = 1
                )
            }
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                color = MockCoral,
                trackColor = Color.White.copy(alpha = 0.15f),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x8C0A0A0E))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    "${(progress * 100).roundToInt()}%",
                    style = mono(11f, 700, Color.White)
                )
            }
        }
    }
}
