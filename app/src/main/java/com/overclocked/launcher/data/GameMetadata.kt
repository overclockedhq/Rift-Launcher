package com.overclocked.launcher.data

import kotlinx.serialization.Serializable

/**
 * Rich game metadata pulled in while scraping (v0.1.6) — a scrape
 * gives the user more than just a picture.
 *
 * Every field is nullable and stays null when its source has nothing
 * to offer: nothing here is ever invented. Sources:
 * - HowLongToBeat (unofficial `POST /api/search`, no key): main /
 *   main+extras / completionist times in hours, plus a 0–100 review
 *   score when HowLongToBeat reports one.
 * - Wikipedia (public summary API, no key): a short description and
 *   LaunchBox-style facts parsed from the article's opening lines —
 *   genre, release year, developer, publisher, players. Parsing is
 *   best-effort; a field is blank when the article does not state it
 *   in a recognizable form.
 *
 * What has NO free route — and is therefore left blank, honestly:
 * a standalone critic rating (LaunchBox GamesDB, IGDB, RAWG and
 * TheGamesDB all need their own API key). The UI says so instead of
 * showing a made-up number.
 */
@Serializable
data class GameMetadata(
    /** Short description (first lines of the Wikipedia summary). */
    val description: String? = null,
    /** Main-story time in hours (HowLongToBeat). */
    val hltbMainHours: Double? = null,
    /** Main + extras time in hours (HowLongToBeat). */
    val hltbExtraHours: Double? = null,
    /** Completionist time in hours (HowLongToBeat). */
    val hltbCompletionistHours: Double? = null,
    /** HowLongToBeat review score, 0–100, when reported. */
    val hltbReviewScore: Int? = null,
    /** Genre phrase, e.g. "action-adventure" (Wikipedia). */
    val genre: String? = null,
    /** Release year (Wikipedia). */
    val releaseYear: Int? = null,
    /** Developer (Wikipedia, "developed by …"). */
    val developer: String? = null,
    /** Publisher (Wikipedia, "published by …"). */
    val publisher: String? = null,
    /** "Single-player", "Multiplayer", or "Single-player & multiplayer". */
    val players: String? = null,
    /** When this metadata was fetched (epoch millis). */
    val fetchedEpochMs: Long = 0
) {
    /** True when at least one field actually has data. */
    val hasAnything: Boolean
        get() = description != null || hltbMainHours != null || hltbExtraHours != null ||
            hltbCompletionistHours != null || hltbReviewScore != null || genre != null ||
            releaseYear != null || developer != null || publisher != null || players != null
}
