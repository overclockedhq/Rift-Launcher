package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.SteamChat
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.rememberOverlayChrome

/**
 * L2 Social hub: Nexus, Steam and Discord in the locked two-column
 * mockup. L1/R1 cycle the service switcher; B / Back / L2 close.
 */
enum class SocialTab {
    STEAM, DISCORD, OCHQ;

    fun next(): SocialTab = when (this) {
        OCHQ -> STEAM
        STEAM -> DISCORD
        DISCORD -> OCHQ
    }
    fun prev(): SocialTab = when (this) {
        OCHQ -> DISCORD
        DISCORD -> STEAM
        STEAM -> OCHQ
    }
}

@Composable
fun SocialPanel(
    accent: Color,
    tab: SocialTab,
    onTabSelected: (SocialTab) -> Unit,
    onClose: () -> Unit,
    visible: Boolean = true,
    onClosed: () -> Unit = {},
    onLaunchSteamGame: (appId: String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenGamerCard: () -> Unit = {},
    onSteamSelfName: (String) -> Unit = {},
    onSteamSignedIn: (String) -> Unit = {},
    embedded: Boolean = false,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val panelFocus = remember { FocusRequester() }
    val steamFirstFocus = remember { FocusRequester() }
    val discordFirstFocus = remember { FocusRequester() }
    val ochqFirstFocus = remember { FocusRequester() }
    var friendCardUsername by remember { mutableStateOf<String?>(null) }
    var panelHasFocus by remember { mutableStateOf(false) }
    var containerFocused by remember { mutableStateOf(false) }
    var nexusContentFocused by remember { mutableStateOf(false) }
    var nexusDirectionHandler by remember { mutableStateOf<((Key) -> Boolean)?>(null) }
    val headerFocus = remember { FocusRequester() }
    fun activeFirstFocus(): FocusRequester = when (tab) {
        SocialTab.STEAM -> steamFirstFocus
        SocialTab.DISCORD -> discordFirstFocus
        SocialTab.OCHQ -> ochqFirstFocus
    }
    val overlay = rememberOverlayChrome()
    val shape = RoundedCornerShape(28.dp)

    val anim = remember { Animatable(if (embedded) 1f else 0f) }
    LaunchedEffect(visible, embedded) {
        if (embedded) {
            anim.snapTo(1f)
            return@LaunchedEffect
        }
        if (visible) {
            kotlinx.coroutines.delay(50)
            if (!runCatching { activeFirstFocus().requestFocus(); true }.getOrDefault(false)) {
                runCatching { panelFocus.requestFocus() }
            }
            anim.animateTo(1f, tween(360, easing = EmphasizedDecelerate))
        } else {
            anim.animateTo(0f, tween(280, easing = EmphasizedAccelerate))
            DiscordSocial.closeDm()
            SteamChat.closeChat()
            onClosed()
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val panelRadiusPx = with(density) { 32.dp.toPx() }
    val seedW = with(density) { 200.dp.toPx() }
    val seedH = with(density) { 64.dp.toPx() }
    fun morphRect(t: Float, w: Float, h: Float): Pair<androidx.compose.ui.geometry.Rect, Float> {
        val full = androidx.compose.ui.geometry.Rect(0f, 0f, w, h)
        val seed = androidx.compose.ui.geometry.Rect(0f, 0f, seedW, seedH)
        val r = androidx.compose.ui.geometry.lerp(seed, full, t)
        val radius = androidx.compose.ui.util.lerp(seed.height / 2f, panelRadiusPx, t)
        return r to radius
    }

    val discordLinkState by DiscordSocial.linkState.collectAsState()
    val discordFriends by DiscordSocial.friends.collectAsState()
    val discordActivity by DiscordSocial.ownActivity.collectAsState()
    val discordRefreshing by DiscordSocial.refreshing.collectAsState()
    val dmRecipient by DiscordSocial.dmRecipient.collectAsState()
    val dmMessages by DiscordSocial.dmMessages.collectAsState()
    val dmLoading by DiscordSocial.dmLoading.collectAsState()
    val dmError by DiscordSocial.dmError.collectAsState()
    val dmSending by DiscordSocial.dmSending.collectAsState()
    val steamChatRecipient by SteamChat.chatRecipient.collectAsState()
    val steamChatMessages by SteamChat.chatMessages.collectAsState()
    val steamChatLoading by SteamChat.chatLoading.collectAsState()
    val steamChatError by SteamChat.chatError.collectAsState()
    val steamChatSending by SteamChat.chatSending.collectAsState()
    val steamChatInputFocused by SteamChat.chatInputFocused.collectAsState()
    val steamUnreadByFriend by SteamChat.unreadByFriend.collectAsState()
    val social by Ochq.social.collectAsState()
    val discordOnline = discordFriends.count { it.status.isOnline }
    val steamUnread = steamUnreadByFriend.values.sum()

    LaunchedEffect(visible, tab, embedded) {
        if (!visible && !embedded) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(90)
            val threadOpen = dmRecipient != null || steamChatRecipient != null
            if (!panelHasFocus) {
                val placed = if (threadOpen) false
                    else runCatching { activeFirstFocus().requestFocus(); true }.getOrDefault(false)
                if (!placed) runCatching { panelFocus.requestFocus() }
            }
        }
    }

    val body: @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(
            com.overclocked.launcher.ui.theme.LocalOverlayChrome provides overlay,
            LocalAccentColor provides accent,
        ) {
            Box(
                Modifier.fillMaxSize()
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val direction = e.key == Key.DirectionUp || e.key == Key.DirectionDown ||
                            e.key == Key.DirectionLeft || e.key == Key.DirectionRight
                        // The panel shell is focusable, and on the Odin the Friends
                        // row can stay visually selected while this shell still
                        // holds real focus. Swallowing directions here made every
                        // Nexus move a no-op. Route Nexus directions explicitly.
                        if (direction && tab == SocialTab.OCHQ) {
                            val handled = nexusDirectionHandler?.invoke(e.key) == true
                            if (handled) return@onPreviewKeyEvent true
                        } else if (containerFocused && direction) {
                            runCatching { activeFirstFocus().requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                        when (e.key) {
                            Key.ButtonB, Key.Back, Key.Escape -> {
                                if (tab == SocialTab.OCHQ && nexusContentFocused) {
                                    nexusContentFocused = false
                                    runCatching { ochqFirstFocus.requestFocus() }
                                } else if (friendCardUsername != null) {
                                    friendCardUsername = null
                                } else if (com.overclocked.launcher.controlcenter.CcPanelState.gamerCardOpen) {
                                    com.overclocked.launcher.controlcenter.CcPanelState.gamerCardOpen = false
                                } else if (dmRecipient != null) DiscordSocial.closeDm()
                                else if (steamChatRecipient != null) {
                                    if (steamChatInputFocused) {
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                    } else SteamChat.closeChat()
                                } else onClose()
                                true
                            }
                            Key.ButtonL2 -> { onClose(); true }
                            Key.ButtonL1 -> { onTabSelected(tab.prev()); true }
                            Key.ButtonR1 -> { onTabSelected(tab.next()); true }
                            else -> false
                        }
                    }
            ) {
                if (!embedded) {
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer { alpha = anim.value }
                            .background(Color(0x9E08070C))
                            .pointerInput(Unit) { detectTapGestures { onClose() } }
                    )
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // Dialog windows use the device density, not the launcher's
                    // mockup density. On an Odin 3 that is about 925x520 dp at
                    // the 90% UI scale, so a 1100x700 dp breakpoint collapsed
                    // the hub and treated mockup pixels as device dp.
                    val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val mockupScale = minOf(widthPx / 1920f, heightPx / 1080f).coerceIn(0.42f, 1.35f)
                    val aspect = widthPx / heightPx
                    val stacked = aspect < 1.35f || widthPx < 1100f
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalDensity provides Density(density = mockupScale, fontScale = 1f),
                    ) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                    val compact = stacked
                    val panelW = if (embedded) maxWidth else maxWidth - 16.dp
                    val panelH = if (embedded) maxHeight else maxHeight - 12.dp
                    Column(
                        Modifier
                            .align(if (embedded) Alignment.TopStart else Alignment.Center)
                            .width(panelW)
                            .height(panelH)
                            .then(
                                if (embedded) Modifier
                                else Modifier.graphicsLayer {
                                    val (r, rad) = morphRect(anim.value, size.width, size.height)
                                    this.shape = object : androidx.compose.ui.graphics.Shape {
                                        override fun createOutline(
                                            size: androidx.compose.ui.geometry.Size,
                                            layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                                            density: androidx.compose.ui.unit.Density,
                                        ) = androidx.compose.ui.graphics.Outline.Rounded(
                                            androidx.compose.ui.geometry.RoundRect(r, androidx.compose.ui.geometry.CornerRadius(rad)),
                                        )
                                    }
                                    clip = true
                                }
                            )
                            .background(Cc.Bg, shape)
                            .border(1.dp, accent.copy(alpha = 0.34f), shape)
                            .pointerInput(Unit) { detectTapGestures { } }
                            .focusRequester(panelFocus)
                            .focusable()
                            .onFocusChanged { panelHasFocus = it.hasFocus; containerFocused = it.isFocused }
                    ) {
                        SocialTopBar(
                            accent = accent,
                            tab = tab,
                            steamCount = steamUnread.takeIf { it > 0 },
                            discordCount = discordOnline.takeIf { it > 0 } ?: discordFriends.size.takeIf { it > 0 },
                            headerFocus = headerFocus,
                            onTabSelected = onTabSelected,
                            onHeaderDown = {
                                if (tab == SocialTab.OCHQ) nexusDirectionHandler?.invoke(Key.DirectionDown)
                            },
                            onHeaderFocused = { focused ->
                                if (focused && tab == SocialTab.OCHQ) nexusDirectionHandler?.invoke(Key.Menu)
                            },
                        )
                        Box(Modifier.fillMaxWidth().weight(1f).padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 16.dp)) {
                            when (tab) {
                                SocialTab.OCHQ -> NexusSocialHub(
                                    accent = accent,
                                    compact = compact,
                                    firstFocus = ochqFirstFocus,
                                    onOpenFriendCard = { friendCardUsername = it },
                                    onOpenGamerCard = onOpenGamerCard,
                                    onOpenSettings = onOpenSettings,
                                    onContentFocusChanged = { nexusContentFocused = it },
                                    headerFocus = headerFocus,
                                    onRegisterDirectionHandler = { nexusDirectionHandler = it },
                                )
                                SocialTab.STEAM -> SteamFriendsTab(
                                    onLaunchSteamGame = onLaunchSteamGame,
                                    onSelfName = onSteamSelfName,
                                    onSteamSignedIn = onSteamSignedIn,
                                    firstRowFocus = steamFirstFocus,
                                    chatRecipient = steamChatRecipient,
                                    chatMessages = steamChatMessages,
                                    chatLoading = steamChatLoading,
                                    chatError = steamChatError,
                                    chatSending = steamChatSending,
                                    unreadByFriend = steamUnreadByFriend,
                                    onOpenChat = { friend ->
                                        SteamChat.clearUnread(friend.steamId)
                                        SteamChat.openChat(context, friend)
                                    },
                                    onCloseChat = { SteamChat.closeChat() },
                                    onSendChatMessage = { SteamChat.sendChatMessage(it) },
                                    onRetryChat = { SteamChat.retryOpenChat(context) },
                                    onFriendsLoaded = { SteamChat.refreshUnread(context) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                SocialTab.DISCORD -> {
                                    LaunchedEffect(Unit) { DiscordSocial.ensureDiscordReady() }
                                    DiscordFriendsTab(
                                        linkState = discordLinkState,
                                        friends = discordFriends,
                                        ownActivity = discordActivity,
                                        isLoading = discordRefreshing,
                                        firstRowFocus = discordFirstFocus,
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
                                        onLinkDiscord = { DiscordSocial.beginLink(context) },
                                        onRefresh = { DiscordSocial.refreshFriends() },
                                        onResetDiscord = { DiscordSocial.resetDiscord(context) },
                                        onOpenSetupGuide = onOpenSettings,
                                    )
                                }
                            }
                        }
                    }
                    }
                    }
                }
            }
            friendCardUsername?.let { username ->
                FriendGamerCardDialog(
                    accent = accent,
                    username = username,
                    onClose = { friendCardUsername = null },
                )
            }
        }
    }

    if (embedded) {
        body()
    } else {
        Dialog(
            onDismissRequest = onClose,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        ) { body() }
    }
}

