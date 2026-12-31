package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private data class RackIssue(
    val key: String,
    val title: String,
    val subtitle: String,
    val games: List<GameEntry>,
    val auto: Boolean,
    val playlist: Playlist?,
    val number: String,
)

@Composable
internal fun PlaylistsRedesign(
    favorites: PlaylistCollection.Auto,
    collections: List<PlaylistCollection>,
    allGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameMetadata: Map<String, GameMetadata> = emptyMap(),
    userName: String = "",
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
            add(RackIssue(favorites.key, favorites.title, favorites.subtitle, favorites.games, true, null, "036"))
            add(RackIssue("surprise", "Surprise me", "One random game from your whole library.", allGames, true, null, "109"))
            collections.forEachIndexed { index, collection ->
                val number = when (collection.key) {
                    "continue" -> "071"
                    "most-played" -> "092"
                    else -> "%03d".format(120 + index)
                }
                add(
                    RackIssue(
                        collection.key, collection.title, collection.subtitle, collection.games,
                        collection is PlaylistCollection.Auto,
                        (collection as? PlaylistCollection.User)?.playlist,
                        number,
                    ),
                )
            }
        }
    }
    var selected by remember { mutableIntStateOf(0) }
    val safe = selected.coerceIn(0, (issues.size - 1).coerceAtLeast(0))
    val issue = issues.getOrNull(safe)
    val coverFocus = remember { FocusRequester() }
    val reduce = LocalReduceEffects.current
    val turn = remember { Animatable(0f) }
    var returning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var surprisePick by remember { mutableStateOf(allGames.randomOrNull()) }
    var surpriseRoll by remember { mutableIntStateOf(0) }

    fun rollSurprise() {
        if (allGames.isEmpty()) return
        val next = if (allGames.size == 1) allGames.first() else allGames.filter { it.id != surprisePick?.id }.random()
        surprisePick = next
        surpriseRoll++
    }

    fun openIssue() {
        val current = issue ?: return
        if (current.key == "surprise") {
            surprisePick?.let(onOpenGame)
            return
        }
        val collection = when (current.key) {
            favorites.key -> favorites
            else -> collections.firstOrNull { it.key == current.key }
        } ?: return
        if (reduce) onOpenCollection(collection) else scope.launch {
            turn.animateTo(1f, tween(430, easing = RedesignEase))
            onOpenCollection(collection)
            turn.snapTo(0f)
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

    val issueFocus = remember { FocusRequester() }
    LaunchedEffect(openCollection) {
        if (openCollection != null) {
            val index = issues.indexOfFirst { it.key == openCollection.key }
            if (index >= 0) selected = index
        }
    }
    LaunchedEffect(openCollection?.key) {
        onRegisterEntryClaim {
            val target = if (openCollection != null) issueFocus else coverFocus
            runCatching { target.requestFocus(); true }.getOrDefault(false)
        }
    }
    BackHandler(enabled = openCollection != null) { closeIssue() }
    BackHandler(enabled = openCollection == null) { onBack() }

    if (issue == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No playlists yet.", style = redesignBody(18f, 500, RedesignMuted))
        }
        return
    }

    val coverGame = if (issue.key == "surprise") surprisePick else issue.games.firstOrNull()
    Box(modifier.fillMaxSize().background(Color(0xFF121116))) {
        if (openCollection == null) {
            Row(
                Modifier.fillMaxSize().padding(start = canvasPx(64f), end = canvasPx(64f), top = canvasPx(8f), bottom = canvasPx(88f)),
                horizontalArrangement = Arrangement.spacedBy(canvasPx(56f)),
            ) {
                IssueEditorial(issue, playtime, Modifier.width(canvasPx(500f)).fillMaxHeight())
                IssueCover(
                    issue = issue,
                    coverGame = coverGame,
                    artPath = coverGame?.let { gameArtwork[it.id] },
                    thumbs = issue.games.take(3).mapNotNull { gameArtwork[it.id] },
                    userName = userName,
                    surprise = issue.key == "surprise",
                    roll = surpriseRoll,
                    focusRequester = coverFocus,
                    onOpen = { openIssue() },
                    turn = turn.value,
                    returning = returning,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                IssueIndex(
                    issues = issues,
                    selected = safe,
                    onSelect = { selected = it },
                    onOpen = { index ->
                        selected = index
                        if (issues[index].key == "surprise") surprisePick?.let(onOpenGame) else {
                            val next = issues[index]
                            val collection = when (next.key) {
                                favorites.key -> favorites
                                else -> collections.firstOrNull { it.key == next.key }
                            }
                            if (collection != null) onOpenCollection(collection)
                        }
                    },
                    onSurpriseFocus = { rollSurprise() },
                    onNewPlaylist = onNewPlaylist,
                    modifier = Modifier.width(canvasPx(430f)).fillMaxHeight(),
                )
            }
            ModalHints(
                listOf(
                    ControllerHint("D-pad", "Navigate"),
                    ControllerHint("A", "Open issue"),
                    ControllerHint("Y", "Options"),
                    ControllerHint("B", "Back"),
                ),
                Modifier.align(Alignment.BottomStart).padding(start = canvasPx(64f), bottom = canvasPx(28f)),
            )
        } else {
            IssueContents(
                issue = issue,
                issues = issues,
                selected = safe,
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameMetadata = gameMetadata,
                onSelect = { index ->
                    selected = index
                    val next = issues[index]
                    if (next.key == "surprise") return@IssueContents
                    val collection = when (next.key) {
                        favorites.key -> favorites
                        else -> collections.firstOrNull { it.key == next.key }
                    }
                    if (collection != null) onOpenCollection(collection)
                },
                onOpenGame = onOpenGame,
                onLaunch = {
                    if (issue.key == "surprise") surprisePick?.let(onLaunchGame) else issue.games.firstOrNull()?.let(onLaunchGame)
                },
                onSurprise = { surprisePick?.let(onOpenGame) },
                firstFocus = issueFocus,
            )
        }
    }
}

@Composable
private fun IssueEditorial(issue: RackIssue, playtime: Map<String, PlaytimeEntry>, modifier: Modifier) {
    val accent = LocalAccentColor.current
    val minutes = issue.games.sumOf { playtime["game:${it.id}"]?.totalMinutes ?: 0 }
    val month = LocalDate.now().month.getDisplayName(TextStyle.FULL, Locale.US).uppercase(Locale.US)
    Column(modifier.padding(top = canvasPx(6f))) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(14f))) {
            Text("PLAYLISTS", style = redesignMono(15f))
            Box(Modifier.size(canvasPx(4f)).background(RedesignMuted, RoundedCornerShape(99.dp)))
            Text("ISSUE ${issue.number}", style = redesignMono(15f, 600, accent))
            if (issue.auto) {
                Box(Modifier.size(canvasPx(4f)).background(RedesignMuted, RoundedCornerShape(99.dp)))
                Text("AUTO", style = redesignMono(15f))
            }
        }
        Spacer(Modifier.height(canvasPx(22f)))
        Text(issue.title, style = redesignTitle(112f, 700), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(canvasPx(16f)))
        Text(issue.subtitle, style = redesignBody(26f, 500, RedesignSecondary), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(canvasPx(28f)))
        RedesignHairline()
        Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(26f)), horizontalArrangement = Arrangement.spacedBy(canvasPx(48f))) {
            StatBlock("GAMES", "${issue.games.size}")
            StatBlock("TOTAL TIME", formatPlaytime(minutes))
            StatBlock("LAST PLAYED", lastPlayedLabel(issue.games, playtime))
        }
        RedesignHairline()
        Spacer(Modifier.height(canvasPx(28f)))
        Text("CONTENTS", style = redesignMono(15f))
        Spacer(Modifier.height(canvasPx(12f)))
        issue.games.take(4).forEachIndexed { index, game ->
            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(16f)), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(index + 1), style = redesignMono(17f, 600, accent), modifier = Modifier.width(canvasPx(28f)))
                Spacer(Modifier.width(canvasPx(16f)))
                Text(game.title, style = redesignBody(24f, 500, RedesignSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Canvas(Modifier.weight(1f).padding(horizontal = canvasPx(12f)).height(canvasPx(8f))) {
                    val y = size.height * 0.7f
                    var x = 0f
                    while (x < size.width) {
                        drawCircle(Color.White.copy(alpha = 0.18f), radius = 1.4f, center = Offset(x, y))
                        x += 8f
                    }
                }
                Text("p.${(index + 1) * 2}", style = redesignMono(15f, 500, RedesignMuted))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(14f))) {
            Text("P. ${issue.number}", style = redesignMono(13f, 600, RedesignMuted))
            Box(Modifier.size(canvasPx(4f)).background(RedesignMuted, RoundedCornerShape(99.dp)))
            Text("$month ${LocalDate.now().year}", style = redesignMono(13f, 600, RedesignMuted))
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    val accent = LocalAccentColor.current
    Column {
        Text(label, style = redesignMono(13f))
        Spacer(Modifier.height(canvasPx(8f)))
        Text(value, style = redesignTitle(38f, 600, accent))
    }
}

