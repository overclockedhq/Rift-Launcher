package com.overclocked.launcher.ui.dual

import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.overclocked.launcher.controlcenter.ControlCenterController
import com.overclocked.launcher.controlcenter.ControlCenterPanel
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DualBottomMode
import com.overclocked.launcher.data.DualHero
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.DualScreenPrefs
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// 0.6.0 dual screen, part 2: the bottom screen is never blank.
// Font system C: Space Grotesk titles (riftTitle), Plus Jakarta Sans body (sans), JetBrains Mono numbers / labels (mono).

private val XBg = Color(0xFF121116)
private val XCard = Color(0xFF1C1B21)
private val XLine = Color(0xFF2E2C38)
private val XInk = Color(0xFFF4F2F7)
private val XMuted = Color(0xFFA7A3B5)
private val XFaint = Color(0xFF6E6A80)

/** Idle bottom: the hover hero while browsing games, else the chosen bottom screen. */
@Composable
fun DualIdleSecondary() {
    val hover by DualScreenBus.hover.collectAsState()
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    val mode by DualScreenPrefs.bottomMode.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { DualScreenPrefs.init(context) }
    val h = hover
    Box(Modifier.fillMaxSize().background(XBg)) {
        if (h != null && !focusBottom && mode != DualBottomMode.HOME) {
            Column(Modifier.fillMaxSize()) {
                DualHeroView(h, Modifier.weight(1f).fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                DualQuickRail(h)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (mode) {
                        DualBottomMode.CONTROL -> DualControlPanelEmbed()
                        DualBottomMode.APPS -> DualAppsGrid()
                        DualBottomMode.HOME -> DualHomeShelf()
                    }
                }
                Spacer(Modifier.height(10.dp))
                DualQuickRail(null)
            }
        }
    }
}

/** Hover hero: artwork, logo (or title), platform and quick stats. Director mode frames it as a running preview. */
@Composable
fun DualHeroView(hero: DualHero, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val director by DualScreenPrefs.director.collectAsState()
    val art = rememberArtworkBitmap(context, hero.heroArtPath ?: hero.boxArtPath, maxDim = 1280)
    val logo = rememberArtworkBitmap(context, hero.logoArtPath, maxDim = 640)
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(XCard)) {
        if (director) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxHeight(0.78f).aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .background(XCard)
                ) {
                    if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Row(
                        Modifier.align(Alignment.TopStart).padding(10.dp)
                            .background(Color(0xCC121116), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                        Spacer(Modifier.width(6.dp))
                        Text("PREVIEW", style = mono(10f, 700, XInk, spacingEm = 0.12f))
                    }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                    Text(hero.title, style = riftTitle(22f, 700, XInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(hero.platform.uppercase(), style = mono(10.5f, 700, accent, spacingEm = 0.12f))
                }
            }
            return@Box
        }
        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, XBg.copy(alpha = 0.94f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(26.dp)) {
            Text(
                hero.platform.uppercase(),
                style = mono(10.5f, 700, accent, spacingEm = 0.12f),
                modifier = Modifier.background(Color(0xCC121116), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.height(10.dp))
            if (logo != null) {
                Image(logo, hero.title, contentScale = ContentScale.Fit, modifier = Modifier.height(96.dp).width(320.dp), alignment = Alignment.BottomStart)
            } else {
                Text(hero.title, style = riftTitle(34f, 700, XInk), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                HeroStat(playtimeLabel(hero.playtimeMinutes), "PLAYTIME")
                HeroStat(lastPlayedLabel(hero.lastPlayedEpochMs), "LAST PLAYED")
                hero.achievementPercent?.let { HeroStat("$it%", "ACHIEVEMENTS") }
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(value, style = mono(20f, 700, XInk))
        Text(label, style = mono(9.5f, 700, XFaint, spacingEm = 0.12f))
    }
}

private fun playtimeLabel(mins: Int): String = when {
    mins <= 0 -> "None yet"
    mins < 60 -> mins.toString() + "m"
    else -> (mins / 60).toString() + "h " + (mins % 60).toString() + "m"
}

private fun lastPlayedLabel(ms: Long): String {
    if (ms <= 0) return "Never"
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Today"
        days == 1 -> "Yesterday"
        days < 30 -> "$days days ago"
        else -> java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date(ms))
    }
}

/** Adaptive quick-actions rail: a focused game gets Play; other views get the bottom screen chooser. */
@Composable
fun DualQuickRail(hero: DualHero?) {
    val context = LocalContext.current
    val mode by DualScreenPrefs.bottomMode.collectAsState()
    val swapped by DualScreenPrefs.swapped.collectAsState()
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hero != null) {
            RailChip("Play", strong = true) { DualScreenBus.launchGame?.invoke(hero.id) }
            hero.achievementPercent?.let { RailChip("Achievements $it%") {} }
        } else {
            Text("BOTTOM", style = mono(10f, 700, XFaint, spacingEm = 0.12f))
            DualBottomMode.entries.forEach { m ->
                RailChip(m.label, selected = m == mode) { DualScreenPrefs.setBottomMode(context, m) }
            }
        }
        Spacer(Modifier.weight(1f))
        RailChip(if (focusBottom) "Focus: bottom" else "Focus: top") { DualScreenBus.toggleFocus() }
        RailChip(if (swapped) "Swapped" else "Swap screens", selected = swapped) { DualScreenPrefs.setSwapped(context, !swapped) }
    }
}

