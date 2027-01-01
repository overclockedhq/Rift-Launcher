package com.overclocked.launcher.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.overclocked.launcher.data.DockPosition
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.HOME_TOP_PADDING_DP
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.PinnedItem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.components.DragAutoScrollState
import com.overclocked.launcher.ui.components.DriveModeCard
import com.overclocked.launcher.ui.components.DriveModeUi
import com.overclocked.launcher.ui.components.HomeWidgetsSection
import com.overclocked.launcher.ui.components.StatsStrip
import com.overclocked.launcher.ui.components.widgetGridRowForDropY
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * The ONE home screen (v0.1.12). The three home styles are gone as
 * a setting — Showroom / Now Playing / Essential no longer pick a
 * layout. Instead there is a single unified home and the styles'
 * signature elements live on as widgets in the same free-placement
 * flow: the "Jump back in" card (Showroom), the
 * hero card (Now Playing, already a widget since v0.1.8) and the
 * clock + big tiles (Essential, CLOCK widget + pinned row). Users
 * coming from a style get the matching widgets pre-placed by the
 * one-time migration in the repository, and can move, resize or
 * remove any of them like any other widget.
 *
 * Layout, top to bottom: stats strip, drive-mode card (top or
 * bottom, per its own toggle), the widgets flow. The greeting
 * lives in the pinned top bar now (v0.2.0, item 14). Everything
 * else is the v0.1.11 behavior: the same standard free-placement
 * grid, the same drag detector, the same edit mode.
 *
 * v0.2.2, item 26: the pinned row is GONE — pinned apps are APP
 * widgets in the same widgets flow (see [mergePinnedIntoFlow]),
 * so the home is one grid with no reserved section: any tile can
 * sit at any cell, including row 0, directly under the stats
 * strip. (The strip itself is still a separate fixed section
 * above the flow — folding it into the flow needs the strip's
 * state in MainActivity / Common.kt, so the literal very top of
 * the screen is still the strip's zone; see the report for bug 26.)
 *
 * Drag (v0.1.12): two fixes for "moving still feels off". First,
 * the column scrolls WHILE a tile is picked up but not actively
 * being dragged — before, scroll was off for the whole of edit
 * mode, so a spot below the fold could not be reached at all.
 * Second, edge auto-scroll: hold a dragged tile near the top or
 * bottom edge and the content scrolls under it (with compensation,
 * so the tile stays under the finger), so any free cell on the
 * grid is reachable in one drag.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedHomeScreen(
    games: List<GameEntry>,
    pinnedItems: List<PinnedItem>,
    widgets: List<HomeWidget>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    jumpBackInGame: GameEntry? = null,
    jumpBackInRanked: List<GameEntry> = emptyList(),
    onOpenGameDetails: (GameEntry) -> Unit = {},
    driveModeUi: DriveModeUi,
    statsStripVisible: Boolean = true,
    hiddenStats: Set<String> = emptySet(),
    statSizes: Map<String, TileSize> = emptyMap(),
    statOrder: List<String> = listOf("storage", "games"),
    batterySamples: List<com.overclocked.launcher.data.BatterySample> = emptyList(),
    driveModeCompact: Boolean = false,
    driveModeVisible: Boolean = true,
    driveModeSize: TileSize = TileSize(1f, 64f),
    driveModeAtTop: Boolean = false,
    onToggleDriveModePosition: () -> Unit = {},
    editing: Boolean = false,
    editChromeFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onEditFrameFocused: (androidx.compose.ui.focus.FocusRequester) -> Unit = {},
    pickedUpWidgetId: String? = null,
    pickedUpPinned: String? = null,
    pickedUpStat: String? = null,
    pickedUpDriveMode: Boolean = false,
    onPickUpWidget: (HomeWidget) -> Unit = {},
    onDrop: () -> Unit = {},
    onRemoveWidget: (HomeWidget) -> Unit = {},
    onMoveWidget: (HomeWidget, Int, Int) -> Unit = { _, _, _ -> },
    onResizeWidget: (HomeWidget, TileSize) -> Unit = { _, _ -> },
    onAddWidget: () -> Unit = {},
    onPickUpPinned: (PinnedItem) -> Unit = {},
    onRemovePinned: (PinnedItem) -> Unit = {},
    onMovePinned: (PinnedItem, Int, Int) -> Unit = { _, _, _ -> },
    onResizePinned: (PinnedItem, TileSize) -> Unit = { _, _ -> },
    onPickUpStat: (String) -> Unit = {},
    onTapStat: (String) -> Unit = {},
    // 0.5.6: pass-through for the Updates home widget.
    updateState: com.overclocked.launcher.data.AppUpdate.UpdateState =
        com.overclocked.launcher.data.AppUpdate.UpdateState(),
    onTapUpdates: () -> Unit = {},
    // 0.5.6: pass-through for the Recent captures widget's
    // photo-access request.
    onRequestMediaPermission: () -> Unit = {},
    // 0.5.6: pass-throughs for the next-unlock widget's tap and
    // the Pick for me widget's persisted draw / reroll.
    onOpenAchievements: (String?) -> Unit = {},
    onRetargetWidget: (HomeWidget, String, String) -> Unit = { _, _, _ -> },
    onChangePhotoWidget: (HomeWidget) -> Unit = {},
    // Home refresh (Dec 19, 2026): pass-through of the shared
    // milestone evaluation for the Next unlock widget's
    // milestones source.
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    // Phase 6: pass-through for the per-game widget's
    // milestones source (Comeback Kid earned per game).
    comebackGameIds: Set<String> = emptySet(),
    onRemoveStat: (String) -> Unit = {},
    onResizeStat: (String, TileSize) -> Unit = { _, _ -> },
    onMoveStat: (String, Int) -> Unit = { _, _ -> },
    statGridCols: Map<String, Int> = emptyMap(),
    onPickUpDriveMode: () -> Unit = {},
    onRemoveDriveMode: () -> Unit = {},
    onToggleDriveModeCompact: () -> Unit = {},
    onResizeDriveMode: (TileSize) -> Unit = {},
    onLaunchApp: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressEmpty: () -> Unit = {},
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(), // v0.2.3, bug 41
    gameIconArtwork: Map<String, String> = emptyMap(), // Pick for me Small face
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    onRetargetHero: (HomeWidget) -> Unit = {},
    onOpenQuickSettings: () -> Unit = {},
    quickSettingsToggles: List<String> = com.overclocked.launcher.data.QuickSettingsToggleDefaults.ALL.toList(),
    bottomClearance: Dp = 0.dp,
    /** Render-test hook: start scrolled to the last row, above the dock. */
    previewScrollToEnd: Boolean = false,
    /**
     * Pages / Scroll right are fixed-height: the page must not
     * vertical-scroll (Chris, Dec 11 — the canvas kept scrolling
     * down and bugging out in those modes). Scroll down keeps the
     * original scrolling column exactly as-is.
     */
    verticalScrollEnabled: Boolean = true,
    dockHidden: Boolean = false,
    onStatToWidget: (String, Int, Int) -> Unit = { _, _, _ -> },
    onWidgetEscapeAbove: (HomeWidget) -> Unit = {},
    // v0.2.3, bug 46: the floating add-widget button sits opposite
    // the dock (dock RIGHT → left, LEFT → right, CENTER → left).
    dockPosition: DockPosition = DockPosition.LEFT,
    // v0.2.3, bug 48: called when the floating button takes focus, so
    // a stale focused item can't open its Y menu from there.
    onFloatingButtonFocused: () -> Unit = {},
    // v0.2.3, bug 48: pass-through of focused-tile reports.
    onFocusedItem: (com.overclocked.launcher.ui.components.FocusedHomeItem?) -> Unit = {},
    // Home refresh (Dec 19): A-on-widget detail + Quick
    // toggles chooser tick, threaded to the widgets section.
    onOpenWidgetDetail: (HomeWidget) -> Unit = {},
    quickTogglesPickerTick: Int = 0,
    // Dock focus rescue: lets MainActivity request focus into the
    // home content group directly when spatial search up from the
    // dock finds nothing (sparse free-placement grid), so stick-up
    // can never trap focus in the dock.
    contentFocusRequester: FocusRequester? = null,
    // R3 hotfix: registration passthrough for the widgets
    // section's primary-targeted entry claim and grid
    // directional handler (see HomeWidgetsSection).
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    onRegisterDirectionHandler: (((FocusDirection) -> Boolean)?) -> Unit = {},
    onRegisterEditFallback: ((() -> Boolean)?) -> Unit = {},
    // Bug 17: tile to re-focus when the section (re)composes
    // after a tab round-trip — the origin tile, restored.
    restoreTileId: String? = null,
    // Scroll right continuous canvas: one wide column instead of
    // a screen-width page. gridColumns grows past 12 and the
    // column takes the full canvas width; cell size, spacing and
    // the 20dp edge padding are unchanged, so tiles sit adjacent
    // across the old page seams with normal tile spacing.
    gridColumns: Int = HOME_GRID_COLUMNS,
    canvasWidth: Dp? = null,
    isPageSettled: Boolean = LocalHomePageSettled.current,
    carriedTileIds: Set<String> = emptySet(),
    onStepPage: ((step: Int, currentRow: Int, spanCols: Int, spanRows: Int, maxRowCount: Int) -> Unit)? = null,
    onHorizontalMoveTarget: ((leftPx: Float, rightPx: Float, seq: Int) -> Unit)? = null,
    externalVerticalScrollState: ScrollState? = null,
    modifier: Modifier = Modifier
) {
    // Drop geometry (v0.1.7, item 7): section tops in root coordinates,
    // so a tile dragged out of its row resolves to a slot in the
    // widgets flow.
    val density = LocalDensity.current
    var stripTopY by remember { mutableStateOf(0f) }
    var stripBottomY by remember { mutableStateOf(0f) }
    var widgetsTopY by remember { mutableStateOf(0f) }
    var widgetsPositioned by remember { mutableStateOf(false) }
    // Square cells (Note 16): the row height is the cell width,
    // measured from the real column width inside BoxWithConstraints
    // below (grid width = viewport minus the 20dp side padding).
    var gridCellPx by remember { mutableStateOf(1f) }
    fun widgetRowForDropY(dropY: Float): Int {
        // v0.2.1, item 21 (verified, no change needed):
        // widgetGridRowForDropY clamps the row to >= 0, so a stat
        // dropped above the widgets section lands in row 0 instead
        // of producing a negative gridRow that would render clipped
        // / overlapping.
        return widgetGridRowForDropY(
            dropY = dropY,
            sectionTopY = widgetsTopY,
            rowHeightPx = gridCellPx.coerceAtLeast(1f)
        )
    }
    // Note 3 (Dec 19) stick/D-pad tuning: a held stick fires
    // directional repeats far faster than focus can settle, which
    // read as overshoot/hunting across the grid. Directional
    // REPEATS are rate-limited to one accepted move per 110ms;
    // first presses (repeatCount 0) always pass, so single D-pad
    // taps stay instant and a held stick still traverses — just
    // at a pace the eye can follow. Edit mode has its own
    // deterministic frame navigation and is exempt.
    var lastDirectionalMoveMs by remember { mutableStateOf(0L) }

    // Drag auto-scroll (v0.1.12): the shared state the frames report
    // the finger into and the loop below scrolls from.
    val autoScroll = remember { DragAutoScrollState() }
    // A tile is "being dragged" from pickup to drop. While one is
    // picked up the column scroll is OFF (the drag owns the finger);
    // while editing with nothing picked up it stays ON, so the user
    // can scroll to the spot they want before grabbing a tile — the
    // old always-off-in-edit-mode scroll is what made below-fold
    // spots unreachable.
    val dragInProgress = pickedUpWidgetId != null || pickedUpPinned != null ||
        pickedUpStat != null || pickedUpDriveMode
    // Drop resets the auto-scroll state (compensation + finger).
    val handleDrop: () -> Unit = {
        autoScroll.reset()
        onDrop()
    }

    // v0.2.2, item 26: the one home grid. The stored pinned apps are
    // merged into the widgets flow as APP widgets (see
    // [mergePinnedIntoFlow]) — the flow below renders that merged
    // list, so a pinned app drags, drops, resizes and sits at any
    // cell exactly like any other tile. Synthetic ids
    // ("pinned:<package>") route a merged tile's callbacks back to
    // the pinned handlers; real widgets keep the widget handlers.
    val displayWidgets = remember(widgets, pinnedItems, gridColumns, pickedUpPinned) {
        mergePinnedIntoFlow(widgets, pinnedItems, gridColumns, pickedUpPinned)
    }
    val pinnedById = remember(pinnedItems) {
        pinnedItems.associateBy { "pinned:${it.packageName}" }
    }
    val onPickUpWidgetInFlow: (HomeWidget) -> Unit = { widget ->
        val pinned = pinnedById[widget.id]
        if (pinned != null) onPickUpPinned(pinned) else onPickUpWidget(widget)
    }
    val onRemoveWidgetInFlow: (HomeWidget) -> Unit = { widget ->
        val pinned = pinnedById[widget.id]
        if (pinned != null) onRemovePinned(pinned) else onRemoveWidget(widget)
    }
    val onResizeWidgetInFlow: (HomeWidget, TileSize) -> Unit = { widget, size ->
        val pinned = pinnedById[widget.id]
        if (pinned != null) onResizePinned(pinned, size) else onResizeWidget(widget, size)
    }
    // LauncherRepository.moveHomeWidgetToGrid and movePinnedItemToGrid
    // execute cross-list swaps and de-overlap atomically in one DataStore edit.
    val onMoveWidgetInFlow: (HomeWidget, Int, Int) -> Unit = { widget, col, row ->
        val pinned = pinnedById[widget.id]
        if (pinned != null) onMovePinned(pinned, col, row) else onMoveWidget(widget, col, row)
    }
    // v0.2.2, item 26: a STAT widget returns to the strip only when
    // dragged clear up ONTO the strip itself — its top edge above
    // the strip's bottom edge, in this flow's local coordinates.
    // Null when the strip is hidden or not measured yet, so nothing
    // escapes. (The old -24dp-above-the-flow threshold is gone: it
    // yanked a STAT out of the flow whenever a drag to row 0
    // overshot a little, which is what made the top of the flow
    // feel locked. The threshold is scroll-invariant — both Y's
    // shift together when the column scrolls.)
    val statEscapeAboveLocalYPx: Float? =
        if (statsStripVisible && stripBottomY > 0f && widgetsTopY > 0f) {
            stripBottomY - widgetsTopY
        } else null

    // Dock auto-hide (v0.1.7, item 6): while the dock is hidden the
    // sections spread a little into the freed space, and settle back
    // when the dock returns.
    val gapBoost by animateDpAsState(
        targetValue = if (dockHidden) 8.dp else 0.dp, label = "dockGapBoost"
    )
    var viewportTopY by remember { mutableStateOf(0f) }
    var controllerMoveSeq by remember { mutableIntStateOf(0) }
    var lastControllerMove by remember { mutableStateOf<ControllerMoveBounds?>(null) }
    LaunchedEffect(dragInProgress, editing) {
        if (!dragInProgress || !editing) {
            lastControllerMove = null
        }
    }
    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { viewportTopY = it.boundsInRoot().top }
    ) {
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        // Fixed-height modes: drag drops clamp to the rows that
        // fit the page, same bound the add-widget preview uses —
        // a tile can never be dropped into the clipped zone.
        // Bug 12 (Dec 20): fixed-height metrics derive the cell
        // from both constraints so the full 12×6 fits; the grid
        // section renders at that cell and centers horizontally.
        val fixedGridMetrics = if (!verticalScrollEnabled) {
            com.overclocked.launcher.data.homeGridMetrics(
                viewportWidthDp = maxWidth.value,
                viewportHeightDp = maxHeight.value,
                statsStripVisible = statsStripVisible,
                statSizes = statSizes,
                hiddenStats = hiddenStats,
                statOrder = statOrder,
                driveModeVisible = driveModeVisible,
                driveModeAtTop = driveModeAtTop,
                driveModeSize = driveModeSize,
                bottomClearanceDp = bottomClearance.value,
                dockHidden = dockHidden,
                fixedHeight = true
            )
        } else null
        val maxGridRow = fixedGridMetrics?.rowCapacity ?: Int.MAX_VALUE
        val measuredCellPx = fixedGridMetrics?.let {
            with(density) { it.cellWidthDp.dp.toPx() }
        } ?: with(density) { ((maxWidth - 40.dp) / gridColumns).toPx() }
            .coerceAtLeast(1f)
        SideEffect { gridCellPx = measuredCellPx }
        // A large initial value is clamped to the real max once the
        // column is measured, so Paparazzi can show the last row
        // without waiting on a LaunchedEffect.
        val scrollState = externalVerticalScrollState ?: rememberScrollState(if (previewScrollToEnd) 100_000 else 0)
        // Controller move-in-place viewport tracking (SCROLL_DOWN):
        // smoothly scrolls the column when a picked-up tile moves near
        // or past the top/bottom edges of the viewport.
        LaunchedEffect(lastControllerMove, scrollState.maxValue, verticalScrollEnabled, widgetsPositioned) {
            val move = lastControllerMove ?: return@LaunchedEffect
            if (!verticalScrollEnabled || viewportHeightPx <= 0f || !widgetsPositioned) return@LaunchedEffect
            val widgetsOffsetInScroll = (widgetsTopY - viewportTopY) + scrollState.value
            val tileTopInScroll = widgetsOffsetInScroll + move.row * measuredCellPx
            val tileBottomInScroll = widgetsOffsetInScroll + (move.row + move.spanRows) * measuredCellPx
            val tileHeight = (tileBottomInScroll - tileTopInScroll).coerceAtLeast(0f)
            val topMarginPx = with(density) { 24.dp.toPx() }
            val bottomMarginPx = with(density) { maxOf(bottomClearance.value + 16f, 84f).dp.toPx() }
            val availHeight = (viewportHeightPx - topMarginPx - bottomMarginPx).coerceAtLeast(0f)
            val visibleTop = scrollState.value + topMarginPx
            val visibleBottom = scrollState.value + viewportHeightPx - bottomMarginPx
            val desired = when {
                tileHeight >= availHeight ->
                    (tileTopInScroll - topMarginPx).roundToInt().coerceIn(0, scrollState.maxValue)
                tileBottomInScroll > visibleBottom ->
                    (tileBottomInScroll - (viewportHeightPx - bottomMarginPx)).roundToInt()
                        .coerceIn(0, scrollState.maxValue)
                tileTopInScroll < visibleTop ->
                    (tileTopInScroll - topMarginPx).roundToInt().coerceIn(0, scrollState.maxValue)
                else -> scrollState.value
            }
            if (desired != scrollState.value) {
                scrollState.animateScrollTo(
                    desired,
                    animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
                )
            }
        }
        // Edge auto-scroll (v0.1.12): while a drag is in progress,
        // hold the tile near the top or bottom edge and the column
        // scrolls under it. The scrolled distance is banked into
        // the compensation, so frames keep the tile under the
        // finger and the drop math still lands in the right cell.
        LaunchedEffect(dragInProgress, verticalScrollEnabled) {
            if (!dragInProgress || !verticalScrollEnabled) return@LaunchedEffect
            val edgePx = with(density) { 96.dp.toPx() }
            val stepPx = with(density) { 14.dp.toPx() }
            while (true) {
                delay(16)
                val rootY = autoScroll.fingerRootY ?: continue
                val viewportY = rootY - scrollState.value
                val before = scrollState.value
                // (scrollTo clamps to the scroll range, so the top
                // and bottom edges stop cleanly instead of overshooting.)
                when {
                    viewportY < edgePx -> scrollState.scrollTo((scrollState.value - stepPx).roundToInt())
                    viewportY > viewportHeightPx - edgePx -> scrollState.scrollTo((scrollState.value + stepPx).roundToInt())
                    else -> continue
                }
                autoScroll.compensationPx += scrollState.value - before
            }
        }
        Column(
            modifier = Modifier
                .then(
                    if (canvasWidth != null) Modifier.width(canvasWidth).fillMaxHeight()
                    else Modifier.fillMaxSize()
                )
                // Dock focus rescue: the content is one focus group
                // MainActivity can request into directly (see
                // contentFocusRequester). Directional search into
                // and out of the group is unchanged — it still
                // lands on the nearest tile.
                .then(
                    if (contentFocusRequester != null) {
                        Modifier.focusRequester(contentFocusRequester).focusGroup()
                    } else Modifier
                )
                // Fixed-height modes get no scrollable at all (not
                // just a disabled one): a disabled scrollable still
                // lets focus bring-into-view drag the page down.
                .then(
                    if (verticalScrollEnabled) {
                        // Touch drag owns the finger, so user scroll
                        // stays off while a finger is down. Controller
                        // pickup keeps the scrollable enabled: a
                        // disabled scrollable dropped animateScrollTo
                        // on device, so the viewport never followed
                        // the picked-up tile.
                        Modifier.verticalScroll(
                            scrollState,
                            enabled = autoScroll.fingerRootY == null,
                        )
                    } else Modifier.clipToBounds()
                )
                // Note 6 (Dec 19): the top inset is trimmed to
                // HOME_TOP_PADDING_DP so the first row rests at
                // the higher limit (in the pinned top bar's
                // scrim fade, per Chris's scrolled-up shot) in
                // scroll AND page modes, gaining vertical room;
                // edit mode's bottom bar keeps its own bottom
                // padding/clearance below.
                .onPreviewKeyEvent { event ->
                    if (editing || event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    val code = event.nativeKeyEvent.keyCode
                    val directional = code == android.view.KeyEvent.KEYCODE_DPAD_LEFT ||
                        code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ||
                        code == android.view.KeyEvent.KEYCODE_DPAD_UP ||
                        code == android.view.KeyEvent.KEYCODE_DPAD_DOWN
                    if (!directional || event.nativeKeyEvent.repeatCount == 0) {
                        if (directional) lastDirectionalMoveMs = event.nativeKeyEvent.eventTime
                        return@onPreviewKeyEvent false
                    }
                    if (event.nativeKeyEvent.eventTime - lastDirectionalMoveMs < 110L) {
                        true // swallow the too-fast repeat
                    } else {
                        lastDirectionalMoveMs = event.nativeKeyEvent.eventTime
                        false
                    }
                }
                .padding(start = 20.dp, end = 20.dp, top = HOME_TOP_PADDING_DP.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp + gapBoost) // v0.2.3, bug 44
        ) {
            // v0.2.0, item 14: the "Hello, [name]" greeting lives in
            // the pinned top bar now (MainActivity) — it no longer
            // renders here in the scrolling home content. The bar
            // greeting keeps the long-press → add-widget affordance.

            // Stats strip — front and center, standard on the home screen.
            if (statsStripVisible) {
                StatsStrip(
                    gamesCount = games.size,
                    hiddenStats = hiddenStats,
                    statSizes = statSizes,
                    statOrder = statOrder,
                    statGridCols = statGridCols,
                    batterySamples = batterySamples,
                    editing = editing,
                    pickedUpStat = pickedUpStat,
                    onLongPressStat = onPickUpStat,
                    onTapStat = onTapStat,
                    onFocusedItem = onFocusedItem,
                    onRemoveStat = onRemoveStat,
                    onResizeStat = onResizeStat,
                    onMoveStat = onMoveStat,
                    onDrop = handleDrop,
                    onDropStatOutside = { key, gridCol, bottomEdgePx ->
                        onStatToWidget(key, gridCol, widgetRowForDropY(stripTopY + bottomEdgePx))
                    },
                    onDragFingerY = { localY -> autoScroll.fingerRootY = stripTopY + localY },
                    dragScrollCompPx = autoScroll.compensationPx,
                    // Continuous canvas: the strip keeps one
                    // page's width at the canvas start instead of
                    // stretching across the whole canvas.
                    modifier = Modifier
                        .then(
                            if (canvasWidth != null) {
                                Modifier.width((canvasWidth - 40.dp) * HOME_GRID_COLUMNS / gridColumns)
                            } else Modifier
                        )
                        .onGloballyPositioned {
                        stripTopY = it.boundsInRoot().top
                        stripBottomY = it.boundsInRoot().bottom
                    }
                )
                // v0.3.0: one gap between the stats and the widgets, not two.
                if (driveModeVisible && driveModeAtTop) Spacer(modifier = Modifier.height(16.dp))
            }

            // Drive-mode card at the top (v0.1.8, item 13): when the user
            // moves it up top in edit mode it lives right under the stats
            // strip instead of at the bottom.
            if (driveModeVisible && driveModeAtTop) {
                Spacer(modifier = Modifier.height(16.dp))
                DriveModeCard(
                    ui = driveModeUi,
                    compact = driveModeCompact,
                    size = driveModeSize,
                    editing = editing,
                    pickedUp = pickedUpDriveMode,
                    onLongPress = onPickUpDriveMode,
                    onRemove = onRemoveDriveMode,
                    onToggleCompact = onToggleDriveModeCompact,
                    onResize = onResizeDriveMode,
                    onDrop = handleDrop,
                    onFocusedItem = onFocusedItem,
                    modifier = if (canvasWidth != null) {
                        Modifier.width((canvasWidth - 40.dp) * HOME_GRID_COLUMNS / gridColumns)
                    } else Modifier
                )
            }

            // The user's own widgets — the jump-back-in card, hero,
            // clock, photo, pinned game/app, playtime and
            // more, added from the add-widgets picker — plus the
            // pinned apps, which are APP widgets in this same flow
            // since v0.2.2, item 26 (no pinned section any more).
            // Always mount the section (even on an empty Home or
            // blank page) so its empty grid cells stay focusable
            // and reachable via D-pad.
            // Bug 12: 8dp (was 16) — raised top limit.
            Spacer(modifier = Modifier.height(8.dp))
            HomeWidgetsSection(
                onFocusedItem = onFocusedItem, // v0.2.3, bug 48
                onOpenWidgetDetail = onOpenWidgetDetail,
                quickTogglesPickerTick = quickTogglesPickerTick,
                widgets = displayWidgets,
                games = games,
                apps = apps,
                playtime = playtime,
                jumpBackInGame = jumpBackInGame,
                jumpBackInRanked = jumpBackInRanked,
                onOpenGameDetails = onOpenGameDetails,
                onLaunchApp = onLaunchApp,
                onLaunchGame = onLaunchGame,
                editing = editing,
                chromeFocusRequester = editChromeFocusRequester,
                onFrameFocused = onEditFrameFocused,
                pickedUpId = pickedUpWidgetId
                    ?: pickedUpPinned?.let { "pinned:$it" },
                externalPickup = pickedUpStat != null || pickedUpDriveMode,
                onPickUp = onPickUpWidgetInFlow,
                onDrop = handleDrop,
                onRemoveWidget = onRemoveWidgetInFlow,
                onMoveWidget = onMoveWidgetInFlow,
                onResizeWidget = onResizeWidgetInFlow,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork, // v0.2.3, bug 41
                gameIconArtwork = gameIconArtwork,
                gameArtworkFit = gameArtworkFit,
                onRetargetHero = onRetargetHero,
                onOpenQuickSettings = onOpenQuickSettings,
                driveModeUi = driveModeUi,
                driveModeCompact = driveModeCompact,
                quickSettingsToggles = quickSettingsToggles,
                batterySamples = batterySamples,
                onTapStat = onTapStat,
                updateState = updateState,
                onTapUpdates = onTapUpdates,
                onRequestMediaPermission = onRequestMediaPermission,
                onOpenAchievements = onOpenAchievements,
                onRetargetWidget = onRetargetWidget,
                onChangePhotoWidget = onChangePhotoWidget,
                milestoneStates = milestoneStates,
                comebackGameIds = comebackGameIds,
                onWidgetEscapeAbove = onWidgetEscapeAbove,
                statEscapeAboveLocalYPx = statEscapeAboveLocalYPx,
                onDragFingerY = { localY -> autoScroll.fingerRootY = widgetsTopY + localY },
                dragScrollCompPx = autoScroll.compensationPx,
                gridColumns = gridColumns,
                maxGridRow = maxGridRow,
                fixedCellDp = fixedGridMetrics?.cellWidthDp,
                restoreTileId = restoreTileId,
                onRegisterEntryClaim = onRegisterEntryClaim,
                onRegisterDirectionHandler = onRegisterDirectionHandler,
                onRegisterEditFallback = onRegisterEditFallback,
                isPageSettled = isPageSettled,
                carriedTileIds = carriedTileIds,
                onControllerMoveTarget = { col, row, spanCols, spanRows ->
                    autoScroll.reset()
                    val seq = ++controllerMoveSeq
                    lastControllerMove = ControllerMoveBounds(col, row, spanCols, spanRows, seq)
                    if (!verticalScrollEnabled && canvasWidth != null) {
                        val startPadPx = with(density) { 20.dp.toPx() }
                        val sectionAvailPx = with(density) { (canvasWidth - 40.dp).toPx() }
                        val gridWidthPx = measuredCellPx * gridColumns
                        val gridLeftPx = ((sectionAvailPx - gridWidthPx) / 2f).coerceAtLeast(0f)
                        val leftPx = startPadPx + gridLeftPx + col * measuredCellPx
                        val rightPx = startPadPx + gridLeftPx + (col + spanCols) * measuredCellPx
                        onHorizontalMoveTarget?.invoke(leftPx, rightPx, seq)
                    }
                },
                onStepPage = onStepPage?.let { cb ->
                    { step, currentRow, spanCols, spanRows ->
                        cb(step, currentRow, spanCols, spanRows, maxGridRow)
                    }
                },
                modifier = Modifier.onGloballyPositioned {
                    widgetsTopY = it.boundsInRoot().top
                    widgetsPositioned = true
                }
            )

            if (driveModeVisible && !driveModeAtTop) {
                Spacer(modifier = Modifier.height(16.dp))
                DriveModeCard(
                    ui = driveModeUi,
                    compact = driveModeCompact,
                    size = driveModeSize,
                    editing = editing,
                    pickedUp = pickedUpDriveMode,
                    onLongPress = onPickUpDriveMode,
                    onRemove = onRemoveDriveMode,
                    onToggleCompact = onToggleDriveModeCompact,
                    onResize = onResizeDriveMode,
                    onDrop = handleDrop,
                    onFocusedItem = onFocusedItem,
                    modifier = if (canvasWidth != null) {
                        Modifier.width((canvasWidth - 40.dp) * HOME_GRID_COLUMNS / gridColumns)
                    } else Modifier
                )
            }
            // Long-press empty space at the bottom of the home screen opens
            // the add-widget / edit-home menu (v0.1.5, item 4).
            // v0.1.7, item 6: this spacer must NOT be focusable — the old
            // combinedClickable created a phantom focus stop at the bottom
            // of the screen that swallowed stick-down navigation before it
            // could ever reach the minimized dock strip. Long-press still
            // works by touch via detectTapGestures; no focus node is made.
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusable(false)
                    .pointerInput(Unit) {
                        detectTapGestures(onLongPress = { onLongPressEmpty() })
                    }
            )
            // Clearance so the last content scrolls above the floating dock.
            Spacer(modifier = Modifier.height(bottomClearance))
        }
        // v0.3.1: the floating add-widget (hamburger) button is gone. Y opens the
        // add-widget picker, and the Y menu on a focused tile has Add widget too.
    }
}

