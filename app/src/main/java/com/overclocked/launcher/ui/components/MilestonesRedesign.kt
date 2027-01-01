package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.PlaySessions
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftPoints
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private enum class MsSection { GAMES, ACCOUNT, CATEGORIES }
private enum class MsSortMode(val label: String) { RECENT("Recently played"), CLOSEST("Closest to next milestone"), AZ("A to Z") }

@Composable
internal fun MilestonesRedesign(
    playtime: Map<String, PlaytimeEntry>,
    games: List<GameEntry>,
    beatenGameIds: Set<String>,
    gameArtwork: Map<String, String>,
    milestoneStates: List<Milestones.State>?,
    comebackGameIds: Set<String>,
    gameFirstSeen: Map<String, Long>,
    trackingStartMs: Long,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit,
    onOpenAccounts: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val states = milestoneStates ?: remember(playtime, games, beatenGameIds) { Milestones.evaluate(playtime, games, beatenGameIds) }
    val raPoints by RiftPoints.raPoints.collectAsState()
    var section by remember { mutableStateOf(MsSection.GAMES) }
    var sort by remember { mutableStateOf(MsSortMode.RECENT) }
    var tier by remember { mutableStateOf(Milestones.Tier.CHASE) }
    var detailGameId by remember { mutableStateOf<String?>(null) }
    var detailFilter by remember { mutableIntStateOf(0) }
    var focusedState by remember { mutableStateOf<Milestones.State?>(null) }
    val firstFocus = remember { FocusRequester() }
    val ochq by com.overclocked.launcher.data.Ochq.state.collectAsState()
    var seenUnlocks by remember { mutableStateOf<Set<String>?>(null) }
    val unlockQueue = remember { androidx.compose.runtime.mutableStateListOf<Milestones.State>() }
    var playingUnlock by remember { mutableStateOf<Milestones.State?>(null) }
    LaunchedEffect(states) {
        val unlockedIds = states.filter { it.unlocked }.map { it.def.id }.toSet()
        val previous = seenUnlocks
        if (previous == null) seenUnlocks = unlockedIds
        else {
            states.filter { it.unlocked && it.def.id !in previous && unlockQueue.none { queued -> queued.def.id == it.def.id } && playingUnlock?.def?.id != it.def.id }
                .forEach { unlockQueue.add(it) }
            seenUnlocks = unlockedIds
        }
    }
    LaunchedEffect(playingUnlock, unlockQueue.size) {
        if (playingUnlock == null && unlockQueue.isNotEmpty()) playingUnlock = unlockQueue.removeAt(0)
    }

    val playedDays = remember(playtime) {
        playtime.entries.filter { it.key.startsWith("game:") && it.value.sessions > 0 }.flatMap { it.value.playedDays }.toSet()
    }
    val today = System.currentTimeMillis() / 86_400_000L
    val streak = PlaySessions.currentStreak(playedDays, today)
    val bestStreak = remember(playedDays) {
        val days = playedDays.sorted()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        days.forEach { day ->
            run = if (day == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = day
        }
        best
    }
    val next = Milestones.nextMilestone(states)
    val unlocked = states.count { it.unlocked }
    val milestonePoints = Milestones.totalPoints(states)
    val points = milestonePoints + raPoints
    val overallPercent = if (states.isEmpty()) 0 else unlocked * 100 / states.size

    data class GameRow(val game: GameEntry, val states: List<Milestones.State>, val percent: Int, val lastPlayed: Long)
    val rows = remember(games, playtime, states, comebackGameIds, gameFirstSeen, trackingStartMs) {
        val backlogEarned = states.firstOrNull { it.def.id == "backlog-breaker" }?.unlocked == true
        games.map { game ->
            val entry = playtime["game:${game.id}"]
            val firstSeen = gameFirstSeen[game.id] ?: 0L
            val backlogAgeDays = if (firstSeen > 0L && (entry?.sessions ?: 0) == 0) {
                ((System.currentTimeMillis() - maxOf(firstSeen, trackingStartMs)) / 86_400_000L).toInt().coerceAtLeast(0)
            } else 0
            val gameStates = Milestones.forGame(
                entry, game.title,
                Milestones.GameMilestoneExtras(
                    comebackEarned = game.id in comebackGameIds,
                    backlogEarned = backlogEarned && (entry?.sessions ?: 0) > 0 && firstSeen > 0L &&
                        ((entry?.lastPlayedEpochMs ?: 0L) - maxOf(firstSeen, trackingStartMs)) >= 90L * 86_400_000L,
                    backlogAgeDays = backlogAgeDays,
                ),
            )
            GameRow(game, gameStates, Milestones.percentOf(gameStates), entry?.lastPlayedEpochMs ?: 0L)
        }
    }
    val sortedRows = remember(rows, sort) {
        when (sort) {
            MsSortMode.RECENT -> rows.sortedByDescending { it.lastPlayed }
            MsSortMode.CLOSEST -> rows.sortedByDescending { row -> row.states.filter { !it.unlocked }.maxOfOrNull { it.progressFraction } ?: 0f }
            MsSortMode.AZ -> rows.sortedBy { it.game.title.lowercase() }
        }
    }
    val detail = rows.firstOrNull { it.game.id == detailGameId }

    BackHandler(enabled = detailGameId != null) { detailGameId = null }
    LaunchedEffect(Unit) {
        onRegisterEntryClaim {
            runCatching { firstFocus.requestFocus(); true }.getOrDefault(false)
        }
    }

    val totalMinutes = playtime.entries.filter { it.key.startsWith("game:") }.sumOf { it.value.totalMinutes }
    val timeSpent = states.firstOrNull { it.def.id == "total-10" } ?: next
    val hoursPlayed = totalMinutes / 60f
    Column(modifier.fillMaxSize().padding(horizontal = canvasPx(64f)).padding(bottom = canvasPx(56f))) {
        if (detail == null) {
            val overviewHeader: @Composable () -> Unit = {
            Column {
            Spacer(Modifier.height(canvasPx(16f)))
            playingUnlock?.let { unlocked ->
                UnlockCelebration(
                    state = unlocked,
                    reduce = reduce,
                    onFinished = { playingUnlock = null },
                )
            }
            // Size-up (Dec 31): top stat row 78 -> 128 canvas px tall,
            // type/rings scaled with it; game grid below keeps ~2.5 rows.
            Row(
                Modifier.fillMaxWidth().height(canvasPx(156f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.width(canvasPx(470f)), verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(overallPercent, sizePx = 136f)
                    Spacer(Modifier.width(canvasPx(18f)))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$unlocked", style = redesignTitle(72f, 600))
                            Text(" / ${states.size}", style = redesignTitle(42f, 500, RedesignMuted), modifier = Modifier.padding(bottom = canvasPx(10f)))
                        }
                        Text("milestone types unlocked", style = redesignBody(24f, 500, RedesignMuted))
                    }
                }
                StatDivider()
                Row(Modifier.width(canvasPx(340f)), verticalAlignment = Alignment.CenterVertically) {
                    FlameMark()
                    Spacer(Modifier.width(canvasPx(14f)))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$streak", style = redesignTitle(72f, 600))
                            Text(" days", style = redesignTitle(42f, 500, RedesignMuted), modifier = Modifier.padding(bottom = canvasPx(10f)))
                        }
                        Text("Current streak · Best $bestStreak", style = redesignBody(23f, 500, RedesignMuted))
                    }
                }
                StatDivider()
                Row(Modifier.width(canvasPx(560f)).clickable { section = MsSection.ACCOUNT }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (next?.def?.id == "total-10") "NEXT CLOSEST · +${next.def.points} PTS" else "TIME WELL SPENT",
                            style = redesignMono(19f, 700, accent),
                        )
                        Text("Time Well Spent", style = redesignTitle(42f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            timeSpent?.progressText?.ifBlank { null }?.let { "$it · ${timeSpent.remainingText}" }
                                ?: "${"%.1f".format(hoursPlayed)} hrs played",
                            style = redesignBody(24f, 500, RedesignMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ProgressRing(((timeSpent?.progressFraction ?: 1f) * 100).toInt(), sizePx = 106f)
                }
                StatDivider()
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("%,d".format(points), style = redesignTitle(72f, 600))
                    Text("Rift points", style = redesignBody(24f, 500, RedesignMuted))
                    Text("Milestones %,d · Achievements %,d".format(milestonePoints, raPoints), style = redesignMono(15f, 600, RedesignMuted))
                }
            }
            RedesignHairline()
            Spacer(Modifier.height(canvasPx(8f)))
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), verticalAlignment = Alignment.CenterVertically) {
                RedesignUnderlineTabs(
                    labels = listOf("Your games", "Account milestones", "All categories"),
                    selected = section.ordinal,
                    onSelect = { section = MsSection.entries[it] },
                    modifier = Modifier.fillMaxWidth(),
                    fontPx = 19f,
                    gapPx = 22f,
                )
            }
            if (section == MsSection.GAMES) {
                Row(Modifier.fillMaxWidth().height(canvasPx(44f)), verticalAlignment = Alignment.CenterVertically) {
                    Text("SORT", style = redesignMono(14f))
                    Spacer(Modifier.width(canvasPx(12f)))
                    RedesignUnderlineTabs(MsSortMode.entries.map { it.label }, sort.ordinal, { sort = MsSortMode.entries[it] }, fontPx = 17f, gapPx = 18f)
                }
            } else if (section == MsSection.ACCOUNT) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        if (ochq.linked) "${ochq.username ?: "Signed in"} · ${if (ochq.syncing) "Syncing" else "Synced"}"
                        else "Overclocked HQ",
                        style = redesignTitle(15f, 600, accent),
                        modifier = Modifier.clickable(onClick = onOpenAccounts),
                    )
                }
            }
            RedesignHairline()
            Spacer(Modifier.height(canvasPx(12f)))
            }
            }
            if (section == MsSection.GAMES && sortedRows.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    state = rememberLazyGridState(),
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                    verticalArrangement = Arrangement.spacedBy(canvasPx(22f)),
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = canvasPx(36f)),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) { overviewHeader() }
                    itemsIndexed(sortedRows, key = { _, row -> row.game.id }) { index, row ->
                        val nextGame = row.states.filter { !it.unlocked }.maxByOrNull { it.progressFraction }
                        GameProgressCard(
                            title = row.game.title,
                            subtitle = "${row.game.system.label} · ${row.percent}% complete",
                            detail = nextGame?.let { "${it.progressText} to ${it.def.title}" },
                            artPath = gameArtwork[row.game.id],
                            percent = row.percent,
                            focusRequester = if (index == 0) firstFocus else null,
                            onClick = { detailGameId = row.game.id },
                            landscape = true,
                        )
                    }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    overviewHeader()
                    if (section == MsSection.GAMES) {
                        Text("No games yet. Link a ROM folder to start tracking milestones.", style = redesignBody(18f, 500, RedesignMuted), modifier = Modifier.focusRequester(firstFocus).clickable { })
                    } else {
                        val pool = if (section == MsSection.ACCOUNT) {
                            states.filter { it.def.category != Milestones.Category.PER_GAME }
                        } else states
                        if (section == MsSection.ACCOUNT) {
                            Row(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                                Column(Modifier.width(canvasPx(380f)).padding(end = canvasPx(44f))) {
                                    Text("ACROSS YOUR ENTIRE LIBRARY", style = redesignMono(14f, 600, accent))
                                    Text("Across all your games.", style = redesignTitle(34f, 600))
                                    Spacer(Modifier.height(canvasPx(12f)))
                                    Text("Account milestones track your habits and library across all consoles. They connect to your Overclocked HQ account.", style = redesignBody(18f, 500, RedesignMuted))
                                    Spacer(Modifier.height(canvasPx(24f)))
                                    Text("%,d".format(points), style = redesignTitle(48f, 600))
                                    Text("Rift points", style = redesignBody(18f, 500, RedesignMuted))
                                    Spacer(Modifier.height(canvasPx(16f)))
                                    Text("Honest by design", style = redesignMono(14f, 600, RedesignSecondary))
                                    Text("Milestones use only what Rift tracks: playtime, sessions, days played, beaten flags, favorites, playlists, and your library. Rift cannot see inside a game. Earned badges stay earned.", style = redesignBody(17f, 500, RedesignMuted))
                                }
                                Column(Modifier.weight(1f)) {
                                    RedesignUnderlineTabs(Milestones.Tier.entries.map { it.label }, tier.ordinal, { tier = Milestones.Tier.entries[it] }, fontPx = 19f)
                                    Spacer(Modifier.height(canvasPx(12f)))
                                    val shownAccount = pool.filter { it.def.tier == tier }
                                    shownAccount.chunked(2).forEachIndexed { rowIndex, pair ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(28f))) {
                                            pair.forEachIndexed { col, state ->
                                                Box(Modifier.weight(1f)) { MilestoneRow(state, if (rowIndex == 0 && col == 0) firstFocus else null) }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                        RedesignUnderlineTabs(Milestones.Tier.entries.map { it.label }, tier.ordinal, { tier = Milestones.Tier.entries[it] }, fontPx = 16f)
                        Spacer(Modifier.height(canvasPx(12f)))
                        val shown = pool.filter { it.def.tier == tier }
                        if (shown.isEmpty()) Text("No milestones in this group.", style = redesignBody(18f, 500, RedesignMuted))
                        shown.chunked(3).forEachIndexed { rowIndex, triple ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(22f))) {
                                triple.forEachIndexed { col, state ->
                                    Box(Modifier.weight(1f)) { MilestoneRow(state, if (rowIndex == 0 && col == 0) firstFocus else null) }
                                }
                                repeat(3 - triple.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        }
                        Spacer(Modifier.height(canvasPx(12f)))
                        Text(
                            "Honest by design. Milestones use only what Rift tracks. Rift cannot see inside a game, and earned badges stay earned.",
                            style = redesignBody(15f, 500, RedesignMuted),
                        )
                    }
                }
            }
            ModalHints(
                listOf(
                    ControllerHint("D-pad", "Move"),
                    ControllerHint("A", "Select"),
                    ControllerHint("B", "Back"),
                    ControllerHint("LB RB", "Milestone sections"),
                ),
            )
        } else {
            MilestoneDetail(
                title = detail.game.title,
                artPath = gameArtwork[detail.game.id],
                states = detail.states,
                filter = detailFilter,
                onFilter = { detailFilter = it },
                focused = focusedState,
                onFocus = { focusedState = it },
                firstFocus = firstFocus,
            )
        }
    }
}