@Composable
private fun RailChip(text: String, selected: Boolean = false, strong: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        strong -> accent
        selected -> accent.copy(alpha = 0.22f)
        else -> XCard
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, if (focused || selected) accent else XLine, RoundedCornerShape(999.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(text, style = mono(11f, 700, if (strong) XBg else XInk, spacingEm = 0.06f))
    }
}

/** The control center panel, embedded on the bottom screen with its own controller. */
@Composable
fun DualControlPanelEmbed() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { ControlCenterController(context.applicationContext, scope, {}, {}) }
    DisposableEffect(controller) {
        controller.start()
        onDispose { }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.overclocked.launcher.ui.components.LocalControllerType provides controller.controllerType
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // The embedded panel never draws its own status pill: the dual-screen status bar
            // setting decides which one physical screen shows Rift's status bar.
            ControlCenterPanel(controller.ui, controller, Modifier, drawHandle = false, showStatusPill = false)
        }
    }
}

private class DualApp(val label: String, val pkg: String, val icon: ImageBitmap?)

/** App drawer on the bottom screen: every launchable app, tap to open. */
@Composable
fun DualAppsGrid() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<DualApp>>(emptyList()) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            runCatching {
                pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                    .filter { it.activityInfo.packageName != context.packageName }
                    .distinctBy { it.activityInfo.packageName }
                    .map { ri ->
                        DualApp(
                            ri.loadLabel(pm).toString(),
                            ri.activityInfo.packageName,
                            runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
                        )
                    }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }
    }
    val accent = LocalAccentColor.current
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Text("APPS", style = mono(11f, 700, accent, spacingEm = 0.12f))
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(apps.size, key = { apps[it].pkg }) { i ->
                val app = apps[i]
                var focused by remember { mutableStateOf(false) }
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(XCard)
                        .border(if (focused) 2.dp else 1.dp, if (focused) accent else XLine, RoundedCornerShape(14.dp))
                        .onFocusChanged { focused = it.isFocused }
                        .clickable {
                            context.packageManager.getLaunchIntentForPackage(app.pkg)?.let {
                                runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }
                        }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val icon = app.icon
                    if (icon != null) Image(icon, null, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(app.label, style = sans(12f, 600, XInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Home on the bottom screen: recently browsed games. Tap shows its hero on the top screen, tap again to play. */
@Composable
fun DualHomeShelf() {
    val recent by DualScreenBus.recent.collectAsState()
    val hover by DualScreenBus.hover.collectAsState()
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Text("HOME", style = mono(11f, 700, accent, spacingEm = 0.12f))
        Spacer(Modifier.height(10.dp))
        if (recent.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Browse your games on the top screen and they show up here", style = sans(14f, 500, XMuted))
            }
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(recent.size, key = { recent[it].id }) { i ->
                val g = recent[i]
                val art = rememberArtworkBitmap(context, g.boxArtPath ?: g.heroArtPath, maxDim = 384)
                val sel = hover?.id == g.id
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(XCard)
                        .border(if (sel) 2.dp else 1.dp, if (sel) accent else XLine, RoundedCornerShape(14.dp))
                        .onFocusChanged { if (it.isFocused) DualScreenBus.hover(g) }
                        .clickable {
                            if (sel) DualScreenBus.launchGame?.invoke(g.id) else DualScreenBus.hover(g)
                        }
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.5f).background(XBg)) {
                        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Column(Modifier.padding(10.dp)) {
                        Text(g.title, style = sans(13f, 700, XInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.platform.uppercase(), style = mono(9.5f, 700, XFaint, spacingEm = 0.1f))
                    }
                }
            }
        }
    }
}

/** Bottom screen achievements: a detail header for the selected badge and a 6-column grid. */
@Composable
fun DualAchievementsList(progress: RetroAchievements.RaGameProgress) {
    val accent = LocalAccentColor.current
    val list = remember(progress) {
        progress.achievements.sortedWith(compareByDescending<RetroAchievements.RaAchievement> { it.unlocked }.thenBy { it.displayOrder })
    }
    var sel by remember(progress.gameId) { mutableIntStateOf(0) }
    val cur = list.getOrNull(sel)
    fun rarity(x: RetroAchievements.RaAchievement): Int? =
        if (progress.numDistinctPlayers > 0) x.numAwarded * 100 / progress.numDistinctPlayers else null
    Column(Modifier.fillMaxSize()) {
        if (cur != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(XCard)
                    .border(1.dp, XLine, RoundedCornerShape(16.dp)).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AchBadge(cur, 64)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(cur.title, style = riftTitle(22f, 700, XInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(cur.description, style = sans(13.5f, 500, XMuted), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(18.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(cur.points.toString() + " pts", style = mono(16f, 700, accent))
                    rarity(cur)?.let { Text("$it% of players", style = mono(11f, 600, XMuted)) }
                    Text(if (cur.unlocked) "Unlocked" else "Not yet unlocked", style = mono(11f, 600, if (cur.unlocked) accent else XFaint))
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(list.size, key = { list[it].id }) { i ->
                val item = list[i]
                val on = i == sel
                val r = rarity(item)
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(XCard)
                        .border(if (on) 2.dp else 1.dp, if (on) accent else XLine, RoundedCornerShape(12.dp))
                        .onFocusChanged { if (it.isFocused) sel = i }
                        .clickable { sel = i }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AchBadge(item, 44)
                    Spacer(Modifier.height(6.dp))
                    Text(item.title, style = sans(12f, 700, if (item.unlocked) XInk else XMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.points.toString() + " pts" + (if (r != null) " · $r%" else ""), style = mono(10f, 600, XFaint))
                }
            }
        }
    }
}

@Composable
private fun AchBadge(ach: RetroAchievements.RaAchievement, sizeDp: Int) {
    val accent = LocalAccentColor.current
    if (ach.unlocked) {
        Box(
            Modifier.size(sizeDp.dp).clip(CircleShape).background(Brush.radialGradient(listOf(accent, accent.copy(alpha = 0.35f)))),
            contentAlignment = Alignment.Center,
        ) { Text(ach.points.toString(), style = mono(13f, 700, XBg)) }
    } else {
        Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(Color(0xFF3A3842)).border(1.dp, XLine, CircleShape))
    }
}

/** Wraps one screen: a tap gives it controller focus (touch works on both), an accent frame marks the active screen. */
@Composable
fun DualFocusFrame(isBottom: Boolean, modifier: Modifier = Modifier, observeTouches: Boolean = true, content: @Composable () -> Unit) {
    val accent = LocalAccentColor.current
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    val active by DualScreenBus.active.collectAsState()
    Box(
        // Touch loss fix: as a full-screen sibling drawn over the home content (main display),
        // this pointer observer was hit first and Compose does not pass unconsumed touches to
        // siblings behind it, so home, All apps and Settings stopped receiving touch. The main
        // display now observes taps on an ancestor instead (MainActivity), and skips this.
        modifier.fillMaxSize().then(if (!observeTouches) Modifier else Modifier.pointerInput(isBottom) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (DualScreenBus.active.value && e.changes.any { it.pressed }) DualScreenBus.setFocusBottom(isBottom)
                }
            }
        })
    ) {
        content()
        if (active && isBottom && focusBottom) {
            Box(Modifier.fillMaxSize().border(3.dp, accent.copy(alpha = 0.85f)))
        }
    }
}

/** Main-display layer: top-screen focus marker and, with Home on the bottom and focus there, the hero mirror. */
@Composable
fun DualMainLayer(onLaunch: (String) -> Unit, modifier: Modifier = Modifier) {
    val active by DualScreenBus.active.collectAsState()
    val sim by DualScreenBus.simulating.collectAsState()
    DisposableEffect(onLaunch) {
        DualScreenBus.launchGame = onLaunch
        onDispose { if (DualScreenBus.launchGame === onLaunch) DualScreenBus.launchGame = null }
    }
    if (!active || sim) return
    val focusBottom by DualScreenBus.focusBottom.collectAsState()
    val hover by DualScreenBus.hover.collectAsState()
    val mode by DualScreenPrefs.bottomMode.collectAsState()
    val accent = LocalAccentColor.current
    Box(modifier.fillMaxSize()) {
        val h = hover
        if (focusBottom && h != null && mode == DualBottomMode.HOME) {
            DualHeroView(h, Modifier.fillMaxSize())
        }
        if (!focusBottom) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(accent.copy(alpha = 0.85f)))
        }
    }
}

