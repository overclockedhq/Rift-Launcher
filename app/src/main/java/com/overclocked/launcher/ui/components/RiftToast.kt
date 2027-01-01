package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.RemoteImageCache
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.RiftToastEvent
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.data.RiftToastTarget
import com.overclocked.launcher.data.ToastSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Edge Light Blade (Chris, Jan 1 2027; replaces Blade First):
 * Rift's signature toast, copied from the approved Edge Light
 * mockup variant, positioned top-right under the status bar
 * (call sites align it; never bottom-middle, clear of the dock
 * and Jump Back In). A glowing per-type edge-light sliver
 * unsheathes along the top edge (seed), holds the beat, then
 * the sheet rolls out beneath it and settles by ~900 ms. The
 * sliver doubles as the countdown timer: across the ~3.5 s
 * hold it retracts toward the right edge and fades linearly,
 * reaching zero as the sheet rolls back in and dismisses.
 * A opens the target and B dismisses from the moment the
 * Blade arrives in-app (Chris Jan 1 batch: B did nothing and
 * the first A hit the UI behind because A/B only went live
 * after the ~900 ms settle). Focus is drawn into the Blade
 * immediately so one A press acts on it. The in-game overlay
 * host stays display-only: no focus, no A/B capture, ever.
 * Hint glyphs follow the button-style setting
 * via [ButtonGlyph]. Tap opens too. No pause/reset on
 * interaction: A/tap/B end the countdown immediately, and the
 * next queued event starts its own. Events queue in
 * [RiftToastBus] and never overlap. Layering: drawn after the
 * Radio panel host in-app, so the transient Blade sits above
 * the flush-under-status-bar Radio panel; later modal
 * overlays still win.
 *
 * All per-type icons and accents are locked by Chris: Discord
 * chat bubble on blurple, RA unlock badge art on gold,
 * Milestone shield-and-star on lavender, download
 * check-over-tray on green, driver chip-with-bolt on pink,
 * emulator handheld on cyan, app-update spark on bright pink,
 * Radio equalizer on coral #E05A4E.
 */

private data class ToastAccent(val accent: Color, val deep: Color)

private fun accentFor(kind: RiftToastKind): ToastAccent = when (kind) {
    RiftToastKind.DISCORD -> ToastAccent(Color(0xFF7D8BFF), Color(0xFF4753C4))
    RiftToastKind.RA_UNLOCK -> ToastAccent(Color(0xFFF5C451), Color(0xFFB07F14))
    RiftToastKind.MILESTONE -> ToastAccent(Color(0xFFC26FD4), Color(0xFF7E3FA0))
    RiftToastKind.DOWNLOAD -> ToastAccent(Color(0xFF4ADE80), Color(0xFF15803D))
    RiftToastKind.DRIVER_UPDATE -> ToastAccent(Color(0xFFE06BB4), Color(0xFF9D3F7F))
    RiftToastKind.EMULATOR_UPDATE -> ToastAccent(Color(0xFF38BDF8), Color(0xFF0369A1))
    RiftToastKind.APP_UPDATE -> ToastAccent(Color(0xFFFF8FC7), Color(0xFFC258A0))
    RiftToastKind.TESTER_REPORT -> ToastAccent(Color(0xFF34D399), Color(0xFF0F766E))
    // Radio: coral blade, green-star language (packs mockup).
    RiftToastKind.RADIO -> ToastAccent(Color(0xFFE05A4E), Color(0xFF8A3B46))
}

private enum class BladePhase { SEED_IN, BEAT, EXTEND, HOLD, EXIT }

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

/** Piecewise-linear keyframe value: [points] are (progress, value). */
private fun keyframed(p: Float, vararg points: Pair<Float, Float>): Float {
    if (p <= points.first().first) return points.first().second
    for (i in 1 until points.size) {
        val (x1, y1) = points[i]
        if (p <= x1) {
            val (x0, y0) = points[i - 1]
            return lerp(y0, y1, if (x1 == x0) 1f else (p - x0) / (x1 - x0))
        }
    }
    return points.last().second
}

