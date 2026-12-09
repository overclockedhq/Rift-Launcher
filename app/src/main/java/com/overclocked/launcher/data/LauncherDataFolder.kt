package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

/**
 * The launcher's data folder (v0.1.8, item 8): a folder the user picks
 * (internal storage, SD card, ...) where launcher files live — scraped
 * artwork in an `artwork` subfolder, and anything else the launcher
 * stores later. Picked once in the setup wizard, changeable in
 * Settings. Existing installs have no folder picked and keep using the
 * legacy internal location (filesDir/artwork/), so already-scraped art
 * never moves or breaks.
 *
 * All access is through the framework DocumentsContract APIs — no new
 * dependency — on the persistable tree-URI permission taken when the
 * folder is picked (read + write).
 */
object LauncherDataFolder {
    private const val TAG = "LauncherDataFolder"

    /** The scraped-images subfolder inside the chosen folder. */
    const val ARTWORK_SUBFOLDER = "artwork"

    /** A display name for a picked folder URI (same as ROM folders show). */
    fun displayName(uriString: String?): String? =
        uriString?.let { RomScanner.folderDisplayName(it) }

    /** Create the launcher's subfolders inside the picked folder (idempotent). */
    fun ensureSubfolders(context: Context, treeUriString: String) {
        runCatching { findOrCreateDir(context, treeUriString, ARTWORK_SUBFOLDER) }
            .onFailure {
                Log.w(TAG, "Could not create subfolders in the data folder: ${it.message}")
            }
    }

    /**
     * The artwork subfolder inside the picked folder, creating it when
     * needed. Null when no folder is picked or the folder is no longer
     * reachable — callers fall back to the legacy internal location.
     */
    fun artworkDirUri(context: Context, treeUriString: String?): Uri? {
        if (treeUriString == null) return null
        return runCatching { findOrCreateDir(context, treeUriString, ARTWORK_SUBFOLDER) }
            .onFailure {
                // v0.2.0, bug 2: never fail silently again — a picked
                // folder that cannot be reached must show up in
                // logcat instead of silently falling back to the
                // internal cache while the folder stays empty.
                Log.w(TAG, "Artwork folder unreachable in the picked data folder: ${it.message}")
            }
            .getOrNull()
    }

    /**
     * Create (or replace) an image file inside a folder and return its
     * document URI, or null when it cannot be created. An existing file
     * with the same name is deleted first so one key always maps to
     * exactly one file.
     */
    fun createImageFile(
        context: Context,
        treeUriString: String,
        dirUri: Uri,
        fileName: String
    ): Uri? {
        return runCatching {
            val resolver = context.contentResolver
            val treeUri = Uri.parse(treeUriString)
            findChildUri(context, treeUri, DocumentsContract.getDocumentId(dirUri), fileName)
                ?.let { existing ->
                    runCatching { DocumentsContract.deleteDocument(resolver, existing) }
                }
            DocumentsContract.createDocument(resolver, dirUri, "image/jpeg", fileName)
        }.getOrNull()
    }

    /**
     * The child document URI of the document [parentDocumentId] under
     * [treeUri] whose display name is [name], if one exists.
     */
    fun findChildUri(
        context: Context,
        treeUri: Uri,
        parentDocumentId: String,
        name: String
    ): Uri? {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, parentDocumentId
        )
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null, null, null
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) {
                    return DocumentsContract.buildDocumentUriUsingTree(
                        treeUri, cursor.getString(idIndex)
                    )
                }
            }
        }
        return null
    }

    private fun findOrCreateDir(context: Context, treeUriString: String, name: String): Uri? {
        val treeUri = Uri.parse(treeUriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        findChildUri(context, treeUri, treeDocId, name)?.let { return it }
        // v0.2.0, bug 2 — ROOT CAUSE: createDocument takes a
        // DOCUMENT URI as the parent, and the raw tree URI is not
        // one. The stock provider resolves the parent with
        // getDocumentId, which throws IllegalArgumentException for a
        // bare `tree/<id>` URI — so creating the `artwork`
        // subfolder always failed, artworkDirUri() always returned
        // null, and every scrape silently fell back to the internal
        // cache while the picked folder stayed empty. Build the
        // tree-root DOCUMENT URI first (the same parent DocumentFile
        // uses) — that is a real document URI and works on every
        // provider.
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        return context.contentResolver.let { resolver ->
            DocumentsContract.createDocument(
                resolver, treeDocUri, DocumentsContract.Document.MIME_TYPE_DIR, name
            )
        }
    }
}
