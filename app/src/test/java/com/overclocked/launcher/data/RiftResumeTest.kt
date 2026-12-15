package com.overclocked.launcher.data

import com.overclocked.launcher.data.PlaySessions.DESTROYED
import com.overclocked.launcher.data.PlaySessions.Event
import com.overclocked.launcher.data.PlaySessions.PAUSED
import com.overclocked.launcher.data.PlaySessions.RESUMED
import com.overclocked.launcher.data.PlaySessions.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rift Resume (0.6.0 track): resume decisions + dive/pulse math. */
class RiftResumeTest {
    private val emu = "org.ppsspp.ppsspp"
    private val frontend = "org.ppsspp.ppsspp.PpssppActivity"
    private val gameClass = "org.ppsspp.ppsspp.PpssppActivity"
    private val retroPkg = "com.retroarch"
    private val retroFront = "com.retroarch.browser.mainmenu.MainMenuActivity"
    private val retroGame = "com.retroarch.browser.retroactivity.RetroActivityFuture"
    private val min = 60_000L

    private fun session(
        target: String = "game:zelda",
        pkg: String? = retroPkg,
        gameCls: String? = retroGame,
        frontCls: String? = retroFront,
        started: Long = 0,
        suspendedAt: Long = 0,
        suspendedTotal: Long = 0,
    ) = PlaySession(
        targetKey = target, startedEpochMs = started, packageName = pkg,
        gameActivityClass = gameCls, frontendClass = frontCls,
        suspendedAtEpochMs = suspendedAt, suspendedTotalMs = suspendedTotal,
    )

    // ---- game class resolution ----

    @Test fun resolveGameClassPicksLastNonFrontendResumed() {
        val events = listOf(
            Event(RESUMED, 1_000, retroPkg, retroFront),
            Event(RESUMED, 2_000, retroPkg, retroGame),
        )
        assertEquals(retroGame, ResumeLogic.resolveGameClass(events, retroPkg, retroFront, 0))
    }

    @Test fun resolveGameClassFallsBackToFrontendForSingleActivity() {
        val events = listOf(Event(RESUMED, 1_000, emu, frontend))
        assertEquals(frontend, ResumeLogic.resolveGameClass(events, emu, frontend, 0))
    }

    @Test fun resolveGameClassIgnoresLateResumes() {
        val events = listOf(
            Event(RESUMED, 1_000, retroPkg, retroGame),
            Event(RESUMED, 90_000, retroPkg, "com.retroarch.SomeSettingsActivity"),
        )
        assertEquals(retroGame, ResumeLogic.resolveGameClass(events, retroPkg, retroFront, 0))
    }

    // ---- running state ----

