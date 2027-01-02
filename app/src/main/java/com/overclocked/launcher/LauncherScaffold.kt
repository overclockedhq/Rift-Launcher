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
 * Launcher shell: back handling, tab host, dock, and overlays.
 * New features belong in their own section composable, not in this file.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LauncherUi.LauncherScaffold() {
            // Back in on-home edit mode exits edit mode (v0.1.3, item 6).
            BackHandler(enabled = homeEditing) { exitHomeEdit() }
            // Back from any other screen returns Home; back on Home stays put (launcher).
            BackHandler(enabled = !homeEditing && screen != Screen.HOME) {
                when {
                    fullLayoutSettingsDeep -> {
                        fullLayoutSettingsDeep = false
                        screen = Screen.SETTINGS
                    }
                    screen == Screen.ARTWORK -> screen = artworkReturnTo
                    screen == Screen.PLATFORMS -> screen = platformsReturnTo
                    screen == Screen.SOCIAL -> closeSocial()
                    else -> goHome()
                }
            }
            BackHandler(enabled = !homeEditing && screen == Screen.HOME) { /* stay */ }
            // Rift Resume: Back during the dive cancels it (before
            // the intent fires); after firing, Back is swallowed
            // until the game takes over.
            BackHandler(enabled = resumeUi.diveActive || resumeUi.diveCapturing) { cancelDive() }
            // Back closes the quick-settings panel first (v0.1.5, item 22).
            BackHandler(enabled = overlayUi.quickSettingsOpen) { overlayUi.quickSettingsOpen = false }

            // No Scaffold: the dock is a floating pill overlaid on the
            // content (v0.1.2), not a bottom bar reserving a full-width
            // strip. Screens run full-bleed underneath it and clear it
            // with bottomClearance inside their own scrollable content.
            val focusManager = LocalFocusManager.current
            var lastHomeVerticalMoveMs by remember { mutableStateOf(0L) }
            fun homeGridNavigationAllowed(): Boolean =
                screen == Screen.HOME &&
                    !homeEditing &&
                    homeContentHasFocus &&
                    !dockHasFocus &&
                    !overlayUi.quickSettingsOpen && !overlayUi.setupOpen && !addWidgetPickerOpen &&
                    overlayUi.statDetail == null && overlayUi.emulatorPickerGame == null && !overlayUi.ctShowOpen &&
                    overlayUi.artworkBrowserTarget == null && overlayUi.retargetHeroWidget == null && overlayUi.fitEditorTarget == null &&
                    !overlayUi.homeLayoutMenuOpen && !overlayUi.xWidgetPanelOpen && overlayUi.xMenuTarget == null &&
                    overlayUi.xStatKey == null && !overlayUi.xDriveModeOpen && overlayUi.detailWidgetId == null &&
                    overlayUi.playlistPickerGame == null && !overlayUi.pagesOverviewOpen && !overlayUi.addPageDialogOpen &&
                    overlayUi.deletePageConfirm == null && !socialPanelOpen
            fun tryHomeGridVertical(
                event: androidx.compose.ui.input.key.KeyEvent,
                dir: FocusDirection
            ): Boolean {
                if (!homeGridNavigationAllowed()) return false
                val nowMs = event.nativeKeyEvent.eventTime
                if (event.nativeKeyEvent.repeatCount > 0 && nowMs - lastHomeVerticalMoveMs < 110L) {
                    return true
                }
                lastHomeVerticalMoveMs = nowMs
                val handlerPage = if (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT) 0 else currentHomePage
                return homeDirectionHandlers[handlerPage]?.invoke(dir) == true
            }
            // Rift Resume: the dive overlay must live OUTSIDE
            // the camera-scaled layer below — inside it, the
            // layer transform applied a second time to the
            // overlay's own camera math and threw the opening
            // off-center (Chris's Dec 14 video). This outer Box
            // holds the scaled surface and, after it, the
            // overlay sibling in the same local coordinates.
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { resumeUi.overlayOffset = it.positionInRoot() }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Rift Resume: Through the Tear camera — the
                    // whole home surface pushes into the tapped
                    // artwork's center (draw-phase transform, so
                    // the dive never recomposes the tree). The
                    // overlay draws the opening on top.
                    .graphicsLayer {
                        val ms = resumeUi.diveElapsedMs
                        if (resumeUi.diveActive && ms > 0f && !resumeUi.diveReduced) {
                            val rootW = resumeUi.rootSize.width.toFloat()
                            if (rootW > 0f) {
                                val h = com.overclocked.launcher.ui.components.ResumeLaunch.phase(
                                    ms, 0f, 420f, com.overclocked.launcher.ui.components.ResumeLaunch.Split,
                                )
                                transformOrigin = TransformOrigin.Center
                                val s = 1f - 0.035f * h
                                scaleX = s
                                scaleY = s
                                translationX = 0f
                                translationY = 0f
                                renderEffect = diveBlurEffect(2f * h * rootW / 1920f)
                            }
                        }
                    }
                    .onGloballyPositioned {
                        resumeUi.rootSize = it.size
                        resumeUi.rootOffset = it.positionInRoot()
                    }
                    // Dock auto-hide (v0.1.5, item 1): any touch anywhere
                    // resets the idle timer. Events are only observed,
                    // never consumed, so children still receive them.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press) {
                                    pokeDock()
                                    // Dual screen: a tap on the main display gives it controller focus
                                    // (moved here from DualFocusFrame, which blocked home touches).
                                    val dualBus = com.overclocked.launcher.data.DualScreenBus
                                    if (dualBus.active.value) dualBus.setFocusBottom(false)
                                }
                            }
                        }
                    }
                    // Minimized-strip stick restore (v0.1.7, item 6):
                    // when the dock is hidden, a stick-down is first
                    // offered to normal traversal; only when traversal
                    // has nowhere further down to go does the strip
                    // take focus and restore the dock. A stick-down
                    // anywhere else (mid-screen) never pops the dock
                    // back. Skipped while any overlay owns focus.
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        // Stick-down arrives as a DPAD_DOWN key event.
                        if (event.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) return@onPreviewKeyEvent false
                        // 0.5.6 item 1: edit mode owns D-pad Down (grid
                        // navigation). This interceptor runs in the
                        // preview phase, BEFORE the edit frame sees the
                        // key, and its spatial moveFocus / strip
                        // fallback yanked focus out of the edit grid
                        // whenever the dock was auto-hidden — the
                        // "focus drops after moving a widget, pressing
                        // Down" bug. Stand down while editing (the
                        // third interceptor already did).
                        if (homeEditing) {
                            RiftEditFocus.log("root Down interceptor stands down (editing)")
                            return@onPreviewKeyEvent false
                        }
                        if (dockVisible || dockAutoHide == DockAutoHide.OFF) return@onPreviewKeyEvent false
                        if (overlayUi.libraryModalOpen) return@onPreviewKeyEvent false
                        if (overlayUi.quickSettingsOpen || overlayUi.setupOpen || addWidgetPickerOpen) return@onPreviewKeyEvent false
                        if (overlayUi.statDetail != null || overlayUi.emulatorPickerGame != null || overlayUi.ctShowOpen) return@onPreviewKeyEvent false
                        if (overlayUi.artworkBrowserTarget != null || overlayUi.retargetHeroWidget != null || overlayUi.fitEditorTarget != null) return@onPreviewKeyEvent false
                        if (tryHomeGridVertical(event, FocusDirection.Down)) return@onPreviewKeyEvent true
                        // We perform the move ourselves and consume the
                        // key, so the default traversal does not move
                        // a second stop for the same press.
                        if (!focusManager.moveFocus(FocusDirection.Down)) {
                            restoreDockFocusHome = true
                            runCatching { stripFocusRequester.requestFocus() }
                        }
                        true
                    }
                    // Stick-up from the dock (v0.1.8, item 1): the
                    // mirror of the Down interceptor. Normal traversal
                    // runs first; only when it finds nowhere up to go
                    // — the dead end Chris hit on home — do we step
                    // in, and only when focus is actually on the dock
                    // (or lost entirely): anchor on the Home dock item
                    // and try up once more, so one stick-up always
                    // returns to home content. When focus is in the
                    // content and Up fails, that is the genuine top
                    // of the screen — focus stays put, as it should.
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (event.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_DPAD_UP) return@onPreviewKeyEvent false
                        // 0.5.6 item 1: same edit-mode stand-down as
                        // the Down interceptor — Up in edit mode is
                        // grid navigation (top row -> edit chrome),
                        // never dock rescue.
                        if (homeEditing) {
                            RiftEditFocus.log("root Up interceptor stands down (editing)")
                            return@onPreviewKeyEvent false
                        }
                        if (tryHomeGridVertical(event, FocusDirection.Up)) return@onPreviewKeyEvent true
                        // Bug 17: Settings gets the dock rescue too.
                        if (screen != Screen.HOME && screen != Screen.LIBRARY && screen != Screen.APPS && screen != Screen.SETTINGS) return@onPreviewKeyEvent false
                        // Bug 19: a library modal owns focus —
                        // the rescue must not pull focus out of
                        // its trap.
                        if (overlayUi.libraryModalOpen) return@onPreviewKeyEvent false
                        if (!dockVisible) return@onPreviewKeyEvent false
                        if (overlayUi.quickSettingsOpen || overlayUi.setupOpen || addWidgetPickerOpen) return@onPreviewKeyEvent false
                        if (overlayUi.statDetail != null || overlayUi.emulatorPickerGame != null || overlayUi.ctShowOpen) return@onPreviewKeyEvent false
                        if (overlayUi.artworkBrowserTarget != null || overlayUi.retargetHeroWidget != null || overlayUi.fitEditorTarget != null) return@onPreviewKeyEvent false
                        if (focusManager.moveFocus(FocusDirection.Up)) return@onPreviewKeyEvent true
                        // Bug 3 (Dec 20): the rescue below used to
                        // request the content group only on HOME,
                        // so in the console/library view focus
                        // stuck in the dock — spatial search up
                        // from the dock found no console and every
                        // retry re-ran the same failing search
                        // (from the leftmost Home item, the worst
                        // beam origin). The rescue now covers
                        // every dock screen and goes straight to
                        // the deterministic target: when search
                        // fails and focus is on the dock (or
                        // lost), request the current screen's
                        // content group directly — no re-anchor,
                        // no second search. When focus is
                        // genuinely at the top of the content, Up
                        // correctly does nothing.
                        val contentHasFocus = when (screen) {
                            Screen.HOME -> homeContentHasFocus
                            Screen.LIBRARY -> libraryContentHasFocus
                            Screen.APPS -> appsContentHasFocus
                            Screen.SETTINGS -> settingsContentHasFocus
                            else -> homeContentHasFocus
                        }
                        if (dockHasFocus || !contentHasFocus) {
                            val landed = when (screen) {
                                Screen.HOME -> claimHomeEntry(currentHomePage)
                                Screen.LIBRARY, Screen.APPS, Screen.SETTINGS ->
                                    screenEntryClaims[screen]?.invoke() == true ||
                                        when (screen) {
                                            Screen.LIBRARY -> libraryContentFocusRequester
                                            Screen.APPS -> appsContentFocusRequester
                                            Screen.SETTINGS -> settingsContentFocusRequester
                                            else -> null
                                        }?.let { runCatching { it.requestFocus(); true }.getOrDefault(false) } == true
                                else -> false
                            }
                            RiftEditFocus.log(
                                "dock up-rescue screen=$screen dockFocus=$dockHasFocus contentReq=$landed"
                            )
                            if (!landed) {
                                runCatching { homeFocusRequester.requestFocus() }
                            }
                            return@onPreviewKeyEvent true
                        }
                        false
                    }
                    // Stick-down into the dock: the mirror rescue.
                    // Normal traversal runs first; only when it
                    // finds nowhere down to go while focus is in
                    // the content — the same sparse-grid dead end
                    // in reverse — do we step in and land focus
                    // on the Home dock item, so the dock is always
                    // reachable by stick. Edit mode is excluded:
                    // down there is tile navigation, not tab
                    // navigation.
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (event.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) return@onPreviewKeyEvent false
                        if (screen != Screen.HOME && screen != Screen.LIBRARY && screen != Screen.APPS) return@onPreviewKeyEvent false
                        // Bug 19 (Dec 20): this rescue ran before
                        // the Cover Flow detail's own handler
                        // (preview pass is top-down), so Down at
                        // the metadata bottom stole focus to the
                        // dock instead of scrolling — and Y went
                        // dead. Stand down while a library modal
                        // owns focus; its handler scrolls.
                        if (overlayUi.libraryModalOpen) return@onPreviewKeyEvent false
                        if (!dockVisible || homeEditing) return@onPreviewKeyEvent false
                        if (overlayUi.quickSettingsOpen || overlayUi.setupOpen || addWidgetPickerOpen) return@onPreviewKeyEvent false
                        if (overlayUi.statDetail != null || overlayUi.emulatorPickerGame != null || overlayUi.ctShowOpen) return@onPreviewKeyEvent false
                        if (overlayUi.artworkBrowserTarget != null || overlayUi.retargetHeroWidget != null || overlayUi.fitEditorTarget != null) return@onPreviewKeyEvent false
                        // Bug 17: the down-rescue keys off the
                        // CURRENT screen's content focus, not
                        // home's — on Library/Apps the home flag
                        // is always false, so this rescue never
                        // fired there.
                        val contentHasFocus = when (screen) {
                            Screen.HOME -> homeContentHasFocus
                            Screen.LIBRARY -> libraryContentHasFocus
                            Screen.APPS -> appsContentHasFocus
                            else -> homeContentHasFocus
                        }
                        if (!contentHasFocus || dockHasFocus) return@onPreviewKeyEvent false
                        if (tryHomeGridVertical(event, FocusDirection.Down)) return@onPreviewKeyEvent true
                        if (focusManager.moveFocus(FocusDirection.Down)) return@onPreviewKeyEvent true
                        runCatching { homeFocusRequester.requestFocus() }
                        true
                    }
                    // Signature toast A/B (0.5.6): while a Blade First
                    // toast sits in its hold phase, A opens its
                    // target and B dismisses it. The toast never
                    // takes focus; this preview interceptor is the
                    // only place the keys are claimed, and from arrival
                    // (RiftToastBus.actionable, set immediately by
                    // the interactive host) so one A press acts on
                    // the Blade and B always dismisses in-app.
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent false
                        val actionable = RiftToastBus.actionable.value
                            ?: return@onPreviewKeyEvent false
                        when (event.key) {
                            androidx.compose.ui.input.key.Key.ButtonA,
                            androidx.compose.ui.input.key.Key.Enter,
                            androidx.compose.ui.input.key.Key.DirectionCenter -> {
                                openToastTarget(actionable)
                                RiftToastBus.requestDismiss(actionable.id)
                                true
                            }
                            androidx.compose.ui.input.key.Key.ButtonB -> {
                                RiftToastBus.requestDismiss(actionable.id)
                                true
                            }
                            else -> false
                        }
                    }
            ) {
                // Home background (v0.1.3, item 4): the custom background
                // applies to the home screen, the Games tab and the
                // Apps tab (v0.1.11: the drawer is a tab now).
                // Every other screen keeps the default dark background.
                // Keep the wallpaper layer composed on Settings too. Tearing it
                // down disposes the animated GIF, and coming back rebuilds it
                // from an empty first frame. Settings still covers it with its
                // own opaque background, so the page looks the same.
                val homeWallpaperVisible = screen == Screen.HOME || screen == Screen.LIBRARY || screen == Screen.APPS
                val xyMenuOpen = overlayUi.homeLayoutMenuOpen || overlayUi.xWidgetPanelOpen || overlayUi.xMenuTarget != null
                val xyRecede by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (xyMenuOpen && screen == Screen.HOME && !reduceEffects) 1f else 0f,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = if (xyMenuOpen) 420 else 220,
                        easing = if (xyMenuOpen) {
                            androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
                        } else {
                            androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
                        },
                    ),
                    label = "xyHomeRecede",
                )
                val xyRecedeShift = com.overclocked.launcher.ui.components.canvasPxValue(20f)
                HomeBackgroundLayer(
                    background = homeBackground,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val s = 1f - 0.025f * xyRecede
                        scaleX = s
                        scaleY = s
                        translationX = -xyRecedeShift * xyRecede
                    },
                    readabilityVeil = homeWallpaperVisible && screen != Screen.APPS,
                    playing = homeWallpaperVisible && !overlayUi.libraryGameDetailOpen,
                    liveView = !(screen == Screen.LIBRARY && overlayUi.libraryGameDetailOpen),
                )
                if (homeWallpaperVisible) {
                    com.overclocked.launcher.ui.theme.ThemeBackdropLayer(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (screen == Screen.HOME) {
                                val s = 1f - 0.025f * xyRecede
                                scaleX = s
                                scaleY = s
                                translationX = -xyRecedeShift * xyRecede
                            }
                        },
                    )
                }
                // Dec 19 bottom-gap fix: the Cover Flow detail
                // backdrop (scrim + full-height art) renders here
                // at the window root — above the home background,
                // below the tab content, dock and status bar — so
                // it reaches the physical bottom edge behind the
                // dock instead of stopping short inside the tab
                // subtree. Inert (no frame) whenever no detail is
                // open.
                com.overclocked.launcher.ui.components.CoverDetailBackdropHost(coverDetailBackdrop)
                // Tab switches (v0.1.3, item 13): a smooth horizontal
                // slide + fade — new tab slides in from the side, old
                // one out the other way — never the drawer's roll-up.
                // Forward (Home → Games → Apps → Settings) slides left;
                // going back slides right.
                // Settings back-navigation fix: AnimatedContent disposes the
                // outgoing screen, and rememberSaveable state inside it (the
                // Settings page, folds, scroll spots) was lost on return —
                // B from Artwork/Platforms landed back on Appearance. The
                // holder keeps each screen's saveable state alive across
                // swaps so Back returns to the tab you came from.
                val screenStateHolder = rememberSaveableStateHolder()




                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val style = customization.transition
                        val instant = reduceEffects || style == com.overclocked.launcher.data.TransitionStyle.INSTANT
                        val enterMs = com.overclocked.launcher.data.RiftCustomizationStore.motionDurationMs(300, reduceEffects)
                        val fadeMs = com.overclocked.launcher.data.RiftCustomizationStore.motionDurationMs(250, reduceEffects)
                        if (instant || enterMs == 0) {
                            fadeIn(animationSpec = tween(0)) togetherWith fadeOut(animationSpec = tween(0))
                        } else {
                            val forward = targetState.ordinal > initialState.ordinal
                            when (style) {
                                com.overclocked.launcher.data.TransitionStyle.FADE ->
                                    fadeIn(animationSpec = tween(fadeMs)) togetherWith fadeOut(animationSpec = tween(fadeMs))
                                com.overclocked.launcher.data.TransitionStyle.SLIDE -> {
                                    val enter = slideInHorizontally(
                                        animationSpec = tween(enterMs, easing = FastOutSlowInEasing),
                                        initialOffsetX = { if (forward) it / 3 else -it / 3 }
                                    )
                                    val exit = slideOutHorizontally(
                                        animationSpec = tween(enterMs, easing = FastOutSlowInEasing),
                                        targetOffsetX = { if (forward) -it / 3 else it / 3 }
                                    )
                                    enter togetherWith exit
                                }
                                else -> {
                                    val enter = slideInHorizontally(
                                        animationSpec = tween(enterMs, easing = FastOutSlowInEasing),
                                        initialOffsetX = { if (forward) it / 3 else -it / 3 }
                                    ) + fadeIn(animationSpec = tween(fadeMs))
                                    val exit = slideOutHorizontally(
                                        animationSpec = tween(enterMs, easing = FastOutSlowInEasing),
                                        targetOffsetX = { if (forward) -it / 3 else it / 3 }
                                    ) + fadeOut(animationSpec = tween(com.overclocked.launcher.data.RiftCustomizationStore.motionDurationMs(200, reduceEffects)))
                                    enter togetherWith exit
                                }
                            }
                        }
                    },
                    label = "tab-switch"
                ) { targetScreen ->
                    val chromeInsets = com.overclocked.launcher.ui.theme.themeChromeInsets(
                        pack = riftTheme,
                        showStatus = true,
                        fullLayout = themeFullLayout,
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(
                                start = chromeInsets.start,
                                end = if (fullLayoutShell) 0.dp else chromeInsets.end,
                                bottom = if (fullLayoutShell) 0.dp else chromeInsets.bottom,
                            )
                    ) {
                        // Settings background travels with the Settings page.
                        // Drawing it outside AnimatedContent swapped it in as soon
                        // as the tab changed, so All Apps slid away over the
                        // Settings background before Settings itself arrived.
                        if (targetScreen == Screen.SETTINGS || targetScreen == Screen.ARTWORK || targetScreen == Screen.PLATFORMS) {
                            com.overclocked.launcher.ui.components.SettingsBackground(Modifier.fillMaxSize())
                        }
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                if (targetScreen == Screen.HOME) {
                                    val s = 1f - 0.025f * xyRecede
                                    scaleX = s
                                    scaleY = s
                                    translationX = -xyRecedeShift * xyRecede
                                }
                            },
                        ) {
                            LauncherTabHost(targetScreen, screenStateHolder)
                        }
                    }
                }

                // Dock and top bar. New chrome features belong in this section, not in the tab hosts.
                // Floating dock — a compact content-width pill overlaid on
                // the screens, aligned left / center / right from Settings.
                // Order (v0.1.5, item 2): exactly four items — Home /
                // Games / Apps / Settings. The pinned-app slot from v0.1.4
                // is gone, and Apps is a plain item with no accent circle.
                // Auto-hide (item 1): slides away after the idle time and
                // reappears on interaction or tab change.
                // Dock auto-hide (v0.1.6, Cocoon-style): when the timer
                // fires the dock slides down and disappears, leaving just
                // a thin strip at the very bottom — part of the launcher,
                // not the system gesture bar. Moving down to the strip
                // (tap, hover, or stick-down focus onto it) pops the dock
                // back up with a smooth slide. v0.2.0, item 23: the
                // dock is a true overlay now — content scrolls
                // underneath it and the bottom clearance is a
                // constant 8dp, so hiding the dock reveals no extra
                // space and the layout never shifts.
                AnimatedVisibility(
                    // Bug 6: the dock steps aside while editing —
                    // the edit bar overlays its zone, and B/Done
                    // (exitHomeEdit) brings the dock back.
                    visible = dockVisible && !homeEditing && !themeFullLayout,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = if (com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)) {
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    } else {
                        Modifier.align(
                            when (dockPosition) {
                                DockPosition.LEFT -> Alignment.BottomStart
                                DockPosition.CENTER -> Alignment.BottomCenter
                                DockPosition.RIGHT -> Alignment.BottomEnd
                            }
                        )
                    }
                ) {
                    val selectedTab = when (screen) { Screen.HOME -> 0; Screen.LIBRARY -> 1; Screen.APPS -> 2; Screen.SETTINGS -> 3; else -> -1 }
                    val dockFocusMod = Modifier.onFocusChanged {
                        dockHasFocus = it.hasFocus
                        if (it.hasFocus) focusedHomeItem = null // v0.2.3, bug 48
                    }
                    if (com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)) {
                        com.overclocked.launcher.ui.components.RiftNavDock(
                            selectedTab = selectedTab,
                            dockSize = dockSize,
                            dockPosition = dockPosition,
                            showShoulders = showControllerHints,
                            homeFocusRequester = homeFocusRequester,
                            modifier = dockFocusMod,
                            onHome = { goHome() },
                            onApps = { screen = Screen.APPS },
                            onGames = { screen = Screen.LIBRARY },
                            onSettings = { screen = Screen.SETTINGS },
                            onPrev = { cycleTab(-1) },
                            onNext = { cycleTab(+1) },
                        )
                    } else {
                        com.overclocked.launcher.ui.components.LauncherDock(
                            selectedTab = selectedTab,
                            dockSize = dockSize,
                            opacity = dockOpacity,
                            showLabels = dockShowLabels,
                            homeFocusRequester = homeFocusRequester,
                            modifier = dockFocusMod,
                            onHome = { goHome() },
                            onApps = { screen = Screen.APPS },
                            onGames = { screen = Screen.LIBRARY },
                            onSettings = { screen = Screen.SETTINGS }
                        )
                    }
                }
                AnimatedVisibility(
                    // Bug 6: no dock strip during editing either —
                    // the edit bar owns the bottom zone.
                    visible = !dockVisible && dockAutoHide != DockAutoHide.OFF && !homeEditing && !themeFullLayout,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(width = 120.dp, height = 6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (stripFocused) LocalAccentColor.current
                                else OverclockedColors.Card.copy(alpha = dockOpacity)
                            )
                            .clickable { pokeDock() }
                            .focusOutline()
                            // The strip is the last focus stop (v0.1.7,
                            // item 6): reaching it by stick-down restores
                            // the dock. It flashes the accent while
                            // focused, as the dock slides back up.
                            .focusRequester(stripFocusRequester)
                            .onFocusChanged { state ->
                                stripFocused = state.isFocused
                                if (state.isFocused) {
                                    // v0.1.8, items 1 & 3: the strip can
                                    // gain focus by plain traversal as
                                    // well as via the DPAD_DOWN
                                    // interceptor below — and in the
                                    // plain-traversal path the
                                    // interceptor's flag was never set,
                                    // so when the dock slid back up
                                    // focus stayed on the exiting strip
                                    // and died with it: stick-up then
                                    // had no origin at all, and the
                                    // home screen was stuck on the dock
                                    // (on Games the Down search fails,
                                    // so the interceptor path ran and
                                    // focus landed on a dock item).
                                    // Setting the flag here routes focus
                                    // onto the Home dock item in both
                                    // paths, so the dock pops up the
                                    // moment focus lands on the strip
                                    // and focus always has somewhere
                                    // to go back up from.
                                    restoreDockFocusHome = true
                                    pokeDock()
                                }
                            }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Enter) pokeDock()
                                    }
                                }
                            }
                    )
                }

                // Fixed top bar (v0.1.11): the status bar (battery % /
                // Wi-Fi / time) is PINNED at the top and NEVER slides
                // with the tab switch — the tab content slides
                // underneath it. v0.2.0, item 14: the "Hello, [name]"
                // greeting is back IN this bar (left side, Home only —
                // on Games/Apps the bar is status items only, as the
                // mockup shows); it used to live in the scrolling
                // home content below the bar. The bar shows the
                // status only, right-aligned. It renders
                // on Home, Games and Apps, and NOT at all on
                // Settings / Artwork / Platforms (the hazed-out bar
                // there was unnecessary and glitchy). The fade in /
                // out is the only animation — the bar never slides.
                // The bar is never a focus stop (StatusBarContent
                // has no focus node) and the launcher stays
                // true-fullscreen (no Android status bar). The
                // translucent bar keeps the text readable over tiles
                // scrolling behind it.
                // Dual screen: the status bar lives on exactly one physical screen (Settings > System > Displays > Status bar).
                val dualStatusActive = com.overclocked.launcher.data.DualScreenBus.active.collectAsState().value
                val dualStatusBottom = com.overclocked.launcher.data.DualScreenPrefs.statusBarOnBottom.collectAsState().value
                val dualSimShowing = com.overclocked.launcher.data.DualScreenBus.simulating.collectAsState().value
                // Single-screen preview covers this window: hide the bar only when the simulated bottom view is showing and the bar belongs there.
                val dualHideTopStatus = dualStatusActive && dualStatusBottom &&
                    (!dualSimShowing || com.overclocked.launcher.data.DualScreenPrefs.previewBottom.collectAsState().value)
                DrawLauncherChrome(
                    dualHideTopStatus = dualHideTopStatus,
                    theme = riftTheme,
                    fullLayout = themeFullLayout,
                    showShell = fullLayoutShell,
                    pane = when (screen) {
                        Screen.LIBRARY -> if (fullLayoutPane == com.overclocked.launcher.ui.screens.FullLayoutPane.CONSOLES) fullLayoutPane else com.overclocked.launcher.ui.screens.FullLayoutPane.GAMES
                        Screen.APPS -> com.overclocked.launcher.ui.screens.FullLayoutPane.APPS
                        Screen.SETTINGS -> com.overclocked.launcher.ui.screens.FullLayoutPane.SETTINGS
                        else -> fullLayoutPane
                    },
                    games = visibleGames,
                    playtime = playtime,
                    gameArtwork = gameArtwork,
                    jumpBackInGame = jumpBackInGame,
                    jumpBackInRanked = jumpBackInRanked,
                    favoriteCount = favoriteGameIds.size,
                    clock24Hour = clock24Hour,
                    apps = installedApps,
                    userName = userName,
                    homeScreen = screen == Screen.HOME,
                    libraryScreen = screen == Screen.LIBRARY,
                    settingsScreen = screen == Screen.SETTINGS,
                    coverDetailOpen = libraryCoverDetailOpen,
                    batteryDisplay = batteryDisplay,
                    chromeVisible = screen == Screen.HOME || screen == Screen.LIBRARY || screen == Screen.APPS || screen == Screen.SETTINGS || screen == Screen.PLATFORMS || screen == Screen.SOCIAL,
                    onPane = { pane ->
                        fullLayoutPane = pane
                        screen = when (pane) {
                            com.overclocked.launcher.ui.screens.FullLayoutPane.HOME -> Screen.HOME
                            com.overclocked.launcher.ui.screens.FullLayoutPane.GAMES,
                            com.overclocked.launcher.ui.screens.FullLayoutPane.CONSOLES -> Screen.LIBRARY
                            com.overclocked.launcher.ui.screens.FullLayoutPane.APPS -> Screen.APPS
                            com.overclocked.launcher.ui.screens.FullLayoutPane.SETTINGS -> Screen.SETTINGS
                        }
                    },
                    onLaunchGame = ::launchGame,
                    onOpenGameDetails = { game ->
                        val cyberFull = themeFullLayout && (riftTheme.baseId == "cyber" || riftTheme.id == "cyber")
                        // Jan 1 batch item 3: Game Details opens
                        // over the current (Home) screen for every
                        // theme; never switch to LIBRARY first, so
                        // the background stays Home and Back lands
                        // back on Home, not the Games tab.
                        fullLayoutDetailGame = game
                    },
                    onOpenConsole = { system ->
                        val cyberFull = themeFullLayout && (riftTheme.baseId == "cyber" || riftTheme.id == "cyber")
                        if (!cyberFull) {
                            fullLayoutConsole = system
                            fullLayoutOverlay = true
                            screen = Screen.LIBRARY
                        }
                    },
                    onLaunchApp = { app -> launchPackage(app.packageName) },
                    onOpenSettingsSection = {
                        val themedFull = themeFullLayout && (
                            riftTheme.baseId == "cyber" || riftTheme.id == "cyber" ||
                                riftTheme.baseId == "aero" || riftTheme.id == "aero"
                            )
                        if (!themedFull) {
                            fullLayoutSettingsDeep = true
                            screen = Screen.SETTINGS
                        }
                    },
                    onOpenQuickSettings = {
                        context.startActivity(android.content.Intent(context, com.overclocked.launcher.controlcenter.ControlCenterActivity::class.java))
                    },
                    onLongPressGreeting = { addWidgetPickerOpen = true },
                    settingsHost = { page ->
                        androidx.compose.runtime.key(page) {
                            androidx.compose.runtime.CompositionLocalProvider(
                            com.overclocked.launcher.ui.components.LocalOpenDownloadsForConsole provides { system ->
                                downloadsConsole = system
                                settingsInitialPage = "DOWNLOADS"
                                updatePageRequest++
                            },
                        ) { com.overclocked.launcher.ui.screens.SettingsScreen(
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
                            bottomClearance = 0.dp,
                            repository = repository,
                            initialPage = page,
                            downloadsConsole = downloadsConsole,
                            requestedPage = page,
                            pageRequestCount = 1,
                            updateAutoDownload = updateAutoDownload,
                            onUpdateAutoDownloadConsumed = { updateAutoDownload = false },
                            onUpdateAvailable = { tag, versionCode ->
                                overlayUi.updatePrompt = tag to versionCode
                            }
                        ,
                            cyberdeckHosted = riftTheme.baseId == "cyber" || riftTheme.id == "cyber",
                            y2kHosted = riftTheme.baseId == "aero" || riftTheme.id == "aero",
                        ) }
                        }
                    },
                )

                fullLayoutDetailGame?.let { game ->
                    com.overclocked.launcher.ui.components.GameDetailScreen(
                        game = game,
                        metadata = gameMetadata[game.id],
                        emulatorLabel = emulatorForGame(game),
                        playtime = playtime["game:${game.id}"],
                        artworkPath = gameArtwork[game.id],
                        heroArtworkPath = gameHeroArtwork[game.id],
                        artworkFit = gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT,
                        onPlay = { fullLayoutDetailGame = null; launchGame(game) },
                        onFetchMetadata = { fetchMetadataFor(game, force = true) },
                        onSaveMetadata = { metadata ->
                            scope.launch { repository.setGameMetadata(game.id, metadata.copy(userEdited = true)) }
                        },
                        onDismiss = { fullLayoutDetailGame = null },
                    )
                }

                LauncherThemedOverlays(this)
            }

            ResumeDiveOverlay(resumeUi)
            }



            HomeOverlays()
}