/**
 * Renders the head of the toast queue. [holdAppUpdate] parks an
 * app-update toast behind the full-screen update prompt while the
 * prompt is open (the prompt stays the primary surface; the toast
 * is the heads-up that remains after it is snoozed).
 */
/**
 * Renders the head of the toast queue. Two hosts share this
 * composable (0.5.7): the in-app host ([interactive] = true)
 * while Rift is foreground, and the system-overlay host
 * ([interactive] = false, in MetricsOverlayService) while any
 * other app is foreground. [RiftForeground] gates which one
 * draws, so the two never show the same toast at once. The
 * overlay rendering is display-only: no A/B window, no hint
 * pill, no tap target — the foreground app keeps every input,
 * and anything actionable waits in the queue for Rift's return
 * only if it has not already been shown over the other app.
 */
@Composable
fun RiftToastHost(
    holdAppUpdate: Boolean,
    onOpen: (RiftToastEvent) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val queue by RiftToastBus.queue.collectAsState()
    val foreground by com.overclocked.launcher.data.RiftForeground.isForeground.collectAsState()
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    // In-app host follows the activity, not only the foreground flag.
    // A paused launcher must not animate a toast away unseen, and a
    // resumed launcher must still draw queued unlocks if the flag lags.
    // Draw in Rift when the activity is resumed, or when the foreground
    // flag is already true and the lifecycle sample is still catching up.
    // The old resumed-only gate hid every unlock toast while the overlay
    // host also stayed down because Rift was foreground.
    if (interactive && !resumed && !foreground) return
    if (!interactive && foreground) return
    val head = queue.firstOrNull() ?: return
    if (holdAppUpdate && head.kind == RiftToastKind.APP_UPDATE) return
    BladeToast(event = head, onOpen = onOpen, modifier = modifier, interactive = interactive)
}

