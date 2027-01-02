package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry

/** Sally Games tab (Jan 2027): cubic-bezier(.2,.8,.2,1). */
internal val GamesTabEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

internal val GamesTabBg = Color(0xFF121116)
internal val GamesTabText = Color(0xFFF2F1F5)
internal val GamesTabMuted = Color(0xFFB0ADB9)
internal val GamesTabLine = Color.White.copy(alpha = 0.08f)
internal val GamesTabOk = Color(0xFF5FB98A)

/** Existing List haze, reused on Consoles, console pages, Cover Flow and the other tabs. */
internal val GamesListHaze = listOf(Color(0xD6121116), Color(0xE8121116), Color(0xF2121116))

internal const val GamesTabBarTopPx = 44f
internal const val GamesTabBarHeightPx = 76f
internal const val GamesHeaderTopPx = 120f
internal const val GamesHeaderHeightPx = 148f
internal const val GamesContentTopPx = 269f
internal const val GamesFooterHeightPx = 74f
internal const val GamesSidePx = 56f

internal data class GamesHeaderCount(val value: String, val label: String)

internal data class GamesTabPreview(
    val settled: Boolean = true,
    val timeMs: Float? = null,
    val section: Int = 0,
    val view: Int = 0,
    val overlayConsole: Boolean = false,
    val tabFrom: Int? = null,
    val focusedConsole: Int = 0,
    val playlistOpen: Boolean = false,
    val coverDetails: Boolean = false,
    val reforgeFilter: String = "All",
    val reforgeDetailId: String? = null,
    val reforgeDownloading: Boolean = false,
    val motionMs: Float? = null,
    val consoleFrom: String? = null,
    val playlistFlip: Boolean = false,
    val reforgeComplete: Boolean = false,
)

internal fun gamesTabMotionMs(reduce: Boolean, ms: Int): Int = if (reduce) 0 else ms

internal fun gamesTabLastPlayedMs(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Long =
    games.maxOfOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L } ?: 0L

internal fun gamesTabLastPlayedShort(ms: Long): String {
    if (ms <= 0L) return "Never played"
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Today"
        days == 1 -> "Yesterday"
        else -> "${days}d ago"
    }
}

internal fun gamesTabPlayedToday(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Boolean {
    val ms = gamesTabLastPlayedMs(games, playtime)
    if (ms <= 0L) return false
    return ((System.currentTimeMillis() - ms) / 86_400_000L).toInt() <= 0
}

internal fun gamesTabTint(system: GameSystem): Pair<Color, Color> {
    val (start, end) = consoleFieldColors(system)
    return start.copy(alpha = 0.43f) to end.copy(alpha = 0.16f)
}

internal fun gamesPlaylistTimeLabel(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

internal fun gamesTabEaseProgress(timeMs: Float?, durationMs: Float, settled: Boolean): Float {
    if (settled || timeMs == null) return 1f
    val t = (timeMs / durationMs).coerceIn(0f, 1f)
    return GamesTabEase.transform(t)
}
