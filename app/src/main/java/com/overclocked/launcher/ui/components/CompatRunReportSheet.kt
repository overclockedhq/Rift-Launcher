package com.overclocked.launcher.ui.components

import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.data.CompatReportCountdown
import com.overclocked.launcher.data.CompatReportNotes
import com.overclocked.launcher.data.CompatReports
import com.overclocked.launcher.data.CompatSettingSchemas
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.isGlassTheme
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ReportEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val ReportDismissEase = CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
private val ReportBg = Color(0xFF121116)
private val ReportText = Color(0xFFF2F1F5)
private val ReportMuted = Color(0xFF8F8D99)
private val ReportStrong = Color(0xFFC9C7D1)
private val ReportSep = Color(0xFF625F6B)
private val ReportLine = Color.White.copy(alpha = 0.08f)
private val ReportTopLine = Color.White.copy(alpha = 0.16f)
private val ReportSendInk = Color(0xFF171116)
private val ReportWarn = Color(0xFFC8B8A0)

/** Labels/choices now come from CompatSettingSchemas registry
 * (all emulator families); pulled keys outside the schema keep
 * a humanized label and stay editable via Other/custom. */
private fun settingChoices(siteEmulator: String, key: String): List<String> =
    CompatSettingSchemas.choices(siteEmulator, key)

/** Frozen stills for Paparazzi. Production never sets this. */
data class CompatRunReportPreview(
    val ratingIndex: Int? = null,
    val remainingMs: Long = 10_000L,
    val notes: String = "",
    val paused: Boolean = false,
    val editing: Boolean = false,
    val details: Boolean = false,
    val sent: Boolean = false,
    val queued: Boolean = false,
    val sending: Boolean = false,
    val focus: String = "r0",
    val cover: ImageBitmap? = null,
    val motionMs: Float = -1f,
    val motion: String = "",
)

@Stable
class CompatRunReportHolder(
    prepared: CompatReports.Prepared,
) {
    val countdown = CompatReportCountdown()
    var focus by mutableStateOf("r0")
    var lastRating by mutableIntStateOf(0)
    var expand by mutableStateOf<String?>(null)
    var editing by mutableStateOf(false)
    var sending by mutableStateOf(false)
    var driver by mutableStateOf(prepared.driver)
    /** Once Chris picks a driver, restore()/prepared refreshes
     *  must never overwrite it (header pill went blank). */
    var driverPicked by mutableStateOf(false)
    var notes by mutableStateOf("")
    var commentLines by mutableIntStateOf(1)
    var nowMs by mutableStateOf(SystemClock.elapsedRealtime())
    var commentEditNonce by mutableIntStateOf(0)
    var driverChoices by mutableStateOf(prepared.driverChoices)
    // Item 6: editable copy of the auto-pulled settings; this
    // (not prepared.settings) is what gets submitted.
    var settings by mutableStateOf(prepared.settings)
    /** "Don't know settings" toggle; auto-unknown when pull
     *  was empty and nothing was set manually. */
    var settingsUnknown by mutableStateOf(false)
    var manualKeys by mutableStateOf<Set<String>>(emptySet())
    /** Free-text setting being typed (Other/custom, versions). */
    var settingTextKey by mutableStateOf<String?>(null)
    val pulledSource: String = prepared.settingsSource
    val siteEmulator: String = prepared.siteEmulator
    val schemaKeys: List<String> = CompatSettingSchemas
        .fields(prepared.siteEmulator, prepared.draft.emulatorLabel, prepared.draft.packageName)
        .map { it.key }
    fun settingsSource(): String = when {
        settingsUnknown -> CompatSettingSchemas.UNKNOWN
        manualKeys.isNotEmpty() && pulledSource != CompatSettingSchemas.UNKNOWN &&
            settings.keys.any { it !in manualKeys } -> "mixed"
        manualKeys.isNotEmpty() -> "manual"
        settings.isEmpty() -> CompatSettingSchemas.UNKNOWN
        else -> pulledSource
    }
    fun submitSettings(): Map<String, String> =
        if (settingsUnknown) emptyMap() else settings
    // Item 8: TextFieldValue keeps selection at the end; the
    // String overload left the cursor at 0, so backspace did
    // nothing. Selection is preserved across recompositions.
    var commentValue by mutableStateOf(TextFieldValue(""))
    var needsFolder by mutableStateOf(prepared.needsFolder)

    init {
        countdown.setDriverQuiet(prepared.driver)
    }

    fun restore(ask: CompatReports.Prompt.Ask, now: Long) {
        notes = ask.restoreNotes
        commentValue = TextFieldValue(ask.restoreNotes, TextRange(ask.restoreNotes.length))
        driverChoices = ask.prepared.driverChoices
        if (!driverPicked) driver = ask.restoreDriver ?: ask.prepared.driver
        countdown.restore(ask.restoreRating, ask.restoreNotes, driver, now)
        ask.restoreRating?.let { rating ->
            lastRating = CompatReportCountdown.RATINGS.indexOf(rating).coerceAtLeast(0)
            focus = "r$lastRating"
        }
    }
}

@Composable
fun CompatRunReportAsk(
    prepared: CompatReports.Prepared,
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    preview: CompatRunReportPreview? = null,
    coverOverride: ImageBitmap? = null,
    restore: CompatReports.Prompt.Ask? = null,
    closing: Boolean = false,
    result: CompatReports.Prompt.Status? = null,
    onOpenNexusSignIn: () -> Unit = {},
) {
    val holder = remember(prepared.draft.gameId, preview) { CompatRunReportHolder(prepared) }
    val context = LocalContext.current
    val reduced = rememberReportReducedMotion()
    val inspect = LocalInspectionMode.current
    LaunchedEffect(prepared, preview, restore) {
        if (preview == null) holder.restore(
            restore ?: CompatReports.Prompt.Ask(prepared),
            SystemClock.elapsedRealtime(),
        )
    }
    LaunchedEffect(closing, result) {
        if (closing || result != null) holder.countdown.freeze()
    }
    if (preview == null) {
        LaunchedEffect(holder.sending, holder.countdown.rating, holder.driver, closing, result) {
            while (true) {
                if (closing || result != null) return@LaunchedEffect
                val now = SystemClock.elapsedRealtime()
                holder.nowMs = now
                if (!holder.sending && holder.countdown.tick(now)) {
                    holder.sending = true
                    CompatReports.submitAsync(
                        context,
                        prepared,
                        holder.countdown.rating ?: return@LaunchedEffect,
                        holder.driver,
                        null,
                        holder.countdown.payloadNotes(),
                        holder.submitSettings(),
                        holder.settingsSource(),
                    )
                }
                withFrameMillis { }
            }
        }
    }
    CompatRunReportScaffold(
        prepared = prepared,
        holder = holder,
        preview = preview,
        coverOverride = coverOverride ?: preview?.cover,
        reduced = if ((preview?.motionMs ?: -1f) >= 0f) false else reduced || preview != null,
        inspect = inspect,
        closing = closing,
        result = result,
        onOpenNexusSignIn = onOpenNexusSignIn,
        onPickDriverFolder = onPickDriverFolder,
        onPickConfigFolder = onPickConfigFolder,
        onSend = {
            if (preview != null || closing || result != null) return@CompatRunReportScaffold
            val rating = holder.countdown.rating ?: return@CompatRunReportScaffold
            if (!holder.countdown.sendNow()) return@CompatRunReportScaffold
            holder.sending = true
            holder.editing = false
            holder.expand = null
            CompatReports.submitAsync(context, prepared, rating, holder.driver, null, holder.countdown.payloadNotes(), holder.submitSettings(), holder.settingsSource())
        },
        onNotNow = { if (preview == null && !closing && result == null) CompatReports.dismiss() },
        onNever = { if (preview == null && !closing && result == null) CompatReports.dontAskAgain(context) },
        modifier = modifier,
    )
}

@Composable
fun CompatRunReportResult(
    status: CompatReports.Prompt.Status,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    preview: CompatRunReportPreview? = null,
    coverOverride: ImageBitmap? = null,
    closing: Boolean = false,
    fromAsk: Boolean = false,
) {
    val reduced = rememberReportReducedMotion()
    CompatRunReportResultScaffold(
        status = status,
        reduced = if ((preview?.motionMs ?: -1f) >= 0f) false else reduced || preview != null,
        preview = preview,
        coverOverride = coverOverride ?: preview?.cover,
        onOpenNexusSignIn = onOpenNexusSignIn,
        modifier = modifier,
        closing = closing,
        fromAsk = fromAsk || preview?.motion == "result",
    )
}

@Composable
fun CompatRunReportSignIn(
    game: String,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    closing: Boolean = false,
) {
    CompatRunReportResultScaffold(
        status = CompatReports.Prompt.Status(
            message = "Sign in to Nexus to report how $game ran",
            kind = CompatReports.StatusKind.INVALID,
            game = game,
        ),
        reduced = rememberReportReducedMotion(),
        preview = null,
        coverOverride = null,
        onOpenNexusSignIn = onOpenNexusSignIn,
        signIn = true,
        modifier = modifier,
        closing = closing,
    )
}

