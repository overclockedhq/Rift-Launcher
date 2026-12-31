package com.overclocked.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.enqueueRaUnlockToasts
import kotlinx.coroutines.launch
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RiftPoints
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn
import com.overclocked.launcher.ui.theme.tileCardColor
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Achievements, Concept B "Cover Grid" (Chris, Dec 11): the approved
 * rift-achievements-mockups design, mirrored as closely as the app
 * allows. The library is a shelf of art-forward cover cards (hero art
 * with the game logo layered on it, percent badge on the cover, bar +
 * count under the title), an overall library-progress card on top,
 * sort chips, gold Mastered state at 100%, dimmed 0% games. Opening a
 * game shows the badge-tile case: an inspector panel for the selected
 * achievement over a grid of achievement tiles, with All / Earned /
 * Locked filters. D-pad focus on a tile inspects it; A / tap selects
 * it too, B goes back to the grid.
 *
 * Plain Column, NOT a LazyColumn or LazyVerticalGrid — this tab
 * renders as one item inside the Games tab's LazyVerticalGrid, and a
 * lazy list measured with the grid's infinite height constraints
 * crashes on open. The cover grid and the tile case are chunked rows;
 * the outer grid scrolls.
 *
 * Resolution runs sequentially, one game at a time, exactly as
 * before; matched games move into the cover grid as they resolve and
 * everything else (no set, unreadable ROM, network) is listed under
 * "Not matched" with its reason. Nothing is invented: percent, counts
 * and points come from the real RetroAchievements set, rarity is
 * NumAwarded over NumDistinctPlayers from the same response, badge
 * tiles show the real RA badge art (locked variant while locked),
 * and dates come from DateEarned / the playtime store.
 */

// Mockup tokens (rift-achievements-mockups, Concept B), 1 CSS px = 1 dp.
private val AchCard = Color(0xFF1C1B21)
private val AchLine = Color(0xFF2E2C38)
private val AchInk = Color(0xFFF4F2F7)
private val AchMuted = Color(0xFFA49FB2)
private val AchFaint = Color(0xFF6F6A7E)
private val AchPink = Color(0xFFC258A0)
private val AchPinkBright = Color(0xFFE879C6)
private val AchLav = Color(0xFFC26FD4)
private val AchGold = Color(0xFFF2C14E)
private val AchGoldDark = Color(0xFFD99A26)
private val AchGoldInk = Color(0xFF1A1405)
private val AchGreen = Color(0xFF4CC38A)
private val AchTrack = Color(0xFF2A2833)
private val AchLockedBadge = Color(0xFF26242F)

// The mockup's badge gradients, used while real badge art loads (and
// for the rare set with no badge name).
private val AchBadgeGrads = listOf(
    listOf(Color(0xFFC258A0), Color(0xFF7C2D5E)),
    listOf(Color(0xFF7C5CD6), Color(0xFF3B2A7A)),
    listOf(Color(0xFF2F9E8F), Color(0xFF14532D)),
    listOf(Color(0xFFE08A3C), Color(0xFF7C3A12)),
    listOf(Color(0xFF4A7FD6), Color(0xFF1E3A8A)),
    listOf(Color(0xFFD64A6A), Color(0xFF6D1230)),
    listOf(Color(0xFFB8A12E), Color(0xFF5C4A08)),
    listOf(Color(0xFF3AA6B8), Color(0xFF0F3D4A)),
)

// The mockup's placeholder cover gradients, for games with no scraped
// art yet (initials monogram over the gradient, as in the mockup).
private val AchCoverGrads = listOf(
    listOf(Color(0xFF0F766E), Color(0xFF134E4A), Color(0xFF78350F)),
    listOf(Color(0xFF9D174D), Color(0xFF4A044E), Color(0xFF1E1B4B)),
    listOf(Color(0xFF5B21B6), Color(0xFF2E1065), Color(0xFF7F1D1D)),
    listOf(Color(0xFF15803D), Color(0xFF052E16), Color(0xFF0C4A6E)),
    listOf(Color(0xFFA16207), Color(0xFF365314), Color(0xFF052E16)),
    listOf(Color(0xFF1D4ED8), Color(0xFF172554), Color(0xFF701A75)),
    listOf(Color(0xFF0284C7), Color(0xFF1E3A8A), Color(0xFFA16207)),
    listOf(Color(0xFFBE123C), Color(0xFF500724), Color(0xFF1E3A5F)),
)

private enum class AchSort(val label: String) {
    RECENT("Recently played"),
    CLOSEST("Closest to 100%"),
    AZ("A–Z"),
}

private enum class AchFilter { ALL, EARNED, LOCKED }

