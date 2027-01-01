package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.components.KitAppFace
import com.overclocked.launcher.ui.components.KitBatteryFace
import com.overclocked.launcher.ui.components.KitClockFace
import com.overclocked.launcher.ui.components.KitDriveFace
import com.overclocked.launcher.ui.components.KitGameFace
import com.overclocked.launcher.ui.components.KitGamesFace
import com.overclocked.launcher.ui.components.KitJumpFace
import com.overclocked.launcher.ui.components.KitPickFace
import com.overclocked.launcher.ui.components.KitTempsFace
import com.overclocked.launcher.ui.components.WidgetPickerRedesign
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.homeKitSurface
import com.overclocked.launcher.ui.components.kitSans
import com.overclocked.launcher.ui.components.kitTitle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class WidgetKitRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = Density.MEDIUM,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    @Before
    fun glass() {
        applyLiveTokens(BuiltInThemes.glass)
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
                }
            }
        }
    }

    @Test fun homeDown() = shoot("home-down-832") { HomeKitScene(layout = "Down") }
    @Test fun homePages() = shoot("home-pages-832") { HomeKitScene(layout = "Pages") }
    @Test fun homeRight() = shoot("home-right-832") { HomeKitScene(layout = "Right") }

    @Test fun picker() = shoot("widget-picker-832") { PickerScene("picker") }
    @Test fun pickerNextUnlock() = shoot("widget-picker-next-unlock-832") { PickerScene("picker", "ra-next") }
    @Test fun pickerResize() = shoot("widget-resize-832") { PickerScene("resize") }
    @Test fun pickerWallpaper() = shoot("widget-wallpaper-832") { PickerScene("wallpaper") }
    @Test fun pickerDropped() = shoot("widget-dropped-832") { PickerScene("dropped") }

    @Test fun pickerOpenMid() = shoot("widget-picker-enter-832") { PickerScene("picker") }
    @Test fun dropMid() = shoot("widget-drop-mid-832") { PickerScene("dropped") }
}

@Composable
private fun HomeKitScene(layout: String) {
    Column(Modifier.fillMaxSize().padding(horizontal = canvasPx(48f))) {
        Row(Modifier.fillMaxWidth().height(canvasPx(88f)), verticalAlignment = Alignment.CenterVertically) {
            Text("Good evening, TournamentChris", style = kitTitle(30f, 500))
            Spacer(Modifier.width(canvasPx(24f)))
            Text("Wednesday, Dec 30", style = kitSans(17f, 400, Color(0xFF8F8D99)))
            Spacer(Modifier.weight(1f))
            Text("LAYOUT", style = kitSans(13f, 500, Color(0xFF8F8D99)))
            Spacer(Modifier.width(canvasPx(16f)))
            listOf("Down", "Right", "Pages").forEach { tab ->
                Text(tab, style = kitSans(17f, 500, if (tab == layout) Color(0xFFF2F1F5) else Color(0xFF8F8D99)), modifier = Modifier.padding(horizontal = canvasPx(12f)))
            }
            Spacer(Modifier.width(canvasPx(24f)))
            Text("23:41", style = kitTitle(19f, 500))
        }
        val gap = canvasPx(8f)
        Column(Modifier.weight(1f).padding(bottom = canvasPx(16f))) {
            Box(Modifier.fillMaxWidth().weight(3f).padding(gap).homeKitSurface()) {
                KitJumpFace(
                    12, 3, "Moonlight", "Android game · Played today · 4m played", true, null,
                    listOf(
                        Triple("BachataS4", "Android · today", null),
                        Triple("DroidDeck", "Android · today", null),
                        Triple("iw4L", "Android · today", null),
                        Triple("ARMSX3", "Android · today", null),
                    ),
                    "Resume",
                )
            }
            Row(Modifier.fillMaxWidth().weight(2f)) {
                Column(Modifier.weight(4f)) {
                    Row(Modifier.weight(1f)) {
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitAppFace(2, 1, "File Explorer", "Files", null) }
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitGameFace(2, 1, "Midnight Club 3", "PSP", "", null) }
                    }
                    Row(Modifier.weight(1f)) {
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitAppFace(2, 1, "Brave", "Browser", null) }
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitGameFace(2, 1, "Hollow Knight", "Switch", "", null) }
                    }
                }
                Box(Modifier.weight(4f).padding(gap).homeKitSurface()) { KitGamesFace(4, 3, 54, List(8) { null }) }
                Column(Modifier.weight(4f)) {
                    Row(Modifier.weight(1f)) {
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitBatteryFace(2, 2, 53, "~12h 56m left", false) }
                        Box(Modifier.weight(1f).padding(gap).homeKitSurface()) { KitPickFace(2, 2, "Cyberpunk 2077", "Steam / PC", null) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Box(Modifier.weight(4f).padding(gap).homeKitSurface()) {
                    KitTempsFace(4, 1, "46", "42", "30", "54", "Normal", 0.46f, 0.42f, 0.30f, 0.54f)
                }
                Box(Modifier.weight(4f).padding(gap).homeKitSurface()) { KitDriveFace(4, 1, "Balanced") }
                Spacer(Modifier.weight(4f))
            }
        }
    }
}

@Composable
private fun PickerScene(screen: String, selectedId: String? = null) {
    WidgetPickerRedesign(
        games = Fake.games,
        apps = Fake.apps,
        widgets = Fake.widgets.filter { it.type.name != "CLOCK" },
        jumpBackInGame = Fake.games.first(),
        gameArtwork = Fake.art,
        gameHeroArtwork = Fake.art,
        homeBackground = HomeBackground(),
        controllerType = ControllerType.XBOX_360,
        onBuiltInBackgroundSelected = {},
        onStockBackgroundSelected = { _, _ -> },
        onAddClock = { _, _ -> },
        onPickPhoto = { _, _ -> },
        onAddGame = { _, _, _ -> },
        onAddHero = { _, _, _ -> },
        onAddJumpBackIn = { _, _ -> },
        onAddFavorites = { _, _ -> },
        onAddApp = { _, _, _ -> },
        onAddPlaytime = { _, _ -> },
        onAddGames = { _, _ -> },
        onAddStorageStat = { _, _ -> },
        onAddDriveModes = { _, _ -> },
        onAddAchievementPoints = { _, _, _ -> },
        onAddAchievementGame = { _, _, _, _ -> },
        onAddStorage = { _, _ -> },
        onAddUpdates = { _, _ -> },
        onAddBatteryForecast = { _, _ -> },
        onAddTodaySession = { _, _ -> },
        onAddThermals = { _, _ -> },
        onAddQuickToggles = { _, _ -> },
        onAddRecentCaptures = { _, _ -> },
        onAddRaNextUnlock = { _, _, _ -> },
        onAddUpNext = { _, _, _ -> },
        onAddPickForMe = { _, _ -> },
        onAddFreeThisWeek = { _, _ -> },
        onDismiss = {},
        previewScreen = screen,
        previewAnimate = false,
        embedded = true,
        previewSelectedId = selectedId,
    )
}
