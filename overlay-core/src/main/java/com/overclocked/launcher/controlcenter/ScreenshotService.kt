package com.overclocked.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Accessibility service for the control center.
 * - v0.2.4: GLOBAL_ACTION_TAKE_SCREENSHOT for the Screenshot tile/button.
 * - v0.3.4: the control center over ANY app or emulator. It filters key
 *   events for one combo only: hold Select, press R3. That R3 press (down
 *   and up) is consumed and opens [ControlCenterActivity]; every other key,
 *   including Select itself, passes through to the game untouched.
 */
class ScreenshotService : AccessibilityService() {
    private var scope: CoroutineScope? = null
    @Volatile private var shortcutOn = true
    private var selectDown = false
    private var swallowR3Up = false

    override fun onServiceConnected() {
        instance = this
        scope?.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { CcRepository(applicationContext).config.collect { shortcutOn = it.controllerShortcut } }
        }
    }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; scope?.cancel(); scope = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; scope?.cancel(); scope = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // v0.4.0 (32): while the overlay panel is open it has no input focus (so the
        // game under it stays focused and running); its keys arrive here instead.
        if (ControlCenterOverlay.isOpen) {
            if (event.keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR && selectDown) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) ControlCenterOverlay.close()
                if (event.action == KeyEvent.ACTION_DOWN) swallowR3Up = true else swallowR3Up = false
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_BUTTON_SELECT) { selectDown = event.action == KeyEvent.ACTION_DOWN; return false }
            // Open view: the window is NOT_FOCUSABLE so the game keeps running; route keys here.
            // Edit and curve views are focusable and get their own keys, so do not forward twice.
            if (ControlCenterOverlay.windowFocusable) return false
            return ControlCenterOverlay.dispatchExternalKey(event)
        }
        // Discord compact panel: same not-focusable overlay pattern as the
        // Control Center, so the game keeps running while B / A / d-pad work.
        if (DiscordCallOverlay.panelOpen) {
            return DiscordCallOverlay.handleKey(event)
        }
        if (!shortcutOn) return false
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                selectDown = event.action == KeyEvent.ACTION_DOWN
                return false // the game still sees Select
            }
            KeyEvent.KEYCODE_BUTTON_THUMBR -> {
                if (event.action == KeyEvent.ACTION_DOWN && selectDown) {
                    if (event.repeatCount == 0) openControlCenter(this)
                    swallowR3Up = true
                    return true
                }
                if (event.action == KeyEvent.ACTION_UP && swallowR3Up) {
                    swallowR3Up = false
                    return true
                }
            }
        }
        return false
    }

    companion object {
        @Volatile var instance: ScreenshotService? = null
        /** Waits for the panel to animate away, then shoots. */
        fun takeAfter(ms: Long) {
            Handler(Looper.getMainLooper()).postDelayed({
                instance?.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            }, ms)
        }

        fun openControlCenter(context: Context) {
            if (!OverlayRuntime.host(context).shouldDrawOverlay(context)) return
            // v0.4.0 (32): an overlay window, never an Activity, so the game underneath is not paused.
            if (ControlCenterOverlay.toggle(context)) return
            runCatching {
                context.startActivity(
                    Intent(context, ControlCenterActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                )
            }
        }

        /** Is this service switched on in Accessibility settings? */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = "${context.packageName}/${ScreenshotService::class.java.name}"
            val meShort = "${context.packageName}/.controlcenter.ScreenshotService"
            return enabled.split(':').any { it.equals(me, true) || it.equals(meShort, true) }
        }
    }
}
