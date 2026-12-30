package com.overclocked.launcher.ui.screens.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.AppLanguages
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.LauncherDataFolder
import com.overclocked.launcher.data.MetadataAggregator
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.ScreenScraperCreds
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.components.StableTextField
import com.overclocked.launcher.controlcenter.CcConfig
import com.overclocked.launcher.ui.screens.CcPanelActions
import com.overclocked.launcher.ui.screens.CcPerms
import com.overclocked.launcher.ui.screens.RiftCc
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SetupWideStep(
    heroLabel: String,
    heroCount: String,
    hint: String,
    index: String,
    segments: List<SetupRingSeg>,
    progress: Float?,
    reduced: Boolean,
    compact: Boolean,
    art: @Composable () -> Unit,
    side: @Composable () -> Unit,
) {
    if (compact) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).verticalScroll(rememberScrollState())) {
            SetupHeroPanel(heroLabel, heroCount, hint, index, segments, progress, true, reduced, false, Modifier.fillMaxWidth().height(360.dp)) { art() }
            Spacer(Modifier.height(16.dp))
            side()
        }
    } else {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 80.dp).clipToBounds(),
            horizontalArrangement = Arrangement.spacedBy(64.dp),
        ) {
            SetupHeroPanel(heroLabel, heroCount, hint, index, segments, progress, true, reduced, false, Modifier.width(900.dp).fillMaxHeight()) { art() }
            Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) { side() }
        }
    }
}

@Composable
internal fun SetupControlCenterPage(
    cfg: CcConfig,
    perms: CcPerms,
    actions: CcPanelActions,
    reduced: Boolean,
    compact: Boolean,
) {
    val on = cfg.controllerShortcut || cfg.edgeHandle
    val vals = listOf(on, perms.accessibility, perms.overlay, perms.writeSettings)
    val count = vals.count { it }
    SetupWideStep(
        "Control center", "$count / 4 on or allowed",
        "The ring shows your control center and the access it needs.", "02",
        vals.map { SetupRingSeg(it) }, null, reduced, compact,
        art = { ControlCenterArt(on) },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text("CONTROL CENTER", style = setupMono(15f, LocalAccentColor.current))
            Spacer(Modifier.height(8.dp))
            StatusChip(if (on) "On" else "Off", if (on) "granted" else "skipped")
            Spacer(Modifier.height(12.dp))
            Text("Control center", style = setupTitle(48f, 600, SetupText))
            Spacer(Modifier.height(12.dp))
            Text("Rift's control center slides in over any game for performance, fan, brightness and quick tiles. Allow what it needs here, or switch it off.", style = setupSans(17f, 500, SetupSecondary, 1.4f))
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(LocalAccentColor.current.copy(alpha = 0.12f), SetupCard))).border(1.dp, SetupLine, RoundedCornerShape(16.dp)).padding(14.dp, 18.dp)
            ) {
                Text("BETA", style = setupMono(12f, LocalAccentColor.current))
                Text(RiftCc.BETA_NOTICE, style = setupSans(14f, 500, SetupSecondary, 1.4f))
            }
            Spacer(Modifier.height(8.dp))
            CcToggleRow("Control center", "Edge handle and the Select + R3 shortcut over other apps.", on) { actions.master(it) }
            CcPermRow("Accessibility service", "Opens the panel with Select + R3 in games and takes screenshots.", perms.accessibility) { actions.openAccessibility() }
            CcPermRow("Display over other apps", "Draws the edge handle and the panel over games.", perms.overlay) { actions.openOverlay() }
            CcPermRow("Modify system settings", "Lets the fan, performance and refresh rate tiles change device settings.", perms.writeSettings) { actions.openWriteSettings() }
            if (perms.restrictedHint) {
                CcActionRow("Setting greyed out?", "Android 13 and up can block Accessibility for sideloaded apps. Open App info for Rift, tap the menu in the top corner, choose Allow restricted settings, then come back and allow it.", "App info") { actions.openAppInfo() }
            }
            if (perms.isAyn) {
                val aynOn = perms.aynFloatingIcon != false
                CcToggleRow("AYN side bar", "AYN's stock Floating Icon strip on the screen edge. Turn it off so it doesn't overlap Rift's edge handle.", aynOn) { actions.aynFloatingIcon(it) }
            }
        }
    }
}

