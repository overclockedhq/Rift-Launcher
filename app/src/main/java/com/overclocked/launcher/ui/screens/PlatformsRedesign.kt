package com.overclocked.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.ui.components.ConsoleArtColumn
import com.overclocked.launcher.ui.components.ConsoleUnderlineChoice
import com.overclocked.launcher.ui.components.ControllerHint
import com.overclocked.launcher.ui.components.ModalHints
import com.overclocked.launcher.ui.components.RedesignHairline
import com.overclocked.launcher.ui.components.RedesignUnderlineTabs
import com.overclocked.launcher.ui.components.ShelfManageData
import com.overclocked.launcher.ui.components.ShelfManageRow
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.redesignBody
import com.overclocked.launcher.ui.components.redesignMono
import com.overclocked.launcher.ui.components.redesignTitle
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search

@Composable
internal fun PlatformsRedesign(
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    parentMatchedFolders: Map<String, String> = emptyMap(),
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    consoleArtwork: Map<String, String>,
    gameArtwork: Map<String, String>,
    onAddFolder: (GameSystem) -> Unit,
    onReplaceFolder: (GameSystem, String) -> Unit,
    onRemoveFolder: (GameSystem, String) -> Unit,
    onOpenDroidDeck: () -> Unit,
    onOpenMachlator: () -> Unit = {},
    onBack: () -> Unit,
    onScrapeConsole: (GameSystem) -> Unit,
    onPickConsoleArtwork: (GameSystem) -> Unit = {},
    onScrapeConsoleArtwork: (GameSystem) -> Unit = {},
    onRemoveConsoleArtwork: (GameSystem) -> Unit = {},
    onRescan: () -> Unit,
    scanning: Boolean,
    bottomClearance: Dp,
    startOnConsoles: Boolean,
    consoleDefaultEmulators: Map<String, String> = emptyMap(),
    consoleDriveModes: Map<String, com.overclocked.launcher.clustertune.ClusterTune.DriveMode> = emptyMap(),
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit = { _, _ -> },
    onSwitch2DefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorCleared: () -> Unit = {},
    onConsoleDriveModeSelected: (GameSystem, com.overclocked.launcher.clustertune.ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    onReportCompat: (GameEntry) -> Unit = {},
) {
    val accent = LocalAccentColor.current
    val systems = GameSystem.shelfSystems
    fun linked(system: GameSystem) = system == GameSystem.PC || system == GameSystem.MAC ||
        romFolders[system.name].orEmpty().isNotEmpty() ||
        system.name in parentMatchedSystems ||
        games.any { it.system == system }
    var tab by remember { mutableIntStateOf(if (startOnConsoles) 1 else 0) }
    var detail by remember { mutableStateOf<GameSystem?>(null) }
    var adding by remember { mutableStateOf(false) }
    val shown = systems.filter { linked(it) }
    val first = remember { FocusRequester() }
    LaunchedEffect(tab, detail) {
        kotlinx.coroutines.delay(60)
        runCatching { first.requestFocus() }
    }

    BackHandler {
        when {
            detail != null -> detail = null
            adding -> adding = false
            else -> onBack()
        }
    }

    val platformScale = com.overclocked.launcher.ui.components.rememberFit()
    androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides platformScale) {
        val open = detail
        if (open != null) {
            PlatformDetail(
                system = open,
                folders = romFolders[open.name].orEmpty(),
                parentFolder = parentMatchedFolders[open.name],
                fromParent = open.name in parentMatchedSystems,
                games = games.filter { it.system == open },
                playtime = playtime,
                artworkPath = consoleArtwork[open.name],
                scraped = games.count { it.system == open && gameArtwork[it.id] != null },
                emulator = consoleDefaultEmulators[open.name]?.takeIf { it.isNotBlank() } ?: open.defaultEmulator,
                switch2Emulator = consoleDefaultEmulators[com.overclocked.launcher.data.Switch2Support.DEFAULT_KEY].orEmpty(),
                installedApps = installedApps,
                driveMode = consoleDriveModes[open.name],
                scanning = scanning,
                first = first,
                onEmulator = { onConsoleDefaultEmulatorSelected(open, it) },
                onSwitch2Emulator = onSwitch2DefaultEmulatorSelected,
                onSwitchBothEmulator = onSwitchBothDefaultEmulatorSelected,
                onClearSwitchBoth = onSwitchBothDefaultEmulatorCleared,
                consoleDefaults = consoleDefaultEmulators,
                onDrive = { onConsoleDriveModeSelected(open, it) },
                onAddFolder = { onAddFolder(open) },
                onReplaceFolder = { onReplaceFolder(open, it) },
                onRemoveFolder = { onRemoveFolder(open, it) },
                onPickArtwork = { onPickConsoleArtwork(open) },
                onScrapeArtwork = { onScrapeConsoleArtwork(open) },
                onRemoveArtwork = { onRemoveConsoleArtwork(open) },
                onRescan = onRescan,
                onScrapeMissing = { onScrapeConsole(open) },
                onOpenDroidDeck = onOpenDroidDeck,
                onOpenMachlator = onOpenMachlator,
                onBack = { detail = null },
                bottomClearance = bottomClearance,
                onReportCompat = onReportCompat,
            )
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121116))
                    .padding(start = canvasPx(80f), end = canvasPx(80f), top = canvasPx(56f), bottom = canvasPx(16f)),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Back",
                            style = redesignTitle(16f, 600, Color(0xFFF2F0F5)),
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.08f), androidx.compose.foundation.shape.RoundedCornerShape(canvasPx(999f)))
                                .clickable(onClick = onBack)
                                .padding(horizontal = canvasPx(16f), vertical = canvasPx(8f)),
                        )
                        Text("Platforms", style = redesignTitle(72f, 700))
                        Text(
                            if (tab == 0) "Every linked platform, its folders, and its games. ${shown.count { it.isRomSystem }} linked."
                            else "Default emulator, drive mode, and artwork for each console's games.",
                            style = redesignBody(15f, 500, Color(0xFF9A98A6)),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "+ Add platform",
                        style = redesignTitle(16f, 700, Color.White),
                        modifier = Modifier
                            .background(accent, androidx.compose.foundation.shape.RoundedCornerShape(canvasPx(6f)))
                            .clickable { adding = true }
                            .padding(horizontal = canvasPx(14f), vertical = canvasPx(8f)),
                    )
                }
                Spacer(Modifier.height(canvasPx(10f)))
                if (parentRomFolder != null) {
                    Text("Parent folder matched. Unlink a platform to stop using that folder.", style = redesignBody(16f, 500, Color(0xFFC9C6D2)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(canvasPx(6f)))
                }
                if (adding) {
                    val unlinked = systems.filterNot { linked(it) }
                    if (unlinked.isEmpty()) Text("Every platform Rift supports is already linked.", style = redesignBody(15f, 500, Color(0xFF9A98A6)))
                    unlinked.forEach { system ->
                        Text(system.label, style = redesignTitle(16f, 600), modifier = Modifier.clickable { onAddFolder(system); adding = false }.padding(vertical = canvasPx(6f)))
                    }
                }
                if (shown.isEmpty()) {
                    Text("No platforms linked yet.", style = redesignBody(16f, 500, Color(0xFF9A98A6)))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(56f)),
                        verticalArrangement = Arrangement.spacedBy(canvasPx(2f)),
                        modifier = Modifier.weight(1f).padding(top = canvasPx(16f)),
                    ) {
                        itemsIndexed(shown, key = { _, system -> system.name }) { index, system ->
                            val count = games.count { it.system == system }
                            val scraped = games.count { it.system == system && gameArtwork[it.id] != null }
                            val folders = romFolders[system.name].orEmpty()
                            val folderLabel = folders.firstOrNull()?.let { RomScanner.folderDisplayName(it) }
                                ?: if (system.name in parentMatchedSystems) "From parent folder" else "No folder"
                            val emulator = consoleDefaultEmulators[system.name] ?: system.defaultEmulator
                            val context = LocalContext.current
                            val art = rememberArtworkBitmap(context, consoleArtwork[system.name], 128)
                            Column {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(canvasPx(80f))
                                        .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                        .clickable { detail = system },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.width(canvasPx(56f)).height(canvasPx(56f)).clip(androidx.compose.foundation.shape.RoundedCornerShape(canvasPx(8f))).background(Color(0xFF1C1B21))) {
                                        if (art != null) Image(art, system.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    }
                                    Spacer(Modifier.width(canvasPx(10f)))
                                    Column(Modifier.weight(1f)) {
                                        Text(system.label, style = redesignTitle(28f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("$count games · $folderLabel", style = redesignBody(13f, 500, Color(0xFF9A98A6)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(emulator, style = redesignTitle(14f, 600, accent), maxLines = 1)
                                        Text("$scraped of $count scraped", style = redesignMono(11f, 500, Color(0xFF9A98A6)), maxLines = 1)
                                    }
                                }
                                RedesignHairline()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(canvasPx(8f)))
            }
        }
    }
}

@Composable
private fun PlatformDetail(
    system: GameSystem,
    folders: List<String>,
    parentFolder: String?,
    fromParent: Boolean,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    artworkPath: String?,
    scraped: Int,
    emulator: String,
    switch2Emulator: String = "",
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    driveMode: com.overclocked.launcher.clustertune.ClusterTune.DriveMode?,
    scanning: Boolean,
    first: FocusRequester,
    onEmulator: (String) -> Unit,
    onSwitch2Emulator: (String) -> Unit = {},
    onSwitchBothEmulator: (String) -> Unit = {},
    onClearSwitchBoth: () -> Unit = {},
    consoleDefaults: Map<String, String> = emptyMap(),
    onDrive: (com.overclocked.launcher.clustertune.ClusterTune.DriveMode?) -> Unit,
    onAddFolder: () -> Unit,
    onReplaceFolder: (String) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onPickArtwork: () -> Unit,
    onScrapeArtwork: () -> Unit,
    onRemoveArtwork: () -> Unit,
    onRescan: () -> Unit,
    onScrapeMissing: () -> Unit,
    onOpenDroidDeck: () -> Unit,
    onOpenMachlator: () -> Unit = {},
    onBack: () -> Unit,
    bottomClearance: Dp,
    onReportCompat: (GameEntry) -> Unit = {},
) {
    val accent = LocalAccentColor.current
    var reportPickerOpen by remember { mutableStateOf(false) }
    val count = games.size
    val lastMs = games.maxOfOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L } ?: 0L
    val lastPlayed = if (lastMs <= 0L) "Never played" else {
        val days = ((System.currentTimeMillis() - lastMs) / 86_400_000L).toInt()
        "Last played " + when {
            days <= 0 -> "today"
            days == 1 -> "yesterday"
            else -> "${days}d ago"
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF121116))) {
        val unit = maxWidth / 100f
        val panelWidth = maxWidth
        val uSp = with(LocalDensity.current) { unit.toSp().value }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.width(panelWidth * 0.28f).fillMaxHeight()) {
                    ConsoleArtColumn(
                        system = system,
                        emulatorLabel = emulator,
                        gamesCount = count,
                        lastPlayedText = lastPlayed,
                        artworkPath = artworkPath,
                        artworkFit = ArtworkFit.DEFAULT,
                        unit = unit,
                        uSp = uSp,
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = unit * 2.4f, end = unit * 2.2f, top = 56.dp, bottom = unit)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(system.label, style = redesignTitle(36f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "$count games · ${folders.size} ROM folder${if (folders.size == 1) "" else "s"} · via $emulator",
                        style = redesignBody(14f, 500, Color(0xFF9A98A6)),
                    )
                    Spacer(Modifier.height(canvasPx(12f)))
                    Text("DEFAULTS", style = redesignMono(12f, 700, Color(0xFF9A98A6)))
                    ConsoleUnderlineChoice(
                        label = if (system == GameSystem.SWITCH) "Drive mode" else "Performance profile",
                        options = listOf("Default") + com.overclocked.launcher.clustertune.ClusterTune.DriveMode.entries.map { it.label },
                        selected = driveMode?.label ?: "Default",
                        firstFocus = first,
                        onSelect = { label ->
                            onDrive(com.overclocked.launcher.clustertune.ClusterTune.DriveMode.entries.firstOrNull { it.label == label })
                        },
                    )
                    val openDownloads = com.overclocked.launcher.ui.components.LocalOpenDownloadsForConsole.current
                    if (system == GameSystem.SWITCH) {
                        com.overclocked.launcher.ui.components.SwitchConsoleEmulatorSettings(
                            installedApps = installedApps,
                            consoleDefaults = consoleDefaults,
                            onSwitchDefault = onEmulator,
                            onSwitch2Default = onSwitch2Emulator,
                            onBothDefault = onSwitchBothEmulator,
                            onClearBoth = onClearSwitchBoth,
                            onOpenDownloads = { openDownloads(system) },
                        )
                    } else {
                        val installedChoices = com.overclocked.launcher.ui.components.rememberInstalledEmulatorChoices(system, installedApps)
                        val resolvedEmulator = com.overclocked.launcher.data.DefaultEmulators.resolveSaved(
                            emulator, installedChoices, system.defaultEmulator,
                        ) ?: emulator
                        Text(
                            if (system == GameSystem.PC || system == GameSystem.MAC) "Default front-end" else "Default emulator",
                            style = redesignMono(12f, 700, Color(0xFF9A98A6)),
                        )
                        com.overclocked.launcher.ui.components.DefaultEmulatorChoiceList(
                            system = system,
                            choices = installedChoices,
                            selected = resolvedEmulator,
                            onSelect = onEmulator,
                            onOpenDownloads = { openDownloads(system) },
                        )
                    }
                    Spacer(Modifier.height(canvasPx(8f)))
                    Text("MANAGE", style = redesignMono(12f, 700, Color(0xFF9A98A6)))
                    val manage = buildList {
                        if (system == GameSystem.PC) {
                            add(ShelfManageData(CcIcons.Disk, "Open DroidDeck", null, false, onOpenDroidDeck))
                        } else if (system == GameSystem.MAC) {
                            add(ShelfManageData(CcIcons.Disk, "Open Machlator", null, false, onOpenMachlator))
                        } else {
                            add(ShelfManageData(CcIcons.Disk, "ROM folders", "${folders.size} linked", false, onAddFolder))
                            add(ShelfManageData(CcIcons.Plus, "Add folder", null, false, onAddFolder))
                        }
                        add(ShelfManageData(CcIcons.Pad, "Report how a game ran", null, false) { reportPickerOpen = true })
                        add(ShelfManageData(CcIcons.ImageIcon, "Change artwork", null, false, onPickArtwork))
                        add(ShelfManageData(Icons.Filled.Search, "Scrape missing art", null, false, onScrapeMissing))
                        add(ShelfManageData(CcIcons.GridIcon, "Browse artwork", null, false, onPickArtwork))
                        add(ShelfManageData(CcIcons.Sliders, "Artwork fit", null, false, onPickArtwork))
                        if (artworkPath != null) add(ShelfManageData(CcIcons.Trash, "Remove artwork", null, true, onRemoveArtwork))
                        add(ShelfManageData(CcIcons.Disk, if (scanning) "Rescanning" else "Rescan", "$count found", false, onRescan))
                    }
                    manage.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
                            ShelfManageRow(row[0], Modifier.weight(1f), canvasPx(10f))
                            if (row.size > 1) ShelfManageRow(row[1], Modifier.weight(1f), canvasPx(10f))
                            else Spacer(Modifier.weight(1f))
                        }
                    }
                    if (system.isRomSystem) {
                        Spacer(Modifier.height(canvasPx(8f)))
                        if (folders.isEmpty() && !fromParent) {
                            Text("No folder linked yet", style = redesignBody(14f, 500, Color(0xFF9A98A6)))
                        }
                        folders.forEach { uri ->
                            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(6f)), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(RomScanner.folderDisplayName(uri), style = redesignBody(14f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (fromParent || uri == parentFolder) {
                                        Text("From parent folder", style = redesignBody(12f, 500, Color(0xFF9A98A6)))
                                    }
                                }
                                Text("Change", style = redesignTitle(14f, 600, accent), modifier = Modifier.clickable { onReplaceFolder(uri) }.padding(horizontal = canvasPx(8f)))
                                Text("Remove", style = redesignTitle(14f, 600, accent), modifier = Modifier.clickable { onRemoveFolder(uri) })
                            }
                            RedesignHairline()
                        }
                        if (fromParent && folders.isEmpty() && parentFolder != null) {
                            Text(RomScanner.folderDisplayName(parentFolder), style = redesignBody(14f, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("From parent folder", style = redesignBody(12f, 500, Color(0xFF9A98A6)))
                        }
                        Text(
                            if (scanning) "Rescanning" else "$count found",
                            style = redesignBody(14f, 500, Color(0xFFC9C6D2)),
                        )
                        Text("$scraped of $count scraped", style = redesignBody(14f, 500, Color(0xFFC9C6D2)))
                        val missing = count == 0 || scraped >= count
                        Text(
                            "Scrape missing",
                            style = redesignTitle(15f, 700, if (missing) Color(0xFF6E6C78) else accent),
                            modifier = Modifier.clickable(enabled = !missing, onClick = onScrapeMissing),
                        )
                        Text("Scrape console image", style = redesignTitle(14f, 600, accent), modifier = Modifier.clickable(onClick = onScrapeArtwork).padding(top = canvasPx(4f)))
                    } else {
                        Text("Opens DroidDeck. No ROM folder needed.", style = redesignBody(14f, 500, Color(0xFFC9C6D2)))
                    }
                }
            }
            ModalHints(
                listOf(
                    ControllerHint("D-pad", "Move"),
                    ControllerHint("A", "Select"),
                    ControllerHint("B", "Back to platforms"),
                ),
                Modifier.padding(start = canvasPx(24f), top = canvasPx(4f), bottom = canvasPx(6f)),
            )
        }
        if (reportPickerOpen) {
            com.overclocked.launcher.ui.components.CompatReportPicker(
                title = "Report how a game ran",
                games = games,
                playtime = playtime,
                onPick = { game ->
                    reportPickerOpen = false
                    onReportCompat(game)
                },
                onDismiss = { reportPickerOpen = false },
            )
        }
    }
}
