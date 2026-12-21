package com.overclocked.launcher.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * B77: makes a full-screen in-window overlay (one drawn in the same
 * composition as the screen behind it, not a Dialog window) truly modal.
 *
 * - Every pointer event that lands anywhere on the overlay, including
 *   empty space between its controls, is consumed here after the
 *   overlay's own children have handled it. Because this node is hit,
 *   Compose never hit-tests the screen behind, so a tap between two
 *   thumbnails can no longer open a game on the library underneath.
 * - Gamepad / D-pad focus is trapped: the overlay is a focus group that
 *   focus cannot leave (exit is cancelled), and it pulls focus into
 *   itself when it opens, so A / arrows never act on the screen behind.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.modalOverlay(
    focusRequester: FocusRequester? = null,
    enterTarget: FocusRequester? = null
): Modifier {
    var m = this.consumeAllPointers()
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    return m
        .focusProperties {
            exit = { FocusRequester.Cancel }
            if (enterTarget != null) enter = { enterTarget }
        }
        .focusGroup()
}

/** Pulls focus into a [modalOverlay] when it first shows. */
@Composable
fun rememberModalFocus(): FocusRequester {
    val fr = remember { FocusRequester() }
    LaunchedEffect(fr) {
        kotlinx.coroutines.delay(60)
        runCatching { fr.requestFocus() }
    }
    return fr
}

/** The touch half of [modalOverlay]: nothing that lands on this node reaches what is behind it. */
fun Modifier.consumeAllPointers(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            // Main pass runs child-first, so the overlay's buttons, grids and
            // scrolls have already had the event; whatever is left stops here.
            val ev = awaitPointerEvent(PointerEventPass.Main)
            ev.changes.forEach { it.consume() }
        }
    }
}