@Composable
private fun BladeToast(
    event: RiftToastEvent,
    onOpen: (RiftToastEvent) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val colors = accentFor(event.kind)
    val fullWidthDp = if (event.small) 410f else 500f
    val heightDp = if (event.small) 70.dp else 84.dp
    // Hold: ~3.5 s in-app (Chris's approved shorter toast). The
    // display-only overlay holds a little longer since nothing
    // can dismiss it over another app.
    val holdMs = if (interactive) 3_500 else 4_500

    val enter = remember(event.id) { Animatable(0f) }
    val exit = remember(event.id) { Animatable(0f) }
    // Countdown: 1 -> 0 linearly across the hold. The edge-light
    // sliver's length and opacity map straight onto this, so it
    // retracts/fades back in as dismissal approaches and reaches
    // zero exactly when the roll-back exit starts.
    val holdProgress = remember(event.id) { Animatable(1f) }
    var phase by remember(event.id) { mutableStateOf(BladePhase.SEED_IN) }
    val dismissRequest by RiftToastBus.dismissRequestId.collectAsState()
    val context = LocalContext.current
    val tapInteraction = remember { MutableInteractionSource() }

    suspend fun runExit() {
        if (phase == BladePhase.EXIT) return
        phase = BladePhase.EXIT
        RiftToastBus.setActionable(null)
        enter.stop()
        holdProgress.stop()
        // Roll back in: the sheet folds up into the sliver line
        // and fades, mirroring the roll-out arrival.
        exit.animateTo(1f, tween(420, easing = CubicBezierEasing(0.55f, 0f, 0.85f, 0.36f)))
        RiftToastBus.remove(event.id)
    }

    val bladeFocus = remember(event.id) { FocusRequester() }
    var bladeFocused by remember(event.id) { mutableStateOf(false) }
    LaunchedEffect(event.id, interactive) {
        if (!interactive) return@LaunchedEffect
        // Items 1+2: A/B live from arrival, focus drawn in now.
        RiftToastBus.setActionable(event)
        repeat(10) {
            if (runCatching { bladeFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(32)
        }
    }

    LaunchedEffect(event.id) {
        // The Blade shink lands with the sliver's arrival.
        // ToastSound dedupes by event id, so the in-app/overlay
        // host handoff recomposing this toast never replays it.
        ToastSound.playForToast(context, event.id)
        // Seed: the edge-light sliver unsheathes along the top
        // edge (0-270 ms), holds the beat, then the sheet rolls
        // out beneath it and settles by ~900 ms.
        phase = BladePhase.SEED_IN
        launch {
            enter.animateTo(1f, tween(900, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
        delay(300)
        if (phase == BladePhase.EXIT) return@LaunchedEffect
        phase = BladePhase.BEAT
        delay(180)
        if (phase == BladePhase.EXIT) return@LaunchedEffect
        phase = BladePhase.EXTEND
        delay(420)
        if (phase == BladePhase.EXIT) return@LaunchedEffect
        // Settled (~900 ms in): hold countdown starts. A/B have
        // been live since arrival (interactive host only);
        // display-only overlay toasts never open the A/B
        // window — the foreground app keeps its input.
        phase = BladePhase.HOLD
        launch {
            holdProgress.animateTo(0f, tween(holdMs, easing = LinearEasing))
        }
        delay(holdMs.toLong())
        runExit()
    }

    LaunchedEffect(dismissRequest) {
        if (dismissRequest == event.id && phase != BladePhase.EXIT) runExit()
    }

    // Host handoff (Rift backgrounded mid-hold, or returned
    // mid-overlay): leaving composition must not leave a stale
    // A/B window pointing at a toast nobody is drawing.
    DisposableEffect(event.id) {
        onDispose {
            if (RiftToastBus.actionable.value?.id == event.id) {
                RiftToastBus.setActionable(null)
            }
        }
    }

    val p = enter.value
    val e = exit.value
    val exiting = phase == BladePhase.EXIT || e > 0f

    // Sliver fraction: grows out during the seed, full through
    // the beat/roll-out, then retracts linearly with the hold
    // countdown. Anchored to the right (screen-edge) end.
    val sliverFraction = when {
        exiting -> 0f
        phase == BladePhase.HOLD -> holdProgress.value
        else -> keyframed(p, 0f to 0f, 0.3f to 1f, 1f to 1f)
    }
    val sliverAlpha = 0.35f + 0.65f * sliverFraction
    // Sheet roll-out / roll-back: height unfolds beneath the
    // sliver after the beat; on exit it folds back up into it.
    val unfold = if (exiting) {
        keyframed(e, 0f to 1f, 1f to 0f)
    } else {
        keyframed(p, 0f to 0f, 0.53f to 0f, 1f to 1f)
    }
    val sheetAlpha = if (exiting) {
        keyframed(e, 0f to 1f, 0.55f to 1f, 1f to 0f)
    } else {
        keyframed(p, 0f to 0f, 0.53f to 0f, 0.72f to 1f, 1f to 1f)
    }
    val textAlpha = if (exiting) sheetAlpha else ((p - 0.62f) / 0.38f).coerceIn(0f, 1f)
    val hintAlpha = if (exiting) sheetAlpha else ((p - 0.74f) / 0.26f).coerceIn(0f, 1f)

    val themePack = com.overclocked.launcher.data.RiftThemeLive.pack
    // Default pack: the Edge Light sheet. Other theme packs keep
    // their Blade shape; sliver, countdown and roll apply to all.
    val toastShape = if (themePack.slots.blade == com.overclocked.launcher.data.ThemeBladeStyle.PARALLELOGRAM) {
        RoundedCornerShape(18.dp)
    } else {
        themedBladeShape(themePack)
    }

    val displayBody = event.points?.let { pts ->
        if (event.body.isBlank()) "+$pts Rift points" else "${event.body} · +$pts Rift points"
    } ?: event.body
    val actionLabel = when {
        // A installs the finished emulator APK.
        event.target is RiftToastTarget.InstallApk -> "Install"
        event.kind == RiftToastKind.TESTER_REPORT -> "Discord"
        event.kind == RiftToastKind.DISCORD || event.kind == RiftToastKind.RA_UNLOCK ||
            event.kind == RiftToastKind.MILESTONE -> "View"
        else -> "Open"
    }

    Column(modifier = modifier.width(fullWidthDp.dp)) {
        // The edge light: a glowing per-type sliver along the top
        // edge (coral #E05A4E for Radio; per-type accent else).
        // It unsheathes on arrival, then doubles as the countdown
        // timer, retracting and fading across the hold.
        Box(Modifier.fillMaxWidth().height(4.dp)) {
            if (sliverFraction > 0f) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width((fullWidthDp * sliverFraction).dp)
                        .height(4.dp)
                        .shadow(
                            10.dp,
                            RoundedCornerShape(999.dp),
                            clip = false,
                            ambientColor = colors.accent.copy(alpha = 0.65f * sliverAlpha),
                            spotColor = colors.accent.copy(alpha = 0.65f * sliverAlpha),
                        )
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.deep.copy(alpha = sliverAlpha),
                                    colors.accent.copy(alpha = sliverAlpha),
                                    Color.White.copy(alpha = sliverAlpha),
                                )
                            ),
                            RoundedCornerShape(999.dp),
                        )
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // The sheet: rolls out beneath the sliver, rolls back in
        // on fade/dismiss.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp * unfold)
                .graphicsLayer {
                    alpha = sheetAlpha
                    translationY = (1f - unfold) * (-8).dp.toPx()
                }
                .shadow(18.dp, toastShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = Color.Black.copy(alpha = 0.55f))
                .clip(toastShape)
                .background(
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFA2C273A),
                            0.62f to Color(0xFA18161F),
                            1f to Color(0xFA18161F),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 160f),
                    ),
                    toastShape,
                )
                .border(
                    if (bladeFocused) 2.dp else 1.dp,
                    if (bladeFocused) colors.accent else Color.White.copy(alpha = 0.10f),
                    toastShape,
                )
                .then(
                    if (interactive) {
                        Modifier
                            .focusRequester(bladeFocus)
                            .onFocusChanged { bladeFocused = it.isFocused }
                            .focusable()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type != KeyEventType.KeyDown || ev.nativeKeyEvent.repeatCount > 0) {
                                    return@onPreviewKeyEvent false
                                }
                                when (ev.key) {
                                    Key.ButtonA, Key.Enter, Key.DirectionCenter -> {
                                        if (event.target != RiftToastTarget.None) onOpen(event)
                                        RiftToastBus.requestDismiss(event.id)
                                        true
                                    }
                                    Key.ButtonB, Key.Back, Key.Escape -> {
                                        RiftToastBus.requestDismiss(event.id)
                                        true
                                    }
                                    else -> false
                                }
                            }
                            .clickable(
                            interactionSource = tapInteraction,
                            indication = null,
                        ) {
                            onOpen(event)
                            RiftToastBus.requestDismiss(event.id)
                        }
                    } else {
                        Modifier
                    }
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 18.dp, top = 13.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Per-type icon tile (Edge Light: rounded square,
                // replacing the old diamond orb).
                Box(
                    modifier = Modifier
                        .size(if (event.small) 44.dp else 52.dp)
                        .shadow(6.dp, RoundedCornerShape(14.dp), clip = false)
                        .background(
                            Brush.linearGradient(
                                listOf(colors.accent, colors.deep),
                                start = Offset(0f, 0f),
                                end = Offset(140f, 140f),
                            ),
                            RoundedCornerShape(14.dp),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    ToastTypeIcon(event)
                }
                Spacer(Modifier.width(15.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = textAlpha
                            translationY = (1f - textAlpha) * 9.dp.toPx()
                        },
                ) {
                    Text(
                        event.kicker.uppercase(),
                        style = mono(10.5f, 600, colors.accent, spacingEm = 0.14f),
                        maxLines = 1,
                    )
                    Text(
                        event.title,
                        style = sans(if (event.small) 15.5f else 17f, 700, Cc.Ink),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        displayBody,
                        style = sans(13.5f, 500, Color(0xFFB6B0C6), lineHeight = 1.35f),
                        maxLines = if (event.small) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // A/B hint pills; glyphs follow the button-style
                // setting via [ButtonGlyph]. B dismisses in the
                // hold phase whether or not A has a target.
                if (interactive && hintAlpha > 0f) {
                    Spacer(Modifier.width(12.dp))
                    Row(
                        modifier = Modifier.graphicsLayer {
                            alpha = hintAlpha
                            translationY = (1f - hintAlpha) * 9.dp.toPx()
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (event.target != RiftToastTarget.None) {
                            HintPill("A", actionLabel)
                            Spacer(Modifier.width(8.dp))
                        }
                        HintPill("B", "Dismiss")
                    }
                }
            }
        }
    }
}

@Composable
private fun HintPill(letter: String, label: String) {
    Row(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(start = 7.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonGlyph(letter, Color(0xFFF4F2F8), size = 21.dp, fontSp = 11.5f)
        Spacer(Modifier.width(7.dp))
        Text(label, style = sans(12.5f, 600, Color(0xFFCFC9DD)), maxLines = 1)
    }
}

@Composable
private fun ToastTypeIcon(event: RiftToastEvent) {
    when (event.kind) {
        RiftToastKind.DISCORD -> DiscordGlyph(Modifier.size(25.dp))
        RiftToastKind.RA_UNLOCK -> {
            val badge = rememberBadgeBitmap(event.badgeUrl)
            if (badge != null) {
                Image(
                    bitmap = badge,
                    contentDescription = "Achievement badge",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(3.dp)),
                )
            } else {
                AchievementGlyph(Modifier.size(34.dp))
            }
        }
        RiftToastKind.MILESTONE -> MilestoneGlyph(Modifier.size(34.dp))
        RiftToastKind.DOWNLOAD -> DownloadGlyph(Modifier.size(25.dp))
        RiftToastKind.DRIVER_UPDATE -> DriverGlyph(Modifier.size(25.dp))
        RiftToastKind.EMULATOR_UPDATE -> EmulatorGlyph(Modifier.size(25.dp))
        // C Upgrade spark (Chris's pick): a sharp four-point spark
        // with a small diamond off its shoulder.
        RiftToastKind.APP_UPDATE -> UpgradeSparkGlyph(Modifier.size(30.dp))
        // Tester report: clipboard glyph (report copied, paste-ready).
        RiftToastKind.TESTER_REPORT -> TesterReportGlyph(Modifier.size(25.dp))
        // Radio: equalizer bars, same glyph family as the pill segment.
        RiftToastKind.RADIO -> RadioToastGlyph(Modifier.size(25.dp))
    }
}

/** Four equalizer bars — the Radio pill's glyph, for rating and pack toasts. */
@Composable
private fun RadioToastGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val barWidth = size.width / 7f
        val heights = listOf(0.45f, 0.9f, 0.65f, 1f)
        heights.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            drawRoundRect(
                color = Color(0xFF7DD87D),
                topLeft = Offset(x = index * barWidth * 2f, y = size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/** Clipboard with a check — the tester report landed on the clipboard. */
@Composable
private fun TesterReportGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.2.dp.toPx()
        // Clipboard board.
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, h * 0.14f),
            size = Size(w * 0.52f, h * 0.74f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = stroke),
        )
        // Clip tab.
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.38f, h * 0.06f),
            size = Size(w * 0.24f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            style = Stroke(width = stroke),
        )
        // Check mark.
        val check = Path().apply {
            moveTo(w * 0.36f, h * 0.52f)
            lineTo(w * 0.47f, h * 0.64f)
            lineTo(w * 0.66f, h * 0.38f)
        }
        drawPath(check, Color.White, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The achievement's own badge art, loaded once (disk-cached). */
@Composable
private fun rememberBadgeBitmap(url: String?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, url) {
        value = if (url == null) null else withContext(Dispatchers.IO) {
            RemoteImageCache.bitmap(context, url, 128)?.asImageBitmap()
        }
    }
    return bitmap
}

private fun polygonPath(points: List<Pair<Float, Float>>, scale: Float): Path = Path().apply {
    points.forEachIndexed { index, (x, y) ->
        if (index == 0) moveTo(x * scale, y * scale) else lineTo(x * scale, y * scale)
    }
    close()
}

/** Discord: chat bubble with three dots (mockup SVG, 24 viewBox). */
@Composable
private fun DiscordGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bubble = Path().apply {
            moveTo(21f * s, 12f * s)
            arcTo(Rect(5f * s, 4f * s, 21f * s, 20f * s), 0f, 140f, false)
            lineTo(4f * s, 20f * s)
            lineTo(6.3f * s, 17.1f * s)
            arcTo(Rect(5f * s, 4f * s, 21f * s, 20f * s), 140f, 220f, false)
            close()
        }
        drawPath(bubble, Color.White, style = stroke)
        for (cx in listOf(8.5f, 12f, 15.5f)) {
            drawCircle(Color.White, radius = 1.5f * s, center = Offset(cx * s, 12f * s))
        }
    }
}

