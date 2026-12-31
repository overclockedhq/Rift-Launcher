package com.overclocked.launcher.volume

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import kotlin.math.roundToInt

internal enum class VolumeStream(
    val streamType: Int,
    val tabLabel: String,
    val compactLabel: String,
    val description: String,
) {
    MEDIA(
        AudioManager.STREAM_MUSIC,
        "Media",
        "MEDIA",
        "Volume for games, music and video.",
    ),
    RING(
        AudioManager.STREAM_RING,
        "Ring",
        "RING",
        "Adjusts the volume of incoming calls.",
    ),
    NOTIFICATIONS(
        AudioManager.STREAM_NOTIFICATION,
        "Notifications",
        "ALERTS",
        "Adjusts the volume of notification sounds.",
    ),
}

internal data class StreamLevel(
    val index: Int,
    val min: Int,
    val max: Int,
    val percent: Int,
    val muted: Boolean,
)

/**
 * Reads and writes the three overlay streams. Flags stay 0 so the stock
 * volume panel is not shown. Ring and notification writes that Do Not
 * Disturb blocks throw SecurityException and are skipped.
 */
internal class VolumeAudio(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val keyguard = app.getSystemService(KeyguardManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val savedUnmute = IntArray(VolumeStream.entries.size) { -1 }
    private var observing = false
    private var onChange: (() -> Unit)? = null

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == VOLUME_CHANGED_ACTION) onChange?.invoke()
        }
    }

    private val settingsObserver = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) {
            onChange?.invoke()
        }
    }

    fun inCall(): Boolean {
        val mode = audio.mode
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    fun locked(): Boolean = keyguard?.isKeyguardLocked == true

    fun level(stream: VolumeStream): StreamLevel {
        val type = stream.streamType
        val min = runCatching { audio.getStreamMinVolume(type) }.getOrDefault(0)
        val max = runCatching { audio.getStreamMaxVolume(type) }.getOrDefault(15).coerceAtLeast(min + 1)
        val index = runCatching { audio.getStreamVolume(type) }.getOrDefault(min).coerceIn(min, max)
        val muted = runCatching { audio.isStreamMute(type) }.getOrDefault(false) || index <= min
        val span = (max - min).coerceAtLeast(1)
        val percent = (((index - min) * 100f) / span).roundToInt().coerceIn(0, 100)
        return StreamLevel(index, min, max, if (muted) 0 else percent, muted)
    }

    fun adjust(stream: VolumeStream, raise: Boolean): StreamLevel {
        val current = level(stream)
        if (!raise && current.muted) return current
        if (raise && current.muted) {
            unmute(stream)
        }
        val direction = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        try {
            audio.adjustStreamVolume(stream.streamType, direction, 0)
        } catch (e: SecurityException) {
            Log.i(TAG, "adjust skipped for ${stream.tabLabel}: ${e.message}")
        }
        val next = level(stream)
        if (!next.muted && next.index > next.min) {
            savedUnmute[stream.ordinal] = next.index
        }
        return next
    }

    fun setPercent(stream: VolumeStream, percent: Int): StreamLevel {
        val current = level(stream)
        val span = (current.max - current.min).coerceAtLeast(1)
        val index = current.min + ((percent.coerceIn(0, 100) / 100f) * span).roundToInt()
        return setIndex(stream, index)
    }

    fun setIndex(stream: VolumeStream, index: Int): StreamLevel {
        val current = level(stream)
        val target = index.coerceIn(current.min, current.max)
        try {
            audio.setStreamVolume(stream.streamType, target, 0)
        } catch (e: SecurityException) {
            Log.i(TAG, "set skipped for ${stream.tabLabel}: ${e.message}")
        }
        val next = level(stream)
        if (!next.muted && next.index > next.min) {
            savedUnmute[stream.ordinal] = next.index
        }
        return next
    }

    fun toggleMute(stream: VolumeStream): StreamLevel {
        val current = level(stream)
        return if (current.muted) unmute(stream) else mute(stream)
    }

    fun mute(stream: VolumeStream): StreamLevel {
        val current = level(stream)
        if (current.index > current.min) savedUnmute[stream.ordinal] = current.index
        try {
            audio.setStreamVolume(stream.streamType, current.min, 0)
        } catch (e: SecurityException) {
            Log.i(TAG, "mute skipped for ${stream.tabLabel}: ${e.message}")
        }
        return level(stream)
    }

    fun unmute(stream: VolumeStream): StreamLevel {
        val current = level(stream)
        val restore = savedUnmute[stream.ordinal].takeIf { it > current.min }
            ?: (current.min + 1).coerceAtMost(current.max)
        try {
            audio.setStreamVolume(stream.streamType, restore, 0)
        } catch (e: SecurityException) {
            Log.i(TAG, "unmute skipped for ${stream.tabLabel}: ${e.message}")
        }
        return level(stream)
    }

    fun startObserving(listener: () -> Unit) {
        onChange = listener
        if (observing) return
        observing = true
        val filter = IntentFilter(VOLUME_CHANGED_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(volumeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            app.registerReceiver(volumeReceiver, filter)
        }
        app.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, settingsObserver)
    }

    fun stopObserving() {
        if (!observing) return
        observing = false
        onChange = null
        runCatching { app.unregisterReceiver(volumeReceiver) }
        runCatching { app.contentResolver.unregisterContentObserver(settingsObserver) }
    }

    companion object {
        const val TAG = "RiftVolume"
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
    }
}
