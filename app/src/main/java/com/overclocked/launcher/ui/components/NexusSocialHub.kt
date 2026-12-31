package com.overclocked.launcher.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.overclocked.launcher.ui.theme.combinedClickable
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class NexusSection { FRIENDS, FEED, MESSAGES, CLIPS, BOARDS }

private val CardBg = Color(0xFF18171D)
private val ProfileBg = Color(0xFF1C1B21)
private val SearchBg = Color(0xFF121116)
private val PlayGreen = Color(0xFF7FE3B0)
private val Gold = Color(0xFFF5C542)
private val SoftInk = Color(0xFFC9C6D2)

@Composable
fun NexusSocialHub(
    accent: Color,
    compact: Boolean,
    firstFocus: FocusRequester,
    onOpenFriendCard: (String) -> Unit,
    onOpenGamerCard: () -> Unit,
    onOpenSettings: () -> Unit,
    onContentFocusChanged: (Boolean) -> Unit = {},
    headerFocus: FocusRequester? = null,
    onRegisterDirectionHandler: (((Key) -> Boolean)?) -> Unit = {},
) {
    val context = LocalContext.current
    val link by Ochq.state.collectAsState()
    val social by Ochq.social.collectAsState()
    val friendsState by Ochq.friends.collectAsState()
    val card by Ochq.card.collectAsState()
    var section by remember { mutableStateOf(NexusSection.FRIENDS) }
    val scope = rememberCoroutineScope()
    val contentFocus = remember { FocusRequester() }
    val menuFocus = remember(firstFocus) {
        NexusSection.entries.associateWith { sectionKey ->
            if (sectionKey == NexusSection.FRIENDS) firstFocus else FocusRequester()
        }
    }
    val profileFocus = remember { FocusRequester() }
    var menuFocused by remember { mutableStateOf(true) }
    var profileFocused by remember { mutableStateOf(false) }
    var contentFocused by remember { mutableStateOf(false) }
    var headerFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { Ochq.init(context) }
    LaunchedEffect(link.linked) {
        if (link.linked) Ochq.refreshSocial(context)
    }

    if (!link.linked) {
        NexusSignedOut(
            accent = accent,
            needsRelink = link.needsRelink,
            firstFocus = firstFocus,
            onOpenSettings = onOpenSettings,
        )
        return
    }

    val me = social.me
    val profileName = me?.displayName?.ifBlank { null }
        ?: card?.displayName?.ifBlank { null }
        ?: link.username
        ?: "Player"
    val handle = me?.handleLabel() ?: card?.handleLabel() ?: link.username.orEmpty()
    val score = me?.riftScore ?: card?.riftScore ?: 0
    val ra = me?.raPoints ?: card?.raPoints ?: 0
    val founder = me?.founder == true || card?.founder == true
    val device = card?.devices?.firstOrNull()?.name ?: Ochq.deviceName(context)
    val friendsRank = friendsRankLabel(me, social.friends)
    val online = social.onlineFriends
    val unread = social.unreadTotal

    fun focusMenu(target: NexusSection = section) {
        section = target
        menuFocused = true
        profileFocused = false
        contentFocused = false
        headerFocused = false
        runCatching { menuFocus.getValue(target).requestFocus() }
    }
    fun focusProfile() {
        profileFocused = true
        menuFocused = false
        contentFocused = false
        headerFocused = false
        runCatching { profileFocus.requestFocus() }
    }
    fun focusContent() {
        contentFocused = true
        menuFocused = false
        profileFocused = false
        headerFocused = false
        onContentFocusChanged(true)
        runCatching { contentFocus.requestFocus() }
    }
    val currentSection by rememberUpdatedState(section)
    val currentMenuFocused by rememberUpdatedState(menuFocused)
    val currentProfileFocused by rememberUpdatedState(profileFocused)
    val currentContentFocused by rememberUpdatedState(contentFocused)
    DisposableEffect(link.linked) {
        if (!link.linked) {
            onRegisterDirectionHandler(null)
            onDispose { onRegisterDirectionHandler(null) }
        } else {
            onRegisterDirectionHandler { key ->
                val order = NexusSection.entries
                val index = order.indexOf(currentSection).coerceAtLeast(0)
                when (key) {
                    Key.DirectionDown -> when {
                        headerFocused -> { focusProfile(); true }
                        currentProfileFocused -> { focusMenu(); true }
                        currentContentFocused -> false
                        else -> {
                            val next = order.getOrNull(index + 1)
                            if (next != null) focusMenu(next) else focusMenu(currentSection)
                            true
                        }
                    }
                    Key.DirectionUp -> when {
                        currentContentFocused -> false
                        currentProfileFocused -> {
                            headerFocused = true
                            profileFocused = false
                            menuFocused = false
                            headerFocus?.let { runCatching { it.requestFocus() } }
                            true
                        }
                        index <= 0 -> { focusProfile(); true }
                        else -> { focusMenu(order[index - 1]); true }
                    }
                    Key.DirectionRight -> when {
                        currentContentFocused -> false
                        else -> { focusContent(); true }
                    }
                    Key.DirectionLeft -> when {
                        currentContentFocused -> { focusMenu(); true }
                        else -> false
                    }
                    Key.Menu -> {
                        headerFocused = true
                        profileFocused = false
                        menuFocused = false
                        contentFocused = false
                        true
                    }
                    else -> false
                }
            }
            onDispose { onRegisterDirectionHandler(null) }
        }
    }
    LaunchedEffect(link.linked) {
        if (!link.linked) return@LaunchedEffect
        kotlinx.coroutines.delay(80)
        focusMenu(NexusSection.FRIENDS)
    }

    if (compact) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NexusProfileCard(
                accent = accent,
                name = profileName,
                handle = handle,
                avatarUrl = me?.avatarUrl ?: card?.avatarUrl,
                score = score,
                raPoints = ra,
                founder = founder,
                device = device,
                synced = link.linked,
                compact = true,
                focus = profileFocus,
                onFocused = { profileFocused = it; if (it) { menuFocused = false; contentFocused = false } },
                onOpenGamerCard = onOpenGamerCard,
            )
            NexusNav(
                accent = accent,
                section = section,
                online = online,
                unread = unread,
                rank = friendsRank,
                firstFocus = firstFocus,
                menuFocus = menuFocus,
                contentFocus = contentFocus,
                compact = true,
                onSelect = { section = it },
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onFocusChanged {
                        contentFocused = it.hasFocus
                        if (it.hasFocus) {
                            menuFocused = false
                            profileFocused = false
                            headerFocused = false
                        }
                        onContentFocusChanged(it.hasFocus)
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.DirectionLeft || event.key == Key.ButtonB)
                        ) {
                            onContentFocusChanged(false)
                            runCatching { (menuFocus[section] ?: firstFocus).requestFocus() }
                            true
                        } else false
                    }
            ) {
                NexusRightPane(
                    accent = accent,
                    section = section,
                    social = social,
                    friendsState = friendsState,
                    compact = true,
                    contentFocus = contentFocus,
                    onSection = { section = it },
                    onOpenFriendCard = onOpenFriendCard,
                    onRefresh = { scope.launch { Ochq.refreshSocial(context) } },
                )
            }
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(Modifier.weight(0.32f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                NexusProfileCard(
                    accent = accent,
                    name = profileName,
                    handle = handle,
                    avatarUrl = me?.avatarUrl ?: card?.avatarUrl,
                    score = score,
                    raPoints = ra,
                    founder = founder,
                    device = device,
                    synced = link.linked,
                    compact = false,
                    focus = profileFocus,
                    onFocused = { profileFocused = it; if (it) { menuFocused = false; contentFocused = false } },
                    onOpenGamerCard = onOpenGamerCard,
                )
                NexusNav(
                    accent = accent,
                    section = section,
                    online = online,
                    unread = unread,
                    rank = friendsRank,
                    firstFocus = firstFocus,
                    menuFocus = menuFocus,
                    contentFocus = contentFocus,
                    compact = false,
                    onSelect = { section = it },
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                Modifier
                    .weight(0.68f)
                    .fillMaxHeight()
                    .onFocusChanged {
                        contentFocused = it.hasFocus
                        if (it.hasFocus) {
                            menuFocused = false
                            profileFocused = false
                            headerFocused = false
                        }
                        onContentFocusChanged(it.hasFocus)
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.DirectionLeft || event.key == Key.ButtonB)
                        ) {
                            onContentFocusChanged(false)
                            runCatching { (menuFocus[section] ?: firstFocus).requestFocus() }
                            true
                        } else false
                    }
            ) {
                NexusRightPane(
                    accent = accent,
                    section = section,
                    social = social,
                    friendsState = friendsState,
                    compact = false,
                    contentFocus = contentFocus,
                    onSection = { section = it },
                    onOpenFriendCard = onOpenFriendCard,
                    onRefresh = { scope.launch { Ochq.refreshSocial(context) } },
                )
            }
        }
    }
}

