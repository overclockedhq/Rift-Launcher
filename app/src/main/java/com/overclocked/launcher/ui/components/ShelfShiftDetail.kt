package com.overclocked.launcher.ui.components

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameFanMode
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Shelf Shift open/close easing: the mockup's cubic-bezier(.22, 1, .36, 1). */
internal val ShelfShiftEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** The mockup's star yellow. */
private val ShelfStarYellow = Color(0xFFF2D06B)

/** Panel fill: rgba(14,14,19,.92). */
private val ShelfPanelBg = Color(0xEB0E0E13)

/** Solid twin of [ShelfPanelBg], for scroll fades. */
private val ShelfPanelSolid = Color(0xFF0E0E13)

/** The two independently scrolling columns of the details state. */
private enum class ShelfColumn { ABOUT, MILESTONES }

/**
 * Which detail control owns focus (System Notes 7 + 9): the
 * Y manage layer remembers its entry control so B restores
 * it, and the focus-owner log names the topmost layer's
 * holder on every transfer.
 */
private enum class ShelfFocusOwner { PLAY, BEATEN, HIDE, STAR, ABOUT, MILESTONES, MANAGE, UNDO, NONE }

/**
 * Focus-owner instrumentation (System Note 9); never
 * visible UI. Bug 17 retest (Dec 20): always on so Chris's
 * release-build Odin run produces RiftShelfFocus lines.
 * Re-gate to BuildConfig.DEBUG once the focus verdicts pass.
 */
private fun shelfFocusLog(message: String) {
    Log.d("RiftShelfFocus", message)
}

/**
 * Hints-bar contents per state, in canonical glyph keys
 * (ControllerGlyphs draws "D-padLR" and maps A/B/Y per the
 * user's controller layout).
 */
private fun shelfHints(optionsOpen: Boolean, undoPending: Boolean): List<ControllerHint> =
    when {
        undoPending -> listOf(
            ControllerHint("A", "Undo", MenuSheetColors.Green),
            ControllerHint("B", "Close", OverclockedColors.Bad)
        )
        optionsOpen -> listOf(
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("B", "Back to details", OverclockedColors.Bad),
            ControllerHint("Y", "Close", Color(0xFFF2D38A))
        )
        else -> listOf(
            ControllerHint("D-padLR", "Column", null),
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("Y", "Options", Color(0xFFF2D38A)),
            ControllerHint("B", "Back to grid", OverclockedColors.Bad)
        )
    }

