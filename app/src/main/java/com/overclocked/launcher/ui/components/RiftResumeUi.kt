package com.overclocked.launcher.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.data.PlaySession
import com.overclocked.launcher.data.ResumeLogic
import com.overclocked.launcher.data.ResumeMath
import com.overclocked.launcher.data.RunningState
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rift Resume UI (0.6.0 track): the Cracked Edge running
 * indicator, the Resume chip, and the Through the Tear dive
 * overlay — copied from the approved mockup
 * (rift-resume-portal-mockups, locked Dec 14, 2026): four
 * corner cracks reaching toward the middle with
 * the artwork center most intact, energy pulsing inward on a
 * 2.8 s loop, and a ~700 ms dive through the middle of the
 * artwork (seal ~650 ms on return). All geometry/timing math
 * lives in [ResumeMath]; this file only maps it to pixels.
 */

/**
 * The Resume colorway, derived from the user's accent (Chris,
 * Dec 19, 2026): Energy is the accent itself, Edge/Hot step
 * toward white, Deep/Void/VoidFill step toward black, Core
 * stays white. Every Resume surface — cracks, chip, dive
 * portal, overlay veil — reads this palette, so switching the
 * accent in Settings recolors the whole Resume system at
 * once. Geometry and timing are untouched; only the paint
 * follows the accent.
 */
data class RiftResumePalette(
    val Core: Color,
    val Hot: Color,
    val Energy: Color,
    val Edge: Color,
    val Deep: Color,
    val Void: Color,
    val VoidFill: Color,
)

/** The accent-derived Resume palette for a plain accent color (View overlays use this too). */
fun riftResumePalette(accent: Color): RiftResumePalette = RiftResumePalette(
    Core = Color.White,
    Hot = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.75f),
    Energy = accent,
    Edge = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.35f),
    Deep = androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.45f),
    Void = androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.88f),
    VoidFill = androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.94f),
)

/** The live Resume palette, following [LocalAccentColor]. */
@Composable
fun rememberRiftResumeColors(): RiftResumePalette {
    val accent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
    return remember(accent) { riftResumePalette(accent) }
}

/**
 * Shared resume UI state, owned by MainActivity and provided
 * to tiles through [LocalResumeUi]. Tiles read [session] /
 * [runningState] to decide whether to wear the indicator, and
 * report their root bounds so the dive knows where the tapped
 * artwork sits.
 */
class ResumeUiState {
    var session by mutableStateOf<PlaySession?>(null)
    var runningState by mutableStateOf(RunningState.UNKNOWN)

    /** targetKey ("game:<id>" / "app:<pkg>") -> tile bounds in root px. */
    val tileBounds = androidx.compose.runtime.mutableStateMapOf<String, Rect>()

    var rootSize by mutableStateOf(IntSize.Zero)

    // Seal (suspend): plays on the tile of the game just left.
    // Driven by a start timestamp set synchronously in the
    // ON_RESUME observer, so the first composed frame already
    // shows seal t=0 (no static-home flash before the seal).
    var sealTargetKey by mutableStateOf<String?>(null)
    var sealPackage by mutableStateOf<String?>(null)
    var sealStartMs by mutableStateOf(0L)

    /**
     * Fix #4: uptime when the sealing tile first composed on
     * screen and the seal animation actually started. The
     * seal clock runs from here, not from [sealStartMs]
     * (arm time): #116's seal "played" during the Home
     * transition and Chris never saw it. 0 = armed but not
     * yet visible (tile on another home page); MainActivity
     * expires the seal after
     * [ResumeLogic.SEAL_VISIBLE_WINDOW_MS] unseen.
     */
    var sealVisibleStartMs by mutableStateOf(0L)

    /**
     * Target key of the session Rift was in when it last
     * paused (recorded on ON_PAUSE while the session was not
     * yet suspended). The seal arms on regain whenever this
     * names the still-tracked session — evidence Rift was
     * left from inside the game — independent of how any
     * resume attempt in between turned out.
     */
    var leftSessionKey by mutableStateOf<String?>(null)

