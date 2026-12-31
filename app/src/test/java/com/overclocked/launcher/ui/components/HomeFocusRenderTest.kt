package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Focused Home widgets at 832x468 with the glass theme and the full Home ring. */
class HomeFocusRenderTest {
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
                LocalFocusOutlineStyle provides FocusOutlineStyle.FULL,
                LocalReduceEffects provides true,
            ) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116)).padding(18.dp)) { content() }
                }
            }
        }
    }

    @Composable
    private fun FocusedTile(modifier: Modifier, content: @Composable () -> Unit) {
        Box(
            modifier.graphicsLayer {
                translationY = -2.dp.toPx()
                clip = false
            },
        ) {
            Box(Modifier.fillMaxSize().homeKitSurface()) { content() }
            Box(Modifier.fillMaxSize().focusOutline(12.dp, focused = true))
        }
    }

    @Test fun jumpFocused() = shoot("focus-jump-832") {
        FocusedTile(Modifier.fillMaxWidth().height(200.dp)) {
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
    }

    @Test fun allGamesFocused() = shoot("focus-all-games-832") {
        FocusedTile(Modifier.width(280.dp).height(220.dp)) {
            KitGamesFace(4, 3, 54, List(8) { null })
        }
    }

    @Test fun batteryFocused() = shoot("focus-battery-832") {
        FocusedTile(Modifier.width(180.dp).height(160.dp)) {
            KitBatteryFace(2, 2, 53, "~12h 56m left", false)
        }
    }

    @Test fun pickFocused() = shoot("focus-pick-832") {
        FocusedTile(Modifier.width(180.dp).height(160.dp)) {
            KitPickFace(2, 2, "Cyberpunk 2077", "Steam / PC", null)
        }
    }

    @Test fun tempsFocused() = shoot("focus-temps-832") {
        FocusedTile(Modifier.fillMaxWidth().height(90.dp)) {
            KitTempsFace(4, 1, "46", "42", "30", "54", "Normal", 0.46f, 0.42f, 0.30f, 0.54f)
        }
    }

    @Test fun pinsFocused() = shoot("focus-pins-832") {
        Row(Modifier.fillMaxWidth()) {
            FocusedTile(Modifier.weight(1f).height(90.dp).padding(end = 8.dp)) {
                KitAppFace(2, 1, "File Explorer", "Files", null)
            }
            FocusedTile(Modifier.weight(1f).height(90.dp)) {
                KitGameFace(2, 1, "Midnight Club 3", "PSP", "", null)
            }
        }
    }

    @Test fun driveFocused() = shoot("focus-drive-832") {
        FocusedTile(Modifier.fillMaxWidth().height(80.dp)) {
            KitDriveFace(4, 1, "Balanced")
        }
    }

    @Test fun otherWidgetsFocused() = shoot("focus-other-widgets-832") {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                FocusedTile(Modifier.weight(1f).padding(4.dp)) { KitClockFace(4, 2, "11:41", null, "Wednesday", "December 30") }
                FocusedTile(Modifier.weight(1f).padding(4.dp)) { KitTodayFace(3, 2, "1h 12m", "2h", 0.6f) }
                FocusedTile(Modifier.weight(1f).padding(4.dp)) { KitStorageStatFace(2, 2, "42", "128 GB", 0.67f) }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                FocusedTile(Modifier.weight(1f).padding(4.dp)) {
                    KitShelfFace("Favorites", "3 shown", listOf("Hollow Knight" to null, "Brave" to null, "Files" to null), 6, 2, 3)
                }
                FocusedTile(Modifier.weight(1f).padding(4.dp)) {
                    KitListFace("Most Played", "All time", listOf(Triple("Astro Chain", "Switch", "4h"), Triple("Evil West", "Switch", "2h")), 6, 2)
                }
                FocusedTile(Modifier.weight(1f).padding(4.dp)) { KitPointsFace(4, 2, "1200", "340") }
            }
        }
    }
}