/**
 * Shelf Shift V2 (0.5.9, Chris's Dec 19 lock of mockup
 * rift-console-detail-mockups: "perfect… exactly to the T"):
 * the console-view and playlist-view game detail. The
 * library behind it slides left and dims (LibraryScreen
 * drives that with the same [progress]). A tall box-art
 * column (23.5% of the frame width, full height) carries
 * the caption at its base; the panel from 23% holds the
 * header with Genre / Released / Developer beside the
 * title, About and Milestones as two independently
 * scrolling columns (◀ ▶ switches, ▲ ▼ scrolls the focused
 * one), Play · Mark as beaten · Hide game pinned under
 * them (System Note 6), and a gameplay strip when a real
 * video exists. The favorites star circle sits immediately
 * right of the game title in both states (System Note 8),
 * so Genre / Released / Developer can never run under it.
 *
 * Y shifts details into the manage layer (Performance
 * profile: Drive mode + Fan mode; Manage: Full details,
 * Add to playlist, Change emulator, Pin to home, Change
 * artwork, Scrape artwork, Browse artwork); focus lands on
 * the first manage row and B returns to the detail with
 * focus restored to the control Y was pressed from
 * (System Note 7). Y again (or B at the details) closes.
 * Y/B are handled at this screen's root and focus is
 * trapped in the panel, so scrolling can never kill Y
 * (the 0.5.9 Cover Flow fix). Focus always transfers to
 * the topmost layer: entry lands on Play, a game switch
 * re-lands on the new game's Play, and the layer beneath
 * the manage layer is unfocusable until it closes
 * (System Note 9).
 *
 * Hide game hides immediately through [onHideGame], fires
 * the Blade confirmation toast, and swaps the action row
 * for an Undo bar for a few seconds before the detail
 * closes itself (System Note 6); Undo restores through
 * [onUnhideGame]. For a game opened from the hidden
 * section ([hidden]), the same pill reads Unhide game.
 *
 * [spineArtworkPath] is dormant in V2: the spine slot was
 * rejected on-device, so the param is accepted for
 * call-site compatibility and ignored. The global spine
 * system (Cover Flow) is untouched.
 *
 * All sizes are in cqw-style units: unit = frame width / 100,
 * captured once at the BoxWithConstraints level.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun ShelfShiftDetail(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    gameDriveMode: ClusterTune.DriveMode?,
    gameFanMode: GameFanMode?,
    beaten: Boolean,
    playlists: List<Playlist>,
    artworkPath: String?,
    spineArtworkPath: String?,
    contextLabel: String,
    progress: Float,
    onPlay: () -> Unit,
    onOpenFullDetails: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onHideGame: () -> Unit,
    onChangeArtwork: () -> Unit = {},
    onScrapeArtwork: () -> Unit = {},
    onBrowseArtwork: () -> Unit = {},
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit = {},
    onFanModeSelected: (GameFanMode?) -> Unit = {},
    onToggleBeaten: () -> Unit = {},
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onFetchMetadata: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    /** True when this game currently sits in the hidden section: the Hide pill reads Unhide game. */
    hidden: Boolean = false,
    /** Unhide this game (hidden-section pill + Hide's Undo). */
    onUnhideGame: () -> Unit = {},
    /**
     * Optional next/prev game paging (System Note 9): when
     * wired, D-pad ◀ ▶ at the detail's outer edges pages to
     * the neighbouring game's detail instead of stopping.
     * Null keeps the locked column-switch behaviour only.
     */
    onNextGame: (() -> Unit)? = null,
    onPrevGame: (() -> Unit)? = null,
    /**
     * R2 Bugs 2–3 (Dec 20): activity-level Y counter, the
     * focus-independent fallback for the manage toggle —
     * same single-path contract as Cover Flow. Focus inside
     * the panel: the root preview handler toggles and
     * consumes, so the counter never increments. Focus
     * outside the panel (entry claim lost, dock rescue):
     * the key reaches the activity and this counter toggles
     * instead. Exactly one path fires per press.
     */
    yPressRequests: Int = 0,
    onCloseRequest: () -> Unit
) {
    // spineArtworkPath is dormant in V2 (spine slot rejected
    // on-device); the param stays for call-site compatibility.
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val context = LocalContext.current
    val density = LocalDensity.current
    val favorite = if (game.id.startsWith("app:")) {
        game.id.removePrefix("app:") in LocalFavoriteAppPackages.current
    } else {
        game.id in LocalFavoriteGameIds.current
    }
    var optionsOpen by remember(game.id) { mutableStateOf(false) }
    val menuAnim = remember(game.id) { Animatable(0f) }
    LaunchedEffect(optionsOpen) {
        menuAnim.animateTo(if (optionsOpen) 1f else 0f, tween(550, easing = ShelfShiftEasing))
    }
    val m = menuAnim.value
    var playlistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistOpen by remember(game.id) { mutableStateOf(false) }
    var newPlaylistName by remember(game.id) { mutableStateOf("") }
    // No pinned-state hook reaches this screen yet (the pin
    // action adds a home widget); the chip reflects this
    // session's tap, same as the Cover Flow detail.
    var pinnedLocal by remember(game.id) { mutableStateOf(false) }
    // Per-column scroll, reset per game.
    val aboutScroll = remember(game.id) { ScrollState(0) }
    val milestonesScroll = remember(game.id) { ScrollState(0) }
    val optionsScroll = remember(game.id) { ScrollState(0) }
    var activeColumn by remember(game.id) { mutableStateOf(ShelfColumn.ABOUT) }
    var aboutFocused by remember(game.id) { mutableStateOf(false) }
    var milestonesFocused by remember(game.id) { mutableStateOf(false) }
    val scrollScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val scrollStep = with(density) { 120.dp.toPx() }
    val playFocus = remember { FocusRequester() }
    val beatenFocus = remember { FocusRequester() }
    val hideFocus = remember { FocusRequester() }
    val starFocus = remember { FocusRequester() }
    val optionsStarFocus = remember { FocusRequester() }
    val aboutAnchor = remember { FocusRequester() }
    val milestonesAnchor = remember { FocusRequester() }
    val firstChipFocus = remember { FocusRequester() }
    val undoFocus = remember { FocusRequester() }
    // Focus ownership (System Notes 7 + 9): which control
    // holds focus now, and which one Y opened the manage
    // layer from (B restores it). Reset per game so a page
    // switch can never inherit the previous game's owner.
    var focusOwner by remember(game.id) { mutableStateOf(ShelfFocusOwner.NONE) }
    var manageEntryOwner by remember(game.id) { mutableStateOf(ShelfFocusOwner.PLAY) }
    // Bug 19 self-heal: whether the panel currently holds
    // focus (any descendant), whether it ever has for this
    // game, and whether a close is already under way. The
    // heal below re-claims the current owner when focus is
    // lost mid-detail (e.g. stolen past the exit trap).
    var panelHasFocus by remember(game.id) { mutableStateOf(false) }
    var panelEverFocused by remember(game.id) { mutableStateOf(false) }
    var closing by remember(game.id) { mutableStateOf(false) }
    // Hide's Undo window (System Note 6): the game is
    // already hidden; the action row offers Undo, then the
    // detail closes itself.
    var undoPending by remember(game.id) { mutableStateOf(false) }
    val optionsOpenState = rememberUpdatedState(optionsOpen)
    val playlistOpenState = rememberUpdatedState(playlistOpen)
    val activeColumnState = rememberUpdatedState(activeColumn)
    val anchorFocusedState = rememberUpdatedState(aboutFocused || milestonesFocused)
    val focusOwnerState = rememberUpdatedState(focusOwner)
    val undoPendingState = rememberUpdatedState(undoPending)
    val gameState = rememberUpdatedState(game)
    val panelHasFocusState = rememberUpdatedState(panelHasFocus)
    val closingState = rememberUpdatedState(closing)

    /** Internal closes mark [closing] so the self-heal stands down. */
    fun requestClose() {
        closing = true
        onCloseRequest()
    }

    fun requesterFor(owner: ShelfFocusOwner): FocusRequester = when (owner) {
        ShelfFocusOwner.BEATEN -> beatenFocus
        ShelfFocusOwner.HIDE -> hideFocus
        ShelfFocusOwner.STAR -> starFocus
        ShelfFocusOwner.ABOUT -> aboutAnchor
        ShelfFocusOwner.MILESTONES -> milestonesAnchor
        ShelfFocusOwner.MANAGE -> firstChipFocus
        ShelfFocusOwner.UNDO -> undoFocus
        else -> playFocus
    }

    // Focus requests can race the panel's entry animation
    // and fail silently; retry until one VERIFIABLY lands
    // so the detail always owns focus (System Note 9 — a
    // detail that never took focus is why Y once did
    // nothing: the key never reached this subtree).
    // R2 Bugs 2–3 (Dec 20): the #172 claim fired six blind
    // retries inside ~640ms and gave up; if the panel
    // composed late (art/metadata settling) every retry
    // hit an unattached requester, the self-heal stood
    // down (panel never focused), and Y stayed dead for
    // the whole detail session. The claim now verifies
    // against panelHasFocus and keeps retrying for up to
    // ~3s; the self-heal below no longer stands down
    // before first focus.
    suspend fun requestFocusRetrying(
        requester: FocusRequester,
        label: String,
        owner: ShelfFocusOwner? = null
    ) {
        // R3 hotfix (Dec 20): verify against the TARGET
        // control's own focus gain (focusOwner), not
        // panelHasFocus — "some descendant has focus"
        // let a claim report success while focus sat
        // somewhere that never toggles Y, and the retry
        // loop stopped early. MANAGE chips do not report
        // an owner, so that claim keeps the panel check.
        fun verified(): Boolean =
            if (owner != null) {
                focusOwnerState.value == owner
            } else {
                panelHasFocusState.value
            }
        var landed = false
        for (attempt in 0 until 24) {
            runCatching { requester.requestFocus() }
            kotlinx.coroutines.delay(80)
            if (verified()) { landed = true; break }
            if (closingState.value) break
        }
        shelfFocusLog(
            "claim $label game=${gameState.value.id} landed=$landed owner=${focusOwnerState.value}"
        )
    }

    fun openManage() {
        manageEntryOwner = when (focusOwner) {
            ShelfFocusOwner.NONE, ShelfFocusOwner.MANAGE, ShelfFocusOwner.UNDO -> ShelfFocusOwner.PLAY
            else -> focusOwner
        }
        shelfFocusLog("manage open game=${game.id} entry=$manageEntryOwner")
        optionsOpen = true
    }

    fun closeManage() {
        shelfFocusLog("manage close game=${game.id} restore=$manageEntryOwner")
        optionsOpen = false
    }

    fun handleHideToggle() {
        if (hidden) {
            onUnhideGame()
            shelfFocusLog("unhide game=${game.id}")
        } else {
            // Immediate hide through the existing repository
            // path, Blade confirmation, then the Undo window.
            onHideGame()
            RiftToastBus.enqueue(
                kind = RiftToastKind.DOWNLOAD,
                kicker = "GAME HIDDEN",
                title = game.title,
                body = "Moved to Hidden games",
                dedupeKey = "hide:${game.id}"
            )
            undoPending = true
            shelfFocusLog("hide game=${game.id} undo window open")
        }
    }

    fun handleUndoHide() {
        onUnhideGame()
        undoPending = false
        shelfFocusLog("hide undone game=${game.id} focus=HIDE")
        scrollScope.launch {
            kotlinx.coroutines.delay(60)
            runCatching { hideFocus.requestFocus() }
        }
    }

    LaunchedEffect(game.id) {
        if (metadata == null) onFetchMetadata()
        // Focus transfers to the topmost page: entry and
        // every game switch land on this game's Play, and
        // the manage layer (keyed by game.id) starts closed
        // so Y opens THIS game's layer (System Note 9).
        shelfFocusLog("detail focus transfer game=${game.id} entry=PLAY")
        kotlinx.coroutines.delay(160)
        requestFocusRetrying(playFocus, "PLAY", ShelfFocusOwner.PLAY)
    }
    LaunchedEffect(optionsOpen) {
        kotlinx.coroutines.delay(90)
        if (optionsOpen) {
            requestFocusRetrying(firstChipFocus, "MANAGE(first row)", ShelfFocusOwner.MANAGE)
        } else {
            requestFocusRetrying(requesterFor(manageEntryOwner), "restore $manageEntryOwner", manageEntryOwner)
        }
    }
    LaunchedEffect(undoPending) {
        if (undoPending) {
            kotlinx.coroutines.delay(60)
            requestFocusRetrying(undoFocus, "UNDO", ShelfFocusOwner.UNDO)
            kotlinx.coroutines.delay(4_500)
            if (undoPendingState.value) {
                shelfFocusLog("undo window elapsed game=${game.id} closing detail")
                requestClose()
            }
        }
    }
    // Bug 19 self-heal + R2 Bugs 2–3: if the panel loses
    // focus while the detail is open (stolen past the exit
    // trap, a canFocus flip race, a touch focus clear) —
    // or never took it in the first place (entry claim
    // raced a late composition) — re-claim the current
    // owner after a short grace so the root Y/B handler,
    // which only sees keys while focus is inside this
    // subtree, keeps working. The #172 heal stood down
    // until first focus, which left a failed entry claim
    // unrecoverable; it now also covers that case. Stands
    // down only while closing. The Y counter fallback
    // below keeps Y alive even while focus is away.
    LaunchedEffect(panelHasFocus, game.id) {
        if (!panelHasFocus && !closingState.value) {
            kotlinx.coroutines.delay(150)
            if (!panelHasFocusState.value && !closingState.value) {
                val owner = when {
                    undoPendingState.value -> ShelfFocusOwner.UNDO
                    optionsOpenState.value -> ShelfFocusOwner.MANAGE
                    focusOwnerState.value == ShelfFocusOwner.NONE -> ShelfFocusOwner.PLAY
                    else -> focusOwnerState.value
                }
                shelfFocusLog("self-heal: panel focus lost game=${gameState.value.id} re-claiming $owner")
                requestFocusRetrying(requesterFor(owner), "self-heal $owner", owner)
            }
        }
    }
    BackHandler {
        when {
            playlistOpen -> playlistOpen = false
            optionsOpen -> closeManage()
            undoPending -> requestClose()
            else -> requestClose()
        }
    }

    // R2 Bugs 2–3: Y counter fallback. Fires only when the
    // root preview handler did not consume the press —
    // i.e. focus was outside this subtree when Y was
    // pressed — so it can never double-toggle with the
    // preview path. Mirrors the preview handler's Y
    // semantics exactly (manage toggles, playlist closes,
    // Undo window closes the detail).
    var lastYPress by remember(game.id) { mutableIntStateOf(yPressRequests) }
    LaunchedEffect(yPressRequests) {
        if (yPressRequests != lastYPress) {
            lastYPress = yPressRequests
            if (!closingState.value) {
                shelfFocusLog(
                    "Y press (counter fallback) game=${gameState.value.id} " +
                        "manage=${optionsOpenState.value} undo=${undoPendingState.value}"
                )
                when {
                    playlistOpenState.value -> playlistOpen = false
                    undoPendingState.value -> requestClose()
                    optionsOpenState.value -> closeManage()
                    else -> openManage()
                }
                // Focus was away when Y landed: pull it back
                // into the panel so D-pad travel works in the
                // layer Y just opened.
                if (!panelHasFocusState.value) {
                    val reclaimOwner =
                        if (optionsOpenState.value) ShelfFocusOwner.MANAGE
                        else ShelfFocusOwner.PLAY
                    requestFocusRetrying(
                        requesterFor(reclaimOwner),
                        "Y-fallback re-claim",
                        reclaimOwner
                    )
                }
            }
        }
    }

    // Two-tier art load (Cover Flow detail precedent): the
    // 512px tier paints first, the 1200px tier replaces it.
    val artSmall = rememberArtworkLoad(context, artworkPath, 512).bitmap
    val artLarge = rememberArtworkLoad(context, artworkPath, 1200).bitmap
    val boxArt = artLarge ?: artSmall
    val video = metadata?.videoUrl?.takeIf { !it.contains("youtube.com") && !it.contains("youtu.be") }
    val playtimeMinutes = playtime?.totalMinutes ?: 0
    val lastPlayedText = remember(playtime?.lastPlayedEpochMs) {
        val ms = playtime?.lastPlayedEpochMs ?: 0L
        if (ms <= 0L) "Never played" else {
            val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
            when {
                days <= 0 -> "Last played today"
                days == 1 -> "Last played yesterday"
                else -> "Last played ${days}d ago"
            }
        }
    }

    // 0.6.0 dual screen: the Y manage layer lives on the bottom screen while dual screen is active.
    run {
        val resumeUi = com.overclocked.launcher.ui.components.LocalResumeUi.current
        val resumeKey = if (game.id.startsWith("app:")) game.id else "game:" + game.id
        val ms = remember(game.id, playtime) { Milestones.forGame(playtime, game.title) }
        val nextMs = ms.firstOrNull { !it.unlocked }
        DualShelfShiftScene(
            game = game,
            hero = com.overclocked.launcher.ui.components.dualHeroFor(
                game, playtime?.let { mapOf((if (game.id.startsWith("app:")) game.id else "game:" + game.id) to it) } ?: emptyMap(),
                artworkPath?.let { mapOf(game.id to it) } ?: emptyMap(),
                emptyMap(),
            ),
            beaten = beaten,
            hidden = hidden,
            resumable = resumeUi?.isRunning(resumeKey) == true,
            emulatorLabel = emulatorLabel,
            rating = metadata?.rating,
            milestoneLine = nextMs?.let { it.def.title + " next" } ?: "All milestones earned",
            onPlay = onPlay,
            onToggleBeaten = onToggleBeaten,
            onHide = if (hidden) onUnhideGame else onHideGame,
            onDetails = onOpenFullDetails,
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // Y/B at the root, whatever holds focus (0.5.9
            // Y-after-scroll fix): scrolling can move focus,
            // it can never take Y away. LB/RB are never
            // consumed here — they keep cycling the dock.
            .onPreviewKeyEvent { e ->
                val down = e.type == KeyEventType.KeyDown
                when {
                    down && e.key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        shelfFocusLog(
                            "Y press game=${gameState.value.id} owner=${focusOwnerState.value} " +
                                "manage=${optionsOpenState.value} undo=${undoPendingState.value}"
                        )
                        when {
                            playlistOpenState.value -> playlistOpen = false
                            undoPendingState.value -> requestClose()
                            // R2 Bugs 2–3: Y toggles the manage
                            // layer (open ⇄ close), matching
                            // Cover Flow's detail Y. The #172
                            // build closed the whole detail on
                            // the second Y.
                            optionsOpenState.value -> closeManage()
                            else -> openManage()
                        }
                        true
                    }
                    down && e.key == Key.ButtonB -> {
                        when {
                            playlistOpenState.value -> playlistOpen = false
                            optionsOpenState.value -> closeManage()
                            undoPendingState.value -> requestClose()
                            else -> requestClose()
                        }
                        true
                    }
                    undoPendingState.value &&
                        (e.key == Key.DirectionLeft || e.key == Key.DirectionRight ||
                            e.key == Key.DirectionUp || e.key == Key.DirectionDown) -> {
                        // The Undo bar owns the detail until it
                        // resolves: A undoes, B closes, arrows
                        // never scroll the columns behind it.
                        true
                    }
                    !optionsOpenState.value &&
                        (e.key == Key.DirectionLeft || e.key == Key.DirectionRight) -> {
                        // Column switch while a column anchor
                        // holds focus; at the outer edge the
                        // press pages to the neighbouring game
                        // when paging is wired (System Note 9),
                        // else it is consumed (no wrap). On the
                        // pinned row, the outer edges page the
                        // same way; between Play / Beaten /
                        // Hide the default focus search runs.
                        val toRight = e.key == Key.DirectionRight
                        if (anchorFocusedState.value) {
                            if (down) {
                                val targetColumn =
                                    if (toRight) ShelfColumn.MILESTONES else ShelfColumn.ABOUT
                                if (activeColumnState.value != targetColumn) {
                                    runCatching {
                                        (if (targetColumn == ShelfColumn.ABOUT) aboutAnchor else milestonesAnchor)
                                            .requestFocus()
                                    }
                                } else if (toRight) {
                                    onNextGame?.let {
                                        shelfFocusLog("page next from game=${gameState.value.id}")
                                        it()
                                    }
                                } else {
                                    onPrevGame?.let {
                                        shelfFocusLog("page prev from game=${gameState.value.id}")
                                        it()
                                    }
                                }
                            }
                            true
                        } else if (down && toRight && focusOwnerState.value == ShelfFocusOwner.HIDE && onNextGame != null) {
                            shelfFocusLog("page next from game=${gameState.value.id}")
                            onNextGame()
                            true
                        } else if (down && !toRight && focusOwnerState.value == ShelfFocusOwner.PLAY && onPrevGame != null) {
                            shelfFocusLog("page prev from game=${gameState.value.id}")
                            onPrevGame()
                            true
                        } else false
                    }
                    e.key == Key.DirectionDown || e.key == Key.DirectionUp -> {
                        val forward = e.key == Key.DirectionDown
                        val active = when {
                            optionsOpenState.value -> optionsScroll
                            activeColumnState.value == ShelfColumn.ABOUT -> aboutScroll
                            else -> milestonesScroll
                        }
                        val canScroll = if (forward) active.canScrollForward else active.canScrollBackward
                        if (!panelHasFocusState.value) {
                            val targetOwner = when {
                                undoPendingState.value -> ShelfFocusOwner.UNDO
                                optionsOpenState.value -> ShelfFocusOwner.MANAGE
                                else -> ShelfFocusOwner.PLAY
                            }
                            if (down) runCatching { requesterFor(targetOwner).requestFocus() }
                            true
                        } else if (!optionsOpenState.value && anchorFocusedState.value && canScroll) {
                            // Scroll-first while a column
                            // anchor holds focus; at the
                            // scroll edge this falls through
                            // to moveFocus (Down → Play,
                            // Up → star, via the anchors'
                            // focusProperties).
                            if (down) scrollScope.launch {
                                active.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else {
                            val moved = down && focusManager.moveFocus(
                                if (forward) FocusDirection.Down else FocusDirection.Up
                            )
                            if (moved) true
                            else if (canScroll) {
                                if (down) scrollScope.launch {
                                    active.animateScrollBy(if (forward) scrollStep else -scrollStep)
                                }
                                true
                            } else {
                                // Bug 19: at the scroll/focus edge
                                // the key is consumed here.
                                // Letting it bubble reached
                                // MainActivity's Down-into-dock
                                // rescue, whose requestFocus
                                // bypasses this panel's exit trap
                                // and steals focus to the dock —
                                // after which this root Y handler
                                // never sees another key.
                                if (down) shelfFocusLog(
                                    "edge ${if (forward) "Down" else "Up"} consumed game=${gameState.value.id} owner=${focusOwnerState.value}"
                                )
                                true
                            }
                        }
                    }
                    else -> false
                }
            }
    ) {
        val unit = maxWidth / 100f
        // Captured here, in BoxWithConstraintsScope: nested
        // Box/Row/Column scopes shadow the implicit receiver,
        // so maxWidth/maxHeight can't be read deeper down.
        val screenMaxWidth = maxWidth
        val unitPx = with(density) { unit.toPx() }
        val p = progress.coerceIn(0f, 1f)
        fun rise(delay: Float) = ((p - delay) / 0.7f).coerceIn(0f, 1f)

        // Backdrop wash: the game's art, blurred and darkened
        // over the shifted library (mockup: blur, brightness
        // .5, opacity .55). Tap closes.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = p }
                .pointerInput(Unit) { detectTapGestures { requestClose() } }
        ) {
            if (boxArt != null) {
                Image(
                    bitmap = boxArt, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(28.dp)
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
            Box(Modifier.fillMaxSize().background(OverclockedColors.Background.copy(alpha = 0.35f)))
        }

        // Tall box-art column: 23.5% of the frame width, full
        // height, flush left. No clickable / pointerInput of
        // its own — taps fall through to the backdrop close.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .width(unit * 23.5f)
                .fillMaxHeight()
                .graphicsLayer {
                    alpha = (p * 1.2f).coerceIn(0f, 1f)
                    translationX = -2.5f * unitPx * (1f - p)
                }
        ) {
            if (boxArt != null) {
                Image(
                    bitmap = boxArt, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    // Mockup focal point 50% / 18%.
                    alignment = BiasAlignment(0f, -0.64f),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // No cover art: branded gradient + title initial.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(accent.copy(alpha = 0.35f), ShelfPanelSolid))
                    )
                )
                Text(
                    game.title.firstOrNull()?.uppercase() ?: "?",
                    style = riftTitle(unit.value * 9f, 800, Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            // Right-edge scrim: transparent to 68%, then to
            // rgba(10,10,14,.55).
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.68f to Color.Transparent,
                        1f to Color(0x8C0A0A0E)
                    )
                )
            )
            // Caption at the base, over its own gradient.
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.48f to Color(0xEB050508)
                        )
                    )
                    .padding(
                        top = unit * 10f,
                        start = unit * 2.4f,
                        end = unit * 2.4f,
                        bottom = unit * 6.4f
                    )
            ) {
                Column {
                    Text(
                        contextLabel,
                        style = mono(unit.value * 1.1f, 800, coral2, spacingEm = 0.24f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(unit * 0.6f))
                    Text(
                        game.title,
                        style = riftTitle(unit.value * 2.1f, 800, OverclockedColors.TextPrimary, lineHeight = 1.1f),
                        maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(unit * 0.5f))
                    Text(
                        lastPlayedText,
                        style = sans(unit.value * 1.25f, 600, Color(0xFFD8D4DE)),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Detail panel: from 23% of the frame width.
        val panelShape = RoundedCornerShape(topStart = unit * 2.4f, bottomStart = unit * 2.4f)
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = screenMaxWidth * 0.23f)
                .graphicsLayer {
                    translationX = (1f - p) * 7f * unitPx
                    alpha = (p * 1.35f).coerceIn(0f, 1f)
                }
                .clip(panelShape)
                .background(ShelfPanelBg)
                .border(1.dp, Color.White.copy(alpha = 0.10f), panelShape)
                // Focus trap (ModalSurface pattern): D-pad
                // travel can never escape to the grid or dock
                // behind the panel, and focus entering the
                // panel lands on Play — the grid beneath is
                // unfocusable while the detail is open
                // (System Note 9).
                .focusProperties {
                    exit = { FocusRequester.Cancel }
                    enter = {
                        when {
                            undoPendingState.value -> undoFocus
                            optionsOpenState.value -> firstChipFocus
                            else -> playFocus
                        }
                    }
                }
                .focusGroup()
                // Bug 19: panel focus tracking for the
                // self-heal — hasFocus covers every descendant.
                .onFocusChanged {
                    panelHasFocus = it.hasFocus
                    if (it.hasFocus) panelEverFocused = true
                }
                .consumeAllPointers()
                // Right-stick wheel scrolls land at screen
                // centre; catch them on the panel (initial
                // pass) and scroll the active column. The
                // gameplay player itself stays non-focusable.
                .pointerInput(aboutScroll, milestonesScroll, optionsScroll) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            if (ev.type == PointerEventType.Scroll) {
                                val dy = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) {
                                    ev.changes.forEach { it.consume() }
                                    val active = when {
                                        optionsOpenState.value -> optionsScroll
                                        activeColumnState.value == ShelfColumn.ABOUT -> aboutScroll
                                        else -> milestonesScroll
                                    }
                                    scrollScope.launch { active.scrollBy(dy * 120f) }
                                }
                            }
                        }
                    }
                }
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(if (video != null) 77f + 9f * m else 1f)
                        .fillMaxWidth()
                        .padding(start = unit * 2.8f, end = unit * 2.6f)
                ) {
                    if (!optionsOpen || m < 1f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .focusProperties {
                                    enter = {
                                        if (optionsOpenState.value) FocusRequester.Cancel
                                        else FocusRequester.Default
                                    }
                                    exit = {
                                        if (!optionsOpenState.value) FocusRequester.Cancel
                                        else FocusRequester.Default
                                    }
                                }
                                .focusGroup()
                                .graphicsLayer {
                                    alpha = 1f - m
                                    translationX = -24.dp.toPx() * m
                                }
                        ) {
                            ShelfDetails(
                                game = game,
                                metadata = metadata,
                                emulatorLabel = emulatorLabel,
                                playtime = playtime,
                                playtimeMinutes = playtimeMinutes,
                                beaten = beaten,
                                favorite = favorite,
                                hidden = hidden,
                                undoPending = undoPending,
                                aboutScroll = aboutScroll,
                                milestonesScroll = milestonesScroll,
                                aboutAnchor = aboutAnchor,
                                milestonesAnchor = milestonesAnchor,
                                playFocus = playFocus,
                                beatenFocus = beatenFocus,
                                hideFocus = hideFocus,
                                starFocus = starFocus,
                                undoFocus = undoFocus,
                                activeColumn = activeColumn,
                                unit = unit,
                                unitPx = unitPx,
                                rise = { rise(it) },
                                onColumnFocus = { column, focused ->
                                    when (column) {
                                        ShelfColumn.ABOUT -> aboutFocused = focused
                                        ShelfColumn.MILESTONES -> milestonesFocused = focused
                                    }
                                    if (focused) {
                                        activeColumn = column
                                        focusOwner = when (column) {
                                            ShelfColumn.ABOUT -> ShelfFocusOwner.ABOUT
                                            ShelfColumn.MILESTONES -> ShelfFocusOwner.MILESTONES
                                        }
                                        shelfFocusLog("focus owner=${focusOwner} game=${game.id}")
                                    }
                                },
                                onFocusOwner = { owner ->
                                    focusOwner = owner
                                    shelfFocusLog("focus owner=$owner game=${game.id}")
                                },
                                onPlay = onPlay,
                                onToggleBeaten = onToggleBeaten,
                                onToggleFavorite = onToggleFavorite,
                                onHideToggle = { handleHideToggle() },
                                onUndoHide = { handleUndoHide() }
                            )
                        }
                    }
                    if (optionsOpen || m > 0f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .focusProperties {
                                    enter = {
                                        if (!optionsOpenState.value) FocusRequester.Cancel
                                        else firstChipFocus
                                    }
                                    exit = {
                                        if (optionsOpenState.value) FocusRequester.Cancel
                                        else FocusRequester.Default
                                    }
                                }
                                .focusGroup()
                                .onFocusChanged {
                                    if (it.hasFocus && optionsOpenState.value) {
                                        focusOwner = ShelfFocusOwner.MANAGE
                                    }
                                }
                                .graphicsLayer {
                                    alpha = m
                                    translationX = 40.dp.toPx() * (1f - m)
                                }
                        ) {
                            ShelfOptions(
                                game = game,
                                emulatorLabel = emulatorLabel,
                                driveMode = gameDriveMode,
                                fanMode = gameFanMode,
                                pinned = pinnedLocal,
                                favorite = favorite,
                                playlists = playlists,
                                playlistOpen = playlistOpen,
                                newPlaylistOpen = newPlaylistOpen,
                                newPlaylistName = newPlaylistName,
                                scrollState = optionsScroll,
                                firstChipFocus = firstChipFocus,
                                starFocus = optionsStarFocus,
                                unit = unit,
                                onDriveModeSelected = onDriveModeSelected,
                                onFanModeSelected = onFanModeSelected,
                                onOpenFullDetails = onOpenFullDetails,
                                onPlaylistToggle = { playlistOpen = !playlistOpen },
                                onAddToPlaylist = { id -> onAddToPlaylist(id); playlistOpen = false },
                                onNewPlaylistOpen = { newPlaylistOpen = true },
                                onNewPlaylistName = { newPlaylistName = it },
                                onCreatePlaylist = {
                                    if (newPlaylistName.isNotBlank()) {
                                        onCreatePlaylist(newPlaylistName.trim())
                                        newPlaylistName = ""
                                        newPlaylistOpen = false
                                        playlistOpen = false
                                    }
                                },
                                onChangeEmulator = onChangeEmulator,
                                onPinGame = { pinnedLocal = true; onPinGame() },
                                onToggleFavorite = onToggleFavorite,
                                onChangeArtwork = onChangeArtwork,
                                onScrapeArtwork = onScrapeArtwork,
                                onBrowseArtwork = onBrowseArtwork
                            )
                        }
                    }
                }
                // Gameplay strip: only when a real (non-YouTube)
                // video exists — no fake placeholder; the main
                // column takes the space otherwise. Weights
                // 77:23 in details, 86:14 in options.
                if (video != null) {
                    Box(
                        Modifier
                            .weight(23f - 9f * m)
                            .fillMaxWidth()
                            .padding(start = unit * 2.8f, end = unit * 2.6f, bottom = unit * 0.8f)
                            .clip(RoundedCornerShape(unit * 1.2f))
                            .background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(unit * 1.2f))
                    ) {
                        GamePreviewVideo(url = video, gameId = game.id, modifier = Modifier.fillMaxSize())
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    0.45f to Color.Black.copy(alpha = 0.35f),
                                    0.7f to Color.Transparent
                                )
                            )
                        )
                        Text(
                            "GAMEPLAY",
                            style = mono(unit.value * 0.9f, 600, Color.White.copy(alpha = 0.85f), spacingEm = 0.24f),
                            modifier = Modifier.align(Alignment.TopStart).padding(unit * 1.2f)
                        )
                    }
                }
                // Hints live inside the panel bottom (the art
                // column's base caption owns the screen's
                // bottom-left now).
                ModalHints(
                    shelfHints(optionsOpen, undoPending),
                    Modifier.padding(start = unit * 2.8f, top = unit * 0.6f, bottom = unit * 1.6f)
                )
            }
            // The favorites star lives beside the game title
            // in each state's header (System Note 8) — no
            // top-right circle over the meta columns.
        }
    }
}