@Composable
private fun CcToggleRow(title: String, desc: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(16.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(16.dp)).padding(8.dp, 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = setupTitle(20f, 600, SetupText))
            Text(desc, style = setupSans(14f, 500, SetupSecondary, 1.35f))
        }
        Row(Modifier.clip(RoundedCornerShape(99.dp)).background(SetupBg).border(1.dp, SetupLine, RoundedCornerShape(99.dp)).padding(4.dp)) {
            SegBtn("Off", !on) { onChange(false) }
            SegBtn("On", on) { onChange(true) }
        }
    }
}

@Composable
private fun SegBtn(label: String, on: Boolean, click: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        Modifier.height(48.dp).widthIn(min = 68.dp).clip(RoundedCornerShape(99.dp)).background(if (on) accent else Color.Transparent).clickable(onClick = click).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = setupSans(16f, 700, if (on) accent.readableOn() else SetupSecondary)) }
}

@Composable
private fun CcPermRow(title: String, desc: String, allowed: Boolean, onAllow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(16.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(16.dp)).padding(8.dp, 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = setupTitle(20f, 600, SetupText))
            Text(desc, style = setupSans(14f, 500, SetupSecondary, 1.35f))
        }
        if (allowed) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SetupGlyph(SetupIcon.Check, SetupSuccess, size = 20.dp)
                Text("Allowed", style = setupSans(17f, 700, SetupSuccess))
            }
        } else SetupPill("Allow", onAllow, primary = true)
    }
}

@Composable
private fun CcActionRow(title: String, desc: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp).padding(8.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = setupTitle(20f, 600, SetupText))
            Text(desc, style = setupSans(13.5f, 500, SetupSecondary, 1.35f))
        }
        SetupPill(action, onClick)
    }
}

@Composable
internal fun SetupLanguagePage(languageCode: String, onLanguageSelected: (String) -> Unit, reduced: Boolean, compact: Boolean) {
    val selected = AppLanguages.ALL.firstOrNull { it.first == languageCode }?.second ?: "English"
    SetupWideStep("Language", "${AppLanguages.ALL.size} language available", "English is selected. More languages are coming.", "03", listOf(SetupRingSeg(true)), 1f, reduced, compact, art = { LanguageArt(selected) }) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("LANGUAGE", style = setupMono(15f, LocalAccentColor.current))
                StatusChip("Selected", "granted")
            }
            Spacer(Modifier.height(18.dp))
            Text("Pick a language", style = setupTitle(64f, 600, SetupText))
            Spacer(Modifier.height(18.dp))
            Text("The language the launcher shows its menus in.", style = setupSans(22f, 500, SetupSecondary, 1.45f))
            Spacer(Modifier.height(28.dp))
            AppLanguages.ALL.forEach { (code, label) ->
                val on = languageCode == code
                val accent = LocalAccentColor.current
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), SetupCard))).border(2.dp, if (on) accent else SetupLine, RoundedCornerShape(24.dp)).clickable { onLanguageSelected(code) }.padding(26.dp, 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    Box(Modifier.size(70.dp).clip(RoundedCornerShape(18.dp)).background(accent), contentAlignment = Alignment.Center) {
                        Text(label.take(2), style = setupTitle(30f, 700, accent.readableOn()))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label, style = setupTitle(30f, 600, SetupText))
                        Text("Available now", style = setupSans(17f, 500, SetupSecondary))
                    }
                    if (on) Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(SetupSuccess), contentAlignment = Alignment.Center) {
                        SetupGlyph(SetupIcon.Check, Color(0xFF121116), size = 22.dp, stroke = 3f)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Text("English is the only language shipped so far. More are coming, and your choice is saved for when they land.", style = setupSans(19f, 500, SetupSecondary, 1.45f))
        }
    }
}

@Composable
private fun SetupProfileInput(value: String, onValueChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = setupSans(24f, 500, SetupText),
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SetupCard)
            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(16.dp))
            .padding(horizontal = 22.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text("Your name", style = setupSans(24f, 500, SetupMuted))
                inner()
            }
        },
    )
}

