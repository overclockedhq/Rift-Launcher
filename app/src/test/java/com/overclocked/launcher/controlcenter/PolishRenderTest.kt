package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.ui.components.NotificationsPanel
import com.overclocked.launcher.volume.VolumeOverlayPanel
import com.overclocked.launcher.volume.VolumeUiState
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. */
class PolishRenderTest {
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

    @Test
    fun notificationsPopup() {
        paparazzi.snapshot("notifications-832") {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                NotificationsPanel(
                    accent = Color(0xFFE05C5C),
                    onClose = {},
                    preview = emptyList(),
                    previewGranted = true,
                    previewProgress = 1f,
                    previewInline = true,
                )
            }
        }
    }

    @Test
    fun volumeCompactOverHome() {
        paparazzi.snapshot("volume-compact-832") {
            Box(Modifier.fillMaxSize().background(Color(0xFF1A1420))) {
                VolumeOverlayPanel(VolumeUiState(visible = true), uiScale = 1f, inApp = true, previewSettled = true)
            }
        }
    }

    @Test
    fun volumeExpandedOverHome() {
        paparazzi.snapshot("volume-expanded-832") {
            Box(Modifier.fillMaxSize().background(Color(0xFF1A1420))) {
                VolumeOverlayPanel(VolumeUiState(visible = true, expanded = true), uiScale = 1f, inApp = true, previewSettled = true)
            }
        }
    }

    @Test
    fun controlCenterTop() {
        CcRefreshFlags.glass = true
        com.overclocked.launcher.data.RiftThemeLive.pack = com.overclocked.launcher.data.BuiltInThemes.glass
        paparazzi.snapshot("control-center-832") {
            val scale = 832f / 1920f
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(scale, 1f),
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                    ControlCenterPanel(CcMockData.ui(CcView.OPEN), CcActions(), Modifier.align(Alignment.CenterEnd))
                }
            }
        }
    }
}
