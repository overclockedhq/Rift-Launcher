package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 0.5.0: one HttpURLConnection download helper (the same style as the
 * emulator / driver downloads) that streams into a private staging
 * file. Callers verify it and hand it to [RiftStorage.commit].
 */
object RiftDownload {
    private const val TAG = "RiftDownload"

    /** Download [url] into [file]. True when the response was 200 and bytes landed. */
    fun toFile(
        url: String,
        file: File,
        headers: Map<String, String> = emptyMap(),
        isActive: () -> Boolean = { true },
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null,
    ): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            file.parentFile?.mkdirs()
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.instanceFollowRedirects = true
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            val buffer = ByteArray(64 * 1024)
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output ->
                    while (true) {
                        // Per-download cancel (DownloadManager): stop
                        // between chunks; callers delete the partial
                        // staging file.
                        if (!isActive()) return false
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress?.invoke(downloaded, total)
                    }
                }
            }
            file.length() > 0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Download [url] straight into [folder] as [name] (staging file,
     * then commit). Returns the stored location or null.
     */
    suspend fun save(
        context: Context,
        folder: RiftStorage.Folder,
        name: String,
        url: String,
        onProgress: ((Long, Long) -> Unit)? = null,
    ): String? = withContext(Dispatchers.IO) {
        val staged = RiftStorage.stagingFile(context, name)
        val job = currentCoroutineContext()[Job]
        val ok = try {
            toFile(url, staged, isActive = { job?.isActive != false }, onProgress = onProgress)
        } catch (e: CancellationException) {
            staged.delete()
            throw e
        }
        if (!ok) { staged.delete(); return@withContext null }
        RiftStorage.commit(context, folder, name, staged)
    }
}

/**
 * 0.5.0: ScreenScraper preview videos for Cover Flow, cached in
 * Rift Launcher/ScreenScraperDB as video-<hash>.mp4 (hashed URL, so
 * a re-scraped URL fetches fresh and names never collide).
 */
object PreviewVideoCache {
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun fileName(url: String) = "video-${RiftStorage.hashName(url)}.mp4"

    /**
     * The location to play: the cached copy when present, else the
     * remote URL (and a background save starts so the next play is
     * local). Off the main thread.
     */
    suspend fun resolve(context: Context, url: String, gameId: String): String = withContext(Dispatchers.IO) {
        val name = fileName(url)
        RiftStorage.find(context, RiftStorage.Folder.SCREENSCRAPER, name)?.let { return@withContext it }
        if (inFlight.add(name)) {
            scope.launch {
                try { RiftDownload.save(context, RiftStorage.Folder.SCREENSCRAPER, name, url) }
                finally { inFlight.remove(name) }
            }
        }
        url
    }

    fun playUri(location: String): android.net.Uri =
        if (location.startsWith("http://") || location.startsWith("https://")) android.net.Uri.parse(location)
        else RiftStorage.uriOf(location)
}

/**
 * 0.5.0: the per-game metadata cache on disk, next to the source it
 * came from: Rift Launcher/ScreenScraperDB/metadata-<hash>.json when
 * ScreenScraper contributed (the description paragraph and facts),
 * else Rift Launcher/Metadata. DataStore stays the fast in-app copy;
 * this one survives a reinstall or a data clear and is read back
 * before going to the network.
 */
object MetadataDiskCache {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val secretParamRegex = Regex("([?&])(devid|devpassword|ssid|sspassword)=[^&]*", RegexOption.IGNORE_CASE)

    private fun name(gameId: String) = "metadata-${RiftStorage.hashName(gameId)}.json"

    internal fun redactUrl(url: String): String {
        if (!url.contains("screenscraper", ignoreCase = true) || '?' !in url) return url
        return url.replace(secretParamRegex) { m -> "${m.groupValues[1]}${m.groupValues[2]}=" }
    }

    private fun rehydrateUrl(url: String, creds: Pair<String, String>?): String {
        if (creds == null || !url.contains("screenscraper", ignoreCase = true) || '?' !in url) return url
        val enc = { v: String -> java.net.URLEncoder.encode(v, "UTF-8").replace("+", "%20") }
        return url
            .replace(Regex("([?&])devid=(?=&|$)", RegexOption.IGNORE_CASE), "$1devid=${enc(creds.first)}")
            .replace(Regex("([?&])devpassword=(?=&|$)", RegexOption.IGNORE_CASE), "$1devpassword=${enc(creds.second)}")
    }

