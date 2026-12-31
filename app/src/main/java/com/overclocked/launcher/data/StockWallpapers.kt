package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Stock live wallpapers: Bao Vu's GIF artworks (B69). Bao agreed
 * (Dec 7, 2026) that selected pieces may ship in Rift as selectable
 * background art, with credit.
 *
 * 0.5.0: the GIFs are no longer bundled (they were ~48 MB of the
 * APK). Each wallpaper is downloaded on demand from Rift's own site
 * into Rift Launcher/Live Wallpapers/<id>.gif (staging file, sha256
 * check, then moved into place; see [RiftStorage]). The APK keeps a
 * small still preview per wallpaper (assets/wallpaper_previews/<id>.webp,
 * the first frame) and a bundled copy of the manifest
 * (assets/wallpapers.json) so the grid always shows, even offline.
 *
 * The list itself lives in the manifest (id, label, file, bytes,
 * sha256): edit assets/wallpapers.json and the hosted copy to add,
 * rename or drop a wallpaper; no code change needed.
 *
 * A stock wallpaper is stored in [HomeBackground.gifUri] as
 * `stock://<id>`. Pre-0.5.0 values (`asset://bao_backgrounds/<id>.gif`)
 * are mapped by [normalize]; Late Train was a byte-identical copy of
 * Night City and was dropped, so it maps to Night City.
 */
@Serializable
data class StockWallpaper(
    val id: String,
    val label: String,
    val file: String,
    val bytes: Long = 0,
    val sha256: String = "",
) {
    /** The URI stored in [HomeBackground.gifUri] for this wallpaper. */
    val stockUri: String get() = "$STOCK_WALLPAPER_URI_PREFIX$id"
    /** Bundled still preview (first frame, WebP). */
    val previewAsset: String get() = "wallpaper_previews/$id.webp"
    /** File name inside Rift Launcher/Live Wallpapers. */
    val fileName: String get() = "$id.gif"
    val url: String get() = StockWallpapers.BASE_URL + file
}

@Serializable
data class StockWallpaperManifest(
    val version: Int = 1,
    val credit: String = "",
    val wallpapers: List<StockWallpaper> = emptyList(),
)

/** URI scheme marking a stock wallpaper (vs an SAF document URI). */
const val STOCK_WALLPAPER_URI_PREFIX = "stock://"
/** Pre-0.5.0 scheme: a GIF bundled in the APK's assets. */
const val LEGACY_ASSET_URI_PREFIX = "asset://"

object StockWallpapers {
    private const val TAG = "StockWallpapers"
    /** Where the wallpapers are hosted. Unlisted folder on Rift's site; the app is the only client. */
    const val BASE_URL = "https://overclockedhq.com/rw-0ca12eb9d775ce40/"
    const val MANIFEST_URL = BASE_URL + "wallpapers.json"
    private const val BUNDLED_MANIFEST = "wallpapers.json"
    const val CREDIT = "Live wallpapers collected by Simon Vu"

    /** Dropped duplicates, old id -> kept id. */
    private val ALIASES = mapOf("late-train" to "night-city")

    private val json = Json { ignoreUnknownKeys = true }

    private val _catalog = MutableStateFlow<List<StockWallpaper>>(emptyList())
    /** The current list: bundled manifest first, replaced by the remote one when it loads. */
    val catalog: StateFlow<List<StockWallpaper>> = _catalog

    /** Bumped on every download / delete so backgrounds and tiles re-resolve. */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    fun parse(text: String): List<StockWallpaper> = runCatching {
        json.decodeFromString(StockWallpaperManifest.serializer(), text).wallpapers
            .filter { it.id.isNotBlank() && it.file.isNotBlank() && it.id !in ALIASES }
            .distinctBy { it.id }
    }.getOrElse { emptyList() }

    /** The bundled manifest (always available). */
    fun bundled(context: Context): List<StockWallpaper> = runCatching {
        context.assets.open(BUNDLED_MANIFEST).bufferedReader().use { parse(it.readText()) }
    }.getOrElse { emptyList() }