@Composable
internal fun SetupProfilePage(userName: String, onProfileNameChanged: (String) -> Unit, reduced: Boolean, compact: Boolean) {
    val has = userName.trim().isNotEmpty()
    SetupWideStep("Your profile", if (has) "Greeting personalized" else "Simple greeting", if (has) "The ring fills when your profile has a name." else "Leave the name blank to show Hello.", "04", listOf(SetupRingSeg(has)), if (has) 1f else 0f, reduced, compact, art = { ProfileArt(userName) }) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("PROFILE NAME", style = setupMono(15f, LocalAccentColor.current))
                StatusChip(if (has) "Name set" else "Optional", if (has) "granted" else "skipped")
            }
            Spacer(Modifier.height(18.dp))
            Text("Profile name", style = setupTitle(64f, 600, SetupText))
            Spacer(Modifier.height(18.dp))
            Text(
                "The home screen greets you with it: Hello, ${userName.trim().ifBlank { "your name" }} when set, plain Hello when blank.",
                style = setupSans(22f, 500, SetupSecondary, 1.45f),
            )
            Spacer(Modifier.height(28.dp))
            Text("Your name", style = setupSans(17f, 700, SetupSecondary))
            Spacer(Modifier.height(10.dp))
            SetupProfileInput(userName, onProfileNameChanged)
            Spacer(Modifier.height(12.dp))
            SetupPill("Clear", { onProfileNameChanged("") }, ghost = true)
            Spacer(Modifier.height(28.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(24.dp)).padding(24.dp, 28.dp)) {
                Text("HOME SCREEN PREVIEW", style = setupMono(13f, SetupMuted))
                Spacer(Modifier.height(18.dp))
                Text(if (has) "Hello, ${userName.trim()}" else "Hello", style = setupTitle(42f, 600, SetupText))
            }
        }
    }
}

