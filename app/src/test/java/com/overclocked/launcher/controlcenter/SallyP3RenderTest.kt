package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
            val art = mutableMapOf<String, ImageBitmap>()
            listOf("night-camp", "hong-kong-recipe", "evo-car", "exchange", "live-your-life", "night-rider").forEach { id ->
                val bitmap = runCatching {
                    paparazzi.context.assets.open("wallpaper_previews/$id.webp").use { android.graphics.BitmapFactory.decodeStream(it) }
                }.getOrNull()
                if (bitmap != null) art["asset://wallpaper_previews/$id.webp"] = bitmap.asImageBitmap()
            }
            CompositionLocalProvider(
                LocalDensity provides Density(1f, 1f),
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalCanvasScale provides (832f / 1920f),
                LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
                com.overclocked.launcher.ui.components.LocalPreviewArtwork provides art,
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
            GamerCardStats.RecentGame("wolf", "Wolfenstein The New Order", "asset://wallpaper_previews/night-rider.webp", 0, 3),
            GamerCardStats.RecentGame("proto", "Prototype", "asset://wallpaper_previews/night-camp.webp", 0, 4),
            GamerCardStats.RecentGame("hades", "Hades", "asset://wallpaper_previews/exchange.webp", 0, 113),
            GamerCardStats.RecentGame("crack", "Crackdown", "asset://wallpaper_previews/live-your-life.webp", 0, 110),
            GamerCardStats.RecentGame("fable", "Fable II Game of the Year Edition", "asset://wallpaper_previews/hong-kong-recipe.webp", 0, 1),
            GamerCardStats.RecentGame("infamous", "inFamous", "asset://wallpaper_previews/evo-car.webp", 0, 104),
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
        NotificationsPanel(Color(0xFFE05C5C), {}, preview = notes, previewGranted = true, previewProgress = 1f, previewInline = true, previewForceFocus = true)
    }

    @Test fun notificationsDialog() = glass {
        NotificationsPanel(Color(0xFFE05C5C), {}, preview = notes, previewGranted = true, previewProgress = 1f, previewInline = false, previewForceFocus = true)
    }

    @Test fun notificationsEmpty() = glass {
        NotificationsPanel(Color(0xFFE05C5C), {}, preview = emptyList(), previewGranted = true, previewProgress = 1f, previewInline = true)
    }

    @Test fun milestonesGames() = glass {
        MilestonesRedesign(
            playtime = mapOf("game:wolf" to PlaytimeEntry(totalMinutes = 6, sessions = 1)),
            games = games,
            beatenGameIds = emptySet(),
            gameArtwork = mapOf(
                "wolf" to "asset://wallpaper_previews/night-rider.webp",
                "proto" to "asset://wallpaper_previews/night-camp.webp",
                "hades" to "asset://wallpaper_previews/exchange.webp",
                "mario" to "asset://wallpaper_previews/hong-kong-recipe.webp",
            ),
            milestoneStates = Milestones.CATALOGUE.map { def ->
                val earned = def.id == "first-launch" || def.id == "first-steps"
                Milestones.State(
                    def = def,
                    unlocked = earned,
                    progressText = if (earned) "Earned" else if (def.id == "total-10") "8.6 / 10 hrs" else "0 / ${def.threshold}",
                    progressFraction = if (earned) 1f else if (def.id == "total-10") 0.86f else 0f,
                    remainingText = if (earned) "" else "1.4 hrs to go",
                )
            },
            comebackGameIds = emptySet(),
            gameFirstSeen = emptyMap(),
            trackingStartMs = 0L,
            onRegisterEntryClaim = {},
        )
    }

    @Test fun achievements() = glass {
        AchievementsRedesign(
            games = games,
            gameArtwork = mapOf("mario" to "asset://wallpaper_previews/hong-kong-recipe.webp"),
            playtime = emptyMap(),
            focusGameId = null,
            onFocusConsumed = {},
            onRegisterEntryClaim = {},
            previewProgress = mapOf(
                "mario" to com.overclocked.launcher.data.RetroAchievements.RaGameProgress(
                    gameId = 1,
                    title = "Super Mario Sunshine",
                    achievements = listOf(
                        com.overclocked.launcher.data.RetroAchievements.RaAchievement(1, "Delfino's Dilemma", "Collect the first Shine Sprite in the Delfino Airstrip", 1, true, "Dec 13"),
                        com.overclocked.launcher.data.RetroAchievements.RaAchievement(2, "Challenger Approaching!", "Locked", 2, false),
                        com.overclocked.launcher.data.RetroAchievements.RaAchievement(3, "Boathouse Blues", "Locked", 3, false),
                        com.overclocked.launcher.data.RetroAchievements.RaAchievement(4, "Shiny Landmark", "Locked", 5, false),
                    ),
                    numDistinctPlayers = 100,
                ),
            ),
            previewDetailId = "mario",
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
            previewWallpaper = StockWallpaper("evo-car", "EVO Car", "evo.gif", 294_000),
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
