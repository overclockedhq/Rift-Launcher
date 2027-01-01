package com.overclocked.launcher.data

import androidx.compose.ui.geometry.Rect
import com.overclocked.launcher.ui.components.ResumeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Resume animation trigger: the dive must arm on the tap, wait
 * for the pre-#247 handoff, and fully reset when Rift returns.
 */
class ResumeDiveTriggerTest {
    @Test
    fun resumeTapArmsDiveImmediately() {
        val state = ResumeUiState()
        val bounds = Rect(40f, 80f, 400f, 260f)
        state.overlayOffset = androidx.compose.ui.geometry.Offset(0f, 10f)

        state.beginResumeDive("game:zelda", bounds)

        assertTrue(state.diveActive)
        assertTrue(state.diveCapturing)
        assertTrue(state.diveInProgress())
        assertEquals("game:zelda", state.diveTargetKey)
        assertEquals(0f, state.diveElapsedMs)
        assertEquals(bounds.translate(0f, -10f), state.diveBounds)
    }

    @Test
    fun fireDelayMatchesPre247Handoff() {
        assertEquals(320L, ResumeLogic.diveFireDelayMs(reduced = false, canOverlay = true))
        assertEquals(580L, ResumeLogic.diveFireDelayMs(reduced = false, canOverlay = false))
        assertEquals(0L, ResumeLogic.diveFireDelayMs(reduced = true, canOverlay = true))
    }

    @Test
    fun returnClearsDiveAndCaptureSoTheNextResumeCanArm() {
        val state = ResumeUiState()
        state.beginResumeDive("game:zelda", Rect(0f, 0f, 100f, 80f))
        state.diveFired = true
        state.diveOverlayLive = true
        state.diveElapsedMs = 240f

        state.clearDiveState()

        assertFalse(state.diveActive)
        assertFalse(state.diveCapturing)
        assertFalse(state.diveInProgress())
        assertFalse(state.diveFired)
        assertFalse(state.diveOverlayLive)
        assertEquals(0f, state.diveElapsedMs)

        state.beginResumeDive("game:zelda", Rect(0f, 0f, 100f, 80f))
        assertTrue(state.diveActive)
    }

    @Test
    fun sealArmsOnReturnFromTheTrackedGame() {
        val session = PlaySession(
            targetKey = "game:zelda",
            startedEpochMs = 0,
            packageName = "com.retroarch",
            gameActivityClass = "com.retroarch.browser.retroactivity.RetroActivityFuture",
            frontendClass = "com.retroarch.browser.mainmenu.MainMenuActivity",
            suspendedAtEpochMs = 0,
            suspendedTotalMs = 0,
        )
        val snapshot = ResumeLogic.LeaveSnapshot(
            targetKey = "game:zelda",
            packageName = "com.retroarch",
            taskId = 7,
            leftAtUptimeMs = 10L,
            wasSuspended = false,
        )
        assertTrue(ResumeLogic.shouldArmSeal(snapshot, session))
        assertTrue(ResumeLogic.shouldArmSeal("game:zelda", session))
        assertFalse(ResumeLogic.shouldArmSeal(snapshot.copy(wasSuspended = true), session))
    }
}
