package com.overclocked.launcher.data

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Metadata source credentials (B72, Wave 2). ALL of these are
 * optional — Chris's rule (Dec 6, 2026): nobody should have to
 * create an account just to load up, scrape, and play. Anonymous /
 * keyless scraping keeps working wherever the source allows it
 * (HowLongToBeat + Wikipedia need nothing at all), and every
 * keyed source is simply skipped when its fields are blank.
 *
 * Stored as one JSON blob in DataStore (same exposure as the
 * SteamGridDB key — on-device only, never logged, never in a
 * public repo) — EXCEPT the ScreenScraper dev id/password, which
 * live encrypted (see [ScreenScraperCreds]) and are merged back in
 * on read. Nothing here is hardcoded or invented: every other
 * value is user-supplied in Settings → Artwork & SteamGridDB →
 * Metadata sources; the shared ScreenScraper pair comes from the
 * build (local.properties → BuildConfig).
 *
 * What each field is, and where the user gets it:
 * - ScreenScraper dev id / password: the USER's own developer
 *   credentials — an optional override (free registration at
 *   screenscraper.fr, "Developer" area). Stored encrypted, never
 *   in the DataStore blob. Blank = Rift's shared developer
 *   credentials from the build (local.properties → BuildConfig);
 *   with neither set the API answers nothing, so the source is
 *   skipped until credentials resolve.
 *   The user login (ssid / sspassword) is the optional extra that
 *   lifts the daily quota; blank = anonymous limits.
 * - TheGamesDB key: free key from thegamesdb.net (Account → API).
 * - EmuMovies user / key: the member API key from the EmuMovies
 *   account page; full video access is a paid subscription.
 * - MobyGames key: free key from mobygames.com (API section).
 * - IGDB client id / secret: a Twitch developer app
 *   (dev.twitch.tv) — the token is fetched on-device with the
 *   client-credentials flow, never stored.
 */
@Serializable
data class MetadataCredentials(
    val screenScraperDevId: String = "",
    val screenScraperDevPassword: String = "",
    val screenScraperUser: String = "",
    val screenScraperPassword: String = "",
    val theGamesDbKey: String = "",
    val emuMoviesUser: String = "",
    val emuMoviesKey: String = "",
    val mobyGamesKey: String = "",
    val igdbClientId: String = "",
    val igdbClientSecret: String = ""
) {
    /** The user's own dev pair is set (both fields filled). The fields are merged in from the encrypted store on read — see [ScreenScraperCreds]. */
    val hasUserScreenScraper: Boolean get() =
        screenScraperDevId.isNotBlank() && screenScraperDevPassword.isNotBlank()

    /** The dev credentials to actually use: the user's own pair wins, else Rift's shared build credentials. Null when neither is configured. */
    fun resolvedScreenScraperCreds(): Pair<String, String>? = ScreenScraperCreds.resolve(
        if (hasUserScreenScraper) screenScraperDevId to screenScraperDevPassword else null
    )

    /** Live when any credentials resolve — user override or shared build credentials (Dec 10: un-gated, ES-DE style). */
    val hasScreenScraper: Boolean get() = resolvedScreenScraperCreds() != null
    val hasTheGamesDb: Boolean get() = theGamesDbKey.isNotBlank()
    val hasEmuMovies: Boolean get() = emuMoviesKey.isNotBlank()
    val hasMobyGames: Boolean get() = mobyGamesKey.isNotBlank()
    val hasIgdb: Boolean get() = igdbClientId.isNotBlank() && igdbClientSecret.isNotBlank()
    /** How many keyed sources are configured (for the Settings row). */
    val configuredCount: Int
        get() = listOf(hasScreenScraper, hasTheGamesDb, hasEmuMovies, hasMobyGames, hasIgdb).count { it }

    /** Never print credential values: the data-class toString would list every field, passwords included. */
    override fun toString(): String =
        "MetadataCredentials(screenScraper=${when {
            hasUserScreenScraper -> "user"
            hasScreenScraper -> "shared"
            else -> "none"
        }}, theGamesDb=$hasTheGamesDb, emuMovies=$hasEmuMovies, mobyGames=$hasMobyGames, igdb=$hasIgdb)"
}

/** Small lenient JSON helpers — a source that changes shape returns nulls, never a crash. */
private fun JsonObject.str(key: String): String? =
    get(key)?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
private fun JsonObject.obj(key: String): JsonObject? = get(key) as? JsonObject
private fun JsonObject.arr(key: String): JsonArray? = get(key) as? JsonArray
private fun JsonObject.num(key: String): Double? = get(key)?.jsonPrimitive?.double
private fun JsonObject.intNum(key: String): Int? = get(key)?.jsonPrimitive?.int

