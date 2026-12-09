package com.overclocked.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.tileCardColor

/**
 * v0.4.5 (wave 1): custom playlists + smart collections in the Games
 * tab. User-created groups live across systems; the auto-collections
 * are computed live from playtime and scan data, never stored:
 * Continue Playing (recently played), Most Played, Recently Added
 * (first seen in a scan), and "Surprise me" (a random pick).
 */
@Composable
fun PlaylistsSection(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameFirstSeen: Map<String, Long>,
    playlists: List<Playlist>,
    emulatorLabelFor: (GameEntry) -> String,
    gameArtwork: Map<String, String> = emptyMap(),
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Playlist, String) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onRemoveGameFromPlaylist: (String, GameEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    var openCollection by remember { mutableStateOf<PlaylistCollection?>(null) }
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var playlistMenuTarget by remember { mutableStateOf<Playlist?>(null) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }

    val byId = remember(games) { games.associateBy { it.id } }
    fun entry(game: GameEntry): PlaytimeEntry? = playtime["game:${game.id}"]
    val played = remember(games, playtime) {
        games.filter { (entry(it)?.sessions ?: 0) > 0 }
    }
    val collections = remember(games, playtime, gameFirstSeen, playlists) {
        buildList {
            val continuePlaying = played
                .sortedByDescending { entry(it)?.lastPlayedEpochMs ?: 0L }
                .take(20)
            add(PlaylistCollection.Auto("continue", "Continue Playing", "Pick up where you left off", continuePlaying))
            val mostPlayed = played
                .sortedByDescending { entry(it)?.totalMinutes ?: 0 }
                .take(20)
            add(PlaylistCollection.Auto("most-played", "Most Played", "Your most-played games", mostPlayed))
            val recentlyAdded = games
                .sortedByDescending { gameFirstSeen[it.id] ?: 0L }
                .take(20)
            add(PlaylistCollection.Auto("recent", "Recently Added", "Newest in your library", recentlyAdded))
            playlists.forEach { playlist ->
                add(
                    PlaylistCollection.User(
                        playlist,
                        playlist.gameIds.mapNotNull { byId[it] }
                    )
                )
            }
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Playlists",
                style = sans(16f, 800, OverclockedColors.TextPrimary)
            )
            TextButton(onClick = { newPlaylistOpen = true }) {
                Text("+ New playlist", style = OverclockedTypography.labelMedium, color = accent)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // "Surprise me" is an action, not a list — it launches a random game on tap.
            item(key = "surprise") {
                PlaylistCard(
                    title = "Surprise me",
                    subtitle = "A random pick",
                    countText = "${games.size} games",
                    onClick = {
                        val pick = games.randomOrNull()
                        if (pick != null) onLaunchGame(pick)
                    }
                )
            }
            items(collections, key = { it.key }) { collection ->
                PlaylistCard(
                    title = collection.title,
                    subtitle = collection.subtitle,
                    countText = "${collection.games.size} games",
                    onClick = { openCollection = collection },
                    onLongClick = {
                        if (collection is PlaylistCollection.User) playlistMenuTarget = collection.playlist
                    }
                )
            }
        }
    }

    // One collection's games, in a centered panel.
    openCollection?.let { collection ->
        PlaylistGamesMenu(
            title = collection.title,
            subtitle = collection.subtitle,
            games = collection.games,
            emulatorLabelFor = emulatorLabelFor,
            playtime = playtime,
            gameArtwork = gameArtwork,
            playlistId = (collection as? PlaylistCollection.User)?.playlist?.id,
            onLaunchGame = { game -> openCollection = null; onLaunchGame(game) },
            onLongPressGame = { game -> openCollection = null; onLongPressGame(game) },
            onRemoveGame = { game ->
                val id = (collection as? PlaylistCollection.User)?.playlist?.id ?: return@PlaylistGamesMenu
                onRemoveGameFromPlaylist(id, game)
            },
            onClose = { openCollection = null }
        )
    }

    // Long-press a user playlist: rename or delete.
    playlistMenuTarget?.let { playlist ->
        Box {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { playlistMenuTarget = null },
                modifier = Modifier.background(OverclockedColors.Card)
            ) {
                DropdownMenuItem(
                    text = { Text("Rename", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary) },
                    onClick = { playlistMenuTarget = null; renameTarget = playlist }
                )
                DropdownMenuItem(
                    text = { Text("Delete playlist", style = OverclockedTypography.bodyLarge, color = OverclockedColors.Bad) },
                    onClick = { playlistMenuTarget = null; onDeletePlaylist(playlist) }
                )
            }
        }
    }

    if (newPlaylistOpen) {
        NewPlaylistDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name -> onCreatePlaylist(name); newPlaylistOpen = false },
            onDismiss = { newPlaylistOpen = false }
        )
    }
    renameTarget?.let { playlist ->
        NewPlaylistDialog(
            title = "Rename playlist",
            initialName = playlist.name,
            confirmLabel = "Rename",
            onConfirm = { name -> onRenamePlaylist(playlist, name); renameTarget = null },
            onDismiss = { renameTarget = null }
        )
    }
}