    /** Load the bundled list, then try the remote manifest. Off the main thread. */
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        if (_catalog.value.isEmpty()) _catalog.value = bundled(context)
        val remote = runCatching {
            val c = URL(MANIFEST_URL).openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "Rift-Launcher")
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            try {
                if (c.responseCode == HttpURLConnection.HTTP_OK) c.inputStream.bufferedReader().use { parse(it.readText()) } else null
            } finally { c.disconnect() }
        }.onFailure { Log.w(TAG, "Remote manifest unavailable, using the bundled one: ${it.message}") }.getOrNull()
        if (!remote.isNullOrEmpty()) _catalog.value = remote
    }

    /** Map any stored stock value (old asset:// or an alias) to the current `stock://<id>`. */
    fun normalize(uri: String?): String? {
        if (uri == null) return null
        val id = when {
            uri.startsWith(LEGACY_ASSET_URI_PREFIX) ->
                uri.removePrefix(LEGACY_ASSET_URI_PREFIX).substringAfterLast('/').removeSuffix(".gif")
            uri.startsWith(STOCK_WALLPAPER_URI_PREFIX) -> uri.removePrefix(STOCK_WALLPAPER_URI_PREFIX)
            else -> return uri
        }
        return STOCK_WALLPAPER_URI_PREFIX + (ALIASES[id] ?: id)
    }

    /** The stock id for a stored value, or null for a user GIF. */
    fun idOf(uri: String?): String? =
        normalize(uri)?.takeIf { it.startsWith(STOCK_WALLPAPER_URI_PREFIX) }?.removePrefix(STOCK_WALLPAPER_URI_PREFIX)

    /** Where a downloaded wallpaper lives, or null when it is not downloaded. IO. */
    fun localLocation(context: Context, id: String): String? =
        RiftStorage.find(context, RiftStorage.Folder.LIVE_WALLPAPERS, "$id.gif")

    /**
     * Download one wallpaper: HttpURLConnection into a staging file,
     * verify size and sha256, then move it into Live Wallpapers.
     */
    suspend fun download(
        context: Context,
        wallpaper: StockWallpaper,
        onProgress: (Float) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        val staged = RiftStorage.stagingFile(context, wallpaper.fileName)
        val ok = RiftDownload.toFile(wallpaper.url, staged) { done, total ->
            val t = if (total > 0) total else wallpaper.bytes
            if (t > 0) onProgress((done.toFloat() / t).coerceIn(0f, 1f))
        }
        if (!ok) { staged.delete(); return@withContext false }
        if (wallpaper.bytes > 0 && staged.length() != wallpaper.bytes) {
            Log.w(TAG, "Size mismatch for ${wallpaper.id}"); staged.delete(); return@withContext false
        }
        if (wallpaper.sha256.isNotBlank() && !RiftStorage.sha256(staged).equals(wallpaper.sha256, ignoreCase = true)) {
            Log.w(TAG, "sha256 mismatch for ${wallpaper.id}"); staged.delete(); return@withContext false
        }
        val stored = RiftStorage.commit(context, RiftStorage.Folder.LIVE_WALLPAPERS, wallpaper.fileName, staged)
        _revision.value++
        stored != null
    }

    /** Delete only the local GIF. IO. */
    suspend fun delete(context: Context, id: String): Boolean = withContext(Dispatchers.IO) {
        val removed = RiftStorage.delete(context, RiftStorage.Folder.LIVE_WALLPAPERS, "$id.gif")
        _revision.value++
        removed
    }
}

/** Display name of the stock wallpaper for a stored [HomeBackground.gifUri], or null. */
fun stockWallpaperLabelFor(gifUri: String?): String? {
    val id = StockWallpapers.idOf(gifUri) ?: return null
    return StockWallpapers.catalog.value.firstOrNull { it.id == id }?.label
        ?: id.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}
