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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamApi.SteamFriendsResult
import com.overclocked.launcher.data.SteamAuth
import com.overclocked.launcher.data.SteamChat
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.themedOverlayCard

/**
 * Steam tab for the L2 social panel (B47+).
 *
 * Signed out, it shows the Steam QR sign-in directly. Signed in, it
 * loads friends over Steam's OAuth endpoints (refreshing the access
 * token once if needed) on first composition and on Refresh. Tapping
 * a friend opens a chat thread ([SteamChatThread]) — the CM session
 * connects while the thread is open and disconnects when it closes.
 * A friend in a game is launched from the thread header instead of
 * the row tap. [onSelfName] receives the user's persona name so
 * callers can cache it (Settings shows the name, never the raw
 * SteamID64). [onFriendsLoaded] fires on a successful friends load
 * so the caller can refresh the home-tier unread counts.
 */
@Composable
fun SteamFriendsTab(
    onLaunchSteamGame: (appId: String) -> Unit,
    onSteamSignedIn: (steamId: String) -> Unit = {},
    onSelfName: (String) -> Unit = {},
    firstRowFocus: FocusRequester? = null,
    chatRecipient: SteamApi.SteamFriend? = null,
    chatMessages: List<SteamChat.SteamChatMessage> = emptyList(),
    chatLoading: Boolean = false,
    chatError: String? = null,
    chatSending: Boolean = false,
    unreadByFriend: Map<String, Int> = emptyMap(),
    onOpenChat: (SteamApi.SteamFriend) -> Unit = {},
    onCloseChat: () -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onRetryChat: () -> Unit = {},
    onFriendsLoaded: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Tokens live encrypted on disk; read them once per opening.
    var tokens by remember { mutableStateOf(SteamAuth.loadTokens(context)) }
    var result by remember { mutableStateOf<SteamFriendsResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val accent = LocalAccentColor.current
    // B64: one-shot guard for the first row's onPlaced placement
    // below (the Discord tab's B59 pattern) — it resets when the tab
    // leaves composition (tab switch), so re-entering re-places focus.
    var listFocused by remember { mutableStateOf(false) }

    LaunchedEffect(tokens?.steamId, refreshTick) {
        if (tokens == null) {
            result = SteamFriendsResult.NotSignedIn
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val t = tokens!!
        // Manual Refresh bypasses the 60s friends cache; a plain tab
        // open reuses a fresh-enough list instead of hitting Steam
        // again.
        var r = SteamApi.getFriendsWithToken(
            t.accessToken, t.steamId, forceRefresh = refreshTick > 0,
        )
        if (r is SteamFriendsResult.SessionExpired) {
            // One refresh with the stored refresh token, then retry once.
            // Store a rotated refresh token when Steam sent one — the
            // old one is dead after rotation, and reusing it fails the
            // next refresh, drops the session, and forces a fresh QR
            // sign-in (the "new device login" Steam keeps flagging).
            // SteamClient tokens cannot refresh over HTTPS, so
            // refreshAccessToken falls back to a CM session itself.
            val fresh = SteamAuth.refreshAccessToken(t)
            if (fresh != null) {
                SteamAuth.updateAccessToken(context, fresh.accessToken, fresh.refreshToken)
                r = SteamApi.getFriendsWithToken(fresh.accessToken, t.steamId)
            } else {
                // Refresh token revoked or expired: sign in again.
                SteamAuth.clearTokens(context)
                tokens = null
                r = SteamFriendsResult.NotSignedIn
            }
        }
        result = r
        if (r is SteamFriendsResult.Ok) {
            r.selfName?.let(onSelfName)
            onFriendsLoaded()
        }
        loading = false
    }

    // An open chat thread replaces the whole tab, like Discord's DM
    // thread does — Back backs out of it (see SocialPanel).
    if (chatRecipient != null) {
        SteamChatThread(
            friend = chatRecipient,
            messages = chatMessages,
            loading = chatLoading,
            error = chatError,
            sending = chatSending,
            onBack = onCloseChat,
            onSend = onSendChatMessage,
            onRetry = onRetryChat,
            onLaunchSteamGame = onLaunchSteamGame,
        )
        return
    }

    Column(modifier.fillMaxWidth()) {
        // Header: title + online count + Refresh.
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Steam friends", style = riftTitle(SocialType.body, 800, Cc.Ink), modifier = Modifier.weight(1f))
            val online = (result as? SteamFriendsResult.Ok)?.friends?.count { it.isOnline } ?: 0
            if (result is SteamFriendsResult.Ok) {
                Text("$online online", style = mono(SocialType.secondary, 600, Cc.Muted, 0.08f))
                Spacer(Modifier.width(12.dp))
            }
            if (tokens != null) {
                Text(
                    "Refresh", style = sans(SocialType.secondary, 700, accent),
                    modifier = Modifier.ccClick(8.dp) { refreshTick++ }.padding(4.dp),
                )
            }
        }

        when {
            result is SteamFriendsResult.NotSignedIn || (tokens == null && !loading) -> {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    SteamQrSignIn(onSignedIn = { steamId, displayName ->
                        tokens = SteamAuth.loadTokens(context)
                        onSteamSignedIn(steamId)
                        displayName?.let(onSelfName)
                    })
                }
            }
            loading -> {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Loading Steam friends…", style = sans(SocialType.secondary, 600, Cc.Muted))
                    }
                }
            }
            result is SteamFriendsResult.SessionExpired -> {
                SteamEmptyState(
                    title = "Steam session expired",
                    body = "Your Steam sign-in expired. Scan the code to sign in again",
                    buttonText = "Sign in again",
                    onButton = { SteamAuth.clearTokens(context) },
                    focusRequester = firstRowFocus,
                )
            }
            result is SteamFriendsResult.ProfileNotPublic -> {
                SteamEmptyState(
                    title = "Friends list isn't readable",
                    body = "Steam won't share this friends list. Set your profile and friends list to Public in Steam > Privacy, then refresh",
                    buttonText = "Refresh",
                    onButton = { refreshTick++ },
                    focusRequester = firstRowFocus,
                )
            }
            result is SteamFriendsResult.NetworkError -> {
                SteamEmptyState(
                    title = "Couldn't reach Steam",
                    body = "Couldn't reach Steam. Check the connection",
                    buttonText = "Retry",
                    onButton = { refreshTick++ },
                    focusRequester = firstRowFocus,
                )
            }
            result is SteamFriendsResult.HttpError -> {
                SteamEmptyState(
                    title = "Steam error",
                    body = "Steam returned HTTP ${(result as SteamFriendsResult.HttpError).code}",
                    buttonText = "Retry",
                    onButton = { refreshTick++ },
                    focusRequester = firstRowFocus,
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
                        focusRequester = firstRowFocus,
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(friends, key = { _, f -> f.steamId }) { index, friend ->
                            // B64: place focus on the first row once
                            // per tab entry, from its own onPlaced —
                            // after layout, when its requester is
                            // attached (the Discord tab's B59 pattern).
                            // The panel's 50ms open request can't do
                            // this: the rows only exist after the
                            // friends load finishes. The one-shot guard
                            // keeps refreshes and presence re-sorts from
                            // yanking focus off the row the user is on.
                            // A cached-friends instant load can still
                            // fire onPlaced before the dialog window
                            // attaches (the B63 hole) — the panel's
                            // 120ms retry covers that.
                            val rowMod = if (index == 0 && firstRowFocus != null) {
                                Modifier.focusRequester(firstRowFocus)
                                    .onPlaced {
                                        if (!listFocused) {
                                            listFocused = true
                                            runCatching { firstRowFocus.requestFocus() }
                                        }
                                    }
                            } else Modifier
                            SteamFriendRow(
                                friend = friend,
                                modifier = rowMod,
                                unreadCount = unreadByFriend[friend.steamId] ?: 0,
                                onOpenChat = onOpenChat,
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
    // B64: the tab's first-row requester, carried on the primary
    // button (the Discord tab's entryFocusMod pattern) so an empty
    // or error state still has a focus target — otherwise focus
    // sits on the panel container with nowhere to go.
    focusRequester: FocusRequester? = null,
) {
    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = riftTitle(SocialType.body, 800))
            Spacer(Modifier.height(6.dp))
            Text(
                body, style = sans(SocialType.secondary, 600, Cc.Muted),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                buttonText, style = sans(SocialType.secondary, 800, Color.White),
                modifier = (if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .background(LocalAccentColor.current, Pill).ccClick(onClick = onButton)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** One friend row: avatar, name, status dot + label, current game in coral.
 * Tap opens a chat thread; a friend in a game is launched from the
 * thread header instead. An unread count pill shows when the
 * home-tier sessions check found unread messages from this friend. */
@Composable
private fun SteamFriendRow(
    friend: SteamApi.SteamFriend,
    modifier: Modifier = Modifier,
    unreadCount: Int = 0,
    onOpenChat: (SteamApi.SteamFriend) -> Unit,
) {
    Row(
        modifier.fillMaxWidth()
            .themedOverlayCard(14.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
            .ccClick(14.dp) { onOpenChat(friend) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SteamAvatar(friend)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(friend.name, style = sans(SocialType.body, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).background(statusDotColor(friend.personaState), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(friend.statusLabel, style = sans(SocialType.secondary, 600, Cc.Muted))
                if (friend.isInGame) {
                    Text(" · Playing ", style = sans(SocialType.secondary, 600, Cc.Muted))
                    Text(
                        friend.gameName ?: "a game",
                        style = sans(SocialType.secondary, 700, LocalAccentColor.current),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (unreadCount > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                if (unreadCount > 99) "99+" else unreadCount.toString(),
                style = sans(SocialType.secondary, 800, Color.White),
                modifier = Modifier
                    .background(LocalAccentColor.current, Pill)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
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
        Modifier.size(SocialType.avatar).clip(CircleShape).background(Cc.Card),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(SocialType.avatar).clip(CircleShape),
            )
        } else {
            Text(
                friend.name.firstOrNull()?.uppercase() ?: "?",
                style = riftTitle(SocialType.body, 800, Cc.Muted),
            )
        }
    }
}
