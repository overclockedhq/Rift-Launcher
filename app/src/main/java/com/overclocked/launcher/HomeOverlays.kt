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
 * Home overlays and panels, driven by LauncherOverlayUi.
 * New features belong in their own section composable, not in this file.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LauncherUi.HomeOverlays() {

            // Add-widgets picker (v0.1.3, item 3): the way back for
            // anything removed from the home screen. Opened from the
            // edit-mode bar, the "Add widget" card, or the controller's
            // top button (Y / Triangle / X, per the controller setting).
            // v0.2.3, bug 48: Y context menu over a focused item.
            // Round 2: the Home Y menu as the approved wide sheet.
            // One sheet for both Y entry points: over a focused
            // game/app the band carries that item's rows; over the
            // home itself it carries the focused widget's rows (or
            // nothing). Build / Layout / Pages sit below either way.
            val homeSheetTileCounts = homePages.indices.map { index ->
                homeWidgets.count { it.page == index } + pinnedItems.count { it.page == index }
            }
            val homeSheetSelectPage: (Int) -> Unit = { index ->
                if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN && index > 0) {
                    scope.launch { repository.setHomeLayoutMode(HomeLayoutMode.PAGES) }
                }
                RiftEditFocus.log("pages write sheetSelect->$index")
                currentHomePage = index
            }
            val homeSheetLayout: (HomeLayoutMode) -> Unit = { mode ->
                scope.launch { repository.setHomeLayoutMode(mode) }
                if (mode == HomeLayoutMode.SCROLL_DOWN) currentHomePage = 0
            }
            val homeSheetAddWidget: () -> Unit = {
                if (currentHomePage >= homePages.size) overlayUi.addPageDialogOpen = true
                else addWidgetPickerOpen = true
            }
            overlayUi.xMenuTarget?.let { target ->
                when (target) {
                    is XMenuTarget.Game -> GameXPanel(
                        game = target.game,
                        panelWidgetId = xMenuWidgetId,
                        homeWidgets = homeWidgets,
                        hiddenGameIds = hiddenGameIds,
                        favoriteGameIds = favoriteGameIds,
                        beatenGameIds = beatenGameIds,
                        playlists = playlists,
                        gameHomeLook = gameHomeLook,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        repository = repository,
                        homeLayoutMode = homeLayoutMode,
                        homeSheetLayout = homeSheetLayout,
                        homePages = homePages,
                        currentHomePage = currentHomePage,
                        homeSheetTileCounts = homeSheetTileCounts,
                        homeSheetSelectPage = homeSheetSelectPage,
                        homeSheetAddWidget = homeSheetAddWidget,
                        onLaunchGame = { launchGame(it) },
                        onOpenGameDetails = { game ->
                            overlayUi.xMenuTarget = null
                            homeDetailRequest = game
                            screen = Screen.LIBRARY
                        },
                        onEditArtwork = { overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forGame(it) },
                        onAddToPlaylist = { overlayUi.playlistPickerGame = it },
                        onRetargetHero = { overlayUi.retargetHeroWidget = it },
                        onDeletePage = { deleteHomePage(it) },
                        onAddPage = { addHomePage(it) },
                        onPagesOverview = { overlayUi.pagesOverviewOpen = true },
                        onEditHome = { homeEditing = true },
                        onDismiss = { overlayUi.xMenuTarget = null; xMenuWidgetId = null },
                        onPickUpWidget = { pickUpWidget(it) },
                        onRemoveWidget = { onRemoveWidget(it) },
                        onCurrentPageChange = { currentHomePage = it }
                    )
                    is XMenuTarget.App -> AppXPanel(
                        packageName = target.packageName,
                        panelWidgetId = xMenuWidgetId,
                        installedApps = installedApps,
                        appGameOverrides = appGameOverrides,
                        favoriteAppPackages = favoriteAppPackages,
                        homeWidgets = homeWidgets,
                        pinnedItems = pinnedItems,
                        appHomeLook = appHomeLook,
                        appArtwork = appArtwork,
                        appHeroArtwork = appHeroArtwork,
                        appLogoArtwork = appLogoArtwork,
                        repository = repository,
                        homeLayoutMode = homeLayoutMode,
                        homeSheetLayout = homeSheetLayout,
                        homePages = homePages,
                        currentHomePage = currentHomePage,
                        homeSheetTileCounts = homeSheetTileCounts,
                        homeSheetSelectPage = homeSheetSelectPage,
                        homeSheetAddWidget = homeSheetAddWidget,
                        onLaunchApp = { launchPackage(it) },
                        onChangeIcon = { label, pkg ->
                            overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forApp(label, pkg)
                        },
                        onDeletePage = { deleteHomePage(it) },
                        onAddPage = { addHomePage(it) },
                        onPagesOverview = { overlayUi.pagesOverviewOpen = true },
                        onEditHome = { homeEditing = true },
                        onDismiss = { overlayUi.xMenuTarget = null; xMenuWidgetId = null },
                        onPickUpWidget = { pickUpWidget(it) },
                        onPickUpPinned = { pickUpPinned(it) },
                        onRemoveWidget = { onRemoveWidget(it) },
                        onRemovePinned = { onRemovePinned(it) },
                        onCurrentPageChange = { currentHomePage = it }
                    )
                }
            }
            // Fix round (Note 12): the X panels for tiles that
            // are not flow widgets — a strip stat and the
            // Cluster Tune section card — in the same Home
            // Options glass pattern as the widget/game panels.
            overlayUi.xStatKey?.let { statKey ->
                StatXPanel(
                    statKey = statKey,
                    statSizes = statSizes,
                    repository = repository,
                    onOpenStatDetail = { overlayUi.statDetail = it },
                    onPickUpStat = { pickUpStat(it) },
                    onRemoveStat = { onRemoveStat(it) },
                    onDismiss = { overlayUi.xStatKey = null }
                )
            }
            if (overlayUi.xDriveModeOpen) {
                DriveModeXPanel(
                    driveModeCompact = driveModeCompact,
                    driveModeAtTop = driveModeAtTop,
                    repository = repository,
                    onRemoveDriveMode = { onRemoveDriveMode() },
                    onDismiss = { overlayUi.xDriveModeOpen = false }
                )
            }
            // v0.2.4: swipe in from the right edge opens the control center.
            // Note 19: while editing home, tile drags/resizes own the
            // right edge — the CC pull stands down (see EdgeZone).
            Box(Modifier.fillMaxSize()) { ControlCenterEdgeZone(gestureBlocked = homeEditing) }
            // Home layout & pages (Y over nothing, Y menu row, or the
            // edit-mode pill): layout mode, add a page, manage/delete
            // pages — from home, where Chris looks for it. Settings >
            // Customization keeps the same layout-mode control.
            HomeOptionsSheets(
                homeLayoutMenuOpen = overlayUi.homeLayoutMenuOpen,
                xWidgetPanelOpen = overlayUi.xWidgetPanelOpen,
                homeWidgets = homeWidgets,
                focusedHomeItem = focusedHomeItem,
                widgetFocusedItem = xWidgetPanelItem ?: focusedHomeItem,
                visibleGames = visibleGames,
                playtime = playtime,
                repository = repository,
                homeLayoutMode = homeLayoutMode,
                homeSheetLayout = homeSheetLayout,
                homePages = homePages,
                currentHomePage = currentHomePage,
                homeSheetTileCounts = homeSheetTileCounts,
                homeSheetSelectPage = homeSheetSelectPage,
                homeSheetAddWidget = homeSheetAddWidget,
                homeBackground = homeBackground,
                solidTiles = solidTiles,
                tileOpacity = tileOpacity,
                onRetargetAchievement = { retargetAchievementWidget = it },
                onEditUpNext = { editUpNextWidget = it },
                onQuickTogglesPicker = { quickTogglesPickerTick++ },
                onDeletePage = { deleteHomePage(it) },
                onAddPage = { addHomePage(it) },
                onPagesOverview = { overlayUi.pagesOverviewOpen = true },
                onEditHome = { homeEditing = true },
                onDismissHome = { overlayUi.homeLayoutMenuOpen = false },
                onDismissWidget = { overlayUi.xWidgetPanelOpen = false; xWidgetPanelItem = null },
                onPickUpWidget = { pickUpWidget(it) },
                onRemoveWidget = { onRemoveWidget(it) },
                onAddWidgetPicker = { addWidgetPickerOpen = true },
                onPickPhoto = { pickPhoto() },
                onCurrentPageChange = { currentHomePage = it },
                onRetargetHero = { overlayUi.retargetHeroWidget = it },
                onChangePhoto = { changePhoto(it) },
                onOpenStatDetail = { overlayUi.statDetail = it },
                onCheckUpdates = { checkUpdatesFromWidget() },
                onLaunchGame = { launchGame(it) },
                onOpenGameDetails = { game ->
                    overlayUi.xMenuTarget = null
                    homeDetailRequest = game
                    screen = Screen.LIBRARY
                },
                onEditGameArtwork = { overlayUi.artworkBrowserTarget = ArtworkBrowserTarget.forGame(it) },
                onLaunchApp = { launchPackage(it) },
                favoriteGameIds = favoriteGameIds,
                hiddenGameIds = hiddenGameIds,
                favoriteAppPackages = favoriteAppPackages,
                driveModeCompact = driveModeCompact,
                gamesWidgetStyle = gamesWidgetStyle,
                installedApps = installedApps,
                gameArtwork = gameArtwork,
                driveModeUi = driveModeUi,
                jumpBackInGame = jumpBackInGame,
                jumpBackInRanked = jumpBackInRanked,
            )
            // Home refresh (Dec 19): A-on-widget detail panel +
            // add-to-playlist picker. Extracted to
            // HomeDetailAndPlaylistSheets below: LauncherApp's
            // invoke method hit the JVM 64KB limit with these
            // sheets inline (preflight compile, Dec 19, 2026).
            HomeDetailAndPlaylistSheets(
                detailWidgetId = overlayUi.detailWidgetId,
                homeWidgets = homeWidgets,
                games = visibleGames,
                apps = installedApps,
                playtime = playtime,
                batterySamples = batterySamples,
                updateState = updateState,
                milestoneStates = milestoneStates,
                onDismissDetail = { overlayUi.detailWidgetId = null },
                onOpenLibrary = { screen = Screen.LIBRARY },
                onOpenStatDetail = { key ->
                    if (key == "games" || key == "battery") {
                        overlayUi.statDetailFromWidget = overlayUi.detailWidgetId != null
                        overlayUi.detailReturnId = overlayUi.detailWidgetId
                    }
                    overlayUi.statDetail = key
                },
                onOpenGamesLibrary = { nav ->
                    overlayUi.libraryNav = nav.copy(fromDetail = true)
                    overlayUi.statDetailFromWidget = overlayUi.detailWidgetId != null
                    overlayUi.detailReturnId = overlayUi.detailWidgetId
                    overlayUi.statDetail = "games"
                },
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                wallpaperPath = homeBackground.customImageUri ?: homeBackground.gifUri,
                gameSessions = overlayUi.finishedPlaySessions,
                hideDetail = overlayUi.statDetail != null,
                onCheckUpdates = { checkUpdatesFromWidget() },
                onOpenAchievements = { openAchievementsFromWidget(null) },
                onRequestMediaPermission = { requestMediaPermission() },
                onEditUpNext = { editUpNextWidget = it },
                onWidgetOptions = { widget ->
                    overlayUi.detailWidgetId = null
                    val item = com.overclocked.launcher.ui.components
                        .FocusedHomeItem(
                            widgetId = widget.id,
                            gameId = if (widget.type == HomeWidgetType.JUMP_BACK_IN) {
                                jumpBackInGame?.id
                            } else null
                        )
                    focusedHomeItem = item
                    xWidgetPanelItem = item
                    overlayUi.xWidgetPanelOpen = true
                },
                playlistPickerGame = overlayUi.playlistPickerGame,
                playlists = playlists,
                onPickPlaylist = { playlist ->
                    overlayUi.playlistPickerGame?.let { game ->
                        scope.launch {
                            repository.addGameToPlaylist(playlist.id, game.id)
                        }
                        Toast.makeText(
                            context,
                            "Added to ${playlist.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    overlayUi.playlistPickerGame = null
                },
                onCreatePlaylist = { name ->
                    overlayUi.playlistPickerGame?.let { game ->
                        scope.launch {
                            val created = repository.addPlaylist(name)
                            repository.addGameToPlaylist(created.id, game.id)
                        }
                        Toast.makeText(
                            context,
                            "Added to $name",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    overlayUi.playlistPickerGame = null
                },
                onDismissPlaylist = { overlayUi.playlistPickerGame = null }
            )
            if (overlayUi.addPageDialogOpen) {
                AddPageTemplateDialog(
                    onAddPage = { kind -> addHomePage(kind) },
                    onDismiss = { overlayUi.addPageDialogOpen = false }
                )
            }
            overlayUi.deletePageConfirm?.let { index ->
                val page = homePages.getOrNull(index)
                val tiles = homeWidgets.count { it.page == index } +
                    pinnedItems.count { it.page == index }
                if (page == null || index <= 0 || homePages.size <= 1) {
                    LaunchedEffect(index) { overlayUi.deletePageConfirm = null }
                } else if (tiles == 0) {
                    // Empty page: no confirm needed.
                    LaunchedEffect(index) {
                        deleteHomePage(index)
                        overlayUi.deletePageConfirm = null
                    }
                } else {
                    com.overclocked.launcher.ui.components.YContextMenu(
                        title = "Delete ${page.name}? $tiles tiles go too",
                        rows = listOf(
                            com.overclocked.launcher.ui.components.YMenuRow(
                                "Delete page", androidx.compose.material.icons.Icons.Filled.Close
                            ) { deleteHomePage(index) },
                            com.overclocked.launcher.ui.components.YMenuRow(
                                "Cancel", androidx.compose.material.icons.Icons.Filled.Edit
                            ) { }
                        ),
                        onDismiss = { overlayUi.deletePageConfirm = null }
                    )
                }
            }
            if (overlayUi.pagesOverviewOpen) {
                PagesOverviewDialog(
                    pages = homePages,
                    currentPage = currentHomePage,
                    tileCells = homePages.indices.map { index ->
                        homeWidgets.filter { it.page == index }
                            .map { it.gridCol to it.gridRow } +
                            pinnedItems.filter { it.page == index }
                                .map { it.gridCol to it.gridRow }
                    },
                    onSelectPage = { index ->
                        if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN && index > 0) {
                            scope.launch { repository.setHomeLayoutMode(HomeLayoutMode.PAGES) }
                        }
                        RiftEditFocus.log("pages write overview->$index")
                        currentHomePage = index
                    },
                    onDeletePage = { index -> overlayUi.deletePageConfirm = index },
                    onAddPage = { overlayUi.addPageDialogOpen = true },
                    onDismiss = { overlayUi.pagesOverviewOpen = false }
                )
            }
            // Re-pick which game an achievements widget shows (Y on
            // the tile -> Home -> Change achievements game).
            retargetAchievementWidget?.let { widget ->
                AchievementRetargetDialogHost(
                    widget = widget,
                    visibleGames = visibleGames,
                    repository = repository,
                    onDismiss = { retargetAchievementWidget = null }
                )
            }
            // Edit the up next queue (Y on the tile -> Home ->
            // Edit queue): toggle up to UP_NEXT_MAX_GAMES games,
            // Done saves the queue to the widget target. Same
            // dialog shape as the achievements re-pick above.
            editUpNextWidget?.let { widget ->
                UpNextEditDialogHost(
                    widget = widget,
                    visibleGames = visibleGames,
                    repository = repository,
                    onDismiss = { editUpNextWidget = null }
                )
            }
            if (addWidgetPickerOpen) {
                // Bug 8 (Dec 20): the picker targets the page
                // Chris opened it FROM, captured at open time.
                // Even if currentHomePage drifts while the
                // picker is up, placement lands on the captured
                // page — the round-trip can never retarget to
                // page 1.
                val pickerPage = remember(addWidgetPickerOpen) {
                    currentHomePage.coerceIn(0, (homePages.size - 1).coerceAtLeast(0))
                }
                RiftEditFocus.log("picker open: captured page=$pickerPage current=$currentHomePage")
                val pickerConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
                val pickerMetrics = homeGridMetrics(
                    viewportWidthDp = if (homeViewportWidthDp > 0f) homeViewportWidthDp
                        else pickerConfiguration.screenWidthDp.toFloat() / uiScale.coerceAtLeast(0.1f),
                    viewportHeightDp = if (homeViewportHeightDp > 0f) homeViewportHeightDp
                        else pickerConfiguration.screenHeightDp.toFloat() / uiScale.coerceAtLeast(0.1f),
                    statsStripVisible = statsStripVisible &&
                        (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT || pickerPage == 0),
                    statSizes = statSizes,
                    hiddenStats = hiddenStats,
                    statOrder = statOrder,
                    driveModeVisible = driveModeVisible &&
                        (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT || pickerPage == 0),
                    driveModeAtTop = driveModeAtTop,
                    driveModeSize = driveModeSize,
                    bottomClearanceDp = dockClearance.value,
                    dockHidden = !dockVisible,
                    // Bug 12: preview cell = placed cell.
                    fixedHeight = homeLayoutMode != HomeLayoutMode.SCROLL_DOWN
                )
                AddWidgetPickerSheet(
                    games = visibleGames,
                    apps = installedApps,
                    // Placement preview shows the page being edited
                    // (0.5.5 pages): its tiles only, strip/drive card
                    // only where they actually render (page 1). The
                    // add-a-page ghost index clamps to the last real
                    // page so the preview never edits a phantom page.
                    // Scroll right: the picker previews the whole
                    // continuous canvas (global columns), not one
                    // page slice.
                    widgets = if (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT) {
                        homeWidgets.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                    } else homeWidgets.filter {
                        it.page == pickerPage
                    },
                    pinnedItems = if (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT) {
                        pinnedItems.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                    } else pinnedItems.filter {
                        it.page == pickerPage
                    },
                    layoutMode = homeLayoutMode,
                    pageIndex = pickerPage,
                    pageCount = homePages.size.coerceAtLeast(1),
                    pageName = homePages.getOrNull(pickerPage)?.name ?: "Home",
                    statsStripVisible = statsStripVisible &&
                        (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT || pickerPage == 0),
                    pageRowCapacity = pickerMetrics.rowCapacity,
                    homeGridMetrics = pickerMetrics,
                    hiddenStats = hiddenStats,
                    statOrder = statOrder,
                    driveModeVisible = driveModeVisible &&
                        (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT || pickerPage == 0),
                    controllerType = controllerType,
                    playtime = playtime,
                    jumpBackInGame = jumpBackInGame,
                    driveModeUi = driveModeUi,
                    driveModeCompact = driveModeCompact,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    batterySamples = batterySamples,
                    updateState = updateState,
                    // Phase 6: the shared milestone evaluation,
                    // so the dual-source previews (Rift points,
                    // milestones Next unlock) show real numbers.
                    milestoneStates = milestoneStates,
                    homeBackground = homeBackground,
                    onBuiltInBackgroundSelected = { bg ->
                        scope.launch { repository.setBuiltInBackground(bg) }
                    },
                    onStockBackgroundSelected = { assetUri, target ->
                        scope.launch { repository.setStockBackgroundGif(assetUri, target) }
                    },
                    onAddClock = ::addClockWidget,
                    onPickPhoto = ::pickPhoto,
                    onAddGame = ::addGameWidget,
                    onAddHero = ::addHeroWidget,
                    onAddJumpBackIn = ::addJumpBackInWidget,
                    onAddFavorites = ::addFavoritesWidget,
                    onAddApp = ::addAppWidget,
                    onAddPlaytime = ::addPlaytimeWidget,
                    onAddQuickSettings = ::addQuickSettingsWidget,
                    // v0.3.1: stats and ClusterTune come back as free widgets
                    // at the bottom of the grid, not in a fixed top section.
                    // Round 2: the bundled Stats strip entry is
                    // retired; the rolling Games card adds on its
                    // own. The repository's flow dedup is per
                    // page, and the strip no longer blocks it.
                    onAddGames = { size, placement ->
                        scope.launch {
                            repository.addStatWidget(
                                "games", size,
                                placement.page.takeIf { it >= 0 } ?: currentHomePage,
                                placement
                            )
                        }
                    },
                    onAddStorageStat = { size, placement ->
                        scope.launch {
                            repository.addStatWidget(
                                "storage", size,
                                placement.page.takeIf { it >= 0 } ?: currentHomePage,
                                placement
                            )
                        }
                    },
                    onAddDriveModes = ::addDriveModesWidget,
                    onAddAchievementPoints = ::addAchievementPointsWidget,
                    onAddAchievementGame = ::addAchievementGameWidget,
                    onAddStorage = ::addStorageWidget,
                    onAddUpdates = ::addUpdatesWidget,
                    onAddBatteryForecast = ::addBatteryForecastWidget,
                    onAddTodaySession = ::addTodaySessionWidget,
                    onAddThermals = ::addThermalsWidget,
                    onAddQuickToggles = ::addQuickTogglesWidget,
                    onAddRecentCaptures = ::addRecentCapturesWidget,
                    onAddRaNextUnlock = ::addRaNextUnlockWidget,
                    onAddUpNext = ::addUpNextWidget,
                    onAddPickForMe = ::addPickForMeWidget,
                    onAddFreeThisWeek = ::addFreeThisWeekWidget,
                    onDismiss = { addWidgetPickerOpen = false }
                )
            }

            // First-run setup flow (v0.1.6): the guided permission
            // checklist. Overlays everything until Done — skipping an
            // item never blocks the launcher, it just stays not granted.
            if (overlayUi.setupOpen) {
                SetupScreen(
                    isFirstRun = !setupCompleted,
                    onDone = {
                        overlayUi.setupOpen = false
                        scope.launch {
                            // First-run completion counts as seeing Nexus
                            // in the wizard, so the update popup stays off.
                            if (!setupCompleted) repository.setNexusOnboardingShown()
                            repository.setSetupCompleted(true)
                        }
                    },
                    onRequestBluetoothPermission = ::requestBluetoothPermission,
                    onRequestHomeRole = ::requestHomeRole,
                    languageCode = languageCode,
                    onLanguageSelected = { code ->
                        scope.launch { repository.setLanguageCode(code) }
                    },
                    userName = userName,
                    onProfileNameChanged = { name ->
                        scope.launch { repository.setUserName(name) }
                    },
                    parentRomFolder = parentRomFolder,
                    parentMatchedSystems = parentMatchedSystems,
                    onPickParentFolder = { parentFolderPicker.launch(null) },
                    dataFolderUri = dataFolderUri,
                    onDataFolderPicked = ::onDataFolderPicked,
                    steamGridDbKey = steamGridDbKey,
                    onSteamGridDbKeyChanged = ::onSteamGridDbKeyChanged,
                    onTestApiKey = ::testApiKey,
                    // Scrapers step: same metadata credentials state
                    // Settings edits, so keys entered in setup are
                    // the keys Settings shows (and vice versa).
                    metadataCreds = metadataCreds,
                    onMetadataCredsChanged = { creds ->
                        scope.launch { repository.setMetadataCredentials(creds) }
                    },
                    scrapingArtwork = scrapingArtwork,
                    scrapeProgress = scrapeProgress,
                    onScrapeAll = ::scrapeAllArtwork,
                    // v0.2.0, items 10 + 11: overlay grant + lock
                    // screen toggle live in the setup permissions
                    // step now, with the PIN/fingerprint note.
                    overlayGranted = overlayGranted,
                    onOpenOverlaySettings = {
                        context.startActivity(
                            Permissions.overlayPermissionIntent(context)
                        )
                    },
                    lockScreenEnabled = lockScreenEnabled,
                    onLockScreenChanged = onLockScreenChanged
                )
            }

            // Removal confirmation (v0.1.3, item 6): the minus badge
            // never removes on tap alone — this dialog asks first.
            overlayUi.pendingRemoval?.let { removal ->
                AlertDialog(
                    onDismissRequest = { overlayUi.pendingRemoval = null },
                    title = {
                        Text(
                            "Remove ${removal.title}?",
                            style = OverclockedTypography.titleLarge,
                            color = OverclockedColors.TextPrimary
                        )
                    },
                    text = {
                        Text(
                            "Are you sure you want to remove?",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            overlayUi.pendingRemoval = null
                            removal.onConfirm()
                        }) {
                            Text("Remove", color = accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { overlayUi.pendingRemoval = null }) {
                            Text("Cancel", color = OverclockedColors.TextMuted)
                        }
                    },
                    containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
                )
            }

            // SteamGridDB key prompt (v0.1.5, item 19): scraping with no
            // key set asks the user to add one in Settings instead of
            // failing silently.
            if (overlayUi.needsApiKeyPrompt) {
                AlertDialog(
                    onDismissRequest = { overlayUi.needsApiKeyPrompt = false },
                    title = {
                        Text(
                            "SteamGridDB API key needed",
                            style = OverclockedTypography.titleLarge,
                            color = OverclockedColors.TextPrimary
                        )
                    },
                    text = {
                        Text(
                            "Add your free SteamGridDB API key in Settings to scrape game artwork.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            overlayUi.needsApiKeyPrompt = false
                            screen = Screen.SETTINGS
                        }) {
                            Text("Open Settings", color = accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { overlayUi.needsApiKeyPrompt = false }) {
                            Text("Cancel", color = OverclockedColors.TextMuted)
                        }
                    },
                    containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
                )
            }

            // Stat detail popups (v0.1.4): tapping a home-screen stat
            // tile opens its detail sheet — battery, storage, or the
            // flat all-games list. Back closes the popup first.
            BackHandler(enabled = overlayUi.statDetail != null) {
                val restore = overlayUi.detailReturnId
                overlayUi.statDetail = null
                overlayUi.libraryNav = com.overclocked.launcher.ui.components.LibraryNav()
                if (overlayUi.statDetailFromWidget && restore != null) {
                    overlayUi.detailWidgetId = restore
                }
                overlayUi.statDetailFromWidget = false
                overlayUi.detailReturnId = null
            }
            when (overlayUi.statDetail) {
                "battery" -> BatteryDetailSheet(
                    samples = batterySamples,
                    sessions = overlayUi.finishedPlaySessions,
                    onClose = {
                        val restore = overlayUi.detailReturnId
                        overlayUi.statDetail = null
                        if (overlayUi.statDetailFromWidget && restore != null) overlayUi.detailWidgetId = restore
                        overlayUi.statDetailFromWidget = false
                        overlayUi.detailReturnId = null
                    },
                    onOpenBatterySettings = {
                        openSystemSettings(
                            // There is no ACTION_BATTERY_SETTINGS in the
                            // SDK — the battery screen is the power-usage
                            // summary action on Intent.
                            Intent.ACTION_POWER_USAGE_SUMMARY,
                            "Battery settings"
                        )
                    },
                    onOpenBatterySaverSettings = {
                        openSystemSettings(
                            android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS,
                            "Battery Saver settings"
                        )
                    }
                )
                "storage" -> StorageDetailSheet(
                    onClose = { overlayUi.statDetail = null },
                    onOpenStorageSettings = {
                        openSystemSettings(
                            android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
                            "Storage settings"
                        )
                    }
                )
                "games" -> GamesDetailSheet(
                    games = visibleGames,
                    playtime = playtime,
                    emulatorLabelFor = ::emulatorForGame,
                    initialNav = overlayUi.libraryNav,
                    initialView = if (overlayUi.allGamesLibraryView == "list") {
                        com.overclocked.launcher.ui.components.LibraryViewMode.LIST
                    } else {
                        com.overclocked.launcher.ui.components.LibraryViewMode.GRID
                    },
                    onViewChanged = { mode ->
                        scope.launch {
                            repository.setAllGamesLibraryView(
                                if (mode == com.overclocked.launcher.ui.components.LibraryViewMode.LIST) "list" else "grid"
                            )
                        }
                    },
                    onClose = {
                        val restore = overlayUi.detailReturnId
                        overlayUi.statDetail = null
                        overlayUi.libraryNav = com.overclocked.launcher.ui.components.LibraryNav()
                        if (overlayUi.statDetailFromWidget && restore != null) overlayUi.detailWidgetId = restore
                        overlayUi.statDetailFromWidget = false
                        overlayUi.detailReturnId = null
                    },
                    onLaunchGame = ::launchGame,
                    onChangeEmulator = { game -> overlayUi.emulatorPickerGame = game },
                    onPinGame = ::addGameWidget,
                    onHideGame = { game ->
                        scope.launch { repository.setGameHidden(game.id, true) }
                    },
                    onOpenEmulatorInfo = ::openEmulatorInfo,
                    onOpenFileLocation = ::openGameFile,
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
                    gameArtwork = gameArtwork,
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
                    gameArtworkFit = gameArtworkFit,
                    gameHeroArtwork = gameHeroArtwork,
                    onSaveGameArtworkFit = { game, fit ->
                        scope.launch { repository.setGameArtworkFit(game.id, fit) }
                    },
                )
            }

            // Per-game emulator picker (v0.1.4): the "Change emulator"
            // step from a game's long-press menu. Tapping an emulator
            // makes it that game's remembered override; "Console
            // default" clears the override. The old tap → launch sheet
            // is gone — tapping a game launches it immediately.
            if (overlayUi.addPcGameOpen) {
                com.overclocked.launcher.ui.components.AddPcGameDialog(
                    frontEnd = consoleDefaultEmulators[GameSystem.PC.name] ?: GameSystem.PC.defaultEmulator,
                    onAdd = { title, appId -> scope.launch { repository.addManualPcGame(title, appId) } },
                    onDismiss = { overlayUi.addPcGameOpen = false }
                )
            }

            overlayUi.emulatorPickerGame?.let { game ->
                EmulatorPickerSheet(
                    game = game,
                    rememberedEmulator = emulatorChoices[game.id],
                    consoleDefaultEmulator = emulatorForGame(game.copy()).let { chosen ->
                        emulatorChoices[game.id] ?: chosen
                    },
                    gameDriveMode = gameDriveModes[game.id],
                    onEmulatorChosen = { emulator ->
                        scope.launch { repository.setEmulatorForGame(game.id, emulator) }
                    },
                    onUseConsoleDefault = {
                        scope.launch { repository.clearEmulatorForGame(game.id) }
                    },
                    onDriveModeChosen = { mode ->
                        scope.launch { repository.setGameDriveMode(game.id, mode) }
                    },
                    metadata = gameMetadata[game.id],
                    onFetchMetadata = { fetchMetadataFor(game, force = true) },
                    onDismiss = { overlayUi.emulatorPickerGame = null },
                    installedApps = installedApps,
                    onOpenDownloads = {
                        downloadsConsole = game.system
                        settingsInitialPage = "DOWNLOADS"
                        updatePageRequest++
                        screen = Screen.SETTINGS
                    },
                )
            }
    }