/**
 * Dual screen status bar placement. True when Rift's status bar belongs on the physical
 * BOTTOM screen. Only meaningful while dual screen is active; tied to the physical screen,
 * so Swap screens never moves it. Single-screen devices never call this with dual active.
 */
@Composable
fun dualStatusBarOnBottom(): Boolean {
    val onBottom by DualScreenPrefs.statusBarOnBottom.collectAsState()
    return onBottom
}

/** Width of the slim vertical status rail on the bottom screen, plus its edge gap. */
val DualBottomStatusRailWidth = 58.dp
private val DualBottomStatusRailGap = 6.dp

/**
 * Rift's status on the physical BOTTOM screen, as a custom slim vertical side rail.
 * The top screen keeps its horizontal status bar unchanged. The rail is a fixed slim
 * width in dp of this screen's own density, so it fits the bottom screen's bounds on
 * real dual-screen hardware and in the single-screen preview alike. Items stack top to
 * bottom: analog clock, battery icon and percent, Wi-Fi, Bluetooth, DND.
 * Rift Radio is deliberately left off this rail (it stays on the top screen's status pill).
 * Never a focus stop.
 */
@Composable
fun DualBottomStatusBar(modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    var battery by remember { mutableStateOf(com.overclocked.launcher.ui.components.batteryPercent(context)) }
    var wifi by remember { mutableStateOf(com.overclocked.launcher.ui.components.wifiSignalInfo(context)) }
    var bluetooth by remember { mutableStateOf(com.overclocked.launcher.ui.components.bluetoothConnected(context)) }
    var dnd by remember { mutableStateOf(com.overclocked.launcher.ui.components.isDndOn(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            val snap = withContext(Dispatchers.IO) {
                listOf(
                    runCatching { com.overclocked.launcher.ui.components.batteryPercent(context) }.getOrDefault(-1),
                ) to Triple(
                    runCatching { com.overclocked.launcher.ui.components.wifiSignalInfo(context) }.getOrNull(),
                    runCatching { com.overclocked.launcher.ui.components.bluetoothConnected(context) }.getOrDefault(false),
                    runCatching { com.overclocked.launcher.ui.components.isDndOn(context) }.getOrDefault(false),
                )
            }
            battery = snap.first[0]
            wifi = snap.second.first
            bluetooth = snap.second.second
            dnd = snap.second.third
            delay(3_000)
        }
    }
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(com.overclocked.launcher.ui.components.millisToNextMinute(System.currentTimeMillis()))
            now = java.time.LocalTime.now()
        }
    }
    val shape = RoundedCornerShape(999.dp)
    Column(
        modifier
            .padding(vertical = 10.dp, horizontal = DualBottomStatusRailGap)
            .width(DualBottomStatusRailWidth - DualBottomStatusRailGap * 2)
            .fillMaxHeight()
            .clip(shape)
            .background(Color(0xCC16151B))
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Analog clock: crisp dial, bold ticks, distinct hour and minute hands.
        DualAnalogClock(now, accent, Modifier.size(DualBottomStatusRailWidth - DualBottomStatusRailGap * 2 - 6.dp))
        Box(Modifier.width(18.dp).height(1.dp).background(NvLine))
        if (battery >= 0) {
            com.overclocked.launcher.ui.components.BatteryGlyph(percent = battery)
            Text("$battery%", style = mono(9.5f, 700, NvInk), maxLines = 1)
        }
        Box(Modifier.width(18.dp).height(1.dp).background(NvLine))
        com.overclocked.launcher.ui.components.WifiGlyph(
            connected = wifi != null,
            signalLevel = wifi?.level,
            standardLabel = wifi?.standardLabel,
        )
        com.overclocked.launcher.ui.components.BluetoothGlyph(connected = bluetooth)
        if (dnd) com.overclocked.launcher.ui.components.DndGlyph()
    }
}

