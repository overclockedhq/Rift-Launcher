package com.overclocked.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.platformBadgeText
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.PillButton
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Platforms management screen (v0.1.6; Dec 16, 2026 redo to the
 * approved mockup): every linked platform as a per-console-style
 * card — name top-left, badge top-right, then labeled Folders /
 * Games / Artwork sections with pill actions, mirroring the
 * per-console settings cards section for section. Unlinked
 * platforms live behind "+ Add platform".
 *
 * - A platform can be added directly: pick it under Add platform
 *   and choose its ROM folder — no parent folder needed.
 * - A platform's folders live anywhere the system folder picker
 *   can reach (internal storage, SD card, external SSD), not only
 *   inside the one big parent ROM folder.
 * - Multiple folders per platform: a platform draws games from
 *   every folder linked to it.
 * - Removing or changing a folder updates the Games tab on the
 *   next rescan; a platform with no games anywhere stops showing
 *   there (existing rule).
 * - Steam / PC has no ROM folder — it opens DroidDeck.
 * - Rescan re-scans every folder (the library scan is global);
 *   Scrape missing scrapes that platform's artwork.
 */

private val PlatformBadgePalette = listOf(
    Color(0xFFC62F27), Color(0xFF1D3FAE), Color(0xFF4B2E83), Color(0xFF23272E),
    Color(0xFF0E6E6E), Color(0xFFA8540F), Color(0xFF2E7FC2), Color(0xFF3FAE74),
    Color(0xFFC258A0), Color(0xFF6B5CE7)
)

private fun platformBadgeColor(system: GameSystem): Color = when (system) {
    GameSystem.SWITCH -> Color(0xFFC62F27)
    GameSystem.PS2 -> Color(0xFF1D3FAE)
    GameSystem.GAMECUBE -> Color(0xFF4B2E83)
    GameSystem.PSP -> Color(0xFF23272E)
    GameSystem.N3DS -> Color(0xFF0E6E6E)
    GameSystem.ARCADE -> Color(0xFFA8540F)
    else -> PlatformBadgePalette[
        ((system.name.hashCode() % PlatformBadgePalette.size) + PlatformBadgePalette.size) %
            PlatformBadgePalette.size
    ]
}

