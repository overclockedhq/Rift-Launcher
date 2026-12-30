package com.overclocked.launcher.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.overclocked.launcher.R
import com.overclocked.launcher.data.DualScreenPrefs
import com.overclocked.launcher.data.RiftThemeStore
import com.overclocked.launcher.ui.dual.DualSocialPanel
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalRiftTheme

/**
 * Keeps Discord chat and calls on the secondary display while a game is
 * in front on the top screen. The overlay window is touchable so typing
 * and call controls work. It is attached only to the bottom display.
 */
class DiscordBottomScreenService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val vms = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vms

    private var view: ComposeView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        startForeground(4210, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        DualScreenPrefs.init(this)
        if (!DualScreenPrefs.enabled.value || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        show()
        return START_STICKY
    }

    private fun show() {
        val display = secondaryDisplay() ?: run { stopSelf(); return }
        val displayContext = createDisplayContext(display)
        val wm = displayContext.getSystemService(WindowManager::class.java)
        view?.let { runCatching { wm.removeView(it) } }
        RiftThemeStore.init(this)
        val cv = ComposeView(displayContext).apply {
            setViewTreeLifecycleOwner(this@DiscordBottomScreenService)
            setViewTreeSavedStateRegistryOwner(this@DiscordBottomScreenService)
            setViewTreeViewModelStoreOwner(this@DiscordBottomScreenService)
            setContent {
                CompositionLocalProvider(
                    LocalAccentColor provides androidx.compose.ui.graphics.Color(0xFFE05C5C),
                    LocalRiftTheme provides RiftThemeStore.active.value,
                ) {
                    DualSocialPanel()
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.FILL
            title = "RiftDiscordBottom"
        }
        if (!runCatching { wm.addView(cv, params) }.isSuccess) {
            stopSelf()
            return
        }
        view = cv
    }

    private fun secondaryDisplay(): Display? {
        val dm = getSystemService(DisplayManager::class.java)
        return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
    }

    override fun onDestroy() {
        view?.let { v ->
            val display = secondaryDisplay()
            if (display != null) {
                runCatching { createDisplayContext(display).getSystemService(WindowManager::class.java).removeView(v) }
            }
            runCatching { v.disposeComposition() }
        }
        view = null
        runCatching { registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Rift Discord", NotificationManager.IMPORTANCE_MIN))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_logo_discord)
            .setContentTitle("Rift Social")
            .setContentText("Nexus, Steam and Discord on the bottom screen.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CHANNEL = "rift_discord_bottom"
        const val ACTION_STOP = "com.overclocked.launcher.STOP_DISCORD_BOTTOM"

        fun start(context: Context) {
            DualScreenPrefs.init(context)
            if (!DualScreenPrefs.enabled.value) return
            if (DualScreenPrefs.bottomMode.value != com.overclocked.launcher.data.DualBottomMode.DISCORD) return
            val i = Intent(context, DiscordBottomScreenService::class.java)
            runCatching { context.startForegroundService(i) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, DiscordBottomScreenService::class.java)) }
        }
    }
}
