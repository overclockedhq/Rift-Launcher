package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.Fake
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameHomeLook
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.screens.UnifiedHomeScreen
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class XyMenusRenderTest {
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

    private fun asset(name: String) = File("src/test/resources/preview/xy/$name").absolutePath

    private val pages = listOf(
        HomePage("home", "Home", HomePageKind.HOME),
        HomePage("p2", "Page 2", HomePageKind.BLANK),
    )

    private fun gameRows() = listOf(
        CtxRow(CcIcons.Play, "Open", "Launch it now", primary = true, id = "open", slot = "options") {},
        CtxRow(CcIcons.Info, "Game details", "About, milestones and more", chevron = true, id = "details", slot = "options") {},
        CtxRow(CcIcons.ImageIcon, "Edit artwork", "SteamGridDB and your own images", chevron = true, id = "artwork", slot = "options") {},
        CtxRow(CcIcons.Star, "Favorite", "Off, tap to add", toggle = false, dismissOnClick = false, id = "favorite", slot = "options") {},
        CtxRow(CcIcons.EyeOff, "Hide", "Off Home, still in the library", id = "hide", slot = "options") {},
        CtxRow(CcIcons.Refresh, "Reset box cover", "Back to no cover art", dismissOnClick = false, id = "reset-cover", slot = "artwork") {},
        CtxRow(CcIcons.Refresh, "Reset hero image", "Back to no hero art", dismissOnClick = false, id = "reset-hero", slot = "artwork") {},
        CtxRow(CcIcons.Refresh, "Reset logo", "Back to no logo art", dismissOnClick = false, id = "reset-logo", slot = "artwork") {},
    )

    private fun gameArrange() = listOf(
        CtxRow(CcIcons.ListIcon, "Add to playlist", "Put it on a list", chevron = true, id = "playlist", slot = "organize") {},
        CtxRow(CcIcons.Check, "Mark as beaten", "Finished it? Mark it", toggle = false, dismissOnClick = false, id = "beaten", slot = "organize") {},
        CtxRow(CcIcons.Swap, "Move", "Pick it up and place it", chevron = true, id = "move", slot = "organize") {},
        CtxRow(CcIcons.Trash, "Remove from Home", "The game stays in your library", danger = true, id = "remove", slot = "organize") {},
    )

    @Composable
    private fun GameSheet(focus: String) {
        HomeMenuSheet(
            contextualWhere = "Options",
            contextualTitle = "Midnight Club Los Angeles Complete Edition",
            contextualRows = gameRows(),
            layoutMode = HomeLayoutMode.PAGES,
            onLayoutModeSelected = {},
            pages = pages,
            currentPage = 0,
            tileCounts = listOf(10, 0),
            onSelectPage = {},
            onDeletePage = {},
            onAddPage = {},
            onPagesOverview = {},
            onAddWidget = {},
            onEditHome = {},
            onDismiss = {},
            headerTitle = "Midnight Club Los Angeles Complete Edition",
            headerSub = "Xbox 360 · Hero + Logo · S",
            headerThumb = {
                val bmp = rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, asset("cover.jpg"), 240)
                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            },
            showHomeSections = false,
            sizeLabel = "Pin size",
            sizeOptions = listOf("S", "M", "L"),
            sizeSelectedIndex = 0,
            onSizeSelected = {},
            arrangeLabel = "Organize",
            arrangeRows = gameArrange(),
            moveToPageCurrent = 0,
            onMoveToPage = {},
            wideLayout = true,
            look = GameHomeLook.LOGO,
            onLook = {},
            coverPath = asset("cover.jpg"),
            heroPath = asset("hero.jpg"),
            logoPath = asset("logo.png"),
            previewWallpaperPath = asset("wall.jpg"),
            previewSettled = true,
            previewFocus = focus,
            jumpArtPath = asset("nfs.jpg"),
            neighborArt = listOf("Crackdown" to asset("crack.jpg"), "Assassin's Creed" to asset("ac.jpg")),
        )
    }

    @Composable
    private fun HomeSheet(focus: String) {
        HomeMenuSheet(
            contextualWhere = null,
            contextualTitle = "Home",
            contextualRows = emptyList(),
            layoutMode = HomeLayoutMode.PAGES,
            onLayoutModeSelected = {},
            pages = pages,
            currentPage = 0,
            tileCounts = listOf(10, 0),
            onSelectPage = {},
            onDeletePage = {},
            onAddPage = {},
            onPagesOverview = {},
            onAddWidget = {},
            onEditHome = {},
            onDismiss = {},
            headerTitle = "Home",
            headerSub = "Page 1 of 2 · 10 tiles",
            showHomeSections = true,
            addRows = listOf(
                CtxRow(CcIcons.Pad, "Add app or game", "Pin something to Home", chevron = true, id = "add-app-or-game") {},
                CtxRow(CcIcons.ImageIcon, "Add picture", "A photo tile on Home", chevron = true, id = "add-picture") {},
            ),
            wallpaperLabel = "Your wallpaper",
            onWallpaper = {},
            tileTransparencyIndex = 1,
            onTileTransparency = {},
            wideLayout = true,
            look = GameHomeLook.LOGO,
            homeGridPreview = { transparency, layout, _ ->
                val solid = transparency == 0
                val alpha = if (transparency == 2) 0.45f else 1f
                androidx.compose.runtime.CompositionLocalProvider(
                    com.overclocked.launcher.ui.theme.LocalSolidTiles provides solid,
                    com.overclocked.launcher.ui.theme.LocalTileAlpha provides alpha,
                ) {
                    UnifiedHomeScreen(
                        games = Fake.games,
                        pinnedItems = Fake.pinned,
                        widgets = Fake.widgets,
                        apps = Fake.apps,
                        playtime = Fake.playtime,
                        driveModeUi = Fake.drive,
                        onLaunchApp = {},
                        onOpenLibrary = {},
                        onLaunchGame = {},
                        dockHidden = true,
                        verticalScrollEnabled = layout == HomeLayoutMode.SCROLL_DOWN,
                        gameArtwork = Fake.art,
                    )
                }
            },
            coverPath = asset("cover.jpg"),
            heroPath = asset("hero.jpg"),
            logoPath = asset("logo.png"),
            previewWallpaperPath = asset("wall.jpg"),
            previewSettled = true,
            previewFocus = focus,
            jumpArtPath = asset("nfs.jpg"),
            neighborArt = listOf("Crackdown" to asset("crack.jpg"), "Assassin's Creed" to asset("ac.jpg")),
        )
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            val art = listOf("cover.jpg", "hero.jpg", "logo.png", "wall.jpg", "nfs.jpg", "crack.jpg", "ac.jpg").associate { name ->
                asset(name) to BitmapFactory.decodeFile(asset(name)).asImageBitmap()
            }
            CompositionLocalProvider(
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalPreviewArtwork provides art,
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
            }
        }
    }

    @Test fun gameOptions() = shoot("game-options-832") { GameSheet("open") }
    @Test fun gameFocused() = shoot("game-focused-832") { GameSheet("artwork") }
    @Test fun gameLivePreview() = shoot("game-live-preview-832") { GameSheet("style-2") }
    @Test fun homeOptions() = shoot("home-options-832") { HomeSheet("addwidget") }
    @Test fun homeFocused() = shoot("home-focused-832") { HomeSheet("add-picture") }
    @Test fun homeLivePreview() = shoot("home-live-preview-832") { HomeSheet("layout-0") }
}