@Composable
fun AchievementsTab(
    games: List<GameEntry>,
    modifier: Modifier = Modifier,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    // 0.5.6: the next-unlock widget asks for one game's detail on
    // open; consumed once that game's set has resolved.
    focusGameId: String? = null,
    onFocusConsumed: () -> Unit = {},
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    /**
     * Dual screen, Swap screens: true when this is the Achievements library overview
     * mirrored onto the bottom display. The mirror never publishes scenes or inputs.
     */
    dualMirror: Boolean = false,
) {
    if (!dualMirror && !com.overclocked.launcher.ui.theme.isGlassTheme()) {
        AchievementsRedesign(
            games = games,
            gameArtwork = gameArtwork,
            playtime = playtime,
            focusGameId = focusGameId,
            onFocusConsumed = onFocusConsumed,
            onRegisterEntryClaim = onRegisterEntryClaim,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    var states by remember { mutableStateOf<Map<String, RetroAchievements.ResolveResult>>(emptyMap()) }
    var detailId by remember { mutableStateOf<String?>(null) }
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    var localSort by remember { mutableStateOf(AchSort.RECENT) }
    val sharedSortName by com.overclocked.launcher.data.DualScreenBus.achSort.collectAsState()
    val sort: AchSort = if (dualMirror) {
        AchSort.entries.firstOrNull { it.name == sharedSortName } ?: AchSort.RECENT
    } else localSort
    val setSort: (AchSort) -> Unit = { s ->
        localSort = s
        com.overclocked.launcher.data.DualScreenBus.setAchSort(s.name)
    }
    var restoreFocusId by remember { mutableStateOf<String?>(null) }
    var achFocusId by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.clearHover() }
    }
    val cardFocus = remember { mutableMapOf<String, FocusRequester>() }
    val msgFocus = remember { FocusRequester() }
    val firstChipFocus = remember { FocusRequester() }
    // 0.5.6 item 4: manual RA refresh (the fallback next to the
    // automatic exit-refresh). force=true bypasses the 45 s buffer
    // gap; the in-flight coalesce still applies inside
    // RetroAchievements.refreshProgress.
    val refreshScope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    fun refreshGame(game: GameEntry) {
        refreshScope.launch {
            val result = RetroAchievements.refreshProgress(context, game, force = true)
            val progress = result?.progress ?: return@launch
            states = states + (game.id to RetroAchievements.ResolveResult.Ok(progress))
            enqueueRaUnlockToasts(game.id, game.title, result.newlyUnlocked, result.pointsAwarded)
        }
    }
    // Only games that can resolve in this slice: a supported
    // cartridge system AND a ROM file to hash (unchanged).
    val raGames = remember(games) {
        games.filter { RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null }
            .sortedWith(compareBy({ it.system.label }, { it.title }))
    }

    fun refreshAllMatched() {
        if (refreshing) return
        refreshScope.launch {
            refreshing = true
            try {
                val matchedGames = raGames.filter { states[it.id] is RetroAchievements.ResolveResult.Ok }
                for (game in matchedGames) {
                    val result = RetroAchievements.refreshProgress(context, game, force = true)
                    val progress = result?.progress ?: continue
                    states = states + (game.id to RetroAchievements.ResolveResult.Ok(progress))
                    enqueueRaUnlockToasts(game.id, game.title, result.newlyUnlocked, result.pointsAwarded)
                }
            } finally {
                refreshing = false
            }
        }
    }

    // Resolve sequentially while this tab is showing, through the
    // shared resolveMatched loop (0.5.6) — same Loading-then-result
    // reporting this tab always did, one fetch path for tab + widgets.
    // Each Ok result also awards Rift points for newly unlocked
    // achievements — RiftPoints guards once-per-achievement, so
    // re-syncs never double-pay — and now toasts them through the
    // same funnel as the exit-refresh: an award made here (a
    // resolve fetch racing ahead of the exit pull) must still
    // celebrate, or the exit pull finds nothing new and the
    // unlock lands silently (Dec 13 NFS Underground). Toast
    // dedupe keys stop any double celebration.
    //
    // The pass re-runs when RetroAchievements.progressVersion
    // bumps (a pull landed after this tab composed): resolves hit
    // the cache, so the re-run costs no network and the tab
    // stops showing the pre-pull snapshot.
    val progressVersion by RetroAchievements.progressVersion.collectAsState()
    LaunchedEffect(username, games, progressVersion) {
        val user = username
        if (user == null) {
            states = emptyMap()
            return@LaunchedEffect
        }
        RiftPoints.init(context)
        val next = mutableMapOf<String, RetroAchievements.ResolveResult>()
        RetroAchievements.resolveMatched(context, raGames) { game, result ->
            if (result is RetroAchievements.ResolveResult.Ok) {
                val awardedBefore = RiftPoints.awardedIds(context, user)
                val newly = result.progress.achievements.filter {
                    it.unlocked && it.id !in awardedBefore
                }
                val points = RiftPoints.award(context, user, result.progress)
                if (newly.isNotEmpty()) {
                    enqueueRaUnlockToasts(game.id, game.title, newly, points)
                }
            }
            next[game.id] = result
            states = next.toMap()
        }
    }

    // 0.5.6: a widget tap asked for this game's detail — open it
    // as soon as its set resolves (the resolve loop above fills
    // states game by game, so this may land a beat after open).
    LaunchedEffect(focusGameId, states) {
        val id = focusGameId ?: return@LaunchedEffect
        if (states[id] is RetroAchievements.ResolveResult.Ok) {
            // Dual screen: pick the game and open it (artwork on the other screen) instead of a takeover.
            if (dualActive) {
                com.overclocked.launcher.data.DualScreenBus.setAchSelected(id)
                com.overclocked.launcher.data.DualScreenBus.setAchOpened(id)
            }
            else detailId = id
            onFocusConsumed()
        }
    }

    // Coming back from a game detail lands focus on its cover card.
    LaunchedEffect(restoreFocusId) {
        val id = restoreFocusId ?: return@LaunchedEffect
        delay(60)
        runCatching { cardFocus[id]?.requestFocus() }
        restoreFocusId = null
    }

    val matchedForClaim = remember(raGames, states) {
        raGames.mapNotNull { game ->
            (states[game.id] as? RetroAchievements.ResolveResult.Ok)?.let { game to it.progress }
        }
    }
    val firstMatchedId = remember(matchedForClaim, sort, playtime) {
        achSortedGames(matchedForClaim, sort, playtime).firstOrNull()?.first?.id
    }
    val claimEntry: () -> Boolean = {
        if (detailId != null) {
            false
        } else {
            val req = when {
                username == null || raGames.isEmpty() -> msgFocus
                firstMatchedId != null -> cardFocus[firstMatchedId] ?: firstChipFocus
                else -> firstChipFocus
            }
            runCatching {
                req.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val latestClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { latestClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }

    val achOpenedShared by com.overclocked.launcher.data.DualScreenBus.achOpenedId.collectAsState()
    BackHandler(enabled = dualActive && !dualMirror && achOpenedShared != null && detailId == null) {
        com.overclocked.launcher.data.DualScreenBus.setAchOpened(null)
    }
    BackHandler(enabled = detailId != null) {
        restoreFocusId = detailId
        detailId = null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 0.5.6 library polish (mockup B): the title + subtitle
        // moved to the shared library header ("Achievements" /
        // "RetroAchievements · <username>") — no in-page title
        // block here anymore.
        if (username == null) {
            AchMessageCard(
                "Sign in to RetroAchievements in Settings → Accounts to see achievement sets for your games.",
                "You will need your RetroAchievements username and the web API key from your control panel (Settings → Keys).",
                modifier = Modifier.focusRequester(msgFocus),
            )
            return@Column
        }
        if (raGames.isEmpty()) {
            AchMessageCard(
                "Signed in as $username — but no games here have RetroAchievements sets in this build.",
                "Cartridge systems (NES, SNES, Game Boy, Genesis…) are supported; disc-based systems (PS1, PS2, PSP, GameCube…) are coming next.",
                modifier = Modifier.focusRequester(msgFocus),
            )
            return@Column
        }

        val matched = raGames.mapNotNull { game ->
            (states[game.id] as? RetroAchievements.ResolveResult.Ok)?.let { game to it.progress }
        }
        val detail = matched.firstOrNull { it.first.id == detailId }

        // Dual screen Achievements: the default library (progress, sort, covers) stays
        // on the main screen with the usual chrome. The focused game's achievements
        // list goes to the other screen. Hover / focus follows the game under the
        // cursor. Swap screens exchanges the halves: the list moves into this content
        // area and the library overview is mirrored onto the bottom screen.
        if (dualActive && !dualMirror) {
            val bus = com.overclocked.launcher.data.DualScreenBus
            val pickedId by bus.achSelectedId.collectAsState()
            val openedId by bus.achOpenedId.collectAsState()
            // Hover / focus drives the bottom list, so moving to another game (e.g. Midnight
            // Club) shows that game's achievements without clicking. A game picked with A
            // only wins while nothing has been focused yet.
            val focused = matched.firstOrNull { it.first.id == achFocusId }
            val opened = matched.firstOrNull { it.first.id == openedId }
            val picked = opened ?: focused
                ?: matched.firstOrNull { it.first.id == pickedId }
                ?: achSortedGames(matched, sort, playtime).firstOrNull()
            // Moving focus to a different game leaves the opened artwork and returns to the list.
            androidx.compose.runtime.LaunchedEffect(achFocusId) {
                val o = bus.achOpenedId.value
                if (o != null && achFocusId != null && achFocusId != o) bus.setAchOpened(null)
            }
            val showArtwork = opened != null && picked?.first?.id == opened.first.id
            androidx.compose.runtime.DisposableEffect(games, gameArtwork, gameHeroArtwork, gameLogoArtwork, playtime) {
                bus.setAchievementsLibrary(
                    com.overclocked.launcher.data.DualScreenBus.AchievementsLibraryInputs(
                        games, gameArtwork, gameHeroArtwork, gameLogoArtwork, playtime
                    )
                )
                onDispose { bus.setAchievementsLibrary(null) }
            }
            androidx.compose.runtime.LaunchedEffect(sort) { bus.setAchSort(sort.name) }
            val libScene = com.overclocked.launcher.data.DualScene.AchievementsLibrary(
                opened = showArtwork,
                selected = picked?.let {
                    com.overclocked.launcher.data.DualScene.Achievements(
                        gameTitle = it.second.title,
                        progress = it.second,
                        heroArtPath = gameHeroArtwork[it.first.id],
                        boxArtPath = gameArtwork[it.first.id],
                    )
                },
            )
            androidx.compose.runtime.DisposableEffect(libScene) {
                bus.show(libScene)
                onDispose {
                    bus.clear(libScene)
                    bus.setAchSelected(null)
                    bus.setAchOpened(null)
                }
            }
            val dualSwapped by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
            if (dualSwapped) {
                com.overclocked.launcher.ui.dual.DualListsOnTop(Modifier.fillMaxWidth().height(640.dp))
                return@Column
            }
        }
        if (detail != null) {
            AchGameDetail(
                game = detail.first,
                progress = detail.second,
                boxArtPath = gameArtwork[detail.first.id],
                heroArtPath = gameHeroArtwork[detail.first.id],
                logoArtPath = gameLogoArtwork[detail.first.id],
                lastLabel = achLastLabel(detail.first, detail.second, playtime),
                onBack = {
                    restoreFocusId = detailId
                    detailId = null
                },
                onRefresh = { refreshGame(detail.first) },
            )
            return@Column
        }

        // Overall library progress, over the matched sets so far.
        AchOverallCard(matched.map { it.second })
        Spacer(Modifier.height(16.dp))

        val checking = states.size < raGames.size ||
            states.values.any { it is RetroAchievements.ResolveResult.Loading }
        if (checking) {
            Text(
                "Checking ${states.size} of ${raGames.size} games…",
                style = sans(13f, 600, AchMuted),
            )
            Spacer(Modifier.height(14.dp))
        }

        // Sort chips (mockup Concept A chips, same pill style).
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AchSort.entries.forEachIndexed { index, option ->
                AchChip(
                    label = option.label,
                    selected = sort == option,
                    onClick = { setSort(option) },
                    modifier = if (index == 0) Modifier.focusRequester(firstChipFocus) else Modifier,
                )
            }
            Spacer(Modifier.weight(1f))
            // 0.5.6: manual refresh — re-pulls every matched set
            // from RA now (unlocks also refresh automatically when
            // an emulator session ends).
            AchChip(
                label = if (refreshing) "Refreshing…" else "Refresh",
                selected = false,
                onClick = { refreshAllMatched() },
            )
        }
        Spacer(Modifier.height(14.dp))

        val sorted = when (sort) {
            AchSort.RECENT -> matched.sortedWith(
                compareByDescending<Pair<GameEntry, RetroAchievements.RaGameProgress>> {
                    playtime["game:${it.first.id}"]?.lastPlayedEpochMs ?: 0L
                }.thenBy { it.first.title.lowercase(Locale.US) }
            )
            AchSort.CLOSEST -> matched.sortedWith(
                compareByDescending<Pair<GameEntry, RetroAchievements.RaGameProgress>> {
                    achPercent(it.second)
                }.thenBy { it.first.title.lowercase(Locale.US) }
            )
            AchSort.AZ -> matched.sortedBy { it.first.title.lowercase(Locale.US) }
        }

        if (sorted.isEmpty() && !checking) {
            Text(
                "No matched sets yet — the games below either have no RetroAchievements set or their ROM does not match the set's hash.",
                style = sans(13.5f, 500, AchMuted, lineHeight = 1.45f),
            )
            Spacer(Modifier.height(14.dp))
        }

        // Cover grid: ~4 across, chunked rows (no nested lazy grid).
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth >= 760.dp -> 4
                maxWidth >= 560.dp -> 3
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                sorted.chunked(columns).forEach { rowGames ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowGames.forEach { (game, progress) ->
                            AchGameCard(
                                game = game,
                                progress = progress,
                                boxArtPath = gameArtwork[game.id],
                                heroArtPath = gameHeroArtwork[game.id],
                                logoArtPath = gameLogoArtwork[game.id],
                                lastLabel = achLastLabel(game, progress, playtime),
                                onOpen = {
                                    // Dual screen: A picks the game for the bottom screen's achievements
                                    // list and keeps the library overview on the top screen.
                                    if (dualMirror) {
                                        com.overclocked.launcher.data.DualScreenBus.setAchSelected(game.id)
                                        com.overclocked.launcher.data.DualScreenBus.setAchOpened(game.id)
                                    }
                                    else if (dualActive) {
                                        // Dual screen: A / click opens the game; the top keeps the
                                        // library view and the other screen shows this game's artwork.
                                        detailId = null
                                        com.overclocked.launcher.data.DualScreenBus.setAchSelected(game.id)
                                        com.overclocked.launcher.data.DualScreenBus.setAchOpened(game.id)
                                    } else detailId = game.id
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                                    .onFocusChanged {
                                        if (it.hasFocus) {
                                            achFocusId = game.id
                                            val pt = playtime["game:" + game.id]
                                            com.overclocked.launcher.data.DualScreenBus.hover(
                                                com.overclocked.launcher.data.DualHero(
                                                    id = game.id,
                                                    title = game.title,
                                                    platform = game.system.label,
                                                    heroArtPath = gameHeroArtwork[game.id],
                                                    boxArtPath = gameArtwork[game.id],
                                                    logoArtPath = gameLogoArtwork[game.id],
                                                    playtimeMinutes = pt?.totalMinutes ?: 0,
                                                    lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
                                                    achievementPercent = achPercent(progress),
                                                )
                                            )
                                        }
                                    }
                                    .focusRequester(cardFocus.getOrPut(game.id) { FocusRequester() }),
                            )
                        }
                        repeat(columns - rowGames.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Everything that did not resolve to a set, with its reason —
        // the honesty the old rows carried, kept under the shelf.
        val unmatched = raGames.filter { states[it.id] !is RetroAchievements.ResolveResult.Ok }
        if (unmatched.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Not matched", style = riftTitle(16f, 700, AchInk), modifier = Modifier.weight(1f))
                Text("${unmatched.size}", style = mono(13f, 600, AchFaint))
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                unmatched.forEach { game ->
                    Row(
                        Modifier.fillMaxWidth()
                            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(16.dp))
                            .border(1.dp, AchLine, com.overclocked.launcher.ui.theme.themeTileShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                game.title,
                                style = sans(15f, 700, AchInk),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(game.system.label, style = sans(12.5f, 500, AchMuted), maxLines = 1)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            achStatusLabel(states[game.id]),
                            style = sans(12.5f, 600, AchMuted),
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Sets come from RetroAchievements, matched by your ROM's hash — a game with no set here either has no RA set or its ROM does not match the set's hash. Disc-based systems are coming next; Switch, PlayStation 4/5, Xbox and PC have no RetroAchievements sets.",
                style = sans(13f, 500, AchMuted, lineHeight = 1.5f),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Percent complete, 0–100, rounded the way the mockup rounds. */
private fun achPercent(progress: RetroAchievements.RaGameProgress): Int =
    if (progress.achievements.isEmpty()) 0
    else (progress.unlockedCount * 100f / progress.achievements.size).roundToInt()

/** Rarity as percent of players, or null when RA gave no player count. */
private fun achRarity(
    progress: RetroAchievements.RaGameProgress,
    achievement: RetroAchievements.RaAchievement,
): Int? =
    if (progress.numDistinctPlayers <= 0) null
    else (achievement.numAwarded * 100f / progress.numDistinctPlayers).roundToInt().coerceIn(0, 100)

private fun achStatusLabel(state: RetroAchievements.ResolveResult?): String = when (state) {
    null -> "Waiting…"
    is RetroAchievements.ResolveResult.Loading -> "Checking…"
    is RetroAchievements.ResolveResult.Ok -> ""
    is RetroAchievements.ResolveResult.NoSet -> "No set for this ROM"
    is RetroAchievements.ResolveResult.HashFailed -> "Couldn't read ROM"
    is RetroAchievements.ResolveResult.NetworkError -> "Couldn't reach RA"
    is RetroAchievements.ResolveResult.NotSupportedSystem -> "Not supported yet"
    is RetroAchievements.ResolveResult.NoFile -> "No ROM file"
    is RetroAchievements.ResolveResult.NotSignedIn -> "Not signed in"
}

/** "Dec 9" from an RA DateEarned string ("2026-12-09 21:04:00"). */
private fun achShortDate(raw: String?): String? {
    val date = raw?.take(10)?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    } ?: return null
    return date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
}

/** The mockup's card meta tail: "2 days ago", "Mastered · Nov 30", "Not started". */
private fun achLastLabel(
    game: GameEntry,
    progress: RetroAchievements.RaGameProgress,
    playtime: Map<String, PlaytimeEntry>,
): String {
    if (achPercent(progress) == 100) {
        val latest = progress.achievements.mapNotNull { it.earnedDate }.maxOrNull()
        val whenLabel = achShortDate(latest)
        return if (whenLabel != null) "Mastered · $whenLabel" else "Mastered"
    }
    val lastPlayed = playtime["game:${game.id}"]?.lastPlayedEpochMs ?: 0L
    if (lastPlayed <= 0L) {
        return if (progress.unlockedCount == 0) "Not started" else "In progress"
    }
    val days = ((System.currentTimeMillis() - lastPlayed) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Today"
        days == 1 -> "Yesterday"
        days < 7 -> "$days days ago"
        days < 14 -> "Last week"
        days < 30 -> "${days / 7} weeks ago"
        else -> achShortDate(
            java.time.Instant.ofEpochMilli(lastPlayed)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        ) ?: "A while ago"
    }
}

@Composable
private fun AchMessageCard(first: String, second: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth()
            .clip(com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(1.dp, AchLine, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .focusOutline(18.dp)
            .focusable()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(first, style = sans(14.5f, 500, AchMuted, lineHeight = 1.5f))
        Text(second, style = sans(14.5f, 500, AchMuted, lineHeight = 1.5f))
    }
}

/** Mockup .overall: label + big count, thick bar, three stats. */
@Composable
private fun AchOverallCard(sets: List<RetroAchievements.RaGameProgress>) {
    val unlocked = sets.sumOf { it.unlockedCount }
    val total = sets.sumOf { it.achievements.size }
    val earnedPoints = sets.sumOf { it.earnedPoints }
    val totalPoints = sets.sumOf { it.totalPoints }
    val mastered = sets.count { achPercent(it) == 100 && it.achievements.isNotEmpty() }
    val percent = if (total == 0) 0 else (unlocked * 100f / total).roundToInt()

    Column(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(1.dp, AchLine, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "LIBRARY PROGRESS",
                style = mono(11f, 700, AchMuted, spacingEm = 0.14f),
                modifier = Modifier.weight(1f),
            )
            Text("$unlocked of $total", style = riftTitle(19f, 800, AchInk))
            Spacer(Modifier.width(6.dp))
            Text("achievements · $percent%", style = sans(15f, 500, AchMuted))
        }
        Spacer(Modifier.height(10.dp))
        AchProgressBar(percent = percent, mastered = false, thick = true)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            AchStat(
                value = "%,d".format(Locale.US, earnedPoints),
                label = "of %,d pts".format(Locale.US, totalPoints),
            )
            AchStat(value = "$mastered", label = "Mastered")
            AchStat(value = "${sets.size}", label = "Games tracked")
        }
    }
}

@Composable
private fun AchStat(value: String, label: String) {
    Column {
        Text(value, style = riftTitle(18f, 700, AchInk), maxLines = 1)
        Text(
            label.uppercase(Locale.US),
            style = mono(12f, 500, AchFaint, spacingEm = 0.08f),
            maxLines = 1,
        )
    }
}

/** Mockup .bar: 8dp (12dp thick) track, pink gradient fill, gold at 100%. */
@Composable
private fun AchProgressBar(percent: Int, mastered: Boolean, thick: Boolean, modifier: Modifier = Modifier) {
    val height = if (thick) 12.dp else 8.dp
    Box(
        modifier.fillMaxWidth().height(height)
            .background(AchTrack, RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp)),
    ) {
        if (percent > 0) {
            Box(
                Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            if (mastered) listOf(AchGoldDark, AchGold)
                            else listOf(AchPink, AchPinkBright)
                        ),
                        RoundedCornerShape(99.dp),
                    )
            )
        }
    }
}

/** Mockup .chip: pill, card fill, accent when selected. */
@Composable
private fun AchChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Box(
        modifier
            .background(if (selected) accent else AchCard, RoundedCornerShape(99.dp))
            .border(1.dp, if (selected) accent else AchLine, RoundedCornerShape(99.dp))
            .ccClick(99.dp, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = sans(13.5f, 600, if (selected) accent.readableOn() else AchMuted),
            maxLines = 1,
        )
    }
}

/** Mockup .mastered-tag: gold pill with a trophy mark. */
@Composable
private fun AchMasteredTag() {
    Row(
        Modifier
            .background(
                Brush.horizontalGradient(listOf(AchGoldDark, AchGold)),
                RoundedCornerShape(99.dp),
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AchTrophyGlyph(color = AchGoldInk, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(5.dp))
        Text("MASTERED", style = mono(10.5f, 700, AchGoldInk, spacingEm = 0.1f), maxLines = 1)
    }
}

/** Small trophy outline, drawn (no icon-font dependency). */
@Composable
private fun AchTrophyGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f)
        // Cup
        drawPath(
            Path().apply {
                moveTo(w * 0.25f, h * 0.08f)
                lineTo(w * 0.75f, h * 0.08f)
                lineTo(w * 0.75f, h * 0.34f)
                cubicTo(w * 0.75f, h * 0.56f, w * 0.62f, h * 0.68f, w * 0.5f, h * 0.68f)
                cubicTo(w * 0.38f, h * 0.68f, w * 0.25f, h * 0.56f, w * 0.25f, h * 0.34f)
                close()
            },
            color = color,
            style = stroke,
        )
        // Handles
        drawArc(
            color = color, startAngle = 90f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.08f, h * 0.14f), size = androidx.compose.ui.geometry.Size(w * 0.2f, h * 0.3f),
            style = stroke,
        )
        drawArc(
            color = color, startAngle = -90f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.72f, h * 0.14f), size = androidx.compose.ui.geometry.Size(w * 0.2f, h * 0.3f),
            style = stroke,
        )
        // Stem and base
        drawLine(color, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.5f, h * 0.82f), strokeWidth = w * 0.09f)
        drawLine(color, Offset(w * 0.3f, h * 0.92f), Offset(w * 0.7f, h * 0.92f), strokeWidth = w * 0.09f)
    }
}

