package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable

private data class RackIssue(
    val key: String,
    val title: String,
    val subtitle: String,
    val games: List<GameEntry>,
    val auto: Boolean,
    val playlist: Playlist?,
)

@Composable
internal fun PlaylistsRedesign(
    favorites: PlaylistCollection.Auto,
    collections: List<PlaylistCollection>,
    allGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    onOpenCollection: (PlaylistCollection) -> Unit,
    onSurprise: () -> Unit,
    onNewPlaylist: () -> Unit,
    onPlaylistOptions: (Playlist) -> Unit,
    onBack: () -> Unit,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit,
    openCollection: PlaylistCollection?,
    onCloseIssue: () -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val issues = remember(favorites, collections, allGames) {
        buildList {
            add(RackIssue(favorites.key, favorites.title, favorites.subtitle, favorites.games, true, null))
            add(RackIssue("surprise", "Surprise me", "One random game from your whole library.", allGames, true, null))
            collections.forEach { collection ->
                add(RackIssue(collection.key, collection.title, collection.subtitle, collection.games, collection is PlaylistCollection.Auto, (collection as? PlaylistCollection.User)?.playlist))
            }
        }
    }
    var selected by remember { mutableIntStateOf(0) }
    val safe = selected.coerceIn(0, (issues.size - 1).coerceAtLeast(0))
    val issue = issues.getOrNull(safe)
    val coverFocus = remember { FocusRequester() }
    val reduce = LocalReduceEffects.current
    val accent = LocalAccentColor.current
    val turn = remember { androidx.compose.animation.core.Animatable(0f) }
    var returning by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun openIssue() {
        val current = issue ?: return
        if (current.key == "surprise") {
            onSurprise()
            return
        }
        val collection = when (current.key) {
            favorites.key -> favorites
            else -> collections.firstOrNull { it.key == current.key }
        } ?: return
        if (reduce) {
            onOpenCollection(collection)
        } else {
            scope.launch {
                turn.animateTo(1f, tween(430, easing = RedesignEase))
                onOpenCollection(collection)
                turn.snapTo(0f)
            }
        }
    }
    fun closeIssue() {
        if (reduce) {
            onCloseIssue()
            return
        }
        scope.launch {
            returning = true
            onCloseIssue()
            turn.snapTo(1f)
            turn.animateTo(0f, tween(430, easing = RedesignEase))
            returning = false
            runCatching { coverFocus.requestFocus() }
        }
    }

    LaunchedEffect(openCollection) {
        if (openCollection != null) {
            val index = issues.indexOfFirst { it.key == openCollection.key }
            if (index >= 0) selected = index
        }
    }
    LaunchedEffect(Unit) {
        onRegisterEntryClaim { runCatching { coverFocus.requestFocus(); true }.getOrDefault(false) }
    }
    BackHandler(enabled = openCollection != null) { closeIssue() }
    BackHandler(enabled = openCollection == null) { onBack() }

    if (issue == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No playlists yet.", style = redesignBody(18f, 500, RedesignMuted))
        }
        return
    }

    Box(modifier.fillMaxSize().background(Color(0xFF121116)).padding(horizontal = canvasPx(64f))) {
        if (openCollection == null) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(canvasPx(28f))) {
                IssueEditorial(issue, playtime, Modifier.weight(0.9f))
                IssueCover(
                    issue = issue,
                    artPath = issue.games.firstOrNull()?.let { gameArtwork[it.id] },
                    focusRequester = coverFocus,
                    onOpen = { openIssue() },
                    turn = turn.value,
                    returning = returning,
                    modifier = Modifier.weight(0.8f),
                )
                Column(Modifier.weight(0.8f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(canvasPx(4f))) {
                    Text("ISSUES", style = redesignMono(13f))
                    issues.forEachIndexed { index, row ->
                        var focused by remember { mutableStateOf(false) }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) selected = index
                                }
                                .graphicsLayer { translationX = if (focused && !reduce) 6f else 0f }
                                .clickable { selected = index }
                                .padding(vertical = canvasPx(12f)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (index == safe) Box(Modifier.width(canvasPx(3f)).height(canvasPx(28f)).background(accent))
                            Spacer(Modifier.width(canvasPx(10f)))
                            Text(issueNumber(row, playtime), style = redesignMono(13f, 600, accent))
                            Spacer(Modifier.width(canvasPx(12f)))
                            Column(Modifier.weight(1f)) {
                                Text(row.title, style = redesignTitle(22f, 600, if (index == safe) RedesignText else RedesignMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${row.games.size} games · ${if (row.auto) "Auto" else "Playlist"}", style = redesignMono(12f))
                            }
                        }
                        RedesignHairline()
                    }
                    Text("+ New playlist", style = redesignTitle(18f, 600, accent), modifier = Modifier.clickable(onClick = onNewPlaylist).padding(vertical = canvasPx(12f)))
                }
            }
        } else {
            IssueContents(
                issue = issue,
                issues = issues,
                selected = safe,
                playtime = playtime,
                gameArtwork = gameArtwork,
                onSelect = { index ->
                    selected = index
                    val next = issues[index]
                    val collection = when (next.key) {
                        favorites.key -> favorites
                        "surprise" -> null
                        else -> collections.firstOrNull { it.key == next.key }
                    }
                    if (collection != null) onOpenCollection(collection)
                },
                onOpenGame = onOpenGame,
                onLaunch = { if (issue.key == "surprise") onSurprise() else issue.games.firstOrNull()?.let(onLaunchGame) },
                onOptions = { issue.playlist?.let(onPlaylistOptions) },
            )
        }
    }
}

