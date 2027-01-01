package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.ArtworkFitMode
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.readableOn
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PanelEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val CloseEase = CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
private val SheenEase = CubicBezierEasing(0.3f, 0.1f, 0.2f, 1f)
private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val PanelBg = Color(0xFF121116)
private val PanelText = Color(0xFFF2F1F5)
private val PanelMuted = Color(0xFF8F8D99)
private val PanelLine = Color.White.copy(alpha = 0.08f)
private val CaptionColor = Color(0xFFC5C3CD)
private val ChevIdle = Color(0xFF696771)
private val HintA = Color(0xFF75C99A)

private data class PanelAction(
    val id: String,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val value: String? = null,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

private data class CoverPose(
    val x: Float,
    val y: Float,
    val rot: Float,
    val scale: Float,
    val alpha: Float,
)

/**
 * Sally console-view game Options. 1920 canvas, scaled with [canvasPx].
 * Play is the only filled action. The panel is opaque and traps focus.
 *
 * [previewSettled] freezes the open pose. [previewTimeMs] seeks the
 * entrance clock so Paparazzi can capture a frame. [previewCloseMs]
 * seeks the 220 ms close.
 */
@Composable
fun ConsoleGameOptionsPanel(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    heroArt: ImageBitmap?,
    artworkFit: ArtworkFit,
    playtime: PlaytimeEntry?,
    onPlay: () -> Unit,
    onDetails: (() -> Unit)?,
    onPin: () -> Unit,
    onHide: () -> Unit,
    onReportCompat: (() -> Unit)?,
    onRemovePc: (() -> Unit)?,
    onChangeEmulator: () -> Unit,
    onEmulatorInfo: () -> Unit,
    onOpenFile: (() -> Unit)?,
    onChangeArtwork: (() -> Unit)?,
    onScrapeArtwork: (() -> Unit)?,
    onBrowseArtwork: (() -> Unit)?,
    onArtworkFit: (() -> Unit)?,
    onSaveFit: (ArtworkFit) -> Unit,
    onDismiss: () -> Unit,
    previewSettled: Boolean = false,
    previewFocus: String = "play",
    previewTimeMs: Float? = null,
    previewCloseMs: Float? = null,
    previewReduced: Boolean = false,
) {
    val inspection = LocalInspectionMode.current
    val preview = previewSettled || inspection || previewTimeMs != null || previewCloseMs != null
    val body: @Composable () -> Unit = {
        ConsoleGameOptionsBody(
            game, emulatorLabel, boxArt, heroArt, artworkFit, playtime,
            onPlay, onDetails, onPin, onHide, onReportCompat, onRemovePc,
            onChangeEmulator, onEmulatorInfo, onOpenFile, onChangeArtwork,
            onScrapeArtwork, onBrowseArtwork, onArtworkFit, onSaveFit, onDismiss,
            preview, previewSettled || (inspection && previewTimeMs == null && previewCloseMs == null),
            previewFocus, previewTimeMs, previewCloseMs, previewReduced,
        )
    }
    if (preview) body()
    else Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { body() }
}

@Composable
private fun ConsoleGameOptionsBody(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    heroArt: ImageBitmap?,
    artworkFit: ArtworkFit,
    playtime: PlaytimeEntry?,
    onPlay: () -> Unit,
    onDetails: (() -> Unit)?,
    onPin: () -> Unit,
    onHide: () -> Unit,
    onReportCompat: (() -> Unit)?,
    onRemovePc: (() -> Unit)?,
    onChangeEmulator: () -> Unit,
    onEmulatorInfo: () -> Unit,
    onOpenFile: (() -> Unit)?,
    onChangeArtwork: (() -> Unit)?,
    onScrapeArtwork: (() -> Unit)?,
    onBrowseArtwork: (() -> Unit)?,
    onArtworkFit: (() -> Unit)?,
    onSaveFit: (ArtworkFit) -> Unit,
    onDismiss: () -> Unit,
    preview: Boolean,
    settled: Boolean,
    previewFocus: String,
    previewTimeMs: Float?,
    previewCloseMs: Float?,
    previewReduced: Boolean,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current || previewReduced
    val pc = game.system == GameSystem.PC
    val changeLabel = if (pc) "Change front-end" else "Change emulator"
    var focusId by remember { mutableStateOf(previewFocus) }
    var savedFit by remember { mutableStateOf(artworkFit) }
    var previewMode by remember {
        mutableStateOf(
            when (previewFocus) {
                "fit" -> ArtworkFitMode.FIT
                "fill" -> ArtworkFitMode.FILL
                else -> null
            },
        )
    }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var closing by remember { mutableStateOf(previewCloseMs != null) }
    var clock by remember { mutableFloatStateOf(previewTimeMs ?: previewCloseMs ?: if (settled) 2000f else 0f) }
    var pressed by remember { mutableStateOf(false) }
    var pressTick by remember { mutableIntStateOf(0) }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    val itemCoords = remember { mutableStateMapOf<String, LayoutCoordinates>() }
    var bodyCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val requester = remember { FocusRequester() }
    fun rememberItem(id: String, coords: LayoutCoordinates) {
        itemCoords[id] = coords
        val body = bodyCoords
        if (body != null && body.isAttached && coords.isAttached) bounds[id] = body.localBoundingBoxOf(coords)
    }
    LaunchedEffect(bodyCoords, itemCoords.size) {
        val body = bodyCoords ?: return@LaunchedEffect
        itemCoords.forEach { (id, coords) ->
            if (body.isAttached && coords.isAttached) bounds[id] = body.localBoundingBoxOf(coords)
        }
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
            if (closing && clock >= if (reduce) 100f else 220f) break
            if (!closing && clock >= 1600f) break
        }
        if (closing) onDismiss()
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
    LaunchedEffect(savedNote) {
        if (savedNote != null) {
            delay(1800)
            savedNote = null
        }
    }
    LaunchedEffect(pressTick) {
        if (pressTick == 0) return@LaunchedEffect
        pressed = true
        delay(120)
        pressed = false
    }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }

    val left = buildList {
        if (onDetails != null) add(PanelAction("details", "Details", "About, milestones and more", SallyIcons.Details, onClick = onDetails))
        add(PanelAction("pin", "Pin", "Add this game to Home", SallyIcons.Pin, onClick = onPin))
        add(PanelAction("hide", "Hide", "Hide this game from the library", SallyIcons.Hide, onClick = onHide))
        if (onReportCompat != null) add(PanelAction("report", "Report how it ran", "Open a compatibility report", SallyIcons.Report, onClick = onReportCompat))
        if (onRemovePc != null) add(PanelAction("remove", "Remove from Steam / PC", "Remove this manually added PC game", SallyIcons.Remove, danger = true, onClick = onRemovePc))
    }
    val right = buildList {
        add(
            PanelAction(
                "emulator",
                changeLabel,
                if (pc) "Choose a front-end for this game" else "Choose an emulator for this game",
                SallyIcons.Pad,
                value = emulatorLabel,
                onClick = onChangeEmulator,
            ),
        )
        add(PanelAction("emu-info", "Emulator info", "Open Android app info for the emulator", SallyIcons.Info, onClick = onEmulatorInfo))
        if (onOpenFile != null) add(PanelAction("file", "Open file location", "Open the game file in another app", SallyIcons.Folder, onClick = onOpenFile))
        if (onChangeArtwork != null) add(PanelAction("change-art", "Change artwork", "Choose an image from your device", SallyIcons.Image, onClick = onChangeArtwork))
        if (onScrapeArtwork != null) add(PanelAction("scrape", "Scrape artwork", "Download artwork automatically", SallyIcons.Search, onClick = onScrapeArtwork))
        if (onBrowseArtwork != null) add(PanelAction("browse", "Browse artwork", "Pick an image from SteamGridDB", SallyIcons.Grid, onClick = onBrowseArtwork))
        if (onArtworkFit != null) add(PanelAction("zoom", "Zoom and reset", "", SallyIcons.Zoom, value = "${(savedFit.zoom * 100).toInt()}%", onClick = onArtworkFit))
    }
    val leftIds = listOf("play") + left.map { it.id }
    val rightIds = right.filter { it.id != "zoom" }.map { it.id } +
        (if (onArtworkFit != null) listOf("fill", "fit", "zoom") else emptyList())

    fun requestClose() {
        if (closing) return
        if (preview) {
            onDismiss()
            return
        }
        clock = 0f
        closing = true
    }

    fun applyFit(mode: ArtworkFitMode) {
        savedFit = savedFit.copy(mode = mode)
        onSaveFit(savedFit)
        previewMode = null
        savedNote = "Artwork fit saved · ${if (mode == ArtworkFitMode.FIT) "Fit" else "Fill"}"
    }

    fun activate() {
        when (focusId) {
            "play" -> {
                pressTick++
                onPlay()
            }
            "fill" -> applyFit(ArtworkFitMode.FILL)
            "fit" -> applyFit(ArtworkFitMode.FIT)
            else -> (left + right).firstOrNull { it.id == focusId }?.onClick?.invoke()
        }
    }

    fun move(delta: Int) {
        val ids = if (focusId in leftIds) leftIds else rightIds
        val i = ids.indexOf(focusId).coerceAtLeast(0)
        val next = ids[(i + delta).coerceIn(0, ids.lastIndex)]
        if (next == "fill" || next == "fit") {
            focusId = if (savedFit.mode == ArtworkFitMode.FIT) "fit" else "fill"
            previewMode = savedFit.mode
        } else {
            if (focusId == "fill" || focusId == "fit") previewMode = null
            focusId = next
        }
    }

    fun cross(toRight: Boolean) {
        val from = bounds[focusId] ?: return
        val targets = if (toRight) rightIds else leftIds
        val fy = from.center.y
        focusId = targets.minByOrNull { id ->
            val r = bounds[id]
            if (r == null) Float.MAX_VALUE else abs(r.center.y - fy)
        } ?: focusId
        if (focusId == "fill" || focusId == "fit") previewMode = if (focusId == "fit") ArtworkFitMode.FIT else ArtworkFitMode.FILL
        else previewMode = null
    }

    fun jump(section: String) {
        focusId = when (section) {
            "emulator" -> "emulator"
            "artwork" -> if (onChangeArtwork != null) "change-art" else rightIds.first()
            else -> if (onDetails != null) "details" else "play"
        }
        previewMode = null
    }

    val art = boxArt
    val fitFocus = focusId == "fill" || focusId == "fit" || focusId == "zoom"
    val shownMode = previewMode ?: savedFit.mode
    val lastPlayed = playtime?.lastPlayedEpochMs?.takeIf { it > 0L }?.let { agoLabel(it) } ?: "Never played"
    val played = formatPlaytime(playtime?.totalMinutes ?: 0)
    val caption = when {
        art == null && fitFocus -> "No artwork set for this tile yet"
        art == null && focusId !in setOf("change-art", "scrape", "browse") -> "No box art yet · add artwork from the menu"
        fitFocus -> {
            val name = if (shownMode == ArtworkFitMode.FIT) "Fit" else "Fill"
            val state = if (shownMode == savedFit.mode) "Saved" else "Preview — press A to apply"
            "$name · $state"
        }
        focusId == "hide" -> "Hiding keeps the game and its artwork"
        focusId == "change-art" -> "Change artwork · choose an image from your device"
        focusId == "scrape" -> "Scrape artwork · find artwork automatically"
        focusId == "browse" -> "Browse artwork · choose from SteamGridDB"
        else -> "Box art"
    }
    val aLabel = when (focusId) {
        "play" -> "Play"
        "fill", "fit" -> "Apply"
        else -> "Select"
    }
    val section = when (focusId) {
        "emulator", "emu-info", "file" -> "emulator"
        "change-art", "scrape", "browse", "fill", "fit", "zoom" -> "artwork"
        else -> "game"
    }

    val openT = if (closing) 0f else clock
    val closeT = if (closing) clock else 0f
    val scrimA = if (closing) {
        1f - timed(closeT, 0f, if (reduce) 100f else 220f, LinearEasing)
    } else if (reduce) timed(openT, 0f, 100f, LinearEasing) else timed(openT, 0f, 320f, PanelEase)
    val artA = if (closing) {
        1f - timed(closeT, 0f, if (reduce) 100f else 220f, LinearEasing)
    } else if (reduce) timed(openT, 0f, 100f, LinearEasing) else timed(openT, 50f, 320f, PanelEase)
    val panelSlide = if (closing) {
        timed(closeT, 0f, if (reduce) 100f else 220f, if (reduce) LinearEasing else CloseEase)
    } else if (reduce) 1f - timed(openT, 0f, 100f, LinearEasing) else 1f - timed(openT, 0f, 380f, PanelEase)
    val coverPose = if (closing) coverClose(closeT, reduce) else coverEnter(openT, reduce, settled)
    val glowA = if (reduce || settled) 1f else timed(openT, 160f, 700f, CssEase)
    val sheenT = if (reduce || settled) 1f else timed(openT, 380f, 900f, SheenEase)
    var shownCaption by remember { mutableStateOf(caption) }
    val captionA = remember { Animatable(1f) }
    val captionRise = remember { Animatable(0f) }
    LaunchedEffect(caption, reduce, settled) {
        if (caption == shownCaption) return@LaunchedEffect
        if (reduce || settled) {
            shownCaption = caption
            captionA.snapTo(1f)
            captionRise.snapTo(0f)
            return@LaunchedEffect
        }
        captionA.snapTo(0f)
        captionRise.snapTo(5f)
        shownCaption = caption
        launch { captionA.animateTo(1f, tween(260, easing = PanelEase)) }
        captionRise.animateTo(0f, tween(260, easing = PanelEase))
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .focusRequester(requester)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || closing) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionDown -> { move(1); true }
                    Key.DirectionUp -> { move(-1); true }
                    Key.DirectionRight -> {
                        when (focusId) {
                            "fill" -> { focusId = "fit"; previewMode = ArtworkFitMode.FIT }
                            "fit" -> Unit
                            in leftIds -> cross(true)
                        }
                        true
                    }
                    Key.DirectionLeft -> {
                        when (focusId) {
                            "fit" -> { focusId = "fill"; previewMode = ArtworkFitMode.FILL }
                            "fill" -> cross(false)
                            in rightIds -> cross(false)
                        }
                        true
                    }
                    Key.ButtonL2, Key.ButtonR2 -> {
                        val order = listOf("game", "emulator", "artwork")
                        val i = order.indexOf(section)
                        val next = order[(i + if (e.key == Key.ButtonR2) 1 else 2) % 3]
                        jump(next)
                        true
                    }
                    Key.ButtonA, Key.Enter, Key.DirectionCenter -> { activate(); true }
                    Key.ButtonB, Key.Escape, Key.Back -> {
                        if ((focusId == "fill" || focusId == "fit") && previewMode != null && previewMode != savedFit.mode) {
                            previewMode = null
                            focusId = if (savedFit.mode == ArtworkFitMode.FIT) "fit" else "fill"
                        } else requestClose()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val scale = canvasScale()
        fun dp(px: Float) = (px * scale).dp
        Box(
            Modifier
                .fillMaxSize()
                .clickable(onClick = { requestClose() }),
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xB308070B).copy(alpha = 0.70f * scrimA)))
            Box(
                Modifier
                    .width(dp(680f))
                    .fillMaxHeight()
                    .background(PanelBg)
                    .graphicsLayer { alpha = artA },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = dp(48f), end = dp(48f), top = dp(44f)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(game.system.label.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
                    Text(emulatorLabel.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
                }
                CoverStage(
                    art = art,
                    title = game.title,
                    fitFocus = fitFocus,
                    shownMode = shownMode,
                    zoom = savedFit.zoom,
                    pose = coverPose,
                    glowA = glowA,
                    sheenT = sheenT,
                    reduce = reduce,
                    settled = settled && !closing,
                    scale = scale,
                )
                Text(
                    shownCaption,
                    style = kitSans(17f, 400, CaptionColor),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = dp(884f))
                        .graphicsLayer {
                            alpha = captionA.value
                            translationY = captionRise.value * scale
                        },
                )
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = dp(48f), end = dp(48f), bottom = dp(40f))
                        .graphicsLayer {
                            val p = if (reduce || settled) 1f else timed(openT, 230f, 340f, PanelEase)
                            alpha = p
                            translationX = if (reduce) 0f else (1f - p) * 28f * scale
                        }
                        .drawBehind { drawLine(Color.White.copy(alpha = 0.08f), Offset.Zero, Offset(size.width, 0f)) }
                        .padding(top = dp(23f)),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("LAST PLAYED", style = kitMono(13f, 500, PanelMuted, 0.12f))
                        Spacer(Modifier.height(dp(10f)))
                        Text(lastPlayed, style = kitTitle(29f, 600, accent).copy(letterSpacing = canvasSp(-0.4f).spUnit()))
                    }
                    Box(Modifier.width(1.dp).height(dp(52f)).background(PanelLine))
                    Column(Modifier.weight(1f).padding(start = dp(30f))) {
                        Text("PLAYTIME", style = kitMono(13f, 500, PanelMuted, 0.12f))
                        Spacer(Modifier.height(dp(10f)))
                        Text(played, style = kitTitle(29f, 600, accent).copy(letterSpacing = canvasSp(-0.4f).spUnit()))
                    }
                }
            }
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(dp(1240f))
                    .fillMaxHeight()
                    .background(PanelBg)
                    .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1.dp.toPx()) }
                    .graphicsLayer {
                        translationX = panelSlide * size.width
                        alpha = if (reduce) 1f - panelSlide else 1f
                    }
                    .clickable(enabled = false) {},
            ) {
                var shrinkTitle by remember(game.title) { mutableStateOf(false) }
                var titleLines by remember(game.title) { mutableIntStateOf(1) }
                val longTitle = shrinkTitle
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = dp(150f))
                        .padding(start = dp(52f), end = dp(52f), top = dp(8f), bottom = if (titleLines > 2) dp(12f) else 0.dp)
                        .enter(openT, 40f, reduce, settled, scale),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = dp(30f))) {
                        Text(
                            game.title,
                            style = kitTitle(if (longTitle) 38f else 56f, 600, PanelText).copy(
                                letterSpacing = canvasSp(if (longTitle) -0.8f else -1.8f).spUnit(),
                                lineHeight = canvasSp(if (longTitle) 41.8f else 58.8f).spUnit(),
                            ),
                            maxLines = if (longTitle) 6 else 2,
                            overflow = TextOverflow.Clip,
                            onTextLayout = { layout ->
                                titleLines = layout.lineCount
                                if (!shrinkTitle && layout.hasVisualOverflow) shrinkTitle = true
                            },
                        )
                        Spacer(Modifier.height(dp(10f)))
                        Text("${game.system.label} · $emulatorLabel", style = kitSans(21f, 400, PanelMuted))
                    }
                    Text("GAME OPTIONS", style = kitMono(13f, 500, PanelMuted, 0.12f))
                    Spacer(Modifier.width(dp(28f)))
                    Box(
                        Modifier.size(dp(42f)).clickable(onClick = { requestClose() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", style = kitSans(26f, 400, PanelMuted))
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(dp(64f))
                        .padding(horizontal = dp(52f))
                        .enter(openT, 80f, reduce, settled, scale)
                        .drawBehind {
                            drawLine(PanelLine, Offset(0f, 0f), Offset(size.width, 0f))
                            drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
                        },
                ) {
                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dp(38f)),
                    ) {
                        listOf("game" to "Game", "emulator" to if (pc) "Front-end" else "Emulator", "artwork" to "Artwork").forEach { (id, label) ->
                            val on = id == section
                            Text(
                                label,
                                style = kitTitle(21f, 500, if (on) PanelText else PanelMuted),
                                modifier = Modifier
                                    .clickable { jump(id) }
                                    .onGloballyPositioned { bounds["tab-$id"] = it.boundsInParent() }
                                    .padding(horizontal = dp(2f)),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text("LT / RT   SWITCH SECTION", style = kitMono(12f, 500, PanelMuted, 0.08f))
                    }
                    val tab = bounds["tab-$section"]
                    if (tab != null) {
                        var lineX by remember { mutableFloatStateOf(tab.left) }
                        var lineW by remember { mutableFloatStateOf(tab.width) }
                        LaunchedEffect(tab, reduce) {
                            if (reduce || settled) {
                                lineX = tab.left
                                lineW = tab.width
                            } else {
                                val sx = lineX
                                val sw = lineW
                                val start = withFrameNanos { it }
                                while (true) {
                                    val now = withFrameNanos { it }
                                    val u = PanelEase.transform(((now - start) / 1_000_000f / 260f).coerceIn(0f, 1f))
                                    lineX = sx + (tab.left - sx) * u
                                    lineW = sw + (tab.width - sw) * u
                                    if (u >= 1f) break
                                }
                            }
                        }
                        Box(
                            Modifier
                                .offset { IntOffset(lineX.roundToInt(), 0) }
                                .align(Alignment.BottomStart)
                                .width(with(androidx.compose.ui.platform.LocalDensity.current) { lineW.toDp() })
                                .height(dp(3f))
                                .background(accent),
                        )
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = dp(52f), end = dp(52f), top = dp(28f))
                        .onGloballyPositioned { bodyCoords = it },
                ) {
                    val focusRect = bounds[focusId]
                    if (focusRect != null && focusRect.width > 1f && focusId != "play" && !settled) {
                        FocusWash(
                            target = focusRect,
                            segment = focusId == "fill" || focusId == "fit",
                            accent = accent,
                            reduce = reduce,
                            settled = settled,
                        )
                    }
                    Row(Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .width(dp(536f))
                                .fillMaxHeight()
                                .enter(openT, 120f, reduce, settled, scale)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            PlayButton(emulatorLabel, focusId == "play", pressed, pc, reduce) {
                                focusId = "play"
                                pressTick++
                                onPlay()
                            }
                            Spacer(Modifier.height(dp(40f)))
                            SectionTitle("Game")
                            left.forEach { action ->
                                PanelRow(
                                    action = action,
                                    focused = focusId == action.id,
                                    tall = onRemovePc == null,
                                    pc = onRemovePc != null,
                                    onBounds = { rememberItem(action.id, it) },
                                ) {
                                    focusId = action.id
                                    action.onClick()
                                }
                            }
                        }
                        Box(Modifier.width(dp(64f)).fillMaxHeight()) {
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = dp(4f), bottom = dp(18f))
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(PanelLine),
                            )
                        }
                        Column(
                            Modifier
                                .width(dp(536f))
                                .fillMaxHeight()
                                .enter(openT, 165f, reduce, settled, scale)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            SectionTitle(if (pc) "Front-end" else "Emulator")
                            right.filter { it.id in setOf("emulator", "emu-info", "file") }.forEach { action ->
                                PanelRow(action, focusId == action.id, tall = false, pc = false, onBounds = { rememberItem(action.id, it) }) {
                                    focusId = action.id
                                    action.onClick()
                                }
                            }
                            if (onChangeArtwork != null || onScrapeArtwork != null || onBrowseArtwork != null || onArtworkFit != null) {
                                Spacer(Modifier.height(dp(26f)))
                                SectionTitle("Artwork", trailing = if (fitFocus && shownMode != savedFit.mode) "Preview" else null)
                                right.filter { it.id != "zoom" && it.id !in setOf("emulator", "emu-info", "file") }.forEach { action ->
                                    PanelRow(action, focusId == action.id, tall = false, pc = false, onBounds = { rememberItem(action.id, it) }) {
                                        focusId = action.id
                                        action.onClick()
                                    }
                                }
                                if (onArtworkFit != null) {
                                    FitRow(
                                        saved = savedFit.mode,
                                        focusId = focusId,
                                        shown = shownMode,
                                        onBounds = { id, coords -> rememberItem(id, coords) },
                                        onFocus = {
                                            focusId = it
                                            previewMode = if (it == "fit") ArtworkFitMode.FIT else ArtworkFitMode.FILL
                                        },
                                        onPick = { mode -> applyFit(mode) },
                                    )
                                    right.firstOrNull { it.id == "zoom" }?.let { action ->
                                        PanelRow(action, focusId == action.id, tall = false, pc = false, zoom = true, onBounds = { rememberItem(action.id, it) }) {
                                            focusId = action.id
                                            action.onClick()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(dp(80f))
                        .padding(horizontal = dp(52f))
                        .enter(openT, 200f, reduce, settled, scale)
                        .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(dp(30f)),
                ) {
                    PanelHint("A", aLabel)
                    PanelHint("B", "Close")
                    Text("D-PAD   NAVIGATE", style = kitMono(13f, 500, PanelMuted, 0.07f))
                    Spacer(Modifier.weight(1f))
                    if (savedNote != null) Text(savedNote ?: "", style = kitMono(12f, 500, accent, 0.05f))
                }
            }
        }
    }
}

@Composable
private fun CoverStage(
    art: ImageBitmap?,
    title: String,
    fitFocus: Boolean,
    shownMode: ArtworkFitMode,
    zoom: Float,
    pose: CoverPose,
    glowA: Float,
    sheenT: Float,
    reduce: Boolean,
    settled: Boolean,
    scale: Float,
) {
    fun dp(px: Float) = (px * scale).dp
    var morph by remember { mutableFloatStateOf(if (fitFocus) 1f else 0f) }
    LaunchedEffect(fitFocus, reduce, settled) {
        val target = if (fitFocus) 1f else 0f
        if (reduce || settled) {
            morph = target
            return@LaunchedEffect
        }
        val startV = morph
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val u = PanelEase.transform(((now - start) / 1_000_000f / 420f).coerceIn(0f, 1f))
            morph = startV + (target - startV) * u
            if (u >= 1f) break
        }
    }
    val x = 112f + (66f - 112f) * morph
    val y = 100f + (170f - 100f) * morph
    val w = 456f + (548f - 456f) * morph
    val h = 738f + (600f - 738f) * morph
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.Center)
                .size(dp(650f), dp(700f))
                .graphicsLayer { alpha = glowA * if (art == null) 0.15f else 1f }
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x613E5BDC), Color(0x21463CAA), Color.Transparent),
                    ),
                ),
        )
        Box(
            Modifier
                .offset(dp(x), dp(y))
                .size(dp(w), dp(h))
                .graphicsLayer {
                    translationX = pose.x * scale
                    translationY = pose.y * scale
                    rotationZ = pose.rot
                    scaleX = pose.scale
                    scaleY = pose.scale
                    alpha = pose.alpha
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .shadow(dp(28f), RoundedCornerShape(dp(8f)), ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = Color.Black.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(dp(8f)))
                    .background(Color(0xFF17151E))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(dp(8f))),
            ) {
                if (art != null) {
                    var fitAlpha by remember { mutableFloatStateOf(if (fitFocus && shownMode == ArtworkFitMode.FIT) 1f else 0f) }
                    LaunchedEffect(fitFocus, shownMode, reduce, settled) {
                        val target = if (fitFocus && shownMode == ArtworkFitMode.FIT) 1f else 0f
                        if (reduce || settled) {
                            fitAlpha = target
                            return@LaunchedEffect
                        }
                        val startV = fitAlpha
                        val start = withFrameNanos { it }
                        while (true) {
                            val now = withFrameNanos { it }
                            val u = PanelEase.transform(((now - start) / 1_000_000f / 360f).coerceIn(0f, 1f))
                            fitAlpha = startV + (target - startV) * u
                            if (u >= 1f) break
                        }
                    }
                    Image(
                        art,
                        title,
                        Modifier.fillMaxSize().graphicsLayer { alpha = if (fitFocus) 1f - fitAlpha else 1f },
                        contentScale = if (fitFocus) ContentScale.Crop else ContentScale.Fit,
                        alignment = Alignment.Center,
                    )
                    if (fitFocus) {
                        ArtworkImage(
                            bitmap = art,
                            fit = ArtworkFit(ArtworkFitMode.FIT, zoom),
                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fitAlpha },
                        )
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().background(Color(0xFF1C1A23)).padding(dp(30f)),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(SallyIcons.Image, null, tint = LocalAccentColor.current, modifier = Modifier.size(dp(76f)))
                        Spacer(Modifier.height(dp(20f)))
                        Text(title, style = kitTitle(36f, 600, PanelMuted), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (!reduce && sheenT < 1f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationX = (-0.65f + 1.30f * sheenT) * size.width }
                            .background(
                                Brush.linearGradient(
                                    0.43f to Color.Transparent,
                                    0.50f to Color.White.copy(alpha = 0.16f),
                                    0.57f to Color.Transparent,
                                    start = Offset.Zero,
                                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY * 0.27f),
                                ),
                            ),
                    )
                }
            }
            if (art != null) {
                Image(
                    art,
                    null,
                    Modifier
                        .offset(y = dp(h + 10f))
                        .size(dp(w), dp(48f))
                        .graphicsLayer {
                            alpha = if (fitFocus) 0.12f else 0.20f
                            scaleY = -1f
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentScale = if (fitFocus && shownMode == ArtworkFitMode.FIT) ContentScale.Fit else if (fitFocus) ContentScale.Crop else ContentScale.Fit,
                )
            }
        }
    }
}