/** Initials monogram for placeholder covers, as in the mockup ("CT", "SotN"). */
private fun achMonogram(title: String): String {
    val words = title.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    if (words.size == 1) return words[0].take(2)
    return words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
}

/**
 * Cover art, mockup .cover: 16/10 on the card, portrait in the detail
 * hero. Hero art with the logo layered on it (Chris's pick — name
 * front and forward); box art when there is no hero; gradient +
 * monogram when there is no art at all. 0% games sit dimmed.
 */
@Composable
private fun AchCover(
    game: GameEntry,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    dimmed: Boolean,
    showPlatform: Boolean,
    percentBadge: Int?,
    modifier: Modifier = Modifier,
    preferBoxArt: Boolean = false,
) {
    val context = LocalContext.current
    val hero = rememberArtworkBitmap(context, heroArtPath, maxDim = 640)
    val box = rememberArtworkBitmap(context, boxArtPath, maxDim = 640)
    val logoLoaded = rememberArtworkBitmap(context, logoArtPath, maxDim = 480)
    // Card cover: hero with the logo on it. Detail hero: the portrait
    // box art from the mockup, logo only when there is no box art.
    val art = if (preferBoxArt) box ?: hero else hero ?: box
    val logo = if (preferBoxArt && box != null) null else logoLoaded
    val gradient = AchCoverGrads[(game.title.hashCode() and Int.MAX_VALUE) % AchCoverGrads.size]
    val saturation = remember { ColorMatrix().apply { setToSaturation(0.35f) } }

    Box(modifier) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                colorFilter = if (dimmed) ColorFilter.colorMatrix(saturation) else null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        gradient,
                        start = Offset(0f, 0f),
                        end = Offset(600f, 600f),
                    )
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (logo == null) {
                    Text(
                        achMonogram(game.title),
                        style = riftTitle(40f, 800, Color.White.copy(alpha = 0.94f)).copy(
                            shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 14f)
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        // Mockup sheen + bottom shade over the art.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.38f))
                )
            )
        )
        if (logo != null) {
            Image(
                bitmap = logo,
                contentDescription = game.title,
                contentScale = ContentScale.Fit,
                colorFilter = if (dimmed) ColorFilter.colorMatrix(saturation) else null,
                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 18.dp),
            )
        }
        if (dimmed) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        }
        if (showPlatform) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 7.dp)
                    .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    game.system.label.uppercase(Locale.US),
                    style = mono(9.5f, 700, Color.White.copy(alpha = 0.92f), spacingEm = 0.12f),
                    maxLines = 1,
                )
            }
        }
        if (percentBadge != null) {
            val full = percentBadge == 100
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)
                    .background(
                        if (full) Brush.horizontalGradient(listOf(AchGoldDark, AchGold))
                        else Brush.horizontalGradient(
                            listOf(Color(0xB80A090E), Color(0xB80A090E))
                        ),
                        RoundedCornerShape(99.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    if (full) "100% ★" else "$percentBadge%",
                    style = mono(13f, 700, if (full) AchGoldInk else Color.White),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Mockup .game-card: cover, title, meta, bar + count. */
@Composable
private fun AchGameCard(
    game: GameEntry,
    progress: RetroAchievements.RaGameProgress,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    lastLabel: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val percent = achPercent(progress)
    Column(
        modifier
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(1.dp, AchLine, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .ccClick(18.dp, onClick = onOpen),
    ) {
        AchCover(
            game = game,
            boxArtPath = boxArtPath,
            heroArtPath = heroArtPath,
            logoArtPath = logoArtPath,
            dimmed = percent == 0,
            showPlatform = true,
            percentBadge = percent,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
        )
        Column(
            Modifier.fillMaxWidth().weight(1f)
                .padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 15.dp),
        ) {
            Text(
                game.title,
                style = riftTitle(16f, 700, AchInk, lineHeight = 1.25f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(40.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${progress.earnedPoints} / ${progress.totalPoints} pts · $lastLabel",
                style = sans(12.5f, 500, AchMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AchProgressBar(
                    percent = percent,
                    mastered = percent == 100,
                    thick = false,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "${progress.unlockedCount}/${progress.achievements.size}",
                    style = sans(12.5f, 500, AchMuted),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Mockup detail B: back, hero card, All / Earned / Locked chips,
 * inspector, badge-tile case.
 */
@Composable
private fun AchGameDetail(
    game: GameEntry,
    progress: RetroAchievements.RaGameProgress,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    lastLabel: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit = {},
) {
    val percent = achPercent(progress)
    var filter by remember(game.id) { mutableStateOf(AchFilter.ALL) }
    var selectedId by remember(game.id) {
        mutableStateOf(progress.achievements.firstOrNull()?.id)
    }
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(game.id) {
        delay(60)
        runCatching { backFocus.requestFocus() }
    }

    // Mockup .back-btn, with the 0.5.6 manual-refresh chip at the
    // far end of the same row.
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
    Row(
        Modifier
            .focusRequester(backFocus)
            .ccClick(10.dp, onClick = onBack)
            .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            drawPath(
                Path().apply {
                    moveTo(w * 0.62f, h * 0.18f)
                    lineTo(w * 0.34f, h * 0.5f)
                    lineTo(w * 0.62f, h * 0.82f)
                },
                color = AchMuted,
                style = Stroke(width = w * 0.13f),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("All games", style = sans(14.5f, 600, AchMuted), maxLines = 1)
    }
    Spacer(Modifier.weight(1f))
    AchChip(label = "Refresh", selected = false, onClick = onRefresh)
    }
    Spacer(Modifier.height(6.dp))

    // Mockup .detail-hero
    Row(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(1.dp, AchLine, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 92.dp, height = 116.dp)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            AchCover(
                game = game,
                boxArtPath = boxArtPath,
                heroArtPath = heroArtPath,
                logoArtPath = logoArtPath,
                dimmed = percent == 0,
                showPlatform = true,
                percentBadge = null,
                modifier = Modifier.fillMaxSize(),
                preferBoxArt = true,
            )
        }
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(
                game.title,
                style = riftTitle(26f, 800, AchInk, lineHeight = 1.15f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${game.system.label} · $lastLabel",
                    style = sans(13.5f, 500, AchMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (percent == 100) {
                    Spacer(Modifier.width(10.dp))
                    AchMasteredTag()
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AchProgressBar(
                    percent = percent,
                    mastered = percent == 100,
                    thick = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(14.dp))
                Text("$percent%", style = mono(22f, 700, AchInk), maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("0%", style = mono(10.5f, 500, AchFaint, spacingEm = 0.06f))
                Text(
                    "${progress.unlockedCount} of ${progress.achievements.size} unlocked",
                    style = mono(10.5f, 500, AchFaint, spacingEm = 0.06f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text("100%", style = mono(10.5f, 500, AchFaint, spacingEm = 0.06f))
            }
            Spacer(Modifier.height(16.dp))
            val latestUnlock = progress.achievements
                .filter { it.unlocked }
                .mapNotNull { it.earnedDate }
                .maxOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                AchStat(
                    value = "${progress.earnedPoints} / ${progress.totalPoints}",
                    label = "Points",
                )
                AchStat(
                    value = "${progress.achievements.size - progress.unlockedCount}",
                    label = "Remaining",
                )
                AchStat(
                    value = achShortDate(latestUnlock) ?: "—",
                    label = "Latest unlock",
                )
            }
        }
    }
    Spacer(Modifier.height(18.dp))

    // Filter chips with counts, as in the mockup.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AchChip(
            label = "All ${progress.achievements.size}",
            selected = filter == AchFilter.ALL,
            onClick = { filter = AchFilter.ALL },
        )
        AchChip(
            label = "Earned ${progress.unlockedCount}",
            selected = filter == AchFilter.EARNED,
            onClick = { filter = AchFilter.EARNED },
        )
        AchChip(
            label = "Locked ${progress.achievements.size - progress.unlockedCount}",
            selected = filter == AchFilter.LOCKED,
            onClick = { filter = AchFilter.LOCKED },
        )
    }
    Spacer(Modifier.height(14.dp))

    val visible = progress.achievements.filter { achievement ->
        when (filter) {
            AchFilter.ALL -> true
            AchFilter.EARNED -> achievement.unlocked
            AchFilter.LOCKED -> !achievement.unlocked
        }
    }
    val selected = progress.achievements.firstOrNull { it.id == selectedId }
        ?: visible.firstOrNull()
        ?: progress.achievements.firstOrNull()

    if (selected != null) {
        AchInspector(progress = progress, achievement = selected)
        Spacer(Modifier.height(16.dp))
    }

    if (visible.isEmpty()) {
        Text(
            when (filter) {
                AchFilter.EARNED -> "Nothing earned yet — the first badge is waiting."
                AchFilter.LOCKED -> "Nothing left locked. Every achievement in the set."
                AchFilter.ALL -> "This set has no achievements."
            },
            style = sans(14f, 500, AchMuted),
        )
        return
    }

    // Badge-tile case: mockup tiles are min 132dp, 12dp gaps.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth.value + 12f) / 144f).toInt().coerceIn(3, 8)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            visible.chunked(columns).forEach { rowTiles ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowTiles.forEach { achievement ->
                        AchTile(
                            progress = progress,
                            achievement = achievement,
                            selected = achievement.id == selected?.id,
                            onSelect = { selectedId = achievement.id },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - rowTiles.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** Mockup .inspector: pink-washed panel for the selected achievement. */
@Composable
private fun AchInspector(
    progress: RetroAchievements.RaGameProgress,
    achievement: RetroAchievements.RaAchievement,
) {
    Row(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        AchPink.copy(alpha = 0.16f),
                        AchLav.copy(alpha = 0.08f),
                    )
                ),
                com.overclocked.launcher.ui.theme.themeTileShape(18.dp),
            )
            .border(1.dp, AchPinkBright.copy(alpha = 0.4f), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AchBadge(
            achievement = achievement,
            size = 60,
            cornerRadius = 18,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                achievement.title,
                style = riftTitle(17.5f, 700, AchInk),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (achievement.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    achievement.description,
                    style = sans(14f, 500, AchMuted, lineHeight = 1.45f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("${achievement.points} pts", style = sans(13f, 800, AchInk), maxLines = 1)
                achRarity(progress, achievement)?.let { rarity: Int ->
                    Text("$rarity% of players", style = sans(13f, 500, AchMuted), maxLines = 1)
                }
                if (achievement.unlocked) {
                    val whenLabel = achShortDate(achievement.earnedDate)
                    Text(
                        if (whenLabel != null) "Unlocked $whenLabel" else "Unlocked",
                        style = sans(13f, 700, AchGreen),
                        maxLines = 1,
                    )
                } else {
                    Text("Not yet unlocked", style = sans(13f, 500, AchMuted), maxLines = 1)
                }
            }
        }
    }
}

/** Mockup .tile: badge circle, name, points + rarity. Focus inspects. */
@Composable
private fun AchTile(
    progress: RetroAchievements.RaGameProgress,
    achievement: RetroAchievements.RaAchievement,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(16.dp))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) AchPinkBright else AchLine,
                com.overclocked.launcher.ui.theme.themeTileShape(16.dp),
            )
            .onFocusChanged { if (it.isFocused) onSelect() }
            .ccClick(16.dp, onClick = onSelect)
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        AchBadge(achievement = achievement, size = 56, cornerRadius = 28)
        Text(
            achievement.title,
            style = sans(
                13.5f, 600,
                if (achievement.unlocked) AchInk else AchMuted,
                lineHeight = 1.3f,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(36.dp),
        )
        val rarity = achRarity(progress, achievement)
        Text(
            if (rarity != null) "${achievement.points} pts · $rarity%"
            else "${achievement.points} pts",
            style = mono(12f, 600, AchFaint),
            maxLines = 1,
        )
    }
}

/**
 * One achievement badge: the real RA badge art (locked variant while
 * locked), clipped to the mockup's shape, with the mockup's gradient
 * badge behind it while it loads. Earned badges wear the green check
 * dot from the mockup.
 */
@Composable
private fun AchBadge(
    achievement: RetroAchievements.RaAchievement,
    size: Int,
    cornerRadius: Int,
) {
    val shape = RoundedCornerShape(cornerRadius.dp)
    val art = rememberRaBadge(achievement.badgeName, achievement.unlocked)
    val gradient = AchBadgeGrads[(achievement.id and Int.MAX_VALUE) % AchBadgeGrads.size]
    Box(Modifier.size(size.dp)) {
        Box(
            Modifier.fillMaxSize()
                .background(
                    if (achievement.unlocked) {
                        Brush.linearGradient(gradient)
                    } else {
                        Brush.linearGradient(listOf(AchLockedBadge, AchLockedBadge))
                    },
                    shape,
                )
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = achievement.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (achievement.unlocked) {
                AchTrophyGlyph(color = Color.White, modifier = Modifier.size((size * 0.46f).dp))
            } else {
                AchLockGlyph(color = AchFaint, modifier = Modifier.size((size * 0.42f).dp))
            }
        }
        if (achievement.unlocked) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 5.dp)
                    .size(20.dp)
                    .background(AchGreen, CircleShape)
                    .border(2.5.dp, Color(0xFF14131A), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(11.dp)) {
                    val w = this.size.width
                    val h = this.size.height
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.12f, h * 0.52f)
                            lineTo(w * 0.4f, h * 0.8f)
                            lineTo(w * 0.9f, h * 0.2f)
                        },
                        color = Color(0xFF08130D),
                        style = Stroke(width = w * 0.18f),
                    )
                }
            }
        }
    }
}

/** Padlock outline for locked badges without art yet. */
@Composable
private fun AchLockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.1f)
        drawArc(
            color = color, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.1f),
            size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.5f),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.42f),
            size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.48f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.1f, w * 0.1f),
            style = stroke,
        )
    }
}

