package com.overclocked.launcher.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.RiftThemePack
import com.overclocked.launcher.data.RiftThemeStore
import com.overclocked.launcher.data.ThemeBackgroundEffect

val LocalRiftTheme = staticCompositionLocalOf { BuiltInThemes.glass }

@Composable
fun rememberActiveTheme(): RiftThemePack {
    val active by RiftThemeStore.active.collectAsState()
    return active
}

/** Theme wash drawn over the home wallpaper for non-Glass packs. Glass leaves the wallpaper alone. */
@Composable
fun ThemeBackdropLayer(modifier: Modifier = Modifier) {
    val pack = LocalRiftTheme.current
    if (pack.id == RiftThemePack.GLASS_ID) return
    val accent = LocalAccentColor.current
    Box(modifier.fillMaxSize().background(Color(pack.bg).copy(alpha = if (pack.light) 0.92f else 0.78f))) {
        Canvas(Modifier.fillMaxSize()) {
            when (pack.slots.background) {
                ThemeBackgroundEffect.CORAL_GLOW -> {
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.8f, 0f),
                            radius = size.minDimension * 0.7f,
                        )
                    )
                }
                ThemeBackgroundEffect.SCAN_GRID -> {
                    val step = 28f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(Color(pack.accent2).copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color.Black.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 1f)
                        y += 4f
                    }
                }
                ThemeBackgroundEffect.CRT -> {
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), 2f)
                        y += 5f
                    }
                }
                ThemeBackgroundEffect.SAPPHIRE -> {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color(0xFF38E4FF).copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * 0.08f),
                            radius = size.minDimension * 0.7f,
                        )
                    )
                }
                ThemeBackgroundEffect.TECH_GRID -> {
                    val step = 32f
                    var x = 0f
                    while (x < size.width) {
                        drawLine(Color.White.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
                ThemeBackgroundEffect.NEWSPRINT -> {
                    var y = 0f
                    while (y < size.height) {
                        var x = 0f
                        while (x < size.width) {
                            drawCircle(Color(0xFF141311).copy(alpha = 0.07f), 1.1f, Offset(x, y))
                            x += 7f
                        }
                        y += 7f
                    }
                }
            }
        }
    }
}
