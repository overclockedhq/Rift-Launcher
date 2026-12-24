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

    @Test
    fun `xendroid plus tag is a build stamp, semver comes from the release title`() {
        assertEquals(null, latestComparableVersion("XenDroid-v261-6e5400e6"))
        assertEquals("0.5.6", latestComparableVersion("XenDroid-v261-6e5400e6", "Xendroid+ 0.5.6"))
        assertEquals(261L, releaseBuildNumber("XenDroid-v261-6e5400e6"))
        assertEquals("v1.2.3", latestComparableVersion("v1.2.3", "Whatever 9.9.9"))
        assertTrue(looksLikeAppVersion("0.5.6"))
        assertTrue(looksLikeAppVersion("v12"))
        assertTrue(!looksLikeAppVersion("6e5400e6"))
        assertTrue(!looksLikeAppVersion("XenDroid-v261-6e5400e6"))
    }

    @Test
    fun `xendroid plus is current after installing the latest build`() {
        val latest = EmulatorLiveState(
            tag = "XenDroid-v261-6e5400e6",
            apkUrl = "u", apkName = "a.apk", apkSize = 1L, fetchedAt = 0L,
            publishedAt = "2026-12-15T23:57:42Z",
            releaseName = "Xendroid+ 0.5.6"
        )
        val installedLatest = InstalledEmulatorVersion("0.5.6", 261L, 1_766_000_000_000L)
        val installedOlder = InstalledEmulatorVersion("0.5.5", 256L, 1_765_000_000_000L)
        assertTrue(!emulatorHasUpdate(installedLatest, latest))
        assertTrue(emulatorHasUpdate(installedOlder, latest))
        // Cached state from before releaseName was stored still
        // clears via versionCode vs the build stamp.
        val cached = latest.copy(releaseName = "")
        assertTrue(!emulatorHasUpdate(installedLatest, cached))
        assertTrue(emulatorHasUpdate(installedOlder, cached))
        // The old tag-only compare treated the hash fragment as 6
        // and kept 0.5.6 marked as outdated.
        assertTrue(compareVersions("0.5.6", "XenDroid-v261-6e5400e6")!! < 0)
    }
}
