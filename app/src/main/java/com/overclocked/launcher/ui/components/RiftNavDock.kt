package com.overclocked.launcher.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.DockPosition
import com.overclocked.launcher.data.DockSize
import com.overclocked.launcher.data.RiftCustomizationStore
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.isGlassTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** True on the default Rift look. Custom theme docks stay on [LauncherDock]. */
fun usesRiftNavDock(): Boolean = isGlassTheme()

/** Dock position for Console caption clearance. */
val LocalDockPosition = compositionLocalOf { DockPosition.LEFT }

/** True while the default Rift nav is the active dock. */
val LocalRiftNavActive = compositionLocalOf { false }

/** Existing dock size, used to keep caption clearance in step with Large / Compact. */
val LocalDockSize = compositionLocalOf { DockSize.STANDARD }

/**
 * Last selected tab, kept outside composition so the marker hop still
 * plays when a screen remounts its own dock.
 */
internal object RiftNavMotion {
    var lastTab: Int = -1
}

private val TabNames = listOf("Home", "Games", "All apps", "Settings")
private val MarkerEase = CubicBezierEasing(0.3f, 0.05f, 0.2f, 1f)
private val IconEase = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.25f)
private val TitleEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

private fun DockSize.navMul(): Float = when (this) {
    DockSize.COMPACT -> 44f / 60f
    DockSize.STANDARD -> 1f
    DockSize.LARGE -> 76f / 60f
}

/** 1920-wide mockup px to current layout dp. Odin 3 at 90% UI scale is about 925 dp. */
@Composable
fun riftNavCanvasScale(): Float {
    val density = LocalDensity.current
    val view = LocalView.current
    val widthPx = if (view.width > 0) view.width else view.resources.displayMetrics.widthPixels
    val widthDp = widthPx / density.density
    return (widthDp / 1920f).coerceAtLeast(0.2f)
}

/** Extra Console caption lift, 125 mockup px, only for left default-look navigation. */
@Composable
fun consoleCaptionLift(): Dp {
    if (!LocalRiftNavActive.current || LocalDockPosition.current != DockPosition.LEFT) return 0.dp
    return (125f * riftNavCanvasScale() * LocalDockSize.current.navMul()).dp
}

@Composable
fun riftNavHintBandHeight(dockSize: DockSize): Dp {
    val scale = riftNavCanvasScale() * dockSize.navMul()
    return (92f * scale).dp
}

/**
 * Default Rift navigation: open icon row, LB/RB hints, three-bar marker.
 * Positions follow the existing Left / Center / Right dock setting.
 */
