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
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin canvas 832 x 468. Glass theme forced. */
class AddToPlaylistRenderTest {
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

    private fun asset(name: String) = File("src/test/resources/preview/add-playlist/$name").absolutePath

    private val game = GameEntry(
        id = "mcla",
        title = "Midnight Club Los Angeles Complete Edition",
        system = GameSystem.XBOX360,
        emulatorOptions = listOf("Xendroid+"),
        fileUri = "content://rom/mcla",
    )

    private fun racing() = Playlist("pl-racing", "Racing", List(11) { "g$it" } + "mcla", 1L)
    private fun couch() = Playlist("pl-couch", "Couch co-op", List(8) { "c$it" }, 2L)
    private fun backlog() = Playlist("pl-backlog", "Backlog", List(24) { "b$it" }, 3L)
    private fun night() = Playlist("pl-night", "Night drives", listOf("mcla"), 4L)

    @Test fun empty() = shoot("add-playlist-empty", emptyList(), focus = "name")

    @Test fun withPlaylists() = shoot(
        "add-playlist-existing",
        listOf(racing(), couch(), backlog()),
        focus = "create",
        draft = "Night drives",
    )

    @Test fun justAdded() = shoot(
        "add-playlist-added",
        listOf(racing(), couch(), backlog(), night()),
        focus = "p:pl-night",
        confirm = AddToPlaylistConfirm(true, "Night drives", 1),
    )

    private fun shoot(
        name: String,
        playlists: List<Playlist>,
        focus: String,
        draft: String? = null,
        confirm: AddToPlaylistConfirm? = null,
    ) {
        paparazzi.snapshot(name) {
            PanelHost(playlists, focus, draft, confirm)
        }
    }

    @Composable
    private fun PanelHost(
        playlists: List<Playlist>,
        focus: String,
        draft: String?,
        confirm: AddToPlaylistConfirm?,
    ) {
        val cover = BitmapFactory.decodeFile(asset("cover.jpg"))?.asImageBitmap()
        val home = BitmapFactory.decodeFile(asset("home.jpg"))?.asImageBitmap()
        CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF09090C))) {
                AddToPlaylistPanel(
                    game = game,
                    emulatorLabel = "Xendroid+",
                    boxArt = cover,
                    playlists = playlists,
                    onToggle = { _, _ -> true },
                    onCreate = { AddToPlaylistCreateResult.Failed },
                    onDismiss = {},
                    previewSettled = true,
                    previewFocus = focus,
                    previewDraft = draft,
                    previewConfirm = confirm,
                    previewHome = home,
                )
            }
        }
    }
}