    /**
     * Fix #3 leave-time snapshot (target, task, wasSuspended)
     * captured at launch, at dive start, and on ON_PAUSE
     * while unsuspended. The seal arms from this snapshot
     * alone; [leftSessionKey] is kept in sync for the older
     * call sites.
     */
    var leaveSnapshot by mutableStateOf<ResumeLogic.LeaveSnapshot?>(null)

    /**
     * Target key of the last session positively verified
     * ALIVE. Cracks stay painted for it while a later
     * resolution reads UNKNOWN — death must be positively
     * confirmed before the indicator (which Chris verified
     * perfect in #113) disappears.
     */
    var lastAliveTargetKey by mutableStateOf<String?>(null)

    /** Camera layer origin in root px (for dive-local math). */
    var rootOffset by mutableStateOf(Offset.Zero)

    /** Dive overlay origin in root px. Bounds are converted with this, not the camera layer. */
    var overlayOffset by mutableStateOf(Offset.Zero)

    /** Hero bounds in root px, kept so the dive crop can use window pixels. */
    var diveRootBounds by mutableStateOf<Rect?>(null)

    // Dive (resume): Through the Tear, t 0 -> 1.
    var diveActive by mutableStateOf(false)
    var diveTargetKey by mutableStateOf<String?>(null)
    var diveBounds by mutableStateOf<Rect?>(null)
    var diveFired by mutableStateOf(false)
    val diveProgress = Animatable(0f)

    /**
     * Dive hold: after the dive reaches t=1, the veil
     * holds over Android's task transition until the game
     * has held the foreground for a 450 ms settle, bounded
     * by a 1200 ms cap (MainActivity drives the hold).
     * The primary veil is now the TYPE_APPLICATION_OVERLAY
     * window in [DiveVeilOverlay] — the slide plays under
     * it; this in-window veil ([drawDive] while true) is
     * the fallback when overlay permission is missing.
     * [diveFade] then fades the in-window overlay out over
     * ~120 ms before the dive state clears. Additive only:
     * liveness, paint, seal-arming, fold, and
     * bring-forward never read these.
     */
    var diveHolding by mutableStateOf(false)
    var diveHoldStartMs by mutableStateOf(0L)
    val diveFade = Animatable(1f)

    /** Elapsed launch time in ms, driven by the dive clock. */
    var diveElapsedMs by mutableStateOf(0f)
    var diveSeed by mutableStateOf("")
    var diveVariant by mutableStateOf(IndicatorVariant.FULL)
    var diveRadiusPx by mutableStateOf(12f)
    var diveUnit by mutableStateOf(1f)
    var diveFocus0 by mutableStateOf(1f)
    var diveCapturing by mutableStateOf(false)
    var diveHome by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    var diveArt by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    var diveOverlayLive by mutableStateOf(false)
    var diveReduced by mutableStateOf(false)
    var diveHasOverlay by mutableStateOf(false)

    private val exitStartedMs = androidx.compose.runtime.mutableStateMapOf<String, Long>()
    private val lastPainted = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    /**
     * True when [targetKey] is the tracked still-running
     * session. Requires positive liveness (ALIVE): the cracks
     * promise a resume, and resume now requires ALIVE too —
     * UNKNOWN cold-launches, so it must not wear the cracks.
     */
    fun isRunning(targetKey: String?): Boolean {
        val s = session ?: return false
        if (targetKey == null || targetKey != s.targetKey) return false
        return runningState == RunningState.ALIVE
    }

    /** True when [pkg] is the tracked session's package (All Apps / pinned apps). */
    fun isRunningPackage(pkg: String?): Boolean {
        val s = session ?: return false
        if (pkg == null || pkg != s.packageName) return false
        return runningState == RunningState.ALIVE
    }

