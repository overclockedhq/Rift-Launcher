package com.overclocked.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.PlaySessions
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.tileCardColor

/**
 * v0.4.5 (wave 1): the Milestones tab — the second tab inside the
 * All Games tab. Shows the Rift-native milestones computed from
 * tracked play data (playtime, sessions, played days, manual beaten
 * marks), plus a stats header and a placeholder for
 * RetroAchievements, which lands in 0.4.4 (wave 2).
 *
 * v1 is scaffolding that will be adjusted: the layout and the
 * catalogue are deliberately simple, and nothing here claims an
 * unlock Rift did not observe.
 *
 * v0.4.5/B52: the whole tab sits on one tile background, so the
 * milestones read as a panel instead of floating text. The
 * background is tileCardColor(), which follows the Settings tile
 * transparency slider through LocalTileAlpha (provided for the
 * Library screen in MainActivity) — no new setting, no new
 * plumbing: slide the tile transparency and this panel fades
 * with every other tile. The inner RetroAchievements card keeps
 * its own border so it still reads as a sub-panel on the same
 * color.
 */
@Composable
fun MilestonesTab(
    playtime: Map<String, PlaytimeEntry>,
    games: List<GameEntry>,
    beatenGameIds: Set<String>,
    modifier: Modifier = Modifier
) {
    val states = Milestones.evaluate(playtime, games, beatenGameIds)
    val unlocked = states.count { it.unlocked }
    val points = Milestones.totalPoints(states)
    val played = playtime.entries.filter { (k, v) -> k.startsWith("game:") && v.sessions > 0 }
    val totalMinutes = played.sumOf { it.value.totalMinutes }
    val allDays = played.flatMap { it.value.playedDays }.toSet()
    val streak = PlaySessions.currentStreak(allDays, System.currentTimeMillis() / 86_400_000L)
    val gamesPlayed = played.map { it.key.removePrefix("game:") }.distinct().size

    // v0.4.6: plain Column, NOT a LazyColumn — this tab renders as
    // one item inside the Games tab's LazyVerticalGrid, and a lazy
    // list measured with the grid's infinite height constraints
    // crashes on open. The grid itself scrolls, so the rows just
    // flow with it. The Card is only a background — it adds no
    // scrolling of its own.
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
            // Stats header.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MilestoneStat("Total played", Milestones.formatHours(totalMinutes) + " hrs", Modifier.weight(1f))
                MilestoneStat("Games played", "$gamesPlayed", Modifier.weight(1f))
                MilestoneStat("Day streak", "$streak", Modifier.weight(1f))
                MilestoneStat("Rift points", "$points", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "$unlocked of ${states.size} milestones unlocked",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            // RetroAchievements lives in the Achievements tab now
            // (B62) — the third tab in this library, on the row below
            // Games / Milestones. Sign in in Settings → Steam &
            // Discord to see your classic-game achievements there.
            Card(
                colors = CardDefaults.cardColors(containerColor = tileCardColor()),
                border = TileBorder,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "RetroAchievements",
                        style = sans(14f, 800, OverclockedColors.TextPrimary)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "RetroAchievements lives in the Achievements tab, on the row below Games / Milestones. " +
                            "Sign in in Settings → Accounts and your classic-game achievements show up there, next to these Rift milestones.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            }
            // Milestone groups, unlocked first inside each group.
            Milestones.Category.entries.forEach { category ->
                val group = states.filter { it.def.category == category }
                    .sortedWith(compareByDescending<Milestones.State> { it.unlocked }.thenBy { it.def.threshold })
                if (group.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Kicker(category.label.uppercase())
                    group.forEach { state ->
                        MilestoneRow(state)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Milestones come from your tracked playtime only. Rift can't see inside a game, " +
                    "so there are no boss or collectible milestones — and \"beaten\" is a mark you set " +
                    "yourself on a game's detail page.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MilestoneStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .padding(0.dp)
    ) {
        Text(label, style = sans(10.5f, 700, OverclockedColors.TextMuted))
        Text(value, style = riftTitle(16f, 800, OverclockedColors.TextPrimary), maxLines = 1)
    }
}
