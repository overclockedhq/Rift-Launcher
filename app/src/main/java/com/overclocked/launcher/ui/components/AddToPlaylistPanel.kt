package com.overclocked.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.volume.VolumeSession
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PanelEase = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val CloseEase = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
private val PanelBg = Color(0xFF121116)
private val PanelText = Color(0xFFF2F1F5)
private val PanelMuted = Color(0xFF8F8D99)
private val PanelLine = Color.White.copy(alpha = 0.08f)
private val HintA = Color(0xFF75C99A)
private val InvalidFill = Color(0xFF2B282F)
private val InvalidLabel = Color(0xFFC5C1CB)
private val ErrorText = Color(0xFFF08A85)
private val DarkOnAccent = Color(0xFF171116)
private val CheckIdle = Color(0xFF777482)
private val NumMuted = Color(0xFF777482)
private val LinkIdle = Color(0xFFD5D2DC)
private val ConfirmSub = Color(0xFFD0CED7)

sealed class AddToPlaylistCreateResult {
    data class Created(val playlist: Playlist) : AddToPlaylistCreateResult()
    data class Duplicate(val playlist: Playlist) : AddToPlaylistCreateResult()
    data object Failed : AddToPlaylistCreateResult()
}

data class AddToPlaylistConfirm(
    val added: Boolean,
    val playlistName: String,
    val nonce: Int,
)

/**
 * Snapshot state for the Add to playlist panel. Held by the caller so
 * launcher lambdas do not capture a pile of locals.
 */
@Stable
class AddToPlaylistPanelState {
    var draft by mutableStateOf("")
    var attempted by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var saveError by mutableStateOf<String?>(null)
    var confirm by mutableStateOf<AddToPlaylistConfirm?>(null)
    var focusId by mutableStateOf("name")
    var editing by mutableStateOf(false)
    var lastPlaylistFocus by mutableStateOf<String?>(null)
    var insertedId by mutableStateOf<String?>(null)
    var shakeTick by mutableIntStateOf(0)
    var pendingMembership by mutableStateOf<Map<String, Boolean>>(emptyMap())
    var confirmNonce by mutableIntStateOf(0)

    fun contains(playlist: Playlist, gameId: String): Boolean =
        pendingMembership[playlist.id] ?: (gameId in playlist.gameIds)

    fun gameCount(playlist: Playlist, gameId: String): Int {
        val pending = pendingMembership[playlist.id] ?: return playlist.gameIds.size
        val has = gameId in playlist.gameIds
        return when {
            pending && !has -> playlist.gameIds.size + 1
            !pending && has -> (playlist.gameIds.size - 1).coerceAtLeast(0)
            else -> playlist.gameIds.size
        }
    }
}

/**
 * Sally Add to playlist panel. 1920 canvas, scaled with [canvasPx].
 * Checking a row adds the game; unchecking removes it. The panel stays
 * open until B / Back.
 */
