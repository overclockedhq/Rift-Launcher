package com.overclocked.launcher.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun strokeIcon(name: String, vararg paths: String): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { data ->
        builder.addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

internal val SettingsDownloadIcon = strokeIcon(
    "settings-download",
    "M12 3v12m-5-5 5 5 5-5",
    "M4 17v3h16v-3",
)
internal val SettingsPaletteIcon = strokeIcon(
    "settings-palette",
    "M12 3a9 9 0 1 0 0 18h1.5a2 2 0 0 0 1.4-3.4 2 2 0 0 1 1.4-3.4H18a3 3 0 0 0 3-3A9 9 0 0 0 12 3Z",
    "M7.5 11a1 1 0 1 0 0.01 0",
    "M10 7a1 1 0 1 0 0.01 0",
    "M15 7.5a1 1 0 1 0 0.01 0",
)
internal val SettingsBrushIcon = strokeIcon(
    "settings-brush",
    "M14 4l6 6-8.5 8.5a3 3 0 0 1-4.2 0 3 3 0 0 1 0-4.2Z",
    "M5 19c-1 1-2 1-3 1 1-1 1-2 1-3",
)
internal val SettingsLibraryIcon = strokeIcon(
    "settings-library",
    "M4 5h4v15H4zM10 5h4v15h-4z",
    "m16.5 6 3.5-.8 2.6 13.6-3.5.8z",
)
internal val SettingsRadioIcon = strokeIcon(
    "settings-radio",
    "M4 10h16v10H4z",
    "m7 10 9-6",
    "M9 15m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
    "M14 13.5h4M14 16.5h4",
)
internal val SettingsLayersIcon = strokeIcon(
    "settings-layers",
    "m12 3 9 5-9 5-9-5z",
    "m3 12 9 5 9-5",
)
internal val SettingsPersonIcon = strokeIcon(
    "settings-person",
    "M12 8m-4 0a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
    "M4 21c0-4 3.5-7 8-7s8 3 8 7",
)
internal val SettingsGearIcon = strokeIcon(
    "settings-gear",
    "M12 12m-3.2 0a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0",
    "M12 2.8v2.4m0 13.6v2.4M2.8 12h2.4m13.6 0h2.4M5.5 5.5l1.7 1.7m9.6 9.6 1.7 1.7m0-13-1.7 1.7M7.2 16.8l-1.7 1.7",
)
internal val SettingsChipIcon = strokeIcon(
    "settings-chip",
    "M6 6h12v12H6z",
    "M9 2.5v3.5m6-3.5v3.5M9 18v3.5m6-3.5v3.5M2.5 9H6m-3.5 6H6m12-6h3.5M18 15h3.5",
)
