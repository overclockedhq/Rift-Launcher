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
import com.overclocked.launcher.controlcenter.riftTitle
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
 * Favorites (starred games & apps), Continue Playing, Most Played, and
 * "Surprise me" (a random pick). B63 replaced Recently Added with
 * Favorites; B64 put Favorites first. Collections open in the shared
 * console games menu (B65; the old PlaylistGamesMenu is gone).
 */
@Composable
fun PlaylistsSection(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameFirstSeen: Map<String, Long>,
    playlists: List<Playlist>,
    /** B63: installed apps, so favorited apps join Favorites as "app:<package>" entries. */
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    onLaunchGame: (GameEntry) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Playlist, String) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    /** Opens a collection in the shared console games menu. */
    onOpenCollection: (PlaylistCollection) -> Unit,
    /** 0.5.6 library polish (option B): render as a full page of
     *  full-width rows (the Playlists view) instead of the header
     *  card row. Same cards, same actions. */
    fullPage: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var playlistMenuTarget by remember { mutableStateOf<Playlist?>(null) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }

    val favoriteIds = LocalFavoriteGameIds.current
    val favoriteAppPackages = LocalFavoriteAppPackages.current
    val favoriteGames = remember(games, favoriteIds, installedApps, favoriteAppPackages) {
        val favGames = games.filter { it.id in favoriteIds }
        val favAppEntries = installedApps
            .filter { it.packageName in favoriteAppPackages }
            .map { GameEntry("app:${it.packageName}", it.label, com.overclocked.launcher.data.GameSystem.ARCADE, emptyList()) }
        favGames + favAppEntries
    }
    val byId = remember(games, favoriteGames) { (games + favoriteGames).associateBy { it.id } }
    fun entry(game: GameEntry): PlaytimeEntry? = playtime["game:${game.id}"]
    val played = remember(games, playtime) {
        games.filter { (entry(it)?.sessions ?: 0) > 0 }
    }
    val favorites = remember(favoriteGames) {
        PlaylistCollection.Auto("favorites", "Favorites", "Your starred games & apps", favoriteGames)
    }
    val collections = remember(games, playtime, gameFirstSeen, playlists, favoriteGames) {
        buildList {
            val continuePlaying = played
                .sortedByDescending { entry(it)?.lastPlayedEpochMs ?: 0L }
                .take(20)
            add(PlaylistCollection.Auto("continue", "Continue Playing", "Pick up where you left off", continuePlaying))
            val mostPlayed = played
                .sortedByDescending { entry(it)?.totalMinutes ?: 0 }
                .take(20)
            add(PlaylistCollection.Auto("most-played", "Most Played", "Your most-played games", mostPlayed))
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

    // B64 order: Favorites, Surprise me, the rest, then "+ New playlist".
    // One card list, two layouts: the header LazyRow (compact) and
    // the full-page Playlists view (full-width rows).
    class CardSpec(
        val key: String,
        val title: String,
        val subtitle: String,
        val countText: String,
        val onClick: () -> Unit,
        val onLongClick: (() -> Unit)? = null
    )
    val cards = buildList {
        add(CardSpec(favorites.key, favorites.title, favorites.subtitle, "${favorites.games.size} games", { onOpenCollection(favorites) }))
        // "Surprise me" is an action, not a list. It launches a random game on tap.
        add(CardSpec("surprise", "Surprise me", "A random pick", "${games.size} games", {
            val pick = games.randomOrNull()
            if (pick != null) onLaunchGame(pick)
        }))
        collections.forEach { collection ->
            add(CardSpec(collection.key, collection.title, collection.subtitle, "${collection.games.size} games", { onOpenCollection(collection) }, {
                if (collection is PlaylistCollection.User) playlistMenuTarget = collection.playlist
            }))
        }
        add(CardSpec("new-playlist", "+ New playlist", "A group across systems", "Tap to create", { newPlaylistOpen = true }))
    }
    Column(modifier = modifier) {
        if (fullPage) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                cards.forEach { card ->
                    PlaylistCard(
                        title = card.title,
                        subtitle = card.subtitle,
                        countText = card.countText,
                        onClick = card.onClick,
                        onLongClick = card.onLongClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(cards, key = { it.key }) { card ->
                    PlaylistCard(
                        title = card.title,
                        subtitle = card.subtitle,
                        countText = card.countText,
                        onClick = card.onClick,
                        onLongClick = card.onLongClick
                    )
                }
            }
        }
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
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier.width(168.dp)
) {
    val accent = LocalAccentColor.current
    Card(
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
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
                Text(title, style = com.overclocked.launcher.controlcenter.riftTitle(20f, 800, OverclockedColors.TextPrimary))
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
