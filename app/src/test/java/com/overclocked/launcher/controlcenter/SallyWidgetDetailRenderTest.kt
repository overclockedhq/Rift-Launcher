package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.FinishedPlaySession
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.components.AllGamesWidgetDetail
import com.overclocked.launcher.ui.components.BatteryFullView
import com.overclocked.launcher.ui.components.BatteryUiModel
import com.overclocked.launcher.ui.components.BatteryWidgetDetail
import com.overclocked.launcher.ui.components.GamesLibraryScreen
import com.overclocked.launcher.ui.components.LibraryNav
import com.overclocked.launcher.ui.components.LibraryViewMode
import com.overclocked.launcher.ui.components.PlayedFilter
import com.overclocked.launcher.ui.components.ThermalsWidgetDetail
import com.overclocked.launcher.ui.components.buildBatteryUiModel
import com.overclocked.launcher.ui.theme.LocalAccentColor
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp. Glass theme forced on. */
class SallyWidgetDetailRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = com.android.resources.Density.MEDIUM,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    @Before
    fun glass() {
        RiftThemeLive.pack = BuiltInThemes.glass
        CcRefreshFlags.glass = true
        CcRefreshFlags.reduceMotion = true
    }

    private val accent = Color(0xFFE05C5C)

    private fun art(n: Int) = java.io.File("src/test/resources/preview/sally-games/%02d.jpg".format(n)).absolutePath

    private val games: List<GameEntry> = buildList {
        val named = listOf(
            Triple("Alan Wake", GameSystem.XBOX360, "g-aw"),
            Triple("Assassin's Creed Black Flag Resynced", GameSystem.PS3, "g-ac"),
            Triple("ASTRAL CHAIN", GameSystem.SWITCH, "g-as"),
            Triple("Atomic Heart", GameSystem.PC, "g-ah"),
            Triple("BioShock Remastered", GameSystem.SWITCH, "g-bs"),
            Triple("Borderlands 2", GameSystem.PS3, "g-b2"),
            Triple("Call of Duty_ Black Ops", GameSystem.PC, "g-cod"),
            Triple("Crackdown", GameSystem.XBOX360, "g-cr"),
            Triple("Crackdown 2", GameSystem.XBOX360, "g-c2"),
            Triple("Cyberpunk 2077", GameSystem.PC, "g-cp"),
            Triple("Dark Cloud", GameSystem.PS2, "g-dc"),
            Triple("Deadpool", GameSystem.XBOX360, "g-dp"),
        )
        named.forEach { (title, sys, id) -> add(GameEntry(id, title, sys, listOf(sys.defaultEmulator))) }
        add(GameEntry("g-ln", "Launcher.exe", GameSystem.PC, listOf("GameNative"), fileUri = "content://roms/Launcher.exe"))
        add(GameEntry("g-sf", "Soulframe.msl", GameSystem.PC, listOf("GameNative"), fileUri = "content://roms/Soulframe.msl"))
        val targets = mapOf(
            GameSystem.XBOX360 to 19, GameSystem.PC to 18, GameSystem.SWITCH to 5,
            GameSystem.PS3 to 4, GameSystem.PS2 to 3, GameSystem.GAMECUBE to 3, GameSystem.PSP to 2,
        )
        var n = 1
        targets.forEach { (sys, want) ->
            while (count { it.system == sys } < want) {
                add(GameEntry("gx$n", "Title $n", sys, listOf(sys.defaultEmulator)))
                n++
            }
        }
    }

    private val gameArt = games.mapIndexedNotNull { i, g ->
        if (g.id == "g-ln" || g.id == "g-sf") null else g.id to art(i % 52)
    }.toMap()

    private val playtime = games.mapIndexed { i, g ->
        "game:${g.id}" to if (i < 18) PlaytimeEntry(40 + i * 3, System.currentTimeMillis() - i * 86_400_000L) else PlaytimeEntry()
    }.toMap()

    private val gamesWidget = HomeWidget("stat-games", HomeWidgetType.STAT, "All games", "games", 0, TileSize(1f / 6f, 80f), 5, 1)
    private val thermalsWidget = HomeWidget("thermals", HomeWidgetType.THERMALS, "Thermals", "C", 0, TileSize(0.5f, 96f), 0, 2)
    private val batteryWidget = HomeWidget("battery", HomeWidgetType.BATTERY_FORECAST, "Battery", "", 0, TileSize(1f / 3f, 96f), 2, 2)

    private fun batteryModel(charging: Boolean, learning: Boolean = false): BatteryUiModel {
        val now = 1_704_067_200_000L
        val samples = if (learning) {
            listOf(BatterySample(now - 30 * 60_000L, 78), BatterySample(now, 77))
        } else {
            val anchors = listOf(
                0 to 100, 2 to 94, 4 to 87, 6 to 79, 8 to 70, 10 to 62, 12 to 55,
                15 to 86, 16 to 86, 18 to 84, 20 to 82, 22 to 79, 24 to 77,
            )
            (0..24).map { i ->
                val left = anchors.last { it.first <= i }
                val right = anchors.first { it.first >= i }
                val level = if (left.first == right.first) left.second
                else left.second + (right.second - left.second) * (i - left.first) / (right.first - left.first)
                BatterySample(now - (24 - i) * 15 * 60_000L, level)
            }
        }
        val sessions = listOf(
            FinishedPlaySession("game:g-aw", "Metal Gear Rising", now - 5 * 3_600_000L, now - 4 * 3_600_000L),
            FinishedPlaySession("game:g-dc", "Hades", now - 4 * 3_600_000L, now - 3 * 3_600_000L),
            FinishedPlaySession("game:g-dp", "Midnight Club", now - 90 * 60_000L, now - 20 * 60_000L),
        )
        return buildBatteryUiModel(
            level = 77,
            charging = charging,
            full = false,
            watts = if (charging) 15.8f else 4.9f,
            samples = samples,
            sessions = sessions,
            chargeRemainingMs = if (charging) 33 * 60_000L else -1L,
            powerSave = false,
            nowMs = now,
        )
    }

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalAccentColor provides accent) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121116))) { content() }
        }
    }

    @Test
    fun allGamesDetail() = paparazzi.snapshot("all-games-detail-832") {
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
    fun allGamesSystemPreview() = paparazzi.snapshot("all-games-system-preview-832") {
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
    fun libraryGrid() = paparazzi.snapshot("library-grid-832") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                initialNav = LibraryNav(), initialView = LibraryViewMode.GRID,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
            )
        }
    }

    @Test
    fun libraryList() = paparazzi.snapshot("library-list-832") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                initialNav = LibraryNav(), initialView = LibraryViewMode.LIST,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
            )
        }
    }

    @Test
    fun libraryFiltered() = paparazzi.snapshot("library-filtered-832") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                initialNav = LibraryNav(system = GameSystem.XBOX360), initialView = LibraryViewMode.GRID,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
            )
        }
    }

    @Test
    fun libraryMorphMid() = paparazzi.snapshot("library-morph-mid-832") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = gameArt, gameHeroArtwork = emptyMap(),
                initialNav = LibraryNav(played = PlayedFilter.ALL), initialView = LibraryViewMode.GRID,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
                previewMorph = 0.5f, previewMorphFromList = true,
            )
        }
    }

    @Test
    fun libraryNoArt() = paparazzi.snapshot("library-no-art-832") {
        Frame {
            GamesLibraryScreen(
                games = games, playtime = playtime, emulatorLabelFor = { it.system.defaultEmulator },
                gameArtwork = emptyMap(), gameHeroArtwork = emptyMap(),
                initialNav = LibraryNav(played = PlayedFilter.ALL), initialView = LibraryViewMode.GRID,
                onClose = {}, onLaunchGame = {}, onOpenOptions = {}, previewSettled = true,
            )
        }
    }

    @Test
    fun thermalsDetail() = paparazzi.snapshot("thermals-detail-832") {
        Frame {
            ThermalsTracker.reset()
            val cpu = listOf(34,34,35,34,36,38,40,43,47,45,44,42,41,42,40,39,40,38,37,38,39,38,37,36,37,38,37,36,37,37)
            val gpu = listOf(33,34,33,34,35,35,36,38,40,41,40,39,38,38,37,36,37,36,35,36,36,37,36,35,36,36,35,36,36,36)
            val bat = listOf(24,24,24,24,24,24,24,25,25,25,25,25,25,25,26,26,26,25,25,25,25,25,25,25,25,25,25,25,25,25)
            cpu.indices.forEach { i -> ThermalsTracker.recordSensors(cpu[i], gpu[i], bat[i]) }
            ThermalsWidgetDetail(
                widget = thermalsWidget, wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open",
                previewStats = CcStats(cpuTemp = 37, gpuTemp = 36, cpuLoad = 16, gpuLoad = 0, ramUsedGb = 4.1f, ramTotalGb = 14.8f, displayRefreshHz = 120),
                previewBatteryTemp = 25, previewPeak = 47,
            )
        }
    }

    @Test
    fun batteryPanelDischarging() = paparazzi.snapshot("battery-panel-discharging-832") {
        Frame {
            BatteryWidgetDetail(
                widget = batteryWidget, samples = emptyList(), sessions = emptyList(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open", previewModel = batteryModel(false),
            )
        }
    }

    @Test
    fun batteryPanelCharging() = paparazzi.snapshot("battery-panel-charging-832") {
        Frame {
            BatteryWidgetDetail(
                widget = batteryWidget, samples = emptyList(), sessions = emptyList(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open", previewModel = batteryModel(true),
            )
        }
    }

    @Test
    fun batteryFullDischarging() = paparazzi.snapshot("battery-full-discharging-832") {
        Frame {
            BatteryFullView(
                samples = emptyList(), sessions = emptyList(),
                onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
                previewSettled = true, previewModel = batteryModel(false),
            )
        }
    }

    @Test
    fun batteryChartDraw400() = paparazzi.snapshot("battery-chart-draw-400-832") {
        Frame {
            BatteryWidgetDetail(
                widget = batteryWidget, samples = emptyList(), sessions = emptyList(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open", previewModel = batteryModel(false),
                previewElapsedMs = 400,
            )
        }
    }

    @Test
    fun batteryChartDraw1200() = paparazzi.snapshot("battery-chart-draw-1200-832") {
        Frame {
            BatteryWidgetDetail(
                widget = batteryWidget, samples = emptyList(), sessions = emptyList(), wallpaperPath = null,
                onOpenFullView = {}, onWidgetOptions = {}, onDismiss = {},
                previewSettled = true, previewFocus = "open", previewModel = batteryModel(false),
                previewElapsedMs = 1200,
            )
        }
    }

    @Test
    fun batteryFullCharging() = paparazzi.snapshot("battery-full-charging-832") {
        Frame {
            BatteryFullView(
                samples = emptyList(), sessions = emptyList(),
                onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
                previewSettled = true, previewModel = batteryModel(true),
            )
        }
    }

    @Test
    fun batteryFullLearning() = paparazzi.snapshot("battery-full-learning-832") {
        Frame {
            BatteryFullView(
                samples = emptyList(), sessions = emptyList(),
                onClose = {}, onOpenBatterySettings = {}, onOpenBatterySaverSettings = {},
                previewSettled = true, previewModel = batteryModel(false, learning = true),
            )
        }
    }
}
