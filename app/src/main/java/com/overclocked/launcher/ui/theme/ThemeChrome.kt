package com.overclocked.launcher.ui.theme

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.RiftThemePack
import com.overclocked.launcher.data.ThemeCornerStyle
import com.overclocked.launcher.data.ThemeNavStyle

/** ClusterTune always uses the Cyberpunk games-list chamfer, styled per theme. */
val ClusterTuneCardShape: Shape = ChamferShape(12.dp)
val ClusterTuneChipShape: Shape = ChamferShape(6.dp)

fun themeBaseId(pack: RiftThemePack = RiftThemeLive.pack): String =
    if (pack.builtIn) pack.id else pack.baseId.ifBlank { pack.id }

fun isGlassTheme(pack: RiftThemePack = RiftThemeLive.pack): Boolean =
    pack.id == RiftThemePack.GLASS_ID || themeBaseId(pack) == "glass"

@Composable
fun themeWidgetShape(pack: RiftThemePack = LocalRiftTheme.current): Shape = when (themeBaseId(pack)) {
    "cyber" -> ChamferShape(10.dp)
    "bit" -> RoundedCornerShape(0.dp)
    "aero" -> RoundedCornerShape(18.dp)
    "field" -> RoundedCornerShape(4.dp)
    "zine" -> RoundedCornerShape(0.dp)
    else -> RoundedCornerShape(20.dp)
}

fun themeWidgetRadius(pack: RiftThemePack = RiftThemeLive.pack): Dp = when (themeBaseId(pack)) {
    "aero" -> 18.dp
    "field" -> 4.dp
    "glass" -> 20.dp
    else -> 0.dp
}

fun themeBorderWidth(pack: RiftThemePack = RiftThemeLive.pack): Dp = when (themeBaseId(pack)) {
    "bit", "zine" -> 2.dp
    "cyber" -> 1.5.dp
    else -> 1.dp
}

fun themeBorderColor(pack: RiftThemePack = RiftThemeLive.pack): Color = when (themeBaseId(pack)) {
    "cyber" -> Color(pack.accent2)
    "bit" -> Color(0xFFF2E9C9)
    "zine" -> Color(0xFF141311)
    "aero" -> Color(0xD6E8F7FF)
    "field" -> Color(0x33FFFFFF)
    else -> Color(0x1CFFFFFF)
}

fun themeKicker(pack: RiftThemePack, glass: String): String = when (themeBaseId(pack)) {
    "cyber" -> "// " + glass.uppercase().replace(" ", "_")
    "bit" -> glass.uppercase()
    "field" -> glass.uppercase()
    "zine" -> glass
    else -> glass
}

fun themeJumpKicker(pack: RiftThemePack): String = when (themeBaseId(pack)) {
    "cyber" -> "// JUMP_BACK_IN  TARGET_LOCK"
    "bit" -> "CONTINUE?"
    "field" -> "RESUME · SLOT A"
    "zine" -> "CONTINUE READING"
    "aero" -> "JUMP BACK IN"
    else -> "JUMP BACK IN"
}

fun themePlayLabel(pack: RiftThemePack, resume: Boolean): String = when (themeBaseId(pack)) {
    "cyber" -> if (resume) "RESUME" else "LAUNCH"
    "bit" -> if (resume) "RESUME" else "START"
    "field" -> if (resume) "RESUME" else "LAUNCH"
    else -> if (resume) "Resume" else "Play"
}

fun themeDetailsLabel(pack: RiftThemePack): String = when (themeBaseId(pack)) {
    "cyber", "field" -> "DETAILS"
    "bit" -> "DETAILS"
    else -> "Game details"
}

fun themeTileShape(corner: Dp = 12.dp, pack: RiftThemePack = RiftThemeLive.pack): Shape = when (themeBaseId(pack)) {
    "cyber" -> ChamferShape(10.dp)
    "bit", "zine" -> RoundedCornerShape(0.dp)
    "aero" -> RoundedCornerShape(16.dp)
    "field" -> RoundedCornerShape(4.dp)
    else -> RoundedCornerShape(corner)
}

fun themePillShape(pack: RiftThemePack = RiftThemeLive.pack): Shape = when (themeBaseId(pack)) {
    "cyber" -> ChamferShape(6.dp)
    "bit", "zine" -> RoundedCornerShape(0.dp)
    "field" -> RoundedCornerShape(4.dp)
    else -> RoundedCornerShape(999.dp)
}

fun themeDockShape(pack: RiftThemePack = RiftThemeLive.pack): Shape = when (themeBaseId(pack)) {
    "cyber" -> ChamferShape(8.dp)
    "bit", "zine" -> RoundedCornerShape(0.dp)
    "field" -> RoundedCornerShape(6.dp)
    "aero" -> RoundedCornerShape(22.dp)
    else -> RoundedCornerShape(999.dp)
}

fun playCyberdeckChirp() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 55)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 80)
    }
}

fun playGlitchBuzz() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 40)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 50)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 90)
    }
}

/**
 * The old Cyberpunk overlay drew a scanning tear line on top of menus
 * about once a second. That overlay is gone. Static scanlines stay on
 * the theme backdrop, behind the UI. Call sites can keep this modifier.
 */
fun Modifier.cyberGlitchSafe(): Modifier = this

fun Modifier.cyberGlitch(active: Boolean = true, strong: Boolean = false): Modifier = this

class ChamferShape(private val cut: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(size.minDimension / 3f)
        val path = Path().apply {
            moveTo(c, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(0f, size.height)
            lineTo(0f, c)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Extra space reserved so non-stock status chrome does not cover content. */
data class ThemeChromeInsets(
    val start: Dp = 0.dp,
    val end: Dp = 0.dp,
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp,
)

val ThemeRightSidebarWidth = 36.dp
val ThemeBottomStatusHeight = 44.dp

/**
 * Shared across themes, widget-only layouts, and remixes.
 * Stock Rift keeps the top status bar. Any other placement
 * (right sidebar, bottom strip) reports the edge it occupies.
 */
fun themeChromeInsets(
    pack: RiftThemePack = RiftThemeLive.pack,
    showStatus: Boolean = true,
    fullLayout: Boolean = false,
): ThemeChromeInsets {
    if (!showStatus) return ThemeChromeInsets()
    return when (pack.slots.nav) {
        ThemeNavStyle.LEFT_TELEMETRY -> ThemeChromeInsets(end = ThemeRightSidebarWidth)
        ThemeNavStyle.ICON_RIBBON, ThemeNavStyle.CABINET_TABS ->
            if (fullLayout) ThemeChromeInsets() else ThemeChromeInsets(bottom = ThemeBottomStatusHeight)
        else -> ThemeChromeInsets()
    }
}

fun themeUsesRightSidebar(pack: RiftThemePack = RiftThemeLive.pack): Boolean =
    pack.slots.nav == ThemeNavStyle.LEFT_TELEMETRY

fun themeUsesBottomStatus(pack: RiftThemePack = RiftThemeLive.pack): Boolean =
    pack.slots.nav == ThemeNavStyle.ICON_RIBBON || pack.slots.nav == ThemeNavStyle.CABINET_TABS
