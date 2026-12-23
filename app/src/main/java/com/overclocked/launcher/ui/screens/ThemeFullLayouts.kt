package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.components.ArtworkImage
import com.overclocked.launcher.ui.components.formatPlaytime
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

@Composable
fun CyberdeckHome(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    batteryPercent: Int,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenGames: () -> Unit,
    onOpenConsoles: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val recent = (listOfNotNull(jumpBackInGame) + jumpBackInRanked).distinctBy { it.id }.take(4)
    val log = jumpBackInRanked.ifEmpty { games }.take(5)
    Row(modifier.fillMaxSize().background(Color(0xFF07060F)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.width(168.dp).fillMaxHeight()
                .border(1.dp, Color(0x6600F0FF), RoundedCornerShape(0.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("NAV_MATRIX", style = mono(10f, 800, Color(0xFF00F0FF), spacingEm = 0.12f))
            DeckNav("01", "HOME", true) {}
            DeckNav("02", "GAMES", false, onOpenGames)
            DeckNav("03", "CONSOLES", false, onOpenConsoles)
            DeckNav("04", "APPS", false, onOpenApps)
            DeckNav("05", "SETTINGS", false, onOpenSettings)
            Spacer(Modifier.weight(1f))
            Text("SYS_LOG", style = mono(10f, 700, Color(0xFF00F0FF)))
            Text("[ok] library mounted", style = mono(10f, 600, Color(0xFF9AA3C7)))
            Text("[ok] ${games.size} files indexed", style = mono(10f, 600, Color(0xFF9AA3C7)))
            Text("[ok] theme: night wire", style = mono(10f, 600, Color(0xFF9AA3C7)))
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("RIFT//DECK   root@rift:~$ home --deck", style = mono(12f, 800, Color(0xFFFFE14A)))
            DeckPanel(Modifier.weight(1.15f).fillMaxWidth()) {
                val game = jumpBackInGame
                Text("./dock/resume.sh · TARGET_LOCK", style = mono(10f, 700, Color(0xFF00F0FF)))
                Spacer(Modifier.height(8.dp))
                if (game == null) {
                    Text("No resume target.", style = sans(14f, 600, Color(0xFF9AA3C7)))
                } else {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        DeckArt(game, gameArtwork[game.id], Modifier.width(120.dp).fillMaxHeight())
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
                            DeckArt(game, gameArtwork[game.id], Modifier.weight(1f).fillMaxWidth())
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
fun AeroXmbHome(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    batteryPercent: Int,
    clockText: String,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenGames: () -> Unit,
    onOpenConsoles: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = buildList {
        jumpBackInGame?.let { add("Jump back in: ${it.title}" to it) }
        jumpBackInRanked.take(4).forEach { add(it.title to it) }
        add("Favorites" to null)
        add("Clock and battery" to null)
        add("Quick settings" to null)
    }
    var selected by remember { mutableIntStateOf(0) }
    val current = items.getOrNull(selected)
    val game = current?.second ?: jumpBackInGame
    Column(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0A2A58), Color(0xFF08162E), Color(0xFF06101F)))
        ).padding(18.dp)
    ) {
        Text("Rift Aero", style = sans(18f, 800, Color.White))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AeroIcon("Home", true) {}
            AeroIcon("Games", false, onOpenGames)
            AeroIcon("Consoles", false, onOpenConsoles)
            AeroIcon("Apps", false, onOpenApps)
            AeroIcon("Settings", false, onOpenSettings)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Home · widgets as a cascade", style = sans(12f, 600, Color(0xFFB9D4EA)))
                items.forEachIndexed { index, (label, entry) ->
                    val on = index == selected
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) Color(0xCC38E4FF) else Color(0x66304E78))
                            .border(1.dp, Color.White.copy(alpha = if (on) 0.55f else 0.18f), RoundedCornerShape(999.dp))
                            .clickable {
                                selected = index
                                if (entry != null && on) onLaunchGame(entry)
                            }
                            .focusOutline(999.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = sans(14f, 800, if (on) Color(0xFF04203A) else Color.White), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val meta = when {
                            entry != null -> entry.system.label
                            label.startsWith("Clock") -> "$clockText  $batteryPercent%"
                            else -> ""
                        }
                        Text(meta, style = sans(12f, 600, if (on) Color(0xFF04203A) else Color(0xFFB9D4EA)))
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
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF12325C))) {
                    if (game != null) DeckArt(game, gameArtwork[game.id], Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(10.dp))
                Text("JUMP BACK IN", style = mono(10f, 700, Color(0xFFB9D4EA), spacingEm = 0.12f))
                Text(game?.title ?: "No game yet", style = riftTitle(22f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (game != null) {
                    val pt = playtime["game:${game.id}"]
                    Text("${game.system.label} · ${formatPlaytime(pt?.totalMinutes ?: 0)} played", style = sans(12f, 600, Color(0xFFB9D4EA)))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeckBtn("Play", Color(0xFF38E4FF), Color(0xFF04203A)) { onLaunchGame(game) }
                        DeckBtn("Game details", Color.White.copy(alpha = 0.16f), Color.White) { onOpenGameDetails(game) }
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
    var selected by remember { mutableIntStateOf(0) }
    val game = games.getOrNull(selected)
    Column(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0A2A58), Color(0xFF08162E)))
        ).padding(18.dp)
    ) {
        Text("Rift Aero", style = sans(18f, 800, Color.White))
        Spacer(Modifier.height(8.dp))
        Text("Games · ${games.size} games · A to Z", style = sans(12f, 600, Color(0xFFB9D4EA)))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                games.forEachIndexed { index, entry ->
                    val on = index == selected
                    val pt = playtime["game:${entry.id}"]
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) Color(0xCC38E4FF) else Color(0x66304E78))
                            .clickable {
                                selected = index
                                if (on) onLaunchGame(entry)
                            }
                            .focusOutline(999.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(entry.title, style = sans(14f, 800, if (on) Color(0xFF04203A) else Color.White), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${entry.system.label} · ${formatPlaytime(pt?.totalMinutes ?: 0)}", style = sans(12f, 600, if (on) Color(0xFF04203A) else Color(0xFFB9D4EA)))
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
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF12325C))) {
                    if (game != null) DeckArt(game, gameArtwork[game.id], Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(10.dp))
                Text("SELECTED GAME", style = mono(10f, 700, Color(0xFFB9D4EA), spacingEm = 0.12f))
                Text(game?.title ?: "", style = riftTitle(22f, 800, Color.White), maxLines = 1)
                if (game != null) {
                    val pt = playtime["game:${game.id}"]
                    Text("${game.system.label} · ${formatPlaytime(pt?.totalMinutes ?: 0)} played", style = sans(12f, 600, Color(0xFFB9D4EA)))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeckBtn("Play", Color(0xFF38E4FF), Color(0xFF04203A)) { onLaunchGame(game) }
                        DeckBtn("Game details", Color.White.copy(alpha = 0.16f), Color.White) { onOpenGameDetails(game) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckNav(num: String, label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (active) Color(0x33FFE14A) else Color.Transparent)
            .border(1.dp, if (active) Color(0xFFFFE14A) else Color(0x3300F0FF))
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
        modifier.border(1.dp, Color(0x6600F0FF)).background(Color(0xEE121026)).padding(12.dp),
        content = content,
    )
}

@Composable
private fun DeckBtn(label: String, fill: Color, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier.background(fill).border(1.dp, ink.copy(alpha = 0.5f)).clickable(onClick = onClick).focusOutline(0.dp)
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
private fun AeroIcon(label: String, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).focusOutline(16.dp)) {
        Box(
            Modifier.size(if (active) 58.dp else 48.dp).clip(RoundedCornerShape(16.dp))
                .background(if (active) Color(0xFF38E4FF) else Color(0x66304E78))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(label.take(1), style = sans(16f, 800, if (active) Color(0xFF04203A) else Color.White)) }
        Spacer(Modifier.height(4.dp))
        Text(label, style = sans(11f, 700, Color.White))
    }
}
