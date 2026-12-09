package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.ui.theme.clickable

/**
 * v0.4.3: the L2 social panel — Steam + Discord friends, with Discord
 * Rich Presence. Slides in from the LEFT (L2 is the left trigger, so
 * the panel docks left — symmetric with R2's Notifications panel on
 * the right). The open animation is the Control Center's slide-in
 * (220ms tween on translationX), NOT a grow-out-of-the-corner morph:
 * Chris asked for the L2 panel to pop out like the side panels.
 * The Control Center and the Notifications panel are untouched —
 * their animations and behavior stay exactly as they are.
 *
 * L1/R1 cycle the tabs (handled at the LauncherApp level, which owns
 * [tab]); B / Back / Escape / L2 closes. Tapping a friend's game on
 * the Steam tab launches it via DroidDeck ([onLaunchSteamGame]).
 * Tabs use the platform logos, not text labels.
 */
enum class SocialTab {
    STEAM, DISCORD;

    fun next(): SocialTab = if (this == STEAM) DISCORD else STEAM
    fun prev(): SocialTab = next()
}

@Composable
fun SocialPanel(
    accent: Color,
    tab: SocialTab,
    onTabSelected: (SocialTab) -> Unit,
    onClose: () -> Unit,
    /**
     * false starts the slide-out animation; [onClosed] fires when it
     * has finished (then the caller removes the panel). Same pattern
     * as NotificationsPanel's visible/onClosed.
     */
    visible: Boolean = true,
    onClosed: () -> Unit = {},
    steamApiKey: String = "",
    steamId64: String = "",
    onLaunchSteamGame: (appId: String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val firstFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(28.dp)

    // Slide-in from the left edge (220ms, the Control Center's timing).
    // 1 = fully off-screen left, 0 = docked.
    val slide = remember { Animatable(1f) }
    LaunchedEffect(visible) {
        if (visible) {
            // B61: the dialog window needs a beat to attach before focus lands.
            kotlinx.coroutines.delay(50)
            runCatching { firstFocus.requestFocus() }
            slide.animateTo(0f, tween(220))
        } else {
            slide.animateTo(1f, tween(220))
            onClosed()
        }
    }

    // Steam: resolve a vanity/profile name to a SteamID64 once per
    // key+id change, so the tab always gets a numeric id. A 17-digit
    // input passes through untouched (resolveVanity returns it as-is).
    var resolvedSteamId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(steamApiKey, steamId64) {
        resolvedSteamId = if (steamApiKey.isBlank() || steamId64.isBlank()) null
        else SteamApi.resolveVanity(steamApiKey, steamId64)
    }

    // Discord: drive the tab from DiscordSocial's flows. Loading is
    // local — true from a Refresh tap until the friends list updates.
    val discordLinkState by DiscordSocial.linkState.collectAsState()
    val discordFriends by DiscordSocial.friends.collectAsState()
    val discordActivity by DiscordSocial.ownActivity.collectAsState()
    var discordLoading by remember { mutableStateOf(false) }
    LaunchedEffect(discordFriends) { discordLoading = false }

    // B61: the panel IS a Dialog (house wrapper) so focus cannot escape to
    // the home screen behind it. Back/B/L2 stay on the panel's own key
    // handler; L1/R1 tab cycling is re-implemented here because Activity
    // onKeyDown never fires while a dialog window has focus.
    Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
    // Scrim: tap anywhere outside the panel to close.
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - slide.value }
            .background(Color(0x80080710))
            .clickable(remember { MutableInteractionSource() }, null) { onClose() }
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(top = 14.dp, start = 22.dp, bottom = 70.dp)
                .width(720.dp)
                .fillMaxHeight()
                .graphicsLayer { translationX = -slide.value * size.width }
                // B63: the panel background follows the tile transparency setting.
                .background(Cc.Bg.copy(alpha = Cc.Bg.alpha * com.overclocked.launcher.ui.theme.LocalTileAlpha.current), shape)
                .border(1.dp, accent.copy(alpha = 0.38f), shape)
                .clickable(remember { MutableInteractionSource() }, null) { }
                .focusRequester(firstFocus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonB, Key.Back, Key.Escape, Key.ButtonL2 -> { onClose(); true }
                        Key.ButtonL1 -> { onTabSelected(SocialTab.entries[(tab.ordinal - 1 + SocialTab.entries.size) % SocialTab.entries.size]); true }
                        Key.ButtonR1 -> { onTabSelected(SocialTab.entries[(tab.ordinal + 1) % SocialTab.entries.size]); true }
                        else -> false
                    }
                }
                .padding(start = 26.dp, end = 24.dp, top = 22.dp, bottom = 14.dp)
        ) {
            // Header: title + platform logo tabs.
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Friends", style = sans(26f, 800, Cc.Ink, 1.1f))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "L2 or B to close · L1 / R1 to switch tabs",
                        style = sans(12.5f, 600, Cc.Muted),
                    )
                }
                // Logo tabs: Steam + Discord marks, not text labels.
                // Active tab gets its platform color; inactive is muted.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoTab(
                        selected = tab == SocialTab.STEAM,
                        iconRes = R.drawable.ic_logo_steam,
                        activeTint = Cc.Ink,
                        contentDescription = "Steam",
                        onClick = { onTabSelected(SocialTab.STEAM) },
                    )
                    LogoTab(
                        selected = tab == SocialTab.DISCORD,
                        iconRes = R.drawable.ic_logo_discord,
                        activeTint = Color(0xFF5865F2),
                        contentDescription = "Discord",
                        onClick = { onTabSelected(SocialTab.DISCORD) },
                    )
                }
            }
            // Active tab content.
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    SocialTab.STEAM -> SteamFriendsTab(
                        apiKey = steamApiKey,
                        steamId = resolvedSteamId ?: steamId64,
                        onLaunchSteamGame = onLaunchSteamGame,
                        onOpenSettings = onOpenSettings,
                    )
                    SocialTab.DISCORD -> DiscordFriendsTab(
                        linkState = discordLinkState,
                        friends = discordFriends,
                        ownActivity = discordActivity,
                        isLoading = discordLoading,
                        onLinkDiscord = {
                            if (DiscordSocial.beginLink(context)) {
                                // The browser opens for the OAuth flow;
                                // the panel stays open behind it.
                            }
                        },
                        onRefresh = {
                            discordLoading = true
                            DiscordSocial.refreshFriends()
                        },
                        onOpenSetupGuide = onOpenSettings,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                Text("L2 · Friends", style = mono(11f, 500, Cc.Faint))
            }
        }
    }
    } // Dialog
}

/** One platform logo tab: the logo mark in a rounded chip. */
@Composable
private fun LogoTab(
    selected: Boolean,
    iconRes: Int,
    activeTint: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(52.dp)
            .background(if (selected) Cc.Card2 else Cc.SegBg, RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (selected) activeTint.copy(alpha = 0.65f) else Cc.Line,
                RoundedCornerShape(14.dp),
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (selected) activeTint else Cc.Muted,
            modifier = Modifier.size(30.dp),
        )
    }
}
