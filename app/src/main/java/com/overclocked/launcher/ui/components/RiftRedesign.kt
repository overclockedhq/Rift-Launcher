package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable

internal val RedesignEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal val RedesignBg = Color(0xFF121116)
internal val RedesignText = Color(0xFFF2F0F5)
internal val RedesignSecondary = Color(0xFFC9C6D2)
internal val RedesignMuted = Color(0xFF9A98A6)
internal val RedesignTabIdle = Color(0xFF8F8D99)
internal val RedesignLine = Color.White.copy(alpha = 0.08f)
internal val RedesignOk = Color(0xFF57C785)

@Composable
internal fun redesignMotionMs(ms: Int): Int =
    if (LocalReduceEffects.current) 0 else ms

@Composable
internal fun redesignTitle(px: Float, weight: Int = 600, color: Color = RedesignText): TextStyle =
    TextStyle(
        fontFamily = RiftTitleFont,
        fontSize = with(LocalDensity.current) { canvasPx(px).toSp() },
        fontWeight = FontWeight(weight),
        color = color,
    )

@Composable
internal fun redesignBody(px: Float, weight: Int = 500, color: Color = RedesignText): TextStyle =
    TextStyle(
        fontFamily = RiftBodyFont,
        fontSize = with(LocalDensity.current) { canvasPx(px).toSp() },
        fontWeight = FontWeight(weight),
        color = color,
    )

@Composable
internal fun redesignMono(px: Float, weight: Int = 600, color: Color = RedesignMuted): TextStyle =
    TextStyle(
        fontFamily = RiftMonoFont,
        fontSize = with(LocalDensity.current) { canvasPx(px).toSp() },
        fontWeight = FontWeight(weight),
        color = color,
        letterSpacing = androidx.compose.ui.unit.TextUnit(canvasPx(1.4f).value, androidx.compose.ui.unit.TextUnitType.Sp),
    )

internal val GamesSectionTabs = listOf("Games", "ReFORGE", "Milestones", "Achievements")
internal val ReforgeViewTabs = listOf("Grid", "Cover Flow")
internal val GamesViewTabs = listOf("Console", "List", "Cover Flow", "Playlists")

