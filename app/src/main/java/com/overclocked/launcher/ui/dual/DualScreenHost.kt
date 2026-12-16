package com.overclocked.launcher.ui.dual
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

import android.app.Presentation
import android.content.Context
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
    DisposableEffect(target?.displayId) {
        val d = target
        if (d == null) {
            DualScreenBus.setActive(false)
            onDispose { }
        } else {
            val p = RiftBottomPresentation(activity, d, { accentState.value }) { swappedState.value }
            val shown = runCatching { p.show(); true }.getOrDefault(false)
            DualScreenBus.setActive(shown)
            onDispose {
                runCatching { p.dismiss() }
                DualScreenBus.setActive(false)
            }
        }
    }
}

private class RiftBottomPresentation(
    private val owner: ComponentActivity,
    display: Display,
    private val accent: () -> Color,
    private val swapped: () -> Boolean,
) : Presentation(owner, display) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                CompositionLocalProvider(LocalAccentColor provides accent()) {
                    if (swapped()) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            DualTopScreen()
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
                }
            }
        }
        setContentView(view)
        window?.decorView?.let {
            it.setViewTreeLifecycleOwner(owner)
            it.setViewTreeViewModelStoreOwner(owner)
            it.setViewTreeSavedStateRegistryOwner(owner)
        }
    }
}