@Composable
private fun PlatformSectionLabel(text: String) {
    Text(text, style = sans(12f, 800, OverclockedColors.TextMuted))
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun PlatformStatPill(text: String, good: Boolean = false) {
    Text(
        text,
        style = mono(10.5f, 700, if (good) OverclockedColors.Ok else OverclockedColors.TextMuted),
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (good) OverclockedColors.Ok.copy(alpha = 0.12f) else Color(0xB324232B),
                RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
fun PlatformsScreen(
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    parentMatchedFolders: Map<String, String> = emptyMap(),
    games: List<GameEntry>,
    onAddFolder: (GameSystem) -> Unit,
    onReplaceFolder: (GameSystem, String) -> Unit,
    onRemoveFolder: (GameSystem, String) -> Unit,
    onOpenDroidDeck: () -> Unit,
    onOpenMachlator: () -> Unit = {},
    onBack: () -> Unit,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
    // Dec 16 redo: per-platform Games/Artwork sections. Defaults keep
    // older call sites compiling; MainActivity passes the real data.
    gameArtwork: Map<String, String> = emptyMap(),
    consoleArtwork: Map<String, String> = emptyMap(),
    onScrapeConsole: (GameSystem) -> Unit = {},
    onRescan: () -> Unit = {},
    scanning: Boolean = false,
    startOnConsoles: Boolean = false,
    consoleDefaultEmulators: Map<String, String> = emptyMap(),
    consoleDriveModes: Map<String, com.overclocked.launcher.clustertune.ClusterTune.DriveMode> = emptyMap(),
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit = { _, _ -> },
    onSwitch2DefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorCleared: () -> Unit = {},
    onConsoleDriveModeSelected: (GameSystem, com.overclocked.launcher.clustertune.ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry> = emptyMap(),
    onPickConsoleArtwork: (GameSystem) -> Unit = {},
    onScrapeConsoleArtwork: (GameSystem) -> Unit = {},
    onRemoveConsoleArtwork: (GameSystem) -> Unit = {},
    onReportCompat: (GameEntry) -> Unit = {},
) {
    if (com.overclocked.launcher.ui.theme.isGlassTheme()) PlatformsRedesign(
        romFolders = romFolders,
        parentRomFolder = parentRomFolder,
        parentMatchedSystems = parentMatchedSystems,
        parentMatchedFolders = parentMatchedFolders,
        games = games,
        playtime = playtime,
        consoleArtwork = consoleArtwork,
        gameArtwork = gameArtwork,
        onAddFolder = onAddFolder,
        onReplaceFolder = onReplaceFolder,
        onRemoveFolder = onRemoveFolder,
        onOpenDroidDeck = onOpenDroidDeck,
        onOpenMachlator = onOpenMachlator,
        onBack = onBack,
        onScrapeConsole = onScrapeConsole,
        onPickConsoleArtwork = onPickConsoleArtwork,
        onScrapeConsoleArtwork = onScrapeConsoleArtwork,
        onRemoveConsoleArtwork = onRemoveConsoleArtwork,
        onRescan = onRescan,
        scanning = scanning,
        bottomClearance = bottomClearance,
        startOnConsoles = startOnConsoles,
        consoleDefaultEmulators = consoleDefaultEmulators,
        consoleDriveModes = consoleDriveModes,
        onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected,
        onSwitch2DefaultEmulatorSelected = onSwitch2DefaultEmulatorSelected,
        onSwitchBothDefaultEmulatorSelected = onSwitchBothDefaultEmulatorSelected,
        onSwitchBothDefaultEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
        onConsoleDriveModeSelected = onConsoleDriveModeSelected,
        installedApps = installedApps,
        onReportCompat = onReportCompat,
    )
    if (com.overclocked.launcher.ui.theme.isGlassTheme()) return
    val accent = LocalAccentColor.current
    var showAddPlatform by remember { mutableStateOf(false) }
    var rescannedSystems by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = true) { onBack() }

    val systems = GameSystem.shelfSystems
    fun isLinked(system: GameSystem): Boolean =
        system == GameSystem.PC || system == GameSystem.MAC ||
            romFolders[system.name].orEmpty().isNotEmpty() ||
            system.name in parentMatchedSystems ||
            games.any { it.system == system }
    val linkedSystems = systems.filter { isLinked(it) }
    val unlinkedSystems = systems.filterNot { isLinked(it) }
    val linkedCount = linkedSystems.count { it.isRomSystem }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                "‹ Back",
                style = OverclockedTypography.titleMedium,
                color = accent,
                modifier = Modifier.clickable(onClick = onBack)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Kicker("Platforms")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Platforms",
                    style = OverclockedTypography.titleLarge,
                    color = OverclockedColors.TextPrimary
                )
                PillButton(
                    text = if (showAddPlatform) "Hide platforms" else "+ Add platform",
                    onClick = { showAddPlatform = !showAddPlatform },
                    textColor = accent.readableOn(),
                    containerColor = accent
                )
            }
            Text(
                "Every linked platform, its folders, and its games. $linkedCount linked, rescan or re-scrape one platform without touching the rest.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showAddPlatform) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
                    border = com.overclocked.launcher.ui.theme.TileBorder,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Add a platform",
                            style = OverclockedTypography.titleMedium,
                            color = OverclockedColors.TextPrimary
                        )
                        Text(
                            "Pick a platform, then its folder. Folders can be anywhere, internal storage, SD card, or an external SSD.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        if (unlinkedSystems.isEmpty()) {
                            Text(
                                "Every platform Rift supports is already linked.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        } else {
                            unlinkedSystems.chunked(3).forEach { rowSystems ->
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSystems.forEach { system ->
                                        Row(
                                            Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xB324232B), RoundedCornerShape(12.dp))
                                                .clickable { onAddFolder(system) }
                                                .focusOutline()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(30.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(platformBadgeColor(system), RoundedCornerShape(8.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    platformBadgeText(system.label),
                                                    style = sans(10f, 800, Color.White),
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(Modifier.size(10.dp))
                                            Text(
                                                system.label,
                                                style = sans(12.5f, 700, OverclockedColors.TextPrimary),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    repeat(3 - rowSystems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (parentRomFolder != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
                    border = com.overclocked.launcher.ui.theme.TileBorder,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Parent ROM folder",
                            style = OverclockedTypography.titleMedium,
                            color = OverclockedColors.TextPrimary
                        )
                        Text(
                            "${RomScanner.folderDisplayName(parentRomFolder)} · ${parentMatchedSystems.size} system folder(s) matched",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Text(
                            "Folders matched from the parent are marked below. Unlink the parent folder from Settings → ROM folders.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    }
                }
            }
        }

        items(linkedSystems, key = { it.name }, contentType = { "system" }) { system ->
            val folders = romFolders[system.name].orEmpty()
            val systemGames = games.filter { it.system == system }
            val gameCount = systemGames.size
            val scrapedCount = systemGames.count { gameArtwork[it.id] != null }
            Card(
                colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
                border = com.overclocked.launcher.ui.theme.TileBorder,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                system.label,
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            Text(
                                if (system == GameSystem.PC) {
                                    "Opens DroidDeck. No ROM folder needed"
                                } else if (system == GameSystem.MAC) {
                                    "Opens Machlator only. The game does not start."
                                } else {
                                    "${folders.size} folder${if (folders.size == 1) "" else "s"} linked · $gameCount game${if (gameCount == 1) "" else "s"}"
                                },
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        val artContext = LocalContext.current
                        val consoleArt = rememberArtworkBitmap(artContext, consoleArtwork[system.name])
                        if (consoleArt != null) {
                            Image(
                                bitmap = consoleArt,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(platformBadgeColor(system), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    platformBadgeText(system.label),
                                    style = sans(12f, 800, Color.White),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (system == GameSystem.PC) {
                        Button(
                            onClick = onOpenDroidDeck,
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text("Open DroidDeck", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                        }
                    } else if (system == GameSystem.MAC) {
                        Button(
                            onClick = onOpenMachlator,
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text("Open Machlator", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                        }
                    } else {
                        PlatformSectionLabel("Folders")
                        if (folders.isEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformStatPill("No folder linked yet")
                                PillButton(
                                    text = "Add folder",
                                    onClick = { onAddFolder(system) },
                                    textColor = accent
                                )
                            }
                        } else {
                            folders.forEach { folderUri ->
                                val fromParent = parentMatchedFolders[system.name] == folderUri
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        RomScanner.folderDisplayName(folderUri),
                                        style = mono(10.5f, 600, OverclockedColors.TextPrimary),
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0xB324232B), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                    if (fromParent) {
                                        PlatformStatPill("From parent folder")
                                    }
                                    PillButton(
                                        text = "Change",
                                        onClick = { onReplaceFolder(system, folderUri) },
                                        textColor = accent
                                    )
                                    PillButton(
                                        text = "Remove",
                                        onClick = { onRemoveFolder(system, folderUri) },
                                        textColor = OverclockedColors.Bad
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PillButton(
                                    text = "Add folder",
                                    onClick = { onAddFolder(system) },
                                    textColor = accent
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        PlatformSectionLabel("Games")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformStatPill(
                                if (system.name in rescannedSystems && !scanning) "$gameCount found · up to date"
                                else "$gameCount found",
                                good = system.name in rescannedSystems && !scanning
                            )
                            PillButton(
                                text = if (scanning) "Rescanning…" else "Rescan",
                                onClick = {
                                    rescannedSystems = rescannedSystems + system.name
                                    onRescan()
                                },
                                textColor = accent,
                                enabled = !scanning
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        PlatformSectionLabel("Artwork")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformStatPill(
                                "$scrapedCount of $gameCount scraped",
                                good = gameCount > 0 && scrapedCount == gameCount
                            )
                            PillButton(
                                text = "Scrape missing",
                                onClick = { onScrapeConsole(system) },
                                textColor = accent,
                                enabled = gameCount > 0 && scrapedCount < gameCount
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(bottomClearance + 24.dp))
        }
    }
}
