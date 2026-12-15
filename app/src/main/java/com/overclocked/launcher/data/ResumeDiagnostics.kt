package com.overclocked.launcher.data

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Rift Resume fix #3 instrumentation. The Resume bug survived
 * two fix attempts on Chris's Odin (Dec 15, 2026) because each
 * failure was silent: the session folded, the seal never
 * played, and the tap restarted the game, with no on-device
 * evidence naming which signal decided what. Every Resume
 * state transition now records one line here — session
 * created, leave snapshot, liveness reads with their inputs,
 * fold decisions with reasons, bring-forward path + result,
 * seal armed/played — to logcat under [TAG] and to an
 * in-memory ring the Settings → System → Device access
 * diagnostics readout renders (last [MAX_EVENTS]).
 *
 * The ring is deliberately tiny and allocation-light so the
 * readout cannot move the bug it is measuring.
 */
object ResumeDiagnostics {

    const val TAG = "RiftResumeDiag"
    const val MAX_EVENTS = 40

    data class Event(
        val atEpochMs: Long,
        val atUptimeMs: Long,
        val kind: String,
        val detail: String,
    ) {
        /** One-line rendering for the Settings readout. */
        fun render(): String = "$kind $detail"
    }

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events

    /** Record one transition. Safe from any thread. */
    fun record(kind: String, detail: String) {
        val event = Event(
            atEpochMs = System.currentTimeMillis(),
            atUptimeMs = SystemClock.uptimeMillis(),
            kind = kind,
            detail = detail,
        )
        Log.i(TAG, "${event.kind} ${event.detail}")
        synchronized(this) {
            _events.value = (_events.value + event).takeLast(MAX_EVENTS)
        }
    }

    /** Session identity one-liner shared by every record. */
    fun sessionSummary(session: PlaySession?): String =
        if (session == null) {
            "session=none"
        } else {
            "target=${session.targetKey} pkg=${session.packageName} " +
                "taskId=${session.taskId} gameClass=${session.gameActivityClass} " +
                "frontend=${session.frontendClass} top=${session.taskTopClass} " +
                "suspendedAt=${session.suspendedAtEpochMs} resumes=${session.resumeCount}"
        }
}
