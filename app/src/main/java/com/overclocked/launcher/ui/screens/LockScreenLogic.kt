package com.overclocked.launcher.ui.screens

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import com.overclocked.launcher.services.PostedNotification

/** One source-package group on the lock screen, newest notification first. */
internal data class LockNoteGroup(
    val packageName: String,
    val notes: List<PostedNotification>,
) {
    val newestMs: Long get() = notes.maxOfOrNull { it.postedMs } ?: 0L
}

internal data class LockVisibleGroup(
    val group: LockNoteGroup,
    val shown: List<PostedNotification>,
)

internal data class LockVisibleNotes(
    val groups: List<LockVisibleGroup>,
    val shownCount: Int,
    val hiddenCount: Int,
)

/**
 * Group by source package. Groups follow their newest notification;
 * items inside a group are newest first.
 */
internal fun groupLockNotifications(notes: List<PostedNotification>): List<LockNoteGroup> {
    val ordered = notes.sortedByDescending { it.postedMs }
    val map = LinkedHashMap<String, MutableList<PostedNotification>>()
    for (note in ordered) {
        map.getOrPut(note.packageName) { mutableListOf() }.add(note)
    }
    return map.map { (pkg, items) -> LockNoteGroup(pkg, items) }
        .sortedByDescending { it.newestMs }
}

/**
 * Compact view: five notifications. Each of the first four groups
 * gets one row, then leftover slots up to five go to the first shown
 * group. An expanded multi-item group shows every item, the compact
 * cap rises to six, and only one group is expanded at a time.
 * Privacy shows one "Notification" row per group.
 */
internal fun visibleLockNotifications(
    groups: List<LockNoteGroup>,
    expandedPackage: String?,
    showAll: Boolean,
    privacy: Boolean,
): LockVisibleNotes {
    if (groups.isEmpty()) return LockVisibleNotes(emptyList(), 0, 0)
    if (showAll) {
        val all = groups.map { LockVisibleGroup(it, it.notes) }
        return LockVisibleNotes(all, all.sumOf { it.shown.size }, 0)
    }
    val limit = if (expandedPackage != null) 6 else 5
    var remaining = limit
    val ordered = if (expandedPackage != null) {
        val idx = groups.indexOfFirst { it.packageName == expandedPackage }
        if (idx >= 3) listOf(groups[idx]) + groups.filterIndexed { i, _ -> i != idx } else groups
    } else {
        groups
    }
    val firstPkg = groups.firstOrNull()?.packageName
    val result = mutableListOf<LockVisibleGroup>()
    for (group in ordered) {
        if (remaining <= 0) break
        var want = when {
            privacy -> 1
            group.packageName == expandedPackage -> group.notes.size
            !privacy && group.packageName == firstPkg && group.notes.size > 1 -> 2
            else -> 1
        }
        if (!privacy && expandedPackage == null && result.size >= 4) {
            want = 1
        }
        val count = minOf(remaining, want, group.notes.size)
        if (count <= 0) continue
        result += LockVisibleGroup(group, group.notes.take(count))
        remaining -= count
    }
    val shown = result.sumOf { it.shown.size }
    val total = groups.sumOf { it.notes.size }
    return LockVisibleNotes(result, shown, (total - shown).coerceAtLeast(0))
}

internal fun lockRelativeTime(postedMs: Long, nowMs: Long): String {
    if (postedMs <= 0L) return ""
    val delta = (nowMs - postedMs).coerceAtLeast(0L)
    val minutes = delta / 60_000L
    return when {
        minutes < 1L -> "now"
        minutes < 60L -> "$minutes min"
        minutes < 24L * 60L -> "${minutes / 60L} hr"
        else -> "${minutes / (24L * 60L)} d"
    }
}

internal data class LockPrivacyPolicy(
    val hideAll: Boolean,
    val hidePrivateContent: Boolean,
)

/** Android lock-screen notification settings, plus Rift's own privacy option. */
internal fun readLockPrivacyPolicy(context: Context, riftPrivacy: Boolean): LockPrivacyPolicy {
    val show = Settings.Secure.getInt(context.contentResolver, "lock_screen_show_notifications", 1) != 0
    val allowPrivate = Settings.Secure.getInt(
        context.contentResolver,
        "lock_screen_allow_private_notifications",
        1,
    ) != 0
    return LockPrivacyPolicy(
        hideAll = !show,
        hidePrivateContent = riftPrivacy || !allowPrivate,
    )
}

internal fun filterLockNotifications(
    notes: List<PostedNotification>,
    policy: LockPrivacyPolicy,
): List<PostedNotification> {
    if (policy.hideAll) return emptyList()
    return notes.filter { it.visibility != Notification.VISIBILITY_SECRET }
}

internal fun notificationContentHidden(
    note: PostedNotification,
    policy: LockPrivacyPolicy,
): Boolean {
    if (policy.hidePrivateContent) return true
    return note.visibility == Notification.VISIBILITY_PRIVATE ||
        note.visibility == Notification.VISIBILITY_SECRET
}

internal fun lockExpandedPackage(
    group: LockNoteGroup?,
    notes: List<PostedNotification>,
    expandedPackage: String?,
    showAll: Boolean,
    privacy: Boolean,
): String? {
    if (privacy || group == null || showAll) return expandedPackage.takeIf { showAll }
    val shown = visibleLockNotifications(groupLockNotifications(notes), expandedPackage, false, false)
        .groups.firstOrNull { it.group.packageName == group.packageName }?.shown?.size ?: 0
    return when {
        group.notes.size > shown -> group.packageName
        expandedPackage == group.packageName -> expandedPackage
        else -> null
    }
}