    /**
     * Whether the cracked-edge indicator (which also carries
     * the seal animation) should compose for this tile: the
     * session reads ALIVE, or its seal is playing. The seal
     * arms from left-session evidence before liveness
     * resolves, so gating the indicator on ALIVE alone hid
     * the seal whenever the regain re-check had not landed
     * ALIVE yet (Chris's Dec 15 re-test: no cracks, no seal).
     * The Resume chip stays ALIVE-gated via [isRunning] —
     * the chip promises a resume; the seal does not.
     */
    fun indicatorVisible(targetKey: String?, pkg: String?): Boolean {
        val painted = isRunning(targetKey) || isRunningPackage(pkg) || sealStartFor(targetKey, pkg) > 0L ||
            cracksPainted(targetKey, pkg)
        val key = targetKey ?: pkg?.let { "app:$it" } ?: return painted
        val now = android.os.SystemClock.uptimeMillis()
        if (painted) {
            lastPainted[key] = true
            exitStartedMs.remove(key)
            return true
        }
        if (lastPainted[key] == true && exitStartedMs[key] == null) {
            exitStartedMs[key] = now
        }
        val started = exitStartedMs[key] ?: return false
        if (now - started < 450L) return true
        lastPainted[key] = false
        exitStartedMs.remove(key)
        return false
    }

    fun indicatorClosing(targetKey: String?, pkg: String?): Boolean {
        val key = targetKey ?: pkg?.let { "app:$it" } ?: return false
        return exitStartedMs[key] != null
    }

    /**
     * Cracks stay painted while the session's death is
     * unconfirmed. Fix #4 ([ResumeLogic.shouldPaintCracks]):
     * a suspended session paints unless DEAD is positively
     * confirmed. #116 also required ALIVE or a prior ALIVE
     * verdict — on Chris's Odin both tiers were blind (Tier 1
     * snapshot NoSuchMethodException, Tier 2 zero events), so
     * neither ever landed and the cracks unpainted ~1 s
     * after Home when the seal cleared, while the game sat
     * alive in Recents. Folding ends the session, which
     * unpaints by itself; UNKNOWN never unpaints.
     */
    fun cracksPainted(targetKey: String?, pkg: String?): Boolean {
        val s = session ?: return false
        val identityMatches = (targetKey != null && targetKey == s.targetKey) ||
            (pkg != null && pkg == s.packageName)
        if (!identityMatches) return false
        return ResumeLogic.shouldPaintCracks(
            suspended = s.suspendedAtEpochMs > 0L,
            state = runningState,
        )
    }

    /** Seal start timestamp for this tile, or 0 when it is not sealing. */
    fun sealStartFor(targetKey: String?, pkg: String?): Long =
        if ((targetKey != null && targetKey == sealTargetKey) ||
            (pkg != null && pkg == sealPackage)
        ) sealStartMs else 0L

    /**
     * Dive focus in camera-layer-local px. [diveBounds] is
     * captured in root px and converted at dive start, so the
     * stored bounds (and this focus) are already local to the
     * scaled layer and its sibling overlay.
     */
    fun diveFocus(): Offset {
        val b = diveBounds
        return if (b != null) b.center
        else Offset(rootSize.width / 2f, rootSize.height / 2f)
    }

    /** Convert root-px tile bounds to camera-layer-local px. */
    fun localBounds(rootBounds: Rect?): Rect? =
        rootBounds?.translate(-rootOffset.x, -rootOffset.y)

    /** Convert root-px hero bounds into the dive overlay's own origin. */
    fun overlayBounds(rootBounds: Rect?): Rect? =
        rootBounds?.translate(-overlayOffset.x, -overlayOffset.y)

    fun diveInProgress(): Boolean = diveActive || diveCapturing

    /**
     * Arm the launch overlay immediately. Pre-#247 set
     * [diveActive] on the tap itself, so the first frame
     * already showed the dive. Capture may still run, but
     * it must not keep the overlay hidden.
     */
    fun beginResumeDive(targetKey: String, rootBounds: Rect?) {
        diveTargetKey = targetKey
        diveRootBounds = rootBounds
        diveBounds = overlayBounds(rootBounds)
        diveFired = false
        diveSeed = targetKey
        diveCapturing = true
        diveActive = true
        diveElapsedMs = 0f
        diveHolding = false
        diveOverlayLive = false
    }

