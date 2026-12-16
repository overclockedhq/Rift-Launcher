package com.overclocked.launcher.ui.components

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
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
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.HOME_GRID_ROW_DP
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RecentCaptures
import com.overclocked.launcher.data.ShowroomDevice
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.tileCardColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
@Composable
fun HomeWidgetsSection(
    widgets: List<HomeWidget>,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    jumpBackInGame: GameEntry? = null,
    onLaunchApp: (String) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    editing: Boolean = false,
    pickedUpId: String? = null,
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
    // v0.1.12: the device shown by a DEVICE_VISUAL widget (picked
    // in Settings — its name never appears on the home screen).
    device: ShowroomDevice = ShowroomDevice.ODIN_3,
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
    // Scroll right renders one continuous canvas wider than one
    // page: the grid keeps the same cell width and just has more
    // columns. 6 (one page) everywhere else.
    gridColumns: Int = HOME_GRID_COLUMNS,
    maxGridRow: Int = Int.MAX_VALUE,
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
                    kotlinx.coroutines.delay(90)
                }
                if (focusedFrameId.value != target.id) {
                    RiftEditFocus.log("nav FAILED -> ${target.id} focused=${focusedFrameId.value}")
                } else {
                    RiftEditFocus.log("nav ok -> ${target.id}")
                }
            }
        } else if (dir == androidx.compose.ui.focus.FocusDirection.Up) {
            RiftEditFocus.log("nav ${from.id} Up -> chrome (no widget above)")
            runCatching { chromeFocusRequester?.requestFocus() }
        } else {
            RiftEditFocus.log("nav ${from.id} $dirName -> none (edge; staying)")
        }
        // No neighbor in other directions: stay put. The dock and
        // chrome are never focus-search targets in edit mode.
    }
    if (ordered.isEmpty() && !editing) return@CompositionLocalProvider
    BoxWithConstraints(modifier = modifier) {
        val availableWidth = maxWidth
        val density = LocalDensity.current
        val cellWidthPx = with(density) {
            (availableWidth / gridColumns).toPx()
        }.coerceAtLeast(1f)
        val rowHeightPx = with(density) { HOME_GRID_ROW_DP.dp.toPx() }.coerceAtLeast(1f)
        val sectionHeightDp = if (ordered.isEmpty()) {
            // Editing with no widgets yet: keep a drop area visible.
            120.dp
        } else {
            val bottomPx = ordered.maxOf { widget ->
                val cell = placed[widget.id] ?: (0 to 0)
                cell.second * rowHeightPx +
                    with(density) { widget.size.heightDp.dp.toPx() }
            }
            with(density) { bottomPx.toDp() }
        }
        // Absolute grid layout (v0.1.10, item 4): every widget sits
        // at its own grid cell — side by side, with gaps, anywhere —
        // instead of in a packed vertical list. (v0.1.9, item 4: no
        // "My home" header any more — the homepage is directly
        // editable, long-press a tile to move / resize / remove it.)
        Box(modifier = Modifier.fillMaxWidth().height(sectionHeightDp)) {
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
                val frame = @Composable { content: @Composable (TileSize) -> Unit ->
                    EditableWidgetFrame(
                        widget = widget,
                        editing = editing,
                        externalFocusRequester = frameRequesters.getOrPut(widget.id) { androidx.compose.ui.focus.FocusRequester() },
                        onNavigate = { dir -> navigateFrom(widget, dir) },
                        onFrameFocused = { frameRequesters[widget.id]?.let(onFrameFocused) },
                        onFrameFocusChanged = { focused ->
                            if (focused) {
                                focusedFrameId.value = widget.id
                            } else if (focusedFrameId.value == widget.id) {
                                focusedFrameId.value = null
                            }
                        },
                        autoFocusOnEdit = widget.id == ordered.firstOrNull()?.id,
                        pickedUp = pickedUpId == widget.id,
                        availableWidth = availableWidth,
                        minSize = minSize,
                        maxSize = TileSize(1f, 320f),
                        onPickUp = { onPickUp(widget) },
                        onDrop = onDrop,
                        onRemove = { onRemoveWidget(widget) },
                        onMoveTo = { col, row -> onMoveWidget(widget, col, row) },
                        onResize = { size -> onResizeWidget(widget, size) },
                        originXPx = cell.first * cellWidthPx,
                        originYPx = cell.second * rowHeightPx,
                        gridColumns = gridColumns,
                        maxGridRow = maxGridRow,
                        cellWidthPx = cellWidthPx,
                        rowHeightPx = rowHeightPx,
                        onEscapeAbove = { onWidgetEscapeAbove(widget) },
                        escapeAboveLocalYPx = statEscapeAboveLocalYPx,
                        dragScrollCompPx = dragScrollCompPx,
                        onDragFingerY = onDragFingerY,
                        content = content
                    )
                }
                when (widget.type) {
                    HomeWidgetType.CLOCK -> frame { size ->
                        ClockWidgetCard(
                            size,
                            twelveHour = widget.target == "12h",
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
                        PhotoWidgetCard(size, widget, onLongPress = { onPickUp(widget) })
                    }
                    HomeWidgetType.PLAYTIME -> frame { size ->
                        PlaytimeWidgetCard(
                            size, widget, games, apps, playtime,
                            onLongPress = { onPickUp(widget) }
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
                                val lookArt = rememberLookArt(context, look, gameArtwork[game.id], lookCfg.hero[game.id], lookCfg.logo[game.id], maxDim = tileMaxDim)
                                val art = lookArt.art
                                val logoArt = lookArt.logo
                                // Rift Resume: cracked edge + chip when
                                // this game is the running session.
                                val resumeUi = LocalResumeUi.current
                                val resumeKey = if (game.id.startsWith("app:")) game.id else "game:${game.id}"
                                val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                                var resumeFocused by remember { mutableStateOf(false) }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(size.heightDp.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .registerResumeTile(resumeKey)
                                        // v0.4.0 (31): X is the widget style button; on a game it opens the look menu.
                                        .onPreviewKeyEvent { e ->
                                            if (e.key != androidx.compose.ui.input.key.Key.ButtonX || editing) return@onPreviewKeyEvent false
                                            if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) lookCfg.onStyle(game)
                                            true
                                        }
                                        .combinedClickable(
                                            onClick = { if (!editing) onLaunchGame(game) },
                                            onLongClick = { onPickUp(widget) }
                                        )
                                        // v0.2.3, bug 48: report focus for the Y menu.
                                        .onFocusChanged {
                                            resumeFocused = it.isFocused
                                            if (it.isFocused) onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game.id))
                                        }
                                        .focusOutline(),
                                    colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        // v0.2.3, bug 45: art-only tile — the
                                        // "<system> · Tap to play" kicker, the
                                        // title and the 0.45 scrim are gone.
                                        if (art != null) {
                                            ArtworkImage(
                                                bitmap = art,
                                                fit = if (look == com.overclocked.launcher.data.GameHomeLook.COVER) gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT else ArtworkFit.DEFAULT,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (logoArt != null) {
                                            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = if (art != null) 0.35f else 0f)))
                                            androidx.compose.foundation.Image(
                                                bitmap = logoArt,
                                                contentDescription = game.title,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(14.dp)
                                            )
                                        } else if (art == null && !lookArt.hold) {
                                            // No art scraped yet: keep a plain
                                            // title so the tile isn't blank.
                                            Text(
                                                game.title,
                                                style = OverclockedTypography.titleMedium,
                                                color = OverclockedColors.TextPrimary,
                                                modifier = Modifier.align(Alignment.Center).padding(16.dp)
                                            )
                                        }
                                        if (resumeIndicator && resumeUi != null) {
                                            RunningIndicator(
                                                modifier = Modifier.fillMaxSize(),
                                                sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                            )
                                            if (resumeFocused) ResumeChip(Modifier.fillMaxSize())
                                        }
                                    }
                                }
                            }
                        } else {
                            frame { size ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(size.heightDp.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = { onPickUp(widget) }
                                        )
                                        .focusOutline(),
                                    colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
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
                            val art = game?.let {
                                // v0.2.3, bug 41: the hero slot first,
                                // icon as fallback.
                                rememberArtworkBitmap(context, gameHeroArtwork[it.id] ?: gameArtwork[it.id], maxDim = 640)
                            }
                            // Rift Resume: running state for the hero game.
                            val resumeUi = LocalResumeUi.current
                            val resumeKey = game?.let { if (it.id.startsWith("app:")) it.id else "game:${it.id}" }
                            val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                            var resumeFocused by remember { mutableStateOf(false) }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(size.heightDp.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (resumeKey != null) Modifier.registerResumeTile(resumeKey) else Modifier)
                                    .combinedClickable(
                                        onClick = { if (!editing && game != null) onLaunchGame(game) },
                                        onLongClick = { onPickUp(widget) }
                                    )
                                    // v0.2.3, bug 48: report focus for the Y menu.
                                    .onFocusChanged {
                                        resumeFocused = it.isFocused
                                        if (it.isFocused) onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game?.id))
                                    }
                                    .focusOutline(),
                                colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
                            ) {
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
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 76.dp, bottom = 14.dp, top = 14.dp),
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        if (game != null) {
                                            val played = playtime["game:${game.id}"]?.totalMinutes ?: 0
                                            WidgetTitle("Now playing · ${game.system.label}")
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(game.title, style = com.overclocked.launcher.controlcenter.riftTitle(26f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            Text(
                                                buildString {
                                                    append(game.system.label); append(" · via "); append(game.system.defaultEmulator)
                                                    if (played > 0) { append(" · "); append(formatPlaytime(played)); append(" played") }
                                                },
                                                style = com.overclocked.launcher.controlcenter.sans(11.5f, 700, OverclockedColors.TextMuted),
                                                maxLines = 1
                                            )
                                        } else {
                                            Text(
                                                widget.label.ifBlank { "Hero" },
                                                style = OverclockedTypography.titleMedium,
                                                color = OverclockedColors.TextPrimary
                                            )
                                            Text(
                                                "No game chosen yet. Pick one while editing.",
                                                style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                                color = OverclockedColors.TextMuted
                                            )
                                        }
                                    }
                                    if (game != null) {
                                        val accent = LocalAccentColor.current
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(14.dp)
                                                .size(46.dp)
                                                .glow(accent.copy(alpha = 0.55f), 14.dp)
                                                .background(accent, androidx.compose.foundation.shape.CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            androidx.compose.material3.Icon(com.overclocked.launcher.controlcenter.CcIcons.Play, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    if (editing) {
                                        // v0.3.0: a pill up top so it never covers the title.
                                        PillButton(
                                            "Change game",
                                            onClick = { onRetargetHero(widget) },
                                            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                                            labelColor = LocalAccentColor.current
                                        )
                                    }
                                    if (resumeIndicator && resumeUi != null) {
                                        RunningIndicator(
                                            modifier = Modifier.fillMaxSize(),
                                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                        )
                                        if (resumeFocused) ResumeChip(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                    HomeWidgetType.APP -> {
                        frame { size ->
                            val icon = apps.firstOrNull { it.packageName == widget.target }?.icon
                            PinnedAppTile(
                                widget = widget, icon = icon, heightDp = size.heightDp, editing = editing,
                                onLaunchApp = onLaunchApp, onPickUp = { onPickUp(widget) },
                                onFocusedItem = onFocusedItem,
                            )
                        }
                    }
                    HomeWidgetType.DRIVE_MODES -> {
                        if (driveModeUi != null) frame { size ->
                            DriveModeCardBody(
                                driveModeUi, driveModeCompact,
                                TileSize(1f, size.heightDp),
                                onLongPress = { onPickUp(widget) }
                            )
                        }
                    }
                    HomeWidgetType.FAVORITES -> {
                        val favGameIds = LocalFavoriteGameIds.current
                        val favAppPkgs = LocalFavoriteAppPackages.current
                        val favGames = games.filter { it.id in favGameIds }
                        val favApps = apps.filter { it.packageName in favAppPkgs }
                        frame { size ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(size.heightDp.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = tileCardColor()),
                                border = com.overclocked.launcher.ui.theme.TileBorder
                            ) {
                                Column(Modifier.fillMaxSize().padding(10.dp)) {
                                    WidgetTitle("Favorites")
                                    Spacer(Modifier.height(6.dp))
                                    if (favGames.isEmpty() && favApps.isEmpty()) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                "Press Y on any game or app to favorite it",
                                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                                color = OverclockedColors.TextMuted
                                            )
                                        }
                                    } else {
                                        androidx.compose.foundation.lazy.LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(favGames.size, key = { "fav-game-${favGames[it].id}" }) { idx ->
                                                val g = favGames[idx]
                                                // Rift Resume: cracked edge on the running favorite.
                                                val resumeUi = LocalResumeUi.current
                                                val resumeKey = if (g.id.startsWith("app:")) g.id else "game:${g.id}"
                                                val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                                                Card(
                                                    modifier = Modifier
                                                        .width(84.dp)
                                                        .height(64.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .registerResumeTile(resumeKey)
                                                        .combinedClickable(
                                                            onClick = { if (!editing) onLaunchGame(g) },
                                                            onLongClick = { onPickUp(widget) }
                                                        ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated)
                                                ) {
                                                    Box(Modifier.fillMaxSize()) {
                                                        Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                                                            Text(
                                                                g.title,
                                                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                                                color = OverclockedColors.TextPrimary,
                                                                maxLines = 2,
                                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        if (resumeIndicator && resumeUi != null) {
                                                            RunningIndicator(
                                                                modifier = Modifier.fillMaxSize(),
                                                                sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            items(favApps.size, key = { "fav-app-${favApps[it].packageName}" }) { idx ->
                                                val a = favApps[idx]
                                                val resumeUi = LocalResumeUi.current
                                                val resumeIndicator = resumeUi?.indicatorVisible(null, a.packageName) == true
                                                Card(
                                                    modifier = Modifier
                                                        .width(84.dp)
                                                        .height(64.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .registerResumeTile("app:${a.packageName}")
                                                        .combinedClickable(
                                                            onClick = { if (!editing) onLaunchApp(a.packageName) },
                                                            onLongClick = { onPickUp(widget) }
                                                        ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated)
                                                ) {
                                                    Box(Modifier.fillMaxSize()) {
                                                        Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                                                            Text(
                                                                a.label,
                                                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                                                color = OverclockedColors.TextPrimary,
                                                                maxLines = 2,
                                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        if (resumeIndicator && resumeUi != null) {
                                                            RunningIndicator(
                                                                modifier = Modifier.fillMaxSize(),
                                                                sealStartMs = resumeUi.sealStartFor(null, a.packageName),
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
                                onOpenPanel = { if (!editing) onOpenQuickSettings() },
                                onLongPress = { onPickUp(widget) }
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
                                batterySamples = batterySamples,
                                editing = editing,
                                onTap = { if (!editing) onTapStat(widget.target) },
                                onLongPress = { onPickUp(widget) }
                            )
                        }
                    }
                    // The old Showroom device visual as a widget
                    // (v0.1.12): the handheld silhouette for the
                    // device picked in Settings. Tap does nothing —
                    // long-press picks it up to move / resize it.
                    HomeWidgetType.DEVICE_VISUAL -> frame { size ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(size.heightDp.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { onPickUp(widget) }
                                )
                                .focusOutline()
                        ) {
                            DeviceVisual(device = device, modifier = Modifier.fillMaxSize())
                        }
                    }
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
                            // Rift Resume: this card is the primary
                            // resume surface — cracked edge + chip
                            // when its game is still running.
                            val resumeUi = LocalResumeUi.current
                            val resumeKey = game?.let { if (it.id.startsWith("app:")) it.id else "game:${it.id}" }
                            val resumeRunning = resumeUi?.isRunning(resumeKey) == true
                            val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
                            var resumeFocused by remember { mutableStateOf(false) }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(size.heightDp.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (resumeKey != null) Modifier.registerResumeTile(resumeKey) else Modifier)
                                    .combinedClickable(
                                        onClick = { if (!editing && game != null) onLaunchGame(game) },
                                        onLongClick = { onPickUp(widget) }
                                    )
                                    // v0.2.3, bug 48: report focus for the Y menu.
                                    .onFocusChanged {
                                        resumeFocused = it.isFocused
                                        if (it.isFocused) onFocusedItem(FocusedHomeItem(widgetId = widget.id, gameId = game?.id))
                                    }
                                    .focusOutline(),
                                colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
                            ) {
                                // v0.3.2: the card shows the hero (SteamGridDB hero slot) of the
                                // last game played, like the Now Playing hero. Fallback order:
                                // hero, then grid/cover art, then an accent-washed placeholder.
                                val jbArt = game?.let { rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, gameHeroArtwork[it.id] ?: gameArtwork[it.id], maxDim = 640) }
                                val jbAccent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
                                Box(Modifier.fillMaxSize()) {
                                    if (jbArt != null) {
                                        ArtworkImage(bitmap = jbArt, fit = gameArtworkFit[game!!.id] ?: ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Box(
                                            Modifier.fillMaxSize().background(
                                                androidx.compose.ui.graphics.Brush.linearGradient(
                                                    listOf(jbAccent.copy(alpha = 0.28f), Color(0xFF1A1920))
                                                )
                                            )
                                        )
                                    }
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                0f to Color(0x66121116), 0.45f to Color(0x1A121116), 1f to Color(0xE6121116)
                                            )
                                        )
                                    )
                                    // Rift Resume: the banner wears the
                                    // lighter BANNER crack variant, drawn
                                    // UNDER the title text so the game
                                    // name stays legible.
                                    if (resumeIndicator && resumeUi != null) {
                                        RunningIndicator(
                                            modifier = Modifier.fillMaxSize(),
                                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                                            variant = IndicatorVariant.BANNER,
                                        )
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.weight(1f)) { WidgetTitle("Jump back in") }
                                        if (game != null) Text("Resume", style = com.overclocked.launcher.controlcenter.sans(10.5f, 800, Color(0xFFE8E6EE)))
                                    }
                                    Column(
                                        Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        if (game != null) {
                                            Text(game.title, style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            Text(
                                                when {
                                                    game.id.startsWith("app:") -> "Android game"
                                                    game.system == com.overclocked.launcher.data.GameSystem.PC -> "Steam / PC"
                                                    else -> "${game.system.label} · ${game.system.defaultEmulator}"
                                                },
                                                style = com.overclocked.launcher.controlcenter.sans(11f, 700, Color(0xFFC9C7D2)),
                                                maxLines = 1
                                            )
                                        } else {
                                            Text(
                                                "No games yet. Link a ROM folder.",
                                                style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                                color = OverclockedColors.TextMuted
                                            )
                                        }
                                    }
                                    if (resumeRunning && resumeFocused) {
                                        ResumeChip(Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                    // 0.5.5 home pages: one game's achievement progress as
                    // an ordinary removable widget (Achievements template).
                    HomeWidgetType.ACHIEVEMENT_GAME -> {
                        val game = games.firstOrNull { it.id == widget.target }
                        frame { size ->
                            AchievementGameWidgetCard(
                                size = size, widget = widget, game = game,
                                onTap = { if (!editing && game != null) onLaunchGame(game) },
                                onLongPress = { onPickUp(widget) }
                            )
                        }
                    }
                    // 0.5.5: points across matched sets, same template.
                    HomeWidgetType.ACHIEVEMENT_POINTS -> frame { size ->
                        AchievementPointsWidgetCard(
                            size = size, games = games,
                            onLongPress = { onPickUp(widget) }
                        )
                    }
                    // 0.5.6: storage space per volume; tap opens the
                    // storage detail sheet like the storage stat tile.
                    HomeWidgetType.STORAGE -> frame { size ->
                        StorageWidgetCard(
                            size = size, games = games,
                            onTap = { if (!editing) onTapStat("storage") },
                            onLongPress = { onPickUp(widget) }
                        )
                    }
                    // 0.5.6: Rift + emulator update status; tap
                    // checks or opens the update prompt.
                    HomeWidgetType.UPDATES -> frame { size ->
                        UpdatesWidgetCard(
                            size = size, updateState = updateState, editing = editing,
                            onTap = onTapUpdates,
                            onLongPress = { onPickUp(widget) }
                        )
                    }
                    // 0.5.6: charge level + time-left forecast; tap
                    // opens the battery detail sheet.
                    HomeWidgetType.BATTERY_FORECAST -> frame { size ->
                        BatteryForecastWidgetCard(
                            size = size, batterySamples = batterySamples,
                            onTap = { if (!editing) onTapStat("battery") },
                            onLongPress = { onPickUp(widget) }
                        )
                    }
                    // 0.5.6: today's playtime vs a daily goal; the
                    // card reports focus so Y can cycle the goal.
                    HomeWidgetType.TODAY_SESSION -> frame { size ->
                        TodaySessionWidgetCard(
                            size = size, widget = widget, playtime = playtime,
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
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
                            onTap = { if (!editing) onOpenQuickSettings() },
                            onLongPress = { onPickUp(widget) }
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
                            onOpenPanel = { if (!editing) onOpenQuickSettings() },
                            onLongPress = { onPickUp(widget) }
                        )
                    }
                    // 0.5.6: latest screenshots and clips; the card
                    // reports focus so Y can share / set wallpaper.
                    HomeWidgetType.RECENT_CAPTURES -> frame { size ->
                        RecentCapturesWidgetCard(
                            size = size, editing = editing,
                            onLongPress = { onPickUp(widget) },
                            onRequestPermission = onRequestMediaPermission,
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: closest RA unlock across matched sets;
                    // tap opens the Achievements tab on that game.
                    HomeWidgetType.RA_NEXT_UNLOCK -> frame { size ->
                        RaNextUnlockWidgetCard(
                            size = size, games = games, playtime = playtime,
                            editing = editing,
                            onOpenAchievements = onOpenAchievements,
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: the pinned backlog queue (max 3, in the
                    // widget target); rows launch like GAME tiles.
                    HomeWidgetType.UP_NEXT -> frame { size ->
                        UpNextWidgetCard(
                            size = size, widget = widget, games = games,
                            playtime = playtime, gameArtwork = gameArtwork,
                            editing = editing,
                            onLaunchGame = onLaunchGame,
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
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
                            editing = editing,
                            onLaunchGame = onLaunchGame,
                            onRetarget = { target, label ->
                                onRetargetWidget(widget, target, label)
                            },
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
                            }
                        )
                    }
                    // 0.5.6: Overclocked Weekly's FreeGG picks;
                    // rows open their claim pages in the browser.
                    HomeWidgetType.FREE_THIS_WEEK -> frame { size ->
                        FreeThisWeekWidgetCard(
                            size = size, editing = editing,
                            onLongPress = { onPickUp(widget) },
                            onFocused = {
                                onFocusedItem(FocusedHomeItem(widgetId = widget.id))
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
val LocalGameLook = androidx.compose.runtime.staticCompositionLocalOf { GameLookConfig() }

@Composable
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
    originXPx: Float = 0f,
    originYPx: Float = 0f,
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
    externalFocusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onNavigate: (androidx.compose.ui.focus.FocusDirection) -> Unit = {},
    onFrameFocused: () -> Unit = {},
    onFrameFocusChanged: (Boolean) -> Unit = {},
    content: @Composable (TileSize) -> Unit
) {
    val density = LocalDensity.current
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var dragSize by remember { mutableStateOf<TileSize?>(null) }
    val size = dragSize ?: widget.size
    // Big PR: controller move-in-place. While picked up, D-pad /
    // stick directions step a provisional cell; the tile rides to
    // it visually (same translation the touch drag uses) but
    // nothing is stored until A places it. B cancels back to the
    // original cell. A never opens another screen.
    var provCol by remember { mutableIntStateOf(widget.gridCol) }
    var provRow by remember { mutableIntStateOf(widget.gridRow) }
    val ownFrameFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val frameFocus = externalFocusRequester ?: ownFrameFocus
    // Focus model (Dec 12 night rework): outside edit mode focus
    // lives on the widget card (outline + X options there). In
    // edit mode the frame is the focus target and draws the ring;
    // see the LaunchedEffect below.
    val contentFocus = remember { androidx.compose.ui.focus.FocusRequester() }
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
    suspend fun claimFrameFocus() {
        repeat(10) { attempt ->
            if (frameFocused) {
                if (attempt > 0) RiftEditFocus.log("claim ${widget.id} ok after $attempt tries")
                return
            }
            val ok = runCatching { frameFocus.requestFocus() }.getOrNull()
            RiftEditFocus.log("claim ${widget.id} try $attempt req=$ok focused=$frameFocused hasFocus=$frameHasFocus")
            kotlinx.coroutines.delay(100)
        }
        RiftEditFocus.log("claim ${widget.id} FAILED focused=$frameFocused hasFocus=$frameHasFocus")
    }
    LaunchedEffect(editing, pickedUp) {
        if (pickedUp) {
            wasPickedUp = true
            provCol = widget.gridCol
            provRow = widget.gridRow
            claimFrameFocus()
        } else if (editing && wasPickedUp) {
            // Placed / cancelled: the frame keeps focus.
            wasPickedUp = false
            claimFrameFocus()
        } else if (editing && autoFocusOnEdit) {
            // Edit mode just started: first frame takes focus.
            kotlinx.coroutines.delay(60)
            claimFrameFocus()
        } else if (!editing && frameFocused) {
            // Edit mode ended with the frame focused: hand focus
            // back to the card so normal navigation resumes.
            kotlinx.coroutines.delay(60)
            runCatching { contentFocus.requestFocus() }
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
    LaunchedEffect(editing, frameHasFocus, frameFocused) {
        if (editing && frameHasFocus && !frameFocused) {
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
    fun applyProvisional() {
        dragOffsetX = (provCol - widget.gridCol) * cellWidthPx
        dragOffsetY = (provRow - widget.gridRow) * rowHeightPx
        val tileHeightPx = with(density) { size.heightDp.dp.toPx() }
        onDragFingerY(originYPx + dragOffsetY + dragScrollCompPx + tileHeightPx / 2f)
    }
    // Width from whole cells: identical on a 6-column page
    // (span * avail/6 == fraction * avail) and correct on the
    // wider continuous canvas, where a fraction of the canvas
    // would inflate every tile.
    val width = with(density) { (size.spanCols() * cellWidthPx).toDp() }
    Box(
        modifier = Modifier
            // Absolute grid position (v0.1.10, item 4): the tile
            // sits at its grid cell, never packed into a list.
            .offset { IntOffset(originXPx.roundToInt(), originYPx.roundToInt()) }
            .width(width)
            .graphicsLayer {
                translationX = dragOffsetX
                // v0.1.12: auto-scroll compensation — the tile stays
                // under the finger while the content scrolls beneath it.
                translationY = dragOffsetY + dragScrollCompPx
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
            .onFocusChanged {
                frameFocused = it.isFocused
                frameHasFocus = it.hasFocus
                onFrameFocusChanged(it.isFocused)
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
            .onPreviewKeyEvent { e ->
                if (!editing || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val key = e.key
                if (!pickedUp) {
                    when (key) {
                        // A grabs the focused widget in place.
                        androidx.compose.ui.input.key.Key.ButtonA,
                        androidx.compose.ui.input.key.Key.Enter,
                        androidx.compose.ui.input.key.Key.DirectionCenter -> { onPickUp(); true }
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
                        androidx.compose.ui.input.key.Key.DirectionLeft -> {
                            provCol = (provCol - 1).coerceAtLeast(0); applyProvisional(); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionRight -> {
                            provCol = (provCol + 1).coerceAtMost((gridColumns - size.spanCols()).coerceAtLeast(0))
                            applyProvisional(); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionUp -> {
                            provRow = (provRow - 1).coerceAtLeast(0); applyProvisional(); true
                        }
                        androidx.compose.ui.input.key.Key.DirectionDown -> {
                            provRow = (provRow + 1).coerceAtMost((maxGridRow - size.gridRows()).coerceAtLeast(0))
                            applyProvisional(); true
                        }
                        androidx.compose.ui.input.key.Key.ButtonA,
                        androidx.compose.ui.input.key.Key.Enter,
                        androidx.compose.ui.input.key.Key.DirectionCenter -> {
                            // Place: same snap/swap as a touch drop.
                            val seamOverflow = (provCol % HOME_GRID_COLUMNS) + size.spanCols() - HOME_GRID_COLUMNS
                            val targetCol = if (seamOverflow > 0) provCol - seamOverflow else provCol
                            dragOffsetX = 0f; dragOffsetY = 0f
                            if (targetCol != widget.gridCol || provRow != widget.gridRow) {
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
            // v0.1.11: the unified long-press drag (TileDrag) is
            // ALWAYS installed — not gated on `editing && pickedUp`.
            // The v0.1.10 gate + the inner combinedClickable
            // consuming the down meant a body drag could never
            // start (see StatTile).
            .homeTileDrag(
                tileKey = widget.id,
                pickedUp = pickedUp,
                onPickUp = onPickUp,
                onDrag = { dragAmount ->
                    dragOffsetX += dragAmount.x
                    dragOffsetY += dragAmount.y
                    // v0.1.12: drag auto-scroll — report the tile's
                    // center Y below the section's top, live, with
                    // the scroll compensation included so the
                    // reported position tracks the finger.
                    val tileHeightPx = with(density) { size.heightDp.dp.toPx() }
                    onDragFingerY(originYPx + dragOffsetY + dragScrollCompPx + tileHeightPx / 2f)
                },
                onDragEnd = {
                    // Escape above the section (v0.1.7, item 7): a
                    // STAT widget dragged clear up ONTO the stats
                    // strip converts back to the strip.
                    // v0.2.2, item 26: the pinned row is gone, so
                    // APP widgets have nowhere to convert back to —
                    // they stay in the flow like every other type —
                    // and the escape no longer fires 24dp above the
                    // section (that yanked a STAT out of the flow
                    // whenever a drag to row 0 overshot a little,
                    // which is what made the top of the flow feel
                    // locked). It fires only when the tile's top
                    // edge rises above the strip's bottom edge
                    // ([escapeAboveLocalYPx], the strip's bottom in
                    // section-local coordinates), so a STAT can sit
                    // at row 0 freely and only a deliberate drag
                    // onto the strip returns it. Every other type
                    // falls through to the snap below, where
                    // targetRow is clamped to 0, so dragging one to
                    // the very top lands it in the topmost grid cell
                    // instead of snapping back.
                    // v0.1.12: the effective drag includes the
                    // auto-scroll compensation.
                    val effDragY = dragOffsetY + dragScrollCompPx
                    val escaped = widget.type == HomeWidgetType.STAT &&
                        escapeAboveLocalYPx != null &&
                        originYPx + effDragY < escapeAboveLocalYPx
                    // Snap on drop (v0.1.10, item 4): the tile
                    // follows the finger freely in 2D with NO live
                    // reflow — the other tiles never shift while
                    // dragging — and lands in the nearest grid cell.
                    // An empty cell just stays empty; an occupied
                    // cell swaps with its tile. Clamped so the whole
                    // tile stays on the standard grid (v0.2.0).
                    // v0.2.2, item 26: targetRow clamps to 0, so a
                    // tile dragged above the section lands in the
                    // topmost grid cell (row 0, directly under the
                    // stats strip) instead of being discarded by an
                    // escape — there is no pinned row to escape to
                    // any more, and a STAT only escapes when dragged
                    // onto the strip itself (see above).
                    val rawTargetCol = ((originXPx + dragOffsetX) / cellWidthPx)
                        .roundToInt()
                        .coerceIn(0, gridColumns - size.spanCols())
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
                    else if (targetCol != widget.gridCol || targetRow != widget.gridRow) {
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
                .padding(4.dp)
                .heightIn(max = (size.heightDp - 8f).coerceAtLeast(8f).dp)
                .focusRequester(contentFocus)
                // In edit mode the frame is the sole focus target:
                // the card and everything inside it (inner buttons,
                // game rows) cannot take focus, so D-pad nav can
                // never strand focus on a card the frame's
                // reporting does not own. Outside edit mode the
                // card focuses exactly as before (including the
                // hand-back when edit mode ends).
                .focusProperties { canFocus = !editing }
        ) {
            content(size)
        }
        if (editing) {
            RemoveBadge(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
                    .focusProperties { canFocus = false }
            )
            ResizeHandle(
                size = size,
                minSize = minSize,
                maxSize = maxSize,
                // Resize fractions are measured against one
                // page width (6 cells), even on the continuous
                // canvas, so a drag maps to the same boxes.
                availableWidth = with(density) { (cellWidthPx * HOME_GRID_COLUMNS).toDp() },
                onResizeLive = { dragSize = it },
                onResizeEnd = {
                    dragSize = null
                    onResize(it)
                },
                modifier = Modifier.align(Alignment.BottomEnd)
                    .focusProperties { canFocus = false }
            )
        }
    }
}

/**
 * A stat tile living in the widgets flow (v0.1.7, item 7): a stat
 * dragged out of the strip becomes a STAT widget. Same card, same
 * values, same tap behavior as in the strip — tap opens its detail
 * sheet. The battery subtext (hours left / charging) mirrors the
 * strip tile exactly.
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
    batterySamples: List<BatterySample>,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    // v0.3.3: the Games widget shows your library as box art / hero / collage.
    val gamesStyle = LocalGamesWidgetStyle.current
    if (statKey == "games" && games.isNotEmpty() &&
        gamesStyle != com.overclocked.launcher.data.GamesWidgetStyle.OFF
    ) {
        GamesLibraryWidgetCard(
            style = gamesStyle, games = games, gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork, gameArtworkFit = gameArtworkFit,
            size = size, editing = editing, onTap = onTap, onLongPress = onLongPress
        )
        return
    }
    val context = LocalContext.current
    val batteryLevel = if (statKey == "battery") batteryPercent(context) else -1
    val batteryCharging = statKey == "battery" && isBatteryCharging(context)
    val batteryHoursLeft =
        if (statKey == "battery" && !batteryCharging && batteryLevel >= 0) {
            estimateBatteryHoursLeft(batterySamples, batteryLevel)
        } else null
    val subtext = if (statKey == "battery") {
        when {
            batteryCharging -> "Charging"
            batteryHoursLeft != null -> "≈ %.1f h left".format(batteryHoursLeft)
            else -> null
        }
    } else if (statKey == "games" && gamesCount == 0) "link a ROM folder" else null
    StatCard(
        kicker = when (statKey) {
            "battery" -> "Battery"
            "storage" -> "Storage"
            else -> "Games"
        },
        value = when (statKey) {
            "battery" -> "${batteryPercent(context)}%"
            "storage" -> storageSummary()
            else -> "$gamesCount in library"
        },
        subtext = subtext,
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = { if (!editing) onTap() },
                onLongClick = onLongPress
            )
            .focusOutline()
    )
}

/** Live-ticking clock widget — same 1-second tick as the Essential clock. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClockWidgetCard(
    size: TileSize,
    twelveHour: Boolean = false,
    editing: Boolean = false,
    onToggleHourFormat: () -> Unit = {},
    onLongPress: () -> Unit = {},
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            // Build 37: the card shows HH:mm and the date, so wake once a minute (was every second).
            delay(millisToNextMinute(System.currentTimeMillis()))
            now = LocalDateTime.now()
        }
    }
    // X toggles 12h/24h (big PR); the choice rides the widget target.
    val timeText = now.format(DateTimeFormatter.ofPattern(if (twelveHour) "h:mm a" else "HH:mm"))
    val dateText = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
    // The time grows with the tile — about a third of the tile height.
    // (TextUnit is not Comparable, so the float is clamped first.)
    val timeSize = (size.heightDp * 0.34f).coerceIn(22f, 64f).sp
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .widgetXOption(editing, onToggleHourFormat)
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        // v0.3.0: kicker, big time, muted date, stacked like the redesign.
        // Big PR 1x1: time only — no title, no date line.
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = if (size.heightDp < 105f) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (size.heightDp >= 120f) WidgetTitle("Clock")
            Text(timeText, style = com.overclocked.launcher.controlcenter.sans(timeSize.value, 800, OverclockedColors.TextPrimary), maxLines = 1)
            if (size.heightDp >= 105f) {
                Text(dateText, style = com.overclocked.launcher.controlcenter.sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1)
            }
        }
    }
}

/** Photo widget — an image picked from storage (SAF, persisted permission). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoWidgetCard(size: TileSize, widget: HomeWidget, onLongPress: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap = rememberPhotoBitmap(context, widget.target)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = widget.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Photo unavailable. Pick it again from the add-widgets picker.",
                    style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = OverclockedColors.TextMuted,
                    modifier = Modifier.padding(16.dp)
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
    onLongPress: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val rows = when {
        size.heightDp < 100f -> 2
        size.heightDp < 150f -> 3
        size.heightDp < 200f -> 4
        else -> 5
    }
    val top = playtime.entries
        .filter { it.value.totalMinutes > 0 }
        .sortedByDescending { it.value.totalMinutes }
        .take(rows)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            WidgetTitle("Playtime")
            Spacer(modifier = Modifier.height(4.dp))
            if (top.isEmpty()) {
                Text(
                    "No playtime yet. Launch a game or app and it shows up here.",
                    style = OverclockedTypography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = OverclockedColors.TextMuted
                )
            } else {
                top.forEach { (key, entry) ->
                    val label = when {
                        key.startsWith("game:") ->
                            games.firstOrNull { "game:${it.id}" == key }?.title
                                ?: key.removePrefix("game:")
                        key.startsWith("app:") ->
                            apps.firstOrNull { "app:${it.packageName}" == key }?.label
                                ?: key.removePrefix("app:")
                        else -> key
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            style = OverclockedTypography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                            color = OverclockedColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatPlaytime(entry.totalMinutes),
                            style = OverclockedTypography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                            color = accent
                        )
                    }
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .registerResumeTile("app:$pkg")
            .testTag("pinned-app-$pkg")
            // Build 36: X is the style button on a pinned app too: it opens the look menu.
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.ButtonX || editing) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) lookCfg.onStyleApp(widget.label, pkg)
                true
            }
            .combinedClickable(
                onClick = { if (!editing) onLaunchApp(pkg) },
                onLongClick = onPickUp
            )
            // v0.2.3, bug 48: report focus for the Y menu.
            .onFocusChanged {
                resumeFocused = it.isFocused
                if (it.isFocused) onFocusedItem(FocusedHomeItem(widgetId = widget.id, appPackage = pkg))
            }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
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
                    if (resumeIndicator && resumeUi != null) {
                        RunningIndicator(
                            modifier = Modifier
                                .size((heightDp * 0.42f).coerceIn(28f, 64f).dp)
                                .clip(RoundedCornerShape((heightDp * 0.42f).coerceIn(28f, 64f).dp * 0.25f)),
                            sealStartMs = resumeUi.sealStartFor(null, pkg),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(widget.label, style = com.overclocked.launcher.controlcenter.sans(11.5f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (resumeIndicator && resumeUi != null && (art != null || logoArt != null)) {
            RunningIndicator(
                modifier = Modifier.fillMaxSize(),
                sealStartMs = resumeUi.sealStartFor(null, pkg),
            )
        }
        if (resumeRunning && resumeFocused) ResumeChip(Modifier.fillMaxSize(), compact = true)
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

/** 0.5.5: achievement progress for one game, as a home widget. */
@Composable
private fun AchievementGameWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    game: GameEntry?,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var result by remember(widget.target, username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.ResolveResult?>(null)
    }
    LaunchedEffect(widget.target, username) {
        result = if (game == null || username == null) null
        else com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
    }
    val progress = (result as? com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok)?.progress
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
            Text("ACHIEVEMENTS", style = OverclockedTypography.labelSmall, color = LocalAccentColor.current)
            Spacer(Modifier.height(4.dp))
            Text(
                game?.title ?: widget.label,
                style = OverclockedTypography.titleMedium,
                color = OverclockedColors.TextPrimary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                when {
                    username == null -> "Sign in to RetroAchievements in Settings"
                    game == null -> "No longer in the game library"
                    progress != null -> "${progress.unlockedCount} / ${progress.achievements.size} · ${progress.earnedPoints} / ${progress.totalPoints} pts"
                    result == null -> "Checking…"
                    else -> "No achievement set for this ROM"
                },
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted,
                maxLines = 2
            )
            if (progress != null && progress.achievements.size > 0) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(OverclockedColors.CardElevated)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress.unlockedCount.toFloat() / progress.achievements.size.toFloat())
                            .height(6.dp)
                            .background(LocalAccentColor.current)
                    )
                }
            }
        }
    }
}

/** 0.5.5: earned/total points across matched achievement sets. */
@Composable
private fun AchievementPointsWidgetCard(
    size: TileSize,
    games: List<GameEntry>,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var earned by remember(username) { mutableStateOf<Int?>(null) }
    var total by remember(username) { mutableStateOf<Int?>(null) }
    var weekPoints by remember(username) { mutableStateOf(0) }
    LaunchedEffect(username, games) {
        if (username == null) return@LaunchedEffect
        var e = 0
        var t = 0
        var week = 0
        val weekAgo = java.time.LocalDate.now().minusDays(7)
        games.filter {
            com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null
        }.forEach { game ->
            val r = com.overclocked.launcher.data.RetroAchievements.resolveGame(context, game)
            if (r is com.overclocked.launcher.data.RetroAchievements.ResolveResult.Ok) {
                e += r.progress.earnedPoints
                t += r.progress.totalPoints
                week += r.progress.achievements.filter { ach ->
                    ach.unlocked && ach.earnedDate?.take(10)?.let { raw ->
                        runCatching { java.time.LocalDate.parse(raw) }.getOrNull()
                            ?.let { !it.isBefore(weekAgo) } ?: false
                    } ?: false
                }.sumOf { it.points }
            }
        }
        earned = e
        total = t
        weekPoints = week
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
            Text("ACHIEVEMENT POINTS", style = OverclockedTypography.labelSmall, color = LocalAccentColor.current)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    username == null -> "Sign in to RetroAchievements"
                    earned == null -> "Checking…"
                    else -> "+%,d pts this week".format(java.util.Locale.US, weekPoints)
                },
                style = OverclockedTypography.titleMedium,
                color = OverclockedColors.TextPrimary
            )
            Text(
                if (earned != null) "%,d / %,d pts across your matched sets".format(java.util.Locale.US, earned, total)
                else "Across your matched sets",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
        }
    }
}

/**
 * 0.5.6 home widgets (Storage, Updates, Battery forecast, Today).
 * Status colors are the approved mockup's; the primary accent
 * follows the user's Settings accent (LocalAccentColor), like
 * every other home widget, instead of the mockup's fixed pink.
 */
private val WidgetGreen = Color(0xFF4CC38A)
private val WidgetYellow = Color(0xFFE5C158)
private val WidgetRed = Color(0xFFE5484D)
private val WidgetBlue = Color(0xFF6BA8E8)
private val WidgetRingTrack = Color(0xFF33313F)

/** Icon + mono kicker header shared by the 0.5.6 widgets. */
@Composable
private fun NewWidgetHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    /** Big PR: at 1x1/tiny sizes the title drops — the user added
     * the widget, they know what it is; the space goes to content. */
    compact: Boolean = false,
    right: @Composable () -> Unit = {}
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = LocalAccentColor.current, modifier = Modifier.size(16.dp))
        if (!compact) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                title,
                style = mono(10f, 600, LocalAccentColor.current, 0.14f),
                maxLines = 1,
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

/** Thin usage bar shared by the 0.5.6 widgets. */
@Composable
private fun WidgetBar(fraction: Float, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(OverclockedColors.CardElevated)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
    }
}

/**
 * 0.5.6: internal + SD card space from the same volume read the
 * storage detail sheet uses ([storageVolumes]). A volume at 85%+
 * used turns its bar (and the header status) yellow. The footer
 * counts games per system — GameEntry carries no file size, and
 * per-file SAF length queries across a whole library are slow and
 * unreliable, so the footer says "Most games", never invented GB.
 * Tap opens the storage detail sheet, like the storage stat tile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StorageWidgetCard(
    size: TileSize,
    games: List<GameEntry>,
    onTap: () -> Unit,
    onLongPress: () -> Unit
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
    val shown = listOfNotNull(external, internal)
    val worst = shown.maxByOrNull { usedFraction(it) }
    val worstFull = worst != null && usedFraction(worst) >= 0.85f
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(com.overclocked.launcher.controlcenter.CcIcons.Disk, "STORAGE", compact = size.heightDp < 105f) {
                Text(
                    if (worstFull && worst != null) {
                        val name = if (worst === external) "SD" else "Internal"
                        "$name ${(usedFraction(worst) * 100).roundToInt()}% full"
                    } else {
                        "${formatGb(shown.sumOf { it.free })} free"
                    },
                    style = mono(
                        10.5f, 600,
                        if (worstFull) WidgetYellow else OverclockedColors.TextMuted
                    ),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (external != null) {
                StorageVolumeRow(
                    label = if (external.removable) "SD card" else external.label,
                    volume = external,
                    barColor = if (usedFraction(external) >= 0.85f) WidgetYellow else accent
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (internal != null) {
                StorageVolumeRow(
                    label = "Internal",
                    volume = internal,
                    barColor = if (usedFraction(internal) >= 0.85f) WidgetYellow else WidgetBlue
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
            if (!compact) {
                Spacer(modifier = Modifier.height(10.dp))
                val topSystems = games.groupingBy { it.system.label }.eachCount()
                    .entries.sortedByDescending { it.value }.take(2)
                Text(
                    if (topSystems.isEmpty()) "No games yet — link a ROM folder"
                    else "Most games: " + topSystems.joinToString(" · ") { "${it.key} · ${it.value}" },
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StorageVolumeRow(label: String, volume: VolumeStats, barColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = sans(12.5f, 700, OverclockedColors.TextPrimary),
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${formatGb(volume.free)} free",
            style = mono(11f, 500, OverclockedColors.TextMuted),
            maxLines = 1
        )
    }
    Spacer(modifier = Modifier.height(4.dp))
    WidgetBar(
        if (volume.total > 0) volume.used.toFloat() / volume.total.toFloat() else 0f,
        barColor
    )
}

/** Leading dotted-numeric version parts ("v1.8.1-beta" -> [1, 8, 1]), or null. */
internal fun parseVersionParts(raw: String): List<Int>? {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    val match = Regex("^[0-9]+(\\.[0-9]+)*").find(cleaned) ?: return null
    return match.value.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.isNotEmpty() }
}

/**
 * True only when both versions parse as dotted numbers and the
 * latest is strictly newer — anything unparseable is "unknown",
 * never claimed as an update.
 */
internal fun isNewerVersion(latest: String, installed: String): Boolean {
    val l = parseVersionParts(latest) ?: return false
    val i = parseVersionParts(installed) ?: return false
    val n = maxOf(l.size, i.size)
    for (idx in 0 until n) {
        val lv = l.getOrElse(idx) { 0 }
        val iv = i.getOrElse(idx) { 0 }
        if (lv != iv) return lv > iv
    }
    return false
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
    return EmulatorCatalog.entries.mapNotNull { entry ->
        val state = states[entry.id] ?: return@mapNotNull null
        if (state.tag.isBlank()) return@mapNotNull null
        val installed = listOfNotNull(entry.packageName, entry.altPackageName)
            .firstNotNullOfOrNull { pkg ->
                runCatching {
                    pm.getPackageInfo(
                        pkg,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0)
                    ).versionName
                }.getOrNull()
            } ?: return@mapNotNull null
        if (isNewerVersion(state.tag, installed)) {
            EmulatorUpdate(entry.name, state.tag)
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
 * 0.5.6: Rift update state (the same repository flow the Settings
 * Updates section reads) plus emulator updates from the Downloads
 * hub's cached release tags vs installed versions. Drivers have no
 * installed-state source in the app, so there is no driver row.
 * Tap opens the update prompt when a Rift update is ready, and
 * otherwise runs a check (MainActivity owns both, like UpdatesCard).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdatesWidgetCard(
    size: TileSize,
    updateState: AppUpdate.UpdateState,
    editing: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val emuStates by DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    val emuUpdates by produceState(
        initialValue = emptyList<EmulatorUpdate>(), emuStates
    ) {
        value = withContext(Dispatchers.IO) { emulatorUpdates(context, emuStates) }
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
    val count = (if (riftAvailable) 1 else 0) + emuUpdates.size
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {
                    if (!editing) {
                        if (!riftAvailable) checking = true
                        onTap()
                    }
                },
                onLongClick = onLongPress
            )
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(com.overclocked.launcher.controlcenter.CcIcons.Refresh, "UPDATES", compact = size.heightDp < 105f) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (count > 0) accent else OverclockedColors.CardElevated)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        "$count",
                        style = mono(
                            11f, 700,
                            if (count > 0) accent.readableOn() else OverclockedColors.TextMuted
                        ),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            UpdateRow(
                name = "Rift",
                status = when {
                    checking -> "Checking…"
                    riftAvailable -> {
                        val tag = updateState.latestTag?.let { AppUpdate.displayTag(it) }
                        "${tag ?: "New build"} — ready"
                    }
                    updateState.lastCheckedAt > 0 ->
                        "Up to date · checked ${checkedAgoLabel(updateState.lastCheckedAt)}"
                    else -> "Not checked yet — tap to check"
                },
                statusColor = if (riftAvailable) WidgetGreen else OverclockedColors.TextMuted
            )
            if (!compact) {
                if (emuUpdates.isNotEmpty()) {
                    emuUpdates.take(2).forEach { update ->
                        Spacer(modifier = Modifier.height(6.dp))
                        UpdateRow(
                            name = update.name,
                            status = "${AppUpdate.displayTag(update.tag)} available",
                            statusColor = WidgetGreen
                        )
                    }
                    if (emuUpdates.size > 2) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "+${emuUpdates.size - 2} more in Downloads",
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    UpdateRow(
                        name = "Emulators",
                        status = if (emuStates.isEmpty()) "Open Downloads to check versions"
                        else "Up to date",
                        statusColor = OverclockedColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateRow(name: String, status: String, statusColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            style = sans(13f, 800, OverclockedColors.TextPrimary),
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            status,
            style = sans(12f, 600, statusColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
 * 0.5.6: charge level with a forecast. Time left comes from the
 * drain rate in the recorded battery samples (discharging segments
 * only); time to full from BatteryManager's own estimate, falling
 * back to the samples' charge rate. Watts come from the control
 * center's LiveStats sampler. Anything unknown says so ("Learning
 * your drain…") instead of inventing a number. Refreshes every
 * 30 seconds while composed; tap opens the battery detail sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BatteryForecastWidgetCard(
    size: TileSize,
    batterySamples: List<BatterySample>,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    var level by remember { mutableStateOf(batteryPercent(context)) }
    var charging by remember { mutableStateOf(isBatteryCharging(context)) }
    var watts by remember { mutableStateOf<Float?>(null) }
    var chargeRemainingMs by remember { mutableStateOf(-1L) }
    LaunchedEffect(Unit) {
        val live = com.overclocked.launcher.controlcenter.LiveStats(context.applicationContext)
        while (true) {
            level = batteryPercent(context)
            charging = isBatteryCharging(context)
            watts = withContext(Dispatchers.IO) {
                runCatching { live.sample().batteryWatts }.getOrNull()
            }
            chargeRemainingMs = runCatching {
                val bm = context.getSystemService(Context.BATTERY_SERVICE)
                    as android.os.BatteryManager
                bm.computeChargeTimeRemaining()
            }.getOrDefault(-1L)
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
    // Round 2: the tile itself is the battery. The fill drains
    // with the charge — green above 20 %, red at 20 % and below —
    // layered over the card surface with alpha so the tile
    // transparency setting still reads through it.
    val fillColor = if (level <= 20) WidgetRed else WidgetGreen
    val fillFraction = (level / 100f).coerceIn(0f, 1f)
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(fillFraction)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                fillColor.copy(alpha = 0.42f),
                                fillColor.copy(alpha = 0.72f)
                            )
                        )
                    )
            ) {
                // The gauge line at the fill's surface.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(fillColor.copy(alpha = 0.9f))
                )
            }
            Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.Center
            ) {
                NewWidgetHeader(com.overclocked.launcher.controlcenter.CcIcons.Battery, "BATTERY", compact = size.heightDp < 105f) {
                    if (charging) {
                        Text(
                            "Charging",
                            style = mono(10.5f, 600, WidgetGreen),
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$level%",
                        style = mono(
                            (size.heightDp * 0.24f).coerceIn(26f, 42f), 700,
                            OverclockedColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                    if (charging) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                            contentDescription = null,
                            tint = WidgetGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        when {
                            charging && minutesToFull != null ->
                                "≈${formatPlaytime(minutesToFull)} to full"
                            charging -> "Charging…"
                            minutesLeft != null -> "≈${formatPlaytime(minutesLeft)} at this draw"
                            else -> "Learning your drain…"
                        },
                        style = sans(12.5f, 700, OverclockedColors.TextPrimary.copy(alpha = 0.9f)),
                        maxLines = 2
                    )
                }
                if (!compact) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val wattsText = watts?.let {
                            if (charging) "Charging at %.1fW".format(it)
                            else "Drawing %.1fW".format(it)
                        }
                        if (wattsText != null) {
                            Text(
                                wattsText,
                                style = mono(11f, 500, OverclockedColors.TextPrimary.copy(alpha = 0.78f)),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (!charging) {
                            Text(
                                if (chargeRate != null && level < 100) {
                                    "full by ${fullByLabel(level, chargeRate)} if plugged in now"
                                } else "Plug in to see full-by estimate",
                                style = sans(11.5f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.78f)),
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
    val ringSize = (size.heightDp * 0.42f).coerceIn(44f, 84f).dp
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(com.overclocked.launcher.controlcenter.CcIcons.Clock, "TODAY", compact = size.heightDp < 105f) {
                if (fraction >= 1f) {
                    Text(
                        "Goal reached",
                        style = mono(10.5f, 600, WidgetGreen),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(ringSize),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = this.size.minDimension * 0.13f
                        drawCircle(
                            WidgetRingTrack,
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
                    Text(
                        "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
                        style = mono(
                            (ringSize.value * 0.22f).coerceIn(9f, 13f), 700,
                            OverclockedColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        formatPlaytime(minutes),
                        style = mono(
                            (size.heightDp * 0.16f).coerceIn(20f, 32f), 700,
                            OverclockedColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                    if (!compact) {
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
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 2
                        )
                        if (minutes == 0 && gamesToday == 0) {
                            Text(
                                "No sessions yet today",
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

/** Battery temperature in °C from the sticky battery intent, or null. */
internal fun readBatteryTempC(context: Context): Int? {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    return batteryTempC(tenths)
}

/** Temp value color: yellow from 85 °C, red from 95 °C (the thermalLevel thresholds). */
private fun tempValueColor(temp: Int?): Color = when {
    temp == null -> OverclockedColors.TextMuted
    temp >= 95 -> WidgetRed
    temp >= 85 -> WidgetYellow
    else -> OverclockedColors.TextPrimary
}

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
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThermalsWidgetCard(
    size: TileSize,
    editing: Boolean,
    fahrenheit: Boolean = false,
    onToggleUnit: () -> Unit = {},
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    var stats by remember { mutableStateOf(CcStats()) }
    var batteryTemp by remember { mutableStateOf<Int?>(null) }
    var thermalStatus by remember { mutableStateOf(0) }
    var peak by remember { mutableStateOf(ThermalsTracker.peakCpuTemp) }
    LaunchedEffect(Unit) {
        val live = LiveStats(context.applicationContext)
        while (true) {
            val sampled = withContext(Dispatchers.IO) {
                runCatching { live.sample() }.getOrNull()
            }
            if (sampled != null) {
                stats = sampled
                ThermalsTracker.record(sampled.cpuTemp)
                peak = ThermalsTracker.peakCpuTemp
            }
            batteryTemp = readBatteryTempC(context)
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
    val compact = size.heightDp < 140f
    val tiny = size.heightDp < 105f
    // X toggles °C/°F (big PR); conversion at display only.
    fun tempText(c: Int?): String = c?.let {
        if (fahrenheit) "${(it * 9 / 5 + 32)}°F" else "$it°C"
    } ?: "—"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .widgetXOption(editing, onToggleUnit)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(if (tiny) 10.dp else 14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (tiny) {
                // 1x1 (big PR + round 2): temps only, no
                // header/graphic — the numbers say what this
                // widget is. CPU leads with the session peak
                // riding beside it; GPU and battery each get
                // their own half of the second line so neither
                // clips (the old single-line "GPU · BAT" text
                // cut the battery temp off at 1x1).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tempText(stats.cpuTemp),
                        style = mono(24f, 800, tempValueColor(stats.cpuTemp)),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            "PEAK",
                            style = mono(8f, 600, OverclockedColors.TextMuted, 0.14f),
                            maxLines = 1
                        )
                        Text(
                            tempText(peak),
                            style = mono(12f, 700, WidgetYellow),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(statusColor)
                    )
                }
                Text("CPU", style = mono(9f, 600, OverclockedColors.TextMuted, 0.14f), maxLines = 1)
                Spacer(modifier = Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            tempText(stats.gpuTemp),
                            style = mono(13f, 700, tempValueColor(stats.gpuTemp)),
                            maxLines = 1
                        )
                        Text(
                            "GPU",
                            style = mono(8f, 600, OverclockedColors.TextMuted, 0.14f),
                            maxLines = 1
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            tempText(batteryTemp),
                            style = mono(13f, 700, tempValueColor(batteryTemp)),
                            maxLines = 1
                        )
                        Text(
                            "BAT",
                            style = mono(8f, 600, OverclockedColors.TextMuted, 0.14f),
                            maxLines = 1
                        )
                    }
                }
            } else {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Thermometer, "THERMALS",
                compact = false
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        statusLabel,
                        style = mono(10.5f, 600, statusColor),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                ThermalStat("CPU", stats.cpuTemp, fahrenheit, Modifier.weight(1f))
                ThermalStat("GPU", stats.gpuTemp, fahrenheit, Modifier.weight(1f))
                ThermalStat("BATTERY", batteryTemp, fahrenheit, Modifier.weight(1f))
            }
            if (!compact) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Peak this session",
                        style = sans(11.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        tempText(peak),
                        style = mono(12f, 700, WidgetYellow),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                WidgetBar((peak ?: 0) / 100f, WidgetYellow)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    if (fahrenheit) "212°F scale" else "100°C scale",
                    style = mono(9f, 500, OverclockedColors.TextMuted),
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
            } // else (not tiny)
        }
    }
}

@Composable
private fun ThermalStat(label: String, temp: Int?, fahrenheit: Boolean, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            temp?.let { if (fahrenheit) "${it * 9 / 5 + 32}°F" else "$it°C" } ?: "—",
            style = mono(22f, 700, tempValueColor(temp)),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            label,
            style = mono(9.5f, 600, OverclockedColors.TextMuted, 0.14f),
            maxLines = 1
        )
    }
}

/**
 * Next brightness step for the Quick toggles chip: 25 / 50 / 75 /
 * 100 %, wrapping to 25 past the top. A current value between
 * steps moves to the next step above it (with 2 points of slack
 * so 74 % still lands on 75, not 100).
 */
internal fun nextBrightnessStep(currentPct: Int): Int {
    val steps = listOf(25, 50, 75, 100)
    return steps.firstOrNull { it > currentPct + 2 } ?: 25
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
    onOpenPanel: () -> Unit,
    onLongPress: () -> Unit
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
    // X opens the add/remove picker (big PR) — full customization,
    // like the widget-add menu. B or X closes it.
    var pickerOpen by remember { mutableStateOf(false) }
    val shown = if (chosen.isEmpty()) QUICK_TOGGLE_GROUPS.map { it.first }.toSet() else chosen
    fun toggleGroup(id: String) {
        val next = if (id in shown) shown - id else shown + id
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

    val clusterReady = driveModeUi?.status is ClusterTune.Status.Ready
    val profileNote = when {
        driveModeUi == null -> "ClusterTune profile unavailable — tap a profile for the panel"
        !clusterReady -> "ClusterTune not ready — tap a profile for the panel"
        driveModeUi.currentMode == null -> "Custom ClusterTune tuning"
        else -> null
    }
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .widgetXOption(editing) { pickerOpen = !pickerOpen }
            .onPreviewKeyEvent { e ->
                if (pickerOpen && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    e.key == androidx.compose.ui.input.key.Key.ButtonB
                ) { pickerOpen = false; true } else false
            }
            .combinedClickable(onClick = { if (!pickerOpen) onOpenPanel() }, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        if (pickerOpen) {
            // Add/remove picker: A toggles a group (persisted via
            // the widget target), B/X closes. At least one group
            // always stays.
            Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "CHOOSE TOGGLES",
                    style = mono(10f, 600, LocalAccentColor.current, 0.14f),
                    maxLines = 1,
                )
                QUICK_TOGGLE_GROUPS.forEach { (id, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (id in shown) LocalAccentColor.current.copy(alpha = 0.18f) else OverclockedColors.CardElevated)
                            .combinedClickable(onClick = { toggleGroup(id) }, onLongClick = onLongPress)
                            .focusOutline()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (id in shown) "✓" else "＋",
                            style = mono(12f, 700, if (id in shown) LocalAccentColor.current else OverclockedColors.TextMuted),
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = sans(12.5f, 600, OverclockedColors.TextPrimary), maxLines = 1)
                    }
                }
            }
        } else {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Sliders, "QUICK TOGGLES",
                compact = size.heightDp < 105f
            ) {
                Text(
                    "Tap for panel",
                    style = mono(10f, 500, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            if ("profiles" in shown || "fan" in shown) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if ("profiles" in shown) ClusterTune.DriveMode.entries.forEach { mode ->
                    ToggleChip(
                        label = mode.label,
                        icon = null,
                        on = clusterReady && driveModeUi?.currentMode == mode,
                        modifier = Modifier.weight(1f),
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
                        onLongPress = onLongPress
                    )
                }
                if ("fan" in shown) ToggleChip(
                    label = if (fan == null) "Fan · n/a" else "Fan · ${fanLabel(fan)}",
                    icon = null,
                    on = fan != null && fan != 0,
                    modifier = Modifier.weight(1.2f),
                    onClick = {
                        if (!editing) {
                            if (fan == null) onOpenPanel() else cycleFan()
                        }
                    },
                    onLongPress = onLongPress
                )
            }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (shown.any { it in setOf("wifi", "bluetooth", "airplane", "brightness", "dnd", "battery") }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if ("wifi" in shown) ToggleChip(
                    label = "Wi-Fi",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Wifi,
                    on = wifi,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!editing) {
                            openSettings(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                        }
                    },
                    onLongPress = onLongPress
                )
                if ("bluetooth" in shown) ToggleChip(
                    label = "Bluetooth",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Bluetooth,
                    on = bluetooth,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!editing) {
                            openSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                    },
                    onLongPress = onLongPress
                )
                if ("airplane" in shown) ToggleChip(
                    label = "Airplane",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Plane,
                    on = airplane,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!editing) {
                            openSettings(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                        }
                    },
                    onLongPress = onLongPress
                )
                if ("brightness" in shown) ToggleChip(
                    label = brightnessPct?.let { "$it%" } ?: "—",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Sun,
                    on = false,
                    modifier = Modifier.weight(1f),
                    onClick = { if (!editing) cycleBrightness() },
                    onLongPress = onLongPress
                )
                if ("dnd" in shown) ToggleChip(
                    label = "DND",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Moon,
                    on = dnd,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!editing) {
                            openSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                    },
                    onLongPress = onLongPress
                )
                if ("battery" in shown) ToggleChip(
                    label = "Saver",
                    icon = com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                    on = batterySaver,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!editing) {
                            openSettings(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                        }
                    },
                    onLongPress = onLongPress
                )
            }
            }
            if (profileNote != null && !compact) {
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

/** One quick-toggle chip: accent fill when on, dark with a border when off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToggleChip(
    label: String,
    icon: ImageVector?,
    on: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val accent = LocalAccentColor.current
    val fg = if (on) accent.readableOn() else OverclockedColors.TextPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) accent else OverclockedColors.CardElevated)
            .border(
                1.dp,
                if (on) accent else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(999.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .focusOutline()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                icon, null,
                tint = if (on) fg else OverclockedColors.TextMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            label,
            style = sans(11.5f, 800, fg),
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

    fun refresh() {
        granted = Permissions.hasMediaAccess(context)
        scope.launch {
            val latest = withContext(Dispatchers.IO) { RecentCaptures.latest(context, 4) }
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
    LaunchedEffect(Unit) { refresh() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {
                    if (!editing) {
                        when {
                            !granted -> onRequestPermission()
                            captures.isNotEmpty() ->
                                RecentCaptures.openCapture(context, captures.first())
                        }
                    }
                },
                onLongClick = onLongPress
            )
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Cam, "RECENT CAPTURES",
                compact = size.heightDp < 105f
            ) {
                if (granted) {
                    Text(
                        "This week: $weekCount",
                        style = mono(10.5f, 600, OverclockedColors.TextMuted),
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
                        Icon(
                            com.overclocked.launcher.controlcenter.CcIcons.Cam, null,
                            tint = LocalAccentColor.current,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Tap to allow photo access",
                            style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1
                        )
                        if (!compact) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        captures.forEach { capture ->
                            CaptureThumb(
                                capture = capture,
                                thumb = thumbs[capture.uri.toString()],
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
                        repeat(4 - captures.size) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(OverclockedColors.CardElevated.copy(alpha = 0.5f))
                            )
                        }
                    }
                    if (!compact) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Last shot ${RecentCaptures.captureAgoLabel(captures.first().dateAddedMs)}" +
                                " · tap a shot to open · Y to share or set wallpaper",
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(8.dp))
            .background(OverclockedColors.CardElevated)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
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
        if (capture.isVideo) {
            val duration = RecentCaptures.durationLabel(capture.durationMs)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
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

/** Up next queue ids from a widget target ("id1,id2,id3", max 3). */
internal fun parseUpNextTarget(target: String): List<String> =
    target.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        .distinct().take(3)

/** The target string for an up next queue (max 3, order kept). */
internal fun upNextTarget(ids: List<String>): String =
    ids.distinct().take(3).joinToString(",")

/**
 * The queue the picker pre-selects: games already started, most
 * recently played first (continue playing), then unplayed games
 * in library order. Max 3.
 */
internal fun upNextDefaults(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>
): List<GameEntry> {
    val started = games
        .filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
        .sortedByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
    val unplayed = games.filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) <= 0 }
    return (started + unplayed).take(3)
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

/** The target string for a pick (see [parsePickTarget]). */
internal fun pickTarget(gameId: String?, unplayedOnly: Boolean): String =
    (gameId ?: "") + if (unplayedOnly) "|unplayed" else ""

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
            .clip(RoundedCornerShape(8.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(gradient)),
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
 * 0.5.6: the closest RetroAchievements unlock across the matched
 * sets (see RetroAchievements.closestUnlock for the heuristic),
 * with the account's total points and rank from
 * API_GetUserSummary. Progress comes through the same
 * resolveGame path and caches the Achievements tab uses, so the
 * widget adds no extra fetch cadence. Tap opens the
 * Achievements tab on that game (MainActivity routes signed-out
 * taps to Settings → Accounts instead). Footer parts (last
 * unlock, streak, rank) appear only when real data backs them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RaNextUnlockWidgetCard(
    size: TileSize,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    editing: Boolean,
    onOpenAchievements: (String?) -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val username by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var matched by remember(username) {
        mutableStateOf<List<Pair<GameEntry, com.overclocked.launcher.data.RetroAchievements.RaGameProgress>>?>(null)
    }
    var summary by remember(username) {
        mutableStateOf<com.overclocked.launcher.data.RetroAchievements.RaUserSummary?>(null)
    }
    LaunchedEffect(username, games) {
        if (username == null) {
            matched = null
            summary = null
            return@LaunchedEffect
        }
        summary = com.overclocked.launcher.data.RetroAchievements.userSummary(context)
        matched = com.overclocked.launcher.data.RetroAchievements.matchedProgress(context, games)
    }
    val next = matched?.let { pairs ->
        com.overclocked.launcher.data.RetroAchievements.closestUnlock(pairs) { id ->
            playtime["game:$id"]?.lastPlayedEpochMs ?: 0L
        }
    }
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = { if (!editing) onOpenAchievements(next?.game?.id) },
                onLongClick = onLongPress
            )
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.Trophy, "RETROACHIEVEMENTS",
                compact = size.heightDp < 105f
            ) {
                summary?.totalPoints?.let { points ->
                    Text(
                        "%,d pts".format(java.util.Locale.US, points),
                        style = mono(11f, 700, accent),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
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
                next == null -> Text(
                    "Every matched set is complete. Nice work.",
                    style = sans(13f, 700, OverclockedColors.TextPrimary),
                    maxLines = 2
                )
                else -> {
                    val achievement = next.achievement
                    val progress = next.progress
                    val badge = rememberWidgetRaBadge(achievement.badgeName, achievement.unlocked)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Color(0xFFE8B93E), Color(0xFF9A6B12))
                                    )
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
                                    style = mono(14f, 800, Color(0xFF2A1D04)),
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Closest unlock: \"${achievement.title}\"",
                                style = sans(14.5f, 800, OverclockedColors.TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${next.game.title} · ${progress.unlockedCount} of ${progress.achievements.size} in set",
                                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "${achievement.points} pts",
                            style = mono(12f, 700, accent),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    WidgetBar(
                        if (progress.achievements.isNotEmpty()) {
                            progress.unlockedCount.toFloat() /
                                progress.achievements.size.toFloat()
                        } else {
                            0f
                        },
                        accent
                    )
                    if (!compact) {
                        Spacer(modifier = Modifier.height(8.dp))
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
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (footerParts.isEmpty()) {
                                    "${allProgress.size} matched sets"
                                } else {
                                    footerParts.joinToString(" · ")
                                },
                                style = sans(11f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            summary?.rank?.let { rank ->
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

/**
 * 0.5.6: the user's backlog queue — up to 3 pinned games, stored
 * as comma-separated ids in the widget target. Rows launch
 * through the same onLaunchGame path the GAME and JUMP_BACK_IN
 * tiles use; Y (via the focus report) opens Edit queue. Sub-lines
 * show real playtime and last played — Rift has no beat-time
 * data, so nothing here estimates hours left.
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
    onLaunchGame: (GameEntry) -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit
) {
    val queue = parseUpNextTarget(widget.target)
        .mapNotNull { id -> games.firstOrNull { it.id == id } }
    val compact = size.heightDp < 140f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            NewWidgetHeader(
                com.overclocked.launcher.controlcenter.CcIcons.ListIcon, "UP NEXT",
                compact = size.heightDp < 105f
            ) {
                Text(
                    "${queue.size} pinned",
                    style = mono(10.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (queue.isEmpty()) {
                Text(
                    if (widget.target.isBlank()) {
                        "Pin up to 3 games — Y to edit."
                    } else {
                        "Queued games left your library — Y to edit."
                    },
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
            } else {
                queue.take(if (compact) 2 else 3).forEach { game ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { if (!editing) onLaunchGame(game) },
                                onLongClick = onLongPress
                            )
                            .onFocusChanged { if (it.isFocused) onFocused() }
                            .focusOutline()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WidgetGameThumb(
                            game = game,
                            artPath = gameArtwork[game.id],
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                game.title,
                                style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                upNextSub(game, playtime["game:${game.id}"]),
                                style = sans(11f, 600, OverclockedColors.TextMuted),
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
 * 0.5.6: one weighted-random pick from the library (see
 * [pickForMeGame]). The pick persists in the widget target
 * ("gameId", or "gameId|unplayed" in unplayed-only mode, toggled
 * from the Y menu) so it survives recomposition and restarts;
 * Reroll redraws through the same retarget path the Today
 * widget's goal uses. The mockup's session-length filter needs
 * beat-time data Rift does not have, so it is not faked — the
 * unplayed-only toggle is the filter instead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickForMeWidgetCard(
    size: TileSize,
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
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
                onRetarget(pickTarget(drawn.id, unplayedOnly), widget.label)
            }
        }
    }
    val pick = games.firstOrNull { it.id == pickId }
    fun reroll() {
        val drawn = pickForMeGame(
            games, playtime, unplayedOnly,
            excludeId = pickId, random = kotlin.random.Random.Default
        ) ?: return
        pickId = drawn.id
        onRetarget(pickTarget(drawn.id, unplayedOnly), widget.label)
    }
    // Round 2: the pick takes over the tile like a pinned Game
    // widget — hero art fills it, the game's logo rides in
    // front, a dice badge marks it as the random pick. Box art
    // stands in when there's no hero; the title stands in when
    // there's no logo. Tap launches, the pills (and Y) reroll —
    // behavior unchanged, only the face changed.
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
    val bgBitmap = heroLoad.bitmap ?: coverLoad.bitmap
    val logoBitmap = logoLoad.bitmap
    val tiny = size.heightDp < 105f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = { if (!editing && pick != null) onLaunchGame(pick) },
                onLongClick = onLongPress
            )
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        if (pick == null) {
            Column(
                Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.Center
            ) {
                NewWidgetHeader(
                    com.overclocked.launcher.controlcenter.CcIcons.Dice, "PICK FOR ME",
                    compact = tiny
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
                            "No unplayed games left — Y to include played games."
                        else -> "Rolling…"
                    },
                    style = sans(12.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                if (bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap,
                        contentDescription = pick.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // No art at all: the letter-tile gradient the
                    // other widgets fall back to, so the tile is
                    // never blank while art loads or is missing.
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
                                bottom = if (tiny) 14.dp else 52.dp
                            )
                    )
                } else {
                    Text(
                        pick.title,
                        style = com.overclocked.launcher.controlcenter.riftTitle(
                            if (tiny) 15f else 19f, 800, Color.White
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(
                                start = 16.dp, end = 16.dp,
                                bottom = if (tiny) 0.dp else 36.dp
                            )
                    )
                }
                // Dice badge: this tile is the random pick.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(28.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        com.overclocked.launcher.controlcenter.CcIcons.Dice,
                        contentDescription = null,
                        tint = accent.readableOn(),
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (unplayedOnly) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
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
                if (!tiny) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent)
                                .combinedClickable(
                                    onClick = { if (!editing) onLaunchGame(pick) },
                                    onLongClick = onLongPress
                                )
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .focusOutline()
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
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .combinedClickable(
                                    onClick = { if (!editing) reroll() },
                                    onLongClick = onLongPress
                                )
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .focusOutline()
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
            }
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
    val compact = size.heightDp < 140f
    // Big PR: at 2x2 and down the FREE badge, cover art and
    // price line drop so full game names show (the widget's
    // whole point is they're free); the ends date stays. The
    // storefront chip stays at every size — which store a
    // pick is free on is the first thing worth seeing.
    val namesOnly = size.heightDp < 170f || size.spanCols() <= 3
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {
                    if (!editing) {
                        if (current?.failed == true) reloadTick++
                        else if (current != null) openUrl(current.issueUrl)
                    }
                },
                onLongClick = onLongPress
            )
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Column(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { if (current != null) openUrl(current.issueUrl) },
                        onLongClick = onLongPress
                    )
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .focusOutline()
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
                            tint = LocalAccentColor.current,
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
                    size.spanCols() <= 2 -> Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                com.overclocked.launcher.controlcenter.CcIcons.Gift,
                                contentDescription = null,
                                tint = LocalAccentColor.current,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "FREE THIS WEEK",
                                style = mono(10f, 600, LocalAccentColor.current, 0.14f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (endsLabel != null) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                endsLabel,
                                style = mono(10.5f, 700, WidgetYellow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 22.dp)
                            )
                        }
                    }
                    else -> NewWidgetHeader(
                        com.overclocked.launcher.controlcenter.CcIcons.Gift, "FREE THIS WEEK",
                        compact = false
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
                    picks.take(if (compact) 2 else 3).forEach { pick ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { openUrl(pick.claimUrl) },
                                    onLongClick = onLongPress
                                )
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .focusOutline()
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
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush
                                            .linearGradient(gradient)
                                    ),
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
                            // At 1 column wide the chip would crush
                            // the title to nothing, so it waits for
                            // 2 columns; every wider size shows it.
                            val storefront = com.overclocked.launcher.data
                                .FreeThisWeek.storefrontLabel(pick)
                            if (storefront != null && size.spanCols() >= 2) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            LocalAccentColor.current.copy(alpha = 0.14f)
                                        )
                                        .border(
                                            1.dp,
                                            LocalAccentColor.current.copy(alpha = 0.55f),
                                            RoundedCornerShape(999.dp)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        storefront.uppercase(),
                                        style = mono(
                                            9.5f, 800, LocalAccentColor.current
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (!namesOnly) Spacer(modifier = Modifier.width(8.dp))
                            if (!namesOnly) Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(WidgetGreen)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "FREE",
                                    style = mono(9.5f, 800, Color(0xFF08130D)),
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
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { if (current != null) openUrl(current.issueUrl) },
                        onLongClick = onLongPress
                    )
                    .onFocusChanged { if (it.isFocused) onFocused() }
                    .focusOutline()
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
