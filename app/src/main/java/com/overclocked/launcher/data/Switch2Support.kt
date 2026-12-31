package com.overclocked.launcher.data

/**
 * Switch 2 stays inside the Switch console. Detection uses the ROM
 * folder path, Switch 2 dump extensions, and scraped metadata text.
 */
object Switch2Support {
    const val DEFAULT_KEY = "SWITCH2"
    const val BOTH_KEY = "SWITCH_BOTH"
    const val BUILT_IN_DEFAULT = "Banana Native"

    private val FOLDER = Regex("(?<![a-z0-9])(switch 2|switch2|nsw2|nintendo switch 2)(?![a-z0-9])")
    private val SWITCH2_EXTS = setOf("nup", "nx")

    fun detect(
        fileUri: String?,
        title: String = "",
        metadata: GameMetadata? = null,
        flagged: Boolean = false,
    ): Boolean {
        if (flagged) return true
        if (pathLooksLikeSwitch2(fileUri)) return true
        val ext = fileUri?.substringAfterLast('.', "")?.substringBefore('?')?.lowercase().orEmpty()
        if (ext in SWITCH2_EXTS) return true
        val hay = listOfNotNull(title, metadata?.description, metadata?.genre)
            .joinToString(" ")
            .lowercase()
        return "switch 2" in hay || "nintendo switch 2" in hay
    }

    fun pathLooksLikeSwitch2(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val decoded = runCatching { java.net.URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }
            .getOrDefault(path)
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        return FOLDER.containsMatchIn(decoded)
    }

    fun isSwitch2Folder(folderName: String): Boolean = pathLooksLikeSwitch2(folderName)
}

fun GameEntry.isSwitch2Game(metadata: GameMetadata? = null): Boolean =
    system == GameSystem.SWITCH && Switch2Support.detect(fileUri, title, metadata, switch2)
