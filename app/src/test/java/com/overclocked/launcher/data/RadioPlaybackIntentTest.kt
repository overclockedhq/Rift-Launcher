package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Playback-intent state machine: user play/pause, transient
 * focus loss/regain, power disconnect, and lifecycle resume
 * against a locked or screen-off device.
 */
class RadioPlaybackIntentTest {

    private fun pausedUnlocked() = RadioPlaybackIntent.Snapshot(
        userWantsPlayback = false,
        playing = false,
        keyguardLocked = false,
        screenInteractive = true,
    )

    private fun playingUnlocked() = RadioPlaybackIntent.Snapshot(
        userWantsPlayback = true,
        playing = true,
        keyguardLocked = false,
        screenInteractive = true,
    )

    private fun lockedPaused(playingWhenLocked: Boolean = false) = RadioPlaybackIntent.Snapshot(
        userWantsPlayback = playingWhenLocked,
        playing = false,
        playingWhenLocked = playingWhenLocked,
        keyguardLocked = true,
        screenInteractive = false,
    )

    @Test
    fun transientFocusLossAndRegainWhilePausedDoesNotPlay() {
        val afterLoss = RadioPlaybackIntent.reduce(
            pausedUnlocked(),
            RadioPlaybackIntent.Event.FOCUS_LOSS_TRANSIENT,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, afterLoss.command)
        assertFalse(afterLoss.snapshot.playingWhenFocusLost)
        assertFalse(afterLoss.snapshot.playing)

        val afterGain = RadioPlaybackIntent.reduce(
            afterLoss.snapshot,
            RadioPlaybackIntent.Event.FOCUS_GAIN,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, afterGain.command)
        assertFalse(afterGain.snapshot.playing)
        assertEquals("focus-gain-skip-not-playing-at-loss", afterGain.why)
    }

    @Test
    fun transientFocusRegainWhilePlayingResumes() {
        val afterLoss = RadioPlaybackIntent.reduce(
            playingUnlocked(),
            RadioPlaybackIntent.Event.FOCUS_LOSS_TRANSIENT,
        )
        assertEquals(RadioPlaybackIntent.Command.PAUSE, afterLoss.command)
        assertTrue(afterLoss.snapshot.playingWhenFocusLost)
        assertFalse(afterLoss.snapshot.playing)
        assertTrue(afterLoss.snapshot.userWantsPlayback)

        val afterGain = RadioPlaybackIntent.reduce(
            afterLoss.snapshot,
            RadioPlaybackIntent.Event.FOCUS_GAIN,
        )
        assertEquals(RadioPlaybackIntent.Command.START, afterGain.command)
        assertTrue(afterGain.snapshot.playing)
        assertEquals("focus-gain-resume", afterGain.why)
    }

    @Test
    fun powerDisconnectWhileLockedDoesNotPlay() {
        val decision = RadioPlaybackIntent.reduce(
            lockedPaused(playingWhenLocked = false),
            RadioPlaybackIntent.Event.POWER_DISCONNECTED,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, decision.command)
        assertFalse(decision.snapshot.playing)
        assertEquals("power-disconnect-blocked-locked-or-screen-off", decision.why)
    }

    @Test
    fun lifecycleResumeAfterUnlockResumesWhenItWasPlaying() {
        val unlocked = RadioPlaybackIntent.Snapshot(
            userWantsPlayback = true,
            playing = false,
            playingWhenLocked = true,
            keyguardLocked = false,
            screenInteractive = true,
        )
        val decision = RadioPlaybackIntent.reduce(
            unlocked,
            RadioPlaybackIntent.Event.LIFECYCLE_RESUME,
        )
        assertEquals(RadioPlaybackIntent.Command.START, decision.command)
        assertTrue(decision.snapshot.playing)
    }

    @Test
    fun lifecycleResumeWhileLockedDoesNotPlay() {
        val decision = RadioPlaybackIntent.reduce(
            lockedPaused(playingWhenLocked = true),
            RadioPlaybackIntent.Event.LIFECYCLE_RESUME,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, decision.command)
        assertFalse(decision.snapshot.playing)
        assertEquals("lifecycle-resume-skip-locked-or-screen-off", decision.why)
    }