@Composable
fun AddToPlaylistPanel(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    playlists: List<Playlist>,
    onToggle: suspend (Playlist, Boolean) -> Boolean,
    onCreate: suspend (String) -> AddToPlaylistCreateResult,
    onDismiss: () -> Unit,
    state: AddToPlaylistPanelState = remember { AddToPlaylistPanelState() },
    previewSettled: Boolean = false,
    previewFocus: String? = null,
    previewDraft: String? = null,
    previewConfirm: AddToPlaylistConfirm? = null,
    previewTimeMs: Float? = null,
    previewCloseMs: Float? = null,
    previewReduced: Boolean = false,
    previewHome: ImageBitmap? = null,
) {
    val inspection = LocalInspectionMode.current
    val preview = previewSettled || inspection || previewTimeMs != null || previewCloseMs != null
    val body: @Composable () -> Unit = {
        AddToPlaylistBody(
            game, emulatorLabel, boxArt, playlists, onToggle, onCreate, onDismiss, state,
            preview, previewSettled || (inspection && previewTimeMs == null && previewCloseMs == null),
            previewFocus, previewDraft, previewConfirm, previewTimeMs, previewCloseMs, previewReduced, previewHome,
        )
    }
    if (preview) body()
    else Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { body() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AddToPlaylistBody(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    playlists: List<Playlist>,
    onToggle: suspend (Playlist, Boolean) -> Boolean,
    onCreate: suspend (String) -> AddToPlaylistCreateResult,
    onDismiss: () -> Unit,
    state: AddToPlaylistPanelState,
    preview: Boolean,
    settled: Boolean,
    previewFocus: String?,
    previewDraft: String?,
    previewConfirm: AddToPlaylistConfirm?,
    previewTimeMs: Float?,
    previewCloseMs: Float?,
    previewReduced: Boolean,
    previewHome: ImageBitmap?,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current || previewReduced || VolumeSession.reducedMotion()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val fieldRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var closing by remember { mutableStateOf(previewCloseMs != null) }
    var clock by remember { mutableFloatStateOf(previewTimeMs ?: previewCloseMs ?: if (settled) 2000f else 0f) }
    var pressed by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(previewDraft ?: state.draft)) }
    var lastSent by remember { mutableStateOf(field.text) }
    val onAccent = accent.onAccentFill()

    LaunchedEffect(previewDraft) {
        if (previewDraft != null) {
            field = TextFieldValue(previewDraft, TextRange(previewDraft.length))
            state.draft = previewDraft
        }
    }
    var primed by remember { mutableStateOf(previewFocus != null) }
    LaunchedEffect(previewFocus, playlists) {
        if (previewFocus != null) {
            state.focusId = previewFocus
            primed = true
        } else if (!primed) {
            state.focusId = if (playlists.isNotEmpty()) "p:${playlists.first().id}" else "name"
            primed = true
        }
    }
    LaunchedEffect(previewConfirm) {
        if (previewConfirm != null) state.confirm = previewConfirm
    }
    LaunchedEffect(playlists) {
        val next = state.pendingMembership.filter { (id, want) ->
            val playlist = playlists.firstOrNull { it.id == id } ?: return@filter true
            (game.id in playlist.gameIds) != want
        }
        if (next.size != state.pendingMembership.size) state.pendingMembership = next
    }

    LaunchedEffect(previewTimeMs, previewCloseMs, settled, reduce) {
        if (previewTimeMs != null || previewCloseMs != null || settled) {
            clock = previewTimeMs ?: previewCloseMs ?: 2000f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            clock = (now - start) / 1_000_000f
            if (!closing && clock >= 1600f) break
        }
    }
    LaunchedEffect(closing) {
        if (!closing || preview) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            clock = (now - start) / 1_000_000f
            if (clock >= if (reduce) 100f else 220f) break
        }
        onDismiss()
    }
    LaunchedEffect(state.confirm?.nonce) {
        val shown = state.confirm ?: return@LaunchedEffect
        delay(2400)
        if (state.confirm?.nonce == shown.nonce) state.confirm = null
    }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }

    fun requestClose() {
        if (closing) return
        if (state.editing) {
            state.editing = false
            keyboard?.hide()
            return
        }
        if (preview) {
            onDismiss()
            return
        }
        clock = 0f
        closing = true
    }

    fun showConfirm(added: Boolean, name: String) {
        state.confirmNonce += 1
        state.confirm = AddToPlaylistConfirm(added, name, state.confirmNonce)
    }

    fun toggle(playlist: Playlist) {
        if (state.busy) return
        val add = !state.contains(playlist, game.id)
        state.pendingMembership = state.pendingMembership + (playlist.id to add)
        state.busy = true
        scope.launch {
            val ok = runCatching { onToggle(playlist, add) }.getOrDefault(false)
            state.busy = false
            if (ok) showConfirm(add, playlist.name)
            else state.pendingMembership = state.pendingMembership - playlist.id
        }
    }

    fun create() {
        if (state.busy) return
        state.attempted = true
        val name = state.draft.trim()
        if (!AddToPlaylistLogic.isValidName(name, playlists)) {
            state.shakeTick += 1
            state.focusId = "name"
            state.editing = true
            runCatching { fieldRequester.requestFocus() }
            keyboard?.show()
            return
        }
        state.busy = true
        scope.launch {
            when (val result = runCatching { onCreate(name) }.getOrDefault(AddToPlaylistCreateResult.Failed)) {
                is AddToPlaylistCreateResult.Created -> {
                    state.draft = ""
                    field = TextFieldValue("")
                    lastSent = ""
                    state.attempted = false
                    state.saveError = null
                    state.editing = false
                    keyboard?.hide()
                    state.insertedId = result.playlist.id
                    state.focusId = "p:${result.playlist.id}"
                    state.lastPlaylistFocus = state.focusId
                    showConfirm(true, result.playlist.name)
                }
                is AddToPlaylistCreateResult.Duplicate -> {
                    state.saveError = null
                    state.shakeTick += 1
                    state.focusId = "name"
                }
                AddToPlaylistCreateResult.Failed -> {
                    state.saveError = "Couldn't save this playlist. Try again."
                    state.shakeTick += 1
                }
            }
            state.busy = false
        }
    }

    fun useSuggestion(name: String) {
        state.draft = name
        field = TextFieldValue(name, TextRange(name.length))
        lastSent = name
        state.attempted = false
        state.saveError = null
        state.focusId = "create"
        state.editing = false
        keyboard?.hide()
    }

    fun goToDuplicate() {
        val dup = AddToPlaylistLogic.duplicateOf(state.draft, playlists) ?: return
        state.draft = ""
        field = TextFieldValue("")
        lastSent = ""
        state.attempted = false
        state.focusId = "p:${dup.id}"
        state.editing = false
        keyboard?.hide()
    }

    fun startEditing() {
        state.focusId = "name"
        state.editing = true
        runCatching { fieldRequester.requestFocus() }
        keyboard?.show()
    }

    val suggestions = AddToPlaylistLogic.suggestions(playlists)
    val duplicate = AddToPlaylistLogic.duplicateOf(state.draft, playlists)
    val valid = AddToPlaylistLogic.isValidName(state.draft, playlists)
    val members = playlists.filter { state.contains(it, game.id) }

    fun rightIds(): List<String> = buildList {
        add("name")
        if (duplicate != null) add("duplicate")
        suggestions.indices.forEach { add("s$it") }
        add("create")
    }

    fun leftIds(): List<String> = playlists.map { "p:${it.id}" }

    fun activate() {
        val id = state.focusId
        when {
            id.startsWith("p:") -> playlists.firstOrNull { "p:${it.id}" == id }?.let { toggle(it) }
            id == "name" -> startEditing()
            id == "create" -> {
                pressed = true
                create()
            }
            id == "duplicate" -> goToDuplicate()
            id.startsWith("s") -> suggestions.getOrNull(id.drop(1).toIntOrNull() ?: -1)?.let { useSuggestion(it) }
        }
    }

    fun move(dir: String) {
        val left = leftIds()
        val right = rightIds()
        val id = state.focusId
        val onLeft = id in left
        if (dir == "up" || dir == "down") {
            val delta = if (dir == "down") 1 else -1
            if (onLeft) {
                val i = left.indexOf(id).coerceAtLeast(0)
                state.focusId = left[(i + delta).coerceIn(0, left.lastIndex.coerceAtLeast(0))]
                state.lastPlaylistFocus = state.focusId
            } else if (id.startsWith("s")) {
                if (dir == "down") state.focusId = "create"
                else state.focusId = if (duplicate != null) "duplicate" else "name"
            } else if (dir == "down" && (id == "name" || id == "duplicate")) {
                state.focusId = right.firstOrNull { it.startsWith("s") } ?: "create"
            } else if (dir == "up" && id == "create") {
                state.focusId = right.firstOrNull { it.startsWith("s") } ?: if (duplicate != null) "duplicate" else "name"
            } else {
                val i = right.indexOf(id).coerceAtLeast(0)
                state.focusId = right[(i + delta).coerceIn(0, right.lastIndex)]
            }
        } else if (dir == "right") {
            if (onLeft) state.focusId = "name"
            else if (id.startsWith("s")) {
                val next = "s${(id.drop(1).toIntOrNull() ?: 0) + 1}"
                if (next in right) state.focusId = next
            }
        } else if (dir == "left") {
            if (id.startsWith("s") && id != "s0") {
                state.focusId = "s${(id.drop(1).toIntOrNull() ?: 1) - 1}"
            } else if (!onLeft && left.isNotEmpty()) {
                state.focusId = state.lastPlaylistFocus?.takeIf { it in left } ?: left.first()
            }
        }
    }

    val aLabel = when {
        state.focusId.startsWith("p:") -> {
            val playlist = playlists.firstOrNull { "p:${it.id}" == state.focusId }
            if (playlist != null && state.contains(playlist, game.id)) "Remove" else "Add"
        }
        state.focusId == "name" -> if (state.editing) "Create" else "Type name"
        state.focusId == "create" -> "Create and add"
        state.focusId.startsWith("s") -> "Use name"
        state.focusId == "duplicate" -> "Go to playlist"
        else -> "Select"
    }

    val openT = if (closing) 0f else clock
    val closeT = if (closing) clock else 0f
    val scrimA = fadeAmount(closing, openT, closeT, reduce, settled, 0f, 320f)
    val artA = fadeAmount(closing, openT, closeT, reduce, settled, if (reduce) 0f else 50f, if (reduce) 100f else 320f)
    val panelSlide = if (closing) {
        timed(closeT, 0f, if (reduce) 100f else 220f, if (reduce) androidx.compose.animation.core.LinearEasing else CloseEase)
    } else if (reduce) 1f - timed(openT, 0f, 100f, androidx.compose.animation.core.LinearEasing)
    else 1f - timed(openT, 0f, 380f, PanelEase)
    val coverPose = if (closing) coverClose(closeT, reduce) else coverEnter(openT, reduce, settled)
    val sheenT = if (reduce || settled) 1f else timed(openT, 380f, 900f, PanelEase)
    val blurred = remember(boxArt) { boxArt?.let { softBlur(it) } }
    val (validation, validationError) = AddToPlaylistLogic.validationMessage(state.draft, playlists, state.attempted, state.saveError)

    LaunchedEffect(state.focusId, playlists) {
        val index = playlists.indexOfFirst { "p:${it.id}" == state.focusId }
        if (index >= 0) runCatching { listState.animateScrollToItem(index) }
    }
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(120)
            pressed = false
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .focusRequester(requester)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || closing) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionDown -> {
                        if (state.editing) {
                            state.editing = false
                            keyboard?.hide()
                        }
                        move("down"); true
                    }
                    Key.DirectionUp -> {
                        if (state.editing) {
                            state.editing = false
                            keyboard?.hide()
                        }
                        move("up"); true
                    }
                    Key.DirectionRight -> {
                        if (state.editing) false
                        else {
                            if (state.focusId.startsWith("p:")) state.lastPlaylistFocus = state.focusId
                            move("right"); true
                        }
                    }
                    Key.DirectionLeft -> {
                        if (state.editing) false
                        else {
                            move("left"); true
                        }
                    }
                    Key.ButtonA, Key.Enter, Key.DirectionCenter, Key.NumPadEnter -> {
                        if (state.editing) create() else activate()
                        true
                    }
                    Key.ButtonB, Key.Escape, Key.Back -> {
                        requestClose(); true
                    }
                    else -> false
                }
            },
    ) {
        val stacked = maxWidth < maxHeight
        val panelWidth = maxWidth
        val scale = canvasScale()
        fun dp(px: Float) = (px * scale).dp
        Box(Modifier.fillMaxSize().clickable(onClick = { requestClose() })) {
            if (previewHome != null) {
                Image(previewHome, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(Modifier.fillMaxSize().background(Color(0xB308070B).copy(alpha = 0.70f * scrimA)))
            if (!stacked) {
                LeftArt(
                    game, emulatorLabel, boxArt, blurred, members, state, coverPose, artA, sheenT, reduce, settled, openT, scale,
                )
            }
            Column(
                Modifier
                    .align(if (stacked) Alignment.Center else Alignment.CenterEnd)
                    .width(if (stacked) panelWidth else dp(1240f))
                    .fillMaxHeight()
                    .background(PanelBg)
                    .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1.dp.toPx()) }
                    .graphicsLayer {
                        translationX = if (stacked || reduce) 0f else panelSlide * size.width
                        alpha = if (reduce) 1f - panelSlide else 1f
                    }
                    .clickable(enabled = false) {},
            ) {
                Header(game, emulatorLabel, playlists.size, openT, reduce, settled, scale)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (stacked) {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = dp(52f)),
                        ) {
                            Spacer(Modifier.height(dp(24f)))
                            CoverBlock(game, boxArt, members, state, coverPose, sheenT, reduce, settled, scale, compact = true)
                            MembershipBlock(members, state, game.id, openT, reduce, settled, scale)
                            Spacer(Modifier.height(dp(28f)))
                            PlaylistColumn(playlists, state, game.id, boxArt, listState, openT, reduce, settled, scale, Modifier.fillMaxWidth().heightIn(min = dp(240f))) { id ->
                                state.focusId = id
                                state.lastPlaylistFocus = id
                                playlists.firstOrNull { "p:${it.id}" == id }?.let { toggle(it) }
                            }
                            Spacer(Modifier.height(dp(28f)))
                            NewPlaylistColumn(
                                state, field, suggestions, duplicate, valid, validation, validationError,
                                accent, onAccent, pressed, fieldRequester, openT, reduce, settled, scale,
                                onField = { next ->
                                    field = next
                                    lastSent = next.text
                                    state.draft = next.text
                                    state.saveError = null
                                },
                                onFocusName = { startEditing() },
                                onSuggestion = { useSuggestion(it) },
                                onDuplicate = { goToDuplicate() },
                                onCreate = { pressed = true; create() },
                            )
                            Spacer(Modifier.height(dp(24f)))
                        }
                    } else {
                        Row(
                            Modifier
                                .fillMaxSize()
                                .padding(start = dp(52f), end = dp(52f), top = dp(42f), bottom = dp(26f)),
                        ) {
                            PlaylistColumn(
                                playlists, state, game.id, boxArt, listState, openT, reduce, settled, scale,
                                Modifier.width(dp(584f)).fillMaxHeight(),
                            ) { id ->
                                state.focusId = id
                                state.lastPlaylistFocus = id
                                playlists.firstOrNull { "p:${it.id}" == id }?.let { toggle(it) }
                            }
                            Box(Modifier.width(dp(32f)).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.padding(bottom = dp(8f)).width(1.dp).fillMaxHeight().background(PanelLine))
                            }
                            Spacer(Modifier.width(dp(14f)))
                            NewPlaylistColumn(
                                state, field, suggestions, duplicate, valid, validation, validationError,
                                accent, onAccent, pressed, fieldRequester, openT, reduce, settled, scale,
                                Modifier.width(dp(457f)).fillMaxHeight(),
                                onField = { next ->
                                    field = next
                                    lastSent = next.text
                                    state.draft = next.text
                                    state.saveError = null
                                },
                                onFocusName = { startEditing() },
                                onSuggestion = { useSuggestion(it) },
                                onDuplicate = { goToDuplicate() },
                                onCreate = { pressed = true; create() },
                            )
                        }
                    }
                }
                Footer(aLabel, state.confirm, openT, reduce, settled, scale)
            }
        }
    }
}

