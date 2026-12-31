package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.LocalSolidTiles
import com.overclocked.launcher.ui.theme.LocalTileAlpha
import com.overclocked.launcher.ui.theme.isGlassTheme

/** Sally widget-kit tokens, 1920x1080 mockup pixels. */
object HomeKit {
    val Accent = Color(0xFFE05C5C)
    val Bg = Color(0xFF121116)
    val Text = Color(0xFFF2F1F5)
    val Muted = Color(0xFFA3A1AC)
    val MutedLabel = Color(0xFF8F8D99)
    val Line = Color(0x14FFFFFF)
    val SurfaceTop = Color(0xE025232B)
    val SurfaceBottom = Color(0xE817161C)
    val Green = Color(0xFF66B98A)
    val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val ReflowEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    const val RadiusPx = 12f
    const val PadPx = 24f
    const val PadCompactYPx = 16f
    const val PadNarrowPx = 16f
    const val FocusMs = 240
    const val PressMs = 180
    const val ResizeMs = 560
    const val ContentOutMs = 180
    const val ContentInMs = 280
    const val LayoutStaggerCapMs = 120
    const val TabMs = 350
    const val ScrollMs = 480
    const val ModeColorMs = 250
    const val ModeUnderlineMs = 300
}

@Composable
fun kitRadius(): Dp = canvasPx(HomeKit.RadiusPx)

@Composable
fun kitShape() = RoundedCornerShape(kitRadius())

@Composable
fun kitTitle(px: Float, weight: Int = 500, color: Color = HomeKit.Text) =
    riftTitle(canvasSp(px), weight, color)

@Composable
fun kitSans(px: Float, weight: Int = 500, color: Color = HomeKit.Text) =
    sans(canvasSp(px), weight, color)

@Composable
fun kitMono(px: Float, weight: Int = 500, color: Color = HomeKit.MutedLabel, spacing: Float = 0.08f) =
    mono(canvasSp(px), weight, color, spacing)

/**
 * Content step for a widget at [cols] x [rows], matching
 * Sally's widget-kit widgets.js stepFor().
 */
fun kitStepFor(type: String, cols: Int, rows: Int): Int = when (type) {
    "jump" -> if (cols >= 8 && rows >= 3) 2 else if (cols >= 4 && rows >= 2) 1 else 0
    "app" -> when {
        cols == 1 && rows < 2 -> 0
        rows == 1 -> 1
        cols < 4 -> 2
        rows < 4 -> 3
        else -> 4
    }
    "game" -> when {
        rows == 1 -> 0
        cols < 4 && rows < 4 -> 1
        cols >= 6 && rows >= 4 -> 3
        else -> 2
    }
    "games" -> if (cols >= 4 && rows >= 3) 2 else if (rows >= 2 && cols >= 3) 1 else 0
    "temps" -> when {
        rows >= 5 && cols >= 4 -> 3
        rows == 1 -> 0
        cols <= 4 -> 1
        else -> 2
    }
    "battery" -> if (rows >= 3 && cols >= 3) 2 else if (rows >= 2 || cols >= 3) 1 else 0
    "pick" -> if (rows >= 3 && cols >= 6) 2 else if (rows >= 2 && cols >= 2) 1 else 0
    "drive" -> when {
        cols < 4 -> 0
        rows >= 2 -> 3
        cols >= 5 -> 2
        else -> 1
    }
    "favorites" -> if (rows >= 3 && cols >= 6) 2 else if (cols >= 6 && rows >= 2) 1 else 0
    "playtime" -> if (rows >= 4 && cols >= 6) 2 else if (cols >= 6) 1 else 0
    "hero" -> if (rows >= 4) 2 else if (rows >= 2) 1 else 0
    "photo" -> if (rows >= 3 && cols >= 6) 2 else if (rows >= 2) 1 else 0
    "storageStat" -> if (cols >= 4) 1 else 0
    "storage" -> if (cols >= 7) 1 else 0
    "today", "updates" -> if (rows >= 5) 2 else if (rows >= 3 && cols >= 3) 1 else 0
    "toggles" -> if (cols >= 6 && rows >= 3) 2 else if (rows >= 2) 1 else 0
    "captures" -> if (rows >= 4 && cols >= 6) 2 else if (cols >= 6) 1 else 0
    "points" -> if (rows >= 3 && cols >= 6) 2 else if (rows >= 2 && cols >= 4) 1 else 0
    "achievements" -> if (rows >= 4 && cols >= 6) 2 else if (rows >= 3 && cols >= 3) 1 else 0
    "next" -> if (rows >= 4) 2 else if (cols >= 6) 1 else 0
    "clock" -> if (rows >= 3 && cols >= 5) 2 else if (rows >= 2) 1 else 0
    "upnext" -> if (rows >= 4 && cols >= 6) 2 else if (cols >= 6) 1 else 0
    "free" -> if (rows >= 3 && cols >= 7) 2 else if (rows >= 2 && cols >= 5) 1 else 0
    else -> 0
}

