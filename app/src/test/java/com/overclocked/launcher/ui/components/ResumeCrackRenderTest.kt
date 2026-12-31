package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class ResumeCrackRenderTest {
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

    private fun shoot(name: String, accent: Color = Color(0xFFE05C5C), content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(
                LocalAccentColor provides accent,
                LocalResumePreview provides ResumePreview(timeSec = 2.4f, reduced = true),
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
            }
        }
    }

    @Test fun heroIdle() = shoot("crack-hero-idle-832") {
        CrackPlate(IndicatorVariant.BANNER, "Moonlight", 0f, 756.dp, 177.dp, 38.dp, 61.dp)
    }

    @Test fun heroFocused() = shoot("crack-hero-focused-832") {
        CrackPlate(IndicatorVariant.BANNER, "Moonlight", 1f, 756.dp, 177.dp, 38.dp, 61.dp)
    }

    @Test fun tileIdle() = shoot("crack-tile-idle-832") {
        CrackPlate(IndicatorVariant.FULL, "Black Flag", 0f, 119.dp, 136.dp, 38.dp, 282.dp)
    }

    @Test fun tileFocused() = shoot("crack-tile-focused-832") {
        CrackPlate(IndicatorVariant.FULL, "Borderlands 2", 1f, 119.dp, 169.dp, 217.dp, 143.dp)
    }

    @Test fun iconIdle() = shoot("crack-icon-idle-832") {
        CrackPlate(IndicatorVariant.ICON, "Moonlight", 0f, 42.dp, 42.dp, 633.dp, 282.dp, radius = 10.dp)
    }

    @Test fun iconFocused() = shoot("crack-icon-focused-832") {
        CrackPlate(IndicatorVariant.ICON, "Moonlight", 1f, 42.dp, 42.dp, 633.dp, 282.dp, radius = 10.dp)
    }

    @Test fun accentBlue() = shoot("crack-accent-blue-832", Color(0xFF5C9FE0)) {
        CrackPlate(IndicatorVariant.BANNER, "Moonlight", 1f, 227.dp, 124.dp, 42.dp, 169.dp)
    }

    @Test fun accentGreen() = shoot("crack-accent-green-832", Color(0xFF62C99A)) {
        CrackPlate(IndicatorVariant.BANNER, "Moonlight", 1f, 227.dp, 124.dp, 42.dp, 169.dp)
    }

    @Test fun launchFlare() = launchShot("launch-flare-832", 120f)
    @Test fun launchSplit() = launchShot("launch-split-832", 280f)
    @Test fun launchFlood() = launchShot("launch-flood-832", 520f)
    @Test fun launchHandoff() = launchShot("launch-handoff-832", 760f)

    private fun launchShot(name: String, ms: Float) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                val state = ResumeUiState().apply {
                    diveActive = true
                    diveBounds = Rect(38f, 61f, 38f + 756f, 61f + 177f)
                    diveSeed = "Moonlight"
                    diveVariant = IndicatorVariant.BANNER
                    diveRadiusPx = 12f * (832f / 1920f)
                    diveElapsedMs = ms
                    diveProgress.let { }
                    diveFocus0 = 1f
                }
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Color(0xFF1A1420))
                        drawRect(
                            Color(0xFF2A2030),
                            topLeft = androidx.compose.ui.geometry.Offset(38f, 61f),
                            size = androidx.compose.ui.geometry.Size(756f, 177f),
                        )
                        drawLaunchScene(state, riftResumePalette(Color(0xFFE05C5C)), 832f / 1920f)
                    }
                }
            }
        }
    }
}

@Composable
private fun CrackPlate(
    variant: IndicatorVariant,
    seed: String,
    focus: Float,
    w: androidx.compose.ui.unit.Dp,
    h: androidx.compose.ui.unit.Dp,
    x: androidx.compose.ui.unit.Dp,
    y: androidx.compose.ui.unit.Dp,
    radius: androidx.compose.ui.unit.Dp = 5.dp,
) {
    Box(
        Modifier
            .offset(x, y)
            .size(w, h)
            .background(Color(0xFF1C1A22)),
    ) {
        CompositionLocalProvider(LocalResumePreview provides ResumePreview(timeSec = 2.4f, focus = focus, progress = 1f, reduced = true)) {
            RunningIndicator(
                modifier = Modifier.fillMaxSize(),
                variant = variant,
                focused = focus > 0.5f,
                seed = seed,
                cornerRadiusPx = radius.value,
            )
        }
    }
}
