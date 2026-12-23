package com.overclocked.launcher.ui.theme

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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

/** Scanlines, RGB split bars, and flicker. Used on Cyberpunk box art and deck reshapes. */
fun Modifier.cyberGlitchSafe(): Modifier = cyberGlitch(active = true, strong = false)

fun Modifier.cyberGlitch(active: Boolean = true, strong: Boolean = false): Modifier = composed {
    if (!active) return@composed this
    val pulse by rememberInfiniteTransition(label = "cyberGlitch").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (strong) 420 else 1400, easing = LinearEasing), RepeatMode.Restart),
        label = "cyberGlitchPulse",
    )
    drawWithContent {
        drawContent()
        val h = size.height
        val w = size.width
        var y = 0f
        while (y < h) {
            drawLine(Color.Black.copy(alpha = if (strong) 0.28f else 0.16f), Offset(0f, y), Offset(w, y), 1.2f)
            y += if (strong) 3f else 4.5f
        }
        val tearY = (pulse * h).coerceIn(0f, h - 3f)
        val split = if (strong) 4.5f else 2f
        drawRect(Color(0x88FF2BD6), Offset(split, tearY), Size(w, if (strong) 4f else 2.2f))
        drawRect(Color(0x8800F0FF), Offset(-split, tearY + 2.5f), Size(w, if (strong) 3f else 1.8f))
        drawRect(Color(0x55FFE14A), Offset(0f, tearY + 5f), Size(w, if (strong) 1.6f else 1f))
        if (strong && pulse > 0.82f) {
            drawRect(Color.White.copy(alpha = 0.10f), Offset.Zero, size)
        }
        if (strong && pulse < 0.08f) {
            drawRect(Color.Black.copy(alpha = 0.18f), Offset.Zero, size)
        }
    }
}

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