/** RA fallback badge art (mockup SVG, 32 viewBox) while real art loads. */
@Composable
private fun AchievementGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 32f
        drawRoundRect(
            Color(0xFF241536),
            topLeft = Offset(2f * s, 2f * s),
            size = Size(28f * s, 28f * s),
            cornerRadius = CornerRadius(3f * s),
        )
        drawRoundRect(
            Color(0xFFF5C451),
            topLeft = Offset(2f * s, 2f * s),
            size = Size(28f * s, 28f * s),
            cornerRadius = CornerRadius(3f * s),
            style = Stroke(width = 2f * s),
        )
        drawPath(polygonPath(listOf(16f to 5f, 23f to 12f, 16f to 27f, 9f to 12f), s), Color(0xFFF5C451))
        drawPath(polygonPath(listOf(16f to 8.5f, 20f to 12.5f, 16f to 22f, 12f to 12.5f), s), Color(0xFFB07F14))
        drawPath(polygonPath(listOf(16f to 5f, 23f to 12f, 9f to 12f), s), Color(0xFFFDE68A))
        drawRect(Color.White, topLeft = Offset(5f * s, 6f * s), size = Size(2.4f * s, 2.4f * s))
        drawRect(Color.White, topLeft = Offset(24.5f * s, 20f * s), size = Size(2.4f * s, 2.4f * s))
        drawRect(Color(0xFFC26FD4), topLeft = Offset(6f * s, 23f * s), size = Size(2f * s, 2f * s))
    }
}

