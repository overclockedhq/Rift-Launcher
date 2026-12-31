package com.overclocked.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Official emulator logos from the Overclocked hub.
 *
 * Hub rows carry `logo.src`, usually a site-relative path such as
 * `/emu-logos/eden.svg`. Rift resolves that against
 * [EMULATOR_HUB_ORIGIN], caches the bytes on disk, and keeps the
 * last good file when a later fetch fails. PNG and SVG both decode.
 * A miss never blocks the catalog: callers draw the bundled logo
 * or the letter tile until a bitmap is ready.
 */
const val EMULATOR_HUB_ORIGIN = "https://overclockedhq.com"

/** Same 24 hour window the catalog and drivers.json use. */
const val EMULATOR_LOGO_STALE_MS: Long = 24L * 60L * 60L * 1000L

private const val TAG = "EmulatorLogos"
private const val MAX_LOGO_BYTES = 2_000_000
private val SAFE_ID = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")

enum class EmulatorLogoFallback { HUB, BUNDLED, LETTER }

/** Hub logo, then the bundled drawable, then the letter tile. */
fun emulatorLogoFallback(hubAvailable: Boolean, bundledAvailable: Boolean): EmulatorLogoFallback =
    when {
        hubAvailable -> EmulatorLogoFallback.HUB
        bundledAvailable -> EmulatorLogoFallback.BUNDLED
        else -> EmulatorLogoFallback.LETTER
    }

/**
 * Turn a hub `logo.src` into an https URL. Site-relative paths
 * resolve against [origin]. Absolute https URLs are kept so a hub
 * row that already points at a project icon still loads. Other
 * schemes and path traversal are rejected.
 */
fun resolveEmulatorLogoUrl(src: String?, origin: String = EMULATOR_HUB_ORIGIN): String? {
    val raw = src?.trim().orEmpty()
    if (raw.isEmpty()) return null
    if (raw.startsWith("https://", ignoreCase = true)) {
        return raw.takeIf { allowedLogoUrl(it) }
    }
    if (raw.contains("://") || raw.startsWith("//") || raw.contains(':')) {
        return null
    }
    val path = if (raw.startsWith("/")) raw else "/$raw"
    if (path.contains("..") || path.contains('\\') || path.contains('\n') || path.contains('\r')) {
        return null
    }
    val resolved = origin.trimEnd('/') + path
    return resolved.takeIf { allowedLogoUrl(it) }
}

internal fun allowedLogoUrl(url: String): Boolean {
    if (!url.startsWith("https://")) return false
    val host = url.removePrefix("https://").substringBefore('/').substringBefore(':')
    return host.isNotBlank() && '@' !in host && ' ' !in host
}

internal fun hubLogoSrc(node: kotlinx.serialization.json.JsonElement?): String = when (node) {
    is kotlinx.serialization.json.JsonObject ->
        (node["src"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim().orEmpty()
    is kotlinx.serialization.json.JsonPrimitive ->
        if (node is kotlinx.serialization.json.JsonNull) "" else node.content.trim()
    else -> ""
}

data class EmulatorLogoMeta(
    val url: String,
    val fetchedAt: Long,
)

/**
 * Disk cache for hub logos. A failed write never deletes the last
 * good image, matching the catalog rule that a bad fetch keeps the
 * previous copy.
 */
class EmulatorLogoStore(private val dir: File) {
    fun imageFile(id: String): File = File(dir, "${safeId(id)}.img")
    fun metaFile(id: String): File = File(dir, "${safeId(id)}.meta")

    fun lastGoodFile(id: String): File? =
        imageFile(id).takeIf { it.isFile && it.length() > 0L }

    fun readMeta(id: String): EmulatorLogoMeta? {
        val file = metaFile(id)
        if (!file.isFile) return null
        val lines = runCatching { file.readLines() }.getOrNull() ?: return null
        val url = lines.getOrNull(0)?.trim().orEmpty()
        val fetchedAt = lines.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
        if (url.isEmpty()) return null
        return EmulatorLogoMeta(url = url, fetchedAt = fetchedAt)
    }

    fun isFresh(id: String, url: String, now: Long, staleMs: Long = EMULATOR_LOGO_STALE_MS): Boolean {
        val meta = readMeta(id) ?: return false
        return meta.url == url && now - meta.fetchedAt < staleMs && lastGoodFile(id) != null
    }

    fun write(id: String, url: String, bytes: ByteArray, now: Long): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_LOGO_BYTES) return false
        if (!dir.exists() && !dir.mkdirs()) return false
        val tmp = File(dir, "${safeId(id)}.tmp")
        return try {
            tmp.writeBytes(bytes)
            val dest = imageFile(id)
            if (dest.exists() && !dest.delete()) {
                tmp.delete()
                return false
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            metaFile(id).writeText("$url\n$now\n")
            dest.isFile && dest.length() > 0L
        } catch (e: Exception) {
            Log.w(TAG, "Logo cache write failed for $id: ${e.message}")
            tmp.delete()
            false
        }
    }

    private fun safeId(id: String): String {
        val trimmed = id.trim().lowercase()
        return if (SAFE_ID.matches(trimmed)) trimmed else trimmed.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "unknown" }
    }
}