/**
 * Bottom-screen frame: the content, and when the status bar lives on the bottom screen,
 * the slim vertical status rail down the right edge. The content reserves the rail's
 * width, so nothing overlaps or clips beside it.
 */
@Composable
fun DualBottomFrame(content: @Composable () -> Unit) {
    val rail = dualStatusBarOnBottom()
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        if (rail) {
            DualBottomStatusBar(Modifier.fillMaxHeight())
        }
    }
}

/**
 * Bottom-screen orientation guard. A Presentation is not an Activity, so the launcher's
 * sensorLandscape lock does not apply to it. If the bottom display hands us a portrait
 * window (for example a dual-screen emulator whose secondary display stays in its natural
 * portrait orientation while the top screen rotates to landscape), lay the content out in
 * landscape and turn it to match that display's own rotation, so it is upright like the top.
 * Landscape windows (the normal case on a real device) are passed through unchanged.
 */
@Composable
fun DualOrientedContent(content: @Composable () -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    var rotation by remember { mutableStateOf(view.display?.rotation ?: android.view.Surface.ROTATION_0) }
    DisposableEffect(view) {
        val dm = view.context.getSystemService(android.hardware.display.DisplayManager::class.java)
        val listener = object : android.hardware.display.DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}
            override fun onDisplayRemoved(displayId: Int) {}
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == view.display?.displayId) rotation = view.display?.rotation ?: rotation
            }
        }
        dm?.registerDisplayListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
        onDispose { dm?.unregisterDisplayListener(listener) }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxHeight > maxWidth) {
            val w = maxWidth
            val h = maxHeight
            // ROTATION_270: the display turned the other way, so turn the content the other way.
            val angle = if (rotation == android.view.Surface.ROTATION_270) -90f else 90f
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredSize(h, w)
                    .graphicsLayer { rotationZ = angle }
            ) { content() }
        } else {
            content()
        }
    }
}

