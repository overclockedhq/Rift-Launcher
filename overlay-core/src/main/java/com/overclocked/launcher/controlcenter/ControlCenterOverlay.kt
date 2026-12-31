package com.overclocked.launcher.controlcenter

import android.content.Context
import android.util.Log
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.boundsInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * v0.4.0 (32), item 15: the control center as a real overlay window.
 *
 * Starting an Activity put the panel in front of the game's activity, so the
 * game got onPause and lost window focus, and emulators (XenDroid Plus, Eden)
 * paused. This draws the same panel into a window added with
 * WindowManager instead, flagged FLAG_NOT_FOCUSABLE:
 *  - no Activity starts, so the game's activity never leaves RESUMED;
 *  - a not-focusable window never takes input focus, so the game never gets
 *    onWindowFocusChanged(false) either;
 *  - touch goes to the panel (the window is full screen: a tap on the dimmed
 *    area closes it), because not-focusable windows still receive touches.
 * Keys are not delivered to a not-focusable window, so the accessibility
 * service's key filter ([ScreenshotService.onKeyEvent]) forwards d-pad and
 * buttons here while the panel is open ([handleKey]).
 *
 * Window type: TYPE_ACCESSIBILITY_OVERLAY from the accessibility service when
 * it is running (no extra permission, draws above other overlays), else
 * TYPE_APPLICATION_OVERLAY (Display over other apps) from the edge handle.
 */
object ControlCenterOverlay {
    private var holder: Holder? = null

    val isOpen: Boolean get() = holder != null

    /** True while the overlay window itself holds input focus (edit or curve views). */
    val windowFocusable: Boolean get() = runCatching { holder?.windowFocusable() ?: false }.getOrDefault(false)

    /** Key routed in from outside the overlay window (accessibility filter or MainActivity). */
    fun dispatchExternalKey(event: KeyEvent): Boolean = handleKey(event)

    private const val TAG = "RiftOverlay"
    private const val PREFS = "rift_overlay_guard"

