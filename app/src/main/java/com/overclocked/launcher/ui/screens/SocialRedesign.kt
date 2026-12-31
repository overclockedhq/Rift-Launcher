package com.overclocked.launcher.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.DiscordAppLinks
import com.overclocked.launcher.data.DiscordCalls
import com.overclocked.launcher.data.DiscordFriend
import com.overclocked.launcher.data.DiscordInvites
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.RemoteImageCache
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamAuth
import com.overclocked.launcher.data.SteamChat
import com.overclocked.launcher.ui.components.DiscordFriendsTab
import com.overclocked.launcher.ui.components.LocalCanvasScale
import com.overclocked.launcher.ui.components.NexusAvatar
import com.overclocked.launcher.ui.components.NexusHubIcons
import com.overclocked.launcher.ui.components.NexusLogo
import com.overclocked.launcher.ui.components.SocialPanel
import com.overclocked.launcher.ui.components.SocialTab
import com.overclocked.launcher.ui.components.SteamChatThread
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.redesignBody
import com.overclocked.launcher.ui.components.redesignMono
import com.overclocked.launcher.ui.components.redesignTitle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.isGlassTheme
import java.time.Instant
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SocialEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val SocialBg = Color(0xFF121116)
private val SocialText = Color(0xFFF2F1F5)
private val SocialMuted = Color(0xFF8F8D99)
private val SocialLine = Color.White.copy(alpha = 0.08f)
private val Presence = Color(0xFF79C99A)

private enum class NexusPane { FRIENDS, FEED, MESSAGES, CLIPS, BOARDS }

private data class FriendMenuTarget(
    val id: String,
    val name: String,
    val status: String,
    val avatarUrl: String?,
    val steam: Boolean,
    val gameId: String?,
    val source: Rect,
    val returnFocus: FocusRequester,
)

@Composable
fun SocialScreen(
    accent: Color,
    tab: SocialTab,
    onTabSelected: (SocialTab) -> Unit,
    onClose: () -> Unit,
    onLaunchSteamGame: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGamerCard: () -> Unit,
    onSteamSelfName: (String) -> Unit,
    onSteamSignedIn: (String) -> Unit,
) {
    if (!isGlassTheme()) {
        SocialPanel(
            accent = accent,
            tab = tab,
            onTabSelected = onTabSelected,
            onClose = onClose,
            visible = true,
            embedded = true,
            onLaunchSteamGame = onLaunchSteamGame,
            onOpenSettings = onOpenSettings,
            onOpenGamerCard = onOpenGamerCard,
            onSteamSelfName = onSteamSelfName,
            onSteamSignedIn = onSteamSignedIn,
        )
        return
    }
    val config = LocalConfiguration.current
    val pageScale = min(config.screenWidthDp / 1024f, config.screenHeightDp / 576f)
    CompositionLocalProvider(LocalCanvasScale provides pageScale, LocalAccentColor provides accent) {
        SocialRedesign(
            tab = tab,
            onTabSelected = onTabSelected,
            onClose = onClose,
            onLaunchSteamGame = onLaunchSteamGame,
            onOpenSettings = onOpenSettings,
            onOpenGamerCard = onOpenGamerCard,
            onSteamSelfName = onSteamSelfName,
            onSteamSignedIn = onSteamSignedIn,
        )
    }
}

