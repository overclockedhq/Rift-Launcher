package com.overclocked.launcher.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HqCompat
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Sally Game Details tokens (spec Jan 1 2027). Accent follows the
// user's accent setting (LocalAccentColor, default #E05C5C family).
private val SallyEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val SallyBg = Color(0xFF121116)
private val SallyText = Color(0xFFF2F1F5)
private val SallyMuted = Color(0xFF8F8D99)
private val SallyLine = Color.White.copy(alpha = 0.08f)
private val SallyCaption = Color(0xFFC5C3CD)
private val SallyDot = Color(0xFF75C99A)
private val SallyChevIdle = Color(0xFF696771)

/**
 * Paparazzi / inspection freeze for Game Details. [timeMs] seeks
 * the 280 ms enter. [tabAnimMs] seeks a tab change from [fromTab].
 * [closeMs] seeks the 280 ms exit.
 */
data class GameDetailPreview(
    val settled: Boolean = true,
    val tab: Int = 0,
    val focus: String = "play",
    val timeMs: Float? = null,
    val closeMs: Float? = null,
    val fromTab: Int? = null,
    val tabAnimMs: Float? = null,
    val boxArt: ImageBitmap? = null,
    val summary: HqCompat.Summary? = null,
)

/**
 * Sally Game Details (Jan 1 2027 spec + prototype), opened from
 * Game Options -> Details (and the existing pinned-home /
 * Cover Flow routes). Reuses the Options layout: 680px left art
 * panel (stationary on entry), 1240px right panel crossfading
 * +12px over 280ms, stable OCHQ header summary across
 * About / Compatibility / Media tabs (LT/RT, 3px sliding
 * underline 260ms, tab content 240ms fade+12px slide, focus
 * wash 180ms — all cubic-bezier(.2,.8,.2,1); reduced motion =
 * 100ms opacity only). Play is the only filled action; Edit
 * metadata / Open manual are underlined text.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun GameDetailScreen(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    artworkPath: String? = null,
    heroArtworkPath: String? = null,
    artworkFit: ArtworkFit = ArtworkFit.DEFAULT,
    onPlay: () -> Unit,
    onFetchMetadata: () -> Unit = {},
    onSaveMetadata: (GameMetadata) -> Unit = {},
    onReportCompat: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    preview: GameDetailPreview? = null,
) {
    if (com.overclocked.launcher.ui.theme.themeBaseId() == "cyber") {
        CyberGameDetailScreen(
            game = game,
            metadata = metadata,
            emulatorLabel = emulatorLabel,
            playtime = playtime,
            artworkPath = artworkPath,
            heroArtworkPath = heroArtworkPath,
            onPlay = onPlay,
            onFetchMetadata = onFetchMetadata,
            onSaveMetadata = onSaveMetadata,
            onDismiss = onDismiss,
        )
        return
    }
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val reduce = LocalReduceEffects.current
    val inspection = LocalInspectionMode.current
    val previewing = preview != null || inspection
    val loadedArt = rememberArtworkBitmap(context, artworkPath, maxDim = 768)
    val heroArt = rememberArtworkBitmap(context, heroArtworkPath, maxDim = 1024)
    // Cover uses box art only. Hero is a fallback for the Media thumbnail.
    val art = preview?.boxArt ?: loadedArt
    val displayArt = art
    val mediaArt = art ?: heroArt
    val liveSummary = rememberHqSummary(game)
    val summary = preview?.summary ?: liveSummary
    var editOpen by remember { mutableStateOf(false) }
    var tab by remember(game.id, preview?.tab) { mutableIntStateOf(preview?.tab ?: 0) }
    var tabDir by remember { mutableIntStateOf(1) }
    var focusId by remember(game.id, preview?.focus) { mutableStateOf(preview?.focus ?: "play") }
    // HQ panel overlay: "settings" | "reports" | null. Top-right
    // Settings / View reports open this panel (Chris Jan 1: the old
    // wiring only toggled a below-the-fold expansion / switched to
    // the already-open Compatibility tab, so it looked like a bounce).
    var hqPanel by remember(game.id) { mutableStateOf<String?>(null) }
    val panelScrollState = rememberScrollState()
    val panelScope = androidx.compose.runtime.rememberCoroutineScope()
    var entered by remember(game.id) {
        mutableStateOf(preview != null && preview.timeMs == null && preview.closeMs == null)
    }
    var closing by remember(game.id) { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    val rootFocus = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    var raResult by remember { mutableStateOf<RetroAchievements.ResolveResult?>(null) }
    LaunchedEffect(game.id, previewing) {
        if (previewing) {
            raResult = RetroAchievements.ResolveResult.NotSupportedSystem
            return@LaunchedEffect
        }
        raResult = RetroAchievements.ResolveResult.Loading
        raResult = RetroAchievements.resolveGame(context, game)
    }
    LaunchedEffect(game.id, previewing) {
        if (previewing) return@LaunchedEffect
        runCatching { rootFocus.requestFocus() }
        entered = true
    }
    LaunchedEffect(closing) {
        if (closing) {
            delay(if (reduce) 100L else 280L)
            onDismiss()
        }
    }
    LaunchedEffect(tab) { scrollState.scrollTo(0) }
    LaunchedEffect(hqPanel) { if (hqPanel != null) panelScrollState.scrollTo(0) }

    fun requestClose() { if (!closing) closing = true }
    fun switchTab(next: Int) {
        val n = ((next % 3) + 3) % 3
        if (n == tab) return
        tabDir = if (n > tab || (tab == 2 && n == 0)) 1 else -1
        tab = n
        focusId = when (n) {
            1 -> "report"
            2 -> if (metadata?.videoUrl != null) "video" else "play"
            else -> "play"
        }
    }
    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    val videoUrl = metadata?.videoUrl
    fun activate(id: String = focusId) {
        when (id) {
            "play" -> { pressed = true; onPlay() }
            "edit" -> editOpen = true
            "manual" -> metadata?.manualUrl?.let { openUrl(it) }
            "settings-top", "settings-row" -> hqPanel = "settings"
            "view-reports" -> hqPanel = "reports"
            "report" -> onReportCompat?.invoke()
                ?: openUrl(HqCompat.COMPAT_PAGE + "?q=" + Uri.encode(game.title))
            "view-hq" -> openUrl(
                HqCompat.COMPAT_PAGE + "?q=" + Uri.encode(summary?.game ?: game.title)
            )
            "video", "watch" -> videoUrl?.let { openUrl(it) }
            "fetch" -> onFetchMetadata()
        }
    }
    val focusOrder = buildList {
        if (summary != null) { add("settings-top"); add("view-reports") }
        add("play"); add("edit")
        if (metadata?.manualUrl != null) add("manual")
        when (tab) {
            0 -> if (metadata?.description == null && metadata?.hasAnything != true) add("fetch")
            1 -> { add("report"); add("settings-row") }
            2 -> if (videoUrl != null) { add("video"); add("watch") }
        }
    }
    fun move(delta: Int) {
        val i = focusOrder.indexOf(focusId).let { if (it < 0) 0 else it }
        focusId = focusOrder[((i + delta) % focusOrder.size + focusOrder.size) % focusOrder.size]
    }

    val detailsBody: @Composable () -> Unit = {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        // Status-bar bounce fix (Chris Jan 1 video): Dialog is its
        // own window — MainActivity immersive does not apply to it.
        // Hide system bars on THIS window once (DisposableEffect,
        // not SideEffect: re-running setLayout/decorFits on every
        // recomposition — e.g. LT/RT tab switch — relayouts insets
        // and bounces the screen). Transient-by-swipe matches
        // MainActivity.applyImmersive / Control Center handle.
        if (!previewing) androidx.compose.runtime.DisposableEffect(dialogView) {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT
                )
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF121116.toInt()))
                window.setDimAmount(0f)
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                val controller = androidx.core.view.WindowCompat
                    .getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat
                        .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
            onDispose { }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(SallyBg)
                .focusRequester(rootFocus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown || closing || editOpen) {
                        return@onPreviewKeyEvent false
                    }
                    if (hqPanel != null) {
                        when (e.key) {
                            Key.ButtonB, Key.Escape, Key.Back -> { hqPanel = null; true }
                            Key.ButtonA, Key.Enter, Key.DirectionCenter -> {
                                activate("view-hq"); true
                            }
                            Key.DirectionDown -> {
                                panelScope.launch { panelScrollState.animateScrollBy(320f) }
                                true
                            }
                            Key.DirectionUp -> {
                                panelScope.launch { panelScrollState.animateScrollBy(-320f) }
                                true
                            }
                            else -> true // swallow: panel is modal over Details
                        }
                    } else when (e.key) {
                        Key.DirectionDown -> { move(1); true }
                        Key.DirectionUp -> { move(-1); true }
                        Key.DirectionRight -> { move(1); true }
                        Key.DirectionLeft -> { move(-1); true }
                        // LT/RT (triggers), matching Options.
                        Key.ButtonL2 -> { switchTab(tab - 1); true }
                        Key.ButtonR2 -> { switchTab(tab + 1); true }
                        Key.ButtonA, Key.Enter, Key.DirectionCenter -> { activate(); true }
                        Key.ButtonB, Key.Escape, Key.Back -> { requestClose(); true }
                        else -> false
                    }
                }
        ) {
            val scale = canvasScale()
            fun dp(px: Float) = (px * scale).dp
            // Entry/exit: right side only; art panel stationary.
            val enterAnim by animateFloatAsState(
                targetValue = if (entered && !closing) 1f else 0f,
                animationSpec = tween(if (reduce) 100 else 280, easing = SallyEase),
                label = "detailsEnter",
            )
            val enterA = when {
                preview?.closeMs != null -> {
                    val u = ((preview?.closeMs ?: 0f) / if (reduce) 100f else 280f).coerceIn(0f, 1f)
                    1f - if (reduce) u else SallyEase.transform(u)
                }
                preview?.timeMs != null -> {
                    val u = ((preview?.timeMs ?: 0f) / if (reduce) 100f else 280f).coerceIn(0f, 1f)
                    if (reduce) u else SallyEase.transform(u)
                }
                else -> enterAnim
            }
            Row(Modifier.fillMaxSize()) {
                // ---- 680px art panel (Options layout, stationary) ----
                Box(Modifier.width(dp(680f)).fillMaxHeight().background(SallyBg)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = dp(48f), end = dp(48f), top = dp(44f)),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(game.system.label.uppercase(), style = kitMono(13f, 500, SallyMuted, 0.12f))
                        Text(emulatorLabel.uppercase(), style = kitMono(13f, 500, SallyMuted, 0.12f))
                    }
                    // Cover: uncropped box art at its natural aspect.
                    // Xbox 360 mockup uses 508x716 at top 112 so the
                    // full case, including the green banner, stays visible.
                    val wide = game.system == GameSystem.XBOX360
                    val maxW = if (wide) 508f else 456f
                    val maxH = if (wide) 716f else 738f
                    val coverTop = if (wide) 112f else 100f
                    val aspect = if (displayArt != null && displayArt.height > 0) {
                        displayArt.width.toFloat() / displayArt.height.toFloat()
                    } else maxW / maxH
                    var cw = maxW
                    var ch = cw / aspect
                    if (ch > maxH) {
                        ch = maxH
                        cw = ch * aspect
                    }
                    val cx = (680f - cw) / 2f
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .size(dp(650f), dp(700f))
                            .graphicsLayer { alpha = if (displayArt == null) 0.15f else 1f }
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0x613E5BDC), Color(0x21463CAA), Color.Transparent),
                                ),
                            ),
                    )
                    Box(
                        Modifier.offset(dp(cx), dp(coverTop)).size(dp(cw), dp(ch))
                            .shadow(dp(28f), RoundedCornerShape(dp(8f)),
                                ambientColor = Color.Black.copy(alpha = 0.55f),
                                spotColor = Color.Black.copy(alpha = 0.55f))
                            .clip(RoundedCornerShape(dp(8f)))
                            .background(Color(0xFF17151E))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(dp(8f)))
                    ) {
                        if (displayArt != null) {
                            Image(
                                bitmap = displayArt,
                                contentDescription = game.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    if (artworkFit.zoom != 1f) {
                                        scaleX = artworkFit.zoom
                                        scaleY = artworkFit.zoom
                                    }
                                },
                            )
                        } else {
                            Column(
                                Modifier.fillMaxSize().background(Color(0xFF1C1A23)).padding(dp(30f)),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(gamesPlainText(game.title), style = kitTitle(36f, 600, SallyMuted),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (displayArt != null) {
                        Box(
                            Modifier
                                .offset(dp(cx), dp(coverTop + ch + 10f))
                                .size(dp(cw), dp(48f))
                                .clipToBounds(),
                        ) {
                            Image(
                                displayArt, null,
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .requiredSize(dp(cw), dp(ch))
                                    .graphicsLayer {
                                        alpha = 0.20f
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
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                    Text(
                        "Box art", style = kitSans(17f, 400, SallyCaption),
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = dp(884f)),
                    )
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .padding(start = dp(48f), end = dp(48f), bottom = dp(40f))
                            .drawBehind {
                                drawLine(SallyLine, Offset.Zero, Offset(size.width, 0f))
                            }
                            .padding(top = dp(23f)),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("LAST PLAYED", style = kitMono(13f, 500, SallyMuted, 0.12f))
                            Spacer(Modifier.height(dp(10f)))
                            Text(
                                playtime?.lastPlayedEpochMs?.takeIf { it > 0L }
                                    ?.let { sallyAgoLabel(it) } ?: "Never played",
                                style = kitTitle(29f, 600, accent),
                            )
                        }
                        Box(Modifier.width(1.dp).height(dp(52f)).background(SallyLine))
                        Column(Modifier.weight(1f).padding(start = dp(30f))) {
                            Text("PLAYTIME", style = kitMono(13f, 500, SallyMuted, 0.12f))
                            Spacer(Modifier.height(dp(10f)))
                            Text(
                                formatPlaytime(playtime?.totalMinutes ?: 0),
                                style = kitTitle(29f, 600, accent),
                            )
                        }
                    }
                }

                // ---- 1240px right panel ----
                Column(
                    Modifier.weight(1f).fillMaxHeight().background(SallyBg)
                        .drawBehind {
                            drawLine(SallyLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                        }
                        .graphicsLayer {
                            alpha = enterA
                            translationX = if (reduce) 0f else (1f - enterA) * 12f * scale
                        }
                ) {
                    // Header (stable across tabs)
                    Row(
                        Modifier.fillMaxWidth().padding(start = dp(52f), end = dp(52f), top = dp(40f), bottom = dp(24f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = dp(30f))) {
                            Text(
                                game.title,
                                style = kitTitle(56f, 600, SallyText),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(dp(10f)))
                            Text(
                                if (game.id.startsWith("app:")) "Android app"
                                else "${game.system.label} · via $emulatorLabel",
                                style = kitSans(21f, 400, SallyMuted),
                            )
                            Switch2Tag(game, modifier = Modifier.padding(top = dp(6f)))
                        }
                        Column(
                            Modifier.drawBehind {
                                drawLine(SallyLine, Offset.Zero, Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                            }.padding(start = dp(32f)),
                            verticalArrangement = Arrangement.spacedBy(dp(12f)),
                        ) {
                            if (summary != null) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(dp(12f))) {
                                    Box(
                                        Modifier.size(dp(10f))
                                            .background(hqRatingColor(summary.rating), CircleShape)
                                    )
                                    Text(summary.rating.label, style = kitTitle(23f, 500, SallyText))
                                    Text(
                                        "${summary.reportCount} report" +
                                            if (summary.reportCount != 1) "s" else "",
                                        style = kitSans(18f, 400, SallyMuted),
                                    )
                                    if (summary.emulator.isNotBlank()) {
                                        Text("·", style = kitSans(18f, 400, SallyMuted))
                                        Text(summary.emulator, style = kitSans(18f, 400, SallyMuted))
                                    }
                                    if (summary.fps.isNotBlank()) {
                                        Text("·", style = kitSans(18f, 400, SallyMuted))
                                        Text("${summary.fps} fps", style = kitSans(18f, 500, accent))
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(dp(24f))) {
                                    Text("Source: Overclocked HQ",
                                        style = kitMono(12f, 400, SallyMuted, 0.04f))
                                    SallyLink("Settings", focusId == "settings-top", accent, scale,
                                        onBounds = { bounds["settings-top"] = it }) {
                                        focusId = "settings-top"; activate("settings-top")
                                    }
                                    SallyLink("View reports", focusId == "view-reports", accent, scale,
                                        onBounds = { bounds["view-reports"] = it }) {
                                        focusId = "view-reports"; activate("view-reports")
                                    }
                                }
                            } else {
                                Text("No Overclocked HQ reports yet",
                                    style = kitSans(18f, 400, SallyMuted))
                                Text("Source: Overclocked HQ",
                                    style = kitMono(12f, 400, SallyMuted, 0.04f))
                            }
                        }
                    }
                    // Tabs
                    Box(
                        Modifier.fillMaxWidth().height(dp(64f)).padding(horizontal = dp(52f))
                            .drawBehind {
                                drawLine(SallyLine, Offset(0f, 0f), Offset(size.width, 0f))
                                drawLine(SallyLine, Offset(0f, size.height), Offset(size.width, size.height))
                            }
                    ) {
                        Row(
                            Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(dp(38f)),
                        ) {
                            listOf("About", "Compatibility", "Media").forEachIndexed { i, label ->
                                Text(
                                    label,
                                    style = kitTitle(21f, 500, if (i == tab) SallyText else SallyMuted),
                                    modifier = Modifier
                                        .clickable { switchTab(i) }
                                        .onGloballyPositioned { bounds["tab-$i"] = it.boundsInParent() }
                                        .padding(horizontal = dp(2f)),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text("LT / RT   SWITCH SECTION",
                                style = kitMono(12f, 500, SallyMuted, 0.08f))
                        }
                        val tabRect = bounds["tab-$tab"]
                        if (tabRect != null) {
                            var lineX by remember { mutableFloatStateOf(tabRect.left) }
                            var lineW by remember { mutableFloatStateOf(tabRect.width) }
                            LaunchedEffect(tabRect, reduce, preview?.tabAnimMs, preview?.fromTab) {
                                val seek = preview?.tabAnimMs
                                val from = preview?.fromTab?.let { bounds["tab-$it"] }
                                if (seek != null && from != null) {
                                    val u = if (reduce) (seek / 100f).coerceIn(0f, 1f)
                                    else SallyEase.transform((seek / 260f).coerceIn(0f, 1f))
                                    lineX = from.left + (tabRect.left - from.left) * u
                                    lineW = from.width + (tabRect.width - from.width) * u
                                } else if (reduce || preview?.settled == true) {
                                    lineX = tabRect.left; lineW = tabRect.width
                                } else {
                                    val sx = lineX; val sw = lineW
                                    val start = withFrameNanos { it }
                                    while (true) {
                                        val now = withFrameNanos { it }
                                        val u = SallyEase.transform(
                                            ((now - start) / 1_000_000f / 260f).coerceIn(0f, 1f)
                                        )
                                        lineX = sx + (tabRect.left - sx) * u
                                        lineW = sw + (tabRect.width - sw) * u
                                        if (u >= 1f) break
                                    }
                                }
                            }
                            Box(
                                Modifier.offset { IntOffset(lineX.roundToInt(), 0) }
                                    .align(Alignment.BottomStart)
                                    .width(with(LocalDensity.current) { lineW.toDp() })
                                    .height(dp(3f)).background(accent)
                            )
                        }
                    }
                    // Body
                    Box(
                        Modifier.weight(1f).fillMaxWidth()
                            .padding(start = dp(52f), end = dp(52f), top = dp(28f))
                    ) {
                        // Focused Compatibility rows draw their own wash so the
                        // highlight stays aligned with the row in Paparazzi and on device.
                        Column(Modifier.fillMaxSize()) {
                            // Actions: Play only filled; Edit/manual underlined.
                            Row(
                                Modifier.fillMaxWidth().height(dp(76f)),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val pressScale by animateFloatAsState(
                                    targetValue = if (pressed) 0.985f else 1f,
                                    animationSpec = tween(if (reduce) 0 else 120, easing = SallyEase),
                                    label = "playPress",
                                )
                                LaunchedEffect(pressed) {
                                    if (pressed) { delay(120); pressed = false }
                                }
                                Row(
                                    Modifier.width(dp(536f)).fillMaxHeight()
                                        .onGloballyPositioned { bounds["play"] = it.boundsInParent() }
                                        .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                                        .drawBehind {
                                            if (focusId == "play") {
                                                val gap = 4f * scale * density
                                                val stroke = 2f * scale * density
                                                drawRoundRect(
                                                    color = SallyText,
                                                    topLeft = Offset(-gap - stroke / 2f, -gap - stroke / 2f),
                                                    size = Size(size.width + 2f * gap + stroke, size.height + 2f * gap + stroke),
                                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * scale * density),
                                                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                                                )
                                            }
                                        }
                                        .clip(RoundedCornerShape(dp(6f)))
                                        .background(accent)
                                        .clickable { focusId = "play"; activate("play") }
                                        .padding(horizontal = dp(24f)),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(SallyDetailIcons.Play, null, tint = accent.readableOn(), modifier = Modifier.size(dp(23f)))
                                    Spacer(Modifier.width(dp(16f)))
                                    Text("Play", style = kitTitle(26f, 600, accent.readableOn()))
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        emulatorLabel.uppercase(),
                                        style = kitMono(16f, 500, accent.readableOn().copy(alpha = 0.78f), 0.04f),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(dp(36f)),
                                    modifier = Modifier.padding(end = dp(18f))) {
                                    SallyLink("Edit metadata", focusId == "edit", SallyText, scale,
                                        big = true, onBounds = { bounds["edit"] = it }) {
                                        focusId = "edit"; activate("edit")
                                    }
                                    if (metadata?.manualUrl != null) {
                                        SallyLink("Open manual", focusId == "manual", SallyText, scale,
                                            big = true, onBounds = { bounds["manual"] = it }) {
                                            focusId = "manual"; activate("manual")
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(dp(34f)))
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    if (reduce) {
                                        fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                                    } else {
                                        (fadeIn(tween(240, easing = SallyEase)) +
                                            slideInHorizontally(tween(240, easing = SallyEase)) {
                                                tabDir * (12f * scale).roundToInt()
                                            }) togetherWith fadeOut(tween(240, easing = SallyEase))
                                    }
                                },
                                label = "detailsTab",
                                modifier = Modifier.weight(1f).then(
                                    preview?.tabAnimMs?.let { seek ->
                                        val u = if (reduce) (seek / 100f).coerceIn(0f, 1f)
                                        else SallyEase.transform((seek / 240f).coerceIn(0f, 1f))
                                        Modifier.graphicsLayer {
                                            alpha = u
                                            translationX = if (reduce) 0f else (1f - u) * tabDir * 12f * scale
                                        }
                                    } ?: Modifier
                                ),
                            ) { currentTab ->
                                Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
                                    when (currentTab) {
                                        0 -> SallyAbout(
                                            game, metadata, emulatorLabel, accent, scale,
                                            focusId, bounds,
                                            onFetch = { focusId = "fetch"; activate("fetch") },
                                            raResult = raResult,
                                        )
                                        1 -> SallyCompatibility(
                                            summary, accent, scale, focusId, bounds,
                                            onReport = { focusId = "report"; activate("report") },
                                            onSettings = { focusId = "settings-row"; activate("settings-row") },
                                        )
                                        else -> SallyMedia(
                                            game, metadata, emulatorLabel, mediaArt,
                                            accent, scale, focusId, bounds, reduce,
                                            onVideo = { focusId = "video"; activate("video") },
                                            onWatch = { focusId = "watch"; activate("watch") },
                                        )
                                    }
                                    Spacer(Modifier.height(dp(28f)))
                                }
                            }
                        }
                    }
                    // Footer hints: A green / B red (Xbox), D-pad.
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(start = dp(52f), end = dp(52f), top = dp(14f), bottom = dp(22f))
                            .drawBehind { drawLine(SallyLine, Offset.Zero, Offset(size.width, 0f)) }
                            .padding(top = dp(14f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dp(28f)),
                    ) {
                        SallyHint("A", if (focusId == "play") "Play" else "Select", SallyDot, scale)
                        SallyHint("B", "Close", accent, scale)
                        Text("D-PAD   NAVIGATE", style = kitMono(13f, 500, SallyMuted, 0.07f))
                    }
                }
            }
            // HQ settings / reports panel: modal overlay over Details.
            val panel = hqPanel
            if (panel != null) {
                SallyHqPanel(
                    mode = panel,
                    game = game,
                    summary = summary,
                    accent = accent,
                    scale = scale,
                    scrollState = panelScrollState,
                    onOpenHq = { activate("view-hq") },
                    onClose = { hqPanel = null },
                )
            }
        }
    }

    if (previewing) detailsBody()
    else Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        )
    ) { detailsBody() }

    if (editOpen) {
        EditMetadataDialog(
            metadata = metadata,
            onSave = { edited ->
                onSaveMetadata(edited)
                editOpen = false
            },
            onDismiss = { editOpen = false }
        )
    }
}

@Composable
private fun SallyLink(
    label: String,
    focused: Boolean,
    color: Color,
    scale: Float,
    big: Boolean = false,
    onBounds: (Rect) -> Unit = {},
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val textColor by animateColorAsState(
        targetValue = if (focused) accent else color,
        animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
        label = "linkColor",
    )
    Text(
        label,
        style = (if (big) kitTitle(21f, 500, textColor) else kitSans(16f, 500, textColor))
            .copy(textDecoration = TextDecoration.Underline),
        modifier = Modifier
            .onGloballyPositioned { onBounds(it.boundsInParent()) }
            .background(
                if (focused) accent.copy(alpha = 0.20f) else Color.Transparent,
                RoundedCornerShape((3f * scale).dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = (4f * scale).dp, vertical = (8f * scale).dp),
    )
}

@Composable
private fun SallyHint(key: String, label: String, color: Color, scale: Float) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((11f * scale).dp)) {
        Box(
            Modifier.size((31f * scale).dp).border((1.5f * scale).dp, color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, style = kitTitle(15f, 600, color))
        }
        Text(label.uppercase(), style = kitMono(13f, 500, SallyMuted, 0.07f))
    }
}

/** Focus wash: 180ms SallyEase move/resize, 120ms opacity. */
@Composable
private fun SallyFocusWash(target: Rect, accent: Color, reduce: Boolean) {
    var x by remember { mutableFloatStateOf(target.left) }
    var y by remember { mutableFloatStateOf(target.top) }
    var w by remember { mutableFloatStateOf(target.width) }
    var h by remember { mutableFloatStateOf(target.height) }
    LaunchedEffect(target, reduce) {
        if (reduce) {
            x = target.left; y = target.top; w = target.width; h = target.height
            return@LaunchedEffect
        }
        val sx = x; val sy = y; val sw = w; val sh = h
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val u = SallyEase.transform(((now - start) / 1_000_000f / 180f).coerceIn(0f, 1f))
            x = sx + (target.left - sx) * u
            y = sy + (target.top - sy) * u
            w = sw + (target.width - sw) * u
            h = sh + (target.height - sh) * u
            if (u >= 1f) break
        }
    }
    val density = LocalDensity.current
    var washShown by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { washShown = true }
    val washA by animateFloatAsState(
        targetValue = if (washShown) 1f else 0f,
        animationSpec = tween(if (reduce) 100 else 120),
        label = "washOpacity",
    )
    Box(
        Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .graphicsLayer { alpha = washA }
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f))))
            .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) }
    )
}