@Composable
private fun NexusSignedOut(
    accent: Color,
    needsRelink: Boolean,
    firstFocus: FocusRequester,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NexusLogo(tint = accent, size = 56.dp)
        Spacer(Modifier.height(16.dp))
        Text("Sign in to Nexus", style = riftTitle(SocialType.title, 700, Cc.Ink))
        Spacer(Modifier.height(8.dp))
        Text(
            if (needsRelink) "The saved sign-in expired. Open Settings, Accounts, Nexus to sign in again."
            else "Sign in to see friends, messages, clips, and leaderboards.",
            style = sans(SocialType.body, 600, Cc.Muted),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Open Accounts",
            style = sans(SocialType.body, 800, Color.White),
            modifier = Modifier
                .focusRequester(firstFocus)
                .clip(RoundedCornerShape(14.dp))
                .background(accent)
                .ccClick {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .putExtra(MainActivity.EXTRA_OPEN_ACCOUNTS, true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    )
                    onOpenSettings()
                }
                .padding(horizontal = 18.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun NexusProfileCard(
    accent: Color,
    name: String,
    handle: String,
    avatarUrl: String?,
    score: Int,
    raPoints: Int,
    founder: Boolean,
    device: String,
    synced: Boolean,
    compact: Boolean,
    focus: FocusRequester? = null,
    onFocused: (Boolean) -> Unit = {},
    onOpenGamerCard: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(ProfileBg)
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f), Color.Transparent),
                        start = OffsetZero,
                        end = Offset(size.width * 0.75f, size.height),
                    ),
                )
            }
            .padding(if (compact) 16.dp else 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            NexusAvatar(name = name, url = avatarUrl, accent = accent, size = if (compact) SocialType.avatar else SocialType.avatarLarge, hero = true)
            Column(Modifier.weight(1f)) {
                Text(name, style = riftTitle(SocialType.name, 700, Cc.Ink, 1.05f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text(handle, style = sans(SocialType.body, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (synced) Cc.Ok else Cc.Faint))
                    Text(if (synced) "Nexus Synced" else "Not linked", style = sans(SocialType.body, 600, SoftInk))
                }
            }
        }
        Spacer(Modifier.height(if (compact) 14.dp else 22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Rift Score", "%,d".format(score), "RP", accent, Modifier.weight(1f))
            StatTile("RetroAchievements", "$raPoints", "pts", accent, Modifier.weight(1f))
        }
        val badges = buildList {
            if (founder) add("Founder" to true)
            if (device.isNotBlank()) add(device to false)
        }
        if (badges.isNotEmpty()) {
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            BadgeRow(badges = badges, accent = accent)
        }
        Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
                .onFocusChanged { onFocused(it.isFocused) }
                .ccClick { onOpenGamerCard() }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Open my Gamer Card", style = sans(SocialType.body, 700, Cc.Ink), modifier = Modifier.weight(1f))
            Icon(NexusHubIcons.Chevron, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeRow(badges: List<Pair<String, Boolean>>, accent: Color) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        badges.forEach { (label, gold) ->
            Text(
                label,
                style = sans(SocialType.secondary, 700, if (gold) Gold else accent.copy(alpha = 0.92f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (gold) Gold.copy(alpha = 0.08f) else accent.copy(alpha = 0.08f))
                    .border(1.dp, if (gold) Gold.copy(alpha = 0.55f) else accent.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val OffsetZero = androidx.compose.ui.geometry.Offset.Zero

@Composable
private fun StatTile(label: String, value: String, unit: String, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xB8121116))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(label, style = sans(SocialType.secondary, 700, Cc.Muted))
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = riftTitle(SocialType.title, 700, Cc.Ink))
            Spacer(Modifier.width(3.dp))
            Text(unit, style = sans(SocialType.body, 600, SoftInk), modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun NexusNav(
    accent: Color,
    section: NexusSection,
    online: Int,
    unread: Int,
    rank: String?,
    firstFocus: FocusRequester,
    menuFocus: Map<NexusSection, FocusRequester>,
    contentFocus: FocusRequester,
    compact: Boolean,
    onSelect: (NexusSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val order = NexusSection.entries
    fun move(from: NexusSection, delta: Int): Boolean {
        val next = order.getOrNull(order.indexOf(from) + delta) ?: return false
        onSelect(next)
        runCatching { menuFocus.getValue(next).requestFocus() }
        return true
    }
    Column(
        modifier
            .fillMaxWidth()
            .then(if (compact) Modifier else Modifier.fillMaxHeight())
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("NEXUS", style = mono(SocialType.secondary, 600, Cc.Faint, 0.14f), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        NavRow("Friends", section == NexusSection.FRIENDS, accent, menuFocus.getValue(NexusSection.FRIENDS), trailing = if (online > 0) "$online online" else null, compact = compact, fill = !compact, onMove = { move(NexusSection.FRIENDS, it) }, onEnter = { runCatching { contentFocus.requestFocus() } }) { onSelect(NexusSection.FRIENDS) }
        NavRow("Feed", section == NexusSection.FEED, accent, menuFocus.getValue(NexusSection.FEED), compact = compact, fill = !compact, onMove = { move(NexusSection.FEED, it) }, onEnter = { runCatching { contentFocus.requestFocus() } }) { onSelect(NexusSection.FEED) }
        NavRow("Messages", section == NexusSection.MESSAGES, accent, menuFocus.getValue(NexusSection.MESSAGES), badge = unread.takeIf { it > 0 }, compact = compact, fill = !compact, onMove = { move(NexusSection.MESSAGES, it) }, onEnter = { runCatching { contentFocus.requestFocus() } }) { onSelect(NexusSection.MESSAGES) }
        NavRow("Clips", section == NexusSection.CLIPS, accent, menuFocus.getValue(NexusSection.CLIPS), compact = compact, fill = !compact, onMove = { move(NexusSection.CLIPS, it) }, onEnter = { runCatching { contentFocus.requestFocus() } }) { onSelect(NexusSection.CLIPS) }
        NavRow("Leaderboards", section == NexusSection.BOARDS, accent, menuFocus.getValue(NexusSection.BOARDS), trailing = rank, compact = compact, fill = !compact, onMove = { move(NexusSection.BOARDS, it) }, onEnter = { runCatching { contentFocus.requestFocus() } }) { onSelect(NexusSection.BOARDS) }
    }
}

@Composable
private fun ColumnScope.NavRow(
    label: String,
    selected: Boolean,
    accent: Color,
    focus: FocusRequester? = null,
    trailing: String? = null,
    badge: Int? = null,
    compact: Boolean = false,
    fill: Boolean = false,
    onMove: (Int) -> Boolean = { false },
    onEnter: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (fill) Modifier.weight(1f) else Modifier.height(if (compact) SocialType.rowMin else SocialType.dp(36f)))
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)) else Modifier)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> onMove(1)
                    Key.DirectionUp -> onMove(-1)
                    Key.DirectionRight -> { onEnter(); true }
                    else -> false
                }
            }
            .ccClick { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(SocialType.avatar)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) accent else Cc.Card2),
            contentAlignment = Alignment.Center,
        ) {
            if (label == "Friends") NexusLogo(tint = if (selected) Color.White else accent, size = SocialType.icon)
            else Icon(
                when (label) {
                    "Feed" -> NexusHubIcons.Feed
                    "Messages" -> NexusHubIcons.Messages
                    "Clips" -> NexusHubIcons.Clips
                    else -> NexusHubIcons.Trophy
                },
                contentDescription = null,
                tint = if (selected) Color.White else accent,
                modifier = Modifier.size(SocialType.icon),
            )
        }
        Text(label, style = sans(SocialType.body, 700, if (selected) Color.White else SoftInk), modifier = Modifier.weight(1f))
        if (badge != null) {
            Box(
                Modifier.height(24.dp).clip(RoundedCornerShape(99.dp)).background(accent).padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) { Text("$badge", style = mono(SocialType.secondary, 600, Color.White)) }
        }
        if (!trailing.isNullOrBlank()) Text(trailing, style = sans(SocialType.secondary, 600, Cc.Muted))
        Icon(NexusHubIcons.Chevron, contentDescription = null, tint = Cc.Faint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun NexusRightPane(
    accent: Color,
    section: NexusSection,
    social: Ochq.SocialState,
    friendsState: Ochq.FriendsState,
    compact: Boolean,
    contentFocus: FocusRequester,
    onSection: (NexusSection) -> Unit,
    onOpenFriendCard: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    when {
        social.loading && social.me == null && social.friends.isEmpty() -> StatusCard("Loading Nexus", accent, loading = true, focus = contentFocus)
        social.error != null && social.me == null -> StatusCard(social.error ?: "Could not load Nexus", accent, action = "Retry", onAction = onRefresh, focus = contentFocus)
        section == NexusSection.FRIENDS -> FriendsHome(accent, social, friendsState, compact, contentFocus, onSection, onOpenFriendCard, onRefresh)
        section == NexusSection.FEED -> FeedPane(accent, social, contentFocus, onRefresh)
        section == NexusSection.MESSAGES -> MessagesPane(accent, social, contentFocus)
        section == NexusSection.CLIPS -> ClipsPane(accent, social, contentFocus, onRefresh)
        else -> BoardsPane(accent, social, contentFocus)
    }
}

@Composable
private fun StatusCard(text: String, accent: Color, loading: Boolean = false, action: String? = null, focus: FocusRequester? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            style = sans(SocialType.body, 700, Cc.Muted),
            modifier = if (action == null && focus != null) Modifier.focusRequester(focus).ccClick { } else Modifier,
        )
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            Text(action, style = sans(SocialType.body, 800, Color.White), modifier = Modifier.then(if (focus != null) Modifier.focusRequester(focus) else Modifier).clip(RoundedCornerShape(10.dp)).background(accent).ccClick(onClick = onAction).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun FriendsHome(
    accent: Color,
    social: Ochq.SocialState,
    friendsState: Ochq.FriendsState,
    compact: Boolean,
    contentFocus: FocusRequester,
    onSection: (NexusSection) -> Unit,
    onOpenFriendCard: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val rank = friendsRankLabel(social.me, social.friends)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniStat("${social.onlineFriends}", "Friends online now", accent, NexusHubIcons.Star, Modifier.weight(1f))
            MiniStat("${social.unreadTotal}", "Unread messages", accent, NexusHubIcons.Messages, Modifier.weight(1f))
            MiniStat(rank ?: "None", "Rift Score rank, friends", accent, NexusHubIcons.Trophy, Modifier.weight(1f))
        }
        if (compact) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FriendsCard(accent, social, friendsState, contentFocus, onOpenFriendCard, onRefresh, Modifier.weight(1f))
                ActivityCard(accent, social, onSection, Modifier.weight(1f))
            }
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                FriendsCard(accent, social, friendsState, contentFocus, onOpenFriendCard, onRefresh, Modifier.weight(1.08f).fillMaxHeight())
                ActivityCard(accent, social, onSection, Modifier.weight(0.92f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String, accent: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column {
            Text(value, style = riftTitle(SocialType.body, 700, Cc.Ink, 1.1f), maxLines = 1)
            Text(label, style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FriendsCard(
    accent: Color,
    social: Ochq.SocialState,
    friendsState: Ochq.FriendsState,
    contentFocus: FocusRequester,
    onOpenFriendCard: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Ochq.SearchUser>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<Ochq.SocialPerson?>(null) }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList(); searchError = null; return@LaunchedEffect
        }
        delay(350)
        Ochq.searchUsers(context, q).fold(
            onSuccess = { results = it; searchError = null },
            onFailure = { results = emptyList(); searchError = it.message },
        )
    }
    val friends = social.friends.ifEmpty {
        friendsState.friends.map {
            Ochq.SocialPerson(
                username = it.username,
                displayName = it.displayName.ifBlank { it.username },
                avatarUrl = it.avatarUrl,
                discriminator = it.discriminator,
                handle = it.handle,
                online = it.online,
                nowPlaying = it.nowPlaying,
                lastSeenAt = it.lastSeenAt,
                founder = it.founder,
                riftScore = it.riftScore,
                playtimeMinutes = it.playtimeMinutes,
                gamesPlayed = it.gamesPlayed,
                raPoints = it.raPoints,
            )
        }
    }
    val online = friends.filter { it.online }
    val offline = friends.filter { !it.online }
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Friends", style = riftTitle(SocialType.title, 700, Cc.Ink))
            Spacer(Modifier.width(8.dp))
            Text("${friends.size} friends", style = sans(SocialType.body, 600, Cc.Muted), modifier = Modifier.weight(1f))
            Text(if (social.loading) "Refreshing" else "Refresh", style = sans(SocialType.body, 700, accent), modifier = Modifier.focusRequester(contentFocus).ccClick { onRefresh() }.padding(4.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(SocialType.input).clip(RoundedCornerShape(14.dp)).background(SearchBg).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(NexusHubIcons.Search, contentDescription = null, tint = Cc.Faint, modifier = Modifier.size(19.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(32) },
                singleLine = true,
                cursorBrush = SolidColor(accent),
                textStyle = TextStyle(color = Cc.Ink, fontSize = SocialType.body.sp),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Add friend by name or handle", style = sans(SocialType.body, 600, Cc.Faint))
                    inner()
                },
            )
        }
        if (searchError != null) Text(searchError ?: "", style = sans(SocialType.secondary, 600, Cc.Muted), modifier = Modifier.padding(top = 8.dp))
        if (actionError != null) Text(actionError ?: "", style = sans(SocialType.secondary, 600, Cc.Muted), modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(14.dp))
        LazyColumn(Modifier.weight(1f)) {
            if (query.trim().length >= 2) {
                items(results, key = { "s-${it.username}" }) { user ->
                    SearchFriendRow(user, accent) {
                        scope.launch {
                            actionError = Ochq.sendFriendRequest(context, user.username).exceptionOrNull()?.message
                            if (actionError == null) { query = ""; results = emptyList(); Ochq.refreshSocial(context) }
                        }
                    }
                }
            }
            items(friendsState.incoming, key = { "in-${it.username}" }) { item ->
                RequestBanner(item, accent, onAccept = {
                    scope.launch { actionError = Ochq.respondFriend(context, item.username, "accept").exceptionOrNull()?.message; Ochq.refreshSocial(context) }
                }, onDecline = {
                    scope.launch { actionError = Ochq.respondFriend(context, item.username, "decline").exceptionOrNull()?.message; Ochq.refreshSocial(context) }
                })
            }
            if (online.isNotEmpty()) {
                item { Text("ONLINE", style = mono(SocialType.secondary, 600, accent, 0.13f), modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)) }
                itemsIndexed(online, key = { _, f -> "on-${f.username}" }) { index, friend ->
                    FriendLine(friend, accent, showDivider = index > 0, onOpen = { onOpenFriendCard(friend.username) }, onMenu = { menu = friend })
                }
            }
            if (offline.isNotEmpty()) {
                item { Text("OFFLINE", style = mono(SocialType.secondary, 600, accent, 0.13f), modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)) }
                itemsIndexed(offline, key = { _, f -> "off-${f.username}" }) { index, friend ->
                    FriendLine(friend, accent, showDivider = index > 0, onOpen = { onOpenFriendCard(friend.username) }, onMenu = { menu = friend })
                }
            }
            if (friends.isEmpty() && friendsState.incoming.isEmpty() && query.trim().length < 2 && !social.loading) {
                item { Text("No Nexus friends yet. Add someone by name or handle.", style = sans(SocialType.body, 600, Cc.Muted), modifier = Modifier.padding(top = 8.dp)) }
            }
        }
    }
    menu?.let { friend ->
        YContextMenu(
            title = friend.displayName.ifBlank { friend.username },
            rows = listOf(
                YMenuRow(label = "Open Gamer Card", icon = Icons.Filled.Person, onClick = { onOpenFriendCard(friend.username) }),
                YMenuRow(label = "Remove friend", icon = Icons.Filled.Delete, onClick = {
                    scope.launch { Ochq.respondFriend(context, friend.username, "remove"); Ochq.refreshSocial(context) }
                }),
                YMenuRow(label = "Block", icon = Icons.Filled.Close, onClick = {
                    scope.launch { Ochq.respondFriend(context, friend.username, "block"); Ochq.refreshSocial(context) }
                }),
            ),
            onDismiss = { menu = null },
        )
    }
}