@Composable
private fun SocialRedesign(
    tab: SocialTab,
    onTabSelected: (SocialTab) -> Unit,
    onClose: () -> Unit,
    onLaunchSteamGame: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGamerCard: () -> Unit,
    onSteamSelfName: (String) -> Unit,
    onSteamSignedIn: (String) -> Unit,
) {
    val context = LocalContext.current
    val reduce = LocalReduceEffects.current
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var pane by remember { mutableStateOf(NexusPane.FRIENDS) }
    var menu by remember { mutableStateOf<FriendMenuTarget?>(null) }
    var menuBusy by remember { mutableStateOf(false) }
    var settleId by remember { mutableStateOf<String?>(null) }
    var menuClosing by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    var friendCard by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val link by Ochq.state.collectAsState()
    val social by Ochq.social.collectAsState()
    val discordFriends by DiscordSocial.friends.collectAsState()
    val discordLink by DiscordSocial.linkState.collectAsState()
    val dmRecipient by DiscordSocial.dmRecipient.collectAsState()
    val dmMessages by DiscordSocial.dmMessages.collectAsState()
    val dmLoading by DiscordSocial.dmLoading.collectAsState()
    val dmError by DiscordSocial.dmError.collectAsState()
    val dmSending by DiscordSocial.dmSending.collectAsState()
    val steamChat by SteamChat.chatRecipient.collectAsState()
    val steamMessages by SteamChat.chatMessages.collectAsState()
    val steamLoading by SteamChat.chatLoading.collectAsState()
    val steamError by SteamChat.chatError.collectAsState()
    val steamSending by SteamChat.chatSending.collectAsState()
    val discordOnline = discordFriends.count { it.status.isOnline }
    var steamRefresh by remember { mutableIntStateOf(0) }
    var pendingMicFriend by remember { mutableStateOf<DiscordFriend?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val friend = pendingMicFriend
        pendingMicFriend = null
        if (granted && friend != null) DiscordCalls.startCall(context, friend)
    }

    LaunchedEffect(Unit) {
        Ochq.init(context)
        DiscordSocial.init(context)
        DiscordSocial.ensureDiscordReady()
        DiscordSocial.refreshFriends()
        if (link.linked) Ochq.refreshSocial(context)
    }
    LaunchedEffect(tab) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    fun refresh() {
        when (tab) {
            SocialTab.OCHQ -> scope.launch { Ochq.refreshSocial(context) }
            SocialTab.STEAM -> steamRefresh++
            SocialTab.DISCORD -> DiscordSocial.refreshFriends()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SocialBg)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (menuBusy) return@onPreviewKeyEvent true
                if (menu != null) {
                    if (event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.Escape) return@onPreviewKeyEvent false
                    if (event.key == Key.ButtonL1 || event.key == Key.ButtonR1) return@onPreviewKeyEvent true
                }
                when (event.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> {
                        when {
                            friendCard != null -> friendCard = null
                            dmRecipient != null -> DiscordSocial.closeDm()
                            steamChat != null -> SteamChat.closeChat()
                            else -> onClose()
                        }
                        true
                    }
                    Key.ButtonL1 -> { if (menu == null) onTabSelected(tab.prev()); true }
                    Key.ButtonR1 -> { if (menu == null) onTabSelected(tab.next()); true }
                    Key.ButtonX -> { refresh(); true }
                    Key.ButtonY -> { runCatching { searchFocus.requestFocus() }; true }
                    else -> false
                }
            },
    ) {
        val blurAmount = remember { Animatable(0f) }
        LaunchedEffect(menu != null, menuClosing, reduce) {
            val show = menu != null && !menuClosing && !reduce
            blurAmount.animateTo(if (show) 1f else 0f, tween(if (reduce) 0 else 380, easing = SocialEase))
        }
        val blurOn = blurAmount.value > 0.01f
        Column(
            Modifier
                .fillMaxSize()
                .then(if (blurOn) Modifier.blur(canvasPx(6f) * blurAmount.value) else Modifier)
                .padding(start = canvasPx(40f), end = canvasPx(40f), top = canvasPx(56f), bottom = canvasPx(28f)),
        ) {
            SocialHeader(tab, discordOnline, onTabSelected, Modifier.socialEnter(0, entered))
            Spacer(Modifier.height(canvasPx(12f)))
            val slidePx = with(androidx.compose.ui.platform.LocalDensity.current) { canvasPx(12f).roundToPx() }
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val shift = if (forward) 1 else -1
                    (fadeIn(tween(if (reduce) 0 else 320, easing = SocialEase)) + slideInHorizontally(tween(if (reduce) 0 else 320, easing = SocialEase)) { shift * slidePx }) togetherWith
                        (fadeOut(tween(if (reduce) 0 else 320, easing = SocialEase)) + slideOutHorizontally(tween(if (reduce) 0 else 320, easing = SocialEase)) { -shift * slidePx })
                },
                label = "social-tab",
            ) { shown ->
                Box(Modifier.fillMaxSize().socialEnter(1, entered)) {
                when (shown) {
                    SocialTab.OCHQ -> NexusPaneView(
                        pane = pane,
                        onPane = { pane = it },
                        social = social,
                        linked = link.linked,
                        firstFocus = firstFocus,
                        searchFocus = searchFocus,
                        entered = entered,
                        onOpenGamerCard = onOpenGamerCard,
                        onOpenSettings = onOpenSettings,
                        onOpenFriend = { friendCard = it },
                        onRefresh = { scope.launch { Ochq.refreshSocial(context) } },
                    )
                    SocialTab.STEAM -> SteamPane(
                        refreshTick = steamRefresh,
                        firstFocus = firstFocus,
                        chatOpen = steamChat != null,
                        chatRecipient = steamChat,
                        chatMessages = steamMessages,
                        chatLoading = steamLoading,
                        chatError = steamError,
                        chatSending = steamSending,
                        settleId = settleId,
                        onSelfName = onSteamSelfName,
                        onSignedIn = onSteamSignedIn,
                        onLaunchSteamGame = onLaunchSteamGame,
                        onOpenMenu = { target -> if (!menuBusy) menu = target },
                    )
                    SocialTab.DISCORD -> DiscordPane(
                        link = discordLink,
                        friends = discordFriends,
                        dmOpen = dmRecipient != null,
                        firstFocus = firstFocus,
                        searchFocus = searchFocus,
                        settleId = settleId,
                        onOpenSettings = onOpenSettings,
                        onOpenMenu = { target -> if (!menuBusy) menu = target },
                        dmRecipient = dmRecipient,
                        dmMessages = dmMessages,
                        dmLoading = dmLoading,
                        dmError = dmError,
                        dmSending = dmSending,
                    )
                }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = canvasPx(6f)),
                horizontalArrangement = Arrangement.spacedBy(canvasPx(18f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("D-pad" to "Move", "A" to "Options", "B" to "Back", "X" to "Refresh").forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(canvasPx(18f)).border(1.dp, SocialMuted, CircleShape), contentAlignment = Alignment.Center) {
                            Text(key.take(1), style = redesignMono(9f, 600, SocialMuted))
                        }
                        Spacer(Modifier.width(canvasPx(6f)))
                        Text(label.uppercase(), style = redesignMono(10f, 500, SocialMuted))
                    }
                }
            }
        }
        if (blurAmount.value > 0.01f) {
            Box(Modifier.fillMaxSize().background(Color(0xB80C0B10).copy(alpha = 0.72f * blurAmount.value)))
        }
        menu?.let { target ->
            FriendActionMenu(
                target = target,
                reduce = reduce,
                accent = accent,
                onBusy = { menuBusy = it },
                onClosing = { menuClosing = true },
                onDismissed = {
                    val back = menu?.returnFocus
                    settleId = menu?.id
                    menu = null
                    menuBusy = false
                    menuClosing = false
                    runCatching { back?.requestFocus() }
                },
                actions = if (target.steam) {
                    buildList {
                        add("Message" to {
                            SteamChat.openChat(context, SteamApi.SteamFriend(target.id, target.name, target.avatarUrl.orEmpty(), 1, target.gameId, null))
                        })
                        if (target.gameId != null) add("Launch game" to { onLaunchSteamGame(target.gameId) })
                    }
                } else {
                    val friend = discordFriends.firstOrNull { it.userId == target.id }
                    listOf(
                        "Message" to { friend?.let { DiscordSocial.openDm(it) } },
                        "Call on Rift" to {
                            friend?.let {
                                if (DiscordCalls.hasMicPermission(context)) DiscordCalls.startCall(context, it)
                                else {
                                    pendingMicFriend = it
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        "Call in Discord" to {
                            friend?.let {
                                if (!DiscordAppLinks.openFriendForCall(context, it)) {
                                    android.widget.Toast.makeText(context, "Couldn't open Discord", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        "Invite to game" to { friend?.let { DiscordInvites.inviteFriend(it) } },
                    )
                },
            )
        }
        friendCard?.let { username ->
            com.overclocked.launcher.ui.components.FriendGamerCardDialog(
                accent = accent,
                username = username,
                onClose = { friendCard = null },
            )
        }
    }
}

@Composable
private fun SocialHeader(tab: SocialTab, discordOnline: Int, onTabSelected: (SocialTab) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val positions = remember { androidx.compose.runtime.mutableStateMapOf<SocialTab, Pair<Float, Float>>() }
    val target = positions[tab]
    val density = androidx.compose.ui.platform.LocalDensity.current
    val underlineX by animateDpAsState(
        targetValue = target?.first?.let { with(density) { it.toDp() } } ?: 0.dp,
        animationSpec = tween(if (reduce) 0 else 300, easing = SocialEase),
        label = "tab-x",
    )
    val underlineW by animateDpAsState(
        targetValue = target?.second?.let { with(density) { it.toDp() } } ?: 0.dp,
        animationSpec = tween(if (reduce) 0 else 300, easing = SocialEase),
        label = "tab-w",
    )
    Column(modifier) {
    Row(Modifier.fillMaxWidth().height(canvasPx(52f)).padding(top = canvasPx(8f)), verticalAlignment = Alignment.CenterVertically) {
        NexusLogo(tint = accent, size = canvasPx(32f))
        Spacer(Modifier.width(canvasPx(10f)))
        Text("Social", style = redesignTitle(30f, 600, SocialText))
        Spacer(Modifier.weight(1f))
        Text("LB", style = redesignMono(10f, 600, SocialMuted))
        Spacer(Modifier.width(canvasPx(10f)))
        Box {
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)), verticalAlignment = Alignment.CenterVertically) {
                SocialTabLabel("Nexus", tab == SocialTab.OCHQ, null, SocialTab.OCHQ, positions) { onTabSelected(SocialTab.OCHQ) }
                SocialTabLabel("Steam", tab == SocialTab.STEAM, null, SocialTab.STEAM, positions) { onTabSelected(SocialTab.STEAM) }
                SocialTabLabel("Discord", tab == SocialTab.DISCORD, discordOnline.takeIf { it > 0 }, SocialTab.DISCORD, positions) { onTabSelected(SocialTab.DISCORD) }
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = underlineX)
                    .width(underlineW)
                    .height(canvasPx(2f))
                    .background(accent),
            )
        }
        Spacer(Modifier.width(canvasPx(10f)))
        Text("RB", style = redesignMono(10f, 600, SocialMuted))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
    }
}

@Composable
private fun SocialTabLabel(
    label: String,
    selected: Boolean,
    count: Int?,
    tab: SocialTab,
    positions: androidx.compose.runtime.snapshots.SnapshotStateMap<SocialTab, Pair<Float, Float>>,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                positions[tab] = coords.positionInParent().x to coords.size.width.toFloat()
            }
            .clickable(onClick = onClick)
            .padding(bottom = canvasPx(6f)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(6f))) {
            Text(label, style = redesignTitle(14f, 600, if (selected) SocialText else SocialMuted))
            if (count != null) Text("$count", style = redesignMono(11f, 500, accent))
        }
    }
}