    /** Clear every dive field when Rift returns, including a capture that never finished. */
    fun clearDiveState() {
        diveActive = false
        diveCapturing = false
        diveFired = false
        diveHolding = false
        diveOverlayLive = false
        diveTargetKey = null
        diveBounds = null
        diveRootBounds = null
        diveHome = null
        diveArt = null
        diveElapsedMs = 0f
    }
}

val LocalResumeUi = staticCompositionLocalOf<ResumeUiState?> { null }

/** Report this tile's root bounds for the dive origin. */
@Composable
fun Modifier.registerResumeTile(targetKey: String): Modifier {
    val state = LocalResumeUi.current ?: return this
    return this.onGloballyPositioned { coords ->
        state.tileBounds[targetKey] = coords.boundsInRoot()
    }
}

/** True when motion should be reduced (Rift setting or system animator scale 0). */
@Composable
fun rememberResumeMotionReduced(): Boolean {
    val context = LocalContext.current
    val reduceEffects = LocalReduceEffects.current
    val systemReduced = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    return reduceEffects || systemReduced
}

// ---------------------------------------------------------------------
// Cracked Edge indicator
// ---------------------------------------------------------------------

private fun polylinePath(
    points: List<Pair<Float, Float>>,
    sx: Float,
    sy: Float,
    close: Boolean = false,
): Path = Path().apply {
    points.forEachIndexed { i, (x, y) ->
        if (i == 0) moveTo(x * sx, y * sy) else lineTo(x * sx, y * sy)
    }
    if (close) close()
}

