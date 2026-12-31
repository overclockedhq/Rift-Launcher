package com.overclocked.launcher.ui.screens

import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.ui.components.ControllerHint
import com.overclocked.launcher.ui.components.LocalCanvasScale
import com.overclocked.launcher.ui.components.ModalHints
import com.overclocked.launcher.ui.components.RedesignEase
import com.overclocked.launcher.ui.components.RedesignHairline
import com.overclocked.launcher.ui.components.RedesignUnderlineTabs
import com.overclocked.launcher.ui.components.canvasPx
import com.overclocked.launcher.ui.components.canvasScale
import com.overclocked.launcher.ui.components.formatWallpaperSize
import com.overclocked.launcher.ui.components.redesignBody
import com.overclocked.launcher.ui.components.redesignMono
import com.overclocked.launcher.ui.components.redesignTitle
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.delay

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
    val reduce = LocalReduceEffects.current
    val catalog = remember(wallpapers) { wallpapers.distinctBy { it.id } }
    var section by remember { mutableIntStateOf(0) }
    var applied by remember { mutableStateOf(false) }
    var focusedWallpaper by remember { mutableStateOf<StockWallpaper?>(null) }
    var previewColor by remember { mutableStateOf<BuiltInBackground?>(null) }
    val applyFocus = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    val applyPop by animateFloatAsState(
        targetValue = if (applied && !reduce) 1.06f else 1f,
        animationSpec = tween(if (reduce) 0 else 280, easing = RedesignEase),
        label = "apply-pop",
    )
    LaunchedEffect(applied) {
        if (applied) {
            delay(900)
            applied = false
        }
    }
    LaunchedEffect(section, catalog.size) {
        delay(60)
        runCatching { first.requestFocus() }
    }
    val config = LocalConfiguration.current
    val pageScale = min(config.screenWidthDp / 1920f, config.screenHeightDp / 1080f)
    val hovered = focusedWallpaper
    val preview = previewWallpaper ?: hovered
    val homeShowsCandidate = applyTarget != BackgroundTarget.LOCK_ONLY
    val lockShowsCandidate = applyTarget != BackgroundTarget.HOME_ONLY
    CompositionLocalProvider(LocalCanvasScale provides pageScale) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF121116))
                .padding(start = canvasPx(32f), end = canvasPx(32f), top = canvasPx(28f), bottom = canvasPx(18f))
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.ButtonL1 -> { section = 0; true }
                        Key.ButtonR1 -> { section = 1; true }
                        Key.ButtonX -> {
                            if (preview != null) {
                                onApply()
                                applied = true
                            }
                            true
                        }
                        Key.ButtonY -> {
                            val target = focusedWallpaper
                            if (target != null && downloaded(target)) onDelete(target)
                            true
                        }
                        else -> false
                    }
                },
        ) {
            // Dialog must give this page a bounded height or the wallpaper grid crashes.
            Box(Modifier.fillMaxWidth().height(canvasPx(42f))) {
                Text(
                    "< Settings",
                    style = redesignBody(16f, 500, accent),
                    modifier = Modifier.align(Alignment.CenterStart).focusOutline().clickable(onClick = onCancel).padding(canvasPx(4f)),
                )
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                    Text("LB", style = redesignMono(12f, 600, Color(0xFF8F8D99)))
                    RedesignUnderlineTabs(
                        listOf("Stock live wallpapers", "Colors & custom"),
                        section,
                        { section = it },
                        fontPx = 22f,
                    )
                    Text("RB", style = redesignMono(12f, 600, Color(0xFF8F8D99)))
                }
            }
            Spacer(Modifier.height(canvasPx(12f)))
            Row(Modifier.fillMaxWidth().height(canvasPx(196f)), horizontalArrangement = Arrangement.spacedBy(canvasPx(18f))) {
                Column(Modifier.weight(0.92f).fillMaxHeight()) {
                    Text("SETTINGS · APPEARANCE", style = redesignMono(11f, 600, Color(0xFF8F8D99)))
                    Text("Home background", style = redesignTitle(26f, 600))
                    Text(
                        "Applies to the home screen and the Games tab. Other screens keep the default dark background.",
                        style = redesignBody(13f, 500, Color(0xFF8F8D99)),
                    )
                    Spacer(Modifier.height(canvasPx(10f)))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
                        Text("PREVIEW", style = redesignMono(11f, 600, Color(0xFF8F8D99)))
                        Text(
                            previewColor?.label ?: preview?.label ?: "Choose a wallpaper",
                            style = redesignTitle(18f, 600, Color(0xFFF2F1F5)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(canvasPx(8f)))
                    RedesignUnderlineTabs(
                        BackgroundTarget.entries.map { it.label },
                        BackgroundTarget.entries.indexOf(applyTarget).coerceAtLeast(0),
                        { onApplyTargetChange(BackgroundTarget.entries[it]) },
                        fontPx = 14f,
                    )
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Cancel",
                            style = redesignTitle(15f, 600),
                            modifier = Modifier.focusOutline().clickable(onClick = onCancel).padding(horizontal = canvasPx(8f), vertical = canvasPx(6f)),
                        )
                        Text(
                            "Use this wallpaper",
                            style = redesignTitle(15f, 700, Color(0xFF161116)),
                            modifier = Modifier
                                .graphicsLayer { scaleX = applyPop; scaleY = applyPop }
                                .background(accent, RoundedCornerShape(canvasPx(8f)))
                                .focusRequester(applyFocus)
                                .focusOutline()
                                .clickable {
                                    onApply()
                                    applied = true
                                }
                                .padding(horizontal = canvasPx(16f), vertical = canvasPx(8f)),
                        )
                    }
                }
                ScreenPreview(
                    label = "Home",
                    candidate = if (homeShowsCandidate) preview else null,
                    candidateColor = if (homeShowsCandidate) previewColor else null,
                    fallback = homeBackground,
                    wallpapers = catalog,
                    lock = false,
                    confirmed = applied && applyTarget != BackgroundTarget.LOCK_ONLY,
                    modifier = Modifier.weight(1f),
                )
                ScreenPreview(
                    label = "Lock screen",
                    candidate = if (lockShowsCandidate) preview else null,
                    candidateColor = if (lockShowsCandidate) previewColor else null,
                    fallback = lockBackground,
                    wallpapers = catalog,
                    lock = true,
                    confirmed = applied && applyTarget != BackgroundTarget.HOME_ONLY,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(canvasPx(10f)))
            RedesignHairline()
            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(6f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (section == 0) "Live wallpapers collected by Simon Vu. Download the ones you want; they stay on this device."
                    else "Colors & custom",
                    style = redesignBody(12f, 500, Color(0xFF8F8D99)),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (section == 0) "Live wallpapers by Simon Vu" else "",
                    style = redesignBody(11f, 500, Color(0xFFB9B6C2)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (section == 0) {
                if (catalog.isEmpty()) {
                    Text("No wallpapers in the catalog yet.", style = redesignBody(16f, 500, Color(0xFF8F8D99)))
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
                            verticalArrangement = Arrangement.spacedBy(canvasPx(10f)),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = canvasPx(8f), bottom = canvasPx(36f)),
                        ) {
                            itemsIndexed(catalog, key = { _, item -> item.id }) { index, item ->
                                WallpaperTile(
                                    item = item,
                                    index = index,
                                    first = first,
                                    downloaded = downloaded(item),
                                    progress = progress[item.id],
                                    inUse = StockWallpapers.normalize(homeBackground.gifUri) == item.stockUri ||
                                        StockWallpapers.normalize(lockBackground.gifUri) == item.stockUri,
                                    onFocus = {
                                        focusedWallpaper = item
                                        previewColor = null
                                        onPreviewWallpaperChange(item)
                                    },
                                    onActivate = {
                                        if (downloaded(item)) {
                                            onPreviewWallpaperChange(item)
                                            runCatching { applyFocus.requestFocus() }
                                        } else {
                                            onDownload(item)
                                        }
                                    },
                                )
                            }
                        }
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(canvasPx(28f)).background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF121116))),
                            ),
                        )
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(12f))) {
                        BuiltInBackground.entries.forEachIndexed { index, bg ->
                            var focused by remember { mutableStateOf(false) }
                            val selected = homeBackground.customImageUri == null && homeBackground.gifUri == null && homeBackground.builtIn == bg
                            Column(
                                Modifier
                                    .weight(1f)
                                    .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                    .onFocusChanged {
                                        focused = it.isFocused
                                        if (it.isFocused) {
                                            previewColor = bg
                                            onPreviewWallpaperChange(null)
                                        }
                                    }
                                    .focusOutline(focused = focused)
                                    .clickable {
                                        previewColor = bg
                                        onBuiltIn(bg)
                                        applied = true
                                    }
                                    .padding(canvasPx(4f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(canvasPx(72f))
                                        .clip(RoundedCornerShape(canvasPx(6f)))
                                        .background(Color(bg.argb))
                                        .border(canvasPx(1f), Color.White.copy(alpha = 0.17f), RoundedCornerShape(canvasPx(6f)))
                                        .padding(canvasPx(8f)),
                                ) {
                                    Text("#%06X".format(bg.argb and 0xFFFFFF), style = redesignMono(11f), modifier = Modifier.align(Alignment.BottomStart))
                                    if (selected) Text("✓", style = redesignTitle(16f, 700, accent), modifier = Modifier.align(Alignment.BottomEnd))
                                }
                                Text(bg.label, style = redesignTitle(16f, 600), modifier = Modifier.padding(top = canvasPx(6f)))
                            }
                        }
                    }
                    Spacer(Modifier.height(canvasPx(16f)))
                    CustomActionRow(if (homeBackground.customImageUri != null) "Change custom image" else "Use a custom image", onPickImage)
                    if (homeBackground.customImageUri != null) CustomActionRow("Remove image", onRemoveImage)
                    CustomActionRow(if (homeBackground.gifUri != null) "Change live wallpaper (GIF)" else "Live wallpaper (animated GIF)", onPickGif)
                    if (homeBackground.gifUri != null) CustomActionRow("Remove GIF", onRemoveGif)
                    Text("Colors apply immediately to both the home screen and lock screen.", style = redesignBody(13f, 500, Color(0xFF8F8D99)), modifier = Modifier.padding(top = canvasPx(10f)))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = canvasPx(6f)),
                horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "A" to if (section == 0) "Download" else "Select",
                    "B" to "Back to settings",
                    "LB RB" to "Switch section",
                    "X" to "Use this wallpaper",
                ).forEach { (key, label) ->
                    Text(key, style = redesignMono(9f, 600, Color(0xFF8F8D99)))
                    Text(label, style = redesignMono(9f, 500, Color(0xFF8F8D99)))
                }
            }
        }
    }
}

