package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as ResDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.R
import org.junit.Rule
import org.junit.Test

/** Build 34: renders of the ClusterTune section (ready, not installed, edit mode), 1920x1080 as four quadrants. */
class ClusterTileRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 960, screenHeight = 540, xdpi = 160, ydpi = 160,
            density = ResDensity.MEDIUM, orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    @Composable
    private fun Scene(view: CcView, cluster: ClusterUi, scroll: Int, highlight: String?, picked: CcSection? = null, order: List<CcSection>? = null) {
        Box(Modifier.fillMaxSize().background(Cc.Bg)) {
            Image(painterResource(R.drawable.cc_preview_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x80080710)))
            ControlCenterPanel(
                CcMockData.ui(view).let { u -> u.copy(cluster = cluster, previewScroll = scroll, editHighlight = highlight, pickedSection = picked,
                    config = if (order != null) u.config.copy(sectionOrder = order.map { it.name }) else u.config) },
                CcActions(), Modifier.align(Alignment.CenterEnd),
            )
        }
    }

    private fun shoot(name: String, view: CcView, cluster: ClusterUi, scroll: Int, highlight: String? = null, picked: CcSection? = null, order: List<CcSection>? = null) = (0..3).forEach { q ->
        paparazzi.snapshot("$name-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    CompositionLocalProvider(LocalDensity provides Density(1.45f, 1f)) { Scene(view, cluster, scroll, highlight, picked, order) }
                }
            }
        }
    }

    @Test fun v043Ready() = shoot("43a-cluster-ready", CcView.OPEN, ClusterUi(ClusterPhase.READY, mode = 1), 330)
    @Test fun v043NotInstalled() = shoot("43b-cluster-get", CcView.OPEN, ClusterUi(ClusterPhase.NOT_INSTALLED), 330)
    @Test fun v043Edit() = shoot("43c-cluster-edit", CcView.EDIT, ClusterUi(ClusterPhase.READY, mode = 1), 330, "CLUSTER")

    // Build 35: edit mode. The cursor (white outline) sits on Performance; then Fan is picked up and moved above it.
    @Test fun v044EditCursor() = shoot("44a-edit-cursor-performance", CcView.EDIT, ClusterUi(ClusterPhase.READY, mode = 1), 200, "PERF")
    @Test fun v044EditPicked() = shoot(
        "44b-edit-fan-picked-moved", CcView.EDIT, ClusterUi(ClusterPhase.READY, mode = 1), 200, "FAN", CcSection.FAN,
        listOf(CcSection.RAM, CcSection.BATTERY, CcSection.FAN, CcSection.PERF, CcSection.CLUSTER),
    )
}
