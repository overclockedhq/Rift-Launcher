package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.components.ArtworkImage
import com.overclocked.launcher.ui.components.formatPlaytime
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.ChamferShape
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.cyberGlitch
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.playCyberdeckChirp
import com.overclocked.launcher.ui.theme.playGlitchBuzz

enum class FullLayoutPane { HOME, GAMES, CONSOLES, APPS, SETTINGS }

@Composable
fun FullLayoutHost(
    cyber: Boolean,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    batteryPercent: Int,
    clockText: String,
    apps: List<InstalledApp>,
    consoles: List<GameSystem>,
    pane: FullLayoutPane,
    onPane: (FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    onOpenQuickSettings: () -> Unit,
    themeLabel: String,
    modifier: Modifier = Modifier,
) {
    if (cyber) {
        CyberdeckHome(
            games = games,
            playtime = playtime,
            gameArtwork = gameArtwork,
            jumpBackInGame = jumpBackInGame,
            jumpBackInRanked = jumpBackInRanked,
            batteryPercent = batteryPercent,
            clockText = clockText,
            apps = apps,
            consoles = consoles,
            pane = pane,
            onPane = onPane,
            onLaunchGame = onLaunchGame,
            onOpenGameDetails = onOpenGameDetails,
            onOpenConsole = onOpenConsole,
            onLaunchApp = onLaunchApp,
            onOpenSettingsSection = onOpenSettingsSection,
            themeLabel = themeLabel,
            modifier = modifier,
        )
    } else {
        AeroXmbHome(
            games = games,
            playtime = playtime,
            gameArtwork = gameArtwork,
            jumpBackInGame = jumpBackInGame,
            jumpBackInRanked = jumpBackInRanked,
            favoriteCount = favoriteCount,
            batteryPercent = batteryPercent,
            clockText = clockText,
            apps = apps,
            consoles = consoles,
            pane = pane,
            onPane = onPane,
            onLaunchGame = onLaunchGame,
            onOpenGameDetails = onOpenGameDetails,
            onOpenConsole = onOpenConsole,
            onLaunchApp = onLaunchApp,
            onOpenSettingsSection = onOpenSettingsSection,
            onOpenQuickSettings = onOpenQuickSettings,
            themeLabel = themeLabel,
            modifier = modifier,
        )
    }
}

@Composable
fun CompactFullLayout(
    cyber: Boolean,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    clock24Hour: Boolean,
    apps: List<InstalledApp>,
    pane: FullLayoutPane,
    themeLabel: String,
    onPane: (FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    FullLayoutHost(
        cyber = cyber,
        games = games,
        playtime = playtime,
        gameArtwork = gameArtwork,
        jumpBackInGame = jumpBackInGame,
        jumpBackInRanked = jumpBackInRanked,
        favoriteCount = favoriteCount,
        batteryPercent = com.overclocked.launcher.ui.components.batteryPercent(context),
        clockText = java.time.LocalTime.now().format(
            java.time.format.DateTimeFormatter.ofPattern(if (clock24Hour) "HH:mm" else "h:mm a")
        ),
        apps = apps,
        consoles = games.map { it.system }.distinct(),
        pane = pane,
        onPane = onPane,
        onLaunchGame = onLaunchGame,
        onOpenGameDetails = onOpenGameDetails,
        onOpenConsole = onOpenConsole,
        onLaunchApp = onLaunchApp,
        onOpenSettingsSection = onOpenSettingsSection,
        onOpenQuickSettings = onOpenQuickSettings,
        themeLabel = themeLabel,
        modifier = modifier,
    )
}

@Composable
fun CyberdeckHome(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    batteryPercent: Int,
    clockText: String,
    apps: List<InstalledApp>,
    consoles: List<GameSystem>,
    pane: FullLayoutPane,
    onPane: (FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    themeLabel: String,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    var glitchTick by remember { mutableIntStateOf(0) }
    var selectedGame by remember { mutableIntStateOf(0) }
    var selectedConsole by remember { mutableIntStateOf(0) }
    var selectedApp by remember { mutableIntStateOf(0) }
    var selectedSetting by remember { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(pane) {
        runCatching { rootFocus.requestFocus() }
        glitchTick++
        playCyberdeckChirp()
        playGlitchBuzz()
    }
    val command = when (pane) {
        FullLayoutPane.HOME -> "home --deck"
        FullLayoutPane.GAMES -> "ls /games --reshape"
        FullLayoutPane.CONSOLES -> "ls /consoles --reshape"
        FullLayoutPane.APPS -> "ls /apps --reshape"
        FullLayoutPane.SETTINGS -> "config --terminal"
    }
    Column(
        modifier.fillMaxSize().background(Color(0xFF07060F)).cyberGlitch(active = glitchTick > 0, strong = true)
            .focusRequester(rootFocus).focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft, Key.ButtonL1 -> {
                        val next = FullLayoutPane.entries[(pane.ordinal - 1).coerceAtLeast(0)]
                        if (next != pane) onPane(next)
                        true
                    }
                    Key.DirectionRight, Key.ButtonR1 -> {
                        val next = FullLayoutPane.entries[(pane.ordinal + 1).coerceAtMost(FullLayoutPane.entries.lastIndex)]
                        if (next != pane) onPane(next)
                        true
                    }
                    else -> false
                }
            }
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("RIFT//DECK", style = mono(13f, 800, Color(0xFFFFE14A)))
            Spacer(Modifier.width(12.dp))
            Text("root@rift:~$ $command", style = mono(12f, 700, Color(0xFF00F0FF)), modifier = Modifier.weight(1f))
            Text("PWR $batteryPercent%   $clockText", style = mono(11f, 700, Color(0xFF9AA3C7)))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.width(168.dp).fillMaxHeight()
                    .clip(ChamferShape(10.dp))
                    .border(1.dp, Color(0x6600F0FF), ChamferShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("NAV_MATRIX", style = mono(10f, 800, Color(0xFF00F0FF), spacingEm = 0.12f))
                DeckNav("01", "HOME", pane == FullLayoutPane.HOME) { onPane(FullLayoutPane.HOME) }
                DeckNav("02", "GAMES", pane == FullLayoutPane.GAMES) { onPane(FullLayoutPane.GAMES) }
                DeckNav("03", "CONSOLES", pane == FullLayoutPane.CONSOLES) { onPane(FullLayoutPane.CONSOLES) }
                DeckNav("04", "APPS", pane == FullLayoutPane.APPS) { onPane(FullLayoutPane.APPS) }
                DeckNav("05", "SETTINGS", pane == FullLayoutPane.SETTINGS) { onPane(FullLayoutPane.SETTINGS) }
                Spacer(Modifier.weight(1f))
                Text("SYS_LOG", style = mono(10f, 700, Color(0xFF00F0FF)))
                Text("[ok] library mounted", style = mono(10f, 600, Color(0xFF9AA3C7)))
                Text("[ok] ${games.size} files indexed", style = mono(10f, 600, Color(0xFF9AA3C7)))
                Text("[ok] ${consoles.size} consoles linked", style = mono(10f, 600, Color(0xFF9AA3C7)))
                Text("[ok] theme: $themeLabel", style = mono(10f, 600, Color(0xFF9AA3C7)))
            }
            when (pane) {
                FullLayoutPane.HOME -> DeckHomePane(
                    games, playtime, gameArtwork, jumpBackInGame, jumpBackInRanked, batteryPercent, accent,
                    onLaunchGame, onOpenGameDetails, Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.GAMES -> DeckGamesPane(
                    games.sortedBy { it.title.lowercase() }, playtime, gameArtwork, selectedGame,
                    { selectedGame = it }, onLaunchGame, onOpenGameDetails, Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.CONSOLES -> DeckConsolesPane(
                    consoles, games, selectedConsole, { selectedConsole = it }, onOpenConsole,
                    Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.APPS -> DeckAppsPane(
                    apps, selectedApp, { selectedApp = it }, onLaunchApp, Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.SETTINGS -> DeckSettingsPane(
                    selectedSetting, { selectedSetting = it }, onOpenSettingsSection, themeLabel,
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("root@rift:~$ awaiting input", style = mono(10f, 600, Color(0xFF9AA3C7)), modifier = Modifier.align(Alignment.End))
    }
}

@Composable
private fun DeckHomePane(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    batteryPercent: Int,
    accent: Color,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    modifier: Modifier,
) {
    val recent = (listOfNotNull(jumpBackInGame) + jumpBackInRanked).distinctBy { it.id }.take(4)
    val log = jumpBackInRanked.ifEmpty { games }.take(5)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckPanel(Modifier.weight(1.15f).fillMaxWidth()) {
                val game = jumpBackInGame
                Text("./dock/resume.sh · TARGET_LOCK", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                if (game == null) {
                    Text("No resume target.", style = sans(14f, 600, Color(0xFF9AA3C7)))
                } else {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        DeckArt(game, gameArtwork[game.id], Modifier.width(120.dp).fillMaxHeight().cyberGlitch())
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text("$ resume --last  # jump back in", style = mono(11f, 700, Color(0xFFFFE14A)))
                            Text(game.title.uppercase(), style = riftTitle(28f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val pt = playtime["game:${game.id}"]
                            Text(
                                "SYS ${game.system.label}  LAST ${pt?.totalMinutes ?: 0}m  PLAYED ${formatPlaytime(pt?.totalMinutes ?: 0)}",
                                style = mono(11f, 600, Color(0xFF9AA3C7)),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeckBtn("EXECUTE", Color(0xFFFFE14A), Color(0xFF07060F)) { onLaunchGame(game) }
                                DeckBtn("DETAILS", Color.Transparent, Color(0xFF00F0FF)) { onOpenGameDetails(game) }
                            }
                        }
                    }
                }
            }
            DeckPanel(Modifier.weight(0.85f).fillMaxWidth()) {
                Text("// LIBRARY_STRIP", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { game ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight()
                                .border(1.dp, Color(0x6600F0FF))
                                .clickable { onLaunchGame(game) }
                                .focusOutline(0.dp)
                                .padding(8.dp),
                        ) {
                            DeckArt(game, gameArtwork[game.id], Modifier.weight(1f).fillMaxWidth().cyberGlitch())
                            Text(game.title.uppercase(), style = mono(11f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.system.label, style = mono(10f, 600, Color(0xFF9AA3C7)))
                        }
                    }
                }
            }
        }
        Column(Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckPanel(Modifier.weight(1f).fillMaxWidth()) {
                Text("// RECENT_LOG", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                log.forEachIndexed { i, game ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenGameDetails(game) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("%02d".format(i + 2), style = mono(11f, 800, Color(0xFFFFE14A)))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(game.title.uppercase(), style = mono(12f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.system.label, style = mono(10f, 600, Color(0xFF9AA3C7)))
                        }
                    }
                }
            }
            DeckPanel(Modifier.height(150.dp).fillMaxWidth()) {
                Text("// SYSTEM_MONITOR", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                Text("batt $batteryPercent%   files ${games.size}", style = mono(12f, 700, Color.White))
                Text("net wifi ok · bt on", style = mono(11f, 600, Color(0xFF9AA3C7)))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF1E1A3C))) {
                    Box(Modifier.fillMaxWidth(batteryPercent / 100f).height(8.dp).background(accent))
                }
            }
        }
    }
}

@Composable
private fun DeckGamesPane(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    modifier: Modifier,
) {
    val game = games.getOrNull(selected.coerceIn(0, (games.size - 1).coerceAtLeast(0)))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1f).fillMaxHeight()) {
            Text("./deck/games.grid · ALL_FILES    ${games.size} FILES · SORT A-Z", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                games.chunked(4).forEachIndexed { row, chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEachIndexed { col, entry ->
                            val index = row * 4 + col
                            val on = index == selected
                            Column(
                                Modifier.weight(1f)
                                    .border(1.dp, if (on) Color(0xFFFFE14A) else Color(0x6600F0FF))
                                    .background(if (on) Color(0x22FFE14A) else Color.Transparent)
                                    .clickable {
                                        onSelect(index)
                                        playCyberdeckChirp()
                                    }
                                    .focusOutline(0.dp)
                                    .padding(6.dp),
                            ) {
                                DeckArt(entry, gameArtwork[entry.id], Modifier.fillMaxWidth().height(78.dp).cyberGlitch(strong = on))
                                Text(entry.title.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.system.label, style = mono(9f, 600, Color(0xFF9AA3C7)))
                            }
                        }
                        repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Column(Modifier.width(240.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckPanel(Modifier.weight(1f).fillMaxWidth()) {
                Text("//deck/inspect.log", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                if (game != null) {
                    DeckArt(game, gameArtwork[game.id], Modifier.fillMaxWidth().height(110.dp).cyberGlitch(strong = true))
                    Spacer(Modifier.height(8.dp))
                    Text(game.title.uppercase(), style = riftTitle(18f, 800, Color.White), maxLines = 2)
                    val pt = playtime["game:${game.id}"]
                    Text("sys ${game.system.label}", style = mono(11f, 600, Color(0xFF9AA3C7)))
                    Text("played ${formatPlaytime(pt?.totalMinutes ?: 0)}", style = mono(11f, 600, Color(0xFF9AA3C7)))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeckBtn("EXECUTE", Color(0xFFFFE14A), Color(0xFF07060F)) { onLaunchGame(game) }
                        DeckBtn("DETAILS", Color.Transparent, Color(0xFF00F0FF)) { onOpenGameDetails(game) }
                    }
                }
            }
            DeckPanel(Modifier.height(120.dp).fillMaxWidth()) {
                Text("// FILTER_BUS", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckBtn("ALL", Color(0xFFFFE14A), Color(0xFF07060F)) {}
                    DeckBtn("RECENT", Color.Transparent, Color(0xFF00F0FF)) {}
                    DeckBtn("FAVORITES", Color.Transparent, Color(0xFF00F0FF)) {}
                }
            }
        }
    }
}

@Composable
private fun DeckConsolesPane(
    consoles: List<GameSystem>,
    games: List<GameEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    modifier: Modifier,
) {
    val system = consoles.getOrNull(selected.coerceIn(0, (consoles.size - 1).coerceAtLeast(0)))
    val shelfGames = system?.let { sys -> games.filter { it.system == sys }.take(4) }.orEmpty()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1f).fillMaxHeight()) {
            Text("./deck/consoles.map · SHELVES    ${consoles.size} CONSOLES LINKED", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                consoles.chunked(4).forEachIndexed { row, chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEachIndexed { col, entry ->
                            val index = row * 4 + col
                            val on = index == selected
                            val count = games.count { it.system == entry }
                            Column(
                                Modifier.weight(1f).height(118.dp)
                                    .clip(ChamferShape(8.dp))
                                    .border(1.dp, if (on) Color(0xFFFFE14A) else Color(0x6600F0FF), ChamferShape(8.dp))
                                    .background(if (on) Color(0x22FFE14A) else Color(0xFF121026))
                                    .clickable {
                                        onSelect(index)
                                        playCyberdeckChirp()
                                    }
                                    .focusOutline(0.dp)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(entry.name.take(3).uppercase(), style = riftTitle(22f, 800, Color.White), maxLines = 1)
                                Text(entry.label.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("SYS · $count FILES", style = mono(10f, 600, Color(0xFF9AA3C7)))
                            }
                        }
                        repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        DeckPanel(Modifier.width(240.dp).fillMaxHeight()) {
            Text("//deck/shelf.${system?.name?.lowercase() ?: "none"}", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            if (system != null) {
                Text(system.label.uppercase(), style = riftTitle(18f, 800, Color.White), maxLines = 2)
                Text("${shelfGames.size} shown · ${games.count { it.system == system }} files", style = mono(11f, 600, Color(0xFF9AA3C7)))
                Spacer(Modifier.height(8.dp))
                shelfGames.forEachIndexed { i, game ->
                    Text("%02d  %s".format(i + 1, game.title.uppercase()), style = mono(11f, 700, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(10.dp))
                DeckBtn("OPEN SHELF", Color(0xFFFFE14A), Color(0xFF07060F)) { onOpenConsole(system) }
            }
        }
    }
}

@Composable
private fun DeckAppsPane(
    apps: List<InstalledApp>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    modifier: Modifier,
) {
    val sorted = apps.sortedBy { it.label.lowercase() }
    val app = sorted.getOrNull(selected.coerceIn(0, (sorted.size - 1).coerceAtLeast(0)))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1f).fillMaxHeight()) {
            Text("./deck/apps.pkg · INSTALLED    ${sorted.size} PACKAGES", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sorted.chunked(5).forEachIndexed { row, chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEachIndexed { col, entry ->
                            val index = row * 5 + col
                            val on = index == selected
                            Column(
                                Modifier.weight(1f)
                                    .clip(ChamferShape(8.dp))
                                    .border(1.dp, if (on) Color(0xFFFFE14A) else Color(0x3300F0FF), ChamferShape(8.dp))
                                    .background(if (on) Color(0x22FFE14A) else Color.Transparent)
                                    .clickable {
                                        onSelect(index)
                                        playCyberdeckChirp()
                                    }
                                    .focusOutline(0.dp)
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(42.dp).clip(ChamferShape(6.dp)).background(Color(0xFF1A2744)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(entry.label.take(1).uppercase(), style = riftTitle(18f, 800, Color.White))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(entry.label.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(5 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        DeckPanel(Modifier.width(240.dp).fillMaxHeight()) {
            Text("//deck/pkg.info", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            if (app != null) {
                Box(
                    Modifier.size(64.dp).clip(ChamferShape(8.dp)).background(Color(0xFF1A2744)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(app.label.take(1).uppercase(), style = riftTitle(26f, 800, Color.White))
                }
                Spacer(Modifier.height(8.dp))
                Text(app.label.uppercase(), style = riftTitle(18f, 800, Color.White), maxLines = 2)
                Text(app.packageName, style = mono(10f, 600, Color(0xFF9AA3C7)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                DeckBtn("LAUNCH", Color(0xFFFFE14A), Color(0xFF07060F)) { onLaunchApp(app) }
            }
        }
    }
}

private val DECK_SETTINGS = listOf(
    "THEME" to "theme.pack, layout, glitch, sounds",
    "DISPLAY" to "scanlines, clock, scale",
    "CONTROLS" to "controller, glyphs, hints",
    "SOUND" to "UI sounds",
    "LIBRARY" to "scan, emulators, artwork",
    "SYSTEM" to "storage, updates, about",
    "ABOUT" to "Rift build",
)

@Composable
private fun DeckSettingsPane(
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    themeLabel: String,
    modifier: Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1.2f).fillMaxHeight()) {
            Text("tty1 · ./deck/config.sh", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Text("root@rift:~/settings$ config --list", style = mono(12f, 700, Color.White))
            Spacer(Modifier.height(10.dp))
            Text("[ THEME ]", style = mono(11f, 800, Color(0xFFFF4D6D)))
            Text("theme.pack .......... $themeLabel", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.layout ........ Full layout · Cyberdeck", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.glitch.fx ..... ON   scanlines, RGB split, flicker", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.ui.sounds ..... ON   select, reshape, back", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Spacer(Modifier.height(8.dp))
            Text("[ DISPLAY ]", style = mono(11f, 800, Color(0xFFFF4D6D)))
            Text("display.scanlines ... MEDIUM", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("display.clock ....... 24H", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Spacer(Modifier.height(8.dp))
            Text("root@rift:~/settings$ _", style = mono(12f, 700, Color(0xFFFFE14A)))
        }
        DeckPanel(Modifier.weight(0.8f).fillMaxHeight()) {
            Text("// /etc/rift · CONFIG TREE", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            DECK_SETTINGS.forEachIndexed { index, (name, meta) ->
                val on = index == selected
                Column(
                    Modifier.fillMaxWidth()
                        .border(1.dp, if (on) Color(0xFFFFE14A) else Color(0x3300F0FF))
                        .background(if (on) Color(0x22FFE14A) else Color.Transparent)
                        .clickable {
                            onSelect(index)
                            onOpenSettingsSection(name)
                        }
                        .focusOutline(0.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(name, style = mono(13f, 800, if (on) Color(0xFFFFE14A) else Color.White))
                    Text(meta, style = mono(10f, 600, Color(0xFF9AA3C7)))
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun AeroXmbHome(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    batteryPercent: Int,
    clockText: String,
    apps: List<InstalledApp>,
    consoles: List<GameSystem>,
    pane: FullLayoutPane,
    onPane: (FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    onOpenQuickSettings: () -> Unit,
    themeLabel: String,
    modifier: Modifier = Modifier,
) {
    var zoneBar by remember { mutableStateOf(true) }
    var cascadeIndex by remember { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(pane, zoneBar) {
        cascadeIndex = if (pane != FullLayoutPane.HOME && cascadeIndex < 0) 0 else cascadeIndex
        runCatching { rootFocus.requestFocus() }
    }
    LaunchedEffect(pane) { cascadeIndex = 0 }

    data class CascadeItem(
        val title: String,
        val meta: String,
        val game: GameEntry? = null,
        val system: GameSystem? = null,
        val app: InstalledApp? = null,
        val settings: String? = null,
        val action: String? = null,
    )

    val items = when (pane) {
        FullLayoutPane.HOME -> buildList {
            jumpBackInGame?.let { add(CascadeItem("Jump back in: ${it.title}", it.system.label, game = it)) }
            jumpBackInRanked.take(4).forEach { add(CascadeItem(it.title, it.system.label, game = it)) }
            add(CascadeItem("Favorites", "$favoriteCount pinned", action = "favorites"))
            add(CascadeItem("Clock and battery", "$clockText  $batteryPercent%", action = "clock"))
            add(CascadeItem("Quick settings", "Wi-Fi, Bluetooth, Fan", action = "quick"))
        }
        FullLayoutPane.GAMES -> games.sortedBy { it.title.lowercase() }.map {
            val pt = playtime["game:${it.id}"]
            CascadeItem(it.title, "${it.system.label} · ${formatPlaytime(pt?.totalMinutes ?: 0)}", game = it)
        }
        FullLayoutPane.CONSOLES -> consoles.map {
            CascadeItem(it.label, "${games.count { g -> g.system == it }} games", system = it)
        }
        FullLayoutPane.APPS -> apps.sortedBy { it.label.lowercase() }.map {
            CascadeItem(it.label, it.packageName, app = it)
        }
        FullLayoutPane.SETTINGS -> listOf(
            CascadeItem("Themes", themeLabel, settings = "THEME"),
            CascadeItem("Display", "Layout, widgets, wallpaper", settings = "DISPLAY"),
            CascadeItem("Controls", "Controller, glyphs, hints", settings = "CONTROLS"),
            CascadeItem("Sound", "UI sounds", settings = "SOUND"),
            CascadeItem("Library", "Scan, emulators, artwork", settings = "LIBRARY"),
            CascadeItem("System", "Storage, updates, about", settings = "SYSTEM"),
        )
    }
    val selected = items.getOrNull(cascadeIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val previewGame = selected?.game ?: jumpBackInGame
    val heading = when (pane) {
        FullLayoutPane.HOME -> "Home · widgets as a cascade"
        FullLayoutPane.GAMES -> "Games · ${games.size} games · A to Z"
        FullLayoutPane.CONSOLES -> "Consoles · ${consoles.size} systems"
        FullLayoutPane.APPS -> "Apps · ${apps.size} installed"
        FullLayoutPane.SETTINGS -> "Settings · sections"
    }

    fun activate() {
        val item = selected ?: return
        when {
            item.game != null -> onLaunchGame(item.game)
            item.system != null -> onOpenConsole(item.system)
            item.app != null -> onLaunchApp(item.app)
            item.settings != null -> onOpenSettingsSection(item.settings)
            item.action == "quick" -> onOpenQuickSettings()
            item.action == "favorites" -> onPane(FullLayoutPane.GAMES)
        }
    }

    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0A2A58), Color(0xFF08162E), Color(0xFF06101F)))
        )
    ) {
    Canvas(Modifier.fillMaxSize()) {
        val wave = Path()
        val mid = size.height * 0.62f
        wave.moveTo(0f, mid)
        var x = 0f
        while (x <= size.width) {
            val y = mid + kotlin.math.sin((x / size.width) * 6.2f) * 28f + kotlin.math.sin((x / size.width) * 13f) * 10f
            wave.lineTo(x, y)
            x += 12f
        }
        drawPath(wave, Color(0x5538E4FF), style = Stroke(width = 2.2f))
        val wave2 = Path()
        wave2.moveTo(0f, mid + 36f)
        x = 0f
        while (x <= size.width) {
            val y = mid + 36f + kotlin.math.sin((x / size.width) * 5.4f + 1.2f) * 22f
            wave2.lineTo(x, y)
            x += 12f
        }
        drawPath(wave2, Color(0x3338E4FF), style = Stroke(width = 1.6f))
    }
    Column(
        Modifier.fillMaxSize()
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (zoneBar) {
                            val next = FullLayoutPane.entries[(pane.ordinal - 1).coerceAtLeast(0)]
                            if (next != pane) onPane(next)
                        } else zoneBar = true
                        true
                    }
                    Key.DirectionRight -> {
                        if (zoneBar) {
                            val next = FullLayoutPane.entries[(pane.ordinal + 1).coerceAtMost(FullLayoutPane.entries.lastIndex)]
                            if (next != pane) onPane(next)
                        } else zoneBar = true
                        true
                    }
                    Key.DirectionUp -> {
                        if (!zoneBar) {
                            if (cascadeIndex <= 0) zoneBar = true
                            else cascadeIndex--
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        if (zoneBar) zoneBar = false
                        else if (cascadeIndex < items.lastIndex) cascadeIndex++
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        if (zoneBar) zoneBar = false else activate()
                        true
                    }
                    Key.Back, Key.ButtonB -> {
                        if (!zoneBar) zoneBar = true
                        else if (pane != FullLayoutPane.HOME) onPane(FullLayoutPane.HOME)
                        true
                    }
                    else -> false
                }
            }
            .padding(18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Rift Aero", style = sans(18f, 800, Color.White), modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0x66304E78))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Wi-Fi", style = sans(11f, 700, Color(0xFFB9D4EA)))
                Text("BT", style = sans(11f, 700, Color(0xFFB9D4EA)))
                Text("$batteryPercent%", style = sans(12f, 700, Color.White))
                Text(clockText, style = sans(12f, 700, Color.White))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AeroIcon("Home", R.drawable.ic_dock_home, pane == FullLayoutPane.HOME, zoneBar && pane == FullLayoutPane.HOME) {
                onPane(FullLayoutPane.HOME); zoneBar = true
            }
            AeroIcon("Games", R.drawable.ic_dock_games, pane == FullLayoutPane.GAMES, zoneBar && pane == FullLayoutPane.GAMES) {
                onPane(FullLayoutPane.GAMES); zoneBar = true
            }
            AeroIcon("Consoles", null, pane == FullLayoutPane.CONSOLES, zoneBar && pane == FullLayoutPane.CONSOLES, CcIcons.Layers) {
                onPane(FullLayoutPane.CONSOLES); zoneBar = true
            }
            AeroIcon("Apps", R.drawable.ic_dock_apps, pane == FullLayoutPane.APPS, zoneBar && pane == FullLayoutPane.APPS) {
                onPane(FullLayoutPane.APPS); zoneBar = true
            }
            AeroIcon("Settings", R.drawable.ic_dock_settings, pane == FullLayoutPane.SETTINGS, zoneBar && pane == FullLayoutPane.SETTINGS) {
                onPane(FullLayoutPane.SETTINGS); zoneBar = true
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(heading, style = sans(12f, 600, Color(0xFFB9D4EA)))
                items.forEachIndexed { index, item ->
                    val on = index == cascadeIndex && !zoneBar
                    val current = index == cascadeIndex
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    on -> Color(0xCC38E4FF)
                                    current -> Color(0x8838E4FF)
                                    else -> Color(0x66304E78)
                                }
                            )
                            .border(
                                if (on) 2.dp else 1.dp,
                                if (on) Color.White else Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                cascadeIndex = index
                                zoneBar = false
                                if (current) activate()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (on) {
                            Text("▶", style = sans(12f, 800, Color(0xFF04203A)))
                            Spacer(Modifier.width(8.dp))
                        }
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (on || current) Color(0xFF04203A).copy(alpha = 0.18f) else Color(0x6638E4FF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                (item.game?.title ?: item.system?.label ?: item.app?.label ?: item.title).take(2).uppercase(),
                                style = sans(10f, 800, if (on || current) Color(0xFF04203A) else Color.White),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(item.title, style = sans(14f, 800, if (on || current) Color(0xFF04203A) else Color.White), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.meta, style = sans(12f, 600, if (on || current) Color(0xFF04203A) else Color(0xFFB9D4EA)), maxLines = 1)
                    }
                }
            }
            Column(
                Modifier.width(320.dp).fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xCC0C2348))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
            ) {
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF12325C)), contentAlignment = Alignment.Center) {
                    when {
                        previewGame != null -> DeckArt(previewGame, gameArtwork[previewGame.id], Modifier.fillMaxSize())
                        selected?.system != null -> Text(selected.system.label.take(3).uppercase(), style = riftTitle(36f, 800, Color.White))
                        selected?.app != null -> Text(selected.app.label.take(2).uppercase(), style = riftTitle(36f, 800, Color.White))
                        else -> Text(pane.name.take(2), style = riftTitle(36f, 800, Color.White))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when (pane) {
                        FullLayoutPane.HOME -> "JUMP BACK IN"
                        FullLayoutPane.GAMES -> "SELECTED GAME"
                        FullLayoutPane.CONSOLES -> "SELECTED CONSOLE"
                        FullLayoutPane.APPS -> "SELECTED APP"
                        FullLayoutPane.SETTINGS -> "SETTINGS · ${selected?.title?.uppercase() ?: ""}"
                    },
                    style = mono(10f, 700, Color(0xFFB9D4EA), spacingEm = 0.12f),
                )
                Text(selected?.title ?: previewGame?.title ?: "Nothing selected", style = riftTitle(22f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(selected?.meta ?: "", style = sans(12f, 600, Color(0xFFB9D4EA)))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (previewGame != null && (pane == FullLayoutPane.HOME || pane == FullLayoutPane.GAMES)) {
                        DeckBtn("Play", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { onLaunchGame(previewGame) }
                        DeckBtn("Game details", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { onOpenGameDetails(previewGame) }
                    } else if (selected?.system != null) {
                        DeckBtn("Open shelf", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { onOpenConsole(selected.system) }
                    } else if (selected?.app != null) {
                        DeckBtn("Open", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { onLaunchApp(selected.app) }
                    } else if (selected?.settings != null) {
                        DeckBtn("Open", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { onOpenSettingsSection(selected.settings) }
                    }
                }
                if (pane == FullLayoutPane.SETTINGS) {
                    Spacer(Modifier.height(10.dp))
                    listOf("Y2K Aero" to "Full layout", "Cyberpunk" to "Widget-only", "Rift Glass" to "Default", "8-Bit" to "Cartridge").forEach { (name, meta) ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x66304E78))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(name, style = sans(13f, 800, Color.White), modifier = Modifier.weight(1f))
                            Text(meta, style = sans(11f, 600, Color(0xFFB9D4EA)))
                        }
                    }
                }
                if (pane == FullLayoutPane.APPS) {
                    Spacer(Modifier.height(10.dp))
                    apps.take(8).chunked(4).forEach { rowApps ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowApps.forEach { app ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x6638E4FF)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(app.label.take(1).uppercase(), style = sans(14f, 800, Color.White))
                                    }
                                    Text(app.label, style = sans(10f, 600, Color(0xFFB9D4EA)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
    }
}

@Composable
fun AeroXmbLibrary(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    AeroXmbHome(
        games = games,
        playtime = playtime,
        gameArtwork = gameArtwork,
        jumpBackInGame = games.firstOrNull(),
        jumpBackInRanked = games.drop(1).take(4),
        favoriteCount = 0,
        batteryPercent = 0,
        clockText = "",
        apps = emptyList(),
        consoles = emptyList(),
        pane = FullLayoutPane.GAMES,
        onPane = {},
        onLaunchGame = onLaunchGame,
        onOpenGameDetails = onOpenGameDetails,
        onOpenConsole = {},
        onLaunchApp = {},
        onOpenSettingsSection = {},
        onOpenQuickSettings = {},
        themeLabel = "Y2K Aero",
        modifier = modifier,
    )
}

@Composable
private fun DeckNav(num: String, label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(ChamferShape(6.dp))
            .background(if (active) Color(0x33FFE14A) else Color.Transparent)
            .border(1.dp, if (active) Color(0xFFFFE14A) else Color(0x3300F0FF), ChamferShape(6.dp))
            .clickable(onClick = onClick)
            .focusOutline(0.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(num, style = mono(11f, 800, Color(0xFFFF4D6D)))
        Spacer(Modifier.width(8.dp))
        Text(label, style = mono(12f, 800, if (active) Color(0xFFFFE14A) else Color.White))
    }
}

@Composable
private fun DeckPanel(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier.clip(ChamferShape(10.dp)).border(1.dp, Color(0x6600F0FF), ChamferShape(10.dp)).background(Color(0xEE121026)).padding(12.dp),
        content = content,
    )
}

@Composable
private fun DeckBtn(label: String, fill: Color, ink: Color, chamfer: Boolean = true, onClick: () -> Unit) {
    val shape = if (chamfer) ChamferShape(6.dp) else RoundedCornerShape(999.dp)
    Box(
        Modifier.clip(shape).background(fill).border(1.dp, ink.copy(alpha = 0.5f), shape).clickable(onClick = onClick).focusOutline(0.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) { Text(label, style = sans(12f, 800, ink)) }
}

@Composable
private fun DeckArt(game: GameEntry, path: String?, modifier: Modifier) {
    val art = rememberArtworkBitmap(LocalContext.current, path, maxDim = 512)
    Box(modifier.background(Color(0xFF1A2744)), contentAlignment = Alignment.Center) {
        if (art != null) ArtworkImage(bitmap = art, fit = com.overclocked.launcher.data.ArtworkFit.DEFAULT, modifier = Modifier.fillMaxSize())
        else Text(game.title.take(2).uppercase(), style = riftTitle(28f, 800, Color.White))
    }
}

@Composable
private fun AeroIcon(
    label: String,
    drawable: Int?,
    active: Boolean,
    focused: Boolean,
    vector: ImageVector? = null,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            Modifier.size(if (active || focused) 62.dp else 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (active) Color(0xFF38E4FF) else Color(0x66304E78))
                .border(
                    if (focused) 3.dp else 1.dp,
                    if (focused) Color(0xFF38E4FF) else Color.White.copy(alpha = 0.35f),
                    RoundedCornerShape(16.dp),
                )
                .then(
                    if (focused) Modifier.border(6.dp, Color(0x6638E4FF), RoundedCornerShape(18.dp))
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (active) Color(0xFF04203A) else Color.White
            when {
                drawable != null -> Icon(painterResource(drawable), contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
                vector != null -> Icon(vector, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
                else -> Text(label.take(1), style = sans(16f, 800, tint))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = sans(11f, if (active || focused) 800 else 700, if (focused) Color(0xFF38E4FF) else Color.White))
    }
}
