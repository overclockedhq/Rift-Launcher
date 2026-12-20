package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixed-height home geometry (Bug 12, Dec 20 retest): Pages /
 * Scroll right must fit the full 12×6. The width-derived square
 * cell alone left the sixth row unusable on the Odin (capacity
 * 5); fixed-height metrics derive the cell from both
 * constraints so six rows fit by construction, squares intact.
 * Reference geometry: Odin landscape at the default 90% UI
 * scale (viewport 1067×457dp, width cell ~86dp).
 */
class HomeGridMetricsTest {

    private fun metrics(
        fixedHeight: Boolean,
        statsStripVisible: Boolean = false,
        driveModeVisible: Boolean = false
    ) = homeGridMetrics(
        viewportWidthDp = 1067f,
        viewportHeightDp = 457f,
        statsStripVisible = statsStripVisible,
        driveModeVisible = driveModeVisible,
        bottomClearanceDp = 94f,
        fixedHeight = fixedHeight
    )

    @Test fun fixedHeightFitsSixRows() {
        val m = metrics(fixedHeight = true)
        assertEquals(HOME_GRID_ROWS, m.rowCapacity)
        // Six square rows fit inside the available height.
        val available = m.viewportHeightDp - m.widgetsTopDp - m.bottomReserveDp
        assertTrue(m.cellWidthDp * HOME_GRID_ROWS <= available + 0.01f)
        // The cell never exceeds the width-derived square cell.
        assertTrue(m.cellWidthDp <= homeCellDp(1067f - 40f) + 0.01f)
        assertEquals(m.cellWidthDp, m.rowHeightDp, 0.001f)
    }

    @Test fun fixedHeightFitsSixRowsWithStripAndDrive() {
        val m = metrics(fixedHeight = true, statsStripVisible = true, driveModeVisible = true)
        assertEquals(HOME_GRID_ROWS, m.rowCapacity)
    }

    @Test fun scrollDownKeepsWidthCell() {
        val m = metrics(fixedHeight = false)
        assertEquals(homeCellDp(1067f - 40f), m.cellWidthDp, 0.001f)
    }

    @Test fun raisedTopLimit() {
        // Bug 12: content rests at the raised top limit in
        // every mode (was 40dp, which cost Pages its sixth row).
        // R2 Bug 7 (Dec 20): 14dp overshot — the top row rode
        // over the greeting/status pill on Chris's Odin; 26dp
        // restores the small clean gap from his target shot
        // and the fixed-height metrics still fit 12×6.
        assertEquals(26f, HOME_TOP_PADDING_DP, 0.001f)
        assertEquals(HOME_TOP_PADDING_DP, metrics(fixedHeight = true).topPaddingDp, 0.001f)
    }
}
