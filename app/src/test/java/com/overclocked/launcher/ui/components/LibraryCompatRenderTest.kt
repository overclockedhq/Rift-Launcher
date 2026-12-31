package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.controlcenter.Fake
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameHomeLook
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.ui.components.LocalAppArtwork
import com.overclocked.launcher.ui.components.LocalPreviewArtwork
import com.overclocked.launcher.ui.screens.ThemesSettingsPage
import com.overclocked.launcher.ui.theme.LocalAccentColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.overclocked.launcher.R
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class LibraryCompatRenderTest {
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
    }

    private val fakeRegistry = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {}
        }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            CompositionLocalProvider(
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalActivityResultRegistryOwner provides fakeRegistry,
                LocalPreviewArtwork provides mapOf(
                    Fake.keyart to ImageBitmap.imageResource(R.drawable.preview_keyart),
                    Fake.icon to ImageBitmap.imageResource(R.drawable.preview_keyart),
                ),
            ) {
                MaterialTheme(colorScheme = overclockedColorScheme(Color(0xFFE05C5C)), typography = OverclockedTypography) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
                }
            }
        }
    }

    private fun reportMenu() = gameMenuOptions(
        game = Fake.games.first(),
        onPlay = {},
        onChangeEmulator = {},
        onPin = {},
        onEmulatorInfo = {},
        onOpenFile = {},
        onHide = {},
        onDetails = {},
        onReportCompat = {},
    )

    @Test fun consoleGameMenu() = shoot("console-game-menu-832") {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Console view", color = Color.White)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(420.dp)) {
                    OptionsMenuContent(
                        title = Fake.games.first().title,
                        subtitle = "Switch · Eden",
                        options = reportMenu(),
                        onDismiss = {},
                    )
                }
            }
        }
    }

    @Test fun coverFlowGameMenu() = shoot("coverflow-game-menu-832") {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Cover Flow", color = Color.White)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(420.dp)) {
                    OptionsMenuContent(
                        title = Fake.games[1].title,
                        subtitle = "Switch · Eden",
                        options = reportMenu(),
                        onDismiss = {},
                    )
                }
            }
        }
    }

    private fun allGamesArt() = Fake.games.associate { it.id to Fake.keyart } +
        Fake.games.associate { (it.id + "b") to Fake.keyart }

    private fun allGamesLibrary() =
        Fake.games + Fake.games.map { it.copy(id = it.id + "b", title = it.title + " II") }

    @Test fun allGamesSmallRow() = shoot("all-games-small-row-832") {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(277.dp).height(139.dp).homeKitSurface()) {
                KitGamesFace(
                    cols = 4,
                    rows = 2,
                    count = 54,
                    covers = emptyList(),
                    games = allGamesLibrary(),
                    artwork = allGamesArt(),
                    heroArtwork = Fake.games.associate { it.id to Fake.keyart },
                )
            }
        }
    }

    @Test fun allGamesLargeWall() = shoot("all-games-large-wall-832") {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.width(277.dp).height(208.dp).homeKitSurface()) {
                    KitGamesFace(
                        cols = 4,
                        rows = 3,
                        count = 54,
                        covers = emptyList(),
                        games = allGamesLibrary(),
                        artwork = allGamesArt(),
                        heroArtwork = Fake.games.associate { it.id to Fake.keyart },
                    )
                }
                Box(Modifier.width(554.dp).height(208.dp).homeKitSurface()) {
                    KitGamesFace(
                        cols = 8,
                        rows = 3,
                        count = 54,
                        covers = emptyList(),
                        games = allGamesLibrary(),
                        artwork = allGamesArt(),
                        heroArtwork = Fake.games.associate { it.id to Fake.keyart },
                    )
                }
            }
        }
    }

    @Test fun jumpAlsoRecent() = shoot("jump-also-recent-832") {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            Box(Modifier.fillMaxWidth().height(220.dp).homeKitSurface()) {
                KitJumpFace(
                    cols = 12,
                    rows = 3,
                    title = "Moonlight",
                    meta = "Android game · Played today · 4m played",
                    running = true,
                    art = null,
                    recent = listOf(
                        Triple("BachataS4", "Android · today", null),
                        Triple("DroidDeck", "Android · today", null),
                        Triple("iw4L", "Android · today", null),
                        Triple("ARMSX3", "Android · today", null),
                    ),
                    resumeLabel = "Resume",
                )
            }
        }
    }

    @Test fun allAppsSheet() = shoot("all-apps-sheet-832") {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("All Apps", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    listOf("Brave", "Calendar", "ARMSX2", "Discord", "Eden").forEach {
                        Text(it, color = Color(0xFF9A98A6))
                    }
                }
            }
            AllAppsOptionsSheet(
                app = InstalledApp("pkg.calendar", "Calendar", com.overclocked.launcher.data.AppCategory.ALL),
                isFavorite = false,
                isGame = false,
                isPinned = false,
                hasCustomArtwork = false,
                onLaunch = {},
                onToggleFavorite = {},
                onTogglePin = {},
                onEditArtwork = {},
                onEditMetadata = {},
                onSetGame = {},
                onSetCategory = {},
                onResetArtwork = {},
                onAppInfo = {},
                onUninstall = {},
                onDismiss = {},
                previewSettled = true,
            )
        }
    }

    @Test fun themesSettings() = shoot("themes-settings-832") {
        Row(Modifier.fillMaxSize().padding(16.dp)) {
            Box(Modifier.weight(1f)) { ThemesSettingsPage() }
            Text("LIVE PREVIEW", color = Color(0xFFE05C5C), modifier = Modifier.padding(start = 12.dp))
        }
    }

    @Test fun pinStyles() = shoot("pin-styles-832") {
        val looks = listOf(GameHomeLook.COVER, GameHomeLook.HERO, GameHomeLook.LOGO)
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            looks.forEach { look ->
                CompositionLocalProvider(
                    LocalAppArtwork provides mapOf("pkg.files" to Fake.keyart, "pkg.brave" to Fake.keyart),
                    LocalGameLook provides GameLookConfig(
                        appLooks = mapOf("pkg.files" to look.name, "pkg.brave" to look.name),
                        appHero = mapOf("pkg.files" to Fake.keyart, "pkg.brave" to Fake.keyart),
                        appLogo = mapOf("pkg.files" to Fake.icon, "pkg.brave" to Fake.icon),
                    ),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(look.label, color = Color.White, modifier = Modifier.width(90.dp))
                        Box(Modifier.width(160.dp).height(110.dp)) {
                            PinnedAppTile(
                                widget = HomeWidget("pin-files", HomeWidgetType.APP, "File Explorer", "pkg.files", 0, tileSizeForCells(2, 2)),
                                icon = null,
                                heightDp = 110f,
                                editing = false,
                                onLaunchApp = {},
                                onPickUp = {},
                                onFocusedItem = {},
                            )
                        }
                        Box(Modifier.width(160.dp).height(110.dp)) {
                            PinnedAppTile(
                                widget = HomeWidget("pin-brave", HomeWidgetType.APP, "Brave", "pkg.brave", 1, tileSizeForCells(2, 2)),
                                icon = null,
                                heightDp = 110f,
                                editing = false,
                                onLaunchApp = {},
                                onPickUp = {},
                                onFocusedItem = {},
                            )
                        }
                    }
                }
            }
        }
    }
}
