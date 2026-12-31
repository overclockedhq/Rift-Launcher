package com.overclocked.launcher.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.MainActivity
import com.overclocked.launcher.controlcenter.CcPanelState
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GamerCardStats
import com.overclocked.launcher.data.GamerCardStore
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.PlaySessions
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RiftPoints
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val GcEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val GcInk = Color(0xFFF2F1F5)
private val GcMuted = Color(0xFF8F8D99)
private val GcLine = Color.White.copy(alpha = 0.08f)
private val GcOk = Color(0xFF57C785)
private val GcGold = Color(0xFFE3B341)

data class CcGamerCardPreview(
    val name: String,
    val handle: String?,
    val founder: Boolean,
    val device: String,
    val syncedHandhelds: Int,
    val score: Int,
    val rankLabel: String?,
    val raPoints: Int?,
    val raUser: String?,
    val friends: Int?,
    val friendsOnline: Int?,
    val unread: Int?,
    val milestonesUnlocked: Int,
    val milestonesTotal: Int,
    val streak: Int,
    val bestStreak: Int,
    val nextTitle: String?,
    val nextProgress: String?,
    val nextFraction: Float,
    val riftPoints: Int,
    val retroShelf: String?,
    val achievements: List<Triple<String, String, String>>,
    val recent: List<GamerCardStats.RecentGame>,
    val gamesPlayed: Int,
    val trackedLabel: String,
)

/**
 * Control Center Gamer Card side panel. Example values from the mockup
 * are never shipped: missing data is hidden.
 */
@Composable
fun CcGamerCardPanel(
    accent: Color,
    onClose: () -> Unit,
    preview: CcGamerCardPreview? = null,
    previewSettled: Boolean = false,
) {
    val context = LocalContext.current
    val reduce = LocalReduceEffects.current || previewSettled
    val live = if (preview == null) rememberLiveGamerCard(context) else null
    val data = preview ?: live
    val root = remember { FocusRequester() }
    var focus by remember { mutableIntStateOf(0) }
    val push = remember { Animatable(if (previewSettled || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!previewSettled && !reduce) push.animateTo(1f, tween(280, easing = GcEase)) else push.snapTo(1f)
        delay(40)
        runCatching { root.requestFocus() }
    }
    if (data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading Gamer Card", style = sans(16f, 500, GcMuted))
        }
        return
    }
    val covers = data.recent.take(6)
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = push.value
                translationX = (1f - push.value) * 80.dp.toPx()
            }
            .focusRequester(root)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { if (focus in 0..5) focus = (focus - 1).coerceAtLeast(0) else if (focus in 6..8) focus = (focus - 1).coerceAtLeast(6); true }
                    Key.DirectionRight -> { if (focus in 0..5) focus = (focus + 1).coerceAtMost((covers.size - 1).coerceAtLeast(0)) else if (focus in 6..8) focus = (focus + 1).coerceAtMost(8); true }
                    Key.DirectionDown -> { if (focus in 0..5) focus = 6 + (focus / 2).coerceAtMost(2); true }
                    Key.DirectionUp -> { if (focus in 6..8) focus = intArrayOf(0, 3, 5)[focus - 6]; true }
                    Key.Back, Key.ButtonB, Key.Escape -> { onClose(); true }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        if (focus in 6..8) openSocial(context)
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(
            Modifier.fillMaxWidth().height(104.dp).padding(start = 36.dp, end = 40.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clickableNoRing(onClose), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(SallyStrokeIcons.Left, contentDescription = null, tint = GcMuted, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(18.dp))
            Text("Gamer Card", style = riftTitle(38f, 600, GcInk).copy(letterSpacing = (-0.95f).sp), modifier = Modifier.weight(1f))
            Text("NEXUS  SYNCED", style = mono(14f, 500, GcMuted, 0.08f))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 36.dp, end = 40.dp, bottom = 8.dp),
        ) {
            HeaderIdentity(data, accent, previewSettled || reduce)
            StatsRow(data, accent, previewSettled || reduce)
            TwoCol(data, accent, previewSettled || reduce)
            RecentRow(data, covers, focus, accent, previewSettled || reduce)
            EntryRow(focus, accent) { openSocial(context) }
        }
        Row(
            Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 36.dp).drawBehind {
                drawLine(GcLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
        ) {
            FooterHint("A", "SELECT", GcOk)
            FooterHint("B", "BACK", Color(0xFFE05C5C))
            FooterHint("↔", "BROWSE", GcMuted)
        }
    }
}

