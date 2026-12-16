package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.5.6: Free this week newsletter parsing. The fixtures are
 * trimmed from the real pages (probed live 2026-12-12): the
 * index links, issue #7's FreeGG section (2026-12-11), and the
 * 2026-11-27 issue's different deadline phrasing.
 */
class FreeThisWeekTest {

    private val indexHtml = """
        <a href="/newsletter/2026-11-27">Issue 6</a>
        <a href="/newsletter/2026-12-11">Issue 7</a>
        <a href="/newsletter/2026-11-20">Issue 5</a>
    """.trimIndent()

    // Issue #7 (2026-12-11), FreeGG section verbatim, trimmed.
    private val issueHtml = """
        <h2>Picks from <a href="https://freegg.gg" target="_blank" rel="noopener">FreeGG (freegg.gg)</a></h2>
        <p>A daily email of free-to-keep PC games.</p>
        <ul><li><b>GigaBash</b> (STOVE, normally ${'$'}24.99): a 1-4 player kaiju brawler. STOVE lists no end date, so it may not still be free by Friday. <a href="https://freegg.gg/free/gigabash/?utm_source=overclocked&amp;utm_medium=newsletter" target="_blank" rel="noopener">Claim on FreeGG</a></li><li><b>Julai</b> (Epic Games Store, normally ${'$'}9.99): a casual sci-fi space shooter. Free to keep until Mon Dec 14, 1:00 PM CT. <a href="https://freegg.gg/free/julai/?utm_source=overclocked&amp;utm_medium=newsletter" target="_blank" rel="noopener">Claim on FreeGG</a></li><li><b>Zi</b> (Epic Games Store, normally ${'$'}9.99): a top-down 3D tank shooter. Free to keep until Mon Dec 14, 1:00 PM CT. <a href="https://freegg.gg/free/zi/?utm_source=overclocked&amp;utm_medium=newsletter" target="_blank" rel="noopener">Claim on FreeGG</a></li></ul>
        <h2>More news this week</h2>
        <ul><li><b>PPSSPP 2.0</b> is stable.</li></ul>
    """.trimIndent()

    // 2026-11-27 issue: "Free to keep from ... until ..." and
    // "Free now until ..." phrasings.
    private val olderIssueHtml = """
        <h2>Picks from <a href="https://freegg.gg">FreeGG (freegg.gg)</a></h2>
        <ul><li><b>Bread and Fred</b> (Epic Games Store, normally ${'$'}14.99): a co-op penguin climbing platformer. Free to keep from Thu Nov 26, 10:00 AM CT until Thu Dec 3, 10:00 AM CT. <a href="https://freegg.gg/free/bread-and-fred/">Claim on FreeGG</a></li><li><b>Contractor: The Clean Up Part 2</b> (Epic Games Store, normally ${'$'}3.99): drive a loader. Free now until Wed Dec 2, 4:00 AM CT. <a href="https://freegg.gg/free/contractor-the-clean-up-part-2/">Claim on FreeGG</a></li></ul>
        <h2>More news this week</h2>
    """.trimIndent()

    @Test fun latestIssueIsTheNewestDate() {
        assertEquals("2026-12-11", FreeThisWeek.parseLatestIssueDate(indexHtml))
        assertEquals(
            "https://overclockedhq.com/newsletter/2026-12-11",
            FreeThisWeek.parseLatestIssueUrl(indexHtml)
        )
        assertNull(FreeThisWeek.parseLatestIssueUrl("<p>no issues</p>"))
    }

    @Test fun parsesIssueSevenPicks() {
        val picks = FreeThisWeek.parseFreePicks(
            issueHtml, "https://overclockedhq.com/newsletter/2026-12-11"
        )
        assertEquals(3, picks.size)
        assertEquals("GigaBash", picks[0].title)
        assertEquals("STOVE", picks[0].store)
        assertEquals("24.99", picks[0].price)
        assertNull(picks[0].freeUntil)
        assertEquals(
            "https://freegg.gg/free/gigabash/?utm_source=overclocked&utm_medium=newsletter",
            picks[0].claimUrl
        )
        assertEquals("Julai", picks[1].title)
        assertEquals("Epic Games Store", picks[1].store)
        assertEquals("Mon Dec 14, 1:00 PM CT", picks[1].freeUntil)
        assertEquals("Zi", picks[2].title)
    }

