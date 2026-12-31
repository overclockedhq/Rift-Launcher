package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GamerCardStats
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.ui.components.AllAppsMenuSheet
import com.overclocked.launcher.ui.components.CcGamerCardPanel
import com.overclocked.launcher.ui.components.CcGamerCardPreview
import com.overclocked.launcher.ui.theme.LocalAccentColor
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced on. */
class SallySubpanelRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = com.android.resources.Density.MEDIUM,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    @Before
    fun glass() {
        RiftThemeLive.pack = BuiltInThemes.glass
        CcRefreshFlags.glass = true
        CcRefreshFlags.reduceMotion = true
    }

    private val accent = Color(0xFFE05C5C)

    @Test
    fun allAppsIconFlightMid() = paparazzi.snapshot("all-apps-icon-flight-mid-832") {
        GlassFrame {
            AllAppsMenuSheet(
                app = InstalledApp("com.activision.callofduty.shooter", "Call of Duty", AppCategory.GAMES, autoGame = true),
                isFavorite = false,
                isGame = true,
                isPinned = false,
                hasCustomArtwork = true,
                onLaunch = {}, onToggleFavorite = {}, onTogglePin = {}, onEditArtwork = {},
                onEditMetadata = {}, onSetGame = {}, onSetCategory = {}, onResetArtwork = {},
                onAppInfo = {}, onUninstall = {}, onDismiss = {},
                sourceBounds = androidx.compose.ui.geometry.Rect(92f, 268f, 168f, 344f),
                previewHeaderBounds = androidx.compose.ui.geometry.Rect(40f, 78f, 86f, 124f),
                previewSettled = true,
                previewFocus = "launch",
                previewFlight = 0.5f,
            )
        }
    }

    @Test
    fun allAppsSheetLaunch() = paparazzi.snapshot("all-apps-sheet-832") {
        GlassFrame {
            AllAppsMenuSheet(
                app = InstalledApp("com.activision.callofduty.shooter", "Call of Duty", AppCategory.GAMES, autoGame = true),
                isFavorite = false,
                isGame = true,
                isPinned = false,
                hasCustomArtwork = true,
                onLaunch = {}, onToggleFavorite = {}, onTogglePin = {}, onEditArtwork = {},
                onEditMetadata = {}, onSetGame = {}, onSetCategory = {}, onResetArtwork = {},
                onAppInfo = {}, onUninstall = {}, onDismiss = {},
                previewSettled = true, previewFocus = "launch",
            )
        }
    }

    @Test
    fun allAppsSheetEditFocused() = paparazzi.snapshot("all-apps-edit-focused-832") {
        GlassFrame {
            AllAppsMenuSheet(
                app = InstalledApp("com.activision.callofduty.shooter", "Call of Duty", AppCategory.GAMES, autoGame = true),
                isFavorite = true,
                isGame = true,
                isPinned = true,
                hasCustomArtwork = true,
                onLaunch = {}, onToggleFavorite = {}, onTogglePin = {}, onEditArtwork = {},
                onEditMetadata = {}, onSetGame = {}, onSetCategory = {}, onResetArtwork = {},
                onAppInfo = {}, onUninstall = {}, onDismiss = {},
                previewSettled = true, previewFocus = "art",
            )
        }
    }

    @Test
    fun allAppsSheetCategoryExpanded() = paparazzi.snapshot("all-apps-category-expanded-832") {
        GlassFrame {
            AllAppsMenuSheet(
                app = InstalledApp("com.activision.callofduty.shooter", "Call of Duty", AppCategory.GAMES, autoGame = true),
                isFavorite = true,
                isGame = true,
                isPinned = true,
                hasCustomArtwork = true,
                onLaunch = {}, onToggleFavorite = {}, onTogglePin = {}, onEditArtwork = {},
                onEditMetadata = {}, onSetGame = {}, onSetCategory = {}, onResetArtwork = {},
                onAppInfo = {}, onUninstall = {}, onDismiss = {},
                previewSettled = true, previewFocus = "category-seg", previewExpandCategory = true,
            )
        }
    }

    @Test
    fun joystickLightBoth() = paparazzi.snapshot("joystick-light-832") {
        CcFrame {
            ControlCenterPanel(
                stickUi(
                    left = 0xFF2A2A, right = 0xFF2A2A, bright = 0.12f,
                    target = JoystickLight.Target.BOTH, leftOn = true, rightOn = true,
                ),
                CcActions(),
                Modifier.align(Alignment.CenterEnd),
            )
        }
    }

    @Test
    fun joystickLightPerStick() = paparazzi.snapshot("joystick-per-stick-832") {
        CcFrame {
            ControlCenterPanel(
                stickUi(
                    left = 0x2A6BFF, right = 0xFF8C1A, bright = 0.12f,
                    target = JoystickLight.Target.LEFT, leftOn = true, rightOn = true,
                ),
                CcActions(),
                Modifier.align(Alignment.CenterEnd),
            )
        }
    }

    @Test
    fun gamerCardPanel() = paparazzi.snapshot("gamer-card-panel-832") {
        CcFrame {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(870.dp)
                    .fillMaxSize()
                    .background(Color(0xFF121116)),
            ) {
                    CcGamerCardPanel(
                        accent = accent,
                        onClose = {},
                        previewSettled = true,
                        preview = CcGamerCardPreview(
                            name = "TournamentChris",
                            handle = "Overclocked_Chris",
                            founder = true,
                            device = "AYN Odin 3",
                            syncedHandhelds = 1,
                            score = 1785,
                            rankLabel = "#2 of 14 friends",
                            raPoints = 2,
                            raUser = "TournamentChris",
                            friends = 14,
                            friendsOnline = 3,
                            unread = 2,
                            milestonesUnlocked = 20,
                            milestonesTotal = 62,
                            streak = 3,
                            bestStreak = 13,
                            nextTitle = "Time Well Spent",
                            nextProgress = "8.6 / 10 hrs",
                            nextFraction = 0.86f,
                            riftPoints = 1785,
                            retroShelf = "21h 25m",
                            achievements = listOf(
                                Triple("Time Well Spent", "Hades · 2 days ago", "+25"),
                                Triple("First Blood", "Crackdown · 4 days ago", "+10"),
                                Triple("Collector", "Prototype · 1 week ago", "+15"),
                            ),
                            recent = listOf(
                                GamerCardStats.RecentGame("1", "Wolfenstein: The New Order", null, System.currentTimeMillis() - 2 * 3_600_000, 200, "PC"),
                                GamerCardStats.RecentGame("2", "Prototype", null, System.currentTimeMillis() - 86_400_000, 250, "PC"),
                                GamerCardStats.RecentGame("3", "Hades", null, System.currentTimeMillis() - 86_400_000, 200, "PC"),
                                GamerCardStats.RecentGame("4", "Crackdown", null, System.currentTimeMillis() - 3 * 86_400_000, 210, "PC"),
                                GamerCardStats.RecentGame("5", "Fable II Game of the Year Edition", null, System.currentTimeMillis() - 5 * 86_400_000, 300, "PC"),
                                GamerCardStats.RecentGame("6", "inFamous", null, System.currentTimeMillis() - 7 * 86_400_000, 104, "PC"),
                            ),
                            gamesPlayed = 38,
                            trackedLabel = "21h 25m tracked",
                        ),
                    )
            }
        }
    }

    @Composable
    private fun GlassFrame(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalAccentColor provides accent) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
        }
    }

    @Composable
    private fun CcFrame(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
        CompositionLocalProvider(
            LocalDensity provides Density(832f / 1920f, 1f),
            LocalAccentColor provides accent,
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116)), content = content)
        }
    }

    private fun stickUi(
        left: Int,
        right: Int,
        bright: Float,
        target: JoystickLight.Target,
        leftOn: Boolean,
        rightOn: Boolean,
    ) = CcMockData.ui(CcView.OPEN).copy(
        stickDetail = true,
        stick = JoystickLight.State(
            on = leftOn || rightOn,
            target = target,
            brightness = bright,
            color = left,
            colorSupported = true,
            brightnessSupported = true,
            rightColor = right,
            leftOn = leftOn,
            rightOn = rightOn,
            saturation = 1f,
            vividness = 1f,
            leftBase = left,
            rightBase = right,
        ),
        launcherAccent = 0xFFE05C5C,
    )
}