/** Corner-anchored uniform mapping for wide banner surfaces. */
private fun polylinePathAnchored(
    points: List<Pair<Float, Float>>,
    w: Float,
    h: Float,
): Path = Path().apply {
    points.forEachIndexed { i, (x, y) ->
        val (px, py) = ResumeMath.crackPoint(x, y, w, h)
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
}

/** Indicator density: full mockup on tiles, hero on the wide banner, icons on apps. */
enum class IndicatorVariant { FULL, BANNER, ICON }

/** Frozen presentation for Paparazzi and reduced-motion stills. */
data class ResumePreview(
    val timeSec: Float? = null,
    val focus: Float? = null,
    val progress: Float? = null,
    val reduced: Boolean = false,
    val launchMs: Float? = null,
)

val LocalResumePreview = staticCompositionLocalOf<ResumePreview?> { null }

internal object ResumeFrameClock {
    val timeSec = androidx.compose.runtime.mutableFloatStateOf(0f)
    @Volatile private var started = false
    fun ensure() {
        if (started) return
        started = true
        val choreographer = android.view.Choreographer.getInstance()
        val start = android.os.SystemClock.uptimeMillis()
        val cb = object : android.view.Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                timeSec.floatValue = (android.os.SystemClock.uptimeMillis() - start) / 1000f
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(cb)
    }
}

private fun DrawScope.strokePath(path: Path, color: Color, width: Float, alpha: Float = 1f) {
    if (alpha <= 0f || width <= 0f) return
    drawPath(
        path = path,
        color = color,
        alpha = alpha.coerceIn(0f, 1f),
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/** Draw the [startFrac]..[endFrac] length segment of [path]. */
private fun DrawScope.strokeSegment(
    path: Path,
    startFrac: Float,
    endFrac: Float,
    color: Color,
    width: Float,
    alpha: Float,
) {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val len = measure.length
    if (len <= 0f) return
    val start = (startFrac * len).coerceIn(0f, len)
    val end = (endFrac * len).coerceIn(0f, len)
    if (end <= start) return
    val segment = Path()
    if (measure.getSegment(start, end, segment, true)) {
        strokePath(segment, color, width, alpha)
    }
}

/**
 * The four-corner Cracked Edge: fractured frame, main cracks in
 * from each corner with branches and hairlines, light leaking
 * strongest at the corners, artwork center most intact, and a
 * soft pulse of light running each crack inward on a 2.8 s
 * loop (all four converging, a rest, a faint center glow).
 * [sealProgress] < 1 plays the suspend seal: cracks draw in
 * from the corners as the surface re-forms.
 */
@Composable
fun RunningIndicator(
    modifier: Modifier = Modifier,
    sealStartMs: Long = 0L,
    variant: IndicatorVariant = IndicatorVariant.FULL,
    focused: Boolean = false,
    seed: String = "",
    cornerRadiusPx: Float = 0f,
    targetKey: String? = null,
    packageName: String? = null,
) {
    val context = LocalContext.current
    val preview = LocalResumePreview.current
    val reduced = preview?.reduced == true || rememberResumeMotionReduced()
    val resumeState = LocalResumeUi.current
    var visible by remember { mutableStateOf(true) }
    val closing = resumeState?.indicatorClosing(targetKey, packageName) == true
    val diveSource = resumeState != null &&
        (resumeState.diveCapturing || resumeState.diveActive) &&
        (
            (targetKey != null && targetKey == resumeState.diveTargetKey) ||
                (targetKey == null && seed.isNotBlank() && seed == resumeState.diveSeed)
            )
    val density = androidx.compose.ui.platform.LocalDensity.current
    val unit = canvasScale() * density.density
    ResumeFrameClock.ensure()

    // Fix #4 seal visibility gate: the seal clock starts at
    // the first frame this tile is actually composed on
    // screen, not at arm time. #116 started the 650 ms
    // draw-in at ON_RESUME + 120 ms; the Home transition and
    // the ~2.3 s liveness resolution consumed it before
    // Chris could see anything (diagnostics: seal-played
    // elapsedMs=2324, no animation seen). The tile reports
    // its visible start to the shared state so MainActivity
    // clears the seal only after it has visibly played; a
    // tile on another home page starts its seal when paged
    // to, within the visible window.
    var sealVisibleStartMs by remember(sealStartMs) { mutableStateOf(0L) }
    var sealNowMs by remember(sealStartMs) { mutableStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(sealStartMs) {
        if (sealStartMs > 0L) {
            // Wait for the first on-screen frame.
            while (sealVisibleStartMs == 0L) {
                androidx.compose.runtime.withFrameMillis { frameMs ->
                    if (visible) sealVisibleStartMs = frameMs
                }
            }
            if (resumeState != null && resumeState.sealStartMs == sealStartMs) {
                resumeState.sealVisibleStartMs = sealVisibleStartMs
                com.overclocked.launcher.data.ResumeDiagnostics.record(
                    "seal-visible",
                    "armedAt=$sealStartMs visibleAt=$sealVisibleStartMs " +
                        "target=${resumeState.sealTargetKey}",
                )
            }
            sealNowMs = sealVisibleStartMs
            while (sealNowMs - sealVisibleStartMs < ResumeMath.SEAL_MS) {
                androidx.compose.runtime.withFrameMillis { sealNowMs = it }
            }
        }
    }
    val entrance = when {
        preview?.progress != null -> preview.progress
        sealStartMs <= 0L || reduced -> 1f
        sealVisibleStartMs == 0L -> 0f
        else -> ((sealNowMs - sealVisibleStartMs).toFloat() / ResumeMath.SEAL_MS).coerceIn(0f, 1f)
    }
    var exitProgress by remember(closing) { mutableStateOf(if (closing) 1f else 1f) }
    androidx.compose.runtime.LaunchedEffect(closing, reduced) {
        if (!closing) {
            exitProgress = 1f
            return@LaunchedEffect
        }
        if (reduced) {
            exitProgress = 0f
            return@LaunchedEffect
        }
        val start = android.os.SystemClock.uptimeMillis()
        while (true) {
            val t = ((android.os.SystemClock.uptimeMillis() - start) / 450f).coerceIn(0f, 1f)
            exitProgress = 1f - t
            if (t >= 1f) break
            androidx.compose.runtime.withFrameMillis { }
        }
    }
    var focusAnim by remember { mutableStateOf(if (focused) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(focused, reduced, preview?.focus) {
        val target = preview?.focus ?: if (focused) 1f else 0f
        if (reduced || preview?.focus != null) {
            focusAnim = target
            return@LaunchedEffect
        }
        val from = focusAnim
        val start = android.os.SystemClock.uptimeMillis()
        while (true) {
            val u = ((android.os.SystemClock.uptimeMillis() - start) / 240f).coerceIn(0f, 1f)
            focusAnim = from + (target - from) * SplitEdgeFracture.inOut(u)
            if (u >= 1f) break
            androidx.compose.runtime.withFrameMillis { }
        }
    }
    val colors = rememberRiftResumeColors()
    val phase = remember(seed, targetKey, packageName) {
        val key = seed.ifBlank { targetKey ?: packageName ?: variant.name }
        ((key.hashCode() and 0x7fffffff) % 600) / 1000f + 0.7f
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { coords ->
            val metrics = context.resources.displayMetrics
            val b = coords.boundsInWindow()
            visible = b.right > 0f && b.bottom > 0f &&
                b.left < metrics.widthPixels && b.top < metrics.heightPixels
        },
    ) {
        if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) return@BoxWithConstraints
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        if (w <= 1f || h <= 1f) return@BoxWithConstraints
        val tier = SplitEdgeFracture.tierFor(variant, minOf(w, h), unit)
        val radius = if (cornerRadiusPx > 0f) cornerRadiusPx else when (tier.name) {
            SplitEdgeFracture.TierName.ICON -> 24f * unit
            SplitEdgeFracture.TierName.MINI -> 16f * unit
            else -> 12f * unit
        }
        val pad = tier.pad
        val progress = (preview?.progress ?: if (closing) exitProgress else entrance).coerceIn(0f, 1f)
        val focus = (preview?.focus ?: focusAnim).coerceIn(0f, 1f)
        val pulseOn = variant == IndicatorVariant.BANNER || focused
        val itemSeed = seed.ifBlank { targetKey ?: packageName ?: "rift" }
        Canvas(
            Modifier
                .align(Alignment.Center)
                // requiredSize ignores the parent's max constraints so the
                // padded canvas can overflow. A plain size() was coerced
                // back to the tile, then origin pad shifted the cracks
                // down and to the right of the art.
                .requiredSize(
                    with(density) { (w + pad * 2f).toDp() },
                    with(density) { (h + pad * 2f).toDp() },
                ),
        ) {
            if (diveSource && preview == null) return@Canvas
            if (!visible && preview == null) return@Canvas
            // Read the shared clock in the draw phase so the traveling
            // pulse keeps moving even when composition is otherwise idle.
            val timeSec = preview?.timeSec ?: ResumeFrameClock.timeSec.floatValue
            val geo = SplitEdgeFracture.geometry(w, h, radius, tier, itemSeed, unit)
            SplitEdgeFracture.drawIdle(
                scope = this,
                geo = geo,
                colors = colors,
                progress = progress,
                focus = focus,
                timeSec = timeSec,
                phase = phase,
                reduced = reduced || preview?.reduced == true,
                pulseEnabled = pulseOn && !reduced && preview?.reduced != true,
                originX = pad,
                originY = pad,
                closing = closing,
            )
        }
    }
}

// ---------------------------------------------------------------------
// Resume chip
// ---------------------------------------------------------------------

private val ResumeChipShape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path().apply {
            moveTo(size.width * 0.09f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width * 0.91f, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * The focused running tile's chip: slanted Deep->Energy pill,
 * white A disc, italic "Resume" — bottom-centered at 5.5% of
 * the tile height (mockup .resume-chip).
 */
@Composable
fun ResumeChip(modifier: Modifier = Modifier, compact: Boolean = false) {
    val colors = rememberRiftResumeColors()
    BoxWithConstraints(modifier) {
        val bottomPad = maxHeight * 0.055f
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPad)
                .shadow(4.dp, ResumeChipShape)
                .clip(ResumeChipShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(colors.Deep, colors.Energy),
                    ),
                )
                .padding(
                    horizontal = if (compact) 8.dp else 14.dp,
                    vertical = if (compact) 3.dp else 5.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 13.dp else 17.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "A",
                    color = colors.Deep,
                    fontSize = if (compact) 8.sp else 11.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            Text(
                "Resume",
                color = Color.White,
                fontSize = if (compact) 9.sp else 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
            )
        }
    }
}

// ---------------------------------------------------------------------
// Through the Tear dive overlay
// ---------------------------------------------------------------------

/**
 * Full-screen dive overlay. The home surface itself is scaled
 * by MainActivity's root graphicsLayer (camera push into the
 * tile center); this overlay draws the dim, the jagged opening
 * (void + energy fill), the flaring corner cracks outside the
 * opening, the ring, vignette, and bloom — mockup renderDive.
 * Android cannot reveal the other app's window through the
 * ring, so the opening shows the rift void until the resume
 * intent fires at t=0.86 and the game window takes over.
 */
@Composable
fun ResumeDiveOverlay(state: ResumeUiState) {
    if (!state.diveActive) return
    // Keep the in-window scene up even after the system veil
    // attaches. Hiding it here made the launch animation vanish
    // whenever the overlay failed to draw on device.
    val colors = rememberRiftResumeColors()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val unit = if (state.diveUnit > 0.01f) state.diveUnit else canvasScale() * density.density
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { state.overlayOffset = it.positionInRoot() }
            .alpha(state.diveFade.value)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .onPreviewKeyEvent { true },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawLaunchScene(state, colors, unit)
        }
    }
}

internal fun DrawScope.drawLaunchScene(state: ResumeUiState, colors: RiftResumePalette, unit: Float) {
    val bounds = state.diveBounds ?: Rect(0f, 0f, size.width, size.height)
    val variant = state.diveVariant
    val tier = SplitEdgeFracture.tierFor(variant, minOf(bounds.width, bounds.height), unit)
    val radius = if (state.diveRadiusPx > 0f) state.diveRadiusPx else 12f * unit
    val seed = state.diveSeed.ifBlank { state.diveTargetKey ?: "rift" }
    val geo = SplitEdgeFracture.geometry(bounds.width, bounds.height, radius, tier, seed, unit)
    val prepared = ResumeLaunch.prepare(geo, seed)
    val ms = state.diveElapsedMs
    ResumeLaunch.draw(
        scope = this,
        ms = ms,
        colors = colors,
        prepared = prepared,
        start = bounds,
        screen = size,
        unit = unit,
        focus0 = state.diveFocus0,
        home = state.diveHome,
        art = state.diveArt,
        reduced = state.diveReduced,
        revealApp = ms >= ResumeMath.DIVE_MS,
    )
}

private fun DrawScope.drawDive(state: ResumeUiState, colors: RiftResumePalette) {
    val t = state.diveProgress.value.coerceIn(0f, 1f)
    if (t < 0f) return
    val w = size.width
    val h = size.height
    val unit = w / 100f
    val focus = state.diveFocus()
    val scale = ResumeMath.diveScale(t)
    val mix = ResumeMath.diveMix(t)
    val cx = focus.x + (w / 2f - focus.x) * mix
    val cy = focus.y + (h / 2f - focus.y) * mix
    val center = Offset(cx, cy)

    // Dim the home surface (mockup brightness track).
    drawRect(Color.Black, alpha = 1f - ResumeMath.diveBright(t))

    // Dive hold (in-window fallback veil): at t=1 the
    // ring, vignette, and bloom tracks have all faded to
    // 0, leaving only the 50% dim over the 5.4x-pushed
    // surface. While the hold covers Android's task
    // transition, deepen that end frame with a steady
    // veil (~88% total darkness) so the outgoing window
    // reads as the dive's dark end state through the
    // slide instead of a half-lit home surface. The
    // overlay veil (DiveVeilOverlay) is opaque and sits
    // above the slide; this one cannot, so it leans as
    // dark as the dive end-state allows.
    if (state.diveHolding) {
        drawRect(Color.Black, alpha = 0.75f)
    }

    // Jagged opening in the middle of the artwork.
    val rx = ResumeMath.diveRx(t) * unit
    val ry = ResumeMath.diveRy(t) * unit
    val ring = Path().apply {
        ResumeMath.DIVE_RING.forEachIndexed { i, (deg, factor) ->
            val rad = Math.toRadians(deg.toDouble())
            val x = cx + (cos(rad) * rx * factor).toFloat()
            val y = cy + (sin(rad) * ry * factor).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    val ringAlpha = ResumeMath.diveRingAlpha(t)
    if (ringAlpha > 0f) {
        drawPath(ring, colors.VoidFill, alpha = ringAlpha)
        drawPath(
            ring, colors.Energy,
            alpha = ResumeMath.diveFillAlpha(t), blendMode = BlendMode.Screen,
        )
    }

    // Corner cracks flare and spread inward, masked out of the opening.
    val flareAlpha = ResumeMath.diveFlareAlpha(t)
    val bounds = state.diveBounds
    if (flareAlpha > 0f && bounds != null) {
        fun cam(p: Pair<Float, Float>): Offset {
            // Match the surface's own mapping: wide banners
            // draw corner-anchored, tiles draw the mockup's
            // direct mapping — the flare must land on the
            // cracks the tile is already wearing.
            val (mx, my) = if (ResumeMath.useCornerAnchored(bounds.width, bounds.height)) {
                ResumeMath.crackPoint(p.first, p.second, bounds.width, bounds.height)
            } else {
                (p.first / 100f * bounds.width) to (p.second / 100f * bounds.height)
            }
            val px = bounds.left + mx
            val py = bounds.top + my
            return Offset(cx + (px - focus.x) * scale, cy + (py - focus.y) * scale)
        }
        fun linesPath(lines: List<List<Pair<Float, Float>>>): Path = Path().apply {
            lines.forEach { line ->
                line.forEachIndexed { i, p ->
                    val o = cam(p)
                    if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                }
            }
        }
        val spread = ResumeMath.diveSpread(t)
        val mains = ResumeMath.CRACK_MAIN.mapIndexed { i, main ->
            ResumeMath.growCrack(main, ResumeMath.CRACK_EXT[i], spread)
        }
        val branchPath = linesPath(ResumeMath.CRACK_BRANCH + ResumeMath.CRACK_HAIR)
        val mainPath = linesPath(mains)
        clipPath(ring, androidx.compose.ui.graphics.ClipOp.Difference) {
            strokePath(branchPath, colors.Energy, 0.28f * unit * scale, 0.5f * flareAlpha)
            strokePath(branchPath, colors.Hot, 0.1f * unit * scale, 0.9f * flareAlpha)
            strokePath(mainPath, colors.Energy, 0.55f * unit * scale, 0.6f * flareAlpha)
            strokePath(mainPath, colors.Energy, 0.22f * unit * scale, flareAlpha)
            strokePath(mainPath, colors.Core, 0.1f * unit * scale, flareAlpha)
        }
    }

    // Ring edge (mockup dive-ring strokes).
    if (ringAlpha > 0f) {
        strokePath(ring, colors.Energy, 1.5f * unit, 0.45f * ringAlpha)
        strokePath(ring, colors.Energy, 0.5f * unit, ringAlpha)
        strokePath(ring, colors.Core, 0.2f * unit, ringAlpha)
    }

    // Vignette closing in around the dive center.
    val vignetteAlpha = ResumeMath.diveVignetteAlpha(t)
    if (vignetteAlpha > 0f) {
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.36f to Color.Transparent,
                    1f to Color(0xFF030209).copy(alpha = 0.78f),
                ),
                center = center,
                radius = w * 0.62f,
            ),
            alpha = vignetteAlpha,
        )
    }

    // Bloom at the center as it gives way.
    val bloomAlpha = ResumeMath.diveBloomAlpha(t)
    if (bloomAlpha > 0f) {
        val radius = w * 0.26f * ResumeMath.diveBloomScale(t)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to colors.Hot.copy(alpha = 0.85f),
                    0.34f to colors.Energy.copy(alpha = 0.20f),
                    0.68f to Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
            alpha = bloomAlpha,
            blendMode = BlendMode.Screen,
        )
    }
}

/** Blur render effect for the dive's late home-surface blur (API 31+). */
fun diveBlurEffect(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < 31 || radiusPx <= 0.05f) return null
    return android.graphics.RenderEffect.createBlurEffect(
        radiusPx, radiusPx, android.graphics.Shader.TileMode.CLAMP,
    ).asComposeRenderEffect()
}