@Composable
private fun Modifier.socialEnter(index: Int, shown: Boolean): Modifier {
    val reduce = LocalReduceEffects.current
    val rise = canvasPx(10f)
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (shown || reduce) 1f else 0f,
        animationSpec = tween(if (reduce) 0 else 480, delayMillis = if (reduce) 0 else 60 + index * 32, easing = SocialEase),
        label = "enter-a",
    )
    val y by animateDpAsState(
        targetValue = if (shown || reduce) 0.dp else rise,
        animationSpec = tween(if (reduce) 0 else 480, delayMillis = if (reduce) 0 else 60 + index * 32, easing = SocialEase),
        label = "enter-y",
    )
    val density = androidx.compose.ui.platform.LocalDensity.current
    return this.graphicsLayer {
        this.alpha = alpha
        translationY = with(density) { y.toPx() }
    }
}

@Composable
private fun NexusPaneView(
    pane: NexusPane,
    onPane: (NexusPane) -> Unit,
    social: Ochq.SocialState,
    linked: Boolean,
    firstFocus: FocusRequester,
    searchFocus: FocusRequester,
    entered: Boolean,
    onOpenGamerCard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFriend: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val link by Ochq.state.collectAsState()
    val card by Ochq.card.collectAsState()
    if (!linked) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Sign in to Nexus", style = redesignTitle(22f, 600))
            Text("Open Accounts", style = redesignTitle(16f, 600, LocalAccentColor.current), modifier = Modifier.focusRequester(firstFocus).focusOutline().clickable(onClick = onOpenSettings).padding(canvasPx(8f)))
        }
        return
    }
    val me = social.me
    val name = me?.displayName?.ifBlank { null } ?: card?.displayName ?: link.username ?: "Player"
    val handle = me?.handleLabel() ?: card?.handleLabel() ?: link.username.orEmpty()
    val score = me?.riftScore ?: card?.riftScore ?: 0
    val ra = me?.raPoints ?: card?.raPoints ?: 0
    val founder = me?.founder == true || card?.founder == true
    val device = card?.devices?.firstOrNull()?.name ?: Ochq.deviceName(context)
    val rank = friendsRank(me, social.friends)
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(canvasPx(320f)).fillMaxHeight().padding(end = canvasPx(16f)).socialEnter(2, entered)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
                NexusAvatar(name, me?.avatarUrl ?: card?.avatarUrl, LocalAccentColor.current, canvasPx(42f), hero = true)
                Column {
                    Text(name, style = redesignTitle(18f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(handle, style = redesignBody(12f, 500, SocialMuted), maxLines = 1)
                    Text("Nexus Synced", style = redesignBody(11f, 500, Presence))
                }
            }
            Spacer(Modifier.height(canvasPx(10f)))
            Row(Modifier.fillMaxWidth()) {
                ScoreBlock("Rift Score", "%,d".format(score), "RP", Modifier.weight(1.25f))
                Box(Modifier.width(1.dp).height(canvasPx(42f)).background(SocialLine))
                ScoreBlock("RetroAchievements", "$ra", "pts", Modifier.weight(1.35f).padding(start = canvasPx(8f)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(8f)), modifier = Modifier.padding(top = canvasPx(8f))) {
                if (founder) Text("FOUNDER", style = redesignMono(10f, 500, SocialMuted))
                if (founder && device.isNotBlank()) Box(Modifier.width(1.dp).height(canvasPx(12f)).background(SocialLine))
                if (device.isNotBlank()) Text(device.uppercase(), style = redesignMono(10f, 500, SocialMuted), maxLines = 1)
            }
            Spacer(Modifier.height(canvasPx(10f)))
            Row(
                Modifier.fillMaxWidth().height(canvasPx(28f)).clip(RoundedCornerShape(canvasPx(3f))).background(LocalAccentColor.current).focusOutline().clickable(onClick = onOpenGamerCard).padding(horizontal = canvasPx(12f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Open my Gamer Card", style = redesignTitle(12f, 600, Color(0xFF181217)), modifier = Modifier.weight(1f))
                Icon(NexusHubIcons.Chevron, null, tint = Color(0xFF181217), modifier = Modifier.size(canvasPx(12f)))
            }
            Spacer(Modifier.height(canvasPx(12f)))
            NexusPane.entries.forEachIndexed { index, item ->
                val label = when (item) {
                    NexusPane.FRIENDS -> "Friends"
                    NexusPane.FEED -> "Feed"
                    NexusPane.MESSAGES -> "Messages"
                    NexusPane.CLIPS -> "Clips"
                    NexusPane.BOARDS -> "Leaderboards"
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(42f))
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .focusOutline()
                        .clickable { onPane(item) }
                        .padding(horizontal = canvasPx(8f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = redesignTitle(16f, 500, if (pane == item) SocialText else SocialMuted), modifier = Modifier.weight(1f))
                    if (item == NexusPane.BOARDS && rank != null) Text(rank, style = redesignTitle(12f, 600, LocalAccentColor.current))
                    Icon(NexusHubIcons.Chevron, null, tint = SocialMuted, modifier = Modifier.size(canvasPx(11f)))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(SocialLine))
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = canvasPx(16f)).socialEnter(3, entered)) {
            Row(Modifier.fillMaxWidth().height(canvasPx(76f))) {
                BigStat("${social.onlineFriends}", "Friends online now", Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(SocialLine))
                BigStat("${social.unreadTotal}", "Unread messages", Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(SocialLine))
                RankRing(rank ?: "None", Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
            when (pane) {
                NexusPane.FRIENDS -> NexusFriends(social, searchFocus, onOpenFriend, onRefresh, onSeeFeed = { onPane(NexusPane.FEED) })
                NexusPane.FEED -> NexusFeed(social.feed)
                NexusPane.MESSAGES -> SimpleList(social.threads.map { "${it.displayName}  ${it.lastText.orEmpty()}" }, "0 unread messages")
                NexusPane.CLIPS -> SimpleList(social.clips.map { it.title.ifBlank { it.game } }, "No clips shared yet")
                NexusPane.BOARDS -> NexusBoards(social)
            }
        }
    }
}

@Composable
private fun ScoreBlock(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = redesignMono(11f, 500, SocialMuted), maxLines = 1, overflow = TextOverflow.Clip)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = redesignTitle(27f, 600, LocalAccentColor.current))
            Spacer(Modifier.width(canvasPx(4f)))
            Text(unit, style = redesignBody(11f, 500, SocialMuted))
        }
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = canvasPx(12f)), verticalArrangement = Arrangement.Center) {
        Text(value, style = redesignTitle(41f, 600, LocalAccentColor.current))
        Text(label, style = redesignBody(12f, 500, SocialMuted), maxLines = 1)
    }
}