@Composable
private fun SummaryStat(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = redesignTitle(28f, 700, accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = redesignBody(14f, 500, RedesignMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ProgressRing(percent: Int, modifier: Modifier = Modifier, animate: Boolean = true, sizePx: Float = 54f) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val target = (percent.coerceIn(0, 100)) / 100f
    val fillAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(target, animate, reduce) {
        if (!animate || reduce) {
            fillAnim.snapTo(target)
        } else {
            fillAnim.animateTo(target, tween(if (opened) 500 else 900, easing = RedesignEase))
        }
        opened = true
    }
    val fill = fillAnim.value
    val strokeFrac = when {
        sizePx >= 110f -> 0.05f
        sizePx >= 70f -> 0.06f
        else -> 0.08f
    }
    val strokePx = with(androidx.compose.ui.platform.LocalDensity.current) { canvasPx(sizePx * strokeFrac).toPx() }
    val done = percent >= 100
    val ringColor = if (done) RedesignOk else accent
    Box(modifier.size(canvasPx(sizePx)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color.White.copy(alpha = 0.11f), -90f, 360f, false, style = Stroke(strokePx, cap = StrokeCap.Round))
            drawArc(ringColor, -90f, 360f * fill, false, style = Stroke(strokePx, cap = StrokeCap.Round))
        }
        Text("$percent%", style = redesignTitle(if (sizePx >= 110f) 32f else if (sizePx >= 70f) 21f else 14f, 600, RedesignText))
    }
}

@Composable
private fun FlameMark() {
    val accent = LocalAccentColor.current
    Canvas(Modifier.size(canvasPx(86f))) {
        val stroke = Stroke(width = size.minDimension * 0.08f, cap = StrokeCap.Round)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.50f, size.height * 0.08f)
            cubicTo(size.width * 0.78f, size.height * 0.32f, size.width * 0.86f, size.height * 0.52f, size.width * 0.72f, size.height * 0.78f)
            cubicTo(size.width * 0.62f, size.height * 0.94f, size.width * 0.38f, size.height * 0.94f, size.width * 0.28f, size.height * 0.78f)
            cubicTo(size.width * 0.12f, size.height * 0.50f, size.width * 0.28f, size.height * 0.30f, size.width * 0.50f, size.height * 0.08f)
            close()
        }
        drawPath(path, accent, style = stroke)
    }
}