@Composable
internal fun GamesTopBar(
    section: Int,
    view: Int,
    viewsDimmed: Boolean,
    viewTabs: List<String> = GamesViewTabs,
    onSection: (Int) -> Unit,
    onView: (Int) -> Unit,
    focusRequester: FocusRequester? = null,
    onDown: () -> Unit = {},
    title: String = "Games",
    subtitle: String = "",
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val viewsShown = !viewsDimmed
    val viewAlpha by animateFloatAsState(if (viewsShown) 1f else 0f, tween(if (reduce) 0 else 220, easing = RedesignEase), label = "views-fade")
    val viewSlide by animateFloatAsState(if (viewsShown || reduce) 0f else 16f, tween(if (reduce) 0 else 220, easing = RedesignEase), label = "views-slide")
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = canvasPx(64f), end = canvasPx(64f), top = canvasPx(78f)),
    ) {
        Row(Modifier.fillMaxWidth().height(canvasPx(92f)), verticalAlignment = Alignment.Bottom) {
            Row(Modifier.weight(1f).padding(bottom = canvasPx(14f)), verticalAlignment = Alignment.Bottom) {
                Text(title, style = redesignTitle(56f, 700), maxLines = 1)
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.width(canvasPx(16f)))
                    Text(subtitle, style = redesignBody(19f, 500, RedesignMuted), maxLines = 1, modifier = Modifier.padding(bottom = canvasPx(6f)))
                }
            }
            if (viewAlpha > 0.01f) {
                Row(
                    Modifier.graphicsLayer { alpha = viewAlpha; translationX = viewSlide }.padding(bottom = canvasPx(10f)),
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(28f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    viewTabs.forEachIndexed { index, label ->
                        HeaderTab(label, index == view, 27f, accent, viewsShown, null, onDown) { onView(index) }
                    }
                    Box(Modifier.width(canvasPx(1.5f)).height(canvasPx(22f)).background(Color.White.copy(alpha = 0.22f)))
                }
            }
            Row(
                Modifier.padding(bottom = canvasPx(10f)),
                horizontalArrangement = Arrangement.spacedBy(canvasPx(32f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GamesSectionTabs.forEachIndexed { index, label ->
                    HeaderTab(
                        label,
                        index == section,
                        31f,
                        accent,
                        true,
                        if (index == section) focusRequester else null,
                        onDown,
                    ) { onSection(index) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(RedesignLine))
    }
}

@Composable
private fun HeaderTab(
    label: String,
    selected: Boolean,
    sizePx: Float,
    accent: Color,
    enabled: Boolean,
    focusRequester: FocusRequester?,
    onDown: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var labelW by remember { mutableStateOf(0f) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = redesignTitle(sizePx, 600, if (selected || focused) RedesignText else RedesignTabIdle),
            maxLines = 1,
            modifier = Modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (enabled && event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown) {
                        onDown()
                        true
                    } else false
                }
                .foundationClickable(
                    enabled = enabled,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onClick,
                )
                .padding(bottom = canvasPx(8f))
                .onGloballyPositioned { labelW = it.size.width.toFloat() },
        )
        val density = LocalDensity.current
        val underlineW by animateDpAsState(
            targetValue = if (selected || focused) with(density) { labelW.coerceAtLeast(1f).toDp() } else 0.dp,
            animationSpec = tween(if (LocalReduceEffects.current) 0 else 300, easing = RedesignEase),
            label = "tab-uline",
        )
        Box(
            Modifier
                .onGloballyPositioned { if (labelW == 0f) labelW = it.size.width.toFloat() }
                .width(if (labelW > 0f) with(density) { labelW.toDp() } else canvasPx(48f))
                .height(canvasPx(4f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(underlineW)
                    .height(canvasPx(4f))
                    .background(if (selected || focused) accent else Color.Transparent, RoundedCornerShape(canvasPx(3f))),
            )
        }
    }
}

@Composable
internal fun RedesignUnderlineTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fontPx: Float = 22f,
    gapPx: Float = 28f,
    underlinePx: Float = 3f,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val positions = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val target = positions[selected]
    val density = androidx.compose.ui.platform.LocalDensity.current
    val underlineX by animateDpAsState(
        targetValue = target?.first?.let { with(density) { it.toDp() } } ?: 0.dp,
        animationSpec = tween(if (reduce) 0 else 280, easing = RedesignEase),
        label = "uline-x",
    )
    val underlineW by animateDpAsState(
        targetValue = target?.second?.let { with(density) { it.toDp() } } ?: 0.dp,
        animationSpec = tween(if (reduce) 0 else 280, easing = RedesignEase),
        label = "uline-w",
    )
    Box(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(gapPx))) {
            labels.forEachIndexed { index, label ->
                Text(
                    label,
                    style = redesignTitle(fontPx, 600, if (index == selected) RedesignText else RedesignTabIdle),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            positions[index] = coords.positionInParent().x to coords.size.width.toFloat()
                        }
                        .clickable { onSelect(index) }
                        .padding(bottom = canvasPx(10f)),
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = underlineX)
                .width(underlineW)
                .height(canvasPx(underlinePx))
                .background(accent, RoundedCornerShape(canvasPx(underlinePx))),
        )
    }
}

@Composable
internal fun Modifier.redesignFocusLift(focused: Boolean, liftPx: Float = 3f, scale: Float = 1.025f): Modifier {
    val reduce = LocalReduceEffects.current
    val lift by animateFloatAsState(if (focused && !reduce) liftPx else 0f, tween(if (reduce) 0 else 200, easing = RedesignEase), label = "lift")
    val zoom by animateFloatAsState(if (focused && !reduce) scale else 1f, tween(if (reduce) 0 else 200, easing = RedesignEase), label = "zoom")
    return this.graphicsLayer {
        translationY = -lift
        scaleX = zoom
        scaleY = zoom
    }
}

@Composable
internal fun RedesignHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(RedesignLine))
}

@Composable
internal fun redesignEnter(index: Int, shown: Boolean): Modifier {
    val reduce = LocalReduceEffects.current
    val delay = if (reduce) 0 else (index * 22).coerceAtMost(220)
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(if (reduce) 0 else 320, delayMillis = delay, easing = RedesignEase), label = "enter-a")
    val rise by animateFloatAsState(if (shown || reduce) 0f else 12f, tween(if (reduce) 0 else 320, delayMillis = delay, easing = RedesignEase), label = "enter-y")
    return Modifier.graphicsLayer {
        this.alpha = alpha
        translationY = rise
    }
}
