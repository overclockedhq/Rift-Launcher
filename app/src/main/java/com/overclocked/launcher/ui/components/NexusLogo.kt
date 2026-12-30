package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Nexus Orbit Duo mark, copied from orbit-4-orbit-duo.svg.
 * Single-color and tintable. Swap the drawing here if the owner
 * replaces the placeholder logo.
 */
@Composable
fun NexusLogo(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 100f
        scale(s, s, pivot = Offset.Zero) {
            rotate(degrees = -18f, pivot = Offset(50f, 50f)) {
                val orbit = Path().apply {
                    addOval(Rect(Offset(50f - 41f, 50f - 24f), Size(82f, 48f)))
                }
                val stroke = Stroke(width = 9.5f, cap = StrokeCap.Butt)
                val behindHole = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(-10f, -10f, 110f, 110f))
                    addOval(Rect(Offset(50f - 24f, 50f - 24f), Size(48f, 48f)))
                }
                val satGap = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(-10f, -10f, 110f, 110f))
                    addOval(Rect(Offset(9f - 12f, 50f - 12f), Size(24f, 24f)))
                    addOval(Rect(Offset(91f - 12f, 50f - 12f), Size(24f, 24f)))
                }
                val backHalf = Path().apply { addRect(Rect(-10f, -10f, 110f, 50.5f)) }
                val frontHalf = Path().apply { addRect(Rect(-10f, 49.5f, 110f, 111f)) }

                clipPath(behindHole) {
                    clipPath(backHalf) {
                        clipPath(satGap) {
                            drawPath(orbit, color = tint, style = stroke)
                        }
                    }
                }
            }
            drawCircle(color = tint, radius = 18.5f, center = Offset(50f, 50f))
            rotate(degrees = -18f, pivot = Offset(50f, 50f)) {
                val orbit = Path().apply {
                    addOval(Rect(Offset(50f - 41f, 50f - 24f), Size(82f, 48f)))
                }
                val stroke = Stroke(width = 9.5f, cap = StrokeCap.Butt)
                val satGap = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(-10f, -10f, 110f, 110f))
                    addOval(Rect(Offset(9f - 12f, 50f - 12f), Size(24f, 24f)))
                    addOval(Rect(Offset(91f - 12f, 50f - 12f), Size(24f, 24f)))
                }
                val frontHalf = Path().apply { addRect(Rect(-10f, 49.5f, 110f, 111f)) }
                clipPath(frontHalf) {
                    clipPath(satGap) {
                        drawPath(orbit, color = tint, style = stroke)
                    }
                }
                drawCircle(color = tint, radius = 8f, center = Offset(9f, 50f))
                drawCircle(color = tint, radius = 8f, center = Offset(91f, 50f))
            }
        }
    }
}