@Composable
private fun CompatRunReportScaffold(
    prepared: CompatReports.Prepared,
    holder: CompatRunReportHolder,
    preview: CompatRunReportPreview?,
    coverOverride: ImageBitmap?,
    reduced: Boolean,
    inspect: Boolean,
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    onSend: () -> Unit,
    onNotNow: () -> Unit,
    onNever: () -> Unit,
    modifier: Modifier,
    closing: Boolean = false,
    result: CompatReports.Prompt.Status? = null,
    onOpenNexusSignIn: () -> Unit = {},
) {
    val accent = LocalAccentColor.current
    val glass = isGlassTheme()
    val cover = coverOverride ?: rememberReportCover(prepared.draft.gameId)
    val ratingIndex = preview?.ratingIndex ?: holder.countdown.rating?.let { CompatReportCountdown.RATINGS.indexOf(it) }
    val notes = preview?.notes ?: holder.notes
    val paused = preview?.paused ?: holder.countdown.commentPaused
    val editing = preview?.editing ?: holder.editing
    val details = preview?.details ?: (holder.expand == "details")
    val driverOpen = preview == null && holder.expand == "driver"
    val sending = preview?.sending ?: holder.sending
    val focus = preview?.focus ?: holder.focus
    val remaining = preview?.remainingMs ?: holder.countdown.remainingMs
    val seconds = if (ratingIndex == null) 0 else ceil(remaining / 1000.0).toInt().coerceAtLeast(0)
    val fraction = when {
        ratingIndex == null -> 0f
        reduced -> seconds / 10f
        else -> (remaining / 10_000f).coerceIn(0f, 1f)
    }
    val measuredLines = if (preview == null && holder.commentLines > 0) holder.commentLines else commentLineCount(notes, editing || paused, preview)
    val lines = measuredLines.coerceIn(1, 3)
    val extra = ((16 + 28 * lines) - 44).coerceAtLeast(0)
    val settingKey = holder.expand?.takeIf { it.startsWith("setting:") }?.removePrefix("setting:")
    val expanded = details || driverOpen || settingKey != null
    val resultNotes = result?.notes.orEmpty()
    val resultH = if (resultNotes.isNotBlank() && result?.kind != CompatReports.StatusKind.INVALID) 310f else 238f
    val sheetW = if (result != null) 1160f else if (expanded) 1500f else 1160f
    val sheetH = if (result != null) resultH else if (expanded) 798f + extra else 426f + extra
    val formAlpha = remember { Animatable(1f) }
    val resultAlpha = remember { Animatable(0f) }
    LaunchedEffect(result, reduced) {
        if (result == null) {
            formAlpha.snapTo(1f)
            resultAlpha.snapTo(0f)
        } else if (reduced) {
            formAlpha.snapTo(0f)
            resultAlpha.snapTo(1f)
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { formAlpha.animateTo(0f, tween(150, easing = ReportEase)) }
                launch { resultAlpha.animateTo(1f, tween(300, easing = ReportEase)) }
            }
        }
    }
    val username = Ochq.state.value.username

    fun now() = SystemClock.elapsedRealtime()
    fun leaveComment() {
        holder.editing = false
        holder.settingTextKey?.let { key ->
            holder.settingTextKey = null
            holder.expand = "details"
            holder.focus = "set:$key"
        }
        holder.countdown.blurComment(now())
        if (holder.focus == "comment") holder.focus = if (holder.countdown.rating != null) "send" else "r${holder.lastRating}"
        holder.commentLines = commentLineCount(holder.notes, false, null)
    }
    fun back() {
        if (holder.editing || holder.focus == "comment") {
            leaveComment(); return
        }
        if (holder.expand != null) {
            val mode = holder.expand
            if (mode != null && mode.startsWith("setting:")) {
                holder.expand = "details"
                holder.focus = "set:${mode.removePrefix("setting:")}"
            } else {
                holder.expand = null
                holder.focus = mode ?: "details"
            }
            return
        }
        onNotNow()
    }

    BackHandler(enabled = preview == null) {
        if (result != null) {
            if (!closing) CompatReports.dismiss()
        } else back()
    }
    var resultFocus by remember { mutableStateOf("closeResult") }
    var resultKeyDown by remember { mutableIntStateOf(-1) }
    val resultRootFocus = remember { FocusRequester() }
    LaunchedEffect(result) {
        if (result != null) {
            resultFocus = if (result.kind == CompatReports.StatusKind.INVALID) "retry" else "closeResult"
            repeat(8) {
                if (runCatching { resultRootFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                delay(16)
            }
        }
    }

    val rootFocus = remember { FocusRequester() }
    val commentFocus = remember { FocusRequester() }
    // Backspace fix: the editing CommentBar gets its OWN requester.
    // Sharing one requester between the (hidden) sheet field and
    // the bar let the IME bind the hidden String field, whose
    // cursor sat at 0 — typing landed, backspace erased nothing.
    val commentBarFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (preview == null) runCatching { rootFocus.requestFocus() } }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(holder.commentEditNonce) {
        if (preview == null && holder.commentEditNonce > 0) {
            runCatching { commentBarFocus.requestFocus() }
            keyboard?.show()
        }
    }
    val announce = LocalView.current
    LaunchedEffect(holder.countdown.rating) {
        val rating = holder.countdown.rating ?: return@LaunchedEffect
        if (preview == null) announce.announceForAccessibility("Auto-sending in 10")
    }

    val motionMs = preview?.motionMs ?: -1f
    val settled = preview != null && motionMs < 0f
    val headerIn = rememberStagger(preview, reduced, settled, 40)
    val ratingsIn = rememberStagger(preview, reduced, settled, 85)
    val lowerIn = rememberStagger(preview, reduced, settled, 130)
    ReportStage(modifier, reduced, settled, closing, skipEntrance = false, motionMs = motionMs) { px, sp, fit, sheetSlide, _ ->
        val detailsMotion = preview?.motion == "details" && motionMs >= 0f
        val expandT = if (detailsMotion) motionT(motionMs, 0, 340) else if (expanded) 1f else 0f
        val motionW = 1160f + (1500f - 1160f) * expandT
        val motionH = (426f + extra) + ((798f + extra) - (426f + extra)) * expandT
        val width by animateDpAsState(px(if (detailsMotion) motionW else sheetW), tween(if (reduced || detailsMotion) 0 else 340, easing = ReportEase), label = "sheetW")
        val height by animateDpAsState(px(if (detailsMotion) motionH else sheetH), tween(if (reduced || detailsMotion) 0 else 340, easing = ReportEase), label = "sheetH")
        val commentTop by animateDpAsState(px(if (expanded) 602f else 230f), tween(if (reduced) 0 else 340, easing = ReportEase), label = "commentTop")
        val lowerTop by animateDpAsState(px(if (expanded) 654f + extra else 282f + extra), tween(if (reduced) 0 else 340, easing = ReportEase), label = "lowerTop")
        val detailsAlpha by androidx.compose.animation.core.animateFloatAsState(if (expanded) 1f else 0f, tween(if (reduced) 0 else 200, easing = ReportEase), label = "detailsAlpha")
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(width)
                .height(height)
                .graphicsLayer { translationY = sheetSlide * size.height }
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))),
                        topLeft = Offset(0f, -px(70f).toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, px(70f).toPx()),
                    )
                }
                .background(ReportBg)
                .border(width = px(1f), color = ReportLine)
                // Item 6 focus trap: taps on non-clickable card
                // surface are consumed here, never fall through
                // to the screen behind. Item 8: while typing,
                // the sheet hides and the comment bar (below)
                // sits directly above the keyboard instead.
                .alpha(if (editing) 0f else 1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { holder.countdown.noteFocusMoved(now()) }
                .drawBehind { drawLine(ReportTopLine, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = px(1f).toPx()) }
                .focusRequester(if (result != null) resultRootFocus else rootFocus)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (preview != null) return@onPreviewKeyEvent true
                    if (result != null) {
                        if (closing) return@onPreviewKeyEvent true
                        if (event.type == KeyEventType.KeyDown) {
                            resultKeyDown = event.nativeKeyEvent.keyCode
                            return@onPreviewKeyEvent handleResultKey(event, result, resultFocus) { resultFocus = it }
                        }
                        if (event.type == KeyEventType.KeyUp && resultKeyDown != event.nativeKeyEvent.keyCode) {
                            return@onPreviewKeyEvent handleResultKey(event, result, resultFocus) { resultFocus = it }
                        }
                        if (event.type == KeyEventType.KeyUp) resultKeyDown = -1
                        return@onPreviewKeyEvent true
                    }
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (closing) return@onPreviewKeyEvent true
                    if (holder.editing) {
                        if (event.key == Key.Back || event.key == Key.ButtonB || event.key == Key.Escape) {
                            leaveComment(); true
                        } else false
                    } else handleAskKey(event.key, holder, prepared, onSend, ::back, onNever, onPickDriverFolder, onPickConfigFolder) {
                        holder.expand = if (holder.expand == "details") null else "details"
                        holder.focus = "details"
                    }
                },
        ) {
            Box(Modifier.alpha(formAlpha.value).graphicsLayer { alpha = headerIn; translationY = (1f - headerIn) * px(12f).toPx() }) {
            ReportHeader(
                prepared, holder, preview, cover, focus, details, accent, px, sp,
                onDriver = {
                    holder.countdown.noteFocusMoved(now())
                    holder.expand = if (holder.expand == "driver") null else "driver"
                    holder.focus = "driver"
                },
                onDetails = {
                    holder.countdown.noteFocusMoved(now())
                    holder.expand = if (holder.expand == "details") null else "details"
                    holder.focus = "details"
                },
            )
            }
            Box(Modifier.alpha(formAlpha.value).graphicsLayer { alpha = ratingsIn; translationY = (1f - ratingsIn) * px(12f).toPx() }) {
            ReportRatings(ratingIndex, focus, accent, px, sp, reduced) { index ->
                if (preview != null || sending) return@ReportRatings
                holder.focus = "r$index"
                holder.lastRating = index
                holder.countdown.pickRating(CompatReportCountdown.RATINGS[index], now())
            }
            }
            var panel by remember { mutableStateOf<String?>(null) }
            if (driverOpen) panel = "driver" else if (settingKey != null) panel = "setting" else if (details) panel = "details"
            if (expanded || detailsAlpha > 0.01f) {
                Box(
                    Modifier
                        .offset(y = px(220f))
                        .padding(horizontal = px(40f))
                        .fillMaxWidth()
                        .height(px(372f))
                        .alpha(detailsAlpha * formAlpha.value),
                ) {
                    when (panel) {
                        "driver" -> ReportDrivers(prepared, holder, accent, px, sp, onPickDriverFolder, reduced, preview)
                        "setting" -> ReportSettingChoices(settingKey ?: "", prepared, holder, accent, px, sp)
                        else -> ReportDetails(prepared, holder, px, sp, accent, reduced, preview)
                    }
                }
            }
            Box(Modifier.alpha(formAlpha.value).graphicsLayer { alpha = lowerIn; translationY = (1f - lowerIn) * px(12f).toPx() }) {
            ReportComment(
                notes = notes,
                lines = lines,
                editing = editing,
                focused = focus == "comment",
                enabled = !sending,
                topPx = commentTop,
                accent = accent,
                px = px,
                sp = sp,
                reduced = reduced,
                focusRequester = commentFocus,
                onFocus = {
                    if (preview != null) return@ReportComment
                    holder.focus = "comment"
                    holder.countdown.focusComment(now())
                },
                onEdit = {
                    if (preview != null || sending) return@ReportComment
                    holder.commentValue = TextFieldValue(holder.notes, TextRange(holder.notes.length))
                    holder.editing = true
                    holder.focus = "comment"
                    holder.countdown.focusComment(now())
                    runCatching { commentBarFocus.requestFocus() }
                },
                onChange = { value ->
                    if (preview != null || sending) return@ReportComment
                    val capped = CompatReportNotes.capInput(value)
                    holder.notes = capped
                    holder.countdown.setNotes(capped, now())
                    holder.commentLines = commentLineCount(capped, true, null)
                },
                onDone = { leaveComment() },
                onLines = { count -> holder.commentLines = count.coerceIn(1, 3) },
            )
            ReportLower(
                ratingPicked = ratingIndex != null,
                paused = paused,
                sending = sending,
                seconds = seconds,
                fraction = fraction,
                focus = focus,
                accent = accent,
                px = px,
                sp = sp,
                topPx = lowerTop,
                reduced = reduced,
                preview = preview,
                onNotNow = onNotNow,
                onNever = onNever,
                onSend = onSend,
            )
            }
            ReportFooter(
                editing = editing,
                focus = focus,
                details = details,
                ratingPicked = ratingIndex != null,
                needsFolder = if (result != null) null else prepared.needsFolder,
                username = username,
                glass = glass,
                px = px,
                sp = sp,
                dismissOnly = result != null,
                folderFocused = focus == "folder",
                onFolder = { if (!closing && result == null) prepared.needsFolder?.let(onPickConfigFolder) },
            )
            if (result != null) {
                ResultBody(
                    status = result,
                    cover = cover,
                    accent = accent,
                    reduced = reduced,
                    px = px,
                    sp = sp,
                    alpha = resultAlpha.value,
                    focus = resultFocus,
                    onFocus = { resultFocus = it },
                    onOpenNexusSignIn = onOpenNexusSignIn,
                )
            }
        }
        // Item 8: comment bar lives at stage level (outside the
        // hidden sheet), pinned above the keyboard.
            if (editing && result == null) {
            CommentBar(holder, accent, px, sp, commentBarFocus,
                onChange = { value ->
                    val textKey = holder.settingTextKey
                    if (textKey != null) {
                        val capped = value.text.take(200)
                        holder.commentValue = if (capped == value.text) value else value.copy(text = capped, selection = TextRange(value.selection.start.coerceIn(0, capped.length), value.selection.end.coerceIn(0, capped.length)))
                        if (capped.isBlank()) holder.settings = holder.settings - textKey
                        else {
                            holder.settings = holder.settings + (textKey to capped)
                            holder.manualKeys = holder.manualKeys + textKey
                            holder.settingsUnknown = false
                        }
                    } else {
                        val capped = CompatReportNotes.capInput(value.text)
                        holder.commentValue = if (capped == value.text) value else value.copy(text = capped, selection = TextRange(value.selection.start.coerceIn(0, capped.length), value.selection.end.coerceIn(0, capped.length)))
                        holder.notes = capped
                        holder.countdown.setNotes(capped, now())
                        holder.commentLines = commentLineCount(capped, true, null)
                    }
                },
                onDone = { leaveComment() },
            )
        }
    }
}