@Composable
private fun LeftArt(
    game: GameEntry,
    emulatorLabel: String,
    art: ImageBitmap?,
    blurred: ImageBitmap?,
    members: List<Playlist>,
    state: AddToPlaylistPanelState,
    pose: PlaylistCoverPose,
    artA: Float,
    sheenT: Float,
    reduce: Boolean,
    settled: Boolean,
    openT: Float,
    scale: Float,
) {
    fun dp(px: Float) = (px * scale).dp
    Box(
        Modifier.width(dp(680f)).fillMaxHeight().background(PanelBg).graphicsLayer { alpha = artA },
    ) {
        if (blurred != null) {
            Image(blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x8C121116),
                    0.30f to Color(0x33121116),
                    0.58f to Color(0xA6121116),
                    0.76f to Color(0xF7121116),
                    1f to PanelBg,
                ),
            ),
        )
        Row(
            Modifier.fillMaxWidth().padding(start = dp(52f), end = dp(52f), top = dp(44f)),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(game.system.label.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
            Text(emulatorLabel.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
        }
        CoverBlock(game, art, members, state, pose, sheenT, reduce, settled, scale, compact = false)
        MembershipBlock(
            members, state, game.id, openT, reduce, settled, scale,
            Modifier.align(Alignment.TopStart).offset(x = dp(52f), y = dp(696f)).width(dp(576f)).height(dp(342f)),
        )
    }
}

