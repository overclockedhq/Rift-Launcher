package com.overclocked.launcher.data

import kotlin.math.roundToInt

/**
 * Pure logic for the Dec 16, 2026 Settings redos (the six screens
 * Chris locked in from `rift-games-and-apps-settings-mockup`).
 * Kept free of Compose/Android types so the rules are unit-testable:
 * UI-size percent math, Games & apps grouping/filtering, and the
 * toggle-list edits the inline folds apply immediately.
 */

/** Quick-stop UI sizes, in shown percent (approved mockup). */
val UI_SIZE_QUICK_STOPS: List<Int> = listOf(88, 92, 94, 97, 100, 106)

/** Shown percent for a stored UI scale: 100% is the stock scale. */
fun uiDisplayPercent(scale: Float): Int =
    (scale / LauncherRepository.DEFAULT_UI_SCALE * 100f).roundToInt()

/** Stored UI scale for a shown percent, clamped to the stored range. */
fun uiScaleForDisplayPercent(percent: Int): Float =
    (percent / 100f * LauncherRepository.DEFAULT_UI_SCALE)
        .coerceIn(LauncherRepository.MIN_UI_SCALE, LauncherRepository.MAX_UI_SCALE)

/** Shown-percent bounds of the fine slider (85% floor; the top keeps
 *  the pre-redo 133% ceiling so existing large settings stay reachable). */
val UI_SIZE_FINE_MIN_PERCENT: Int = uiDisplayPercent(LauncherRepository.MIN_UI_SCALE)
val UI_SIZE_FINE_MAX_PERCENT: Int = uiDisplayPercent(LauncherRepository.MAX_UI_SCALE)

/** One Games & apps row's frozen grouping: the kind its card was
 *  decided by when the page opened. Toggling never re-homes a row
 *  mid-visit (focus must not jump); re-entry re-sorts. */
fun gamesAppsHomeKinds(
    apps: List<InstalledApp>,
    overrides: Map<String, Boolean>
): Map<String, Boolean> = apps.associate { it.packageName to it.isGame(overrides) }

enum class GamesAppsFilter { ALL, GAMES, APPS }

/**
 * Rows visible under [filter] + [query]. Membership follows the
 * frozen [homeKinds] (not the live override), so flipping a row's
 * Game/App toggle never makes it vanish or jump cards while the
 * page is open; counts elsewhere read the live overrides.
 */
fun gamesAppsVisible(
    apps: List<InstalledApp>,
    homeKinds: Map<String, Boolean>,
    filter: GamesAppsFilter,
    query: String
): List<InstalledApp> {
    val needle = query.trim().lowercase()
    return apps.filter { app ->
        val homeIsGame = homeKinds[app.packageName] ?: app.autoGame
        val passesFilter = when (filter) {
            GamesAppsFilter.ALL -> true
            GamesAppsFilter.GAMES -> homeIsGame
            GamesAppsFilter.APPS -> !homeIsGame
        }
        passesFilter && (needle.isEmpty() || needle in app.label.lowercase())
    }
}

/** Live effective counts (games, apps) for the badges and filter pills. */
fun gamesAppsCounts(
    apps: List<InstalledApp>,
    overrides: Map<String, Boolean>
): Pair<Int, Int> {
    val games = apps.count { it.isGame(overrides) }
    return games to (apps.size - games)
}

/** Quick-settings toggle list after flipping [id]: order is the
 *  stored widget order — turning one on appends it, as the old
 *  dialog did; turning one off removes it. */
fun toggledQuickSettings(current: List<String>, id: String, shown: Boolean): List<String> =
    if (shown) {
        if (id in current) current else current + id
    } else {
        current - id
    }

/** Lock-screen widget list after flipping [option]: positions are
 *  re-sequenced by the repository on save; matching is by type +
 *  target, exactly as the old picker matched. */
fun toggledLockWidgets(
    current: List<HomeWidget>,
    option: HomeWidget,
    shown: Boolean
): List<HomeWidget> =
    if (shown) {
        if (current.any { it.type == option.type && it.target == option.target }) current
        else current + option.copy(position = current.size)
    } else {
        current.filterNot { it.type == option.type && it.target == option.target }
    }

/** Short badge text for a platform card (mockup: PS2, GC, ARC…). */
fun platformBadgeText(label: String): String {
    val special = mapOf(
        "Switch" to "SW",
        "GameCube" to "GC",
        "Arcade" to "ARC",
        "Steam / PC" to "PC",
        "Game Boy" to "GB",
        "Game Boy Color" to "GBC",
        "Master System" to "SMS",
        "Game Gear" to "GG",
        "PC Engine" to "PCE",
        "Neo Geo Pocket" to "NGP",
        "Commodore 64" to "C64",
        "Atari 2600" to "2600",
        "Xbox 360" to "360",
        "Xbox" to "XB",
        "PS Vita" to "VITA",
        "Wii U" to "WIIU"
    )
    special[label]?.let { return it }
    val words = label.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (words.size > 1) {
        words.joinToString("") { it.first().uppercaseChar().toString() }.take(4)
    } else {
        label.filter { it.isLetterOrDigit() }.take(3).uppercase()
    }
}