@Composable
private fun IssueEditorial(issue: RackIssue, playtime: Map<String, PlaytimeEntry>, modifier: Modifier) {
    val accent = LocalAccentColor.current
    val minutes = issue.games.sumOf { playtime["game:${it.id}"]?.totalMinutes ?: 0 }
    Column(modifier.fillMaxHeight()) {
        Text("PLAYLISTS · ISSUE ${issueNumber(issue, playtime)}${if (issue.auto) " · AUTO" else ""}", style = redesignMono(13f, 600, accent))
        Spacer(Modifier.height(canvasPx(12f)))
        Text(issue.title, style = redesignTitle(72f, 700), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(issue.subtitle, style = redesignBody(18f, 500, RedesignSecondary), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(canvasPx(18f)))
        RedesignHairline()
        val lastPlayed = issue.games.maxOfOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L } ?: 0L
        val lastLabel = if (lastPlayed <= 0L) "Never" else {
            val days = ((System.currentTimeMillis() - lastPlayed) / 86_400_000L).toInt()
            when {
                days <= 0 -> "today"
                days == 1 -> "yesterday"
                else -> "${days}d ago"
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(12f)), horizontalArrangement = Arrangement.spacedBy(canvasPx(28f))) {
            Column { Text("${issue.games.size}", style = redesignTitle(28f, 700, accent)); Text("Games", style = redesignBody(14f, 500, RedesignMuted)) }
            Column { Text(formatPlaytime(minutes), style = redesignTitle(28f, 700, accent)); Text("Total time", style = redesignBody(14f, 500, RedesignMuted)) }
            Column { Text(lastLabel, style = redesignTitle(28f, 700, accent)); Text("Last played", style = redesignBody(14f, 500, RedesignMuted)) }
        }
        RedesignHairline()
        Spacer(Modifier.height(canvasPx(12f)))
        Text("CONTENTS", style = redesignMono(13f))
        issue.games.take(6).forEachIndexed { index, game ->
            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(6f)), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(index + 1), style = redesignMono(13f, 600, accent))
                Spacer(Modifier.width(canvasPx(10f)))
                Text(game.title, style = redesignBody(16f, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).padding(horizontal = canvasPx(8f)).height(1.dp).background(RedesignLine))
                Text("p.${index + 2}", style = redesignMono(12f, 500, RedesignMuted))
            }
        }
        Spacer(Modifier.weight(1f))
        Text("P. ${issueNumber(issue, playtime)}", style = redesignMono(12f, 600, RedesignMuted))
    }
}

