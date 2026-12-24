package com.overclocked.launcher.controlcenter

import android.view.KeyEvent

/**
 * Controller routing for the in-game Discord overlay. The overlay window
 * stays not-focusable so the game keeps running; keys arrive from
 * [ScreenshotService] while the compact panel is open.
 */
object DiscordCallOverlay {
    @Volatile var panelOpen: Boolean = false
        internal set

    @Volatile private var handler: ((KeyEvent) -> Boolean)? = null

    internal fun bind(handler: ((KeyEvent) -> Boolean)?) {
        this.handler = handler
        if (handler == null) panelOpen = false
    }

    fun handleKey(event: KeyEvent): Boolean = handler?.invoke(event) ?: false
}