// In-memory RA badge art cache, keyed by badge name + locked state.
// Badge PNGs are tiny; the cache is capped by entry count.
private val raBadgeCache = object : android.util.LruCache<String, ImageBitmap>(256) {}

@Composable
private fun rememberRaBadge(badgeName: String?, unlocked: Boolean): ImageBitmap? {
    val name = badgeName?.takeIf { it.isNotBlank() } ?: return null
    val key = if (unlocked) name else name + "_lock"
    var bitmap by remember(key) { mutableStateOf(raBadgeCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(
                    "https://media.retroachievements.org/Badge/$key.png"
                ).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        null
                    } else {
                        connection.inputStream.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            raBadgeCache.put(key, loaded)
            bitmap = loaded
        }
    }
    return bitmap
}

/** The cover grid order for the current sort (shared by the grid and LB / RB game cycling). */
private fun achSortedGames(
    matched: List<Pair<GameEntry, RetroAchievements.RaGameProgress>>,
    sort: AchSort,
    playtime: Map<String, PlaytimeEntry>,
): List<Pair<GameEntry, RetroAchievements.RaGameProgress>> = when (sort) {
    AchSort.RECENT -> matched.sortedWith(
        compareByDescending<Pair<GameEntry, RetroAchievements.RaGameProgress>> {
            playtime["game:${it.first.id}"]?.lastPlayedEpochMs ?: 0L
        }.thenBy { it.first.title.lowercase(Locale.US) }
    )
    AchSort.CLOSEST -> matched.sortedWith(
        compareByDescending<Pair<GameEntry, RetroAchievements.RaGameProgress>> {
            achPercent(it.second)
        }.thenBy { it.first.title.lowercase(Locale.US) }
    )
    AchSort.AZ -> matched.sortedBy { it.first.title.lowercase(Locale.US) }
}
