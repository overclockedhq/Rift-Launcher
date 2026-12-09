package com.overclocked.launcher.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Optional, user-supplied logins/keys for the metadata sources (B72).
 * Nothing is hardcoded. Stored as one JSON blob in DataStore
 * (metadata_credentials_json). Unconfigured sources are skipped.
 */
@Serializable
data class MetadataCredentials(
    val screenScraperDevId: String = "",
    val screenScraperDevPassword: String = "",
    val screenScraperUser: String = "",
    val screenScraperPassword: String = "",
    val theGamesDbKey: String = "",
    val mobyGamesKey: String = "",
    val igdbClientId: String = "",
    val igdbClientSecret: String = "",
    val emuMoviesUser: String = "",
    val emuMoviesKey: String = "",
) {
    val hasScreenScraper: Boolean get() = screenScraperDevId.isNotBlank() && screenScraperDevPassword.isNotBlank()
    val hasTheGamesDb: Boolean get() = theGamesDbKey.isNotBlank()
    val hasMobyGames: Boolean get() = mobyGamesKey.isNotBlank()
    val hasIgdb: Boolean get() = igdbClientId.isNotBlank() && igdbClientSecret.isNotBlank()
    val hasEmuMovies: Boolean get() = emuMoviesKey.isNotBlank()

    /** How many of the five sources are set up. */
    val configuredCount: Int
        get() = listOf(hasScreenScraper, hasTheGamesDb, hasMobyGames, hasIgdb, hasEmuMovies).count { it }
}

