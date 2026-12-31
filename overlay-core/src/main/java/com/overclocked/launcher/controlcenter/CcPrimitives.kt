package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.min
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * CSS `box-shadow: 0 0 <blur> <color>` — an outer glow drawn with a
 * framework shadow layer, clipped so it never tints the element itself
 * (translucent elements stay translucent).
 */
fun Modifier.glow(color: Color, blur: Dp, shape: Shape = CircleShape, spread: Dp = 0.dp, dx: Dp = 0.dp): Modifier = drawBehind {
    if (color.alpha <= 0f) return@drawBehind
    val sp = spread.toPx()
    val outline = shape.createOutline(Size(size.width + sp * 2, size.height + sp * 2), layoutDirection, this)
    val path = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
        translate(Offset(-sp, -sp))
    }
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        nc.save()
        nc.clipOutPath(path.asAndroidPath())
        val p = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            this.color = color.copy(alpha = 1f).toArgb()
            // CSS blur radius B ≈ gaussian sigma B/2; Android radius r → sigma ≈ 0.577r.
            // Snap to whole pixels: at fractional UI densities a
            // fractional shadow radius rasters into a soft second
            // edge beside the element's own border (the status
            // pill's double halo); integer densities are unchanged.
            setShadowLayer(
                (blur.toPx() * 0.87f).roundToInt().coerceAtLeast(1).toFloat(),
                dx.toPx().roundToInt().toFloat(),
                0f,
                color.toArgb()
            )
        }
        nc.drawPath(path.asAndroidPath(), p)
        nc.restore()
    }
}

/** CSS `outline: 1.5px dashed accent75%; outline-offset: 3px`. */
fun Modifier.dashedOutline(color: Color, radius: Dp = 16.dp, width: Dp = 1.5.dp, offset: Dp = 3.dp, solid: Boolean = false) =
    drawWithContent {
        drawContent()
        val o = offset.toPx() + width.toPx() / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(-o, -o),
            size = Size(size.width + 2 * o, size.height + 2 * o),
            cornerRadius = CornerRadius(radius.toPx() + o),
            style = Stroke(
                width = width.toPx(),
                pathEffect = if (solid) null else PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.5.dp.toPx())),
            ),
        )
    }

/**
 * v0.4.0 (31): inside an edit-mode section the inner options are locked, so
 * the edit highlight only lands on whole tiles and sections.
 */
val LocalCcEditLock = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Controller focus ring: white 2px ring 3px outside the element. */
fun Modifier.ccFocus(radius: Dp = 999.dp): Modifier = composed {
    if (LocalCcEditLock.current) return@composed this
    val refresh = LocalCcRefresh.current
    val accent = LocalCcAccent.current
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focused) {
                if (refresh) {
                    drawCcCornerFocus(accent)
                } else {
                    val o = 3.dp.toPx() + 1.dp.toPx()
                    val r = minOf(radius.toPx(), size.minDimension / 2) + o
                    drawRoundRect(
                        Color.White,
                        topLeft = Offset(-o, -o),
                        size = Size(size.width + 2 * o, size.height + 2 * o),
                        cornerRadius = CornerRadius(r),
                        style = Stroke(2.dp.toPx()),
                    )
                }
            }
        }
}

