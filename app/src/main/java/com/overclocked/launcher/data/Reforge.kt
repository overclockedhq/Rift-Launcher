package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.text.Normalizer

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
    val updated: String = "",
)

object ReforgeCatalog {
    const val URL = "https://overclockedhq.com/recomps-hub.json"
    var checked: String = ""
        private set

    fun load(ctx: Context): List<ReforgeEntry> {
        val cache = File(ctx.cacheDir, "reforge.json")
        val text = try {
            URL(URL).readText().also { cache.writeText(it) }
        } catch (e: Exception) {
            if (cache.exists()) cache.readText() else return emptyList()
        }
        return parse(text)
    }

    fun parse(text: String): List<ReforgeEntry> {
        val root = JSONObject(text)
        checked = root.optString("checked")
        val arr = root.optJSONArray("recomps") ?: return emptyList()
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
                updated = o.optString("updated"),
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

    // ---- Ownership detection -------------------------------------------
    // Conservative by design (Jan 1 false positives: any Zelda file
    // claimed A Link Between Worlds because matching truncated titles
    // at ":"). A match now needs BOTH:
    //   1. the FULL title (subtitle included; never the franchise/main
    //      title alone) as an exact contiguous token sequence in the
    //      file name or an ancestor folder, not followed by a sequel /
    //      edition marker the catalog title doesn't have, and
    //   2. console evidence: a console-specific extension, or a
    //      generic disc/archive extension inside a folder naming that
    //      console. Extracted installs count via their title folder
    //      plus a game file/marker inside it (default.xex, .exe, ...).
    // [fileNames] values are relative paths ("3DS/<name>.3ds") from
    // ReforgeScan, root folder name included.

    private val romanToDigit = mapOf(
        "ii" to "2", "iii" to "3", "iv" to "4", "vi" to "6", "vii" to "7",
        "viii" to "8", "ix" to "9", "xi" to "11", "xii" to "12",
        "xiii" to "13", "xiv" to "14", "xv" to "15",
    )

    private fun tokens(s: String): List<String> {
        val folded = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace("&", " and ")
            .replace("'", "")
        return folded.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
            .map { romanToDigit[it] ?: it }
    }

    /** Exact contiguous occurrence, rejecting sequel/edition tails. */
    private fun containsExact(hay: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || needle.size > hay.size) return false
        val tails = setOf(
            "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13",
            "remake", "remastered", "ultimate", "complete", "definitive",
            "special", "goty", "hd", "dx", "plus",
        )
        for (i in 0..hay.size - needle.size) {
            if (hay.subList(i, i + needle.size) != needle) continue
            val next = hay.getOrNull(i + needle.size)
            // "Breath of Fire IV" / "Devil May Cry 4" / "... Remake" is a
            // different game than the catalog title that just matched.
            if (next != null && next in tails && next != needle.lastOrNull()) continue
            return true
        }
        return false
    }

    private fun titleAliases(title: String): List<List<String>> {
        // Drop catalog qualifiers: "(Zelda 64: Recompiled)", "(DS)".
        val clean = title.replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ").trim()
        val variants = LinkedHashSet<String>()
        variants += clean
        // Distinctive subtitle alone ("Ocarina of Time.z64",
        // "A Link Between Worlds.3ds") — never the main title alone,
        // which is what claimed every Zelda for every Zelda entry.
        val subtitle = clean.substringAfter(":", "").trim()
        if (tokens(subtitle).size >= 2) variants += subtitle
        // Bundles ("Pikmin + Pikmin 2"): either side, if substantial.
        if ("+" in clean) clean.split("+").forEach { side ->
            val t = side.trim()
            if (tokens(t).size >= 2 || t.length >= 5) variants += t
        }
        return variants.map { v ->
            val t = tokens(v)
            if (t.firstOrNull() == "the") t.drop(1) else t
        }.filter { it.isNotEmpty() }.distinct()
    }

    private fun consoleKey(console: String): String =
        console.lowercase().replace(Regex("[^a-z0-9]"), "")
            .let { if (it == "ds") "nintendods" else if (it == "xbox") "originalxbox" else it }

    /** Extensions that by themselves identify the console. */
    private val specificExt: Map<String, Set<String>> = mapOf(
        "gba" to setOf("gba"),
        "gbc" to setOf("gbc"),
        "gameboy" to setOf("gb"),
        "snes" to setOf("sfc", "smc"),
        "genesis" to setOf("md", "gen", "smd"),
        "n64" to setOf("z64", "n64", "v64"),
        "nintendods" to setOf("nds"),
        "3ds" to setOf("3ds", "cci", "cia"),
        "switch" to setOf("xci", "nsp", "nsz", "xcz"),
        "psp" to setOf("cso"),
        "gamecube" to setOf("gcm"),
        "wii" to setOf("wbfs"),
        "wiiu" to setOf("wua", "wux", "rpx"),
        "originalxbox" to setOf("xiso", "xbe"),
        "xbox360" to setOf("xex"),
        "pc" to setOf("exe"),
        "ios" to setOf("ipa"),
    )

    /** Disc/archive extensions shared across consoles: folder must agree. */
    private val genericExt = setOf(
        "iso", "chd", "cue", "bin", "img", "mdf", "nrg", "rvz", "ciso",
        "wia", "gcz", "zip", "7z", "rar", "gz", "pkg", "pbp", "god",
        // APKs: a downloaded recomp APK must not claim the base game.
        "apk", "apks", "xapk",
    )