@Composable
private fun SallyHeading(text: String, right: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = canvasPx(18f), vertical = canvasPx(8f)),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text.uppercase(), style = kitMono(13f, 500, SallyMuted, 0.12f))
        if (right != null) Text(right.uppercase(), style = kitMono(13f, 500, SallyMuted, 0.12f))
    }
}

@Composable
private fun SallyAbout(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    accent: Color,
    scale: Float,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    onFetch: () -> Unit,
    raResult: RetroAchievements.ResolveResult?,
) {
    fun dp(px: Float) = (px * scale).dp
    SallyHeading("About this game")
    when {
        metadata?.description != null -> Text(
            gamesPlainText(metadata.description),
            style = kitSans(25f, 400, Color(0xFFD5D3DC)).copy(
                lineHeight = androidx.compose.ui.unit.TextUnit(
                    canvasSp(38f), androidx.compose.ui.unit.TextUnitType.Sp
                )
            ),
            modifier = Modifier.padding(start = dp(18f), end = dp(18f), bottom = dp(36f)),
        )
        metadata?.hasAnything == true -> Text(
            "No description yet for this game.",
            style = kitSans(21f, 400, SallyMuted),
            modifier = Modifier.padding(horizontal = dp(18f), vertical = dp(12f)),
        )
        else -> Row(
            Modifier.padding(horizontal = dp(18f), vertical = dp(12f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("No metadata yet.", style = kitSans(21f, 400, SallyMuted),
                modifier = Modifier.weight(1f))
            SallyLink("Fetch metadata", focusId == "fetch", accent, scale,
                onBounds = { bounds["fetch"] = it }, onClick = onFetch)
        }
    }
    Spacer(Modifier.height(dp(24f)))
    // Two-column hairline metadata grid, all fields visible.
    val meta = listOf(
        "Released" to (metadata?.releaseDate ?: metadata?.releaseYear?.toString() ?: "-"),
        "Developer" to (metadata?.developer ?: "-"),
        "Publisher" to (metadata?.publisher ?: "-"),
        "Genres" to (metadata?.displayGenres?.takeIf { it.isNotEmpty() }
            ?.joinToString(", ") ?: "-"),
        "Platform" to game.system.label,
        "Emulator" to emulatorLabel,
    )
    Column(Modifier.drawBehind { drawLine(SallyLine, Offset.Zero, Offset(size.width, 0f)) }) {
        meta.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dp(64f))) {
                pair.forEach { (label, value) ->
                    Row(
                        Modifier.weight(1f).height(dp(104f))
                            .drawBehind {
                                drawLine(SallyLine, Offset(0f, size.height), Offset(size.width, size.height))
                            }
                            .padding(horizontal = dp(18f), vertical = dp(16f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label.uppercase(),
                            style = kitMono(13f, 500, SallyMuted, 0.10f),
                            modifier = Modifier.width(dp(128f)))
                        Text(value, style = kitTitle(24f, 500, accent),
                            maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SallyCompatRow(
    label: String,
    value: String,
    accent: Color,
    scale: Float,
    icon: ImageVector = SallyDetailIcons.Info,
    dot: Color? = null,
) {
    fun dp(px: Float) = (px * scale).dp
    Row(
        Modifier.fillMaxWidth().height(dp(83f))
            .drawBehind { drawLine(SallyLine, Offset(0f, size.height), Offset(size.width, size.height)) }
            .padding(horizontal = dp(18f), vertical = dp(12f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dp(18f)),
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(dp(25f)))
            Text(label, style = kitTitle(22f, 500, SallyText))
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dp(12f))) {
            if (dot != null) Box(Modifier.size(dp(10f)).background(dot, CircleShape))
            Text(value, style = kitTitle(25f, 500, accent))
        }
    }
}

@Composable
private fun SallyActionRow(
    id: String,
    title: String,
    desc: String,
    value: String?,
    focused: Boolean,
    accent: Color,
    scale: Float,
    bounds: MutableMap<String, Rect>,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    val reduce = LocalReduceEffects.current
    val titleColor by animateColorAsState(
        targetValue = if (focused) accent else SallyText,
        animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
        label = "rowTitle",
    )
    val chevX by animateFloatAsState(
        targetValue = if (focused) 4f else 0f,
        animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
        label = "rowChev",
    )
    val chevColor by animateColorAsState(
        targetValue = if (focused) SallyText else SallyChevIdle,
        animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
        label = "rowChevColor",
    )
    val washA by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(if (reduce) 100 else 180, easing = SallyEase),
        label = "rowWash",
    )
    Row(
        Modifier.fillMaxWidth().height(dp(104f))
            .onGloballyPositioned { bounds[id] = it.boundsInParent() }
            .graphicsLayer { alpha = 1f }
            .then(
                if (washA > 0.01f) Modifier
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f * washA), accent.copy(alpha = 0.03f * washA))))
                    .drawBehind { drawRect(accent.copy(alpha = washA), size = Size(3.dp.toPx(), size.height)) }
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = dp(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dp(18f)),
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(dp(25f)))
        Column(Modifier.weight(1f)) {
            Text(title, style = kitTitle(23f, 500, titleColor))
            Text(desc, style = kitSans(17f, 400, SallyMuted))
        }
        if (value != null) {
            Text(value, style = kitSans(19f, 500, accent))
            Spacer(Modifier.width(dp(18f)))
        }
        Icon(
            SallyDetailIcons.Chev,
            null,
            tint = chevColor,
            modifier = Modifier.size(dp(17f)).offset(x = dp(chevX)),
        )
    }
}