@Composable
private fun CompatRunReportResultScaffold(
    status: CompatReports.Prompt.Status,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
    coverOverride: ImageBitmap?,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier,
    signIn: Boolean = false,
    closing: Boolean = false,
    fromAsk: Boolean = false,
) {
    val accent = LocalAccentColor.current
    val queued = status.kind == CompatReports.StatusKind.QUEUED || preview?.queued == true
    val invalid = status.kind == CompatReports.StatusKind.INVALID && preview?.sent != true && preview?.queued != true
    val sent = !queued && !invalid && !signIn
    val notes = preview?.notes ?: status.notes
    val hasComment = notes.isNotBlank()
    val sheetH = if (hasComment && (sent || queued)) 310f else 238f
    val cover = coverOverride ?: status.prepared?.draft?.gameId?.let { rememberReportCover(it) }
    var focus by remember { mutableStateOf(if (invalid || signIn) "retry" else "closeResult") }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (preview == null) runCatching { rootFocus.requestFocus() } }
    val resultView = LocalView.current
    LaunchedEffect(status.message, status.kind) {
        if (preview == null) resultView.announceForAccessibility(status.message)
    }
    BackHandler(enabled = preview == null) { CompatReports.dismiss() }

    val motionMs = preview?.motionMs ?: -1f
    val settled = preview != null && motionMs < 0f
    val resultIn = remember { Animatable(if (settled || reduced) 1f else 0f) }
    val formOut = remember { Animatable(if (fromAsk && !settled) 1f else 0f) }
    LaunchedEffect(settled, reduced, motionMs, fromAsk) {
        if (motionMs >= 0f && preview?.motion == "result") {
            formOut.snapTo(1f - motionT(motionMs, 0, 150))
            resultIn.snapTo(motionT(motionMs, 0, 300))
            return@LaunchedEffect
        }
        if (settled || reduced) {
            formOut.snapTo(0f); resultIn.snapTo(1f)
        } else {
            if (fromAsk) formOut.animateTo(0f, tween(150, easing = ReportEase))
            resultIn.animateTo(1f, tween(300, easing = ReportEase))
        }
    }
    val resultHeight = if (fromAsk && motionMs >= 0f) {
        val t = motionT(motionMs, 0, 340)
        426f + (sheetH - 426f) * t
    } else sheetH
    ReportStage(modifier, reduced, settled, closing, skipEntrance = fromAsk || settled, motionMs = motionMs) { px, sp, _, sheetSlide, _ ->
        val animatedH by animateDpAsState(px(if (fromAsk && !settled) sheetH else resultHeight), tween(if (reduced || settled) 0 else 340, easing = ReportEase), label = "resultH")
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(px(1160f))
                .height(if (fromAsk && !settled) animatedH else px(resultHeight))
                .graphicsLayer { translationY = sheetSlide * size.height }
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))),
                        topLeft = Offset(0f, -px(70f).toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, px(70f).toPx()),
                    )
                }
                .background(ReportBg)
                .border(px(1f), ReportLine)
                .focusRequester(rootFocus)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (preview != null || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent preview != null
                    when (event.key) {
                        Key.DirectionLeft -> { focus = "closeResult"; true }
                        Key.DirectionRight -> { if (invalid || signIn) focus = "retry"; true }
                        Key.ButtonA, Key.Enter, Key.DirectionCenter -> {
                            if (focus == "retry") {
                                if (signIn) onOpenNexusSignIn()
                                else status.prepared?.let { CompatReports.backToReport(it, status.rating, status.notes, status.driver) }
                            } else CompatReports.dismiss()
                            true
                        }
                        Key.ButtonB, Key.Back, Key.Escape -> { CompatReports.dismiss(); true }
                        else -> {
                            val code = event.nativeKeyEvent.keyCode
                            if (code == android.view.KeyEvent.KEYCODE_BUTTON_B || code == android.view.KeyEvent.KEYCODE_BACK) {
                                CompatReports.dismiss()
                            }
                            true
                        }
                    }
                },
        ) {
            Row(
                Modifier.fillMaxSize().padding(start = px(40f), end = px(40f), top = px(if (hasComment) 12f else 26f), bottom = px(46f))
                    .graphicsLayer {
                        alpha = resultIn.value
                        translationY = (1f - resultIn.value) * px(12f).toPx()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(px(24f)),
            ) {
                ReportCover(cover, status.game.ifBlank { status.prepared?.draft?.game.orEmpty() }, px(112f), px)
                ResultMark(sent = sent, warn = queued || invalid || signIn, accent = accent, reduced = reduced || (preview != null && preview.motionMs < 0f), sizePx = px(64f), motionMs = preview?.motionMs ?: -1f)
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            signIn -> "Sign in to Nexus"
                            sent -> "Report sent"
                            queued -> "Saved for later"
                            else -> "Could not send that report"
                        },
                        style = titleStyle(sp(if (invalid && !signIn) 34f else 42f), 600, ReportText, sp(48f)),
                    )
                    Spacer(Modifier.height(px(8f)))
                    Text(
                        when {
                            signIn -> status.message
                            sent -> "Thanks, added to the Overclocked compatibility list."
                            queued -> status.message
                            else -> "Go back to the report to try again."
                        },
                        style = bodyStyle(sp(20f), 400, ReportText, sp(28f)),
                    )
                    val meta = listOfNotNull(
                        status.game.takeIf { it.isNotBlank() },
                        status.rating,
                        status.emulator.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank() && !signIn) {
                        Spacer(Modifier.height(px(10f)))
                        Text(meta, style = monoStyle(sp(14f), ReportMuted))
                    }
                    if (hasComment && (sent || queued)) {
                        Spacer(Modifier.height(px(12f)))
                        val label = if (queued) "Comment saved: " else "Comment included: "
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = accent, fontWeight = FontWeight.SemiBold))
                                append(label)
                                pop()
                                append("“${notes.trim()}”")
                            },
                            style = bodyStyle(sp(17f), 400, ReportStrong, sp(24f)),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (invalid || signIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(px(18f)), verticalAlignment = Alignment.CenterVertically) {
                        Text("Not now", style = bodyStyle(sp(16f), 400, ReportMuted), modifier = Modifier.clickable { CompatReports.dismiss() }.padding(px(8f)))
                        Box(
                            Modifier
                                .height(px(56f))
                                .clip(RoundedCornerShape(px(6f)))
                                .background(accent)
                                .then(if (focus == "retry") Modifier.border(px(2f), ReportText, RoundedCornerShape(px(6f))) else Modifier)
                                .clickable {
                                    if (signIn) onOpenNexusSignIn()
                                    else status.prepared?.let { CompatReports.backToReport(it, status.rating, status.notes, status.driver) }
                                }
                                .padding(horizontal = px(22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(if (signIn) "Sign in to Nexus" else "Back to report", style = titleStyle(sp(20f), 600, sendInk(accent)))
                        }
                    }
                }
            }
            ReportFooter(
                editing = false,
                focus = focus,
                details = false,
                ratingPicked = false,
                needsFolder = null,
                username = Ochq.state.value.username,
                glass = isGlassTheme(),
                px = px,
                sp = sp,
                dismissOnly = true,
                onFolder = {},
            )
        }
    }
}