/**
 * v0.2.2, item 26: merge the stored pinned apps into the widgets
 * flow as APP widgets, so the home is ONE grid with no pinned
 * section. A pinned app renders as an APP widget card (kicker +
 * label) and drags, drops, resizes and sits at any cell exactly
 * like any other tile — including row 0, directly under the stats
 * strip. The stored lists stay separate (the repository still
 * keeps pinned apps apart from widgets); only the rendering — and
 * the drag/drop that acts on it — is unified.
 *
 * Synthetic ids ("pinned:<package>") mark the merged tiles so
 * [UnifiedHomeScreen] routes their callbacks back to the pinned
 * handlers. Real widget ids are UUIDs, so the prefix can never
 * collide with one.
 *
 * The two lists used independent grids before v0.2.2 — both put
 * tiles on row 0 — so a pinned app's stored cell can collide with
 * a widget's cell. A colliding (or never-placed) pinned app keeps
 * its stored cell when that cell is free in the shared grid and
 * otherwise scans row-major from there for the first free cell,
 * exactly like the repository's placeTiles. The resolved cell is
 * what renders AND what a drag starts from, so the display is
 * always overlap-free; the stored cell only corrects itself the
 * next time that tile is moved. Non-colliding tiles keep their
 * stored cell untouched, so an existing saved layout looks the
 * same — the pinned apps just share the flow now.
 */
