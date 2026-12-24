package com.overclocked.launcher.ui.components

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.SheetValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

/**
 * v0.3.1: the analog sticks work like the D-pad on every screen.
 *
 * The Odin's left stick arrives as joystick motion (AXIS_X / AXIS_Y), not
 * as D-pad key presses, and Compose does not turn joystick motion into focus
 * moves, so the stick did nothing. This turns the left stick into real
 * DPAD key events on the window's Compose view (so the same focus search and
 * scroll-into-view as the D-pad runs), with a deadzone, hysteresis, a
 * repeat delay and a repeat rate. The right stick scrolls whatever list or
 * grid is under the middle of the screen (a synthesized mouse-wheel scroll).
 *
 * Every window needs its own copy (dialogs and sheets are separate windows),
 * so the shared [Dialog], [AlertDialog] and [ModalBottomSheet] wrappers below
 * install it too, and MainActivity installs it for the main window.
 */
internal class StickNav(private val view: View) : View.OnGenericMotionListener {
    private val handler = Handler(Looper.getMainLooper())
    private var heldKey = 0
    private var rightY = 0f
    private var scrolling = false

    private val repeat = object : Runnable {
        override fun run() {
            if (heldKey == 0) return
            press(heldKey)
            handler.postDelayed(this, REPEAT_RATE_MS)
        }
    }
    private val scrollTick = object : Runnable {
        override fun run() {
            if (abs(rightY) < RIGHT_DEADZONE) { scrolling = false; return }
            scroll(rightY)
            handler.postDelayed(this, 16L)
        }
    }

    override fun onGenericMotion(v: View, event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK ||
            event.actionMasked != MotionEvent.ACTION_MOVE
        ) return false
        val x = event.getAxisValue(MotionEvent.AXIS_X)
        val y = event.getAxisValue(MotionEvent.AXIS_Y)
        // Right stick: RX/RY on most pads, Z/RZ on others; take whichever moves.
        val ry = event.getAxisValue(MotionEvent.AXIS_RY).let { if (abs(it) > abs(event.getAxisValue(MotionEvent.AXIS_RZ))) it else event.getAxisValue(MotionEvent.AXIS_RZ) }
        updateLeft(x, y)
        rightY = ry
        if (abs(ry) >= RIGHT_DEADZONE && !scrolling) { scrolling = true; handler.post(scrollTick) }
        return abs(x) > RELEASE || abs(y) > RELEASE || abs(ry) >= RIGHT_DEADZONE || heldKey != 0
    }

    private fun updateLeft(x: Float, y: Float) {
        val ax = abs(x); val ay = abs(y)
        // Hysteresis: a held direction stays held until its axis drops under the
        // lower release threshold (or the other axis clearly takes over).
        val key = if (heldKey != 0) {
            val horizontal = axisOf(heldKey) == 0
            val own = if (horizontal) ax else ay
            val other = if (horizontal) ay else ax
            if (own > RELEASE && own >= other) heldKey else pick(x, y, ax, ay)
        } else pick(x, y, ax, ay)
        if (key == heldKey) return
        handler.removeCallbacks(repeat)
        heldKey = key
        if (key != 0) {
            press(key)
            handler.postDelayed(repeat, REPEAT_DELAY_MS)
        }
    }

    private fun axisOf(key: Int) = if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) 0 else 1

    private fun pick(x: Float, y: Float, ax: Float, ay: Float): Int =
        if (ax < PRESS && ay < PRESS) 0
        else if (ax > ay) { if (x > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT }
        else { if (y > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP }

    private fun press(code: Int) {
        val now = SystemClock.uptimeMillis()
        // v0.3.2: key events injected straight into the view skip the framework
        // path that leaves touch mode, so Compose stayed in touch input mode and
        // never drew the focus ring. Leave touch mode the same way a real key
        // press would (requestFocusFromTouch) before moving focus.
        runCatching { if (view.isInTouchMode) view.requestFocusFromTouch() }
        runCatching {
            // Stick events are injected into the view, so they skip
            // MainActivity.dispatchKeyEvent. Play the focus move sound here.
            com.overclocked.launcher.data.UiSounds.playFocus()
            view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, 0, KeyEvent.KEYCODE_UNKNOWN, 0, 0, InputDevice.SOURCE_DPAD or InputDevice.SOURCE_KEYBOARD))
            view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, 0, KeyEvent.KEYCODE_UNKNOWN, 0, 0, InputDevice.SOURCE_DPAD or InputDevice.SOURCE_KEYBOARD))
        }
    }

    private fun scroll(stick: Float) {
        runCatching {
            val now = SystemClock.uptimeMillis()
            val props = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
            val coords = MotionEvent.PointerCoords().apply {
                x = view.width / 2f; y = view.height / 2f
                // Stick down (positive) scrolls content up: wheel value is negative.
                setAxisValue(MotionEvent.AXIS_VSCROLL, -stick * 0.35f)
            }
            val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(props), arrayOf(coords), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
            view.dispatchGenericMotionEvent(ev)
            ev.recycle()
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        heldKey = 0; scrolling = false; rightY = 0f
    }

    companion object {
        const val PRESS = 0.55f
        const val RELEASE = 0.35f
        const val RIGHT_DEADZONE = 0.25f
        const val REPEAT_DELAY_MS = 380L
        const val REPEAT_RATE_MS = 120L
    }
}

/** Installs the stick-as-D-pad listener on this composition's window. */
@Composable
fun StickNavEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val nav = StickNav(view)
        val root = view.rootView
        view.setOnGenericMotionListener(nav)
        if (root !== view) root.setOnGenericMotionListener(nav)
        onDispose {
            nav.release()
            view.setOnGenericMotionListener(null)
            if (root !== view) root.setOnGenericMotionListener(null)
        }
    }
}

/** Drop-in for material3 AlertDialog that also makes the sticks work in the dialog. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { StickNavEffect(); confirmButton() },
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties
    )
}

/** Drop-in for compose Dialog that also makes the sticks work in the dialog. */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        StickNavEffect()
        content()
    }
}

/** Drop-in for material3 ModalBottomSheet that also makes the sticks work in the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit
) {
    // v0.3.2: skip the half-open peek (on a landscape screen the accent
    // hairline of that peek looked like the menu outline appearing
    // before the sheet had opened). Hold focus rings and the hairline
    // until the enter animation has finished, so they do not flash at
    // the final size while the sheet is still sliding up.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(sheetState) {
        snapshotFlow {
            sheetState.currentValue == SheetValue.Expanded &&
                sheetState.targetValue == SheetValue.Expanded
        }.collect { settled = it }
    }
    CompositionLocalProvider(
        com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides settled
    ) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            sheetMaxWidth = sheetMaxWidth,
            shape = shape,
            containerColor = containerColor,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            scrimColor = scrimColor,
            dragHandle = dragHandle,
            properties = properties
        ) {
            StickNavEffect()
            content()
        }
    }
}
