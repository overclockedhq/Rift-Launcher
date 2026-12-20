package com.overclocked.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Updates row density (Chris, Dec 20, 2026, Bug 9): the
 * row count comes from the tile's real height — the
 * ~3x2 screenshot footprint fits three compact rows
 * (not one over dead space), the ~4x4 footprint fits
 * six, and a 1-row tile never drops below one.
 */
class UpdatesDensityTest {

    @Test fun twoRowTileShowsThree() {
        // 2 square rows at the Odin cell (~77dp) = ~154dp.
        assertEquals(3, updatesRowCount(154f))
    }

    @Test fun fourRowTileShowsSix() {
        // 4 square rows = ~307dp: Rift + five emulators,
        // no dead band (the screenshot showed 3 + "+3
        // more" with space to spare).
        assertEquals(6, updatesRowCount(307f))
    }

    @Test fun threeRowTileShowsFour() {
        assertEquals(4, updatesRowCount(231f))
    }

    @Test fun oneRowTileShowsOne() {
        assertEquals(1, updatesRowCount(77f))
        assertEquals(1, updatesRowCount(40f))
    }

    @Test fun tallTileKeepsGrowing() {
        assertEquals(8, updatesRowCount(384f))
    }
}
