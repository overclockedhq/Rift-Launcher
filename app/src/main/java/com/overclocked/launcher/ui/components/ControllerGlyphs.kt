package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.data.ControllerType

/**
 * v0.3.2: the controller layout chosen in Settings, provided at the root of
 * every window so each button hint can draw the matching glyph.
 *
 * Hints are written once in Xbox names, which are physical positions
 * (A = bottom, B = right, X = left, Y = top, LB / RB = bumpers, R2 = right
 * trigger). This maps them per layout exactly like [ControllerType]'s
 * existing position names, so what is drawn always matches what the button
 * does: Nintendo's bottom button is labelled B, PlayStation's is a Cross.
 */
val LocalControllerType = compositionLocalOf { ControllerType.XBOX_360 }

private val PsBlue = Color(0xFF6C9DE0)
private val PsRed = Color(0xFFE5606A)
private val PsPink = Color(0xFFD88BBF)
private val PsGreen = Color(0xFF4FC3A1)
private val PsChip = Color(0xFF2A2931)
private val NsChip = Color(0xFFE9E7EE)
private val NsInk = Color(0xFF1A1920)

/** Text label for a canonical key in the given layout (null for glyph-drawn PlayStation face buttons). */
fun controllerKeyLabel(key: String, type: ControllerType): String? = when (type) {
    ControllerType.XBOX_360 -> when (key) { "L1" -> "LB"; "R1" -> "RB"; "Start" -> "Start"; "Select" -> "Back"; else -> key }
    ControllerType.PLAYSTATION -> when (key) {
        "A", "B", "X", "Y" -> null
        "LB", "L1" -> "L1"; "RB", "R1" -> "R1"; "L2" -> "L2"; "R2" -> "R2"
        "Start" -> "Options"; "Select" -> "Create"
        else -> key
    }
    ControllerType.NINTENDO -> when (key) {
        "A" -> "B"; "B" -> "A"; "X" -> "Y"; "Y" -> "X"
        "LB", "L1" -> "L"; "RB", "R1" -> "R"; "L2" -> "ZL"; "R2" -> "ZR"
        "Start" -> "+"; "Select" -> "\u2212"
        else -> key
    }
}

/** Spoken / written name of a canonical key in the current layout ("Circle", "A", "ZR"). */
fun controllerKeyName(key: String, type: ControllerType): String = when (type) {
    ControllerType.PLAYSTATION -> when (key) { "A" -> "Cross"; "B" -> "Circle"; "X" -> "Square"; "Y" -> "Triangle"; else -> controllerKeyLabel(key, type) ?: key }
    else -> controllerKeyLabel(key, type) ?: key
}

private fun isFace(key: String) = key == "A" || key == "B" || key == "X" || key == "Y"

/**
 * Sally's Xbox hint colors (Chris Jan 1): green A, red B, blue X,
 * yellow Y — ring + letter in the button color. Canonical here so
 * EVERY hint surface matches the Consoles view; callers passing
 * null/accent/white no longer produce grey or coral face hints.
 * Bespoke hint chips should use this instead of local colors.
 * PlayStation/Nintendo styling is parked (Chris Jan 1): labels
 * still map by position, colors follow the physical button.
 */
fun xboxHintColor(key: String): Color? = when (key) {
    "A" -> Color(0xFF57C785)
    "B" -> Color(0xFFE05C5C)
    "X" -> Color(0xFF5AA0E8)
    "Y" -> Color(0xFFE0C34C)
    else -> null
}

/**
 * D-pad hint keys: "D-pad" (all four directions), "D-padLR" (left/right
 * emphasized — tab and column switching), "D-padUD" (up/down emphasized).
 * Single tokens on purpose: HintGlyph splits keys on spaces.
 */
fun isDpadKey(key: String) = key == "D-pad" || key == "D-padLR" || key == "D-padUD"

/**
 * One button glyph. [xboxColor] is the colored circle used in Xbox mode; the
 * other layouts use their own console look (PlayStation: dark chip with a
 * colored vector symbol; Nintendo: light chip with the dark letter).
 */
