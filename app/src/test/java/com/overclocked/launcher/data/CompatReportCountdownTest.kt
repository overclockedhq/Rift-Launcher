package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatReportCountdownTest {
    @Test
    fun tickPauseResumeSendAndNotes() {
        val clock = CompatReportCountdown()
        assertEquals(null, clock.rating)
        assertFalse(clock.tick(0))

        clock.pickRating("Perfect", 1_000)
        assertEquals(CompatReportCountdown.Phase.Running, clock.phase)
        assertEquals(10, clock.displayedSeconds())
        clock.tick(3_000)
        assertEquals(8_000, clock.remainingMs)
        assertEquals(8, clock.displayedSeconds())

        clock.noteFocusMoved(3_500)
        clock.tick(3_500)
        assertEquals(7_500, clock.remainingMs)

        clock.pickRating("Perfect", 3_500)
        clock.tick(3_500)
        assertEquals(7_500, clock.remainingMs)

        clock.pickRating("Playable", 4_000)
        assertEquals(10_000, clock.remainingMs)
        clock.changeDriver("Stock", 4_200)
        clock.tick(4_200)
        assertEquals(10_000, clock.remainingMs)

        clock.focusComment(5_000)
        clock.tick(5_000)
        assertTrue(clock.commentPaused)
        assertEquals(CompatReportCountdown.Phase.Paused, clock.phase)
        val pausedRemaining = clock.remainingMs
        clock.setNotes("had a couple hiccups\nin this area", 5_400)
        assertEquals("had a couple hiccups in this area", clock.notes)
        clock.tick(7_000)
        assertTrue(clock.commentPaused)
        assertEquals(pausedRemaining, clock.remainingMs)

        clock.tick(8_400)
        assertFalse(clock.commentPaused)
        assertEquals(CompatReportCountdown.Phase.Running, clock.phase)
        clock.tick(8_400)
        assertEquals(pausedRemaining, clock.remainingMs)

        clock.focusComment(8_500)
        clock.tick(8_500)
        val beforeBlur = clock.remainingMs
        clock.setNotes("hello", 8_600)
        clock.blurComment(8_700)
        assertFalse(clock.commentPaused)
        clock.tick(8_700)
        assertEquals(beforeBlur, clock.remainingMs)

        val capped = "n".repeat(1200)
        clock.setNotes(capped, 8_800)
        assertEquals(1000, clock.notes.length)
        assertEquals(1000, CompatReportNotes.forPayload("  ${"a".repeat(1005)}  ").length)
        assertEquals("", CompatReportNotes.forPayload("   \n  "))

        assertTrue(clock.sendNow())
        assertTrue(clock.submitting)
        assertFalse(clock.sendNow())
        assertFalse(clock.tick(20_000))

        val auto = CompatReportCountdown()
        auto.pickRating("Broken", 0)
        assertFalse(auto.tick(9_999))
        assertTrue(auto.tick(10_000))
        assertTrue(auto.submitting)
        assertFalse(auto.tick(10_100))
    }

    @Test
    fun freezeStopsCountdownAndSend() {
        val clock = CompatReportCountdown()
        clock.pickRating("Perfect", 0)
        clock.tick(2_000)
        assertEquals(8_000, clock.remainingMs)
        clock.freeze()
        assertEquals(CompatReportCountdown.Phase.Idle, clock.phase)
        assertFalse(clock.tick(12_000))
        assertFalse(clock.sendNow())
        assertFalse(clock.submitting)
        assertEquals(8_000, clock.remainingMs)
    }
}