/** One collection, auto or user-created. */
sealed interface PlaylistCollection {
    val key: String
    val title: String
    val subtitle: String
    val games: List<GameEntry>

    data class Auto(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val games: List<GameEntry>
    ) : PlaylistCollection

    data class User(
        val playlist: Playlist,
        override val games: List<GameEntry>
    ) : PlaylistCollection {
        override val key: String get() = "user:${playlist.id}"
        override val title: String get() = playlist.name
        override val subtitle: String get() = "Your playlist"
    }
}

@Composable
private fun PlaylistCard(
    title: String,
    subtitle: String,
    countText: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    Card(
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(168.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                title,
                style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(countText, style = sans(11f, 700, accent))
        }
    }
}

/** A collection's games in a centered panel. User playlists get a per-row Remove button. */
@Composable
private fun PlaylistGamesMenu(
    title: String,
    subtitle: String,
    games: List<GameEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    playlistId: String?,
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onRemoveGame: (GameEntry) -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccentColor.current
    CenteredMenu(onDismiss = onClose, maxWidth = 720.dp) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SheetGlass),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Kicker("PLAYLIST")
                        Text(title, style = sans(20f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                    }
                    CloseButton(onClick = onClose)
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (games.isEmpty()) {
                    Text(
                        "Nothing here yet. Add games from a game's detail menu (Y) — \"Add to playlist\".",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(games, key = { it.id }) { game ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.weight(1f)) {
                                    GameRowCard(
                                        game = game,
                                        emulatorLabel = emulatorLabelFor(game),
                                        playedMinutes = playtime["game:${game.id}"]?.totalMinutes ?: 0,
                                        artworkPath = gameArtwork[game.id],
                                        onClick = { onLaunchGame(game) },
                                        onLongClick = { onLongPressGame(game) }
                                    )
                                }
                                if (playlistId != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(onClick = { onRemoveGame(game) }) {
                                        Text("Remove", style = OverclockedTypography.labelMedium, color = OverclockedColors.Bad)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** Name entry for creating / renaming a playlist. */
@Composable
private fun NewPlaylistDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var name by remember { mutableStateOf(initialName) }
    CenteredMenu(onDismiss = onDismiss, maxWidth = 560.dp) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
        ) {
            Column(Modifier.padding(22.dp)) {
                Text(title, style = sans(20f, 800, OverclockedColors.TextPrimary))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "A named group of games across systems. Add games from a game's detail menu (Y).",
                    style = sans(12.5f, 500, OverclockedColors.TextMuted)
                )
                Spacer(modifier = Modifier.height(14.dp))
                StableTextField(value = name, onValueChange = { name = it }, label = "Playlist name")
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    PillButton("Cancel", onClick = onDismiss)
                    PillButton(
                        confirmLabel,
                        onClick = { onConfirm(name.trim()) },
                        primary = true,
                        enabled = name.isNotBlank()
                    )
                }
            }
        }
    }
}
