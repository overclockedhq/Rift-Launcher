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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.SteamChat
import com.overclocked.launcher.ui.theme.LocalTileAlpha
import com.overclocked.launcher.ui.theme.clickable

/**
 * v0.4.3: the L2 social panel — Steam + Discord friends, with Discord
 * Rich Presence. Docks left (L2 is the left trigger — symmetric with
 * R2's Notifications panel on the right). v0.4.5: the open animation
 * is the Notifications panel's grow-open morph (360ms emphasized
 * decelerate, clip rect growing out of the panel's top-left corner),
 * per Chris's correction — it used to slide in from the left edge
 * (220ms translationX), which is gone. The Control Center and the
 * Notifications panel are untouched — their animations and behavior
 * stay exactly as they are.
 *
 * B61: the panel is a Dialog now (separate window / focus owner),
 * so D-pad focus CANNOT escape to the home/library content behind
 * it by construction. As an in-layout overlay it had no focus
 * boundary — no Dialog, no focusGroup, no focus-loss watcher —
 * and geometric focus search walked through the scrim to tiles
 * behind the 720dp panel whenever
 * the focused row left composition (tab switch to an empty list,
 * thread open/close, menu dismiss, refresh). The grow-open morph,
 * custom scrim and click-outside-to-close are re-expressed inside
 * the Dialog; the animation itself is unchanged. Two consequences
 * of the separate window, both handled here: (a) L1/R1/L2 are
 * handled by MainActivity.onKeyDown, which never fires while a
 * dialog window has focus — so tab cycling (L1/R1) and close
 * (L2) are re-implemented in the panel's own onPreviewKeyEvent;
 * (b) the stick-as-D-pad comes from the house Dialog wrapper
 * (StickNav.kt), which installs StickNavEffect in the dialog
 * window. Back / B still go through the panel's key handler
 * (dismissOnBackPress is off) so an open DM thread backs out
 * first instead of closing the panel.
 *
 * L1/R1 cycle the tabs (handled in the panel's own key handler
 * since B61 — see above); B / Back / Escape / L2 closes. Tapping
 * a friend's game on the Steam tab launches it via DroidDeck
 * ([onLaunchSteamGame]). Tabs use the platform logos, not text labels.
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
     * false starts the grow-closed animation; [onClosed] fires when it
     * has finished (then the caller removes the panel). Same pattern
     * as NotificationsPanel's visible/onClosed.
     */
    visible: Boolean = true,
    onClosed: () -> Unit = {},
    onLaunchSteamGame: (appId: String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    // v0.4.5: the user's persona name from a successful friends load —
    // the caller caches it so Settings shows the name, not the id.
    onSteamSelfName: (String) -> Unit = {},
    // v0.4.5/B48: the SteamID64 from a fresh QR sign-in — the caller
    // saves it so the Settings row knows the user is signed in.
    onSteamSignedIn: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // B59: one FocusRequester per focus target — the shared
    // requester is gone. The old single `firstFocus` was attached
    // to the panel container AND to the first row of whichever tab
    // was showing, so the open animation, the Steam tab and the
    // Discord tab fought over one attachment; on an R1 tab switch
    // the focused Steam row left composition, focus was lost
    // entirely, and nothing re-placed it on the Discord side (see
    // the focus note in DiscordFriendsTab). Now the container, the
    // Steam first row and the Discord first row each own theirs.
    val panelFocus = remember { FocusRequester() }
    val steamFirstFocus = remember { FocusRequester() }
    val discordFirstFocus = remember { FocusRequester() }
    // B64: whether focus is anywhere inside the panel, and whether
    // it sits on the container itself (a dead end for D-pad search —
    // see the B63 note in DiscordFriendsTab). The retry below only
    // places focus when the panel has none or it sits on the
    // container, so it never yanks focus off a row the user is on.
    var panelHasFocus by remember { mutableStateOf(false) }
    var containerFocused by remember { mutableStateOf(false) }
    /** The first-row requester of the tab currently showing. */
    fun activeFirstFocus(): FocusRequester = if (tab == SocialTab.STEAM) steamFirstFocus else discordFirstFocus
    val shape = RoundedCornerShape(28.dp)

    // v0.4.5: grow-open morph, same timing/easing as the Notifications
    // panel (360ms emphasized decelerate open, 280ms emphasized
    // accelerate close). The panel is laid out at its final size; a
    // rounded clip rect grows out of its top-left corner (L2 is the
    // left trigger) to the panel's full bounds, and the body staggers
    // in. Replaces the old 220ms slide-in from the left edge.
    val anim = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            // B61: the panel is a Dialog now — give its window a
            // beat to attach before placing focus (same 50ms
            // pattern as YContextMenu's first-row focus).
            // B64: place focus on the active tab's first row, not
            // on the container — D-pad search from a container that
            // encloses every candidate finds nothing (B63). The
            // container is only the fallback when the row isn't
            // attached yet (Steam still loading); the retry effect
            // below and the Steam tab's own onPlaced placement
            // re-place it once the row exists.
            kotlinx.coroutines.delay(50)
            if (!runCatching { activeFirstFocus().requestFocus(); true }.getOrDefault(false)) {
                runCatching { panelFocus.requestFocus() }
            }
            anim.animateTo(1f, tween(360, easing = EmphasizedDecelerate))
        } else {
            anim.animateTo(0f, tween(280, easing = EmphasizedAccelerate))
            // B59: closing the panel closes any open DM thread too
            // (SetShowingChat false) — otherwise Discord would keep
            // suppressing notifications for a chat nobody is looking at.
            DiscordSocial.closeDm()
            // Steam chat: closing the panel disconnects the CM session
            // (the session only lives while a thread is open).
            SteamChat.closeChat()
            onClosed()
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val panelRadiusPx = with(density) { 28.dp.toPx() }
    val seedW = with(density) { 200.dp.toPx() }
    val seedH = with(density) { 64.dp.toPx() }
    /** The clip rect at progress t, in the panel's local px. */
    fun morphRect(t: Float, w: Float, h: Float): Pair<androidx.compose.ui.geometry.Rect, Float> {
        val full = androidx.compose.ui.geometry.Rect(0f, 0f, w, h)
        // Seed: a small pill at the panel's top-left corner.
        val seed = androidx.compose.ui.geometry.Rect(0f, 0f, seedW, seedH)
        val r = androidx.compose.ui.geometry.lerp(seed, full, t)
        val radius = androidx.compose.ui.util.lerp(seed.height / 2f, panelRadiusPx, t)
        return r to radius
    }
    fun stage(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

    // Steam (v0.4.5/B48): token login — the tab reads the saved
    // session itself and shows the QR code when there is none, so
    // there is no key or id to resolve up here any more.
    // Discord: drive the tab from DiscordSocial's flows. B59: the
    // loading state lives in DiscordSocial now (refreshing flow —
    // cleared in a `finally` when the refresh FINISHES, on every
    // path). The old local flag was cleared only by
    // LaunchedEffect(friends), i.e. only when the list VALUE
    // changed — an identical-list refresh left the tab saying
    // "Refreshing…" forever.
    val discordLinkState by DiscordSocial.linkState.collectAsState()
    val discordFriends by DiscordSocial.friends.collectAsState()
    val discordActivity by DiscordSocial.ownActivity.collectAsState()
    val discordRefreshing by DiscordSocial.refreshing.collectAsState()
    // B59: DM thread state for the Discord tab.
    val dmRecipient by DiscordSocial.dmRecipient.collectAsState()
    val dmMessages by DiscordSocial.dmMessages.collectAsState()
    val dmLoading by DiscordSocial.dmLoading.collectAsState()
    val dmError by DiscordSocial.dmError.collectAsState()
    val dmSending by DiscordSocial.dmSending.collectAsState()
    // Steam chat thread state — same shape as the Discord DM flows.
    val steamChatRecipient by SteamChat.chatRecipient.collectAsState()
    val steamChatMessages by SteamChat.chatMessages.collectAsState()
    val steamChatLoading by SteamChat.chatLoading.collectAsState()
    val steamChatError by SteamChat.chatError.collectAsState()
    val steamChatSending by SteamChat.chatSending.collectAsState()
    val steamChatInputFocused by SteamChat.chatInputFocused.collectAsState()
    val steamUnreadByFriend by SteamChat.unreadByFriend.collectAsState()

    // B64: focus retry (same 120ms pattern as the Discord tab's B63
    // retry): the 50ms open request can fire before the dialog window
    // attaches, and the Steam tab's rows only exist after its friends
    // load — so ~120ms after the tab settles, move focus off the
    // container (dead end) onto the tab's first row. It fires on
    // every tab entry and never yanks focus off a row the user is
    // already on; while a DM thread is open the thread owns focus
    // (the Discord tab's pendingFocusUserId path), so the retry
    // stands down.
    LaunchedEffect(tab) {
        kotlinx.coroutines.delay(120)
        if (dmRecipient != null) return@LaunchedEffect
        if (!panelHasFocus || containerFocused) {
            runCatching { activeFirstFocus().requestFocus() }
        }
        // B65: one more attempt after the morph settles — the 120ms
        // request can miss while the tab's rows are still loading,
        // and with no further retry focus stayed wrong (giant ring,
        // dead L1/R1/L2) for the whole open. Same guards.
        kotlinx.coroutines.delay(380)
        if (dmRecipient != null) return@LaunchedEffect
        if (!panelHasFocus || containerFocused) {
            runCatching { activeFirstFocus().requestFocus() }
        }
    }

    // B61: Dialog (house wrapper from StickNav.kt — it installs
    // StickNavEffect so the sticks work in this window). Separate
    // window / focus owner: focus search stays inside the panel
    // by construction. usePlatformDefaultWidth=false lets the
    // content measure to the full display (the scrim is
    // fillMaxSize, so the window sizes to the screen); the
    // Dialog's own dismiss paths are all off — the custom scrim
    // handles click-outside, and Back/B/L2 go through the panel's
    // key handler below (a system Back dismiss would close the
    // panel even with a DM thread open). onDismissRequest is only
    // a safety net for a system-driven dismiss.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        // B65: the scrim must NEVER take D-pad focus. It used to be
        // a house clickable — focusable, ring drawn at its own
        // bounds — despite the old B61 note assuming otherwise.
        // Whenever focus placement missed the first row, focus sat
        // here or on the container (panel-sized ring) and L1/R1/L2
        // went dead. Tap-to-close is a plain gesture detector now:
        // no focus node, no ring, never a D-pad stop. Same fix in
        // NotificationsPanel.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = anim.value }
                .background(Color(0x80080710))
                .focusProperties { canFocus = false }
                .pointerInput(Unit) { detectTapGestures { onClose() } }
        )
        BoxWithConstraints(
            Modifier.fillMaxSize()
                // B65: the panel key handler lives HERE, on the root
                // that contains the whole panel, not on the panel
                // container. On the container it sat AFTER focusable()
                // in the modifier chain — nested inside the focus
                // node — so preview dispatch (root down to the
                // focused node) never reached it while the container
                // itself was focused: exactly Chris's "focus wrong →
                // L1/R1 and L2 break, tap outside to close". From the
                // root it fires no matter which row or the container
                // holds focus.
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        // B59: B / Back / Escape back out of an open
                        // DM thread first (the thread is in-panel,
                        // not a separate screen); L2 always closes
                        // the panel. The friend menu is a Dialog —
                        // it takes Back itself and never reaches here.
                        // Steam thread: B dismisses the keyboard
                        // first when the chat field is focused, and
                        // only then backs out of the thread.
                        Key.ButtonB, Key.Back, Key.Escape -> {
                            if (dmRecipient != null) DiscordSocial.closeDm()
                            else if (steamChatRecipient != null) {
                                if (steamChatInputFocused) {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                } else SteamChat.closeChat()
                            }
                            else onClose()
                            true
                        }
                        Key.ButtonL2 -> { onClose(); true }
                        // B61: L1/R1 cycle the tabs HERE, in the
                        // panel. The panel is a Dialog now, so its
                        // window has focus and MainActivity
                        // .onKeyDown (which used to cycle the tabs)
                        // never fires while it is open — without
                        // this, L1/R1 would do nothing. While the
                        // friend menu Dialog is open the keys go to
                        // that window instead, which is correct.
                        Key.ButtonL1 -> { onTabSelected(tab.prev()); true }
                        Key.ButtonR1 -> { onTabSelected(tab.next()); true }
                        else -> false
                    }
                }
        ) {
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(top = 14.dp, start = 22.dp, bottom = 70.dp)
                .width(720.dp)
                .fillMaxHeight()
                // Grow-open morph: clip to the rect lerping from the
                // top-left seed pill to the full panel (same as the
                // Notifications panel's morphRect).
                .graphicsLayer {
                    val (r, rad) = morphRect(anim.value, size.width, size.height)
                    this.shape = object : androidx.compose.ui.graphics.Shape {
                        override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                            androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(r, androidx.compose.ui.geometry.CornerRadius(rad)))
                    }
                    clip = true
                }
                // B63: the panel background follows the tile
                // transparency setting too — the friend rows DID read
                // it in B62, but they sit on this near-identical dark
                // background, so their alpha was invisible against
                // it. At 100% this is exactly the old solid panel;
                // at 0% the home screen shows through (dimmed by the
                // scrim), the same way home tiles go see-through.
                .background(Cc.Bg.copy(alpha = LocalTileAlpha.current), shape)
                .border(1.dp, accent.copy(alpha = 0.38f), shape)
                // B65: tap absorber only — a plain gesture detector,
                // NOT the house clickable. The clickable was focusable
                // and drew the focus ring at the container's bounds,
                // so any focus miss that landed here ringed the whole
                // panel (Chris's screenshot). focusable() below still
                // lets the container hold focus as the loading/empty
                // fallback, it just draws no ring. Taps on empty panel
                // area are consumed here so they never fall through
                // to the scrim and close the panel.
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(panelFocus)
                .focusable()
                // B64: track whether focus is anywhere inside the
                // panel (hasFocus covers the container and its
                // descendants) and whether it sits on the container
                // itself (isFocused) — the retry effect above uses
                // both to decide whether to re-place focus.
                .onFocusChanged { panelHasFocus = it.hasFocus; containerFocused = it.isFocused }
                .padding(start = 26.dp, end = 24.dp, top = 22.dp, bottom = 14.dp)
        ) {
            // Header: title + platform logo tabs.
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    .graphicsLayer {
                        val a = stage(anim.value, 0.30f, 0.75f)
                        alpha = a; translationY = (1f - a) * 14.dp.toPx()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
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
            Box(
                Modifier.fillMaxWidth().weight(1f)
                    .graphicsLayer { alpha = stage(anim.value, 0.45f, 0.9f) }
            ) {
                when (tab) {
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
                    )
                    SocialTab.DISCORD -> {
                        // B55-strict: opening the tab restores an
                        // existing SDK-linked session only — a
                        // not-linked user sees just the Link card
                        // and no native code runs. The native client
                        // itself starts only on Link tap (or this
                        // restore). Idempotent: the restore runs
                        // once per process.
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            DiscordSocial.ensureDiscordReady()
                        }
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
                            // B61: messaging needs the communication
                            // scopes — a pre-B61 SDK link shows the
                            // re-link card in the thread instead.
                            messagingReady = DiscordSocial.isMessagingReady,
                            onOpenDm = { DiscordSocial.openDm(it) },
                            onCloseDm = { DiscordSocial.closeDm() },
                            onSendDmMessage = { DiscordSocial.sendDmMessage(it) },
                            // B61: one-tap Reset + Link for a
                            // presence-only session (fresh token with
                            // sdk.social_layer).
                            onRelinkDiscord = {
                                DiscordSocial.resetDiscord(context)
                                DiscordSocial.beginLink(context)
                            },
                            onLinkDiscord = {
                                if (DiscordSocial.beginLink(context)) {
                                    // The browser opens for the OAuth flow;
                                    // the panel stays open behind it.
                                }
                            },
                            onRefresh = {
                                DiscordSocial.refreshFriends()
                            },
                            // B57: "Reset Discord" — wipes Rift's
                            // saved Discord state (confirm first,
                            // in the tab) and returns to NotLinked.
                            onResetDiscord = {
                                DiscordSocial.resetDiscord(context)
                            },
                            onOpenSetupGuide = onOpenSettings,
                        )
                    }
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

/** Same emphasized easings as NotificationsPanel — the two panels share the grow-open feel. */
private val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