/**
 * The metadata aggregator (B72, Wave 2): one entry point that
 * tries the six sources in priority order and fills missing
 * fields from the next source — it never hammers all six on every
 * lookup. An unconfigured source is skipped without a request,
 * and the walk stops early once the core facts are all filled
 * (description + release year + developer + publisher + genres).
 * Every call is best-effort and never throws: a failed source
 * just contributes nothing.
 *
 * Priority (Chris, Dec 9, 2026 — all six, in this order):
 * 1. ScreenScraper — descriptions, box art, screenshots, fan
 *    art, ratings, genres, players, release dates, video snaps,
 *    manuals. The only source with the full set.
 * 2. TheGamesDB — descriptions, box art, fan art, screenshots.
 * 3. MobyGames — descriptions, screenshots, covers, genres.
 * 4. IGDB — descriptions, screenshots, trailers (YouTube links),
 *    ratings, genres, players.
 * 5. EmuMovies — gameplay videos / video snaps + manuals + art.
 * 6. SteamGridDB — art only; already integrated elsewhere, so it
 *    contributes nothing to the metadata record itself.
 * Keyless fallback (always): HowLongToBeat times + Wikipedia
 * description/facts, from the existing [MetadataFetcher].
 */
object MetadataAggregator {
    private const val TAG = "MetadataAggregator"
    private val json = Json { ignoreUnknownKeys = true }

    /** A lookup is "done" when the core facts are all present. */
    private fun isComplete(md: GameMetadata): Boolean =
        md.description != null && md.releaseYear != null &&
            md.developer != null && md.publisher != null &&
            md.genres.isNotEmpty()

    /**
     * Merge [incoming] into [base], filling only fields [base]
     * does not already have. Used to stack sources in priority
     * order, and to re-scrape around a user's hand edits
     * ([GameMetadata.userEdited]) without overwriting them.
     */
    fun merge(base: GameMetadata, incoming: GameMetadata): GameMetadata = base.copy(
        description = base.description ?: incoming.description,
        releaseDate = base.releaseDate ?: incoming.releaseDate,
        releaseYear = base.releaseYear ?: incoming.releaseYear,
        developer = base.developer ?: incoming.developer,
        publisher = base.publisher ?: incoming.publisher,
        genre = base.genre ?: incoming.genre,
        genres = if (base.genres.isEmpty()) incoming.genres else base.genres,
        players = base.players ?: incoming.players,
        rating = base.rating ?: incoming.rating,
        ratingSource = base.ratingSource ?: incoming.ratingSource,
        screenshots = if (base.screenshots.isEmpty()) incoming.screenshots else base.screenshots,
        fanArtUrl = base.fanArtUrl ?: incoming.fanArtUrl,
        videoUrl = base.videoUrl ?: incoming.videoUrl,
        manualUrl = base.manualUrl ?: incoming.manualUrl,
        spineUrl = base.spineUrl ?: incoming.spineUrl,
        scrapeVersion = maxOf(base.scrapeVersion, incoming.scrapeVersion),
        hltbMainHours = base.hltbMainHours ?: incoming.hltbMainHours,
        hltbExtraHours = base.hltbExtraHours ?: incoming.hltbExtraHours,
        hltbCompletionistHours = base.hltbCompletionistHours ?: incoming.hltbCompletionistHours,
        hltbReviewScore = base.hltbReviewScore ?: incoming.hltbReviewScore,
        sources = (base.sources + incoming.sources).distinct()
    )

    /**
     * Fetch everything available for one title. Runs on IO, never
     * throws, and returns a (possibly empty) [GameMetadata] with
     * [GameMetadata.fetchedEpochMs] stamped.
     */
    suspend fun fetch(title: String, system: GameSystem, creds: MetadataCredentials): GameMetadata =
        withContext(Dispatchers.IO) {
            var merged = GameMetadata()
            val tried = mutableListOf<String>()
            // 1. ScreenScraper (primary — the only full-coverage source).
            if (creds.hasScreenScraper && !isComplete(merged)) {
                runCatching { ScreenScraper.fetch(title, system, creds) }.getOrNull()?.let {
                    merged = merge(merged, it)
                    tried += "ScreenScraper"
                }
            }
            // 2. TheGamesDB.
            if (creds.hasTheGamesDb && !isComplete(merged)) {
                runCatching { TheGamesDb.fetch(title, creds.theGamesDbKey) }.getOrNull()?.let {
                    merged = merge(merged, it)
                    tried += "TheGamesDB"
                }
            }
            // 3. MobyGames.
            if (creds.hasMobyGames && !isComplete(merged)) {
                runCatching { MobyGames.fetch(title, creds.mobyGamesKey) }.getOrNull()?.let {
                    merged = merge(merged, it)
                    tried += "MobyGames"
                }
            }
            // 4. IGDB.
            if (creds.hasIgdb && !isComplete(merged)) {
                runCatching { Igdb.fetch(title, creds) }.getOrNull()?.let {
                    merged = merge(merged, it)
                    tried += "IGDB"
                }
            }
            // 5. EmuMovies — video + manuals only; it never fills the
            // core facts, so it runs when the video or manual is
            // still missing rather than waiting on completeness.
            if (creds.hasEmuMovies && (merged.videoUrl == null || merged.manualUrl == null)) {
                runCatching { EmuMovies.fetch(title, system, creds) }.getOrNull()?.let {
                    merged = merge(merged, it)
                    tried += "EmuMovies"
                }
            }
            // 6. SteamGridDB is art only — nothing to fetch here.
            // Keyless fallback, always: HowLongToBeat + Wikipedia.
            runCatching { MetadataFetcher.fetchMetadata(title) }.getOrNull()?.let {
                merged = merge(merged, it)
                tried += "HowLongToBeat/Wikipedia"
            }
            merged.copy(sources = tried, fetchedEpochMs = System.currentTimeMillis(), scrapeVersion = METADATA_SCRAPE_VERSION)
        }

