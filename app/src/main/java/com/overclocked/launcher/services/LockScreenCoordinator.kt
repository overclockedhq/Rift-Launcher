package com.overclocked.launcher.services

import android.app.Activity
import java.lang.ref.WeakReference

/**
 * Lets the lock-screen service finish the lock-screen activity
 * (screen off, or the user unlocked behind it). The activity and the
 * service run in the same process, so a weak reference is enough —
 * and it can never keep a dead activity alive.
 */
object LockScreenCoordinator {
    private var activityRef: WeakReference<Activity>? = null

    val isShowing: Boolean
        get() = activityRef?.get()?.let { !it.isFinishing && !it.isDestroyed } == true

    fun register(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    fun unregister(activity: Activity) {
        if (activityRef?.get() === activity) activityRef = null
    }

    fun finish() {
        activityRef?.get()?.finish()
    }
}
