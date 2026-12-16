package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Downloads sorting helpers (Dec 15 batch): version comparison + release-date parsing. */
class DownloadsSortTest {

    @Test
    fun `equal versions with different spellings compare equal`() {
        assertEquals(0, compareVersions("v1.2", "1.2.0"))
        assertEquals(0, compareVersions("1.2.0", "v1.2"))
        assertEquals(0, compareVersions("2128.0", "2128.0"))
    }

    @Test
    fun `numeric components compare numerically, not lexically`() {
        assertTrue(compareVersions("1.9", "1.10")!! < 0)
        assertTrue(compareVersions("1.10", "1.9")!! > 0)
        assertTrue(compareVersions("0.60.2", "0.60.10")!! < 0)
    }

    @Test
    fun `suffix segments use their leading number`() {
        assertTrue(compareVersions("1.2-alpha", "1.2")!! == 0)
        assertTrue(compareVersions("2.0.1", "2.0")!! > 0)
    }

    @Test
    fun `unparseable versions return null so callers fall back`() {
        assertNull(compareVersions(null, "1.0"))
        assertNull(compareVersions("1.0", null))
        assertNull(compareVersions("", "1.0"))
        assertNull(compareVersions("nightly", "1.0"))
    }

    @Test
    fun `publishedAt parses ISO instants and tolerates blanks`() {
        val state = EmulatorLiveState(
            tag = "v1", apkUrl = "u", apkName = "a.apk", apkSize = 1L,
            fetchedAt = 0L, publishedAt = "2026-12-12T10:00:00Z"
        )
        assertEquals(
            java.time.Instant.parse("2026-12-12T10:00:00Z").toEpochMilli(),
            emulatorPublishedAtMs(state)
        )
        assertEquals(0L, emulatorPublishedAtMs(state.copy(publishedAt = "")))
        assertEquals(0L, emulatorPublishedAtMs(state.copy(publishedAt = "not-a-date")))
        assertEquals(0L, emulatorPublishedAtMs(null))
    }
}
