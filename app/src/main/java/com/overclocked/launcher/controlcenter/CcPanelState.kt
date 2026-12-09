package com.overclocked.launcher.controlcenter

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * v0.4.0: whether the control center panel is open (or opening). The edge
 * handle overlay and the launcher's grip fold away while it is, so the
 * handle never floats over the open panel or over other apps, and come back
 * as the panel starts closing.
 */
object CcPanelState {
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open
    fun set(open: Boolean) { _open.value = open }
}
