package com.overclocked.launcher.ui.components

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.MainActivity
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.RemoteImageCache
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.combinedClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * OCHQ Friends section for the L2 social panel. Signed out, a single
 * card deep-links to Settings > Accounts. Signed in, it lists friends,
 * incoming and outgoing requests, and a typeahead add-friend search.
 */
@Composable
fun OchqFriendsSection(
    firstRowFocus: FocusRequester? = null,
    onOpenFriendCard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val link by Ochq.state.collectAsState()
    val friendsState by Ochq.friends.collectAsState()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Ochq.SearchUser>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var menuFriend by remember { mutableStateOf<Ochq.GamerCard?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { Ochq.init(context) }
    LaunchedEffect(link.linked) {
        if (link.linked) Ochq.refreshFriends(context)
    }
    LaunchedEffect(query, link.linked) {
        if (!link.linked) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        val q = query.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            searchError = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(350)
        val result = Ochq.searchUsers(context, q)
        searching = false
        result.fold(
            onSuccess = {
                searchResults = it
                searchError = null
            },
            onFailure = {
                searchResults = emptyList()
                searchError = it.message
            },
        )
    }

    fun openAccounts() {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_ACCOUNTS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    Column(modifier.fillMaxSize()) {
        Text("OCHQ Friends", style = riftTitle(18f, 800, Cc.Ink))
        Spacer(Modifier.height(8.dp))
        if (!link.linked) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Cc.Card)
                    .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .then(if (firstRowFocus != null) Modifier.focusRequester(firstRowFocus) else Modifier)
                    .ccClick { openAccounts() }
                    .padding(16.dp),
            ) {
                Text("Sign in to Overclocked HQ", style = sans(15f, 800, Cc.Ink))
                Spacer(Modifier.height(6.dp))
                Text(
                    if (link.needsRelink) {
                        "The saved sign-in expired. Open Settings, Accounts, Overclocked HQ to sign in again."
                    } else {
                        "Sign in to see friends, send requests, and open their Gamer Cards."
                    },
                    style = sans(12.5f, 600, Cc.Muted),
                )
                Spacer(Modifier.height(10.dp))
                Text("Open Accounts", style = sans(13f, 800, accent))
            }
            return
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Cc.Card)
                .border(1.dp, Cc.Line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(32) },
                singleLine = true,
                cursorBrush = SolidColor(accent),
                textStyle = TextStyle(color = Cc.Ink, fontSize = 14.sp),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text("Add friend", style = sans(14f, 600, Cc.Faint))
                    }
                    inner()
                },
            )
            if (searching) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        if (searchError != null) {
            Spacer(Modifier.height(6.dp))
            Text(searchError ?: "", style = sans(12f, 600, Cc.Muted))
        }
        if (actionError != null) {
            Spacer(Modifier.height(6.dp))
            Text(actionError ?: "", style = sans(12f, 600, Cc.Muted))
        }

        Spacer(Modifier.height(10.dp))
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.trim().length >= 2) {
                item { Text("SEARCH", style = mono(11f, 700, accent, 0.12f)) }
                if (searchResults.isEmpty() && !searching && searchError == null) {
                    item { Text("No matching usernames.", style = sans(13f, 600, Cc.Muted)) }
                }
                itemsIndexed(searchResults, key = { _, user -> "search-${user.username}" }) { index, user ->
                    SearchRow(
                        user = user,
                        accent = accent,
                        modifier = if (index == 0 && firstRowFocus != null) Modifier.focusRequester(firstRowFocus) else Modifier,
                        onSend = {
                            scope.launch {
                                val result = Ochq.sendFriendRequest(context, user.username)
                                actionError = result.exceptionOrNull()?.message
                                if (result.isSuccess) {
                                    query = ""
                                    searchResults = emptyList()
                                }
                            }
                        },
                    )
                }
            }

            if (friendsState.incoming.isNotEmpty()) {
                item { Text("INCOMING", style = mono(11f, 700, accent, 0.12f)) }
                itemsIndexed(friendsState.incoming, key = { _, item -> "in-${item.username}" }) { index, item ->
                    RequestRow(
                        item = item,
                        accent = accent,
                        incoming = true,
                        modifier = if (query.trim().length < 2 && index == 0 && firstRowFocus != null) {
                            Modifier.focusRequester(firstRowFocus)
                        } else Modifier,
                        onAccept = {
                            scope.launch {
                                actionError = Ochq.respondFriend(context, item.username, "accept").exceptionOrNull()?.message
                            }
                        },
                        onDecline = {
                            scope.launch {
                                actionError = Ochq.respondFriend(context, item.username, "decline").exceptionOrNull()?.message
                            }
                        },
                    )
                }
            }

            if (friendsState.outgoing.isNotEmpty()) {
                item { Text("OUTGOING", style = mono(11f, 700, accent, 0.12f)) }
                itemsIndexed(friendsState.outgoing, key = { _, item -> "out-${item.username}" }) { _, item ->
                    RequestRow(
                        item = item,
                        accent = accent,
                        incoming = false,
                    )
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("FRIENDS", style = mono(11f, 700, accent, 0.12f), modifier = Modifier.weight(1f))
                    Text(
                        if (friendsState.loading) "Refreshing" else "Refresh",
                        style = sans(12.5f, 700, accent),
                        modifier = Modifier.ccClick(8.dp) {
                            scope.launch { Ochq.refreshFriends(context) }
                        }.padding(4.dp),
                    )
                }
            }
            if (friendsState.error != null) {
                item { Text(friendsState.error ?: "", style = sans(12.5f, 600, Cc.Muted)) }
            }
            if (friendsState.friends.isEmpty() && !friendsState.loading && friendsState.error == null) {
                item { Text("No OCHQ friends yet.", style = sans(13f, 600, Cc.Muted)) }
            }
            itemsIndexed(friendsState.friends, key = { _, friend -> "friend-${friend.username}" }) { index, friend ->
                val attachFirst = query.trim().length < 2 &&
                    friendsState.incoming.isEmpty() &&
                    index == 0 &&
                    firstRowFocus != null
                FriendCardRow(
                    friend = friend,
                    accent = accent,
                    modifier = if (attachFirst) Modifier.focusRequester(firstRowFocus!!) else Modifier,
                    onOpen = { onOpenFriendCard(friend.username) },
                    onMenu = { menuFriend = friend },
                )
            }
        }
    }

    menuFriend?.let { friend ->
        YContextMenu(
            title = friend.displayName.ifBlank { friend.username },
            rows = listOf(
                YMenuRow(
                    label = "Remove friend",
                    icon = Icons.Filled.Delete,
                    onClick = {
                        scope.launch {
                            actionError = Ochq.respondFriend(context, friend.username, "remove").exceptionOrNull()?.message
                        }
                    },
                ),
                YMenuRow(
                    label = "Block",
                    icon = Icons.Filled.Close,
                    onClick = {
                        scope.launch {
                            actionError = Ochq.respondFriend(context, friend.username, "block").exceptionOrNull()?.message
                        }
                    },
                ),
            ),
            onDismiss = { menuFriend = null },
        )
    }
}