@Composable
private fun CoverBlock(
    game: GameEntry,
    art: ImageBitmap?,
    members: List<Playlist>,
    state: AddToPlaylistPanelState,
    pose: PlaylistCoverPose,
    sheenT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    compact: Boolean,
) {
    fun dp(px: Float) = (px * scale).dp
    val spread = members.isNotEmpty()
    val target1X = if (spread) -38f else -22f
    val target1Y = if (spread) 12f else 10f
    val target1R = if (spread) -7f else -4f
    val target1A = if (members.isNotEmpty()) 1f else 0.55f
    val target2A = if (members.size > 1) 1f else 0f
    var stack1X by remember { mutableFloatStateOf(target1X) }
    var stack1Y by remember { mutableFloatStateOf(target1Y) }
    var stack1R by remember { mutableFloatStateOf(target1R) }
    var stack1A by remember { mutableFloatStateOf(target1A) }
    var stack2A by remember { mutableFloatStateOf(target2A) }
    LaunchedEffect(target1X, target1Y, target1R, target1A, target2A, reduce, settled) {
        if (reduce || settled) {
            stack1X = target1X; stack1Y = target1Y; stack1R = target1R; stack1A = target1A; stack2A = target2A
            return@LaunchedEffect
        }
        val sx = stack1X; val sy = stack1Y; val sr = stack1R; val sa = stack1A; val s2 = stack2A
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = (now - start) / 1_000_000f
            val poseU = PanelEase.transform((elapsed / 420f).coerceIn(0f, 1f))
            val fadeU = PanelEase.transform((elapsed / 320f).coerceIn(0f, 1f))
            stack1X = sx + (target1X - sx) * poseU
            stack1Y = sy + (target1Y - sy) * poseU
            stack1R = sr + (target1R - sr) * poseU
            stack1A = sa + (target1A - sa) * fadeU
            stack2A = s2 + (target2A - s2) * fadeU
            if (poseU >= 1f && fadeU >= 1f) break
        }
    }
    Box(
        Modifier
            .then(if (compact) Modifier.fillMaxWidth().height(dp(560f)) else Modifier.fillMaxSize()),
    ) {
        Box(
            Modifier
                .offset(dp(if (compact) 80f else 140f), dp(if (compact) 12f else 99f))
                .size(dp(400f), dp(533f))
                .graphicsLayer {
                    translationX = pose.x * scale
                    translationY = pose.y * scale
                    rotationZ = pose.rot
                    scaleX = pose.scale
                    scaleY = pose.scale
                    alpha = pose.alpha
                },
        ) {
            CoverLayer(art, stack1X, stack1Y, stack1R, stack1A, dark = true, scale = scale)
            CoverLayer(art, 28f, 12f, 6f, stack2A, dark = true, scale = scale)
            Box(
                Modifier
                    .fillMaxSize()
                    .shadow(dp(28f), RoundedCornerShape(dp(8f)), ambientColor = Color.Black.copy(alpha = 0.65f), spotColor = Color.Black.copy(alpha = 0.65f))
                    .clip(RoundedCornerShape(dp(8f)))
                    .background(Color(0xFF17151E))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(dp(8f))),
            ) {
                if (art != null) {
                    Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Column(
                        Modifier.fillMaxSize().background(Color(0xFF1C1A23)).padding(dp(30f)),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(game.title, style = kitTitle(32f, 600, PanelMuted))
                    }
                }
                if (!reduce && sheenT < 1f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationX = (-0.70f + 1.40f * sheenT) * size.width }
                            .background(
                                Brush.linearGradient(
                                    0.43f to Color.Transparent,
                                    0.50f to Color.White.copy(alpha = 0.20f),
                                    0.57f to Color.Transparent,
                                ),
                            ),
                    )
                }
                ConfirmBanner(state.confirm, reduce, settled, scale)
            }
        }
    }
}

@Composable
private fun CoverLayer(art: ImageBitmap?, x: Float, y: Float, rot: Float, alpha: Float, dark: Boolean, scale: Float) {
    fun dp(px: Float) = (px * scale).dp
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = x * scale
                translationY = y * scale
                rotationZ = rot
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(dp(8f)))
            .background(Color(0xFF22202A))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(dp(8f))),
    ) {
        if (art != null) {
            Image(
                art, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = if (dark) 0.38f else 1f },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ConfirmBanner(confirm: AddToPlaylistConfirm?, reduce: Boolean, settled: Boolean, scale: Float) {
    fun dp(px: Float) = (px * scale).dp
    val accent = LocalAccentColor.current
    var held by remember { mutableStateOf(confirm) }
    var fade by remember { mutableFloatStateOf(if (confirm != null) 1f else 0f) }
    var rise by remember { mutableFloatStateOf(if (confirm != null) 1f else 0f) }
    var pop by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(confirm?.nonce, confirm == null, reduce, settled) {
        if (confirm != null) {
            held = confirm
            if (reduce || settled) {
                fade = 1f; rise = 1f; pop = 1f
                return@LaunchedEffect
            }
            fade = 0f; rise = 0f; pop = 1f
            val start = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val elapsed = (now - start) / 1_000_000f
                fade = PanelEase.transform((elapsed / 220f).coerceIn(0f, 1f))
                rise = PanelEase.transform((elapsed / 280f).coerceIn(0f, 1f))
                val p = (elapsed / 280f).coerceIn(0f, 1f)
                pop = 1f + 0.15f * sin(p * Math.PI).toFloat()
                if (elapsed >= 280f) break
            }
            fade = 1f; rise = 1f; pop = 1f
        } else if (held != null) {
            if (reduce || settled) {
                fade = 0f; held = null
                return@LaunchedEffect
            }
            val startFade = fade
            val start = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val u = PanelEase.transform(((now - start) / 1_000_000f / 220f).coerceIn(0f, 1f))
                fade = startFade * (1f - u)
                if (u >= 1f) break
            }
            fade = 0f
            held = null
        }
    }
    val current = held ?: return
    if (fade <= 0.01f && confirm == null) return
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .graphicsLayer {
                alpha = fade
                translationY = (1f - rise) * 12f * scale
            }
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF00C0B10), Color(0xFA0C0B10))))
            .padding(start = dp(24f), end = dp(24f), top = dp(50f), bottom = dp(23f))
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dp(14f)),
    ) {
        Box(
            Modifier
                .size(dp(36f))
                .graphicsLayer { scaleX = pop; scaleY = pop }
                .clip(RoundedCornerShape(dp(5f)))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            if (current.added) CheckMark(DarkOnAccent, dp(23f), 1f)
            else Canvas(Modifier.size(dp(23f))) {
                drawLine(DarkOnAccent, Offset(size.width * 0.2f, size.height / 2f), Offset(size.width * 0.8f, size.height / 2f), strokeWidth = 2.6f * scale, cap = StrokeCap.Round)
            }
        }
        Column {
            Text(if (current.added) "Added" else "Removed", style = kitTitle(23f, 600, PanelText))
            Text(
                if (current.added) "To ${current.playlistName}" else "From ${current.playlistName}",
                style = kitSans(15f, 400, ConfirmSub),
            )
        }
    }
}

