package com.overclocked.launcher.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.KeyguardManager
import android.content.pm.ServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.ui.screens.LockScreenActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Custom lock screen (v0.1.13) — the part Android allows.
 *
 * What this is: when the display wakes while the device is locked,
 * the service shows [LockScreenActivity] OVER the system keyguard
 * (setShowWhenLocked). The activity is a wake screen only: it never
 * dismisses the keyguard and never authenticates anyone. Swiping up
 * finishes it, and the system lock — swipe / pattern / PIN /
 * fingerprint — is right underneath, exactly as stock Android.
 *
 * Why a foreground service: on Android 10+ a background app cannot
 * start an activity when the screen turns on. Holding
 * SYSTEM_ALERT_WINDOW ("Display over other apps") is a documented
 * exemption from the background-activity-launch restriction, and a
 * foreground service keeps the process — and the SCREEN_ON receiver —
 * alive while the device sleeps. The service runs only while the
 * lock screen is enabled in Settings.
 *
 * What this is NOT: a keyguard replacement. The service never calls
 * requestDismissKeyguard, never implements its own PIN/pattern, and
 * never touches KeyguardManager beyond asking whether the device is
 * currently locked. If the overlay permission is missing, the service
 * simply never starts the activity.
 *
 * 0.5.2 (fingerprint fix): when the user has opted in to
 * [LockScreenAccessibilityService], the lock screen is drawn as an
 * accessibility overlay instead of an activity, so it no longer covers
 * the keyguard and fingerprint unlock stays armed while it shows. This
 * service still owns the screen on/off watching either way; the activity
 * remains the fallback when the accessibility service is off.
 */
class LockScreenService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: LauncherRepository

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> onScreenOn()
                Intent.ACTION_SCREEN_OFF -> LockScreenCoordinator.onScreenOff()
                Intent.ACTION_USER_PRESENT -> LockScreenCoordinator.onUserPresent()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = LauncherRepository(applicationContext)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        LockScreenCoordinator.finish()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onScreenOn() {
        if (LockScreenCoordinator.isShowing) return
        scope.launch {
            // Only over a locked device: if the keyguard is not
            // showing (no lock set, or already unlocked), there is
            // nothing to cover — stay out of the way.
            val enabled = runCatching { repository.lockScreenEnabled.first() }.getOrDefault(false)
            if (!enabled) return@launch
            val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            if (!keyguard.isKeyguardLocked) return@launch
            // Fingerprint fix (0.5.2): prefer the accessibility overlay,
            // which leaves the keyguard uncovered so the fingerprint
            // sensor stays armed. Fall back to the activity when the
            // accessibility service is off or the overlay cannot show —
            // never both at once (isShowing was checked above, and the
            // overlay only reports success once its window is up).
            if (LockScreenAccessibilityService.instance?.showOverlay() == true) return@launch
            val activityIntent = Intent(this@LockScreenService, LockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(activityIntent) }
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Lock screen",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Keeps the custom lock screen ready" }
            manager.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Rift lock screen is on")
            .setContentText("Shows over the system lock screen when the display wakes")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "overclocked_lock_screen"
        private const val NOTIFICATION_ID = 4201
    }
}

/** Starts the service after a reboot when the lock screen is enabled. */
class LockScreenBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // Best effort: on API 34 a background FGS start from boot is
        // covered by the SYSTEM_ALERT_WINDOW exemption, but if the
        // system still refuses, the launcher syncs again the first
        // time home opens — nothing is lost.
        LockScreenController.sync(context)
    }
}

/**
 * Starts / stops the lock-screen service to match the Settings
 * toggle. Safe to call from anywhere: it checks the toggle and the
 * overlay permission before starting, and never throws.
 */
object LockScreenController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Bring the service in line with the saved toggle (call on boot, on home open, and after the toggle changes). */
    fun sync(context: Context) {
        scope.launch {
            val appContext = context.applicationContext
            val repository = LauncherRepository(appContext)
            val enabled = runCatching { repository.lockScreenEnabled.first() }.getOrDefault(false)
            if (enabled && com.overclocked.launcher.data.Permissions.canDrawOverlays(appContext)) {
                start(appContext)
            } else {
                stop(appContext)
            }
        }
    }

    fun start(context: Context) {
        runCatching {
            val intent = Intent(context.applicationContext, LockScreenService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.applicationContext.startForegroundService(intent)
            } else {
                context.applicationContext.startService(intent)
            }
        }
    }

    fun stop(context: Context) {
        runCatching {
            context.applicationContext.stopService(
                Intent(context.applicationContext, LockScreenService::class.java)
            )
        }
    }
}