@Composable
private fun FocusWash(target: Rect, segment: Boolean, accent: Color, reduce: Boolean, settled: Boolean) {
    var x by remember { mutableFloatStateOf(target.left) }
    var y by remember { mutableFloatStateOf(target.top) }
    var w by remember { mutableFloatStateOf(target.width) }
    var h by remember { mutableFloatStateOf(target.height) }
    LaunchedEffect(target, reduce) {
        if (reduce || settled) {
            x = target.left; y = target.top; w = target.width; h = target.height
            return@LaunchedEffect
        }
        val sx = x; val sy = y; val sw = w; val sh = h
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val u = PanelEase.transform(((now - start) / 1_000_000f / 180f).coerceIn(0f, 1f))
            x = sx + (target.left - sx) * u
            y = sy + (target.top - sy) * u
            w = sw + (target.width - sw) * u
            h = sh + (target.height - sh) * u
            if (u >= 1f) break
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .then(
                if (segment) Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(accent.copy(alpha = 0.24f))
                    .drawBehind { drawRect(PanelText, size = Size(size.width, 2.dp.toPx())) }
                else Modifier
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f))))
                    .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) },
            ),
    )
}

@Composable
private fun PlayButton(emulator: String, focused: Boolean, pressed: Boolean, pc: Boolean, reduce: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(if (reduce) 0 else 120, easing = PanelEase),
        label = "playPress",
    )
    Box(Modifier.fillMaxWidth().height(dp(if (pc) 70f else 76f))) {
        Row(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .drawBehind {
                    if (focused) {
                        val gap = 4f * scale * density
                        val stroke = 2f * scale * density
                        drawRoundRect(
                            color = PanelText,
                            topLeft = Offset(-gap - stroke / 2f, -gap - stroke / 2f),
                            size = Size(size.width + 2f * gap + stroke, size.height + 2f * gap + stroke),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * scale * density),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                        )
                    }
                }
                .clip(RoundedCornerShape(dp(6f)))
                .background(accent)
                .clickable(onClick = onClick)
                .padding(horizontal = dp(24f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(SallyIcons.Play, null, tint = accent.readableOn(), modifier = Modifier.size(dp(23f)))
            Spacer(Modifier.width(dp(16f)))
            Text("Play", style = kitTitle(26f, 600, accent.readableOn()))
            Spacer(Modifier.weight(1f))
            Text(emulator.uppercase(), style = kitMono(16f, 500, accent.readableOn().copy(alpha = 0.78f), 0f))
        }
    }
}