    @Test fun parsesOlderDeadlinePhrasings() {
        val picks = FreeThisWeek.parseFreePicks(
            olderIssueHtml, "https://overclockedhq.com/newsletter/2026-11-27"
        )
        assertEquals(2, picks.size)
        assertEquals("Thu Dec 3, 10:00 AM CT", picks[0].freeUntil)
        assertEquals("Wed Dec 2, 4:00 AM CT", picks[1].freeUntil)
        assertEquals("3.99", picks[1].price)
    }

    @Test fun sectionEndsAtNextHeading() {
        val picks = FreeThisWeek.parseFreePicks(
            issueHtml, "https://overclockedhq.com/newsletter/2026-12-11"
        )
        assertTrue(picks.none { it.title.contains("PPSSPP") })
    }

    @Test fun missingSectionParsesEmpty() {
        assertTrue(
            FreeThisWeek.parseFreePicks("<h2>News</h2><p>hi</p>", "x").isEmpty()
        )
    }

    @Test fun endsLabelUsesFirstDatedPick() {
        val picks = FreeThisWeek.parseFreePicks(
            issueHtml, "https://overclockedhq.com/newsletter/2026-12-11"
        )
        assertEquals("Ends Dec 14", FreeThisWeek.endsLabel(picks))
        assertEquals("until Dec 14", FreeThisWeek.untilShortLabel(picks[1]))
        assertNull(FreeThisWeek.untilShortLabel(picks[0]))
        assertNull(FreeThisWeek.endsLabel(listOf(picks[0])))
    }

    @Test fun storefrontLabelShortensPrintedStores() {
        val picks = FreeThisWeek.parseFreePicks(issueHtml, "x")
        assertEquals("STOVE", FreeThisWeek.storefrontLabel(picks[0]))
        assertEquals("Epic", FreeThisWeek.storefrontLabel(picks[1]))
        assertEquals("Epic", FreeThisWeek.storefrontLabel(picks[2]))
    }

    @Test fun storefrontLabelFallsBackToClaimHost() {
        val steam = FreeThisWeek.FreePick(
            title = "X",
            claimUrl = "https://store.steampowered.com/app/123/X/"
        )
        assertEquals("Steam", FreeThisWeek.storefrontLabel(steam))
        val gog = FreeThisWeek.FreePick(
            title = "Y", claimUrl = "https://www.gog.com/game/y"
        )
        assertEquals("GOG", FreeThisWeek.storefrontLabel(gog))
    }

    @Test fun storefrontLabelOmitsWhenUnknown() {
        // A FreeGG claim link names no storefront: no chip,
        // never a guess and never "FreeGG".
        val pick = FreeThisWeek.FreePick(
            title = "Z", claimUrl = "https://freegg.gg/free/z/"
        )
        assertNull(FreeThisWeek.storefrontLabel(pick))
    }

    @Test fun storefrontLabelKeepsUnknownPrintedStoreShort() {
        val pick = FreeThisWeek.FreePick(title = "W", store = "Gamesplanet")
        assertEquals("Gamesplanet", FreeThisWeek.storefrontLabel(pick))
        val long = FreeThisWeek.FreePick(
            title = "V", store = "Some Very Long Storefront Name"
        )
        assertEquals("Some", FreeThisWeek.storefrontLabel(long))
    }

    @Test fun stalenessWindow() {
        val now = 1_700_000_000_000L
        assertTrue(FreeThisWeek.isStale(0L, now))
        assertTrue(FreeThisWeek.isStale(now - 13 * 3_600_000L, now))
        assertTrue(!FreeThisWeek.isStale(now - 11 * 3_600_000L, now))
    }
}