@Composable
private fun IssueCover(
    issue: RackIssue,
    artPath: String?,
    focusRequester: FocusRequester,
    onOpen: () -> Unit,
    turn: Float = 0f,
    returning: Boolean = false,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, 640)
    var focused by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(canvasPx(340f))
                .height(canvasPx(480f))
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused }
                .redesignFocusLift(focused, 8f, 1.025f)
                .graphicsLayer {
                    val pose = coverTurnPose(turn, returning)
                    translationX = pose.x
                    translationY = pose.y
                    scaleX = pose.scale
                    scaleY = pose.scale
                    rotationY = pose.rotation
                    cameraDistance = 12f * density
                    alpha = pose.alpha
                }
                .clip(RoundedCornerShape(canvasPx(8f)))
                .background(Color(0xFF1C1B21))
                .clickable(onClick = onOpen),
        ) {
            if (art != null) Image(art, issue.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(Modifier.align(Alignment.BottomStart).padding(canvasPx(16f))) {
                Text("RIFT", style = redesignMono(12f, 700, Color.White))
                Text(issue.title, style = redesignTitle(28f, 700, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun IssueContents(
    issue: RackIssue,
    issues: List<RackIssue>,
    selected: Int,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    onSelect: (Int) -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onLaunch: () -> Unit,
    onOptions: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val first = remember { FocusRequester() }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(canvasPx(280f)).fillMaxHeight()) {
            issues.forEachIndexed { index, row ->
                Text(
                    row.title,
                    style = redesignTitle(18f, 600, if (index == selected) RedesignText else RedesignMuted),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(index) }.padding(vertical = canvasPx(10f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(RedesignLine))
        Column(Modifier.weight(1f).padding(start = canvasPx(24f))) {
            Text("CONTENTS · ISSUE ${issueNumber(issue, playtime)}", style = redesignMono(13f, 600, accent))
            Text(issue.title, style = redesignTitle(40f, 700))
            Text(issue.subtitle, style = redesignBody(16f, 500, RedesignMuted))
            Spacer(Modifier.height(canvasPx(12f)))
            if (issue.games.isEmpty()) {
                Text("This issue has no games yet.", style = redesignBody(18f, 500, RedesignMuted))
            } else {
                LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)), verticalArrangement = Arrangement.spacedBy(canvasPx(16f)), modifier = Modifier.weight(1f)) {
                    itemsIndexed(issue.games, key = { _, game -> game.id }) { index, game ->
                        val context = LocalContext.current
                        val art = rememberArtworkBitmap(context, gameArtwork[game.id], 256)
                        var focused by remember { mutableStateOf(false) }
                        Row(
                            Modifier
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .onFocusChanged { focused = it.isFocused }
                                .redesignFocusLift(focused, 5f, 1.035f)
                                .clickable { onOpenGame(game) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("%02d".format(index + 1), style = redesignMono(13f, 700, accent))
                            Spacer(Modifier.width(canvasPx(8f)))
                            Box(Modifier.width(canvasPx(54f)).height(canvasPx(72f)).clip(RoundedCornerShape(canvasPx(4f))).background(Color(0xFF1C1B21))) {
                                if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Spacer(Modifier.width(canvasPx(8f)))
                            Column {
                                Text(game.title, style = redesignTitle(16f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(game.system.label, style = redesignBody(13f, 500, RedesignMuted), maxLines = 1)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                Text(if (issue.key == "surprise") "Surprise me" else "Play", style = redesignTitle(18f, 700, accent), modifier = Modifier.clickable(onClick = onLaunch))
                if (issue.playlist != null) Text("Options", style = redesignTitle(18f, 600), modifier = Modifier.clickable(onClick = onOptions))
            }
        }
    }
}

private fun issueNumber(issue: RackIssue, playtime: Map<String, PlaytimeEntry>): String {
    val sessions = issue.games.sumOf { playtime["game:${it.id}"]?.sessions ?: 0 }.coerceAtLeast(1)
    return "%03d".format(sessions)
}

private data class CoverTurnPose(val x: Float, val y: Float, val scale: Float, val rotation: Float, val alpha: Float)

private fun coverTurnPose(turn: Float, returning: Boolean): CoverTurnPose {
    val t = turn.coerceIn(0f, 1f)
    return if (!returning) {
        if (t <= 0.32f) {
            val u = if (t <= 0f) 0f else t / 0.32f
            CoverTurnPose(30f * u, -22f * u, 1f + 0.07f * u, -12f * u, 1f)
        } else {
            val u = (t - 0.32f) / 0.68f
            CoverTurnPose(30f + 120f * u, -22f + 12f * u, 1.07f + 0.21f * u, -12f - 56f * u, 1f - u)
        }
    } else {
        if (t >= 0.68f) {
            val u = (t - 0.68f) / 0.32f
            CoverTurnPose(20f + 130f * u, -22f + 12f * u, 1.06f + 0.22f * u, -10f - 58f * u, 1f - u)
        } else {
            val u = t / 0.68f
            CoverTurnPose(20f * u, -22f * u, 1f + 0.06f * u, -10f * u, u.coerceAtLeast(0.001f).let { if (t == 0f) 1f else it })
        }
    }
}
