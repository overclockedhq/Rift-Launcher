package com.overclocked.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.overclocked.launcher.controlcenter.ControlCenterController
import com.overclocked.launcher.controlcenter.DualBottomControlCenterHost
import com.overclocked.launcher.controlcenter.OverlayRuntime

/**
 * Dual-screen handhelds: show the same compact Control Center the launcher
 * puts on the bottom display, as an overlay window so it stays available
 * while a game is in front.
 */
class OverlayBottomScreenService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val vms = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vms

    private var view: ComposeView? = null
    private var controller: ControlCenterController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        startForeground(4206, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!OverlayRuntime.host(this).shouldDrawOverlay(this) || !Settings.canDrawOverlays(this)) {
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
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate)
        val c = ControlCenterController(applicationContext, scope, {}, {})
        controller = c
        c.start()
        val cv = ComposeView(displayContext).apply {
            setViewTreeLifecycleOwner(this@OverlayBottomScreenService)
            setViewTreeSavedStateRegistryOwner(this@OverlayBottomScreenService)
            setViewTreeViewModelStoreOwner(this@OverlayBottomScreenService)
            setContent {
                OverlayRuntime.host().ProvideChrome(c.controllerType) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                        DualBottomControlCenterHost(c.ui, c, c)
                    }
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.FILL
            title = "RiftBottomControlCenter"
        }
        val ok = runCatching { wm.addView(cv, params) }.isSuccess
        if (!ok) {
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
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Rift overlay", NotificationManager.IMPORTANCE_MIN))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Rift Overlay")
            .setContentText("Control center on the bottom screen.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CHANNEL = "rift_overlay_bottom"
    }
}
