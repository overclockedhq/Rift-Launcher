package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Kicker
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.ccFocus
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamChat
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.tileCardColor

/**
 * Steam DM thread for the L2 social panel, mirroring Discord's
 * [DmThread]: header with Back + friend + status, auto-scrolling
 * bubble list, send box. Differences from Discord:
 * - X / Y focuses the text field and brings up the soft keyboard
 *   (controller input on the handheld); B dismisses the keyboard
 *   first — the panel checks [SteamChat.chatInputFocused] before
 *   backing out of the thread.
 * - A friend in a game gets a Launch button in the header: tapping
 *   a friend row opens the chat now, so the game launch lives here
 *   instead of on the row tap.
 * - History comes from the CM session, not a native SDK.
 */
@Composable
fun SteamChatThread(
    friend: SteamApi.SteamFriend,
    messages: List<SteamChat.SteamChatMessage>,
    loading: Boolean,
    error: String?,
    sending: Boolean,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onLaunchSteamGame: (appId: String) -> Unit,
) {
    val accent = LocalAccentColor.current
    val backFocus = remember { FocusRequester() }
    val inputFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var focusPlaced by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Newest message into view (own sends + live incoming).
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            runCatching { listState.scrollToItem(messages.lastIndex) }
        }
    }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    // X / Y: focus the text field and show the keyboard.
                    Key.ButtonX, Key.ButtonY -> {
                        runCatching { inputFocus.requestFocus() }
                        keyboardController?.show()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ Back", style = sans(13f, 800, accent),
                modifier = Modifier
                    .focusRequester(backFocus)
                    .onPlaced {
                        if (!focusPlaced) {
                            focusPlaced = true
                            runCatching { backFocus.requestFocus() }
                        }
                    }
                    .ccClick(8.dp, onClick = onBack)
                    .padding(4.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(friend.name, style = riftTitle(16f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(friend.statusLabel, style = sans(12.5f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (friend.isInGame && friend.gameId != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "Launch", style = sans(12.5f, 800, Color.White),
                    modifier = Modifier
                        .background(accent, Pill)
                        .ccClick(onClick = { onLaunchSteamGame(friend.gameId) })
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Kicker("STEAM", accent)
        }
        Spacer(Modifier.height(12.dp))
        when {
            loading && messages.isEmpty() -> {
                Box(
                    Modifier.fillMaxWidth().weight(1f).padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accent, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                }
            }
            messages.isEmpty() -> {
                Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No messages yet — say hello.", style = sans(13.5f, 600, Cc.Muted))
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        SteamChatMessageRow(msg, accent)
                    }
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error, style = sans(12.5f, 600, Cc.Bad))
            Spacer(Modifier.height(8.dp))
            Text(
                "Retry", style = sans(12.5f, 800, Color.White),
                modifier = Modifier
                    .background(accent, Pill)
                    .ccClick(onClick = onRetry)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        SteamChatSendBox(
            draft = draft,
            onDraftChange = { draft = it },
            sending = sending,
            inputFocus = inputFocus,
            onSend = {
                if (draft.isNotBlank()) {
                    onSend(draft)
                    draft = ""
                }
            },
        )
    }
}

/** One Steam chat bubble: own = accent right, other = tile left. */
@Composable
private fun SteamChatMessageRow(msg: SteamChat.SteamChatMessage, accent: Color) {
    val own = msg.isOwn
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier.fillMaxWidth(0.82f)
                .background(
                    if (own) accent.copy(alpha = 0.85f) else tileCardColor(),
                    RoundedCornerShape(12.dp),
                )
                .border(1.dp, Cc.Line, RoundedCornerShape(12.dp))
                .ccClick(12.dp, onClick = {})
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(msg.content, style = sans(13.5f, 600, if (own) Color.White else Cc.Ink))
            Spacer(Modifier.height(2.dp))
            val time = formatSteamChatTime(msg.timestampMs)
            if (time.isNotBlank()) {
                Text(
                    time,
                    style = mono(10f, 600, if (own) Color.White.copy(alpha = 0.7f) else Cc.Muted),
                )
            }
        }
    }
}

/** Send box — focusable and D-pad reachable from the message list
 * (BasicTextField is focusable; the ring shows it). Send on the IME
 * action or the Send button. Focus changes are reported to
 * [SteamChat] so B dismisses the keyboard first. */
@Composable
private fun SteamChatSendBox(
    draft: String,
    onDraftChange: (String) -> Unit,
    sending: Boolean,
    inputFocus: FocusRequester,
    onSend: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f)
                .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .border(1.dp, Cc.Line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth()
                    .focusRequester(inputFocus)
                    .onFocusChanged { SteamChat.setChatInputFocused(it.isFocused) }
                    .ccFocus(12.dp),
                textStyle = sans(14f, 600).copy(color = Cc.Ink),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text("Message…", style = sans(14f, 600, Cc.Muted))
                    }
                    inner()
                },
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (sending) "Sending…" else "Send",
            style = sans(13f, 800, Color.White),
            modifier = Modifier
                .background(accent, Pill)
                .ccClick(onClick = { if (!sending) onSend() })
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

private fun formatSteamChatTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(epochMs))
}
