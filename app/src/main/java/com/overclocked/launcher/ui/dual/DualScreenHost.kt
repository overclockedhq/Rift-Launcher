package com.overclocked.launcher.ui.dual
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

import android.app.Presentation
import android.content.Context
import kotlinx.coroutines.launch
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.DualScreenPrefs
import com.overclocked.launcher.ui.theme.LocalAccentColor

private fun Context.findActivity(): ComponentActivity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is ComponentActivity) return c
        c = c.baseContext
    }
    return null
}

private fun pickSecondary(dm: DisplayManager): Display? =
    dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        ?: dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }

/**
 * Drives the bottom screen with a [Presentation] on the first
 * non-default display. Does nothing unless the Settings toggle is on
 * AND a second display exists, so single-screen devices are untouched.
 */
@Composable
fun DualScreenHost(accent: Color) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() } ?: return
    LaunchedEffect(Unit) { DualScreenPrefs.init(context) }
    // 0.5.8 gate: dual-screen is merged but not shipped. Bail
    // before the DisplayListener registers; DualScreenPrefs also
    // forces enabled/preview off, so this is belt-and-braces that
    // keeps the gate auditable in one glance. The flag is a const,
    // so the early return is stable across recompositions.
    if (!DualScreenPrefs.DUAL_SCREEN_SHIPPED) return
    val enabled by DualScreenPrefs.enabled.collectAsState()
    var display by remember { mutableStateOf<Display?>(null) }
    DisposableEffect(activity) {
        val dm = activity.getSystemService(DisplayManager::class.java)
        display = pickSecondary(dm)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { display = pickSecondary(dm) }
            override fun onDisplayRemoved(displayId: Int) { display = pickSecondary(dm) }
            override fun onDisplayChanged(displayId: Int) {}
        }
        dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { dm.unregisterDisplayListener(listener) }
    }
    val accentState = rememberUpdatedState(accent)
    val swapped by DualScreenPrefs.swapped.collectAsState()
    val swappedState = rememberUpdatedState(swapped)
    val target = if (enabled) display else null
    // Testing aid: single-screen preview. Only when the preview toggle is on,
    // Dual screen is on, and there is no real second display.
    val preview by DualScreenPrefs.preview.collectAsState()
    val simulate = preview && enabled && display == null
    DisposableEffect(simulate) {
        DualScreenBus.setSimulating(simulate)
        if (simulate) DualScreenBus.setActive(true)
        onDispose {
            if (simulate) {
                DualScreenBus.setSimulating(false)
                DualScreenBus.setActive(false)
            }
        }
    }
    // Haptic-synced handoff: a short tick when the screens swap roles or focus moves.
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    val firstHandoff = remember { booleanArrayOf(true) }
    LaunchedEffect(swapped, focusBottom) {
        if (firstHandoff[0]) firstHandoff[0] = false
        else if (enabled && (display != null || simulate)) dualTick(context)
    }
    DisposableEffect(target?.displayId) {
        val d = target
        if (d == null) {
            DualScreenBus.setActive(false)
            onDispose { }
        } else {
            val p = RiftBottomPresentation(activity, d, { accentState.value }) { swappedState.value }
            val shown = runCatching { p.show(); true }.getOrDefault(false)
            DualScreenBus.setActive(shown)
            // Resilience: reopen the bottom screen when the launcher resumes and it was dismissed.
            val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME && !p.isShowing) {
                    DualScreenBus.setActive(runCatching { p.show(); true }.getOrDefault(false))
                }
            }
            activity.lifecycle.addObserver(obs)
            onDispose {
                activity.lifecycle.removeObserver(obs)
                runCatching { p.dismiss() }
                DualScreenBus.setActive(false)
            }
        }
    }
}

/** Hold Select and press R1: move controller focus to the other screen. Returns true when consumed. */
/**
 * L3 + R3 (both sticks pressed in): single-screen testing macro. In the single-screen
 * preview it flips between the simulated top and bottom views; on a real second display
 * it moves controller focus to the other screen (same as Select + R1). Fires once per
 * chord on the second stick's key-down, and re-arms only after both sticks are released.
 * Single stick presses pass through untouched.
 */
internal object DualStickCombo {
    @Volatile private var leftDown = false
    @Volatile private var rightDown = false
    @Volatile private var fired = false
    @Volatile private var swallowLeftUp = false
    @Volatile private var swallowRightUp = false

