package com.overclocked.launcher

import android.Manifest
import android.app.Activity
import android.graphics.ImageDecoder
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.overclocked.launcher.ui.components.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.coroutines.resume
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.overclocked.launcher.controlcenter.ControlCenterEdgeZone
import com.overclocked.launcher.controlcenter.glow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aure.clustertune.api.contract.ClusterTuneApi
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.EmulatorLaunch
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.DefaultEmulators
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.buildHubLaunchSpecs
import com.overclocked.launcher.data.knownPackages
import com.overclocked.launcher.data.EnhancedAccess
import com.overclocked.launcher.data.ResumeDiagnostics
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.DownloadManager
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.data.AppLanguages
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.LauncherDataFolder
import com.overclocked.launcher.data.RiftStorage
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.ConsoleGridArtSize
import com.overclocked.launcher.data.ConsoleLabelPosition
import com.overclocked.launcher.data.DockAutoHide
import com.overclocked.launcher.data.DockPosition
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.DockSize
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.DrawerLayout
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GamesViewMode
import com.overclocked.launcher.data.MetadataAggregator
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.offeredOrNull
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.clampGridCol
import com.overclocked.launcher.data.homeGridMetrics
import com.overclocked.launcher.data.homePageRowCapacity
import com.overclocked.launcher.data.HomePlacement
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.MilestoneTracker
import com.overclocked.launcher.data.ColdVerdict
import com.overclocked.launcher.data.ResumeLogic
import com.overclocked.launcher.data.ResumeMath
import com.overclocked.launcher.data.PlaySession
import com.overclocked.launcher.data.RunningState
import com.overclocked.launcher.data.RiftForeground
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.enqueueMilestoneToasts
import com.overclocked.launcher.data.RiftToastEvent
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.data.RiftToastTarget
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.enqueueRaUnlockToasts
import com.overclocked.launcher.data.MetadataFetcher
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.data.PinnedItem
import com.overclocked.launcher.data.QuickSettingsToggleDefaults
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.ui.components.AddWidgetPickerSheet
import com.overclocked.launcher.ui.components.FOCUS_LOST_PREFIX
import com.overclocked.launcher.ui.components.ArtworkFitSheet
import com.overclocked.launcher.ui.components.StatusBarContent
import com.overclocked.launcher.ui.components.BatteryDetailSheet
import com.overclocked.launcher.ui.components.formatPlaytime
import com.overclocked.launcher.ui.components.RiftToastHost
import com.overclocked.launcher.ui.components.RiftEditFocus
import com.overclocked.launcher.ui.components.DriveModeUi
import com.overclocked.launcher.ui.components.GamesDetailSheet
import com.overclocked.launcher.ui.components.LocalResumeUi
import com.overclocked.launcher.ui.components.ResumeDiveOverlay
import com.overclocked.launcher.ui.components.ResumeUiState
import com.overclocked.launcher.ui.components.diveBlurEffect
import com.overclocked.launcher.ui.components.rememberResumeMotionReduced
import com.overclocked.launcher.ui.components.HomeBackgroundLayer
import com.overclocked.launcher.ui.components.StorageDetailSheet
import com.overclocked.launcher.ui.screens.AppDrawerTab
import com.overclocked.launcher.ui.screens.ArtworkBrowserScreen
import com.overclocked.launcher.ui.screens.ArtworkScreen
import com.overclocked.launcher.ui.screens.EmulatorPickerSheet
import com.overclocked.launcher.ui.screens.LibraryScreen
import com.overclocked.launcher.ui.screens.PlatformsScreen
import com.overclocked.launcher.ui.screens.SettingsScreen
import com.overclocked.launcher.ui.screens.SetupScreen
import com.overclocked.launcher.ui.screens.AddPageTemplateDialog
import com.overclocked.launcher.ui.screens.PagesOverviewDialog
import com.overclocked.launcher.ui.screens.HomePagesHost
import com.overclocked.launcher.ui.screens.UnifiedHomeScreen
import com.overclocked.launcher.ui.theme.FocusOutlineIndication
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.ui.theme.LocalFocusOutlineThickness
import com.overclocked.launcher.ui.theme.LocalTileAlpha
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Tab screens: Home widget grid, Library, Apps, and Settings. Each tab is hosted here so a new screen gets its own branch.
 * New features belong in their own section composable, not in this file.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LauncherUi.LauncherTabHost(targetScreen: Screen, screenStateHolder: androidx.compose.runtime.saveable.SaveableStateHolder) {
                    screenStateHolder.SaveableStateProvider(targetScreen) {
                    when (targetScreen) {
                        // Tile transparency (v0.1.7, item 9): the tile
                        // alpha is provided to the home content only —
                        // the overlays, sheets and dialogs in this Box
                        // never see it, so it cannot leak into a full
                        // screen (the Setup screen stays opaque).
                        // B62 exception: the L2 social panel gets it
                        // too (provided around the SocialPanel call
                        // below) — its friend rows are tiles.
                        // Home widget grid. New Home features belong in this branch or a Home section file.
                        Screen.HOME -> CompositionLocalProvider(
                            LocalTileAlpha provides tileOpacity,
                            com.overclocked.launcher.ui.components.LocalHomeAnimationsPaused provides
                                (overlayUi.statDetail != null || overlayUi.quickSettingsOpen || addWidgetPickerOpen || overlayUi.setupOpen || reduceEffects),
                            com.overclocked.launcher.ui.components.LocalGameLook provides com.overclocked.launcher.ui.components.GameLookConfig(
                                gameHomeLook, gameHeroArtwork, gameLogoArtwork, onStyle = { xMenuWidgetId = focusedHomeItem?.widgetId; overlayUi.xMenuTarget = XMenuTarget.Game(it) },
                                appLooks = appHomeLook, appHero = appHeroArtwork, appLogo = appLogoArtwork,
                                onStyleApp = { _, pkg -> xMenuWidgetId = focusedHomeItem?.widgetId; overlayUi.xMenuTarget = XMenuTarget.App(pkg) }
                            )
                        ) {
                            // v0.1.12: one unified home — the three styles are
                            // widgets now, so there is no style to switch
                            // between. The greeting, stats strip, drive-mode
                            // card, widgets flow and pinned row all live here.
                            // One home-screen body for every mode.
                            // Scroll right passes ALL tiles with
                            // global columns on one wide canvas;
                            // Pages / Scroll down pass one page's
                            // tiles on the 12-column square grid.
                            val continuousCanvas = homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT
                            val canvasCols = HOME_GRID_COLUMNS * (homePages.size + 1)
                            // One vertical scroll state for scroll-down
                            // Home. The host and UnifiedHomeScreen must
                            // follow the same instance the column uses.
                            val homeVerticalScroll = rememberScrollState()
                            val homeConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
                            val effectiveViewportWidthDp = if (homeViewportWidthDp > 0f) homeViewportWidthDp
                                else homeConfiguration.screenWidthDp.toFloat() / uiScale.coerceAtLeast(0.1f)
                            val effectiveViewportHeightDp = if (homeViewportHeightDp > 0f) homeViewportHeightDp
                                else homeConfiguration.screenHeightDp.toFloat() / uiScale.coerceAtLeast(0.1f)
                            val continuousMetrics = homeGridMetrics(
                                viewportWidthDp = effectiveViewportWidthDp,
                                viewportHeightDp = effectiveViewportHeightDp,
                                statsStripVisible = statsStripVisible,
                                statSizes = statSizes,
                                hiddenStats = hiddenStats,
                                statOrder = statOrder,
                                driveModeVisible = driveModeVisible,
                                driveModeAtTop = driveModeAtTop,
                                driveModeSize = driveModeSize,
                                bottomClearanceDp = dockClearance.value,
                                dockHidden = !dockVisible,
                                // Bug 12: the canvas is fixed-height
                                // too — same 6-row cell as Pages.
                                fixedHeight = true
                            )
                            val canvasWidthDp = (continuousMetrics.horizontalPaddingDp +
                                canvasCols * continuousMetrics.cellWidthDp).dp
                            fun moveContinuousWidget(widget: HomeWidget, col: Int, row: Int) {
                                val span = widget.size.spanCols()
                                val targetPage = (col / HOME_GRID_COLUMNS).coerceAtLeast(0)
                                val localCol = clampGridCol(col % HOME_GRID_COLUMNS, span)
                                scope.launch {
                                    if (targetPage >= homePages.size) {
                                        repository.addHomePage(HomePageKind.BLANK)
                                    }
                                    repository.moveHomeWidgetToGrid(widget.id, localCol, row, targetPage)
                                }
                            }
                            fun moveContinuousPinned(item: PinnedItem, col: Int, row: Int) {
                                val span = item.size.spanCols()
                                val targetPage = (col / HOME_GRID_COLUMNS).coerceAtLeast(0)
                                val localCol = clampGridCol(col % HOME_GRID_COLUMNS, span)
                                scope.launch {
                                    if (targetPage >= homePages.size) {
                                        repository.addHomePage(HomePageKind.BLANK)
                                    }
                                    repository.movePinnedItemToGrid(item.packageName, localCol, row, targetPage)
                                }
                            }
                            LaunchedEffect(homeEditing, pickedUpWidgetId, pickedUpPinned, homeLayoutMode) {
                                if (!homeEditing ||
                                    (pickedUpWidgetId == null && pickedUpPinned == null) ||
                                    homeLayoutMode != HomeLayoutMode.SCROLL_RIGHT
                                ) {
                                    continuousHorizontalTarget = null
                                }
                            }
                            val homeScreenContent: @Composable (Int) -> Unit = { rawHomePage ->
                            // Note 10 (Dec 19): clamp the page index
                            // the pager hands us — a deletion can
                            // shrink the page list under a composed
                            // page, and an out-of-range page must
                            // never reach the tile filters.
                            val homePage = rawHomePage.coerceIn(
                                0, (homePages.size - 1).coerceAtLeast(0)
                            )
                            val activeCarry = crossPageCarry
                            val pagePinned = if (continuousCanvas) {
                                pinnedItems.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                            } else {
                                val base = pinnedItems.filter {
                                    it.page == homePage && it.packageName != activeCarry?.pinnedPackage
                                }
                                val carried = activeCarry?.pinnedPackage
                                    ?.takeIf { activeCarry.page == homePage }
                                    ?.let { pkg -> pinnedItems.firstOrNull { it.packageName == pkg } }
                                    ?.copy(page = homePage, gridCol = activeCarry.col, gridRow = activeCarry.row)
                                if (carried != null) base + carried else base
                            }
                            val pageWidgets = if (continuousCanvas) {
                                homeWidgets.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                            } else {
                                val base = homeWidgets.filter {
                                    it.page == homePage && it.id != activeCarry?.widgetId
                                }
                                val carried = activeCarry?.widgetId
                                    ?.takeIf { activeCarry.page == homePage }
                                    ?.let { id -> homeWidgets.firstOrNull { it.id == id } }
                                    ?.copy(page = homePage, gridCol = activeCarry.col, gridRow = activeCarry.row)
                                if (carried != null) base + carried else base
                            }
                            val carriedTileIds = activeCarry
                                ?.takeIf { it.page != it.originPage }
                                ?.let { c -> setOfNotNull(c.widgetId, c.pinnedPackage?.let { "pinned:$it" }) }
                                ?: emptySet()
                            UnifiedHomeScreen(
                                editChromeFocusRequester = editChromeFocus,
                                onEditFrameFocused = { lastEditFrameFocus = it },
                                games = visibleGames,
                                pinnedItems = pagePinned,
                                widgets = pageWidgets,
                                apps = installedApps,
                                playtime = playtime,
                                jumpBackInGame = jumpBackInGame,
                                jumpBackInRanked = jumpBackInRanked,
                                onOpenGameDetails = { game ->
                                    overlayUi.xMenuTarget = null
                                    // Jan 1 batch item 3: detail opens over Home;
                                    // screen stays HOME so Back returns home.
                                    fullLayoutDetailGame = game
                                },
                                driveModeUi = driveModeUi,
                                statsStripVisible = statsStripVisible && (continuousCanvas || homePage == 0),
                                hiddenStats = hiddenStats,
                                statSizes = statSizes,
                                statOrder = statOrder,
                                batterySamples = batterySamples,
                                driveModeCompact = driveModeCompact,
                                driveModeVisible = driveModeVisible && (continuousCanvas || homePage == 0),
                                driveModeSize = driveModeSize,
                                driveModeAtTop = driveModeAtTop,
                                onToggleDriveModePosition = {
                                    scope.launch { repository.setDriveModeAtTop(!driveModeAtTop) }
                                },
                                editing = homeEditing,
                                pickedUpWidgetId = pickedUpWidgetId,
                                pickedUpPinned = pickedUpPinned,
                                pickedUpStat = pickedUpStat,
                                pickedUpDriveMode = pickedUpDriveMode,
                                onPickUpWidget = ::pickUpWidget,
                                onDrop = {
                                    cancelUncommittedCrossPageCarry()
                                    pickedUpWidgetId = null
                                    pickedUpPinned = null
                                    pickedUpStat = null
                                    pickedUpDriveMode = false
                                    continuousHorizontalTarget = null
                                },
                                onRemoveWidget = onRemoveWidget,
                                onMoveWidget = { widget, col, row ->
                                    if (continuousCanvas) {
                                        moveContinuousWidget(widget, col, row)
                                    } else {
                                        val carry = crossPageCarry?.takeIf { it.widgetId == widget.id && !it.committed }
                                        if (carry != null) {
                                            crossPageCarry = carry.copy(col = col, row = row, committed = true)
                                        }
                                        scope.launch {
                                            repository.moveHomeWidgetToGrid(widget.id, col, row, newPage = homePage)
                                            if (carry != null) {
                                                val created = carry.autoCreatedPageIndex
                                                if (created != null && created != homePage && created > 0 && created < homePages.size) {
                                                    val hasRealTiles = homeWidgets.any { it.page == created && it.id != widget.id } ||
                                                        pinnedItems.any { it.page == created }
                                                    if (!hasRealTiles) repository.deleteHomePage(created)
                                                }
                                                crossPageCarry = null
                                            }
                                        }
                                    }
                                },
                                onResizeWidget = { widget, size ->
                                    scope.launch { repository.resizeHomeWidget(widget.id, size) }
                                },
                                onPickUpPinned = ::pickUpPinned,
                                onRemovePinned = onRemovePinned,
                                onMovePinned = { item, col, row ->
                                    if (continuousCanvas) {
                                        moveContinuousPinned(item, col, row)
                                    } else {
                                        val carry = crossPageCarry?.takeIf { it.pinnedPackage == item.packageName && !it.committed }
                                        if (carry != null) {
                                            crossPageCarry = carry.copy(col = col, row = row, committed = true)
                                        }
                                        scope.launch {
                                            repository.movePinnedItemToGrid(item.packageName, col, row, newPage = homePage)
                                            if (carry != null) {
                                                val created = carry.autoCreatedPageIndex
                                                if (created != null && created != homePage && created > 0 && created < homePages.size) {
                                                    val hasRealTiles = homeWidgets.any { it.page == created } ||
                                                        pinnedItems.any { it.page == created && it.packageName != item.packageName }
                                                    if (!hasRealTiles) repository.deleteHomePage(created)
                                                }
                                                crossPageCarry = null
                                            }
                                        }
                                    }
                                },
                                onResizePinned = { item, size ->
                                    scope.launch { repository.resizePinnedItem(item.packageName, size) }
                                },
                                onPickUpStat = ::pickUpStat,
                                onTapStat = { overlayUi.statDetail = it },
                                updateState = updateState,
                                onTapUpdates = ::checkUpdatesFromWidget,
                                onRequestMediaPermission = ::requestMediaPermission,
                                onOpenAchievements = ::openAchievementsFromWidget,
                                milestoneStates = milestoneStates,
                                comebackGameIds = milestoneComebackGames,
                                onRetargetWidget = { widget, target, label ->
                                    scope.launch {
                                        repository.retargetHomeWidget(widget.id, target, label)
                                    }
                                },
                                onChangePhotoWidget = ::changePhoto,
                                onRemoveStat = onRemoveStat,
                                onResizeStat = { statKey, size ->
                                    scope.launch { repository.setStatSize(statKey, size) }
                                },
                                onMoveStat = { statKey, col ->
                                    scope.launch { repository.setStatGridCol(statKey, col) }
                                },
                                statGridCols = statGridCols,
                                onPickUpDriveMode = ::pickUpDriveMode,
                                onRemoveDriveMode = onRemoveDriveMode,
                                onToggleDriveModeCompact = {
                                    scope.launch { repository.setDriveModeCompact(!driveModeCompact) }
                                },
                                onResizeDriveMode = { size ->
                                    scope.launch { repository.setDriveModeSize(size) }
                                },
                                onLaunchApp = ::launchPackage,
                                onOpenLibrary = { screen = Screen.LIBRARY },
                                onLaunchGame = ::launchGame,
                                onLongPressEmpty = {
                                    // Long-press background: pages overview
                                    // where pages exist; scroll-down keeps
                                    // the old add-widget behavior.
                                    if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN) {
                                        addWidgetPickerOpen = true
                                    } else {
                                        overlayUi.pagesOverviewOpen = true
                                    }
                                },
                                gameArtwork = gameArtwork,
                                gameHeroArtwork = gameHeroArtwork, // v0.2.3, bug 41
                                gameIconArtwork = gameIconArtwork,
                                gameArtworkFit = gameArtworkFit,
                                onRetargetHero = { overlayUi.retargetHeroWidget = it },
                                onOpenQuickSettings = { context.startActivity(android.content.Intent(context, com.overclocked.launcher.controlcenter.ControlCenterActivity::class.java)) },
                                quickSettingsToggles = quickSettingsToggles,
                                bottomClearance = dockClearance,
                                dockHidden = !dockVisible,
                                onStatToWidget = ::statToWidget,
                                onWidgetEscapeAbove = ::widgetEscapeAbove,
                                // v0.2.3, bug 46: floating add-widget button.
                                onAddWidget = { addWidgetPickerOpen = true },
                                dockPosition = dockPosition,
                                onFloatingButtonFocused = { focusedHomeItem = null },
                                onFocusedItem = { item ->
                                    // Fix round (Note 12): focus-loss
                                    // reports clear the held item only
                                    // when they still name it, so a late
                                    // loss can never erase a newer gain
                                    // and X never targets a stale tile.
                                    val lostId = item?.widgetId
                                        ?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                        ?.removePrefix(FOCUS_LOST_PREFIX)
                                    if (lostId != null) {
                                        if (focusedHomeItem?.widgetId == lostId) {
                                            focusedHomeItem = null
                                        }
                                    } else {
                                        focusedHomeItem = item
                                        // Bug 17: remember the origin
                                        // tile across tab swaps.
                                        item?.widgetId?.let { lastHomeTileId = it }
                                    }
                                },
                                onOpenWidgetDetail = { overlayUi.detailWidgetId = it.id },
                                quickTogglesPickerTick = quickTogglesPickerTick,
                                // Note 10: ONLY the current page
                                // attaches the shared content focus
                                // requester. The pager composes
                                // neighboring pages too; one
                                // requester on several pages' focus
                                // groups meant a request could hit a
                                // disposing node (crash) or land on
                                // the wrong page (focus desync).
                                // Bug 17: scroll-right's canvas is
                                // one content group (homePage 0)
                                // while currentHomePage tracks the
                                // visible slice — attach the
                                // requester for the canvas too, or
                                // the dock rescue requests an
                                // unattached requester past slice 1.
                                contentFocusRequester = if (continuousCanvas || homePage == currentHomePage) {
                                    homeContentFocusRequester
                                } else null,
                                restoreTileId = lastHomeTileId,
                                // R3 hotfix: per-page primary
                                // entry claim + grid
                                // directional handler.
                                onRegisterEntryClaim = { claim ->
                                    if (claim == null) homeEntryClaims.remove(homePage)
                                    else homeEntryClaims[homePage] = claim
                                },
                                onRegisterDirectionHandler = { handler ->
                                    if (handler == null) homeDirectionHandlers.remove(homePage)
                                    else homeDirectionHandlers[homePage] = handler
                                },
                                onRegisterEditFallback = { fallback ->
                                    if (fallback == null) homeEditFallbacks.remove(homePage)
                                    else homeEditFallbacks[homePage] = fallback
                                },
                                // Pages / Scroll right: fixed-height
                                // page, no vertical scrolling.
                                verticalScrollEnabled = homeLayoutMode == HomeLayoutMode.SCROLL_DOWN,
                                externalVerticalScrollState = if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN) {
                                    homeVerticalScroll
                                } else null,
                                gridColumns = if (continuousCanvas) canvasCols else HOME_GRID_COLUMNS,
                                canvasWidth = if (continuousCanvas) canvasWidthDp else null,
                                carriedTileIds = carriedTileIds,
                                onStepPage = if (!continuousCanvas && homeLayoutMode == HomeLayoutMode.PAGES) {
                                    { step, currentRow, spanCols, spanRows, maxRowCount ->
                                        val curCarry = crossPageCarry
                                        val activeWidget = pickedUpWidgetId?.let { id -> homeWidgets.firstOrNull { it.id == id } }
                                        val activePinned = pickedUpPinned?.let { pkg -> pinnedItems.firstOrNull { it.packageName == pkg } }
                                        if (activeWidget != null || activePinned != null) {
                                            val currentLogicalPage = curCarry?.page ?: homePage
                                            val targetPage = currentLogicalPage + step
                                            if (targetPage >= 0) {
                                                val originPage = curCarry?.originPage ?: homePage
                                                val targetCol = if (step > 0) 0 else (HOME_GRID_COLUMNS - spanCols).coerceAtLeast(0)
                                                val maxRowBound = if (maxRowCount == Int.MAX_VALUE) Int.MAX_VALUE else (maxRowCount - spanRows).coerceAtLeast(0)
                                                val targetRow = currentRow.coerceIn(0, maxRowBound)
                                                val autoCreated = if (targetPage >= homePages.size) {
                                                    scope.launch { repository.addHomePage(HomePageKind.BLANK) }
                                                    curCarry?.autoCreatedPageIndex ?: targetPage
                                                } else {
                                                    curCarry?.autoCreatedPageIndex
                                                }
                                                crossPageCarry = CrossPageCarry(
                                                    widgetId = activeWidget?.id,
                                                    pinnedPackage = activePinned?.packageName,
                                                    originPage = originPage,
                                                    page = targetPage,
                                                    col = targetCol,
                                                    row = targetRow,
                                                    autoCreatedPageIndex = autoCreated,
                                                    committed = false
                                                )
                                                RiftEditFocus.log("pages carry step=$step $currentLogicalPage->$targetPage col=$targetCol row=$targetRow")
                                                currentHomePage = targetPage
                                            }
                                        }
                                    }
                                } else null,
                                onHorizontalMoveTarget = if (continuousCanvas) {
                                    { leftPx, rightPx, seq ->
                                        continuousHorizontalTarget = Triple(leftPx, rightPx, seq)
                                    }
                                } else null,
                                modifier = Modifier.fillMaxSize()
                            )
                            }
                            DisposableEffect(Unit) {
                                onDispose { homeContentHasFocus = false }
                            }
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onFocusChanged { homeContentHasFocus = it.hasFocus }
                            ) {
                                SideEffect {
                                    homeViewportWidthDp = maxWidth.value
                                    homeViewportHeightDp = maxHeight.value
                                }
                                if (themeFullLayout && (riftTheme.baseId == "cyber" || riftTheme.id == "cyber" || riftTheme.baseId == "aero" || riftTheme.id == "aero")) {
                                    // The full layout shell is drawn above the tabs.
                                    Box(Modifier.fillMaxSize())
                                } else HomePagesHost(
                                    mode = homeLayoutMode,
                                    pages = homePages,
                                    currentPage = currentHomePage,
                                    onPageChange = {
                                        // Bug 8: every page write
                                        // carries its writer tag.
                                        RiftEditFocus.log("pages write settled->$it")
                                        currentHomePage = it
                                    },
                                    editing = homeEditing,
                                    // R3 hotfix: the pager
                                    // delegates directional
                                    // presses to the settled
                                    // page's arithmetic grid
                                    // handler before spatial
                                    // search / edge-flip.
                                    pageDirectionHandler = { page, dir ->
                                        homeDirectionHandlers[page]?.invoke(dir) == true
                                    },
                                    onAddPage = ::addHomePage,
                                    onDeletePage = { index -> overlayUi.deletePageConfirm = index },
                                    horizontalMoveTarget = continuousHorizontalTarget,
                                    isPickupActive = pickedUpWidgetId != null || pickedUpPinned != null || pickedUpStat != null || pickedUpDriveMode,
                                    modifier = Modifier.fillMaxSize(),
                                    pageContent = homeScreenContent,
                                    continuousContent = { homeScreenContent(0) }
                                )
                                // ReFORGE physical app tile (Jan 1): sits on
                                // Home like an app, opens the internal
                                // full-screen hub. Not a separate APK.
                                if (!homeEditing) {
                                    com.overclocked.launcher.ui.components.ReforgeHomeTile(
                                        onOpen = { screen = Screen.REFORGE },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 28.dp, bottom = dockClearance + 16.dp)
                                    )
                                }
                            }
                        }
                        // Library host. New library features belong in this branch or a Library section file.
                        Screen.LIBRARY -> if (fullLayoutShell) Box(Modifier.fillMaxSize()) else CompositionLocalProvider(LocalTileAlpha provides tileOpacity) {
                            // Bug 3/17: library content focus group
                            // (entry seeding + dock Up-rescue target).
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(libraryContentFocusRequester)
                                    .focusGroup()
                                    .onFocusChanged { libraryContentHasFocus = it.hasFocus }
                            ) {
                            LibraryScreen(
                            onRegisterEntryClaim = { claim ->
                                if (claim == null) screenEntryClaims.remove(Screen.LIBRARY)
                                else screenEntryClaims[Screen.LIBRARY] = claim
                            },
                            yPressRequests = yPressRequests.collectAsState().value,
                            onModalFocusChanged = { overlayUi.libraryModalOpen = it },
                            games = visibleGames,
                            milestoneStates = milestoneStates,
                            milestoneCapturesCount = capturesCount,
                            milestoneComebackGames = milestoneComebackGames,
                            milestoneTrackingStartMs = milestoneTrackingStartMs,
                            onRequestCapturesAccess = {
                                capturesPermissionLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.READ_MEDIA_IMAGES,
                                        android.Manifest.permission.READ_MEDIA_VIDEO,
                                    )
                                )
                            },
                            romFolders = romFolders,
                            parentRomFolder = parentRomFolder,
                            romStorageWaiting = romStorageWaiting,
                            parentMatchedSystems = parentMatchedSystems,
                            emulatorChoices = emulatorChoices,
                            consoleDefaultEmulators = consoleDefaultEmulators,
                            consoleDriveModes = consoleDriveModes,
                            gridColumns = gamesGridColumns,
                            playtime = playtime,
                            hiddenGames = hiddenGames,
                            onPickFolder = ::pickFolder,
                            onUnlinkFolder = { system, uri ->
                                scope.launch {
                                    repository.removeRomFolder(system, uri)
                                    doRescan()
                                }
                            },
                            onPickParentFolder = { parentFolderPicker.launch(null) },
                            onUnlinkParentFolder = {
                                scope.launch {
                                    repository.removeParentRomFolder()
                                    doRescan()
                                }
                            },
                            onLaunchGame = ::launchGame,
                            externalDetailGame = homeDetailRequest,
                            onExternalDetailConsumed = { homeDetailRequest = null },
                            externalConsole = fullLayoutConsole,
                            onExternalConsoleConsumed = { fullLayoutConsole = null },
                            onChangeEmulator = { game -> overlayUi.emulatorPickerGame = game },
                            onConsoleDefaultEmulatorSelected = { system, emulator ->
                                scope.launch { repository.setConsoleDefaultEmulator(system, emulator) }
                            },
                            onSwitch2DefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.DEFAULT_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorCleared = {
                                scope.launch {
                                    repository.clearConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                    )
                                }
                            },
                            onConsoleDriveModeSelected = { system, mode ->
                                scope.launch { repository.setConsoleDriveMode(system, mode) }
                            },
                            onPinGame = ::addGameWidget,
                            onHideGame = { game ->
                                scope.launch { repository.setGameHidden(game.id, true) }
                            },
                            onUnhideGame = { game ->
                                scope.launch { repository.setGameHidden(game.id, false) }
                            },
                            onOpenEmulatorInfo = ::openEmulatorInfo,
                            onOpenFileLocation = ::openGameFile,
                            onReportCompat = { game ->
                                scope.launch {
                                    com.overclocked.launcher.data.CompatReports.deviceAccessEnabled =
                                        repository.enhancedAccessEnabled.first()
                                }
                                com.overclocked.launcher.data.CompatReports.openManual(
                                    context,
                                    com.overclocked.launcher.data.CompatReports.Draft(
                                        gameId = game.id,
                                        game = game.title,
                                        platform = game.system.label,
                                        emulatorLabel = emulatorForGame(game),
                                        packageName = null,
                                        fileUri = game.fileUri,
                                        sessionMinutes = 0,
                                        fps = com.overclocked.launcher.data.SessionFpsRecorder.last(),
                                        manual = true,
                                    ),
                                    com.overclocked.launcher.data.Ochq.state.value.linked,
                                )
                            },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenDownloadsForConsole = { system ->
                                downloadsConsole = system
                                settingsInitialPage = "DOWNLOADS"
                                updatePageRequest++
                                screen = Screen.SETTINGS
                            },
                            onOpenAccounts = {
                                settingsInitialPage = "ACCOUNTS"
                                screen = Screen.SETTINGS
                            },
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            gameLogoArtwork = gameLogoArtwork,
                            gameSpineArtwork = gameSpineArtwork,
                            consoleArtwork = consoleArtwork,
                            droidDeckPackage = droidDeckPackage,
                            onOpenDroidDeck = ::openDroidDeck,
                            onAddPcGame = { overlayUi.addPcGameOpen = true },
                            onOpenMachlator = ::openMachlator,
                            droidDeckFolderLinked = droidDeckFolder != null,
                            onPickDroidDeckFolder = { droidDeckFolderPicker.launch(null) },
                            onRemovePcGame = { game -> scope.launch { repository.removeManualPcGame(game.id) } },
                            onChangeGameArtwork = ::pickGameArtwork,
                            onScrapeGameArtwork = ::scrapeGame,
                            onBrowseGameArtwork = { game ->
                                overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forGame(game)
                            },
                            onOpenGameArtworkFit = { game ->
                                overlayUi.fitEditorTarget = ArtworkFitTarget.forGame(
                                    game, gameArtwork[game.id],
                                    gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT
                                )
                            },
                            onSaveGameArtworkFit = { game, fit ->
                                scope.launch { repository.setGameArtworkFit(game.id, fit) }
                            },
                            onChangeConsoleArtwork = ::pickConsoleArtwork,
                            onScrapeConsoleArtwork = ::scrapeConsole,
                            onBrowseConsoleArtwork = { system ->
                                overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forConsole(system)
                            },
                            onOpenConsoleArtworkFit = { system ->
                                overlayUi.fitEditorTarget = ArtworkFitTarget.forConsole(
                                    system, consoleArtwork[system.name],
                                    consoleArtworkFit[system.name] ?: ArtworkFit.DEFAULT
                                )
                            },
                            gameArtworkFit = gameArtworkFit,
                            consoleArtworkFit = consoleArtworkFit,
                            onRemoveConsoleArtwork = { system ->
                                scope.launch { repository.setConsoleArtwork(system, null) }
                            },
                            labelPosition = consoleLabelPosition,
                            showGameCounts = showGameCounts,
                            consoleTileSpans = consoleTileSpans,
                            onConsoleTileSpanSelected = { system, span ->
                                scope.launch { repository.setConsoleTileSpan(system, span) }
                            },
                            consoleGamesLayout = consoleGamesLayout,
                            onConsoleGamesLayoutSelected = { layout ->
                                scope.launch { repository.setConsoleGamesLayout(layout) }
                            },
                            libraryViewMode = libraryViewMode,
                            onLibraryViewModeSelected = { mode ->
                                scope.launch { repository.setLibraryViewMode(mode) }
                            },
                            requestedSubTab = librarySubTabRequest,
                            onRequestedSubTabConsumed = { librarySubTabRequest = null },
                            onSubTabChanged = { librarySubTab = it },
                            onPlaylistsViewChanged = { libraryPlaylistsView = it },
                            detailBottomClearance = detailBottomClearance,
                            onCoverDetailOpenChanged = { libraryCoverDetailOpen = it },
                            onGameDetailOpenChanged = { overlayUi.libraryGameDetailOpen = it },
                            achievementsFocusGameId = achievementsFocusGameId,
                            onAchievementsFocusConsumed = { achievementsFocusGameId = null },
                            consoleGamesArtSize = consoleGamesArtSize,
                            onConsoleGamesArtSizeSelected = { size ->
                                scope.launch { repository.setConsoleGamesArtSize(size) }
                            },
                            // v0.4.5 (wave 1): Y detail menu, Milestones tab, playlists.
                            gameMetadata = gameMetadata,
                            installedApps = installedApps,
                            // B63: the Y detail menu's favorite star —
                            // games toggle the game flag, "app:" entries
                            // toggle the app flag (same DataStore sets
                            // the drawer and the Favorites widget use).
                            onToggleFavorite = { game ->
                                scope.launch {
                                    if (game.id.startsWith("app:")) {
                                        val pkg = game.id.removePrefix("app:")
                                        repository.setAppFavorite(pkg, pkg !in favoriteAppPackages)
                                    } else {
                                        repository.setGameFavorite(game.id, game.id !in favoriteGameIds)
                                    }
                                }
                            },
                            gameDriveModes = gameDriveModes,
                            gameFanModes = gameFanModes,
                            beatenGameIds = beatenGameIds,
                            playlists = playlists,
                            gameFirstSeen = gameFirstSeen,
                            onGameDriveModeSelected = { game, mode ->
                                scope.launch { repository.setGameDriveMode(game.id, mode) }
                            },
                            onGameFanModeSelected = { game, mode ->
                                scope.launch { repository.setGameFanMode(game.id, mode) }
                            },
                            onToggleGameBeaten = { game ->
                                scope.launch { repository.setGameBeaten(game.id, game.id !in beatenGameIds) }
                            },
                            onCreatePlaylist = { name ->
                                scope.launch { repository.addPlaylist(name) }
                            },
                            onCreatePlaylistWithGame = { name, game ->
                                scope.launch {
                                    val playlist = repository.addPlaylist(name)
                                    repository.addGameToPlaylist(playlist.id, game.id)
                                }
                            },
                            onRenamePlaylist = { playlist, name ->
                                scope.launch { repository.renamePlaylist(playlist.id, name) }
                            },
                            onDeletePlaylist = { playlist ->
                                scope.launch { repository.deletePlaylist(playlist.id) }
                            },
                            onAddGameToPlaylist = { playlistId, game ->
                                scope.launch { repository.addGameToPlaylist(playlistId, game.id) }
                            },
                            onRemoveGameFromPlaylist = { playlistId, game ->
                                scope.launch { repository.removeGameFromPlaylist(playlistId, game.id) }
                            },
                            onFetchGameMetadata = { game -> fetchMetadataFor(game, force = true) },
                            // B72 (Wave 2): hand edits from the full
                            // detail screen save straight back to the
                            // stored metadata (flagged user-edited, so
                            // a re-scrape never overwrites them).
                            onSaveGameMetadata = { game, metadata ->
                                scope.launch {
                                    repository.setGameMetadata(
                                        game.id,
                                        metadata.copy(userEdited = true)
                                    )
                                }
                            },
                            // Playlist V3: subscriber name for the magazine cover.
                            userName = userName,
                            bottomClearance = dockClearance
                            )
                            }
                        }
                        // Apps tab (v0.1.11): the drawer is a real tab
                        // now, not a bottom-sheet overlay — same
                        // content (A–Z, search, filters, real icons,
                        // long-press options), navigated to like the
                        // Games tab. Launching just launches; there
                        // is no sheet to dismiss any more.
                        // Layout A tile backs follow the tile
                        // transparency setting, like Home/Library.
                        Screen.APPS -> if (fullLayoutShell) Box(Modifier.fillMaxSize()) else CompositionLocalProvider(LocalTileAlpha provides tileOpacity) {
                            // Bug 17: apps content focus group.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(appsContentFocusRequester)
                                    .focusGroup()
                                    .onFocusChanged { appsContentHasFocus = it.hasFocus }
                            ) { AppDrawerTab(
                            onRegisterEntryClaim = { claim ->
                                if (claim == null) screenEntryClaims.remove(Screen.APPS)
                                else screenEntryClaims[Screen.APPS] = claim
                            },
                            apps = installedApps,
                            layout = drawerLayout,
                            onLayoutSelected = { layout ->
                                scope.launch { repository.setDrawerLayout(layout) }
                            },
                            controllerType = controllerType,
                            onLaunchApp = { app -> launchPackage(app.packageName) },
                            onPinApp = { app ->
                                // Round 2: Pin toggles — the sheet
                                // shows "Pinned to home" pressed.
                                scope.launch {
                                    if (pinnedItems.any { it.packageName == app.packageName }) {
                                        repository.unpinApp(app.packageName)
                                        Toast.makeText(context, "${app.label} unpinned from home", Toast.LENGTH_SHORT).show()
                                    } else {
                                        repository.pinApp(app)
                                        Toast.makeText(context, "${app.label} pinned to home", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            pinnedAppPackages = pinnedItems.map { it.packageName }.toSet(),
                            appGameOverrides = appGameOverrides,
                            onSetAppGame = { app, isGame ->
                                scope.launch { repository.setAppGameOverride(app.packageName, isGame) }
                            },
                            onSetCategory = { app, category ->
                                scope.launch { repository.setAppCategory(app.packageName, category) }
                            },
                            onAppInfo = { app -> openAppInfo(app.packageName) },
                            onUninstall = { app -> uninstallApp(app.packageName) },
                            onEditAppArtwork = { app -> overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forApp(app.label, app.packageName) },
                            onResetAppArtwork = { app ->
                                scope.launch { repository.setAppArtwork(app.packageName, null) }
                                Toast.makeText(context, "Icon reset", Toast.LENGTH_SHORT).show()
                            },
                            yPressRequests = if (screen == Screen.APPS) yPressRequests.collectAsState().value else 0,
                            xPressRequests = if (screen == Screen.APPS) xPressRequests.collectAsState().value else 0,
                            favoriteAppPackages = favoriteAppPackages,
                            onToggleFavoriteApp = { app ->
                                scope.launch { repository.setAppFavorite(app.packageName, app.packageName !in favoriteAppPackages) }
                            },
                            onEditAppMetadata = { app ->
                                scope.launch {
                                    val md = com.overclocked.launcher.data.MetadataFetcher.fetchMetadata(app.label)
                                    repository.setGameMetadata("app:${app.packageName}", md)
                                    Toast.makeText(context, "Metadata updated for ${app.label}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            bottomClearance = dockClearance
                        ) } }
                        // Settings host. New settings features belong in this branch or a Settings section file.
                        Screen.SETTINGS -> if (fullLayoutShell) Box(Modifier.fillMaxSize()) else Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .focusRequester(settingsContentFocusRequester)
                                .focusGroup()
                                .onFocusChanged { settingsContentHasFocus = it.hasFocus }
                        ) { androidx.compose.runtime.CompositionLocalProvider(
                            com.overclocked.launcher.ui.components.LocalOpenDownloadsForConsole provides { system ->
                                downloadsConsole = system
                                settingsInitialPage = "DOWNLOADS"
                                updatePageRequest++
                            },
                        ) { SettingsScreen(
                            onRegisterEntryClaim = { claim ->
                                if (claim == null) screenEntryClaims.remove(Screen.SETTINGS)
                                else screenEntryClaims[Screen.SETTINGS] = claim
                            },
                            restoreEntryOnReturn = settingsReturnFromSubScreen,
                            onRestoreEntryConsumed = { settingsReturnFromSubScreen = false },
                            // v0.1.12: no home-style picker — the
                            // styles are widgets now.
                            userName = userName,
                            onUserNameChanged = { name -> scope.launch { repository.setUserName(name) } },
                            uiScale = uiScale,
                            onUiScaleChanged = { scale -> scope.launch { repository.setUiScale(scale) } },
                            accentArgb = accentArgb,
                            onAccentChanged = { argb -> scope.launch { repository.setAccentArgb(argb) } },
                            dockSize = dockSize,
                            onDockSizeSelected = { size -> scope.launch { repository.setDockSize(size) } },
                            dockPosition = dockPosition,
                            onDockPositionSelected = { position ->
                                scope.launch { repository.setDockPosition(position) }
                            },
                            homeLayoutMode = homeLayoutMode,
                            onHomeLayoutModeSelected = { mode ->
                                scope.launch { repository.setHomeLayoutMode(mode) }
                            },
                            // v0.2.0, item 9: labels under the dock
                            // icons, on every dock size.
                            dockShowLabels = dockShowLabels,
                            onDockShowLabelsChanged = { show ->
                                scope.launch { repository.setDockShowLabels(show) }
                            },
                            // v0.2.0, item 8: battery display in the
                            // status bar.
                            batteryDisplay = batteryDisplay,
                            onBatteryDisplaySelected = { mode ->
                                scope.launch { repository.setBatteryDisplay(mode) }
                            },
                            dockAutoHide = dockAutoHide,
                            onDockAutoHideSelected = { value ->
                                scope.launch { repository.setDockAutoHide(value) }
                            },
                            clock24Hour = clock24Hour,
                            onClock24HourChanged = { enabled ->
                                scope.launch { repository.setClock24Hour(enabled) }
                            },
                            consoleDefaultEmulators = consoleDefaultEmulators,
                            onConsoleDefaultEmulatorSelected = { system, emulator ->
                                scope.launch { repository.setConsoleDefaultEmulator(system, emulator) }
                            },
                            onSwitch2DefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.DEFAULT_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorCleared = {
                                scope.launch {
                                    repository.clearConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                    )
                                }
                            },
                            consoleDriveModes = consoleDriveModes,
                            onConsoleDriveModeSelected = { system, mode ->
                                scope.launch { repository.setConsoleDriveMode(system, mode) }
                            },
                            consoleArtwork = consoleArtwork,
                            onChangeConsoleArtwork = ::pickConsoleArtwork,
                            onScrapeConsoleArtwork = ::scrapeConsole,
                            onRemoveConsoleArtwork = { system ->
                                scope.launch { repository.setConsoleArtwork(system, null) }
                            },
                            gridColumns = gamesGridColumns,
                            onGridColumnsSelected = { columns ->
                                scope.launch { repository.setGamesGridColumns(columns) }
                            },
                            consoleLabelPosition = consoleLabelPosition,
                            onConsoleLabelPositionSelected = { position ->
                                scope.launch { repository.setConsoleLabelPosition(position) }
                            },
                            showGameCounts = showGameCounts,
                            onShowGameCountsChanged = { shown ->
                                scope.launch { repository.setShowGameCounts(shown) }
                            },
                            homeBackground = homeBackground,
                            lockBackground = lockBackground,
                            onBuiltInBackgroundSelected = { bg ->
                                scope.launch { repository.setBuiltInBackground(bg) }
                            },
                            onPickBackgroundImage = ::pickBackgroundImage,
                            onRemoveCustomBackground = {
                                scope.launch { repository.clearCustomBackgroundImage() }
                            },
                            onPickBackgroundGif = ::pickBackgroundGif,
                            onRemoveBackgroundGif = {
                                scope.launch { repository.clearBackgroundGif() }
                            },
                            onStockBackgroundSelected = { assetUri, target ->
                                scope.launch { repository.setStockBackgroundGif(assetUri, target) }
                            },
                            quickSettingsToggles = quickSettingsToggles,
                            onQuickSettingsTogglesChanged = { toggles ->
                                scope.launch { repository.setQuickSettingsToggles(toggles) }
                            },
                            focusOutlineArgb = focusOutlineArgb,
                            onFocusOutlineColorChanged = { argb ->
                                scope.launch { repository.setFocusOutlineArgb(argb) }
                            },
                            installedApps = installedApps,
                            appGameOverrides = appGameOverrides,
                            onSetAppGame = { pkg, isGame ->
                                scope.launch { repository.setAppGameOverride(pkg, isGame) }
                            },
                            gamesWidgetStyle = gamesWidgetStyle,
                            onGamesWidgetStyleChanged = { st ->
                                scope.launch { repository.setGamesWidgetStyle(st) }
                            },
                            focusOutlineStyle = focusOutlineStyle,
                            onFocusOutlineStyleChanged = { style ->
                                scope.launch { repository.setFocusOutlineStyle(style) }
                            },
                            focusOutlineThickness = focusOutlineThickness,
                            onFocusOutlineThicknessChanged = { thickness ->
                                scope.launch { repository.setFocusOutlineThickness(thickness) }
                            },
                            dataFolderUri = dataFolderUri,
                            onDataFolderPicked = ::onDataFolderPicked,
                            steamGridDbKey = steamGridDbKey,
                            onSteamGridDbKeyChanged = ::onSteamGridDbKeyChanged,
                            keyValid = steamGridDbKeyValid,
                            onTestApiKey = ::testApiKey,
                            // B72 (Wave 2): the six metadata sources'
                            // optional logins/keys + metadata-only
                            // scrape-all (no SteamGridDB key needed).
                            metadataCreds = metadataCreds,
                            onMetadataCredsChanged = { creds ->
                                scope.launch { repository.setMetadataCredentials(creds) }
                            },
                            metadataScrapeStatus = metadataScrapeStatus,
                            metadataScraping = metadataScraping,
                            onScrapeAllMetadata = ::scrapeAllMetadata,
                            // v0.4.5/B48: token login — the QR lives in
                            // the L2 Steam tab and in the Settings Steam
                            // row's own dialog; the tab/dialog report
                            // the id + name, and sign-out clears the
                            // encrypted tokens plus the saved id/name.
                            steamId64 = steamId64,
                            // v0.4.5: show the Steam persona name, never the raw id.
                            steamDisplayName = steamDisplayName,
                            onSteamSignedIn = { id ->
                                scope.launch { repository.setSteamId64(id) }
                            },
                            onSteamSelfName = { name ->
                                scope.launch { repository.setSteamDisplayName(name) }
                            },
                            onSteamSignOut = {
                                com.overclocked.launcher.data.SteamAuth.clearTokens(context)
                                scope.launch {
                                    repository.setSteamId64("")
                                    repository.setSteamDisplayName("")
                                }
                            },
                            discordClientId = discordClientId,
                            onDiscordClientIdChanged = ::onDiscordClientIdChanged,
                            onOpenSetup = { overlayUi.setupOpen = true },
                            onOpenArtwork = {
                                artworkReturnTo = Screen.SETTINGS
                                screen = Screen.ARTWORK
                            },
                            lockScreenEnabled = lockScreenEnabled,
                            onLockScreenChanged = onLockScreenChanged,
                            toastOverlayEnabled = toastOverlayEnabled,
                            onToastOverlayChanged = onToastOverlayChanged,
                            lockScreenWidgets = lockScreenWidgets,
                            onLockScreenWidgetsChanged = { widgets ->
                                scope.launch { repository.setLockScreenWidgets(widgets) }
                            },
                            overlayGranted = overlayGranted,
                            notificationAccessGranted = notificationAccessGranted,
                            onOpenOverlaySettings = {
                                context.startActivity(
                                    Permissions.overlayPermissionIntent(context)
                                )
                            },
                            onOpenNotificationAccessSettings = {
                                context.startActivity(Permissions.notificationAccessIntent())
                            },
                            onOpenPlatforms = {
                                platformsReturnTo = Screen.SETTINGS
                                screen = Screen.PLATFORMS
                            },
                            dockOpacity = dockOpacity,
                            onDockOpacityChanged = { value ->
                                scope.launch { repository.setDockOpacity(value) }
                            },
                            tileOpacity = tileOpacity,
                            solidTiles = solidTiles,
                            onSolidTilesChanged = { scope.launch { repository.setSolidTiles(it) } },
                            reduceEffects = reduceEffects,
                            onReduceEffectsChanged = { scope.launch { repository.setReduceEffects(it) } },
                            showControllerHints = showControllerHints,
                            onShowControllerHintsChanged = { scope.launch { repository.setShowControllerHints(it) } },
                            onTileOpacityChanged = { value ->
                                scope.launch { repository.setTileOpacity(value) }
                            },
                            romFolders = romFolders,
                            parentRomFolder = parentRomFolder,
                            parentMatchedSystems = parentMatchedSystems,
                            games = visibleGames,
                            controllerType = controllerType,
                            onControllerTypeSelected = { type ->
                                scope.launch { repository.setControllerType(type) }
                            },
                            onPickFolder = ::pickFolder,
                            onUnlinkFolder = { system, uri ->
                                scope.launch {
                                    repository.removeRomFolder(system, uri)
                                    doRescan()
                                }
                            },
                            onPickParentFolder = { parentFolderPicker.launch(null) },
                            droidDeckFolder = droidDeckFolder,
                            droidDeckGameCount = importedPcGames.size,
                            onPickDroidDeckFolder = { droidDeckFolderPicker.launch(null) },
                            onUnlinkParentFolder = {
                                scope.launch {
                                    repository.removeParentRomFolder()
                                    doRescan()
                                }
                            },
                            onRescan = ::doRescan,
                            scanning = scanning,
                            bottomClearance = dockClearance,
                            repository = repository,
                            initialPage = settingsInitialPage,
                            downloadsConsole = downloadsConsole,
                            requestedPage = settingsInitialPage,
                            pageRequestCount = updatePageRequest,
                            updateAutoDownload = updateAutoDownload,
                            onUpdateAutoDownloadConsumed = { updateAutoDownload = false },
                            onUpdateAvailable = { tag, versionCode ->
                                overlayUi.updatePrompt = tag to versionCode
                            }
                        ) } }
                        Screen.ARTWORK -> ArtworkScreen(
                            games = visibleGames,
                            gameArtwork = gameArtwork,
                            consoleArtwork = consoleArtwork,
                            gameHeroArtwork = gameHeroArtwork, // v0.2.3, bug 41
                            gameLogoArtwork = gameLogoArtwork,
                            consoleHeroArtwork = consoleHeroArtwork,
                            consoleLogoArtwork = consoleLogoArtwork,
                            gameMetadata = gameMetadata,
                            outcomes = scrapeOutcomes,
                            scraping = scrapingArtwork,
                            scrapeProgress = scrapeProgress,
                            scrapeStatus = scrapeStatus,
                            keyValid = steamGridDbKeyValid,
                            keyBlank = steamGridDbKey.isBlank(),
                            scrapeRegion = scrapeRegion,
                            onScrapeRegionSelected = { region ->
                                scope.launch { repository.setScrapeRegion(region) }
                            },
                            availablePlatforms = GameSystem.romSystems.filter { system ->
                                romFolders[system.name].orEmpty().isNotEmpty() ||
                                    visibleGames.any { it.system == system }
                            },
                            scrapeTypesOff = scrapeTypesOff,
                            onScrapeTypesOffChanged = { off -> scope.launch { repository.setScrapeTypesOff(off) } },
                            selectedPlatforms = scrapePlatforms,
                            onSelectedPlatformsChanged = { platforms ->
                                scope.launch { repository.setScrapePlatforms(platforms) }
                            },
                            onScrapeAll = ::scrapeAllArtwork,
                            onScrapeGame = ::scrapeGame,
                            onScrapeConsole = ::scrapeConsole,
                            onPickGameArtwork = ::pickGameArtwork,
                            onPickConsoleArtwork = ::pickConsoleArtwork,
                            onBrowseGameArtwork = { game ->
                                overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forGame(game)
                            },
                            onBrowseConsoleArtwork = { system ->
                                overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forConsole(system)
                            },
                            onOpenGameArtworkFit = { game ->
                                overlayUi.fitEditorTarget = ArtworkFitTarget.forGame(
                                    game, gameArtwork[game.id],
                                    gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT
                                )
                            },
                            onOpenConsoleArtworkFit = { system ->
                                overlayUi.fitEditorTarget = ArtworkFitTarget.forConsole(
                                    system, consoleArtwork[system.name],
                                    consoleArtworkFit[system.name] ?: ArtworkFit.DEFAULT
                                )
                            },
                            gameArtworkFit = gameArtworkFit,
                            consoleArtworkFit = consoleArtworkFit,
                            onRemoveGameArtwork = { game ->
                                scope.launch { repository.setGameArtwork(game.id, null) }
                            },
                            onRemoveConsoleArtwork = { system ->
                                scope.launch { repository.setConsoleArtwork(system, null) }
                            },
                            onFetchMetadata = { game -> fetchMetadataFor(game, force = true) },
                            onClearDownloadedMedia = ::clearDownloadedArtwork,
                            cachedMediaCount = gameArtwork.values.count {
                                SteamGridDb.isDownloadedArtwork(it, dataFolderUri)
                            } + consoleArtwork.values.count {
                                SteamGridDb.isDownloadedArtwork(it, dataFolderUri)
                            },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onBack = { screen = artworkReturnTo },
                            bottomClearance = dockClearance
                        )
                        Screen.SOCIAL -> com.overclocked.launcher.ui.screens.SocialScreen(
                            accent = accent,
                            tab = socialTab,
                            onTabSelected = { socialTab = it },
                            onClose = { closeSocial() },
                            onLaunchSteamGame = { appId ->
                                val ddPkg = frontEndPackage("DroidDeck")
                                if (ddPkg == null) {
                                    Toast.makeText(context, "DroidDeck is not installed", Toast.LENGTH_LONG).show()
                                } else if (!launchDroidDeckGame(ddPkg, appId, "STEAM", "social:steam:$appId")) {
                                    launchPackage(ddPkg, trackAs = "social:steam:$appId")
                                }
                            },
                            onOpenSettings = {
                                closeSocial()
                                settingsInitialPage = "SOCIAL"
                                screen = Screen.SETTINGS
                            },
                            onOpenGamerCard = {
                                com.overclocked.launcher.controlcenter.CcPanelState.gamerCardOpen = true
                            },
                            onSteamSelfName = { name ->
                                scope.launch { repository.setSteamDisplayName(name) }
                            },
                            onSteamSignedIn = { id ->
                                scope.launch { repository.setSteamId64(id) }
                            },
                        )
                        Screen.PLATFORMS -> PlatformsScreen(
                            romFolders = romFolders,
                            parentRomFolder = parentRomFolder,
                            parentMatchedSystems = parentMatchedSystems,
                            parentMatchedFolders = parentMatchedFolders,
                            games = visibleGames,
                            onAddFolder = ::pickFolder,
                            onReplaceFolder = ::pickFolderToReplace,
                            onRemoveFolder = { system, uri ->
                                scope.launch {
                                    repository.removeRomFolder(system, uri)
                                    doRescan()
                                }
                            },
                            onOpenDroidDeck = ::openDroidDeck,
                            onOpenMachlator = ::openMachlator,
                            onBack = { screen = platformsReturnTo },
                            bottomClearance = dockClearance,
                            gameArtwork = gameArtwork,
                            consoleArtwork = consoleArtwork,
                            onScrapeConsole = ::scrapeConsole,
                            onRescan = ::doRescan,
                            scanning = scanning,
                            playtime = playtime,
                            onPickConsoleArtwork = ::pickConsoleArtwork,
                            onScrapeConsoleArtwork = ::scrapeConsole,
                            onRemoveConsoleArtwork = { system ->
                                scope.launch { repository.setConsoleArtwork(system, null) }
                            },
                            consoleDefaultEmulators = consoleDefaultEmulators,
                            consoleDriveModes = consoleDriveModes,
                            onConsoleDefaultEmulatorSelected = { system, emulator ->
                                scope.launch { repository.setConsoleDefaultEmulator(system, emulator) }
                            },
                            onSwitch2DefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.DEFAULT_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorSelected = { emulator ->
                                scope.launch {
                                    repository.setConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                        emulator,
                                    )
                                }
                            },
                            onSwitchBothDefaultEmulatorCleared = {
                                scope.launch {
                                    repository.clearConsoleDefaultEmulatorKey(
                                        com.overclocked.launcher.data.Switch2Support.BOTH_KEY,
                                    )
                                }
                            },
                            onConsoleDriveModeSelected = { system, mode ->
                                scope.launch { repository.setConsoleDriveMode(system, mode) }
                            },
                            installedApps = installedApps,
                            onReportCompat = { game ->
                                com.overclocked.launcher.data.CompatReports.openManual(
                                    context,
                                    com.overclocked.launcher.data.CompatReports.Draft(
                                        gameId = game.id,
                                        game = game.title,
                                        platform = game.system.label,
                                        emulatorLabel = emulatorForGame(game),
                                        packageName = null,
                                        fileUri = game.fileUri,
                                        sessionMinutes = 0,
                                        fps = com.overclocked.launcher.data.SessionFpsRecorder.last(),
                                        manual = true,
                                    ),
                                    com.overclocked.launcher.data.Ochq.state.value.linked,
                                )
                            },
                        )
                        Screen.REFORGE -> com.overclocked.launcher.ui.components.ReforgeScreen(
                            ctx = context,
                            onBack = { goHome() }
                        )
                    }
                    }
    }
