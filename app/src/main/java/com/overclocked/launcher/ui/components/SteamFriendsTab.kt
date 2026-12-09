package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamApi.SteamFriendsResult

/**
 * Steam tab for the L2 social panel (v0.4.3).
 *
 * Loads the user's Steam friends with presence and current game via
 * [SteamApi.getFriends] on first composition and on Refresh. Tapping a
 * friend who is in a game calls [onLaunchSteamGame] with the game's
 * Steam App ID (DroidDeck launches it — wired by the coordinator);
 * friends who are not in a game are not launchable (tap is a no-op,
 * the row stays focusable). [onOpenSettings] opens Settings so the
 * user can enter their Steam Web API key and SteamID.
 *
 * D-pad: every row and button uses [ccClick], so the standard focus
 * ring and A-to-activate behaviour apply; B closes the panel (handled
 * by the parent panel, like [NotificationsPanel]).
 */
@Composable
fun SteamFriendsTab(
    apiKey: String,
    steamId: String,
    onLaunchSteamGame: (appId: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var result by remember { mutableStateOf<SteamFriendsResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(apiKey, steamId, refreshTick) {
        loading = true
        result = SteamApi.getFriends(apiKey, steamId)
        loading = false
    }

    Column(modifier.fillMaxWidth()) {
        // Header: title + online count + Refresh.
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Steam friends", style = sans(18f, 800, Cc.Ink), modifier = Modifier.weight(1f))
            val online = (result as? SteamFriendsResult.Ok)?.friends?.count { it.isOnline } ?: 0
            if (result is SteamFriendsResult.Ok) {
                Text("$online online", style = mono(11f, 600, Cc.Muted, 0.08f))
                Spacer(Modifier.width(12.dp))
            }
            Text(
                "Refresh", style = sans(12.5f, 700, Cc.Bad),
                modifier = Modifier.ccClick(8.dp) { refreshTick++ }.padding(4.dp),
            )
        }

        when {
            loading -> {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Cc.Bad, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Loading Steam friends…", style = sans(13f, 600, Cc.Muted))
                    }
                }
            }
            result is SteamFriendsResult.NoApiKey -> {
                SteamEmptyState(
                    title = "Steam not set up",
                    body = "Add your Steam Web API key and SteamID in Settings",
                    buttonText = "Open Settings",
                    onButton = onOpenSettings,
                )
            }
            result is SteamFriendsResult.InvalidKey -> {
                SteamEmptyState(
                    title = "Steam rejected the API key",
                    body = "Steam rejected the API key — check it in Settings",
                    buttonText = "Open Settings",
                    onButton = onOpenSettings,
                )
            }
            result is SteamFriendsResult.ProfileNotPublic -> {
                SteamEmptyState(
                    title = "Profile isn't public",
                    body = "Your Steam profile or friends list isn't public — set both to Public in Steam > Privacy, then refresh",
                    buttonText = "Refresh",
                    onButton = { refreshTick++ },
                )
            }
            result is SteamFriendsResult.NetworkError -> {
                SteamEmptyState(
                    title = "Couldn't reach Steam",
                    body = "Couldn't reach Steam — check the connection",
                    buttonText = "Retry",
                    onButton = { refreshTick++ },
                )
            }
            result is SteamFriendsResult.HttpError -> {
                SteamEmptyState(
                    title = "Steam error",
                    body = "Steam returned HTTP ${(result as SteamFriendsResult.HttpError).code}",
                    buttonText = "Retry",
                    onButton = { refreshTick++ },
                )
            }
            else -> {
                val ok = result as? SteamFriendsResult.Ok
                val friends = ok?.friends.orEmpty()
                if (friends.isEmpty()) {
                    SteamEmptyState(
                        title = "No friends found",
                        body = if (ok?.selfName != null) "No friends found for ${ok.selfName}." else "No friends found",
                        buttonText = "Refresh",
                        onButton = { refreshTick++ },
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(friends, key = { it.steamId }) { friend ->
                            SteamFriendRow(
                                friend = friend,
                                onLaunchSteamGame = onLaunchSteamGame,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Centered message + one action button for the empty / error states. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SteamEmptyState(
    title: String,
    body: String,
    buttonText: String,
    onButton: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = sans(16f, 800))
            Spacer(Modifier.height(6.dp))
            Text(
                body, style = sans(12.5f, 600, Cc.Muted),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                buttonText, style = sans(13f, 800, Color.White),
                modifier = Modifier.background(Cc.Bad, Pill).ccClick(onClick = onButton)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** One friend row: avatar, name, status dot + label, current game in coral. */
@Composable
private fun SteamFriendRow(
    friend: SteamApi.SteamFriend,
    onLaunchSteamGame: (appId: String) -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), shape)
            .border(1.dp, Cc.Line, shape)
            .ccClick(14.dp) {
                // Only friends in a game are launchable; everyone else
                // is a no-op tap (the row still takes focus).
                if (friend.isInGame) onLaunchSteamGame(friend.gameId!!)
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SteamAvatar(friend)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(friend.name, style = sans(15f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).background(statusDotColor(friend.personaState), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(friend.statusLabel, style = sans(12.5f, 600, Cc.Muted))
                if (friend.isInGame) {
                    Text(" · Playing ", style = sans(12.5f, 600, Cc.Muted))
                    Text(
                        friend.gameName ?: "a game",
                        style = sans(12.5f, 700, Cc.Bad),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Presence dot: green online, yellow away/snooze, red busy, grey offline.
 * Looking to trade / play are online states, so they read green. */
private fun statusDotColor(personaState: Int): Color = when (personaState) {
    1, 5, 6 -> Cc.Ok
    3, 4 -> Cc.Warn
    2 -> Cc.Bad
    else -> Cc.Muted
}

/** Circular avatar, or a letter placeholder while it loads / on failure. */
@Composable
private fun SteamAvatar(friend: SteamApi.SteamFriend) {
    val context = LocalContext.current
    var bitmap by remember(friend.steamId, friend.avatarUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(friend.steamId, friend.avatarUrl) {
        bitmap = SteamApi.avatarBitmap(context, friend.avatarUrl, friend.steamId)
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Cc.Card),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(CircleShape),
            )
        } else {
            Text(
                friend.name.firstOrNull()?.uppercase() ?: "?",
                style = sans(16f, 800, Cc.Muted),
            )
        }
    }
}
