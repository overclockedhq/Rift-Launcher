package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * SteamGridDB artwork lookup (v0.1.5, reworked v0.1.6).
 *
 * - The API key comes from Settings (stored in DataStore) and is only
 *   ever sent as an `Authorization: Bearer` header — it is never
 *   logged, never hardcoded, and never written to a file.
 * - Search by game/console name, fetch the first grid image, and cache
 *   the download in the `artwork` subfolder of the picked launcher
 *   data folder when one is set (v0.1.8, item 8; v0.2.0, bug 2), else
 *   under filesDir/artwork/ — so the library, the Now Playing hero,
 *   and pinned game tiles can show it offline.
 * - Plain HttpURLConnection — no new dependencies (kotlinx-serialization
 *   was already on the classpath for the JSON responses).
 * - If no key is set, callers must prompt for the key instead of
 *   calling this: every function returns null / an auth outcome
 *   immediately on a blank key.
 *
 * v0.1.6 — failures are diagnosable, not silent. Every request
 * distinguishes auth rejection (401/403 — the key is wrong) from a
 * network failure from "no match / no art", so a "Scrape all" run can
 * say plainly "API key was rejected — check the key in Settings"
 * instead of reporting a bare 0 found. [testApiKey] pings the API
 * with a cheap autocomplete call so Settings can show a verified
 * checkmark next to a working key.
 *
 * v0.1.6 — encoding fix: [URLEncoder] turns spaces into `+`, which
 * is only valid in a query string, not a URL path segment. The
 * autocomplete term goes in the path, so `+` was sent literally and
 * multi-word titles (most games) could fail to match even with a
 * valid key. Spaces are now sent as `%20`.
 */
object SteamGridDb {
    private const val TAG = "SteamGridDb"
    private const val BASE = "https://www.steamgriddb.com/api/v2"
    private val json = Json { ignoreUnknownKeys = true }

    /** Result of a live key check against SteamGridDB. */
    enum class KeyCheck { VALID, INVALID, NETWORK_ERROR }

    /**
     * Scrape region (v0.1.6): which artwork language SteamGridDB
     * should prefer. The grids endpoint has no server-side language
     * filter, so the launcher fetches the top grids and prefers one
     * whose `language` matches the region — falling back to the first
     * grid when nothing matches, never to no art.
     */
    enum class ArtworkRegion(val label: String, val preferredLanguages: List<String>) {
        US("US", listOf("en")),
        EU("EU", listOf("en", "de", "fr", "es", "it")),
        JP("JP", listOf("ja", "en")),
        ROK("ROK · Korea", listOf("ko", "en"))
    }

    /**
     * What one scrape attempt produced. Callers report these
     * separately — an auth failure is not "no art", and a network
     * failure is not a bad key.
     */
    sealed interface ScrapeOutcome {
        /** Artwork was found and cached at [path]. */
        data class Found(val path: String) : ScrapeOutcome
        /** SteamGridDB has no game matching this title. */
        data object NoMatch : ScrapeOutcome
        /** The game matched, but SteamGridDB has no grid image for it. */
        data object NoImage : ScrapeOutcome
        /** The API key was rejected (401/403) — check the key in Settings. */
        data object AuthFailed : ScrapeOutcome
        /** The request never reached SteamGridDB (offline / DNS / timeout). */
        data object NetworkError : ScrapeOutcome
        /** Some other HTTP status came back. */
        data class HttpError(val code: Int) : ScrapeOutcome
    }

