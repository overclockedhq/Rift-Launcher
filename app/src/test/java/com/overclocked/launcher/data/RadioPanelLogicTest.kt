package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Sally panel spec fixes: dedupe, BPM fallback, repeat, Prev, seek. */
class RadioPanelLogicTest {

    private fun track(id: String, bpm: Int? = null) = RadioTrack(
        id = id,
        title = id,
        artist = "Rios",
        bpm = bpm,
        full = RadioFile("$id.ogg", 1L, "x"),
        bed = RadioFile("$id-bed.ogg", 1L, "y"),
    )

    @Test
    fun dedupePreservesOrderAndDropsReappends() {
        val tracks = listOf(track("clouds"), track("late"), track("Clouds"), track("late"), track("tricks"))
        assertEquals(
            listOf("clouds", "late", "tricks"),
            RadioPanelLogic.dedupe(tracks).map { it.id },
        )
    }

    @Test
    fun bpmFallsBackToDetectedThenUnavailable() {
        val clouds = track("clouds", bpm = null)
        assertNull(RadioPanelLogic.bpmFor(clouds, emptyMap()))
        assertEquals(92, RadioPanelLogic.bpmFor(clouds, mapOf("clouds" to 92)))
        assertEquals(135, RadioPanelLogic.bpmFor(track("real-life", 135), mapOf("real-life" to 92)))
        assertNull(RadioPanelLogic.bpmFor(track("zero", 0), emptyMap()))
    }

    @Test
    fun parseBpmMetadata() {
        assertEquals(135, RadioPanelLogic.parseBpmMetadata("...BPM=135;..."))
        assertEquals(92, RadioPanelLogic.parseBpmMetadata("bpm = 92"))
        assertNull(RadioPanelLogic.parseBpmMetadata("no tempo here"))
        assertNull(RadioPanelLogic.parseBpmMetadata("BPM=999"))
    }

    @Test
    fun repeatCyclesOffAllOne() {
        assertEquals(RadioRepeat.ALL, RadioPanelLogic.repeatAfter(RadioRepeat.OFF))
        assertEquals(RadioRepeat.ONE, RadioPanelLogic.repeatAfter(RadioRepeat.ALL))
        assertEquals(RadioRepeat.OFF, RadioPanelLogic.repeatAfter(RadioRepeat.ONE))
    }

    @Test
    fun prevRestartsAfterThreeSeconds() {
        assertEquals(RadioPanelLogic.PrevAction.PREVIOUS, RadioPanelLogic.prevAction(3_000))
        assertEquals(RadioPanelLogic.PrevAction.RESTART, RadioPanelLogic.prevAction(3_001))
    }

    @Test
    fun seekClampsInsideTrack() {
        assertEquals(15_000, RadioPanelLogic.seekTarget(10_000, 5_000, 180_000))
        assertEquals(0, RadioPanelLogic.seekTarget(2_000, -5_000, 180_000))
        assertEquals(179_000, RadioPanelLogic.seekTarget(178_000, 5_000, 180_000))
    }

    @Test
    fun completionHonorsRepeat() {
        assertEquals(
            RadioPanelLogic.CompletionAction.RESTART_SAME,
            RadioPanelLogic.completionAction(RadioRepeat.ONE, isLastInOrder = true),
        )
        assertEquals(
            RadioPanelLogic.CompletionAction.NEXT,
            RadioPanelLogic.completionAction(RadioRepeat.ALL, isLastInOrder = true),
        )
        assertEquals(
            RadioPanelLogic.CompletionAction.STOP,
            RadioPanelLogic.completionAction(RadioRepeat.OFF, isLastInOrder = true),
        )
        assertEquals(
            RadioPanelLogic.CompletionAction.NEXT,
            RadioPanelLogic.completionAction(RadioRepeat.OFF, isLastInOrder = false),
        )
    }

    @Test
    fun formatTime() {
        assertEquals("0:00", RadioPanelLogic.formatTime(0))
        assertEquals("1:18", RadioPanelLogic.formatTime(78_000))
        assertEquals("3:05", RadioPanelLogic.formatTime(185_000))
    }
}
