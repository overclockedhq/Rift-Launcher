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
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.getValue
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
import com.overclocked.launcher.MainActivity
import com.overclocked.launcher.data.LauncherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Floating metrics overlay (v0.4.2, MangoHud-style): a slim pill with
 * live CPU/GPU temp + load, FPS, battery, RAM and power draw, drawn over
 * any app with TYPE_APPLICATION_OVERLAY — or a Steam Deck-style bar
 * across the top edge. A foreground service (specialUse) keeps it alive;
 * the pill is draggable from anywhere on its body, lockable, sized by
 * preset (Small / Normal / Large), and follows the launcher's accent
 * color. Both styles share an Opaque/Transparent background setting.
 * Metric selection, position, size, style and lock state persist in the
 * control-center DataStore ([CcConfig]), so the overlay reappears where
 * the user left it.
 *
 * Reuses [LiveStats] — no duplicate metric readers. FPS comes from
 * SurfaceFlinger layer timestamps for the foreground app (the warm
 * [FpsSampler] cache only covers Rift's own UI); with no real source
 * the pill shows "—" rather than the panel refresh rate.
 */
class MetricsOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val vms = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vms

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repo get() = CcRepository(applicationContext)
    private var liveStats: LiveStats? = null
    private var view: ComposeView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var statsJob: Job? = null
    private var configJob: Job? = null
    private var accentJob: Job? = null

    private var stats by mutableStateOf(CcStats())
    private var metrics by mutableStateOf(OverlayMetric.Defaults)
    private var accent by mutableStateOf(Color(CORAL_ARGB))
    private var scale by mutableStateOf(1f)
    private var locked by mutableStateOf(false)
    private var style by mutableStateOf(OverlayStyle.PILL)
    private var transparent by mutableStateOf(false)
    private var alignment by mutableStateOf(OverlayAlignment.LEFT)
    private var posX by mutableStateOf(0)
    private var posY by mutableStateOf(0)

    private val density: Float get() = resources.displayMetrics.density
    private fun dpToPx(dp: Int) = (dp * density).roundToInt()
    private fun pxToDp(px: Int) = (px / density).roundToInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        FpsSampler.start()
        liveStats = LiveStats(this)
        scope.launch {
            val cfg = runCatching { repo.config.first() }.getOrNull() ?: CcConfig()
            if (!cfg.overlayOn || !Settings.canDrawOverlays(this@MetricsOverlayService)) {
                stopSelf()
                return@launch
            }
            posX = dpToPx(cfg.overlayX)
            posY = dpToPx(cfg.overlayY)
            scale = cfg.overlayPillSizeEnum.scale
            locked = cfg.overlayLocked
            style = cfg.overlayStyleEnum
            transparent = cfg.overlayBackgroundEnum == OverlayBackground.TRANSPARENT
            alignment = cfg.overlayAlignmentEnum
            metrics = cfg.overlayMetricList.ifEmpty { OverlayMetric.Defaults }
            clampPos()
            if (!show()) { stopSelf(); return@launch }
            running = true
            startSampling()
            configJob = scope.launch {
                repo.config.collect { c ->
                    if (!c.overlayOn) { stopSelf(); return@collect }
                    metrics = c.overlayMetricList.ifEmpty { OverlayMetric.Defaults }
                    scale = c.overlayPillSizeEnum.scale
                    locked = c.overlayLocked
                    transparent = c.overlayBackgroundEnum == OverlayBackground.TRANSPARENT
                    alignment = c.overlayAlignmentEnum
                    val newStyle = c.overlayStyleEnum
                    if (newStyle != style) {
                        // Style change: the window itself changes shape
                        // (pill ↔ top bar), so rebuild it from the saved config.
                        style = newStyle
                        posX = dpToPx(c.overlayX)
                        posY = dpToPx(c.overlayY)
                        removeWindow()
                        if (!show()) { stopSelf(); return@collect }
                    }
                }
            }
            accentJob = scope.launch {
                LauncherRepository(applicationContext).accentArgbOrNull.collect { argb ->
                    accent = Color(argb ?: CORAL_ARGB)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Setup happens in onCreate; a restart after a process kill
        // re-runs onCreate, so there is nothing to redo here.
        return START_STICKY
    }

    private fun show(): Boolean {
        val wm = getSystemService(WindowManager::class.java)
        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@MetricsOverlayService)
            setViewTreeSavedStateRegistryOwner(this@MetricsOverlayService)
            setViewTreeViewModelStoreOwner(this@MetricsOverlayService)
            setContent {
                if (style == OverlayStyle.TOP_BAR) {
                    MetricsOverlayTopBar(
                        stats = stats,
                        metrics = metrics,
                        accent = accent,
                        transparent = transparent,
                        alignment = alignment,
                    )
                } else {
                    MetricsOverlayPill(
                        stats = stats,
                        metrics = metrics,
                        accent = accent,
                        scale = scale,
                        locked = locked,
                        transparent = transparent,
                        onDrag = { dx, dy -> moveBy(dx, dy) },
                        onDragEnd = { persistPosition() },
                        onLockToggle = { toggleLock() },
                    )
                }
            }
        }
        // The top bar is pinned to the top edge, full width; the pill floats at its saved position.
        val isBar = style == OverlayStyle.TOP_BAR
        val params = WindowManager.LayoutParams(
            if (isBar) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (isBar) 0 else posX
            y = if (isBar) 0 else posY
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = "RiftMetricsOverlay"
        }
        val ok = runCatching { wm.addView(cv, params) }.isSuccess
        if (!ok) {
            Log.w(TAG, "could not add the overlay window")
            runCatching { cv.disposeComposition() }
            return false
        }
        view = cv
        lp = params
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        return true
    }

    private fun startSampling() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                val s = withContext(Dispatchers.IO) { runCatching { liveStats?.sample() }.getOrNull() }
                if (s != null) stats = s
                delay(1000)
            }
        }
    }

    /** Drag: move the window live, clamp so at least half stays on screen. */
    private fun moveBy(dx: Float, dy: Float) {
        posX += dx.roundToInt()
        posY += dy.roundToInt()
        clampPos()
        val v = view ?: return
        val p = lp ?: return
        p.x = posX
        p.y = posY
        runCatching { getSystemService(WindowManager::class.java).updateViewLayout(v, p) }
    }

    private fun clampPos() {
        val dm = resources.displayMetrics
        val w = view?.width?.takeIf { it > 0 } ?: 200
        val h = view?.height?.takeIf { it > 0 } ?: 100
        posX = posX.coerceIn(0, (dm.widthPixels - w / 2).coerceAtLeast(0))
        posY = posY.coerceIn(0, (dm.heightPixels - h / 2).coerceAtLeast(0))
    }

    private fun persistPosition() {
        val x = pxToDp(posX)
        val y = pxToDp(posY)
        scope.launch { runCatching { repo.update { it.copy(overlayX = x, overlayY = y) } } }
    }

    /** Remove the overlay window (keeps the service + sampling alive). */
    private fun removeWindow() {
        view?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        view?.let { runCatching { it.disposeComposition() } }
        view = null
        lp = null
    }

    private fun toggleLock() {
        locked = !locked
        val l = locked
        scope.launch { runCatching { repo.update { it.copy(overlayLocked = l) } } }
    }

    override fun onDestroy() {
        statsJob?.cancel()
        configJob?.cancel()
        accentJob?.cancel()
        removeWindow()
        running = false
        scope.cancel()
        runCatching {
            if (registry.currentState != Lifecycle.State.DESTROYED) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
        runCatching { vms.clear() }
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Metrics overlay", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.overclocked.launcher.R.drawable.ic_launcher_foreground)
            .setContentTitle("Metrics overlay")
            .setContentText("Showing live metrics over other apps.")
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val TAG = "MetricsOverlay"
        private const val CHANNEL = "rift_metrics_overlay"
        private const val NOTIFICATION_ID = 4205
        /** Coral red #E05C5C — the launcher's accent when none is stored. */
        private const val CORAL_ARGB: Int = 0xFFE05C5C.toInt()

        @Volatile
        var running: Boolean = false
            private set

        fun sync(context: Context, on: Boolean) {
            val i = Intent(context, MetricsOverlayService::class.java)
            if (on && Settings.canDrawOverlays(context)) {
                runCatching { context.startForegroundService(i) }
            } else {
                context.stopService(i)
            }
        }

        /** Bring the service in line with the saved toggle (home open / boot). */
        fun syncFromConfig(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                val on = runCatching {
                    CcRepository(context.applicationContext).config.first().overlayOn
                }.getOrDefault(false)
                sync(context, on)
            }
        }
    }
}