internal fun lockNotificationsEnabled(context: Context): Boolean =
    com.overclocked.launcher.services.LauncherNotificationListener.isEnabled(context)

internal fun moveLockFocus(
    current: LockFocus,
    key: androidx.compose.ui.input.key.Key,
    notes: List<PostedNotification>,
    signedIn: Boolean,
    widgets: List<com.overclocked.launcher.data.HomeWidget>,
    tabWidgets: Boolean,
    showAll: Boolean,
    expandedPackage: String?,
    privacy: Boolean,
    notificationsOn: Boolean,
): LockFocus {
    val groups = if (notificationsOn) groupLockNotifications(notes) else emptyList()
    val visible = visibleLockNotifications(groups, expandedPackage, showAll, privacy)
    val right = buildList {
        if (tabWidgets) {
            widgets.forEach { add(LockFocus(LockFocusKind.WIDGET, widgetId = it.id)) }
        } else {
            visible.groups.forEach { g -> g.shown.forEach { add(LockFocus(LockFocusKind.NOTE, noteKey = noteKey(it))) } }
            if (visible.hiddenCount > 0 || showAll) add(LockFocus(LockFocusKind.MORE))
        }
        if (groups.isNotEmpty() && !tabWidgets) add(LockFocus(LockFocusKind.CLEAR))
        if (widgets.isNotEmpty()) {
            add(LockFocus(LockFocusKind.TAB_NOTES))
            add(LockFocus(LockFocusKind.TAB_WIDGETS))
        }
    }
    val left = buildList {
        if (signedIn) add(LockFocus(LockFocusKind.NEXUS))
        add(LockFocus(LockFocusKind.LAST))
        add(LockFocus(LockFocusKind.UNLOCK))
    }
    val onRight = right.any { it.kind == current.kind && it.noteKey == current.noteKey && it.widgetId == current.widgetId }
    when (key) {
        androidx.compose.ui.input.key.Key.DirectionLeft -> {
            if (onRight) return if (signedIn) LockFocus(LockFocusKind.NEXUS) else LockFocus(LockFocusKind.LAST)
            if (current.kind == LockFocusKind.NOW) return LockFocus(LockFocusKind.LAST)
        }
        androidx.compose.ui.input.key.Key.DirectionRight -> {
            if (current.kind == LockFocusKind.LAST) return LockFocus(LockFocusKind.NOW)
            if (!onRight && right.isNotEmpty()) return right.first()
        }
        androidx.compose.ui.input.key.Key.DirectionDown -> {
            if (current.kind == LockFocusKind.UNLOCK) return right.firstOrNull() ?: LockFocus(LockFocusKind.LAST)
            if (onRight) {
                val i = right.indexOfFirst { it.kind == current.kind && it.noteKey == current.noteKey && it.widgetId == current.widgetId }
                return if (i in 0 until right.lastIndex) right[i + 1] else LockFocus(LockFocusKind.UNLOCK)
            }
            val i = left.indexOfFirst { it.kind == current.kind }
            if (current.kind == LockFocusKind.NOW) return LockFocus(LockFocusKind.UNLOCK)
            if (i >= 0) return left[minOf(left.lastIndex, i + 1)]
        }
        androidx.compose.ui.input.key.Key.DirectionUp -> {
            if (current.kind == LockFocusKind.UNLOCK) return LockFocus(LockFocusKind.NOW)
            if (onRight) {
                val i = right.indexOfFirst { it.kind == current.kind && it.noteKey == current.noteKey && it.widgetId == current.widgetId }
                if (i > 0) return right[i - 1]
                return right.firstOrNull { it.kind == LockFocusKind.CLEAR } ?: current
            }
            if (current.kind == LockFocusKind.NOW) return LockFocus(LockFocusKind.LAST)
            val i = left.indexOfFirst { it.kind == current.kind }
            if (i > 0) return left[i - 1]
        }
    }
    return current
}

internal fun activateLockFocus(
    focus: LockFocus,
    notes: List<PostedNotification>,
    recentGame: com.overclocked.launcher.data.GameEntry?,
    widgets: List<com.overclocked.launcher.data.HomeWidget>,
    onUnlock: () -> Unit,
    onOpenNote: (String) -> Unit,
    onLaunchGame: (com.overclocked.launcher.data.GameEntry) -> Unit,
    onNexus: () -> Unit,
    onNow: () -> Unit,
    onClear: () -> Unit,
    onMore: () -> Unit,
    onTab: (Boolean) -> Unit,
) {
    when (focus.kind) {
        LockFocusKind.UNLOCK -> onUnlock()
        LockFocusKind.NOTE -> notes.firstOrNull { noteKey(it) == focus.noteKey }?.let { onOpenNote(it.packageName) }
        LockFocusKind.NEXUS -> onNexus()
        LockFocusKind.LAST -> recentGame?.let(onLaunchGame)
        LockFocusKind.NOW -> onNow()
        LockFocusKind.CLEAR -> onClear()
        LockFocusKind.MORE -> onMore()
        LockFocusKind.TAB_NOTES -> onTab(false)
        LockFocusKind.TAB_WIDGETS -> onTab(true)
        LockFocusKind.WIDGET -> recentGame?.let(onLaunchGame)
    }
}