    @Test
    fun lifecycleResumeWhileScreenOffDoesNotPlay() {
        val screenOff = RadioPlaybackIntent.Snapshot(
            userWantsPlayback = true,
            playing = false,
            playingWhenLocked = true,
            keyguardLocked = false,
            screenInteractive = false,
        )
        val decision = RadioPlaybackIntent.reduce(
            screenOff,
            RadioPlaybackIntent.Event.LIFECYCLE_RESUME,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, decision.command)
        assertFalse(decision.snapshot.playing)
    }

    @Test
    fun startupAutoplayWhileLockedDoesNotPlay() {
        val decision = RadioPlaybackIntent.reduce(
            RadioPlaybackIntent.Snapshot(
                userWantsPlayback = true,
                playing = false,
                keyguardLocked = true,
                screenInteractive = true,
            ),
            RadioPlaybackIntent.Event.STARTUP_AUTOPLAY,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, decision.command)
        assertTrue(decision.snapshot.playingWhenLocked)
        assertEquals("startup-skip-locked-or-screen-off", decision.why)
    }

    @Test
    fun userPauseThenFocusGainNeverPlays() {
        val paused = RadioPlaybackIntent.reduce(
            playingUnlocked(),
            RadioPlaybackIntent.Event.USER_PAUSE,
        )
        assertEquals(RadioPlaybackIntent.Command.PAUSE, paused.command)
        assertFalse(paused.snapshot.userWantsPlayback)

        val afterLoss = RadioPlaybackIntent.reduce(
            paused.snapshot,
            RadioPlaybackIntent.Event.FOCUS_LOSS_TRANSIENT,
        )
        val afterGain = RadioPlaybackIntent.reduce(
            afterLoss.snapshot,
            RadioPlaybackIntent.Event.FOCUS_GAIN,
        )
        assertEquals(RadioPlaybackIntent.Command.NONE, afterGain.command)
        assertFalse(afterGain.snapshot.playing)
    }

    @Test
    fun forceStartAfterSettleRequiresUnlockedInteractiveScreen() {
        assertEquals(
            RadioMemoryLogic.ForceStartGate.SKIP_LOCKED_OR_SCREEN_OFF,
            RadioMemoryLogic.forceStartAfterSettle(
                wasPlayingBeforeLock = true,
                reason = RadioPauseReason.BACKGROUND,
                keyguardLocked = true,
                screenInteractive = true,
                alreadyForceStartedThisUnlock = false,
            ),
        )
        assertEquals(
            RadioMemoryLogic.ForceStartGate.SKIP_LOCKED_OR_SCREEN_OFF,
            RadioMemoryLogic.forceStartAfterSettle(
                wasPlayingBeforeLock = true,
                reason = RadioPauseReason.BACKGROUND,
                keyguardLocked = false,
                screenInteractive = false,
                alreadyForceStartedThisUnlock = false,
            ),
        )
        assertEquals(
            RadioMemoryLogic.ForceStartGate.START,
            RadioMemoryLogic.forceStartAfterSettle(
                wasPlayingBeforeLock = true,
                reason = RadioPauseReason.BACKGROUND,
                keyguardLocked = false,
                screenInteractive = true,
                alreadyForceStartedThisUnlock = false,
            ),
        )
    }

    @Test
    fun forceStartIsIdempotentPerUnlock() {
        assertEquals(
            RadioMemoryLogic.ForceStartGate.SKIP_ALREADY_STARTED,
            RadioMemoryLogic.forceStartAfterSettle(
                wasPlayingBeforeLock = true,
                reason = RadioPauseReason.BACKGROUND,
                keyguardLocked = false,
                screenInteractive = true,
                alreadyForceStartedThisUnlock = true,
            ),
        )
    }

    @Test
    fun unlockDecisionDefersWhenScreenIsOff() {
        assertEquals(
            RadioMemoryLogic.UnlockDecision.DEFER_KEYGUARD,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = true,
                reason = RadioPauseReason.BACKGROUND,
                keyguardLocked = false,
                screenInteractive = false,
            ),
        )
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.DEFER_KEYGUARD,
            RadioMemoryLogic.autoResumeDecision(
                RadioPauseReason.DUCK,
                keyguardLocked = false,
                screenInteractive = false,
            ),
        )
    }
}
