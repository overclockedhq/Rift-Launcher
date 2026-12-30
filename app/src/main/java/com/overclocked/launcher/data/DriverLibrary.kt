package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

/**
 * GPU driver packages Rift already downloaded, plus an optional
 * user-linked folder of drivers downloaded outside Rift. Read-only.
 */
object DriverLibrary {
    data class DriverPackage(
        val id: String,
        val label: String,
        val version: String?,
        val source: String,
        val fileName: String,
    )

    fun riftDownloads(context: Context): List<DriverPackage> {
        val names = runCatching { RiftStorage.list(context, RiftStorage.Folder.DRIVERS) }.getOrDefault(emptyList())
        return names.filter { it.endsWith(".zip", true) }.map { name ->
            val loc = RiftStorage.find(context, RiftStorage.Folder.DRIVERS, name)
            val meta = loc?.let { readMeta(context, it) }
            packageFrom(name, meta, "rift")
        }.sortedByDescending { it.fileName }
    }

    fun customFolder(context: Context, treeUri: String?): List<DriverPackage> {
        if (treeUri.isNullOrBlank()) return emptyList()
        return runCatching { scanTree(context, Uri.parse(treeUri)) }.getOrDefault(emptyList())
    }

    fun all(context: Context, customTree: String? = null): List<DriverPackage> {
        val seen = linkedSetOf<String>()
        val out = mutableListOf<DriverPackage>()
        val linked = DriverFolders.linkedUris(context).ifEmpty { listOfNotNull(customTree) }
        val extras = linked.flatMap { customFolder(context, it) }
        for (pkg in riftDownloads(context) + extras) {
            val key = pkg.label.lowercase()
            if (seen.add(key)) out += pkg
        }
        return out
    }

    fun mostRecentRift(context: Context): DriverPackage? = riftDownloads(context).firstOrNull()

    fun parseMetaJson(text: String, fallbackName: String): Pair<String, String?> {
        val obj = runCatching { JSONObject(text) }.getOrNull()
        val name = obj?.optString("name")?.takeIf { it.isNotBlank() } ?: fallbackName
        val version = obj?.optString("driverVersion")?.takeIf { it.isNotBlank() }
            ?: obj?.optString("packageVersion")?.takeIf { it.isNotBlank() }
            ?: EmulatorSettingsParse.driverVersion(name)
        return name to version
    }

    fun labelFor(name: String, version: String?): String =
        if (version.isNullOrBlank() || name.contains(version, ignoreCase = true)) name
        else "$name $version"

    private fun packageFrom(fileName: String, meta: Pair<String, String?>?, source: String): DriverPackage {
        val fallback = fileName.removeSuffix(".zip").removeSuffix(".ZIP")
        val name = meta?.first ?: fallback
        val version = meta?.second ?: EmulatorSettingsParse.driverVersion(fallback)
        return DriverPackage(
            id = "$source:$fileName",
            label = labelFor(name, version).take(200),
            version = version,
            source = source,
            fileName = fileName,
        )
    }

    private fun readMeta(context: Context, location: String): Pair<String, String?>? {
        val stream = RiftStorage.openInput(context, location) ?: return null
        return stream.use { readMetaFromZip(it, location.substringAfterLast('/')) }
    }

    private fun scanTree(context: Context, tree: Uri): List<DriverPackage> {
        val docId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val out = mutableListOf<DriverPackage>()
        context.contentResolver.query(
            children,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val name = c.getString(nameIdx) ?: continue
                val id = c.getString(idIdx) ?: continue
                val mime = c.getString(mimeIdx).orEmpty()
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                when {
                    name.endsWith(".zip", true) -> {
                        val meta = context.contentResolver.openInputStream(uri)?.use { readMetaFromZip(it, name) }
                        out += packageFrom(name, meta, "folder")
                    }
                    mime == DocumentsContract.Document.MIME_TYPE_DIR -> {
                        val metaText = CompatConfigAccess.readTreeFile(context, tree.toString(), "$name/meta.json")
                        if (metaText != null) {
                            val meta = parseMetaJson(metaText, name)
                            out += DriverPackage("folder:$name", labelFor(meta.first, meta.second), meta.second, "folder", name)
                        }
                    }
                }
            }
        }
        return out
    }

    private fun readMetaFromZip(stream: java.io.InputStream, fallback: String): Pair<String, String?>? {
        ZipInputStream(stream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name.replace('\\', '/').substringAfterLast('/')
                if (!entry.isDirectory && entryName.equals("meta.json", true)) {
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    return parseMetaJson(text, fallback.removeSuffix(".zip"))
                }
                entry = zip.nextEntry
            }
        }
        return null
    }
}
