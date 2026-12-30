package com.overclocked.launcher.data

import kotlin.math.roundToInt

/**
 * Session FPS summary from lightweight samples. Startup and obvious
 * outliers are dropped before average, peak, and a typical low.
 */
object SessionFpsMath {
    const val STARTUP_IGNORE_MS = 20_000L
    const val MIN_SAMPLES = 8

    data class Summary(
        val avg: Double,
        val peak: Double,
        val low: Double,
        val samples: Int,
    )

    data class Sample(val atMs: Long, val fps: Int)

    fun summarize(samples: List<Sample>, sessionStartMs: Long): Summary? {
        val usable = samples
            .filter { it.atMs - sessionStartMs >= STARTUP_IGNORE_MS }
            .map { it.fps }
            .filter { it in 1..240 }
        if (usable.size < MIN_SAMPLES) return null
        val sorted = usable.sorted()
        val median = sorted[sorted.size / 2].toDouble()
        val kept = usable.filter { fps ->
            fps >= (median * 0.35).coerceAtLeast(1.0) && fps <= (median * 2.2).coerceAtMost(240.0)
        }
        if (kept.size < MIN_SAMPLES) return null
        val ordered = kept.sorted()
        val lowIndex = ((ordered.size - 1) * 0.05).roundToInt().coerceIn(0, ordered.lastIndex)
        return Summary(
            avg = kept.average().round1(),
            peak = kept.max().toDouble().round1(),
            low = ordered[lowIndex].toDouble().round1(),
            samples = kept.size,
        )
    }

    private fun Double.round1(): Double = (this * 10.0).roundToInt() / 10.0
}