@Composable
private fun RankRing(rank: String, modifier: Modifier) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val draw = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) draw.animateTo(1f, tween(1000, easing = SocialEase)) }
    Row(modifier.padding(horizontal = canvasPx(12f)), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(canvasPx(50f)), contentAlignment = Alignment.Center) {
            val stroke = canvasPx(3f)
            Canvas(Modifier.fillMaxSize()) {
                drawArc(SocialLine, -90f, 360f, false, style = Stroke(stroke.toPx(), cap = StrokeCap.Round))
                drawArc(accent, -90f, 360f * draw.value, false, style = Stroke(stroke.toPx(), cap = StrokeCap.Round))
            }
            Text(rank, style = redesignTitle(14f, 600, accent))
        }
        Spacer(Modifier.width(canvasPx(8f)))
        Text("Rift Score rank, friends", style = redesignBody(12f, 500, SocialMuted))
    }
}

@Composable
private fun NexusFriends(social: Ochq.SocialState, searchFocus: FocusRequester, onOpenFriend: (String) -> Unit, onRefresh: () -> Unit, onSeeFeed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Ochq.SearchUser>>(emptyList()) }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        results = Ochq.searchUsers(context, q).getOrDefault(emptyList())
    }
    Row(Modifier.fillMaxSize().padding(top = canvasPx(8f))) {
    Column(Modifier.weight(1.15f).fillMaxHeight()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Friends", style = redesignTitle(16f, 600), modifier = Modifier.weight(1f))
            Text("${social.friends.size} friends", style = redesignBody(12f, 500, SocialMuted))
            Spacer(Modifier.width(canvasPx(10f)))
            Text(if (social.loading) "Refreshing" else "Refresh", style = redesignBody(12f, 600, LocalAccentColor.current), modifier = Modifier.focusOutline().clickable(onClick = onRefresh))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(8f)), verticalAlignment = Alignment.CenterVertically) {
            Text("⌕", style = redesignTitle(16f, 600, SocialMuted))
            Spacer(Modifier.width(canvasPx(8f)))
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(32) },
                singleLine = true,
                textStyle = TextStyle(color = SocialText),
                cursorBrush = SolidColor(LocalAccentColor.current),
                modifier = Modifier.weight(1f).focusRequester(searchFocus),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Add friend by name or handle", style = redesignBody(13f, 500, SocialMuted))
                    inner()
                },
            )
            Spacer(Modifier.width(canvasPx(8f)))
            Box(Modifier.size(canvasPx(22f)).border(1.dp, Color(0xFF57C785), CircleShape), contentAlignment = Alignment.Center) {
                Text("A", style = redesignMono(10f, 600, Color(0xFF57C785)))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
        if (social.friends.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = canvasPx(18f)), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(canvasPx(36f)).border(1.dp, SocialMuted, CircleShape), contentAlignment = Alignment.Center) {
                    Text("☺", style = redesignTitle(16f, 600, SocialMuted))
                }
                Spacer(Modifier.height(canvasPx(8f)))
                Text("No friends to show yet", style = redesignTitle(16f, 600))
                Text("Search by name or handle to add someone to your Nexus friends.", style = redesignBody(12f, 500, SocialMuted))
                ShimmerTrack()
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(social.friends, key = { it.username }) { friend ->
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(48f)).focusOutline().clickable { onOpenFriend(friend.username) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexusAvatar(friend.displayName, friend.avatarUrl, LocalAccentColor.current, canvasPx(28f))
                        Spacer(Modifier.width(canvasPx(10f)))
                        Column(Modifier.weight(1f)) {
                            Text(friend.displayName, style = redesignTitle(14f, 600), maxLines = 1)
                            Text(if (friend.online) "Online" else "Offline", style = redesignBody(11f, 500, SocialMuted))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
                }
            }
        }
        results.forEach { user ->
            Text(
                "Add ${user.username}",
                style = redesignBody(13f, 600, LocalAccentColor.current),
                modifier = Modifier.focusOutline().clickable {
                    scope.launch {
                        Ochq.sendFriendRequest(context, user.username)
                        query = ""
                        results = emptyList()
                        Ochq.refreshSocial(context)
                    }
                }.padding(vertical = canvasPx(4f)),
            )
        }
    }
    Box(Modifier.width(1.dp).fillMaxHeight().background(SocialLine))
    Column(Modifier.weight(0.85f).fillMaxHeight().padding(start = canvasPx(14f))) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Activity", style = redesignTitle(16f, 600), modifier = Modifier.weight(1f))
            Text("See feed", style = redesignBody(12f, 600, LocalAccentColor.current), modifier = Modifier.focusOutline().clickable(onClick = onSeeFeed))
        }
        Spacer(Modifier.height(canvasPx(8f)))
        val activity = social.feed.take(3)
        if (activity.isEmpty()) {
            Text("No activity yet", style = redesignBody(12f, 500, SocialMuted))
        } else {
            activity.forEach { event ->
                ActivityRow(event)
            }
        }
        Spacer(Modifier.height(canvasPx(12f)))
        Text("Recent clips", style = redesignTitle(14f, 600))
        Text(if (social.clips.isEmpty()) "No clips shared yet" else social.clips.first().title.ifBlank { social.clips.first().game }, style = redesignBody(12f, 500, SocialMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    }
}

