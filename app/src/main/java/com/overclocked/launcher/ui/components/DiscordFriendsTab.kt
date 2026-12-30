package com.overclocked.launcher.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Kicker
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.ccFocus
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.DiscordActivity
import com.overclocked.launcher.data.DiscordAppLinks
import com.overclocked.launcher.data.DiscordCallPhase
import com.overclocked.launcher.data.DiscordCalls
import com.overclocked.launcher.data.DiscordFriend
import com.overclocked.launcher.data.DiscordInvites
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordMessage
import com.overclocked.launcher.data.DiscordStatus
import com.overclocked.launcher.data.RemoteImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.overclocked.launcher.ui.theme.themedOverlayCard
import com.overclocked.launcher.ui.theme.tileCardColor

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
    // v0.4.5/B57: "Reset Discord" — wipes Rift's saved Discord
    // state (tokens, linked account, in-flight PKCE values) and
    // returns the tab to NotLinked. Shown in the NotLinked /
    // Linked / Error states so a stuck link can be cleared
    // without being linked; the tab asks for confirmation first.
    onResetDiscord: () -> Unit = {},
    // v0.4.5/B50: the panel's first-focus requester — attached to
    // the first friend row so the stick/D-pad starts IN the list
    // (same pattern as NotificationsPanel and the Steam tab).
    // B59: each tab now has its OWN requester (SocialPanel owns
    // one per tab plus one for the panel container) — the shared
    // requester is gone, see the focus note on the friends list.
    firstRowFocus: FocusRequester? = null,
    // v0.4.5/B59: DM thread state, driven by DiscordSocial (see
    // SocialPanel). dmRecipient != null shows the thread instead
    // of the friends list; null shows the list.
    dmRecipient: DiscordFriend? = null,
    dmMessages: List<DiscordMessage> = emptyList(),
    dmLoading: Boolean = false,
    dmError: String? = null,
    dmSending: Boolean = false,
    /** True only for an SDK link — a lite link can't message. */
    isSdkLinked: Boolean = false,
    /**
     * B61: true only when the stored SDK session carries the
     * communication scopes (`sdk.social_layer`). An SDK link
     * from before B61 is presence-only — the thread shows the
     * re-link card instead of a send box that would fail.
     */
    messagingReady: Boolean = false,
    onOpenDm: (DiscordFriend) -> Unit = {},
    onCloseDm: () -> Unit = {},
    onSendDmMessage: (String) -> Unit = {},
    /** B61: one-tap Reset + Link for a presence-only session. */
    onRelinkDiscord: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // B57: two-tap confirm for "Reset Discord" — first tap arms
    // the confirm card, second tap wipes. Local-only: clears
    // Rift's saved Discord login/tokens, not the Discord account.
    var resetArmed by remember { mutableStateOf(false) }
    // B59: focus is pulled to the first row once per tab entry
    // (see the onPlaced note on the friends list); refreshes keep
    // the user's place in the list. Resets when the tab leaves
    // composition (tab switch), so re-entering re-places focus.
    var listFocused by remember { mutableStateOf(false) }
    // B59: friend context menu — the friend it is open for, and
    // the row's FocusRequester to return focus to on dismiss.
    var menuFriend by remember { mutableStateOf<DiscordFriend?>(null) }
    var menuReturnFocus by remember { mutableStateOf<FocusRequester?>(null) }
    // B59: return-focus after closing a DM thread — the list
    // re-composes when the thread closes, so the row is placed
    // fresh; its onPlaced consumes this userId and requests focus
    // on that row's requester (a direct requestFocus at Back-press
    // time would hit a row that isn't attached yet).
    var pendingFocusUserId by remember { mutableStateOf<String?>(null) }
    var friendQuery by remember { mutableStateOf("") }
    val context = LocalContext.current
    val callState by DiscordCalls.state.collectAsState()
    val inviteNotice by DiscordInvites.incoming.collectAsState()
    val inviteStatus by DiscordInvites.status.collectAsState()
    var pendingCallFriend by remember { mutableStateOf<DiscordFriend?>(null) }
    var pendingAnswer by remember { mutableStateOf(false) }
    var callChoiceFriend by remember { mutableStateOf<DiscordFriend?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val friend = pendingCallFriend
        pendingCallFriend = null
        if (!granted) return@rememberLauncherForActivityResult
        if (pendingAnswer) {
            pendingAnswer = false
            DiscordCalls.answer(context)
        } else if (friend != null) {
            DiscordCalls.startCall(context, friend)
        }
    }
    fun requestMicThen(answer: Boolean, friend: DiscordFriend?) {
        if (DiscordCalls.hasMicPermission(context)) {
            if (answer) DiscordCalls.answer(context) else if (friend != null) DiscordCalls.startCall(context, friend)
        } else {
            pendingAnswer = answer
            pendingCallFriend = friend
            micLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }
    fun callInDiscord(friend: DiscordFriend) {
        if (!DiscordAppLinks.openFriendForCall(context, friend)) {
            android.widget.Toast.makeText(context, "Couldn't open Discord", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    // B63: focus retry — the first row's onPlaced (below) is the
    // fast path, but it can fire BEFORE the dialog window attaches:
    // on a fresh panel open straight to Discord with cached friends,
    // the list lays out in the first frame, onPlaced requests focus
    // while the window has no focus yet, the request silently does
    // nothing — and the one-shot listFocused guard never retries.
    // Focus then lands on the panel container (the 50ms panelFocus
    // request), and D-pad search from a container that encloses
    // every candidate finds nothing, so the stick/D-pad feel dead.
    // Steam never hits this: its focus request is gated on the
    // friends LOAD finishing, which is always after window attach.
    // This effect re-places focus ~120ms after the tab's content
    // settles — after the window attaches and the rows are laid out
    // — on every tab entry and every list/empty transition. It
    // deliberately does NOT key on dmRecipient: a DM close must not
    // restart it (the pendingFocusUserId path owns that return), and
    // it checks dmRecipient after the delay instead. Presence
    // updates don't restart it (the keys don't change), so it never
    // yanks focus while the user is navigating the list.
    LaunchedEffect(linkState, friends.isEmpty(), isLoading) {
        kotlinx.coroutines.delay(120)
        if (dmRecipient != null) return@LaunchedEffect
        // A pending DM-return focus owns the placement — unless it
        // never lands (the row is gone), in which case fall back to
        // the first row instead of stranding focus.
        if (pendingFocusUserId != null) {
            kotlinx.coroutines.delay(250)
            // (dmRecipient cannot have changed mid-run — it is a val
            // captured at launch, so no second check is needed here.)
            if (pendingFocusUserId != null) pendingFocusUserId = null
        }
        runCatching { firstRowFocus?.requestFocus() }
    }
    // B63: the one node firstRowFocus attaches to right now — the
    // first friend row once the list is up; a stable in-tab target
    // (Refresh / Try again / Link) while the list is empty, loading
    // or in an error state, so focus is never left on the panel
    // container with nowhere to go. Only one branch renders at a
    // time, so the requester is never attached to two nodes at once.
    val entryFocusMod = if (firstRowFocus != null) Modifier.focusRequester(firstRowFocus) else Modifier
    Column(modifier.fillMaxWidth()) {
        if (resetArmed) {
            ResetConfirmCard(
                onConfirm = {
                    resetArmed = false
                    onResetDiscord()
                },
                onCancel = { resetArmed = false },
            )
            Spacer(Modifier.height(12.dp))
        }
        when (linkState) {
            is DiscordLinkState.NotConfigured -> SetupStepsCard(onOpenSetupGuide, entryFocusMod)
            is DiscordLinkState.NotLinked -> {
                LinkCard(onLinkDiscord, entryFocusMod)
                Spacer(Modifier.height(12.dp))
                ResetLink { resetArmed = true }
            }
            is DiscordLinkState.Error -> {
                Text("Discord couldn't load", style = riftTitle(SocialType.body, 800))
                Spacer(Modifier.height(4.dp))
                Text(linkState.message, style = sans(SocialType.secondary, 600, Cc.Muted))
                Spacer(Modifier.height(16.dp))
                AccentButton("Try again", entryFocusMod, onRefresh)
                Spacer(Modifier.height(12.dp))
                ResetLink { resetArmed = true }
            }
            is DiscordLinkState.Linked -> {
                DiscordCallAndInviteBars(
                    callState = callState,
                    inviteTitle = inviteNotice?.title,
                    inviteNote = inviteNotice?.note,
                    inviteStatus = inviteStatus,
                    onAnswer = { requestMicThen(answer = true, friend = null) },
                    onDecline = { DiscordCalls.decline() },
                    onHangUp = { DiscordCalls.hangUp() },
                    onMute = { DiscordCalls.toggleMute() },
                    onAcceptInvite = { DiscordInvites.acceptIncoming(context) },
                    onDismissInvite = { DiscordInvites.dismissIncoming() },
                )
                // B59: an open DM thread replaces the friends list
                // in the panel (no separate screen). Back — the
                // thread's ‹ Back, or B / Back at the panel level
                // (SocialPanel backs out of the thread first) —
                // returns to the list with focus on the row it came
                // from (pendingFocusUserId, consumed by that row's
                // onPlaced when the list re-composes).
                val threadFriend = dmRecipient
                if (threadFriend != null) {
                    key(threadFriend.userId) {
                        DmThread(
                            friend = threadFriend,
                            messages = dmMessages,
                            loading = dmLoading,
                            error = dmError,
                            sending = dmSending,
                            sdkLinked = isSdkLinked,
                            messagingReady = messagingReady,
                            onBack = {
                                pendingFocusUserId = threadFriend.userId
                                onCloseDm()
                            },
                            onSend = onSendDmMessage,
                            onResetDiscord = { resetArmed = true },
                            onRelinkDiscord = onRelinkDiscord,
                            onCall = { callChoiceFriend = threadFriend },
                        )
                    }
                } else {
                    val onlineCount = friends.count { it.status.isOnline }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(linkState.username, style = riftTitle(SocialType.title, 700, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$onlineCount online", style = sans(SocialType.secondary, 600, Cc.Muted))
                        }
                        // B63: while the list is still loading there is
                        // no row to focus and the header shows
                        // "Refreshing…" (not a target) — the Reset link
                        // is the in-tab target until the load resolves
                        // (the retry effect above places focus on it,
                        // then on the first row / EmptyCard Refresh).
                        Text(
                            "Reset Discord",
                            style = sans(SocialType.body, 700, Cc.Bad),
                            modifier = (if (friends.isEmpty() && isLoading) entryFocusMod else Modifier)
                                .ccClick(10.dp, onClick = { resetArmed = true })
                                .padding(horizontal = SocialType.buttonPadH, vertical = SocialType.buttonPadV),
                        )
                        if (isLoading) {
                            Text("Refreshing", style = sans(SocialType.body, 700, Cc.Muted), modifier = Modifier.padding(start = 12.dp))
                        } else {
                            Text(
                                "Refresh", style = sans(SocialType.body, 700, Cc.Bad),
                                modifier = Modifier.ccClick(10.dp, onClick = onRefresh).padding(horizontal = SocialType.buttonPadH, vertical = SocialType.buttonPadV),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(SocialType.input)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Cc.Card)
                            .border(1.dp, Cc.Line, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = friendQuery,
                            onValueChange = { friendQuery = it },
                            singleLine = true,
                            textStyle = sans(SocialType.body, 600, Cc.Ink),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (friendQuery.isEmpty()) Text("Search friends", style = sans(SocialType.body, 600, Cc.Faint))
                                inner()
                            },
                        )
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
                            EmptyCard(onRefresh, entryFocusMod)
                        }
                        else -> {
                            // B59 — focus placement, fixed: the old
                            // LaunchedEffect(friends.isNotEmpty())
                            // fired during composition, BEFORE the
                            // LazyColumn's items were composed/laid
                            // out (lazy items subcompose during
                            // measure), so requestFocus() hit a
                            // requester that wasn't attached to a
                            // row yet and did nothing — and the
                            // one-shot listFocused guard never
                            // retried. Steam only worked because
                            // focus rested on the panel container
                            // from panel-open and D-pad search
                            // started there; on R1 to Discord the
                            // focused Steam row left composition
                            // and focus was lost entirely, so the
                            // stick/D-pad moved nothing. Now the
                            // first row requests focus from its own
                            // onPlaced — after layout, when its
                            // requester is attached — and the guard
                            // resets on tab re-entry, so switching
                            // tabs re-places focus. Each row also
                            // carries its own remembered requester
                            // (the first row's IS the tab's
                            // firstRowFocus) so the menu dismiss /
                            // thread Back can return focus to the
                            // exact row it came from.
                            // B63: the onPlaced fast path has one
                            // hole left — with cached friends it
                            // fires in the first frame, BEFORE the
                            // dialog window attaches, so the request
                            // silently does nothing and the one-shot
                            // guard never retries (fresh panel open
                            // straight to Discord; Steam is immune
                            // because its request waits on the
                            // friends load). The retry effect at the
                            // top of this tab covers it, and the
                            // empty/loading/error states carry the
                            // tab's firstRowFocus on their primary
                            // action, so focus always lands in-tab.
                            val visibleFriends = friends.filter {
                                friendQuery.isBlank() || it.username.contains(friendQuery, ignoreCase = true)
                            }
                            val onlineFriends = visibleFriends.filter { it.status.isOnline }
                            val offlineFriends = visibleFriends.filter { !it.status.isOnline }
                            val firstVisibleId = onlineFriends.firstOrNull()?.userId ?: offlineFriends.firstOrNull()?.userId
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (onlineFriends.isNotEmpty()) {
                                    item(span = { GridItemSpan(3) }) {
                                        Text("Online  ${onlineFriends.size}", style = sans(SocialType.body, 700, Cc.Ink), modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
                                    }
                                }
                                items(onlineFriends, key = { it.userId }) { friend ->
                                    DiscordFriendCardSlot(
                                        friend = friend,
                                        isFirstRow = friend.userId == firstVisibleId,
                                        firstRowFocus = firstRowFocus,
                                        listFocused = listFocused,
                                        pendingFocusUserId = pendingFocusUserId,
                                        onListFocused = { listFocused = true },
                                        onPendingConsumed = { pendingFocusUserId = null },
                                        onOpenMenu = { rowFr ->
                                            menuFriend = friend
                                            menuReturnFocus = rowFr
                                        },
                                    )
                                }
                                if (offlineFriends.isNotEmpty()) {
                                    item(span = { GridItemSpan(3) }) {
                                        Text("Offline  ${offlineFriends.size}", style = sans(SocialType.body, 700, Cc.Muted), modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                                    }
                                }
                                items(offlineFriends, key = { it.userId }) { friend ->
                                    DiscordFriendCardSlot(
                                        friend = friend,
                                        isFirstRow = friend.userId == firstVisibleId,
                                        firstRowFocus = firstRowFocus,
                                        listFocused = listFocused,
                                        pendingFocusUserId = pendingFocusUserId,
                                        onListFocused = { listFocused = true },
                                        onPendingConsumed = { pendingFocusUserId = null },
                                        onOpenMenu = { rowFr ->
                                            menuFriend = friend
                                            menuReturnFocus = rowFr
                                        },
                                    )
                                }
                                if (visibleFriends.isEmpty()) {
                                    item(span = { GridItemSpan(3) }) {
                                        Text("No friends match that name.", style = sans(SocialType.body, 600, Cc.Muted), modifier = Modifier.padding(top = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // B59: friend context menu — opens on row ACTIVATION (tap, or
    // D-pad center / Enter), never on mere focus, or it would pop
    // on every row pass. The house Y menu (a Dialog, so it gets its
    // own stick-as-D-pad copy from StickNav) — first row
    // auto-focused, D-pad moves through the items, B / Back
    // dismisses and focus returns to the row it came from.
    // Message opens the DM thread in the panel. Calling offers
    // Call on Rift for people using Rift, and Call in Discord for
    // a normal Discord voice call.
    // material-icons-core has no Message icon; Send is the closest.
    menuFriend?.let { friend ->
        YContextMenu(
            title = friend.username,
            rows = listOf(
                YMenuRow(
                    label = "Message",
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = { onOpenDm(friend) },
                ),
                YMenuRow(
                    label = "Call on Rift",
                    icon = Icons.Filled.Call,
                    onClick = { requestMicThen(answer = false, friend = friend) },
                ),
                YMenuRow(
                    label = "Call in Discord",
                    icon = Icons.Filled.Call,
                    onClick = { callInDiscord(friend) },
                ),
                YMenuRow(
                    label = "Invite to game",
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = { DiscordInvites.inviteFriend(friend) },
                ),
            ),
            onDismiss = {
                menuFriend = null
                // The row never left composition (the menu is a
                // separate window), so its requester is attached
                // and a direct request works here — unlike thread
                // Back, which needs the onPlaced path.
                runCatching { menuReturnFocus?.requestFocus() }
                menuReturnFocus = null
            },
        )
    }
    callChoiceFriend?.let { friend ->
        YContextMenu(
            title = friend.username,
            rows = listOf(
                YMenuRow(
                    label = "Call on Rift",
                    icon = Icons.Filled.Call,
                    onClick = { requestMicThen(answer = false, friend = friend) },
                ),
                YMenuRow(
                    label = "Call in Discord",
                    icon = Icons.Filled.Call,
                    onClick = { callInDiscord(friend) },
                ),
            ),
            onDismiss = { callChoiceFriend = null },
        )
    }
}

@Composable
private fun DiscordCallAndInviteBars(
    callState: com.overclocked.launcher.data.DiscordCallState,
    inviteTitle: String?,
    inviteNote: String?,
    inviteStatus: String?,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onHangUp: () -> Unit,
    onMute: () -> Unit,
    onAcceptInvite: () -> Unit,
    onDismissInvite: () -> Unit,
) {
    if (callState.phase != DiscordCallPhase.IDLE && callState.phase != DiscordCallPhase.ENDED) {
        Column(
            Modifier.fillMaxWidth()
                .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Bad.copy(alpha = 0.45f))
                .padding(12.dp)
        ) {
            Text(callState.friendName ?: "Discord call", style = sans(SocialType.body, 800))
            Text(
                callState.message ?: callState.sdkStatus,
                style = sans(SocialType.secondary, 600, Cc.Muted),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (callState.phase) {
                    DiscordCallPhase.RINGING_IN -> {
                        AccentButton("Answer", onClick = onAnswer)
                        Text("Decline", style = sans(SocialType.secondary, 800, Cc.Muted), modifier = Modifier.ccClick(8.dp, onClick = onDecline).padding(8.dp))
                    }
                    DiscordCallPhase.FAILED -> {
                        Text("Dismiss", style = sans(SocialType.secondary, 800, Cc.Bad), modifier = Modifier.ccClick(8.dp, onClick = onDecline).padding(8.dp))
                    }
                    else -> {
                        AccentButton(if (callState.muted) "Unmute" else "Mute", onClick = onMute)
                        Text("End call", style = sans(SocialType.secondary, 800, Cc.Bad), modifier = Modifier.ccClick(8.dp, onClick = onHangUp).padding(8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if (inviteTitle != null) {
        Column(
            Modifier.fillMaxWidth()
                .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
                .padding(12.dp)
        ) {
            Text("Game invite: $inviteTitle", style = sans(SocialType.body, 800))
            if (!inviteNote.isNullOrBlank()) {
                Text(inviteNote, style = sans(SocialType.secondary, 600, Cc.Muted))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentButton("Accept", onClick = onAcceptInvite)
                Text("Dismiss", style = sans(SocialType.secondary, 800, Cc.Muted), modifier = Modifier.ccClick(8.dp, onClick = onDismissInvite).padding(8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    } else if (!inviteStatus.isNullOrBlank()) {
        Text(inviteStatus, style = sans(SocialType.secondary, 600, Cc.Muted))
        Spacer(Modifier.height(8.dp))
    }
}

/** NotConfigured: the Discord app has not been created yet. */
@Composable
private fun SetupStepsCard(onOpenSetupGuide: () -> Unit, focusModifier: Modifier = Modifier) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
            .padding(16.dp)
    ) {
        Text("Discord isn't set up yet", style = riftTitle(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "Discord friends need a Discord app first. The launcher can't talk to Discord until one exists and the Social SDK terms are accepted for it.",
            style = sans(SocialType.secondary, 600, Cc.Muted),
        )
        Spacer(Modifier.height(12.dp))
        listOf(
            "1. Create the Discord app in the Developer Portal",
            "2. Accept the Social SDK terms for the app. That unlocks the friends list",
            "3. In OAuth2 → Redirects, add: rift://discord-callback",
            // v0.4.5/B54: Rift's own Discord app is baked in, so
            // there is no client ID to paste any more.
            "4. Rift's own Discord app is built in. Just link below",
        ).forEach { step ->
            Text(step, style = sans(SocialType.secondary, 600), modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(16.dp))
        AccentButton("See the setup steps", focusModifier, onOpenSetupGuide)
    }
}

/** NotLinked: the app exists, the user just hasn't linked yet. */
@Composable
private fun LinkCard(onLinkDiscord: () -> Unit, focusModifier: Modifier = Modifier) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
            .padding(16.dp)
    ) {
        Text("Link your Discord account", style = riftTitle(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            // Copy stays on the full Social SDK link. The tab must
            // not read DiscordSocial.sdkAvailable to pick copy,
            // because that getter loads the native library.
            "See your Discord friends here with live status. Linking opens the Discord app so you can approve Rift with the Social SDK.",
            style = sans(SocialType.secondary, 600, Cc.Muted),
        )
        Spacer(Modifier.height(16.dp))
        AccentButton("Link Discord", focusModifier, onLinkDiscord)
    }
}

/** B57: small muted "Reset Discord" trigger — the confirm card
 * above (shared, at the top of the tab) does the asking. */
@Composable
private fun ResetLink(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        "Reset Discord", style = sans(SocialType.secondary, 700, Cc.Muted),
        modifier = modifier.ccClick(8.dp, onClick = onClick).padding(4.dp),
    )
}

/** B57: "Reset Discord" confirm card — shown at the top of the
 * tab once the trigger is tapped. Local-only wipe: Rift's saved
 * Discord login, tokens and friends list. It does NOT change the
 * user's Discord account. */
@Composable
private fun ResetConfirmCard(
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Bad.copy(alpha = 0.5f))
            .padding(16.dp)
    ) {
        Text("Clear saved Discord data?", style = sans(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "This clears Rift's saved Discord login, tokens and friends list so you can link over from scratch. It doesn't change your Discord account.",
            style = sans(SocialType.secondary, 600, Cc.Muted),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AccentButton("Confirm reset", onClick = onConfirm)
            Text(
                "Cancel", style = sans(SocialType.secondary, 800, Cc.Muted),
                modifier = Modifier.ccClick(8.dp, onClick = onCancel).padding(horizontal = 8.dp, vertical = 10.dp),
            )
        }
    }
}

/** The user's own Rich Presence, published via setOwnActivity. */
@Composable
private fun OwnPresenceCard(activity: DiscordActivity) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Bad.copy(alpha = 0.35f))
            .padding(16.dp)
    ) {
        Kicker("PLAYING ON RIFT", Cc.Bad)
        Spacer(Modifier.height(6.dp))
        Text(activity.details, style = sans(SocialType.body, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (activity.state.isNotBlank()) {
            Text(activity.state, style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyCard(onRefresh: () -> Unit, focusModifier: Modifier = Modifier) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No Discord friends to show yet", style = sans(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text("Your friends list will show here once it syncs.", style = sans(SocialType.secondary, 600, Cc.Muted))
        Spacer(Modifier.height(16.dp))
        AccentButton("Refresh", focusModifier, onRefresh)
    }
}

/**
 * One friend row — same shape as the Steam tab: avatar circle,
 * username, status line. No image library, so the avatar is the
 * first letter of the username on a dark circle. Activation (tap
 * or D-pad center / Enter) opens the friend context menu —
 * [onOpenMenu]; mere focus does nothing, or the menu would pop on
 * every row pass.
 */
@Composable
private fun DiscordFriendCardSlot(
    friend: DiscordFriend,
    isFirstRow: Boolean,
    firstRowFocus: FocusRequester?,
    listFocused: Boolean,
    pendingFocusUserId: String?,
    onListFocused: () -> Unit,
    onPendingConsumed: () -> Unit,
    onOpenMenu: (FocusRequester?) -> Unit,
) {
    val rowFr = remember(friend.userId, isFirstRow) {
        if (isFirstRow) firstRowFocus else FocusRequester()
    }
    val rowMod = (if (rowFr != null) Modifier.focusRequester(rowFr) else Modifier)
        .onPlaced {
            if (pendingFocusUserId == friend.userId) {
                onPendingConsumed()
                runCatching { rowFr?.requestFocus() }
            } else if (isFirstRow && !listFocused) {
                onListFocused()
                runCatching { rowFr?.requestFocus() }
            }
        }
    FriendCard(friend, rowMod, onOpenMenu = { onOpenMenu(rowFr) })
}

@Composable
private fun FriendCard(
    friend: DiscordFriend,
    modifier: Modifier = Modifier,
    onOpenMenu: () -> Unit = {},
) {
    val context = LocalContext.current
    var avatar by remember(friend.avatarUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(friend.avatarUrl) {
        val url = friend.avatarUrl
        avatar = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            RemoteImageCache.bitmap(context, url, 184)?.asImageBitmap()
        }
    }
    val statusText = buildString {
        append(friend.status.label)
        if (friend.activityName != null) {
            append(" · ").append(friend.activityName)
            if (!friend.activityDetails.isNullOrBlank()) append(" · ").append(friend.activityDetails)
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .themedOverlayCard(18.dp, tileCardColor(), Cc.Line)
            .ccClick(18.dp, onClick = onOpenMenu)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(SocialType.avatarLarge).clip(CircleShape).background(Cc.OrbOff, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (avatar != null) {
                Image(avatar!!, friend.username, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(friend.username.firstOrNull()?.uppercase().orEmpty(), style = riftTitle(SocialType.body, 800, Cc.Ink))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(friend.username, style = sans(SocialType.name, 800, Cc.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(statusColor(friend.status), CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                statusText,
                style = sans(SocialType.secondary, 600, if (friend.activityName != null) Cc.Bad else Cc.Muted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * B59: the DM thread, shown in the panel in place of the friends
 * list while a conversation is open (no separate screen). Message
 * list (own messages right-aligned on accent, theirs left, sender
 * name + time) + send box at the bottom. Stick/D-pad: Back takes
 * focus on open (its onPlaced), D-pad down walks the messages to
 * the send box, B / Back (panel level) returns to the list with
 * focus on the row the thread came from.
 */
@Composable
private fun DmThread(
    friend: DiscordFriend,
    messages: List<DiscordMessage>,
    loading: Boolean,
    error: String?,
    sending: Boolean,
    sdkLinked: Boolean,
    messagingReady: Boolean = false,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onResetDiscord: () -> Unit,
    onRelinkDiscord: () -> Unit = {},
    onCall: () -> Unit = {},
) {
    val backFocus = remember { FocusRequester() }
    var focusPlaced by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Newest message into view (own sends + live incoming).
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            runCatching { listState.scrollToItem(messages.lastIndex) }
        }
    }
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ Back", style = sans(SocialType.secondary, 800, Cc.Bad),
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
                Text(friend.username, style = riftTitle(SocialType.body, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(friend.status.label, style = sans(SocialType.secondary, 600, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                "Call", style = sans(SocialType.secondary, 800, Cc.Bad),
                modifier = Modifier.ccClick(8.dp, onClick = onCall).padding(4.dp),
            )
            Spacer(Modifier.width(8.dp))
            Kicker("DM", Cc.Bad)
        }
        Spacer(Modifier.height(12.dp))
        if (!sdkLinked) {
            SdkRequiredCard(onResetDiscord)
        } else if (!messagingReady) {
            // B61: SDK-linked before the communication scopes
            // landed — the token is presence-only and a refresh
            // cannot gain new scopes. Re-linking (Reset + Link)
            // gets a fresh token with sdk.social_layer.
            RelinkRequiredCard(onRelinkDiscord)
        } else {
            when {
                loading && messages.isEmpty() -> {
                    Box(
                        Modifier.fillMaxWidth().weight(1f).padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Cc.Bad, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                    }
                }
                messages.isEmpty() -> {
                    Box(
                        Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("No messages yet. Say hello.", style = sans(SocialType.secondary, 600, Cc.Muted))
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            DmMessageRow(msg)
                        }
                    }
                }
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error, style = sans(SocialType.secondary, 600, Cc.Bad))
            }
            Spacer(Modifier.height(12.dp))
            DmSendBox(
                draft = draft,
                onDraftChange = { draft = it },
                sending = sending,
                onSend = {
                    if (draft.isNotBlank()) {
                        onSend(draft)
                        draft = ""
                    }
                },
            )
        }
    }
}

/**
 * B59: what a lite-linked user sees instead of a send box that
 * can't send — messaging needs the SDK session, so the path is
 * Reset Discord → Link again via SDK. The Reset button arms the
 * tab's existing confirm card (shown above the thread).
 */
@Composable
private fun SdkRequiredCard(onResetDiscord: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
            .padding(16.dp)
    ) {
        Text("Messaging needs the SDK link", style = sans(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "This account is linked with the lite sign-in, which can't send Discord messages. Reset Discord, then tap Link Discord again. The SDK link unlocks messaging.",
            style = sans(SocialType.secondary, 600, Cc.Muted),
        )
        Spacer(Modifier.height(16.dp))
        AccentButton("Reset Discord", onClick = onResetDiscord)
    }
}

/**
 * B61: what a pre-B61 SDK-linked user sees instead of a send box
 * that would fail — their token carries presence-only scopes
 * (`sdk.social_layer_presence`) and Discord rejects sends from
 * it (HTTP 400 / 50035). One tap resets and re-links, getting a
 * fresh token with the communication scopes (`sdk.social_layer`).
 */
@Composable
private fun RelinkRequiredCard(onRelinkDiscord: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .themedOverlayCard(16.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
            .padding(16.dp)
    ) {
        Text("Re-link Discord to message", style = sans(SocialType.body, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "This account was linked before messaging was added, so its Discord login can't send messages yet. Re-linking takes a moment. Your friends list stays as it is.",
            style = sans(SocialType.secondary, 600, Cc.Muted),
        )
        Spacer(Modifier.height(16.dp))
        AccentButton("Re-link Discord", onClick = onRelinkDiscord)
    }
}

/** One DM bubble. Disclosure messages (the SDK's first-send
 * "visible on Discord" note) render as a centered system line. */
@Composable
private fun DmMessageRow(msg: DiscordMessage) {
    if (msg.disclosure) {
        Text(
            msg.content,
            style = sans(SocialType.secondary, 600, Cc.Muted),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        return
    }
    val own = msg.isOwn
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier.fillMaxWidth(0.82f)
                .then(
                    if (own) Modifier.themedOverlayCard(12.dp, Cc.Bad.copy(alpha = 0.85f), Cc.Line)
                    else Modifier.themedOverlayCard(12.dp, tileCardColor(), Cc.Line)
                )
                .ccClick(12.dp, onClick = {})
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (!own) {
                Text(msg.authorName, style = sans(SocialType.secondary, 800, Cc.Bad), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
            }
            Text(msg.content, style = sans(SocialType.secondary, 600, if (own) Color.White else Cc.Ink))
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val time = formatDmTime(msg.timestampMs)
                if (time.isNotBlank()) {
                    Text(
                        time,
                        style = mono(SocialType.secondary, 600, if (own) Color.White.copy(alpha = 0.7f) else Cc.Muted),
                    )
                }
                if (msg.sentFromGame) {
                    Text(
                        "· via Rift",
                        style = mono(SocialType.secondary, 600, if (own) Color.White.copy(alpha = 0.7f) else Cc.Muted),
                    )
                }
            }
        }
    }
}

/** B59: the send box — focusable and D-pad reachable from the
 * message list (BasicTextField is focusable; the ring shows it).
 * Send on the IME action or the Send button. */
@Composable
private fun DmSendBox(
    draft: String,
    onDraftChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f)
                .themedOverlayCard(12.dp, Cc.Card2.copy(alpha = 0.55f), Cc.Line)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth().ccFocus(12.dp),
                textStyle = sans(SocialType.body, 600).copy(color = Cc.Ink),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text("Message…", style = sans(SocialType.body, 600, Cc.Muted))
                    }
                    inner()
                },
            )
        }
        Spacer(Modifier.width(8.dp))
        AccentButton(if (sending) "Sending…" else "Send") {
            if (!sending) onSend()
        }
    }
}

private fun formatDmTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(epochMs))
}

private fun statusColor(status: DiscordStatus) = when (status) {
    DiscordStatus.ONLINE -> Cc.Ok
    DiscordStatus.IDLE -> Cc.Warn
    DiscordStatus.DND -> Cc.Bad
    DiscordStatus.OFFLINE -> Cc.Muted
    // Lite path: no presence from the REST friends list.
    DiscordStatus.UNKNOWN -> Cc.Muted
}

/** Coral pill button, same treatment as the Notifications grant card. */
// B63: modifier sits BEFORE onClick — a trailing lambda must bind
// to the function parameter, not to the modifier (same gotcha as
// the B59 YMenuRow fix).
@Composable
private fun AccentButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label, style = sans(SocialType.secondary, 800, androidx.compose.ui.graphics.Color.White),
        modifier = modifier
            .glow(Cc.Bad.copy(alpha = 0.45f), 18.dp, Pill)
            .background(Cc.Bad, Pill)
            .ccClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}
