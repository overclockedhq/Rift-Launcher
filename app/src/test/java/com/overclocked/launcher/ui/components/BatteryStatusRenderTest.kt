package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Status bar battery at 832x468, glass forced, cropped at 3x on the glyph. */
class BatteryStatusRenderTest {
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

    private fun shoot(name: String, percent: Int, charging: Boolean) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116)), contentAlignment = Alignment.Center) {
                        Row(
                            Modifier
                                .graphicsLayer {
                                    scaleX = 3f
                                    scaleY = 3f
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusBatteryGlyph(
                                percent = percent,
                                insideNumber = true,
                                chargingOverride = charging,
                            )
                            Text("$percent%", color = Color.White, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }

    @Test fun battery85() = shoot("battery-85-832", 85, false)
    @Test fun battery50() = shoot("battery-50-832", 50, false)
    @Test fun battery15() = shoot("battery-15-832", 15, false)
    @Test fun batteryCharging() = shoot("battery-charging-832", 50, true)

    private fun widget(name: String, percent: Int, charging: Boolean) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116)).padding(24.dp)) {
                        Box(Modifier.size(220.dp, 160.dp).homeKitSurface()) {
                            KitBatteryFace(4, 2, percent, if (charging) "Charging" else "~4h left", charging)
                        }
                    }
                }
            }
        }
    }

    @Test fun batteryWidget85() = widget("battery-widget-85-832", 85, false)
    @Test fun batteryWidget50() = widget("battery-widget-50-832", 50, false)
    @Test fun batteryWidget15() = widget("battery-widget-15-832", 15, false)
    @Test fun batteryWidgetCharging() = widget("battery-widget-charging-832", 50, true)
}