@Composable
private fun MembershipBlock(
    members: List<Playlist>,
    state: AddToPlaylistPanelState,
    gameId: String,
    openT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    fun dp(px: Float) = (px * scale).dp
    val known = remember { mutableStateOf(members.map { it.id }.toSet()) }
    androidx.compose.runtime.SideEffect {
        val ids = members.map { it.id }.toSet()
        if (known.value.any { it !in ids }) known.value = known.value.intersect(ids)
    }
    Column(
        modifier.enter(openT, 200f, reduce, settled, scale),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = dp(17f)), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("THIS GAME IS IN", style = kitMono(13f, 500, PanelMuted, 0.12f))
            if (members.isNotEmpty()) {
                Text(AddToPlaylistLogic.countLabel(members.size, "playlist").uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawLine(Color.White.copy(alpha = 0.13f), Offset.Zero, Offset(size.width, 0f)) }
                .verticalScroll(rememberScrollState()),
        ) {
            if (members.isEmpty()) {
                Text(
                    "Not in any playlist yet.\nAdd it to one and it will appear here.",
                    style = kitSans(19f, 400, PanelMuted).copy(lineHeight = canvasSp(29f).spUnit()),
                    modifier = Modifier.padding(vertical = dp(24f)).drawBehind {
                        drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
                    },
                )
            } else {
                members.forEach { playlist ->
                    MemberLine(
                        playlist = playlist,
                        count = state.gameCount(playlist, gameId),
                        appear = playlist.id !in known.value,
                        reduce = reduce,
                        settled = settled,
                        scale = scale,
                        onAppeared = { known.value = known.value + playlist.id },
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberLine(
    playlist: Playlist,
    count: Int,
    appear: Boolean,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    onAppeared: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    var t by remember(playlist.id) { mutableFloatStateOf(if (!appear || reduce || settled) 1f else 0f) }
    LaunchedEffect(playlist.id) {
        if (t >= 1f || reduce || settled) {
            t = 1f
            onAppeared()
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = PanelEase.transform(((now - start) / 1_000_000f / 260f).coerceIn(0f, 1f))
            if (t >= 1f) break
        }
        t = 1f
        onAppeared()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = dp(58f))
            .graphicsLayer {
                alpha = t
                translationY = (1f - t) * 8f * scale
            }
            .drawBehind { drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height)) }
            .padding(vertical = dp(10f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(playlist.name, style = kitTitle(22f, 500, PanelText), modifier = Modifier.weight(1f))
        Text(AddToPlaylistLogic.countLabel(count, "game"), style = kitSans(16f, 400, PanelMuted))
    }
}

@Composable
private fun Header(
    game: GameEntry,
    emulatorLabel: String,
    playlistCount: Int,
    openT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
) {
    fun dp(px: Float) = (px * scale).dp
    val accent = LocalAccentColor.current
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = dp(264f))
            .padding(start = dp(52f), end = dp(52f), top = dp(42f), bottom = dp(18f))
            .enter(openT, 40f, reduce, settled, scale)
            .drawBehind { drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height)) },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ADD TO PLAYLIST", style = kitMono(13f, 500, accent, 0.12f))
            Text(AddToPlaylistLogic.countLabel(playlistCount, "playlist").uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
        }
        Spacer(Modifier.height(dp(18f)))
        Text(
            game.title,
            style = kitTitle(60f, 600, PanelText).copy(
                letterSpacing = canvasSp(-1.9f).spUnit(),
                lineHeight = canvasSp(64f).spUnit(),
            ),
        )
        Spacer(Modifier.height(dp(14f)))
        Text("${game.system.label} · $emulatorLabel", style = kitSans(19f, 400, PanelMuted))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistColumn(
    playlists: List<Playlist>,
    state: AddToPlaylistPanelState,
    gameId: String,
    art: ImageBitmap?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    openT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    modifier: Modifier,
    onToggle: (String) -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    Column(modifier.enter(openT, 100f, reduce, settled, scale)) {
        Row(
            Modifier.fillMaxWidth().height(dp(36f)).padding(horizontal = dp(20f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Your playlists", style = kitTitle(27f, 500, PanelText).copy(letterSpacing = canvasSp(-0.4f).spUnit()))
        }
        Spacer(Modifier.height(dp(20f)))
        if (playlists.isEmpty()) {
            EmptyPlaylists(art, openT, reduce, settled, scale)
        } else {
            val focusedIndex = playlists.indexOfFirst { "p:${it.id}" == state.focusId }
            val rowBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
            var listCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { listCoords = it }
                    .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) },
            ) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(playlists, key = { _, item -> item.id }) { index, playlist ->
                        val id = "p:${playlist.id}"
                        PlaylistRow(
                            index = index,
                            playlist = playlist,
                            checked = state.contains(playlist, gameId),
                            count = state.gameCount(playlist, gameId),
                            focused = state.focusId == id,
                            inserted = state.insertedId == playlist.id,
                            reduce = reduce,
                            settled = settled,
                            scale = scale,
                            modifier = Modifier
                                .animateItem()
                                .onGloballyPositioned { coords ->
                                    val root = listCoords
                                    if (root != null && root.isAttached && coords.isAttached) {
                                        val box = root.localBoundingBoxOf(coords)
                                        rowBounds[index] = box.top to box.height
                                    }
                                },
                        ) { onToggle(id) }
                    }
                }
                if (focusedIndex >= 0 && !settled) {
                    val placed = rowBounds[focusedIndex]
                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == focusedIndex }
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val fallbackH = with(density) { (116f * scale).dp.toPx() }
                    val y = placed?.first ?: info?.offset?.toFloat() ?: (focusedIndex * fallbackH)
                    val h = placed?.second ?: info?.size?.toFloat() ?: fallbackH
                    FocusWash(y, h, reduce, settled)
                }
            }
        }
    }
}