@Composable
private fun ReportStage(
    modifier: Modifier,
    reduced: Boolean,
    settled: Boolean,
    closing: Boolean = false,
    skipEntrance: Boolean = false,
    motionMs: Float = -1f,
    content: @Composable androidx.compose.foundation.layout.BoxScope.(
        px: (Float) -> androidx.compose.ui.unit.Dp,
        sp: (Float) -> androidx.compose.ui.unit.TextUnit,
        fit: Float,
        sheetSlide: Float,
        scrimAlpha: Float,
    ) -> Unit,
) {
    val enter = remember { Animatable(if (settled || skipEntrance) 1f else 0f) }
    val scrim = remember { Animatable(if (settled || skipEntrance) 1f else 0f) }
    val dismiss = remember { Animatable(0f) }
    LaunchedEffect(settled, reduced, closing, skipEntrance, motionMs) {
        if (motionMs >= 0f) {
            enter.snapTo(if (skipEntrance) 1f else motionT(motionMs, 0, 340))
            scrim.snapTo(motionT(motionMs, 0, if (closing) 280 else 280))
            dismiss.snapTo(if (closing) motionT(motionMs, 0, 220) else 0f)
            return@LaunchedEffect
        }
        if (closing) {
            if (reduced) {
                kotlinx.coroutines.coroutineScope {
                    launch { scrim.animateTo(0f, tween(100)) }
                    launch { enter.animateTo(0f, tween(100)) }
                }
            } else {
                kotlinx.coroutines.coroutineScope {
                    launch { dismiss.animateTo(1f, tween(220, easing = ReportDismissEase)) }
                    launch { scrim.animateTo(0f, tween(280, easing = ReportEase)) }
                }
            }
            return@LaunchedEffect
        }
        if (settled || skipEntrance) {
            enter.snapTo(1f); scrim.snapTo(1f); dismiss.snapTo(0f)
        } else if (reduced) {
            kotlinx.coroutines.coroutineScope {
                launch { enter.animateTo(1f, tween(100)) }
                launch { scrim.animateTo(1f, tween(100)) }
            }
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { scrim.animateTo(1f, tween(280, easing = ReportEase)) }
                launch { enter.animateTo(1f, tween(340, easing = ReportEase)) }
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fit = min(constraints.maxWidth / 1920f, constraints.maxHeight / 1080f)
        val canvasPx: (Float) -> androidx.compose.ui.unit.Dp = { v -> with(density) { (v * fit).toDp() } }
        val canvasSp: (Float) -> androidx.compose.ui.unit.TextUnit = { v -> with(density) { (v * fit).toSp() } }
        val slide = when {
            closing && reduced -> 0f
            closing -> dismiss.value
            reduced || settled || skipEntrance -> 0f
            else -> 1f - enter.value
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x38121116))))
                .alpha(scrim.value),
        )
        Box(Modifier.fillMaxSize().alpha(if (reduced && !settled && !skipEntrance) enter.value else 1f)) {
            content(canvasPx, canvasSp, fit, slide, scrim.value)
        }
    }
}

private fun motionT(elapsed: Float, delay: Int, duration: Int): Float {
    if (elapsed <= delay) return 0f
    val t = ((elapsed - delay) / duration.toFloat()).coerceIn(0f, 1f)
    return ReportEase.transform(t)
}

@Composable
private fun rememberStagger(preview: CompatRunReportPreview?, reduced: Boolean, settled: Boolean, delayMs: Int): Float {
    val motion = preview?.motionMs ?: -1f
    if (motion >= 0f && preview?.motion == "entrance") return motionT(motion, delayMs, 280)
    if (settled || reduced || preview != null) return 1f
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        anim.animateTo(1f, tween(280, easing = ReportEase))
    }
    return anim.value
}

@Composable
private fun ReportHeader(
    prepared: CompatReports.Prepared,
    holder: CompatRunReportHolder,
    preview: CompatRunReportPreview?,
    cover: ImageBitmap?,
    focus: String,
    details: Boolean,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    onDriver: () -> Unit,
    onDetails: () -> Unit,
) {
    val driver = (preview?.let { prepared.driver } ?: holder.driver).trim()
    val driverLabel = driver.ifBlank { "Select driver" }
    Row(
        Modifier.offset(y = px(26f)).padding(horizontal = px(40f)).fillMaxWidth().height(px(88f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(22f)),
    ) {
        ReportCover(cover, prepared.draft.game, px(88f), px)
        Column(Modifier.weight(1f)) {
            Text(
                "How did ${prepared.draft.game} run?",
                style = titleStyle(sp(46f), 600, ReportText, sp(52f)),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = px(9f)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(12f))) {
                Text("${prepared.draft.platform} · ${prepared.siteEmulator}", style = monoStyle(sp(16f), ReportStrong))
                Text("/", style = monoStyle(sp(14f), ReportSep))
                Text("Driver", style = monoStyle(sp(16f), ReportMuted))
                // Item 5: dominant, obviously tappable driver
                // field — pill, bigger type, dropdown chevron.
                // Driver pill: always coral-outlined so it reads
                // as tappable; label is width-bounded + weighted
                // so a long Turnip name ellipsizes instead of
                // clipping the whole pill blank.
                Row(
                    Modifier
                        .widthIn(min = px(190f), max = px(460f))
                        .clip(RoundedCornerShape(px(999f)))
                        .background(accent.copy(alpha = if (focus == "driver") 0.22f else 0.12f))
                        .border(px(if (focus == "driver") 2f else 1.5f), accent, RoundedCornerShape(px(999f)))
                        .clickable(onClick = onDriver)
                        .padding(horizontal = px(16f), vertical = px(9f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(px(10f)),
                ) {
                    if (driver.isNotBlank()) Text("✓", style = bodyStyle(sp(17f), 700, accent))
                    Text(
                        driverLabel,
                        style = bodyStyle(sp(18f), 600, if (driver.isBlank()) accent else ReportText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text("▾", style = bodyStyle(sp(19f), 700, accent))
                }
            }
        }
        Text(
            if (details) "Hide details  −" else "Details  +",
            style = bodyStyle(sp(16f), 400, focusLabelColor(focus == "details")),
            modifier = Modifier
                .then(focusWash(focus == "details", accent))
                .clickable(onClick = onDetails)
                .padding(horizontal = px(6f), vertical = px(8f)),
        )
    }
}

@Composable
private fun ReportRatings(
    selected: Int?,
    focus: String,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    reduced: Boolean,
    onPick: (Int) -> Unit,
) {
    val underlineIndex by androidx.compose.animation.core.animateFloatAsState(
        (selected ?: 0).toFloat(),
        tween(if (reduced) 0 else 240, easing = ReportEase),
        label = "underlineX",
    )
    val underlineAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (selected != null) 1f else 0f,
        tween(if (reduced) 0 else 160),
        label = "underlineA",
    )
    Box(
        Modifier
            .offset(y = px(132f))
            .padding(horizontal = px(40f))
            .fillMaxWidth()
            .height(px(88f))
            .drawBehind { drawLine(ReportLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = px(1f).toPx()) }
            .semantics { selectableGroup() },
    ) {
        Row(Modifier.fillMaxSize()) {
            CompatReportCountdown.RATINGS.forEachIndexed { index, name ->
                val focused = focus == "r$index"
                val focusAmt by androidx.compose.animation.core.animateFloatAsState(if (focused) 1f else 0f, tween(if (reduced) 0 else 180), label = "rf$index")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.RadioButton
                            this.selected = selected == index
                        }
                        .drawBehind {
                            if (index > 0) drawLine(ReportLine, Offset(0f, px(22f).toPx()), Offset(0f, size.height - px(22f).toPx()), px(1f).toPx())
                            if (focusAmt > 0.01f) {
                                drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.19f * focusAmt), accent.copy(alpha = 0.025f * focusAmt))))
                                drawRect(accent.copy(alpha = focusAmt), size = androidx.compose.ui.geometry.Size(px(3f).toPx(), size.height))
                            }
                        }
                        .clickable { onPick(index) }
                        .padding(horizontal = px(18f)),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(9f))) {
                        Text(name, style = titleStyle(sp(32f), 500, ReportText, sp(37f)))
                        if (selected == index) Text("✓", style = bodyStyle(sp(22f), 500, accent))
                    }
                    Text(CompatReportCountdown.MEANINGS[index], style = bodyStyle(sp(18f), 400, ReportMuted, sp(24f)))
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.25f)
                .height(px(3f))
                .graphicsLayer {
                    translationX = underlineIndex * size.width
                    alpha = underlineAlpha
                }
                .background(accent),
        )
    }
}