/**
 * The details state: header with meta beside the title
 * (star immediately right of the title, System Note 8),
 * About | Milestones as two independently scrolling columns,
 * Play · Mark as beaten · Hide game pinned underneath
 * (System Note 6) — or the Hide Undo bar while its window
 * is open.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ShelfDetails(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    playtimeMinutes: Int,
    beaten: Boolean,
    favorite: Boolean,
    hidden: Boolean,
    undoPending: Boolean,
    aboutScroll: ScrollState,
    milestonesScroll: ScrollState,
    aboutAnchor: FocusRequester,
    milestonesAnchor: FocusRequester,
    playFocus: FocusRequester,
    beatenFocus: FocusRequester,
    hideFocus: FocusRequester,
    starFocus: FocusRequester,
    undoFocus: FocusRequester,
    activeColumn: ShelfColumn,
    unit: Dp,
    unitPx: Float,
    rise: (Float) -> Float,
    onColumnFocus: (ShelfColumn, Boolean) -> Unit,
    onFocusOwner: (ShelfFocusOwner) -> Unit,
    onPlay: () -> Unit,
    onToggleBeaten: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHideToggle: () -> Unit,
    onUndoHide: () -> Unit
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    val aboutActive = activeColumn == ShelfColumn.ABOUT
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = unit * 6.2f)
    ) {
        // Header: eyebrow / title / sub on the left, Genre /
        // Released / Developer on the right. The favorites
        // star sits immediately right of the title (System
        // Note 8) — the title ellipsizes inside its weight
        // so it can never push the star into the meta, and
        // the meta columns keep the full width the old
        // top-right star used to overlap.
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val a = rise(0.1f)
                    alpha = a
                    translationY = (1f - a) * unitPx
                },
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "GAME DETAILS  ·  ${game.system.label.uppercase()}",
                    style = mono(u * 1.05f, 800, coral2, spacingEm = 0.26f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(unit * 0.5f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        game.title,
                        style = riftTitle(u * 3.4f, 800, OverclockedColors.TextPrimary, lineHeight = 1.05f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(unit * 0.9f))
                    ShelfStarCircle(
                        favorite = favorite,
                        unit = unit,
                        focusRequester = starFocus,
                        downTarget = if (aboutActive) aboutAnchor else milestonesAnchor,
                        onToggle = onToggleFavorite,
                        onFocusChanged = { if (it) onFocusOwner(ShelfFocusOwner.STAR) }
                    )
                }
                Spacer(Modifier.height(unit * 0.4f))
                Text(
                    "${game.system.label} · via $emulatorLabel",
                    style = sans(u * 1.35f, 600, OverclockedColors.TextMuted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            val genre = metadata?.displayGenres?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() }
            val released = metadata?.releaseYear?.toString()
                ?: metadata?.releaseDate?.take(4)?.takeIf { it.isNotBlank() }
            val meta = listOfNotNull(
                genre?.let { "Genre" to it },
                released?.let { "Released" to it },
                metadata?.developer?.takeIf { it.isNotBlank() }?.let { "Developer" to it },
                // R2 Bug 17 (Dec 20): folded Switch DLC /
                // update packages surface here — the game
                // lists once in the library, its detail
                // shows what is installed beside it.
                if (game.dlcCount > 0) {
                    "DLC" to if (game.dlcTitles.isNotEmpty()) {
                        game.dlcTitles.joinToString(", ")
                    } else {
                        "${game.dlcCount} pack${if (game.dlcCount == 1) "" else "s"}"
                    }
                } else null,
                if (game.hasUpdate) "Update" to "Installed" else null
            )
            if (meta.isNotEmpty()) {
                Spacer(Modifier.width(unit * 2.6f))
                Row(horizontalArrangement = Arrangement.spacedBy(unit * 2.6f)) {
                    meta.forEach { (key, value) ->
                        Column {
                            Text(
                                key.uppercase(),
                                style = mono(u * 0.95f, 800, OverclockedColors.TextMuted, spacingEm = 0.22f),
                                maxLines = 1
                            )
                            Spacer(Modifier.height(unit * 0.3f))
                            Text(
                                value,
                                style = sans(u * 1.3f, 800, OverclockedColors.TextPrimary),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = unit * 12f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(unit * 1.6f))
        // About | Milestones: weights 1.12 : .88, gap 2.8u.
        // Each column is a focusable anchor; the active
        // column renders at full alpha, the other at .72.
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    val a = rise(0.2f)
                    alpha = a
                    translationY = (1f - a) * unitPx
                }
        ) {
            ShelfAboutColumn(
                game = game,
                metadata = metadata,
                scrollState = aboutScroll,
                anchor = aboutAnchor,
                starFocus = starFocus,
                playFocus = playFocus,
                active = aboutActive,
                unit = unit,
                onFocus = { onColumnFocus(ShelfColumn.ABOUT, it) },
                modifier = Modifier.weight(1.12f)
            )
            Spacer(Modifier.width(unit * 2.8f))
            ShelfMilestonesColumn(
                game = game,
                playtime = playtime,
                playtimeMinutes = playtimeMinutes,
                scrollState = milestonesScroll,
                anchor = milestonesAnchor,
                starFocus = starFocus,
                playFocus = playFocus,
                active = !aboutActive,
                unit = unit,
                onFocus = { onColumnFocus(ShelfColumn.MILESTONES, it) },
                modifier = Modifier.weight(0.88f)
            )
        }
        // Pinned actions: Play · Mark as beaten · Hide game
        // (System Note 6) — every other action lives in the
        // Y manage layer. While Hide's Undo window is open
        // the row becomes the Undo bar.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = unit * 1.2f, bottom = unit * 1.2f)
                .graphicsLayer {
                    val a = rise(0.3f)
                    alpha = a
                    translationY = (1f - a) * unitPx
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (undoPending) {
                Icon(
                    CcIcons.EyeOff, contentDescription = null,
                    tint = coral2, modifier = Modifier.size(unit * 1.8f)
                )
                Spacer(Modifier.width(unit * 0.8f))
                Text(
                    "${game.title} hidden",
                    style = sans(u * 1.35f, 700, OverclockedColors.TextPrimary),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(unit * 0.9f))
                ShelfPill(
                    label = "Undo",
                    pressed = false,
                    unit = unit,
                    modifier = Modifier
                        .focusRequester(undoFocus)
                        .onFocusChanged { if (it.isFocused) onFocusOwner(ShelfFocusOwner.UNDO) },
                    onClick = onUndoHide
                )
            } else {
                Row(
                    Modifier
                        .focusRequester(playFocus)
                        .focusProperties {
                            up = if (aboutActive) aboutAnchor else milestonesAnchor
                        }
                        .onFocusChanged { if (it.isFocused) onFocusOwner(ShelfFocusOwner.PLAY) }
                        .glow(accent.copy(alpha = 0.40f), unit * 1.4f, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .focusOutline()
                        .clickable(onClick = onPlay)
                        .padding(horizontal = unit * 2.2f, vertical = unit * 1.1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.PlayArrow, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(unit * 1.8f)
                    )
                    Spacer(Modifier.width(unit * 0.6f))
                    Text("Play", style = sans(u * 1.4f, 800, Color.White))
                }
                Spacer(Modifier.width(unit * 0.9f))
                ShelfPill(
                    label = if (beaten) "Beaten" else "Mark as beaten",
                    pressed = beaten,
                    unit = unit,
                    modifier = Modifier
                        .focusRequester(beatenFocus)
                        .focusProperties {
                            up = if (aboutActive) aboutAnchor else milestonesAnchor
                        }
                        .onFocusChanged { if (it.isFocused) onFocusOwner(ShelfFocusOwner.BEATEN) },
                    onClick = onToggleBeaten
                )
                Spacer(Modifier.width(unit * 0.9f))
                ShelfPill(
                    label = if (hidden) "Unhide game" else "Hide game",
                    pressed = false,
                    unit = unit,
                    modifier = Modifier
                        .focusRequester(hideFocus)
                        .focusProperties {
                            up = if (aboutActive) aboutAnchor else milestonesAnchor
                        }
                        .onFocusChanged { if (it.isFocused) onFocusOwner(ShelfFocusOwner.HIDE) },
                    onClick = onHideToggle
                )
            }
            if (!undoPending) Spacer(Modifier.weight(1f))
            if (!undoPending) {
                val yName = controllerKeyName("Y", LocalControllerType.current)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = ShelfStarYellow)) { append(yName) }
                        append(" for full details, playlist, emulator, pin & manage")
                    },
                    style = sans(u * 1.15f, 600, OverclockedColors.TextMuted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(unit * 2f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HintGlyph("D-padLR", OverclockedColors.TextMuted, size = unit * 2.6f, fontSp = u * 1.15f)
                    Text(
                        " column",
                        style = sans(u * 1.15f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Column label row + divider, shared by both columns. */