    @Test fun backgroundedGameIsAlive() {
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(PAUSED, 20 * min, retroPkg, retroGame),
            Event(STOPPED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true),
        )
    }

    @Test fun destroyedGameIsDead() {
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(DESTROYED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true),
        )
    }

    @Test fun exitToFrontendIsDeadForTheGameClass() {
        // Game activity destroyed, frontend resumed after: the
        // session is over even though the package lives on.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(DESTROYED, 20 * min, retroPkg, retroGame),
            Event(RESUMED, 20 * min, retroPkg, retroFront),
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true),
        )
    }

    @Test fun noUsageAccessIsUnknown() {
        assertEquals(
            RunningState.UNKNOWN,
            ResumeLogic.runningState(emptyList(), retroPkg, retroGame, 0, hasUsageAccess = false),
        )
    }

    @Test fun noEventsIsUnknown() {
        assertEquals(
            RunningState.UNKNOWN,
            ResumeLogic.runningState(emptyList(), retroPkg, retroGame, 0, hasUsageAccess = true),
        )
    }

    // ---- cold-start verdict ----

    @Test fun gameClassResumedIsTrueResume() {
        val events = listOf(Event(RESUMED, 100 * min + 300, retroPkg, retroGame))
        assertEquals(
            ColdVerdict.RESUMED_GAME,
            ResumeLogic.coldVerdict(events, retroPkg, retroGame, retroFront, 100 * min),
        )
    }

    @Test fun frontendResumedIsColdStart() {
        val events = listOf(Event(RESUMED, 100 * min + 300, retroPkg, retroFront))
        assertEquals(
            ColdVerdict.COLD_FRONTEND,
            ResumeLogic.coldVerdict(events, retroPkg, retroGame, retroFront, 100 * min),
        )
    }

    @Test fun singleActivityResumeCountsAsResumed() {
        val events = listOf(Event(RESUMED, 100 * min + 300, emu, frontend))
        assertEquals(
            ColdVerdict.RESUMED_GAME,
            ResumeLogic.coldVerdict(events, emu, gameClass, frontend, 100 * min),
        )
    }

    @Test fun noResumeAfterAttemptIsInconclusive() {
        assertEquals(
            ColdVerdict.INCONCLUSIVE,
            ResumeLogic.coldVerdict(emptyList(), retroPkg, retroGame, retroFront, 100 * min),
        )
    }

    // ---- resume decision ----

    @Test fun matchingGameResumesWhenAlive() {
        assertTrue(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun matchingPackageResumesFromAllApps() {
        assertTrue(
            ResumeLogic.shouldResume(session(), "app:$retroPkg", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun differentGameSameEmulatorResumes() {
        // The task holds the running game; bringing it forward
        // shows the running game, which is the resume contract.
        assertTrue(
            ResumeLogic.shouldResume(session(), "game:mario", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun deadSessionNeverResumes() {
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.DEAD, emptySet()),
        )
    }

    @Test fun unknownStateStillAttemptsResume() {
        assertTrue(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.UNKNOWN, emptySet()),
        )
    }

    @Test fun optedOutEmulatorNeverResumes() {
        val optOuts = setOf(ResumeLogic.optOutKey(retroPkg, retroGame))
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.ALIVE, optOuts),
        )
    }

    @Test fun unrelatedTapDoesNotResume() {
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:other", "org.dolphinemu.dolphinemu", RunningState.ALIVE, emptySet()),
        )
        assertFalse(ResumeLogic.shouldResume(null, "game:zelda", retroPkg, RunningState.ALIVE, emptySet()))
    }

    // ---- playtime integrity ----

    @Test fun suspendedTimeIsExcludedFromWallClock() {
        // Played 20 min, suspended in Rift for 10, resumed.
        val s = session(started = 0, suspendedAt = 0, suspendedTotal = 10 * min)
        assertEquals(20 * min, PlaySessions.wallClockMs(s, 30 * min))
    }

    @Test fun openSuspendSpanIsExcludedToo() {
        // In game 0-20, back in Rift at 20, still suspended at 35.
        val s = session(started = 0, suspendedAt = 20 * min, suspendedTotal = 0)
        assertEquals(20 * min, PlaySessions.wallClockMs(s, 35 * min))
        assertEquals(15 * min, ResumeLogic.suspendedMs(s, 35 * min))
    }

    @Test fun resumedSessionFoldsAsOneSession() {
        // 0-20 in game, 20-30 suspended, 30-45 in game, fold at 45.
        val s = session(started = 0, suspendedAt = 0, suspendedTotal = 10 * min)
        val events = listOf(
            Event(RESUMED, 0, retroPkg, retroGame),
            Event(PAUSED, 20 * min, retroPkg, retroGame),
            Event(RESUMED, 30 * min, retroPkg, retroGame),
            Event(PAUSED, 45 * min, retroPkg, retroGame),
        )
        val playedMs = PlaySessions.foregroundMs(events, retroPkg, s.startedEpochMs, 45 * min)
        assertEquals(35 * min, playedMs)
        val entry = PlaySessions.apply(null, playedMs!!, 45 * min)
        assertEquals(1, entry.sessions)
        assertEquals(35, entry.totalMinutes)
    }

    // ---- dive + pulse math (mockup tracks) ----

    @Test fun trackInterpolatesAndClamps() {
        val knots = listOf(0f to 0f, 0.5f to 10f, 1f to 10f)
        assertEquals(0f, ResumeMath.track(-1f, knots), 0.001f)
        assertEquals(5f, ResumeMath.track(0.25f, knots), 0.001f)
        assertEquals(10f, ResumeMath.track(2f, knots), 0.001f)
    }

    @Test fun diveTracksHitMockupKnots() {
        assertEquals(1f, ResumeMath.diveScale(0f), 0.001f)
        assertEquals(5.4f, ResumeMath.diveScale(1f), 0.001f)
        assertEquals(0f, ResumeMath.diveRx(0.24f), 0.001f)
        assertEquals(94f, ResumeMath.diveRx(1f), 0.001f)
        assertEquals(1f, ResumeMath.diveRingAlpha(0.5f), 0.001f)
        assertEquals(0f, ResumeMath.diveRingAlpha(1f), 0.001f)
        assertEquals(1f, ResumeMath.diveSpread(0.55f), 0.001f)
        assertEquals(0.5f, ResumeMath.diveBright(1f), 0.001f)
    }

    @Test fun pulseTravelsThenRests() {
        assertEquals(0f, ResumeMath.pulseAlpha(0f), 0.001f)
        assertEquals(1f, ResumeMath.pulseAlpha(0.3f), 0.001f)
        assertEquals(0f, ResumeMath.pulseAlpha(0.8f), 0.001f)
        assertEquals(-20f, ResumeMath.pulseSegmentStart(0f), 0.001f)
        assertEquals(100f, ResumeMath.pulseSegmentStart(0.62f), 0.001f)
        assertEquals(100f, ResumeMath.pulseSegmentStart(0.9f), 0.001f)
        // The heart answers as the pulses converge, then settles.
        assertEquals(0f, ResumeMath.heartAlpha(0.3f), 0.001f)
        assertEquals(0.8f, ResumeMath.heartAlpha(0.6f), 0.001f)
        assertEquals(0f, ResumeMath.heartAlpha(0.85f), 0.001f)
    }

    @Test fun growCrackExtendsTowardCenter() {
        val main = ResumeMath.CRACK_MAIN[0]
        val ext = ResumeMath.CRACK_EXT[0]
        assertEquals(main, ResumeMath.growCrack(main, ext, 0f))
        val grown = ResumeMath.growCrack(main, ext, 1f)
        assertEquals(ext.last(), grown.last())
        val half = ResumeMath.growCrack(main, ext, 0.5f)
        assertEquals(ext.first(), half.last())
    }
}
