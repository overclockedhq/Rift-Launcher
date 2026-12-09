package com.overclocked.launcher.data

import android.util.Log
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Rich game metadata, fetched while scraping (v0.1.6).
 *
 * Two free, no-key sources — nothing here needs an API key:
 * - HowLongToBeat: `POST https://howlongtobeat.com/api/search`
 *   (the site's own search endpoint, as used by the public
 *   howlongtobeat libraries — unofficial, no key, no token as of
 *   2026). Main / main+extras / completionist times plus the
 *   HowLongToBeat review score. If HowLongToBeat changes the
 *   endpoint, these fields just come back blank — the scrape still
 *   works and the UI says the times are unavailable.
 * - Wikipedia: the public REST summary API (`/page/summary/{title}`),
 *   no key. A short description plus genre / release year /
 *   developer / publisher / players parsed from the article's
 *   opening lines. Best-effort parsing: a field stays blank when the
 *   article does not state it recognizably.
 *
 * Everything is best-effort and never throws: a failed lookup means
 * blank fields, not a failed scrape. No field is ever invented.
 * There is deliberately NO standalone critic rating here — LaunchBox
 * GamesDB, IGDB, RAWG and TheGamesDB all need their own API key,
 * so the UI says the rating is unavailable instead of faking one.
 */
object MetadataFetcher {
    private const val TAG = "MetadataFetcher"
    private const val HLTB_URL = "https://howlongtobeat.com/api/search"
    private const val WIKI_URL = "https://en.wikipedia.org/api/rest_v1/page/summary/"
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Fetch everything available for one title. Returns a (possibly
     * empty) [GameMetadata]; never null, never throws.
     */
    suspend fun fetchMetadata(title: String): GameMetadata = withContext(Dispatchers.IO) {
        val hltb = runCatching { fetchHltb(title) }.getOrNull()
        val wiki = runCatching { fetchWikipedia(title) }.getOrNull()
        val merged = GameMetadata(
            description = wiki?.description,
            hltbMainHours = hltb?.main,
            hltbExtraHours = hltb?.extra,
            hltbCompletionistHours = hltb?.completionist,
            hltbReviewScore = hltb?.reviewScore,
            genre = wiki?.genre,
            releaseYear = wiki?.releaseYear,
            developer = wiki?.developer,
            publisher = wiki?.publisher,
            players = wiki?.players,
            fetchedEpochMs = System.currentTimeMillis()
        )
        if (!merged.hasAnything) {
            Log.i(TAG, "No metadata found for \"$title\"")
        }
        merged
    }

    // ---- HowLongToBeat ----

    private data class HltbResult(
        val main: Double?,
        val extra: Double?,
        val completionist: Double?,
        val reviewScore: Int?
    )