    /**
     * Crash sentinel (0.4.0 build 33). A failure while the overlay's first frame
     * composes happens after addView returns, on the main looper, where no
     * try/catch can see it. So the sentinel is written (synchronously) before an
     * attempt and cleared once the panel has survived 1.5 s. If the next attempt
     * finds it still set, the previous one killed the process: the overlay is
     * switched off for this app version and the Activity panel is used instead.
     */
    private fun guardPrefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun versionCode(c: Context): Long = runCatching {
        val i = c.packageManager.getPackageInfo(c.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else @Suppress("DEPRECATION") i.versionCode.toLong()
    }.getOrDefault(0L)

    fun disabledByGuard(c: Context): Boolean = runCatching {
        val p = guardPrefs(c)
        val v = versionCode(c)
        if (p.getBoolean("pending", false)) {
            // The last attempt never reached "survived": it crashed the process.
            p.edit().putBoolean("pending", false).putLong("disabled_for", v).commit()
            Log.w(TAG, "previous overlay attempt crashed; overlay disabled for version $v, using the Activity panel")
        }
        p.getLong("disabled_for", -1L) == v
    }.getOrDefault(false)

    private fun markPending(c: Context) { runCatching { guardPrefs(c).edit().putBoolean("pending", true).commit() } }
    private fun clearPending(c: Context) { runCatching { guardPrefs(c).edit().putBoolean("pending", false).apply() } }

    /**
     * Opens the panel as an overlay. Returns false when no overlay window can be
     * added on this device/permission set, or when anything at all goes wrong:
     * callers then start the Activity panel, so opening the panel never crashes the launcher.
     */
    fun open(context: Context): Boolean {
        if (holder != null) return true
        return try {
            if (!OverlayRuntime.host(context).shouldDrawOverlay(context)) return false
            if (disabledByGuard(context)) return false
            val svc = ScreenshotService.instance
            val (ctx, type) = when {
                svc != null -> svc to WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                Settings.canDrawOverlays(context) -> context to WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else -> return false
            }
            val h = Holder(ctx, type)
            markPending(ctx)
            if (!h.attach()) { clearPending(ctx); return false }
            holder = h
            true
        } catch (t: Throwable) {
            Log.w(TAG, "overlay failed to open, falling back to the Activity panel", t)
            runCatching { clearPending(context) }
            holder = null
            runCatching { CcPanelState.set(false) }
            false
        }
    }

    fun toggle(context: Context): Boolean = if (isOpen) { close(); true } else open(context)

    fun close() { runCatching { holder?.requestClose() } }

    /** Key from the accessibility key filter. True when the panel consumed it. */
    fun handleKey(event: KeyEvent): Boolean = try {
        holder?.handleKey(event) ?: false
    } catch (t: Throwable) {
        Log.w(TAG, "overlay key handling failed; closing the panel", t)
        runCatching { holder?.forceClose() }
        true
    }

    private class Holder(private val ctx: Context, private val type: Int) :
        LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        private val vms = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = vms

        private val wm = ctx.getSystemService(WindowManager::class.java)
        private var view: android.widget.FrameLayout? = null
        private var compose: ComposeView? = null
        private var delivering = false
        private var lp: WindowManager.LayoutParams? = null
        private lateinit var controller: ControlCenterController
        private var closing by mutableStateOf(false)
        private var yDown = false

        private val mockScale: Float
            get() {
                val dm = ctx.resources.displayMetrics
                return ccMockScale(dm)
            }

        fun attach(): Boolean = try {
            attachInner()
        } catch (t: Throwable) {
            Log.w(TAG, "overlay attach failed", t)
            forceClose()
            false
        }

        private fun attachInner(): Boolean {
            saved.performAttach()
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            controller = ControlCenterController(ctx.applicationContext, lifecycle.coroutineScope, { requestClose() }) {}
            val cv = ComposeView(ctx).apply {
                setViewTreeLifecycleOwner(this@Holder)
                setViewTreeSavedStateRegistryOwner(this@Holder)
                setViewTreeViewModelStoreOwner(this@Holder)
                isFocusable = true
                isFocusableInTouchMode = true
                setContent { PanelContent() }
            }
            // ComposeView is final, so a thin root takes key events first. In edit mode the
            // window is focusable (see PanelContent), and a d-pad that arrives as a hat axis is
            // turned into key events by this window; they reach the controller from here.
            val v = object : android.widget.FrameLayout(ctx) {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    if (!delivering && handleKey(event)) return true
                    return super.dispatchKeyEvent(event)
                }
            }.apply {
                setViewTreeLifecycleOwner(this@Holder)
                setViewTreeSavedStateRegistryOwner(this@Holder)
                setViewTreeViewModelStoreOwner(this@Holder)
                addView(cv, android.widget.FrameLayout.LayoutParams(-1, -1))
            }
            compose = cv
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
                // NOT_FOCUSABLE is the point: the game keeps window focus and stays resumed.
                // Keys reach the panel through the accessibility key filter or MainActivity.
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = android.view.Gravity.TOP or android.view.Gravity.START
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                title = "RiftControlCenter"
            }
            val ok = runCatching { wm.addView(v, params) }.isSuccess
            if (!ok) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                return false
            }
            view = v; lp = params
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            CcPanelState.set(true)
            controller.start()
            controller.refresh()
            v.post { runCatching { v.requestFocus() } }
            return true
        }

        /** Tears everything down immediately (no animation); safe to call at any point, any number of times. */
        fun forceClose() {
            val v = view
            view = null
            if (v != null) {
                runCatching { wm.removeView(v) }
                runCatching { compose?.disposeComposition() }
                compose = null
            }
            runCatching {
                if (registry.currentState != Lifecycle.State.DESTROYED) {
                    if (registry.currentState == Lifecycle.State.INITIALIZED) registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                    registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                }
            }
            runCatching { vms.clear() }
            runCatching { CcPanelState.set(false) }
            clearPending(ctx)
            if (holder === this) holder = null
        }

        fun requestClose() { if (!closing) { closing = true; CcPanelState.set(false) } }

        private fun detach() {
            if (view == null) return
            forceClose()
        }

        @androidx.compose.runtime.Composable
        private fun PanelContent() {
            val slide = remember { Animatable(1f) }
            val ui = controller.ui
            val right = ui.config.panelSide == PanelSide.RIGHT
            LaunchedEffect(Unit) { slide.animateTo(0f, tween(if (CcRefreshFlags.reduceMotion) 0 else if (CcRefreshFlags.glass) 420 else 220, easing = if (CcRefreshFlags.glass) CcEase else androidx.compose.animation.core.LinearEasing)) }
            // First frames composed and the panel is still alive: the crash sentinel can go.
            LaunchedEffect(Unit) { delay(1500); clearPending(ctx) }
            LaunchedEffect(closing) {
                if (closing) {
                    // Give focus and touches back to the app/game underneath as the close starts.
                    val l = lp
                    val hv = view
                    if (l != null && hv != null) runCatching {
                        l.flags = l.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        wm.updateViewLayout(hv, l)
                    }
                    slide.animateTo(1f, tween(if (CcRefreshFlags.reduceMotion) 0 else if (CcRefreshFlags.glass) 280 else 220, easing = if (CcRefreshFlags.glass) CcCloseEase else androidx.compose.animation.core.LinearEasing)); detach()
                }
            }
            // Put the focus ring on the control center's own controls when it opens.
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(260)
                if (closing) return@LaunchedEffect
                val top = CcScrollFollow.items.entries
                    .filter { it.value.isAttached }
                    .minByOrNull { val b = it.value.boundsInRoot(); b.top * 100000f + b.left }
                    ?.key
                if (top != null) {
                    runCatching { CcScrollFollow.focusRequesters[top]?.requestFocus() }
                    CcScrollFollow.focused = top
                }
            }
            // Viewing the panel keeps the game focused (NOT_FOCUSABLE). Edit and curve views take
            // focus for the d-pad, and give it back when returning to the open view.
            LaunchedEffect(ui.view) {
                val l = lp ?: return@LaunchedEffect
                val v = view ?: return@LaunchedEffect
                if (closing) return@LaunchedEffect
                val wantFocus = ui.view != CcView.OPEN
                runCatching {
                    l.flags = if (wantFocus) l.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                    else l.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    wm.updateViewLayout(v, l)
                    if (wantFocus) v.requestFocus()
                }
            }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= 31) {
                    androidx.compose.runtime.snapshotFlow { slide.value }.collect { p ->
                        val l = lp ?: return@collect
                        val v = view ?: return@collect
                        runCatching {
                            l.flags = l.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                            l.blurBehindRadius = (28 * mockScale * (1f - p)).toInt()
                            wm.updateViewLayout(v, l)
                        }
                    }
                }
            }
            val dm = ctx.resources.displayMetrics
            val maxPanelDp = (dm.widthPixels * 0.62f / mockScale).dp
            OverlayRuntime.host().ProvideChrome(controller.controllerType) {
            CompositionLocalProvider(
                LocalDensity provides Density(mockScale, 1f),
                LocalCcControllerType provides controller.controllerType,
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(Color(0xFF050408).copy(alpha = (if (CcRefreshFlags.glass) 0.57f else 0.5f) * (1f - slide.value)))
                        .pointerInput(Unit) { detectTapGestures { requestClose() } },
                    contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(
                        Modifier.widthIn(max = maxPanelDp)
                            .graphicsLayer { translationX = (if (right) 1f else -1f) * slide.value * size.width }
                            // Taps on the panel's own blank areas must not reach the closing scrim.
                            .pointerInput(Unit) { detectTapGestures { } }
                    ) {
                        ControlCenterPanel(ui, controller, Modifier, drawHandle = true, handleInside = true)
                    }
                }
            }
            }
        }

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

        fun windowFocusable(): Boolean =
            ::controller.isInitialized && !closing && controller.ui.view != CcView.OPEN

        fun handleKey(event: KeyEvent): Boolean {
            // Odin fix: after a D-pad move, scroll the focused control or edit cursor into view.
            if (event.keyCode in intArrayOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)) CcScrollFollow.follow(controller.ui.view == CcView.EDIT)
            val ui = controller.ui
            if (CcPanelState.ccGamerCardOpen) {
                if (event.keyCode == KeyEvent.KEYCODE_BUTTON_B || event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) CcPanelState.ccGamerCardOpen = false
                    return true
                }
            }
            if (ui.view == CcView.EDIT) return controller.handleEditKey(event)
            val down = event.action == KeyEvent.ACTION_DOWN
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                    if (down && event.repeatCount == 0) when (ui.view) {
                        CcView.OPEN -> if (CcPanelState.overlayMenuOpen) CcPanelState.overlayMenuOpen = false else if (ui.stickDetail) controller.closeStickDetail() else if (ui.wifiDetail) controller.closeWifiDetail() else requestClose()
                        CcView.EDIT -> controller.cancelEdit()
                        CcView.CURVE -> controller.backFromCurve()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    if (down && event.repeatCount == 0) {
                        when (ui.view) {
                            CcView.OPEN -> controller.enterEdit()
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
                    if (ui.view == CcView.EDIT && ui.picked != null) {
                        if (down) controller.movePickedBy(
                            when (event.keyCode) {
                                KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                                KeyEvent.KEYCODE_DPAD_UP -> -5; else -> 5
                            }
                        )
                        return true
                    }
                    // D-pad down dead zone: open view up/down moves by grid geometry first.
                    if (ui.view == CcView.OPEN && !ui.wifiDetail && !ui.stickDetail &&
                        (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || event.keyCode == KeyEvent.KEYCODE_DPAD_UP) &&
                        CcScrollFollow.focused != null
                    ) {
                        if (down && CcScrollFollow.moveVertical(event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN)) {
                            CcScrollFollow.follow(false)
                            return true
                        }
                        if (!down) return true
                    }
                    deliver(event)
                    return true // the game must not also move
                }
                KeyEvent.KEYCODE_BUTTON_A -> {
                    // Dec 16: hold A on the focused Wi-Fi or Bluetooth tile opens its list.
                    if (ui.view == CcView.OPEN && holdAOpensList(event)) return true
                    if (ui.view == CcView.EDIT && ui.picked != null) return true
                    if (ui.view == CcView.EDIT && (controller.focusedTile != null || controller.focusedSection != null)) {
                        if (down) controller.doneEdit()
                        return true
                    }
                    deliver(KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState))
                    return true
                }
            }
            return false
        }

        /** Hands a key to Compose's focus system directly: the window itself never has input focus. */
        private fun deliver(e: KeyEvent) {
            val v = view ?: return
            if (!v.hasFocus()) runCatching { v.requestFocus() }
            delivering = true
            try { runCatching { v.dispatchKeyEvent(e) } } finally { delivering = false }
        }
    }
}