@Composable
private fun SearchFriendRow(user: Ochq.SearchUser, accent: Color, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        NexusAvatar(user.displayName, user.avatarUrl, accent, 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(user.displayName, style = sans(SocialType.body, 800, Cc.Ink), maxLines = 1)
            Text(user.handleLabel(), style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1)
        }
        val canSend = user.relationship == "none" || user.relationship.isBlank()
        Text(
            if (canSend) "Send request" else user.relationship.replaceFirstChar { it.uppercase() },
            style = sans(SocialType.secondary, 800, if (canSend) Color.White else Cc.Muted),
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (canSend) accent else Color.White.copy(alpha = 0.06f)).then(if (canSend) Modifier.ccClick(onClick = onSend) else Modifier).padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun RequestBanner(item: Ochq.FriendLite, accent: Color, onAccept: () -> Unit, onDecline: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.08f)).border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NexusAvatar(item.displayName, item.avatarUrl, accent, 38.dp)
        Text("${item.handleLabel()} sent you a friend request", style = sans(SocialType.body, 600, Cc.Ink), modifier = Modifier.weight(1f), maxLines = 2)
        Text("Accept", style = sans(SocialType.secondary, 800, Color.White), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent).ccClick(onClick = onAccept).padding(horizontal = 13.dp, vertical = 7.dp))
        Text("Decline", style = sans(SocialType.secondary, 800, SoftInk), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.06f)).ccClick(onClick = onDecline).padding(horizontal = 13.dp, vertical = 7.dp))
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun FriendLine(friend: Ochq.SocialPerson, accent: Color, showDivider: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    val subtitle = when {
        friend.nowPlaying != null -> "Playing ${friend.nowPlaying.title}"
        friend.online -> "Online"
        else -> lastSeenLabel(friend.lastSeenAt)
    }
    Column {
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.05f)))
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = onMenu).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box {
                NexusAvatar(friend.displayName, friend.avatarUrl, accent, SocialType.avatar)
                Box(Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape).background(if (friend.online) Cc.Ok else Color(0xFF5B5768)).border(3.dp, CardBg, CircleShape))
            }
            Column(Modifier.weight(1f)) {
                Row {
                    Text(friend.displayName.ifBlank { friend.username }, style = sans(SocialType.body, 800, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val disc = friend.discriminator ?: friend.handle?.substringAfter('#', "")
                    if (!disc.isNullOrBlank()) Text("#$disc", style = sans(SocialType.secondary, 600, Cc.Faint), modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                }
                Text(subtitle, style = sans(SocialType.body, 600, if (friend.nowPlaying != null) PlayGreen else Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("···", style = sans(SocialType.body, 700, Cc.Faint), modifier = Modifier.ccClick(onClick = onMenu).padding(horizontal = 6.dp))
        }
    }
}

@Composable
private fun ActivityCard(accent: Color, social: Ochq.SocialState, onSection: (NexusSection) -> Unit, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Activity", style = riftTitle(SocialType.title, 700, Cc.Ink), modifier = Modifier.weight(1f))
                Text("See feed", style = sans(SocialType.body, 700, accent), modifier = Modifier.ccClick { onSection(NexusSection.FEED) })
            }
            Spacer(Modifier.height(8.dp))
            val events = social.feed
            if (events.isEmpty()) {
                Text("No recent activity from you or your friends.", style = sans(SocialType.body, 600, Cc.Muted), modifier = Modifier.padding(vertical = 12.dp))
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(events, key = { it.id }) { event ->
                        FeedLine(event, accent, large = true)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).fillMaxWidth()) {
            Text("RECENT CLIPS", style = mono(SocialType.secondary, 600, accent, 0.13f))
            Spacer(Modifier.height(8.dp))
            val clips = social.clips
            if (clips.isEmpty()) {
                Text("No clips shared yet.", style = sans(SocialType.body, 600, Cc.Muted))
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(clips, key = { it.id }) { clip ->
                        ClipTile(clip, accent, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPane(accent: Color, social: Ochq.SocialState, contentFocus: FocusRequester, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Feed", style = riftTitle(SocialType.body, 700, Cc.Ink), modifier = Modifier.weight(1f))
            Text("Refresh", style = sans(SocialType.body, 700, accent), modifier = Modifier.focusRequester(contentFocus).ccClick { onRefresh() })
        }
        Spacer(Modifier.height(12.dp))
        if (social.feed.isEmpty()) Text("No activity yet. Playing a game or sharing a recent session will show up here.", style = sans(SocialType.body, 600, Cc.Muted))
        else LazyColumn {
            items(social.feed, key = { it.id }) { event ->
                FeedLine(event, accent)
                Row(Modifier.padding(start = 58.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (event.liked) "Liked ${event.likes}" else "Like ${event.likes}", style = sans(SocialType.secondary, 700, accent), modifier = Modifier.ccClick {
                        scope.launch { Ochq.likeFeedEvent(context, event.id) }
                    })
                }
            }
        }
    }
}

@Composable
private fun FeedLine(event: Ochq.FeedEvent, accent: Color, large: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = if (large) 16.dp else 14.dp, horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        NexusAvatar(event.displayName, event.avatarUrl, accent, SocialType.avatar)
        Column(Modifier.weight(1f)) {
            Text("${event.displayName} ${event.text}", style = sans(if (large) 18f else 15.5f, 600, SoftInk), maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(event.type.replaceFirstChar { it.uppercase() }, style = sans(if (large) 14.5f else 12.5f, 600, accent))
                Text(agoLabel(event.at), style = sans(if (large) 14.5f else 12.5f, 600, Cc.Faint))
            }
        }
    }
}

@Composable
private fun MessagesPane(accent: Color, social: Ochq.SocialState, contentFocus: FocusRequester) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Ochq.MessageThread?>(null) }
    var messages by remember { mutableStateOf<List<Ochq.SocialMessage>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    val thread = open
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)).padding(20.dp)) {
        if (thread == null) {
            Text("Messages", style = riftTitle(SocialType.title, 700, Cc.Ink), modifier = Modifier.focusRequester(contentFocus).ccClick { })
            Spacer(Modifier.height(12.dp))
            if (social.threads.isEmpty()) Text("No conversations yet. Message an accepted friend.", style = sans(SocialType.body, 600, Cc.Muted))
            LazyColumn {
                items(social.threads, key = { it.username }) { item ->
                    Row(Modifier.fillMaxWidth().ccClick {
                        open = item
                        loading = true
                        error = null
                        scope.launch {
                            Ochq.fetchMessages(context, item.handle ?: item.username).fold(
                                onSuccess = { messages = it.second; loading = false; Ochq.refreshSocial(context) },
                                onFailure = { error = it.message; loading = false },
                            )
                        }
                    }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        NexusAvatar(item.displayName, item.avatarUrl, accent, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.displayName, style = sans(SocialType.body, 800, Cc.Ink))
                            Text(item.lastText ?: "No messages yet", style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (item.unread > 0) Text("${item.unread}", style = mono(SocialType.secondary, 700, Color.White), modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(accent).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Back", style = sans(SocialType.body, 700, accent), modifier = Modifier.ccClick { open = null; messages = emptyList() })
                Spacer(Modifier.width(12.dp))
                Text(thread.displayName, style = riftTitle(SocialType.body, 700, Cc.Ink), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            if (loading) CircularProgressIndicator(color = accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            if (error != null) Text(error ?: "", style = sans(SocialType.secondary, 600, Cc.Muted))
            LazyColumn(Modifier.weight(1f)) {
                items(messages, key = { it.id.ifBlank { it.at + it.text } }) { msg ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start) {
                        Column(
                            Modifier.clip(RoundedCornerShape(14.dp)).background(if (msg.mine) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f)).padding(10.dp),
                        ) {
                            Text(msg.text, style = sans(SocialType.body, 600, Cc.Ink))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(agoLabel(msg.at), style = sans(SocialType.secondary, 600, Cc.Faint))
                                if (!msg.mine) Text("Report", style = sans(SocialType.secondary, 700, accent), modifier = Modifier.ccClick {
                                    scope.launch { Ochq.reportSocial(context, "message", msg.id) }
                                })
                                if (msg.mine) Text("Delete", style = sans(SocialType.secondary, 700, accent), modifier = Modifier.ccClick {
                                    scope.launch {
                                        Ochq.deleteMessage(context, thread.handle ?: thread.username, msg.id)
                                        Ochq.fetchMessages(context, thread.handle ?: thread.username).onSuccess { messages = it.second }
                                    }
                                })
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(1000) },
                    textStyle = TextStyle(color = Cc.Ink, fontSize = SocialType.body.sp),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(SearchBg).padding(12.dp),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) Text("Write a message", style = sans(SocialType.body, 600, Cc.Faint))
                        inner()
                    },
                )
                Spacer(Modifier.width(10.dp))
                Text("Send", style = sans(SocialType.body, 800, Color.White), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent).ccClick {
                    val text = draft.trim()
                    if (text.isEmpty()) return@ccClick
                    scope.launch {
                        Ochq.sendMessage(context, thread.handle ?: thread.username, text).fold(
                            onSuccess = {
                                draft = ""
                                Ochq.fetchMessages(context, thread.handle ?: thread.username).onSuccess { messages = it.second }
                            },
                            onFailure = { error = it.message },
                        )
                    }
                }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun ClipsPane(accent: Color, social: Ochq.SocialState, contentFocus: FocusRequester, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var game by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)).padding(20.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Clips", style = riftTitle(SocialType.body, 700, Cc.Ink), modifier = Modifier.weight(1f))
            Text("Refresh", style = sans(SocialType.body, 700, accent), modifier = Modifier.focusRequester(contentFocus).ccClick { onRefresh() })
        }
        Spacer(Modifier.height(12.dp))
        ClipField("Title", title, accent) { title = it }
        Spacer(Modifier.height(8.dp))
        ClipField("Game", game, accent) { game = it }
        Spacer(Modifier.height(8.dp))
        ClipField("YouTube, Instagram, Twitch or X link", url, accent) { url = it }
        Spacer(Modifier.height(8.dp))
        Text("Share clip", style = sans(SocialType.body, 800, Color.White), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent).ccClick {
            scope.launch {
                Ochq.shareClip(context, title, game, url).fold(
                    onSuccess = { title = ""; game = ""; url = ""; error = null },
                    onFailure = { error = it.message },
                )
            }
        }.padding(horizontal = 14.dp, vertical = 8.dp))
        if (error != null) Text(error ?: "", style = sans(SocialType.secondary, 600, Cc.Muted), modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        if (social.clips.isEmpty()) Text("No clips yet. Share a YouTube, Instagram, Twitch or X link.", style = sans(SocialType.body, 600, Cc.Muted))
        social.clips.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { clip ->
                    Column(Modifier.weight(1f)) {
                        ClipTile(clip, accent, Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                            if (clip.mine) Text("Delete", style = sans(SocialType.secondary, 700, accent), modifier = Modifier.ccClick { scope.launch { Ochq.deleteClip(context, clip.id) } })
                            Text("Report", style = sans(SocialType.secondary, 700, accent), modifier = Modifier.ccClick { scope.launch { Ochq.reportSocial(context, "clip", clip.id) } })
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ClipField(placeholder: String, value: String, accent: Color, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Cc.Ink, fontSize = SocialType.body.sp),
        cursorBrush = SolidColor(accent),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SearchBg).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).padding(12.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(placeholder, style = sans(SocialType.body, 600, Cc.Faint))
            inner()
        },
    )
}

@Composable
private fun ClipTile(clip: Ochq.SocialClip, accent: Color, modifier: Modifier) {
    val context = LocalContext.current
    val thumb = clip.youtubeId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp)).background(SearchBg).ccClick {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clip.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
    ) {
        Box(Modifier.fillMaxWidth().height(SocialType.dp(72f)).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), Color(0xFF1D1A2A)))), contentAlignment = Alignment.Center) {
            if (thumb != null) RemoteThumb(thumb)
            Text("▶", style = sans(SocialType.body, 800, Color.White))
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(clip.title.ifBlank { "Clip" }, style = sans(SocialType.body, 800, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(clip.username.takeIf { it.isNotBlank() }, clip.game.takeIf { it.isNotBlank() }, clip.host.takeIf { it.isNotBlank() }).joinToString(" · "), style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BoardsPane(accent: Color, social: Ochq.SocialState, contentFocus: FocusRequester) {
    var scopeFriends by remember { mutableStateOf(true) }
    var metric by remember { mutableStateOf("score") }
    val people = if (scopeFriends) listOfNotNull(social.me) + social.friends else social.global
    val ranked = people.sortedByDescending {
        when (metric) {
            "playtime" -> it.playtimeMinutes
            "games" -> it.gamesPlayed
            "ra" -> it.raPoints
            else -> it.riftScore
        }
    }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(CardBg).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)).padding(20.dp)) {
        Text("Leaderboards", style = riftTitle(SocialType.title, 700, Cc.Ink), modifier = Modifier.focusRequester(contentFocus).ccClick { })
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoardChip("Friends", scopeFriends, accent) { scopeFriends = true }
            BoardChip("Global", !scopeFriends, accent) { scopeFriends = false }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoardChip("Rift Score", metric == "score", accent) { metric = "score" }
            BoardChip("Playtime", metric == "playtime", accent) { metric = "playtime" }
            BoardChip("Games", metric == "games", accent) { metric = "games" }
            BoardChip("Achievements", metric == "ra", accent) { metric = "ra" }
        }
        Spacer(Modifier.height(12.dp))
        if (ranked.isEmpty()) Text(if (scopeFriends) "Add friends to fill this board." else "The public directory is empty right now.", style = sans(SocialType.body, 600, Cc.Muted))
        LazyColumn {
            itemsIndexed(ranked, key = { _, p -> p.username }) { index, person ->
                val value = when (metric) {
                    "playtime" -> "${person.playtimeMinutes} min"
                    "games" -> "${person.gamesPlayed}"
                    "ra" -> "${person.raPoints} pts"
                    else -> "%,d RP".format(person.riftScore)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("#${index + 1}", style = mono(SocialType.body, 700, accent), modifier = Modifier.width(48.dp))
                    NexusAvatar(person.displayName, person.avatarUrl, accent, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(person.displayName, style = sans(SocialType.body, 800, Cc.Ink), maxLines = 1)
                        Text(person.handleLabel(), style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1)
                    }
                    Text(value, style = sans(SocialType.body, 800, Cc.Ink))
                }
            }
        }
    }
}

@Composable
private fun BoardChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Text(
        label,
        style = sans(SocialType.secondary, 700, if (selected) Color.White else SoftInk),
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (selected) accent else Color.White.copy(alpha = 0.06f)).ccClick(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
fun NexusAvatar(name: String, url: String?, accent: Color, size: Dp, hero: Boolean = false) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            RemoteImageCache.bitmap(context, url, 184)?.asImageBitmap()
        }
    }
    Box(
        Modifier.size(size).clip(CircleShape).then(
            if (hero) Modifier.background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.72f))), CircleShape)
            else Modifier.background(avatarColor(name), CircleShape)
        ).then(
            if (hero) Modifier.border(3.dp, accent.copy(alpha = 0.55f), CircleShape) else Modifier
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(name.firstOrNull()?.uppercase() ?: "?", style = riftTitle(size.value * 0.38f, 700, Color.White))
        }
    }
}

