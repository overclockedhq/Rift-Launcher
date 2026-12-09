package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** B76: ScreenScraper box-2D-side region pick, and the scrape-version refresh marker. */
class SpinePickTest {
    private val pick = MetadataAggregator.ScreenScraper::pickSpineUrl

    @Test fun prefersWorldThenUs() {
        assertEquals("w", pick(listOf("jp" to "j", "us" to "u", "wor" to "w")))
        assertEquals("u", pick(listOf("jp" to "j", "eu" to "e", "us" to "u")))
    }

    @Test fun fallsBackToFirstWhenNoPreferredRegion() {
        assertEquals("x", pick(listOf("kr" to "x", "br" to "y")))
    }

    @Test fun skipsBlankAndEmpty() {
        assertNull(pick(emptyList()))
        assertEquals("u", pick(listOf("wor" to "", "us" to "u")))
        assertNull(pick(listOf("us" to null)))
    }

    @Test fun oldRecordsAreBelowCurrentScrapeVersion() {
        assert(GameMetadata().scrapeVersion < METADATA_SCRAPE_VERSION)
    }
}