/**
 * Legible analog clock for the bottom-screen status rail. Dark glass dial with a bright
 * ring, 12 crisp ticks (the four cardinal ticks longer and in the accent), a short thick
 * hour hand, a long thinner minute hand, and a clean accent center pin with a light core.
 * Strictly analog: no digits.
 */
@Composable
fun DualAnalogClock(now: java.time.LocalTime, accent: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.aspectRatio(1f)) {
        val r = size.minDimension / 2f
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        // Subtle accent glow behind the dial for contrast against dark glass.
        drawCircle(
            brush = Brush.radialGradient(
                0.55f to accent.copy(alpha = 0.30f),
                1f to Color.Transparent,
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        val dialR = r * 0.92f
        drawCircle(Color(0xFF0B0A0F), radius = dialR, center = c)
        drawCircle(NvInk.copy(alpha = 0.85f), radius = dialR, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.07f))
        for (i in 0 until 12) {
            val cardinal = i % 3 == 0
            val a = Math.toRadians(i * 30.0 - 90.0)
            val outer = dialR * 0.86f
            val inner = if (cardinal) dialR * 0.60f else dialR * 0.72f
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            drawLine(
                color = if (cardinal) accent else NvInk.copy(alpha = 0.9f),
                start = androidx.compose.ui.geometry.Offset(c.x + dx * inner, c.y + dy * inner),
                end = androidx.compose.ui.geometry.Offset(c.x + dx * outer, c.y + dy * outer),
                strokeWidth = if (cardinal) r * 0.11f else r * 0.07f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
        val minute = now.minute
        val hour = now.hour % 12
        fun hand(angleDeg: Double, length: Float, width: Float, color: Color, tail: Float) {
            val a = Math.toRadians(angleDeg - 90.0)
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            // Dark outline under each hand keeps it readable over the ticks.
            drawLine(
                color = Color(0xFF0B0A0F),
                start = androidx.compose.ui.geometry.Offset(c.x - dx * tail, c.y - dy * tail),
                end = androidx.compose.ui.geometry.Offset(c.x + dx * length, c.y + dy * length),
                strokeWidth = width + r * 0.08f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = androidx.compose.ui.geometry.Offset(c.x - dx * tail, c.y - dy * tail),
                end = androidx.compose.ui.geometry.Offset(c.x + dx * length, c.y + dy * length),
                strokeWidth = width,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
        hand((hour + minute / 60f) * 30.0, dialR * 0.50f, r * 0.15f, NvInk, dialR * 0.12f)
        hand(minute * 6.0, dialR * 0.78f, r * 0.09f, accent, dialR * 0.16f)
        drawCircle(accent, radius = r * 0.13f, center = c)
        drawCircle(NvInk, radius = r * 0.055f, center = c)
    }
}
