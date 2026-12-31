package com.overclocked.launcher.volume

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.flow.first
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.overclocked.launcher.data.LauncherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * TYPE_ACCESSIBILITY_OVERLAY host. The window is only as large as the
 * overlay, so touches outside it pass through and dismiss the panel.
 */
internal class VolumeOverlayWindow(private val service: VolumeAccessibilityService) :
    LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val vms = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vms

    private val wm = service.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var root: FrameLayout? = null
    private var compose: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var attached = false
    private var lifecycleStarted = false

    init {
        scope.launch {
            VolumeSession.state.collectLatest { state ->
                if (state.visible || state.hiding) {
                    ensureAttached()
                    updateLayout(state.expanded)
                } else if (attached) {
                    hideWindow()
                }
            }
        }
    }

    fun show() {
        ensureAttached()
        updateLayout(VolumeSession.state.value.expanded)
    }

    fun detach() {
        hideWindow()
        runCatching {
            if (registry.currentState != Lifecycle.State.DESTROYED &&
                registry.currentState != Lifecycle.State.INITIALIZED
            ) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
        runCatching { vms.clear() }
        scope.cancel()
    }

    private fun hideWindow() {
        val view = root
        root = null
        params = null
        if (view != null) {
            runCatching { wm.removeView(view) }
            runCatching { compose?.disposeComposition() }
            compose = null
        }
        attached = false
        runCatching {
            if (registry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            }
            if (registry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
        }
    }

    private fun ensureAttached() {
        if (attached) return
        try {
            attachInner()
        } catch (t: Throwable) {
            Log.w(VolumeAudio.TAG, "overlay attach failed", t)
            hideWindow()
        }
    }

    private fun attachInner() {
        if (!lifecycleStarted) {
            saved.performAttach()
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleStarted = true
        }
        val cv = ComposeView(service).apply {
            setViewTreeLifecycleOwner(this@VolumeOverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@VolumeOverlayWindow)
            setViewTreeViewModelStoreOwner(this@VolumeOverlayWindow)
            setContent {
                val state by VolumeSession.state.collectAsState()
                VolumeOverlayPanel(
                    state = state,
                    uiScale = rememberUiScale(service),
                    inApp = false,
                )
            }
        }
        val holder = object : FrameLayout(service) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    VolumeSession.beginHide()
                    return true
                }
                VolumeSession.bumpInput()
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@VolumeOverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@VolumeOverlayWindow)
            setViewTreeViewModelStoreOwner(this@VolumeOverlayWindow)
            addView(cv, FrameLayout.LayoutParams(-1, -1))
        }
        compose = cv
        val blur = blurAvailable()
        VolumeSession.setBlurEnabled(blur)
        val lp = layoutParams(VolumeSession.state.value.expanded, blur)
        val ok = runCatching { wm.addView(holder, lp) }.isSuccess
        if (!ok) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            return
        }
        root = holder
        params = lp
        attached = true
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    private fun updateLayout(expanded: Boolean) {
        val view = root ?: return
        val lp = params ?: return
        val next = layoutParams(expanded, VolumeSession.state.value.blurEnabled)
        if (lp.width == next.width && lp.height == next.height) return
        lp.width = next.width
        lp.height = next.height
        lp.x = next.x
        runCatching { wm.updateViewLayout(view, lp) }
    }

    private fun layoutParams(expanded: Boolean, blur: Boolean): WindowManager.LayoutParams {
        val metrics = service.resources.displayMetrics
        val scale = overlayScale(metrics.widthPixels, metrics.heightPixels, currentUiScale(service))
        val widthPx = ((if (expanded) 360f else 80f) * scale).toInt().coerceAtLeast(1)
        val heightPx = (432f * scale).toInt().coerceAtLeast(1)
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (blur && Build.VERSION.SDK_INT >= 31) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }
        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            title = "RiftVolume"
            if (blur && Build.VERSION.SDK_INT >= 31) {
                blurBehindRadius = (16f * scale).toInt().coerceAtLeast(1)
            }
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun blurAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return runCatching { wm.isCrossWindowBlurEnabled }.getOrDefault(false)
    }
}

internal fun overlayScale(widthPx: Int, heightPx: Int, uiScale: Float): Float {
    val fit = minOf(widthPx / 1920f, heightPx / 1080f).coerceAtLeast(0.2f)
    return fit * uiScale.coerceIn(0.5f, 1.4f)
}

internal fun currentUiScale(context: Context): Float {
    return runCatching {
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeoutOrNull(200) {
                LauncherRepository(context.applicationContext).uiScale.first()
            }
        }
    }.getOrNull() ?: LauncherRepository.DEFAULT_UI_SCALE
}

@androidx.compose.runtime.Composable
internal fun rememberUiScale(context: Context): Float {
    val repo = androidx.compose.runtime.remember {
        LauncherRepository(context.applicationContext)
    }
    val scale by repo.uiScale.collectAsState(initial = LauncherRepository.DEFAULT_UI_SCALE)
    return scale
}
