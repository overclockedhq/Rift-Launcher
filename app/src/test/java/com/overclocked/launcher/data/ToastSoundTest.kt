package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Blade toast sound: shipped defaults (on, 70%), the volume
 * mapping the SoundPool plays at, and the once-per-toast guard
 * that keeps a host handoff from replaying the shink. Pure
 * logic — no Android needed.
 */
class ToastSoundTest {

    // ---- Shipped defaults ----

    @Test
    fun `sound is on by default`() {
        assertTrue(ToastSoundLogic.DEFAULT_ENABLED)
    }

    @Test
    fun `default volume is 70 percent`() {
        assertEquals(0.7f, ToastSoundLogic.DEFAULT_VOLUME, 0.0001f)
    }

    // ---- Volume mapping ----

    @Test
    fun `disabled is always silent`() {
        assertEquals(0f, ToastSoundLogic.effectiveVolume(false, 1f), 0.0001f)
        assertEquals(0f, ToastSoundLogic.effectiveVolume(false, 0.7f), 0.0001f)
        assertEquals(0f, ToastSoundLogic.effectiveVolume(false, 0f), 0.0001f)
    }

    @Test
    fun `enabled passes the slider through`() {
        assertEquals(0f, ToastSoundLogic.effectiveVolume(true, 0f), 0.0001f)
        assertEquals(0.35f, ToastSoundLogic.effectiveVolume(true, 0.35f), 0.0001f)
        assertEquals(1f, ToastSoundLogic.effectiveVolume(true, 1f), 0.0001f)
    }

    @Test
    fun `out of range volumes clamp`() {
        assertEquals(0f, ToastSoundLogic.effectiveVolume(true, -0.5f), 0.0001f)
        assertEquals(1f, ToastSoundLogic.effectiveVolume(true, 1.5f), 0.0001f)
    }

    @Test
    fun `nan volume falls back to the default`() {
        assertEquals(
            ToastSoundLogic.DEFAULT_VOLUME,
            ToastSoundLogic.effectiveVolume(true, Float.NaN),
            0.0001f,
        )
    }

    // ---- Once-per-toast guard ----

    @Test
    fun `first toast plays`() {
        assertTrue(ToastSoundLogic.shouldPlay(lastPlayedEventId = 0L, eventId = 1L))
    }

    @Test
    fun `same toast never plays twice`() {
        // Host handoff: the overlay host recomposes the same event
        // the in-app host already shinked for.
        assertFalse(ToastSoundLogic.shouldPlay(lastPlayedEventId = 7L, eventId = 7L))
    }

    @Test
    fun `next queued toast plays`() {
        assertTrue(ToastSoundLogic.shouldPlay(lastPlayedEventId = 7L, eventId = 8L))
    }

    @Test
    fun `non-positive ids never play`() {
        assertFalse(ToastSoundLogic.shouldPlay(lastPlayedEventId = 0L, eventId = 0L))
        assertFalse(ToastSoundLogic.shouldPlay(lastPlayedEventId = 3L, eventId = -1L))
    }
}
