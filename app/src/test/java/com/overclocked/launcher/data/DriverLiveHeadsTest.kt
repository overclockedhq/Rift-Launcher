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

    // ---- Bug 15: recommended labels derive from the live release ----

    private fun rec(system: GameSystem, driverId: String) =
        DownloadsHub.recommendedDrivers(system).first { it.driverId == driverId }

    @Test
    fun purpleLabelShowsLiveT31v2NotHardcodedT30() {
        val purple = driver(
            "purple",
            latest = listOf("vturnip_mrpurple_T30-toasted.adpkg"),
            releases = listOf("vturnip_mrpurple_T30-toasted.adpkg", "vturnip_mrpurple_T29-toasted.adpkg")
        )
        val live = mapOf("purple" to listOf(head("turnip", "vturnip_mrpurple_T31v2-toasted.adpkg")))
        val (merged, _) = DownloadsHub.mergeLiveHeads(listOf(purple), live)
        assertEquals(
            "Mister Purple T31v2",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.SWITCH, "purple"), merged[0], null)
        )
    }

    @Test
    fun purpleLabelDerivesFromCatalogWhenNoLiveHead() {
        // T29 catalog proves the version comes from the data,
        // not a hardcoded string.
        val purple = driver("purple", latest = listOf("vturnip_mrpurple_T29-toasted.adpkg"))
        assertEquals(
            "Mister Purple T29",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.N3DS, "purple"), purple, null)
        )
    }

    @Test
    fun labelFallsBackToBaseNameWithoutDriver() {
        assertEquals(
            "Mister Purple",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.SWITCH, "purple"), null, null)
        )
        assertEquals(
            "Apex",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.SWITCH, "balemuni"), null, null)
        )
    }

    @Test
    fun apexLabelCarriesItsTagVersion() {
        val apex = driver("balemuni", latest = listOf("V2"))
        assertEquals(
            "Apex V2",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.SWITCH, "balemuni"), apex, null)
        )
    }

    @Test
    fun whitebelyashResolvesNewestMainlineAndLabelsIt() {
        val wb = driver(
            "whitebelyash",
            latest = listOf("tu_v32"),
            releases = listOf("tu_v31", "tu_v33", "tu_v32")
        )
        val resolved = DownloadsHub.resolveRecommendedAsset(wb, "8xx")
        assertEquals("tu_v33", resolved?.first?.tag)
        assertEquals(
            "Mainline Turnip v33",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.XBOX360, "whitebelyash"), wb, "8xx")
        )
    }

    @Test
    fun stevenMxzLabelUsesTurnipReleaseVersion() {
        val steven = DriverEntry(
            id = "stevenmxz",
            latest = listOf(
                DriverRelease(
                    tag = "v41", name = "Turnip v27.0.0-R4", date = "2026-12-13",
                    zips = listOf(DriverAsset("turnip-gen8.zip", "https://example.invalid/g8.zip", 1L))
                )
            ),
            releases = listOf(
                DriverRelease(
                    tag = "v41", name = "Turnip v27.0.0-R4", date = "2026-12-13",
                    zips = listOf(DriverAsset("turnip-gen8.zip", "https://example.invalid/g8.zip", 1L))
                )
            )
        )
        assertEquals(
            "Turnip Gen8 v27.0.0-R4",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.GAMECUBE, "stevenmxz"), steven, "8xx")
        )
    }

    @Test
    fun k11mch1LabelUsesTagVersion() {
        val k11 = DriverEntry(
            id = "k11mch1",
            latest = listOf(
                DriverRelease(
                    tag = "v26.0.0-rc08", name = "v26.0.0 - Revision 8 + super beta 8xx support",
                    date = "2026-12-08",
                    zips = listOf(DriverAsset("turnip-a8xx.zip", "https://example.invalid/k.zip", 1L))
                )
            ),
            releases = listOf(
                DriverRelease(
                    tag = "v26.0.0-rc08", name = "v26.0.0 - Revision 8 + super beta 8xx support",
                    date = "2026-12-08",
                    zips = listOf(DriverAsset("turnip-a8xx.zip", "https://example.invalid/k.zip", 1L))
                )
            )
        )
        assertEquals(
            "AdrenoToolsDrivers v26.0.0-rc08",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.PSP, "k11mch1"), k11, "8xx")
        )
    }

    @Test
    fun ddTurnipLabelVersionAndUnparseableFallback() {
        val dd = driver("dd-turnip", latest = listOf("v1.2"))
        assertEquals(
            "DD-Turnip v1.2",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.PC, "dd-turnip"), dd, null)
        )
        val nightly = driver("dd-turnip", latest = listOf("nightly-2026"))
        assertEquals(
            "DD-Turnip",
            DownloadsHub.recommendedDisplayName(rec(GameSystem.PC, "dd-turnip"), nightly, null)
        )
    }

    @Test
    fun noRecommendationCarriesAHardcodedVersion() {
        GameSystem.entries.forEach { system ->
            DownloadsHub.recommendedDrivers(system).forEach { r ->
                assertTrue(
                    "${r.driverId} shortName '${r.shortName}' must be version-less",
                    !Regex("""(T\d+|v\d+|\(latest\))""").containsMatchIn(r.shortName)
                )
            }
        }
    }
}
