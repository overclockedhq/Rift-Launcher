package com.overclocked.launcher.data

/**
 * Dual-source home widgets (home refresh phase 6, Dec 19, 2026):
 * three widgets carry a per-widget source choice, stored in the
 * widget target exactly like the Clock's "12h" and Thermals' "F"
 * per-widget options:
 *
 * - Next unlock (RA_NEXT_UNLOCK): "" = RetroAchievements (the
 *   default, so existing placements are unchanged),
 *   [NEXT_UNLOCK_MILESTONES_TARGET] = Rift milestones (phase 5).
 * - Achievement points (ACHIEVEMENT_POINTS): "" =
 *   RetroAchievements points (default), [POINTS_RIFT_TARGET] =
 *   Rift points. Small/Medium show the chosen source; Large
 *   always shows both side by side with combined totals.
 * - Achievements per game (ACHIEVEMENT_GAME): the target is the
 *   game id, with [ACHIEVEMENT_GAME_MILESTONES_SUFFIX] appended
 *   for the milestones source (the Pick for me "|unplayed"
 *   suffix pattern). No suffix = achievements (default).
 *
 * Each dual-source widget may be placed twice on a page — once
 * per source. Placement uniqueness is keyed by widget + source
 * (per game + source for the per-game widget), never by widget
 * alone: [dualSourceKey] is that key, [missingDualSourceTarget]
 * names the source a fresh placement should take, and
 * [retargetWithSourceSwap] keeps a Y-sheet source change from
 * ever creating a duplicate (the two placements swap sources).
 */

/** Next unlock target value for the Rift milestones source. */
const val NEXT_UNLOCK_MILESTONES_TARGET = "milestones"

/** Achievement points target value for the Rift points source. */
const val POINTS_RIFT_TARGET = "rift"

/** Per-game achievements target suffix for the milestones source. */
const val ACHIEVEMENT_GAME_MILESTONES_SUFFIX = "|milestones"

/** True when a Next unlock target selects Rift milestones. */
fun nextUnlockMilestones(target: String): Boolean =
    target == NEXT_UNLOCK_MILESTONES_TARGET

/** True when an Achievement points target selects Rift points. */
fun pointsRiftSource(target: String): Boolean =
    target == POINTS_RIFT_TARGET

/**
 * Fix round (Dec 19, 2026, Note 9): an explicit art-face pick
 * for a per-game achievements widget rides the target as a
 * trailing "|face:icon" / "|face:box" / "|face:hero" segment,
 * after the milestones suffix. No segment = Auto (the face
 * follows the tile size: S icon, M box art, L hero + logo).
 * The face never affects the dual-source key.
 */
fun achievementGameFace(target: String): String? =
    target.split("|").firstOrNull { it.startsWith("face:") }
        ?.removePrefix("face:")?.takeIf { it == "icon" || it == "box" || it == "hero" }

/** The stored target for a per-game achievements widget. */
fun achievementGameTarget(gameId: String, milestones: Boolean, face: String? = null): String =
    gameId + (if (milestones) ACHIEVEMENT_GAME_MILESTONES_SUFFIX else "") +
        (face?.let { "|face:$it" } ?: "")

/**
 * Splits a per-game achievements target into (gameId,
 * milestonesSource). The suffix is matched with endsWith and
 * stripped with removeSuffix, so a game id that merely contains
 * "|" elsewhere survives intact.
 */
fun parseAchievementGameTarget(target: String): Pair<String, Boolean> {
    val noFace = target.split("|")
        .filterNot { it.startsWith("face:") }
        .joinToString("|")
    return if (noFace.endsWith(ACHIEVEMENT_GAME_MILESTONES_SUFFIX)) {
        noFace.removeSuffix(ACHIEVEMENT_GAME_MILESTONES_SUFFIX) to true
    } else {
        noFace to false
    }
}

/**
 * The placement-uniqueness key for a dual-source widget, or null
 * for widgets without sources. Two placements collide exactly
 * when their keys are equal (same widget, same source — and for
 * the per-game widget, same game). Unknown target values read
 * as the default source, so a legacy or hand-edited target can
 * never mint a third "source".
 */
