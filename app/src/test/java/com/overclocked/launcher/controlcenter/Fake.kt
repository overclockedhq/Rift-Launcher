package com.overclocked.launcher.controlcenter

import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.*
import com.overclocked.launcher.ui.components.DriveModeUi
import java.io.File

/** Fake launcher data for render tests (never shipped). */
object Fake {
    private fun res(n: String) = File("src/test/resources/preview/$n").absolutePath
    val keyart = res("keyart.png")
    val games = listOf(
        GameEntry("g1", "Astro Chain", GameSystem.SWITCH, listOf("Eden"), lastPlayedMinutes = 760),
        GameEntry("g2", "Evil West", GameSystem.SWITCH, listOf("Eden"), lastPlayedMinutes = 120),
        GameEntry("g3", "Persona 4", GameSystem.PS2, listOf("AetherSX2")),
        GameEntry("g4", "Crisis Core", GameSystem.PSP, listOf("PPSSPP")),
        GameEntry("g5", "Metroid Prime", GameSystem.GAMECUBE, listOf("Dolphin")),
        GameEntry("g6", "Pokemon Emerald", GameSystem.GBA, listOf("mGBA")),
        GameEntry("g7", "Castlevania SotN", GameSystem.PS1, listOf("DuckStation")),
        GameEntry("g8", "Zelda OoT", GameSystem.N64, listOf("Mupen64Plus FZ")),
        GameEntry("g9", "Fire Emblem", GameSystem.N3DS, listOf("Azahar")),
    )
    val art = mapOf("g1" to keyart, "g2" to keyart)
    val playtime = mapOf("game:g1" to PlaytimeEntry(760, System.currentTimeMillis() - 3_600_000), "game:g2" to PlaytimeEntry(120, System.currentTimeMillis() - 86_400_000))
    val apps = listOf("DroidDeck", "Eden", "PPSSPP", "ClusterTune", "Dolphin", "RetroArch", "AetherSX2", "DuckStation", "YouTube", "Chrome", "Discord", "Steam Link", "Files", "Settings", "Moonlight", "Spotify")
        .map { InstalledApp("pkg." + it.lowercase().replace(" ", ""), it, if (it in listOf("Eden", "PPSSPP", "Dolphin", "RetroArch", "AetherSX2", "DuckStation")) com.overclocked.launcher.data.AppCategory.EMULATORS else com.overclocked.launcher.data.AppCategory.ALL) }
    val pinned = listOf("DroidDeck", "Eden", "PPSSPP", "ClusterTune").mapIndexed { i, n -> PinnedItem("pkg." + n.lowercase(), n, i, TileSize(1f / 6f, 96f), gridCol = 3 + (i % 3), gridRow = 2 + i / 3) }
    val widgets = listOf(
        HomeWidget("hero-g1", HomeWidgetType.HERO, "Astro Chain", "g1", 0, TileSize(0.5f, 192f), 0, 0),
        HomeWidget("device-visual", HomeWidgetType.DEVICE_VISUAL, "Device visual", "", 1, TileSize(0.5f, 96f), 3, 0),
        HomeWidget("clock", HomeWidgetType.CLOCK, "Clock", "", 2, TileSize(1f / 6f, 96f), 3, 1),
        HomeWidget("jump-back-in", HomeWidgetType.JUMP_BACK_IN, "Jump back in", "", 3, TileSize(2f / 6f, 96f), 4, 1),
        HomeWidget("quick-settings", HomeWidgetType.QUICK_SETTINGS, "Quick settings", "", 4, TileSize(3f / 6f, 96f), 0, 2),
    )
    /** v0.3.1: ClusterTune and the stats placed mid-screen, no stat strip on top. */
    val freeWidgets = listOf(
        HomeWidget("hero-g1", HomeWidgetType.HERO, "Astro Chain", "g1", 0, TileSize(0.5f, 192f), 0, 0),
        HomeWidget("device-visual", HomeWidgetType.DEVICE_VISUAL, "Device visual", "", 1, TileSize(0.5f, 96f), 3, 0),
        HomeWidget("stat-storage", HomeWidgetType.STAT, "Storage", "storage", 2, TileSize(2f / 6f, 80f), 3, 1),
        HomeWidget("stat-games", HomeWidgetType.STAT, "Games", "games", 3, TileSize(1f / 6f, 80f), 5, 1),
        HomeWidget("drive-modes", HomeWidgetType.DRIVE_MODES, "Drive modes", "", 4, TileSize(0.5f, 96f), 0, 2),
        HomeWidget("jump-back-in", HomeWidgetType.JUMP_BACK_IN, "Jump back in", "", 5, TileSize(2f / 6f, 96f), 0, 4),
        HomeWidget("quick-settings", HomeWidgetType.QUICK_SETTINGS, "Quick settings", "", 6, TileSize(3f / 6f, 96f), 3, 4),
    )
    val statSizes = mapOf("storage" to TileSize(2f / 6f, 80f), "games" to TileSize(2f / 6f, 80f), "battery" to TileSize(2f / 6f, 80f))
    val drive = DriveModeUi(
        status = ClusterTune.Status.Unavailable(null), currentMode = ClusterTune.DriveMode.BALANCED, applying = false,
        note = "Applied in ClusterTune.", showInstallAction = false, showOpenAction = false,
        onApply = {}, onOpenClusterTune = {}, onInstallClusterTune = {},
    )
    val romFolders = mapOf("SWITCH" to listOf("/storage/emulated/0/ROMs/switch"), "PS2" to listOf("/storage/emulated/0/ROMs/ps2"))
}