/**
 * Overclocked HQ settings / reports panel (Chris Jan 1 2027).
 * Opened by the header Settings / View reports links and the
 * Compatibility tab Settings row. Shows the live HQ summary
 * (best verified report) in-app; A / the link opens the full
 * compat page for this game in the browser, B returns to Details.
 */
@Composable
private fun SallyHqPanel(
    mode: String,
    game: GameEntry,
    summary: HqCompat.Summary?,
    accent: Color,
    scale: Float,
    scrollState: androidx.compose.foundation.ScrollState,
    onOpenHq: () -> Unit,
    onClose: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    val settingsMode = mode == "settings"
    Column(
        Modifier.fillMaxSize().background(SallyBg)
            // Modal: eat touches so taps can't reach Details underneath
            // (child links still win — Main pass runs child-first).
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .padding(horizontal = dp(52f), vertical = dp(40f))
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(gamesPlainText(game.title), style = kitTitle(40f, 600, SallyText))
                Text(
                    if (settingsMode) "Recommended settings · Overclocked HQ"
                    else "Community reports · Overclocked HQ",
                    style = kitSans(19f, 400, SallyMuted),
                )
            }
            if (summary != null) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(dp(12f))) {
                    Box(Modifier.size(dp(10f))
                        .background(hqRatingColor(summary.rating), CircleShape))
                    Text(summary.rating.label, style = kitTitle(23f, 500, SallyText))
                    Text(
                        "${summary.reportCount} report" +
                            if (summary.reportCount != 1) "s" else "",
                        style = kitSans(18f, 400, SallyMuted),
                    )
                    if (summary.fps.isNotBlank()) {
                        Text("· ${summary.fps} fps",
                            style = kitSans(18f, 500, accent))
                    }
                }
            }
        }
        Spacer(Modifier.height(dp(24f)))
        Column(Modifier.weight(1f).verticalScroll(scrollState)) {
            if (summary == null) {
                Text("No Overclocked HQ reports yet for this game.",
                    style = kitSans(21f, 400, SallyMuted),
                    modifier = Modifier.padding(horizontal = dp(18f), vertical = dp(12f)))
                Text("Be the first: report how it ran from the Compatibility tab.",
                    style = kitSans(19f, 400, SallyMuted),
                    modifier = Modifier.padding(horizontal = dp(18f)))
            } else if (settingsMode) {
                SallyCompatRow("Emulator", summary.emulator.ifBlank { "-" }, accent, scale, SallyDetailIcons.Pad)
                if (summary.driver.isNotBlank()) {
                    SallyCompatRow("Driver", summary.driver, accent, scale)
                }
                if (summary.settings.isEmpty()) {
                    Text("No settings recorded on the best report yet. " +
                        "Open the HQ page for every report's setup.",
                        style = kitSans(19f, 400, SallyMuted),
                        modifier = Modifier.padding(horizontal = dp(18f), vertical = dp(16f)))
                } else {
                    summary.settings.entries.forEach { (k, v) ->
                        SallyCompatRow(
                            k.replace('_', ' ').replaceFirstChar { it.uppercase() },
                            v, accent, scale,
                        )
                    }
                }
                if (summary.notes.isNotBlank()) {
                    Spacer(Modifier.height(dp(14f)))
                    Text(summary.notes, style = kitSans(19f, 400, SallyMuted),
                        modifier = Modifier.padding(horizontal = dp(18f)))
                }
                if (summary.submittedBy.isNotBlank()) {
                    Spacer(Modifier.height(dp(10f)))
                    Text("Best report by ${summary.submittedBy}" +
                        if (summary.verified) " · verified" else "",
                        style = kitSans(17f, 400, SallyMuted),
                        modifier = Modifier.padding(horizontal = dp(18f)))
                }
            } else {
                SallyCompatRow("Compatibility", summary.rating.label, accent, scale,
                    dot = hqRatingColor(summary.rating))
                SallyCompatRow("Community reports",
                    "${summary.reportCount} report" +
                        if (summary.reportCount != 1) "s" else "",
                    accent, scale)
                SallyCompatRow("Emulator", summary.emulator.ifBlank { "-" }, accent, scale, SallyDetailIcons.Pad)
                SallyCompatRow("Reported frame rate",
                    if (summary.fps.isNotBlank()) "${summary.fps} fps" else "-",
                    accent, scale)
                if (summary.driver.isNotBlank()) {
                    SallyCompatRow("Driver", summary.driver, accent, scale)
                }
                if (summary.submittedBy.isNotBlank()) {
                    SallyCompatRow("Best report by",
                        summary.submittedBy +
                            if (summary.verified) " · verified" else "",
                        accent, scale)
                }
                if (summary.notes.isNotBlank()) {
                    Spacer(Modifier.height(dp(14f)))
                    Text(summary.notes, style = kitSans(19f, 400, SallyMuted),
                        modifier = Modifier.padding(horizontal = dp(18f)))
                }
                Spacer(Modifier.height(dp(14f)))
                Text("Every report, device and full setup lives on the HQ page.",
                    style = kitSans(19f, 400, SallyMuted),
                    modifier = Modifier.padding(horizontal = dp(18f)))
            }
            Spacer(Modifier.height(dp(20f)))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = dp(14f))
                .drawBehind { drawLine(SallyLine, Offset.Zero, Offset(size.width, 0f)) }
                .padding(top = dp(14f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dp(28f)),
        ) {
            SallyHint("A", "View on Overclocked HQ", SallyDot, scale)
            SallyHint("B", "Back", accent, scale)
            Text("D-PAD   SCROLL", style = kitMono(13f, 500, SallyMuted, 0.07f))
            Spacer(Modifier.weight(1f))
            SallyLink("View on Overclocked HQ", false, accent, scale, big = true) {
                onOpenHq()
            }
            SallyLink("Close", false, accent, scale, big = true) { onClose() }
        }
    }
}

