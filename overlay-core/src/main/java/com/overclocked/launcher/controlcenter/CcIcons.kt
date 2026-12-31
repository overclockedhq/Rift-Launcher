package com.overclocked.launcher.controlcenter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The mockup's inline SVG <symbol> set (24x24 viewBox, 1.8 stroke, round
 * caps/joins), converted path-for-path. Circles and rects are expanded to
 * path strings so every icon is a plain stroked [ImageVector].
 */
object CcIcons {
    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

    private fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float) =
        "M${x + rx},${y}h${w - 2 * rx}a$rx,$rx 0 0 1 $rx,$rx" +
            "v${h - 2 * rx}a$rx,$rx 0 0 1 ${-rx},$rx" +
            "h${-(w - 2 * rx)}a$rx,$rx 0 0 1 ${-rx},${-rx}" +
            "v${-(h - 2 * rx)}a$rx,$rx 0 0 1 $rx,${-rx}z"

    private fun icon(
        name: String,
        strokes: List<String>,
        fills: List<String> = emptyList(),
        width: Float = 1.8f,
    ): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        strokes.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        fills.forEach { b.addPath(pathData = addPathNodes(it), fill = SolidColor(Color.White)) }
        return b.build()
    }

    val Wifi = icon("wifi", listOf("M5 12.5a9 9 0 0 1 14 0", "M8.2 15.5a5 5 0 0 1 7.6 0"), listOf(circle(12f, 19f, 1.2f)))
    val Bluetooth = icon("bt", listOf("M7 7l10 10-5 5V2l5 5L7 17"))
    val Moon = icon("moon", listOf("M15 3.5A8.5 8.5 0 1 0 20.5 14 7 7 0 0 1 15 3.5z"))
    val Plane = icon("plane", listOf("M21 16v-2l-8-5V3.5a1.5 1.5 0 0 0-3 0V9L2 14v2l8-2.5V19l-2 1.5V22l3.5-1 3.5 1v-1.5L13 19v-5.5L21 16z"))
    val Bolt = icon("bolt", listOf("M13 2 4 14h8l-1 8 9-12h-8l1-8z"))
    val Fan = icon("fan", listOf("M12 12c0-4 1.2-7.5 4.2-8.2 1.6 2.6.6 6.2-1.4 8.2", "M12 12c3.5 2 7.1 2.4 9.2.2-1.4-2.8-5-3.6-8.2-2.6", "M12 12c-3.5 2-4.8 5.4-3.2 8.2 3-.4 5.4-3.2 5.8-6.4", "M12 12c-2-3.5-5.6-5.2-8.4-3.8 1.2 2.9 4.4 4.6 7.6 4.2"), listOf(circle(12f, 12f, 1.6f)))
    val Pad = icon("pad", listOf(rect(2f, 7f, 20f, 11f, 4f), "M7 12h.01M9.5 10v4M7.5 12h3M16 11.2h.01M18 13h.01"))
    val Trig = icon("trig", listOf("M4 16V9a4 4 0 0 1 4-4h8a4 4 0 0 1 4 4v7", "M8 16h8", "M7 12h2M15 12h2"))
    val Led = icon("led", listOf(circle(12f, 12f, 4f), "M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2"))
    val Hz = icon("hz", listOf(rect(3f, 4f, 18f, 14f, 2f), "M8 20h8M7 12h3l2-3 2 6 2-3h1"))
    val Record = icon("record", listOf(circle(12f, 12f, 8.5f), circle(12f, 12f, 4f)))
    val Cam = icon("cam", listOf("M4 8h3l2-3h6l2 3h3v11H4V8z", circle(12f, 13f, 3.2f)))
    val Ram = icon("ram", listOf(rect(3f, 7f, 18f, 10f, 2f), "M7 7v10M11 7v10M15 7v10M6 17v3M18 17v3"))
    val Sun = icon("sun", listOf(circle(12f, 12f, 3.5f), "M12 2.5v2.5M12 19v2.5M2.5 12h2.5M19 12h2.5M5.2 5.2l1.8 1.8M17 17l1.8 1.8M18.8 5.2 17 7M7 17l-1.8 1.8"))
    val Vol = icon("vol", listOf("M4 10v4h4l5 4V6l-5 4H4z", "M16.5 8.5a5 5 0 0 1 0 7"))
    val Play = icon("play", emptyList(), listOf("M9 6.5v11l9-5.5-9-5.5z"))
    val Pause = icon("pause", emptyList(), listOf(rect(6f, 5f, 4f, 14f, 1f), rect(14f, 5f, 4f, 14f, 1f)))
    val Prev = icon("prev", emptyList(), listOf(rect(6f, 5f, 2f, 14f, 0.5f), "M18 5v14L9 12z"))
    val Next = icon("next", emptyList(), listOf(rect(16f, 5f, 2f, 14f, 0.5f), "M6 5v14l9-7z"))
    val CloseX = icon("close", listOf("M6 6l12 12M18 6 6 18"), width = 2f)
    // 0.5.6 library polish: playlist card icons (mockup B).
    val Star = icon("star", emptyList(), listOf("M12 2.6l2.8 6 6.6.8-4.9 4.5 1.3 6.5L12 17.2l-5.8 3.2 1.3-6.5L2.6 9.4l6.6-.8z"))
    val Shuffle = icon("shuffle", listOf("M4 6h3.5L16 18h4", "M4 18h3.5l2.6-3.6", "M13.9 9.6L16 6h4", "M17.2 3.2L20 6l-2.8 2.8", "M17.2 15.2L20 18l-2.8 2.8"))
    val Bars = icon("bars", emptyList(), listOf(rect(4f, 12f, 4f, 8f, 1f), rect(10f, 7f, 4f, 13f, 1f), rect(16f, 3f, 4f, 17f, 1f)))
    val Chev = icon("chev", listOf("M14 6l-6 6 6 6"), width = 2.2f)

    // Add-tray tiles (not drawn in the mockup's symbol set; same stroke language).
    val Flashlight = icon("flash", listOf("M8 2h8v5l-2 3v12h-4V10L8 7V2z", "M8 7h8", "M12 13v2"))
    val ScreenOn = icon("screenon", listOf(rect(6f, 2f, 12f, 20f, 2.5f), "M10.5 18.5h3", circle(12f, 10f, 2.5f)))
    val Vibration = icon("vibe", listOf(rect(8f, 4f, 8f, 16f, 2f), "M4.5 8v8M19.5 8v8M2 10v4M22 10v4"))
    val ChargeLimit = icon("charge", listOf(rect(2f, 7f, 18f, 10f, 2.5f), "M22 11v2", "M6 10v4M9.5 10v4M13 10v4"))
    val Fps = icon("fps", listOf(rect(3f, 4f, 18f, 14f, 2f), "M7 14V9h3M7 11.5h2.5M12.5 14V9h1.8a1.5 1.5 0 0 1 0 3h-1.8M17 9h-.8a1.2 1.2 0 0 0 0 2.4h.6a1.2 1.2 0 0 1 0 2.4H16"))
    val Bell = icon("bell", listOf("M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15L6 16z", "M10 20.5a2 2 0 0 0 4 0"))
    val Plus = icon("plus", listOf("M12 5v14M5 12h14"), width = 2.2f)
    val Minus = icon("minus", listOf("M6 12h12"), width = 2.6f)
    val Dots = icon("dots", emptyList(), listOf(circle(9f, 7f, 1.6f), circle(15f, 7f, 1.6f), circle(9f, 12f, 1.6f), circle(15f, 12f, 1.6f), circle(9f, 17f, 1.6f), circle(15f, 17f, 1.6f)))

    // Metrics overlay pill (v0.4.2): padlock for the lock button, check for the picker.
    val Lock = icon("lock", listOf("M8 10.5V7.5a4 4 0 0 1 8 0v3", rect(5f, 10.5f, 14f, 10.5f, 2f)))
    val Check = icon("check", listOf("M4.5 12.5l5 5 10-11"))

    // GPU driver popup refresh (Dec 15 mockup): download arrow, CPU chip, bold check.
    val Download = icon("download", listOf("M12 3v12", "M7 10l5 5 5-5", "M4 21h16"), width = 2.6f)
    val Chip = icon("chip", listOf(rect(7f, 7f, 10f, 10f, 2f), "M10 2v3M14 2v3M10 19v3M14 19v3M2 10h3M2 14h3M19 10h3M19 14h3"), width = 2f)
    val CheckBold = icon("checkbold", listOf("M4 12.5l5 5L20 6.5"), width = 3f)

    // 0.5.6 home widgets (storage / updates / battery forecast / today).
    val Disk = icon("disk", listOf(rect(3f, 4f, 18f, 7f, 2f), rect(3f, 13f, 18f, 7f, 2f), "M6.5 7.5h.01M6.5 16.5h.01"))
    val Refresh = icon("refresh", listOf("M20 12a8 8 0 1 1-2.3-5.6", "M20 3v5h-5"))
    val Battery = icon("battery", listOf(rect(2f, 7f, 18f, 10f, 2.5f), "M22 11v2"), listOf(rect(5f, 10f, 7f, 4f, 1f)))
    val Clock = icon("clock", listOf(circle(12f, 12f, 9f), "M12 7v5l3.5 2"))

    // 0.5.6 home widgets, part 2 (thermals / quick toggles / captures).
    val Thermometer = icon(
        "thermo",
        listOf("M10 13.6V5a2 2 0 1 1 4 0v8.6a4.5 4.5 0 1 1-4 0z", "M12 9v7")
    )
    val Sliders = icon(
        "sliders",
        listOf("M4 7h9M17 7h3M4 17h3M11 17h9", circle(15f, 7f, 2.2f), circle(9f, 17f, 2.2f))
    )

    // 0.5.6 home widgets, part 3 (next unlock / up next / pick / free).
    val Trophy = icon(
        "trophy",
        listOf(
            "M7 4h10v5a5 5 0 0 1-10 0V4z",
            "M7 5H4a3 3 0 0 0 3.2 3M17 5h3a3 3 0 0 1-3.2 3",
            "M12 14v3M8.5 20h7M10 17h4l.7 3H9.3L10 17z"
        )
    )
    val ListIcon = icon(
        "list",
        listOf("M8.5 6H20M8.5 12H20M8.5 18H20", "M4 6h.01M4 12h.01M4 18h.01"),
        width = 2.2f
    )
    val Dice = icon(
        "dice",
        listOf(rect(4f, 4f, 16f, 16f, 3.5f)),
        listOf(
            circle(8.5f, 8.5f, 1.5f), circle(15.5f, 8.5f, 1.5f),
            circle(12f, 12f, 1.5f),
            circle(8.5f, 15.5f, 1.5f), circle(15.5f, 15.5f, 1.5f)
        )
    )
    val Gift = icon(
        "gift",
        listOf(
            rect(4f, 10f, 16f, 10f, 1.5f),
            "M3 7h18v3H3zM12 7v13",
            "M12 7a2.5 2.5 0 1 1 2.5-2.5c0 1.7-2.5 2.5-2.5 2.5zM12 7a2.5 2.5 0 1 0-2.5-2.5C9.5 6.2 12 7 12 7z"
        )
    )

    // Round 2 Y-menu sheets: the mockups' stroke icons, same style.
    val Home = icon("home", listOf("M4 11.5 12 4l8 7.5", "M6.5 9.5V20h11V9.5", "M10 20v-5h4v5"))
    val Target = icon("target", listOf(circle(12f, 12f, 9f), circle(12f, 12f, 5f)), listOf(circle(12f, 12f, 1.4f)))
    val Share = icon("share", listOf("M12 15V4", "M8 7.5 12 3.5 16 7.5", "M5 12v8h14v-8"))
    val EyeOff = icon("eyeoff", listOf("M2.5 12c2.7-4.3 6-6.5 9.5-6.5S18.8 7.7 21.5 12c-2.7 4.3-6 6.5-9.5 6.5S5.2 16.3 2.5 12z", "M4 4l16 16"))
    val Swap = icon("swap", listOf("M7 4 3.5 7.5 7 11", "M3.5 7.5H20", "M17 13l3.5 3.5L17 20", "M20.5 16.5H4"))
    val Layers = icon("layers", listOf("M12 3.5 21 8l-9 4.5L3 8l9-4.5z", "M3.5 12.5 12 16.8l8.5-4.3", "M3.5 16.5 12 20.8l8.5-4.3"))
    val Trash = icon("trash", listOf("M4.5 6.5h15", "M9.5 6V4h5v2", "M6.5 6.5l1 13.5h9l1-13.5", "M10 10.5v6M14 10.5v6"))
    val Pin = icon("pin", listOf("M9 4h6l-1 6 3 3H7l3-3-1-6z", "M12 13v7"))
    val Info = icon("info", listOf(circle(12f, 12f, 9f), "M12 11v5"), listOf(circle(12f, 7.8f, 1.2f)))
    val ImageIcon = icon("image", listOf(rect(3f, 5f, 18f, 14f, 2f), circle(9f, 10f, 1.8f), "M4 18l5-5 3.5 3.5L16 13l4 4"))
    val ChevRight = icon("chevright", listOf("M9.5 5.5 16 12l-6.5 6.5"), width = 2.2f)
    val Pencil = icon("pencil", listOf("M4 20l1-4L16.5 4.5a2.1 2.1 0 0 1 3 3L8 19l-4 1z", "M14.5 6.5l3 3"))
    val GridIcon = icon("grid", listOf(rect(4f, 4f, 7f, 7f, 1.5f), rect(13f, 4f, 7f, 7f, 1.5f), rect(4f, 13f, 7f, 7f, 1.5f), rect(13f, 13f, 7f, 7f, 1.5f)))
    // Home refresh (Dec 19, 2026): the milestone flag — the
    // Next unlock widget's milestones face and its Y Source row.
    val Flag = icon("flag", listOf("M6 21V4", "M6 5c3-2 6 2 10 0v8c-4 2-7-2-10 0"))
}
