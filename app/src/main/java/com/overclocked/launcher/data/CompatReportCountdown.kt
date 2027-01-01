package com.overclocked.launcher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.math.ceil

/** Optional comment helpers for the existing `notes` payload field. */
object CompatReportNotes {
    const val MAX = 1000

    fun capInput(raw: String): String =
        raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').take(MAX)

    fun forPayload(raw: String): String =
        raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').trim().take(MAX)
}

/**
 * One-deadline countdown for the compatibility report sheet.
 * Display, drain line, and auto-send all read [remainingMs].
 */
class CompatReportCountdown(
    private val durationMs: Long = DURATION_MS,
    private val idleMs: Long = IDLE_MS,
) {
    enum class Phase { Idle, Running, Paused, Submitting }

    var rating: String? = null
        private set
    var driver: String = ""
        private set
    var notes: String = ""
        private set
    var phase: Phase = Phase.Idle
        private set
    // Snapshot state (Jan 1 batch item 7): plain var never
    // invalidated composition, so the number/bar only repainted
    // when something else changed state — the 10 -> 5 jump.
    var remainingMs: Long by mutableLongStateOf(durationMs)
        private set
    var commentPaused: Boolean = false
        private set
    var commentFocused: Boolean = false
        private set

    private var deadlineMs: Long = 0L
    private var idleDeadlineMs: Long = 0L

    val counting: Boolean get() = rating != null && phase != Phase.Idle
    val submitting: Boolean get() = phase == Phase.Submitting

    fun displayedSeconds(): Int =
        if (rating == null) 0 else ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)

    fun lineFraction(reducedMotion: Boolean = false): Float {
        if (rating == null) return 0f
        return if (reducedMotion) displayedSeconds() / 10f
        else (remainingMs / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun pickRating(value: String, nowMs: Long) {
        if (phase == Phase.Submitting) return
        if (rating == value) return
        rating = value
        start(nowMs)
    }

    fun changeDriver(value: String, nowMs: Long) {
        if (phase == Phase.Submitting) return
        if (driver == value) return
        driver = value
        if (rating != null) start(nowMs)
    }

    fun setDriverQuiet(value: String) {
        driver = value
    }

    fun setNotes(raw: String, nowMs: Long) {
        if (phase == Phase.Submitting) return
        notes = CompatReportNotes.capInput(raw)
        if (commentFocused || commentPaused) pauseForTyping(nowMs)
    }

    fun focusComment(nowMs: Long) {
        if (phase == Phase.Submitting) return
        commentFocused = true
        pauseForTyping(nowMs)
    }

    fun blurComment(nowMs: Long) {
        commentFocused = false
        idleDeadlineMs = 0L
        resume(nowMs)
    }

    /**
     * Jan 1 batch item 7 (Chris): every interaction resets the
     * 10 s countdown so nobody runs out of time mid-edit.
     * Supersedes the old "focus does not reset" spec. Paused
     * (typing) stays paused at the full duration.
     */
    fun noteFocusMoved(nowMs: Long) {
        if (rating == null || phase == Phase.Submitting || phase == Phase.Idle) return
        remainingMs = durationMs
        if (phase == Phase.Running) deadlineMs = nowMs + durationMs
    }

    fun tick(nowMs: Long): Boolean {
        if (phase == Phase.Paused && idleDeadlineMs > 0L && nowMs >= idleDeadlineMs) {
            resume(nowMs)
        }
        if (phase != Phase.Running || rating == null) return false
        remainingMs = (deadlineMs - nowMs).coerceAtLeast(0L)
        if (remainingMs <= 0L) {
            phase = Phase.Submitting
            commentPaused = false
            commentFocused = false
            idleDeadlineMs = 0L
            return true
        }
        return false
    }

    fun freeze() {
        if (phase == Phase.Running || phase == Phase.Paused) {
            phase = Phase.Idle
            deadlineMs = 0L
            idleDeadlineMs = 0L
            commentPaused = false
            commentFocused = false
        }
    }

    fun sendNow(): Boolean {
        if (rating == null || phase == Phase.Submitting || phase == Phase.Idle) return false
        phase = Phase.Submitting
        remainingMs = 0L
        deadlineMs = 0L
        commentPaused = false
        commentFocused = false
        idleDeadlineMs = 0L
        return true
    }

    fun payloadNotes(): String = CompatReportNotes.forPayload(notes)

    fun restore(rating: String?, notes: String, driver: String, nowMs: Long) {
        this.rating = rating
        this.notes = CompatReportNotes.capInput(notes)
        this.driver = driver
        commentPaused = false
        commentFocused = false
        idleDeadlineMs = 0L
        if (rating != null) start(nowMs) else {
            phase = Phase.Idle
            remainingMs = durationMs
            deadlineMs = 0L
        }
    }

    private fun start(nowMs: Long) {
        phase = Phase.Running
        remainingMs = durationMs
        deadlineMs = nowMs + durationMs
        commentPaused = false
        idleDeadlineMs = 0L
        if (commentFocused) pauseForTyping(nowMs)
    }

    private fun pauseForTyping(nowMs: Long) {
        if (rating == null) {
            commentPaused = true
            idleDeadlineMs = 0L
            return
        }
        if (phase == Phase.Running) {
            remainingMs = (deadlineMs - nowMs).coerceAtLeast(0L)
            deadlineMs = 0L
        }
        phase = Phase.Paused
        commentPaused = true
        // Item 7/8: while the comment box is open the countdown
        // does not count at all — no 3 s idle auto-resume under
        // the typist. blurComment() is the only resume path.
        idleDeadlineMs = 0L
    }

    private fun resume(nowMs: Long) {
        commentPaused = false
        idleDeadlineMs = 0L
        if (rating == null || phase == Phase.Submitting) {
            if (rating == null) phase = Phase.Idle
            return
        }
        if (remainingMs <= 0L) {
            phase = Phase.Submitting
            return
        }
        phase = Phase.Running
        deadlineMs = nowMs + remainingMs
    }

    companion object {
        const val DURATION_MS = 10_000L
        const val IDLE_MS = 3_000L
        val RATINGS = listOf("Perfect", "Playable", "Ingame", "Broken")
        val MEANINGS = listOf(
            "No issues",
            "Minor issues",
            "Runs with major issues",
            "Won't start or keeps crashing",
        )
    }
}
