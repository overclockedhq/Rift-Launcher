package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.R
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.ui.components.NotificationsPanel
import org.junit.Rule
import org.junit.Test

/** v0.3.0 launcher surfaces, 1920x1080 as four 960x540 quadrants (stitched by tools/stitch_renders.py). */
class LauncherRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(screenWidth = 960, screenHeight = 540, xdpi = 160, ydpi = 160,
            density = Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE),
        showSystemUi = false, maxPercentDifference = 100.0,
    )

    private fun shoot(name: String, scene: @Composable () -> Unit) = (0..3).forEach { q ->
        paparazzi.snapshot("$name-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    Box(Modifier.fillMaxSize().background(Cc.Bg)) {
                        Image(painterResource(R.drawable.cc_preview_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        scene()
                    }
                }
            }
        }
    }

    private val sample = listOf(
        PostedNotification("com.discord", "Alex", "New message in #handhelds", 1764698280000, "a"),
        PostedNotification("com.discord", "Sam", "Are you on tonight?", 1764697980000, "b"),
        PostedNotification("com.aure.clustertune", "ClusterTune", "Balanced applied", 1764696060000, "c"),
    )

    @Test fun notifications() = shoot("20-notifications") { NotificationsPanel(Cc.DefaultAccent, {}, preview = sample) }
    @Test fun notificationsEmpty() = shoot("20b-notifications-empty") { NotificationsPanel(Cc.DefaultAccent, {}, preview = emptyList()) }
    @Test fun notificationsGrant() = shoot("20c-notifications-access") { NotificationsPanel(Cc.DefaultAccent, {}, preview = emptyList(), previewGranted = false) }
}
