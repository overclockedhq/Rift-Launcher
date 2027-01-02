package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlin.math.roundToInt

private data class GamesTabGeom(val left: Float, val width: Float)

@Composable
internal fun GamesListHazeLayer(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(GamesListHaze)),
    )
}

/**
 * Shared Games / ReFORGE / Milestones / Achievements chrome:
 * fixed tab bar, sliding underlines, header frame, and hint footer.
 */
@Composable
internal fun GamesSharedChrome(
    section: Int,
    view: Int,
    reforgeViews: Boolean,
    title: String,
    subtitle: String,
    counts: List<GamesHeaderCount>,
    hints: List<Pair<String, String>>,
    onSection: (Int) -> Unit,
    onView: (Int) -> Unit,
    onDown: () -> Unit,
    sectionFocus: FocusRequester,
    viewFocus: FocusRequester,
    preview: GamesTabPreview? = null,
    tightCounts: Boolean = false,
    headerHidden: Boolean = false,
    sortLabel: Boolean = false,
    hintProgress: (() -> Float)? = null,
    hintClosing: Boolean = false,
    detailHints: List<Pair<String, String>>? = null,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current
    val density = LocalDensity.current
    val hideFilters = section >= 2
    val filterProgress = remember { Animatable(if (hideFilters) 0f else 1f) }
    val previewHide = preview?.timeMs != null && preview.section >= 2 && (preview.tabFrom ?: 0) < 2
    LaunchedEffect(hideFilters, reduce, preview?.timeMs, previewHide) {
        if (preview?.timeMs != null) {
            val hiding = preview.section >= 2
            val duration = if (hiding) 220f else 260f
            val u = if (previewHide) gamesTabEaseProgress(preview.timeMs, duration, false) else if (hiding) 0f else 1f
            filterProgress.snapTo(if (hiding) 1f - u else u)
        } else {
            filterProgress.animateTo(
                if (hideFilters) 0f else 1f,
                tween(gamesTabMotionMs(reduce, if (hideFilters) 220 else 260), easing = GamesTabEase),
            )
        }
    }
    val leftLabels = when {
        section == 1 || reforgeViews && hideFilters -> ReforgeViewTabs
        else -> GamesViewTabs
    }
    val leftSelected = when {
        section == 1 -> view.coerceIn(0, 1)
        else -> view.coerceIn(0, GamesViewTabs.lastIndex)
    }
    Box(modifier.fillMaxSize()) {
        GamesTabBar(
            leftLabels = leftLabels,
            leftSelected = leftSelected,
            section = section,
            filterProgress = filterProgress.value,
            filtersInteractive = !hideFilters && filterProgress.value > 0.98f,
            onView = onView,
            onSection = onSection,
            onDown = onDown,
            sectionFocus = sectionFocus,
            viewFocus = viewFocus,
            preview = preview,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = canvasPx(GamesTabBarTopPx))
                .fillMaxWidth()
                .height(canvasPx(GamesTabBarHeightPx))
                .padding(horizontal = canvasPx(GamesSidePx)),
        )
        val headerScale = canvasScale()
        val headerHide = remember { Animatable(if (headerHidden) 0f else 1f) }
        LaunchedEffect(headerHidden, reduce, preview?.settled) {
            if (preview?.settled == true || reduce) {
                headerHide.snapTo(if (headerHidden) 0f else 1f)
            } else if (headerHidden) {
                headerHide.animateTo(0f, tween(200, easing = GamesTabEase))
            } else {
                kotlinx.coroutines.delay(120)
                headerHide.animateTo(1f, tween(320, easing = GamesTabEase))
            }
        }
        GamesHeaderFrame(
            title = title,
            subtitle = subtitle,
            counts = counts,
            preview = preview,
            tightCounts = tightCounts,
            sortLabel = sortLabel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = canvasPx(GamesHeaderTopPx))
                .fillMaxWidth()
                .height(canvasPx(GamesHeaderHeightPx))
                .padding(horizontal = canvasPx(GamesSidePx))
                .graphicsLayer {
                    alpha = headerHide.value
                    translationY = -12f * (1f - headerHide.value) * headerScale * density.density
                },
        )
        if (section < 2) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(canvasPx(GamesFooterHeightPx)),
            ) {
                GamesHintFooter(
                    hints = hints,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = gamesHintAlpha(hintProgress?.invoke() ?: 0f, hintClosing, details = false)
                        },
                )
                if (detailHints != null) {
                    GamesHintFooter(
                        hints = detailHints,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = gamesHintAlpha(hintProgress?.invoke() ?: 0f, hintClosing, details = true)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun GamesTabBar(
    leftLabels: List<String>,
    leftSelected: Int,
    section: Int,
    filterProgress: Float,
    filtersInteractive: Boolean,
    onView: (Int) -> Unit,
    onSection: (Int) -> Unit,
    onDown: () -> Unit,
    sectionFocus: FocusRequester,
    viewFocus: FocusRequester,
    preview: GamesTabPreview?,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val scale = canvasScale()
    val density = LocalDensity.current
    Box(
        modifier.drawBehind {
            drawLine(
                color = GamesTabLine,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1f,
            )
        },
    ) {
        GamesUnderlineTabs(
            labels = leftLabels,
            selected = leftSelected,
            enabled = filtersInteractive,
            accent = accent,
            firstFocus = viewFocus,
            onSelected = onView,
            onDown = onDown,
            preview = preview,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .graphicsLayer {
                    alpha = filterProgress
                    translationY = -18f * (1f - filterProgress) * scale * density.density
                    scaleX = 0.82f + 0.18f * filterProgress
                    scaleY = 0.35f + 0.65f * filterProgress
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
        )
        GamesUnderlineTabs(
            labels = GamesSectionTabs,
            selected = section,
            enabled = true,
            accent = accent,
            firstFocus = sectionFocus,
            onSelected = onSection,
            onDown = onDown,
            preview = preview,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
        )
    }
}

@Composable
internal fun GamesUnderlineTabs(
    labels: List<String>,
    selected: Int,
    enabled: Boolean,
    accent: Color,
    firstFocus: FocusRequester?,
    onSelected: (Int) -> Unit,
    onDown: () -> Unit,
    preview: GamesTabPreview? = null,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current
    val geoms = remember(labels) { mutableStateListOf<GamesTabGeom>().also { list -> repeat(labels.size) { list.add(GamesTabGeom(0f, 0f)) } } }
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = geoms.getOrNull(selected)
    val previewMs = preview?.timeMs
    LaunchedEffect(selected, target?.left, target?.width, placed, previewMs, reduce) {
        val geom = target ?: return@LaunchedEffect
        if (geom.width <= 0f) return@LaunchedEffect
        if (previewMs != null) {
            val from = geoms.getOrNull((preview?.tabFrom ?: selected).coerceIn(0, labels.lastIndex)) ?: geom
            val u = gamesTabEaseProgress(previewMs, 260f, preview?.settled == true)
            left.snapTo(from.left + (geom.left - from.left) * u)
            width.snapTo(from.width + (geom.width - from.width) * u)
            placed = true
            return@LaunchedEffect
        }
        if (!placed) {
            left.snapTo(geom.left)
            width.snapTo(geom.width)
            placed = true
        } else {
            left.animateTo(geom.left, tween(gamesTabMotionMs(reduce, 260), easing = GamesTabEase))
            width.animateTo(geom.width, tween(gamesTabMotionMs(reduce, 260), easing = GamesTabEase))
        }
    }
    val density = LocalDensity.current
    val scale = canvasScale()
    val baseWidth = remember { mutableFloatStateOf(1f) }
    Box(modifier) {
        Row(
            Modifier.fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(36f)),
        ) {
            labels.forEachIndexed { index, label ->
                GamesTabLabel(
                    label = label,
                    selected = index == selected,
                    enabled = enabled,
                    focusRequester = if (index == 0) firstFocus else null,
                    onDown = onDown,
                    onClick = { onSelected(index) },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val next = GamesTabGeom(coords.positionInParent().x, coords.size.width.toFloat())
                        if (index < geoms.size && geoms[index] != next) geoms[index] = next
                        if (next.width > baseWidth.floatValue) baseWidth.floatValue = next.width
                    },
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .width(with(density) { baseWidth.floatValue.toDp() })
                .height(canvasPx(3f))
                .graphicsLayer {
                    val drawLeft = if (placed) left.value else (target?.left ?: 0f)
                    val drawWidth = if (placed) width.value else (target?.width ?: 0f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    translationX = drawLeft
                    scaleX = if (baseWidth.floatValue > 0f) (drawWidth / baseWidth.floatValue).coerceAtLeast(0.001f) else 1f
                    alpha = if (drawWidth > 0f) 1f else 0f
                }
                .background(accent),
        )
    }
}

@Composable
private fun GamesTabLabel(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester?,
    onDown: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var semiboldWidth by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxHeight()
            .focusProperties { canFocus = enabled }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (enabled && event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown) {
                    onDown(); true
                } else false
            }
            .foundationClickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(horizontal = canvasPx(2f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = redesignTitle(28f, 600, Color.Transparent),
            maxLines = 1,
            modifier = Modifier
                .wrapContentWidth()
                .onGloballyPositioned { semiboldWidth = it.size.width.toFloat() },
        )
        Text(
            label,
            style = redesignTitle(28f, if (selected) 600 else 500, if (focused) LocalAccentColor.current else if (selected) GamesTabText else GamesTabMuted),
            maxLines = 1,
            modifier = if (semiboldWidth > 0f) Modifier.width(with(density) { semiboldWidth.toDp() }) else Modifier,
        )
    }
}

@Composable
private fun GamesHeaderFrame(
    title: String,
    subtitle: String,
    counts: List<GamesHeaderCount>,
    preview: GamesTabPreview?,
    tightCounts: Boolean = false,
    sortLabel: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current
    var shownTitle by remember { mutableStateOf(title) }
    var shownSubtitle by remember { mutableStateOf(subtitle) }
    var shownCounts by remember { mutableStateOf(counts) }
    val outgoing = remember { Animatable(1f) }
    val incoming = remember { Animatable(1f) }
    LaunchedEffect(title, subtitle, counts, preview?.timeMs, reduce) {
        if (preview?.timeMs != null && preview.tabFrom != null && preview.tabFrom != preview.section) {
            val t = preview.timeMs ?: 0f
            outgoing.snapTo(if (t >= 110f) 0f else 1f - gamesTabEaseProgress(t, 110f, false))
            incoming.snapTo(
                when {
                    t < 90f -> 0f
                    else -> gamesTabEaseProgress(t - 90f, 160f, false)
                },
            )
            if (t >= 110f) {
                shownTitle = title
                shownSubtitle = subtitle
                shownCounts = counts
            }
            return@LaunchedEffect
        }
        if (title == shownTitle && subtitle == shownSubtitle && counts == shownCounts) return@LaunchedEffect
        if (reduce) {
            shownTitle = title; shownSubtitle = subtitle; shownCounts = counts
            outgoing.snapTo(1f); incoming.snapTo(1f)
            return@LaunchedEffect
        }
        outgoing.snapTo(1f)
        incoming.snapTo(0f)
        kotlinx.coroutines.coroutineScope {
            launch { outgoing.animateTo(0f, tween(110, easing = GamesTabEase)) }
            launch {
                kotlinx.coroutines.delay(90)
                shownTitle = title; shownSubtitle = subtitle; shownCounts = counts
                incoming.animateTo(1f, tween(160, easing = GamesTabEase))
            }
        }
        outgoing.snapTo(1f)
    }
    Row(
        modifier.drawBehind {
            drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).graphicsLayer {
            this.alpha = if (incoming.value < 1f || outgoing.value < 1f) {
                if (title != shownTitle) outgoing.value else incoming.value
            } else 1f
        }) {
            Text(
                shownTitle,
                style = redesignTitle(78f, 700, GamesTabText).copy(
                    letterSpacing = androidx.compose.ui.unit.TextUnit(canvasSp(-0.035f * 78f), androidx.compose.ui.unit.TextUnitType.Sp),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(canvasPx(10f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(shownSubtitle, style = redesignBody(27f, 500, GamesTabMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sortLabel) {
                    Spacer(Modifier.width(canvasPx(14f)))
                    Box(Modifier.width(canvasPx(1f)).height(canvasPx(22f)).background(GamesTabLine))
                    Spacer(Modifier.width(canvasPx(14f)))
                    Text("SORT", style = redesignMono(21f, 600, GamesTabText), maxLines = 1)
                    Spacer(Modifier.width(canvasPx(8f)))
                    Text("A–Z", style = redesignMono(21f, 600, Color(0xFFF08A86)), maxLines = 1)
                }
            }
        }
        Row(Modifier.graphicsLayer { this.alpha = alpha }, verticalAlignment = Alignment.CenterVertically) {
            shownCounts.forEachIndexed { index, count ->
                if (index > 0) {
                    Box(Modifier.width(canvasPx(1f)).height(canvasPx(72f)).background(GamesTabLine))
                }
                Column(
                    Modifier
                        .widthIn(min = canvasPx(if (tightCounts) 132f else 150f))
                        .padding(
                            start = canvasPx(if (tightCounts) 30f else 42f),
                            end = if (index == shownCounts.lastIndex) 0.dp else canvasPx(if (tightCounts) 30f else 42f),
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        count.value,
                        style = redesignTitle(if (count.value.length > 9) 34f else 48f, 600, GamesTabText),
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(canvasPx(10f)))
                    Text(count.label.uppercase(), style = redesignMono(20f, 600, GamesTabMuted), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

internal fun gamesHintAlpha(progress: Float, closing: Boolean, details: Boolean): Float {
    if (!closing && progress <= 0f) return if (details) 0f else 1f
    if (!closing && progress >= 1f) return if (details) 1f else 0f
    val elapsed = if (closing) (1f - progress) * 480f else progress * 620f
    return if (!closing) {
        if (!details) {
            1f - GamesTabEase.transform((elapsed / 160f).coerceIn(0f, 1f))
        } else if (elapsed < 160f) {
            0f
        } else {
            GamesTabEase.transform(((elapsed - 160f) / 220f).coerceIn(0f, 1f))
        }
    } else {
        if (details) {
            1f - GamesTabEase.transform((elapsed / 140f).coerceIn(0f, 1f))
        } else if (elapsed < 180f) {
            0f
        } else {
            GamesTabEase.transform(((elapsed - 180f) / 220f).coerceIn(0f, 1f))
        }
    }
}

@Composable
internal fun GamesHintFooter(
    hints: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .background(Color(0x59121116))
            .drawBehind {
                drawLine(GamesTabLine, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1f)
            }
            .padding(horizontal = canvasPx(GamesSidePx)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(32f)),
    ) {
        hints.forEach { (key, label) ->
            val keyColor = when (key) {
                "A" -> Color(0xFF8BD5AD)
                "B" -> Color(0xFFEF8B88)
                "Y" -> Color(0xFFE8CE83)
                else -> GamesTabText
            }
            val keyBorder = when (key) {
                "A" -> Color(0xFF5FB98A)
                "B" -> Color(0xFFE05C5C)
                "Y" -> Color(0xFFD8B85D)
                else -> Color(0xFF777480)
            }
            val wide = key.length > 1
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
                Box(
                    Modifier
                        .height(canvasPx(34f))
                        .then(if (wide) Modifier.padding(horizontal = canvasPx(8f)) else Modifier.size(canvasPx(34f)))
                        .border(canvasPx(1.5f), keyBorder, RoundedCornerShape(if (wide) canvasPx(4f) else canvasPx(17f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(key, style = redesignBody(20f, 700, keyColor))
                }
                Text(label.uppercase(), style = redesignMono(20f, 500, GamesTabMuted), maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Games", style = redesignTitle(26f, 600, GamesTabText))
    }
}

@Composable
internal fun GamesContentTransition(
    key: Any,
    direction: Int,
    reduce: Boolean,
    previewMs: Float?,
    content: @Composable () -> Unit,
) {
    val scale = canvasScale()
    val density = LocalDensity.current.density
    val progress = remember(key) { Animatable(if (previewMs != null) gamesTabEaseProgress(previewMs, 260f, false) else 1f) }
    var primed by remember { mutableStateOf(false) }
    LaunchedEffect(key, previewMs, reduce) {
        if (previewMs != null) {
            progress.snapTo(gamesTabEaseProgress(previewMs, 260f, false))
        } else if (reduce || !primed) {
            progress.snapTo(1f)
            primed = true
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(260, easing = GamesTabEase))
        }
    }
    val u = progress.value
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = u
                translationX = (1f - u) * 24f * direction * scale * density
            },
    ) { content() }
}
