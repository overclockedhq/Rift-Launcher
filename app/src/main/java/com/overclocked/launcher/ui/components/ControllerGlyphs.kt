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
 * One button glyph. [xboxColor] is the colored circle used in Xbox mode; the
 * other layouts use their own console look (PlayStation: dark chip with a
 * colored vector symbol; Nintendo: light chip with the dark letter).
 */
@Composable
fun ButtonGlyph(key: String, xboxColor: Color?, size: Dp = 18.dp, fontSp: Float = 9.5f) {
    val type = LocalControllerType.current
    if (!isFace(key)) { KeyCap(controllerKeyLabel(key, type) ?: key, size, fontSp); return }
    when (type) {
        ControllerType.XBOX_360 -> Box(
            Modifier.size(size).background(xboxColor ?: Color(0xFF3A3942), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(key, style = mono(fontSp, 700, Color(0xFF121116))) }
        ControllerType.NINTENDO -> Box(
            Modifier.size(size).background(NsChip, CircleShape).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(controllerKeyLabel(key, type) ?: key, style = mono(fontSp, 700, NsInk)) }
        ControllerType.PLAYSTATION -> Box(
            Modifier.size(size).background(PsChip, CircleShape).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) { PsSymbol(key, Modifier.size(size * 0.56f)) }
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

@Composable
private fun KeyCap(label: String, size: Dp, fontSp: Float) {
    Box(
        Modifier.height(size).background(Color(0xFF3A3942), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, style = mono(fontSp - 0.5f, 700, Color(0xFFE8E6EE))) }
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
