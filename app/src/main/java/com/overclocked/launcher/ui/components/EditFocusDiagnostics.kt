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
