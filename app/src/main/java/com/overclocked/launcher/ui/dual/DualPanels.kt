package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DualScene
import com.overclocked.launcher.data.isNewViewScene
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.ui.components.msTierColor
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor

private val DsBg: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFF121116) else Color(pack.bg)
    }
private val DsCard: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFF1C1B21) else Color(pack.surface)
    }
private val DsLine: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFF2E2C38) else Color(pack.line)
    }
private val DsInk: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFFF4F2F7) else Color(pack.ink)
    }
private val DsMuted: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFFA7A3B5) else Color(pack.muted)
    }
private val DsFaint: Color
    get() {
        val pack = com.overclocked.launcher.data.RiftThemeLive.pack
        return if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) Color(0xFF6E6A80) else Color(pack.faint)
    }
private val DsGold = Color(0xFFE8B84B)

/** The six map stops, one per engine tier (The Finisher is the sixth tier). */
private data class MapStop(val tier: Milestones.Tier, val label: String, val color: Color, val states: List<Milestones.State>)

@Composable
private fun mapStops(states: List<Milestones.State>): List<MapStop> =
    Milestones.Tier.entries.map { tier ->
        MapStop(tier, tier.label, msTierColor(tier), states.filter { it.def.tier == tier })
    }

/** Top screen: the Milestone Map, six stops laid out as one path. */
@Composable
fun MilestoneMap(
    states: List<Milestones.State>,
    modifier: Modifier = Modifier,
    /** Milestone id to highlight (the focused milestone, or the focused game's next one). */
    highlightId: String? = null,
    /** Focused / picked game title, shown in the header. */
    gameTitle: String? = null,
) {
    val accent = LocalAccentColor.current
    val stops = mapStops(states)
    val next = Milestones.nextMilestone(states)
    val highlighted = highlightId?.let { id -> states.firstOrNull { it.def.id == id } }
    val total = Milestones.totalPoints(states)
    val earned = states.count { it.unlocked }
    Box(modifier.background(DsBg, RoundedCornerShape(16.dp)).border(1.dp, DsLine, RoundedCornerShape(16.dp)).padding(24.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("MILESTONE MAP", style = mono(11f, 700, accent, spacingEm = 0.12f))
                    if (gameTitle != null) {
                        Text(gameTitle, style = riftTitle(24f, 700, DsInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("$earned of ${states.size} earned", style = riftTitle(if (gameTitle != null) 20f else 28f, 700, if (gameTitle != null) DsMuted else DsInk))
                    if (highlighted != null) {
                        Text(
                            "Selected: ${highlighted.def.title} · " + (if (highlighted.unlocked) "Earned" else highlighted.progressText),
                            style = sans(14f, 700, accent), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    } else if (next != null) {
                        Text("Next up: ${next.def.title} · ${next.progressText}", style = sans(14f, 600, DsMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("%,d".format(total), style = mono(30f, 700, DsInk))
                    Text("RIFT POINTS", style = mono(10f, 700, DsFaint, spacingEm = 0.12f))
                }
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val nodes = ArrayList<Triple<Offset, Milestones.State, Color>>()
                val colW = constraints.maxWidth.toFloat() / stops.size
                val h = constraints.maxHeight.toFloat()
                stops.forEachIndexed { si, stop ->
                    val n = stop.states.size.coerceAtLeast(1)
                    stop.states.forEachIndexed { i, s ->
                        // Zigzag up each column, alternating sides, rising tier by tier.
                        val t = if (n == 1) 0.5f else i / (n - 1f)
                        val lift = (si / (stops.size - 1f)) * 0.18f
                        val x = colW * si + colW * (if (i % 2 == 0) 0.32f else 0.68f)
                        val y = h * (0.92f - lift - t * (0.74f - lift))
                        nodes += Triple(Offset(x, y), s, stop.color)
                    }
                }
                Canvas(Modifier.fillMaxSize()) {
                    if (nodes.size > 1) {
                        val path = Path().apply {
                            moveTo(nodes[0].first.x, nodes[0].first.y)
                            for (k in 1 until nodes.size) lineTo(nodes[k].first.x, nodes[k].first.y)
                        }
                        drawPath(path, Color.White.copy(alpha = 0.10f), style = Stroke(width = 2.dp.toPx()))
                    }
                    for (k in 1 until stops.size) {
                        val x = colW * k
                        drawLine(DsLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                    }
                    val r = 7.dp.toPx()
                    for ((pos, s, color) in nodes) {
                        val isNext = next != null && s.def.id == next.def.id
                        val isSel = highlighted != null && s.def.id == highlighted.def.id
                        if (isSel) {
                            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.7f), Color.Transparent), center = pos, radius = r * 6f), radius = r * 6f, center = pos)
                            drawCircle(DsInk, radius = r * 2.4f, center = pos, style = Stroke(width = 3.dp.toPx()))
                        }
                        val chase = s.def.tier == Milestones.Tier.CHASE
                        if (isNext) {
                            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), center = pos, radius = r * 5f), radius = r * 5f, center = pos)
                            drawCircle(accent, radius = r * 1.9f, center = pos, style = Stroke(width = 2.dp.toPx()))
                        }
                        if (s.unlocked) {
                            drawCircle(color, radius = r, center = pos)
                        } else if (chase) {
                            // Tonight's Chase: fixed pink disc, accent outline ring.
                            drawCircle(color, radius = r, center = pos)
                            drawCircle(accent, radius = r, center = pos, style = Stroke(width = 1.5.dp.toPx()))
                        } else {
                            drawCircle(Color.White.copy(alpha = 0.06f), radius = r, center = pos)
                            drawCircle(color.copy(alpha = 0.35f), radius = r, center = pos, style = Stroke(width = 1.5.dp.toPx()))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                stops.forEach { stop ->
                    val got = stop.states.count { it.unlocked }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stop.label, style = riftTitle(14f, 700, stop.color), maxLines = 1)
                        Text("$got / ${stop.states.size}", style = mono(11f, 600, DsMuted))
                    }
                }
            }
        }
    }
}