@Composable
private fun SallyCompatibility(
    summary: HqCompat.Summary?,
    accent: Color,
    scale: Float,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    onReport: () -> Unit,
    onSettings: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    SallyHeading("Compatibility", "Source: Overclocked HQ")
    Column(Modifier.drawBehind { drawLine(SallyLine, Offset.Zero, Offset(size.width, 0f)) }) {
        if (summary != null) {
            SallyCompatRow("Compatibility", summary.rating.label, accent, scale,
                SallyDetailIcons.Details, dot = hqRatingColor(summary.rating))
            SallyCompatRow("Community reports",
                "${summary.reportCount} report" + if (summary.reportCount != 1) "s" else "",
                accent, scale, SallyDetailIcons.Info)
            SallyCompatRow("Emulator", summary.emulator.ifBlank { "-" }, accent, scale, SallyDetailIcons.Pad)
            SallyCompatRow("Reported frame rate",
                if (summary.fps.isNotBlank()) "${summary.fps} fps" else "-", accent, scale, SallyDetailIcons.Grid)
        } else {
            SallyCompatRow("Compatibility", "No reports yet", accent, scale, SallyDetailIcons.Details)
            SallyCompatRow("Community reports", "0 reports", accent, scale, SallyDetailIcons.Info)
        }
    }
    Spacer(Modifier.height(dp(30f)))
    SallyActionRow("report", "Report how it ran",
        "Share your experience with Overclocked HQ", null,
        focusId == "report", accent, scale, bounds, SallyDetailIcons.Report, onReport)
    SallyActionRow("settings-row", "Settings",
        "See the recommended settings for this game", "Overclocked HQ",
        focusId == "settings-row", accent, scale, bounds, SallyDetailIcons.Fit, onSettings)
}

