package com.overclocked.launcher.controlcenter

import android.app.Application
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.cancel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/**
 * Build 33: opening the overlay must never throw out of ControlCenterOverlay.open
 * (callers fall back to the Activity panel when it returns false), and the crash
 * sentinel must switch the overlay off after an attempt that killed the process.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ControlCenterOverlayTest {
    private lateinit var app: Application

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        ShadowSettings.setCanDrawOverlays(true)
        app.getSharedPreferences("rift_overlay_guard", 0).edit().clear().commit()
        ControlCenterOverlay.close()
    }

    @Test fun openNeverThrows_andInflatesWithLifecycleOwners() {
        // Whatever the outcome (true: overlay shown, false: caller falls back), no exception escapes.
        val opened = ControlCenterOverlay.open(app)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("overlay should open and compose without the StackOverflow regression", opened)
        assertTrue(ControlCenterOverlay.isOpen)
        run {
            ControlCenterOverlay.close()
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2))
        }
    }

    @Test fun keyHandlingNeverThrows() {
        ControlCenterOverlay.open(app)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        ControlCenterOverlay.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))
        ControlCenterOverlay.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A))
        ControlCenterOverlay.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_B))
    }

    @Test fun sentinelDisablesOverlayAfterACrashedAttempt() {
        // A leftover "pending" flag means the last attempt never survived its first frames.
        app.getSharedPreferences("rift_overlay_guard", 0).edit().putBoolean("pending", true).commit()
        assertTrue(ControlCenterOverlay.disabledByGuard(app))
        assertFalse(ControlCenterOverlay.open(app))
        assertFalse(ControlCenterOverlay.isOpen)
    }

    @Test fun clusterSectionFallsBackWhenClusterTuneIsMissing() {
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate + kotlinx.coroutines.SupervisorJob())
        var closed = 0
        val c = ControlCenterController(app, scope, { closed++ }) {}
        c.start()
        c.refresh()
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        org.junit.Assert.assertEquals(ClusterPhase.NOT_INSTALLED, c.ui.cluster.phase)
        c.openClusterTune()   // not installed: must not throw or close, just explain
        org.junit.Assert.assertEquals(0, closed)
        org.junit.Assert.assertNotNull(c.ui.message)
        c.clusterMode(1)      // must not throw either
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        org.junit.Assert.assertEquals(ClusterPhase.NOT_INSTALLED, c.ui.cluster.phase)
        scope.cancel()
    }
}
