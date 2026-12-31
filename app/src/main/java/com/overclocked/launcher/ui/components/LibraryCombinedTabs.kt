package com.overclocked.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.DefaultRiftBodyFont
import com.overclocked.launcher.controlcenter.DefaultRiftTitleFont
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlin.math.min
import kotlin.math.roundToInt

/** Spec canvas: sizes in the mockup are px on 1920x1080. */
private const val CanvasWidthPx = 1920f
private const val CanvasHeightPx = 1080f

private val MarkerSlideEasing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
private val MarkerWidthEasing = CubicBezierEasing(0.3f, 1.2f, 0.5f, 1f)

private val TabActive = Color(0xFFF2F0F5)
private val TabInactive = Color(0xFFA9A7B5)

/**
 * Laid-out canvas scale for the 1920x1080 mockup. LibraryScreen
 * provides this from its own size so Paparazzi's 1920.dp frame and
 * the Odin's real dp size both map mockup pixels the same way.
 */
val LocalCanvasScale = compositionLocalOf<Float?> { null }

/**
 * Screen fit for the 1920x1080 mockup canvas. Sally's PNGs and the
 * prototype are that size, so an element that is X% of the mockup
 * stays X% of the screen. UI size already multiplies [LocalDensity],
 * so this scale is the screen proportion and the density is the
 * UI-size multiplier.
 */
@Composable
fun rememberFit(): Float {
    LocalCanvasScale.current?.let { return it }
    val config = LocalConfiguration.current
    return min(config.screenWidthDp / CanvasWidthPx, config.screenHeightDp / CanvasHeightPx)
}

@Composable
fun canvasScale(): Float = rememberFit()

/**
 * Two columns on any landscape handheld, including every 16:9
 * device at any UI scale. One column only when the window is
 * genuinely narrow, such as portrait.
 */
@Composable
fun useTwoColumnConsoleShelf(): Boolean {
    val config = LocalConfiguration.current
    return config.screenWidthDp >= config.screenHeightDp * 1.5f
}

/**
 * Scale a 1920x1080 canvas pixel onto the current screen.
 * Odin 3 is about 925x520 dp, so 28 px becomes about 13.5 dp.
 */
@Composable
fun canvasPx(px: Float): Dp = (px * canvasScale()).dp

@Composable
fun canvasPxValue(px: Float): Float {
    val density = LocalDensity.current
    return with(density) { canvasPx(px).toPx() }
}

@Composable
fun canvasSp(px: Float): Float {
    val density = LocalDensity.current
    return with(density) { canvasPx(px).toSp().value }
}

private data class TabGeom(val left: Float, val width: Float)

