package com.overclocked.launcher.ui.components

import android.util.Log

/**
 * Edit-mode focus diagnostics (0.5.6, item 1): the edit-mode focus
 * drop survived three fix attempts, so it was instrumented instead
 * of guessed a fourth time. Every focus event in the edit grid —
 * frame focus gained/lost, each deterministic navigation (from,
 * direction, target or none), each focus-claim attempt and its
 * result, and the root D-pad interceptors standing down in edit
 * mode — lands in logcat under [TAG]. The on-screen readout that
 * mirrored these lines during the 0.5.6 test round was removed
 * once the fix held on-device; the logcat lines stay, since they
 * are invisible to users and name the exact step if focus ever
 * regresses again.
 */
object RiftEditFocus {
    const val TAG = "RiftEditFocus"

    fun log(message: String) {
        Log.d(TAG, message)
    }
}

/**
 * Round-4 Home focus audit readout (Dec 20, 2026): Home
 * focus survived three fix rounds on code reading alone,
 * so this round ships evidence. Every D-pad press on Home
 * records which handler took it (root-spatial,
 * pager-arith, card-arith, dock-yank, watchdog, landing),
 * the model target, whether the target's requester was
 * attached, the claim result, and the verified focus
 * after the claim. The DEBUG overlay (BuildConfig.DEBUG
 * only, "DEBUG FOCUS" prefix) mirrors the last events
 * plus the primary-registry census so one screenshot
 * from Chris's Odin names the failing hop. Remove the
 * overlay once round 4 holds on device; the logcat lines
 * stay.
 */
object HomeFocusDebug {
    /** Last audit events, newest last (overlay shows all). */
    val events = androidx.compose.runtime.mutableStateListOf<String>()

    /** "primaries attached X/Y unattached=[...]" census. */
    val registryLine = androidx.compose.runtime.mutableStateOf("primaries: ?")

    /** Current verified focus owner, e.g. "focus=jbi primary". */
    val focusedLine = androidx.compose.runtime.mutableStateOf("focus=?")

    fun event(message: String) {
        RiftEditFocus.log("R4 $message")
        events.add(message)
        while (events.size > 7) events.removeAt(0)
    }
}
