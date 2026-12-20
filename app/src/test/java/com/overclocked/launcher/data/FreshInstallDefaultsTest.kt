package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fresh-install defaults (Chris, Dec 19, 2026):
 *  - the default accent is Rift coral #E05A4E. The accent flow
 *    reads `prefs[accentArgbKey] ?: DEFAULT_ACCENT_ARGB`, so
 *    this constant only ever applies when no accent pref is
 *    stored — an upgraded install keeps its saved accent.
 *  - the SHOWROOM seed places Jump Back In at the Large
 *    footprint (6 cols x 3 rows) so the hero + Also-recent
 *    2x2 rail shows out of the box. The seed only runs when
 *    no JUMP_BACK_IN widget exists yet, so existing layouts
 *    keep their JBI size.
 */
class FreshInstallDefaultsTest {

    @Test fun defaultAccentIsCoral() {
        assertEquals(0xFFE05A4E.toInt(), LauncherRepository.DEFAULT_ACCENT_ARGB)
    }

    @Test fun jumpBackInSeedIsLargeFootprint() {
        val seed = TileSize(1f, LauncherRepository.JUMP_BACK_IN_SEED_HEIGHT_DP)
        // Large face conditions (JumpBackInHeroCard): 3+ rows
        // and at least 4 columns wide for the 2x2 rail.
        assertEquals(3, seed.gridRows())
        assertEquals(6, seed.spanCols())
        assertTrue(seed.gridRows() >= 3 && seed.spanCols() >= 4)
        // The seed quantizes to exactly 3 rows (no drift).
        assertEquals(288f, seed.boxQuantized().heightDp, 0.001f)
    }
}
