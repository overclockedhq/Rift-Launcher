package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stroke icons copied from the locked Social panel mockup (24x24, 1.9 stroke). */
object NexusHubIcons {
    private fun stroke(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Chevron = stroke("nx-chevron", "M9 6l6 6-6 6")
    val Feed = stroke("nx-feed", "M4 5h16v11H8l-4 4z", "M8 9h8M8 12.5h5")
    val Messages = stroke("nx-messages", "M21 12a8 8 0 0 1-11.6 7.1L4 20.5l1.4-4.6A8 8 0 1 1 21 12z")
    val Clips = stroke("nx-clips", "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M10.5 9.2v5.6l4.6-2.8z")
    val Trophy = stroke(
        "nx-trophy",
        "M8 4h8v4a4 4 0 0 1-8 0z",
        "M8 6H5v1a3 3 0 0 0 3 3",
        "M16 6h3v1a3 3 0 0 1-3 3",
        "M12 12v4",
        "M9 20h6",
        "M10 16h4v4h-4z",
    )
    val Star = stroke("nx-star", "M12 3.5l2.6 5.3 5.9.9-4.2 4.1 1 5.8L12 16.9l-5.3 2.7 1-5.8-4.2-4.1 5.9-.9z")
    val Search = stroke("nx-search", "M11 11m-6.5 0a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0", "M20 20l-4-4")
}
