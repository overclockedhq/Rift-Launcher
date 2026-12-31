package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.ui.components.RedesignHairline
import com.overclocked.launcher.ui.components.RedesignUnderlineTabs
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.redesignBody
import com.overclocked.launcher.ui.components.redesignMono
import com.overclocked.launcher.ui.components.redesignTitle
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun HomeBackgroundRedesign(
    homeBackground: HomeBackground,
    lockBackground: HomeBackground,
    wallpapers: List<StockWallpaper>,
    previewWallpaper: StockWallpaper?,
    onPreviewWallpaperChange: (StockWallpaper?) -> Unit,
    applyTarget: BackgroundTarget,
    onApplyTargetChange: (BackgroundTarget) -> Unit,
    downloaded: (StockWallpaper) -> Boolean,
    progress: Map<String, Float>,
    onDownload: (StockWallpaper) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onBuiltIn: (BuiltInBackground) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onPickGif: () -> Unit,
    onRemoveGif: () -> Unit,
    onDelete: (StockWallpaper) -> Unit,
) {
    val accent = LocalAccentColor.current
    var section by remember { mutableIntStateOf(0) }
    var applied by remember { mutableStateOf(false) }
    val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    val applyPop by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (applied && !reduce) 1.06f else 1f,
        animationSpec = androidx.compose.animation.core.tween(if (reduce) 0 else 280, easing = com.overclocked.launcher.ui.components.RedesignEase),
        label = "apply-pop",
    )
    androidx.compose.runtime.LaunchedEffect(applied) {
        if (applied) {
            kotlinx.coroutines.delay(900)
            applied = false
        }
    }
    val first = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(section, wallpapers.size) {
        kotlinx.coroutines.delay(60)
        runCatching { first.requestFocus() }
    }
    val preview = previewWallpaper
    Column(Modifier.fillMaxSize().background(Color(0xFF121116)).padding(canvasPx(48f))) {
        // Dialog must give this page a bounded height or the wallpaper grid crashes.
        RedesignUnderlineTabs(listOf("Stock live wallpapers", "Colors & custom"), section, { section = it }, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(canvasPx(16f)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
            Column(Modifier.weight(1f)) {
                Text("Home background", style = redesignTitle(32f, 700))
                Text("Applies to the home screen and the Games tab. Other screens keep the default dark background.", style = redesignBody(15f, 500, Color(0xFF9A98A6)))
                Spacer(Modifier.height(canvasPx(8f)))
                Text(preview?.label ?: "Choose a wallpaper", style = redesignTitle(18f, 600, accent))
                RedesignUnderlineTabs(BackgroundTarget.entries.map { it.label }, BackgroundTarget.entries.indexOf(applyTarget).coerceAtLeast(0), { onApplyTargetChange(BackgroundTarget.entries[it]) }, fontPx = 16f)
                Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(18f))) {
                    Text("Cancel", style = redesignTitle(16f, 600), modifier = Modifier.clickable(onClick = onCancel))
                    Text(
                        "Use this wallpaper",
                        style = redesignTitle(16f, 700, Color.White),
                        modifier = Modifier
                            .graphicsLayer { scaleX = applyPop; scaleY = applyPop }
                            .background(accent, RoundedCornerShape(canvasPx(6f)))
                            .clickable {
                                onApply()
                                applied = true
                            }
                            .padding(horizontal = canvasPx(14f), vertical = canvasPx(8f)),
                    )
                }
            }
            PreviewPane("Home", preview, homeBackground, Modifier.weight(1f), applied && applyTarget != BackgroundTarget.LOCK_ONLY)
            PreviewPane("Lock screen", preview, lockBackground, Modifier.weight(1f), applied && applyTarget != BackgroundTarget.HOME_ONLY)
        }
        Spacer(Modifier.height(canvasPx(12f)))
        RedesignHairline()
        Spacer(Modifier.height(canvasPx(10f)))
        if (section == 0) {
            Text("Live wallpapers collected by Simon Vu. Download the ones you want; they stay on this device.", style = redesignBody(14f, 500, Color(0xFF9A98A6)))
            if (wallpapers.isEmpty()) {
                Text("No wallpapers in the catalog yet.", style = redesignBody(16f, 500, Color(0xFF9A98A6)))
            } else {
                LazyVerticalGrid(columns = GridCells.Fixed(6), horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)), verticalArrangement = Arrangement.spacedBy(canvasPx(12f)), modifier = Modifier.weight(1f)) {
                    itemsIndexed(wallpapers, key = { _, item -> item.id }) { index, item ->
                        val context = LocalContext.current
                        val still = rememberArtworkBitmap(context, "asset://${item.previewAsset}", 240)
                        var focused by remember { mutableStateOf(false) }
                        Column(
                            Modifier
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) onPreviewWallpaperChange(item)
                                }
                                .border(canvasPx(2f), if (focused) accent else Color.Transparent, RoundedCornerShape(canvasPx(8f)))
                                .clickable {
                                    if (downloaded(item)) onPreviewWallpaperChange(item) else onDownload(item)
                                },
                        ) {
                            Box(Modifier.fillMaxWidth().height(canvasPx(72f)).clip(RoundedCornerShape(canvasPx(8f))).background(Color(0xFF1C1B21))) {
                                if (still != null) Image(still, item.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Text(item.label, style = redesignTitle(13f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val pct = progress[item.id]
                            Text(
                                when {
                                    pct != null -> "${(pct * 100).toInt()}%"
                                    StockWallpapers.normalize(homeBackground.gifUri) == item.stockUri -> "In use"
                                    downloaded(item) -> "Set"
                                    else -> "Download"
                                },
                                style = redesignMono(11f, 600, accent),
                            )
                        }
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(12f))) {
                BuiltInBackground.entries.forEach { bg ->
                    Box(
                        Modifier.width(canvasPx(120f)).height(canvasPx(64f)).background(Color(bg.argb), RoundedCornerShape(canvasPx(8f))).clickable { onBuiltIn(bg) },
                        contentAlignment = Alignment.Center,
                    ) { Text(bg.label, style = redesignBody(13f, 600, Color.White)) }
                }
            }
            Spacer(Modifier.height(canvasPx(12f)))
            Text(if (homeBackground.customImageUri != null) "Change custom image" else "Use a custom image", style = redesignTitle(16f, 600, accent), modifier = Modifier.clickable(onClick = onPickImage))
            if (homeBackground.customImageUri != null) Text("Remove image", style = redesignTitle(16f, 600), modifier = Modifier.clickable(onClick = onRemoveImage))
            Text(if (homeBackground.gifUri != null) "Change live wallpaper (GIF)" else "Live wallpaper (animated GIF)", style = redesignTitle(16f, 600, accent), modifier = Modifier.clickable(onClick = onPickGif))
            if (homeBackground.gifUri != null) Text("Remove GIF", style = redesignTitle(16f, 600), modifier = Modifier.clickable(onClick = onRemoveGif))
        }
    }
}

@Composable
private fun PreviewPane(label: String, preview: StockWallpaper?, fallback: HomeBackground, modifier: Modifier, confirmed: Boolean = false) {
    val context = LocalContext.current
    val path = preview?.let { "asset://${it.previewAsset}" } ?: fallback.customImageUri
    val art = rememberArtworkBitmap(context, path, 480)
    Column(modifier) {
        Text(label, style = redesignMono(12f))
        Box(Modifier.fillMaxWidth().height(canvasPx(150f)).clip(RoundedCornerShape(canvasPx(14f))).border(canvasPx(if (confirmed) 2f else 1f), if (confirmed) LocalAccentColor.current else Color.White.copy(alpha = 0.08f), RoundedCornerShape(canvasPx(14f))).background(Color(fallback.builtIn.argb))) {
            if (art != null) Image(art, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (confirmed) Text("Applied", style = redesignTitle(14f, 700, Color.White), modifier = Modifier.align(Alignment.BottomStart).padding(canvasPx(8f)))
        }
    }
}
