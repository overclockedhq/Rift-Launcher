package com.overclocked.launcher.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.FocusOutlineStyle
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * The stick-focus indicator (v0.1.8, item 2): an OUTLINE around the
 * focused item instead of the old full-tile accent wash. Provided as
 * the app-wide [androidx.compose.foundation.LocalIndication] by
 * MainActivity, so every clickable — home tiles, dock items, drawer
 * rows, Games-tab tiles — draws it the same way. Press feedback is
 * still the normal Material3 ripple (with its focus wash turned off
 * in MainActivity's RippleConfiguration, so the outline is the only
 * focus mark).
 *
 * Implemented on the Modifier.Node API ([IndicationNodeFactory]):
 * the old [androidx.compose.foundation.IndicationInstance] API is
 * deprecated at error level in this Compose version (1.7.0, BOM
 * 2024.09.00), so it no longer compiles.
 *
 * v0.1.11: the outline was STILL completely invisible on Chris's
 * Odin 3 Max even after the v0.1.10 contrast underlay — the stick
 * moves focus (the screen scrolls) but no outline ever appears. By
 * code inspection the indication is provided exactly once and every
 * focusable element goes through a clickable, yet nothing draws, so
 * the indication plumbing alone is not a reliable way to show focus.
 * The fix is belt-and-braces: [Modifier.focusOutline] below draws
 * the SAME outline (same geometry, same underlay) directly from the
 * element's own focus state via `onFocusChanged` + `drawWithContent`,
 * independent of the indication chain — and it is applied explicitly
 * to every focusable element (home tiles on all three styles, dock
 * items, Games-tab tiles, console menu items, settings rows, Apps-tab
 * items, sheets and dialogs). The [LocalIndication] provision is
 * kept as well (harmless if it works; double-drawing the same stroke
 * is visually negligible), so any element missed by the sweep still
 * has a chance of showing the outline.
 */
class FocusOutlineIndication(
    private val color: Color,
    private val style: FocusOutlineStyle,
    private val thicknessDp: Float = 3f
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusOutlineNode(color, style, thicknessDp, interactionSource)

    override fun equals(other: Any?): Boolean =
        other is FocusOutlineIndication && other.color == color && other.style == style &&
            other.thicknessDp == thicknessDp

    override fun hashCode(): Int = 31 * (31 * color.hashCode() + style.hashCode()) + thicknessDp.hashCode()
}

private class FocusOutlineNode(
    private val color: Color,
    private val style: FocusOutlineStyle,
    private val thicknessDp: Float,
    private val interactionSource: InteractionSource
) : DelegatingNode(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    // The Material3 ripple (honors MainActivity's accent
    // RippleConfiguration) handles press / hover; this node draws
    // the focus outline on top of it. The ripple node is delegated
    // into the chain, so drawContent() below draws content + ripple.
    init {
        delegate((ripple() as IndicationNodeFactory).create(interactionSource))
    }

    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (focused && currentValueOf(LocalFocusOutlineReady)) {
            val pack = com.overclocked.launcher.data.RiftThemeLive.pack
            if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) {
                drawFocusOutline(color, style, thicknessDp)
            } else {
                drawThemedFocus(pack, color, thicknessDp, 16.dp.toPx())
            }
        }
    }
}

/**
 * The outline color / style as CompositionLocals (v0.1.11), so the
 * explicit [focusOutline] modifier picks up the user's Settings
 * choices (accent color, outline style) without a parameter at every
 * call site. Provided by MainActivity from the repository.
 */
val LocalFocusOutlineColor = staticCompositionLocalOf { OverclockedColors.Pink }
val LocalFocusOutlineStyle = staticCompositionLocalOf { FocusOutlineStyle.FULL }

/** Focus-ring thickness in dp (Dec 16 settings redo), 1..6, default 3. */
val LocalFocusOutlineThickness = staticCompositionLocalOf { 3f }

/** v0.3.2: sheets set this to false while they are opening, so the
 *  focus ring and the sheet hairline do not flash ahead of the enter animation. */
val LocalFocusOutlineReady = staticCompositionLocalOf { true }