@Composable
private fun ShelfColumnLabel(
    label: String,
    right: String?,
    showDpadGlyph: Boolean,
    active: Boolean,
    unit: Dp
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = mono(
                u * 0.95f, 800,
                if (active) coral2 else OverclockedColors.TextMuted,
                spacingEm = 0.24f
            ),
            maxLines = 1
        )
        Spacer(Modifier.weight(1f))
        if (showDpadGlyph) {
            HintGlyph("D-padLR", ShelfStarYellow, size = unit * 2.4f, fontSp = u * 0.95f)
        } else if (right != null) {
            Text(
                right,
                style = sans(
                    u * 0.95f, 800,
                    if (active) ShelfStarYellow else OverclockedColors.TextMuted
                ),
                maxLines = 1
            )
        }
    }
    Spacer(Modifier.height(unit * 0.7f))
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(if (active) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f))
    )
    Spacer(Modifier.height(unit * 1f))
}

/** The About column: description text in its own scroll. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ShelfAboutColumn(
    game: GameEntry,
    metadata: GameMetadata?,
    scrollState: ScrollState,
    anchor: FocusRequester,
    starFocus: FocusRequester,
    playFocus: FocusRequester,
    active: Boolean,
    unit: Dp,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val u = unit.value
    val aboutText = when {
        metadata?.description != null -> metadata.description
        metadata == null -> "Fetching details from ScreenScraper..."
        else -> "No description yet. Add a ScreenScraper login in Settings, Metadata sources, to fetch one."
    }
    Column(
        modifier
            .fillMaxHeight()
            .graphicsLayer { alpha = if (active) 1f else 0.72f }
            .onFocusChanged { onFocus(it.isFocused) }
            .focusRequester(anchor)
            .focusProperties {
                up = starFocus
                down = playFocus
            }
            .focusable()
    ) {
        ShelfColumnLabel(
            label = "ABOUT",
            right = null,
            showDpadGlyph = active,
            active = active,
            unit = unit
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(end = unit * 1f)
            ) {
                Text(
                    aboutText,
                    style = sans(u * 1.38f, 500, Color(0xFFDDD9E0), lineHeight = 1.6f)
                )
                Spacer(Modifier.height(unit * 1.6f))
            }
            if (scrollState.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(unit * 3.2f)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, ShelfPanelSolid)))
                )
            }
        }
    }
}

/**
 * The Milestones column: summary card (v1 richness, kept
 * above the rows) then the per-game milestone rows.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ShelfMilestonesColumn(
    game: GameEntry,
    playtime: PlaytimeEntry?,
    playtimeMinutes: Int,
    scrollState: ScrollState,
    anchor: FocusRequester,
    starFocus: FocusRequester,
    playFocus: FocusRequester,
    active: Boolean,
    unit: Dp,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    val milestones = remember(game.id, playtime) { Milestones.forGame(playtime, game.title) }
    val next = milestones.firstOrNull { !it.unlocked }
    val doneCount = milestones.count { it.unlocked }
    Row(
        modifier
            .fillMaxHeight()
            .graphicsLayer { alpha = if (active) 1f else 0.72f }
            .onFocusChanged { onFocus(it.isFocused) }
            .focusRequester(anchor)
            .focusProperties {
                up = starFocus
                down = playFocus
            }
            .focusable()
    ) {
        // Start divider + 2.8u start padding.
        Box(
            Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.10f))
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = unit * 2.8f)
        ) {
            ShelfColumnLabel(
                label = "MILESTONES",
                right = "$doneCount / ${milestones.size}",
                showDpadGlyph = false,
                active = active,
                unit = unit
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(end = unit * 1f)
                ) {
                    // Summary card: hours played + progress to
                    // the next milestone (v1).
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A22).copy(alpha = 0.70f), RoundedCornerShape(unit * 1.2f))
                            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(unit * 1.2f))
                            .padding(horizontal = unit * 1.4f, vertical = unit * 1.1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                when {
                                    playtimeMinutes >= 60 -> "${playtimeMinutes / 60}h"
                                    playtimeMinutes > 0 -> "${playtimeMinutes}m"
                                    else -> "0h"
                                },
                                style = sans(u * 2.2f, 800, OverclockedColors.TextPrimary)
                            )
                            Text("played", style = sans(u * 1.1f, 600, OverclockedColors.TextMuted))
                        }
                        Spacer(Modifier.width(unit * 1.6f))
                        Column(Modifier.weight(1f)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (next != null) {
                                        "Progress to next · NEXT AT ${shelfNextLabel(next)}"
                                    } else "All milestones unlocked",
                                    style = sans(u * 1.15f, 600, OverclockedColors.TextMuted),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(unit * 0.8f))
                                Text(
                                    "${((next?.progressFraction ?: 1f) * 100).roundToInt()}%",
                                    style = sans(u * 1.2f, 800, coral2)
                                )
                            }
                            Spacer(Modifier.height(unit * 0.5f))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(unit * 0.6f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.13f))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((next?.progressFraction ?: 1f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(listOf(accent.copy(alpha = 0.72f), accent)),
                                            RoundedCornerShape(999.dp)
                                        )
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(unit * 1.2f))
                    milestones.forEach { state ->
                        ShelfMilestoneRow(state = state, isNext = state == next, unit = unit)
                        Spacer(Modifier.height(unit * 0.9f))
                    }
                    Spacer(Modifier.height(unit * 1.6f))
                }
                if (scrollState.canScrollForward) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(unit * 3.2f)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, ShelfPanelSolid)))
                    )
                }
            }
        }
    }
}

/** One milestone row: icon tile, name + sub, right-hand state. */
@Composable
private fun ShelfMilestoneRow(
    state: Milestones.State,
    isNext: Boolean,
    unit: Dp
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    val done = state.unlocked
    val inProgress = !done && state.progressFraction > 0f
    val tileShape = RoundedCornerShape(unit * 0.7f)
    Row(
        Modifier.fillMaxWidth().padding(vertical = unit * 0.4f),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(unit * 2.3f)
                .then(if (done) Modifier.glow(accent.copy(alpha = 0.30f), unit * 1f, tileShape) else Modifier)
                .background(
                    when {
                        done -> accent.copy(alpha = 0.22f)
                        inProgress -> accent.copy(alpha = 0.10f)
                        else -> Color.White.copy(alpha = 0.05f)
                    },
                    tileShape
                )
                .border(
                    1.dp,
                    when {
                        done -> accent
                        inProgress -> accent.copy(alpha = 0.55f)
                        else -> Color.White.copy(alpha = 0.14f)
                    },
                    tileShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                when {
                    done -> CcIcons.Check
                    isNext -> CcIcons.Star
                    else -> CcIcons.Lock
                },
                contentDescription = null,
                tint = if (done || inProgress) coral2 else OverclockedColors.TextMuted,
                modifier = Modifier.size(unit * 1.3f)
            )
        }
        Spacer(Modifier.width(unit * 1.1f))
        Column(Modifier.weight(1f)) {
            Text(
                state.def.title,
                style = sans(
                    u * 1.22f, 800,
                    if (done || inProgress) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.2f))
            Text(
                state.def.description,
                style = sans(u * 1.05f, 600, OverclockedColors.TextMuted),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (inProgress) {
                Spacer(Modifier.height(unit * 0.5f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(unit * 0.42f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(state.progressFraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(accent, RoundedCornerShape(999.dp))
                    )
                }
            }
        }
        Spacer(Modifier.width(unit * 0.8f))
        Text(
            when {
                done -> "✓"
                inProgress -> "${(state.progressFraction * 100).roundToInt()}%"
                else -> "—"
            },
            style = sans(
                u * 1.22f, 800,
                if (done) ShelfStarYellow else OverclockedColors.TextMuted
            ),
            maxLines = 1
        )
    }
}

/** "NEXT AT" label for the next per-game milestone, in its own unit. */
private fun shelfNextLabel(state: Milestones.State): String = when (state.def.kind) {
    Milestones.Kind.MINUTES_ONE_GAME, Milestones.Kind.LONGEST_SESSION_ONE_GAME -> {
        val hours = state.def.threshold / 60f
        if (hours % 1f == 0f) "${hours.toInt()}H" else "${(hours * 10).roundToInt() / 10f}H"
    }
    Milestones.Kind.SESSIONS_ONE_GAME -> "${state.def.threshold} SESSIONS"
    else -> state.remainingText.uppercase().ifBlank { state.def.title.uppercase() }
}

/**
 * The favorites star circle, seated immediately right of
 * the game title (System Note 8): same toggle, filled
 * state, and focus behaviour as the old top-right circle,
 * without ever covering Genre / Released / Developer.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ShelfStarCircle(
    favorite: Boolean,
    unit: Dp,
    focusRequester: FocusRequester,
    downTarget: FocusRequester,
    onToggle: () -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    Box(
        Modifier
            .size(unit * 3.4f)
            .focusRequester(focusRequester)
            .focusProperties { down = downTarget }
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .then(
                if (favorite) Modifier.glow(ShelfStarYellow.copy(alpha = 0.35f), unit * 1.2f, CircleShape)
                else Modifier
            )
            .clip(CircleShape)
            .background(if (favorite) ShelfStarYellow else Color(0x8C0C0C10))
            .border(
                1.dp,
                if (favorite) ShelfStarYellow.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.38f),
                CircleShape
            )
            .focusOutline()
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Star, contentDescription = null,
            tint = if (favorite) ShelfPanelSolid else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(unit * 1.9f)
        )
    }
}

/** One action pill of the details state (pressed = accent-tinted). Internal: Console Shelf reuses it. */
@Composable
internal fun ShelfPill(
    label: String,
    pressed: Boolean,
    value: String? = null,
    unit: Dp = 10.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .graphicsLayer {
                val s = if (focused) 1.045f else 1f
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(999.dp))
            .background(if (pressed) accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                when {
                    focused -> Color.White
                    pressed -> accent.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.30f)
                },
                RoundedCornerShape(999.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = unit * 1.8f, vertical = unit * 1.1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = sans(unit.value * 1.35f, 800, if (pressed) coral2 else OverclockedColors.TextPrimary)
        )
        if (value != null) {
            Spacer(Modifier.width(unit * 0.7f))
            Text(
                value,
                style = sans(unit.value * 1.3f, 800, coral2),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The Y manage layer (System Note 7): Performance profile
 * rows + Manage grid (with the playlist picker under it).
 * Hide game lives on the detail's primary row now (System
 * Note 6), not in this grid. Art column, gameplay strip
 * and the title star persist around it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfOptions(
    game: GameEntry,
    emulatorLabel: String,
    driveMode: ClusterTune.DriveMode?,
    fanMode: GameFanMode?,
    pinned: Boolean,
    favorite: Boolean,
    playlists: List<Playlist>,
    playlistOpen: Boolean,
    newPlaylistOpen: Boolean,
    newPlaylistName: String,
    scrollState: ScrollState,
    firstChipFocus: FocusRequester,
    starFocus: FocusRequester,
    unit: Dp,
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit,
    onFanModeSelected: (GameFanMode?) -> Unit,
    onOpenFullDetails: () -> Unit,
    onPlaylistToggle: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onNewPlaylistOpen: () -> Unit,
    onNewPlaylistName: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onToggleFavorite: () -> Unit,
    onChangeArtwork: () -> Unit,
    onScrapeArtwork: () -> Unit,
    onBrowseArtwork: () -> Unit
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = unit * 5.9f, end = unit * 1.4f, bottom = unit * 1.2f)
    ) {
        Text(
            "OPTIONS  ·  ${game.system.label.uppercase()}",
            style = mono(u * 1.05f, 800, coral2, spacingEm = 0.26f),
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(unit * 0.5f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                game.title,
                style = riftTitle(u * 2.5f, 800, OverclockedColors.TextPrimary, lineHeight = 1.05f),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(unit * 0.9f))
            ShelfStarCircle(
                favorite = favorite,
                unit = unit,
                focusRequester = starFocus,
                downTarget = firstChipFocus,
                onToggle = onToggleFavorite,
                onFocusChanged = {}
            )
        }
        Spacer(Modifier.height(unit * 1.6f))
        Text(
            "PERFORMANCE PROFILE",
            style = mono(u * 0.95f, 800, OverclockedColors.TextMuted, spacingEm = 0.24f)
        )
        Spacer(Modifier.height(unit * 0.8f))
        ShelfChipRow(
            label = "Drive mode",
            sub = "CPU / GPU profile",
            options = listOf("Default" to null) + ClusterTune.DriveMode.entries.map { it.label to it },
            selected = driveMode,
            firstFocus = firstChipFocus,
            unit = unit,
            onSelect = onDriveModeSelected
        )
        Spacer(Modifier.height(unit * 0.8f))
        ShelfChipRow(
            label = "Fan mode",
            sub = "Cooling profile",
            options = listOf("Global" to null) + GameFanMode.entries.map { it.label to it },
            selected = fanMode,
            firstFocus = null,
            unit = unit,
            onSelect = onFanModeSelected
        )
        Spacer(Modifier.height(unit * 1.8f))
        Text(
            "MANAGE",
            style = mono(u * 0.95f, 800, OverclockedColors.TextMuted, spacingEm = 0.24f)
        )
        Spacer(Modifier.height(unit * 0.8f))
        val rows = listOf(
            ShelfManageData(CcIcons.Info, "Full details", null, false, onOpenFullDetails),
            ShelfManageData(CcIcons.ListIcon, "Add to playlist", null, false, onPlaylistToggle)
                .apply { active = playlistOpen },
            ShelfManageData(CcIcons.Hz, "Change emulator", emulatorLabel.uppercase(), false, onChangeEmulator),
            ShelfManageData(CcIcons.Pin, "Pin to home", if (pinned) "Pinned" else "Off", false, onPinGame),
            ShelfManageData(CcIcons.ImageIcon, "Change artwork", null, false, onChangeArtwork),
            ShelfManageData(Icons.Filled.Search, "Scrape artwork", null, false, onScrapeArtwork),
            ShelfManageData(CcIcons.GridIcon, "Browse artwork", null, false, onBrowseArtwork)
            // Hide game is promoted to the detail's primary
            // row (System Note 6) — one obvious spot, not
            // duplicated here.
        )
        rows.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(unit * 0.8f)) {
                pair.forEach { row -> ShelfManageRow(row, Modifier.weight(1f), unit) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(unit * 0.8f))
        }
        // Playlist picker (moved here from the v1 details
        // state; Y/B close it before stepping back).
        AnimatedVisibility(
            visible = playlistOpen,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                expandVertically(tween(280, easing = ShelfShiftEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                shrinkVertically(tween(240, easing = ShelfShiftEasing))
        ) {
            Column(
                Modifier
                    .padding(top = unit * 0.4f)
                    .fillMaxWidth()
                    .background(Color(0xFF1A1A22).copy(alpha = 0.92f), RoundedCornerShape(unit * 1.2f))
                    .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(unit * 1.2f))
                    .padding(unit * 1f)
            ) {
                Text(
                    "ADD TO PLAYLIST",
                    style = mono(u * 1f, 600, OverclockedColors.TextMuted, spacingEm = 0.22f)
                )
                Spacer(Modifier.height(unit * 0.6f))
                playlists.forEach { playlist ->
                    val inPlaylist = game.id in playlist.gameIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(unit * 0.9f))
                            .focusOutline()
                            .clickable { if (!inPlaylist) onAddToPlaylist(playlist.id) }
                            .padding(horizontal = unit * 1f, vertical = unit * 0.8f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            playlist.name,
                            style = sans(u * 1.35f, 700, OverclockedColors.TextPrimary),
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (inPlaylist) Icon(
                            CcIcons.Check, contentDescription = null,
                            tint = accent, modifier = Modifier.size(unit * 1.6f)
                        )
                    }
                }
                if (newPlaylistOpen) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            StableTextField(
                                value = newPlaylistName,
                                onValueChange = onNewPlaylistName,
                                label = "Playlist name"
                            )
                        }
                        Spacer(Modifier.width(unit * 0.8f))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (newPlaylistName.isNotBlank()) accent else Color.White.copy(alpha = 0.08f))
                                .focusOutline()
                                .clickable(onClick = onCreatePlaylist)
                                .padding(horizontal = unit * 1.6f, vertical = unit * 0.9f)
                        ) {
                            Text("Create", style = sans(u * 1.3f, 800, Color.White))
                        }
                    }
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(unit * 0.9f))
                            .focusOutline()
                            .clickable(onClick = onNewPlaylistOpen)
                            .padding(horizontal = unit * 1f, vertical = unit * 0.8f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            CcIcons.Plus, contentDescription = null,
                            tint = accent, modifier = Modifier.size(unit * 1.5f)
                        )
                        Spacer(Modifier.width(unit * 0.7f))
                        Text("New playlist…", style = sans(u * 1.35f, 700, coral2))
                    }
                }
            }
        }
        Spacer(Modifier.height(unit * 1.4f))
    }
}