@Composable
internal fun SetupRomPage(
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    onPickParentFolder: () -> Unit,
    reduced: Boolean,
    compact: Boolean,
) {
    val systems = remember(parentMatchedSystems) {
        parentMatchedSystems.mapNotNull { runCatching { GameSystem.valueOf(it) }.getOrNull() }
            .sortedBy { GameSystem.romSystems.indexOf(it).let { i -> if (i < 0) 99 else i } }
    }
    var scanning by remember(parentRomFolder) { mutableStateOf(parentRomFolder != null && systems.isEmpty()) }
    LaunchedEffect(parentRomFolder, systems) {
        if (parentRomFolder != null && systems.isEmpty()) {
            scanning = true
            delay(900)
            scanning = false
        } else scanning = false
    }
    val folderName = parentRomFolder?.let { RomScanner.folderDisplayName(it).substringAfterLast('/').ifBlank { RomScanner.folderDisplayName(it) } }
    val segs = if (systems.size > 10) emptyList() else systems.map { SetupRingSeg(true) }
    val progress = if (systems.size > 10) 1f else if (systems.isEmpty()) 0f else null
    SetupWideStep(
        "Game library",
        when {
            parentRomFolder == null -> "No folder linked yet"
            scanning -> "Looking for console folders"
            else -> "${systems.size} console folders detected"
        },
        if (systems.isNotEmpty()) "Each part of the ring is a detected console folder." else "Link one folder and Rift finds your console folders.",
        "05",
        if (systems.isEmpty()) listOf(SetupRingSeg(false)) else segs.ifEmpty { listOf(SetupRingSeg(true)) },
        progress,
        reduced, compact,
        art = { RomFolderArt(folderName, systems, scanning) },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("YOUR GAMES", style = setupMono(15f, LocalAccentColor.current))
                StatusChip(if (parentRomFolder != null) "Folder linked" else "Not linked", if (parentRomFolder != null) "granted" else "")
            }
            Spacer(Modifier.height(18.dp))
            Text("ROM folder", style = setupTitle(64f, 600, SetupText))
            Spacer(Modifier.height(18.dp))
            Text("Pick one folder. Your console subfolders inside it are detected and linked automatically (the standard ES-DE layout: ps2, psp, switch, gc, wii, and the rest), and their games show up in the Games tab.", style = setupSans(22f, 500, SetupSecondary, 1.45f))
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(24.dp)).padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(LocalAccentColor.current.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    SetupGlyph(SetupIcon.Folder, LocalAccentColor.current, size = 32.dp)
                }
                Column {
                    Text("SELECTED FOLDER", style = setupMono(13f, SetupMuted))
                    Text(folderName ?: "No folder linked yet.", style = setupTitle(28f, 600, SetupText))
                }
            }
            Spacer(Modifier.height(24.dp))
            SetupPill(if (parentRomFolder != null) "Change folder" else "Pick a ROM folder", onPickParentFolder, primary = true)
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(SetupLine))
            Spacer(Modifier.height(18.dp))
            Text(
                when {
                    parentRomFolder == null -> "Console folders in the standard layout"
                    scanning -> "Looking for console folders"
                    systems.isEmpty() -> "No console folders detected."
                    else -> "${systems.size} console folders detected."
                },
                style = setupSans(17f, 500, SetupMuted),
            )
            Spacer(Modifier.height(16.dp))
            systems.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { sys ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(16.dp)).padding(18.dp, 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SetupGlyph(SetupIcon.Check, LocalAccentColor.current, size = 28.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(sys.label, style = setupSans(16f, 600, SetupSecondary), maxLines = 1)
                        }
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

private val DataSubfolders = listOf("Emulators", "Drivers", "Live Wallpapers", "SteamGridDB", "ScreenScraperDB")

internal fun readableFolderPath(uriString: String?): String? {
    if (uriString.isNullOrBlank()) return null
    val decoded = android.net.Uri.decode(uriString)
    val tail = decoded.substringAfterLast('/').substringAfterLast(':').trim()
    return tail.ifBlank { decoded }.removePrefix("content://")
}

@Composable
internal fun SetupDataPage(dataFolderUri: String?, onPickDataFolder: () -> Unit, reduced: Boolean, compact: Boolean) {
    val linked = dataFolderUri != null
    val name = readableFolderPath(dataFolderUri)
    SetupWideStep("Launcher data", if (linked) "Subfolders ready" else "Default storage", if (linked) "Rift sets up these subfolders and more." else "You can leave this unset and pick a folder later.", "06", DataSubfolders.map { SetupRingSeg(linked) }, null, reduced, compact, art = { DataFolderArt(linked, name) }) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("DOWNLOADS", style = setupMono(15f, LocalAccentColor.current))
                StatusChip(if (linked) "Folder linked" else "Default", if (linked) "granted" else "skipped")
            }
            Spacer(Modifier.height(18.dp))
            Text("Launcher data folder", style = setupTitle(64f, 600, SetupText))
            Spacer(Modifier.height(18.dp))
            Text("Where Rift keeps everything it downloads. Create or pick a folder named Rift Launcher (internal storage or an SD card) and Rift sets up its subfolders inside it: Emulators, Drivers, Live Wallpapers, SteamGridDB, ScreenScraperDB and more. Leave it unset to keep downloads in Rift's private storage; you can pick a folder later in Settings.", style = setupSans(22f, 500, SetupSecondary, 1.45f))
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(24.dp)).padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(LocalAccentColor.current.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    SetupGlyph(if (linked) SetupIcon.Folder else SetupIcon.Lock, LocalAccentColor.current, size = 32.dp)
                }
                Column {
                    Text("DOWNLOAD LOCATION", style = setupMono(13f, SetupMuted))
                    Text(name ?: "Internal storage (built-in)", style = setupTitle(28f, 600, SetupText))
                }
            }
            Spacer(Modifier.height(24.dp))
            SetupPill(if (linked) "Change folder" else "Pick a folder", onPickDataFolder, primary = true)
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DataSubfolders.forEach { label ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(16.dp)).padding(16.dp, 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SetupGlyph(SetupIcon.Folder, if (linked) LocalAccentColor.current else SetupMuted, size = 28.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(label, style = setupSans(13f, 600, SetupSecondary), maxLines = 1, softWrap = false)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text("If you change it later, art you already scraped stays where it is. Nothing is lost, and new art goes to the new folder.", style = setupSans(17f, 500, SetupMuted, 1.5f))
        }
    }
}

