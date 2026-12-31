package com.overclocked.launcher.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.PlaySessions
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RiftPoints
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import com.overclocked.launcher.ui.theme.tileCardColor
import com.overclocked.launcher.ui.theme.tileCardElevatedColor
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Milestones, Layout A "Cover Grid" (Chris, Dec 12): the approved
 * rift-milestones-mockup design, mirrored as closely as the app
 * allows — the same cover-grid language as Achievements. A Rift
 * points pill sits highlighted in the top-right corner (combined
 * milestone + RetroAchievements points, with the breakdown in the
 * overall card), then the overall card (unlocked types, streak,
 * next-closest callout), sort chips, and a shelf of art-forward game
 * cards: system chip top-left, percent badge top-right, logo on the
 * cover, next-milestone bar, next-line with earned points. Gold
 * Mastered at 100%, unplayed games dimmed. Opening a game shows the
 * badge case: nine tier-colored milestone badges, All / Earned /
 * Locked filters, and an inspector. Habits and Library badge grids
 * sit below the shelf, then the honest-by-design note and the
 * controller hints footer.
 *
 * Cohesion (the Achievements bug Chris spotted): every accent
 * surface reads [LocalAccentColor] and every tile background reads
 * [tileCardColor], so the sort chips, bars, badges, points pill and
 * tile backs all follow Settings. Hints render through [HintGlyph],
 * the same Xbox / Nintendo / PlayStation glyphs the home screen
 * uses — never hardcoded labels.
 *
 * Points: milestone points come from the earned-aware
 * evaluation ([Milestones.totalPoints] over the shared states);
 * RetroAchievements unlocks earn Rift points once per
 * achievement ([RiftPoints]) on their own conversion scale.
 * 0.6.0: milestones pay 50–1,500 on the tiered catalogue. This tab syncs RA sets on open (the same
 * sequential resolution the Achievements tab runs, cached per
 * process) so the combined total is current; the first sync awards
 * everything already earned, exactly once.
 *
 * Plain Column, NOT a LazyColumn or LazyVerticalGrid — this tab
 * renders as one item inside the Games tab's LazyVerticalGrid, and a
 * lazy list measured with the grid's infinite height constraints
 * crashes on open. The grids are chunked rows; the outer grid
 * scrolls.
 *
 * Honesty: milestones come only from tracked playtime, sessions,
 * played days, beaten flags, favorites, playlists, library size,
 * metadata, captures, and session events. Earned badges persist
 * (0.6.0 earned store), so a broken streak never un-earns one.
 */

// Mockup tokens (rift-milestones-mockup, Layout A), 1 CSS px = 1 dp.
private val MsLine = Color(0xFF2E2C38)
private val MsInk = Color(0xFFF4F2F7)
private val MsMuted = Color(0xFFA7A3B5)
private val MsFaint = Color(0xFF6E6A80)
private val MsPink = Color(0xFFC258A0)
private val MsGold = Color(0xFFE8B84B)
private val MsGoldDark = Color(0xFFB8860B)
private val MsGoldInk = Color(0xFF231A02)
private val MsGreen = Color(0xFF4CC38A)
private val MsTrack = Color(0xFF2A2833)

// 0.6.0: tier colors follow the milestone tier (points rescaled
// to 50–1,500): Easy green, Medium pink, Hard violet, Legendary
// gold, Tonight's Chase accent-led.
private val MsViolet = Color(0xFF9B7EDE)
@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun msTierColor(tier: Milestones.Tier): Color = when (tier) {
    Milestones.Tier.FINISHER -> MsGoldDark
    Milestones.Tier.LEGENDARY -> MsGold
    Milestones.Tier.HARD -> MsViolet
    // Medium follows the user's accent (owner decision, Dec 16 2026).
    Milestones.Tier.MEDIUM -> LocalAccentColor.current
    Milestones.Tier.EASY -> MsGreen
    // Tonight's Chase stays fixed pink; only its outline ring follows the accent.
    Milestones.Tier.CHASE -> MsPink
}
private fun msTierColor(points: Int): Color = when {
    points >= 1000 -> MsGold
    points >= 400 -> MsViolet
    points >= 150 -> MsPink
    points >= 50 -> MsGreen
    else -> Color(0xFF9AA3B8)
}

// The mockup's placeholder cover gradients, for games with no scraped
// art yet (initials monogram over the gradient, as in Achievements).
private val MsCoverGrads = listOf(
    listOf(Color(0xFF0F766E), Color(0xFF134E4A), Color(0xFF78350F)),
    listOf(Color(0xFF9D174D), Color(0xFF4A044E), Color(0xFF1E1B4B)),
    listOf(Color(0xFF5B21B6), Color(0xFF2E1065), Color(0xFF7F1D1D)),
    listOf(Color(0xFF15803D), Color(0xFF052E16), Color(0xFF0C4A6E)),
    listOf(Color(0xFFA16207), Color(0xFF365314), Color(0xFF052E16)),
    listOf(Color(0xFF1D4ED8), Color(0xFF172554), Color(0xFF701A75)),
    listOf(Color(0xFF0284C7), Color(0xFF1E3A8A), Color(0xFFA16207)),
    listOf(Color(0xFFBE123C), Color(0xFF500724), Color(0xFF1E3A5F)),
)

private enum class MsSort(val label: String) {
    RECENT("Recently played"),
    CLOSEST("Closest to next milestone"),
    AZ("A to Z"),
}

private enum class MsFilter { ALL, EARNED, LOCKED }

/** One game's per-game milestone summary for the cover grid. */
private data class MsGameSummary(
    val game: GameEntry,
    val states: List<Milestones.State>,
    val percent: Int,
    val earnedPoints: Int,
    val next: Milestones.State?,
    val played: Boolean,
    val lastPlayedEpochMs: Long,
)