/** One performance row: label + right-aligned option pills. Internal: Console Shelf reuses it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ShelfChipRow(
    label: String,
    sub: String,
    options: List<Pair<String, T?>>,
    selected: T?,
    firstFocus: FocusRequester?,
    unit: Dp = 10.dp,
    onSelect: (T?) -> Unit
) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    val driveChips = label.contains("Drive", ignoreCase = true) || label.contains("profile", ignoreCase = true)
    val chipShape = if (driveChips) com.overclocked.launcher.ui.theme.ClusterTuneChipShape else RoundedCornerShape(999.dp)
    val rowShape = if (driveChips) com.overclocked.launcher.ui.theme.ClusterTuneCardShape else RoundedCornerShape(unit * 1.2f)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1A22).copy(alpha = 0.70f), rowShape)
            .border(1.dp, Color.White.copy(alpha = 0.11f), rowShape)
            .padding(horizontal = unit * 1.3f, vertical = unit * 0.9f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = sans(u * 1.4f, 800, OverclockedColors.TextPrimary), maxLines = 1)
            Text(sub, style = sans(u * 1.1f, 600, OverclockedColors.TextMuted), maxLines = 1)
        }
        Spacer(Modifier.width(unit * 1.2f))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(unit * 0.6f, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(unit * 0.6f)
        ) {
            options.forEachIndexed { index, (text, value) ->
                val isSelected = value == selected
                var focused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .then(if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                        .graphicsLayer {
                            val s = if (focused) 1.06f else 1f
                            scaleX = s; scaleY = s
                        }
                        .then(
                            if (isSelected) Modifier.glow(accent.copy(alpha = 0.35f), unit * 1f, chipShape)
                            else Modifier
                        )
                        .background(
                            if (isSelected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                            chipShape
                        )
                        .border(
                            1.dp,
                            when {
                                focused -> Color.White
                                isSelected -> accent
                                else -> Color.White.copy(alpha = 0.16f)
                            },
                            chipShape
                        )
                        .clip(chipShape)
                        .onFocusChanged { focused = it.isFocused }
                        .focusOutline()
                        .clickable { onSelect(value) }
                        .padding(horizontal = unit * 1.2f, vertical = unit * 0.6f)
                ) {
                    Text(
                        text,
                        style = sans(
                            u * 1.2f, 700,
                            if (isSelected) coral2 else OverclockedColors.TextPrimary.copy(alpha = 0.85f)
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Internal: Console Shelf reuses it. */
internal class ShelfManageData(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val value: String?,
    val danger: Boolean,
    val onClick: () -> Unit
) {
    /** Highlighted state (e.g. its picker is open). */
    var active: Boolean = false
}