/**
 * Explicit focus outline (v0.1.11): draw the home focus outline
 * around the focused element, driven directly by the element's own
 * focus state — NOT through the indication chain.
 *
 * Apply this on the same modifier chain as the element's `clickable`
 * / `combinedClickable` (or Material3 `Card(onClick)` / `TextButton`),
 * so `onFocusChanged` observes that node's focus state. It draws
 * with `drawWithContent` (content first, outline on top) — NOT
 * `drawBehind`, whose outline the Card background would cover.
 *
 * Do NOT apply this to pointer-only elements (the resize handle):
 * they are not focus targets, and adding it would create a spurious
 * focus stop.
 */
fun Modifier.focusOutline(cornerRadius: androidx.compose.ui.unit.Dp = 16.dp): Modifier = composed {
    val color = LocalFocusOutlineColor.current
    val style = LocalFocusOutlineStyle.current
    val thicknessDp = LocalFocusOutlineThickness.current
    val ready = LocalFocusOutlineReady.current
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focused && ready) {
                val pack = com.overclocked.launcher.data.RiftThemeLive.pack
                if (pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID) {
                    drawFocusOutline(color, style, thicknessDp, cornerRadius.toPx())
                } else {
                    drawThemedFocus(pack, color, thicknessDp, cornerRadius.toPx())
                }
            }
        }
}

/** Draw the outline for [style] inside the item's bounds. Shared by
 * the indication node above and the explicit [focusOutline] modifier,
 * so both draw exactly the same thing. [cornerRadiusPx] lets a
 * surface match the ring to its own corner radius (the home glass
 * frame passes its 16dp; pills pass their half-height) instead of
 * the old hardcoded 16dp everywhere. */
internal fun DrawScope.drawFocusOutline(
    color: Color,
    style: FocusOutlineStyle,
    thicknessDp: Float = 3f,
    cornerRadiusPx: Float = -1f,
) {
    val radiusPx = if (cornerRadiusPx >= 0f) cornerRadiusPx else 16.dp.toPx()
    // Contrast underlay (v0.1.10, item 5): a slightly wider dark
    // stroke underneath the accent one, so the outline stays visible
    // on ANY tile — light artwork, pink art, white cards — instead
    // of vanishing into a tile of a similar color. The accent stroke
    // itself is unchanged on top of it.
    drawOutlineShape(Color.Black.copy(alpha = 0.55f), style, underlay = true, thicknessDp = thicknessDp, cornerRadiusPx = radiusPx)
    drawOutlineShape(color, style, underlay = false, thicknessDp = thicknessDp, cornerRadiusPx = radiusPx)
}