@Composable
private fun IssueCover(
    issue: RackIssue,
    coverGame: GameEntry?,
    artPath: String?,
    thumbs: List<String>,
    userName: String,
    surprise: Boolean,
    roll: Int,
    focusRequester: FocusRequester,
    onOpen: () -> Unit,
    turn: Float,
    returning: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, 720)
    val thumbArts = thumbs.map { rememberArtworkBitmap(context, it, 96) }
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    val density = LocalDensity.current.density
    val month = LocalDate.now().month.getDisplayName(TextStyle.FULL, Locale.US).uppercase(Locale.US)
    val extra = (issue.games.size - 3).coerceAtLeast(0)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val coverH = (maxHeight - canvasPx(8f)).coerceAtLeast(canvasPx(520f))
        val coverW = coverH * (530f / 724f)
        Box(
            Modifier
                .width(coverW)
                .height(coverH)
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
                .shadow(canvasPx(24f), RoundedCornerShape(canvasPx(6f)))
                .clip(RoundedCornerShape(canvasPx(6f)))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(canvasPx(6f)))
                .background(Color(0xFF1C1B21))
                .focusOutline()
                .clickable(onClick = onOpen),
        ) {
            if (art != null) Image(art, issue.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(canvasPx(14f))
                    .fillMaxHeight()
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.25f)),
                        ),
                    ),
            )
            Column(Modifier.fillMaxSize().padding(canvasPx(22f))) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("RIFT", style = redesignTitle(28f, 700, Color.White))
                        Text("MONTHLY", style = redesignMono(12f, 700, Color.White))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("ISSUE ${issue.number}", style = redesignMono(12f, 700, Color.White))
                        Text("$month ${LocalDate.now().year}", style = redesignMono(11f, 600, Color.White))
                        Text("FREE WITH RIFT", style = redesignMono(10f, 600, Color.White.copy(alpha = 0.8f)))
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(issue.title.uppercase(Locale.US), style = redesignTitle(64f, 700, Color.White), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (surprise) Text(coverGame?.title ?: "Shuffle", style = redesignBody(16f, 600, Color.White), maxLines = 1)
                Spacer(Modifier.height(canvasPx(10f)))
                Text("INSIDE", style = redesignMono(12f, 700, accent))
                issue.games.take(3).forEach { game ->
                    Text(game.title, style = redesignBody(16f, 600, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(canvasPx(12f)))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                    thumbArts.forEach { thumb ->
                        Box(Modifier.size(canvasPx(54f), canvasPx(72f)).clip(RoundedCornerShape(canvasPx(3f))).background(Color(0xFF121116))) {
                            if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Column(Modifier.weight(1f).background(Color.White.copy(alpha = 0.88f), RoundedCornerShape(canvasPx(4f))).padding(canvasPx(8f))) {
                        Text("SUBSCRIBER", style = redesignMono(10f, 700, Color(0xFF121116)))
                        Text(userName.ifBlank { "Rift" }, style = redesignTitle(14f, 700, Color(0xFF121116)), maxLines = 1)
                        Text("${issue.games.size} GAMES", style = redesignMono(10f, 600, Color(0xFF121116)))
                    }
                    Barcode(issue.games.size)
                }
            }
            if (extra > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = canvasPx(150f), end = canvasPx(18f)).size(canvasPx(92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val path = Path()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val spikes = 12
                        for (i in 0 until spikes * 2) {
                            val r = if (i % 2 == 0) size.minDimension / 2f else size.minDimension / 3.1f
                            val a = Math.toRadians((-90.0 + i * 180.0 / spikes))
                            val x = cx + (r * kotlin.math.cos(a)).toFloat()
                            val y = cy + (r * kotlin.math.sin(a)).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                        drawPath(path, Color(0xFFF2D24A))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PLUS!", style = redesignTitle(14f, 800, Color(0xFF121116)))
                        Text("$extra MORE", style = redesignMono(10f, 700, Color(0xFF121116)))
                        Text("INSIDE", style = redesignMono(10f, 700, Color(0xFF121116)))
                    }
                }
            }
            if (surprise) {
                Text("SHUFFLE", style = redesignMono(12f, 700, Color.White), modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(99.dp)).padding(horizontal = canvasPx(12f), vertical = canvasPx(6f)))
            }
        }
    }
}

