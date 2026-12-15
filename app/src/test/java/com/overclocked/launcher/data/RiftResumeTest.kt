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
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true, nowMs = 1_000 * min, frontendClass = retroFront),
        )
    }

    @Test fun destroyedGameIsDead() {
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(DESTROYED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true, nowMs = 1_000 * min, frontendClass = retroFront),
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
            ResumeLogic.runningState(events, retroPkg, retroGame, 0, hasUsageAccess = true, nowMs = 1_000 * min, frontendClass = retroFront),
        )
    }

    @Test fun nativeDeathDetectedWhenRecordedClassDiffers() {
        // COD Mobile shape: the recorded game class is the
        // splash (pre-fix recordings); the engine activity is
        // what died on recents-clear. The successor-death rule
        // must catch it — class-only matching left the cracks
        // stale, and #112's package-final-signal rule overcorrected
        // into folding live sessions.
        val splash = "com.activision.callofduty.shooter.SplashActivity"
        val engine = "com.activision.callofduty.shooter.UnityPlayerActivity"
        val pkg = "com.activision.callofduty.shooter"
        val events = listOf(
            Event(RESUMED, 1 * min, pkg, splash),
            Event(RESUMED, 2 * min, pkg, engine),
            Event(STOPPED, 20 * min, pkg, engine),
            Event(DESTROYED, 30 * min, pkg, engine),
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(
                events, pkg, splash, 0, hasUsageAccess = true, nowMs = 1_000 * min
            ),
        )
    }

    @Test fun frontendFinishingAfterGameStartStaysAlive() {
        // Some emulator frontends finish once the game activity
        // is up; that destroy is not session death.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroFront),
            Event(RESUMED, 2 * min, retroPkg, retroGame),
            Event(DESTROYED, 3 * min, retroPkg, retroFront),
            Event(STOPPED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true, nowMs = 1_000 * min,
                frontendClass = retroFront,
            ),
        )
    }

    @Test fun splashDestroyedBeforeEngineResumeStaysAlive() {
        val splash = "com.example.SplashActivity"
        val engine = "com.example.EngineActivity"
        val events = listOf(
            Event(RESUMED, 1 * min, "com.example", splash),
            Event(DESTROYED, 2 * min, "com.example", splash),
            Event(RESUMED, 3 * min, "com.example", engine),
            Event(STOPPED, 20 * min, "com.example", engine),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(
                events, "com.example", engine, 0, hasUsageAccess = true, nowMs = 1_000 * min
            ),
        )
    }

    @Test fun laggedRegainSequenceStaysAlive() {
        // The #112 failure (Chris, Dec 15): Rift's ON_RESUME
        // fires before the game activity's STOPPED lands in
        // UsageStats. The visible sequence ends with the
        // frontend's handoff DESTROYED and no game STOPPED
        // yet — the old package-final-signal rule read DEAD
        // and folded the live session (no cracks, fresh
        // opens, no seal). Conservative liveness reads ALIVE.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroFront),
            Event(RESUMED, 2 * min, retroPkg, retroGame),
            Event(STOPPED, 2 * min + 100, retroPkg, retroFront),
            Event(DESTROYED, 2 * min + 200, retroPkg, retroFront),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min, frontendClass = retroFront,
            ),
        )
    }

    @Test fun launchPlayHomeSequenceIsAlive() {
        // Proof test 1's event shape: launch, play, Home.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroFront),
            Event(RESUMED, 2 * min, retroPkg, retroGame),
            Event(PAUSED, 20 * min, retroPkg, retroGame),
            Event(STOPPED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min + 500, frontendClass = retroFront,
            ),
        )
    }

    @Test fun recentsClearSequenceIsDead() {
        // Corroborated death: stop, then destroy.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(PAUSED, 20 * min, retroPkg, retroGame),
            Event(STOPPED, 20 * min, retroPkg, retroGame),
            Event(DESTROYED, 20 * min + 300, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min + 400, frontendClass = retroFront,
            ),
        )
    }

    @Test fun freshUncorroboratedDestroyIsUnknownNotDead() {
        // A DESTROYED with no same-class stop before it, read
        // inside the lag grace: defer (UNKNOWN keeps the
        // session; the caller re-checks) instead of folding.
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(DESTROYED, 20 * min, retroPkg, retroGame),
        )
        assertEquals(
            RunningState.UNKNOWN,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min + 500, frontendClass = retroFront,
            ),
        )
        // The same destroy, settled past the grace, is death.
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min + ResumeLogic.LAG_GRACE_MS + 1, frontendClass = retroFront,
            ),
        )
    }

    @Test fun handoffSuccessorKeepsSessionAlive() {
        // Recorded game class destroyed after a successor
        // activity resumed and stayed: the session handed
        // off, it did not end.
        val successor = "com.retroarch.browser.retroactivity.RetroActivitySecond"
        val events = listOf(
            Event(RESUMED, 1 * min, retroPkg, retroGame),
            Event(RESUMED, 2 * min, retroPkg, successor),
            Event(STOPPED, 2 * min + 100, retroPkg, retroGame),
            Event(DESTROYED, 2 * min + 200, retroPkg, retroGame),
            Event(STOPPED, 20 * min, retroPkg, successor),
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.runningState(
                events, retroPkg, retroGame, 0, hasUsageAccess = true,
                nowMs = 20 * min, frontendClass = retroFront,
            ),
        )
    }

    @Test fun resolveGameClassSkipsDestroyedSplash() {
        // Native splash -> engine handoff where the launcher
        // activity IS the engine: the splash must not be
        // recorded as the game class.
        val splash = "com.activision.callofduty.shooter.SplashActivity"
        val engine = "com.activision.callofduty.shooter.UnityPlayerActivity"
        val pkg = "com.activision.callofduty.shooter"
        val events = listOf(
            Event(RESUMED, 1_000, pkg, splash),
            Event(RESUMED, 2_000, pkg, engine),
            Event(STOPPED, 2_100, pkg, splash),
            Event(DESTROYED, 2_200, pkg, splash),
        )
        assertEquals(engine, ResumeLogic.resolveGameClass(events, pkg, engine, 0))
    }

    @Test fun noUsageAccessIsUnknown() {
        assertEquals(
            RunningState.UNKNOWN,
            ResumeLogic.runningState(emptyList(), retroPkg, retroGame, 0, hasUsageAccess = false, nowMs = 1_000 * min),
        )
    }

    @Test fun noEventsIsUnknown() {
        assertEquals(
            RunningState.UNKNOWN,
            ResumeLogic.runningState(emptyList(), retroPkg, retroGame, 0, hasUsageAccess = true, nowMs = 1_000 * min),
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

    @Test fun appTapDoesNotResumeGameSession() {
        // Identity match only: tapping the emulator's app icon
        // while one of its games is suspended cold-launches the
        // emulator normally (Dec 14 hijack regression).
        assertFalse(
            ResumeLogic.shouldResume(session(), "app:$retroPkg", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun appSessionResumesFromItsAppTap() {
        val appSession = session().copy(targetKey = "app:$retroPkg")
        assertTrue(
            ResumeLogic.shouldResume(appSession, "app:$retroPkg", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun differentGameSameEmulatorColdLaunches() {
        // Regression (Chris, Dec 14): game A suspended, tap
        // game B on the same emulator — B must cold-launch into
        // B, never take the resume path to the frontend.
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:mario", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun legacyOptOutDoesNotBlockNewStrategy() {
        // Opt-outs learned under older strategies (unversioned
        // and v2 keys) are not evidence against the v3
        // bring-forward plan.
        val legacy = setOf("$retroPkg|$retroGame", "v2|$retroPkg|$retroGame")
        assertTrue(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.ALIVE, legacy),
        )
    }

    // ---- resume intent plan ----

    @Test fun planBringsTaskForwardFirst() {
        // Tier 2 default: launcher-intent bring-forward (the
        // Recents behavior), verified, then the game-activity
        // step only if the frontend surfaced.
        assertEquals(
            listOf(
                ResumeLogic.ResumeTarget.FRONTEND_TASK,
                ResumeLogic.ResumeTarget.GAME_ACTIVITY,
            ),
            ResumeLogic.resumePlan(retroGame, retroFront),
        )
    }

    @Test fun planOptedOutEmulatorGoesGameActivityFirst() {
        // An emulator whose bring-forward verified as a
        // frontend cold start skips straight to the
        // game-activity step.
        assertEquals(
            listOf(
                ResumeLogic.ResumeTarget.GAME_ACTIVITY,
                ResumeLogic.ResumeTarget.FRONTEND_TASK,
            ),
            ResumeLogic.resumePlan(retroGame, retroFront, bringForwardOptedOut = true),
        )
    }

    @Test fun planSingleActivityIsFrontendOnly() {
        // PPSSPP-style: one activity runs UI and game alike, so
        // the neutral frontend bring-forward is the game step.
        assertEquals(
            listOf(ResumeLogic.ResumeTarget.FRONTEND_TASK),
            ResumeLogic.resumePlan(frontend, frontend),
        )
        assertEquals(
            listOf(ResumeLogic.ResumeTarget.FRONTEND_TASK),
            ResumeLogic.resumePlan(null, frontend),
        )
    }

    @Test fun latestResumedClassDecidesVerdict() {
        // Frontend transiently resumes, then the game lands on
        // top: a true resume.
        val resumed = listOf(
            Event(RESUMED, 100 * min + 200, retroPkg, retroFront),
            Event(RESUMED, 100 * min + 500, retroPkg, retroGame),
        )
        assertEquals(
            ColdVerdict.RESUMED_GAME,
            ResumeLogic.coldVerdict(resumed, retroPkg, retroGame, retroFront, 100 * min),
        )
        // Game, then frontend on top: the frontend won.
        val cold = listOf(
            Event(RESUMED, 100 * min + 200, retroPkg, retroGame),
            Event(RESUMED, 100 * min + 500, retroPkg, retroFront),
        )
        assertEquals(
            ColdVerdict.COLD_FRONTEND,
            ResumeLogic.coldVerdict(cold, retroPkg, retroGame, retroFront, 100 * min),
        )
    }

    // ---- wide-surface crack mapping ----

    @Test fun crackPointSquareIsUniform() {
        val (x, y) = ResumeMath.crackPoint(38f, 34f, 200f, 200f)
        assertEquals(76.0, x.toDouble(), 0.01)
        assertEquals(68.0, y.toDouble(), 0.01)
    }

    @Test fun crackPointAnchorsCornersOnWideSurface() {
        // 1000x200 banner: u = 2. TL main-crack end stays
        // 76px in; TR end anchors to the right corner.
        val (tlx, tly) = ResumeMath.crackPoint(38f, 34f, 1000f, 200f)
        assertEquals(76.0, tlx.toDouble(), 0.01)
        assertEquals(68.0, tly.toDouble(), 0.01)
        val (trx, try_) = ResumeMath.crackPoint(61f, 32f, 1000f, 200f)
        assertEquals(1000.0 - 39.0 * 2.0, trx.toDouble(), 0.01)
        assertEquals(64.0, try_.toDouble(), 0.01)
        val (brx, bry) = ResumeMath.crackPoint(60f, 69f, 1000f, 200f)
        assertEquals(1000.0 - 40.0 * 2.0, brx.toDouble(), 0.01)
        assertEquals(200.0 - 31.0 * 2.0, bry.toDouble(), 0.01)
    }

    @Test fun cornerAnchoringOnlyForWideSurfaces() {
        assertTrue(ResumeMath.useCornerAnchored(1000f, 200f))
        assertFalse(ResumeMath.useCornerAnchored(290f, 185f))
        assertFalse(ResumeMath.useCornerAnchored(200f, 200f))
    }

    @Test fun deadSessionNeverResumes() {
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.DEAD, emptySet()),
        )
    }

    @Test fun unknownStateColdLaunches() {
        // A wrong resume is worse than a cold launch: without
        // positive liveness evidence, launch normally.
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.UNKNOWN, emptySet()),
        )
    }

    @Test fun unrecordedGameClassColdLaunches() {
        val noClass = session().copy(gameActivityClass = null)
        assertFalse(
            ResumeLogic.shouldResume(noClass, "game:zelda", retroPkg, RunningState.ALIVE, emptySet()),
        )
    }

    @Test fun optedOutEmulatorStillResumes() {
        // The v3 opt-out reorders the plan (game-activity step
        // first); it no longer blocks resume entirely.
        val optOuts = setOf(ResumeLogic.optOutKey(retroPkg, retroGame))
        assertTrue(
            ResumeLogic.shouldResume(session(), "game:zelda", retroPkg, RunningState.ALIVE, optOuts),
        )
    }

    @Test fun unrelatedTapDoesNotResume() {
        assertFalse(
            ResumeLogic.shouldResume(session(), "game:other", "org.dolphinemu.dolphinemu", RunningState.ALIVE, emptySet()),
        )
        assertFalse(ResumeLogic.shouldResume(null, "game:zelda", retroPkg, RunningState.ALIVE, emptySet()))
    }

    // ---- seal arming ----

    @Test fun sealArmsWhenLeftFromTrackedSession() {
        assertTrue(ResumeLogic.shouldArmSeal("game:zelda", session()))
    }

    @Test fun sealDoesNotArmWithoutLeftEvidence() {
        assertFalse(ResumeLogic.shouldArmSeal(null as String?, session()))
        assertFalse(ResumeLogic.shouldArmSeal("game:mario", session()))
        assertFalse(ResumeLogic.shouldArmSeal("game:zelda", null))
    }

    // ---- native Android game (regression guard) ----

    @Test fun nativeSingleActivityGameStillResumes() {
        // COD Mobile shape: one activity is both frontend and
        // game. Resume stays available (neutral bring-forward)
        // and the verdict reads resumed — the path Chris
        // verified working on-device must not regress.
        val native = session().copy(
            targetKey = "app:$emu",
            packageName = emu,
            gameActivityClass = frontend,
            frontendClass = frontend,
        )
        assertTrue(
            ResumeLogic.shouldResume(native, "app:$emu", emu, RunningState.ALIVE, emptySet()),
        )
        assertEquals(
            listOf(ResumeLogic.ResumeTarget.FRONTEND_TASK),
            ResumeLogic.resumePlan(frontend, frontend),
        )
        val events = listOf(Event(RESUMED, 100 * min + 300, emu, frontend))
        assertEquals(
            ColdVerdict.RESUMED_GAME,
            ResumeLogic.coldVerdict(events, emu, frontend, frontend, 100 * min),
        )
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

    // ---- fix #3: fold requires positive, confirmed proof ----

    @Test fun singleTier1AbsenceDoesNotFold() {
        // Chris's Dec 15 failure shape: one snapshot reads the
        // task absent while Recents still restores it. One
        // absence is a question, not a verdict.
        val decision = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.ABSENT, null,
            RunningState.UNKNOWN, RunningState.UNKNOWN,
        )
        assertFalse(decision.fold)
        assertEquals(RunningState.UNKNOWN, decision.state)
    }

    @Test fun tier1AbsenceWithTier2AliveDoesNotFold() {
        // Snapshot says gone, activity events say alive: an
        // identity conflict, never a fold.
        val decision = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.ABSENT, ResumeLogic.Tier1Read.ABSENT,
            RunningState.ALIVE, RunningState.ALIVE,
        )
        assertFalse(decision.fold)
        assertEquals(RunningState.ALIVE, decision.state)
    }

    @Test fun confirmedTier1AbsenceFolds() {
        val decision = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.ABSENT, ResumeLogic.Tier1Read.ABSENT,
            RunningState.DEAD, RunningState.DEAD,
        )
        assertTrue(decision.fold)
        assertEquals(RunningState.DEAD, decision.state)
    }

    @Test fun tier1PresentOverridesTier2Dead() {
        val decision = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.PRESENT, null,
            RunningState.DEAD, RunningState.DEAD,
        )
        assertFalse(decision.fold)
        assertEquals(RunningState.ALIVE, decision.state)
    }

    @Test fun invalidTier1FallsToConfirmedTier2() {
        // Helper error / empty snapshot is no evidence; Tier 2
        // folds only on a confirmed second DEAD.
        val unconfirmed = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.INVALID, null,
            RunningState.DEAD, RunningState.UNKNOWN,
        )
        assertFalse(unconfirmed.fold)
        val confirmed = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.INVALID, null,
            RunningState.DEAD, RunningState.DEAD,
        )
        assertTrue(confirmed.fold)
    }

    @Test fun unknownVerdictKeepsCracksPainted() {
        val decision = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.ABSENT, null,
            RunningState.UNKNOWN, RunningState.UNKNOWN,
        )
        assertEquals(
            RunningState.ALIVE,
            ResumeLogic.paintedState(RunningState.ALIVE, decision),
        )
        val dead = ResumeLogic.decideFold(
            ResumeLogic.Tier1Read.ABSENT, ResumeLogic.Tier1Read.ABSENT,
            RunningState.DEAD, RunningState.DEAD,
        )
        assertEquals(
            RunningState.DEAD,
            ResumeLogic.paintedState(RunningState.ALIVE, dead),
        )
    }

    // ---- fix #3: seal arms from the leave-time snapshot ----

    @Test fun sealArmsFromLeaveSnapshot() {
        val snapshot = ResumeLogic.LeaveSnapshot(
            targetKey = "game:zelda", packageName = retroPkg,
            taskId = 42, leftAtUptimeMs = 1_000, wasSuspended = false,
        )
        assertTrue(ResumeLogic.shouldArmSeal(snapshot, session()))
    }

    @Test fun sealDoesNotArmFromSuspendedSnapshot() {
        // Captured while browsing Rift with the game already
        // suspended: Rift was not left from inside the game.
        val snapshot = ResumeLogic.LeaveSnapshot(
            targetKey = "game:zelda", packageName = retroPkg,
            taskId = 42, leftAtUptimeMs = 1_000, wasSuspended = true,
        )
        assertFalse(ResumeLogic.shouldArmSeal(snapshot, session()))
        assertFalse(ResumeLogic.shouldArmSeal(null as ResumeLogic.LeaveSnapshot?, session()))
        val other = snapshot.copy(targetKey = "game:mario", wasSuspended = false)
        assertFalse(ResumeLogic.shouldArmSeal(other, session()))
    }

    // ---- fix #3: tap gate takes any positive evidence ----

    @Test fun tapAttemptsResumeOnTier1TaskDespiteTier2Dead() {
        // The restart bug: Tier 2 misread DEAD while the task
        // was alive; Tier 1 evidence must still attempt.
        assertTrue(
            ResumeLogic.shouldAttemptResume(
                session(), "game:zelda",
                tier1TaskPresent = true,
                lastKnown = RunningState.UNKNOWN,
                tier2 = RunningState.DEAD,
            ),
        )
    }

    @Test fun tapAttemptsResumeOnLastKnownAlive() {
        assertTrue(
            ResumeLogic.shouldAttemptResume(
                session(), "game:zelda",
                tier1TaskPresent = false,
                lastKnown = RunningState.ALIVE,
                tier2 = RunningState.UNKNOWN,
            ),
        )
    }

    @Test fun tapColdLaunchesWithoutAnyEvidence() {
        assertFalse(
            ResumeLogic.shouldAttemptResume(
                session(), "game:zelda",
                tier1TaskPresent = false,
                lastKnown = RunningState.UNKNOWN,
                tier2 = RunningState.DEAD,
            ),
        )
        // Identity still gates: a different game never resumes.
        assertFalse(
            ResumeLogic.shouldAttemptResume(
                session(), "game:mario",
                tier1TaskPresent = true,
                lastKnown = RunningState.ALIVE,
                tier2 = RunningState.ALIVE,
            ),
        )
    }

    @Test fun tier1AttemptNeedsNoGameClass() {
        val noClass = session().copy(gameActivityClass = null)
        assertTrue(
            ResumeLogic.shouldAttemptResume(
                noClass, "game:zelda",
                tier1TaskPresent = true,
                lastKnown = RunningState.UNKNOWN,
                tier2 = RunningState.UNKNOWN,
            ),
        )
        assertFalse(
            ResumeLogic.shouldAttemptResume(
                noClass, "game:zelda",
                tier1TaskPresent = false,
                lastKnown = RunningState.ALIVE,
                tier2 = RunningState.ALIVE,
            ),
        )
    }

    // ---- fix #3: task identity matching ----

    private fun task(
        id: Int,
        pkg: String? = retroPkg,
        top: String? = retroGame,
        focused: Boolean = false,
    ) = TaskSnapshot(
        taskId = id, basePackage = pkg, baseClass = retroFront,
        topClass = top, focused = focused, numActivities = 2,
    )

    @Test fun matchByBoundTaskIdEvenWithUnrecordedTop() {
        // Xendroid shape: the task's top is a game activity
        // class the session never recorded. The bound taskId
        // is the identity; the top must not veto it.
        val bound = session().copy(taskId = 7)
        val tasks = listOf(task(7, top = "com.xendroid.GameActivity"))
        assertEquals(7, TaskMatching.match(tasks, bound)?.taskId)
    }

    @Test fun matchSinglePackageTaskRegardlessOfTop() {
        val tasks = listOf(task(9, top = "com.xendroid.GameActivity"))
        assertEquals(9, TaskMatching.match(tasks, session())?.taskId)
    }

    @Test fun matchNeverGuessesBetweenPackageTasks() {
        val tasks = listOf(
            task(1, top = "com.retroarch.OtherActivity"),
            task(2, top = "com.retroarch.AnotherActivity"),
        )
        assertEquals(null, TaskMatching.match(tasks, session()))
        val withGameTop = tasks + task(3, top = retroGame)
        assertEquals(3, TaskMatching.match(withGameTop, session())?.taskId)
    }

    @Test fun matchAbsentPackageIsNull() {
        val tasks = listOf(task(1, pkg = "com.other.app"))
        assertEquals(null, TaskMatching.match(tasks, session()))
    }
}
