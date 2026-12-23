package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.ui.components.DiscordFriendsTab

/**
 * Discord chat and calls on the dual-screen bottom panel. Touch stays on
 * this display so the game can remain on the top screen.
 */
@Composable
fun DualDiscordPanel() {
    val context = LocalContext.current
    val linkState by DiscordSocial.linkState.collectAsState()
    val friends by DiscordSocial.friends.collectAsState()
    val ownActivity by DiscordSocial.ownActivity.collectAsState()
    val refreshing by DiscordSocial.refreshing.collectAsState()
    val dmRecipient by DiscordSocial.dmRecipient.collectAsState()
    val dmMessages by DiscordSocial.dmMessages.collectAsState()
    val dmLoading by DiscordSocial.dmLoading.collectAsState()
    val dmError by DiscordSocial.dmError.collectAsState()
    val dmSending by DiscordSocial.dmSending.collectAsState()
    val pack = RiftThemeLive.pack
    LaunchedEffect(Unit) {
        DiscordSocial.init(context)
        DiscordSocial.ensureDiscordReady()
        DiscordSocial.refreshFriends()
    }
    Column(
        Modifier.fillMaxSize()
            .background(androidx.compose.ui.graphics.Color(pack.bg))
            .padding(12.dp)
    ) {
        DiscordFriendsTab(
            linkState = linkState,
            friends = friends,
            ownActivity = ownActivity,
            isLoading = refreshing,
            onLinkDiscord = { DiscordSocial.beginLink(context) },
            onRefresh = { DiscordSocial.refreshFriends() },
            onOpenSetupGuide = {},
            onResetDiscord = { DiscordSocial.resetDiscord(context) },
            dmRecipient = dmRecipient,
            dmMessages = dmMessages,
            dmLoading = dmLoading,
            dmError = dmError,
            dmSending = dmSending,
            isSdkLinked = DiscordSocial.isSdkLinked,
            messagingReady = DiscordSocial.isMessagingReady,
            onOpenDm = { DiscordSocial.openDm(it) },
            onCloseDm = { DiscordSocial.closeDm() },
            onSendDmMessage = { DiscordSocial.sendDmMessage(it) },
            onRelinkDiscord = {
                DiscordSocial.resetDiscord(context)
                DiscordSocial.beginLink(context)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