    fun handle(event: android.view.KeyEvent): Boolean {
        val code = event.keyCode
        if (code != android.view.KeyEvent.KEYCODE_BUTTON_THUMBL && code != android.view.KeyEvent.KEYCODE_BUTTON_THUMBR) return false
        val left = code == android.view.KeyEvent.KEYCODE_BUTTON_THUMBL
        val down = event.action == android.view.KeyEvent.ACTION_DOWN
        val bus = DualScreenBus
        if (!bus.active.value) {
            leftDown = false; rightDown = false; fired = false
            return false
        }
        if (!down) {
            if (left) leftDown = false else rightDown = false
            if (!leftDown && !rightDown) fired = false
            val swallow = if (left) swallowLeftUp else swallowRightUp
            if (swallow) {
                if (left) swallowLeftUp = false else swallowRightUp = false
                return true
            }
            return false
        }
        if (left) leftDown = true else rightDown = true
        val otherDown = if (left) rightDown else leftDown
        if (!otherDown) return false
        if (event.repeatCount == 0 && !fired) {
            fired = true
            swallowLeftUp = true
            swallowRightUp = true
            if (bus.simulating.value) DualScreenPrefs.flipPreview() else bus.toggleFocus()
        }
        return true
    }
}

internal object DualFocusCombo {
    @Volatile private var selectHeld = false
    fun handle(event: android.view.KeyEvent): Boolean {
        if (!DualScreenBus.active.value) return false
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_SELECT) {
            selectHeld = event.action == android.view.KeyEvent.ACTION_DOWN
            return false
        }
        if (selectHeld && event.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_R1) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) DualScreenBus.toggleFocus()
            return true
        }
        return false
    }
}

/** Short haptic tick when the screens hand off (swap or focus move). */
internal fun dualTick(context: Context) {
    runCatching {
        val v: android.os.Vibrator? = if (android.os.Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        }
        v?.vibrate(android.os.VibrationEffect.createOneShot(18, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

private class RiftBottomPresentation(
    private val owner: ComponentActivity,
    display: Display,
    private val accent: () -> Color,
    private val swapped: () -> Boolean,
) : Presentation(owner, display) {
    private var focusJob: kotlinx.coroutines.Job? = null

    override fun onStop() {
        focusJob?.cancel()
        super.onStop()
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (DualStickCombo.handle(event) || DualFocusCombo.handle(event)) return true
        if (DualScreenBus.bottomControlKeys?.invoke(event) == true) return true
        // A activates the focused compact-panel control, same as the overlay panel.
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_A && DualScreenBus.bottomControlKeys != null) {
            return super.dispatchKeyEvent(
                android.view.KeyEvent(event.downTime, event.eventTime, event.action, android.view.KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState)
            )
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                CompositionLocalProvider(
                    LocalAccentColor provides accent(),
                    com.overclocked.launcher.ui.theme.LocalRiftTheme provides com.overclocked.launcher.data.RiftThemeStore.active.value,
                ) {
                  DualOrientedContent {
                  DualBottomFrame {
                  Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                  DualFocusFrame(isBottom = true) {
                    Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    if (swapped()) {
                        // Swap screens: the bottom display takes the map / hero art (stage) side.
                        // DualBottomScreen resolves to the stage when swapped; DualTopScreen is the
                        // top display's side and would have repeated the lists side here.
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            DualBottomScreen()
                            val sc = DualScreenBus.scene.collectAsState().value
                            if (sc != com.overclocked.launcher.data.DualScene.Idle) {
                                DualStageToast(
                                    androidx.compose.ui.Modifier
                                        .align(androidx.compose.ui.Alignment.BottomCenter)
                                        .padding(bottom = 40.dp)
                                )
                            }
                        }
                    } else {
                        DualBottomScreen()
                    }
                    com.overclocked.launcher.ui.components.CompatReportHost(
                        onPickDriverFolder = {},
                        onPickConfigFolder = {},
                        onOpenNexusSignIn = {},
                        modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                    )
                    }
                  }
                  }
                  }
                  }
                }
            }
        }
        setContentView(view)
        // Controller focus follows the focus marker: the bottom window asks for focus when it owns it.
        focusJob = kotlinx.coroutines.MainScope().launch {
            DualScreenBus.focusBottom.collect { onBottom ->
                if (onBottom) runCatching { window?.decorView?.requestFocus() }
            }
        }
        window?.decorView?.let {
            it.setViewTreeLifecycleOwner(owner)
            it.setViewTreeViewModelStoreOwner(owner)
            it.setViewTreeSavedStateRegistryOwner(owner)
        }
    }
}
