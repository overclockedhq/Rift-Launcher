package com.overclocked.launcher.controlcenter

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches the regular Discord Android app for an ongoing voice call.
 *
 * Discord posts a persistent notification while a DM, group, or server
 * voice call is live, with Mute / Deafen / Disconnect actions. This
 * monitor reads that notification. It does not join the call, does not
 * open the microphone, and does not invent speaking state.
 *
 * Needs notification access. Without that grant the snapshot stays empty.
 */
object DiscordAppCallMonitor {
    const val DISCORD_PACKAGE = "com.discord"

    data class Snapshot(
        val active: Boolean = false,
        val title: String = "",
        val text: String = "",
        val muted: Boolean = false,
        val deafened: Boolean = false,
        val canMute: Boolean = false,
        val canDeafen: Boolean = false,
        val canLeave: Boolean = false,
        val connectedAtMs: Long? = null,
        val key: String = "",
    )

    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = _state.asStateFlow()

    @Volatile private var muteIntent: PendingIntent? = null
    @Volatile private var deafenIntent: PendingIntent? = null
    @Volatile private var leaveIntent: PendingIntent? = null
    @Volatile private var firstSeenMs: Long? = null

    fun onPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != DISCORD_PACKAGE) return
        if (!isVoiceCallNotification(sbn)) {
            if (_state.value.key == sbn.key) clear()
            return
        }
        val notification = sbn.notification
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val actions = notification.actions?.toList().orEmpty()
        val mute = findAction(actions, MUTE_LABELS)
        val unmute = findAction(actions, UNMUTE_LABELS)
        val deafen = findAction(actions, DEAFEN_LABELS)
        val undeafen = findAction(actions, UNDEAFEN_LABELS)
        val leave = findAction(actions, LEAVE_LABELS)
        muteIntent = (unmute ?: mute)?.actionIntent
        deafenIntent = (undeafen ?: deafen)?.actionIntent
        leaveIntent = leave?.actionIntent
        val seen = firstSeenMs ?: System.currentTimeMillis().also { firstSeenMs = it }
        val chrono = notification.`when`.takeIf { notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && it > 0L }
        _state.value = Snapshot(
            active = true,
            title = title.ifBlank { "Discord call" },
            text = text,
            muted = unmute != null,
            deafened = undeafen != null,
            canMute = muteIntent != null,
            canDeafen = deafenIntent != null,
            canLeave = leaveIntent != null,
            connectedAtMs = chrono ?: seen,
            key = sbn.key,
        )
        DiscordCallOverlayService.syncSoon()
    }

    fun onRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != DISCORD_PACKAGE) return
        if (_state.value.key == sbn.key || isVoiceCallNotification(sbn)) clear()
    }

    fun onListenerGone() {
        clear()
    }

    fun mute(): Boolean = send(muteIntent)
    fun deafen(): Boolean = send(deafenIntent)
    fun leave(): Boolean = send(leaveIntent)

    fun isVoiceCallNotification(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != DISCORD_PACKAGE) return false
        val notification = sbn.notification
        if (notification.category == Notification.CATEGORY_CALL) return true
        val labels = notification.actions?.map { it.title?.toString().orEmpty().lowercase() }.orEmpty()
        if (labels.any { label -> actionMatches(label, LEAVE_LABELS + MUTE_LABELS + UNMUTE_LABELS + DEAFEN_LABELS + UNDEAFEN_LABELS) }) {
            return true
        }
        if (!sbn.isOngoing) return false
        val extras = notification.extras
        val blob = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty(),
        ).joinToString(" ").lowercase()
        return VOICE_HINTS.any { it in blob }
    }

    private fun findAction(actions: List<Notification.Action>, labels: List<String>): Notification.Action? =
        actions.firstOrNull { action ->
            actionMatches(action.title?.toString().orEmpty().lowercase(), labels)
        }

    private fun actionMatches(title: String, labels: List<String>): Boolean =
        labels.any { title == it || title.startsWith("$it ") }

    private fun send(intent: PendingIntent?): Boolean {
        if (intent == null) return false
        return runCatching { intent.send(); true }.getOrDefault(false)
    }

    private fun clear() {
        muteIntent = null
        deafenIntent = null
        leaveIntent = null
        firstSeenMs = null
        _state.value = Snapshot()
    }

    private val MUTE_LABELS = listOf("mute")
    private val UNMUTE_LABELS = listOf("unmute")
    private val DEAFEN_LABELS = listOf("deafen")
    private val UNDEAFEN_LABELS = listOf("undeafen")
    private val LEAVE_LABELS = listOf("disconnect", "leave", "hang up", "hangup")
    private val VOICE_HINTS = listOf("voice connected", "voice call", "in a call", "rtc connected", "ongoing call")
}