@Composable
private fun ColumnScope.SallyMedia(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    displayArt: ImageBitmap?,
    accent: Color,
    scale: Float,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    reduce: Boolean,
    onVideo: () -> Unit,
    onWatch: () -> Unit,
) {
    fun dp(px: Float) = (px * scale).dp
    SallyHeading("Gameplay video")
    val videoUrl = metadata?.videoUrl
    if (videoUrl == null) {
        Text(
            "No video yet. Add a ScreenScraper or EmuMovies login in Settings, Artwork and SteamGridDB, Metadata sources to fetch gameplay video.",
            style = kitSans(20f, 400, SallyMuted),
            modifier = Modifier.padding(horizontal = dp(18f), vertical = dp(12f)),
        )
    } else {
        val focused = focusId == "video"
        val centerScale by animateFloatAsState(
            targetValue = if (focused) 1.06f else 1f,
            animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
            label = "videoCenter",
        )
        val centerBg by animateColorAsState(
            targetValue = if (focused) accent.copy(alpha = 0.75f) else SallyBg.copy(alpha = 0.55f),
            animationSpec = tween(if (reduce) 0 else 180, easing = SallyEase),
            label = "videoCenterBg",
        )
        Box(
            Modifier.width(dp(960f)).height(dp(510f)).align(Alignment.CenterHorizontally)
                .onGloballyPositioned { bounds["video"] = it.boundsInParent() }
                .clip(RoundedCornerShape(dp(8f)))
                .background(Color(0xFF17151E))
                .then(
                    if (focused) Modifier.border(dp(2f), accent, RoundedCornerShape(dp(8f)))
                    else Modifier
                )
                .clickable(onClick = onVideo)
        ) {
            if (displayArt != null) {
                Image(displayArt, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (!videoUrl.contains("youtube.com") && !videoUrl.contains("youtu.be")) {
                GamePreviewVideo(url = videoUrl, gameId = game.id, modifier = Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.15f), Color.Transparent,
                            Color.Black.copy(alpha = 0.85f))
                    )
                )
            )
            Text("GAMEPLAY VIDEO", style = kitMono(13f, 500, SallyText, 0.12f),
                modifier = Modifier.align(Alignment.TopStart).padding(dp(28f)))
            Box(
                Modifier.align(Alignment.Center).size(dp(84f))
                    .graphicsLayer { scaleX = centerScale; scaleY = centerScale }
                    .background(centerBg, CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("▶", style = kitSans(28f, 600, Color.White))
            }
            Text(gamesPlainText(game.title), style = kitTitle(26f, 500, SallyText),
                modifier = Modifier.align(Alignment.BottomStart).padding(dp(28f)))
        }
        Spacer(Modifier.height(dp(18f)))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = dp(18f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("${game.system.label} · via $emulatorLabel",
                style = kitSans(19f, 400, SallyMuted))
            SallyLink("Watch gameplay video", focusId == "watch", accent, scale,
                onBounds = { bounds["watch"] = it }, onClick = onWatch)
        }
    }
    val screenshots = metadata?.screenshots.orEmpty()
    if (screenshots.isNotEmpty()) {
        Spacer(Modifier.height(dp(28f)))
        SallyHeading("Screenshots")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(dp(12f)),
            modifier = Modifier.padding(horizontal = dp(18f)),
        ) {
            items(screenshots) { url ->
                val shot = rememberRemoteBitmap(url)
                if (shot != null) {
                    Image(
                        bitmap = shot, contentDescription = "Screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(dp(320f)).aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(dp(8f))),
                    )
                }
            }
        }
    }
}

