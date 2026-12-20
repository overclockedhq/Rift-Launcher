package com.overclocked.launcher.ui.components

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.CcStats
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.controlcenter.OdinControl
import com.overclocked.launcher.controlcenter.ThermalLevel
import com.overclocked.launcher.controlcenter.ThermalsTracker
import com.overclocked.launcher.controlcenter.fanLabel
import com.overclocked.launcher.controlcenter.thermalLevel
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomePlacement
import com.overclocked.launcher.data.HomeGridMetrics
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.data.PinnedItem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RecentCaptures
import com.overclocked.launcher.data.friendlyDeviceName
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.clampGridCol
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.missingDualSourceTarget
import com.overclocked.launcher.data.parseAchievementGameTarget
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn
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
 * preview on the right: the user's actual home layout (every
 * existing widget and pinned app at its real grid cell, scrollable)
 * with the new widget as a dashed ghost that can be moved around
 * the grid before confirming — existing tiles reflow live to make
 * room, Android/iOS style. S / M / L (or LB / RB) resize the ghost
 * in place, A starts placing then confirms, B backs out (nothing is
 * written until confirm, so cancelling restores the layout). There is no wallpaper switcher in the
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

// Home refresh (Dec 19, 2026): the picker binds to the live
// accent and glass surfaces instead of the mockup's fixed
// coral palette. Mock* names stay for the preview primitives;
// the coral tokens resolve through the accent helpers below.
private val MockBg = Color(0xFF0D0C10)
private val MockPanel = Color(0xF2141318)
private val MockCard = Color.White.copy(alpha = 0.04f)
private val MockCard2 = Color.White.copy(alpha = 0.07f)
private val MockLine = Color.White.copy(alpha = 0.09f)
private val MockText = Color(0xFFF4F2F7)
private val MockMuted = Color(0xFFA49FB2)
private val MockFaint = Color(0xFF6F6A7E)

@Composable
private fun pickerAccent(): Color = LocalAccentColor.current

@Composable
private fun pickerAccentBright(): Color =
    androidx.compose.ui.graphics.lerp(LocalAccentColor.current, Color.White, 0.35f)
private val MockGreen = Color(0xFF4ADE80)
private val MockYellow = Color(0xFFFACC15)
private val MockRed = Color(0xFFF87171)

private enum class PickerStep { MAIN, GAME, HERO, APP, ACHIEVEMENT, UP_NEXT }
private enum class FocusZone { LIST, WALLPAPER, SIZE, ADD, PANEL }

/** S / M / L as square-grid footprints (Note 16, 12 columns):
 * wide keeps the old physical widths (4/8/8 cells) with row
 * counts the migration maps the old heights to; square is true
 * squares (2x2, 4x4, 6x6); stat stays wide-and-short. */
private fun wideSize(index: Int): TileSize = when (index) {
    0 -> tileSizeForCells(4, 2)
    2 -> tileSizeForCells(8, 3)
    else -> tileSizeForCells(8, 2)
}

private fun squareSize(index: Int): TileSize = when (index) {
    0 -> tileSizeForCells(2, 2)
    2 -> tileSizeForCells(6, 6)
    else -> tileSizeForCells(4, 4)
}

private fun statSize(index: Int): TileSize = when (index) {
    0 -> tileSizeForCells(2, 1)
    2 -> tileSizeForCells(4, 2)
    else -> tileSizeForCells(4, 1)
}

private class PickerEntry(
    val id: String,
    val name: String,
    val desc: String,
    val sizeFor: (Int) -> TileSize,
    val defaultSizeIndex: Int = 1,
    val enabled: Boolean = true,
    val disabledText: String? = null,
    val step: PickerStep? = null,
    // How many S/M/L stops this entry offers (Cluster Tune
    // and Storage are S/M only since Dec 19, 2026).
    val sizeCount: Int = 3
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
    val driveModeUi: DriveModeUi?,
    val gameArtwork: Map<String, String>,
    val gameHeroArtwork: Map<String, String>,
    val batterySamples: List<BatterySample>,
    val stats: CcStats,
    val cpuHistory: List<Int>,
    // 0.5.6: the Updates preview reads the same Rift update state
    // the home card shows.
    val updateState: AppUpdate.UpdateState = AppUpdate.UpdateState(),
    // Phase 6: the shared milestone evaluation + the page's
    // placed widgets, so dual-source previews show the source
    // a placement would actually take (the second placement
    // previews the other source).
    val milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    val placedWidgets: List<HomeWidget> = emptyList()
)

