package com.overclocked.launcher.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.overclocked.launcher.data.ResumeMath
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * System overlay that carries the split-edge launch once the
 * task switch starts. Attached transparent at 0 ms, then given
 * the live scene at 260 ms so the app can come forward at 320 ms
 * underneath a continuous frame.
 */
object DiveVeilOverlay {
    private const val TAG = "DiveVeilOverlay"

    private var view: DiveVeilView? = null
    private var windowManager: WindowManager? = null

    val isShowing: Boolean get() = view != null

    fun show(context: Context, accentArgb: Int = 0xFFE05C5C.toInt(), transparent: Boolean = false): Boolean {
        if (view != null) {
            view?.accentArgb = accentArgb
            if (!transparent) view?.alpha = 1f
            return true
        }
        if (!Settings.canDrawOverlays(context)) {
            Log.d(TAG, "show skipped: overlay permission not granted")
            return false
        }
        return runCatching {
            val appContext = context.applicationContext
            val wm = appContext.getSystemService(WindowManager::class.java) ?: return false
            val veil = DiveVeilView(appContext, accentArgb)
            veil.alpha = if (transparent) 0f else 1f
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                title = "RiftDiveVeil"
            }
            wm.addView(veil, params)
            windowManager = wm
            view = veil
            Log.d(TAG, "show veil=overlay transparent=$transparent")
            true
        }.getOrElse {
            Log.w(TAG, "show failed, caller falls back to in-window veil: ${it.message}")
            view = null
            windowManager = null
            false
        }
    }

    fun presentLaunch(state: ResumeUiState, accentArgb: Int) {
        val veil = view ?: return
        veil.accentArgb = accentArgb
        veil.state = state
        veil.startedAt = SystemClock.uptimeMillis() - state.diveElapsedMs.toLong()
        veil.alpha = 1f
        veil.invalidate()
        veil.postInvalidateOnAnimation()
    }

    suspend fun awaitPresented() {
        val veil = view ?: return
        withTimeoutOrNull(120) {
            suspendCancellableCoroutine { cont ->
                veil.post { if (cont.isActive) cont.resume(Unit) }
            }
        }
        delay(16)
    }

    suspend fun fadeOutAndRemove(durationMs: Long = 230L) {
        val veil = view ?: return
        val start = SystemClock.uptimeMillis()
        while (true) {
            val t = ((SystemClock.uptimeMillis() - start).toFloat() / durationMs).coerceIn(0f, 1f)
            val eased = ResumeLaunch.Reveal.transform(t)
            veil.alpha = 1f - eased
            veil.invalidate()
            if (t >= 1f) break
            delay(8)
        }
        veil.alpha = 0f
        hide()
    }

    fun hide() {
        val veil = view ?: return
        view = null
        veil.alpha = 0f
        runCatching { windowManager?.removeView(veil) }
        windowManager = null
        Log.d(TAG, "hide veil removed")
    }
}

private class DiveVeilView(context: Context, accentArgb: Int) : View(context) {
    var accentArgb: Int = accentArgb
    var state: ResumeUiState? = null
    var startedAt: Long = 0L
    private val fill = Paint().apply { color = Color.BLACK }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val live = state
        if (live == null) {
            canvas.drawRect(0f, 0f, w, h, fill)
            return
        }
        val ms = if (startedAt > 0L) (SystemClock.uptimeMillis() - startedAt).toFloat() else live.diveElapsedMs
        live.diveElapsedMs = ms
        val palette = riftResumePalette(androidx.compose.ui.graphics.Color(accentArgb))
        val accent = palette.Energy
        val veil = veilColor(accent, 0.5f, 0.46f)
        fill.color = veil
        canvas.drawRect(0f, 0f, w, h, fill)
        if (ms < 620f) {
            val bounds = live.diveBounds
            if (bounds != null) {
                val ex = ResumeLaunch.phase(ms, 210f, 580f, ResumeLaunch.Expand)
                val left = bounds.left + (0f - bounds.left) * ex
                val top = bounds.top + (0f - bounds.top) * ex
                val right = bounds.right + (w - bounds.right) * ex
                val bottom = bounds.bottom + (h - bounds.bottom) * ex
                val art = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(180, 23, 21, 28)
                }
                canvas.drawRoundRect(RectF(left, top, right, bottom), 12f * (1f - ex), 12f * (1f - ex), art)
            }
        }
        if (ms >= 560f) {
            postInvalidateOnAnimation()
        } else {
            postInvalidateOnAnimation()
        }
    }

    private fun veilColor(accent: androidx.compose.ui.graphics.Color, x: Float, y: Float): Int {
        val mix = androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(0xFF151119), accent, 0.20f)
        return android.graphics.Color.argb(255, (mix.red * 255).toInt(), (mix.green * 255).toInt(), (mix.blue * 255).toInt())
    }
}