private fun DrawScope.drawOutlineShape(
    color: Color,
    style: FocusOutlineStyle,
    underlay: Boolean,
    thicknessDp: Float,
    cornerRadiusPx: Float,
) {
    // Dec 16 settings redo: the ring's weight is the user's thickness
    // setting (1..6dp, default 3 — the old fixed stroke). The dark
    // underlay rides 2.5dp wider, as before.
    val stroke = (if (underlay) thicknessDp + 2.5f else thicknessDp).dp.toPx()
    val radius = cornerRadiusPx.coerceAtMost(size.minDimension / 2f)
    val inset = stroke / 2f
    when (style) {
        FocusOutlineStyle.FULL -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = stroke)
            )
        }
        FocusOutlineStyle.CORNERS -> {
            val arm = min(28.dp.toPx(), size.minDimension * 0.3f)
            val left = inset
            val top = inset
            val right = size.width - inset
            val bottom = size.height - inset
            // Four L-shaped corner brackets.
            drawLine(color, Offset(left, top + arm), Offset(left, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(left, top), Offset(left + arm, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(right - arm, top), Offset(right, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(right, top), Offset(right, top + arm), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(left, bottom - arm), Offset(left, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(left, bottom), Offset(left + arm, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(right - arm, bottom), Offset(right, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(right, bottom), Offset(right, bottom - arm), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        FocusOutlineStyle.PARTIAL -> {
            // Top + bottom edges only — a lighter partial frame.
            val thin = (if (underlay) thicknessDp + 1.5f else (thicknessDp - 1f).coerceAtLeast(1f)).dp.toPx()
            val yTop = thin / 2f
            val yBottom = size.height - thin / 2f
            val partial = color.copy(alpha = if (underlay) 0.55f else 0.85f)
            drawLine(
                partial,
                Offset(inset + radius, yTop),
                Offset(size.width - inset - radius, yTop),
                strokeWidth = thin,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            drawLine(
                partial,
                Offset(inset + radius, yBottom),
                Offset(size.width - inset - radius, yBottom),
                strokeWidth = thin,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        FocusOutlineStyle.UNDERLINE -> {
            // Dec 16 settings redo (approved mockup): one bar under
            // the item, inset 12% on each side, round caps — the
            // lightest focus mark of the four.
            val y = size.height - stroke / 2f
            drawLine(
                color,
                Offset(size.width * 0.12f, y),
                Offset(size.width * 0.88f, y),
                strokeWidth = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

/** Theme focus cursors. Rift Glass keeps the existing outline path above. */
internal fun DrawScope.drawThemedFocus(
    pack: com.overclocked.launcher.data.RiftThemePack,
    accent: Color,
    thicknessDp: Float,
    cornerRadiusPx: Float,
) {
    val stroke = thicknessDp.dp.toPx()
    val inset = stroke / 2f
    when (pack.slots.focus) {
        com.overclocked.launcher.data.ThemeFocusCursor.CORAL_GLOW -> {
            drawRoundRect(
                accent.copy(alpha = 0.28f),
                topLeft = Offset(0f, 0f),
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                style = Stroke(width = stroke + 4.dp.toPx()),
            )
            drawRoundRect(
                accent,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                style = Stroke(width = stroke),
            )
        }
        com.overclocked.launcher.data.ThemeFocusCursor.NEON_RETICLE -> {
            val arm = min(22.dp.toPx(), size.minDimension * 0.28f)
            val neon = Color(pack.accent2)
            drawLine(neon, Offset(inset, inset + arm), Offset(inset, inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(inset, inset), Offset(inset + arm, inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(size.width - inset - arm, inset), Offset(size.width - inset, inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(inset, size.height - inset - arm), Offset(inset, size.height - inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(size.width - inset - arm, size.height - inset), Offset(size.width - inset, size.height - inset), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
            drawLine(neon, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - arm), stroke, cap = androidx.compose.ui.graphics.StrokeCap.Square)
        }
        com.overclocked.launcher.data.ThemeFocusCursor.PIXEL_ARROW -> {
            drawRect(Color(0xFFFFD23F), topLeft = Offset(0f, size.height - 6.dp.toPx()), size = Size(size.width, 6.dp.toPx()))
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(8.dp.toPx(), size.height / 2f - 8.dp.toPx())
                lineTo(18.dp.toPx(), size.height / 2f)
                lineTo(8.dp.toPx(), size.height / 2f + 8.dp.toPx())
                close()
            }
            drawPath(path, Color(0xFFFFD23F))
        }
        com.overclocked.launcher.data.ThemeFocusCursor.AQUA_GLOW -> {
            drawRoundRect(
                Color(0xFF38E4FF).copy(alpha = 0.55f),
                topLeft = Offset(-2f, -2f),
                size = Size(size.width + 4f, size.height + 4f),
                cornerRadius = CornerRadius(cornerRadiusPx + 4f, cornerRadiusPx + 4f),
                style = Stroke(width = stroke + 3.dp.toPx()),
            )
            drawRoundRect(
                Color(0xFFE8F7FF),
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                style = Stroke(width = stroke),
            )
        }
        com.overclocked.launcher.data.ThemeFocusCursor.RECESSED_KEY -> {
            drawRoundRect(
                Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
                size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            drawRoundRect(
                Color(0xFFFF5A1F),
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = stroke),
            )
        }
        com.overclocked.launcher.data.ThemeFocusCursor.HIGHLIGHTER -> {
            drawRect(accent.copy(alpha = 0.35f), topLeft = Offset(0f, size.height * 0.62f), size = Size(size.width, size.height * 0.38f))
            drawRect(
                Color(0xFF141311),
                topLeft = Offset(0f, 0f),
                size = Size(size.width, size.height),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawRect(Color(0xFF1D4ED8), topLeft = Offset(0f, 0f), size = Size(6.dp.toPx(), size.height))
        }
    }
}
