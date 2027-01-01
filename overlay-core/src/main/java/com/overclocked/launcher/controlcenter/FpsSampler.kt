package com.overclocked.launcher.controlcenter

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import kotlin.math.roundToInt

/**
 * Process-wide warm FPS sampler (v0.4.2).
 *
 * The Control Center used to create a fresh FPS sampler every time the
 * panel opened, so the first reading needed a full 500 ms window (plus
 * the panel's 2 s sample tick) before anything showed. This one starts
 * once — when the launcher opens, or when the overlay service starts —
 * and keeps the latest value cached, so the panel (and the metrics
 * overlay) show FPS the moment they open.
 *
 * Measurement is unchanged: Choreographer frame counting, same 500 ms
 * window as before. [latestEstimate] is the same count over the frames
 * seen so far (at least 3), so a first value appears within a few
 * frames (~50 ms at 60 Hz) while the stable window fills.
 *
 * IMPORTANT: Choreographer ticks on Rift's own vsync cadence. This
 * sampler measures Rift's UI frame rate only — over another app it
 * reports the panel refresh (e.g. 120) regardless of the game's real
 * frame rate. [LiveStats] therefore only uses it while Rift's UI is
 * in the foreground; foreground-app FPS comes from SurfaceFlinger
 * layer timestamps (see [SfFrameStats]).
 */
object FpsSampler {
    @Volatile
    var latestFps: Int? = null
        private set

    @Volatile
    var latestEstimate: Int? = null
        private set

    private var started = false
    private val frames = ArrayDeque<Long>()

    @Synchronized
    fun start() {
        if (started) return
        // Robolectric has no vsync clock. A frame callback that reposts
        // itself keeps ActivityScenario.launch from ever going idle.
        if (android.os.Build.FINGERPRINT == "robolectric") return
        started = true
        Handler(Looper.getMainLooper()).post {
            Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    onFrame(frameTimeNanos)
                    Choreographer.getInstance().postFrameCallback(this)
                }
            })
        }
    }

    @Synchronized
    private fun onFrame(t: Long) {
        frames.addLast(t)
        val cutoff = t - 1_000_000_000L
        while (frames.firstOrNull()?.let { it < cutoff } == true) frames.removeFirst()
        if (frames.size >= 3) {
            val span = frames.last() - frames.first()
            if (span > 0) {
                latestEstimate = ((frames.size - 1) * 1_000_000_000.0 / span).roundToInt().coerceIn(1, 240)
            }
        }
        val half = t - 500_000_000L
        val inWindow = frames.filter { it >= half }
        if (inWindow.size >= 2) {
            val span = inWindow.last() - inWindow.first()
            if (span > 0) {
                latestFps = ((inWindow.size - 1) * 1_000_000_000.0 / span).roundToInt().coerceIn(1, 240)
            }
        }
    }
}
