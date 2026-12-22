package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.DualHero
import com.overclocked.launcher.data.DualScene
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.ui.components.consoleFieldColors
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 0.6.0 dual screen: companion panels for the 0.5.9 Home / Console / Playlist / Shelf Shift views,
// following the approved "Rift 0.6.0 dual-screen concept" mockup.

internal val NvBg = Color(0xFF0E0E13)
internal val NvGlass = Color(0x0FFFFFFF)
internal val NvLine = Color(0x1CFFFFFF)
internal val NvInk = Color(0xFFF3F3F6)
internal val NvMuted = Color(0xFFA6A8B3)
internal val NvFaint = Color(0xFF6F7280)
/** Rift Resume purple (approved). */
internal val NvResume = Color(0xFFC26FD4)
/** Hard tier purple (approved). */
internal val NvHard = Color(0xFF9B7EDE)

internal fun nvPlaytime(mins: Int): String = when {
    mins <= 0 -> "None yet"
    mins < 60 -> mins.toString() + "m"
    else -> (mins / 60).toString() + "h " + (mins % 60).toString() + "m"
}

internal fun nvLastPlayed(ms: Long): String {
    if (ms <= 0) return "Never"
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Today"
        days == 1 -> "Yesterday"
        days < 30 -> "$days days ago"
        else -> java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date(ms))
    }
}

internal fun nvRating(r: Double?): String? = r?.takeIf { it > 0.0 }?.let {
    val v = if (it > 10.0) it / 10.0 else it
    String.format(java.util.Locale.US, "%.1f", v) + " ★"
}

/** Live recommended-driver label for a console, same source as the console rail chips. */
@Composable
internal fun rememberDualDriverLabel(system: GameSystem): String {
    val context = LocalContext.current
    val cache by DownloadsHub.drivers(context).collectAsState(initial = null)
    var gpu by remember { mutableStateOf<DetectedGpu?>(null) }
    LaunchedEffect(system) { gpu = withContext(Dispatchers.IO) { runCatching { GpuDetect.detect() }.getOrNull() } }
    val recs = remember(system) { DownloadsHub.recommendedDrivers(system) }
    if (recs.isEmpty()) return "None listed"
    return recs.take(2).joinToString(" · ") { rec ->
        val driver = DownloadsHub.driverById(cache?.drivers.orEmpty(), rec.driverId)
        DownloadsHub.recommendedDisplayName(rec, driver, gpu?.gen)
    }
}

@Composable
internal fun NvKicker(text: String, color: Color = LocalAccentColor.current) {
    Text(text.uppercase(), style = mono(10.5f, 700, color, spacingEm = 0.16f), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun NvPill(text: String, strong: Boolean = false, tint: Color? = null, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (strong) accent else NvGlass)
            .border(1.dp, if (strong) accent else NvLine, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, style = sans(12.5f, 700, tint ?: if (strong) Color.White else NvInk), maxLines = 1)
    }
}

@Composable
internal fun NvStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(NvGlass, RoundedCornerShape(10.dp))
            .border(1.dp, NvLine, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label.uppercase(), style = mono(9f, 700, NvFaint, spacingEm = 0.12f), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = sans(13f, 700, NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun NvCover(hero: DualHero, modifier: Modifier = Modifier, ratio: Float = 0.75f) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, hero.boxArtPath ?: hero.heroArtPath, maxDim = 384)
    Box(modifier.aspectRatio(ratio).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1B21))) {
        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(hero.title, style = sans(11f, 700, NvMuted), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center).padding(6.dp))
    }
}

/** Bottom rail shared by the new-view panels: focus and swap chips, as in the mockup. */
@Composable
internal fun NvBottomRail() {
    val context = LocalContext.current
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    val swapped by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        NvPill(if (focusBottom) "Focus: bottom" else "Focus: top") { DualScreenBus.toggleFocus() }
        NvPill(if (swapped) "Swapped" else "Swap screens") { com.overclocked.launcher.data.DualScreenPrefs.setSwapped(context, !swapped) }
    }
}