/** Milestone: lavender shield-and-star badge (mockup SVG, 32 viewBox). */
@Composable
private fun MilestoneGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 32f
        val shield = Path().apply {
            moveTo(16f * s, 3f * s)
            lineTo(25.5f * s, 6.2f * s)
            lineTo(25.5f * s, 15f * s)
            cubicTo(25.5f * s, 21.2f * s, 21.5f * s, 25.6f * s, 16f * s, 28.5f * s)
            cubicTo(10.5f * s, 25.6f * s, 6.5f * s, 21.2f * s, 6.5f * s, 15f * s)
            lineTo(6.5f * s, 6.2f * s)
            close()
        }
        drawPath(shield, Color(0xFF2A1638))
        drawPath(shield, Color(0xFFE9C8FF), style = Stroke(width = 1.8f * s, join = StrokeJoin.Round))
        drawPath(
            polygonPath(
                listOf(
                    16f to 8.5f, 18.2f to 13.6f, 23.7f to 14f, 19.5f to 17.6f, 20.8f to 23f,
                    16f to 20f, 11.2f to 23f, 12.5f to 17.6f, 8.3f to 14f, 13.8f to 13.6f,
                ), s,
            ),
            Color(0xFFF5C451),
        )
    }
}

/** Download complete: check over a tray (mockup SVG, 24 viewBox). */
@Composable
private fun DownloadGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(Color.White, Offset(7.5f * s, 9.5f * s), Offset(10.7f * s, 12.7f * s), strokeWidth = 2.3f * s, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(10.7f * s, 12.7f * s), Offset(16.7f * s, 6f * s), strokeWidth = 2.3f * s, cap = StrokeCap.Round)
        val tray = Path().apply {
            moveTo(4f * s, 16.5f * s)
            lineTo(4f * s, 18.5f * s)
            quadraticBezierTo(4f * s, 21f * s, 6.5f * s, 21f * s)
            lineTo(17.5f * s, 21f * s)
            quadraticBezierTo(20f * s, 21f * s, 20f * s, 18.5f * s)
            lineTo(20f * s, 16.5f * s)
        }
        drawPath(tray, Color.White, style = stroke)
    }
}

