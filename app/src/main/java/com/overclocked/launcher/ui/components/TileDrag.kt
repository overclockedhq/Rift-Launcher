package com.overclocked.launcher.ui.components

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared state for drag auto-scroll (v0.1.12). The home screen owns
 * one of these; while a tile is being dragged, frames report the
 * dragged tile's center Y in root coordinates into [fingerRootY],
 * and the screen's auto-scroll loop scrolls the column when the
 * finger nears an edge — banking the distance actually scrolled
 * into [compensationPx], which frames add to their drag translation
 * so the tile stays under the finger while the content moves
 * beneath it. Both reset on drop.
 */
class DragAutoScrollState {
    var fingerRootY by mutableStateOf<Float?>(null)
    var compensationPx by mutableStateOf(0f)
    fun reset() {
        fingerRootY = null
        compensationPx = 0f
    }
}

/**
 * Long-press-to-drag for home tiles (v0.1.11).
 *
 * This replaces the v0.1.10 approach — `detectDragGestures` / a
 * `detectDragGesturesAfterLongPress` gated on `editing && pickedUp` —
 * which could never start a body drag on real hardware, for two
 * reasons (both found by reading the v0.1.10 code):
 *
 *  1. The inner `combinedClickable` consumes the down immediately
 *     (`detectTapGestures` calls `down.consume()`), and the outer
 *     drag detector's `awaitFirstDown()` requires an UNCONSUMED down
 *     by default — so the drag detector never saw the pointer at
 *     all. (The resize handle still worked because it is the
 *     innermost handler in its corner and consumes the down itself
 *     — which is why "some items move okay".)
 *  2. The drag detector was only INSTALLED after pickup
 *     (`if (editing && pickedUp)`), and a newly installed
 *     pointerInput cannot see a pointer that is already down — so
 *     even a press-hold-drag in one gesture could never start; the
 *     user had to lift and press again, and then (1) killed the
 *     re-press anyway.
 *
 * This detector is installed ALWAYS (not gated on edit mode), keyed
 * only on the tile's stable id so it never restarts mid-drag, and
 * reads the current `pickedUp` state and callbacks through
 * `rememberUpdatedState`:
 *
 *  - It takes the down with `requireUnconsumed = false`, so the
 *    inner clickable consuming the down does not hide the pointer.
 *  - If the tile is not picked up yet, it waits for the long-press
 *    timeout WITHOUT consuming anything: a tap, or a move past
 *    touch slop (a scroll), ends the wait untouched, so taps and
 *    scrolling are unaffected. On timeout it calls [onPickUp] (enter
 *    edit mode + pick the tile up) and starts dragging IN THE SAME
 *    gesture — press, hold, move, no lift needed.
 *  - If the tile is already picked up, dragging starts as soon as
 *    the finger moves past touch slop — no long-press wait.
 *  - The drag loop skips moves already consumed by another detector
 *    (the resize handle / remove badge) and consumes the rest, so
 *    the outer scrolling column cannot steal the drag either (the
 *    tile is deeper in the hit path than the column, and nothing is
 *    consumed before the long-press fires).
 *  - On release after a real move it calls [onDragEnd] (the caller
 *    computes the drop cell from the live finger offset and
 *    persists it); on release with NO move it calls nothing, so a
 *    plain long-press leaves the tile picked up for a second gesture
 *    (the two-phase pick-up-then-drag flow still works).
 *
 * The caller's own `combinedClickable` long-press still fires
 * [onPickUp] at ~the same time (harmless — same end state); it is
 * kept for tap + stick-focus handling.
 *
 * v0.1.12: the pickup wait is [longPressTimeoutMs] (300ms by
 * default), not the system 400ms — the extra 100ms was the lag
 * Chris felt between pressing a tile and it starting to follow
 * his finger. 300ms is still comfortably above a tap, so taps
 * are unaffected.
 */
@Composable
fun Modifier.homeTileDrag(
    tileKey: Any?,
    pickedUp: Boolean,
    enabled: Boolean = true,
    isBlocked: () -> Boolean = { false },
    longPressTimeoutMs: Long = 300L,
    onPickUp: () -> Unit,
    onDrag: (dragAmount: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit = onDragEnd
): Modifier {
    if (!enabled) return this
    val latestPickedUp by rememberUpdatedState(pickedUp)
    val latestIsBlocked by rememberUpdatedState(isBlocked)
    val latestPickUp by rememberUpdatedState(onPickUp)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestEnd by rememberUpdatedState(onDragEnd)
    val latestCancel by rememberUpdatedState(onDragCancel)
    return this.pointerInput(tileKey) {
        awaitPointerEventScope {
            while (true) {
                // `requireUnconsumed = false`: the inner clickable
                // consumed this down already — we still need to see it.
                val down = awaitFirstDown(requireUnconsumed = false)
                if (latestIsBlocked()) {
                    // Wait until this pointer releases without triggering
                    // a pickup or body drag (e.g. ResizeHandle grabbed it).
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes
                            .firstOrNull { it.id == down.id } ?: continue
                        if (!change.pressed) break
                    }
                    continue
                }
                if (!latestPickedUp) {
                    // Wait for a long-press without consuming
                    // anything, so a tap or a scroll is untouched.
                    val longPressCancelled = withTimeoutOrNull(
                        longPressTimeoutMs
                    ) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes
                                .firstOrNull { it.id == down.id } ?: continue
                            if (!change.pressed || latestIsBlocked()) {
                                return@withTimeoutOrNull true
                            }
                            if ((change.position - down.position).getDistance() >
                                viewConfiguration.touchSlop
                            ) return@withTimeoutOrNull true
                        }
                    }
                    // null = timed out = long-press fired; true = the
                    // finger lifted, scrolled, or got blocked before timeout.
                    if (longPressCancelled == true || latestIsBlocked()) continue
                    latestPickUp()
                }
                // Dragging: follow the pointer until it lifts. Moves
                // another detector already consumed (resize handle)
                // or a blocked session are skipped, never applied.
                var moved = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes
                        .firstOrNull { it.id == down.id } ?: continue
                    // `pressed` is false on lift AND on cancel
                    // (Compose 1.7 has no public
                    // `changedToUpOrCanceled` helper); `changedToUp`
                    // tells a clean lift from a cancel.
                    if (!change.pressed) {
                        if (moved) {
                            if (change.changedToUp()) latestEnd() else latestCancel()
                        }
                        break
                    }
                    if (latestIsBlocked() || change.isConsumed) continue
                    val delta = change.positionChange()
                    if (delta == Offset.Zero) continue
                    moved = true
                    change.consume()
                    latestDrag(delta)
                }
            }
        }
    }
}