@Composable
private fun WallpaperTile(
    item: StockWallpaper,
    index: Int,
    first: FocusRequester,
    downloaded: Boolean,
    progress: Float?,
    inUse: Boolean,
    onFocus: () -> Unit,
    onActivate: () -> Unit,
) {
    val context = LocalContext.current
    val still = rememberArtworkBitmap(context, "asset://${item.previewAsset}", 320)
    var focused by remember { mutableStateOf(false) }
    val reduce = LocalReduceEffects.current
    val fit = canvasScale()
    val lift by animateFloatAsState(if (focused && !reduce) 5f else 0f, tween(if (reduce) 0 else 260, easing = RedesignEase), label = "tile-lift")
    val artScale by animateFloatAsState(if (focused && !reduce) 1.04f else 1f, tween(if (reduce) 0 else 260, easing = RedesignEase), label = "tile-art")
    var entered by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) {
        if (!reduce) delay(index * 40L)
        entered = true
    }
    val enter by animateFloatAsState(if (entered) 1f else 0f, tween(if (reduce) 0 else 460, easing = RedesignEase), label = "tile-enter")
    Column(
        Modifier
            .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
            .graphicsLayer {
                translationY = (-lift + (1f - enter) * 18f) * fit
                alpha = enter
            }
            .focusOutline(focused = focused)
            .clickable(onClick = onActivate)
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocus()
            }
            .padding(canvasPx(4f)),
    ) {
        Box(Modifier.fillMaxWidth().height(canvasPx(68f)).clip(RoundedCornerShape(canvasPx(6f))).background(Color(0xFF1C1B21))) {
            if (still != null) Image(still, item.label, Modifier.fillMaxSize().graphicsLayer { scaleX = artScale; scaleY = artScale }, contentScale = ContentScale.Crop)
            if (downloaded) Text("✓", style = redesignTitle(13f, 700, Color.White), modifier = Modifier.align(Alignment.TopStart).padding(canvasPx(4f)))
            if (progress != null) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0f, 1f)).height(canvasPx(3f)).background(LocalAccentColor.current))
            }
        }
        Text(item.label, style = redesignTitle(14f, 600, if (focused) Color(0xFFF2F1F5) else Color(0xFFC8C6D0)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatWallpaperSize(item.bytes), style = redesignMono(11f, 500, Color(0xFF8F8D99)))
            Text(
                when {
                    progress != null -> "${(progress * 100).toInt()}%"
                    inUse -> "In use"
                    downloaded -> "Set"
                    else -> "Download"
                },
                style = redesignBody(12f, 600, if (inUse) Color(0xFFF2F1F5) else LocalAccentColor.current),
            )
        }
    }
}

