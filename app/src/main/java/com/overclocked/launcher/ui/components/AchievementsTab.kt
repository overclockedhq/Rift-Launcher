package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.RetroAchievements.ResolveResult
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors

/**
 * Library > Achievements (B62+). A plain Column, not a LazyColumn: it
 * renders as one item inside the library's LazyVerticalGrid, and a
 * nested lazy list would crash (the Milestones bug class).
 *
 * Resolves the library's supported games one at a time, filling rows
 * in as each finishes. Tap a matched row to expand its set.
 */
@Composable
fun AchievementsTab(games: List<GameEntry>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    val supported = remember(games) { games.filter { it.system in RetroAchievements.RA_CONSOLE_IDS && it.fileUri != null } }
    val results = remember(username, supported) { mutableStateMapOf<String, ResolveResult>() }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var done by remember(username, supported) { mutableStateOf(false) }

    LaunchedEffect(username, supported) {
        if (username == null) return@LaunchedEffect
        for (game in supported) {
            if (results[game.id] == null) {
                results[game.id] = ResolveResult.Loading
                results[game.id] = RetroAchievements.resolveGame(context, game)
            }
        }
        done = true
    }

    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (username == null) {
            Text(
                "Sign in to RetroAchievements in Settings → Accounts to see achievement sets for your games.",
                style = sans(14f, 700, OverclockedColors.TextPrimary),
            )
            Text(
                "You will need your RetroAchievements username and the web API key from your control panel (Settings → Keys).",
                style = sans(12.5f, 600, OverclockedColors.TextMuted),
            )
            return@Column
        }
        val matched = supported.count { results[it.id] is ResolveResult.Ok }
        val tail = when {
            !done -> ". Checking the rest…"
            matched == 0 && supported.isNotEmpty() -> ". No games here have RetroAchievements sets yet."
            else -> ""
        }
        Text(
            "Signed in as $username · $matched of ${supported.size} games matched$tail",
            style = sans(12.5f, 700, OverclockedColors.TextMuted),
        )
        // Matched games first, then the rest in library order.
        val ordered = supported.sortedBy { if (results[it.id] is ResolveResult.Ok) 0 else 1 }
        ordered.forEach { game ->
            RaGameRow(
                game = game,
                state = results[game.id] ?: ResolveResult.Loading,
                expanded = expandedId == game.id,
                onToggle = { expandedId = if (expandedId == game.id) null else game.id },
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Sets come from RetroAchievements and are matched by your ROM's hash. A game with no set here either has no RA set or its ROM doesn't match the set's hash. Switch, PlayStation 4/5, Xbox and PC have no RetroAchievements sets.",
            style = sans(11.5f, 600, OverclockedColors.TextMuted),
        )
    }
}

/** One game: title, status on the right; expands to the set when matched. */
@Composable
fun RaGameRow(game: GameEntry, state: ResolveResult, expanded: Boolean, onToggle: () -> Unit) {
    val accent = LocalAccentColor.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(OverclockedColors.Card.copy(alpha = 0.55f), shape)
            .border(1.dp, OverclockedColors.CardElevated, shape)
            .ccClick(14.dp) { if (state is ResolveResult.Ok) onToggle() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                game.title, style = sans(14f, 800, OverclockedColors.TextPrimary),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                rowStatus(state),
                style = sans(12f, 700, if (state is ResolveResult.Ok) accent else OverclockedColors.TextMuted),
            )
        }
        if (expanded && state is ResolveResult.Ok) {
            Spacer(Modifier.height(8.dp))
            RaAchievementList(state.progress)
        }
    }
}

private fun rowStatus(state: ResolveResult): String = when (state) {
    ResolveResult.Loading -> "Checking…"
    is ResolveResult.Ok -> "${state.progress.earnedCount}/${state.progress.achievements.size} · " +
        "${state.progress.earnedPoints}/${state.progress.totalPoints} pts"
    ResolveResult.NoSet -> "No set for this ROM"
    ResolveResult.HashFailed -> "Couldn't read ROM"
    ResolveResult.NetworkError -> "Couldn't reach RA"
    ResolveResult.NoFile -> "No ROM file"
    ResolveResult.NotSupportedSystem -> "Not supported yet"
    ResolveResult.NotSignedIn -> "Not signed in"
}

/** The set: checkmark or circle, title, description, points, earned date. */
@Composable
fun RaAchievementList(progress: RetroAchievements.RaGameProgress) {
    val accent = LocalAccentColor.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        progress.achievements.forEach { a ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(18.dp).background(if (a.unlocked) accent else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (a.unlocked) accent else OverclockedColors.TextMuted, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (a.unlocked) Text("✓", style = sans(11f, 900, Color.White))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        a.title,
                        style = sans(13f, 800, if (a.unlocked) OverclockedColors.TextPrimary else OverclockedColors.TextMuted),
                    )
                    if (a.description.isNotBlank()) {
                        Text(a.description, style = sans(11.5f, 600, OverclockedColors.TextMuted))
                    }
                    a.earnedDate?.let { Text("Earned $it", style = sans(11f, 600, OverclockedColors.TextMuted)) }
                }
                Spacer(Modifier.width(8.dp))
                Text("${a.points} pts", style = sans(11.5f, 700, OverclockedColors.TextMuted))
            }
        }
    }
}

/** The RetroAchievements block on a game's full detail page. */
@Composable
fun GameRetroAchievementsSection(game: GameEntry) {
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    var state by remember(game.id, username) { mutableStateOf<ResolveResult>(ResolveResult.Loading) }
    LaunchedEffect(game.id, username) {
        state = if (username == null) ResolveResult.NotSignedIn else RetroAchievements.resolveGame(context, game)
    }
    val muted = sans(12.5f, 600, OverclockedColors.TextMuted)
    when (val s = state) {
        ResolveResult.Loading -> Text("Checking RetroAchievements…", style = muted)
        is ResolveResult.Ok -> Column {
            Text(
                "${s.progress.title} · ${s.progress.earnedCount} of ${s.progress.achievements.size} · " +
                    "${s.progress.earnedPoints}/${s.progress.totalPoints} pts",
                style = sans(13f, 800, OverclockedColors.TextPrimary),
            )
            Spacer(Modifier.height(8.dp))
            RaAchievementList(s.progress)
        }
        ResolveResult.NotSignedIn -> Text("Sign in to RetroAchievements in Settings → Accounts to see this game's set.", style = muted)
        ResolveResult.NoSet -> Text("No RetroAchievements set for this ROM.", style = muted)
        ResolveResult.HashFailed -> Text("Couldn't read the ROM to match it (e.g. CHD).", style = muted)
        ResolveResult.NetworkError -> Text("Couldn't reach retroachievements.org.", style = muted)
        ResolveResult.NoFile -> Text("No ROM file to match against RetroAchievements.", style = muted)
        ResolveResult.NotSupportedSystem -> Text("RetroAchievements has no sets for this system.", style = muted)
    }
}