@Composable
private fun ShimmerTrack() {
    val reduce = LocalReduceEffects.current
    val shift = rememberInfiniteTransition(label = "shimmer")
    val x by shift.animateFloat(-1f, 2.5f, infiniteRepeatable(tween(if (reduce) 1 else 1600, easing = LinearEasing), RepeatMode.Restart), label = "shim")
    Box(Modifier.padding(top = canvasPx(16f)).width(canvasPx(140f)).height(canvasPx(2f)).background(SocialLine)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(0.4f).offset(x = canvasPx(140f) * x).background(LocalAccentColor.current))
    }
}

@Composable
private fun ActivityRow(event: Ochq.FeedEvent) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = canvasPx(8f)).focusOutline(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexusAvatar(event.displayName, event.avatarUrl, LocalAccentColor.current, canvasPx(28f))
        Spacer(Modifier.width(canvasPx(8f)))
        Column(Modifier.weight(1f)) {
            Text("played · ${event.minutes} min", style = redesignBody(11f, 500, SocialMuted), maxLines = 1)
            Text(event.title.ifBlank { event.text }, style = redesignTitle(13f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("Played", style = redesignMono(10f, 600, LocalAccentColor.current))
        Spacer(Modifier.width(canvasPx(8f)))
        Text(ago(event.at).ifBlank { event.at }, style = redesignMono(10f, 500, SocialMuted), maxLines = 1)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
}

@Composable
private fun NexusFeed(feed: List<Ochq.FeedEvent>) {
    Column(Modifier.fillMaxSize().padding(top = canvasPx(8f))) {
        Text("Feed", style = redesignTitle(16f, 600))
        Spacer(Modifier.height(canvasPx(8f)))
        if (feed.isEmpty()) {
            Text("No activity yet", style = redesignBody(13f, 500, SocialMuted))
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(feed, key = { it.id }) { event ->
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(64f)).focusOutline().padding(horizontal = canvasPx(6f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexusAvatar(event.displayName, event.avatarUrl, LocalAccentColor.current, canvasPx(36f))
                        Spacer(Modifier.width(canvasPx(10f)))
                        Box(Modifier.size(canvasPx(40f)).clip(RoundedCornerShape(canvasPx(6f))).background(Color(0xFF1C1B21))) {
                            if (!event.artworkUrl.isNullOrBlank()) {
                                // Artwork loads through the shared remote cache when a URL is present.
                                var art by remember(event.artworkUrl) { mutableStateOf<ImageBitmap?>(null) }
                                val context = LocalContext.current
                                LaunchedEffect(event.artworkUrl) {
                                    art = withContext(Dispatchers.IO) { RemoteImageCache.bitmap(context, event.artworkUrl!!, 128)?.asImageBitmap() }
                                }
                                if (art != null) Image(art!!, event.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                        Spacer(Modifier.width(canvasPx(10f)))
                        Column(Modifier.weight(1f)) {
                            Text(event.displayName, style = redesignTitle(14f, 600), maxLines = 1)
                            Text("played · ${event.minutes} min", style = redesignBody(12f, 500, SocialMuted), maxLines = 1)
                            Text(event.title.ifBlank { event.text }, style = redesignBody(12f, 500, SocialText), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("Played", style = redesignMono(11f, 600, LocalAccentColor.current))
                        Spacer(Modifier.width(canvasPx(10f)))
                        Text(ago(event.at).ifBlank { event.at }, style = redesignMono(11f, 500, SocialMuted))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
                }
            }
        }
    }
}

@Composable
private fun NexusBoards(social: Ochq.SocialState) {
    val rows = buildList {
        social.me?.let { add(it) }
        addAll(social.global)
        addAll(social.friends)
    }.distinctBy { it.username }.sortedByDescending { it.riftScore }
    Column(Modifier.fillMaxSize().padding(top = canvasPx(8f))) {
        Text("Leaderboards", style = redesignTitle(16f, 600))
        Spacer(Modifier.height(canvasPx(8f)))
        if (rows.isEmpty()) {
            Text("No leaderboard yet", style = redesignBody(13f, 500, SocialMuted))
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(rows.size) { index ->
                    val person = rows[index]
                    val first = index == 0
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(52f)).focusOutline().padding(horizontal = canvasPx(6f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("#${index + 1}", style = redesignTitle(16f, 700, if (first) LocalAccentColor.current else SocialMuted), modifier = Modifier.width(canvasPx(36f)))
                        NexusAvatar(person.displayName, person.avatarUrl, LocalAccentColor.current, canvasPx(32f))
                        Spacer(Modifier.width(canvasPx(10f)))
                        Text(person.displayName, style = redesignTitle(14f, 600, if (first) LocalAccentColor.current else SocialText), modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${person.riftScore} RP", style = redesignTitle(14f, 600, if (first) LocalAccentColor.current else SocialText))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
                }
            }
        }
    }
}

@Composable
private fun SimpleList(rows: List<String>, empty: String) {
    if (rows.isEmpty()) {
        Text(empty, style = redesignBody(13f, 500, SocialMuted), modifier = Modifier.padding(top = canvasPx(16f)))
    } else {
        LazyColumn(Modifier.fillMaxSize().padding(top = canvasPx(8f))) {
            items(rows) { row ->
                Text(row, style = redesignBody(13f, 500, SocialText), modifier = Modifier.fillMaxWidth().padding(vertical = canvasPx(8f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
            }
        }
    }
}

@Composable
private fun DiscordPane(
    link: DiscordLinkState,
    friends: List<DiscordFriend>,
    dmOpen: Boolean,
    firstFocus: FocusRequester,
    searchFocus: FocusRequester,
    settleId: String?,
    onOpenSettings: () -> Unit,
    onOpenMenu: (FriendMenuTarget) -> Unit,
    dmRecipient: DiscordFriend?,
    dmMessages: List<com.overclocked.launcher.data.DiscordMessage>,
    dmLoading: Boolean,
    dmError: String?,
    dmSending: Boolean,
) {
    val context = LocalContext.current
    if (dmOpen || link !is DiscordLinkState.Linked) {
        DiscordFriendsTab(
            linkState = link,
            friends = friends,
            ownActivity = null,
            isLoading = false,
            onLinkDiscord = { DiscordSocial.beginLink(context) },
            onRefresh = { DiscordSocial.refreshFriends() },
            onOpenSetupGuide = onOpenSettings,
            onResetDiscord = { DiscordSocial.resetDiscord(context) },
            firstRowFocus = firstFocus,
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
        return
    }
    var query by remember { mutableStateOf("") }
    val shown = friends.filter { query.isBlank() || it.username.contains(query, true) }
    val online = shown.filter { it.status.isOnline }
    val offline = shown.filter { !it.status.isOnline }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(link.username, style = redesignTitle(22f, 600))
                Text("${friends.count { it.status.isOnline }} online", style = redesignBody(13f, 500, SocialMuted))
            }
            Text("Reset Discord", style = redesignBody(13f, 600, LocalAccentColor.current), modifier = Modifier.focusOutline().clickable { DiscordSocial.resetDiscord(context) }.padding(canvasPx(6f)))
            Text("Refresh", style = redesignBody(13f, 600, LocalAccentColor.current), modifier = Modifier.focusOutline().clickable { DiscordSocial.refreshFriends() }.padding(canvasPx(6f)))
        }
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = SocialText),
            cursorBrush = SolidColor(LocalAccentColor.current),
            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus).padding(vertical = canvasPx(8f)),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("Search friends", style = redesignBody(13f, 500, SocialMuted))
                inner()
            },
        )
        FriendGrid(
            onlineTitle = "Online  ${online.size}",
            offlineTitle = "Offline  ${offline.size}",
            online = online.map { FriendCell(it.userId, it.username, it.status.label, it.avatarUrl, false, null) },
            offline = offline.map { FriendCell(it.userId, it.username, it.status.label, it.avatarUrl, false, null) },
            firstFocus = firstFocus,
            settleId = settleId,
            onOpen = onOpenMenu,
        )
    }
}

private data class FriendCell(val id: String, val name: String, val status: String, val avatarUrl: String?, val steam: Boolean, val gameId: String?)

@Composable
private fun SteamPane(
    refreshTick: Int,
    firstFocus: FocusRequester,
    chatOpen: Boolean,
    chatRecipient: SteamApi.SteamFriend?,
    chatMessages: List<SteamChat.SteamChatMessage>,
    chatLoading: Boolean,
    chatError: String?,
    chatSending: Boolean,
    settleId: String?,
    onSelfName: (String) -> Unit,
    onSignedIn: (String) -> Unit,
    onLaunchSteamGame: (String) -> Unit,
    onOpenMenu: (FriendMenuTarget) -> Unit,
) {
    val context = LocalContext.current
    var tokens by remember { mutableStateOf(SteamAuth.loadTokens(context)) }
    var result by remember { mutableStateOf<SteamApi.SteamFriendsResult?>(null) }
    var localRefresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(tokens?.steamId, refreshTick, localRefresh) {
        val current = tokens
        if (current == null) {
            result = SteamApi.SteamFriendsResult.NotSignedIn
            return@LaunchedEffect
        }
        var fetched = SteamApi.getFriendsWithToken(current.accessToken, current.steamId, forceRefresh = refreshTick > 0 || localRefresh > 0)
        if (fetched is SteamApi.SteamFriendsResult.SessionExpired) {
            val fresh = SteamAuth.refreshAccessToken(current)
            if (fresh != null) {
                SteamAuth.updateAccessToken(context, fresh.accessToken, fresh.refreshToken)
                fetched = SteamApi.getFriendsWithToken(fresh.accessToken, current.steamId)
            } else {
                SteamAuth.clearTokens(context)
                tokens = null
                fetched = SteamApi.SteamFriendsResult.NotSignedIn
            }
        }
        result = fetched
        (fetched as? SteamApi.SteamFriendsResult.Ok)?.selfName?.let(onSelfName)
    }
    if (chatOpen && chatRecipient != null) {
        SteamChatThread(
            friend = chatRecipient,
            messages = chatMessages,
            loading = chatLoading,
            error = chatError,
            sending = chatSending,
            onBack = { SteamChat.closeChat() },
            onSend = { SteamChat.sendChatMessage(it) },
            onRetry = { SteamChat.retryOpenChat(context) },
            onLaunchSteamGame = onLaunchSteamGame,
        )
        return
    }
    val ok = result as? SteamApi.SteamFriendsResult.Ok
    if (ok == null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (tokens == null) "Sign in to Steam from the Steam tab" else "Loading Steam friends", style = redesignBody(14f, 500, SocialMuted))
            if (tokens == null) {
                // Keep the existing QR sign-in by showing the legacy tab body.
                com.overclocked.launcher.ui.components.SteamFriendsTab(
                    onLaunchSteamGame = onLaunchSteamGame,
                    onSteamSignedIn = {
                        tokens = SteamAuth.loadTokens(context)
                        onSignedIn(it)
                    },
                    onSelfName = onSelfName,
                    firstRowFocus = firstFocus,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }
    val online = ok.friends.filter { it.isOnline }
    val offline = ok.friends.filter { !it.isOnline }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Steam friends", style = redesignTitle(18f, 600), modifier = Modifier.weight(1f))
            Text("${online.size} online", style = redesignBody(12f, 500, SocialMuted))
            Spacer(Modifier.width(canvasPx(12f)))
            Text("Refresh", style = redesignBody(12f, 600, LocalAccentColor.current), modifier = Modifier.focusOutline().clickable { localRefresh++ })
        }
        FriendGrid(
            onlineTitle = "Online  ${online.size}",
            offlineTitle = "Offline  ${offline.size}",
            online = online.map { FriendCell(it.steamId, it.name, steamStatus(it), it.avatarUrl, true, it.gameId) },
            offline = offline.map { FriendCell(it.steamId, it.name, it.statusLabel, it.avatarUrl, true, it.gameId) },
            firstFocus = firstFocus,
            settleId = settleId,
            onOpen = onOpenMenu,
        )
    }
}

private fun steamStatus(friend: SteamApi.SteamFriend): String =
    if (friend.isInGame) "Playing ${friend.gameName ?: "a game"}" else friend.statusLabel

@Composable
private fun FriendGrid(
    onlineTitle: String,
    offlineTitle: String,
    online: List<FriendCell>,
    offline: List<FriendCell>,
    firstFocus: FocusRequester,
    settleId: String?,
    onOpen: (FriendMenuTarget) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
        modifier = Modifier.fillMaxSize().padding(top = canvasPx(8f)),
    ) {
        if (online.isNotEmpty()) {
            item(span = { GridItemSpan(3) }) { Text(onlineTitle, style = redesignTitle(14f, 600, SocialText), modifier = Modifier.padding(vertical = canvasPx(6f))) }
            itemsIndexed(online, key = { _, item -> "on-${item.id}" }) { index, item ->
                FriendOpenRow(item, index, if (index == 0) firstFocus else null, settleId, onOpen)
            }
        }
        if (offline.isNotEmpty()) {
            item(span = { GridItemSpan(3) }) { Text(offlineTitle, style = redesignTitle(14f, 600, SocialText), modifier = Modifier.padding(vertical = canvasPx(6f))) }
            itemsIndexed(offline, key = { _, item -> "off-${item.id}" }) { index, item ->
                FriendOpenRow(item, online.size + index, if (online.isEmpty() && index == 0) firstFocus else null, settleId, onOpen)
            }
        }
    }
}

@Composable
private fun FriendOpenRow(item: FriendCell, index: Int, focus: FocusRequester?, settleId: String?, onOpen: (FriendMenuTarget) -> Unit) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var focused by remember { mutableStateOf(false) }
    val rowFocus = remember { FocusRequester() }
    val targetFocus = focus ?: rowFocus
    var rowShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { rowShown = true }
    var settle by remember { mutableStateOf(false) }
    val reduceRow = LocalReduceEffects.current
    LaunchedEffect(settleId) {
        if (settleId == item.id) {
            settle = true
            delay(if (reduceRow) 0 else 280)
            settle = false
        }
    }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (settle && !LocalReduceEffects.current) 1.06f else if (focused && !LocalReduceEffects.current) 1.08f else 1f,
        tween(if (LocalReduceEffects.current) 0 else if (settle) 280 else 260, easing = SocialEase),
        label = "av",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(70f))
            .focusRequester(targetFocus)
            .onFocusChanged { focused = it.isFocused }
            .focusOutline(focused = focused)
            .socialEnter(index + 2, rowShown)
            .clickable {
                onOpen(FriendMenuTarget(item.id, item.name, item.status, item.avatarUrl, item.steam, item.gameId, bounds, targetFocus))
            }
            .padding(horizontal = canvasPx(8f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(canvasPx(38f)).graphicsLayer { scaleX = scale; scaleY = scale }.onGloballyPositioned { bounds = it.boundsInRoot() }) {
            RemoteCircle(item.name, item.avatarUrl, item.steam, item.id, canvasPx(40f))
        }
        Spacer(Modifier.width(canvasPx(10f)))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = redesignTitle(13f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val playing = item.status.startsWith("Playing ")
            if (playing) {
                Row {
                    Text("Playing ", style = redesignBody(11f, 500, SocialMuted))
                    Text(item.status.removePrefix("Playing "), style = redesignBody(11f, 600, LocalAccentColor.current), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(item.status, style = redesignBody(11f, 500, SocialMuted), maxLines = 1)
            }
        }
        Icon(NexusHubIcons.Chevron, null, tint = if (focused) LocalAccentColor.current else SocialMuted, modifier = Modifier.size(canvasPx(11f)))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SocialLine))
}

@Composable
private fun RemoteCircle(name: String, url: String?, steam: Boolean, id: String, size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    var bitmap by remember(url, id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url, id, steam) {
        bitmap = withContext(Dispatchers.IO) {
            if (steam) SteamApi.avatarBitmap(context, url.orEmpty(), id)
            else if (!url.isNullOrBlank()) RemoteImageCache.bitmap(context, url, 184)?.asImageBitmap()
            else null
        }
    }
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF2A2830)), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(name.take(1).uppercase(), style = redesignTitle(14f, 600))
    }
}