    /** Local cache file for one artwork key (game id or "console:SYSTEM"). */
    fun artworkFile(context: Context, key: String): File {
        val dir = File(context.filesDir, "artwork").apply { mkdirs() }
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "$safe.jpg")
    }

    /** A cached artwork path is a plain file path, not an SAF content URI. */
    fun isCachePath(path: String): Boolean = !path.startsWith("content://")

    /** One HTTP result: a body, or the failure class (never the key). */
    private sealed interface GetResult {
        data class Ok(val body: String) : GetResult
        data object AuthFailed : GetResult
        data object NetworkError : GetResult
        data class HttpError(val code: Int) : GetResult
    }

    private fun get(url: String, apiKey: String): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    GetResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                    Log.w(TAG, "SteamGridDB $code (key rejected) for $url")
                    GetResult.AuthFailed
                }
                else -> {
                    Log.w(TAG, "SteamGridDB $code for $url")
                    GetResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "SteamGridDB request failed: ${e.message}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun downloadToFile(url: String, file: File): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }
            file.length() > 0
        } catch (e: Exception) {
            Log.w(TAG, "Artwork download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Checks the key live against SteamGridDB with one cheap
     * autocomplete call. VALID means the key works; INVALID means
     * SteamGridDB rejected it (401/403 — the key is wrong or has
     * been revoked); NETWORK_ERROR means the request never reached
     * SteamGridDB, so the key itself is unjudged. Never logs the key.
     */
    suspend fun testApiKey(apiKey: String): KeyCheck = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext KeyCheck.INVALID
        when (get("$BASE/search/autocomplete/test", apiKey)) {
            is GetResult.Ok -> KeyCheck.VALID
            GetResult.AuthFailed -> KeyCheck.INVALID
            GetResult.NetworkError -> KeyCheck.NETWORK_ERROR
            is GetResult.HttpError -> KeyCheck.INVALID
        }
    }

    /** v0.4.0: SteamGridDB game id for a Steam App ID (/games/steam/{id}), or null. */
    private fun gameIdBySteamAppId(apiKey: String, appId: String): Int? =
        (get("$BASE/games/steam/$appId", apiKey) as? GetResult.Ok)?.let { r ->
            runCatching { json.parseToJsonElement(r.body).jsonObject["data"]?.jsonObject?.get("id")?.jsonPrimitive?.int }.getOrNull()
        }

    /** The SteamGridDB game id for a name, or the failure class. */
    private fun searchGameId(apiKey: String, name: String): Pair<Int?, ScrapeOutcome?> {
        val (game, failure) = searchGame(apiKey, name)
        return game?.first to failure
    }

    /** The SteamGridDB game id + display name for a search term, or the failure class. */
    private fun searchGame(apiKey: String, name: String): Pair<Pair<Int, String>?, ScrapeOutcome?> {
        // URLEncoder emits `+` for spaces — valid in a query string,
        // wrong in a path segment. The term goes in the path, so use
        // %20 (v0.1.6: multi-word titles failed to match before this).
        val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        return when (val result = get("$BASE/search/autocomplete/$encoded", apiKey)) {
            is GetResult.Ok -> {
                val data = runCatching {
                    json.parseToJsonElement(result.body).jsonObject["data"]?.jsonArray
                }.getOrNull()
                val first = data?.firstOrNull()?.jsonObject
                val id = first?.get("id")?.jsonPrimitive?.int
                val gameName = first?.get("name")?.jsonPrimitive?.content
                if (id != null) (id to (gameName ?: name)) to null
                else null to ScrapeOutcome.NoMatch
            }
            GetResult.AuthFailed -> null to ScrapeOutcome.AuthFailed
            GetResult.NetworkError -> null to ScrapeOutcome.NetworkError
            is GetResult.HttpError -> null to ScrapeOutcome.HttpError(result.code)
        }
    }

    /** One grid image from a SteamGridDB search (v0.1.8, item 7). */
    data class GridImage(val url: String, val thumbUrl: String?, val language: String)

    /** What an artwork-browser search produced (v0.1.8, item 7). */
    sealed interface GridSearchResult {
        data class Found(val gameName: String, val images: List<GridImage>) : GridSearchResult
        data object NoMatch : GridSearchResult
        data object NoImage : GridSearchResult
        data object AuthFailed : GridSearchResult
        data object NetworkError : GridSearchResult
        data class HttpError(val code: Int) : GridSearchResult
    }

    /**
     * Search SteamGridDB for a name and return its grid images to
     * browse (v0.1.8, item 7): the top [limit] grids, region-language
     * matches first, then the rest in SteamGridDB's order. The caller
     * picks one and saves it with [saveArtworkImage].
     */
    suspend fun searchGrids(
        apiKey: String,
        query: String,
        region: ArtworkRegion = ArtworkRegion.US,
        limit: Int = 30
    ): GridSearchResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext GridSearchResult.AuthFailed
        val (game, searchFailure) = searchGame(apiKey, query)
        if (searchFailure != null) return@withContext when (searchFailure) {
            ScrapeOutcome.NoMatch -> GridSearchResult.NoMatch
            ScrapeOutcome.AuthFailed -> GridSearchResult.AuthFailed
            ScrapeOutcome.NetworkError -> GridSearchResult.NetworkError
            is ScrapeOutcome.HttpError -> GridSearchResult.HttpError(searchFailure.code)
            else -> GridSearchResult.NoMatch
        }
        val (gameId, gameName) = game!!
        when (val result = get("$BASE/grids/game/$gameId?limit=$limit", apiKey)) {
            is GetResult.Ok -> {
                val data = runCatching {
                    json.parseToJsonElement(result.body).jsonObject["data"]?.jsonArray
                }.getOrNull()
                val items = data?.mapNotNull { element ->
                    val obj = element.jsonObject
                    val url = obj["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val thumb = obj["thumb"]?.jsonPrimitive?.content
                    val language = obj["language"]?.jsonPrimitive?.content ?: ""
                    GridImage(url, thumb, language)
                } ?: emptyList()
                if (items.isEmpty()) return@withContext GridSearchResult.NoImage
                val preferredFirst = items.sortedWith(compareBy { image ->
                    val index = region.preferredLanguages.indexOfFirst {
                        it.equals(image.language, ignoreCase = true)
                    }
                    if (index < 0) Int.MAX_VALUE else index
                })
                GridSearchResult.Found(gameName, preferredFirst)
            }
            GetResult.AuthFailed -> GridSearchResult.AuthFailed
            GetResult.NetworkError -> GridSearchResult.NetworkError
            is GetResult.HttpError -> GridSearchResult.HttpError(result.code)
        }
    }

    /**
     * v0.2.3, bug 41: search one artwork slot's own SteamGridDB endpoint
     * (`/icons`, `/heroes`, `/logos`; Icon falls back to `/grids`).
     * Scrape ([scrapeGameArtwork] / [scrapeConsoleArtwork]) is untouched.
     */
    suspend fun searchArtwork(
        apiKey: String,
        query: String,
        region: ArtworkRegion = ArtworkRegion.US,
        slot: ArtworkSlot = ArtworkSlot.ICON,
        limit: Int = 30
    ): GridSearchResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext GridSearchResult.AuthFailed
        val (game, searchFailure) = searchGame(apiKey, query)
        if (searchFailure != null) return@withContext when (searchFailure) {
            ScrapeOutcome.NoMatch -> GridSearchResult.NoMatch
            ScrapeOutcome.AuthFailed -> GridSearchResult.AuthFailed
            ScrapeOutcome.NetworkError -> GridSearchResult.NetworkError
            is ScrapeOutcome.HttpError -> GridSearchResult.HttpError(searchFailure.code)
            else -> GridSearchResult.NoMatch
        }
        val (gameId, gameName) = game!!
        // v0.2.3, bug 41: slot -> endpoint (same response shape for all).
        val endpoint = when (slot) {
            ArtworkSlot.ICON -> "icons"
            ArtworkSlot.HERO -> "heroes"
            ArtworkSlot.LOGO -> "logos"
        }
        var result = get("$BASE/$endpoint/game/$gameId?limit=$limit", apiKey)
        // Icon falls back to /grids when a game has no icons.
        if (slot == ArtworkSlot.ICON && (result !is GetResult.Ok || !hasData(result.body))) {
            result = get("$BASE/grids/game/$gameId?limit=$limit", apiKey)
        }
        when (result) {
            is GetResult.Ok -> {
                val data = runCatching {
                    json.parseToJsonElement(result.body).jsonObject["data"]?.jsonArray
                }.getOrNull()
                val items = data?.mapNotNull { element ->
                    val obj = element.jsonObject
                    val url = obj["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val thumb = obj["thumb"]?.jsonPrimitive?.content
                    val language = obj["language"]?.jsonPrimitive?.content ?: ""
                    GridImage(url, thumb, language)
                } ?: emptyList()
                if (items.isEmpty()) return@withContext GridSearchResult.NoImage
                val preferredFirst = items.sortedWith(compareBy { image ->
                    val index = region.preferredLanguages.indexOfFirst {
                        it.equals(image.language, ignoreCase = true)
                    }
                    if (index < 0) Int.MAX_VALUE else index
                })
                GridSearchResult.Found(gameName, preferredFirst)
            }
            GetResult.AuthFailed -> GridSearchResult.AuthFailed
            GetResult.NetworkError -> GridSearchResult.NetworkError
            is GetResult.HttpError -> GridSearchResult.HttpError(result.code)
        }
    }

    private fun hasData(body: String): Boolean = runCatching {
        json.parseToJsonElement(body).jsonObject["data"]?.jsonArray?.isNotEmpty() == true
    }.getOrDefault(false)

    /**
     * Download one image to where artwork lives and return its path
     * (v0.1.8, items 7 & 8): the `artwork` subfolder inside the
     * picked launcher data folder when one is set, else the legacy
     * internal cache. A picked folder that is unreachable falls back
     * to the internal cache instead of failing the save. Null when the
     * download itself failed.
     */
    suspend fun saveArtworkImage(
        context: Context,
        imageUrl: String,
        key: String,
        dataFolderUri: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "$safe.jpg"
        if (dataFolderUri != null) {
            val dirUri = LauncherDataFolder.artworkDirUri(context, dataFolderUri)
            if (dirUri != null) {
                val docUri = LauncherDataFolder.createImageFile(
                    context, dataFolderUri, dirUri, fileName
                )
                if (docUri != null) {
                    if (downloadToDocument(context, imageUrl, docUri)) {
                        // Build 37: the same file name is reused, so drop any cached decode of it.
                        com.overclocked.launcher.ui.components.ArtworkCache.evict(docUri.toString())
                        return@withContext docUri.toString()
                    }
                    // Download failed: drop the empty document so a
                    // retry doesn't trip over a 0-byte file, then
                    // fall through to the legacy cache below.
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, docUri)
                    }
                }
            }
            // v0.2.0, bug 2: a picked folder that cannot be written
            // must be visible in logcat — the old silent fallback is
            // exactly how the folder stayed empty unnoticed.
            Log.w(TAG, "Picked data folder unusable for $fileName. Falling back to internal cache")
        }
        val file = artworkFile(context, key)
        if (downloadToFile(imageUrl, file)) {
            com.overclocked.launcher.ui.components.ArtworkCache.evict(file.absolutePath)
            file.absolutePath
        } else null
    }

    /** An artwork path that came from a scrape / browser pick (v0.1.8, item 8). */
    fun isDownloadedArtwork(path: String, dataFolderUri: String?): Boolean {
        if (!path.startsWith("content://")) return true
        if (dataFolderUri == null) return false
        // A tree-form document URI starts with the tree URI, so the
        // prefix check still covers those. But the stock provider
        // returns a PLAIN document URI (content://…/document/<id>)
        // for a file created under the tree, which does NOT start
        // with the tree URI string — the old prefix-only check
        // misclassified scraped SAF art as a user-picked image, so
        // "Clear downloaded artwork" never cleared it and the
        // downloaded count undercounted it. Compare document IDs
        // instead: a file under the picked tree has a doc id of
        // "<treeDocId>/…" (v0.2.0, bug 2).
        if (path.startsWith(dataFolderUri)) return true
        return runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(Uri.parse(dataFolderUri))
            val docId = DocumentsContract.getDocumentId(Uri.parse(path))
            treeDocId != null && (docId == treeDocId || docId.startsWith("$treeDocId/"))
        }.getOrDefault(false)
    }

    private fun downloadToDocument(context: Context, url: String, docUri: Uri): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            // v0.2.0, bug 2: only a non-empty download counts — same
            // bar as downloadToFile's file.length() > 0 — so a 200
            // with an empty body is a failure, not a 0-byte "Found".
            context.contentResolver.openOutputStream(docUri)?.use { output ->
                connection.inputStream.use { input -> input.copyTo(output) > 0 }
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "Artwork download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    /** The URL of the first grid image for a SteamGridDB game id,
     * preferring artwork in the region's language (v0.1.6).
     * Fetches the top 10 grids and picks the first whose `language`
     * is in [ArtworkRegion.preferredLanguages] (in preference order);
     * when none matches, the first grid overall — a region preference
     * never costs the artwork itself.
     *
     * v0.1.12: within the preferred language, take the WIDEST grid,
     * not the first — SteamGridDB lists 460px and 920px grids mixed
     * together, and the old first-pick often landed the small one,
     * which then stretched soft across a hero tile.
     */
    private fun firstGridUrl(
        apiKey: String,
        gameId: Int,
        region: ArtworkRegion = ArtworkRegion.US
    ): Pair<String?, ScrapeOutcome?> {
        return when (val result = get("$BASE/grids/game/$gameId?limit=10", apiKey)) {
            is GetResult.Ok -> {
                val data = runCatching {
                    json.parseToJsonElement(result.body).jsonObject["data"]?.jsonArray
                }.getOrNull()
                val items = data?.mapNotNull { element ->
                    val obj = element.jsonObject
                    val url = obj["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val language = obj["language"]?.jsonPrimitive?.content ?: ""
                    val width = obj["width"]?.jsonPrimitive?.int ?: 0
                    Triple(url, language, width)
                } ?: emptyList()
                if (items.isEmpty()) return null to ScrapeOutcome.NoImage
                val preferred = region.preferredLanguages.firstNotNullOfOrNull { lang ->
                    items.filter { it.second.equals(lang, ignoreCase = true) }
                        .maxByOrNull { it.third }
                }
                val picked = preferred ?: items.maxByOrNull { it.third }
                (picked?.first) to null
            }
            GetResult.AuthFailed -> null to ScrapeOutcome.AuthFailed
            GetResult.NetworkError -> null to ScrapeOutcome.NetworkError
            is GetResult.HttpError -> null to ScrapeOutcome.HttpError(result.code)
        }
    }

    /**
     * Scrape artwork for one game: search by title, download the first
     * grid image into the local cache. Returns [ScrapeOutcome.Found]
     * with the cached file path on success, or the failure class —
     * never a bare null that hides why it failed. [dataFolderUri] is
     * the picked launcher data folder (v0.1.8, item 8); null keeps the
     * legacy internal cache.
     */
    suspend fun scrapeGameArtwork(
        context: Context,
        apiKey: String,
        gameTitle: String,
        gameId: String,
        region: ArtworkRegion = ArtworkRegion.US,
        dataFolderUri: String? = null,
        steamAppId: String? = null
    ): ScrapeOutcome = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext ScrapeOutcome.AuthFailed
        // v0.4.0: Steam games match exactly by Steam App ID, name search as fallback.
        val bySteam = steamAppId?.takeIf { id -> id.isNotEmpty() && id.all(Char::isDigit) }?.let { gameIdBySteamAppId(apiKey, it) }
        val (gridId, searchFailure) = if (bySteam != null) bySteam to null else searchGameId(apiKey, gameTitle)
        if (searchFailure != null) return@withContext searchFailure
        val (imageUrl, gridFailure) = firstGridUrl(apiKey, gridId!!, region)
        if (gridFailure != null) return@withContext gridFailure
        val path = saveArtworkImage(context, imageUrl!!, "game-$gameId", dataFolderUri)
        if (path != null) ScrapeOutcome.Found(path) else ScrapeOutcome.NetworkError
    }

    /**
     * v0.4.0 (32): hero and logo for one game, fetched with the box art so a
     * scrape grabs all three. Returns the slots that were found (a missing
     * type is just left out, never an error). [wanted] limits the slots.
     */
    suspend fun scrapeGameExtras(
        context: Context,
        apiKey: String,
        gameTitle: String,
        gameId: String,
        region: ArtworkRegion = ArtworkRegion.US,
        dataFolderUri: String? = null,
        steamAppId: String? = null,
        wanted: Set<ArtworkSlot> = setOf(ArtworkSlot.HERO, ArtworkSlot.LOGO)
    ): Map<ArtworkSlot, String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || wanted.isEmpty()) return@withContext emptyMap()
        val bySteam = steamAppId?.takeIf { id -> id.isNotEmpty() && id.all(Char::isDigit) }?.let { gameIdBySteamAppId(apiKey, it) }
        val (gridId, failure) = if (bySteam != null) bySteam to null else searchGameId(apiKey, gameTitle)
        if (failure != null || gridId == null) return@withContext emptyMap()
        val out = mutableMapOf<ArtworkSlot, String>()
        for (slot in wanted) {
            val endpoint = when (slot) { ArtworkSlot.HERO -> "heroes"; ArtworkSlot.LOGO -> "logos"; else -> continue }
            val res = get("$BASE/$endpoint/game/$gridId?limit=10", apiKey) as? GetResult.Ok ?: continue
            val items = runCatching {
                json.parseToJsonElement(res.body).jsonObject["data"]?.jsonArray?.mapNotNull { e ->
                    val o = e.jsonObject
                    val url = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    Triple(url, o["language"]?.jsonPrimitive?.content ?: "", o["width"]?.jsonPrimitive?.int ?: 0)
                }
            }.getOrNull().orEmpty()
            if (items.isEmpty()) continue
            val picked = region.preferredLanguages.firstNotNullOfOrNull { lang ->
                items.filter { it.second.equals(lang, ignoreCase = true) }.maxByOrNull { it.third }
            } ?: items.maxByOrNull { it.third } ?: continue
            saveArtworkImage(context, picked.first, "game-$gameId${slot.keySuffix}", dataFolderUri)?.let { out[slot] = it }
        }
        out
    }

    /**
     * Scrape artwork for one console: search by the console label
     * (e.g. "Nintendo Switch"), download the first grid image into the
     * local cache, and return the outcome (see [scrapeGameArtwork]).
     */
    suspend fun scrapeConsoleArtwork(
        context: Context,
        apiKey: String,
        system: GameSystem,
        region: ArtworkRegion = ArtworkRegion.US,
        dataFolderUri: String? = null
    ): ScrapeOutcome = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext ScrapeOutcome.AuthFailed
        val (gridId, searchFailure) = searchGameId(apiKey, if (system == GameSystem.PC) "Steam" else system.label)
        if (searchFailure != null) return@withContext searchFailure
        val (imageUrl, gridFailure) = firstGridUrl(apiKey, gridId!!, region)
        if (gridFailure != null) return@withContext gridFailure
        val path = saveArtworkImage(context, imageUrl!!, "console-${system.name}", dataFolderUri)
        if (path != null) ScrapeOutcome.Found(path) else ScrapeOutcome.NetworkError
    }
}
