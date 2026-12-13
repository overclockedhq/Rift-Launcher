package com.overclocked.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameFanMode
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.4.5 (wave 1): the Y game-detail menu — the v1 foundation for the
 * fuller Cover Flow detail view coming in wave 2. Pressing Y on a game
 * in the All Games tab opens this panel: the game's metadata
 * (description, system, emulator, playtime, last played, sessions),
 * its Rift-native milestones, its performance profile (per-game drive
 * mode + fan mode, default = follow the global setting), the manual
 * "Mark as beaten" toggle, playlist membership, and the existing
 * actions (launch, change emulator, pin, artwork, hide).
 *
 * Nothing here is invented: a field stays blank when its source has
 * nothing to offer, and milestones come only from tracked play data.
 */
@Composable
fun GameDetailSheet(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    gameDriveMode: ClusterTune.DriveMode?,
    gameFanMode: GameFanMode?,
    beaten: Boolean,
    playlists: List<Playlist>,
    artworkPath: String? = null,
    onPlay: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onHideGame: () -> Unit,
    onChangeArtwork: () -> Unit = {},
    onScrapeArtwork: () -> Unit = {},
    onBrowseArtwork: () -> Unit = {},
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit = {},
    onFanModeSelected: (GameFanMode?) -> Unit = {},
    onToggleBeaten: () -> Unit = {},
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onFetchMetadata: () -> Unit = {},
    // B63: the favorite star next to the title — the caller toggles
    // this game's (or app's, for "app:" entries) favorite flag.
    onToggleFavorite: () -> Unit = {},
    // B72: open the fuller detail screen (Cover Flow's target).
    onOpenFullDetails: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 384)
    val milestones = remember(playtime) { Milestones.forGame(playtime, game.title) }
    val unlockedCount = milestones.count { it.unlocked }
    val lastPlayed = playtime?.lastPlayedEpochMs?.takeIf { it > 0 }?.let {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it))
    } ?: "Never"
    var playlistMenuOpen by remember { mutableStateOf(false) }
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    // B63: the star next to the title — this game's (or app's, for
    // "app:" entries) favorite flag, from the DataStore sets.
    val favorite = if (game.id.startsWith("app:")) {
        game.id.removePrefix("app:") in LocalFavoriteAppPackages.current
    } else {
        game.id in LocalFavoriteGameIds.current
    }

    CenteredMenu(onDismiss = onDismiss, maxWidth = 720.dp) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SheetGlass),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                // v0.4.6: NO verticalScroll here — CenteredMenu already
                // scrolls its content, and a second vertical scroll
                // nested inside it is measured with infinite height
                // and crashes (same bug class as the old playlist menu).
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (art != null) {
                        ArtworkImage(
                            bitmap = art,
                            fit = com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Kicker("GAME DETAILS")
                        Text(
                            game.title,
                            style = riftTitle(20f, 800, OverclockedColors.TextPrimary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            // B63: "app:" entries are Android apps, not ROMs.
                            if (game.id.startsWith("app:")) "Android app"
                            else "${game.system.label} · via $emulatorLabel",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    }
                    // B63: the favorite star, immediately right of the
                    // title — filled gold when favorited, muted outline
                    // when not. A real focusable target (clickable +
                    // focus ring), so the stick / D-pad reaches it as
                    // well as touch; tapping toggles the flag.
                    Box(
                        Modifier.size(44.dp)
                            .clip(CircleShape)
                            .background(if (favorite) accent.copy(alpha = 0.15f) else Color.Transparent)
                            .border(1.dp, if (favorite) accent else Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable { onToggleFavorite() }
                            .focusOutline(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = if (favorite) "Favorited — activate to unfavorite" else "Not favorited — activate to favorite",
                            tint = if (favorite) OverclockedColors.Warn else OverclockedColors.TextMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    CloseButton(onClick = onDismiss)
                }
                Spacer(modifier = Modifier.height(12.dp))

                // Description — from scraped metadata when available, never invented.
                if (metadata?.description != null) {
                    Text(
                        metadata.description,
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (metadata?.hasAnything == true) {
                    Text(
                        "No description yet for this game.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "No metadata yet.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        PillButton("Fetch metadata", onClick = onFetchMetadata, small = true)
                    }
                }
                // Scraper facts (HowLongToBeat / Wikipedia), when present.
                val facts = buildList {
                    metadata?.genre?.let { add("Genre: $it") }
                    metadata?.releaseYear?.let { add("Released: $it") }
                    metadata?.developer?.let { add("Developer: $it") }
                    metadata?.publisher?.let { add("Publisher: $it") }
                    metadata?.players?.let { add("Players: $it") }
                    metadata?.hltbMainHours?.let { add("Main story: ~${it.toInt()}h") }
                }
                if (facts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    facts.forEach { fact ->
                        Text(fact, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                // Playtime stats.
                Kicker("PLAYTIME")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip("Played", if ((playtime?.totalMinutes ?: 0) > 0) formatPlaytime(playtime!!.totalMinutes) else "—")
                    StatChip("Sessions", "${playtime?.sessions ?: 0}")
                    StatChip("Last played", lastPlayed)
                    StatChip("Longest session", if ((playtime?.longestSessionMinutes ?: 0) > 0) formatPlaytime(playtime!!.longestSessionMinutes) else "—")
                }
                Spacer(modifier = Modifier.height(16.dp))

                // This game's Rift-native milestones (tracked data only).
                Kicker("MILESTONES · $unlockedCount OF ${milestones.size} UNLOCKED")
                Spacer(modifier = Modifier.height(8.dp))
                milestones.forEach { state ->
                    MilestoneRow(state)
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    "Milestones come from your tracked playtime only — Rift can't see inside a game, so there are no boss or collectible milestones here.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Performance profile: per-game drive mode + fan mode.
                Kicker("PERFORMANCE PROFILE")
                Spacer(modifier = Modifier.height(8.dp))
                Text("Drive mode", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailChip("Default", gameDriveMode == null) { onDriveModeSelected(null) }
                    ClusterTune.DriveMode.entries.forEach { mode ->
                        DetailChip(mode.label, gameDriveMode == mode) { onDriveModeSelected(mode) }
                    }
                }
                Text(
                    "Applied when this game launches, put back when you quit. Default follows the console, then the global mode.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Fan mode", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailChip("Follow global", gameFanMode == null) { onFanModeSelected(null) }
                    GameFanMode.entries.forEach { mode ->
                        DetailChip(mode.label, gameFanMode == mode) { onFanModeSelected(mode) }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                // Beaten + playlists.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailChip(
                        if (beaten) "✓ Beaten" else "Mark as beaten",
                        beaten,
                        onClick = onToggleBeaten
                    )
                    Box {
                        DetailChip("Add to playlist", false) { playlistMenuOpen = true }
                        DropdownMenu(
                            expanded = playlistMenuOpen,
                            onDismissRequest = { playlistMenuOpen = false },
                            modifier = Modifier.background(OverclockedColors.Card)
                        ) {
                            playlists.forEach { playlist ->
                                val inPlaylist = game.id in playlist.gameIds
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            playlist.name + if (inPlaylist) " ✓" else "",
                                            style = OverclockedTypography.bodyLarge,
                                            color = OverclockedColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        playlistMenuOpen = false
                                        if (!inPlaylist) onAddToPlaylist(playlist.id)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "New playlist…",
                                        style = OverclockedTypography.bodyLarge,
                                        color = accent
                                    )
                                },
                                onClick = { playlistMenuOpen = false; newPlaylistOpen = true }
                            )
                        }
                    }
                }
                if (newPlaylistOpen) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            StableTextField(
                                value = newPlaylistName,
                                onValueChange = { newPlaylistName = it },
                                label = "Playlist name"
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        PillButton(
                            "Create",
                            onClick = {
                                if (newPlaylistName.isNotBlank()) {
                                    onCreatePlaylist(newPlaylistName.trim())
                                    newPlaylistName = ""
                                    newPlaylistOpen = false
                                }
                            },
                            primary = true,
                            small = true,
                            enabled = newPlaylistName.isNotBlank()
                        )
                    }
                    Text(
                        "The game is added to the new playlist once it is created.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))

                // Actions.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Play", onClick = { onDismiss(); onPlay() }, primary = true)
                    PillButton("Full details", onClick = onOpenFullDetails)
                    PillButton("Change emulator", onClick = onChangeEmulator)
                    PillButton("Pin to home", onClick = onPinGame)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Change artwork", onClick = onChangeArtwork)
                    PillButton("Scrape artwork", onClick = onScrapeArtwork)
                    PillButton("Browse artwork", onClick = onBrowseArtwork)
                    PillButton("Hide game", onClick = onHideGame)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(
        modifier = Modifier
            .background(Color(0xB324232B), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = sans(10.5f, 700, OverclockedColors.TextMuted))
        Text(value, style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1)
    }
}

@Composable
private fun DetailChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .background(if (selected) accent else Color(0xB324232B), RoundedCornerShape(999.dp))
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            style = sans(12f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary)
        )
    }
}

/** One milestone row: title, progress text, and a progress bar. Unlocked rows get the accent. */
@Composable
fun MilestoneRow(state: Milestones.State, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                (if (state.unlocked) "✓ " else "") + state.def.title,
                style = sans(13f, 800, if (state.unlocked) accent else OverclockedColors.TextPrimary),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
                state.progressText,
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${state.def.points} pts",
                style = sans(11.5f, 800, OverclockedColors.TextMuted),
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { state.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (state.unlocked) accent else OverclockedColors.TextMuted,
            trackColor = Color(0xB324232B)
        )
        if (state.bestGameTitle != null && state.bestGameTitle.isNotEmpty()) {
            Text(
                state.bestGameTitle,
                style = sans(11f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