/** Top screen: the selected game's hero and set summary. */
@Composable
fun DualAchievementsTop(
    gameTitle: String,
    progress: RetroAchievements.RaGameProgress,
    heroArtPath: String?,
    boxArtPath: String?,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, heroArtPath ?: boxArtPath, maxDim = 1280)
    val total = progress.achievements.size
    val got = progress.unlockedCount
    val pct = if (total == 0) 0 else got * 100 / total
    val latest = progress.achievements.filter { it.unlocked && it.earnedDate != null }.maxByOrNull { it.earnedDate!! }
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(DsCard)) {
        if (art != null) {
            Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, DsBg.copy(alpha = 0.92f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
            Text("ACHIEVEMENTS", style = mono(11f, 700, accent, spacingEm = 0.12f))
            Text(gameTitle, style = riftTitle(34f, 700, DsInk), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("$got / $total", "UNLOCKED")
                Stat("$pct%", "COMPLETE")
                Stat("${progress.earnedPoints}", "POINTS")
            }
            if (latest != null) {
                Spacer(Modifier.height(10.dp))
                Text("Latest unlock: ${latest.title}", style = sans(14f, 600, DsGold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(420.dp).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                Box(Modifier.fillMaxWidth(pct / 100f).height(6.dp).background(accent))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = mono(22f, 700, DsInk))
        Text(label, style = mono(10f, 700, DsFaint, spacingEm = 0.12f))
    }
}

/**
 * Draws whichever content belongs on the physical bottom display.
 * Swap screens (off by default) moves the map / hero art to the bottom.
 */
@Composable
fun DualBottomScreen() {
    val scene by DualScreenBus.scene.collectAsState()
    val swapped by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
    com.overclocked.launcher.data.RiftThemeStore.active.collectAsState()
    DualSceneContent(scene, stage = swapped)
}

/** Draws whichever content belongs on the top (main) display. */
@Composable
fun DualTopScreen() {
    val scene by DualScreenBus.scene.collectAsState()
    val swapped by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
    DualSceneContent(scene, stage = !swapped)
}

/** [stage] true = the map / hero art side; false = the lists side. */
@Composable
private fun DualSceneContent(scene: DualScene, stage: Boolean) {
    if (scene is DualScene.AchievementsLibrary) {
        // Library side on the stage screen (swap), companion side otherwise. The companion
        // side lists the focused game's achievements, or shows its artwork once opened.
        if (stage) DualAchievementsLibraryMirror()
        else DualAchievementsCompanion(scene)
        return
    }
    if (scene is DualScene.MilestonesListScene) {
        // Companion side lists the focused game's milestones. Swap screens puts the
        // mirrored Milestones library on the stage side (bottom).
        if (stage) DualMilestonesListMirror()
        else DualMilestonesCompanion(scene)
        return
    }
    if (scene.isNewViewScene()) {
        // 0.6.0 new views: the companion panel always lives on this (secondary) screen.
        DualNewViewPanel(scene)
        return
    }
    if (stage) {
        Box(Modifier.fillMaxSize().background(DsBg).padding(20.dp)) {
            when (scene) {
                is DualScene.MilestonesScene -> MilestoneMap(scene.states, Modifier.fillMaxSize())
                is DualScene.MilestonesListScene -> MilestoneMap(scene.states, Modifier.fillMaxSize())
                is DualScene.MilestoneGame -> DualMilestoneGameTop(scene, Modifier.fillMaxSize())
                is DualScene.Achievements -> DualAchievementsTop(scene.gameTitle, scene.progress, scene.heroArtPath, scene.boxArtPath, Modifier.fillMaxSize())
                DualScene.Idle -> IdleBottom()
                else -> DualNewViewPanel(scene)
            }
        }
    } else {
        DualListsScreen()
    }
}

/** Companion panel for the 0.5.9 new views (full bleed, its own rail). */
@Composable
private fun DualNewViewPanel(scene: DualScene) {
    when (scene) {
        is DualScene.ConsolePicker -> DualConsolePickerPanel(scene)
        is DualScene.ConsoleDetail -> DualConsoleDetailPanel(scene)
        is DualScene.PlaylistRack -> DualPlaylistRackPanel(scene)
        is DualScene.PlaylistBinder -> DualPlaylistBinderPanel(scene)
        is DualScene.ShelfShiftDetail -> DualShelfShiftPanel(scene)
        else -> IdleBottom()
    }
}

/** The lists side: reward / Tonight's Chase / tier list, or the achievements grid. */
@Composable
private fun DualListsScreen() {
    val scene by DualScreenBus.scene.collectAsState()
    Box(Modifier.fillMaxSize().background(DsBg).padding(20.dp)) {
        when (val s = scene) {
            is DualScene.Achievements -> AchievementsBottom(s.progress)
            is DualScene.MilestonesScene -> MilestonesBottom(s.states)
            is DualScene.MilestonesListScene -> DualMilestonesCompanion(s)
            is DualScene.MilestoneGame -> GameMilestonesList(s.states)
            DualScene.Idle -> IdleBottom()
            else -> DualNewViewPanel(s)
        }
    }
}

@Composable
private fun IdleBottom() {
    // Always occupied: hover hero, else the chosen bottom screen (control panel by default).
    DualIdleSecondary()
}

@Composable
private fun AchievementsBottom(progress: RetroAchievements.RaGameProgress) {
    DualAchievementsList(progress)
}

@Suppress("unused")
@Composable
private fun AchievementsBottomLegacy(progress: RetroAchievements.RaGameProgress) {
    val list = progress.achievements.sortedWith(compareByDescending<RetroAchievements.RaAchievement> { it.unlocked }.thenBy { it.displayOrder })
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(list.size, key = { list[it].id }) { idx ->
            val a = list[idx]
            val fresh = a.unlocked && RetroAchievements.earnedRecently(a.earnedDate)
            AchievementCell(a, fresh)
        }
    }
}

@Composable
private fun AchievementCell(a: RetroAchievements.RaAchievement, fresh: Boolean) {
    val accent = LocalAccentColor.current
    val fill = if (fresh) DsGold else accent
    Column(
        Modifier.fillMaxWidth()
            .background(if (fresh) DsGold.copy(alpha = 0.10f) else DsCard, RoundedCornerShape(12.dp))
            .border(if (fresh) 2.dp else 1.dp, if (fresh) DsGold else DsLine, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (a.unlocked) {
            Box(
                Modifier.size(64.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(fill, fill.copy(alpha = 0.35f)))),
                contentAlignment = Alignment.Center,
            ) { Text("${a.points}", style = mono(16f, 700, Color(0xFF231A02))) }
        } else {
            GlassOrb(Modifier.size(64.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (fresh) Text("NEW", style = mono(9.5f, 700, DsGold, spacingEm = 0.12f))
        Text(a.title, style = sans(13f, 700, if (a.unlocked) DsInk else DsMuted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${a.points} PTS", style = mono(10f, 600, DsFaint))
    }
}

/** Locked achievement: translucent dark glass orb with a padlock inside. */
@Composable
fun GlassOrb(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color(0x66000000)), center = c, radius = r), radius = r, center = c)
        drawCircle(Color.White.copy(alpha = 0.18f), radius = r, center = c, style = Stroke(width = 1.5f))
        drawCircle(Color.White.copy(alpha = 0.22f), radius = r * 0.28f, center = Offset(c.x - r * 0.35f, c.y - r * 0.45f))
        val bw = r * 0.62f
        val bh = r * 0.48f
        val lock = Color.White.copy(alpha = 0.55f)
        drawRoundRect(lock, topLeft = Offset(c.x - bw / 2f, c.y - bh * 0.15f), size = Size(bw, bh), cornerRadius = CornerRadius(r * 0.08f))
        drawArc(lock, 180f, 180f, false, topLeft = Offset(c.x - bw * 0.32f, c.y - bh * 0.85f), size = Size(bw * 0.64f, bh * 1.3f), style = Stroke(width = r * 0.09f))
    }
}

@Composable
private fun MilestonesBottom(states: List<Milestones.State>) {
    val accent = LocalAccentColor.current
    val queue by RiftToastBus.queue.collectAsState()
    val toast = queue.firstOrNull { it.kind == RiftToastKind.MILESTONE }
    val rewarded = toast?.let { t -> states.firstOrNull { it.def.title == t.title } }
    val focus = rewarded ?: Milestones.nextMilestone(states)
    val chase = states.filter { it.def.tier == Milestones.Tier.CHASE }
    val tierList = focus?.let { f -> states.filter { it.def.tier == f.def.tier } }.orEmpty()
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (focus != null) {
            item(key = "reward") { RewardCard(focus, isReward = rewarded != null) }
        }
        if (chase.isNotEmpty()) {
            item(key = "chase-h") { SectionLabel("TONIGHT'S CHASE", accent) }
            items(chase, key = { "c-" + it.def.id }) { MilestoneRow(it) }
        }
        if (focus != null && focus.def.tier != Milestones.Tier.CHASE && tierList.isNotEmpty()) {
            item(key = "tier-h") { SectionLabel(focus.def.tier.label.uppercase(), msTierColor(focus.def.tier)) }
            items(tierList, key = { "t-" + it.def.id }) { MilestoneRow(it) }
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(text, style = mono(11f, 700, color, spacingEm = 0.12f), modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun RewardCard(s: Milestones.State, isReward: Boolean) {
    val tc = msTierColor(s.def.tier)
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(tc.copy(alpha = 0.22f), DsCard)), RoundedCornerShape(14.dp))
            .border(1.dp, tc.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(18.dp)
    ) {
        Text(if (isReward) "MILESTONE EARNED" else "NEXT MILESTONE", style = mono(11f, 700, tc, spacingEm = 0.12f))
        Text(s.def.title, style = riftTitle(26f, 700, DsInk))
        Text(s.def.description, style = sans(14f, 500, DsMuted))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("+${s.def.points} PTS", style = mono(16f, 700, tc))
            Spacer(Modifier.width(16.dp))
            Text(s.def.tier.label, style = sans(13f, 600, DsMuted))
            if (!isReward && s.remainingText.isNotEmpty()) {
                Spacer(Modifier.width(16.dp))
                Text(s.remainingText, style = mono(12f, 600, DsFaint))
            }
        }
    }
}

@Composable
private fun MilestoneRow(s: Milestones.State) {
    val tc = msTierColor(s.def.tier)
    Row(
        Modifier.fillMaxWidth().background(DsCard, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (s.unlocked) tc else Color.White.copy(alpha = 0.08f)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.def.title, style = sans(14f, 700, if (s.unlocked) DsInk else DsMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                Box(Modifier.fillMaxWidth(s.progressFraction.coerceIn(0f, 1f)).height(4.dp).background(tc))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(if (s.unlocked) "EARNED" else s.progressText, style = mono(11f, 600, if (s.unlocked) tc else DsFaint), maxLines = 1)
    }
}

/** One game's milestones, every one of them, for the secondary screen of the dual game view. */
@Composable
private fun GameMilestonesList(states: List<Milestones.State>) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(states, key = { "g-" + it.def.id }) { MilestoneRow(it) }
    }
}

/** Companion side of dual-screen Milestones: map on the summary bar, game list on a focused game. */
@Composable
private fun DualMilestonesCompanion(scene: DualScene.MilestonesListScene) {
    val focusGameId by DualScreenBus.msFocusGameId.collectAsState()
    val summaryFocused by DualScreenBus.msSummaryFocused.collectAsState()
    val inputs by DualScreenBus.milestonesList.collectAsState()
    val showGame = focusGameId != null && !summaryFocused
    Box(Modifier.fillMaxSize().background(DsBg).padding(20.dp)) {
        if (!showGame) {
            val mapStates = inputs?.milestoneStates ?: scene.states
            MilestoneMap(mapStates, Modifier.fillMaxSize(), highlightId = scene.highlightId)
        } else {
            Column(Modifier.fillMaxSize()) {
                Text("MILESTONES", style = mono(11f, 700, LocalAccentColor.current, spacingEm = 0.12f))
                Text(scene.gameTitle ?: "", style = riftTitle(22f, 700, DsInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                GameMilestonesList(scene.states)
            }
        }
    }
}

/** Swap screens: the lists side drawn over the top (main) display. */
@Composable
fun DualListsOnTop(modifier: Modifier = Modifier) {
    Box(modifier) {
        val scene by DualScreenBus.scene.collectAsState()
        val lib = scene as? DualScene.AchievementsLibrary
        val ms = scene as? DualScene.MilestonesListScene
        if (lib != null) {
            DualAchievementsCompanion(lib)
        } else if (ms != null) {
            DualMilestonesCompanion(ms)
        } else {
            DualListsScreen()
        }
    }
}

/** Swap screens: the Achievements library overview drawn on the bottom display. */
@Composable
private fun DualAchievementsLibraryMirror() {
    val inputs by DualScreenBus.achievementsLibrary.collectAsState()
    val i = inputs
    Box(Modifier.fillMaxSize().background(DsBg).padding(horizontal = 20.dp, vertical = 12.dp)) {
        if (i != null) {
            com.overclocked.launcher.ui.components.AchievementsTab(
                games = i.games,
                gameArtwork = i.gameArtwork,
                gameHeroArtwork = i.gameHeroArtwork,
                gameLogoArtwork = i.gameLogoArtwork,
                playtime = i.playtime,
                dualMirror = true,
            )
        }
    }
}

/** Swap screens: the Blade toast, drawn on the bottom display next to the map / art. */
@Composable
fun DualStageToast(modifier: Modifier = Modifier) {
    com.overclocked.launcher.ui.components.RiftToastHost(
        holdAppUpdate = false,
        onOpen = {},
        modifier = modifier,
        interactive = false,
    )
}

/** Companion side of dual-screen Achievements: focused game's list, or its artwork once opened. */
@Composable
private fun DualAchievementsCompanion(scene: DualScene.AchievementsLibrary) {
    val sel = scene.selected
    if (scene.opened && sel != null) {
        Box(Modifier.fillMaxSize().background(DsBg).padding(20.dp)) {
            DualAchievementsTop(sel.gameTitle, sel.progress, sel.heroArtPath, sel.boxArtPath, Modifier.fillMaxSize())
        }
    } else {
        Box(Modifier.fillMaxSize().background(DsBg).padding(20.dp)) {
            if (sel != null) DualAchievementsList(sel.progress)
            else Text("Select a game to see its achievements", style = sans(14f, 500, DsMuted))
        }
    }
}

/** Swap screens: the Milestones list drawn on the bottom display. */
@Composable
private fun DualMilestonesListMirror() {
    val inputs by DualScreenBus.milestonesList.collectAsState()
    val i = inputs
    Box(Modifier.fillMaxSize().background(DsBg).padding(horizontal = 20.dp, vertical = 12.dp)) {
        if (i != null) {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    com.overclocked.launcher.ui.components.MilestonesTab(
                        playtime = i.playtime,
                        games = i.games,
                        beatenGameIds = i.beatenGameIds,
                        gameArtwork = i.gameArtwork,
                        gameHeroArtwork = i.gameHeroArtwork,
                        gameLogoArtwork = i.gameLogoArtwork,
                        milestoneStates = i.milestoneStates,
                        capturesCount = i.capturesCount,
                        comebackGameIds = i.comebackGameIds,
                        gameFirstSeen = i.gameFirstSeen,
                        trackingStartMs = i.trackingStartMs,
                        dualMirror = true,
                    )
                }
            }
        }
    }
}