@Composable
internal fun SetupScrapersPage(
    steamGridDbKey: String,
    onSteamGridDbKeyChanged: (String) -> Unit,
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit,
    metadataCreds: MetadataCredentials,
    onMetadataCredsChanged: (MetadataCredentials) -> Unit,
    scrapingArtwork: Boolean,
    scrapeProgress: String?,
    onScrapeAll: () -> Unit,
    reduced: Boolean,
    compact: Boolean,
) {
    val hasShared = remember { ScreenScraperCreds.sharedCreds() != null }
    var source by remember { mutableStateOf(0) }
    var creds by remember { mutableStateOf(metadataCreds) }
    var edited by remember { mutableStateOf(false) }
    LaunchedEffect(metadataCreds) { if (!edited) creds = metadataCreds }
    fun update(next: MetadataCredentials) { edited = true; creds = next; onMetadataCredsChanged(next) }
    val available = listOf(
        steamGridDbKey.isNotBlank(),
        creds.hasScreenScraper,
        creds.hasTheGamesDb,
        creds.hasMobyGames,
        creds.hasIgdb,
        creds.hasEmuMovies,
    )
    val names = listOf("SteamGridDB", "ScreenScraper", "TheGamesDB", "MobyGames", "IGDB", "EmuMovies")
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val count = available.count { it }
    SetupWideStep(
        names[source],
        if (scrapingArtwork) (scrapeProgress ?: "Scraping") else "$count / 6 sources available",
        if (scrapingArtwork) "Adding artwork to your library." else "The ring shows which sources are available.",
        "07",
        available.map { SetupRingSeg(it) },
        if (scrapingArtwork) 0.45f else null,
        reduced, compact,
        art = { ScraperArt(names[source], scrapingArtwork) },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text("ARTWORK AND METADATA", style = setupMono(15f, LocalAccentColor.current))
            Spacer(Modifier.height(12.dp))
            Text("Scrapers", style = setupTitle(52f, 600, SetupText))
            Spacer(Modifier.height(12.dp))
            Text("Where game art, descriptions and videos come from. Every key here is optional and free to get, and anything you skip can be added later in Settings. Keys are stored on this device only and are never logged or shared.", style = setupSans(18f, 500, SetupSecondary, 1.45f))
            Spacer(Modifier.height(18.dp))
            names.chunked(3).forEachIndexed { rowIndex, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { col, name ->
                        val i = rowIndex * 3 + col
                        val sel = source == i
                        Row(
                            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) LocalAccentColor.current.copy(alpha = 0.18f) else SetupCard).border(1.dp, if (sel) LocalAccentColor.current else SetupLine, RoundedCornerShape(14.dp)).clickable { source = i; testResult = null }.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (available[i]) SetupSuccess else Color(0xFF55515E)))
                            Spacer(Modifier.width(9.dp))
                            Text(name, style = setupSans(16f, 700, if (sel) SetupText else SetupSecondary), maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(names[source], style = setupTitle(30f, 600, SetupText))
                StatusChip(if (available[source]) if (source == 1 && hasShared && !creds.hasUserScreenScraper) "Shared access" else "Added" else "Optional", if (available[source]) "granted" else "skipped")
            }
            Spacer(Modifier.height(10.dp))
            Text(scraperDesc(source, hasShared), style = setupSans(if (source == 1) 16f else 19f, 500, SetupSecondary, 1.43f))
            Spacer(Modifier.height(16.dp))
            when (source) {
                0 -> {
                    SetupField(steamGridDbKey, { onSteamGridDbKeyChanged(it); testResult = null }, "API key")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SetupPill(if (testing) "Testing" else "Test key", {
                            if (steamGridDbKey.isBlank() || testing) return@SetupPill
                            testing = true; testResult = null
                            onTestApiKey(steamGridDbKey) { result ->
                                testing = false
                                testResult = when (result) {
                                    SteamGridDb.KeyCheck.VALID -> "Key is valid"
                                    SteamGridDb.KeyCheck.INVALID -> "Key was rejected. Check the key"
                                    SteamGridDb.KeyCheck.NETWORK_ERROR -> "Couldn't reach SteamGridDB. Check the connection and try again"
                                }
                            }
                        })
                    }
                }
                1 -> {
                    SetupField(creds.screenScraperDevId, { update(creds.copy(screenScraperDevId = it)); testResult = null }, if (hasShared) "Your developer ID (optional)" else "Developer ID")
                    Spacer(Modifier.height(8.dp))
                    SetupField(creds.screenScraperDevPassword, { update(creds.copy(screenScraperDevPassword = it)); testResult = null }, if (hasShared) "Your developer password (optional)" else "Developer password", password = true)
                    Spacer(Modifier.height(8.dp))
                    SetupField(creds.screenScraperUser, { update(creds.copy(screenScraperUser = it)); testResult = null }, "Your ScreenScraper username (optional)")
                    Spacer(Modifier.height(8.dp))
                    SetupField(creds.screenScraperPassword, { update(creds.copy(screenScraperPassword = it)); testResult = null }, "Your ScreenScraper password (optional)", password = true)
                    Spacer(Modifier.height(12.dp))
                    SetupPill(if (testing) "Testing" else "Test ScreenScraper", {
                        if (testing) return@SetupPill
                        testing = true; testResult = null
                        scope.launch {
                            testResult = when (MetadataAggregator.ScreenScraper.test(creds)) {
                                MetadataAggregator.ScreenScraper.Check.VALID -> "ScreenScraper login works"
                                MetadataAggregator.ScreenScraper.Check.INVALID -> "Login rejected. Check your developer ID/password or ScreenScraper login"
                                MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT -> "ScreenScraper is busy or rate-limited right now. Try again shortly (or add a ScreenScraper login)"
                                MetadataAggregator.ScreenScraper.Check.NETWORK_ERROR -> "Could not reach ScreenScraper"
                            }
                            testing = false
                        }
                    })
                }
                2 -> keyField(creds.theGamesDbKey, { update(creds.copy(theGamesDbKey = it)); testResult = null }, "TheGamesDB API key", testing, "Test TheGamesDB") {
                    testing = true
                    scope.launch {
                        testResult = if (MetadataAggregator.TheGamesDb.test(creds.theGamesDbKey.trim())) "TheGamesDB key works" else "Key rejected or unreachable. Check the key"
                        testing = false
                    }
                }
                3 -> keyField(creds.mobyGamesKey, { update(creds.copy(mobyGamesKey = it)); testResult = null }, "MobyGames API key", testing, "Test MobyGames") {
                    testing = true
                    scope.launch {
                        testResult = if (MetadataAggregator.MobyGames.test(creds.mobyGamesKey.trim())) "MobyGames key works" else "Key rejected or unreachable. Check the key"
                        testing = false
                    }
                }
                4 -> {
                    SetupField(creds.igdbClientId, { update(creds.copy(igdbClientId = it)); testResult = null }, "Twitch client ID")
                    Spacer(Modifier.height(8.dp))
                    SetupField(creds.igdbClientSecret, { update(creds.copy(igdbClientSecret = it)); testResult = null }, "Twitch client secret", password = true)
                    Spacer(Modifier.height(12.dp))
                    SetupPill(if (testing) "Testing" else "Test IGDB", {
                        if (testing) return@SetupPill
                        testing = true
                        scope.launch {
                            testResult = if (MetadataAggregator.Igdb.test(creds)) "IGDB login works" else "Login rejected or unreachable. Check the client ID and secret"
                            testing = false
                        }
                    })
                }
                else -> {
                    SetupField(creds.emuMoviesUser, { update(creds.copy(emuMoviesUser = it)) }, "EmuMovies username (optional)")
                    Spacer(Modifier.height(8.dp))
                    SetupField(creds.emuMoviesKey, { update(creds.copy(emuMoviesKey = it)) }, "EmuMovies API key")
                }
            }
            testResult?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = setupSans(16f, 600, if (it.contains("works") || it.contains("valid")) SetupSuccess else SetupMuted))
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(SetupLine))
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                SetupPill(if (scrapingArtwork) (scrapeProgress ?: "Scraping") else "Scrape artwork now", onScrapeAll, primary = true, enabled = steamGridDbKey.isNotBlank() && !scrapingArtwork)
                Text("Scrape artwork now is optional. It fills in your library's art right here, so the home screen already has pictures the first time you see it.", style = setupSans(15f, 500, SetupMuted, 1.45f), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun keyField(value: String, onChange: (String) -> Unit, label: String, testing: Boolean, testLabel: String, onTest: () -> Unit) {
    SetupField(value, onChange, label)
    Spacer(Modifier.height(12.dp))
    SetupPill(if (testing) "Testing" else testLabel, onTest, enabled = value.isNotBlank() && !testing)
}

private fun scraperDesc(source: Int, shared: Boolean): String = when (source) {
    0 -> "Game artwork (grids, heroes, logos). A free key at steamgriddb.com (Profile, API). Without one, games show no art."
    1 -> if (shared) "The main metadata source: descriptions, art, video, manuals and box spines. Rift already includes shared access, so there's nothing to enter. Add your own developer credentials only to use your own account instead. Clearing them goes back to the shared access. The user login is optional and lifts the daily quota."
    else "This build has no shared access. Enter your developer ID and password from screenscraper.fr (Developer area). The user login is optional and lifts the daily quota."
    2 -> "Descriptions, art and screenshots. Free API key from thegamesdb.net (Account, API)."
    3 -> "Descriptions, screenshots and covers. Free API key from mobygames.com (API section)."
    4 -> "Descriptions, screenshots, trailers and ratings. Free Twitch developer app at dev.twitch.tv. Paste its client ID and secret. The token is fetched on-device and never stored."
    else -> "Gameplay videos and manuals. Member API key from your EmuMovies account page. Full video access is a paid subscription."
}
