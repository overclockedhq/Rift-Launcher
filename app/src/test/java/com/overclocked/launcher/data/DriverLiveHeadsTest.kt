package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.5.6 follow-up: live GitHub driver heads vs the drivers.json
 * snapshot — stream matching per repo family and the display
 * merge (live latest when the catalog is stale, catalog fallback
 * otherwise). Tag patterns are the real ones from the Dec 13,
 * 2026 drivers.json snapshot.
 */
class DriverLiveHeadsTest {

    private fun rel(tag: String, date: String = "2026-12-11") =
        DriverRelease(tag = tag, name = tag, date = date, zips = listOf(DriverAsset("$tag.zip", "https://example.invalid/$tag.zip", 1L)))

    private fun head(stream: String, tag: String, date: String = "2026-12-11") =
        LiveDriverRelease(stream, rel(tag, date))

    private fun driver(id: String, latest: List<String>, releases: List<String> = latest) =
        DriverEntry(
            id = id,
            latest = latest.map { rel(it, "2026-08-17") },
            releases = releases.map { rel(it, "2026-08-17") }
        )

    // ---- streamKey ----

    @Test
    fun purpleMainAndEolStreams() {
        assertEquals("turnip", UpdateAlerts.streamKey("vturnip_mrpurple_T31v2-toasted.adpkg"))
        assertEquals("turnip", UpdateAlerts.streamKey("vturnip_mrpurple_T30-toasted.adpkg"))
        assertEquals("eol", UpdateAlerts.streamKey("vturnip_mrpurple-EOL-24.3.4.adpkg"))
    }

    @Test
    fun vauziExpIsItsOwnStream() {
        assertEquals("main", UpdateAlerts.streamKey("4.8"))
        assertEquals("exp", UpdateAlerts.streamKey("4.4-exp"))
    }

    @Test
    fun stevenMxzStreams() {
        assertEquals("qualcomm", UpdateAlerts.streamKey("v886.6"))
        assertEquals("qualcomm", UpdateAlerts.streamKey("v891.17"))
        assertEquals("turnip", UpdateAlerts.streamKey("v40"))
        assertEquals("turnip", UpdateAlerts.streamKey("v41"))
        assertEquals("mesa", UpdateAlerts.streamKey("v27.0.0-R1"))
    }

    @Test
    fun k11mch1Streams() {
        assertEquals("qualcomm", UpdateAlerts.streamKey("v840"))
        assertEquals("mesa", UpdateAlerts.streamKey("v26.0.0-rc08"))
    }

    @Test
    fun winNativeStreams() {
        assertEquals("main", UpdateAlerts.streamKey("v1.19"))
        assertEquals("linux", UpdateAlerts.streamKey("linux-v0.1.2"))
    }

    @Test
    fun singleStreamRepos() {
        assertEquals("main", UpdateAlerts.streamKey("v0.7.0")) // MaliSX2
        assertEquals("mesa", UpdateAlerts.streamKey("v27.0.0-20261209-r2")) // Banner
        assertEquals("stu", UpdateAlerts.streamKey("stu_v2"))
        assertEquals("tu", UpdateAlerts.streamKey("tu_v32"))
    }

    // ---- mergeLiveHeads ----

    @Test
    fun purpleShowsLiveT31v2OverStaleCatalog() {
        val purple = driver(
            "purple",
            latest = listOf("vturnip_mrpurple_T30-toasted.adpkg"),
            releases = listOf("vturnip_mrpurple_T30-toasted.adpkg", "vturnip_mrpurple_T29-toasted.adpkg")
        )
        val live = mapOf(
            "purple" to listOf(
                head("turnip", "vturnip_mrpurple_T31v2-toasted.adpkg"),
                head("eol", "vturnip_mrpurple-EOL-24.3.4.adpkg", "2026-12-12")
            )
        )
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(purple), live)
        assertEquals("vturnip_mrpurple_T31v2-toasted.adpkg", merged[0].latest[0].tag)
        assertEquals("vturnip_mrpurple_T31v2-toasted.adpkg", merged[0].releases[0].tag)
        assertTrue(merged[0].releases.none { "EOL" in it.tag })
        assertEquals(setOf("vturnip_mrpurple_T31v2-toasted.adpkg"), liveTags["purple"])
    }

    @Test
    fun vauziExpNeverShadowsStandardLatest() {
        val vauzi = driver(
            "vauzi710",
            latest = listOf("4.8", "4.7"),
            releases = listOf("4.8", "4.7", "4.4-exp")
        )
        val live = mapOf(
            "vauzi710" to listOf(
                head("main", "4.8", "2026-12-06"),
                head("exp", "4.9-exp", "2026-12-12")
            )
        )
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(vauzi), live)
        assertEquals("4.8", merged[0].latest[0].tag)
        assertEquals("4.9-exp", merged[0].releases[0].tag)
        assertEquals(setOf("4.9-exp"), liveTags["vauzi710"])
    }

    @Test
    fun stevenMxzPerStreamLatest() {
        val steven = driver(
            "stevenmxz",
            latest = listOf("v886.6", "v891.17", "v40"),
            releases = listOf("v886.6", "v891.17", "v40", "v39")
        )
        val live = mapOf(
            "stevenmxz" to listOf(
                head("qualcomm", "v886.6", "2026-11-24"),
                head("turnip", "v41", "2026-12-13")
            )
        )
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(steven), live)
        // Recommended (Qualcomm) latest stands; Turnip R4 heads the versions list.
        assertEquals("v886.6", merged[0].latest[0].tag)
        assertEquals("v41", merged[0].releases[0].tag)
        assertEquals(setOf("v41"), liveTags["stevenmxz"])
    }

    @Test
    fun unknownStreamFallsBackToCatalog() {
        val malisx2 = driver("malisx2", latest = listOf("v0.7.0"), releases = emptyList())
        val live = mapOf("malisx2" to listOf(head("turnip", "v0.8.0-turnip")))
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(malisx2), live)
        assertEquals("v0.7.0", merged[0].latest[0].tag)
        assertTrue(liveTags.isEmpty())
    }

    @Test
    fun noLiveHeadsLeavesCatalogUntouched() {
        val purple = driver("purple", latest = listOf("vturnip_mrpurple_T30-toasted.adpkg"))
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(purple), emptyMap())
        assertEquals(purple, merged[0])
        assertTrue(liveTags.isEmpty())
    }

    @Test
    fun catalogCurrentHeadDoesNotPromote() {
        val purple = driver("purple", latest = listOf("vturnip_mrpurple_T31v2-toasted.adpkg"))
        val live = mapOf("purple" to listOf(head("turnip", "vturnip_mrpurple_T31v2-toasted.adpkg")))
        val (merged, liveTags) = DownloadsHub.mergeLiveHeads(listOf(purple), live)
        assertEquals(purple, merged[0])
        assertTrue(liveTags.isEmpty())
    }
}
