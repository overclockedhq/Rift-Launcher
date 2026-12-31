package com.overclocked.launcher.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * View-only scraper previews. Bytes stay in this in-memory cache and
 * are never written to Rift artwork folders or app files. Apply / scrape
 * is the only path that saves a chosen image to the device.
 */
internal object ArtworkPreviewCache {
    private val cache = object : LruCache<String, Bitmap>(
        maxOf(8 * 1024 * 1024, (Runtime.getRuntime().maxMemory() / 16).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun bitmap(url: String, maxDim: Int): Bitmap? {
        if (url.isBlank()) return null
        val key = "$url|$maxDim"
        cache.get(key)?.let { return it }
        val decoded = runCatching { decodeRemote(url, maxDim) }.getOrNull() ?: return null
        cache.put(key, decoded)
        return decoded
    }

    private fun decodeRemote(url: String, maxDim: Int): Bitmap? {
        val bytes = downloadBytes(url) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        var edge = longEdge
        while (edge / 2 >= maxDim) {
            sample *= 2
            edge /= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun downloadBytes(url: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray().takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
