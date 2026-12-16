package com.overclocked.launcher.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rift Radio 0.5.8 polish: sticky user pause, playback-memory
 * start-track selection, position clamping, and Lo-fi band
 * shaping. All pure logic — no Android needed.
 */
class RiftRadioMemoryTest {

    private fun track(id: String, tier: Int = 3) = RadioTrack(
        id = id,
        title = id.replaceFirstChar { it.uppercase() },
        artist = "Rios",
        bpm = 120,
        key = "C minor",
        tier = tier,
        full = RadioFile("$id.ogg", 1000L, "aa"),
        bed = RadioFile("$id-bed.ogg", 900L, "bb"),
    )

    private val tracks = listOf(
        track("intermission", tier = 3),
        track("late", tier = 4),
        track("clouds", tier = 5),
        track("moods", tier = 4),
        track("journey", tier = 3),
        track("hopeful", tier = 5),
    )
    private val allIds = tracks.map { it.id }.toSet()

    // ---- Sticky user pause ----

    @Test
    fun userPauseNeverAutoResumes() {
        assertFalse(RadioMemoryLogic.shouldAutoResume(RadioPauseReason.USER))
        assertFalse(RadioMemoryLogic.shouldAutoResume(RadioPauseReason.NONE))
    }

    @Test
    fun duckAndBackgroundPausesAutoResume() {
        assertTrue(RadioMemoryLogic.shouldAutoResume(RadioPauseReason.DUCK))
        assertTrue(RadioMemoryLogic.shouldAutoResume(RadioPauseReason.BACKGROUND))
    }

    @Test
    fun backgroundingNeverOverwritesAUserPause() {
        // Paused by the user, then lock/background: still USER, so
        // the foreground return that follows must not resume.
        val afterBackground = RadioMemoryLogic.reasonAfterAutoPause(
            current = RadioPauseReason.USER,
            wasPlaying = false,
            auto = RadioPauseReason.BACKGROUND,
        )
        assertEquals(RadioPauseReason.USER, afterBackground)
        assertFalse(RadioMemoryLogic.shouldAutoResume(afterBackground))
    }

    @Test
    fun backgroundingWhilePlayingResumesOnReturn() {
        val afterBackground = RadioMemoryLogic.reasonAfterAutoPause(
            current = RadioPauseReason.NONE,
            wasPlaying = true,
            auto = RadioPauseReason.BACKGROUND,
        )
        assertEquals(RadioPauseReason.BACKGROUND, afterBackground)
        assertTrue(RadioMemoryLogic.shouldAutoResume(afterBackground))
    }

