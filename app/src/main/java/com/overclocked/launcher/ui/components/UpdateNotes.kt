package com.overclocked.launcher.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Release-notes parsing for the variant B update screen.
 * Highlights are the first few real bullets or headings from the
 * GitHub body; the full notes keep headings, bullets, and paragraphs.
 * Em dashes and en dashes are rewritten so UI copy never shows them.
 */
internal object UpdateNotes {
    private val dashChars = charArrayOf('\u2014', '\u2013', '\u2012', '\u2015')

    fun sanitize(text: String): String {
        var out = text
        for (ch in dashChars) {
            out = out.replace(ch.toString(), " · ")
        }
        return out.replace(Regex("""\s+·\s+·\s+"""), " · ")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .trim()
    }

    fun stripMarkup(line: String): String =
        sanitize(
            line.trim()
                .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
                .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace(Regex("""^#+\s*"""), "")
                .replace(Regex("""^[-*+]\s+"""), "")
                .replace(Regex("""^\d+\.\s+"""), "")
                .trim()
        )

    data class Highlight(
        val title: String,
        val detail: String,
        val icon: HighlightIcon,
    )

    enum class HighlightIcon { BOLT, SCROLL, BARS, MUSIC, SPARK, WRENCH }

    data class NotesBlock(
        val kind: Kind,
        val tag: String? = null,
        val text: String = "",
    ) {
        enum class Kind { HEADING, PARAGRAPH, BULLET, META }
    }

