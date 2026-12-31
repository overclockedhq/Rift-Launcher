package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Stroke icons copied from Sally's All Apps options prototype (`app-options--app.js`).
 * 24x24 viewBox, 1.7 stroke, round caps and joins.
 */
object SallyStrokeIcons {
    private fun stroke(name: String, vararg paths: String, width: Float = 1.7f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Play = stroke("sally-play", "M8 5l11 7-11 7z")
    val Star = stroke("sally-star", "M12 3l2.8 5.8 6.4.9-4.6 4.5 1.1 6.4-5.7-3-5.7 3 1.1-6.4L2.8 9.7l6.4-.9z")
    val Pin = stroke("sally-pin", "M9 3h6l-1 6 4 4v2H6v-2l4-4z", "M12 15v6")
    val Check = stroke("sally-check", "M5 12l4 4L19 6")
    val Image = stroke(
        "sally-image",
        "M6 3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3z",
        "M8.5 8.5m-1.5 0a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0",
        "M3 17l6-6 4 4 3-3 5 5",
    )
    val Edit = stroke("sally-edit", "M15 5l4 4", "M4 20l4-1L21 6l-4-4L4 15z")
    val Swap = stroke("sally-swap", "M4 7h16", "M16 3l4 4-4 4", "M20 17H4", "M8 13l-4 4 4 4")
    val Reset = stroke("sally-reset", "M3 11a9 9 0 1 1 2.5 7", "M3 4v7h7")
    val Info = stroke("sally-info", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", "M12 11v6", "M12 7h.01")
    val Trash = stroke("sally-trash", "M3 6h18", "M9 6V3h6v3", "M5 6l1 15h10l1-15", "M10 10v7", "M14 10v7")
    val Tag = stroke("sally-tag", "M20 13L13 20l-9-9V4h7z", "M8.5 8.5m-1 0a1 1 0 1 0 2 0a1 1 0 1 0-2 0")
    val Right = stroke("sally-right", "M9 5l7 7-7 7")
    val Left = stroke("sally-left", "M15 5l-7 7 7 7")
    val Down = stroke("sally-down", "M5 9l7 7 7-7")
}