@Composable
private fun CustomActionRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = redesignTitle(16f, 600),
        modifier = Modifier.fillMaxWidth().focusOutline().clickable(onClick = onClick).padding(vertical = canvasPx(10f)),
    )
}

@Composable
private fun ScreenPreview(
    label: String,
    candidate: StockWallpaper?,
    candidateColor: BuiltInBackground?,
    fallback: HomeBackground,
    wallpapers: List<StockWallpaper>,
    lock: Boolean,
    confirmed: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val path = when {
        candidate != null -> "asset://${candidate.previewAsset}"
        candidateColor != null -> null
        else -> previewPath(fallback, wallpapers)
    }
    val art = rememberArtworkBitmap(context, path, 480)
    val fill = candidateColor?.argb ?: fallback.builtIn.argb
    val active = backgroundName(fallback, wallpapers)
    val reduce = LocalReduceEffects.current
    val previewKey = candidate?.id ?: candidateColor?.name ?: fallback.builtIn.name
    var shownKey by remember { mutableStateOf(previewKey) }
    var outgoingArt by remember { mutableStateOf(art) }
    var outgoingFill by remember { mutableStateOf(fill) }
    val settle by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(if (reduce) 0 else 480, easing = RedesignEase),
        label = "preview-settle",
    )
    val fade by animateFloatAsState(
        targetValue = if (shownKey == previewKey) 1f else 0f,
        animationSpec = tween(if (reduce) 0 else 480, easing = RedesignEase),
        label = "preview-fade",
    )
    val incomingScale by animateFloatAsState(
        targetValue = if (shownKey == previewKey || reduce) 1f else 1.045f,
        animationSpec = tween(if (reduce) 0 else 480, easing = RedesignEase),
        label = "preview-scale",
    )
    LaunchedEffect(previewKey) {
        if (previewKey != shownKey) {
            shownKey = previewKey
        }
    }
    LaunchedEffect(previewKey, art, fill, fade) {
        if (fade >= 0.999f) {
            outgoingArt = art
            outgoingFill = fill
        }
    }
    val pulse by animateFloatAsState(if (confirmed && !reduce) 1.018f else 1f, tween(if (reduce) 0 else 280, easing = RedesignEase), label = "preview-pulse")
    val now = remember { Date() }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val date = remember(now) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now) }
    val battery = remember {
        runCatching {
            (context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0).coerceIn(0, 100)
        }.getOrDefault(0)
    }
    Column(modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = redesignTitle(16f, 600))
            Row {
                Text("Previewing · Active ", style = redesignBody(11f, 500, Color(0xFF8F8D99)))
                Text(candidate?.label ?: candidateColor?.label ?: active, style = redesignBody(11f, 600, LocalAccentColor.current), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(canvasPx(6f)))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .clip(RoundedCornerShape(canvasPx(14f)))
                .border(canvasPx(if (confirmed) 2f else 1f), if (confirmed) LocalAccentColor.current else Color.White.copy(alpha = 0.08f), RoundedCornerShape(canvasPx(14f)))
                .background(Color(fill)),
        ) {
            if (outgoingArt != null && fade < 0.999f) {
                Image(outgoingArt!!, label, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fade }, contentScale = ContentScale.Crop)
            } else if (art == null) {
                Box(Modifier.fillMaxSize().background(Color(outgoingFill)))
            }
            if (art != null) Image(art, label, Modifier.fillMaxSize().graphicsLayer { alpha = fade; scaleX = incomingScale; scaleY = incomingScale }, contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x590C0A10), Color(0x1F0C0A10), Color(0xAD0C0A10)))))
            if (lock) {
                Column(Modifier.fillMaxSize().padding(canvasPx(12f))) {
                    Text(date, style = redesignBody(11f, 500, Color.White))
                    Text(time, style = redesignTitle(36f, 500, Color.White))
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$battery%", style = redesignMono(11f, 500, Color.White))
                        Text("Swipe up to unlock", style = redesignBody(11f, 500, Color.White))
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(canvasPx(12f))) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hello", style = redesignTitle(18f, 600, Color.White))
                        Text(time, style = redesignMono(11f, 500, Color.White))
                    }
                    Text("Continue playing", style = redesignMono(10f, 500, Color.White), modifier = Modifier.padding(top = canvasPx(8f)))
                    Row(Modifier.fillMaxWidth().padding(top = canvasPx(6f)), horizontalArrangement = Arrangement.spacedBy(canvasPx(6f))) {
                        listOf("Game 1", "Game 2", "Game 3").forEach { game ->
                            Box(
                                Modifier.weight(1f).height(canvasPx(36f)).background(Color(0x61121116), RoundedCornerShape(canvasPx(4f))).padding(canvasPx(6f)),
                                contentAlignment = Alignment.BottomStart,
                            ) { Text(game, style = redesignBody(10f, 600, Color.White)) }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("Home", "Games", "Apps", "Settings").forEachIndexed { index, item ->
                            Text(item, style = redesignBody(10f, if (index == 0) 700 else 500, Color.White))
                        }
                    }
                }
            }
            if (confirmed) Text("Applied", style = redesignTitle(12f, 700, Color.White), modifier = Modifier.align(Alignment.BottomEnd).padding(canvasPx(8f)))
        }
    }
}

