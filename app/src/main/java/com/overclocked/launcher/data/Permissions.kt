package com.overclocked.launcher.data

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.overclocked.launcher.services.LauncherNotificationListener

/**
 * Permission / grant status checks for the first-run setup flow
 * (v0.1.6). Every item here is something the launcher actually
 * uses — nothing is listed that the launcher does not need:
 *
 * - Default home app: without it the launcher is just an app, and
 *   the physical Home key will not return here.
 * - Notification access: the R2 panel's notifications list.
 * - Modify system settings (WRITE_SETTINGS): the R2 brightness slider.
 * - Do Not Disturb access: the R2 Do Not Disturb toggle.
 * - Bluetooth (BLUETOOTH_CONNECT): the R2 Bluetooth toggle.
 *
 * Backgrounds, GIF live wallpapers, photos and ROM folders go
 * through the system file picker (SAF), which grants per-file
 * access with no runtime permission. POST_NOTIFICATIONS (v0.4.2)
 * is declared in the manifest for the update alert; the launcher
 * posts no other notifications of its own.
 *
 * 0.5.6 exception: the Recent captures home widget reads the
 * user's screenshots and screen recordings from MediaStore, which
 * needs READ_MEDIA_IMAGES / READ_MEDIA_VIDEO. Those are NOT part
 * of the setup flow — they are requested only when the widget
 * itself is tapped, with the rationale written on the widget.
 */
object Permissions {

    /** Is this launcher the current default home app? */
    fun isDefaultHome(context: Context): Boolean {
        return runCatching {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        }.getOrDefault(false)
    }

    /** Intent that opens the system home-app chooser (ROLE_HOME). */
    fun homeRoleIntent(context: Context): Intent? {
        return runCatching {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
        }.getOrNull()
    }

    /** Notification-listener access (R2 panel notifications). */
    fun hasNotificationAccess(context: Context): Boolean =
        runCatching { LauncherNotificationListener.isEnabled(context) }.getOrDefault(false)

    /** WRITE_SETTINGS (R2 brightness slider). */
    fun canWriteSettings(context: Context): Boolean =
        runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    /** Notification-policy access (R2 Do Not Disturb toggle). */
    fun hasDndAccess(context: Context): Boolean {
        return runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            manager.isNotificationPolicyAccessGranted
        }.getOrDefault(false)
    }

    /** BLUETOOTH_CONNECT runtime permission (R2 Bluetooth toggle). */
    fun hasBluetoothConnect(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    /** READ_MEDIA_IMAGES (0.5.6 Recent captures widget: screenshot thumbnails). */
    fun hasMediaImagesAccess(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED

    /** READ_MEDIA_VIDEO (0.5.6 Recent captures widget: screen-recording thumbnails). */
    fun hasMediaVideoAccess(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED

    /** Both media grants the Recent captures widget asks for. */
    fun hasMediaAccess(context: Context): Boolean =
        hasMediaImagesAccess(context) && hasMediaVideoAccess(context)

    /** System page where notification access is granted. */
    fun notificationAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * "Display over other apps" (v0.1.13): the custom lock screen
     * needs it — holding SYSTEM_ALERT_WINDOW is the documented
     * exemption that lets the lock-screen service start its activity
     * when the display wakes. Without it the lock screen simply
     * never appears; the system lock is unaffected.
     */
    fun canDrawOverlays(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    /** System page where "display over other apps" is granted. */
    fun overlayPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /** System page where "modify system settings" is granted. */
    fun writeSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /** System page where Do Not Disturb access is granted. */
    fun dndAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
