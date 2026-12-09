package com.overclocked.launcher.data

import kotlinx.serialization.Serializable

/**
 * v0.4.0: games from DroidDeck's sync folder. DroidDeck writes one small
 * text file per game: the file name is the title, the contents are the id
 * (the Steam App ID for *.steam; other stores use their own extension).
 * `.droiddeck-sync.json` and hidden files are ignored.
 */
@Serializable
data class ImportedPcGame(
    val title: String,
    val id: String,
    /** STEAM, EPIC, GOG, AMAZON, ITCH, ... */
    val source: String,
    /** Exported cover from DroidDeck's images/ folder, offline fallback art. */
    val imageUri: String? = null,
)

object SteamImport {
    val EXTENSIONS = mapOf(
        "steam" to "STEAM", "epic" to "EPIC", "gog" to "GOG",
        "amazon" to "AMAZON", "itch" to "ITCH", "ea" to "EA", "ubisoft" to "UBISOFT",
    )
    val IMAGE_EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")

    fun isGameFile(fileName: String): Boolean {
        if (fileName.startsWith(".")) return false
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in EXTENSIONS
    }

    /** Parse one file; null when it is not a game file or holds no id. */
    fun parse(fileName: String, content: String): ImportedPcGame? {
        if (!isGameFile(fileName)) return null
        val ext = fileName.substringAfterLast('.').lowercase()
        val title = fileName.substringBeforeLast('.').trim()
        if (title.isEmpty()) return null
        val id = content.removePrefix("\uFEFF").lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        if (id.length > 200) return null
        return ImportedPcGame(title = title, id = id, source = EXTENSIONS.getValue(ext))
    }

    fun entryId(g: ImportedPcGame) = "PC:dd:${g.source.lowercase()}:${g.id}"

    /** Steam App ID when numeric. */
    fun steamAppId(g: ImportedPcGame): String? = g.id.takeIf { g.source == "STEAM" && it.all(Char::isDigit) }

    /** Library entry for an imported game. Launch spec: "steam:<id>" for Steam, else "droiddeck:<SOURCE>:<id>". */
    fun toEntry(g: ImportedPcGame): GameEntry = GameEntry(
        id = entryId(g), title = g.title, system = GameSystem.PC,
        emulatorOptions = listOf(GameSystem.PC.defaultEmulator) + GameSystem.PC.alternates,
        launchSpec = steamAppId(g)?.let { "steam:$it" } ?: "droiddeck:${g.source}:${g.id}",
    )

    private fun norm(t: String) = t.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Imported games minus ones already in the folder (front-end shortcuts or
     * manual adds), matched by Steam App ID or normalized title. Also drops
     * duplicate files for the same game.
     */
    fun dedup(imported: List<GameEntry>, existing: List<GameEntry>): List<GameEntry> {
        val ids = existing.mapNotNull { it.launchSpec?.takeIf { s -> s.startsWith("steam:") } }.toMutableSet()
        val titles = existing.map { norm(it.title) }.toMutableSet()
        val out = ArrayList<GameEntry>()
        for (g in imported) {
            val spec = g.launchSpec
            val t = norm(g.title)
            if ((spec != null && spec in ids) || t in titles) continue
            spec?.let { ids += it }; titles += t
            out += g
        }
        return out
    }

    /** Match an exported image by title or id (case-insensitive base name). */
    fun matchImage(g: ImportedPcGame, images: Map<String, String>): String? =
        images[g.title.lowercase()] ?: images[g.id.lowercase()]
}

/** v0.4.0: the Steam / PC folder's games, the same on home and the lock screen. */
object PcLibrary {
    fun combine(shortcuts: List<GameEntry>, manual: List<ManualPcGame>, imported: List<ImportedPcGame>): List<GameEntry> {
        val manualEntries = manual.map { m ->
            GameEntry(
                id = m.id, title = m.title, system = GameSystem.PC,
                emulatorOptions = listOf(GameSystem.PC.defaultEmulator) + GameSystem.PC.alternates,
                launchSpec = m.steamAppId?.let { "steam:$it" }
            )
        }
        val existing = shortcuts + manualEntries
        return existing + SteamImport.dedup(imported.map(SteamImport::toEntry), existing)
    }
}