/** Internal: Console Shelf reuses it. */
@Composable
internal fun ShelfManageRow(data: ShelfManageData, modifier: Modifier = Modifier, unit: Dp = 10.dp) {
    val accent = LocalAccentColor.current
    val coral2 = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.72f)
    val u = unit.value
    var focused by remember { mutableStateOf(false) }
    val highlighted = focused || data.active
    Row(
        modifier
            .graphicsLayer { translationX = if (focused) (unit * 0.5f).toPx() else 0f }
            .background(
                if (highlighted) accent.copy(alpha = 0.13f) else Color(0xFF1A1A22).copy(alpha = 0.70f),
                RoundedCornerShape(unit * 1.2f)
            )
            .border(
                1.dp,
                if (highlighted) accent.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.11f),
                RoundedCornerShape(unit * 1.2f)
            )
            .clip(RoundedCornerShape(unit * 1.2f))
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .clickable(onClick = data.onClick)
            .padding(horizontal = unit * 1.3f, vertical = unit * 1.1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            data.icon, contentDescription = null,
            tint = if (data.danger) coral2 else OverclockedColors.TextMuted,
            modifier = Modifier.size(unit * 1.7f)
        )
        Spacer(Modifier.width(unit * 0.9f))
        Text(
            data.label,
            style = sans(u * 1.35f, 700, if (data.danger) coral2 else OverclockedColors.TextPrimary),
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (data.value != null) {
            Box(
                Modifier
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .padding(horizontal = unit * 0.9f, vertical = unit * 0.3f)
            ) {
                Text(
                    data.value,
                    style = sans(u * 1.1f, 700, coral2),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Icon(
                CcIcons.ChevRight, contentDescription = null,
                tint = OverclockedColors.TextMuted, modifier = Modifier.size(unit * 1.5f)
            )
        }
    }
}

/** 0.6.0 dual screen: Shelf Shift V2 publishes the open game and its manage actions. */
@Composable
private fun DualShelfShiftScene(
    game: GameEntry,
    hero: com.overclocked.launcher.data.DualHero,
    beaten: Boolean,
    hidden: Boolean,
    resumable: Boolean,
    emulatorLabel: String,
    rating: Double?,
    milestoneLine: String?,
    onPlay: () -> Unit,
    onToggleBeaten: () -> Unit,
    onHide: () -> Unit,
    onDetails: () -> Unit,
) {
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val owner = remember { Any() }
    val play by rememberUpdatedState(onPlay)
    val beatenCb by rememberUpdatedState(onToggleBeaten)
    val hide by rememberUpdatedState(onHide)
    val details by rememberUpdatedState(onDetails)
    val scene = if (!dualActive) null else com.overclocked.launcher.data.DualScene.ShelfShiftDetail(
        game = hero,
        beaten = beaten,
        hidden = hidden,
        resumable = resumable,
        emulatorLabel = emulatorLabel,
        rating = rating,
        milestoneLine = milestoneLine,
        onPlay = { play() },
        onToggleBeaten = { beatenCb() },
        onHide = { hide() },
        onDetails = { details() },
    )
    androidx.compose.runtime.SideEffect {
        if (scene != null) com.overclocked.launcher.data.DualScreenBus.claim(owner, scene)
        else com.overclocked.launcher.data.DualScreenBus.release(owner)
    }
    DisposableEffect(owner) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.release(owner) }
    }
}
