package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 0.5.6: the Free this week widget's data — Overclocked Weekly's
 * FreeGG picks, read from the newsletter itself.
 *
 * Source (probed live 2026-12-12): the index at
 * overclockedhq.com/newsletter links each Friday issue at
 * /newsletter/<YYYY-MM-DD>; the latest issue carries a
 * "Picks from FreeGG (freegg.gg)" section whose list items read
 * "<b>Title</b> (Store, normally $X): ... Free to keep until ...
 * Claim on FreeGG" with the claim link to freegg.gg/free/<slug>.
 * The parser below is written against that real HTML (and pinned
 * by a fixture test); anything it cannot read yields no picks,
 * never a crash and never invented games.
 *
 * Cache: the parsed picks + issue date live in DataStore (the
 * launcher store, AppUpdate's prefs pattern) and refresh when
 * older than 12 hours, on the widget's compose, off the UI
 * thread. A failed refresh keeps showing the stale cache with
 * its "Updated <date>" line; with no cache at all the widget
 * shows its tap-to-retry state.
 */
object FreeThisWeek {
    private const val TAG = "FreeThisWeek"
    private const val INDEX_URL = "https://overclockedhq.com/newsletter"
    private const val SITE = "https://overclockedhq.com"

    /** Refresh the cache once it is older than this (12 hours). */
    const val STALE_AFTER_MS: Long = 12 * 60 * 60_000L

    private val cacheKey = stringPreferencesKey("free_this_week_json")
    private val json = Json { ignoreUnknownKeys = true }

    /** One free-to-keep pick from the newsletter's FreeGG section. */
    @Serializable
    data class FreePick(
        val title: String,
        val store: String = "",
        /** Normal price as printed ("24.99"), or null when unstated. */
        val price: String? = null,
        /** Free-until text as printed ("Mon Dec 14, 1:00 PM CT"), or null. */
        val freeUntil: String? = null,
        /** The FreeGG claim link, or the issue URL when none parsed. */
        val claimUrl: String = ""
    )

    /** The persisted cache: picks plus where and when they came from. */
    @Serializable
    data class FreeWeekCache(
        val issueDate: String = "",
        val issueUrl: String = INDEX_URL,
        val fetchedAtMs: Long = 0L,
        val picks: List<FreePick> = emptyList()
    )

    /** What the widget renders: picks, provenance, and honesty flags. */
    data class FreeWeekState(
        val picks: List<FreePick> = emptyList(),
        val issueDate: String = "",
        val issueUrl: String = INDEX_URL,
        val fetchedAtMs: Long = 0L,
        /** True when the picks are older than [STALE_AFTER_MS]. */
        val stale: Boolean = false,
        /** True when a load was attempted and produced nothing. */
        val failed: Boolean = false
    )

    fun isStale(fetchedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        fetchedAtMs <= 0L || nowMs - fetchedAtMs > STALE_AFTER_MS

    /** "Updated Dec 11" for the stale-cache footer. */
    fun updatedLabel(fetchedAtMs: Long): String {
        if (fetchedAtMs <= 0L) return ""
        val date = Instant.ofEpochMilli(fetchedAtMs)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        return "Updated " + date.format(DateTimeFormatter.ofPattern("MMM d"))
    }

    /**
     * The header's deadline text: "Ends Dec 14" from the first
     * pick whose free-until text names a month and day, else
     * "Ending soon" when some pick has a deadline, else null
     * (no deadline printed — the header shows nothing rather
     * than inventing one).
     */
    fun endsLabel(picks: List<FreePick>): String? {
        val monthDay = Regex(
            "\\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\s+(\\d{1,2})\\b"
        )
        for (pick in picks) {
            val until = pick.freeUntil ?: continue
            monthDay.find(until)?.let { return "Ends ${it.value}" }
        }
        return if (picks.any { it.freeUntil != null }) "Ending soon" else null
    }

    /** Short "until Dec 14" for a row, or null when unstated. */
    fun untilShortLabel(pick: FreePick): String? {
        val until = pick.freeUntil ?: return null
        val monthDay = Regex(
            "\\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\s+(\\d{1,2})\\b"
        )
        return monthDay.find(until)?.let { "until ${it.value}" }
    }

    /**
     * Short storefront name for a pick's chip ("Epic", "Steam"),
     * or null when no reliable signal names one — the widget
     * then shows no chip rather than guessing. The newsletter's
     * printed store wins ("Epic Games Store" -> "Epic"); a
     * claim link that points straight at a store is the
     * fallback (today's links go through freegg.gg, so this
     * only fires if the newsletter starts linking stores
     * directly). "FreeGG" is never returned: it is where the
     * picks come from, not where a game is claimed.
     */
    fun storefrontLabel(pick: FreePick): String? {
        val printed = pick.store.trim()
        if (printed.isNotEmpty()) return shortenStoreName(printed)
        val url = pick.claimUrl.lowercase()
        return when {
            "epicgames.com" in url -> "Epic"
            "steampowered.com" in url -> "Steam"
            "gog.com" in url -> "GOG"
            "stove.com" in url -> "STOVE"
            "itch.io" in url -> "itch.io"
            "humblebundle.com" in url -> "Humble"
            "fanatical.com" in url -> "Fanatical"
            "indiegala.com" in url -> "IndieGala"
            "xbox.com" in url || "microsoft.com" in url -> "Xbox"
            "playstation.com" in url -> "PlayStation"
            "nintendo.com" in url -> "Nintendo"
            "ubisoft.com" in url -> "Ubisoft"
            "ea.com" in url -> "EA"
            "amazon." in url -> "Amazon"
            else -> null
        }
    }

    /** "Epic Games Store" -> "Epic"; unknown names keep a short form. */
    private fun shortenStoreName(store: String): String {
        val lower = store.lowercase()
        val known = when {
            "epic" in lower -> "Epic"
            "steam" in lower -> "Steam"
            "gog" in lower -> "GOG"
            "stove" in lower -> "STOVE"
            "itch" in lower -> "itch.io"
            "humble" in lower -> "Humble"
            "fanatical" in lower -> "Fanatical"
            "indiegala" in lower -> "IndieGala"
            "xbox" in lower || "microsoft" in lower -> "Xbox"
            "playstation" in lower -> "PlayStation"
            "nintendo" in lower -> "Nintendo"
            "ubisoft" in lower -> "Ubisoft"
            "prime gaming" in lower -> "Prime Gaming"
            "amazon" in lower -> "Amazon"
            "ea app" in lower || lower == "ea" || "origin" in lower -> "EA"
            else -> null
        }
        if (known != null) return known
        val base = store
            .removeSuffix(" Games Store")
            .removeSuffix(" Store")
            .trim()
            .ifBlank { store }
        return if (base.length <= 14) base
        else base.substringBefore(' ').take(14)
    }

    // ---- parsing (pure; pinned by FreeThisWeekTest) ----

    private val issueDateRegex = Regex("/newsletter/(\\d{4}-\\d{2}-\\d{2})")

    /** The newest issue date linked from the index HTML, or null. */
    fun parseLatestIssueDate(indexHtml: String): String? =
        issueDateRegex.findAll(indexHtml).map { it.groupValues[1] }.maxOrNull()

    /** The newest issue URL linked from the index HTML, or null. */
    fun parseLatestIssueUrl(indexHtml: String): String? =
        parseLatestIssueDate(indexHtml)?.let { "$SITE/newsletter/$it" }

    private val boldRegex = Regex("<(?:b|strong)>(.*?)</(?:b|strong)>", RegexOption.DOT_MATCHES_ALL)
    private val hrefRegex = Regex("href=\"([^\"]+)\"")
    private val storePriceRegex = Regex(
        "\\(([^,()]+),\\s*normally\\s*\\$([0-9]+(?:\\.[0-9]{1,2})?)\\)"
    )
    private val freeUntilRegex = Regex(
        "(?i)free[^.]*?until\\s+([^.<]+)"
    )
    private val tagRegex = Regex("<[^>]+>")

    private fun decodeEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&rsquo;", "'")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun stripTags(html: String): String =
        decodeEntities(tagRegex.replace(html, " "))
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * The FreeGG picks from one issue's HTML: the list items
     * between the "Picks from FreeGG" heading and the next
     * section heading. An item needs a bold title to count;
     * store, price, deadline and claim link are read when
     * present and left blank when not. Returns empty when the
     * section is missing (an issue without picks) — the caller
     * treats empty as "no picks this week", never an error to
     * paper over with invented rows.
     */
    fun parseFreePicks(issueHtml: String, issueUrl: String): List<FreePick> {
        val sectionStart = issueHtml.indexOf("Picks from")
        if (sectionStart < 0) return emptyList()
        val afterHeading = issueHtml.indexOf("<h2", sectionStart + 10)
        val section = if (afterHeading > sectionStart) {
            issueHtml.substring(sectionStart, afterHeading)
        } else {
            issueHtml.substring(sectionStart)
        }
        val picks = mutableListOf<FreePick>()
        for (chunk in section.split("<li").drop(1)) {
            val item = chunk.substringBefore("</li>")
            val title = boldRegex.find(item)?.groupValues?.get(1)
                ?.let { stripTags(it) }
                ?.takeIf { it.isNotBlank() }
                ?: continue
            val text = stripTags(item)
            val storePrice = storePriceRegex.find(text)
            val freeUntil = freeUntilRegex.find(text)?.groupValues?.get(1)
                ?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() }
            val hrefs = hrefRegex.findAll(item).map { decodeEntities(it.groupValues[1]) }.toList()
            val claim = hrefs.firstOrNull { it.contains("freegg.gg/free") }
                ?: hrefs.firstOrNull { it.contains("freegg.gg") }
                ?: issueUrl
            picks += FreePick(
                title = title,
                store = storePrice?.groupValues?.get(1)?.trim().orEmpty(),
                price = storePrice?.groupValues?.get(2),
                freeUntil = freeUntil,
                claimUrl = claim
            )
            if (picks.size >= 3) break
        }
        return picks
    }

    // ---- cache + fetch ----

    /** The stored cache, or null when nothing was ever fetched. */
    suspend fun cached(context: Context): FreeWeekCache? = runCatching {
        val prefs = context.launcherDataStore.data.first()
        prefs[cacheKey]?.let { json.decodeFromString(FreeWeekCache.serializer(), it) }
    }.getOrNull()

    private suspend fun saveCache(context: Context, cache: FreeWeekCache) {
        runCatching {
            context.launcherDataStore.edit {
                it[cacheKey] = json.encodeToString(FreeWeekCache.serializer(), cache)
            }
        }.onFailure { Log.w(TAG, "could not save FreeGG cache: ${it.message}") }
    }

    private fun fetchText(url: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "text/html")
            connection.setRequestProperty("User-Agent", "Rift/0.5.6 (Android launcher)")
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "newsletter fetch $url -> ${connection.responseCode}")
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "newsletter fetch failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * The widget's load: a fresh cache answers immediately;
     * otherwise the index is fetched for the latest issue, the
     * issue is fetched and parsed, and a good parse replaces the
     * cache. Any failure falls back to the stale cache when one
     * exists (flagged [FreeWeekState.stale]), else a failed
     * state the widget turns into its tap-to-retry row.
     */
    suspend fun load(context: Context, forceRefresh: Boolean = false): FreeWeekState =
        withContext(Dispatchers.IO) {
            val cache = cached(context)
            val now = System.currentTimeMillis()
            if (cache != null && cache.picks.isNotEmpty() &&
                !forceRefresh && !isStale(cache.fetchedAtMs, now)
            ) {
                return@withContext FreeWeekState(
                    picks = cache.picks,
                    issueDate = cache.issueDate,
                    issueUrl = cache.issueUrl,
                    fetchedAtMs = cache.fetchedAtMs,
                    stale = false
                )
            }
            val issueUrl = fetchText(INDEX_URL)?.let { parseLatestIssueUrl(it) }
            val issueDate = issueUrl?.substringAfterLast('/').orEmpty()
            val picks = issueUrl?.let { url ->
                fetchText(url)?.let { parseFreePicks(it, url) }
            }.orEmpty()
            if (issueUrl != null && picks.isNotEmpty()) {
                val fresh = FreeWeekCache(
                    issueDate = issueDate,
                    issueUrl = issueUrl,
                    fetchedAtMs = now,
                    picks = picks
                )
                saveCache(context, fresh)
                return@withContext FreeWeekState(
                    picks = picks,
                    issueDate = issueDate,
                    issueUrl = issueUrl,
                    fetchedAtMs = now,
                    stale = false
                )
            }
            if (cache != null && cache.picks.isNotEmpty()) {
                return@withContext FreeWeekState(
                    picks = cache.picks,
                    issueDate = cache.issueDate,
                    issueUrl = cache.issueUrl,
                    fetchedAtMs = cache.fetchedAtMs,
                    stale = true
                )
            }
            FreeWeekState(issueUrl = issueUrl ?: INDEX_URL, failed = true)
        }
}