    // ---- B76: artwork image search for the Browse artwork screen ----
    //
    // Same shape as SteamGridDb.searchArtwork (GridSearchResult) so the browser
    // treats every source alike. Credentials come from the per-source settings.

    /** ScreenScraper media types per slot. */
    private fun ssTypesFor(slot: ArtworkSlot): List<String> = when (slot) {
        ArtworkSlot.BOX -> listOf("box-2D")
        ArtworkSlot.SPINE -> listOf("box-2D-side")
        ArtworkSlot.HERO -> listOf("fanart", "ss", "screenmarquee")
        ArtworkSlot.LOGO -> listOf("wheel-hd", "wheel", "logo")
        ArtworkSlot.ICON -> listOf("icon")
    }

    /** Region order shared by spine and box picking. */
    private fun regionRank(region: String?): Int {
        val i = ScreenScraper.regionOrder().indexOf(region?.lowercase())
        return if (i < 0) Int.MAX_VALUE else i
    }

    fun searchImages(
        source: String, creds: MetadataCredentials, query: String, slot: ArtworkSlot, system: GameSystem? = null
    ): SteamGridDb.GridSearchResult = runCatching {
        when (source) {
            "ss" -> searchScreenScraper(creds, query, slot, system)
            "tgdb" -> searchTheGamesDb(creds, query, slot)
            "igdb" -> searchIgdb(creds, query, slot)
            else -> SteamGridDb.GridSearchResult.NoMatch
        }
    }.getOrDefault(SteamGridDb.GridSearchResult.NetworkError)

    private fun searchScreenScraper(creds: MetadataCredentials, query: String, slot: ArtworkSlot, system: GameSystem?): SteamGridDb.GridSearchResult {
        val (devId, devPassword) = creds.resolvedScreenScraperCreds()
            ?: return SteamGridDb.GridSearchResult.AuthFailed
        val url = buildString {
            append("https://api.screenscraper.fr/api2/jeuInfos.php")
            append("?devid=${enc(devId)}&devpassword=${enc(devPassword)}")
            append("&softname=Rift&output=json")
            if (creds.screenScraperUser.isNotBlank()) append("&ssid=${enc(creds.screenScraperUser)}&sspassword=${enc(creds.screenScraperPassword)}")
            append("&romnom=${enc(query)}")
            system?.let { ScreenScraper.systemId(it) }?.let { append("&systemeid=$it") }
        }
        val body = get(url) ?: return SteamGridDb.GridSearchResult.NetworkError
        val response = runCatching { json.parseToJsonElement(body).jsonObject.obj("response") }.getOrNull()
            ?: return SteamGridDb.GridSearchResult.NoMatch
        if (response.obj("header")?.str("success") != "true") return SteamGridDb.GridSearchResult.NoMatch
        val game = asObjectList(response["jeu"]).firstOrNull() ?: return SteamGridDb.GridSearchResult.NoMatch
        val name = englishText(asObjectList(game["noms"])) ?: query
        val types = ssTypesFor(slot)
        val images = asObjectList(game["medias"])
            .filter { it.str("type") in types && !it.str("url").isNullOrBlank() }
            .sortedWith(compareBy({ types.indexOf(it.str("type")) }, { regionRank(it.str("region")) }))
            .map { SteamGridDb.GridImage(it.str("url")!!, it.str("url"), it.str("region")?.uppercase() ?: "") }
        return if (images.isEmpty()) SteamGridDb.GridSearchResult.NoImage else SteamGridDb.GridSearchResult.Found(name, images)
    }

