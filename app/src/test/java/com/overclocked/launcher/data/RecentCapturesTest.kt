package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** 0.5.6: Recent captures labels (pure formatting only). */
class RecentCapturesTest {

    private val now = 1_700_000_000_000L
    private val min = 60_000L

    @Test fun agoLabelBuckets() {
        assertEquals("just now", RecentCaptures.captureAgoLabel(now - 30_000L, now))
        assertEquals("14 min ago", RecentCaptures.captureAgoLabel(now - 14 * min, now))
        assertEquals("2 h ago", RecentCaptures.captureAgoLabel(now - 130 * min, now))
        assertEquals("3 d ago", RecentCaptures.captureAgoLabel(now - 3 * 24 * 60 * min, now))
    }

    @Test fun agoLabelUnknownTime() {
        assertEquals("a while ago", RecentCaptures.captureAgoLabel(0L, now))
    }

    @Test fun durationLabelFormats() {
        assertEquals("", RecentCaptures.durationLabel(0L))
        assertEquals("0:12", RecentCaptures.durationLabel(12_000L))
        assertEquals("1:05", RecentCaptures.durationLabel(65_000L))
        assertEquals("12:30", RecentCaptures.durationLabel(750_000L))
    }
}
