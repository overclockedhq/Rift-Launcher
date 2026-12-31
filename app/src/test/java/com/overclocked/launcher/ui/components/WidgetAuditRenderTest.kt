package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Fake
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.components.LocalPreviewArtwork
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Home widget kit faces at 832x468 with glass forced. */
class WidgetAuditRenderTest {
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
            CompositionLocalProvider(
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalPreviewArtwork provides mapOf(Fake.keyart to ImageBitmap.imageResource(R.drawable.preview_keyart)),
            ) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116)).padding(12.dp)) { content() }
                }
            }
        }
    }

    @Composable
    private fun Tile(modifier: Modifier, content: @Composable () -> Unit) {
        Box(modifier.homeKitSurface()) { content() }
    }

    @Test fun homeWidgets() = shoot("widget-audit-832") {
        val art = ImageBitmap.imageResource(R.drawable.preview_keyart)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Tile(Modifier.fillMaxWidth().height(150.dp)) {
                KitJumpFace(
                    12, 3, "Moonlight", "Android game · Played today · 4m played", true, art,
                    listOf(
                        Triple("BachataS4", "Android · today", art),
                        Triple("DroidDeck", "Android · today", art),
                        Triple("iw4L", "Android · today", art),
                        Triple("ARMSX3", "Android · today", art),
                    ),
                    "Resume",
                )
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(Modifier.weight(1.1f).fillMaxSize()) {
                    KitGamesFace(4, 3, 54, emptyList(), Fake.games, Fake.games.associate { it.id to Fake.keyart }, Fake.art)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tile(Modifier.weight(1f).fillMaxSize()) { KitBatteryFace(2, 2, 53, "~12h 56m left", false) }
                        Tile(Modifier.weight(1f).fillMaxSize()) { KitPickFace(2, 2, "Cyberpunk 2077", "Steam / PC", art) }
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tile(Modifier.weight(1f).fillMaxSize()) { KitAppFace(2, 1, "File Explorer", "Files", null) }
                        Tile(Modifier.weight(1f).fillMaxSize()) { KitGameFace(2, 2, "Midnight Club 3", "PSP", "", art) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(Modifier.weight(1f).fillMaxSize()) {
                    KitTempsFace(4, 1, "46", "42", "30", "54", "Normal", 0.46f, 0.42f, 0.30f, 0.54f)
                }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitDriveFace(4, 1, "Balanced") }
            }
        }
    }

    @Test fun otherWidgets() = shoot("widget-audit-other-832") {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(Modifier.weight(1f).fillMaxSize()) { KitClockFace(4, 2, "11:41", null, "Wednesday", "December 30") }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitTodayFace(3, 2, "1h 12m", "2h", 0.6f) }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitStorageStatFace(2, 2, "42", "128 GB", 0.67f) }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(Modifier.weight(1f).fillMaxSize()) {
                    KitShelfFace("Favorites", "3 shown", listOf("Hollow Knight" to null, "Brave" to null, "Files" to null), 6, 2, 3)
                }
                Tile(Modifier.weight(1f).fillMaxSize()) {
                    KitListFace("Most Played", "All time", listOf(Triple("Astro Chain", "Switch", "4h"), Triple("Evil West", "Switch", "2h")), 6, 2)
                }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitPointsFace(4, 2, "1200", "340") }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(Modifier.weight(1f).fillMaxSize()) { KitHeroFace(6, 2, "Astro Chain", "Switch", "4h played", null) }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitUpdatesFace(4, 2, 2, emptyList()) }
                Tile(Modifier.weight(1f).fillMaxSize()) { KitTogglesFace(4, 2, listOf("Wi-Fi" to true, "Bluetooth" to true, "Fan" to false, "120 Hz" to true)) }
            }
        }
    }
}
