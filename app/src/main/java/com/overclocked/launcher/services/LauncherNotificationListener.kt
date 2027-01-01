package com.overclocked.launcher.services

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.overclocked.launcher.controlcenter.DiscordAppCallMonitor
import com.overclocked.launcher.controlcenter.DiscordCallOverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One posted device notification, as shown in the quick-settings panel. */
data class PostedNotification(
    val packageName: String,
    val title: String,
    val text: String,
    val postedMs: Long,
    /** Unique key for this posted notification (from [StatusBarNotification.key]). */
    val key: String = "",
    /**
     * The notification's own tap action, when it has one. Sent when the
     * user taps the notification in the quick-settings panel; if it is
     * null (or sending it fails) the panel falls back to launching the
     * posting app's launcher activity instead.
     */
    val contentIntent: PendingIntent? = null,
    /** [android.app.Notification.visibility]: public, private, or secret. */
    val visibility: Int = android.app.Notification.VISIBILITY_PRIVATE,
    /** Ranking importance, when the listener has ranking data. */
    val rankingImportance: Int = 0,
)

/**
 * Notification listener (v0.1.5, item 22): feeds the quick-settings
 * panel's notifications list. It only runs once the user grants
 * notification access in system settings — the panel surfaces that
 * grant step instead of silently showing nothing. The list is
 * in-memory only (latest 20) and never leaves the device.
 *
 * v0.2.0, item 15: the panel can now clear all notifications (see
 * [clearAllNotifications]) and open the app that posted one (each
 * [PostedNotification] carries its [StatusBarNotification] content
 * intent, with a launch-the-package fallback).
 */
class LauncherNotificationListener : NotificationListenerService() {

    companion object {
        private val _notifications = MutableStateFlow<List<PostedNotification>>(emptyList())
        val notifications: StateFlow<List<PostedNotification>> = _notifications

        // The live service instance, so the panel can dismiss
        // notifications without holding a service reference itself.
        // Set in onCreate, cleared in onDestroy.
        private var instance: LauncherNotificationListener? = null

        /** Whether the user has granted this listener in system settings. */
        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver, "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, LauncherNotificationListener::class.java)
            return flat.split(":").any { it == component.flattenToString() }
        }

        /**
         * Dismiss every posted notification (v0.2.0, item 15 — the
         * panel's "Clear all"). Cancelling through the live service
         * removes them from the status bar; the list is also cleared
         * here immediately so the panel updates at once, and
         * [onNotificationRemoved] prunes the same entries as the
         * system confirms each dismissal.
         */
        fun clearAllNotifications() {
            runCatching { instance?.cancelAllNotifications() }
            _notifications.value = emptyList()
        }

        /**
         * Dismiss ONE notification (v0.2.3, bug 36): cancels it through
         * the live service so it leaves the system shade too, and prunes
         * it locally at once. If the listener isn't running, only the
         * local prune happens (same edge as [clearAllNotifications]).
         */
        fun cancelNotification(note: PostedNotification) {
            if (note.key.isNotBlank()) {
                runCatching { instance?.cancelNotification(note.key) }
            }
            _notifications.value = _notifications.value.filterNot {
                if (note.key.isNotBlank()) it.key == note.key else it == note
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        if (instance == this) instance = null
        DiscordAppCallMonitor.onListenerGone()
        super.onDestroy()
    }

    /** v0.3.0: show what is already in the shade when access is granted / the service reconnects. */
    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            activeNotifications?.forEach { DiscordAppCallMonitor.onPosted(it) }
            activeNotifications?.sortedByDescending { it.postTime }?.take(20)?.reversed()?.forEach { onNotificationPosted(it) }
        }
        DiscordCallOverlayService.sync(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        DiscordAppCallMonitor.onPosted(sbn)
        DiscordCallOverlayService.sync(this)
        // Ongoing "android" notifications are mostly persistent
        // system noise — except storage ones (Chris, Dec 12: his
        // external SSD's USB-drive notification must show so A can
        // open it into Files). Storage notifications carry a
        // storage/usb/media channel id.
        if (sbn.isOngoing && sbn.packageName == "android") {
            val channel = sbn.notification.channelId?.lowercase() ?: ""
            val isStorage = listOf("storage", "usb", "media", "volume").any { it in channel }
            if (!isStorage) return
        }
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString() ?: ""
        val ranking = android.service.notification.NotificationListenerService.Ranking()
        val importance = runCatching {
            if (currentRanking.getRanking(sbn.key, ranking)) ranking.importance else 0
        }.getOrDefault(0)
        val item = PostedNotification(
            packageName = sbn.packageName,
            title = title,
            text = text,
            postedMs = sbn.postTime,
            key = sbn.key,
            contentIntent = sbn.notification.contentIntent,
            visibility = sbn.notification.visibility,
            rankingImportance = importance,
        )
        _notifications.value = (listOf(item) + _notifications.value)
            .distinctBy { it.key.ifBlank { it.packageName + it.title + it.text } }
            .take(20)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        DiscordAppCallMonitor.onRemoved(sbn)
        DiscordCallOverlayService.sync(this)
        _notifications.value = _notifications.value.filterNot {
            it.key == sbn.key ||
                (it.packageName == sbn.packageName && it.postedMs == sbn.postTime)
        }
    }
}
