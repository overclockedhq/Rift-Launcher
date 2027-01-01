package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 0.5.0: the "Rift Launcher" folder. Every type of file Rift downloads
 * or caches gets its own subfolder (see [Folder]), created on first
 * launch and reused forever after (never wiped, never recreated).
 *
 * Storage access is the SAME mechanism B73 already uses for the
 * launcher data folder: a Storage Access Framework tree the user
 * picks once (a persistable read/write grant, stored as
 * `data_folder_uri`). No new permission. When the picked folder is
 * itself named "Rift Launcher" it is used as-is; otherwise a
 * "Rift Launcher" folder is created inside it.
 *
 * When no folder is granted (declined, revoked, or not picked yet)
 * everything goes to app-private storage at
 * filesDir/Rift Launcher/<Folder>, so downloads always work. The
 * Data folder row in Settings grants access later.
 *
 * Writes always land in a private staging file first; the caller
 * verifies it (size / sha256) and [commit] moves it into the
 * folder (copy to `<name>.part`, then rename into place). Reads are
 * by the returned location string: a `content://` document URI or an
 * absolute file path, which ArtworkLoader, ExoPlayer, the GIF
 * decoder and the package installer all accept.
 *
 * Settings, tokens and DataStore stay private and never come here.
 * All functions do IO: call them off the main thread.
 */
object RiftStorage {
    private const val TAG = "RiftStorage"
    const val ROOT_NAME = "Rift Launcher"
    private const val STAGING = ".staging"

    enum class Folder(val dirName: String, val parent: Folder? = null, val hideFromGallery: Boolean = false) {
        DRIVERS("Drivers"),
        EMULATORS("Emulators"),
        // Image caches: a .nomedia marker keeps MediaStore from indexing
        // cached art (achievement badges, box art, avatars) into the
        // device gallery. Files stay visible in a file manager.
        LIVE_WALLPAPERS("Live Wallpapers", hideFromGallery = true),
        STEAMGRIDDB("SteamGridDB", hideFromGallery = true),
        SCREENSCRAPER("ScreenScraperDB", hideFromGallery = true),
        /** B76: box spines (ScreenScraper box-2D-side), a subfolder of ScreenScraperDB. */
        SCREENSCRAPER_SPINES("Spines", SCREENSCRAPER, hideFromGallery = true),
        /** Other metadata sources (Wikipedia, HowLongToBeat, TheGamesDB, MobyGames, IGDB, EmuMovies). */
        METADATA("Metadata", hideFromGallery = true),
        RETROACHIEVEMENTS("RetroAchievements", hideFromGallery = true),
        STEAM("Steam", hideFromGallery = true),
        UPDATES("Updates"),
        /** Rift Radio tracks (downloaded on first use; visible so users can delete them). */
        RADIO("Radio"),
    }

    /** The granted SAF tree (the B73 data folder), or null for private storage. Set by MainActivity. */
    @Volatile var treeUri: String? = null
        set(value) {
            if (field != value) { dirCache.clear(); listCache.clear() }
            field = value
        }

    private val dirCache = ConcurrentHashMap<String, Uri>()
    private val listCache = ConcurrentHashMap<Folder, MutableMap<String, Uri>>()

    /** True when files go to the shared Rift Launcher folder (not private storage). */
    val isShared: Boolean get() = treeUri != null

    fun privateDir(context: Context, folder: Folder): File =
        File(folder.parent?.let { privateDir(context, it) } ?: File(context.filesDir, ROOT_NAME), folder.dirName).apply { mkdirs() }

    /** Cache key / display path of a folder ("ScreenScraperDB/Spines"). */
    private fun pathOf(folder: Folder): String = folder.parent?.let { pathOf(it) + "/" } .orEmpty() + folder.dirName

    /** A fresh private staging file for a download in progress. */
    fun stagingFile(context: Context, name: String): File {
        val dir = File(File(context.filesDir, ROOT_NAME), STAGING).apply { mkdirs() }
        return File(dir, "${System.nanoTime()}-${safeName(name)}.tmp")
    }

    fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120)

    /** A short stable hash for cache file names (urls, ids). */
    fun hashName(key: String): String =
        MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)

    fun sha256(file: File): String = file.inputStream().use { input ->
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) { val r = input.read(buf); if (r < 0) break; md.update(buf, 0, r) }
        md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Create the Rift Launcher folder and every subfolder (idempotent:
     * existing folders are found and reused). The private mirror is
     * always created too, as the fallback. Returns true when the
     * shared folder is reachable.
     */
    fun ensureAll(context: Context): Boolean {
        Folder.entries.forEach { folder ->
            val dir = privateDir(context, folder)
            if (folder.hideFromGallery) runCatching { File(dir, NOMEDIA).takeIf { !it.exists() }?.createNewFile() }
        }
        if (treeUri == null) return false
        return Folder.entries.all { folder ->
            sharedDir(context, folder) != null && (!folder.hideFromGallery || ensureNomediaShared(context, folder))
        }
    }

    private const val NOMEDIA = ".nomedia"

    /** Drop a .nomedia marker in a shared image-cache folder (once). */
    private fun ensureNomediaShared(context: Context, folder: Folder): Boolean {
        val list = listing(context, folder) ?: return false
        if (list.containsKey(NOMEDIA)) return true
        val dir = sharedDir(context, folder) ?: return false
        val created = runCatching {
            DocumentsContract.createDocument(
                context.contentResolver, dir, "application/octet-stream", NOMEDIA
            )
        }.getOrNull() ?: return false
        list[NOMEDIA] = created
        return true
    }

    // ---- SAF side ----

    private fun rootDir(context: Context): Uri? {
        val tree = treeUri ?: return null
        dirCache[ROOT_NAME]?.let { return it }
        return runCatching {
            val t = Uri.parse(tree)
            val treeDocId = DocumentsContract.getTreeDocumentId(t)
            val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(t, treeDocId)
            // The picked folder IS "Rift Launcher": use it directly.
            val pickedName = RomScanner.folderDisplayName(tree)
            val root = if (pickedName == ROOT_NAME || pickedName?.endsWith("/$ROOT_NAME") == true) treeDocUri
            else LauncherDataFolder.findChildUri(context, t, treeDocId, ROOT_NAME)
                ?: DocumentsContract.createDocument(
                    context.contentResolver, treeDocUri, DocumentsContract.Document.MIME_TYPE_DIR, ROOT_NAME
                )
            root
        }.onFailure { Log.w(TAG, "Rift Launcher folder unreachable: ${it.message}") }
            .getOrNull()?.also { dirCache[ROOT_NAME] = it }
    }

    private fun sharedDir(context: Context, folder: Folder): Uri? {
        val key = pathOf(folder)
        dirCache[key]?.let { return it }
        val tree = treeUri ?: return null
        val root = (folder.parent?.let { sharedDir(context, it) } ?: rootDir(context)) ?: return null
        return runCatching {
            val t = Uri.parse(tree)
            LauncherDataFolder.findChildUri(context, t, DocumentsContract.getDocumentId(root), folder.dirName)
                ?: DocumentsContract.createDocument(
                    context.contentResolver, root, DocumentsContract.Document.MIME_TYPE_DIR, folder.dirName
                )
        }.onFailure { Log.w(TAG, "$key folder unreachable: ${it.message}") }
            .getOrNull()?.also { dirCache[key] = it }
    }

    /** Name -> document URI for one shared folder, listed once and kept in sync by our own writes. */
    private fun listing(context: Context, folder: Folder): MutableMap<String, Uri>? {
        listCache[folder]?.let { return it }
        val tree = treeUri ?: return null
        val dir = sharedDir(context, folder) ?: return null
        val out = ConcurrentHashMap<String, Uri>()
        runCatching {
            val t = Uri.parse(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(t, DocumentsContract.getDocumentId(dir))
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    out[c.getString(1)] = DocumentsContract.buildDocumentUriUsingTree(t, c.getString(0))
                }
            }
        }.onFailure { return null }
        listCache[folder] = out
        return out
    }

    private fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        "gif" -> "image/gif"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "ogg" -> "audio/ogg"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

    // ---- Public API ----

    /**
     * Move a verified staging file into [folder] as [name], replacing
     * any existing file of that name. Returns the location (content
     * URI string or absolute path), or null if even the private
     * fallback failed. The staging file is always removed.
     */
    fun commit(context: Context, folder: Folder, name: String, staged: File): String? {
        val fileName = safeName(name)
        try {
            if (treeUri != null) {
                if (folder.hideFromGallery) runCatching { ensureNomediaShared(context, folder) }
                val shared = runCatching { commitShared(context, folder, fileName, staged) }
                    .onFailure { Log.w(TAG, "Shared write failed, using private storage: ${it.message}") }
                    .getOrNull()
                if (shared != null) {
                    // One copy only: drop a stale private duplicate.
                    File(privateDir(context, folder), fileName).delete()
                    return shared.toString()
                }
            }
            val target = File(privateDir(context, folder), fileName)
            if (target.exists()) target.delete()
            if (!staged.renameTo(target)) {
                staged.copyTo(target, overwrite = true)
            }
            return target.absolutePath
        } finally {
            staged.delete()
        }
    }

    private fun commitShared(context: Context, folder: Folder, fileName: String, staged: File): Uri? {
        val dir = sharedDir(context, folder) ?: return null
        val resolver = context.contentResolver
        val list = listing(context, folder)
        // Write to "<name>.part", then rename into place, so a reader
        // never sees a half-written file under the real name.
        val partName = "$fileName.part"
        list?.remove(partName)?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
        val part = DocumentsContract.createDocument(resolver, dir, "application/octet-stream", partName) ?: return null
        val ok = resolver.openOutputStream(part, "wt")?.use { out -> staged.inputStream().use { it.copyTo(out, 64 * 1024) }; true } ?: false
        if (!ok) { runCatching { DocumentsContract.deleteDocument(resolver, part) }; return null }
        list?.remove(fileName)?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
        val renamed = runCatching { DocumentsContract.renameDocument(resolver, part, fileName) }.getOrNull() ?: part
        list?.put(fileName, renamed)
        return renamed
    }

    /** Where [name] lives in [folder] (shared first, then private), or null if not stored. */
    fun find(context: Context, folder: Folder, name: String): String? {
        val fileName = safeName(name)
        if (treeUri != null) listing(context, folder)?.get(fileName)?.let { return it.toString() }
        val f = File(privateDir(context, folder), fileName)
        return if (f.exists() && f.length() > 0) f.absolutePath else null
    }

    fun exists(context: Context, folder: Folder, name: String): Boolean = find(context, folder, name) != null

    /** Delete [name] from [folder] in both locations. True when something was removed. */
    fun delete(context: Context, folder: Folder, name: String): Boolean {
        val fileName = safeName(name)
        var removed = false
        if (treeUri != null) {
            listing(context, folder)?.remove(fileName)?.let { uri ->
                removed = runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
            }
        }
        val f = File(privateDir(context, folder), fileName)
        if (f.exists()) removed = f.delete() || removed
        return removed
    }

    /** Open a stored location (content URI or path) for reading. */
    fun openInput(context: Context, location: String): InputStream? = runCatching {
        if (location.startsWith("content://")) context.contentResolver.openInputStream(Uri.parse(location))
        else File(location).takeIf { it.exists() }?.inputStream()
    }.getOrNull()

    /** File names stored in [folder] (shared and private). IO. */
    fun list(context: Context, folder: Folder): List<String> {
        val names = mutableSetOf<String>()
        if (treeUri != null) listing(context, folder)?.keys?.let { names += it }
        privateDir(context, folder).list()?.let { names += it }
        return names.filterNot { it.endsWith(".part") || it == NOMEDIA }
    }

    /** Size in bytes of a stored location, or -1. */
    fun size(context: Context, location: String): Long = runCatching {
        if (location.startsWith("content://")) {
            context.contentResolver.query(Uri.parse(location), arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getLong(0) else -1L } ?: -1L
        } else File(location).length()
    }.getOrDefault(-1L)

    /** Which folder a remote URL's content belongs in (by host). */
    fun folderForUrl(url: String): Folder {
        val host = runCatching { Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")
        return when {
            "screenscraper" in host -> Folder.SCREENSCRAPER
            "steamgriddb" in host -> Folder.STEAMGRIDDB
            "steamstatic" in host || "steampowered" in host || "steamcommunity" in host || "steamusercontent" in host -> Folder.STEAM
            "retroachievements" in host -> Folder.RETROACHIEVEMENTS
            else -> Folder.METADATA
        }
    }

    /** A Uri for a stored location, for players and intents. */
    fun uriOf(location: String): Uri =
        if (location.startsWith("content://") || location.startsWith("file://")) Uri.parse(location)
        else Uri.fromFile(File(location))

    /** Forget cached listings (after the folder changes). */
    fun invalidate() { dirCache.clear(); listCache.clear() }
}
