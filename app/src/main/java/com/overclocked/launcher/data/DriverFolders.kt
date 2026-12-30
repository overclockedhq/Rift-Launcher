package com.overclocked.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Linked GPU driver folders and the download destination.
 * Default destination stays Rift's own Drivers folder. Linked folders
 * are read-only until the user explicitly chooses one as the save location.
 * Unlinking only changes settings. Existing files are never moved,
 * overwritten, or deleted.
 */
object DriverFolders {
    private const val PREFS = "compat_reports"
    private const val KEY_FOLDERS = "driver_folders_json"
    private const val KEY_LEGACY = "custom_driver_tree"
    private const val KEY_DEST = "driver_download_dest"

    data class LinkedFolder(
        val uri: String,
        val writable: Boolean,
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun defaultLocationLabel(context: Context): String {
        val tree = RiftStorage.treeUri
        if (!tree.isNullOrBlank()) {
            val name = RomScanner.folderDisplayName(tree)
            return if (name == RiftStorage.ROOT_NAME || name.endsWith("/${RiftStorage.ROOT_NAME}")) {
                "$name/Drivers"
            } else {
                "$name/Rift Launcher/Drivers"
            }
        }
        return "App storage/Rift Launcher/Drivers"
    }

    fun linked(context: Context): List<LinkedFolder> {
        migrateLegacy(context)
        val raw = prefs(context).getString(KEY_FOLDERS, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val out = mutableListOf<LinkedFolder>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val uri = obj.optString("uri")
            if (uri.isNotBlank()) out += LinkedFolder(uri, obj.optBoolean("writable", false))
        }
        return out
    }

    fun linkedUris(context: Context): List<String> = linked(context).map { it.uri }

    fun addLinked(context: Context, uri: String, writable: Boolean = false) {
        val next = linked(context).filterNot { it.uri == uri } + LinkedFolder(uri, writable)
        save(context, next)
        CompatReportStore.setCustomDriverTree(context, next.firstOrNull()?.uri)
    }

    fun unlink(context: Context, uri: String) {
        val next = linked(context).filterNot { it.uri == uri }
        save(context, next)
        CompatReportStore.setCustomDriverTree(context, next.firstOrNull()?.uri)
        if (downloadDest(context) == uri) setDownloadDest(context, null)
    }

    /** Null means the default Rift Drivers folder. */
    fun downloadDest(context: Context): String? =
        prefs(context).getString(KEY_DEST, null)?.takeIf { it.isNotBlank() }

    fun setDownloadDest(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_DEST, uri).apply()
    }

    fun markWritable(context: Context, uri: String, writable: Boolean) {
        save(context, linked(context).map { if (it.uri == uri) it.copy(writable = writable) else it })
    }

    fun takeRead(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun takeWrite(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        canWrite(context, uri.toString())
    }.getOrDefault(false)

    fun canWrite(context: Context, uriString: String): Boolean {
        val uri = Uri.parse(uriString)
        val held = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        if (!held) return false
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, docId)
            context.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun folderLabel(uri: String): String = RomScanner.folderDisplayName(uri)

    /**
     * Save a finished download. Returns the stored name, or null if even
     * the default folder failed. [fellBack] is true when the chosen linked
     * folder could not be used.
     */
    fun commitDownload(context: Context, staged: File, fileName: String): Pair<String?, Boolean> {
        val dest = downloadDest(context)
        if (dest != null) {
            val saved = runCatching { commitLinked(context, dest, staged, fileName) }.getOrNull()
            if (saved != null) return saved to false
            val fallback = RiftStorage.commit(context, RiftStorage.Folder.DRIVERS, fileName, staged)
            return fallback to true
        }
        return RiftStorage.commit(context, RiftStorage.Folder.DRIVERS, fileName, staged) to false
    }

    fun downloadedInLinked(context: Context, assetName: String): Boolean {
        if (assetName.isBlank()) return false
        return linkedUris(context).any { tree -> childExists(context, tree, assetName) }
    }

    private fun commitLinked(context: Context, treeUri: String, staged: File, fileName: String): String? {
        if (!canWrite(context, treeUri)) return null
        val tree = Uri.parse(treeUri)
        val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val unique = uniqueName(context, treeUri, fileName)
        val created = DocumentsContract.createDocument(
            context.contentResolver, dir, "application/zip", unique
        ) ?: return null
        val ok = context.contentResolver.openOutputStream(created, "w")?.use { out ->
            staged.inputStream().use { it.copyTo(out, 64 * 1024) }
            true
        } ?: false
        if (!ok) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, created) }
            return null
        }
        staged.delete()
        return unique
    }

    private fun uniqueName(context: Context, treeUri: String, fileName: String): String {
        if (!childExists(context, treeUri, fileName)) return fileName
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var n = 2
        while (n < 100) {
            val candidate = if (ext.isBlank()) "$base ($n)" else "$base ($n).$ext"
            if (!childExists(context, treeUri, candidate)) return candidate
            n++
        }
        return "$base (${System.currentTimeMillis()}).$ext"
    }

    private fun childExists(context: Context, treeUri: String, name: String): Boolean {
        return runCatching {
            val tree = Uri.parse(treeUri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) if (c.getString(0) == name) return true
                false
            } ?: false
        }.getOrDefault(false)
    }

    private fun migrateLegacy(context: Context) {
        val legacy = prefs(context).getString(KEY_LEGACY, null) ?: return
        if (legacy.isBlank()) return
        val raw = prefs(context).getString(KEY_FOLDERS, null)
        if (!raw.isNullOrBlank() && raw != "[]") return
        save(context, listOf(LinkedFolder(legacy, false)))
    }

    private fun save(context: Context, folders: List<LinkedFolder>) {
        val arr = JSONArray()
        folders.forEach { arr.put(JSONObject().put("uri", it.uri).put("writable", it.writable)) }
        prefs(context).edit().putString(KEY_FOLDERS, arr.toString()).apply()
    }
}
