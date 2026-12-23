package com.overclocked.launcher.controlcenter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Optional system-wide edge handle (SYSTEM_ALERT_WINDOW): a thin pink grip on
 * the panel's edge over any app; swipe in from it to open the control center (taps never open it).
 */
class EdgeHandleService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var view: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        scope.launch {
            val cfg = CcRepository(applicationContext).config.first()
            if (!OverlayRuntime.host(applicationContext).shouldDrawOverlay(this@EdgeHandleService) ||
                !cfg.edgeHandle || !Settings.canDrawOverlays(this@EdgeHandleService)
            ) { stopSelf(); return@launch }
            show(cfg)
        }
        return START_STICKY
    }

    private fun show(cfg: CcConfig) {
        val wm = getSystemService(WindowManager::class.java)
        view?.let { runCatching { wm.removeView(it) } }
        val d = resources.displayMetrics.density
        val right = cfg.panelSide == PanelSide.RIGHT
        // v0.3.3: the handle follows the launcher accent, not the old saved panel color.
        val accent = runCatching {
            kotlinx.coroutines.runBlocking { OverlayRuntime.host(applicationContext).accentArgb.first() }
        }.getOrElse { cfg.accent.toInt() }
        val v = object : View(this) {
            private val p = handlePaint.apply { color = accent; setShadowLayer(8 * d, 0f, 0f, accent) }
            // Swipe-only (Dec 16): track the down point; open only once the finger
            // travels inward past the threshold, mostly perpendicular to the edge.
            // A tap, a short move or a wrong-direction move never opens the panel.
            private var downX = 0f
            private var downY = 0f
            private var fired = false
            private val openDist = maxOf(18 * d, android.view.ViewConfiguration.get(context).scaledTouchSlop.toFloat())
            override fun onDraw(c: Canvas) {
                val w = 5 * d
                val x = if (right) width - w - 3 * d else 3 * d
                val h = 64 * d
                c.drawRoundRect(RectF(x, (height - h) / 2, x + w, (height + h) / 2), w, w, p)
            }
            override fun onTouchEvent(e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; fired = false }
                    MotionEvent.ACTION_MOVE -> if (!fired) {
                        val inward = if (right) downX - e.rawX else e.rawX - downX
                        val dy = abs(e.rawY - downY)
                        if (inward >= openDist && inward > 1.2f * dy) { fired = true; openPanel() }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> fired = false
                }
                return true
            }
        }
        v.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        // Keep Android's edge back gesture from winning the swipe: exclude the whole
        // handle from system gestures (its height stays under the 200dp cap).
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            v.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                view.systemGestureExclusionRects = listOf(android.graphics.Rect(0, 0, view.width, view.height))
            }
        }
        val lp = WindowManager.LayoutParams(
            (34 * d).toInt(), (196 * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = (if (right) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL }
        handleAlpha = cfg.handleAlpha.coerceIn(0f, 1f)
        v.alpha = handleAlpha
        runCatching { wm.addView(v, lp); view = v }
        // v0.4.0 (31): live handle visibility from Settings > Control Panel. View
        // alpha only changes drawing; the strip keeps taking touches at 0%.
        alphaJob?.cancel()
        alphaJob = scope.launch {
            CcRepository(applicationContext).config.collect { c ->
                handleAlpha = c.handleAlpha.coerceIn(0f, 1f)
                if (!CcPanelState.open.value) view?.alpha = handleAlpha
            }
        }
        // v0.4.0: fold the handle into the panel while it is open (slide out
        // toward the edge + fade, untouchable), and bring it back on close.
        foldJob?.cancel()
        foldJob = scope.launch {
            CcPanelState.open.collect { open ->
                val hv = view ?: return@collect
                hv.animate().cancel()
                hv.animate()
                    .alpha(if (open) 0f else handleAlpha)
                    .translationX(if (open) (if (right) 1 else -1) * 16 * d else 0f)
                    .setDuration(if (open) 160 else 220)
                    .start()
                runCatching {
                    lp.flags = if (open) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    wm.updateViewLayout(hv, lp)
                }
            }
        }
        // v0.3.4: follow the launcher accent live, not just at start.
        accentJob?.cancel()
        accentJob = scope.launch {
            OverlayRuntime.host(applicationContext).accentArgb.collect { a ->
                handlePaint.color = a
                handlePaint.setShadowLayer(8 * d, 0f, 0f, a)
                view?.invalidate()
            }
        }
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var accentJob: kotlinx.coroutines.Job? = null
    private var foldJob: kotlinx.coroutines.Job? = null
    private var alphaJob: kotlinx.coroutines.Job? = null
    @Volatile private var handleAlpha = 1f

    private fun openPanel() {
        // v0.4.0 (32): overlay window first (game stays resumed); the Activity is only a fallback.
        if (ControlCenterOverlay.open(this)) return
        runCatching {
            startActivity(Intent(this, ControlCenterActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
    }

    override fun onDestroy() {
        view?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        view = null
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Control center edge handle", NotificationManager.IMPORTANCE_MIN))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(OverlayRuntime.host().notificationIcon())
            .setContentTitle("Control center edge handle")
            .setContentText("Swipe in from the edge over any app.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val CHANNEL = "cc_edge_handle"
        private const val NOTIFICATION_ID = 4204

        fun sync(context: Context, on: Boolean) {
            val i = Intent(context, EdgeHandleService::class.java)
            if (on && OverlayRuntime.host(context).shouldDrawOverlay(context) && Settings.canDrawOverlays(context)) runCatching { context.startForegroundService(i) }
            else context.stopService(i)
        }
    }
}