    private fun fetchHltb(title: String): HltbResult? {
        var connection: HttpURLConnection? = null
        return try {
            val terms = title.split(Regex("\\s+")).filter { it.isNotBlank() }
            val body = buildString {
                append("{")
                append("\"searchType\":\"games\",")
                append("\"searchTerms\":[")
                append(terms.joinToString(",") { "\"${it.replace("\"", "")}\"" })
                append("],")
                append("\"searchPage\":1,\"size\":5,")
                append("\"searchOptions\":{\"games\":{\"userId\":0,\"platform\":\"\",")
                append("\"sortCategory\":\"popular\",\"rangeCategory\":\"main\",")
                append("\"rangeTime\":{\"min\":0,\"max\":0},")
                append("\"gameplay\":{\"perspective\":\"\",\"flow\":\"\",\"genre\":\"\"},")
                append("\"modifier\":\"\"},\"users\":{\"sortCategory\":\"postcount\"}},")
                append("\"filter\":\"\",\"sort\":0,\"randomizer\":0}")
            }
            connection = URL(HLTB_URL).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) OverclockedLauncher/0.1.6")
            connection.setRequestProperty("Origin", "https://howlongtobeat.com")
            connection.setRequestProperty("Referer", "https://howlongtobeat.com/")
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val data = runCatching {
                json.parseToJsonElement(response).jsonObject["data"]?.jsonArray
            }.getOrNull() ?: return null
            val normalizedTitle = normalize(title)
            val best = data.firstNotNullOfOrNull { element ->
                val obj = element.jsonObject
                val name = obj["game_name"]?.jsonPrimitive?.content ?: return@firstNotNullOfOrNull null
                val normalizedName = normalize(name)
                val matches = normalizedName == normalizedTitle ||
                    normalizedName.contains(normalizedTitle) ||
                    normalizedTitle.contains(normalizedName)
                if (!matches) return@firstNotNullOfOrNull null
                obj
            } ?: return null
            // Times come back as comp_main / comp_plus / comp_100
            // (older payloads used gameplay_main / gameplay_main_extra /
            // gameplay_completionist). The raw numbers are seconds in
            // the current payload and hours in the older one — the
            // >500 heuristic covers both: no real main-story time is
            // over 500 hours, and no seconds value for a real game is
            // under 500.
            fun hours(vararg keys: String): Double? {
                for (key in keys) {
                    val raw = best[key]?.jsonPrimitive?.double ?: continue
                    if (raw <= 0.0) return null
                    val value = if (raw > 500.0) raw / 3600.0 else raw
                    return ((value * 10).toInt() / 10.0).takeIf { it > 0 }
                }
                return null
            }
            val review = best["review_score"]?.jsonPrimitive?.int?.takeIf { it > 0 }
            HltbResult(
                main = hours("comp_main", "gameplay_main"),
                extra = hours("comp_plus", "gameplay_main_extra"),
                completionist = hours("comp_100", "gameplay_completionist"),
                reviewScore = review
            )
        } catch (e: Exception) {
            Log.w(TAG, "HowLongToBeat lookup failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    // ---- Wikipedia ----

    private data class WikiResult(
        val description: String?,
        val genre: String?,
        val releaseYear: Int?,
        val developer: String?,
        val publisher: String?,
        val players: String?
    )

    private fun fetchWikipedia(title: String): WikiResult? {
        var connection: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(title, "UTF-8").replace("+", "%20")
            connection = URL(WIKI_URL + encoded).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty(
                "User-Agent", "OverclockedLauncher/0.1.6 (https://overclockedhq.com)"
            )
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = runCatching { json.parseToJsonElement(response).jsonObject }.getOrNull()
                ?: return null
            // Only a real article about the game counts — disambiguation
            // pages and non-game pages are ignored.
            if (obj["type"]?.jsonPrimitive?.content != "standard") return null
            val extract = obj["extract"]?.jsonPrimitive?.content ?: return null
            if (!extract.contains("video game", ignoreCase = true)) return null
            WikiResult(
                description = shortDescription(extract),
                genre = parseGenre(extract),
                releaseYear = parseYear(extract),
                developer = parseCredit(extract, "developed by"),
                publisher = parseCredit(extract, "published by"),
                players = parsePlayers(extract)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Wikipedia lookup failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** First two sentences of the extract, capped at 280 characters. */
    private fun shortDescription(extract: String): String? {
        val sentences = extract.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        if (sentences.isEmpty()) return null
        val text = sentences.take(2).joinToString(" ").trim()
        if (text.length <= 280) return text
        return text.take(277).substringBeforeLast(' ') + "…"
    }

    /** "is a 2023 action-adventure game" → "action-adventure". */
    private fun parseGenre(extract: String): String? {
        val match = Regex(
            "is an? (?:\\d{4} )?(?:[a-z]+-? ?)*?([a-z]+(?:-[a-z]+)?(?: [a-z]+)?) (?:video )?game",
            RegexOption.IGNORE_CASE
        ).find(extract) ?: return null
        val genre = match.groupValues[1].trim().lowercase()
        if (genre.isBlank() || genre in setOf("video", "computer", "mobile", "a")) return null
        return genre.replaceFirstChar { it.uppercaseChar() }
    }

    /** First plausible release year in the extract. */
    private fun parseYear(extract: String): Int? {
        return Regex("\\b(19[7-9]\\d|20[0-3]\\d)\\b").find(extract)
            ?.groupValues?.get(1)?.toIntOrNull()
    }

    /** "developed by Nintendo" / "published by Electronic Arts" → the name. */
    private fun parseCredit(extract: String, phrase: String): String? {
        val match = Regex(
            Regex.escape(phrase) + "\\s+([A-Z][^,.;]{2,60})",
            RegexOption.IGNORE_CASE
        ).find(extract) ?: return null
        var name = match.groupValues[1].trim()
        // Cut off trailing " and ..." / " in ..." continuations.
        name = name.split(Regex("\\s+and\\s+|\\s+in\\s+"))[0].trim()
        return name.ifBlank { null }
    }

    private fun parsePlayers(extract: String): String? {
        val lower = extract.lowercase()
        val single = "single-player" in lower
        val multi = "multiplayer" in lower
        return when {
            single && multi -> "Single-player & multiplayer"
            single -> "Single-player"
            multi -> "Multiplayer"
            else -> null
        }
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}
