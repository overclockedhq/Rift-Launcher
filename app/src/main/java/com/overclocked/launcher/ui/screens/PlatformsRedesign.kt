package com.overclocked.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.ui.components.RedesignHairline
import com.overclocked.launcher.ui.components.RedesignUnderlineTabs
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.redesignBody
import com.overclocked.launcher.ui.components.redesignMono
import com.overclocked.launcher.ui.components.redesignTitle
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable

@Composable
internal fun PlatformsRedesign(
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    games: List<GameEntry>,
    consoleArtwork: Map<String, String>,
    gameArtwork: Map<String, String>,
    onAddFolder: (GameSystem) -> Unit,
    onReplaceFolder: (GameSystem, String) -> Unit,
    onRemoveFolder: (GameSystem, String) -> Unit,
    onOpenDroidDeck: () -> Unit,
    onBack: () -> Unit,
    onScrapeConsole: (GameSystem) -> Unit,
    onRescan: () -> Unit,
    scanning: Boolean,
    bottomClearance: Dp,
    startOnConsoles: Boolean,
    consoleDefaultEmulators: Map<String, String> = emptyMap(),
    consoleDriveModes: Map<String, com.overclocked.launcher.clustertune.ClusterTune.DriveMode> = emptyMap(),
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit = { _, _ -> },
    onConsoleDriveModeSelected: (GameSystem, com.overclocked.launcher.clustertune.ClusterTune.DriveMode?) -> Unit = { _, _ -> },
) {
    val accent = LocalAccentColor.current
    val systems = GameSystem.romSystems + GameSystem.PC
    fun linked(system: GameSystem) = system == GameSystem.PC ||
        romFolders[system.name].orEmpty().isNotEmpty() ||
        system.name in parentMatchedSystems ||
        games.any { it.system == system }
    var tab by remember { mutableIntStateOf(if (startOnConsoles) 1 else 0) }
    var detail by remember { mutableStateOf<GameSystem?>(null) }
    var adding by remember { mutableStateOf(false) }
    val shown = if (tab == 0) systems.filter { linked(it) } else systems
    val first = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(tab, detail) {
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

    val platformScale = maxOf(com.overclocked.launcher.ui.components.canvasScale(), 0.78f)
    androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides platformScale) {
    Column(Modifier.fillMaxSize().background(Color(0xFF121116)).padding(start = canvasPx(64f), end = canvasPx(64f), top = canvasPx(78f), bottom = canvasPx(28f))) {
        Text("Back", style = redesignTitle(18f, 600, accent), modifier = Modifier.clickable(onClick = onBack))
        Text(if (tab == 0) "Platforms" else "Per-console settings", style = redesignTitle(42f, 700))
        Text(
            if (tab == 0) "Every linked platform, its folders, and its games. ${shown.count { it != GameSystem.PC }} linked."
            else "Default emulator, drive mode, and artwork for each console's games.",
            style = redesignBody(18f, 500, Color(0xFF9A98A6)),
        )
        Spacer(Modifier.height(canvasPx(14f)))
        RedesignUnderlineTabs(listOf("Platforms", "Per-console settings"), tab, { tab = it })
        Spacer(Modifier.height(canvasPx(14f)))
        if (parentRomFolder != null) {
            Text("ROMs · parent folder matched", style = redesignBody(16f, 500, Color(0xFFC9C6D2)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(canvasPx(10f)))
        }
        val open = detail
        val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
        @OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
        androidx.compose.animation.SharedTransitionLayout(Modifier.weight(1f)) {
        androidx.compose.animation.AnimatedContent(
            targetState = open,
            transitionSpec = {
                val enterMs = if (reduce) 0 else if (targetState != null) 500 else 420
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(enterMs, easing = com.overclocked.launcher.ui.components.RedesignEase)) +
                    androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(enterMs, easing = com.overclocked.launcher.ui.components.RedesignEase)) { if (targetState != null) it / 8 else -it / 8 })
                    .togetherWith(
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(enterMs, easing = com.overclocked.launcher.ui.components.RedesignEase)) +
                            androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(enterMs, easing = com.overclocked.launcher.ui.components.RedesignEase)) { if (targetState != null) -it / 8 else it / 8 }
                    )
            },
            label = "platform-open",
            modifier = Modifier.fillMaxSize().clip(androidx.compose.ui.graphics.RectangleShape),
        ) { shownDetail ->
        val open = shownDetail
        if (open == null) {
            if (shown.isEmpty()) {
                Text("No platforms linked yet.", style = redesignBody(18f, 500, Color(0xFF9A98A6)))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(56f)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(shown, key = { _, system -> system.name }) { index, system ->
                        val count = games.count { it.system == system }
                        val context = LocalContext.current
                        val art = rememberArtworkBitmap(context, consoleArtwork[system.name], 128)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(canvasPx(96f))
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .clickable { detail = system },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(canvasPx(72f))
                                    .height(canvasPx(72f))
                                    .background(Color(0xFF1C1B21))
                                    .then(
                                        with(this@SharedTransitionLayout) {
                                            Modifier.sharedElement(
                                                rememberSharedContentState(key = "platform-art-${system.name}"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            )
                                        }
                                    ),
                            ) {
                                if (art != null) Image(art, system.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Spacer(Modifier.width(canvasPx(12f)))
                            Column(Modifier.weight(1f)) {
                                Text(system.label, style = redesignTitle(24f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$count games", style = redesignBody(16f, 500, Color(0xFF9A98A6)))
                            }
                        }
                        RedesignHairline()
                    }
                }
            }
            Text("+ Add platform", style = redesignTitle(18f, 700, accent), modifier = Modifier.clickable { adding = true }.padding(vertical = canvasPx(10f)))
            if (adding) {
                val unlinked = systems.filterNot { linked(it) }
                if (unlinked.isEmpty()) Text("Every platform Rift supports is already linked.", style = redesignBody(15f, 500, Color(0xFF9A98A6)))
                unlinked.forEach { system ->
                    Text(system.label, style = redesignTitle(16f, 600), modifier = Modifier.clickable { onAddFolder(system); adding = false }.padding(vertical = canvasPx(6f)))
                }
            }
        } else {
            val folders = romFolders[open.name].orEmpty()
            val count = games.count { it.system == open }
            val scraped = games.count { it.system == open && gameArtwork[it.id] != null }
            Row(Modifier.fillMaxSize()) {
                val context = LocalContext.current
                val art = rememberArtworkBitmap(context, consoleArtwork[open.name], 720)
                Box(
                    Modifier
                        .width(canvasPx(520f))
                        .fillMaxHeight()
                        .background(Color(0xFF1C1B21))
                        .then(
                            with(this@SharedTransitionLayout) {
                                Modifier.sharedElement(
                                    rememberSharedContentState(key = "platform-art-${open.name}"),
                                    animatedVisibilityScope = this@AnimatedContent,
                                )
                            }
                        ),
                ) {
                    if (art != null) Image(art, open.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f).padding(start = canvasPx(28f)).verticalScroll(rememberScrollState())) {
                    Text("PER-CONSOLE SETTINGS", style = redesignMono(13f, 600, accent))
                    Text(open.label, style = redesignTitle(40f, 700))
                    Text("${folders.size} folder(s) linked · $count game(s)", style = redesignBody(16f, 500, Color(0xFF9A98A6)))
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text(if (open == GameSystem.PC) "Default front-end" else "Default emulator", style = redesignBody(16f, 600))
                    val emulatorChoices = (listOf(open.defaultEmulator) + open.alternates).distinct()
                    val currentEmulator = consoleDefaultEmulators[open.name]?.takeIf { it in emulatorChoices } ?: open.defaultEmulator
                    RedesignUnderlineTabs(
                        labels = emulatorChoices,
                        selected = emulatorChoices.indexOf(currentEmulator).coerceAtLeast(0),
                        onSelect = { onConsoleDefaultEmulatorSelected(open, emulatorChoices[it]) },
                        fontPx = 16f,
                    )
                    Spacer(Modifier.height(canvasPx(12f)))
                    Text("Drive mode", style = redesignBody(16f, 600))
                    val driveLabels = listOf("Default") + com.overclocked.launcher.clustertune.ClusterTune.DriveMode.entries.map { it.label }
                    val currentDrive = consoleDriveModes[open.name]
                    RedesignUnderlineTabs(
                        labels = driveLabels,
                        selected = currentDrive?.let { driveLabels.indexOf(it.label) } ?: 0,
                        onSelect = { index ->
                            onConsoleDriveModeSelected(open, com.overclocked.launcher.clustertune.ClusterTune.DriveMode.entries.getOrNull(index - 1))
                        },
                        fontPx = 16f,
                    )
                    Spacer(Modifier.height(canvasPx(12f)))
                    if (open == GameSystem.PC) {
                        Text("Opens DroidDeck. No ROM folder needed.", style = redesignBody(15f, 500, Color(0xFFC9C6D2)))
                        Text("Open DroidDeck", style = redesignTitle(16f, 700, accent), modifier = Modifier.clickable(onClick = onOpenDroidDeck))
                    } else if (folders.isEmpty()) {
                        Text("No folder linked yet", style = redesignBody(15f, 500, Color(0xFF9A98A6)))
                        Text("Add folder", style = redesignTitle(16f, 700, accent), modifier = Modifier.clickable { onAddFolder(open) })
                    } else {
                        folders.forEach { uri ->
                            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(8f))) {
                                Text(uri.substringAfterLast('/').ifBlank { uri }, style = redesignBody(15f, 500), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Change", style = redesignTitle(15f, 600, accent), modifier = Modifier.clickable { onReplaceFolder(open, uri) })
                                Spacer(Modifier.width(canvasPx(12f)))
                                Text("Remove", style = redesignTitle(15f, 600, accent), modifier = Modifier.clickable { onRemoveFolder(open, uri) })
                            }
                            RedesignHairline()
                        }
                        Text("Add folder", style = redesignTitle(16f, 700, accent), modifier = Modifier.clickable { onAddFolder(open) })
                    }
                    Spacer(Modifier.height(canvasPx(12f)))
                    Text(if (scanning) "Rescanning..." else "$count found", style = redesignBody(15f, 500, Color(0xFFC9C6D2)))
                    Text("Rescan", style = redesignTitle(16f, 700, accent), modifier = Modifier.then(Modifier.focusRequester(first)).clickable(onClick = onRescan))
                    Text("$scraped of $count scraped", style = redesignBody(15f, 500, Color(0xFFC9C6D2)))
                    Text("Scrape missing", style = redesignTitle(16f, 700, accent), modifier = Modifier.clickable { onScrapeConsole(open) })
                }
            }
        }
        }
        }
        Spacer(Modifier.height(bottomClearance))
    }
    }
}