// ---- Small JSON helpers ----
internal fun JsonObject?.obj(key: String): JsonObject? = (this?.get(key) as? JsonObject)
internal fun JsonObject?.arr(key: String): JsonArray? = (this?.get(key) as? JsonArray)
internal fun JsonObject?.str(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
internal fun JsonObject?.num(key: String): Double? = (this?.get(key) as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
internal fun JsonObject?.intNum(key: String): Int? = (this?.get(key) as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }
private fun JsonElement.objOrNull(): JsonObject? = this as? JsonObject

/**
 * Tries the configured sources in priority order and fills blanks from
 * each next one, stopping once description + year + developer +
 * publisher + genres are filled. The keyless HowLongToBeat/Wikipedia
 * fetcher always runs last.
 */
object MetadataAggregator {
    private const val TAG = "MetadataAggregator"
    private const val USER_AGENT = "RiftLauncher/0.4.5 (https://overclockedhq.com)"
    internal val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun isComplete(md: GameMetadata): Boolean =
        md.description != null && md.releaseYear != null && md.developer != null &&
            md.publisher != null && md.genres.isNotEmpty()

    /** Fields already in [base] win; [incoming] only fills blanks. */
    fun merge(base: GameMetadata, incoming: GameMetadata): GameMetadata = base.copy(
        description = base.description ?: incoming.description,
        hltbMainHours = base.hltbMainHours ?: incoming.hltbMainHours,
        hltbExtraHours = base.hltbExtraHours ?: incoming.hltbExtraHours,
        hltbCompletionistHours = base.hltbCompletionistHours ?: incoming.hltbCompletionistHours,
        hltbReviewScore = base.hltbReviewScore ?: incoming.hltbReviewScore,
        genre = base.genre ?: incoming.genre,
        releaseYear = base.releaseYear ?: incoming.releaseYear,
        developer = base.developer ?: incoming.developer,
        publisher = base.publisher ?: incoming.publisher,
        players = base.players ?: incoming.players,
        releaseDate = base.releaseDate ?: incoming.releaseDate,
        genres = base.genres.ifEmpty { incoming.genres },
        rating = base.rating ?: incoming.rating,
        ratingSource = base.ratingSource ?: incoming.ratingSource,
        screenshots = base.screenshots.ifEmpty { incoming.screenshots },
        fanArtUrl = base.fanArtUrl ?: incoming.fanArtUrl,
        videoUrl = base.videoUrl ?: incoming.videoUrl,
        manualUrl = base.manualUrl ?: incoming.manualUrl,
    )

    suspend fun fetch(title: String, system: GameSystem?, creds: MetadataCredentials): GameMetadata =
        withContext(Dispatchers.IO) {
            var merged = GameMetadata()
            val tried = mutableListOf<String>()
            fun take(name: String, block: () -> GameMetadata?) {
                if (isComplete(merged)) return
                val md = runCatching(block).onFailure { Log.w(TAG, "$name failed: ${it.message}") }.getOrNull()
                if (md != null) {
                    merged = merge(merged, md)
                    tried += name
                }
            }
            if (creds.hasScreenScraper) take("ScreenScraper") { ScreenScraper.fetch(title, system, creds) }
            if (creds.hasTheGamesDb) take("TheGamesDB") { TheGamesDb.fetch(title, creds.theGamesDbKey) }
            if (creds.hasMobyGames) take("MobyGames") { MobyGames.fetch(title, creds.mobyGamesKey) }
            if (creds.hasIgdb) take("IGDB") { Igdb.fetch(title, creds) }
            // EmuMovies only adds video + manual, so it runs whenever those are missing.
            if (creds.hasEmuMovies && system != null && (merged.videoUrl == null || merged.manualUrl == null)) {
                runCatching { EmuMovies.fetch(title, system, creds) }.getOrNull()?.let {
                    merged = merge(merged, it); tried += "EmuMovies"
                }
            }
            val keyless = runCatching { MetadataFetcher.fetchMetadata(title) }.getOrNull()
            if (keyless != null && keyless.hasAnything) {
                merged = merge(merged, keyless)
                tried += "HowLongToBeat/Wikipedia"
            }
            merged.copy(sources = tried, userEdited = false, fetchedEpochMs = System.currentTimeMillis())
        }

    /** Re-scrape around a hand-edited record: the edits stay, blanks get filled. */
    fun mergeRespectingEdits(existing: GameMetadata?, fresh: GameMetadata): GameMetadata =
        if (existing != null && existing.userEdited) {
            merge(existing, fresh).copy(
                sources = (existing.sources + fresh.sources).distinct(),
                userEdited = true,
                fetchedEpochMs = fresh.fetchedEpochMs
            )
        } else fresh

    // ---- HTTP ----

    internal fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15_000): String? =
        request("GET", url, null, headers, timeoutMs)

    internal fun post(url: String, body: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15_000): String? =
        request("POST", url, body, headers, timeoutMs)

    private fun request(method: String, url: String, body: String?, headers: Map<String, String>, timeoutMs: Int): String? {
        var c: HttpURLConnection? = null
        return try {
            c = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) {
                    doOutput = true
                    outputStream.use { it.write(body.toByteArray()) }
                }
            }
            if (c.responseCode !in 200..299) {
                // Never log the URL: it can carry keys.
                Log.w(TAG, "$method failed: HTTP ${c.responseCode} (${URL(url).host})")
                null
            } else c.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w(TAG, "$method failed: ${e.javaClass.simpleName} (${runCatching { URL(url).host }.getOrNull()})")
            null
        } finally {
            c?.disconnect()
        }
    }

    internal fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    internal fun normalize(text: String): String = text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()
    internal fun yearOf(date: String?): Int? =
        date?.let { Regex("\\b(19[7-9]\\d|20[0-3]\\d)\\b").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    /** "15/20" → 7.5 out of 10. */
    internal fun ratingOutOf20(text: String?): Double? =
        text?.let { Regex("(\\d+(?:\\.\\d+)?)\\s*/\\s*20").find(it)?.groupValues?.get(1)?.toDoubleOrNull()?.div(2.0) }
            ?: text?.toDoubleOrNull()?.takeIf { it in 0.0..20.0 }?.div(2.0)

    internal fun asObjectList(element: JsonElement?): List<JsonObject> = when (element) {
        is JsonArray -> element.mapNotNull { it.objOrNull() }
        is JsonObject -> listOf(element)
        else -> emptyList()
    }

    /** ScreenScraper localized arrays: prefer English, then any. */
    internal fun englishText(list: List<JsonObject>): String? {
        val en = list.firstOrNull { it.str("langue")?.lowercase(Locale.ROOT) == "en" }
            ?: list.firstOrNull { it.str("region")?.lowercase(Locale.ROOT) in setOf("us", "wor", "eu", "ss") }
            ?: list.firstOrNull()
        return en?.str("text")
    }

    private fun playersLabel(max: Int?): String? = when {
        max == null || max <= 0 -> null
        max == 1 -> "Single-player"
        else -> "1–$max players"
    }

    // ---- ScreenScraper (primary) ----
    object ScreenScraper {
        enum class Check { VALID, INVALID, NETWORK_ERROR }

        private fun systemId(system: GameSystem?): Int? = when (system) {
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

        private fun authQuery(c: MetadataCredentials): String = buildString {
            append("?devid=").append(enc(c.screenScraperDevId))
            append("&devpassword=").append(enc(c.screenScraperDevPassword))
            append("&softname=Rift&output=json")
            if (c.screenScraperUser.isNotBlank()) {
                append("&ssid=").append(enc(c.screenScraperUser))
                append("&sspassword=").append(enc(c.screenScraperPassword))
            }
        }

        fun fetch(title: String, system: GameSystem?, creds: MetadataCredentials): GameMetadata? {
            val url = "https://api.screenscraper.fr/api2/jeuInfos.php" + authQuery(creds) +
                "&romnom=" + enc(title) + (systemId(system)?.let { "&systemeid=$it" } ?: "")
            val body = get(url) ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val header = root.obj("header")
            if (header != null && header.str("success") != null && header.str("success") != "true") {
                Log.w(TAG, "ScreenScraper: " + (header.str("error") ?: "error"))
                return null
            }
            val game = root.obj("response").obj("jeu") ?: return null
            val synopsis = englishText(asObjectList(game["synopsis"]))
            val dates = asObjectList(game["dates"])
            val date = (listOf("us", "wor", "eu").firstNotNullOfOrNull { r ->
                dates.firstOrNull { it.str("region")?.lowercase(Locale.ROOT) == r }
            } ?: dates.firstOrNull())?.str("text")
            val genres = asObjectList(game["genres"]).mapNotNull { englishText(asObjectList(it["noms"])) }.distinct()
            val medias = asObjectList(game["medias"])
            fun media(type: String) = medias.firstOrNull { it.str("type") == type }?.str("url")
            val screenshots = medias.filter { it.str("type") == "ss" }.mapNotNull { it.str("url") }.take(4)
            return GameMetadata(
                description = synopsis,
                releaseDate = date,
                releaseYear = yearOf(date),
                genres = genres,
                developer = game.obj("developpeur").str("text"),
                publisher = game.obj("editeur").str("text"),
                players = game.obj("joueurs").str("text"),
                rating = ratingOutOf20(game.obj("note").str("text")),
                ratingSource = game.obj("note").str("text")?.let { "ScreenScraper" },
                screenshots = screenshots,
                fanArtUrl = media("fanart"),
                videoUrl = media("video-normalized") ?: media("video"),
                manualUrl = media("manuel"),
            )
        }

        fun test(creds: MetadataCredentials): Check {
            val body = get("https://api.screenscraper.fr/api2/ssuserInfos.php" + authQuery(creds)) ?: return Check.NETWORK_ERROR
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return Check.NETWORK_ERROR
            val success = root.obj("header").str("success")
            return if (success == "true" || root.obj("response") != null) Check.VALID else Check.INVALID
        }
    }

    // ---- TheGamesDB ----
    object TheGamesDb {
        private const val BASE = "https://api.thegamesdb.net/v1"

        fun fetch(title: String, apiKey: String): GameMetadata? {
            val body = get("$BASE/Games/ByGameName?apikey=${enc(apiKey)}&name=${enc(title)}" +
                "&fields=players,publishers,genres,overview,rating&include=") ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val games = asObjectList(root.obj("data")?.get("games"))
            val want = normalize(title)
            val game = games.firstOrNull { normalize(it.str("game_title").orEmpty()) == want } ?: games.firstOrNull() ?: return null
            val id = game.intNum("id")
            var screenshots = emptyList<String>()
            var fanart: String? = null
            if (id != null) {
                get("$BASE/Games/Images?apikey=${enc(apiKey)}&games_id=$id")?.let { imgBody ->
                    runCatching {
                        val img = json.parseToJsonElement(imgBody).jsonObject
                        val baseUrl = img.obj("data").obj("base_url").str("original").orEmpty()
                        val list = asObjectList(img.obj("data").obj("images")?.get(id.toString()))
                        screenshots = list.filter { it.str("type") == "screenshot" }
                            .mapNotNull { it.str("filename")?.let { f -> baseUrl + f } }.take(4)
                        fanart = list.firstOrNull { it.str("type") == "fanart" }?.str("filename")?.let { baseUrl + it }
                    }
                }
            }
            val date = game.str("release_date")
            val players = game.intNum("players")
            return GameMetadata(
                description = game.str("overview"),
                releaseDate = date,
                releaseYear = yearOf(date),
                players = playersLabel(players),
                screenshots = screenshots,
                fanArtUrl = fanart,
            )
        }

        fun test(apiKey: String): Boolean = get("$BASE/Genres?apikey=${enc(apiKey)}")
            ?.let { runCatching { json.parseToJsonElement(it).jsonObject.containsKey("data") }.getOrDefault(false) } ?: false
    }

    // ---- MobyGames ----
    object MobyGames {
        private const val BASE = "https://api.mobygames.com/v1"

        fun fetch(title: String, apiKey: String): GameMetadata? {
            val body = get("$BASE/games?api_key=${enc(apiKey)}&title=${enc(title)}") ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val games = asObjectList(root["games"])
            val want = normalize(title)
            val game = games.firstOrNull { normalize(it.str("title").orEmpty()) == want } ?: games.firstOrNull() ?: return null
            val genres = asObjectList(game["genres"]).mapNotNull { it.str("genre_name") }.distinct()
            val firstDate = asObjectList(game["platforms"]).mapNotNull { it.str("first_release_date") }.minOrNull()
            val gameId = game.intNum("game_id")
            val platformId = asObjectList(game["platforms"]).firstOrNull()?.intNum("platform_id")
            val screenshots = if (gameId != null && platformId != null) {
                get("$BASE/games/$gameId/platforms/$platformId/screenshots?api_key=${enc(apiKey)}")?.let { s ->
                    runCatching {
                        asObjectList(json.parseToJsonElement(s).jsonObject["screenshots"]).mapNotNull { it.str("image") }.take(4)
                    }.getOrNull()
                }.orEmpty()
            } else emptyList()
            val description = game.str("description")
                ?.replace(Regex("<[^>]+>"), " ")?.replace(Regex("\\s+"), " ")?.trim()
            return GameMetadata(
                description = description,
                genres = genres,
                releaseDate = firstDate,
                releaseYear = yearOf(firstDate),
                rating = game.num("moby_score"),
                ratingSource = game.num("moby_score")?.let { "MobyGames" },
                screenshots = screenshots,
            )
        }

        fun test(apiKey: String): Boolean = get("$BASE/games?api_key=${enc(apiKey)}&title=test&limit=1")
            ?.let { runCatching { json.parseToJsonElement(it).jsonObject.containsKey("games") }.getOrDefault(false) } ?: false
    }

    // ---- IGDB (Twitch client credentials; token kept in memory only) ----
    object Igdb {
        @Volatile private var cachedToken: String? = null
        @Volatile private var tokenExpiresMs: Long = 0
        @Volatile private var tokenFor: String? = null

        private fun token(creds: MetadataCredentials): String? {
            val now = System.currentTimeMillis()
            if (cachedToken != null && tokenFor == creds.igdbClientId && now < tokenExpiresMs) return cachedToken
            val body = post(
                "https://id.twitch.tv/oauth2/token?client_id=${enc(creds.igdbClientId)}" +
                    "&client_secret=${enc(creds.igdbClientSecret)}&grant_type=client_credentials",
                ""
            ) ?: return null
            val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val token = obj.str("access_token") ?: return null
            val expires = obj.num("expires_in")?.toLong() ?: 3600L
            cachedToken = token
            tokenFor = creds.igdbClientId
            tokenExpiresMs = now + (expires - 60).coerceAtLeast(60) * 1000
            return token
        }

        fun fetch(title: String, creds: MetadataCredentials): GameMetadata? {
            val token = token(creds) ?: return null
            val query = "fields name,summary,first_release_date,genres.name,total_rating,screenshots.url,videos.video_id," +
                "multiplayer_modes.offlinecoopmax,multiplayer_modes.offlinemax,multiplayer_modes.onlinemax," +
                "involved_companies.company.name,involved_companies.developer,involved_companies.publisher; " +
                "search \"" + title.replace("\"", " ") + "\"; limit 5;"
            val body = post(
                "https://api.igdb.com/v4/games", query,
                mapOf("Client-ID" to creds.igdbClientId, "Authorization" to "Bearer $token", "Content-Type" to "text/plain")
            ) ?: return null
            val games = runCatching { asObjectList(json.parseToJsonElement(body)) }.getOrNull().orEmpty()
            val want = normalize(title)
            val game = games.firstOrNull { normalize(it.str("name").orEmpty()) == want } ?: games.firstOrNull() ?: return null
            val date = game.num("first_release_date")?.toLong()?.let { secs ->
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(secs * 1000))
            }
            val companies = asObjectList(game["involved_companies"])
            fun company(role: String) = companies.firstOrNull { it.str(role) == "true" }?.obj("company").str("name")
            val maxPlayers = asObjectList(game["multiplayer_modes"]).flatMap {
                listOfNotNull(it.intNum("offlinemax"), it.intNum("onlinemax"), it.intNum("offlinecoopmax"))
            }.maxOrNull()
            val screenshots = asObjectList(game["screenshots"]).mapNotNull { it.str("url") }
                .map { u -> (if (u.startsWith("//")) "https:$u" else u).replace("t_thumb", "t_screenshot_big") }.take(4)
            val videoId = asObjectList(game["videos"]).firstOrNull()?.str("video_id")
            val rating = game.num("total_rating")?.div(10.0)
            return GameMetadata(
                description = game.str("summary"),
                releaseDate = date,
                releaseYear = yearOf(date),
                genres = asObjectList(game["genres"]).mapNotNull { it.str("name") },
                developer = company("developer"),
                publisher = company("publisher"),
                players = playersLabel(maxPlayers ?: if (game.containsKey("multiplayer_modes")) null else 1),
                rating = rating,
                ratingSource = rating?.let { "IGDB" },
                screenshots = screenshots,
                videoUrl = videoId?.let { "https://www.youtube.com/watch?v=$it" },
            )
        }

        fun test(creds: MetadataCredentials): Boolean {
            cachedToken = null
            return token(creds) != null
        }
    }

    // ---- EmuMovies (video + manuals; endpoint unverified, lenient parsing) ----
    object EmuMovies {
        fun fetch(title: String, system: GameSystem, creds: MetadataCredentials): GameMetadata? {
            val url = "https://www.emumovies.com/api/search?apikey=${enc(creds.emuMoviesKey)}" +
                "&system=${enc(system.label)}&game=${enc(title)}"
            val body = get(url) ?: return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val game = root.obj("game") ?: root.obj("data") ?: root
            val video = game.str("video_url") ?: game.str("video")
                ?: asObjectList(game["videos"]).firstOrNull()?.str("url")
            val manual = game.str("manual_url") ?: game.str("manual")
            val screenshots = (game["screenshots"] as? JsonArray)?.mapNotNull { el ->
                (el as? JsonObject)?.str("url") ?: (el as? JsonPrimitive)?.contentOrNull
            }?.take(4).orEmpty()
            if (video == null && manual == null && screenshots.isEmpty()) return null
            return GameMetadata(videoUrl = video, manualUrl = manual, screenshots = screenshots)
        }
    }
}