private fun sallyAgoLabel(epochMs: Long): String {
    val days = ((System.currentTimeMillis() - epochMs) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Today"
        days == 1 -> "Yesterday"
        days < 30 -> "$days days ago"
        days < 365 -> "${days / 30} mo ago"
        else -> "${days / 365} yr ago"
    }
}

/**
 * Cyberpunk full details. Same facts and actions as [GameDetailScreen],
 * restyled as a cyberdeck panel. Default Rift details stay unchanged
 * when Cyberpunk is not active.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun CyberGameDetailScreen(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    artworkPath: String?,
    heroArtworkPath: String?,
    onPlay: () -> Unit,
    onFetchMetadata: () -> Unit,
    onSaveMetadata: (GameMetadata) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 768)
    val heroArt = rememberArtworkBitmap(context, heroArtworkPath, maxDim = 1024)
    val displayArt = art ?: heroArt
    var editOpen by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var raResult by remember { mutableStateOf<RetroAchievements.ResolveResult?>(null) }
    LaunchedEffect(game.id) {
        raResult = RetroAchievements.ResolveResult.Loading
        raResult = RetroAchievements.resolveGame(context, game)
    }
    val chamfer = com.overclocked.launcher.ui.theme.ChamferShape(10.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        var detailHasFocus by remember { mutableStateOf(false) }
        val detailHasFocusState = androidx.compose.runtime.rememberUpdatedState(detailHasFocus)
        val editOpenState = androidx.compose.runtime.rememberUpdatedState(editOpen)
        // Status-bar bounce fix (Chris Jan 1 video): Dialog is its
        // own window — MainActivity immersive does not apply to it.
        // Hide system bars on THIS window once (DisposableEffect,
        // not SideEffect: re-running setLayout/decorFits on every
        // recomposition — e.g. LT/RT tab switch — relayouts insets
        // and bounces the screen). Transient-by-swipe matches
        // MainActivity.applyImmersive / Control Center handle.
        androidx.compose.runtime.DisposableEffect(dialogView) {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT
                )
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF121116.toInt()))
                window.setDimAmount(0f)
                dialogView.alpha = 1f
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                val controller = androidx.core.view.WindowCompat
                    .getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat
                        .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
            onDispose { }
        }
        LaunchedEffect(game.id) {
            repeat(20) {
                if (detailHasFocusState.value) return@LaunchedEffect
                runCatching {
                    if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                    playFocus.requestFocus()
                }
                kotlinx.coroutines.delay(60)
            }
        }
        LaunchedEffect(detailHasFocus, editOpen) {
            if (!detailHasFocus && !editOpen) {
                kotlinx.coroutines.delay(140)
                if (!detailHasFocusState.value && !editOpenState.value) {
                    runCatching {
                        if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                        playFocus.requestFocus()
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    exit = { androidx.compose.ui.focus.FocusRequester.Cancel }
                    enter = { playFocus }
                }
                .onFocusChanged { detailHasFocus = it.hasFocus }
                .onPreviewKeyEvent { e ->
                    val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                    val key = e.key
                    if (down && !detailHasFocusState.value && (
                        key == androidx.compose.ui.input.key.Key.DirectionDown ||
                        key == androidx.compose.ui.input.key.Key.DirectionUp ||
                        key == androidx.compose.ui.input.key.Key.DirectionLeft ||
                        key == androidx.compose.ui.input.key.Key.DirectionRight
                    )) {
                        runCatching {
                            if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                            playFocus.requestFocus()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (key == androidx.compose.ui.input.key.Key.DirectionDown || key == androidx.compose.ui.input.key.Key.DirectionUp) {
                        val forward = key == androidx.compose.ui.input.key.Key.DirectionDown
                        val canScroll = if (forward) scrollState.canScrollForward else scrollState.canScrollBackward
                        val moved = down && focusManager.moveFocus(
                            if (forward) androidx.compose.ui.focus.FocusDirection.Down
                            else androidx.compose.ui.focus.FocusDirection.Up
                        )
                        if (moved) true
                        else if (canScroll) {
                            if (down) scrollScope.launch {
                                scrollState.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else false
                    } else false
                }
                .background(androidx.compose.ui.graphics.Color(0xFF07060F))
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("RIFT//DECK", style = com.overclocked.launcher.controlcenter.mono(13f, 800, accent))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "inspect --game  # ${game.title.uppercase()}",
                        style = com.overclocked.launcher.controlcenter.mono(12f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier.weight(0.40f).fillMaxHeight()
                            .clip(chamfer)
                            .border(1.dp, androidx.compose.ui.graphics.Color(0x6600F0FF), chamfer)
                            .background(androidx.compose.ui.graphics.Color(0xEE121026))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("// BOX_FEED", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(chamfer)
                                .background(androidx.compose.ui.graphics.Color(0xFF1A2744))
                        ) {
                            if (displayArt != null) {
                                ArtworkImage(
                                    bitmap = displayArt,
                                    fit = com.overclocked.launcher.data.ArtworkFit(
                                        com.overclocked.launcher.data.ArtworkFitMode.FIT
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        val videoUrl = metadata?.videoUrl
                        when {
                            videoUrl == null -> {
                                Text(
                                    "No video yet. Add a ScreenScraper or EmuMovies login in Settings, Artwork and SteamGridDB, Metadata sources to fetch gameplay video.",
                                    style = sans(12.5f, 500, OverclockedColors.TextMuted, lineHeight = 1.5f)
                                )
                            }
                            videoUrl.contains("youtube.com") || videoUrl.contains("youtu.be") -> {
                                CyberDetailBtn("WATCH TRAILER", accent, true) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl)))
                                    }
                                }
                            }
                            else -> {
                                Text("GAMEPLAY VIDEO", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                GamePreviewVideo(
                                    url = videoUrl,
                                    gameId = game.id,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(chamfer)
                                        .background(androidx.compose.ui.graphics.Color.Black)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(0.60f)
                            .fillMaxHeight()
                            .clip(chamfer)
                            .border(1.dp, androidx.compose.ui.graphics.Color(0x6600F0FF), chamfer)
                            .background(androidx.compose.ui.graphics.Color(0xEE121026))
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(scrollState)
                        ) {
                            Text("// GAME_DETAILS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                game.title.uppercase(),
                                style = riftTitle(26f, 800, OverclockedColors.TextPrimary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (game.id.startsWith("app:")) "Android app"
                                else "${game.system.label} via $emulatorLabel",
                                style = sans(13f, 600, OverclockedColors.TextMuted)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (metadata?.description != null) {
                                Text(
                                    gamesPlainText(metadata.description),
                                    style = sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 1.55f),
                                )
                            } else if (metadata?.hasAnything == true) {
                                Text(
                                    "No description yet for this game.",
                                    style = sans(13.5f, 500, OverclockedColors.TextMuted)
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "No metadata yet.",
                                        style = sans(13.5f, 500, OverclockedColors.TextMuted),
                                        modifier = Modifier.weight(1f)
                                    )
                                    CyberDetailBtn("FETCH METADATA", accent, false, onClick = onFetchMetadata)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            val facts = buildList {
                                metadata?.releaseDate?.let { add("Released" to it) }
                                    ?: metadata?.releaseYear?.let { add("Released" to "$it") }
                                metadata?.developer?.let { add("Developer" to it) }
                                metadata?.publisher?.let { add("Publisher" to it) }
                                metadata?.displayGenres?.takeIf { it.isNotEmpty() }?.let {
                                    add("Genres" to it.joinToString(", "))
                                }
                                metadata?.players?.let { add("Players" to it) }
                                metadata?.rating?.let { rating ->
                                    val source = metadata.ratingSource?.let { " $it" } ?: ""
                                    add("Rating" to "%.1f / 10$source".format(rating))
                                }
                                if ((playtime?.totalMinutes ?: 0) > 0) {
                                    add("Played" to formatPlaytime(playtime!!.totalMinutes))
                                    add("Sessions" to "${playtime.sessions}")
                                }
                            }
                            facts.chunked(2).take(4).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    pair.forEach { (label, value) ->
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                label.uppercase(),
                                                style = com.overclocked.launcher.controlcenter.mono(10f, 600, OverclockedColors.TextMuted, 0.12f),
                                                maxLines = 1
                                            )
                                            Text(
                                                value,
                                                style = sans(13.5f, 700, OverclockedColors.TextPrimary),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            val hltb = buildList {
                                metadata?.hltbMainHours?.let { add("Main ~${it.toInt()}h") }
                                metadata?.hltbExtraHours?.let { add("+Extras ~${it.toInt()}h") }
                                metadata?.hltbCompletionistHours?.let { add("100% ~${it.toInt()}h") }
                            }
                            if (hltb.isNotEmpty() || metadata?.hltbReviewScore != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("HOWLONGTOBEAT", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    hltb.joinToString("  ") +
                                        (metadata?.hltbReviewScore?.let { "  Score $it/100" } ?: ""),
                                    style = sans(13f, 600, OverclockedColors.TextMuted)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("RETROACHIEVEMENTS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                when (val result = raResult) {
                                    null, RetroAchievements.ResolveResult.Loading ->
                                        "Checking RetroAchievements."
                                    is RetroAchievements.ResolveResult.Ok ->
                                        "${result.progress.title}: ${result.progress.unlockedCount}/${result.progress.achievements.size} unlocked, ${result.progress.earnedPoints}/${result.progress.totalPoints} pts"
                                    RetroAchievements.ResolveResult.NotSignedIn ->
                                        "Sign in to RetroAchievements in Settings, Accounts to see this game's set."
                                    RetroAchievements.ResolveResult.NoSet ->
                                        "No RetroAchievements set for this ROM."
                                    RetroAchievements.ResolveResult.NotSupportedSystem ->
                                        "This system has no RetroAchievements sets."
                                    RetroAchievements.ResolveResult.NoFile ->
                                        "No ROM file to match against RetroAchievements."
                                    RetroAchievements.ResolveResult.HashFailed ->
                                        "Could not read the ROM to match it."
                                    RetroAchievements.ResolveResult.NetworkError ->
                                        "Could not reach retroachievements.org."
                                },
                                style = sans(13f, 600, OverclockedColors.TextMuted)
                            )
                            val screenshots = metadata?.screenshots.orEmpty()
                            if (screenshots.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("SCREENSHOTS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(screenshots) { url ->
                                        val shot = rememberRemoteBitmap(url)
                                        if (shot != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = shot,
                                                contentDescription = "Screenshot",
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(128.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(chamfer)
                                            )
                                        }
                                    }
                                }
                            }
                            if (metadata?.sources?.isNotEmpty() == true) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Sources: ${metadata.sources.joinToString(", ")}",
                                    style = sans(12f, 500, OverclockedColors.TextMuted)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberDetailBtn(
                                "EXECUTE", accent, true,
                                modifier = Modifier.focusRequester(playFocus),
                                onClick = onPlay,
                            )
                            CyberDetailBtn("EDIT METADATA", accent, false) { editOpen = true }
                            if (metadata?.manualUrl != null) {
                                CyberDetailBtn("OPEN MANUAL", accent, false) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(metadata.manualUrl)))
                                    }
                                }
                            }
                            CyberDetailBtn("CLOSE", accent, false, onClick = onDismiss)
                        }
                        ModalHints(
                            listOf(
                                ControllerHint("A", "Select", MenuSheetColors.Green),
                                ControllerHint("B", "Back", OverclockedColors.Bad)
                            ),
                            Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
    if (editOpen) {
        EditMetadataDialog(
            metadata = metadata,
            onSave = { edited ->
                onSaveMetadata(edited)
                editOpen = false
            },
            onDismiss = { editOpen = false }
        )
    }
}

@Composable
private fun CyberDetailBtn(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = com.overclocked.launcher.ui.theme.ChamferShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (primary) accent else androidx.compose.ui.graphics.Color.Transparent)
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
            .focusOutline(0.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            style = sans(12f, 800, if (primary) accent.readableOn() else androidx.compose.ui.graphics.Color(0xFF00F0FF))
        )
    }
}

/**
 * One remote screenshot / fan-art image, downloaded once into
 * Rift Launcher/ScreenScraperDB (0.5.0) and decoded at [maxDim]. A failed
 * download just yields null — the strip skips it.
 */
