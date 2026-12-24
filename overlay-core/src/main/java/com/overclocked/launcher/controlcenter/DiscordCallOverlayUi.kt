package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.overlaycore.R
import kotlinx.coroutines.delay

internal val DiscordSpeakingGreen = Color(0xFF23A55A)
internal val DiscordBlurple = Color(0xFF5865F2)
private val PanelBg = Color(0xF2141418)
private val PanelLine = Color(0x22FFFFFF)
private val BubbleIdle = Color(0xCC2A2A30)
private val AvatarPalette = listOf(
    Color(0xFFE05C5C),
    Color(0xFF5B8DEF),
    Color(0xFFC26FD4),
    Color(0xFF57C785),
    Color(0xFFE8C15A),
)

@Composable
internal fun DiscordCallOverlayContent(
    state: DiscordOverlayState,
    panelOpen: Boolean,
    focusIndex: Int,
    choiceIndex: Int,
    accent: Color,
    onBubbleTap: () -> Unit,
    onMute: () -> Unit,
    onDeafen: () -> Unit,
    onLeave: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    selectedFriendId: String?,
    onSelectFriend: (String) -> Unit,
    onCallFriendOnRift: (String) -> Unit,
    onCallFriendInDiscord: (String) -> Unit,
) {
    Column(horizontalAlignment = Alignment.End) {
        if (panelOpen) {
            DiscordCallPanel(
                state = state,
                focusIndex = focusIndex,
                choiceIndex = choiceIndex,
                accent = accent,
                onMute = onMute,
                onDeafen = onDeafen,
                onLeave = onLeave,
                onAnswer = onAnswer,
                onDecline = onDecline,
                selectedFriendId = selectedFriendId,
                onSelectFriend = onSelectFriend,
                onCallFriendOnRift = onCallFriendOnRift,
                onCallFriendInDiscord = onCallFriendInDiscord,
            )
            Spacer(Modifier.height(10.dp))
        }
        DiscordCallBubble(
            state = state,
            onTap = onBubbleTap,
        )
    }
}

@Composable
private fun DiscordCallBubble(
    state: DiscordOverlayState,
    onTap: () -> Unit,
) {
    val speaking = state.speakingKnown && state.selfSpeaking && !state.muted
    val fill = if (speaking) DiscordSpeakingGreen else BubbleIdle
    val ring = if (speaking) DiscordSpeakingGreen else Color(0x55FFFFFF)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(58.dp)
                .shadow(if (speaking) 16.dp else 6.dp, CircleShape, ambientColor = fill, spotColor = fill)
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, ring, CircleShape)
                .clickable(onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo_discord),
                contentDescription = "Discord call",
                modifier = Modifier.size(30.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            bubbleCaption(state, speaking),
            style = sans(10f, 700, if (speaking) DiscordSpeakingGreen else Cc.Muted),
        )
    }
}

private fun bubbleCaption(state: DiscordOverlayState, speaking: Boolean): String = when {
    state.ringingIn -> "Incoming"
    state.muted -> "Muted"
    !state.speakingKnown -> "In call"
    speaking -> "Speaking"
    else -> "Silent"
}