@Composable
private fun rememberLiveGamerCard(context: Context): CcGamerCardPreview? {
    val profile by GamerCardStore.profile.collectAsState()
    val social by Ochq.social.collectAsState()
    val raUser by RetroAchievements.username.collectAsState()
    var stats by remember { mutableStateOf<GamerCardStats.Snapshot?>(null) }
    var extra by remember { mutableStateOf<LiveExtra?>(null) }
    LaunchedEffect(profile, raUser, social.me) {
        stats = withContext(Dispatchers.IO) { runCatching { GamerCardStats.load(context) }.getOrNull() }
        extra = withContext(Dispatchers.IO) { loadExtra(context) }
    }
    val snap = stats ?: return null
    val name = runCatching {
        GamerCardStore.resolvedDisplayName(profile, snap.launcherUserName, raUser, context)
    }.getOrDefault(profile.displayName.ifBlank { "Player" })
    val me = social.me
    val friends = social.friends
    val rank = if (me != null && friends.isNotEmpty()) {
        val ranked = (listOf(me) + friends).sortedByDescending { it.riftScore }
        val index = ranked.indexOfFirst { it.username.equals(me.username, true) }
        if (index >= 0) "#${index + 1} of ${ranked.size} friends" else null
    } else null
    return CcGamerCardPreview(
        name = name,
        handle = me?.handleLabel()?.takeIf { it.isNotBlank() },
        founder = me?.founder == true,
        device = snap.deviceLabel,
        syncedHandhelds = Ochq.card.value?.devices?.size ?: 0,
        score = snap.riftScore,
        rankLabel = rank,
        raPoints = if (snap.raLinked) snap.raPoints else null,
        raUser = snap.raUsername,
        friends = friends.size.takeIf { friends.isNotEmpty() || me != null },
        friendsOnline = social.onlineFriends.takeIf { friends.isNotEmpty() },
        unread = social.unreadTotal.takeIf { social.threads.isNotEmpty() || social.unreadTotal > 0 },
        milestonesUnlocked = snap.milestonesUnlocked,
        milestonesTotal = extra?.total ?: 62,
        streak = extra?.streak ?: 0,
        bestStreak = extra?.best ?: 0,
        nextTitle = extra?.nextTitle,
        nextProgress = extra?.nextProgress,
        nextFraction = extra?.nextFraction ?: 0f,
        riftPoints = snap.riftScore,
        retroShelf = if (snap.retroshelfLinked) GamerCardStats.formatPlaytime(snap.totalPlayMinutes) else null,
        achievements = extra?.achievements.orEmpty(),
        recent = snap.recent,
        gamesPlayed = snap.gamesPlayed,
        trackedLabel = GamerCardStats.formatPlaytime(snap.totalPlayMinutes) + " tracked",
    )
}

private data class LiveExtra(
    val total: Int,
    val streak: Int,
    val best: Int,
    val nextTitle: String?,
    val nextProgress: String?,
    val nextFraction: Float,
    val achievements: List<Triple<String, String, String>>,
)

