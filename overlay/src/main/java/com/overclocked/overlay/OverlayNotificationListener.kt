package com.overclocked.overlay

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.overclocked.launcher.controlcenter.DiscordAppCallMonitor
import com.overclocked.launcher.controlcenter.DiscordCallOverlayService

/**
 * Notification access for the standalone overlay app. Used to see the
 * regular Discord app's ongoing voice-call notification so the in-game
 * Discord overlay can appear over a game.
 */
class OverlayNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { activeNotifications?.forEach { DiscordAppCallMonitor.onPosted(it) } }
        DiscordCallOverlayService.sync(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        DiscordAppCallMonitor.onPosted(sbn)
        DiscordCallOverlayService.sync(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        DiscordAppCallMonitor.onRemoved(sbn)
        DiscordCallOverlayService.sync(this)
    }

    override fun onDestroy() {
        DiscordAppCallMonitor.onListenerGone()
        super.onDestroy()
    }

    companion object {
        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ) ?: return false
            val component = ComponentName(context, OverlayNotificationListener::class.java)
            return flat.split(":").any { it == component.flattenToString() }
        }
    }
}