private fun previewPath(background: HomeBackground, wallpapers: List<StockWallpaper>): String? {
    val stockId = StockWallpapers.idOf(StockWallpapers.normalize(background.gifUri) ?: "")
    if (stockId != null) return wallpapers.firstOrNull { it.id == stockId }?.let { "asset://${it.previewAsset}" }
    return background.customImageUri
}

private fun backgroundName(background: HomeBackground, wallpapers: List<StockWallpaper>): String {
    val stockId = StockWallpapers.idOf(StockWallpapers.normalize(background.gifUri) ?: "")
    if (stockId != null) return wallpapers.firstOrNull { it.id == stockId }?.label ?: "Live wallpaper"
    if (background.customImageUri != null) return "Custom image"
    if (background.gifUri != null) return "Live wallpaper"
    return background.builtIn.label
}

private fun activeNotes(home: HomeBackground, lock: HomeBackground, wallpapers: List<StockWallpaper>): String {
    val homeName = backgroundName(home, wallpapers)
    val lockName = backgroundName(lock, wallpapers)
    val homeStock = StockWallpapers.idOf(StockWallpapers.normalize(home.gifUri) ?: "") != null
    val lockStock = StockWallpapers.idOf(StockWallpapers.normalize(lock.gifUri) ?: "") != null
    return when {
        homeStock && lockStock && homeName == lockName -> "\"$homeName\" by Simon Vu is active on your home and lock screen."
        homeStock && lockStock -> "\"$homeName\" by Simon Vu is active on your home screen. \"$lockName\" by Simon Vu is active on your lock screen."
        homeStock -> "\"$homeName\" by Simon Vu is active on your home screen."
        lockStock -> "\"$lockName\" by Simon Vu is active on your lock screen."
        home.gifUri != null || lock.gifUri != null -> "Live wallpaper active. The GIF plays behind the home screen and the Games tab."
        home.customImageUri != null || lock.customImageUri != null -> "A custom image is set. It shows behind the home screen and the Games tab."
        else -> ""
    }
}