@Composable
private fun EmptyPlaylists(art: ImageBitmap?, openT: Float, reduce: Boolean, settled: Boolean, scale: Float) {
    fun dp(px: Float) = (px * scale).dp
    val accent = LocalAccentColor.current
    val fan = if (reduce || settled) 1f else timed(openT, 180f, 420f, PanelEase)
    Column(
        Modifier
            .fillMaxSize()
            .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) }
            .padding(start = dp(20f), end = dp(20f), bottom = dp(30f)),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .padding(start = dp(75f), bottom = dp(37f))
                .size(dp(330f), dp(245f))
                .graphicsLayer {
                    alpha = fan
                    translationY = if (reduce) 0f else (1f - fan) * 18f * scale
                },
        ) {
            FanCard(art, -105f, 15f, -15f, 0.42f, scale)
            FanCard(art, 105f, 15f, 15f, 0.42f, scale)
            FanCard(art, 0f, 0f, -2f, 1f, scale)
            Box(
                Modifier
                    .offset(dp(222f), dp(177f))
                    .size(dp(51f))
                    .clip(RoundedCornerShape(dp(6f)))
                    .background(PanelBg)
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(dp(6f))),
                contentAlignment = Alignment.Center,
            ) {
                PlusMark(accent, dp(28f))
            }
        }
        Text("Start your first playlist", style = kitTitle(39f, 500, PanelText).copy(letterSpacing = canvasSp(-1f).spUnit(), lineHeight = canvasSp(45f).spUnit()))
        Spacer(Modifier.height(dp(16f)))
        Text(
            "Keep the games you love together. Make a list for racing, rainy weekends, or anything you want to play next.",
            style = kitSans(20f, 400, PanelMuted).copy(lineHeight = canvasSp(31f).spUnit()),
            modifier = Modifier.width(dp(470f)),
        )
    }
}

@Composable
private fun FanCard(art: ImageBitmap?, x: Float, y: Float, rot: Float, brightness: Float, scale: Float) {
    fun dp(px: Float) = (px * scale).dp
    Box(
        Modifier
            .offset(dp(88f + x), dp(18f + y))
            .size(dp(153f), dp(204f))
            .graphicsLayer { rotationZ = rot; alpha = brightness }
            .clip(RoundedCornerShape(dp(6f)))
            .background(Color(0xFF201E27))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(dp(6f))),
    ) {
        if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun PlaylistRow(
    index: Int,
    playlist: Playlist,
    checked: Boolean,
    count: Int,
    focused: Boolean,
    inserted: Boolean,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    val accent = LocalAccentColor.current
    var insertT by remember { mutableFloatStateOf(if (inserted && !reduce && !settled) 0f else 1f) }
    var pop by remember { mutableFloatStateOf(1f) }
    var checkDraw by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var checkFill by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var checkReady by remember { mutableStateOf(false) }
    LaunchedEffect(inserted, reduce, settled) {
        if (!inserted || reduce || settled) {
            insertT = 1f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            insertT = PanelEase.transform(((now - start) / 1_000_000f / 420f).coerceIn(0f, 1f))
            if (insertT >= 1f) break
        }
    }
    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (!checkReady || reduce || settled) {
            checkDraw = target
            checkFill = target
            pop = 1f
            checkReady = true
            return@LaunchedEffect
        }
        val startPop = withFrameNanos { it }
        val startFill = checkFill
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = (now - startPop) / 1_000_000f
            val p = (elapsed / 280f).coerceIn(0f, 1f)
            pop = 1f + 0.15f * sin(p * Math.PI).toFloat()
            checkFill = startFill + (target - startFill) * PanelEase.transform((elapsed / 200f).coerceIn(0f, 1f))
            val delayDraw = if (checked) 60f else 0f
            val dur = if (checked) 220f else 160f
            val raw = ((elapsed - delayDraw) / dur).coerceIn(0f, 1f)
            val drawn = PanelEase.transform(raw)
            checkDraw = if (checked) drawn else 1f - drawn
            if (p >= 1f && elapsed >= 200f && ((checked && checkDraw >= 1f) || (!checked && checkDraw <= 0f))) break
        }
        pop = 1f
        checkDraw = target
        checkFill = target
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = dp(116f))
            .graphicsLayer {
                alpha = insertT
                translationX = (1f - insertT) * 65f * scale
            }
            .background(if (inserted && insertT < 1f) accent.copy(alpha = 0.22f * (1f - insertT)) else Color.Transparent)
            .then(
                if (focused && settled) Modifier
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f))))
                    .drawBehind {
                        drawRect(accent, size = Size(3.dp.toPx(), size.height))
                        drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
                    }
                else Modifier.drawBehind { drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height)) },
            )
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics {
                role = Role.Checkbox
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                contentDescription = playlist.name
            }
            .padding(horizontal = dp(20f), vertical = dp(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dp(18f)),
    ) {
        Text(String.format("%02d", index + 1), style = kitMono(14f, 400, NumMuted, 0f), modifier = Modifier.width(dp(24f)))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = kitTitle(28f, 500, PanelText).copy(letterSpacing = canvasSp(-0.5f).spUnit(), lineHeight = canvasSp(33f).spUnit()))
            Spacer(Modifier.height(dp(6f)))
            Text(AddToPlaylistLogic.countLabel(count, "game"), style = kitSans(16f, 400, PanelMuted))
        }
        Text(if (checked) "In playlist" else "Add", style = kitSans(16f, 400, if (checked) accent else PanelMuted))
        Box(
            Modifier
                .size(dp(34f))
                .graphicsLayer { scaleX = pop; scaleY = pop }
                .clip(RoundedCornerShape(dp(5f)))
                .background(lerp(Color.Transparent, accent, checkFill))
                .border(dp(1.5f), lerp(CheckIdle, accent, checkFill), RoundedCornerShape(dp(5f))),
            contentAlignment = Alignment.Center,
        ) {
            CheckMark(lerp(Color.Transparent, DarkOnAccent, checkFill), dp(23f), checkDraw)
        }
    }
}