@Composable
fun AddWidgetPickerSheet(
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    widgets: List<HomeWidget>,
    pinnedItems: List<PinnedItem> = emptyList(),
    statsStripVisible: Boolean,
    hiddenStats: Set<String> = emptySet(),
    statOrder: List<String> = listOf("storage", "games"),
    driveModeVisible: Boolean = true,
    controllerType: ControllerType = ControllerType.XBOX_360,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    jumpBackInGame: GameEntry? = null,
    driveModeUi: DriveModeUi? = null,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    batterySamples: List<BatterySample> = emptyList(),
    updateState: AppUpdate.UpdateState = AppUpdate.UpdateState(),
    // Phase 6: the shared milestone evaluation for the
    // dual-source previews (Rift points, milestones Next
    // unlock, per-game milestones).
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    homeBackground: HomeBackground = HomeBackground(),
    // The layout the preview must mirror: mode + which page is
    // being edited. Without these the preview always showed the
    // scroll-down home, even in Scroll right / Pages.
    layoutMode: HomeLayoutMode = HomeLayoutMode.SCROLL_DOWN,
    pageIndex: Int = 0,
    pageCount: Int = 1,
    pageName: String = "Home",
    // Whole rows that fit one fixed-height page (Pages / Scroll
    // right), computed by the caller from the real home geometry
    // (homePageRowCapacity). 0 = compute a fallback here.
    pageRowCapacity: Int = 0,
    // The real home grid geometry (measured home viewport in
    // layout dp). The preview renders this grid scaled to fit
    // the pane; it never recomputes columns/rows from pane size.
    homeGridMetrics: HomeGridMetrics? = null,
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit = {},
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit = { _, _ -> },
    onAddClock: (TileSize, HomePlacement) -> Unit,
    onPickPhoto: (TileSize, HomePlacement) -> Unit,
    onAddGame: (GameEntry, TileSize, HomePlacement) -> Unit,
    onAddHero: (GameEntry, TileSize, HomePlacement) -> Unit = { _, _, _ -> },
    onAddJumpBackIn: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddFavorites: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddApp: (InstalledApp, TileSize, HomePlacement) -> Unit,
    onAddPlaytime: (TileSize, HomePlacement) -> Unit,
    onAddGames: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddDriveModes: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddQuickSettings: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    // Phase 6: dual-source adds carry the offered source —
    // points/next-unlock as the widget target, per-game as a
    // milestones flag (the picker offers the source the page
    // is missing; both placed blocks the entry).
    onAddAchievementPoints: (TileSize, HomePlacement, String) -> Unit = { _, _, _ -> },
    onAddAchievementGame: (GameEntry, TileSize, HomePlacement, Boolean) -> Unit = { _, _, _, _ -> },
    onAddStorage: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddUpdates: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddBatteryForecast: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddTodaySession: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddThermals: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddQuickToggles: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddRecentCaptures: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddRaNextUnlock: (TileSize, HomePlacement, String) -> Unit = { _, _, _ -> },
    onAddUpNext: (List<String>, TileSize, HomePlacement) -> Unit = { _, _, _ -> },
    onAddPickForMe: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onAddFreeThisWeek: (TileSize, HomePlacement) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(PickerStep.MAIN) }
    var wallpaperOpen by remember { mutableStateOf(false) }
    var focusZone by remember { mutableStateOf(FocusZone.LIST) }

    // Continuous canvas passes every page's widgets; one-max
    // dedup is per page, so entry availability reads the page
    // the picker opened on.
    val dedupWidgets = if (layoutMode == HomeLayoutMode.SCROLL_RIGHT) {
        widgets.filter { it.page == pageIndex }
    } else widgets
    val entries = remember(widgets, games, apps, statsStripVisible, hiddenStats, statOrder, driveModeVisible) {
        listOf(
            PickerEntry(
                "clock", "Clock", "Time and date, big enough to read across the room.",
                ::wideSize,
                enabled = dedupWidgets.none { it.type == HomeWidgetType.CLOCK },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "jump", "Jump Back In", "Your last game, one press from resuming where you left off.",
                ::wideSize,
                enabled = dedupWidgets.none { it.type == HomeWidgetType.JUMP_BACK_IN },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "favorites", "Favorites", "Your favorite games and apps on one shelf.",
                ::wideSize, defaultSizeIndex = 2,
                enabled = dedupWidgets.none { it.type == HomeWidgetType.FAVORITES },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "playtime", "Playtime", "Your playtime at a glance — total time and your busiest days.",
                ::wideSize,
                enabled = dedupWidgets.none { it.type == HomeWidgetType.PLAYTIME },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "performance", "Performance", "CPU, GPU and temps live — the cluster, without opening settings.",
                ::wideSize,
                enabled = !driveModeVisible && dedupWidgets.none { it.type == HomeWidgetType.DRIVE_MODES },
                disabledText = "Already on home",
                sizeCount = 2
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
            // Round 2: the bundled Stats strip entry is retired
            // (storage and battery have dedicated widgets). The
            // rolling Games card stands alone as "All games"; its
            // dedup checks only for a flow STAT games widget on
            // this page — the top stats strip showing the count
            // must not block re-adding the rolling card.
            PickerEntry(
                "games", "All games", "Your library rolling by — covers, heroes and the count. Large becomes a scrolling cover wall.",
                ::statSize,
                enabled = dedupWidgets.none {
                    it.type == HomeWidgetType.STAT && it.target == "games"
                },
                disabledText = "Already on home"
            ),
            // Dec 19, 2026: the plain Battery widget is removed
            // — Battery forecast below is the only battery
            // widget (placed battery stats migrate to it).
            PickerEntry(
                "storage", "Storage", "Internal and SD card space, with a warning before a card fills up.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.STORAGE },
                disabledText = "Already on this page",
                // Phase 4: Storage lost its Large size.
                sizeCount = 2
            ),
            PickerEntry(
                "battery-forecast", "Battery forecast", "How long this charge lasts at your current draw.",
                ::squareSize,
                enabled = widgets.none { it.type == HomeWidgetType.BATTERY_FORECAST },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "today", "Today", "Today's playtime against a daily goal you set with Y.",
                ::squareSize,
                enabled = widgets.none { it.type == HomeWidgetType.TODAY_SESSION },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "updates", "Updates", "Rift and emulator updates at a glance. Tap to check.",
                ::squareSize,
                enabled = widgets.none { it.type == HomeWidgetType.UPDATES },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "thermals", "Thermals", "CPU, GPU and battery temps with throttling status and session peak.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.THERMALS },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "quick-toggles", "Quick toggles", "Performance profile, fan, radios and brightness — toggled in place.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.QUICK_TOGGLES },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "captures", "Recent captures", "Your latest screenshots and clips, one tap to open or share.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.RECENT_CAPTURES },
                disabledText = "Already on this page"
            ),
            // Phase 6: the dual-source entries stay enabled
            // until BOTH sources sit on the page — the second
            // placement offers the other source (mockup:
            // place Achievements, then Milestones; only the
            // third attempt reads "Already on your home").
            PickerEntry(
                "ach-points", "Achievement points",
                when (missingDualSourceTarget(
                    HomeWidgetType.ACHIEVEMENT_POINTS,
                    dedupWidgets.filter { it.type == HomeWidgetType.ACHIEVEMENT_POINTS }
                        .map { it.target }
                )) {
                    com.overclocked.launcher.data.POINTS_RIFT_TARGET ->
                        "Add the Rift points version — milestones and achievements, counted together. Large shows both sources."
                    else ->
                        "RetroAchievements or Rift points, this week and lifetime. Large shows both; place it twice for one of each."
                },
                ::wideSize,
                enabled = missingDualSourceTarget(
                    HomeWidgetType.ACHIEVEMENT_POINTS,
                    dedupWidgets.filter { it.type == HomeWidgetType.ACHIEVEMENT_POINTS }
                        .map { it.target }
                ) != null,
                disabledText = "Already on your home"
            ),
            PickerEntry(
                "ach-game", "Achievements",
                "One game's achievements or milestones. A game can carry both — place it twice, once per source.",
                ::squareSize,
                enabled = games.any { g ->
                    com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(g.system) &&
                        missingDualSourceTarget(
                            HomeWidgetType.ACHIEVEMENT_GAME,
                            dedupWidgets.filter { it.type == HomeWidgetType.ACHIEVEMENT_GAME }
                                .map { it.target },
                            g.id
                        ) != null
                },
                disabledText = "No RetroAchievements games in your library",
                step = PickerStep.ACHIEVEMENT
            ),
            PickerEntry(
                "ra-next", "Next unlock",
                when (missingDualSourceTarget(
                    HomeWidgetType.RA_NEXT_UNLOCK,
                    dedupWidgets.filter { it.type == HomeWidgetType.RA_NEXT_UNLOCK }
                        .map { it.target }
                )) {
                    com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET ->
                        "Add the Rift milestones version — your next milestones, 1, 2 or 5 by size."
                    else ->
                        "Your closest unlocks — 1, 2 or 5 by size. RetroAchievements or Rift milestones; place it twice for one of each."
                },
                ::wideSize,
                enabled = missingDualSourceTarget(
                    HomeWidgetType.RA_NEXT_UNLOCK,
                    dedupWidgets.filter { it.type == HomeWidgetType.RA_NEXT_UNLOCK }
                        .map { it.target }
                ) != null,
                disabledText = "Already on your home"
            ),
            PickerEntry(
                "up-next", "Up next",
                "Your backlog queue — pin up to $UP_NEXT_MAX_GAMES games to play next.",
                ::wideSize,
                enabled = games.isNotEmpty() &&
                    widgets.none { it.type == HomeWidgetType.UP_NEXT },
                disabledText = if (games.isEmpty()) {
                    "No games. Link a ROM folder first"
                } else {
                    "Already on this page"
                },
                step = PickerStep.UP_NEXT
            ),
            PickerEntry(
                "pick-for-me", "Pick for me",
                "Can't decide? One weighted-random pick from your library.",
                ::squareSize,
                enabled = games.isNotEmpty() &&
                    widgets.none { it.type == HomeWidgetType.PICK_FOR_ME },
                disabledText = if (games.isEmpty()) {
                    "No games. Link a ROM folder first"
                } else {
                    "Already on this page"
                }
            ),
            PickerEntry(
                "free-week", "Free this week",
                "Free-to-keep PC games from Overclocked Weekly × FreeGG.",
                ::wideSize,
                enabled = widgets.none { it.type == HomeWidgetType.FREE_THIS_WEEK },
                disabledText = "Already on this page"
            )
        )
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var sizeIndex by remember { mutableIntStateOf(entries[0].defaultSizeIndex) }
    var subIndex by remember { mutableIntStateOf(0) }
    // 0.5.6: the up next queue being picked (max
    // UP_NEXT_MAX_GAMES game ids, in pin order). Pre-selected
    // with the defaults on step entry.
    var upNextSelected by remember { mutableStateOf<List<String>>(emptyList()) }
    fun toggleUpNext(gameId: String) {
        upNextSelected = when {
            gameId in upNextSelected -> upNextSelected - gameId
            upNextSelected.size >= UP_NEXT_MAX_GAMES -> upNextSelected
            else -> upNextSelected + gameId
        }
    }
    val entry = entries[selectedIndex.coerceIn(0, entries.lastIndex)]

    // Placement preview: the real home tiles (widgets + pinned apps
    // at their real cells) and the ghost widget's cell on the same
    // grid. The ghost starts appended below everything — where adds
    // used to land — never forced to the top; move it with the
    // D-pad / stick or by dragging it in the preview, and existing
    // tiles reflow live to make room. Nothing is written until
    // confirm, so B / cancel restores the original layout exactly.
    val homeTiles = remember(widgets, pinnedItems, layoutMode, pageCount) {
        previewHomeTiles(
            widgets, pinnedItems,
            if (layoutMode == HomeLayoutMode.SCROLL_RIGHT) HOME_GRID_COLUMNS * (pageCount + 1)
            else HOME_GRID_COLUMNS
        )
    }
    val homeBottomRow = homeTiles.maxOfOrNull { it.row + it.rows } ?: 0
    // Fixed-height modes (Pages / Scroll right) bound placement
    // to the rows that actually fit the page: reflow may never
    // push a tile below them, because the page cannot scroll
    // down to reveal it (Chris, Dec 12 — a second add shoved the
    // first widget down into the clipped zone). Scroll down
    // keeps the original unbounded push-down reflow.
    val fixedHeight = layoutMode != HomeLayoutMode.SCROLL_DOWN
    val continuous = layoutMode == HomeLayoutMode.SCROLL_RIGHT
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val effectiveHomeGridMetrics = (homeGridMetrics ?: com.overclocked.launcher.data.homeGridMetrics(
        viewportWidthDp = configuration.screenWidthDp.toFloat(),
        viewportHeightDp = configuration.screenHeightDp.toFloat(),
        statsStripVisible = statsStripVisible,
        hiddenStats = hiddenStats,
        statOrder = statOrder,
        driveModeVisible = driveModeVisible,
        bottomClearanceDp = 94f
    )).let {
        if (homeGridMetrics == null && pageRowCapacity > 0) it.copy(rowCapacity = pageRowCapacity) else it
    }
    val rowCapacity = effectiveHomeGridMetrics.rowCapacity
    // Continuous canvas width in columns: every page plus one
    // page-width of growth columns at the right end.
    val canvasCols = HOME_GRID_COLUMNS * (pageCount + 1)
    val maxCols = if (continuous) canvasCols else HOME_GRID_COLUMNS
    var placing by remember { mutableStateOf(false) }
    // Corner-drag resize: a custom footprint beyond S/M/L, set by
    // dragging the ghost's corner in the preview. S/M/L (buttons
    // or LB/RB) clear it back to the preset.
    var customSpan by remember { mutableStateOf<Int?>(null) }
    var customRows by remember { mutableStateOf<Int?>(null) }
    val ghostSize = entry.sizeFor(sizeIndex)
    val presetSpan = ghostSize.spanCols()
    val ghostSpan = customSpan ?: presetSpan
    val ghostRows = customRows ?: ghostSize.gridRows()
    fun clampGhostCol(col: Int, span: Int): Int {
        var clamped = col.coerceIn(0, (maxCols - span).coerceAtLeast(0))
        if (continuous) {
            // Storage is per page: sit against a seam, never
            // straddle it.
            val overflow = (clamped % HOME_GRID_COLUMNS) + span - HOME_GRID_COLUMNS
            if (overflow > 0) clamped -= overflow
        }
        return clamped
    }
    fun clampGhostRow(row: Int, rows: Int): Int =
        if (fixedHeight) row.coerceIn(0, (rowCapacity - rows).coerceAtLeast(0))
        else row.coerceIn(0, homeBottomRow + 4)
    fun firstFreeGhostCell(span: Int, rows: Int): Pair<Int, Int> {
        if (!fixedHeight) return 0 to homeBottomRow
        val maxRow = (rowCapacity - rows).coerceAtLeast(0)
        val startCol = if (continuous) pageIndex * HOME_GRID_COLUMNS else 0
        for (r in 0..maxRow) {
            var c = startCol
            while (c + span <= maxCols) {
                val seamOk = !continuous ||
                    (c % HOME_GRID_COLUMNS) + span <= HOME_GRID_COLUMNS
                val free = seamOk && homeTiles.none { tile ->
                    c < tile.col + tile.span && tile.col < c + span &&
                        r < tile.row + tile.rows && tile.row < r + rows
                }
                if (free) return c to r
                c++
            }
        }
        if (startCol > 0) {
            for (r in 0..maxRow) {
                var c = 0
                while (c + span <= startCol) {
                    val seamOk = (c % HOME_GRID_COLUMNS) + span <= HOME_GRID_COLUMNS
                    val free = seamOk && homeTiles.none { tile ->
                        c < tile.col + tile.span && tile.col < c + span &&
                            r < tile.row + tile.rows && tile.row < r + rows
                    }
                    if (free) return c to r
                    c++
                }
            }
        }
        return startCol to 0
    }
    var ghostCol by remember { mutableIntStateOf(0) }
    var ghostRow by remember { mutableIntStateOf(homeBottomRow) }
    // Start the ghost in genuinely free space in the fixed modes
    // (below everything in Scroll down, as before), so a second
    // add never begins by shoving the first widget down.
    LaunchedEffect(entry.id, layoutMode) {
        val start = firstFreeGhostCell(ghostSpan, ghostRows)
        ghostCol = start.first
        ghostRow = start.second
    }
    LaunchedEffect(ghostSpan, ghostRows) {
        ghostCol = clampGhostCol(ghostCol, ghostSpan)
        ghostRow = clampGhostRow(ghostRow, ghostRows)
    }
    fun setGhostCell(col: Int, row: Int) {
        placing = true
        ghostCol = clampGhostCol(col, ghostSpan)
        ghostRow = clampGhostRow(row, ghostRows)
    }
    fun setGhostSize(span: Int, rows: Int) {
        placing = true
        // Cluster Tune and Storage lost their Large size
        // (Dec 19, 2026): the corner drag clamps to the
        // Medium footprint too.
        val mediumCapped = entry.id == "performance" || entry.id == "storage"
        // Square-grid Medium is 8x2; the corner drag may grow
        // other widgets to 6 rows (the frame's resize ceiling).
        val maxSpan = if (mediumCapped) 8 else HOME_GRID_COLUMNS
        val maxRows = if (mediumCapped) 2 else 6
        customSpan = span.coerceIn(1, maxSpan)
        customRows = rows.coerceIn(1, maxRows)
        ghostCol = clampGhostCol(ghostCol, customSpan!!)
        ghostRow = clampGhostRow(ghostRow, customRows!!)
    }
    val placementCells = remember(homeTiles, ghostCol, ghostRow, ghostSpan, ghostRows, fixedHeight, rowCapacity, maxCols) {
        if (fixedHeight) {
            reflowHomeTilesBounded(homeTiles, ghostCol, ghostRow, ghostSpan, ghostRows, maxCols, rowCapacity)
        } else {
            reflowHomeTiles(homeTiles, ghostCol, ghostRow, ghostSpan, ghostRows)
        }
    }
    // Phase 6: the source a dual-source placement takes on a
    // given page's widgets — the missing one, or null when
    // both are placed (the entry blocks). Per-game needs the
    // picked game, so it resolves at confirm time.
    fun offeredDualTarget(type: HomeWidgetType, pageWidgets: List<HomeWidget>): String? =
        missingDualSourceTarget(
            type,
            pageWidgets.filter { it.type == type }.map { it.target }
        )
    val dedupBlocked = continuous && run {
        val oneMaxType = when (entry.id) {
            "clock" -> HomeWidgetType.CLOCK
            "jump" -> HomeWidgetType.JUMP_BACK_IN
            "playtime" -> HomeWidgetType.PLAYTIME
            else -> null
        }
        // Round 2: All games is one-per-page like the other
        // one-max widgets — on the continuous canvas the ghost
        // can cross onto a page that already has the rolling
        // card, and placement must block there (the repository
        // dedup would otherwise no-op silently).
        val gamesBlocked = entry.id == "games" && widgets.any {
            it.type == HomeWidgetType.STAT && it.target == "games" &&
                it.page == ghostCol / HOME_GRID_COLUMNS
        }
        // Phase 6: dual-source widgets block on a ghost page
        // only when that page already carries both sources
        // (per game + source for the per-game widget, resolved
        // against the picked game).
        val ghostPageWidgets = widgets.filter { it.page == ghostCol / HOME_GRID_COLUMNS }
        val dualBlocked = when (entry.id) {
            "ach-points" ->
                offeredDualTarget(HomeWidgetType.ACHIEVEMENT_POINTS, ghostPageWidgets) == null
            "ra-next" ->
                offeredDualTarget(HomeWidgetType.RA_NEXT_UNLOCK, ghostPageWidgets) == null
            else -> false
        }
        gamesBlocked || dualBlocked || (oneMaxType != null && widgets.any {
            it.type == oneMaxType && it.page == ghostCol / HOME_GRID_COLUMNS
        })
    }
    val placementValid = placementCells != null && !dedupBlocked
    fun currentPlacement(): HomePlacement {
        val cells = placementCells ?: emptyMap()
        return HomePlacement(
            col = if (continuous) ghostCol % HOME_GRID_COLUMNS else ghostCol,
            row = ghostRow,
            shiftedWidgets = homeTiles.filter { !it.pinned }
                .associate { it.storeKey to (cells[it.key] ?: (it.col to it.row)) },
            shiftedPinned = homeTiles.filter { it.pinned }
                .associate { it.storeKey to (cells[it.key] ?: (it.col to it.row)) },
            page = if (continuous) ghostCol / HOME_GRID_COLUMNS else -1,
            continuous = continuous
        )
    }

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
        games, apps, playtime, jumpBackInGame, driveModeUi,
        gameArtwork, gameHeroArtwork, batterySamples, stats, cpuHistory,
        updateState,
        milestoneStates = milestoneStates,
        placedWidgets = dedupWidgets
    )

    val subGames = remember(step, games, widgets) {
        when (step) {
            PickerStep.GAME -> games.filter { g ->
                dedupWidgets.none { it.type == HomeWidgetType.GAME && it.target == g.id }
            }
            PickerStep.HERO -> games.filter { g ->
                dedupWidgets.none { it.type == HomeWidgetType.HERO && it.target == g.id }
            }
            // Phase 6: a game stays pickable until BOTH its
            // sources are placed — the second pick places the
            // milestones widget for the same game.
            PickerStep.ACHIEVEMENT -> games.filter { g ->
                com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(g.system) &&
                    missingDualSourceTarget(
                        HomeWidgetType.ACHIEVEMENT_GAME,
                        dedupWidgets.filter { it.type == HomeWidgetType.ACHIEVEMENT_GAME }
                            .map { it.target },
                        g.id
                    ) != null
            }
            // 0.5.6: every game can join the queue (max UP_NEXT_MAX_GAMES picked).
            PickerStep.UP_NEXT -> games
            else -> emptyList()
        }
    }
    val subApps = remember(step, apps, widgets) {
        if (step == PickerStep.APP) apps.filter { a ->
            dedupWidgets.none { it.type == HomeWidgetType.APP && it.target == a.packageName }
        } else emptyList()
    }
    val subCount = if (step == PickerStep.APP) subApps.size else subGames.size

    fun selectEntry(index: Int) {
        selectedIndex = index
        sizeIndex = entries[index].defaultSizeIndex.coerceAtMost(entries[index].sizeCount - 1)
        customSpan = null
        customRows = null
        placing = false
        val start = firstFreeGhostCell(
            entries[index].sizeFor(entries[index].defaultSizeIndex).spanCols(),
            entries[index].sizeFor(entries[index].defaultSizeIndex).gridRows()
        )
        ghostCol = start.first
        ghostRow = start.second
    }

    fun confirmAdd() {
        if (wallpaperOpen) return
        // Fixed modes: a placement whose reflow would push a tile
        // off the page never confirms — existing tiles stay put.
        if (!placementValid) return
        val size = if (customSpan != null && customRows != null) {
            tileSizeForCells(customSpan!!, customRows!!)
        } else entry.sizeFor(sizeIndex)
        val placement = currentPlacement()
        // Phase 6: dual-source placements take the source the
        // target page is missing (the ghost's page on the
        // continuous canvas, the picker's page otherwise).
        val targetPageWidgets = if (continuous) {
            widgets.filter { it.page == ghostCol / HOME_GRID_COLUMNS }
        } else {
            dedupWidgets
        }
        when (step) {
            PickerStep.GAME -> subGames.getOrNull(subIndex)?.let { onAddGame(it, size, placement); onDismiss() }
            PickerStep.HERO -> subGames.getOrNull(subIndex)?.let { onAddHero(it, size, placement); onDismiss() }
            PickerStep.APP -> subApps.getOrNull(subIndex)?.let { onAddApp(it, size, placement); onDismiss() }
            PickerStep.ACHIEVEMENT -> subGames.getOrNull(subIndex)?.let { game ->
                val offered = missingDualSourceTarget(
                    HomeWidgetType.ACHIEVEMENT_GAME,
                    targetPageWidgets.filter { it.type == HomeWidgetType.ACHIEVEMENT_GAME }
                        .map { it.target },
                    game.id
                ) ?: return
                onAddAchievementGame(
                    game, size, placement,
                    parseAchievementGameTarget(offered).second
                )
                onDismiss()
            }
            PickerStep.UP_NEXT -> { onAddUpNext(upNextSelected, size, placement); onDismiss() }
            PickerStep.MAIN -> {
                if (!entry.enabled) return
                when (entry.id) {
                    "clock" -> onAddClock(size, placement)
                    "jump" -> onAddJumpBackIn(size, placement)
                    "favorites" -> onAddFavorites(size, placement)
                    "playtime" -> onAddPlaytime(size, placement)
                    "performance" -> onAddDriveModes(size, placement)
                    "photo" -> onPickPhoto(size, placement)
                    "games" -> onAddGames(size, placement)
                    "quick" -> onAddQuickSettings(size, placement)
                    "ach-points" -> offeredDualTarget(
                        HomeWidgetType.ACHIEVEMENT_POINTS, targetPageWidgets
                    )?.let { onAddAchievementPoints(size, placement, it) }
                    "storage" -> onAddStorage(size, placement)
                    "updates" -> onAddUpdates(size, placement)
                    "battery-forecast" -> onAddBatteryForecast(size, placement)
                    "today" -> onAddTodaySession(size, placement)
                    "thermals" -> onAddThermals(size, placement)
                    "quick-toggles" -> onAddQuickToggles(size, placement)
                    "captures" -> onAddRecentCaptures(size, placement)
                    "ra-next" -> offeredDualTarget(
                        HomeWidgetType.RA_NEXT_UNLOCK, targetPageWidgets
                    )?.let { onAddRaNextUnlock(size, placement, it) }
                    "pick-for-me" -> onAddPickForMe(size, placement)
                    "free-week" -> onAddFreeThisWeek(size, placement)
                }
                onDismiss()
            }
        }
    }

    // A / the action button: first press starts placing (move the
    // ghost in the preview), second press confirms at that cell.
    // Game / hero / app entries pick their target first, as before.
    fun primaryAction() {
        if (wallpaperOpen) return
        if (step == PickerStep.MAIN) {
            if (!entry.enabled) return
            entry.step?.let { target ->
                subIndex = 0
                if (target == PickerStep.UP_NEXT) {
                    // Continue-playing first, then unplayed in
                    // library order — the queue starts useful.
                    upNextSelected = upNextDefaults(games, playtime).map { it.id }
                }
                step = target
                return
            }
        } else if (subCount == 0) return
        if (!placing) {
            placing = true
            return
        }
        confirmAdd()
    }

    fun back() {
        when {
            wallpaperOpen -> wallpaperOpen = false
            placing -> placing = false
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
                    if (placing && !wallpaperOpen) {
                        when (event.key) {
                            Key.DirectionLeft -> { setGhostCell(ghostCol - 1, ghostRow); return@onPreviewKeyEvent true }
                            Key.DirectionRight -> { setGhostCell(ghostCol + 1, ghostRow); return@onPreviewKeyEvent true }
                            Key.DirectionUp -> { setGhostCell(ghostCol, ghostRow - 1); return@onPreviewKeyEvent true }
                            Key.DirectionDown -> { setGhostCell(ghostCol, ghostRow + 1); return@onPreviewKeyEvent true }
                            else -> Unit
                        }
                    }
                    when (event.key) {
                        Key.ButtonB, Key.Escape -> { back(); true }
                        Key.ButtonL1 -> {
                            if (!wallpaperOpen) {
                                sizeIndex = (sizeIndex - 1).coerceAtLeast(0)
                                customSpan = null
                                customRows = null
                            }
                            true
                        }
                        Key.ButtonR1 -> {
                            if (!wallpaperOpen) {
                                sizeIndex = (sizeIndex + 1).coerceAtMost(entry.sizeCount - 1)
                                customSpan = null
                                customRows = null
                            }
                            true
                        }
                        Key.ButtonA, Key.Enter, Key.NumPadEnter -> {
                            // A / Enter: start placing from the list,
                            // then confirm at the ghost's cell; on the
                            // header, size and wallpaper controls the
                            // focused control handles its own activation.
                            // 0.5.6: in the up next step, A on the list
                            // pins / unpins instead — placing starts
                            // from the Add button.
                            if (!wallpaperOpen && step == PickerStep.UP_NEXT &&
                                !placing && focusZone == FocusZone.LIST
                            ) {
                                subGames.getOrNull(subIndex)?.let { toggleUpNext(it.id) }
                                true
                            } else if (!wallpaperOpen && (placing || focusZone == FocusZone.LIST || focusZone == FocusZone.ADD)) {
                                primaryAction()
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
                                    PickerStep.ACHIEVEMENT -> "Pick a game"
                                    PickerStep.UP_NEXT -> "Pick up to $UP_NEXT_MAX_GAMES games"
                                },
                                style = riftTitle(21f, 700, MockText)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when (step) {
                                    PickerStep.MAIN -> "Every widget previews itself — no guessing."
                                    PickerStep.GAME -> "Pin it to your home screen, cover and all."
                                    PickerStep.HERO -> "The Now Playing hero card for this game."
                                    PickerStep.APP -> "Pin it to your home screen."
                                    PickerStep.ACHIEVEMENT -> "Its achievements — or, once those are placed, its milestones — on your home screen."
                                    PickerStep.UP_NEXT -> "A pins or unpins — your backlog queue, in order."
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
                                            PickerStep.ACHIEVEMENT -> "Every RetroAchievements game already has both widgets."
                                            PickerStep.UP_NEXT -> "No games yet. Link a ROM folder first."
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
                                    val queuePos = if (step == PickerStep.UP_NEXT) {
                                        upNextSelected.indexOf(game.id)
                                    } else {
                                        -1
                                    }
                                    SubCard(
                                        title = game.title,
                                        sub = if (step == PickerStep.UP_NEXT) {
                                            upNextSub(game, data.playtime["game:${game.id}"])
                                        } else {
                                            game.system.label
                                        },
                                        selected = index == subIndex,
                                        badgeText = if (queuePos >= 0) "${queuePos + 1}" else null,
                                        autoFocus = index == 0,
                                        onFocused = {
                                            focusZone = FocusZone.LIST
                                            subIndex = index
                                        },
                                        onClick = {
                                            subIndex = index
                                            if (step == PickerStep.UP_NEXT) toggleUpNext(game.id)
                                        }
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
                            Text(
                                if (placing) "PLACING — MOVE IT WHERE YOU WANT IT"
                                else when (layoutMode) {
                                    HomeLayoutMode.SCROLL_DOWN -> "YOUR HOME SCREEN"
                                    HomeLayoutMode.SCROLL_RIGHT ->
                                        "SCROLL RIGHT · ONE LONG HOME"
                                    HomeLayoutMode.PAGES ->
                                        "PAGE ${pageIndex + 1} OF $pageCount · ${pageName.uppercase()}"
                                },
                                style = mono(11f, 700, MockText, 0.16f)
                            )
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
                            upNextGames = upNextSelected.mapNotNull { id ->
                                games.firstOrNull { it.id == id }
                            },
                            sizeIndex = sizeIndex,
                            data = data,
                            homeBackground = homeBackground,
                            tiles = homeTiles,
                            statsStripVisible = statsStripVisible,
                            hiddenStats = hiddenStats,
                            statOrder = statOrder,
                            ghostCol = ghostCol,
                            ghostRow = ghostRow,
                            ghostSpan = ghostSpan,
                            ghostRows = ghostRows,
                            placing = placing,
                            layoutMode = layoutMode,
                            pageIndex = pageIndex,
                            pageCount = pageCount,
                            pageRowCapacity = rowCapacity,
                            homeGridMetrics = effectiveHomeGridMetrics,
                            placementValid = placementValid,
                            placementCells = placementCells,
                            driveModeVisible = driveModeVisible,
                            onGhostCell = { col, row -> setGhostCell(col, row) },
                            onGhostResize = { span, rows -> setGhostSize(span, rows) },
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
                                        PickerStep.GAME, PickerStep.HERO, PickerStep.ACHIEVEMENT ->
                                            subGames.getOrNull(subIndex)?.title ?: entry.name
                                        PickerStep.APP ->
                                            subApps.getOrNull(subIndex)?.label ?: entry.name
                                        PickerStep.UP_NEXT -> "Up next · ${upNextSelected.size}/$UP_NEXT_MAX_GAMES pinned"
                                        PickerStep.MAIN -> entry.name
                                    },
                                    style = riftTitle(16f, 700, MockText),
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
                                onSelect = {
                                    sizeIndex = it
                                    customSpan = null
                                    customRows = null
                                },
                                sizeCount = entry.sizeCount
                            )
                            Spacer(Modifier.width(14.dp))
                            AddButton(
                                label = when {
                                    placing && dedupBlocked -> "Already there"
                                    placing && !placementValid -> "No room here"
                                    placing && entry.id == "photo" && step == PickerStep.MAIN -> "Pick a photo"
                                    placing -> "Add here"
                                    step != PickerStep.MAIN -> "Place on home"
                                    !entry.enabled -> entry.disabledText ?: "Place on home"
                                    entry.step == PickerStep.APP -> "Pick an app"
                                    entry.step != null -> "Pick a game"
                                    else -> "Place on home"
                                },
                                enabled = (step != PickerStep.MAIN || entry.enabled) &&
                                    (!placing || placementValid),
                                controllerType = controllerType,
                                onFocused = { focusZone = FocusZone.ADD },
                                onClick = { primaryAction() }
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
                    HintKey("D-padUD", if (placing) "Move widget" else "Browse widgets")
                    if (placing) HintKey("Drag corner", "Resize")
                    HintKey(
                        "${controllerType.leftBumper} / ${controllerType.rightBumper}",
                        "Change size"
                    )
                    HintKey(
                        controllerType.bottomButton,
                        when {
                            placing -> "Add here"
                            step == PickerStep.UP_NEXT -> "Pin / unpin"
                            else -> "Place widget"
                        }
                    )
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
                            when {
                                placing -> "Cancel placement"
                                step == PickerStep.MAIN -> "Back to home"
                                else -> "Back to widgets"
                            },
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

/** The mockup's selected-card ring: accent border plus a soft outer ring. */
@Composable
private fun Modifier.selectedRing(selected: Boolean, radius: Float): Modifier {
    val ringColor = pickerAccent()
    return if (!selected) this else this.drawWithContent {
        drawContent()
        val o = 3.dp.toPx()
        drawRoundRect(
            color = ringColor.copy(alpha = 0.25f),
            topLeft = Offset(-o, -o),
            size = Size(size.width + 2 * o, size.height + 2 * o),
            cornerRadius = CornerRadius(radius.dp.toPx() + o),
            style = Stroke(3.dp.toPx())
        )
    }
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
            .border(2.dp, if (selected) pickerAccent() else MockLine, RoundedCornerShape(16.dp))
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
                        .background(pickerAccent().copy(alpha = 0.16f))
                        .border(1.dp, pickerAccent().copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("On home", style = sans(10.5f, 800, pickerAccentBright()), maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(pickerAccent()),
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
    // 0.5.6: queue position chip for the up next step ("1".."3");
    // replaces the focus check while a game is pinned.
    badgeText: String? = null,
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
            .border(2.dp, if (selected) pickerAccent() else MockLine, RoundedCornerShape(16.dp))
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
        if (badgeText != null) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(pickerAccent()),
                contentAlignment = Alignment.Center
            ) {
                Text(badgeText, style = sans(11f, 800, Color.White))
            }
        } else if (selected) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(pickerAccent()),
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
            // D-pad hints use the canonical glyph keys
            // (ControllerGlyphs: "D-pad" / "D-padLR" / "D-padUD")
            // and draw the glyph, like the #167 surfaces.
            if (isDpadKey(keys)) HintGlyph(keys, null, size = 18.dp, fontSp = 11.5f)
            else Text(keys, style = mono(11.5f, 700, MockText))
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
private fun SizeSegmented(
    sizeIndex: Int,
    onFocused: () -> Unit,
    onSelect: (Int) -> Unit,
    sizeCount: Int = 3
) {
    val accent = pickerAccent()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, MockLine, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf("S", "M", "L").take(sizeCount).forEachIndexed { index, label ->
            val active = index == sizeIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) accent else Color.Transparent)
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = sans(13f, 700, if (active) accent.readableOn() else MockMuted))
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
            .background(if (enabled) pickerAccent() else MockCard2)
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
 * One existing home tile in the placement preview: a stored widget or
 * a pinned app, at the exact cell the real home renders it (stored
 * cell, or the derived cell for never-placed tiles; pinned apps
 * resolved against widget cells exactly like
 * UnifiedHomeScreen.mergePinnedIntoFlow). [key] is unique in the
 * preview; [storeKey] is the id / package the repository knows.
 */
private class PreviewHomeTile(
    val key: String,
    val storeKey: String,
    val pinned: Boolean,
    val col: Int,
    val row: Int,
    val span: Int,
    val rows: Int,
    val widget: HomeWidget?,
    val pinnedItem: PinnedItem?
)

private fun previewHomeTiles(
    widgets: List<HomeWidget>,
    pinnedItems: List<PinnedItem>,
    maxCols: Int = HOME_GRID_COLUMNS
): List<PreviewHomeTile> {
    val occupied = mutableSetOf<Pair<Int, Int>>()
    fun occupy(col: Int, row: Int, span: Int, rows: Int) {
        for (c in col until col + span) for (r in row until row + rows) occupied += c to r
    }
    fun footprintFree(col: Int, row: Int, span: Int, rows: Int): Boolean {
        if (col < 0 || row < 0 || col + span > maxCols) return false
        for (c in col until col + span) for (r in row until row + rows) {
            if ((c to r) in occupied) return false
        }
        return true
    }
    fun firstFreeCell(startCol: Int, startRow: Int, span: Int, rows: Int): Pair<Int, Int> {
        var r = startRow.coerceAtLeast(0)
        while (r < startRow + 256) {
            var c = if (r == startRow) startCol.coerceIn(0, (maxCols - span).coerceAtLeast(0)) else 0
            while (c + span <= maxCols) {
                if (footprintFree(c, r, span, rows)) return c to r
                c++
            }
            r++
        }
        return 0 to ((occupied.maxOfOrNull { it.second } ?: -1) + 1)
    }
    val tiles = mutableListOf<PreviewHomeTile>()
    var cursorRow = 0
    widgets.sortedBy { it.position }.forEach { widget ->
        val span = widget.size.spanCols()
        val rows = widget.size.gridRows()
        val stored = if (widget.gridCol >= 0 && widget.gridRow >= 0) {
            widget.gridCol.coerceIn(0, (maxCols - span).coerceAtLeast(0)) to widget.gridRow
        } else {
            0 to cursorRow
        }
        // Stored cells can overlap or sit off-grid if an older
        // build wrote them that way — the preview (whose cells get
        // persisted on confirm) must show a layout that is safe
        // to write back, never the mangled one.
        val cell = if (footprintFree(stored.first, stored.second, span, rows)) stored
            else firstFreeCell(stored.first, stored.second, span, rows)
        occupy(cell.first, cell.second, widget.size.spanCols(), widget.size.gridRows())
        cursorRow = cell.second + widget.size.gridRows() + 1
        tiles += PreviewHomeTile(
            key = "widget:${widget.id}", storeKey = widget.id, pinned = false,
            col = cell.first, row = cell.second,
            span = widget.size.spanCols(), rows = widget.size.gridRows(),
            widget = widget, pinnedItem = null
        )
    }
    pinnedItems.sortedBy { it.position }.forEach { item ->
        val span = item.size.spanCols()
        val rows = item.size.gridRows()
        val stored = if (item.gridCol >= 0 && item.gridRow >= 0) {
            item.gridCol to item.gridRow
        } else {
            0 to 0
        }
        val cell = if (footprintFree(stored.first, stored.second, span, rows)) stored
            else firstFreeCell(stored.first, stored.second, span, rows)
        occupy(cell.first, cell.second, span, rows)
        tiles += PreviewHomeTile(
            key = "pinned:${item.packageName}", storeKey = item.packageName, pinned = true,
            col = cell.first, row = cell.second, span = span, rows = rows,
            widget = null, pinnedItem = item
        )
    }
    return tiles
}

/**
 * Live reflow, Android/iOS style: the ghost widget keeps the cell it
 * is moved to, and every existing tile keeps its column and is
 * pushed straight down below anything it would overlap — cascading,
 * so dragging the ghost to the top pushes the whole home down by the
 * ghost's height with no overlaps and no fighting to place it. Tiles
 * the ghost does not touch keep their exact cell, gaps included.
 * Returns each tile's final cell by preview key.
 */
private fun reflowHomeTiles(
    tiles: List<PreviewHomeTile>,
    ghostCol: Int,
    ghostRow: Int,
    ghostSpan: Int,
    ghostRows: Int
): Map<String, Pair<Int, Int>> {
    // Placed footprints: col, row, span, rows. The ghost goes first.
    val placed = mutableListOf(intArrayOf(ghostCol, ghostRow, ghostSpan, ghostRows))
    val cells = mutableMapOf<String, Pair<Int, Int>>()
    tiles.sortedWith(compareBy({ it.row }, { it.col })).forEach { tile ->
        var row = tile.row
        while (true) {
            val blockers = placed.filter { rect ->
                tile.col < rect[0] + rect[2] && rect[0] < tile.col + tile.span &&
                    row < rect[1] + rect[3] && rect[1] < row + tile.rows
            }
            if (blockers.isEmpty()) break
            row = blockers.maxOf { it[1] + it[3] }
        }
        placed += intArrayOf(tile.col, row, tile.span, tile.rows)
        cells[tile.key] = tile.col to row
    }
    return cells
}

/**
 * Bounded reflow for the fixed-height modes (Pages / Scroll
 * right): same push-down cascade as [reflowHomeTiles], but the
 * page is a hard box — if the ghost itself or any pushed tile
 * would end below [maxRows] (or past [maxCols]), the placement
 * is invalid and null is returned. Existing tiles then stay
 * exactly where they are and the ghost shows "no room" instead
 * of shoving a widget into the clipped zone under the dock.
 */
private fun reflowHomeTilesBounded(
    tiles: List<PreviewHomeTile>,
    ghostCol: Int,
    ghostRow: Int,
    ghostSpan: Int,
    ghostRows: Int,
    maxCols: Int,
    maxRows: Int
): Map<String, Pair<Int, Int>>? {
    if (ghostCol < 0 || ghostRow < 0 ||
        ghostCol + ghostSpan > maxCols || ghostRow + ghostRows > maxRows
    ) return null
    val placed = mutableListOf(intArrayOf(ghostCol, ghostRow, ghostSpan, ghostRows))
    val cells = mutableMapOf<String, Pair<Int, Int>>()
    tiles.sortedWith(compareBy({ it.row }, { it.col })).forEach { tile ->
        var row = tile.row
        while (true) {
            val blockers = placed.filter { rect ->
                tile.col < rect[0] + rect[2] && rect[0] < tile.col + tile.span &&
                    row < rect[1] + rect[3] && rect[1] < row + tile.rows
            }
            if (blockers.isEmpty()) break
            row = blockers.maxOf { it[1] + it[3] }
        }
        if (row + tile.rows > maxRows || tile.col + tile.span > maxCols) return null
        placed += intArrayOf(tile.col, row, tile.span, tile.rows)
        cells[tile.key] = tile.col to row
    }
    return cells
}

/**
 * The right side: the user's ACTUAL home screen — stats strip, then
 * every existing widget and pinned app at its real grid cell, on the
 * real 6-column / 96dp-row grid with the real 20dp side padding and
 * 4dp tile inset, scaled uniformly to the preview pane — scrollable
 * up and down like the vertical home. The new widget is a dashed
 * ghost on that grid: move it with the D-pad / stick or drag it with
 * a finger, existing tiles reflow live to make room, and confirming
 * persists exactly what the preview shows. (The old preview was a
 * fabricated mock — status bar, device pill, first-five-games shelf,
 * dock — that never received the existing layout at all, which is
 * why things looked dropped and the new widget sat at the top.)
 */
@Composable
private fun HomePreview(
    entry: PickerEntry,
    step: PickerStep,
    subGame: GameEntry?,
    subApp: InstalledApp?,
    upNextGames: List<GameEntry> = emptyList(),
    sizeIndex: Int,
    data: PreviewData,
    homeBackground: HomeBackground,
    tiles: List<PreviewHomeTile>,
    statsStripVisible: Boolean,
    hiddenStats: Set<String>,
    statOrder: List<String>,
    ghostCol: Int,
    ghostRow: Int,
    ghostSpan: Int,
    ghostRows: Int,
    placing: Boolean,
    layoutMode: HomeLayoutMode = HomeLayoutMode.SCROLL_DOWN,
    pageIndex: Int = 0,
    pageCount: Int = 1,
    pageRowCapacity: Int = 3,
    homeGridMetrics: HomeGridMetrics? = null,
    placementValid: Boolean = true,
    placementCells: Map<String, Pair<Int, Int>>? = null,
    driveModeVisible: Boolean = false,
    onGhostCell: (Int, Int) -> Unit,
    onGhostResize: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val ghostColState by rememberUpdatedState(ghostCol)
    val ghostRowState by rememberUpdatedState(ghostRow)
    val ghostSpanState by rememberUpdatedState(ghostSpan)
    val ghostRowsState by rememberUpdatedState(ghostRows)
    val onGhostCellState by rememberUpdatedState(onGhostCell)
    val onGhostResizeState by rememberUpdatedState(onGhostResize)
    // Invalid placement: existing tiles render at their real
    // cells (nothing moves) and the ghost shows the refusal.
    val cells = placementCells ?: tiles.associate { it.key to (it.col to it.row) }
    val fixedHeight = layoutMode != HomeLayoutMode.SCROLL_DOWN
    val continuous = layoutMode == HomeLayoutMode.SCROLL_RIGHT
    val canvasCols = HOME_GRID_COLUMNS * (pageCount + 1)
    val bottomRow = maxOf(
        ghostRow + ghostRows,
        tiles.maxOfOrNull { tile -> (cells[tile.key]?.second ?: tile.row) + tile.rows } ?: 0
    )

    BoxWithConstraints(modifier = modifier.clip(RoundedCornerShape(0.dp))) {
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        // Uniform miniature of the real home: the grid math comes
        // from HomeGridMetrics — the measured home viewport in
        // layout dp, the same cell width / 96dp rows / widgets-top
        // offset / row capacity the real home uses. The pane size
        // only chooses the render scale; it never recomputes
        // columns, rows, or cell size. (The old preview derived
        // its page from LocalConfiguration system dp and pane
        // bounds, so at a non-100% UI scale it thought the page
        // was narrower/shorter than the real home and cut tiles
        // off — Chris's Dec 12 screenshot.)
        val fallbackConfiguration = LocalConfiguration.current
        val metrics = homeGridMetrics ?: com.overclocked.launcher.data.homeGridMetrics(
            viewportWidthDp = fallbackConfiguration.screenWidthDp.toFloat().coerceAtLeast(1f),
            viewportHeightDp = fallbackConfiguration.screenHeightDp.toFloat().coerceAtLeast(1f),
            statsStripVisible = statsStripVisible,
            hiddenStats = hiddenStats,
            statOrder = statOrder,
            driveModeVisible = driveModeVisible,
            bottomClearanceDp = 94f
        ).let { if (pageRowCapacity > 0) it.copy(rowCapacity = pageRowCapacity) else it }
        val realPageWidthDp = metrics.viewportWidthDp.coerceAtLeast(1f)
        val realPageHeightDp = metrics.viewportHeightDp.coerceAtLeast(1f)
        val widthScale = (maxWidth.value / realPageWidthDp).coerceIn(0.05f, 1f)
        val heightScale = (maxHeight.value / realPageHeightDp).coerceIn(0.05f, 1f)
        val scale = if (fixedHeight) minOf(widthScale, heightScale) else widthScale
        val pageWidthDp = realPageWidthDp * scale
        val pageHeightDp = realPageHeightDp * scale
        val sidePadDp = (metrics.horizontalPaddingDp / 2f) * scale
        val cellWidthDp = metrics.cellWidthDp * scale
        val rowHeightDp = metrics.rowHeightDp * scale
        val canvasWidthDp = metrics.horizontalPaddingDp * scale + canvasCols * cellWidthDp
        val gridHeightDp = if (fixedHeight) metrics.rowCapacity * rowHeightDp
            else (bottomRow + 2) * rowHeightDp
        // Real chrome above the grid, scaled from the metrics:
        // the widgets flow starts at widgetsTopDp on the real
        // home, so it starts at widgetsTopDp * scale here.
        val widgetsTopDp = metrics.widgetsTopDp * scale
        val stripHeightDp = metrics.stripHeightDp * scale
        val driveHeightDp = metrics.driveHeightDp * scale
        val bottomReserveDp = metrics.bottomReserveDp * scale
        val scrollState = rememberScrollState()
        val hScrollState = rememberScrollState()
        val viewportWidthPx = with(density) { maxWidth.toPx() }

        // Keep the ghost on screen while it is moved with the D-pad.
        // Vertical follow is Scroll down only: Pages / Scroll right
        // previews are fixed-height like the real pages, and the
        // ghost row is clamped to the rows that fit (below).
        LaunchedEffect(ghostRow, placing, layoutMode) {
            if (!placing || layoutMode != HomeLayoutMode.SCROLL_DOWN) return@LaunchedEffect
            val ghostTopPx = with(density) { (widgetsTopDp + ghostRow * rowHeightDp).dp.toPx() }
            val ghostBottomPx = ghostTopPx + with(density) { (ghostRows * rowHeightDp).dp.toPx() }
            val marginPx = with(density) { 72.dp.toPx() }
            when {
                ghostTopPx < scrollState.value + marginPx ->
                    scrollState.animateScrollTo((ghostTopPx - marginPx).roundToInt().coerceAtLeast(0))
                ghostBottomPx > scrollState.value + viewportHeightPx - marginPx ->
                    scrollState.animateScrollTo(
                        (ghostBottomPx - viewportHeightPx + marginPx).roundToInt().coerceAtLeast(0)
                    )
            }
        }

        // Scroll right: the preview canvas scrolls right with the
        // ghost, so placement anywhere along the page is reachable
        // with the D-pad / stick, not just the visible slice.
        LaunchedEffect(ghostCol, placing, layoutMode) {
            if (!placing || layoutMode != HomeLayoutMode.SCROLL_RIGHT) return@LaunchedEffect
            val ghostLeftPx = with(density) { (sidePadDp + ghostCol * cellWidthDp).dp.toPx() }
            val ghostRightPx = ghostLeftPx + with(density) { (ghostSpan * cellWidthDp).dp.toPx() }
            val marginPx = with(density) { 48.dp.toPx() }
            when {
                ghostLeftPx < hScrollState.value + marginPx ->
                    hScrollState.animateScrollTo((ghostLeftPx - marginPx).roundToInt().coerceAtLeast(0))
                ghostRightPx > hScrollState.value + viewportWidthPx - marginPx ->
                    hScrollState.animateScrollTo(
                        (ghostRightPx - viewportWidthPx + marginPx).roundToInt().coerceAtLeast(0)
                    )
            }
        }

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

        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (layoutMode == HomeLayoutMode.SCROLL_RIGHT) {
                        Modifier.horizontalScroll(hScrollState)
                    } else Modifier
                ),
            horizontalArrangement = if (continuous) Arrangement.Start else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
        Column(
            modifier = Modifier
                // Continuous canvas: one wide column, edge padding
                // only at the two canvas ends — no page boxes.
                // Fixed-height modes render at the real page
                // height scaled to fit the pane (centered by the
                // Row), never stretched to the pane height.
                .width(if (continuous) canvasWidthDp.dp else pageWidthDp.dp)
                .then(
                    if (fixedHeight) Modifier.height(pageHeightDp.dp)
                    else Modifier.fillMaxHeight()
                )
                // Mirror the real canvas: only Scroll down scrolls
                // vertically. In Scroll right the Row's horizontal
                // scroll owns finger drags (the vertical scrollable
                // used to steal them, so the preview only ever
                // scrolled down — Chris, Dec 11).
                .verticalScroll(
                    scrollState,
                    enabled = layoutMode == HomeLayoutMode.SCROLL_DOWN
                )
                .padding(
                    start = sidePadDp.dp, end = sidePadDp.dp,
                    top = 0.dp, bottom = if (fixedHeight) 0.dp else 28.dp
                )
        ) {
            // Real chrome above the grid, at the real offsets:
            // the widgets flow starts widgetsTopDp down the real
            // page, so the strip / drive placeholders sit inside
            // a box of exactly that scaled height.
            val stripStats = if (statsStripVisible) statOrder.filter { it !in hiddenStats } else emptyList()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(widgetsTopDp.dp)
            ) {
                if (stripStats.isNotEmpty() && stripHeightDp > 0f) {
                    Box(modifier = Modifier.offset(y = (metrics.topPaddingDp * scale).dp)) {
                    Row(
                        modifier = Modifier
                            .then(
                                if (continuous) Modifier.width((HOME_GRID_COLUMNS * cellWidthDp).dp)
                                else Modifier.fillMaxWidth()
                            )
                            .height(stripHeightDp.dp),
                        horizontalArrangement = Arrangement.spacedBy((8f * scale).dp)
                    ) {
                        stripStats.forEach { stat ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape((12f * scale + 4f).dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, MockLine, RoundedCornerShape((12f * scale + 4f).dp))
                                    .padding(horizontal = (12f * scale).dp, vertical = (9f * scale).dp)
                            ) {
                                Text(
                                    when (stat) {
                                        "battery" -> "BATTERY"
                                        "storage" -> "STORAGE"
                                        else -> "GAMES"
                                    },
                                    style = mono((10f * scale).coerceAtLeast(8f), 500, MockMuted, 0.14f),
                                    maxLines = 1
                                )
                                Text(
                                    when (stat) {
                                        "battery" -> "${batteryPercent(context)}%"
                                        "storage" -> "${formatGb(storageStats().second)} free"
                                        else -> "${data.games.size} in library"
                                    },
                                    style = sans((15f * scale).coerceAtLeast(11f), 700, MockText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    }
                }
                if (driveModeVisible && metrics.driveAtTop && driveHeightDp > 0f) {
                    Box(
                        modifier = Modifier
                            .offset(
                                y = ((metrics.widgetsTopDp - 16f - metrics.arrangementGapDp - metrics.driveHeightDp) * scale).dp
                            )
                            .then(
                                if (continuous) Modifier.width((HOME_GRID_COLUMNS * cellWidthDp).dp)
                                else Modifier.fillMaxWidth()
                            )
                            .height(driveHeightDp.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MockCard.copy(alpha = 0.92f))
                            .border(1.dp, MockLine, RoundedCornerShape(16.dp))
                            .padding(horizontal = (14f * scale).dp, vertical = (10f * scale).dp)
                    ) {
                        Text(
                            "CLUSTER TUNE",
                            style = mono((10f * scale).coerceAtLeast(8f), 700, MockMuted, 0.14f),
                            maxLines = 1
                        )
                    }
                }
            }

            // The home grid itself. Tapping a cell moves the ghost
            // there; dragging the ghost moves it cell by cell.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeightDp.dp)
                    .pointerInput(cellWidthDp, rowHeightDp) {
                        detectTapGestures { offset ->
                            val col = (offset.x / cellWidthDp.dp.toPx()).toInt()
                            val row = (offset.y / rowHeightDp.dp.toPx()).toInt()
                            onGhostCellState(col, row)
                        }
                    }
            ) {
                tiles.forEach { tile ->
                    key(tile.key) {
                        val cell = cells[tile.key] ?: (tile.col to tile.row)
                        val animX by animateDpAsState((cell.first * cellWidthDp).dp, label = "tileX")
                        val animY by animateDpAsState((cell.second * rowHeightDp).dp, label = "tileY")
                        Box(
                            modifier = Modifier
                                .offset(x = animX, y = animY)
                                .width((tile.span * cellWidthDp).dp)
                                .height((tile.rows * rowHeightDp).dp)
                                .padding((4f * scale).dp)
                        ) {
                            ExistingTileCard(tile, data, scale)
                        }
                    }
                }

                // The ghost: the new widget in its dashed slot.
                var dragAccX by remember { mutableStateOf(0f) }
                var dragAccY by remember { mutableStateOf(0f) }
                Box(
                    modifier = Modifier
                        .offset(x = (ghostCol * cellWidthDp).dp, y = (ghostRow * rowHeightDp).dp)
                        .width((ghostSpan * cellWidthDp).dp)
                        .height((ghostRows * rowHeightDp).dp)
                        .pointerInput(cellWidthDp, rowHeightDp) {
                            detectDragGestures(
                                onDragStart = {
                                    dragAccX = 0f
                                    dragAccY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccX += dragAmount.x
                                    dragAccY += dragAmount.y
                                    val cellPx = cellWidthDp.dp.toPx()
                                    val rowPx = rowHeightDp.dp.toPx()
                                    val dCol = (dragAccX / cellPx).roundToInt()
                                    val dRow = (dragAccY / rowPx).roundToInt()
                                    if (dCol != 0 || dRow != 0) {
                                        onGhostCellState(ghostColState + dCol, ghostRowState + dRow)
                                        dragAccX -= dCol * cellPx
                                        dragAccY -= dRow * rowPx
                                    }
                                }
                            )
                        }
                        .padding((4f * scale).dp)
                ) {
                    val ghostAccent = pickerAccent()
                    val ghostAccentBright = pickerAccentBright()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (placementValid) ghostAccent.copy(alpha = 0.10f)
                                else MockRed.copy(alpha = 0.12f)
                            )
                            .drawWithContent {
                                drawContent()
                                val sw = 2.dp.toPx()
                                drawRoundRect(
                                    color = if (placementValid) ghostAccentBright else MockRed,
                                    topLeft = Offset(sw / 2, sw / 2),
                                    size = Size(size.width - sw, size.height - sw),
                                    cornerRadius = CornerRadius(16.dp.toPx()),
                                    style = Stroke(
                                        sw,
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                                        )
                                    )
                                )
                            }
                            .padding(6.dp)
                    ) {
                        SlotWidget(entry, step, subGame, subApp, data, sizeIndex, upNextGames)
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = 12.dp, y = (-11).dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (placementValid) ghostAccent else MockRed)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            if (placementValid) "$ghostSpan × $ghostRows · NEW"
                            else "NO ROOM HERE",
                            style = mono(10.5f, 700, Color.White, 0.08f),
                            maxLines = 1
                        )
                    }
                    // Corner-drag resize, like a placed widget's
                    // handle: drag to any grid size beyond S/M/L.
                    if (placing) {
                        var resizeAccX by remember { mutableStateOf(0f) }
                        var resizeAccY by remember { mutableStateOf(0f) }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 6.dp, y = 6.dp)
                                .size(32.dp)
                                .clip(RoundedCornerShape(topStart = 12.dp, bottomEnd = 12.dp))
                                .background(MockCard2.copy(alpha = 0.95f))
                                .border(1.dp, pickerAccentBright(), RoundedCornerShape(topStart = 12.dp, bottomEnd = 12.dp))
                                .pointerInput(cellWidthDp, rowHeightDp) {
                                    detectDragGestures(
                                        onDragStart = {
                                            resizeAccX = 0f
                                            resizeAccY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            resizeAccX += dragAmount.x
                                            resizeAccY += dragAmount.y
                                            val cellPx = cellWidthDp.dp.toPx()
                                            val rowPx = rowHeightDp.dp.toPx()
                                            val dSpan = (resizeAccX / cellPx).roundToInt()
                                            val dRows = (resizeAccY / rowPx).roundToInt()
                                            if (dSpan != 0 || dRows != 0) {
                                                onGhostResizeState(
                                                    ghostSpanState + dSpan,
                                                    ghostRowsState + dRows
                                                )
                                                resizeAccX -= dSpan * cellPx
                                                resizeAccY -= dRows * rowPx
                                            }
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = size.minDimension / 4f
                                val end = Offset(size.width - 5.dp.toPx(), size.height - 5.dp.toPx())
                                for (i in 0..2) {
                                    val offset = step * i
                                    drawLine(
                                        color = ghostAccentBright,
                                        start = Offset(end.x - offset, end.y),
                                        end = Offset(end.x, end.y - offset),
                                        strokeWidth = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (fixedHeight) {
                // The reserved zone under the last usable row,
                // at its real scaled height (drive card zone
                // when the card lives under the widgets, then
                // the dock reserve): the page ends here.
                // Anything reflow would push into this band is
                // refused instead (bounded reflow), so the band
                // is context, not a target.
                val driveBottomZoneDp = if (driveModeVisible && !metrics.driveAtTop && driveHeightDp > 0f) {
                    (16f + metrics.driveHeightDp + metrics.arrangementGapDp * 2f) * scale
                } else 0f
                val dockBandDp = (bottomReserveDp - driveBottomZoneDp).coerceAtLeast(0f)
                // Row-capacity remainder (< one row) sits between
                // the last row and the dock reserve, as on the
                // real page, so the dock band lands at the page
                // bottom instead of floating up under the grid.
                Spacer(
                    Modifier.height(
                        (pageHeightDp - widgetsTopDp - gridHeightDp - bottomReserveDp)
                            .coerceAtLeast(0f).dp
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bottomReserveDp.dp)
                ) {
                    if (driveBottomZoneDp > 0f) {
                        Box(
                            modifier = Modifier
                                .offset(y = ((metrics.arrangementGapDp * 2f + 16f) * scale).dp)
                                .then(
                                    if (continuous) Modifier.width((HOME_GRID_COLUMNS * cellWidthDp).dp)
                                    else Modifier.fillMaxWidth()
                                )
                                .height(driveHeightDp.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MockCard.copy(alpha = 0.92f))
                                .border(1.dp, MockLine, RoundedCornerShape(16.dp))
                                .padding(horizontal = (14f * scale).dp, vertical = (10f * scale).dp)
                        ) {
                            Text(
                                "CLUSTER TUNE",
                                style = mono((10f * scale).coerceAtLeast(8f), 700, MockMuted, 0.14f),
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(dockBandDp.dp)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(1.dp, pickerAccent().copy(alpha = 0.35f), RoundedCornerShape(0.dp))
                            .padding(horizontal = (10f * scale).dp, vertical = (4f * scale).dp)
                    ) {
                        Text(
                            "DOCK — PAGE ENDS HERE",
                            style = mono((9f * scale).coerceAtLeast(7f), 700, MockFaint, 0.14f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
        }
        if (layoutMode == HomeLayoutMode.PAGES) {
            // Page frame + dots, like the real Pages home, so it
            // reads as one page of several — not a scroll column.
            // The frame wraps the rendered page (real page size
            // scaled to fit the pane), not the pane itself.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(pageWidthDp.dp)
                    .height(pageHeightDp.dp)
                    .padding(8.dp)
                    .border(1.5.dp, pickerAccent().copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = ((maxHeight.value - pageHeightDp) / 2f + 14f).dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(pageCount.coerceAtLeast(1)) { index ->
                    Box(
                        modifier = Modifier
                            .size(if (index == pageIndex) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pageIndex) pickerAccent()
                                else Color.White.copy(alpha = 0.35f)
                            )
                    )
                }
            }
        }
    }
}

/** An existing home tile in the placement preview, at its real size. */
@Composable
private fun ExistingTileCard(tile: PreviewHomeTile, data: PreviewData, scale: Float) {
    val widget = tile.widget
    val radius = (12f * scale + 4f).dp
    val game = if (widget != null &&
        (widget.type == HomeWidgetType.GAME || widget.type == HomeWidgetType.HERO)
    ) {
        data.games.firstOrNull { it.id == widget.target }
    } else null
    if (game != null) {
        CoverArt(game, data.gameArtwork[game.id], Modifier.fillMaxSize(), 10f)
        return
    }
    val appPackage = tile.pinnedItem?.packageName
        ?: if (widget?.type == HomeWidgetType.APP) widget.target else null
    val label = tile.pinnedItem?.label ?: widget?.label ?: ""
    val kicker = when {
        tile.pinned -> "APP"
        widget == null -> ""
        else -> when (widget.type) {
            HomeWidgetType.CLOCK -> "CLOCK"
            HomeWidgetType.PHOTO -> "PHOTO"
            HomeWidgetType.GAME -> "GAME"
            HomeWidgetType.APP -> "APP"
            HomeWidgetType.PLAYTIME -> "PLAYTIME"
            HomeWidgetType.QUICK_SETTINGS -> "QUICK SETTINGS"
            HomeWidgetType.STAT -> widget.target.uppercase()
            HomeWidgetType.HERO -> "NOW PLAYING"
            HomeWidgetType.DEVICE_VISUAL -> "DEVICE"
            HomeWidgetType.JUMP_BACK_IN -> "JUMP BACK IN"
            HomeWidgetType.DRIVE_MODES -> "PERFORMANCE"
            HomeWidgetType.FAVORITES -> "FAVORITES"
            HomeWidgetType.ACHIEVEMENT_GAME -> "ACHIEVEMENTS"
            HomeWidgetType.ACHIEVEMENT_POINTS -> "ACHIEVEMENT POINTS"
            HomeWidgetType.STORAGE -> "STORAGE"
            HomeWidgetType.UPDATES -> "UPDATES"
            HomeWidgetType.BATTERY_FORECAST -> "BATTERY"
            HomeWidgetType.TODAY_SESSION -> "TODAY"
            HomeWidgetType.THERMALS -> "THERMALS"
            HomeWidgetType.QUICK_TOGGLES -> "QUICK TOGGLES"
            HomeWidgetType.RECENT_CAPTURES -> "CAPTURES"
            HomeWidgetType.RA_NEXT_UNLOCK -> "NEXT UNLOCK"
            HomeWidgetType.UP_NEXT -> "UP NEXT"
            HomeWidgetType.PICK_FOR_ME -> "PICK FOR ME"
            HomeWidgetType.FREE_THIS_WEEK -> "FREE THIS WEEK"
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(radius))
            .background(MockCard.copy(alpha = 0.92f))
            .border(1.dp, MockLine, RoundedCornerShape(radius))
            .padding(horizontal = (12f * scale).dp, vertical = (9f * scale).dp),
        verticalArrangement = Arrangement.Center
    ) {
        if (appPackage != null) {
            val app = data.apps.firstOrNull { it.packageName == appPackage }
            AppIconTile(
                label, app?.icon, (30f * scale + 12f).dp, packageName = appPackage
            )
            Spacer(Modifier.height((5f * scale).dp))
        } else if (kicker.isNotEmpty()) {
            Text(
                kicker,
                style = mono((10f * scale).coerceAtLeast(8f), 500, MockMuted, 0.14f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height((3f * scale).dp))
        }
        Text(
            label,
            style = sans((14f * scale).coerceAtLeast(10.5f), 700, MockText),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SlotWidget(
    entry: PickerEntry,
    step: PickerStep,
    subGame: GameEntry?,
    subApp: InstalledApp?,
    data: PreviewData,
    sizeIndex: Int,
    upNextGames: List<GameEntry> = emptyList()
) {
    val fs = if (sizeIndex == 0) 10f else 12f
    when {
        step == PickerStep.GAME && subGame != null ->
            CoverArt(subGame, data.gameArtwork[subGame.id], Modifier.fillMaxSize(), fs)
        step == PickerStep.HERO && subGame != null ->
            HeroPreview(subGame, data, fs)
        step == PickerStep.APP && subApp != null ->
            AppPreview(subApp, fs)
        step == PickerStep.ACHIEVEMENT && subGame != null ->
            AchievementGamePreview(
                subGame, fs, fillHeight = true,
                milestones = offeredPreviewTarget(
                    data, HomeWidgetType.ACHIEVEMENT_GAME, subGame.id
                )?.let { parseAchievementGameTarget(it).second } ?: false,
                playtime = data.playtime
            )
        step == PickerStep.UP_NEXT ->
            UpNextPreview(upNextGames, data, fs, fillHeight = true)
        else -> WidgetPreview(entry.id, data, fs = fs, fillHeight = true, sizeIndex = sizeIndex)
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
                    listOf(
                        pickerAccent().copy(alpha = 0.14f),
                        Color(0xF518171F)
                    )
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
                    style = mono(fs * 1.05f, 700, pickerAccentBright()),
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height((fs * 0.9f).dp))
        content()
    }
}

@Composable
private fun WidgetPreview(id: String, data: PreviewData, fs: Float, fillHeight: Boolean = false, sizeIndex: Int = 1) {
    when (id) {
        "clock" -> ClockPreview(fs, fillHeight)
        "jump" -> JumpPreview(data, fs, fillHeight)
        "favorites" -> FavoritesPreview(data, fs, fillHeight)
        "playtime" -> PlaytimePreview(data, fs, fillHeight)
        "performance" -> PerformancePreview(data, fs, fillHeight)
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
        "games" -> GamesPreview(data, fs, fillHeight, sizeIndex)
        "storage" -> StoragePreview(data, fs, fillHeight)
        "updates" -> UpdatesPreview(data, fs, fillHeight)
        "battery-forecast" -> BatteryForecastPreview(data, fs, fillHeight)
        "today" -> TodayPreview(data, fs, fillHeight)
        "thermals" -> ThermalsPreview(data, fs, fillHeight)
        "quick-toggles" -> QuickTogglesPreview(data, fs, fillHeight)
        "captures" -> CapturesPreview(fs, fillHeight)
        "quick" -> QuickPreview(fs, fillHeight)
        "ach-points" -> AchievementPointsPreview(data, fs, fillHeight, sizeIndex)
        "ra-next" -> RaNextPreview(data, fs, fillHeight)
        "up-next" -> UpNextPreview(upNextDefaults(data.games, data.playtime), data, fs, fillHeight)
        "pick-for-me" -> PickForMePreview(data, fs, fillHeight)
        "free-week" -> FreeThisWeekPreview(fs, fillHeight)
        "ach-game" -> {
            // Phase 6: preview the first game a placement
            // would actually offer (both sources placed = the
            // game no longer previews as pickable).
            val game = data.games.firstOrNull { g ->
                com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(g.system) &&
                    offeredPreviewTarget(data, HomeWidgetType.ACHIEVEMENT_GAME, g.id) != null
            } ?: data.games.firstOrNull {
                com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system)
            }
            if (game != null) AchievementGamePreview(
                game, fs, fillHeight,
                milestones = offeredPreviewTarget(
                    data, HomeWidgetType.ACHIEVEMENT_GAME, game.id
                )?.let { parseAchievementGameTarget(it).second } ?: false,
                playtime = data.playtime
            )
            else MockWidgetCard("Achievements", null, fs, fillHeight) {
                Text(
                    "No RetroAchievements games yet.",
                    style = sans(fs * 1.6f, 600, MockMuted)
                )
            }
        }
        else -> MockWidgetCard(id, null, fs, fillHeight) {}
    }
}

/**
 * Phase 6: the dual-source target a preview should show —
 * the source the page is missing, computed from the placed
 * widgets the picker was opened with.
 */
private fun offeredPreviewTarget(
    data: PreviewData,
    type: HomeWidgetType,
    gameId: String? = null
): String? = missingDualSourceTarget(
    type,
    data.placedWidgets.filter { it.type == type }.map { it.target },
    gameId
)

/**
 * Live preview of the per-game achievements widget: same
 * RetroAchievements resolve the home card uses, so the numbers
 * here are the numbers the tile will show. Phase 6: the
 * milestones placement previews this game's per-game
 * milestones instead (Milestones.forGame, as on the card).
 */
@Composable
private fun AchievementGamePreview(
    game: GameEntry,
    fs: Float,
    fillHeight: Boolean,
    milestones: Boolean = false,
    playtime: Map<String, PlaytimeEntry> = emptyMap()
) {
    if (milestones) {
        val states = remember(game.id, playtime) {
            com.overclocked.launcher.data.Milestones.forGame(
                playtime["game:${game.id}"], game.title
            ).filter { it.def.id != "backlog-breaker" }
        }
        val earned = states.count { it.unlocked }
        val next = com.overclocked.launcher.data.Milestones.nextMilestone(states)
        MockWidgetCard("Milestones", null, fs, fillHeight) {
            Text(
                game.title,
                style = sans(fs * 2f, 800, MockText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                "$earned of ${states.size} milestones · " +
                    "${com.overclocked.launcher.data.Milestones.totalPoints(states)} pts" +
                    (next?.let { " · Next: ${it.def.title}" } ?: " · All earned"),
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
            if (states.isNotEmpty()) {
                Spacer(Modifier.height((fs * 0.8f).dp))
                ProgressBar(
                    earned.toFloat() / states.size.toFloat(),
                    fs,
                    Modifier.fillMaxWidth()
                )
            }
        }
        return
    }
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var result by remember(game.id, username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.ResolveResult?>(null)
    }
    LaunchedEffect(game.id, username) {
        result = if (username == null) null
        else com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
    }
    val progress = (result as? com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok)?.progress
    MockWidgetCard("Achievements", null, fs, fillHeight) {
        Text(
            game.title,
            style = sans(fs * 2f, 800, MockText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height((fs * 0.4f).dp))
        Text(
            when {
                username == null -> "Sign in to RetroAchievements in Settings"
                progress != null -> "${progress.unlockedCount} / ${progress.achievements.size} · ${progress.earnedPoints} / ${progress.totalPoints} pts"
                result == null -> "Checking…"
                else -> "No achievement set for this ROM"
            },
            style = sans(fs * 1.5f, 600, MockMuted),
            maxLines = 2
        )
        if (progress != null && progress.achievements.isNotEmpty()) {
            Spacer(Modifier.height((fs * 0.8f).dp))
            ProgressBar(
                progress.unlockedCount.toFloat() / progress.achievements.size.toFloat(),
                fs,
                Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Live preview of the achievement-points widget: earned/total and
 * this week's points across matched sets, same aggregation as the
 * home card. Phase 6: the preview follows the offered source —
 * the Rift placement previews Rift points, and Large previews
 * both sources with the combined totals, like the card.
 */
@Composable
private fun AchievementPointsPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    sizeIndex: Int = 1
) {
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    val raRiftPoints by com.overclocked.launcher.data.RiftPoints.raPoints.collectAsState()
    LaunchedEffect(Unit) { com.overclocked.launcher.data.RiftPoints.init(context) }
    val offered = offeredPreviewTarget(data, HomeWidgetType.ACHIEVEMENT_POINTS)
    val riftOffered = offered == com.overclocked.launcher.data.POINTS_RIFT_TARGET
    val large = sizeIndex == 2
    var earned by remember(username) { mutableStateOf<Int?>(null) }
    var total by remember(username) { mutableStateOf<Int?>(null) }
    var weekPoints by remember(username) { mutableStateOf(0) }
    LaunchedEffect(username, data.games, riftOffered, large) {
        if (username == null || (riftOffered && !large)) return@LaunchedEffect
        var e = 0
        var t = 0
        var week = 0
        val weekAgo = LocalDate.now().minusDays(7)
        data.games.filter {
            com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null
        }.forEach { game ->
            val r = com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
            if (r is com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok) {
                e += r.progress.earnedPoints
                t += r.progress.totalPoints
                week += r.progress.achievements.filter { ach ->
                    ach.unlocked && ach.earnedDate?.take(10)?.let { raw ->
                        runCatching { LocalDate.parse(raw) }.getOrNull()
                            ?.let { !it.isBefore(weekAgo) } ?: false
                    } ?: false
                }.sumOf { it.points }
            }
        }
        earned = e
        total = t
        weekPoints = week
    }
    // Rift side, same math as the home card (phase 6).
    val weekStartMs = remember { com.overclocked.launcher.data.riftWeekStartMs() }
    val milestonePoints = com.overclocked.launcher.data.Milestones
        .totalPoints(data.milestoneStates)
    val riftLifetime = com.overclocked.launcher.data.Milestones.riftPointsTotal(
        data.milestoneStates, raRiftPoints
    )
    val riftWeekPoints = remember(data.milestoneStates, raRiftPoints, username, weekStartMs) {
        com.overclocked.launcher.data.Milestones.weeklyPoints(
            data.milestoneStates,
            com.overclocked.launcher.data.MilestoneTracker.earnedAtMs(context),
            weekStartMs
        ) + (username?.let { user ->
            com.overclocked.launcher.data.RiftPoints.weeklyRaRiftPoints(
                context, user, weekStartMs
            )
        } ?: 0)
    }
    MockWidgetCard(
        if (large) "Points" else if (riftOffered) "Rift points" else "Achievement points",
        null, fs, fillHeight
    ) {
        if (large) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "RETROACHIEVEMENTS",
                        style = sans(fs * 1.1f, 700, MockMuted),
                        maxLines = 1
                    )
                    Text(
                        when {
                            username == null -> "Sign in"
                            earned == null -> "Checking…"
                            else -> "+%,d".format(java.util.Locale.US, weekPoints)
                        },
                        style = sans(fs * 2f, 800, MockText),
                        maxLines = 1
                    )
                    Text(
                        if (earned != null) {
                            "this week · %,d lifetime".format(java.util.Locale.US, earned)
                        } else {
                            "this week"
                        },
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width((fs * 1.2f).dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "RIFT POINTS",
                        style = sans(fs * 1.1f, 700, MockMuted),
                        maxLines = 1
                    )
                    Text(
                        "+%,d".format(java.util.Locale.US, riftWeekPoints),
                        style = sans(fs * 2f, 800, MockText),
                        maxLines = 1
                    )
                    Text(
                        "this week · %,d lifetime".format(java.util.Locale.US, riftLifetime),
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 2
                    )
                }
            }
            Spacer(Modifier.height((fs * 0.6f).dp))
            Text(
                "Combined +%,d this week · %,d lifetime".format(
                    java.util.Locale.US,
                    weekPoints + riftWeekPoints,
                    (earned ?: 0) + riftLifetime
                ),
                style = sans(fs * 1.5f, 800, MockText),
                maxLines = 1
            )
        } else if (riftOffered) {
            Text(
                "+%,d pts this week".format(java.util.Locale.US, riftWeekPoints),
                style = sans(fs * 2f, 800, MockText),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                "%,d Rift points · %,d milestones · %,d achievements".format(
                    java.util.Locale.US, riftLifetime, milestonePoints, raRiftPoints
                ),
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
        } else {
            Text(
                when {
                    username == null -> "Sign in to RetroAchievements"
                    earned == null -> "Checking…"
                    else -> "+%,d pts this week".format(java.util.Locale.US, weekPoints)
                },
                style = sans(fs * 2f, 800, MockText),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                if (earned != null) "%,d / %,d pts across your matched sets".format(java.util.Locale.US, earned, total)
                else "Across your matched sets",
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
        }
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
            Text(":", style = sans(fs * 5.2f, 800, pickerAccentBright()), maxLines = 1)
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
                .background(Brush.horizontalGradient(listOf(pickerAccent(), pickerAccentBright())))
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
                            Brush.verticalGradient(listOf(pickerAccentBright(), pickerAccent()))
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
    val accentBright = pickerAccentBright()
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
                friendlyDeviceName(Build.MANUFACTURER, Build.MODEL, Build.DEVICE), fs, Modifier.weight(1f)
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
                path, accentBright,
                style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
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
                .background(pickerAccent()),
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

/**
 * Round 2: the All games widget — the rolling library card
 * exactly as it renders on home ("Games · N in library" over a
 * box-art row). Live covers from the real library.
 */
@Composable
private fun GamesPreview(data: PreviewData, fs: Float, fillHeight: Boolean, sizeIndex: Int = 1) {
    MockWidgetCard("Games", "${data.games.size} in library", fs, fillHeight) {
        if (data.games.isEmpty()) {
            Text(
                "Link a ROM folder and your covers roll by here.",
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
        } else if (sizeIndex >= 2) {
            // Dec 19, 2026: Large is the cover wall — four
            // tight columns (static here; the home card's
            // columns glide upward at varied speeds).
            Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.5f).dp)) {
                for (column in 0 until 4) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy((fs * 0.5f).dp)
                    ) {
                        for (row in 0 until 2) {
                            val game = data.games[(column + row * 4) % data.games.size]
                            CoverArt(
                                game, data.gameArtwork[game.id],
                                Modifier.fillMaxWidth().aspectRatio(2f / 3f), fs
                            )
                        }
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
                data.games.take(4).forEach { game ->
                    CoverArt(
                        game, data.gameArtwork[game.id],
                        Modifier.weight(1f).aspectRatio(3f / 4.1f), fs
                    )
                }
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
                            .background(if (on) pickerAccent() else Color(0xFF2C2B33)),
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
                Text("Wallpaper", style = riftTitle(21f, 700, MockText))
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
                Text("· animated", style = mono(11f, 700, pickerAccentBright()))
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
                                    if (selected) pickerAccent() else Color.White.copy(alpha = 0.18f),
                                    RoundedCornerShape(12.dp)
                                )
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .clickable { onBuiltInBackgroundSelected(bg) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Text("✓", style = riftTitle(16f, 800, Color.White))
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
                if (applied) pickerAccent() else MockLine,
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
                    .background(pickerAccent()),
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
                color = pickerAccent(),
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

/**
 * 0.5.6: live preview of the Storage widget — the same volume read
 * the home card and detail sheet use, plus the per-system game
 * counts its footer shows.
 */
@Composable
private fun StoragePreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val volumes = remember { storageVolumes(context) }
    fun usedFraction(v: VolumeStats): Float =
        if (v.total > 0) v.used.toFloat() / v.total.toFloat() else 0f
    val internal = volumes.firstOrNull { it.primary } ?: volumes.firstOrNull()
    val external = volumes.firstOrNull { it.removable }
        ?: volumes.firstOrNull { !it.primary }
    val shown = listOfNotNull(external, internal)
    val worst = shown.maxByOrNull { usedFraction(it) }
    val worstFull = worst != null && usedFraction(worst) >= 0.85f
    MockWidgetCard(
        "Storage",
        if (worstFull && worst != null) {
            "${if (worst === external) "SD" else "Internal"} ${(usedFraction(worst) * 100).roundToInt()}% full"
        } else {
            "${formatGb(shown.sumOf { it.free })} free"
        },
        fs, fillHeight
    ) {
        if (external != null) {
            PreviewVolumeRow(
                if (external.removable) "SD card" else external.label,
                external,
                if (usedFraction(external) >= 0.85f) MockYellow else MockGreen,
                fs
            )
            Spacer(Modifier.height((fs * 0.7f).dp))
        }
        if (internal != null) {
            PreviewVolumeRow(
                "Internal",
                internal,
                if (usedFraction(internal) >= 0.85f) MockYellow else Color(0xFF6BA8E8),
                fs
            )
        }
        if (external == null) {
            Spacer(Modifier.height((fs * 0.5f).dp))
            Text("No SD card", style = sans(fs * 1.35f, 500, MockMuted), maxLines = 1)
        }
        Spacer(Modifier.height((fs * 0.8f).dp))
        val topSystems = data.games.groupingBy { it.system.label }.eachCount()
            .entries.sortedByDescending { it.value }.take(2)
        Text(
            if (topSystems.isEmpty()) "No games yet — link a ROM folder"
            else "Most games: " + topSystems.joinToString(" · ") { "${it.key} · ${it.value}" },
            style = sans(fs * 1.35f, 500, MockMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PreviewVolumeRow(label: String, volume: VolumeStats, barColor: Color, fs: Float) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = sans(fs * 1.45f, 700, MockText),
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${formatGb(volume.free)} free",
            style = mono(fs * 1.25f, 500, MockMuted),
            maxLines = 1
        )
    }
    Spacer(Modifier.height((fs * 0.35f).dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height((fs * 0.7f).dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(
                    if (volume.total > 0) {
                        (volume.used.toFloat() / volume.total.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                )
                .clip(RoundedCornerShape(999.dp))
                .background(barColor)
        )
    }
}

/**
 * 0.5.6: live preview of the Updates widget — the same Rift state
 * the home card shows, plus emulator updates from the Downloads
 * hub's cached tags vs installed versions.
 */
@Composable
private fun UpdatesPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val state = data.updateState
    val emuStates by com.overclocked.launcher.data.DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    val emuUpdates by produceState(
        initialValue = emptyList<EmulatorUpdate>(), emuStates
    ) {
        value = withContext(Dispatchers.IO) { emulatorUpdates(context, emuStates) }
    }
    val count = (if (state.available) 1 else 0) + emuUpdates.size
    MockWidgetCard("Updates", "$count", fs, fillHeight) {
        PreviewUpdateRow(
            "Rift",
            when {
                state.available -> {
                    val tag = state.latestTag?.let {
                        com.overclocked.launcher.data.AppUpdate.displayTag(it)
                    }
                    "${tag ?: "New build"} — ready"
                }
                state.lastCheckedAt > 0 ->
                    "Up to date · checked ${checkedAgoLabel(state.lastCheckedAt)}"
                else -> "Not checked yet — tap to check"
            },
            if (state.available) MockGreen else MockMuted,
            fs
        )
        if (emuUpdates.isNotEmpty()) {
            emuUpdates.take(2).forEach { update ->
                Spacer(Modifier.height((fs * 0.5f).dp))
                PreviewUpdateRow(
                    update.name,
                    "${com.overclocked.launcher.data.AppUpdate.displayTag(update.tag)} available",
                    MockGreen,
                    fs
                )
            }
            if (emuUpdates.size > 2) {
                Spacer(Modifier.height((fs * 0.5f).dp))
                Text(
                    "+${emuUpdates.size - 2} more in Downloads",
                    style = sans(fs * 1.35f, 500, MockMuted),
                    maxLines = 1
                )
            }
        } else {
            Spacer(Modifier.height((fs * 0.5f).dp))
            PreviewUpdateRow(
                "Emulators",
                if (emuStates.isEmpty()) "Open Downloads to check versions" else "Up to date",
                MockMuted,
                fs
            )
        }
    }
}

@Composable
private fun PreviewUpdateRow(name: String, status: String, statusColor: Color, fs: Float) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = sans(fs * 1.5f, 800, MockText), maxLines = 1)
        Spacer(Modifier.width((fs * 0.7f).dp))
        Text(
            status,
            style = sans(fs * 1.4f, 600, statusColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 0.5.6: live preview of the Battery forecast widget — the
 * picker's live CcStats (level + watts) and the same drain-rate
 * estimate the home card computes from the recorded samples.
 */
@Composable
private fun BatteryForecastPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val level = data.stats.batteryPct.takeIf { it in 1..100 } ?: batteryPercent(context)
    val charging = isBatteryCharging(context)
    val drainRate = if (!charging) batteryDrainRatePerHour(data.batterySamples) else null
    val minutesLeft = drainRate?.let { (level / it * 60).roundToInt() }
    val chargeRate = batteryChargeRatePerHour(data.batterySamples)
    // Round 2: the tile itself is the battery — the fill drains
    // with the charge (green above 20 %, red at 20 % and below),
    // mirroring the home card. Live level, like the home card.
    val fillColor = if (level <= 20) MockRed else MockGreen
    val fraction = (level / 100f).coerceIn(0f, 1f)
    Box(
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
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(fraction)
                .background(
                    Brush.verticalGradient(
                        listOf(fillColor.copy(alpha = 0.42f), fillColor.copy(alpha = 0.72f))
                    )
                )
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(fillColor.copy(alpha = 0.9f))
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = (fs * 1.8f).dp, vertical = (fs * 1.6f).dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "BATTERY",
                    style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (charging) {
                    Text(
                        "Charging",
                        style = mono(fs * 1.05f, 700, pickerAccentBright()),
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height((fs * 0.9f).dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$level%", style = mono(fs * 3.4f, 700, MockText), maxLines = 1)
                if (charging) {
                    Spacer(Modifier.width((fs * 0.6f).dp))
                    androidx.compose.material3.Icon(
                        com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                        contentDescription = null,
                        tint = MockGreen,
                        modifier = Modifier.size((fs * 2f).dp)
                    )
                }
                Spacer(Modifier.width((fs * 1f).dp))
                Text(
                    when {
                        charging && chargeRate != null && level < 100 ->
                            "≈${formatPlaytime(((100 - level) / chargeRate * 60).roundToInt())} to full"
                        charging -> "Charging…"
                        minutesLeft != null -> "≈${formatPlaytime(minutesLeft)} at this draw"
                        else -> "Learning your drain…"
                    },
                    style = sans(fs * 1.5f, 700, MockText.copy(alpha = 0.9f)),
                    maxLines = 2
                )
            }
            Spacer(Modifier.height((fs * 0.7f).dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val wattsText = data.stats.batteryWatts?.let {
                    if (charging) "Charging at %.1fW".format(it) else "Drawing %.1fW".format(it)
                }
                if (wattsText != null) {
                    Text(wattsText, style = mono(fs * 1.25f, 500, MockText.copy(alpha = 0.78f)), maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                if (!charging) {
                    Text(
                        if (chargeRate != null && level < 100) "full-by estimate ready"
                        else "Plug in to see full-by estimate",
                        style = sans(fs * 1.35f, 500, MockText.copy(alpha = 0.78f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 0.5.6: live preview of the Today widget — today's minutes from
 * the per-day playtime bucket against the default 2h 30m goal
 * (the goal is cycled with Y once the widget is on home).
 */
@Composable
private fun TodayPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val today = System.currentTimeMillis() / 86_400_000L
    val goal = 150
    val minutes = data.playtime.values.filter { it.dayEpochDay == today }
        .sumOf { it.dayMinutes }
    val gamesToday = data.playtime.values.count {
        today in it.playedDays || it.dayEpochDay == today
    }
    val longestToday = data.playtime.values.filter { it.dayEpochDay == today }
        .maxOfOrNull { it.dayLongestMinutes } ?: 0
    val fraction = minutes.toFloat() / goal.toFloat()
    // Hoisted: the ring's Canvas draw lambda is not a
    // composable context, so the accent read happens here.
    val accentBright = pickerAccentBright()
    MockWidgetCard("Today", if (fraction >= 1f) "Goal reached" else null, fs, fillHeight) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size((fs * 7.5f).dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = size.minDimension * 0.13f
                    drawCircle(
                        Color(0xFF33313F),
                        radius = size.minDimension / 2 - sw / 2,
                        style = Stroke(sw)
                    )
                    drawArc(
                        color = accentBright,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(sw / 2, sw / 2),
                        size = Size(size.width - sw, size.height - sw),
                        style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
                Text(
                    "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
                    style = mono(fs * 1.3f, 700, MockText),
                    maxLines = 1
                )
            }
            Spacer(Modifier.width((fs * 1.4f).dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    formatPlaytime(minutes),
                    style = mono(fs * 2.8f, 700, MockText),
                    maxLines = 1
                )
                Spacer(Modifier.height((fs * 0.3f).dp))
                Text(
                    buildString {
                        append("of ${formatPlaytime(goal)} goal")
                        if (gamesToday > 0) {
                            append(" · $gamesToday ${if (gamesToday == 1) "game" else "games"}")
                        }
                        if (longestToday > 0) {
                            append(" · longest ${formatPlaytime(longestToday)}")
                        }
                    },
                    style = sans(fs * 1.35f, 500, MockMuted),
                    maxLines = 2
                )
                if (minutes == 0 && gamesToday == 0) {
                    Text(
                        "No sessions yet today",
                        style = sans(fs * 1.35f, 500, MockMuted),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 0.5.6: live preview of the Thermals widget — the picker's live
 * CcStats (the same LiveStats sample the Performance preview
 * reads), the battery temperature, and the same worst-of-two
 * throttling status the home card resolves.
 */
@Composable
private fun ThermalsPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val stats = data.stats
    val batteryTemp = readBatteryTempC(context)
    val thermalStatus = runCatching {
        (context.getSystemService(android.content.Context.POWER_SERVICE)
            as android.os.PowerManager).currentThermalStatus
    }.getOrDefault(0)
    val level = thermalLevel(thermalStatus, stats.cpuTemp)
    val (statusLabel, statusColor) = when (level) {
        ThermalLevel.OK -> "No throttling" to MockGreen
        ThermalLevel.WARM -> "Warm" to MockYellow
        ThermalLevel.THROTTLING -> "Throttling" to MockRed
    }
    val peak = ThermalsTracker.peakCpuTemp
    MockWidgetCard("Thermals", null, fs, fillHeight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size((fs * 0.65f).dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(Modifier.width((fs * 0.5f).dp))
            Text(statusLabel, style = mono(fs * 1.25f, 600, statusColor), maxLines = 1)
        }
        Spacer(Modifier.height((fs * 0.9f).dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            PreviewThermalStat("CPU", stats.cpuTemp, fs, Modifier.weight(1f))
            PreviewThermalStat("GPU", stats.gpuTemp, fs, Modifier.weight(1f))
            PreviewThermalStat("BATTERY", batteryTemp, fs, Modifier.weight(1f))
        }
        Spacer(Modifier.height((fs * 0.9f).dp))
        // Phase 5 (Dec 19, 2026): the peak reads on the same
        // scale as the card — fill = temp/100 (100 °C max, no
        // lower cap), colored by the 50/70 bands.
        val peakColor = when {
            peak == null -> MockMuted
            peak > 70 -> MockRed
            peak >= 50 -> MockYellow
            else -> Color(0xFF6BA8E8)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Peak this session",
                style = sans(fs * 1.35f, 600, MockMuted),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                peak?.let { "$it°C" } ?: "—",
                style = mono(fs * 1.4f, 700, peakColor),
                maxLines = 1
            )
        }
        Spacer(Modifier.height((fs * 0.4f).dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height((fs * 0.7f).dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(thermalTempFraction(peak) ?: 0f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(peakColor)
            )
        }
    }
}

@Composable
private fun PreviewThermalStat(label: String, temp: Int?, fs: Float, modifier: Modifier) {
    // Phase 4 temp colors, matching the home card:
    // blue under 50 °C, yellow 50–70, red over 70.
    val color = when {
        temp == null -> MockMuted
        temp > 70 -> MockRed
        temp >= 50 -> MockYellow
        else -> Color(0xFF6BA8E8)
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            temp?.let { "$it°C" } ?: "—",
            style = mono(fs * 2.6f, 700, color),
            maxLines = 1
        )
        Text(
            label,
            style = mono(fs * 1.05f, 600, MockFaint, 0.14f),
            maxLines = 1
        )
    }
}

/**
 * 0.5.6: live preview of the Quick toggles widget — the real
 * ClusterTune mode, fan mode, radio states and brightness the
 * home card will show. The chips here are render-only; the home
 * card's chips toggle in place.
 */
@Composable
private fun QuickTogglesPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val currentMode = data.driveModeUi?.currentMode
    val fan = OdinControl.readInt(context, OdinControl.Key.FAN_MODE)
    val brightness = readBrightnessPct(context)
    MockWidgetCard("Quick toggles", null, fs, fillHeight) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp)
        ) {
            ClusterTune.DriveMode.entries.forEach { mode ->
                PreviewChip(mode.label, mode == currentMode, fs, Modifier.weight(1f))
            }
            PreviewChip(
                if (fan == null) "Fan · n/a" else "Fan · ${fanLabel(fan)}",
                fan != null && fan != 0, fs, Modifier.weight(1.2f)
            )
        }
        Spacer(Modifier.height((fs * 0.7f).dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp)
        ) {
            PreviewChip("Wi-Fi", wifiEnabled(context), fs, Modifier.weight(1f))
            PreviewChip("Bluetooth", bluetoothEnabled(context), fs, Modifier.weight(1f))
            PreviewChip("Airplane", airplaneEnabled(context), fs, Modifier.weight(1f))
            PreviewChip(
                brightness?.let { "$it%" } ?: "—", false, fs, Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PreviewChip(label: String, on: Boolean, fs: Float, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) pickerAccent() else Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (on) pickerAccent() else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(999.dp)
            )
            .padding(horizontal = (fs * 0.8f).dp, vertical = (fs * 0.7f).dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = sans(fs * 1.25f, 800, if (on) Color.White else MockText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 0.5.6: preview of the Recent captures widget. With photo access
 * granted it shows the real latest thumbnails; without it, it
 * shows placeholder gradient tiles and says the captures will
 * land there once access is allowed on the widget.
 */
@Composable
private fun CapturesPreview(fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    val granted = Permissions.hasMediaAccess(context)
    val captures by produceState(
        initialValue = emptyList<RecentCaptures.Capture>(), granted
    ) {
        value = if (granted) {
            withContext(Dispatchers.IO) { RecentCaptures.latest(context, 4) }
        } else {
            emptyList()
        }
    }
    val weekCount by produceState(initialValue = 0, granted) {
        value = if (granted) {
            withContext(Dispatchers.IO) { RecentCaptures.countThisWeek(context) }
        } else {
            0
        }
    }
    val thumbs by produceState(
        initialValue = emptyMap<String, ImageBitmap>(), captures
    ) {
        value = withContext(Dispatchers.IO) {
            captures.mapNotNull { capture ->
                runCatching {
                    context.contentResolver.loadThumbnail(
                        capture.uri, android.util.Size(320, 200), null
                    ).asImageBitmap()
                }.getOrNull()?.let { capture.uri.toString() to it }
            }.toMap()
        }
    }
    MockWidgetCard(
        "Recent captures",
        if (granted) "This week: $weekCount" else null,
        fs, fillHeight
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.8f).dp)
        ) {
            if (granted && captures.isNotEmpty()) {
                captures.forEach { capture ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape((fs * 0.8f).dp))
                            .background(MockCard2)
                    ) {
                        thumbs[capture.uri.toString()]?.let { thumb ->
                            Image(
                                bitmap = thumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (capture.isVideo) {
                            val duration = RecentCaptures.durationLabel(capture.durationMs)
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding((fs * 0.4f).dp)
                                    .clip(RoundedCornerShape((fs * 0.4f).dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = (fs * 0.4f).dp, vertical = 1.dp)
                            ) {
                                Text(
                                    if (duration.isEmpty()) "▶" else "▶ $duration",
                                    style = mono(fs * 1f, 700, Color.White),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                repeat(4 - captures.size) {
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape((fs * 0.8f).dp))
                            .background(MockCard2.copy(alpha = 0.5f))
                    )
                }
            } else {
                CoverGradients.take(4).forEach { gradient ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape((fs * 0.8f).dp))
                            .background(Brush.linearGradient(gradient))
                    )
                }
            }
        }
        Spacer(Modifier.height((fs * 0.8f).dp))
        Text(
            when {
                !granted ->
                    "Your screenshots and clips will show here — tap the widget to allow photo access"
                captures.isEmpty() -> "No captures yet — screenshots and clips land here."
                else ->
                    "Last shot ${RecentCaptures.captureAgoLabel(captures.first().dateAddedMs)}" +
                        " · tap a shot to open"
            },
            style = sans(fs * 1.35f, 500, MockMuted),
            maxLines = 2
        )
    }
}

/**
 * Live preview of the next-unlock widget: the same matched-set
 * resolve and closest-unlock heuristic the home card uses, so
 * the preview names the real next unlock. Signed out (or no
 * matched sets) shows the same honest states as the card.
 * Phase 6: when the milestones source is the offered
 * placement, the preview shows the next milestones from the
 * shared evaluation instead.
 */
@Composable
private fun RaNextPreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val milestonesOffered = offeredPreviewTarget(data, HomeWidgetType.RA_NEXT_UNLOCK) ==
        com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
    if (milestonesOffered) {
        val next = com.overclocked.launcher.data.Milestones
            .nextMilestones(data.milestoneStates, 2)
        val earned = data.milestoneStates.count { it.unlocked }
        MockWidgetCard(
            "Milestones",
            "%,d pts".format(
                java.util.Locale.US,
                com.overclocked.launcher.data.Milestones.totalPoints(data.milestoneStates)
            ),
            fs, fillHeight
        ) {
            when {
                data.milestoneStates.isEmpty() -> Text(
                    "Milestones start with your first session.",
                    style = sans(fs * 1.6f, 600, MockMuted)
                )
                next.isEmpty() -> Text(
                    "Every milestone earned. Rift legend.",
                    style = sans(fs * 1.6f, 600, MockMuted)
                )
                else -> {
                    next.forEachIndexed { index, state ->
                        if (index > 0) Spacer(Modifier.height((fs * 0.6f).dp))
                        Text(
                            "${state.def.title} · ${state.def.points} pts",
                            style = sans(fs * 1.9f, 800, MockText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            state.progressText,
                            style = sans(fs * 1.4f, 500, MockMuted),
                            maxLines = 1
                        )
                        Spacer(Modifier.height((fs * 0.5f).dp))
                        ProgressBar(state.progressFraction, fs, Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height((fs * 0.6f).dp))
                    Text(
                        "$earned of ${data.milestoneStates.size} milestones earned",
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 1
                    )
                }
            }
        }
        return
    }
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var next by remember(username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.RaNextUnlock?>(null)
    }
    var resolved by remember(username) { mutableStateOf(false) }
    var totalPoints by remember(username) { mutableStateOf<Int?>(null) }
    LaunchedEffect(username, data.games) {
        if (username == null) return@LaunchedEffect
        totalPoints = com.overclocked.launcher.data.RetroAchievements
            .userSummary(context)?.totalPoints
        val matched = com.overclocked.launcher.data.RetroAchievements
            .matchedProgress(context, data.games)
        next = com.overclocked.launcher.data.RetroAchievements.closestUnlock(matched) { id ->
            data.playtime["game:$id"]?.lastPlayedEpochMs ?: 0L
        }
        resolved = true
    }
    MockWidgetCard(
        "RetroAchievements",
        totalPoints?.let { "%,d pts".format(java.util.Locale.US, it) },
        fs, fillHeight
    ) {
        when {
            username == null -> Text(
                "Sign in to RetroAchievements in Settings",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
            !resolved -> Text(
                "Checking your sets…",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
            next == null -> Text(
                "No matched sets with an unlock left to chase.",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
            else -> {
                val unlock = next!!
                Text(
                    "Closest unlock: \"${unlock.achievement.title}\"",
                    style = sans(fs * 1.9f, 800, MockText),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height((fs * 0.4f).dp))
                Text(
                    "${unlock.game.title} · ${unlock.progress.unlockedCount} of ${unlock.progress.achievements.size} in set · ${unlock.achievement.points} pts",
                    style = sans(fs * 1.4f, 500, MockMuted),
                    maxLines = 2
                )
                Spacer(Modifier.height((fs * 0.8f).dp))
                ProgressBar(
                    if (unlock.progress.achievements.isNotEmpty()) {
                        unlock.progress.unlockedCount.toFloat() /
                            unlock.progress.achievements.size.toFloat()
                    } else {
                        0f
                    },
                    fs,
                    Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Preview of the up next queue: the games that would be pinned
 * (the picker's current selection, or the defaults on the main
 * list), with the same playtime sub-lines the home card shows.
 */
@Composable
private fun UpNextPreview(
    queue: List<GameEntry>,
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean
) {
    MockWidgetCard("Up next", "${queue.size} pinned", fs, fillHeight) {
        if (queue.isEmpty()) {
            Text(
                "Pin up to $UP_NEXT_MAX_GAMES games for your backlog queue.",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
        } else {
            queue.take(3).forEachIndexed { index, game ->
                if (index > 0) Spacer(Modifier.height((fs * 0.7f).dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(
                        game, data.gameArtwork[game.id],
                        Modifier.width((fs * 4.2f).dp).aspectRatio(1f), fs, square = true
                    )
                    Spacer(Modifier.width((fs * 1.2f).dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            game.title,
                            style = sans(fs * 1.7f, 800, MockText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            upNextSub(game, data.playtime["game:${game.id}"]),
                            style = sans(fs * 1.3f, 500, MockMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Preview of Pick for me: a real weighted draw from the library
 * (drawn once per picker open, so the preview is stable while
 * browsing), with the same chips the home card shows.
 */
@Composable
private fun PickForMePreview(data: PreviewData, fs: Float, fillHeight: Boolean) {
    val pick = remember(data.games, data.playtime) {
        pickForMeGame(
            data.games, data.playtime, unplayedOnly = false,
            excludeId = null, random = kotlin.random.Random.Default
        )
    }
    val context = LocalContext.current
    val heroBitmap = rememberArtworkBitmap(
        context,
        pick?.let { data.gameHeroArtwork[it.id] ?: data.gameArtwork[it.id] },
        maxDim = 512
    )
    MockWidgetCard("Pick for me", null, fs, fillHeight) {
        if (pick == null) {
            Text(
                "No games yet — link a ROM folder to get a pick.",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
        } else {
            // Round 2: the pick takes over the tile — hero art
            // fills it, the title rides in front, dice badge
            // marks it as the random pick (the home card shows
            // the game's logo there when it has one).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((fs * 11f).dp)
                    .clip(RoundedCornerShape((fs * 1.2f).dp))
                    .background(
                        Brush.linearGradient(
                            CoverGradients[(pick.title.hashCode() and 0x7fffffff) % CoverGradients.size]
                        )
                    )
            ) {
                if (heroBitmap != null) {
                    Image(
                        bitmap = heroBitmap,
                        contentDescription = pick.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.55f))
                        )
                    )
                )
                Text(
                    pick.title,
                    style = sans(fs * 2f, 800, Color.White),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding((fs * 1.2f).dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding((fs * 0.8f).dp)
                        .size((fs * 3f).dp)
                        .clip(CircleShape)
                        .background(pickerAccent()),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        com.overclocked.launcher.controlcenter.CcIcons.Dice,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size((fs * 1.8f).dp)
                    )
                }
            }
            Spacer(Modifier.height((fs * 0.9f).dp))
            Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pickerAccent())
                        .padding(horizontal = (fs * 1.4f).dp, vertical = (fs * 0.6f).dp)
                ) {
                    Text("▶ Play this", style = sans(fs * 1.4f, 800, Color.White), maxLines = 1)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MockCard2)
                        .padding(horizontal = (fs * 1.4f).dp, vertical = (fs * 0.6f).dp)
                ) {
                    Text("↻ Reroll", style = sans(fs * 1.4f, 800, MockText), maxLines = 1)
                }
            }
        }
    }
}

/**
 * Preview of Free this week: the cached FreeGG picks when there
 * are any (one fetch is allowed to fill an empty cache, like
 * the home card's first load), otherwise clearly labeled sample
 * rows so the shape is still honest about being a sample.
 */
@Composable
private fun FreeThisWeekPreview(fs: Float, fillHeight: Boolean) {
    val context = LocalContext.current
    var picks by remember {
        mutableStateOf<List<com.overclocked.launcher.data.FreeThisWeek.FreePick>?>(null)
    }
    LaunchedEffect(Unit) {
        val cache = com.overclocked.launcher.data.FreeThisWeek.cached(context)
        picks = if (cache != null && cache.picks.isNotEmpty()) {
            cache.picks
        } else {
            com.overclocked.launcher.data.FreeThisWeek.load(context).picks
                .takeIf { it.isNotEmpty() }
        }
    }
    val sample = picks == null
    val shown = picks ?: listOf(
        com.overclocked.launcher.data.FreeThisWeek.FreePick(
            "Sample game one", "Epic Games Store", "9.99"
        ),
        com.overclocked.launcher.data.FreeThisWeek.FreePick(
            "Sample game two", "Steam", "14.99"
        ),
        com.overclocked.launcher.data.FreeThisWeek.FreePick(
            "Sample game three", "GOG", "4.99"
        )
    )
    MockWidgetCard(
        "Free this week",
        if (sample) "Sample" else com.overclocked.launcher.data.FreeThisWeek.endsLabel(shown),
        fs, fillHeight
    ) {
        shown.take(3).forEachIndexed { index, pick ->
            if (index > 0) Spacer(Modifier.height((fs * 0.7f).dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val gradient = CoverGradients[
                    (pick.title.hashCode() and 0x7fffffff) % CoverGradients.size
                ]
                Box(
                    Modifier
                        .size((fs * 4.2f).dp)
                        .clip(RoundedCornerShape((fs * 0.9f).dp))
                        .background(Brush.linearGradient(gradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        pick.title.take(1).uppercase(),
                        style = sans(fs * 1.9f, 800, Color.White),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width((fs * 1.2f).dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        pick.title,
                        style = sans(fs * 1.7f, 800, MockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            append(pick.store.ifBlank { "FreeGG" })
                            pick.price?.let {
                                append(" · normally $")
                                append(it)
                            }
                        },
                        style = sans(fs * 1.3f, 500, MockMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MockGreen)
                        .padding(horizontal = (fs * 0.9f).dp, vertical = (fs * 0.3f).dp)
                ) {
                    Text("FREE", style = mono(fs * 1.1f, 800, Color(0xFF08130D)), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height((fs * 0.8f).dp))
        Text(
            "Picks from FreeGG (freegg.gg) · Overclocked Weekly",
            style = sans(fs * 1.25f, 500, MockFaint),
            maxLines = 1
        )
    }
}
