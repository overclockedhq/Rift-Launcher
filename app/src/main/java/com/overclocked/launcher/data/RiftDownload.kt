package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress?.invoke(downloaded, total)
                    }
                }
            }
            file.length() > 0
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
        if (!toFile(url, staged, onProgress = onProgress)) { staged.delete(); return@withContext null }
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