@Composable
private fun RemoteThumb(url: String) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) { RemoteImageCache.bitmap(context, url, 320)?.asImageBitmap() }
    }
    if (bitmap != null) Image(bitmap = bitmap!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
}

private fun avatarColor(name: String): Color {
    val palette = listOf(Color(0xFF7A4A6B), Color(0xFF3F6A5A), Color(0xFF3D5278), Color(0xFF6B4A3A), Color(0xFF4B4A6B), Color(0xFF5A4A7A))
    return palette[(name.hashCode().ushr(1)) % palette.size]
}

private fun friendsRankLabel(me: Ochq.SocialPerson?, friends: List<Ochq.SocialPerson>): String? {
    if (me == null) return null
    val ranked = (listOf(me) + friends).sortedByDescending { it.riftScore }
    val index = ranked.indexOfFirst { it.username.equals(me.username, true) }
    return if (index >= 0) "#${index + 1}" else null
}

private fun agoLabel(iso: String): String {
    val t = runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull() ?: return ""
    val minutes = ((System.currentTimeMillis() - t) / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        minutes < 60 * 48 -> "Yesterday"
        else -> "${minutes / (60 * 24)}d ago"
    }
}

private fun lastSeenLabel(iso: String): String {
    val ago = agoLabel(iso)
    return if (ago.isBlank()) "Offline" else "Last seen $ago"
}
