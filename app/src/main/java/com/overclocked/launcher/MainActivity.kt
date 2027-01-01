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

/** Shared with the activity key handler so artwork screens can own LB/RB. */
internal object ArtworkShoulderBus {
    @Volatile var ownsShoulders: Boolean = false
    /** Editor registers this so LB/RB cycle artwork tabs even if focus is elsewhere. */
    @Volatile var onShoulder: ((Int) -> Unit)? = null
}

class MainActivity : ComponentActivity() {
    /**
     * Lock-screen handoff (v0.1.13): the lock screen finishes itself
     * and starts the launcher with this extra when the user taps a
     * game on it. The launcher resolves the game and launches it
     * (drive mode + playtime tracking included) once the user has
     * unlocked. The extra is consumed once — see [handleLockIntent].
     */
    companion object {
        const val EXTRA_LAUNCH_GAME_ID = "com.overclocked.launcher.LAUNCH_GAME_ID"
        /**
         * Update deep link (v0.4.2): the update notification opens the
         * launcher with this extra; the composable goes to Settings >
         * About (the Updates section). AUTO_DOWNLOAD_UPDATE also starts
         * the in-launcher download as soon as the section opens.
         */
        const val EXTRA_OPEN_UPDATES = "com.overclocked.launcher.OPEN_UPDATES"
        const val EXTRA_AUTO_DOWNLOAD_UPDATE = "com.overclocked.launcher.AUTO_DOWNLOAD_UPDATE"
        const val EXTRA_OPEN_ACCOUNTS = "com.overclocked.launcher.OPEN_ACCOUNTS"
        const val EXTRA_PREVIEW_NEXUS_INVITE = "com.overclocked.launcher.PREVIEW_NEXUS_INVITE"
    }

    /** Game id handed off from the lock screen, waiting to launch. */
    private val pendingLockGameId = MutableStateFlow<String?>(null)

    /** Update deep link (v0.4.2): bumped when the notification is tapped. */
    private val openUpdatesRequests = MutableStateFlow(0)
    private val autoDownloadUpdateRequests = MutableStateFlow(0)
    private val openAccountsRequests = MutableStateFlow(0)
    private val previewNexusInviteRequests = MutableStateFlow(0)

    private fun handleUpdateIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_UPDATES, false) != true) return
        intent.removeExtra(EXTRA_OPEN_UPDATES)
        openUpdatesRequests.value += 1
        if (intent.getBooleanExtra(EXTRA_AUTO_DOWNLOAD_UPDATE, false)) {
            intent.removeExtra(EXTRA_AUTO_DOWNLOAD_UPDATE)
            autoDownloadUpdateRequests.value += 1
        }
    }

    private fun handleAccountsIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_ACCOUNTS, false) != true) return
        intent.removeExtra(EXTRA_OPEN_ACCOUNTS)
        openAccountsRequests.value += 1
    }

    private fun handleNexusInvitePreviewIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_PREVIEW_NEXUS_INVITE, false) != true) return
        intent.removeExtra(EXTRA_PREVIEW_NEXUS_INVITE)
        previewNexusInviteRequests.value += 1
    }

    private fun handleLockIntent(intent: Intent?) {
        val gameId = intent?.getStringExtra(EXTRA_LAUNCH_GAME_ID) ?: return
        intent.removeExtra(EXTRA_LAUNCH_GAME_ID)
        pendingLockGameId.value = gameId
    }

    /**
     * Discord lite OAuth2 return (v0.4.5/B51): after the user approves
     * Rift in the browser, Discord redirects to
     * rift://discord-callback?code=...&state=... — the manifest
     * filter routes it here (onNewIntent when running, onCreate when
     * cold-started). A denied approval arrives as ?error=... and is
     * ignored; a code with a mismatched/missing state is rejected
     * inside [DiscordSocial.onLinkCodeReceived].
     */
    private fun handleDiscordIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "rift" || uri.host != "discord-callback") return
        if (uri.getQueryParameter("error") != null) return
        val code = uri.getQueryParameter("code") ?: return
        val state = uri.getQueryParameter("state") ?: return
        com.overclocked.launcher.data.DiscordSocial.onLinkCodeReceived(this, code, state)
    }
    /**
     * Incremented whenever the system re-delivers the HOME intent to this
     * already-running launcher (launchMode=singleTask). The composable
     * observes it and resets to the home screen — see the HOME INTENT
     * note on [LauncherApp].
     */
    private val homeResetRequests = MutableStateFlow(0)

    /**
     * Gamepad buttons, as counters the composable observes (v0.1.3): Y
     * (add-widgets picker), RB / LB (cycle tabs). R2 (quick-settings
     * panel) joined in v0.1.5 — KEYCODE_BUTTON_R2 is the right trigger,
     * a different keycode from the RB bumper (KEYCODE_BUTTON_R1), so the
     * two never clash. Activity-level [onKeyDown] handling — no
     * focus/selection model needed, so it works wherever the launcher
     * has focus. UNTESTED on real hardware: no Odin 3 / gamepad was
     * available for this build, so Chris needs to confirm Y / RB / LB /
     * R2 do what they should on-device.
     */
    private val yPressRequests = MutableStateFlow(0)
    private val nextTabRequests = MutableStateFlow(0)
    private val prevTabRequests = MutableStateFlow(0)
    private val quickSettingsRequests = MutableStateFlow(0)
    // v0.4.3: L2 opens the social panel (Steam + Discord friends).
    private val socialPanelRequests = MutableStateFlow(0)
    /** Build 35: X that no focused widget consumed (a pinned game handles its own). Opens the edit menu for whatever is focused. */
    private val xPressRequests = MutableStateFlow(0)
    @Volatile private var notificationsPanelOpen = false

    // 0.6.0 dual screen: hold Select + R1 moves controller focus to the other screen.
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        com.overclocked.launcher.volume.VolumeKeys.handleTouch(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (com.overclocked.launcher.volume.VolumeKeys.handle(this, event)) return true
        // While the control center overlay is up, keys go to it (even with Accessibility off)
        // and never reach the launcher behind it.
        if (com.overclocked.launcher.controlcenter.ControlCenterOverlay.isOpen) {
            com.overclocked.launcher.controlcenter.ControlCenterOverlay.dispatchExternalKey(event)
            return true
        }
        // Simulated bottom view: keys stay on this window, so the compact Control Center
        // gets L1 / R1 and the rest of its controller handling here.
        val dualSimBottom = com.overclocked.launcher.data.DualScreenBus.simulating.value &&
            com.overclocked.launcher.data.DualScreenPrefs.previewBottom.value
        if (com.overclocked.launcher.ui.dual.DualStickCombo.handle(event) ||
            com.overclocked.launcher.ui.dual.DualFocusCombo.handle(event)
        ) return true
        if (dualSimBottom && com.overclocked.launcher.data.DualScreenBus.bottomControlKeys?.invoke(event) == true) return true
        if (dualSimBottom && event.keyCode == KeyEvent.KEYCODE_BUTTON_A &&
            com.overclocked.launcher.data.DualScreenBus.bottomControlKeys != null
        ) {
            return super.dispatchKeyEvent(
                KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState)
            )
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT ->
                    com.overclocked.launcher.data.UiSounds.playFocus()
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                    com.overclocked.launcher.data.UiSounds.playSelect()
            }
        }
        // Artwork editor owns LB/RB before Compose or Back can treat them as leaving the editor.
        if (ArtworkShoulderBus.ownsShoulders &&
            (event.keyCode == KeyEvent.KEYCODE_BUTTON_L1 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R1)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val step = if (event.keyCode == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1
                ArtworkShoulderBus.onShoulder?.invoke(step)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (notificationsPanelOpen) {
                    com.overclocked.launcher.services.LauncherNotificationListener.clearAllNotifications()
                } else {
                    yPressRequests.value += 1
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                if (event.repeatCount == 0) xPressRequests.value += 1
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (event.repeatCount == 0) com.overclocked.launcher.data.UiSounds.playMenuMove()
                // Dual game view: RB cycles to the next game instead of switching tabs.
                if (com.overclocked.launcher.data.DualScreenBus.handleCycleKey(1)) return true
                // Artwork list / picker own the bumpers. Swallow leftovers so
                // Home / Games / Settings never receive them while those screens are open.
                if (ArtworkShoulderBus.ownsShoulders) return true
                nextTabRequests.value += 1
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                if (event.repeatCount == 0) com.overclocked.launcher.data.UiSounds.playMenuMove()
                // Dual game view: LB cycles to the previous game instead of switching tabs.
                if (com.overclocked.launcher.data.DualScreenBus.handleCycleKey(-1)) return true
                if (ArtworkShoulderBus.ownsShoulders) return true
                prevTabRequests.value += 1
                return true
            }
            // R2 (right trigger) opens the quick-settings panel (v0.1.5).
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                if (com.overclocked.launcher.ui.components.XyTriggerBus.ownsTriggers) {
                    if (event.repeatCount == 0) {
                        com.overclocked.launcher.ui.components.XyTriggerBus.onTrigger?.invoke(1)
                    }
                    return true
                }
                quickSettingsRequests.value += 1
                return true
            }
            // L2 (left trigger) opens the social panel (v0.4.3): Steam
            // + Discord friends. A different keycode from the LB bumper
            // (KEYCODE_BUTTON_L1), so the two never clash.
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                if (com.overclocked.launcher.ui.components.XyTriggerBus.ownsTriggers) {
                    if (event.repeatCount == 0) {
                        com.overclocked.launcher.ui.components.XyTriggerBus.onTrigger?.invoke(-1)
                    }
                    return true
                }
                socialPanelRequests.value += 1
                return true
            }
            // Testing aid: Select flips the single-screen dual preview (top / bottom)
            // on every tab and page, not only while Milestones or Achievements show a scene.
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                val bus = com.overclocked.launcher.data.DualScreenBus
                if (bus.simulating.value) {
                    if (event.repeatCount == 0) com.overclocked.launcher.data.DualScreenPrefs.flipPreview()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Physical Home key (v0.1.2): KEYCODE_HOME cannot be intercepted by
        // a regular app, but a default launcher IS the HOME intent's
        // target. With launchMode=singleTask the system re-delivers the
        // HOME intent to this running instance via onNewIntent — including
        // when the launcher is already in the foreground (sitting in
        // Settings, the library, or the drawer overlay) and when returning
        // from another app. That re-delivery is the signal to go home.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeResetRequests.value += 1
        }
        // Lock-screen handoff (v0.1.13): a game tapped on the lock
        // screen arrives here; the composable launches it once the
        // user has unlocked.
        handleLockIntent(intent)
        // Discord lite OAuth2 return (v0.4.5/B51).
        handleDiscordIntent(intent)
        // Update deep link (v0.4.2): the update notification opens the
        // launcher straight into Settings > About (the Updates section).
        handleUpdateIntent(intent)
        handleAccountsIntent(intent)
        handleNexusInvitePreviewIntent(intent)
    }

    /**
     * 0.5.8: re-assert immersive mode. The stock status bar
     * sometimes reappears after fingerprint unlock / launcher
     * load and stays until a swipe: unlock can regain window
     * focus without an ON_RESUME (the activity was already
     * resumed behind the keyguard), and a hide issued before
     * the keyguard dismissal animation finishes can be
     * overridden by the system. Re-applying on resume AND on
     * every focus regain (plus one delayed pass after focus,
     * for dismissals that complete after focus lands) covers
     * both. The same focus regain is also a Rift Radio
     * resume trigger (plus an ACTION_USER_PRESENT receiver
     * below): a background-paused radio must resume on
     * unlock even when no ON_RESUME fires. BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
     * stays: the Control Center edge handle relies on
     * swipe-revealed transient bars, and Rift's own status
     * pill is Compose-drawn (StatusBarContent), unaffected
     * by system bar state.
     */
    internal fun applyImmersive(why: String) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        Log.d("RiftInsets", "reapply why=$why")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Rift Radio (round 3): feed raw focus state for the
        // post-unlock guard re-check; a focus regain is also
        // an unlock resume trigger (handled inside).
        com.overclocked.launcher.data.RiftRadio.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        applyImmersive("focus")
        // The keyguard dismissal animation can finish after
        // focus lands and restore the bars over the hide
        // above; one delayed pass, still focus-guarded,
        // catches that ordering. The radio gets the same
        // delayed pass (its own bounded retry covers the
        // rest).
        window.decorView.postDelayed(
            {
                if (hasWindowFocus()) {
                    applyImmersive("focus")
                    com.overclocked.launcher.data.RiftRadio.onWindowFocusRegained()
                }
            },
            350L,
        )
    }

    /**
     * Keyguard dismissal (fingerprint/PIN unlock): the
     * definitive "user is present" signal. Resumes a
     * background-paused Rift Radio from the same spot; a
     * user pause is never touched (the radio decides).
     */
    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                com.overclocked.launcher.data.RiftRadio.onUserPresent()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersive("resume")
        // Build 37: the mode set can change (external display, power saver), so ask again on every return.
        com.overclocked.launcher.perf.RefreshRate.requestHighest(this)
        // v0.4.5/B54: returning to the launcher means the game is
        // over (or backgrounded) — clear Rich Presence. Idempotent;
        // the UsageStats watcher re-publishes if a game is still
        // in the foreground.
        com.overclocked.launcher.data.DiscordSocial.clearOwnActivity()
        com.overclocked.launcher.data.Retroshelf.onForeground(this)
        com.overclocked.launcher.data.Ochq.onForeground(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Build 37: debug builds log disk and network work on the main thread (never crashes).
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build()
            )
        }
        super.onCreate(savedInstanceState)
        com.overclocked.launcher.data.CallSound.init(applicationContext)
        com.overclocked.launcher.data.UiSounds.reload(applicationContext)
        // Joystick light self-repair: fix light keys left in a format the device does not use (see JoystickLight.repair).
        Thread { com.overclocked.launcher.controlcenter.JoystickLight.repair(applicationContext) }.start()
        // v0.4.5/B60: Discord Social SDK requires its engine Activity
        // before any native Client use — it stores the Activity,
        // initializes WebRTC's ContextUtils, and calls
        // nativeSetContext(appContext). Without this, the SDK's
        // DiscordRpcClient crashes with an NPE in resolveServiceIntent
        // (getPackageManager on a null Context) when Client::Connect
        // tries the RPC connection (~30 s after the browser returns
        // from Authorize). B59 was the first fresh SDK link to reach
        // Connect; B58 never got there (lite-linked). One call, in
        // onCreate, covers every path that can reach Connect.
        runCatching {
            com.discord.socialsdk.DiscordSocialSdkInit.setEngineActivity(this)
        }
        handleLockIntent(intent)
        handleDiscordIntent(intent)
        handleUpdateIntent(intent)
        handleAccountsIntent(intent)
        handleNexusInvitePreviewIntent(intent)
        runCatching {
            registerReceiver(
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                Context.RECEIVER_NOT_EXPORTED,
            )
        }
        com.overclocked.launcher.perf.RefreshRate.requestHighest(this)
        setContent {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().then(
                        if (notificationsPanelOpen) Modifier.blur(10.dp) else Modifier,
                    ),
                ) {
                LauncherApp(
                    homeResetRequests, yPressRequests, nextTabRequests, prevTabRequests,
                    quickSettingsRequests, socialPanelRequests, pendingLockGameId, xPressRequests,
                    openUpdatesRequests = openUpdatesRequests,
                    autoDownloadUpdateRequests = autoDownloadUpdateRequests,
                    openAccountsRequests = openAccountsRequests,
                    previewNexusInviteRequests = previewNexusInviteRequests,
                    onNotificationsOpenChanged = { notificationsPanelOpen = it },
                )
                }
                com.overclocked.launcher.volume.VolumeOverlayHost()
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(userPresentReceiver) }
        com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
        super.onDestroy()
    }
}

/**
 * Top-level screens.
 *
 * HOME NAVIGATION BUG (v0.1.0) — ROOT CAUSE: top-level navigation used a
 * NavController bottom-nav pattern (`popUpTo(start) { saveState = true }`
 * + `launchSingleTop` + `restoreState = true`), while a fourth
 * destination (the old standalone Edit screen, retired in v0.1.4)
 * was pushed with NO popUpTo/launchSingleTop, so it could
 * stack repeatedly. With saved-state restore in the mix, a Home tap could
 * restore a stale saved back-stack entry instead of landing on the home
 * screen — intermittent because it depended on the exact tap sequence.
 * FIX: no NavController for top-level screens at all. The current screen
 * is plain state; tapping Home unconditionally sets it to HOME, which
 * always renders the selected home style. There is no back stack to get
 * out of sync, so Home can never "bug out".
 *
 * HOME INTENT (v0.1.2): the same plain state is what makes the physical
 * Home key work. [MainActivity.onNewIntent] bumps [homeResetRequests]
 * on every HOME intent re-delivery, and [goHome] below resets screen +
 * drawer + launch sheet together, so a Home press from anywhere (another
 * app, Settings, the library, the drawer) always lands on the home page
 * — never a stale screen, the drawer, or Settings.
 */
private enum class Screen { HOME, LIBRARY, APPS, SETTINGS, ARTWORK, PLATFORMS, SOCIAL }

/**
 * A removal waiting on the user's confirmation (v0.1.3, item 6): the
 * minus badge never removes on tap alone — it opens a dialog asking
 * "Are you sure you want to remove?" first.
 */
internal data class PendingRemoval(val title: String, val onConfirm: () -> Unit)

/**
 * What the SteamGridDB artwork browser is browsing (v0.1.8, item 7):
 * one game or one console. [targetKey] is the save key — `game-<id>`
 * or `console-<SYSTEM>` — so the chosen image lands in the same
 * place a scrape would put it.
 */
internal data class ArtworkBrowserTarget(
    val title: String,
    val initialQuery: String,
    val targetKey: String,
    val isConsole: Boolean,
    val gameId: String?,
    val system: GameSystem?,
    /** Build 35: set when the picture is for an Android app's icon. */
    val appPackage: String? = null
) {
    companion object {
        fun forApp(label: String, packageName: String) = ArtworkBrowserTarget(
            title = label,
            initialQuery = label,
            targetKey = "app-$packageName",
            isConsole = false,
            gameId = null,
            system = null,
            appPackage = packageName
        )
        fun forGame(game: GameEntry) = ArtworkBrowserTarget(
            title = game.title,
            initialQuery = game.title,
            targetKey = "game-${game.id}",
            isConsole = false,
            gameId = game.id,
            system = null
        )
        fun forConsole(system: GameSystem) = ArtworkBrowserTarget(
            title = system.label,
            initialQuery = system.label,
            targetKey = "console-${system.name}",
            isConsole = true,
            gameId = null,
            system = system
        )
    }
}

/** What the per-tile artwork fit editor is editing (v0.1.8, item 12b). */
internal data class ArtworkFitTarget(
    val title: String,
    val artPath: String?,
    val isConsole: Boolean,
    val gameId: String?,
    val system: GameSystem?,
    val currentFit: ArtworkFit
) {
    companion object {
        fun forGame(game: GameEntry, artPath: String?, fit: ArtworkFit) = ArtworkFitTarget(
            title = game.title,
            artPath = artPath,
            isConsole = false,
            gameId = game.id,
            system = null,
            currentFit = fit
        )
        fun forConsole(system: GameSystem, artPath: String?, fit: ArtworkFit) = ArtworkFitTarget(
            title = system.label,
            artPath = artPath,
            isConsole = true,
            gameId = null,
            system = system,
            currentFit = fit
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun LauncherApp(
    homeResetRequests: MutableStateFlow<Int>,
    yPressRequests: MutableStateFlow<Int>,
    nextTabRequests: MutableStateFlow<Int>,
    prevTabRequests: MutableStateFlow<Int>,
    quickSettingsRequests: MutableStateFlow<Int>,
    // v0.4.3 (social panel): bumped when L2 is pressed.
    socialPanelRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    pendingLockGameId: MutableStateFlow<String?> = MutableStateFlow(null),
    xPressRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    // v0.4.2 (updates): bumped when the update notification is tapped.
    openUpdatesRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    autoDownloadUpdateRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    openAccountsRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    previewNexusInviteRequests: MutableStateFlow<Int> = MutableStateFlow(0),
    onNotificationsOpenChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    // v0.3.1: the analog sticks drive focus like the D-pad on every tab.
    com.overclocked.launcher.ui.components.StickNavEffect()
    // v0.4.3: start the Discord client layer once (idempotent) — it
    // observes the stored Discord client ID and drives the tab's
    // link state. B55-strict: init is link-state only; the native
    // Discord client starts only on Link tap, or to restore an
    // existing SDK-linked session when the Discord tab opens —
    // never on the startup path.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.overclocked.launcher.data.DiscordSocial.init(context)
        // B62: RetroAchievements — loads the stored username (if any)
        // into the sign-in state; never touches the network.
        com.overclocked.launcher.data.RetroAchievements.init(context)
        com.overclocked.launcher.data.Retroshelf.init(context)
        com.overclocked.launcher.data.Ochq.init(context)
        com.overclocked.launcher.data.CompatReports.init(context)
        com.overclocked.launcher.data.GamerCardStore.init(context)
        com.overclocked.launcher.data.RiftThemeStore.init(context)
        com.overclocked.launcher.data.ThemeLayoutStore.init(context)
        com.overclocked.launcher.data.RiftCustomizationStore.init(context)
    }
    val customization by com.overclocked.launcher.data.RiftCustomizationStore.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(customization.revision, customization.titleFontPath, customization.bodyFontPath) {
        com.overclocked.launcher.data.RiftCustomizationStore.applyFonts(context, customization)
        com.overclocked.launcher.data.RiftCustomizationStore.applyColors(customization)
    }
    val scope = rememberCoroutineScope()
    val repository = remember { LauncherRepository(context.applicationContext) }
    androidx.compose.runtime.SideEffect { com.overclocked.launcher.data.ThemeLayoutStore.repository = repository }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Rift Resume (0.6.0 track): shared resume UI state — the
    // tracked session, its liveness, tile bounds for the dive
    // origin, and the seal/dive animation drivers. Tiles read
    // it through LocalResumeUi.
    val resumeUi = remember { ResumeUiState() }
    val resumeMotionReduced = rememberResumeMotionReduced()
    val resumeOptOuts by repository.resumeOptOuts.collectAsState(initial = emptySet())
    LaunchedEffect(repository) {
        repository.activeSession.collect { session ->
            resumeUi.session = session
            if (session == null) {
                // Fix #4: a session ending unpaints the
                // cracks — record why, so a future
                // "cracks vanished" report names its path.
                ResumeDiagnostics.record(
                    "paint-cleared",
                    "why=session-ended state=${resumeUi.runningState}",
                )
                resumeUi.runningState = RunningState.UNKNOWN
                resumeUi.lastAliveTargetKey = null
            }
        }
    }

    // Rift Resume fix #3: one liveness resolution path for
    // regain, restored sessions, Tier 1 task-removal events,
    // and focus failures. Death folds only on positive proof
    // confirmed by a second read (ResumeLogic.decideFold);
    // every read and decision lands in ResumeDiagnostics so
    // the next on-device failure names its deciding signal.
    fun captureLeaveSnapshot(
        session: PlaySession?,
        source: String,
        enteringGame: Boolean = false,
    ) {
        if (session == null || session.packageName == null) return
        val snapshot = ResumeLogic.LeaveSnapshot(
            targetKey = session.targetKey,
            packageName = session.packageName,
            taskId = session.taskId,
            leftAtUptimeMs = android.os.SystemClock.uptimeMillis(),
            // A dive is entering the game: the session reads
            // suspended until markSessionResumed lands, but
            // the leave evidence is "user went into the game".
            wasSuspended = !enteringGame && session.suspendedAtEpochMs > 0L,
        )
        resumeUi.leaveSnapshot = snapshot
        resumeUi.leftSessionKey = session.targetKey
        // Fix #4: leaving from inside the game is positive
        // alive evidence. Record it as last-known-alive so
        // the tap gate and diagnostics carry it even when
        // both liveness tiers read blind at regain (Chris's
        // Dec 15 diagnostics: Tier 1 INVALID, Tier 2
        // UNKNOWN, painted=UNKNOWN — lastAlive was never
        // set, so nothing downstream could tell the session
        // had been verified running moments earlier).
        if (!snapshot.wasSuspended) {
            resumeUi.lastAliveTargetKey = session.targetKey
        }
        ResumeDiagnostics.record(
            "leave-snapshot",
            "source=$source wasSuspended=${snapshot.wasSuspended} " +
                ResumeDiagnostics.sessionSummary(session),
        )
    }

    suspend fun resolveSessionLiveness(
        session: PlaySession,
        reason: String,
    ): ResumeLogic.LivenessDecision {
        val resolved = repository.resolveAndPersistSessionClasses(session)
        var tier1First = ResumeLogic.Tier1Read.INVALID
        var tier1Second: ResumeLogic.Tier1Read? = null
        val tier1Enabled = repository.enhancedAccessEnabled.first()
        if (tier1Enabled) {
            val healthy = EnhancedAccess.ensureHealthy()
            ResumeDiagnostics.record(
                "liveness",
                "reason=$reason tier1Enabled=true healthy=$healthy " +
                    "helperState=${EnhancedAccess.state.value} route=${EnhancedAccess.currentRoute()}",
            )
            if (healthy) {
                val read1 = EnhancedAccess.readSessionTask(resolved)
                tier1First = read1.read
                read1.task?.let {
                    repository.updateSessionTaskIdentity(it.taskId, it.topClass)
                }
                if (tier1First == ResumeLogic.Tier1Read.ABSENT) {
                    kotlinx.coroutines.delay(900)
                    val read2 = EnhancedAccess.readSessionTask(resolved)
                    tier1Second = read2.read
                    read2.task?.let {
                        repository.updateSessionTaskIdentity(it.taskId, it.topClass)
                    }
                }
            }
        } else {
            ResumeDiagnostics.record("liveness", "reason=$reason tier1Enabled=false")
        }
        val tier2First = repository.runningStateFor(resolved)
        var tier2Second: RunningState? = null
        val needsSecond = tier1First != ResumeLogic.Tier1Read.PRESENT &&
            (tier1First == ResumeLogic.Tier1Read.ABSENT ||
                tier2First == RunningState.DEAD || tier2First == RunningState.UNKNOWN)
        if (needsSecond) {
            kotlinx.coroutines.delay(
                if (tier2First == RunningState.UNKNOWN) ResumeLogic.LAG_GRACE_MS else 900L,
            )
            tier2Second = repository.runningStateFor(resolved)
        }
        val decision = ResumeLogic.decideFold(tier1First, tier1Second, tier2First, tier2Second)
        resumeUi.runningState = ResumeLogic.paintedState(resumeUi.runningState, decision)
        if (decision.state == RunningState.ALIVE) {
            resumeUi.lastAliveTargetKey = resolved.targetKey
        }
        ResumeDiagnostics.record(
            "liveness-decision",
            "reason=$reason state=${decision.state} fold=${decision.fold} " +
                "why=${decision.reason} tier1=$tier1First/$tier1Second " +
                "tier2=$tier2First/$tier2Second painted=${resumeUi.runningState} " +
                ResumeDiagnostics.sessionSummary(resolved),
        )
        return decision
    }

    fun clearSealIfCurrent(armedAt: Long, why: String) {
        if (armedAt > 0L && resumeUi.sealStartMs == armedAt) {
            ResumeDiagnostics.record(
                "seal-played",
                "why=$why elapsedMs=${android.os.SystemClock.uptimeMillis() - armedAt} " +
                    "visibleStart=${resumeUi.sealVisibleStartMs} " +
                    "target=${resumeUi.sealTargetKey}",
            )
            resumeUi.sealTargetKey = null
            resumeUi.sealPackage = null
            resumeUi.sealStartMs = 0L
            resumeUi.sealVisibleStartMs = 0L
            // Fix #4: if clearing the seal unpaints the
            // cracks, name it. #116's cracks vanished ~1 s
            // after Home with no readout line explaining
            // why; every unpaint path now records itself.
            val s = resumeUi.session
            if (s != null && !resumeUi.cracksPainted(s.targetKey, s.packageName)) {
                ResumeDiagnostics.record(
                    "paint-cleared",
                    "why=seal-cleared:$why state=${resumeUi.runningState} " +
                        ResumeDiagnostics.sessionSummary(s),
                )
            }
        }
    }

    /**
     * Fix #4: wait until the armed seal has visibly played
     * (its tile composed on screen and the draw-in elapsed),
     * or the visible window expires unseen. #116 cleared
     * the seal on a fixed SEAL_MS + 150 timer from arm time,
     * so the animation could finish — or never start —
     * before the tile was ever on screen.
     */
    suspend fun awaitSealVisibleDone(armedAt: Long) {
        if (armedAt <= 0L) return
        while (resumeUi.sealStartMs == armedAt) {
            val now = android.os.SystemClock.uptimeMillis()
            when (ResumeLogic.sealGate(armedAt, resumeUi.sealVisibleStartMs, now)) {
                ResumeLogic.SealGate.START -> {
                    val remaining = (resumeUi.sealVisibleStartMs + ResumeMath.SEAL_MS + 150L - now)
                        .coerceAtLeast(0L)
                    if (remaining == 0L) return
                    kotlinx.coroutines.delay(minOf(remaining, 100L))
                }
                ResumeLogic.SealGate.WAIT -> kotlinx.coroutines.delay(100L)
                ResumeLogic.SealGate.EXPIRED -> {
                    if (resumeUi.sealVisibleStartMs == 0L) {
                        ResumeDiagnostics.record(
                            "seal-skipped",
                            "why=offpage armedAt=$armedAt target=${resumeUi.sealTargetKey}",
                        )
                    }
                    return
                }
            }
        }
    }

    suspend fun foldSessionAfterSeal(session: PlaySession, why: String) {
        val armedAt = resumeUi.sealStartMs
        val sealPlaying = armedAt > 0L && resumeUi.sealTargetKey == session.targetKey
        if (sealPlaying) {
            // Fix #4: the seal earned by leave evidence plays
            // visibly before the fold unpaints — wait for the
            // visible draw-in, bounded by the visible window
            // so an off-page tile cannot stall the fold.
            awaitSealVisibleDone(armedAt)
            clearSealIfCurrent(armedAt, "fold:$why")
        }
        ResumeDiagnostics.record(
            "fold",
            "why=$why " + ResumeDiagnostics.sessionSummary(session),
        )
        ResumeDiagnostics.record(
            "paint-cleared",
            "why=fold:$why " + ResumeDiagnostics.sessionSummary(session),
        )
        resumeUi.runningState = RunningState.DEAD
        resumeUi.lastAliveTargetKey = null
        repository.endPlaySession()
    }

    suspend fun applyLivenessDecision(
        session: PlaySession,
        decision: ResumeLogic.LivenessDecision,
        reason: String,
    ) {
        if (decision.fold) {
            foldSessionAfterSeal(session, reason)
        } else {
            repository.markSessionSuspended()
            val armedAt = resumeUi.sealStartMs
            if (armedAt > 0L && resumeUi.sealTargetKey == session.targetKey) {
                scope.launch {
                    // Fix #4: clear only after the seal has
                    // visibly played (or the off-page window
                    // expires) — never on a blind timer.
                    awaitSealVisibleDone(armedAt)
                    clearSealIfCurrent(armedAt, "regain:$reason")
                }
            }
            ResumeDiagnostics.record(
                "suspended",
                "reason=$reason state=${decision.state} " +
                    ResumeDiagnostics.sessionSummary(session),
            )
        }
    }

    // Rift Resume Tier 1 (enhanced device access, consent-gated,
    // default OFF): the root helper's task snapshot is the
    // liveness ground truth and its setFocusedTask is the
    // Recents-equivalent resume. Tier 2 (UsageStats + launcher
    // intent) runs whenever Tier 1 is off or unhealthy.
    EnhancedAccess.init(context)

    // Rift Radio (0.6.0 track): home-screen music in the status
    // pill. Init loads the cached manifest + download state and
    // starts playback when the radio was left on.
    com.overclocked.launcher.data.RiftRadio.init(context)
    val enhancedEnabled by repository.enhancedAccessEnabled.collectAsState(initial = false)
    LaunchedEffect(enhancedEnabled) {
        if (enhancedEnabled) EnhancedAccess.start() else EnhancedAccess.stop()
    }
    LaunchedEffect(Unit) {
        EnhancedAccess.events.collect { event ->
            when (event) {
                is EnhancedAccess.HelperEvent.TaskRemoved -> {
                    val s = resumeUi.session
                    ResumeDiagnostics.record(
                        "tier1-event",
                        "taskRemoved=${event.taskId} sessionTask=${s?.taskId} " +
                            ResumeDiagnostics.sessionSummary(s),
                    )
                    if (s != null && s.taskId == event.taskId) {
                        // Fix #3: a removal event is one read,
                        // not proof. #113 folded on the event
                        // alone; a helper snapshot error could
                        // broadcast removals for live tasks.
                        // Confirm through the two-read
                        // resolution before folding.
                        scope.launch {
                            kotlinx.coroutines.delay(900)
                            val current = resumeUi.session
                            if (current != null && current.taskId == event.taskId) {
                                val decision = resolveSessionLiveness(current, "task-removed-event")
                                applyLivenessDecision(current, decision, "task-removed-event")
                            }
                        }
                    }
                }
                is EnhancedAccess.HelperEvent.TopChanged -> {
                    val s = resumeUi.session
                    if (s != null && s.taskId == event.taskId) {
                        repository.updateSessionTaskIdentity(event.taskId, event.topClass)
                    }
                }
                is EnhancedAccess.HelperEvent.FocusChanged -> Unit
            }
        }
    }

    // A session that appears without a regain (process-death
    // restore, first composition) still needs a liveness
    // verdict: without it the cracks stay hidden forever. A
    // fresh launch (started seconds ago, never suspended) is
    // owned by the regain handler, not this effect.
    LaunchedEffect(resumeUi.session?.targetKey) {
        val s = resumeUi.session ?: return@LaunchedEffect
        if (resumeUi.runningState == RunningState.ALIVE) return@LaunchedEffect
        val restored = s.suspendedAtEpochMs != 0L ||
            System.currentTimeMillis() - s.startedEpochMs > 60_000
        if (!restored) return@LaunchedEffect
        val decision = resolveSessionLiveness(s, "restored-session")
        applyLivenessDecision(s, decision, "restored-session")
    }

    /** Zero-duration activity transition so the game appears behind the launch animation. */
    fun startActivityNoTransition(intent: Intent) {
        val activity = context as android.app.Activity
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            activity.overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            activity.overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        val opts = android.app.ActivityOptions.makeCustomAnimation(activity, 0, 0)
        activity.startActivity(intent, opts.toBundle())
        @Suppress("DEPRECATION")
        activity.overridePendingTransition(0, 0)
    }

    /** Fade the launch overlay back to Home after a failed handoff. */
    suspend fun fadeDiveOverlayBack(veilOverlay: Boolean) {
        if (veilOverlay) {
            com.overclocked.launcher.ui.components.DiveVeilOverlay.fadeOutAndRemove(180L)
        } else if (resumeUi.diveActive) {
            kotlinx.coroutines.withTimeoutOrNull(220) {
                resumeUi.diveFade.animateTo(0f, tween(180))
            }
        }
        com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
        resumeUi.diveActive = false
        resumeUi.diveCapturing = false
        resumeUi.diveHolding = false
        resumeUi.diveFired = false
        resumeUi.diveOverlayLive = false
        resumeUi.diveTargetKey = null
        resumeUi.diveBounds = null
        resumeUi.diveHome = null
        resumeUi.diveArt = null
        resumeUi.diveElapsedMs = 0f
    }

    /** Abort a dive that has not fired yet (Home / Back mid-dive). */
    fun cancelDive() {
        if ((!resumeUi.diveActive && !resumeUi.diveCapturing) || resumeUi.diveFired) return
        com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
        resumeUi.diveActive = false
        resumeUi.diveCapturing = false
        resumeUi.diveHolding = false
        resumeUi.diveTargetKey = null
        resumeUi.diveBounds = null
        resumeUi.diveHome = null
        resumeUi.diveArt = null
        scope.launch {
            resumeUi.diveProgress.snapTo(0f)
            resumeUi.diveFade.snapTo(1f)
            repository.markSessionSuspended()
        }
    }

    // Persisted settings.
    // v0.1.12: home styles are retired — the stored style is read
    // only by the one-time migration in the repository, never here.
    val pinnedItems by repository.pinnedItems.collectAsState(initial = emptyList())
    val homeWidgets by repository.homeWidgets.collectAsState(initial = emptyList())
    // 0.5.5 home pages: layout mode + pages (page 0 = original home).
    val homeLayoutMode by repository.homeLayoutMode.collectAsState(initial = HomeLayoutMode.SCROLL_DOWN)
    val homePages by repository.homePages.collectAsState(initial = emptyList())
    var currentHomePage by remember { mutableStateOf(0) }
    // Measured home viewport in layout dp (the scaled-density dp
    // the home column is measured in). The add-widget preview and
    // the continuous canvas read this so their grid math is the
    // real home grid's, never LocalConfiguration system dp.
    var homeViewportWidthDp by remember { mutableStateOf(0f) }
    var homeViewportHeightDp by remember { mutableStateOf(0f) }
    LaunchedEffect(homeLayoutMode, homePages.size) {
        if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN) {
            currentHomePage = 0
            return@LaunchedEffect
        }
        // Bug 8 (Dec 20 retest): Add widget from page 2
        // intermittently jumped back to page 1. A transient
        // empty pages emission during a repository write
        // (widget add rewrites the same preferences the pages
        // flow maps) clamped the page to 0 here, and the real
        // emission that followed never restored it. An empty
        // emission is never a real page count — the home
        // always has at least one page — so it must not move
        // the current page. Real shrinks (page deletion) set
        // the page explicitly in deleteHomePage and still
        // clamp correctly below.
        if (homePages.isEmpty()) {
            RiftEditFocus.log("pages clamp skipped: transient empty pages emission")
            return@LaunchedEffect
        }
        // PAGES also allows homePages.size: the add-a-page ghost.
        val clamped = currentHomePage.coerceIn(
            0,
            if (homeLayoutMode == HomeLayoutMode.PAGES) homePages.size
            else (homePages.size - 1).coerceAtLeast(0)
        )
        if (clamped != currentHomePage) {
            RiftEditFocus.log(
                "pages clamp $currentHomePage -> $clamped (size=${homePages.size} mode=$homeLayoutMode)"
            )
            currentHomePage = clamped
        }
    }
    val emulatorChoices by repository.emulatorChoices.collectAsState(initial = emptyMap())
    val uiScale by repository.uiScale.collectAsState(initial = LauncherRepository.DEFAULT_UI_SCALE)
    // v0.3.4, item 1: start from the stored accent (a short blocking read, the
    // same source the control center uses) so the status pill and every
    // accent surface never flash the default pink before the flow emits.
    val initialAccent = remember {
        runCatching {
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(400) { repository.accentArgb.first() }
            }
        }.getOrNull() ?: LauncherRepository.DEFAULT_ACCENT_ARGB
    }
    val accentArgb by repository.accentArgb.collectAsState(initial = initialAccent)
    val userName by repository.userName.collectAsState(initial = "")
    val dockSize by repository.dockSize.collectAsState(initial = DockSize.STANDARD)
    // v0.2.0, item 9: labels under the dock icons, independent of
    // the dock size (labels on = the old size behavior).
    val dockShowLabels by repository.dockShowLabels.collectAsState(initial = true)
    // v0.2.0, item 8: how the battery shows in the status bar.
    val batteryDisplay by repository.batteryDisplay.collectAsState(
        initial = BatteryDisplayMode.ICON_AND_PERCENT
    )
    val dockPosition by repository.dockPosition.collectAsState(initial = DockPosition.LEFT)
    val romFolders by repository.romFolders.collectAsState(initial = emptyMap())
    val parentRomFolder by repository.parentRomFolder.collectAsState(initial = null as String?)
    val parentMatchedSystems by repository.parentMatchedSystems.collectAsState(initial = emptySet())
    val gamesGridColumns by repository.gamesGridColumns.collectAsState(initial = 7)
    // v0.1.9: console tile label position (item 5), per-system game
    // counts (item 6), per-console tile spans (item 2), and the
    // console games menu view (item 7).
    val consoleLabelPosition by repository.consoleLabelPosition.collectAsState(
        initial = ConsoleLabelPosition.UNDERNEATH
    )
    val showGameCounts by repository.showGameCounts.collectAsState(initial = true)
    val consoleGamesArtSize by repository.consoleGamesArtSize.collectAsState(initial = ConsoleGridArtSize.LARGE)
    val statGridCols by repository.statGridCols.collectAsState(initial = emptyMap())
    val consoleTileSpans by repository.consoleTileSpans.collectAsState(initial = emptyMap())
    val consoleGamesLayout by repository.consoleGamesLayout.collectAsState(initial = GamesViewMode.GRID)
    val libraryViewMode by repository.libraryViewMode.collectAsState(initial = GamesViewMode.GRID)
    val appCategoryOverrides by repository.appCategoryOverrides.collectAsState(initial = emptyMap())
    val romGames by repository.scannedGames.collectAsState(initial = emptyList())
    // v0.3.4: the Steam / PC folder's games: front-end shortcuts + manual entries.
    val manualPcGames by repository.manualPcGames.collectAsState(initial = emptyList())
    var shortcutPcGames by remember { mutableStateOf<List<GameEntry>>(emptyList()) }
    // v0.4.0: + games imported from the DroidDeck sync folder (deduped).
    val importedPcGames by repository.importedPcGames.collectAsState(initial = emptyList())
    val droidDeckFolder by repository.droidDeckFolder.collectAsState(initial = null)
    val scannedGames = remember(romGames, manualPcGames, shortcutPcGames, importedPcGames) {
        romGames + com.overclocked.launcher.data.PcLibrary.combine(shortcutPcGames, manualPcGames, importedPcGames)
    }
    val hiddenGameIds by repository.hiddenGameIds.collectAsState(initial = emptySet())
    val playtimeRaw by repository.playtime.collectAsState(initial = emptyMap())
    // 0.5.7: milestone checks wait for the first REAL playtime +
    // library values. Checking against the flows' initial empty
    // values seeds MilestoneTracker's seen set empty, and the
    // real data landing a moment later then toasts every
    // historical milestone at once (the first-0.5.6-load bunch).
    var milestoneDataReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repository.playtime.first()
        repository.scannedGames.first()
        // 0.6.0 milestones: seed the day ledger / seasons /
        // tracking-start stamp before the first evaluation.
        repository.ensureMilestoneTracking()
        milestoneDataReady = true
    }
    // 0.6.0 milestones expansion inputs.
    val milestoneDayLedger by repository.dayLedger.collectAsState(initial = emptyMap())
    val milestoneEventFlags by repository.milestoneEventFlags.collectAsState(initial = emptySet())
    val milestoneComebackGames by repository.comebackGameIds.collectAsState(initial = emptySet())
    val milestoneSeasons by repository.milestoneSeasons.collectAsState(initial = emptySet())
    val milestoneWindowMinutes by repository.milestoneWindowMinutes.collectAsState(initial = emptyMap())
    val milestoneCustomArtGames by repository.customArtGameIds.collectAsState(initial = emptySet())
    val milestoneTrackingStartMs by repository.milestoneTrackingStartMs.collectAsState(initial = 0L)
    val raAwardedCount by com.overclocked.launcher.data.RiftPoints.awardedCount.collectAsState()
    // Shutterbug: capture count is null (unknown) without media
    // permission — never shown as zero.
    var capturesCount by remember { mutableStateOf<Int?>(null) }
    var capturesRefreshTick by remember { mutableStateOf(0) }
    val capturesPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { capturesRefreshTick++ }
    LaunchedEffect(milestoneDataReady, capturesRefreshTick) {
        if (!milestoneDataReady) return@LaunchedEffect
        capturesCount = withContext(Dispatchers.IO) {
            com.overclocked.launcher.data.RecentCaptures.countAll(context)
        }
    }
    // v0.3.3: Game-vs-App classification: per-app overrides, and the
    // home Games widget's style.
    val appGameOverrides by repository.appGameOverrides.collectAsState(initial = emptyMap())
    val gamesWidgetStyle by repository.gamesWidgetStyle.collectAsState(
        initial = com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART
    )
    val homeBackground by repository.homeBackground.collectAsState(
        initial = com.overclocked.launcher.data.HomeBackground()
    )
    // B70: the lock screen's background (override, or home when unset).
    val lockBackground by repository.lockBackground.collectAsState(
        initial = com.overclocked.launcher.data.HomeBackground()
    )
    val gameDriveModes by repository.gameDriveModes.collectAsState(initial = emptyMap())
    // v0.4.5 (wave 1): per-game fan modes, beaten marks, playlists, first-seen dates.
    val gameFanModes by repository.gameFanModes.collectAsState(initial = emptyMap())
    val beatenGameIds by repository.beatenGameIds.collectAsState(initial = emptySet())
    val playlists by repository.playlists.collectAsState(initial = emptyList())
    val gameFirstSeen by repository.gameFirstSeen.collectAsState(initial = emptyMap())
    val consoleDefaultEmulators by repository.consoleDefaultEmulators.collectAsState(initial = emptyMap())
    val emulatorCatalog by DownloadsHub.emulatorCatalog(context).collectAsState(initial = EmulatorCatalog.entries)
    var downloadsConsole by remember { mutableStateOf<GameSystem?>(null) }
    val consoleDriveModes by repository.consoleDriveModes.collectAsState(initial = emptyMap())
    val batterySamples by repository.batterySamples.collectAsState(initial = emptyList())
    val finishedPlaySessionsState = repository.finishedPlaySessions.collectAsState(initial = emptyList())
    val finishedPlaySessions by finishedPlaySessionsState
    val allGamesLibraryViewState = repository.allGamesLibraryView.collectAsState(initial = "grid")
    val allGamesLibraryView by allGamesLibraryViewState
    // 0.5.6: Rift update state for the Updates home widget (the
    // same flow the Settings Updates section reads).
    val updateState by repository.updateState.collectAsState(initial = AppUpdate.UpdateState())
    val statsStripVisible by repository.statsStripVisible.collectAsState(initial = true)
    val hiddenStats by repository.hiddenStats.collectAsState(initial = emptySet())
    val statSizes by repository.statSizes.collectAsState(initial = emptyMap())
    val statOrder by repository.statOrder.collectAsState(initial = listOf("storage", "games"))
    val driveModeCompact by repository.driveModeCompact.collectAsState(initial = false)
    val driveModeVisible by repository.driveModeVisible.collectAsState(initial = true)
    val driveModeSize by repository.driveModeSize.collectAsState(initial = TileSize(1f, 64f))
    val drawerLayout by repository.drawerLayout.collectAsState(initial = DrawerLayout.GRID)
    val controllerType by repository.controllerType.collectAsState(initial = ControllerType.XBOX_360)
    // v0.1.5 settings: dock auto-hide, 12/24-hour clock, SteamGridDB key,
    // artwork maps, quick-settings toggle set, hero / Essential clock
    // geometry, and keep-screen-on.
    val dockAutoHide by repository.dockAutoHide.collectAsState(initial = DockAutoHide.OFF)
    val clock24Hour by repository.clock24Hour.collectAsState(initial = false)
    val reduceEffects by repository.reduceEffects.collectAsState(initial = false)
    val favoriteAppPackages by repository.favoriteAppPackages.collectAsState(initial = emptySet())
    val showControllerHints by repository.showControllerHints.collectAsState(initial = true)
    val steamGridDbKey by repository.steamGridDbKey.collectAsState(initial = "")
    // v0.4.3: social panel credentials (Steam Web API key + SteamID64,
    // Discord app client ID). Collected here so Settings can edit them.
    val steamId64 by repository.steamId64Flow.collectAsState(initial = "")
    val steamDisplayName by repository.steamDisplayNameFlow.collectAsState(initial = "")
    val discordClientId by repository.discordClientIdFlow.collectAsState(initial = "")
    val savedGameArtwork by repository.gameArtwork.collectAsState(initial = emptyMap())
    val appArtwork by repository.appArtwork.collectAsState(initial = emptyMap())
    // v0.4.0: DroidDeck's exported images/ cover is the offline fallback art.
    val gameArtwork = remember(savedGameArtwork, importedPcGames) {
        importedPcGames.filter { it.imageUri != null }
            .associate { com.overclocked.launcher.data.SteamImport.entryId(it) to it.imageUri!! } + savedGameArtwork
    }
    val consoleArtwork by repository.consoleArtwork.collectAsState(initial = emptyMap())
    // v0.2.3, bug 41: Hero / Logo slots (Icon = gameArtwork / consoleArtwork).
    val gameHeroArtwork by repository.gameHeroArtwork.collectAsState(initial = emptyMap())
    val gameLogoArtwork by repository.gameLogoArtwork.collectAsState(initial = emptyMap())
    val gameIconArtwork by repository.gameIconArtwork.collectAsState(initial = emptyMap())
    val gameSpineArtwork by repository.gameSpineArtwork.collectAsState(initial = emptyMap())
    val scrapeTypesOff by repository.scrapeTypesOff.collectAsState(initial = emptySet())
    // v0.4.0 (31): per-game home look. Fix round (Note 12):
    // the X style menu is the game/app X panel ([xMenuTarget]
    // below); the old centered look menus are gone.
    val gameHomeLook by repository.gameHomeLook.collectAsState(initial = emptyMap())
    // Build 36: the same look storage per Android app package.
    val appHeroArtwork by repository.appHeroArtwork.collectAsState(initial = emptyMap())
    val appLogoArtwork by repository.appLogoArtwork.collectAsState(initial = emptyMap())
    val appHomeLook by repository.appHomeLook.collectAsState(initial = emptyMap())
    val consoleHeroArtwork by repository.consoleHeroArtwork.collectAsState(initial = emptyMap())
    val consoleLogoArtwork by repository.consoleLogoArtwork.collectAsState(initial = emptyMap())
    val quickSettingsToggles by repository.quickSettingsToggles.collectAsState(
        initial = QuickSettingsToggleDefaults.ALL.toList()
    )
    // v0.1.8 settings: focus outline, launcher data folder, language,
    // per-tile artwork fit, and the drive-mode card position.
    val focusOutlineArgb by repository.focusOutlineArgb.collectAsState(initial = null as Int?)
    val focusOutlineStyleChoice by repository.focusOutlineStyleChoice.collectAsState(
        initial = null
    )
    // Dec 16 settings redo: focus-ring thickness (dp).
    val focusOutlineThickness by repository.focusOutlineThickness.collectAsState(
        initial = LauncherRepository.DEFAULT_FOCUS_OUTLINE_THICKNESS
    )
    val dataFolderUri by repository.dataFolderUri.collectAsState(initial = null as String?)
    // 0.5.0: the Rift Launcher folder. Point the shared storage at the
    // granted data folder (only while the grant is still held; a
    // revoked grant falls back to private storage), and create every
    // subfolder once per launch (idempotent, reuses existing ones).
    LaunchedEffect(dataFolderUri) {
        withContext(Dispatchers.IO) {
            val granted = dataFolderUri?.takeIf { uri ->
                context.contentResolver.persistedUriPermissions.any { it.uri.toString() == uri && it.isWritePermission }
            }
            RiftStorage.treeUri = granted
            runCatching { RiftStorage.ensureAll(context) }
            runCatching { StockWallpapers.refresh(context.applicationContext) }
        }
    }
    val riftFolderPromptShown by repository.riftFolderPromptShown.collectAsState(initial = true)
    // Initial true so the Nexus invite never flashes before DataStore loads.
    val nexusOnboardingShown by repository.nexusOnboardingShown.collectAsState(initial = true)
    val ochqLink by com.overclocked.launcher.data.Ochq.state.collectAsState()
    val languageCode by repository.languageCode.collectAsState(initial = AppLanguages.ENGLISH)
    val gameArtworkFit by repository.gameArtworkFit.collectAsState(initial = emptyMap())
    val consoleArtworkFit by repository.consoleArtworkFit.collectAsState(initial = emptyMap())
    val driveModeAtTop by repository.driveModeAtTop.collectAsState(initial = false)
    // v0.1.12: the dedicated Now Playing hero and Essential clock
    // are widgets now (HERO / CLOCK), so their separate sizes are
    // retired with the three home screens.
    val keepScreenOn by repository.keepScreenOn.collectAsState(initial = false)
    // Custom lock screen (v0.1.13): toggle + the widgets the user
    // chose for it. Off by default; the service only runs while on.
    val lockScreenEnabled by repository.lockScreenEnabled.collectAsState(initial = false)
    val toastOverlayEnabled by repository.toastOverlayEnabled.collectAsState(initial = true)
    val lockScreenWidgets by repository.lockScreenWidgets.collectAsState(initial = emptyList())
    // Grant states for the lock-screen Settings rows, re-read on
    // every resume (same pattern as the setup wizard) so returning
    // from a system settings page shows the fresh state.
    var settingsRefreshTick by remember { mutableStateOf(0) }
    // v0.3.4: re-read front-end shortcuts whenever the launcher comes back.
    LaunchedEffect(settingsRefreshTick) {
        shortcutPcGames = withContext(Dispatchers.IO) { repository.shortcutPcGames() }
    }
    // v0.4.0: rescan the DroidDeck folder on every resume and when it changes.
    LaunchedEffect(settingsRefreshTick, droidDeckFolder) {
        if (droidDeckFolder != null) repository.scanDroidDeckFolder()
    }
    val addPcGameOpenState = remember { mutableStateOf(false) }
    var addPcGameOpen by addPcGameOpenState
    val overlayGranted = remember(settingsRefreshTick) {
        Permissions.canDrawOverlays(context)
    }
    val notificationAccessGranted = remember(settingsRefreshTick) {
        Permissions.hasNotificationAccess(context)
    }
    // The lock-screen toggle, shared by Settings and the first-run
    // setup wizard (v0.2.0, item 10): turning it on needs "Display
    // over other apps" — without the grant the user is sent to the
    // grant page and the toggle stays off.
    val onLockScreenChanged: (Boolean) -> Unit = { enabled ->
        scope.launch {
            if (!enabled) {
                repository.setLockScreenEnabled(false)
                com.overclocked.launcher.services.LockScreenController.stop(context)
            } else if (Permissions.canDrawOverlays(context)) {
                repository.setLockScreenEnabled(true)
                com.overclocked.launcher.services.LockScreenController.start(context)
            } else {
                context.startActivity(
                    Permissions.overlayPermissionIntent(context)
                )
                Toast.makeText(
                    context,
                    "Turn on “Display over other apps” to enable the lock screen",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    // 0.5.7: the overlay-toasts toggle (On by default — Chris,
    // Dec 14). Same grant and same grant page as the lock screen
    // and the Control Center overlay — one "Display over other
    // apps" permission covers all three, so for most users it
    // just works. Without the grant nothing prompts on its own:
    // toasts keep today's in-Rift-only behavior until the user
    // grants it (tapping On here, or the Settings pill row).
    val onToastOverlayChanged: (Boolean) -> Unit = { enabled ->
        scope.launch {
            if (!enabled) {
                repository.setToastOverlayEnabled(false)
                com.overclocked.launcher.controlcenter.MetricsOverlayService.syncFromConfig(context)
            } else if (Permissions.canDrawOverlays(context)) {
                repository.setToastOverlayEnabled(true)
                com.overclocked.launcher.controlcenter.MetricsOverlayService.syncFromConfig(context)
            } else {
                context.startActivity(
                    Permissions.overlayPermissionIntent(context)
                )
                Toast.makeText(
                    context,
                    "Turn on “Display over other apps” to show toasts over other apps",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    // v0.1.6 settings: setup flow, SteamGridDB key validation, scrape
    // region / platform selection, scraped game metadata, parent-folder
    // matches, and dock transparency.
    val setupCompleted by repository.setupCompleted.collectAsState(initial = true)
    val steamGridDbKeyValid by repository.steamGridDbKeyValid.collectAsState(initial = null as Boolean?)
    val scrapeRegion by repository.scrapeRegion.collectAsState(initial = SteamGridDb.ArtworkRegion.US)
    val scrapePlatforms by repository.scrapePlatforms.collectAsState(initial = emptySet())
    val gameMetadata by repository.gameMetadata.collectAsState(initial = emptyMap())
    // B72 (Wave 2): the six metadata sources' optional logins/keys.
    val metadataCreds by repository.metadataCredentials.collectAsState(initial = MetadataCredentials())
    val parentMatchedFolders by repository.parentMatchedFolders.collectAsState(initial = emptyMap())
    val dockOpacity by repository.dockOpacity.collectAsState(initial = 1f)
    // Tile transparency (v0.1.7, item 9): provided to the home and
    // Games-tab content only (see the providers below) — never to a
    // screen, sheet or dialog.
    val tileOpacity by repository.tileOpacity.collectAsState(initial = 1f)
    val solidTiles by repository.solidTiles.collectAsState(initial = false)

    // Hidden games are excluded everywhere games are listed; the Games
    // tab shows them in their own section with an Unhide action.
    val visibleGames = scannedGames.filter { it.id !in hiddenGameIds }
    val hiddenGames = scannedGames.filter { it.id in hiddenGameIds }

    // Local UI state.
    var installedApps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    // v0.3.3: playtime / last played / Jump back in only count GAMES.
    val playtime = remember(playtimeRaw, installedApps, appGameOverrides) {
        com.overclocked.launcher.data.gamesOnlyPlaytime(playtimeRaw, installedApps, appGameOverrides)
    }
    // v0.3.4: Jump back in = the most recent GAME played on the device: ROM and
    // Steam / PC sessions from the launcher, plus game-classified Android apps,
    // including ones opened outside the launcher (Usage access, if granted).
    var gameAppLastUsed by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    LaunchedEffect(settingsRefreshTick, installedApps, appGameOverrides) {
        val pkgs = installedApps.filter { it.isGame(appGameOverrides) && !com.overclocked.launcher.data.isPcFrontEnd(it.packageName) }.map { it.packageName }
        gameAppLastUsed = withContext(Dispatchers.IO) { repository.lastUsedTimes(pkgs) }
    }
    // Rift Resume: the tracked session wins Jump back in while
    // it is not proven DEAD (its playtime stamp only lands at
    // fold, so stamp ranking alone showed the previous game).
    // Keyed on the session identity + liveness so the pick
    // recomputes the moment either changes; the lock screen
    // shares this value.
    val jumpBackInRanked: List<GameEntry> = remember(
        playtime, gameAppLastUsed, visibleGames, installedApps,
        resumeUi.session?.targetKey, resumeUi.session?.suspendedAtEpochMs, resumeUi.runningState,
    ) {
        com.overclocked.launcher.data.JumpBackIn.resolveRanked(
            playtime, visibleGames, installedApps, gameAppLastUsed,
            activeSession = resumeUi.session,
            activeState = resumeUi.runningState,
        )
    }
    val jumpBackInGame: GameEntry? = jumpBackInRanked.firstOrNull()
    // Home refresh: the Jump back in hero's Game details
    // action routes here — switch to the library and open
    // that game's detail (LibraryScreen consumes the request).
    var homeDetailRequest by remember { mutableStateOf<GameEntry?>(null) }
    var fullLayoutPane by remember { mutableStateOf(com.overclocked.launcher.ui.screens.FullLayoutPane.HOME) }
    var fullLayoutConsole by remember { mutableStateOf<GameSystem?>(null) }
    var fullLayoutOverlay by remember { mutableStateOf(false) }
    var fullLayoutSawModal by remember { mutableStateOf(false) }
    var fullLayoutSettingsDeep by remember { mutableStateOf(false) }
    var fullLayoutDetailGame by remember { mutableStateOf<GameEntry?>(null) }
    var screen by remember { mutableStateOf(Screen.HOME) }
    var scanning by remember { mutableStateOf(false) }
    // The saved ROM folder exists but its storage (SD card) is not
    // readable yet — typically right after a reboot, before the card
    // mounts. The library and link are kept; rescans retry until
    // storage answers (see doRescan).
    var romStorageWaiting by remember { mutableStateOf(false) }
    var didInitialScan by remember { mutableStateOf(false) }
    // Per-game emulator picker (long-press → Change emulator).
    val emulatorPickerGameState = remember { mutableStateOf<GameEntry?>(null) }
    var emulatorPickerGame by emulatorPickerGameState
    // Which stat detail popup is open, if any: "battery" / "storage" / "games".
    val statDetailState = remember { mutableStateOf<String?>(null) }
    var statDetail by statDetailState
    val libraryNavState = remember { mutableStateOf(com.overclocked.launcher.ui.components.LibraryNav()) }
    var libraryNav by libraryNavState
    val statDetailFromWidgetState = remember { mutableStateOf(false) }
    var statDetailFromWidget by statDetailFromWidgetState
    val detailReturnIdState = remember { mutableStateOf<String?>(null) }
    var detailReturnId by detailReturnIdState
    // Quick-settings panel (v0.1.5, item 22): opened from the
    // quick-settings home widget or with the R2 trigger.
    val quickSettingsOpenState = remember { mutableStateOf(false) }
    var quickSettingsOpen by quickSettingsOpenState
    // v0.3.4, item 2: the panel stays composed while it shrinks back into the pill.
    val notificationsShownState = remember { mutableStateOf(false) }
    var notificationsShown by notificationsShownState
    LaunchedEffect(quickSettingsOpen) { if (quickSettingsOpen) notificationsShown = true }
    // Social panel (v0.4.3): Steam + Discord friends, opened with L2.
    // Same stay-composed-while-closing pattern as the notifications panel.
    var socialReturnTo by remember { mutableStateOf(Screen.HOME) }
    var socialTab by remember { mutableStateOf(com.overclocked.launcher.ui.components.SocialTab.OCHQ) }
    val socialPanelOpen = screen == Screen.SOCIAL
    fun openSocial() {
        if (screen != Screen.SOCIAL) socialReturnTo = screen
        screen = Screen.SOCIAL
    }
    fun closeSocial() {
        screen = socialReturnTo
    }
    val statusPillAnchor = remember { com.overclocked.launcher.ui.components.StatusPillAnchor() }
    // Dec 19 bottom-gap fix: the Cover Flow detail backdrop
    // renders at the window root (host below, next to the home
    // background) so no intermediate container can clip it
    // short of the bottom edge; Cover Flow drives this state.
    val coverDetailBackdrop = remember { com.overclocked.launcher.ui.components.CoverDetailBackdropState() }
    // 0.5.9 RB fix: the detail backdrop belongs to the Library
    // tab only. A dock switch (RB/LB) with a detail open used
    // to leave the game's art painted behind the next tab
    // until a second switch, because the tab swap disposes
    // Cover Flow with the detail still open in its state and
    // nothing cleared the frame. Clear it the moment the
    // Library tab stops showing; Cover Flow also clears on
    // dispose, so one RB both closes the detail and switches.
    LaunchedEffect(screen) {
        if (screen != Screen.LIBRARY) coverDetailBackdrop.frame = null
    }
    // SteamGridDB scraping state (v0.1.5, item 19; outcomes and
    // progress per game/console in v0.1.6).
    var scrapingArtwork by remember { mutableStateOf(false) }
    var scrapeStatus by remember { mutableStateOf<String?>(null) }
    var scrapeProgress by remember { mutableStateOf<String?>(null) }
    // B72 (Wave 2): metadata-only scrape-all (no SteamGridDB key
    // needed — the keyless sources always run).
    var metadataScraping by remember { mutableStateOf(false) }
    var metadataScrapeStatus by remember { mutableStateOf<String?>(null) }
    var metadataScrapeProgress by remember { mutableStateOf<String?>(null) }
    var scrapeOutcomes by remember {
        mutableStateOf<Map<String, SteamGridDb.ScrapeOutcome>>(emptyMap())
    }
    val needsApiKeyPromptState = remember { mutableStateOf(false) }
    var needsApiKeyPrompt by needsApiKeyPromptState
    // First-run setup flow (v0.1.6): guided permission checklist,
    // auto-opened once on first launch, re-openable from Settings.
    // v0.2.0, item 4: SAVEABLE — returning from a system page (the
    // default-home picker) recreates the activity, and plain
    // `remember` reset both flags, so setup re-opened at step 1.
    val setupOpenState = rememberSaveable { mutableStateOf(false) }
    var setupOpen by setupOpenState
    var didAutoOpenSetup by rememberSaveable { mutableStateOf(false) }
    // The debounced SteamGridDB key check (v0.2.0, item 3): the
    // pending validation job is cancelled on every keystroke, so the
    // network check only fires ~900 ms after typing stops.
    var steamGridDbKeyValidationJob by remember { mutableStateOf<Job?>(null) }
    // Artwork / Platforms screens (v0.1.6): not tabs — RB/LB and Back
    // return to the screen they were opened from.
    var artworkReturnTo by remember { mutableStateOf(Screen.HOME) }
    var platformsReturnTo by remember { mutableStateOf(Screen.HOME) }
    // Pending folder replace (Platforms screen "Change"): the folder
    // being swapped out, so the picker callback knows to replace it
    // instead of adding a second folder.
    var pendingFolderReplace by remember { mutableStateOf<Pair<GameSystem, String>?>(null) }

    // On-home edit mode (v0.1.3, item 6): entered by long-pressing any
    // home item, left with Done / Back / Home. While on, items show
    // minus badges, move / resize controls, and the picked-up item can
    // be dragged. Exactly one item is "picked up" at a time.
    var homeEditing by remember { mutableStateOf(false) }
    // Edit-mode focus (Dec 12 night): Up from the top widget row
    // lands on the edit chrome; Down from the chrome returns to
    // the last focused widget frame.
    val editChromeFocus = remember { FocusRequester() }
    var lastEditFrameFocus by remember { mutableStateOf<FocusRequester?>(null) }
    var pickedUpWidgetId by remember { mutableStateOf<String?>(null) }
    var pickedUpPinned by remember { mutableStateOf<String?>(null) }
    var pickedUpStat by remember { mutableStateOf<String?>(null) }
    var pickedUpDriveMode by remember { mutableStateOf(false) }
    var crossPageCarry by remember { mutableStateOf<CrossPageCarry?>(null) }
    var continuousHorizontalTarget by remember { mutableStateOf<Triple<Float, Float, Int>?>(null) }
    // Removal waiting on confirmation ("Are you sure you want to remove?").
    val pendingRemovalState = remember { mutableStateOf<PendingRemoval?>(null) }
    var pendingRemoval by pendingRemovalState
    // Add-widgets picker (v0.1.3, item 3).
    var addWidgetPickerOpen by remember { mutableStateOf(false) }
    // Home layout & pages menu (Y / edit mode): layout mode, add a
    // page, manage/delete pages — reachable from home itself, not
    // only Settings > Customization or the ghost page (which never
    // renders in scroll-down mode).
    val homeLayoutMenuOpenState = remember { mutableStateOf(false) }
    var homeLayoutMenuOpen by homeLayoutMenuOpenState
    // Home refresh (Dec 19): A-on-widget detail panel target,
    // the add-to-playlist picker target, and the Quick toggles
    // chooser tick (the Y menu bumps it to open the chooser).
    val detailWidgetIdState = remember { mutableStateOf<String?>(null) }
    var detailWidgetId by detailWidgetIdState
    val playlistPickerGameState = remember { mutableStateOf<GameEntry?>(null) }
    var playlistPickerGame by playlistPickerGameState
    var quickTogglesPickerTick by remember { mutableIntStateOf(0) }
    val addPageDialogOpenState = remember { mutableStateOf(false) }
    var addPageDialogOpen by addPageDialogOpenState
    val deletePageConfirmState = remember { mutableStateOf<Int?>(null) }
    var deletePageConfirm by deletePageConfirmState
    val pagesOverviewOpenState = remember { mutableStateOf(false) }
    var pagesOverviewOpen by pagesOverviewOpenState
    var retargetAchievementWidget by remember { mutableStateOf<HomeWidget?>(null) }
    // 0.5.6: the up next widget whose queue is being edited (Y ->
    // Edit queue), and the next-unlock widget's route into the
    // Library's Achievements page (sub-tab request + game focus).
    var editUpNextWidget by remember { mutableStateOf<HomeWidget?>(null) }
    // 0.5.6 library polish: the active library sub-tab, reported
    // by LibraryScreen so the top bar title swaps with the tab.
    var librarySubTab by remember { mutableStateOf(com.overclocked.launcher.ui.screens.LibrarySubTab.GAMES) }
    var libraryPlaylistsView by remember { mutableStateOf(false) }
    // Dec 19: while a Cover Flow detail owns the screen, the top
    // bar's "Game Library" title hides (the detail is its own
    // screen; only the status pill and dock stay over it).
    var libraryCoverDetailOpen by remember { mutableStateOf(false) }
    val libraryGameDetailOpenState = remember { mutableStateOf(false) }
    var libraryGameDetailOpen by libraryGameDetailOpenState
    LaunchedEffect(screen) {
        if (screen != Screen.LIBRARY) {
            libraryCoverDetailOpen = false
            libraryGameDetailOpen = false
            // Cover Flow unmounts on a tab switch, so its own
            // frame-clearing effect never runs; drop the root
            // backdrop here so no art lingers over other tabs.
            coverDetailBackdrop.frame = null
        }
    }
    val raUsername by com.overclocked.launcher.data.RetroAchievements.username.collectAsState()
    var librarySubTabRequest by remember {
        mutableStateOf<com.overclocked.launcher.ui.screens.LibrarySubTab?>(null)
    }
    var achievementsFocusGameId by remember { mutableStateOf<String?>(null) }
    // v0.2.3, bug 48: the home item that holds focus (reported by the
    // tiles) and the Y context menu it opened, if any.
    // Fix round (Dec 19, 2026, Notes 12/22): X is the focused
    // item's options key and Y is Home Options, always. The
    // game/app sheet below is the X panel now ([xMenuTarget]);
    // widgets open the X widget panel ([xWidgetPanelOpen]);
    // strip stats and the Cluster Tune section card open their
    // tile panels ([xStatKey] / [xDriveModeOpen]).
    var focusedHomeItem by remember { mutableStateOf<com.overclocked.launcher.ui.components.FocusedHomeItem?>(null) }
    // Bug 17: the last home tile that held focus, kept across
    // tab swaps (the widgets section disposes with the tab, so
    // section-local memory cannot restore the origin tile on
    // return). The section claims this tile on re-entry.
    var lastHomeTileId by remember { mutableStateOf<String?>(null) }
    // 0.6.0 dual screen: mirror the game focused on Home (Jump Back In hero, Also Recent
    // rail, All Games wall, Favorites / Pinned, Pick for Me, Most Played, ...) to the
    // bottom screen's hover hero. Read-only observer of the existing focus report, so
    // single-screen Home behavior is unchanged. Leaving Home clears only a hover Home set.
    val dualHomeActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val dualHomeHoverId = remember { arrayOfNulls<String>(1) }
    LaunchedEffect(dualHomeActive, screen, focusedHomeItem?.gameId) {
        val bus = com.overclocked.launcher.data.DualScreenBus
        if (!dualHomeActive || screen != Screen.HOME) {
            dualHomeHoverId[0]?.let { bus.clearHover(it) }
            dualHomeHoverId[0] = null
            return@LaunchedEffect
        }
        val gid = focusedHomeItem?.gameId
            ?.takeIf { focusedHomeItem?.widgetId?.startsWith(com.overclocked.launcher.ui.components.FOCUS_LOST_PREFIX) != true }
            ?: return@LaunchedEffect
        val game = scannedGames.firstOrNull { it.id == gid } ?: return@LaunchedEffect
        val pt = playtime["game:" + game.id] ?: playtime[game.id]
        bus.hover(
            com.overclocked.launcher.data.DualHero(
                id = game.id,
                title = game.title,
                platform = game.system.label,
                heroArtPath = gameHeroArtwork[game.id],
                boxArtPath = gameArtwork[game.id],
                logoArtPath = gameLogoArtwork[game.id],
                playtimeMinutes = pt?.totalMinutes ?: 0,
                lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
            )
        )
        dualHomeHoverId[0] = game.id
    }
    val xMenuTargetState = remember { mutableStateOf<XMenuTarget?>(null) }
    var xMenuTarget by xMenuTargetState
    val xWidgetPanelOpenState = remember { mutableStateOf(false) }
    var xWidgetPanelOpen by xWidgetPanelOpenState
    val xStatKeyState = remember { mutableStateOf<String?>(null) }
    var xStatKey by xStatKeyState
    val xDriveModeOpenState = remember { mutableStateOf(false) }
    var xDriveModeOpen by xDriveModeOpenState
    // Fix round (Note 12): X panels snapshot their target at
    // open time. The panels render in their own window, and
    // focus reports from the tiles underneath must never
    // retarget an open panel mid-flight.
    var xWidgetPanelItem by remember {
        mutableStateOf<com.overclocked.launcher.ui.components.FocusedHomeItem?>(null)
    }
    var xMenuWidgetId by remember { mutableStateOf<String?>(null) }
    val favoriteGameIds by repository.favoriteGameIds.collectAsState(initial = emptySet())
    // SteamGridDB artwork browser (v0.1.8, item 7): which game or
    // console is being browsed, or null when it is closed.
    val artworkBrowserTargetState = remember { mutableStateOf<ArtworkBrowserTarget?>(null) }
    var artworkBrowserTarget by artworkBrowserTargetState
    // Hero widget retarget (v0.1.8, item 12a): the HERO widget whose
    // game is being changed, or null when no picker is open.
    val retargetHeroWidgetState = remember { mutableStateOf<HomeWidget?>(null) }
    var retargetHeroWidget by retargetHeroWidgetState
    // Per-tile artwork fit editor (v0.1.8, item 12b).
    val fitEditorTargetState = remember { mutableStateOf<ArtworkFitTarget?>(null) }
    var fitEditorTarget by fitEditorTargetState

    fun cancelUncommittedCrossPageCarry() {
        val carry = crossPageCarry ?: return
        if (!carry.committed) {
            crossPageCarry = null
            currentHomePage = carry.originPage.coerceIn(0, (homePages.size - 1).coerceAtLeast(0))
            val created = carry.autoCreatedPageIndex
            if (created != null && created > 0 && created < homePages.size) {
                val hasRealTiles = homeWidgets.any { it.page == created } || pinnedItems.any { it.page == created }
                if (!hasRealTiles) {
                    scope.launch { repository.deleteHomePage(created) }
                }
            }
        }
    }

    /** Leave edit mode and forget which item was picked up. */
    fun exitHomeEdit() {
        cancelUncommittedCrossPageCarry()
        homeEditing = false
        pickedUpWidgetId = null
        pickedUpPinned = null
        pickedUpStat = null
        pickedUpDriveMode = false
        continuousHorizontalTarget = null
    }

    // Note 3 (Dec 19): pickups clear the OTHER pickup slots
    // directly instead of round-tripping through exitHomeEdit()
    // (which toggled homeEditing false->true). The grabbed frame
    // is then the only focus claimant from the first frame of
    // the pickup — no edit-mode flicker for focus effects to
    // race against. Pickup/drop transitions log through
    // RiftEditFocus so Chris's Odin run shows the claim order.
    fun clearOtherPickups() {
        cancelUncommittedCrossPageCarry()
        pickedUpWidgetId = null
        pickedUpPinned = null
        pickedUpStat = null
        pickedUpDriveMode = false
        continuousHorizontalTarget = null
    }

    /** Long-press on any home item: enter edit mode with that item picked up. */
    fun pickUpWidget(widget: HomeWidget) {
        val wasEditing = homeEditing
        clearOtherPickups()
        homeEditing = true
        pickedUpWidgetId = widget.id
        com.overclocked.launcher.ui.components.RiftEditFocus.log(
            "pickup widget ${widget.id} (wasEditing=$wasEditing)"
        )
    }
    fun pickUpPinned(item: PinnedItem) {
        clearOtherPickups()
        homeEditing = true
        pickedUpPinned = item.packageName
        com.overclocked.launcher.ui.components.RiftEditFocus.log(
            "pickup pinned ${item.packageName}"
        )
    }
    fun pickUpStat(statKey: String) {
        clearOtherPickups()
        homeEditing = true
        pickedUpStat = statKey
        com.overclocked.launcher.ui.components.RiftEditFocus.log(
            "pickup stat $statKey"
        )
    }
    fun pickUpDriveMode() {
        clearOtherPickups()
        homeEditing = true
        pickedUpDriveMode = true
        com.overclocked.launcher.ui.components.RiftEditFocus.log("pickup drive mode")
    }

    // Cross-section drag (v0.1.7, item 7): every tile can move anywhere.
    // A stat dragged out of the strip becomes a STAT widget in the
    // widgets flow; a pinned app becomes an APP widget. Dragging one
    // back up out of the widgets flow converts it back. Positions are
    // renumbered on every conversion so the lists stay gapless.
    // Cross-section drag (v0.1.10, item 4): a stat / pinned app
    // dropped below its row becomes a widget AT the drop cell — the
    // row comes from the drop point, the column is the tile's own
    // column, so it keeps its horizontal spot. Appended at the end
    // of the list order; the grid cell is what places it.
    fun statToWidget(statKey: String, gridCol: Int, gridRow: Int) {
        scope.launch {
            val size = repository.statSizes.first()[statKey] ?: TileSize(0.31f, 110f)
            val current = repository.homeWidgets.first().toMutableList()
            // Dec 19, 2026: the plain Battery widget is gone —
            // dragging the strip's battery stat out lands a
            // Battery Forecast instead (one per page; the
            // strip only renders on page 0). When a Forecast
            // already sits on the page the stat stays in the
            // strip.
            if (statKey == "battery" &&
                current.any { it.type == HomeWidgetType.BATTERY_FORECAST && it.page == 0 }
            ) {
                pickedUpStat = null
                return@launch
            }
            val widget = if (statKey == "battery") {
                HomeWidget(
                    id = java.util.UUID.randomUUID().toString(),
                    type = HomeWidgetType.BATTERY_FORECAST,
                    label = "Battery forecast",
                    target = "",
                    position = current.size,
                    size = tileSizeForCells(4, 2),
                    gridCol = gridCol,
                    gridRow = gridRow
                )
            } else {
                HomeWidget(
                    id = java.util.UUID.randomUUID().toString(),
                    type = HomeWidgetType.STAT,
                    label = statKey.replaceFirstChar { it.uppercase() },
                    target = statKey,
                    position = current.size,
                    size = TileSize(1f, size.heightDp),
                    gridCol = gridCol,
                    gridRow = gridRow
                )
            }
            current.add(widget)
            repository.setHomeWidgets(current)
            repository.removeStatFromOrder(statKey)
            pickedUpStat = null
        }
    }
    // v0.2.2, item 26: pinnedToWidget is gone — with no pinned row,
    // a pinned app never converts into a widget (pinned apps ARE
    // APP widgets in the flow now). The pickedUpPinned state stays:
    // the merged flow still uses it for highlight + re-grab.
    fun widgetEscapeAbove(widget: HomeWidget) {
        scope.launch {
            when (widget.type) {
                HomeWidgetType.STAT -> {
                    repository.removeHomeWidget(widget.id)
                    repository.addStatToOrder(widget.target)
                    // The stat returns to the strip at the column
                    // the widget sat in (v0.1.10, item 4).
                    repository.setStatGridCol(widget.target, widget.gridCol.coerceAtLeast(0))
                }
                // v0.2.2, item 26: the APP branch is gone — APP
                // widgets never escape any more (there is no pinned
                // row to convert back to), and GAME / CLOCK / PHOTO /
                // PLAYTIME / QUICK_SETTINGS only live in the widgets
                // flow, so they snap back.
                else -> Unit
            }
            pickedUpWidgetId = null
        }
    }

    // ClusterTune state, hoisted here so the drive-mode card is identical
    // on all three home styles and re-detects whenever we return home.
    var ctStatus by remember { mutableStateOf<ClusterTune.Status>(ClusterTune.Status.NotInstalled) }
    var ctMode by remember { mutableStateOf<ClusterTune.DriveMode?>(null) }
    val driveRestore = remember { com.overclocked.launcher.clustertune.DriveModeRestore(context) }
    var ctApplying by remember { mutableStateOf(false) }
    var ctNote by remember { mutableStateOf<String?>(null) }
    var ctShowInstall by remember { mutableStateOf(false) }
    val ctShowOpenState = remember { mutableStateOf(false) }
    var ctShowOpen by ctShowOpenState

    /** One place that means "home": home screen, sheets gone. */
    fun goHome() {
        RiftEditFocus.log("pages write goHome->0")
        currentHomePage = 0
        screen = Screen.HOME
        fullLayoutPane = com.overclocked.launcher.ui.screens.FullLayoutPane.HOME
        fullLayoutOverlay = false
        fullLayoutConsole = null
        fullLayoutSettingsDeep = false
        fullLayoutDetailGame = null
        emulatorPickerGame = null
        statDetail = null
        quickSettingsOpen = false
        exitHomeEdit()
        addWidgetPickerOpen = false
    }

    // Physical Home key: every HOME intent re-delivery goes home.
    val resetCount by homeResetRequests.collectAsState()
    LaunchedEffect(resetCount) {
        if (resetCount > 0) {
            // Rift Resume: Home mid-dive cancels the dive (state
            // stays consistent; an already-fired intent stands).
            cancelDive()
            goHome()
        }
    }

    // Update deep link (v0.4.2): the update notification opens the
    // launcher straight into Settings > About (the Updates section).
    // settingsInitialPage makes a cold start land on About with no
    // flash; updatePageRequest re-targets About when Settings is
    // already open on another page. Leaving Settings clears the
    // initial page so re-entering opens on Customization as usual.
    var settingsInitialPage by remember { mutableStateOf<String?>(null) }
    var updatePageRequest by remember { mutableStateOf(0) }
    var updateAutoDownload by remember { mutableStateOf(false) }
    // Full-screen update prompt: (tag, versionCode) while shown.
    // Shown when an update check (launch, foreground return,
    // periodic, or the daily worker) has found a newer build and
    // the nag rules allow it — see AppUpdate.shouldPrompt. Only
    // ever set while Rift is foreground, so it never interrupts a
    // game; a worker find surfaces here on the next resume.
    val updatePromptState = remember { mutableStateOf<Pair<String, Int?>?>(null) }
    var updatePrompt by updatePromptState
    fun maybeShowUpdatePrompt() {
        if (updatePrompt != null) return
        scope.launch {
            val prefs = repository.updatePrefs.first()
            val tag = prefs.lastSeenTag
            val versionCode = prefs.lastSeenVersionCode
            if (tag != null && AppUpdate.shouldPrompt(prefs)) {
                updatePrompt = tag to versionCode
                // 0.5.6: the smaller app-update heads-up toast. The
                // host parks it behind the full-screen prompt while
                // the prompt is open; after a snooze it remains as
                // the reminder, and A reopens the prompt.
                RiftToastBus.enqueue(
                    kind = RiftToastKind.APP_UPDATE,
                    kicker = "RIFT UPDATE",
                    title = "Rift ${AppUpdate.displayTag(tag)} is available",
                    body = "Open to download the new build",
                    target = RiftToastTarget.AppUpdate,
                    small = true,
                    dedupeKey = "app-update:$tag",
                )
            }
        }
    }
    // 0.5.6: where a toast's A press (or tap) lands, per source.
    fun openToastTarget(event: RiftToastEvent) {
        when (val target = event.target) {
            is RiftToastTarget.Discord -> {
                DiscordSocial.dismissIncomingDmToast()
                DiscordSocial.friendById(target.friendId)?.let { DiscordSocial.openDm(it) }
                socialTab = com.overclocked.launcher.ui.components.SocialTab.DISCORD
                openSocial()
            }
            is RiftToastTarget.RaGame -> {
                achievementsFocusGameId = target.gameId
                librarySubTabRequest = com.overclocked.launcher.ui.screens.LibrarySubTab.ACHIEVEMENTS
                screen = Screen.LIBRARY
            }
            RiftToastTarget.Milestones -> {
                librarySubTabRequest = com.overclocked.launcher.ui.screens.LibrarySubTab.MILESTONES
                screen = Screen.LIBRARY
            }
            RiftToastTarget.Downloads -> {
                settingsInitialPage = "DOWNLOADS"
                updatePageRequest += 1
                screen = Screen.SETTINGS
            }
            is RiftToastTarget.InstallApk -> {
                // Blade-first: A on the download-complete Blade
                // opens the system installer. A started install
                // dismisses the task (the Downloads row returns
                // to its version tag); permission/failure paths
                // keep the DONE task so Install stays one tap
                // away — same contract as the Downloads row tap.
                when (DownloadsHub.installApk(context, target.location)) {
                    AppUpdate.InstallResult.Started ->
                        DownloadManager.dismiss(target.taskId)
                    AppUpdate.InstallResult.NeedsUnknownSources ->
                        Toast.makeText(context, "Allow Rift to install apps (system Settings), then tap Install in Downloads", Toast.LENGTH_LONG).show()
                    AppUpdate.InstallResult.Failed ->
                        Toast.makeText(context, "Couldn't open the installer — Install is in Downloads", Toast.LENGTH_LONG).show()
                }
            }
            RiftToastTarget.DiscordApp -> {
                // Tester-report Blade: jump to Discord to paste.
                // Absent Discord degrades to nothing — the copy
                // already landed on the clipboard.
                runCatching {
                    val launch = context.packageManager.getLaunchIntentForPackage("com.discord")
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launch)
                    }
                }
            }
            RiftToastTarget.AppUpdate -> {
                // A on the heads-up reopens the full-screen prompt
                // even inside its snooze — the user asked for it.
                scope.launch {
                    val prefs = repository.updatePrefs.first()
                    val tag = prefs.lastSeenTag
                    val code = prefs.lastSeenVersionCode
                    if (tag != null) updatePrompt = tag to code
                }
            }
            RiftToastTarget.None -> Unit
        }
    }
    val openAccountsCount by openAccountsRequests.collectAsState()
    val previewNexusInviteCount by previewNexusInviteRequests.collectAsState()
    LaunchedEffect(previewNexusInviteCount) {
        if (previewNexusInviteCount > 0) {
            com.overclocked.launcher.ui.components.NexusInvitePreview.requested = true
        }
    }
    LaunchedEffect(openAccountsCount) {
        if (openAccountsCount > 0) {
            settingsInitialPage = "ACCOUNTS"
            screen = Screen.SETTINGS
        }
    }
    val openUpdatesCount by openUpdatesRequests.collectAsState()
    LaunchedEffect(openUpdatesCount) {
        if (openUpdatesCount > 0) {
            settingsInitialPage = "ABOUT"
            updatePageRequest += 1
            screen = Screen.SETTINGS
        }
    }
    val autoDownloadCount by autoDownloadUpdateRequests.collectAsState()
    LaunchedEffect(autoDownloadCount) {
        if (autoDownloadCount > 0) updateAutoDownload = true
    }
    LaunchedEffect(screen) {
        if (screen != Screen.SETTINGS) settingsInitialPage = null
    }

    // Tab cycling (v0.1.3, item 15): RB / LB cycle Home → Games →
    // Apps → Settings → Home (v0.1.11: the drawer is a tab now, so
    // it is in the cycle like the other tabs).
    fun cycleTab(direction: Int) {
        // Artwork / Platforms are not tabs — RB/LB returns to the
        // screen they were opened from (v0.1.6).
        if (screen == Screen.ARTWORK || artworkBrowserTarget != null || ArtworkShoulderBus.ownsShoulders) return
        if (screen == Screen.PLATFORMS) { screen = platformsReturnTo; return }
        emulatorPickerGame = null
        statDetail = null
        quickSettingsOpen = false
        exitHomeEdit()
        val cycleTheme = com.overclocked.launcher.data.RiftThemeStore.active.value
        val cycleFullLayout = com.overclocked.launcher.data.ThemeLayoutStore.usesFullLayout(cycleTheme)
        if (cycleFullLayout && (cycleTheme.baseId == "cyber" || cycleTheme.id == "cyber" || cycleTheme.baseId == "aero" || cycleTheme.id == "aero")) {
            val aero = cycleTheme.baseId == "aero" || cycleTheme.id == "aero"
            val panes = if (aero) com.overclocked.launcher.ui.screens.AERO_PANE_ORDER
            else com.overclocked.launcher.ui.screens.FullLayoutPane.entries
            val currentPane = when (screen) {
                Screen.LIBRARY -> if (fullLayoutPane == com.overclocked.launcher.ui.screens.FullLayoutPane.CONSOLES) {
                    fullLayoutPane
                } else {
                    com.overclocked.launcher.ui.screens.FullLayoutPane.GAMES
                }
                Screen.APPS -> com.overclocked.launcher.ui.screens.FullLayoutPane.APPS
                Screen.SETTINGS -> com.overclocked.launcher.ui.screens.FullLayoutPane.SETTINGS
                else -> fullLayoutPane
            }
            val nextPane = panes[(panes.indexOf(currentPane).coerceAtLeast(0) + direction).mod(panes.size)]
            fullLayoutPane = nextPane
            screen = when (nextPane) {
                com.overclocked.launcher.ui.screens.FullLayoutPane.HOME -> Screen.HOME
                com.overclocked.launcher.ui.screens.FullLayoutPane.GAMES,
                com.overclocked.launcher.ui.screens.FullLayoutPane.CONSOLES -> Screen.LIBRARY
                com.overclocked.launcher.ui.screens.FullLayoutPane.APPS -> Screen.APPS
                com.overclocked.launcher.ui.screens.FullLayoutPane.SETTINGS -> Screen.SETTINGS
            }
            return
        }
        val tabs = listOf(Screen.HOME, Screen.LIBRARY, Screen.APPS, Screen.SETTINGS)
        val current = tabs.indexOf(screen).takeIf { it >= 0 } ?: 0
        val next = (current + direction).mod(tabs.size)
        screen = tabs[next]
    }
    val yCount by yPressRequests.collectAsState()
    val xCount by xPressRequests.collectAsState()
    val nextCount by nextTabRequests.collectAsState()
    LaunchedEffect(nextCount) {
        if (nextCount > 0) {
            // v0.4.3: while the social panel is open, L1/R1 cycle its
            // Steam / Discord tabs instead of the main tabs.
            if (socialPanelOpen) socialTab = socialTab.next()
            // LB/RB strictly cycle the bottom tabs — home pages flip
            // by swipe only, never by bumper (Chris, Dec 11).
            else cycleTab(+1)
        }
    }
    val prevCount by prevTabRequests.collectAsState()
    LaunchedEffect(prevCount) {
        if (prevCount > 0) {
            if (socialPanelOpen) socialTab = socialTab.prev()
            else cycleTab(-1)
        }
    }

    // R2 (v0.1.5, item 22): toggles the quick-settings panel from
    // anywhere. The panel closes on Back / X / swipe-down. Opening it
    // first closes any other overlay (drawer, console pop-up, tile
    // sheet, add-widget picker) so it opens cleanly instead of
    // stacking on top of one (v0.1.6 crash hardening).
    val qsCount by quickSettingsRequests.collectAsState()
    LaunchedEffect(qsCount) {
        if (qsCount > 0) {
            if (quickSettingsOpen) {
                quickSettingsOpen = false
            } else {
                statDetail = null
                emulatorPickerGame = null
                addWidgetPickerOpen = false
                // B64: opening Notifications first closes the
                // Social panel — the L2 handler already closes
                // Notifications before opening Social, but R2
                // never returned the favour, so both Dialogs
                // could be mounted at once with two windows
                // competing for focus.
                if (screen == Screen.SOCIAL) closeSocial()
                quickSettingsOpen = true
            }
        }
    }

    // L2 (v0.4.3): toggles the social panel from anywhere. Same
    // clean-open rule as R2: opening it first closes any other
    // overlay so it never stacks on top of one.
    val socialCount by socialPanelRequests.collectAsState()
    LaunchedEffect(socialCount) {
        if (socialCount > 0) {
            if (screen == Screen.SOCIAL) {
                closeSocial()
            } else {
                statDetail = null
                emulatorPickerGame = null
                addWidgetPickerOpen = false
                quickSettingsOpen = false
                openSocial()
            }
        }
    }

    // Dock auto-hide (v0.1.5, item 1): when enabled, the dock hides
    // after the chosen idle time and reappears on any touch or on a
    // tab change. The timer is a 1-second ticker so a setting change
    // takes effect immediately.
    var dockVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableStateOf(System.currentTimeMillis()) }
    fun pokeDock() {
        dockVisible = true
        lastInteractionMs = System.currentTimeMillis()
    }
    // Minimized-strip stick restore (v0.1.7, item 6): the strip is the
    // last focus stop at the bottom of the chain. When stick-down
    // reaches it the dock restores, and focus then moves onto the Home
    // dock item so stick-up returns to the content.
    val stripFocusRequester = remember { FocusRequester() }
    val homeFocusRequester = remember { FocusRequester() }
    // Dock focus rescue: the home content is a focus group this
    // requester can enter directly. The DPAD_UP interceptor falls
    // back to it when spatial search up from the dock finds no
    // tile (sparse free-placement grid), so focus can never trap
    // in the dock waiting for a touch.
    val homeContentFocusRequester = remember { FocusRequester() }
    // R3 hotfix (Dec 20, 2026): per-page Home entry claims
    // and grid directional handlers, registered by each
    // page's widgets section. Claims land on tile PRIMARY
    // focusables (card / Jump Back In Play). #173 claimed
    // the content GROUP requester instead; Compose grants
    // a direct group request to the group node itself
    // (enter=Default never delegates), so focus parked on
    // an invisible container and Home read as dead. The
    // group requester stays as the fallback when a page
    // has no claimable tile (stats-only page, mid-load).
    val homeEntryClaims = remember { mutableMapOf<Int, () -> Boolean>() }
    val homeDirectionHandlers =
        remember { mutableMapOf<Int, (FocusDirection) -> Boolean>() }
    val homeEditFallbacks = remember { mutableMapOf<Int, () -> Boolean>() }
    fun claimHomeEntry(page: Int): Boolean {
        val claim = homeEntryClaims[page] ?: homeEntryClaims[0]
        if (claim?.invoke() == true) return true
        return runCatching { homeContentFocusRequester.requestFocus(); true }
            .getOrDefault(false)
    }
    // Bug 17 / Bug 3 (Dec 20 retest): per-screen content focus
    // groups, mirroring the home rescue. Entry seeding and the
    // dock Up-rescue request these directly instead of relying
    // on spatial search, which failed from the dock into the
    // library (focus stuck in the dock, Chris's Bug 3) and
    // seeded tab switches onto the dock instead of the screen's
    // content. Each requester attaches to a focusGroup wrapping
    // that screen's call site below.
    val libraryContentFocusRequester = remember { FocusRequester() }
    val appsContentFocusRequester = remember { FocusRequester() }
    val settingsContentFocusRequester = remember { FocusRequester() }
    val screenEntryClaims = remember { mutableMapOf<Screen, () -> Boolean>() }
    var lastSeededScreen by remember { mutableStateOf<Screen?>(null) }
    var prevScreen by remember { mutableStateOf(screen) }
    var settingsReturnFromSubScreen by remember { mutableStateOf(false) }
    var libraryContentHasFocus by remember { mutableStateOf(false) }
    // Bug 19: true while a library modal (detail/binder/options)
    // owns focus — dock interceptors stand down so they cannot
    // steal focus out of a trapped layer.
    val libraryModalOpenState = remember { mutableStateOf(false) }
    var libraryModalOpen by libraryModalOpenState
    LaunchedEffect(libraryModalOpen, fullLayoutOverlay) {
        if (fullLayoutOverlay && libraryModalOpen) fullLayoutSawModal = true
        if (fullLayoutOverlay && fullLayoutSawModal && !libraryModalOpen && homeDetailRequest == null && fullLayoutConsole == null) {
            fullLayoutOverlay = false
            fullLayoutSawModal = false
        }
    }
    var appsContentHasFocus by remember { mutableStateOf(false) }
    var settingsContentHasFocus by remember { mutableStateOf(false) }
    var restoreDockFocusHome by remember { mutableStateOf(false) }
    var stripFocused by remember { mutableStateOf(false) }
    // v0.1.8, item 1: where focus currently lives — on the dock, or
    // in the screen content. The DPAD_UP interceptor uses these to
    // tell a genuine dead end (focus on the dock, or lost entirely)
    // from a normal top-of-content stop (focus in the content, where
    // Up correctly does nothing).
    var dockHasFocus by remember { mutableStateOf(false) }
    var homeContentHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(dockVisible) {
        if (dockVisible && restoreDockFocusHome) {
            restoreDockFocusHome = false
            runCatching { homeFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(dockAutoHide) {
        if (dockAutoHide == DockAutoHide.OFF) {
            dockVisible = true
            return@LaunchedEffect
        }
        while (true) {
            delay(1000)
            if (System.currentTimeMillis() - lastInteractionMs > dockAutoHide.seconds * 1000L) {
                dockVisible = false
            }
        }
    }
    // Any tab change re-shows the dock (item 1: reappears on tab change).
    LaunchedEffect(screen) { pokeDock() }
    // Fix round (Dec 19, 2026, Note 12 — locked mapping):
    // Y = Home Options, always, whatever is focused. The
    // focused item's own options moved to X (below).
    LaunchedEffect(yCount) {
        if (yCount > 0 && screen == Screen.HOME &&
            detailWidgetId == null && playlistPickerGame == null &&
            xMenuTarget == null && !xWidgetPanelOpen &&
            xStatKey == null && !xDriveModeOpen &&
            !addWidgetPickerOpen && !quickSettingsOpen && !setupOpen
        ) {
            homeLayoutMenuOpen = true
        }
    }
    // Fix round (Note 12): X = options for the focused thing.
    // A game/app pin (or the Hero) opens its game/app X panel
    // (actions + Look); any other widget opens the widget X
    // panel (source / size / style / move / remove + its own
    // rows); a strip stat and the Cluster Tune section card
    // open their tile panels. Focus capture is the tiles'
    // gain+loss reporting (see HomeWidgetsSection), so the
    // item read here is the tile actually focused — never a
    // stale one. X also works in edit mode (the edit bar's
    // "X Options"), except mid-pickup, where A places first.
    LaunchedEffect(xCount) {
        if (xCount > 0 && screen == Screen.HOME && !homeEditing && xMenuTarget == null &&
            !xWidgetPanelOpen && xStatKey == null && !xDriveModeOpen &&
            !quickSettingsOpen && !addWidgetPickerOpen && !setupOpen &&
            detailWidgetId == null && playlistPickerGame == null && !homeLayoutMenuOpen &&
            pickedUpWidgetId == null && pickedUpPinned == null &&
            pickedUpStat == null && !pickedUpDriveMode
        ) {
            val item = focusedHomeItem?.takeIf { homeContentHasFocus && !dockHasFocus }
            val widgetId = item?.widgetId
            val widget = widgetId?.let { id -> homeWidgets.firstOrNull { it.id == id } }
            val game = item?.gameId?.let { id -> scannedGames.firstOrNull { it.id == id } }
            val pkg = item?.appPackage?.removePrefix("pinned:")
                ?: widgetId?.takeIf { it.startsWith("pinned:") }?.removePrefix("pinned:")
            when {
                widgetId?.startsWith("stat:") == true ->
                    xStatKey = widgetId.removePrefix("stat:")
                widgetId == "drive-mode" -> xDriveModeOpen = true
                (widget?.type == HomeWidgetType.GAME ||
                    widget?.type == HomeWidgetType.HERO) && game != null -> {
                    xMenuWidgetId = widgetId
                    xMenuTarget = XMenuTarget.Game(game)
                }
                widget?.type == HomeWidgetType.APP && pkg != null -> {
                    xMenuWidgetId = widgetId
                    xMenuTarget = XMenuTarget.App(pkg)
                }
                // R2 Bug 14 (Dec 20): X on the All Games /
                // Storage widgets opens their options model
                // (the sheet A used to open, with its stats
                // rows and Open full view); A now opens the
                // full view directly.
                (widget?.type == HomeWidgetType.STAT &&
                    (widget.target == "games" || widget.target == "storage")) ||
                    widget?.type == HomeWidgetType.STORAGE -> {
                    detailWidgetId = widget.id
                }
                widget != null -> {
                    xWidgetPanelItem = item
                    xWidgetPanelOpen = true
                }
                game != null -> {
                    xMenuWidgetId = null
                    xMenuTarget = XMenuTarget.Game(game)
                }
                pkg != null -> {
                    xMenuWidgetId = null
                    xMenuTarget = XMenuTarget.App(pkg)
                }
                item != null -> homeEditing = true
            }
        }
    }
    // v0.2.3, bug 49: analog-stick navigation had no origin — nothing
    // ever requested focus, and every tab switch (AnimatedContent swap)
    // dropped whatever focus existed. Seed focus on the Home dock item
    // whenever a tab/overlay change leaves nothing focused. The focus
    // outline code is untouched (it only observes focus).
    // artworkBrowserTarget is a key so closing the artwork
    // browser re-seeds focus (its in-window overlay displaced
    // the focus node underneath — Bug 17 exit restore).
    val riftTheme by com.overclocked.launcher.data.RiftThemeStore.active.collectAsState()
    val themeLayoutModes by com.overclocked.launcher.data.ThemeLayoutStore.modes.collectAsState()
    val themeFullLayout = com.overclocked.launcher.data.ThemeLayoutStore.usesFullLayout(riftTheme)
    val fullLayoutShell = themeFullLayout &&
        (riftTheme.baseId == "cyber" || riftTheme.id == "cyber" || riftTheme.baseId == "aero" || riftTheme.id == "aero") &&
        !fullLayoutOverlay && homeDetailRequest == null && fullLayoutConsole == null && !libraryModalOpen &&
        !(screen == Screen.SETTINGS && fullLayoutSettingsDeep) &&
        (screen == Screen.HOME || screen == Screen.LIBRARY || screen == Screen.APPS || screen == Screen.SETTINGS)
    androidx.compose.runtime.SideEffect { com.overclocked.launcher.data.applyLiveTokens(riftTheme) }
    androidx.compose.runtime.SideEffect {
        ArtworkShoulderBus.ownsShoulders = artworkBrowserTarget != null || screen == Screen.ARTWORK
    }
    LaunchedEffect(screen, quickSettingsOpen, addWidgetPickerOpen, setupOpen, dockVisible, artworkBrowserTarget, fullLayoutShell) {
        if (fullLayoutShell) return@LaunchedEffect
        if (screen != prevScreen) {
            if (screen == Screen.SETTINGS && (prevScreen == Screen.ARTWORK || prevScreen == Screen.PLATFORMS)) {
                settingsReturnFromSubScreen = true
            } else if (screen == Screen.SETTINGS) {
                settingsReturnFromSubScreen = false
            }
            if (prevScreen == Screen.HOME || screen == Screen.HOME) {
                lastHomeTileId = null
            }
            focusedHomeItem = null
            prevScreen = screen
        }
        if (quickSettingsOpen || addWidgetPickerOpen || setupOpen || !dockVisible) return@LaunchedEffect
        if (artworkBrowserTarget != null) return@LaunchedEffect
        // Let the tab's AnimatedContent swap settle first.
        delay(350)
        val tabChanged = screen != lastSeededScreen
        if (screen != Screen.HOME && screen != Screen.LIBRARY && screen != Screen.APPS && screen != Screen.SETTINGS) {
            lastSeededScreen = screen
            return@LaunchedEffect
        }
        val contentHasFocus = when (screen) {
            Screen.HOME -> homeContentHasFocus
            Screen.LIBRARY -> libraryContentHasFocus
            Screen.APPS -> appsContentHasFocus
            Screen.SETTINGS -> settingsContentHasFocus
            else -> true
        }
        if (tabChanged || (!dockHasFocus && !contentHasFocus)) {
            lastSeededScreen = screen
            var landed = false
            for (attempt in 0 until 8) {
                val nowHasFocus = when (screen) {
                    Screen.HOME -> homeContentHasFocus
                    Screen.LIBRARY -> libraryContentHasFocus
                    Screen.APPS -> appsContentHasFocus
                    Screen.SETTINGS -> settingsContentHasFocus
                    else -> true
                }
                if (!tabChanged && (dockHasFocus || nowHasFocus)) {
                    landed = true
                    break
                }
                if (tabChanged && attempt > 0 && nowHasFocus && !dockHasFocus) {
                    landed = true
                    break
                }
                val claimed = if (screen == Screen.HOME) {
                    claimHomeEntry(currentHomePage)
                } else {
                    screenEntryClaims[screen]?.invoke() == true
                }
                if (claimed) {
                    landed = true
                    break
                }
                delay(80)
            }
            if (!landed) {
                val contentRequester = when (screen) {
                    Screen.HOME -> homeContentFocusRequester
                    Screen.LIBRARY -> libraryContentFocusRequester
                    Screen.APPS -> appsContentFocusRequester
                    Screen.SETTINGS -> settingsContentFocusRequester
                    else -> null
                }
                landed = contentRequester?.let {
                    runCatching { it.requestFocus(); true }.getOrDefault(false)
                } == true
            }
            RiftEditFocus.log("entry seed screen=$screen tabChanged=$tabChanged contentReq=$landed")
            if (!landed) {
                runCatching { homeFocusRequester.requestFocus() }
            }
        }
    }
    // R2 Bug 4 (Dec 20): lost-focus watchdog. If home
    // content and the dock both report no focus while no
    // sheet/modal owns it (a canFocus flip cleared the
    // focused node, a tile was removed under focus, a
    // page settle dropped it), focus is nowhere and the
    // D-pad feels dead. After a short grace (legitimate
    // focus transfers settle inside it), re-claim the
    // home content group — its enter redirect restores
    // the last focused tile/cell. Stands down in edit
    // mode (frames/chrome own focus there) and whenever
    // any overlay is up.
    LaunchedEffect(
        homeContentHasFocus, dockHasFocus, screen, homeEditing,
        statDetail, detailWidgetId, xWidgetPanelOpen, xMenuTarget,
        xStatKey, homeLayoutMenuOpen, addWidgetPickerOpen,
        quickSettingsOpen, setupOpen, playlistPickerGame,
        emulatorPickerGame, artworkBrowserTarget, fitEditorTarget
    ) {
        if (screen != Screen.HOME || homeEditing) return@LaunchedEffect
        if (homeContentHasFocus || dockHasFocus) return@LaunchedEffect
        if (statDetail != null || detailWidgetId != null || xWidgetPanelOpen ||
            xMenuTarget != null || xStatKey != null || homeLayoutMenuOpen ||
            addWidgetPickerOpen || quickSettingsOpen || setupOpen ||
            playlistPickerGame != null || emulatorPickerGame != null ||
            artworkBrowserTarget != null || fitEditorTarget != null
        ) return@LaunchedEffect
        kotlinx.coroutines.delay(600)
        if (homeContentHasFocus || dockHasFocus) return@LaunchedEffect
        RiftEditFocus.log("watchdog: home focus lost — re-claiming content")
        for (attempt in 0 until 10) {
            if (homeContentHasFocus) break
            // R3 hotfix: re-claim the tile primary, not
            // the content group (group requests park
            // focus on the invisible group node — the
            // watchdog was re-claiming a dead target).
            claimHomeEntry(currentHomePage)
            kotlinx.coroutines.delay(90)
        }
        RiftEditFocus.log("watchdog: re-claim done contentFocus=$homeContentHasFocus")
    }
    // Bug 17: leaving edit mode returns focus to the home
    // content (the edited tile's neighborhood via group entry),
    // never to nowhere. B/Done exit through exitHomeEdit; this
    // effect re-seeds once the frames unmount.
    LaunchedEffect(homeEditing) {
        if (!homeEditing && screen == Screen.HOME) {
            delay(150)
            if (!dockHasFocus && !homeContentHasFocus) {
                val landed = claimHomeEntry(currentHomePage)
                RiftEditFocus.log("edit exit focus restore req=$landed")
                if (landed != true) runCatching { homeFocusRequester.requestFocus() }
            }
        }
    }

    // Note 10 (Dec 19, crash-class): when a Pages-mode page
    // settles, focus must land on the INCOMING page — the old
    // behavior left focus on the disposed page's tile (lost) or
    // requested into an uncomposed page (crash). The request
    // goes to the current page's content group (only that page
    // attaches the requester now), guarded and retried until
    // the content reports focus, so it can only ever land on a
    // composed tile of the settled page. Edit mode is exempt:
    // the edit frames claim focus themselves. The add-a-page
    // ghost (currentHomePage == homePages.size) is exempt too:
    // its template cards take focus by search.
    // B1 hardening (Dec 20): the landing claim must never fire
    // while the pager is still animating — requesting focus
    // into a half-scrolled page made bring-into-view fight the
    // pager scroll during rapid bounces. The claim now waits
    // out the transition (~300ms animation + margin), stands
    // down while any sheet/dialog owns focus, and restarts
    // cleanly when the page changes again mid-wait (the effect
    // is keyed on the page, so a new bounce cancels the stale
    // claim instead of stacking a second one).
    LaunchedEffect(
        currentHomePage, homeLayoutMode, screen, homeEditing,
        addWidgetPickerOpen, homeLayoutMenuOpen, quickSettingsOpen, setupOpen
    ) {
        if (screen != Screen.HOME || homeLayoutMode != HomeLayoutMode.PAGES || homeEditing) {
            return@LaunchedEffect
        }
        if (addWidgetPickerOpen || homeLayoutMenuOpen || quickSettingsOpen || setupOpen) {
            return@LaunchedEffect
        }
        if (currentHomePage !in homePages.indices) return@LaunchedEffect
        RiftEditFocus.log("pages landing: page=$currentHomePage contentFocus=$homeContentHasFocus")
        // Let the pager finish its transition and the incoming
        // page attach the content requester before asking.
        delay(400)
        repeat(6) { attempt ->
            if (homeContentHasFocus) {
                RiftEditFocus.log("pages landing ok: page=$currentHomePage after $attempt tries")
                return@LaunchedEffect
            }
            // R3 hotfix: land on the incoming page's
            // tile primary (restored tile or first
            // cell), verified by homeContentHasFocus
            // above — not the page's content group.
            val ok = claimHomeEntry(currentHomePage)
            RiftEditFocus.log(
                "pages landing try $attempt: page=$currentHomePage req=$ok contentFocus=$homeContentHasFocus"
            )
            delay(100)
        }
        RiftEditFocus.log("pages landing FAILED: page=$currentHomePage contentFocus=$homeContentHasFocus")
    }

    // True fullscreen (v0.1.5, item 21 — status bar; v0.1.6: the
    // gesture navigation bar and its pill too, so the dock is never
    // cut off at the bottom). Immersive, always-on: swipe from an edge
    // reveals the system bars transiently (the escape), and the
    // physical Home key always returns to the launcher home. Re-applied
    // on every resume, because returning from another app or from a
    // system settings page can restore the bars.
    val activity = context as? Activity
    fun hideSystemBars() {
        // 0.5.8: delegates to the activity's applyImmersive,
        // which also re-applies on window-focus regain (the
        // fingerprint-unlock path ON_RESUME alone missed).
        (activity as? MainActivity)?.applyImmersive("resume")
    }
    LaunchedEffect(Unit) { hideSystemBars() }

    // Custom lock screen (v0.1.13): bring the service in line with
    // the saved toggle every time home opens (covers boot — the
    // receiver tries first — and a service killed while the app was
    // away). Cheap: a no-op when the toggle is off.
    LaunchedEffect(Unit) { com.overclocked.launcher.services.LockScreenController.sync(context) }

    // Metrics overlay (v0.4.2): same bring-in-line pattern — the pill
    // reappears after boot or a service kill when the toggle was on.
    LaunchedEffect(Unit) { com.overclocked.launcher.controlcenter.MetricsOverlayService.syncFromConfig(context) }
    LaunchedEffect(Unit) { com.overclocked.launcher.controlcenter.DiscordCallOverlayService.sync(context) }

    // FPS sampler (v0.4.2): keep the frame counter warm so the Control
    // Center FPS meter — and the metrics overlay — show a value the
    // moment the panel opens instead of waiting for a full window.
    LaunchedEffect(Unit) { com.overclocked.launcher.controlcenter.FpsSampler.start() }

    // Lock-screen game handoff (v0.1.13): a pending id that never
    // resolves is dropped after 5 seconds so a stale handoff can
    // never fire later. The actual launch runs in the effect after
    // launchGame is defined, below.
    val pendingLockId by pendingLockGameId.collectAsState()
    LaunchedEffect(pendingLockId) {
        if (pendingLockId == null) return@LaunchedEffect
        kotlinx.coroutines.delay(5_000)
        pendingLockGameId.value = null
    }

    // Keep-screen-on (v0.1.5, item 22): a quick-settings toggle, applied
    // as a window flag while enabled.
    // v0.2.3, bug 39: the flag used to be set once per toggle change and
    // never re-asserted, so a pause/resume could leave the window without
    // it. applyKeepScreenOn() sets the window flag AND the view-level
    // decorView.keepScreenOn, on every toggle change and every ON_RESUME.
    fun applyKeepScreenOn() {
        val window = activity?.window ?: return
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.keepScreenOn = keepScreenOn
    }
    LaunchedEffect(keepScreenOn) {
        applyKeepScreenOn()
    }

    // Rescan with a storage-wait retry: right after a reboot Rift
    // (the home launcher) can run before the SD card mounts, and the
    // saved ROM folder is unreadable for a bit. The repository keeps
    // the link and library untouched in that case and returns null;
    // retry every 15s (up to ~2 minutes) until storage answers, so
    // the library comes back on its own — no relink needed.
    var rescanRetryJob by remember { mutableStateOf<Job?>(null) }
    suspend fun attemptRescan(attempt: Int) {
        scanning = true
        val result = withContext(Dispatchers.IO) { repository.rescanRoms() }
        scanning = false
        if (result == null) {
            romStorageWaiting = true
            if (attempt < 8) {
                rescanRetryJob = scope.launch {
                    delay(15_000)
                    attemptRescan(attempt + 1)
                }
            }
        } else {
            romStorageWaiting = false
        }
    }
    fun doRescan() {
        rescanRetryJob?.cancel()
        scope.launch { attemptRescan(0) }
    }

    suspend fun refreshClusterTune() {
        ctStatus = ClusterTune.detect(context)
        ClusterTune.currentDriveMode(context)?.let { ctMode = it }
    }

    fun applyDriveMode(mode: ClusterTune.DriveMode) {
        ctMode = mode
        ctApplying = true
        ctShowInstall = false
        ctShowOpen = false
        ctNote = null
        // The first API call can wait up to 60 s for the user's one-time
        // approval in ClusterTune — runs off the main thread.
        scope.launch {
            ctNote = when (val result = ClusterTune.applyDriveMode(context, mode)) {
                ClusterTune.DriveModeResult.Applied -> "Applied in ClusterTune."
                ClusterTune.DriveModeResult.NotInstalled -> {
                    ctShowInstall = true
                    "Device not supported — ClusterTune is not installed. Install it to enable drive modes."
                }
                ClusterTune.DriveModeResult.NotSupported ->
                    "No usable ClusterTune profile found for this mode on this device."
                ClusterTune.DriveModeResult.AccessPending -> {
                    ctShowOpen = true
                    "ClusterTune is asking for approval. Answer its notification or dialog, then try again."
                }
                ClusterTune.DriveModeResult.AccessDenied -> {
                    ctShowOpen = true
                    "ClusterTune access was denied. Re-allow this launcher in ClusterTune Settings → App access."
                }
                is ClusterTune.DriveModeResult.Unavailable ->
                    "ClusterTune can't tune this device right now" +
                        (result.reason?.let { ": $it" } ?: ".") +
                        " Open ClusterTune to check its setup."
                is ClusterTune.DriveModeResult.Failed ->
                    "Couldn't apply the mode" +
                        (result.message?.let { ": $it" } ?: ".")
            }
            ctApplying = false
            // Re-read the live mode — the applied profile may have resolved
            // to a different mode name than the one tapped.
            ClusterTune.currentDriveMode(context)?.let { ctMode = it }
        }
    }

    val driveModeUi = DriveModeUi(
        status = ctStatus,
        currentMode = ctMode,
        applying = ctApplying,
        note = ctNote,
        showInstallAction = ctShowInstall,
        showOpenAction = ctShowOpen,
        onApply = ::applyDriveMode,
        onOpenClusterTune = { ClusterTune.openApp(context) },
        onInstallClusterTune = { ClusterTune.openInstallPage(context) }
    )

    // Load the installed-app list off the main thread; reload when a
    // manual category override changes (overrides change categories)
    // or when packages are installed/removed/updated (below), so All
    // Apps never needs a Rift restart to notice a new app. The short
    // delay coalesces bursts (an install fires ADDED then REPLACED);
    // the first load (tick 0) is not delayed.
    var appsRefreshTick by remember { mutableStateOf(0) }
    LaunchedEffect(appCategoryOverrides, appsRefreshTick) {
        if (appsRefreshTick > 0) delay(400)
        installedApps = withContext(Dispatchers.IO) {
            repository.getInstalledApps(appCategoryOverrides)
        }
    }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                // An updated/removed app may have a new icon; drop the
                // cached one so the reload re-renders it.
                val changedPackage = intent?.data?.schemeSpecificPart
                if (changedPackage != null &&
                    intent.action != Intent.ACTION_PACKAGE_ADDED
                ) {
                    repository.invalidateAppIcon(changedPackage)
                }
                appsRefreshTick++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    LaunchedEffect(Unit) {
        refreshClusterTune()
    }

    // Re-run detection when returning to the app (e.g. after answering the
    // ClusterTune approval, or after installing it) so a transient failure
    // never leaves the drive-mode control stuck in a stale state.
    // Returning also ends any in-progress play session: the time spent in
    // the game/app just left is attributed to its playtime total.
    // And it records a battery sample, so the battery detail popup's
    // drain graph fills in while the launcher runs (v0.1.4).
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // 0.5.7: the toast renderers key off this — in-app
            // while Rift is foreground, system overlay (in the
            // shared overlay service) everywhere else.
            if (event == Lifecycle.Event.ON_PAUSE) {
                RiftForeground.set(false)
                com.overclocked.launcher.data.Ochq.onBackground()
                // Rift Resume: remember which session Rift is
                // being left from, while it is still unsuspended
                // (the game is in front). The seal arms on
                // regain from this evidence alone, so a failed
                // resume attempt in between cannot disarm it.
                val leaving = resumeUi.session
                if (leaving != null && leaving.suspendedAtEpochMs == 0L &&
                    leaving.packageName != null
                ) {
                    captureLeaveSnapshot(leaving, "on-pause")
                } else {
                    ResumeDiagnostics.record(
                        "leave-snapshot",
                        "source=on-pause skipped suspendedAt=${leaving?.suspendedAtEpochMs} " +
                            ResumeDiagnostics.sessionSummary(leaving),
                    )
                }
            }
            if (event == Lifecycle.Event.ON_STOP) {
                // Rift Resume Tier 1: the root helper only runs
                // while Rift is in use; it restarts on regain.
                scope.launch { EnhancedAccess.stop() }
                // Rift Radio: a game/app took the screen — fade
                // the music out (it resumes on return).
                com.overclocked.launcher.data.RiftRadio.onRiftBackgrounded()
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                RiftForeground.set(true)
                // Rift Radio: back in Rift — resume if it was
                // playing when we left.
                com.overclocked.launcher.data.RiftRadio.onRiftForegrounded()
                // Rift Resume: Rift is back in front. Clear any
                // dive state from the resume that took us away,
                // and pre-arm the suspend seal NOW (synchronously,
                // before the first frame composes) when we were
                // in the tracked game — the seal plays on its
                // tile as the surface re-forms. This fires the
                // same for the hardware Home button and the
                // swipe-up gesture: Android reserves both, so
                // regaining foreground from a still-running
                // session is the trigger for both paths. The
                // liveness check in the coroutine below cancels
                // the seal if the session actually died.
                if (resumeUi.diveActive) {
                    com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
                    resumeUi.diveActive = false
                    resumeUi.diveFired = false
                    resumeUi.diveHolding = false
                    resumeUi.diveTargetKey = null
                    resumeUi.diveBounds = null
                    scope.launch {
                        resumeUi.diveProgress.snapTo(0f)
                        resumeUi.diveFade.snapTo(1f)
                    }
                }
                val returningSession = resumeUi.session
                val leaveSnapshot = resumeUi.leaveSnapshot
                val leftKey = resumeUi.leftSessionKey
                resumeUi.leaveSnapshot = null
                resumeUi.leftSessionKey = null
                // Liveness is re-verified on every regain (the
                // coroutine below), but the last-known verdict
                // stays painted until death is positively
                // confirmed. Resetting to UNKNOWN here (the
                // #112 behavior) hid the cracks and the seal
                // whenever the re-check lagged or misread the
                // suspend sequence — Chris's Dec 15 re-test
                // came home to no indicator at all. A task
                // killed from recents while Rift was away
                // keeps its cracks for the one beat the
                // confirmation re-check takes, then folds.
                scope.launch {
                    if (repository.enhancedAccessEnabled.first()) EnhancedAccess.start()
                }
                // Fix #3: the seal arms from the leave-time
                // snapshot alone, independent of the liveness
                // verdict that lands below. Fix #4: the arm
                // timestamp no longer carries a +120 ms
                // offset — the draw-in clock starts when the
                // tile first composes on screen
                // (RunningIndicator reports seal-visible), so
                // the Home transition cannot consume it. The
                // watchdog expires a seal whose tile never
                // becomes visible within the window (another
                // home page) instead of playing it invisibly.
                if (returningSession != null &&
                    (ResumeLogic.shouldArmSeal(leaveSnapshot, returningSession) ||
                        ResumeLogic.shouldArmSeal(leftKey, returningSession))
                ) {
                    resumeUi.sealTargetKey = returningSession.targetKey
                    resumeUi.sealPackage = returningSession.packageName
                    resumeUi.sealStartMs = android.os.SystemClock.uptimeMillis()
                    resumeUi.sealVisibleStartMs = 0L
                    val armedAt = resumeUi.sealStartMs
                    ResumeDiagnostics.record(
                        "seal-armed",
                        "target=${returningSession.targetKey} snapshotTask=${leaveSnapshot?.taskId} " +
                            "wasSuspended=${leaveSnapshot?.wasSuspended} leftKey=$leftKey",
                    )
                    scope.launch {
                        awaitSealVisibleDone(armedAt)
                        clearSealIfCurrent(armedAt, "watchdog")
                    }
                } else {
                    ResumeDiagnostics.record(
                        "seal-skipped",
                        "leftKey=$leftKey snapshot=${leaveSnapshot?.targetKey} " +
                            "wasSuspended=${leaveSnapshot?.wasSuspended} " +
                            ResumeDiagnostics.sessionSummary(returningSession),
                    )
                }
                // Re-sync the overlay service: the "Display over
                // other apps" grant may have just been given on
                // the system page we sent the user to.
                com.overclocked.launcher.controlcenter.MetricsOverlayService.syncFromConfig(context)
                hideSystemBars()
                applyKeepScreenOn() // v0.2.3, bug 39
                // Back in the foreground (device wake, back from a
                // game): if the daily worker found an update while a
                // game was in front, the full-screen prompt pops now
                // (snooze rules apply). Then run a fresh check if the
                // minimum interval has passed, and pop the prompt for
                // anything it finds — a release that dropped while
                // gaming surfaces here, not a day later. The check is
                // debounced inside AppUpdate (45-min floor, offline
                // skip), so resume storms cost no network.
                maybeShowUpdatePrompt()
                scope.launch {
                    AppUpdate.checkNowIfStale(context, repository)
                    maybeShowUpdatePrompt()
                }
                // Re-read the lock-screen grant states (v0.1.13) so
                // returning from a system settings page shows the
                // fresh state on the Settings rows.
                settingsRefreshTick++
                scope.launch {
                    // Safety net for the app list: if the launchable
                    // package set changed while Rift was away (the
                    // package receiver covers the live case), reload
                    // All Apps. Names only — no icon work unless the
                    // set actually changed.
                    val currentPackages = withContext(Dispatchers.IO) {
                        repository.launchablePackageNames()
                    }
                    if (currentPackages != installedApps.map { it.packageName }.toSet()) {
                        appsRefreshTick++
                    }
                    // Build 37: back from a game that applied its own drive mode: put the previous one back.
                    if (driveRestore.pending) {
                        val restore = driveRestore.consume(ClusterTune.currentDriveMode(context))
                        if (restore != null) {
                            ClusterTune.applyDriveMode(context, restore)
                            ctMode = restore
                        }
                        // v0.4.5 (wave 1): put the fan mode back too.
                        val restoreFan = withContext(Dispatchers.IO) {
                            driveRestore.consumeFan(
                                com.overclocked.launcher.controlcenter.OdinControl.readInt(
                                    context,
                                    com.overclocked.launcher.controlcenter.OdinControl.Key.FAN_MODE
                                )
                            )
                        }
                        if (restoreFan != null) {
                            withContext(Dispatchers.IO) {
                                com.overclocked.launcher.controlcenter.OdinControl.write(
                                    context,
                                    com.overclocked.launcher.controlcenter.OdinControl.Key.FAN_MODE,
                                    restoreFan.toString()
                                )
                                com.overclocked.launcher.controlcenter.OdinControl.notifyFanUi(context)
                            }
                        }
                    }
                    refreshClusterTune()
                    scope.launch { com.overclocked.launcher.data.GameSessionProfiles.restoreOnReturn(context) }
                    com.overclocked.launcher.data.DiscordInvites.onReturnedToLauncher()
                    com.overclocked.launcher.services.DiscordBottomScreenService.stop(context)
                    // 0.5.6 item 4: an emulator session just ended —
                    // re-pull RetroAchievements for that game (the
                    // emulator is what talks to RA, so exit is when
                    // a fresh unlock exists server-side). The 45 s
                    // buffer inside refreshProgress coalesces rapid
                    // close/reopen/close into at most one pull.
                    // New unlocks pay Rift points once and fire the
                    // signature toast (badge + points).
                    // Rift Resume: a session whose task is still
                    // alive stays open (marked suspended) so Jump
                    // Back In can resume it as one continuous
                    // session; only a dead task folds here. The
                    // RA pull below still runs either way — the
                    // emulator may have unlocked achievements
                    // before the user came back.
                    val liveSession = repository.activePlaySession()
                    val endedTarget = liveSession?.targetKey
                    val sessionStartedMs = liveSession?.startedEpochMs
                    if (liveSession != null && liveSession.packageName != null) {
                        // Fix #3: one two-read resolution. A
                        // Tier 1 snapshot absence folds only
                        // when a second valid snapshot agrees
                        // and Tier 2 does not read ALIVE —
                        // #113 treated one absence (including
                        // a helper error's empty snapshot) as
                        // ground-truth death and folded
                        // Chris's live Xendroid session seconds
                        // after Home.
                        val decision = resolveSessionLiveness(liveSession, "regain")
                        applyLivenessDecision(liveSession, decision, "regain")
                    } else {
                        repository.endPlaySession()
                    }
                    val stillOpen = repository.activePlaySession()
                    if (liveSession != null && stillOpen == null && endedTarget?.startsWith("game:") == true) {
                        val minutes = ((System.currentTimeMillis() - (sessionStartedMs ?: System.currentTimeMillis())) / 60_000L).toInt()
                        com.overclocked.launcher.data.CompatReports.deviceAccessEnabled =
                            repository.enhancedAccessEnabled.first()
                        com.overclocked.launcher.data.CompatReports.onSessionEnded(
                            context,
                            minutes,
                            com.overclocked.launcher.data.Ochq.state.value.linked,
                        )
                    } else if (stillOpen != null) {
                        com.overclocked.launcher.data.SessionFpsRecorder.start(context)
                    }
                    // RiftRaRefresh: the exit path logs every branch
                    // so a missing toast names its step (no session,
                    // non-game target, game not found, pull result)
                    // instead of failing silently.
                    android.util.Log.i("RiftRaRefresh", "exit check target=$endedTarget")
                    if (endedTarget != null && endedTarget.startsWith("game:")) {
                        val endedGameId = endedTarget.removePrefix("game:")
                        val endedGame = repository.scannedGames.first()
                            .firstOrNull { it.id == endedGameId }
                            ?: scannedGames.firstOrNull { it.id == endedGameId }
                        if (endedGame == null) {
                            android.util.Log.i("RiftRaRefresh", "exit game $endedGameId not in scanned games — no RA pull")
                        } else {
                            val raResult = com.overclocked.launcher.data.RetroAchievements
                                .refreshProgress(context, endedGame)
                            android.util.Log.i(
                                "RiftRaRefresh",
                                "exit refresh ${endedGame.title} result=" +
                                    if (raResult == null) "null (lookup/pull failed)"
                                    else "pulled=${raResult.pulled} newly=${raResult.newlyUnlocked.size} points=${raResult.pointsAwarded}",
                            )
                            if (raResult != null) {
                                enqueueRaUnlockToasts(
                                    endedGame.id, endedGame.title,
                                    raResult.newlyUnlocked, raResult.pointsAwarded,
                                )
                            }
                        }
                    }
                    repository.recordBatterySample(
                        com.overclocked.launcher.ui.components.batteryPercent(context)
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 0.5.6: milestone-earned toasts. Milestones are computed
    // live from tracked data; MilestoneTracker diffs the unlocked
    // set against its persisted seen set (first run seeds silently)
    // so each milestone toasts exactly once when its threshold is
    // crossed — a session ending, a game marked beaten.
    // 0.6.0: one evaluation feeds the toasts, the library header
    // points, and the Milestones tab, so all three always agree.
    val milestoneStates = remember(
        playtime, visibleGames, beatenGameIds, favoriteGameIds, playlists,
        gameMetadata, raAwardedCount, raUsername, capturesCount,
        milestoneCustomArtGames, milestoneDayLedger, milestoneEventFlags,
        milestoneComebackGames, milestoneSeasons, milestoneWindowMinutes,
        gameFirstSeen, milestoneTrackingStartMs,
    ) {
        com.overclocked.launcher.data.Milestones.evaluate(
            com.overclocked.launcher.data.Milestones.MilestoneInputs(
                playtime = playtime,
                games = visibleGames,
                beatenIds = beatenGameIds,
                favoriteIds = favoriteGameIds,
                playlistCount = playlists.size,
                metadata = gameMetadata,
                raAwardedCount = raAwardedCount,
                raLinked = raUsername != null,
                capturesCount = capturesCount,
                customArtGameIds = milestoneCustomArtGames,
                dayLedger = milestoneDayLedger,
                eventFlags = milestoneEventFlags,
                comebackGameIds = milestoneComebackGames,
                seasonsPlayed = milestoneSeasons,
                windowMinutes = milestoneWindowMinutes,
                gameFirstSeenMs = gameFirstSeen,
                trackingStartMs = milestoneTrackingStartMs,
                earnedIds = MilestoneTracker.earnedIds(context),
            )
        )
    }
    LaunchedEffect(milestoneStates, milestoneDataReady) {
        if (!milestoneDataReady) return@LaunchedEffect
        val newly = MilestoneTracker.record(context, milestoneStates)
        enqueueMilestoneToasts(newly)
    }

    // Battery sampling (v0.1.4): one sample every ~15 minutes while the
    // launcher runs, so the battery detail popup can draw a drain graph.
    // The repository drops samples under 10 minutes apart and older
    // than 24 hours, so this loop is cheap.
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(15 * 60 * 1000L)
            repository.recordBatterySample(
                com.overclocked.launcher.ui.components.batteryPercent(context)
            )
        }
    }

    // Stay in sync when ClusterTune (or another app) changes the applied
    // mode — no polling, just a ContentObserver. Registering the observer
    // on a device without ClusterTune used to throw SecurityException
    // ("Failed to find provider com.aure.clustertune.api") and crash the
    // launcher at startup, so the registration is guarded too even though
    // ClusterTune.registerObserver already returns an unregistered
    // observer when the provider is missing.
    DisposableEffect(Unit) {
        val observer = runCatching {
            ClusterTune.registerObserver(context) { uri ->
                if (uri == ClusterTuneApi.URI_STATE) {
                    scope.launch { ClusterTune.currentDriveMode(context)?.let { ctMode = it } }
                }
            }
        }.getOrNull()
        onDispose { observer?.let { context.contentResolver.unregisterContentObserver(it) } }
    }

    // Battery tile migration (v0.1.6): the battery tile leaves the
    // default home layout (its % and Wi-Fi now live in the top bar);
    // users who already had it keep it, everyone else gets the new
    // default. One-time, guarded inside the repository.
    LaunchedEffect(Unit) { repository.migrateBatteryTileDefault() }

    // Free placement (v0.1.10, item 4): one-time grid migration —
    // every existing home tile gets a grid cell from the order it
    // already had, so the layout on upgrade looks exactly like it did.
    // Then the v0.2.0 standard-grid migration: stored 15-box cells
    // are scaled onto the 6-column grid (96dp rows) and colliding
    // tiles are re-placed. Then the v0.1.12 home-style migration:
    // the user's stored style becomes the matching widgets, so the
    // home after the update looks like the home before it.
    LaunchedEffect(Unit) {
        repository.migrateFreePlacement()
        repository.migrateStandardGrid()
        // Device widget removal: drop any stored DEVICE_VISUAL
        // widget (home + lock), close its grid gap, and delete
        // the orphaned device pick. Runs BEFORE repairHomeLayout:
        // repair reads through the filtering decoder, so if it
        // rewrote a mangled layout first, the stored Device
        // widget would vanish before the gap could be measured.
        // (The style migration below no longer seeds a Device
        // widget, so nothing can re-create one after this pass.)
        repository.migrateRemoveDeviceVisual()
        // Plain Battery widget removal (Dec 19, 2026): placed
        // STAT/battery widgets become Battery Forecast in
        // place (duplicates drop with their gap closed). Same
        // ordering rule as the Device pass: before repair,
        // whose filtered reads would erase the stored stat.
        repository.migrateRemoveBatteryStatWidget()
        // Note 16 (Dec 19, 2026): the 6-column grid becomes 12
        // columns of true square cells. Runs after the
        // standard-grid pass and the two removal passes above
        // (its input is the settled 6-column layout — the
        // removal passes measure gaps in old units, and this
        // pass rewrites the widget JSON through the filtering
        // decoder, which would erase a stored Device widget
        // before its gap could be measured). Before repair,
        // which then sanitizes in square units. One-time,
        // versioned in the repository.
        repository.migrateSquareGrid()
        // Self-heal any home layout an older build mangled (tiles
        // on a nonexistent page, off-grid, or overlapping) — writes
        // back only when something actually changed.
        repository.repairHomeLayout()
        repository.migrateHomeStylesToWidgets()
        // v0.3.1: the ClusterTune card becomes a free widget (same spot).
        repository.migrateDriveModeToWidget()
    }

    // First-run setup (v0.1.6): auto-open the permission checklist
    // once, the first time the launcher runs with setup incomplete.
    // Initial value is true (assume complete until DataStore says
    // otherwise) so the flow never flashes open on a normal launch.
    LaunchedEffect(setupCompleted) {
        if (!setupCompleted && !didAutoOpenSetup) {
            didAutoOpenSetup = true
            setupOpen = true
        }
    }

    // One automatic rescan once the linked folders have loaded. A
    // saved parent folder alone also triggers it: if an older build
    // wiped the matched-folder entries on a boot-time scan, this
    // rescan re-matches them from the surviving parent link instead
    // of leaving the library empty until a manual relink.
    LaunchedEffect(romFolders, parentRomFolder) {
        if (!didInitialScan && (romFolders.isNotEmpty() || parentRomFolder != null)) {
            didInitialScan = true
            doRescan()
        }
    }

    // Permission launchers (v0.1.6): registered ONCE at the root and
    // always composed — a launcher registered inside a conditionally
    // composed panel can throw "Launcher has not been initialized" if
    // it fires before its registration effect runs, which is exactly
    // what crashed the R2 panel in 0.1.5. The Setup screen and the
    // quick-settings panel call these; the result refreshes on resume
    // via the lifecycle observer above.
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted state is re-read on resume; nothing to do here */ }
    // v0.4.2 (updates): POST_NOTIFICATIONS for the daily update alert.
    // Asked once, the first time the app runs with auto-check on; a
    // denial is final — updates still show in Settings > About.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted state is re-read where needed; nothing to do here */ }
    val homeRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* home-role state is re-read on resume */ }
    fun requestBluetoothPermission() {
        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
    // 0.5.6: photo/video access for the Recent captures widget.
    // Registered at the root like the launchers above; the widget
    // re-reads the grant on resume, so the result needs no handler.
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* granted state is re-read on resume; nothing to do here */ }
    fun requestMediaPermission() {
        mediaPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        )
    }
    fun requestHomeRole() {
        val intent = Permissions.homeRoleIntent(context)
        if (intent != null) {
            runCatching { homeRoleLauncher.launch(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_HOME_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        } else {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_HOME_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    // Updates: the daily background check runs even when the
    // launcher isn't open (WorkManager survives reboots), so schedule
    // it once here; KEEP means an existing schedule is left alone.
    // The notification permission is asked once, the first time the
    // app runs with auto-check on. On top of the daily floor, check
    // right now on launch (45-min minimum interval inside AppUpdate)
    // so a release that dropped since the last session pops the
    // full-screen prompt immediately instead of waiting for the
    // daily run. Foreground returns re-check in the ON_RESUME
    // observer above; the loop below covers Rift left in the
    // foreground for hours.
    LaunchedEffect(Unit) {
        // 0.5.6: daily Downloads update-alerts worker + a launch
        // check (30-min floor inside; first run seeds silently).
        UpdateAlerts.scheduleDailyCheck(context)
        scope.launch { UpdateAlerts.check(context) }
        AppUpdate.scheduleDailyCheck(context)
        AppUpdate.maybeRequestNotificationPermission(context, repository) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        AppUpdate.checkNowIfStale(context, repository)
        // Pop the full-screen prompt if a newer build is known (just
        // found above, or found earlier by the daily worker) and the
        // snooze rules allow it.
        maybeShowUpdatePrompt()
    }

    // Periodic foreground check: every ~4h while Rift stays in the
    // foreground (docked / idle on the home screen), check and pop
    // the full-screen prompt for anything new. delay() holds no
    // wakelock and never wakes the device — in Doze the timer simply
    // resumes late, and the ON_RESUME check covers the wake. Cycles
    // that land while a game is in front are skipped entirely; the
    // prompt is only ever set while Rift is resumed, so it can never
    // interrupt a game.
    LaunchedEffect(Unit) {
        while (true) {
            delay(java.util.concurrent.TimeUnit.HOURS.toMillis(4))
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                AppUpdate.checkNowIfStale(context, repository)
                maybeShowUpdatePrompt()
            }
        }
    }

    // ROM folder picker (Storage Access Framework).
    var pendingFolderSystem by remember { mutableStateOf<GameSystem?>(null) }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val system = pendingFolderSystem
        val replace = pendingFolderReplace
        pendingFolderSystem = null
        pendingFolderReplace = null
        if (uri != null && system != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                if (replace != null && replace.first == system) {
                    repository.replaceRomFolder(system, replace.second, uri.toString())
                } else {
                    repository.addRomFolder(system, uri.toString())
                }
                doRescan()
            }
        }
    }
    fun pickFolder(system: GameSystem) {
        pendingFolderSystem = system
        folderPicker.launch(null)
    }
    /** Platforms screen "Change": pick a new folder to swap in for one old one. */
    fun pickFolderToReplace(system: GameSystem, oldUri: String) {
        pendingFolderReplace = system to oldUri
        pendingFolderSystem = system
        folderPicker.launch(null)
    }

    // Parent ROM folder picker: one big folder, subfolders matched to
    // systems automatically (see RomScanner.matchSubfolders). One tap:
    // pick the folder and the rescan pulls every detected system in.
    // A toast reports what was detected (v0.1.3, item 12).
    // v0.4.0: DroidDeck sync folder picker (SAF tree, persisted read access).
    val droidDeckFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                repository.setDroidDeckFolder(uri.toString())
                val found = repository.scanDroidDeckFolder()
                Toast.makeText(
                    context,
                    if (found == null) "Couldn't read that folder" else "Found ${found.size} DroidDeck games",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    var pendingConfigFolder by remember { mutableStateOf<String?>(null) }
    val compatFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val kind = pendingConfigFolder
        pendingConfigFolder = null
        if (uri != null && kind != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            when (kind) {
                "drivers" -> {
                    com.overclocked.launcher.data.DriverFolders.takeRead(context, uri)
                    com.overclocked.launcher.data.DriverFolders.addLinked(context, uri.toString(), writable = false)
                }
                "ppsspp" -> com.overclocked.launcher.data.CompatReportStore.setPpssppTree(context, uri.toString())
                "azahar" -> com.overclocked.launcher.data.CompatReportStore.setAzaharTree(context, uri.toString())
            }
        }
    }
    fun pickCompatFolder(kind: String) {
        pendingConfigFolder = kind
        compatFolderPicker.launch(null)
    }
    val parentFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                repository.setParentRomFolder(uri.toString())
                doRescan()
                val detected = repository.parentMatchedSystems.first().size
                Toast.makeText(
                    context,
                    if (detected > 0) {
                        "Detected $detected console folder${if (detected == 1) "" else "s"}. Games are in the Games tab."
                    } else {
                        "No console folders detected. Check the folder holds one subfolder per system."
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Photo picker for the photo home widget (OpenDocument so the
    // permission is persistable and the photo survives restarts).
    // The size picked in the add-widget picker, applied when the
    // photo lands (the system picker runs in between).
    var pendingPhotoSize by remember { mutableStateOf(TileSize(1f, 192f)) }
    // The placement chosen in the picker, applied when the photo lands;
    // cancelling the system picker writes nothing (no reflow either).
    var pendingPhotoPlacement by remember { mutableStateOf<HomePlacement?>(null) }
    // Fix round (Note 22): the X panel's Change photo reuses
    // this picker against an existing Photo widget; null means
    // the picker is adding a new widget as before.
    var pendingPhotoRetargetId by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val retargetId = pendingPhotoRetargetId
                if (retargetId != null) {
                    val current = homeWidgets.firstOrNull { it.id == retargetId }
                    val fitSuffix = if (current?.target?.endsWith("|fit") == true) "|fit" else ""
                    repository.retargetHomeWidget(
                        retargetId,
                        uri.toString() + fitSuffix,
                        current?.label ?: "Photo"
                    )
                } else {
                    repository.addHomeWidget(
                        HomeWidget(
                            id = "photo-${uri.toString().hashCode()}",
                            type = HomeWidgetType.PHOTO,
                            label = "Photo",
                            target = uri.toString(),
                            position = 0,
                            size = pendingPhotoSize,
                            page = currentHomePage
                        ),
                        pendingPhotoPlacement
                    )
                }
                pendingPhotoPlacement = null
                pendingPhotoRetargetId = null
            }
        } else {
            pendingPhotoPlacement = null
            pendingPhotoRetargetId = null
        }
    }
    fun pickPhoto(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        pendingPhotoSize = size
        pendingPhotoPlacement = placement
        pendingPhotoRetargetId = null
        photoPicker.launch(arrayOf("image/*"))
    }

    /** Fix round (Note 22): swap an existing Photo widget's picture. */
    fun changePhoto(widget: HomeWidget) {
        pendingPhotoRetargetId = widget.id
        pendingPhotoPlacement = null
        photoPicker.launch(arrayOf("image/*"))
    }

    // Background image picker (OpenDocument so the permission persists).
    val backgroundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                repository.setCustomBackgroundImage(uri.toString())
            }
        }
    }
    fun pickBackgroundImage() {
        backgroundPicker.launch(arrayOf("image/*"))
    }

    // Artwork pickers (v0.1.5, item 19): per-game and per-console custom
    // images, picked via SAF so the permission persists across restarts.
    var pendingArtworkGame by remember { mutableStateOf<GameEntry?>(null) }
    var pendingArtworkSystem by remember { mutableStateOf<GameSystem?>(null) }
    val gameArtworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val game = pendingArtworkGame
        pendingArtworkGame = null
        if (uri != null && game != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                repository.setGameArtwork(game.id, uri.toString())
                // 0.6.0 Cover Artist: a device-picked cover is manual art.
                repository.recordManualArt(game.id)
            }
        }
    }
    val consoleArtworkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val system = pendingArtworkSystem
        pendingArtworkSystem = null
        if (uri != null && system != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                repository.setConsoleArtwork(system, uri.toString())
            }
        }
    }
    fun pickGameArtwork(game: GameEntry) {
        pendingArtworkGame = game
        gameArtworkPicker.launch(arrayOf("image/*"))
    }
    fun pickConsoleArtwork(system: GameSystem) {
        pendingArtworkSystem = system
        consoleArtworkPicker.launch(arrayOf("image/*"))
    }

    // Animated-GIF home background picker (v0.1.5, item 24).
    val gifPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                // Validate the GIF decodes before saving it (v0.1.6):
                // an undecodable file used to save silently and then
                // show nothing on the home screen.
                val decodes = withContext(Dispatchers.IO) {
                    runCatching {
                        ImageDecoder.decodeDrawable(
                            ImageDecoder.createSource(context.contentResolver, uri)
                        )
                    }.isSuccess
                }
                if (!decodes) {
                    Toast.makeText(
                        context,
                        "That file couldn't be used as a live wallpaper",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                repository.setBackgroundGif(uri.toString())
            }
        }
    }
    fun pickBackgroundGif() {
        gifPicker.launch(arrayOf("image/gif"))
    }

    // DroidDeck detection (v0.1.5, item 12): the Steam / PC system opens
    // DroidDeck's own Steam front-end. DroidDeck exposes no launchable
    // per-game entry, so the tile opens DroidDeck itself — that limit is
    // stated on the tile ("Opens DroidDeck").
    val droidDeckPackage = DROIDDECK_PACKAGES.firstOrNull { p -> installedApps.any { it.packageName == p } } ?: installedApps.firstOrNull {
        it.label.contains("droiddeck", ignoreCase = true) ||
            it.packageName.contains("droiddeck", ignoreCase = true)
    }?.packageName
    fun openDroidDeck() {
        val pkg = droidDeckPackage
        if (pkg != null) {
            // No playtime tracking for DroidDeck itself — it is a
            // front-end, not a game (launchPackage is declared below,
            // and local functions can't be called before their
            // declaration point).
            if (!repository.launchApp(pkg)) {
                Toast.makeText(context, "Could not launch $pkg", Toast.LENGTH_SHORT).show()
            }
        } else Toast.makeText(context, "DroidDeck is not installed", Toast.LENGTH_SHORT).show()
    }

    fun openMachlator() {
        val pkg = listOf("com.K1rAQu.Machlator").firstOrNull { id ->
            installedApps.any { it.packageName == id }
        }
        Toast.makeText(
            context,
            "Opens Machlator only. The game does not start.",
            Toast.LENGTH_LONG,
        ).show()
        if (pkg != null) {
            if (!repository.launchApp(pkg)) {
                Toast.makeText(context, "Could not launch Machlator", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Machlator is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    fun opensEmulatorOnly(emulatorName: String): Boolean {
        val n = emulatorName.lowercase().replace(" ", "").replace("-", "")
        if (EmulatorLaunch.PARKED.any { n.startsWith(it) }) return true
        return n == "bachatas4" || n == "bachata" || n == "lemuroid" || n == "mgba"
    }

    // SteamGridDB scraping (v0.1.5, item 19; v0.1.6 diagnostics).
    // With no API key set the scrape prompts for the key
    // (needsApiKeyPrompt dialog) instead of failing silently. Every
    // outcome is surfaced per failure class — an auth failure says so
    // plainly instead of just counting 0 found. The key is never logged.
    fun outcomeToast(outcome: SteamGridDb.ScrapeOutcome, name: String) {
        val message = when (outcome) {
            is SteamGridDb.ScrapeOutcome.Found -> "Artwork found for $name"
            SteamGridDb.ScrapeOutcome.NoMatch -> "No match on SteamGridDB for $name"
            SteamGridDb.ScrapeOutcome.NoImage -> "No artwork on SteamGridDB for $name"
            SteamGridDb.ScrapeOutcome.AuthFailed -> "API key was rejected. Check the key in Settings"
            SteamGridDb.ScrapeOutcome.NetworkError -> "Couldn't reach SteamGridDB"
            is SteamGridDb.ScrapeOutcome.HttpError -> "SteamGridDB error ${outcome.code}"
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    /** Ping SteamGridDB with a key and report the result; persists the
     * verified state (never on a network error — an offline check must
     * not clear a previously verified key). */
    fun testApiKey(key: String, onResult: (SteamGridDb.KeyCheck) -> Unit) {
        scope.launch {
            val result = SteamGridDb.testApiKey(key)
            if (result != SteamGridDb.KeyCheck.NETWORK_ERROR) {
                repository.setSteamGridDbKeyValid(result == SteamGridDb.KeyCheck.VALID)
            }
            onResult(result)
        }
    }

    /** Save a changed key and re-validate it live when it is new and
     * non-blank, so the Settings checkmark stays honest. The live
     * check is DEBOUNCED (v0.2.0, item 3): the old version fired a
     * network call plus a DataStore write on EVERY keystroke, which
     * is what made the field jump back while typing — now it waits
     * ~900 ms after the last keystroke. The Test button still checks
     * immediately. */
    fun onSteamGridDbKeyChanged(key: String) {
        scope.launch {
            repository.setSteamGridDbKey(key)
            if (key.isBlank()) {
                repository.setSteamGridDbKeyValid(null)
            }
        }
        steamGridDbKeyValidationJob?.cancel()
        if (key.isBlank()) return
        steamGridDbKeyValidationJob = scope.launch {
            delay(900)
            val result = SteamGridDb.testApiKey(key)
            if (result != SteamGridDb.KeyCheck.NETWORK_ERROR) {
                repository.setSteamGridDbKeyValid(result == SteamGridDb.KeyCheck.VALID)
            }
        }
    }

    /** v0.4.3 (social panel): save the Discord app client ID. */
    fun onDiscordClientIdChanged(id: String) {
        scope.launch { repository.setDiscordClientId(id) }
    }

    /** Fetch richer metadata for one game (B72, Wave 2: the
     * six-source aggregator — ScreenScraper primary, then
     * TheGamesDB, MobyGames, IGDB, EmuMovies, with HowLongToBeat
     * + Wikipedia as the keyless fallback). Never throws; empty
     * results are stored too (with a timestamp) so scrape-all
     * doesn't re-hammer the sources — re-fetch only after 7 days,
     * or when forced from the game's detail sheet.
     *
     * A game the user edited by hand keeps its edits: a re-scrape
     * only fills fields the user left blank. */
    fun fetchMetadataFor(game: GameEntry, force: Boolean = false) {
        scope.launch {
            var existing = repository.gameMetadata.first()[game.id]
            if (existing == null) {
                // 0.5.0: restore from the on-disk metadata cache before going online.
                val restored = withContext(Dispatchers.IO) { com.overclocked.launcher.data.MetadataDiskCache.read(context, game.id) }
                if (restored != null) {
                    repository.setGameMetadata(game.id, restored)
                    existing = restored
                }
            }
            // B76: records scraped before spines existed are refreshed once.
            val freshEnough = existing != null &&
                existing.scrapeVersion >= com.overclocked.launcher.data.METADATA_SCRAPE_VERSION &&
                System.currentTimeMillis() - existing.fetchedEpochMs < 7L * 24 * 60 * 60 * 1000
            if (existing != null && freshEnough && !force) return@launch
            val creds = repository.metadataCredentials.first()
            val fresh = MetadataAggregator.fetch(game.title, game.system, creds)
            val merged = if (existing?.userEdited == true) {
                // Keep the user's hand edits; fill only the blanks.
                MetadataAggregator.merge(existing, fresh)
                    .copy(fetchedEpochMs = fresh.fetchedEpochMs, userEdited = true)
            } else fresh
            repository.setGameMetadata(game.id, merged)
        }
    }

    /**
     * B72 (Wave 2): metadata-only scrape-all — the same loop shape
     * as [scrapeAllArtwork] but it needs no SteamGridDB key (the
     * keyless sources always run) and only visits games whose
     * metadata is missing or older than 7 days. Runs sequentially
     * so ScreenScraper's free tier is never hammered in parallel.
     */
    fun scrapeAllMetadata() {
        scope.launch {
            metadataScraping = true
            metadataScrapeStatus = null
            metadataScrapeProgress = null
            val creds = repository.metadataCredentials.first()
            val games = repository.scannedGames.first() + scannedGames.filter { it.system == GameSystem.PC }
            val current = repository.gameMetadata.first()
            val now = System.currentTimeMillis()
            val targets = games.filter { game ->
                val existing = current[game.id]
                existing == null || existing.scrapeVersion < com.overclocked.launcher.data.METADATA_SCRAPE_VERSION ||
                    now - existing.fetchedEpochMs >= 7L * 24 * 60 * 60 * 1000
            }
            var enriched = 0
            var blank = 0
            for ((index, game) in targets.withIndex()) {
                metadataScrapeProgress = "Fetching metadata ${index + 1}/${targets.size}…"
                val existing = current[game.id]
                val fresh = runCatching {
                    MetadataAggregator.fetch(game.title, game.system, creds)
                }.getOrNull()
                if (fresh == null) { blank++; continue }
                val merged = if (existing?.userEdited == true) {
                    MetadataAggregator.merge(existing, fresh)
                        .copy(fetchedEpochMs = fresh.fetchedEpochMs, userEdited = true)
                } else fresh
                repository.setGameMetadata(game.id, merged)
                if (merged.hasAnything) enriched++ else blank++
            }
            metadataScraping = false
            metadataScrapeProgress = null
            metadataScrapeStatus = "Metadata for $enriched games" +
                if (blank > 0) " · $blank with nothing found" else ""
        }
    }

    // v0.4.0 (32): hero and logo come with every scrape. A slot the user picked
    // by hand is left alone; empty or previously scraped slots are filled.
    suspend fun scrapeExtrasFor(game: GameEntry): Int {
        val heroNow = repository.gameHeroArtwork.first()[game.id]
        val logoNow = repository.gameLogoArtwork.first()[game.id]
        // Chris, Dec 12: icons scrape too, into the icon slot the
        // artwork browser already fills by hand.
        val iconNow = repository.gameIconArtwork.first()[game.id]
        fun open(p: String?) = p == null || SteamGridDb.isDownloadedArtwork(p, dataFolderUri)
        val wanted = buildSet {
            if (open(heroNow) && "HERO" !in scrapeTypesOff) add(com.overclocked.launcher.data.ArtworkSlot.HERO)
            if (open(logoNow) && "LOGO" !in scrapeTypesOff) add(com.overclocked.launcher.data.ArtworkSlot.LOGO)
            if (open(iconNow) && "ICON" !in scrapeTypesOff) add(com.overclocked.launcher.data.ArtworkSlot.ICON)
        }
        if (wanted.isEmpty()) return 0
        val got = SteamGridDb.scrapeGameExtras(
            context, steamGridDbKey, game.title, game.id, scrapeRegion, dataFolderUri,
            steamAppId = game.launchSpec?.takeIf { it.startsWith("steam:") }?.removePrefix("steam:"), wanted = wanted
        )
        got.forEach { (slot, path) -> repository.setGameArtworkSlot(game.id, slot, path) }
        return got.size
    }

    /** True when [game]'s metadata is missing, predates the current
     * scraper version, or is older than 7 days — the same targets
     * [scrapeAllMetadata] visits. Used by the bulk art scrape so
     * the METADATA toggle can pull metadata-only passes. */
    fun needsMetadataRefresh(game: GameEntry, current: Map<String, GameMetadata>): Boolean {
        val md = current[game.id] ?: return true
        return md.scrapeVersion < com.overclocked.launcher.data.METADATA_SCRAPE_VERSION ||
            System.currentTimeMillis() - md.fetchedEpochMs >= 7L * 24 * 60 * 60 * 1000
    }

    /**
     * True when [game] still needs a spine fetched (big PR): no
     * chosen spine slot AND its metadata record has no spine URL.
     * The old gate only fired for missing/pre-spine records, so a
     * current record whose spine fetch missed (ScreenScraper had
     * none that day, or a transient failure) was never retried.
     * Retry is throttled by record age (7 days, matching
     * [needsMetadataRefresh]) so bulk scrapes don't hammer
     * ScreenScraper; per-game forced scrapes bypass this gate.
     */
    fun needsSpine(game: GameEntry, current: Map<String, GameMetadata>, chosen: Map<String, String>): Boolean {
        if (game.id in chosen) return false
        val md = current[game.id] ?: return true
        if (md.spineUrl != null) return false
        return md.scrapeVersion < com.overclocked.launcher.data.METADATA_SCRAPE_VERSION ||
            System.currentTimeMillis() - md.fetchedEpochMs >= 7L * 24 * 60 * 60 * 1000
    }

    /** B76: fetch the game's ScreenScraper record (box-2D-side spine included) and store the spine in ScreenScraperDB/Spines. */
    suspend fun scrapeSpineFor(game: GameEntry): Boolean {
        val existing = repository.gameMetadata.first()[game.id]
        val fresh = MetadataAggregator.fetch(game.title, game.system, repository.metadataCredentials.first())
        val merged = if (existing?.userEdited == true) {
            MetadataAggregator.merge(existing, fresh).copy(fetchedEpochMs = fresh.fetchedEpochMs, userEdited = true)
        } else fresh
        repository.setGameMetadata(game.id, merged) // also downloads the spine
        return merged.spineUrl != null
    }

    fun scrapeGame(game: GameEntry) {
        if (steamGridDbKey.isBlank()) { needsApiKeyPrompt = true; return }
        scope.launch {
            val progressRun = com.overclocked.launcher.services.ScrapeProgressCenter.start("Scraping artwork", 1)
            com.overclocked.launcher.services.ScrapeProgressCenter.update(progressRun, 0, game.title)
            val outcome = SteamGridDb.scrapeGameArtwork(
                context, steamGridDbKey, game.title, game.id, scrapeRegion, dataFolderUri,
                steamAppId = game.launchSpec?.takeIf { it.startsWith("steam:") }?.removePrefix("steam:")
            )
            scrapeOutcomes = scrapeOutcomes + ("game:${game.id}" to outcome)
            if (outcome is SteamGridDb.ScrapeOutcome.Found) {
                repository.setGameArtwork(game.id, outcome.path)
                // METADATA toggle: a single-game scrape fetches its
                // info only when metadata is on (same gate as the
                // bulk scrape below).
                if ("METADATA" !in scrapeTypesOff) {
                    fetchMetadataFor(game, force = "SPINE" !in scrapeTypesOff)
                }
            }
            // Box art, hero, logo and icon together; a missing type is skipped.
            runCatching { scrapeExtrasFor(game) }
            com.overclocked.launcher.services.ScrapeProgressCenter.finish(
                progressRun,
                if (outcome is SteamGridDb.ScrapeOutcome.Found) "Artwork found for ${game.title}" else "No artwork for ${game.title}",
                ok = outcome is SteamGridDb.ScrapeOutcome.Found
            )
            scope.launch {
                kotlinx.coroutines.delay(9_000)
                com.overclocked.launcher.services.ScrapeProgressCenter.clear(progressRun)
            }
            outcomeToast(outcome, game.title)
        }
    }
    fun scrapeConsole(system: GameSystem) {
        if (steamGridDbKey.isBlank()) { needsApiKeyPrompt = true; return }
        scope.launch {
            val outcome = SteamGridDb.scrapeConsoleArtwork(
                context, steamGridDbKey, system, scrapeRegion, dataFolderUri
            )
            scrapeOutcomes = scrapeOutcomes + ("console:${system.name}" to outcome)
            if (outcome is SteamGridDb.ScrapeOutcome.Found) {
                repository.setConsoleArtwork(system, outcome.path)
            }
            outcomeToast(outcome, system.label)
        }
    }
    fun scrapeAllArtwork() {
        // B76: "Artwork to scrape" decides which types are fetched; Spines come from ScreenScraper and need no SteamGridDB key.
        val boxOn = "BOX" !in scrapeTypesOff
        val heroOn = "HERO" !in scrapeTypesOff
        val logoOn = "LOGO" !in scrapeTypesOff
        val iconOn = "ICON" !in scrapeTypesOff
        val spineOn = "SPINE" !in scrapeTypesOff
        // METADATA toggle: the standalone game-info fetch below.
        // Spine fetches still pull their ScreenScraper record even
        // with metadata off — the spine comes from that record.
        val metadataOn = "METADATA" !in scrapeTypesOff
        val sgdbNeeded = boxOn || heroOn || logoOn || iconOn
        if (sgdbNeeded && steamGridDbKey.isBlank()) { needsApiKeyPrompt = true; return }
        scope.launch {
            scrapingArtwork = true
            scrapeProgress = null
            // Validate the key FIRST — a rejected key aborts before
            // looping, so 0/71 never again reads as "no art found".
            if (sgdbNeeded) when (SteamGridDb.testApiKey(steamGridDbKey)) {
                SteamGridDb.KeyCheck.INVALID -> {
                    repository.setSteamGridDbKeyValid(false)
                    scrapingArtwork = false
                    scrapeStatus = "API key was rejected. Check the key in Settings"
                    return@launch
                }
                SteamGridDb.KeyCheck.NETWORK_ERROR -> {
                    scrapingArtwork = false
                    scrapeStatus = "Couldn't reach SteamGridDB. Check the connection and try again"
                    return@launch
                }
                SteamGridDb.KeyCheck.VALID -> repository.setSteamGridDbKeyValid(true)
            }
            // v0.4.0: Steam / PC folder games too (Steam App ID lookups).
            val games = repository.scannedGames.first() + scannedGames.filter { it.system == GameSystem.PC }
            val currentGameArt = repository.gameArtwork.first()
            val currentHero = repository.gameHeroArtwork.first()
            val currentLogo = repository.gameLogoArtwork.first()
            val currentIcon = repository.gameIconArtwork.first()
            val currentSpine = repository.gameSpineArtwork.first()
            val currentMeta = repository.gameMetadata.first()
            val creds = repository.metadataCredentials.first()
            val spineWork = spineOn && creds.hasScreenScraper
            // Empty platform selection means all platforms. A game is visited when
            // any selected type is still missing for it.
            val targetGames = games.filter { game ->
                (scrapePlatforms.isEmpty() || game.system.name in scrapePlatforms) &&
                    ((boxOn && game.id !in currentGameArt) ||
                        (heroOn && game.id !in currentHero) ||
                        (logoOn && game.id !in currentLogo) ||
                        (iconOn && game.id !in currentIcon) ||
                        (spineWork && needsSpine(game, currentMeta, currentSpine)) ||
                        (metadataOn && needsMetadataRefresh(game, currentMeta)))
            }
            // Consoles are counted up front so the notification-center
            // progress total covers the whole run (Chris, Dec 12).
            val currentConsoleArt = repository.consoleArtwork.first()
            val targetSystems = if (!sgdbNeeded) emptyList() else GameSystem.romSystems.filter { system ->
                (scrapePlatforms.isEmpty() || system.name in scrapePlatforms) &&
                    system.name !in currentConsoleArt
            }
            val progressRun = com.overclocked.launcher.services.ScrapeProgressCenter.start(
                "Scraping artwork", targetGames.size + targetSystems.size
            )
            fun finishProgress(detail: String, ok: Boolean = true) {
                com.overclocked.launcher.services.ScrapeProgressCenter.finish(progressRun, detail, ok)
                scope.launch {
                    kotlinx.coroutines.delay(9_000)
                    com.overclocked.launcher.services.ScrapeProgressCenter.clear(progressRun)
                }
            }
            var found = 0
            var noArt = 0
            var failed = 0
            var metadataRequested = 0
            for ((index, game) in targetGames.withIndex()) {
                scrapeProgress = "Scraping ${index + 1}/${targetGames.size}…"
                com.overclocked.launcher.services.ScrapeProgressCenter.update(progressRun, index, game.title)
                var got = false
                if (boxOn && game.id !in currentGameArt) {
                    val outcome = SteamGridDb.scrapeGameArtwork(
                        context, steamGridDbKey, game.title, game.id, scrapeRegion, dataFolderUri,
                        steamAppId = game.launchSpec?.takeIf { it.startsWith("steam:") }?.removePrefix("steam:")
                    )
                    scrapeOutcomes = scrapeOutcomes + ("game:${game.id}" to outcome)
                    when (outcome) {
                        // Box art goes to the cover slot (setGameArtwork), never the icon slot.
                        is SteamGridDb.ScrapeOutcome.Found -> {
                            repository.setGameArtwork(game.id, outcome.path)
                            got = true
                        }
                        SteamGridDb.ScrapeOutcome.NoMatch,
                        SteamGridDb.ScrapeOutcome.NoImage -> {}
                        SteamGridDb.ScrapeOutcome.AuthFailed -> {
                            failed++
                            scrapingArtwork = false
                            scrapeProgress = null
                            scrapeStatus = "API key was rejected. Check the key in Settings"
                            finishProgress("API key was rejected. Check the key in Settings", ok = false)
                            return@launch
                        }
                        else -> failed++
                    }
                }
                if ((heroOn || logoOn || iconOn) && runCatching { scrapeExtrasFor(game) }.getOrDefault(0) > 0) got = true
                var spineDone = false
                if (spineWork && needsSpine(game, currentMeta, currentSpine) &&
                    runCatching { scrapeSpineFor(game) }.getOrDefault(false)) {
                    got = true
                    spineDone = true
                }
                // METADATA toggle: the standalone game-info fetch.
                // Skipped when the spine fetch just stored a fresh
                // record for this game, and when metadata is off.
                if (metadataOn && !spineDone && needsMetadataRefresh(game, currentMeta)) {
                    fetchMetadataFor(game)
                    metadataRequested++
                }
                if (got) found++ else noArt++
                com.overclocked.launcher.services.ScrapeProgressCenter.update(progressRun, index + 1, game.title)
            }
            for ((sysIndex, system) in targetSystems.withIndex()) {
                com.overclocked.launcher.services.ScrapeProgressCenter.update(
                    progressRun, targetGames.size + sysIndex, system.label
                )
                val outcome = SteamGridDb.scrapeConsoleArtwork(
                    context, steamGridDbKey, system, scrapeRegion, dataFolderUri
                )
                scrapeOutcomes = scrapeOutcomes + ("console:${system.name}" to outcome)
                when (outcome) {
                    is SteamGridDb.ScrapeOutcome.Found -> {
                        repository.setConsoleArtwork(system, outcome.path)
                        found++
                    }
                    SteamGridDb.ScrapeOutcome.NoMatch,
                    SteamGridDb.ScrapeOutcome.NoImage -> noArt++
                    SteamGridDb.ScrapeOutcome.AuthFailed -> {
                        failed++
                        scrapingArtwork = false
                        scrapeProgress = null
                        scrapeStatus = "API key was rejected. Check the key in Settings"
                        finishProgress("API key was rejected. Check the key in Settings", ok = false)
                        return@launch
                    }
                    else -> failed++
                }
                com.overclocked.launcher.services.ScrapeProgressCenter.update(
                    progressRun, targetGames.size + sysIndex + 1, system.label
                )
            }
            scrapingArtwork = false
            scrapeProgress = null
            scrapeStatus = if (!boxOn && !heroOn && !logoOn && !iconOn && !spineOn && metadataOn) {
                // Metadata-only pass: no art was attempted, so the
                // art counts would read as "0 found · N with no art".
                if (metadataRequested > 0) "Metadata refresh started for $metadataRequested games"
                else "Metadata is up to date"
            } else {
                "Found artwork for $found · $noArt with no art on SteamGridDB" +
                    (if (failed > 0) " · $failed failed" else "") +
                    (if (metadataRequested > 0) " · metadata for $metadataRequested" else "")
            }
            finishProgress(scrapeStatus ?: "Scrape complete")
        }
    }

    /** Clear downloaded (cached) scraped artwork — custom-picked SAF
     * images are never touched. */
    fun clearDownloadedArtwork() {
        scope.launch {
            val gameArt = repository.gameArtwork.first()
            val consoleArt = repository.consoleArtwork.first()
            var deleted = 0
            // Downloaded art is a plain cache path OR a document URI
            // inside the picked data folder (v0.1.8, item 8); a
            // user-picked image lives elsewhere and is never touched.
            fun deleteDownloaded(path: String) {
                if (path.startsWith("content://")) {
                    runCatching {
                        android.provider.DocumentsContract.deleteDocument(
                            context.contentResolver, Uri.parse(path)
                        )
                    }
                } else {
                    runCatching { java.io.File(path).delete() }
                }
            }
            gameArt.forEach { (id, path) ->
                if (SteamGridDb.isDownloadedArtwork(path, dataFolderUri)) {
                    deleteDownloaded(path)
                    repository.setGameArtwork(id, null)
                    deleted++
                }
            }
            consoleArt.forEach { (name, path) ->
                if (SteamGridDb.isDownloadedArtwork(path, dataFolderUri)) {
                    deleteDownloaded(path)
                    runCatching {
                        repository.setConsoleArtwork(GameSystem.valueOf(name), null)
                    }
                    deleted++
                }
            }
            Toast.makeText(
                context,
                "Cleared $deleted downloaded artwork image${if (deleted == 1) "" else "s"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * 0.5.7: evaluate milestones against the projected
     * just-started session. Declared before
     * startTrackedSession: local functions are only visible
     * from their declaration point onward.
     */
    suspend fun evaluateLaunchMilestones(key: String) {
        if (!key.startsWith("game:")) return
        val gameId = key.removePrefix("game:")
        val playtimeNow = repository.playtime.first()
        val games = repository.scannedGames.first()
        val game = games.firstOrNull { it.id == gameId } ?: return
        val beaten = repository.beatenGameIds.first()
        val today = System.currentTimeMillis() / 86_400_000L
        val alreadyPlayed = playtimeNow.entries
            .filter { (k, v) -> k.startsWith("game:") && v.sessions > 0 }
            .map { it.key.removePrefix("game:") }
            .toSet()
        val projected = com.overclocked.launcher.data.Milestones.projectSession(
            playtimeNow, gameId, elapsedMinutes = 0, today = today,
        )
        // 0.6.0: launch-time evaluation uses the full inputs with
        // the projected playtime + a projected ledger day, so
        // Double Feature / streaks can fire at launch too.
        val ledgerNow = repository.dayLedger.first()
        val projectedLedger = com.overclocked.launcher.data.DayLedgerMath.withSession(
            ledgerNow, gameId, System.currentTimeMillis(), minutes = 0,
        )
        val states = com.overclocked.launcher.data.Milestones.evaluate(
            com.overclocked.launcher.data.Milestones.MilestoneInputs(
                playtime = projected,
                games = games,
                beatenIds = beaten,
                favoriteIds = repository.favoriteGameIds.first(),
                playlistCount = repository.playlists.first().size,
                metadata = repository.gameMetadata.first(),
                raAwardedCount = com.overclocked.launcher.data.RiftPoints.awardedCount.value,
                raLinked = com.overclocked.launcher.data.RetroAchievements.username.value != null,
                capturesCount = capturesCount,
                customArtGameIds = repository.customArtGameIds.first(),
                dayLedger = projectedLedger,
                eventFlags = repository.milestoneEventFlags.first(),
                comebackGameIds = repository.comebackGameIds.first(),
                seasonsPlayed = repository.milestoneSeasons.first(),
                windowMinutes = repository.milestoneWindowMinutes.first(),
                gameFirstSeenMs = repository.gameFirstSeen.first(),
                trackingStartMs = repository.milestoneTrackingStartMs.first(),
                earnedIds = MilestoneTracker.earnedIds(context),
            )
        )
        val newly = MilestoneTracker.record(context, states)
        // The per-game first launch leads: it is the moment the
        // player just caused. No points — the catalogue's First
        // Launch points are a one-time global award, and showing
        // points this toast did not pay would be a lie.
        val sessionsBefore = playtimeNow[key]?.sessions ?: 0
        if (sessionsBefore == 0 &&
            MilestoneTracker.checkFirstLaunch(context, gameId, alreadyPlayed)
        ) {
            RiftToastBus.enqueue(
                kind = RiftToastKind.MILESTONE,
                kicker = "FIRST LAUNCH",
                title = game.title,
                body = "First time playing in Rift",
                target = RiftToastTarget.Milestones,
                dedupeKey = "first-launch:$gameId",
            )
        }
        enqueueMilestoneToasts(newly)
    }

    /**
     * 0.5.7: start a play session and immediately evaluate
     * milestones against the projected session, so launch-time
     * milestones (this game's first launch, session counts,
     * games/systems played, streaks) toast as the game starts —
     * over the game itself when overlay toasts are on — instead
     * of waiting for the session to end. Sessions were only ever
     * counted at session end before, which is why a first launch
     * never toasted at launch time.
     */
    fun startTrackedSession(key: String, packageName: String?) {
        // Rift Resume: seal evidence is recorded at launch,
        // synchronously. The session persists asynchronously
        // after startActivity, so ON_PAUSE can fire before the
        // session flow emits — reading leftSessionKey only
        // there could miss the seal on a fast Home press.
        if (packageName != null) {
            resumeUi.leftSessionKey = key
            resumeUi.leaveSnapshot = ResumeLogic.LeaveSnapshot(
                targetKey = key,
                packageName = packageName,
                taskId = -1,
                leftAtUptimeMs = android.os.SystemClock.uptimeMillis(),
                wasSuspended = false,
            )
            ResumeDiagnostics.record(
                "leave-snapshot",
                "source=launch target=$key pkg=$packageName wasSuspended=false",
            )
        }
        scope.launch {
            repository.startPlaySession(key, packageName)
            if (key.startsWith("game:")) {
                val gameId = key.removePrefix("game:")
                val game = repository.scannedGames.first().firstOrNull { it.id == gameId }
                    ?: scannedGames.firstOrNull { it.id == gameId }
                if (game != null) {
                    com.overclocked.launcher.data.CompatReports.onSessionStarted(
                        context,
                        game.id,
                        game.title,
                        game.system.label,
                        run {
                            if (game.launchSpec?.startsWith("droiddeck:") == true) "DroidDeck"
                            else {
                                val offered = listOf(game.system.defaultEmulator) + game.system.alternates
                                emulatorChoices[game.id]?.takeIf { it in offered }
                                    ?: consoleDefaultEmulators[game.system.name]?.takeIf { it in offered }
                                    ?: game.system.defaultEmulator
                            }
                        },
                        packageName,
                        game.fileUri,
                    )
                }
            }
            ResumeDiagnostics.record(
                "session-created",
                "target=$key pkg=$packageName",
            )
            evaluateLaunchMilestones(key)
            // Rift Resume: record which activity class the game
            // runs in, once it has had a moment to come up. The
            // regain handler resolves again, so a slow emulator
            // start still lands. Tier 1 also binds the task
            // identity here, while the game is foreground.
            if (packageName != null) {
                kotlinx.coroutines.delay(2_500)
                repository.activePlaySession()?.let { session ->
                    if (session.targetKey == key) {
                        val resolved = repository.resolveAndPersistSessionClasses(session)
                        if (repository.enhancedAccessEnabled.first() &&
                            EnhancedAccess.ensureHealthy()
                        ) {
                            val read = EnhancedAccess.readSessionTask(resolved)
                            read.task?.let { task ->
                                repository.updateSessionTaskIdentity(
                                    task.taskId, task.topClass,
                                )
                                ResumeDiagnostics.record(
                                    "task-bound",
                                    "source=launch taskId=${task.taskId} top=${task.topClass} " +
                                        ResumeDiagnostics.sessionSummary(resolved),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /** v0.3.4: start any intent and track it as [trackAs] against [packageName]. */
    fun launchTracked(intent: Intent, packageName: String, trackAs: String): Boolean {
        val ok = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
        if (ok) startTrackedSession(trackAs, packageName)
        return ok
    }

    fun startLaunchSpecs(specs: List<EmulatorLaunch.LaunchSpec>, pkg: String, game: GameEntry): Boolean {
        val pm = context.packageManager
        for (spec in specs) {
            val intent = Intent(spec.action).apply {
                if (spec.className != null) setClassName(spec.packageName, spec.className) else setPackage(spec.packageName)
                val data = spec.data?.let { Uri.parse(it) }
                when {
                    data != null && spec.mime != null -> setDataAndType(data, spec.mime)
                    data != null -> setData(data)
                    spec.mime != null -> setType(spec.mime)
                }
                spec.extras.forEach { (k, v) ->
                    when (v) {
                        is Boolean -> putExtra(k, v)
                        is Int -> putExtra(k, v)
                        is Long -> putExtra(k, v)
                        is List<*> -> putExtra(k, v.map { it.toString() }.toTypedArray())
                        else -> putExtra(k, v.toString())
                    }
                }
                spec.grantUri?.let { g ->
                    if (data == null) clipData = android.content.ClipData.newRawUri("rom", Uri.parse(g))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (spec.clearTask) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                if (spec.clearTop) addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val resolved = if (spec.className != null) intent.resolveActivity(pm) != null
            else pm.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.let { intent.setClassName(spec.packageName, it.name); true } == true
            if (resolved && launchTracked(intent, pkg, "game:${game.id}")) return true
        }
        return false
    }

    /**
     * v0.4.0: per-emulator launch templates ([EmulatorLaunch]). Each attempt
     * is resolved before it is started; any failure returns false so the
     * caller just opens the emulator.
     */
    fun launchFromTemplate(pkg: String, emulatorName: String, game: GameEntry): Boolean = runCatching {
        val entry = DefaultEmulators.entryNamed(emulatorName, EmulatorCatalog.entries)
        val hubLaunch = entry?.androidLaunch
        if (hubLaunch != null) {
            val specs = buildHubLaunchSpecs(hubLaunch, pkg, game.fileUri, game.title, game.system)
            if (startLaunchSpecs(specs, pkg, game)) return@runCatching true
        }
        val variants = EmulatorLaunch.variantsFor(emulatorName) ?: return@runCatching false
        val variant = variants.firstOrNull { pkg in it.packages } ?: variants.first()
        // ARMSX3 .ps3 / Vita3K .psvita marker files hold the installed game's title id.
        val marker = when {
            variant.kind == EmulatorLaunch.Kind.BACHATA ->
                RomScanner.playstationTitleId(context, game)
            (variant.kind == EmulatorLaunch.Kind.ARMSX3 && game.fileUri?.endsWith(".ps3", true) == true) ||
                (variant.kind == EmulatorLaunch.Kind.VITA3K && game.fileUri?.endsWith(".psvita", true) == true) ->
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(game.fileUri))?.use { String(it.readBytes().take(64).toByteArray()) }
                }.getOrNull()
            else -> null
        }
        val specs = EmulatorLaunch.build(variant, pkg, game.fileUri, game.system, game.title, marker).map { spec ->
            if (spec.action.endsWith(".LAUNCH_ROM")) spec.copy(action = "$pkg.LAUNCH_ROM") else spec
        }
        startLaunchSpecs(specs, pkg, game)
    }.getOrDefault(false)

    /** Launch an emulator by display name: match an installed app by label/package. */
    /** v0.3.4: installed package for an emulator name: known package ids first, then label / package match. */
    fun emulatorPackage(emulatorName: String): String? {
        val mapped = DefaultEmulators.entryNamed(emulatorName, EmulatorCatalog.entries)?.knownPackages().orEmpty()
        val known = when (emulatorName) {
            "ARMSX2" -> listOf("com.armsx2", "come.nanodata.armsx2", "come.nanodata.armsx2.debug")
            "X360 Mobile" -> listOf("emu.x360mobile.com", "emu.x360.mobile")
            else -> (mapped + EmulatorLaunch.knownPackages(emulatorName)).distinct()
        }
        // v0.4.0: "Xendroid+" also matches "XenDroid Plus" / "XenDroid".
        val names = listOf(emulatorName, emulatorName.replace("+", " Plus"), emulatorName.removeSuffix("+").trim()).distinct()
        return known.firstOrNull { p -> installedApps.any { it.packageName == p } }
            ?: names.firstNotNullOfOrNull { n ->
                installedApps.firstOrNull {
                    it.label.contains(n, ignoreCase = true) ||
                        it.packageName.contains(n.lowercase().replace(" ", ""), ignoreCase = true)
                }?.packageName
            }
    }

    /**
     * v0.4.0: DroidDeck straight into a game: FrontEndActivity with
     * LAUNCH_GAME + app_id (String) [+ game_source], else its
     * droiddeck://game/<id> link. False = caller opens DroidDeck.
     */
    fun launchDroidDeckGame(ddPkg: String, id: String, source: String?, key: String): Boolean = runCatching {
        val pm = context.packageManager
        val classes = listOf("$ddPkg.FrontEndActivity", "com.droiddeck.launcher.FrontEndActivity").distinct()
        for (cls in classes) {
            val i = Intent("com.droiddeck.launcher.LAUNCH_GAME").setClassName(ddPkg, cls)
                .putExtra("app_id", id)
                .apply { if (source != null) putExtra("game_source", source) }
            if (i.resolveActivity(pm) != null && launchTracked(i, ddPkg, key)) return true
        }
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("droiddeck://game/" + Uri.encode(id))).setPackage(ddPkg)
        link.resolveActivity(pm) != null && launchTracked(link, ddPkg, key)
    }.getOrDefault(false)

    fun launchRomDirect(pkg: String, emulatorName: String, game: GameEntry): Boolean =
        launchFromTemplate(pkg, emulatorName, game)

    /** v0.3.4: installed package for a Steam / PC front-end name. */
    fun frontEndPackage(name: String): String? {
        val known = when (name) {
            "GameNative" -> listOf(com.overclocked.launcher.data.PcFrontEnds.GAMENATIVE)
            "GameHub" -> com.overclocked.launcher.data.PcFrontEnds.GAMEHUB
            "DroidDeck" -> DROIDDECK_PACKAGES
            "Winlator" -> listOf(com.overclocked.launcher.data.PcFrontEnds.WINLATOR)
            else -> emptyList()
        }
        return known.firstOrNull { p -> installedApps.any { it.packageName == p } }
            ?: installedApps.firstOrNull {
                it.label.contains(name, ignoreCase = true) ||
                    it.packageName.contains(name.lowercase().replace(" ", ""), ignoreCase = true)
            }?.packageName
    }

    /** The pre-Resume launchPackage body: a plain cold launch. */
    fun launchPackageCold(packageName: String, trackAs: String? = "app:$packageName") {
        if (!repository.launchApp(packageName)) {
            Toast.makeText(context, "Could not launch $packageName", Toast.LENGTH_SHORT).show()
            return
        }
        // Playtime: the session starts when the app opens; it ends when
        // the launcher comes back to the foreground. v0.3.3: plain apps
        // are not tracked, only games (ROM entries, game-classified apps).
        val isPlainApp = trackAs?.startsWith("app:") == true &&
            installedApps.firstOrNull { it.packageName == trackAs.removePrefix("app:") }
                ?.isGame(appGameOverrides) != true
        if (!isPlainApp) trackAs?.let { key -> startTrackedSession(key, packageName) }
    }

    fun launchEmulator(emulatorName: String, trackAs: String? = null) {
        val match = emulatorPackage(emulatorName)?.let { p -> installedApps.firstOrNull { it.packageName == p } }
        if (match != null) {
            // Cold on purpose: internal routing already passed
            // the resume check (launchGame / tryResumeGame).
            launchPackageCold(match.packageName, trackAs ?: "app:${match.packageName}")
        } else {
            Toast.makeText(
                context,
                "$emulatorName is not installed. Open it from the drawer once installed.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * The emulator a game launches with (v0.1.4, one-tap launch): the
     * per-game remembered override, else the console's default, else
     * the console's built-in default. A console never has "no default"
     * — the built-in is always there, so tapping a game never asks.
     */
    fun emulatorForGame(game: GameEntry): String {
        if (game.launchSpec?.startsWith("droiddeck:") == true) return "DroidDeck"
        val installed = installedApps.map { it.packageName }.toSet()
        val choices = DefaultEmulators.installedChoices(game.system, EmulatorCatalog.entries, installed)
        return DefaultEmulators.resolveForGame(
            game = game,
            savedGame = emulatorChoices[game.id],
            consoleDefaults = consoleDefaultEmulators,
            installedSwitch = choices,
            installedSwitch2 = if (game.system == GameSystem.SWITCH) {
                DefaultEmulators.installedSwitch2Choices(EmulatorCatalog.entries, installed)
            } else emptyList(),
            metadata = gameMetadata[game.id],
        )
    }


    /**
     * v0.3.4: launch a Steam / PC folder game: its pinned front-end shortcut,
     * else (manual entry with a Steam app id) the folder's default front-end
     * straight into that game, else the front-end itself.
     */
    fun launchPcGame(game: GameEntry) {
        val key = "game:${game.id}"
        val spec = game.launchSpec
        if (spec != null && spec.startsWith("shortcut:")) {
            val (pkg, id) = spec.removePrefix("shortcut:").split("/", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            if (repository.startShortcut(pkg, id)) { startTrackedSession(key, pkg); return }
        }
        val frontEnd = emulatorChoices[game.id] ?: consoleDefaultEmulators[GameSystem.PC.name] ?: GameSystem.PC.defaultEmulator
        // v0.4.0: DroidDeck games (Steam or another store) go through DroidDeck.
        val ddSpec = spec?.takeIf { it.startsWith("droiddeck:") }?.removePrefix("droiddeck:")
        if (ddSpec != null || frontEnd == "DroidDeck") {
            val ddPkg = frontEndPackage("DroidDeck")
            val (source, id) = when {
                ddSpec != null -> ddSpec.substringBefore(':') to ddSpec.substringAfter(':', "")
                spec?.startsWith("steam:") == true -> "STEAM" to spec.removePrefix("steam:")
                else -> null to ""
            }
            if (ddPkg == null) {
                Toast.makeText(context, "DroidDeck is not installed", Toast.LENGTH_LONG).show()
                return
            }
            if (id.isNotEmpty() && launchDroidDeckGame(ddPkg, id, source, key)) return
            launchPackageCold(ddPkg, trackAs = key)
            return
        }
        val pkg = frontEndPackage(frontEnd)
        if (pkg == null) {
            Toast.makeText(context, "$frontEnd is not installed. Pick another front-end for Steam / PC.", Toast.LENGTH_LONG).show()
            return
        }
        val appId = spec?.takeIf { it.startsWith("steam:") }?.removePrefix("steam:")
        if (appId != null) {
            val direct = when (frontEnd) {
                "GameNative" -> Intent("app.gamenative.LAUNCH_GAME").setPackage(pkg)
                    .putExtra("app_id", appId.toIntOrNull() ?: -1).putExtra("game_source", "STEAM")
                "GameHub" -> Intent("$pkg.LAUNCH_GAME").setClassName(pkg, "com.xiaoji.egggame.DeepLinkActivity")
                    .putExtra("app_nav_target", "game_detail")
                    .putExtra("app_nav_steam_app_id", appId).putExtra("steamAppId", appId)
                    .putExtra("app_nav_auto_start_game", true).putExtra("autoStartGame", true)
                else -> null
            }
            if (direct != null && direct.resolveActivity(context.packageManager) != null &&
                launchTracked(direct, pkg, key)
            ) return
        }
        launchPackageCold(pkg, trackAs = key)
    }

    /** Presence + per-game performance profile, shared by cold launch and resume. */
    fun applyLaunchProfile(game: GameEntry) {
        // v0.4.5/B54: Rich Presence — publish the game the moment it
        // launches (the UsageStats watcher reconciles it afterwards,
        // and onResume clears it on return).
        com.overclocked.launcher.data.DiscordSocial.setOwnActivity(
            game.title, game.system.label,
        )
        // v0.4.5 (wave 1): the game's performance profile — its own
        // drive mode (else the console's) and its own fan mode.
        // Both are put back when the launcher returns.
        val driveMode = gameDriveModes[game.id] ?: consoleDriveModes[game.system.name]
        val fanMode = gameFanModes[game.id]
        com.overclocked.launcher.data.DiscordInvites.onGameLaunched(game, game.system.label)
        scope.launch { com.overclocked.launcher.data.GameSessionProfiles.applyOnLaunch(context, game.id) }
        com.overclocked.launcher.services.DiscordBottomScreenService.start(context)
        if (driveMode != null || fanMode != null) {
            val before = ctMode
            scope.launch {
                val beforeFan = withContext(Dispatchers.IO) {
                    com.overclocked.launcher.controlcenter.OdinControl.readInt(
                        context,
                        com.overclocked.launcher.controlcenter.OdinControl.Key.FAN_MODE
                    )
                }
                driveRestore.arm(
                    before ?: ClusterTune.currentDriveMode(context), driveMode,
                    beforeFan, fanMode?.value
                )
                if (driveMode != null) ClusterTune.applyDriveMode(context, driveMode)
                if (fanMode != null) {
                    withContext(Dispatchers.IO) {
                        com.overclocked.launcher.controlcenter.OdinControl.write(
                            context,
                            com.overclocked.launcher.controlcenter.OdinControl.Key.FAN_MODE,
                            fanMode.value.toString()
                        )
                        com.overclocked.launcher.controlcenter.OdinControl.notifyFanUi(context)
                    }
                }
            }
        }
    }

    /** The cold-launch routing: PC front-end, Android app, ROM, or emulator. */
    fun launchGameCold(game: GameEntry) {
        // v0.3.4: Steam / PC folder games launch through their front-end.
        if (game.system == GameSystem.PC) { launchPcGame(game); return }
        if (game.system == GameSystem.MAC) { openMachlator(); return }
        // v0.3.4: Android game apps surfaced by Jump back in.
        if (game.id.startsWith("app:")) { launchPackageCold(game.id.removePrefix("app:")); return }
        // Playtime is tracked against the GAME, not the emulator.
        val emulator = emulatorForGame(game)
        val pkg = emulatorPackage(emulator)
        if (pkg != null && launchRomDirect(pkg, emulator, game)) return
        if (pkg != null && opensEmulatorOnly(emulator)) {
            Toast.makeText(
                context,
                "Opens $emulator only. The game does not start.",
                Toast.LENGTH_LONG,
            ).show()
            launchPackageCold(pkg, trackAs = "game:${game.id}")
            return
        }
        Toast.makeText(
            context,
            "Could not start this game in $emulator.",
            Toast.LENGTH_LONG,
        ).show()
    }

    /**
     * The full cold launch after a failed resume. The old
     * session ends and a fresh one starts (startPlaySession
     * replaces it), exactly like a normal launch. Fired from
     * the background when verification caught a cold start —
     * Rift's overlay service normally keeps it exempt from
     * background-activity-launch limits; if the start is
     * blocked, the session is folded so the next tap launches
     * cleanly instead of resuming into the frontend.
     */
    fun coldFallback(pkg: String, game: GameEntry?, targetKey: String) {
        ResumeDiagnostics.record("cold-fallback", "target=$targetKey pkg=$pkg")
        val firedAt = System.currentTimeMillis()
        // The dive path already applied the profile + presence,
        // so the fallback goes straight to cold routing.
        if (game != null) launchGameCold(game)
        else launchPackageCold(pkg, trackAs = targetKey)
        // A background-fired fallback can be dropped by
        // background-activity-launch limits. If the game
        // activity never came up, fold the session so the next
        // tap cold-launches from the foreground instead of
        // resuming into the emulator frontend.
        scope.launch {
            kotlinx.coroutines.delay(3_000)
            if (!repository.hasUsageAccess()) return@launch
            val session = repository.activePlaySession() ?: return@launch
            if (session.targetKey != targetKey) return@launch
            val events = repository.usageClassEvents(firedAt - 500, System.currentTimeMillis())
            val verdict = ResumeLogic.coldVerdict(
                events, pkg, session.gameActivityClass, session.frontendClass, firedAt,
            )
            if (verdict == ColdVerdict.INCONCLUSIVE) {
                android.util.Log.w("RiftResume", "cold fallback did not take; folding session")
                repository.endPlaySession()
            }
        }
    }

    /**
     * Verify one fired resume step: did the game activity come
     * forward, did the frontend cold-start, or is it still
     * unclear? Polls UsageStats for ~2.8 s. Without Usage
     * access the verdict is inconclusive by construction.
     */
    suspend fun verifyResumeStep(pkg: String, attemptMs: Long): ColdVerdict {
        val session = repository.activePlaySession() ?: return ColdVerdict.INCONCLUSIVE
        if (!repository.hasUsageAccess()) {
            ResumeDiagnostics.record("verify", "pkg=$pkg result=INCONCLUSIVE reason=no-usage-access")
            return ColdVerdict.INCONCLUSIVE
        }
        repeat(8) {
            kotlinx.coroutines.delay(350)
            val events = repository.usageClassEvents(attemptMs - 500, System.currentTimeMillis())
            val verdict = ResumeLogic.coldVerdict(
                events, pkg, session.gameActivityClass, session.frontendClass, attemptMs,
            )
            if (verdict != ColdVerdict.INCONCLUSIVE) {
                ResumeDiagnostics.record(
                    "verify",
                    "pkg=$pkg result=$verdict gameClass=${session.gameActivityClass} " +
                        "frontend=${session.frontendClass}",
                )
                return verdict
            }
        }
        ResumeDiagnostics.record("verify", "pkg=$pkg result=INCONCLUSIVE reason=no-resume-event")
        return ColdVerdict.INCONCLUSIVE
    }

    fun cancelDiveAfterFire() {
        com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
        resumeUi.diveActive = false
        resumeUi.diveFired = false
        resumeUi.diveHolding = false
        resumeUi.diveTargetKey = null
        resumeUi.diveBounds = null
        scope.launch {
            resumeUi.diveProgress.snapTo(0f)
            resumeUi.diveFade.snapTo(1f)
        }
    }

    /**
     * Fire the resume. Tier 1 (consent on, helper healthy):
     * bring the session's task forward with setFocusedTask —
     * the Recents operation Chris confirmed lands emulators
     * back in gameplay — verified against the task snapshot.
     * Tier 2: the intent plan, one step at a time, each
     * verified before the next fires: the launcher-intent
     * bring-forward (NEW_TASK only) first, then the explicit
     * game-activity step if the bring-forward surfaced the
     * frontend. A bring-forward that verifies as a frontend
     * cold start learns the opt-out (game step first next
     * time) and the game step fires immediately. Only a
     * final COLD_FRONTEND falls back to a cold launch; an
     * inconclusive final step does nothing further.
     */
    fun fireResumeIntent(pkg: String, game: GameEntry?, targetKey: String, attemptMs: Long) {
        resumeUi.diveFired = true
        val session = resumeUi.session
        ResumeDiagnostics.record(
            "resume-fire",
            "target=$targetKey pkg=$pkg attemptMs=$attemptMs " +
                ResumeDiagnostics.sessionSummary(session),
        )
        scope.launch {
            // Tier 1: setFocusedTask, the Recents operation.
            // Fix #3: FOCUSED is no longer taken on faith —
            // the focused task is verified, and anything
            // short of the game (or the task) forward falls
            // through instead of silently leaving a restart
            // or a frontend behind.
            if (session != null && repository.enhancedAccessEnabled.first()) {
                val healthy = EnhancedAccess.ensureHealthy()
                ResumeDiagnostics.record(
                    "tier1-attempt",
                    "healthy=$healthy state=${EnhancedAccess.state.value} " +
                        "route=${EnhancedAccess.currentRoute()}",
                )
                if (healthy) {
                    when (val result = EnhancedAccess.focusSessionTask(session)) {
                        EnhancedAccess.FocusResult.FOCUSED -> {
                            kotlinx.coroutines.delay(250)
                            when (EnhancedAccess.verifyFocusedDetailed(session)) {
                                EnhancedAccess.FocusVerify.GAME_ON_TOP,
                                EnhancedAccess.FocusVerify.TASK_FORWARD_OTHER_TOP -> {
                                    ResumeDiagnostics.record(
                                        "resumed",
                                        "path=tier1-focus target=$targetKey pkg=$pkg",
                                    )
                                    return@launch
                                }
                                EnhancedAccess.FocusVerify.FRONTEND_ON_TOP,
                                EnhancedAccess.FocusVerify.NOT_FOCUSED,
                                EnhancedAccess.FocusVerify.UNAVAILABLE -> {
                                    ResumeDiagnostics.record(
                                        "tier1-fallthrough",
                                        "reason=verify target=$targetKey pkg=$pkg",
                                    )
                                }
                            }
                        }
                        EnhancedAccess.FocusResult.TASK_GONE -> {
                            // One absence is not proof: confirm
                            // through the two-read resolution.
                            // Fold + cold-launch only on a
                            // confirmed death; a conflict means
                            // the task may still be forwardable
                            // by the paths below.
                            val decision = resolveSessionLiveness(session, "focus-task-gone")
                            if (decision.fold) {
                                foldSessionAfterSeal(session, "focus-task-gone")
                                coldFallback(pkg, game, targetKey)
                                return@launch
                            }
                            ResumeDiagnostics.record(
                                "tier1-fallthrough",
                                "reason=task-gone-unconfirmed target=$targetKey pkg=$pkg",
                            )
                        }
                        EnhancedAccess.FocusResult.MISMATCH,
                        EnhancedAccess.FocusResult.UNAVAILABLE -> {
                            ResumeDiagnostics.record(
                                "tier1-fallthrough",
                                "reason=$result target=$targetKey pkg=$pkg",
                            )
                        }
                    }
                }
            }
            // Recents-style moveTaskToFront (no intent
            // delivery) when a taskId is bound. Verified
            // before the intent plan fires.
            val current = repository.activePlaySession() ?: session
            if (current != null && current.taskId >= 0 &&
                repository.moveTaskToFront(current.taskId)
            ) {
                when (verifyResumeStep(pkg, attemptMs)) {
                    ColdVerdict.RESUMED_GAME -> {
                        ResumeDiagnostics.record(
                            "resumed",
                            "path=move-task target=$targetKey pkg=$pkg taskId=${current.taskId}",
                        )
                        return@launch
                    }
                    ColdVerdict.COLD_FRONTEND,
                    ColdVerdict.INCONCLUSIVE -> {
                        ResumeDiagnostics.record(
                            "move-task-fallthrough",
                            "target=$targetKey pkg=$pkg taskId=${current.taskId}",
                        )
                    }
                }
            }
            val preState = resumeUi.runningState
            val optedOut = session != null &&
                ResumeLogic.optOutKey(pkg, session.gameActivityClass) in resumeOptOuts
            val candidates = repository.resumeIntents(
                pkg, session?.gameActivityClass, session?.frontendClass, optedOut,
            )
            var firedAny = false
            for ((index, intent) in candidates.withIndex()) {
                val ok = runCatching {
                    startActivityNoTransition(intent)
                    true
                }.getOrDefault(false)
                ResumeDiagnostics.record(
                    "tier2-step",
                    "pkg=$pkg step=$index target=${intent.component?.className} " +
                        "flags=${intent.flags} fired=$ok",
                )
                if (!ok) continue
                firedAny = true
                when (verifyResumeStep(pkg, attemptMs)) {
                    ColdVerdict.RESUMED_GAME -> {
                        ResumeDiagnostics.record(
                            "resumed",
                            "path=tier2-step-$index target=$targetKey pkg=$pkg",
                        )
                        return@launch
                    }
                    ColdVerdict.COLD_FRONTEND -> {
                        ResumeDiagnostics.record(
                            "tier2-cold",
                            "pkg=$pkg step=$index preState=$preState",
                        )
                        if (preState == RunningState.ALIVE) {
                            repository.addResumeOptOut(
                                ResumeLogic.optOutKey(pkg, session?.gameActivityClass),
                            )
                        }
                        if (index < candidates.lastIndex) continue
                        coldFallback(pkg, game, targetKey)
                        return@launch
                    }
                    ColdVerdict.INCONCLUSIVE -> {
                        if (index < candidates.lastIndex) continue
                        ResumeDiagnostics.record(
                            "resumed",
                            "path=tier2-inconclusive target=$targetKey pkg=$pkg (left as resumed)",
                        )
                        return@launch
                    }
                }
            }
            if (!firedAny) {
                ResumeDiagnostics.record(
                    "resume-failed",
                    "target=$targetKey pkg=$pkg reason=no-intent-fired",
                )
                cancelDiveAfterFire()
                coldFallback(pkg, game, targetKey)
            }
        }
    }

    /**
     * Through the Tear: profile + presence go on now (same as a
     * cold launch), the dive plays into the tapped artwork, and
     * the bare resume intent fires as the opening sweeps past
     * the borders. Reduced motion skips the animation and fires
     * immediately. The session is marked resumed, never
     * restarted, so playtime stays one continuous session.
     */
    suspend fun captureDiveFrame(state: com.overclocked.launcher.ui.components.ResumeUiState) {
        val activityWindow = (context as android.app.Activity).window
        val decor = activityWindow.decorView
        if (decor.width <= 0 || decor.height <= 0) return
        val bitmap = android.graphics.Bitmap.createBitmap(decor.width, decor.height, android.graphics.Bitmap.Config.ARGB_8888)
        val ok = kotlinx.coroutines.withTimeoutOrNull(ResumeMath.DIVE_CAPTURE_TIMEOUT_MS.toLong()) {
            kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { cont ->
                android.view.PixelCopy.request(activityWindow, bitmap, { result ->
                    if (cont.isActive) cont.resume(result == android.view.PixelCopy.SUCCESS)
                }, android.os.Handler(android.os.Looper.getMainLooper()))
            }
        } == true
        if (!ok) {
            bitmap.recycle()
            return
        }
        val home = bitmap.asImageBitmap()
        state.diveHome = home
        val bounds = state.diveRootBounds ?: state.diveBounds
        if (bounds != null) {
            val left = bounds.left.toInt().coerceIn(0, bitmap.width - 1)
            val top = bounds.top.toInt().coerceIn(0, bitmap.height - 1)
            val width = bounds.width.toInt().coerceIn(1, bitmap.width - left)
            val height = bounds.height.toInt().coerceIn(1, bitmap.height - top)
            state.diveArt = android.graphics.Bitmap.createBitmap(bitmap, left, top, width, height).asImageBitmap()
        }
    }

    fun startResumeDive(targetKey: String, pkg: String, game: GameEntry?) {
        if (resumeUi.diveActive || resumeUi.diveCapturing) return
        val session = resumeUi.session ?: return
        ResumeDiagnostics.record(
            "dive-start",
            "target=$targetKey pkg=$pkg state=${resumeUi.runningState} " +
                ResumeDiagnostics.sessionSummary(session),
        )
        if (game != null) applyLaunchProfile(game)
        resumeUi.diveTargetKey = targetKey
        // Hero bounds are root px. The dive overlay draws in its
        // own origin, which can differ from the camera layer.
        val heroRoot = resumeUi.tileBounds[targetKey]
            ?: resumeUi.tileBounds[session.targetKey]
            ?: resumeUi.tileBounds["app:$pkg"]
        resumeUi.diveRootBounds = heroRoot
        resumeUi.diveBounds = resumeUi.overlayBounds(heroRoot)
        resumeUi.diveFired = false
        resumeUi.diveSeed = targetKey
        resumeUi.diveCapturing = true
        // Leaving Rift into the tracked game: the seal on the
        // next return arms from this even if the session flow
        // has not re-emitted by ON_PAUSE.
        captureLeaveSnapshot(session, "dive", enteringGame = true)
        val attemptMs = System.currentTimeMillis()
        scope.launch {
            repository.markSessionResumed(attemptMs)
            val canOverlay = android.provider.Settings.canDrawOverlays(context)
            resumeUi.diveReduced = resumeMotionReduced
            resumeUi.diveHasOverlay = canOverlay
            resumeUi.diveSeed = targetKey
            resumeUi.diveFocus0 = 1f
            resumeUi.diveElapsedMs = 0f
            val bounds = resumeUi.diveBounds
            val unitGuess = (resumeUi.rootSize.width.takeIf { it > 0 } ?: 1920) / 1920f
            resumeUi.diveUnit = unitGuess
            if (bounds != null) {
                resumeUi.diveVariant = when {
                    bounds.width > bounds.height * 2.2f -> com.overclocked.launcher.ui.components.IndicatorVariant.BANNER
                    minOf(bounds.width, bounds.height) < 140f * unitGuess -> com.overclocked.launcher.ui.components.IndicatorVariant.ICON
                    else -> com.overclocked.launcher.ui.components.IndicatorVariant.FULL
                }
                resumeUi.diveRadiusPx = 12f * unitGuess
            }
            // Hide the source cracks, then freeze Home before the dive clock starts.
            kotlinx.coroutines.delay(32)
            captureDiveFrame(resumeUi)
            if (!resumeUi.diveCapturing) {
                resumeUi.diveHome = null
                resumeUi.diveArt = null
                return@launch
            }
            resumeUi.diveCapturing = false
            resumeUi.diveActive = true
            resumeUi.diveProgress.snapTo(0f)
            resumeUi.diveFade.snapTo(1f)
            resumeUi.diveHolding = false
            resumeUi.diveOverlayLive = false
            val veilOverlay = if (canOverlay) {
                com.overclocked.launcher.ui.components.DiveVeilOverlay.show(context, accentArgb, transparent = true)
            } else false
            val startedAt = android.os.SystemClock.uptimeMillis()
            val duration = if (resumeMotionReduced) ResumeMath.REDUCED_MS else ResumeMath.DIVE_MS
            launch {
                while (resumeUi.diveActive) {
                    val elapsed = (android.os.SystemClock.uptimeMillis() - startedAt).toFloat()
                    val shown = if (resumeUi.diveHolding && !resumeMotionReduced) {
                        elapsed.coerceAtMost(ResumeMath.DIVE_FLOOD_HOLD_MS.toFloat())
                    } else elapsed
                    resumeUi.diveElapsedMs = shown
                    resumeUi.diveProgress.snapTo((shown / duration).coerceIn(0f, 1f))
                    kotlinx.coroutines.delay(8)
                }
            }
            // Fire at the flare so the game loads while the animation plays.
            if (!resumeUi.diveFired) {
                fireResumeIntent(pkg, game, targetKey, attemptMs)
            }
            if (!resumeMotionReduced && veilOverlay) {
                kotlinx.coroutines.delay(ResumeMath.DIVE_ATTACH_MS.toLong())
                if (resumeUi.diveActive) {
                    com.overclocked.launcher.ui.components.DiveVeilOverlay.presentLaunch(resumeUi, accentArgb)
                    com.overclocked.launcher.ui.components.DiveVeilOverlay.awaitPresented()
                    resumeUi.diveOverlayLive = true
                }
            }
            if (!resumeUi.diveActive) {
                com.overclocked.launcher.ui.components.DiveVeilOverlay.hide()
                return@launch
            }
            resumeUi.diveHolding = true
            resumeUi.diveHoldStartMs = android.os.SystemClock.uptimeMillis()
            ResumeDiagnostics.record(
                "dive-hold-start",
                "target=$targetKey pkg=$pkg veil=${if (veilOverlay) "overlay" else "window"}",
            )
            val revealAt = if (resumeMotionReduced) ResumeMath.REDUCED_MS.toLong() else ResumeMath.DIVE_FLOOD_HOLD_MS.toLong()
            val waitReveal = (revealAt - (android.os.SystemClock.uptimeMillis() - startedAt)).coerceAtLeast(0L)
            if (waitReveal > 0L) kotlinx.coroutines.delay(waitReveal)
            // Hold the flood frame until the game is actually in front.
            // A quick foreground does not add delay past Sally's minimum.
            resumeUi.diveElapsedMs = revealAt.toFloat()
            var foregroundAtMs = -1L
            while (resumeUi.diveActive) {
                val now = android.os.SystemClock.uptimeMillis()
                val elapsed = now - resumeUi.diveHoldStartMs
                val gameFront = !RiftForeground.isForeground.value || !(context as android.app.Activity).hasWindowFocus()
                if (gameFront && foregroundAtMs < 0L) {
                    foregroundAtMs = now
                }
                if (foregroundAtMs >= 0L) break
                if (elapsed >= ResumeMath.DIVE_HOLD_TIMEOUT_MS) break
                kotlinx.coroutines.delay(16)
            }
            val releasedByFrame = foregroundAtMs >= 0L
            val releasedAtMs = android.os.SystemClock.uptimeMillis()
            ResumeDiagnostics.record(
                "dive-hold-released",
                "why=${if (releasedByFrame) "frame" else "timeout"} " +
                    "elapsedMs=${releasedAtMs - resumeUi.diveHoldStartMs} " +
                    "foregroundAfterMs=${if (releasedByFrame) foregroundAtMs - resumeUi.diveHoldStartMs else -1} " +
                    "settleMs=${if (releasedByFrame) releasedAtMs - foregroundAtMs else 0} " +
                    "veil=${if (veilOverlay) "overlay" else "window"} target=$targetKey",
            )
            if (!releasedByFrame && resumeUi.diveActive && RiftForeground.isForeground.value && (context as android.app.Activity).hasWindowFocus()) {
                ResumeDiagnostics.record(
                    "dive-failed",
                    "target=$targetKey pkg=$pkg reason=rift-still-foreground",
                )
                fadeDiveOverlayBack(veilOverlay)
                coldFallback(pkg, game, targetKey)
                return@launch
            }
            // Finish Sally's handoff from the held flood frame.
            resumeUi.diveHolding = false
            val handoffStart = android.os.SystemClock.uptimeMillis()
            val handoffMs = if (resumeMotionReduced) 0L else (ResumeMath.DIVE_MS - ResumeMath.DIVE_FLOOD_HOLD_MS).toLong()
            while (resumeUi.diveActive && android.os.SystemClock.uptimeMillis() - handoffStart < handoffMs) {
                val t = (android.os.SystemClock.uptimeMillis() - handoffStart).toFloat()
                resumeUi.diveElapsedMs = ResumeMath.DIVE_FLOOD_HOLD_MS + t
                kotlinx.coroutines.delay(8)
            }
            if (veilOverlay) {
                val fadeMs = if (resumeMotionReduced) ResumeMath.REDUCED_MS.toLong() else 230L
                com.overclocked.launcher.ui.components.DiveVeilOverlay.fadeOutAndRemove(fadeMs)
            } else if (resumeUi.diveActive) {
                kotlinx.coroutines.withTimeoutOrNull(280) {
                    resumeUi.diveFade.animateTo(0f, tween(if (resumeMotionReduced) ResumeMath.REDUCED_MS else 180))
                }
            }
            resumeUi.diveOverlayLive = false
            resumeUi.diveElapsedMs = 0f
            resumeUi.diveHome = null
            resumeUi.diveArt = null
            resumeUi.diveHolding = false
            if (resumeUi.diveActive) {
                // The game holds the foreground; clear the
                // dive now (the regain handler's reset stays
                // as a no-op safety net) so no stale overlay
                // can flash on the next return.
                resumeUi.diveActive = false
                resumeUi.diveFired = false
                resumeUi.diveTargetKey = null
                resumeUi.diveBounds = null
                resumeUi.diveProgress.snapTo(0f)
                resumeUi.diveFade.snapTo(1f)
            }
        }
    }

    /** True when [game] should resume the tracked session. Starts the dive. */
    fun tryResumeGame(game: GameEntry): Boolean {
        val session = resumeUi.session ?: return false
        val pkg = session.packageName ?: return false
        if (resumeUi.diveActive) return false
        val rawKey = if (game.id.startsWith("app:")) game.id else "game:${game.id}"
        val tappedPkg = when {
            game.id.startsWith("app:") -> game.id.removePrefix("app:")
            game.system == GameSystem.PC -> null
            else -> emulatorPackage(emulatorForGame(game))
        }
        val tappedKey = ResumeLogic.resumeTapKey(session, rawKey, tappedPkg) ?: rawKey
        // Fix #3: the tap gate takes any positive evidence
        // (Tier 1 task bound, last-known ALIVE, or a Tier 2
        // ALIVE) instead of #113's fresh Tier 2 read alone,
        // which cold-launched — restarted — games whose
        // tasks Recents could still restore.
        val tier2 = repository.runningStateFor(session)
        val tier1Present = enhancedEnabled && session.taskId >= 0
        // Fix #4: leave evidence counts — Rift was left from
        // inside this game, so with no confirmed death the
        // tap attempts resume even when both tiers read
        // blind (the Dec 15 diagnostics state).
        val leaveEvidence = resumeUi.lastAliveTargetKey == session.targetKey
        val cracksPainted = resumeUi.cracksPainted(tappedKey, tappedPkg) ||
            resumeUi.cracksPainted(session.targetKey, pkg)
        val attempt = ResumeLogic.shouldAttemptResume(
            session, tappedKey, tier1Present, resumeUi.runningState, tier2,
            hasLeaveEvidence = leaveEvidence,
            cracksPainted = cracksPainted,
        )
        ResumeDiagnostics.record(
            "tap",
            "target=$tappedKey tappedPkg=$tappedPkg attempt=$attempt tier1Present=$tier1Present " +
                "lastKnown=${resumeUi.runningState} tier2=$tier2 leaveEvidence=$leaveEvidence " +
                ResumeDiagnostics.sessionSummary(session),
        )
        if (!attempt) return false
        if (tier2 == RunningState.ALIVE) {
            resumeUi.runningState = RunningState.ALIVE
            resumeUi.lastAliveTargetKey = session.targetKey
        }
        startResumeDive(tappedKey, pkg, game)
        return true
    }

    fun launchPackage(packageName: String, trackAs: String? = "app:$packageName") {
        if (resumeUi.diveActive) return
        // Rift Resume: tapping the still-running session's own
        // app (All Apps, pinned app, app-game) resumes it. The
        // match is by identity: an app tap only resumes when
        // the session IS that app — tapping an emulator's icon
        // while one of its games is suspended cold-launches the
        // emulator normally, and tapping a different game never
        // takes the resume path (Dec 14 hijack regression).
        val session = resumeUi.session
        if (session != null && session.packageName == packageName && !resumeUi.diveActive) {
            val tier2 = repository.runningStateFor(session)
            val tier1Present = enhancedEnabled && session.taskId >= 0
            val leaveEvidence = resumeUi.lastAliveTargetKey == session.targetKey
            val appKey = ResumeLogic.resumeTapKey(session, "app:$packageName", packageName) ?: "app:$packageName"
            val attempt = ResumeLogic.shouldAttemptResume(
                session, appKey, tier1Present, resumeUi.runningState, tier2,
                hasLeaveEvidence = leaveEvidence,
                cracksPainted = resumeUi.cracksPainted(appKey, packageName),
            )
            ResumeDiagnostics.record(
                "tap",
                "target=app:$packageName attempt=$attempt tier1Present=$tier1Present " +
                    "lastKnown=${resumeUi.runningState} tier2=$tier2 leaveEvidence=$leaveEvidence " +
                    ResumeDiagnostics.sessionSummary(session),
            )
            if (attempt) {
                if (tier2 == RunningState.ALIVE) {
                    resumeUi.runningState = RunningState.ALIVE
                    resumeUi.lastAliveTargetKey = session.targetKey
                }
                val game = scannedGames.firstOrNull { "game:${it.id}" == session.targetKey }
                startResumeDive(session.targetKey, packageName, game)
                return
            }
        }
        launchPackageCold(packageName, trackAs)
    }

    /**
     * Launch a game immediately (v0.1.4, one-tap launch): apply its
     * drive mode first (best effort) — per-game mode, else the
     * console's mode, else the global mode stays — then its resolved
     * emulator. No picker sheet, no extra Launch tap.
     */
    fun launchGame(game: GameEntry) {
        // Rift Resume: taps during a dive are ignored (the dive
        // owns the next ~700 ms; Back/Home cancel it instead).
        if (resumeUi.diveActive) return
        com.overclocked.launcher.data.UiSounds.playLaunch()
        // Rift Resume: a still-running session for THIS game
        // resumes through the tear instead of cold-launching.
        // A different game on the same emulator never matches
        // (identity match only) and cold-launches untouched.
        if (tryResumeGame(game)) return
        applyLaunchProfile(game)
        launchGameCold(game)
    }
    androidx.compose.runtime.SideEffect {
        com.overclocked.launcher.data.DiscordInvites.launchGame = { id ->
            val game = scannedGames.firstOrNull { it.id == id || it.id.startsWith(id) }
            if (game != null) launchGame(game) else {
                android.widget.Toast.makeText(context, "That invited game is not in this library.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }


    // -----------------------------------------------------------------
    // Rift Resume (0.6.0 track): true resume through the tear.
    // Jump Back In (and any tap on the running game) brings the
    // existing task forward with a bare resume intent instead of
    // relaunching cold; a UsageStats cold-start check falls back
    // to the full launch when the frontend came up instead.
    // -----------------------------------------------------------------


    // Lock-screen game handoff (v0.1.13): the user tapped a game on
    // the lock screen and has now unlocked. Resolve it against the
    // loaded library and launch it with the normal path. If the
    // library has not loaded yet, wait for it — this effect re-runs
    // when the library changes.
    LaunchedEffect(pendingLockId, scannedGames) {
        val id = pendingLockId ?: return@LaunchedEffect
        if (scannedGames.isEmpty() && !id.startsWith("app:")) return@LaunchedEffect
        pendingLockGameId.value = null
        // v0.4.0: the lock screen Jump back in can also be an Android game app.
        if (id.startsWith("app:")) { launchPackage(id.removePrefix("app:")); return@LaunchedEffect }
        val game = scannedGames.firstOrNull { it.id == id }
        if (game != null) launchGame(game)
    }

    /** Android system app-info page for a package (long-press → App info). */
    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * System uninstall flow for a package (long-press → Uninstall).
     * Needs REQUEST_DELETE_PACKAGES in the manifest: since Android 9
     * the system silently drops the confirmation dialog without it
     * (no exception — the tap just appears to do nothing).
     */
    fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(context, "Couldn't open the uninstaller", Toast.LENGTH_SHORT).show()
            }
    }

    /** Opens a game's ROM file with whatever app handles it (long-press → Open file). */
    fun openGameFile(game: GameEntry) {
        val uriString = game.fileUri ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(uriString), "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(intent) }
        } else {
            Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
        }
    }

    /** App-info page for the emulator a game launches with (long-press → Emulator info). */
    fun openEmulatorInfo(game: GameEntry) {
        val emulator = emulatorForGame(game)
        val match = installedApps.firstOrNull {
            it.label.contains(emulator, ignoreCase = true) ||
                it.packageName.contains(emulator.lowercase().replace(" ", ""), ignoreCase = true)
        }
        if (match != null) {
            openAppInfo(match.packageName)
        } else {
            Toast.makeText(context, "$emulator is not installed", Toast.LENGTH_SHORT).show()
        }
    }

    /** Opens a system Settings page (battery / storage / battery saver), with a toast if the device has no such page. */
    fun openSystemSettings(action: String, fallbackLabel: String) {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(intent) }
        } else {
            Toast.makeText(context, "Couldn't open $fallbackLabel", Toast.LENGTH_SHORT).show()
        }
    }

    // Home-widget adds (from the add-widgets picker).
    fun addClockWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "clock",
                    type = HomeWidgetType.CLOCK,
                    label = "Clock",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    fun addGameWidget(game: GameEntry, size: TileSize = tileSizeForCells(2, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "game-${game.id}",
                    type = HomeWidgetType.GAME,
                    label = game.title,
                    target = game.id,
                    position = 0, page = currentHomePage,
                    // v0.1.5, item 18: pinned games land as a small SQUARE
                    // tile by default, resizable bigger afterwards. The
                    // add-widget picker passes its S / M / L choice here.
                    size = size
                ),
                placement
            )
        }
    }
    fun addAppWidget(app: InstalledApp, size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "app-${app.packageName}",
                    type = HomeWidgetType.APP,
                    label = app.label,
                    target = app.packageName,
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    fun addPlaytimeWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "playtime",
                    type = HomeWidgetType.PLAYTIME,
                    label = "Playtime",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    fun addDriveModesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "drive-modes",
                    type = HomeWidgetType.DRIVE_MODES,
                    label = "Drive modes",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    // Big PR: Quick Settings retired — this add path (kept for
    // the picker's wiring) now adds Quick toggles.
    fun addQuickSettingsWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "quick-toggles",
                    type = HomeWidgetType.QUICK_TOGGLES,
                    label = "Quick toggles",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    // Hero widget (v0.1.8, item 12a): the Now Playing hero card for
    // one game, addable on ANY home style. Full-width, hero-sized.
    fun addHeroWidget(game: GameEntry, size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "hero-${game.id}",
                    type = HomeWidgetType.HERO,
                    label = game.title,
                    target = game.id,
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    // v0.1.12, item 1: the Showroom signature element as a widget.
    // One at most — addHomeWidget dedups it.
    fun addJumpBackInWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "jump-back-in",
                    type = HomeWidgetType.JUMP_BACK_IN,
                    label = "Jump back in",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    // The Favorites widget (favorite games and apps on one shelf).
    // One at most, like the clock: addHomeWidget dedups by target.
    fun addFavoritesWidget(size: TileSize = tileSizeForCells(8, 3), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "favorites",
                    type = HomeWidgetType.FAVORITES,
                    label = "Favorites",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    /**
     * Achievement points widget, addable to any page from the
     * picker. Phase 6: [target] carries the source ("" =
     * RetroAchievements, "rift" = Rift points) — the picker
     * offers whichever source the page does not have yet, so
     * the widget can sit on a page twice, once per source.
     */
    fun addAchievementPointsWidget(
        size: TileSize = tileSizeForCells(6, 2),
        placement: HomePlacement? = null,
        target: String = ""
    ) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "ach-points-${System.currentTimeMillis()}",
                    type = HomeWidgetType.ACHIEVEMENT_POINTS,
                    label = if (com.overclocked.launcher.data.pointsRiftSource(target)) {
                        "Rift points"
                    } else {
                        "Achievement points"
                    },
                    target = target,
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }
    /**
     * One game's achievement progress, addable to any page.
     * Phase 6: [milestones] places the milestones source for
     * the same game (target suffix), so one game can carry
     * both an Achievements and a Milestones widget.
     */
    fun addAchievementGameWidget(
        game: GameEntry,
        size: TileSize = tileSizeForCells(4, 2),
        placement: HomePlacement? = null,
        milestones: Boolean = false
    ) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "ach-game-${game.id}" + if (milestones) "-ms" else "",
                    type = HomeWidgetType.ACHIEVEMENT_GAME,
                    label = game.title,
                    target = com.overclocked.launcher.data
                        .achievementGameTarget(game.id, milestones),
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: storage space per volume (one per page). */
    fun addStorageWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "storage",
                    type = HomeWidgetType.STORAGE,
                    label = "Storage",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: Rift + emulator update status (one per page). */
    fun addUpdatesWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "updates",
                    type = HomeWidgetType.UPDATES,
                    label = "Updates",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: battery level + time-left forecast (one per page). */
    fun addBatteryForecastWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "battery-forecast",
                    type = HomeWidgetType.BATTERY_FORECAST,
                    label = "Battery forecast",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: today's playtime vs a daily goal (one per page). */
    fun addTodaySessionWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "today-session",
                    type = HomeWidgetType.TODAY_SESSION,
                    label = "Today",
                    // The daily goal in minutes; Y cycles it.
                    target = "150",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: CPU / GPU / battery temps + throttling status (one per page). */
    fun addThermalsWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "thermals",
                    type = HomeWidgetType.THERMALS,
                    label = "Thermals",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: profile / fan / radios / brightness toggled in place (one per page). */
    fun addQuickTogglesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "quick-toggles",
                    type = HomeWidgetType.QUICK_TOGGLES,
                    label = "Quick toggles",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: latest screenshots and clips (one per page). */
    fun addRecentCapturesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "recent-captures",
                    type = HomeWidgetType.RECENT_CAPTURES,
                    label = "Recent captures",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /**
     * 0.5.6: closest RA unlock across matched sets. Phase 6:
     * one per source per page — [target] is "" (achievements)
     * or "milestones", whichever the page is missing.
     */
    fun addRaNextUnlockWidget(
        size: TileSize = tileSizeForCells(8, 2),
        placement: HomePlacement? = null,
        target: String = ""
    ) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "ra-next-unlock",
                    type = HomeWidgetType.RA_NEXT_UNLOCK,
                    label = "Next unlock",
                    target = target,
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: the backlog queue — up to UP_NEXT_MAX_GAMES game ids in the target. */
    fun addUpNextWidget(gameIds: List<String>, size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "up-next",
                    type = HomeWidgetType.UP_NEXT,
                    label = "Up next",
                    target = com.overclocked.launcher.ui.components.upNextTarget(gameIds),
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: one weighted-random pick, drawn now and persisted. */
    fun addPickForMeWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null) {
        val firstPick = com.overclocked.launcher.ui.components.pickForMeGame(
            visibleGames, playtime, unplayedOnly = false,
            excludeId = null, random = kotlin.random.Random.Default
        )
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "pick-for-me",
                    type = HomeWidgetType.PICK_FOR_ME,
                    label = "Pick for me",
                    target = com.overclocked.launcher.ui.components
                        .pickTarget(firstPick?.id, unplayedOnly = false),
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /** 0.5.6: Overclocked Weekly's FreeGG picks (one per page). */
    fun addFreeThisWeekWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null) {
        scope.launch {
            repository.addHomeWidget(
                HomeWidget(
                    id = "free-this-week",
                    type = HomeWidgetType.FREE_THIS_WEEK,
                    label = "Free this week",
                    target = "",
                    position = 0, page = currentHomePage,
                    size = size
                ),
                placement
            )
        }
    }

    /**
     * 0.5.6: the next-unlock widget's tap. Signed in, it lands
     * on the Library's Achievements page, on the closest
     * unlock's game detail when the widget named one; signed
     * out, it goes to Settings → Accounts, where the
     * RetroAchievements sign-in lives. (The ACHIEVEMENT_GAME
     * widget's tap launches its game, so there was no existing
     * achievements navigation callback to reuse.)
     */
    fun openAchievementsFromWidget(gameId: String?) {
        if (com.overclocked.launcher.data.RetroAchievements.username.value == null) {
            settingsInitialPage = "SOCIAL"
            screen = Screen.SETTINGS
        } else {
            achievementsFocusGameId = gameId
            librarySubTabRequest =
                com.overclocked.launcher.ui.screens.LibrarySubTab.ACHIEVEMENTS
            screen = Screen.LIBRARY
        }
    }

    /**
     * 0.5.6: the Updates widget's tap. A ready Rift update opens
     * the full-screen update prompt (the same flow a manual
     * Settings check uses); otherwise it runs a Rift check — a
     * find pops the prompt — and refreshes the Downloads hub's
     * emulator versions.
     */
    fun checkUpdatesFromWidget() {
        if (updateState.available) {
            val tag = updateState.latestTag
            val versionCode = updateState.latestVersionCode
            if (tag != null) {
                updatePrompt = tag to versionCode
                return
            }
        }
        scope.launch {
            val result = runCatching {
                AppUpdate.checkForUpdate(context, repository)
            }.getOrNull()
            if (result != null && result.available && result.latestTag != null) {
                updatePrompt = result.latestTag to result.latestVersionCode
            }
        }
        scope.launch {
            runCatching {
                com.overclocked.launcher.data.DownloadsHub.refreshAll(context, force = true)
            }
        }
    }

    /**
     * 0.5.5 home pages: add a page from the ghost page. Templates
     * pre-load ordinary widgets on the new page — every tile can be
     * removed in edit mode, and the page itself can be deleted.
     * Tile sizes/cells use the square home grid (Note 16:
     * 12 columns; the old 6-column template coordinates doubled).
     */
    fun addHomePage(kind: HomePageKind) {
        scope.launch {
            val page = repository.addHomePage(kind)
            val tiles = mutableListOf<HomeWidget>()
            when (kind) {
                HomePageKind.ACHIEVEMENTS -> {
                    tiles += HomeWidget(
                        id = "ach-points-$page", type = HomeWidgetType.ACHIEVEMENT_POINTS,
                        label = "Achievement points", target = "", position = 0,
                        size = tileSizeForCells(6, 2), gridCol = 0, gridRow = 0, page = page
                    )
                    val raGames = visibleGames.filter {
                        com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system)
                    }.take(8)
                    raGames.forEachIndexed { i, game ->
                        tiles += HomeWidget(
                            id = "ach-game-$page-${game.id}",
                            type = HomeWidgetType.ACHIEVEMENT_GAME,
                            label = game.title, target = game.id, position = 0,
                            size = tileSizeForCells(4, 2),
                            gridCol = if (i == 0) 6 else (i - 1) % 3 * 4,
                            gridRow = if (i == 0) 0 else 2 + (i - 1) / 3 * 2,
                            page = page
                        )
                    }
                }
                HomePageKind.WIDGETS -> {
                    // Dec 19, 2026: Battery Forecast is the only
                    // battery widget — the template seeds it
                    // where the plain battery stat used to sit.
                    tiles += HomeWidget(
                        id = "page-battery-forecast-$page", type = HomeWidgetType.BATTERY_FORECAST,
                        label = "Battery forecast", target = "", position = 0,
                        size = tileSizeForCells(4, 2), gridCol = 0, gridRow = 0, page = page
                    )
                    tiles += HomeWidget(
                        id = "page-stat-storage-$page", type = HomeWidgetType.STAT,
                        label = "Storage", target = "storage", position = 0,
                        size = tileSizeForCells(4, 2), gridCol = 4, gridRow = 0, page = page
                    )
                    tiles += HomeWidget(
                        id = "page-stat-games-$page", type = HomeWidgetType.STAT,
                        label = "Games", target = "games", position = 0,
                        size = tileSizeForCells(4, 2), gridCol = 8, gridRow = 0, page = page
                    )
                    tiles += HomeWidget(
                        id = "page-quick-toggles-$page", type = HomeWidgetType.QUICK_TOGGLES,
                        label = "Quick toggles", target = "", position = 0,
                        size = tileSizeForCells(6, 2), gridCol = 0, gridRow = 2, page = page
                    )
                    tiles += HomeWidget(
                        id = "page-favorites-$page", type = HomeWidgetType.FAVORITES,
                        label = "Favorites", target = "", position = 0,
                        size = tileSizeForCells(6, 2), gridCol = 6, gridRow = 2, page = page
                    )
                }
                else -> Unit
            }
            repository.addHomeWidgets(tiles)
            if (homeLayoutMode == HomeLayoutMode.SCROLL_DOWN) {
                repository.setHomeLayoutMode(HomeLayoutMode.PAGES)
            }
            RiftEditFocus.log("pages write addPage->$page")
            currentHomePage = page
        }
    }

    /**
     * Delete a home page from manage-pages. Page 0 (the original
     * Home) and the only page can never be deleted; the caller
     * confirms first when the page still has tiles.
     */
    fun deleteHomePage(index: Int) {
        if (index <= 0 || homePages.size <= 1) return
        scope.launch {
            repository.deleteHomePage(index)
            RiftEditFocus.log("pages write deletePage->${(index - 1).coerceAtLeast(0)}")
            currentHomePage = (index - 1).coerceAtLeast(0)
        }
    }

    /**
     * A launcher data folder was picked (v0.1.8, item 8): take the
     * persistable permission so the launcher keeps access across
     * restarts, create the subfolders it needs inside it, and store
     * it. Null means the picker was cancelled — keep the old folder.
     * Existing scraped art is NOT moved: it stays where it was
     * scraped to and keeps working; new art goes to the new folder.
     */
    fun onDataFolderPicked(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val uriString = uri.toString()
            // 0.5.0: create Rift Launcher + every download subfolder (reused when present), off the main thread.
            withContext(Dispatchers.IO) {
                LauncherDataFolder.ensureSubfolders(context, uriString)
                RiftStorage.treeUri = uriString
                RiftStorage.ensureAll(context)
            }
            repository.setDataFolderUri(uriString)
            repository.setRiftFolderPromptShown()
            Toast.makeText(
                context,
                "Rift Launcher folder ready in ${LauncherDataFolder.displayName(uriString)}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // 0.5.0: one-time "Rift Launcher folder" prompt after updating
    // (fresh installs get the same choice in the setup wizard's data
    // folder step). Uses the B73 data-folder mechanism: a Storage
    // Access Framework folder grant, no new permission. Not now keeps
    // downloads in private storage; Settings, Data folder changes it.
    val riftFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onDataFolderPicked(uri)
        else scope.launch { repository.setRiftFolderPromptShown() }
    }
    if (setupCompleted && !riftFolderPromptShown && dataFolderUri == null) {
        val chooseFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(100); runCatching { chooseFocus.requestFocus() } }
        com.overclocked.launcher.ui.components.AlertDialog(
            onDismissRequest = { scope.launch { repository.setRiftFolderPromptShown() } },
            containerColor = androidx.compose.ui.graphics.Color(0xFF1C1B21),
            title = { Text("Set up your Rift Launcher folder", style = com.overclocked.launcher.controlcenter.riftTitle(17f, 800, OverclockedColors.TextPrimary)) },
            text = {
                Text(
                    "Rift 0.5.0 keeps everything it downloads in one folder you can see: emulators, drivers, live wallpapers, SteamGridDB and ScreenScraper artwork, and more, each in its own subfolder. " +
                        "In the next screen, create a folder named Rift Launcher (or pick one) and tap Use this folder. " +
                        "Not now keeps downloads in Rift's private storage; you can pick a folder any time in Settings, Data folder.",
                    style = com.overclocked.launcher.controlcenter.sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 1.45f)
                )
            },
            dismissButton = {
                TextButton(onClick = { scope.launch { repository.setRiftFolderPromptShown() } }) {
                    Text("Not now", color = OverclockedColors.TextMuted)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { scope.launch { repository.setRiftFolderPromptShown() }; riftFolderPicker.launch(null) },
                    modifier = Modifier.focusRequester(chooseFocus)
                ) { Text("Choose folder", color = LocalAccentColor.current) }
            }
        )
    }

    // 0.6.0: one-time Nexus invite for existing users. Fresh installs
    // that finish the wizard mark this shown. Already-linked users
    // never see it. Preview skips those gates so a tester can reopen
    // it. Waits behind setup, the folder prompt, the update prompt,
    // and a visible compatibility report card.
    val riftFolderPromptVisible = setupCompleted && !riftFolderPromptShown && dataFolderUri == null
    val nexusInvitePreview = com.overclocked.launcher.ui.components.NexusInvitePreview.requested
    var nexusInviteOpen by rememberSaveable { mutableStateOf(false) }
    var nexusInvitePreviewSession by rememberSaveable { mutableStateOf(false) }
    val compatPrompt by com.overclocked.launcher.data.CompatReports.prompt.collectAsState()
    val compatPromptVisible = compatPrompt !is com.overclocked.launcher.data.CompatReports.Prompt.Hidden
    val startupDialogsClear = !setupOpen && updatePrompt == null && !riftFolderPromptVisible && !compatPromptVisible
    val nexusInviteEligible = setupCompleted &&
        !nexusOnboardingShown &&
        !ochqLink.linked
    LaunchedEffect(startupDialogsClear, nexusInviteEligible, nexusInvitePreview, compatPromptVisible) {
        if (!startupDialogsClear || nexusInviteOpen) return@LaunchedEffect
        if (nexusInvitePreview) {
            nexusInviteOpen = true
            nexusInvitePreviewSession = true
        } else if (nexusInviteEligible) {
            nexusInviteOpen = true
            nexusInvitePreviewSession = false
            repository.setNexusOnboardingShown()
        }
    }
    if (nexusInviteOpen) {
        com.overclocked.launcher.ui.components.NexusOnboardingPrompt(
            preview = nexusInvitePreviewSession,
            onDismiss = {
                nexusInviteOpen = false
                com.overclocked.launcher.ui.components.NexusInvitePreview.requested = false
                if (!nexusInvitePreviewSession) {
                    scope.launch { repository.setNexusOnboardingShown() }
                }
                nexusInvitePreviewSession = false
            }
        )
    }

    // Shared home-item edit callbacks (v0.1.3, items 2, 3, 6): the same
    // remove / move / resize handling on all three home styles.
    // Removals never happen on tap alone — the minus badge opens a
    // confirmation dialog first ("Are you sure you want to remove?").
    val onRemoveWidget: (HomeWidget) -> Unit = { widget ->
        pendingRemoval = PendingRemoval(widget.label) {
            scope.launch { repository.removeHomeWidget(widget.id) }
        }
    }
    val onRemovePinned: (PinnedItem) -> Unit = { item ->
        pendingRemoval = PendingRemoval(item.label) {
            scope.launch { repository.unpinApp(item.packageName) }
        }
    }
    val onRemoveStat: (String) -> Unit = { statKey ->
        val label = when (statKey) {
            "battery" -> "Battery"
            "storage" -> "Storage"
            else -> "Games"
        }
        pendingRemoval = PendingRemoval("$label stat") {
            scope.launch { repository.setStatHidden(statKey, true) }
        }
    }
    val onRemoveDriveMode: () -> Unit = {
        pendingRemoval = PendingRemoval("Drive modes") {
            scope.launch { repository.setDriveModeVisible(false) }
        }
    }

    // Global UI scale (default 90% = standard) applied to the whole
    // launcher via Density.
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density * uiScale,
        fontScale = baseDensity.fontScale * uiScale
    )
    val accent = Color(accentArgb)
    // v0.2.1, item 23: the dock is a TRUE overlay now — it hovers
    // over the content and no longer reserves its height. Every
    // screen still receives this as bottomClearance (the parameter
    // is unchanged), but it is now just a few dp so the very last
    // row's bottom edge is not flush against the screen edge; rows
    // scroll underneath the floating dock instead of being cut off
    // at the bottom, and hiding the dock reveals no extra space.
    // The dock's own layout / positioning and its auto-hide thin
    // strip are untouched.
    // v0.3.2: clearance is the dock's own height plus its 10dp offset and a
    // 24dp gap, so the last home row (and the hint bar opposite the dock)
    // can scroll fully above both, including a Large dock. The 48dp
    // long-press spacer in the home column is extra. Hidden dock stays a
    // few dp, as before.
    val dockClearance by animateDpAsState(
        // Bug 6 (Dec 20 retest): the edit bar now overlays the
        // dock zone instead of stacking above it, so editing
        // adds no extra clearance — the bar lives inside the
        // dock's own footprint and the grid geometry (cell
        // size, row capacity) is identical in and out of edit
        // mode. The dock itself hides while editing (below).
        targetValue = if (dockVisible) dockSize.barHeight + 10.dp + 24.dp else 8.dp,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "dock-clearance"
    )
    // Dec 19: the Cover Flow detail's hints row sits this far
    // above the screen's bottom edge. A centered dock shares
    // the hints' horizontal band, so the hints stay above it
    // (dock clearance minus its list-scroll gap, animated with
    // the dock); a corner dock never meets the hints, so they
    // take a small margin and the scroll viewport gets the
    // reclaimed strip.
    val detailBottomClearance = if (dockPosition == DockPosition.CENTER)
        (dockClearance - 18.dp).coerceAtLeast(26.dp) else 26.dp

    // Press feedback (v0.1.3, item 14): the ripple follows the user's
    // accent color — magenta by default, a lighter shade of whatever
    // accent they picked — instead of the plain white flash.
    // v0.1.8, item 2: the focus wash is OFF — the outline below is
    // the only focus mark now, so a focused tile is never covered by
    // a light wash again. Press / hover feedback is unchanged.
    val rippleConfig = RippleConfiguration(
        color = accent,
        rippleAlpha = RippleAlpha(
            draggedAlpha = 0.16f,
            focusedAlpha = 0f,
            hoveredAlpha = 0.08f,
            pressedAlpha = 0.24f
        )
    )
    // Focus outline (v0.1.8, item 2): the app-wide indication — an
    // outline in the chosen color (defaulting to the accent) in the
    // chosen style — so every clickable draws the same focus mark.
    val customFocusArgb = customization.focusArgb
    val resolvedFocusArgb = customFocusArgb ?: focusOutlineArgb ?: accentArgb
    // Glass ships corner brackets until the user picks another outline.
    val focusOutlineStyle = focusOutlineStyleChoice
        ?: if (com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)) FocusOutlineStyle.CORNERS
        else FocusOutlineStyle.FULL
    val focusIndication = remember(resolvedFocusArgb, focusOutlineStyle, focusOutlineThickness) {
        FocusOutlineIndication(
            color = Color(resolvedFocusArgb),
            style = focusOutlineStyle,
            thicknessDp = focusOutlineThickness
        )
    }

    val rootHomeCellDp = com.overclocked.launcher.data.homeCellDp(
        ((if (homeViewportWidthDp > 0f) homeViewportWidthDp
        else androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat() /
            uiScale.coerceAtLeast(0.1f)) - 40f).coerceAtLeast(0f)
    )
    val overlayUi = remember { LauncherOverlayUi() }
    overlayUi.statDetailState = statDetailState
    overlayUi.libraryNavState = libraryNavState
    overlayUi.statDetailFromWidgetState = statDetailFromWidgetState
    overlayUi.detailReturnIdState = detailReturnIdState
    overlayUi.finishedPlaySessionsState = finishedPlaySessionsState
    overlayUi.allGamesLibraryViewState = allGamesLibraryViewState
    overlayUi.emulatorPickerGameState = emulatorPickerGameState
    overlayUi.addPcGameOpenState = addPcGameOpenState
    overlayUi.quickSettingsOpenState = quickSettingsOpenState
    overlayUi.notificationsShownState = notificationsShownState
    overlayUi.detailWidgetIdState = detailWidgetIdState
    overlayUi.playlistPickerGameState = playlistPickerGameState
    overlayUi.artworkBrowserTargetState = artworkBrowserTargetState
    overlayUi.fitEditorTargetState = fitEditorTargetState
    overlayUi.retargetHeroWidgetState = retargetHeroWidgetState
    overlayUi.needsApiKeyPromptState = needsApiKeyPromptState
    overlayUi.pendingRemovalState = pendingRemovalState
    overlayUi.libraryModalOpenState = libraryModalOpenState
    overlayUi.ctShowOpenState = ctShowOpenState
    overlayUi.homeLayoutMenuOpenState = homeLayoutMenuOpenState
    overlayUi.xWidgetPanelOpenState = xWidgetPanelOpenState
    overlayUi.xMenuTargetState = xMenuTargetState
    overlayUi.xStatKeyState = xStatKeyState
    overlayUi.xDriveModeOpenState = xDriveModeOpenState
    overlayUi.pagesOverviewOpenState = pagesOverviewOpenState
    overlayUi.addPageDialogOpenState = addPageDialogOpenState
    overlayUi.deletePageConfirmState = deletePageConfirmState
    overlayUi.setupOpenState = setupOpenState
    overlayUi.libraryGameDetailOpenState = libraryGameDetailOpenState
    overlayUi.updatePromptState = updatePromptState
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        com.overclocked.launcher.ui.components.LocalHomeCellDp provides rootHomeCellDp,
        LocalAccentColor provides accent,
        com.overclocked.launcher.ui.theme.LocalRiftTheme provides riftTheme,
        com.overclocked.launcher.ui.components.LocalAppArtwork provides appArtwork,
        com.overclocked.launcher.ui.theme.LocalReduceEffects provides reduceEffects,
        com.overclocked.launcher.ui.theme.LocalSolidTiles provides solidTiles,
        com.overclocked.launcher.ui.components.LocalControllerType provides controllerType,
        LocalRippleConfiguration provides rippleConfig,
        LocalIndication provides focusIndication,
        // v0.1.11: the explicit focus outline (Modifier.focusOutline)
        // reads the same color / style directly, so it draws even if
        // the indication chain does not.
        LocalFocusOutlineColor provides Color(resolvedFocusArgb),
        // Home keeps the full tracing ring. Glass defaults other screens to
        // corner brackets, and those brackets sit on the square corners that
        // Home cards clip away, so the Home ring has to stay the full outline
        // unless the user picked a style.
        LocalFocusOutlineStyle provides if (screen == Screen.HOME && focusOutlineStyleChoice == null) {
            FocusOutlineStyle.FULL
        } else {
            focusOutlineStyle
        },
        LocalFocusOutlineThickness provides focusOutlineThickness,
        com.overclocked.launcher.ui.components.LocalGamesWidgetStyle provides gamesWidgetStyle,
        com.overclocked.launcher.ui.components.LocalFavoriteGameIds provides favoriteGameIds,
        com.overclocked.launcher.ui.components.LocalFavoriteAppPackages provides favoriteAppPackages,
        com.overclocked.launcher.ui.components.LocalStatusPillAnchor provides statusPillAnchor,
        com.overclocked.launcher.ui.components.LocalCoverDetailBackdrop provides coverDetailBackdrop,
        LocalResumeUi provides resumeUi,
        com.overclocked.launcher.ui.components.LocalDockPosition provides dockPosition,
        com.overclocked.launcher.ui.components.LocalDockSize provides dockSize,
        com.overclocked.launcher.ui.components.LocalRiftNavActive provides com.overclocked.launcher.ui.theme.isGlassTheme(riftTheme)
    ) {
        MaterialTheme(colorScheme = overclockedColorScheme(accent), typography = OverclockedTypography) {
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
                    // only place the keys are claimed, and only in
                    // the hold window (RiftToastBus.actionable), so
                    // a press during seed/beat/extend still belongs
                    // to the UI underneath.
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

    @Composable
    fun LauncherTabScreens(targetScreen: Screen) {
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
                                    homeDetailRequest = game
                                    screen = Screen.LIBRARY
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
                            }
                        }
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
                    }
                    }
    }

    @Composable
    fun androidx.compose.foundation.layout.BoxScope.LauncherThemedOverlays() {
                // Rift Radio sheet (0.6.0 track): opened from the
                // status-pill segment or Settings → Rift Radio.
                val radioSheetOpen by com.overclocked.launcher.data.RiftRadio.sheetOpen.collectAsState()
                if (radioSheetOpen) {
                    com.overclocked.launcher.ui.components.RadioSheet()
                }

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
                // bottom-middle toast for every source — Discord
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
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 92.dp),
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
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp),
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
                            LauncherTabScreens(targetScreen)
                        }
                    }
                }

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
                        if (cyberFull) {
                            fullLayoutDetailGame = game
                        } else {
                            homeDetailRequest = game
                            fullLayoutOverlay = true
                            screen = Screen.LIBRARY
                        }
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
                        onPlay = { fullLayoutDetailGame = null; launchGame(game) },
                        onFetchMetadata = { fetchMetadataFor(game, force = true) },
                        onSaveMetadata = { metadata ->
                            scope.launch { repository.setGameMetadata(game.id, metadata.copy(userEdited = true)) }
                        },
                        onDismiss = { fullLayoutDetailGame = null },
                    )
                }

                LauncherThemedOverlays()
            }

            ResumeDiveOverlay(resumeUi)
            }


    @Composable
    fun LauncherAfterBoxOverlays() {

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

            LauncherAfterBoxOverlays()
        }
    }

}


@Composable
private fun DrawLauncherChrome(
    dualHideTopStatus: Boolean,
    theme: com.overclocked.launcher.data.RiftThemePack,
    fullLayout: Boolean,
    showShell: Boolean,
    pane: com.overclocked.launcher.ui.screens.FullLayoutPane,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    clock24Hour: Boolean,
    apps: List<InstalledApp>,
    userName: String,
    homeScreen: Boolean,
    libraryScreen: Boolean,
    settingsScreen: Boolean,
    coverDetailOpen: Boolean,
    batteryDisplay: BatteryDisplayMode,
    chromeVisible: Boolean,
    onPane: (com.overclocked.launcher.ui.screens.FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onLongPressGreeting: () -> Unit,
    settingsHost: (@androidx.compose.runtime.Composable (String) -> Unit)? = null,
) {
    com.overclocked.launcher.ui.screens.LauncherV2Chrome(
        theme = theme,
        fullLayout = fullLayout,
        showShell = showShell,
        pane = pane,
        games = games,
        playtime = playtime,
        gameArtwork = gameArtwork,
        jumpBackInGame = jumpBackInGame,
        jumpBackInRanked = jumpBackInRanked,
        favoriteCount = favoriteCount,
        clock24Hour = clock24Hour,
        apps = apps,
        userName = userName,
        homeScreen = homeScreen,
        libraryScreen = libraryScreen,
        settingsScreen = settingsScreen,
        coverDetailOpen = coverDetailOpen,
        batteryDisplay = batteryDisplay,
        dualHideTopStatus = dualHideTopStatus,
        chromeVisible = chromeVisible,
        onPane = onPane,
        onLaunchGame = onLaunchGame,
        onOpenGameDetails = onOpenGameDetails,
        onOpenConsole = onOpenConsole,
        onLaunchApp = onLaunchApp,
        onOpenSettingsSection = onOpenSettingsSection,
        onOpenQuickSettings = onOpenQuickSettings,
        onLongPressGreeting = onLongPressGreeting,
        settingsHost = settingsHost,
    )
}

/**
 * Fix round (Dec 19, 2026, Notes 4/12): the game X panel —
 * actions + Look (Auto / Box / Hero / Logo with live previews,
 * per-slot resets), in the Home Options glass pattern. Hosted
 * outside LauncherApp so its invoke method stays under the JVM
 * 64KB limit. [panelWidgetId] is the widget snapshotted when
 * the panel opened (a GAME pin or HERO), so pin controls keep
 * targeting it even if focus reports change underneath.
 */
@Composable
private fun GameXPanel(
    game: GameEntry,
    panelWidgetId: String?,
    homeWidgets: List<HomeWidget>,
    hiddenGameIds: Set<String>,
    favoriteGameIds: Set<String>,
    beatenGameIds: Set<String>,
    playlists: List<Playlist>,
    gameHomeLook: Map<String, String>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String>,
    repository: LauncherRepository,
    homeLayoutMode: HomeLayoutMode,
    homeSheetLayout: (HomeLayoutMode) -> Unit,
    homePages: List<com.overclocked.launcher.data.HomePage>,
    currentHomePage: Int,
    homeSheetTileCounts: List<Int>,
    homeSheetSelectPage: (Int) -> Unit,
    homeSheetAddWidget: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onEditArtwork: (GameEntry) -> Unit,
    onAddToPlaylist: (GameEntry) -> Unit,
    onRetargetHero: (HomeWidget) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onEditHome: () -> Unit,
    onDismiss: () -> Unit,
    onPickUpWidget: (HomeWidget) -> Unit,
    onRemoveWidget: (HomeWidget) -> Unit,
    onCurrentPageChange: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hidden = game.id in hiddenGameIds
    val favorite = game.id in favoriteGameIds
    val beaten = game.id in beatenGameIds
    // Pin controls only make sense on an actual
    // GAME pin (not Jump Back In / Hero focus).
    val gameWidget = homeWidgets.firstOrNull {
        it.id == panelWidgetId &&
            it.type == HomeWidgetType.GAME
    }
    val heroWidget = homeWidgets.firstOrNull {
        it.id == panelWidgetId &&
            it.type == HomeWidgetType.HERO
    }
    val look = com.overclocked.launcher.data.GameHomeLook.of(gameHomeLook[game.id])
    val inPlaylists = playlists.count { game.id in it.gameIds }
    val coverBitmap = com.overclocked.launcher.ui.components
        .rememberArtworkBitmap(context, gameArtwork[game.id], maxDim = 240)
    // Extracted to local funs (preflight, Dec 19, 2026):
    // LauncherApp's invoke method hit the JVM 64KB limit
    // with the row constructions inline; local funs
    // compile to their own methods, same captures.
    fun gameContextualRows(): List<com.overclocked.launcher.ui.components.CtxRow> =
        listOf(
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Play,
                "Open", "Launch it now", primary = true, badge = "A",
                id = "open", slot = "options"
            ) { onLaunchGame(game) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Info,
                "Game details", "About, milestones and more", chevron = true,
                id = "details", slot = "options"
            ) { onOpenGameDetails(game) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                "Edit artwork", "SteamGridDB and your own images", chevron = true,
                id = "artwork", slot = "options"
            ) { onEditArtwork(game) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Star,
                "Favorite",
                if (favorite) "On, tap to remove" else "Off, tap to add",
                toggle = favorite, dismissOnClick = false,
                id = "favorite", slot = "options"
            ) { scope.launch { repository.setGameFavorite(game.id, !favorite) } },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.EyeOff,
                if (hidden) "Unhide" else "Hide",
                if (hidden) "Show it on Home again" else "Off Home, still in the library",
                id = "hide", slot = "options"
            ) { scope.launch { repository.setGameHidden(game.id, !hidden) } }
        ) + buildList {
            // Fix round (Note 4): the old Look
            // menu's per-slot resets, as rows
            // under the live style previews.
            if (gameArtwork[game.id] != null) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset box cover", "Back to no cover art",
                    id = "reset-cover", slot = "artwork", dismissOnClick = false
                ) {
                    scope.launch {
                        repository.setGameArtworkSlot(
                            game.id,
                            com.overclocked.launcher.data.ArtworkSlot.BOX, null
                        )
                    }
                }
            )
            if (gameHeroArtwork[game.id] != null) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset hero image", "Back to no hero art",
                    id = "reset-hero", slot = "artwork", dismissOnClick = false
                ) {
                    scope.launch {
                        repository.setGameArtworkSlot(
                            game.id,
                            com.overclocked.launcher.data.ArtworkSlot.HERO, null
                        )
                    }
                }
            )
            if (gameLogoArtwork[game.id] != null) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset logo", "Back to no logo art",
                    id = "reset-logo", slot = "artwork", dismissOnClick = false
                ) {
                    scope.launch {
                        repository.setGameArtworkSlot(
                            game.id,
                            com.overclocked.launcher.data.ArtworkSlot.LOGO, null
                        )
                    }
                }
            )
        }
    fun gameArrangeRows(): List<com.overclocked.launcher.ui.components.CtxRow> = buildList {
            add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.ListIcon,
                    "Add to playlist",
                    if (inPlaylists > 0) "In $inPlaylists already"
                    else "Put it on a list",
                    chevron = true,
                    monoValue = if (inPlaylists > 0) "In $inPlaylists" else null,
                    id = "playlist", slot = "organize"
                ) { onAddToPlaylist(game) }
            )
            add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Check,
                    "Mark as beaten",
                    if (beaten) "Beaten, tap to clear" else "Finished it? Mark it",
                    toggle = beaten, dismissOnClick = false,
                    id = "beaten", slot = "organize"
                ) { scope.launch { repository.setGameBeaten(game.id, !beaten) } }
            )
            if (gameWidget != null) {
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Swap,
                        "Move",
                        "Pick it up and place it",
                        chevron = true,
                        id = "move", slot = "organize"
                    ) { onPickUpWidget(gameWidget) }
                )
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Trash,
                        "Remove from Home",
                        "The game stays in your library",
                        danger = true,
                        id = "remove", slot = "organize"
                    ) { onRemoveWidget(gameWidget) }
                )
            } else if (heroWidget != null) {
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Pad,
                        "Change game",
                        "Point the hero at another game",
                        chevron = true
                    ) { onRetargetHero(heroWidget) }
                )
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Swap,
                        "Move",
                        "Pick the hero up and place it",
                        chevron = true
                    ) { onPickUpWidget(heroWidget) }
                )
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Trash,
                        "Remove hero from Home",
                        "The game stays in your library",
                        danger = true
                    ) { onRemoveWidget(heroWidget) }
                )
            }
    }
    com.overclocked.launcher.ui.components.HomeMenuSheet(
        contextualWhere = "Options",
        contextualTitle = game.title,
        contextualRows = gameContextualRows(),
        layoutMode = homeLayoutMode,
        onLayoutModeSelected = homeSheetLayout,
        pages = homePages,
        currentPage = currentHomePage,
        tileCounts = homeSheetTileCounts,
        onSelectPage = homeSheetSelectPage,
        onDeletePage = onDeletePage,
        onAddPage = onAddPage,
        onPagesOverview = onPagesOverview,
        onAddWidget = homeSheetAddWidget,
        onEditHome = onEditHome,
        onDismiss = onDismiss,
        headerKicker = "${game.title} · Look",
        headerTitle = game.title,
        headerSub = buildString {
            append(game.system.label)
            append(" · ")
            append(look.label)
            if (gameWidget != null) {
                append(" · ")
                append(
                    com.overclocked.launcher.ui.components
                        .homeSizeOptionsFor(HomeWidgetType.GAME)[
                        com.overclocked.launcher.ui.components
                            .homeSizeIndexFor(gameWidget, com.overclocked.launcher.ui.components.LocalHomeCellDp.current)
                    ]
                )
            }
        },
        headerThumb = {
            if (coverBitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = coverBitmap,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                androidx.compose.material3.Icon(
                    com.overclocked.launcher.controlcenter.CcIcons.Pad,
                    contentDescription = null,
                    tint = LocalAccentColor.current.readableOn(),
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        showHomeSections = false,
        sizeLabel = if (heroWidget != null) "Hero size" else "Pin size",
        sizeOptions = when {
            gameWidget != null -> com.overclocked.launcher.ui.components
                .homeSizeOptionsFor(HomeWidgetType.GAME)
            heroWidget != null -> com.overclocked.launcher.ui.components
                .homeSizeOptionsFor(HomeWidgetType.HERO)
            else -> null
        },
        sizeSelectedIndex = (gameWidget ?: heroWidget)?.let {
            com.overclocked.launcher.ui.components.homeSizeIndexFor(it, com.overclocked.launcher.ui.components.LocalHomeCellDp.current)
        } ?: 1,
        onSizeSelected = (gameWidget ?: heroWidget)?.let { sized ->
            val menuCellDp = com.overclocked.launcher.ui.components.LocalHomeCellDp.current
            { index: Int ->
                scope.launch {
                    repository.resizeHomeWidget(
                        sized.id,
                        com.overclocked.launcher.ui.components
                            .homeSizePreset(sized.type, index, menuCellDp)
                    )
                }
            }
        },
        pinStyleSection = if (gameWidget != null) {
            {
                com.overclocked.launcher.ui.components.HomePinStyleSection(
                    current = look,
                    coverPath = gameArtwork[game.id],
                    heroPath = gameHeroArtwork[game.id],
                    logoPath = gameLogoArtwork[game.id],
                    onSelect = { picked ->
                        scope.launch {
                            repository.setGameHomeLook(game.id, picked)
                        }
                    }
                )
            }
        } else null,
        arrangeLabel = "Organize",
        arrangeRows = gameArrangeRows(),
        moveToPageCurrent = gameWidget?.page ?: heroWidget?.page,
        onMoveToPage = (gameWidget ?: heroWidget)?.let { movable ->
            { page: Int ->
                scope.launch {
                    repository.moveHomeWidgetToPage(movable.id, page)
                }
                onCurrentPageChange(page)
            }
        },
        wideLayout = true,
        look = look,
        onLook = { picked ->
            scope.launch { repository.setGameHomeLook(game.id, picked) }
        },
        coverPath = gameArtwork[game.id],
        heroPath = gameHeroArtwork[game.id],
        logoPath = gameLogoArtwork[game.id],
    )
}

/**
 * Fix round (Dec 19, 2026, Notes 4/12): the app X panel —
 * actions + Look, in the Home Options glass pattern. Hosted
 * outside LauncherApp (64KB invoke limit); [panelWidgetId]
 * is the APP widget snapshotted when the panel opened.
 */
@Composable
private fun AppXPanel(
    packageName: String,
    panelWidgetId: String?,
    installedApps: List<InstalledApp>,
    appGameOverrides: Map<String, Boolean>,
    favoriteAppPackages: Set<String>,
    homeWidgets: List<HomeWidget>,
    pinnedItems: List<PinnedItem>,
    appHomeLook: Map<String, String>,
    appArtwork: Map<String, String>,
    appHeroArtwork: Map<String, String>,
    appLogoArtwork: Map<String, String>,
    repository: LauncherRepository,
    homeLayoutMode: HomeLayoutMode,
    homeSheetLayout: (HomeLayoutMode) -> Unit,
    homePages: List<com.overclocked.launcher.data.HomePage>,
    currentHomePage: Int,
    homeSheetTileCounts: List<Int>,
    homeSheetSelectPage: (Int) -> Unit,
    homeSheetAddWidget: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onChangeIcon: (String, String) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onEditHome: () -> Unit,
    onDismiss: () -> Unit,
    onPickUpWidget: (HomeWidget) -> Unit,
    onPickUpPinned: (PinnedItem) -> Unit,
    onRemoveWidget: (HomeWidget) -> Unit,
    onRemovePinned: (PinnedItem) -> Unit,
    onCurrentPageChange: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val targetApp = installedApps.firstOrNull { it.packageName == packageName }
    val label = targetApp?.label ?: packageName
    val appIsGame = targetApp?.isGame(appGameOverrides) ?: false
    val appFavorite = packageName in favoriteAppPackages
    // Pin controls: an APP widget or a pinned
    // app tile both count as pins.
    val appWidget = homeWidgets.firstOrNull {
        it.id == panelWidgetId &&
            it.type == HomeWidgetType.APP
    }
    val pinnedItem = pinnedItems.firstOrNull {
        it.packageName == packageName
    }
    val appLook = com.overclocked.launcher.data.GameHomeLook.of(appHomeLook[packageName])
    val pinSizeIndex = when {
        appWidget != null ->
            com.overclocked.launcher.ui.components.homeSizeIndexFor(appWidget, com.overclocked.launcher.ui.components.LocalHomeCellDp.current)
        pinnedItem != null -> (0..2).minByOrNull { idx ->
            val preset = com.overclocked.launcher.ui.components
                .homeSizePreset(HomeWidgetType.APP, idx, com.overclocked.launcher.ui.components.LocalHomeCellDp.current)
            kotlin.math.abs(preset.spanCols() - pinnedItem.size.spanCols()) +
                kotlin.math.abs(preset.gridRows() - pinnedItem.size.gridRows())
        } ?: 1
        else -> 1
    }
    // Extracted to local funs (preflight, Dec 19, 2026):
    // LauncherApp's invoke method hit the JVM 64KB limit
    // with the row constructions inline; local funs
    // compile to their own methods, same captures.
    fun appContextualRows(): List<com.overclocked.launcher.ui.components.CtxRow> =
        listOf(
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Play,
                "Open", "Open it now", primary = true,
                id = "open", slot = "options"
            ) { onLaunchApp(packageName) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                "Change icon", "Pick a different icon for the tile", chevron = true
            ) { onChangeIcon(label, packageName) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Star,
                "Favorite",
                if (appFavorite) "On — tap to remove" else "Off — tap to add",
                toggle = appFavorite, dismissOnClick = false
            ) { scope.launch { repository.setAppFavorite(packageName, !appFavorite) } },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Swap,
                if (appIsGame) "Mark as app" else "Mark as game",
                if (appIsGame) "Treat it as an app everywhere" else "Treat it as a game everywhere",
                dismissOnClick = false
            ) { scope.launch { repository.setAppGameOverride(packageName, !appIsGame) } },
        ) + buildList {
            // Fix round (Note 4): per-slot
            // resets from the old Look menu.
            if (appArtwork.containsKey(packageName)) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset icon", "Back to the app's own icon"
                ) { scope.launch { repository.setAppArtwork(packageName, null) } }
            )
            if (appHeroArtwork[packageName] != null) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset hero image", "Back to no hero art"
                ) {
                    scope.launch {
                        repository.setAppArtworkSlot(
                            packageName,
                            com.overclocked.launcher.data.ArtworkSlot.HERO, null
                        )
                    }
                }
            )
            if (appLogoArtwork[packageName] != null) add(
                com.overclocked.launcher.ui.components.CtxRow(
                    com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                    "Reset logo", "Back to no logo art"
                ) {
                    scope.launch {
                        repository.setAppArtworkSlot(
                            packageName,
                            com.overclocked.launcher.data.ArtworkSlot.LOGO, null
                        )
                    }
                }
            )
        }
    fun appArrangeRows(): List<com.overclocked.launcher.ui.components.CtxRow> = buildList {
            if (appWidget != null) {
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Swap,
                        "Move",
                        "Pick it up and place it",
                        chevron = true
                    ) { onPickUpWidget(appWidget) }
                )
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Trash,
                        "Remove from Home",
                        "The app stays installed",
                        danger = true
                    ) { onRemoveWidget(appWidget) }
                )
            } else if (pinnedItem != null) {
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Swap,
                        "Move",
                        "Pick it up and place it",
                        chevron = true
                    ) { onPickUpPinned(pinnedItem) }
                )
                add(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Pin,
                        "Unpin",
                        "Take it off Home",
                        danger = true
                    ) { onRemovePinned(pinnedItem) }
                )
            }
    }
    com.overclocked.launcher.ui.components.HomeMenuSheet(
        contextualWhere = "Options",
        contextualTitle = label,
        contextualRows = appContextualRows(),
        layoutMode = homeLayoutMode,
        onLayoutModeSelected = homeSheetLayout,
        pages = homePages,
        currentPage = currentHomePage,
        tileCounts = homeSheetTileCounts,
        onSelectPage = homeSheetSelectPage,
        onDeletePage = onDeletePage,
        onAddPage = onAddPage,
        onPagesOverview = onPagesOverview,
        onAddWidget = homeSheetAddWidget,
        onEditHome = onEditHome,
        onDismiss = onDismiss,
        headerKicker = "$label · Look",
        headerTitle = label,
        headerSub = buildString {
            append(if (appIsGame) "Game" else "App")
            append(" · ")
            append(appLook.label)
            if (appWidget != null || pinnedItem != null) {
                append(" · ")
                append(
                    com.overclocked.launcher.ui.components
                        .homeSizeOptionsFor(HomeWidgetType.APP)[pinSizeIndex]
                )
            }
        },
        headerThumb = {
            com.overclocked.launcher.ui.components.AppIconTile(
                label = label,
                icon = targetApp?.icon,
                size = 46.dp,
                packageName = packageName
            )
        },
        showHomeSections = false,
        sizeLabel = "Pin size",
        sizeOptions = if (appWidget != null || pinnedItem != null) {
            com.overclocked.launcher.ui.components
                .homeSizeOptionsFor(HomeWidgetType.APP)
        } else null,
        sizeSelectedIndex = pinSizeIndex,
        onSizeSelected = if (appWidget != null || pinnedItem != null) {
            val menuCellDp = com.overclocked.launcher.ui.components.LocalHomeCellDp.current
            { index: Int ->
                val preset = com.overclocked.launcher.ui.components
                    .homeSizePreset(HomeWidgetType.APP, index, menuCellDp)
                scope.launch {
                    if (appWidget != null) {
                        repository.resizeHomeWidget(appWidget.id, preset)
                    } else if (pinnedItem != null) {
                        repository.resizePinnedItem(
                            pinnedItem.packageName, preset
                        )
                    }
                }
            }
        } else null,
        pinStyleSection = if (appWidget != null || pinnedItem != null) {
            {
                com.overclocked.launcher.ui.components.HomePinStyleSection(
                    current = appLook,
                    coverPath = appArtwork[packageName],
                    heroPath = appHeroArtwork[packageName],
                    logoPath = appLogoArtwork[packageName],
                    onSelect = { picked ->
                        scope.launch {
                            repository.setAppHomeLook(
                                packageName, picked
                            )
                        }
                    }
                )
            }
        } else null,
        arrangeLabel = "Organize",
        arrangeRows = appArrangeRows(),
        moveToPageCurrent = appWidget?.page,
        onMoveToPage = appWidget?.let { movable ->
            { page: Int ->
                scope.launch {
                    repository.moveHomeWidgetToPage(movable.id, page)
                }
                onCurrentPageChange(page)
            }
        },
        wideLayout = true,
        look = appLook,
        onLook = { picked ->
            scope.launch { repository.setAppHomeLook(packageName, picked) }
        },
        coverPath = appArtwork[packageName],
        heroPath = appHeroArtwork[packageName],
        logoPath = appLogoArtwork[packageName],
    )
}

/**
 * Fix round (Dec 19, 2026, Note 12): the X panel for a stats
 * strip tile (Battery / Storage / All games) — size presets
 * (storage clamps to S/M), details, move, remove. Hosted
 * outside LauncherApp (64KB invoke limit).
 */
@Composable
private fun StatXPanel(
    statKey: String,
    statSizes: Map<String, TileSize>,
    repository: LauncherRepository,
    onOpenStatDetail: (String) -> Unit,
    onPickUpStat: (String) -> Unit,
    onRemoveStat: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val statLabel = when (statKey) {
        "battery" -> "Battery"
        "storage" -> "Storage"
        else -> "All games"
    }
    val statSize = statSizes[statKey] ?: TileSize(0.31f, 110f)
    val statPresets = listOf(
        TileSize(1f / 6f, 96f), TileSize(2f / 6f, 96f), TileSize(2f / 6f, 192f)
    )
    val statSizeIndex = statPresets.indices.minByOrNull { idx ->
        kotlin.math.abs(statPresets[idx].spanCols() - statSize.spanCols()) +
            kotlin.math.abs(statPresets[idx].gridRows() - statSize.gridRows())
    } ?: 1
    com.overclocked.launcher.ui.components.HomeTileOptionsSheet(
        kicker = "$statLabel · Options",
        title = statLabel,
        sub = "Stat tile",
        icon = when (statKey) {
            "battery" -> com.overclocked.launcher.controlcenter.CcIcons.Battery
            "storage" -> com.overclocked.launcher.controlcenter.CcIcons.Disk
            else -> com.overclocked.launcher.controlcenter.CcIcons.Pad
        },
        rows = listOf(
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Info,
                "Open details", "The full $statLabel view", chevron = true
            ) { onOpenStatDetail(statKey) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Swap,
                "Move", "Pick it up and place it", chevron = true
            ) { onPickUpStat(statKey) },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Trash,
                "Remove from Home", "You can add it back from the picker",
                danger = true
            ) { onRemoveStat(statKey) }
        ),
        // The storage stat stops at M, like Storage.
        sizeOptions = if (statKey == "storage") listOf("S", "M") else listOf("S", "M", "L"),
        sizeSelectedIndex = statSizeIndex.coerceAtMost(if (statKey == "storage") 1 else 2),
        onSizeSelected = { index ->
            scope.launch { repository.setStatSize(statKey, statPresets[index]) }
        },
        onDismiss = onDismiss
    )
}

/**
 * Fix round (Dec 19, 2026, Note 12): the X panel for the
 * Cluster Tune section card — compact toggle, move to
 * top/bottom, remove. Hosted outside LauncherApp (64KB
 * invoke limit).
 */
@Composable
private fun DriveModeXPanel(
    driveModeCompact: Boolean,
    driveModeAtTop: Boolean,
    repository: LauncherRepository,
    onRemoveDriveMode: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    com.overclocked.launcher.ui.components.HomeTileOptionsSheet(
        kicker = "Cluster Tune · Options",
        title = "Cluster Tune",
        sub = "Performance profile card",
        icon = com.overclocked.launcher.controlcenter.CcIcons.Bolt,
        rows = listOf(
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                "Compact",
                if (driveModeCompact) "Modes only" else "Modes and status",
                toggle = driveModeCompact, dismissOnClick = false
            ) {
                scope.launch { repository.setDriveModeCompact(!driveModeCompact) }
            },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Swap,
                if (driveModeAtTop) "Move to bottom" else "Move to top",
                if (driveModeAtTop) "Under your widgets" else "Under the stats strip",
                chevron = true
            ) {
                scope.launch { repository.setDriveModeAtTop(!driveModeAtTop) }
            },
            com.overclocked.launcher.ui.components.CtxRow(
                com.overclocked.launcher.controlcenter.CcIcons.Trash,
                "Remove from Home", "You can add it back from the picker",
                danger = true
            ) { onRemoveDriveMode() }
        ),
        onDismiss = onDismiss
    )
}

/**
 * Fix round (Dec 19, 2026, Note 12): the two doors of
 * [HomeLayoutMenuSheetHost] — Y's Home Options
 * ([homeLayoutMenuOpen]) and X's widget panel
 * ([xWidgetPanelOpen], targeting [widgetFocusedItem], the
 * item snapshotted when X opened it). Hosted outside
 * LauncherApp so its invoke method stays under the JVM 64KB
 * limit; the shared arguments are passed once here.
 */
@Composable
private fun HomeOptionsSheets(
    homeLayoutMenuOpen: Boolean,
    xWidgetPanelOpen: Boolean,
    homeWidgets: List<HomeWidget>,
    focusedHomeItem: com.overclocked.launcher.ui.components.FocusedHomeItem?,
    widgetFocusedItem: com.overclocked.launcher.ui.components.FocusedHomeItem?,
    visibleGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    repository: LauncherRepository,
    homeLayoutMode: HomeLayoutMode,
    homeSheetLayout: (HomeLayoutMode) -> Unit,
    homePages: List<com.overclocked.launcher.data.HomePage>,
    currentHomePage: Int,
    homeSheetTileCounts: List<Int>,
    homeSheetSelectPage: (Int) -> Unit,
    homeSheetAddWidget: () -> Unit,
    homeBackground: com.overclocked.launcher.data.HomeBackground,
    solidTiles: Boolean,
    tileOpacity: Float,
    onRetargetAchievement: (HomeWidget) -> Unit,
    onEditUpNext: (HomeWidget) -> Unit,
    onQuickTogglesPicker: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onEditHome: () -> Unit,
    onDismissHome: () -> Unit,
    onDismissWidget: () -> Unit,
    onPickUpWidget: (HomeWidget) -> Unit,
    onRemoveWidget: (HomeWidget) -> Unit,
    onAddWidgetPicker: () -> Unit,
    onPickPhoto: () -> Unit,
    onCurrentPageChange: (Int) -> Unit,
    onRetargetHero: (HomeWidget) -> Unit,
    onChangePhoto: (HomeWidget) -> Unit,
    onOpenStatDetail: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onEditGameArtwork: (GameEntry) -> Unit,
    onLaunchApp: (String) -> Unit,
    favoriteGameIds: Set<String>,
    hiddenGameIds: Set<String>,
    favoriteAppPackages: Set<String>,
    driveModeCompact: Boolean,
    gamesWidgetStyle: com.overclocked.launcher.data.GamesWidgetStyle,
    installedApps: List<InstalledApp> = emptyList(),
    gameArtwork: Map<String, String> = emptyMap(),
    driveModeUi: com.overclocked.launcher.ui.components.DriveModeUi? = null,
    jumpBackInGame: GameEntry? = null,
    jumpBackInRanked: List<GameEntry> = emptyList(),
) {
    if (homeLayoutMenuOpen) {
        // Hosted outside LauncherApp (64KB invoke limit);
        // see HomeLayoutMenuSheetHost below.
        HomeLayoutMenuSheetHost(
            homeWidgets = homeWidgets,
            focusedHomeItem = focusedHomeItem,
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
            onRetargetAchievement = onRetargetAchievement,
            onEditUpNext = onEditUpNext,
            onQuickTogglesPicker = onQuickTogglesPicker,
            onDeletePage = onDeletePage,
            onAddPage = onAddPage,
            onPagesOverview = onPagesOverview,
            onEditHome = onEditHome,
            onDismiss = onDismissHome,
            onPickUpWidget = onPickUpWidget,
            onRemoveWidget = onRemoveWidget,
            onAddWidgetPicker = onAddWidgetPicker,
            onPickPhoto = onPickPhoto,
            onCurrentPageChange = onCurrentPageChange,
            installedApps = installedApps,
            gameArtwork = gameArtwork,
            driveModeUi = driveModeUi,
            jumpBackInGame = jumpBackInGame,
            jumpBackInRanked = jumpBackInRanked,
        )
    }
    // Fix round (Note 12): X's widget panel — the same
    // host in widget mode (focused widget's rows, size
    // and arrange; no home sections).
    if (xWidgetPanelOpen) {
        HomeLayoutMenuSheetHost(
            homeWidgets = homeWidgets,
            focusedHomeItem = widgetFocusedItem,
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
            onRetargetAchievement = onRetargetAchievement,
            onEditUpNext = onEditUpNext,
            onQuickTogglesPicker = onQuickTogglesPicker,
            onDeletePage = onDeletePage,
            onAddPage = onAddPage,
            onPagesOverview = onPagesOverview,
            onEditHome = onEditHome,
            onDismiss = onDismissWidget,
            onPickUpWidget = onPickUpWidget,
            onRemoveWidget = onRemoveWidget,
            onAddWidgetPicker = onAddWidgetPicker,
            onPickPhoto = onPickPhoto,
            onCurrentPageChange = onCurrentPageChange,
            widgetOptions = true,
            onRetargetHero = onRetargetHero,
            onChangePhoto = onChangePhoto,
            onOpenStatDetail = onOpenStatDetail,
            onCheckUpdates = onCheckUpdates,
            onLaunchGame = onLaunchGame,
            onOpenGameDetails = onOpenGameDetails,
            onEditGameArtwork = onEditGameArtwork,
            onLaunchApp = onLaunchApp,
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
    }
}

/**
 * Home refresh rebase sweep (Dec 19, 2026): the Y home-options /
 * widget-options sheet, hosted outside LauncherApp so its invoke
 * method stays under the JVM 64KB limit (the phase 5/6 rows
 * pushed it back over). Same extraction pattern as
 * [HomeDetailAndPlaylistSheets]: state in, callbacks out.
 *
 * Fix round (Dec 19, 2026, Note 12): one host, two doors.
 * [widgetOptions] true = the X panel for the focused widget
 * (its rows + size + arrange, no home sections); false = Y's
 * Home Options (Build / Layout / Pages, never item rows).
 */
@Composable
private fun HomeLayoutMenuSheetHost(
    homeWidgets: List<HomeWidget>,
    focusedHomeItem: com.overclocked.launcher.ui.components.FocusedHomeItem?,
    visibleGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    repository: LauncherRepository,
    homeLayoutMode: HomeLayoutMode,
    homeSheetLayout: (HomeLayoutMode) -> Unit,
    homePages: List<com.overclocked.launcher.data.HomePage>,
    currentHomePage: Int,
    homeSheetTileCounts: List<Int>,
    homeSheetSelectPage: (Int) -> Unit,
    homeSheetAddWidget: () -> Unit,
    homeBackground: com.overclocked.launcher.data.HomeBackground,
    solidTiles: Boolean,
    tileOpacity: Float,
    onRetargetAchievement: (HomeWidget) -> Unit,
    onEditUpNext: (HomeWidget) -> Unit,
    onQuickTogglesPicker: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onEditHome: () -> Unit,
    onDismiss: () -> Unit,
    onPickUpWidget: (HomeWidget) -> Unit,
    onRemoveWidget: (HomeWidget) -> Unit,
    onAddWidgetPicker: () -> Unit,
    onPickPhoto: () -> Unit,
    onCurrentPageChange: (Int) -> Unit,
    widgetOptions: Boolean = false,
    onRetargetHero: (HomeWidget) -> Unit = {},
    onChangePhoto: (HomeWidget) -> Unit = {},
    onOpenStatDetail: (String) -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onLaunchGame: (GameEntry) -> Unit = {},
    onOpenGameDetails: (GameEntry) -> Unit = {},
    onEditGameArtwork: (GameEntry) -> Unit = {},
    onLaunchApp: (String) -> Unit = {},
    favoriteGameIds: Set<String> = emptySet(),
    hiddenGameIds: Set<String> = emptySet(),
    favoriteAppPackages: Set<String> = emptySet(),
    driveModeCompact: Boolean = false,
    gamesWidgetStyle: com.overclocked.launcher.data.GamesWidgetStyle =
        com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART,
    installedApps: List<InstalledApp> = emptyList(),
    gameArtwork: Map<String, String> = emptyMap(),
    driveModeUi: com.overclocked.launcher.ui.components.DriveModeUi? = null,
    jumpBackInGame: GameEntry? = null,
    jumpBackInRanked: List<GameEntry> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinnedItems by repository.pinnedItems.collectAsState(initial = emptyList())
    val gameHeroArtwork by repository.gameHeroArtwork.collectAsState(initial = emptyMap())
    val gameIconArtwork by repository.gameIconArtwork.collectAsState(initial = emptyMap())
    val gameArtworkFit by repository.gameArtworkFit.collectAsState(initial = emptyMap())
    val statsStripVisible by repository.statsStripVisible.collectAsState(initial = true)
    val hiddenStats by repository.hiddenStats.collectAsState(initial = emptySet())
    val statSizes by repository.statSizes.collectAsState(initial = emptyMap())
    val statOrder by repository.statOrder.collectAsState(initial = listOf("storage", "games"))
    val batterySamples by repository.batterySamples.collectAsState(initial = emptyList())
    val driveModeVisible by repository.driveModeVisible.collectAsState(initial = true)
    val driveModeSize by repository.driveModeSize.collectAsState(initial = TileSize(1f, 64f))
    val driveModeAtTop by repository.driveModeAtTop.collectAsState(initial = false)
            // Round 2: same sheet as Y over a game/app; the band
            // carries the focused widget's own rows. Fix round:
            // widget rows exist only in the X panel — Y's Home
            // Options never carries item options.
            val focusedWidget = if (widgetOptions) {
                homeWidgets.firstOrNull { it.id == focusedHomeItem?.widgetId }
            } else null
            val widgetRows: List<com.overclocked.launcher.ui.components.CtxRow> =
                if (!widgetOptions) emptyList() else (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.ACHIEVEMENT_GAME
                }?.let { widget ->
                    // Phase 6: the per-game source row —
                    // achievements or this game's Rift
                    // milestones (target suffix). When the
                    // other source already sits on the page,
                    // the repository swaps the two
                    // placements' sources, so a change never
                    // duplicates.
                    val (gameId, milestones) = com.overclocked.launcher.data
                        .parseAchievementGameTarget(widget.target)
                    val face = com.overclocked.launcher.data
                        .achievementGameFace(widget.target)
                    val nextFace = when (face) {
                        null -> "icon"
                        "icon" -> "box"
                        "box" -> "hero"
                        else -> null
                    }
                    fun faceLabel(value: String?) = when (value) {
                        "icon" -> "Icon"
                        "box" -> "Box art"
                        "hero" -> "Hero + logo"
                        else -> "Auto"
                    }
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Trophy,
                            if (milestones) {
                                "Change milestones game"
                            } else {
                                "Change achievements game"
                            },
                            "Pick which game this widget tracks",
                            chevron = true
                        ) { onRetargetAchievement(widget) },
                        // Fix round (Note 22): the source is two
                        // explicit picks — Achievements in gold,
                        // Milestones in the accent — and the
                        // panel stays open so the widget beside
                        // it re-renders immediately.
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Trophy,
                            "Achievements",
                            "RetroAchievements · gold",
                            selected = !milestones,
                            tint = com.overclocked.launcher.ui.components.MenuSheetColors.Gold,
                            dismissOnClick = false
                        ) {
                            if (milestones) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id,
                                        com.overclocked.launcher.data
                                            .achievementGameTarget(gameId, false, face),
                                        widget.label
                                    )
                                }
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Flag,
                            "Milestones",
                            "Rift milestones · accent",
                            selected = milestones,
                            dismissOnClick = false
                        ) {
                            if (!milestones) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id,
                                        com.overclocked.launcher.data
                                            .achievementGameTarget(gameId, true, face),
                                        widget.label
                                    )
                                }
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                            "Face",
                            "Auto follows the tile size; a pick sticks",
                            monoValue = "${faceLabel(face)} → ${faceLabel(nextFace)}",
                            dismissOnClick = false
                        ) {
                            scope.launch {
                                repository.retargetHomeWidget(
                                    widget.id,
                                    com.overclocked.launcher.data
                                        .achievementGameTarget(gameId, milestones, nextFace),
                                    widget.label
                                )
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.TODAY_SESSION
                }?.let { widget ->
                    // 0.5.6: step the Today widget's daily goal
                    // (stored in its target, in minutes).
                    val goals = listOf(60, 120, 150, 180, 300)
                    val currentGoal = widget.target.toIntOrNull() ?: 150
                    val nextGoal = goals[(goals.indexOf(currentGoal) + 1).mod(goals.size)]
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Target,
                            "Today goal",
                            "Tap to step the daily goal up",
                            monoValue = "$currentGoal min → $nextGoal min",
                            dismissOnClick = false
                        ) {
                            scope.launch {
                                repository.retargetHomeWidget(
                                    widget.id, nextGoal.toString(), widget.label
                                )
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.RECENT_CAPTURES
                }?.let {
                    // 0.5.6: share / wallpaper actions for the
                    // latest capture. The lookup runs on tap
                    // (off the main thread) so the menu never
                    // waits on MediaStore.
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Share,
                            "Share latest capture",
                            "Send your newest shot"
                        ) {
                            scope.launch {
                                val latest = withContext(Dispatchers.IO) {
                                    com.overclocked.launcher.data.RecentCaptures
                                        .latest(context, 1).firstOrNull()
                                }
                                if (latest != null) {
                                    com.overclocked.launcher.data.RecentCaptures
                                        .shareCapture(context, latest)
                                } else {
                                    Toast.makeText(
                                        context,
                                        "No captures yet",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                            "Set latest shot as wallpaper",
                            "Behind the whole launcher"
                        ) {
                            scope.launch {
                                val shot = withContext(Dispatchers.IO) {
                                    com.overclocked.launcher.data.RecentCaptures
                                        .latest(context, 20)
                                        .firstOrNull { c -> !c.isVideo }
                                }
                                val done = shot != null &&
                                    com.overclocked.launcher.data.RecentCaptures
                                        .setWallpaper(context, shot)
                                Toast.makeText(
                                    context,
                                    when {
                                        shot == null -> "No screenshots yet"
                                        done -> "Wallpaper set"
                                        else -> "Could not set wallpaper"
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.UP_NEXT
                }?.let { widget ->
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.ListIcon,
                            "Edit queue",
                            "Reorder what is up next",
                            chevron = true
                        ) { onEditUpNext(widget) }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.PICK_FOR_ME
                }?.let { widget ->
                    // 0.5.6: the pick's pool mode (stored as the
                    // target's "|unplayed" suffix) and a menu
                    // reroll.
                    val (pickId, unplayedOnly) =
                        com.overclocked.launcher.ui.components.parsePickTarget(widget.target)
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Pad,
                            "Only unplayed games",
                            "Keep the pick to the backlog",
                            toggle = unplayedOnly,
                            dismissOnClick = false
                        ) {
                            scope.launch {
                                repository.retargetHomeWidget(
                                    widget.id,
                                    com.overclocked.launcher.ui.components
                                        .pickTarget(
                                            pickId, !unplayedOnly,
                                            com.overclocked.launcher.ui.components
                                                .pickFace(widget.target)
                                        ),
                                    widget.label
                                )
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Shuffle,
                            "Reroll pick",
                            "Roll a different game",
                            dismissOnClick = false
                        ) {
                            val drawn = com.overclocked.launcher.ui.components.pickForMeGame(
                                visibleGames, playtime, unplayedOnly,
                                excludeId = pickId,
                                random = kotlin.random.Random.Default
                            )
                            if (drawn != null) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id,
                                        com.overclocked.launcher.ui.components
                                            .pickTarget(
                                                drawn.id, unplayedOnly,
                                                com.overclocked.launcher.ui.components
                                                    .pickFace(widget.target)
                                            ),
                                        widget.label
                                    )
                                }
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.CLOCK
                }?.let { widget ->
                    // Home refresh: the Clock's X option as a row.
                    val twelveHour = widget.target == "12h"
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Clock,
                            "12-hour clock",
                            if (twelveHour) "Showing 12-hour time" else "Showing 24-hour time",
                            toggle = twelveHour,
                            dismissOnClick = false
                        ) {
                            scope.launch {
                                repository.retargetHomeWidget(
                                    widget.id,
                                    if (twelveHour) "" else "12h",
                                    widget.label
                                )
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.THERMALS
                }?.let { widget ->
                    val fahrenheit = widget.target == "F"
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Thermometer,
                            "Fahrenheit",
                            if (fahrenheit) "Showing °F" else "Showing °C",
                            toggle = fahrenheit,
                            dismissOnClick = false
                        ) {
                            scope.launch {
                                repository.retargetHomeWidget(
                                    widget.id,
                                    if (fahrenheit) "" else "F",
                                    widget.label
                                )
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.RA_NEXT_UNLOCK
                }?.let { widget ->
                    // Home refresh (Dec 19, 2026): the Next
                    // unlock source — achievements (default)
                    // or Rift milestones, stored in the
                    // widget target like the Clock's "12h".
                    val milestones =
                        widget.target == com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
                    // Fix round (Note 22): explicit source
                    // picks, gold vs accent, panel stays open.
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Trophy,
                            "Achievements",
                            "RetroAchievements · gold",
                            selected = !milestones,
                            tint = com.overclocked.launcher.ui.components.MenuSheetColors.Gold,
                            dismissOnClick = false
                        ) {
                            if (milestones) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id, "", widget.label
                                    )
                                }
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Flag,
                            "Milestones",
                            "Rift milestones · accent",
                            selected = milestones,
                            dismissOnClick = false
                        ) {
                            if (!milestones) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id,
                                        com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET,
                                        widget.label
                                    )
                                }
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        it.type == HomeWidgetType.ACHIEVEMENT_POINTS
                }?.let { widget ->
                    // Phase 6: the points source —
                    // RetroAchievements points (default) or
                    // Rift points, stored in the widget
                    // target ("rift") like the Next unlock
                    // source. Large always shows both. When
                    // the other source already sits on the
                    // page, the repository swaps the two
                    // placements' sources.
                    val rift = com.overclocked.launcher.data
                        .pointsRiftSource(widget.target)
                    // Fix round (Note 22): explicit source
                    // picks, gold vs accent, panel stays open.
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Trophy,
                            "Achievements",
                            "RetroAchievements points · gold",
                            selected = !rift,
                            tint = com.overclocked.launcher.ui.components.MenuSheetColors.Gold,
                            dismissOnClick = false
                        ) {
                            if (rift) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id, "", "Achievement points"
                                    )
                                }
                            }
                        },
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Flag,
                            "Rift points",
                            "Rift · accent",
                            selected = rift,
                            dismissOnClick = false
                        ) {
                            if (!rift) {
                                scope.launch {
                                    repository.retargetHomeWidget(
                                        widget.id,
                                        com.overclocked.launcher.data.POINTS_RIFT_TARGET,
                                        "Rift points"
                                    )
                                }
                            }
                        }
                    )
                } ?: emptyList()) + (homeWidgets.firstOrNull {
                    it.id == focusedHomeItem?.widgetId &&
                        (it.type == HomeWidgetType.QUICK_TOGGLES ||
                            it.type == HomeWidgetType.QUICK_SETTINGS)
                }?.let {
                    listOf(
                        com.overclocked.launcher.ui.components.CtxRow(
                            com.overclocked.launcher.controlcenter.CcIcons.Swap,
                            "Choose toggles",
                            "Pick which switches this widget shows",
                            chevron = true
                        ) { onQuickTogglesPicker() }
                    )
                } ?: emptyList()) + (focusedWidget?.let { widget ->
                    // Fix round (Notes 12/22): the rest of the
                    // per-widget X rows — every tile type gets
                    // its own options here, beside Size and
                    // Arrange below.
                    when (widget.type) {
                        HomeWidgetType.JUMP_BACK_IN -> {
                            val game = focusedHomeItem?.gameId?.let { id ->
                                visibleGames.firstOrNull { it.id == id }
                            } ?: visibleGames
                                .filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
                                .maxByOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
                            if (game == null) emptyList() else listOf(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Play,
                                    "Resume",
                                    "Jump back into ${game.title}",
                                    chevron = true
                                ) { onLaunchGame(game) },
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Info,
                                    "Game details",
                                    "The full ${game.title} page",
                                    chevron = true
                                ) { onOpenGameDetails(game) },
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Pencil,
                                    "Edit artwork",
                                    "Box, hero and logo art",
                                    chevron = true
                                ) { onEditGameArtwork(game) },
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Star,
                                    "Favorite",
                                    if (game.id in favoriteGameIds) "On your Favorites shelf" else "Add it to Favorites",
                                    toggle = game.id in favoriteGameIds,
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.setGameFavorite(
                                            game.id, game.id !in favoriteGameIds
                                        )
                                    }
                                },
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.EyeOff,
                                    "Hide",
                                    if (game.id in hiddenGameIds) "Hidden from Home" else "Off Home, still in the library",
                                    toggle = game.id in hiddenGameIds,
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.setGameHidden(
                                            game.id, game.id !in hiddenGameIds
                                        )
                                    }
                                }
                            )
                        }
                        HomeWidgetType.FAVORITES -> buildList {
                            val game = focusedHomeItem?.gameId?.let { id ->
                                visibleGames.firstOrNull { it.id == id }
                            }
                            val pkg = focusedHomeItem?.appPackage
                                ?.removePrefix("pinned:")
                            if (game != null) {
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.Play,
                                        "Open",
                                        game.title,
                                        chevron = true
                                    ) { onLaunchGame(game) }
                                )
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.Info,
                                        "Game details",
                                        "The full ${game.title} page",
                                        chevron = true
                                    ) { onOpenGameDetails(game) }
                                )
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.Star,
                                        "Favorite",
                                        "On your Favorites shelf",
                                        toggle = true,
                                        dismissOnClick = false
                                    ) {
                                        scope.launch {
                                            repository.setGameFavorite(game.id, false)
                                        }
                                    }
                                )
                            } else if (pkg != null) {
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.Play,
                                        "Open app",
                                        pkg,
                                        chevron = true
                                    ) { onLaunchApp(pkg) }
                                )
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.Star,
                                        "Favorite",
                                        "On your Favorites shelf",
                                        toggle = true,
                                        dismissOnClick = false
                                    ) {
                                        scope.launch {
                                            repository.setAppFavorite(pkg, false)
                                        }
                                    }
                                )
                            }
                            val face = when (widget.target) {
                                "box" -> "Box art"
                                "hero" -> "Hero + logo"
                                else -> "Auto"
                            }
                            val nextTarget = when (widget.target) {
                                "box" -> "hero"
                                "hero" -> ""
                                else -> "box"
                            }
                            val nextFace = when (nextTarget) {
                                "box" -> "Box art"
                                "hero" -> "Hero + logo"
                                else -> "Auto"
                            }
                            add(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                                    "Face",
                                    "Auto follows the chip size; a pick sticks",
                                    monoValue = "$face → $nextFace",
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.retargetHomeWidget(
                                            widget.id, nextTarget, widget.label
                                        )
                                    }
                                }
                            )
                        }
                        HomeWidgetType.HERO -> listOf(
                            com.overclocked.launcher.ui.components.CtxRow(
                                com.overclocked.launcher.controlcenter.CcIcons.Pad,
                                "Change game",
                                "Point the hero at another game",
                                chevron = true
                            ) { onRetargetHero(widget) }
                        )
                        HomeWidgetType.PLAYTIME -> {
                            val autoScroll = widget.target != "noscroll"
                            listOf(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Bars,
                                    "Auto-scroll",
                                    if (autoScroll) "The leaderboard cycles on its own" else "The leaderboard holds still",
                                    toggle = autoScroll,
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.retargetHomeWidget(
                                            widget.id,
                                            if (autoScroll) "noscroll" else "",
                                            widget.label
                                        )
                                    }
                                }
                            )
                        }
                        HomeWidgetType.UP_NEXT -> {
                            val autoScroll = com.overclocked.launcher.ui.components
                                .upNextAutoScroll(widget.target)
                            listOf(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.ListIcon,
                                    "Auto-scroll",
                                    if (autoScroll) "The queue drifts on its own" else "The queue holds still",
                                    toggle = autoScroll,
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.retargetHomeWidget(
                                            widget.id,
                                            com.overclocked.launcher.ui.components
                                                .upNextTarget(
                                                    com.overclocked.launcher.ui.components
                                                        .parseUpNextTarget(widget.target),
                                                    !autoScroll
                                                ),
                                            widget.label
                                        )
                                    }
                                }
                            )
                        }
                        HomeWidgetType.PHOTO -> {
                            val fit = widget.target.endsWith("|fit")
                            listOf(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                                    "Change photo",
                                    "Pick a different picture",
                                    chevron = true
                                ) { onChangePhoto(widget) },
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Layers,
                                    "Fit whole photo",
                                    if (fit) "The whole photo is visible" else "Fills the tile, cropped",
                                    toggle = fit,
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.retargetHomeWidget(
                                            widget.id,
                                            widget.target.removeSuffix("|fit") +
                                                if (fit) "" else "|fit",
                                            widget.label
                                        )
                                    }
                                }
                            )
                        }
                        HomeWidgetType.DRIVE_MODES -> listOf(
                            com.overclocked.launcher.ui.components.CtxRow(
                                com.overclocked.launcher.controlcenter.CcIcons.Bolt,
                                "Compact",
                                if (driveModeCompact) "Modes only" else "Modes and status",
                                toggle = driveModeCompact,
                                dismissOnClick = false
                            ) {
                                scope.launch {
                                    repository.setDriveModeCompact(!driveModeCompact)
                                }
                            }
                        )
                        HomeWidgetType.STAT -> buildList {
                            add(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.Info,
                                    "Open details",
                                    "The full ${widget.label} view",
                                    chevron = true
                                ) { onOpenStatDetail(widget.target) }
                            )
                            if (widget.target == "games") {
                                val nextStyle = when (gamesWidgetStyle) {
                                    com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART ->
                                        com.overclocked.launcher.data.GamesWidgetStyle.HERO
                                    com.overclocked.launcher.data.GamesWidgetStyle.HERO ->
                                        com.overclocked.launcher.data.GamesWidgetStyle.COLLAGE
                                    else -> com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART
                                }
                                add(
                                    com.overclocked.launcher.ui.components.CtxRow(
                                        com.overclocked.launcher.controlcenter.CcIcons.GridIcon,
                                        "Style",
                                        "How the library rolls by",
                                        monoValue = "${gamesWidgetStyle.label} → ${nextStyle.label}",
                                        dismissOnClick = false
                                    ) {
                                        scope.launch {
                                            repository.setGamesWidgetStyle(nextStyle)
                                        }
                                    }
                                )
                            }
                        }
                        HomeWidgetType.STORAGE -> listOf(
                            com.overclocked.launcher.ui.components.CtxRow(
                                com.overclocked.launcher.controlcenter.CcIcons.Info,
                                "Open details",
                                "The full storage view",
                                chevron = true
                            ) { onOpenStatDetail("storage") }
                        )
                        HomeWidgetType.BATTERY_FORECAST -> listOf(
                            com.overclocked.launcher.ui.components.CtxRow(
                                com.overclocked.launcher.controlcenter.CcIcons.Info,
                                "Open details",
                                "The full battery view",
                                chevron = true
                            ) { onOpenStatDetail("battery") }
                        )
                        HomeWidgetType.UPDATES -> listOf(
                            com.overclocked.launcher.ui.components.CtxRow(
                                com.overclocked.launcher.controlcenter.CcIcons.Refresh,
                                "Check for updates",
                                "Ask now instead of waiting",
                                chevron = true
                            ) { onCheckUpdates() }
                        )
                        HomeWidgetType.PICK_FOR_ME -> {
                            val (pickId, unplayedOnly) =
                                com.overclocked.launcher.ui.components
                                    .parsePickTarget(widget.target)
                            val face = com.overclocked.launcher.ui.components
                                .pickFace(widget.target)
                            val nextFace = when (face) {
                                null -> "icon"
                                "icon" -> "box"
                                "box" -> "hero"
                                else -> null
                            }
                            fun faceLabel(value: String?) = when (value) {
                                "icon" -> "Icon"
                                "box" -> "Box art"
                                "hero" -> "Hero + logo"
                                else -> "Auto"
                            }
                            listOf(
                                com.overclocked.launcher.ui.components.CtxRow(
                                    com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                                    "Face",
                                    "Auto follows the tile size; a pick sticks",
                                    monoValue = "${faceLabel(face)} → ${faceLabel(nextFace)}",
                                    dismissOnClick = false
                                ) {
                                    scope.launch {
                                        repository.retargetHomeWidget(
                                            widget.id,
                                            com.overclocked.launcher.ui.components
                                                .pickTarget(pickId, unplayedOnly, nextFace),
                                            widget.label
                                        )
                                    }
                                }
                            )
                        }
                        else -> emptyList()
                    }
                } ?: emptyList())
            val isWidgetSheet = focusedWidget != null
            val widgetTitle = when (focusedWidget?.type) {
                HomeWidgetType.ACHIEVEMENT_GAME ->
                    if (com.overclocked.launcher.data
                            .parseAchievementGameTarget(focusedWidget?.target ?: "").second
                    ) "Milestones" else "Achievements"
                HomeWidgetType.ACHIEVEMENT_POINTS ->
                    if (com.overclocked.launcher.data
                            .pointsRiftSource(focusedWidget?.target ?: "")
                    ) "Rift points" else "Achievement points"
                HomeWidgetType.PLAYTIME -> "Most Played"
                HomeWidgetType.DRIVE_MODES -> "Cluster Tune"
                HomeWidgetType.JUMP_BACK_IN -> "Jump back in"
                HomeWidgetType.FAVORITES -> "Favorites"
                HomeWidgetType.STAT -> when (focusedWidget?.target) {
                    "games" -> "All games"
                    "storage" -> "Storage"
                    "battery" -> "Battery"
                    else -> focusedWidget?.label ?: "Widget"
                }
                HomeWidgetType.TODAY_SESSION -> "Today"
                HomeWidgetType.RECENT_CAPTURES -> "Captures"
                HomeWidgetType.UP_NEXT -> "Up next"
                HomeWidgetType.PICK_FOR_ME -> "Pick for me"
                HomeWidgetType.RA_NEXT_UNLOCK -> "Next unlock"
                else -> focusedWidget?.label ?: "Widget"
            }
            com.overclocked.launcher.ui.components.HomeMenuSheet(
                contextualWhere = if (widgetRows.isNotEmpty()) "Options" else null,
                contextualTitle = when (focusedWidget?.type) {
                    HomeWidgetType.ACHIEVEMENT_GAME ->
                        if (com.overclocked.launcher.data
                                .parseAchievementGameTarget(focusedWidget?.target ?: "").second
                        ) {
                            "Milestones widget"
                        } else {
                            "Achievements widget"
                        }
                    HomeWidgetType.TODAY_SESSION -> "Today widget"
                    HomeWidgetType.RECENT_CAPTURES -> "Captures widget"
                    HomeWidgetType.UP_NEXT -> "Up next widget"
                    HomeWidgetType.PICK_FOR_ME -> "Random pick widget"
                    HomeWidgetType.RA_NEXT_UNLOCK -> "Next unlock widget"
                    else -> focusedWidget?.label
                },
                contextualRows = widgetRows,
                layoutMode = homeLayoutMode,
                onLayoutModeSelected = homeSheetLayout,
                pages = homePages,
                currentPage = currentHomePage,
                tileCounts = homeSheetTileCounts,
                onSelectPage = homeSheetSelectPage,
                onDeletePage = onDeletePage,
                onAddPage = onAddPage,
                onPagesOverview = onPagesOverview,
                onAddWidget = homeSheetAddWidget,
                onEditHome = onEditHome,
                onDismiss = onDismiss,
                headerKicker = if (isWidgetSheet) "$widgetTitle · Options" else "Home options",
                headerTitle = if (isWidgetSheet) widgetTitle else "Home",
                headerSub = if (isWidgetSheet && focusedWidget != null) {
                    "Widget · " +
                        com.overclocked.launcher.ui.components
                            .homeSizeClassLabel(focusedWidget.type) +
                        " · Page ${focusedWidget.page + 1}"
                } else {
                    "Page ${currentHomePage + 1} of ${homePages.size.coerceAtLeast(1)}" +
                        " · ${homeSheetTileCounts.getOrElse(currentHomePage) { 0 }} tiles"
                },
                headerThumb = {
                    androidx.compose.material3.Icon(
                        when (focusedWidget?.type) {
                            HomeWidgetType.CLOCK -> com.overclocked.launcher.controlcenter.CcIcons.Clock
                            HomeWidgetType.THERMALS -> com.overclocked.launcher.controlcenter.CcIcons.Thermometer
                            HomeWidgetType.PLAYTIME -> com.overclocked.launcher.controlcenter.CcIcons.Pad
                            HomeWidgetType.TODAY_SESSION -> com.overclocked.launcher.controlcenter.CcIcons.Target
                            HomeWidgetType.UP_NEXT -> com.overclocked.launcher.controlcenter.CcIcons.ListIcon
                            HomeWidgetType.PICK_FOR_ME -> com.overclocked.launcher.controlcenter.CcIcons.Dice
                            HomeWidgetType.RECENT_CAPTURES -> com.overclocked.launcher.controlcenter.CcIcons.Cam
                            HomeWidgetType.BATTERY_FORECAST -> com.overclocked.launcher.controlcenter.CcIcons.Battery
                            HomeWidgetType.STORAGE -> com.overclocked.launcher.controlcenter.CcIcons.Disk
                            HomeWidgetType.UPDATES -> com.overclocked.launcher.controlcenter.CcIcons.Refresh
                            HomeWidgetType.FREE_THIS_WEEK -> com.overclocked.launcher.controlcenter.CcIcons.Gift
                            HomeWidgetType.ACHIEVEMENT_POINTS,
                            HomeWidgetType.ACHIEVEMENT_GAME,
                            HomeWidgetType.RA_NEXT_UNLOCK -> com.overclocked.launcher.controlcenter.CcIcons.Trophy
                            HomeWidgetType.DRIVE_MODES -> com.overclocked.launcher.controlcenter.CcIcons.Bolt
                            HomeWidgetType.PHOTO -> com.overclocked.launcher.controlcenter.CcIcons.ImageIcon
                            HomeWidgetType.STAT -> com.overclocked.launcher.controlcenter.CcIcons.GridIcon
                            else -> com.overclocked.launcher.controlcenter.CcIcons.Home
                        },
                        contentDescription = null,
                        tint = LocalAccentColor.current.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                },
                showHomeSections = !isWidgetSheet,
                sizeLabel = "Size",
                sizeOptions = focusedWidget?.let {
                    com.overclocked.launcher.ui.components.homeSizeOptionsForWidget(it)
                },
                sizeSelectedIndex = focusedWidget?.let {
                    com.overclocked.launcher.ui.components.homeSizeIndexFor(it, com.overclocked.launcher.ui.components.LocalHomeCellDp.current)
                } ?: 1,
                onSizeSelected = focusedWidget?.let { widget ->
                    val menuCellDp = com.overclocked.launcher.ui.components.LocalHomeCellDp.current
                    { index: Int ->
                        scope.launch {
                            repository.resizeHomeWidget(
                                widget.id,
                                com.overclocked.launcher.ui.components
                                    .homeSizePreset(widget.type, index, menuCellDp)
                            )
                        }
                    }
                },
                arrangeLabel = "Arrange",
                arrangeRows = if (isWidgetSheet && focusedWidget != null) listOf(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Swap,
                        "Move widget",
                        "Pick it up and place it",
                        chevron = true
                    ) { onPickUpWidget(focusedWidget) },
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Trash,
                        "Remove widget",
                        "You can add it back from the picker",
                        danger = true
                    ) { onRemoveWidget(focusedWidget) }
                ) else emptyList(),
                moveToPageCurrent = focusedWidget?.page,
                onMoveToPage = focusedWidget?.let { widget ->
                    { page: Int ->
                        scope.launch {
                            repository.moveHomeWidgetToPage(widget.id, page)
                        }
                        onCurrentPageChange(page)
                    }
                },
                addRows = if (!isWidgetSheet) listOf(
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.Pad,
                        "Add app or game",
                        "Pin something to Home",
                        chevron = true
                    ) { onAddWidgetPicker() },
                    com.overclocked.launcher.ui.components.CtxRow(
                        com.overclocked.launcher.controlcenter.CcIcons.ImageIcon,
                        "Add picture",
                        "A photo tile on Home",
                        chevron = true
                    ) { onPickPhoto() }
                ) else emptyList(),
                wallpaperLabel = when {
                    homeBackground.gifUri != null -> "Live wallpaper"
                    homeBackground.customImageUri != null -> "Custom image"
                    else -> homeBackground.builtIn.label
                },
                onWallpaper = onAddWidgetPicker,
                tileTransparencyIndex = when {
                    solidTiles -> 0
                    tileOpacity < 0.7f -> 2
                    else -> 1
                },
                onTileTransparency = { index: Int ->
                    scope.launch {
                        when (index) {
                            0 -> repository.setSolidTiles(true)
                            2 -> {
                                repository.setSolidTiles(false)
                                repository.setTileOpacity(0.45f)
                            }
                            else -> {
                                repository.setSolidTiles(false)
                                repository.setTileOpacity(1f)
                            }
                        }
                    }
                },
                wideLayout = true,
                homeBackground = homeBackground,
                homeGridPreview = { transparency, layout, page ->
                    val solid = transparency == 0
                    val alpha = when (transparency) {
                        2 -> 0.45f
                        else -> 1f
                    }
                    val continuous = layout == com.overclocked.launcher.data.HomeLayoutMode.SCROLL_RIGHT
                    val canvasCols = HOME_GRID_COLUMNS * (homePages.size + 1)
                    val pageWidgets = if (continuous) {
                        homeWidgets.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                    } else {
                        homeWidgets.filter { it.page == page }
                    }
                    val pagePinned = if (continuous) {
                        pinnedItems.map { it.copy(gridCol = it.page * HOME_GRID_COLUMNS + it.gridCol.coerceAtLeast(0)) }
                    } else {
                        pinnedItems.filter { it.page == page }
                    }
                    val previewDrive = driveModeUi ?: com.overclocked.launcher.ui.components.DriveModeUi(
                        status = com.overclocked.launcher.clustertune.ClusterTune.Status.Unavailable(null),
                        currentMode = com.overclocked.launcher.clustertune.ClusterTune.DriveMode.BALANCED,
                        applying = false,
                        note = "",
                        showInstallAction = false,
                        showOpenAction = false,
                        onApply = {},
                        onOpenClusterTune = {},
                        onInstallClusterTune = {},
                    )
                    val config = androidx.compose.ui.platform.LocalConfiguration.current
                    val metrics = com.overclocked.launcher.data.homeGridMetrics(
                        viewportWidthDp = config.screenWidthDp.toFloat(),
                        viewportHeightDp = config.screenHeightDp.toFloat(),
                        statsStripVisible = statsStripVisible,
                        statSizes = statSizes,
                        hiddenStats = hiddenStats,
                        statOrder = statOrder,
                        driveModeVisible = driveModeVisible,
                        driveModeAtTop = driveModeAtTop,
                        driveModeSize = driveModeSize,
                        bottomClearanceDp = 0f,
                        dockHidden = true,
                        fixedHeight = layout != com.overclocked.launcher.data.HomeLayoutMode.SCROLL_DOWN,
                    )
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.overclocked.launcher.ui.theme.LocalSolidTiles provides solid,
                        com.overclocked.launcher.ui.theme.LocalTileAlpha provides alpha,
                    ) {
                        com.overclocked.launcher.ui.screens.UnifiedHomeScreen(
                            games = visibleGames,
                            pinnedItems = pagePinned,
                            widgets = pageWidgets,
                            apps = installedApps,
                            playtime = playtime,
                            jumpBackInGame = jumpBackInGame,
                            jumpBackInRanked = jumpBackInRanked,
                            driveModeUi = previewDrive,
                            statsStripVisible = statsStripVisible && (continuous || page == 0),
                            hiddenStats = hiddenStats,
                            statSizes = statSizes,
                            statOrder = statOrder,
                            batterySamples = batterySamples,
                            driveModeCompact = driveModeCompact,
                            driveModeVisible = driveModeVisible && (continuous || page == 0),
                            driveModeSize = driveModeSize,
                            driveModeAtTop = driveModeAtTop,
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {},
                            dockHidden = true,
                            verticalScrollEnabled = layout == com.overclocked.launcher.data.HomeLayoutMode.SCROLL_DOWN,
                            gridColumns = if (continuous) canvasCols else HOME_GRID_COLUMNS,
                            canvasWidth = if (continuous) {
                                (metrics.horizontalPaddingDp + canvasCols * metrics.cellWidthDp).dp
                            } else {
                                null
                            },
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            gameIconArtwork = gameIconArtwork,
                            gameArtworkFit = gameArtworkFit,
                        )
                    }
                },
            )
}

/**
 * Re-pick which game an achievements/milestones widget shows,
 * hosted outside LauncherApp (64KB invoke limit).
 */
@Composable
private fun AchievementRetargetDialogHost(
    widget: HomeWidget,
    visibleGames: List<GameEntry>,
    repository: LauncherRepository,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
            // Phase 6: the dialog keeps the widget's source
            // — picking a game rewrites only the game id in
            // the target. The milestones source tracks any
            // game (per-game milestones need no RA set), so
            // its list is the whole library; achievements
            // keep the RA-games list.
            val (currentGameId, milestonesSource) = com.overclocked.launcher.data
                .parseAchievementGameTarget(widget.target)
            val pickGames = if (milestonesSource) {
                visibleGames
            } else {
                visibleGames.filter {
                    com.overclocked.launcher.data.RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system)
                }
            }
            AlertDialog(
                onDismissRequest = { onDismiss() },
                title = {
                    Text(
                        if (milestonesSource) "Milestones game" else "Achievements game",
                        style = OverclockedTypography.titleLarge,
                        color = OverclockedColors.TextPrimary
                    )
                },
                text = {
                    Column(modifier = Modifier.heightIn(max = 400.dp)) {
                        Text(
                            if (milestonesSource) {
                                "Which game should this widget show milestones for?"
                            } else {
                                "Which game should this widget show achievements for?"
                            },
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn {
                            items(pickGames, key = { it.id }) { game ->
                                Text(
                                    game.title,
                                    style = OverclockedTypography.bodyLarge,
                                    color = if (game.id == currentGameId) accent
                                    else OverclockedColors.TextPrimary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            scope.launch {
                                                repository.retargetHomeWidget(
                                                    widget.id,
                                                    com.overclocked.launcher.data
                                                        .achievementGameTarget(
                                                            game.id, milestonesSource,
                                                            com.overclocked.launcher.data
                                                                .achievementGameFace(widget.target)
                                                        ),
                                                    game.title
                                                )
                                            }
                                            onDismiss()
                                        }
                                        .padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onDismiss() }) {
                        Text("Cancel", color = OverclockedColors.TextMuted)
                    }
                },
                containerColor = com.overclocked.launcher.ui.components.SheetGlass,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                tonalElevation = 0.dp
            )
}

/**
 * Edit the Up Next queue, hosted outside LauncherApp (64KB
 * invoke limit). Done saves the queue to the widget target.
 */
@Composable
private fun UpNextEditDialogHost(
    widget: HomeWidget,
    visibleGames: List<GameEntry>,
    repository: LauncherRepository,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
            var selectedIds by remember(widget.id) {
                mutableStateOf(
                    com.overclocked.launcher.ui.components
                        .parseUpNextTarget(widget.target)
                )
            }
            AlertDialog(
                onDismissRequest = { onDismiss() },
                title = {
                    Text(
                        "Up next queue",
                        style = OverclockedTypography.titleLarge,
                        color = OverclockedColors.TextPrimary
                    )
                },
                text = {
                    Column(modifier = Modifier.heightIn(max = 400.dp)) {
                        Text(
                            "Pin up to ${com.overclocked.launcher.ui.components.UP_NEXT_MAX_GAMES} games — ${selectedIds.size}/${com.overclocked.launcher.ui.components.UP_NEXT_MAX_GAMES} pinned. Tap to pin or unpin.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn {
                            items(visibleGames, key = { it.id }) { game ->
                                val queuePos = selectedIds.indexOf(game.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedIds = when {
                                                queuePos >= 0 -> selectedIds - game.id
                                                selectedIds.size >= com.overclocked.launcher.ui.components.UP_NEXT_MAX_GAMES -> selectedIds
                                                else -> selectedIds + game.id
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        game.title,
                                        style = OverclockedTypography.bodyLarge,
                                        color = if (queuePos >= 0) accent
                                        else OverclockedColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (queuePos >= 0) {
                                        Text(
                                            "${queuePos + 1}",
                                            style = OverclockedTypography.bodyLarge,
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            repository.retargetHomeWidget(
                                widget.id,
                                com.overclocked.launcher.ui.components
                                    .upNextTarget(
                                        selectedIds,
                                        com.overclocked.launcher.ui.components
                                            .upNextAutoScroll(widget.target)
                                    ),
                                widget.label
                            )
                        }
                        onDismiss()
                    }) {
                        Text("Done", color = accent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onDismiss() }) {
                        Text("Cancel", color = OverclockedColors.TextMuted)
                    }
                },
                containerColor = com.overclocked.launcher.ui.components.SheetGlass,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                tonalElevation = 0.dp
            )
}


/**
 * Home refresh (Dec 19, 2026): the A-on-widget detail panel
 * and the add-to-playlist picker, hosted outside LauncherApp
 * so its invoke method stays under the JVM 64KB limit.
 * "Open full view" runs the widget's old tap target; X routes
 * to the widget options sheet (via [onWidgetOptions]).
 */
@Composable
private fun HomeDetailAndPlaylistSheets(
    detailWidgetId: String?,
    homeWidgets: List<HomeWidget>,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    batterySamples: List<BatterySample>,
    updateState: AppUpdate.UpdateState,
    // Home refresh (Dec 19, 2026): the shared milestone
    // evaluation, for the Next unlock detail's milestones
    // source.
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    onDismissDetail: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenStatDetail: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenAchievements: () -> Unit,
    onRequestMediaPermission: () -> Unit,
    onEditUpNext: (HomeWidget) -> Unit,
    onWidgetOptions: (HomeWidget) -> Unit,
    playlistPickerGame: GameEntry?,
    playlists: List<Playlist>,
    onPickPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismissPlaylist: () -> Unit,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    wallpaperPath: String? = null,
    gameSessions: List<com.overclocked.launcher.data.FinishedPlaySession> = emptyList(),
    onOpenGamesLibrary: (com.overclocked.launcher.ui.components.LibraryNav) -> Unit = { onOpenStatDetail("games") },
    hideDetail: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    detailWidgetId?.takeIf { !hideDetail }?.let { detailId ->
        homeWidgets.firstOrNull { it.id == detailId }?.let { widget ->
            com.overclocked.launcher.ui.components.HomeWidgetDetailSheet(
                widget = widget,
                games = games,
                apps = apps,
                playtime = playtime,
                batterySamples = batterySamples,
                updateState = updateState,
                milestoneStates = milestoneStates,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                wallpaperPath = wallpaperPath,
                gameSessions = gameSessions,
                onOpenGamesLibrary = onOpenGamesLibrary,
                onOpenFullView = {
                    if (widget.type != HomeWidgetType.STAT || widget.target != "games") {
                        if (widget.type != HomeWidgetType.BATTERY_FORECAST) onDismissDetail()
                    }
                    when (widget.type) {
                        HomeWidgetType.PLAYTIME,
                        HomeWidgetType.TODAY_SESSION -> onOpenLibrary()
                        HomeWidgetType.THERMALS -> context.startActivity(
                            android.content.Intent(
                                context,
                                com.overclocked.launcher.controlcenter
                                    .ControlCenterActivity::class.java
                            )
                        )
                        HomeWidgetType.STAT ->
                            onOpenStatDetail(widget.target.ifBlank { "games" })
                        HomeWidgetType.STORAGE -> onOpenStatDetail("storage")
                        HomeWidgetType.BATTERY_FORECAST -> onOpenStatDetail("battery")
                        HomeWidgetType.UPDATES -> onCheckUpdates()
                        HomeWidgetType.ACHIEVEMENT_POINTS ->
                            // Phase 6: the Rift-points source's
                            // full view is the library (its
                            // Milestones tab), like the Next
                            // unlock milestones source.
                            if (com.overclocked.launcher.data
                                    .pointsRiftSource(widget.target)
                            ) {
                                onOpenLibrary()
                            } else {
                                onOpenAchievements()
                            }
                        HomeWidgetType.RA_NEXT_UNLOCK ->
                            // Milestones source: the full view is
                            // the library (its Milestones tab);
                            // achievements keep the Achievements
                            // tab route.
                            if (widget.target == com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
                            ) {
                                onOpenLibrary()
                            } else {
                                onOpenAchievements()
                            }
                        HomeWidgetType.RECENT_CAPTURES -> scope.launch {
                            if (!com.overclocked.launcher.data.Permissions
                                    .hasMediaAccess(context)
                            ) {
                                onRequestMediaPermission()
                            } else {
                                val latest = withContext(Dispatchers.IO) {
                                    com.overclocked.launcher.data.RecentCaptures
                                        .latest(context, 1).firstOrNull()
                                }
                                if (latest != null) {
                                    com.overclocked.launcher.data.RecentCaptures
                                        .openCapture(context, latest)
                                }
                            }
                        }
                        HomeWidgetType.UP_NEXT -> onEditUpNext(widget)
                        HomeWidgetType.FREE_THIS_WEEK -> scope.launch {
                            val state = withContext(Dispatchers.IO) {
                                com.overclocked.launcher.data.FreeThisWeek.load(context)
                            }
                            if (state.issueUrl.isNotBlank()) {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(state.issueUrl)
                                        )
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }
                },
                onWidgetOptions = { onWidgetOptions(widget) },
                onDismiss = onDismissDetail,
            )
        }
    }
    playlistPickerGame?.let { game ->
        com.overclocked.launcher.ui.components.HomePlaylistPickerSheet(
            gameTitle = game.title,
            gameId = game.id,
            playlists = playlists,
            onPick = onPickPlaylist,
            onCreate = onCreatePlaylist,
            onDismiss = onDismissPlaylist
        )
    }
}

/** What a Y context menu was opened over (v0.2.3, bug 48). */
internal sealed interface XMenuTarget {
    data class Game(val game: GameEntry) : XMenuTarget
    data class App(val packageName: String) : XMenuTarget
}

/** v0.4.0: DroidDeck package ids (current first, then known older / variant ids). */
internal val DROIDDECK_PACKAGES = listOf("com.droiddeck.launcher", "com.droiddeck.launcher.mali", "com.droiddeck", "com.droiddeck.app")

/**
 * Build 36: the rows of the look menu for a pinned Android app. Same three looks as a pinned
 * game (box cover, hero image, logo), plus Change art (SteamGridDB) and a reset per art type.
 * Pure so a test can check it.
 */
internal fun appLookMenuRows(
    current: com.overclocked.launcher.data.GameHomeLook,
    slotPaths: Map<com.overclocked.launcher.data.ArtworkSlot, String?>,
    onLook: (com.overclocked.launcher.data.GameHomeLook) -> Unit,
    onChangeArt: () -> Unit,
    onReset: (com.overclocked.launcher.data.ArtworkSlot) -> Unit,
): List<com.overclocked.launcher.ui.components.YMenuRow> {
    val icons = androidx.compose.material.icons.Icons.Filled
    val looks = com.overclocked.launcher.data.GameHomeLook.entries.map { look ->
        val slot = when (look) {
            com.overclocked.launcher.data.GameHomeLook.AUTO,
            com.overclocked.launcher.data.GameHomeLook.COVER -> com.overclocked.launcher.data.ArtworkSlot.ICON
            com.overclocked.launcher.data.GameHomeLook.HERO -> com.overclocked.launcher.data.ArtworkSlot.HERO
            com.overclocked.launcher.data.GameHomeLook.LOGO -> com.overclocked.launcher.data.ArtworkSlot.LOGO
        }
        com.overclocked.launcher.ui.components.YMenuRow(
            look.label + if (slotPaths[slot] == null) " (no art yet)" else "",
            if (look == current) icons.Star else icons.Edit,
            badge = if (look == current) "On" else null
        ) { onLook(look) }
    }
    val change = com.overclocked.launcher.ui.components.YMenuRow("Change icon (SteamGridDB)", icons.Edit) { onChangeArt() }
    val resets = listOf(
        com.overclocked.launcher.data.ArtworkSlot.ICON to "Reset icon and box cover",
        com.overclocked.launcher.data.ArtworkSlot.HERO to "Reset hero image",
        com.overclocked.launcher.data.ArtworkSlot.LOGO to "Reset logo",
    ).filter { slotPaths[it.first] != null }.map { (slot, label) ->
        com.overclocked.launcher.ui.components.YMenuRow(label, icons.Close) { onReset(slot) }
    }
    return looks + change + resets
}

private data class CrossPageCarry(
    val widgetId: String? = null,
    val pinnedPackage: String? = null,
    val originPage: Int,
    val page: Int,
    val col: Int,
    val row: Int,
    val autoCreatedPageIndex: Int? = null,
    val committed: Boolean = false
)