@Composable
private fun rememberRemoteBitmap(url: String, maxDim: Int = 512): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            // 0.5.0: cached in Rift Launcher/ScreenScraperDB (or the folder of
            // whichever source the URL belongs to), not filesDir/metadata-cache.
            runCatching {
                com.overclocked.launcher.data.RemoteImageCache.bitmap(context, url, maxDim)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

/** Hand-edit dialog for one game's metadata (B72). */
@Composable
private fun EditMetadataDialog(
    metadata: GameMetadata?,
    onSave: (GameMetadata) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var description by remember { mutableStateOf(metadata?.description ?: "") }
    var releaseYear by remember { mutableStateOf(metadata?.releaseYear?.toString() ?: "") }
    var developer by remember { mutableStateOf(metadata?.developer ?: "") }
    var publisher by remember { mutableStateOf(metadata?.publisher ?: "") }
    var genres by remember { mutableStateOf(metadata?.displayGenres?.joinToString(", ") ?: "") }
    var players by remember { mutableStateOf(metadata?.players ?: "") }
    var rating by remember { mutableStateOf(metadata?.rating?.toString() ?: "") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = OverclockedColors.TextPrimary,
        unfocusedTextColor = OverclockedColors.TextPrimary,
        focusedBorderColor = accent,
        unfocusedBorderColor = OverclockedColors.CardElevated,
        cursorColor = accent
    )
    val firstFieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit metadata", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
        text = {
            val dialogView = androidx.compose.ui.platform.LocalView.current
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(50)
                runCatching {
                    if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                    firstFieldFocus.requestFocus()
                }
            }
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Your edits stick. A later scrape only fills in fields you left blank.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description", color = OverclockedColors.TextMuted) },
                    minLines = 3, maxLines = 6,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFieldFocus), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = releaseYear, onValueChange = { releaseYear = it },
                    label = { Text("Release year", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = developer, onValueChange = { developer = it },
                    label = { Text("Developer", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = publisher, onValueChange = { publisher = it },
                    label = { Text("Publisher", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = genres, onValueChange = { genres = it },
                    label = { Text("Genres (comma-separated)", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = players, onValueChange = { players = it },
                    label = { Text("Players (e.g. Single-player)", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = rating, onValueChange = { rating = it },
                    label = { Text("Rating, 0–10", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val genreList = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                onSave(
                    (metadata ?: GameMetadata()).copy(
                        description = description.trim().ifBlank { null },
                        releaseYear = releaseYear.trim().toIntOrNull(),
                        developer = developer.trim().ifBlank { null },
                        publisher = publisher.trim().ifBlank { null },
                        genres = genreList,
                        genre = genreList.firstOrNull() ?: metadata?.genre,
                        players = players.trim().ifBlank { null },
                        rating = rating.trim().toDoubleOrNull()?.coerceIn(0.0, 10.0),
                        ratingSource = if (rating.trim().toDoubleOrNull() != null) "Hand-edited" else metadata?.ratingSource,
                        userEdited = true,
                        fetchedEpochMs = System.currentTimeMillis()
                    )
                )
            }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
        },
        containerColor = SheetGlass,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
    )
}

private object SallyDetailIcons {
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
    val Report = stroke("report", "M5 21V4", "M5 5c5-4 9 4 14 0v10c-5 4-9-4-14 0")
    val Pad = stroke("pad", "M7 7h10c3 0 4 3 5 8 .6 4-2 5-4 2l-2-3h-8l-2 3c-2 3-4.6 2-4-2 1-5 2-8 5-8Z", "M7 9v5", "M4.5 11.5h5", "M16 10h.1", "M18 13h.1")
    val Info = stroke("info", "M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M12 11v6", "M12 7v.1")
    val Grid = stroke("grid", "M4 3h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M15 3h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M4 14h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z", "M15 14h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z")
    val Fit = stroke("fit", "M8 3H3v5", "M16 3h5v5", "M3 16v5h5", "M21 16v5h-5")
    val Chev = stroke("chev", "M9 5l7 7-7 7")
}
