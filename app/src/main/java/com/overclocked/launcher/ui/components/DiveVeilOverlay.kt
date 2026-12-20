package com.overclocked.launcher.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.overclocked.launcher.data.ResumeMath
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Dive veil as a system overlay window (Chris's design,
 * Dec 15): the veil lives in a TYPE_APPLICATION_OVERLAY
 * window above the app window layer, so Android's
 * task-switch slide plays UNDERNEATH it during a Rift
 * Resume bring-forward. The in-window dive veil cannot do
 * that — Rift's own window is the outgoing side of the
 * slide, so the incoming game composites over it and the
 * slide appears after the veil.
 *
 * Sequence (driven by MainActivity.startResumeDive): the
 * dive completes, [show] puts this veil up at full opacity
 * (the dive's dark end-state, crack motif held), the
 * bring-forward fires, the veil holds through the slide
 * plus a settle window, then [fadeOutAndRemove] fades it
 * out over the already-settled game.
 *
 * Permission: the same "Display over other apps" grant the
 * 0.5.7 toasts-over-apps and the Control Center overlay
 * already use ([Settings.canDrawOverlays]). Without it —
 * or if addView fails for any reason — [show] returns
 * false and the caller falls back to the in-window veil.
 *
 * Safety: every window operation is runCatching-guarded,
 * [hide] is idempotent, and the caller removes the veil on
 * every dive-clear path (hold release, cancel, regain
 * reset, activity destroy) with a hard hold cap besides,
 * so the veil can never stick over the game.
 */
object DiveVeilOverlay {
    private const val TAG = "DiveVeilOverlay"

    private var view: DiveVeilView? = null
    private var windowManager: WindowManager? = null

    val isShowing: Boolean get() = view != null

    /**
     * Add the veil window at full opacity. Main thread
     * only (WindowManager requirement). Returns false when
     * the overlay cannot be shown (no permission, addView
     * failure) so the caller can use the in-window veil.
     */
    fun show(context: Context, accentArgb: Int = 0xFFA855F7.toInt()): Boolean {
        if (view != null) return true
        if (!Settings.canDrawOverlays(context)) {
            Log.d(TAG, "show skipped: overlay permission not granted")
            return false
        }
        return runCatching {
            val appContext = context.applicationContext
            val wm = appContext.getSystemService(WindowManager::class.java)
                ?: return false
            val veil = DiveVeilView(appContext, accentArgb)
            // Full-screen, display-only: not focusable and
            // not touchable, so it never steals input from
            // the game coming forward underneath it — the
            // same flags the toast overlay window uses.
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
            Log.d(TAG, "show veil=overlay")
            true
        }.getOrElse {
            Log.w(TAG, "show failed, caller falls back to in-window veil: ${it.message}")
            view = null
            windowManager = null
            false
        }
    }

    /**
     * Suspend until the veil has had a chance to present
     * (posted frame + one frame interval), bounded so a
     * wedged window can never stall the bring-forward.
     */
    suspend fun awaitPresented() {
        val veil = view ?: return
        withTimeoutOrNull(120) {
            suspendCancellableCoroutine { cont ->
                veil.post { if (cont.isActive) cont.resume(Unit) }
            }
        }
        delay(16)
    }

    /** Fade the veil out over the settled game, then remove the window. */
    suspend fun fadeOutAndRemove(durationMs: Long = 180L) {
        val veil = view ?: return
        val steps = 12
        val stepMs = (durationMs / steps).coerceAtLeast(1L)
        for (i in steps downTo 0) {
            veil.alpha = i.toFloat() / steps
            if (i > 0) delay(stepMs)
        }
        hide()
    }

    /** Remove the veil window now. Idempotent; safe from any dive-clear path. */
    fun hide() {
        val veil = view ?: return
        view = null
        runCatching { windowManager?.removeView(veil) }
        windowManager = null
        Log.d(TAG, "hide veil removed")
    }
}

/**
 * The veil's drawing: opaque black (the dive's dark
 * end-state) with the tear's jagged ring and corner cracks
 * held at low energy, so the handoff reads as the dive
 * finishing rather than a blank black frame. Geometry
 * reuses [ResumeMath] (ring factors, crack lines) so the
 * motif matches the in-window dive.
 */
private class DiveVeilView(context: Context, accentArgb: Int) : View(context) {
    // The veil follows the accent like every other Resume
    // surface (see riftResumePalette): Energy paints the ring
    // and cracks, VoidFill the tear's fill.
    private val palette = riftResumePalette(androidx.compose.ui.graphics.Color(accentArgb))
    private val fillPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val voidPaint = Paint().apply {
        color = androidx.compose.ui.graphics.Color(
            palette.VoidFill.red, palette.VoidFill.green, palette.VoidFill.blue, 1f,
        ).let { Color.rgb((it.red * 255).toInt(), (it.green * 255).toInt(), (it.blue * 255).toInt()) }
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint().apply {
        color = Color.rgb(
            (palette.Energy.red * 255).toInt(),
            (palette.Energy.green * 255).toInt(),
            (palette.Energy.blue * 255).toInt(),
        )
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        alpha = 110
        isAntiAlias = true
    }
    private val crackPaint = Paint().apply {
        color = ringPaint.color
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        alpha = 80
        isAntiAlias = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        // Opaque end-state: the slide underneath must not
        // show through at all while the veil holds.
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        val cx = w / 2f
        val cy = h / 2f
        val rx = w * 0.34f
        val ry = h * 0.34f
        val ring = Path()
        ResumeMath.DIVE_RING.forEachIndexed { i, (deg, factor) ->
            val rad = Math.toRadians(deg.toDouble())
            val x = cx + (cos(rad) * rx * factor).toFloat()
            val y = cy + (sin(rad) * ry * factor).toFloat()
            if (i == 0) ring.moveTo(x, y) else ring.lineTo(x, y)
        }
        ring.close()
        canvas.drawPath(ring, voidPaint)
        canvas.drawPath(ring, ringPaint)

        // Corner cracks held from the dive (100-unit tile
        // geometry mapped onto the full frame).
        for (line in ResumeMath.CRACK_MAIN + ResumeMath.CRACK_BRANCH) {
            val path = Path()
            line.forEachIndexed { i, (ux, uy) ->
                val x = ux / 100f * w
                val y = uy / 100f * h
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, crackPaint)
        }
    }

}