@Composable
internal fun GameProgressCard(
    title: String,
    subtitle: String,
    artPath: String?,
    percent: Int,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    detail: String? = null,
    landscape: Boolean = false,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, 384)
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusOutline(focused = focused)
            .clickable(onClick = onClick)
            .focusable(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(canvasPx(174f))
                .clip(RoundedCornerShape(canvasPx(16f)))
                .background(Color(0xFF1C1B21))
                .redesignFocusLift(focused),
        ) {
            if (art != null) {
                androidx.compose.foundation.Image(art, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.height(canvasPx(8f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = redesignTitle(26f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = redesignBody(18f, 500, RedesignMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail != null) Text(detail, style = redesignBody(16f, 500, RedesignMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ProgressRing(percent, sizePx = 49f)
        }
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.padding(horizontal = canvasPx(28f)).width(canvasPx(1f)).height(canvasPx(140f)).background(RedesignLine))
}

@Composable
private fun MilestoneRow(state: Milestones.State, focus: FocusRequester?) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .redesignFocusLift(focused, 2f, 1f)
            .clickable { }
            .padding(vertical = canvasPx(12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MilestoneBadge(state.def, state.unlocked, state.progressFraction, canvasPx(48f))
        Spacer(Modifier.width(canvasPx(12f)))
        Column(Modifier.weight(1f)) {
            Text(state.def.title, style = redesignTitle(20f, 600, if (state.unlocked) RedesignOk else RedesignText))
            Text(state.def.description, style = redesignBody(14f, 500, RedesignMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (state.unlocked) "Earned" else state.progressText, style = redesignBody(14f, 500, RedesignSecondary))
        }
        Text("+${state.def.points} pts", style = redesignTitle(16f, 700, accent))
    }
    RedesignHairline()
}

@Composable
private fun MilestoneDetail(
    title: String,
    artPath: String?,
    states: List<Milestones.State>,
    filter: Int,
    onFilter: (Int) -> Unit,
    focused: Milestones.State?,
    onFocus: (Milestones.State) -> Unit,
    firstFocus: FocusRequester,
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artPath, 512)
    val shown = when (filter) {
        1 -> states.filter { it.unlocked }
        2 -> states.filter { !it.unlocked }
        else -> states
    }
    Box(Modifier.fillMaxSize().background(Color(0xF2121116))) {
        if (art != null) {
            androidx.compose.foundation.Image(
                art, null, Modifier.fillMaxSize().graphicsLayer { alpha = 0.18f },
                contentScale = ContentScale.Crop,
            )
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth().height(canvasPx(200f)), verticalAlignment = Alignment.CenterVertically) {
                    if (art != null) androidx.compose.foundation.Image(art, title, Modifier.size(canvasPx(330f), canvasPx(180f)).clip(RoundedCornerShape(canvasPx(16f))), contentScale = ContentScale.Crop)
                    Spacer(Modifier.width(canvasPx(34f)))
                    Column(Modifier.weight(1f)) {
                        Text("Your games", style = redesignBody(17f, 600, RedesignMuted))
                        Text(title, style = redesignTitle(44f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(canvasPx(18f)))
                        Text("${states.count { it.unlocked }} / ${states.size} milestones earned", style = redesignBody(18f, 500, RedesignMuted))
                    }
                    ProgressRing(Milestones.percentOf(states), sizePx = 116f)
                    Spacer(Modifier.width(canvasPx(18f)))
                    Column {
                        Text("${states.count { it.unlocked }} / ${states.size}", style = redesignTitle(44f, 600))
                        Text("milestones earned", style = redesignBody(18f, 500, RedesignMuted))
                        Text("${states.filter { it.unlocked }.sumOf { it.def.points }} / ${states.sumOf { it.def.points }} pts", style = redesignBody(16f, 600, LocalAccentColor.current))
                    }
                }
                Spacer(Modifier.height(canvasPx(12f)))
                RedesignUnderlineTabs(listOf("All ${states.size}", "Earned ${states.count { it.unlocked }}", "Locked ${states.count { !it.unlocked }}"), filter, onFilter, fontPx = 16f)
                Spacer(Modifier.height(canvasPx(12f)))
                if (shown.isEmpty()) {
                    Text(if (filter == 1) "No earned milestones yet." else "Nothing in this filter.", style = redesignBody(18f, 500, RedesignMuted))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                        verticalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        itemsIndexed(shown, key = { _, state -> state.def.id }) { index, state ->
                            var focusedNow by remember { mutableStateOf(false) }
                            Column(
                                Modifier
                                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                                    .focusOutline(focused = focusedNow)
                                    .clickable { onFocus(state) }
                                    .onFocusChanged { focusedNow = it.isFocused || it.hasFocus; if (focusedNow) onFocus(state) }
                                    .padding(canvasPx(12f)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Size-up (Dec 31): badge 76 -> 132 canvas px,
                                // title 14 -> 19, progress 12 -> 16. Same layout.
                                MilestoneBadge(state.def, state.unlocked, state.progressFraction, canvasPx(132f))
                                Spacer(Modifier.height(canvasPx(10f)))
                                Text(state.def.title, style = redesignTitle(19f, 600, if (state.unlocked) RedesignOk else RedesignText), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(canvasPx(4f)))
                                Text(if (state.unlocked) "Earned" else state.progressText, style = redesignBody(16f, 500, RedesignMuted), maxLines = 1)
                            }
                        }
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(RedesignLine))
            Column(Modifier.width(canvasPx(340f)).padding(start = canvasPx(24f))) {
                val item = focused ?: shown.firstOrNull()
                if (item == null) {
                    Text("Select a milestone.", style = redesignBody(18f, 500, RedesignMuted))
                } else {
                    MilestoneBadge(item.def, item.unlocked, item.progressFraction, canvasPx(132f))
                    Spacer(Modifier.height(canvasPx(14f)))
                    Text("+${item.def.points} pts", style = redesignTitle(24f, 700, LocalAccentColor.current))
                    Text(item.def.title, style = redesignTitle(30f, 700))
                    Spacer(Modifier.height(canvasPx(10f)))
                    Text(item.def.description, style = redesignBody(18f, 500, RedesignSecondary))
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text("Progress  ${if (item.unlocked) "Earned" else item.progressText}", style = redesignBody(17f, 500, RedesignText))
                    Text("Status  ${if (item.unlocked) "Earned" else "Locked"}", style = redesignBody(17f, 500, RedesignText))
                    Text("Remaining  ${item.remainingText.ifBlank { if (item.unlocked) "None" else item.progressText }}", style = redesignBody(17f, 500, RedesignMuted))
                }
            }
        }
    }
}

@Composable
private fun UnlockCelebration(
    state: Milestones.State,
    reduce: Boolean,
    onFinished: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val ring = remember { androidx.compose.animation.core.Animatable(state.progressFraction.coerceIn(0f, 1f)) }
    val counted = remember { androidx.compose.animation.core.Animatable(0f) }
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    var green by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var showLine by remember { mutableStateOf(false) }
    LaunchedEffect(state.def.id) {
        if (reduce) {
            ring.snapTo(1f)
            green = true
            checked = true
            counted.snapTo(state.def.points.toFloat())
            showLine = true
            bounce.snapTo(1f)
        } else {
            // Prototype unlock: close the ring, then the badge scales .82 to 1.12 to 1 over 650ms
            // with the peak at 55%, while points count up over 500ms.
            ring.animateTo(1f, tween(900, easing = RedesignEase))
            green = true
            checked = true
            showLine = true
            bounce.snapTo(0.82f)
            kotlinx.coroutines.coroutineScope {
                launch { counted.animateTo(state.def.points.toFloat(), tween(500, easing = RedesignEase)) }
                launch {
                    bounce.animateTo(1.12f, tween(358, easing = RedesignEase))
                    bounce.animateTo(1f, tween(292, easing = RedesignEase))
                }
            }
        }
        onFinished()
    }
    val strokePx = with(androidx.compose.ui.platform.LocalDensity.current) { canvasPx(4f).toPx() }
    Row(
        Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }.padding(vertical = canvasPx(8f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(canvasPx(54f)), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(Color.White.copy(alpha = 0.08f), -90f, 360f, false, style = Stroke(strokePx, cap = StrokeCap.Round))
                drawArc(if (green) RedesignOk else accent, -90f, 360f * ring.value, false, style = Stroke(strokePx, cap = StrokeCap.Round))
            }
            Text(if (checked) "✓" else "Lock", style = redesignMono(11f, 700, if (checked) RedesignOk else RedesignMuted))
        }
        Spacer(Modifier.width(canvasPx(12f)))
        Column {
            if (showLine) Text("Unlocked ${state.def.title}", style = redesignTitle(16f, 700, RedesignOk))
            Text("+${counted.value.toInt()} pts", style = redesignTitle(16f, 700, accent))
        }
    }
}
