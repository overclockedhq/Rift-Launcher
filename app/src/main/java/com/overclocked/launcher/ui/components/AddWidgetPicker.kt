package com.overclocked.launcher.ui.components

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.res.painterResource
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
import com.overclocked.launcher.data.squarePresetSize
import com.overclocked.launcher.data.statPresetSize
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.data.widePresetSize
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
import com.overclocked.launcher.data.achievementGameFace
import com.overclocked.launcher.data.resolvedFace
import com.overclocked.launcher.data.missingDualSourceTarget
import com.overclocked.launcher.data.nextUnlockMilestones
import com.overclocked.launcher.data.pointsRiftSource
import com.overclocked.launcher.data.parseAchievementGameTarget
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.readableOn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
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

/**
 * Fix round (Dec 19, 2026, Notes 5/26): preview motion runs
 * on one shared phase so moving widgets (cover rows, queues,
 * bubbles, rerolls) animate in the picker and in the
 * placement ghost exactly as placed — and freeze to a static
 * frame when reduce-effects is on.
 */
@Composable
private fun rememberPreviewPhase(periodMs: Int = 6000): Float {
    val reduceEffects = LocalReduceEffects.current
    val transition = rememberInfiniteTransition(label = "preview-motion")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "preview-phase"
    )
    return if (reduceEffects) 0f else phase
}

/** Ghost/existing-tile type size, proportional to the miniature's scale. */
private fun previewFsForScale(scale: Float): Float =
    (12.4f * scale).coerceIn(5f, 12.4f)

/** S/M/L index a footprint reads as, for previews keyed by size class. */
private fun previewSizeIndex(span: Int, rows: Int): Int = when {
    rows >= 5 || (span >= 6 && rows >= 4) -> 2
    span <= 2 || (span <= 4 && rows <= 2) -> 0
    else -> 1
}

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
 * the Models presets map each pre-0.5.9 physical footprint
 * through the migration's edge scaling at the real cell size,
 * so a new placement matches a migrated tile exactly. */
private fun wideSize(index: Int, cellDp: Float): TileSize = widePresetSize(index, cellDp)

private fun squareSize(index: Int): TileSize = squarePresetSize(index)

