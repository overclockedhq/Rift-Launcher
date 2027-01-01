@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.overclocked.launcher.ui.components

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable as foundationCombinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.CcStats
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.controlcenter.OdinControl
import com.overclocked.launcher.controlcenter.ThermalLevel
import com.overclocked.launcher.controlcenter.ThermalsTracker
import com.overclocked.launcher.controlcenter.batteryTempC
import com.overclocked.launcher.controlcenter.fanLabel
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.thermalLevel
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.EmulatorLiveState
import com.overclocked.launcher.data.InstalledEmulatorVersion
import com.overclocked.launcher.data.emulatorHasUpdate
import com.overclocked.launcher.data.latestComparableVersion
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.HOME_GRID_LEGACY_ROW_DP
import com.overclocked.launcher.data.effectiveForCell
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.cellRows
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.parseAchievementGameTarget
import com.overclocked.launcher.data.parsePhotoTarget
import com.overclocked.launcher.data.photoTarget
import com.overclocked.launcher.data.pointsRiftSource
import com.overclocked.launcher.data.RecentCaptures
import com.overclocked.launcher.data.resolvedFace
import com.overclocked.launcher.data.boxQuantized
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.foundation.BorderStroke
import com.overclocked.launcher.ui.theme.HomeGlassBorder
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import com.overclocked.launcher.ui.theme.themeBaseId
import com.overclocked.launcher.ui.theme.themeBorderColor
import com.overclocked.launcher.ui.theme.themeBorderWidth
import com.overclocked.launcher.ui.theme.themeDetailsLabel
import com.overclocked.launcher.ui.theme.themeJumpKicker
import com.overclocked.launcher.ui.theme.themePlayLabel
import com.overclocked.launcher.ui.theme.themeWidgetShape
import com.overclocked.launcher.ui.theme.HomeWidgetRadius
import com.overclocked.launcher.ui.theme.homeGlassBackground
import com.overclocked.launcher.ui.theme.homeGlassBorderOverlay
import com.overclocked.launcher.ui.theme.isGlassTheme
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The user's own home-screen widgets (v0.1.2) — this section replaces the
 * removed "Up Next" suggested-games list on Now Playing, and also renders
 * on Showroom and Essential. Clock, photo, pinned game, pinned app and
 * playtime widgets are added from the add-widgets picker; the list is
 * empty until the user adds something, in which case the section renders
 * nothing at all.
 *
 * v0.1.3 (items 2, 3, 6): long-pressing any widget picks it up and turns
 * on on-home edit mode — no separate Edit screen needed. While editing,
 * every widget shows a minus badge in its top corner (tap → confirmation
 * dialog before removing), move arrows underneath, and the picked-up
 * widget can be dragged up / down to move it (v0.1.9, item 3: the swap
 * happens live, the moment the tile crosses half a slot — the other
 * tiles shift aside under the finger). Widgets come back from the
 * add-widgets picker (edit-mode bar, empty-space long-press, or Y).
 *
 * v0.1.4: sizes are continuous, not S / M / L — every widget has a
 * freeform width (fraction of the home column) and height (dp), set by
 * dragging the corner handle that appears on the tile in edit mode.
 * The handle drag resizes; a body drag on the picked-up widget moves
 * it. The dragged size persists (same DataStore size the widget
 * already carries). Minimums keep content legible: a widget never
 * shrinks below a third of the column wide or 72dp tall (playtime
 * 120dp, so its rows still fit); maximum is the full column width.
 * Press highlights are clipped to each card's own rounded corners.
 *
 * v0.1.5: moving is FREE drag-and-drop with grid snap — the picked-up
 * widget follows the finger and snaps to the nearest slot on release.
 * The old up/down arrow buttons are gone entirely. Pinned GAME widgets
 * show their scraped artwork when they have it, and a QUICK_SETTINGS
 * widget renders the inline quick toggles (tap opens the full panel).
 */
/*
 * v0.2.3, bug 43 audit: no forced spans, pinned rows or per-type
 * reservations remain in this file, TileDrag.kt or ResizableTile.kt.
 * The STAT-only strip-return escape is the one per-type rule left (a
 * STAT can sit at row 0 freely; the escape only returns it to the
 * strip, the one allowed reserved zone).
 */
@OptIn(ExperimentalFoundationApi::class)
/** Last-focused key prefix for empty grid cells ("empty:col:row"), Bug 17 origin restore. */
internal const val EMPTY_CELL_PREFIX = "empty:"

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun HomeWidgetsSection(
    widgets: List<HomeWidget>,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    jumpBackInGame: GameEntry? = null,
    // Home refresh: the ranked most-recent list behind
    // jumpBackInGame (slot 1 == jumpBackInGame); the hero's
    // Large Also-recent rail reads the next four (Medium and
    // Small show no rail).
    jumpBackInRanked: List<GameEntry> = emptyList(),
    // Home refresh: the hero's Game details action — opens
    // the game's detail surface (MainActivity routes it to
    // the library detail).
    onOpenGameDetails: (GameEntry) -> Unit = {},
    onLaunchApp: (String) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    editing: Boolean = false,
    pickedUpId: String? = null,
    // Note 3 (Dec 19): a stat-strip or drive-mode pickup is in
    // flight outside this section. Widget frames stand down
    // (no first-frame auto-claim, no bystander heal) so the
    // grabbed strip/drive tile is the only focus claimant.
    externalPickup: Boolean = false,
    // Edit-mode focus (Dec 12 night): explicit grid navigation.
    // Compose focus search kept landing on the edit chrome pills
    // and the dock, which read as focus vanishing. Directions now
    // move frame-to-frame by grid geometry; Up from the top row
    // goes to the chrome via this requester.
    chromeFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onFrameFocused: (androidx.compose.ui.focus.FocusRequester) -> Unit = {},
    onPickUp: (HomeWidget) -> Unit = {},
    onDrop: () -> Unit = {},
    onRemoveWidget: (HomeWidget) -> Unit = {},
    // v0.1.10, item 4: the grid cell (column, row) the widget was
    // dropped on — never a packed-list position any more.
    onMoveWidget: (HomeWidget, Int, Int) -> Unit = { _, _, _ -> },
    onResizeWidget: (HomeWidget, TileSize) -> Unit = { _, _ -> },
    gameArtwork: Map<String, String> = emptyMap(),
    // v0.2.3, bug 41: hero-slot art for HERO widgets (falls back to icon).
    gameHeroArtwork: Map<String, String> = emptyMap(),
    // Scraped SteamGridDB icons (Pick for me Small face).
    gameIconArtwork: Map<String, String> = emptyMap(),
    // Per-tile artwork fit (v0.1.8, item 12b): Fill / Fit + zoom,
    // keyed by game id so each tile is tuned on its own.
    gameArtworkFit: Map<String, ArtworkFit> = emptyMap(),
    // Retarget a HERO widget to a different game (v0.1.8, item 12a):
    // the add-widget picker creates it for a game, and edit mode
    // offers "Change game" to pick another.
    onRetargetHero: (HomeWidget) -> Unit = {},
    onOpenQuickSettings: () -> Unit = {},
    // v0.3.1: the ClusterTune card as a free DRIVE_MODES widget.
    driveModeUi: DriveModeUi? = null,
    driveModeCompact: Boolean = false,
    quickSettingsToggles: List<String> = com.overclocked.launcher.data.QuickSettingsToggleDefaults.ALL.toList(),
    batterySamples: List<BatterySample> = emptyList(),
    onTapStat: (String) -> Unit = {},
    // 0.5.6: the Updates widget's Rift state + tap action (check /
    // open the update prompt), owned by MainActivity.
    updateState: AppUpdate.UpdateState = AppUpdate.UpdateState(),
    onTapUpdates: () -> Unit = {},
    // 0.5.6: the Recent captures widget's photo-access request,
    // owned by MainActivity (root-registered launcher, like the
    // Bluetooth permission).
    onRequestMediaPermission: () -> Unit = {},
    // 0.5.6: the next-unlock widget's tap — open the Achievements
    // tab (on the given game when there is one). MainActivity
    // routes signed-out taps to Settings instead.
    onOpenAchievements: (String?) -> Unit = {},
    // 0.5.6: persist a widget target change from inside the card
    // (the Pick for me widget's draw / reroll), via the same
    // retargetHomeWidget path the Today goal uses.
    onRetargetWidget: (HomeWidget, String, String) -> Unit = { _, _, _ -> },
    // Widget-conformance fix round: re-pick a Photo widget's
    // image. MainActivity owns the OpenDocument launcher and
    // retargets the widget when a photo lands; the card's
    // broken-photo state and the X panel both call this.
    onChangePhotoWidget: (HomeWidget) -> Unit = {},
    // Home refresh (Dec 19, 2026): the shared milestone
    // evaluation (MainActivity's one evaluate() feeds the
    // toasts, the library header, and the Milestones tab) —
    // the Next unlock widget's milestones source reads it, so
    // the widget always agrees with the tab.
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    // Phase 6: games that have earned Comeback Kid, so the
    // per-game widget's milestones source can show that badge
    // earned for the right game (Milestones.forGame extras).
    comebackGameIds: Set<String> = emptySet(),
    // v0.1.7, item 7 (v0.2.2, item 26: STAT only, and only when
    // dragged clear up ONTO the stats strip — see
    // [statEscapeAboveLocalYPx]): a STAT widget dragged up out of
    // this section converts back to the stats strip. APP widgets
    // no longer escape at all — the pinned row they used to
    // convert back to is gone.
    onWidgetEscapeAbove: (HomeWidget) -> Unit = {},
    // v0.2.2, item 26: the section-local Y above which a STAT
    // widget escapes to the strip (the strip's bottom edge in this
    // section's coordinates, from the home screen); null when the
    // strip is hidden or not measured yet, so nothing escapes.
    statEscapeAboveLocalYPx: Float? = null,
    // v0.1.12: drag auto-scroll — the dragged tile's center Y in px
    // below the section's top, reported live while dragging.
    onDragFingerY: (Float) -> Unit = {},
    // v0.1.12: drag auto-scroll compensation (see
    // DragAutoScrollState) — the distance the screen has scrolled
    // during this drag.
    dragScrollCompPx: Float = 0f,
    // v0.2.3, bug 48: GAME / HERO / APP / Jump-back-in tiles report
    // themselves here when they take focus (Y opens their menu).
    onFocusedItem: (FocusedHomeItem?) -> Unit = {},
    // Home refresh (Dec 19): A on a data widget opens its
    // detail panel (MainActivity owns the sheet); the tick
    // lets the Y menu open the Quick toggles chooser.
    onOpenWidgetDetail: (HomeWidget) -> Unit = {},
    quickTogglesPickerTick: Int = 0,
    // Scroll right renders one continuous canvas wider than one
    // page: the grid keeps the same cell width and just has more
    // columns. 6 (one page) everywhere else.
    gridColumns: Int = HOME_GRID_COLUMNS,
    maxGridRow: Int = Int.MAX_VALUE,
    // Bug 12 (Dec 20, 2026): in fixed-height modes six
    // square rows cannot fit with a width-only cell, so
    // the caller derives the cell from BOTH constraints
    // (Models.homeGridMetrics fixedHeight mode) and hands
    // it down here. Non-null: the grid uses this cell and
    // centers horizontally in the section. Null: the cell
    // derives from the section width, as before
    // (scroll-down unchanged).
    fixedCellDp: Float? = null,
    // Bug 17 (Dec 20, 2026): tab switches dispose this
    // section, so section-local focus memory cannot
    // restore the origin tile across a tab round-trip.
    // The caller passes the tile to restore; on first
    // composition with a non-null id the section claims
    // that tile's content focus (retry + log).
    restoreTileId: String? = null,
    // R3 hotfix (Dec 20, 2026): entry/direction claims land
    // on tile PRIMARY focusables (card / JBI Play), never on
    // focus-group containers — requesting focus on a group
    // whose enter is Default parks focus on the invisible
    // group node itself (the #173 Home regression). The
    // section registers its claim + directional handler
    // here; MainActivity's seed/watchdog/pages-landing and
    // the pager drive them.
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    onRegisterDirectionHandler: (((androidx.compose.ui.focus.FocusDirection) -> Boolean)?) -> Unit = {},
    onRegisterEditFallback: ((() -> Boolean)?) -> Unit = {},
    isPageSettled: Boolean = true,
    carriedTileIds: Set<String> = emptySet(),
    onControllerMoveTarget: (col: Int, row: Int, spanCols: Int, spanRows: Int) -> Unit = { _, _, _, _ -> },
    onStepPage: ((step: Int, currentRow: Int, spanCols: Int, spanRows: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // v0.3.4, item 4: widget text about 12% bigger (and one weight step
    // bolder, in the styles below), only inside home widgets.
    val widgetBaseDensity = LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalDensity provides androidx.compose.ui.unit.Density(widgetBaseDensity.density, widgetBaseDensity.fontScale * 1.12f)
    ) {
    // Effective grid cell per widget (v0.1.10, item 4): the stored
    // cell, or — for a widget placed before the grid existed — the
    // cell its old position implies, stacked in one column (col 0,
    // rows by height) exactly like the pre-grid layout. Gaps are
    // real: nothing is packed or renumbered here.
    val ordered = widgets.sortedBy { it.position }
    val placed = remember(ordered) {
        val cells = mutableMapOf<String, Pair<Int, Int>>()
        var cursorRow = 0
        ordered.forEach { widget ->
            val cell = if (widget.gridCol >= 0 && widget.gridRow >= 0) {
                widget.gridCol to widget.gridRow
            } else {
                0 to cursorRow
            }
            cells[widget.id] = cell
            cursorRow = cell.second + widget.size.gridRows() + 1
        }
        cells
    }
    val frameRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    // 0.5.6 item 1 instrumentation: which frame actually holds
    // focus right now, reported by each frame's onFocusChanged.
    // navigateFrom retries its focus request until this names the
    // target — the old single silent requestFocus() could lose to
    // a recomposition (the placed widget's cell change re-keys the
    // grid) and focus simply vanished.
    val focusedFrameId = remember { mutableStateOf<String?>(null) }
    // Fix round (Dec 19, 2026, Notes 12/22): focus capture for
    // the X options key. Every widget frame reports hasFocus
    // (gain AND loss) through [reportFrameFocus]; card-level
    // reports (a game pin, a Favorites chip, a JBI recent) go
    // through [reportFocusedItem], which remembers the more
    // specific item so a frame gain never overwrites it. A loss
    // is forwarded as a [focusLostItem] only while this section
    // still believes that widget holds focus, so X can never
    // act on a stale tile after focus leaves the grid.
    val lastFocusGainWidgetId = remember { mutableStateOf<String?>(null) }
    val specificFocusItem = remember { mutableStateOf<FocusedHomeItem?>(null) }
    // Bug 17 origin restore (Dec 20, 2026): the section
    // remembers where focus last lived — a tile id, or
    // an empty-cell key ("empty:col:row") — so closing a
    // sheet, re-entering from the dock, landing on a
    // page, or leaving edit mode returns to the tile
    // Chris came from instead of the group's first tile.
    // Content requesters live here (one per tile id) so
    // the group-enter and the restore claims can target
    // them; frames attach them to their content.
    val tileContentRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    // R3 hotfix: one PRIMARY requester per tile — attached
    // to the tile's real focusable stop (the card, or Jump
    // Back In's Play pill). All traversal/entry claims
    // target these, never the content group requester
    // above (a direct request on a group parks focus on
    // the group node itself; see HomeGridNav).
    val tilePrimaryRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    // R3 hotfix: which tile's primary currently holds
    // focus (null while focus sits on an inner control,
    // an empty cell, or outside the section). The
    // directional handler only claims presses from a
    // primary (or an empty cell, via focusedKeyNow) so
    // inner-control travel stays spatial.
    val focusedPrimaryId = remember { mutableStateOf<String?>(null) }
    val innerControlsTiles = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val emptyCellRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    val lastFocusedKey = remember { mutableStateOf<String?>(null) }
    val focusedKeyNow = remember { mutableStateOf<String?>(null) }
    fun noteFocusGain(key: String) {
        lastFocusedKey.value = key
        focusedKeyNow.value = key
    }
    val reportFocusedItem: (FocusedHomeItem?) -> Unit = { item ->
        if (item != null && item.widgetId?.startsWith(FOCUS_LOST_PREFIX) != true) {
            lastFocusGainWidgetId.value = item.widgetId
            specificFocusItem.value = item
            item.widgetId?.let { noteFocusGain(it) }
        }
        onFocusedItem(item)
    }
    fun reportFrameFocus(widgetId: String, hasFocus: Boolean) {
        if (hasFocus) {
            val prevSpecific = specificFocusItem.value
            lastFocusGainWidgetId.value = widgetId
            noteFocusGain(widgetId)
            if (prevSpecific?.widgetId != widgetId) {
                val item = FocusedHomeItem(widgetId = widgetId)
                specificFocusItem.value = item
                onFocusedItem(item)
            }
        } else if (lastFocusGainWidgetId.value == widgetId) {
            lastFocusGainWidgetId.value = null
            specificFocusItem.value = null
            if (focusedKeyNow.value == widgetId) focusedKeyNow.value = null
            onFocusedItem(focusLostItem(widgetId))
        }
    }
    val navScope = rememberCoroutineScope()
    val navRetryJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun navigateFrom(from: HomeWidget, dir: androidx.compose.ui.focus.FocusDirection) {
        val fromCell = placed[from.id] ?: (from.gridCol to from.gridRow)
        val fromCx = fromCell.first + from.size.spanCols() / 2f
        val fromCy = fromCell.second + from.size.gridRows() / 2f
        var best: HomeWidget? = null
        var bestScore = Float.MAX_VALUE
        for (cand in ordered) {
            if (cand.id == from.id) continue
            val cell = placed[cand.id] ?: (cand.gridCol to cand.gridRow)
            val dx = cell.first + cand.size.spanCols() / 2f - fromCx
            val dy = cell.second + cand.size.gridRows() / 2f - fromCy
            val primary: Float
            val secondary: Float
            when (dir) {
                androidx.compose.ui.focus.FocusDirection.Left -> { if (dx >= -0.01f) continue; primary = -dx; secondary = kotlin.math.abs(dy) }
                androidx.compose.ui.focus.FocusDirection.Right -> { if (dx <= 0.01f) continue; primary = dx; secondary = kotlin.math.abs(dy) }
                androidx.compose.ui.focus.FocusDirection.Up -> { if (dy >= -0.01f) continue; primary = -dy; secondary = kotlin.math.abs(dx) }
                androidx.compose.ui.focus.FocusDirection.Down -> { if (dy <= 0.01f) continue; primary = dy; secondary = kotlin.math.abs(dx) }
                else -> continue
            }
            val score = primary + 2f * secondary
            if (score < bestScore) { bestScore = score; best = cand }
        }
        val target = best
        val dirName = when (dir) {
            androidx.compose.ui.focus.FocusDirection.Left -> "Left"
            androidx.compose.ui.focus.FocusDirection.Right -> "Right"
            androidx.compose.ui.focus.FocusDirection.Up -> "Up"
            androidx.compose.ui.focus.FocusDirection.Down -> "Down"
            else -> "?"
        }
        if (target != null) {
            RiftEditFocus.log("nav ${from.id} $dirName -> ${target.id}")
            navRetryJob.value?.cancel()
            navRetryJob.value = navScope.launch {
                repeat(10) { attempt ->
                    if (focusedFrameId.value == target.id) {
                        RiftEditFocus.log("nav ok -> ${target.id} after $attempt tries")
                        return@launch
                    }
                    val ok = runCatching { frameRequesters[target.id]?.requestFocus() }.getOrNull()
                    if (attempt > 0) {
                        RiftEditFocus.log("nav retry $attempt -> ${target.id} req=$ok focused=${focusedFrameId.value}")
                    }
                    if (focusedFrameId.value == target.id) {
                        RiftEditFocus.log("nav ok -> ${target.id} after ${attempt + 1} tries")
                        return@launch
                    }
                    kotlinx.coroutines.delay(90)
                }
                if (focusedFrameId.value != target.id) {
                    RiftEditFocus.log("nav FAILED -> ${target.id} focused=${focusedFrameId.value}")
                } else {
                    RiftEditFocus.log("nav ok -> ${target.id}")
                }
            }
        } else if (dir == androidx.compose.ui.focus.FocusDirection.Down) {
            // Bug 17 / Bug 6 (Dec 20, 2026): the edit bar
            // now overlays the dock at the very bottom, so
            // the chrome is reached by moving Down from
            // the bottom row (it used to be Up from the
            // top row, when the bar sat at the top). Up
            // from the chrome returns to the last frame
            // (chrome side).
            val ok = runCatching { chromeFocusRequester?.requestFocus() }.getOrNull()
            RiftEditFocus.log("nav ${from.id} Down -> chrome (no widget below) req=$ok")
        } else {
            RiftEditFocus.log("nav ${from.id} $dirName -> none (edge; staying)")
        }
        // No neighbor in other directions: stay put. The dock and
        // chrome are never focus-search targets in edit mode.
    }
    // Bug 17 / W1 (Dec 20, 2026): a nav retry loop must
    // never outlive the state it was started in. It used
    // to keep requesting its target while a press-and-
    // hold pickup claimed its own frame — two loops, one
    // outline, visible bounce. Any pickup or edit toggle
    // cancels it.
    LaunchedEffect(pickedUpId, editing) {
        if (navRetryJob.value?.isActive == true) {
            RiftEditFocus.log("nav retry cancelled (pickedUp=$pickedUpId editing=$editing)")
            navRetryJob.value?.cancel()
        }
    }
    // Bug 17 origin restore claims: retry until the
    // target actually holds focus, logged — the same
    // discipline as the frame claims, replacing the old
    // single-shot silent hand-back.
    suspend fun claimFocusKey(key: String, why: String) {
        // R3 hotfix: claims target the tile's PRIMARY
        // focusable, never its content group (a group
        // request parks focus on the group node itself).
        val requester = if (key.startsWith(EMPTY_CELL_PREFIX)) {
            emptyCellRequesters[key]
        } else {
            tilePrimaryRequesters[key]
        }
        if (requester == null) {
            RiftEditFocus.log("restore $why -> $key FAILED (no requester; tile gone?)")
            return
        }
        repeat(10) { attempt ->
            if (focusedKeyNow.value == key) {
                RiftEditFocus.log("restore $why -> $key ok after $attempt tries")
                return
            }
            val ok = runCatching { requester.requestFocus() }.getOrNull()
            RiftEditFocus.log("restore $why -> $key try $attempt req=$ok focused=${focusedKeyNow.value}")
            kotlinx.coroutines.delay(90)
        }
        RiftEditFocus.log("restore $why -> $key FAILED focused=${focusedKeyNow.value}")
    }
    val restoreScope = rememberCoroutineScope()
    // Edit-exit origin restore: leaving edit mode
    // returns focus to the tile last focused before or
    // during edit (frame gains update it), retrying and
    // logged, and running even when focus sat on the
    // edit chrome at exit (the old hand-back required a
    // focused frame and silently did nothing there).
    val wasEditing = remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (editing) {
            wasEditing.value = true
        } else if (wasEditing.value) {
            wasEditing.value = false
            val origin = lastFocusedKey.value
            RiftEditFocus.log("edit exit: restoring origin $origin")
            if (origin != null) {
                restoreScope.launch { claimFocusKey(origin, "edit-exit") }
            }
        }
    }
    // R2 Bug 5 (Dec 20): focus follows the moved /
    // resized tile's identity. A drop or resize persists
    // through the repository, the grid recomposes around
    // the new placement, and the frame's own claim could
    // lose that race — focus fell to the group default
    // (top tile). Whenever placements or sizes change
    // while editing and nothing is picked up, re-claim
    // the last-focused tile's frame until it verifiably
    // holds focus.
    LaunchedEffect(placed, ordered.map { it.id to it.size }, editing, pickedUpId) {
        if (!editing || pickedUpId != null || externalPickup) return@LaunchedEffect
        val origin = lastFocusedKey.value ?: return@LaunchedEffect
        if (origin.startsWith(EMPTY_CELL_PREFIX)) return@LaunchedEffect
        if (ordered.none { it.id == origin }) return@LaunchedEffect
        if (focusedFrameId.value == origin) return@LaunchedEffect
        kotlinx.coroutines.delay(60)
        for (attempt in 0 until 12) {
            if (focusedFrameId.value == origin) {
                RiftEditFocus.log("move-follow -> $origin ok after $attempt tries")
                return@LaunchedEffect
            }
            if (pickedUpId != null || navRetryJob.value?.isActive == true) return@LaunchedEffect
            runCatching { frameRequesters[origin]?.requestFocus() }
            if (focusedFrameId.value == origin) {
                RiftEditFocus.log("move-follow -> $origin ok after ${attempt + 1} tries")
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(90)
        }
        RiftEditFocus.log("move-follow -> $origin FAILED focused=${focusedFrameId.value}")
    }
    // Tab-return origin: first composition with a
    // restore id claims that tile (tab switches dispose
    // the section, so this is the only memory that
    // survives the round-trip). Read once on mount so
    // live focus updates to lastHomeTileId never re-fire
    // and yank focus backward mid-navigation.
    val initialRestoreId = remember { restoreTileId }
    LaunchedEffect(initialRestoreId) {
        val target = initialRestoreId ?: return@LaunchedEffect
        if (editing) return@LaunchedEffect
        if (ordered.none { it.id == target }) {
            RiftEditFocus.log("restore tab-return -> $target skipped (tile not on this page)")
            return@LaunchedEffect
        }
        restoreScope.launch { claimFocusKey(target, "tab-return") }
    }
    // Picker placement: a widget id that appears while
    // editing is a fresh placement — land focus on its
    // frame so Chris is standing on the tile he just
    // placed.
    val knownWidgetIds = remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(ordered.map { it.id }, editing) {
        val ids = ordered.map { it.id }.toSet()
        val known = knownWidgetIds.value
        if (known != null && editing) {
            val placed = ids - known
            placed.firstOrNull()?.let { newId ->
                RiftEditFocus.log("placed $newId while editing: claiming its frame")
                restoreScope.launch {
                    repeat(10) { attempt ->
                        if (focusedFrameId.value == newId) {
                            RiftEditFocus.log("placed claim $newId ok after $attempt tries")
                            return@launch
                        }
                        val ok = runCatching { frameRequesters[newId]?.requestFocus() }.getOrNull()
                        RiftEditFocus.log("placed claim $newId try $attempt req=$ok focused=${focusedFrameId.value}")
                        kotlinx.coroutines.delay(90)
                    }
                    RiftEditFocus.log("placed claim $newId FAILED focused=${focusedFrameId.value}")
                }
            }
        }
        knownWidgetIds.value = ids
    }
    // Bug 17 / B1 root cause (Chris, Dec 20, 2026): Pages
    // navigation skipped a sparse page 2 (1 -> 3) because
    // spatial focus search found no focusable on the
    // near-empty page and leapt onward. Every grid cell is
    // now a focus target, empty ones included: landing on
    // a page focuses a cell even when it is blank, and
    // traversal moves cell by cell. Empty cells exist
    // only outside edit mode (edit keeps its frame
    // navigation untouched) and never while a tile is
    // picked up. They carry no pointer input — focusable
    // only — so touch, scrolling, and the long-press-empty
    // spacer below the section behave exactly as before;
    // A/Enter on an empty cell is a no-op (no clickable),
    // and gaining focus reports "no item" so X can never
    // act on a stale tile while Y still opens Home
    // Options through MainActivity's global handling.
    val showEmptyCells = !editing && pickedUpId == null && !externalPickup
    val occupiedCells = remember(ordered, placed) {
        val cells = mutableSetOf<Pair<Int, Int>>()
        ordered.forEach { widget ->
            val cell = placed[widget.id] ?: (widget.gridCol to widget.gridRow)
            for (c in cell.first until cell.first + widget.size.spanCols()) {
                for (r in cell.second until cell.second + widget.size.gridRows()) {
                    cells += c to r
                }
            }
        }
        cells
    }
    val lastOccupiedRow = occupiedCells.maxOfOrNull { it.second } ?: -1
    // Fixed-height modes (Pages / Scroll right) cover the
    // full row capacity the section was given; scroll-down
    // rows are unbounded, so empty targets stop one
    // landing row below the last occupied row instead of
    // creating infinite focusables.
    val emptyRowCount = if (maxGridRow != Int.MAX_VALUE) {
        maxGridRow.coerceAtLeast(0)
    } else {
        (lastOccupiedRow + 2).coerceAtLeast(4)
    }
    // R2 Bugs 4–6 + R3 hotfix (Dec 20): arithmetic grid
    // traversal, delivered as explicit claims on tile
    // PRIMARY focusables. #173 delivered the same
    // arithmetic as focusProperties overrides aimed at
    // content-group requesters; Compose grants a direct
    // group request to the group node itself, so focus
    // walked invisible groups and Home read as dead.
    // The neighbor computation now lives in the pure
    // HomeGridNav model (unit-tested); this section turns
    // its targets into requestFocus claims on primaries
    // and empty cells. Edges return false so spatial
    // search still reaches the stats strip (Up), the
    // dock (Down), and the pager edge-flip (Left/Right).
    val gridNav = remember(ordered, placed, gridColumns, emptyRowCount, showEmptyCells) {
        HomeGridNav.Grid(
            tiles = ordered.map { widget ->
                val cell = placed[widget.id] ?: (widget.gridCol to widget.gridRow)
                HomeGridNav.Tile(
                    id = widget.id,
                    col = cell.first,
                    row = cell.second,
                    spanCols = widget.size.spanCols(),
                    spanRows = widget.size.gridRows()
                )
            },
            columns = gridColumns,
            emptyRowCount = if (showEmptyCells) emptyRowCount else 0
        )
    }
    fun requestGridTarget(target: HomeGridNav.Target): Boolean = when (target) {
        is HomeGridNav.Target.Primary -> {
            val requester = tilePrimaryRequesters[target.tileId]
            if (requester == null) {
                RiftEditFocus.log("grid nav -> ${target.tileId} FAILED (no primary requester)")
                false
            } else {
                // An unattached requester throws; report
                // that honestly so callers fall back
                // instead of treating a dead claim as
                // landed (the #173 seed/watchdog mistake).
                runCatching { requester.requestFocus() }.isSuccess
            }
        }
        is HomeGridNav.Target.EmptyCell -> {
            val requester = emptyCellRequesters.getOrPut(
                "$EMPTY_CELL_PREFIX${target.col}:${target.row}"
            ) { androidx.compose.ui.focus.FocusRequester() }
            runCatching { requester.requestFocus() }.isSuccess
        }
        HomeGridNav.Target.Edge -> false
    }
    fun currentGridSelection(): HomeGridNav.Selection? {
        focusedPrimaryId.value?.let { return HomeGridNav.Selection.TileSel(it) }
        val key = focusedKeyNow.value ?: return null
        if (!key.startsWith(EMPTY_CELL_PREFIX)) return null
        val parts = key.removePrefix(EMPTY_CELL_PREFIX).split(":")
        val col = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val row = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return HomeGridNav.Selection.CellSel(col, row)
    }
    // One directional press from a tile primary or an
    // empty cell. Returns false at grid edges and when
    // focus is not on a primary/empty cell (inner
    // controls, stats strip), leaving those presses to
    // spatial search and the pager/dock rescues.
    fun handleGridDirection(dir: androidx.compose.ui.focus.FocusDirection): Boolean {
        if (editing || pickedUpId != null || externalPickup) return false
        val selection = currentGridSelection() ?: return false
        if (selection is HomeGridNav.Selection.TileSel &&
            innerControlsTiles[selection.tileId] == true
        ) {
            return false
        }
        val target = gridNav.step(selection, dir)
        if (target is HomeGridNav.Target.Edge) return false
        RiftEditFocus.log("grid nav $selection $dir -> $target")
        return requestGridTarget(target)
    }
    val cancelHorizontalEdgeExit = maxGridRow != Int.MAX_VALUE && gridColumns == HOME_GRID_COLUMNS
    fun resolveGridExit(tileId: String, dir: androidx.compose.ui.focus.FocusDirection): androidx.compose.ui.focus.FocusRequester {
        val target = gridNav.step(HomeGridNav.Selection.TileSel(tileId), dir)
        RiftEditFocus.log("grid exit TileSel($tileId) $dir -> $target")
        return when (target) {
            is HomeGridNav.Target.Primary ->
                tilePrimaryRequesters[target.tileId] ?: androidx.compose.ui.focus.FocusRequester.Default
            is HomeGridNav.Target.EmptyCell ->
                emptyCellRequesters["$EMPTY_CELL_PREFIX${target.col}:${target.row}"]
                    ?: androidx.compose.ui.focus.FocusRequester.Default
            HomeGridNav.Target.Edge ->
                if (cancelHorizontalEdgeExit &&
                    (dir == androidx.compose.ui.focus.FocusDirection.Left ||
                        dir == androidx.compose.ui.focus.FocusDirection.Right)
                ) {
                    androidx.compose.ui.focus.FocusRequester.Cancel
                } else {
                    androidx.compose.ui.focus.FocusRequester.Default
                }
        }
    }
    // Entry claim: land on the restored tile's primary
    // (or the first tile / first empty cell), verified
    // against the section's own focus reports.
    fun claimGridEntry(): Boolean {
        if (editing) return false
        val restored = lastFocusedKey.value ?: restoreTileId
        val target = gridNav.entryTarget(restored)
        if (target is HomeGridNav.Target.Edge) return false
        RiftEditFocus.log("grid entry claim -> $target (restored=$restored)")
        return requestGridTarget(target)
    }
    fun claimEditFallback(): Boolean {
        val candidate = lastFocusedKey.value?.takeIf { key -> ordered.any { it.id == key } }
            ?: ordered.firstOrNull()?.id
            ?: return false
        return runCatching { frameRequesters[candidate]?.requestFocus() }.isSuccess
    }
    // Re-registered every recomposition so the claims
    // always close over the current grid/placements.
    androidx.compose.runtime.SideEffect {
        onRegisterEntryClaim { claimGridEntry() }
        onRegisterDirectionHandler { dir -> handleGridDirection(dir) }
        onRegisterEditFallback { claimEditFallback() }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onRegisterEntryClaim(null)
            onRegisterDirectionHandler(null)
            onRegisterEditFallback(null)
        }
    }
    fun reportEmptyCellFocus(col: Int, row: Int) {
        lastFocusGainWidgetId.value = null
        specificFocusItem.value = null
        // Bug 17: cells join the origin tracking, so
        // group-enter / edit-exit restore can land back
        // on the cell Chris left on a sparse page.
        noteFocusGain("$EMPTY_CELL_PREFIX$col:$row")
        onFocusedItem(null)
    }
    // Bug 17 origin restore (Dec 20, 2026): the section
    // is a focus group whose entry restores the last
    // focused tile (or empty cell) instead of landing
    // on the group's first/spatially-nearest tile — a
    // sheet closing, the dock rescue, or a page landing
    // all return Chris to the tile he came from. A
    // removed tile (or a cell now occupied / edit mode)
    // falls back to the default entry.
    var sectionHasFocus by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier = modifier
            .onFocusChanged { sectionHasFocus = it.hasFocus }
            .focusGroup()
            .focusProperties {
                enter = {
                    if (editing || sectionHasFocus) {
                        androidx.compose.ui.focus.FocusRequester.Default
                    } else {
                        val key = lastFocusedKey.value
                        val requester = when {
                            key == null -> null
                            key.startsWith(EMPTY_CELL_PREFIX) -> {
                                val parts = key.removePrefix(EMPTY_CELL_PREFIX).split(":")
                                val col = parts.getOrNull(0)?.toIntOrNull()
                                val row = parts.getOrNull(1)?.toIntOrNull()
                                if (showEmptyCells && col != null && row != null &&
                                    (col to row) !in occupiedCells
                                ) {
                                    emptyCellRequesters[key]
                                } else {
                                    null
                                }
                            }
                            // R3 hotfix: restore lands on the
                            // tile's primary focusable, not its
                            // content group.
                            ordered.any { it.id == key } -> tilePrimaryRequesters[key]
                            else -> null
                        }
                        if (requester != null) {
                            RiftEditFocus.log("group-enter restore -> $key")
                            requester
                        } else {
                            androidx.compose.ui.focus.FocusRequester.Default
                        }
                    }
                }
            }
    ) {
        val availableWidth = maxWidth
        val density = LocalDensity.current
        // The effective cell: the caller's fixed-height
        // cell when given (Bug 12), else the width-derived
        // cell this section always used. Every placement,
        // drag, and drop computation below reads this one
        // value (frames receive it as cellWidthPx /
        // rowHeightPx, and the frame's LocalHomeCellDp
        // provider derives widget size classes from it),
        // so tiles, ghosts, and empty cells can never
        // disagree about the grid.
        val cellWidthPx = if (fixedCellDp != null) {
            with(density) { fixedCellDp.dp.toPx() }.coerceAtLeast(1f)
        } else {
            with(density) {
                (availableWidth / gridColumns).toPx()
            }.coerceAtLeast(1f)
        }
        // Fixed-height centering: a height-derived cell
        // leaves side slack; the grid centers in the
        // section's own width (the section already sits
        // inside the home column's padding). The offset
        // wraps the whole grid so frame drop math stays
        // in grid-local coordinates.
        val gridWidthDp = with(density) { (cellWidthPx * gridColumns).toDp() }
        val gridLeftDp = ((availableWidth - gridWidthDp) / 2f).coerceAtLeast(0.dp)
        // Square cells (Note 16): a row is exactly one cell tall,
        // so the row height IS the cell width — tiles render as
        // true rectangles of square cells at any span.
        val rowHeightPx = cellWidthPx
        var controllerProvisionalBottomRow by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(editing, pickedUpId) {
            if (!editing || pickedUpId == null) {
                controllerProvisionalBottomRow = null
            }
        }
        val sectionHeightDp = if (ordered.isEmpty() && editing) {
            // Editing with no widgets yet: keep a drop area visible.
            120.dp
        } else {
            val contentBottomPx = if (ordered.isEmpty()) {
                0f
            } else {
                ordered.maxOf { widget ->
                    val cell = placed[widget.id] ?: (0 to 0)
                    (cell.second + widget.size.gridRows()) * rowHeightPx
                }
            }
            val provisionalBottomPx = if (editing && pickedUpId != null && controllerProvisionalBottomRow != null) {
                controllerProvisionalBottomRow!! * rowHeightPx
            } else {
                0f
            }
            // The empty-cell targets need real layout room:
            // in fixed-height modes the section spans the
            // page's full row capacity (an empty page still
            // lays out its cells, so focus can land), and
            // in scroll-down it grows by the one landing
            // row below the content.
            val emptyBottomPx = if (showEmptyCells) {
                emptyRowCount * rowHeightPx
            } else {
                0f
            }
            with(density) { maxOf(contentBottomPx, emptyBottomPx, provisionalBottomPx).toDp() }
        }
        // Absolute grid layout (v0.1.10, item 4): every widget sits
        // at its own grid cell — side by side, with gaps, anywhere —
        // instead of in a packed vertical list. (v0.1.9, item 4: no
        // "My home" header any more — the homepage is directly
        // editable, long-press a tile to move / resize / remove it.)
        Box(modifier = Modifier.fillMaxWidth().height(sectionHeightDp)) {
            // Empty-cell focus targets (Bug 17 / B1): one
            // invisible 1x1 focusable per unoccupied cell,
            // drawn under the tiles. Unfocused they render
            // nothing — the home look is unchanged — and
            // the focused cell wears the standard focus
            // outline, so the landing cell on a blank page
            // is visibly focused. Cells under multi-cell
            // tiles are occupied and get no target. The
            // scroll-right canvas (gridColumns > 12) gets
            // the same targets across its full width.
            if (showEmptyCells) {
                // The effective cell (Bug 12): empty targets
                // sit on the same grid the tiles use,
                // centering offset included.
                val cellDp = with(density) { cellWidthPx.toDp() }
                for (row in 0 until emptyRowCount) {
                    for (col in 0 until gridColumns) {
                        if ((col to row) in occupiedCells) continue
                        key("empty-cell-$col-$row") {
                            var cellFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .offset(x = gridLeftDp + cellDp * col, y = cellDp * row)
                                    .size(cellDp)
                                    .padding(4.dp)
                                    // Outline sits outside the clip so the Home ring is not cut off.
                                    .onFocusChanged {
                                        cellFocused = it.isFocused
                                        if (it.isFocused) reportEmptyCellFocus(col, row)
                                    }
                                    .focusOutline(12.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (cellFocused) Color.White.copy(alpha = 0.05f)
                                        else Color.Transparent
                                    )
                                    .focusRequester(
                                        emptyCellRequesters.getOrPut("$EMPTY_CELL_PREFIX$col:$row") {
                                            androidx.compose.ui.focus.FocusRequester()
                                        }
                                    )
                                    // R3 hotfix: empty cells
                                    // travel arithmetically via
                                    // the same explicit-claim
                                    // handler as tile primaries
                                    // (cell-by-cell; edges fall
                                    // through to strip/dock/
                                    // pager flip).
                                    .onPreviewKeyEvent { e ->
                                        if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                                            return@onPreviewKeyEvent false
                                        }
                                        val dir = when (e.key) {
                                            androidx.compose.ui.input.key.Key.DirectionLeft ->
                                                androidx.compose.ui.focus.FocusDirection.Left
                                            androidx.compose.ui.input.key.Key.DirectionRight ->
                                                androidx.compose.ui.focus.FocusDirection.Right
                                            androidx.compose.ui.input.key.Key.DirectionUp ->
                                                androidx.compose.ui.focus.FocusDirection.Up
                                            androidx.compose.ui.input.key.Key.DirectionDown ->
                                                androidx.compose.ui.focus.FocusDirection.Down
                                            else -> return@onPreviewKeyEvent false
                                        }
                                        handleGridDirection(dir)
                                    }
                                    .focusable()
                            )
                        }
                    }
                }
            }
            ordered.forEach { widget ->
                val cell = placed[widget.id] ?: (0 to 0)
                // v0.1.8, item 10: the only minimum is the grid
                // floor — every widget shrinks all the way down,
                // even if its text clips.
                // v0.1.9, item 3: keyed by widget id, so a tile's
                // drag / resize state follows the TILE when the list
                // reorders mid-drag — before, the frame was keyed by
                // position, so after a live swap the next tile
                // inherited the dragged tile's offset and jumped.
                val minSize = MIN_GRID_TILE_SIZE
                key(widget.id) {
                androidx.compose.runtime.DisposableEffect(widget.id) {
                    onDispose { innerControlsTiles.remove(widget.id) }
                }
                val tileMaxSize = when (widget.type) {
                    HomeWidgetType.DRIVE_MODES,
                    HomeWidgetType.STORAGE -> com.overclocked.launcher.data.tileSizeForCells(8, 3)
                    else -> TileSize(1f, 576f) // 12x6 square cells
                }
                val frameMaxCols = minOf(
                    tileMaxSize.boxQuantized().spanCols(),
                    (HOME_GRID_COLUMNS - (cell.first % HOME_GRID_COLUMNS)).coerceAtLeast(1)
                )
                val frameMaxRows = minOf(
                    tileMaxSize.boxQuantized().gridRows(),
                    (maxGridRow - cell.second).coerceAtLeast(1)
                )
                val effectiveMaxSize = com.overclocked.launcher.data.tileSizeForCells(frameMaxCols, frameMaxRows)
                val frame = @Composable { content: @Composable (TileSize) -> Unit ->
                    EditableWidgetFrame(
                        widget = widget,
                        editing = editing,
                        externalFocusRequester = frameRequesters.getOrPut(widget.id) { androidx.compose.ui.focus.FocusRequester() },
                        externalContentFocusRequester = tileContentRequesters.getOrPut(widget.id) { androidx.compose.ui.focus.FocusRequester() },
                        onNavigate = { dir -> navigateFrom(widget, dir) },
                        // R3 hotfix: the frame hands the
                        // tile's primary requester to its
                        // card and routes directional
                        // presses from the primary through
                        // the section's arithmetic handler.
                        primaryFocusRequester = tilePrimaryRequesters.getOrPut(widget.id) { androidx.compose.ui.focus.FocusRequester() },
                        onPrimaryFocusChanged = { focused ->
                            if (focused) {
                                focusedPrimaryId.value = widget.id
                            } else if (focusedPrimaryId.value == widget.id) {
                                focusedPrimaryId.value = null
                            }
                        },
                        onInnerControlsChanged = { inner ->
                            innerControlsTiles[widget.id] = inner
                        },
                        onGridDirection = { dir -> handleGridDirection(dir) },
                        onResolveGridExit = { dir -> resolveGridExit(widget.id, dir) },
                        onFrameFocused = { frameRequesters[widget.id]?.let(onFrameFocused) },
                        onFrameFocusChanged = { focused ->
                            if (focused) {
                                focusedFrameId.value = widget.id
                            } else if (focusedFrameId.value == widget.id) {
                                focusedFrameId.value = null
                            }
                        },
                        onContentFocusChanged = { hasFocus ->
                            reportFrameFocus(widget.id, hasFocus)
                        },
                        // Note 3 (Dec 19): the first frame auto-claims edit
                        // focus only when NO tile is picked up. A
                        // press-and-hold pickup enters edit mode with
                        // a tile already grabbed; letting the first
                        // frame claim too raced the grabbed frame's
                        // claim and the outline bounced between them.
                        // A stat/drive pickup (externalPickup) counts
                        // as grabbed for the same reason.
                        autoFocusOnEdit = widget.id == ordered.firstOrNull()?.id &&
                            pickedUpId == null && !externalPickup,
                        shouldSkipAutoFocus = {
                            focusedFrameId.value != null || navRetryJob.value?.isActive == true
                        },
                        anyPickedUp = pickedUpId != null || externalPickup,
                        pickedUp = pickedUpId == widget.id,
                        availableWidth = availableWidth,
                        minSize = minSize,
                        maxSize = effectiveMaxSize,
                        onPickUp = { onPickUp(widget) },
                        onDrop = onDrop,
                        onRemove = { onRemoveWidget(widget) },
                        onMoveTo = { col, row -> onMoveWidget(widget, col, row) },
                        onResize = { size -> onResizeWidget(widget, size) },
                        placedCol = cell.first,
                        placedRow = cell.second,
                        originXPx = cell.first * cellWidthPx,
                        originYPx = cell.second * rowHeightPx,
                        gridLeftPx = with(density) { gridLeftDp.toPx() },
                        gridColumns = gridColumns,
                        maxGridRow = maxGridRow,
                        cellWidthPx = cellWidthPx,
                        rowHeightPx = rowHeightPx,
                        onEscapeAbove = { onWidgetEscapeAbove(widget) },
                        escapeAboveLocalYPx = statEscapeAboveLocalYPx,
                        dragScrollCompPx = dragScrollCompPx,
                        onDragFingerY = onDragFingerY,
                        isPageSettled = isPageSettled,
                        carriedFromAnotherPage = widget.id in carriedTileIds,
                        onControllerMoveTarget = { col, row, spanCols, spanRows ->
                            controllerProvisionalBottomRow = row + spanRows
                            onControllerMoveTarget(col, row, spanCols, spanRows)
                        },
                        onStepPage = onStepPage,
                        content = content
                    )
                }
                when (widget.type) {
                    HomeWidgetType.CLOCK -> frame { size ->
                        ClockWidgetCard(
                            size,
                            twelveHour = widget.target == "12h",
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) },
                            editing = editing,
                            onToggleHourFormat = {
                                onRetargetWidget(
                                    widget,
                                    if (widget.target == "12h") "" else "12h",
                                    widget.label,
                                )
                            },
                            onLongPress = { onPickUp(widget) },
                        )
                    }
                    HomeWidgetType.PHOTO -> frame { size ->
                        PhotoWidgetCard(
                            size, widget,
                            editing = editing,
                            onToggleFit = {
                                val (uri, fit) = parsePhotoTarget(widget.target)
                                onRetargetWidget(widget, photoTarget(uri, !fit), widget.label)
                            },
                            onChangePhoto = { onChangePhotoWidget(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    HomeWidgetType.PLAYTIME -> frame { size ->
                        PlaytimeWidgetCard(
                            size, widget, games, apps, playtime, gameArtwork, gameHeroArtwork,
                            editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    HomeWidgetType.GAME -> {
                        val game = games.firstOrNull { it.id == widget.target }
                        if (game != null) {
                            frame { size ->
                                // Pinned game tile (v0.1.5, item 18): small
                                // SQUARE by default, resizable bigger
                                // after. Scraped artwork is the tile
                                // background when it exists (item 19).
                                // v0.1.8, item 12b: the art honors this
                                // tile's own fit (Fill / Fit + zoom).
                                val context = androidx.compose.ui.platform.LocalContext.current
                                // v0.4.0 (31): the per-game look (box cover, hero image or logo).
                                val lookCfg = LocalGameLook.current
                                val look = com.overclocked.launcher.data.GameHomeLook.of(lookCfg.looks[game.id])
                                val tileMaxDim = (size.heightDp * LocalDensity.current.density * 1.5f).toInt().coerceIn(320, 640)
                                val iconArt = rememberArtworkBitmap(context, gameIconArtwork[game.id], maxDim = tileMaxDim)
                                val coverArt = rememberArtworkBitmap(context, gameArtwork[game.id], maxDim = tileMaxDim)
                                val heroArtBmp = rememberArtworkBitmap(context, lookCfg.hero[game.id], maxDim = tileMaxDim)
                                val logoArt = rememberArtworkBitmap(context, lookCfg.logo[game.id], maxDim = 480)
                                // Rift Resume: cracked edge + chip when
                                // this game is the running session.
                                val resumeUi = LocalResumeUi.current
                                val resumeKey = if (game.id.startsWith("app:")) game.id else "game:${game.id}"
                                val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                                var resumeFocused by remember { mutableStateOf(false) }
                                HomeWidgetCard(
                                    heightDp = size.heightDp,
                                    editing = editing,
                                    artVariant = true,
                                    preClickable = Modifier
                                        .registerResumeTile(resumeKey)
                                        // v0.4.0 (31): X is the widget style button; on a game it opens the look menu.
                                        .onPreviewKeyEvent { e ->
                                            if (e.key != androidx.compose.ui.input.key.Key.ButtonX || editing) return@onPreviewKeyEvent false
                                            if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) lookCfg.onStyle(game)
                                            true
                                        },
                                    onClick = { if (!editing) onLaunchGame(game) },
                                    onLongClick = { onPickUp(widget) },
                                    // v0.2.3, bug 48: report focus for the Y menu.
                                    onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game.id)) },
                                    onFocusState = { resumeFocused = it },
                                    overlay = {
                                        if (resumeIndicator && resumeUi != null) {
                                            RunningIndicator(
                                                modifier = Modifier.fillMaxSize(),
                                                sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                                focused = resumeFocused,
                                                seed = resumeKey,
                                                targetKey = resumeKey,
                                            )
                                        }
                                    },
                                ) {
                                    if (isGlassTheme() && game != null) {
                                        BoxWithConstraints(Modifier.fillMaxSize()) {
                                            val face = look.resolvedFace(maxWidth.value, maxHeight.value)
                                            val faceArt = when (face) {
                                                com.overclocked.launcher.data.HomeArtFace.ICON -> iconArt ?: coverArt ?: heroArtBmp
                                                com.overclocked.launcher.data.HomeArtFace.BOX -> coverArt ?: heroArtBmp ?: iconArt
                                                com.overclocked.launcher.data.HomeArtFace.HERO,
                                                com.overclocked.launcher.data.HomeArtFace.HERO_LOGO -> heroArtBmp ?: coverArt ?: iconArt
                                            }
                                            val showLogo = face == com.overclocked.launcher.data.HomeArtFace.HERO_LOGO && logoArt != null
                                            if (face == com.overclocked.launcher.data.HomeArtFace.ICON && faceArt != null) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    ArtworkImage(bitmap = faceArt, fit = ArtworkFit.DEFAULT, modifier = Modifier.size((size.heightDp * 0.42f).coerceIn(28f, 72f).dp))
                                                }
                                            } else if (faceArt != null) {
                                                ArtworkImage(
                                                    bitmap = faceArt,
                                                    fit = if (face == com.overclocked.launcher.data.HomeArtFace.BOX) (gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT) else ArtworkFit.DEFAULT,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            if (showLogo) {
                                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                                                androidx.compose.foundation.Image(
                                                    bitmap = logoArt!!,
                                                    contentDescription = game.title,
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().padding(14.dp),
                                                )
                                            } else if (face != com.overclocked.launcher.data.HomeArtFace.ICON) {
                                                val played = playtime[if (game.id.startsWith("app:")) game.id else "game:${game.id}"]
                                                KitGameFace(
                                                    size.spanCols(), size.gridRows(), game.title,
                                                    if (game.id.startsWith("app:")) "Android game" else game.system.label,
                                                    played?.let { "${formatPlaytime(it.totalMinutes)} played" } ?: "",
                                                    null,
                                                )
                                            } else {
                                                Text(game.title, style = sans(12f, 700, OverclockedColors.TextPrimary), modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp), maxLines = 1)
                                            }
                                        }
                                        return@HomeWidgetCard
                                    }
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        // v0.2.3, bug 45: art-only tile — the
                                        // "<system> · Tap to play" kicker, the
                                        // title and the 0.45 scrim are gone.
                                        // Bug 2 (Dec 20, 2026): under
                                        // the 12-column square grid
                                        // the hero face fills the
                                        // whole tile footprint,
                                        // crop-to-fill at every span.
                                        // The Phase 6 16:9 box
                                        // centered in the tile
                                        // letterboxed hero art inside
                                        // square cells (Midnight Club
                                        // LA / Crackdown / Astral
                                        // Chain pins) — the box is
                                        // gone; the logo still layers
                                        // over the full-bleed art.
                                        BoxWithConstraints(Modifier.fillMaxSize()) {
                                            val face = look.resolvedFace(maxWidth.value, maxHeight.value)
                                            val faceArt = when (face) {
                                                com.overclocked.launcher.data.HomeArtFace.ICON -> iconArt ?: coverArt ?: heroArtBmp
                                                com.overclocked.launcher.data.HomeArtFace.BOX -> coverArt ?: heroArtBmp ?: iconArt
                                                com.overclocked.launcher.data.HomeArtFace.HERO,
                                                com.overclocked.launcher.data.HomeArtFace.HERO_LOGO -> heroArtBmp ?: coverArt ?: iconArt
                                            }
                                            if (face == com.overclocked.launcher.data.HomeArtFace.HERO_LOGO && faceArt != null) {
                                                ArtworkImage(bitmap = faceArt, fit = ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                                                if (logoArt != null) {
                                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                                                    androidx.compose.foundation.Image(bitmap = logoArt, contentDescription = game.title, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(14.dp))
                                                }
                                            } else if (faceArt != null) {
                                                ArtworkImage(bitmap = faceArt, fit = if (face == com.overclocked.launcher.data.HomeArtFace.BOX) (gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT) else ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                                                if (face == com.overclocked.launcher.data.HomeArtFace.HERO_LOGO && logoArt != null) {
                                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                                                    androidx.compose.foundation.Image(bitmap = logoArt, contentDescription = game.title, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(14.dp))
                                                }
                                            } else if (logoArt != null) {
                                                androidx.compose.foundation.Image(bitmap = logoArt, contentDescription = game.title, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(14.dp))
                                            } else {
                                                Text(game.title, style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary, modifier = Modifier.align(Alignment.Center).padding(16.dp))
                                            }
                                            if (size.heightDp >= 140f && faceArt != null && !(face == com.overclocked.launcher.data.HomeArtFace.HERO_LOGO && logoArt != null)) {
                                                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0xD9121116))).padding(horizontal = 12.dp, vertical = 10.dp)) {
                                                    Column {
                                                        Text(game.title, style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(if (game.id.startsWith("app:")) "Android game" else if (game.system == com.overclocked.launcher.data.GameSystem.PC) "Steam / PC" else "${game.system.label} · ${game.system.defaultEmulator}", style = sans(10.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                        if (resumeIndicator && resumeUi != null && resumeFocused) {
                                            ResumeChip(Modifier.fillMaxSize())
                                        }
                                    }
                                }
                            }
                        } else {
                            frame { size ->
                                HomeWidgetCard(
                                    heightDp = size.heightDp,
                                    editing = editing,
                                    onLongClick = { onPickUp(widget) },
                                    onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) },
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(14.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            widget.label,
                                            style = OverclockedTypography.titleMedium,
                                            color = OverclockedColors.TextPrimary
                                        )
                                        Text(
                                            "No longer in the game library. Remove it with a long-press on the home screen.",
                                            style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                            color = OverclockedColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // The Now Playing hero as a widget on ANY home
                    // style (v0.1.8, item 12a): the same full-bleed
                    // artwork card, tap to launch. In edit mode a
                    // "Change game" button retargets it to another
                    // game; a hero with no game yet shows the empty
                    // state instead of disappearing.
                    HomeWidgetType.HERO -> {
                        val game = games.firstOrNull { it.id == widget.target }
                        frame { size ->
                            val context = androidx.compose.ui.platform.LocalContext.current
                            // Home refresh: the hero wears the Logo
                            // look — hero art behind (cover when
                            // there is no hero), the game's logo
                            // layered on top when it has one.
                            // (rememberLookArt's LOGO fallback
                            // swaps in the cover when no logo
                            // exists, which would drop the hero
                            // art this card exists to show.)
                            val heroLookCfg = LocalGameLook.current
                            val heroLookArt = game?.let {
                                rememberLookArt(
                                    context,
                                    com.overclocked.launcher.data.GameHomeLook.HERO,
                                    gameArtwork[it.id],
                                    gameHeroArtwork[it.id],
                                    null,
                                    maxDim = 640
                                )
                            }
                            val art = heroLookArt?.art
                            val heroLogo = game?.let {
                                rememberArtworkBitmap(context, heroLookCfg.logo[it.id], maxDim = 480)
                            }
                            // Rift Resume: running state for the hero game.
                            val resumeUi = LocalResumeUi.current
                            val resumeKey = game?.let { if (it.id.startsWith("app:")) it.id else "game:${it.id}" }
                            val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                            var resumeFocused by remember { mutableStateOf(false) }
                            HomeWidgetCard(
                                heightDp = size.heightDp,
                                editing = editing,
                                artVariant = true,
                                preClickable = if (resumeKey != null) Modifier.registerResumeTile(resumeKey) else Modifier,
                                onClick = { if (!editing && game != null) onLaunchGame(game) },
                                onLongClick = { onPickUp(widget) },
                                // v0.2.3, bug 48: report focus for the Y menu.
                                onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game?.id)) },
                                onFocusState = { resumeFocused = it },
                                overlay = {
                                    if (resumeIndicator && resumeUi != null && resumeKey != null) {
                                        RunningIndicator(
                                            modifier = Modifier.fillMaxSize(),
                                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                            variant = IndicatorVariant.BANNER,
                                            focused = resumeFocused,
                                            seed = resumeKey,
                                            targetKey = resumeKey,
                                        )
                                    }
                                },
                            ) {
                                if (isGlassTheme() && game != null) {
                                    val played = playtime[if (game.id.startsWith("app:")) game.id else "game:${game.id}"]
                                    KitHeroFace(
                                        size.spanCols(), size.gridRows(), game.title,
                                        if (game.id.startsWith("app:")) "Android" else game.system.label,
                                        played?.let { "${formatPlaytime(it.totalMinutes)} played" } ?: "",
                                        art,
                                    )
                                    return@HomeWidgetCard
                                }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // v0.3.0: full-bleed key art with the redesign's
                                    // bottom-left shade, big title, meta line and a
                                    // glowing accent play button.
                                    if (art != null) {
                                        ArtworkImage(
                                            bitmap = art,
                                            fit = gameArtworkFit[game!!.id] ?: ArtworkFit.DEFAULT,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                                    0f to Color(0x14121116), 0.45f to Color(0x55121116), 1f to Color(0xF0121116)
                                                )
                                            )
                                    )
                                    if (heroLogo != null && game != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = heroLogo,
                                            contentDescription = game.title,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(start = 18.dp, top = 16.dp, end = 76.dp)
                                                .height((size.heightDp * 0.3f).coerceIn(28f, 56f).dp)
                                                .fillMaxWidth(0.55f)
                                        )
                                    }
                                    val heroCompact = size.heightDp < 140f
                                    val heroLarge = size.heightDp >= 280f
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, bottom = 14.dp, top = 14.dp),
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        if (game != null) {
                                            val played = playtime["game:${game.id}"]?.totalMinutes ?: 0
                                            if (!heroCompact) {
                                                WidgetTitle("Now playing · ${game.system.label}")
                                                Spacer(modifier = Modifier.height(4.dp))
                                            }
                                            Text(game.title, style = com.overclocked.launcher.controlcenter.riftTitle(if (heroCompact) 20f else 26f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            if (!heroCompact) {
                                                Text(buildString { append(game.system.label); if (played > 0) { append(" · "); append(formatPlaytime(played)); append(" played") } }, style = com.overclocked.launcher.controlcenter.sans(11.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
                                            }
                                            if (heroLarge) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    HomePlainChip(game.system.label)
                                                    HomePlainChip(game.system.defaultEmulator)
                                                    if (played > 0) HomePlainChip("${formatPlaytime(played)} played")
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                val accent = LocalAccentColor.current
                                                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(accent).padding(horizontal = 18.dp, vertical = 9.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        androidx.compose.material3.Icon(com.overclocked.launcher.controlcenter.CcIcons.Play, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Play", style = sans(13.5f, 800, Color.White), maxLines = 1)
                                                    }
                                                }
                                                if (game.id in LocalFavoriteGameIds.current) HomePlainChip("★ Favorited")
                                            }
                                        } else {
                                            Text(widget.label.ifBlank { "Hero" }, style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary)
                                            Text("No game chosen yet. X to choose a game.", style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = OverclockedColors.TextMuted)
                                        }
                                    }
                                    if (resumeIndicator && resumeUi != null && resumeFocused) {
                                        ResumeChip(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                    HomeWidgetType.APP -> {
                        frame { size ->
                            val icon = apps.firstOrNull { it.packageName == widget.target }?.icon
                            PinnedAppTile(
                                widget = widget, icon = icon, installed = apps.any { it.packageName == widget.target }, heightDp = size.heightDp, editing = editing,
                                onLaunchApp = onLaunchApp, onPickUp = { onPickUp(widget) },
                                onFocusedItem = reportFocusedItem,
                            )
                        }
                    }
                    HomeWidgetType.DRIVE_MODES -> {
                        // Fix round (Dec 19, 2026): a null
                        // DriveModeUi used to render nothing —
                        // the tile vanished, edit frame and
                        // all. It now renders the honest
                        // placeholder frame until the real
                        // ClusterTune state lands.
                        frame { size ->
                            val ui = driveModeUi
                            if (ui != null) {
                                DriveModeCardBody(
                                    ui, driveModeCompact,
                                    TileSize(1f, size.heightDp),
                                    onLongPress = { onPickUp(widget) },
                                    onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) },
                                    editing = editing
                                )
                            } else {
                                DriveModePlaceholderCard(
                                    TileSize(1f, size.heightDp),
                                    onLongPress = { onPickUp(widget) },
                                    onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) },
                                    editing = editing
                                )
                            }
                        }
                    }
                    HomeWidgetType.FAVORITES -> {
                        val favGameIds = LocalFavoriteGameIds.current
                        val favAppPkgs = LocalFavoriteAppPackages.current
                        val favGames = games.filter { it.id in favGameIds }
                        val favApps = apps.filter { it.packageName in favAppPkgs }
                        frame { size ->
                            // Home refresh: glass outer (no focus
                            // target of its own — the chips are
                            // the focus stops and report the
                            // widget + game/app, so Y lands on
                            // the right band) with art chips:
                            // cover thumbs for games, icon tiles
                            // for apps.
                            // Phase 4: the shelf slow-scrolls
                            // horizontally and loops; focusing
                            // any chip (hasFocus on the card
                            // body), editing, or reduced
                            // effects holds it still, and a
                            // shelf that fits never moves.
                            var chipsFocused by remember { mutableStateOf(false) }
                            val favReduceEffects = LocalReduceEffects.current
                            val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
                            val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
                            val innerControlsReporter = LocalTileInnerControlsReporter.current
                            val favTotal = favGames.size + favApps.size
                            androidx.compose.runtime.SideEffect {
                                innerControlsReporter(favTotal > 1)
                            }
                            HomeWidgetCard(
                                heightDp = size.heightDp,
                                editing = editing,
                                clickable = isGlassTheme(),
                            ) {
                                if (isGlassTheme()) {
                                    val items = favGames.map { g ->
                                        g.title to rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, gameArtwork[g.id] ?: gameHeroArtwork[g.id], 240)
                                    }
                                    val step = kitStepFor("favorites", size.spanCols(), size.gridRows())
                                    val n = if (step == 2) 8 else if (step == 1) 5 else 3
                                    KitShelfFace("Favorites", "$n shown", items.take(n), size.spanCols(), size.gridRows(), if (step == 2) 4 else n.coerceAtLeast(1))
                                    return@HomeWidgetCard
                                }
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(12.dp)
                                        .onFocusChanged { chipsFocused = it.hasFocus }
                                ) {
                                    val favCount = favGames.size + favApps.size
                                    val favSmall = size.heightDp < 150f
                                    val favMoving = !editing && !favReduceEffects && favCount > 3
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f)) { WidgetTitle("★ Favorites") }
                                        if (favCount > 0) Text(if (favSmall) "$favCount pinned · ${if (favMoving) "Auto-scrolling" else "Paused"}" else "$favCount pinned", style = sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    if (favGames.isEmpty() && favApps.isEmpty()) {
                                        // Fix round: the empty shelf is a
                                        // focus stop of its own, so X
                                        // reaches this widget's options
                                        // even with no chips to focus.
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .focusProperties { canFocus = !editing }
                                                .then(
                                                    if (primaryFocusRequester != null) {
                                                        Modifier.focusRequester(primaryFocusRequester)
                                                    } else Modifier
                                                )
                                                .onFocusChanged {
                                                    primaryFocusReporter(it.isFocused)
                                                    if (it.isFocused) reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                                                }
                                                .focusOutline(12.dp)
                                                .focusable(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "No favorites yet — X on a game or app adds it",
                                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                                color = OverclockedColors.TextMuted
                                            )
                                        }
                                    } else {
                                        // One chip pitch per glide
                                        // (92dp game chip + 8dp
                                        // spacing); app chips are
                                        // a touch narrower, so a
                                        // glide can land a few dp
                                        // off a boundary — the
                                        // loop reset re-aligns.
                                        AutoScrollRow(
                                            autoScroll = !editing && !favReduceEffects,
                                            stepDp = 100.dp,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f).fillMaxWidth()
                                        ) {
                                            favGames.forEachIndexed { gameIdx, g ->
                                                val isPrimaryChip = gameIdx == 0
                                                key("fav-game-${g.id}") {
                                                // Rift Resume: cracked edge on the running favorite.
                                                val resumeUi = LocalResumeUi.current
                                                val resumeKey = if (g.id.startsWith("app:")) g.id else "game:${g.id}"
                                                val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                                                val favLookCfg = LocalGameLook.current
                                                val favLook = com.overclocked.launcher.data.GameHomeLook.of(favLookCfg.looks[g.id])
                                                val shelfH = (size.heightDp - 84f).coerceAtLeast(44f)
                                                val artH = (shelfH - 16f).coerceIn(36f, 98f)
                                                // X-panel Face style rides the
                                                // widget target ("box"/"hero");
                                                // Auto follows the per-game
                                                // look + chip art height.
                                                val heroFace = when (widget.target) {
                                                    "box" -> false
                                                    "hero" -> true
                                                    else -> favLook == com.overclocked.launcher.data.GameHomeLook.HERO || favLook == com.overclocked.launcher.data.GameHomeLook.LOGO || (favLook == com.overclocked.launcher.data.GameHomeLook.AUTO && artH < 62f)
                                                }
                                                val chipW = if (heroFace) artH * 1.35f else artH * 62f / 84f
                                                val chipArt = rememberArtworkBitmap(
                                                    androidx.compose.ui.platform.LocalContext.current,
                                                    if (heroFace) (gameHeroArtwork[g.id] ?: gameArtwork[g.id]) else (gameArtwork[g.id] ?: gameHeroArtwork[g.id]),
                                                    maxDim = 320
                                                )
                                                val chipLogo = rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, if (heroFace) favLookCfg.logo[g.id] else null, maxDim = 256)
                                                Column(modifier = Modifier.width(chipW.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(artH.dp)
                                                        .registerResumeTile(resumeKey)
                                                        .focusProperties { canFocus = !editing }
                                                        .then(
                                                            if (isPrimaryChip && primaryFocusRequester != null) {
                                                                Modifier.focusRequester(primaryFocusRequester)
                                                            } else Modifier
                                                        )
                                                        .onFocusChanged {
                                                            if (isPrimaryChip) primaryFocusReporter(it.isFocused)
                                                            if (it.isFocused) reportFocusedItem(
                                                                FocusedHomeItem(widgetId = widget.id, gameId = g.id)
                                                            )
                                                        }
                                                        .focusOutline(11.dp)
                                                        .background(Color.White.copy(alpha = 0.05f))
                                                        .foundationCombinedClickable(
                                                            onClick = { if (!editing) onLaunchGame(g) },
                                                            onLongClick = { onPickUp(widget) }
                                                        )
                                                ) {
                                                    if (chipArt != null) {
                                                        Image(
                                                            bitmap = chipArt,
                                                            contentDescription = g.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                        if (chipLogo != null) {
                                                            androidx.compose.foundation.Image(bitmap = chipLogo, contentDescription = g.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
                                                        }
                                                    } else {
                                                        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                                            Text(
                                                                g.title,
                                                                style = sans(11f, 800, OverclockedColors.TextPrimary),
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Box(Modifier.fillMaxSize().homeGlassBorderOverlay(12.dp))
                                                    if (resumeIndicator && resumeUi != null) {
                                                        RunningIndicator(
                                                            modifier = Modifier.fillMaxSize(),
                                                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                                            seed = resumeKey,
                                                            targetKey = resumeKey,
                                                        )
                                                    }
                                                }
                                                Text(g.title, style = sans(10.5f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                                }
                                                } // key (game chip)
                                            }
                                            favApps.forEachIndexed { appIdx, a ->
                                                val isPrimaryChip = favGames.isEmpty() && appIdx == 0
                                                key("fav-app-${a.packageName}") {
                                                val resumeUi = LocalResumeUi.current
                                                val resumeIndicator = resumeUi?.indicatorVisible(null, a.packageName) == true
                                                val appShelfH = (size.heightDp - 84f).coerceAtLeast(44f)
                                                val appArtH = (appShelfH - 16f).coerceIn(36f, 98f)
                                                Box(
                                                    modifier = Modifier
                                                        .width((appArtH * 62f / 84f).dp)
                                                        .height(appArtH.dp)
                                                        .registerResumeTile("app:${a.packageName}")
                                                        .focusProperties { canFocus = !editing }
                                                        .then(
                                                            if (isPrimaryChip && primaryFocusRequester != null) {
                                                                Modifier.focusRequester(primaryFocusRequester)
                                                            } else Modifier
                                                        )
                                                        .onFocusChanged {
                                                            if (isPrimaryChip) primaryFocusReporter(it.isFocused)
                                                            if (it.isFocused) reportFocusedItem(
                                                                FocusedHomeItem(widgetId = widget.id, appPackage = a.packageName)
                                                            )
                                                        }
                                                        .focusOutline(11.dp)
                                                        .background(Color.White.copy(alpha = 0.05f))
                                                        .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                                                        .foundationCombinedClickable(
                                                            onClick = { if (!editing) onLaunchApp(a.packageName) },
                                                            onLongClick = { onPickUp(widget) }
                                                        )
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize().padding(8.dp),
                                                        verticalArrangement = Arrangement.Center,
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        AppIconTile(a.label, a.icon, 34.dp, packageName = a.packageName)
                                                        Spacer(Modifier.height(5.dp))
                                                        Text(
                                                            a.label,
                                                            style = sans(10.5f, 800, OverclockedColors.TextPrimary),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (resumeIndicator && resumeUi != null) {
                                                        RunningIndicator(
                                                            modifier = Modifier.fillMaxSize(),
                                                            sealStartMs = resumeUi.sealStartFor(null, a.packageName),
                                                            variant = IndicatorVariant.ICON,
                                                            seed = a.packageName,
                                                            packageName = a.packageName,
                                                        )
                                                    }
                                                }
                                                } // key (app chip)
                                            }
                                        }
                                        if (!favSmall) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(if (favMoving) "Auto-scrolling · focus pauses" else if (favCount > 3) "Paused" else "All favorites fit", style = sans(10.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Big PR: Quick Settings is retired — existing
                    // homes migrate to Quick toggles, keeping their
                    // chosen toggles where Quick toggles has the
                    // same group (Wi-Fi/Bluetooth/Airplane/DND/
                    // Battery Saver map 1:1).
                    HomeWidgetType.QUICK_SETTINGS -> {
                        frame { size ->
                            QuickTogglesWidgetCard(
                                size = size, driveModeUi = driveModeUi,
                                editing = editing,
                                chosen = widget.target.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                                    .ifEmpty { quickSettingsToggles.mapNotNull { id ->
                                    when (id) {
                                        com.overclocked.launcher.data.QuickSettingsToggleDefaults.WIFI -> "wifi"
                                        com.overclocked.launcher.data.QuickSettingsToggleDefaults.BLUETOOTH -> "bluetooth"
                                        com.overclocked.launcher.data.QuickSettingsToggleDefaults.AIRPLANE -> "airplane"
                                        com.overclocked.launcher.data.QuickSettingsToggleDefaults.DND -> "dnd"
                                        com.overclocked.launcher.data.QuickSettingsToggleDefaults.BATTERY_SAVER -> "battery"
                                        else -> null
                                    }
                                    }.toSet().ifEmpty { setOf("wifi", "bluetooth", "airplane", "brightness") } },
                                onChosenChange = { next ->
                                    onRetargetWidget(widget, next.joinToString(","), widget.label)
                                },
                                pickerTick = quickTogglesPickerTick,
                                onOpenPanel = { if (!editing) onOpenQuickSettings() },
                                onLongPress = { onPickUp(widget) },
                                onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                            )
                        }
                    }
                    // One stat tile dragged out of the strip (v0.1.7,
                    // item 7): same card and tap behavior as in the
                    // strip — tap opens its detail sheet.
                    HomeWidgetType.STAT -> {
                        frame { size ->
                            StatWidgetCard(
                                statKey = widget.target,
                                size = size,
                                gamesCount = games.size,
                                games = games,
                                gameArtwork = gameArtwork,
                                gameHeroArtwork = gameHeroArtwork,
                                gameArtworkFit = gameArtworkFit,
                                editing = editing,
                                // R2 Bug 14 (Dec 20): A is the
                                // primary open. The All Games
                                // widget opens the full games
                                // view directly (was: options
                                // sheet with Full view behind
                                // it); Storage opens its detail
                                // sheet. The options sheets move
                                // to X (MainActivity routes X on
                                // these widgets to the detail
                                // model).
                                onTap = {
                                    if (!editing) {
                                        when (widget.target) {
                                            "games" -> onTapStat("games")
                                            "storage" -> onTapStat("storage")
                                            else -> onOpenWidgetDetail(widget)
                                        }
                                    }
                                },
                                onLongPress = { onPickUp(widget) },
                                onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                            )
                        }
                    }
                    // DEVICE_VISUAL is a decode tombstone (the
                    // Device widget was removed): the decoder
                    // filters it out on load, so this branch is
                    // unreachable — it exists only to keep the
                    // when exhaustive while the tombstone lives.
                    HomeWidgetType.DEVICE_VISUAL -> Unit
                    // The old Showroom "Jump back in" card as a
                    // widget (v0.1.12): the most recently played
                    // game, falling back to the first game in the
                    // library — one tap launches it. The game is
                    // resolved at render time, so the card always
                    // points at what was played last.
                    HomeWidgetType.JUMP_BACK_IN -> {
                        // v0.3.4: MainActivity resolves the real last game played
                        // (ROM, Steam / PC and Android games, Usage access fallback).
                        val game = jumpBackInGame ?: games.maxByOrNull {
                            playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L
                        }?.takeIf {
                            (playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L) > 0L
                        } ?: games.firstOrNull()
                        frame { size ->
                            JumpBackInHeroCard(
                                size = size,
                                widget = widget,
                                game = game,
                                alsoRecent = jumpBackInRanked
                                    .filter { it.id != game?.id }
                                    .distinctBy { it.title.lowercase() }
                                    .take(4),
                                playtime = playtime,
                                gameArtwork = gameArtwork,
                                gameHeroArtwork = gameHeroArtwork,
                                editing = editing,
                                onLaunchGame = onLaunchGame,
                                onOpenGameDetails = onOpenGameDetails,
                                onPickUp = { onPickUp(widget) },
                                onFocusedItem = reportFocusedItem,
                                apps = apps,
                            )
                        }
                    }
                    // 0.5.5 home pages: one game's achievement progress as
                    // an ordinary removable widget (Achievements template).
                    // Phase 6: the target may carry the milestones
                    // source suffix — the game id is parsed out.
                    HomeWidgetType.ACHIEVEMENT_GAME -> {
                        val game = games.firstOrNull {
                            it.id == parseAchievementGameTarget(widget.target).first
                        }
                        frame { size ->
                            AchievementGameWidgetCard(
                                size = size, widget = widget, game = game,
                                playtime = playtime,
                                gameArtwork = gameArtwork,
                                gameHeroArtwork = gameHeroArtwork,
                                gameIconArtwork = gameIconArtwork,
                                comebackGameIds = comebackGameIds,
                                editing = editing,
                                onTap = { if (!editing && game != null) onLaunchGame(game) },
                                onLongPress = { onPickUp(widget) },
                                onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                            )
                        }
                    }
                    // 0.5.5: points across matched sets, same template.
                    // Phase 6: source selectable (RA / Rift points);
                    // Large always shows both.
                    HomeWidgetType.ACHIEVEMENT_POINTS -> frame { size ->
                        AchievementPointsWidgetCard(
                            size = size, widget = widget, games = games,
                            milestoneStates = milestoneStates,
                            editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: storage space per volume; tap opens the
                    // storage detail sheet like the storage stat tile.
                    HomeWidgetType.STORAGE -> frame { size ->
                        StorageWidgetCard(
                            size = size, games = games,
                            editing = editing,
                            // R2 Bug 14: A opens the storage
                            // detail directly; X carries the
                            // options model.
                            onTap = { if (!editing) onTapStat("storage") },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: Rift + emulator update status; tap
                    // checks or opens the update prompt.
                    HomeWidgetType.UPDATES -> frame { size ->
                        UpdatesWidgetCard(
                            size = size, updateState = updateState, editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: charge level + time-left forecast; tap
                    // opens the battery detail sheet.
                    HomeWidgetType.BATTERY_FORECAST -> frame { size ->
                        BatteryForecastWidgetCard(
                            size = size, batterySamples = batterySamples,
                            editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: today's playtime vs a daily goal; the
                    // card reports focus so Y can cycle the goal.
                    HomeWidgetType.TODAY_SESSION -> frame { size ->
                        TodaySessionWidgetCard(
                            size = size, widget = widget, playtime = playtime,
                            editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: CPU / GPU / battery temps with the
                    // throttling status; tap opens the control
                    // center, where the same stats live.
                    HomeWidgetType.THERMALS -> frame { size ->
                        ThermalsWidgetCard(
                            size = size, editing = editing,
                            fahrenheit = widget.target == "F",
                            onToggleUnit = {
                                onRetargetWidget(
                                    widget,
                                    if (widget.target == "F") "" else "F",
                                    widget.label,
                                )
                            },
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: profile, fan, radios and brightness
                    // toggled in place (the QUICK_SETTINGS widget
                    // only glances and opens the panel).
                    HomeWidgetType.QUICK_TOGGLES -> frame { size ->
                        QuickTogglesWidgetCard(
                            size = size, driveModeUi = driveModeUi,
                            editing = editing,
                            chosen = widget.target.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
                            onChosenChange = { next ->
                                onRetargetWidget(widget, next.joinToString(","), widget.label)
                            },
                            pickerTick = quickTogglesPickerTick,
                                onOpenPanel = { if (!editing) onOpenQuickSettings() },
                            onLongPress = { onPickUp(widget) },
                            onFocused = { reportFocusedItem(FocusedHomeItem(widgetId = widget.id)) }
                        )
                    }
                    // 0.5.6: latest screenshots and clips; the card
                    // reports focus so Y can share / set wallpaper.
                    HomeWidgetType.RECENT_CAPTURES -> frame { size ->
                        RecentCapturesWidgetCard(
                            size = size, editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onRequestPermission = onRequestMediaPermission,
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: closest RA unlock across matched sets;
                    // tap opens the Achievements tab on that game.
                    HomeWidgetType.RA_NEXT_UNLOCK -> frame { size ->
                        RaNextUnlockWidgetCard(
                            size = size, widget = widget, games = games, playtime = playtime,
                            milestoneStates = milestoneStates,
                            editing = editing,
                            onOpenAchievements = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: the pinned backlog queue (max
                    // UP_NEXT_MAX_GAMES, in the widget target);
                    // rows launch like GAME tiles.
                    HomeWidgetType.UP_NEXT -> frame { size ->
                        UpNextWidgetCard(
                            size = size, widget = widget, games = games,
                            playtime = playtime, gameArtwork = gameArtwork,
                            editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLaunchGame = onLaunchGame,
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            },
                            onFocusedGame = { g ->
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = g.id))
                            }
                        )
                    }
                    // 0.5.6: one weighted-random pick, persisted in
                    // the widget target; reroll redraws in place.
                    HomeWidgetType.PICK_FOR_ME -> frame { size ->
                        PickForMeWidgetCard(
                            size = size, widget = widget, games = games,
                            playtime = playtime, gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            gameIconArtwork = gameIconArtwork,
                            editing = editing,
                            onLaunchGame = onLaunchGame,
                            onRetarget = { target, label ->
                                onRetargetWidget(widget, target, label)
                            },
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: Overclocked Weekly's FreeGG picks;
                    // rows open their claim pages in the browser.
                    HomeWidgetType.FREE_THIS_WEEK -> frame { size ->
                        FreeThisWeekWidgetCard(
                            size = size, editing = editing,
                            onTap = { if (!editing) onOpenWidgetDetail(widget) },
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                reportFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                }
                } // key(widget.id)
            }
        }
    }
    }
}

/**
 * The edit-mode frame around one home widget (v0.1.3, item 6): minus
 * badge in the top corner, and — for the picked-up widget — drag to
 * move it. Taps on the widget itself do nothing while editing, so
 * nothing launches by accident.
 *
 * v0.1.4: the corner handle on the tile's bottom-right resizes it
 * freely (handle drag = resize, body drag = move). The live drag size
 * is local state — the persisted size only changes when the drag ends.
 *
 * v0.1.10, item 4: the drag is free in 2D with NO live reflow —
 * the other tiles never shift while dragging. On release the tile
 * snaps to the nearest grid cell (swapping with whoever covers that
 * cell, or landing in the empty cell with the gap preserved). The
 * old up/down arrow buttons are gone entirely.
 */
@OptIn(ExperimentalFoundationApi::class)
/** v0.4.0 (31): per-game home looks, the hero/logo art they need, and the X style action. */
data class GameLookConfig(
    val looks: Map<String, String> = emptyMap(),
    val hero: Map<String, String> = emptyMap(),
    val logo: Map<String, String> = emptyMap(),
    val onStyle: (GameEntry) -> Unit = {},
    /** Build 36: the same look, hero and logo storage per Android app package, and its X action (label, package). */
    val appLooks: Map<String, String> = emptyMap(),
    val appHero: Map<String, String> = emptyMap(),
    val appLogo: Map<String, String> = emptyMap(),
    val onStyleApp: (String, String) -> Unit = { _, _ -> },
)
val LocalGameLook = androidx.compose.runtime.compositionLocalOf { GameLookConfig() }

/**
 * The square home-grid cell size in dp (Note 16). Widget content
 * receives rendered-height sizes, so cell-row size classes read
 * the cell through here (TileSize.cellRows). Provided by the
 * widget frame with its exact measured cell, and at the app root
 * from the home metrics for sheets and previews.
 */
val LocalHomeCellDp = androidx.compose.runtime.compositionLocalOf { 96f }
internal val LocalHomeEditing = androidx.compose.runtime.compositionLocalOf { false }

// R3 hotfix (Dec 20, 2026): the enclosing tile's primary
// focus requester (section-owned, one per tile) and its
// focus reporter. HomeWidgetCard attaches the requester
// to its focusable container; JumpBackInHeroCard attaches
// it to the Play pill instead (its container is not a
// D-pad stop while a game is loaded).
val LocalTilePrimaryFocusRequester =
    androidx.compose.runtime.compositionLocalOf<androidx.compose.ui.focus.FocusRequester?> { null }
val LocalTilePrimaryFocusReporter =
    androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }
val LocalTileInnerControlsReporter =
    androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun EditableWidgetFrame(
    widget: HomeWidget,
    editing: Boolean,
    pickedUp: Boolean,
    availableWidth: Dp,
    minSize: TileSize,
    maxSize: TileSize,
    onPickUp: () -> Unit,
    onDrop: () -> Unit,
    onRemove: () -> Unit,
    onMoveTo: (Int, Int) -> Unit,
    onResize: (TileSize) -> Unit,
    placedCol: Int = widget.gridCol.coerceAtLeast(0),
    placedRow: Int = widget.gridRow.coerceAtLeast(0),
    originXPx: Float = 0f,
    originYPx: Float = 0f,
    // Bug 12 (Dec 20, 2026): fixed-height centering. The
    // grid's left edge inside the section; visual only —
    // every drag/drop computation stays in grid-local
    // coordinates off [originXPx], so centering can never
    // shift a drop by a fraction of a column.
    gridLeftPx: Float = 0f,
    gridColumns: Int = HOME_GRID_COLUMNS,
    maxGridRow: Int = Int.MAX_VALUE,
    cellWidthPx: Float = 1f,
    rowHeightPx: Float = 1f,
    onEscapeAbove: () -> Unit = {},
    // v0.2.2, item 26: the section-local Y above which a STAT
    // widget escapes to the stats strip (the strip's bottom edge in
    // this section's coordinates); null = no escape (strip hidden
    // or not measured yet).
    escapeAboveLocalYPx: Float? = null,
    // v0.1.12: drag auto-scroll — the distance the screen has
    // scrolled during this drag, added to the drag translation so
    // the tile stays under the finger while content moves beneath
    // it, and to the drop math so it lands in the right cell.
    dragScrollCompPx: Float = 0f,
    // v0.1.12: drag auto-scroll — the dragged tile's center Y in px
    // below the section's top, reported live while dragging.
    onDragFingerY: (Float) -> Unit = {},
    // Focus fix (Dec 12): the first frame on the page takes focus
    // into its content when edit mode starts, so the controller
    // always has a visible starting point.
    autoFocusOnEdit: Boolean = false,
    shouldSkipAutoFocus: () -> Boolean = { false },
    // Note 3 (Dec 19): true while ANY tile on the page is picked
    // up. The self-heal focus pull stands down for bystander
    // frames during a pickup so it cannot fight the grabbed
    // frame's claim (the press-and-hold outline bounce).
    anyPickedUp: Boolean = false,
    externalFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    // Bug 17 (Dec 20, 2026): the section owns one
    // content requester per tile so group-enter and the
    // restore claims can target the tile's content.
    externalContentFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onNavigate: (androidx.compose.ui.focus.FocusDirection) -> Unit = {},
    // R3 hotfix (Dec 20): arithmetic grid traversal as
    // explicit claims. The section owns one primary
    // requester per tile (attached to the card's real
    // focusable stop — or Jump Back In's Play pill) and
    // a directional handler that claims the neighbor's
    // primary. #173's focusProperties overrides aimed
    // at content-group requesters parked focus on the
    // group nodes themselves; this replaces them.
    primaryFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onPrimaryFocusChanged: (Boolean) -> Unit = {},
    onInnerControlsChanged: (Boolean) -> Unit = {},
    onGridDirection: (androidx.compose.ui.focus.FocusDirection) -> Boolean = { false },
    onResolveGridExit: (androidx.compose.ui.focus.FocusDirection) -> androidx.compose.ui.focus.FocusRequester =
        { androidx.compose.ui.focus.FocusRequester.Default },
    onFrameFocused: () -> Unit = {},
    onFrameFocusChanged: (Boolean) -> Unit = {},
    // Fix round (Notes 12/22): hasFocus over the whole frame
    // (frame + card + inner focus stops), gain and loss, so
    // the section can keep the X key's focused item current
    // for every widget — including cards whose own focus
    // reporting only fires on gain.
    onContentFocusChanged: (Boolean) -> Unit = {},
    isPageSettled: Boolean = true,
    carriedFromAnotherPage: Boolean = false,
    onControllerMoveTarget: (col: Int, row: Int, spanCols: Int, spanRows: Int) -> Unit = { _, _, _, _ -> },
    onStepPage: ((step: Int, currentRow: Int, spanCols: Int, spanRows: Int) -> Unit)? = null,
    content: @Composable (TileSize) -> Unit
) {
    val density = LocalDensity.current
    val accentColor = LocalAccentColor.current
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var dragSize by remember { mutableStateOf<TileSize?>(null) }
    var pendingResize by remember { mutableStateOf<TileSize?>(null) }
    var pendingMove by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var resizeTouchGrabbed by remember { mutableStateOf(false) }
    LaunchedEffect(widget.size, pendingResize) {
        val pending = pendingResize ?: return@LaunchedEffect
        if (widget.size.boxQuantized() == pending.boxQuantized()) {
            pendingResize = null
        } else {
            kotlinx.coroutines.delay(450)
            pendingResize = null
        }
    }
    LaunchedEffect(placedCol, placedRow, pendingMove) {
        val pending = pendingMove ?: return@LaunchedEffect
        if ((placedCol to placedRow) == pending) {
            pendingMove = null
        } else {
            kotlinx.coroutines.delay(450)
            pendingMove = null
        }
    }
    val size = dragSize ?: pendingResize ?: widget.size
    // R2 Bug 12: resize session state. [resizeStartSize]
    // is the size when the current resize (touch drag or
    // controller mode) began — the content freezes at it
    // while the frame edge follows [dragSize], B cancels
    // back to it. [resizeMode] is the controller path:
    // handle focused → A grabs → D-pad steps cells → A
    // drops (persist), B cancels. X on the frame grabs
    // too. Focus follows the tile through the whole
    // session (frame claim on drop/cancel).
    var resizeMode by remember { mutableStateOf(false) }
    var touchResizing by remember { mutableStateOf(false) }
    var resizeStartSize by remember { mutableStateOf(widget.size) }
    val resizeStartEffective = resizeStartSize.effectiveForCell(
        with(density) { cellWidthPx.toDp().value }
    )
    val handleFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var handleFocused by remember { mutableStateOf(false) }
    var provCol by remember { mutableIntStateOf(placedCol) }
    var provRow by remember { mutableIntStateOf(placedRow) }
    fun beginResize() {
        val start = pendingResize ?: widget.size
        resizeStartSize = start
        dragSize = start
        resizeMode = true
        RiftEditFocus.log("resize grab ${widget.id} start=${start.spanCols()}x${start.gridRows()}")
    }
    fun stepResize(dCols: Int, dRows: Int) {
        val cur = dragSize ?: pendingResize ?: widget.size
        val baseCol = if (pickedUp) provCol else placedCol
        val baseRow = if (pickedUp) provRow else placedRow
        val maxCols = minOf(
            maxSize.boxQuantized().spanCols(),
            (HOME_GRID_COLUMNS - (baseCol % HOME_GRID_COLUMNS)).coerceAtLeast(1)
        )
        val maxRows = minOf(
            maxSize.boxQuantized().gridRows(),
            (maxGridRow - baseRow).coerceAtLeast(1)
        )
        val cols = (cur.spanCols() + dCols).coerceIn(minSize.spanCols().coerceAtLeast(1), maxCols)
        val rows = (cur.gridRows() + dRows).coerceIn(minSize.gridRows().coerceAtLeast(1), maxRows)
        dragSize = com.overclocked.launcher.data.tileSizeForCells(cols, rows)
        RiftEditFocus.log("resize step ${widget.id} -> ${cols}x$rows")
    }
    fun dropResize() {
        val final = dragSize
        dragSize = null
        resizeMode = false
        if (final != null && final != widget.size) {
            pendingResize = final
            onResize(final)
        }
        RiftEditFocus.log("resize drop ${widget.id} final=${final?.spanCols()}x${final?.gridRows()}")
    }
    fun cancelResize() {
        dragSize = null
        resizeMode = false
        RiftEditFocus.log("resize cancel ${widget.id} restored=${widget.size.spanCols()}x${widget.size.gridRows()}")
    }
    // Square cells (Note 16): storage heightDp is a row encoding,
    // so the size handed to widget content carries the RENDERED
    // height (rows x cell) — content thresholds and .height()
    // calls then measure the real square tile. Placement math
    // (spanCols/gridRows) reads the encoding size above.
    val cellDp = with(density) { cellWidthPx.toDp().value }
    val effectiveSize = size.effectiveForCell(cellDp)
    // Touch resize follows the finger continuously. Controller
    // resize still steps whole cells, so it keeps the snapped
    // footprint below.
    val liveWidthPx = if (touchResizing) {
        size.widthFraction * HOME_GRID_COLUMNS * cellWidthPx
    } else {
        size.spanCols() * cellWidthPx
    }
    val liveHeightDp = if (touchResizing) {
        (size.heightDp / HOME_GRID_LEGACY_ROW_DP) * cellDp
    } else {
        effectiveSize.heightDp
    }
    // Big PR: controller move-in-place. While picked up, D-pad /
    // stick directions step a provisional cell; the tile rides to
    // it visually (same translation the touch drag uses) but
    // nothing is stored until A places it. B cancels back to the
    // original cell. A never opens another screen.
    val ownFrameFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val frameFocus = externalFocusRequester ?: ownFrameFocus
    // Focus model (Dec 12 night rework): outside edit mode focus
    // lives on the widget card (outline + X options there). In
    // edit mode the frame is the focus target and draws the ring;
    // see the LaunchedEffect below.
    val ownContentFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val contentFocus = externalContentFocusRequester ?: ownContentFocus
    // R3 hotfix: whether this tile's PRIMARY focusable
    // (card / JBI Play) currently holds focus. The
    // content group's directional handler only claims
    // presses from the primary; inner controls keep
    // spatial travel.
    var primaryFocused by remember { mutableStateOf(false) }
    var hasInnerControls by remember { mutableStateOf(false) }
    var wasPickedUp by remember { mutableStateOf(false) }
    var frameFocused by remember { mutableStateOf(false) }
    var frameHasFocus by remember { mutableStateOf(false) }
    // Edit-focus rework (Dec 12 night): in edit mode the FRAME is
    // the one focus target per widget. Before, focus lived on the
    // card while the frame's outline also lit up from the card's
    // focus (double ring), and D-pad focus could wander onto
    // badges and inner buttons, which made A-grab moving feel
    // broken. Now: frame takes focus on edit start, keeps it
    // through grab/place/cancel, and hands it back to the card
    // only when edit mode ends.
    // Focus requests retry until the frame actually holds focus:
    // a single request at edit start can lose to the Y sheet's
    // close/restore-focus pass (focus ends up invisible on the
    // home group), which is exactly the no-focus-bar bug Chris
    // hit on-device after the first frame-focus rework.
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    suspend fun claimFrameFocus(abortWhen: () -> Boolean = { false }) {
        if (abortWhen()) return
        // Bug 17 / W1 (Dec 20, 2026): press-and-hold edit
        // showed double focus — the previously selected
        // tile kept its focus (and outline) while the edit
        // frame claimed its own, and the two fought. Root
        // cause: flipping the content gate to
        // canFocus = false does not revoke focus the card
        // already holds, and restore/touch paths can land
        // focus back inside. The claim now clears any
        // stale focus first, so the frame's request is
        // the only focus in the grid: exactly one outline
        // can exist while editing.
        if (!frameFocused) {
            RiftEditFocus.log("claim ${widget.id} clearing stale focus (hasFocus=$frameHasFocus) before exclusive claim")
            runCatching { focusManager.clearFocus(force = true) }
        }
        repeat(10) { attempt ->
            if (frameFocused || abortWhen()) {
                if (frameFocused && attempt > 0) RiftEditFocus.log("claim ${widget.id} ok after $attempt tries")
                return
            }
            val ok = runCatching { frameFocus.requestFocus() }.getOrNull()
            RiftEditFocus.log("claim ${widget.id} try $attempt req=$ok focused=$frameFocused hasFocus=$frameHasFocus")
            if (frameFocused) return
            kotlinx.coroutines.delay(100)
        }
        RiftEditFocus.log("claim ${widget.id} FAILED focused=$frameFocused hasFocus=$frameHasFocus")
    }
    LaunchedEffect(editing, isPageSettled) {
        if (editing && autoFocusOnEdit && !anyPickedUp && isPageSettled) {
            // Edit mode just started without an already-picked-up tile: first frame takes focus once
            // if another tile (e.g. move-follow origin) didn't already claim focus.
            kotlinx.coroutines.delay(60)
            if (!shouldSkipAutoFocus()) {
                claimFrameFocus(abortWhen = shouldSkipAutoFocus)
            }
        }
        if (!editing) {
            resizeMode = false
            dragSize = null
        }
    }
    LaunchedEffect(editing, pickedUp, anyPickedUp, isPageSettled) {
        if (pickedUp) {
            wasPickedUp = true
            provCol = placedCol
            provRow = placedRow
            // W1 instrumentation: the pickup claim is the
            // moment double focus used to appear — log it
            // so the retest shows claim order frame by
            // frame.
            if (isPageSettled) {
                RiftEditFocus.log("pickup ${widget.id} exclusive frame claim (focused=$frameFocused hasFocus=$frameHasFocus)")
                claimFrameFocus()
                onControllerMoveTarget(provCol, provRow, size.spanCols(), size.gridRows())
            }
        } else if (editing && wasPickedUp && !anyPickedUp) {
            // Placed / cancelled: the frame keeps focus. When
            // the pickup transferred straight to another tile
            // (anyPickedUp), that tile's frame is the claimant
            // — claiming here too raced it and bounced the
            // outline between the two frames (Note 3).
            wasPickedUp = false
            if (isPageSettled) claimFrameFocus()
        } else if (editing && wasPickedUp) {
            wasPickedUp = false
        } else if (!editing && frameFocused) {
            // Bug 17 (Dec 20, 2026): edit-exit restore is
            // section-owned now — a retrying, logged claim
            // of the origin tile that also runs when focus
            // sat on the edit chrome at exit. The old
            // single-shot silent hand-back here required
            // this frame to be focused and landed on
            // whatever contentFocus resolved to.
            RiftEditFocus.log("edit exit ${widget.id}: section restores origin (frame was focused)")
        }
    }
    // Self-heal: in edit mode, any focus landing inside this frame
    // (card, inner button — via touch, focus restore, or search)
    // is pulled up to the frame itself, so the ring always shows
    // on the frame and A/directions always act on this widget.
    // Bounded retry (10 x 100 ms, like claimFrameFocus): the old
    // single-shot request could lose to a recomposition and never
    // register. With the content gated by canFocus = !editing
    // this is belt-and-braces for touch/restore paths.
    LaunchedEffect(editing, frameHasFocus, frameFocused, anyPickedUp, pickedUp, resizeMode, handleFocused, isPageSettled) {
        // Note 3: while a pickup is engaging, only the grabbed
        // frame may pull focus; bystander heals re-ran focus
        // search mid-lift and bounced the outline. Also stand
        // down while controller resize mode or handle focus is active.
        if (editing && isPageSettled && frameHasFocus && !frameFocused && !resizeMode && !handleFocused && (!anyPickedUp || pickedUp)) {
            // W1: focus sitting inside the content is
            // stale by definition in edit mode — clear it
            // before claiming, so the heal never leaves a
            // second outline behind on the card.
            RiftEditFocus.log("heal ${widget.id} clearing stale content focus before claim")
            runCatching { focusManager.clearFocus(force = true) }
            repeat(10) { attempt ->
                if (frameFocused) return@LaunchedEffect
                val ok = runCatching { frameFocus.requestFocus() }.getOrNull()
                RiftEditFocus.log("heal ${widget.id} try $attempt req=$ok focused=$frameFocused hasFocus=$frameHasFocus")
                kotlinx.coroutines.delay(100)
            }
            if (!frameFocused) {
                RiftEditFocus.log("heal ${widget.id} FAILED focused=$frameFocused hasFocus=$frameHasFocus")
            }
        }
    }
    fun applyControllerProvisional() {
        dragOffsetX = (provCol - placedCol) * cellWidthPx
        dragOffsetY = (provRow - placedRow) * rowHeightPx
        onControllerMoveTarget(provCol, provRow, size.spanCols(), size.gridRows())
    }
    // Width from whole cells: identical on a 6-column page
    // (span * avail/6 == fraction * avail) and correct on the
    // wider continuous canvas, where a fraction of the canvas
    // would inflate every tile.
    val width = with(density) { liveWidthPx.toDp() }
    val pendingMoveX = if (dragOffsetX == 0f && pendingMove != null) {
        (pendingMove!!.first - placedCol) * cellWidthPx
    } else 0f
    val pendingMoveY = if (dragOffsetY == 0f && pendingMove != null) {
        (pendingMove!!.second - placedRow) * rowHeightPx
    } else 0f
    Box(
        modifier = Modifier
            .zIndex(if (pickedUp || resizeMode) 10f else if (frameHasFocus) 1f else 0f) // crack spill + ring paint over neighbors when focused (Dec 31)
            // Absolute grid position (v0.1.10, item 4): the tile
            // sits at its grid cell, never packed into a list.
            .offset { IntOffset((originXPx + gridLeftPx).roundToInt(), originYPx.roundToInt()) }
            .width(width)
            .then(
                if (touchResizing || dragSize != null || pendingResize != null) Modifier.height(liveHeightDp.dp) else Modifier
            )
            .graphicsLayer {
                translationX = dragOffsetX + pendingMoveX
                // v0.1.12: auto-scroll compensation — the tile stays
                // under the finger while the content scrolls beneath it.
                translationY = dragOffsetY + pendingMoveY + dragScrollCompPx
            }
            .then(
                if (pickedUp) Modifier.graphicsLayer { scaleX = 1.03f; scaleY = 1.03f }
                else Modifier
            )
            // Modifier order matters (the FocusClickable.kt rule):
            // onFocusChanged only observes focus targets that come
            // AFTER it in the chain. This observer and the ring sat
            // after focusable() in the Dec 12 rework, so they
            // watched the content card's target instead of the
            // frame's — nav granted focus to the frame node but
            // reporting never saw it, and every nav that started
            // from card focus logged FAILED (Chris's Dec 13
            // screenshot: double ring + focused=null). Observer
            // and ring now sit BEFORE the frame's focus target,
            // the order FocusClickable documents as the one that
            // works.
            .onPreviewKeyEvent { e ->
                if (!editing || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val key = e.key
                if (resizeMode) {
                    // R2 Bug 12 controller resize: D-pad steps
                    // whole cells, A drops (persist), B
                    // cancels back to the start size. Focus
                    // stays on this tile throughout.
                    when (key) {
                        androidx.compose.ui.input.key.Key.DirectionLeft -> { stepResize(-1, 0); true }
                        androidx.compose.ui.input.key.Key.DirectionRight -> { stepResize(1, 0); true }
                        androidx.compose.ui.input.key.Key.DirectionUp -> { stepResize(0, -1); true }
                        androidx.compose.ui.input.key.Key.DirectionDown -> { stepResize(0, 1); true }
                        androidx.compose.ui.input.key.Key.ButtonA,
                        androidx.compose.ui.input.key.Key.Enter,
                        androidx.compose.ui.input.key.Key.DirectionCenter,
                        androidx.compose.ui.input.key.Key.ButtonX -> {
                            dropResize()
                            runCatching { frameFocus.requestFocus() }
                            true
                        }
                        androidx.compose.ui.input.key.Key.ButtonB,
                        androidx.compose.ui.input.key.Key.Back,
                        androidx.compose.ui.input.key.Key.Escape -> {
                            cancelResize()
                            runCatching { frameFocus.requestFocus() }
                            true
                        }
                        else -> false
                    }
                } else if (!pickedUp) {
                    when (key) {
                        // Y removes the focused tile (edit hints:
                        // A Pick up/drop · Y Remove · B Done) —
                        // the same confirm the × badge opens.
                        androidx.compose.ui.input.key.Key.ButtonY -> { onRemove(); true }
                        // A grabs the focused widget in place.
                        androidx.compose.ui.input.key.Key.ButtonA,
                        androidx.compose.ui.input.key.Key.Enter,
                        androidx.compose.ui.input.key.Key.DirectionCenter -> { onPickUp(); true }
                        // R2 Bug 12: X grabs the resize handle
                        // (controller resize without hunting
                        // for the corner).
                        androidx.compose.ui.input.key.Key.ButtonX -> {
                            beginResize()
                            true
                        }
                        // Directions step frame-to-frame: refocus
                        // this frame first so focus search starts
                        // from the whole tile, not from a badge or
                        // an inner button.
                        androidx.compose.ui.input.key.Key.DirectionLeft -> {
                            onNavigate(androidx.compose.ui.focus.FocusDirection.Left); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionRight -> {
                            onNavigate(androidx.compose.ui.focus.FocusDirection.Right); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionUp -> {
                            onNavigate(androidx.compose.ui.focus.FocusDirection.Up); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionDown -> {
                            onNavigate(androidx.compose.ui.focus.FocusDirection.Down); true
                        }
                        else -> false
                    }
                } else {
                    when (key) {
                        androidx.compose.ui.input.key.Key.ButtonY -> { onRemove(); true }
                        // R2 Bug 12: X while picked up grabs
                        // resize (steps size in place; A
                        // persists the size and stays picked
                        // up, B cancels the size only).
                        androidx.compose.ui.input.key.Key.ButtonX -> { beginResize(); true }
                        androidx.compose.ui.input.key.Key.DirectionLeft -> {
                            val span = size.spanCols()
                            if (onStepPage != null && provCol <= 0) {
                                onStepPage(-1, provRow, span, size.gridRows())
                                true
                            } else {
                                var next = (provCol - 1).coerceAtLeast(0)
                                val seamOverflow = (next % HOME_GRID_COLUMNS) + span - HOME_GRID_COLUMNS
                                if (seamOverflow > 0) {
                                    next = (next - seamOverflow).coerceAtLeast(0)
                                }
                                provCol = next
                                applyControllerProvisional()
                                true
                            }
                        }
                        androidx.compose.ui.input.key.Key.DirectionRight -> {
                            val span = size.spanCols()
                            val maxCol = (gridColumns - span).coerceAtLeast(0)
                            if (onStepPage != null && provCol >= maxCol) {
                                onStepPage(1, provRow, span, size.gridRows())
                                true
                            } else {
                                var next = (provCol + 1).coerceAtMost(maxCol)
                                val seamOverflow = (next % HOME_GRID_COLUMNS) + span - HOME_GRID_COLUMNS
                                if (seamOverflow > 0) {
                                    next = (((next / HOME_GRID_COLUMNS) + 1) * HOME_GRID_COLUMNS).coerceAtMost(maxCol)
                                }
                                provCol = next
                                applyControllerProvisional()
                                true
                            }
                        }
                        androidx.compose.ui.input.key.Key.DirectionUp -> {
                            provRow = (provRow - 1).coerceAtLeast(0)
                            applyControllerProvisional()
                            true
                        }
                        androidx.compose.ui.input.key.Key.DirectionDown -> {
                            provRow = (provRow + 1).coerceAtMost((maxGridRow - size.gridRows()).coerceAtLeast(0))
                            applyControllerProvisional()
                            true
                        }
                        androidx.compose.ui.input.key.Key.ButtonA,
                        androidx.compose.ui.input.key.Key.Enter,
                        androidx.compose.ui.input.key.Key.DirectionCenter -> {
                            // Place: same snap/swap as a touch drop.
                            val seamOverflow = (provCol % HOME_GRID_COLUMNS) + size.spanCols() - HOME_GRID_COLUMNS
                            val targetCol = if (seamOverflow > 0) provCol - seamOverflow else provCol
                            dragOffsetX = 0f; dragOffsetY = 0f
                            if (carriedFromAnotherPage || targetCol != placedCol || provRow != placedRow) {
                                pendingMove = targetCol to provRow
                                onMoveTo(targetCol, provRow)
                            }
                            onDrop()
                            true
                        }
                        androidx.compose.ui.input.key.Key.ButtonB,
                        androidx.compose.ui.input.key.Key.Back,
                        androidx.compose.ui.input.key.Key.Escape -> {
                            dragOffsetX = 0f; dragOffsetY = 0f
                            onDrop()
                            true
                        }
                        else -> false
                    }
                }
            }
            .onFocusChanged {
                frameFocused = it.isFocused
                frameHasFocus = it.hasFocus
                onFrameFocusChanged(it.isFocused)
                onContentFocusChanged(it.hasFocus)
                if (editing) {
                    RiftEditFocus.log(
                        "frame ${widget.id} focused=${it.isFocused} hasFocus=${it.hasFocus} pickedUp=$pickedUp"
                    )
                }
                if (it.isFocused) onFrameFocused()
            }
            // The frame ring shows only in edit mode, where the
            // frame is the focus target. Outside edit mode the
            // card draws the only ring (before, both drew — the
            // double focus bar).
            .then(if (editing) Modifier.focusOutline() else Modifier)
            .focusRequester(frameFocus)
            .focusable(enabled = editing)
            // v0.1.11: the unified long-press drag (TileDrag) is
            // ALWAYS installed — not gated on `editing && pickedUp`.
            // The v0.1.10 gate + the inner combinedClickable
            // consuming the down meant a body drag could never
            // start (see StatTile).
            .homeTileDrag(
                tileKey = widget.id,
                pickedUp = pickedUp,
                isBlocked = { resizeMode || touchResizing || resizeTouchGrabbed },
                onPickUp = onPickUp,
                onDrag = { dragAmount ->
                    dragOffsetX += dragAmount.x
                    dragOffsetY += dragAmount.y
                    // v0.1.12: drag auto-scroll — report the tile's
                    // center Y below the section's top, live, with
                    // the scroll compensation included so the
                    // reported position tracks the finger.
                    val tileHeightPx = size.gridRows() * rowHeightPx
                    onDragFingerY(originYPx + dragOffsetY + dragScrollCompPx + tileHeightPx / 2f)
                },
                onDragEnd = {
                    val effDragY = dragOffsetY + dragScrollCompPx
                    val escaped = widget.type == HomeWidgetType.STAT &&
                        escapeAboveLocalYPx != null &&
                        originYPx + effDragY < escapeAboveLocalYPx
                    val rawTargetCol = ((originXPx + dragOffsetX) / cellWidthPx)
                        .roundToInt()
                        .coerceIn(0, (gridColumns - size.spanCols()).coerceAtLeast(0))
                    // Storage is per page, so a tile may sit right
                    // against a page seam but never straddle it.
                    val seamOverflow = (rawTargetCol % HOME_GRID_COLUMNS) + size.spanCols() - HOME_GRID_COLUMNS
                    val targetCol = if (seamOverflow > 0) rawTargetCol - seamOverflow else rawTargetCol
                    val targetRow = ((originYPx + effDragY) / rowHeightPx)
                        .roundToInt()
                        .coerceIn(0, (maxGridRow - size.gridRows()).coerceAtLeast(0))
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                    if (escaped) onEscapeAbove()
                    else if (carriedFromAnotherPage || targetCol != placedCol || targetRow != placedRow) {
                        pendingMove = targetCol to targetRow
                        onMoveTo(targetCol, targetRow)
                    }
                    onDrop()
                },
                onDragCancel = {
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                    onDrop()
                }
            )
    ) {
        // v0.2.3, bug 44: the tile renders 8dp inside its cell (4dp
        // half-gap per side) so adjacent tiles never touch. Visual
        // only — stored sizes and drop/resize math still use full
        // cells, so the grid stays on whole boxes.
        Box(
            modifier = Modifier
                .then(
                    if (dragSize != null || touchResizing) {
                        Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
                    } else Modifier
                )
        ) {
        Box(
            modifier = Modifier
                .padding(4.dp)
                // Home refresh edit mode: dashed accent outline
                // on every tile while editing (frame-drawn, so
                // pins outline on their icon tile too).
                .then(
                    if (editing) Modifier.drawBehind {
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.75f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                16.dp.toPx(), 16.dp.toPx()
                            ),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(14f, 9f), 0f)
                            )
                        )
                    } else Modifier
                )
                // R2 Bug 12: while a resize drag/mode is
                // live the content keeps its START size —
                // the frame edge moves, the content does
                // not relayout (the double-ghost hero was
                // the card re-laying-out mid-drag). The new
                // size adopts once, on drop.
                .then(
                    if (dragSize != null) {
                        Modifier
                            .width(with(density) { (resizeStartSize.spanCols() * cellWidthPx).toDp() })
                            .height((resizeStartEffective.heightDp - 8f).coerceAtLeast(8f).dp)
                    } else {
                        Modifier.heightIn(max = (effectiveSize.heightDp - 8f).coerceAtLeast(8f).dp)
                    }
                )
                .focusRequester(contentFocus)
                .focusGroup()
                .focusProperties {
                    if (editing) {
                        enter = { androidx.compose.ui.focus.FocusRequester.Cancel }
                    } else {
                        exit = { dir -> onResolveGridExit(dir) }
                    }
                }
                .onPreviewKeyEvent { e ->
                    if (editing || !primaryFocused || hasInnerControls) {
                        return@onPreviewKeyEvent false
                    }
                    if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    val dir = when (e.key) {
                        androidx.compose.ui.input.key.Key.DirectionLeft ->
                            androidx.compose.ui.focus.FocusDirection.Left
                        androidx.compose.ui.input.key.Key.DirectionRight ->
                            androidx.compose.ui.focus.FocusDirection.Right
                        androidx.compose.ui.input.key.Key.DirectionUp ->
                            androidx.compose.ui.focus.FocusDirection.Up
                        androidx.compose.ui.input.key.Key.DirectionDown ->
                            androidx.compose.ui.focus.FocusDirection.Down
                        else -> return@onPreviewKeyEvent false
                    }
                    onGridDirection(dir)
                }
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalHomeCellDp provides cellDp,
                LocalHomeEditing provides editing,
                LocalTilePrimaryFocusRequester provides primaryFocusRequester,
                LocalTilePrimaryFocusReporter provides { focused: Boolean ->
                    primaryFocused = focused
                    onPrimaryFocusChanged(focused)
                },
                LocalTileInnerControlsReporter provides { inner: Boolean ->
                    hasInnerControls = inner
                    onInnerControlsChanged(inner)
                },
                com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides !editing
            ) {
                // R2 Bug 12: frozen content size during a
                // live resize (see resizeStartSize).
                content(if (dragSize != null) resizeStartEffective else effectiveSize)
            }
        }
        }
        if (editing && pickedUp) {
            // Drop-cell ghost: dashed accent outline at the
            // provisional cell (controller steps) or the snap
            // cell (touch drag). The frame Box itself rides
            // the drag translation, so the ghost counter-offsets
            // by it to sit on the grid, not under the finger.
            val ghostCol: Int
            val ghostRow: Int
            if (dragOffsetX != 0f || dragOffsetY != 0f) {
                val rawCol = ((originXPx + dragOffsetX) / cellWidthPx)
                    .roundToInt()
                    .coerceIn(0, (gridColumns - size.spanCols()).coerceAtLeast(0))
                val seamOverflow = (rawCol % HOME_GRID_COLUMNS) + size.spanCols() - HOME_GRID_COLUMNS
                ghostCol = if (seamOverflow > 0) rawCol - seamOverflow else rawCol
                ghostRow = ((originYPx + dragOffsetY + dragScrollCompPx) / rowHeightPx)
                    .roundToInt()
                    .coerceIn(0, (maxGridRow - size.gridRows()).coerceAtLeast(0))
            } else {
                ghostCol = provCol
                ghostRow = provRow
            }
            val ghostOffsetX = (ghostCol - placedCol) * cellWidthPx - dragOffsetX
            val ghostOffsetY = (ghostRow - placedRow) * rowHeightPx -
                dragOffsetY - dragScrollCompPx
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(ghostOffsetX.roundToInt(), ghostOffsetY.roundToInt())
                    }
                    .width(with(density) { liveWidthPx.toDp() })
                    .height(liveHeightDp.dp)
                    .padding(4.dp)
                    .drawBehind {
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.9f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                16.dp.toPx(), 16.dp.toPx()
                            ),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(14f, 9f), 0f)
                            )
                        )
                    }
                    .focusProperties { canFocus = false }
            )
        }
        if (editing) {
            RemoveBadge(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
                    .focusProperties { canFocus = false }
            )
            // Drag badge (visual): the grip mark at the
            // bottom-end, beside the resize handle. It never
            // takes focus — the frame owns edit input.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 42.dp, bottom = 6.dp)
                    .size(28.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(accentColor)
                    .focusProperties { canFocus = false },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    com.overclocked.launcher.controlcenter.CcIcons.Dots,
                    contentDescription = null,
                    tint = accentColor.readableOn(),
                    modifier = Modifier.size(16.dp)
                )
            }
            ResizeHandle(
                size = size,
                minSize = minSize,
                maxSize = maxSize,
                // Resize fractions are measured against one
                // page width (6 cells), even on the continuous
                // canvas, so a drag maps to the same boxes.
                availableWidth = with(density) { (cellWidthPx * HOME_GRID_COLUMNS).toDp() },
                grabbed = resizeMode,
                onTouchGrabChanged = { resizeTouchGrabbed = it },
                onResizeLive = {
                    // Touch drag: freeze content at the size
                    // the drag started from (R2 Bug 12).
                    if (dragSize == null) resizeStartSize = pendingResize ?: widget.size
                    dragSize = it
                    touchResizing = true
                },
                onResizeEnd = {
                    touchResizing = false
                    dragSize = null
                    if (it != widget.size) pendingResize = it
                    onResize(it)
                    // R2 Bug 5: focus follows the resized
                    // tile — the frame re-claims after the
                    // size persists.
                    runCatching { frameFocus.requestFocus() }
                },
                // R2 Bug 12: the handle is a real focus stop
                // in edit mode. A grabs (resize mode; the
                // frame's preview handler then owns
                // stepping/drop/cancel), Up/Left return to
                // the frame, Right/Down step frame-to-frame.
                modifier = Modifier.align(Alignment.BottomEnd)
                    .focusProperties { canFocus = false }
                    .focusRequester(handleFocus)
                    .onFocusChanged { handleFocused = it.isFocused }
                    .focusOutline()
                    .onPreviewKeyEvent { e ->
                        if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                            return@onPreviewKeyEvent false
                        }
                        if (resizeMode) return@onPreviewKeyEvent false
                        when (e.key) {
                            androidx.compose.ui.input.key.Key.ButtonA,
                            androidx.compose.ui.input.key.Key.Enter,
                            androidx.compose.ui.input.key.Key.DirectionCenter -> {
                                beginResize(); true
                            }
                            androidx.compose.ui.input.key.Key.DirectionUp,
                            androidx.compose.ui.input.key.Key.DirectionLeft,
                            androidx.compose.ui.input.key.Key.ButtonB -> {
                                runCatching { frameFocus.requestFocus() }; true
                            }
                            androidx.compose.ui.input.key.Key.DirectionRight -> {
                                onNavigate(androidx.compose.ui.focus.FocusDirection.Right); true
                            }
                            androidx.compose.ui.input.key.Key.DirectionDown -> {
                                onNavigate(androidx.compose.ui.focus.FocusDirection.Down); true
                            }
                            else -> false
                        }
                    }
            )
        }
    }
}


/** Home refresh glass frame shape: 16dp corners on every home card. Theme packs restyle this. */
private val HomeWidgetShape: androidx.compose.ui.graphics.Shape
    get() = when (themeBaseId()) {
        "cyber" -> com.overclocked.launcher.ui.theme.ChamferShape(10.dp)
        "bit", "zine" -> RoundedCornerShape(0.dp)
        "aero" -> RoundedCornerShape(18.dp)
        "field" -> RoundedCornerShape(4.dp)
        else -> RoundedCornerShape(12.dp)
    }

/**
 * The shared home-widget glass frame (home refresh, Dec 19,
 * 2026), replacing the per-card Card repetitions: the mockup
 * gradient + top highlight ([homeGlassBackground]), the white
 * 11% hairline, and 16dp corners. [artVariant] tiles draw the
 * hairline + highlight OVER their full-bleed art so the frame
 * survives the artwork.
 *
 * The modifier order is the house order and must not change:
 * size -> clip -> [preClickable] (X handler, Resume-tile
 * registration, test tags) -> combinedClickable ->
 * onFocusChanged -> focusOutline. Every clickable card reports
 * focus through [onFocused] (the Y-menu focus sweep), and
 * [onFocusState] mirrors raw focus for the Resume chip.
 *
 * Focused lift (mockup: ring + shadow + translateY): the card
 * lifts 2dp with a shadow while focused, only outside edit
 * mode — in edit mode the frame owns translation (drag) and
 * the ring, so the lift must never fight it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeWidgetCard(
    heightDp: Float,
    editing: Boolean,
    artVariant: Boolean = false,
    clickable: Boolean = true,
    // R2 Bug 4 (Dec 20): a card whose content carries its
    // own controls (Jump Back In's Play pill + rail) must
    // not itself be a D-pad resting stop — spatial search
    // landed on the whole card and drew the giant ring
    // around hero + rail. Touch tap still works; D-pad
    // focus goes to the inner controls. Cards without
    // inner controls keep the container stop.
    containerFocusable: Boolean = true,
    preClickable: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onFocused: () -> Unit = {},
    onFocusState: (Boolean) -> Unit = {},
    overlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // Bug 17 / W1 (Dec 20, 2026): the frame ring is the
    // only edit ring by construction. Entering edit
    // clears the card's focused state outright (the
    // canFocus flip alone does not revoke focus the card
    // already holds, and a lost unfocus callback left
    // the card ring lit beside the frame ring), and the
    // frame suppresses outline drawing inside content
    // while editing.
    LaunchedEffect(editing) {
        if (editing && focused) {
            RiftEditFocus.log("card-ring cleared on edit entry (was focused)")
            focused = false
            onFocusState(false)
        }
    }
    val density = LocalDensity.current
    // R3 hotfix: the tile's primary focus requester +
    // reporter (frame-provided). The container is the
    // primary stop unless containerFocusable is false
    // (Jump Back In with a game loaded — its Play pill
    // takes the requester instead).
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val liftPx = with(density) { 2.dp.toPx() }
    val shadowPx = with(density) { 10.dp.toPx() }
    // R2 Bug 4: with a non-focusable container the lift
    // follows focus anywhere inside the card (Play pill,
    // rail cells), so the tile still lifts as one piece.
    var innerHasFocus by remember { mutableStateOf(false) }
    val lifted = (focused || innerHasFocus) && !editing && clickable
    // Same focus state as the lift. The ring is an overlay on this
    // unclipped wrapper so it does not inset the card (the #238
    // 5.dp pad shrank every tile) and so the lift layer's shadow
    // cannot clip the outset stroke.
    val ringOn = lifted
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .graphicsLayer { clip = false }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = if (lifted) -liftPx else 0f
                    shadowElevation = if (lifted) shadowPx else 0f
                    shape = HomeWidgetShape
                    clip = false
                }
        ) {
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .then(preClickable)
                    .then(
                        if (clickable) Modifier
                            .focusProperties { canFocus = containerFocusable && !editing }
                            .then(
                                if (containerFocusable && primaryFocusRequester != null) {
                                    Modifier.focusRequester(primaryFocusRequester)
                                } else Modifier
                            )
                            // Observer BEFORE combinedClickable so this node
                            // sees the card's own focus target. Placing it
                            // after the clickable left focused/innerHasFocus
                            // false, which killed both the lift and the ring.
                            .onFocusChanged {
                                focused = it.isFocused
                                innerHasFocus = it.hasFocus
                                onFocusState(it.isFocused)
                                if (containerFocusable) primaryFocusReporter(it.isFocused)
                                if (editing) {
                                    RiftEditFocus.log("card focus focused=${it.isFocused} hasFocus=${it.hasFocus} (edit mode)")
                                }
                                if (it.isFocused) onFocused()
                            }
                            .foundationCombinedClickable(onClick = onClick, onLongClick = onLongClick)
                        else Modifier
                    ),
                shape = HomeWidgetShape,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = if (themeBaseId() == "glass") HomeGlassBorder
                else BorderStroke(themeBorderWidth(), themeBorderColor()),
            ) {
                Box(
                    Modifier.fillMaxSize().then(
                        if (isGlassTheme()) Modifier.homeKitSurface() else Modifier.homeGlassBackground()
                    )
                ) {
                    content()
                    if (artVariant && themeBaseId() == "glass") {
                        Box(Modifier.fillMaxSize().homeGlassBorderOverlay())
                    }
                }
            }
        }
        if (clickable && !editing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (lifted) -liftPx else 0f
                        clip = false
                    }
                    .focusOutline(20.dp, focused = ringOn)
            )
        }
        // Crack overlay last (Dec 31): ring halo was painting over
        // the Resume crack on same perimeter. Same lift as card.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = if (lifted) -liftPx else 0f
                    clip = false
                }
        ) {
            overlay()
        }
    }
}


/**
 * Slow auto-scroll for overflowing widget lists (Chris, Dec 19,
 * 2026): dwell on each row, glide one row at a time, loop back
 * to the top at the end. The caller owns the gate — [autoScroll]
 * is false whenever the widget (or any row inside it) holds
 * focus, while editing, under LocalReduceEffects, or when the
 * content fits its viewport; flipping it false cancels the
 * loop mid-glide and the list rests where it stopped. Rows
 * stay reachable by D-pad while paused: focus brings them into
 * view through the same scroll state.
 *
 * [stepDp] is one row's pitch (row height + spacing) so each
 * glide lands exactly on the next row. A list that does not
 * overflow (maxValue 0) never moves, whatever the gate says.
 */
@Composable
private fun AutoScrollColumn(
    autoScroll: Boolean,
    stepDp: Dp,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val stepPx = with(density) { stepDp.toPx() }.coerceAtLeast(1f)
    val downPxPerSec = with(density) { 15.dp.toPx() }
    val upPxPerSec = with(density) { 58.dp.toPx() }
    LaunchedEffect(autoScroll, stepPx) {
        if (!autoScroll) {
            // Focus pause: settle on the nearest row boundary so D-pad focus
            // lands cleanly instead of mid-row.
            val max = scrollState.maxValue
            if (max > 0 && max != Int.MAX_VALUE) {
                val snapped = (kotlin.math.round(scrollState.value / stepPx) * stepPx).roundToInt().coerceIn(0, max)
                if (snapped != scrollState.value) scrollState.animateScrollTo(snapped, tween(durationMillis = 150))
            }
            return@LaunchedEffect
        }
        delay(1400)
        var direction = 1f
        var lastMs = -1L
        var position = scrollState.value.toFloat()
        while (true) {
            val frameMs = withFrameMillis { it }
            val max = scrollState.maxValue
            if (max <= 0 || max == Int.MAX_VALUE) { lastMs = frameMs; delay(120); continue }
            if (lastMs < 0L) { lastMs = frameMs; continue }
            val dt = ((frameMs - lastMs) / 1000f).coerceIn(0f, 0.05f)
            lastMs = frameMs
            position += direction * (if (direction > 0f) downPxPerSec else upPxPerSec) * dt
            if (position >= max) {
                position = max.toFloat(); scrollState.scrollTo(max)
                delay(1900); direction = -1f; lastMs = -1L
            } else if (position <= 0f) {
                position = 0f; scrollState.scrollTo(0)
                delay(1700); direction = 1f; lastMs = -1L
            } else {
                scrollState.scrollTo(position.roundToInt())
            }
        }
    }
    Column(
        modifier = modifier.verticalScroll(scrollState),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
private fun AutoScrollRow(
    autoScroll: Boolean,
    stepDp: Dp,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val rightPxPerSec = with(density) { 20.dp.toPx() }
    val leftPxPerSec = with(density) { 85.dp.toPx() }
    LaunchedEffect(autoScroll) {
        if (!autoScroll) return@LaunchedEffect
        delay(1300)
        var direction = 1f
        var lastMs = -1L
        var position = scrollState.value.toFloat()
        while (true) {
            val frameMs = withFrameMillis { it }
            val max = scrollState.maxValue
            if (max <= 0 || max == Int.MAX_VALUE) { lastMs = frameMs; delay(120); continue }
            if (lastMs < 0L) { lastMs = frameMs; continue }
            val dt = ((frameMs - lastMs) / 1000f).coerceIn(0f, 0.05f)
            lastMs = frameMs
            position += direction * (if (direction > 0f) rightPxPerSec else leftPxPerSec) * dt
            if (position >= max) {
                position = max.toFloat(); scrollState.scrollTo(max)
                delay(1900); direction = -1f; lastMs = -1L
            } else if (position <= 0f) {
                position = 0f; scrollState.scrollTo(0)
                delay(1600); direction = 1f; lastMs = -1L
            } else {
                scrollState.scrollTo(position.roundToInt())
            }
        }
    }
    Row(
        modifier = modifier.horizontalScroll(scrollState),
        horizontalArrangement = horizontalArrangement,
        content = content,
    )
}

/**
 * The Jump back in hero (home refresh, Dec 19, 2026): the
 * most recently played game as a Logo-style hero — hero art
 * behind, the game's logo layered on top — with the Resume
 * crack wrapped around the hero area only and, at Large, an
 * Also-recent 2x2 rail of the next four games from the
 * ranked list (slot 1 stays the #153 pick; the rail reads
 * slots 2..5).
 *
 * Layout: art column 19% (caption at its base), main column
 * (kicker, title, sub, Resume + Game details + Y chip), rail
 * 27% at Large. One widget, three sizes (widget-redesign
 * mockup Option A, Chris, Dec 19, 2026): Large (3+ rows) is
 * the full hero + 2x2 four-up rail; Medium (2 rows) is
 * banner-clean — the hero banner only, no Also-recent rail;
 * Small (1 row) compacts to art + title +
 * Resume pill with no rail. Tiles under 8 columns wide drop
 * the rail at any height.
 * The crack is the BANNER variant clipped to the hero area
 * (art + main), never the rail; pulse/seal timing is the
 * Resume system's own.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun JumpBackInHeroCard(
    size: TileSize,
    widget: HomeWidget,
    game: GameEntry?,
    alsoRecent: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    editing: Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onPickUp: () -> Unit,
    onFocusedItem: (FocusedHomeItem?) -> Unit,
    apps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
) {
    val accent = LocalAccentColor.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val lookCfg = LocalGameLook.current
    val reduceEffects = LocalReduceEffects.current
    val resumeUi = LocalResumeUi.current
    val retroshelfStatus by com.overclocked.launcher.data.Retroshelf.statusByTarget.collectAsState()
    val retroshelfLinked by com.overclocked.launcher.data.Retroshelf.state.collectAsState()
    val resumeKey = game?.let { if (it.id.startsWith("app:")) it.id else "game:${it.id}" }
    val resumeRunning = resumeUi?.isRunning(resumeKey) == true
    val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
    var resumeFocused by remember { mutableStateOf(false) }
    var cardFocused by remember { mutableStateOf(false) }
    // Dec 31 crack layering: the hero crack must paint in
    // HomeWidgetCard's overlay slot (drawn after the focus-ring
    // sibling), like the Home pin fixed in PR #268. Inside content()
    // the ring halo painted over it. Hero bounds are captured so the
    // overlay crack keeps the exact hero-area geometry in both the
    // glass face and the non-glass HeroArea layouts.
    var heroBounds by remember { mutableStateOf<Rect?>(null) }
    var overlayOrigin by remember { mutableStateOf<Offset?>(null) }
    val crackDensity = LocalDensity.current
    var railOffset by remember(alsoRecent.map { it.id }) { mutableIntStateOf(0) }
    LaunchedEffect(alsoRecent.size, cardFocused, editing, reduceEffects) {
        if (alsoRecent.size <= 4 || editing || reduceEffects) return@LaunchedEffect
        while (true) {
            delay(4000)
            railOffset = (railOffset + 4) % alsoRecent.size
        }
    }
    val lookArt = game?.let {
        rememberLookArt(context, com.overclocked.launcher.data.GameHomeLook.HERO, gameArtwork[it.id], gameHeroArtwork[it.id], null, maxDim = 640)
    }
    val heroLogo = game?.let { rememberArtworkBitmap(context, lookCfg.logo[it.id], maxDim = 480) }
    val entry = game?.let { playtime[if (it.id.startsWith("app:")) it.id else "game:${it.id}"] }
    val caption = game?.let {
        when {
            it.id.startsWith("app:") -> "Android game"
            it.system == com.overclocked.launcher.data.GameSystem.PC -> "Steam / PC"
            else -> "${it.system.label} · ${it.system.defaultEmulator}"
        }
    }
    // R2 Bug 4 (Dec 20): entry focus for this tile is the
    // Play pill, never the whole card (the giant ring
    // around hero + Also Recent). The card container is
    // not a D-pad stop while a game is loaded; the inner
    // focus group's enter redirect lands on Play, and
    // D-pad travel reaches the rail cells from there.
    // R3 hotfix: the Play pill is this tile's primary
    // stop — it carries the section's primary requester
    // so entry/traversal claims land here, never on the
    // card container or a focus group.
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val playFocus = primaryFocusRequester
        ?: remember { androidx.compose.ui.focus.FocusRequester() }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        artVariant = true,
        containerFocusable = game == null,
        onClick = { if (!editing && game != null) onLaunchGame(game) },
        onLongClick = onPickUp,
        onFocused = { onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game?.id)) },
        onFocusState = { resumeFocused = it },
        overlay = {
            if (resumeIndicator && resumeUi != null) {
                Box(
                    Modifier.fillMaxSize().onGloballyPositioned {
                        overlayOrigin = it.positionInRoot()
                    }
                ) {
                    val bounds = heroBounds
                    val origin = overlayOrigin
                    if (bounds != null && origin != null) {
                        RunningIndicator(
                            modifier = Modifier
                                .offset(
                                    x = with(crackDensity) { (bounds.left - origin.x).toDp() },
                                    y = with(crackDensity) { (bounds.top - origin.y).toDp() },
                                )
                                .size(
                                    with(crackDensity) { bounds.width.toDp() },
                                    with(crackDensity) { bounds.height.toDp() },
                                ),
                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                            variant = IndicatorVariant.BANNER,
                            focused = resumeFocused,
                            seed = resumeKey ?: "jump",
                            targetKey = resumeKey,
                        )
                    }
                }
            }
        },
    ) {
        if (isGlassTheme() && game != null) {
            val cols = size.spanCols()
            val rows = size.cellRows(LocalHomeCellDp.current)
            val recentGames = alsoRecent
                .filter { it.id != game.id }
                .distinctBy { it.title.lowercase() }
                .take(4)
            val recent = recentGames.map { g ->
                val scraped = rememberArtworkBitmap(context, gameArtwork[g.id] ?: gameHeroArtwork[g.id], maxDim = 240)
                val fallbackIcon = if (scraped == null && g.id.startsWith("app:")) {
                    apps.firstOrNull { it.packageName == g.id.removePrefix("app:") }?.icon
                } else null
                Triple(
                    g.title,
                    if (g.id.startsWith("app:")) "Android · today" else "${g.system.label} · today",
                    scraped ?: fallbackIcon,
                )
            }
            androidx.compose.runtime.SideEffect { innerControlsReporter(true) }
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        heroBounds = Rect(
                            it.positionInRoot(),
                            Size(it.size.width.toFloat(), it.size.height.toFloat()),
                        )
                    }
                    .then(if (resumeKey != null) Modifier.registerResumeTile(resumeKey) else Modifier)
                    .focusGroup()
                    .focusProperties {
                        enter = {
                            if (editing) androidx.compose.ui.focus.FocusRequester.Cancel
                            else playFocus
                        }
                    },
            ) {
                KitJumpFace(
                    cols = cols,
                    rows = rows,
                    title = game.title,
                    meta = listOfNotNull(caption, entry?.let { playtimeAgoLabel(it.lastPlayedEpochMs) }.orEmpty().ifBlank { null }, entry?.totalMinutes?.takeIf { it > 0 }?.let { "${formatPlaytime(it)} played" }).joinToString(" · "),
                    running = resumeRunning,
                    art = lookArt?.art,
                    recent = recent,
                    resumeLabel = themePlayLabel(LocalRiftTheme.current, resumeRunning),
                    onRecentClick = { index -> recentGames.getOrNull(index)?.let(onLaunchGame) },
                    playFocus = playFocus,
                    editing = editing,
                    onPlay = { onLaunchGame(game) },
                    onDetails = { onOpenGameDetails(game) },
                    onOptions = onPickUp,
                    onPlayFocused = { focusedPlay ->
                        resumeFocused = focusedPlay
                        primaryFocusReporter(focusedPlay)
                        if (focusedPlay) onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game.id))
                    },
                    onRecentFocused = { index ->
                        recentGames.getOrNull(index)?.let { recentGame ->
                            onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = recentGame.id))
                        }
                    },
                )
                // Crack paints in the overlay slot above (Dec 31),
                // after the focus ring, at these hero bounds.
            }
            return@HomeWidgetCard
        }
        if (game == null) {
            androidx.compose.runtime.SideEffect { innerControlsReporter(false) }
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                WidgetTitle("Jump back in")
                Spacer(Modifier.height(4.dp))
                Text("No games yet. Link a ROM folder.", style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = OverclockedColors.TextMuted)
            }
        } else {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .focusGroup()
                    .focusProperties {
                        enter = {
                            if (editing) androidx.compose.ui.focus.FocusRequester.Cancel
                            else playFocus
                        }
                    }
                    .onFocusChanged { cardFocused = it.hasFocus }
            ) {
                val tileW = maxWidth.value
                val tileH = maxHeight.value
                val aspect = if (tileH > 0f) tileW / tileH else 1f
                val tiny = tileH < 110f || tileW < 200f
                val stacked = !tiny && aspect < 1.5f && tileH >= 200f
                val railFitsWide = tileW * 0.30f >= 108f && tileH >= 96f
                val showRail = !tiny && alsoRecent.isNotEmpty() && (stacked || railFitsWide)
                val railGames = if (!showRail) emptyList() else List(minOf(4, alsoRecent.size)) { i -> alsoRecent[(railOffset + i) % alsoRecent.size] }
                val compactMode = tiny || !(stacked && showRail) && !showRail && tileH < 150f
                androidx.compose.runtime.SideEffect {
                    innerControlsReporter(!compactMode || showRail)
                }
                @Composable
                fun HeroArea(modifier: Modifier, compactHero: Boolean) {
                    Box(
                        modifier
                            .onGloballyPositioned {
                                heroBounds = Rect(
                                    it.positionInRoot(),
                                    Size(it.size.width.toFloat(), it.size.height.toFloat()),
                                )
                            }
                            .then(if (resumeKey != null) Modifier.registerResumeTile(resumeKey) else Modifier)
                    ) {
                        val heroArt = lookArt?.art
                        if (heroArt != null) {
                            ArtworkImage(bitmap = heroArt, fit = ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                        } else {
                            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), Color(0xFF1A1920)))))
                        }
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color(0xCC121116), 0.45f to Color(0x80121116), 1f to Color(0xE6121116))))
                        // Crack paints in the overlay slot (Dec 31),
                        // after the focus ring and this scrim, at the
                        // captured HeroArea bounds.
                        if (resumeRunning && !compactHero) {
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 12.dp).clip(RoundedCornerShape(999.dp)).background(accent).padding(horizontal = 9.dp, vertical = 4.dp)) {
                                Text("RESUME", style = sans(9.5f, 800, accent.readableOn()), maxLines = 1)
                            }
                        }
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxWidth(if (compactHero) 0.24f else 0.19f).fillMaxHeight()) {
                                if (heroLogo != null) {
                                    androidx.compose.foundation.Image(bitmap = heroLogo, contentDescription = game.title, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 8.dp).height((size.heightDp * 0.34f).coerceIn(24f, 64f).dp))
                                }
                            }
                            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (resumeRunning) {
                                        Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFF5FD08A)))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (resumeRunning) themeJumpKicker(LocalRiftTheme.current) + " · RUNNING" else themeJumpKicker(LocalRiftTheme.current), style = mono(9.5f, 700, Color(0xFFB9B4C2), 0.2f), maxLines = 1)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(game.title, style = com.overclocked.launcher.controlcenter.riftTitle(if (compactHero) 17f else if (tileH < 220f) 20f else 24f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!compactHero) {
                                    val sub = buildString {
                                        append(caption ?: "")
                                        val ago = entry?.let { playtimeAgoLabel(it.lastPlayedEpochMs) }.orEmpty()
                                        if (ago.isNotEmpty()) { if (isNotEmpty()) append(" · "); append(ago.replaceFirstChar { it.uppercase() }) }
                                        val mins = entry?.totalMinutes ?: 0
                                        if (mins > 0) { if (isNotEmpty()) append(" · "); append("${formatPlaytime(mins)} played") }
                                        if (resumeRunning) { if (isNotEmpty()) append(" · "); append("Running now") }
                                        if (retroshelfLinked.linked) {
                                            when (retroshelfStatus[retroshelfTargetKey(game)]) {
                                                com.overclocked.launcher.data.Retroshelf.MatchStatus.MATCHED -> { if (isNotEmpty()) append(" · "); append("Synced") }
                                                com.overclocked.launcher.data.Retroshelf.MatchStatus.UNMATCHED -> { if (isNotEmpty()) append(" · "); append("Unmatched") }
                                                com.overclocked.launcher.data.Retroshelf.MatchStatus.PENDING -> { if (isNotEmpty()) append(" · "); append("Pending") }
                                                else -> Unit
                                            }
                                        }
                                    }
                                    Text(sub, style = sans(11.5f, 700, OverclockedColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(if (compactHero) 6.dp else 10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .focusProperties { canFocus = !editing }
                                            .focusRequester(playFocus)
                                            .onFocusChanged {
                                                resumeFocused = it.isFocused
                                                primaryFocusReporter(it.isFocused)
                                                if (it.isFocused) onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game.id))
                                            }
                                            .focusOutline(999.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(accent)
                                            .foundationCombinedClickable(onClick = { if (!editing) onLaunchGame(game) }, onLongClick = onPickUp)
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(com.overclocked.launcher.controlcenter.CcIcons.Play, null, tint = accent.readableOn(), modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(themePlayLabel(LocalRiftTheme.current, resumeRunning), style = sans(12.5f, 800, accent.readableOn()), maxLines = 1)
                                        }
                                    }
                                    if (!compactHero) {
                                        HomePlainChip(themeDetailsLabel(LocalRiftTheme.current), onClick = { if (!editing) onOpenGameDetails(game) }, onLongClick = onPickUp, onFocused = { onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game.id)) })
                                        HomePlainChip("X · Options")
                                    }
                                }
                            }
                        }
                        // Hero already has the Resume button. The extra A Resume chip is omitted.
                    }
                }
                @Composable
                fun RailArea(modifier: Modifier) {
                    Column(modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                        WidgetTitle("Also recent")
                        Spacer(Modifier.height(8.dp))
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            railGames.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { recent ->
                                        JumpBackInRailCell(game = recent, playtime = playtime, gameArtwork = gameArtwork, gameHeroArtwork = gameHeroArtwork, editing = editing, onLaunchGame = onLaunchGame, onPickUp = onPickUp, onFocused = { onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = recent.id)) }, modifier = Modifier.weight(1f).fillMaxHeight(), apps = apps)
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                when {
                    tiny -> HeroArea(Modifier.fillMaxSize(), compactHero = true)
                    stacked && showRail -> Column(Modifier.fillMaxSize()) {
                        HeroArea(Modifier.weight(0.58f).fillMaxWidth(), compactHero = false)
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                        RailArea(Modifier.weight(0.42f).fillMaxWidth())
                    }
                    showRail -> Row(Modifier.fillMaxSize()) {
                        HeroArea(Modifier.weight(if (tileW < 420f) 0.60f else 0.70f).fillMaxHeight(), compactHero = false)
                        Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.08f)))
                        RailArea(Modifier.weight(if (tileW < 420f) 0.40f else 0.30f).fillMaxHeight())
                    }
                    else -> HeroArea(Modifier.fillMaxSize(), compactHero = tileH < 150f)
                }
            }
        }
    }
}

/** One Also-recent cell: cover art, name + last-played meta, launches on tap. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JumpBackInRailCell(
    game: GameEntry,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    editing: Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onPickUp: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    apps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
) {
    val scraped = rememberArtworkBitmap(
        androidx.compose.ui.platform.LocalContext.current,
        gameArtwork[game.id] ?: gameHeroArtwork[game.id],
        maxDim = 320
    )
    val art = scraped ?: if (game.id.startsWith("app:")) {
        apps.firstOrNull { it.packageName == game.id.removePrefix("app:") }?.icon
    } else null
    val retroshelfStatus by com.overclocked.launcher.data.Retroshelf.statusByTarget.collectAsState()
    val retroshelfLinked by com.overclocked.launcher.data.Retroshelf.state.collectAsState()
    val meta = jumpBackInMeta(game, playtime).let { base ->
        val sync = if (retroshelfLinked.linked) {
            when (retroshelfStatus[retroshelfTargetKey(game)]) {
                com.overclocked.launcher.data.Retroshelf.MatchStatus.MATCHED -> "Synced"
                com.overclocked.launcher.data.Retroshelf.MatchStatus.UNMATCHED -> "Unmatched"
                com.overclocked.launcher.data.Retroshelf.MatchStatus.PENDING -> "Pending"
                else -> null
            }
        } else null
        if (sync.isNullOrBlank() || base.contains(sync)) base else "$base · $sync"
    }
    Box(
        modifier = modifier
            .focusProperties { canFocus = !editing }
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .foundationCombinedClickable(
                onClick = { if (!editing) onLaunchGame(game) },
                onLongClick = onPickUp
            )
    ) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = game.title,
                contentScale = if (scraped == null) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            GamePlaceholderArt(game, LocalAccentColor.current, Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color(0xD9121116)
                    )
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints {
                val cellW = maxWidth.value
                val cellH = maxHeight.value
                Column {
                    Text(
                        game.title,
                        style = sans(if (cellW < 64f) 9.5f else 11f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val secondary = meta.takeIf { it.isNotBlank() && !it.equals(game.title, ignoreCase = true) }
                    if (cellH >= 64f && secondary != null) {
                        Text(
                            secondary,
                            style = sans(9.5f, 700, OverclockedColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().homeGlassBorderOverlay(12.dp))
    }
}

/** Also-recent meta line: last-played age, else the platform. */
private fun jumpBackInMeta(game: GameEntry, playtime: Map<String, PlaytimeEntry>): String {
    val entry = playtime[if (game.id.startsWith("app:")) game.id else "game:${game.id}"]
    return entry?.let { playtimeAgoLabel(it.lastPlayedEpochMs) }.orEmpty()
        .ifEmpty {
            when {
                game.id.startsWith("app:") -> "Android game"
                game.system == com.overclocked.launcher.data.GameSystem.PC -> "Steam / PC"
                else -> game.system.label
            }
        }
}

private fun retroshelfTargetKey(game: GameEntry): String =
    if (game.id.startsWith("app:")) game.id else "game:${game.id}"

/**
 * A stat tile living in the widgets flow (v0.1.7, item 7): a stat
 * dragged out of the strip becomes a STAT widget. Same card, same
 * values, same tap behavior as in the strip — tap opens its detail
 * sheet. Home refresh (Dec 19, 2026): the plain Battery stat
 * widget is removed — Battery Forecast is the only battery
 * widget, and placed battery stats migrate to it (the strip's
 * battery readout is home chrome and stays in the strip).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatWidgetCard(
    statKey: String,
    size: TileSize,
    gamesCount: Int,
    games: List<GameEntry> = emptyList(),
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameArtworkFit: Map<String, ArtworkFit> = emptyMap(),
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    // v0.3.3: the Games widget shows your library as box art / hero / collage.
    val gamesStyle = LocalGamesWidgetStyle.current
    if (statKey == "games" && games.isNotEmpty() &&
        gamesStyle != com.overclocked.launcher.data.GamesWidgetStyle.OFF
    ) {
        GamesLibraryWidgetCard(
            style = gamesStyle, games = games, gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork, gameArtworkFit = gameArtworkFit,
            size = size, editing = editing, onTap = onTap, onLongPress = onLongPress,
            onFocused = onFocused
        )
        return
    }
    // Mockup conformance (Dec 19, 2026): the storage stat
    // keeps the stat face at every height (the mockup stat
    // never becomes the big Storage widget).
    // stat wears the Storage stat face — "Storage · Internal"
    // eyebrow, free space big, the same green/coral-at-85%
    // bar as the big Storage widget — instead of the plain
    // strip value. (The battery stat is gone: the repository
    // migrates it to Battery Forecast, so no legacy battery
    // face remains to render.)
    if (statKey == "storage") {
        StorageStatFace(
            size = size, editing = editing,
            onTap = onTap, onLongPress = onLongPress, onFocused = onFocused
        )
        return
    }
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val subtext = if (statKey == "games" && gamesCount == 0) "link a ROM folder" else null
    StatCard(
        kicker = when (statKey) {
            "storage" -> "Storage"
            else -> "Games"
        },
        value = when (statKey) {
            "storage" -> storageSummary()
            else -> "$gamesCount in library"
        },
        subtext = subtext,
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .focusProperties { canFocus = !editing }
            .then(
                if (primaryFocusRequester != null) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                primaryFocusReporter(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline(16.dp)
            .clip(RoundedCornerShape(16.dp))
            .foundationCombinedClickable(
                onClick = { if (!editing) onTap() },
                onLongClick = onLongPress
            )
    )
}

/**
 * The Storage stat face (mockup "Storage · Stat"): internal
 * volume only, free space leading, one bar in the big
 * Storage widget's language (green with headroom, coral at
 * 85%+ full). Same tap/long-press/focus contract as the
 * strip stat it replaces at this size.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StorageStatFace(
    size: TileSize,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val (total, free, used) = storageStats()
    val fraction = if (total > 0) used.toFloat() / total.toFloat() else 0f
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = { if (!editing) onTap() },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitStorageStatFace(
                size.spanCols(), size.gridRows(),
                formatGbWhole(free).filter { it.isDigit() || it == '.' }.ifBlank { formatGbWhole(free) },
                formatGbWhole(total),
                fraction,
            )
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            WidgetTitle("Storage · Internal")
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatGbWhole(free),
                    style = com.overclocked.launcher.controlcenter.riftTitle(
                        22f, 800, OverclockedColors.TextPrimary
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "free of ${formatGbWhole(total)}",
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            WidgetBar(fraction, if (fraction >= 0.85f) accent else WidgetGreen)
        }
    }
}

/** Whole gigabytes for the mockup's storage lines ("412 GB"). */
private fun formatGbWhole(bytes: Long): String =
    "%.0f GB".format(bytes / 1_000_000_000.0)

/**
 * Live-ticking clock widget (mockup conformance, Chris
 * Dec 19, 2026): the card hugs its content at every size —
 * the time scales to the tile so no size leaves dead space
 * around small text. Small is the time only. Medium adds
 * the day eyebrow above and the date below. Large adds
 * seconds to the time and a context-chip row under the
 * date. The mockup's Large chips are sunset / cafe context;
 * Rift has no location source (and no cafe-hours data in
 * the app), so the chips carry real date context instead —
 * day of year and ISO week — the standing deviation Chris
 * already accepted for this widget. X still toggles
 * 12h/24h via the widget target; the tick wakes once a
 * second only at Large (seconds on screen), once a minute
 * otherwise. The tile footprint itself is grid-owned; the
 * shrink-wrap here is the content block filling it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClockWidgetCard(
    size: TileSize,
    twelveHour: Boolean = false,
    editing: Boolean = false,
    onToggleHourFormat: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {},
) {
    // Size classes by grid footprint. Bug 7 (Dec 20,
    // 2026): the shrink-wrap presets are S 4x1 (time
    // only), M 6x2 (day/time/date), L 8x3 (seconds +
    // chips), so the classes read the real height:
    // one row (or under 120dp) is Small; Large needs
    // the height its seconds + chips occupy. Migrated
    // 4x3 clocks land in Medium and gain their day/date
    // lines instead of reading as Small.
    val cellRows = size.cellRows(LocalHomeCellDp.current)
    val small = cellRows <= 1 || size.heightDp < 120f
    val large = !small && size.heightDp >= 210f && size.spanCols() >= 5
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(large) {
        while (true) {
            if (large) {
                // Seconds are on screen: wake on the second.
                delay(1000L - (System.currentTimeMillis() % 1000L))
            } else {
                // HH:mm + date only, so wake once a minute.
                delay(millisToNextMinute(System.currentTimeMillis()))
            }
            now = LocalDateTime.now()
        }
    }
    // X toggles 12h/24h; the choice rides the widget target.
    // The AM/PM rides as its own smaller accent span, like
    // the mockup, instead of trailing the digits at full size.
    val mainPattern = when {
        twelveHour && large -> "h:mm:ss"
        twelveHour -> "h:mm"
        large -> "HH:mm:ss"
        else -> "HH:mm"
    }
    val timeText = now.format(DateTimeFormatter.ofPattern(mainPattern))
    val ampmText = if (twelveHour) {
        now.format(DateTimeFormatter.ofPattern("a"))
    } else {
        ""
    }
    val dayText = now.format(DateTimeFormatter.ofPattern("EEEE"))
    val dateText = now.format(DateTimeFormatter.ofPattern("MMMM d, yyyy"))
    val accent = LocalAccentColor.current
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        preClickable = Modifier.widgetXOption(editing, onToggleHourFormat),
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            val cols = size.spanCols()
            val rows = size.gridRows()
            val step = kitStepFor("clock", cols, rows)
            val pattern = if (twelveHour) "h:mm" else "HH:mm"
            KitClockFace(
                cols, rows,
                now.format(DateTimeFormatter.ofPattern(pattern)),
                if (step >= 2) now.format(DateTimeFormatter.ofPattern("ss")).let { ":$it" } else null,
                now.format(DateTimeFormatter.ofPattern("EEEE")),
                now.format(DateTimeFormatter.ofPattern("MMMM d, yyyy")),
            )
            return@HomeWidgetCard
        }
        // Shrink-wrap: measure the tile, scale the time to
        // fill it (height share by size class, capped so
        // the digits plus the AM/PM span fit the width),
        // and center the whole content block.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tileW = maxWidth.value
            val tileH = maxHeight.value
            val heightShare = when {
                small -> 0.52f
                large -> 0.32f
                else -> 0.40f
            }
            // ~0.60em average glyph advance for the display
            // face at weight 800, plus the 32dp of padding;
            // the AM/PM span adds roughly 1.4 glyphs.
            val glyphs = timeText.length + if (ampmText.isEmpty()) 0f else 1.4f
            val widthCap = (tileW - 32f) / (glyphs * 0.60f)
            val timeSize = minOf(tileH * heightShare, widthCap).coerceIn(20f, 88f)
            val dateSize = (timeSize * 0.30f).coerceIn(11f, 20f)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = if (small) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                if (!small) {
                    val clockPack = LocalRiftTheme.current
                    val clockBase = themeBaseId(clockPack)
                    Text(
                        when (clockBase) {
                            "cyber" -> "// SYS_CLOCK"
                            "bit" -> "CLOCK"
                            "field" -> "CLOCK"
                            "zine" -> "Clock"
                            else -> dayText.uppercase()
                        },
                        style = mono(
                            (dateSize * 0.82f).coerceAtLeast(9.5f), 700,
                            OverclockedColors.TextMuted, 0.2f
                        ),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val clockPack = LocalRiftTheme.current
                    val clockInk = when (themeBaseId(clockPack)) {
                        "bit" -> Color(0xFFFFD23F)
                        "field" -> Color(0xFFFF5A1F)
                        "cyber" -> Color(clockPack.ink)
                        else -> OverclockedColors.TextPrimary
                    }
                    Text(
                        timeText,
                        style = com.overclocked.launcher.controlcenter.riftTitle(
                            timeSize, 800, clockInk
                        ),
                        maxLines = 1
                    )
                    if (ampmText.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            ampmText,
                            style = com.overclocked.launcher.controlcenter.riftTitle(
                                (timeSize * 0.38f).coerceAtLeast(11f), 800, accent
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = (timeSize * 0.08f).dp)
                        )
                    }
                }
                if (!small) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        dateText,
                        style = com.overclocked.launcher.controlcenter.sans(
                            dateSize, 700, OverclockedColors.TextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (large) {
                    // Context chips (mockup): real date
                    // context in place of the sunset/cafe
                    // chips Rift has no source for.
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomePlainChip("Day ${now.dayOfYear} of ${now.year}")
                        HomePlainChip(
                            "Week " + now.get(WeekFields.ISO.weekOfWeekBasedYear())
                        )
                        HomePlainChip(if (twelveHour) "12H" else "24H")
                    }
                }
            }
        }
    }
}

/**
 * Photo widget — an image picked from storage (SAF,
 * persisted permission). Mockup conformance (Dec 19,
 * 2026): the picture stays chrome-free; the redesign is
 * the actions — X toggles Fit / Fill (persisted in the
 * target, see [parsePhotoTarget]) and a broken photo gets
 * a glass placeholder with a Change photo action instead
 * of dead text. Re-picking runs through
 * [onChangePhoto] (MainActivity's OpenDocument launcher
 * retargets this widget; the X panel's Change photo row
 * calls the same hook).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    editing: Boolean = false,
    onToggleFit: () -> Unit = {},
    onChangePhoto: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val (photoUri, fitWhole) = parsePhotoTarget(widget.target)
    val bitmap = rememberPhotoBitmap(context, photoUri)
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        artVariant = true,
        containerFocusable = bitmap != null || isGlassTheme(),
        preClickable = Modifier.widgetXOption(editing, onToggleFit),
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitPhotoFace(bitmap, widget.label, kitStepFor("photo", size.spanCols(), size.gridRows()) >= 2)
            return@HomeWidgetCard
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = widget.label,
                contentScale = if (fitWhole) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WidgetTitle("Photo")
                Spacer(Modifier.height(6.dp))
                Text(
                    "This photo can't be opened anymore.",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                HomeAccentChip(
                    "Change photo",
                    modifier = Modifier
                        .then(
                            if (primaryFocusRequester != null) {
                                Modifier.focusRequester(primaryFocusRequester)
                            } else Modifier
                        )
                        .onFocusChanged { primaryFocusReporter(it.isFocused) },
                    onClick = { if (!editing) onChangePhoto() },
                    onLongClick = onLongPress,
                    onFocused = onFocused
                )
            }
        }
    }
}

/**
 * Playtime widget (v0.1.2): the most-played games/apps by accumulated
 * playtime, with their totals. The row count follows the tile height.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaytimeWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    editing: Boolean = false,
    onTap: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val retroshelfStatus by com.overclocked.launcher.data.Retroshelf.statusByTarget.collectAsState()
    val retroshelfLinked by com.overclocked.launcher.data.Retroshelf.state.collectAsState()
    val ranked = playtime.entries.filter { it.value.totalMinutes > 0 }.sortedByDescending { it.value.totalMinutes }.take(10)
    val topMax = ranked.maxOfOrNull { it.value.totalMinutes }?.coerceAtLeast(1) ?: 1
    val totalAll = playtime.values.sumOf { it.totalMinutes }
    // Bug 9 audit (Dec 20, 2026): capacity was a fixed
    // count by size class (S 2 / M 3 / L 4), so a tall
    // square-grid tile showed four rows over dead space.
    // Capacity now derives from the tile's real height
    // (42dp pitch under the header/footer chrome, the
    // Next Unlocks rule), and the row pitch still
    // shrinks to fit what the height allows.
    val cellRows = size.cellRows(LocalHomeCellDp.current)
    val large = cellRows >= 5 || size.heightDp >= 260f
    var capacity = (((size.heightDp - 76f) + 8f) / 42f).toInt().coerceIn(2, 8)
    var rowH = ((size.heightDp - 76f - (capacity - 1) * 8f) / capacity).coerceIn(24f, 46f)
    if (rowH <= 24.5f && capacity > 2) {
        capacity -= 1
        rowH = ((size.heightDp - 76f - (capacity - 1) * 8f) / capacity).coerceIn(24f, 46f)
    }
    val pitch = rowH + 8f
    val overflow = ranked.size > capacity
    var cardFocused by remember { mutableStateOf(false) }
    val reduceEffects = LocalReduceEffects.current
    val moving = overflow && !cardFocused && !editing && !reduceEffects
    val busiestDay = remember(playtime) {
        val counts = mutableMapOf<java.time.DayOfWeek, Int>()
        playtime.values.forEach { e -> e.playedDays.forEach { d -> val dow = java.time.LocalDate.ofEpochDay(d).dayOfWeek; counts[dow] = (counts[dow] ?: 0) + 1 } }
        counts.maxByOrNull { it.value }?.key
    }
    val totalSessions = playtime.values.sumOf { it.sessions }
    HomeWidgetCard(heightDp = size.heightDp, editing = editing, onClick = onTap, onLongClick = onLongPress, onFocused = onFocused, onFocusState = { cardFocused = it }) {
        if (isGlassTheme()) {
            val rows = ranked.take(if (kitStepFor("playtime", size.spanCols(), size.gridRows()) == 0) 2 else 4).map { entry ->
                val key = entry.key
                val title = games.firstOrNull { it.id == key.removePrefix("game:") || "game:${it.id}" == key || it.id == key }?.title
                    ?: apps.firstOrNull { it.packageName == key.removePrefix("app:") || "app:${it.packageName}" == key }?.label
                    ?: key
                Triple(title, "", formatPlaytime(entry.value.totalMinutes))
            }
            KitListFace("Most Played", "All time", rows, size.spanCols(), size.gridRows())
            return@HomeWidgetCard
        }
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { WidgetTitle("Playtime") }
                if (totalAll > 0) Text("${formatPlaytime(totalAll)} all time", style = sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (ranked.isEmpty()) {
                Text("No playtime yet. Launch a game or app and it shows up here.", style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = OverclockedColors.TextMuted)
            } else {
                val visibleRows = minOf(ranked.size, capacity)
                Box(Modifier.fillMaxWidth()) {
                    AutoScrollColumn(autoScroll = moving, stepDp = pitch.dp, modifier = Modifier.fillMaxWidth().height((visibleRows * rowH + (visibleRows - 1) * 8f).dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ranked.forEachIndexed { index, (key, entry) ->
                            val game = games.firstOrNull { "game:${it.id}" == key }
                            val app = apps.firstOrNull { "app:${it.packageName}" == key }
                            val label = game?.title ?: app?.label ?: key.removePrefix("game:").removePrefix("app:")
                            Row(modifier = Modifier.fillMaxWidth().height(rowH.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}", style = sans(13f, 800, if (index == 0) accent else OverclockedColors.TextMuted), maxLines = 1, modifier = Modifier.width(20.dp))
                                if (game != null) {
                                    WidgetGameThumb(game, gameArtwork[game.id] ?: gameHeroArtwork[game.id], Modifier.width((rowH * 0.72f).dp).height(rowH.dp))
                                } else if (app != null) {
                                    AppIconTile(app.label, app.icon, rowH.dp, packageName = app.packageName)
                                } else {
                                    Box(Modifier.width((rowH * 0.72f).dp).height(rowH.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.06f)))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(label, style = sans(13.5f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(5.dp))
                                    WidgetBar(entry.totalMinutes.toFloat() / topMax.toFloat(), accent, heightDp = 7f)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatPlaytime(entry.totalMinutes), style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1)
                                    val syncKey = game?.let { retroshelfTargetKey(it) } ?: app?.packageName?.let { "app:$it" }
                                    val sync = if (retroshelfLinked.linked && syncKey != null) {
                                        when (retroshelfStatus[syncKey]) {
                                            com.overclocked.launcher.data.Retroshelf.MatchStatus.MATCHED -> "Synced"
                                            com.overclocked.launcher.data.Retroshelf.MatchStatus.UNMATCHED -> "Unmatched"
                                            com.overclocked.launcher.data.Retroshelf.MatchStatus.PENDING -> "Pending"
                                            else -> null
                                        }
                                    } else null
                                    if (!sync.isNullOrBlank()) {
                                        Text(sync, style = sans(10f, 700, OverclockedColors.TextMuted), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (moving) "Auto-scrolling · focus pauses" else if (overflow) "Paused" else "All shown", style = sans(10.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
                if (large && (busiestDay != null || totalSessions > 0)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(buildString {
                        if (busiestDay != null) append("Busiest: ${busiestDay.name.lowercase().replaceFirstChar { it.uppercase() }}")
                        if (totalSessions > 0 && totalAll > 0) { if (isNotEmpty()) append(" · "); append("Avg session ${formatPlaytime(totalAll / totalSessions)}") }
                    }, style = sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1)
                }
            }
        }
    }
}


/**
 * Build 36: a pinned Android app on home. Same look options as a pinned game (box cover, hero
 * image, logo) from the same art storage keyed per package; X opens the look menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PinnedAppTile(
    widget: HomeWidget,
    icon: androidx.compose.ui.graphics.ImageBitmap?,
    installed: Boolean = true,
    heightDp: Float,
    editing: Boolean,
    onLaunchApp: (String) -> Unit,
    onPickUp: () -> Unit,
    onFocusedItem: (FocusedHomeItem?) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lookCfg = LocalGameLook.current
    val pkg = widget.target
    val look = com.overclocked.launcher.data.GameHomeLook.of(lookCfg.appLooks[pkg])
    val tileMaxDim = (heightDp * androidx.compose.ui.platform.LocalDensity.current.density * 1.5f).toInt().coerceIn(320, 640)
    val lookArt = rememberLookArt(context, look, LocalAppArtwork.current[pkg], lookCfg.appHero[pkg], lookCfg.appLogo[pkg], maxDim = tileMaxDim)
    val art = lookArt.art
    val logoArt = lookArt.logo
    // Rift Resume: cracked edge when this app is the running session.
    val resumeUi = LocalResumeUi.current
    val resumeRunning = resumeUi?.isRunningPackage(pkg) == true
    val resumeIndicator = resumeUi?.indicatorVisible(null, pkg) == true
    var resumeFocused by remember { mutableStateOf(false) }
    HomeWidgetCard(
        heightDp = heightDp,
        editing = editing,
        artVariant = art != null || logoArt != null,
        preClickable = Modifier
            .registerResumeTile("app:$pkg")
            .testTag("pinned-app-$pkg")
            // Build 36: X is the style button on a pinned app too: it opens the look menu.
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.ButtonX || editing) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) lookCfg.onStyleApp(widget.label, pkg)
                true
            },
        onClick = { if (!editing && installed) onLaunchApp(pkg) },
        onLongClick = onPickUp,
        onFocused = { onFocusedItem(FocusedHomeItem(widgetId = widget.id, appPackage = pkg)) },
        onFocusState = { resumeFocused = it },
        overlay = {
            if (resumeIndicator && resumeUi != null) {
                RunningIndicator(
                    modifier = Modifier.fillMaxSize(),
                    sealStartMs = resumeUi.sealStartFor(null, pkg),
                    variant = IndicatorVariant.ICON,
                    focused = resumeFocused,
                    seed = pkg,
                    packageName = pkg,
                )
            }
        },
    ) {
        if (isGlassTheme()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val face = look.resolvedFace(maxWidth.value, maxHeight.value)
                val showLogo = (look == com.overclocked.launcher.data.GameHomeLook.LOGO || face == com.overclocked.launcher.data.HomeArtFace.HERO_LOGO) && logoArt != null
                if (lookArt.hold) {
                    Box(Modifier.fillMaxSize())
                } else if (face == com.overclocked.launcher.data.HomeArtFace.ICON && art == null && logoArt == null) {
                    KitAppFace(widget.size.spanCols(), widget.size.gridRows(), widget.label, if (installed) "Android app" else "No longer installed", icon)
                } else if (art != null || logoArt != null) {
                    if (art != null) ArtworkImage(bitmap = art, fit = ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                    if (showLogo) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (art != null) 0.35f else 0f)))
                        androidx.compose.foundation.Image(
                            bitmap = logoArt!!,
                            contentDescription = widget.label,
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                        )
                    } else if (art != null && heightDp >= 140f) {
                        Box(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0xD9121116)))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(widget.label, style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    KitAppFace(widget.size.spanCols(), widget.size.gridRows(), widget.label, if (installed) "Android app" else "No longer installed", icon)
                }
            }
            return@HomeWidgetCard
        }
        Box(modifier = Modifier.fillMaxSize()) {
        if (lookArt.hold) {
            Box(modifier = Modifier.fillMaxSize())
        } else if (art != null || logoArt != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (art != null) ArtworkImage(bitmap = art, fit = ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                if (logoArt != null) {
                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = if (art != null) 0.35f else 0f)))
                    androidx.compose.foundation.Image(
                        bitmap = logoArt, contentDescription = widget.label,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(14.dp)
                    )
                }
            }
        } else {
            // v0.3.0: app icon (or a lettered tile) over its name.
            Column(
                modifier = Modifier.fillMaxSize().padding(10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box {
                    AppIconTile(widget.label, icon, (heightDp * 0.42f).coerceIn(28f, 64f).dp)
                }
                Spacer(Modifier.height(6.dp))
                Text(widget.label, style = com.overclocked.launcher.controlcenter.sans(11.5f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        // Home refresh: taller art pins carry their name over
        // a bottom scrim, like game pins.
        if (heightDp >= 140f && (art != null || logoArt != null)) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0xD9121116)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    widget.label,
                    style = sans(13f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (resumeRunning && resumeFocused && installed) ResumeChip(Modifier.fillMaxSize(), compact = true)
        if (!installed) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116).copy(alpha = 0.55f)))
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(widget.label, style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("No longer installed", style = sans(11f, 800, Color(0xFFFF8A7D)), maxLines = 1)
            }
        }
        }
    }
}

/** Build 35: package name -> custom icon art path. */
val LocalAppArtwork = androidx.compose.runtime.staticCompositionLocalOf<Map<String, String>> { emptyMap() }

/** v0.3.0: an app's real icon, or a lettered tile in a color derived from its name. */
@Composable
fun AppIconTile(label: String, icon: androidx.compose.ui.graphics.ImageBitmap?, size: Dp, modifier: Modifier = Modifier, packageName: String? = null) {
    // Squircle matching the All Apps tile back (18dp radius at the
    // 72dp icon size): icon and tile read as one shape, no
    // circle-inside-a-square. Shared by All Apps, pinned app
    // tiles and the picker, so they all match.
    val shape = RoundedCornerShape(size * 0.25f)
    // Build 35: a SteamGridDB picture chosen for this app replaces its icon.
    val custom = rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, packageName?.let { LocalAppArtwork.current[it] }, maxDim = 384)
    if (custom != null) {
        Image(custom, label, modifier = modifier.size(size).clip(shape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        return
    }
    if (icon != null) {
        Image(
            icon, label,
            modifier = modifier.size(size).clip(shape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        return
    }
    val hues = listOf(0xFF2E4A6B, 0xFF8A2F3A, 0xFF1F5C66, 0xFF2F5B3A, 0xFF6B4A2E, 0xFF4A3A6B, 0xFF6B2E55, 0xFF3A4652)
    val base = Color(hues[(label.hashCode() and 0x7fffffff) % hues.size])
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(base.copy(alpha = 1f), Color(0xFF16151B))))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(label.take(1).uppercase(), style = com.overclocked.launcher.controlcenter.sans(size.value * 0.42f, 800, Color.White))
    }
}

/**
 * 0.5.5: achievement progress for one game, as a home widget.
 *
 * Phase 6 (Dec 19, 2026, Chris's locked widget mockup): the
 * card gains a milestones source (Y Source row; the target's
 * "|milestones" suffix) showing this game's own per-game
 * milestones (Milestones.forGame — the same mapping the
 * Milestones tab's per-game summaries use), and its art
 * follows Pick for me sizing: Small is the scraped icon
 * filling the square with the source label, title, and
 * progress overlaid; Medium is the box-art face; Large is
 * hero + logo in a true 16:9 hero footprint (width derived
 * from the 16:9 ratio, art fitted to that aspect — never
 * stretched or crop-distorted) with next + recent/earned
 * rows under it. Tap launches the game at every size/source;
 * focus reporting is unchanged, so the Y rows stay reachable.
 */
@Composable
private fun AchievementGameWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    game: GameEntry?,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameIconArtwork: Map<String, String> = emptyMap(),
    comebackGameIds: Set<String> = emptySet(),
    editing: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val milestonesSource = parseAchievementGameTarget(widget.target).second
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    // Repaint on fresh unlocks: a pull that lands after
    // this card composed re-resolves instead of leaving
    // the pre-unlock snapshot on screen.
    val progressVersion by com.overclocked.launcher.data.RetroAchievements.progressVersion.collectAsState()
    var result by remember(widget.target, username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.ResolveResult?>(null)
    }
    LaunchedEffect(widget.target, username, progressVersion) {
        result = if (milestonesSource || game == null || username == null) null
        else com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
    }
    val progress = (result as? com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok)?.progress
    // Milestones source: this game's per-game milestones from
    // its own playtime entry. Backlog Breaker is excluded: its
    // progress needs the game's first-seen date, which the home
    // does not thread — showing "0 / 90 days" would misstate
    // the age; the Milestones tab shows it with real ages.
    val gameMilestones = remember(game?.id, playtime, comebackGameIds, milestonesSource) {
        val g = game
        if (!milestonesSource || g == null) {
            emptyList()
        } else {
            com.overclocked.launcher.data.Milestones.forGame(
                playtime["game:${g.id}"], g.title,
                com.overclocked.launcher.data.Milestones.GameMilestoneExtras(
                    comebackEarned = g.id in comebackGameIds
                )
            ).filter { it.def.id != "backlog-breaker" }
        }
    }
    val milestonesEarned = gameMilestones.count { it.unlocked }
    val nextMilestone = remember(gameMilestones) {
        com.overclocked.launcher.data.Milestones.nextMilestone(gameMilestones)
    }
    // Art loads mirror Pick for me (icon / cover / hero / logo).
    val lookCfg = LocalGameLook.current
    val tileMaxDim = (size.heightDp * LocalDensity.current.density * 1.5f)
        .toInt().coerceIn(320, 640)
    val heroBitmap = rememberArtworkLoad(
        context,
        game?.let { gameHeroArtwork[it.id] ?: lookCfg.hero[it.id] },
        tileMaxDim
    ).bitmap
    val logoBitmap = rememberArtworkLoad(
        context, game?.let { lookCfg.logo[it.id] }, minOf(tileMaxDim, 480)
    ).bitmap
    val coverBitmap = rememberArtworkLoad(
        context, game?.let { gameArtwork[it.id] }, tileMaxDim
    ).bitmap
    val iconBitmap = rememberArtworkLoad(
        context, game?.let { gameIconArtwork[it.id] }, 256
    ).bitmap
    val cellRows = size.cellRows(LocalHomeCellDp.current)
    // Fix round (Note 9): an explicit face pick from the X
    // panel sticks across resizes; Auto follows the size.
    val facePick = com.overclocked.launcher.data.achievementGameFace(widget.target)
    val small = facePick == "icon" || (facePick == null && cellRows <= 2 && size.spanCols() <= 2)
    // Art ladder (mockup): S icon / M box art / L hero +
    // logo. A wide, tall-enough tile takes the hero face
    // too — box art would crop to a sliver at that aspect.
    val largeFace = facePick == "hero" || (facePick == null && (cellRows >= 5 || (cellRows >= 3 && size.spanCols() >= 6)))
    val medium = facePick == "box" || (facePick == null && !small && !largeFace)
    val sourceLabel = if (milestonesSource) "MILESTONES" else "ACHIEVEMENTS"
    val chipText = when {
        milestonesSource && game != null -> "$milestonesEarned/${gameMilestones.size}"
        progress != null && progress.achievements.isNotEmpty() ->
            "${progress.unlockedCount}/${progress.achievements.size}"
        else -> null
    }
    // Source identity (mockup): RetroAchievements gold,
    // Milestones the user accent — title, chips, bars and
    // point values all carry it.
    val sourceColor = if (milestonesSource) accent else RaGold
    val progressCounts = when {
        game == null -> "No longer in the game library"
        milestonesSource -> "$milestonesEarned of ${gameMilestones.size} milestones"
        username == null -> "Sign in to RetroAchievements in Settings"
        progress != null -> "${progress.unlockedCount} / ${progress.achievements.size}"
        result == null -> "Checking…"
        else -> "No achievement set for this ROM"
    }
    val progressPts: String? = when {
        game == null -> null
        milestonesSource ->
            "${com.overclocked.launcher.data.Milestones.totalPoints(gameMilestones)} pts"
        progress != null -> "${progress.earnedPoints} / ${progress.totalPoints} pts"
        else -> null
    }
    val progressLine = listOfNotNull(progressCounts, progressPts).joinToString(" · ")
    val progressAnnotated = buildAnnotatedString {
        append(progressCounts)
        if (progressPts != null) {
            append(" · ")
            withStyle(SpanStyle(color = sourceColor)) { append(progressPts) }
        }
    }
    val barFraction: Float? = when {
        milestonesSource && gameMilestones.isNotEmpty() ->
            milestonesEarned.toFloat() / gameMilestones.size.toFloat()
        progress != null && progress.achievements.isNotEmpty() ->
            progress.unlockedCount.toFloat() / progress.achievements.size.toFloat()
        else -> null
    }
    val nextAch = progress?.achievements
        ?.filter { !it.unlocked }
        ?.sortedWith(
            compareBy<com.overclocked.launcher.data.RetroAchievements.RaAchievement> { it.displayOrder }
                .thenByDescending { it.numAwarded }
                .thenBy { it.id }
        )
        ?.firstOrNull()
    val nextLine: String? = when {
        milestonesSource -> nextMilestone?.let {
            "Next: ${it.def.title} · ${it.progressText} · ${it.def.points} pts"
        }
        nextAch != null -> "Next: ${nextAch.title} · ${nextAch.points} pts"
        else -> null
    }
    val nextAnnotated = nextLine?.let { line ->
        val ptsStart = line.lastIndexOf(" · ")
        if (ptsStart < 0) {
            buildAnnotatedString { append(line) }
        } else {
            buildAnnotatedString {
                append(line.substring(0, ptsStart + 3))
                withStyle(SpanStyle(color = sourceColor)) {
                    append(line.substring(ptsStart + 3))
                }
            }
        }
    }
    // Focus reporting (home refresh sweep): this card never
    // reported focus, so its Y row ("Change achievements
    // game") was unreachable and Y showed a stale target.
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        artVariant = game != null,
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme() && game != null) {
            KitAchievementsFace(
                size.spanCols(), size.gridRows(), game.title, progressLine, 0.5f,
                rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, null, 240),
            )
            return@HomeWidgetCard
        }
        if (game == null) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                WidgetTitle(
                    if (milestonesSource) "Milestones" else "Achievements",
                    color = sourceColor
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    widget.label,
                    style = com.overclocked.launcher.controlcenter.riftTitle(18f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    progressLine,
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted,
                    maxLines = 2
                )
            }
        } else {
            val gradients = listOf(
                listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
                listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
                listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
                listOf(Color(0xFF10B981), Color(0xFF065F46)),
                listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
            )
            val gradient = gradients[
                (game.title.hashCode() and 0x7fffffff) % gradients.size
            ]
            when {
                small -> {
                    // Small: the scraped icon fills the whole
                    // square; source label, title, and progress
                    // overlay it on a scrim (Pick for me Small).
                    Box(Modifier.fillMaxSize()) {
                        when {
                            iconBitmap != null -> Image(
                                bitmap = iconBitmap,
                                contentDescription = game.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            logoBitmap != null -> {
                                Box(
                                    Modifier.fillMaxSize().background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                    )
                                )
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = game.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(14.dp)
                                )
                            }
                            coverBitmap != null -> Image(
                                bitmap = coverBitmap,
                                contentDescription = game.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    game.title.take(1).uppercase(),
                                    style = sans(34f, 800, Color.White),
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.34f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                        )
                        AchievementSourceChip(
                            sourceLabel, sourceColor,
                            Modifier.align(Alignment.TopStart).padding(8.dp)
                        )
                        if (chipText != null) {
                            AchievementSourceChip(
                                chipText, sourceColor,
                                Modifier.align(Alignment.TopEnd).padding(8.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                game.title,
                                style = sans(13f, 800, Color.White),
                                maxLines = if (size.heightDp < 105f) 1 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (size.heightDp >= 110f) {
                                Text(
                                    progressAnnotated,
                                    style = sans(10f, 600, Color.White.copy(alpha = 0.78f)),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (barFraction != null && size.heightDp >= 124f) {
                                Spacer(Modifier.height(5.dp))
                                WidgetBar(barFraction, sourceColor, heightDp = 4f)
                            }
                        }
                    }
                }
                medium -> {
                    // Medium: the box-art face — cover fills the
                    // tile (hero stands in when there is no
                    // cover), title + progress + bar over the
                    // bottom scrim.
                    Box(modifier = Modifier.fillMaxSize()) {
                        val boxBitmap = coverBitmap ?: heroBitmap
                        if (boxBitmap != null) {
                            Image(
                                bitmap = boxBitmap,
                                contentDescription = game.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                )
                            )
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = game.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(16.dp)
                                )
                            }
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                        )
                        AchievementSourceChip(
                            sourceLabel, sourceColor,
                            Modifier.align(Alignment.TopStart).padding(10.dp)
                        )
                        if (chipText != null) {
                            AchievementSourceChip(
                                chipText, sourceColor,
                                Modifier.align(Alignment.TopEnd).padding(10.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Text(
                                game.title,
                                style = com.overclocked.launcher.controlcenter.riftTitle(
                                    17f, 800, Color.White
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                progressAnnotated,
                                style = sans(11f, 600, Color.White.copy(alpha = 0.75f)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (nextAnnotated != null) {
                                Text(
                                    nextAnnotated,
                                    style = sans(11f, 600, Color.White.copy(alpha = 0.75f)),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (barFraction != null) {
                                Spacer(Modifier.height(8.dp))
                                WidgetBar(barFraction, sourceColor)
                            }
                        }
                    }
                }
                else -> {
                    // Large: hero + logo over the progress
                    // content. Bug 2 (Dec 20, 2026): the hero
                    // band keeps its height share of the tile,
                    // but the art fills the band edge to edge,
                    // crop-to-fill — the old centered 16:9
                    // box left gradient bars down both sides
                    // of square-grid tiles.
                    Column(Modifier.fillMaxSize()) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val tileW = maxWidth
                            val tileH = maxHeight
                            val heroH = minOf(tileW * 9f / 16f, tileH * 0.42f)
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(heroH)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                val bgBitmap = heroBitmap ?: coverBitmap
                                if (bgBitmap != null) {
                                    Image(
                                        bitmap = bgBitmap,
                                        contentDescription = game.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    Modifier.fillMaxSize().background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.18f),
                                                Color.Black.copy(alpha = 0.42f)
                                            )
                                        )
                                    )
                                )
                                if (logoBitmap != null) {
                                    Image(
                                        bitmap = logoBitmap,
                                        contentDescription = game.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 18.dp, vertical = 12.dp)
                                    )
                                } else {
                                    Text(
                                        game.title,
                                        style = com.overclocked.launcher.controlcenter.riftTitle(
                                            19f, 800, Color.White
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(horizontal = 16.dp)
                                    )
                                }
                                AchievementSourceChip(
                                    sourceLabel, sourceColor,
                                    Modifier.align(Alignment.TopStart).padding(10.dp)
                                )
                            }
                        }
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    WidgetTitle(
                                        if (milestonesSource) "Milestones" else "Achievements",
                                        color = sourceColor
                                    )
                                }
                                if (chipText != null) {
                                    HomeAccentChip(chipText, color = sourceColor)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                progressAnnotated,
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (barFraction != null) {
                                Spacer(Modifier.height(8.dp))
                                WidgetBar(barFraction, sourceColor)
                            }
                            if (nextAnnotated != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    nextAnnotated,
                                    style = sans(12f, 700, OverclockedColors.TextPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // Large earns its space: achievements
                            // list the 3 latest unlocks (phase 5);
                            // milestones list this game's earned
                            // badges (per-game earn dates are not
                            // tracked, so they are not called
                            // "recent").
                            // Detail rows only as far as the
                            // real height fits them — a wide
                            // 2-row hero tile keeps title +
                            // progress + next, no clipping.
                            val detailLimit = when {
                                size.heightDp >= 280f -> 3
                                size.heightDp >= 240f -> 2
                                size.heightDp >= 215f -> 1
                                else -> 0
                            }
                            val detailRows: List<Pair<String, String>> = if (milestonesSource) {
                                gameMilestones.filter { it.unlocked }
                                    .take(detailLimit)
                                    .map { it.def.title to "${it.def.points} pts" }
                            } else {
                                progress?.achievements
                                    ?.filter { it.unlocked }
                                    ?.sortedByDescending { it.earnedDate ?: "" }
                                    ?.take(detailLimit)
                                    ?.map { it.title to "${it.points} pts" }
                                    .orEmpty()
                            }
                            detailRows.forEach { (rowTitle, rowPts) ->
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        rowTitle,
                                        style = sans(12f, 600, OverclockedColors.TextMuted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        rowPts,
                                        style = mono(11f, 700, sourceColor),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Source / count chip overlaid on the per-game art faces. */
@Composable
private fun AchievementSourceChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.5f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            style = mono(8.5f, 700, color, 0.14f),
            maxLines = 1
        )
    }
}

/**
 * 0.5.5: earned/total points across matched achievement sets.
 *
 * Mockup conformance (Dec 19, 2026): the layout derives
 * from the tile's real footprint, not a nominal size gate
 * — whenever RetroAchievements and Rift points both fit
 * legibly (the smaller screenshot footprint included) the
 * card shows the compact dual layout, with the combined
 * strip when the height allows and recent unlocks when
 * there is room under it; only a truly tiny tile falls
 * back to the single source the X panel selected (target
 * "rift" = Rift points, default RetroAchievements).
 * RetroAchievements reads gold end to end, Rift reads
 * coral. Weekly tracking is real on both sides: RA from
 * earned dates, Rift from milestone earned-store dates
 * plus the RiftPoints award log (timestamped awards only;
 * pre-log awards keep their lifetime points and are never
 * backfilled). The card repaints on fresh unlocks through
 * RetroAchievements.progressVersion.
 */
@Composable
private fun AchievementPointsWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    editing: Boolean = false,
    onTap: () -> Unit = {},
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val riftSource = pointsRiftSource(widget.target)
    // Both sources fit from ~160dp tall at 4+ columns
    // (Chris's screenshot footprint, re-derived in square
    // cells); the combined strip joins at ~175dp; recent
    // unlocks fill whatever height is left under it.
    val dual = size.heightDp >= 160f && size.spanCols() >= 4
    val showCombined = dual && size.heightDp >= 175f
    val recentRowCount = if (showCombined) {
        ((size.heightDp - 225f) / 22f).toInt().coerceIn(0, 3)
    } else {
        0
    }
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    val progressVersion by com.overclocked.launcher.data.RetroAchievements.progressVersion.collectAsState()
    val raRiftPoints by com.overclocked.launcher.data.RiftPoints.raPoints.collectAsState()
    LaunchedEffect(Unit) { com.overclocked.launcher.data.RiftPoints.init(context) }
    var earned by remember(username) { mutableStateOf<Int?>(null) }
    var total by remember(username) { mutableStateOf<Int?>(null) }
    var weekPoints by remember(username) { mutableStateOf(0) }
    var totalUnlocks by remember(username) { mutableStateOf(0) }
    var recentUnlocks by remember(username) {
        mutableStateOf<List<Pair<String, com.overclocked.launcher.data.RetroAchievements.RaAchievement>>>(emptyList())
    }
    LaunchedEffect(username, games, riftSource, dual, progressVersion) {
        // The RA resolve pass only runs when RA numbers are
        // on screen: the RA source at any size, and the dual
        // layout (which always shows both sources).
        if (username == null || (riftSource && !dual)) return@LaunchedEffect
        var e = 0
        var t = 0
        var week = 0
        var unlocks = 0
        val recent = mutableListOf<Pair<String, com.overclocked.launcher.data.RetroAchievements.RaAchievement>>()
        val weekAgo = java.time.LocalDate.now().minusDays(7)
        games.filter {
            com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null
        }.forEach { game ->
            val r = com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
            if (r is com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok) {
                e += r.progress.earnedPoints
                t += r.progress.totalPoints
                unlocks += r.progress.unlockedCount
                week += r.progress.achievements.filter { ach ->
                    ach.unlocked && ach.earnedDate?.take(10)?.let { raw ->
                        runCatching { java.time.LocalDate.parse(raw) }.getOrNull()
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
        totalUnlocks = unlocks
        recentUnlocks = recent
            .sortedByDescending { it.second.earnedDate ?: "" }
            .take(3)
    }
    // Rift side: lifetime is the app-wide total; weekly is
    // milestone points earned this week (earned store
    // dates) + RA-converted points earned this week (award
    // log). Recomputed when the shared evaluation or the
    // RA-converted total moves.
    val weekStartMs = remember { com.overclocked.launcher.data.riftWeekStartMs() }
    val milestonePoints = com.overclocked.launcher.data.Milestones.totalPoints(milestoneStates)
    val riftLifetime = com.overclocked.launcher.data.Milestones.riftPointsTotal(
        milestoneStates, raRiftPoints
    )
    val riftWeekPoints = remember(milestoneStates, raRiftPoints, username, weekStartMs) {
        val milestoneWeek = com.overclocked.launcher.data.Milestones.weeklyPoints(
            milestoneStates,
            com.overclocked.launcher.data.MilestoneTracker.earnedAtMs(context),
            weekStartMs
        )
        val raWeek = username?.let { user ->
            com.overclocked.launcher.data.RiftPoints.weeklyRaRiftPoints(
                context, user, weekStartMs
            )
        } ?: 0
        milestoneWeek + raWeek
    }
    val milestonesThisWeek = remember(milestoneStates, weekStartMs) {
        val earnedAt = com.overclocked.launcher.data.MilestoneTracker.earnedAtMs(context)
        milestoneStates.count { state ->
            state.unlocked && (earnedAt[state.def.id] ?: 0L) >= weekStartMs
        }
    }

    @Composable
    fun sourceColumn(
        eyebrow: String,
        color: Color,
        big: String,
        sub: String,
        modifier: Modifier
    ) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.035f))
                .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                eyebrow.uppercase(),
                style = mono(9.5f, 700, color, 0.14f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                big,
                style = com.overclocked.launcher.controlcenter.riftTitle(24f, 800, color),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                sub,
                style = sans(11f, 600, OverclockedColors.TextMuted),
                maxLines = 2
            )
        }
    }

    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitPointsFace(size.spanCols(), size.gridRows(), "$raRiftPoints", "$riftLifetime")
            return@HomeWidgetCard
        }
        if (dual) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) { WidgetTitle("Points · this week") }
                    Text(
                        "Both sources",
                        style = sans(11f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(9.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sourceColumn(
                        eyebrow = "Achievements",
                        color = RaGold,
                        big = when {
                            username == null -> "Sign in"
                            earned == null -> "Checking…"
                            else -> "+%,d".format(java.util.Locale.US, weekPoints)
                        },
                        sub = when {
                            username == null -> "in Settings"
                            earned == null -> "achievement pts this week"
                            else -> "achievement pts this week · %,d / %,d · %d unlocks".format(
                                java.util.Locale.US, earned, total, totalUnlocks
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    sourceColumn(
                        eyebrow = "Milestones · Rift",
                        color = MilestoneCoral,
                        big = "+%,d".format(java.util.Locale.US, riftWeekPoints),
                        sub = "Rift pts this week · %,d lifetime · %d milestones".format(
                            java.util.Locale.US, riftLifetime, milestonesThisWeek
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (showCombined) {
                    Spacer(Modifier.height(10.dp))
                    // Combined totals: the two displayed
                    // sources summed (the Rift lifetime
                    // itself already includes RA-converted
                    // points, per the app-wide definition),
                    // on the mockup's gold-to-coral wash.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(
                                        RaGold.copy(alpha = 0.14f),
                                        MilestoneCoral.copy(alpha = 0.16f)
                                    )
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "COMBINED",
                            style = mono(9.5f, 700, OverclockedColors.TextMuted, 0.14f),
                            maxLines = 1
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "+%,d pts · %,d lifetime".format(
                                java.util.Locale.US,
                                weekPoints + riftWeekPoints,
                                (earned ?: 0) + riftLifetime
                            ),
                            style = sans(13f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (recentRowCount > 0 && recentUnlocks.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    recentUnlocks.take(recentRowCount).forEach { (gameTitle, ach) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${ach.title} · $gameTitle",
                                style = sans(12f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${ach.points} pts",
                                style = mono(11f, 700, RaGold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else if (riftSource) {
            // Truly tiny: the selected source only — Rift
            // points big in coral, the lifetime split under it.
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                WidgetTitle("Milestones · Rift points", color = MilestoneCoral)
                Spacer(Modifier.height(4.dp))
                Text(
                    "+%,d pts this week".format(java.util.Locale.US, riftWeekPoints),
                    style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, MilestoneCoral),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                WidgetSub(
                    "%,d Rift points · %,d milestones · %,d achievements".format(
                        java.util.Locale.US, riftLifetime, milestonePoints, raRiftPoints
                    ),
                    maxLines = 1
                )
            }
        } else {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                WidgetTitle("RetroAchievements · this week", color = RaGold)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        username == null -> "Sign in to RetroAchievements"
                        earned == null -> "Checking…"
                        else -> "+%,d pts this week".format(java.util.Locale.US, weekPoints)
                    },
                    style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, RaGold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                WidgetSub(
                    if (earned != null) "%,d / %,d pts across your matched sets".format(java.util.Locale.US, earned, total)
                    else "Across your matched sets",
                    maxLines = 1
                )
                if (earned != null && (total ?: 0) > 0) {
                    Spacer(Modifier.height(8.dp))
                    WidgetBar(earned!!.toFloat() / total!!.toFloat(), RaGold)
                }
            }
        }
    }
}

/**
 * 0.5.6 home widgets (Storage, Updates, Battery forecast, Today).
 * Status colors are the approved mockup's; the primary accent
 * follows the user's Settings accent (LocalAccentColor), like
 * every other home widget, instead of the mockup's fixed pink.
 */
// Mockup palette (widget-conformance fix round, Dec 19,
// 2026): green is the mockup's #5fd08a; the Thermals heat
// bands are the mockup's exact blue/yellow/red. WidgetYellow
// / WidgetRed stay for the ends-soon flag and the low-battery
// fill, which are not heat readings.
private val WidgetGreen = Color(0xFF5FD08A)
private val WidgetYellow = Color(0xFFE5C158)
private val WidgetRed = Color(0xFFE5484D)
private val WidgetBlue = Color(0xFF6BA8E8)
private val HeatBlue = Color(0xFF5AA9E6)
private val HeatYellow = Color(0xFFF2C94C)
private val HeatRed = Color(0xFFFF5A4E)
private val WidgetRingTrack = Color(0xFF33313F)

/**
 * RetroAchievements gold (mockup --gold #f2d06b): every RA
 * surface — Next unlocks, Achievement points, Achievements
 * per game — reads gold so it can never be mistaken for Rift
 * milestones (accent/coral). [RaGoldInk] is the dark text
 * that sits on the gold medallion.
 */
private val RaGold = Color(0xFFF2D06B)
private val RaGoldDeep = Color(0xFFB8860B)
private val RaGoldInk = Color(0xFF2A1D04)

/**
 * Eyebrow header shared by the 0.5.6 widgets. Mockup
 * conformance (Dec 19, 2026): the mockup's eyebrows are
 * text-only — no leading glyph — in a per-widget identity
 * color (grey for system, gold for RetroAchievements, green
 * for Free this week, accent for Updates/Today). The [icon]
 * parameter stays for call-site compatibility but is no
 * longer drawn; [color] carries the identity. At 1x1/tiny
 * sizes the title drops — the user added the widget, they
 * know what it is; the space goes to content.
 */
@Composable
private fun NewWidgetHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    /** Big PR: at 1x1/tiny sizes the title drops — the user added
     * the widget, they know what it is; the space goes to content. */
    compact: Boolean = false,
    color: Color = Color(0xFFB9B4C2),
    right: @Composable () -> Unit = {}
) {
    @Suppress("UNUSED_EXPRESSION") icon
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!compact) {
            Text(
                title.uppercase(),
                style = mono(10.5f, 800, color, 0.18f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        right()
    }
}

/** Big PR: shared X-button option handler for configurable widgets. */
private fun Modifier.widgetXOption(editing: Boolean, onX: () -> Unit): Modifier =
    this.onPreviewKeyEvent { e ->
        if (e.key != androidx.compose.ui.input.key.Key.ButtonX || editing) return@onPreviewKeyEvent false
        if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) onX()
        true
    }

/** Thin usage bar shared by the 0.5.6 widgets: glass track, gradient fill. */
@Composable
private fun WidgetBar(fraction: Float, color: Color, heightDp: Float = 7f) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(heightDp.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(color, androidx.compose.ui.graphics.lerp(color, Color.White, 0.18f))
                    )
                )
        )
    }
}

/** Big-value typography for glass cards (mockup 2.5cqw/800). */
@Composable
private fun WidgetBigValue(text: String, sizeSp: Float = 26f) {
    Text(
        text,
        style = com.overclocked.launcher.controlcenter.riftTitle(sizeSp, 800, OverclockedColors.TextPrimary),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Sub-line typography for glass cards (mockup 1.12cqw/700 muted). */
@Composable
private fun WidgetSub(text: String, maxLines: Int = 2) {
    Text(
        text,
        style = sans(12f, 700, OverclockedColors.TextMuted),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Accent chip (mockup coral chip, accent-derived): accent 15%
 * fill, accent 55% border, lightened accent text. Pass
 * [onClick] to make it a focusable action; without one it is
 * a visual label.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAccentChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: () -> Unit = {},
    onFocused: (() -> Unit)? = null,
    /** Identity override (RA gold chips); null follows the user accent. */
    color: Color? = null,
) {
    val accent = color ?: LocalAccentColor.current
    val homeEditing = LocalHomeEditing.current
    val shape = RoundedCornerShape(999.dp)
    var m = modifier
    if (onClick != null) {
        m = m.focusProperties { canFocus = !homeEditing }
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .focusOutline(999.dp)
            .clip(shape)
            .background(accent.copy(alpha = 0.15f), shape)
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .foundationCombinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        m = m.clip(shape)
            .background(accent.copy(alpha = 0.15f), shape)
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
    }
    Box(m.padding(horizontal = 10.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = sans(10.5f, 800, androidx.compose.ui.graphics.lerp(accent, Color.White, 0.65f)),
            maxLines = 1
        )
    }
}

/** Plain chip (mockup): white 6% fill, white 22% border. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePlainChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: () -> Unit = {},
    onFocused: (() -> Unit)? = null,
) {
    val homeEditing = LocalHomeEditing.current
    val shape = RoundedCornerShape(999.dp)
    var m = modifier
    if (onClick != null) {
        m = m.focusProperties { canFocus = !homeEditing }
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .focusOutline(999.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .foundationCombinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        m = m.clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
    }
    Box(m.padding(horizontal = 10.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(text, style = sans(10.5f, 800, Color(0xFFE8E5EC)), maxLines = 1)
    }
}

/**
 * 0.5.6: internal + SD card space from the same volume read the
 * storage detail sheet uses ([storageVolumes]). Mockup
 * conformance (Dec 19, 2026): free space leads on every row,
 * bars run green with headroom and coral at 85%+ full with the
 * warning inline on the row label, and the Large-era
 * most-games footer is gone (Storage is S/M only). Tap opens
 * the storage detail sheet, like the storage stat tile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StorageWidgetCard(
    size: TileSize,
    games: List<GameEntry>,
    editing: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var volumes by remember { mutableStateOf(storageVolumes(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            volumes = storageVolumes(context)
        }
    }
    fun usedFraction(v: VolumeStats): Float =
        if (v.total > 0) v.used.toFloat() / v.total.toFloat() else 0f
    val internal = volumes.firstOrNull { it.primary } ?: volumes.firstOrNull()
    val external = volumes.firstOrNull { it.removable }
        ?: volumes.firstOrNull { !it.primary }
    val compact = size.heightDp < 140f
    // Mockup conformance (Dec 19, 2026): Storage is S/M
    // only (Large placements clamp to Medium in the
    // repository, like Cluster Tune) and tightened at both
    // sizes — eyebrow, two bars, done. Free space leads on
    // every row; bars run green with headroom and coral at
    // 85%+ full, with the warning inline on the row label.
    // The old most-games footer (a Large-era extra) is gone
    // with Large; [games] stays in the signature for the
    // dispatch and the 2-row stat face that shares it.
    @Suppress("UNUSED_EXPRESSION") games
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            val rows = buildList {
                internal?.let { add(Triple("Internal", formatGbWhole(it.free) + " free", "")) }
                external?.let { add(Triple(if (it.removable) "SD card" else it.label, formatGbWhole(it.free) + " free", "")) }
            }
            KitListFace("Storage", null, rows, size.spanCols(), size.gridRows())
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(com.overclocked.launcher.controlcenter.CcIcons.Disk, "Storage", compact = size.heightDp < 105f)
            Spacer(modifier = Modifier.height(10.dp))
            if (external != null) {
                StorageVolumeRow(
                    label = if (external.removable) "SD card" else external.label,
                    volume = external,
                    barColor = if (usedFraction(external) >= 0.85f) accent else WidgetGreen
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (internal != null) {
                StorageVolumeRow(
                    label = "Internal",
                    volume = internal,
                    barColor = if (usedFraction(internal) >= 0.85f) accent else WidgetGreen
                )
            }
            if (external == null && !compact) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "No SD card",
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StorageVolumeRow(label: String, volume: VolumeStats, barColor: Color) {
    val accent = LocalAccentColor.current
    val fraction = if (volume.total > 0) {
        volume.used.toFloat() / volume.total.toFloat()
    } else {
        0f
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            buildAnnotatedString {
                append(label)
                if (fraction >= 0.85f) {
                    withStyle(SpanStyle(color = accent)) {
                        append(" · ${(fraction * 100).roundToInt()}% full")
                    }
                }
            },
            style = sans(13f, 800, OverclockedColors.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${formatGbWhole(volume.free)} free of ${formatGbWhole(volume.total)}",
            style = mono(11f, 500, OverclockedColors.TextMuted),
            maxLines = 1
        )
    }
    Spacer(modifier = Modifier.height(5.dp))
    WidgetBar(fraction, barColor, heightDp = 7f)
}

internal data class EmulatorUpdate(val name: String, val tag: String)

/**
 * Installed emulators whose latest Downloads-hub release tag is a
 * newer dotted version than the installed app's versionName. The
 * hub's cached states are the source; until the Downloads page has
 * refreshed once there are no states and this returns empty.
 */
internal fun emulatorUpdates(
    context: Context,
    states: Map<String, EmulatorLiveState>
): List<EmulatorUpdate> {
    if (states.isEmpty()) return emptyList()
    val pm = context.packageManager
    kotlinx.coroutines.runBlocking { DownloadsHub.currentEmulatorCatalog(context) }
    return EmulatorCatalog.entries.mapNotNull { entry ->
        val state = states[entry.id] ?: return@mapNotNull null
        if (state.tag.isBlank()) return@mapNotNull null
        val installed = listOfNotNull(entry.packageName, entry.altPackageName)
            .firstNotNullOfOrNull { pkg ->
                runCatching {
                    val info = pm.getPackageInfo(
                        pkg,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0)
                    )
                    InstalledEmulatorVersion(
                        versionName = info.versionName,
                        versionCode = info.longVersionCode,
                        lastUpdateTime = info.lastUpdateTime
                    )
                }.getOrNull()
            } ?: return@mapNotNull null
        if (emulatorHasUpdate(installed, state)) {
            EmulatorUpdate(entry.name, latestComparableVersion(state.tag, state.releaseName) ?: state.tag)
        } else null
    }
}

/** "just now" / "5m ago" / "2h ago" / "3d ago" for a check time. */
internal fun checkedAgoLabel(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (epochMs <= 0L) return "never"
    val mins = (nowMs - epochMs) / 60_000L
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m ago"
        mins < 60 * 24 -> "${mins / 60}h ago"
        else -> "${mins / (60 * 24)}d ago"
    }
}

/**
 * One emulator row for the Updates widget: a ready update
 * (newer release tag than the installed version) or an
 * installed emulator that is current. [logoRes] is the
 * catalog's bundled official logo when one exists; the
 * card falls back to a letter tile without it.
 */
internal data class EmulatorStatusRow(
    val name: String,
    val status: String,
    val ready: Boolean,
    val logoRes: Int?,
    val id: String = "",
    val logoUrl: String? = null,
)

/**
 * Installed emulators with a Downloads-hub release state,
 * ready updates first: the same installed-version read
 * [emulatorUpdates] uses, widened to also name the
 * up-to-date installs so the widget can show quiet ✓ rows
 * under the ready ones (mockup). Until Downloads has
 * refreshed once there are no states and this is empty.
 */
internal fun emulatorStatusRows(
    context: Context,
    states: Map<String, EmulatorLiveState>
): List<EmulatorStatusRow> {
    if (states.isEmpty()) return emptyList()
    val pm = context.packageManager
    kotlinx.coroutines.runBlocking { DownloadsHub.currentEmulatorCatalog(context) }
    val rows = EmulatorCatalog.entries.mapNotNull { entry ->
        val state = states[entry.id] ?: return@mapNotNull null
        if (state.tag.isBlank()) return@mapNotNull null
        val installed = listOfNotNull(entry.packageName, entry.altPackageName)
            .firstNotNullOfOrNull { pkg ->
                runCatching {
                    val info = pm.getPackageInfo(
                        pkg,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0)
                    )
                    InstalledEmulatorVersion(
                        versionName = info.versionName,
                        versionCode = info.longVersionCode,
                        lastUpdateTime = info.lastUpdateTime
                    )
                }.getOrNull()
            } ?: return@mapNotNull null
        val ready = emulatorHasUpdate(installed, state)
        EmulatorStatusRow(
            name = entry.name,
            status = when {
                ready -> "${AppUpdate.displayTag(state.tag)} available"
                state.fetchedAt > 0 -> "Checked ${checkedAgoLabel(state.fetchedAt)}"
                else -> "Up to date"
            },
            ready = ready,
            logoRes = entry.logoRes,
            id = entry.id,
            logoUrl = entry.logoUrl,
        )
    }
    return rows.sortedByDescending { it.ready }
}

/**
 * 0.5.6: Rift update state (the same repository flow the Settings
 * Updates section reads) plus emulator updates from the Downloads
 * hub's cached release tags vs installed versions. Drivers have no
 * installed-state source in the app, so there is no driver row.
 * Tap opens the update prompt when a Rift update is ready, and
 * otherwise runs a check (MainActivity owns both, like UpdatesCard).
 *
 * Mockup conformance (Dec 19, 2026): compact logo-tile rows
 * (the emulator's real bundled logo, else a letter tile),
 * a coral "N READY" badge, ↓ on ready rows and a quiet
 * green ✓ on current ones, a last-checked footer, and a
 * row count derived from the tile's real height so more
 * updates fit the same footprint.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdatesWidgetCard(
    size: TileSize,
    updateState: AppUpdate.UpdateState,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val emuStates by DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    val emuRows by produceState(
        initialValue = emptyList<EmulatorStatusRow>(), emuStates
    ) {
        value = withContext(Dispatchers.IO) { emulatorStatusRows(context, emuStates) }
    }
    var checking by remember { mutableStateOf(false) }
    LaunchedEffect(updateState.lastCheckedAt) { checking = false }
    LaunchedEffect(checking) {
        if (checking) {
            delay(25_000)
            checking = false
        }
    }
    val riftAvailable = updateState.available
    val readyCount = emuRows.count { it.ready }
    val count = (if (riftAvailable) 1 else 0) + readyCount
    val riftAppIcon = rememberRiftAppIcon()
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = {
            if (!editing) {
                if (!riftAvailable) checking = true
                onTap()
            }
        },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            val glassItems = buildList {
                add(
                    KitUpdateItem(
                        name = "Rift",
                        state = if (riftAvailable) "Update ready" else "Up to date",
                    ),
                )
                emuRows.forEach { row ->
                    add(
                        KitUpdateItem(
                            name = row.name,
                            state = if (row.ready) "Update ready" else row.status,
                            id = row.id,
                            logoUrl = row.logoUrl,
                            logoRes = row.logoRes,
                        ),
                    )
                }
            }
            KitUpdatesFace(size.spanCols(), size.gridRows(), count, glassItems)
            return@HomeWidgetCard
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Bug 9 (Dec 20, 2026): the old budget
            // ((height - 78) / 47) left a 3x2 tile showing
            // one update over dead space and a 4x4 showing
            // three. Rows are compact now (32dp tiles on a
            // 37dp pitch, tighter chrome) and the count
            // comes from [updatesRowCount] — floor of the
            // real available height over the pitch, the
            // same real-height rule as Next Unlocks. The
            // Rift row takes one slot; hidden rows are
            // counted in the header (small tiles) or the
            // footer line (taller tiles), never by
            // stealing a row slot.
            val rowsFit = updatesRowCount(maxHeight.value)
            val emuShownCount = (rowsFit - 1).coerceAtLeast(0)
            val hiddenCount = (emuRows.size - emuShownCount).coerceAtLeast(0)
            val shownEmu = emuRows.take(emuShownCount)
            val showFooter = maxHeight.value >= UPDATES_FOOTER_MIN_HEIGHT_DP
            Column(
                Modifier.fillMaxSize().padding(12.dp)
            ) {
                NewWidgetHeader(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh, "Updates",
                    compact = size.heightDp < 105f, color = accent
                ) {
                    if (hiddenCount > 0 && !showFooter) {
                        Text(
                            "+$hiddenCount more",
                            style = sans(10.5f, 700, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (count > 0) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "$count READY",
                                style = mono(9.5f, 800, Color.White, 0.08f),
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                UpdateRow(
                    name = if (riftAvailable) {
                        val tag = updateState.latestTag?.let { AppUpdate.displayTag(it) }
                        "Rift ${tag ?: "update"}"
                    } else {
                        "Rift"
                    },
                    status = when {
                        checking -> "Checking…"
                        riftAvailable -> "Ready to install"
                        updateState.lastCheckedAt > 0 -> "Up to date"
                        else -> "Not checked yet — tap to check"
                    },
                    glyph = when {
                        riftAvailable -> "↓"
                        checking || updateState.lastCheckedAt <= 0L -> "—"
                        else -> "✓"
                    },
                    glyphColor = when {
                        riftAvailable -> accent
                        checking || updateState.lastCheckedAt <= 0L ->
                            OverclockedColors.TextMuted
                        else -> WidgetGreen
                    },
                    logoRes = null,
                    // Bug 10 (Dec 20, 2026): Rift's own row
                    // wears the real coral app icon, not an
                    // "R" letter tile.
                    logoBitmap = riftAppIcon,
                    letter = "R",
                    letterColors = listOf(
                        accent,
                        androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.35f)
                    )
                )
                if (emuRows.isEmpty()) {
                    if (rowsFit >= 2) {
                        Spacer(modifier = Modifier.height(5.dp))
                        UpdateRow(
                            name = "Emulators",
                            status = if (emuStates.isEmpty()) {
                                "Open Downloads to check versions"
                            } else {
                                "Up to date"
                            },
                            glyph = if (emuStates.isEmpty()) "—" else "✓",
                            glyphColor = if (emuStates.isEmpty()) {
                                OverclockedColors.TextMuted
                            } else {
                                WidgetGreen
                            },
                            logoRes = null,
                            letter = "E",
                            letterColors = listOf(Color(0xFF5B4A8A), Color(0xFF2E2450))
                        )
                    }
                } else {
                    shownEmu.forEach { row ->
                        Spacer(modifier = Modifier.height(5.dp))
                        UpdateRow(
                            name = row.name,
                            status = row.status,
                            glyph = if (row.ready) "↓" else "✓",
                            glyphColor = if (row.ready) accent else WidgetGreen,
                            logoRes = row.logoRes,
                            emulatorId = row.id,
                            logoUrl = row.logoUrl,
                            letter = row.name.take(1).uppercase(),
                            letterColors = letterTileColors(row.name)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (showFooter) {
                    Text(
                        buildString {
                            append(
                                if (updateState.lastCheckedAt > 0) {
                                    "Last checked ${checkedAgoLabel(updateState.lastCheckedAt)}"
                                } else {
                                    "Not checked yet"
                                }
                            )
                            if (hiddenCount > 0) {
                                append(" · +$hiddenCount more in Downloads")
                            }
                        },
                        style = sans(11f, 600, OverclockedColors.TextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Deterministic letter-tile gradient for a name (the house five). */
private fun letterTileColors(name: String): List<Color> {
    val gradients = listOf(
        listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
        listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
        listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
        listOf(Color(0xFF10B981), Color(0xFF065F46)),
        listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
    )
    return gradients[(name.hashCode() and 0x7fffffff) % gradients.size]
}

/** Footer line appears at/above this tile height; below it the header carries the overflow count. */
internal const val UPDATES_FOOTER_MIN_HEIGHT_DP = 175f

/**
 * Bug 9 (Dec 20, 2026): Updates row density from the
 * tile's real height — the Next Unlocks rule
 * ([nextUnlockRowCount]) applied to update rows.
 * Compact rows: 32dp logo tiles on a 37dp pitch (5dp
 * gaps). Chrome: 12dp top padding + ~16dp header + 5dp
 * gap + 12dp bottom padding, plus an 18dp footer slot
 * at/above [UPDATES_FOOTER_MIN_HEIGHT_DP]. Count =
 * floor(available / pitch), never below one: a 2-row
 * tile (~154dp) fits three rows, a 4-row tile (~307dp)
 * fits six — no dead band at any span.
 */
internal fun updatesRowCount(heightDp: Float): Int {
    val footer = if (heightDp >= UPDATES_FOOTER_MIN_HEIGHT_DP) 18f else 0f
    val avail = heightDp - 45f - footer
    if (avail <= 0f) return 1
    return ((avail + 5f) / 37f).toInt().coerceIn(1, 12)
}

/**
 * Bug 10 (Dec 20, 2026): Rift's own app icon (the coral
 * launcher icon) for the Rift update row, drawn the
 * same way All Apps draws app icons — adaptive layers
 * expanded past the mask inset so the artwork fills
 * the frame edge to edge, then the row's squircle clip
 * shapes it. Null (letter tile) if the icon cannot be
 * read.
 */
@Composable
internal fun rememberRiftAppIcon(): ImageBitmap? {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            val size = 192
            val bitmap = android.graphics.Bitmap.createBitmap(
                size, size, android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(bitmap)
            if (drawable is android.graphics.drawable.AdaptiveIconDrawable) {
                val inset = size / 4
                drawable.background?.let {
                    it.setBounds(-inset, -inset, size + inset, size + inset)
                    it.draw(canvas)
                }
                drawable.foreground?.let {
                    it.setBounds(-inset, -inset, size + inset, size + inset)
                    it.draw(canvas)
                }
            } else {
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
            }
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}

/**
 * One compact update row (mockup): 32dp logo/letter tile
 * at radius 10, name over status, and the ↓ / ✓ state
 * glyph on the right. Bug 10 (Dec 20, 2026): logos fill
 * the squircle completely — crop-to-fill, clipped
 * edge-to-edge, no inner padding floating the art
 * inside the chip.
 */
@Composable
private fun UpdateRow(
    name: String,
    status: String,
    glyph: String,
    glyphColor: Color,
    logoRes: Int?,
    logoBitmap: ImageBitmap? = null,
    letter: String,
    letterColors: List<Color>,
    emulatorId: String? = null,
    logoUrl: String? = null,
) {
    val emulatorLogo = !emulatorId.isNullOrBlank() || !logoUrl.isNullOrBlank()
    val hasLogo = logoRes != null || logoBitmap != null || emulatorLogo
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (emulatorLogo) {
            EmulatorLogoTile(
                name = name,
                id = emulatorId,
                logoUrl = logoUrl,
                logoRes = logoRes,
                size = 32.dp,
                corner = 10.dp,
                letter = letter,
                maxDim = 128,
            )
        } else {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (hasLogo) {
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.04f)
                            )
                        )
                    } else {
                        androidx.compose.ui.graphics.Brush.linearGradient(letterColors)
                    }
                )
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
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
                    letter,
                    style = sans(13f, 800, Color.White),
                    maxLines = 1
                )
            }
        }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                style = sans(12.5f, 800, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                status,
                style = sans(10.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            glyph,
            style = sans(13f, 800, glyphColor),
            maxLines = 1
        )
    }
}

/**
 * Drain rate in %/hour from the recorded samples: discharging
 * segments only (level flat or falling, gaps of at most 45
 * minutes so a charge in between breaks the segment), over the
 * last 6 hours. Null until at least 2% dropped across 30+
 * discharging minutes — no invented numbers.
 */
internal fun batteryDrainRatePerHour(
    samples: List<BatterySample>,
    nowMs: Long = System.currentTimeMillis()
): Double? {
    val window = samples.filter { it.epochMs >= nowMs - 6 * 3_600_000L }
        .sortedBy { it.epochMs }
    if (window.size < 2) return null
    var drop = 0
    var spanMs = 0L
    for (i in 1 until window.size) {
        val a = window[i - 1]
        val b = window[i]
        val gap = b.epochMs - a.epochMs
        if (gap <= 0 || gap > 45 * 60_000L) continue
        if (b.level > a.level) continue
        if (a.level >= 100 && b.level >= 100) continue
        drop += a.level - b.level
        spanMs += gap
    }
    if (drop < 2 || spanMs < 30 * 60_000L) return null
    val rate = drop / (spanMs / 3_600_000.0)
    return rate.takeIf { it in 0.5..60.0 }
}

/**
 * Charge rate in %/hour from rising segments in the recorded
 * samples (last 24 hours, same segment rules as the drain rate).
 * Null until at least 2% gained across 30+ charging minutes.
 */
internal fun batteryChargeRatePerHour(
    samples: List<BatterySample>,
    nowMs: Long = System.currentTimeMillis()
): Double? {
    val window = samples.filter { it.epochMs >= nowMs - 24 * 3_600_000L }
        .sortedBy { it.epochMs }
    if (window.size < 2) return null
    var rise = 0
    var spanMs = 0L
    for (i in 1 until window.size) {
        val a = window[i - 1]
        val b = window[i]
        val gap = b.epochMs - a.epochMs
        if (gap <= 0 || gap > 45 * 60_000L) continue
        if (b.level <= a.level) continue
        rise += b.level - a.level
        spanMs += gap
    }
    if (rise < 2 || spanMs < 30 * 60_000L) return null
    val rate = rise / (spanMs / 3_600_000.0)
    return rate.takeIf { it in 1.0..200.0 }
}

/** Clock time ("9:42 PM") the battery would be full at the given charge rate. */
private fun fullByLabel(level: Int, chargeRatePerHour: Double): String {
    val minutes = ((100 - level) / chargeRatePerHour * 60).roundToInt()
    val at = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(System.currentTimeMillis() + minutes * 60_000L),
        ZoneId.systemDefault()
    )
    return at.format(DateTimeFormatter.ofPattern("h:mm a"))
}

/**
 * One charging bubble: born at [bornMs] (frame clock),
 * lives [lifeMs], rises through the fill with its own
 * size, speed, wobble and phase. Particles are respawned
 * with fresh random parameters forever, so the field has
 * no loop point (Chris, Dec 19, 2026: the old fixed-cycle
 * bubbles read as an obvious repeating loop).
 */
private class BubbleParticle(
    var xFrac: Float,
    var radiusDp: Float,
    var wobbleAmpDp: Float,
    var wobbleFreq: Float,
    var phase: Float,
    var bornMs: Long,
    var lifeMs: Long
)

private fun newBubble(bornMs: Long, random: Random): BubbleParticle = BubbleParticle(
    xFrac = 0.04f + random.nextFloat() * 0.92f,
    radiusDp = 1.6f + random.nextFloat() * 2.6f,
    wobbleAmpDp = 1.5f + random.nextFloat() * 3.5f,
    wobbleFreq = 0.6f + random.nextFloat() * 1.1f,
    phase = random.nextFloat() * 6.2832f,
    bornMs = bornMs,
    lifeMs = 2600L + random.nextLong(2600L)
)

/**
 * 0.5.6: charge level with a forecast. Time left comes from the
 * drain rate in the recorded battery samples (discharging segments
 * only); time to full from BatteryManager's own estimate, falling
 * back to the samples' charge rate. Watts come from the control
 * center's LiveStats sampler. Anything unknown says so ("Learning
 * your drain…") instead of inventing a number. Tap opens the
 * battery detail sheet.
 *
 * Mockup conformance (Dec 19, 2026): the tile is the
 * battery — fill gauge at the charge level, green
 * "Battery ⚡ Charging" eyebrow while plugged in, big %,
 * the time line, and a watts divider row that hides at
 * Small. Plug/unplug detection is broadcast-driven
 * (ACTION_POWER_CONNECTED / DISCONNECTED +
 * ACTION_BATTERY_CHANGED, registered for the card's
 * lifetime) so the charging state and bubbles land within
 * a second of the cable, with the 30s poll kept only as a
 * watts/temperature backstop. Charging bubbles are a
 * randomized particle field (staggered births, per-bubble
 * size/speed/wobble, fade at both ends, no loop point);
 * reduce-effects stills them. No wave, ever.
 */
@OptIn(ExperimentalFoundationApi::class)
/**
 * Bug 11 (Dec 20, 2026): the Battery small-form status
 * line — percent's companion at tiny/small footprints.
 * One short line that still carries the forecast:
 * time left at the current draw, time to full while
 * charging, watts when known, or the honest
 * still-learning state. Never a cropped fragment of
 * the big layout's sentence.
 */
internal fun batteryCondensedStatus(
    charging: Boolean,
    minutesLeft: Int?,
    minutesToFull: Int?,
    watts: Float?
): String = when {
    charging && minutesToFull != null ->
        "Full in ~${formatPlaytime(minutesToFull)}" +
            (watts?.let { " · %.1fW".format(it) } ?: "")
    charging ->
        "Charging" + (watts?.let { " · %.1fW in".format(it) } ?: "")
    minutesLeft != null -> "~${formatPlaytime(minutesLeft)} left"
    else -> "Learning drain"
}

@Composable
private fun BatteryForecastWidgetCard(
    size: TileSize,
    batterySamples: List<BatterySample>,
    editing: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf(batteryPercent(context)) }
    var charging by remember { mutableStateOf(isBatteryCharging(context)) }
    var watts by remember { mutableStateOf<Float?>(null) }
    var chargeRemainingMs by remember { mutableStateOf(-1L) }
    // Large audit (Dec 19, 2026): Large adds a rate + battery
    // temperature row under the forecast (same sticky-intent
    // read the Thermals card uses).
    var batteryTemp by remember { mutableStateOf<Int?>(null) }

    suspend fun refreshExtras() {
        val live = com.overclocked.launcher.controlcenter.LiveStats(context.applicationContext)
        batteryTemp = readBatteryTempC(context)
        watts = withContext(Dispatchers.IO) {
            runCatching { live.sample().batteryWatts }.getOrNull()
        }
        chargeRemainingMs = runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE)
                as android.os.BatteryManager
            bm.computeChargeTimeRemaining()
        }.getOrDefault(-1L)
    }

    // Near-instant plug/unplug detection: the power
    // broadcasts flip the charging state the moment the
    // cable moves, and BATTERY_CHANGED carries the fresh
    // level/status with it. Registered only while this
    // card is composed; unregistered on dispose.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> charging = true
                    Intent.ACTION_POWER_DISCONNECTED -> charging = false
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                        val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        if (scale > 0 && rawLevel >= 0) {
                            level = (rawLevel * 100 / scale).coerceIn(0, 100)
                        }
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                        charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL ||
                            plugged != 0
                    }
                }
                scope.launch { refreshExtras() }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    LaunchedEffect(Unit) {
        while (true) {
            level = batteryPercent(context)
            charging = isBatteryCharging(context)
            refreshExtras()
            delay(30_000)
        }
    }
    val drainRate = if (!charging) batteryDrainRatePerHour(batterySamples) else null
    val chargeRate = batteryChargeRatePerHour(batterySamples)
    val minutesLeft = drainRate?.let { (level / it * 60).roundToInt() }
    val minutesToFull = when {
        chargeRemainingMs > 0 -> (chargeRemainingMs / 60_000L).toInt()
        chargeRate != null && level < 100 -> ((100 - level) / chargeRate * 60).roundToInt()
        else -> null
    }
    // The tile itself is the battery: the fill sits at the
    // charge level — accent while discharging (red at 20%
    // and below), the mockup's green while charging —
    // layered over the glass with alpha so the tile
    // transparency setting still reads through it.
    val fillColor = batteryWidgetColor(level, charging)
    val fillFraction = (level / 100f).coerceIn(0f, 1f)
    val small = size.cellRows(LocalHomeCellDp.current) <= 2
    // Randomized bubble particles: the frame clock is read
    // inside the Canvas draw block, so only the draw
    // invalidates per frame — the card does not recompose.
    // The particle list itself is plain remembered state
    // advanced by the frame loop while bubbles are active.
    val reduceEffects = LocalReduceEffects.current
    val bubblesActive = charging && !reduceEffects
    val particles = remember { mutableListOf<BubbleParticle>() }
    var frameMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(bubblesActive) {
        if (!bubblesActive) return@LaunchedEffect
        val random = Random.Default
        var seeded = false
        while (true) {
            withFrameMillis { frame ->
                frameMs = frame
                if (!seeded) {
                    // Stagger the first field mid-flight so
                    // bubbles are already everywhere on the
                    // first frame after plug-in.
                    particles.clear()
                    repeat(14) {
                        val life = 2600L + random.nextLong(2600L)
                        particles += newBubble(
                            frame - random.nextLong(life), random
                        ).also { it.lifeMs = life }
                    }
                    seeded = true
                }
                val iterator = particles.iterator()
                while (iterator.hasNext()) {
                    val particle = iterator.next()
                    if (frame - particle.bornMs > particle.lifeMs) iterator.remove()
                }
                while (particles.size < 14) {
                    // Random rebirth delay keeps spawns from
                    // ever syncing into a visible cycle.
                    particles += newBubble(frame + random.nextLong(900L), random)
                }
            }
        }
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            val timeLeft = when {
                charging && minutesToFull != null -> "${minutesToFull / 60}h ${minutesToFull % 60}m to full"
                minutesLeft != null -> "~${minutesLeft / 60}h ${minutesLeft % 60}m left"
                else -> if (charging) "Charging" else "Estimating"
            }
            KitBatteryFace(size.spanCols(), size.gridRows(), level, timeLeft, charging)
            return@HomeWidgetCard
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Explicit receiver: the TileSize `size`
                // parameter would otherwise shadow DrawScope's.
                val w = this.size.width
                val h = this.size.height
                if (w <= 0f || h <= 0f || fillFraction <= 0f) return@Canvas
                val surfaceY = h * (1f - fillFraction)
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            fillColor.copy(alpha = if (charging) 0.30f else 0.42f),
                            fillColor.copy(alpha = if (charging) 0.14f else 0.72f)
                        ),
                        startY = surfaceY,
                        endY = h
                    ),
                    topLeft = Offset(0f, surfaceY),
                    size = Size(w, h - surfaceY)
                )
                drawLine(
                    color = if (charging) {
                        Color(0xFFA0FFC6).copy(alpha = 0.85f)
                    } else {
                        fillColor.copy(alpha = 0.9f)
                    },
                    start = Offset(0f, surfaceY),
                    end = Offset(w, surfaceY),
                    strokeWidth = 2.dp.toPx()
                )
                if (bubblesActive) {
                    val now = frameMs
                    val fillHeight = h - surfaceY
                    if (fillHeight > 10f) {
                        for (particle in particles) {
                            val age = now - particle.bornMs
                            if (age < 0 || age > particle.lifeMs) continue
                            val progress = age.toFloat() / particle.lifeMs.toFloat()
                            val y = h - progress * fillHeight
                            val wobble = kotlin.math.sin(
                                progress * particle.wobbleFreq * 6.2832f + particle.phase
                            ) * particle.wobbleAmpDp.dp.toPx()
                            val x = (particle.xFrac * w + wobble).coerceIn(4f, w - 4f)
                            val radius = particle.radiusDp.dp.toPx() *
                                (0.7f + 0.5f * progress)
                            val alpha = kotlin.math.sin(
                                progress * Math.PI.toFloat()
                            ).coerceIn(0f, 1f) * 0.55f
                            drawCircle(
                                color = Color(0xFFBEFFD7).copy(alpha = alpha),
                                radius = radius,
                                center = Offset(x, y)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.7f),
                                radius = radius * 0.45f,
                                center = Offset(x - radius * 0.3f, y - radius * 0.3f)
                            )
                        }
                    }
                }
            }
            // Bug 11 (Dec 20, 2026): small footprints get a
            // layout designed for them, not a cropped big
            // one. The old centered column (header +
            // percent + two-line status) overflowed a
            // 1-2 row tile and clipped to just "39%". Now:
            // tiny (<115dp) is a percent + condensed-state
            // row, small (115-170dp) keeps the column with
            // a one-line condensed status, and the full
            // layout starts where it actually fits.
            val batteryHeight = size.heightDp
            if (batteryHeight < 115f) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$level%",
                        style = com.overclocked.launcher.controlcenter.riftTitle(
                            (batteryHeight * 0.34f).coerceIn(24f, 34f), 800,
                            fillColor
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (charging) "BATTERY ⚡" else "BATTERY",
                            style = mono(9f, 700, if (charging) WidgetGreen else Color(0xFFB9B4C2), 0.18f),
                            maxLines = 1
                        )
                        Text(
                            batteryCondensedStatus(charging, minutesLeft, minutesToFull, watts),
                            style = sans(11.5f, 700, OverclockedColors.TextPrimary.copy(alpha = 0.92f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val rateLine = when {
                            charging && chargeRate != null -> "+%.1f%%/h".format(chargeRate)
                            !charging && drainRate != null -> "−%.1f%%/h drain".format(drainRate)
                            batteryTemp != null -> "Battery $batteryTemp°C"
                            else -> null
                        }
                        if (rateLine != null && batteryHeight >= 72f) {
                            Text(
                                rateLine,
                                style = mono(10f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.75f)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.Center
            ) {
                NewWidgetHeader(
                    com.overclocked.launcher.controlcenter.CcIcons.Battery,
                    if (charging) "Battery ⚡ Charging" else "Battery",
                    compact = size.heightDp < 105f,
                    color = if (charging) WidgetGreen else Color(0xFFB9B4C2)
                )
                Spacer(modifier = Modifier.height(6.dp))
                ThemeBatteryMeter(level = level, modifier = Modifier.fillMaxWidth().height(14.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "$level%",
                    style = com.overclocked.launcher.controlcenter.riftTitle(
                        (size.heightDp * 0.24f).coerceIn(26f, 42f), 800,
                        fillColor
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    when {
                        batteryHeight < 170f ->
                            batteryCondensedStatus(charging, minutesLeft, minutesToFull, watts)
                        charging && minutesToFull != null ->
                            "Full in ≈${formatPlaytime(minutesToFull)}" +
                                if (small) {
                                    watts?.let { " · %.1fW in".format(it) } ?: ""
                                } else ""
                        charging -> "Charging…" +
                            if (small) {
                                watts?.let { " · %.1fW in".format(it) } ?: ""
                            } else ""
                        minutesLeft != null -> "≈${formatPlaytime(minutesLeft)} at this draw"
                        else -> "Learning your drain…"
                    },
                    style = sans(12.5f, 700, OverclockedColors.TextPrimary.copy(alpha = 0.9f)),
                    maxLines = if (batteryHeight < 170f) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!small) {
                    // Watts divider row (mockup): watts on
                    // the left, the charge story on the
                    // right. Hidden at Small, where the
                    // watts ride the time line instead.
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.12f))
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            watts?.let {
                                if (charging) "+%.1fW in".format(it)
                                else "%.1fW draw".format(it)
                            } ?: "—W",
                            style = mono(11f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.85f)),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            when {
                                charging -> "Energy rising"
                                chargeRate != null && level < 100 ->
                                    "full by ${fullByLabel(level, chargeRate)} if plugged in now"
                                else -> "Plug in to see full-by estimate"
                            },
                            style = sans(11.5f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.78f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Large audit (Dec 19, 2026): Large earns its
                // space with the measured rate and the battery
                // temperature — both real reads already on
                // this card, nothing estimated.
                if (size.cellRows(LocalHomeCellDp.current) >= 5) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val rateText = when {
                            charging && chargeRate != null -> "+%.1f%%/h charge".format(chargeRate)
                            !charging && drainRate != null -> "−%.1f%%/h drain".format(drainRate)
                            else -> "Rate learning…"
                        }
                        Text(
                            rateText,
                            style = mono(11f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.85f)),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            batteryTemp?.let { "Battery $it°C" } ?: "Battery —",
                            style = mono(11f, 600, tempValueColor(batteryTemp)),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * 0.5.6: today's playtime against a daily goal. Minutes come from
 * the per-day bucket PlaySessions.apply maintains (per-day minutes
 * were never stored before 0.5.6, so today only counts sessions
 * that ended after the update); games touched today also counts
 * playedDays, which older sessions already recorded. The goal
 * lives in the widget's target (minutes, 150 by default) and the
 * Y menu cycles it — this card reports focus so Y can find it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodaySessionWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    playtime: Map<String, PlaytimeEntry>,
    editing: Boolean = false,
    onTap: () -> Unit = {},
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val accent = LocalAccentColor.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            tick += 1
        }
    }
    // Same epoch-day numbering PlaySessions stores (epochMs / 86400000).
    val today = remember(tick) { System.currentTimeMillis() / 86_400_000L }
    val goal = widget.target.toIntOrNull()?.takeIf { it > 0 } ?: 150
    val minutes = playtime.values.filter { it.dayEpochDay == today }.sumOf { it.dayMinutes }
    val gamesToday = playtime.values.count { today in it.playedDays || it.dayEpochDay == today }
    val longestToday = playtime.values.filter { it.dayEpochDay == today }
        .maxOfOrNull { it.dayLongestMinutes } ?: 0
    val fraction = if (goal > 0) minutes.toFloat() / goal.toFloat() else 0f
    val compact = size.heightDp < 140f
    // Large audit (Dec 19, 2026): Large grows the ring past
    // Medium's cap and adds the last-7-days played strip
    // below (playedDays is real tracked data; per-day minutes
    // history is not stored, so the strip shows played/not,
    // never invented minutes).
    val large = size.cellRows(LocalHomeCellDp.current) >= 5
    val ringSize = (size.heightDp * 0.42f).coerceIn(44f, if (large) 116f else 84f).dp
    val weekPlayed = remember(today, playtime) {
        (6 downTo 0).map { offset ->
            val day = today - offset
            playtime.values.any { day in it.playedDays || it.dayEpochDay == day }
        }
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitTodayFace(size.spanCols(), size.gridRows(), formatPlaytime(minutes), formatPlaytime(goal), fraction)
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Clock, "Today",
                compact = size.heightDp < 105f, color = accent
            ) {
                if (fraction >= 1f) HomeAccentChip("Goal reached")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(ringSize),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = this.size.minDimension * 0.13f
                        drawCircle(
                            Color.White.copy(alpha = 0.1f),
                            radius = this.size.minDimension / 2 - sw / 2,
                            style = Stroke(sw)
                        )
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                            useCenter = false,
                            topLeft = Offset(sw / 2, sw / 2),
                            size = Size(this.size.width - sw, this.size.height - sw),
                            style = Stroke(sw, cap = StrokeCap.Round)
                        )
                    }
                    // Mockup: the goal sits inside the ring
                    // ("95m / of 150m"), the percent beside it.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatPlaytime(minutes),
                            style = com.overclocked.launcher.controlcenter.riftTitle(
                                (ringSize.value * 0.26f).coerceIn(12f, 24f), 800,
                                OverclockedColors.TextPrimary
                            ),
                            maxLines = 1
                        )
                        Text(
                            "of ${formatPlaytime(goal)}",
                            style = sans(
                                (ringSize.value * 0.13f).coerceIn(8f, 11f), 600,
                                OverclockedColors.TextMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}% there",
                        style = sans(
                            (size.heightDp * 0.09f).coerceIn(14f, 19f), 800,
                            OverclockedColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                    if (!compact) {
                        Text(
                            when {
                                minutes >= goal -> "Goal reached"
                                minutes == 0 && gamesToday == 0 -> "No sessions yet today"
                                else -> "${formatPlaytime(goal - minutes)} to goal"
                            },
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                }
            }
            if (!compact && (gamesToday > 0 || longestToday > 0)) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    buildString {
                        if (gamesToday > 0) {
                            append("$gamesToday ${if (gamesToday == 1) "game" else "games"}")
                        }
                        if (longestToday > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("longest ${formatPlaytime(longestToday)}")
                        }
                    },
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (large) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    weekPlayed.forEachIndexed { index, played ->
                        val day = today - (6 - index)
                        val letter = java.time.LocalDate.ofEpochDay(day)
                            .dayOfWeek.name.take(1)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(
                                        if (played) accent
                                        else Color.White.copy(alpha = 0.14f)
                                    )
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                letter,
                                style = mono(9f, 600, OverclockedColors.TextMuted),
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "${weekPlayed.count { it }} of the last 7 days played",
                    style = sans(11f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
        }
    }
}

/** Battery temperature in °C from the sticky battery intent, or null. */
internal fun readBatteryTempC(context: Context): Int? {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    return batteryTempC(tenths)
}

/**
 * Temp value color (Chris, Dec 19, 2026, phase 4): blue
 * under 50 °C, yellow 50–70 °C, red over 70 °C. The
 * thresholds are always °C — [temp] is the raw Celsius
 * reading; the °F toggle converts display text only.
 * (The throttling status label keeps thermalLevel's own
 * system thresholds; this colors the numbers/gauges.)
 */
internal fun tempValueColor(temp: Int?): Color = when {
    temp == null -> OverclockedColors.TextMuted
    temp > 70 -> HeatRed
    temp >= 50 -> HeatYellow
    else -> HeatBlue
}

/** The mockup's heat word for a temperature (Cool / Warm / Hot), or null without a sensor. */
internal fun heatWord(temp: Int?): String? = when {
    temp == null -> null
    temp > 70 -> "Hot"
    temp >= 50 -> "Warm"
    else -> "Cool"
}

/**
 * The Thermals gauge scale (Chris, Dec 19, 2026, phase 5):
 * fill = temp/100 — 100 °C is the full gauge, no lower cap
 * (85 °C fills 85% and reads red). Null when the sensor is
 * missing, so the gauge shows its empty track.
 */
internal fun thermalTempFraction(temp: Int?): Float? =
    temp?.let { (it / 100f).coerceIn(0f, 1f) }

/**
 * 0.5.6: CPU / GPU / battery temperatures with the throttling
 * status. CPU and GPU temps come from the control center's
 * LiveStats sampler (the same CcStats the panel shows — no second
 * sensor path); battery temp from the sticky battery intent. The
 * status is the worse of PowerManager's thermal status and the
 * CPU temperature thresholds ([thermalLevel]), so it never
 * understates the heat. "Peak this session" is the highest CPU
 * temp since the Rift process started ([ThermalsTracker], fed by
 * this loop and the control center's). A missing sensor shows
 * "—", never an invented number. Refreshes every 2 seconds while
 * composed; tap opens the control center.
 *
 * Mockup conformance (Dec 19, 2026): every metric is a
 * control-center-style perimeter heat ring (the SquareMeter
 * trace: a fill stroke grows around the tile's rounded-rect
 * perimeter, fill = temp/100). Small/Medium show CPU, GPU
 * and battery tiles with their heat word (Cool/Warm/Hot)
 * and the session peak as a footer line; the 2x2 Small
 * keeps the peak as its fourth tile. Large adds RAM (fills
 * by % used), the fan mode (OdinControl read-back — the
 * sampler reports no fan duty or rpm on this device, so
 * the tile names the mode and leaves its ring empty rather
 * than inventing a speed), and power draw. The throttling
 * state is a labeled pill. Temp colors are the mockup's
 * blue under 50 °C, yellow 50–70, red over 70 (see
 * [tempValueColor]); the °F toggle converts text only.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThermalsWidgetCard(
    size: TileSize,
    editing: Boolean,
    fahrenheit: Boolean = false,
    onToggleUnit: () -> Unit = {},
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var stats by remember { mutableStateOf(CcStats()) }
    var batteryTemp by remember { mutableStateOf<Int?>(null) }
    var thermalStatus by remember { mutableStateOf(0) }
    var peak by remember { mutableStateOf(ThermalsTracker.peakCpuTemp) }
    var fanMode by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val live = LiveStats(context.applicationContext)
        while (true) {
            val sampled = withContext(Dispatchers.IO) {
                runCatching { live.sample() }.getOrNull()
            }
            if (sampled != null) {
                stats = sampled
                ThermalsTracker.recordSensors(sampled.cpuTemp, sampled.gpuTemp, readBatteryTempC(context))
                peak = ThermalsTracker.peakCpuTemp
            }
            batteryTemp = readBatteryTempC(context)
            fanMode = OdinControl.readInt(context, OdinControl.Key.FAN_MODE)
            thermalStatus = runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                    .currentThermalStatus
            }.getOrDefault(0)
            delay(2000)
        }
    }
    val level = thermalLevel(thermalStatus, stats.cpuTemp)
    val (statusLabel, statusColor) = when (level) {
        ThermalLevel.OK -> "No throttling" to WidgetGreen
        ThermalLevel.WARM -> "Warm" to WidgetYellow
        ThermalLevel.THROTTLING -> "Throttling" to WidgetRed
    }
    // X toggles °C/°F (big PR); conversion at display only.
    fun tempText(c: Int?): String = c?.let {
        if (fahrenheit) "${(it * 9 / 5 + 32)}°F" else "$it°C"
    } ?: "—"
    fun tempFraction(c: Int?): Float? = thermalTempFraction(c)
    // Size classes (Wide presets: S 4x2, M 8x2, L 8x3).
    val rows = size.cellRows(LocalHomeCellDp.current)
    val large = rows >= 5
    val small = !large && size.spanCols() <= 4
    val oneRow = rows <= 1

    @Composable
    fun cpuTile(modifier: Modifier) = ThermalGaugeTile(
        label = "CPU",
        value = tempText(stats.cpuTemp),
        sub = if (large) {
            stats.cpuLoad?.let { "$it% load" } ?: heatWord(stats.cpuTemp)
        } else {
            heatWord(stats.cpuTemp)
        },
        fraction = tempFraction(stats.cpuTemp),
        color = tempValueColor(stats.cpuTemp),
        valueSize = if (oneRow) 15f else 20f,
        modifier = modifier
    )
    @Composable
    fun gpuTile(modifier: Modifier) = ThermalGaugeTile(
        label = "GPU",
        value = tempText(stats.gpuTemp),
        sub = if (large) {
            stats.gpuLoad?.let { "$it% load" } ?: heatWord(stats.gpuTemp)
        } else {
            heatWord(stats.gpuTemp)
        },
        fraction = tempFraction(stats.gpuTemp),
        color = tempValueColor(stats.gpuTemp),
        valueSize = if (oneRow) 15f else 20f,
        modifier = modifier
    )
    @Composable
    fun batteryTile(modifier: Modifier) = ThermalGaugeTile(
        label = "BATTERY",
        value = tempText(batteryTemp),
        sub = if (large) {
            stats.batteryWatts?.let { "%.1fW".format(it) } ?: heatWord(batteryTemp)
        } else {
            heatWord(batteryTemp)
        },
        fraction = tempFraction(batteryTemp),
        color = tempValueColor(batteryTemp),
        valueSize = if (oneRow) 15f else 20f,
        modifier = modifier
    )
    @Composable
    fun peakTile(modifier: Modifier) = ThermalGaugeTile(
        label = "PEAK",
        value = tempText(peak),
        sub = "session",
        fraction = tempFraction(peak),
        color = tempValueColor(peak),
        valueSize = if (oneRow) 13f else 18f,
        modifier = modifier
    )

    // Mockup: the session peak is a footer line under the
    // tiles ("Session peak 74°C · hot"), not a fourth tile,
    // except in the 2x2 Small where it fills the grid.
    @Composable
    fun peakLine() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Session peak",
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                tempText(peak),
                style = mono(12f, 800, tempValueColor(peak)),
                maxLines = 1
            )
            heatWord(peak)?.let { word ->
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    "· ${word.lowercase()}",
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
        }
    }

    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        preClickable = Modifier.widgetXOption(editing, onToggleUnit),
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            fun n(c: Int?) = c?.toString() ?: "—"
            KitTempsFace(
                size.spanCols(), size.gridRows(),
                n(stats.cpuTemp), n(stats.gpuTemp), n(batteryTemp), n(peak),
                statusLabel,
                thermalTempFraction(stats.cpuTemp) ?: 0f,
                thermalTempFraction(stats.gpuTemp) ?: 0f,
                thermalTempFraction(batteryTemp) ?: 0f,
                thermalTempFraction(peak) ?: 0f,
            )
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(if (oneRow) 10.dp else 14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (!oneRow) {
                NewWidgetHeader(
                    com.overclocked.launcher.controlcenter.CcIcons.Thermometer, "Thermals",
                    compact = false
                ) {
                    // Mockup: the throttling state is a
                    // labeled pill, not a mystery dot.
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            statusLabel,
                            style = sans(10.5f, 800, statusColor),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            when {
                oneRow -> {
                    // 1-row custom drag: the four S/M metrics
                    // in a single row of compact gauges.
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        cpuTile(Modifier.weight(1f).fillMaxHeight())
                        gpuTile(Modifier.weight(1f).fillMaxHeight())
                        batteryTile(Modifier.weight(1f).fillMaxHeight())
                        peakTile(Modifier.weight(1f).fillMaxHeight())
                    }
                }
                small -> {
                    // Small (4x2): the four metrics as a 2x2
                    // gauge grid.
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cpuTile(Modifier.weight(1f).fillMaxHeight())
                            gpuTile(Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            batteryTile(Modifier.weight(1f).fillMaxHeight())
                            peakTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
                !large -> {
                    // Medium (8x3): CPU / GPU / battery tiles
                    // over the session-peak line (mockup).
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cpuTile(Modifier.weight(1f).fillMaxHeight())
                            gpuTile(Modifier.weight(1f).fillMaxHeight())
                            batteryTile(Modifier.weight(1f).fillMaxHeight())
                        }
                        peakLine()
                    }
                }
                else -> {
                    // Large (8x5): the temp row, then RAM /
                    // fan / draw in the same ring style, then
                    // the session-peak line (mockup). Every
                    // number is a real sampler or OdinControl
                    // read; a missing one reads "—".
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cpuTile(Modifier.weight(1f).fillMaxHeight())
                            gpuTile(Modifier.weight(1f).fillMaxHeight())
                            batteryTile(Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThermalGaugeTile(
                                label = "RAM",
                                value = if (stats.ramTotalGb > 0f) {
                                    "${(stats.ramUsedGb / stats.ramTotalGb * 100).roundToInt()}%"
                                } else "—",
                                sub = if (stats.ramTotalGb > 0f) {
                                    "%.1f of %.0f GB".format(stats.ramUsedGb, stats.ramTotalGb)
                                } else null,
                                fraction = if (stats.ramTotalGb > 0f) {
                                    (stats.ramUsedGb / stats.ramTotalGb).coerceIn(0f, 1f)
                                } else null,
                                color = accent,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            ThermalGaugeTile(
                                label = "FAN",
                                value = if (fanMode != null) fanLabel(fanMode) else "—",
                                sub = "mode",
                                // No fan-duty/rpm source on this
                                // device: the ring stays empty
                                // rather than inventing a speed.
                                fraction = null,
                                color = accent,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            ThermalGaugeTile(
                                label = "DRAW",
                                value = stats.batteryWatts?.let { "%.1fW".format(it) } ?: "—",
                                sub = "25W scale",
                                fraction = stats.batteryWatts?.let {
                                    (it / 25f).coerceIn(0f, 1f)
                                },
                                color = accent,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                        peakLine()
                    }
                }
            }
        }
    }
}

/**
 * One Thermals metric tile (phase 4): the control center's
 * SquareMeter treatment on the home card — a fill stroke
 * traced around the rounded-rect perimeter (track under
 * fill, animated), label on top, big value, small sub.
 * [fraction] null (no sensor) leaves the track empty and
 * the caller shows "—".
 */
@Composable
private fun ThermalGaugeTile(
    label: String,
    value: String,
    sub: String?,
    fraction: Float?,
    color: Color,
    valueSize: Float = 20f,
    modifier: Modifier = Modifier
) {
    val anim by animateFloatAsState(
        (fraction ?: 0f).coerceIn(0f, 1f), tween(450), label = "thermalGauge"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .drawBehind {
                // DrawScope size, captured by the receiver —
                // the perimeter is this tile's own bounds.
                val sw = 3.dp.toPx()
                val path = perimeterPath(size.width, size.height, 14.dp.toPx(), sw / 2f)
                drawPath(
                    path, Color.White.copy(alpha = 0.08f),
                    style = Stroke(sw, cap = StrokeCap.Round)
                )
                if (anim > 0f) {
                    val pm = PathMeasure()
                    pm.setPath(path, false)
                    val seg = Path()
                    pm.getSegment(0f, pm.length * anim, seg, true)
                    drawPath(seg, color, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
            .padding(horizontal = 9.dp, vertical = 8.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = mono(8.5f, 700, OverclockedColors.TextMuted, 0.12f),
                maxLines = 1
            )
            Text(
                value,
                style = mono(valueSize, 800, color),
                maxLines = 1
            )
            if (sub != null) {
                Text(
                    sub,
                    style = mono(9f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Rounded-rect outline path starting at the top center,
 * going clockwise — the control center's SquareMeter
 * trace (ControlCenterPanel.outlinePath), mirrored here
 * because that helper is private to the panel.
 */
private fun perimeterPath(w: Float, h: Float, r: Float, inset: Float): Path {
    val l = inset; val t = inset; val rr = w - inset; val b = h - inset
    val rad = r.coerceAtMost(minOf(rr - l, b - t) / 2f)
    return Path().apply {
        moveTo(w / 2f, t)
        lineTo(rr - rad, t)
        arcTo(Rect(rr - 2 * rad, t, rr, t + 2 * rad), -90f, 90f, false)
        lineTo(rr, b - rad)
        arcTo(Rect(rr - 2 * rad, b - 2 * rad, rr, b), 0f, 90f, false)
        lineTo(l + rad, b)
        arcTo(Rect(l, b - 2 * rad, l + 2 * rad, b), 90f, 90f, false)
        lineTo(l, t + rad)
        arcTo(Rect(l, t, l + 2 * rad, t + 2 * rad), 180f, 90f, false)
        lineTo(w / 2f, t)
    }
}

/**
 * Next brightness step for the Quick toggles chip: 25 / 50 / 75 /
 * 100 %, wrapping to 25 past the top. A current value between
 * steps moves to the next step above it (74 % lands on 75, not
 * 100); within 2 points of the top counts as maxed, so the chip
 * wraps instead of sticking at ~100.
 */
internal fun nextBrightnessStep(currentPct: Int): Int {
    val steps = listOf(25, 50, 75, 100)
    if (currentPct >= 98) return 25
    return steps.firstOrNull { it > currentPct } ?: 25
}

/** Current screen brightness as a percent, or null when unreadable. */
internal fun readBrightnessPct(context: Context): Int? = runCatching {
    (Settings.System.getInt(
        context.contentResolver, Settings.System.SCREEN_BRIGHTNESS
    ) / 255f * 100).roundToInt()
}.getOrNull()

/**
 * 0.5.6: performance profile, fan, radios and brightness toggled
 * in place — distinct from the QUICK_SETTINGS widget, which only
 * glances at state and opens the panel. Every action reuses the
 * control center's own machinery and rules:
 *
 * - Profile chips apply ClusterTune drive modes through the same
 *   [DriveModeUi] the Performance widget uses (Chill / Balanced /
 *   Sport / Beast). When ClusterTune is not ready, a profile tap
 *   opens the panel, where its ClusterTune section explains why.
 * - The fan chip cycles the AYN fan modes (Off / Quiet / Smart /
 *   Sport) through OdinControl with read-back, exactly like the
 *   panel's fan control, including the write-settings route when
 *   the device refuses.
 * - Wi-Fi / Bluetooth / Airplane open the same system panels the
 *   control center opens — modern Android does not let apps flip
 *   radios directly, and this widget does not pretend otherwise.
 * - Brightness cycles 25 / 50 / 75 / 100 % through
 *   Settings.System like the panel's slider (manual mode first,
 *   write-settings route when not granted).
 *
 * Chips are individually focusable for D-pad/stick navigation;
 * tapping the card body (outside the chips) opens the full
 * control center. Long-press keeps the house behavior (pick the
 * tile up for editing), so it does not open the panel.
 */
/** Big PR: Quick toggles groups the X picker can add/remove. */
private val QUICK_TOGGLE_GROUPS = listOf(
    "profiles" to "Performance profiles",
    "fan" to "Fan",
    "wifi" to "Wi-Fi",
    "bluetooth" to "Bluetooth",
    "airplane" to "Airplane",
    "brightness" to "Brightness",
    "dnd" to "Do Not Disturb",
    "battery" to "Battery Saver",
    // Mockup Large set (Dec 19, 2026): the extra toggles
    // that earn Large its 3x4 grid. Location/NFC open their
    // system panels like the radios; auto-rotate writes
    // Settings.System through the same write-settings route
    // as brightness; the flashlight drives the camera torch
    // directly (setTorchMode needs no CAMERA permission).
    "location" to "Location",
    "nfc" to "NFC",
    "autorotate" to "Auto-rotate",
    "flashlight" to "Flashlight",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTogglesWidgetCard(
    size: TileSize,
    driveModeUi: DriveModeUi?,
    editing: Boolean,
    /** Chosen groups (widget target); blank = all groups. */
    chosen: Set<String> = emptySet(),
    onChosenChange: (Set<String>) -> Unit = {},
    pickerTick: Int = 0,
    onOpenPanel: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    // Poll only while the launcher is on screen, like the Quick
    // settings widget.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { delay(2_000); tick++ }
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val wifi = wifiEnabled(context)
    val bluetooth = bluetoothEnabled(context)
    val airplane = airplaneEnabled(context)
    val fan = OdinControl.readInt(context, OdinControl.Key.FAN_MODE)
    val brightnessPct = readBrightnessPct(context)
    val dnd = isDndOn(context)
    val batterySaver = batterySaverOn(context)
    val locationOn = runCatching {
        Settings.Secure.getInt(
            context.contentResolver, Settings.Secure.LOCATION_MODE, 0
        ) != Settings.Secure.LOCATION_MODE_OFF
    }.getOrDefault(false)
    val nfcOn = runCatching {
        android.nfc.NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
    }.getOrDefault(false)
    val autoRotate = runCatching {
        Settings.System.getInt(
            context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
        ) == 1
    }.getOrDefault(false)
    // Flashlight torch: state arrives through the torch
    // callback (the 2s poll above also re-reads the other
    // states); the camera id is the first flash-capable
    // camera, or null on a device without one.
    var torchOn by remember { mutableStateOf(false) }
    val torchCameraId = remember {
        runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(
                    android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE
                ) == true
            }
        }.getOrNull()
    }
    DisposableEffect(torchCameraId) {
        val cameraId = torchCameraId ?: return@DisposableEffect onDispose {}
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id == cameraId) torchOn = enabled
            }
        }
        runCatching { cm.registerTorchCallback(context.mainExecutor, callback) }
        onDispose { runCatching { cm.unregisterTorchCallback(callback) } }
    }
    // X opens the add/remove picker (big PR) — full customization,
    // like the widget-add menu. B or X closes it.
    var pickerOpen by remember { mutableStateOf(false) }
    // Home refresh: the Y menu's "Choose toggles" row bumps
    // this tick to open the same chooser X opens.
    LaunchedEffect(pickerTick) {
        if (pickerTick > 0) pickerOpen = true
    }
    LaunchedEffect(editing) {
        if (editing) pickerOpen = false
    }
    // Phase 4 (Chris, Dec 19, 2026): Large shows the
    // expanded set — every group the picker offers, laid
    // out fully — while Small/Medium show the user's
    // chosen compact set. The picker always edits the
    // chosen set (what S/M render); at Large its picks
    // still persist for when the tile shrinks back.
    val allGroups = QUICK_TOGGLE_GROUPS.map { it.first }.toSet()
    val chosenSet = if (chosen.isEmpty()) allGroups else chosen
    val large = size.cellRows(LocalHomeCellDp.current) >= 5
    val shown = if (large) allGroups else chosenSet
    fun toggleGroup(id: String) {
        val next = if (id in chosenSet) chosenSet - id else chosenSet + id
        if (next.isNotEmpty()) onChosenChange(next)
    }

    fun openSettings(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    fun openWriteSettings() {
        openSettings(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                android.net.Uri.parse("package:" + context.packageName)
            )
        )
    }
    fun cycleFan() {
        // The AYN fan modes the panel offers (ControlCenterPanel).
        val order = listOf(0, 1, 4, 5)
        val next = order[(order.indexOf(fan ?: 4) + 1) % order.size]
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                OdinControl.writeInt(context, OdinControl.Key.FAN_MODE, next)
            }
            if (result.ok) {
                withContext(Dispatchers.IO) { OdinControl.notifyFanUi(context) }
            } else if (result.needsWritePermission) {
                openWriteSettings()
            }
            tick++
        }
    }
    fun cycleBrightness() {
        if (!Settings.System.canWrite(context)) {
            openWriteSettings()
            return
        }
        val next = nextBrightnessStep(brightnessPct ?: 50)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        (next * 255 / 100).coerceIn(1, 255)
                    )
                }
            }
            tick++
        }
    }

    fun toggleAutoRotate() {
        if (!Settings.System.canWrite(context)) {
            openWriteSettings()
            return
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        if (autoRotate) 0 else 1
                    )
                }
            }
            tick++
        }
    }
    fun toggleFlashlight() {
        val cameraId = torchCameraId
        if (cameraId == null) {
            onOpenPanel()
            return
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    cm.setTorchMode(cameraId, !torchOn)
                }
            }
            tick++
        }
    }

    val clusterReady = driveModeUi?.status is ClusterTune.Status.Ready
    val profileNote = when {
        driveModeUi == null -> "ClusterTune profile unavailable — tap a profile for the panel"
        !clusterReady -> "ClusterTune not ready — tap a profile for the panel"
        driveModeUi.currentMode == null -> "Custom ClusterTune tuning"
        else -> null
    }
    val compact = size.heightDp < 140f
    val small = size.spanCols() <= 4 || size.cellRows(LocalHomeCellDp.current) <= 2
    val cap = when {
        large -> 12
        small -> 4
        else -> 6
    }
    val chipIds = buildList {
        listOf(
            "wifi", "bluetooth", "brightness", "dnd", "fan",
            "battery", "airplane", "location", "nfc",
            "autorotate", "flashlight"
        ).forEach { if (it in shown) add(it) }
        if ("profiles" in shown) {
            ClusterTune.DriveMode.entries.forEach { add("profile:${it.name}") }
        }
    }
    val pooledIds = if (chipIds.size > cap) {
        val noProfiles = chipIds.filter { !it.startsWith("profile:") }
        if (noProfiles.isNotEmpty()) noProfiles else chipIds
    } else {
        chipIds
    }
    val visibleIds = pooledIds.take(cap)
    val hiddenCount = chipIds.size - visibleIds.size
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(if (isGlassTheme() && !pickerOpen) false else pickerOpen || visibleIds.isNotEmpty())
    }
    var wasPickerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(pickerOpen) {
        if (wasPickerOpen && !pickerOpen) {
            kotlinx.coroutines.delay(32)
            primaryFocusRequester?.let { runCatching { it.requestFocus() } }
        }
        wasPickerOpen = pickerOpen
    }
    // Chip builders shared by the compact (S/M) and
    // expanded (Large) layouts — one definition per chip,
    // so the two layouts can never drift apart.
    @Composable
    fun profileChip(mode: ClusterTune.DriveMode, modifier: Modifier, isPrimary: Boolean = false) {
        ToggleChip(
            label = mode.label,
            icon = null,
            on = clusterReady && driveModeUi?.currentMode == mode,
            modifier = modifier,
            focusRequester = if (isPrimary) primaryFocusRequester else null,
            onPrimaryFocusChanged = if (isPrimary) primaryFocusReporter else null,
            onClick = {
                if (!editing) {
                    val ui = driveModeUi
                    if (ui != null && clusterReady && !ui.applying) {
                        ui.onApply(mode)
                    } else {
                        onOpenPanel()
                    }
                }
            },
            onLongPress = onLongPress,
            onFocused = onFocused
        )
    }
    @Composable
    fun fanChip(modifier: Modifier, isPrimary: Boolean = false) {
        ToggleChip(
            label = if (fan == null) "Fan · n/a" else "Fan · ${fanLabel(fan)}",
            icon = null,
            on = fan != null && fan != 0,
            modifier = modifier,
            focusRequester = if (isPrimary) primaryFocusRequester else null,
            onPrimaryFocusChanged = if (isPrimary) primaryFocusReporter else null,
            onClick = {
                if (!editing) {
                    if (fan == null) onOpenPanel() else cycleFan()
                }
            },
            onLongPress = onLongPress,
            onFocused = onFocused
        )
    }
    @Composable
    fun radioChip(id: String, modifier: Modifier, isPrimary: Boolean = false) {
        val chipReq = if (isPrimary) primaryFocusRequester else null
        val chipRep = if (isPrimary) primaryFocusReporter else null
        when (id) {
            "wifi" -> ToggleChip(
                label = "Wi-Fi",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Wifi,
                on = wifi,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "bluetooth" -> ToggleChip(
                label = "Bluetooth",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Bluetooth,
                on = bluetooth,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "airplane" -> ToggleChip(
                label = "Airplane",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Plane,
                on = airplane,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "brightness" -> ToggleChip(
                label = brightnessPct?.let { "$it%" } ?: "—",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Sun,
                on = false,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = { if (!editing) cycleBrightness() },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "dnd" -> ToggleChip(
                label = "DND",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Moon,
                on = dnd,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "battery" -> ToggleChip(
                label = "Saver",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                on = batterySaver,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "location" -> ToggleChip(
                label = "Location",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Led,
                on = locationOn,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "nfc" -> ToggleChip(
                label = "NFC",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Hz,
                on = nfcOn,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = {
                    if (!editing) {
                        openSettings(Intent(Settings.ACTION_NFC_SETTINGS))
                    }
                },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "autorotate" -> ToggleChip(
                label = "Auto-rotate",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                on = autoRotate,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = { if (!editing) toggleAutoRotate() },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
            "flashlight" -> ToggleChip(
                label = "Flashlight",
                icon = com.overclocked.launcher.controlcenter.CcIcons.Flashlight,
                on = torchOn,
                modifier = modifier,
                focusRequester = chipReq,
                onPrimaryFocusChanged = chipRep,
                onClick = { if (!editing) toggleFlashlight() },
                onLongPress = onLongPress,
                onFocused = onFocused
            )
        }
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() && !pickerOpen,
        preClickable = Modifier
            .widgetXOption(editing) { pickerOpen = !pickerOpen }
            .onPreviewKeyEvent { e ->
                if (pickerOpen && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    e.key == androidx.compose.ui.input.key.Key.ButtonB
                ) { pickerOpen = false; true } else false
            },
        onClick = { if (!pickerOpen) onOpenPanel() },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme() && !pickerOpen) {
            KitTogglesFace(size.spanCols(), size.gridRows(), listOf("Wi-Fi" to true, "Bluetooth" to true, "Fan" to true, "120 Hz" to true))
            return@HomeWidgetCard
        }
        if (pickerOpen) {
            // Add/remove picker: A toggles a group (persisted via
            // the widget target), B/X closes. At least one group
            // always stays.
            Column(
                Modifier.fillMaxSize().padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "CHOOSE TOGGLES",
                    style = mono(10f, 600, LocalAccentColor.current, 0.14f),
                    maxLines = 1,
                )
                if (large) {
                    Text(
                        "Large shows every group — these picks apply to Small and Medium.",
                        style = sans(11f, 600, OverclockedColors.TextMuted),
                        maxLines = 2
                    )
                }
                QUICK_TOGGLE_GROUPS.forEachIndexed { index, (id, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .focusProperties { canFocus = !editing }
                            .then(
                                if (index == 0 && primaryFocusRequester != null) {
                                    Modifier.focusRequester(primaryFocusRequester)
                                } else Modifier
                            )
                            .onFocusChanged {
                                if (index == 0) primaryFocusReporter(it.isFocused)
                                if (it.isFocused) onFocused()
                            }
                            .focusOutline(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (id in chosenSet) LocalAccentColor.current.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
                            .border(1.dp, if (id in chosenSet) LocalAccentColor.current.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                            .foundationCombinedClickable(onClick = { toggleGroup(id) }, onLongClick = onLongPress)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (id in chosenSet) "✓" else "＋",
                            style = mono(12f, 700, if (id in chosenSet) LocalAccentColor.current else OverclockedColors.TextMuted),
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = sans(12.5f, 600, OverclockedColors.TextPrimary), maxLines = 1)
                    }
                }
            }
        } else {
        // Mockup conformance (Dec 19, 2026): pill toggles
        // in a width-wrapping grid — Small shows 4, Medium
        // 6, Large a full 3x4 of 12 — under a "Quick
        // toggles" eyebrow with the X · Choose affordance.
        // The chosen groups (X picker) decide the pool;
        // when the pool overflows the size's count, the
        // profile chips yield first (Cluster Tune owns
        // profiles; they stay one X-pick away) and the
        // overflow is named under the grid.
        @Composable
        fun chipFor(id: String, modifier: Modifier, isPrimary: Boolean) {
            when {
                id == "fan" -> fanChip(modifier, isPrimary)
                id.startsWith("profile:") -> {
                    val mode = ClusterTune.DriveMode.entries.firstOrNull {
                        it.name == id.removePrefix("profile:")
                    }
                    if (mode != null) profileChip(mode, modifier, isPrimary)
                }
                else -> radioChip(id, modifier, isPrimary)
            }
        }
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            val primaryId = visibleIds.firstOrNull()
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Sliders, "Quick toggles",
                compact = size.heightDp < 105f
            ) {
                HomePlainChip(
                    "X · Choose",
                    modifier = if (primaryId == null) {
                        Modifier
                            .then(
                                if (primaryFocusRequester != null) {
                                    Modifier.focusRequester(primaryFocusRequester)
                                } else Modifier
                            )
                            .onFocusChanged { primaryFocusReporter(it.isFocused) }
                    } else Modifier,
                    onClick = { if (!editing) pickerOpen = true },
                    onLongClick = onLongPress,
                    onFocused = onFocused
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Large is the mockup's 3-column grid;
                // smaller tiles wrap by real width so
                // narrow drags stop crowding.
                val cols = if (large) {
                    3
                } else {
                    (maxWidth.value / 150f).toInt().coerceIn(2, 3)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleIds.chunked(cols).forEach { rowIds ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowIds.forEach { id ->
                                chipFor(id, Modifier.weight(1f), isPrimary = (id == primaryId))
                            }
                            repeat(cols - rowIds.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (hiddenCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "$hiddenCount more at Large",
                    style = sans(10.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
            if (profileNote != null && !compact && "profiles" in shown) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    profileNote,
                    style = sans(11f, 600, OverclockedColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
                } // else (picker closed)
        }
    }
}

/**
 * One quick-toggle pill (mockup .tgl): white 6% with a
 * hairline stroke at radius 12 when off; accent 20% fill
 * with a 60% accent border and lightened accent text
 * when on — Control Center's toggle language.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToggleChip(
    label: String,
    icon: ImageVector?,
    on: Boolean,
    modifier: Modifier = Modifier,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onPrimaryFocusChanged: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val homeEditing = LocalHomeEditing.current
    val shape = RoundedCornerShape(12.dp)
    val fg = if (on) {
        androidx.compose.ui.graphics.lerp(accent, Color.White, 0.7f)
    } else {
        OverclockedColors.TextPrimary
    }
    Row(
        modifier = modifier
            .focusProperties { canFocus = !homeEditing }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                onPrimaryFocusChanged?.invoke(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline(12.dp)
            .clip(shape)
            .background(if (on) accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f), shape)
            .border(
                1.dp,
                if (on) accent.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.10f),
                shape
            )
            .foundationCombinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (icon != null) {
            Icon(
                icon, null,
                tint = if (on) fg else OverclockedColors.TextMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            label,
            style = sans(11.5f, 700, fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 0.5.6: the latest screenshots and screen recordings (see
 * [RecentCaptures] for the folders read). Thumbnails come from
 * ContentResolver.loadThumbnail — no image library is bundled.
 * Tap a thumbnail (or the card body) to open that capture in the
 * user's viewer; Y offers Share and Set as wallpaper for the
 * latest shot (this card reports focus so Y can find it).
 *
 * Photo access is requested only from this widget: without the
 * grant the card explains itself and a tap asks. The grant state
 * is re-read on every resume, so returning from the system dialog
 * fills the strip without a restart.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCapturesWidgetCard(
    size: TileSize,
    editing: Boolean,
    onTap: (() -> Unit)? = null,
    onLongPress: () -> Unit,
    onRequestPermission: () -> Unit,
    onFocused: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(Permissions.hasMediaAccess(context)) }
    var captures by remember { mutableStateOf<List<RecentCaptures.Capture>>(emptyList()) }
    var weekCount by remember { mutableStateOf(0) }
    var thumbs by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }

    // Mockup conformance (Dec 19, 2026): load a dozen and
    // let the real tile size decide how many show — 4
    // columns (2 at Small), as many 16:10 rows as the
    // height honestly fits.
    val large = size.cellRows(LocalHomeCellDp.current) >= 5
    val captureCount = 12

    fun refresh() {
        granted = Permissions.hasMediaAccess(context)
        scope.launch {
            val latest = withContext(Dispatchers.IO) { RecentCaptures.latest(context, captureCount) }
            val week = withContext(Dispatchers.IO) { RecentCaptures.countThisWeek(context) }
            val loadedThumbs = withContext(Dispatchers.IO) {
                latest.mapNotNull { capture ->
                    runCatching {
                        context.contentResolver.loadThumbnail(
                            capture.uri, android.util.Size(320, 200), null
                        ).asImageBitmap()
                    }.getOrNull()?.let { capture.uri.toString() to it }
                }.toMap()
            }
            captures = latest
            weekCount = week
            thumbs = loadedThumbs
            loaded = true
        }
    }
    LaunchedEffect(captureCount) { refresh() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val compact = size.heightDp < 140f
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val hasThumbs = granted && loaded && captures.isNotEmpty()
    if (!hasThumbs) {
        androidx.compose.runtime.SideEffect {
            innerControlsReporter(false)
        }
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() || !hasThumbs,
        onClick = {
            if (!editing) {
                if (onTap != null) onTap()
                else when {
                    !granted -> onRequestPermission()
                    captures.isNotEmpty() ->
                        RecentCaptures.openCapture(context, captures.first())
                }
            }
        },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            androidx.compose.runtime.SideEffect { innerControlsReporter(false) }
            KitHead("Recent captures")
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            // Mockup header: clean eyebrow + week count,
            // no camera glyph — the captures carry the
            // visual weight.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RECENT CAPTURES",
                    style = mono(10.5f, 800, Color(0xFFB9B4C2), 0.18f),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (granted) {
                    Text(
                        "This week · $weekCount",
                        style = sans(11.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            when {
                !granted -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Tap to allow photo access",
                            style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1
                        )
                        if (!compact) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Rift shows your screenshots and clips here. Nothing leaves the device.",
                                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
                !loaded -> Text(
                    "Looking for captures…",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
                captures.isEmpty() -> Text(
                    "No captures yet — screenshots and clips land here.",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
                else -> {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cols = if (maxWidth.value < 340f || size.spanCols() <= 4) 2 else 4
                        val thumbH = ((maxWidth.value - (cols - 1) * 8f) / cols) * (10f / 16f)
                        val footerH = if (large) 30f else 0f
                        val rowsFit = ((size.heightDp - 62f - footerH) / (thumbH + 8f))
                            .toInt().coerceIn(1, 3)
                        val shown = captures.take(cols * rowsFit)
                        androidx.compose.runtime.SideEffect {
                            innerControlsReporter(shown.size > 1)
                        }
                        val firstUri = shown.firstOrNull()?.uri?.toString()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shown.chunked(cols).forEach { rowCaptures ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowCaptures.forEach { capture ->
                                        CaptureThumb(
                                            capture = capture,
                                            thumb = thumbs[capture.uri.toString()],
                                            isPrimary = capture.uri.toString() == firstUri,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (!editing) {
                                                    RecentCaptures.openCapture(context, capture)
                                                }
                                            },
                                            onLongPress = onLongPress,
                                            onFocused = onFocused
                                        )
                                    }
                                    repeat(cols - rowCaptures.size) {
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(Color.White.copy(alpha = 0.05f))
                                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(11.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (large) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Last shot · ${RecentCaptures.captureAgoLabel(captures.first().dateAddedMs)}",
                                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Y · Share latest",
                                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CaptureThumb(
    capture: RecentCaptures.Capture,
    thumb: ImageBitmap?,
    isPrimary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val homeEditing = LocalHomeEditing.current
    Box(
        modifier = modifier
            .aspectRatio(16f / 10f)
            .focusProperties { canFocus = !homeEditing }
            .then(
                if (isPrimary && primaryFocusRequester != null) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                if (isPrimary) primaryFocusReporter(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline(11.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .foundationCombinedClickable(onClick = onClick, onLongClick = onLongPress),
        contentAlignment = Alignment.Center
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = if (capture.isVideo) "Screen recording" else "Screenshot",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                com.overclocked.launcher.controlcenter.CcIcons.Cam, null,
                tint = OverclockedColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        Box(Modifier.fillMaxSize().homeGlassBorderOverlay(11.dp))
        if (capture.isVideo) {
            val duration = RecentCaptures.durationLabel(capture.durationMs)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    if (duration.isEmpty()) "▶" else "▶ $duration",
                    style = mono(8.5f, 700, Color.White),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 0.5.6 home widgets, part 3 (next unlock / up next / pick for
 * me / free this week). Same house rules as parts 1-2: status
 * colors are the mockup's, the primary accent follows the user's
 * Settings accent (LocalAccentColor), and every number shown is
 * real data or an honest empty state — no invented beat-times,
 * no fake deadlines.
 */

/**
 * Up next queue capacity (Chris, Dec 19, 2026: raised from 3
 * to 10 so the card's slow auto-scroll has a real queue to
 * walk). Every cap site reads this: target parse/write, the
 * picker pre-selection, and both queue editors.
 */
internal const val UP_NEXT_MAX_GAMES = 10

/** Up next queue ids from a widget target ("id1,id2,…", max [UP_NEXT_MAX_GAMES]). */
internal fun parseUpNextTarget(target: String): List<String> =
    target.split(",").map { it.trim() }
        .filter { it.isNotEmpty() && it != UP_NEXT_NOSCROLL_TOKEN }
        .distinct().take(UP_NEXT_MAX_GAMES)

/** The target string for an up next queue (max [UP_NEXT_MAX_GAMES], order kept). */
internal fun upNextTarget(ids: List<String>, autoScroll: Boolean = true): String =
    ids.distinct().take(UP_NEXT_MAX_GAMES).joinToString(",") +
        if (autoScroll) "" else ",$UP_NEXT_NOSCROLL_TOKEN"

/**
 * Fix round (Dec 19, 2026): the Up Next auto-scroll toggle
 * rides the widget target as a trailing token (the X panel
 * flips it); queue parsing ignores the token.
 */
internal const val UP_NEXT_NOSCROLL_TOKEN = "@noscroll"

/** True when an Up Next target keeps its auto-scroll on. */
internal fun upNextAutoScroll(target: String): Boolean =
    target.split(",").none { it.trim() == UP_NEXT_NOSCROLL_TOKEN }

/**
 * The queue the picker pre-selects: games already started, most
 * recently played first (continue playing), then unplayed games
 * in library order. Seeds up to the full queue capacity — the
 * picker shows every pin numbered, so the user trims before
 * adding.
 */
internal fun upNextDefaults(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>
): List<GameEntry> {
    val started = games
        .filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
        .sortedByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
    val unplayed = games.filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) <= 0 }
    return (started + unplayed).take(UP_NEXT_MAX_GAMES)
}

/** "played today" / "played 2d ago" / "" when never played. */
internal fun playtimeAgoLabel(
    epochMs: Long,
    nowMs: Long = System.currentTimeMillis()
): String {
    if (epochMs <= 0L) return ""
    val days = (nowMs - epochMs) / 86_400_000L
    return when {
        days <= 0L -> "played today"
        days == 1L -> "played yesterday"
        days < 7L -> "played ${days}d ago"
        days < 30L -> "played ${days / 7}w ago"
        else -> "played a while ago"
    }
}

/**
 * An up next row's sub-line: system plus real playtime. The
 * mockup's "~9h left" needs beat-time data Rift does not have,
 * so progress reads as time in plus last played — never a
 * fabricated estimate.
 */
internal fun upNextSub(
    game: GameEntry,
    entry: PlaytimeEntry?,
    nowMs: Long = System.currentTimeMillis()
): String {
    val minutes = entry?.totalMinutes ?: 0
    if (minutes <= 0) return "${game.system.label} · not started"
    val ago = playtimeAgoLabel(entry?.lastPlayedEpochMs ?: 0L, nowMs)
    return buildString {
        append(game.system.label)
        append(" · ")
        append(formatPlaytime(minutes))
        append(" in")
        if (ago.isNotEmpty()) {
            append(" · ")
            append(ago)
        }
    }
}

/** Pick-for-me target: "gameId", or "gameId|unplayed" in unplayed-only mode. */
internal fun parsePickTarget(target: String): Pair<String?, Boolean> {
    val parts = target.split("|")
    val id = parts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() }
    return id to (parts.getOrNull(1)?.trim() == "unplayed")
}

/**
 * Fix round (Note 9): an explicit Pick face pick rides the
 * target as a "|face:icon" / "|face:box" / "|face:hero"
 * segment; no segment = Auto (face follows tile size).
 */
internal fun pickFace(target: String): String? =
    target.split("|").firstOrNull { it.startsWith("face:") }
        ?.removePrefix("face:")?.takeIf { it == "icon" || it == "box" || it == "hero" }

internal enum class PickArtFace { ICON, BOX, HERO }

/** Art follows tile shape. No user face setting. */
internal fun pickArtFace(widthDp: Float, heightDp: Float): PickArtFace {
    val aspect = if (heightDp > 1f) widthDp / heightDp else 1f
    val tinySquare = heightDp < 150f || (aspect in 0.82f..1.22f && heightDp < 190f && widthDp < 220f)
    return when {
        tinySquare -> PickArtFace.ICON
        aspect >= 1.35f -> PickArtFace.HERO
        else -> PickArtFace.BOX
    }
}

/** The target string for a pick (see [parsePickTarget]). */
internal fun pickTarget(gameId: String?, unplayedOnly: Boolean, face: String? = null): String =
    (gameId ?: "") + (if (unplayedOnly) "|unplayed" else "") +
        (face?.let { "|face:$it" } ?: "")

/** Pick weight by time already sunk: untouched games win most often. */
internal fun pickWeight(totalMinutes: Int): Int = when {
    totalMinutes <= 0 -> 4
    totalMinutes < 60 -> 3
    totalMinutes < 600 -> 2
    else -> 1
}

/**
 * A weighted random pick from the library: unplayed games weigh
 * most, heavily played least. The single most recently played
 * game sits out when the pool has anyone else (it is already on
 * Jump back in), and [excludeId] (the current pick, on reroll)
 * sits out too when possible, so a reroll never repeats itself.
 * Null when the pool is empty.
 */
internal fun pickForMeGame(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    unplayedOnly: Boolean,
    excludeId: String?,
    random: kotlin.random.Random
): GameEntry? {
    var pool = if (unplayedOnly) {
        games.filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) <= 0 }
    } else {
        games
    }
    if (pool.isEmpty()) return null
    if (pool.size > 1) {
        val mostRecent = pool.maxByOrNull {
            playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L
        }
        if (mostRecent != null &&
            (playtime["game:${mostRecent.id}"]?.lastPlayedEpochMs ?: 0L) > 0L
        ) {
            pool = pool.filter { it.id != mostRecent.id }
        }
    }
    if (pool.size > 1 && excludeId != null) {
        pool = pool.filter { it.id != excludeId }
    }
    if (pool.isEmpty()) return null
    val totalWeight = pool.sumOf {
        pickWeight(playtime["game:${it.id}"]?.totalMinutes ?: 0)
    }
    var roll = random.nextInt(totalWeight)
    for (game in pool) {
        roll -= pickWeight(playtime["game:${game.id}"]?.totalMinutes ?: 0)
        if (roll < 0) return game
    }
    return pool.last()
}

/** A pick row's sub-line: system plus playtime (or "not started"). */
internal fun pickSub(game: GameEntry, entry: PlaytimeEntry?): String {
    val minutes = entry?.totalMinutes ?: 0
    return if (minutes <= 0) "${game.system.label} · not started"
    else "${game.system.label} · ${formatPlaytime(minutes)} played"
}

/** Cover thumb for the part-3 widgets: real art, else a letter tile. */
@Composable
private fun WidgetGameThumb(game: GameEntry, artPath: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = rememberArtworkBitmap(context, artPath, maxDim = 256)
    val gradients = listOf(
        listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
        listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
        listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
        listOf(Color(0xFF10B981), Color(0xFF065F46)),
        listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
    )
    val gradient = gradients[(game.title.hashCode() and 0x7fffffff) % gradients.size]
    Box(
        modifier
            .clip(RoundedCornerShape(7.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(gradient))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                game.title.take(1).uppercase(),
                style = sans(15f, 800, Color.White),
                maxLines = 1
            )
        }
    }
}

// RA badge art for the next-unlock thumb, keyed by badge URL.
// Same media path the Achievements tab loads (its loader is
// private to that file; the URL rule is shared via
// RetroAchievements.badgeUrl).
private val widgetRaBadgeCache = object : android.util.LruCache<String, ImageBitmap>(128) {}

@Composable
private fun rememberWidgetRaBadge(badgeName: String?, unlocked: Boolean): ImageBitmap? {
    val url = com.overclocked.launcher.data.RetroAchievements.badgeUrl(badgeName, unlocked)
        ?: return null
    var bitmap by remember(url) { mutableStateOf(widgetRaBadgeCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        null
                    } else {
                        connection.inputStream.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            widgetRaBadgeCache.put(url, loaded)
            bitmap = loaded
        }
    }
    return bitmap
}

/**
 * Home refresh (Dec 19, 2026): the Next unlock widget's
 * milestones source — the widget target value that switches
 * the card from RetroAchievements to Rift milestones (the Y
 * Source row writes it through retargetHomeWidget, the same
 * per-widget option storage the Clock's "12h" and Thermals'
 * "F" use). Empty (the default) is achievements, so existing
 * placements are unchanged. The constant lives in the data
 * layer (WidgetSources.kt, phase 6) beside the other
 * dual-source encodings the repository dedups by.
 */

/** Coral for the milestone flags (the Rift brand coral). */
private val MilestoneCoral = Color(0xFFE05A4E)

/**
 * How many next-unlock rows a tile of [heightDp] honestly
 * fits (Chris, Dec 19, 2026: the screenshot-sized tile
 * must show two, not one with dead space under it). Rows
 * run a standard pitch while only one or two fit, then
 * compact so larger tiles reach five without clipping.
 * Pure so the density rule is testable off-device.
 */
internal fun nextUnlockRowCount(heightDp: Float): Int {
    // Card padding (28) + header (~22) + header gap (10).
    // Standard rows measure ~58dp, compact rows ~46dp,
    // with 6dp between rows; the footer only renders when
    // the rows leave it room (see the card).
    val avail = heightDp - 60f
    if (avail <= 0f) return 1
    fun fits(count: Int): Boolean {
        val rowH = if (count <= 2) 58f else 46f
        return count * rowH + (count - 1) * 6f <= avail
    }
    return (5 downTo 1).firstOrNull { fits(it) } ?: 1
}

/** Height the [count] next-unlock rows occupy, gaps included. */
internal fun nextUnlockRowsHeight(count: Int): Float {
    val rowH = if (count <= 2) 58f else 46f
    return count * rowH + (count - 1).coerceAtLeast(0) * 6f
}

/**
 * 0.5.6: the closest RetroAchievements unlock across the matched
 * sets (see RetroAchievements.closestUnlock for the heuristic),
 * with the account's total points and rank from
 * API_GetUserSummary. Progress comes through the same
 * resolveGame path and caches the Achievements tab uses, so the
 * widget adds no extra fetch cadence. Tap opens the widget
 * detail. Footer parts (last unlock, streak, rank) appear only
 * when real data backs them.
 *
 * Mockup conformance (Dec 19, 2026): the row count comes
 * from the tile's real height ([nextUnlockRowCount] —
 * the screenshot footprint fits two, up to five, never
 * fewer than one), rows run closest-first with the
 * nearest highlighted, and the identity is source-true:
 * RetroAchievements reads gold end to end ("Next unlocks ·
 * Achievements", gold medallions, bars and points, real
 * badge art in the medallion), Milestones reads the user
 * accent. The source comes from the widget target (the X
 * panel writes it; both sources can be placed at once).
 * The card repaints on fresh unlocks through
 * RetroAchievements.progressVersion, and each row opens
 * its own game's Achievements tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RaNextUnlockWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    editing: Boolean,
    onOpenAchievements: (String?) -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val milestonesSource = widget.target == NEXT_UNLOCK_MILESTONES_TARGET
    val unlockCount = nextUnlockRowCount(size.heightDp)
    val compactRows = unlockCount >= 3 || size.heightDp < 140f
    // The footer earns its line only when the rows leave
    // it room — at the screenshot footprint two rows fill
    // the tile and the footer yields (mockup Medium).
    val showFooter = size.heightDp - 60f - nextUnlockRowsHeight(unlockCount) >= 24f
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    val progressVersion by com.overclocked.launcher.data.RetroAchievements.progressVersion.collectAsState()
    var matched by remember(username) {
        mutableStateOf<List<Pair<GameEntry, com.overclocked.launcher.data.RetroAchievements.RaGameProgress>>?>(null)
    }
    var summary by remember(username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.RaUserSummary?>(null)
    }
    LaunchedEffect(username, games, milestonesSource, progressVersion) {
        if (milestonesSource || username == null) {
            matched = null
            summary = null
            return@LaunchedEffect
        }
        summary = com.overclocked.launcher.data.RetroAchievements.userSummary(context)
        matched = com.overclocked.launcher.data.RetroAchievements.matchedProgress(context, games)
    }
    val ranked = matched?.let { pairs ->
        com.overclocked.launcher.data.RetroAchievements.closestUnlocks(pairs, { id ->
            playtime["game:$id"]?.lastPlayedEpochMs ?: 0L
        }, limit = unlockCount)
    }.orEmpty()
    val nextMilestones = remember(milestoneStates, unlockCount) {
        com.overclocked.launcher.data.Milestones.nextMilestones(milestoneStates, unlockCount)
    }
    val identity = if (milestonesSource) accent else RaGold
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val rowCount = if (milestonesSource) {
        if (milestoneStates.isNotEmpty()) nextMilestones.size else 0
    } else if (username != null && !matched.isNullOrEmpty()) {
        ranked.size
    } else {
        0
    }
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(!isGlassTheme() && rowCount > 1)
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() || rowCount == 0,
        onClick = { if (!editing) onOpenAchievements(ranked.firstOrNull()?.game?.id) },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitListFace("Next unlock", "RetroAchievements", ranked.take(3).map { Triple(it.achievement.title, it.game.title, "${it.achievement.points} pts") }, size.spanCols(), size.gridRows())
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (milestonesSource) {
                        "NEXT UNLOCKS · MILESTONES"
                    } else {
                        "NEXT UNLOCKS · ACHIEVEMENTS"
                    },
                    style = mono(10.5f, 800, identity, 0.18f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (size.heightDp >= 120f) {
                    Text(
                        "Closest first",
                        style = sans(11f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (milestonesSource) {
                when {
                    milestoneStates.isEmpty() -> Text(
                        "Milestones start with your first session.",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 2
                    )
                    nextMilestones.isEmpty() -> Text(
                        "Every milestone earned. Rift legend.",
                        style = sans(13f, 700, OverclockedColors.TextPrimary),
                        maxLines = 2
                    )
                    else -> {
                        nextMilestones.forEachIndexed { index, state ->
                            if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                            MilestoneUnlockRow(
                                state = state,
                                first = index == 0,
                                compact = compactRows,
                                editing = editing,
                                onTap = { if (!editing) onOpenAchievements(null) },
                                onLongPress = onLongPress,
                                onFocused = onFocused
                            )
                        }
                        if (showFooter) {
                            Spacer(modifier = Modifier.weight(1f))
                            val earned = milestoneStates.count { it.unlocked }
                            Text(
                                "$earned of ${milestoneStates.size} milestones earned · " +
                                    "%,d pts".format(
                                        java.util.Locale.US,
                                        com.overclocked.launcher.data.Milestones.totalPoints(milestoneStates)
                                    ),
                                style = sans(11f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                when {
                    username == null -> Text(
                        "Sign in to RetroAchievements in Settings",
                        style = sans(13f, 700, OverclockedColors.TextPrimary),
                        maxLines = 2
                    )
                    matched == null -> Text(
                        "Checking your sets…",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                    matched.isNullOrEmpty() -> Text(
                        "No matched achievement sets yet — games with RetroAchievements sets show up here.",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 2
                    )
                    ranked.isEmpty() -> Text(
                        "Every matched set is complete. Nice work.",
                        style = sans(13f, 700, OverclockedColors.TextPrimary),
                        maxLines = 2
                    )
                    else -> {
                        ranked.forEachIndexed { index, unlock ->
                            if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                            RaUnlockRow(
                                unlock = unlock,
                                first = index == 0,
                                compact = compactRows,
                                editing = editing,
                                onTap = {
                                    if (!editing) onOpenAchievements(unlock.game.id)
                                },
                                onLongPress = onLongPress,
                                onFocused = onFocused
                            )
                        }
                        if (showFooter) {
                        Spacer(modifier = Modifier.weight(1f))
                        val allProgress = matched.orEmpty().map { it.second }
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
                            if (isEmpty()) add("${allProgress.size} matched sets")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                footerParts.joinToString(" · "),
                                style = sans(11f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            summary?.totalPoints?.let { points ->
                                Text(
                                    "%,d pts".format(java.util.Locale.US, points),
                                    style = mono(11f, 700, RaGold),
                                    maxLines = 1
                                )
                            }
                            summary?.rank?.let { rank ->
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Rank #%,d".format(java.util.Locale.US, rank),
                                    style = mono(11f, 600, OverclockedColors.TextMuted),
                                    maxLines = 1
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One ranked RA unlock row (mockup .urow): gold medallion
 * with the real badge art (the RA monogram until it
 * loads), title with gold points, game + requirement
 * sub-line, gold progress bar, and the set percentage.
 * The nearest row ([first]) carries the highlighted gold
 * frame. [compact] tightens the row so three-to-five-row
 * tiles fill without clipping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RaUnlockRow(
    unlock: com.overclocked.launcher.data.RetroAchievements.RaNextUnlock,
    first: Boolean,
    compact: Boolean,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val achievement = unlock.achievement
    val progress = unlock.progress
    val badge = rememberWidgetRaBadge(achievement.badgeName, achievement.unlocked)
    val fraction = if (progress.achievements.isNotEmpty()) {
        progress.unlockedCount.toFloat() / progress.achievements.size.toFloat()
    } else {
        0f
    }
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = !editing }
            .then(
                if (first && primaryFocusRequester != null) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                if (first) primaryFocusReporter(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline(14.dp)
            .clip(shape)
            .background(
                if (first) RaGold.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.045f),
                shape
            )
            .border(
                1.dp,
                if (first) RaGold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                shape
            )
            .foundationCombinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 40.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color(0xFFFFE9A8), RaGold, RaGoldDeep)
                    )
                )
                .border(
                    1.dp, Color.White.copy(alpha = 0.3f),
                    androidx.compose.foundation.shape.CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (badge != null) {
                Image(
                    bitmap = badge,
                    contentDescription = achievement.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    "RA",
                    style = mono(if (compact) 9f else 12f, 800, RaGoldInk),
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    achievement.title,
                    style = sans(if (compact) 12.5f else 14.5f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    "${achievement.points} pts",
                    style = sans(11f, 800, RaGold),
                    maxLines = 1
                )
            }
            Text(
                buildString {
                    append(unlock.game.title)
                    val requirement = achievement.description.trim()
                    if (requirement.isNotEmpty()) {
                        append(" · ")
                        append(requirement)
                    } else {
                        append(" · ${progress.unlockedCount} of ${progress.achievements.size} in set")
                    }
                },
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            WidgetBar(fraction, RaGold, heightDp = 5f)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            "${(fraction * 100).roundToInt()}%",
            style = sans(12.5f, 800, OverclockedColors.TextPrimary),
            maxLines = 1
        )
    }
}

/**
 * One ranked milestone row: the accent twin of
 * [RaUnlockRow] — accent medallion with the flag, title
 * with accent points, live progress sub-line, accent bar
 * and percentage. The nearest row carries the highlighted
 * accent frame.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MilestoneUnlockRow(
    state: com.overclocked.launcher.data.Milestones.State,
    first: Boolean,
    compact: Boolean,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val accent = LocalAccentColor.current
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = !editing }
            .then(
                if (first && primaryFocusRequester != null) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                if (first) primaryFocusReporter(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline(14.dp)
            .clip(shape)
            .background(
                if (first) accent.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.045f),
                shape
            )
            .border(
                1.dp,
                if (first) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                shape
            )
            .foundationCombinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 40.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(
                            androidx.compose.ui.graphics.lerp(accent, Color.White, 0.35f),
                            accent,
                            androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.3f)
                        )
                    )
                )
                .border(
                    1.dp, Color.White.copy(alpha = 0.28f),
                    androidx.compose.foundation.shape.CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                com.overclocked.launcher.controlcenter.CcIcons.Flag,
                contentDescription = state.def.title,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 15.dp else 19.dp)
            )
        }
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.def.title,
                    style = sans(if (compact) 12.5f else 14.5f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    "${state.def.points} pts",
                    style = sans(11f, 800, accent),
                    maxLines = 1
                )
            }
            Text(
                buildString {
                    append(state.progressText)
                    state.bestGameTitle?.let { append(" · $it") }
                    if (state.remainingText.isNotEmpty()) {
                        append(" · ${state.remainingText}")
                    }
                },
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            WidgetBar(state.progressFraction, accent, heightDp = 5f)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            "${(state.progressFraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
            style = sans(12.5f, 800, OverclockedColors.TextPrimary),
            maxLines = 1
        )
    }
}

/**
 * 0.5.6: the user's backlog queue — up to [UP_NEXT_MAX_GAMES]
 * pinned games, stored as comma-separated ids in the widget
 * target. Rows launch through the same onLaunchGame path the
 * GAME and JUMP_BACK_IN tiles use; Y (via the focus report)
 * opens Edit queue. The queue slow-scrolls when it overflows
 * the tile and holds still while focused (Dec 19, 2026).
 * Sub-lines show real playtime and last played — Rift has no
 * beat-time data, so nothing here estimates hours left.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpNextWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    editing: Boolean,
    onTap: () -> Unit = {},
    onLaunchGame: (GameEntry) -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit,
    onFocusedGame: (GameEntry) -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val queue = parseUpNextTarget(widget.target).mapNotNull { id -> games.firstOrNull { it.id == id } }
    val large = size.heightDp >= 260f
    val rowH = if (large) 46f else 38f
    val pitch = rowH + 8f
    // Bug 9 audit (Dec 20, 2026): capacity already read
    // the real height, but a 92dp chrome estimate and a
    // 5-row cap understated tall tiles (the scroll gate
    // stayed off while rows clipped). Chrome is the real
    // 80dp (padding + header + footer) and the cap is 8.
    val capacity = (((size.heightDp - 80f) + 8f) / pitch).toInt().coerceIn(2, 8)
    val overflow = queue.size > capacity
    var cardFocused by remember { mutableStateOf(false) }
    var rowsFocused by remember { mutableStateOf(false) }
    val reduceEffects = LocalReduceEffects.current
    val moving = overflow && !cardFocused && !rowsFocused && !editing && !reduceEffects && upNextAutoScroll(widget.target)
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(!isGlassTheme() && queue.size > 1)
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() || queue.isEmpty(),
        onClick = onTap,
        onLongClick = onLongPress,
        onFocused = onFocused,
        onFocusState = { cardFocused = it }
    ) {
        if (isGlassTheme()) {
            KitListFace("Up next", "${queue.size} games", queue.take(4).map { Triple(it.title, "", "") }, size.spanCols(), size.gridRows())
            return@HomeWidgetCard
        }
        Column(Modifier.fillMaxSize().padding(14.dp).onFocusChanged { rowsFocused = it.hasFocus }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { WidgetTitle("Up next") }
                Text("${queue.size} pinned", style = sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (queue.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    Text(if (widget.target.isBlank()) "Pin up to $UP_NEXT_MAX_GAMES games — X to edit." else "Queued games left your library — X to edit.", style = sans(12.5f, 600, OverclockedColors.TextMuted), maxLines = 2)
                }
            } else {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(accent.copy(alpha = 0.75f)))
                    Spacer(Modifier.width(10.dp))
                    AutoScrollColumn(autoScroll = moving, stepDp = pitch.dp, modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        queue.forEachIndexed { index, game ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowH.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .focusProperties { canFocus = !editing }
                                    .then(
                                        if (index == 0 && primaryFocusRequester != null) {
                                            Modifier.focusRequester(primaryFocusRequester)
                                        } else Modifier
                                    )
                                    .onFocusChanged {
                                        if (index == 0) primaryFocusReporter(it.isFocused)
                                        if (it.isFocused) {
                                            onFocused()
                                            onFocusedGame(game)
                                        }
                                    }
                                    .focusOutline(12.dp)
                                    .combinedClickable(onClick = { if (!editing) onLaunchGame(game) }, onLongClick = onLongPress)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${index + 1}", style = sans(13f, 800, if (index == 0) accent else OverclockedColors.TextMuted), maxLines = 1, modifier = Modifier.width(20.dp))
                                WidgetGameThumb(game = game, artPath = gameArtwork[game.id], modifier = Modifier.width(if (large) 36.dp else 28.dp).height(rowH.dp))
                                Spacer(modifier = Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(game.title, style = sans(13.5f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(upNextSub(game, playtime["game:${game.id}"]), style = sans(11.5f, 600, OverclockedColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("▶", style = sans(12f, 800, accent), maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(if (moving) "Auto-scrolling · focus pauses" else if (overflow) "Paused" else "All shown", style = sans(10.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
            }
        }
    }
}

/**
 * 0.5.6: one weighted-random pick from the library (see
 * [pickForMeGame]). The pick persists in the widget target
 * ("gameId", or "gameId|unplayed" in unplayed-only mode, toggled
 * from the Y menu) so it survives recomposition and restarts;
 * Reroll redraws through the same retarget path the Today
 * widget's goal uses. The mockup's session-length filter needs
 * beat-time data Rift does not have, so it is not faked — the
 * unplayed-only toggle is the filter instead.
 */
/**
 * Bug 5 (Dec 20, 2026): pick a title size that never
 * breaks mid-word. Compose breaks a word that is wider
 * than its line ("Drago / n Age II" on the small Pick
 * tile), so the size steps down until the longest word
 * fits the available width on one line and the whole
 * title fits in [maxLines] — the same auto-fit the
 * no-art placeholder uses. Ellipsis stays as the
 * backstop for titles that cannot fit even at [minSp].
 */
private fun fittedTitleSp(
    title: String,
    availWidthPx: Int,
    measurer: androidx.compose.ui.text.TextMeasurer,
    maxSp: Float,
    minSp: Float,
    maxLines: Int = 2,
    styleFor: (Float) -> androidx.compose.ui.text.TextStyle = { sans(it, 800, Color.White) }
): Float {
    if (availWidthPx <= 0 || title.isBlank()) return maxSp
    val words = title.split(Regex("\\s+")).filter { it.isNotEmpty() }
    var size = maxSp
    while (size >= minSp) {
        val style = styleFor(size).copy(
            lineHeight = (size * 1.12f).sp,
            hyphens = androidx.compose.ui.text.style.Hyphens.None,
            lineBreak = androidx.compose.ui.text.style.LineBreak.Heading
        )
        val longestFits = words.all { word ->
            measurer.measure(word, style, maxLines = 1, softWrap = false).size.width <= availWidthPx
        }
        val laid = measurer.measure(
            title, style, maxLines = maxLines,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = availWidthPx)
        )
        if (longestFits && !laid.hasVisualOverflow) return size
        size -= 0.5f
    }
    return minSp
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickForMeWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
    // Scraped SteamGridDB icons, for the Small icon-tile face.
    gameIconArtwork: Map<String, String> = emptyMap(),
    editing: Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onRetarget: (String, String) -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val accent = LocalAccentColor.current
    val (targetId, unplayedOnly) = parsePickTarget(widget.target)
    var pickId by remember(widget.id) { mutableStateOf(targetId) }
    // Keep the stored pick honest: adopt the target's game when
    // it is still in the pool, otherwise draw (and persist) a
    // fresh one — first compose, a Y-menu mode toggle, or the
    // picked game leaving the library all land here.
    LaunchedEffect(widget.target, games, playtime) {
        val current = games.firstOrNull { it.id == targetId }
        val currentValid = current != null &&
            (!unplayedOnly ||
                (playtime["game:${current.id}"]?.totalMinutes ?: 0) <= 0)
        if (currentValid) {
            pickId = targetId
        } else {
            val drawn = pickForMeGame(
                games, playtime, unplayedOnly,
                excludeId = null, random = kotlin.random.Random.Default
            )
            pickId = drawn?.id
            if (drawn != null) {
                onRetarget(pickTarget(drawn.id, unplayedOnly, pickFace(widget.target)), widget.label)
            }
        }
    }
    val pick = games.firstOrNull { it.id == pickId }
    var rollTick by remember { mutableIntStateOf(0) }
    fun reroll() {
        rollTick++
        val drawn = pickForMeGame(
            games, playtime, unplayedOnly,
            excludeId = pickId, random = kotlin.random.Random.Default
        ) ?: return
        pickId = drawn.id
        onRetarget(pickTarget(drawn.id, unplayedOnly, pickFace(widget.target)), widget.label)
    }
    // Size faces by grid footprint (Chris, Dec 19, 2026):
    // Small (1 row) is the scraped game icon filling the
    // whole square tile with the label, title, and reroll
    // control overlaid (phase 4); Medium (2 rows) is the box
    // art face; Large (3+ rows) is hero art with the logo on
    // top. Every face keeps the dice badge, tap-to-launch, and
    // reroll (pills at Medium/Large, round button + Y at
    // Small); the Only-unplayed toggle stays in the Y band.
    val context = LocalContext.current
    val lookCfg = LocalGameLook.current
    val tileMaxDim = (size.heightDp * LocalDensity.current.density * 1.5f)
        .toInt().coerceIn(320, 640)
    val heroLoad = rememberArtworkLoad(
        context,
        pick?.let { gameHeroArtwork[it.id] ?: lookCfg.hero[it.id] },
        tileMaxDim
    )
    val logoLoad = rememberArtworkLoad(
        context, pick?.let { lookCfg.logo[it.id] }, minOf(tileMaxDim, 480)
    )
    val coverLoad = rememberArtworkLoad(
        context, pick?.let { gameArtwork[it.id] }, tileMaxDim
    )
    val iconLoad = rememberArtworkLoad(
        context, pick?.let { gameIconArtwork[it.id] }, 256
    )
    val heroBitmap = heroLoad.bitmap
    val coverBitmap = coverLoad.bitmap
    val logoBitmap = logoLoad.bitmap
    val iconBitmap = iconLoad.bitmap
    val pickReduceEffects = LocalReduceEffects.current
    val diceScale by animateFloatAsState(targetValue = if (pickReduceEffects) 1f else if (rollTick % 2 == 0) 1f else 1.18f, animationSpec = tween(durationMillis = 300), label = "pickDice")
    val cellRows = size.cellRows(LocalHomeCellDp.current)
    val tileW = size.spanCols() * LocalHomeCellDp.current
    val artFace = pickArtFace(tileW, size.heightDp)
    val small = artFace == PickArtFace.ICON
    val medium = artFace == PickArtFace.BOX
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(!isGlassTheme() && pick != null)
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() || pick == null,
        // Phase 4: Small is a full-bleed art face too, so
        // every face with a pick carries the art border.
        artVariant = pick != null,
        onClick = { if (!editing && pick != null) onLaunchGame(pick) },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme() && pick != null) {
            val artPath = when (artFace) {
                PickArtFace.ICON -> gameIconArtwork[pick.id] ?: lookCfg.logo[pick.id] ?: gameArtwork[pick.id] ?: gameHeroArtwork[pick.id]
                PickArtFace.BOX -> gameArtwork[pick.id] ?: gameHeroArtwork[pick.id] ?: gameIconArtwork[pick.id]
                PickArtFace.HERO -> gameHeroArtwork[pick.id] ?: lookCfg.hero[pick.id] ?: gameArtwork[pick.id] ?: gameIconArtwork[pick.id]
            }
            val art = rememberArtworkBitmap(
                androidx.compose.ui.platform.LocalContext.current,
                artPath,
                maxDim = 640,
            )
            val logo = if (artFace == PickArtFace.HERO) {
                rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, lookCfg.logo[pick.id], 480)
            } else null
            KitPickFace(
                size.spanCols(), size.gridRows(), pick.title,
                if (pick.id.startsWith("app:")) "Android game" else pick.system.label,
                art,
                logo = logo,
            )
            return@HomeWidgetCard
        }
        if (pick == null) {
            Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.Center
            ) {
                NewWidgetHeader(
                    com.overclocked.launcher.controlcenter.CcIcons.Dice, "PICK FOR ME",
                    compact = small
                ) {
                    if (unplayedOnly) {
                        Text(
                            "Unplayed only",
                            style = mono(10f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    when {
                        games.isEmpty() ->
                            "No games yet — link a ROM folder to get a pick."
                        unplayedOnly ->
                            "No unplayed games left — X to include played games."
                        else -> "Rolling…"
                    },
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
            }
        } else {
            // Letter-tile gradient fallback shared by all faces,
            // so the tile is never blank while art loads or is
            // missing.
            val gradients = listOf(
                listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
                listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
                listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
                listOf(Color(0xFF10B981), Color(0xFF065F46)),
                listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
            )
            val gradient = gradients[
                (pick.title.hashCode() and 0x7fffffff) % gradients.size
            ]
            when {
                small -> {
                    // Small (Chris, Dec 19, phase 4): the
                    // scraped game icon fills the whole
                    // square tile; the "Pick for me" label,
                    // the game title, and the reroll control
                    // overlay it on a scrim. Fallbacks keep
                    // the full-bleed shape: logo over the
                    // letter gradient, then cover, then the
                    // letter tile. Tap launches; the round
                    // reroll button (and Y) redraws.
                    Box(Modifier.fillMaxSize()) {
                        when {
                            iconBitmap != null -> Image(
                                bitmap = iconBitmap,
                                contentDescription = pick.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            logoBitmap != null -> {
                                Box(
                                    Modifier.fillMaxSize().background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                    )
                                )
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = pick.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(14.dp)
                                )
                            }
                            coverBitmap != null -> Image(
                                bitmap = coverBitmap,
                                contentDescription = pick.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    pick.title.take(1).uppercase(),
                                    style = sans(34f, 800, Color.White),
                                    maxLines = 1
                                )
                            }
                        }
                        // Legibility scrim: light at the top
                        // for the label, deep at the bottom
                        // for the title + reroll row.
                        Box(
                            Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.34f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                        )
                        // Primary launch target as a sibling before
                        // the Reroll pill so D-pad visits both and
                        // touching Reroll does not trigger launch.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .focusProperties { canFocus = !editing }
                                .then(
                                    if (primaryFocusRequester != null) {
                                        Modifier.focusRequester(primaryFocusRequester)
                                    } else Modifier
                                )
                                .onFocusChanged {
                                    primaryFocusReporter(it.isFocused)
                                    if (it.isFocused) onFocused()
                                }
                                .focusOutline(16.dp)
                                .combinedClickable(
                                    onClick = { if (!editing) onLaunchGame(pick) },
                                    onLongClick = onLongPress
                                )
                        )
                        // "Pick for me" label chip, top-start.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .graphicsLayer { scaleX = diceScale; scaleY = diceScale }
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text("🎲 Pick for me" + if (unplayedOnly) " · Unplayed only" else "", style = sans(11f, 800, Color.White), maxLines = 1)
                        }
                        // Title + reroll control over the
                        // bottom scrim. Bug 5: the title
                        // size fits the column it actually
                        // gets (tile width minus the reroll
                        // control), stepping down instead of
                        // breaking mid-word.
                        BoxWithConstraints(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                        ) {
                        val pickMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
                        val pickDensity = LocalDensity.current
                        val titleAvailPx = with(pickDensity) {
                            (maxWidth - 20.dp - 8.dp - 96.dp).roundToPx()
                        }.coerceAtLeast(1)
                        val titleSp = remember(pick.title, titleAvailPx) {
                            fittedTitleSp(pick.title, titleAvailPx, pickMeasurer, maxSp = 13f, minSp = 9.5f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    pick.title,
                                    style = sans(titleSp, 800, Color.White).copy(
                                        lineHeight = (titleSp * 1.12f).sp,
                                        hyphens = androidx.compose.ui.text.style.Hyphens.None,
                                        lineBreak = androidx.compose.ui.text.style.LineBreak.Heading
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (size.heightDp >= 120f) {
                                    Text(
                                        upNextSub(pick, playtime["game:${pick.id}"]) +
                                            if (unplayedOnly) " · unplayed only" else "",
                                        style = sans(10f, 600, Color.White.copy(alpha = 0.78f)),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            // Reroll control: a round button
                            // that redraws without launching.
                            Box(
                                modifier = Modifier
                                    .focusProperties { canFocus = !editing }
                                    .onFocusChanged { if (it.isFocused) onFocused() }
                                    .focusOutline(999.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                                    .foundationCombinedClickable(onClick = { if (!editing) reroll() }, onLongClick = onLongPress)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("↻ Reroll", style = sans(11f, 800, Color.White), maxLines = 1)
                            }
                        }
                        }
                    }
                }
                medium -> {
                    // Medium: the box art face — cover fills the
                    // tile (hero stands in when there is no
                    // cover), title + sub + pills over the
                    // bottom scrim.
                    Box(modifier = Modifier.fillMaxSize()) {
                        val boxBitmap = coverBitmap ?: heroBitmap
                        if (boxBitmap != null) {
                            Image(
                                bitmap = boxBitmap,
                                contentDescription = pick.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                )
                            )
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            // Bug 5: same no-mid-word-break
                            // fit as Small, at Medium's
                            // larger type range.
                            val mediumMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
                            val mediumDensity = LocalDensity.current
                            val mediumCellDp = LocalHomeCellDp.current
                            val mediumAvailPx = with(mediumDensity) {
                                ((size.spanCols() * mediumCellDp) - 24f).dp.roundToPx()
                            }.coerceAtLeast(1)
                            val mediumTitleSp = remember(pick.title, mediumAvailPx) {
                                fittedTitleSp(
                                    pick.title, mediumAvailPx, mediumMeasurer, maxSp = 17f, minSp = 12f,
                                    styleFor = { com.overclocked.launcher.controlcenter.riftTitle(it, 800, Color.White) }
                                )
                            }
                            Text(
                                pick.title,
                                style = com.overclocked.launcher.controlcenter.riftTitle(
                                    mediumTitleSp, 800, Color.White
                                ).copy(
                                    lineHeight = (mediumTitleSp * 1.12f).sp,
                                    hyphens = androidx.compose.ui.text.style.Hyphens.None,
                                    lineBreak = androidx.compose.ui.text.style.LineBreak.Heading
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                upNextSub(pick, playtime["game:${pick.id}"]),
                                style = sans(11f, 600, Color.White.copy(alpha = 0.75f)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            PickForMePills(
                                accent = accent,
                                editing = editing,
                                primaryFocusRequester = primaryFocusRequester,
                                primaryFocusReporter = primaryFocusReporter,
                                onPlay = { onLaunchGame(pick) },
                                onReroll = { reroll() },
                                onLongPress = onLongPress,
                                onFocused = onFocused,
                            )
                        }
                        Box(Modifier.align(Alignment.TopStart).padding(10.dp).graphicsLayer { scaleX = diceScale; scaleY = diceScale }.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                            Text("🎲 Pick for me" + if (unplayedOnly) " · Unplayed only" else "", style = sans(11f, 800, Color.White), maxLines = 1)
                        }
                    }
                }
                else -> {
                    // Large: hero art with the logo on top (the
                    // Round 2 face). Cover stands in when there
                    // is no hero; the title stands in when there
                    // is no logo. Bug 2 (Dec 20, 2026): the
                    // hero fills the whole tile footprint,
                    // crop-to-fill — the old 16:9 box pinned
                    // to the top letterboxed square-grid
                    // tiles over the dark backdrop.
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF100F14))) {
                        val bgBitmap = heroBitmap ?: coverBitmap
                        if (bgBitmap != null) {
                            Image(bitmap = bgBitmap, contentDescription = pick.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(gradient)
                                )
                            )
                        }
                        // Legibility scrim for the logo / title / pills.
                        Box(
                            Modifier.fillMaxSize().background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.18f),
                                        Color.Black.copy(alpha = 0.42f)
                                    )
                                )
                            )
                        )
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = pick.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        start = 18.dp, end = 18.dp, top = 14.dp,
                                        bottom = 52.dp
                                    )
                            )
                        } else {
                            Text(
                                pick.title,
                                style = com.overclocked.launcher.controlcenter.riftTitle(
                                    19f, 800, Color.White
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(
                                        start = 16.dp, end = 16.dp,
                                        bottom = 36.dp
                                    )
                            )
                        }
                        Box(Modifier.align(Alignment.TopStart).padding(10.dp).graphicsLayer { scaleX = diceScale; scaleY = diceScale }.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                            Text("🎲 Pick for me" + if (unplayedOnly) " · Unplayed only" else "", style = sans(11f, 800, Color.White), maxLines = 1)
                        }
                        PickForMePills(
                            accent = accent,
                            editing = editing,
                            primaryFocusRequester = primaryFocusRequester,
                            primaryFocusReporter = primaryFocusReporter,
                            onPlay = { onLaunchGame(pick) },
                            onReroll = { reroll() },
                            onLongPress = onLongPress,
                            onFocused = onFocused,
                            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Dice badge marking the random pick (all Pick for me faces). */
@Composable
private fun PickForMeDiceBadge(accent: Color, modifier: Modifier = Modifier, size: Dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(accent),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            com.overclocked.launcher.controlcenter.CcIcons.Dice,
            contentDescription = null,
            tint = accent.readableOn(),
            modifier = Modifier.size(size * 0.57f)
        )
    }
}

/** "Unplayed only" marker for the art faces. */
@Composable
private fun PickForMeUnplayedPill(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.5f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            "Unplayed only",
            style = mono(9.5f, 600, Color.White),
            maxLines = 1
        )
    }
}

/** Play / Reroll pills for the Medium and Large faces. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickForMePills(
    accent: Color,
    editing: Boolean,
    primaryFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    primaryFocusReporter: (Boolean) -> Unit = {},
    onPlay: () -> Unit,
    onReroll: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .focusProperties { canFocus = !editing }
                .then(
                    if (primaryFocusRequester != null) {
                        Modifier.focusRequester(primaryFocusRequester)
                    } else Modifier
                )
                .onFocusChanged {
                    primaryFocusReporter(it.isFocused)
                    if (it.isFocused) onFocused()
                }
                .focusOutline(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accent)
                .foundationCombinedClickable(
                    onClick = { if (!editing) onPlay() },
                    onLongClick = onLongPress
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "▶ Play this",
                style = sans(12f, 800, accent.readableOn()),
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .focusProperties { canFocus = !editing }
                .onFocusChanged { if (it.isFocused) onFocused() }
                .focusOutline(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                .foundationCombinedClickable(
                    onClick = { if (!editing) onReroll() },
                    onLongClick = onLongPress
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "↻ Reroll",
                style = sans(12f, 800, Color.White),
                maxLines = 1
            )
        }
    }
}

/**
 * 0.5.6: this week's free-to-keep picks — Overclocked Weekly's
 * FreeGG section, parsed from the newsletter and cached for 12
 * hours (see FreeThisWeek). A row tap opens its FreeGG claim
 * page; the header and footer open the newsletter issue. A
 * stale cache keeps showing with its Updated date; no cache and
 * no network is the tap-to-retry state. Parse failures land in
 * the same honest states — this card never invents a pick.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreeThisWeekWidgetCard(
    size: TileSize,
    editing: Boolean,
    onTap: (() -> Unit)? = null,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val context = LocalContext.current
    var state by remember {
        mutableStateOf<com.overclocked.launcher.data.FreeThisWeek.FreeWeekState?>(null)
    }
    var reloadTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(reloadTick) {
        state = com.overclocked.launcher.data.FreeThisWeek.load(
            context, forceRefresh = reloadTick > 0
        )
    }
    fun openUrl(url: String) {
        if (editing || url.isBlank()) return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "Couldn't open that link", Toast.LENGTH_SHORT).show()
        }
    }
    val current = state
    val picks = current?.picks.orEmpty()
    // Big PR: at 4x2 and down the FREE badge, cover art and
    // price line drop so full game names show (the widget's
    // whole point is they're free); the ends date stays. The
    // storefront chip stays at every size — which store a
    // pick is free on is the first thing worth seeing.
    val namesOnly = size.heightDp < 170f || size.spanCols() <= 6
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val hasPicks = picks.isNotEmpty()
    androidx.compose.runtime.SideEffect {
        innerControlsReporter(!isGlassTheme() && hasPicks)
    }
    HomeWidgetCard(
        heightDp = size.heightDp,
        editing = editing,
        containerFocusable = isGlassTheme() || !hasPicks,
        onClick = {
            if (!editing) {
                if (onTap != null) onTap()
                else if (current?.failed == true) reloadTick++
                else if (current != null) openUrl(current.issueUrl)
            }
        },
        onLongClick = onLongPress,
        onFocused = onFocused,
    ) {
        if (isGlassTheme()) {
            KitListFace("Free this week", "Free to keep", picks.take(3).map { Triple(it.title, it.store, "") }, size.spanCols(), size.gridRows())
            return@HomeWidgetCard
        }
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (hasPicks) {
                            Modifier
                                .focusProperties { canFocus = !editing }
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .focusOutline(12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .foundationCombinedClickable(
                                    onClick = { if (current != null) openUrl(current.issueUrl) },
                                    onLongClick = onLongPress
                                )
                        } else Modifier.clip(RoundedCornerShape(12.dp))
                    )
            ) {
                // Round 2: the kicker and the ends date shared
                // one row and meshed at narrow widths. Wide
                // tiles keep the single row; narrow tiles stack
                // the ends date under the kicker; at 1x1 the
                // kicker drops entirely (the names say what
                // this is) and the ends date stands alone.
                val endsLabel = com.overclocked.launcher.data.FreeThisWeek.endsLabel(picks)
                when {
                    size.heightDp < 105f -> Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            com.overclocked.launcher.controlcenter.CcIcons.Gift,
                            contentDescription = null,
                            tint = WidgetGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        if (endsLabel != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                endsLabel,
                                style = mono(10.5f, 700, WidgetYellow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    size.spanCols() <= 4 -> Column {
                        Text(
                            "FREE THIS WEEK",
                            style = mono(10.5f, 800, WidgetGreen, 0.18f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (endsLabel != null) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                endsLabel,
                                style = mono(10.5f, 700, WidgetYellow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> NewWidgetHeader(
                        com.overclocked.launcher.controlcenter.CcIcons.Gift, "Free this week",
                        compact = false, color = WidgetGreen
                    ) {
                        if (endsLabel != null) {
                            Text(
                                endsLabel,
                                style = mono(10.5f, 700, WidgetYellow),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                current == null -> Text(
                    "Loading this week's picks…",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
                current.failed -> Text(
                    "Couldn't load this week's picks — tap to retry",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
                picks.isEmpty() -> Text(
                    "No free picks in this week's issue.",
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
                else -> {
                    // Bug 9 audit (Dec 20, 2026): the pick
                    // count was fixed at 2/3 by size class;
                    // it now derives from the real height
                    // (~48dp rows under the header), so a
                    // tall tile shows every pick it fits.
                    val maxPicks = (((size.heightDp - 58f) + 4f) / 48f).toInt().coerceIn(1, 5)
                    picks.take(maxPicks).forEachIndexed { index, pick ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusProperties { canFocus = !editing }
                                .then(
                                    if (index == 0 && primaryFocusRequester != null) {
                                        Modifier.focusRequester(primaryFocusRequester)
                                    } else Modifier
                                )
                                .onFocusChanged {
                                    if (index == 0) primaryFocusReporter(it.isFocused)
                                    if (it.isFocused) onFocused()
                                }
                                .focusOutline(12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .foundationCombinedClickable(
                                    onClick = { openUrl(pick.claimUrl) },
                                    onLongClick = onLongPress
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val gradients = listOf(
                                listOf(Color(0xFF7C3AED), Color(0xFFDB2777)),
                                listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
                                listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)),
                                listOf(Color(0xFF10B981), Color(0xFF065F46)),
                                listOf(Color(0xFFFF8585), Color(0xFF6D28D9))
                            )
                            val gradient = gradients[
                                (pick.title.hashCode() and 0x7fffffff) % gradients.size
                            ]
                            if (!namesOnly) Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush
                                            .linearGradient(gradient)
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    pick.title.take(1).uppercase(),
                                    style = sans(15f, 800, Color.White),
                                    maxLines = 1
                                )
                            }
                            if (!namesOnly) Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pick.title,
                                    style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                // The storefront rides in its chip
                                // now, so the subtitle carries only
                                // price and deadline — and hides
                                // entirely when neither is stated
                                // (the old line fell back to naming
                                // FreeGG, which is the picks source,
                                // not a store).
                                val subtitle = buildList {
                                    pick.price?.let { add("normally $" + it) }
                                    com.overclocked.launcher.data.FreeThisWeek
                                        .untilShortLabel(pick)
                                        ?.let { add(it) }
                                }.joinToString(" · ")
                                if (!namesOnly && subtitle.isNotEmpty()) Text(
                                    subtitle,
                                    style = sans(11f, 600, OverclockedColors.TextMuted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // At 2 columns wide the chip would crush
                            // the title to nothing, so it waits for
                            // 4 columns; every wider size shows it.
                            val storefront = com.overclocked.launcher.data
                                .FreeThisWeek.storefrontLabel(pick)
                            if (storefront != null && size.spanCols() >= 4) {
                                Spacer(modifier = Modifier.width(8.dp))
                                HomePlainChip(storefront.uppercase())
                            }
                            if (!namesOnly) Spacer(modifier = Modifier.width(8.dp))
                            if (!namesOnly) Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(WidgetGreen)
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    "FREE",
                                    style = mono(9.5f, 800, Color(0xFF0A1F12), 0.08f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (hasPicks) {
                            Modifier
                                .focusProperties { canFocus = !editing }
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .focusOutline(12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .foundationCombinedClickable(
                                    onClick = { if (current != null) openUrl(current.issueUrl) },
                                    onLongClick = onLongPress
                                )
                        } else Modifier.clip(RoundedCornerShape(12.dp))
                    )
            ) {
                Text(
                    buildString {
                        append("Picks from FreeGG (freegg.gg) · Overclocked Weekly")
                        if (current?.stale == true) {
                            val updated = com.overclocked.launcher.data.FreeThisWeek
                                .updatedLabel(current.fetchedAtMs)
                            if (updated.isNotEmpty()) {
                                append(" · ")
                                append(updated)
                            }
                        }
                    },
                    style = sans(10.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ThemeBatteryMeter(level: Int, modifier: Modifier = Modifier) {
    val pack = LocalRiftTheme.current
    val base = themeBaseId(pack)
    if (base == "glass" || base == "aero") return
    val accent = LocalAccentColor.current
    Canvas(modifier) {
        when (base) {
            "bit" -> {
                val hearts = 5
                val filled = ((level / 100f) * hearts).toInt().coerceIn(0, hearts)
                val w = size.width / hearts
                for (i in 0 until hearts) {
                    drawRect(
                        if (i < filled) Color(0xFFFF4D4D) else Color(0xFF3A4278),
                        topLeft = androidx.compose.ui.geometry.Offset(i * w + 4f, 2f),
                        size = androidx.compose.ui.geometry.Size(w - 8f, size.height - 4f),
                    )
                }
            }
            "cyber" -> {
                val cells = 8
                val filled = ((level / 100f) * cells).toInt().coerceIn(0, cells)
                val w = size.width / cells
                for (i in 0 until cells) {
                    drawRect(
                        if (i < filled) Color(0xFFFFE14A) else Color(0xFF1E1A3C),
                        topLeft = androidx.compose.ui.geometry.Offset(i * w + 2f, 1f),
                        size = androidx.compose.ui.geometry.Size(w - 4f, size.height - 2f),
                    )
                }
            }
            "field" -> {
                drawArc(
                    Color.White.copy(alpha = 0.12f),
                    180f, 180f, false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6.dp.toPx()),
                )
                drawArc(
                    Color(0xFFFF5A1F),
                    180f, 180f * (level / 100f), false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6.dp.toPx()),
                )
            }
            "zine" -> {
                drawRect(Color(0xFF141311), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                drawRect(
                    Color(0xFFE05C5C),
                    topLeft = androidx.compose.ui.geometry.Offset(3f, 3f),
                    size = androidx.compose.ui.geometry.Size((size.width - 6f) * (level / 100f), size.height - 6f),
                )
            }
            else -> {
                drawRect(accent.copy(alpha = 0.25f))
                drawRect(accent, size = androidx.compose.ui.geometry.Size(size.width * (level / 100f), size.height))
            }
        }
    }
}