@Composable
private fun ReportComment(
    notes: String,
    lines: Int,
    editing: Boolean,
    focused: Boolean,
    enabled: Boolean,
    topPx: androidx.compose.ui.unit.Dp,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    reduced: Boolean,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onEdit: () -> Unit,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    onLines: (Int) -> Unit = {},
) {
    val height by animateDpAsState(px(16f + 28f * lines), tween(if (reduced) 0 else 240, easing = ReportEase), label = "commentH")
    val underlineOn by androidx.compose.animation.core.animateFloatAsState(if (focused || editing) 1f else 0f, tween(if (reduced) 0 else 180), label = "commentLine")
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        Modifier
            .offset(y = topPx)
            .padding(horizontal = px(40f))
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val stroke = px(1f + underlineOn).toPx()
                val idle = Color.White.copy(alpha = 0.24f)
                val color = Color(
                    red = idle.red + (accent.red - idle.red) * underlineOn,
                    green = idle.green + (accent.green - idle.green) * underlineOn,
                    blue = idle.blue + (accent.blue - idle.blue) * underlineOn,
                    alpha = idle.alpha + (1f - idle.alpha) * underlineOn,
                )
                drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), stroke)
            }
            .then(if (focused && !editing) Modifier.drawBehind {
                drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.02f))))
            } else Modifier)
            .clickable(onClick = onEdit),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(px(18f)),
    ) {
        // Display only. Editing happens in CommentBar (single
        // TextFieldValue owner). A second BasicTextField here —
        // String-valued, sharing the focus requester, hidden at
        // alpha 0 while editing — stole the IME session and its
        // cursor-at-0 made backspace erase nothing.
        Text(
            notes.ifEmpty { "Add a quick comment (optional)" },
            style = bodyStyle(sp(21f), 400, if (notes.isEmpty()) ReportMuted else ReportText, sp(28f)),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = px(7f)),
            onTextLayout = { layout -> onLines(layout.lineCount) },
        )
        Text(
            "${notes.length}/1000",
            style = monoStyle(sp(13f), if (notes.length >= 1000) accent else ReportMuted),
            modifier = Modifier.padding(bottom = px(8f)),
        )
    }
}