private suspend fun loadExtra(context: Context): LiveExtra {
    val repo = LauncherRepository(context)
    val playtime = repo.playtime.first()
    val games = repo.scannedGames.first()
    val hidden = repo.hiddenGameIds.first()
    val visible = games.filter { it.id !in hidden }
    val raLinked = !RetroAchievements.username.value.isNullOrBlank()
    val states = Milestones.evaluate(
        Milestones.MilestoneInputs(
            playtime = playtime,
            games = visible,
            beatenIds = repo.beatenGameIds.first(),
            favoriteIds = repo.favoriteGameIds.first(),
            playlistCount = repo.playlists.first().size,
            metadata = repo.gameMetadata.first(),
            raAwardedCount = RiftPoints.awardedCount.value,
            raLinked = raLinked,
            capturesCount = null,
            customArtGameIds = repo.customArtGameIds.first(),
            dayLedger = repo.dayLedger.first(),
            eventFlags = repo.milestoneEventFlags.first(),
            comebackGameIds = repo.comebackGameIds.first(),
            seasonsPlayed = repo.milestoneSeasons.first(),
            windowMinutes = repo.milestoneWindowMinutes.first(),
            gameFirstSeenMs = repo.gameFirstSeen.first(),
            trackingStartMs = repo.milestoneTrackingStartMs.first(),
            earnedIds = com.overclocked.launcher.data.MilestoneTracker.earnedIds(context),
        ),
    )
    val days = playtime.entries.filter { it.key.startsWith("game:") && it.value.sessions > 0 }.flatMap { it.value.playedDays }.toSet()
    val today = System.currentTimeMillis() / 86_400_000L
    val streak = PlaySessions.currentStreak(days, today)
    val sorted = days.sorted()
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    sorted.forEach { day ->
        run = if (day == prev + 1) run + 1 else 1
        if (run > best) best = run
        prev = day
    }
    val next = Milestones.nextMilestone(states)
    val recent = mutableListOf<Triple<String, String, String>>()
    if (raLinked) {
        visible.filter { RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null }.forEach { game ->
            val r = RetroAchievements.resolveGame(context, game)
            if (r is RetroAchievements.ResolveResult.Ok) {
                r.progress.achievements.filter { it.unlocked }.forEach { ach ->
                    recent += Triple(ach.title, game.title + " · " + (ach.earnedDate?.take(10) ?: ""), "+${ach.points}")
                }
            }
        }
    }
    return LiveExtra(
        total = states.size,
        streak = streak,
        best = best,
        nextTitle = next?.def?.title,
        nextProgress = next?.progressText,
        nextFraction = next?.progressFraction ?: 0f,
        achievements = recent.sortedByDescending { it.second }.take(3),
    )
}

