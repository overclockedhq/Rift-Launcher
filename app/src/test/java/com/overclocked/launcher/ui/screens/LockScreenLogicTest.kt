package com.overclocked.launcher.ui.screens

import com.overclocked.launcher.services.PostedNotification
import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenLogicTest {
    private fun n(pkg: String, title: String, ms: Long, key: String) =
        PostedNotification(pkg, title, "body", ms, key)

    @Test
    fun compactViewShowsFiveWithFirstGroupExtra() {
        val notes = listOf(
            n("rift", "a", 50, "r1"),
            n("rift", "b", 49, "r2"),
            n("discord", "c", 40, "d1"),
            n("discord", "d", 30, "d2"),
            n("discord", "e", 20, "d3"),
            n("nexus", "f", 15, "n1"),
            n("files", "g", 10, "f1"),
            n("system", "h", 5, "s1"),
        )
        val visible = visibleLockNotifications(groupLockNotifications(notes), null, false, false)
        assertEquals(5, visible.shownCount)
        assertEquals(3, visible.hiddenCount)
        assertEquals(2, visible.groups.first { it.group.packageName == "rift" }.shown.size)
        assertEquals(1, visible.groups.first { it.group.packageName == "discord" }.shown.size)
    }

    @Test
    fun expandedDiscordShowsSix() {
        val notes = listOf(
            n("rift", "a", 50, "r1"),
            n("rift", "b", 49, "r2"),
            n("discord", "c", 40, "d1"),
            n("discord", "d", 30, "d2"),
            n("discord", "e", 20, "d3"),
            n("nexus", "f", 15, "n1"),
            n("files", "g", 10, "f1"),
            n("system", "h", 5, "s1"),
        )
        val visible = visibleLockNotifications(groupLockNotifications(notes), "discord", false, false)
        assertEquals(6, visible.shownCount)
        assertEquals(2, visible.hiddenCount)
        assertEquals(3, visible.groups.first { it.group.packageName == "discord" }.shown.size)
    }
}
