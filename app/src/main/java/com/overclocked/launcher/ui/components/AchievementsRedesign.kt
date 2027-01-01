package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RemoteImageCache
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RiftPoints
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AchSortMode(val label: String) { RECENT("Recently played"), CLOSE("Closest to 100%"), AZ("A to Z") }

@Composable
internal fun AchievementsRedesign(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    playtime: Map<String, PlaytimeEntry>,
    focusGameId: String?,
    onFocusConsumed: () -> Unit,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit,
    modifier: Modifier = Modifier,
    previewProgress: Map<String, RetroAchievements.RaGameProgress>? = null,
    previewDetailId: String? = null,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val liveUsername by RetroAchievements.username.collectAsState()
    val username = if (previewProgress != null) "preview" else liveUsername
    val raPoints by RiftPoints.raPoints.collectAsState()
    val milestonePoints = remember(playtime, games) {
        com.overclocked.launcher.data.Milestones.totalPoints(
            com.overclocked.launcher.data.Milestones.evaluate(playtime, games, emptySet()),
        )
    }
    var states by remember { mutableStateOf<Map<String, RetroAchievements.ResolveResult>>(emptyMap()) }
    var sort by remember { mutableStateOf(AchSortMode.RECENT) }
    var detailId by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var focusedAch by remember { mutableStateOf<RetroAchievements.RaAchievement?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val firstFocus = remember { FocusRequester() }
    val raGames = remember(games) {
        games.filter { RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null }
    }

    LaunchedEffect(username, games, previewProgress) {
        if (previewProgress != null) {
            states = previewProgress.mapValues { RetroAchievements.ResolveResult.Ok(it.value) }
            if (previewDetailId != null) detailId = previewDetailId
            return@LaunchedEffect
        }
        if (username == null) {
            states = emptyMap()
            return@LaunchedEffect
        }
        raGames.forEach { game ->
            states = states + (game.id to RetroAchievements.ResolveResult.Loading)
            states = states + (game.id to RetroAchievements.resolveGame(context, game))
        }
    }
    LaunchedEffect(focusGameId, states) {
        if (focusGameId != null && states[focusGameId] is RetroAchievements.ResolveResult.Ok) {
            detailId = focusGameId
            onFocusConsumed()
        }
    }
    LaunchedEffect(Unit) {
        onRegisterEntryClaim { runCatching { firstFocus.requestFocus(); true }.getOrDefault(false) }
    }
    BackHandler(enabled = detailId != null) { detailId = null }

    val ok = states.mapNotNull { (id, result) -> (result as? RetroAchievements.ResolveResult.Ok)?.let { id to it.progress } }.toMap()
    val unlocked = ok.values.sumOf { it.unlockedCount }
    val total = ok.values.sumOf { it.achievements.size }
    val earnedPts = ok.values.sumOf { it.earnedPoints }
    val allPts = ok.values.sumOf { it.totalPoints }
    val mastered = ok.values.count { it.achievements.isNotEmpty() && it.unlockedCount == it.achievements.size }
    val sorted = remember(raGames, ok, sort, playtime) {
        when (sort) {
            AchSortMode.RECENT -> raGames.sortedByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
            AchSortMode.CLOSE -> raGames.sortedByDescending { game ->
                val progress = ok[game.id]
                if (progress == null || progress.achievements.isEmpty()) 0f
                else progress.unlockedCount.toFloat() / progress.achievements.size
            }
            AchSortMode.AZ -> raGames.sortedBy { it.title.lowercase() }
        }
    }
    val detailGame = raGames.firstOrNull { it.id == detailId }
    val detailProgress = detailId?.let { ok[it] }

    Column(modifier.fillMaxSize().padding(horizontal = canvasPx(64f)).padding(bottom = canvasPx(72f))) {
        if (detailGame == null || detailProgress == null) {
            val overviewHeader: @Composable () -> Unit = {
            Column {
            Spacer(Modifier.height(canvasPx(16f)))
            Row(Modifier.fillMaxWidth().height(canvasPx(156f)), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.width(canvasPx(530f)), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(if (total == 0) 0 else unlocked * 100 / total, sizePx = 136f)
                    Spacer(Modifier.width(canvasPx(18f)))
                    Column {
                        Text("LIBRARY PROGRESS", style = redesignMono(19f, 700, RedesignMuted))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$unlocked", style = redesignTitle(72f, 600))
                            Text(" / $total", style = redesignTitle(42f, 500, RedesignMuted), modifier = Modifier.padding(bottom = canvasPx(8f)))
                        }
                        Text("achievements unlocked", style = redesignBody(24f, 500, RedesignMuted))
                    }
                }
                Box(Modifier.width(canvasPx(1f)).height(canvasPx(140f)).background(RedesignLine))
                Column(Modifier.width(canvasPx(420f)).padding(start = canvasPx(28f))) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$earnedPts", style = redesignTitle(72f, 600))
                        Text(" / $allPts", style = redesignTitle(42f, 500, RedesignMuted), modifier = Modifier.padding(bottom = canvasPx(8f)))
                    }
                    Text("RetroAchievements points", style = redesignBody(24f, 500, RedesignMuted))
                }
                Box(Modifier.width(canvasPx(1f)).height(canvasPx(140f)).background(RedesignLine))
                Column(Modifier.width(canvasPx(260f)).padding(start = canvasPx(28f))) {
                    Text("$mastered", style = redesignTitle(72f, 600))
                    Text("Games mastered", style = redesignBody(24f, 500, RedesignMuted))
                }
                Box(Modifier.width(canvasPx(1f)).height(canvasPx(140f)).background(RedesignLine))
                Column(Modifier.width(canvasPx(260f)).padding(start = canvasPx(28f))) {
                    Text("${ok.size}", style = redesignTitle(72f, 600))
                    Text("Games tracked", style = redesignBody(24f, 500, RedesignMuted))
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (refreshing) "Refreshing" else "Refresh",
                        style = redesignTitle(21f, 600, accent),
                        modifier = Modifier.clickable {
                            if (refreshing || username == null) return@clickable
                            refreshing = true
                            scope.launch {
                                raGames.forEach { game ->
                                    val result = RetroAchievements.refreshProgress(context, game, force = true)
                                    val progress = result?.progress
                                    if (progress != null) states = states + (game.id to RetroAchievements.ResolveResult.Ok(progress))
                                    if (result != null) {
                                        com.overclocked.launcher.data.enqueueRaUnlockToasts(game.id, game.title, result.newlyUnlocked, result.pointsAwarded)
                                    }
                                }
                                refreshing = false
                            }
                        },
                    )
                    Text(if (refreshing) "Syncing RetroAchievements" else "RetroAchievements synced", style = redesignBody(19f, 500, RedesignMuted))
                }
            }
            RedesignHairline()
            Spacer(Modifier.height(canvasPx(8f)))
            Row(Modifier.fillMaxWidth().height(canvasPx(56f)), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                RedesignUnderlineTabs(AchSortMode.entries.map { it.label }, sort.ordinal, { sort = AchSortMode.entries[it] }, fontPx = 19f, gapPx = 20f)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Rift points", style = redesignBody(19f, 500, RedesignMuted))
                    Spacer(Modifier.width(canvasPx(10f)))
                    Text("%,d".format(milestonePoints + raPoints), style = redesignTitle(26f, 600))
                }
            }
            RedesignHairline()
            Spacer(Modifier.height(canvasPx(12f)))
            }
            }
            if (username != null && sorted.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                    verticalArrangement = Arrangement.spacedBy(canvasPx(22f)),
                    modifier = Modifier.weight(1f),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) { overviewHeader() }
                    itemsIndexed(sorted, key = { _, game -> game.id }) { index, game ->
                        val progress = ok[game.id]
                        val percent = if (progress == null || progress.achievements.isEmpty()) 0 else progress.unlockedCount * 100 / progress.achievements.size
                        val unlockedCount = progress?.unlockedCount ?: 0
                        val achCount = progress?.achievements?.size ?: 0
                        val pts = progress?.earnedPoints ?: 0
                        val totalPts = progress?.totalPoints ?: 0
                        GameProgressCard(
                            title = game.title,
                            subtitle = "${game.system.label} · $pts / $totalPts pts",
                            detail = "$achCount achievements",
                            artPath = gameArtwork[game.id],
                            percent = percent,
                            focusRequester = if (index == 0) firstFocus else null,
                            onClick = { if (progress != null) detailId = game.id },
                            landscape = true,
                        )
                    }
                }
            } else {
                Column(Modifier.weight(1f)) {
                    overviewHeader()
                    if (username == null) {
                        Text("Sign in to RetroAchievements in Settings, Accounts.", style = redesignBody(24f, 500, RedesignMuted), modifier = Modifier.focusRequester(firstFocus).clickable { })
                    } else {
                        Text("No RetroAchievements games in this library.", style = redesignBody(24f, 500, RedesignMuted), modifier = Modifier.focusRequester(firstFocus).clickable { })
                    }
                }
            }
            ModalHints(
                listOf(
                    ControllerHint("D-pad", "Move"),
                    ControllerHint("A", "Select"),
                    ControllerHint("B", "Back"),
                ),
            )
        } else {
            val achievements = detailProgress.achievements
            val shown = when (filter) {
                1 -> achievements.filter { it.unlocked }
                2 -> achievements.filter { !it.unlocked }
                else -> achievements
            }
            val detailArt = rememberArtworkBitmap(context, gameArtwork[detailGame.id], 512)
            Column(Modifier.fillMaxSize().background(Color(0xF2121116))) {
            Row(Modifier.fillMaxWidth().height(canvasPx(200f)), verticalAlignment = Alignment.CenterVertically) {
                if (detailArt != null) Image(detailArt, detailGame.title, Modifier.size(canvasPx(330f), canvasPx(180f)).clip(RoundedCornerShape(canvasPx(16f))), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(canvasPx(34f)))
                Column(Modifier.weight(1f)) {
                    Text("All achievements", style = redesignBody(17f, 600, RedesignMuted))
                    Text(detailGame.title, style = redesignTitle(44f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text("${detailGame.system.label}   ${detailProgress.earnedPoints} / ${detailProgress.totalPoints} pts   ${detailProgress.unlockedCount} / ${achievements.size}", style = redesignBody(18f, 500, RedesignMuted))
                }
                ProgressRing(if (achievements.isEmpty()) 0 else detailProgress.unlockedCount * 100 / achievements.size, sizePx = 116f)
                Spacer(Modifier.width(canvasPx(18f)))
                Column {
                    Text("${detailProgress.unlockedCount} / ${achievements.size}", style = redesignTitle(44f, 600))
                    Text("RetroAchievements", style = redesignBody(18f, 500, RedesignMuted))
                }
            }
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Spacer(Modifier.height(canvasPx(12f)))
                    RedesignUnderlineTabs(
                        listOf("All ${achievements.size}", "Earned ${achievements.count { it.unlocked }}", "Locked ${achievements.count { !it.unlocked }}"),
                        filter,
                        { filter = it },
                        fontPx = 16f,
                    )
                    Spacer(Modifier.height(canvasPx(12f)))
                    if (shown.isEmpty()) {
                        Text("Nothing in this filter.", style = redesignBody(18f, 500, RedesignMuted))
                    } else {
                        LazyVerticalGrid(columns = GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)), verticalArrangement = Arrangement.spacedBy(canvasPx(16f)), modifier = Modifier.weight(1f)) {
                            itemsIndexed(shown, key = { _, item -> item.id }) { index, item ->
                                AchievementCell(item, if (index == 0) firstFocus else null) { focusedAch = item }
                            }
                        }
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(RedesignLine))
                Column(Modifier.width(canvasPx(420f)).padding(start = canvasPx(24f))) {
                    val item = focusedAch ?: shown.firstOrNull()
                    if (item == null) Text("Select an achievement.", style = redesignBody(18f, 500, RedesignMuted))
                    else {
                        Text(item.title, style = redesignTitle(32f, 700))
                        Spacer(Modifier.height(canvasPx(10f)))
                        Text(item.description, style = redesignBody(20f, 500, RedesignSecondary))
                        Spacer(Modifier.height(canvasPx(10f)))
                        Text(if (item.unlocked) "Earned" else "Locked", style = redesignBody(20f, 600, if (item.unlocked) RedesignOk else RedesignMuted))
                        Text("${item.points} pts", style = redesignTitle(24f, 700, accent))
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun AchievementCell(item: RetroAchievements.RaAchievement, focus: FocusRequester?, onFocus: () -> Unit) {
    val context = LocalContext.current
    var badge by remember(item.badgeName, item.unlocked) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(item.badgeName, item.unlocked) {
        val url = RetroAchievements.badgeUrl(item.badgeName, item.unlocked)
        badge = if (url == null) null else withContext(Dispatchers.IO) { RemoteImageCache.bitmap(context, url, 256)?.asImageBitmap() }
    }
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .focusOutline(focused = focused)
            .clickable { onFocus() }
            .padding(canvasPx(12f)),
    ) {
        // Size-up (Dec 31): 66 -> 140 canvas px icon, title 13 -> 20.
        // Same cell, colors and layout; only scale changes.
        Box(Modifier.size(canvasPx(140f)).clip(RoundedCornerShape(canvasPx(16f))).background(Color(0xFF1C1B21)), contentAlignment = Alignment.Center) {
            if (badge != null) Image(badge!!, item.title, Modifier.fillMaxSize().graphicsLayer { alpha = if (item.unlocked) 1f else 0.65f }, contentScale = ContentScale.Crop)
        }
        Spacer(Modifier.height(canvasPx(10f)))
        Text(item.title, style = redesignTitle(20f, 600, if (item.unlocked) RedesignOk else RedesignText), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