fun dualSourceKey(type: HomeWidgetType, target: String): String? = when (type) {
    HomeWidgetType.RA_NEXT_UNLOCK ->
        "next:" + if (nextUnlockMilestones(target)) "milestones" else "achievements"
    HomeWidgetType.ACHIEVEMENT_POINTS ->
        "points:" + if (pointsRiftSource(target)) "rift" else "ra"
    HomeWidgetType.ACHIEVEMENT_GAME -> {
        val (gameId, milestones) = parseAchievementGameTarget(target)
        "ach-game:$gameId:" + if (milestones) "milestones" else "achievements"
    }
    else -> null
}

/**
 * The target a fresh placement of a dual-source widget should
 * take given the targets already placed on the page, or null
 * when both sources are already placed (the picker blocks with
 * "Already on your home" only then). The first placement takes
 * the default source; the second takes the other one
 * (Achievements first, then Milestones — Chris's mockup flow).
 * [gameId] is required for the per-game widget and ignored
 * otherwise.
 */
fun missingDualSourceTarget(
    type: HomeWidgetType,
    placedTargets: Collection<String>,
    gameId: String? = null
): String? {
    val placedKeys = placedTargets.mapNotNull { dualSourceKey(type, it) }.toSet()
    return when (type) {
        HomeWidgetType.RA_NEXT_UNLOCK -> when {
            dualSourceKey(type, "") !in placedKeys -> ""
            dualSourceKey(type, NEXT_UNLOCK_MILESTONES_TARGET) !in placedKeys ->
                NEXT_UNLOCK_MILESTONES_TARGET
            else -> null
        }
        HomeWidgetType.ACHIEVEMENT_POINTS -> when {
            dualSourceKey(type, "") !in placedKeys -> ""
            dualSourceKey(type, POINTS_RIFT_TARGET) !in placedKeys ->
                POINTS_RIFT_TARGET
            else -> null
        }
        HomeWidgetType.ACHIEVEMENT_GAME -> {
            val id = gameId ?: return null
            when {
                dualSourceKey(type, achievementGameTarget(id, false)) !in placedKeys ->
                    achievementGameTarget(id, false)
                dualSourceKey(type, achievementGameTarget(id, true)) !in placedKeys ->
                    achievementGameTarget(id, true)
                else -> null
            }
        }
        else -> null
    }
}

/**
 * Applies a target change to [widgetId] in [widgets], swapping
 * targets (and labels, which follow the target) with the other
 * placement when the new target's dual-source key is already
 * taken on the same page — a Y-sheet source change therefore
 * exchanges the two placements' sources instead of ever
 * creating a duplicate. Non-dual widgets and collision-free
 * changes behave exactly like a plain retarget. Pure, so the
 * repository's retarget path and the unit tests share it.
 */
fun retargetWithSourceSwap(
    widgets: List<HomeWidget>,
    widgetId: String,
    target: String,
    label: String
): List<HomeWidget> {
    val widget = widgets.firstOrNull { it.id == widgetId } ?: return widgets
    val newKey = dualSourceKey(widget.type, target)
    val collider = if (newKey == null) null else widgets.firstOrNull { other ->
        other.id != widgetId && other.page == widget.page &&
            dualSourceKey(other.type, other.target) == newKey
    }
    return widgets.map { current ->
        when {
            current.id == widgetId -> current.copy(target = target, label = label)
            collider != null && current.id == collider.id ->
                current.copy(target = widget.target, label = widget.label)
            else -> current
        }
    }
}

/**
 * Photo widget fit (widget-conformance fix round, Dec 19,
 * 2026): the target is the picked image URI; the
 * [PHOTO_FIT_SUFFIX] suffix switches the face from Fill
 * (crop, the default every existing placement already
 * shows) to Fit (whole photo, letterboxed). Same suffix
 * pattern as the per-game milestones source, so the X
 * Fit / Fill action persists through the ordinary widget
 * retarget path with no new storage.
 */
const val PHOTO_FIT_SUFFIX = "|fit"

/** The stored target for a photo widget showing [uri] with the given fit. */
fun photoTarget(uri: String, fit: Boolean): String =
    uri + if (fit) PHOTO_FIT_SUFFIX else ""

/** Splits a photo target into (imageUri, fitWholePhoto). */
fun parsePhotoTarget(target: String): Pair<String, Boolean> =
    if (target.endsWith(PHOTO_FIT_SUFFIX)) {
        target.removeSuffix(PHOTO_FIT_SUFFIX) to true
    } else {
        target to false
    }
