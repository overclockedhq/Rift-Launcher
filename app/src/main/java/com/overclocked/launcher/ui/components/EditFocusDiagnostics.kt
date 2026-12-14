package com.overclocked.launcher.ui.components

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Edit-mode focus diagnostics (0.5.6, item 1): the edit-mode focus
 * drop survived three fix attempts, so this build instruments it
 * instead of guessing a fourth time. Every focus event in the edit
 * grid — frame focus gained/lost, each deterministic navigation
 * (from, direction, target or none), each focus-claim attempt and
 * its result, and the root D-pad interceptors standing down in edit
 * mode — lands in logcat under [TAG] and in [readout], which
 * MainActivity draws as a small on-screen readout while editing.
 * Chris reproduces the drop once and the readout (or one logcat
 * pass) names the exact step that lost focus.
 */
object RiftEditFocus {
    const val TAG = "RiftEditFocus"

    private val _readout = MutableStateFlow("edit focus: —")
    val readout: StateFlow<String> = _readout.asStateFlow()

    fun log(message: String) {
        Log.d(TAG, message)
        _readout.value = message
    }
}