    @Test
    fun autoPauseTriggersWhileNotPlayingChangeNothing() {
        // A duck arriving while background-paused keeps BACKGROUND;
        // a permanent focus loss while user-paused keeps USER.
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.reasonAfterAutoPause(
                RadioPauseReason.BACKGROUND, wasPlaying = false, RadioPauseReason.DUCK,
            ),
        )
        assertEquals(
            RadioPauseReason.USER,
            RadioMemoryLogic.reasonAfterAutoPause(
                RadioPauseReason.USER, wasPlaying = false, RadioPauseReason.NONE,
            ),
        )
        assertEquals(
            RadioPauseReason.NONE,
            RadioMemoryLogic.reasonAfterAutoPause(
                RadioPauseReason.NONE, wasPlaying = false, RadioPauseReason.DUCK,
            ),
        )
    }

    @Test
    fun permanentFocusLossWhilePlayingDoesNotAutoResume() {
        val afterLoss = RadioMemoryLogic.reasonAfterAutoPause(
            current = RadioPauseReason.NONE,
            wasPlaying = true,
            auto = RadioPauseReason.NONE,
        )
        assertEquals(RadioPauseReason.NONE, afterLoss)
        assertFalse(RadioMemoryLogic.shouldAutoResume(afterLoss))
    }

    // ---- Unlock resume (0.5.8 proof-test follow-up) ----

    @Test
    fun backgroundPauseResumesOnUnlock() {
        // Playing -> lock (BACKGROUND) -> unlock (keyguard
        // down): the trigger must resume.
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.RESUME,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.BACKGROUND, keyguardLocked = false),
        )
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.RESUME,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.DUCK, keyguardLocked = false),
        )
    }

    @Test
    fun userPauseNeverResumesOnUnlockOrFocus() {
        // Paused -> lock -> unlock / focus regain: never.
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.SKIP,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.USER, keyguardLocked = false),
        )
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.SKIP,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.USER, keyguardLocked = true),
        )
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.SKIP,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.NONE, keyguardLocked = false),
        )
    }

    @Test
    fun backgroundPauseDefersWhileKeyguardIsUp() {
        // The behind-keyguard ON_RESUME must defer, not
        // consume: same reason, keyguard down -> RESUME.
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.DEFER_KEYGUARD,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.BACKGROUND, keyguardLocked = true),
        )
        assertEquals(
            RadioMemoryLogic.AutoResumeDecision.RESUME,
            RadioMemoryLogic.autoResumeDecision(RadioPauseReason.BACKGROUND, keyguardLocked = false),
        )
    }

    @Test
    fun failedResumeAttemptKeepsTheReason() {
        // Focus denied behind the keyguard: the BACKGROUND
        // reason survives for the unlock retry.
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.reasonAfterResumeAttempt(RadioPauseReason.BACKGROUND, started = false),
        )
        assertEquals(
            RadioPauseReason.DUCK,
            RadioMemoryLogic.reasonAfterResumeAttempt(RadioPauseReason.DUCK, started = false),
        )
        assertEquals(
            RadioPauseReason.NONE,
            RadioMemoryLogic.reasonAfterResumeAttempt(RadioPauseReason.BACKGROUND, started = true),
        )
    }

    @Test
    fun permanentFocusLossDoesNotDowngradeABackgroundPause() {
        // Lock ordering: ON_STOP tags BACKGROUND, then a
        // permanent focus loss arrives while the fade is
        // still running (wasPlaying still true). The pending
        // unlock resume must survive it.
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.reasonAfterAutoPause(
                RadioPauseReason.BACKGROUND, wasPlaying = true, RadioPauseReason.NONE,
            ),
        )
        assertEquals(
            RadioPauseReason.DUCK,
            RadioMemoryLogic.reasonAfterAutoPause(
                RadioPauseReason.DUCK, wasPlaying = true, RadioPauseReason.NONE,
            ),
        )
    }

    @Test
    fun focusLossBeatingBackgroundingStillResumesOnReturn() {
        // Reverse lock ordering: the focus loss pauses first
        // (reason NONE, playing=false), then ON_STOP runs.
        // A mid-track player makes it a background pause.
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.backgroundReason(
                current = RadioPauseReason.NONE,
                wasPlaying = false,
                hasMidTrackPlayer = true,
            ),
        )
        // No player / finished track: nothing to resume.
        assertEquals(
            RadioPauseReason.NONE,
            RadioMemoryLogic.backgroundReason(
                current = RadioPauseReason.NONE,
                wasPlaying = false,
                hasMidTrackPlayer = false,
            ),
        )
    }

    @Test
    fun backgroundReasonKeepsUserAndPlayingRules() {
        assertEquals(
            RadioPauseReason.USER,
            RadioMemoryLogic.backgroundReason(RadioPauseReason.USER, wasPlaying = false, hasMidTrackPlayer = true),
        )
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.backgroundReason(RadioPauseReason.NONE, wasPlaying = true, hasMidTrackPlayer = false),
        )
        assertEquals(
            RadioPauseReason.DUCK,
            RadioMemoryLogic.backgroundReason(RadioPauseReason.DUCK, wasPlaying = false, hasMidTrackPlayer = false),
        )
        assertEquals(
            RadioPauseReason.BACKGROUND,
            RadioMemoryLogic.backgroundReason(RadioPauseReason.BACKGROUND, wasPlaying = false, hasMidTrackPlayer = false),
        )
    }

    @Test
    fun persistedUserPauseRestoresAsUserReason() {
        assertEquals(RadioPauseReason.USER, RadioMemoryLogic.restoredReason(userPaused = true))
        assertEquals(RadioPauseReason.NONE, RadioMemoryLogic.restoredReason(userPaused = false))
    }

    // ---- Playback memory: start-track selection ----

    @Test
    fun savedTrackIsRestoredAtSavedPosition() {
        val choice = RadioMemoryLogic.chooseStartTrack(
            tracks, allIds, savedTrackId = "moods", savedPositionMs = 83_000, Random(1),
        )
        assertEquals("moods", choice?.track?.id)
        assertEquals(83_000, choice?.startAtMs)
        assertTrue(choice?.restored == true)
    }

    @Test
    fun savedTrackNotDownloadedFallsBackToShufflePick() {
        // "late" was saved but its files are gone: the start must
        // shuffle-pick among what's downloaded, never restart at
        // the first track in the list.
        val downloaded = allIds - "late"
        val picks = (1..40).map { seed ->
            RadioMemoryLogic.chooseStartTrack(
                tracks, downloaded, savedTrackId = "late", savedPositionMs = 50_000, Random(seed),
            )
        }
        assertTrue(picks.all { it != null && !it.restored && it.startAtMs == 0 })
        assertTrue(picks.all { it?.track?.id != "late" })
        val pickedIds = picks.mapNotNull { it?.track?.id }.toSet()
        assertTrue("fallback pick must vary with the shuffle, got $pickedIds", pickedIds.size > 1)
        assertFalse(
            "fallback must not always be the first track",
            pickedIds == setOf(tracks.first().id),
        )
    }

    @Test
    fun firstEverStartShufflePicksInsteadOfFirstTrack() {
        val picks = (1..40).map { seed ->
            RadioMemoryLogic.chooseStartTrack(
                tracks, allIds, savedTrackId = null, savedPositionMs = 0, Random(seed),
            )
        }
        assertTrue(picks.all { it != null && !it.restored })
        val pickedIds = picks.mapNotNull { it?.track?.id }.toSet()
        assertTrue("first-ever pick must vary with the shuffle, got $pickedIds", pickedIds.size > 1)
        assertFalse(
            "first-ever pick must not always be the first track (the Intermission bug)",
            pickedIds == setOf(tracks.first().id),
        )
    }

    @Test
    fun fallbackPickAvoidsSavedIdFirstWhenItIsACandidate() {
        // The avoid-first rule the fallback relies on: with the
        // saved id among the candidates it is never placed first
        // while alternatives exist.
        for (seed in 1..40) {
            val order = RadioQueue.order(tracks, shuffle = true, Random(seed), avoidFirstId = "clouds")
            assertNotEquals("clouds", order.first().id)
        }
    }

    @Test
    fun nothingDownloadedMeansNoStartTrack() {
        assertNull(
            RadioMemoryLogic.chooseStartTrack(
                tracks, emptySet(), savedTrackId = "late", savedPositionMs = 10_000, Random(1),
            ),
        )
    }

    @Test
    fun singleDownloadedTrackIsPickedEvenWhenSavedIsMissing() {
        val choice = RadioMemoryLogic.chooseStartTrack(
            tracks, setOf("journey"), savedTrackId = "late", savedPositionMs = 10_000, Random(7),
        )
        assertEquals("journey", choice?.track?.id)
        assertFalse(choice?.restored == true)
    }

    // ---- Playback memory: position clamping ----

    @Test
    fun savedPositionInsideTrackIsKept() {
        assertEquals(83_000, RadioMemoryLogic.clampStartPosition(83_000, 180_000))
        assertEquals(0, RadioMemoryLogic.clampStartPosition(0, 180_000))
        assertEquals(0, RadioMemoryLogic.clampStartPosition(-5, 180_000))
    }

    @Test
    fun savedPositionNearOrPastEndAdvancesToNextTrack() {
        assertEquals(-1, RadioMemoryLogic.clampStartPosition(179_000, 180_000))
        assertEquals(-1, RadioMemoryLogic.clampStartPosition(180_000, 180_000))
        assertEquals(-1, RadioMemoryLogic.clampStartPosition(240_000, 180_000))
    }

    @Test
    fun unknownDurationKeepsSavedPosition() {
        assertEquals(83_000, RadioMemoryLogic.clampStartPosition(83_000, 0))
        assertEquals(83_000, RadioMemoryLogic.clampStartPosition(83_000, -1))
    }

    // ---- Lo-fi band shaping ----

    private val bandFreqsHz = listOf(60, 230, 910, 3_600, 14_000)
    private val minGainMb = -1_500
    private val maxGainMb = 1_500

    @Test
    fun loFiZeroIsFlat() {
        val gains = RadioLoFi.loFiBandGains(0f, bandFreqsHz, minGainMb, maxGainMb)
        assertEquals(bandFreqsHz.size, gains.size)
        assertTrue(gains.all { it == 0 })
    }

    @Test
    fun loFiNeverBoostsAndStaysInRange() {
        for (loFi in listOf(0.1f, 0.4f, 0.7f, 1f)) {
            val gains = RadioLoFi.loFiBandGains(loFi, bandFreqsHz, minGainMb, maxGainMb)
            assertTrue(gains.all { it in minGainMb..0 })
        }
    }

    @Test
    fun higherLoFiCutsHighBandsMore() {
        val low = RadioLoFi.loFiBandGains(0.2f, bandFreqsHz, minGainMb, maxGainMb)
        val mid = RadioLoFi.loFiBandGains(0.5f, bandFreqsHz, minGainMb, maxGainMb)
        val high = RadioLoFi.loFiBandGains(1f, bandFreqsHz, minGainMb, maxGainMb)
        val topBand = bandFreqsHz.lastIndex
        assertTrue(low[topBand] <= 0)
        assertTrue("more Lo-fi must cut the top band more", mid[topBand] < low[topBand])
        assertTrue(high[topBand] < mid[topBand])
        assertEquals(minGainMb, high[topBand])
    }

    @Test
    fun loFiCutsLowBandsOnlyAtHigherAmounts() {
        val gentle = RadioLoFi.loFiBandGains(0.1f, bandFreqsHz, minGainMb, maxGainMb)
        val full = RadioLoFi.loFiBandGains(1f, bandFreqsHz, minGainMb, maxGainMb)
        assertEquals(0, gentle[0])
        assertTrue("full Lo-fi trims the low band", full[0] < 0)
        assertTrue("low cut stays gentler than the high cut", full[0] > full[bandFreqsHz.lastIndex])
    }

    @Test
    fun defaultLoFiRollsOffHighsAndKeepsMids() {
        assertEquals(0.6f, RiftRadio.DEFAULT_LOFI, 0f)
        val gains = RadioLoFi.loFiBandGains(RiftRadio.DEFAULT_LOFI, bandFreqsHz, minGainMb, maxGainMb)
        // ~4.8 kHz rolloff at the 0.6 default: 3.6 kHz untouched, 14 kHz cut.
        assertEquals(0, gains[3])
        assertTrue(gains[4] < 0)
        assertTrue(gains[4] > minGainMb)
    }

    @Test
    fun loFiClampsOutOfRangeInput() {
        assertEquals(
            RadioLoFi.loFiBandGains(1f, bandFreqsHz, minGainMb, maxGainMb),
            RadioLoFi.loFiBandGains(2.5f, bandFreqsHz, minGainMb, maxGainMb),
        )
        assertEquals(
            RadioLoFi.loFiBandGains(0f, bandFreqsHz, minGainMb, maxGainMb),
            RadioLoFi.loFiBandGains(-1f, bandFreqsHz, minGainMb, maxGainMb),
        )
    }

    // ---- Unlock force-start state machine (round 3) ----

    @Test
    fun lockWhilePlayingSetsFlag() {
        assertTrue(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = false, reason = RadioPauseReason.BACKGROUND,
                wasPlaying = true, hasMidTrackPlayer = true,
            ),
        )
    }

    @Test
    fun lockAfterFocusLossBeatOnStopSetsFlag() {
        // Focus loss paused the player before ON_STOP: not
        // "playing" anymore, but the mid-track player proves
        // playback was running at lock time.
        assertTrue(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = false, reason = RadioPauseReason.BACKGROUND,
                wasPlaying = false, hasMidTrackPlayer = true,
            ),
        )
    }

    @Test
    fun lockWhileUserPausedNeverSetsFlag() {
        assertFalse(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = false, reason = RadioPauseReason.USER,
                wasPlaying = false, hasMidTrackPlayer = true,
            ),
        )
        // A user pause also clears a flag set by an earlier lock.
        assertFalse(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = true, reason = RadioPauseReason.USER,
                wasPlaying = false, hasMidTrackPlayer = true,
            ),
        )
    }

    @Test
    fun backgroundingWithNothingPlayingKeepsExistingFlag() {
        // Only a confirmed start or a user pause/stop clears
        // the flag; a quiet backgrounding must not spend it.
        assertTrue(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = true, reason = RadioPauseReason.NONE,
                wasPlaying = false, hasMidTrackPlayer = false,
            ),
        )
        assertFalse(
            RadioMemoryLogic.flagAfterBackground(
                currentFlag = false, reason = RadioPauseReason.NONE,
                wasPlaying = false, hasMidTrackPlayer = false,
            ),
        )
    }

    @Test
    fun unlockWithFlagForceStarts() {
        assertEquals(
            RadioMemoryLogic.UnlockDecision.FORCE_START,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = true, reason = RadioPauseReason.BACKGROUND, keyguardLocked = false,
            ),
        )
        assertEquals(
            RadioMemoryLogic.UnlockDecision.FORCE_START,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = true, reason = RadioPauseReason.NONE, keyguardLocked = false,
            ),
        )
    }

    @Test
    fun unlockWithUserPauseNeverForceStarts() {
        assertEquals(
            RadioMemoryLogic.UnlockDecision.SKIP_USER_PAUSE,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = true, reason = RadioPauseReason.USER, keyguardLocked = false,
            ),
        )
        assertEquals(
            RadioMemoryLogic.UnlockDecision.SKIP_USER_PAUSE,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = false, reason = RadioPauseReason.USER, keyguardLocked = false,
            ),
        )
    }

    @Test
    fun unlockWithoutFlagSkips() {
        assertEquals(
            RadioMemoryLogic.UnlockDecision.SKIP_NO_FLAG,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = false, reason = RadioPauseReason.BACKGROUND, keyguardLocked = false,
            ),
        )
    }

    @Test
    fun unlockBehindKeyguardDefers() {
        assertEquals(
            RadioMemoryLogic.UnlockDecision.DEFER_KEYGUARD,
            RadioMemoryLogic.unlockDecision(
                wasPlayingBeforeLock = true, reason = RadioPauseReason.BACKGROUND, keyguardLocked = true,
            ),
        )
    }

    @Test
    fun flagClearsOnlyOnConfirmedStart() {
        assertFalse(RadioMemoryLogic.flagAfterStartAttempt(flag = true, confirmedPlaying = true))
        // A start() that did not throw but left the player
        // silent is not a confirmed start: the flag survives.
        assertTrue(RadioMemoryLogic.flagAfterStartAttempt(flag = true, confirmedPlaying = false))
        assertFalse(RadioMemoryLogic.flagAfterStartAttempt(flag = false, confirmedPlaying = false))
    }

    @Test
    fun staleFocusLossInsideGuardIsIgnored() {
        val guardUntil = 10_000L + RadioMemoryLogic.UNLOCK_GUARD_MS
        assertTrue(
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.FOCUS_LOSS, nowUptimeMs = 10_050L, guardUntilUptimeMs = guardUntil,
            ),
        )
        assertTrue(
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.FOCUS_LOSS, nowUptimeMs = guardUntil - 1, guardUntilUptimeMs = guardUntil,
            ),
        )
        // At/after expiry a focus loss pauses normally again.
        assertFalse(
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.FOCUS_LOSS, nowUptimeMs = guardUntil, guardUntilUptimeMs = guardUntil,
            ),
        )
        assertFalse(
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.FOCUS_LOSS, nowUptimeMs = guardUntil + 5_000L, guardUntilUptimeMs = guardUntil,
            ),
        )
    }

    @Test
    fun backgroundingInsideGuardIsDeferredNotIgnored() {
        val guardUntil = 10_000L + RadioMemoryLogic.UNLOCK_GUARD_MS
        // Backgroundings are never swallowed by the guard —
        // they are re-checked at expiry so a real re-lock or
        // game launch inside the window still pauses.
        assertFalse(
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.BACKGROUNDED, nowUptimeMs = 10_050L, guardUntilUptimeMs = guardUntil,
            ),
        )
        assertTrue(RadioMemoryLogic.deferBackgroundInGuard(nowUptimeMs = 10_050L, guardUntilUptimeMs = guardUntil))
        assertFalse(RadioMemoryLogic.deferBackgroundInGuard(nowUptimeMs = guardUntil, guardUntilUptimeMs = guardUntil))
    }

    @Test
    fun fullLockUnlockCycleKeepsFlagUntilConfirmed() {
        // Playing -> lock (flag set) -> unlock attempt fails
        // to confirm (flag kept) -> retry confirms (flag
        // cleared). The exact sequence rounds 1-2 lost.
        var flag = RadioMemoryLogic.flagAfterBackground(
            currentFlag = false, reason = RadioPauseReason.BACKGROUND,
            wasPlaying = true, hasMidTrackPlayer = true,
        )
        assertTrue(flag)
        assertEquals(
            RadioMemoryLogic.UnlockDecision.FORCE_START,
            RadioMemoryLogic.unlockDecision(flag, RadioPauseReason.BACKGROUND, keyguardLocked = false),
        )
        flag = RadioMemoryLogic.flagAfterStartAttempt(flag, confirmedPlaying = false)
        assertTrue("failed attempt must keep the flag", flag)
        assertEquals(
            RadioMemoryLogic.UnlockDecision.FORCE_START,
            RadioMemoryLogic.unlockDecision(flag, RadioPauseReason.BACKGROUND, keyguardLocked = false),
        )
        flag = RadioMemoryLogic.flagAfterStartAttempt(flag, confirmedPlaying = true)
        assertFalse(flag)
    }
}
