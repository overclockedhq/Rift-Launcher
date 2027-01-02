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
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HqCompat
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin canvas 832 x 468. Glass theme forced. */
class GameDetailsRenderTest {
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

    private val game = GameEntry(
        id = "crackdown",
        title = "Crackdown",
        system = GameSystem.XBOX360,
        emulatorOptions = listOf("Xendroid+"),
        fileUri = "content://rom/crackdown",
    )

    private val metadata = GameMetadata(
        description = "Take back the sprawling open world of Pacific City as a superpowered agent. Take down the crime lords who control its islands, collect orbs to unlock new abilities, and tear through the streets on foot or behind the wheel, alone or with a friend.",
        releaseDate = "2007-02-20",
        developer = "Realtime Worlds",
        publisher = "Microsoft Game Studios",
        genres = listOf("Shooter / TPV", "Racing", "Driving", "Shooter"),
        players = "2",
        rating = 8.0,
        manualUrl = "https://example.com/manual",
    )

    private val summary = HqCompat.Summary(
        game = "Crackdown",
        rating = HqCompat.Rating.PLAYABLE,
        reportCount = 1,
        verified = true,
        emulator = "Xendroid+",
        driver = "",
        fps = "60",
        notes = "",
        settings = emptyMap(),
        submittedBy = "Overclocked HQ",
    )

    @Test fun about() = shoot("game-details-about", GameDetailPreview(tab = 0, focus = "play"))

    @Test fun compat() = shoot("game-details-compat", GameDetailPreview(tab = 1, focus = "report"))

    @Test fun enter40() = shoot(
        "game-details-enter-40",
        GameDetailPreview(settled = false, tab = 0, focus = "play", timeMs = 40f),
    )

    @Test fun tab40() = shoot(
        "game-details-tab-40",
        GameDetailPreview(tab = 1, focus = "report", fromTab = 0, tabAnimMs = 40f),
    )

    private fun shoot(name: String, preview: GameDetailPreview) {
        paparazzi.snapshot(name) { Host(preview) }
    }

    @Composable
    private fun Host(preview: GameDetailPreview) {
        val cover = BitmapFactory.decodeFile(
            File("src/test/resources/preview/game-details/crackdown-box.png").absolutePath,
        )?.asImageBitmap()
        CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                GameDetailScreen(
                    game = game,
                    metadata = metadata,
                    emulatorLabel = "Xendroid+",
                    playtime = PlaytimeEntry(
                        totalMinutes = 380,
                        lastPlayedEpochMs = System.currentTimeMillis() - 2 * 86_400_000L,
                    ),
                    onPlay = {},
                    onDismiss = {},
                    preview = preview.copy(boxArt = cover, summary = summary),
                )
            }
        }
    }
}