@Composable
private fun ReportLower(
    ratingPicked: Boolean,
    paused: Boolean,
    sending: Boolean,
    seconds: Int,
    fraction: Float,
    focus: String,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    topPx: androidx.compose.ui.unit.Dp,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
    onNotNow: () -> Unit,
    onNever: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        Modifier.offset(y = topPx).padding(horizontal = px(40f)).fillMaxWidth().height(px(96f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.width(px(390f))) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(7f))) {
                when {
                    sending -> Text("Sending report…", style = bodyStyle(sp(21f), 400, ReportText))
                    !ratingPicked -> Text("Pick a rating. It sends in 10 seconds.", style = bodyStyle(sp(21f), 400, ReportMuted))
                    paused -> {
                        Text("Paused while you type", style = bodyStyle(sp(21f), 400, ReportText))
                        Text("· $seconds s", style = bodyStyle(sp(21f), 400, ReportText))
                    }
                    else -> {
                        Text("Auto-sending in", style = bodyStyle(sp(21f), 400, ReportText))
                        CountdownNumber(seconds, accent, px, sp, reduced, preview)
                    }
                }
            }
            Box(Modifier.padding(top = px(10f)).fillMaxWidth().height(px(2f)).background(ReportLine).alpha(if (ratingPicked && !sending) 1f else 0f)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(if (paused) accent.copy(alpha = 0.65f) else accent))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(22f))) {
            Text("Not now", style = bodyStyle(sp(16f), 400, focusLabelColor(focus == "later")), modifier = Modifier.then(focusWash(focus == "later", accent)).clickable(onClick = onNotNow).padding(px(8f)))
            Text("Don't ask again", style = bodyStyle(sp(16f), 400, focusLabelColor(focus == "never")), modifier = Modifier.then(focusWash(focus == "never", accent)).clickable(onClick = onNever).padding(px(8f)))
            Box(Modifier.width(px(142f)).height(px(56f)), contentAlignment = Alignment.Center) {
                SendButton(ratingPicked, sending, focus == "send", accent, px, sp, reduced, preview, onSend)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ReportFooter(
    editing: Boolean,
    focus: String,
    details: Boolean,
    ratingPicked: Boolean,
    needsFolder: String?,
    username: String?,
    glass: Boolean,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    dismissOnly: Boolean = false,
    folderFocused: Boolean = false,
    onFolder: () -> Unit,
) {
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(px(46f)).background(ReportBg).drawBehind {
            drawLine(ReportLine, Offset(0f, 0f), Offset(size.width, 0f), px(1f).toPx())
        }.padding(horizontal = px(40f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(24f)),
    ) {
        if (dismissOnly) Hint("B", "Dismiss", px, sp)
        else if (editing) Hint("B", "Close keyboard", px, sp)
        else {
            Hint("A", if (focus == "comment") "Add comment" else if (focus.startsWith("r")) "Rate" else "Select", px, sp)
            Hint("B", if (focus == "comment") "Leave comment" else if (details) "Collapse" else "Dismiss", px, sp)
            Hint("Y", if (details) "Hide details" else "Details", px, sp)
            if (ratingPicked) Hint("X", "Send now", px, sp)
        }
        Spacer(Modifier.weight(1f))
        if (needsFolder != null) {
            Text(
                if (needsFolder == "ppsspp") "Grant the PPSSPP folder to read settings" else "Grant the Azahar folder to read settings",
                style = bodyStyle(sp(13f), 500, LocalAccentColor.current),
                modifier = Modifier.then(focusWash(folderFocused, LocalAccentColor.current)).clickable(onClick = onFolder),
            )
        } else {
            val credit = if (!username.isNullOrBlank()) "Public on Overclocked · credited to $username" else "Public on Overclocked · credited to you"
            Text(credit, style = bodyStyle(sp(13f), 400, ReportMuted))
        }
        if (glass) Spacer(Modifier.width(px(0f)))
    }
}

@Composable
private fun Hint(key: String, label: String, px: (Float) -> androidx.compose.ui.unit.Dp, sp: (Float) -> androidx.compose.ui.unit.TextUnit) {
    // Item 4: Sally Xbox rings (green A / red B / blue X /
    // yellow Y) via the shared glyph, not plain grey boxes.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(8f))) {
        ButtonGlyph(key, null, size = px(26f), fontSp = 13.5f)
        Text(label.uppercase(), style = monoStyle(sp(13.5f), ReportMuted))
    }
}

@Composable
private fun ReportDetails(
    prepared: CompatReports.Prepared,
    holder: CompatRunReportHolder,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    accent: Color,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
) {
    val peak = prepared.fpsPeak ?: 0.0
    val col0 = rememberColumnIn(preview, reduced, 160)
    val col1 = rememberColumnIn(preview, reduced, 195)
    val col2 = rememberColumnIn(preview, reduced, 230)
    Row(Modifier.fillMaxSize().padding(top = px(22f), bottom = px(14f))) {
        Column(Modifier.weight(1f).padding(end = px(28f)).alpha(col0)) {
            Text("Device", style = titleStyle(sp(26f), 500, ReportText, sp(33f)))
            Spacer(Modifier.height(px(9f)))
            Kv("Game", prepared.draft.game, px, sp)
            Kv("Device", prepared.device, px, sp)
            Kv("SoC", prepared.soc, px, sp)
            Kv("RAM", prepared.ram, px, sp)
            Kv("GPU", prepared.gpu, px, sp)
            Kv("OS", prepared.os, px, sp)
        }
        Box(Modifier.width(px(1f)).fillMaxHeight().background(ReportLine))
        Column(Modifier.weight(1f).padding(horizontal = px(28f)).alpha(col1)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Performance", style = titleStyle(sp(26f), 500, ReportText, sp(33f)))
                Text("FPS", style = monoStyle(sp(14f), ReportMuted))
            }
            Spacer(Modifier.height(px(9f)))
            if (prepared.fpsAvg == null && prepared.fpsPeak == null && prepared.fpsLow == null) {
                Text("Not recorded on this device", style = bodyStyle(sp(16f), 400, ReportMuted))
            } else {
                FpsRow("Average", prepared.fpsAvg, peak, accent, true, px, sp, reduced, preview)
                FpsRow("Peak", prepared.fpsPeak, peak, accent, false, px, sp, reduced, preview)
                FpsRow("Low", prepared.fpsLow, peak, accent, false, px, sp, reduced, preview)
                Text("Relative to peak FPS", style = bodyStyle(sp(13f), 400, ReportMuted), modifier = Modifier.padding(top = px(5f)))
            }
            Spacer(Modifier.height(px(12f)))
            Box(Modifier.fillMaxWidth().height(px(1f)).background(ReportLine))
            Kv("Session", "${prepared.draft.sessionMinutes} min", px, sp, 51f)
            Kv("Emulator", prepared.siteEmulator, px, sp, 51f)
            if (prepared.version.isNotBlank()) Kv("Version", prepared.version, px, sp, 51f)
        }
        Box(Modifier.width(px(1f)).fillMaxHeight().background(ReportLine))
        Column(Modifier.weight(1.45f).padding(start = px(28f)).verticalScroll(rememberScrollState()).alpha(col2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Emulator settings", style = titleStyle(sp(26f), 500, ReportText, sp(33f)))
                Text(
                    when {
                        holder.settingsUnknown -> "Unknown"
                        holder.manualKeys.isNotEmpty() -> "You set this"
                        holder.pulledSource == "pulled_per_game" -> "Pulled · per-game"
                        holder.pulledSource == "pulled_global" -> "Pulled · global"
                        else -> "Not pulled"
                    },
                    style = monoStyle(sp(13f), ReportMuted),
                )
            }
            Spacer(Modifier.height(px(9f)))
            // "Don't know settings" toggle: rating + comment
            // still send, settings honestly marked unknown.
            Row(
                Modifier.fillMaxWidth().height(px(46f))
                    .then(focusWash(holder.focus == "setunknown", accent))
                    .clickable {
                        holder.focus = "setunknown"
                        holder.settingsUnknown = !holder.settingsUnknown
                        holder.countdown.noteFocusMoved(SystemClock.elapsedRealtime())
                    }
                    .drawBehind { drawLine(ReportLine, Offset(0f, size.height), Offset(size.width, size.height), px(1f).toPx()) }
                    .padding(horizontal = px(8f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Don't know settings", style = bodyStyle(sp(18f), 400, ReportText))
                Text(if (holder.settingsUnknown) "✓ On" else "Off", style = bodyStyle(sp(18f), 500, if (holder.settingsUnknown) accent else ReportMuted))
            }
            if (!holder.settingsUnknown) {
                // Schema fields first (blank = tap to set), then
                // any extra pulled keys. Every row is a dropdown
                // with Don't know + Other/custom escape.
                val schema = CompatSettingSchemas.fields(prepared.siteEmulator, prepared.draft.emulatorLabel, prepared.draft.packageName)
                val keys = (schema.map { it.key } + holder.settings.keys).distinct()
                keys.forEach { key ->
                    val value = holder.settings[key].orEmpty()
                    Row(
                        Modifier.fillMaxWidth().height(px(46f))
                            .then(focusWash(holder.focus == "set:$key", accent))
                            .clickable {
                                holder.focus = "set:$key"
                                holder.countdown.noteFocusMoved(SystemClock.elapsedRealtime())
                                holder.expand = "setting:$key"
                                holder.focus = "sv0"
                            }
                            .drawBehind { drawLine(ReportLine, Offset(0f, size.height), Offset(size.width, size.height), px(1f).toPx()) }
                            .padding(horizontal = px(8f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(px(10f)), verticalAlignment = Alignment.Bottom) {
                            Text(CompatSettingSchemas.label(prepared.siteEmulator, key), style = bodyStyle(sp(18f), 400, ReportText))
                            Text(key, style = monoStyle(sp(13f), ReportMuted))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(8f))) {
                            Text(
                                value.ifBlank { "Set" },
                                style = bodyStyle(sp(18f), 500, if (value.isBlank()) ReportMuted else accent),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text("▾", style = bodyStyle(sp(16f), 600, accent))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportDrivers(
    prepared: CompatReports.Prepared,
    holder: CompatRunReportHolder,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    onPickDriverFolder: () -> Unit,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
) {
    // Item 5: the driver list scrolls (it was a fixed Column
    // clipped by the panel) and follows D-pad focus.
    val driverScroll = rememberScrollState()
    val driverScope = androidx.compose.runtime.rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(holder.focus) {
        val i = holder.focus.removePrefix("d").toIntOrNull() ?: return@LaunchedEffect
        val rowPx = with(density) { px(52f).toPx() }
        driverScope.launch { driverScroll.animateScrollTo((i * rowPx).toInt()) }
    }
    Column(Modifier.fillMaxSize().padding(top = px(16f))) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Choose driver", style = titleStyle(sp(26f), 600, ReportText, sp(33f)))
            Text(
                holder.driver.trim().ifBlank { "None selected" },
                style = bodyStyle(sp(16f), 600, accent),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = px(520f)).clip(RoundedCornerShape(px(999f))).background(accent.copy(alpha = 0.14f)).border(px(1.5f), accent, RoundedCornerShape(px(999f))).padding(horizontal = px(14f), vertical = px(7f)),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(driverScroll)) {
        prepared.driverChoices.forEachIndexed { index, choice ->
            val current = choice == holder.driver
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = px(3f))
                    .height(px(54f))
                    .clip(RoundedCornerShape(px(10f)))
                    .background(if (current) accent.copy(alpha = 0.16f) else if (holder.focus == "d$index") Color.White.copy(alpha = 0.07f) else Color.Transparent)
                    .border(px(if (current || holder.focus == "d$index") 1.5f else 1f), if (current || holder.focus == "d$index") accent else ReportLine, RoundedCornerShape(px(10f)))
                    .clickable {
                        holder.focus = "d$index"
                        selectDriverChoice(holder, choice, onPickDriverFolder)
                    }
                    .padding(horizontal = px(16f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(choice, style = bodyStyle(sp(21f), if (current) 600 else 400, if (current) accent else ReportText), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (current) Text("✓ Selected", style = bodyStyle(sp(17f), 700, accent))
                else Text("›", style = bodyStyle(sp(22f), 600, ReportMuted))
            }
        }
        }
        Text(
            "Link a driver folder",
            style = bodyStyle(sp(19f), 400, accent),
            modifier = Modifier.then(focusWash(holder.focus == "dlink", accent)).clickable(onClick = onPickDriverFolder).padding(vertical = px(12f)),
        )
    }
}

@Composable
private fun Kv(label: String, value: String, px: (Float) -> androidx.compose.ui.unit.Dp, sp: (Float) -> androidx.compose.ui.unit.TextUnit, height: Float = 46f) {
    if (value.isBlank()) return
    Row(
        Modifier.fillMaxWidth().height(px(height)).drawBehind {
            drawLine(ReportLine, Offset(0f, size.height), Offset(size.width, size.height), px(1f).toPx())
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = bodyStyle(sp(21f), 400, ReportMuted))
        Text(value, style = bodyStyle(sp(19f), 500, ReportText), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FpsRow(
    label: String,
    value: Double?,
    peak: Double,
    accent: Color,
    lead: Boolean,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
) {
    val shown = value ?: 0.0
    val frac = if (peak <= 0.0) 0f else (shown / peak).toFloat().coerceIn(0f, 1f)
    val grown = remember { Animatable(0f) }
    LaunchedEffect(frac, reduced, preview) {
        if (preview?.motion == "details" && preview.motionMs >= 0f) {
            grown.snapTo(frac * motionT(preview.motionMs, 160, 440))
        } else if (reduced || (preview != null && preview.motionMs < 0f)) {
            grown.snapTo(frac)
        } else {
            grown.snapTo(0f)
            grown.animateTo(frac, tween(440, easing = ReportEase))
        }
    }
    val bar = grown.value
    Row(Modifier.fillMaxWidth().height(px(43f)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(px(12f))) {
        Text(label, style = bodyStyle(sp(21f), 400, ReportMuted), modifier = Modifier.width(px(74f)))
        Box(Modifier.weight(1f).height(px(5f)).background(ReportLine)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(bar).background(if (lead) accent else ReportText.copy(alpha = 0.55f)))
        }
        Text("%.1f".format(shown), style = bodyStyle(sp(19f), 500, ReportText), modifier = Modifier.width(px(64f)))
    }
}

@Composable
private fun ReportSettingChoices(
    key: String,
    prepared: CompatReports.Prepared,
    holder: CompatRunReportHolder,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
) {
    val choices = settingChoices(prepared.siteEmulator, key)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().padding(top = px(16f))) {
        Text(humanizeSetting(key), style = titleStyle(sp(26f), 500, ReportText, sp(33f)))
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            choices.forEachIndexed { index, choice ->
                val current = holder.settings[key] == choice
                Row(
                    Modifier.fillMaxWidth().height(px(52f))
                        .then(focusWash(holder.focus == "sv$index", accent))
                        .clickable {
                            holder.countdown.noteFocusMoved(SystemClock.elapsedRealtime())
                            applySettingChoice(holder, key, choice)
                        }
                        .drawBehind { drawLine(ReportLine, Offset(0f, size.height), Offset(size.width, size.height), px(1f).toPx()) }
                        .padding(horizontal = px(14f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(choice, style = bodyStyle(sp(21f), 400, if (current) accent else ReportText))
                    if (current) Text("✓", style = bodyStyle(sp(18f), 500, accent))
                }
            }
        }
    }
}

/**
 * Item 8: slim comment bar directly above the keyboard. The
 * full sheet hides while typing (it used to be imePadding'd
 * to the top of the screen, hints only visible); dismissing
 * the keyboard / Done / B returns the full compat screen.
 * Backspace works via TextFieldValue selection + explicit
 * DEL handling for IMEs that send key events.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.CommentBar(
    holder: CompatRunReportHolder,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    focusRequester: FocusRequester,
    onChange: (TextFieldValue) -> Unit,
    onDone: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { keyboard?.hide() }
    }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .imePadding()
            .fillMaxWidth()
            .background(ReportBg)
            .border(px(1f), ReportTopLine)
            .padding(horizontal = px(40f), vertical = px(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(18f)),
    ) {
        BasicTextField(
            value = holder.commentValue,
            onValueChange = onChange,
            maxLines = 3,
            textStyle = bodyStyle(sp(21f), 400, ReportText, sp(28f)),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide(); onDone() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { ev ->
                    // Hardware/IME key-event backspace (some IMEs
                    // send KEYCODE_DEL instead of deleteSurroundingText).
                    if (ev.type == KeyEventType.KeyDown &&
                        (ev.key == Key.Backspace || ev.key.nativeKeyCode == android.view.KeyEvent.KEYCODE_DEL)
                    ) {
                        val v = holder.commentValue
                        val sel = v.selection
                        when {
                            sel.start != sel.end -> {
                                onChange(TextFieldValue(v.text.removeRange(sel.min, sel.max), TextRange(sel.min)))
                                return@onPreviewKeyEvent true
                            }
                            sel.start > 0 -> {
                                onChange(TextFieldValue(v.text.removeRange(sel.start - 1, sel.start), TextRange(sel.start - 1)))
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Delete) {
                        val v = holder.commentValue
                        val sel = v.selection
                        if (sel.start == sel.end && sel.start < v.text.length) {
                            onChange(TextFieldValue(v.text.removeRange(sel.start, sel.start + 1), TextRange(sel.start)))
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            decorationBox = { inner ->
                if (holder.commentValue.text.isEmpty()) {
                    Text("Add a quick comment (optional)", style = bodyStyle(sp(21f), 400, ReportMuted, sp(28f)))
                }
                inner()
            },
        )
        Text("${holder.notes.length}/1000", style = monoStyle(sp(14f), ReportMuted))
        Text(
            "Done",
            style = bodyStyle(sp(19f), 600, accent),
            modifier = Modifier.clickable { keyboard?.hide(); onDone() }.padding(px(10f)),
        )
    }
}

@Composable
private fun ReportCover(cover: ImageBitmap?, title: String, size: androidx.compose.ui.unit.Dp, px: (Float) -> androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(px(7f))).background(Color(0xFF211B24))) {
        if (cover != null) {
            Image(cover, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(title.take(2).uppercase().ifBlank { "R" }, style = titleStyle(with(LocalDensity.current) { (size.toPx() * 0.28f).toSp() }, 600, ReportText), modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun ResultMark(sent: Boolean, warn: Boolean, accent: Color, reduced: Boolean, sizePx: androidx.compose.ui.unit.Dp, motionMs: Float = -1f) {
    val circle = remember { Animatable(if (motionMs >= 0f) motionT(motionMs, 0, 380) else if (reduced) 1f else 0f) }
    val check = remember { Animatable(if (motionMs >= 0f) motionT(motionMs, 160, 280) else if (reduced) 1f else 0f) }
    val scale = remember { Animatable(if (motionMs >= 0f) 0.7f + 0.4f * motionT(motionMs, 0, 300) else if (reduced) 1f else 0.7f) }
    LaunchedEffect(reduced, motionMs) {
        if (motionMs >= 0f) {
            circle.snapTo(motionT(motionMs, 0, 380))
            check.snapTo(motionT(motionMs, 160, 280))
            scale.snapTo(0.7f + 0.3f * motionT(motionMs, 0, 460))
            return@LaunchedEffect
        }
        if (reduced) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            launch { circle.animateTo(1f, tween(380, easing = ReportEase)) }
            launch {
                delay(160)
                check.animateTo(1f, tween(280, easing = ReportEase))
            }
        }
    }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        scale.animateTo(1.1f, tween(300, easing = ReportEase))
        scale.animateTo(1f, tween(160, easing = ReportEase))
    }
    val stroke = if (warn) ReportWarn else accent
    Canvas(Modifier.size(sizePx).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
        val r = size.minDimension / 2f - 3f
        drawArc(stroke, -90f, 360f * circle.value, false, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val path = Path()
        if (sent) {
            path.moveTo(size.width * 0.30f, size.height * 0.52f)
            path.lineTo(size.width * 0.44f, size.height * 0.66f)
            path.lineTo(size.width * 0.72f, size.height * 0.34f)
        } else {
            path.moveTo(size.width * 0.50f, size.height * 0.30f)
            path.lineTo(size.width * 0.50f, size.height * 0.55f)
            path.moveTo(size.width * 0.50f, size.height * 0.68f)
            path.lineTo(size.width * 0.50f, size.height * 0.70f)
        }
        val measure = PathMeasure()
        measure.setPath(path, false)
        val dest = Path()
        measure.getSegment(0f, measure.length * check.value, dest, true)
        drawPath(dest, stroke, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun rememberColumnIn(preview: CompatRunReportPreview?, reduced: Boolean, delayMs: Int): Float {
    val motion = preview?.motionMs ?: -1f
    if (motion >= 0f && preview?.motion == "details") return motionT(motion, delayMs, 260)
    if (preview != null || reduced) return 1f
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        anim.animateTo(1f, tween(260, easing = ReportEase))
    }
    return anim.value
}

@Composable
private fun CountdownNumber(
    seconds: Int,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
) {
    val rise = remember { Animatable(1f) }
    LaunchedEffect(seconds) {
        if (reduced || (preview != null && preview.motionMs < 0f)) {
            rise.snapTo(1f)
        } else {
            rise.snapTo(0f)
            rise.animateTo(1f, tween(180, easing = ReportEase))
        }
    }
    val risePx = with(LocalDensity.current) { px(5f).toPx() }
    Text(
        "$seconds",
        style = titleStyle(sp(25f), 600, accent, sp(30f)),
        modifier = Modifier.graphicsLayer {
            alpha = 0.65f + 0.35f * rise.value
            translationY = (1f - rise.value) * risePx
        },
    )
}

@Composable
private fun SendButton(
    visible: Boolean,
    sending: Boolean,
    focused: Boolean,
    accent: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    reduced: Boolean,
    preview: CompatRunReportPreview?,
    onSend: () -> Unit,
) {
    val shown = remember { Animatable(if (visible) 1f else 0f) }
    val fadeIn = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, reduced, preview) {
        if (!visible) {
            shown.snapTo(0f); fadeIn.snapTo(0f)
        } else if (reduced || (preview != null && preview.motionMs < 0f)) {
            shown.snapTo(1f); fadeIn.snapTo(1f)
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { fadeIn.animateTo(1f, tween(200, easing = ReportEase)) }
                launch { shown.animateTo(1f, tween(240, easing = ReportEase)) }
            }
        }
    }
    val fade = if (visible) fadeIn.value else 0f
    val motion = if (visible) shown.value else 0f
    if (fade <= 0.01f && !visible) return
    val ink = sendInk(accent)
    Row(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = fade
                translationY = (1f - motion) * px(8f).toPx()
                scaleX = 0.97f + 0.03f * motion
                scaleY = 0.97f + 0.03f * motion
            }
            .clip(RoundedCornerShape(px(6f)))
            .background(accent)
            .then(if (focused) Modifier.border(px(2f), ReportText, RoundedCornerShape(px(6f))) else Modifier)
            .clickable(enabled = visible && !sending, onClick = onSend),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(if (sending) "Sending…" else "Send", style = titleStyle(sp(if (sending) 18f else 22f), 600, ink))
        if (!sending) {
            Spacer(Modifier.width(px(12f)))
            Box(
                Modifier.size(px(22f)).border(px(1f), ink.copy(alpha = 0.4f), RoundedCornerShape(px(3f))),
                contentAlignment = Alignment.Center,
            ) { Text("X", style = monoStyle(sp(12f), ink)) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ResultBody(
    status: CompatReports.Prompt.Status,
    cover: ImageBitmap?,
    accent: Color,
    reduced: Boolean,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    alpha: Float,
    focus: String,
    onFocus: (String) -> Unit,
    onOpenNexusSignIn: () -> Unit,
) {
    val queued = status.kind == CompatReports.StatusKind.QUEUED
    val invalid = status.kind == CompatReports.StatusKind.INVALID
    val sent = !queued && !invalid
    val notes = status.notes
    val hasComment = notes.isNotBlank()
    val announce = LocalView.current
    LaunchedEffect(status.message, status.kind) {
        announce.announceForAccessibility(status.message.ifBlank { if (sent) "Report sent" else "Could not send that report" })
    }
    Row(
        Modifier
            .fillMaxSize()
            .padding(start = px(40f), end = px(40f), top = px(if (hasComment) 12f else 26f), bottom = px(46f))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .graphicsLayer {
                this.alpha = alpha
                translationY = (1f - alpha) * px(12f).toPx()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(24f)),
    ) {
        ReportCover(cover, status.game.ifBlank { status.prepared?.draft?.game.orEmpty() }, px(112f), px)
        ResultMark(sent = sent, warn = queued || invalid, accent = accent, reduced = reduced, sizePx = px(64f))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    sent -> "Report sent"
                    queued -> "Saved for later"
                    else -> "Could not send that report"
                },
                style = titleStyle(sp(if (invalid) 34f else 42f), 600, ReportText, sp(48f)),
            )
            Spacer(Modifier.height(px(8f)))
            Text(
                when {
                    sent -> "Thanks, added to the Overclocked compatibility list."
                    queued -> status.message
                    else -> "Go back to the report to try again."
                },
                style = bodyStyle(sp(20f), 400, ReportText, sp(28f)),
            )
            val meta = listOfNotNull(status.game.takeIf { it.isNotBlank() }, status.rating, status.emulator.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(px(10f)))
                Text(meta, style = monoStyle(sp(14f), ReportMuted))
            }
            if (hasComment && (sent || queued)) {
                Spacer(Modifier.height(px(12f)))
                val label = if (queued) "Comment saved: " else "Comment included: "
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(color = accent, fontWeight = FontWeight.SemiBold))
                        append(label)
                        pop()
                        append("“${notes.trim()}”")
                    },
                    style = bodyStyle(sp(17f), 400, ReportStrong, sp(24f)),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (invalid) {
            Row(horizontalArrangement = Arrangement.spacedBy(px(18f)), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Not now",
                    style = bodyStyle(sp(16f), 400, if (focus == "later") ReportText else ReportMuted),
                    modifier = Modifier
                        .then(focusWash(focus == "later", accent))
                        .clickable {
                            onFocus("later")
                            CompatReports.dismiss()
                        }
                        .padding(px(8f)),
                )
                Box(
                    Modifier
                        .height(px(56f))
                        .clip(RoundedCornerShape(px(6f)))
                        .background(accent)
                        .then(if (focus == "retry") Modifier.border(px(2f), ReportText, RoundedCornerShape(px(6f))) else Modifier)
                        .clickable {
                            onFocus("retry")
                            status.prepared?.let { CompatReports.backToReport(it, status.rating, status.notes, status.driver) }
                        }
                        .padding(horizontal = px(22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Back to report", style = titleStyle(sp(20f), 600, sendInk(accent)))
                }
            }
        }
    }
}

@Composable
private fun rememberReportCover(gameId: String): ImageBitmap? {
    val inspect = LocalInspectionMode.current
    if (inspect) return null
    val context = LocalContext.current
    val repo = remember { com.overclocked.launcher.data.LauncherRepository(context.applicationContext) }
    val art by repo.gameArtwork.collectAsState(initial = emptyMap())
    return rememberArtworkBitmap(context, art[gameId], maxDim = 256)
}

@Composable
private fun rememberReportReducedMotion(): Boolean {
    val context = LocalContext.current
    val inspect = LocalInspectionMode.current
    val reduce = LocalReduceEffects.current
    return remember(inspect, reduce) {
        if (inspect || reduce) true
        else {
            val animator = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
            val transition = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) }.getOrDefault(1f)
            animator == 0f || transition == 0f
        }
    }
}

private fun handleResultKey(
    event: androidx.compose.ui.input.key.KeyEvent,
    status: CompatReports.Prompt.Status,
    focus: String,
    onFocus: (String) -> Unit,
): Boolean {
    val invalid = status.kind == CompatReports.StatusKind.INVALID
    val code = event.nativeKeyEvent.keyCode
    val left = event.key == Key.DirectionLeft || code == android.view.KeyEvent.KEYCODE_DPAD_LEFT
    val right = event.key == Key.DirectionRight || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
    val activate = event.key == Key.ButtonA || event.key == Key.Enter || event.key == Key.DirectionCenter ||
        code == android.view.KeyEvent.KEYCODE_BUTTON_A || code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
        code == android.view.KeyEvent.KEYCODE_ENTER
    val dismiss = event.key == Key.ButtonB || event.key == Key.Back || event.key == Key.Escape ||
        code == android.view.KeyEvent.KEYCODE_BUTTON_B || code == android.view.KeyEvent.KEYCODE_BACK ||
        code == android.view.KeyEvent.KEYCODE_ESCAPE
    return when {
        left -> {
            if (invalid) onFocus("later")
            true
        }
        right -> {
            if (invalid) onFocus("retry")
            true
        }
        activate -> {
            if (invalid && focus == "retry") {
                status.prepared?.let { CompatReports.backToReport(it, status.rating, status.notes, status.driver) }
            } else {
                CompatReports.dismiss()
            }
            true
        }
        dismiss -> {
            CompatReports.dismiss()
            true
        }
        else -> true
    }
}

@Composable
private fun focusLabelColor(focused: Boolean): Color {
    val color by animateColorAsState(
        if (focused) ReportText else ReportMuted,
        tween(180),
        label = "focusLabel",
    )
    return color
}

private fun handleAskKey(
    key: Key,
    holder: CompatRunReportHolder,
    prepared: CompatReports.Prepared,
    onSend: () -> Unit,
    onBack: () -> Unit,
    onNever: () -> Unit,
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    onDetails: () -> Unit,
): Boolean {
    holder.countdown.noteFocusMoved(SystemClock.elapsedRealtime())
    val rows = focusRows(holder)
    val current = holder.focus
    fun move(dx: Int, dy: Int) {
        val ri = rows.indexOfFirst { current in it }.coerceAtLeast(0)
        if (dx != 0) {
            val row = rows[ri]
            val ci = row.indexOf(current).coerceAtLeast(0)
            holder.focus = row[(ci + dx).coerceIn(0, row.lastIndex)]
        } else {
            val ni = (ri + dy).coerceIn(0, rows.lastIndex)
            if (ni != ri) {
                val row = rows[ni]
                holder.focus = when {
                    row.firstOrNull() == "r0" -> "r${holder.lastRating}"
                    row.firstOrNull() == "later" && holder.countdown.rating != null -> "send"
                    row.firstOrNull()?.startsWith("d") == true -> row.first()
                    else -> row.first()
                }
            }
        }
        if (holder.focus.startsWith("r")) holder.lastRating = holder.focus.drop(1).toIntOrNull() ?: holder.lastRating
        if (current == "comment" && holder.focus != "comment") holder.countdown.blurComment(SystemClock.elapsedRealtime())
        if (holder.focus == "comment") holder.countdown.focusComment(SystemClock.elapsedRealtime())
    }
    return when (key) {
        Key.DirectionLeft -> { move(-1, 0); true }
        Key.DirectionRight -> { move(1, 0); true }
        Key.DirectionUp -> { move(0, -1); true }
        Key.DirectionDown -> { move(0, 1); true }
        Key.ButtonA, Key.Enter, Key.DirectionCenter -> { activateFocus(holder, prepared, onSend, onNever, onDetails, onPickDriverFolder, onPickConfigFolder); true }
        Key.ButtonB, Key.Back, Key.Escape -> { onBack(); true }
        Key.ButtonX -> { onSend(); true }
        Key.ButtonY -> { onDetails(); true }
        else -> true
    }
}

private fun activateFocus(
    holder: CompatRunReportHolder,
    prepared: CompatReports.Prepared,
    onSend: () -> Unit,
    onNever: () -> Unit,
    onDetails: () -> Unit,
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
) {
    val f = holder.focus
    when {
        f.startsWith("r") -> {
            val i = f.drop(1).toIntOrNull() ?: return
            holder.lastRating = i
            holder.countdown.pickRating(CompatReportCountdown.RATINGS[i], SystemClock.elapsedRealtime())
        }
        f == "details" -> onDetails()
        f == "driver" -> holder.expand = if (holder.expand == "driver") null else "driver"
        f == "comment" -> {
            holder.commentValue = TextFieldValue(holder.notes, TextRange(holder.notes.length))
            holder.editing = true
            holder.countdown.focusComment(SystemClock.elapsedRealtime())
            holder.commentEditNonce += 1
        }
        f == "send" -> onSend()
        f == "later" -> CompatReports.dismiss()
        f == "never" -> onNever()
        f == "folder" -> prepared.needsFolder?.let(onPickConfigFolder)
        f == "dlink" -> onPickDriverFolder()
        f.startsWith("set:") -> {
            holder.expand = "setting:${f.removePrefix("set:")}"
            holder.focus = "sv0"
        }
        f == "setunknown" -> holder.settingsUnknown = !holder.settingsUnknown
        f.startsWith("sv") -> {
            val key = holder.expand?.removePrefix("setting:") ?: return
            val i = f.drop(2).toIntOrNull() ?: return
            val choice = settingChoices(prepared.siteEmulator, key).getOrNull(i) ?: return
            applySettingChoice(holder, key, choice)
        }
        f.startsWith("d") -> {
            val i = f.drop(1).toIntOrNull() ?: return
            val choice = prepared.driverChoices.getOrNull(i) ?: return
            selectDriverChoice(holder, choice, onPickDriverFolder)
        }
    }
}

private fun selectDriverChoice(holder: CompatRunReportHolder, choice: String, onPickDriverFolder: () -> Unit) {
    when (choice) {
        "Link a driver folder" -> onPickDriverFolder()
        "Other" -> holder.expand = null
        else -> {
            holder.driverPicked = true
            holder.driver = choice
            holder.countdown.changeDriver(choice, SystemClock.elapsedRealtime())
            holder.expand = null
            holder.focus = "driver"
        }
    }
}

private fun focusRows(holder: CompatRunReportHolder): List<List<String>> {
    val rows = mutableListOf(listOf("driver", "details"), listOf("r0", "r1", "r2", "r3"))
    if (holder.expand == "driver") {
        rows += holder.driverChoices.indices.map { "d$it" } + "dlink"
    }
    if (holder.expand == "details") {
        rows += listOf("setunknown") +
            (holder.schemaKeys + holder.settings.keys).distinct().map { "set:$it" }
    }
    holder.expand?.takeIf { it.startsWith("setting:") }?.let { exp ->
        val key = exp.removePrefix("setting:")
        rows += settingChoices(holder.siteEmulator, key).indices.map { "sv$it" }
    }
    rows += listOf("comment")
    rows += listOfNotNull("later", "never", "send".takeIf { holder.countdown.rating != null })
    if (holder.needsFolder != null) rows += listOf("folder")
    return rows
}

private fun commentLineCount(notes: String, editing: Boolean, preview: CompatRunReportPreview?): Int {
    if (notes.isEmpty() && !editing) return 1
    if (preview?.editing == true || preview?.paused == true) return 3
    val estimated = ceil(notes.length / 54.0).toInt().coerceIn(1, 3)
    return maxOf(if (editing) 2 else 1, estimated)
}

private fun humanizeSetting(key: String): String = CompatSettingSchemas.label("", key)

/** Apply a dropdown pick: Don't know omits the key, Other /
 *  free-text opens the text bar above the keyboard. */
private fun applySettingChoice(holder: CompatRunReportHolder, key: String, choice: String) {
    when (choice) {
        CompatSettingSchemas.DONT_KNOW -> {
            holder.settings = holder.settings - key
            holder.manualKeys = holder.manualKeys - key
            holder.expand = "details"
            holder.focus = "set:$key"
        }
        CompatSettingSchemas.OTHER -> {
            val current = holder.settings[key].orEmpty()
            holder.commentValue = TextFieldValue(current, TextRange(current.length))
            holder.settingTextKey = key
            holder.editing = true
            holder.countdown.focusComment(SystemClock.elapsedRealtime())
            holder.commentEditNonce += 1
        }
        else -> {
            holder.settings = holder.settings + (key to choice)
            holder.manualKeys = holder.manualKeys + key
            holder.settingsUnknown = false
            holder.expand = "details"
            holder.focus = "set:$key"
        }
    }
}

private fun sendInk(accent: Color): Color {
    fun channel(v: Float): Float = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    fun luminance(c: Color): Float = 0.2126f * channel(c.red) + 0.7152f * channel(c.green) + 0.0722f * channel(c.blue)
    fun contrast(a: Color, b: Color): Float {
        val l1 = luminance(a)
        val l2 = luminance(b)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05f) / (lo + 0.05f)
    }
    return if (contrast(accent, ReportSendInk) >= contrast(accent, Color.White)) ReportSendInk else Color.White
}

private fun titleStyle(size: androidx.compose.ui.unit.TextUnit, weight: Int, color: Color, line: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified) =
    TextStyle(fontFamily = RiftTitleFont, fontSize = size, fontWeight = FontWeight(weight), color = color, lineHeight = line, letterSpacing = (size.value * -0.025f).sp)

private fun bodyStyle(size: androidx.compose.ui.unit.TextUnit, weight: Int, color: Color, line: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified) =
    TextStyle(fontFamily = RiftBodyFont, fontSize = size, fontWeight = FontWeight(weight), color = color, lineHeight = line)

private fun monoStyle(size: androidx.compose.ui.unit.TextUnit, color: Color) =
    TextStyle(fontFamily = RiftMonoFont, fontSize = size, fontWeight = FontWeight.Normal, color = color)

@Composable
private fun focusWash(focused: Boolean, accent: Color): Modifier {
    val amount by androidx.compose.animation.core.animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "focusWash")
    if (amount <= 0.01f) return Modifier
    return Modifier.drawBehind {
        drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f * amount), accent.copy(alpha = 0.02f * amount))))
        drawLine(accent.copy(alpha = amount), Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2.dp.toPx())
    }
}

@Suppress("unused")
private fun unusedDensity(density: Density) = density
