package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.overclocked.launcher.ui.screens.LockScreenBody
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.datastore.preferences.core.edit
import com.overclocked.launcher.data.downloadsDataStore
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.R
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.*
import com.overclocked.launcher.ui.components.*
import com.overclocked.launcher.ui.screens.*
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import org.junit.Rule
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Test

/**
 * v0.3.0 renders of the real launcher screens with fake data, at the Odin 3's
 * real scale (369 dpi x the 90% default UI scale), 1920x1080 as four quadrants.
 * Stitch: python3 tools/stitch_renders.py app/src/test/snapshots/images <out>
 */
class LauncherScreensRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(screenWidth = 960, screenHeight = 540, xdpi = 160, ydpi = 160,
            density = com.android.resources.Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE),
        showSystemUi = false, maxPercentDifference = 100.0,
    )

    private val odin = Density(2.30625f * 0.9f, 0.9f)

    private val fakeRegistry = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {}
        }
    }

    fun shoot(name: String, scene: @Composable () -> Unit) = (0..3).forEach { q ->
        paparazzi.snapshot("$name-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    CompositionLocalProvider(
                        LocalDensity provides odin,
                        LocalAccentColor provides Cc.DefaultAccent,
                        LocalActivityResultRegistryOwner provides fakeRegistry,
                        com.overclocked.launcher.ui.components.LocalPreviewArtwork provides mapOf(Fake.keyart to androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.preview_keyart)),
                    ) {
                        MaterialTheme(colorScheme = overclockedColorScheme(Cc.DefaultAccent), typography = OverclockedTypography) {
                            Box(Modifier.fillMaxSize()) { scene() }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Frame(tab: Int, greeting: String? = null, hints: Boolean = true, riftNav: Boolean = false, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            if (tab == 3) com.overclocked.launcher.ui.components.SettingsBackground(Modifier.fillMaxSize())
            else HomeBackgroundLayer(HomeBackground(), Modifier.fillMaxSize(), previewImage = painterResource(R.drawable.cc_preview_wallpaper), readabilityVeil = tab != 2)
            content()
            Box(Modifier.align(Alignment.TopCenter)) { LauncherTopBar(greeting, false, BatteryDisplayMode.ICON_AND_PERCENT, scrim = tab != 3) }
            if (riftNav) {
                com.overclocked.launcher.ui.components.RiftNavDock(
                    selectedTab = tab,
                    dockSize = DockSize.STANDARD,
                    dockPosition = DockPosition.LEFT,
                    showShoulders = hints,
                    onHome = {}, onGames = {}, onApps = {}, onSettings = {},
                    onPrev = {}, onNext = {},
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            } else {
                LauncherDock(tab, DockSize.STANDARD, onHome = {}, onGames = {}, onApps = {}, onSettings = {}, modifier = Modifier.align(Alignment.BottomStart))
            }
            if (hints) Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 10.dp).height(DockSize.STANDARD.barHeight), contentAlignment = Alignment.Center) {
                ControllerHintBar(tabHints(tab))
            }
            ControlCenterGrip(onOpen = {}, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }

    private fun withPad(ct: com.overclocked.launcher.data.ControllerType, content: @Composable () -> Unit): @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalControllerType provides ct) { content() }
    }
    @Test fun hintsPlayStation() = shoot("23-hints-playstation", withPad(com.overclocked.launcher.data.ControllerType.PLAYSTATION) { Frame(0, "Hello, TournamentChris") { HomeTab() } })
    @Test fun hintsNintendo() = shoot("24-hints-nintendo", withPad(com.overclocked.launcher.data.ControllerType.NINTENDO) { Frame(0, "Hello, TournamentChris") { HomeTab() } })

    @Test fun homeJump() = shoot("01c-home-jump") { Frame(0, "Hello, TournamentChris") { HomeTab(free = true, jumpUp = true) } }
    @Test fun homeJumpScrolled() = shoot("01d-home-jump-scrolled") { Frame(0, "Hello, TournamentChris") { HomeTab(free = true, jumpUp = true, scrolled = true) } }

    @Test fun homeGamesBoxArt() = shoot("01e-home-games-boxart") { Frame(0, "Hello, TournamentChris") { HomeTab(free = true, gamesWidget = true) } }
    @Test fun gamesWidgetStyles() = shoot("01f-games-widget-styles") {
        Frame(0, "Hello, TournamentChris") {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 58.dp, bottom = 92.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                com.overclocked.launcher.data.GamesWidgetStyle.entries.filter { it != com.overclocked.launcher.data.GamesWidgetStyle.OFF }.forEach { st ->
                    com.overclocked.launcher.ui.components.GamesLibraryWidgetCard(
                        style = st, games = Fake.games, gameArtwork = Fake.art, gameHeroArtwork = Fake.art, gameArtworkFit = emptyMap(),
                        size = com.overclocked.launcher.data.TileSize(1f, 118f), editing = false, onTap = {}, onLongPress = {},
                    )
                }
            }
        }
    }

    @Test fun home() = shoot("01-home") { Frame(0, "Hello, TournamentChris") { HomeTab() } }

    @Composable
    fun HomeTab(extraWidgets: List<com.overclocked.launcher.data.HomeWidget> = emptyList(), editing: Boolean = false, free: Boolean = false, jumpUp: Boolean = false, scrolled: Boolean = false, gamesWidget: Boolean = false) {
            UnifiedHomeScreen(
                games = Fake.games, pinnedItems = if (extraWidgets.isNotEmpty()) emptyList() else if (free) Fake.pinned.map { it.copy(gridRow = it.gridRow + 4) } else Fake.pinned,
                widgets = extraWidgets + if (free) (if (jumpUp) Fake.freeWidgets.map { w -> when (w.type) { com.overclocked.launcher.data.HomeWidgetType.JUMP_BACK_IN -> w.copy(gridCol = 3, gridRow = 2, size = w.size.copy(widthFraction = 0.5f, heightDp = 150f)); com.overclocked.launcher.data.HomeWidgetType.DRIVE_MODES -> w.copy(gridRow = 4); else -> w } } else if (gamesWidget) Fake.freeWidgets.filter { it.id != "stat-storage" }.map { w -> when (w.id) { "stat-games" -> w.copy(gridCol = 0, gridRow = 3, size = com.overclocked.launcher.data.TileSize(1f, 130f)); "hero-g1" -> w; else -> w.copy(gridRow = w.gridRow + 2) } } else Fake.freeWidgets) else Fake.widgets, statsStripVisible = !free,
                apps = Fake.apps, playtime = Fake.playtime, driveModeUi = Fake.drive,
                onLaunchApp = {}, onOpenLibrary = {}, onLaunchGame = {},
                gameArtwork = Fake.art, gameHeroArtwork = Fake.art, bottomClearance = 94.dp, previewScrollToEnd = scrolled,
                statSizes = Fake.statSizes, statOrder = listOf("storage", "games", "battery"),
                editing = editing,
            )
    }

    @Composable
    fun GamesTab() {
            LibraryScreen(
                games = Fake.games, romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs",
                emulatorChoices = emptyMap(), gridColumns = 5, playtime = Fake.playtime, hiddenGames = emptyList(),
                onPickFolder = {}, onUnlinkFolder = { _, _ -> }, onPickParentFolder = {}, onUnlinkParentFolder = {},
                onLaunchGame = {}, onChangeEmulator = {}, onPinGame = {}, onHideGame = {}, onUnhideGame = {},
                onOpenEmulatorInfo = {}, onOpenFileLocation = {}, onOpenSettings = {}, gameArtwork = Fake.art,
                bottomClearance = 72.dp,
            )
    }

    @Test fun games() = shoot("06-games") { Frame(1) { GamesTab() } }

    // 0.5.0: Cover Flow (Games tab toggle) + the flip carousel + the detail panel.
    private val cfGames = (Fake.games + Fake.games.map { it.copy(id = it.id + "b", title = it.title + " II") })
    private val cfArt = cfGames.associate { it.id to Fake.keyart }
    private val cfMeta = mapOf("g1" to GameMetadata(
        description = "A futuristic action game from PlatinumGames. You are a rookie in a special police task force, fighting alongside a Legion: a living weapon bound to you by a chain. Solve cases, fight chimeras and keep the Ark safe.",
        releaseYear = 2019, developer = "PlatinumGames", genres = listOf("Action", "Adventure"), players = "Single-player"))

    @Test fun v050GamesCoverFlowToggle() = shoot("50a-games-coverflow") {
        Frame(1) {
            LibraryScreen(
                games = cfGames, romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs",
                emulatorChoices = emptyMap(), gridColumns = 5, playtime = Fake.playtime, hiddenGames = emptyList(),
                onPickFolder = {}, onUnlinkFolder = { _, _ -> }, onPickParentFolder = {}, onUnlinkParentFolder = {},
                onLaunchGame = {}, onChangeEmulator = {}, onPinGame = {}, onHideGame = {}, onUnhideGame = {},
                onOpenEmulatorInfo = {}, onOpenFileLocation = {}, onOpenSettings = {}, gameArtwork = cfArt,
                libraryViewMode = GamesViewMode.COVER_FLOW,
                // B77: the real clearance for the Standard dock Frame draws (60 + 10 + 24).
                bottomClearance = 94.dp,
            )
        }
    }

    // B77: classic Cover Flow with portrait box art (crops of the preview key art), at rest and mid-scroll.
    @Composable
    private fun PortraitArt(content: @Composable (Map<String, String>) -> Unit) {
        val src = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.preview_keyart).asAndroidBitmap()
        val h = src.height
        val w = (h * 0.7f).toInt().coerceAtMost(src.width)
        val crops = (0 until 4).associate { k ->
            val x = ((src.width - w) * k / 3f).toInt()
            "portrait$k" to android.graphics.Bitmap.createBitmap(src, x, 0, w, h).asImageBitmap()
        }
        val art = cfGames.mapIndexed { i, g -> g.id to "portrait${i % 4}" }.toMap()
        CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalPreviewArtwork provides crops) { content(art) }
    }

    private fun coverFlowAt(name: String, pos: Float) = shoot(name) {
        Frame(1) {
            PortraitArt { art ->
                CoverFlowLibrary(
                    games = cfGames, gameArtwork = art, gameMetadata = cfMeta, emulatorLabelFor = { "Eden" },
                    isFavorite = { it.id == "g3" }, onLaunchGame = {}, onToggleFavorite = {}, onFetchMetadata = {},
                    initialPosition = pos,
                    modifier = Modifier.fillMaxSize().padding(top = 130.dp, bottom = 74.dp)
                )
            }
        }
    }
    @Test fun v077CoverFlowRest() = coverFlowAt("77a-coverflow-rest", 5f)
    @Test fun v077CoverFlowMid25() = coverFlowAt("77b-coverflow-mid-25", 5.25f)
    @Test fun v077CoverFlowMid50() = coverFlowAt("77c-coverflow-mid-50", 5.5f)
    @Test fun v077CoverFlowMid75() = coverFlowAt("77d-coverflow-mid-75", 5.75f)
    @Test fun v077CoverFlowStart() = coverFlowAt("77e-coverflow-first", 0f)

    @Test fun v050CoverFlowMidFlip() = shoot("50b-coverflow-midflip") {
        Frame(1) {
            CoverFlowLibrary(
                games = cfGames, gameArtwork = cfArt, gameMetadata = cfMeta, emulatorLabelFor = { "Eden" },
                isFavorite = { it.id == "g3" }, onLaunchGame = {}, onToggleFavorite = {}, onFetchMetadata = {},
                initialPosition = 4.4f,
                modifier = Modifier.fillMaxSize().padding(top = 130.dp, bottom = 74.dp)
            )
        }
    }

    // 0.5.0: wallpaper tiles, not downloaded / downloading / downloaded (check badge + X), and the delete confirmation.
    private val wpA = StockWallpaper("night-city", "Night City", "night-city.gif", 1_394_787, "")
    private val wpB = StockWallpaper("space-city", "Space City", "space-city.gif", 754_736, "")
    private val wpC = StockWallpaper("travel-mars", "Travel Mars", "travel-mars.gif", 172_797, "")

    @Test fun v050WallpaperTiles() = shoot("50d-wallpaper-tiles") {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF121116)).padding(40.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.widthIn(max = 900.dp)) {
                StockWallpaperTile(wpA, downloaded = false, progress = null, isApplied = false, isPreviewing = false,
                    onPreview = {}, onDownload = {}, onSet = {}, onDelete = {}, modifier = Modifier.weight(1f))
                StockWallpaperTile(wpB, downloaded = false, progress = 0.42f, isApplied = false, isPreviewing = true,
                    onPreview = {}, onDownload = {}, onSet = {}, onDelete = {}, modifier = Modifier.weight(1f))
                StockWallpaperTile(wpC, downloaded = true, progress = null, isApplied = true, isPreviewing = false,
                    onPreview = {}, onDownload = {}, onSet = {}, onDelete = {}, modifier = Modifier.weight(1f))
            }
        }
    }

    @Test fun v050WallpaperDeleteDialog() = shoot("50e-wallpaper-delete") {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF121116)))
        DeleteWallpaperDialog(label = "Travel Mars", onConfirm = {}, onDismiss = {})
    }

    @Test fun v050CoverFlowDetail() = shoot("50c-coverflow-detail") {
        Frame(1) {
            CoverFlowLibrary(
                games = cfGames, gameArtwork = cfArt, gameMetadata = cfMeta, emulatorLabelFor = { "Eden" },
                isFavorite = { it.id == "g1" }, onLaunchGame = {}, onToggleFavorite = {}, onFetchMetadata = {},
                initialIndex = 0, initiallySelected = true,
                modifier = Modifier.fillMaxSize().padding(top = 146.dp, bottom = 72.dp)
            )
        }
    }

    @Test fun v076Spines() = shoot("76-spines") {
        val img = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.preview_keyart)
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0B0B10)).padding(60.dp)) {
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Edge-slice fallback, a real spine (landscape scan, turned upright), the fallback again.
                Box(Modifier.requiredSize(26.dp, 280.dp)) { CoverSpine(art = img, spine = null, title = "Fallback slice", favorite = false, rightSide = { true }, height = 280.dp) }
                Box(Modifier.requiredSize(26.dp, 280.dp)) { CoverSpine(art = null, spine = img, title = "Real spine", favorite = true, rightSide = { true }, height = 280.dp) }
                Box(Modifier.requiredSize(26.dp, 280.dp)) { CoverSpine(art = img, spine = null, title = "Another", favorite = false, rightSide = { false }, height = 280.dp) }
            }
        }
    }

    @Test fun consoleOverlay() = shoot("07-console") {
        Frame(1) {
            GamesTab()
            com.overclocked.launcher.ui.screens.ConsoleGamesMenu(
                system = GameSystem.SWITCH, anchor = null, games = Fake.games.filter { it.system == GameSystem.SWITCH } + Fake.games.drop(2).map { it.copy(system = GameSystem.SWITCH) },
                emulatorLabelFor = { "Eden" }, playtime = Fake.playtime, gameArtwork = Fake.art, gameArtworkFit = emptyMap(),
                consoleDefaultEmulator = "Eden", layout = com.overclocked.launcher.data.GamesViewMode.GRID, onLayoutSelected = {},
                onPickFolder = {}, onLaunchGame = {}, onLongPressGame = {}, onClose = {}, initiallyOpen = true,
            )
        }
    }

    @Test fun gameOptions() = shoot("08-options") {
        Frame(1) { GamesTab() }
        run {
            Box(Modifier.fillMaxSize().background(com.overclocked.launcher.ui.components.ModalVeil), contentAlignment = Alignment.BottomCenter) {
                com.overclocked.launcher.ui.components.OptionsMenuContent(
                    title = "Astro Chain", subtitle = "Switch · via Eden",
                    options = listOf("Play", "Change emulator", "Pin to home", "Game details", "Edit artwork", "Open file location", "Emulator info", "Hide game").map { com.overclocked.launcher.ui.components.MenuOption(it) {} },
                    onDismiss = {}, modifier = Modifier.widthIn(max = 640.dp),
                )
            }
        }
    }

    @Test fun yMenu() = shoot("04-ymenu") {
        Frame(1) { GamesTab() }
        run {
            Box(Modifier.fillMaxSize().background(com.overclocked.launcher.ui.components.ModalVeil), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = 460.dp)) {
                    com.overclocked.launcher.ui.components.YContextMenuContent(
                        title = "Astro Chain",
                        rows = listOf(
                            com.overclocked.launcher.ui.components.YMenuRow("Play", CcIcons.Play, "A") {},
                            com.overclocked.launcher.ui.components.YMenuRow("Change emulator", CcIcons.Pad) {},
                            com.overclocked.launcher.ui.components.YMenuRow("Pin to home", CcIcons.Plus) {},
                            com.overclocked.launcher.ui.components.YMenuRow("More options", CcIcons.Dots, "Y") {},
                        ),
                        onDismiss = {},
                    )
                }
            }
        }
    }

    @Test fun gameDetail() = shoot("11-gamedetail") {
        Frame(1) { GamesTab() }
        run {
            Box(Modifier.fillMaxSize().background(com.overclocked.launcher.ui.components.ModalVeil), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.widthIn(max = 760.dp).fillMaxWidth().fillMaxHeight(0.9f)
                        .then(com.overclocked.launcher.ui.components.sheetEdge())
                        .background(com.overclocked.launcher.ui.components.SheetGlass, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .padding(top = 18.dp)
                ) {
                    com.overclocked.launcher.ui.screens.EmulatorPickerContent(
                        game = Fake.games[4].copy(emulatorOptions = listOf("Dolphin", "RetroArch")), rememberedEmulator = "Dolphin",
                        consoleDefaultEmulator = "Dolphin", gameDriveMode = null, onEmulatorChosen = {}, onUseConsoleDefault = {},
                        onDriveModeChosen = {}, onDismiss = {},
                        metadata = GameMetadata(
                            description = "Samus Aran lands on Tallon IV after a distress signal from a Space Pirate frigate, and uncovers the Phazon corruption spreading through the planet.",
                            hltbMainHours = 13.5, hltbExtraHours = 17.0, hltbCompletionistHours = 22.5, genre = "Action-adventure",
                            releaseYear = 2002, developer = "Retro Studios", publisher = "Nintendo", players = "Single-player",
                        ),
                    )
                }
            }
        }
    }

    @Test fun lock() = shoot("21-lock") {
        Box(Modifier.fillMaxSize()) {
            LockScreenBody(
                homeBackground = HomeBackground(), now = java.time.LocalDateTime.of(2026, 12, 2, 10, 2), clock24Hour = false,
                batteryLevel = 84, batteryCharging = false, notificationsOn = true,
                notifications = listOf(
                    com.overclocked.launcher.services.PostedNotification("com.discord", "Alex", "New message in #handhelds", 0L, "a"),
                    com.overclocked.launcher.services.PostedNotification("com.discord", "Sam", "Are you on tonight?", 0L, "b"),
                ),
                lockWidgets = listOf(HomeWidget("w-jbi", HomeWidgetType.JUMP_BACK_IN, "Jump back in", "", 0)),
                games = Fake.games, playtime = Fake.playtime, gameArtwork = Fake.art, installedApps = emptyList(),
                batterySamples = emptyList(), recentGame = Fake.games[0],
                dragOffset = { 0f }, onLongPress = {}, onOpenNotification = {}, onLaunchGame = {}, onDismiss = {},
                previewBackground = painterResource(R.drawable.cc_preview_wallpaper),
            )
        }
    }

    @Test fun setup() = shoot("22-setup") {
        com.overclocked.launcher.ui.screens.SetupScreen(
            isFirstRun = true, onDone = {}, onRequestBluetoothPermission = {}, onRequestHomeRole = {},
            userName = "TournamentChris",
        )
    }

    @Test fun notifications() = shoot("20-notifications") {
        Frame(0, "Hello, TournamentChris") { HomeTab() }
        CompositionLocalProvider(LocalDensity provides Density(1.2f, 1f)) {
            com.overclocked.launcher.ui.components.NotificationsPanel(
                Cc.DefaultAccent, {},
                preview = listOf(
                    com.overclocked.launcher.services.PostedNotification("com.discord", "Alex", "New message in #handhelds", 1764698280000, "a"),
                    com.overclocked.launcher.services.PostedNotification("com.discord", "Sam", "Are you on tonight?", 1764697980000, "b"),
                    com.overclocked.launcher.services.PostedNotification("com.aure.clustertune", "ClusterTune", "Balanced applied", 1764696060000, "c"),
                ),
            )
        }
    }

    @Test fun homeFree() = shoot("01b-home-free") { Frame(0, "Hello, TournamentChris") { HomeTab(free = true) } }

    @Test fun artworkBrowser() = shoot("19-artbrowser") {
        com.overclocked.launcher.ui.screens.ArtworkBrowserScreen(
            title = "Astro Chain", initialQuery = "Astro Chain", targetKey = "game-g1", apiKey = "preview",
            region = com.overclocked.launcher.data.SteamGridDb.ArtworkRegion.entries.first(), dataFolderUri = null,
            onArtworkChosen = {}, onOpenSettings = {}, onClose = {},
            previewImages = (1..14).map { com.overclocked.launcher.data.SteamGridDb.GridImage("u$it", "t$it", if (it % 3 == 0) "en" else "") },
            previewFirstIndex = 4,
        )
    }

    @Test fun v076ArtworkBrowserSources() = shoot("76-browse-artwork") {
        com.overclocked.launcher.ui.screens.ArtworkBrowserScreen(
            title = "Astro Chain", initialQuery = "Astro Chain", targetKey = "game-g1", apiKey = "preview",
            region = com.overclocked.launcher.data.SteamGridDb.ArtworkRegion.entries.first(), dataFolderUri = null,
            isGame = true, metadataCreds = MetadataCredentials(theGamesDbKey = "k"),
            onArtworkChosen = {}, onOpenSettings = {}, onClose = {},
            previewImages = (1..14).map { com.overclocked.launcher.data.SteamGridDb.GridImage("u$it", "t$it", if (it % 3 == 0) "en" else "") },
            previewFirstIndex = 0,
        )
    }

    @Test fun v076ArtworkScrapeTypes() = shoot("76-artwork-to-scrape") {
        com.overclocked.launcher.ui.screens.ArtworkScreen(
            games = Fake.games, gameArtwork = Fake.art, consoleArtwork = emptyMap(), gameMetadata = emptyMap(), outcomes = emptyMap(),
            scraping = false, scrapeProgress = null, scrapeStatus = null, keyValid = true, keyBlank = false,
            scrapeRegion = com.overclocked.launcher.data.SteamGridDb.ArtworkRegion.entries.first(), onScrapeRegionSelected = {},
            availablePlatforms = listOf(GameSystem.SWITCH, GameSystem.PS2, GameSystem.PSP), selectedPlatforms = emptySet(), onSelectedPlatformsChanged = {},
            scrapeTypesOff = setOf("LOGO"),
            onScrapeAll = {}, onScrapeGame = {}, onScrapeConsole = {}, onPickGameArtwork = {}, onPickConsoleArtwork = {},
            onRemoveGameArtwork = {}, onRemoveConsoleArtwork = {}, onFetchMetadata = {}, onClearDownloadedMedia = {}, cachedMediaCount = 12,
            onOpenSettings = {}, onBack = {}, previewFirstIndex = 1,
        )
    }

    @Test fun homeEdit() = shoot("02-homeedit") {
        Frame(0, "Hello, TournamentChris", hints = false) { HomeTab(editing = true) }
        Box(Modifier.fillMaxSize()) { Row(Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.overclocked.launcher.ui.components.PillButton("Done", onClick = {}, labelColor = Cc.DefaultAccent)
            com.overclocked.launcher.ui.components.PillButton("+ Add widget", onClick = {}, primary = true)
        } }
    }

    @Test fun battery() = shoot("05-battery") {
        Frame(0, "Hello, TournamentChris") { HomeTab() }
        val now = System.currentTimeMillis()
        com.overclocked.launcher.ui.components.BatteryDetailSheet(
            samples = (0..48).map { BatterySample(now - (48 - it) * 1_800_000L, (100 - it * 1.4).toInt().coerceAtLeast(20)) },
            onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
        )
    }

    @Test fun platforms() = shoot("17-platforms") {
        Frame(3) {
            com.overclocked.launcher.ui.screens.PlatformsScreen(
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", parentMatchedSystems = setOf("SWITCH", "PS2", "PSP", "GAMECUBE"),
                games = Fake.games, onAddFolder = {}, onReplaceFolder = { _, _ -> }, onRemoveFolder = { _, _ -> }, onOpenDroidDeck = {}, onBack = {},
                bottomClearance = 72.dp,
            )
        }
    }

    @Test fun artwork() = shoot("18-artwork") {
        com.overclocked.launcher.ui.screens.ArtworkScreen(
            games = Fake.games, gameArtwork = Fake.art, consoleArtwork = emptyMap(), gameMetadata = emptyMap(), outcomes = emptyMap(),
            scraping = false, scrapeProgress = null, scrapeStatus = null, keyValid = true, keyBlank = false,
            scrapeRegion = com.overclocked.launcher.data.SteamGridDb.ArtworkRegion.entries.first(), onScrapeRegionSelected = {},
            availablePlatforms = listOf(GameSystem.SWITCH, GameSystem.PS2, GameSystem.PSP), selectedPlatforms = emptySet(), onSelectedPlatformsChanged = {},
            onScrapeAll = {}, onScrapeGame = {}, onScrapeConsole = {}, onPickGameArtwork = {}, onPickConsoleArtwork = {},
            onRemoveGameArtwork = {}, onRemoveConsoleArtwork = {}, onFetchMetadata = {}, onClearDownloadedMedia = {}, cachedMediaCount = 12,
            onOpenSettings = {}, onBack = {},
        )
    }

    @Test fun artworkGames() = shoot("18b-artwork-games") {
        com.overclocked.launcher.ui.screens.ArtworkScreen(
            games = Fake.games, gameArtwork = Fake.art, consoleArtwork = emptyMap(), gameMetadata = emptyMap(), outcomes = emptyMap(),
            scraping = false, scrapeProgress = null, scrapeStatus = null, keyValid = true, keyBlank = false,
            scrapeRegion = com.overclocked.launcher.data.SteamGridDb.ArtworkRegion.entries.first(), onScrapeRegionSelected = {},
            availablePlatforms = listOf(GameSystem.SWITCH, GameSystem.PS2, GameSystem.PSP), selectedPlatforms = emptySet(), onSelectedPlatformsChanged = {},
            onScrapeAll = {}, onScrapeGame = {}, onScrapeConsole = {}, onPickGameArtwork = {}, onPickConsoleArtwork = {},
            onRemoveGameArtwork = {}, onRemoveConsoleArtwork = {}, onFetchMetadata = {}, onClearDownloadedMedia = {}, cachedMediaCount = 12,
            onOpenSettings = {}, onBack = {}, previewFirstIndex = 4,
        )
    }

    @Test fun apps() = shoot("12-apps") {
        Frame(2) {
            AppDrawerTab(Fake.apps, DrawerLayout.GRID, {}, onLaunchApp = {}, onPinApp = {}, onSetCategory = { _, _ -> },
                onAppInfo = {}, onUninstall = {}, bottomClearance = 72.dp, previewFocusFirst = true)
        }
    }

    @Test fun settings() = shoot("14-settings") {
        Frame(3) {
            SettingsScreen(
                userName = "TournamentChris", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFC258A0.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(customImageUri = "x"),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp,
            )
        }
    }

    @Test fun v076SettingsArtwork() = shoot("76-settings-artwork-sources") {
        Frame(3) {
            SettingsScreen(
                userName = "TournamentChris", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFC258A0.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(customImageUri = "x"),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp, initialPage = "ARTWORK",
                steamGridDbKey = "abc", metadataCreds = MetadataCredentials(screenScraperDevId = "d", screenScraperDevPassword = "p", theGamesDbKey = "k"),
            )
        }
    }

    @Test fun v041ControlPanel() = shoot("41a-control-panel-tab") {
        Frame(3) {
            SettingsScreen(
                userName = "TournamentChris", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFC258A0.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(customImageUri = "x"),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp, initialPage = "CONTROL_PANEL",
            )
        }
    }

    fun settingsShoot(name: String, scene: @Composable () -> Unit) = (0..3).forEach { q ->
        paparazzi.snapshot("$name-q$q") {
            Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                Box(Modifier.requiredSize(1920.dp, 1080.dp).offset(x = (-960 * (q % 2)).dp, y = (-540 * (q / 2)).dp)) {
                    CompositionLocalProvider(
                        LocalDensity provides odin,
                        LocalAccentColor provides androidx.compose.ui.graphics.Color(0xFFE05C5C),
                        LocalActivityResultRegistryOwner provides fakeRegistry,
                        com.overclocked.launcher.ui.components.LocalPreviewArtwork provides mapOf(Fake.keyart to androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.preview_keyart)),
                    ) {
                        MaterialTheme(colorScheme = overclockedColorScheme(androidx.compose.ui.graphics.Color(0xFFE05C5C)), typography = OverclockedTypography) {
                            Box(Modifier.fillMaxSize()) { scene() }
                        }
                    }
                }
            }
        }
    }

    private fun seedDriverCatalog() {
        val body = runCatching {
            java.net.URL("https://overclockedhq.com/drivers.json").openStream().bufferedReader().use { it.readText() }
        }.getOrElse {
            """{"checked":"2026-12-28","drivers":[{"id":"winnative","name":"WinNative Turnip (WN-Turnip)","maintainer":"WinNative","type":"turnip","gens":["8xx"],"latest":[{"tag":"v1.19"}]},{"id":"stevenmxz","name":"Adreno-Tools-Drivers","maintainer":"StevenMXZ","type":"turnip","gens":["8xx"],"latest":[{"tag":"latest"}]},{"id":"gungnir","name":"Gungnir","maintainer":"portaps","type":"turnip","gens":["8xx"],"latest":[{"tag":"alpha"}]}]}"""
        }
        kotlinx.coroutines.runBlocking {
            paparazzi.context.downloadsDataStore.edit { prefs ->
                prefs[androidx.datastore.preferences.core.stringPreferencesKey("drivers_json")] = body
                prefs[androidx.datastore.preferences.core.longPreferencesKey("drivers_fetched_at")] = System.currentTimeMillis()
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("drivers_error")] = false
            }
        }
        val file = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; explicitNulls = false }
            .decodeFromString(com.overclocked.launcher.data.DriversFile.serializer(), body)
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.drivers = DriversCache(
            drivers = file.drivers,
            checked = file.checked.ifBlank { null },
            fetchedAt = System.currentTimeMillis(),
            error = false,
        )
    }

    @Test fun settingsRedesignDownloads() = settingsShoot("settings-redesign-downloads") {
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview = null
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = false
        seedDriverCatalog()
        Frame(3, riftNav = true) {
            SettingsScreen(
                userName = "Player One", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFE05C5C.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp,
                initialPage = "DOWNLOADS", initialDownloadsTab = "emu",
            )
        }
    }

    @Test fun settingsRedesignGpuDrivers() = settingsShoot("settings-redesign-gpu-drivers") {
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview = null
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = false
        seedDriverCatalog()
        Frame(3, riftNav = true) {
            SettingsScreen(
                userName = "Player One", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFE05C5C.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp,
                initialPage = "DOWNLOADS", initialDownloadsTab = "drv",
            )
        }
    }

    @Test fun settingsRedesignAppearance() = settingsShoot("settings-redesign-appearance") {
        Frame(3, riftNav = true) {
            SettingsScreen(
                userName = "Player One", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFE05C5C.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp,
                initialPage = "APPEARANCE",
            )
        }
    }

    private fun settingsRender(page: String, downloadsTab: String? = null): @Composable () -> Unit = {
        if (page != "DOWNLOADS") {
            com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview = null
            com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = false
        }
        Frame(3, riftNav = true) {
            SettingsScreen(
                userName = "Player One", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFE05C5C.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp,
                initialPage = page, initialDownloadsTab = downloadsTab,
            )
        }
    }

    @Test fun settingsRedesignThemes() = settingsShoot("settings-redesign-themes") { settingsRender("THEMES")() }
    @Test fun settingsRedesignLibrary() = settingsShoot("settings-redesign-library") { settingsRender("LIBRARY")() }
    @Test fun settingsRedesignRadio() = settingsShoot("settings-redesign-radio") { settingsRender("RADIO")() }
    @Test fun settingsRedesignOverlays() = settingsShoot("settings-redesign-overlays") { settingsRender("OVERLAYS")() }
    @Test fun settingsRedesignAccounts() = settingsShoot("settings-redesign-accounts") { settingsRender("ACCOUNTS")() }
    @Test fun settingsRedesignSystem() = settingsShoot("settings-redesign-system") { settingsRender("SYSTEM")() }

    @Test fun settingsRedesignDownloadingRing() = settingsShoot("settings-redesign-downloading-ring") {
        seedDriverCatalog()
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = false
        val entry = EmulatorCatalog.byId("azahar") ?: EmulatorCatalog.entries.first()
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview =
            com.overclocked.launcher.ui.screens.SettingsDownloadPreview(
                name = entry.name,
                subtitle = entry.systems,
                logoRes = entry.logoRes,
                driver = false,
                progress = 0.62f,
                installed = false,
                downloading = true,
                stepInstall = "Install with the system installer",
            )
        settingsRender("DOWNLOADS", "emu")()
    }

    @Test fun settingsRedesignGpuDriverFolders() = settingsShoot("settings-redesign-gpu-driver-folders") {
        seedDriverCatalog()
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview = null
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = true
        settingsRender("DOWNLOADS", "drv")()
    }

    @Test fun settingsRedesignInstalledRing() = settingsShoot("settings-redesign-installed-ring") {
        seedDriverCatalog()
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.scrollToEnd = false
        val entry = EmulatorCatalog.byId("azahar") ?: EmulatorCatalog.entries.first()
        com.overclocked.launcher.ui.screens.SettingsDownloadsPreview.ringPreview =
            com.overclocked.launcher.ui.screens.SettingsDownloadPreview(
                name = entry.name,
                subtitle = entry.systems + " · 2127.1.1",
                logoRes = entry.logoRes,
                driver = false,
                progress = 1f,
                installed = true,
                downloading = false,
                stepInstall = "Install with the system installer",
            )
        settingsRender("DOWNLOADS", "emu")()
    }

    @Test fun v042SettingsAbout() = shoot("42a-settings-sidebar-about") {
        Frame(3) {
            SettingsScreen(
                userName = "TournamentChris", onUserNameChanged = {},
                uiScale = 0.9f, onUiScaleChanged = {}, accentArgb = 0xFFC258A0.toInt(), onAccentChanged = {},
                dockSize = DockSize.STANDARD, onDockSizeSelected = {}, dockPosition = DockPosition.LEFT, onDockPositionSelected = {},
                gridColumns = 5, onGridColumnsSelected = {}, homeBackground = HomeBackground(customImageUri = "x"),
                onBuiltInBackgroundSelected = {}, onPickBackgroundImage = {}, onRemoveCustomBackground = {},
                romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs", onPickFolder = {}, onUnlinkFolder = { _, _ -> },
                onPickParentFolder = {}, onUnlinkParentFolder = {}, onRescan = {}, scanning = false, bottomClearance = 72.dp, initialPage = "ABOUT",
            )
        }
    }

    @Test fun v042HomeHintX() = shoot("42b-home-hints-x-edit") {
        Frame(0, "Hello, TournamentChris", hints = false) { HomeTab() }
        Box(Modifier.fillMaxSize().padding(end = 16.dp, bottom = 10.dp), contentAlignment = Alignment.BottomEnd) {
            Box(Modifier.height(DockSize.STANDARD.barHeight), contentAlignment = Alignment.Center) {
                ControllerHintBar(tabHints(0, com.overclocked.launcher.data.ControllerType.XBOX_360, gameFocused = true))
            }
        }
    }

    // Build 35: X Edit is on the home bar with nothing game-focused too.
    @Test fun v045HomeHintAlways() = shoot("45a-home-hints-x-always") {
        Frame(0, "Hello, TournamentChris", hints = false) { HomeTab() }
        Box(Modifier.fillMaxSize().padding(end = 16.dp, bottom = 10.dp), contentAlignment = Alignment.BottomEnd) {
            Box(Modifier.height(DockSize.STANDARD.barHeight), contentAlignment = Alignment.Center) {
                ControllerHintBar(tabHints(0, com.overclocked.launcher.data.ControllerType.XBOX_360, gameFocused = false))
            }
        }
    }

    @Test fun v041SetupCc() = shoot("41b-setup-control-center") {
        com.overclocked.launcher.ui.screens.SetupScreen(
            isFirstRun = true, onDone = {}, onRequestBluetoothPermission = {}, onRequestHomeRole = {},
            userName = "TournamentChris", initialStep = 1,
        )
    }

    private fun setupStep(step: Int, name: String) = shoot(name) {
        com.overclocked.launcher.ui.screens.SetupScreen(
            isFirstRun = true, onDone = {}, onRequestBluetoothPermission = {}, onRequestHomeRole = {},
            userName = "TournamentChris",
            parentRomFolder = if (step == 4) "content://roms/Games" else null,
            parentMatchedSystems = if (step == 4) setOf("PS2", "PSP", "SWITCH", "GAMECUBE", "WII", "PS1", "N64", "GBA") else emptySet(),
            dataFolderUri = if (step == 5) "content://com.android.externalstorage.documents/tree/primary%3ARift%20Launcher" else null,
            initialStep = step,
        )
    }

    @Test fun setupRedesign0() = setupStep(0, "setup-redesign-0-permissions")
    @Test fun setupRedesign1() = setupStep(1, "setup-redesign-1-control-center")
    @Test fun setupRedesign2() = setupStep(2, "setup-redesign-2-language")
    @Test fun setupRedesign3() = setupStep(3, "setup-redesign-3-profile")
    @Test fun setupRedesign4() = setupStep(4, "setup-redesign-4-rom")
    @Test fun setupRedesign5() = setupStep(5, "setup-redesign-5-data")
    @Test fun setupRedesign6() = setupStep(6, "setup-redesign-6-scrapers")
    @Test fun setupRedesign7() = setupStep(7, "setup-redesign-7-accounts")

    @Test fun setupRedesign7Qr() {
        com.overclocked.launcher.ui.screens.setup.SetupAccountsPreview.mode = "qr"
        try { setupStep(7, "setup-redesign-7-accounts-qr") } finally { com.overclocked.launcher.ui.screens.setup.SetupAccountsPreview.mode = null }
    }

    @Test fun setupRedesign7Linked() {
        com.overclocked.launcher.ui.screens.setup.SetupAccountsPreview.mode = "linked"
        try { setupStep(7, "setup-redesign-7-accounts-linked") } finally { com.overclocked.launcher.ui.screens.setup.SetupAccountsPreview.mode = null }
    }

    @Test fun v041AllGamesGrid() = shoot("41c-all-games-grid") {
        Frame(0, "Hello, TournamentChris") { HomeTab(free = true, gamesWidget = true) }
        com.overclocked.launcher.ui.components.GamesDetailSheet(
            games = Fake.games + Fake.games.map { it.copy(id = it.id + "b", title = it.title + " II") },
            playtime = Fake.playtime, emulatorLabelFor = { "Eden" }, onClose = {}, onLaunchGame = {},
            onChangeEmulator = {}, onPinGame = {}, onHideGame = {}, onOpenEmulatorInfo = {}, onOpenFileLocation = {},
            gameArtwork = Fake.art,
        )
    }

    @Test fun v041LookMenu() = shoot("41d-game-look-menu") {
        Frame(0, "Hello, TournamentChris") { HomeTab() }
        Box(Modifier.fillMaxSize().background(com.overclocked.launcher.ui.components.ModalVeil), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 460.dp)) {
                com.overclocked.launcher.ui.components.YContextMenuContent(
                    title = "Astro Chain look",
                    rows = listOf(
                        com.overclocked.launcher.ui.components.YMenuRow("Box cover", CcIcons.Play, "On") {},
                        com.overclocked.launcher.ui.components.YMenuRow("Hero image", CcIcons.Cam) {},
                        com.overclocked.launcher.ui.components.YMenuRow("Logo (no art yet)", CcIcons.Cam) {},
                    ),
                    onDismiss = {},
                )
            }
        }
    }

    // ---- v0.3.4 renders ----
    private val teal = androidx.compose.ui.graphics.Color(0xFF2EC4B6)
    private val pcGames = listOf(
        GameEntry("PC:sc:app.gamenative/1", "Hollow Knight", GameSystem.PC, emptyList(), launchSpec = "shortcut:app.gamenative/1"),
        GameEntry("PC:sc:app.gamenative/2", "Hades", GameSystem.PC, emptyList(), launchSpec = "shortcut:app.gamenative/2"),
        GameEntry("PC:m:a1", "Celeste", GameSystem.PC, emptyList(), launchSpec = "steam:504230"),
        GameEntry("PC:m:a2", "Stardew Valley", GameSystem.PC, emptyList()),
        GameEntry("PC:m:a3", "Elden Ring", GameSystem.PC, emptyList(), launchSpec = "steam:1245620"),
    )
    private val longTitles = listOf(
        GameEntry("l1", "Castlevania Symphony of the Night", GameSystem.PS1, emptyList()),
        GameEntry("l2", "The Legend of Zelda Ocarina of Time", GameSystem.N64, emptyList()),
        GameEntry("l3", "Xenoblade Chronicles X", GameSystem.WIIU, emptyList()),
        GameEntry("l4", "Metroid Prime", GameSystem.GAMECUBE, emptyList()),
        GameEntry("l5", "Shin Megami Tensei Nocturne", GameSystem.PS2, emptyList()),
        GameEntry("l6", "Kirby", GameSystem.GBA, emptyList()),
        GameEntry("l7", "Final Fantasy Tactics The War of the Lions", GameSystem.PSP, emptyList()),
    )

    @Composable
    private fun Teal(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalAccentColor provides teal) {
            MaterialTheme(colorScheme = overclockedColorScheme(teal), typography = OverclockedTypography) { content() }
        }
    }

    @Test fun v034StatusPillTeal() = shoot("34a-statuspill-teal") {
        Teal {
            Frame(0, "Hello, TournamentChris") { HomeTab(free = true) }
            // Wi-Fi 6 badge, enlarged 4x (the render machine has no Wi-Fi).
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Box(Modifier.background(androidx.compose.ui.graphics.Color(0xF0121116), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(18.dp)) {
                CompositionLocalProvider(LocalDensity provides Density(odin.density * 4f, 1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WifiGlyph(connected = true, signalLevel = 3, standardLabel = "6")
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 6.dp))
                        WifiGlyph(connected = true, signalLevel = 2, standardLabel = "5")
                    }
                }
            } }
        }
    }

    private fun panelScene(progress: Float): @Composable () -> Unit = {
        Teal {
            val anchor = androidx.compose.runtime.remember { StatusPillAnchor() }
            CompositionLocalProvider(LocalStatusPillAnchor provides anchor) {
                Frame(0, "Hello, TournamentChris") { HomeTab() }
                CompositionLocalProvider(LocalDensity provides Density(1.2f, 1f)) {
                    NotificationsPanel(
                        teal, {},
                        preview = listOf(
                            com.overclocked.launcher.services.PostedNotification("com.discord", "Alex", "New message in #handhelds", 1764698280000, "a"),
                            com.overclocked.launcher.services.PostedNotification("com.discord", "Sam", "Are you on tonight?", 1764697980000, "b"),
                            com.overclocked.launcher.services.PostedNotification("com.aure.clustertune", "ClusterTune", "Balanced applied", 1764696060000, "c"),
                        ),
                        previewProgress = progress,
                    )
                }
            }
        }
    }
    @Test fun v034PanelOpen() = shoot("34b-notifications-open", panelScene(1f))
    @Test fun v034PanelMorph() = shoot("34c-notifications-morph-35", panelScene(0.35f))
    @Test fun v034PanelMorph2() = shoot("34c2-notifications-morph-65", panelScene(0.65f))

    @Test fun v034Placeholders() = shoot("34d-carousel-placeholders") {
        Frame(0, "Hello, TournamentChris") {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 58.dp, bottom = 92.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART, com.overclocked.launcher.data.GamesWidgetStyle.COLLAGE).forEach { st ->
                    GamesLibraryWidgetCard(
                        style = st, games = longTitles, gameArtwork = emptyMap(), gameHeroArtwork = emptyMap(), gameArtworkFit = emptyMap(),
                        size = TileSize(1f, 150f), editing = false, onTap = {}, onLongPress = {},
                    )
                }
            }
        }
    }

    @Test fun v034HomeWidgets() = shoot("34e-home-widgets") { Frame(0, "Hello, TournamentChris") { HomeTab(free = true) } }

    @Test fun v034GamesSteam() = shoot("34f-games-steam-folder") {
        Frame(1) {
            LibraryScreen(
                games = Fake.games + pcGames, romFolders = Fake.romFolders, parentRomFolder = "/storage/emulated/0/ROMs",
                emulatorChoices = emptyMap(), gridColumns = 5, playtime = Fake.playtime, hiddenGames = emptyList(),
                onPickFolder = {}, onUnlinkFolder = { _, _ -> }, onPickParentFolder = {}, onUnlinkParentFolder = {},
                onLaunchGame = {}, onChangeEmulator = {}, onPinGame = {}, onHideGame = {}, onUnhideGame = {},
                onOpenEmulatorInfo = {}, onOpenFileLocation = {}, onOpenSettings = {}, gameArtwork = Fake.art,
                bottomClearance = 72.dp,
            )
        }
    }

    @Test fun v034SteamContents() = shoot("34g-steam-folder-contents") {
        Frame(1) {
            GamesTab()
            ConsoleGamesMenu(
                system = GameSystem.PC, anchor = null, games = pcGames,
                emulatorLabelFor = { "GameNative" }, playtime = Fake.playtime, gameArtwork = Fake.art, gameArtworkFit = emptyMap(),
                consoleDefaultEmulator = "GameNative", layout = com.overclocked.launcher.data.GamesViewMode.GRID, onLayoutSelected = {},
                onPickFolder = {}, onLaunchGame = {}, onLongPressGame = {}, onClose = {}, initiallyOpen = true,
            )
        }
    }

    @Test fun v034CenteredOptions() = shoot("34h-centered-options") {
        Frame(1) { GamesTab() }
        Box(Modifier.fillMaxSize().background(ModalVeil), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(0.92f).widthIn(max = 600.dp)) {
                OptionsMenuContent(
                    title = "Hades", subtitle = "Steam / PC · via GameNative",
                    options = listOf("Play", "Change front-end", "Pin to home", "Game details", "Edit artwork", "Remove from Steam / PC", "Hide game").map { MenuOption(it) {} },
                    onDismiss = {}, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                )
            }
        }
    }

    // ---- v0.3.5 (lean) ----
    @Test fun v035StatusPill() = shoot("35a-statuspill") {
        Frame(0, "Hello, TournamentChris") { HomeTab(free = true) }
        val anchor = androidx.compose.runtime.remember { StatusPillAnchor() }
        CompositionLocalProvider(LocalStatusPillAnchor provides anchor) {
            CompositionLocalProvider(LocalDensity provides Density(1.2f, 1f)) {
                NotificationsPanel(
                    Cc.DefaultAccent, {},
                    preview = listOf(
                        com.overclocked.launcher.services.PostedNotification("com.discord", "Alex", "New message in #handhelds", 1764698280000, "a"),
                    ),
                    previewProgress = 1f,
                )
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                androidx.compose.foundation.layout.Box(Modifier.padding(end = 18.dp, top = 8.dp)) {
                    StatusPill(use24Hour = false, batteryDisplay = BatteryDisplayMode.ICON_AND_PERCENT)
                }
            }
        }
    }

    @Test fun v035About() = shoot("35b-about") {
        Frame(3) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(start = 36.dp, end = 28.dp, top = 50.dp, bottom = 70.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(0.72f).align(Alignment.TopEnd)) {
                    com.overclocked.launcher.ui.components.AboutCard(
                        preview = com.overclocked.launcher.data.DeviceSnapshot(
                            launcherVersion = "0.3.5",
                            launcherCode = 28,
                            deviceName = "AYN Odin 3",
                            manufacturer = "AYN",
                            model = "Odin3",
                            chip = "Snapdragon 8 Elite",
                            gpu = "Adreno (TM) 830",
                            ramTotalBytes = 12L * 1024 * 1024 * 1024,
                            storageTotalBytes = 512L * 1024 * 1024 * 1024,
                            storageFreeBytes = 200L * 1024 * 1024 * 1024,
                            androidRelease = "15",
                            sdk = 35,
                            screenWidth = 1920,
                            screenHeight = 1080,
                            densityDpi = 369,
                        )
                    )
                }
            }
        }
    }

    // ---- v0.4.0 renders ----
    /** The launcher's chromeless overlay pill, at the anchor (as MainActivity draws it). */
    @Composable
    private fun OverlayPill(anchor: StatusPillAnchor) {
        var cb by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        Box(Modifier.fillMaxSize().onGloballyPositioned { cb = it.boundsInRoot() }) {
            val b = anchor.bounds; val c = cb
            if (b != null && c != null) {
                val d = LocalDensity.current
                Box(
                    Modifier
                        .offset { androidx.compose.ui.unit.IntOffset((b.left - c.left).toInt(), (b.top - c.top).toInt()) }
                        .requiredSize(with(d) { b.width.toDp() }, with(d) { b.height.toDp() })
                ) { StatusPill(use24Hour = false, batteryDisplay = BatteryDisplayMode.ICON_AND_PERCENT, chromeless = true, registerAnchor = false) }
            }
        }
    }

    private fun morphScene(progress: Float): @Composable () -> Unit = {
        val anchor = androidx.compose.runtime.remember { StatusPillAnchor() }
        CompositionLocalProvider(LocalStatusPillAnchor provides anchor) {
            Frame(0, "Hello, TournamentChris") { HomeTab() }
            CompositionLocalProvider(LocalDensity provides Density(1.2f, 1f)) {
                NotificationsPanel(
                    Cc.DefaultAccent, {},
                    preview = listOf(
                        com.overclocked.launcher.services.PostedNotification("com.discord", "Alex", "New message in #handhelds", 1764698280000, "a"),
                        com.overclocked.launcher.services.PostedNotification("com.discord", "Sam", "Are you on tonight?", 1764697980000, "b"),
                        com.overclocked.launcher.services.PostedNotification("com.aure.clustertune", "ClusterTune", "Balanced applied", 1764696060000, "c"),
                    ),
                    previewProgress = progress,
                )
            }
            OverlayPill(anchor)
        }
    }
    @Test fun v040Morph0() = shoot("40a1-pill-morph-15", morphScene(0.15f))
    @Test fun v040Morph1() = shoot("40a2-pill-morph-50", morphScene(0.5f))
    @Test fun v040Morph2() = shoot("40a3-pill-morph-open", morphScene(1f))

    private val importedPc = listOf(
        com.overclocked.launcher.data.ImportedPcGame("Hades", "1145360", "STEAM"),
        com.overclocked.launcher.data.ImportedPcGame("Cyberpunk 2077", "1091500", "STEAM", imageUri = "dd-art"),
        com.overclocked.launcher.data.ImportedPcGame("Balatro", "2379780", "STEAM"),
        com.overclocked.launcher.data.ImportedPcGame("Alan Wake 2", "dc9d2e595d0e4650b35d659f90d41059", "EPIC"),
        com.overclocked.launcher.data.ImportedPcGame("The Witcher 3", "1207664643", "GOG", imageUri = "dd-art"),
    )
    @Test fun v040SteamImported() = shoot("40c-steam-folder-imported") {
        val all = com.overclocked.launcher.data.PcLibrary.combine(
            pcGames.filter { it.id.startsWith("PC:sc:") },
            listOf(com.overclocked.launcher.data.ManualPcGame("PC:m:a1", "Celeste", "504230")),
            importedPc,
        )
        val art = Fake.art.values.first().let { k -> all.filter { it.title in listOf("Cyberpunk 2077", "The Witcher 3", "Hollow Knight") }.associate { it.id to k } }
        Frame(1) {
            GamesTab()
            ConsoleGamesMenu(
                system = GameSystem.PC, anchor = null, games = all,
                emulatorLabelFor = { g -> if (g.launchSpec?.startsWith("droiddeck:") == true) "DroidDeck" else "GameNative" },
                playtime = Fake.playtime, gameArtwork = art, gameArtworkFit = emptyMap(),
                consoleDefaultEmulator = "GameNative", layout = com.overclocked.launcher.data.GamesViewMode.LIST, onLayoutSelected = {},
                onPickFolder = {}, onLaunchGame = {}, onLongPressGame = {}, onClose = {}, initiallyOpen = true,
            )
        }
    }

    @Test fun v040RiftAbout() = shoot("40d-rift-about") {
        Frame(3) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(start = 36.dp, end = 28.dp, top = 50.dp, bottom = 70.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(0.72f).align(Alignment.TopEnd)) {
                    com.overclocked.launcher.ui.components.AboutCard(
                        preview = com.overclocked.launcher.data.DeviceSnapshot(
                            launcherVersion = "0.4.0",
                            launcherCode = 30,
                            deviceName = "AYN Odin 3",
                            manufacturer = "AYN",
                            model = "Odin3",
                            chip = "Snapdragon 8 Elite",
                            gpu = "Adreno (TM) 830",
                            ramTotalBytes = 12L * 1024 * 1024 * 1024,
                            storageTotalBytes = 512L * 1024 * 1024 * 1024,
                            storageFreeBytes = 200L * 1024 * 1024 * 1024,
                            androidRelease = "15",
                            sdk = 35,
                            screenWidth = 1920,
                            screenHeight = 1080,
                            densityDpi = 369,
                        )
                    )
                }
            }
        }
    }

    // Build 36: pinned Android apps with custom art, and the X look menu on one of them.
    private val appWidgets = listOf(
        com.overclocked.launcher.data.HomeWidget("app-eden", com.overclocked.launcher.data.HomeWidgetType.APP, "Eden", "pkg.eden", 10, com.overclocked.launcher.data.TileSize(1f / 6f, 140f), 0, 3),
        com.overclocked.launcher.data.HomeWidget("app-ppsspp", com.overclocked.launcher.data.HomeWidgetType.APP, "PPSSPP", "pkg.ppsspp", 11, com.overclocked.launcher.data.TileSize(2f / 6f, 140f), 1, 3),
        com.overclocked.launcher.data.HomeWidget("app-dolphin", com.overclocked.launcher.data.HomeWidgetType.APP, "Dolphin", "pkg.dolphin", 12, com.overclocked.launcher.data.TileSize(1f / 6f, 140f), 3, 3),
    )

    @Composable
    private fun AppArtScene(content: @Composable () -> Unit) {
        val art = mapOf("pkg.eden" to Fake.keyart, "pkg.ppsspp" to Fake.keyart)
        CompositionLocalProvider(
            com.overclocked.launcher.ui.components.LocalAppArtwork provides art,
            com.overclocked.launcher.ui.components.LocalGameLook provides com.overclocked.launcher.ui.components.GameLookConfig(
                appLooks = mapOf("pkg.ppsspp" to "HERO"), appHero = mapOf("pkg.ppsspp" to Fake.keyart),
            ),
        ) {
            Frame(0, "Hello, TournamentChris") { HomeTab(extraWidgets = appWidgets, scrolled = true) }
            content()
        }
    }

    @Test fun v046AppTilesCustomArt() = shoot("46a-app-tiles-custom-art") { AppArtScene {} }

    @Test fun v046AppLookMenu() = shoot("46b-app-look-menu") {
        AppArtScene {
            Box(Modifier.fillMaxSize().background(com.overclocked.launcher.ui.components.ModalVeil), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = 460.dp)) {
                    com.overclocked.launcher.ui.components.YContextMenuContent(
                        title = "Eden look",
                        rows = com.overclocked.launcher.appLookMenuRows(
                            current = com.overclocked.launcher.data.GameHomeLook.COVER,
                            slotPaths = mapOf(
                                com.overclocked.launcher.data.ArtworkSlot.ICON to Fake.keyart,
                                com.overclocked.launcher.data.ArtworkSlot.HERO to Fake.keyart,
                                com.overclocked.launcher.data.ArtworkSlot.LOGO to null,
                            ),
                            onLook = {}, onChangeArt = {}, onReset = {},
                        ),
                        onDismiss = {},
                    )
                }
            }
        }
    }

    // Build 37: the Logo look keeps the hero behind the logo, shown together (game tile and app tile).
    @Test fun v047LogoLookHeroPlusLogo() = shoot("47a-logo-look-hero-plus-logo") {
        val keyart = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.preview_keyart)
        val logo = androidx.compose.runtime.remember {
            val bmp = android.graphics.Bitmap.createBitmap(640, 220, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 120f; isFakeBoldText = true; textAlign = android.graphics.Paint.Align.CENTER }
            c.drawText("ASTRO", 320f, 120f, paint); paint.textSize = 64f; c.drawText("CHAIN", 320f, 200f, paint)
            bmp.asImageBitmap()
        }
        val widgets = listOf(
            com.overclocked.launcher.data.HomeWidget("game-g3", com.overclocked.launcher.data.HomeWidgetType.GAME, "Persona 4", "g3", 10, com.overclocked.launcher.data.TileSize(2f / 6f, 140f), 0, 3),
            com.overclocked.launcher.data.HomeWidget("app-eden", com.overclocked.launcher.data.HomeWidgetType.APP, "Eden", "pkg.eden", 11, com.overclocked.launcher.data.TileSize(2f / 6f, 140f), 2, 3),
        )
        CompositionLocalProvider(
            com.overclocked.launcher.ui.components.LocalPreviewArtwork provides mapOf(Fake.keyart to keyart, "preview-logo" to logo),
            com.overclocked.launcher.ui.components.LocalAppArtwork provides emptyMap(),
            com.overclocked.launcher.ui.components.LocalGameLook provides com.overclocked.launcher.ui.components.GameLookConfig(
                looks = mapOf("g3" to "LOGO"), hero = mapOf("g3" to Fake.keyart), logo = mapOf("g3" to "preview-logo"),
                appLooks = mapOf("pkg.eden" to "LOGO"), appHero = mapOf("pkg.eden" to Fake.keyart), appLogo = mapOf("pkg.eden" to "preview-logo"),
            ),
        ) {
            Frame(0, "Hello, TournamentChris") { HomeTab(extraWidgets = widgets, scrolled = true) }
        }
    }
}