private fun statSize(index: Int, cellDp: Float): TileSize = statPresetSize(index, cellDp)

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
    val placedWidgets: List<HomeWidget> = emptyList(),
    // Fix round (Note 26): the Cluster Tune card's compact
    // toggle, so its preview shows the form the card has.
    val driveModeCompact: Boolean = true,
    // Widget conformance: scraped icons so the GAME pin
    // preview's icon face matches the placed tile.
    val gameIconArtwork: Map<String, String> = emptyMap()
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
    driveModeCompact: Boolean = true,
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
    onAddStorageStat: (TileSize, HomePlacement) -> Unit = { _, _ -> },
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
    if (com.overclocked.launcher.ui.theme.isGlassTheme()) {
        WidgetPickerRedesign(
            games = games,
            apps = apps,
            widgets = widgets,
            jumpBackInGame = jumpBackInGame,
            gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork,
            homeBackground = homeBackground,
            controllerType = controllerType,
            onBuiltInBackgroundSelected = onBuiltInBackgroundSelected,
            onStockBackgroundSelected = onStockBackgroundSelected,
            onAddClock = onAddClock,
            onPickPhoto = onPickPhoto,
            onAddGame = onAddGame,
            onAddHero = onAddHero,
            onAddJumpBackIn = onAddJumpBackIn,
            onAddFavorites = onAddFavorites,
            onAddApp = onAddApp,
            onAddPlaytime = onAddPlaytime,
            onAddGames = onAddGames,
            onAddStorageStat = onAddStorageStat,
            onAddDriveModes = onAddDriveModes,
            onAddAchievementPoints = onAddAchievementPoints,
            onAddAchievementGame = onAddAchievementGame,
            onAddStorage = onAddStorage,
            onAddUpdates = onAddUpdates,
            onAddBatteryForecast = onAddBatteryForecast,
            onAddTodaySession = onAddTodaySession,
            onAddThermals = onAddThermals,
            onAddQuickToggles = onAddQuickToggles,
            onAddRecentCaptures = onAddRecentCaptures,
            onAddRaNextUnlock = onAddRaNextUnlock,
            onAddUpNext = onAddUpNext,
            onAddPickForMe = onAddPickForMe,
            onAddFreeThisWeek = onAddFreeThisWeek,
            onDismiss = onDismiss,
        )
        return
    }
    val context = LocalContext.current
    // The real square-cell size: presets and previews derive
    // from it so picker footprints match migrated tiles.
    // Bug 12 (Dec 20, 2026): the fallback cell must be
    // the placed grid's cell — in fixed-height modes that
    // is the both-constraints cell, not the width-only
    // one, or preset footprints and previews drift from
    // the placed result (Note 26).
    val pickerCellDp = homeGridMetrics?.cellWidthDp
        ?: com.overclocked.launcher.data.homeGridMetrics(
            viewportWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat(),
            viewportHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.toFloat(),
            statsStripVisible = statsStripVisible,
            hiddenStats = hiddenStats,
            statOrder = statOrder,
            driveModeVisible = driveModeVisible,
            bottomClearanceDp = 94f,
            fixedHeight = layoutMode != HomeLayoutMode.SCROLL_DOWN
        ).cellWidthDp
    var step by remember { mutableStateOf(PickerStep.MAIN) }
    var wallpaperOpen by remember { mutableStateOf(false) }
    var focusZone by remember { mutableStateOf(FocusZone.LIST) }

    // Continuous canvas passes every page's widgets; one-max
    // dedup is per page, so entry availability reads the page
    // the picker opened on.
    val dedupWidgets = if (layoutMode == HomeLayoutMode.SCROLL_RIGHT) {
        widgets.filter { it.page == pageIndex }
    } else widgets
    val entries = remember(widgets, games, apps, statsStripVisible, hiddenStats, statOrder, driveModeVisible, pickerCellDp) {
        listOf(
            PickerEntry(
                "clock", "Clock", "Time and date, big enough to read across the room.",
                // Bug 7 audit (Dec 20, 2026): Clock is a
                // shrink-wrap widget — S is time only,
                // M adds day/date, L adds seconds +
                // chips. The migrated wide presets started
                // it at 4x3 / 8x3 / 8x5 cells of mostly
                // air; these footprints hug the content.
                { idx ->
                    when (idx) {
                        0 -> com.overclocked.launcher.data.tileSizeForCells(4, 1)
                        2 -> com.overclocked.launcher.data.tileSizeForCells(8, 3)
                        else -> com.overclocked.launcher.data.tileSizeForCells(6, 2)
                    }
                },
                enabled = dedupWidgets.none { it.type == HomeWidgetType.CLOCK },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "jump", "Jump Back In", "Your last game, one press from resuming where you left off.",
                { idx -> wideSize(idx, pickerCellDp) },
                enabled = dedupWidgets.none { it.type == HomeWidgetType.JUMP_BACK_IN },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "favorites", "Favorites", "Your favorite games and apps on one shelf.",
                { idx -> wideSize(idx, pickerCellDp) }, defaultSizeIndex = 2,
                enabled = dedupWidgets.none { it.type == HomeWidgetType.FAVORITES },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "playtime", "Most Played", "Your most-played games and apps, ranked — with this week at a glance.",
                { idx -> wideSize(idx, pickerCellDp) },
                enabled = dedupWidgets.none { it.type == HomeWidgetType.PLAYTIME },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "cluster-tune", "Cluster Tune", "Performance profiles for the cluster — switch modes without opening settings.",
                // Bug 7 (Dec 20, 2026): shrink-wrap
                // footprints from Chris's target shots —
                // Medium auto-selects ~5 cols x 2 rows
                // (header + pills + "Applied in
                // ClusterTune."), Small ~5 x 1 slim pills
                // with no footer. The migrated wide
                // presets opened at ~8x3 with dead space.
                { idx ->
                    if (idx == 0) {
                        com.overclocked.launcher.data.tileSizeForCells(5, 1)
                    } else {
                        com.overclocked.launcher.data.tileSizeForCells(5, 2)
                    }
                },
                enabled = !driveModeVisible && dedupWidgets.none { it.type == HomeWidgetType.DRIVE_MODES },
                disabledText = "Already on home",
                sizeCount = 2
            ),
            PickerEntry(
                "hero", "Hero", "Now Playing hero card for a game — big art, one press to play.",
                { idx -> wideSize(idx, pickerCellDp) },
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
                { idx -> wideSize(idx, pickerCellDp) }
            ),
            // Round 2: the bundled Stats strip entry is retired
            // (storage and battery have dedicated widgets). The
            // rolling Games card stands alone as "All games"; its
            // dedup checks only for a flow STAT games widget on
            // this page — the top stats strip showing the count
            // must not block re-adding the rolling card.
            PickerEntry(
                "games", "All games", "Your library rolling by — covers, heroes and the count. Large becomes a scrolling cover wall.",
                { idx -> statSize(idx, pickerCellDp) },
                enabled = dedupWidgets.none {
                    it.type == HomeWidgetType.STAT && it.target == "games"
                },
                disabledText = "Already on home"
            ),
            PickerEntry(
                "storage-stat", "Storage stat", "Free space at a glance, with the same warning before it fills.",
                { idx -> statSize(idx, pickerCellDp) },
                enabled = dedupWidgets.none {
                    it.type == HomeWidgetType.STAT && it.target == "storage"
                },
                disabledText = "Already on home",
                sizeCount = 2
            ),
            // Dec 19, 2026: the plain Battery widget is removed
            // — Battery forecast below is the only battery
            // widget (placed battery stats migrate to it).
            PickerEntry(
                "storage", "Storage", "Internal and SD card space, with a warning before a card fills up.",
                // Bug 7 audit (Dec 20, 2026): Storage
                // shrink-wraps too — header + two volume
                // bars fit two rows; Medium earns width
                // for the bars, not height. (Wide presets
                // started it 4x3 / 8x3.)
                { idx ->
                    if (idx == 0) {
                        com.overclocked.launcher.data.tileSizeForCells(4, 2)
                    } else {
                        com.overclocked.launcher.data.tileSizeForCells(7, 2)
                    }
                },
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
                "today", "Today", "Today's playtime against a daily goal you set with X.",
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
                { idx -> wideSize(idx, pickerCellDp) },
                enabled = widgets.none { it.type == HomeWidgetType.THERMALS },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "quick-toggles", "Quick toggles", "Performance profile, fan, radios and brightness — toggled in place.",
                { idx -> wideSize(idx, pickerCellDp) },
                enabled = widgets.none { it.type == HomeWidgetType.QUICK_TOGGLES },
                disabledText = "Already on this page"
            ),
            PickerEntry(
                "captures", "Recent captures", "Your latest screenshots and clips, one tap to open or share.",
                { idx -> wideSize(idx, pickerCellDp) },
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
                { idx -> wideSize(idx, pickerCellDp) },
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
                { idx -> wideSize(idx, pickerCellDp) },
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
                { idx -> wideSize(idx, pickerCellDp) },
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
                { idx -> wideSize(idx, pickerCellDp) },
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
        bottomClearanceDp = 94f,
        // Bug 12 (Dec 20, 2026): the fallback must derive
        // the same fixed-height cell the placed grid uses,
        // or preview and placed footprints drift apart
        // (Note 26).
        fixedHeight = fixedHeight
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
        val mediumCapped = entry.id == "cluster-tune" || entry.id == "storage"
        // Square-grid Medium is the migration-equivalent
        // footprint; the corner drag may grow other widgets
        // to 6 rows (the frame's resize ceiling).
        val maxSpan = if (mediumCapped) 8 else HOME_GRID_COLUMNS
        val maxRows = if (mediumCapped) widePresetSize(1, pickerCellDp).gridRows() else 6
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

    // Live stats for the Thermals/Battery previews, sampled off
    // the main thread while the picker is open (the control
    // center sampler).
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
        placedWidgets = dedupWidgets,
        driveModeCompact = driveModeCompact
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
                    "cluster-tune" -> onAddDriveModes(size, placement)
                    "photo" -> onPickPhoto(size, placement)
                    "games" -> onAddGames(size, placement)
                    "storage-stat" -> onAddStorageStat(size, placement)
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
      androidx.compose.runtime.CompositionLocalProvider(
        LocalHomeCellDp provides pickerCellDp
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
                                "Every widget previews itself.",
                                style = sans(13f, 500, MockMuted),
                            )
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
            WidgetPreview(
                entry.id, data, fs = 8f,
                sizeIndex = entry.defaultSizeIndex,
                span = entry.sizeFor(entry.defaultSizeIndex).spanCols(),
                rows = entry.sizeFor(entry.defaultSizeIndex).gridRows()
            )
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
            bottomClearanceDp = 94f,
            // Bug 12 (Dec 20, 2026): same fixed-height cell
            // as the placed grid (Note 26 preview = placed).
            fixedHeight = fixedHeight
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
                        SlotWidget(
                            entry, step, subGame, subApp, data, sizeIndex,
                            upNextGames, span = ghostSpan, rows = ghostRows,
                            scale = scale
                        )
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

/** The picker preview id a placed widget renders as, or null for the kicker fallback. */
private fun previewIdForWidget(widget: HomeWidget): String? = when (widget.type) {
    HomeWidgetType.CLOCK -> "clock"
    HomeWidgetType.JUMP_BACK_IN -> "jump"
    HomeWidgetType.PLAYTIME -> "playtime"
    HomeWidgetType.DRIVE_MODES -> "cluster-tune"
    HomeWidgetType.STAT -> when (widget.target) {
        "games" -> "games"
        "storage" -> "storage-stat"
        else -> null
    }
    HomeWidgetType.STORAGE -> "storage"
    HomeWidgetType.UPDATES -> "updates"
    HomeWidgetType.BATTERY_FORECAST -> "battery-forecast"
    HomeWidgetType.TODAY_SESSION -> "today"
    HomeWidgetType.THERMALS -> "thermals"
    HomeWidgetType.QUICK_TOGGLES, HomeWidgetType.QUICK_SETTINGS -> "quick-toggles"
    HomeWidgetType.RECENT_CAPTURES -> "captures"
    HomeWidgetType.FREE_THIS_WEEK -> "free-week"
    else -> null
}

/**
 * An existing home tile in the placement preview, at its real
 * size. Fix round (Note 26): the tile renders its widget's
 * preview at its exact span/rows and miniature scale — the
 * same layout rules the ghost uses — so the preview home
 * reads like the placed home. Source/face/queue-bearing
 * widgets pass their placed target through, so a Milestones
 * placement never previews as Achievements.
 */
@Composable
private fun ExistingTileCard(tile: PreviewHomeTile, data: PreviewData, scale: Float) {
    val widget = tile.widget
    val fs = previewFsForScale(scale)
    val radius = (12f * scale + 4f).dp
    val game = if (widget != null &&
        (widget.type == HomeWidgetType.GAME || widget.type == HomeWidgetType.HERO)
    ) {
        data.games.firstOrNull { it.id == widget.target }
    } else null
    if (game != null) {
        if (widget?.type == HomeWidgetType.HERO) {
            HeroPreview(game, data, fs)
        } else {
            // Auto face by tile aspect, like the placed pin
            // (the picker data carries no per-pin look map,
            // so an explicit pick cannot be proven here).
            GamePinPreview(game, data, fs, tile.span, tile.rows)
        }
        return
    }
    val appPackage = tile.pinnedItem?.packageName
        ?: if (widget?.type == HomeWidgetType.APP) widget.target else null
    if (appPackage != null) {
        val app = data.apps.firstOrNull { it.packageName == appPackage }
        if (app != null) {
            AppPreview(app, fs)
            return
        }
    }
    if (widget != null) {
        when (widget.type) {
            HomeWidgetType.PHOTO -> {
                val bitmap = rememberArtworkBitmap(
                    LocalContext.current,
                    widget.target.removeSuffix("|fit"),
                    maxDim = 512
                )
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = widget.label,
                        contentScale = if (widget.target.endsWith("|fit")) {
                            ContentScale.Fit
                        } else {
                            ContentScale.Crop
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(radius))
                            .background(MockCard2)
                    )
                    return
                }
            }
            HomeWidgetType.UP_NEXT -> {
                UpNextPreview(
                    parseUpNextTarget(widget.target).mapNotNull { id ->
                        data.games.firstOrNull { it.id == id }
                    },
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    autoScroll = upNextAutoScroll(widget.target)
                )
                return
            }
            HomeWidgetType.PICK_FOR_ME -> {
                PickForMePreview(
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    placedPickId = parsePickTarget(widget.target).first,
                    placedFace = pickFace(widget.target)
                )
                return
            }
            HomeWidgetType.ACHIEVEMENT_GAME -> {
                val (gameId, milestones) = parseAchievementGameTarget(widget.target)
                val tracked = data.games.firstOrNull { it.id == gameId }
                if (tracked != null) {
                    AchievementGamePreview(
                        tracked, fs, fillHeight = true,
                        milestones = milestones,
                        playtime = data.playtime,
                        span = tile.span, rows = tile.rows,
                        face = achievementGameFace(widget.target),
                        artwork = data.gameArtwork[tracked.id],
                        heroArtwork = data.gameHeroArtwork[tracked.id]
                    )
                    return
                }
            }
            HomeWidgetType.ACHIEVEMENT_POINTS -> {
                AchievementPointsPreview(
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    riftSource = pointsRiftSource(widget.target)
                )
                return
            }
            HomeWidgetType.RA_NEXT_UNLOCK -> {
                RaNextPreview(
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    milestonesSource = nextUnlockMilestones(widget.target)
                )
                return
            }
            HomeWidgetType.FAVORITES -> {
                FavoritesPreview(
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    faceTarget = widget.target
                )
                return
            }
            HomeWidgetType.CLOCK -> {
                ClockPreview(
                    fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    twelveHour = widget.target == "12h"
                )
                return
            }
            HomeWidgetType.THERMALS -> {
                ThermalsPreview(
                    data, fs, fillHeight = true,
                    span = tile.span, rows = tile.rows,
                    fahrenheit = widget.target == "F"
                )
                return
            }
            else -> {
                if (widget.type == HomeWidgetType.STAT &&
                    widget.target == "storage" && tile.rows <= 1
                ) {
                    // Placed: a one-row storage stat is the
                    // one-line stat card, not the full
                    // Storage widget.
                    MockWidgetCard("Storage", null, fs, fillHeight = true) {
                        Text(
                            storageSummary(),
                            style = sans(fs * 1.6f, 700, MockText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    return
                }
                val previewId = previewIdForWidget(widget)
                if (previewId != null) {
                    WidgetPreview(
                        previewId, data, fs = fs, fillHeight = true,
                        sizeIndex = previewSizeIndex(tile.span, tile.rows),
                        span = tile.span, rows = tile.rows,
                        autoScroll = when (widget.type) {
                            HomeWidgetType.PLAYTIME -> widget.target != "noscroll"
                            HomeWidgetType.UP_NEXT -> upNextAutoScroll(widget.target)
                            else -> true
                        }
                    )
                    return
                }
            }
        }
    }
    val label = tile.pinnedItem?.label ?: widget?.label ?: ""
    val kicker = when {
        tile.pinned -> "APP"
        widget == null -> ""
        else -> when (widget.type) {
            HomeWidgetType.CLOCK -> "CLOCK"
            HomeWidgetType.PHOTO -> "PHOTO"
            HomeWidgetType.GAME -> "GAME"
            HomeWidgetType.APP -> "APP"
            HomeWidgetType.PLAYTIME -> "MOST PLAYED"
            HomeWidgetType.QUICK_SETTINGS -> "QUICK TOGGLES"
            HomeWidgetType.STAT -> widget.target.uppercase()
            HomeWidgetType.HERO -> "NOW PLAYING"
            HomeWidgetType.DEVICE_VISUAL -> "DEVICE"
            HomeWidgetType.JUMP_BACK_IN -> "JUMP BACK IN"
            HomeWidgetType.DRIVE_MODES -> "CLUSTER TUNE"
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
    upNextGames: List<GameEntry> = emptyList(),
    span: Int = 4,
    rows: Int = 2,
    scale: Float = 1f
) {
    // Fix round (Note 26): the ghost renders the placed
    // result at the live footprint — type scales with the
    // miniature so density matches the drop.
    val fs = previewFsForScale(scale)
    when {
        step == PickerStep.GAME && subGame != null ->
            GamePinPreview(subGame, data, fs, span, rows)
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
                playtime = data.playtime,
                span = span, rows = rows,
                artwork = data.gameArtwork[subGame.id],
                heroArtwork = data.gameHeroArtwork[subGame.id]
            )
        step == PickerStep.UP_NEXT ->
            UpNextPreview(
                upNextGames, data, fs, fillHeight = true,
                span = span, rows = rows
            )
        else -> WidgetPreview(
            entry.id, data, fs = fs, fillHeight = true,
            sizeIndex = sizeIndex, span = span, rows = rows
        )
    }
}

/**
 * Fix round (Notes 9/26): a GAME pin is art-only. Auto
 * resolves from the tile aspect (the home grid's column
 * pitch is 1.667x its row height): box art inside the
 * box-art band, hero + logo outside it — the same rule the
 * placed pin uses, so the ghost never jumps on drop. The
 * picker data carries no per-pin look/logo maps, so an
 * explicit pin pick and the logo overlay cannot be proven
 * here; the title shows only where the placed tile shows
 * it (no art).
 */
@Composable
private fun GamePinPreview(
    game: GameEntry,
    data: PreviewData,
    fs: Float,
    span: Int,
    rows: Int
) {
    // Same Auto rule the placed pin uses (resolvedFace on
    // the real square-cell footprint).
    val cellDp = LocalHomeCellDp.current
    val face = com.overclocked.launcher.data.GameHomeLook.AUTO
        .resolvedFace(span * cellDp, rows.coerceAtLeast(1) * cellDp)
    val context = LocalContext.current
    val gradient = CoverGradients[(game.title.hashCode() and 0x7fffffff) % CoverGradients.size]
    if (face != com.overclocked.launcher.data.HomeArtFace.HERO_LOGO) {
        val bitmap = rememberArtworkBitmap(
            context,
            if (face == com.overclocked.launcher.data.HomeArtFace.ICON) {
                data.gameIconArtwork[game.id] ?: data.gameArtwork[game.id]
            } else {
                data.gameArtwork[game.id]
            },
            maxDim = 384
        )
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((fs * 1.8f).dp))
                .background(Brush.linearGradient(gradient))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = game.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    game.title,
                    style = sans(fs * 1.9f, 800, Color.White),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding((fs * 1.2f).dp)
                )
            }
        }
    } else {
        val bitmap = rememberArtworkBitmap(
            context, data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id], maxDim = 512
        )
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((fs * 1.8f).dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1A1920), Color(0xFF121116))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                // Bug 2 (Dec 20, 2026): preview = placed —
                // the hero face fills the whole tile,
                // crop-to-fill, no inset 16:9 box.
                Image(
                    bitmap = bitmap,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    game.title,
                    style = sans(fs * 1.9f, 800, MockText),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding((fs * 1.2f).dp)
                )
            }
        }
    }
}

