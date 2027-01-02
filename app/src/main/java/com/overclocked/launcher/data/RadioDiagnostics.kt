package com.overclocked.launcher.data

import android.os.SystemClock
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Rift Radio unlock-resume instrumentation (round 3, Dec 15,
 * 2026). The lock→unlock resume survived two fix attempts on
 * Chris's Odin because each failure was silent: playback simply
 * never restarted, with no on-device evidence naming which step
 * dropped it. Every lock/unlock transition now records one line
 * here — lock snapshot (pause reason, wasPlayingBeforeLock),
 * each unlock trigger, the keyguard and interactive state at
 * decision time, the audio-focus result, the player state
 * before/after the start attempt, and the final outcome — to
 * logcat under [TAG] and to an in-memory ring the Settings →
 * Radio diagnostics readout renders (last [MAX_EVENTS]), so one
 * screenshot after a lock/unlock cycle settles the question
 * either way.
 *
 * The ring is deliberately tiny and allocation-light so the
 * readout cannot move the bug it is measuring (same pattern as
 * [ResumeDiagnostics]).
 */
object RadioDiagnostics {

    const val TAG = "RiftRadioDiag"
    const val MAX_EVENTS = 40

    data class Event(
        val atEpochMs: Long,
        val atUptimeMs: Long,
        val kind: String,
        val detail: String,
    ) {
        /** One-line rendering for the Settings readout (clock time first, for screenshots). */
        fun render(): String = "${clock(atEpochMs)} $kind $detail"
    }

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events

    /** Live one-line state snapshot, refreshed by RiftRadio on every transition. */
    private val _snapshot = MutableStateFlow("no radio activity yet")
    val snapshot: StateFlow<String> = _snapshot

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

    /** Update the live snapshot line shown above the event ring. */
    fun updateSnapshot(line: String) {
        _snapshot.value = line
    }

    private fun clock(epochMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMs))
}
