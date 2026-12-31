package com.overclocked.launcher.controlcenter

import androidx.lifecycle.lifecycleScope
import android.graphics.Color as AColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The control center window. A translucent activity docked to the panel side,
 * so it works the same over the launcher (right-edge swipe) and over games
 * (system-wide edge handle). The window dims everything behind it (the
 * mockup's veil) and asks the compositor for a real background blur behind
 * the glass (Android 12+, when the device has cross-window blur enabled).
 */
class ControlCenterActivity : ComponentActivity() {
    private lateinit var controller: ControlCenterController
    /** v0.3.5: close slides the panel back into its side, then finishes. */
    private var closePanel: (() -> Unit)? = null
    private var finishNow = false
    private var closing = false

    /** 1 mockup px in device px: the mockup is a 1920px-wide landscape screen. */
    private val mockScale: Float
        get() {
            val dm = resources.displayMetrics
            return ccMockScale(dm)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = ControlCenterController(applicationContext, lifecycleScope, { finish() }) { applyWindow() }
        controller.start()
        window.setBackgroundDrawable(ColorDrawable(AColor.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0f) // v0.4.0: fades in with the slide (.home-veil rgba(8,7,12,.5))
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        CcPanelState.set(true)
        setFinishOnTouchOutside(true)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        applyWindow()
        setContent {
            StickNavEffect()
            val ui = controller.ui
            val slide = remember { Animatable(1f) }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            LaunchedEffect(Unit) {
                val reduce = CcRefreshFlags.reduceMotion
                slide.animateTo(0f, tween(if (reduce) 0 else if (CcRefreshFlags.glass) 420 else 220, easing = if (CcRefreshFlags.glass) CcEase else androidx.compose.animation.core.LinearEasing))
            }
            // v0.4.0: the whole window slides (panel, blur haze and veil
            // together) instead of only the panel content inside a static
            // blurred window.
            LaunchedEffect(Unit) {
                androidx.compose.runtime.snapshotFlow { slide.value }.collect { applySlide(it) }
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                closePanel = {
                    scope.launch {
                        CcPanelState.set(false)
                        slide.animateTo(1f, tween(if (CcRefreshFlags.reduceMotion) 0 else if (CcRefreshFlags.glass) 280 else 220, easing = if (CcRefreshFlags.glass) CcCloseEase else androidx.compose.animation.core.LinearEasing))
                        finishNow = true
                        finish()
                    }
                }
                onDispose { closePanel = null }
            }
            OverlayRuntime.host().ProvideChrome(controller.controllerType) {
            CompositionLocalProvider(
                LocalDensity provides Density(mockScale, 1f),
                LocalCcControllerType provides controller.controllerType
            ) {
                val right = ui.config.panelSide == PanelSide.RIGHT
                Box(Modifier.fillMaxSize(), contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) {
                    ControlCenterPanel(
                        ui, controller,
                        Modifier,
                        drawHandle = true,
                        handleInside = true,
                    )
                }
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.refresh()
    }

    /** v0.4.0: slide progress (1 = tucked into the side, 0 = open). */
    private var slideProgress = 1f
    private var windowWidth = 0

    private fun applyWindow() {
        val cfg = controller.ui.config
        val panelPx = if (CcRefreshFlags.glass) CcRefreshWidth else cfg.panelWidth.px
        val w = (panelPx * mockScale).toInt().coerceAtMost((resources.displayMetrics.widthPixels * 0.72f).toInt())
        windowWidth = w
        window.setLayout(w, WindowManager.LayoutParams.MATCH_PARENT)
        window.setGravity((if (cfg.panelSide == PanelSide.RIGHT) Gravity.END else Gravity.START) or Gravity.TOP)
        applySlide(slideProgress)
    }

    /**
     * v0.4.0: move the window itself with the slide, so the blurred haze
     * behind the glass travels with the panel, and fade the veil and blur
     * with it. x is measured from the docked edge, so a negative x pushes the
     * window past that edge for either side.
     */
    private fun applySlide(p: Float) {
        slideProgress = p
        runCatching {
            val open = 1f - p
            window.attributes = window.attributes.apply {
                x = -(p * windowWidth).toInt()
                dimAmount = (if (CcRefreshFlags.glass) 0.57f else 0.5f) * open
            }
            if (Build.VERSION.SDK_INT >= 31) {
                window.setBackgroundBlurRadius((28 * mockScale * open).toInt())
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!closing) CcPanelState.set(true)
    }

    override fun onStop() {
        CcPanelState.set(false)
        super.onStop()
    }

    override fun onDestroy() {
        CcPanelState.set(false)
        super.onDestroy()
    }

    override fun finish() {
        // v0.3.5: first time through, slide the panel back into the side it
        // opened from (the reverse of the open animation). The old path
        // finished immediately, so the activity used a default exit that
        // looked like the panel dropped off the bottom.
        if (finishNow) {
            super.finish()
            @Suppress("DEPRECATION") overridePendingTransition(0, 0)
            return
        }
        if (closing) return
        closing = true
        CcPanelState.set(false)
        val closer = closePanel
        if (closer != null) { closer(); return }
        finishNow = true
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private var yDown = false

    private var holdAFired = false

    /** True when this A event belongs to a hold on the Wi-Fi / Bluetooth tile (list opened once). */
    private fun holdAOpensList(event: KeyEvent): Boolean {
        val tile = CcOpenFocus.tile
        if (tile != TileId.WIFI && tile != TileId.BLUETOOTH && tile != TileId.STICK) { if (event.action == KeyEvent.ACTION_UP) holdAFired = false; return holdAFired }
        if (event.action == KeyEvent.ACTION_DOWN && (event.isLongPress || event.eventTime - event.downTime >= 500L) && !holdAFired) {
            holdAFired = true
            controller.openTileList(tile)
            return true
        }
        if (holdAFired) {
            if (event.action == KeyEvent.ACTION_UP) holdAFired = false
            return true
        }
        return false
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Odin fix: after a D-pad move, scroll the focused control or edit cursor into view.
        if (event.keyCode in intArrayOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) CcScrollFollow.follow(controller.ui.view == CcView.EDIT)
        val ui = controller.ui
        // Build 35: edit mode runs on the controller's own cursor, not Compose focus.
        if (ui.view == CcView.EDIT && controller.handleEditKey(event)) return true
        val down = event.action == KeyEvent.ACTION_DOWN
        if (CcPanelState.ccGamerCardOpen) {
            if (event.keyCode == KeyEvent.KEYCODE_BUTTON_B || event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (down && event.repeatCount == 0) CcPanelState.ccGamerCardOpen = false
                return true
            }
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                if (down && event.repeatCount == 0) when (ui.view) {
                    CcView.OPEN -> if (CcPanelState.overlayMenuOpen) CcPanelState.overlayMenuOpen = false else if (ui.stickDetail) controller.closeStickDetail() else if (ui.wifiDetail) controller.closeWifiDetail() else finish()
                    CcView.EDIT -> controller.cancelEdit()
                    CcView.CURVE -> controller.backFromCurve()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                if (down && event.repeatCount == 0) {
                    when (ui.view) {
                        CcView.OPEN -> controller.enterEdit()
                        // v0.4.0 (31): Y only ever picks up the highlighted tile. It never saves or selects.
                        CcView.EDIT -> controller.focusedTile?.let { yDown = true; controller.pick(it) }
                        CcView.CURVE -> {}
                    }
                } else if (!down && yDown) { yDown = false; controller.pick(null) }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                if (down && event.repeatCount == 0) when (ui.view) {
                    CcView.CURVE -> controller.curveReset()
                    CcView.EDIT -> controller.focusedTile?.let { controller.removeTile(it) }
                        ?: controller.focusedSection?.let { controller.removeSection(it) }
                    else -> {}
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (down && ui.view == CcView.EDIT) controller.doneEdit()
                if (down && ui.view == CcView.CURVE) controller.curveSave()
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                // D-pad down dead zone: open view up/down moves by grid geometry first.
                if (ui.view == CcView.OPEN && !ui.wifiDetail && !ui.stickDetail && CcScrollFollow.focused != null &&
                    (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || event.keyCode == KeyEvent.KEYCODE_DPAD_UP)
                ) {
                    if (!down) return true
                    if (CcScrollFollow.moveVertical(event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN)) {
                        CcScrollFollow.follow(false)
                        return true
                    }
                }
                if (ui.view == CcView.EDIT && ui.picked != null) {
                    if (down) controller.moveFocusedBy(
                        when (event.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                            KeyEvent.KEYCODE_DPAD_UP -> -5; else -> 5
                        }
                    )
                    return true
                }
            }
            KeyEvent.KEYCODE_BUTTON_A -> {
                // Dec 16: hold A on the focused Wi-Fi or Bluetooth tile opens its list.
                if (ui.view == CcView.OPEN && holdAOpensList(event)) return true
                if (ui.view == CcView.EDIT && ui.picked != null) return true
                if (ui.view == CcView.EDIT && (controller.focusedTile != null || controller.focusedSection != null)) {
                    if (down) controller.doneEdit()
                    return true
                }
                // A = activate the focused control (Compose clicks on DPAD_CENTER).
                return super.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState))
            }
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        /** v0.3.3: the whole panel is drawn this much bigger than the 1920px mockup (about 1.2x the 0.3.2 size). */
        const val CC_SCALE = 1.45f
    }
}
