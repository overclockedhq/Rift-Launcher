package com.overclocked.launcher.controlcenter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * In-game Discord overlay: a small bubble in the bottom-right corner over
 * a game, and a compact call panel opened from that bubble. Uses the same
 * "Display over other apps" grant as the Control Center. The window is
 * wrap-content so the rest of the game stays touchable.
 */
class DiscordCallOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val vms = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vms

    private var view: ComposeView? = null
    private var state by mutableStateOf(DiscordOverlayState())
    private var panelOpen by mutableStateOf(false)
    private var focusIndex by mutableIntStateOf(0)
    private var selectedFriendId by mutableStateOf<String?>(null)
    private var choiceIndex by mutableIntStateOf(0)
    private var accent by mutableStateOf(Color(0xFFE05C5C))

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        DiscordCallOverlay.bind { event -> handlePanelKey(event) }
        lifecycle.coroutineScope.launch {
            val host = OverlayRuntime.host(this@DiscordCallOverlayService)
            if (!host.shouldDrawOverlay(this@DiscordCallOverlayService) ||
                !Settings.canDrawOverlays(this@DiscordCallOverlayService)
            ) {
                stopSelf()
                return@launch
            }
            launch {
                host.accentArgb.collect { accent = Color(it) }
            }
            host.discordOverlayState.collect { next ->
                state = next
                if (!next.visible) {
                    closePanel()
                    removeWindow()
                    stopSelf()
                    return@collect
                }
                if (view == null) show() else refreshWindow()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        DiscordCallOverlay.bind(null)
        removeWindow()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        vms.clear()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun show() {
        if (view != null) return
        val wm = getSystemService(WindowManager::class.java)
        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@DiscordCallOverlayService)
            setViewTreeSavedStateRegistryOwner(this@DiscordCallOverlayService)
            setViewTreeViewModelStoreOwner(this@DiscordCallOverlayService)
            setContent {
                OverlayRuntime.host(this@DiscordCallOverlayService).ProvideChrome(
                    CcControllerType.XBOX_360,
                ) {
                    DiscordCallOverlayContent(
                        state = state,
                        panelOpen = panelOpen,
                        focusIndex = focusIndex,
                        choiceIndex = choiceIndex,
                        accent = accent,
                        onBubbleTap = { togglePanel() },
                        onMute = { OverlayRuntime.host(this@DiscordCallOverlayService).discordToggleMute() },
                        onDeafen = { OverlayRuntime.host(this@DiscordCallOverlayService).discordToggleDeafen() },
                        onLeave = { OverlayRuntime.host(this@DiscordCallOverlayService).discordLeave() },
                        onAnswer = { OverlayRuntime.host(this@DiscordCallOverlayService).discordAnswer() },
                        onDecline = { OverlayRuntime.host(this@DiscordCallOverlayService).discordDecline() },
                        selectedFriendId = selectedFriendId,
                        onSelectFriend = { id ->
                            selectedFriendId = if (selectedFriendId == id) null else id
                            choiceIndex = 0
                        },
                        onCallFriendOnRift = { OverlayRuntime.host(this@DiscordCallOverlayService).discordCallFriendOnRift(it) },
                        onCallFriendInDiscord = { OverlayRuntime.host(this@DiscordCallOverlayService).discordCallFriendInDiscord(it) },
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dp(12)
            y = dp(12)
            title = "RiftDiscordOverlay"
        }
        val ok = runCatching { wm.addView(cv, params) }.isSuccess
        if (!ok) {
            runCatching { cv.disposeComposition() }
            stopSelf()
            return
        }
        view = cv
        ensureResumed()
    }

    private fun refreshWindow() {
        val v = view ?: return
        runCatching { getSystemService(WindowManager::class.java).updateViewLayout(v, v.layoutParams) }
    }

    private fun togglePanel() {
        if (panelOpen) closePanel() else openPanel()
    }

    private fun openPanel() {
        panelOpen = true
        focusIndex = 0
        selectedFriendId = null
        choiceIndex = 0
        DiscordCallOverlay.panelOpen = true
    }

    private fun closePanel() {
        panelOpen = false
        selectedFriendId = null
        DiscordCallOverlay.panelOpen = false
    }

    private fun handlePanelKey(event: KeyEvent): Boolean {
        if (!panelOpen) return false
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) {
            return event.keyCode in CONSUMED_KEYS
        }
        val host = OverlayRuntime.host(this)
        val maxFocus = maxFocusIndex()
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                if (selectedFriendId != null) selectedFriendId = null else closePanel()
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (selectedFriendId != null) choiceIndex = 0
                else focusIndex = (focusIndex - 1).coerceAtLeast(0)
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (selectedFriendId != null) choiceIndex = 1
                else focusIndex = (focusIndex + 1).coerceAtMost(maxFocus)
            }
            KeyEvent.KEYCODE_DPAD_UP -> focusIndex = (focusIndex - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_DOWN -> focusIndex = (focusIndex + 1).coerceAtMost(maxFocus)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> activateFocused(host)
            else -> return false
        }
        return true
    }

    private fun activateFocused(host: OverlayHost) {
        if (state.ringingIn) {
            if (focusIndex == 0) host.discordAnswer() else host.discordDecline()
            return
        }
        when (focusIndex) {
            0 -> if (state.canMute) host.discordToggleMute()
            1 -> if (state.canDeafen) host.discordToggleDeafen()
            2 -> if (state.canLeave) host.discordLeave()
            else -> {
                val friend = state.friends.getOrNull(focusIndex - 3) ?: return
                if (selectedFriendId != friend.id) {
                    selectedFriendId = friend.id
                    choiceIndex = 0
                    return
                }
                if (choiceIndex == 0) host.discordCallFriendOnRift(friend.id)
                else host.discordCallFriendInDiscord(friend.id)
            }
        }
    }

    private fun maxFocusIndex(): Int =
        if (state.ringingIn) 1 else 2 + state.friends.take(4).size

    private fun removeWindow() {
        val v = view ?: return
        view = null
        runCatching { getSystemService(WindowManager::class.java).removeView(v) }
        runCatching { v.disposeComposition() }
    }

    private fun ensureResumed() {
        if (registry.currentState == Lifecycle.State.CREATED) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (registry.currentState == Lifecycle.State.STARTED) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    private fun notification(): Notification {
        val host = OverlayRuntime.host(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Discord overlay", NotificationManager.IMPORTANCE_MIN),
        )
        val launch = PendingIntent.getActivity(
            this,
            0,
            Intent(this, host.launchActivityClass()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(host.notificationIcon())
            .setContentTitle("Discord overlay")
            .setContentText("Call controls over the game")
            .setContentIntent(launch)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val CHANNEL = "rift_discord_overlay"
        private const val NOTIFICATION_ID = 0x51F7D15C
        private val CONSUMED_KEYS = setOf(
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
        )

        @Volatile private var instance: DiscordCallOverlayService? = null
        @Volatile private var appContext: Context? = null
        private val main = Handler(Looper.getMainLooper())

        fun syncSoon() {
            main.post {
                val ctx = instance?.applicationContext ?: appContext ?: return@post
                sync(ctx)
            }
        }

        fun sync(context: Context) {
            val app = context.applicationContext
            appContext = app
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                val host = OverlayRuntime.host(app)
                val visible = runCatching { host.discordOverlayState.first().visible }.getOrDefault(false)
                val i = Intent(app, DiscordCallOverlayService::class.java)
                if (visible && host.shouldDrawOverlay(app) && Settings.canDrawOverlays(app)) {
                    runCatching { app.startForegroundService(i) }
                } else {
                    app.stopService(i)
                }
            }
        }
    }
}
