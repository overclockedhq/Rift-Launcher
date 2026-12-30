package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

/**
 * Read-only config access. Shared folders use a persisted SAF grant
 * or a world-readable path. Android/data is read only through the
 * existing root bridge, and only when Device access is already on.
 */
object CompatConfigAccess {
    private val SAFE_PATH = Regex("^/(?:storage/emulated/0|sdcard)/Android/data/[A-Za-z0-9._]+/files/[A-Za-z0-9._+/-]+$")
    private val SAFE_SHARED = Regex("^/(?:storage/emulated/0|sdcard)/[A-Za-z0-9._+/-]+$")

    fun isAllowlistedAndroidData(path: String): Boolean =
        SAFE_PATH.matches(path) && ".." !in path && path.none { it in "\"'`$;&|<>\\\n\r" }

    fun readSharedFile(path: String): String? {
        if (!SAFE_SHARED.matches(path) || ".." in path) return null
        return runCatching { File(path).takeIf { it.isFile && it.canRead() }?.readText() }.getOrNull()
    }

    fun readAndroidData(path: String, deviceAccessEnabled: Boolean): String? {
        if (!deviceAccessEnabled || !isAllowlistedAndroidData(path)) return null
        val quoted = "'$path'"
        val cmd = "cat -- $quoted"
        val out = rootCat(cmd) ?: return null
        return out.takeIf { it.isNotBlank() && !it.contains("No such file") && !it.startsWith("cat:") }
    }

    fun readTreeFile(context: Context, treeUri: String, relative: String): String? {
        if (relative.contains("..") || relative.startsWith("/")) return null
        return runCatching {
            val tree = Uri.parse(treeUri)
            val docId = DocumentsContract.getTreeDocumentId(tree)
            var current = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
            for (part in relative.split('/').filter { it.isNotBlank() }) {
                current = child(context, tree, current, part) ?: return null
            }
            context.contentResolver.openInputStream(current)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }

    private fun child(context: Context, tree: Uri, parent: Uri, name: String): Uri? {
        val parentId = DocumentsContract.getDocumentId(parent)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (c.moveToNext()) {
                if (c.getString(nameIdx) == name) {
                    return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(idIdx))
                }
            }
        }
        return null
    }

    private fun rootCat(command: String): String? {
        if (!command.startsWith("cat -- '") || !command.endsWith("'")) return null
        val path = command.removePrefix("cat -- '").removeSuffix("'")
        if (!isAllowlistedAndroidData(path)) return null
        return when (EnhancedAccess.currentRoute() ?: runCatching {
            kotlinx.coroutines.runBlocking { EnhancedAccess.probe() }
        }.getOrNull()) {
            EnhancedAccess.Route.PSERVER -> pserver(command)
            EnhancedAccess.Route.XSU -> xsu(command)
            null -> pserver(command) ?: xsu(command)
        }
    }

    private fun pserver(command: String): String? = runCatching {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val binder = serviceManager.getMethod("getService", String::class.java)
            .invoke(null, "PServerBinder") as? android.os.IBinder ?: return null
        val data = android.os.Parcel.obtain()
        val reply = android.os.Parcel.obtain()
        try {
            data.writeStringArray(arrayOf(command, "1"))
            if (!binder.transact(0, data, reply, 0)) return null
            reply.createByteArray()?.toString(Charsets.UTF_8)
        } finally {
            data.recycle(); reply.recycle()
        }
    }.getOrNull()

    private fun xsu(command: String): String? = runCatching {
        val process = ProcessBuilder("/product/bin/xsu", "-c", command).redirectErrorStream(true).start()
        val out = process.inputStream.bufferedReader().readText()
        process.waitFor()
        out
    }.getOrNull()
}