    private fun searchTheGamesDb(creds: MetadataCredentials, query: String, slot: ArtworkSlot): SteamGridDb.GridSearchResult {
        if (!creds.hasTheGamesDb) return SteamGridDb.GridSearchResult.AuthFailed
        val base = "https://api.thegamesdb.net/v1"
        val key = creds.theGamesDbKey
        val body = get("$base/Games/ByGameName?apikey=${enc(key)}&name=${enc(query)}") ?: return SteamGridDb.GridSearchResult.NetworkError
        val games = runCatching { json.parseToJsonElement(body).jsonObject.obj("data")?.arr("games") }.getOrNull()
            ?: return SteamGridDb.GridSearchResult.NoMatch
        val normalized = normalize(query)
        val game = games.mapNotNull { it as? JsonObject }.firstOrNull { obj ->
            val n = normalize(obj.str("game_title") ?: return@firstOrNull false)
            n == normalized || n.contains(normalized) || normalized.contains(n)
        } ?: games.firstOrNull() as? JsonObject ?: return SteamGridDb.GridSearchResult.NoMatch
        val gameId = game.intNum("id") ?: return SteamGridDb.GridSearchResult.NoMatch
        val wanted = when (slot) {
            ArtworkSlot.BOX -> setOf("boxart")
            ArtworkSlot.HERO -> setOf("fanart", "banner")
            ArtworkSlot.LOGO -> setOf("clearlogo")
            else -> return SteamGridDb.GridSearchResult.NoImage // TheGamesDB has no icons or spines
        }
        val imgBody = get("$base/Games/Images?apikey=${enc(key)}&games_id=$gameId") ?: return SteamGridDb.GridSearchResult.NetworkError
        val data = runCatching { json.parseToJsonElement(imgBody).jsonObject.obj("data") }.getOrNull()
            ?: return SteamGridDb.GridSearchResult.NoImage
        val baseUrl = data.obj("base_url")
        val full = baseUrl?.str("original") ?: ""
        val thumb = baseUrl?.str("thumb") ?: full
        val rawImages = data["images"]
        val list: List<JsonObject> = when (rawImages) {
            is JsonArray -> rawImages.mapNotNull { it as? JsonObject }
            is JsonObject -> rawImages.values.flatMap { v -> (v as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty() }
            else -> emptyList()
        }
        val images = list.filter { img ->
            img.str("type") in wanted && (slot != ArtworkSlot.BOX || img.str("side")?.lowercase() != "back")
        }.mapNotNull { img ->
            val file = img.str("filename") ?: return@mapNotNull null
            SteamGridDb.GridImage(full + file, thumb + file, "")
        }
        val name = game.str("game_title") ?: query
        return if (images.isEmpty()) SteamGridDb.GridSearchResult.NoImage else SteamGridDb.GridSearchResult.Found(name, images)
    }

    private fun searchIgdb(creds: MetadataCredentials, query: String, slot: ArtworkSlot): SteamGridDb.GridSearchResult {
        if (!creds.hasIgdb) return SteamGridDb.GridSearchResult.AuthFailed
        if (slot != ArtworkSlot.BOX && slot != ArtworkSlot.HERO) return SteamGridDb.GridSearchResult.NoImage // covers and artwork only
        val token = Igdb.tokenFor(creds) ?: return SteamGridDb.GridSearchResult.AuthFailed
        val q = "fields name,cover.image_id,artworks.image_id,screenshots.image_id; " +
            "search \"${query.replace("\"", "")}\"; limit 5;"
        val body = post(
            "https://api.igdb.com/v4/games", q,
            mapOf("Client-ID" to creds.igdbClientId, "Authorization" to "Bearer $token")
        ) ?: return SteamGridDb.GridSearchResult.NetworkError
        val games = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return SteamGridDb.GridSearchResult.NoMatch
        val normalized = normalize(query)
        val game = games.mapNotNull { it as? JsonObject }.firstOrNull { obj ->
            val n = normalize(obj.str("name") ?: return@firstOrNull false)
            n == normalized || n.contains(normalized) || normalized.contains(n)
        } ?: games.firstOrNull() as? JsonObject ?: return SteamGridDb.GridSearchResult.NoMatch
        fun img(id: String, size: String) = "https://images.igdb.com/igdb/image/upload/$size/$id.jpg"
        val ids: List<String> = when (slot) {
            ArtworkSlot.BOX -> listOfNotNull(game.obj("cover")?.str("image_id"))
            else -> game.arr("artworks")?.mapNotNull { (it as? JsonObject)?.str("image_id") }.orEmpty() +
                game.arr("screenshots")?.mapNotNull { (it as? JsonObject)?.str("image_id") }.orEmpty()
        }
        val images = ids.map { id ->
            if (slot == ArtworkSlot.BOX) SteamGridDb.GridImage(img(id, "t_720p"), img(id, "t_cover_big"), "")
            else SteamGridDb.GridImage(img(id, "t_1080p"), img(id, "t_screenshot_med"), "")
        }
        val name = game.str("name") ?: query
        return if (images.isEmpty()) SteamGridDb.GridSearchResult.NoImage else SteamGridDb.GridSearchResult.Found(name, images)
    }

    // ---- shared HTTP ----

    private fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15_000): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            connection.setRequestProperty("User-Agent", "RiftLauncher/0.4.5 (https://overclockedhq.com)")
            connection.connectTimeout = 10_000
            connection.readTimeout = timeoutMs
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "GET ${logUrl(url)} -> ${connection.responseCode}")
                return null
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w(TAG, "GET ${logUrl(url)} failed: ${e.javaClass.simpleName}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun post(url: String, body: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15_000): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            connection.setRequestProperty("User-Agent", "RiftLauncher/0.4.5 (https://overclockedhq.com)")
            connection.connectTimeout = 10_000
            connection.readTimeout = timeoutMs
            connection.outputStream.bufferedWriter().use { it.write(body) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "POST ${logUrl(url)} -> ${connection.responseCode}")
                return null
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w(TAG, "POST ${logUrl(url)} failed: ${e.javaClass.simpleName}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /**
     * The URL without its query string, for logs only: query params
     * carry API keys and passwords (ScreenScraper devpassword, IGDB
     * client_secret, TheGamesDB/MobyGames keys). Never log a full URL.
     */
    private fun logUrl(url: String): String = url.substringBefore("?")

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /** First four digits of a date string, e.g. "1998-11-21" → 1998. */
    private fun yearOf(date: String?): Int? =
        date?.let { Regex("\\b(19[7-9]\\d|20[0-3]\\d)\\b").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    /** "16/20" (ScreenScraper) → 8.0 on the 0–10 scale. */
    private fun ratingOutOf20(text: String?): Double? {
        val m = text?.let { Regex("(\\d+(?:\\.\\d+)?)\\s*/\\s*20").find(it) } ?: return null
        return (m.groupValues[1].toDoubleOrNull() ?: return null) / 2.0
    }

    /** A JSON value that may be an array or a single object — read it as a list either way. */
    private fun asObjectList(element: kotlinx.serialization.json.JsonElement?): List<JsonObject> = when (element) {
        is JsonArray -> element.mapNotNull { it as? JsonObject }
        is JsonObject -> listOf(element)
        else -> emptyList()
    }

    /** Prefer the English text from a [{langue, text}] list, else the first entry. */
    private fun englishText(list: List<JsonObject>): String? {
        if (list.isEmpty()) return null
        return list.firstOrNull { it.str("langue")?.lowercase() in setOf("en", "us", "eu") }?.str("text")
            ?: list.firstOrNull()?.str("text")
    }

    // ---- 1. ScreenScraper ----
    //
    // API v2 (verified Dec 9, 2026 against the public docs +
    // open-source clients): GET
    // https://api.screenscraper.fr/api2/jeuInfos.php
    //   ?devid=…&devpassword=…&softname=Rift&output=json
    //   [&ssid=…&sspassword=…] — the optional user login lifts the
    //   daily quota. &romnom=<title> [&systemeid=<id>].
    // Response: {"response": {"header": {"success": "true"|"false",
    // "error": "..."}, "jeu": [{...}]}}. A "false" header with
    // "Erreur de login" means the dev credentials (or the user
    // login) were rejected — the source just contributes nothing.
    // The dev id/password come from
    // [MetadataCredentials.resolvedScreenScraperCreds] — the user's
    // own pair when set, else Rift's shared build credentials.
    object ScreenScraper {
        private const val BASE = "https://api.screenscraper.fr/api2/jeuInfos.php"
        private const val ACCOUNT_URL = "https://api.screenscraper.fr/api2/ssuserInfos.php"

        /** ScreenScraper system IDs (best-effort — the lookup still
         * works by ROM name when a system has no mapping here). */
        fun systemId(system: GameSystem): Int? = when (system) {
            GameSystem.GENESIS -> 1
            GameSystem.NES -> 3
            GameSystem.SNES -> 4
            GameSystem.GB -> 9
            GameSystem.GBC -> 10
            GameSystem.GBA -> 12
            GameSystem.GAMECUBE -> 13
            GameSystem.N64 -> 14
            GameSystem.WII -> 16
            GameSystem.DREAMCAST -> 23
            GameSystem.PS1 -> 57
            GameSystem.PS2 -> 58
            GameSystem.PS3 -> 59
            GameSystem.PSP -> 61
            GameSystem.PSVITA -> 62
            GameSystem.SWITCH -> 157
            else -> null
        }

        /** Region preference for box art media (world, US, Europe, UK, then the rest). */
        private val REGION_ORDER = listOf("wor", "us", "eu", "uk", "ss", "ame", "jp")
        fun regionOrder(): List<String> = REGION_ORDER

        /** Pick the spine url from (region, url) pairs of box-2D-side medias: preferred region first, else the first. Pure, for tests. */
        fun pickSpineUrl(candidates: List<Pair<String?, String?>>): String? {
            val withUrl = candidates.filter { !it.second.isNullOrBlank() }
            for (r in REGION_ORDER) withUrl.firstOrNull { it.first?.lowercase() == r }?.let { return it.second }
            return withUrl.firstOrNull()?.second
        }

        fun fetch(title: String, system: GameSystem, creds: MetadataCredentials): GameMetadata? {
            val (devId, devPassword) = creds.resolvedScreenScraperCreds() ?: return null
            val url = buildString {
                append(BASE)
                append("?devid=${enc(devId)}")
                append("&devpassword=${enc(devPassword)}")
                append("&softname=Rift&output=json")
                if (creds.screenScraperUser.isNotBlank()) {
                    append("&ssid=${enc(creds.screenScraperUser)}")
                    append("&sspassword=${enc(creds.screenScraperPassword)}")
                }
                append("&romnom=${enc(title)}")
                systemId(system)?.let { append("&systemeid=$it") }
            }
            val body = get(url) ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val response = root.obj("response") ?: return null
            if (response.obj("header")?.str("success") != "true") {
                Log.w(TAG, "ScreenScraper: ${response.obj("header")?.str("error")}")
                return null
            }
            val jeux = asObjectList(response["jeu"])
            val game = jeux.firstOrNull() ?: return null
            val synopsis = englishText(asObjectList(game["synopsis"]))
            val dates = asObjectList(game["dates"])
            val date = dates.firstOrNull { it.str("region")?.lowercase() in setOf("us", "eu", "wor") }?.str("date")
                ?: dates.firstOrNull()?.str("date")
            val genres = asObjectList(game["genres"]).mapNotNull { genre ->
                englishText(asObjectList(genre["noms"]))
            }.distinct()
            val medias = asObjectList(game["medias"])
            val screenshots = medias.filter { it.str("type") == "ss" }.mapNotNull { it.str("url") }.take(4)
            val fanArt = medias.firstOrNull { it.str("type") == "fanart" }?.str("url")
            val video = medias.firstOrNull { it.str("type") == "video" }?.str("url")
            val manual = medias.firstOrNull { it.str("type") == "manuel" }?.str("url")
            val spine = pickSpineUrl(medias.filter { it.str("type") == "box-2D-side" }.map { it.str("region") to it.str("url") })
            return GameMetadata(
                description = synopsis,
                releaseDate = date,
                releaseYear = yearOf(date),
                developer = game.obj("developpeur")?.str("text"),
                publisher = game.obj("editeur")?.str("text"),
                genres = genres,
                genre = genres.firstOrNull(),
                players = game.obj("joueurs")?.str("text"),
                rating = ratingOutOf20(game.obj("note")?.str("text")),
                ratingSource = if (game.obj("note")?.str("text") != null) "ScreenScraper" else null,
                screenshots = screenshots,
                fanArtUrl = fanArt,
                videoUrl = video,
                manualUrl = manual,
                spineUrl = spine
            )
        }

        /** Cheap live check for the Settings dialog: the account endpoint answers 200 + a user id when the credentials work. */
        enum class Check { VALID, INVALID, NETWORK_ERROR }

        fun test(creds: MetadataCredentials): Check {
            // Tests the resolved pair: the dialog's fields when filled, else the shared build credentials.
            val (devId, devPassword) = creds.resolvedScreenScraperCreds() ?: return Check.INVALID
            val url = "$ACCOUNT_URL?devid=${enc(devId)}" +
                "&devpassword=${enc(devPassword)}&softname=Rift&output=json" +
                (if (creds.screenScraperUser.isNotBlank())
                    "&ssid=${enc(creds.screenScraperUser)}&sspassword=${enc(creds.screenScraperPassword)}" else "")
            val body = get(url) ?: return Check.NETWORK_ERROR
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                ?: return Check.NETWORK_ERROR
            val header = root.obj("response")?.obj("header") ?: return Check.NETWORK_ERROR
            return if (header.str("success") == "true") Check.VALID else Check.INVALID
        }
    }

    // ---- 2. TheGamesDB ----
    //
    // API v1 (free key): GET
    // https://api.thegamesdb.net/v1/Games/ByGameName?apikey=…&name=…
    // → {"data": {"games": [{id, game_title, overview,
    // release_date, developers: [], publishers: [], genres: [],
    // players, rating}]}}. Images:
    // GET /v1/Games/Images?apikey=…&games_id=…
    // → {"data": {"base_url": {"original": …}, "images":
    // [{type: boxart|fanart|screenshot, filename}]}}.
    // No videos on TheGamesDB — the video field stays blank here.
    object TheGamesDb {
        private const val BASE = "https://api.thegamesdb.net/v1"

        fun fetch(title: String, apiKey: String): GameMetadata? {
            val body = get("$BASE/Games/ByGameName?apikey=${enc(apiKey)}&name=${enc(title)}") ?: return null
            val games = runCatching {
                json.parseToJsonElement(body).jsonObject.obj("data")?.arr("games")
            }.getOrNull() ?: return null
            val normalized = normalize(title)
            val game = games.mapNotNull { it as? JsonObject }.firstOrNull { obj ->
                val name = obj.str("game_title") ?: return@firstOrNull false
                val n = normalize(name)
                n == normalized || n.contains(normalized) || normalized.contains(n)
            } ?: games.firstOrNull() as? JsonObject ?: return null
            val gameId = game.intNum("id")
            var fanArt: String? = null
            val screenshots = mutableListOf<String>()
            if (gameId != null) {
                runCatching {
                    val imgBody = get("$BASE/Games/Images?apikey=${enc(apiKey)}&games_id=$gameId") ?: return@runCatching
                    val data = json.parseToJsonElement(imgBody).jsonObject.obj("data") ?: return@runCatching
                    val base = data.obj("base_url")?.str("original") ?: ""
                    data.arr("images")?.forEach { el ->
                        val img = el as? JsonObject ?: return@forEach
                        val file = img.str("filename") ?: return@forEach
                        when (img.str("type")) {
                            "fanart" -> if (fanArt == null) fanArt = base + file
                            "screenshot" -> if (screenshots.size < 4) screenshots += base + file
                        }
                    }
                }
            }
            val genres = game.arr("genres")?.mapNotNull { it.jsonPrimitive.content } ?: emptyList()
            val date = game.str("release_date")
            return GameMetadata(
                description = game.str("overview"),
                releaseDate = date,
                releaseYear = yearOf(date),
                developer = game.arr("developers")?.firstOrNull()?.jsonPrimitive?.content,
                publisher = game.arr("publishers")?.firstOrNull()?.jsonPrimitive?.content,
                genres = genres,
                genre = genres.firstOrNull(),
                players = game.intNum("players")?.let { if (it > 1) "1–$it players" else "Single-player" },
                rating = game.num("rating")?.takeIf { it > 0 },
                ratingSource = if (game.num("rating")?.let { it > 0 } == true) "TheGamesDB" else null,
                screenshots = screenshots,
                fanArtUrl = fanArt
            )
        }

        /** Live key check: the genres endpoint needs a key and costs one cheap call. */
        fun test(apiKey: String): Boolean {
            val body = get("$BASE/Genres?apikey=${enc(apiKey)}") ?: return false
            return runCatching {
                json.parseToJsonElement(body).jsonObject.obj("data") != null
            }.getOrDefault(false)
        }
    }

    // ---- 3. MobyGames ----
    //
    // API v2 (free key): GET
    // https://api.mobygames.com/v1/games?api_key=…&title=…
    // → {"games": [{game_id, title, description,
    // genres: [{genre_name}], platforms: [{first_release_date}]}]}.
    // Screenshots: GET /v1/games/{id}/screenshots?api_key=…
    // → {"screenshots": [{image, thumbnail_image}]}.
    // No videos on MobyGames either.
    object MobyGames {
        private const val BASE = "https://api.mobygames.com/v1"

        fun fetch(title: String, apiKey: String): GameMetadata? {
            val body = get("$BASE/games?api_key=${enc(apiKey)}&title=${enc(title)}") ?: return null
            val games = runCatching {
                json.parseToJsonElement(body).jsonObject.arr("games")
            }.getOrNull() ?: return null
            val normalized = normalize(title)
            val game = games.mapNotNull { it as? JsonObject }.firstOrNull { obj ->
                val name = obj.str("title") ?: return@firstOrNull false
                val n = normalize(name)
                n == normalized || n.contains(normalized) || normalized.contains(n)
            } ?: games.firstOrNull() as? JsonObject ?: return null
            val genres = game.arr("genres")?.mapNotNull { it.jsonObject.str("genre_name") } ?: emptyList()
            val dates = game.arr("platforms")?.mapNotNull { it.jsonObject.str("first_release_date") } ?: emptyList()
            val date = dates.minOrNull()
            var screenshots = emptyList<String>()
            game.intNum("game_id")?.let { id ->
                runCatching {
                    val shotBody = get("$BASE/games/$id/screenshots?api_key=${enc(apiKey)}") ?: return@runCatching
                    screenshots = json.parseToJsonElement(shotBody).jsonObject.arr("screenshots")
                        ?.mapNotNull { it.jsonObject.str("image") }?.take(4) ?: emptyList()
                }
            }
            val cleanDescription = game.str("description")
                ?.replace(Regex("<[^>]+>"), " ")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            return GameMetadata(
                description = cleanDescription,
                releaseDate = date,
                releaseYear = yearOf(date),
                genres = genres,
                genre = genres.firstOrNull(),
                screenshots = screenshots
            )
        }

        /** Live key check: one game search, limit 1. */
        fun test(apiKey: String): Boolean {
            val body = get("$BASE/games?api_key=${enc(apiKey)}&title=test&limit=1") ?: return false
            return runCatching {
                json.parseToJsonElement(body).jsonObject.arr("games") != null
            }.getOrDefault(false)
        }
    }

    // ---- 4. IGDB ----
    //
    // API v4 (Twitch developer app — user-supplied client id +
    // secret, free): token first —
    // POST https://id.twitch.tv/oauth2/token
    //   ?client_id=…&client_secret=…&grant_type=client_credentials
    // → {"access_token": …, "expires_in": …} — then
    // POST https://api.igdb.com/v4/games with headers
    // Client-ID + Authorization: Bearer <token> and a query body
    // (fields …; search "title"; limit 5;).
    // Videos are YouTube ids — stored as a watch link, NOT a
    // playable snap; the detail screen shows a "Watch trailer"
    // button for those instead of the inline player.
    object Igdb {
        private var cachedToken: String? = null
        private var tokenExpiresMs: Long = 0

        fun tokenFor(creds: MetadataCredentials): String? = token(creds)

        private fun token(creds: MetadataCredentials): String? {
            if (cachedToken != null && System.currentTimeMillis() < tokenExpiresMs) return cachedToken
            val body = post(
                "https://id.twitch.tv/oauth2/token?client_id=${enc(creds.igdbClientId)}" +
                    "&client_secret=${enc(creds.igdbClientSecret)}&grant_type=client_credentials",
                ""
            ) ?: return null
            val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val token = obj.str("access_token") ?: return null
            val expiresIn = obj.jsonObject["expires_in"]?.jsonPrimitive?.long ?: 3600L
            cachedToken = token
            tokenExpiresMs = System.currentTimeMillis() + (expiresIn - 60) * 1000
            return token
        }

        fun fetch(title: String, creds: MetadataCredentials): GameMetadata? {
            val token = token(creds) ?: return null
            val query = "fields name,summary,first_release_date,genres.name,total_rating," +
                "screenshots.url,videos.video_id,multiplayer_modes.offlinecoopmax," +
                "multiplayer_modes.offlinemax,multiplayer_modes.onlinemax," +
                "involved_companies.company.name,involved_companies.developer," +
                "involved_companies.publisher; search \"${title.replace("\"", "")}\"; limit 5;"
            val body = post(
                "https://api.igdb.com/v4/games",
                query,
                mapOf("Client-ID" to creds.igdbClientId, "Authorization" to "Bearer $token")
            ) ?: return null
            val games = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return null
            val normalized = normalize(title)
            val game = games.mapNotNull { it as? JsonObject }.firstOrNull { obj ->
                val name = obj.str("name") ?: return@firstOrNull false
                val n = normalize(name)
                n == normalized || n.contains(normalized) || normalized.contains(n)
            } ?: games.firstOrNull() as? JsonObject ?: return null
            val epoch = game.jsonObject["first_release_date"]?.jsonPrimitive?.long
            val date = epoch?.let {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(java.util.Date(it * 1000))
            }
            val genres = game.arr("genres")?.mapNotNull { it.jsonObject.str("name") } ?: emptyList()
            var developer: String? = null
            var publisher: String? = null
            game.arr("involved_companies")?.forEach { el ->
                val company = el.jsonObject
                val name = company.obj("company")?.str("name") ?: return@forEach
                if (company.jsonObject["developer"]?.jsonPrimitive?.content == "true" && developer == null) developer = name
                if (company.jsonObject["publisher"]?.jsonPrimitive?.content == "true" && publisher == null) publisher = name
            }
            val maxPlayers = game.arr("multiplayer_modes")?.mapNotNull { mode ->
                val m = mode.jsonObject
                listOfNotNull(m.intNum("offlinemax"), m.intNum("onlinemax"), m.intNum("offlinecoopmax"))
                    .maxOrNull()
            }?.maxOrNull()
            val screenshots = game.arr("screenshots")?.mapNotNull { shot ->
                shot.jsonObject.str("url")?.let { if (it.startsWith("//")) "https:$it" else it }
            }?.take(4) ?: emptyList()
            val videoId = game.arr("videos")?.firstOrNull()?.jsonObject?.str("video_id")
            val rating = game.num("total_rating")?.let { it / 10.0 }?.takeIf { it > 0 }
            return GameMetadata(
                description = game.str("summary"),
                releaseDate = date,
                releaseYear = yearOf(date),
                developer = developer,
                publisher = publisher,
                genres = genres,
                genre = genres.firstOrNull(),
                players = maxPlayers?.let { if (it > 1) "1–$it players" else "Single-player" },
                rating = rating,
                ratingSource = if (rating != null) "IGDB" else null,
                screenshots = screenshots,
                videoUrl = videoId?.let { "https://www.youtube.com/watch?v=$it" }
            )
        }

        /** Live check: a token proves the client id + secret work. */
        fun test(creds: MetadataCredentials): Boolean {
            cachedToken = null
            return token(creds) != null
        }
    }

    // ---- 5. EmuMovies ----
    //
    // Member API (key from the EmuMovies account page; full video
    // access is a paid subscription). NOTE — the endpoint below is
    // BEST-EFFORT and UNVERIFIED: EmuMovies' API docs are
    // login-gated, so the exact search path could not be confirmed
    // from a public source before this build. The client parses
    // leniently and any failure just contributes nothing — the
    // aggregator never depends on it (ScreenScraper is the video
    // source that is verified). Verify the path against the member
    // API docs before relying on EmuMovies video in production.
    object EmuMovies {
        private const val BASE = "https://www.emumovies.com/api/"

        fun fetch(title: String, system: GameSystem, creds: MetadataCredentials): GameMetadata? {
            val url = "${BASE}search?apikey=${enc(creds.emuMoviesKey)}" +
                "&system=${enc(system.label)}&game=${enc(title)}"
            val body = get(url) ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val game = root.obj("game") ?: root.obj("data") ?: root
            val video = game.str("video_url") ?: game.str("video")
                ?: game.arr("videos")?.firstOrNull()?.jsonObject?.str("url")
            val manual = game.str("manual_url") ?: game.str("manual")
            val screenshots = game.arr("screenshots")?.mapNotNull { it.jsonObject.str("url") }?.take(4)
                ?: game.arr("screenshots")?.mapNotNull { it.jsonPrimitive.content }?.take(4)
                ?: emptyList()
            if (video == null && manual == null && screenshots.isEmpty()) return null
            return GameMetadata(
                videoUrl = video,
                manualUrl = manual,
                screenshots = screenshots
            )
        }
    }
}
