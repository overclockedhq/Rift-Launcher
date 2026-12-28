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

    /** Dec 16: the live metrics overlay was tapped; the panel opens with its overlay options expanded. */
    private val _overlayOptions = MutableStateFlow(false)
    val overlayOptions: StateFlow<Boolean> = _overlayOptions
    fun requestOverlayOptions() { _overlayOptions.value = true }
    fun clearOverlayOptions() { _overlayOptions.value = false }

    /**
     * True while the Control Center's top-right overlay options dropdown is open, so B / Back
     * closes the dropdown first instead of the whole panel.
     */
    private val _overlayMenuOpen = MutableStateFlow(false)
    val overlayMenuOpenFlow: StateFlow<Boolean> = _overlayMenuOpen
    var overlayMenuOpen: Boolean
        get() = _overlayMenuOpen.value
        set(v) { _overlayMenuOpen.value = v }

    /** True while the expanded Gamer Card is showing, so B / Back closes the card first. */
    private val _gamerCardOpen = MutableStateFlow(false)
    val gamerCardOpenFlow: StateFlow<Boolean> = _gamerCardOpen
    var gamerCardOpen: Boolean
        get() = _gamerCardOpen.value
        set(v) { _gamerCardOpen.value = v }
}