@Composable
private fun HeaderIdentity(data: CcGamerCardPreview, accent: Color, settled: Boolean) {
    val ring = remember { Animatable(if (settled) 1f else 0f) }
    LaunchedEffect(settled) {
        if (!settled) {
            delay(200)
            ring.animateTo(1f, tween(700, easing = GcEase))
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 22.dp).drawBehind {
            drawLine(GcLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                drawArc(accent, -90f, 360f * ring.value, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            Box(Modifier.size(88.dp).clip(CircleShape).background(accent.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
                Text(GamerCardStore.monogram(data.name), style = riftTitle(42f, 500, accent))
            }
            Box(
                Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(accent).border(3.dp, Color(0xFF121116), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("E", style = riftTitle(14f, 700, Color(0xFF181217))) }
        }
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text("YOUR PROFILE", style = mono(13f, 500, GcMuted, 0.09f))
            Text(data.name, style = riftTitle(36f, 600, GcInk).copy(letterSpacing = (-0.7f).sp, lineHeight = 40.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (data.founder) Text("FOUNDER", style = mono(14f, 600, GcGold, 0.08f))
                if (!data.handle.isNullOrBlank()) {
                    if (data.founder) Box(Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = 0.16f)))
                    Text(if (data.handle.startsWith("@")) data.handle else "@${data.handle}", style = sans(16f, 500, Color(0xFFCFCCD6)))
                }
                if (data.device.isNotBlank()) {
                    Box(Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = 0.16f)))
                    Text(data.device, style = sans(16f, 500, Color(0xFFCFCCD6)))
                }
            }
            if (data.syncedHandhelds > 0) {
                val line = if (data.syncedHandhelds == 1) "Synced across 1 handheld" else "Synced across ${data.syncedHandhelds} handhelds"
                Text(line, style = sans(15f, 400, GcMuted), modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun StatsRow(data: CcGamerCardPreview, accent: Color, settled: Boolean) {
    val t = remember { Animatable(if (settled) 1f else 0f) }
    LaunchedEffect(settled) { if (!settled) t.animateTo(1f, tween(800, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f))) }
    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp).drawBehind {
        drawLine(GcLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }) {
        StatCell("RIFT SCORE", "%,d".format(java.util.Locale.US, (data.score * t.value).roundToInt()), data.rankLabel, accent, Modifier.weight(1f), first = true)
        StatCell("RETROACHIEVEMENTS", data.raPoints?.let { "%,d".format(java.util.Locale.US, (it * t.value).roundToInt()) + " pts" } ?: "Not linked", data.raUser, GcInk, Modifier.weight(1f))
        StatCell("FRIENDS", data.friends?.let { "${(it * t.value).roundToInt()}" } ?: "", data.friendsOnline?.let { "$it online now" }, GcInk, Modifier.weight(1f))
        StatCell("MESSAGES", data.unread?.let { "${(it * t.value).roundToInt()}" } ?: "", data.unread?.let { "unread" }, GcInk, Modifier.weight(1f))
    }
}

@Composable
private fun StatCell(label: String, value: String, detail: String?, color: Color, modifier: Modifier, first: Boolean = false) {
    Column(modifier.padding(start = if (first) 0.dp else 18.dp).then(if (first) Modifier else Modifier.drawBehind {
        drawLine(GcLine, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
    })) {
        Text(label, style = mono(13f, 500, GcMuted, 0.09f))
        Text(value, style = riftTitle(38f, 600, color).copy(lineHeight = 44.sp), modifier = Modifier.padding(top = 4.dp), maxLines = 1)
        if (!detail.isNullOrBlank()) Text(detail, style = sans(14f, 400, GcMuted), maxLines = 1)
    }
}

@Composable
private fun TwoCol(data: CcGamerCardPreview, accent: Color, settled: Boolean) {
    val fill = remember { Animatable(if (settled) data.nextFraction else 0f) }
    LaunchedEffect(settled, data.nextFraction) {
        if (!settled) {
            delay(380)
            fill.animateTo(data.nextFraction, tween(900, easing = GcEase))
        } else fill.snapTo(data.nextFraction)
    }
    Row(Modifier.fillMaxWidth().drawBehind { drawLine(GcLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }) {
        Column(Modifier.weight(1f).padding(top = 18.dp, bottom = 18.dp, end = 28.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MILESTONES", style = mono(13f, 500, GcMuted, 0.09f))
                Text("${data.riftPoints} Rift points", style = sans(14f, 400, GcMuted))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${data.milestonesUnlocked} / ${data.milestonesTotal}", style = riftTitle(34f, 600, GcInk))
                Spacer(Modifier.width(8.dp))
                Text("types unlocked", style = sans(16f, 400, GcMuted))
            }
            Row(Modifier.padding(top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Text("${data.streak} day streak", style = sans(15f, 400, GcMuted))
                Text("${data.bestStreak} best streak", style = sans(15f, 400, GcMuted))
            }
            if (data.nextTitle != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(data.nextTitle, style = sans(15f, 600, GcInk))
                    Text(data.nextProgress ?: "", style = sans(15f, 400, GcMuted))
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.10f))) {
                    Box(Modifier.fillMaxWidth(fill.value.coerceIn(0f, 1f)).fillMaxHeight().background(accent))
                }
            }
            if (!data.retroShelf.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text("RetroShelf ${data.retroShelf}", style = sans(14f, 400, GcMuted))
            }
        }
        Column(Modifier.weight(1f).padding(top = 18.dp, bottom = 18.dp, start = 28.dp).drawBehind {
            drawLine(GcLine, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
        }) {
            Text("RECENT ACHIEVEMENTS", style = mono(13f, 500, GcMuted, 0.09f))
            Spacer(Modifier.height(12.dp))
            if (data.achievements.isEmpty()) {
                Text("No recent achievements yet.", style = sans(15f, 400, GcMuted))
            } else {
                data.achievements.take(3).forEach { (title, sub, pts) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).border(1.5.dp, GcOk, CircleShape), contentAlignment = Alignment.Center) {
                            Text("✓", style = sans(16f, 700, GcOk))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = sans(17f, 600, GcInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, style = sans(13f, 400, GcMuted), maxLines = 1)
                        }
                        Text(pts, style = riftTitle(16f, 600, GcMuted))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(
    data: CcGamerCardPreview,
    covers: List<GamerCardStats.RecentGame>,
    focus: Int,
    accent: Color,
    settled: Boolean,
) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("RECENTLY PLAYED", style = mono(13f, 500, GcMuted, 0.09f))
            Text("${data.gamesPlayed} games · ${data.trackedLabel}", style = sans(14f, 400, GcMuted))
        }
        Spacer(Modifier.height(12.dp))
        if (covers.isEmpty()) {
            Text("No recent sessions yet.", style = sans(14f, 400, GcMuted))
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                covers.forEachIndexed { i, game ->
                    CoverCell(game, focused = focus == i, accent = accent, index = i, settled = settled, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CoverCell(game: GamerCardStats.RecentGame, focused: Boolean, accent: Color, index: Int, settled: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val cover = rememberArtworkBitmap(context, game.coverPath, maxDim = 256)
    val appear = remember { Animatable(if (settled) 1f else 0f) }
    LaunchedEffect(settled) {
        if (!settled) {
            delay(260L + index * 55L)
            appear.animateTo(1f, tween(420, easing = GcEase))
        }
    }
    val lift by animateFloatAsState(if (focused) 1f else 0f, tween(220, easing = GcEase), label = "lift")
    Column(
        modifier.graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * 16.dp.toPx() - 6.dp.toPx() * lift
            scaleX = 1f + 0.04f * lift
            scaleY = 1f + 0.04f * lift
        },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1B1A20))
                .then(if (focused) Modifier.border(3.dp, accent, RoundedCornerShape(8.dp)) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) Image(cover, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(GamerCardStore.monogram(game.title), style = riftTitle(18f, 600, accent))
        }
        Text(game.title, style = sans(14f, 600, if (focused) accent else GcInk), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
        Text(GamerCardStats.formatPlaytime(game.totalMinutes) + " played", style = sans(13f, 400, GcMuted))
        Text(whenLabel(game.lastPlayedEpochMs), style = sans(12f, 400, Color(0xFF6F6D78)))
    }
}

@Composable
private fun EntryRow(focus: Int, accent: Color, onOpen: () -> Unit) {
    val items = listOf("Leaderboards" to "Rank among friends", "Clips" to "Your recordings", "Top games" to "By play time")
    Row(Modifier.fillMaxWidth().drawBehind {
        drawLine(GcLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
        drawLine(GcLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }) {
        items.forEachIndexed { i, (title, sub) ->
            val focused = focus == 6 + i
            Row(
                Modifier.weight(1f).clickableNoRing(onOpen).padding(horizontal = 16.dp, vertical = 14.dp)
                    .then(if (focused) Modifier.background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.03f)))) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = riftTitle(18f, 600, GcInk))
                    Text(sub, style = sans(13f, 400, GcMuted))
                }
                Text("›", style = sans(20f, 400, GcMuted))
            }
        }
    }
}

@Composable
private fun FooterHint(key: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(28.dp).border(1.5.dp, color.copy(alpha = 0.7f), CircleShape), contentAlignment = Alignment.Center) {
            Text(key, style = sans(13f, 600, color))
        }
        Text(label, style = mono(13f, 500, GcMuted, 0.06f))
    }
}

private fun Modifier.clickableNoRing(onClick: () -> Unit) = this.clickable(onClick = onClick)

private fun whenLabel(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val minutes = ((System.currentTimeMillis() - epochMs) / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 60 -> "$minutes min ago"
        minutes < 60 * 24 -> "${minutes / 60} hrs ago"
        minutes < 60 * 48 -> "Yesterday"
        minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)} days ago"
        else -> "1 week ago"
    }
}

private fun openSocial(context: Context) {
    CcPanelState.ccGamerCardOpen = false
    runCatching {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }
}
