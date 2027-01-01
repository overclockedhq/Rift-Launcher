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
 * Dock-adjacent chrome overlays: hints, edit bar, and themed sheets.
 * New features belong in their own section composable, not in this file.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LauncherUi.LauncherThemedOverlays(box: androidx.compose.foundation.layout.BoxScope) {
    with(box) {
                // Rift Radio dropdown panel (Sally spec, Dec 31):
                // always composed so the close slide + retained
                // list state work; opened from the status-bar
                // equalizer or Settings → Rift Radio.
                com.overclocked.launcher.ui.components.RadioPanelHost()

                // v0.3.0 shared frame: controller hint bar (opposite the
                // dock; hidden with a centered dock or in edit mode) and the
                // accent control center grip on the panel edge (only when the
                // system-wide edge handle is off, so there is never two).
                val tabIndex = when (screen) { Screen.HOME -> 0; Screen.LIBRARY -> 1; Screen.APPS -> 2; Screen.SETTINGS -> 3; else -> -1 }
                if (tabIndex >= 0 && dockPosition != DockPosition.CENTER && !homeEditing && !themeFullLayout) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = dockVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(if (dockPosition == DockPosition.RIGHT) Alignment.BottomStart else Alignment.BottomEnd)
                            // Home also has the floating add-widget button in that
                            // corner: the hints sit just inside it.
                            .padding(
                                start = if (dockPosition == DockPosition.RIGHT &&
                                    com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)
                                ) 34.dp else 16.dp,
                                end = 16.dp,
                                bottom = 10.dp
                            )
                    ) {
                        if (showControllerHints) {
                            val hintBand = if (com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)) {
                                com.overclocked.launcher.ui.components.riftNavHintBandHeight(dockSize)
                            } else dockSize.barHeight
                            Box(Modifier.height(hintBand), contentAlignment = Alignment.Center) {
                                com.overclocked.launcher.ui.components.ControllerHintBar(
                                    com.overclocked.launcher.ui.components.tabHints(
                                        tabIndex, controllerType,
                                        gameFocused = tabIndex == 0 && focusedHomeItem?.gameId != null && homeContentHasFocus && !dockHasFocus
                                    )
                                )
                            }
                        }
                    }
                }
                val ccCfg by remember { com.overclocked.launcher.controlcenter.CcRepository(context).config }
                    .collectAsState(initial = null)
                // v0.4.0: the grip folds away while the control center is open.
                val ccOpen by com.overclocked.launcher.controlcenter.CcPanelState.open.collectAsState()
                ccCfg?.let { cfg ->
                    // R2 Bug 13 (Dec 20): the grip folds away
                    // during home edit mode too — edit drags
                    // near the edge kept sliding the Control
                    // Center in over the grid. Normal outside
                    // edit mode.
                    if (tabIndex >= 0 && !ccOpen && !homeEditing && !(cfg.edgeHandle && android.provider.Settings.canDrawOverlays(context))) {
                        val right = cfg.panelSide == com.overclocked.launcher.controlcenter.PanelSide.RIGHT
                        com.overclocked.launcher.ui.components.ControlCenterGrip(
                            onOpen = { context.startActivity(android.content.Intent(context, com.overclocked.launcher.controlcenter.ControlCenterActivity::class.java)) },
                            rightSide = right,
                            modifier = Modifier.align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
                        )
                    }
                }

                // Edit-mode chrome. Fix round (Dec 19, 2026,
                // Note 2): ONE compact bottom row — Done /
                // Layout & pages / + Add widget with slim
                // hints. Bug 6 (Dec 20 retest): the bar sits
                // at the very bottom OVERLAYING the dock zone
                // (the dock hides while editing; B/Done exits
                // and the dock returns) instead of floating
                // above it covering tile rows. Up returns
                // focus to the last tile frame.
                if (homeEditing && screen == Screen.HOME) {
                    // R2 Bug 16 (Dec 20): shrink-wrapped bar.
                    // ModalHints' fillMaxWidth stretched the
                    // row across the whole bottom with dead
                    // space over the last tile row; the hints
                    // now render inline at content width, the
                    // pills run small, and the bar is only as
                    // wide as Done / Layout & pages / + Add
                    // widget / hints. Dock-overlay position
                    // and B-dismiss unchanged (both passed).
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                            .background(androidx.compose.ui.graphics.Color(0xF5141318))
                            .border(
                                1.dp,
                                androidx.compose.ui.graphics.Color.White.copy(alpha = 0.11f),
                                androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            // Bug 17: the chrome is a focus group
                            // so its requester reliably delegates
                            // to the first pill; the claim result
                            // is logged (it was silent before).
                            .focusRequester(editChromeFocus)
                            .focusGroup()
                            .onPreviewKeyEvent { e ->
                                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                    e.key == androidx.compose.ui.input.key.Key.DirectionUp
                                ) {
                                    val direct = lastEditFrameFocus?.let {
                                        runCatching { it.requestFocus() }.isSuccess
                                    } ?: false
                                    val fallbackPage = if (homeLayoutMode == HomeLayoutMode.SCROLL_RIGHT) 0 else currentHomePage
                                    val landed = direct ||
                                        (homeEditFallbacks[fallbackPage]?.invoke() == true) ||
                                        (homeEditFallbacks[0]?.invoke() == true)
                                    RiftEditFocus.log("edit chrome up -> frame req=$landed")
                                    true
                                } else false
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.overclocked.launcher.ui.components.PillButton("Done", onClick = { exitHomeEdit() }, labelColor = accent, small = true)
                        com.overclocked.launcher.ui.components.PillButton("Layout & pages", onClick = { overlayUi.homeLayoutMenuOpen = true }, small = true)
                        com.overclocked.launcher.ui.components.PillButton("+ Add widget", onClick = {
                            // On the ghost page there is no page to add to yet.
                            if (currentHomePage >= homePages.size) overlayUi.addPageDialogOpen = true
                            else addWidgetPickerOpen = true
                        }, primary = true, small = true)
                        // R2 Bug 16: content-width hints (same
                        // glyphs as ModalHints, no fillMaxWidth
                        // stretch). X reads Resize in edit mode
                        // (R2 Bug 12's controller grab).
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            listOf(
                                com.overclocked.launcher.ui.components.ControllerHint(
                                    "A", "Pick up/drop",
                                    com.overclocked.launcher.ui.components.MenuSheetColors.Green
                                ),
                                com.overclocked.launcher.ui.components.ControllerHint(
                                    "X", "Resize",
                                    androidx.compose.ui.graphics.Color(0xFF5AA0E8)
                                ),
                                com.overclocked.launcher.ui.components.ControllerHint(
                                    "Y", "Remove",
                                    com.overclocked.launcher.ui.theme.OverclockedColors.Bad
                                ),
                                com.overclocked.launcher.ui.components.ControllerHint(
                                    "B", "Done",
                                    com.overclocked.launcher.ui.theme.OverclockedColors.Bad
                                )
                            ).forEach { h ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    com.overclocked.launcher.ui.components.HintGlyph(h.key, h.color)
                                    Spacer(Modifier.width(5.dp))
                                    Text(h.label.uppercase(), style = com.overclocked.launcher.controlcenter.mono(9.5f, 600, com.overclocked.launcher.controlcenter.Cc.Muted, 0.1f))
                                }
                            }
                        }
                    }
                }

                // Quick-settings panel (v0.1.5, item 22): opened from the
                // quick-settings home widget or with the R2 trigger.
                // Overlays everything, including the dock.
                // v0.3.0: R2 opens the Notifications panel only; every
                // other quick setting lives in the control center.
                if (overlayUi.quickSettingsOpen || overlayUi.notificationsShown) {
                    LaunchedEffect(overlayUi.quickSettingsOpen) { onNotificationsOpenChanged(overlayUi.quickSettingsOpen) }
                    // Notifications use the 1920 canvas scale already applied by
                    // the activity density, including the UI size setting.
                    run {
                        com.overclocked.launcher.ui.components.NotificationsPanel(
                            accent = accent,
                            onClose = {
                                overlayUi.quickSettingsOpen = false
                                onNotificationsOpenChanged(false)
                            },
                            visible = overlayUi.quickSettingsOpen,
                            onClosed = {
                                overlayUi.notificationsShown = false
                                onNotificationsOpenChanged(false)
                            },
                            use24Hour = clock24Hour,
                            batteryDisplay = batteryDisplay,
                            // Chris, Dec 12: the scrape-progress
                            // item lands back on the SteamGridDB
                            // artwork screen (the panel closes
                            // itself right after this).
                            onOpenScraper = {
                                if (screen != Screen.ARTWORK) artworkReturnTo = screen
                                screen = Screen.ARTWORK
                            },
                            onOpenDownloads = {
                                settingsInitialPage = "DOWNLOADS"
                                updatePageRequest += 1
                                screen = Screen.SETTINGS
                            },
                        )
                    }
                    // B62: the overlay copy of the status pill is gone —
                    // the Notifications panel is a Dialog now, and a
                    // main-window pill can never draw above a dialog
                    // window (it would sit dimmed behind the scrim and
                    // double-render against the copy inside the dialog).
                    // The pill is drawn inside the dialog instead
                    // (NotificationsPanel), at the same anchor corner,
                    // and it covers the open AND close animations
                    // because the dialog stays mounted until onClosed.
                }

                com.overclocked.launcher.ui.components.GamerCardHost(accent)

                // Full-screen update prompt: pops when an update
                // check finds a newer build. Dialog window, so it
                // sits above everything including the panels.
                overlayUi.updatePrompt?.let { (promptTag, promptVersionCode) ->
                    val dm = context.resources.displayMetrics
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalDensity provides Density(maxOf(dm.widthPixels, dm.heightPixels) / 1920f * 1.2f, 1f)
                    ) {
                        com.overclocked.launcher.ui.components.UpdatePrompt(
                            repository = repository,
                            tag = promptTag,
                            versionCode = promptVersionCode,
                            onLater = {
                                overlayUi.updatePrompt = null
                                scope.launch {
                                    repository.recordUpdatePromptDismissal(
                                        promptTag,
                                        promptVersionCode,
                                        System.currentTimeMillis() +
                                            java.util.concurrent.TimeUnit.HOURS.toMillis(24)
                                    )
                                }
                            },
                            onInstallStarted = { overlayUi.updatePrompt = null }
                        )
                    }
                }

                // Signature toast (0.5.6, Blade First): one
                // top-right Edge Light toast for every source — Discord
                // DMs enqueue here; RA unlocks, milestones,
                // downloads, update alerts and the app-update
                // heads-up enqueue from their own call sites into
                // RiftToastBus. A DM that arrives while the social
                // panel is open (or stale) never enqueues. The
                // toast never takes controller focus; A/B act on
                // it through the root interceptor above, only in
                // its hold phase.
                val dmToast by DiscordSocial.incomingDmToast.collectAsState()
                LaunchedEffect(dmToast?.messageId) {
                    val toast = dmToast ?: return@LaunchedEffect
                    if (!socialPanelOpen &&
                        System.currentTimeMillis() - toast.receivedMs < 10_000
                    ) {
                        RiftToastBus.enqueue(
                            kind = RiftToastKind.DISCORD,
                            kicker = "DISCORD · NEW MESSAGE",
                            title = toast.friendName,
                            body = toast.preview,
                            target = RiftToastTarget.Discord(toast.friendId),
                            dedupeKey = "discord:${toast.messageId}",
                        )
                    }
                    kotlinx.coroutines.delay(6_000)
                    if (DiscordSocial.incomingDmToast.value?.messageId == toast.messageId) {
                        DiscordSocial.dismissIncomingDmToast()
                    }
                }
                // Swap screens: while the map / art is on the bottom display, its Blade toast goes there too.
                val toastOnBottom = com.overclocked.launcher.data.DualScreenBus.active.collectAsState().value &&
                    (com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState().value ||
                        com.overclocked.launcher.data.DualScreenBus.simulating.collectAsState().value) &&
                    com.overclocked.launcher.data.DualScreenBus.scene.collectAsState().value != com.overclocked.launcher.data.DualScene.Idle
                if (!toastOnBottom) RiftToastHost(
                    holdAppUpdate = overlayUi.updatePrompt != null,
                    onOpen = { event -> openToastTarget(event) },
                    // Edge Light Blade (Chris Jan 1): top-right,
                    // under the 40 dp status bar, clear of the dock
                    // and Jump Back In. Drawn after RadioPanelHost
                    // above, so the transient Blade layers over the
                    // Radio panel; later modal overlays still win.
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 48.dp, end = 22.dp),
                )
                // 0.6.0: bottom-screen Presentation (off unless the Displays toggle is on and a second display exists).
                com.overclocked.launcher.ui.dual.DualScreenHost(accent = com.overclocked.launcher.ui.theme.LocalAccentColor.current)
                // Testing aid: single-screen preview of the dual-screen layouts.
                com.overclocked.launcher.ui.dual.DualSimOverlay(Modifier.matchParentSize())
                // Dual screen: top-screen focus marker, tap-to-focus, hero mirror when Home is on the bottom.
                val dualScope = androidx.compose.runtime.rememberCoroutineScope()
                val dualLaunch: (String) -> Unit = androidx.compose.runtime.remember {
                    { id: String ->
                        dualScope.launch {
                            repository.scannedGames.first().firstOrNull { it.id == id }?.let { launchGame(it) }
                        }
                        Unit
                    }
                }
                com.overclocked.launcher.ui.dual.DualFocusFrame(isBottom = false, modifier = Modifier.matchParentSize(), observeTouches = false) {
                    com.overclocked.launcher.ui.dual.DualMainLayer(onLaunch = dualLaunch, modifier = Modifier.matchParentSize())
                }
                com.overclocked.launcher.ui.components.CompatReportHost(
                    onPickDriverFolder = { pickCompatFolder("drivers") },
                    onPickConfigFolder = { pickCompatFolder(it) },
                    onOpenNexusSignIn = { screen = Screen.SETTINGS },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxSize(),
                    returnFocus = when (screen) {
                        Screen.HOME -> homeContentFocusRequester
                        Screen.LIBRARY -> libraryContentFocusRequester
                        Screen.APPS -> appsContentFocusRequester
                        Screen.SETTINGS -> settingsContentFocusRequester
                        else -> homeFocusRequester
                    },
                )

                // (The Through the Tear overlay moved out of
                // this scaled layer — see below the Box.)

                // SteamGridDB artwork browser (v0.1.8, item 7): a full
                // overlay — browse the images for a game or console
                // and pick one directly. The chosen image downloads
                // to the same place a scrape would put it.
                overlayUi.artworkBrowserTarget?.let { target ->
                    ArtworkBrowserScreen(
                        title = target.title,
                        initialQuery = target.initialQuery,
                        targetKey = target.targetKey,
                        apiKey = steamGridDbKey,
                        region = scrapeRegion,
                        metadataCreds = metadataCreds,
                        // Big PR: per-game Browse gets a Metadata
                        // category (ScreenScraper-primary fetch).
                        currentMetadata = target.gameId?.let { gameMetadata[it] },
                        onFetchMetadata = target.gameId?.let { gid ->
                            {
                                scannedGames.firstOrNull { it.id == gid }?.let { g ->
                                    scope.launch { scrapeSpineFor(g) }
                                }
                                Unit
                            }
                        },
                        isGame = target.gameId != null,
                        gameSystem = target.gameId?.let { id -> scannedGames.firstOrNull { it.id == id }?.system },
                        dataFolderUri = dataFolderUri,
                        onArtworkChosen = { path ->
                            scope.launch {
                                if (target.isConsole && target.system != null) {
                                    repository.setConsoleArtwork(target.system, path)
                                } else if (target.appPackage != null) {
                                    repository.setAppArtwork(target.appPackage, path)
                                } else if (target.gameId != null) {
                                    repository.setGameArtwork(target.gameId, path)
                                    // 0.6.0 Cover Artist: a browsed pick is manual art.
                                    repository.recordManualArt(target.gameId)
                                }
                            }
                            overlayUi.artworkBrowserTarget = null
                            Toast.makeText(context, "Artwork set", Toast.LENGTH_SHORT).show()
                        },
                        onOpenSettings = {
                            overlayUi.artworkBrowserTarget = null
                            screen = Screen.SETTINGS
                        },
                        onClose = { overlayUi.artworkBrowserTarget = null },
                        // v0.2.0, item 7: the mockup footer's Scrape /
                        // Upload buttons, wired to the same actions
                        // the Artwork screen offers. The browser
                        // closes first, so the scrape progress / the
                        // picked image lands on the screen underneath.
                        onScrapeArtwork = if (target.appPackage != null) null else ({
                            overlayUi.artworkBrowserTarget = null
                            if (target.isConsole && target.system != null) {
                                scrapeConsole(target.system)
                            } else {
                                scannedGames.firstOrNull { it.id == target.gameId }
                                    ?.let(::scrapeGame)
                            }
                        }),
                        onUploadImage = if (target.appPackage != null) null else ({
                            overlayUi.artworkBrowserTarget = null
                            if (target.isConsole && target.system != null) {
                                pickConsoleArtwork(target.system)
                            } else {
                                scannedGames.firstOrNull { it.id == target.gameId }
                                    ?.let(::pickGameArtwork)
                            }
                        }),
                        // v0.2.2, bug 32: start the preview on the
                        // artwork currently set on the target, and
                        // wire the preview's Delete button to remove it.
                        currentArtworkPath = if (target.appPackage != null) {
                            appArtwork[target.appPackage]
                        } else if (target.isConsole && target.system != null) {
                            consoleArtwork[target.system.name]
                        } else {
                            target.gameId?.let { gameArtwork[it] }
                        },
                        onRemoveArtwork = {
                            scope.launch {
                                if (target.isConsole && target.system != null) {
                                    repository.setConsoleArtwork(target.system, null)
                                } else if (target.appPackage != null) {
                                    repository.setAppArtwork(target.appPackage, null)
                                } else if (target.gameId != null) {
                                    repository.setGameArtwork(target.gameId, null)
                                }
                            }
                            overlayUi.artworkBrowserTarget = null
                            Toast.makeText(context, "Artwork removed", Toast.LENGTH_SHORT).show()
                        },
                        // v0.2.3, bug 41: three separate slots — each
                        // tab assigns its own; a pick stays in the
                        // browser (no close, no toast).
                        currentSlotArtworkPaths = if (target.isConsole && target.system != null) {
                            val k = target.system.name
                            mapOf(
                                com.overclocked.launcher.data.ArtworkSlot.ICON to consoleArtwork[k],
                                com.overclocked.launcher.data.ArtworkSlot.HERO to consoleHeroArtwork[k],
                                com.overclocked.launcher.data.ArtworkSlot.LOGO to consoleLogoArtwork[k]
                            )
                        } else if (target.appPackage != null) {
                            val k = target.appPackage
                            mapOf(
                                com.overclocked.launcher.data.ArtworkSlot.ICON to appArtwork[k],
                                com.overclocked.launcher.data.ArtworkSlot.HERO to appHeroArtwork[k],
                                com.overclocked.launcher.data.ArtworkSlot.LOGO to appLogoArtwork[k]
                            )
                        } else {
                            val k = target.gameId
                            mapOf(
                                // B76: Box art is the cover; Icon is its own slot and never the cover.
                                com.overclocked.launcher.data.ArtworkSlot.BOX to k?.let { gameArtwork[it] },
                                com.overclocked.launcher.data.ArtworkSlot.ICON to k?.let { gameIconArtwork[it] },
                                com.overclocked.launcher.data.ArtworkSlot.HERO to k?.let { gameHeroArtwork[it] },
                                com.overclocked.launcher.data.ArtworkSlot.LOGO to k?.let { gameLogoArtwork[it] },
                                com.overclocked.launcher.data.ArtworkSlot.SPINE to k?.let { gameSpineArtwork[it] }
                            )
                        },
                        onArtworkChosenForSlot = { slot, path ->
                            scope.launch {
                                if (target.isConsole && target.system != null) {
                                    repository.setConsoleArtworkSlot(target.system, slot, path)
                                } else if (target.appPackage != null) {
                                    repository.setAppArtworkSlot(target.appPackage, slot, path)
                                    Toast.makeText(context, "${slot.label} saved", Toast.LENGTH_SHORT).show()
                                } else if (target.gameId != null) {
                                    repository.setGameArtworkSlot(target.gameId, slot, path)
                                    // 0.6.0 Cover Artist: a browsed slot pick is manual art.
                                    repository.recordManualArt(target.gameId)
                                }
                            }
                        },
                        onRemoveSlotArtwork = { slot ->
                            scope.launch {
                                if (target.isConsole && target.system != null) {
                                    repository.setConsoleArtworkSlot(target.system, slot, null)
                                } else if (target.appPackage != null) {
                                    repository.setAppArtworkSlot(target.appPackage, slot, null)
                                } else if (target.gameId != null) {
                                    repository.setGameArtworkSlot(target.gameId, slot, null)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Hero widget retarget (v0.1.8, item 12a): pick which
                // game the hero card shows.
                overlayUi.retargetHeroWidget?.let { widget ->
                    AlertDialog(
                        onDismissRequest = { overlayUi.retargetHeroWidget = null },
                        title = {
                            Text(
                                "Hero game",
                                style = OverclockedTypography.titleLarge,
                                color = OverclockedColors.TextPrimary
                            )
                        },
                        text = {
                            Column(modifier = Modifier.heightIn(max = 400.dp)) {
                                Text(
                                    "Which game should this hero card show?",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyColumn {
                                    items(visibleGames, key = { it.id }) { game ->
                                        Text(
                                            game.title,
                                            style = OverclockedTypography.bodyLarge,
                                            color = if (game.id == widget.target) accent
                                            else OverclockedColors.TextPrimary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    scope.launch {
                                                        repository.retargetHomeWidget(
                                                            widget.id, game.id, game.title
                                                        )
                                                    }
                                                    overlayUi.retargetHeroWidget = null
                                                }
                                                .padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { overlayUi.retargetHeroWidget = null }) {
                                Text("Cancel", color = OverclockedColors.TextMuted)
                            }
                        },
                        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
                    )
                }

                // Per-tile artwork fit editor (v0.1.8, item 12b).
                overlayUi.fitEditorTarget?.let { target ->
                    ArtworkFitSheet(
                        title = target.title,
                        artPath = target.artPath,
                        currentFit = target.currentFit,
                        onSave = { fit ->
                            scope.launch {
                                if (target.isConsole && target.system != null) {
                                    repository.setConsoleArtworkFit(target.system, fit)
                                } else if (target.gameId != null) {
                                    repository.setGameArtworkFit(target.gameId, fit)
                                }
                            }
                        },
                        onDismiss = { overlayUi.fitEditorTarget = null }
                    )
                }
    }
}