/** Settings four-corner outline with the left accent bar inside it. */
fun DrawScope.drawCcCornerFocus(color: Color) {
    val stroke = 3.dp.toPx()
    val inset = stroke / 2f
    val arm = min(28.dp.toPx(), size.minDimension * 0.3f)
    val left = inset
    val top = inset
    val right = size.width - inset
    val bottom = size.height - inset
    val barW = 3.dp.toPx()
    val barH = size.height * 0.46f
    drawRect(
        color = color,
        topLeft = Offset(left + 5.dp.toPx(), (size.height - barH) / 2f),
        size = Size(barW, barH),
    )
    drawLine(color, Offset(left, top + arm), Offset(left, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left + arm, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(right - arm, top), Offset(right, top), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + arm), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(left, bottom - arm), Offset(left, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(left, bottom), Offset(left + arm, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(right - arm, bottom), Offset(right, bottom), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - arm), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
}

/** Clickable without ripple, with the controller focus ring. */
/** Dec 16: optional focus hook so a tile can report controller focus (hold A opens lists). */
val LocalCcFocusHook = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

fun Modifier.ccClick(radius: Dp = 999.dp, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    if (LocalCcEditLock.current) return@composed this
    val focusHook = LocalCcFocusHook.current
    this.ccFocus(radius)
        .then(if (focusHook != null) Modifier.onFocusChanged { focusHook(it.isFocused) } else Modifier)
        .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
fun CcIcon(icon: ImageVector, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun Kicker(text: String, accent: Color, right: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = mono(10f, 600, accent, 0.14f))
        if (right != null) {
            Spacer(Modifier.weight(1f))
            Text(right.uppercase(), style = mono(9.5f, 600, Cc.Muted, 0.08f))
        }
    }
}

/** `.tiny-seg` */
@Composable
fun TinySeg(options: List<String>, selected: Int, accent: Color, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier
            .background(Cc.SegBg, CircleShape)
            .border(1.dp, Cc.Line, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .background(if (on) accent else Color.Transparent, CircleShape)
                    .ccClick { onSelect(i) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = sans(11.5f, 800, if (on) Color.White else Cc.Muted), maxLines = 1)
            }
        }
    }
}

/** `.strack` slider track with gradient fill and 18px white knob (display only; input added by caller). */
@Composable
fun SliderTrack(value: Float, accent: Color, height: Dp, modifier: Modifier = Modifier, fillFrom: Color = androidx.compose.ui.graphics.lerp(accent, Color.Black, 0.42f)) {
    Box(
        modifier
            .padding(vertical = 4.dp)
            .drawBehind {
                val h = height.toPx()
                val top = (size.height - h) / 2
                val r = CornerRadius(h / 2)
                drawRoundRect(Cc.Track, Offset(0f, top), Size(size.width, h), r)
                drawRoundRect(Cc.Line, Offset(0f, top), Size(size.width, h), r, style = Stroke(1.dp.toPx()))
                val w = (size.width * value.coerceIn(0f, 1f))
                if (w > 0f) {
                    drawIntoCanvas { c ->
                        val p = Paint().asFrameworkPaint().apply {
                            isAntiAlias = true
                            shader = android.graphics.LinearGradient(0f, 0f, w, 0f, fillFrom.toArgb(), accent.toArgb(), android.graphics.Shader.TileMode.CLAMP)
                            setShadowLayer(12.dp.toPx() * 0.87f, 0f, 0f, accent.copy(alpha = 0.45f).toArgb())
                        }
                        c.nativeCanvas.drawRoundRect(0f, top, w, top + h, h / 2, h / 2, p)
                    }
                }
                val kx = size.width * value.coerceIn(0f, 1f)
                drawIntoCanvas { c ->
                    val p = Paint().asFrameworkPaint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.WHITE
                        setShadowLayer(8.dp.toPx() * 0.87f, 0f, 2.dp.toPx(), Color.Black.copy(alpha = 0.5f).toArgb())
                    }
                    c.nativeCanvas.drawCircle(kx, size.height / 2, 9.dp.toPx(), p)
                }
            }
    )
}

@Composable
fun Glyph(letter: String, color: Color) {
    OverlayRuntime.host().HintGlyph(letter, color, size = 20.dp, fontSp = 11f)
}

@Composable
fun HintRow(hints: List<Triple<String, Color, String>>, onHint: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().drawBehind { drawLine(Cc.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }) {
        Row(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            hints.forEach { (g, c, label) ->
                Row(
                    Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onHint(g) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(g, c)
                    Spacer(Modifier.width(6.dp))
                    Text(label.uppercase(), style = mono(11f, 600, Cc.Muted, 0.1f))
                }
            }
        }
    }
}

val Pill = RoundedCornerShape(999.dp)