/** Hero panel for a focused game (Console Detail, Playlist Binder). */
@Composable
private fun NvGameHero(
    hero: DualHero,
    kicker: String,
    beaten: Boolean,
    rating: Double?,
    actions: @Composable () -> Unit,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, hero.heroArtPath ?: hero.boxArtPath, maxDim = 1280)
    val logo = rememberArtworkBitmap(context, hero.logoArtPath, maxDim = 640)
    Box(Modifier.fillMaxSize()) {
        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(NvBg.copy(alpha = 0.1f), NvBg.copy(alpha = 0.55f), NvBg.copy(alpha = 0.95f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 26.dp, vertical = 18.dp)) {
            NvKicker(kicker)
            Spacer(Modifier.height(6.dp))
            if (logo != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(logo, hero.title, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart, modifier = Modifier.height(64.dp).width(240.dp))
                    if (beaten) Text("  ★", style = riftTitle(26f, 800, accent))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(hero.title, style = riftTitle(30f, 800, NvInk), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (beaten) Text("  ★", style = riftTitle(26f, 800, accent))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                NvHeroStat(hero.platform, "Platform")
                NvHeroStat(nvPlaytime(hero.playtimeMinutes), "Playtime")
                NvHeroStat(nvLastPlayed(hero.lastPlayedEpochMs), "Last played")
                nvRating(rating)?.let { NvHeroStat(it, "Rating") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
    }
}

@Composable
private fun NvHeroStat(value: String, label: String) {
    Column {
        Text(value, style = sans(15f, 700, NvInk), maxLines = 1)
        Text(label.uppercase(), style = mono(9f, 700, NvFaint, spacingEm = 0.12f))
    }
}

/** Console Picker companion: live console preview with quick actions. */
@Composable
fun DualConsolePickerPanel(scene: DualScene.ConsolePicker) {
    val (c1, c2) = consoleFieldColors(scene.system)
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, scene.artworkPath, maxDim = 900)
    val driver = rememberDualDriverLabel(scene.system)
    Column(Modifier.fillMaxSize().background(NvBg)) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(
                Modifier.width(200.dp).fillMaxHeight().background(Brush.linearGradient(listOf(c1, c2))),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(scene.shortName, style = riftTitle(44f, 800, Color.White.copy(alpha = 0.9f)), maxLines = 1)
            }
            Column(Modifier.weight(1f).padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    NvKicker("Console preview")
                    Text(scene.name, style = riftTitle(28f, 800, NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(scene.lastPlayedText, style = sans(12f, 600, NvMuted), maxLines = 1)
                }
                if (scene.samples.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        scene.samples.take(4).forEach { NvCover(it, Modifier.weight(1f)) }
                        repeat(4 - scene.samples.take(4).size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NvStat("Driver", driver, Modifier.weight(1f))
                    NvStat("Emulator", scene.emulatorLabel, Modifier.weight(1f))
                    NvStat("Games", scene.gamesCount.toString(), Modifier.weight(1f))
                    NvStat("Playtime", nvPlaytime(scene.playtimeMinutes), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NvPill("A · Open " + scene.name, strong = true) { scene.onOpen() }
                    NvPill("Y · Options") { scene.onOptions() }
                }
            }
        }
        NvBottomRail()
    }
}

/** Console Detail companion: focused game hero + actions, plus the Console Setup and Driver rail. */
@Composable
fun DualConsoleDetailPanel(scene: DualScene.ConsoleDetail) {
    val driver = rememberDualDriverLabel(scene.system)
    val hero = scene.focused
    Column(Modifier.fillMaxSize().background(NvBg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (hero != null) {
                NvGameHero(hero, scene.name + " · " + scene.emulatorLabel, beaten = scene.focusedBeaten && scene.focused?.id == hero.id, rating = null) {
                    NvPill("▶ Play", strong = true) { scene.onPlay(hero.id) }
                    NvPill("Shelf Shift") { scene.onShelfShift(hero.id) }
                    NvPill(if (scene.focusedBeaten && scene.focused?.id == hero.id) "★ Beaten" else "★ Mark as beaten") { scene.onToggleBeaten(hero.id) }
                    NvPill("Hide") { scene.onHide(hero.id) }
                }
            } else {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    NvKicker(scene.name)
                    Text("No game focused", style = sans(14f, 600, NvMuted))
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color(0x06FFFFFF)).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NvKicker("Console setup · moved from top rail")
                Text("Y · Options", style = mono(10f, 700, NvFaint))
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NvSetupCell("GPU driver", driver, Modifier.weight(1f)) { scene.onSetup() }
                NvSetupCell("Emulator", scene.emulatorLabel, Modifier.weight(1f)) { scene.onSetup() }
                NvSetupCell(scene.profileLabel, scene.profileValue, Modifier.weight(1f)) { scene.onSetup() }
                NvSetupCell("Folders", scene.foldersLabel, Modifier.weight(1f)) { scene.onSetup() }
            }
        }
        NvBottomRail()
    }
}

@Composable
private fun NvSetupCell(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NvGlass)
            .border(1.dp, NvLine, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), style = mono(9f, 700, NvFaint, spacingEm = 0.12f), maxLines = 1)
            Text(value, style = sans(12.5f, 700, NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", style = sans(16f, 700, NvFaint))
    }
}

/** Playlist Rack companion: live contents of whichever cover is focused on the top screen. */
@Composable
fun DualPlaylistRackPanel(scene: DualScene.PlaylistRack) {
    val accent = LocalAccentColor.current
    val tint = Color(scene.tint.toULong())
    var picked by remember(scene.key) { mutableStateOf(scene.featureId) }
    val current = scene.games.firstOrNull { it.id == picked } ?: scene.games.firstOrNull()
    val isNew = scene.kind == "new"
    val isSurprise = scene.kind == "surprise"
    Box(Modifier.fillMaxSize().background(NvBg)) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = 0.28f), Color.Transparent), radius = 900f)))
        Column(Modifier.fillMaxSize().padding(top = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    NvKicker(if (isNew) "Playlist Rack · New playlist" else "Playlist Rack · Inside " + scene.title)
                    Text(if (isNew) "Add new playlist" else scene.title, style = riftTitle(28f, 800, NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            isNew -> scene.description
                            isSurprise -> scene.description + " · " + scene.games.size + (if (scene.games.size == 1) " game" else " games") + " to pick from"
                            else -> scene.description + " · " + scene.games.size + (if (scene.games.size == 1) " game" else " games")
                        },
                        style = sans(12f, 600, NvMuted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isNew && !isSurprise && current != null) NvPill("▶ Play " + current.title, strong = true) { scene.onPlay(current.id) }
                    if (isSurprise || isNew) NvPill(scene.openLabel, strong = true) { scene.onOpen() }
                    else NvPill(scene.openLabel) { scene.onOpen() }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (isNew) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(NvGlass)
                            .border(1.dp, NvLine, RoundedCornerShape(16.dp))
                            .clickable { scene.onOpen() }
                            .padding(horizontal = 26.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(54.dp).clip(RoundedCornerShape(999.dp)).background(accent.copy(alpha = 0.18f)).border(1.dp, accent, RoundedCornerShape(999.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+", style = riftTitle(30f, 700, accent))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Create a new playlist", style = riftTitle(22f, 800, NvInk), maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Group games from any system into your own playlist. Press A or tap here to name it, then add games from a game's detail menu.",
                            style = sans(12.5f, 600, NvMuted),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            } else if (scene.games.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nothing here yet", style = sans(15f, 700, NvInk))
                        Spacer(Modifier.height(4.dp))
                        Text("Games you add to " + scene.title + " will show up here", style = sans(12f, 600, NvMuted))
                    }
                }
            } else {
                // Summary line: total playtime across the contents.
                val totalMins = scene.games.sumOf { it.playtimeMinutes }
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NvStat("Games", scene.games.size.toString(), Modifier.weight(1f))
                    NvStat("Playtime", nvPlaytime(totalMins), Modifier.weight(1f))
                    NvStat(
                        if (isSurprise) "Pick" else "Selected",
                        current?.title ?: "None",
                        Modifier.weight(2f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(104.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItemsIndexed(scene.games, key = { _, g -> g.id }) { i, g ->
                        val sel = !isSurprise && g.id == current?.id
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(NvGlass)
                                .border(if (sel) 2.dp else 1.dp, if (sel) accent else NvLine, RoundedCornerShape(12.dp))
                                .clickable { picked = g.id }
                        ) {
                            NvCover(g, Modifier.fillMaxWidth(), ratio = 0.78f)
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                Text(String.format(java.util.Locale.US, "%02d", i + 1), style = mono(9.5f, 700, NvFaint))
                                Text(g.title, style = sans(12f, 700, NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            NvBottomRail()
        }
    }
}

/** Playlist Binder companion: the focused game's full detail, one step further than the rack contents. */
@Composable
fun DualPlaylistBinderPanel(scene: DualScene.PlaylistBinder) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val hero = scene.focused
    Column(Modifier.fillMaxSize().background(NvBg)) {
        if (hero == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NvKicker(scene.title)
                    Text("Nothing here yet", style = sans(14f, 600, NvMuted))
                }
            }
        } else {
            val art = rememberArtworkBitmap(context, hero.heroArtPath ?: hero.boxArtPath, maxDim = 1280)
            val cover = rememberArtworkBitmap(context, hero.boxArtPath ?: hero.heroArtPath, maxDim = 512)
            val logo = rememberArtworkBitmap(context, hero.logoArtPath, maxDim = 640)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(NvBg.copy(alpha = 0.25f), NvBg.copy(alpha = 0.7f), NvBg.copy(alpha = 0.97f)))))
                Row(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.Bottom) {
                    if (cover != null) {
                        Image(
                            cover, hero.title, contentScale = ContentScale.Crop,
                            modifier = Modifier.width(118.dp).aspectRatio(0.72f).clip(RoundedCornerShape(12.dp)).border(1.dp, NvLine, RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.width(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        NvKicker(scene.title + " · Game detail")
                        Spacer(Modifier.height(6.dp))
                        if (logo != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(logo, hero.title, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart, modifier = Modifier.height(54.dp).width(220.dp))
                                if (scene.beaten) Text("  ★", style = riftTitle(24f, 800, accent))
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(hero.title, style = riftTitle(28f, 800, NvInk), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (scene.beaten) Text("  ★", style = riftTitle(24f, 800, accent))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            NvHeroStat(hero.platform, "Platform")
                            NvHeroStat(nvPlaytime(hero.playtimeMinutes), "Playtime")
                            NvHeroStat(nvLastPlayed(hero.lastPlayedEpochMs), "Last played")
                            nvRating(scene.rating)?.let { NvHeroStat(it, "Rating") }
                            hero.achievementPercent?.let { NvHeroStat("$it%", "Achievements") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NvManageCell(NvManage("▶ Play", "Launch " + hero.title, null, true) { scene.onPlay(hero.id) }, Modifier.weight(1f))
                            NvManageCell(
                                NvManage(
                                    if (scene.beaten) "★ Beaten" else "★ Mark as beaten",
                                    if (scene.beaten) "Beaten · star beside title" else "Not beaten yet",
                                    null, false,
                                ) { scene.onToggleBeaten(hero.id) },
                                Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NvManageCell(NvManage("Hide game", "Remove from shelves", null, false) { scene.onHide(hero.id) }, Modifier.weight(1f))
                            NvManageCell(
                                NvManage("Milestones", scene.milestoneLine ?: (nvPlaytime(hero.playtimeMinutes) + " played"), NvHard, false) { scene.onShelfShift(hero.id) },
                                Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NvManageCell(
                                NvManage(
                                    "Achievements",
                                    hero.achievementPercent?.let { "$it% complete · open game details" } ?: "Open game details",
                                    null, false,
                                ) { scene.onShelfShift(hero.id) },
                                Modifier.weight(1f),
                            )
                            NvManageCell(NvManage("Shelf Shift", "Game options and details", null, false) { scene.onShelfShift(hero.id) }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        NvBottomRail()
    }
}

/** Shelf Shift V2 companion: the Y manage layer at thumb reach. */
@Composable
fun DualShelfShiftPanel(scene: DualScene.ShelfShiftDetail) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val g = scene.game
    val art = rememberArtworkBitmap(context, g.boxArtPath ?: g.heroArtPath, maxDim = 900)
    Column(Modifier.fillMaxSize().background(NvBg)) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(0.34f).fillMaxHeight().background(Color(0xFF1C1B21))) {
                if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, NvBg.copy(alpha = 0.9f)))))
                Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, style = riftTitle(20f, 800, NvInk), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (scene.beaten) Text(" ★", style = riftTitle(18f, 800, accent))
                    }
                    Text(
                        g.platform + " · " + nvPlaytime(g.playtimeMinutes) + " · " + (if (scene.beaten) "Beaten" else "Playing"),
                        style = sans(11.5f, 600, Color(0xFFE6E6EC)), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 16.dp)) {
                NvKicker("Y · Manage")
                Spacer(Modifier.height(10.dp))
                val hideLabel = if (scene.hidden) "Unhide game" else "Hide"
                val rows = listOf(
                    NvManage("▶ Play", "Launch " + scene.emulatorLabel, null, true, scene.onPlay),
                    NvManage("▶ Resume", if (scene.resumable) "Rift Resume · last session" else "No session to resume", NvResume, false) { scene.onPlay() },
                    NvManage(if (scene.beaten) "★ Beaten" else "★ Mark as beaten", if (scene.beaten) "Beaten · star beside title" else "Not beaten yet", null, false, scene.onToggleBeaten),
                    NvManage(hideLabel, if (scene.hidden) "Hidden · restore to shelves" else "Remove from shelves", null, false, scene.onHide),
                    NvManage("Achievements", "Open game details", null, false, scene.onDetails),
                    NvManage("Milestones", scene.milestoneLine ?: (nvPlaytime(g.playtimeMinutes) + " played"), NvHard, false, scene.onDetails),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { m -> NvManageCell(m, Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        NvBottomRail()
    }
}

private class NvManage(val title: String, val sub: String, val tint: Color?, val strong: Boolean, val onClick: () -> Unit)

@Composable
private fun NvManageCell(m: NvManage, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (m.strong) accent.copy(alpha = 0.18f) else NvGlass)
            .border(1.dp, if (m.strong) accent else NvLine, RoundedCornerShape(10.dp))
            .clickable(onClick = m.onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(m.title, style = sans(14f, 700, m.tint ?: NvInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.sub, style = sans(11f, 600, NvMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", style = sans(16f, 700, NvFaint))
    }
}
