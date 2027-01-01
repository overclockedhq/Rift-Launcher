package com.overclocked.launcher.controlcenter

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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as AndroidDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.FinishedPlaySession
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.ui.components.AllGamesWidgetDetail
import com.overclocked.launcher.ui.components.BatteryFullView
import com.overclocked.launcher.ui.components.BatteryUiModel
import com.overclocked.launcher.ui.components.ConsoleGameOptionsPanel
import com.overclocked.launcher.ui.components.GamesLibraryScreen
import com.overclocked.launcher.ui.components.LibraryNav
import com.overclocked.launcher.ui.components.LibraryViewMode
import com.overclocked.launcher.ui.components.LocalCanvasScale
import com.overclocked.launcher.ui.components.buildBatteryUiModel
import com.overclocked.launcher.ui.screens.LockFocus
import com.overclocked.launcher.ui.screens.LockFocusKind
import com.overclocked.launcher.ui.screens.LockNexusGlance
import com.overclocked.launcher.ui.screens.LockNowPlaying
import com.overclocked.launcher.ui.screens.LockScreenBody
import com.overclocked.launcher.ui.theme.LocalAccentColor
import java.io.File
import java.time.LocalDateTime
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced. */
class SallyPolishRenderTest {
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
        CcRefreshFlags.glass = true
        CcRefreshFlags.reduceMotion = false
    }

    private val accent = Color(0xFFE05C5C)

    private fun art(n: Int): String {
        val names = listOf("alan.jpg", "ac.jpg", "astral.jpg", "nfs.jpg", "wolf.jpg", "cover.jpg")
        return File("src/test/resources/preview/xy/${names[n % names.size]}").absolutePath
    }

    private val games: List<GameEntry> = buildList {
        val named = listOf(
            Triple("Alan Wake", GameSystem.XBOX360, "g-aw"),
            Triple("Assassin's Creed Black Flag Resynced", GameSystem.PS3, "g-ac"),
            Triple("ASTRAL CHAIN", GameSystem.SWITCH, "g-as"),
            Triple("Atomic Heart", GameSystem.PC, "g-ah"),
            Triple("BioShock Remastered", GameSystem.SWITCH, "g-bs"),
            Triple("Borderlands 2", GameSystem.PS3, "g-b2"),
        )
        named.forEach { (title, sys, id) -> add(GameEntry(id, title, sys, listOf(sys.defaultEmulator))) }
        var n = 1
        while (size < 18) {
            add(GameEntry("gx$n", "Title $n", GameSystem.XBOX360, listOf("Xendroid+")))
            n++
        }
    }

    private val gameArt = games.mapIndexed { i, g -> g.id to art(i % 52) }.toMap()
    private val playtime = games.mapIndexed { i, g ->
        "game:${g.id}" to PlaytimeEntry(40 + i * 3, System.currentTimeMillis() - i * 86_400_000L)
    }.toMap()
    private val gamesWidget = HomeWidget("stat-games", HomeWidgetType.STAT, "All games", "games", 0, TileSize(1f / 6f, 80f), 5, 1)

    private fun batteryModel(): BatteryUiModel {
        val now = 1_704_067_200_000L
        val samples = (0..8).map { i -> BatterySample(now - (8 - i) * 15 * 60_000L, 90 - i) }
        return buildBatteryUiModel(
            level = 77, charging = false, full = false, watts = 4.9f,
            samples = samples, sessions = emptyList(), chargeRemainingMs = -1L,
            powerSave = false, nowMs = now,
        )
    }

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalAccentColor provides accent) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
        }
    }

    @Test
    fun consoleOptionsSettled() = paparazzi.snapshot("polish-console-options-settled") {
        val cover = BitmapFactory.decodeFile(File("src/test/resources/preview/console-options/cover.jpg").absolutePath)?.asImageBitmap()
        Frame {
            ConsoleGameOptionsPanel(
                game = GameEntry("astral", "Astral Chain", GameSystem.SWITCH, listOf("Eden"), fileUri = "content://rom/astral"),
                emulatorLabel = "Eden",
                boxArt = cover,
                heroArt = cover,
                artworkFit = ArtworkFit.DEFAULT,
                playtime = PlaytimeEntry(totalMinutes = 380, lastPlayedEpochMs = System.currentTimeMillis() - 2 * 86_400_000L),
                onPlay = {}, onDetails = {}, onPin = {}, onHide = {}, onReportCompat = {},
                onRemovePc = null, onChangeEmulator = {}, onEmulatorInfo = {}, onOpenFile = {},
                onChangeArtwork = {}, onScrapeArtwork = {}, onBrowseArtwork = {}, onArtworkFit = {},
                onSaveFit = {}, onDismiss = {}, previewSettled = true, previewFocus = "play",
            )
        }
    }

    @Test
    fun consoleOptionsLongTitle() = paparazzi.snapshot("polish-console-options-long-title") {
        val cover = BitmapFactory.decodeFile(File("src/test/resources/preview/console-options/cover.jpg").absolutePath)?.asImageBitmap()
        Frame {
            ConsoleGameOptionsPanel(
                game = GameEntry(
                    "long",
                    "The Legend of Zelda Tears of the Kingdom Collector Edition Extra Long Title",
                    GameSystem.SWITCH,
                    listOf("Eden"),
                ),
                emulatorLabel = "Eden",
                boxArt = cover,
                heroArt = cover,
                artworkFit = ArtworkFit.DEFAULT,
                playtime = PlaytimeEntry(totalMinutes = 120, lastPlayedEpochMs = System.currentTimeMillis()),
                onPlay = {}, onDetails = {}, onPin = {}, onHide = {}, onReportCompat = {},
                onRemovePc = null, onChangeEmulator = {}, onEmulatorInfo = {}, onOpenFile = {},
                onChangeArtwork = {}, onScrapeArtwork = {}, onBrowseArtwork = {}, onArtworkFit = {},
                onSaveFit = {}, onDismiss = {}, previewSettled = true, previewFocus = "play",
            )
        }
    }

    @Test
    fun libraryGrid() = paparazzi.snapshot("polish-library-grid") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
            )
        }
    }

    @Test
    fun libraryMorphMid() = paparazzi.snapshot("polish-library-morph-mid") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                initialView = LibraryViewMode.GRID,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
                previewMorph = 0.5f, previewMorphFromList = true,
            )
        }
    }

    @Test
    fun libraryExitMid() = paparazzi.snapshot("polish-library-exit-mid") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
                previewExit = 0.5f,
            )
        }
    }

    @Test
    fun librarySortMid() = paparazzi.snapshot("polish-library-sort-mid") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
                previewSortOpen = true, previewSortT = 0.5f,
            )
        }
    }

    @Test
    fun allGamesDetail() = paparazzi.snapshot("polish-all-games-detail") {
        Frame {
            AllGamesWidgetDetail(
                widget = gamesWidget, games = games, playtime = playtime,
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open",
            )
        }
    }

    @Test
    fun allGamesSystemPreview() = paparazzi.snapshot("polish-all-games-system") {
        Frame {
            AllGamesWidgetDetail(
                widget = gamesWidget, games = games, playtime = playtime,
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "sys0",
            )
        }
    }

    @Test
    fun batteryFull() = paparazzi.snapshot("polish-battery-full") {
        Frame {
            BatteryFullView(
                samples = emptyList(), sessions = emptyList(),
                onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
                previewSettled = true, previewModel = batteryModel(),
            )
        }
    }

    @Test
    fun batteryExitMid() = paparazzi.snapshot("polish-battery-exit-mid") {
        Frame {
            BatteryFullView(
                samples = emptyList(), sessions = emptyList(),
                onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
                previewSettled = true, previewModel = batteryModel(), previewExit = 0.5f,
                previewElapsedMs = 1800L,
            )
        }
    }

    private val now = LocalDateTime.of(2026, 12, 31, 15, 51)
    private fun nowMs(minAgo: Long) =
        now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - minAgo * 60_000L

    private val notes = listOf(
        PostedNotification("com.overclocked.launcher", "Control center edge handle", "Swipe in from the edge over any app.", nowMs(1), "r1"),
        PostedNotification("com.overclocked.launcher", "Rift lock screen is on", "Shows over the system lock screen when the display wakes", nowMs(1), "r2"),
        PostedNotification("com.discord", "DroidDeck #announcements", "The new update is ready. Check what's changed.", nowMs(3), "d1"),
        PostedNotification("com.discord", "DroidDeck #handhelds", "Anyone up for a co-op session tonight?", nowMs(8), "d2"),
        PostedNotification("com.discord", "DroidDeck #general", "Your message received a reply.", nowMs(12), "d3"),
        PostedNotification("com.ochq.nexus", "You're still #1 on Nexus", "Two friends are online and ready to play.", nowMs(15), "n1"),
        PostedNotification("com.android.documentsui", "Download finished", "Your files are ready in Downloads.", nowMs(22), "f1"),
    )

    private fun shootLock(
        name: String,
        expanded: String? = null,
        focus: LockFocus = LockFocus(LockFocusKind.UNLOCK),
        arriveMs: Float = -1f,
        dismissMs: Float = -1f,
        expandMs: Float = -1f,
        motion: Boolean = false,
    ) {
        paparazzi.snapshot(name) {
            val loader = SallyPolishRenderTest::class.java.classLoader
            val wall = loader?.getResourceAsStream("lock_wallpaper.jpg")?.use { BitmapFactory.decodeStream(it) }
            CompositionLocalProvider(
                LocalDensity provides Density(1f, 1f),
                LocalAccentColor provides accent,
                LocalCanvasScale provides (832f / 1920f),
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                    if (wall != null) {
                        Image(wall.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    LockScreenBody(
                        homeBackground = HomeBackground(),
                        now = now,
                        clock24Hour = false,
                        batteryLevel = 77,
                        batteryCharging = false,
                        notificationsOn = true,
                        notifications = notes,
                        lockWidgets = emptyList(),
                        games = listOf(GameEntry("proto", "Prototype", GameSystem.XBOX360, listOf("Xendroid+"))),
                        playtime = emptyMap(),
                        gameArtwork = emptyMap(),
                        installedApps = emptyList(),
                        batterySamples = emptyList(),
                        recentGame = GameEntry("proto", "Prototype", GameSystem.XBOX360, listOf("Xendroid+")),
                        dragOffset = { 0f },
                        onLongPress = {},
                        onOpenNotification = {},
                        onLaunchGame = {},
                        onDismiss = {},
                        wifiLabel = "Wi-Fi",
                        nowPlaying = LockNowPlaying("Rift Radio", true),
                        nexus = LockNexusGlance(true, "TournamentChris", true, 4, 1785, 2, null, 1),
                        appMeta = mapOf(
                            "com.overclocked.launcher" to com.overclocked.launcher.ui.screens.LockAppMeta("Rift", null),
                            "com.discord" to com.overclocked.launcher.ui.screens.LockAppMeta("Discord", null),
                            "com.ochq.nexus" to com.overclocked.launcher.ui.screens.LockAppMeta("Nexus", null),
                            "com.android.documentsui" to com.overclocked.launcher.ui.screens.LockAppMeta("Files", null),
                        ),
                        previewBackground = wall?.let { BitmapPainter(it.asImageBitmap()) },
                        reducedMotion = !motion,
                        settled = true,
                        focus = focus,
                        expandedPackage = expanded,
                        previewElapsedMs = 2000f,
                        previewArriveMs = arriveMs,
                        previewDismissMs = dismissMs,
                        previewExpandMs = expandMs,
                    )
                }
            }
        }
    }

    @Test
    fun playlistExisting() = paparazzi.snapshot("polish-playlist-existing") {
        val cover = BitmapFactory.decodeFile(File("src/test/resources/preview/add-playlist/cover.jpg").absolutePath)?.asImageBitmap()
        val home = BitmapFactory.decodeFile(File("src/test/resources/preview/add-playlist/home.jpg").absolutePath)?.asImageBitmap()
        Frame {
            com.overclocked.launcher.ui.components.AddToPlaylistPanel(
                game = GameEntry("mcla", "Midnight Club Los Angeles Complete Edition", GameSystem.XBOX360, listOf("Xendroid+")),
                emulatorLabel = "Xendroid+",
                boxArt = cover,
                playlists = listOf(
                    com.overclocked.launcher.data.Playlist("pl-racing", "Racing", List(11) { "g$it" } + "mcla", 1L),
                    com.overclocked.launcher.data.Playlist("pl-couch", "Couch co-op", List(8) { "c$it" }, 2L),
                    com.overclocked.launcher.data.Playlist("pl-backlog", "Backlog", List(24) { "b$it" }, 3L),
                ),
                onToggle = { _, _ -> true },
                onCreate = { com.overclocked.launcher.ui.components.AddToPlaylistCreateResult.Failed },
                onDismiss = {},
                previewSettled = true,
                previewFocus = "create",
                previewDraft = "Night drives",
                previewHome = home,
            )
        }
    }

    @Test fun lockDefault() = shootLock("polish-lock-default")
    @Test fun lockExpanded() = shootLock(
        "polish-lock-expanded",
        expanded = "com.discord",
        focus = LockFocus(LockFocusKind.NOTE, noteKey = "d1"),
    )
    @Test fun lockExpandMid() = shootLock(
        "polish-lock-expand-mid",
        expanded = "com.discord",
        focus = LockFocus(LockFocusKind.NOTE, noteKey = "d1"),
        expandMs = 120f,
        motion = true,
    )
    @Test fun lockArriveMid() = shootLock("polish-lock-arrive-mid", arriveMs = 320f, motion = true)
    @Test fun lockDismissMid() = shootLock("polish-lock-dismiss-mid", dismissMs = 110f, motion = true)
}