    private val folderAliases: Map<String, Set<String>> = mapOf(
        "gba" to setOf("gba", "game boy advance"),
        "gbc" to setOf("gbc", "game boy color"),
        "gameboy" to setOf("gb", "game boy"),
        "snes" to setOf("snes", "super nintendo"),
        "genesis" to setOf("genesis", "mega drive", "megadrive", "md"),
        "n64" to setOf("n64", "nintendo 64"),
        "nintendods" to setOf("ds", "nds", "nintendo ds"),
        "3ds" to setOf("3ds", "nintendo 3ds", "n3ds"),
        "switch" to setOf("switch", "nsw", "nintendo switch"),
        "ps1" to setOf("ps1", "psx", "playstation", "playstation 1"),
        "ps2" to setOf("ps2", "playstation 2"),
        "ps3" to setOf("ps3", "playstation 3"),
        "psp" to setOf("psp", "playstation portable"),
        "gamecube" to setOf("gamecube", "game cube", "gc", "ngc"),
        "wii" to setOf("wii", "nintendo wii"),
        "wiiu" to setOf("wiiu", "wii u", "nintendo wii u"),
        // Plain "xbox" is ambiguous with 360 for generic images.
        "originalxbox" to setOf("original xbox", "og xbox", "xbox original"),
        "xbox360" to setOf("xbox 360", "x360", "360"),
        "pc" to setOf("pc", "windows", "steam", "steamapps", "gog"),
        "saturn" to setOf("saturn", "sega saturn"),
        "ios" to setOf("ios"),
        "android" to setOf("android"),
    )

    private data class Candidate(
        val ext: String,
        val stemTokens: List<String>,
        val folderTokenLists: List<List<String>>,
        val folderNames: List<String>,
    )

    private fun parseCandidate(path: String): Candidate {
        val segments = path.split('/').filter { it.isNotBlank() }
        val file = segments.lastOrNull() ?: ""
        val dot = file.lastIndexOf('.')
        val ext = if (dot > 0) file.substring(dot + 1).lowercase() else ""
        val stem = if (dot > 0) file.substring(0, dot) else file
        val folders = segments.dropLast(1)
        return Candidate(
            ext = ext,
            stemTokens = tokens(stem),
            folderTokenLists = folders.map { tokens(it) },
            folderNames = folders.map { tokens(it).joinToString(" ") },
        )
    }

    private fun folderNamesConsole(c: Candidate, key: String): Boolean {
        val aliases = folderAliases[key] ?: return false
        return c.folderNames.any { name ->
            aliases.any { a ->
                name == a || name == "$a roms" || name == "$a rom" ||
                    name == "$a games" || name == "$a isos"
            }
        }
    }

    fun detect(entries: List<ReforgeEntry>, fileNames: List<String>): Set<String> {
        if (fileNames.isEmpty()) return emptySet()
        val candidates = fileNames.map { parseCandidate(it) }
        return entries.filter { e ->
            val aliases = titleAliases(e.title)
            if (aliases.isEmpty()) return@filter false
            val key = consoleKey(e.console)
            // Project-required file types from the guide (Data.rsdk,
            // DIABDAT.MPQ, .nup, .apks...) are console evidence too,
            // unless generic — those still need the console folder.
            val guideExt = Regex("\\.([a-z0-9]{2,5})\\b")
                .findAll((e.guideFiles + " " + e.guideVersion).lowercase())
                .map { it.groupValues[1] }.toSet()
            candidates.any { c ->
                val titleInFile = aliases.any { containsExact(c.stemTokens, it) }
                val titleInFolder = aliases.any { a ->
                    c.folderTokenLists.any { containsExact(it, a) }
                }
                if (!titleInFile && !titleInFolder) return@any false
                val specific = c.ext in (specificExt[key] ?: emptySet())
                val guideSpecific = c.ext.isNotEmpty() && c.ext in guideExt && c.ext !in genericExt
                val genericInConsoleFolder =
                    (c.ext in genericExt || c.ext.isEmpty()) && folderNamesConsole(c, key)
                // Extracted install: exact title folder + a real game
                // file inside it, with the console named above it or a
                // console-specific/marker extension.
                val extracted = titleInFolder && !titleInFile &&
                    (specific || guideSpecific ||
                        (folderNamesConsole(c, key) &&
                            (c.ext in genericExt || c.ext in setOf(
                                "exe", "xex", "xbe", "dll", "dat", "mpq", "grp",
                                "rsdk", "pak", "wad", "assets", "res",
                            ))))
                when {
                    titleInFile -> specific || guideSpecific || genericInConsoleFolder
                    else -> extracted
                }
            }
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
            // Verify root readable via query; keep its display name —
            // picking the "3DS" (or game) folder itself is console /
            // title evidence for everything under it.
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            var rootName = ""
            val readable = runCatching {
                cr.query(rootUri, arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ), null, null, null)?.use { c ->
                    if (!c.moveToFirst()) false else { rootName = c.getString(1) ?: ""; true }
                } ?: false
            }.getOrDefault(false)
            if (!readable) { failed++; continue }
            scanned++
            // (docId, depth, relative path) — detect() needs the folder
            // chain, not bare file names, to tell consoles apart.
            val stack = ArrayDeque<Triple<String, Int, String>>()
            stack.addLast(Triple(rootDocId, 0, rootName))
            while (stack.isNotEmpty()) {
                if (names.size >= MAX_FILES) { truncated = true; break }
                val (docId, depth, dirPath) = stack.removeLast()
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
                                if (depth < MAX_DEPTH && name != null) {
                                    stack.addLast(Triple(
                                        childId, depth + 1,
                                        if (dirPath.isEmpty()) name else "$dirPath/$name",
                                    ))
                                }
                            } else if (name != null) {
                                names.add(if (dirPath.isEmpty()) name else "$dirPath/$name")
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