@Composable
private fun SearchRow(
    user: Ochq.SearchUser,
    accent: Color,
    modifier: Modifier = Modifier,
    onSend: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Cc.Card)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OchqAvatar(name = user.displayName, url = user.avatarUrl, accent = accent, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(user.displayName, style = sans(14f, 800, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${user.username}", style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val label = when (user.relationship) {
            "friend" -> "Friends"
            "incoming" -> "Incoming"
            "outgoing" -> "Pending"
            else -> "Send request"
        }
        val canSend = user.relationship == "none" || user.relationship.isBlank()
        Text(
            label,
            style = sans(12.5f, 800, if (canSend) Color.White else Cc.Muted),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (canSend) accent else Cc.Card2)
                .then(if (canSend) Modifier.ccClick { onSend() } else Modifier)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun RequestRow(
    item: Ochq.FriendLite,
    accent: Color,
    incoming: Boolean,
    modifier: Modifier = Modifier,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Cc.Card)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OchqAvatar(name = item.displayName, url = item.avatarUrl, accent = accent, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.displayName, style = sans(14f, 800, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${item.username}", style = sans(12f, 600, Cc.Muted), maxLines = 1)
        }
        if (incoming) {
            Text(
                "Accept",
                style = sans(12.5f, 800, Color.White),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent)
                    .ccClick { onAccept() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Decline",
                style = sans(12.5f, 700, Cc.Ink),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Cc.Line, RoundedCornerShape(10.dp))
                    .ccClick { onDecline() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            )
        } else {
            Text("Pending", style = sans(12.5f, 700, Cc.Muted))
        }
    }
}

@Composable
private fun FriendCardRow(
    friend: Ochq.GamerCard,
    accent: Color,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
) {
    val subtitle = when {
        friend.nowPlaying != null -> "Playing ${friend.nowPlaying.title}"
        friend.recentGames.isNotEmpty() -> "Last played ${friend.recentGames.first().title}"
        friend.online -> "Online"
        else -> "Offline"
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Cc.Card)
            .combinedClickable(onClick = onOpen, onLongClick = onMenu)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            OchqAvatar(
                name = friend.displayName.ifBlank { friend.username },
                url = friend.avatarUrl,
                accent = accent,
                size = 40.dp,
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (friend.online) Cc.Ok else Cc.Muted)
                    .border(1.dp, Cc.Bg, CircleShape),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                friend.displayName.ifBlank { friend.username },
                style = sans(14f, 800, Cc.Ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(subtitle, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "Menu",
            style = sans(12f, 700, accent),
            modifier = Modifier.ccClick(8.dp, onClick = onMenu).padding(6.dp),
        )
    }
}

@Composable
fun OchqAvatar(
    name: String,
    url: String?,
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            RemoteImageCache.bitmap(context, url, 184)?.asImageBitmap()
        }
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Cc.Card2)
            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                name.firstOrNull()?.uppercase() ?: "?",
                style = riftTitle((size.value * 0.36f), 800, accent),
            )
        }
    }
}
