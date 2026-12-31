package com.overclocked.launcher.ui.components

import android.content.Context
import android.graphics.PixelFormat
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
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
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * System overlay that carries the same split-edge launch scene as the
 * in-window layer. Attached transparent at 0 ms, then shown at 260 ms
 * so the app can come forward at 320 ms under a continuous frame.
 */
object DiveVeilOverlay {
    private const val TAG = "DiveVeilOverlay"

    private var host: VeilHost? = null
    private var windowManager: WindowManager? = null

    val isShowing: Boolean get() = host != null

    fun show(context: Context, accentArgb: Int = 0xFFE05C5C.toInt(), transparent: Boolean = false): Boolean {
        if (host != null) {
            host?.accentArgb = accentArgb
            if (!transparent) host?.view?.alpha = 1f
            return true
        }
        if (!Settings.canDrawOverlays(context)) {
            Log.d(TAG, "show skipped: overlay permission not granted")
            return false
        }
        return runCatching {
            val appContext = context.applicationContext
            val wm = appContext.getSystemService(WindowManager::class.java) ?: return false
            val veil = VeilHost(appContext, accentArgb)
            veil.view.alpha = if (transparent) 0f else 1f
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                title = "RiftDiveVeil"
            }
            veil.start()
            wm.addView(veil.view, params)
            windowManager = wm
            host = veil
            Log.d(TAG, "show veil=overlay transparent=$transparent")
            true
        }.getOrElse {
            Log.w(TAG, "show failed, caller falls back to in-window veil: ${it.message}")
            host?.destroy()
            host = null
            windowManager = null
            false
        }
    }

    fun presentLaunch(state: ResumeUiState, accentArgb: Int) {
        val veil = host ?: return
        veil.accentArgb = accentArgb
        veil.state = state
        veil.startedAt = SystemClock.uptimeMillis() - state.diveElapsedMs.toLong()
        veil.view.alpha = 1f
        veil.view.invalidate()
    }

    suspend fun awaitPresented() {
        val veil = host?.view ?: return
        withTimeoutOrNull(120) {
            suspendCancellableCoroutine { cont ->
                veil.post { if (cont.isActive) cont.resume(Unit) }
            }
        }
        delay(16)
    }

    suspend fun fadeOutAndRemove(durationMs: Long = 230L) {
        val veil = host?.view ?: return
        val start = SystemClock.uptimeMillis()
        while (true) {
            val t = ((SystemClock.uptimeMillis() - start).toFloat() / durationMs).coerceIn(0f, 1f)
            val eased = ResumeLaunch.Reveal.transform(t)
            veil.alpha = 1f - eased
            if (t >= 1f) break
            delay(8)
        }
        veil.alpha = 0f
        hide()
    }

    fun hide() {
        val veil = host ?: return
        host = null
        veil.view.alpha = 0f
        runCatching { windowManager?.removeView(veil.view) }
        veil.destroy()
        windowManager = null
        Log.d(TAG, "hide veil removed")
    }
}

private class VeilHost(context: Context, accentArgb: Int) :
    LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    var accentArgb: Int = accentArgb
    var state: ResumeUiState? = null
    var startedAt: Long = 0L

    val view: ComposeView = ComposeView(context).apply {
        setViewTreeLifecycleOwner(this@VeilHost)
        setViewTreeSavedStateRegistryOwner(this@VeilHost)
        setViewTreeViewModelStoreOwner(this@VeilHost)
        setContent {
            var ms by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(Unit) {
                while (true) {
                    withFrameNanos {
                        val live = state
                        ms = if (startedAt > 0L) {
                            (SystemClock.uptimeMillis() - startedAt).toFloat()
                        } else {
                            live?.diveElapsedMs ?: 0f
                        }
                        live?.diveElapsedMs = ms
                    }
                }
            }
            val live = state
            Canvas(Modifier.fillMaxSize()) {
                if (live == null) return@Canvas
                live.diveElapsedMs = ms
                val unit = if (live.diveUnit > 0.01f) live.diveUnit else size.width / 1920f
                drawLaunchScene(live, riftResumePalette(androidx.compose.ui.graphics.Color(accentArgb)), unit)
            }
        }
    }

    fun start() {
        saved.performAttach()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        runCatching {
            if (registry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
        store.clear()
    }
}