private data class ControllerMoveBounds(
    val col: Int,
    val row: Int,
    val spanCols: Int,
    val spanRows: Int,
    val seq: Int
)

private fun mergePinnedIntoFlow(
    widgets: List<HomeWidget>,
    pinnedItems: List<PinnedItem>,
    gridColumns: Int = HOME_GRID_COLUMNS,
    pickedUpPinned: String? = null
): List<HomeWidget> {
    // Widget display cells, derived exactly like
    // HomeWidgetsSection's `placed`: the stored cell, or — for a
    // tile placed before the grid existed — col 0, stacked rows.
    val occupied = mutableSetOf<Pair<Int, Int>>()
    fun occupy(col: Int, row: Int, spanCols: Int, spanRows: Int) {
        for (c in col until col + spanCols) {
            for (r in row until row + spanRows) occupied += c to r
        }
    }
    var cursorRow = 0
    widgets.sortedBy { it.position }.forEach { widget ->
        val cell = if (widget.gridCol >= 0 && widget.gridRow >= 0) {
            widget.gridCol to widget.gridRow
        } else {
            0 to cursorRow
        }
        occupy(cell.first, cell.second, widget.size.spanCols(), widget.size.gridRows())
        cursorRow = cell.second + widget.size.gridRows() + 1
    }
    val pinnedWidgets = pinnedItems.sortedBy { it.position }.map { item ->
        val span = item.size.spanCols()
        val spanRows = item.size.gridRows()
        val stored = if (item.gridCol >= 0 && item.gridRow >= 0) {
            item.gridCol to item.gridRow
        } else {
            0 to 0
        }
        val cell = if (
            item.packageName == pickedUpPinned ||
            footprintFree(stored.first, stored.second, span, spanRows, occupied, gridColumns)
        ) {
            stored
        } else {
            firstFreeCell(stored.first, stored.second, span, spanRows, occupied, gridColumns)
        }
        occupy(cell.first, cell.second, span, spanRows)
        HomeWidget(
            id = "pinned:${item.packageName}",
            type = HomeWidgetType.APP,
            label = item.label,
            target = item.packageName,
            position = widgets.size + item.position,
            size = item.size,
            gridCol = cell.first,
            gridRow = cell.second
        )
    }
    return widgets + pinnedWidgets
}

