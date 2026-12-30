package com.overclocked.launcher.ui.screens.setup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class SetupIcon {
    Home, Layers, Bell, Sun, Moon, Bluetooth, Lock, Finger, Check, External,
    Folder, Plus, Game, Sliders, Fan, User, Image, Video, Shield
}

@Composable
internal fun SetupGlyph(
    icon: SetupIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    stroke: Float = 1.8f,
) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) {
            val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun p(block: Path.() -> Unit) = Path().apply(block)
            when (icon) {
                SetupIcon.Home -> {
                    drawPath(p { moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f) }, tint, style = style)
                    drawPath(p { moveTo(5f, 10f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 10f); moveTo(10f, 20f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 20f) }, tint, style = style)
                }
                SetupIcon.Layers -> {
                    drawPath(p { moveTo(12f, 3f); lineTo(22f, 8f); lineTo(12f, 13f); lineTo(2f, 8f); close() }, tint, style = style)
                    drawPath(p { moveTo(2f, 12f); lineTo(12f, 17f); lineTo(22f, 12f); moveTo(2f, 16f); lineTo(12f, 21f); lineTo(22f, 16f) }, tint, style = style)
                }
                SetupIcon.Bell -> {
                    drawPath(p {
                        moveTo(18f, 8f); cubicTo(18f, 4.7f, 15.3f, 2f, 12f, 2f); cubicTo(8.7f, 2f, 6f, 4.7f, 6f, 8f)
                        cubicTo(6f, 15f, 3f, 15f, 3f, 17f); lineTo(21f, 17f); cubicTo(21f, 15f, 18f, 15f, 18f, 8f)
                        moveTo(10f, 21f); lineTo(14f, 21f)
                    }, tint, style = style)
                }
                SetupIcon.Sun -> {
                    drawCircle(tint, 4f, Offset(12f, 12f), style = style)
                    listOf(
                        Offset(12f, 2f) to Offset(12f, 4f), Offset(12f, 20f) to Offset(12f, 22f),
                        Offset(2f, 12f) to Offset(4f, 12f), Offset(20f, 12f) to Offset(22f, 12f),
                        Offset(5f, 5f) to Offset(6.5f, 6.5f), Offset(17.5f, 17.5f) to Offset(19f, 19f),
                        Offset(5f, 19f) to Offset(6.5f, 17.5f), Offset(17.5f, 6.5f) to Offset(19f, 5f),
                    ).forEach { (a, b) -> drawLine(tint, a, b, stroke, StrokeCap.Round) }
                }
                SetupIcon.Moon -> {
                    drawPath(p {
                        moveTo(20.5f, 14f)
                        cubicTo(16.2f, 15.6f, 11.4f, 13.4f, 10f, 9.1f)
                        cubicTo(9.2f, 6.7f, 9.6f, 4.2f, 10.8f, 2.4f)
                        cubicTo(6.2f, 3.4f, 3f, 7.5f, 3f, 12.2f)
                        cubicTo(3f, 17.6f, 7.4f, 22f, 12.8f, 22f)
                        cubicTo(16.8f, 22f, 20.2f, 19.6f, 21.6f, 16.1f)
                        close()
                    }, tint, style = style)
                }
                SetupIcon.Bluetooth -> {
                    drawPath(p { moveTo(6f, 7f); lineTo(18f, 17f); lineTo(12f, 22f); lineTo(12f, 2f); lineTo(18f, 7f); lineTo(6f, 17f) }, tint, style = style)
                }
                SetupIcon.Lock -> {
                    drawRoundRect(tint, Offset(5f, 10f), androidx.compose.ui.geometry.Size(14f, 11f), androidx.compose.ui.geometry.CornerRadius(3f, 3f), style = style)
                    drawPath(p { moveTo(8f, 10f); lineTo(8f, 7f); cubicTo(8f, 4.8f, 9.8f, 3f, 12f, 3f); cubicTo(14.2f, 3f, 16f, 4.8f, 16f, 7f); lineTo(16f, 10f) }, tint, style = style)
                }
                SetupIcon.Finger -> {
                    drawPath(p {
                        moveTo(12f, 11f); cubicTo(12f, 16f, 11f, 19f, 9f, 21f)
                        moveTo(8f, 9f); cubicTo(8f, 6.8f, 9.8f, 5f, 12f, 5f); cubicTo(14.2f, 5f, 16f, 6.8f, 16f, 9f)
                        cubicTo(16f, 13f, 15.5f, 15f, 14.5f, 17f)
                        moveTo(5f, 6f); cubicTo(7.2f, 3.4f, 10.4f, 2f, 12f, 2f); cubicTo(15.2f, 2f, 18.2f, 3.8f, 19.6f, 6.6f)
                        moveTo(4f, 12f); cubicTo(4f, 15f, 3.5f, 17f, 2f, 19f)
                        moveTo(8f, 13f); cubicTo(8f, 16f, 7f, 18f, 6f, 19f)
                        moveTo(20f, 12f); lineTo(20f, 16f)
                    }, tint, style = style)
                    drawCircle(tint, 0.6f, Offset(12f, 7f))
                }
                SetupIcon.Check -> drawPath(p { moveTo(5f, 12f); lineTo(9.5f, 16.5f); lineTo(19f, 7f) }, tint, style = style)
                SetupIcon.External -> {
                    drawPath(p { moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); moveTo(20f, 4f); lineTo(11f, 13f) }, tint, style = style)
                    drawPath(p { moveTo(18f, 14f); lineTo(18f, 19f); lineTo(5f, 19f); lineTo(5f, 6f); lineTo(10f, 6f) }, tint, style = style)
                }
                SetupIcon.Folder -> {
                    drawPath(p {
                        moveTo(3f, 7f); cubicTo(3f, 5.9f, 3.9f, 5f, 5f, 5f); lineTo(10f, 5f); lineTo(12f, 8f); lineTo(19f, 8f)
                        cubicTo(20.1f, 8f, 21f, 8.9f, 21f, 10f); lineTo(21f, 19f); cubicTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
                        lineTo(5f, 21f); cubicTo(3.9f, 21f, 3f, 20.1f, 3f, 19f); close()
                    }, tint, style = style)
                }
                SetupIcon.Plus -> {
                    drawLine(tint, Offset(12f, 5f), Offset(12f, 19f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(5f, 12f), Offset(19f, 12f), stroke, StrokeCap.Round)
                }
                SetupIcon.Game -> {
                    drawPath(p {
                        moveTo(7f, 7f); lineTo(17f, 7f); cubicTo(20f, 7f, 22f, 11f, 22f, 16f)
                        cubicTo(22f, 20f, 19f, 20f, 17f, 17f); lineTo(7f, 17f); cubicTo(5f, 20f, 2f, 20f, 2f, 16f)
                        cubicTo(2f, 11f, 4f, 7f, 7f, 7f); close()
                        moveTo(7f, 10f); lineTo(7f, 15f); moveTo(4.5f, 12.5f); lineTo(9.5f, 12.5f)
                    }, tint, style = style)
                    drawCircle(tint, 0.7f, Offset(16f, 11f))
                    drawCircle(tint, 0.7f, Offset(18f, 14f))
                }
                SetupIcon.Sliders -> {
                    drawLine(tint, Offset(4f, 6f), Offset(20f, 6f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(4f, 12f), Offset(20f, 12f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(4f, 18f), Offset(20f, 18f), stroke, StrokeCap.Round)
                    drawCircle(tint, 2f, Offset(9f, 6f), style = style)
                    drawCircle(tint, 2f, Offset(15f, 12f), style = style)
                    drawCircle(tint, 2f, Offset(8f, 18f), style = style)
                }
                SetupIcon.Fan -> {
                    drawCircle(tint, 2f, Offset(12f, 12f), style = style)
                    drawPath(p {
                        moveTo(12f, 10f); cubicTo(8f, 8f, 9f, 2f, 13f, 2f); cubicTo(16f, 2f, 16f, 7f, 12f, 10f)
                        moveTo(14f, 12f); cubicTo(16f, 8f, 22f, 9f, 22f, 13f); cubicTo(22f, 16f, 17f, 16f, 14f, 12f)
                        moveTo(12f, 14f); cubicTo(16f, 16f, 15f, 22f, 11f, 22f); cubicTo(8f, 22f, 8f, 17f, 12f, 14f)
                        moveTo(10f, 12f); cubicTo(8f, 16f, 2f, 15f, 2f, 11f); cubicTo(2f, 8f, 7f, 8f, 10f, 12f)
                    }, tint, style = style)
                }
                SetupIcon.User -> {
                    drawCircle(tint, 4f, Offset(12f, 8f), style = style)
                    drawPath(p { moveTo(4f, 21f); cubicTo(4f, 17f, 7.5f, 14f, 12f, 14f); cubicTo(16.5f, 14f, 20f, 17f, 20f, 21f) }, tint, style = style)
                }
                SetupIcon.Image -> {
                    drawRoundRect(tint, Offset(3f, 3f), androidx.compose.ui.geometry.Size(18f, 18f), androidx.compose.ui.geometry.CornerRadius(3f, 3f), style = style)
                    drawCircle(tint, 1.5f, Offset(8.5f, 8.5f), style = style)
                    drawPath(p { moveTo(21f, 15f); lineTo(16f, 10f); lineTo(5f, 21f) }, tint, style = style)
                }
                SetupIcon.Video -> {
                    drawRoundRect(tint, Offset(3f, 5f), androidx.compose.ui.geometry.Size(13f, 14f), androidx.compose.ui.geometry.CornerRadius(2f, 2f), style = style)
                    drawPath(p { moveTo(16f, 10f); lineTo(21f, 7f); lineTo(21f, 17f); lineTo(16f, 14f) }, tint, style = style)
                }
                SetupIcon.Shield -> {
                    drawPath(p { moveTo(12f, 3f); lineTo(20f, 6f); lineTo(20f, 12f); cubicTo(20f, 17f, 12f, 21f, 12f, 21f); cubicTo(12f, 21f, 4f, 17f, 4f, 12f); lineTo(4f, 6f); close() }, tint, style = style)
                    drawPath(p { moveTo(8.5f, 12f); lineTo(11f, 14.5f); lineTo(15.5f, 9.5f) }, tint, style = style)
                }
            }
        }
    }
}