/**
 * Theme providers and the launcher shell. Kept out of [LauncherApp] so that
 * setup method stays under the JVM method-size limit. New screens belong in
 * their own section composable, not in this root.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LauncherAppRoot(
    ui: LauncherUi,
    scaledDensity: Density,
    rootHomeCellDp: Float,
    rippleConfig: RippleConfiguration,
    focusIndication: androidx.compose.foundation.Indication,
    resolvedFocusArgb: Int,
    focusOutlineStyleChoice: FocusOutlineStyle?,
    statusPillAnchor: com.overclocked.launcher.ui.components.StatusPillAnchor,
) {
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        com.overclocked.launcher.ui.components.LocalHomeCellDp provides rootHomeCellDp,
        LocalAccentColor provides ui.accent,
        com.overclocked.launcher.ui.theme.LocalRiftTheme provides ui.riftTheme,
        com.overclocked.launcher.ui.components.LocalAppArtwork provides ui.appArtwork,
        com.overclocked.launcher.ui.theme.LocalReduceEffects provides ui.reduceEffects,
        com.overclocked.launcher.ui.theme.LocalSolidTiles provides ui.solidTiles,
        com.overclocked.launcher.ui.components.LocalControllerType provides ui.controllerType,
        LocalRippleConfiguration provides rippleConfig,
        LocalIndication provides focusIndication,
        LocalFocusOutlineColor provides Color(resolvedFocusArgb),
        LocalFocusOutlineStyle provides if (ui.screen == Screen.HOME && focusOutlineStyleChoice == null) {
            FocusOutlineStyle.FULL
        } else {
            ui.focusOutlineStyle
        },
        LocalFocusOutlineThickness provides ui.focusOutlineThickness,
        com.overclocked.launcher.ui.components.LocalGamesWidgetStyle provides ui.gamesWidgetStyle,
        com.overclocked.launcher.ui.components.LocalFavoriteGameIds provides ui.favoriteGameIds,
        com.overclocked.launcher.ui.components.LocalFavoriteAppPackages provides ui.favoriteAppPackages,
        com.overclocked.launcher.ui.components.LocalStatusPillAnchor provides statusPillAnchor,
        com.overclocked.launcher.ui.components.LocalCoverDetailBackdrop provides ui.coverDetailBackdrop,
        LocalResumeUi provides ui.resumeUi,
        com.overclocked.launcher.ui.components.LocalDockPosition provides ui.dockPosition,
        com.overclocked.launcher.ui.components.LocalDockSize provides ui.dockSize,
        com.overclocked.launcher.ui.components.LocalRiftNavActive provides com.overclocked.launcher.ui.theme.isGlassTheme(ui.riftTheme)
    ) {
        MaterialTheme(colorScheme = overclockedColorScheme(ui.accent), typography = OverclockedTypography) {
            ui.LauncherScaffold()
        }
    }
}