@Composable
private fun FriendActionMenu(
    target: FriendMenuTarget,
    reduce: Boolean,
    accent: Color,
    onBusy: (Boolean) -> Unit,
    onClosing: () -> Unit,
    onDismissed: () -> Unit,
    actions: List<Pair<String, () -> Unit>>,
) {
    val progress = remember { Animatable(0f) }
    val closeClock = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var focusIndex by remember { mutableIntStateOf(0) }
    var dest by remember { mutableStateOf(Rect.Zero) }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    val optionFocus = remember(actions.size) { List(actions.size) { FocusRequester() } }
    LaunchedEffect(target.id) {
        onBusy(true)
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (reduce) 0 else 520, easing = SocialEase))
        onBusy(false)
        delay(if (reduce) 0 else 220)
        runCatching { optionFocus.firstOrNull()?.requestFocus() }
    }
    fun close() {
        if (closing) return
        closing = true
        onBusy(true)
        onClosing()
    }
    LaunchedEffect(closing) {
        if (!closing) return@LaunchedEffect
        if (reduce) {
            onDismissed()
            return@LaunchedEffect
        }
        // Options leave in reverse, 180 ms each with a 30 ms stagger.
        // After 100 ms the avatar retraces for 320 ms. The menu hides at 440 ms.
        launch {
            delay(100)
            progress.animateTo(0f, tween(320, easing = SocialEase))
        }
        closeClock.animateTo(440f, tween(440, easing = LinearEasing))
        onDismissed()
    }
    val t = progress.value
    val closeMs = closeClock.value
    val destSize = canvasPx(66f)
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.boundsInRoot().topLeft }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> { close(); true }
                    Key.DirectionDown -> { focusIndex = (focusIndex + 1).coerceAtMost(actions.lastIndex); runCatching { optionFocus[focusIndex].requestFocus() }; true }
                    Key.DirectionUp -> { focusIndex = (focusIndex - 1).coerceAtLeast(0); runCatching { optionFocus[focusIndex].requestFocus() }; true }
                    Key.ButtonL1, Key.ButtonR1 -> true
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(canvasPx(280f)), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(destSize).onGloballyPositioned { dest = it.boundsInRoot() }) {
                RemoteCircle(target.name, target.avatarUrl, target.steam, target.id, destSize)
                Canvas(Modifier.fillMaxSize()) {
                    val ring = ((t - 0.3f) / 0.42f).coerceIn(0f, 1f)
                    if (ring > 0f) drawCircle(accent.copy(alpha = 1f - ring * 0.2f), radius = size.minDimension / 2f + ring * 10f, style = Stroke(2.dp.toPx()))
                }
            }
            Spacer(Modifier.height(canvasPx(8f)))
            val nameEnter = if (reduce) 1f else ((t - (180f / 520f)) / (240f / 520f)).coerceIn(0f, 1f)
            Text(target.name, style = redesignTitle(18f, 600, SocialText), modifier = Modifier.graphicsLayer { alpha = nameEnter; translationY = (1f - nameEnter) * 10f })
            Text(target.status, style = redesignBody(12f, 500, SocialMuted), modifier = Modifier.graphicsLayer { alpha = nameEnter })
            Spacer(Modifier.height(canvasPx(12f)))
            actions.forEachIndexed { index, (label, action) ->
                val start = 0.22f + index * 0.055f
                val enter = ((t - start) / 0.36f).coerceIn(0f, 1f)
                val leaveStart = (actions.lastIndex - index) * 30f
                val leave = if (!closing) 0f else ((closeMs - leaveStart) / 180f).coerceIn(0f, 1f)
                val shown = if (closing) 1f - leave else enter
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(32f))
                        .graphicsLayer { alpha = shown; translationY = (1f - shown) * 22f }
                        .focusRequester(optionFocus[index])
                        .onFocusChanged { if (it.isFocused) focusIndex = index }
                        .focusOutline()
                        .clickable {
                            action()
                            close()
                        }
                        .padding(horizontal = canvasPx(10f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = redesignTitle(14f, 600, SocialText), modifier = Modifier.weight(1f))
                    Icon(NexusHubIcons.Chevron, null, tint = SocialMuted, modifier = Modifier.size(canvasPx(11f)))
                }
            }
        }
        // Flying avatar follows a slight upward arc from the row into the header.
        val fly = t
        val overshoot = if (fly < 0.66f) fly / 0.66f else 1f + (1f - (fly - 0.66f) / 0.34f) * 0.04f
        if (target.source != Rect.Zero && dest != Rect.Zero && fly < 0.98f) {
            val startX = target.source.center.x - overlayOrigin.x
            val startY = target.source.center.y - overlayOrigin.y
            val endX = dest.center.x - overlayOrigin.x
            val endY = dest.center.y - overlayOrigin.y
            val x = startX + (endX - startX) * fly
            val y = startY + (endY - startY) * fly - 28f * fly * (1f - fly)
            val sizePx = target.source.width + (dest.width - target.source.width) * fly
            Box(
                Modifier
                    .offset { IntOffset((x - sizePx / 2f).roundToInt(), (y - sizePx / 2f).roundToInt()) }
                    .size(with(androidx.compose.ui.platform.LocalDensity.current) { (sizePx * overshoot).toDp() }),
            ) {
                RemoteCircle(target.name, target.avatarUrl, target.steam, target.id, with(androidx.compose.ui.platform.LocalDensity.current) { sizePx.toDp() })
            }
        }
    }
}

private fun friendsRank(me: Ochq.SocialPerson?, friends: List<Ochq.SocialPerson>): String? {
    if (me == null) return null
    val ranked = (listOf(me) + friends).sortedByDescending { it.riftScore }
    val index = ranked.indexOfFirst { it.username.equals(me.username, true) }
    return if (index >= 0) "#${index + 1}" else null
}

@Suppress("unused")
private fun ago(iso: String): String {
    val t = runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull() ?: return ""
    val minutes = ((System.currentTimeMillis() - t) / 60_000L).coerceAtLeast(0)
    return if (minutes < 60) "${minutes}m ago" else "${minutes / 60}h ago"
}
