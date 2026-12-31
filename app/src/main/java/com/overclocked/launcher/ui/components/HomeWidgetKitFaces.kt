package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch

@Composable
fun KitArt(bitmap: ImageBitmap?, modifier: Modifier = Modifier, crop: Boolean = true) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = if (crop) ContentScale.Crop else ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Box(modifier.background(Color(0xFF1C1B21)))
    }
}

@Composable
fun KitScrim(horizontal: Boolean = true) {
    Box(
        Modifier.fillMaxSize().background(
            if (horizontal) Brush.horizontalGradient(
                0f to Color(0xF7121116),
                0.32f to Color(0xDB121116),
                0.68f to Color(0x61121116),
                1f to Color(0x2E121116),
            ) else Brush.verticalGradient(
                0.2f to Color(0x14121116),
                1f to Color(0xF0121116),
            )
        )
    )
}

@Composable
fun KitJumpFace(
    cols: Int,
    rows: Int,
    title: String,
    meta: String,
    running: Boolean,
    art: ImageBitmap?,
    recent: List<Triple<String, String, ImageBitmap?>>,
    resumeLabel: String,
    onRecentClick: (Int) -> Unit = {},
    playFocus: androidx.compose.ui.focus.FocusRequester? = null,
    editing: Boolean = false,
    onPlay: () -> Unit = {},
    onDetails: () -> Unit = {},
    onOptions: () -> Unit = {},
    onPlayFocused: (Boolean) -> Unit = {},
    onRecentFocused: (Int) -> Unit = {},
) {
    val step = kitStepFor("jump", cols, rows)
    Box(Modifier.fillMaxSize()) {
        KitArt(art, Modifier.fillMaxSize())
        KitScrim(horizontal = true)
        if (step == 0) {
            Row(
                Modifier.fillMaxSize().then(kitPad(cols, rows)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    if (cols >= 3) KitLabel(if (running) "Jump back in · Running" else "Jump back in")
                    Text(title, style = kitTitle(26f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (cols >= 3) {
                    KitPrimaryButton(
                        resumeLabel,
                        modifier = Modifier
                            .then(if (playFocus != null) Modifier.focusRequester(playFocus) else Modifier)
                            .onFocusChanged { onPlayFocused(it.isFocused) },
                        onClick = { if (!editing) onPlay() },
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().then(kitPad(cols, rows)),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                        if (running) Box(Modifier.size(canvasPx(6f)).background(HomeKit.Green, RoundedCornerShape(canvasPx(1f))))
                        KitLabel(if (running) "Jump back in · Running" else "Jump back in")
                    }
                    Spacer(Modifier.height(canvasPx(if (step == 2) 16f else 8f)))
                    Text(title, style = kitTitle(if (step == 2) 80f else 52f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(canvasPx(8f)))
                    Text(meta, style = kitSans(19f, 400, Color(0xFFD1CFD7)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(canvasPx(8f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(24f)), verticalAlignment = Alignment.CenterVertically) {
                        KitPrimaryButton(
                            resumeLabel,
                            modifier = Modifier
                                .then(if (playFocus != null) Modifier.focusRequester(playFocus) else Modifier)
                                .onFocusChanged { onPlayFocused(it.isFocused) },
                            onClick = { if (!editing) onPlay() },
                        )
                        KitTextAction("Game details", onClick = { if (!editing) onDetails() })
                        KitTextAction("Options", key = "X", onClick = { if (!editing) onOptions() })
                    }
                }
                if (step == 2 && recent.isNotEmpty()) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(HomeKit.Line))
                    Column(
                        Modifier
                            .weight(if (cols == 8) 0.38f else 0.30f)
                            .fillMaxHeight()
                            .background(Color(0xF517161C))
                            .then(kitPad(cols, rows)),
                    ) {
                        KitHead("Also recent", "${recent.size} games")
                        Spacer(Modifier.height(canvasPx(16f)))
                        val columns = if (cols == 8) 1 else 2
                        recent.take(4).chunked(columns).forEachIndexed { rowIdx, row ->
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                                row.forEachIndexed { colIdx, (name, sub, cover) ->
                                    val index = rowIdx * columns + colIdx
                                    Row(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .onFocusChanged { if (it.isFocused) onRecentFocused(index) }
                                            .clickable { if (!editing) onRecentClick(index) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                                    ) {
                                        KitArt(
                                            cover,
                                            Modifier
                                                .width(canvasPx(if (cols == 8) 36f else 64f))
                                                .height(canvasPx(if (cols == 8) 52f else 88f))
                                                .clip(RoundedCornerShape(canvasPx(4f))),
                                        )
                                        Column {
                                            Text(name, style = kitSans(if (cols == 8) 17f else 20f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(sub, style = kitSans(14f, 400, HomeKit.Muted), maxLines = 1)
                                        }
                                    }
                                }
                            }
                            KitHairline()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KitAppFace(cols: Int, rows: Int, name: String, kind: String, icon: ImageBitmap?) {
    val step = kitStepFor("app", cols, rows)
    val iconSize = when (step) {
        0, 1 -> 40f
        2 -> 56f
        3 -> 80f
        else -> 104f
    }
    when (step) {
        0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            KitArt(icon, Modifier.size(canvasPx(iconSize)), crop = false)
        }
        1 -> Row(
            Modifier.fillMaxSize().then(kitPad(cols, rows)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
        ) {
            KitArt(icon, Modifier.size(canvasPx(iconSize)), crop = false)
            if (cols > 1) Text(name, style = kitTitle(if (cols == 1) 16f else 24f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        2 -> Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
            KitArt(icon, Modifier.size(canvasPx(iconSize)), crop = false)
            Spacer(Modifier.weight(1f))
            Text(name, style = kitTitle(26f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(kind, style = kitSans(16f, 400, HomeKit.Muted), maxLines = 1)
        }
        else -> Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
            KitHead("App", "Android")
            Spacer(Modifier.height(canvasPx(16f)))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                KitArt(icon, Modifier.size(canvasPx(iconSize)), crop = false)
                Column {
                    Text(name, style = kitTitle(40f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(kind, style = kitSans(18f, 400, HomeKit.Muted), maxLines = 2)
                }
            }
            KitHairline()
            Spacer(Modifier.height(canvasPx(16f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Installed", style = kitSans(16f, 400, HomeKit.Muted))
                Text("Open", style = kitSans(17f, 500, LocalAccentColor.current))
            }
        }
    }
}

@Composable
fun KitGameFace(cols: Int, rows: Int, title: String, platform: String, playtime: String, art: ImageBitmap?) {
    val step = kitStepFor("game", cols, rows)
    Box(Modifier.fillMaxSize()) {
        KitArt(art, Modifier.fillMaxSize())
        KitScrim(horizontal = step >= 2)
        Column(
            Modifier.fillMaxSize().then(kitPad(cols, rows)),
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (step >= 1) KitLabel(platform)
            Text(
                title,
                style = kitTitle(if (step == 3) 64f else if (step == 2) 48f else if (step == 1) 32f else 25f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (step >= 2) {
                Spacer(Modifier.height(canvasPx(8f)))
                Text(playtime, style = kitSans(18f, 400, Color(0xFFDDDBE2)), maxLines = 1)
            }
        }
    }
}

@Composable
fun KitGamesFace(
    cols: Int,
    rows: Int,
    count: Int,
    covers: List<ImageBitmap?>,
    games: List<GameEntry> = emptyList(),
    artwork: Map<String, String> = emptyMap(),
    heroArtwork: Map<String, String> = emptyMap(),
    editing: Boolean = false,
    initialIndex: Int = 0,
    firstCoverFocus: androidx.compose.ui.focus.FocusRequester? = null,
    onCoverFocused: (GameEntry) -> Unit = {},
    onCoverActivate: () -> Unit = {},
    onCoverBlur: () -> Unit = {},
) {
    val step = kitStepFor("games", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        if (step == 0 && rows == 1 && games.isEmpty()) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column {
                    KitLabel("All games")
                    KitNum("$count", 48f)
                }
            }
        } else {
            KitHead("All games", "$count in library")
            Spacer(Modifier.height(canvasPx(if (rows <= 1) 8f else 16f)))
            if (games.isNotEmpty()) {
                KitGamesScrollRow(
                    games = games,
                    artwork = artwork,
                    heroArtwork = heroArtwork,
                    editing = editing,
                    initialIndex = initialIndex,
                    firstCoverFocus = firstCoverFocus,
                    rows = if (rows >= 3) 2 else 1,
                    onCoverFocused = onCoverFocused,
                    onCoverActivate = onCoverActivate,
                    onCoverBlur = onCoverBlur,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                val n = if (step == 1) 4 else cols.coerceAtMost(12)
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                    repeat(n) { i ->
                        KitArt(
                            covers.getOrNull(i),
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(canvasPx(6f))),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KitGamesScrollRow(
    games: List<GameEntry>,
    artwork: Map<String, String>,
    heroArtwork: Map<String, String>,
    editing: Boolean,
    initialIndex: Int,
    firstCoverFocus: androidx.compose.ui.focus.FocusRequester?,
    rows: Int,
    onCoverFocused: (GameEntry) -> Unit,
    onCoverActivate: () -> Unit,
    onCoverBlur: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val gridRows = rows.coerceIn(1, 2)
    val columns = ((games.size + gridRows - 1) / gridRows).coerceAtLeast(1)
    val startCol = (initialIndex / gridRows).coerceIn(0, (columns - 1).coerceAtLeast(0))
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = startCol)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val firstFocus = firstCoverFocus ?: remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
    val gap = canvasPx(8f)
    val visible = if (gridRows == 2) 4 else 6
    val colW = ((maxWidth - gap * (visible - 1)) / visible).coerceAtLeast(canvasPx(36f))
    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(gap),
        userScrollEnabled = true,
    ) {
        items(columns, key = { it }) { col ->
            Column(
                Modifier.fillMaxHeight().width(colW),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                repeat(gridRows) { row ->
                    val index = col * gridRows + row
                    val game = games.getOrNull(index)
                    if (game == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        var focused by remember(game.id) { mutableStateOf(false) }
                        val scale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (focused) 1.08f else 1f,
                            animationSpec = androidx.compose.animation.core.tween(180),
                            label = "all-games-cover-scale",
                        )
                        val lift by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (focused) -6f else 0f,
                            animationSpec = androidx.compose.animation.core.tween(180),
                            label = "all-games-cover-lift",
                        )
                        val art = rememberArtworkBitmap(
                            LocalContext.current,
                            artwork[game.id] ?: heroArtwork[game.id],
                            240,
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = lift
                                }
                                .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) {
                                        onCoverFocused(game)
                                        scope.launch { listState.animateScrollToItem(col) }
                                    } else if (!it.hasFocus) {
                                        onCoverBlur()
                                    }
                                }
                                .then(if (!editing) Modifier.clickable(onClick = onCoverActivate) else Modifier),
                        ) {
                            KitArt(art, Modifier.fillMaxSize().clip(RoundedCornerShape(canvasPx(6f))))
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun KitTempsFace(
    cols: Int,
    rows: Int,
    cpu: String,
    gpu: String,
    battery: String,
    peak: String,
    status: String,
    cpuFrac: Float,
    gpuFrac: Float,
    battFrac: Float,
    peakFrac: Float,
) {
    val step = kitStepFor("temps", cols, rows)
    val items = listOf(
        Triple("CPU", cpu, cpuFrac),
        Triple("GPU", gpu, gpuFrac),
        Triple("Battery", battery, battFrac),
        Triple("Peak", peak, peakFrac),
    )
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        if (step != 0) {
            KitHead("Thermals", status)
            Spacer(Modifier.height(canvasPx(if (rows == 1) 8f else 16f)))
        }
        if (step == 1) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                items.chunked(2).forEach { pair ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                        pair.forEach { (label, value, frac) ->
                            KitMetric(label, value.removeSuffix("°C").removeSuffix("°"), "°C", frac, if (label == "Peak") HomeKit.Accent else HomeKit.Green, Modifier.weight(1f).fillMaxHeight(), boxed = true)
                        }
                    }
                }
            }
        } else {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                items.take(cols.coerceIn(1, 4)).forEachIndexed { i, (label, value, frac) ->
                    if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(HomeKit.Line))
                    Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = canvasPx(16f)), verticalArrangement = Arrangement.SpaceBetween) {
                        KitLabel(label)
                        Row(verticalAlignment = Alignment.Bottom) {
                            KitNum(value.filter { it.isDigit() || it == '-' }.ifBlank { value }, 38f)
                            Text("°C", style = kitTitle(16f, 400, Color(0xFFB7B4BF)), modifier = Modifier.padding(start = canvasPx(4f), bottom = canvasPx(4f)))
                        }
                        KitBar(frac, if (label == "Peak") HomeKit.Accent else HomeKit.Green)
                    }
                }
            }
        }
    }
}

@Composable
fun KitBatteryFace(cols: Int, rows: Int, percent: Int, timeLeft: String, charging: Boolean) {
    val step = kitStepFor("battery", cols, rows)
    val accent = LocalAccentColor.current
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        when {
            cols == 1 && rows == 1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                KitNum("$percent%", 40f)
            }
            step == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                KitNum("$percent%", 64f, accent)
            }
            step == 1 && rows == 1 -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                KitNum("$percent%", 56f, accent)
                Text(timeLeft, style = kitSans(16f, 400, HomeKit.Muted))
            }
            step == 1 -> {
                KitHead("Battery")
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        KitNum("$percent", 88f, accent)
                        Text("%", style = kitTitle(44f, 500, accent))
                    }
                    Text(timeLeft, style = kitSans(18f, 400, Color(0xFFD1CFD7)))
                }
                KitBar(percent / 100f, accent)
            }
            else -> {
                KitHead("Battery forecast", if (charging) "Charging" else "Discharging")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        KitNum("$percent", 104f, accent)
                        Text("%", style = kitTitle(48f, 500, accent))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(timeLeft, style = kitTitle(26f))
                        Text("left at this drain", style = kitSans(16f, 400, HomeKit.Muted))
                    }
                }
                Spacer(Modifier.weight(1f))
                KitBar(percent / 100f, accent)
            }
        }
    }
}

@Composable
fun KitPickFace(cols: Int, rows: Int, title: String, platform: String, art: ImageBitmap?) {
    val step = kitStepFor("pick", cols, rows)
    if (step == 0) {
        KitArt(art, Modifier.fillMaxSize())
        return
    }
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        KitHead("Pick for me", if (step == 2) "Weighted pick" else null)
        Spacer(Modifier.height(canvasPx(16f)))
        if (step == 1) {
            KitArt(art, Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(canvasPx(6f))))
            Spacer(Modifier.height(canvasPx(8f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = kitTitle(22f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(platform, style = kitSans(14f, 400, HomeKit.Muted), maxLines = 1)
                }
                Text("Reroll", style = kitSans(17f, 500, LocalAccentColor.current))
            }
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(canvasPx(32f))) {
                KitArt(art, Modifier.fillMaxWidth(0.34f).fillMaxHeight().clip(RoundedCornerShape(canvasPx(6f))))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    KitLabel(platform)
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text(title, style = kitTitle(52f), maxLines = 2)
                    Spacer(Modifier.height(canvasPx(16f)))
                    Text("Play something different", style = kitSans(18f, 400, HomeKit.Muted))
                    Spacer(Modifier.height(canvasPx(16f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                        KitTextAction("Play")
                        Text("Reroll", style = kitSans(17f, 500, LocalAccentColor.current))
                    }
                }
            }
        }
    }
}

@Composable
fun KitDriveFace(cols: Int, rows: Int, mode: String, onPick: (String) -> Unit = {}) {
    val step = kitStepFor("drive", cols, rows)
    val modes = listOf("Chill", "Balanced", "Sport", "Beast")
    val accent = LocalAccentColor.current
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows)), verticalArrangement = Arrangement.Center) {
        when (step) {
            0 -> if (cols == 1) {
                KitLabel("Mode")
                Text(mode, style = kitTitle(20f, 500, accent))
            } else {
                KitHead("Cluster Tune")
                Spacer(Modifier.height(canvasPx(8f)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                    modes.chunked(2).forEach { pair ->
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            pair.forEach { m ->
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(m, style = kitSans(18f, 500, if (m == mode) accent else HomeKit.MutedLabel))
                                        Box(Modifier.width(canvasPx(48f)).height(canvasPx(2f)).background(if (m == mode) accent else Color.Transparent))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                modes.forEach { m ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(m, style = kitSans(19f, 500, if (m == mode) accent else HomeKit.MutedLabel), maxLines = 1)
                        Spacer(Modifier.height(canvasPx(8f)))
                        Box(Modifier.fillMaxWidth(0.6f).height(canvasPx(3f)).background(if (m == mode) accent else Color.Transparent))
                    }
                }
            }
            2 -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                KitLabel("Cluster Tune")
                Spacer(Modifier.width(canvasPx(16f)))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                    modes.forEach { m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(m, style = kitSans(19f, 500, if (m == mode) accent else HomeKit.MutedLabel), maxLines = 1)
                            Spacer(Modifier.height(canvasPx(8f)))
                            Box(Modifier.fillMaxWidth(0.6f).height(canvasPx(3f)).background(if (m == mode) accent else Color.Transparent))
                        }
                    }
                }
            }
            else -> {
                KitHead("Cluster Tune", "Everyday gaming")
                Spacer(Modifier.height(canvasPx(16f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(mode, style = kitTitle(40f))
                    Text("Open ClusterTune", style = kitSans(17f, 500, Color(0xFFD1CFD7)))
                }
                Spacer(Modifier.height(canvasPx(16f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
                    modes.forEach { m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(m, style = kitSans(19f, 500, if (m == mode) accent else HomeKit.MutedLabel))
                            Spacer(Modifier.height(canvasPx(8f)))
                            Box(Modifier.fillMaxWidth(0.6f).height(canvasPx(3f)).background(if (m == mode) accent else Color.Transparent))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KitClockFace(cols: Int, rows: Int, time: String, seconds: String?, day: String, date: String) {
    val step = kitStepFor("clock", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows)), verticalArrangement = Arrangement.Center) {
        when (step) {
            0 -> KitNum(time, 64f)
            1 -> {
                KitLabel(day)
                KitNum(time, 104f, modifier = Modifier.weight(1f, fill = false))
                Text(date, style = kitSans(18f, 400, HomeKit.MutedLabel))
            }
            else -> {
                KitLabel(day)
                Row(verticalAlignment = Alignment.Bottom) {
                    KitNum(time, 156f)
                    if (seconds != null) Text(seconds, style = kitTitle(48f, 400, HomeKit.Muted), modifier = Modifier.padding(start = canvasPx(6f), bottom = canvasPx(16f)))
                }
                KitHairline()
                Spacer(Modifier.height(canvasPx(16f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(date, style = kitSans(18f, 400, HomeKit.Text))
                }
            }
        }
    }
}

@Composable
fun KitStorageStatFace(cols: Int, rows: Int, free: String, total: String, used: Float) {
    val step = kitStepFor("storageStat", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows)), verticalArrangement = Arrangement.Center) {
        if (step == 1) KitHead("Storage · Internal")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Row(verticalAlignment = Alignment.Bottom) {
                KitNum(free, if (step == 0) 40f else 38f)
                Text("GB free", style = kitTitle(16f, 400, Color(0xFFB7B4BF)), modifier = Modifier.padding(start = canvasPx(6f), bottom = canvasPx(4f)))
            }
            if (step == 1) Text("of $total", style = kitSans(16f, 400, HomeKit.Muted))
        }
        if (step == 1) {
            Spacer(Modifier.height(canvasPx(8f)))
            KitBar(used, if (used >= 0.85f) HomeKit.Accent else HomeKit.Green)
        }
    }
}

@Composable
fun KitHeroFace(cols: Int, rows: Int, title: String, platform: String, playtime: String, art: ImageBitmap?) {
    val step = kitStepFor("hero", cols, rows)
    Box(Modifier.fillMaxSize()) {
        KitArt(art, Modifier.fillMaxSize())
        KitScrim(true)
        Column(Modifier.fillMaxSize().then(kitPad(cols, rows)), verticalArrangement = if (step == 0) Arrangement.Center else Arrangement.Bottom) {
            if (step == 0) {
                Text(title, style = kitTitle(26f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                KitLabel("Now playing · $platform")
                Spacer(Modifier.height(canvasPx(16f)))
                Text(title, style = kitTitle(if (step == 2) 72f else 44f), maxLines = 2)
                Text(playtime, style = kitSans(18f, 400, Color(0xFFDDDBE2)))
                if (step == 2) {
                    Spacer(Modifier.height(canvasPx(16f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                        KitTextAction("Play")
                        KitTextAction("Game details")
                        KitTextAction("Options", "X")
                    }
                }
            }
        }
    }
}

@Composable
fun KitListFace(
    title: String,
    right: String?,
    rows: List<Triple<String, String, String>>,
    cols: Int,
    rowCount: Int,
) {
    Column(Modifier.fillMaxSize().then(kitPad(cols, rowCount))) {
        KitHead(title, right)
        Spacer(Modifier.height(canvasPx(8f)))
        rows.forEachIndexed { i, (name, sub, trail) ->
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
            ) {
                Text(name, style = kitSans(18f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (trail.isNotBlank()) Text(trail, style = kitTitle(20f), maxLines = 1)
            }
            if (i != rows.lastIndex) KitHairline()
        }
    }
}

@Composable
fun KitShelfFace(title: String, right: String?, items: List<Pair<String, ImageBitmap?>>, cols: Int, rows: Int, columns: Int) {
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        KitHead(title, right)
        Spacer(Modifier.height(canvasPx(16f)))
        val gridRows = ((items.size + columns - 1) / columns).coerceAtLeast(1)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
            repeat(gridRows) { r ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                    repeat(columns) { c ->
                        val item = items.getOrNull(r * columns + c)
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (item != null) Modifier.clickable { } else Modifier),
                        ) {
                            if (item != null) {
                                KitArt(item.second, Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(canvasPx(6f))))
                                Spacer(Modifier.height(canvasPx(8f)))
                                Text(item.first, style = kitSans(15f, 400, Color(0xFFDDDBE2)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KitTodayFace(cols: Int, rows: Int, played: String, goal: String, fraction: Float) {
    val step = kitStepFor("today", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        KitHead("Today", if (step > 0) "Goal $goal" else null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            KitNum(played, if (step == 2) 96f else if (step == 1) 80f else 56f)
            Text("of $goal goal", style = kitSans(16f, 400, HomeKit.Muted))
        }
        KitBar(fraction, LocalAccentColor.current)
    }
}

data class KitUpdateItem(
    val name: String,
    val state: String,
    val id: String? = null,
    val logoUrl: String? = null,
    val logoRes: Int? = null,
)

@Composable
fun KitUpdatesFace(cols: Int, rows: Int, ready: Int, items: List<KitUpdateItem>) {
    val step = kitStepFor("updates", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        if (step == 0) {
            KitHead("Updates")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                KitNum("$ready", 56f, LocalAccentColor.current)
                Text("updates ready", style = kitSans(18f, 400))
            }
        } else {
            KitHead("Updates", "$ready ready")
            val shown = items.take(if (step == 1) 3 else 6)
            shown.forEachIndexed { i, item ->
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (!item.id.isNullOrBlank() || !item.logoUrl.isNullOrBlank() || item.logoRes != null) {
                        EmulatorLogoTile(
                            name = item.name,
                            id = item.id,
                            logoUrl = item.logoUrl,
                            logoRes = item.logoRes,
                            size = 28.dp,
                            corner = 8.dp,
                            letter = item.name.take(1).uppercase(),
                            maxDim = 96,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(item.name, style = kitSans(18f, 600), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.state, style = kitSans(16f, 400, if (item.state.contains("ready", true)) LocalAccentColor.current else HomeKit.Muted))
                }
                if (i != shown.lastIndex) KitHairline()
            }
        }
    }
}

@Composable
fun KitTogglesFace(cols: Int, rows: Int, toggles: List<Pair<String, Boolean>>) {
    val step = kitStepFor("toggles", cols, rows)
    val n = if (step == 0) 3 else if (step == 1) 4 else 6
    val shown = toggles.take(n)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        if (step > 0) {
            KitHead("Quick toggles")
            Spacer(Modifier.height(canvasPx(8f)))
        }
        val columns = if (step == 0) 3 else if (step == 2) 3 else 2
        shown.chunked(columns).forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                row.forEach { (name, on) ->
                    Row(
                        Modifier.weight(1f).fillMaxHeight().padding(end = canvasPx(12f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(name, style = kitSans(18f, 500), maxLines = 1)
                        Text(if (on) "ON" else "OFF", style = kitMono(13f, 500, if (on) LocalAccentColor.current else HomeKit.MutedLabel, 0.04f))
                    }
                }
            }
            KitHairline()
        }
    }
}

@Composable
fun KitPointsFace(cols: Int, rows: Int, ra: String, rift: String) {
    val step = kitStepFor("points", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        if (step == 0) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                KitLabel("RetroAchievements")
                Row(verticalAlignment = Alignment.Bottom) {
                    KitNum(ra, 44f, Color(0xFFD6BD83))
                    Text("pts", style = kitTitle(16f, 400, Color(0xFFB7B4BF)), modifier = Modifier.padding(start = canvasPx(6f)))
                }
            }
        } else {
            KitHead("Achievement points", if (step == 2) "combined" else null)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    KitLabel("RetroAchievements")
                    KitNum(ra, 56f, Color(0xFFD6BD83))
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(HomeKit.Line))
                Column(Modifier.weight(1f).padding(start = canvasPx(16f)), verticalArrangement = Arrangement.Center) {
                    KitLabel("Rift")
                    KitNum(rift, 56f, LocalAccentColor.current)
                }
            }
        }
    }
}

@Composable
fun KitAchievementsFace(cols: Int, rows: Int, title: String, progress: String, fraction: Float, art: ImageBitmap?) {
    val step = kitStepFor("achievements", cols, rows)
    Column(Modifier.fillMaxSize().then(kitPad(cols, rows))) {
        KitHead("Achievements", if (step > 0) "RetroAchievements" else null)
        if (step == 0) {
            Text(title, style = kitTitle(26f), maxLines = 1)
            Spacer(Modifier.weight(1f))
            KitNum(progress, 56f)
            KitBar(fraction, LocalAccentColor.current)
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                KitArt(art, Modifier.fillMaxWidth(0.4f).fillMaxHeight().clip(RoundedCornerShape(canvasPx(6f))))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(title, style = kitTitle(26f), maxLines = 2)
                    Spacer(Modifier.height(canvasPx(16f)))
                    KitNum(progress, 56f)
                    Spacer(Modifier.height(canvasPx(8f)))
                    KitBar(fraction, LocalAccentColor.current)
                }
            }
        }
    }
}

@Composable
fun KitPhotoFace(art: ImageBitmap?, caption: String?, large: Boolean) {
    Box(Modifier.fillMaxSize()) {
        if (art != null) KitArt(art, Modifier.fillMaxSize())
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Photo", style = kitSans(16f, 500, HomeKit.Muted))
        }
        if (large && caption != null) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9121116)))).padding(canvasPx(24f))) {
                Text(caption, style = kitSans(16f, 400, HomeKit.Text))
            }
        }
    }
}

@Composable
fun rememberKitArt(path: String?): ImageBitmap? =
    rememberArtworkBitmap(LocalContext.current, path, maxDim = 480)
