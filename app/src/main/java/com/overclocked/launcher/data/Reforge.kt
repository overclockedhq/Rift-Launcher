package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONObject
import java.io.File
import java.net.URL

data class ReforgeEntry(
    val id: String,
    val title: String,
    val project: String,
    val console: String,
    val version: String,
    val category: String,
    val downloadUrl: String,
    val downloadKind: String,
    val sizeBytes: Long,
    val releaseUrl: String,
    val sourceRepo: String,
    val article: String,
    val art: String,
    /** Official front-box width/height from the catalog (`box.aspect`). */
    val boxAspect: Float,
    val notes: String,
    val guideVersion: String,
    val guideFiles: String,
    val setupSteps: List<String>,
    val ownCopySource: String,
    val tags: List<String>,
)

object ReforgeCatalog {
    const val URL = "https://overclockedhq.com/recomps-hub.json"

    fun load(ctx: Context): List<ReforgeEntry> {
        val cache = File(ctx.cacheDir, "reforge.json")
        val text = try {
            URL(URL).readText().also { cache.writeText(it) }
        } catch (e: Exception) {
            if (cache.exists()) cache.readText() else return emptyList()
        }
        val arr = JSONObject(text).optJSONArray("recomps") ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val d = o.optJSONObject("download")
            val g = o.optJSONObject("guide")
            val own = o.optJSONObject("own_copy")
            val box = o.optJSONObject("box")
            val steps = g?.optJSONArray("setup_steps")
            val tags = o.optJSONArray("tags")
            ReforgeEntry(
                id = o.optString("id"),
                title = o.optString("title"),
                project = o.optString("project"),
                console = o.optString("console"),
                version = o.optString("version"),
                category = o.optString("category", "recomp"),
                downloadUrl = d?.optString("url") ?: "",
                downloadKind = d?.optString("kind") ?: "",
                sizeBytes = d?.optLong("size_bytes") ?: 0,
                releaseUrl = d?.optString("release_url") ?: "",
                sourceRepo = o.optString("source_repo"),
                article = o.optString("article"),
                art = box?.optString("art")?.takeIf { it.isNotBlank() } ?: o.optString("art"),
                boxAspect = box?.optDouble("aspect", 0.0)?.toFloat()?.takeIf { it > 0.2f }
                    ?: fallbackAspect(o.optString("console")),
                notes = o.optString("notes"),
                guideVersion = g?.optString("required_version") ?: "",
                guideFiles = g?.optString("required_files") ?: "",
                setupSteps = if (steps == null) emptyList() else List(steps.length()) { steps.optString(it) },
                ownCopySource = own?.optString("source") ?: "",
                tags = if (tags == null) emptyList() else List(tags.length()) { tags.optString(it) },
            )
        }
    }

    /** Real packaging proportions (w/h) when a catalog row lacks box.aspect. */
    fun fallbackAspect(console: String): Float = when (console) {
        "GBA", "Game Boy", "GBC" -> 1.08f
        "N64", "SNES", "Genesis" -> 1.35f
        "PS1", "Saturn" -> 1.02f
        "DS", "3DS", "Nintendo DS" -> 1.12f
        "Switch" -> 0.62f
        "PSP" -> 0.58f
        "GameCube", "Wii", "Wii U", "PS2", "PS3", "Xbox", "Xbox 360", "Original Xbox" -> 0.71f
        else -> 0.72f
    }

    private fun normalize(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    fun detect(entries: List<ReforgeEntry>, fileNames: List<String>): Set<String> {
        val names = fileNames.map { normalize(it.substringBeforeLast('.')) }
        if (names.isEmpty()) return emptySet()
        return entries.filter { e ->
            val title = normalize(e.title.substringBefore(":"))
            title.length >= 4 && names.any { it == title || it.startsWith("$title ") || it.contains(" $title ") }
        }.map { it.id }.toSet()
    }
}

/**
 * Real SAF scan of granted folder trees. Bounded (depth/file caps,
 * per-root failure reporting) so it always resolves — never stuck
 * on "Scanning…" like the old stub.
 */
object ReforgeScan {
    data class Result(
        val fileNames: List<String>,
        val rootsScanned: Int,
        val rootsFailed: Int,
        val truncated: Boolean,
    )

    private const val MAX_DEPTH = 6
    private const val MAX_FILES = 20_000

    fun scan(ctx: Context, rootUris: List<String>, onProgress: (Int) -> Unit = {}): Result {
        val names = ArrayList<String>()
        var scanned = 0
        var failed = 0
        var truncated = false
        val cr = ctx.contentResolver
        for (raw in rootUris.distinct()) {
            if (raw.isBlank()) continue
            val treeUri = runCatching { Uri.parse(raw) }.getOrNull()
            val rootDocId = treeUri?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
            if (treeUri == null || rootDocId == null) { failed++; continue }
            // Verify root readable via query
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val readable = runCatching {
                cr.query(rootUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } ?: false
            }.getOrDefault(false)
            if (!readable) { failed++; continue }
            scanned++
            val stack = ArrayDeque<Pair<String, Int>>()
            stack.addLast(rootDocId to 0)
            while (stack.isNotEmpty()) {
                if (names.size >= MAX_FILES) { truncated = true; break }
                val (docId, depth) = stack.removeLast()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                runCatching {
                    cr.query(childrenUri, arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ), null, null, null)?.use { c ->
                        while (c.moveToNext()) {
                            if (names.size >= MAX_FILES) { truncated = true; break }
                            val childId = c.getString(0) ?: continue
                            val name = c.getString(1)
                            val mime = c.getString(2)
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (depth < MAX_DEPTH) stack.addLast(childId to depth + 1)
                            } else if (name != null) {
                                names.add(name)
                                if (names.size % 250 == 0) onProgress(names.size)
                            }
                        }
                    }
                }
            }
        }
        onProgress(names.size)
        return Result(names, scanned, failed, truncated)
    }
}
