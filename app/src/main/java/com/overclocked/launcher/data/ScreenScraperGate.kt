package com.overclocked.launcher.data

/**
 * B77 (public 0.5.0): ScreenScraper is switched off until Rift's own
 * ScreenScraper developer account is approved.
 *
 * While [AVAILABLE] is false:
 * - [MetadataCredentials.hasScreenScraper] is always false, so metadata
 *   scraping skips ScreenScraper (TheGamesDB, IGDB, EmuMovies, MobyGames
 *   and the keyless sources still run), and the bulk spine pass never
 *   calls it (spines fall back to the box-art edge slice).
 * - Settings shows the ScreenScraper row as "Coming soon", greyed out,
 *   with no dialog, so nobody can enter credentials.
 * - Browse artwork shows ScreenScraper as a disabled "Coming soon"
 *   source and hides the Spine category (no source has spines yet).
 *
 * Flip to true once the developer credentials are in place.
 */
object ScreenScraperGate {
    const val AVAILABLE = false
    const val COMING_SOON = "Coming soon"
}
