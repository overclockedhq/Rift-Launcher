package com.overclocked.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as AndroidDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.CompatReports
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.isGlassTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class CompatRunReportRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = AndroidDensity.MEDIUM,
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

    private val prepared = CompatReports.Prepared(
        draft = CompatReports.Draft("hades", "Hades", "Switch", "Eden", "dev.eden.eden_emulator", null, 0, null, false),
        siteEmulator = "Eden (stable)",
        version = "",
        device = "AYN Odin 3",
        soc = "CQ8725S",
        ram = "15 GB",
        gpu = "Adreno (TM) 830",
        os = "Android 15",
        driver = "mrpurple_T30-toasted.adpkg.zip",
        driverChoices = listOf("Stock", "mrpurple_T30-toasted.adpkg.zip", "Other"),
        settings = linkedMapOf(
            "res_scale" to "4x",
            "accuracy" to "Normal",
            "astc" to "CPU",
            "astc_recomp" to "Uncompressed",
            "vsync" to "Immediate (off)",
            "cpu_acc" to "Auto",
            "async_shaders" to "Off",
        ),
        needsFolder = null,
        fpsAvg = 106.5,
        fpsPeak = 121.0,
        fpsLow = 62.0,
    )

    private val typingNotes =
        "had a couple hiccups in this area, 30 fps but it gets to 60 later. Mostly smooth once the shaders finish loading, and the controls feel great."

    @Test fun asking() = shoot("01-asking", CompatRunReportPreview())

    @Test fun ratingPicked() = shoot(
        "02-rating-picked",
        CompatRunReportPreview(ratingIndex = 0, remainingMs = 8_000L, focus = "send"),
    )

    @Test fun typing() = shoot(
        "02b-typing",
        CompatRunReportPreview(
            ratingIndex = 0,
            remainingMs = 8_000L,
            notes = typingNotes,
            paused = true,
            editing = true,
            focus = "comment",
        ),
    )

    @Test fun detailsExpanded() = shoot(
        "03-details-expanded",
        CompatRunReportPreview(ratingIndex = 0, remainingMs = 10_000L, details = true, focus = "details"),
    )

    @Test fun entranceMid() = shoot(
        "motion-entrance-120",
        CompatRunReportPreview(motionMs = 120f, motion = "entrance"),
    )

    @Test fun detailsMid() = shoot(
        "motion-details-220",
        CompatRunReportPreview(ratingIndex = 0, remainingMs = 10_000L, details = true, focus = "details", motionMs = 220f, motion = "details"),
    )

    @Test fun resultMid() = paparazzi.snapshot("motion-result-180") {
        stage {
            CompatRunReportResult(
                status = CompatReports.Prompt.Status(
                    message = "Report sent",
                    kind = CompatReports.StatusKind.SENT,
                    game = "Hades",
                    rating = "Perfect",
                    emulator = "Eden (stable)",
                    notes = typingNotes,
                    prepared = prepared,
                    driver = prepared.driver,
                ),
                onOpenNexusSignIn = {},
                preview = CompatRunReportPreview(sent = true, notes = typingNotes, cover = cover(), motionMs = 180f, motion = "result"),
                coverOverride = cover(),
            )
        }
    }

    @Test fun sent() = paparazzi.snapshot("04-sent") {
        stage {
            CompatRunReportResult(
                status = CompatReports.Prompt.Status(
                    message = "Report sent",
                    kind = CompatReports.StatusKind.SENT,
                    game = "Hades",
                    rating = "Perfect",
                    emulator = "Eden (stable)",
                    notes = typingNotes,
                    prepared = prepared,
                    driver = prepared.driver,
                ),
                onOpenNexusSignIn = {},
                preview = CompatRunReportPreview(sent = true, notes = typingNotes, cover = cover()),
                coverOverride = cover(),
            )
        }
    }

    private fun shoot(name: String, preview: CompatRunReportPreview) {
        paparazzi.snapshot(name) {
            stage {
                CompatRunReportAsk(
                    prepared = prepared,
                    onPickDriverFolder = {},
                    onPickConfigFolder = {},
                    preview = preview.copy(cover = cover()),
                    coverOverride = cover(),
                )
            }
        }
    }

    @Composable
    private fun stage(content: @Composable () -> Unit) {
        val bg = bitmap("compat_run_report_bg.jpg")
        CompositionLocalProvider(
            LocalDensity provides Density(1f, 1f),
            LocalAccentColor provides Color(0xFFE05C5C),
            LocalCanvasScale provides (832f / 1920f),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                if (bg != null) Image(bg, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                assertTrue(isGlassTheme())
                content()
            }
        }
    }

    private fun cover() = bitmap("compat_run_report_cover.jpg")

    private fun bitmap(name: String) =
        CompatRunReportRenderTest::class.java.classLoader
            ?.getResourceAsStream(name)
            ?.use { BitmapFactory.decodeStream(it) }
            ?.asImageBitmap()
}