@Composable
fun RiftNavDock(
    selectedTab: Int,
    dockSize: DockSize,
    dockPosition: DockPosition,
    showShoulders: Boolean,
    opacity: Float = 1f,
    homeFocusRequester: FocusRequester? = null,
    onHome: () -> Unit,
    onGames: () -> Unit,
    onApps: () -> Unit,
    onSettings: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mul = dockSize.navMul()
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val context = LocalContext.current
    val animatorScale = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
    val motionOff = reduce ||
        animatorScale == 0f ||
        RiftCustomizationStore.motionDurationMs(300, reduce) == 0
    val clicks = listOf(onHome, onGames, onApps, onSettings)
    val middle = dockPosition == DockPosition.CENTER
    val navH = if (middle) 110f else 92f
    val tabsH = if (middle) 76f else 92f
    val markerTop = if (middle) 55f else 68f
    val iconPadTop = if (middle) 12f else 24f

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = opacity.coerceIn(0f, 1f) }
    ) {
        // Scale from this dock's laid-out width. On a device that matches the
        // window. In Paparazzi the window is one quadrant, so view width would
        // shrink the dock even though the scene is the full 1920 canvas.
        val canvas = (maxWidth.value / 1920f).coerceAtLeast(0.2f)
        val dockWidth = maxWidth
        val s = canvas * mul
        fun px(v: Float): Dp = (v * s).dp
        val tabW = 74f * s
        Box(Modifier.fillMaxWidth().height(px(if (middle) 122f else 114f))) {
        val shadeW = px(760f)
        val shadeH = px(180f)
        val shadeLeft = when (dockPosition) {
            DockPosition.LEFT -> px(-5f)
            DockPosition.CENTER -> ((dockWidth - shadeW) / 2)
            DockPosition.RIGHT -> dockWidth - shadeW + px(5f)
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = shadeLeft)
                .size(shadeW, shadeH)
                .graphicsLayer { }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xD10A080D),
                            0.32f to Color(0xBA0A080D),
                            0.62f to Color(0x6B0A080D),
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height),
                        radius = size.width * 0.5f,
                    )
                )
            }
        }

        val navAlign = when (dockPosition) {
            DockPosition.LEFT -> Alignment.BottomStart
            DockPosition.CENTER -> Alignment.BottomCenter
            DockPosition.RIGHT -> Alignment.BottomEnd
        }
        val startPad = when (dockPosition) {
            DockPosition.LEFT -> px(64f)
            DockPosition.RIGHT -> px(48f)
            DockPosition.CENTER -> 0.dp
        }
        val endPad = if (dockPosition == DockPosition.RIGHT) px(48f) else 0.dp

        Box(
            Modifier
                .align(navAlign)
                .padding(start = if (dockPosition == DockPosition.LEFT) startPad else 0.dp, end = endPad)
                .height(px(navH))
        ) {
            if (middle) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.wrapContentWidth()
                ) {
                    NavTitle(
                        selectedTab = selectedTab,
                        middle = true,
                        scale = s,
                        motionOff = motionOff,
                    )
                    NavCluster(
                        selectedTab = selectedTab,
                        showShoulders = showShoulders,
                        scale = s,
                        tabW = tabW,
                        tabsH = tabsH,
                        markerTop = markerTop,
                        iconPadTop = iconPadTop,
                        accent = accent,
                        motionOff = motionOff,
                        homeFocusRequester = homeFocusRequester,
                        clicks = clicks,
                        onPrev = onPrev,
                        onNext = onNext,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(px(16f)),
                ) {
                    if (dockPosition == DockPosition.RIGHT) {
                        NavTitle(selectedTab, middle = false, scale = s, motionOff = motionOff, alignEnd = true)
                        NavDivider(scale = s)
                    }
                    NavCluster(
                        selectedTab = selectedTab,
                        showShoulders = showShoulders,
                        scale = s,
                        tabW = tabW,
                        tabsH = tabsH,
                        markerTop = markerTop,
                        iconPadTop = iconPadTop,
                        accent = accent,
                        motionOff = motionOff,
                        homeFocusRequester = homeFocusRequester,
                        clicks = clicks,
                        onPrev = onPrev,
                        onNext = onNext,
                    )
                    if (dockPosition == DockPosition.LEFT) {
                        NavDivider(scale = s)
                        NavTitle(selectedTab, middle = false, scale = s, motionOff = motionOff, alignEnd = false)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun NavDivider(scale: Float) {
    Box(
        Modifier
            .width((1f * scale).dp)
            .height((34f * scale).dp)
            .graphicsLayer { }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent)
                )
            )
        }
    }
}

