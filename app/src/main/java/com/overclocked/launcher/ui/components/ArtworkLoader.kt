package com.overclocked.launcher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import com.overclocked.launcher.data.GameHomeLook as L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Long-edge cap for full-size art (heroes, big tiles). Small tiles pass a smaller cap. */
const val ARTWORK_MAX_DIM = 1600

/**
 * Build 37: one in-memory cache for decoded artwork, sized in bytes (an eighth of the app heap,
 * at least 24 MB). Before this, every tile re-decoded its image from disk each time it entered
 * composition, so leaving a page and coming back decoded everything again (and showed a
 * placeholder first). A cache hit is read synchronously during composition: no flash, no IO.
 * The sources are already local files (or SAF documents), so there is no separate disk cache.
 */
object ArtworkCache {
    private val lru = object : LruCache<String, Bitmap>(
        maxOf(24 * 1024 * 1024, (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun key(path: String, maxDim: Int) = "$path|$maxDim"
    fun get(path: String, maxDim: Int): Bitmap? = lru.get(key(path, maxDim))
    fun put(path: String, maxDim: Int, bitmap: Bitmap) { lru.put(key(path, maxDim), bitmap) }

    /** Drops every size of one source. Call when a file is overwritten. */
    fun evict(path: String) {
        val prefix = "$path|"
        lru.snapshot().keys.filter { it.startsWith(prefix) }.forEach { lru.remove(it) }
    }

    fun clear() = lru.evictAll()
    val sizeBytes: Int get() = lru.size()
}

/** A decode result. [settled] is true once the load finished, whether or not it produced a bitmap. */
@Stable
class ArtworkLoad(val bitmap: ImageBitmap?, val settled: Boolean) {
    companion object { val None = ArtworkLoad(null, true) }
}

/** Decodes [path] (a file path or a content:// URI) with its long edge near [maxDim]. Run off the main thread. */
internal fun decodeArtwork(context: Context, path: String, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val isUri = path.startsWith("content://")
    val asset = path.removePrefix("asset://").takeIf { path.startsWith("asset://") }
    val uri = if (isUri) Uri.parse(path) else null
    when {
        asset != null -> context.assets.open(asset).use { BitmapFactory.decodeStream(it, null, bounds) }
        uri != null -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        else -> BitmapFactory.decodeFile(path, bounds)
    }
    val sample = decodeSampleSize(maxOf(bounds.outWidth, bounds.outHeight), maxDim)
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inScaled = false
    }
    when {
        asset != null -> context.assets.open(asset).use { BitmapFactory.decodeStream(it, null, opts) }
        uri != null -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        else -> BitmapFactory.decodeFile(path, opts)
    }
}.getOrNull()

/**
 * Loads artwork for [path] at about [maxDim] on the long edge. Cache hits are returned on the
 * first composition. A null path is "nothing to load" and counts as settled.
 */
@Composable
fun rememberArtworkLoad(context: Context, path: String?, maxDim: Int = ARTWORK_MAX_DIM): ArtworkLoad {
    if (path == null) return ArtworkLoad.None
    LocalPreviewArtwork.current[path]?.let { return ArtworkLoad(it, true) }
    val inspection = LocalInspectionMode.current
    var state by remember(path, maxDim) {
        val hit = ArtworkCache.get(path, maxDim)
            // Render tests (inspection mode) decode synchronously so the art is in the snapshot.
            ?: if (inspection && path.startsWith("asset://")) {
                runCatching { context.assets.open(path.removePrefix("asset://")).use { BitmapFactory.decodeStream(it) } }.getOrNull()
            } else if (inspection && !path.startsWith("content://")) {
                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            } else null
        mutableStateOf(if (hit != null) ArtworkLoad(hit.asImageBitmap(), true) else null)
    }
    LaunchedEffect(path, maxDim) {
        if (state != null) return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) { decodeArtwork(context, path, maxDim) }
        if (bmp != null) ArtworkCache.put(path, maxDim, bmp)
        state = ArtworkLoad(bmp?.asImageBitmap(), true)
    }
    return state ?: UNSETTLED
}

private val UNSETTLED = ArtworkLoad(null, false)

/** What a home tile draws for a look: the base art, an optional logo, and whether to hold the tile blank while art loads. */
@Stable
class LookArt(val art: ImageBitmap?, val logo: ImageBitmap?, val hold: Boolean)

/**
 * Build 37: resolves the art for a home tile's look so the layers appear together.
 *  - Box cover: the cover.
 *  - Hero image: the hero, else the cover.
 *  - Logo: the hero with the logo layered on top (kept exactly as before). The box cover is only
 *    loaded when there is no logo at all; it is never decoded or drawn underneath hero + logo.
 * While a path that must load is still loading, [LookArt.hold] is true and the tile stays blank, so
 * the hero and logo then appear in the same frame instead of the box art flashing first.
 */
@Composable
fun rememberLookArt(
    context: Context,
    look: com.overclocked.launcher.data.GameHomeLook,
    coverPath: String?,
    heroPath: String?,
    logoPath: String?,
    maxDim: Int = 512,
): LookArt {
    val hero = rememberArtworkLoad(context, if (look != L.COVER) heroPath else null, maxDim)
    val logo = rememberArtworkLoad(context, if (look == L.LOGO || look == L.AUTO) logoPath else null, minOf(maxDim, 480))
    // The cover loads only when it can actually be shown.
    val needCover = when (look) {
        L.COVER -> true
        L.HERO -> hero.settled && hero.bitmap == null
        L.LOGO, L.AUTO -> logo.settled && logo.bitmap == null
    }
    val cover = rememberArtworkLoad(context, if (needCover) coverPath else null, maxDim)
    return when (look) {
        L.COVER -> LookArt(cover.bitmap, null, false)
        L.HERO -> if (!hero.settled) LookArt(null, null, true) else LookArt(hero.bitmap ?: cover.bitmap, null, !cover.settled)
        L.LOGO, L.AUTO -> when {
            !hero.settled || !logo.settled -> LookArt(null, null, true)
            logo.bitmap != null -> LookArt(hero.bitmap, logo.bitmap, false)
            else -> LookArt(cover.bitmap, null, !cover.settled)
        }
    }
}