@Composable
fun ButtonGlyph(key: String, xboxColor: Color?, size: Dp = 18.dp, fontSp: Float = 9.5f) {
    val type = LocalControllerType.current
    if (isDpadKey(key)) { DpadGlyph(key, size); return }
    if (!isFace(key)) { KeyCap(controllerKeyLabel(key, type) ?: key, size, fontSp); return }
    // Sally's hint rings: thin stroke in the button color, letter in
    // that color, transparent fill. Layout still picks the printed label.
    // Jan 1 batch: canonical Xbox color wins over caller color (many
    // surfaces passed null/accent, rendering grey/coral hints deeper
    // in the UI while Consoles looked right).
    val ring = xboxHintColor(key) ?: xboxColor ?: Color(0xFFC9C6D2)
    val label = controllerKeyLabel(key, type) ?: key
    Box(
        Modifier.size(size).border(1.5.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = mono(fontSp, 700, ring)) }
}

@Composable
private fun ThemedFaceGlyph(
    key: String,
    theme: com.overclocked.launcher.data.RiftThemePack,
    size: Dp,
    fontSp: Float,
) {
    val accent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
    val label = controllerKeyLabel(key, LocalControllerType.current) ?: key
    when (com.overclocked.launcher.data.RiftCustomizationStore.resolvedGlyphs(theme)) {
        com.overclocked.launcher.data.ThemeGlyphStyle.GLASS_CIRCLES -> Box(
            Modifier.size(size).background(Color.White.copy(alpha = 0.10f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, Color(theme.ink))) }
        com.overclocked.launcher.data.ThemeGlyphStyle.CHAMFER_TAGS -> Box(
            Modifier.size(size).background(Color(theme.surface), RoundedCornerShape(2.dp))
                .border(1.dp, Color(theme.accent2), RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, accent)) }
        com.overclocked.launcher.data.ThemeGlyphStyle.PIXEL_BADGES -> Box(
            Modifier.size(size).background(Color(theme.surfaceHi))
                .border(2.dp, Color(theme.line)),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, Color(0xFFFFD23F))) }
        com.overclocked.launcher.data.ThemeGlyphStyle.AQUA_ORBS -> Box(
            Modifier.size(size).background(
                androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White, Color(0xFF38E4FF), Color(0xFF0A4A7A))),
                CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, Color(0xFF04203A))) }
        com.overclocked.launcher.data.ThemeGlyphStyle.RECESSED_CAPS -> Box(
            Modifier.size(size).background(Color(0xFF2A2D31), RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, Color(theme.accent2))) }
        com.overclocked.launcher.data.ThemeGlyphStyle.PRINT_STAMPS -> Box(
            Modifier.size(size).background(Color(0xFFFBF8F2), CircleShape)
                .border(2.dp, Color(0xFF141311), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, Color(0xFF141311))) }
    }
}

@Composable
private fun PsSymbol(key: String, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val w = s * 0.17f
        val stroke = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (key) {
            "A" -> { // Cross
                val p = w / 2f
                drawLine(PsBlue, Offset(p, p), Offset(s - p, s - p), strokeWidth = w, cap = StrokeCap.Round)
                drawLine(PsBlue, Offset(s - p, p), Offset(p, s - p), strokeWidth = w, cap = StrokeCap.Round)
            }
            "B" -> drawCircle(PsRed, radius = s / 2f - w / 2f, style = stroke) // Circle
            "X" -> drawRect(PsPink, topLeft = Offset(w / 2f, w / 2f), size = Size(s - w, s - w), style = stroke) // Square
            "Y" -> { // Triangle
                val path = Path().apply {
                    moveTo(s / 2f, w * 0.4f)
                    lineTo(s - w * 0.4f, s - w * 0.9f)
                    lineTo(w * 0.4f, s - w * 0.9f)
                    close()
                }
                drawPath(path, PsGreen, style = stroke)
            }
        }
    }
}

/**
 * D-pad glyph in the KeyCap chrome: a drawn plus whose emphasized axis
 * (left/right or up/down) is full-strength while the other pair dims.
 * The D-pad is identical on every layout, so the drawing does not change
 * with [LocalControllerType]; the cap colors follow the house non-face look.
 */
