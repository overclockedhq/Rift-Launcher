package com.overclocked.launcher.services

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import com.overclocked.launcher.data.LauncherRepository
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
import com.overclocked.launcher.ui.screens.LockScreenContent
import kotlinx.coroutines.delay

/**
 * Lock screen as an accessibility overlay (0.5.2) — the fingerprint fix.
 *
 * The problem: [com.overclocked.launcher.ui.screens.LockScreenActivity]
 * shows over the system keyguard with setShowWhenLocked, which marks the
 * keyguard "covered" — and Android switches non-under-display fingerprint
 * sensors (the Odin 3's power-button reader) OFF while the keyguard is
 * covered. So fingerprint unlock never worked while Rift's lock screen was
 * showing; the user had to swipe up first, then use the sensor.
 *
 * The fix: when the user opts in (Settings → Controls & panels →
 * Fingerprint unlock), the same lock-screen content is drawn in a
 * TYPE_ACCESSIBILITY_OVERLAY window instead. Accessibility overlays draw
 * above the keyguard without covering it, so the fingerprint sensor stays
 * armed and unlocks straight through Rift's lock screen.
 *
 * Boundaries, same as the activity version: this never dismisses the
 * keyguard, never authenticates anyone, and never reads screen content
 * (canRetrieveWindowContent=false, no key filtering, no gestures). The
 * service exists only to host the overlay window. When it is not enabled,
 * [LockScreenService] falls back to the activity exactly as before.
 *
 * Swipe-up in overlay mode slides Rift's screen away and reveals the
 * system keyguard underneath (fingerprint / PIN), instead of asking the
 * system for credential entry the way the activity does — an overlay has
 * no activity to hand requestDismissKeyguard. A tapped game/notification
 * is remembered and launched once the user actually unlocks
 * ([LockScreenCoordinator.runAfterUnlock]).
 */
class LockScreenAccessibilityService : AccessibilityService() {

    private var holder: Holder? = null

    val isOverlayShowing: Boolean get() = holder != null

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        hideOverlay()
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideOverlay()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    /**
     * Shows the lock screen overlay. Returns false when it cannot (already
     * showing counts as true; crash-guard tripped or window add failed
     * counts as false) so the caller can fall back to the activity.
     */
    fun showOverlay(): Boolean {
        if (holder != null) return true
        return try {
            if (disabledByGuard(this)) return false
            val h = Holder(this)
            markPending(this)
            if (!h.attach()) {
                clearPending(this)
                return false
            }
            holder = h
            LockScreenCoordinator.overlayShowing = true
            true
        } catch (t: Throwable) {
            Log.w(TAG, "lock overlay failed to show, falling back to the activity", t)
            runCatching { clearPending(this) }
            holder = null
            LockScreenCoordinator.overlayShowing = false
            false
        }
    }

    /** Removes the overlay immediately (no animation); safe to call any number of times. */
    fun hideOverlay() {
        val h = holder ?: return
        holder = null
        LockScreenCoordinator.overlayShowing = false
        runCatching { h.detach() }
    }

    /**
     * One overlay window + its Compose host, mirroring the control center
     * overlay's Holder (ControlCenterOverlay): a service has no lifecycle
     * owners of its own, so the holder provides them per showing.
     */
    private inner class Holder(private val ctx: Context) :
        LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        private val vms = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = vms

        private val wm = ctx.getSystemService(WindowManager::class.java)
        private var view: FrameLayout? = null
        private var compose: ComposeView? = null

        fun attach(): Boolean = try {
            attachInner()
        } catch (t: Throwable) {
            Log.w(TAG, "lock overlay attach failed", t)
            detach()
            false
        }