@Composable
private fun NewPlaylistColumn(
    state: AddToPlaylistPanelState,
    field: TextFieldValue,
    suggestions: List<String>,
    duplicate: Playlist?,
    valid: Boolean,
    validation: String,
    validationError: Boolean,
    accent: Color,
    onAccent: Color,
    pressed: Boolean,
    fieldRequester: FocusRequester,
    openT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
    modifier: Modifier = Modifier,
    onField: (TextFieldValue) -> Unit,
    onFocusName: () -> Unit,
    onSuggestion: (String) -> Unit,
    onDuplicate: () -> Unit,
    onCreate: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    val nameFocused = state.focusId == "name"
    var underline by remember { mutableFloatStateOf(if (nameFocused) 1f else 0f) }
    var shake by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(nameFocused, reduce) {
        val target = if (nameFocused) 1f else 0f
        if (reduce) {
            underline = target
            return@LaunchedEffect
        }
        val startV = underline
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val u = PanelEase.transform(((now - start) / 1_000_000f / 240f).coerceIn(0f, 1f))
            underline = startV + (target - startV) * u
            if (u >= 1f) break
        }
    }
    LaunchedEffect(state.shakeTick, reduce) {
        if (state.shakeTick == 0 || reduce) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val t = ((now - start) / 1_000_000f / 280f).coerceIn(0f, 1f)
            shake = when {
                t < 0.25f -> -7f * (t / 0.25f)
                t < 0.50f -> -7f + 13f * ((t - 0.25f) / 0.25f)
                t < 0.75f -> 6f - 9f * ((t - 0.50f) / 0.25f)
                else -> -3f + 3f * ((t - 0.75f) / 0.25f)
            }
            if (t >= 1f) break
        }
        shake = 0f
    }
    Column(modifier.padding(horizontal = dp(8f)).enter(openT, 150f, reduce, settled, scale)) {
        Row(Modifier.fillMaxWidth().height(dp(36f)), verticalAlignment = Alignment.CenterVertically) {
            Text("New playlist", style = kitTitle(27f, 500, PanelText).copy(letterSpacing = canvasSp(-0.4f).spUnit()))
        }
        Spacer(Modifier.height(dp(20f)))
        Text("Create a playlist and add this game to it in one step.", style = kitSans(19f, 400, PanelMuted).copy(lineHeight = canvasSp(29f).spUnit()))
        Spacer(Modifier.height(dp(35f)))
        Column(Modifier.graphicsLayer { translationX = shake * scale }) {
            Text("PLAYLIST NAME", style = kitMono(13f, 500, if (nameFocused) accent else PanelMuted, 0.12f))
            Spacer(Modifier.height(dp(16f)))
            BasicTextField(
                value = field,
                onValueChange = onField,
                singleLine = true,
                textStyle = kitTitle(31f, 500, PanelText).copy(letterSpacing = canvasSp(-0.5f).spUnit()),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCreate() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dp(67f))
                    .focusRequester(fieldRequester)
                    .onFocusChanged { if (it.isFocused) onFocusName() }
                    .drawBehind {
                        drawLine(Color.White.copy(alpha = 0.24f), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                        drawLine(accent, Offset(0f, size.height), Offset(size.width * underline, size.height), strokeWidth = 2.dp.toPx())
                    }
                    .padding(bottom = dp(10f)),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (field.text.isEmpty()) {
                            Text("Name your playlist", style = kitTitle(31f, 500, PanelMuted))
                        }
                        inner()
                    }
                },
            )
        }
        Text(
            validation,
            style = kitSans(16f, 400, if (validationError) ErrorText else PanelMuted).copy(lineHeight = canvasSp(24f).spUnit()),
            modifier = Modifier.heightIn(min = dp(76f)).padding(top = dp(14f)),
        )
        if (duplicate != null) {
            val focused = state.focusId == "duplicate"
            Text(
                "Go to ${duplicate.name} →",
                style = kitSans(20f, 500, if (focused) accent else LinkIdle).copy(
                    textDecoration = TextDecoration.Underline,
                ),
                modifier = Modifier.clickable(onClick = onDuplicate).padding(bottom = dp(15f)),
            )
        }
        Column(Modifier.padding(top = dp(18f)).drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) }) {
            Spacer(Modifier.height(dp(30f)))
            Text("OR USE A SUGGESTION", style = kitMono(13f, 500, PanelMuted, 0.12f))
            Spacer(Modifier.height(dp(16f)))
            Row(horizontalArrangement = Arrangement.spacedBy(dp(27f))) {
                suggestions.forEachIndexed { index, name ->
                    val focused = state.focusId == "s$index"
                    Text(
                        name,
                        style = kitSans(20f, 500, if (focused) accent else LinkIdle).copy(textDecoration = TextDecoration.Underline),
                        modifier = Modifier.clickable { onSuggestion(name) }.padding(vertical = dp(9f)),
                    )
                }
            }
        }
        Spacer(Modifier.height(dp(42f)))
        Text("The new playlist starts with this game.", style = kitSans(15f, 400, PanelMuted))
        Spacer(Modifier.height(dp(17f)))
        val createFocused = state.focusId == "create"
        var validT by remember { mutableFloatStateOf(if (valid) 1f else 0f) }
        var pressScale by remember { mutableFloatStateOf(1f) }
        LaunchedEffect(valid, reduce, settled) {
            val target = if (valid) 1f else 0f
            if (reduce || settled) {
                validT = target
                return@LaunchedEffect
            }
            val startV = validT
            val start = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val u = PanelEase.transform(((now - start) / 1_000_000f / 200f).coerceIn(0f, 1f))
                validT = startV + (target - startV) * u
                if (u >= 1f) break
            }
        }
        LaunchedEffect(pressed, reduce) {
            if (reduce) {
                pressScale = if (pressed) 0.985f else 1f
                return@LaunchedEffect
            }
            suspend fun animateScale(from: Float, to: Float) {
                val start = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    val u = PanelEase.transform(((now - start) / 1_000_000f / 120f).coerceIn(0f, 1f))
                    pressScale = from + (to - from) * u
                    if (u >= 1f) break
                }
                pressScale = to
            }
            if (pressed) {
                animateScale(pressScale, 0.985f)
            } else if (pressScale != 1f) {
                if (pressScale > 0.985f) animateScale(pressScale, 0.985f)
                pressScale = 0.985f
                animateScale(0.985f, 1f)
            }
        }
        val fill = lerp(InvalidFill, accent, validT)
        val label = lerp(InvalidLabel, onAccent, validT)
        Row(
            Modifier
                .fillMaxWidth()
                .height(dp(78f))
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .drawBehind {
                    if (createFocused) {
                        val gap = 4f * scale * density
                        val stroke = 2f * scale * density
                        drawRoundRect(
                            color = PanelText,
                            topLeft = Offset(-gap - stroke / 2f, -gap - stroke / 2f),
                            size = Size(size.width + 2f * gap + stroke, size.height + 2f * gap + stroke),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * scale * density),
                            style = Stroke(stroke),
                        )
                    }
                }
                .clip(RoundedCornerShape(dp(6f)))
                .background(fill)
                .clickable(onClick = onCreate)
                .padding(horizontal = dp(24f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dp(14f)),
        ) {
            PlusMark(label, dp(24f))
            Text("Create and add", style = kitTitle(25f, 600, label), modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun Footer(
    aLabel: String,
    confirm: AddToPlaylistConfirm?,
    openT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
) {
    fun dp(px: Float) = (px * scale).dp
    val accent = LocalAccentColor.current
    val save = when {
        confirm == null -> "Changes save automatically"
        confirm.added -> "Added to ${confirm.playlistName}"
        else -> "Removed from ${confirm.playlistName}"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(dp(80f))
            .padding(horizontal = dp(52f))
            .enter(openT, 200f, reduce, settled, scale)
            .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dp(32f)),
    ) {
        Hint("A", aLabel, HintA)
        Hint("B", "Back", accent)
        Text("D-PAD   NAVIGATE", style = kitMono(13f, 400, PanelMuted, 0.10f))
        Spacer(Modifier.weight(1f))
        Text(save.uppercase(), style = kitMono(13f, 400, PanelMuted, 0.06f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Hint(key: String, label: String, color: Color) {
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dp(10f))) {
        Box(Modifier.size(dp(26f)).border(1.dp, color, CircleShape), contentAlignment = Alignment.Center) {
            Text(key, style = kitTitle(13f, 500, color))
        }
        Text(label.uppercase(), style = kitMono(13f, 400, PanelMuted, 0.10f))
    }
}

@Composable
private fun FocusWash(y: Float, height: Float, reduce: Boolean, settled: Boolean) {
    val accent = LocalAccentColor.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    var washY by remember { mutableFloatStateOf(y) }
    var washH by remember { mutableFloatStateOf(height) }
    LaunchedEffect(y, height, reduce, settled) {
        if (reduce || settled) {
            washY = y
            washH = height
            return@LaunchedEffect
        }
        val sy = washY
        val sh = washH
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val u = PanelEase.transform(((now - start) / 1_000_000f / 180f).coerceIn(0f, 1f))
            washY = sy + (y - sy) * u
            washH = sh + (height - sh) * u
            if (u >= 1f) break
        }
    }
    Box(
        Modifier
            .offset { IntOffset(0, washY.roundToInt()) }
            .fillMaxWidth()
            .height(with(density) { washH.toDp() })
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f))))
            .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) },
    )
}

