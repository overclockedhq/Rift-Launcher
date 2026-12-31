package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.data.EmulatorLogoFallback
import com.overclocked.launcher.data.EmulatorLogos
import com.overclocked.launcher.data.emulatorLogoFallback
import com.overclocked.launcher.ui.theme.isGlassTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads a hub logo off the main thread. Null while missing or still
 * loading, so the caller can keep showing the bundled logo or letter
 * tile. Inspection / Paparazzi frames skip the network.
 */
@Composable
fun rememberHubEmulatorLogo(
    id: String?,
    logoUrl: String?,
    maxDim: Int = 256,
): ImageBitmap? {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    var bitmap by remember(id, logoUrl, maxDim) {
        val cached = if (!inspection && !id.isNullOrBlank()) {
            EmulatorLogos.peekMemory(id, maxDim, EmulatorLogos.store(context).lastGoodFile(id))
                ?.asImageBitmap()
        } else {
            null
        }
        mutableStateOf(cached)
    }
    LaunchedEffect(id, logoUrl, maxDim, inspection) {
        if (inspection || id.isNullOrBlank()) return@LaunchedEffect
        if (logoUrl.isNullOrBlank() && EmulatorLogos.store(context).lastGoodFile(id) == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            EmulatorLogos.loadBitmap(context, id, logoUrl, maxDim)
        }
        bitmap = loaded?.asImageBitmap()
    }
    return bitmap
}

/**
 * Emulator icon at the existing tile size. Hub logo first, then the
 * bundled drawable, then a letter tile. Fit, never crop, with even
 * padding so wide and square marks both sit inside the rounded clip.
 * Glass themes get a translucent plate so transparent logos stay
 * readable on the wallpaper.
 */
@Composable
fun EmulatorLogoTile(
    name: String,
    id: String?,
    logoUrl: String?,
    logoRes: Int?,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
    letter: String = name.take(2),
    letterSize: TextUnit = 13.sp,
    maxDim: Int = 256,
    fallbackLetter: Boolean = true,
) {
    val hub = rememberHubEmulatorLogo(id, logoUrl, maxDim)
    val fallback = emulatorLogoFallback(hubAvailable = hub != null, bundledAvailable = logoRes != null)
    val glass = isGlassTheme()
    val shape = RoundedCornerShape(corner)
    val pad = (size.value * 0.10f).dp.coerceAtLeast(2.dp)
    val plate = when {
        glass -> Color.White.copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val stroke = if (glass) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.14f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(plate, shape)
            .border(1.dp, stroke, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (fallback) {
            EmulatorLogoFallback.HUB -> Image(
                bitmap = hub!!,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(pad),
            )
            EmulatorLogoFallback.BUNDLED -> Image(
                painter = painterResource(logoRes!!),
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(pad),
            )
            EmulatorLogoFallback.LETTER -> if (fallbackLetter) {
                Text(
                    letter,
                    color = Color.White,
                    fontSize = letterSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