object EmulatorLogos {
    private val memory = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val locks = HashMap<String, Mutex>()
    private val locksGuard = Mutex()

    fun store(context: Context): EmulatorLogoStore =
        EmulatorLogoStore(File(context.filesDir, "emulator-logos"))

    fun peekMemory(id: String, maxDim: Int, file: File?): Bitmap? {
        val key = memoryKey(id, maxDim, file) ?: return null
        return memory.get(key)
    }

    /**
     * Prefetch hub logos for [entries]. Failures keep the last good
     * file. Never throws to the catalog refresh.
     */
    suspend fun sync(context: Context, entries: List<EmulatorEntry>, force: Boolean = false) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            entries.forEach { entry ->
                val url = entry.logoUrl ?: return@forEach
                runCatching { ensure(context, entry.id, url, now, force) }
                    .onFailure { Log.w(TAG, "Logo sync failed for ${entry.id}: ${it.message}") }
            }
        }

    /**
     * Decode the last good hub logo, fetching when the cache is
     * missing or stale. Returns null on any failure so the UI can
     * fall back without waiting on a broken image.
     */
    suspend fun loadBitmap(
        context: Context,
        id: String,
        url: String?,
        maxDim: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val store = store(context)
        val cached = store.lastGoodFile(id)
        peekMemory(id, maxDim, cached)?.let { return@withContext it }
        if (!url.isNullOrBlank()) {
            runCatching { ensure(context, id, url, System.currentTimeMillis(), force = false) }
        }
        val file = store.lastGoodFile(id) ?: return@withContext null
        peekMemory(id, maxDim, file)?.let { return@withContext it }
        val decoded = decodeLogoFile(file, maxDim) ?: return@withContext null
        memory.put(memoryKey(id, maxDim, file)!!, decoded)
        decoded
    }

    internal fun decodeLogoBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        return if (looksLikeSvg(bytes)) decodeSvg(bytes, maxDim) else decodeRaster(bytes, maxDim)
    }

    internal fun decodeLogoFile(file: File, maxDim: Int): Bitmap? = runCatching {
        decodeLogoBytes(file.readBytes(), maxDim)
    }.getOrNull()

    private suspend fun ensure(
        context: Context,
        id: String,
        url: String,
        now: Long,
        force: Boolean,
    ) {
        val store = store(context)
        if (!force && store.isFresh(id, url, now)) return
        val mutex = lockFor(id)
        mutex.withLock {
            if (!force && store.isFresh(id, url, now)) return
            val bytes = fetchLogoBytes(url)
            if (bytes == null) {
                Log.w(TAG, "Logo fetch failed for $id; keeping last good file")
                return
            }
            if (decodeLogoBytes(bytes, 64) == null) {
                Log.w(TAG, "Logo decode failed for $id; keeping last good file")
                return
            }
            if (store.write(id, url, bytes, now)) {
                evictMemory(id)
            }
        }
    }

    private suspend fun lockFor(id: String): Mutex = locksGuard.withLock {
        locks.getOrPut(id) { Mutex() }
    }

    private fun evictMemory(id: String) {
        memory.snapshot().keys.filter { it.startsWith("$id|") }.forEach { memory.remove(it) }
    }

    private fun memoryKey(id: String, maxDim: Int, file: File?): String? {
        if (file == null || !file.isFile) return null
        return "$id|$maxDim|${file.lastModified()}|${file.length()}"
    }

    private fun fetchLogoBytes(url: String): ByteArray? {
        if (!allowedLogoUrl(url)) return null
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = true
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "Logo HTTP ${connection.responseCode} for $url")
                return null
            }
            val declared = connection.contentLength
            if (declared > MAX_LOGO_BYTES) return null
            connection.inputStream.use { input ->
                val bytes = input.readBytes()
                bytes.takeIf { it.isNotEmpty() && it.size <= MAX_LOGO_BYTES }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Logo fetch failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun looksLikeSvg(bytes: ByteArray): Boolean {
        val head = bytes.decodeToString(0, minOf(bytes.size, 256)).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return head.startsWith("<svg", ignoreCase = true) ||
            (head.startsWith("<?xml") && head.contains("<svg", ignoreCase = true))
    }

    private fun decodeRaster(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun decodeSvg(bytes: ByteArray, maxDim: Int): Bitmap? = runCatching {
        val svg = com.caverock.androidsvg.SVG.getFromString(bytes.decodeToString())
        val w = (svg.documentWidth.takeIf { it > 0 } ?: svg.documentViewBox?.width() ?: maxDim.toFloat())
            .toInt().coerceAtLeast(1)
        val h = (svg.documentHeight.takeIf { it > 0 } ?: svg.documentViewBox?.height() ?: maxDim.toFloat())
            .toInt().coerceAtLeast(1)
        val scale = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val bw = (w * scale).toInt().coerceAtLeast(1)
        val bh = (h * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        svg.setDocumentWidth(bw.toFloat())
        svg.setDocumentHeight(bh.toFloat())
        svg.renderToCanvas(canvas)
        bmp
    }.getOrNull()

    private fun sampleSize(w: Int, h: Int, maxDim: Int): Int {
        var sample = 1
        var width = w
        var height = h
        while (width / 2 >= maxDim && height / 2 >= maxDim) {
            width /= 2
            height /= 2
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
