package com.overclocked.launcher.volume

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * System-wide volume keys. Only KEYCODE_VOLUME_UP and KEYCODE_VOLUME_DOWN
 * are consumed, and only while the overlay is enabled, the device is
 * unlocked, and no call is active. Every received volume key is logged
 * under RiftVolume so firmware interception can be checked on device.
 */
class VolumeAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var window: VolumeOverlayWindow? = null

    override fun onServiceConnected() {
        instance = this
        serviceInfo = serviceInfo?.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        VolumeSession.attach(this, VolumeSession.Host.SERVICE)
        window = VolumeOverlayWindow(this)
        Log.i(VolumeAudio.TAG, "service connected, filter keys=${serviceInfo?.flags}")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val volume = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN
        val expandedNav = VolumeSession.state.value.visible &&
            VolumeSession.state.value.expanded &&
            (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)
        if (!volume && !expandedNav) return false

        if (volume) {
            Log.i(
                VolumeAudio.TAG,
                "service received key=${KeyEvent.keyCodeToString(code)} action=${event.action} repeat=${event.repeatCount}",
            )
        }

        if (!VolumePrefs.enabled(this)) {
            if (volume) Log.i(VolumeAudio.TAG, "service passing key through, overlay disabled")
            return false
        }
        val audio = VolumeSession.audioOrNull() ?: VolumeAudio(this)
        if (audio.inCall() || audio.locked()) {
            if (volume) {
                Log.i(
                    VolumeAudio.TAG,
                    "service passing key through, inCall=${audio.inCall()} locked=${audio.locked()}",
                )
            }
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            val raise = code == KeyEvent.KEYCODE_VOLUME_UP
            val left = code == KeyEvent.KEYCODE_DPAD_LEFT
            main.post {
                if (volume) {
                    VolumeSession.onVolumeKey(raise)
                    window?.show()
                } else if (VolumeSession.state.value.expanded) {
                    VolumeSession.cycleStream(if (left) -1 else 1)
                    window?.show()
                }
            }
        }
        if (volume) Log.i(VolumeAudio.TAG, "service consumed ${KeyEvent.keyCodeToString(code)}")
        return true
    }

    fun showOverlay() {
        window?.show()
    }

    private fun shutdown() {
        window?.detach()
        window = null
        VolumeSession.detach(VolumeSession.Host.SERVICE)
        if (instance === this) instance = null
        Log.i(VolumeAudio.TAG, "service disconnected")
    }

    companion object {
        @Volatile
        var instance: VolumeAccessibilityService? = null

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val me = "${context.packageName}/${VolumeAccessibilityService::class.java.name}"
            val meShort = "${context.packageName}/.volume.VolumeAccessibilityService"
            return enabled.split(':').any { it.equals(me, true) || it.equals(meShort, true) }
        }
    }
}