@Composable
private fun DiscordCallPanel(
    state: DiscordOverlayState,
    focusIndex: Int,
    choiceIndex: Int,
    accent: Color,
    onMute: () -> Unit,
    onDeafen: () -> Unit,
    onLeave: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    selectedFriendId: String?,
    onSelectFriend: (String) -> Unit,
    onCallFriendOnRift: (String) -> Unit,
    onCallFriendInDiscord: (String) -> Unit,
) {
    val timer = rememberCallTimer(state.connectedAtMs)
    Column(
        Modifier
            .widthIn(min = 280.dp, max = 320.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PanelBg)
            .border(1.dp, PanelLine, RoundedCornerShape(22.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(DiscordBlurple),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo_discord),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(Color.White),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(state.title, style = sans(16f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (state.subtitle.isNotBlank()) {
                    Text(state.subtitle, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (timer != null) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(DiscordSpeakingGreen.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(DiscordSpeakingGreen))
                    Spacer(Modifier.width(6.dp))
                    Text(timer, style = mono(11f, 600, DiscordSpeakingGreen))
                }
            }
        }

        if (state.people.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("IN THIS CALL", style = mono(10f, 600, Cc.Faint, spacingEm = 0.12f))
            Spacer(Modifier.height(8.dp))
            state.people.forEach { person ->
                PersonRow(person)
                Spacer(Modifier.height(8.dp))
            }
        }

        if (!state.note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(state.note, style = sans(12f, 600, Cc.Muted))
        }

        Spacer(Modifier.height(8.dp))
        if (state.ringingIn) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("Answer", focused = focusIndex == 0, accent = accent, onClick = onAnswer, modifier = Modifier.weight(1f))
                ActionChip("Decline", focused = focusIndex == 1, accent = Cc.Bad, onClick = onDecline, modifier = Modifier.weight(1f))
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundControl(
                    label = if (state.muted) "Unmute" else "Mute",
                    focused = focusIndex == 0,
                    enabled = state.canMute,
                    fill = Color(0xFF2A2A32),
                    onClick = onMute,
                )
                RoundControl(
                    label = if (state.deafened) "Undeafen" else "Deafen",
                    focused = focusIndex == 1,
                    enabled = state.canDeafen,
                    fill = Color(0xFF2A2A32),
                    onClick = onDeafen,
                )
                RoundControl(
                    label = "Leave",
                    focused = focusIndex == 2,
                    enabled = state.canLeave,
                    fill = Color(0xFFE23B3B),
                    onClick = onLeave,
                )
            }
        }

        if (state.friends.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("FRIENDS ONLINE", style = mono(10f, 600, accent, spacingEm = 0.12f))
            Spacer(Modifier.height(8.dp))
            state.friends.take(4).forEachIndexed { index, friend ->
                val callFocus = 3 + index
                FriendRow(
                    friend = friend,
                    focused = focusIndex == callFocus,
                    expanded = selectedFriendId == friend.id,
                    choiceFocus = if (selectedFriendId == friend.id) choiceIndex else -1,
                    accent = accent,
                    onSelect = { onSelectFriend(friend.id) },
                    onCallOnRift = { onCallFriendOnRift(friend.id) },
                    onCallInDiscord = { onCallFriendInDiscord(friend.id) },
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Hint("B", "Close")
            Hint("A", "Select")
        }
    }
}

@Composable
private fun PersonRow(person: DiscordOverlayPerson) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(person.initial, person.id, speaking = person.speaking)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(person.name, style = sans(14f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                person.subtitle,
                style = sans(12f, 600, if (person.speaking) DiscordSpeakingGreen else Cc.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FriendRow(
    friend: DiscordOverlayFriend,
    focused: Boolean,
    expanded: Boolean,
    choiceFocus: Int,
    accent: Color,
    onSelect: () -> Unit,
    onCallOnRift: () -> Unit,
    onCallInDiscord: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (focused || expanded) Modifier.border(1.dp, accent, RoundedCornerShape(12.dp)) else Modifier)
            .padding(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onSelect),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(friend.initial, friend.id, speaking = false)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(friend.name, style = sans(14f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(friend.subtitle, style = sans(12f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip(
                    "Call on Rift",
                    focused = choiceFocus == 0,
                    accent = accent,
                    onClick = onCallOnRift,
                    modifier = Modifier.weight(1f),
                )
                ActionChip(
                    "Call in Discord",
                    focused = choiceFocus == 1,
                    accent = DiscordBlurple,
                    onClick = onCallInDiscord,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Avatar(initial: String, id: String, speaking: Boolean) {
    val color = AvatarPalette[(id.hashCode().ushr(1)) % AvatarPalette.size]
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (speaking) Modifier.border(2.dp, DiscordSpeakingGreen, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = sans(14f, 800, Color.White))
    }
}

@Composable
private fun RoundControl(
    label: String,
    focused: Boolean,
    enabled: Boolean,
    fill: Color,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (enabled) fill else fill.copy(alpha = 0.4f))
                .then(if (focused) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(label.take(1), style = sans(16f, 800, Color.White))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = sans(11f, 700, if (enabled) Cc.Ink else Cc.Faint))
    }
}

@Composable
private fun ActionChip(
    label: String,
    focused: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.9f))
            .then(if (focused) Modifier.border(2.dp, Color.White, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = sans(13f, 800, Color.White))
    }
}

@Composable
private fun Hint(letter: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).background(Color(0xFF2A2A32)),
            contentAlignment = Alignment.Center,
        ) {
            Text(letter, style = sans(10f, 800, Cc.Ink))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = sans(11f, 700, Cc.Muted))
    }
}

@Composable
private fun rememberCallTimer(connectedAtMs: Long?): String? {
    if (connectedAtMs == null || connectedAtMs <= 0L) return null
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connectedAtMs) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val elapsed = ((now - connectedAtMs) / 1000L).coerceAtLeast(0L)
    val minutes = elapsed / 60L
    val seconds = elapsed % 60L
    return "%d:%02d".format(minutes, seconds)
}