/** Whether a footprint fits at (col, row) without covering an occupied cell. */
private fun footprintFree(
    col: Int, row: Int, spanCols: Int, spanRows: Int,
    occupied: Set<Pair<Int, Int>>,
    gridColumns: Int = HOME_GRID_COLUMNS
): Boolean {
    if (col < 0 || row < 0 || col + spanCols > gridColumns) return false
    for (c in col until col + spanCols) {
        for (r in row until row + spanRows) {
            if ((c to r) in occupied) return false
        }
    }
    return true
}

/**
 * First free cell for a footprint, scanning row-major from
 * (startCol, startRow) — the first row starts at startCol, later
 * rows from col 0 — mirroring the repository's placeTiles. Falls
 * back to appending below everything, so it always returns a cell.
 */
private fun firstFreeCell(
    startCol: Int, startRow: Int, spanCols: Int, spanRows: Int,
    occupied: Set<Pair<Int, Int>>,
    gridColumns: Int = HOME_GRID_COLUMNS
): Pair<Int, Int> {
    var r = startRow
    while (r < startRow + 256) {
        var c = if (r == startRow) startCol else 0
        while (c + spanCols <= gridColumns) {
            if (footprintFree(c, r, spanCols, spanRows, occupied, gridColumns)) return c to r
            c++
        }
        r++
    }
    val bottom = (occupied.maxOfOrNull { it.second } ?: -1) + 1
    return 0 to bottom
}
