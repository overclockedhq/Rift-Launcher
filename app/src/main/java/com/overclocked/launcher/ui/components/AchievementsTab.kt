package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.tileCardColor

/**
 * v0.4.5/B62: the Achievements tab — the third tab inside the All
 * Games tab (Games | Milestones on the row above, Achievements on
 * the row below, lined up with the playlist filters). This is where
 * the RetroAchievements sets live: one row per library game on a
 * supported cartridge system, resolving to its real RA set with
 * locked/unlocked state for the signed-in user.
 *
 * Plain Column, NOT a LazyColumn — this tab renders as one item
 * inside the Games tab's LazyVerticalGrid, and a lazy list measured
 * with the grid's infinite height constraints crashes on open (the
 * same bug class as the old Milestones / playlist crash). The grid
 * itself scrolls, so the rows just flow with it.
 *
 * Resolution runs sequentially, one game at a time, so opening the
 * tab never hammers the ROM folder or the RA servers with a burst
 * of parallel hashes + downloads; rows fill in progressively and
 * resolved sets are cached in memory for the session, so re-entering
 * the tab is instant. Nothing here is ever invented: a ROM whose
 * hash matches no RA game says so, and a game that fails to resolve
 * says why — no guessed sets, no fake unlocks.
 */
@Composable
fun AchievementsTab(
    games: List<GameEntry>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    var states by remember { mutableStateOf<Map<String, RetroAchievements.ResolveResult>>(emptyMap()) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    // Only games that can resolve in this slice: a supported
    // cartridge system AND a ROM file to hash. Disc-based systems,
    // Switch / PS4 / PS5 / Xbox / PC and manual entries simply do
    // not appear here — there is nothing real to show for them yet.
    val raGames = remember(games) {
        games.filter { RetroAchievements.RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null }
            .sortedWith(compareBy({ it.system.label }, { it.title }))
    }

    // Resolve sequentially while this tab is showing. The effect
    // restarts if the sign-in or the library changes; resolved sets
    // are cached in RetroAchievements, so a restart is cheap.
    LaunchedEffect(username, games) {
        if (username == null) {
            states = emptyMap()
            return@LaunchedEffect
        }
        val next = mutableMapOf<String, RetroAchievements.ResolveResult>()
        for (game in raGames) {
            next[game.id] = RetroAchievements.ResolveResult.Loading
            states = next.toMap()
            next[game.id] = RetroAchievements.resolveGame(context, game)
            states = next.toMap()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Kicker("ACHIEVEMENTS")
            if (username == null) {
                Text(
                    "Sign in to RetroAchievements in Settings → Accounts to see achievement sets for your games.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Text(
                    "You will need your RetroAchievements username and the web API key from your control panel (Settings → Keys).",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            } else if (raGames.isEmpty()) {
                Text(
                    "Signed in as $username — but no games here have RetroAchievements sets in this build.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Text(
                    "Cartridge systems (NES, SNES, Game Boy, Genesis…) are supported; disc-based systems (PS1, PS2, PSP, GameCube…) are coming next.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            } else {
                val matched = states.values.count { it is RetroAchievements.ResolveResult.Ok }
                val done = states.size
                Text(
                    "Signed in as $username · $matched of ${raGames.size} games matched" +
                        if (done < raGames.size) " — checking the rest…" else "",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                raGames.forEach { game ->
                    val state = states[game.id]
                    RaGameRow(
                        game = game,
                        state = state,
                        expanded = expandedId == game.id,
                        onToggle = {
                            expandedId = if (expandedId == game.id) null else game.id
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Sets come from RetroAchievements, matched by your ROM's hash — a game with no set here either has no RA set or its ROM does not match the set's hash. Disc-based systems are coming next; Switch, PlayStation 4/5, Xbox and PC have no RetroAchievements sets.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            }
        }
    }
}

/** One game row: title + system, and its RA state on the right. Tap to expand its set. */
@Composable
private fun RaGameRow(
    game: GameEntry,
    state: RetroAchievements.ResolveResult?,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(tileCardColor(), shape)
            .border(1.dp, Cc.Line, shape)
            .ccClick(12.dp, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(game.title, style = sans(14.5f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(game.system.label, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when (state) {
                    null -> ""
                    is RetroAchievements.ResolveResult.Loading -> "Checking…"
                    is RetroAchievements.ResolveResult.Ok ->
                        "${state.progress.unlockedCount}/${state.progress.achievements.size} · ${state.progress.earnedPoints}/${state.progress.totalPoints} pts"
                    is RetroAchievements.ResolveResult.NoSet -> "No set for this ROM"
                    is RetroAchievements.ResolveResult.HashFailed -> "Couldn't read ROM"
                    is RetroAchievements.ResolveResult.NetworkError -> "Couldn't reach RA"
                    is RetroAchievements.ResolveResult.NotSupportedSystem -> "Not supported yet"
                    is RetroAchievements.ResolveResult.NoFile -> "No ROM file"
                    is RetroAchievements.ResolveResult.NotSignedIn -> "Not signed in"
                },
                style = sans(12f, 700, if (state is RetroAchievements.ResolveResult.Ok) Cc.Ok else Cc.Muted),
                maxLines = 1,
            )
        }
        if (expanded && state is RetroAchievements.ResolveResult.Ok) {
            Spacer(Modifier.height(10.dp))
            state.progress.achievements.forEach { achievement ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (achievement.unlocked) "✓" else "○",
                        style = sans(13f, 800, if (achievement.unlocked) Cc.Ok else Cc.Muted),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            achievement.title,
                            style = sans(13.5f, 800, if (achievement.unlocked) Cc.Ink else Cc.Muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (achievement.description.isNotBlank()) {
                            Text(
                                achievement.description,
                                style = sans(12f, 600, Cc.Muted),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${achievement.points} pts", style = mono(11f, 600, Cc.Muted))
                        if (achievement.unlocked && achievement.earnedDate != null) {
                            Text(
                                achievement.earnedDate.take(10),
                                style = mono(10f, 600, Cc.Muted)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
