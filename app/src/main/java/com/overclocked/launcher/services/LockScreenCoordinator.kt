package com.overclocked.launcher.services

import android.app.Activity
import java.lang.ref.WeakReference

/**
 * Lets the lock-screen service finish whichever lock screen is showing —
 * the activity, or (0.5.2, fingerprint fix) the accessibility overlay —
 * on screen off or when the user unlocks behind it. Everything runs in
 * the same process, so weak references / plain flags are enough, and
 * nothing here can keep a dead activity alive.
 */
object LockScreenCoordinator {

    private var activityRef: WeakReference<Activity>? = null

    /** Set by [LockScreenAccessibilityService] while its overlay window is up. */
    @Volatile
    var overlayShowing: Boolean = false

    /**
     * The showing lock screen's "swipe up" action, registered by the
     * content while it is composed. The overlay host has no
     * OnBackPressedDispatcher, so its window key handler routes Back / B
     * here instead. Null when no lock screen is showing.
     */
    @Volatile
    var dismissRequest: (() -> Unit)? = null

    /**
     * Back / B / Escape from the overlay host. Returns to Unlock when
     * another item is focused; from Unlock it requests unlock.
     */
    @Volatile
    var backRequest: (() -> Unit)? = null

    /** True while the lock-screen widget picker is open. */
    @Volatile
    var pickerOpen: Boolean = false

    @Volatile
    var closePicker: (() -> Unit)? = null

    // A game/notification tapped on the overlay lock screen: the overlay
    // slides away to reveal the system keyguard, and this runs once the
    // user actually unlocks. Cleared on screen off so a stale tap can
    // never launch something on a later unlock.
    private var pendingAfterUnlock: (() -> Unit)? = null

    val isShowing: Boolean
        get() = overlayShowing ||
            activityRef?.get()?.let { !it.isFinishing && !it.isDestroyed } == true

    fun register(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    fun unregister(activity: Activity) {
        if (activityRef?.get() === activity) activityRef = null
    }

    /** Remember [action] to run on the next unlock (overlay mode only). */
    fun runAfterUnlock(action: () -> Unit) {
        pendingAfterUnlock = action
    }

    /** The user unlocked (ACTION_USER_PRESENT): tear down, then run any pending tap. */
    fun onUserPresent() {
        finish()
        val pending = pendingAfterUnlock
        pendingAfterUnlock = null
        pending?.invoke()
    }

    /** Screen went off: tear down and drop any pending tap. */
    fun onScreenOff() {
        pendingAfterUnlock = null
        finish()
    }

    fun finish() {
        activityRef?.get()?.finish()
        LockScreenAccessibilityService.instance?.hideOverlay()
    }
}