/**
 * Combined Games / view text tabs for the default Rift library
 * header. Self-contained: primary markers, view dots, divider,
 * scrim, and the spec motion. Controller routing stays with
 * the caller through the existing focus requesters.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LibraryCombinedTabRow(
    primaryLabels: List<String>,
    primarySelected: Int,
    onPrimarySelected: (Int) -> Unit,
    viewLabels: List<String>,
    viewSelected: Int,
    viewVisible: Boolean,
    onViewSelected: (Int) -> Unit,
    primaryFocusRequester: FocusRequester,
    viewFocusRequester: FocusRequester,
    downTarget: FocusRequester?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val accent = LocalAccentColor.current
    val rowHeight = canvasPx(60f)
    val dividerW = canvasPx(1.5f)
    val dividerH = canvasPx(30f)
    val groupGap = canvasPx(34f)
    val scroll = rememberScrollState()

    Box(
        modifier
            .fillMaxWidth()
            .height(rowHeight)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0x9908070B), Color.Transparent)
                    )
                )
            }
    ) {
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .horizontalScroll(scroll)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(groupGap)
        ) {
            PrimaryTabGroup(
                labels = primaryLabels,
                selected = primarySelected,
                onSelected = onPrimarySelected,
                firstFocus = primaryFocusRequester,
                downTarget = downTarget,
                rightTarget = if (viewVisible) viewFocusRequester else null,
                accent = accent,
            )
            // Keep the view group in the layout even when hidden so
            // the primary tabs stay in the same place across views.
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(groupGap),
                    modifier = Modifier.graphicsLayer { alpha = if (viewVisible) 1f else 0f }
                ) {
                    Box(
                        Modifier
                            .width(dividerW)
                            .height(dividerH)
                            .background(Color.White.copy(alpha = 0.22f))
                    )
                    ViewTabGroup(
                        labels = viewLabels,
                        selected = viewSelected,
                        onSelected = onViewSelected,
                        firstFocus = viewFocusRequester,
                        downTarget = downTarget,
                        leftTarget = primaryFocusRequester,
                        enabled = viewVisible,
                        accent = accent,
                    )
                }
                if (!viewVisible && trailing != null) {
                    Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
                }
            }
        }
    }
}

@Composable
private fun PrimaryTabGroup(
    labels: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit,
    firstFocus: FocusRequester,
    downTarget: FocusRequester?,
    rightTarget: FocusRequester?,
    accent: Color,
) {
    val geoms = remember(labels.size) {
        mutableStateListOf<TabGeom>().also { list -> repeat(labels.size) { list.add(TabGeom(0f, 0f)) } }
    }
    val markerLeft = remember { Animatable(0f) }
    val markerWidth = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = geoms.getOrNull(selected)
    // Draw from the measured label immediately. Paparazzi captures
    // the first frame, before LaunchedEffect can snap the marker.
    val drawLeft = if (placed) markerLeft.value else (target?.left ?: 0f)
    val drawWidth = if (placed) markerWidth.value else (target?.width ?: 0f)
    LaunchedEffect(selected, target?.left, target?.width, placed) {
        val geom = target ?: return@LaunchedEffect
        if (geom.width <= 0f) return@LaunchedEffect
        if (!placed) {
            markerLeft.snapTo(geom.left)
            markerWidth.snapTo(geom.width)
            placed = true
        } else {
            markerLeft.animateTo(geom.left, tween(280, easing = MarkerSlideEasing))
        }
    }
    LaunchedEffect(selected, target?.width, placed) {
        val geom = target ?: return@LaunchedEffect
        if (geom.width <= 0f || !placed) return@LaunchedEffect
        markerWidth.animateTo(geom.width, tween(280, easing = MarkerWidthEasing))
    }
    val underlineH = canvasPx(4f)
    val underlineBottom = canvasPx(2f)
    val glow = canvasPx(12f)
    Box(Modifier.fillMaxHeight()) {
        Row(
            Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(30f))
        ) {
            labels.forEachIndexed { index, label ->
                CombinedTabLabel(
                    label = label,
                    selected = index == selected,
                    primary = true,
                    focusRequester = if (index == 0) firstFocus else null,
                    downTarget = downTarget,
                    rightTarget = if (index == labels.lastIndex) rightTarget else null,
                    onClick = { onSelected(index) },
                    drawOwnMarker = !placed,
                    onPlaced = { left, width ->
                        if (index < geoms.size) geoms[index] = TabGeom(left, width)
                    },
                )
            }
        }
        // Sliding overlay, used only after labels have been measured.
        // The selected label also draws its own marker, so the first
        // frame and a no-animation layout still show the underline.
        if (placed && drawWidth > 0f) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(drawLeft.roundToInt(), -underlineBottom.roundToPx()) }
                    .width(with(LocalDensity.current) { drawWidth.toDp() })
                    .height(underlineH)
                    .graphicsLayer {
                        shadowElevation = glow.toPx()
                        shape = RoundedCornerShape(50)
                        ambientShadowColor = accent
                        spotShadowColor = accent
                    }
                    .background(accent, RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun ViewTabGroup(
    labels: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit,
    firstFocus: FocusRequester,
    downTarget: FocusRequester?,
    leftTarget: FocusRequester,
    enabled: Boolean,
    accent: Color,
) {
    val geoms = remember(labels.size) {
        mutableStateListOf<TabGeom>().also { list -> repeat(labels.size) { list.add(TabGeom(0f, 0f)) } }
    }
    val markerLeft = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    var hopKey by remember { mutableStateOf(0) }
    val target = geoms.getOrNull(selected)
    val dot = canvasPx(8f)
    val dotPx = canvasPxValue(8f)
    val restingDotLeft = target?.let { it.left + it.width / 2f - dotPx / 2f } ?: 0f
    val drawDotLeft = if (placed) markerLeft.value else restingDotLeft
    val dotReady = (target?.width ?: 0f) > 0f
    LaunchedEffect(selected, target?.left, target?.width, placed) {
        val geom = target ?: return@LaunchedEffect
        if (geom.width <= 0f) return@LaunchedEffect
        val dest = geom.left + geom.width / 2f - dotPx / 2f
        if (!placed) {
            markerLeft.snapTo(dest)
            placed = true
        } else {
            hopKey++
            markerLeft.animateTo(dest, tween(280, easing = MarkerSlideEasing))
        }
    }
    val hopY = remember { Animatable(0f) }
    val hopScale = remember { Animatable(1f) }
    val hopPx = canvasPxValue(7f)
    LaunchedEffect(hopKey) {
        if (hopKey == 0) return@LaunchedEffect
        hopY.snapTo(0f)
        hopScale.snapTo(1f)
        hopY.animateTo(
            0f,
            keyframes {
                durationMillis = 300
                0f at 0
                -hopPx at 150
                0f at 300
            }
        )
    }
    LaunchedEffect(hopKey) {
        if (hopKey == 0) return@LaunchedEffect
        hopScale.animateTo(
            1f,
            keyframes {
                durationMillis = 300
                1f at 0
                0.85f at 150
                1f at 300
            }
        )
    }
    val dotBottom = canvasPx(1f)
    Box(Modifier.fillMaxHeight()) {
        Row(
            Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(26f))
        ) {
            labels.forEachIndexed { index, label ->
                CombinedTabLabel(
                    label = label,
                    selected = index == selected,
                    primary = false,
                    enabled = enabled,
                    focusRequester = if (index == 0) firstFocus else null,
                    downTarget = downTarget,
                    leftTarget = if (index == 0) leftTarget else null,
                    clampRight = index == labels.lastIndex,
                    onClick = { onSelected(index) },
                    drawOwnMarker = !placed,
                    onPlaced = { left, width ->
                        if (index < geoms.size) geoms[index] = TabGeom(left, width)
                    },
                )
            }
        }
        if (placed && dotReady) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        IntOffset(
                            drawDotLeft.roundToInt(),
                            (-dotBottom.roundToPx() + hopY.value.roundToInt())
                        )
                    }
                    .size(dot)
                    .graphicsLayer {
                        scaleX = hopScale.value
                        scaleY = hopScale.value
                    }
                    .background(accent, CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CombinedTabLabel(
    label: String,
    selected: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
    onPlaced: (left: Float, width: Float) -> Unit,
    drawOwnMarker: Boolean = true,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    downTarget: FocusRequester? = null,
    rightTarget: FocusRequester? = null,
    leftTarget: FocusRequester? = null,
    clampRight: Boolean = false,
) {
    val color by animateColorAsState(
        targetValue = if (selected) TabActive else TabInactive,
        animationSpec = tween(220),
        label = "tabColor"
    )
    var popKey by remember { mutableStateOf(0) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) popKey++
    }
    LaunchedEffect(popKey) {
        if (popKey <= 1) return@LaunchedEffect
        scale.snapTo(1f)
        scale.animateTo(
            1f,
            keyframes {
                durationMillis = 280
                1f at 0
                1.07f at 140
                1f at 280
            }
        )
    }
    val sizeSp = canvasSp(if (primary) 28f else 23f)
    val shadowBlur = canvasPxValue(6f)
    val shadowY = canvasPxValue(1f)
    val accent = LocalAccentColor.current
    val markerVisible = selected && enabled && drawOwnMarker
    Box(
        modifier = Modifier
            .height(canvasPx(60f))
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .onGloballyPositioned { coords ->
                onPlaced(coords.positionInParent().x, coords.size.width.toFloat())
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties {
                downTarget?.let { down = it }
                rightTarget?.let { right = it }
                leftTarget?.let { left = it }
                if (clampRight) right = FocusRequester.Cancel
                canFocus = enabled
            }
            .focusOutline(canvasPx(12f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = if (primary) DefaultRiftTitleFont else DefaultRiftBodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = androidx.compose.ui.unit.TextUnit(sizeSp, androidx.compose.ui.unit.TextUnitType.Sp),
                color = color,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.60f),
                    offset = Offset(0f, shadowY),
                    blurRadius = shadowBlur
                )
            ),
            maxLines = 1
        )
        // Drawn with the label itself, so the marker is present on the
        // first frame and whenever the row is laid out without animation.
        if (markerVisible && primary) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = canvasPx(2f))
                    .fillMaxWidth()
                    .height(canvasPx(4f))
                    .background(accent, RoundedCornerShape(50))
            )
        }
        if (markerVisible && !primary) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = canvasPx(1f))
                    .size(canvasPx(8f))
                    .background(accent, CircleShape)
            )
        }
    }
}