/** Driver update: chip with a bolt through it (mockup SVG, 24 viewBox). */
@Composable
private fun DriverGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for ((x1, y1, x2, y2) in listOf(
            listOf(9f, 2.8f, 9f, 5.8f), listOf(15f, 2.8f, 15f, 5.8f),
            listOf(9f, 18.2f, 9f, 21.2f), listOf(15f, 18.2f, 15f, 21.2f),
            listOf(2.8f, 9f, 5.8f, 9f), listOf(2.8f, 15f, 5.8f, 15f),
            listOf(18.2f, 9f, 21.2f, 9f), listOf(18.2f, 15f, 21.2f, 15f),
        )) {
            drawLine(Color.White, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        }
        drawRoundRect(
            Color.White,
            topLeft = Offset(6f * s, 6f * s),
            size = Size(12f * s, 12f * s),
            cornerRadius = CornerRadius(2.5f * s),
            style = stroke,
        )
        drawPath(
            polygonPath(
                listOf(13.2f to 8.2f, 10f to 13f, 12.1f to 13f, 10.8f to 16.4f, 15f to 11.2f, 12.8f to 11.2f), s,
            ),
            Color.White,
        )
    }
}

/** Emulator update: handheld (mockup SVG, 24 viewBox). */
@Composable
private fun EmulatorGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            Color.White,
            topLeft = Offset(2f * s, 6f * s),
            size = Size(20f * s, 12.5f * s),
            cornerRadius = CornerRadius(4.5f * s),
            style = stroke,
        )
        drawRoundRect(
            Color.White,
            topLeft = Offset(8f * s, 9f * s),
            size = Size(7f * s, 6.5f * s),
            cornerRadius = CornerRadius(1.2f * s),
            style = stroke,
        )
        drawLine(Color.White, Offset(5.2f * s, 10.2f * s), Offset(5.2f * s, 14.2f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(3.4f * s, 12.2f * s), Offset(7f * s, 12.2f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawCircle(Color.White, radius = 1.5f * s, center = Offset(18.6f * s, 10.4f * s))
        drawCircle(Color.White, radius = 1.5f * s, center = Offset(20.2f * s, 13f * s))
    }
}

/** App update: C Upgrade spark (mockup SVG, 24 viewBox, filled). */
@Composable
private fun UpgradeSparkGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        drawPath(
            polygonPath(
                listOf(
                    10.8f to 3.8f, 13f to 10.6f, 19.8f to 13f, 13f to 15.4f,
                    10.8f to 22.2f, 8.6f to 15.4f, 1.8f to 13f, 8.6f to 10.6f,
                ), s,
            ),
            Color.White,
        )
        drawPath(
            polygonPath(
                listOf(18.8f to 2.6f, 20.7f to 4.9f, 18.8f to 7.2f, 16.9f to 4.9f), s,
            ),
            Color.White,
        )
    }
}
