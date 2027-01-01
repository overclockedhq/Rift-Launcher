package com.overclocked.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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

/** Odin canvas 832 x 468. Glass theme forced. */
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

    @Test fun openPlay() = shoot("console-options-open", "play", settled = true)

    @Test fun emulatorFocused() = shoot("console-options-emulator", "emulator", settled = true)

    @Test fun fillPreview() = shoot("console-options-fill", "fill", settled = true)

    @Test fun fitPreview() = shoot("console-options-fit", "fit", settled = true)

    @Test fun frame000() = shoot("console-options-t000", "play", timeMs = 0f)

    @Test fun frame050() = shoot("console-options-t050", "play", timeMs = 50f)

    @Test fun frame120() = shoot("console-options-t120", "play", timeMs = 120f)

    @Test fun frame250() = shoot("console-options-t250", "play", timeMs = 250f)

    @Test fun frame338() = shoot("console-options-t338", "play", timeMs = 338f)

    @Test fun frame380() = shoot("console-options-t380", "play", timeMs = 380f)

    @Test fun frame600() = shoot("console-options-t600", "play", timeMs = 600f)

    @Test fun frame900() = shoot("console-options-t900", "play", timeMs = 900f)

    @Test fun frame1280() = shoot("console-options-t1280", "play", timeMs = 1280f)

    @Test fun close110() = shoot("console-options-close110", "play", closeMs = 110f)

    private fun shoot(
        name: String,
        focus: String,
        settled: Boolean = false,
        timeMs: Float? = null,
        closeMs: Float? = null,
    ) {
        paparazzi.snapshot(name) {
            PanelHost(focus, settled, timeMs, closeMs)
        }
    }

    @Composable
    private fun PanelHost(focus: String, settled: Boolean, timeMs: Float?, closeMs: Float?) {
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
                    previewSettled = settled,
                    previewFocus = focus,
                    previewTimeMs = timeMs,
                    previewCloseMs = closeMs,
                )
            }
        }
    }
}