@Composable
private fun SectionTitle(label: String, trailing: String? = null) {
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    Row(
        Modifier.fillMaxWidth().height(dp(48f)).padding(start = dp(18f), end = dp(18f), bottom = dp(14f)),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.12f))
        if (trailing != null) Text(trailing.uppercase(), style = kitMono(13f, 500, LocalAccentColor.current, 0.04f))
    }
}

@Composable
private fun PanelRow(
    action: PanelAction,
    focused: Boolean,
    tall: Boolean,
    pc: Boolean,
    zoom: Boolean = false,
    onBounds: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    val height = when {
        zoom -> 62f
        tall -> 128f
        pc -> 104f
        else -> 76f
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(dp(height))
            .onGloballyPositioned { onBounds(it) }
            .then(
                if (focused) Modifier
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f))))
                    .drawBehind {
                        drawRect(accent, size = Size(3.dp.toPx(), size.height))
                        drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
                    }
                else Modifier.drawBehind { drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height)) },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = dp(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dp(if (tall) 18f else 16f)),
    ) {
        Icon(action.icon, null, tint = accent, modifier = Modifier.size(dp(25f)))
        Column(Modifier.weight(1f)) {
            Text(
                action.title,
                style = kitTitle(if (zoom) 19f else if (tall) 23f else 21f, 500, if (action.danger) accent else PanelText).copy(
                    letterSpacing = canvasSp(-0.25f).spUnit(),
                ),
                maxLines = 1,
            )
            if (action.desc.isNotEmpty()) {
                Spacer(Modifier.height(dp(if (tall) 5f else 3f)))
                Text(action.desc, style = kitSans(if (tall) 16f else 15f, 400, PanelMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (action.value != null) Text(action.value, style = kitSans(18f, 500, accent), maxLines = 1)
        Icon(
            SallyIcons.Chev,
            null,
            tint = if (focused) PanelText else ChevIdle,
            modifier = Modifier.size(dp(17f)).offset(x = if (focused) dp(4f) else 0.dp),
        )
    }
}

@Composable
private fun FitRow(
    saved: ArtworkFitMode,
    focusId: String,
    shown: ArtworkFitMode,
    onBounds: (String, LayoutCoordinates) -> Unit,
    onFocus: (String) -> Unit,
    onPick: (ArtworkFitMode) -> Unit,
) {
    val accent = LocalAccentColor.current
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    val desc = if (shown == ArtworkFitMode.FIT) "Shows the whole picture" else "Crops to fill the tile"
    Row(
        Modifier
            .fillMaxWidth()
            .height(dp(84f))
            .drawBehind { drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height)) }
            .padding(horizontal = dp(18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SallyIcons.Fit, null, tint = accent, modifier = Modifier.size(dp(25f)))
        Spacer(Modifier.width(dp(16f)))
        Column(Modifier.weight(1f)) {
            Text("Artwork fit", style = kitTitle(21f, 500, PanelText).copy(letterSpacing = canvasSp(-0.25f).spUnit()))
            Spacer(Modifier.height(dp(3f)))
            Text(desc, style = kitSans(15f, 400, PanelMuted), maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(dp(12f))) {
            listOf("fill" to ArtworkFitMode.FILL, "fit" to ArtworkFitMode.FIT).forEach { (id, mode) ->
                val selected = saved == mode
                val focused = focusId == id
                Box(
                    Modifier
                        .onGloballyPositioned { onBounds(id, it) }
                        .then(
                            if (focused) Modifier
                                .clip(RoundedCornerShape(dp(3f)))
                                .background(accent.copy(alpha = 0.24f))
                                .drawBehind { drawRect(PanelText, size = Size(size.width, 2.dp.toPx())) }
                            else Modifier,
                        )
                        .clickable { onFocus(id); onPick(mode) }
                        .padding(start = dp(10f), end = dp(10f), top = dp(10f), bottom = dp(12f)),
                ) {
                    Text(
                        if (mode == ArtworkFitMode.FILL) "Fill" else "Fit",
                        style = kitTitle(21f, 500, if (selected) accent else if (focused) PanelText else PanelMuted),
                        maxLines = 1,
                    )
                    if (selected) {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .width(dp(if (mode == ArtworkFitMode.FILL) 28f else 22f))
                                .height(dp(3f))
                                .offset(y = dp(12f))
                                .background(accent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelHint(key: String, label: String) {
    val scale = canvasScale()
    fun dp(px: Float) = (px * scale).dp
    val color = xboxHintColor(key) ?: LocalAccentColor.current // Jan 1 item 4: B was coral accent, now red
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dp(11f))) {
        Box(
            Modifier.size(dp(31f)).border(dp(1.5f), color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, style = kitTitle(15f, 600, color))
        }
        Text(label.uppercase(), style = kitMono(13f, 500, PanelMuted, 0.07f))
    }
}

private fun Modifier.enter(t: Float, delay: Float, reduce: Boolean, settled: Boolean, scale: Float): Modifier {
    val p = if (reduce || settled) 1f else timed(t, delay, 340f, PanelEase)
    return graphicsLayer {
        alpha = if (reduce) timed(t, 0f, 100f, LinearEasing).let { if (settled) 1f else it } else p
        translationX = if (reduce) 0f else (1f - p) * 28f * scale
    }
}

private fun timed(t: Float, delay: Float, duration: Float, easing: Easing): Float {
    if (t <= delay) return 0f
    val raw = ((t - delay) / duration).coerceIn(0f, 1f)
    return easing.transform(raw)
}

private fun coverEnter(t: Float, reduce: Boolean, settled: Boolean): CoverPose {
    if (settled) return CoverPose(0f, 0f, 0f, 1f, 1f)
    if (reduce) return CoverPose(0f, 0f, 0f, 1f, timed(t, 0f, 100f, LinearEasing))
    if (t < 100f) return CoverPose(90f, 24f, 3.5f, 0.94f, 0f)
    val p = ((t - 100f) / 520f).coerceIn(0f, 1f)
    fun lerp(a: Float, b: Float, u: Float) = a + (b - a) * u
    return if (p <= 0.65f) {
        val u = PanelEase.transform(p / 0.65f)
        CoverPose(lerp(90f, -5f, u), lerp(24f, -3f, u), lerp(3.5f, -0.35f, u), lerp(0.94f, 1.008f, u), u)
    } else {
        val u = PanelEase.transform((p - 0.65f) / 0.35f)
        CoverPose(lerp(-5f, 0f, u), lerp(-3f, 0f, u), lerp(-0.35f, 0f, u), lerp(1.008f, 1f, u), 1f)
    }
}

private fun coverClose(t: Float, reduce: Boolean): CoverPose {
    if (reduce) return CoverPose(0f, 0f, 0f, 1f, 1f - timed(t, 0f, 100f, LinearEasing))
    val u = CloseEase.transform((t / 220f).coerceIn(0f, 1f))
    return CoverPose(50f * u, 10f * u, 2f * u, 1f - 0.03f * u, 1f - u)
}

private fun agoLabel(epochMs: Long): String {
    val days = (System.currentTimeMillis() - epochMs) / 86_400_000L
    return when {
        days <= 0L -> "Today"
        days == 1L -> "Yesterday"
        days == 2L -> "2 days ago"
        else -> "$days days ago"
    }
}

private fun Float.spUnit() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

private object SallyIcons {
    private fun stroke(name: String, vararg paths: String, fill: String? = null): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        if (fill != null) b.addPath(pathData = addPathNodes(fill), fill = SolidColor(Color.White))
        return b.build()
    }

    val Play = stroke("play", fill = "M7 4.5v15l13-7.5z")
    val Details = stroke("details", "M12 11v6", "M12 7.5v.1", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0")
    val Pin = stroke("pin", "M12 5v14", "M5 12h14")
    val Hide = stroke("hide", "M20 15.5A8.5 8.5 0 0 1 8.5 4 8.5 8.5 0 1 0 20 15.5Z")
    val Report = stroke("report", "M5 21V4", "M5 5c5-4 9 4 14 0v10c-5 4-9-4-14 0")
    val Remove = stroke("remove", "M5 12h14")
    val Pad = stroke("pad", "M7 7h10c3 0 4 3 5 8 .6 4-2 5-4 2l-2-3h-8l-2 3c-2 3-4.6 2-4-2 1-5 2-8 5-8Z", "M7 9v5", "M4.5 11.5h5", "M16 10h.1", "M18 13h.1")
    val Info = stroke("info", "M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M12 11v6", "M12 7v.1")
    val Folder = stroke("folder", "M3 6a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z")
    val Image = stroke("image", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M7 8.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0", "M3 17l6-6 4 4 3-3 5 5")
    val Search = stroke("search", "M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0", "M16 16l5 5")
    val Grid = stroke("grid", "M4 3h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M15 3h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M4 14h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z", "M15 14h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z")
    val Fit = stroke("fit", "M8 3H3v5", "M16 3h5v5", "M3 16v5h5", "M21 16v5h-5")
    val Zoom = stroke("zoom", "M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0", "M16 16l5 5", "M10.5 7.5v6", "M7.5 10.5h6")
    val Chev = stroke("chev", "M9 5l7 7-7 7")
}
