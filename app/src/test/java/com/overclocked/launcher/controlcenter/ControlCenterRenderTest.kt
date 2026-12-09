package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.R
import org.junit.Rule
import androidx.compose.foundation.layout.padding
import org.junit.Test

/**
 * 1920x1080 @ mdpi (1dp == 1 mockup px) renders of the three mockup views,
 * for side-by-side comparison with the control-center/screens PNGs.
 * Run: gradle :app:recordPaparazziDebug
 */
class ControlCenterRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 960, screenHeight = 540, xdpi = 160, ydpi = 160,
            density = Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    /**
     * Paparazzi always downsizes snapshots wider than 1000px, so each
     * 1920x1080 scene is rendered as four 960x540 quadrants (q = 0..3) and
     * stitched back to full size by tools/stitch_cc_renders.py.
     */
    @Composable
    private fun Quadrant(view: CcView, q: Int, accent: Long? = null, scale: Float = 1f, scroll: Int = 0, ct: com.overclocked.launcher.data.ControllerType = com.overclocked.launcher.data.ControllerType.XBOX_360) {
        Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
            Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) { androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalControllerType provides ct) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(scale, 1f)) { Scene(view, accent, scroll) } } }
        }
    }

    @Composable
    private fun Scene(view: CcView, accent: Long? = null, scroll: Int = 0, highlight: String? = null) {
        Box(Modifier.fillMaxSize().background(Cc.Bg)) {
            Image(painterResource(R.drawable.cc_preview_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x80080710))) // .home-veil rgba(8,7,12,.5)
            ControlCenterPanel(CcMockData.ui(view).copy(launcherAccent = accent, previewScroll = scroll, editHighlight = highlight), CcActions(), Modifier.align(Alignment.CenterEnd))
        }
    }

    private fun shoot(name: String, view: CcView, accent: Long? = null, ct: com.overclocked.launcher.data.ControllerType = com.overclocked.launcher.data.ControllerType.XBOX_360, scale: Float = 1f, scroll: Int = 0) =
        (0..3).forEach { q -> paparazzi.snapshot("$name-q$q") { Quadrant(view, q, accent, scale, scroll, ct) } }

    // v0.4.0 (31): edit mode highlights only whole tiles (here the whole Performance section).
    @Test fun v041EditWholeTile() = (0..3).forEach { q ->
        paparazzi.snapshot("41e-edit-whole-tile-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1.45f, 1f)) { Scene(CcView.EDIT, null, 0, "PERF") }
                }
            }
        }
    }
    @Test fun v041EditWholeTileToggle() = (0..3).forEach { q ->
        paparazzi.snapshot("41f-edit-tile-highlight-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1.45f, 1f)) { Scene(CcView.EDIT, null, 100000, "WIFI") }
                }
            }
        }
    }

    @Test fun open() = shoot("01-panel-open", CcView.OPEN)
    @Test fun edit() = shoot("02-edit-mode", CcView.EDIT)
    @Test fun curve() = shoot("03-fan-curve", CcView.CURVE)

    // v0.3.2: the panel follows the launcher accent (teal here), and the footer glyphs follow the controller layout.
    @Test fun openTeal() = shoot("04-panel-teal", CcView.OPEN, 0xFF2FB8C9)
    @Test fun editTeal() = shoot("05-edit-teal-nintendo", CcView.EDIT, 0xFF2FB8C9, com.overclocked.launcher.data.ControllerType.NINTENDO)
    @Test fun openTealPs() = shoot("06-panel-teal-playstation", CcView.OPEN, 0xFF2FB8C9, com.overclocked.launcher.data.ControllerType.PLAYSTATION)

    // v0.3.3: the bigger, scrolling panel at the device scale (1.45x the 1920px mockup).
    @Test fun bigOpen() = shoot("07-panel-big", CcView.OPEN, 0xFF2FB8C9, scale = 1.45f)
    @Test fun bigOpenScrolled() = shoot("08-panel-big-scrolled", CcView.OPEN, 0xFF2FB8C9, scale = 1.45f, scroll = 100000)
    @Test fun bigEdit() = shoot("09-edit-big", CcView.EDIT, null, scale = 1.45f)
    @Test fun bigCurve() = shoot("10-curve-big", CcView.CURVE, null, scale = 1.45f)

    // v0.3.5: bigger, bolder inner circles at the same panel width.
    @Test fun v035BigOpen() = shoot("35c-panel-inner", CcView.OPEN, 0xFFC258A0, scale = 1.45f)

    // v0.4.0: closed (edge handle showing over the game) vs open (handle
    // folded into the panel, haze moving with it). The real handle is a
    // system overlay View; it is drawn here at its size and place.
    @Composable
    private fun HandleScene(open: Boolean) {
        val accent = Color(0xFFC258A0)
        Box(Modifier.fillMaxSize().background(Cc.Bg)) {
            Image(painterResource(R.drawable.cc_preview_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (open) {
                Box(Modifier.fillMaxSize().background(Color(0x80080710)))
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(1.45f, 1f)) {
                    Box(Modifier.fillMaxSize()) {
                        ControlCenterPanel(CcMockData.ui(CcView.OPEN).copy(launcherAccent = 0xFFC258A0), CcActions(), Modifier.align(Alignment.CenterEnd), drawHandle = true, handleInside = true)
                    }
                }
            } else {
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                        .requiredSize(8.dp, 100.dp)
                        .background(accent, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                )
            }
        }
    }
    private fun shootHandle(name: String, open: Boolean) = (0..3).forEach { q ->
        paparazzi.snapshot("$name-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) { HandleScene(open) }
            }
        }
    }
    @Test fun v040HandleClosed() = shootHandle("40b1-cc-closed-handle", false)
    @Test fun v040HandleFolded() = shootHandle("40b2-cc-open-handle-folded", true)
}