@Composable
private fun DpadGlyph(key: String, size: Dp) {
    val ink = Color(0xFFC9C6D2)
    Box(
        Modifier.size(size).border(1.5.dp, ink, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size * 0.62f)) {
            val s = this.size.minDimension
            val arm = s * 0.34f // arm thickness
            val lrAlpha = if (key == "D-padUD") 0.32f else 1f
            val udAlpha = if (key == "D-padLR") 0.32f else 1f
            drawRect(ink.copy(alpha = udAlpha), topLeft = Offset((s - arm) / 2f, 0f), size = Size(arm, s))
            drawRect(ink.copy(alpha = lrAlpha), topLeft = Offset(0f, (s - arm) / 2f), size = Size(s, arm))
            val chev = s * 0.16f
            val dark = Color(0xFF121116)
            if (key == "D-padLR") {
                val left = Path().apply {
                    moveTo(arm * 0.85f, s / 2f - chev)
                    lineTo(arm * 0.2f, s / 2f)
                    lineTo(arm * 0.85f, s / 2f + chev)
                    close()
                }
                val right = Path().apply {
                    moveTo(s - arm * 0.85f, s / 2f - chev)
                    lineTo(s - arm * 0.2f, s / 2f)
                    lineTo(s - arm * 0.85f, s / 2f + chev)
                    close()
                }
                drawPath(left, dark)
                drawPath(right, dark)
            } else if (key == "D-padUD") {
                val up = Path().apply {
                    moveTo(s / 2f - chev, arm * 0.85f)
                    lineTo(s / 2f, arm * 0.2f)
                    lineTo(s / 2f + chev, arm * 0.85f)
                    close()
                }
                val down = Path().apply {
                    moveTo(s / 2f - chev, s - arm * 0.85f)
                    lineTo(s / 2f, s - arm * 0.2f)
                    lineTo(s / 2f + chev, s - arm * 0.85f)
                    close()
                }
                drawPath(up, dark)
                drawPath(down, dark)
            }
        }
    }
}

@Composable
private fun KeyCap(label: String, size: Dp, fontSp: Float) {
    Box(
        Modifier.height(size).border(1.5.dp, Color(0xFFC9C6D2), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, style = mono(fontSp - 0.5f, 700, Color(0xFFC9C6D2))) }
}

/** A hint key, possibly several ("LB RB"), each drawn as a glyph for the current layout. */
@Composable
fun HintGlyph(key: String, color: Color?, size: Dp = 18.dp, fontSp: Float = 9.5f) {
    val parts = key.split(' ').filter { it.isNotEmpty() }
    if (parts.size <= 1) ButtonGlyph(key, color, size, fontSp)
    else Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        parts.forEach { ButtonGlyph(it, color, size, fontSp) }
    }
}

private val XboxAFill = Color(0xFF3FAE5A)
private val XboxBFill = Color(0xFFE05C5C)
private val XboxXFill = Color(0xFF3D7EFF)
private val XboxYFill = Color(0xFFE0C34C)
private val HintPillFill = Color(0xFF2A2931)
private val HintPillInk = Color(0xFFF2F0F5)

/**
 * Xbox-style filled hint glyph: face buttons are solid colored circles
 * with the letter inside, bumpers are rounded pills. Other layouts keep
 * the mapped printed label on the same filled chrome.
 */
@Composable
fun FilledHintGlyph(key: String, size: Dp = 22.dp, fontSp: Float = 11f) {
    val type = LocalControllerType.current
    val parts = key.split(' ').filter { it.isNotEmpty() }
    if (parts.size > 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            parts.forEach { FilledHintGlyph(it, size, fontSp) }
        }
        return
    }
    if (isDpadKey(key)) {
        DpadGlyph(key, size)
        return
    }
    val label = controllerKeyLabel(key, type) ?: key
    if (isFace(key)) {
        val fill = when (key) {
            "A" -> XboxAFill
            "B" -> XboxBFill
            "X" -> XboxXFill
            else -> XboxYFill
        }
        val ink = if (key == "Y") Color(0xFF1A1920) else Color.White
        Box(
            Modifier.size(size).background(fill, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = mono(fontSp, 700, ink)) }
        return
    }
    Box(
        Modifier
            .height(size)
            .background(HintPillFill, RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = mono(fontSp - 0.5f, 700, HintPillInk)) }
}