        private fun attachInner(): Boolean {
            saved.performAttach()
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            val cv = ComposeView(ctx).apply {
                setViewTreeLifecycleOwner(this@Holder)
                setViewTreeSavedStateRegistryOwner(this@Holder)
                setViewTreeViewModelStoreOwner(this@Holder)
                isFocusable = true
                isFocusableInTouchMode = true
                setContent {
                    // First frames composed and the overlay is still alive:
                    // the crash sentinel can go (same guard as the control
                    // center overlay).
                    LaunchedEffect(Unit) {
                        delay(1500)
                        clearPending(ctx)
                    }
                    val repository = remember { LauncherRepository(ctx.applicationContext) }
                    val uiScale by repository.uiScale.collectAsState(initial = LauncherRepository.DEFAULT_UI_SCALE)
                    val baseDensity = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides androidx.compose.ui.unit.Density(
                            density = baseDensity.density * uiScale,
                            fontScale = baseDensity.fontScale * uiScale,
                        ),
                    ) {
                    LockScreenContent(
                        onClose = { hideOverlay() },
                        // An overlay has no activity for requestDismissKeyguard:
                        // returning false tells the content to slide away and
                        // reveal the system keyguard underneath.
                        requestSystemUnlock = { _, _ -> false },
                        useBackHandler = false,
                        dialogPicker = false,
                    )
                    }
                }
            }
            // ComposeView is final, so a thin root takes key events first:
            // Back / B / Escape mean "swipe up" (reveal the system lock),
            // exactly like Back in the activity version. Everything else
            // falls through to Compose focus (d-pad, stick via StickNav).
            val v = object : FrameLayout(ctx) {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
                        (event.keyCode == KeyEvent.KEYCODE_BACK ||
                            event.keyCode == KeyEvent.KEYCODE_BUTTON_B ||
                            event.keyCode == KeyEvent.KEYCODE_ESCAPE)
                    ) {
                        if (LockScreenCoordinator.pickerOpen) {
                            LockScreenCoordinator.closePicker?.invoke()
                        } else {
                            (LockScreenCoordinator.backRequest ?: LockScreenCoordinator.dismissRequest)?.invoke()
                        }
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                }
            }.apply {
                setViewTreeLifecycleOwner(this@Holder)
                setViewTreeSavedStateRegistryOwner(this@Holder)
                setViewTreeViewModelStoreOwner(this@Holder)
                addView(cv, FrameLayout.LayoutParams(-1, -1))
            }
            compose = cv
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                // Focusable on purpose: the lock screen takes touch, d-pad
                // and stick input. Unlike the activity it does not cover
                // the keyguard, so fingerprint stays armed underneath.
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = android.view.Gravity.TOP or android.view.Gravity.START
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                title = "RiftLockScreen"
            }
            val ok = runCatching { wm.addView(v, params) }.isSuccess
            if (!ok) {
                registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                return false
            }
            view = v
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            v.post { runCatching { v.requestFocus() } }
            return true
        }

        fun detach() {
            val v = view
            view = null
            if (v != null) {
                runCatching { wm.removeView(v) }
                runCatching { compose?.disposeComposition() }
                compose = null
            }
            runCatching {
                if (registry.currentState != Lifecycle.State.DESTROYED) {
                    if (registry.currentState == Lifecycle.State.INITIALIZED) {
                        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                    }
                    registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                }
            }
            runCatching { vms.clear() }
            clearPending(ctx)
        }
    }

    companion object {
        private const val TAG = "RiftLockOverlay"
        private const val PREFS = "rift_lock_overlay_guard"

        @Volatile
        var instance: LockScreenAccessibilityService? = null

        /** Is this service switched on in Accessibility settings? */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = "${context.packageName}/${LockScreenAccessibilityService::class.java.name}"
            val meShort = "${context.packageName}/.services.LockScreenAccessibilityService"
            return enabled.split(':').any { it.equals(me, true) || it.equals(meShort, true) }
        }

        // Crash sentinel, same idea as ControlCenterOverlay's guard: a
        // failure while the overlay's first frame composes happens on the
        // main looper where no try/catch can see it. The sentinel is written
        // before a showing and cleared once it has survived 1.5 s; if the
        // next showing finds it still set, the previous one killed the
        // process, so the overlay is switched off for this app version and
        // the activity lock screen is used instead. A lock screen must
        // never crash-loop.
        private fun guardPrefs(c: Context) =
            c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun versionCode(c: Context): Long = runCatching {
            val i = c.packageManager.getPackageInfo(c.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) i.longVersionCode
            else @Suppress("DEPRECATION") i.versionCode.toLong()
        }.getOrDefault(0L)

        private fun disabledByGuard(c: Context): Boolean = runCatching {
            val p = guardPrefs(c)
            val v = versionCode(c)
            if (p.getBoolean("pending", false)) {
                p.edit().putBoolean("pending", false).putLong("disabled_for", v).commit()
                Log.w(TAG, "previous lock overlay attempt crashed; overlay disabled for version $v, using the activity")
            }
            p.getLong("disabled_for", -1L) == v
        }.getOrDefault(false)

        private fun markPending(c: Context) {
            runCatching { guardPrefs(c).edit().putBoolean("pending", true).commit() }
        }

        private fun clearPending(c: Context) {
            runCatching { guardPrefs(c).edit().putBoolean("pending", false).apply() }
        }
    }
}