/** The mockup widget card: gradient panel, hairline border, mono title row. */
@Composable
private fun MockWidgetCard(
    title: String,
    titleRight: String?,
    fs: Float,
    fillHeight: Boolean = false,
    chamfer: Boolean = false,
    content: @Composable () -> Unit
) {
    val cardShape = if (chamfer) com.overclocked.launcher.ui.theme.ClusterTuneCardShape else RoundedCornerShape((fs * 1.8f).dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        pickerAccent().copy(alpha = 0.14f),
                        Color(0xF518171F)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape)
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
private fun WidgetPreview(
    id: String,
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean = false,
    sizeIndex: Int = 1,
    span: Int = 4,
    rows: Int = 2,
    autoScroll: Boolean = true
) {
    // Fix round (Note 26): every preview takes the live
    // footprint, so list, ghost and resize all render the
    // density the placed card will use at that span/rows.
    when (id) {
        "clock" -> ClockPreview(fs, fillHeight, span, rows)
        "jump" -> JumpPreview(data, fs, fillHeight, span, rows)
        "favorites" -> FavoritesPreview(data, fs, fillHeight, span, rows)
        "playtime" -> PlaytimePreview(data, fs, fillHeight, span, rows, autoScroll)
        "cluster-tune" -> ClusterTunePreview(data, fs, fillHeight, span, rows)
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
            if (game != null) {
                GamePinPreview(game, data, fs, span, rows)
            } else {
                MockWidgetCard("Game", null, fs, fillHeight) {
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
                    .height((fs * if (rows >= 3) 11f else if (rows == 2) 8f else 5f).dp)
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
        "games" -> GamesPreview(data, fs, fillHeight, span, rows)
        "storage" -> StoragePreview(data, fs, fillHeight, span, rows)
        "storage-stat" -> StorageStatPreview(data, fs, fillHeight, span, rows)
        "updates" -> UpdatesPreview(data, fs, fillHeight, span, rows)
        "battery-forecast" -> BatteryForecastPreview(data, fs, fillHeight, span, rows)
        "today" -> TodayPreview(data, fs, fillHeight, span, rows)
        "thermals" -> ThermalsPreview(data, fs, fillHeight, span, rows)
        "quick-toggles" -> QuickTogglesPreview(data, fs, fillHeight, span, rows)
        "captures" -> CapturesPreview(fs, fillHeight, span, rows)
        "quick" -> QuickPreview(fs, fillHeight)
        "ach-points" -> AchievementPointsPreview(data, fs, fillHeight, span, rows)
        "ra-next" -> RaNextPreview(data, fs, fillHeight, span, rows)
        "up-next" -> UpNextPreview(
            upNextDefaults(data.games, data.playtime), data, fs, fillHeight,
            span = span, rows = rows, autoScroll = autoScroll
        )
        "pick-for-me" -> PickForMePreview(data, fs, fillHeight, span, rows)
        "free-week" -> FreeThisWeekPreview(fs, fillHeight, span, rows)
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
                playtime = data.playtime,
                span = span, rows = rows,
                artwork = data.gameArtwork[game.id],
                heroArtwork = data.gameHeroArtwork[game.id]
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
private fun AchievementGamePreviewBody(
    game: GameEntry,
    fs: Float,
    faceKind: String,
    artwork: String?,
    heroArtwork: String?,
    identityColor: Color?,
    detailText: String,
    fraction: Float?,
    rows: Int,
    nextLine: String? = null
) {
    if (faceKind == "hero") {
        CoverArt(
            game, heroArtwork ?: artwork,
            Modifier.fillMaxWidth().height((fs * 7f).dp), fs
        )
        Spacer(Modifier.height((fs * 0.7f).dp))
        Text(
            game.title,
            style = sans(fs * 2f, 800, MockText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            detailText,
            style = sans(fs * 1.5f, 600, MockMuted),
            maxLines = 2
        )
        if (nextLine != null) {
            Text(
                nextLine,
                style = sans(fs * 1.4f, 600, MockMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (fraction != null) {
            Spacer(Modifier.height((fs * 0.6f).dp))
            ProgressBar(fraction, fs, Modifier.fillMaxWidth(), color = identityColor)
        }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (faceKind == "icon") {
            CoverArt(
                game, artwork,
                Modifier.size((fs * 4.4f).dp), fs, square = true
            )
        } else {
            CoverArt(
                game, artwork,
                Modifier.width((fs * 6f).dp).aspectRatio(3f / 4.1f), fs
            )
        }
        Spacer(Modifier.width((fs * 1.2f).dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                game.title,
                style = sans(fs * 2f, 800, MockText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height((fs * 0.3f).dp))
            Text(
                detailText,
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = if (rows <= 1) 1 else 2
            )
            // Placed: the icon face shows progress only;
            // box/hero faces add the next-up line.
            if (faceKind != "icon" && nextLine != null) {
                Text(
                    nextLine,
                    style = sans(fs * 1.4f, 600, MockMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (fraction != null) {
                Spacer(Modifier.height((fs * 0.6f).dp))
                ProgressBar(fraction, fs, Modifier.fillMaxWidth(), color = identityColor)
            }
        }
    }
}

@Composable
private fun AchievementGamePreview(
    game: GameEntry,
    fs: Float,
    fillHeight: Boolean,
    milestones: Boolean = false,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    span: Int = 4,
    rows: Int = 2,
    face: String? = null,
    artwork: String? = null,
    heroArtwork: String? = null
) {
    // Fix round (Notes 9/26): Auto face follows the tile —
    // S icon, M box art, L hero + logo (title stands in for
    // the logo; the picker data carries no logo map) — and
    // an explicit X-panel pick sticks across resizes.
    val faceKind = face ?: when {
        rows <= 2 && span <= 2 -> "icon"
        rows >= 5 || (rows >= 3 && span >= 6) -> "hero"
        else -> "box"
    }
    val identityColor = if (milestones) null else Color(0xFFE8B84B)
    if (milestones) {
        val states = remember(game.id, playtime) {
            com.overclocked.launcher.data.Milestones.forGame(
                playtime["game:${game.id}"], game.title
            ).filter { it.def.id != "backlog-breaker" }
        }
        val earned = states.count { it.unlocked }
        val next = com.overclocked.launcher.data.Milestones.nextMilestone(states)
        MockWidgetCard(
            "Milestones",
            "${com.overclocked.launcher.data.Milestones.totalPoints(states)} pts",
            fs, fillHeight
        ) {
            AchievementGamePreviewBody(
                game, fs, faceKind, artwork, heroArtwork, identityColor,
                detailText = "$earned of ${states.size} milestones · " +
                    "${com.overclocked.launcher.data.Milestones.totalPoints(states)} pts",
                fraction = if (states.isNotEmpty()) {
                    earned.toFloat() / states.size.toFloat()
                } else {
                    null
                },
                rows = rows,
                nextLine = next?.let {
                    "Next: ${it.def.title} · ${it.progressText} · ${it.def.points} pts"
                }
            )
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
    // Placed next-up: first unearned by display order.
    val nextAch = progress?.achievements
        ?.filter { !it.unlocked }
        ?.sortedWith(
            compareBy<com.overclocked.launcher.data.RetroAchievements.RaAchievement> { it.displayOrder }
                .thenByDescending { it.numAwarded }
                .thenBy { it.id }
        )
        ?.firstOrNull()
    MockWidgetCard(
        "Achievements",
        progress?.let { "${it.earnedPoints} pts" },
        fs, fillHeight
    ) {
        AchievementGamePreviewBody(
            game, fs, faceKind, artwork, heroArtwork, identityColor,
            detailText = when {
                username == null -> "Sign in to RetroAchievements in Settings"
                progress != null -> "${progress.unlockedCount} / ${progress.achievements.size} · ${progress.earnedPoints} / ${progress.totalPoints} pts"
                result == null -> "Checking…"
                else -> "No achievement set for this ROM"
            },
            fraction = if (progress != null && progress.achievements.isNotEmpty()) {
                progress.unlockedCount.toFloat() / progress.achievements.size.toFloat()
            } else {
                null
            },
            rows = rows,
            nextLine = nextAch?.let { "Next: ${it.title} · ${it.points} pts" }
        )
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
    span: Int = 4,
    rows: Int = 2,
    riftSource: Boolean? = null
) {
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    val raRiftPoints by com.overclocked.launcher.data.RiftPoints.raPoints.collectAsState()
    LaunchedEffect(Unit) { com.overclocked.launcher.data.RiftPoints.init(context) }
    val offered = offeredPreviewTarget(data, HomeWidgetType.ACHIEVEMENT_POINTS)
    val riftOffered = offered == com.overclocked.launcher.data.POINTS_RIFT_TARGET
    val effectiveRift = riftSource ?: riftOffered
    // Square-grid re-derivation (Note 26): mirror the placed
    // card — both sources fit from ~160dp tall at 4+ columns,
    // the combined strip joins at ~175dp, recent unlocks
    // fill the height left under it.
    val cellDp = LocalHomeCellDp.current
    val tileH = rows * cellDp
    val large = tileH >= 160f && span >= 4
    val showCombined = large && tileH >= 175f
    val recentCap = if (showCombined) ((tileH - 225f) / 22f).toInt().coerceIn(0, 3) else 0
    var earned by remember(username) { mutableStateOf<Int?>(null) }
    var total by remember(username) { mutableStateOf<Int?>(null) }
    var weekPoints by remember(username) { mutableStateOf(0) }
    var recentUnlocks by remember(username) {
        mutableStateOf<List<Pair<String, com.overclocked.launcher.data.RetroAchievements.RaAchievement>>>(emptyList())
    }
    LaunchedEffect(username, data.games, effectiveRift, large) {
        if (username == null || (effectiveRift && !large)) return@LaunchedEffect
        var e = 0
        var t = 0
        var week = 0
        val recent = mutableListOf<Pair<String, com.overclocked.launcher.data.RetroAchievements.RaAchievement>>()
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
                r.progress.achievements.filter { it.unlocked }
                    .forEach { ach -> recent += game.title to ach }
            }
        }
        earned = e
        total = t
        weekPoints = week
        recentUnlocks = recent
            .sortedByDescending { it.second.earnedDate ?: "" }
            .take(3)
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
    val gold = Color(0xFFE8B84B)
    MockWidgetCard(
        if (large) "Points" else if (effectiveRift) "Rift points" else "Achievement points",
        null, fs, fillHeight
    ) {
        if (large) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "RETROACHIEVEMENTS",
                        style = mono(fs * 1.1f, 700, gold, 0.14f),
                        maxLines = 1
                    )
                    Text(
                        when {
                            username == null -> "Sign in"
                            earned == null -> "Checking…"
                            else -> "+%,d".format(java.util.Locale.US, weekPoints)
                        },
                        style = sans(fs * 2f, 800, gold),
                        maxLines = 1
                    )
                    Text(
                        when {
                            username == null -> "in Settings"
                            earned == null -> "this week"
                            else -> "pts this week · %,d / %,d lifetime".format(
                                java.util.Locale.US, earned, total
                            )
                        },
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width((fs * 1.2f).dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "RIFT POINTS",
                        style = mono(fs * 1.1f, 700, pickerAccentBright(), 0.14f),
                        maxLines = 1
                    )
                    Text(
                        "+%,d".format(java.util.Locale.US, riftWeekPoints),
                        style = sans(fs * 2f, 800, pickerAccentBright()),
                        maxLines = 1
                    )
                    Text(
                        "pts this week · %,d lifetime".format(java.util.Locale.US, riftLifetime),
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 2
                    )
                    Text(
                        "%,d milestones · %,d achievements".format(
                            java.util.Locale.US, milestonePoints, raRiftPoints
                        ),
                        style = sans(fs * 1.3f, 600, MockMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showCombined) {
            Spacer(Modifier.height((fs * 0.8f).dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape((fs * 1f).dp))
                    .background(pickerAccent().copy(alpha = 0.12f))
                    .border(1.dp, pickerAccent().copy(alpha = 0.4f), RoundedCornerShape((fs * 1f).dp))
                    .padding(horizontal = (fs * 1f).dp, vertical = (fs * 0.6f).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "COMBINED",
                    style = mono(fs * 1.1f, 700, MockMuted, 0.14f),
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "+%,d this week · %,d lifetime".format(
                        java.util.Locale.US,
                        weekPoints + riftWeekPoints,
                        (earned ?: 0) + riftLifetime
                    ),
                    style = sans(fs * 1.4f, 800, MockText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            }
            if (recentCap > 0 && recentUnlocks.isNotEmpty()) {
                Spacer(Modifier.height((fs * 0.7f).dp))
                recentUnlocks.take(recentCap).forEach { (gameTitle, ach) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = (fs * 0.2f).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${ach.title} · $gameTitle",
                            style = sans(fs * 1.35f, 600, MockMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${ach.points} pts",
                            style = mono(fs * 1.25f, 600, MockMuted),
                            maxLines = 1
                        )
                    }
                }
            }
        } else if (effectiveRift) {
            Text(
                "+%,d pts this week".format(java.util.Locale.US, riftWeekPoints),
                style = sans(fs * 2f, 800, pickerAccentBright()),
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
                style = sans(fs * 2f, 800, gold),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                if (earned != null) "%,d / %,d pts across your matched sets".format(java.util.Locale.US, earned, total)
                else "Across your matched sets",
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
            if (earned != null && (total ?: 0) > 0) {
                Spacer(Modifier.height((fs * 0.6f).dp))
                ProgressBar(
                    earned!!.toFloat() / total!!.toFloat(),
                    fs, Modifier.fillMaxWidth(), color = gold
                )
            }
        }
    }
}

@Composable
private fun ClockPreview(
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    twelveHour: Boolean = false
) {
    // Bug 7 (Dec 20, 2026): placed size classes under
    // the shrink-wrap presets (S 4x1 time only, M 6x2
    // day/time/date, L 8x3 seconds + chips) — the same
    // real-height rule ClockWidgetCard uses. New
    // placements default to 24-hour (addClockWidget
    // writes target ""); existing tiles pass their
    // stored format through.
    val previewHeightDp = rows * LocalHomeCellDp.current
    val small = rows <= 1 || previewHeightDp < 120f
    val large = !small && previewHeightDp >= 210f && span >= 5
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(large) {
        while (true) {
            delay(if (large) 1000 else 20000)
            now = LocalDateTime.now()
        }
    }
    val timeText = now.format(
        DateTimeFormatter.ofPattern(
            when {
                twelveHour -> "h:mm a"
                large -> "HH:mm:ss"
                else -> "HH:mm"
            }
        )
    )
    MockWidgetCard("Clock", null, fs, fillHeight) {
        Text(
            timeText,
            style = sans(fs * if (small) 4.2f else 5.2f, 800, MockText),
            maxLines = 1
        )
        if (!small) {
            Spacer(Modifier.height((fs * 0.35f).dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                    style = sans(fs * 1.7f, 500, MockMuted),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MockCard2)
                        .padding(horizontal = (fs * 0.9f).dp, vertical = (fs * 0.3f).dp)
                ) {
                    Text(
                        if (twelveHour) "12H" else "24H",
                        style = mono(fs * 1.15f, 700, MockText),
                        maxLines = 1
                    )
                }
            }
            if (large) {
                Text(
                    "Day ${now.dayOfYear} of ${now.year} · Week ${now.get(WeekFields.ISO.weekOfWeekBasedYear())}",
                    style = mono(fs * 1.25f, 500, MockFaint),
                    maxLines = 1
                )
            }
        }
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
private fun ProgressBar(
    fraction: Float,
    fs: Float,
    modifier: Modifier = Modifier,
    color: Color? = null
) {
    val barBrush = if (color != null) {
        Brush.horizontalGradient(listOf(color.copy(alpha = 0.75f), color))
    } else {
        Brush.horizontalGradient(listOf(pickerAccent(), pickerAccentBright()))
    }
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
                .background(barBrush)
        )
    }
}

@Composable
private fun JumpPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    val ranked = data.games
        .filter { (data.playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
        .sortedByDescending { data.playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
    val game = data.jumpBackInGame
        ?: ranked.firstOrNull()
        ?: data.games.firstOrNull()
    val alsoRecent = ranked.filter { it.id != game?.id }.take(4)
    val phase = rememberPreviewPhase(4800)
    val highlighted = if (alsoRecent.isEmpty()) {
        -1
    } else {
        (phase * alsoRecent.size).toInt().coerceIn(0, alsoRecent.lastIndex)
    }
    // Square-grid re-derivation (Note 26): mirror the placed
    // card's measured shape rules in cell units — tiny drops
    // the recents, square-ish tall tiles stack hero over the
    // 2x2, wide tiles rail it on the side. No progress bar:
    // the placed card carries ago / hours-in / caption
    // instead. (The logo art column is omitted — PreviewData
    // has no logo map; the caption at its base still shows.)
    val cellDp = LocalHomeCellDp.current
    val tileW = span * cellDp
    val tileH = rows * cellDp
    val tiny = tileH < 110f || tileW < 200f
    val stacked = !tiny && tileW / tileH.coerceAtLeast(1f) < 1.5f && tileH >= 200f
    val railFitsWide = tileW * 0.30f >= 108f && tileH >= 96f
    val showRail = !tiny && alsoRecent.isNotEmpty() && (stacked || railFitsWide)
    val compact = tiny
    val medium = !showRail && !compact
    if (game == null) {
        MockWidgetCard("Jump back in", null, fs, fillHeight) {
            Text("No games yet. Link a ROM folder.", style = sans(fs * 1.6f, 600, MockMuted))
        }
        return
    }
    val context = LocalContext.current
    val heroBitmap = rememberArtworkBitmap(
        context, data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id], maxDim = 640
    )
    val entry = data.playtime["game:${game.id}"]
    val caption = "${game.system.label} · ${game.system.defaultEmulator}"
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (fillHeight) Modifier.fillMaxHeight()
                else Modifier.height((fs * (6f + rows * 3.5f)).dp)
            )
            .clip(RoundedCornerShape((fs * 1.8f).dp))
            .background(
                Brush.linearGradient(
                    listOf(pickerAccent().copy(alpha = 0.28f), Color(0xFF1A1920))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp))
    ) {
        @Composable
        fun HeroPreviewContent() {
                if (heroBitmap != null) {
                    Image(
                        bitmap = heroBitmap,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to Color(0xCC121116), 0.45f to Color(0x80121116), 1f to Color(0xE6121116)
                        )
                    )
                )
                Row(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.19f)
                            .fillMaxHeight()
                    ) {
                        if (!compact) {
                            Text(
                                caption.uppercase(),
                                style = mono(fs * 0.85f, 700, Color.White.copy(alpha = 0.72f), 0.12f),
                                maxLines = 2,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = (fs * 0.8f).dp, vertical = (fs * 0.8f).dp)
                            )
                        }
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(end = (fs * 1.4f).dp, top = (fs * 1.2f).dp, bottom = (fs * 1.2f).dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "JUMP BACK IN",
                            style = mono(fs * 0.95f, 700, Color(0xFFB9B4C2), 0.2f),
                            maxLines = 1
                        )
                        Spacer(Modifier.height((fs * 0.4f).dp))
                        Text(
                            game.title,
                            style = sans(
                                fs * when {
                                    compact -> 2.2f
                                    medium -> 2.5f
                                    else -> 2.9f
                                }, 800, MockText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!compact) {
                            val sub = buildString {
                                val ago = entry?.let { playtimeAgoLabel(it.lastPlayedEpochMs) }.orEmpty()
                                if (ago.isNotEmpty()) append(ago.replaceFirstChar { it.uppercase() })
                                val mins = entry?.totalMinutes ?: 0
                                if (mins > 0) {
                                    if (isNotEmpty()) append(" · ")
                                    append("${formatPlaytime(mins)} in")
                                }
                                if (isNotEmpty()) append(" · ")
                                append(caption)
                            }
                            Text(
                                sub,
                                style = sans(fs * 1.4f, 700, MockMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height((fs * if (compact) 0.6f else 1f).dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((fs * 0.8f).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pickerAccent())
                                    .padding(horizontal = (fs * 1.4f).dp, vertical = (fs * 0.6f).dp)
                            ) {
                                Text("▶ Play", style = sans(fs * 1.4f, 800, Color.White), maxLines = 1)
                            }
                            if (!compact) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MockCard2)
                                        .padding(horizontal = (fs * 1.2f).dp, vertical = (fs * 0.6f).dp)
                                ) {
                                    Text("Game details", style = sans(fs * 1.3f, 700, MockText), maxLines = 1)
                                }
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MockCard2)
                                        .padding(horizontal = (fs * 1.2f).dp, vertical = (fs * 0.6f).dp)
                                ) {
                                    Text(
                                        "${controllerKeyName("X", LocalControllerType.current)} · Options",
                                        style = sans(fs * 1.3f, 700, MockText),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
        }
        @Composable
        fun RailPreviewContent(modifier: Modifier) {
            Column(
                modifier
                        .padding(horizontal = (fs * 1f).dp, vertical = (fs * 1.2f).dp)
                ) {
                    Text(
                        "ALSO RECENT",
                        style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                        maxLines = 1
                    )
                    Spacer(Modifier.height((fs * 0.8f).dp))
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy((fs * 0.8f).dp)
                    ) {
                        alsoRecent.chunked(2).forEach { pair ->
                            Row(
                                Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy((fs * 0.8f).dp)
                            ) {
                                pair.forEach { recent ->
                                    val index = alsoRecent.indexOf(recent)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .alpha(if (index == highlighted) 1f else 0.72f)
                                    ) {
                                        CoverArt(
                                            recent,
                                            data.gameArtwork[recent.id] ?: data.gameHeroArtwork[recent.id],
                                            Modifier.fillMaxSize(),
                                            fs,
                                            titleOverlay = false
                                        )
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color(0xD9121116))
                                                    )
                                                )
                                                .padding(horizontal = (fs * 0.7f).dp, vertical = (fs * 0.5f).dp)
                                        ) {
                                            Column {
                                                Text(
                                                    recent.title,
                                                    style = sans(fs * 1.15f, 800, Color.White),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val ago = playtimeAgoLabel(
                                                    data.playtime["game:${recent.id}"]?.lastPlayedEpochMs ?: 0L
                                                )
                                                Text(
                                                    if (ago.isNotEmpty()) {
                                                        ago.replaceFirstChar { it.uppercase() }
                                                    } else {
                                                        recent.system.label
                                                    },
                                                    style = sans(fs * 1f, 700, MockMuted),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
        }
        if (stacked) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.58f).fillMaxWidth()) {
                    HeroPreviewContent()
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                RailPreviewContent(Modifier.weight(0.42f).fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(if (showRail) 0.73f else 1f)
                        .fillMaxHeight()
                ) {
                    HeroPreviewContent()
                }
                if (showRail) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    RailPreviewContent(Modifier.weight(0.27f).fillMaxHeight())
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
    square: Boolean = false,
    titleOverlay: Boolean = true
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
        if (titleOverlay || bitmap == null) {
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
}

@Composable
private fun FavoritesPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    faceTarget: String? = null
) {
    val favGameIds = LocalFavoriteGameIds.current
    val favAppPkgs = LocalFavoriteAppPackages.current
    val favGames = data.games.filter { it.id in favGameIds }
    val favApps = data.apps.filter { it.packageName in favAppPkgs }
    val total = favGames.size + favApps.size
    // Square-grid re-derivation (Notes 9/26): Auto follows
    // the placed chip's art height — hero under 62dp of art,
    // box art above it. Capacity follows the 100dp chip
    // pitch across the tile's real width.
    val cellDp = LocalHomeCellDp.current
    val artH = ((rows * cellDp - 84f) - 16f).coerceIn(36f, 98f)
    val faceKind = when (faceTarget) {
        "box" -> "box"
        "hero" -> "hero"
        else -> if (artH < 62f) "hero" else "box"
    }
    val capacity = ((span * cellDp + 8f) / 100f).toInt().coerceIn(3, 9)
    val phase = rememberPreviewPhase(7000)
    val drift = if (total > capacity) (phase * total).toInt() else 0
    val shownGames = if (favGames.isEmpty()) {
        emptyList()
    } else {
        List(minOf(capacity, favGames.size)) { i ->
            favGames[(drift + i) % favGames.size]
        }
    }
    val shownApps = favApps.take((capacity - shownGames.size).coerceAtLeast(0))
    MockWidgetCard("Favorites", "$total", fs, fillHeight) {
        if (total == 0) {
            Text(
                "No favorites yet",
                style = sans(fs * 2f, 800, MockText),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                "Press ${controllerKeyName("X", LocalControllerType.current)} on any game or app to favorite it",
                style = sans(fs * 1.4f, 500, MockMuted),
                maxLines = 2
            )
        } else {
            Row(
                modifier = Modifier.offset(x = (-(phase * fs * 1.2f)).dp),
                horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)
            ) {
                shownGames.forEach { game ->
                    CoverArt(
                        game,
                        if (faceKind == "hero") {
                            data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id]
                        } else {
                            data.gameArtwork[game.id]
                        },
                        Modifier
                            .weight(1f)
                            .aspectRatio(if (faceKind == "hero") 16f / 10f else 3f / 4.1f),
                        fs
                    )
                }
                shownApps.forEach { app ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(if (faceKind == "hero") 16f / 10f else 3f / 4.1f)
                            .clip(RoundedCornerShape((fs * 0.9f).dp))
                            .background(MockCard2),
                        contentAlignment = Alignment.Center
                    ) {
                        AppIconTile(app.label, app.icon, (fs * 4.6f).dp, packageName = app.packageName)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaytimePreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    autoScroll: Boolean = true
) {
    val todayEpochDay = System.currentTimeMillis() / 86_400_000L
    val todayMinutes = data.playtime.values
        .filter { it.dayEpochDay == todayEpochDay }.sumOf { it.dayMinutes }
    val ranked = data.playtime.entries
        .filter { it.value.totalMinutes > 0 }
        .sortedByDescending { it.value.totalMinutes }
        .take(10)
    val topMax = ranked.maxOfOrNull { it.value.totalMinutes }?.coerceAtLeast(1) ?: 1
    val capacity = when {
        rows >= 5 -> 4
        span >= 8 -> 3
        else -> 2
    }
    val showWeek = rows >= 5
    // Fix round (Note 26): a placed tile with auto-scroll
    // off previews still; new placements scroll.
    val rawPhase = rememberPreviewPhase(8000)
    val phase = if (autoScroll) rawPhase else 0f
    val start = if (ranked.size > capacity) (phase * ranked.size).toInt() else 0
    val visible = if (ranked.isEmpty()) {
        emptyList()
    } else {
        List(minOf(capacity, ranked.size)) { i -> ranked[(start + i) % ranked.size] }
    }
    MockWidgetCard(
        "Most Played",
        if (todayMinutes > 0) "Today ${formatPlaytime(todayMinutes)}" else null,
        fs, fillHeight
    ) {
        if (showWeek) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy((fs * 0.4f).dp)
            ) {
                for (offset in 6 downTo 0) {
                    val day = todayEpochDay - offset
                    val played = data.playtime.values.any {
                        day in it.playedDays || (it.dayEpochDay == day && it.dayMinutes > 0)
                    }
                    val dayLetter = LocalDate.ofEpochDay(day).dayOfWeek.name.take(1)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((fs * 1.6f).dp)
                                .clip(RoundedCornerShape((fs * 0.5f).dp))
                                .background(
                                    if (played) pickerAccent()
                                    else Color.White.copy(alpha = 0.07f)
                                )
                                .border(
                                    1.dp,
                                    if (offset == 0) pickerAccent().copy(alpha = 0.7f)
                                    else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape((fs * 0.5f).dp)
                                )
                        )
                        Spacer(Modifier.height((fs * 0.3f).dp))
                        Text(
                            dayLetter,
                            style = mono(
                                fs * 1.05f, 700,
                                if (offset == 0) pickerAccentBright() else MockMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height((fs * 0.8f).dp))
        }
        if (ranked.isEmpty()) {
            Text(
                "No playtime yet. Launch a game or app and it shows up here.",
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
        } else {
            visible.forEachIndexed { visibleIndex, (key, entry) ->
                if (visibleIndex > 0) Spacer(Modifier.height((fs * 0.5f).dp))
                val rank = ranked.indexOfFirst { it.key == key } + 1
                val label = when {
                    key.startsWith("game:") ->
                        data.games.firstOrNull { "game:${it.id}" == key }?.title
                            ?: key.removePrefix("game:")
                    key.startsWith("app:") ->
                        data.apps.firstOrNull { "app:${it.packageName}" == key }?.label
                            ?: key.removePrefix("app:")
                    else -> key
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$rank",
                        style = mono(fs * 1.35f, 800, pickerAccentBright()),
                        maxLines = 1,
                        modifier = Modifier.width((fs * 2.2f).dp)
                    )
                    Text(
                        label,
                        style = sans(fs * 1.55f, 800, MockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.width((fs * 6.5f).dp)) {
                        ProgressBar(
                            entry.totalMinutes.toFloat() / topMax.toFloat(),
                            fs, Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width((fs * 0.8f).dp))
                    Text(
                        formatPlaytime(entry.totalMinutes),
                        style = sans(fs * 1.45f, 800, pickerAccentBright()),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ClusterTunePreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    val ui = data.driveModeUi
    val currentMode = ui?.currentMode
    val statusText = when (val status = ui?.status) {
        null -> "Performance profiles for this device"
        ClusterTune.Status.NotInstalled ->
            "Device not supported. ClusterTune is not installed. Install it to enable drive modes."
        ClusterTune.Status.AccessPending ->
            "Waiting for ClusterTune approval. Answer its notification or dialog."
        ClusterTune.Status.AccessDenied ->
            "ClusterTune access was denied. Re-allow this launcher in ClusterTune Settings → App access."
        is ClusterTune.Status.Unavailable ->
            "ClusterTune can't tune this device right now" +
                (status.reason?.let { ": $it" } ?: ".")
        is ClusterTune.Status.Ready ->
            "Ready" + (status.executionMethod?.let { " · $it" } ?: "") +
                (currentMode?.let { " · ${it.label} active" } ?: "")
    }
    // Bug 7 (Dec 20, 2026): preview = placed, in the
    // shrink-wrapped forms from Chris's target shots.
    // The placed card reads PERFORMANCE + "<mode>
    // active" over four mode pills; Medium (2 rows)
    // adds the "Applied in ClusterTune." line, Small
    // (1 row) is slim pills with no footer. Attention
    // text (not-ready states) replaces the footer line
    // at Medium and rides the header at Small.
    val ready = ui?.status is ClusterTune.Status.Ready
    val attention = ui?.note ?: if (!ready) statusText else null
    val slim = rows <= 1
    MockWidgetCard("Cluster Tune", null, fs, fillHeight, chamfer = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "PERFORMANCE",
                style = mono(fs * 1.05f, 700, MockMuted, 0.2f),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                when {
                    currentMode != null -> "${currentMode.label} active"
                    slim && attention != null -> attention
                    else -> "Not active"
                },
                style = sans(fs * 1.25f, 600, MockMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height((fs * if (slim) 0.5f else 0.8f).dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp)
        ) {
            ClusterTune.DriveMode.entries.forEach { mode ->
                PreviewChip(mode.label, mode == currentMode, fs, Modifier.weight(1f), chamfer = true)
            }
        }
        if (!slim) {
            Spacer(Modifier.height((fs * 0.6f).dp))
            Text(
                attention ?: "Applied in ClusterTune.",
                style = sans(fs * 1.3f, 500, MockMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
private fun GamesPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    // Fix round (Note 26): the preview follows the placed
    // card's style (LocalGamesWidgetStyle) and its
    // art-first ordering — box-art row/wall, hero
    // crossfade, collage, or the plain stat fallback when
    // the style is off.
    val style = LocalGamesWidgetStyle.current
    val ordered = remember(data.games, data.gameArtwork, data.gameHeroArtwork, style) {
        fun score(g: GameEntry): Int {
            val grid = data.gameArtwork[g.id] != null
            val hero = data.gameHeroArtwork[g.id] != null
            return when (style) {
                com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART ->
                    if (grid) 0 else if (hero) 1 else 2
                else -> if (hero) 0 else if (grid) 1 else 2
            }
        }
        data.games.sortedWith(compareBy({ score(it) }, { it.title.lowercase() })).take(30)
    }
    if (data.games.isEmpty()) {
        MockWidgetCard("Games", "0 in library", fs, fillHeight) {
            Text(
                "Link a ROM folder and your covers roll by here.",
                style = sans(fs * 1.5f, 600, MockMuted),
                maxLines = 2
            )
        }
        return
    }
    when (style) {
        com.overclocked.launcher.data.GamesWidgetStyle.OFF -> {
            // Placed: the stat falls back to the plain stat
            // card.
            MockWidgetCard("Games", null, fs, fillHeight) {
                Text(
                    "${data.games.size} in library",
                    style = sans(fs * 2f, 800, MockText),
                    maxLines = 1
                )
            }
        }
        com.overclocked.launcher.data.GamesWidgetStyle.HERO -> {
            val phase = rememberPreviewPhase(5000 * ordered.size.coerceAtLeast(1))
            val game = ordered[(phase * ordered.size).toInt().coerceIn(0, ordered.lastIndex)]
            val context = LocalContext.current
            val bitmap = rememberArtworkBitmap(
                context, data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id], maxDim = 640
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillHeight) Modifier.fillMaxHeight()
                        else Modifier.height((fs * (6f + rows * 3.5f)).dp)
                    )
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
                            0f to Color(0x33121116), 0.5f to Color(0x00121116), 1f to Color(0xD9121116)
                        )
                    )
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = (fs * 1.4f).dp, vertical = (fs * 1f).dp)
                ) {
                    Text(
                        "GAMES · ${data.games.size} IN LIBRARY",
                        style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                        maxLines = 1
                    )
                    Text(
                        game.title,
                        style = sans(fs * 2f, 800, MockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        com.overclocked.launcher.data.GamesWidgetStyle.COLLAGE -> {
            val per = if (rows >= 2) 4 else 3
            val phase = rememberPreviewPhase(6000 * ((ordered.size + per - 1) / per).coerceAtLeast(1))
            val start = (phase * ordered.size).toInt()
            val set = (0 until minOf(per, ordered.size)).map { ordered[(start + it) % ordered.size] }
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillHeight) Modifier.fillMaxHeight()
                        else Modifier.height((fs * (6f + rows * 3.5f)).dp)
                    )
                    .clip(RoundedCornerShape((fs * 1.8f).dp))
                    .background(MockCard2)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp))
            ) {
                if (per == 4) {
                    Column(Modifier.fillMaxSize()) {
                        set.chunked(2).forEach { pair ->
                            Row(Modifier.weight(1f).fillMaxWidth()) {
                                pair.forEach { game ->
                                    CoverArt(
                                        game,
                                        data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id],
                                        Modifier.weight(1f).fillMaxHeight(),
                                        fs,
                                        titleOverlay = false
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxSize()) {
                        CoverArt(
                            set[0],
                            data.gameHeroArtwork[set[0].id] ?: data.gameArtwork[set[0].id],
                            Modifier.weight(1.4f).fillMaxHeight(),
                            fs,
                            titleOverlay = false
                        )
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            set.drop(1).forEach { game ->
                                CoverArt(
                                    game,
                                    data.gameHeroArtwork[game.id] ?: data.gameArtwork[game.id],
                                    Modifier.weight(1f).fillMaxWidth(),
                                    fs,
                                    titleOverlay = false
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color(0x33121116), 0.5f to Color(0x00121116), 1f to Color(0xD9121116)
                        )
                    )
                )
                Text(
                    "GAMES · ${data.games.size} IN LIBRARY",
                    style = mono(fs * 1.05f, 500, MockMuted, 0.16f),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = (fs * 1.4f).dp, vertical = (fs * 1f).dp)
                )
            }
        }
        com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART -> {
            val phase = rememberPreviewPhase(8000)
            MockWidgetCard("Games", "${data.games.size} in library", fs, fillHeight) {
                if (rows >= 3 && span >= 4) {
                    // The dense cover wall: one column per
                    // grid column, the placed span rule.
                    val columns = span.coerceIn(4, 12)
                    val perColumn = if (rows >= 3) 3 else 2
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.5f).dp)) {
                        for (column in 0 until columns) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .offset(y = (-(phase * fs * 0.8f)).dp),
                                verticalArrangement = Arrangement.spacedBy((fs * 0.5f).dp)
                            ) {
                                for (row in 0 until perColumn) {
                                    val index = (column + row * columns +
                                        (phase * ordered.size).toInt()) % ordered.size
                                    val game = ordered[index]
                                    CoverArt(
                                        game, data.gameArtwork[game.id],
                                        Modifier.fillMaxWidth().aspectRatio(2f / 3f), fs,
                                        titleOverlay = false
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val capacity = when {
                        span >= 8 -> 5
                        span >= 6 -> 4
                        else -> 3
                    }
                    val start = (phase * ordered.size).toInt()
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.9f).dp)) {
                        List(minOf(capacity, ordered.size)) { i ->
                            ordered[(start + i) % ordered.size]
                        }.forEach { game ->
                            CoverArt(
                                game, data.gameArtwork[game.id],
                                Modifier.weight(1f).aspectRatio(3f / 4.1f), fs,
                                titleOverlay = false
                            )
                        }
                    }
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
private fun StoragePreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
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
        // Fix round (Note 26): the placed card lists both
        // volumes at every height.
        val shownVolumes = shown
        shownVolumes.forEachIndexed { index, volume ->
            if (index > 0) Spacer(Modifier.height((fs * 0.7f).dp))
            PreviewVolumeRow(
                when {
                    volume === external && volume.removable -> "SD card"
                    volume === external -> volume.label
                    else -> "Internal"
                },
                volume,
                if (usedFraction(volume) >= 0.85f) pickerAccent() else MockGreen,
                fs
            )
        }
        if (rows * LocalHomeCellDp.current >= 140f && external == null) {
            Spacer(Modifier.height((fs * 0.5f).dp))
            Text("No SD card", style = sans(fs * 1.35f, 500, MockMuted), maxLines = 1)
        }
    }
}

/** Storage stat preview: the placed stat face (eyebrow, free lead, bar). */
@Composable
private fun StorageStatPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 2,
    rows: Int = 1
) {
    val context = LocalContext.current
    val volumes = remember { storageVolumes(context) }
    val internal = volumes.firstOrNull { it.primary } ?: volumes.firstOrNull()
    MockWidgetCard("Internal", null, fs, fillHeight) {
        if (internal != null) {
            val fraction = if (internal.total > 0) internal.used.toFloat() / internal.total.toFloat() else 0f
            Text(
                "${formatGb(internal.free)} free",
                style = sans(fs * 2.2f, 800, MockText),
                maxLines = 1
            )
            Spacer(Modifier.height((fs * 0.5f).dp))
            Box(
                Modifier.fillMaxWidth().height((fs * 0.8f).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (fraction >= 0.85f) pickerAccent() else MockGreen)
                )
            }
            Spacer(Modifier.height((fs * 0.4f).dp))
            Text(
                "of ${formatGb(internal.total)}" +
                    if (fraction >= 0.85f) " · ${(fraction * 100).roundToInt()}% full" else "",
                style = sans(fs * 1.35f, 500, MockMuted),
                maxLines = 1
            )
        } else {
            Text("Storage unavailable", style = sans(fs * 1.4f, 500, MockMuted), maxLines = 1)
        }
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
private fun UpdatesPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    val context = LocalContext.current
    val state = data.updateState
    val emuStates by com.overclocked.launcher.data.DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    // Bug 9/10 (Dec 20, 2026): preview = placed — the
    // same status rows the card shows (ready first, then
    // current installs, with their real logos), not just
    // the ready subset.
    val emuRows by produceState(
        initialValue = emptyList<EmulatorStatusRow>(), emuStates
    ) {
        value = withContext(Dispatchers.IO) { emulatorStatusRows(context, emuStates) }
    }
    val count = (if (state.available) 1 else 0) + emuRows.count { it.ready }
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
            fs,
            logoBitmap = rememberRiftAppIcon()
        )
        // Placed density (Bug 9, Dec 20, 2026): the same
        // real-height rule the card uses — compact rows,
        // count from available height (the Rift row
        // takes one slot).
        val emuTake = (updatesRowCount(rows * LocalHomeCellDp.current) - 1).coerceAtLeast(0)
        if (emuRows.isNotEmpty() && emuTake > 0) {
            emuRows.take(emuTake).forEach { row ->
                Spacer(Modifier.height((fs * 0.5f).dp))
                PreviewUpdateRow(
                    row.name,
                    row.status,
                    if (row.ready) MockGreen else MockMuted,
                    fs,
                    logoRes = row.logoRes,
                    emulatorId = row.id,
                    logoUrl = row.logoUrl,
                )
            }
            if (emuRows.size > emuTake) {
                Spacer(Modifier.height((fs * 0.5f).dp))
                Text(
                    "+${emuRows.size - emuTake} more in Downloads",
                    style = sans(fs * 1.35f, 500, MockMuted),
                    maxLines = 1
                )
            }
        } else if (emuTake > 0) {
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
private fun PreviewUpdateRow(
    name: String,
    status: String,
    statusColor: Color,
    fs: Float,
    logoRes: Int? = null,
    logoBitmap: androidx.compose.ui.graphics.ImageBitmap? = null,
    emulatorId: String? = null,
    logoUrl: String? = null,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Bug 10: the preview chip fills edge-to-edge
        // like the placed row's squircle.
        val chipSize = (fs * 2.6f).dp
        if (!emulatorId.isNullOrBlank() || !logoUrl.isNullOrBlank()) {
            EmulatorLogoTile(
                name = name,
                id = emulatorId,
                logoUrl = logoUrl,
                logoRes = logoRes,
                size = chipSize,
                corner = (fs * 0.8f).dp,
                letter = name.take(1).uppercase(),
                maxDim = 128,
            )
        } else {
        Box(
            modifier = Modifier
                .size(chipSize)
                .clip(RoundedCornerShape((fs * 0.8f).dp))
                .background(Color.White.copy(alpha = 0.07f)),
            contentAlignment = Alignment.Center
        ) {
            when {
                logoBitmap != null -> Image(
                    bitmap = logoBitmap,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp)
                )
                logoRes != null -> Image(
                    painter = painterResource(logoRes),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp)
                )
                else -> Text(
                    name.take(1).uppercase(),
                    style = sans(fs * 1.3f, 800, MockText),
                    maxLines = 1
                )
            }
        }
        }
        Spacer(Modifier.width((fs * 0.8f).dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = sans(fs * 1.5f, 800, MockText), maxLines = 1)
            Text(
                status,
                style = sans(fs * 1.3f, 600, statusColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 0.5.6: live preview of the Battery forecast widget — the
 * picker's live CcStats (level + watts) and the same drain-rate
 * estimate the home card computes from the recorded samples.
 */
@Composable
private fun BatteryForecastPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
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
    // Fix round (Notes 5/26): charging bubbles rise through
    // the fill like the placed card; reduce-effects freezes
    // the phase, leaving a static frame.
    val bubblePhase = rememberPreviewPhase(2600)
    val bubbles = remember {
        listOf(
            Triple(0.18f, 0.045f, 0.05f),
            Triple(0.34f, 0.03f, 0.38f),
            Triple(0.52f, 0.055f, 0.62f),
            Triple(0.68f, 0.035f, 0.2f),
            Triple(0.82f, 0.05f, 0.8f),
            Triple(0.44f, 0.025f, 0.9f)
        )
    }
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
            if (charging) {
                Canvas(Modifier.fillMaxSize()) {
                    bubbles.forEach { (xFraction, radiusFraction, seed) ->
                        val progress = (bubblePhase + seed) % 1f
                        val alpha = (1f - kotlin.math.abs(progress - 0.5f) * 2f)
                            .coerceIn(0f, 1f) * 0.4f
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = size.minDimension * radiusFraction,
                            center = Offset(
                                size.width * xFraction,
                                size.height * (1f - progress)
                            )
                        )
                    }
                }
            }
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
                    // Bug 11: the placed card's condensed
                    // small-form line, so preview and placed
                    // say the same thing at small sizes.
                    batteryCondensedStatus(
                        charging = charging,
                        minutesLeft = minutesLeft,
                        minutesToFull = if (charging && chargeRate != null && level < 100) {
                            ((100 - level) / chargeRate * 60).roundToInt()
                        } else {
                            null
                        },
                        watts = null
                    ),
                    style = sans(fs * 1.5f, 700, MockText.copy(alpha = 0.9f)),
                    maxLines = 2
                )
            }
            if (rows >= 3) {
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
                        if (chargeRate != null && level < 100) {
                            val fullAt = LocalDateTime.now().plusMinutes(
                                ((100 - level) / chargeRate * 60).roundToInt().toLong()
                            )
                            "full by ${fullAt.format(DateTimeFormatter.ofPattern("h:mm a"))} if plugged in now"
                        } else {
                            "Plug in to see full-by estimate"
                        },
                        style = sans(fs * 1.35f, 500, MockText.copy(alpha = 0.78f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            }
            // Fix round (Note 26): Large adds the measured
            // rate and battery temperature row, like the
            // placed card.
            if (rows >= 5) {
                Spacer(Modifier.height((fs * 0.7f).dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val rateText = when {
                        charging && chargeRate != null -> "+%.1f%%/h charge".format(chargeRate)
                        !charging && drainRate != null -> "−%.1f%%/h drain".format(drainRate)
                        else -> "Rate learning…"
                    }
                    Text(
                        rateText,
                        style = mono(fs * 1.25f, 600, MockText.copy(alpha = 0.85f)),
                        maxLines = 1
                    )
                    Spacer(Modifier.weight(1f))
                    val batteryTemp = readBatteryTempC(context)
                    Text(
                        batteryTemp?.let { "Battery $it°C" } ?: "Battery —",
                        style = mono(
                            fs * 1.25f, 600,
                            when {
                                batteryTemp == null -> MockMuted
                                batteryTemp > 70 -> MockRed
                                batteryTemp >= 50 -> MockYellow
                                else -> Color(0xFF6BA8E8)
                            }
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 0.5.6: live preview of the Today widget — today's minutes from
 * the per-day playtime bucket against the default 2h 30m goal
 * (the goal is cycled with X once the widget is on home).
 */
@Composable
private fun TodayPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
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
    // Square-grid re-derivation (Note 26): placed density —
    // a short tile hides the detail line entirely; Large
    // (square 6x6) grows the ring and adds the strip.
    val large = rows >= 5
    val weekPlayed = (6 downTo 0).map { offset ->
        val day = today - offset
        data.playtime.values.any { day in it.playedDays || it.dayEpochDay == day }
    }
    // Hoisted: the ring's Canvas draw lambda is not a
    // composable context, so the accent read happens here.
    val accentBright = pickerAccentBright()
    MockWidgetCard("Today", if (fraction >= 1f) "Goal reached" else null, fs, fillHeight) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(
                    (fs * when {
                        rows <= 1 -> 5.5f
                        large -> 9f
                        else -> 7.5f
                    }).dp
                ),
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
                if (rows * LocalHomeCellDp.current >= 140f) {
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
        if (large) {
            Spacer(Modifier.height((fs * 1f).dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekPlayed.forEachIndexed { index, played ->
                    val day = today - (6 - index)
                    val letter = LocalDate.ofEpochDay(day).dayOfWeek.name.take(1)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size((fs * 0.8f).dp)
                                .clip(CircleShape)
                                .background(
                                    if (played) accentBright
                                    else Color.White.copy(alpha = 0.14f)
                                )
                        )
                        Spacer(Modifier.height((fs * 0.3f).dp))
                        Text(
                            letter,
                            style = mono(fs * 1f, 600, MockMuted),
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height((fs * 0.5f).dp))
            Text(
                "${weekPlayed.count { it }} of the last 7 days played",
                style = sans(fs * 1.25f, 600, MockMuted),
                maxLines = 1
            )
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
private fun ThermalsPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    fahrenheit: Boolean = false
) {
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
    fun tempText(c: Int?): String = c?.let {
        if (fahrenheit) "${it * 9 / 5 + 32}°F" else "$it°C"
    } ?: "—"
    fun tempColor(c: Int?): Color = when {
        c == null -> MockMuted
        c > 70 -> MockRed
        c >= 50 -> MockYellow
        else -> Color(0xFF6BA8E8)
    }
    // Fix round (Note 26): placed gauge layout — the four
    // temp gauges at every size; one row is a bare row of
    // four (no header), Small (2 cols, 2 rows) a 2x2 grid,
    // Medium a row of four, Large adds subs and the
    // RAM / load / power / fan row.
    val large = rows >= 5
    val small = !large && span <= 4
    val oneRow = rows <= 1
    @Composable
    fun cpuTile(modifier: Modifier) = PreviewThermalTile(
        "CPU", tempText(stats.cpuTemp),
        if (large) stats.cpuLoad?.let { "$it% load" } else null,
        thermalTempFraction(stats.cpuTemp), tempColor(stats.cpuTemp), fs, modifier
    )
    @Composable
    fun gpuTile(modifier: Modifier) = PreviewThermalTile(
        "GPU", tempText(stats.gpuTemp),
        if (large) stats.gpuLoad?.let { "$it% load" } else null,
        thermalTempFraction(stats.gpuTemp), tempColor(stats.gpuTemp), fs, modifier
    )
    @Composable
    fun batteryTile(modifier: Modifier) = PreviewThermalTile(
        "BATTERY", tempText(batteryTemp),
        if (large) stats.batteryWatts?.let { "%.1fW".format(it) } else null,
        thermalTempFraction(batteryTemp), tempColor(batteryTemp), fs, modifier
    )
    @Composable
    fun peakTile(modifier: Modifier) = PreviewThermalTile(
        "PEAK", tempText(peak), "session",
        thermalTempFraction(peak), tempColor(peak), fs, modifier
    )
    if (oneRow) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                .clip(RoundedCornerShape((fs * 1.8f).dp))
                .background(
                    Brush.linearGradient(
                        listOf(pickerAccent().copy(alpha = 0.14f), Color(0xF518171F))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape((fs * 1.8f).dp))
                .padding(horizontal = (fs * 1.2f).dp, vertical = (fs * 1f).dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)
            ) {
                cpuTile(Modifier.weight(1f))
                gpuTile(Modifier.weight(1f))
                batteryTile(Modifier.weight(1f))
                peakTile(Modifier.weight(1f))
            }
        }
        return
    }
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
        when {
            small -> {
                Column(verticalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                        cpuTile(Modifier.weight(1f))
                        gpuTile(Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                        batteryTile(Modifier.weight(1f))
                        peakTile(Modifier.weight(1f))
                    }
                }
            }
            !large -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)
                ) {
                    cpuTile(Modifier.weight(1f))
                    gpuTile(Modifier.weight(1f))
                    batteryTile(Modifier.weight(1f))
                    peakTile(Modifier.weight(1f))
                }
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                        cpuTile(Modifier.weight(1f))
                        gpuTile(Modifier.weight(1f))
                        batteryTile(Modifier.weight(1f))
                        peakTile(Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy((fs * 0.6f).dp)) {
                        PreviewThermalTile(
                            "RAM",
                            if (stats.ramTotalGb > 0f) "%.1f GB".format(stats.ramUsedGb) else "—",
                            if (stats.ramTotalGb > 0f) "of %.0f GB".format(stats.ramTotalGb) else null,
                            if (stats.ramTotalGb > 0f) {
                                (stats.ramUsedGb / stats.ramTotalGb).coerceIn(0f, 1f)
                            } else null,
                            pickerAccent(), fs, Modifier.weight(1f)
                        )
                        PreviewThermalTile(
                            "CPU LOAD",
                            stats.cpuLoad?.let { "$it%" } ?: "—",
                            null,
                            stats.cpuLoad?.let { (it / 100f).coerceIn(0f, 1f) },
                            pickerAccent(), fs, Modifier.weight(1f)
                        )
                        PreviewThermalTile(
                            "GPU LOAD",
                            stats.gpuLoad?.let { "$it%" } ?: "—",
                            null,
                            stats.gpuLoad?.let { (it / 100f).coerceIn(0f, 1f) },
                            pickerAccent(), fs, Modifier.weight(1f)
                        )
                        PreviewThermalTile(
                            "POWER",
                            stats.batteryWatts?.let { "%.1fW".format(it) } ?: "—",
                            "25W scale",
                            stats.batteryWatts?.let { (it / 25f).coerceIn(0f, 1f) },
                            pickerAccent(), fs, Modifier.weight(1f)
                        )
                        stats.fanPct?.let { pct ->
                            PreviewThermalTile(
                                "FAN", "$pct%", "duty",
                                (pct / 100f).coerceIn(0f, 1f),
                                pickerAccent(), fs, Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewThermalTile(
    label: String,
    value: String,
    sub: String?,
    fraction: Float?,
    color: Color,
    fs: Float,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape((fs * 1.2f).dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = (fs * 0.9f).dp, vertical = (fs * 0.8f).dp)
    ) {
        Text(
            label,
            style = mono(fs * 1f, 600, MockFaint, 0.14f),
            maxLines = 1
        )
        Text(
            value,
            style = mono(fs * 2f, 700, color),
            maxLines = 1
        )
        if (sub != null) {
            Text(
                sub,
                style = sans(fs * 1.1f, 500, MockMuted),
                maxLines = 1
            )
        }
        Spacer(Modifier.height((fs * 0.5f).dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height((fs * 0.45f).dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((fraction ?: 0f).coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

/**
 * 0.5.6: live preview of the Quick toggles widget — the real
 * ClusterTune mode, fan mode, radio states and brightness the
 * home card will show. The chips here are render-only; the home
 * card's chips toggle in place.
 */
@Composable
private fun QuickTogglesPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    val context = LocalContext.current
    val currentMode = data.driveModeUi?.currentMode
    val fan = OdinControl.readInt(context, OdinControl.Key.FAN_MODE)
    val brightness = readBrightnessPct(context)
    // Placed density: caps 4 / 6 / 12 by size class, 3
    // columns at Large, width-wrapped below it; the chip
    // pool yields profiles first when it overflows.
    val cellDp = LocalHomeCellDp.current
    val large = rows >= 5
    val small = span <= 4 || rows <= 2
    val cap = when {
        large -> 12
        small -> 4
        else -> 6
    }
    val chipPool = buildList<Pair<String, Boolean>> {
        add("Wi-Fi" to wifiEnabled(context))
        add("Bluetooth" to bluetoothEnabled(context))
        add((brightness?.let { "$it%" } ?: "—") to false)
        add("DND" to false)
        add((if (fan == null) "Fan · n/a" else "Fan · ${fanLabel(fan)}") to (fan != null && fan != 0))
        add("Battery" to false)
        add("Airplane" to airplaneEnabled(context))
        add("Location" to false)
        add("NFC" to false)
        add("Rotate" to false)
        add("Torch" to false)
        ClusterTune.DriveMode.entries.forEach { add(it.label to (it == currentMode)) }
    }
    val pooled = if (chipPool.size > cap) {
        chipPool.filter { (label, _) -> ClusterTune.DriveMode.entries.none { it.label == label } }
            .ifEmpty { chipPool }
    } else chipPool
    val visible = pooled.take(cap)
    val cols = if (large) 3 else (span * cellDp / 150f).toInt().coerceIn(2, 3)
    MockWidgetCard("Quick toggles", null, fs, fillHeight) {
        visible.chunked(cols).forEachIndexed { rowIndex, rowChips ->
            if (rowIndex > 0) Spacer(Modifier.height((fs * 0.7f).dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy((fs * 0.7f).dp)
            ) {
                rowChips.forEach { (label, on) ->
                    PreviewChip(label, on, fs, Modifier.weight(1f))
                }
                repeat(cols - rowChips.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (chipPool.size > visible.size) {
            Spacer(Modifier.height((fs * 0.7f).dp))
            Text(
                "${chipPool.size - visible.size} more at Large",
                style = sans(fs * 1.25f, 600, MockMuted),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PreviewChip(label: String, on: Boolean, fs: Float, modifier: Modifier, chamfer: Boolean = false) {
    val chipShape = if (chamfer) com.overclocked.launcher.ui.theme.ClusterTuneChipShape else RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(chipShape)
            .background(if (on) pickerAccent() else Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (on) pickerAccent() else Color.White.copy(alpha = 0.08f),
                chipShape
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
private fun CapturesPreview(
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
    val context = LocalContext.current
    val granted = Permissions.hasMediaAccess(context)
    // Placed density: 2 columns on narrow tiles, else 4;
    // as many 16:10 rows as the real height fits.
    val cellDp = LocalHomeCellDp.current
    val columns = if (span * cellDp < 340f || span <= 4) 2 else 4
    val thumbH = ((span * cellDp - (columns - 1) * 8f) / columns) * (10f / 16f)
    val rowsFit = ((rows * cellDp - 62f - if (rows >= 5) 30f else 0f) / (thumbH + 8f))
        .toInt().coerceIn(1, 3)
    val cellCount = columns * rowsFit
    val captures by produceState(
        initialValue = emptyList<RecentCaptures.Capture>(), granted, cellCount
    ) {
        value = if (granted) {
            withContext(Dispatchers.IO) { RecentCaptures.latest(context, cellCount) }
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
        val cells: List<RecentCaptures.Capture?> = if (granted && captures.isNotEmpty()) {
            captures.map { it as RecentCaptures.Capture? } +
                List((cellCount - captures.size).coerceAtLeast(0)) { null }
        } else {
            List(cellCount) { null }
        }
        cells.chunked(columns).forEachIndexed { rowIndex, rowCells ->
            if (rowIndex > 0) Spacer(Modifier.height((fs * 0.8f).dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy((fs * 0.8f).dp)
            ) {
                rowCells.forEachIndexed { colIndex, capture ->
                    val gradient = CoverGradients[
                        (rowIndex * columns + colIndex) % CoverGradients.size
                    ]
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape((fs * 0.8f).dp))
                            .background(
                                if (capture != null) {
                                    Brush.linearGradient(
                                        listOf(MockCard2, MockCard2)
                                    )
                                } else {
                                    Brush.linearGradient(gradient)
                                }
                            )
                    ) {
                        if (capture != null) {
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
                }
            }
        }
        if (rows >= 2) {
            Spacer(Modifier.height((fs * 0.8f).dp))
            Text(
                when {
                    !granted ->
                        "Your screenshots and clips will show here — tap the widget to allow photo access"
                    captures.isEmpty() -> "No captures yet — screenshots and clips land here."
                    else ->
                        "Last shot ${RecentCaptures.captureAgoLabel(captures.first().dateAddedMs)}" +
                            " · tap a shot to open · " +
                            "${controllerKeyName("X", LocalControllerType.current)} to share or set wallpaper"
                },
                style = sans(fs * 1.35f, 500, MockMuted),
                maxLines = 2
            )
        }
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
private fun RaNextPreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    milestonesSource: Boolean? = null
) {
    val milestonesOffered = milestonesSource ?: (
        offeredPreviewTarget(data, HomeWidgetType.RA_NEXT_UNLOCK) ==
            com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
        )
    // Placed density (Note 21): the row count comes from
    // the tile's real height, same function as the card.
    val unlockCount = nextUnlockRowCount(rows * LocalHomeCellDp.current)
    if (milestonesOffered) {
        val next = com.overclocked.launcher.data.Milestones
            .nextMilestones(data.milestoneStates, unlockCount)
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
                            style = sans(fs * if (unlockCount > 2) 1.55f else 1.9f, 800, MockText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (unlockCount <= 2) {
                            Text(
                                state.progressText,
                                style = sans(fs * 1.4f, 500, MockMuted),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height((fs * 0.5f).dp))
                        ProgressBar(state.progressFraction, fs, Modifier.fillMaxWidth())
                    }
                    // Placed: the earned footer shows at
                    // every size.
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
    var unlocks by remember(username) {
        mutableStateOf<List<com.overclocked.launcher.data.RetroAchievements.RaNextUnlock>>(emptyList())
    }
    var resolved by remember(username) { mutableStateOf(false) }
    var totalPoints by remember(username) { mutableStateOf<Int?>(null) }
    var rank by remember(username) { mutableStateOf<Int?>(null) }
    var footerText by remember(username) { mutableStateOf<String?>(null) }
    LaunchedEffect(username, data.games, unlockCount) {
        if (username == null) return@LaunchedEffect
        val summary = com.overclocked.launcher.data.RetroAchievements
            .userSummary(context)
        totalPoints = summary?.totalPoints
        rank = summary?.rank
        val matched = com.overclocked.launcher.data.RetroAchievements
            .matchedProgress(context, data.games)
        unlocks = com.overclocked.launcher.data.RetroAchievements
            .closestUnlocks(matched, { id ->
                data.playtime["game:$id"]?.lastPlayedEpochMs ?: 0L
            }, limit = unlockCount)
        // Placed footer (2+ rows): last unlock / streak,
        // else the matched-set count, plus the RA rank.
        val allProgress = matched.map { it.second }
        val footerParts = buildList {
            com.overclocked.launcher.data.RetroAchievements
                .lastUnlockAgoLabel(allProgress)
                ?.let { add("Last unlock $it") }
            val streak = com.overclocked.launcher.data.RetroAchievements
                .unlockStreakDays(
                    com.overclocked.launcher.data.RetroAchievements
                        .earnedDays(allProgress)
                )
            if (streak >= 2) add("$streak-day streak")
        }
        footerText = if (footerParts.isEmpty()) {
            "${allProgress.size} matched sets"
        } else {
            footerParts.joinToString(" · ")
        }
        resolved = true
    }
    val gold = Color(0xFFE8B84B)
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
            unlocks.isEmpty() -> Text(
                "No matched sets with an unlock left to chase.",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
            else -> {
                unlocks.forEachIndexed { index, unlock ->
                    if (index > 0) Spacer(Modifier.height((fs * 0.6f).dp))
                    Text(
                        "\"${unlock.achievement.title}\"",
                        style = sans(fs * if (unlockCount > 2) 1.55f else 1.9f, 800, gold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${unlock.game.title} · ${unlock.progress.unlockedCount} of ${unlock.progress.achievements.size} in set · ${unlock.achievement.points} pts",
                        style = sans(fs * 1.4f, 500, MockMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height((fs * 0.5f).dp))
                    ProgressBar(
                        if (unlock.progress.achievements.isNotEmpty()) {
                            unlock.progress.unlockedCount.toFloat() /
                                unlock.progress.achievements.size.toFloat()
                        } else {
                            0f
                        },
                        fs,
                        Modifier.fillMaxWidth(),
                        color = gold
                    )
                }
                if (rows >= 2 && footerText != null) {
                    Spacer(Modifier.height((fs * 0.6f).dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            footerText!!,
                            style = sans(fs * 1.3f, 600, MockMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        rank?.let {
                            Text(
                                "Rank #%,d".format(java.util.Locale.US, it),
                                style = mono(fs * 1.3f, 600, MockMuted),
                                maxLines = 1
                            )
                        }
                    }
                }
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
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    autoScroll: Boolean = true
) {
    // Placed density: the same height-fit capacity the card
    // uses. A placed tile with auto-scroll off previews
    // still.
    val tileH = rows * LocalHomeCellDp.current
    val pitch = (if (tileH >= 260f) 46f else 38f) + 8f
    val capacity = (((tileH - 92f) + 8f) / pitch).toInt().coerceIn(2, 5)
    val rawPhase = rememberPreviewPhase(9000)
    val phase = if (autoScroll) rawPhase else 0f
    val start = if (queue.size > capacity) (phase * queue.size).toInt() else 0
    val visible = if (queue.isEmpty()) {
        emptyList()
    } else {
        List(minOf(capacity, queue.size)) { i -> queue[(start + i) % queue.size] }
    }
    MockWidgetCard("Up next", "${queue.size} pinned", fs, fillHeight) {
        if (queue.isEmpty()) {
            Text(
                "Pin up to $UP_NEXT_MAX_GAMES games for your backlog queue.",
                style = sans(fs * 1.6f, 600, MockMuted)
            )
        } else {
            Column(modifier = Modifier.offset(y = (-(phase * fs * 0.8f)).dp)) {
                visible.forEachIndexed { visibleIndex, game ->
                    if (visibleIndex > 0) Spacer(Modifier.height((fs * 0.7f).dp))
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
}

/**
 * Preview of Pick for me: a real weighted draw from the library
 * (drawn once per picker open, so the preview is stable while
 * browsing), with the same chips the home card shows.
 */
@Composable
private fun PickForMePreview(
    data: PreviewData,
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2,
    placedPickId: String? = null,
    placedFace: String? = null
) {
    val drawn = remember(data.games, data.playtime) {
        pickForMeGame(
            data.games, data.playtime, unplayedOnly = false,
            excludeId = null, random = kotlin.random.Random.Default
        )
    }
    val candidates = remember(data.games, data.playtime) {
        val pool = data.games.shuffled(kotlin.random.Random(19)).take(5)
        pool.ifEmpty { listOfNotNull(drawn) }
    }
    val phase = rememberPreviewPhase(3600)
    val pick = placedPickId?.let { id -> data.games.firstOrNull { it.id == id } }
        ?: candidates.getOrNull(
            (phase * candidates.size).toInt().coerceIn(0, (candidates.size - 1).coerceAtLeast(0))
        ) ?: drawn
    val faceKind = placedFace ?: when {
        rows * LocalHomeCellDp.current < 150f -> "icon"
        rows * LocalHomeCellDp.current >= 260f && span >= 6 -> "hero"
        else -> "box"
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
            when (faceKind) {
                "icon" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(
                            pick, data.gameArtwork[pick.id],
                            Modifier.size((fs * 4.6f).dp), fs, square = true
                        )
                        Spacer(Modifier.width((fs * 1.2f).dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                pick.title,
                                style = sans(fs * 1.9f, 800, MockText),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${pick.system.label} · ▶ Play this",
                                style = sans(fs * 1.35f, 600, pickerAccentBright()),
                                maxLines = 1
                            )
                        }
                    }
                }
                "box" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(
                            pick, data.gameArtwork[pick.id],
                            Modifier.width((fs * 6.5f).dp).aspectRatio(3f / 4.1f), fs
                        )
                        Spacer(Modifier.width((fs * 1.4f).dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                pick.title,
                                style = sans(fs * 2f, 800, MockText),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                pick.system.label,
                                style = sans(fs * 1.4f, 500, MockMuted),
                                maxLines = 1
                            )
                        }
                    }
                }
                else -> {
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
                }
            }
            if (rows >= 2) {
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
}

/**
 * Preview of Free this week: the cached FreeGG picks when there
 * are any (one fetch is allowed to fill an empty cache, like
 * the home card's first load), otherwise clearly labeled sample
 * rows so the shape is still honest about being a sample.
 */
@Composable
private fun FreeThisWeekPreview(
    fs: Float,
    fillHeight: Boolean,
    span: Int = 4,
    rows: Int = 2
) {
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
    // Fix round (Note 26): placed density — one row shows
    // 2 picks, taller 3; namesOnly (one row or <=3
    // columns) drops the letter tile, subtitle and FREE
    // chip so full names show; the storefront chip stays
    // from 2 columns up.
    val namesOnly = rows * LocalHomeCellDp.current < 170f || span <= 6
    MockWidgetCard(
        "Free this week",
        if (sample) "Sample" else com.overclocked.launcher.data.FreeThisWeek.endsLabel(shown),
        fs, fillHeight
    ) {
        shown.take(if (rows * LocalHomeCellDp.current < 140f) 2 else 3).forEachIndexed { index, pick ->
            if (index > 0) Spacer(Modifier.height((fs * 0.7f).dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!namesOnly) {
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
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        pick.title,
                        style = sans(fs * 1.7f, 800, MockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildList {
                        pick.price?.let { add("normally $" + it) }
                        com.overclocked.launcher.data.FreeThisWeek
                            .untilShortLabel(pick)
                            ?.let { add(it) }
                    }.joinToString(" · ")
                    if (!namesOnly && subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = sans(fs * 1.3f, 500, MockMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val storefront = com.overclocked.launcher.data.FreeThisWeek
                    .storefrontLabel(pick)
                if (storefront != null && span >= 4) {
                    Spacer(Modifier.width((fs * 0.8f).dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MockCard2)
                            .padding(horizontal = (fs * 0.9f).dp, vertical = (fs * 0.3f).dp)
                    ) {
                        Text(
                            storefront.uppercase(),
                            style = mono(fs * 1.1f, 700, MockText),
                            maxLines = 1
                        )
                    }
                }
                if (!namesOnly) {
                    Spacer(Modifier.width((fs * 0.8f).dp))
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
        }
        Spacer(Modifier.height((fs * 0.8f).dp))
        Text(
            "Picks from FreeGG (freegg.gg) · Overclocked Weekly",
            style = sans(fs * 1.25f, 500, MockFaint),
            maxLines = 1
        )
    }
}
