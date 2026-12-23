package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.RiftThemePack
import com.overclocked.launcher.data.ThemeBladeStyle
import com.overclocked.launcher.ui.theme.LocalAccentColor

fun themedBladeShape(pack: RiftThemePack): Shape = when (pack.slots.blade) {
    ThemeBladeStyle.PARALLELOGRAM -> ParallelogramBlade
    ThemeBladeStyle.HUD_PANEL -> ChamferBlade
    ThemeBladeStyle.PIXEL_BANNER -> RoundedCornerShape(0.dp)
    ThemeBladeStyle.GLOSS_CAPSULE -> RoundedCornerShape(28.dp)
    ThemeBladeStyle.LED_STRIP -> RoundedCornerShape(3.dp)
    ThemeBladeStyle.PRINT_SLIP -> RoundedCornerShape(0.dp)
}

private val ParallelogramBlade = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val slant = (26f * density.density).coerceAtMost(size.width / 2f)
        val path = Path().apply {
            moveTo(slant, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width - slant, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

private val ChamferBlade = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = (10f * density.density).coerceAtMost(size.minDimension / 3f)
        val path = Path().apply {
            moveTo(cut, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - cut)
            lineTo(size.width - cut, size.height)
            lineTo(0f, size.height)
            lineTo(0f, cut)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Sample Blade used by Settings > Themes > Test Blade notification. */
@Composable
fun ThemedBladeSample(
    pack: RiftThemePack,
    modifier: Modifier = Modifier,
    kicker: String = "TEST BLADE",
    title: String = "The Only Thing I Know For Real",
    body: String = "Sample notification in this theme's Blade style",
) {
    val accent = LocalAccentColor.current
    val shape = themedBladeShape(pack)
    val ink = Color(pack.ink)
    val muted = Color(pack.muted)
    val fill = when (pack.slots.blade) {
        ThemeBladeStyle.PARALLELOGRAM -> Brush.linearGradient(listOf(Color(0xFA2C273A), Color(0xFA18161F)))
        ThemeBladeStyle.HUD_PANEL -> Brush.linearGradient(listOf(Color(0xFF12102A), Color(0xFF0B0A18)))
        ThemeBladeStyle.PIXEL_BANNER -> Brush.linearGradient(listOf(Color(pack.surface), Color(pack.surfaceHi)))
        ThemeBladeStyle.GLOSS_CAPSULE -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color(0xFF38E4FF).copy(alpha = 0.25f)))
        ThemeBladeStyle.LED_STRIP -> Brush.linearGradient(listOf(Color(0xFF222428), Color(0xFF1B1C1E)))
        ThemeBladeStyle.PRINT_SLIP -> Brush.linearGradient(listOf(Color(0xFFFBF8F2), Color(0xFFF4EFE6)))
    }
    val borderColor = when (pack.slots.blade) {
        ThemeBladeStyle.PARALLELOGRAM -> Color(0xFFC26FD4)
        ThemeBladeStyle.HUD_PANEL -> Color(pack.accent2)
        ThemeBladeStyle.PIXEL_BANNER -> Color(pack.line)
        ThemeBladeStyle.GLOSS_CAPSULE -> Color(0xFFE8F7FF)
        ThemeBladeStyle.LED_STRIP -> accent
        ThemeBladeStyle.PRINT_SLIP -> Color(0xFF141311)
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(84.dp)
            .shadow(if (pack.slots.blade == ThemeBladeStyle.PIXEL_BANNER || pack.slots.blade == ThemeBladeStyle.PRINT_SLIP) 0.dp else 12.dp, shape)
            .clip(shape)
            .background(fill, shape)
            .border(
                if (pack.slots.blade == ThemeBladeStyle.PIXEL_BANNER || pack.slots.blade == ThemeBladeStyle.PRINT_SLIP) 2.dp else 1.dp,
                borderColor,
                shape,
            )
            .then(
                if (pack.slots.blade == ThemeBladeStyle.LED_STRIP) Modifier.border(0.dp, Color.Transparent)
                else Modifier
            )
            .padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        if (pack.slots.blade == ThemeBladeStyle.LED_STRIP) {
            Box(Modifier.align(Alignment.CenterStart).width(4.dp).height(56.dp).background(accent))
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = if (pack.slots.blade == ThemeBladeStyle.LED_STRIP) 12.dp else 0.dp)) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFF5C451)),
                contentAlignment = Alignment.Center,
            ) { Text("RA", style = mono(11f, 800, Color(0xFF231A02))) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(kicker, style = mono(10f, 700, muted), maxLines = 1)
                Text(title, style = sans(16f, 800, ink), maxLines = 1)
                Text(body, style = sans(12.5f, 500, muted), maxLines = 1)
            }
        }
    }
}
