package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import com.overclocked.launcher.R
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as AndroidDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.controlcenter.Fake
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.components.LocalPreviewArtwork
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin canvas 832 x 468. Glass theme forced. */
class GamesTabRenderTest {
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

    private val games = Fake.games + listOf(
        GameEntry("g10", "Alan Wake", GameSystem.XBOX360, listOf("Xendroid+")),
        GameEntry("g11", "Crackdown", GameSystem.XBOX360, listOf("Xendroid+")),
        GameEntry("g12", "Borderlands 2", GameSystem.PS3, listOf("ARMSX3")),
        GameEntry("g13", "Hades", GameSystem.SWITCH, listOf("Eden")),
        GameEntry("g14", "BioShock Remastered", GameSystem.SWITCH, listOf("Eden")),
        GameEntry("g15", "Super Mario Odyssey", GameSystem.SWITCH, listOf("Eden")),
    )

    private val playtime = Fake.playtime + mapOf(
        "game:g13" to PlaytimeEntry(90, System.currentTimeMillis() - 3_600_000),
        "game:g10" to PlaytimeEntry(40, System.currentTimeMillis() - 3_600_000),
    )

    @Test fun consoles() = shoot("games-tab-consoles", GamesTabPreview(settled = true, view = 0, focusedConsole = 0))

    @Test fun coverFlow() = shoot("games-tab-coverflow", GamesTabPreview(settled = true, view = 2))

    @Test fun tab130() = shoot(
        "games-tab-transition-130",
        GamesTabPreview(settled = false, timeMs = 130f, section = 1, view = 0, tabFrom = 0),
    )

    @Test fun consolePage() = shoot(
        "games-tab-console-switch",
        GamesTabPreview(settled = true, view = 0, overlayConsole = true),
    )

    @Test fun playlistsCover() = shoot(
        "games-tab-playlists-cover",
        GamesTabPreview(settled = true, view = 3),
    )

    @Test fun playlistsContents() = shoot(
        "games-tab-playlists-contents",
        GamesTabPreview(settled = true, view = 3, playlistOpen = true),
    )

    @Test fun coverFlowDetails() = shoot(
        "games-tab-coverflow-details",
        GamesTabPreview(settled = true, view = 2, coverDetails = true),
    )

    @Test fun reforgeShelf() = shoot(
        "games-tab-reforge-shelf",
        GamesTabPreview(settled = true, section = 1, view = 1),
    )

    @Test fun reforgeAndroidPorts() = shoot(
        "games-tab-reforge-android-ports",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeFilter = "Android ports"),
    )

    @Test fun reforgeDetail() = shoot(
        "games-tab-reforge-detail",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android"),
    )

    @Test fun tabHalf() = shoot(
        "games-tab-tab-50",
        GamesTabPreview(settled = false, timeMs = 130f, section = 1, view = 0, tabFrom = 0),
    )

    @Test fun consoleSwitchHalf() = shoot(
        "games-tab-console-switch-50",
        GamesTabPreview(settled = false, view = 0, overlayConsole = true, timeMs = 160f),
    )

    @Test fun reforgeFlyHalf() = shoot(
        "games-tab-reforge-fly-50",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", motionMs = 240f),
    )

    @Test fun playlistFlipHalf() = shoot(
        "games-tab-playlists-flip-50",
        GamesTabPreview(settled = true, view = 3, playlistFlip = true, motionMs = 150f),
    )

    @Test fun playlistFlip60() = shoot(
        "games-tab-playlists-flip-60",
        GamesTabPreview(settled = true, view = 3, playlistFlip = true, motionMs = 60f),
    )

    @Test fun reforgePopPeak() = shoot(
        "games-tab-reforge-pop-55",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", reforgeComplete = true, motionMs = 55f),
    )

    @Test fun reforgePopEarly() = shoot(
        "games-tab-reforge-pop-70",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", reforgeComplete = true, motionMs = 70f),
    )

    @Test fun reforgePopHalf() = shoot(
        "games-tab-reforge-pop-50",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", reforgeComplete = true, motionMs = 210f),
    )

    @Test fun reforgePlayHalf() = shoot(
        "games-tab-reforge-play-50",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", reforgeComplete = true, motionMs = 160f),
    )

    @Test fun reforgeDownloading() = shoot(
        "games-tab-reforge-downloading",
        GamesTabPreview(settled = true, section = 1, view = 1, reforgeDetailId = "spiderman-remastered-android", reforgeDownloading = true),
    )

    private fun shoot(name: String, preview: GamesTabPreview) {
        paparazzi.snapshot(name) { Host(preview) }
    }

    @Composable
    private fun previewArt(): Map<String, ImageBitmap> {
        val art = mutableMapOf(Fake.keyart to ImageBitmap.imageResource(R.drawable.preview_keyart))
        fun add(path: String) {
            val file = java.io.File(path)
            if (!file.isFile) return
            val bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath) ?: return
            art[file.absolutePath] = bmp.asImageBitmap()
            art[path] = bmp.asImageBitmap()
        }
        add("src/test/resources/preview/alan-wake-cover.jpg")
        add("src/test/resources/preview/alan-wake-gameplay.jpg")
        java.io.File("src/test/resources/preview/reforge").listFiles()?.forEach { add(it.absolutePath) }
        return art
    }

    @Composable
    private fun Host(preview: GamesTabPreview) {
        CompositionLocalProvider(
            LocalDensity provides Density(1f, 1f),
            LocalAccentColor provides Color(0xFFE05C5C),
            LocalCanvasScale provides (832f / 1920f),
            LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
            com.overclocked.launcher.ui.components.LocalFavoriteGameIds provides games.take(5).map { it.id }.toSet(),
            LocalPreviewArtwork provides previewArt(),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                GamesTabPreviewHost(
                    preview = preview,
                    games = games,
                    playtime = playtime,
                    gameArtwork = games.associate { game ->
                        game.id to if (game.id == "g10") {
                            java.io.File("src/test/resources/preview/alan-wake-cover.jpg").absolutePath
                        } else {
                            Fake.keyart
                        }
                    },
                )
            }
        }
    }
}
