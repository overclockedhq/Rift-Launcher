package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.focus.onFocusChanged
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
import com.overclocked.launcher.ui.components.AppIconTile
import com.overclocked.launcher.ui.components.ArtworkImage
import com.overclocked.launcher.ui.components.PackIconImage
import com.overclocked.launcher.ui.components.formatPlaytime
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import kotlinx.coroutines.flow.flowOf
import com.overclocked.launcher.ui.theme.ChamferShape
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.cyberGlitch
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.playCyberdeckChirp
import com.overclocked.launcher.ui.theme.playGlitchBuzz

enum class FullLayoutPane { HOME, GAMES, CONSOLES, APPS, SETTINGS }

/** Y2K XMB left-to-right category order. */
val AERO_PANE_ORDER = listOf(
    FullLayoutPane.SETTINGS,
    FullLayoutPane.APPS,
    FullLayoutPane.CONSOLES,
    FullLayoutPane.HOME,
    FullLayoutPane.GAMES,
)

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
    settingsHost: (@Composable (String) -> Unit)? = null,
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
            settingsHost = settingsHost,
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
            settingsHost = settingsHost,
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
    settingsHost: (@Composable (String) -> Unit)? = null,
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
        settingsHost = settingsHost,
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
    settingsHost: (@Composable (String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val repo = com.overclocked.launcher.data.ThemeLayoutStore.repository
    val gameHeroArtwork by (repo?.gameHeroArtwork ?: flowOf(emptyMap())).collectAsState(initial = emptyMap())
    val gameLogoArtwork by (repo?.gameLogoArtwork ?: flowOf(emptyMap())).collectAsState(initial = emptyMap())
    val consoleArtwork by (repo?.consoleArtwork ?: flowOf(emptyMap())).collectAsState(initial = emptyMap())
    var selectedGame by remember { mutableIntStateOf(0) }
    var selectedConsole by remember { mutableIntStateOf(0) }
    var selectedApp by remember { mutableIntStateOf(0) }
    var selectedSetting by remember { mutableIntStateOf(0) }
    var openedConsole by remember { mutableStateOf<GameSystem?>(null) }
    var openedSettings by remember { mutableStateOf<String?>(null) }
    var artMode by remember { mutableStateOf(CyberArtMode.BOX) }
    val firstContentFocus = remember { FocusRequester() }
    LaunchedEffect(pane) {
        openedConsole = null
        openedSettings = null
        playCyberdeckChirp()
        kotlinx.coroutines.delay(40)
        runCatching { firstContentFocus.requestFocus() }
    }
    BackHandler(enabled = openedConsole != null || openedSettings != null) {
        openedConsole = null
        openedSettings = null
    }
    val command = when (pane) {
        FullLayoutPane.HOME -> "home --deck"
        FullLayoutPane.GAMES -> "ls /games --reshape"
        FullLayoutPane.CONSOLES -> if (openedConsole != null) "ls /consoles/${openedConsole!!.name.lowercase()}" else "ls /consoles --reshape"
        FullLayoutPane.APPS -> "ls /apps --reshape"
        FullLayoutPane.SETTINGS -> openedSettings?.let { "config --section ${it.lowercase()}" } ?: "config --terminal"
    }
    Column(
        modifier.fillMaxSize().background(Color(0xFF07060F))
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonL1 -> {
                        val next = FullLayoutPane.entries[(pane.ordinal - 1).coerceAtLeast(0)]
                        if (next != pane) onPane(next)
                        true
                    }
                    Key.ButtonR1 -> {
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
            Text("RIFT//DECK", style = mono(13f, 800, accent))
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
                DeckNav("01", "HOME", pane == FullLayoutPane.HOME, Modifier.focusRequester(firstContentFocus)) { onPane(FullLayoutPane.HOME) }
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
                    games.sortedBy { it.title.lowercase() }, playtime, gameArtwork, gameHeroArtwork, gameLogoArtwork,
                    artMode, { artMode = it }, selectedGame,
                    { selectedGame = it }, onLaunchGame, onOpenGameDetails, Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.CONSOLES -> DeckConsolesPane(
                    consoles, games, consoleArtwork, gameArtwork, gameHeroArtwork, gameLogoArtwork,
                    artMode, { artMode = it }, selectedConsole, { selectedConsole = it },
                    openedConsole, { openedConsole = it },
                    onLaunchGame, onOpenGameDetails,
                    Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.APPS -> DeckAppsPane(
                    apps, selectedApp, { selectedApp = it }, onLaunchApp, Modifier.weight(1f).fillMaxHeight(),
                )
                FullLayoutPane.SETTINGS -> DeckSettingsPane(
                    selectedSetting, { selectedSetting = it },
                    { name ->
                        selectedSetting = DECK_SETTINGS.indexOfFirst { it.first == name }.coerceAtLeast(0)
                        openedSettings = name
                        onOpenSettingsSection(name)
                    },
                    themeLabel, openedSettings, settingsHost,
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
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String>,
    artMode: CyberArtMode,
    onArtMode: (CyberArtMode) -> Unit,
    selected: Int,
    onSelect: (Int) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    val game = games.getOrNull(selected.coerceIn(0, (games.size - 1).coerceAtLeast(0)))
    val columns = if (artMode == CyberArtMode.BOX) 4 else 3
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1f).fillMaxHeight()) {
            Text("./deck/games.grid · ALL_FILES    ${games.size} FILES · SORT A-Z", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            CyberArtModeRow(artMode, onArtMode)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                games.chunked(columns).forEachIndexed { row, chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEachIndexed { col, entry ->
                            val index = row * columns + col
                            val on = index == selected
                            Column(
                                Modifier.weight(1f)
                                    .border(1.dp, if (on) accent else Color(0x6600F0FF))
                                    .background(if (on) accent.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable {
                                        onSelect(index)
                                        playCyberdeckChirp()
                                    }
                                    .onPreviewKeyEvent { event ->
                                        if (event.key != Key.ButtonY) return@onPreviewKeyEvent false
                                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                            onSelect(index)
                                            onOpenGameDetails(entry)
                                        }
                                        true
                                    }
                                    .focusOutline(0.dp)
                                    .padding(6.dp),
                            ) {
                                DeckArt(
                                    entry,
                                    cyberArtPath(entry, artMode, gameArtwork, gameHeroArtwork),
                                    Modifier.fillMaxWidth().aspectRatio(artMode.aspect),
                                    logoPath = if (artMode == CyberArtMode.LOGO) gameLogoArtwork[entry.id] else null,
                                    fill = artMode != CyberArtMode.BOX,
                                )
                                Text(entry.title.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.system.label, style = mono(9f, 600, Color(0xFF9AA3C7)))
                            }
                        }
                        repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Column(Modifier.width(240.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckPanel(Modifier.weight(1f).fillMaxWidth()) {
                Text("//deck/inspect.log", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                if (game != null) {
                    DeckArt(
                        game,
                        cyberArtPath(game, artMode, gameArtwork, gameHeroArtwork),
                        Modifier.fillMaxWidth().aspectRatio(artMode.aspect),
                        logoPath = if (artMode == CyberArtMode.LOGO) gameLogoArtwork[game.id] else null,
                        fill = artMode != CyberArtMode.BOX,
                    )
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
    consoleArtwork: Map<String, String>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String>,
    artMode: CyberArtMode,
    onArtMode: (CyberArtMode) -> Unit,
    selected: Int,
    onSelect: (Int) -> Unit,
    openedConsole: GameSystem?,
    onOpenConsole: (GameSystem?) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    val system = openedConsole ?: consoles.getOrNull(selected.coerceIn(0, (consoles.size - 1).coerceAtLeast(0)))
    if (openedConsole != null) {
        val shelfGames = games.filter { it.system == openedConsole }.sortedBy { it.title.lowercase() }
        val columns = if (artMode == CyberArtMode.BOX) 4 else 3
        DeckPanel(modifier) {
            Text("./deck/consoles/${openedConsole.name.lowercase()} · ${shelfGames.size} FILES", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                DeckBtn("BACK", Color.Transparent, Color(0xFF00F0FF)) { onOpenConsole(null) }
                CyberArtModeRow(artMode, onArtMode)
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shelfGames.chunked(columns).forEach { chunk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEach { entry ->
                            Column(
                                Modifier.weight(1f)
                                    .border(1.dp, Color(0x6600F0FF))
                                    .clickable { onLaunchGame(entry) }
                                    .onPreviewKeyEvent { event ->
                                        if (event.key != Key.ButtonY) return@onPreviewKeyEvent false
                                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                            onOpenGameDetails(entry)
                                        }
                                        true
                                    }
                                    .focusOutline(0.dp)
                                    .padding(6.dp),
                            ) {
                                DeckArt(
                                    entry,
                                    cyberArtPath(entry, artMode, gameArtwork, gameHeroArtwork),
                                    Modifier.fillMaxWidth().aspectRatio(artMode.aspect),
                                    logoPath = if (artMode == CyberArtMode.LOGO) gameLogoArtwork[entry.id] else null,
                                    fill = artMode != CyberArtMode.BOX,
                                )
                                Text(entry.title.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                DeckBtn("DETAILS", Color.Transparent, Color(0xFF00F0FF)) { onOpenGameDetails(entry) }
                            }
                        }
                        repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        return
    }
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
                                Modifier.weight(1f).height(132.dp)
                                    .clip(ChamferShape(8.dp))
                                    .border(1.dp, if (on) accent else Color(0x6600F0FF), ChamferShape(8.dp))
                                    .background(if (on) accent.copy(alpha = 0.16f) else Color(0xFF121026))
                                    .clickable {
                                        onSelect(index)
                                        onOpenConsole(entry)
                                        playCyberdeckChirp()
                                    }
                                    .focusOutline(0.dp),
                            ) {
                                DeckConsoleIcon(entry, consoleArtwork[entry.name], Modifier.fillMaxWidth().weight(1f))
                                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(entry.label.uppercase(), style = mono(10f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("SYS · $count FILES", style = mono(10f, 600, Color(0xFF9AA3C7)))
                                }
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
                DeckConsoleIcon(system, consoleArtwork[system.name], Modifier.fillMaxWidth().height(120.dp))
                Spacer(Modifier.height(8.dp))
                Text(system.label.uppercase(), style = riftTitle(18f, 800, Color.White), maxLines = 2)
                Text("${games.count { it.system == system }} files", style = mono(11f, 600, Color(0xFF9AA3C7)))
                Spacer(Modifier.height(10.dp))
                DeckBtn("OPEN GAMES", accent, Color(0xFF07060F)) { onOpenConsole(system) }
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
                                AppIconTile(entry.label, entry.icon, 42.dp, packageName = entry.packageName)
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
                AppIconTile(app.label, app.icon, 64.dp, packageName = app.packageName)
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
    "THEME" to "theme.pack, layout, sounds",
    "DISPLAY" to "clock, scale, tiles",
    "CONTROLS" to "controller, glyphs, hints",
    "SOUND" to "UI sounds",
    "LIBRARY" to "scan, artwork, metadata",
    "PAYLOADS" to "emulators and GPU drivers",
    "SYSTEM" to "storage, data, about",
    "ABOUT" to "Rift build",
    "RADIO" to "home radio",
    "ACCOUNTS" to "linked services",
)

@Composable
private fun DeckSettingsPane(
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpenSettingsSection: (String) -> Unit,
    themeLabel: String,
    openedSettings: String?,
    settingsHost: (@Composable (String) -> Unit)?,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    if (openedSettings != null && settingsHost != null) {
        DeckPanel(modifier) {
            Text("tty1 · ./deck/config.sh  ${openedSettings.lowercase()}", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                settingsHost(openedSettings)
            }
        }
        return
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckPanel(Modifier.weight(1.2f).fillMaxHeight()) {
            Text("tty1 · ./deck/config.sh", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            Text("root@rift:~/settings$ config --list", style = mono(12f, 700, Color.White))
            Spacer(Modifier.height(10.dp))
            Text("[ THEME ]", style = mono(11f, 800, Color(0xFFFF4D6D)))
            Text("theme.pack .......... $themeLabel", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.layout ........ Full layout · Cyberdeck", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.glitch.fx ..... OFF  static scanlines behind the UI", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("theme.ui.sounds ..... ON   select, reshape, back", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Spacer(Modifier.height(8.dp))
            Text("[ DISPLAY ]", style = mono(11f, 800, Color(0xFFFF4D6D)))
            Text("display.scanlines ... STATIC", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Text("display.clock ....... 24H", style = mono(12f, 600, Color(0xFF9AA3C7)))
            Spacer(Modifier.height(8.dp))
            Text("root@rift:~/settings$ _", style = mono(12f, 700, accent))
        }
        DeckPanel(Modifier.weight(0.8f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            Text("// /etc/rift · CONFIG TREE", style = mono(10f, 700, Color(0xFF00F0FF)))
            Spacer(Modifier.height(8.dp))
            DECK_SETTINGS.forEachIndexed { index, (name, meta) ->
                val on = index == selected
                Column(
                    Modifier.fillMaxWidth()
                        .border(1.dp, if (on) accent else Color(0x3300F0FF))
                        .background(if (on) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable {
                            onSelect(index)
                            onOpenSettingsSection(name)
                        }
                        .focusOutline(0.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(if (name == "PAYLOADS") "PAYLOADS" else name, style = mono(13f, 800, if (on) accent else Color.White))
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
    settingsHost: (@Composable (String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var cascadeIndex by remember { mutableIntStateOf(0) }
    var openedAeroSettings by remember { mutableStateOf<String?>(null) }
    var openedAeroConsole by remember { mutableStateOf<GameSystem?>(null) }
    var openedAeroGame by remember { mutableStateOf<GameEntry?>(null) }
    var submenuIndex by remember { mutableIntStateOf(0) }
    val itemListState = rememberLazyListState()
    val submenuListState = rememberLazyListState()
    val firstItemFocus = remember { FocusRequester() }
    val submenuFocus = remember { FocusRequester() }
    val reduceEffects = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    val repo = com.overclocked.launcher.data.ThemeLayoutStore.repository
    val consoleArtwork by (repo?.consoleArtwork ?: flowOf(emptyMap())).collectAsState(initial = emptyMap())
    val gameMetadata by (repo?.gameMetadata ?: flowOf(emptyMap())).collectAsState(initial = emptyMap())
    val aeroContext = LocalContext.current
    var prefsTick by remember { mutableIntStateOf(0) }
    val y2kPrefs = remember {
        aeroContext.getSharedPreferences(Y2K_PREFS, android.content.Context.MODE_PRIVATE)
    }
    val statusRadio = remember(prefsTick) { y2kPrefs.getBoolean(Y2K_STATUS_RADIO, false) }
    val categoriesExpanded = remember(prefsTick) { y2kPrefs.getBoolean(Y2K_EXPANDED_CATEGORIES, true) }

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
            CascadeItem("Downloads", "Emulators and GPU drivers", settings = "DOWNLOADS"),
            CascadeItem("System", "Storage, updates, about", settings = "SYSTEM"),
            CascadeItem("Expanded categories", if (categoriesExpanded) "On" else "Off", action = "expand"),
            CascadeItem("Status bar radio", if (statusRadio) "On" else "Off", action = "radio"),
        )
    }
    val selected = items.getOrNull(cascadeIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val submenuOpen = openedAeroConsole != null || openedAeroSettings != null || openedAeroGame != null
    val shelfGames = openedAeroConsole?.let { sys -> games.filter { it.system == sys }.sortedBy { it.title.lowercase() } }.orEmpty()

    fun closeSubmenu() {
        openedAeroConsole = null
        openedAeroSettings = null
        openedAeroGame = null
        submenuIndex = 0
    }

    fun activateItem(item: CascadeItem) {
        when {
            pane == FullLayoutPane.GAMES && item.game != null -> onLaunchGame(item.game)
            item.game != null -> openedAeroGame = item.game
            item.system != null -> {
                openedAeroConsole = item.system
                submenuIndex = 0
            }
            item.app != null -> onLaunchApp(item.app)
            item.settings != null -> {
                openedAeroSettings = item.settings
                onOpenSettingsSection(item.settings)
            }
            item.action == "quick" -> onOpenQuickSettings()
            item.action == "favorites" -> onPane(FullLayoutPane.GAMES)
            item.action == "expand" -> {
                y2kPrefs.edit().putBoolean(Y2K_EXPANDED_CATEGORIES, !categoriesExpanded).apply()
                prefsTick++
            }
            item.action == "radio" -> {
                y2kPrefs.edit().putBoolean(Y2K_STATUS_RADIO, !statusRadio).apply()
                prefsTick++
            }
        }
    }

    LaunchedEffect(pane) {
        cascadeIndex = 0
        closeSubmenu()
        kotlinx.coroutines.delay(40)
        runCatching { firstItemFocus.requestFocus() }
    }
    LaunchedEffect(cascadeIndex, pane, items.size) {
        if (items.isNotEmpty()) {
            val index = cascadeIndex.coerceIn(0, items.lastIndex)
            runCatching { itemListState.animateScrollToItem(index) }
        }
        if (pane == FullLayoutPane.GAMES) {
            openedAeroGame = items.getOrNull(cascadeIndex)?.game
        }
    }
    LaunchedEffect(submenuOpen) {
        if (submenuOpen) {
            kotlinx.coroutines.delay(40)
            runCatching { submenuFocus.requestFocus() }
        }
    }
    BackHandler(enabled = submenuOpen && pane != FullLayoutPane.GAMES) { closeSubmenu() }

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
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (openedAeroSettings != null) {
                        if (event.key == Key.ButtonL1 || event.key == Key.ButtonR1) {
                            val index = AERO_PANE_ORDER.indexOf(pane).coerceAtLeast(0)
                            val step = if (event.key == Key.ButtonL1) -1 else 1
                            val next = AERO_PANE_ORDER[(index + step).mod(AERO_PANE_ORDER.size)]
                            if (next != pane) onPane(next)
                            true
                        } else false
                    } else when (event.key) {
                        Key.ButtonL1, Key.DirectionLeft -> {
                            if (submenuOpen && pane != FullLayoutPane.GAMES && event.key == Key.DirectionLeft) {
                                closeSubmenu()
                                true
                            } else if (event.key == Key.ButtonL1 || !submenuOpen) {
                                val index = AERO_PANE_ORDER.indexOf(pane).coerceAtLeast(0)
                                val next = AERO_PANE_ORDER[(index - 1).mod(AERO_PANE_ORDER.size)]
                                if (next != pane) onPane(next)
                                true
                            } else false
                        }
                        Key.ButtonR1, Key.DirectionRight -> {
                            if (event.key == Key.DirectionRight && !submenuOpen) {
                                selected?.let { activateItem(it) }
                                true
                            } else if (event.key == Key.ButtonR1) {
                                val index = AERO_PANE_ORDER.indexOf(pane).coerceAtLeast(0)
                                val next = AERO_PANE_ORDER[(index + 1).mod(AERO_PANE_ORDER.size)]
                                if (next != pane) onPane(next)
                                true
                            } else false
                        }
                        Key.DirectionUp, Key.DirectionDown -> false
                        Key.ButtonA, Key.DirectionCenter, Key.Enter -> {
                            if (pane == FullLayoutPane.GAMES) {
                                selected?.game?.let(onLaunchGame)
                                true
                            } else if (submenuOpen && pane == FullLayoutPane.CONSOLES) {
                                shelfGames.getOrNull(submenuIndex)?.let(onLaunchGame)
                                true
                            } else if (!submenuOpen) {
                                selected?.let { activateItem(it) }
                                true
                            } else false
                        }
                        else -> false
                    }
                }
                .padding(horizontal = 18.dp, vertical = 12.dp)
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
                    if (statusRadio) {
                        val radioState by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
                        val line = com.overclocked.launcher.data.RadioText.pillLine(radioState).ifBlank { "Rift Radio" }
                        Text(line, style = sans(11f, 700, Color(0xFFB9D4EA)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(180.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val crossY = maxHeight * 0.28f
                val itemHeight = 54.dp
                val barWidth = maxWidth
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height((crossY - 36.dp).coerceAtLeast(0.dp)))
                    AeroXmbCategoryBar(
                        pane = pane,
                        expanded = categoriesExpanded,
                        reduceEffects = reduceEffects,
                        onPane = onPane,
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val anchor = barWidth * 0.28f
                        val columnX by animateDpAsState(
                            targetValue = if (submenuOpen && pane != FullLayoutPane.GAMES) 12.dp else (anchor - 120.dp).coerceAtLeast(8.dp),
                            animationSpec = tween(if (reduceEffects) 0 else 280),
                            label = "xmbColumn",
                        )
                        Row(Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = itemListState,
                                modifier = Modifier
                                    .offset(x = columnX)
                                    .width(240.dp)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(items) { index, item ->
                                    val on = index == cascadeIndex
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(itemHeight)
                                            .then(if (index == 0) Modifier.focusRequester(firstItemFocus) else Modifier)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (on) Color(0xCC38E4FF) else Color.Transparent)
                                            .clickable {
                                                cascadeIndex = index
                                                activateItem(item)
                                            }
                                            .onFocusChanged {
                                                if (it.isFocused) cascadeIndex = index
                                            }
                                            .focusOutline(16.dp)
                                            .onPreviewKeyEvent { event ->
                                                if (event.key != Key.ButtonY || item.game == null) return@onPreviewKeyEvent false
                                                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                                    onOpenGameDetails(item.game)
                                                }
                                                true
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AeroItemIcon(item.game, item.system, item.app, item.title, gameArtwork, consoleArtwork, on)
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(item.title, style = sans(if (on) 15f else 13f, 800, if (on) Color(0xFF04203A) else Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (on) Text(item.meta, style = sans(11f, 600, Color(0xFF04203A)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = submenuOpen,
                                modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp),
                                enter = if (reduceEffects) fadeIn(tween(0)) else slideInHorizontally(tween(280)) { it / 3 } + fadeIn(),
                                exit = if (reduceEffects) fadeOut(tween(0)) else slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(),
                            ) {
                                when {
                                    openedAeroSettings != null -> {
                                        Column(
                                            Modifier.fillMaxSize()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(Color(0xCC0C2348))
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                                                .padding(12.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    if (openedAeroSettings == "DOWNLOADS") "Downloads" else openedAeroSettings.orEmpty().lowercase().replaceFirstChar { it.uppercase() },
                                                    style = riftTitle(18f, 800, Color.White),
                                                    modifier = Modifier.weight(1f),
                                                )
                                                DeckBtn("Back", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { closeSubmenu() }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Box(Modifier.weight(1f).fillMaxWidth().focusRequester(submenuFocus)) {
                                                if (settingsHost != null) settingsHost(openedAeroSettings!!)
                                                else Text("Settings are unavailable.", style = sans(13f, 600, Color(0xFFB9D4EA)))
                                            }
                                        }
                                    }
                                    openedAeroConsole != null -> {
                                        Column(
                                            Modifier.fillMaxSize()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(Color(0xCC0C2348))
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                                                .padding(12.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(openedAeroConsole?.label ?: "", style = riftTitle(18f, 800, Color.White), modifier = Modifier.weight(1f))
                                                DeckBtn("Back", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { closeSubmenu() }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            LazyColumn(
                                                state = submenuListState,
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                itemsIndexed(shelfGames) { index, game ->
                                                    val on = index == submenuIndex
                                                    Row(
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .then(if (index == 0) Modifier.focusRequester(submenuFocus) else Modifier)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(if (on) Color(0xCC38E4FF) else Color(0x66304E78))
                                                            .clickable {
                                                                submenuIndex = index
                                                                onLaunchGame(game)
                                                            }
                                                            .onFocusChanged { if (it.isFocused) submenuIndex = index }
                                                            .focusOutline(14.dp)
                                                            .onPreviewKeyEvent { event ->
                                                                if (event.key != Key.ButtonY) return@onPreviewKeyEvent false
                                                                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                                                    onOpenGameDetails(game)
                                                                }
                                                                true
                                                            }
                                                            .padding(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        DeckArt(game, gameArtwork[game.id], Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(game.title, style = sans(13f, 800, if (on) Color(0xFF04203A) else Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    openedAeroGame != null || pane == FullLayoutPane.GAMES -> {
                                        val game = openedAeroGame ?: selected?.game
                                        AeroY2kGameDetails(
                                            game = game,
                                            metadata = game?.let { gameMetadata[it.id] },
                                            artworkPath = game?.let { gameArtwork[it.id] },
                                            onLaunchGame = onLaunchGame,
                                            modifier = Modifier.fillMaxSize().focusRequester(submenuFocus),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AeroXmbCategoryBar(
    pane: FullLayoutPane,
    expanded: Boolean,
    reduceEffects: Boolean,
    onPane: (FullLayoutPane) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(if (expanded) 78.dp else 56.dp)) {
        val itemWidth = if (expanded) 92.dp else 68.dp
        val selectedIndex = AERO_PANE_ORDER.indexOf(pane).coerceAtLeast(0)
        val anchor = maxWidth * 0.28f
        val target = anchor - itemWidth * selectedIndex - itemWidth / 2
        val offsetX by animateDpAsState(
            targetValue = target,
            animationSpec = tween(if (reduceEffects) 0 else 280),
            label = "xmbBar",
        )
        Row(
            Modifier.offset(x = offsetX).fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AERO_PANE_ORDER.forEach { category ->
                val label = category.name.lowercase().replaceFirstChar { it.uppercase() }
                Box(Modifier.width(itemWidth), contentAlignment = Alignment.Center) {
                    AeroIcon(label, category, pane == category, pane == category, expanded || pane == category) {
                        onPane(category)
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
private fun DeckNav(num: String, label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        modifier.fillMaxWidth()
            .clip(ChamferShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.20f) else Color.Transparent)
            .border(1.dp, if (active) accent else Color(0x3300F0FF), ChamferShape(6.dp))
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
private fun DeckArt(game: GameEntry, path: String?, modifier: Modifier, logoPath: String? = null, fill: Boolean = false) {
    val art = rememberArtworkBitmap(LocalContext.current, path, maxDim = 512)
    val logo = rememberArtworkBitmap(LocalContext.current, logoPath, maxDim = 384)
    val fitMode = if (fill) com.overclocked.launcher.data.ArtworkFitMode.FILL else com.overclocked.launcher.data.ArtworkFitMode.FIT
    Box(modifier.clip(ChamferShape(0.dp)).background(Color(0xFF1A2744)), contentAlignment = Alignment.Center) {
        if (art != null) ArtworkImage(
            bitmap = art,
            fit = com.overclocked.launcher.data.ArtworkFit(fitMode),
            modifier = Modifier.fillMaxSize(),
        )
        else Text(game.title.take(2).uppercase(), style = riftTitle(28f, 800, Color.White))
        if (logo != null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (art != null) 0.35f else 0f)))
            Image(
                bitmap = logo,
                contentDescription = game.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.fillMaxSize().then(if (fill) Modifier else Modifier.padding(10.dp)),
            )
        }
    }
}

private enum class CyberArtMode(val label: String, val aspect: Float) {
    BOX("Box", 0.67f),
    HERO("Hero", 16f / 9f),
    LOGO("Logo", 16f / 9f),
}

private fun cyberArtPath(
    game: GameEntry,
    mode: CyberArtMode,
    box: Map<String, String>,
    hero: Map<String, String>,
): String? = when (mode) {
    CyberArtMode.BOX -> box[game.id] ?: hero[game.id]
    CyberArtMode.HERO, CyberArtMode.LOGO -> hero[game.id] ?: box[game.id]
}

@Composable
private fun CyberArtModeRow(mode: CyberArtMode, onMode: (CyberArtMode) -> Unit) {
    val accent = LocalAccentColor.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("ART", style = mono(10f, 700, Color(0xFF00F0FF)))
        CyberArtMode.entries.forEach { option ->
            val on = option == mode
            Box(
                Modifier.clip(ChamferShape(6.dp))
                    .background(if (on) accent else Color.Transparent)
                    .border(1.dp, if (on) accent else Color(0x6600F0FF), ChamferShape(6.dp))
                    .clickable { onMode(option) }
                    .focusOutline(0.dp)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(option.label.uppercase(), style = mono(10f, 800, if (on) Color(0xFF07060F) else Color.White))
            }
        }
    }
}

@Composable
private fun DeckConsoleIcon(system: GameSystem, artworkPath: String?, modifier: Modifier) {
    val art = rememberArtworkBitmap(LocalContext.current, artworkPath, maxDim = 384)
    Box(modifier.clip(ChamferShape(6.dp)).background(Color(0xFF1A2744)), contentAlignment = Alignment.Center) {
        if (art != null) {
            ArtworkImage(
                bitmap = art,
                fit = com.overclocked.launcher.data.ArtworkFit(com.overclocked.launcher.data.ArtworkFitMode.FILL),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            PackIconImage(system = system, modifier = Modifier.fillMaxSize()) {
                Text(system.label.uppercase(), style = mono(11f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AeroIcon(
    label: String,
    pane: FullLayoutPane,
    active: Boolean,
    focused: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (active || focused) Color.White else Color.White.copy(alpha = 0.72f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).focusOutline(8.dp).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Canvas(Modifier.size(if (active || focused) 42.dp else 32.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.07f)
            val w = size.width
            val h = size.height
            when (pane) {
                FullLayoutPane.SETTINGS -> {
                    drawLine(tint, Offset(w * 0.22f, h * 0.32f), Offset(w * 0.78f, h * 0.32f), stroke.width)
                    drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), stroke.width)
                    drawLine(tint, Offset(w * 0.22f, h * 0.68f), Offset(w * 0.78f, h * 0.68f), stroke.width)
                    drawCircle(tint, w * 0.07f, Offset(w * 0.38f, h * 0.32f))
                    drawCircle(tint, w * 0.07f, Offset(w * 0.62f, h * 0.50f))
                    drawCircle(tint, w * 0.07f, Offset(w * 0.46f, h * 0.68f))
                }
                FullLayoutPane.APPS -> {
                    val cell = w * 0.22f
                    val gap = w * 0.12f
                    val origin = (w - cell * 2 - gap) / 2f
                    for (row in 0..1) for (col in 0..1) {
                        drawRoundRect(
                            tint,
                            topLeft = Offset(origin + col * (cell + gap), origin + row * (cell + gap)),
                            size = androidx.compose.ui.geometry.Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.25f),
                            style = stroke,
                        )
                    }
                }
                FullLayoutPane.CONSOLES -> {
                    drawRoundRect(tint, Offset(w * 0.22f, h * 0.28f), androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.16f), androidx.compose.ui.geometry.CornerRadius(4f), style = stroke)
                    drawRoundRect(tint, Offset(w * 0.18f, h * 0.48f), androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.16f), androidx.compose.ui.geometry.CornerRadius(4f), style = stroke)
                    drawRoundRect(tint, Offset(w * 0.14f, h * 0.68f), androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.16f), androidx.compose.ui.geometry.CornerRadius(4f), style = stroke)
                }
                FullLayoutPane.HOME -> {
                    val path = Path().apply {
                        moveTo(w * 0.18f, h * 0.48f)
                        lineTo(w * 0.50f, h * 0.20f)
                        lineTo(w * 0.82f, h * 0.48f)
                        lineTo(w * 0.82f, h * 0.80f)
                        lineTo(w * 0.18f, h * 0.80f)
                        close()
                    }
                    drawPath(path, tint, style = stroke)
                    drawRect(tint, Offset(w * 0.42f, h * 0.56f), androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.24f), style = stroke)
                }
                FullLayoutPane.GAMES -> {
                    drawCircle(tint, w * 0.30f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                    drawCircle(tint, w * 0.08f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                    drawLine(tint, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.34f), stroke.width)
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(label, style = sans(11f, if (active || focused) 800 else 700, tint))
        }
    }
}

@Composable
private fun AeroGamesList(
    games: List<GameEntry>,
    selected: GameEntry?,
    onSelect: (GameEntry) -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Text("Games · ${games.size}", style = sans(12f, 600, Color(0xFFB9D4EA))) }
        itemsIndexed(games) { index, game ->
            val on = selected?.id == game.id
            Text(
                game.title,
                style = sans(13f, if (on) 800 else 600, if (on) Color(0xFF04203A) else Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) Color(0xCC38E4FF) else Color.Transparent)
                    .clickable { onSelect(game) }
                    .onFocusChanged { if (it.isFocused) onSelect(game) }
                    .focusOutline(8.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun AeroY2kGameDetails(
    game: GameEntry?,
    metadata: com.overclocked.launcher.data.GameMetadata?,
    artworkPath: String?,
    onLaunchGame: (GameEntry) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC0C2348))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (game == null) {
            Text("Select a game", style = sans(14f, 700, Color(0xFFB9D4EA)))
            return@Column
        }
        DeckArt(game, artworkPath, Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)))
        Text(game.title, style = riftTitle(22f, 800, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(game.system.label, style = sans(12f, 600, Color(0xFFB9D4EA)))
        DeckBtn("Launch game", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { onLaunchGame(game) }
        Text(
            metadata?.description ?: "No description yet for this game.",
            style = sans(13f, 500, Color.White),
        )
        val videoUrl = metadata?.videoUrl
        if (videoUrl != null && !videoUrl.contains("youtube.com") && !videoUrl.contains("youtu.be")) {
            com.overclocked.launcher.ui.components.GamePreviewVideo(
                url = videoUrl,
                gameId = game.id,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)),
            )
        } else if (videoUrl != null) {
            Text("Trailer available from the game details video link.", style = sans(12f, 600, Color(0xFFB9D4EA)))
        } else {
            Text("No video yet for this game.", style = sans(12f, 600, Color(0xFFB9D4EA)))
        }
    }
}

@Composable
private fun AeroAppsGrid(
    apps: List<InstalledApp>,
    onLaunchApp: (InstalledApp) -> Unit,
    onSelectApp: (InstalledApp) -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    val sorted = apps.sortedBy { it.label.lowercase() }
    Column(modifier) {
        Text("Apps · ${sorted.size} installed", style = sans(12f, 600, Color(0xFFB9D4EA)))
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            itemsIndexed(sorted.chunked(6)) { rowIndex, rowApps ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowApps.forEachIndexed { col, app ->
                        Column(
                            Modifier.weight(1f)
                                .then(if (rowIndex == 0 && col == 0) Modifier.focusRequester(firstFocus) else Modifier)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x66304E78))
                                .clickable {
                                    onSelectApp(app)
                                    onLaunchApp(app)
                                }
                                .onFocusChanged { if (it.isFocused) onSelectApp(app) }
                                .focusOutline(14.dp)
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIconTile(app.label, app.icon, 40.dp, packageName = app.packageName)
                            Spacer(Modifier.height(4.dp))
                            Text(app.label, style = sans(10f, 700, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(6 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AeroSettingsCascade(
    themeLabel: String,
    opened: String?,
    onOpen: (String?) -> Unit,
    settingsHost: (@Composable (String) -> Unit)?,
    reduceEffects: Boolean,
    firstFocus: FocusRequester,
    onStatusRadioChanged: () -> Unit = {},
    modifier: Modifier,
) {
    BackHandler(enabled = opened != null) { onOpen(null) }
    val categories = listOf(
        "THEME" to "Theme",
        "DISPLAY" to "Display",
        "CONTROLS" to "Control",
        "SOUND" to "Sound",
        "LIBRARY" to "Library",
        "DOWNLOADS" to "Downloads",
        "SYSTEM" to "System",
    )
    if (opened == null) {
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("Settings · $themeLabel", style = sans(12f, 600, Color(0xFFB9D4EA))) }
            item {
                val context = LocalContext.current
                val prefs = remember { context.getSharedPreferences("rift_y2k", android.content.Context.MODE_PRIVATE) }
                var on by remember { mutableStateOf(prefs.getBoolean("status_radio", false)) }
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x66304E78))
                        .clickable {
                            on = !on
                            prefs.edit().putBoolean("status_radio", on).apply()
                            onStatusRadioChanged()
                        }
                        .focusOutline(16.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (on) "Status bar radio · On" else "Status bar radio · Off", style = sans(13f, 800, Color.White))
                }
            }
            itemsIndexed(categories) { index, (id, label) ->
                Row(
                    Modifier
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x66304E78))
                        .clickable { onOpen(id) }
                        .focusOutline(16.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AeroSettingsGlyph(id)
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = sans(13f, 800, Color.White))
                }
            }
        }
        return
    }
    AnimatedVisibility(
        visible = true,
        modifier = modifier,
        enter = if (reduceEffects) fadeIn(animationSpec = androidx.compose.animation.core.tween(0))
        else slideInVertically(animationSpec = androidx.compose.animation.core.tween(280)) { -it / 4 } + expandVertically() + fadeIn(),
        exit = fadeOut(),
    ) {
        Column(
            Modifier.fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xCC0C2348))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (opened == "DOWNLOADS") "Downloads" else categories.firstOrNull { it.first == opened }?.second ?: opened.orEmpty(),
                    style = riftTitle(18f, 800, Color.White),
                    modifier = Modifier.weight(1f),
                )
                DeckBtn("Back", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { onOpen(null) }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (settingsHost != null) settingsHost(opened)
                else Text("Settings are unavailable.", style = sans(13f, 600, Color(0xFFB9D4EA)))
            }
        }
    }
}

@Composable
private fun AeroConsoleCascade(
    consoles: List<GameSystem>,
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    consoleArtwork: Map<String, String>,
    opened: GameSystem?,
    onOpen: (GameSystem?) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    reduceEffects: Boolean,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    BackHandler(enabled = opened != null) { onOpen(null) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LazyColumn(
            modifier = Modifier.width(220.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Consoles · ${consoles.size} systems", style = sans(12f, 600, Color(0xFFB9D4EA))) }
            itemsIndexed(consoles) { index, system ->
                val on = opened == system
                Row(
                    Modifier
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) Color(0xCC38E4FF) else Color(0x66304E78))
                        .clickable { onOpen(system) }
                        .focusOutline(16.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DeckConsoleIcon(system, consoleArtwork[system.name], Modifier.size(36.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(system.label, style = sans(13f, 800, if (on) Color(0xFF04203A) else Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        AnimatedVisibility(
            visible = opened != null,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            enter = if (reduceEffects) fadeIn(animationSpec = androidx.compose.animation.core.tween(0))
            else slideInVertically(animationSpec = androidx.compose.animation.core.tween(280)) { -it / 4 } + expandVertically() + fadeIn(),
            exit = if (reduceEffects) fadeOut(animationSpec = androidx.compose.animation.core.tween(0))
            else shrinkVertically() + fadeOut(),
        ) {
            val system = opened
            val shelfGames = system?.let { sys -> games.filter { it.system == sys }.sortedBy { it.title.lowercase() } }.orEmpty()
            Column(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xCC0C2348))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(system?.label ?: "", style = riftTitle(20f, 800, Color.White), modifier = Modifier.weight(1f))
                    DeckBtn("Back", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { onOpen(null) }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    itemsIndexed(shelfGames.chunked(3)) { _, chunk ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            chunk.forEach { game ->
                                Column(
                                    Modifier.weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x66304E78))
                                        .clickable { onLaunchGame(game) }
                                        .onPreviewKeyEvent { event ->
                                            if (event.key != Key.ButtonY) return@onPreviewKeyEvent false
                                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                                                onOpenGameDetails(game)
                                            }
                                            true
                                        }
                                        .focusOutline(14.dp)
                                        .padding(8.dp),
                                ) {
                                    DeckArt(game, gameArtwork[game.id], Modifier.fillMaxWidth().aspectRatio(0.67f))
                                    Text(game.title, style = sans(11f, 700, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    DeckBtn("Game details", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) { onOpenGameDetails(game) }
                                }
                            }
                            repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AeroHomeGrid(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onSelectGame: (GameEntry) -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    var pinnedGames by remember { mutableStateOf(jumpBackInRanked.take(4)) }
    var pinnedArt by remember { mutableStateOf(listOfNotNull(jumpBackInGame)) }
    var widgets by remember { mutableStateOf(listOf("Clock", "Favorites")) }
    var picking by remember { mutableStateOf(false) }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Home · compact grid", style = sans(12f, 600, Color(0xFFB9D4EA)))
        val resume = jumpBackInGame
        Row(
            Modifier.fillMaxWidth()
                .focusRequester(firstFocus)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xCC38E4FF))
                .clickable { resume?.let(onLaunchGame) }
                .focusOutline(18.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (resume != null) {
                DeckArt(resume, gameArtwork[resume.id], Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("JUMP BACK IN", style = sans(10f, 800, Color(0xFF04203A)))
                    Text(resume.title, style = sans(14f, 800, Color(0xFF04203A)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(resume.system.label, style = sans(11f, 600, Color(0xFF04203A)))
                }
            } else {
                Text("No recent game", style = sans(13f, 700, Color(0xFF04203A)))
            }
        }
        Text("Pinned games", style = sans(11f, 700, Color(0xFFB9D4EA)))
        pinnedGames.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { game ->
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x66304E78))
                            .clickable { onSelectGame(game); onLaunchGame(game) }
                            .focusOutline(14.dp)
                            .padding(8.dp),
                    ) {
                        DeckArt(game, gameArtwork[game.id], Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(game.title, style = sans(11f, 700, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Pinned album art", style = sans(11f, 700, Color(0xFFB9D4EA)))
        pinnedArt.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { game ->
                    DeckArt(
                        game,
                        gameArtwork[game.id],
                        Modifier.weight(1f).aspectRatio(1.4f).clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenGameDetails(game) }
                            .focusOutline(14.dp),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Widgets", style = sans(11f, 700, Color(0xFFB9D4EA)))
        widgets.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { widget ->
                    Box(
                        Modifier.weight(1f).height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x66304E78))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            if (widget == "Favorites") "Favorites · $favoriteCount" else widget,
                            style = sans(13f, 800, Color.White),
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckBtn("Pin game", Color(0xFF38E4FF), Color(0xFF04203A), chamfer = false) { picking = true }
            DeckBtn("Pin album art", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) {
                val next = games.firstOrNull { it !in pinnedArt }
                if (next != null) pinnedArt = pinnedArt + next
            }
            DeckBtn("Add widget", Color.White.copy(alpha = 0.16f), Color.White, chamfer = false) {
                val next = listOf("Clock", "Favorites", "Battery", "Quick settings").firstOrNull { it !in widgets }
                if (next != null) widgets = widgets + next
            }
        }
        if (picking) {
            games.take(12).forEach { game ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x66304E78))
                        .clickable {
                            if (game !in pinnedGames) pinnedGames = pinnedGames + game
                            picking = false
                        }
                        .focusOutline(12.dp)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DeckArt(game, gameArtwork[game.id], Modifier.size(32.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(game.title, style = sans(12f, 700, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AeroSettingsGlyph(id: String) {
    Canvas(Modifier.size(22.dp)) {
        val tint = Color.White
        val stroke = Stroke(width = size.minDimension * 0.08f)
        val w = size.width
        val h = size.height
        when (id) {
            "THEME" -> {
                drawCircle(tint, w * 0.28f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, w * 0.10f, Offset(w * 0.50f, h * 0.50f))
            }
            "DISPLAY" -> {
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.22f), androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.46f), androidx.compose.ui.geometry.CornerRadius(3f), style = stroke)
                drawLine(tint, Offset(w * 0.34f, h * 0.78f), Offset(w * 0.66f, h * 0.78f), stroke.width)
            }
            "CONTROLS" -> {
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.34f), androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.36f), androidx.compose.ui.geometry.CornerRadius(8f), style = stroke)
                drawCircle(tint, w * 0.06f, Offset(w * 0.34f, h * 0.52f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.66f, h * 0.52f))
            }
            "SOUND" -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.40f), Offset(w * 0.38f, h * 0.40f), stroke.width)
                drawLine(tint, Offset(w * 0.38f, h * 0.40f), Offset(w * 0.38f, h * 0.62f), stroke.width)
                drawLine(tint, Offset(w * 0.22f, h * 0.62f), Offset(w * 0.38f, h * 0.62f), stroke.width)
                drawLine(tint, Offset(w * 0.38f, h * 0.40f), Offset(w * 0.58f, h * 0.26f), stroke.width)
                drawLine(tint, Offset(w * 0.38f, h * 0.62f), Offset(w * 0.58f, h * 0.76f), stroke.width)
                drawLine(tint, Offset(w * 0.58f, h * 0.26f), Offset(w * 0.58f, h * 0.76f), stroke.width)
            }
            "LIBRARY" -> {
                drawRoundRect(tint, Offset(w * 0.22f, h * 0.20f), androidx.compose.ui.geometry.Size(w * 0.18f, h * 0.60f), androidx.compose.ui.geometry.CornerRadius(2f), style = stroke)
                drawRoundRect(tint, Offset(w * 0.44f, h * 0.20f), androidx.compose.ui.geometry.Size(w * 0.18f, h * 0.60f), androidx.compose.ui.geometry.CornerRadius(2f), style = stroke)
                drawRoundRect(tint, Offset(w * 0.66f, h * 0.28f), androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.52f), androidx.compose.ui.geometry.CornerRadius(2f), style = stroke)
            }
            "DOWNLOADS" -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.62f), stroke.width)
                drawLine(tint, Offset(w * 0.34f, h * 0.48f), Offset(w * 0.50f, h * 0.64f), stroke.width)
                drawLine(tint, Offset(w * 0.66f, h * 0.48f), Offset(w * 0.50f, h * 0.64f), stroke.width)
                drawLine(tint, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.76f, h * 0.78f), stroke.width)
            }
            else -> {
                drawCircle(tint, w * 0.22f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, w * 0.08f, Offset(w * 0.50f, h * 0.50f), style = stroke)
            }
        }
    }
}

@Composable
private fun AeroItemIcon(
    game: GameEntry?,
    system: GameSystem?,
    app: InstalledApp?,
    title: String,
    gameArtwork: Map<String, String>,
    consoleArtwork: Map<String, String>,
    active: Boolean,
) {
    Box(
        Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
            .background(if (active) Color(0xFF04203A).copy(alpha = 0.18f) else Color(0x6638E4FF)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            game != null -> DeckArt(game, gameArtwork[game.id], Modifier.fillMaxSize())
            system != null -> DeckConsoleIcon(system, consoleArtwork[system.name], Modifier.fillMaxSize())
            app != null -> AppIconTile(app.label, app.icon, 26.dp, packageName = app.packageName)
            else -> Text(title.take(1).uppercase(), style = sans(10f, 800, Color.White))
        }
    }
}