@Composable
private fun NavTitle(
    selectedTab: Int,
    middle: Boolean,
    scale: Float,
    motionOff: Boolean,
    alignEnd: Boolean = false,
) {
    val name = TabNames.getOrNull(selectedTab) ?: ""
    val density = LocalDensity.current
    val boxMod = if (middle) {
        Modifier
            .width((296f * scale).dp)
            .height((30f * scale).dp)
    } else {
        Modifier
            .wrapContentWidth()
            .height((58f * scale).dp)
    }
    Box(boxMod, contentAlignment = when {
        middle -> Alignment.Center
        alignEnd -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }) {
        AnimatedContent(
            targetState = name to selectedTab,
            transitionSpec = {
                if (motionOff) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val dir = if (targetState.second >= initialState.second) 1 else -1
                    val slide = with(density) { (16f * scale).dp.roundToPx() }.coerceAtLeast(1)
                    (fadeIn(tween(280, easing = TitleEase)) +
                        slideInHorizontally(tween(280, easing = TitleEase)) { dir * slide })
                        .togetherWith(
                            fadeOut(tween(280, easing = TitleEase)) +
                                slideOutHorizontally(tween(280, easing = TitleEase)) { -dir * slide }
                        )
                }
            },
            label = "riftNavTitle",
        ) { (label, _) ->
            val shadow = androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.95f),
                offset = Offset(0f, with(density) { (1f * scale).dp.toPx() }),
                blurRadius = with(density) { (5f * scale).dp.toPx() },
            )
            if (middle) {
                Text(
                    label.uppercase(),
                    style = mono(15f * scale, 600, Color.White, 1.8f / 15f).copy(shadow = shadow),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            } else {
                Text(
                    label,
                    style = riftTitle(23f * scale, 600, Color.White).copy(shadow = shadow),
                    textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NavCluster(
    selectedTab: Int,
    showShoulders: Boolean,
    scale: Float,
    tabW: Float,
    tabsH: Float,
    markerTop: Float,
    iconPadTop: Float,
    accent: Color,
    motionOff: Boolean,
    homeFocusRequester: FocusRequester?,
    clicks: List<() -> Unit>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    fun px(v: Float): Dp = (v * scale).dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(4f)),
    ) {
        if (showShoulders) {
            ShoulderHint("LB", scale, onPrev)
        }
        Box(
            Modifier
                .width(px(296f))
                .height(px(tabsH))
        ) {
            Row(Modifier.fillMaxSize()) {
                TabNames.forEachIndexed { index, label ->
                    NavTab(
                        index = index,
                        label = label,
                        selected = selectedTab == index,
                        scale = scale,
                        tabsH = tabsH,
                        iconPadTop = iconPadTop,
                        motionOff = motionOff,
                        focusRequester = if (index == 0) homeFocusRequester else null,
                        onClick = clicks[index],
                    )
                }
            }
            if (selectedTab in 0..3) {
                NavMarker(
                    selectedTab = selectedTab,
                    tabW = tabW,
                    markerTop = markerTop,
                    scale = scale,
                    accent = accent,
                    motionOff = motionOff,
                )
            }
        }
        if (showShoulders) {
            ShoulderHint("RB", scale, onNext)
        }
    }
}

@Composable
private fun ShoulderHint(label: String, scale: Float, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    var press by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val shadow = androidx.compose.ui.graphics.Shadow(
        color = Color.Black.copy(alpha = 0.95f),
        offset = Offset(0f, with(density) { (1f * scale).dp.toPx() }),
        blurRadius = with(density) { (5f * scale).dp.toPx() },
    )
    Box(
        Modifier
            .width((32f * scale).dp)
            .height((52f * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .requiredSize(48.dp)
                .focusProperties { canFocus = false }
                .clickable {
                    onClick()
                    scope.launch {
                        press = 1f
                        kotlinx.coroutines.delay(160)
                        press = 0f
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = mono(15f * scale, 600, Color.White.copy(alpha = 0.9f), 0.3f / 15f).copy(shadow = shadow),
                modifier = Modifier.graphicsLayer {
                    val t = press
                    translationY = with(density) { (2f * scale).dp.toPx() } * t
                    scaleX = 1f - 0.1f * t
                    scaleY = 1f - 0.1f * t
                },
            )
        }
    }
}

@Composable
private fun NavTab(
    index: Int,
    label: String,
    selected: Boolean,
    scale: Float,
    tabsH: Float,
    iconPadTop: Float,
    motionOff: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
) {
    val lift = remember { Animatable(if (selected) 1f else 0f) }
    val land = remember { Animatable(0f) }
    LaunchedEffect(selected, motionOff) {
        if (motionOff) {
            lift.snapTo(if (selected) 1f else 0f)
            land.snapTo(0f)
        } else if (selected) {
            launch { lift.animateTo(1f, tween(280, easing = IconEase)) }
            land.snapTo(0f)
            land.animateTo(1f, tween(280, easing = TitleEase))
            land.snapTo(0f)
        } else {
            lift.animateTo(0f, tween(280, easing = IconEase))
        }
    }
    val landT = land.value
    val landBoost = when {
        landT <= 0f -> 0f
        landT < 0.4f -> landT / 0.4f
        else -> (1f - landT) / 0.6f
    }
    val iconScale = 1f + 0.12f * lift.value + 0.06f * landBoost
    val density = LocalDensity.current
    val iconLift = with(density) { ((-5f * lift.value - 3f * landBoost) * scale).dp.toPx() }
    val tint = Color.White.copy(alpha = 0.86f + 0.14f * lift.value)
    val stroke = 1.8f + 0.35f * lift.value
    Box(
        Modifier
            .width((74f * scale).dp)
            .height((tabsH * scale).dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .requiredSize(48.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusOutline()
                .clickable(onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .padding(top = (iconPadTop * scale).dp)
                    .size((34f * scale).dp)
                    .graphicsLayer {
                        translationY = iconLift
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                contentAlignment = Alignment.Center,
            ) {
                NavGlyph(index = index, color = Color.Black.copy(alpha = 0.7f), stroke = stroke, modifier = Modifier.offset(y = (1f * scale).dp))
                NavGlyph(index = index, color = tint, stroke = stroke)
            }
        }
        // Keep the spoken name on the visual tab, not the expanded hit box.
    }
}

@Composable
private fun NavMarker(
    selectedTab: Int,
    tabW: Float,
    markerTop: Float,
    scale: Float,
    accent: Color,
    motionOff: Boolean,
) {
    val density = LocalDensity.current
    val tabWPx = with(density) { tabW.dp.toPx() }
    val markerX = remember { Animatable(selectedTab * tabWPx) }
    val hop = remember { Animatable(1f) }
    LaunchedEffect(selectedTab, tabWPx, motionOff) {
        val from = RiftNavMotion.lastTab
        val dest = selectedTab * tabWPx
        if (from in 0..3 && from != selectedTab && !motionOff) {
            markerX.snapTo(from * tabWPx)
            hop.snapTo(0f)
            launch { markerX.animateTo(dest, tween(300, easing = MarkerEase)) }
            hop.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        } else {
            markerX.snapTo(dest)
            hop.snapTo(1f)
        }
        RiftNavMotion.lastTab = selectedTab
    }
    val t = hop.value
    val hopY: Float
    val hopSx: Float
    val hopSy: Float
    when {
        t < 0.43f -> {
            val u = t / 0.43f
            hopY = -15f * u
            hopSx = 1f + 0.35f * u
            hopSy = 1f - 0.2f * u
        }
        t < 0.78f -> {
            val u = (t - 0.43f) / 0.35f
            hopY = -15f + 16f * u
            hopSx = 1.35f - 0.15f * u
            hopSy = 0.8f - 0.05f * u
        }
        else -> {
            val u = ((t - 0.78f) / 0.22f).coerceIn(0f, 1f)
            hopY = 1f - 1f * u
            hopSx = 1.2f - 0.2f * u
            hopSy = 0.75f + 0.25f * u
        }
    }
    val barPulse = if (t < 0.5f) t / 0.5f else (1f - t) / 0.5f
    Box(
        Modifier
            .offset { IntOffset(markerX.value.roundToInt(), (markerTop * scale * density.density).roundToInt()) }
            .width(tabW.dp)
            .height((20f * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.graphicsLayer {
                translationY = hopY * scale * density.density
                scaleX = hopSx
                scaleY = hopSy
            },
            horizontalArrangement = Arrangement.spacedBy((4f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MarkerBar(side = true, scale = scale, accent = accent, pulse = barPulse)
            MarkerBar(side = false, scale = scale, accent = accent, pulse = barPulse)
            MarkerBar(side = true, scale = scale, accent = accent, pulse = barPulse)
        }
    }
}

@Composable
private fun MarkerBar(side: Boolean, scale: Float, accent: Color, pulse: Float) {
    val w = (5f * scale).dp
    val h = ((if (side) 8f else 15f) * scale).dp
    val sy = if (side) 1f + 0.5f * pulse else 1f - 0.35f * pulse
    Canvas(
        Modifier
            .size(w, h)
            .graphicsLayer { scaleY = sy }
    ) {
        val r = size.width / 2f
        val shadow = size.width * (1.2f / 5f)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.9f),
            topLeft = Offset(0f, shadow),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(r, r),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.95f),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(r, r),
        )
        val inset = size.width * (1.25f / 5f)
        drawRoundRect(
            color = accent,
            topLeft = Offset(inset, inset),
            size = Size((size.width - inset * 2f).coerceAtLeast(1f), (size.height - inset * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(r, r),
        )
    }
}

@Composable
private fun NavGlyph(index: Int, color: Color, stroke: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val icon = size.minDimension
        val unit = icon / 24f
        scale(unit, unit, pivot = Offset.Zero) {
            val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (index) {
                0 -> {
                    drawPath(pathHomeRoof, color, style = strokeStyle)
                    drawPath(pathHomeBody, color, style = strokeStyle)
                }
                1 -> {
                    drawPath(pathGamesBody, color, style = strokeStyle)
                    drawPath(pathGamesDpad, color, style = strokeStyle)
                    drawPath(
                        pathGamesButtons,
                        color,
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                2 -> {
                    val r = 1.65f
                    for (y in listOf(5f, 12f, 19f)) {
                        for (x in listOf(5f, 12f, 19f)) {
                            drawCircle(color, r, Offset(x, y))
                        }
                    }
                }
                else -> {
                    drawCircle(color, 3.6f, Offset(12f, 12f), style = strokeStyle)
                    drawPath(pathSettingsSpokes, color, style = strokeStyle)
                }
            }
        }
    }
}

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private val pathHomeRoof = parse("M3.5 10.5 12 3.5l8.5 7")
private val pathHomeBody = parse("M5.8 9.2V20h12.4V9.2")
private val pathGamesBody = parse(
    "M7.3 7.5h9.4c2.3 0 3.6 1.8 4.2 4.4l1 4.6c.6 2.8-1.5 4.2-3.3 2.6l-2.4-2.2H7.8l-2.4 2.2c-1.8 1.6-3.9.2-3.3-2.6l1-4.6c.6-2.6 1.9-4.4 4.2-4.4Z"
)
private val pathGamesDpad = parse("M7.5 10.5v4m-2-2h4")
private val pathGamesButtons = parse("M16 11.5h.01M18 13.5h.01")
private val pathSettingsSpokes = parse(
    "M12 2.5v2.2m0 14.6v2.2M2.5 12h2.2m14.6 0h2.2M5.3 5.3l1.6 1.6m10.2 10.2 1.6 1.6m0-13.4-1.6 1.6M6.9 17.1l-1.6 1.6"
)
