package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as AndroidDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GamerCardStats
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.ui.components.AchievementsRedesign
import com.overclocked.launcher.ui.components.GamerCardExpanded
import com.overclocked.launcher.ui.components.GamerCardPreviewData
import com.overclocked.launcher.ui.components.LocalCanvasScale
import com.overclocked.launcher.ui.components.MilestonesRedesign
import com.overclocked.launcher.ui.components.NotificationsPanel
import com.overclocked.launcher.ui.screens.HomeBackgroundRedesign
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.data.FocusOutlineStyle
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp, glass theme forced. */
class SallyP3RenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = AndroidDensity.MEDIUM,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    private fun glass(content: @Composable () -> Unit) {
        RiftThemeLive.pack = BuiltInThemes.glass
        CcRefreshFlags.glass = true
        paparazzi.snapshot {
            CompositionLocalProvider(
                LocalDensity provides Density(1f, 1f),
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalCanvasScale provides (832f / 1920f),
                LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
            }
        }
    }

    private val gamerPreview = GamerCardPreviewData(
        name = "TournamentChris",
        syncLine = "Synced across 1 handheld",
        score = 1785,
        games = 38,
        raValue = "2",
        raDetail = "TournamentChris",
        retroValue = "0",
        retroUnit = "m",
        retroDetail = "21h 25m tracked",
        recent = listOf(
            GamerCardStats.RecentGame("wolf", "Wolfenstein The New Order", null, 0, 3),
            GamerCardStats.RecentGame("proto", "Prototype", null, 0, 4),
            GamerCardStats.RecentGame("hades", "Hades", null, 0, 113),
            GamerCardStats.RecentGame("crack", "Crackdown", null, 0, 110),
            GamerCardStats.RecentGame("fable", "Fable II Game of the Year Edition", null, 0, 1),
            GamerCardStats.RecentGame("infamous", "inFamous", null, 0, 104),
        ),
        initial = "T",
    )

    private val notes = listOf(
        PostedNotification("com.overclocked.launcher", "Rift lock screen is on", "Shows over the system lock screen when the display wakes", 1_767_200_000_000, "1"),
        PostedNotification("com.overclocked.launcher", "Notification", "", 1_767_200_000_000, "2"),
        PostedNotification("com.overclocked.launcher", "Rift overlay", "Showing live metrics and toasts over other apps.", 1_767_200_000_000, "3"),
        PostedNotification("com.overclocked.launcher", "Control center edge handle", "", 1_767_200_000_000, "4"),
        PostedNotification("com.overclocked.launcher", "Library scan complete", "Your games and apps are up to date.", 1_767_200_000_000, "5"),
        PostedNotification("com.overclocked.launcher", "Rift Radio", "Now playing One of a Kind by Rios.", 1_767_200_000_000, "6"),
        PostedNotification("com.discord", "Friend sent you a message", "Want to jump into a game tonight?", 1_767_200_000_000, "7"),
    )

    private val games = listOf(
        GameEntry("wolf", "Wolfenstein The New Order EU", GameSystem.PS3, listOf("ARMSX3")),
        GameEntry("proto", "Prototype", GameSystem.XBOX360, listOf("Xendroid+")),
        GameEntry("hades", "Hades", GameSystem.SWITCH, listOf("Eden")),
        GameEntry("mario", "Super Mario Sunshine", GameSystem.GAMECUBE, listOf("Dolphin"), fileUri = "file://mario"),
    )

    @Test fun gamerCard() = glass {
        GamerCardExpanded(Color(0xFFE05C5C), {}, preview = gamerPreview, previewSettled = true)
    }

    @Test fun gamerCardFocus() = glass {
        GamerCardExpanded(Color(0xFFE05C5C), {}, preview = gamerPreview, previewSettled = true, previewFocus = 4)
    }

    @Test fun notifications() = glass {
        NotificationsPanel(Color(0xFFE05C5C), {}, preview = notes, previewGranted = true, previewProgress = 1f, previewInline = true)
    }

    @Test fun notificationsEmpty() = glass {
        NotificationsPanel(Color(0xFFE05C5C), {}, preview = emptyList(), previewGranted = true, previewProgress = 1f, previewInline = true)
    }

    @Test fun milestonesGames() = glass {
        MilestonesRedesign(
            playtime = mapOf("game:wolf" to PlaytimeEntry(totalMinutes = 6, sessions = 1)),
            games = games,
            beatenGameIds = emptySet(),
            gameArtwork = emptyMap(),
            milestoneStates = Milestones.evaluate(emptyMap(), games, emptySet()),
            comebackGameIds = emptySet(),
            gameFirstSeen = emptyMap(),
            trackingStartMs = 0L,
            onRegisterEntryClaim = {},
        )
    }

    @Test fun achievements() = glass {
        AchievementsRedesign(
            games = games,
            gameArtwork = emptyMap(),
            playtime = emptyMap(),
            focusGameId = null,
            onFocusConsumed = {},
            onRegisterEntryClaim = {},
        )
    }

    @Test fun homeBackground() = glass {
        HomeBackgroundRedesign(
            homeBackground = HomeBackground(),
            lockBackground = HomeBackground(),
            wallpapers = listOf(
                StockWallpaper("night-camp", "Night Camp", "night-camp.gif", 10_100_000),
                StockWallpaper("hong-kong-recipe", "Hong Kong Recipe", "hong-kong.gif", 11_100_000),
                StockWallpaper("evo-car", "EVO Car", "evo.gif", 294_000),
            ),
            previewWallpaper = null,
            onPreviewWallpaperChange = {},
            applyTarget = BackgroundTarget.BOTH,
            onApplyTargetChange = {},
            downloaded = { false },
            progress = emptyMap(),
            onDownload = {},
            onApply = {},
            onCancel = {},
            onBuiltIn = {},
            onPickImage = {},
            onRemoveImage = {},
            onPickGif = {},
            onRemoveGif = {},
            onDelete = {},
        )
    }

    @Test fun controlCenterGlass() {
        RiftThemeLive.pack = BuiltInThemes.glass
        CcRefreshFlags.glass = true
        paparazzi.snapshot("control-center-glass-832") {
            CompositionLocalProvider(LocalDensity provides Density(832f / 1920f, 1f)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                    ControlCenterPanel(CcMockData.ui(CcView.OPEN), CcActions(), Modifier.align(androidx.compose.ui.Alignment.CenterEnd))
                }
            }
        }
    }
}