    private fun mapUrls(md: GameMetadata, transform: (String) -> String): GameMetadata = md.copy(
        screenshots = md.screenshots.map(transform),
        fanArtUrl = md.fanArtUrl?.let(transform),
        videoUrl = md.videoUrl?.let(transform),
        manualUrl = md.manualUrl?.let(transform),
        spineUrl = md.spineUrl?.let(transform),
    )

    fun write(context: Context, gameId: String, metadata: GameMetadata) {
        runCatching {
            val folder = if (metadata.sources.any { it.equals("ScreenScraper", ignoreCase = true) })
                RiftStorage.Folder.SCREENSCRAPER else RiftStorage.Folder.METADATA
            val staged = RiftStorage.stagingFile(context, name(gameId))
            val sanitized = mapUrls(metadata, ::redactUrl)
            staged.writeText(json.encodeToString(GameMetadata.serializer(), sanitized))
            RiftStorage.commit(context, folder, name(gameId), staged)
            // One copy only: a game that moved source drops the other file.
            val other = if (folder == RiftStorage.Folder.SCREENSCRAPER) RiftStorage.Folder.METADATA else RiftStorage.Folder.SCREENSCRAPER
            if (RiftStorage.exists(context, other, name(gameId))) RiftStorage.delete(context, other, name(gameId))
        }
    }

    fun read(context: Context, gameId: String): GameMetadata? = runCatching {
        val loc = RiftStorage.find(context, RiftStorage.Folder.SCREENSCRAPER, name(gameId))
            ?: RiftStorage.find(context, RiftStorage.Folder.METADATA, name(gameId))
            ?: return null
        val loaded = RiftStorage.openInput(context, loc)?.bufferedReader()?.use {
            json.decodeFromString(GameMetadata.serializer(), it.readText())
        } ?: return null
        val creds = ScreenScraperCreds.resolve(ScreenScraperCreds.userCreds(context))
        mapUrls(loaded) { rehydrateUrl(it, creds) }
    }.getOrNull()
}

/**
 * 0.5.0: remote images (ScreenScraper screenshots / fan art,
 * SteamGridDB browser images, Steam avatars, ...) cached on disk in
 * the Rift Launcher subfolder of the source they came from
 * ([RiftStorage.folderForUrl]), as img-<hash>.<ext>. The in-memory
 * caches in the screens stay as they were; this is the disk layer.
 */
object RemoteImageCache {
    /** The stored location for [url], downloading it once. IO; null on failure. */
    fun location(context: Context, url: String, folder: RiftStorage.Folder = RiftStorage.folderForUrl(url), name: String? = null): String? {
        val ext = url.substringBefore('?').substringAfterLast('.', "jpg").lowercase().takeIf { it.length in 3..4 } ?: "jpg"
        val fileName = name ?: "img-${RiftStorage.hashName(url)}.$ext"
        RiftStorage.find(context, folder, fileName)?.let { return it }
        val staged = RiftStorage.stagingFile(context, fileName)
        if (!RiftDownload.toFile(url, staged)) { staged.delete(); return null }
        return RiftStorage.commit(context, folder, fileName, staged)
    }

    /** Decode [url] (cached on disk) to at most [maxDim] on the long edge. IO. */
    fun bitmap(context: Context, url: String, maxDim: Int, folder: RiftStorage.Folder = RiftStorage.folderForUrl(url), name: String? = null): android.graphics.Bitmap? =
        runCatching {
            val loc = location(context, url, folder, name) ?: return null
            com.overclocked.launcher.ui.components.decodeArtwork(context, loc, maxDim)
        }.getOrNull()
}


/**
 * B76: ScreenScraper box spines (box-2D-side), saved in
 * Rift Launcher/ScreenScraperDB/Spines as spine-<hash>.png (same
 * SAF grant / private fallback as every other ScreenScraper file).
 * A failed download is remembered for the session so Cover Flow
 * never re-requests it while scrolling.
 */
object SpineArt {
    private val failed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun fileName(url: String): String = "spine-${RiftStorage.hashName(url)}.png"

    /** Stored location of the spine for [url], downloading it once. IO; null when unavailable. */
    fun location(context: android.content.Context, url: String): String? {
        if (url in failed) return null
        val loc = runCatching {
            RemoteImageCache.location(context, url, RiftStorage.Folder.SCREENSCRAPER_SPINES, fileName(url))
        }.getOrNull()
        if (loc == null) failed += url
        return loc
    }

    /** The spine decoded to at most [maxDim] on its long edge. IO; null when unavailable. */
    fun bitmap(context: android.content.Context, url: String, maxDim: Int = 512): android.graphics.Bitmap? =
        location(context, url)?.let { runCatching { com.overclocked.launcher.ui.components.decodeArtwork(context, it, maxDim) }.getOrNull() }
}