    fun highlights(body: String?, max: Int = 4): List<Highlight> {
        if (body.isNullOrBlank()) return emptyList()
        val candidates = mutableListOf<String>()
        val headingFallback = mutableListOf<String>()
        var inFullList = false
        for (raw in body.replace("\r\n", "\n").lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("![")) continue
            if (line.matches(Regex("""^\*[^*].*\*$""")) && !line.startsWith("**")) continue
            if (line.startsWith("---")) continue
            val heading = headingText(line)
            if (heading != null) {
                if (heading.contains("full change list", ignoreCase = true)) {
                    inFullList = true
                    continue
                }
                if (!inFullList) headingFallback += heading
                continue
            }
            if (inFullList) continue
            val bullet = bulletText(line)
            if (bullet != null) {
                candidates += bullet
                continue
            }
            if (line.startsWith("**") && line.contains("**")) {
                candidates += line
            }
        }
        val source = when {
            candidates.isNotEmpty() -> candidates
            headingFallback.isNotEmpty() -> headingFallback
            else -> body.lines().map { stripMarkup(it) }.filter { it.isNotBlank() && !it.startsWith("http") }
        }
        return source.mapNotNull { toHighlight(it) }
            .distinctBy { it.title.lowercase(Locale.US) }
            .take(max)
    }

    fun blocks(body: String?): List<NotesBlock> {
        if (body.isNullOrBlank()) return emptyList()
        val out = mutableListOf<NotesBlock>()
        for (raw in body.replace("\r\n", "\n").lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("![")) continue
            if (line.matches(Regex("""^\*[^*].*\*$""")) && !line.startsWith("**")) continue
            if (line.startsWith("---")) continue
            val heading = headingText(line)
            if (heading != null) {
                out += NotesBlock(NotesBlock.Kind.HEADING, tag = tagFor(heading), text = sanitize(heading))
                continue
            }
            val bullet = bulletText(line)
            if (bullet != null) {
                out += NotesBlock(NotesBlock.Kind.BULLET, text = bullet)
                continue
            }
            val plain = line.replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "").trim()
            if (plain.isBlank()) continue
            val kind = if (plain.startsWith("Full changelog", ignoreCase = true) ||
                plain.startsWith("Want in?", ignoreCase = true)
            ) NotesBlock.Kind.META else NotesBlock.Kind.PARAGRAPH
            out += NotesBlock(kind, text = plain)
        }
        return out
    }

    fun formatSize(bytes: Long): String? {
        if (bytes <= 0L) return null
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 10.0) "${mb.roundToInt()} MB" else String.format(Locale.US, "%.1f MB", mb)
    }

    fun formatReleased(iso: String?, now: LocalDate = LocalDate.now(ZoneId.systemDefault())): String? {
        if (iso.isNullOrBlank()) return null
        val date = runCatching {
            Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
        }.getOrElse {
            runCatching { LocalDate.parse(iso.take(10)) }.getOrNull()
        } ?: return null
        return when (date) {
            now -> "Released today"
            now.minusDays(1) -> "Released yesterday"
            else -> {
                val pattern = if (date.year == now.year) "MMM d" else "MMM d, yyyy"
                "Released " + date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
            }
        }
    }

    fun subtitle(publishedAt: String?, apkSize: Long): String? {
        val parts = listOfNotNull(formatReleased(publishedAt), formatSize(apkSize))
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun headingText(line: String): String? {
        if (line.startsWith("#")) return stripMarkup(line).takeIf { it.isNotBlank() }
        val boldOnly = Regex("""^\*\*(.+?)\*\*:?\s*$""").matchEntire(line) ?: return null
        return sanitize(boldOnly.groupValues[1]).takeIf { it.isNotBlank() }
    }

    private fun bulletText(line: String): String? {
        val match = Regex("""^([-*+]|\d+\.)\s+(.*)$""").matchEntire(line) ?: return null
        return match.groupValues[2].trim().takeIf { it.isNotBlank() }
    }

    private fun toHighlight(raw: String): Highlight? {
        val bold = Regex("^\\*\\*(.+?)\\*\\*\\s*[:.\\-\u2013\u2014·]?\\s*(.*)$").matchEntire(raw.trim())
        val title: String
        val detail: String
        if (bold != null) {
            title = sanitize(bold.groupValues[1].trim().trimEnd(':', '.', ' '))
            detail = shorten(stripMarkup(bold.groupValues[2]), 92)
        } else {
            val plain = stripMarkup(raw)
            if (plain.isBlank()) return null
            val split = splitTitleDetail(plain)
            title = split.first
            detail = split.second
        }
        if (title.isBlank()) return null
        return Highlight(title = title, detail = detail, icon = iconFor("$title $detail"))
    }

    private fun splitTitleDetail(plain: String): Pair<String, String> {
        val separators = listOf(" · ", ": ", ". ")
        for (sep in separators) {
            val idx = plain.indexOf(sep)
            if (idx in 8..48) {
                return plain.substring(0, idx).trim() to shorten(plain.substring(idx + sep.length).trim(), 92)
            }
        }
        return if (plain.length <= 48) plain to ""
        else shorten(plain, 48) to shorten(plain.substring(48).trim(), 92)
    }

    private fun shorten(text: String, max: Int): String {
        val clean = sanitize(text)
        if (clean.length <= max) return clean
        val cut = clean.take(max).substringBeforeLast(' ').ifBlank { clean.take(max) }
        return cut.trimEnd('.', ',', ';', ':', ' ') + "..."
    }

    private fun tagFor(heading: String): String? {
        val h = heading.lowercase(Locale.US)
        return when {
            "fix" in h -> "FIXED"
            "improv" in h -> "IMPROVED"
            "remov" in h -> "REMOVED"
            "new" in h || "radio" in h || "look" in h -> "NEW"
            else -> null
        }
    }

    private fun iconFor(text: String): HighlightIcon {
        val t = text.lowercase(Locale.US)
        return when {
            listOf("radio", "music", "track", "pack").any { it in t } -> HighlightIcon.MUSIC
            listOf("scroll", "stick", "d-pad", "sheet", "description").any { it in t } -> HighlightIcon.SCROLL
            listOf("fps", "thermal", "control center", "performance", "widget size").any { it in t } -> HighlightIcon.BARS
            listOf("fix", "crash", "bug").any { it in t } -> HighlightIcon.WRENCH
            listOf("jump", "widget", "launch", "resume", "home").any { it in t } -> HighlightIcon.BOLT
            else -> HighlightIcon.SPARK
        }
    }
}
