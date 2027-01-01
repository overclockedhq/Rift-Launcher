package com.overclocked.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin canvas 832 x 468. Glass theme forced. Side by side with Sally's stills. */
class ConsoleOptionsRenderTest {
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
        RiftThemeLive.pack = BuiltInThemes.glass
    }

    private fun asset(name: String) = File("src/test/resources/preview/console-options/$name").absolutePath

    private val game = GameEntry(
        id = "astral",
        title = "Astral Chain",
        system = GameSystem.SWITCH,
        emulatorOptions = listOf("Eden"),
        fileUri = "content://rom/astral",
    )

    @Test fun openPlay() = shoot("console-options-open", "sally-open.png", "play")

    @Test fun emulatorFocused() = shoot("console-options-emulator", "sally-focused.png", "emulator")

    @Test fun fillPreview() = shoot("console-options-fill", "sally-fill.png", "fill")

    @Test fun fitPreview() = shoot("console-options-fit", "sally-fit.png", "fit")

    private fun shoot(name: String, sally: String, focus: String) {
        paparazzi.snapshot(name) {
            val cover = BitmapFactory.decodeFile(asset("cover.jpg"))?.asImageBitmap()
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF09090C))) {
                    ConsoleGameOptionsPanel(
                        game = game,
                        emulatorLabel = "Eden",
                        boxArt = cover,
                        heroArt = cover,
                        artworkFit = ArtworkFit.DEFAULT,
                        playtime = PlaytimeEntry(totalMinutes = 380, lastPlayedEpochMs = System.currentTimeMillis() - 2 * 86_400_000L),
                        onPlay = {},
                        onDetails = {},
                        onPin = {},
                        onHide = {},
                        onReportCompat = {},
                        onRemovePc = null,
                        onChangeEmulator = {},
                        onEmulatorInfo = {},
                        onOpenFile = {},
                        onChangeArtwork = {},
                        onScrapeArtwork = {},
                        onBrowseArtwork = {},
                        onArtworkFit = {},
                        onSaveFit = {},
                        onDismiss = {},
                        previewSettled = true,
                        previewFocus = focus,
                    )
                }
            }
        }
    }
}
