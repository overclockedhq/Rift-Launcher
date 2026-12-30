package com.overclocked.launcher.data

import android.content.Context
import android.os.SystemClock
import com.overclocked.launcher.controlcenter.LiveStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Samples real game FPS during a play session even when the overlay
 * and Control Center are closed. Devices without a real frame source
 * simply produce no summary.
 */
object SessionFpsRecorder {
    private const val INTERVAL_MS = 2_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var startedAtMs = 0L
    private val samples = mutableListOf<SessionFpsMath.Sample>()
    @Volatile private var lastSummary: SessionFpsMath.Summary? = null

    fun isRunning(): Boolean = job?.isActive == true

    fun start(context: Context) {
        if (isRunning()) return
        stopInternal(keepSummary = false)
        startedAtMs = SystemClock.elapsedRealtime()
        val app = context.applicationContext
        job = scope.launch {
            val live = LiveStats(app)
            while (isActive) {
                val fps = runCatching { live.sampleGameFps() }.getOrNull()
                if (fps != null) {
                    synchronized(samples) {
                        samples += SessionFpsMath.Sample(SystemClock.elapsedRealtime(), fps)
                    }
                }
                delay(INTERVAL_MS)
            }
        }
    }

    fun stop(): SessionFpsMath.Summary? {
        val start = startedAtMs
        val snapshot = synchronized(samples) { samples.toList() }
        stopInternal(keepSummary = false)
        lastSummary = SessionFpsMath.summarize(snapshot, start)
        return lastSummary
    }

    fun last(): SessionFpsMath.Summary? = lastSummary

    private fun stopInternal(keepSummary: Boolean) {
        job?.cancel()
        job = null
        synchronized(samples) { samples.clear() }
        if (!keepSummary) lastSummary = lastSummary
    }
}
