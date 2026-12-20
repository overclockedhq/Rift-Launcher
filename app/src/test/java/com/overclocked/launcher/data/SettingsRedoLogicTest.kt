package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dec 16, 2026 Settings redos: pure rules behind the six screens. */
class SettingsRedoLogicTest {

    @Test fun displayPercentRoundTripsThroughScale() {
        assertEquals(100, uiDisplayPercent(LauncherRepository.DEFAULT_UI_SCALE))
        UI_SIZE_QUICK_STOPS.forEach { stop ->
            assertEquals(stop, uiDisplayPercent(uiScaleForDisplayPercent(stop)))
        }
    }

    @Test fun fineSliderBoundsCoverMockupRangeAndOldCeiling() {
        assertEquals(85, UI_SIZE_FINE_MIN_PERCENT)
        assertEquals(133, UI_SIZE_FINE_MAX_PERCENT)
        // Every quick stop sits inside the fine range.
        UI_SIZE_QUICK_STOPS.forEach { stop ->
            assertTrue(stop in UI_SIZE_FINE_MIN_PERCENT..UI_SIZE_FINE_MAX_PERCENT)
        }
        // Out-of-range percents clamp instead of escaping the stored range.
        assertEquals(LauncherRepository.MIN_UI_SCALE, uiScaleForDisplayPercent(10))
        assertEquals(LauncherRepository.MAX_UI_SCALE, uiScaleForDisplayPercent(500))
    }

    private fun app(pkg: String, label: String, autoGame: Boolean) =
        InstalledApp(packageName = pkg, label = label, category = AppCategory.OTHER, autoGame = autoGame)

    @Test fun gamesAppsGroupingFreezesAtPageOpen() {
        val apps = listOf(
            app("a.game", "Alpha Game", autoGame = true),
            app("b.app", "Beta App", autoGame = false),
            app("c.app", "Gamma App", autoGame = false)
        )
        val home = gamesAppsHomeKinds(apps, emptyMap())
        // The user flips Beta to a game mid-visit: membership (filter
        // + cards) still follows the frozen home kind…
        val overrides = mapOf("b.app" to true)
        assertEquals(
            listOf("a.game"),
            gamesAppsVisible(apps, home, GamesAppsFilter.GAMES, "").map { it.packageName }
        )
        assertEquals(
            listOf("b.app", "c.app"),
            gamesAppsVisible(apps, home, GamesAppsFilter.APPS, "").map { it.packageName }
        )
        // …while the live counts already reflect the flip.
        assertEquals(2 to 1, gamesAppsCounts(apps, overrides))
        // Re-entry re-homes: a fresh snapshot puts Beta with the games.
        val rehomed = gamesAppsHomeKinds(apps, overrides)
        assertEquals(
            listOf("a.game", "b.app"),
            gamesAppsVisible(apps, rehomed, GamesAppsFilter.GAMES, "").map { it.packageName }
        )
    }

    @Test fun gamesAppsSearchCombinesWithFilter() {
        val apps = listOf(
            app("a.game", "RetroArch", autoGame = true),
            app("b.app", "Retro Files", autoGame = false),
            app("c.app", "Chrome", autoGame = false)
        )
        val home = gamesAppsHomeKinds(apps, emptyMap())
        assertEquals(
            listOf("a.game", "b.app"),
            gamesAppsVisible(apps, home, GamesAppsFilter.ALL, "retro").map { it.packageName }
        )
        assertEquals(
            listOf("b.app"),
            gamesAppsVisible(apps, home, GamesAppsFilter.APPS, "RETRO").map { it.packageName }
        )
        assertTrue(gamesAppsVisible(apps, home, GamesAppsFilter.ALL, "zzz").isEmpty())
    }

    @Test fun quickSettingsToggleKeepsStoredOrder() {
        val start = listOf("wifi", "dnd")
        assertEquals(listOf("wifi", "dnd", "flashlight"), toggledQuickSettings(start, "flashlight", shown = true))
        assertEquals(start, toggledQuickSettings(start, "wifi", shown = true))
        assertEquals(listOf("dnd"), toggledQuickSettings(start, "wifi", shown = false))
        assertEquals(start, toggledQuickSettings(start, "bluetooth", shown = false))
    }

    @Test fun lockWidgetToggleMatchesByTypeAndTarget() {
        // Dec 19, 2026: the lock battery option is Battery
        // Forecast (the plain Battery widget was removed).
        val battery = HomeWidget(id = "lock-battery", type = HomeWidgetType.BATTERY_FORECAST, label = "Battery forecast", target = "", position = 4)
        val storage = HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 5)
        val on = toggledLockWidgets(emptyList(), battery, shown = true)
        assertEquals(1, on.size)
        // Same type, different target is a different widget.
        val both = toggledLockWidgets(on, storage, shown = true)
        assertEquals(2, both.size)
        // Turning an already-on widget on again is a no-op.
        assertEquals(both, toggledLockWidgets(both, battery, shown = true))
        assertEquals(listOf(storage), toggledLockWidgets(both, battery, shown = false).map { it.copy(position = storage.position) })
    }

    @Test fun platformBadgesMatchMockupStyle() {
        assertEquals("PS2", platformBadgeText("PS2"))
        assertEquals("GC", platformBadgeText("GameCube"))
        assertEquals("ARC", platformBadgeText("Arcade"))
        assertEquals("PC", platformBadgeText("Steam / PC"))
        assertEquals("3DS", platformBadgeText("3DS"))
        assertEquals("GBC", platformBadgeText("Game Boy Color"))
        assertEquals("SW", platformBadgeText("Switch"))
    }

    @Test fun underlineStyleParsesAndLegacyStylesSurvive() {
        assertEquals(FocusOutlineStyle.UNDERLINE, FocusOutlineStyle.valueOf("UNDERLINE"))
        assertEquals("Underline", FocusOutlineStyle.UNDERLINE.label)
        // Stored pre-redo values still parse.
        assertEquals(FocusOutlineStyle.PARTIAL, FocusOutlineStyle.valueOf("PARTIAL"))
    }
}
