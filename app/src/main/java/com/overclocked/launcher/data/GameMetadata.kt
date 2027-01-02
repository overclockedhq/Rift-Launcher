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
    // ---- B72: metadata aggregator fields ----
    /** Full release date, yyyy-MM-dd when known. */
    val releaseDate: String? = null,
    /** Genre names from the scraped sources. */
    val genres: List<String> = emptyList(),
    /** Rating normalized to 0-10. */
    val rating: Double? = null,
    /** Which source the rating came from. */
    val ratingSource: String? = null,
    /** Screenshot URLs (up to 4). */
    val screenshots: List<String> = emptyList(),
    val fanArtUrl: String? = null,
    /** Gameplay video: an mp4 snap (ScreenScraper/EmuMovies) or a YouTube link (IGDB). */
    val videoUrl: String? = null,
    val manualUrl: String? = null,
    /** B76: the box spine image (ScreenScraper box-2D-side), region-picked. */
    val spineUrl: String? = null,
    /** B76: which scraper version produced this record; older records are re-fetched once so they gain a spine. */
    val scrapeVersion: Int = 0,
    /** Sources that contributed, in order. */
    val sources: List<String> = emptyList(),
    /** True after a hand edit; a later scrape only fills blanks. */
    val userEdited: Boolean = false,
    /** When this metadata was fetched (epoch millis). */
    val fetchedEpochMs: Long = 0
) {
    /** True when at least one field actually has data. */
    val hasAnything: Boolean
        get() = description != null || hltbMainHours != null || hltbExtraHours != null ||
            hltbCompletionistHours != null || hltbReviewScore != null || genre != null ||
            releaseYear != null || developer != null || publisher != null || players != null ||
            releaseDate != null || genres.isNotEmpty() || rating != null || screenshots.isNotEmpty() ||
            fanArtUrl != null || videoUrl != null || manualUrl != null || spineUrl != null

    /** Genres for display: the list when present, else the single Wikipedia phrase. */
    val displayGenres: List<String>
        get() = dedupeGenreTokens(genres.ifEmpty { listOfNotNull(genre) })
}

/**
 * Split scraped genre strings on commas and drop later tokens that
 * repeat an earlier token or slash-separated piece, ignoring case.
 * "Shooter / TPV, Racing, Driving, Shooter" becomes
 * "Shooter / TPV, Racing, Driving".
 */
fun dedupeGenreTokens(raw: List<String>): List<String> {
    val seen = linkedSetOf<String>()
    val out = mutableListOf<String>()
    for (entry in raw) {
        for (commaPart in entry.split(',')) {
            val token = commaPart.trim()
            if (token.isEmpty()) continue
            val key = token.lowercase()
            val pieces = token.split('/').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            if (key in seen || (pieces.size == 1 && pieces[0] in seen)) continue
            out += token
            seen += key
            pieces.forEach { seen += it }
        }
    }
    return out
}

/** Bumped when the scraper starts collecting something new, so already-scraped games refresh once (B76: spines). */
const val METADATA_SCRAPE_VERSION = 2
