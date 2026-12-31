package com.overclocked.launcher.volume

import android.util.Log
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * In-app host: first-run permission prompt, fallback overlay when the
 * accessibility service is off, and volume-key handling inside Rift.
 */
@Composable
fun VolumeOverlayHost() {
    val context = LocalContext.current
    val uiScale = rememberUiScale(context)
    val enabled by VolumePrefs.enabledFlow(context).collectAsState()
    val promptTick by VolumePrefs.promptRequestFlow(context).collectAsState()
    val state by VolumeSession.state.collectAsState()
    var showPrompt by remember { mutableStateOf(VolumePrefs.shouldShowFirstRunPrompt(context)) }
    var seenPromptTick by remember { mutableIntStateOf(promptTick) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (VolumeAccessibilityService.isEnabled(context) && VolumePrefs.enabled(context)) {
                    VolumeSession.attach(context, VolumeSession.Host.SERVICE)
                } else {
                    VolumeSession.attach(context, VolumeSession.Host.ACTIVITY)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        VolumeSession.attach(
            context,
            if (VolumeAccessibilityService.isEnabled(context)) VolumeSession.Host.SERVICE
            else VolumeSession.Host.ACTIVITY,
        )
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!VolumeAccessibilityService.isEnabled(context)) {
                VolumeSession.detach(VolumeSession.Host.ACTIVITY)
            }
        }
    }

    LaunchedEffect(promptTick) {
        if (promptTick != seenPromptTick) {
            seenPromptTick = promptTick
            showPrompt = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        val serviceOn = VolumeAccessibilityService.isEnabled(context)
        if (enabled && !serviceOn && (state.visible || state.hiding)) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val scale = overlayScale(constraints.maxWidth, constraints.maxHeight, uiScale)
                val density = androidx.compose.ui.platform.LocalDensity.current
                val overlayW = with(density) { ((if (state.expanded) 360f else 80f) * scale).toDp() }
                val overlayH = with(density) { (432f * scale).toDp() }
                Box(
                    Modifier
                        .align(androidx.compose.ui.Alignment.CenterEnd)
                        .width(overlayW)
                        .height(overlayH),
                ) {
                    VolumeOverlayPanel(state = state, uiScale = uiScale, inApp = true)
                }
            }
        }
        if (showPrompt) {
            VolumePermissionPrompt(uiScale = uiScale) {
                showPrompt = false
            }
        }
    }
}

internal object VolumeKeys {
    fun handle(activity: android.app.Activity, event: KeyEvent): Boolean {
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        val expandedNav = VolumeSession.state.value.visible &&
            VolumeSession.state.value.expanded &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
        if (!volume && !expandedNav) return false

        val serviceOn = VolumeAccessibilityService.isEnabled(activity)
        if (volume) {
            Log.i(
                VolumeAudio.TAG,
                "activity received key=${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} repeat=${event.repeatCount} serviceOn=$serviceOn",
            )
        }
        if (serviceOn && volume) {
            // The service consumes volume keys system-wide. If a key still
            // reaches the activity, firmware delivered it to the focused
            // window, so handle it here and keep the log trail.
            Log.i(VolumeAudio.TAG, "activity handling volume key because it reached Rift")
        }
        if (!VolumeSession.shouldHandleKeys(activity)) {
            if (volume) Log.i(VolumeAudio.TAG, "activity passing key through")
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> VolumeSession.onVolumeKey(true)
                KeyEvent.KEYCODE_VOLUME_DOWN -> VolumeSession.onVolumeKey(false)
                KeyEvent.KEYCODE_DPAD_LEFT -> VolumeSession.cycleStream(-1)
                KeyEvent.KEYCODE_DPAD_RIGHT -> VolumeSession.cycleStream(1)
            }
            if (serviceOn) VolumeAccessibilityService.instance?.showOverlay()
        }
        return true
    }

    fun handleTouch(activity: android.app.Activity, event: android.view.MotionEvent) {
        if (event.action != android.view.MotionEvent.ACTION_DOWN) return
        val state = VolumeSession.state.value
        if (!state.visible || state.hiding) return
        if (VolumeAccessibilityService.isEnabled(activity)) return
        val metrics = activity.resources.displayMetrics
        val scale = overlayScale(metrics.widthPixels, metrics.heightPixels, currentUiScale(activity))
        val overlayW = (if (state.expanded) 360f else 80f) * scale
        val overlayH = 432f * scale
        val left = metrics.widthPixels - overlayW
        val top = (metrics.heightPixels - overlayH) / 2f
        val inside = event.rawX >= left && event.rawY >= top && event.rawY <= top + overlayH
        if (!inside) VolumeSession.beginHide()
    }
}