fun kitTypeKey(typeName: String, statTarget: String? = null): String = when (typeName) {
    "JUMP_BACK_IN" -> "jump"
    "APP" -> "app"
    "GAME" -> "game"
    "STAT" -> if (statTarget == "storage") "storageStat" else "games"
    "THERMALS" -> "temps"
    "BATTERY_FORECAST" -> "battery"
    "PICK_FOR_ME" -> "pick"
    "DRIVE_MODES" -> "drive"
    "FAVORITES" -> "favorites"
    "PLAYTIME" -> "playtime"
    "HERO" -> "hero"
    "PHOTO" -> "photo"
    "STORAGE" -> "storage"
    "TODAY_SESSION" -> "today"
    "UPDATES" -> "updates"
    "QUICK_TOGGLES", "QUICK_SETTINGS" -> "toggles"
    "RECENT_CAPTURES" -> "captures"
    "ACHIEVEMENT_POINTS" -> "points"
    "ACHIEVEMENT_GAME" -> "achievements"
    "RA_NEXT_UNLOCK" -> "next"
    "CLOCK" -> "clock"
    "UP_NEXT" -> "upnext"
    "FREE_THIS_WEEK" -> "free"
    else -> typeName.lowercase()
}

@Composable
fun kitPad(cols: Int, rows: Int): Modifier {
    val h = when {
        cols == 1 -> canvasPx(HomeKit.PadNarrowPx)
        else -> canvasPx(HomeKit.PadPx)
    }
    val v = when {
        rows == 1 -> canvasPx(HomeKit.PadCompactYPx)
        cols == 1 -> canvasPx(HomeKit.PadNarrowPx)
        else -> canvasPx(HomeKit.PadPx)
    }
    return Modifier.padding(horizontal = h, vertical = v)
}

@Composable
fun Modifier.homeKitSurface(): Modifier {
    if (!isGlassTheme()) return this
    val alpha = when {
        LocalReduceEffects.current || LocalSolidTiles.current -> 1f
        else -> LocalTileAlpha.current
    }
    val top = HomeKit.SurfaceTop.copy(alpha = HomeKit.SurfaceTop.alpha * alpha)
    val bottom = HomeKit.SurfaceBottom.copy(alpha = HomeKit.SurfaceBottom.alpha * alpha)
    val radius = kitRadius()
    return this
        .clip(RoundedCornerShape(radius))
        .drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(top, bottom),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            )
            drawRect(
                color = Color.White.copy(alpha = 0.025f),
                topLeft = Offset.Zero,
                size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()),
            )
        }
}

@Composable
fun KitLabel(text: String, modifier: Modifier = Modifier, color: Color = HomeKit.MutedLabel) {
    Text(
        text.uppercase(),
        style = kitMono(13f, 500, color),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun KitHead(title: String, right: String? = null) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        KitLabel(title, Modifier.weight(1f, fill = false))
        if (right != null) KitLabel(right)
    }
}

@Composable
fun KitBar(fraction: Float, color: Color = Color(0xFFC8C6CF), modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(canvasPx(3f))
            .clip(RoundedCornerShape(canvasPx(1f)))
            .background(Color.White.copy(alpha = 0.11f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color)
        )
    }
}

@Composable
fun KitHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(HomeKit.Line))
}

@Composable
fun KitPrimaryButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .height(canvasPx(48f))
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(accent)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = canvasPx(24f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(8f)),
    ) {
        Text(label, style = kitSans(18f, 700, Color(0xFF171115)), maxLines = 1)
    }
}

@Composable
fun KitTextAction(label: String, key: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(8f)),
    ) {
        if (key != null) {
            Text(key, style = kitMono(12f, 500, HomeKit.MutedLabel, 0f))
        }
        Text(label, style = kitSans(17f, 500, Color(0xFFD1CFD7)), maxLines = 1)
    }
}

@Composable
fun KitNum(text: String, px: Float, color: Color = HomeKit.Text, modifier: Modifier = Modifier) {
    Text(text, style = kitTitle(px, 500, color), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

@Composable
fun KitFallback(name: String, summary: String?, cols: Int) {
    Column(Modifier.fillMaxSize().then(kitPad(cols, 1)), verticalArrangement = Arrangement.Center) {
        Text(name, style = kitSans(16f, 500, HomeKit.Text), maxLines = 2)
        if (cols > 1 && summary != null) {
            Spacer(Modifier.height(canvasPx(4f)))
            Text(summary, style = kitSans(16f, 400, HomeKit.Muted), maxLines = 2)
        }
    }
}

@Composable
fun KitMetric(
    label: String,
    value: String,
    unit: String? = null,
    bar: Float? = null,
    barColor: Color = HomeKit.Green,
    modifier: Modifier = Modifier,
    boxed: Boolean = false,
) {
    Column(
        modifier
            .then(
                if (boxed) Modifier
                    .border(1.dp, HomeKit.Line, RoundedCornerShape(canvasPx(8f)))
                    .padding(canvasPx(16f))
                else Modifier.padding(horizontal = canvasPx(16f))
            ),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        KitLabel(label)
        Row(verticalAlignment = Alignment.Bottom) {
            KitNum(value, if (boxed) 38f else 38f)
            if (unit != null) {
                Text(unit, style = kitTitle(16f, 400, Color(0xFFB7B4BF)), modifier = Modifier.padding(start = canvasPx(6f), bottom = canvasPx(4f)))
            }
        }
        if (bar != null) KitBar(bar, barColor)
    }
}

@Composable
fun RowScope.KitHairlineCol() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(HomeKit.Line))
}
