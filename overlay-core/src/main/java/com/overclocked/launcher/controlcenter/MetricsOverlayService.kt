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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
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
 *
 * 0.5.7: this service is also the system-wide toast host. Chris's
 * call: the Blade First toast pops over whatever is foreground —
 * a game, a browser, a video — not just inside Rift. The toast
 * window is a second TYPE_APPLICATION_OVERLAY window in this same
 * service, sharing the one "Display over other apps" grant the
 * Control Center already asks for (no second permission flow).
 * It is display-only (NOT_FOCUSABLE + NOT_TOUCHABLE) so it can
 * never steal input from the foreground app, it exists only
 * while a toast is showing, and it renders only while Rift
 * itself is backgrounded — Rift's own window hosts the toast
 * (with A/B) whenever Rift is foreground. The service stays
 * alive while either the metrics pill or overlay toasts are
 * enabled; [running] keeps meaning "the metrics window is
 * showing" for the Control Center tile. While toasts are
 * enabled the service also runs the two background loops that
 * feed over-game toasts: a 30 s milestone tick that projects
 * the running session (so a 100-hour milestone fires mid-game,
 * not on exit) and the update-alerts poll on its own floor.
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

    // 0.5.7 toast overlay: its own window + loops, independent of
    // the metrics pill's window and sampling.
    private var toastView: ComposeView? = null
    private var toastJob: Job? = null
    private var toastConfigJob: Job? = null
    private var tickJob: Job? = null
    private var pollJob: Job? = null
    private var metricsOn = false
    private var toastOn = false

    private var stats by mutableStateOf(CcStats())
    private var metrics by mutableStateOf(OverlayMetric.Defaults)
    private var accent by mutableStateOf(Color(CORAL_ARGB))
    private var scale by mutableStateOf(1f)
    private var locked by mutableStateOf(false)
    private var style by mutableStateOf(OverlayStyle.PILL)
    private var transparent by mutableStateOf(false)
    private var opacity by mutableStateOf(1f)
    private var alignment by mutableStateOf(OverlayAlignment.LEFT)
    /** Top bar HUD text size (fraction of the default; 1 = current default = max). */
    private var topBarScale by mutableStateOf(1f)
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
            val host = OverlayRuntime.host(applicationContext)
            if (!host.shouldDrawOverlay(this@MetricsOverlayService)) {
                stopSelf()
                return@launch
            }
            toastOn = runCatching { host.toastOverlayEnabled.first() }.getOrDefault(false)
            metricsOn = cfg.overlayOn
            if ((!metricsOn && !toastOn) || !Settings.canDrawOverlays(this@MetricsOverlayService)) {
                stopSelf()
                return@launch
            }
            posX = dpToPx(cfg.overlayX)
            posY = dpToPx(cfg.overlayY)
            scale = cfg.overlayPillSizeEnum.scale
            locked = cfg.overlayLocked
            style = cfg.overlayStyleEnum
            transparent = cfg.overlayBackgroundEnum == OverlayBackground.TRANSPARENT
            opacity = cfg.overlayOpacityValue
            alignment = cfg.overlayAlignmentEnum
            topBarScale = cfg.overlayTopBarScaleValue
            metrics = cfg.overlayMetricList.ifEmpty { OverlayMetric.Defaults }
            clampPos()
            if (metricsOn) {
                if (!show()) {
                    // The metrics window could not be added; the
                    // toast host may still be wanted on its own.
                    if (!toastOn) { stopSelf(); return@launch }
                    metricsOn = false
                } else {
                    startSampling()
                }
            }
            configJob = scope.launch {
                repo.config.collect { c ->
                    metricsOn = c.overlayOn
                    if (!c.overlayOn) {
                        // Metrics off: drop the pill only. The
                        // service lives on while toasts are on.
                        removeWindow()
                        statsJob?.cancel()
                        if (!toastOn) stopSelf()
                        return@collect
                    }
                    metrics = c.overlayMetricList.ifEmpty { OverlayMetric.Defaults }
                    scale = c.overlayPillSizeEnum.scale
                    locked = c.overlayLocked
                    transparent = c.overlayBackgroundEnum == OverlayBackground.TRANSPARENT
                    opacity = c.overlayOpacityValue
                    alignment = c.overlayAlignmentEnum
                    topBarScale = c.overlayTopBarScaleValue
                    val newStyle = c.overlayStyleEnum
                    if (view == null) {
                        // Turned back on while the service stayed
                        // alive for toasts: rebuild the window.
                        style = newStyle
                        posX = dpToPx(c.overlayX)
                        posY = dpToPx(c.overlayY)
                        if (show()) startSampling()
                    } else if (newStyle != style) {
                        // Style change: the window itself changes shape
                        // (pill ↔ top bar), so rebuild it from the saved config.
                        style = newStyle
                        posX = dpToPx(c.overlayX)
                        posY = dpToPx(c.overlayY)
                        removeWindow()
                        if (!show() && !toastOn) { stopSelf(); return@collect }
                    }
                }
            }
            accentJob = scope.launch {
                host.accentArgbOrNull.collect { argb ->
                    accent = Color(argb ?: CORAL_ARGB)
                }
            }
            host.attachToastHost(this@MetricsOverlayService, scope, { on ->
                toastOn = on
                if (!on && !metricsOn) stopSelf()
            }, { metricsOn })
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Setup happens in onCreate; a restart after a process kill
        // re-runs onCreate, so there is nothing to redo here.
        return START_STICKY
    }

    /** Dec 16: tapping the live overlay (either style) opens the control center with its overlay options expanded. */
    private fun openOverlayOptions() {
        CcPanelState.requestOverlayOptions()
        if (ControlCenterOverlay.open(this)) return
        runCatching {
            startActivity(Intent(this, ControlCenterActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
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
                        opacity = opacity,
                        alignment = alignment,
                        textScale = topBarScale,
                        onTap = { openOverlayOptions() },
                    )
                } else {
                    MetricsOverlayPill(
                        stats = stats,
                        metrics = metrics,
                        accent = accent,
                        scale = scale,
                        locked = locked,
                        transparent = transparent,
                        opacity = opacity,
                        onDrag = { dx, dy -> moveBy(dx, dy) },
                        onDragEnd = { persistPosition() },
                        onLockToggle = { toggleLock() },
                        onTap = { openOverlayOptions() },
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
        running = true
        ensureResumed()
        return true
    }

    /** Drive the service lifecycle to RESUMED once (both windows share it). */
    private fun ensureResumed() {
        if (registry.currentState == Lifecycle.State.CREATED) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (registry.currentState == Lifecycle.State.STARTED) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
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

    /** Remove the metrics window (the service may live on for toasts). */
    private fun removeWindow() {
        view?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        view?.let { runCatching { it.disposeComposition() } }
        view = null
        lp = null
        running = false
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
        OverlayRuntime.host().detachToastHost()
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
                NotificationChannel(CHANNEL, "Rift overlay", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, OverlayRuntime.host().launchActivityClass())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(OverlayRuntime.host().notificationIcon())
            .setContentTitle("Rift overlay")
            .setContentText("Showing live metrics and toasts over other apps.")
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

        /**
         * True while the METRICS window is showing (the Control
         * Center tile reads this). The service itself may stay
         * alive with this false when only overlay toasts are on.
         */
        @Volatile
        var running: Boolean = false
            private set

        /**
         * Bring the service in line with both overlay features:
         * it runs while the metrics pill OR overlay toasts are
         * enabled (and the shared grant is held), and stops only
         * when both are off. [metricsOn] is the caller's fresh
         * metrics toggle; the toast toggle is read from its
         * store so either feature's toggle can call this.
         */
        fun sync(context: Context, metricsOn: Boolean) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                val host = OverlayRuntime.host(context.applicationContext)
                val toastOn = runCatching { host.toastOverlayEnabled.first() }.getOrDefault(false)
                val i = Intent(context, MetricsOverlayService::class.java)
                if (host.shouldDrawOverlay(context) && (metricsOn || toastOn) && Settings.canDrawOverlays(context)) {
                    runCatching { context.startForegroundService(i) }
                } else {
                    context.stopService(i)
                }
            }
        }

        /** Bring the service in line with the saved toggles (home open / boot). */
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