@Composable
private fun SocialTopBar(
    accent: Color,
    tab: SocialTab,
    steamCount: Int?,
    discordCount: Int?,
    headerFocus: FocusRequester,
    onTabSelected: (SocialTab) -> Unit,
    onHeaderDown: () -> Unit,
    onHeaderFocused: (Boolean) -> Unit = {},
) {
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to accent.copy(alpha = 0.16f),
                            0.28f to accent.copy(alpha = 0.07f),
                            0.62f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                    ),
                )
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusLogo(tint = accent, size = SocialType.dp(18f))
                Text("Social", style = riftTitle(SocialType.title, 600, Cc.Ink, 1f))
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(Cc.SegBg)
                    .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(99.dp))
                    .padding(5.dp)
                    .onFocusChanged { onHeaderFocused(it.hasFocus) }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                            onHeaderDown()
                            true
                        } else false
                    },
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ServiceSeg(
                    selected = tab == SocialTab.OCHQ,
                    accent = accent,
                    label = "Nexus",
                    count = null,
                    focus = if (tab == SocialTab.OCHQ) headerFocus else null,
                    onClick = { onTabSelected(SocialTab.OCHQ) },
                ) {
                    NexusLogo(tint = if (tab == SocialTab.OCHQ) Color.White else Cc.Muted, size = SocialType.switcherIcon)
                }
                ServiceSeg(
                    selected = tab == SocialTab.STEAM,
                    accent = accent,
                    label = "Steam",
                    count = steamCount,
                    idleColor = Color(0xFFC9C6D2),
                    focus = if (tab == SocialTab.STEAM) headerFocus else null,
                    onClick = { onTabSelected(SocialTab.STEAM) },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_logo_steam),
                        contentDescription = "Steam",
                        tint = if (tab == SocialTab.STEAM) Color.White else Color(0xFFC9C6D2),
                        modifier = Modifier.size(SocialType.switcherIcon),
                    )
                }
                ServiceSeg(
                    selected = tab == SocialTab.DISCORD,
                    accent = accent,
                    label = "Discord",
                    count = discordCount,
                    idleColor = Color(0xFF8B93F8),
                    focus = if (tab == SocialTab.DISCORD) headerFocus else null,
                    onClick = { onTabSelected(SocialTab.DISCORD) },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_logo_discord),
                        contentDescription = "Discord",
                        tint = if (tab == SocialTab.DISCORD) Color.White else Color(0xFF8B93F8),
                        modifier = Modifier.size(SocialType.switcherIcon),
                    )
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.06f)))
    }
}

@Composable
private fun ServiceSeg(
    selected: Boolean,
    accent: Color,
    label: String,
    count: Int?,
    idleColor: Color = Cc.Muted,
    focus: FocusRequester? = null,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Row(
        Modifier
            .height(SocialType.switcherHeight)
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) accent else Color.Transparent)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .clickable { onClick() }
            .padding(horizontal = SocialType.dp(10f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SocialType.dp(5f)),
    ) {
        icon()
        Text(label, style = sans(SocialType.body, 700, if (selected) Color.White else idleColor))
        if (count != null) {
            Box(
                Modifier
                    .height(SocialType.dp(16f))
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$count", style = mono(SocialType.secondary, 600, if (selected) Color.White else Cc.Muted))
            }
        }
    }
}

private val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