@Composable
private fun Barcode(count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.width(canvasPx(72f)).height(canvasPx(36f)).background(Color.White)) {
            var x = 2f
            var n = count + 3
            while (x < size.width - 2f) {
                val w = if (n % 3 == 0) 3f else 1.4f
                drawRect(Color.Black, topLeft = Offset(x, 2f), size = androidx.compose.ui.geometry.Size(w, size.height - 4f))
                x += w + 1.6f
                n++
            }
        }
        Text("$count GAMES", style = redesignMono(9f, 700, Color.White))
    }
}

@Composable
private fun IssueIndex(
    issues: List<RackIssue>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpen: (Int) -> Unit,
    onSurpriseFocus: () -> Unit,
    onNewPlaylist: () -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    Column(modifier.padding(top = canvasPx(6f))) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("PICK A TAB", style = redesignMono(15f))
            Text("ISSUES", style = redesignMono(15f))
        }
        Spacer(Modifier.height(canvasPx(10f)))
        issues.forEachIndexed { index, row ->
            var focused by remember { mutableStateOf(false) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onFocusChanged {
                        val gained = it.isFocused && !focused
                        focused = it.isFocused
                        if (it.isFocused) onSelect(index)
                        if (gained && row.key == "surprise") onSurpriseFocus()
                    }
                    .graphicsLayer { translationX = if (focused && !reduce) 6f else 0f }
                    .background(if (focused) accent.copy(alpha = 0.12f) else Color.Transparent)
                    .focusOutline()
                    .clickable { onOpen(index) }
                    .padding(horizontal = canvasPx(16f), vertical = canvasPx(12f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (focused || index == selected) Box(Modifier.padding(start = canvasPx(6f)).width(canvasPx(4f)).height(canvasPx(42f)).background(accent))
                else Spacer(Modifier.width(canvasPx(10f)))
                Spacer(Modifier.width(canvasPx(12f)))
                Text(row.number, style = redesignMono(18f, 600, if (index == selected) accent else RedesignMuted), modifier = Modifier.width(canvasPx(52f)))
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = redesignTitle(34f, 600, if (index == selected || focused) RedesignText else RedesignSecondary), maxLines = 2)
                    Text("${row.games.size} GAMES · ${if (row.auto) "AUTO" else "PLAYLIST"}", style = redesignMono(15f))
                }
            }
            RedesignHairline()
        }
        Row(
            Modifier.fillMaxWidth().focusOutline().clickable(onClick = onNewPlaylist).padding(horizontal = canvasPx(18f), vertical = canvasPx(20f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("+", style = redesignTitle(34f, 400, accent), modifier = Modifier.width(canvasPx(52f)))
            Text("New playlist", style = redesignTitle(26f, 600, RedesignMuted), modifier = Modifier.weight(1f))
            Text("TAP TO CREATE", style = redesignMono(13f))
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
    gameMetadata: Map<String, GameMetadata>,
    onSelect: (Int) -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onLaunch: () -> Unit,
    onSurprise: () -> Unit,
    firstFocus: FocusRequester,
) {
    val accent = LocalAccentColor.current
    val first = firstFocus
    var focusedGame by remember { mutableStateOf(issue.games.firstOrNull()) }
    LaunchedEffect(issue.key, issue.games.size) {
        kotlinx.coroutines.delay(40)
        runCatching { first.requestFocus() }
    }
    val minutes = issue.games.sumOf { playtime["game:${it.id}"]?.totalMinutes ?: 0 }
    Box(Modifier.fillMaxSize().padding(start = canvasPx(64f), end = canvasPx(64f), bottom = canvasPx(96f))) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(canvasPx(350f)).fillMaxHeight().padding(end = canvasPx(36f))) {
                Text("PLAYLISTS", style = redesignMono(13f))
                Spacer(Modifier.height(canvasPx(14f)))
                issues.forEachIndexed { index, row ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .onFocusChanged {
                                focused = it.isFocused
                                if (it.isFocused) onSelect(index)
                            }
                            .clickable { onSelect(index) }
                            .padding(vertical = canvasPx(16f), horizontal = canvasPx(8f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (index == selected) Box(Modifier.width(canvasPx(3f)).height(canvasPx(48f)).background(accent))
                        Spacer(Modifier.width(canvasPx(12f)))
                        Text(row.number, style = redesignMono(15f, 600, if (index == selected) accent else RedesignMuted), modifier = Modifier.width(canvasPx(40f)))
                        val art = rememberArtworkBitmap(LocalContext.current, row.games.firstOrNull()?.let { gameArtwork[it.id] }, 96)
                        Box(Modifier.size(canvasPx(54f), canvasPx(76f)).clip(RoundedCornerShape(canvasPx(3f))).background(Color(0xFF1C1B21))) {
                            if (art != null) Image(art, row.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Spacer(Modifier.width(canvasPx(14f)))
                        Column {
                            Text(row.title, style = redesignTitle(24f, 600, if (index == selected || focused) RedesignText else RedesignMuted), maxLines = 1)
                            Text("${row.games.size} GAMES", style = redesignMono(13f))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Focus a tab to switch.", style = redesignBody(12f, 500, RedesignMuted))
                Text("No backing out.", style = redesignBody(12f, 500, RedesignMuted))
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(RedesignLine))
            Column(Modifier.weight(1f).padding(start = canvasPx(56f))) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("CONTENTS · ISSUE ${issue.number}", style = redesignMono(13f, 600, accent))
                        Spacer(Modifier.height(canvasPx(12f)))
                        Text(issue.title, style = redesignTitle(68f, 700))
                        Spacer(Modifier.height(canvasPx(12f)))
                        Text(issue.subtitle, style = redesignBody(20f, 500, RedesignSecondary))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(48f))) {
                        StatBlock("GAMES", "${issue.games.size}")
                        StatBlock("LOGGED", formatPlaytime(minutes))
                        StatBlock("LAST PLAYED", lastPlayedLabel(issue.games, playtime))
                    }
                }
                Spacer(Modifier.height(canvasPx(22f)))
                RedesignHairline()
                Spacer(Modifier.height(canvasPx(26f)))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(40f)),
                    verticalArrangement = Arrangement.spacedBy(canvasPx(22f)),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(issue.games, key = { _, game -> game.id }) { index, game ->
                        val art = rememberArtworkBitmap(LocalContext.current, gameArtwork[game.id], 256)
                        var focused by remember { mutableStateOf(false) }
                        val year = gameMetadata[game.id]?.releaseYear
                        val entry = playtime["game:${game.id}"]
                        Row(
                            Modifier
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) focusedGame = game
                                }
                                .focusOutline()
                                .clickable { onOpenGame(game) }
                                .padding(bottom = canvasPx(18f)),
                        ) {
                            Box(
                                Modifier
                                    .size(canvasPx(104f), canvasPx(144f))
                                    .redesignFocusLift(focused, 5f, 1.035f)
                                    .clip(RoundedCornerShape(canvasPx(4f)))
                                    .background(Color(0xFF1C1B21)),
                            ) {
                                if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Spacer(Modifier.width(canvasPx(20f)))
                            Column {
                                Text("%02d".format(index + 1), style = redesignMono(15f, 600, accent))
                                Spacer(Modifier.height(canvasPx(8f)))
                                Text(game.title, style = redesignTitle(25f, 600), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(canvasPx(10f)))
                                Text(listOfNotNull(game.system.label, year?.toString()).joinToString(" · "), style = redesignBody(17f, 500, RedesignSecondary), maxLines = 1)
                                Text(playLine(entry), style = redesignMono(14f))
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(bottom = canvasPx(8f)),
            horizontalArrangement = Arrangement.spacedBy(canvasPx(44f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            focusedGame?.let {
                Text("FOCUSED: ${it.title.uppercase(Locale.US)} · ${it.system.label.uppercase(Locale.US)}", style = redesignMono(14f))
            }
            Text("Mark as beaten", style = redesignTitle(24f, 600, RedesignSecondary))
            Text(
                if (issue.key == "surprise") "Surprise me" else "Play",
                style = redesignTitle(24f, 600, RedesignText),
                modifier = Modifier.clickable { if (issue.key == "surprise") onSurprise() else onLaunch() },
            )
        }
        ModalHints(
            listOf(
                ControllerHint("D-pad", "Navigate"),
                ControllerHint("A", "Details"),
                ControllerHint("Y", "Options"),
                ControllerHint("B", "Back to rack"),
            ),
            Modifier.align(Alignment.BottomStart),
        )
    }
}

private fun lastPlayedLabel(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): String {
    val last = games.maxOfOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L } ?: 0L
    if (last <= 0L) return "Never"
    val days = ((System.currentTimeMillis() - last) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "today"
        days == 1 -> "yesterday"
        else -> "${days}d ago"
    }
}

private fun playLine(entry: PlaytimeEntry?): String {
    if (entry == null || entry.sessions <= 0) return "Not played yet"
    val days = ((System.currentTimeMillis() - entry.lastPlayedEpochMs) / 86_400_000L).toInt()
    val whenLabel = when {
        days <= 0 -> "today"
        days == 1 -> "yesterday"
        else -> "${days}d ago"
    }
    return "${entry.sessions} played · $whenLabel"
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
            CoverTurnPose(20f * u, -22f * u, 1f + 0.06f * u, -10f * u, if (t == 0f) 1f else u.coerceAtLeast(0.001f))
        }
    }
}
