package com.overclocked.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Next unlock row density (Chris, Dec 19, 2026): the row
 * count comes from the tile's real height — the
 * screenshot footprint (2 rows, 192dp) fits two unlocks,
 * not one with dead space under it; larger tiles reach
 * five; a 1-row tile never drops below one.
 */
class NextUnlockDensityTest {

    @Test fun screenshotFootprintShowsTwo() {
        assertEquals(2, nextUnlockRowCount(192f))
    }

    @Test fun oneRowTileShowsOne() {
        assertEquals(1, nextUnlockRowCount(96f))
    }

    @Test fun largeTileShowsFourAndTallerReachesFive() {
        assertEquals(4, nextUnlockRowCount(288f))
        assertEquals(5, nextUnlockRowCount(384f))
    }

    @Test fun rowsHeightMatchesTheDensityRule() {
        assertEquals(122f, nextUnlockRowsHeight(2), 0.001f)
        assertEquals(202f, nextUnlockRowsHeight(4), 0.001f)
    }
}
