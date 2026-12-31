package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

/**
 * Scans a user-linked ROM folder (Storage Access Framework tree URI) for
 * one console and returns the games found there.
 *
 * The scan is read-only and bounded: it recurses at most [MAX_DEPTH]
 * levels deep and stops after [MAX_FILES] files so a huge folder (or a
 * folder the user linked by mistake, like the whole SD card) can't hang
 * the app. Titles come from filenames, cleaned up — there is no box-art
 * lookup yet, so the library uses a placeholder tile per game.
 */
object RomScanner {
    private const val TAG = "RomScanner"
    private const val MAX_DEPTH = 4
    private const val MAX_FILES = 10_000

    private data class Candidate(val entry: GameEntry, val stem: String, val ext: String)

    /**
     * Scans [treeUri] for files whose extension is in [system.extensions].
     * For PS1/Saturn, a `.bin` is skipped when a `.cue` with the same stem
     * exists (the cue is the playable entry; the bin alone is not).
     *
     * [startDocumentId] is the document to start listing from, instead
     * of the tree root (v0.1.4): when a parent ROM folder is linked,
     * the rescan starts here at each matched console subfolder's id,
     * enumerating the game files one level deeper — through the
     * granted parent tree URI, so linking just the parent folder is
     * enough for games to appear. File URIs and game ids are built
     * from the same document ids either way, so per-game emulator
     * choices and drive modes survive whichever path scanned them.
     */
    fun scanFolder(
        context: Context,
        treeUri: Uri,
        system: GameSystem,
        startDocumentId: String? = null
    ): List<GameEntry> {
        val candidates = mutableListOf<Candidate>()
        var scannedFiles = 0
        try {
            val rootId = startDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
            val stack = ArrayDeque<Pair<String, Int>>()
            stack.add(rootId to 0)
            val resolver = context.contentResolver
            while (stack.isNotEmpty() && scannedFiles < MAX_FILES) {
                val (parentId, depth) = stack.removeLast()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                val cursor = resolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                ) ?: continue
                cursor.use {
                    val idIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    while (it.moveToNext() && scannedFiles < MAX_FILES) {
                        val docId = it.getString(idIdx) ?: continue
                        val name = it.getString(nameIdx) ?: continue
                        val mime = it.getString(mimeIdx) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val folderGame = folderGameEntry(context, treeUri, docId, name, system)
                            if (folderGame != null) {
                                candidates.add(folderGame)
                                continue
                            }
                            if (depth < MAX_DEPTH) stack.add(docId to depth + 1)
                            continue
                        }
                        scannedFiles++
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext.isEmpty() || ext !in system.extensions) continue
                        val stem = name.substringBeforeLast('.').lowercase()
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val switch2 = system == GameSystem.SWITCH && (
                            Switch2Support.detect(docUri.toString() + " " + docId + " " + treeUri.toString(), cleanRomTitle(name)) ||
                                ext in setOf("nup", "nx")
                            )
                        val titleId = if (system == GameSystem.PS4 || system == GameSystem.PS5) {
                            playstationTitleIdFromMarker(context, docUri, name, ext)
                        } else null
                        candidates.add(
                            Candidate(
                                entry = GameEntry(
                                    id = "${system.name}:$docId",
                                    title = cleanRomTitle(name),
                                    system = system,
                                    emulatorOptions = listOf(system.defaultEmulator) + system.alternates,
                                    fileUri = docUri.toString(),
                                    launchSpec = titleId?.let { "title:$it" },
                                    switch2 = switch2,
                                ),
                                stem = stem,
                                ext = ext
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Scan failed for $system ($treeUri): ${e.message}")
        }
        // Drop .bin entries shadowed by a same-stem .cue (PS1/Saturn/PS2/Sega CD): the
        // cue is the playable entry, the bin alone is not.
        val cueStems = candidates
            .filter { it.ext == "cue" }
            .map { it.stem }
            .toSet()
        val playable = candidates
            .filterNot { c ->
                c.ext == "bin" &&
                    c.entry.system in setOf(
                        GameSystem.PS1, GameSystem.SATURN, GameSystem.PS2, GameSystem.SEGACD,
                        GameSystem.THREEDO, GameSystem.NEOGEO_CD, GameSystem.DOS,
                    ) &&
                    c.stem in cueStems
            }
        // R2 Bug 17 (Dec 20, 2026): Switch DLC/update
        // packages scan in as separate games (Astral Chain
        // listed twice — base + DLC). Fold them into the
        // base game's entry: the library lists the game
        // once, and the detail shows DLC/update presence.
        val folded = if (system == GameSystem.SWITCH) foldSwitchPackages(playable) else playable.map { it.entry }
        return folded.sortedBy { it.title.lowercase() }
    }

    internal enum class PackageKind { BASE, UPDATE, DLC }

    /**
     * Classifies one Switch package filename. Title ids in
     * the name decide first (the Switch convention: a base
     * application id's low 13 bits are zero; an update
     * sets bit 11 (…800, often with bit 12: …F800-style);
     * add-on content sets bit 12 plus an index). The base
     * key clears the low 13 bits, so base/update/DLC of
     * one game group together. Without a title id, explicit
     * DLC/update words in the filename classify instead,
     * matched to a base by cleaned title.
     */
    internal fun classifySwitchPackage(fileName: String): Pair<PackageKind, String?> {
        val idMatch = Regex("""(?i)\b0[0-9a-f]{15}\b""").find(fileName)
        if (idMatch != null) {
            val id = idMatch.value.toULongOrNull(16)
            if (id != null) {
                val low13 = id and 0x1FFFuL
                val baseKey = (id and 0x1FFFuL.inv()).toString(16)
                return when {
                    low13 == 0uL -> PackageKind.BASE to baseKey
                    low13 == 0x800uL || low13 == 0x1800uL -> PackageKind.UPDATE to baseKey
                    else -> PackageKind.DLC to baseKey
                }
            }
        }
        return when {
            Regex("""(?i)(\bDLC\b|add-?on)""").containsMatchIn(fileName) -> PackageKind.DLC to null
            Regex("""(?i)\b(upd|update|patch)\b""").containsMatchIn(fileName) -> PackageKind.UPDATE to null
            else -> PackageKind.BASE to null
        }
    }

    /** Title key for tag-matched folding: cleaned title minus DLC/update/version words. */
    internal fun packageTitleKey(title: String): String =
        title.lowercase()
            .replace(Regex("""(?i)\b(dlc|upd|update|patch|add-?on)\b"""), " ")
            .replace(Regex("""(?i)\bv\d+(\.\d+)*\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    /** A folded DLC's display name: its title minus the base game's name and the DLC word. */
    internal fun dlcDisplayTitle(dlcTitle: String, baseTitle: String, index: Int): String {
        var t = dlcTitle
        if (t.lowercase().startsWith(baseTitle.lowercase())) {
            t = t.substring(baseTitle.length)
        }
        t = t.replace(Regex("""(?i)\b(dlc|add-?on)\b"""), " ")
            .replace(Regex("""^[\s\-–—:·]+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return t.ifEmpty { "DLC ${index + 1}" }
    }

    /**
     * Folds Switch DLC/update packages into their base
     * game's entry (R2 Bug 17). A package folds only when
     * its base game is in the same scan — an orphan DLC
     * (base folder not linked) stays listed rather than
     * vanishing. Base-only games pass through untouched,
     * and hidden-games behavior is unchanged (folding
     * happens before any hidden filtering).
     */
    private fun foldSwitchPackages(candidates: List<Candidate>): List<GameEntry> {
        data class Classified(val candidate: Candidate, val kind: PackageKind, val baseKey: String?)
        val classified = candidates.map { c ->
            // The stem is the raw filename minus extension
            // (lowercased) — title ids and DLC/update tags
            // both survive in it.
            val (kind, baseKey) = classifySwitchPackage(c.stem)
            Classified(c, kind, baseKey)
        }
        val bases = classified.filter { it.kind == PackageKind.BASE }
        // Index bases by title-id base key and by title key.
        val baseByKey = mutableMapOf<String, Candidate>()
        val baseByTitle = mutableMapOf<String, Candidate>()
        for (b in bases) {
            b.baseKey?.let { baseByKey[it] = b.candidate }
            baseByTitle.putIfAbsent(packageTitleKey(b.candidate.entry.title), b.candidate)
        }
        val dlcByBase = mutableMapOf<String, MutableList<Candidate>>()
        val updateBases = mutableSetOf<String>()
        val orphans = mutableListOf<GameEntry>()
        for (c in classified) {
            if (c.kind == PackageKind.BASE) continue
            val base = c.baseKey?.let { baseByKey[it] }
                ?: baseByTitle[packageTitleKey(c.candidate.entry.title)]
            if (base == null) {
                orphans += c.candidate.entry
                continue
            }
            when (c.kind) {
                PackageKind.DLC -> dlcByBase.getOrPut(base.entry.id) { mutableListOf() } += c.candidate
                PackageKind.UPDATE -> updateBases += base.entry.id
                PackageKind.BASE -> Unit
            }
        }
        val foldedBases = bases.map { b ->
            val dlcs = dlcByBase[b.candidate.entry.id].orEmpty()
            if (dlcs.isEmpty() && b.candidate.entry.id !in updateBases) {
                b.candidate.entry
            } else {
                b.candidate.entry.copy(
                    dlcCount = dlcs.size,
                    hasUpdate = b.candidate.entry.id in updateBases,
                    dlcTitles = dlcs.mapIndexed { i, d ->
                        dlcDisplayTitle(d.entry.title, b.candidate.entry.title, i)
                    }
                )
            }
        }
        return foldedBases + orphans
    }

    /**
     * Turns a ROM filename into a display title: drops the extension and
     * bracketed tags like `(USA)` / `[!]`, and turns separators into spaces.
     * e.g. `Mario_Kart_8_Deluxe_(USA).nsp` → `Mario Kart 8 Deluxe`.
     */
    fun cleanRomTitle(fileName: String): String {
        var name = fileName.substringBeforeLast('.')
        name = name.replace(Regex("\\([^)]*\\)|\\[[^]]*\\]"), " ")
        name = name.replace(Regex("[._\\-]+"), " ")
        name = name.replace(Regex("\\s+"), " ").trim()
        return name.ifEmpty { fileName }
    }

    /**
     * Matches a subfolder name to a console, case-insensitively, against
     * known names / aliases for each supported console.
     * Used when the user links one big parent ROM folder: its subfolders
     * are matched to systems automatically, so each console does not
     * need its folder linked individually.
     *
     * Matching is by whole word/phrase (regex word boundaries), checked
     * in priority order so a more specific name wins: "PlayStation 2"
     * is PS2, not PS1 ("PlayStation"); "3DS" is N3DS, not DS; "PlayStation
     * Portable" is PSP, not PS1; "Wii U" is Wii U, not Wii; "Game Boy
     * Color" is GBC, not GB; "Xbox 360" is 360, not Xbox. A bare
     * "PlayStation" is the original PS1.
     *
     * v0.1.5: the full ES-DE set — the Overclocked guides don't publish
     * one explicit folder list, so this follows the standard ES-DE
     * system folders (ps3, xbox360, wiiu, xbox, psvita, nes, snes, gb,
     * gbc, genesis, mastersystem, gamegear, atari2600, neogeo, arcade,
     * pcengine, segacd, 32x, ngpc, wonderswan, c64, msx).
     */
    private val SYSTEM_ALIASES: List<Pair<GameSystem, List<String>>> = listOf(
        GameSystem.N3DS to listOf("nintendo 3ds", "3ds", "n3ds"),
        GameSystem.DS to listOf("nintendo ds", "nds", "ds"),
        GameSystem.WIIU to listOf("wii u", "wiiu"),
        GameSystem.GBC to listOf("game boy color", "gameboy color", "gbc"),
        GameSystem.GB to listOf("game boy", "gameboy", "gb"),
        GameSystem.PS5 to listOf("playstation 5", "ps5"),
        GameSystem.PS4 to listOf("playstation 4", "ps4"),
        GameSystem.PS3 to listOf("playstation 3", "ps3"),
        GameSystem.XBOX360 to listOf("xbox 360", "xbox360", "x360"),
        GameSystem.PSVITA to listOf("ps vita", "playstation vita", "vita", "psvita"),
        GameSystem.XBOX to listOf("xbox"),
        GameSystem.PSP to listOf("playstation portable", "psp"),
        GameSystem.PS2 to listOf("playstation 2", "ps2"),
        GameSystem.PS1 to listOf("playstation 1", "playstation", "ps1", "psx", "psone"),
        GameSystem.GAMECUBE to listOf("nintendo gamecube", "gamecube", "ngc", "gcn", "gc"),
        GameSystem.WII to listOf("nintendo wii", "wii"),
        GameSystem.N64 to listOf("nintendo 64", "n64"),
        GameSystem.GBA to listOf("game boy advance", "gameboy advance", "gba"),
        GameSystem.SWITCH to listOf("nintendo switch 2", "switch 2", "switch2", "nsw2", "nintendo switch", "switch", "nsw"),
        GameSystem.DREAMCAST to listOf("sega dreamcast", "dreamcast", "dc"),
        GameSystem.SATURN to listOf("sega saturn", "saturn"),
        GameSystem.NES to listOf("nintendo entertainment system", "nes"),
        GameSystem.SNES to listOf("super nintendo", "super nes", "snes"),
        GameSystem.GENESIS to listOf("mega drive", "genesis", "md"),
        GameSystem.MASTER_SYSTEM to listOf("master system", "mastersystem", "sms"),
        GameSystem.GAME_GEAR to listOf("game gear", "gamegear", "gg"),
        GameSystem.ATARI7800 to listOf("atari 7800", "atari7800", "7800"),
        GameSystem.ATARI_LYNX to listOf("atari lynx", "atarilynx", "lynx"),
        GameSystem.ATARI_JAGUAR to listOf("atari jaguar", "atarijaguar", "jaguar"),
        GameSystem.ATARI2600 to listOf("atari 2600", "2600", "atari"),
        GameSystem.VIRTUAL_BOY to listOf("virtual boy", "virtualboy", "vb"),
        GameSystem.POKEMON_MINI to listOf("pokemon mini", "pokemonmini", "pokemini"),
        GameSystem.THREEDO to listOf("3do", "panasonic 3do"),
        GameSystem.NEOGEO_CD to listOf("neo geo cd", "neogeocd", "neocd", "neo cd"),
        GameSystem.NEOGEO to listOf("neo geo", "neogeo"),
        GameSystem.DOS to listOf("dos", "ms-dos", "msdos", "dosbox"),
        GameSystem.ARCADE to listOf("arcade", "mame", "fba"),
        GameSystem.PCENGINE to listOf("pc engine", "turbografx", "turbografx 16", "pce"),
        GameSystem.SEGACD to listOf("sega cd", "segacd", "mega cd"),
        GameSystem.SEGA32X to listOf("sega 32x", "32x"),
        GameSystem.NGPC to listOf("neo geo pocket", "ngpc", "ngp"),
        GameSystem.WONDERSWAN to listOf("wonderswan", "ws"),
        GameSystem.C64 to listOf("commodore 64", "c64"),
        GameSystem.MSX to listOf("msx")
    )

    /**
     * Matches a subfolder name to a console. The name is normalized
     * first — lowercased, with every run of separators turned into a
     * space — so "Nintendo-64", "PS2_Games", "PlayStation 2" and "ps2"
     * all match. Covers the standard ES-DE layout one subfolder per
     * system (ps2, psp, switch, gc, wii, psx, n64, gba, nds, 3ds,
     * dreamcast, saturn) plus the common long names.
     */
    fun matchSystem(folderName: String): GameSystem? {
        val name = folderName.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        if (name.isEmpty()) return null
        for ((system, aliases) in SYSTEM_ALIASES) {
            for (alias in aliases) {
                val regex = Regex("(?<![a-z0-9])" + Regex.escape(alias) + "(?![a-z0-9])")
                if (regex.containsMatchIn(name)) return system
            }
        }
        return null
    }

    /**
     * Lists the direct subfolders of a parent ROM folder tree and matches
     * each one to a system by name. Returns system → child-folder tree URI
     * string (a `buildTreeDocumentUri` URI, so the child scans exactly like
     * a directly linked folder). Unmatched subfolders are skipped; when
     * two subfolders match the same system, the first one wins.
     *
     * One level of nesting is also checked: if a direct subfolder does
     * not match a system itself, its own subfolders are tried — so
     * picking a folder that contains a `roms/` folder (whose children
     * are the system folders) still just works. Direct matches always
     * win over nested ones.
     *
     * Detecting the subfolder is only half the job (v0.1.4): the rescan
     * then enumerates the game files INSIDE each matched subfolder —
     * see [LauncherRepository.rescanRoms] — so linking just the parent
     * folder is enough for every console's games to appear.
     *
     * Returns null when the folder could not be READ at all (SD card
     * not mounted yet after a reboot, DocumentsProvider not ready,
     * permission hiccup) — that is NOT the same as an empty folder,
     * and callers must not treat it as "every subfolder disappeared".
     * An empty map means the folder was read fine and simply holds
     * no system subfolders.
     */
    fun matchSubfolders(context: Context, treeUri: Uri): Map<GameSystem, String>? =
        matchSubfolderLists(context, treeUri)?.mapValues { it.value.first() }

    /**
     * Same match as [matchSubfolders], but keeps every folder for a
     * system. Switch and Switch 2 folders both map to Switch, and both
     * need to stay linked so a parent ROM folder can hold each one.
     */
    fun matchSubfolderLists(context: Context, treeUri: Uri): Map<GameSystem, List<String>>? {
        val result = mutableMapOf<GameSystem, MutableList<String>>()
        try {
            val authority = treeUri.authority ?: return null
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val directChildren = listChildDirs(context, treeUri, rootId) ?: return null
            fun add(system: GameSystem, docId: String) {
                val uri = DocumentsContract.buildTreeDocumentUri(authority, docId).toString()
                val list = result.getOrPut(system) { mutableListOf() }
                if (uri !in list) list.add(uri)
            }
            // Direct subfolders first — they win over nested matches.
            for ((docId, name) in directChildren) {
                val system = matchSystem(name) ?: continue
                if (system != GameSystem.SWITCH && system in result) continue
                add(system, docId)
            }
            // One level deeper, for a wrapper folder (e.g. `roms/`).
            for ((docId, name) in directChildren) {
                if (matchSystem(name) != null) continue
                val nestedChildren = listChildDirs(context, treeUri, docId) ?: return null
                for ((nestedId, nestedName) in nestedChildren) {
                    val system = matchSystem(nestedName) ?: continue
                    if (system != GameSystem.SWITCH && system in result) continue
                    add(system, nestedId)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Parent folder match failed ($treeUri): ${e.message}")
            return null
        }
        return result
    }

    /**
     * Direct subfolders of one document id: (documentId, displayName).
     * Null when the listing could not be read (null cursor) — see
     * [matchSubfolders] for why that distinction matters.
     */
    private fun listChildDirs(
        context: Context,
        treeUri: Uri,
        parentId: String
    ): List<Pair<String, String>>? {
        val out = mutableListOf<Pair<String, String>>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cursor = context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        ) ?: return null
        cursor.use {
            val idIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (it.moveToNext()) {
                val docId = it.getString(idIdx) ?: continue
                val name = it.getString(nameIdx) ?: continue
                val mime = it.getString(mimeIdx) ?: ""
                if (mime != DocumentsContract.Document.MIME_TYPE_DIR) continue
                out.add(docId to name)
            }
        }
        return out
    }

    /**
     * PS4 / PS5 dumps are often a folder with eboot.bin. DOS games are
     * often a folder with an exe, bat, or com. Those folders become one
     * library entry and are not scanned as loose files.
     */
    private fun folderGameEntry(
        context: Context,
        treeUri: Uri,
        docId: String,
        name: String,
        system: GameSystem,
    ): Candidate? {
        val children = listChildNames(context, treeUri, docId) ?: return null
        val lower = children.map { it.first.lowercase() to it.second }
        val isDump = when (system) {
            GameSystem.PS4, GameSystem.PS5 -> lower.any { it.first == "eboot.bin" }
            GameSystem.DOS -> lower.any { (n, dir) ->
                !dir && n.substringAfterLast('.', "") in setOf("exe", "bat", "com")
            }
            else -> false
        }
        if (!isDump) return null
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val titleId = if (system == GameSystem.PS4 || system == GameSystem.PS5) {
            readFolderTitleId(context, treeUri, docId, children)
                ?: EmulatorLaunch.playstationTitleId(null, name)
        } else null
        return Candidate(
            entry = GameEntry(
                id = "${system.name}:$docId",
                title = cleanRomTitle(name),
                system = system,
                emulatorOptions = listOf(system.defaultEmulator) + system.alternates,
                fileUri = docUri.toString(),
                launchSpec = titleId?.let { "title:$it" },
            ),
            stem = name.lowercase(),
            ext = "",
        )
    }

    private fun playstationTitleIdFromMarker(context: Context, uri: Uri, name: String, ext: String): String? {
        if (ext == "ps4" || ext == "ps5") {
            val body = runCatching {
                context.contentResolver.openInputStream(uri)?.use { String(it.readBytes().take(64).toByteArray()) }
            }.getOrNull()
            EmulatorLaunch.playstationTitleId(body, name)?.let { return it }
        }
        return EmulatorLaunch.playstationTitleId(null, name)
    }

    private fun readFolderTitleId(
        context: Context,
        treeUri: Uri,
        folderId: String,
        children: List<Pair<String, Boolean>>,
    ): String? {
        val sce = children.firstOrNull { it.second && it.first.equals("sce_sys", ignoreCase = true) } ?: return null
        val sceId = childIdNamed(context, treeUri, folderId, sce.first) ?: return null
        val sfoChildren = listChildNames(context, treeUri, sceId) ?: return null
        val sfoName = sfoChildren.firstOrNull { !it.second && it.first.equals("param.sfo", ignoreCase = true) }?.first
            ?: return null
        val sfoId = childIdNamed(context, treeUri, sceId, sfoName) ?: return null
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, sfoId)
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        return EmulatorLaunch.titleIdFromSfo(bytes)
    }

    private fun listChildNames(
        context: Context,
        treeUri: Uri,
        parentId: String,
    ): List<Pair<String, Boolean>>? {
        val out = mutableListOf<Pair<String, Boolean>>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cursor = context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        ) ?: return null
        cursor.use {
            val nameIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (it.moveToNext()) {
                val name = it.getString(nameIdx) ?: continue
                val mime = it.getString(mimeIdx) ?: ""
                out.add(name to (mime == DocumentsContract.Document.MIME_TYPE_DIR))
            }
        }
        return out
    }

    private fun childIdNamed(
        context: Context,
        treeUri: Uri,
        parentId: String,
        displayName: String,
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cursor = context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            ),
            null, null, null,
        ) ?: return null
        cursor.use {
            val idIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (it.moveToNext()) {
                val name = it.getString(nameIdx) ?: continue
                if (name.equals(displayName, ignoreCase = true)) return it.getString(idIdx)
            }
        }
        return null
    }

    /** Short display name for a linked tree URI, e.g. `ROMs/Switch`. */
    fun folderDisplayName(treeUriString: String): String {
        return try {
            val treeId = DocumentsContract.getTreeDocumentId(Uri.parse(treeUriString))
            val decoded = Uri.decode(treeId)
            decoded.substringAfter(':').ifEmpty { decoded }.ifEmpty { treeUriString }
        } catch (_: Exception) {
            treeUriString
        }
    }
}
