package com.overclocked.launcher.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.overclocked.launcher.LauncherUi
import com.overclocked.launcher.data.CreatePlaylistOutcome
import com.overclocked.launcher.data.Playlist

/**
 * Home overlay host for Add to playlist. Reads [LauncherUi] so the
 * launcher shell does not capture extra locals.
 */
@Composable
internal fun LauncherUi.AddToPlaylistOverlay() {
    val game = overlayUi.playlistPickerGame ?: return
    val context = LocalContext.current
    val state = remember(game.id) { AddToPlaylistPanelState() }
    AddToPlaylistPanel(
        game = game,
        emulatorLabel = emulatorForGame(game),
        boxArt = rememberArtworkBitmap(context, gameArtwork[game.id], 640),
        playlists = playlists,
        state = state,
        onToggle = { playlist, add ->
            if (add) repository.addGameToPlaylist(playlist.id, game.id)
            else {
                repository.removeGameFromPlaylist(playlist.id, game.id)
                true
            }
        },
        onCreate = { name ->
            when (val result = repository.createPlaylistWithGame(name, game.id)) {
                is CreatePlaylistOutcome.Created -> AddToPlaylistCreateResult.Created(result.playlist)
                is CreatePlaylistOutcome.Duplicate -> AddToPlaylistCreateResult.Duplicate(result.playlist)
                CreatePlaylistOutcome.Failed -> AddToPlaylistCreateResult.Failed
            }
        },
        onDismiss = { overlayUi.playlistPickerGame = null },
    )
}

/** Kept so older call sites compile; production Home uses [AddToPlaylistOverlay]. */
@Composable
fun HomePlaylistPickerSheet(
    gameTitle: String,
    gameId: String,
    playlists: List<Playlist>,
    onPick: (Playlist) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val game = com.overclocked.launcher.data.GameEntry(
        id = gameId,
        title = gameTitle,
        system = com.overclocked.launcher.data.GameSystem.XBOX360,
        emulatorOptions = emptyList(),
    )
    AddToPlaylistPanel(
        game = game,
        emulatorLabel = game.system.defaultEmulator,
        boxArt = null,
        playlists = playlists,
        onToggle = { playlist, add ->
            if (add) onPick(playlist)
            true
        },
        onCreate = { name ->
            onCreate(name)
            AddToPlaylistCreateResult.Created(Playlist(id = "pending", name = name))
        },
        onDismiss = onDismiss,
    )
}