@Composable
fun MilestonesTab(
    playtime: Map<String, PlaytimeEntry>,
    games: List<GameEntry>,
    beatenGameIds: Set<String>,
    modifier: Modifier = Modifier,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    // 0.6.0: the shared evaluation from MainActivity (earned-aware);
    // null falls back to the legacy live-only evaluation.
    milestoneStates: List<Milestones.State>? = null,
    capturesCount: Int? = null,
    comebackGameIds: Set<String> = emptySet(),
    gameFirstSeen: Map<String, Long> = emptyMap(),
    trackingStartMs: Long = 0L,
    onRequestCapturesAccess: () -> Unit = {},
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    /**
     * Dual screen, Swap screens: true when this is the Milestones list mirrored onto
     * the bottom display. The mirror never publishes scenes or inputs.
     */
    dualMirror: Boolean = false,
) {
    if (!dualMirror && !com.overclocked.launcher.ui.theme.isGlassTheme()) {
        MilestonesRedesign(
            playtime = playtime,
            games = games,
            beatenGameIds = beatenGameIds,
            gameArtwork = gameArtwork,
            milestoneStates = milestoneStates,
            comebackGameIds = comebackGameIds,
            gameFirstSeen = gameFirstSeen,
            trackingStartMs = trackingStartMs,
            onRegisterEntryClaim = onRegisterEntryClaim,
            onOpenAccounts = onOpenAccounts,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val username by RetroAchievements.username.collectAsState()
    val raRiftPoints by RiftPoints.raPoints.collectAsState()

    var detailId by remember { mutableStateOf<String?>(null) }
    var localSort by remember { mutableStateOf(MsSort.RECENT) }
    val sharedSortName by com.overclocked.launcher.data.DualScreenBus.msSort.collectAsState()
    val sort: MsSort = if (dualMirror) {
        MsSort.entries.firstOrNull { it.name == sharedSortName } ?: MsSort.RECENT
    } else localSort
    val setSort: (MsSort) -> Unit = { srt ->
        localSort = srt
        com.overclocked.launcher.data.DualScreenBus.setMsSort(srt.name)
    }
    var chipFocused by remember { mutableStateOf(false) }
    var restoreFocusId by remember { mutableStateOf<String?>(null) }
    val cardFocus = remember { mutableMapOf<String, FocusRequester>() }
    val emptyMsgFocus = remember { FocusRequester() }

    // RA sync state for the overall card's sync line.
    var raSyncing by remember { mutableStateOf(false) }
    var raSyncedCount by remember { mutableStateOf(0) }
    var raSyncTotal by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) { RiftPoints.init(context) }

    // Award Rift points for RA unlocks: resolve sets sequentially
    // (cached per process, shared with the Achievements tab) and
    // award each Ok result. RiftPoints guards once-per-achievement,
    // so re-syncs never double-pay; the first sync awards everything
    // already earned.
    LaunchedEffect(username, games) {
        val user = username
        if (user == null) {
            raSyncing = false
            return@LaunchedEffect
        }
        val raGames = games.filter {
            RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null
        }
        raSyncTotal = raGames.size
        raSyncedCount = 0
        raSyncing = raGames.isNotEmpty()
        for (game in raGames) {
            val result = RetroAchievements.resolveGame(context, game)
            if (result is RetroAchievements.ResolveResult.Ok) {
                RiftPoints.award(context, user, result.progress)
            }
            raSyncedCount += 1
        }
        raSyncing = false
    }

    // Coming back from a game detail lands focus on its cover card.
    LaunchedEffect(restoreFocusId) {
        val id = restoreFocusId ?: return@LaunchedEffect
        delay(60)
        runCatching { cardFocus[id]?.requestFocus() }
        restoreFocusId = null
    }

    BackHandler(enabled = detailId != null) {
        restoreFocusId = detailId
        detailId = null
    }

    val legacyStates = remember(playtime, games, beatenGameIds) {
        Milestones.evaluate(playtime, games, beatenGameIds)
    }
    val states = milestoneStates ?: legacyStates
    val milestonePoints = Milestones.totalPoints(states)
    val totalRiftPoints = milestonePoints + raRiftPoints
    val unlockedTypes = states.count { it.unlocked }
    val overallPercent = Milestones.percentOf(states)

    val playedEntries = remember(playtime) {
        playtime.entries.filter { (k, v) -> k.startsWith("game:") && v.sessions > 0 }
    }
    val allDays = remember(playedEntries) { playedEntries.flatMap { it.value.playedDays }.toSet() }
    val today = System.currentTimeMillis() / 86_400_000L
    val streak = PlaySessions.currentStreak(allDays, today)
    val bestStreak = remember(allDays) { msBestStreak(allDays) }
    val nextClosest = Milestones.nextMilestone(states)

    val summaries = remember(games, playtime, comebackGameIds, gameFirstSeen, trackingStartMs, states) {
        val backlogEarned = states.firstOrNull { it.def.id == "backlog-breaker" }?.unlocked == true
        games.map { game ->
            val entry = playtime["game:${game.id}"]
            val firstSeen = gameFirstSeen[game.id] ?: 0L
            val backlogAgeDays = if (firstSeen > 0L && (entry?.sessions ?: 0) == 0) {
                ((System.currentTimeMillis() - maxOf(firstSeen, trackingStartMs)) / 86_400_000L)
                    .toInt().coerceAtLeast(0)
            } else 0
            val gameStates = Milestones.forGame(
                entry, game.title,
                Milestones.GameMilestoneExtras(
                    comebackEarned = game.id in comebackGameIds,
                    backlogEarned = backlogEarned && (entry?.sessions ?: 0) > 0 &&
                        firstSeen > 0L &&
                        ((entry?.lastPlayedEpochMs ?: 0L) - maxOf(firstSeen, trackingStartMs)) >= 90L * 86_400_000L,
                    backlogAgeDays = backlogAgeDays,
                ),
            )
            MsGameSummary(
                game = game,
                states = gameStates,
                percent = Milestones.percentOf(gameStates),
                earnedPoints = Milestones.totalPoints(gameStates),
                next = Milestones.nextMilestone(gameStates),
                played = (entry?.sessions ?: 0) > 0,
                lastPlayedEpochMs = entry?.lastPlayedEpochMs ?: 0L,
            )
        }
    }
    val detail = summaries.firstOrNull { it.game.id == detailId }

    val firstSortedId = remember(summaries, sort) {
        msSortedSummaries(summaries, sort).firstOrNull()?.game?.id
    }
    val claimEntry: () -> Boolean = {
        if (detailId != null) {
            false
        } else {
            val req = if (firstSortedId != null) cardFocus[firstSortedId] else emptyMsgFocus
            runCatching {
                req?.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val latestClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { latestClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }

    // Dual screen, list view: the default Milestones library stays on the main screen
    // with the usual chrome. The other screen lists the focused game's milestones.
    // Hover / focus follows the game under the cursor. Swap screens exchanges the
    // halves: the milestone list moves into this content area and the library is
    // mirrored onto the bottom screen. Leaving the tab clears the scene.
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val msFocusGameId by com.overclocked.launcher.data.DualScreenBus.msFocusGameId.collectAsState()
    val msFocusMilestoneId by com.overclocked.launcher.data.DualScreenBus.msFocusMilestoneId.collectAsState()
    val dualSwapped by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
    val msDualGame = if (dualActive) summaries.firstOrNull { it.game.id == msFocusGameId } else null
    if (dualActive && !dualMirror) {
        val bus = com.overclocked.launcher.data.DualScreenBus
        androidx.compose.runtime.DisposableEffect(
            playtime, games, beatenGameIds, gameArtwork, gameHeroArtwork, gameLogoArtwork,
            milestoneStates, capturesCount, comebackGameIds, gameFirstSeen, trackingStartMs,
        ) {
            bus.setMilestonesList(
                com.overclocked.launcher.data.DualScreenBus.MilestonesListInputs(
                    playtime = playtime,
                    games = games,
                    beatenGameIds = beatenGameIds,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    gameLogoArtwork = gameLogoArtwork,
                    milestoneStates = milestoneStates,
                    capturesCount = capturesCount,
                    comebackGameIds = comebackGameIds,
                    gameFirstSeen = gameFirstSeen,
                    trackingStartMs = trackingStartMs,
                )
            )
            onDispose {
                bus.setMilestonesList(null)
                bus.setMsFocusGame(null)
                bus.setMsFocusMilestone(null)
                bus.setMsSummaryFocused(false)
            }
        }
        androidx.compose.runtime.LaunchedEffect(sort) { bus.setMsSort(sort.name) }
        val dualScene: com.overclocked.launcher.data.DualScene =
            com.overclocked.launcher.data.DualScene.MilestonesListScene(
                states = msDualGame?.states ?: states,
                gameTitle = msDualGame?.game?.title,
                highlightId = if (msDualGame != null) msDualGame.next?.def?.id else msFocusMilestoneId,
            )
        androidx.compose.runtime.DisposableEffect(dualScene) {
            com.overclocked.launcher.data.DualScreenBus.show(dualScene)
            onDispose { com.overclocked.launcher.data.DualScreenBus.clear(dualScene) }
        }
        // LB / RB keep switching Games / Milestones / Achievements while browsing.
        androidx.compose.runtime.DisposableEffect(Unit) {
            bus.setGameCycling(false)
            onDispose { bus.setGameCycling(false) }
        }
    }

    val msMilestoneFocused: ((String) -> Unit)? = if (dualActive) {
        { id ->
            com.overclocked.launcher.data.DualScreenBus.setMsSummaryFocused(true)
            com.overclocked.launcher.data.DualScreenBus.setMsFocusMilestone(id)
            com.overclocked.launcher.data.DualScreenBus.setMsFocusGame(null)
        }
    } else null

    Column(
        modifier = modifier.fillMaxWidth()
            // LB / RB cycle the sort while a sort chip has focus
            // (mockup hint). Everywhere else the bumpers keep their
            // app-level job; chips also work with D-pad + A.
            .onPreviewKeyEvent { event ->
                if (!chipFocused || detailId != null || event.type != KeyEventType.KeyDown) {
                    false
                } else when (event.key) {
                    Key.ButtonL1 -> {
                        setSort(MsSort.entries[(sort.ordinal + MsSort.entries.size - 1) % MsSort.entries.size])
                        true
                    }
                    Key.ButtonR1 -> {
                        setSort(MsSort.entries[(sort.ordinal + 1) % MsSort.entries.size])
                        true
                    }
                    else -> false
                }
            }
    ) {
        // 0.5.6 library polish (mockup B): the title, subtitle and
        // points pill moved to the shared library header — no
        // in-page title block here anymore. The breakdown stays in
        // the overall card below.
        if (dualActive && dualSwapped && !dualMirror) {
            // Swap screens: the focused game's milestone list takes this content area;
            // the library is mirrored on the bottom display. Chrome stays on the main screen.
            com.overclocked.launcher.ui.dual.DualListsOnTop(Modifier.fillMaxWidth().height(640.dp))
            return@Column
        }
        if (detail != null) {
            MsGameDetail(
                summary = detail,
                entry = playtime["game:${detail.game.id}"],
                beaten = detail.game.id in beatenGameIds,
                boxArtPath = gameArtwork[detail.game.id],
                heroArtPath = gameHeroArtwork[detail.game.id],
                logoArtPath = gameLogoArtwork[detail.game.id],
                onBack = {
                    restoreFocusId = detailId
                    detailId = null
                },
            )
            MsHintsFooter(inDetail = true)
            return@Column
        }

        MsOverallCard(
            unlockedTypes = unlockedTypes,
            totalTypes = states.size,
            overallPercent = overallPercent,
            streak = streak,
            bestStreak = bestStreak,
            nextClosest = nextClosest,
            milestonePoints = milestonePoints,
            raRiftPoints = raRiftPoints,
            raSignedIn = username != null,
            raSyncing = raSyncing,
            raSyncedCount = raSyncedCount,
            raSyncTotal = raSyncTotal,
            onFocused = if (dualActive) {
                {
                    com.overclocked.launcher.data.DualScreenBus.setMsSummaryFocused(true)
                    com.overclocked.launcher.data.DualScreenBus.setMsFocusGame(null)
                    com.overclocked.launcher.data.DualScreenBus.setMsFocusMilestone(null)
                }
            } else null,
        )
        Spacer(Modifier.height(20.dp))

        // Round 2: sort options only, no "SORT" label — Achievements
        // doesn't carry one either; the chips read as sorting on
        // their own.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MsSort.entries.forEach { option ->
                    MsChip(
                        label = option.label,
                        selected = sort == option,
                        onClick = { setSort(option) },
                        modifier = Modifier.onFocusChanged { chipFocused = it.isFocused },
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        val sorted = when (sort) {
            MsSort.RECENT -> summaries.sortedWith(
                compareByDescending<MsGameSummary> { it.lastPlayedEpochMs }
                    .thenBy { it.game.title.lowercase(Locale.US) }
            )
            MsSort.CLOSEST -> summaries.sortedWith(
                compareBy<MsGameSummary> { it.next == null }
                    .thenByDescending { it.next?.progressFraction ?: 0f }
                    .thenBy { it.game.title.lowercase(Locale.US) }
            )
            MsSort.AZ -> summaries.sortedBy { it.game.title.lowercase(Locale.US) }
        }

        if (sorted.isEmpty()) {
            MsMessageCard(
                "No games in your library yet — link a ROM folder and your milestone shelf will fill in here.",
                modifier = Modifier.focusRequester(emptyMsgFocus)
            )
        } else {
            // Cover grid: 4 across (mockup), chunked rows.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Round 2: same breakpoints as Achievements, so both
                // pages sit 4-across at the same widths and flipping
                // between them feels like one surface.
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
                            rowGames.forEach { summary ->
                                MsGameCard(
                                    summary = summary,
                                    beaten = summary.game.id in beatenGameIds,
                                    boxArtPath = gameArtwork[summary.game.id],
                                    heroArtPath = gameHeroArtwork[summary.game.id],
                                    logoArtPath = gameLogoArtwork[summary.game.id],
                                    onOpen = {
                                        if (dualActive) {
                                            // Dual screen: A / click picks the game; the library stays on the
                                            // main screen and the other screen lists that game's milestones.
                                            com.overclocked.launcher.data.DualScreenBus.setMsFocusGame(summary.game.id)
                                            com.overclocked.launcher.data.DualScreenBus.setMsFocusMilestone(null)
                                        } else detailId = summary.game.id
                                    },
                                    onFocused = if (dualActive) {
                                        {
                                            com.overclocked.launcher.data.DualScreenBus.setMsSummaryFocused(false)
                                            com.overclocked.launcher.data.DualScreenBus.setMsFocusGame(summary.game.id)
                                            com.overclocked.launcher.data.DualScreenBus.setMsFocusMilestone(null)
                                        }
                                    } else null,
                                    selected = dualActive && msFocusGameId == summary.game.id,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                        .focusRequester(cardFocus.getOrPut(summary.game.id) { FocusRequester() }),
                                )
                            }
                            repeat(columns - rowGames.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 0.6.0: Tonight's Chase rail, then tier sections
        // (Easy → Legendary), closest-first inside each tier.
        MsChaseRail(
            states = states.filter { it.def.tier == Milestones.Tier.CHASE },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )
        MsTierSection(
            tier = Milestones.Tier.EASY,
            subtitle = "Quick wins to get you rolling",
            states = states.filter { it.def.tier == Milestones.Tier.EASY },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )
        MsTierSection(
            tier = Milestones.Tier.MEDIUM,
            subtitle = "Real habits, real progress",
            states = states.filter { it.def.tier == Milestones.Tier.MEDIUM },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )
        MsTierSection(
            tier = Milestones.Tier.HARD,
            subtitle = "For the committed",
            states = states.filter { it.def.tier == Milestones.Tier.HARD },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )
        MsTierSection(
            tier = Milestones.Tier.LEGENDARY,
            subtitle = "The long game",
            states = states.filter { it.def.tier == Milestones.Tier.LEGENDARY },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )
        MsTierSection(
            tier = Milestones.Tier.FINISHER,
            subtitle = "The final climb",
            states = states.filter { it.def.tier == Milestones.Tier.FINISHER },
            capturesCount = capturesCount,
            onRequestCapturesAccess = onRequestCapturesAccess,
            onMilestoneFocused = msMilestoneFocused,
            focusedMilestoneId = if (dualActive && msDualGame == null) msFocusMilestoneId else null,
        )

        // Honest-by-design note (mockup strip, points line updated
        // for the RA conversion Chris asked for).
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth()
                .background(accent.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(horizontal = 17.dp, vertical = 14.dp)
        ) {
            Text(
                "Honest by design: Milestones use only what Rift tracks — playtime, sessions, days played, " +
                    "beaten flags, favorites, playlists, and your library. Rift can't see inside a game, so " +
                    "there are no boss-kill or collectible milestones here. Earned badges stay earned. " +
                    "Milestones pay 50–1,500 Rift points; RetroAchievements unlocks convert onto their own " +
                    "scale — the breakdown above shows each source, and every achievement pays out exactly once.",
                style = sans(14f, 500, MsMuted, lineHeight = 1.55f),
            )
        }

        MsHintsFooter(inDetail = false)
    }
}

/** Longest run of consecutive played days (the mockup's "best"). */
private fun msBestStreak(days: Set<Long>): Int {
    if (days.isEmpty()) return 0
    var best = 1
    var run = 1
    val sorted = days.sorted()
    for (i in 1 until sorted.size) {
        run = if (sorted[i] == sorted[i - 1] + 1L) run + 1 else 1
        if (run > best) best = run
    }
    return best
}

/** Mockup .overall: unlocked types, streak, next-closest callout. */
@Composable
private fun MsOverallCard(
    unlockedTypes: Int,
    totalTypes: Int,
    overallPercent: Int,
    streak: Int,
    bestStreak: Int,
    nextClosest: Milestones.State?,
    milestonePoints: Int,
    raRiftPoints: Int,
    raSignedIn: Boolean,
    raSyncing: Boolean,
    raSyncedCount: Int,
    raSyncTotal: Int,
    onFocused: (() -> Unit)? = null,
) {
    val accent = LocalAccentColor.current
    Column(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(TileBorder, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .then(
                if (onFocused != null) Modifier
                    .onFocusChanged { if (it.isFocused || it.hasFocus) onFocused() }
                    .focusable()
                    .focusOutline(18.dp)
                else Modifier
            )
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Unlocked milestone types.
            Column(Modifier.weight(1.35f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$unlockedTypes / $totalTypes", style = riftTitle(34f, 800, MsInk), maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    Text("unlocked", style = sans(15f, 500, MsMuted), maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "MILESTONE TYPES · $overallPercent%",
                    style = mono(10f, 700, MsMuted, spacingEm = 0.14f),
                    maxLines = 1,
                )
                Spacer(Modifier.height(9.dp))
                MsProgressBar(fraction = overallPercent / 100f, mastered = overallPercent == 100, heightDp = 9)
            }
            Spacer(Modifier.width(20.dp))
            // Current streak, toward the 30-day Month of Play.
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$streak", style = riftTitle(34f, 800, accent), maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    Text("days", style = sans(15f, 500, MsMuted), maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "CURRENT STREAK · BEST $bestStreak",
                    style = mono(10f, 700, MsMuted, spacingEm = 0.14f),
                    maxLines = 1,
                )
                Spacer(Modifier.height(9.dp))
                MsProgressBar(fraction = (streak / 30f).coerceIn(0f, 1f), mastered = streak >= 30, heightDp = 9)
            }
            Spacer(Modifier.width(20.dp))
            // Next-closest callout.
            Column(
                Modifier.weight(1f)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 15.dp, vertical = 13.dp)
            ) {
                Text("NEXT CLOSEST", style = mono(10f, 700, accent, spacingEm = 0.14f), maxLines = 1)
                Spacer(Modifier.height(5.dp))
                Text(
                    if (nextClosest == null) {
                        "Every milestone unlocked. Legend status."
                    } else {
                        val gamePart = nextClosest.bestGameTitle?.let { " in $it" } ?: ""
                        val remainingPart = nextClosest.remainingText.takeIf { it.isNotEmpty() }
                            ?.let { " · $it" } ?: ""
                        "${nextClosest.def.title}$gamePart — ${nextClosest.progressText}$remainingPart (+${nextClosest.def.points} pts)"
                    },
                    style = sans(14f, 600, MsInk, lineHeight = 1.45f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        // Points breakdown + RA sync state.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Milestones %,d pts · Achievements %,d pts".format(Locale.US, milestonePoints, raRiftPoints),
                style = sans(13f, 600, MsMuted),
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    raSyncing -> "Syncing RetroAchievements… $raSyncedCount / $raSyncTotal"
                    !raSignedIn -> "Sign in to RetroAchievements to earn Rift points from achievements"
                    else -> "RetroAchievements synced"
                },
                style = sans(12.5f, 500, MsFaint),
                maxLines = 1,
            )
        }
    }
}

/** Mockup .bar: track with pink-to-accent fill, gold when mastered. */
@Composable
private fun MsProgressBar(fraction: Float, mastered: Boolean, heightDp: Int, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Box(
        modifier.fillMaxWidth().height(heightDp.dp)
            .background(MsTrack, RoundedCornerShape(99.dp))
            .clip(RoundedCornerShape(99.dp)),
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0f) {
            Box(
                Modifier.fillMaxWidth(clamped).fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            if (mastered) listOf(MsGoldDark, MsGold)
                            else listOf(MsPink, accent)
                        ),
                        RoundedCornerShape(99.dp),
                    )
            )
        }
    }
}

/** Mockup .chip: pill, tile fill, accent when selected. */
@Composable
private fun MsChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Box(
        modifier
            .background(if (selected) accent else tileCardColor(), RoundedCornerShape(99.dp))
            .border(1.dp, if (selected) accent else MsLine, RoundedCornerShape(99.dp))
            .ccClick(99.dp, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = sans(13.5f, 700, if (selected) accent.readableOn() else MsMuted),
            maxLines = 1,
        )
    }
}

/** Mockup .mastered-tag: gold pill. */
@Composable
private fun MsMasteredTag() {
    Box(
        Modifier
            .background(MsGold.copy(alpha = 0.18f), RoundedCornerShape(99.dp))
            .border(1.dp, MsGold.copy(alpha = 0.7f), RoundedCornerShape(99.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text("★ MASTERED", style = mono(10f, 700, MsGold, spacingEm = 0.1f), maxLines = 1)
    }
}

/** Initials monogram for placeholder covers ("CT", "SotN"). */
private fun msMonogram(title: String): String {
    val words = title.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    if (words.size == 1) return words[0].take(2)
    return words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
}

/**
 * Cover art, mockup .cover: hero art with the game logo layered
 * bottom-left, system chip top-left, percent badge top-right.
 * Box art when there is no hero; gradient + monogram when there is
 * no art at all. Unplayed games sit dimmed and desaturated.
 */
@Composable
private fun MsCover(
    game: GameEntry,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    dimmed: Boolean,
    percentBadge: Int?,
    modifier: Modifier = Modifier,
    preferBoxArt: Boolean = false,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val hero = rememberArtworkBitmap(context, heroArtPath, maxDim = 640)
    val box = rememberArtworkBitmap(context, boxArtPath, maxDim = 640)
    val logoLoaded = rememberArtworkBitmap(context, logoArtPath, maxDim = 480)
    val art = if (preferBoxArt) box ?: hero else hero ?: box
    val logo = if (preferBoxArt && box != null) null else logoLoaded
    val gradient = MsCoverGrads[(game.title.hashCode() and Int.MAX_VALUE) % MsCoverGrads.size]
    val saturation = remember { ColorMatrix().apply { setToSaturation(0.15f) } }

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
                    Brush.linearGradient(gradient, start = Offset(0f, 0f), end = Offset(600f, 600f))
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (logo == null) {
                    Text(
                        msMonogram(game.title),
                        style = riftTitle(40f, 800, Color.White.copy(alpha = 0.94f)).copy(
                            shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 14f)
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        // Sheen + bottom shade over the art.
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
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 10.dp)
                    .height(30.dp)
                    .widthIn(max = 140.dp),
            )
        }
        if (dimmed) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        }
        // System chip, top-left (mockup).
        Box(
            Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 8.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                game.system.label.uppercase(Locale.US),
                style = mono(9.5f, 700, Color.White.copy(alpha = 0.92f), spacingEm = 0.12f),
                maxLines = 1,
            )
        }
        if (percentBadge != null) {
            val full = percentBadge == 100
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp)
                    .background(
                        when {
                            full -> MsGold
                            percentBadge == 0 -> Color.Black.copy(alpha = 0.55f)
                            else -> accent
                        },
                        RoundedCornerShape(99.dp),
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    "$percentBadge%",
                    style = sans(
                        12.5f, 800,
                        when {
                            full -> MsGoldInk
                            percentBadge == 0 -> MsMuted
                            else -> accent.readableOn()
                        },
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Mockup .tile: cover, title, meta, next-milestone bar + line. */
@Composable
private fun MsGameCard(
    summary: MsGameSummary,
    beaten: Boolean,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    /** Dual screen: called when the card takes focus so the companion list can follow it. */
    onFocused: (() -> Unit)? = null,
    selected: Boolean = false,
) {
    val mastered = summary.percent == 100
    val next = summary.next
    Column(
        modifier
            .alpha(if (summary.played) 1f else 0.55f)
            .background(tileCardColor(), RoundedCornerShape(16.dp))
            .border(
                if (mastered) 1.5.dp else 1.dp,
                if (mastered) SolidColor(MsGold.copy(alpha = 0.7f)) else TileBorder.brush,
                RoundedCornerShape(16.dp),
            )
            .then(if (selected) Modifier.border(2.dp, LocalAccentColor.current, RoundedCornerShape(16.dp)) else Modifier)
            .then(if (onFocused != null) Modifier.onFocusChanged { if (it.isFocused || it.hasFocus) onFocused() } else Modifier)
            .ccClick(16.dp, onClick = onOpen)
            .padding(10.dp),
    ) {
        MsCover(
            game = summary.game,
            boxArtPath = boxArtPath,
            heroArtPath = heroArtPath,
            logoArtPath = logoArtPath,
            dimmed = !summary.played,
            percentBadge = summary.percent,
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3.1f)
                .clip(RoundedCornerShape(11.dp)),
        )
        Spacer(Modifier.height(11.dp))
        Text(
            summary.game.title,
            style = riftTitle(15.5f, 800, MsInk, lineHeight = 1.25f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(40.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "${summary.game.system.label} · ${summary.states.count { it.unlocked }}/9 milestones" +
                if (beaten) " · Beaten" else "",
            style = sans(12.5f, 500, MsMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        MsProgressBar(
            fraction = next?.progressFraction ?: 1f,
            mastered = mastered,
            heightDp = 7,
        )
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    mastered -> "Mastered — all 9 earned"
                    !summary.played -> "Next: First Launch"
                    next != null -> "${next.progressText} to ${next.def.title}"
                    else -> ""
                },
                style = sans(12f, 500, MsMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${summary.earnedPoints} pts",
                style = mono(12f, 700, if (mastered) MsGold else LocalAccentColor.current),
                maxLines = 1,
            )
        }
        if (mastered) {
            Spacer(Modifier.height(9.dp))
            MsMasteredTag()
        }
    }
}

/**
 * Mockup .detail: header with back button, overall bar, filter
 * chips, badge case + inspector.
 */
@Composable
private fun MsGameDetail(
    summary: MsGameSummary,
    entry: PlaytimeEntry?,
    beaten: Boolean,
    boxArtPath: String?,
    heroArtPath: String?,
    logoArtPath: String?,
    onBack: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val game = summary.game
    val e = entry ?: PlaytimeEntry()
    var filter by remember(game.id) { mutableStateOf(MsFilter.ALL) }
    var selectedId by remember(game.id) {
        mutableStateOf(summary.next?.def?.id ?: summary.states.lastOrNull()?.def?.id)
    }
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(game.id) {
        delay(60)
        runCatching { backFocus.requestFocus() }
    }

    Column(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .padding(20.dp),
    ) {
        // Header: title + meta left, back button right.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    game.title,
                    style = riftTitle(24f, 800, MsInk, lineHeight = 1.15f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${game.system.label} · ${Milestones.formatHours(e.totalMinutes)} hrs · " +
                        "${e.sessions} sessions · longest session ${Milestones.formatHours(e.longestSessionMinutes)} hrs" +
                        if (beaten) " · Beaten ✓" else "",
                    style = sans(13.5f, 500, MsMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(
                Modifier
                    .focusRequester(backFocus)
                    .background(tileCardElevatedColor(), RoundedCornerShape(999.dp))
                    .border(TileBorder, RoundedCornerShape(999.dp))
                    .ccClick(999.dp, onClick = onBack)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("← All games", style = sans(14f, 600, MsMuted), maxLines = 1)
                Spacer(Modifier.width(8.dp))
                HintGlyph("B", Cc.Bad)
            }
        }
        Spacer(Modifier.height(16.dp))
        MsProgressBar(fraction = summary.percent / 100f, mastered = summary.percent == 100, heightDp = 9)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${summary.states.count { it.unlocked }} of ${summary.states.size} milestones · ${summary.percent}%",
                style = sans(13f, 600, MsMuted),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${summary.earnedPoints} / ${summary.states.sumOf { it.def.points }} pts",
                style = sans(13f, 800, if (summary.percent == 100) MsGold else accent),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(16.dp))

        // Filter chips with counts.
        val earnedCount = summary.states.count { it.unlocked }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MsChip(label = "All ${summary.states.size}", selected = filter == MsFilter.ALL, onClick = { filter = MsFilter.ALL })
            MsChip(label = "Earned $earnedCount", selected = filter == MsFilter.EARNED, onClick = { filter = MsFilter.EARNED })
            MsChip(label = "Locked ${summary.states.size - earnedCount}", selected = filter == MsFilter.LOCKED, onClick = { filter = MsFilter.LOCKED })
        }
        Spacer(Modifier.height(16.dp))

        val visible = summary.states.filter { state ->
            when (filter) {
                MsFilter.ALL -> true
                MsFilter.EARNED -> state.unlocked
                MsFilter.LOCKED -> !state.unlocked
            }
        }
        val selected = summary.states.firstOrNull { it.def.id == selectedId }
            ?: visible.firstOrNull()
            ?: summary.states.firstOrNull()

        if (visible.isEmpty()) {
            Text(
                when (filter) {
                    MsFilter.EARNED -> "Nothing earned yet — First Launch is waiting."
                    MsFilter.LOCKED -> "Nothing left locked. Every milestone in this game."
                    MsFilter.ALL -> "This game has no milestones."
                },
                style = sans(14f, 500, MsMuted),
            )
            return@Column
        }

        // Badge case (left) + inspector (right).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            BoxWithConstraints(Modifier.weight(1.7f)) {
                val columns = ((maxWidth.value + 10f) / 150f).toInt().coerceIn(2, 3)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visible.chunked(columns).forEach { rowTiles ->
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowTiles.forEach { state ->
                                MsBadgeTile(
                                    state = state,
                                    selected = state.def.id == selected?.def?.id,
                                    onSelect = { selectedId = state.def.id },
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
            if (selected != null) {
                MsInspector(state = selected, gameTitle = game.title, modifier = Modifier.weight(1f))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** Mockup badge tile: tier icon disc, name, earned/progress, points. */
@Composable
private fun MsBadgeTile(
    state: Milestones.State,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val tier = msTierColor(state.def.tier)
    Column(
        modifier
            .alpha(if (state.unlocked) 1f else 0.62f)
            .background(tileCardElevatedColor(), RoundedCornerShape(14.dp))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) accent else MsLine,
                RoundedCornerShape(14.dp),
            )
            .onFocusChanged { if (it.isFocused) onSelect() }
            .ccClick(14.dp, onClick = onSelect)
            .padding(13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MsTierIcon(state = state, sizeDp = 40)
        Text(
            state.def.title,
            style = riftTitle(14.5f, 800, if (state.unlocked) MsInk else MsMuted, lineHeight = 1.3f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(38.dp),
        )
        Text(
            if (state.unlocked) "Earned" else state.progressText,
            style = sans(12f, 500, if (state.unlocked) MsGreen else MsMuted),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${state.def.points} pts",
            style = mono(12f, 700, tier),
            maxLines = 1,
        )
    }
}

/** Mockup inspector: selected milestone, progress, status, points. */
@Composable
private fun MsInspector(state: Milestones.State, gameTitle: String, modifier: Modifier = Modifier) {
    val tier = msTierColor(state.def.tier)
    Column(
        modifier
            .background(Color.Black.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
            .border(1.dp, MsLine, RoundedCornerShape(14.dp))
            .padding(18.dp),
    ) {
        MsTierIcon(state = state, sizeDp = 54)
        Spacer(Modifier.height(12.dp))
        Text(state.def.title, style = riftTitle(20f, 800, MsInk, lineHeight = 1.2f), maxLines = 2)
        Spacer(Modifier.height(6.dp))
        Text(
            state.def.description,
            style = sans(14f, 500, MsMuted, lineHeight = 1.45f),
        )
        Spacer(Modifier.height(14.dp))
        MsProgressBar(fraction = state.progressFraction, mastered = state.unlocked, heightDp = 7)
        Spacer(Modifier.height(8.dp))
        MsKvRow("Progress", state.progressText.ifBlank { "—" })
        MsKvRow("Status", if (state.unlocked) "Earned" else "Locked")
        MsKvRow("Points", "${state.def.points} Rift pts")
        MsKvRow("Game", gameTitle)
        Spacer(Modifier.height(6.dp))
        Text(
            "${state.def.points} pts tier",
            style = mono(11f, 700, tier, spacingEm = 0.1f),
            maxLines = 1,
        )
    }
}

@Composable
private fun MsKvRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = sans(13.5f, 500, MsFaint), maxLines = 1, modifier = Modifier.weight(1f))
        Text(
            value,
            style = sans(13.5f, 700, MsInk),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(MsLine))
}

/** 0.6.0: Tonight's Chase — a horizontal rail of chase cards. */
@Composable
private fun MsChaseRail(
    states: List<Milestones.State>,
    capturesCount: Int?,
    onRequestCapturesAccess: () -> Unit,
    onMilestoneFocused: ((String) -> Unit)? = null,
    focusedMilestoneId: String? = null,
) {
    if (states.isEmpty()) return
    val accent = LocalAccentColor.current
    Spacer(Modifier.height(26.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text("Tonight's Chase", style = riftTitle(19f, 800, MsInk), maxLines = 1, modifier = Modifier.weight(1f))
        Text("Five goals for tonight", style = sans(13.5f, 500, MsMuted), maxLines = 1)
    }
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        states.sortedWith(msClosestFirst).forEach { state ->
            MsTierTile(
                state = state,
                chase = true,
                capturesCount = capturesCount,
                onRequestCapturesAccess = onRequestCapturesAccess,
                onFocused = onMilestoneFocused?.let { cb -> { cb(state.def.id) } },
                highlighted = focusedMilestoneId == state.def.id,
                modifier = Modifier.width(240.dp),
            )
        }
    }
}

/** 0.6.0: one tier section — header + closest-first badge grid. */
@Composable
private fun MsTierSection(
    tier: Milestones.Tier,
    subtitle: String,
    states: List<Milestones.State>,
    capturesCount: Int?,
    onRequestCapturesAccess: () -> Unit,
    onMilestoneFocused: ((String) -> Unit)? = null,
    focusedMilestoneId: String? = null,
) {
    if (states.isEmpty()) return
    Spacer(Modifier.height(26.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(tier.label, style = riftTitle(19f, 800, when (tier) { Milestones.Tier.LEGENDARY -> MsGold; Milestones.Tier.FINISHER -> MsGoldDark; Milestones.Tier.MEDIUM -> LocalAccentColor.current; else -> MsInk }), maxLines = 1, modifier = Modifier.weight(1f))
        Text(subtitle, style = sans(13.5f, 500, MsMuted), maxLines = 1)
    }
    Spacer(Modifier.height(12.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 620.dp -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            states.sortedWith(msClosestFirst).chunked(columns).forEach { rowTiles ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowTiles.forEach { state ->
                        MsTierTile(
                            state = state,
                            chase = false,
                            capturesCount = capturesCount,
                            onRequestCapturesAccess = onRequestCapturesAccess,
                            onFocused = onMilestoneFocused?.let { cb -> { cb(state.def.id) } },
                            highlighted = focusedMilestoneId == state.def.id,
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
}

/** Closest-first within a tier: locked by progress desc, earned last. */
private val msClosestFirst: Comparator<Milestones.State> =
    compareBy<Milestones.State> { it.unlocked }
        .thenByDescending { it.progressFraction }
        .thenBy { it.def.threshold }

/**
 * 0.6.0 milestone card: tier icon, category label, title,
 * progress with remaining, points. Legendary cards carry the
 * gold frame; chase cards carry the accent chase treatment.
 * The Shutterbug card requests captures access on tap while
 * the count is unknown.
 */
@Composable
private fun MsTierTile(
    state: Milestones.State,
    chase: Boolean,
    capturesCount: Int?,
    onRequestCapturesAccess: () -> Unit,
    modifier: Modifier = Modifier,
    /** Dual screen: called when the tile takes focus so the companion list can follow it. */
    onFocused: (() -> Unit)? = null,
    highlighted: Boolean = false,
) {
    val accent = LocalAccentColor.current
    val tier = msTierColor(state.def.tier)
    val legendary = state.def.tier == Milestones.Tier.LEGENDARY || state.def.tier == Milestones.Tier.FINISHER
    val needsCaptures = state.def.id == "shutterbug" && capturesCount == null && !state.unlocked
    Column(
        modifier
            .alpha(if (state.unlocked) 1f else 0.62f)
            .background(
                if (legendary) MsGold.copy(alpha = 0.07f) else tileCardColor(),
                RoundedCornerShape(14.dp)
            )
            .border(
                when {
                    legendary -> 1.5.dp
                    chase -> 1.5.dp
                    else -> 1.dp
                },
                when {
                    legendary -> SolidColor(MsGold.copy(alpha = 0.75f))
                    chase -> SolidColor(accent.copy(alpha = 0.65f))
                    else -> TileBorder.brush
                },
                RoundedCornerShape(14.dp)
            )
            .then(if (highlighted) Modifier.border(2.dp, accent, RoundedCornerShape(14.dp)) else Modifier)
            .then(
                if (needsCaptures) Modifier.ccClick(14.dp, onClick = onRequestCapturesAccess)
                else if (onFocused != null) Modifier.ccClick(14.dp, onClick = onFocused)
                else Modifier
            )
            .then(
                if (onFocused != null) Modifier.onFocusChanged { if (it.isFocused) onFocused() }
                else Modifier
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MsTierIcon(state = state, sizeDp = 38)
            Spacer(Modifier.width(10.dp))
            Text(
                state.def.category.label.uppercase(Locale.US),
                style = mono(9.5f, 700, MsFaint, spacingEm = 0.12f),
                maxLines = 1,
            )
        }
        Text(
            state.def.title,
            style = riftTitle(14.5f, 800, MsInk, lineHeight = 1.3f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(38.dp),
        )
        Text(
            when {
                state.unlocked -> "Earned"
                state.remainingText.isNotEmpty() -> "${state.progressText} · ${state.remainingText}"
                else -> state.progressText
            },
            style = sans(12f, 500, if (state.unlocked) MsGreen else MsMuted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (state.unlocked) "${state.def.points} pts · Earned" else "${state.def.points} pts",
            style = mono(12f, 700, tier),
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        // Tier-solid bar (mockup category tiles).
        Box(
            Modifier.fillMaxWidth().height(6.dp)
                .background(MsTrack, RoundedCornerShape(99.dp))
                .clip(RoundedCornerShape(99.dp)),
        ) {
            val fraction = state.progressFraction.coerceIn(0f, 1f)
            if (fraction > 0f) {
                Box(
                    Modifier.fillMaxWidth(fraction).fillMaxHeight()
                        .background(tier, RoundedCornerShape(99.dp))
                )
            }
        }
    }
}

@Composable
private fun MsMessageCard(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .background(tileCardColor(), com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .border(TileBorder, com.overclocked.launcher.ui.theme.themeTileShape(18.dp))
            .focusOutline(18.dp)
            .focusable()
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(text, style = sans(14.5f, 500, MsMuted, lineHeight = 1.5f))
    }
}

/**
 * Controller hints footer (mockup): D-pad Navigate · A Select ·
 * B Back · LB RB Change sort. Glyphs come from [HintGlyph], so they
 * follow the Xbox / Nintendo / PlayStation setting exactly like the
 * home screen — Nintendo swaps A/B, PlayStation draws Cross/Circle.
 */
@Composable
private fun MsHintsFooter(inDetail: Boolean) {
    Spacer(Modifier.height(20.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(MsLine))
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MsHint(key = null, label = "Navigate")
        MsHint(key = "A", label = "Select")
        MsHint(key = "B", label = "Back")
        if (!inDetail) {
            MsHint(key = "LB RB", label = "Change sort")
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun MsHint(key: String?, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (key == null) {
            // D-pad glyph from the shared glyph system (drawn plus).
            HintGlyph("D-pad", null)
        } else {
            HintGlyph(
                key,
                when (key) {
                    "A" -> Cc.Ok
                    "B" -> Cc.Bad
                    else -> null
                },
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(label, style = sans(13.5f, 500, MsMuted), maxLines = 1)
    }
}

/**
 * Tier icon disc (mockup): tier-tinted circle with a drawn glyph per
 * milestone — play, clock, target, flame, bolt, crown, marathon
 * path, repeat, heart, calendar, trophy, stack, globe, flag, check,
 * hourglass. Locked icons sit desaturated via the tile alpha.
 */
@Composable
private fun MsTierIcon(state: Milestones.State, sizeDp: Int) {
    val tier = msTierColor(state.def.tier)
    Box(
        Modifier.size(sizeDp.dp)
            .background(tier.copy(alpha = 0.20f), CircleShape)
            .border(
                1.5.dp,
                // Tonight's Chase: pink disc and glyph, accent outline ring.
                if (state.def.tier == Milestones.Tier.CHASE) LocalAccentColor.current else tier,
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size((sizeDp * 0.52f).dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.09f)
            when (state.def.id) {
                "first-launch", "first-steps" -> drawPath(
                    Path().apply {
                        moveTo(w * 0.32f, h * 0.2f)
                        lineTo(w * 0.8f, h * 0.5f)
                        lineTo(w * 0.32f, h * 0.8f)
                        close()
                    },
                    color = tier,
                )
                "getting-into-it", "total-10" -> {
                    drawCircle(tier, radius = w * 0.4f, style = stroke)
                    drawLine(tier, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.28f), strokeWidth = w * 0.09f)
                    drawLine(tier, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.68f, h * 0.6f), strokeWidth = w * 0.09f)
                }
                "dedicated" -> {
                    drawCircle(tier, radius = w * 0.42f, style = stroke)
                    drawCircle(tier, radius = w * 0.24f, style = stroke)
                    drawCircle(tier, radius = w * 0.08f)
                }
                "obsessed" -> drawPath(
                    Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        cubicTo(w * 0.72f, h * 0.32f, w * 0.86f, h * 0.48f, w * 0.86f, h * 0.66f)
                        cubicTo(w * 0.86f, h * 0.86f, w * 0.7f, h * 0.94f, w * 0.5f, h * 0.94f)
                        cubicTo(w * 0.3f, h * 0.94f, w * 0.14f, h * 0.86f, w * 0.14f, h * 0.66f)
                        cubicTo(w * 0.14f, h * 0.48f, w * 0.3f, h * 0.3f, w * 0.5f, h * 0.08f)
                        close()
                    },
                    color = tier,
                )
                "hardcore" -> drawPath(
                    Path().apply {
                        moveTo(w * 0.56f, h * 0.04f)
                        lineTo(w * 0.24f, h * 0.56f)
                        lineTo(w * 0.46f, h * 0.56f)
                        lineTo(w * 0.4f, h * 0.96f)
                        lineTo(w * 0.78f, h * 0.42f)
                        lineTo(w * 0.54f, h * 0.42f)
                        close()
                    },
                    color = tier,
                )
                "legend" -> drawPath(
                    Path().apply {
                        moveTo(w * 0.12f, h * 0.78f)
                        lineTo(w * 0.12f, h * 0.34f)
                        lineTo(w * 0.34f, h * 0.52f)
                        lineTo(w * 0.5f, h * 0.22f)
                        lineTo(w * 0.66f, h * 0.52f)
                        lineTo(w * 0.88f, h * 0.34f)
                        lineTo(w * 0.88f, h * 0.78f)
                        close()
                    },
                    color = tier,
                )
                "marathon" -> drawPath(
                    Path().apply {
                        moveTo(w * 0.08f, h * 0.72f)
                        cubicTo(w * 0.3f, h * 0.3f, w * 0.45f, h * 0.85f, w * 0.62f, h * 0.5f)
                        cubicTo(w * 0.74f, h * 0.28f, w * 0.84f, h * 0.4f, w * 0.92f, h * 0.3f)
                    },
                    color = tier,
                    style = stroke,
                )
                "regular", "devoted" -> {
                    drawArc(
                        tier, startAngle = -40f, sweepAngle = 270f, useCenter = false,
                        topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.72f),
                        style = stroke,
                    )
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.86f, h * 0.18f)
                            lineTo(w * 0.7f, h * 0.36f)
                            lineTo(w * 0.94f, h * 0.42f)
                            close()
                        },
                        color = tier,
                    )
                }
                "streak-3", "streak-7", "streak-30" -> {
                    drawRect(
                        tier,
                        topLeft = Offset(w * 0.14f, h * 0.2f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.66f),
                        style = stroke,
                    )
                    drawLine(tier, Offset(w * 0.14f, h * 0.38f), Offset(w * 0.86f, h * 0.38f), strokeWidth = w * 0.09f)
                    drawCircle(tier, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.62f))
                }
                "tourist" -> {
                    drawCircle(tier, radius = w * 0.42f, style = stroke)
                    drawLine(tier, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.92f, h * 0.5f), strokeWidth = w * 0.07f)
                    drawArc(
                        tier, startAngle = 90f, sweepAngle = 180f, useCenter = false,
                        topLeft = Offset(w * 0.32f, h * 0.08f),
                        size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.84f),
                        style = stroke,
                    )
                    drawArc(
                        tier, startAngle = -90f, sweepAngle = 180f, useCenter = false,
                        topLeft = Offset(w * 0.32f, h * 0.08f),
                        size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.84f),
                        style = stroke,
                    )
                }
                "beaten-1", "beaten-5" -> {
                    drawLine(tier, Offset(w * 0.22f, h * 0.1f), Offset(w * 0.22f, h * 0.92f), strokeWidth = w * 0.09f)
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.22f, h * 0.12f)
                            lineTo(w * 0.82f, h * 0.26f)
                            lineTo(w * 0.22f, h * 0.44f)
                            close()
                        },
                        color = tier,
                    )
                }
                "total-50", "total-100" -> {
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.24f, h * 0.1f)
                            lineTo(w * 0.76f, h * 0.1f)
                            lineTo(w * 0.56f, h * 0.46f)
                            lineTo(w * 0.76f, h * 0.9f)
                            lineTo(w * 0.24f, h * 0.9f)
                            lineTo(w * 0.44f, h * 0.46f)
                            close()
                        },
                        color = tier,
                        style = stroke,
                    )
                }
                else -> {
                    // Collector tiers and anything new: stacked bars.
                    drawRect(tier, topLeft = Offset(w * 0.16f, h * 0.58f), size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.16f))
                    drawRect(tier, topLeft = Offset(w * 0.16f, h * 0.36f), size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.16f))
                    drawRect(tier, topLeft = Offset(w * 0.16f, h * 0.14f), size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.16f))
                }
            }
        }
    }
}

/** The cover grid order for the current sort (shared by the grid and LB / RB game cycling). */
private fun msSortedSummaries(summaries: List<MsGameSummary>, sort: MsSort): List<MsGameSummary> = when (sort) {
    MsSort.RECENT -> summaries.sortedWith(
        compareByDescending<MsGameSummary> { it.lastPlayedEpochMs }
            .thenBy { it.game.title.lowercase(Locale.US) }
    )
    MsSort.CLOSEST -> summaries.sortedWith(
        compareBy<MsGameSummary> { it.next == null }
            .thenByDescending { it.next?.progressFraction ?: 0f }
            .thenBy { it.game.title.lowercase(Locale.US) }
    )
    MsSort.AZ -> summaries.sortedBy { it.game.title.lowercase(Locale.US) }
}
