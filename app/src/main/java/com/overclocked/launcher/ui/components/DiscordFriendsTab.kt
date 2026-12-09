package com.overclocked.launcher.ui.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Kicker
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DiscordActivity
import com.overclocked.launcher.data.DiscordFriend
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordStatus

/**
 * Discord tab content for the L2 social panel (v0.4.3). The panel
 * shell (slide-in, header, L1/R1 tab switching) belongs to the
 * coordinator; this is only the tab body, driven by
 * [DiscordSocial]'s StateFlows.
 *
 * States, in order:
 * - NotConfigured: the Discord app does not exist yet — show the
 *   three setup steps and a button to the setup guide. No link
 *   button: there is nothing to link to yet.
 * - NotLinked: client ID is set — offer the browser link flow.
 * - Linked: own Rich Presence card (when set) + friends list.
 * - Error: the message, plus Refresh.
 *
 * There is no image-loading library in this app, so avatars are a
 * letter placeholder in a circle. If Coil (or similar) is ever
 * added, swap [FriendRow]'s avatar box for a real image load; the
 * [DiscordFriend.avatarUrl] is already a full CDN URL.
 */
@Composable
fun DiscordFriendsTab(
    linkState: DiscordLinkState,
    friends: List<DiscordFriend>,
    ownActivity: DiscordActivity?,
    isLoading: Boolean,
    onLinkDiscord: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        when (linkState) {
            is DiscordLinkState.NotConfigured -> SetupStepsCard(onOpenSetupGuide)
            is DiscordLinkState.NotLinked -> LinkCard(onLinkDiscord)
            is DiscordLinkState.Error -> {
                Text("Discord couldn't load", style = sans(16f, 800))
                Spacer(Modifier.height(4.dp))
                Text(linkState.message, style = sans(13f, 600, Cc.Muted))
                Spacer(Modifier.height(16.dp))
                AccentButton("Try again", onRefresh)
            }
            is DiscordLinkState.Linked -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Kicker("LINKED AS ${linkState.username.uppercase()}", Cc.Bad, modifier = Modifier.weight(1f))
                    if (isLoading) {
                        Text("Refreshing…", style = mono(11f, 600, Cc.Muted, 0.1f))
                    } else {
                        Text(
                            "Refresh", style = sans(12.5f, 700, Cc.Bad),
                            modifier = Modifier.ccClick(8.dp, onClick = onRefresh).padding(4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (ownActivity != null) {
                    OwnPresenceCard(ownActivity)
                    Spacer(Modifier.height(12.dp))
                }
                when {
                    isLoading && friends.isEmpty() -> {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Cc.Bad, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                        }
                    }
                    friends.isEmpty() -> {
                        EmptyCard(onRefresh)
                    }
                    else -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(friends, key = { it.userId }) { friend ->
                                FriendRow(friend)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** NotConfigured: the Discord app has not been created yet. */
@Composable
private fun SetupStepsCard(onOpenSetupGuide: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .border(1.dp, Cc.Line, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text("Discord isn't set up yet", style = sans(16f, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "Discord friends need a Discord app first — the launcher can't talk to Discord until one exists and Discord has approved it.",
            style = sans(13f, 600, Cc.Muted),
        )
        Spacer(Modifier.height(12.dp))
        listOf(
            "1. Create the Discord app in the Developer Portal",
            "2. Paste its client ID into Settings → Discord",
            "3. Link your Discord account — friends + Rich Presence need no separate Discord review",
        ).forEach { step ->
            Text(step, style = sans(13f, 600), modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(16.dp))
        AccentButton("See the setup steps", onOpenSetupGuide)
    }
}

/** NotLinked: the app exists, the user just hasn't linked yet. */
@Composable
private fun LinkCard(onLinkDiscord: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .border(1.dp, Cc.Line, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text("Link your Discord account", style = sans(16f, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "See your Discord friends here and share what you're playing on Rift. Linking opens Discord in the browser — sign in there and approve Rift.",
            style = sans(13f, 600, Cc.Muted),
        )
        Spacer(Modifier.height(16.dp))
        AccentButton("Link Discord", onLinkDiscord)
    }
}

/** The user's own Rich Presence, published via setOwnActivity. */
@Composable
private fun OwnPresenceCard(activity: DiscordActivity) {
    Column(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .border(1.dp, Cc.Bad.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Kicker("PLAYING ON RIFT", Cc.Bad)
        Spacer(Modifier.height(6.dp))
        Text(activity.details, style = sans(15f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (activity.state.isNotBlank()) {
            Text(activity.state, style = sans(13f, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyCard(onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No Discord friends online right now", style = sans(15f, 800))
        Spacer(Modifier.height(4.dp))
        Text("Friends playing a game will show up here.", style = sans(12.5f, 600, Cc.Muted))
        Spacer(Modifier.height(16.dp))
        AccentButton("Refresh", onRefresh)
    }
}

/**
 * One friend row — same shape as the Steam tab: avatar circle,
 * username, status line. No image library, so the avatar is the
 * first letter of the username on a dark circle.
 */
@Composable
private fun FriendRow(friend: DiscordFriend) {
    val sh = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), sh)
            .border(1.dp, Cc.Line, sh)
            .ccClick(14.dp, onClick = { /* d-pad focus row; no action yet */ })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).background(Cc.OrbOff, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                friend.username.firstOrNull()?.uppercase().orEmpty(),
                style = sans(16f, 800, Cc.Ink),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(friend.username, style = sans(15f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp)
                        .background(statusColor(friend.status), CircleShape)
                )
                Spacer(Modifier.width(6.dp))
                val statusText = buildString {
                    append(friend.status.label)
                    if (friend.activityName != null) {
                        append(" · Playing ").append(friend.activityName)
                        if (friend.activityDetails != null) append(" — ").append(friend.activityDetails)
                    }
                }
                Text(
                    statusText,
                    style = sans(12.5f, 600, if (friend.activityName != null) Cc.Bad else Cc.Muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun statusColor(status: DiscordStatus) = when (status) {
    DiscordStatus.ONLINE -> Cc.Ok
    DiscordStatus.IDLE -> Cc.Warn
    DiscordStatus.DND -> Cc.Bad
    DiscordStatus.OFFLINE -> Cc.Muted
}

/** Coral pill button, same treatment as the Notifications grant card. */
@Composable
private fun AccentButton(label: String, onClick: () -> Unit) {
    Text(
        label, style = sans(13f, 800, androidx.compose.ui.graphics.Color.White),
        modifier = Modifier
            .glow(Cc.Bad.copy(alpha = 0.45f), 18.dp, Pill)
            .background(Cc.Bad, Pill)
            .ccClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}
