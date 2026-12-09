package com.overclocked.launcher.perf

import android.app.Activity
import android.os.Build

/**
 * Build 37: ask for the highest refresh rate the panel offers at the current resolution.
 * Without a request, Android may pick a 60 Hz mode for an app that never states a preference.
 * Never forces a lower mode: the pick is the fastest mode with the same width and height.
 */
object RefreshRate {
    data class Mode(val id: Int, val width: Int, val height: Int, val hz: Float)

    /** The fastest mode at the current resolution, or null when there is nothing to choose. */
    fun pickBest(current: Mode, modes: List<Mode>): Mode? =
        modes.filter { it.width == current.width && it.height == current.height }
            .maxWithOrNull(compareBy<Mode> { it.hz }.thenBy { -it.id })

    /** Sets the window's preferred display mode. Returns the mode asked for, or null if none. */
    fun requestHighest(activity: Activity): Mode? = runCatching {
        @Suppress("DEPRECATION")
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay
        display ?: return null
        val cur = display.mode
        val all = display.supportedModes.map { Mode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
        val best = pickBest(Mode(cur.modeId, cur.physicalWidth, cur.physicalHeight, cur.refreshRate), all) ?: return null
        val lp = activity.window.attributes
        if (lp.preferredDisplayModeId != best.id) {
            lp.preferredDisplayModeId = best.id
            activity.window.attributes = lp
        }
        best
    }.getOrNull()
}
