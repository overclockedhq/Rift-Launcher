package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.ui.theme.OverclockedColors
import kotlinx.coroutines.launch

/**
 * The shared pop-up overlay scaffold (v0.1.4): the same floating-panel
 * style as the app drawer — a dimmed scrim over the current screen
 * with a sheet on top of it (rounded top corners, stops short of the
 * very top so the screen behind peeks through, slightly see-through
 * #141318 surface). It floats above the screen and never pushes
 * content around.
 *
 * Used by the console games pop-up and the three stat detail popups.
 * Tapping the scrim outside the panel — or the X button in the
 * header — closes it. The panel itself never closes on tap.
 *
 * v0.1.5: finger-following swipe-down to dismiss, on EVERY sheet that
 * uses this scaffold (battery, storage, games, console pop-up,
 * console settings) — the storage sheet used to be X-only, which
 * Chris hit as a bug. Grab the handle (or the header) and drag down:
 * the sheet follows the finger and only latches closed once the drag
 * passes ~15% of the sheet's height; a shorter drag springs back.
 */
@Composable
fun OverlaySheet(
    onClose: () -> Unit,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val dragOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestOnClose = rememberUpdatedState(onClose)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val dismissThresholdPx = with(LocalDensity.current) { (maxHeight * 0.15f).toPx() }
        val dragModifier = Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDrag = { change, dragAmount ->
                    change.consume()
                    val newOffset = (dragOffset.value + dragAmount.y).coerceAtLeast(0f)
                    scope.launch { dragOffset.snapTo(newOffset) }
                },
                onDragEnd = {
                    if (dragOffset.value > dismissThresholdPx) {
                        latestOnClose.value()
                    } else {
                        scope.launch { dragOffset.animateTo(0f) }
                    }
                },
                onDragCancel = {
                    scope.launch { dragOffset.animateTo(0f) }
                }
            )
        }

        // Bug 17: the sheet is a modal layer — focus is pulled
        // in on open and trapped (exit = Cancel), so D-pad can
        // never wander onto the tiles behind it. Before this,
        // the scrim itself was a focusable stop and the home
        // tiles stayed searchable under the sheet.
        Box(modifier = Modifier.fillMaxSize().modalOverlay(rememberModalFocus())) {
            // Scrim — tap outside the panel to close. Pointer
            // only: the scrim must never be a focus stop.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ModalVeil)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            latestOnClose.value()
                        }
                    }
            )
            // v0.3.0: an inset glass panel in the control center style.
            val accent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 44.dp, end = 44.dp, top = 18.dp, bottom = 14.dp)
                    .graphicsLayer { translationY = dragOffset.value }
                    .glassPanel(accent, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 10.dp)) {
                    // Drag-handle pill + header are the swipe grip: the
                    // sheet follows the finger down from here.
                    Column(modifier = dragModifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(width = 40.dp, height = 4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        header()
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    content()
                }
            }
        }
    }
}