@Composable
private fun CheckMark(color: Color, iconSize: androidx.compose.ui.unit.Dp, progress: Float) {
    Canvas(Modifier.size(iconSize)) {
        if (progress <= 0f) return@Canvas
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.40f, size.height * 0.74f)
            lineTo(size.width * 0.84f, size.height * 0.28f)
        }
        val drawn = if (progress >= 1f) path else {
            val measure = PathMeasure()
            measure.setPath(path, false)
            Path().also { dest -> measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), dest, true) }
        }
        drawPath(drawn, color, style = Stroke(width = 2.6f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PlusMark(color: Color, iconSize: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(iconSize)) {
        val stroke = 2.2f * density
        drawLine(color, Offset(size.width / 2f, size.height * 0.18f), Offset(size.width / 2f, size.height * 0.82f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.18f, size.height / 2f), Offset(size.width * 0.82f, size.height / 2f), stroke, StrokeCap.Round)
    }
}

private data class PlaylistCoverPose(val x: Float, val y: Float, val rot: Float, val scale: Float, val alpha: Float)

private fun Modifier.enter(t: Float, delay: Float, reduce: Boolean, settled: Boolean, scale: Float): Modifier {
    val p = if (reduce || settled) 1f else timed(t, delay, 340f, PanelEase)
    return graphicsLayer {
        alpha = if (reduce) timed(t, 0f, 100f, androidx.compose.animation.core.LinearEasing).let { if (settled) 1f else it } else p
        translationX = if (reduce) 0f else (1f - p) * 28f * scale
    }
}

private fun fadeAmount(closing: Boolean, openT: Float, closeT: Float, reduce: Boolean, settled: Boolean, delay: Float, duration: Float): Float {
    if (settled && !closing) return 1f
    return if (closing) 1f - timed(closeT, 0f, if (reduce) 100f else 220f, androidx.compose.animation.core.LinearEasing)
    else timed(openT, if (reduce) 0f else delay, if (reduce) 100f else duration, if (reduce) androidx.compose.animation.core.LinearEasing else PanelEase)
}

private fun timed(t: Float, delay: Float, duration: Float, easing: androidx.compose.animation.core.Easing): Float {
    if (t <= delay) return 0f
    return easing.transform(((t - delay) / duration).coerceIn(0f, 1f))
}

private fun coverEnter(t: Float, reduce: Boolean, settled: Boolean): PlaylistCoverPose {
    if (settled) return PlaylistCoverPose(0f, 0f, 0f, 1f, 1f)
    if (reduce) return PlaylistCoverPose(0f, 0f, 0f, 1f, timed(t, 0f, 100f, androidx.compose.animation.core.LinearEasing))
    if (t < 100f) return PlaylistCoverPose(90f, 24f, 3.5f, 0.94f, 0f)
    val p = ((t - 100f) / 520f).coerceIn(0f, 1f)
    fun lerp(a: Float, b: Float, u: Float) = a + (b - a) * u
    return if (p <= 0.65f) {
        val u = PanelEase.transform(p / 0.65f)
        PlaylistCoverPose(lerp(90f, -5f, u), lerp(24f, -3f, u), lerp(3.5f, -0.35f, u), lerp(0.94f, 1.008f, u), u)
    } else {
        val u = PanelEase.transform((p - 0.65f) / 0.35f)
        PlaylistCoverPose(lerp(-5f, 0f, u), lerp(-3f, 0f, u), lerp(-0.35f, 0f, u), lerp(1.008f, 1f, u), 1f)
    }
}

private fun coverClose(t: Float, reduce: Boolean): PlaylistCoverPose {
    if (reduce) return PlaylistCoverPose(0f, 0f, 0f, 1f, 1f - timed(t, 0f, 100f, androidx.compose.animation.core.LinearEasing))
    val u = CloseEase.transform((t / 220f).coerceIn(0f, 1f))
    return PlaylistCoverPose(50f * u, 10f * u, 2f * u, 1f - 0.03f * u, 1f - u)
}

private fun Color.onAccentFill(): Color {
    val dark = DarkOnAccent
    fun contrast(a: Color, b: Color): Float {
        val l1 = a.luminance() + 0.05f
        val l2 = b.luminance() + 0.05f
        return max(l1, l2) / min(l1, l2)
    }
    return if (contrast(dark, this) >= contrast(Color.White, this)) dark else Color.White
}

private fun Float.spUnit() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

private fun softBlur(src: ImageBitmap): ImageBitmap {
    val bmp = src.asAndroidBitmap()
    val small = Bitmap.createScaledBitmap(bmp, 18, 28, true)
    val mid = Bitmap.createScaledBitmap(small, 72, 112, true)
    val out = Bitmap.createScaledBitmap(mid, 210, 320, true)
    return out.asImageBitmap()
}
