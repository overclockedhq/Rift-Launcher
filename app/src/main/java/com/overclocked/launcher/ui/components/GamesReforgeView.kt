package com.overclocked.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.overclocked.launcher.data.HqCompat
import com.overclocked.launcher.data.ReforgeCatalog
import com.overclocked.launcher.data.ReforgeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AndroidPortPhrase = Regex("\\bandroid[\\s_-]+ports?\\b", RegexOption.IGNORE_CASE)

internal val ReforgeFilterTabs = listOf(
    "All", "Recently updated", "Recomps", "Android ports", "Game patches", "Pokémon", "Installed", "Updates",
)

internal fun reforgeIsAndroidPort(entry: ReforgeEntry): Boolean {
    val values = listOf(entry.id, entry.category, entry.project, entry.notes, entry.sourceRepo) + entry.tags
    return values.any { AndroidPortPhrase.containsMatchIn(it) }
}

internal fun reforgeIsPatch(entry: ReforgeEntry): Boolean = entry.category == "rom-hack"

internal fun reforgeIsRecent(entry: ReforgeEntry, checked: String): Boolean {
    if (entry.updated.isBlank() || checked.isBlank()) return false
    return runCatching {
        val days = ChronoUnit.DAYS.between(LocalDate.parse(entry.updated), LocalDate.parse(checked))
        days in 0..6
    }.getOrDefault(false)
}

internal fun reforgeMatchesFilter(
    entry: ReforgeEntry,
    filter: String,
    owned: Set<String>,
    installed: Set<String>,
    checked: String,
): Boolean = when (filter) {
    "Recently updated" -> reforgeIsRecent(entry, checked)
    "Recomps" -> entry.category == "recomp"
    "Android ports" -> reforgeIsAndroidPort(entry)
    "Game patches" -> reforgeIsPatch(entry)
    "Pokémon" -> entry.tags.any { it.equals("Pokémon", true) || it.equals("pokemon", true) } ||
        entry.title.contains("pokémon", true) || entry.title.contains("pokemon", true)
    "Installed" -> entry.id in installed || entry.id in owned
    "Updates" -> false
    else -> true
}

internal fun reforgePackScale(console: String): Float = when (console) {
    "GBA", "GBC", "Game Boy" -> 0.82f
    "3DS" -> 0.88f
    "DS", "Nintendo DS", "PSP" -> 0.86f
    else -> 1f
}

internal fun reforgePackaging(console: String): String = when (console) {
    "PS1" -> "Jewel case"
    "GBC", "GBA", "N64", "Game Boy", "SNES" -> "Cardboard box"
    "GameCube", "Xbox 360", "Switch", "PS2", "Original Xbox", "Xbox", "Wii", "Wii U", "PS3" -> "Game case"
    "3DS", "Nintendo DS", "DS", "PSP" -> "Handheld game case"
    "PC" -> "PC game box"
    "Genesis" -> "Clamshell case"
    "Saturn" -> "Long jewel case"
    else -> "Game case"
}

internal fun reforgeClean(text: String): String = gamesPlainText(text)
    .replace(Regex("\\bROMs?\\b", RegexOption.IGNORE_CASE), "game files")
    .replace(Regex("\\bdumps\\b", RegexOption.IGNORE_CASE), "game files")
    .replace(Regex("\\bdump\\b", RegexOption.IGNORE_CASE), "game file")
    .replace(Regex("\\bdumped\\b", RegexOption.IGNORE_CASE), "extracted")

/** Prototype completion pop: scale .96 → 1.02 → 1 over 420ms, easing on each half. */
internal fun reforgePopScale(ms: Float): Float {
    if (ms <= 0f) return 0.96f
    if (ms >= 420f) return 1f
    return if (ms < 210f) {
        val u = GamesTabEase.transform(ms / 210f)
        0.96f + 0.06f * u
    } else {
        val u = GamesTabEase.transform((ms - 210f) / 210f)
        1.02f - 0.02f * u
    }
}

internal fun reforgeDate(raw: String): String {
    if (raw.isBlank()) return "—"
    return runCatching {
        val date = java.time.LocalDate.parse(raw)
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        "${months[date.monthValue - 1]} ${date.dayOfMonth}, ${date.year}"
    }.getOrDefault(raw)
}

internal fun reforgeSizeLabel(bytes: Long): String = when {
    bytes <= 0L -> "Not listed"
    bytes >= 1_073_741_824L -> String.format("%.1f GB", bytes / 1_073_741_824.0)
    bytes < 1_048_576L -> "${(bytes / 1024L).coerceAtLeast(1)} KB"
    else -> "${(bytes / 1_048_576L)} MB"
}

internal data class ReforgeShelfModel(
    val entries: List<ReforgeEntry>,
    val owned: Set<String>,
    val installed: Set<String>,
    val checked: String,
    val filter: String,
    val platform: String,
    val sortNewest: Boolean,
    val scanLine: String,
    val scanOk: Boolean,
    val view: String,
    val settled: Boolean,
    val previewDetailId: String? = null,
    val previewDownloading: Boolean = false,
    val settledDetail: Boolean = false,
    val previewDetailFlight: Float? = null,
    val previewDetailMs: Float? = null,
    val previewCompleteMs: Float? = null,
)

@Composable
internal fun GamesReforgeView(
    model: ReforgeShelfModel,
    onFilter: (String) -> Unit,
    onPlatform: () -> Unit,
    onSort: () -> Unit,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
    onAllowScan: () -> Unit,
    onDetailOpenChanged: (Boolean) -> Unit = {},
    onInstalledChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current || model.settled
    val accent = LocalAccentColor.current
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(model.entries.firstOrNull { it.id == model.previewDetailId }) }
    var closingDetail by remember { mutableStateOf(false) }
    val detailFlight = remember { Animatable(if (model.previewDetailId != null && model.settled) (model.previewDetailFlight ?: 1f) else 0f) }
    val detailMs = remember { Animatable(model.previewDetailMs ?: if (model.previewDetailId != null && model.settled) 480f else 0f) }
    val shelfClock = remember { Animatable(if (model.settled || reduce) 2400f else 0f) }
    val coverBounds = remember { mutableStateMapOf<String, FloatArray>() }
    var flightFrom by remember { mutableStateOf<FloatArray?>(null) }
    val density = LocalDensity.current
    val scale = canvasScale()
    LaunchedEffect(model.settled, reduce) {
        if (model.settled || reduce) shelfClock.snapTo(2400f)
        else {
            shelfClock.snapTo(0f)
            shelfClock.animateTo(2400f, tween(2400, easing = LinearEasing))
        }
    }
    var focusId by remember { mutableStateOf(model.entries.firstOrNull()?.id) }
    val downloads = remember { mutableStateMapOf<String, Float>() }
    val downloaded = remember { mutableStateMapOf<String, Boolean>() }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    val featuredIds = listOf(
        "sekiro-recomp", "pokemon-ruby-pokerecomp", "perfect-dark-android",
        "sotn-ultimate-android", "ico-pc", "lost-odyssey-recomp",
    )
    val featured = featuredIds.mapNotNull { id -> model.entries.firstOrNull { it.id == id } }
    val shown = remember(model.entries, model.filter, model.platform, model.sortNewest, model.owned, model.installed, model.checked) {
        model.entries
            .filter { reforgeMatchesFilter(it, model.filter, model.owned, model.installed + downloaded.keys, model.checked) }
            .filter { model.platform.isBlank() || it.console == model.platform }
            .sortedWith(
                if (model.sortNewest) {
                    compareByDescending<ReforgeEntry> { it.updated }.thenBy { it.title }
                } else {
                    compareBy { it.title.replace(Regex("^(the|a) ", RegexOption.IGNORE_CASE), "") }
                },
            )
    }
    LaunchedEffect(selected != null) { onDetailOpenChanged(selected != null) }
    LaunchedEffect(selected?.id, downloaded.keys.toSet(), model.installed) {
        val entry = selected
        onInstalledChanged(entry != null && (entry.id in model.installed || downloaded[entry.id] == true))
    }
    LaunchedEffect(selected?.id, coverBounds[selected?.id]) {
        val id = selected?.id ?: return@LaunchedEffect
        if (flightFrom == null) flightFrom = coverBounds[id]
    }
    LaunchedEffect(model.previewDownloading, selected?.id) {
        if (model.previewDownloading && selected != null) downloads[selected!!.id] = 0.62f
    }

    fun installed(entry: ReforgeEntry) = entry.id in model.installed || downloaded[entry.id] == true
    fun openDetail(entry: ReforgeEntry) {
        flightFrom = coverBounds[entry.id]
        selected = entry
        focusId = entry.id
        closingDetail = false
    }
    fun closeDetail() {
        closingDetail = true
    }
    LaunchedEffect(selected?.id, closingDetail, model.settled, model.previewDetailFlight) {
        if (selected == null) return@LaunchedEffect
        if (model.previewDetailMs != null && !closingDetail) {
            detailMs.snapTo(model.previewDetailMs)
            detailFlight.snapTo(GamesTabEase.transform((model.previewDetailMs / 480f).coerceIn(0f, 1f)))
            return@LaunchedEffect
        }
        if (model.previewDetailFlight != null && !closingDetail) {
            detailFlight.snapTo(model.previewDetailFlight)
            return@LaunchedEffect
        }
        if (model.settled && !closingDetail) {
            detailFlight.snapTo(1f)
            detailMs.snapTo(480f)
            return@LaunchedEffect
        }
        if (closingDetail) {
            kotlinx.coroutines.coroutineScope {
                launch { detailMs.animateTo(0f, tween(if (reduce) 0 else 300, easing = LinearEasing)) }
                detailFlight.animateTo(0f, tween(if (reduce) 0 else 300, easing = GamesTabEase))
            }
            selected = null
            closingDetail = false
        } else {
            detailFlight.snapTo(0f)
            detailMs.snapTo(0f)
            kotlinx.coroutines.coroutineScope {
                launch { detailMs.animateTo(480f, tween(if (reduce) 0 else 480, easing = LinearEasing)) }
                detailFlight.animateTo(1f, tween(if (reduce) 0 else 480, easing = GamesTabEase))
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        val shelfFade = remember { Animatable(1f) }
        LaunchedEffect(selected != null, reduce) {
            shelfFade.animateTo(if (selected == null) 1f else 0f, tween(if (reduce) 0 else 260, easing = GamesTabEase))
        }
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shelfFade.value }
                .padding(horizontal = canvasPx(GamesSidePx)),
        ) {
            Row(
                Modifier.fillMaxWidth().graphicsLayer {
                    val u = GamesTabEase.transform((shelfClock.value / 560f).coerceIn(0f, 1f))
                    alpha = u
                    translationY = (1f - u) * 14f * scale * density.density
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Fresh on the shelf", style = redesignTitle(30f, 600, GamesTabText))
                Spacer(Modifier.width(canvasPx(16f)))
                Text("LATEST UPDATES", style = redesignMono(20f, 500, GamesTabMuted))
                Spacer(Modifier.weight(1f))
                Text(model.scanLine, style = redesignBody(26f, 500, if (model.scanOk) GamesTabOk else GamesTabMuted), maxLines = 1)
                Spacer(Modifier.width(canvasPx(16f)))
                Text("Rescan", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onRescan))
                Spacer(Modifier.width(canvasPx(14f)))
                Text("Change folder", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onChangeFolder))
            }
            Spacer(Modifier.height(canvasPx(4f)))
            ReforgeShelfRow(
                games = featured,
                columns = 6,
                owned = model.owned,
                installed = model.installed + downloaded.keys,
                focusId = focusId,
                accent = accent,
                onFocus = { focusId = it },
                onOpen = ::openDetail,
                shelfClock = { shelfClock.value },
                entranceDelay = 160f,
                onBounds = { id, rect -> coverBounds[id] = rect },
                hideId = selected?.id,
            )
            Spacer(Modifier.height(canvasPx(6f)))
            Row(
                Modifier.fillMaxWidth().height(canvasPx(36f)).graphicsLayer {
                    val u = GamesTabEase.transform(((shelfClock.value - 60f) / 560f).coerceIn(0f, 1f))
                    alpha = u
                    translationY = (1f - u) * 14f * scale * density.density
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("The collection", style = redesignTitle(30f, 600, GamesTabText))
                Spacer(Modifier.width(canvasPx(12f)))
                Text("${shown.size} TITLES", style = redesignMono(20f, 500, GamesTabMuted))
                Spacer(Modifier.weight(1f))
                Text("X  Platform:  ", style = redesignMono(20f, 500, GamesTabMuted))
                Text(if (model.platform.isBlank()) "All platforms" else model.platform, style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onPlatform))
                Spacer(Modifier.width(canvasPx(22f)))
                Text("Y  Sort:  ", style = redesignMono(20f, 500, GamesTabMuted))
                Text(if (model.sortNewest) "Newest" else "A–Z", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onSort))
            }
            ReforgeFilterRow(model.entries, model.filter, model.owned, model.installed + downloaded.keys, model.checked, accent, onFilter)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                shown.chunked(7).forEach { row ->
                    ReforgeShelfRow(
                        games = row,
                        columns = 7,
                        owned = model.owned,
                        installed = model.installed + downloaded.keys,
                        focusId = focusId,
                        accent = accent,
                        onFocus = { focusId = it },
                        onOpen = ::openDetail,
                        shelfClock = { shelfClock.value },
                        entranceDelay = 160f,
                        onBounds = { id, rect -> coverBounds[id] = rect },
                        hideId = selected?.id,
                    )
                }
            }
        }
        val current = selected
        if (current != null) {
            GamesReforgeDetail(
                entry = current,
                owned = current.id in model.owned,
                installed = installed(current),
                progress = downloads[current.id],
                accent = accent,
                onDownload = {
                    if (current.downloadUrl.isBlank()) return@GamesReforgeDetail
                    downloadJob?.cancel()
                    downloads[current.id] = 0f
                    downloadJob = scope.launch {
                        val ok = reforgeDownload(context, current) { p -> downloads[current.id] = p }
                        downloads.remove(current.id)
                        if (ok) downloaded[current.id] = true
                        else runCatching { uri.openUri(current.downloadUrl) }
                    }
                },
                onCancel = {
                    downloadJob?.cancel()
                    downloads.remove(current.id)
                },
                onPlay = {
                    val launch = current.sourceRepo.takeIf { it.isNotBlank() }
                    if (launch != null) runCatching { uri.openUri(current.downloadUrl.ifBlank { launch }) }
                },
                onSource = { if (current.sourceRepo.isNotBlank()) uri.openUri(current.sourceRepo) },
                onCoverage = {
                    if (current.article.isNotBlank()) uri.openUri("https://overclockedhq.com" + current.article)
                },
                onClose = { closeDetail() },
                settled = model.settled && model.previewDetailFlight == null,
                flight = { detailFlight.value },
                flightMs = { detailMs.value },
                closing = closingDetail,
                startRect = flightFrom,
                completeMs = model.previewCompleteMs,
            )
        }
        @Suppress("UNUSED_VARIABLE")
        val keepAllow = onAllowScan
    }
}

@Composable
private fun ReforgeFilterRow(
    entries: List<ReforgeEntry>,
    filter: String,
    owned: Set<String>,
    installed: Set<String>,
    checked: String,
    accent: Color,
    onFilter: (String) -> Unit,
) {
    val geoms = remember { androidx.compose.runtime.mutableStateListOf<Pair<Float, Float>>() }
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(1f) }
    var placed by remember { mutableStateOf(false) }
    val selected = ReforgeFilterTabs.indexOf(filter).coerceAtLeast(0)
    val target = geoms.getOrNull(selected)
    LaunchedEffect(selected, target?.first, target?.second, placed) {
        val geom = target ?: return@LaunchedEffect
        if (geom.second <= 0f) return@LaunchedEffect
        if (!placed) {
            left.snapTo(geom.first)
            width.snapTo(geom.second)
            placed = true
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { left.animateTo(geom.first, tween(300, easing = GamesTabEase)) }
                launch { width.animateTo(geom.second, tween(300, easing = GamesTabEase)) }
            }
        }
    }
    val density = LocalDensity.current
    val base = remember { mutableFloatStateOf(1f) }
    Box(Modifier.fillMaxWidth().height(canvasPx(46f))) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(22f)),
        ) {
            ReforgeFilterTabs.forEachIndexed { index, tab ->
                val count = entries.count { reforgeMatchesFilter(it, tab, owned, installed, checked) }
                val on = tab == filter
                Column(
                    Modifier
                        .clickable { onFilter(tab) }
                        .onGloballyPositioned { coords ->
                            val next = coords.positionInParent().x to coords.size.width.toFloat()
                            if (index < geoms.size) {
                                if (geoms[index] != next) geoms[index] = next
                            } else {
                                while (geoms.size < index) geoms.add(0f to 0f)
                                geoms.add(next)
                            }
                            if (next.second > base.floatValue) base.floatValue = next.second
                        },
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(tab, style = redesignTitle(26f, if (on) 600 else 500, if (on) GamesTabText else GamesTabMuted), maxLines = 1)
                        Spacer(Modifier.width(canvasPx(6f)))
                        Text("$count", style = redesignMono(20f, 500, if (on) accent else GamesTabMuted))
                    }
                    Spacer(Modifier.height(canvasPx(9f)))
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .width(with(density) { base.floatValue.toDp() })
                .height(canvasPx(3f))
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    translationX = if (placed) left.value else (target?.first ?: 0f)
                    val drawWidth = if (placed) width.value else (target?.second ?: 0f)
                    scaleX = if (base.floatValue > 0f) (drawWidth / base.floatValue).coerceAtLeast(0.001f) else 1f
                    alpha = if (drawWidth > 0f) 1f else 0f
                }
                .background(accent),
        )
    }
}

@Composable
private fun ReforgeShelfRow(
    games: List<ReforgeEntry>,
    columns: Int,
    owned: Set<String>,
    installed: Set<String>,
    focusId: String?,
    accent: Color,
    onFocus: (String) -> Unit,
    onOpen: (ReforgeEntry) -> Unit,
    shelfClock: () -> Float,
    entranceDelay: Float,
    onBounds: (String, FloatArray) -> Unit,
    hideId: String?,
) {
    val density = LocalDensity.current
    val scale = canvasScale()
    val reduce = LocalReduceEffects.current
    Row(
        Modifier.fillMaxWidth().height(canvasPx(292f)),
        horizontalArrangement = Arrangement.spacedBy(canvasPx(26f)),
    ) {
        games.forEachIndexed { slot, entry ->
            val focused = entry.id == focusId
            val focusT = remember(entry.id) { Animatable(if (focused) 1f else 0f) }
            LaunchedEffect(focused, reduce) {
                focusT.animateTo(if (focused) 1f else 0f, tween(if (reduce) 0 else 180, easing = GamesTabEase))
            }
            val shiftX = remember(entry.id) { Animatable(0f) }
            val shiftY = remember(entry.id) { Animatable(0f) }
            val reflow = remember(entry.id) { Animatable(1f) }
            var lastPos by remember(entry.id) { mutableStateOf<Offset?>(null) }
            val scope = rememberCoroutineScope()
            Column(
                Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInParent()
                        val previous = lastPos
                        if (previous == null && shelfClock() >= 1200f && !reduce) {
                            scope.launch {
                                reflow.snapTo(0f)
                                kotlinx.coroutines.delay((slot * 25).toLong())
                                reflow.animateTo(1f, tween(320, easing = GamesTabEase))
                            }
                        } else if (previous != null && (previous.x != pos.x || previous.y != pos.y) && !reduce) {
                            scope.launch {
                                shiftX.snapTo(previous.x - pos.x)
                                shiftY.snapTo(previous.y - pos.y)
                                launch { shiftX.animateTo(0f, tween(380, easing = GamesTabEase)) }
                                launch { shiftY.animateTo(0f, tween(380, easing = GamesTabEase)) }
                            }
                        }
                        lastPos = pos
                    }
                    .graphicsLayer {
                        val clock = shelfClock()
                        val start = entranceDelay + slot * 40f
                        val enter = GamesTabEase.transform(((clock - start) / 520f).coerceIn(0f, 1f))
                        val fresh = reflow.value
                        alpha = if (entry.id == hideId) 0f else enter * fresh
                        translationX = shiftX.value
                        translationY = shiftY.value + (1f - enter) * 34f * scale * density.density + (1f - fresh) * 18f * scale * density.density
                    }
                    .clickable {
                        onFocus(entry.id)
                        onOpen(entry)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(222f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val colW = ((1920f - 112f - 26f * (columns - 1)) / columns) * scale
                    val ratio = entry.boxAspect.coerceAtLeast(0.2f)
                    val pack = reforgePackScale(entry.console)
                    val w = min(colW * 0.92f * pack, 198f * scale * 0.97f * ratio * pack)
                    val h = w / ratio
                    Box(
                        Modifier
                            .width(with(density) { w.toDp() })
                            .height(with(density) { h.toDp() })
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                onBounds(entry.id, floatArrayOf(b.left, b.top, b.width, b.height))
                            }
                            .graphicsLayer {
                                val focusU = focusT.value
                                translationY = -14f * focusU * scale * density.density
                                val s = 1f + 0.05f * focusU
                                scaleX = s
                                scaleY = s
                                rotationY = -6f * focusU
                                rotationX = 3f * focusU
                                cameraDistance = 18f * density.density
                            },
                    ) {
                        ReforgeCover(entry)
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(3f))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .width(canvasPx(72f))
                        .height(canvasPx(3f))
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = focusT.value
                            alpha = focusT.value
                        }
                        .background(accent),
                )
                Spacer(Modifier.height(canvasPx(8f)))
                Text(entry.console.uppercase(), style = redesignMono(20f, 500, accent), maxLines = 1)
                Text(
                    entry.title,
                    style = redesignTitle(26f, 600, if (focused) Color.White else GamesTabText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(entry.version)
                        if (entry.id in owned || entry.id in installed) append("  ·  You have this")
                    },
                    style = redesignBody(26f, 500, if (entry.id in owned || entry.id in installed) GamesTabOk else GamesTabMuted),
                    maxLines = 1,
                )
            }
        }
        repeat((columns - games.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ReforgeCover(entry: ReforgeEntry) {
    val context = LocalContext.current
    val art = rememberReforgeArt(context, entry.art)
    if (art != null) {
        Image(art, entry.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    } else {
        Box(
            Modifier.fillMaxSize().border(canvasPx(1f), GamesTabLine),
            contentAlignment = Alignment.Center,
        ) {
            Text(entry.title, style = redesignBody(26f, 500, GamesTabMuted), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GamesReforgeDetail(
    entry: ReforgeEntry,
    owned: Boolean,
    installed: Boolean,
    progress: Float?,
    accent: Color,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onPlay: () -> Unit,
    onSource: () -> Unit,
    onCoverage: () -> Unit,
    onClose: () -> Unit,
    settled: Boolean = false,
    flight: () -> Float = { 1f },
    flightMs: () -> Float = { 480f },
    closing: Boolean = false,
    startRect: FloatArray? = null,
    completeMs: Float? = null,
) {
    val reduce = LocalReduceEffects.current || settled
    var endRect by remember { mutableStateOf<FloatArray?>(null) }
    val popMs = remember { Animatable(completeMs ?: 420f) }
    val labelMs = remember { Animatable((completeMs ?: 320f).coerceAtMost(320f)) }
    var sawInstalled by remember(entry.id) { mutableStateOf(installed && completeMs == null) }
    val motionDensity = LocalDensity.current.density
    val motionScale = canvasScale()
    LaunchedEffect(installed, completeMs, reduce) {
        if (completeMs != null) {
            popMs.snapTo(completeMs)
            labelMs.snapTo(completeMs.coerceAtMost(320f))
            return@LaunchedEffect
        }
        if (installed && !sawInstalled) {
            sawInstalled = true
            if (reduce) {
                popMs.snapTo(420f)
                labelMs.snapTo(320f)
            } else {
                popMs.snapTo(0f)
                labelMs.snapTo(0f)
                kotlinx.coroutines.coroutineScope {
                    launch { popMs.animateTo(420f, tween(420, easing = LinearEasing)) }
                    launch { labelMs.animateTo(320f, tween(320, easing = LinearEasing)) }
                }
            }
        } else if (!installed) {
            sawInstalled = false
            popMs.snapTo(420f)
            labelMs.snapTo(320f)
        }
    }
    val downloading = progress != null
    val patch = reforgeIsPatch(entry)
    val status = when {
        installed -> "Installed"
        downloading -> "Downloading"
        else -> "Own copy"
    }
    val action = when {
        installed -> "Play"
        downloading -> "Downloading"
        patch -> "Get the official patch"
        else -> "Download"
    }
    Row(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val u = flight()
                alpha = if (closing) {
                    val elapsed = (1f - u) * 300f
                    if (elapsed <= 220f) 1f else (1f - (elapsed - 220f) / 80f).coerceIn(0f, 1f)
                } else {
                    GamesTabEase.transform(((u * 480f) / 280f).coerceIn(0f, 1f))
                }
            }
            .padding(horizontal = canvasPx(GamesSidePx), vertical = canvasPx(8f)),
    ) {
        Column(
            Modifier
                .width(canvasPx(600f))
                .fillMaxHeight()
                .drawBehind { drawLine(GamesTabLine, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = 1f) }
                .padding(end = canvasPx(28f)),
        ) {
            Text("REFORGE  /  DETAILS", style = redesignMono(20f, 500, GamesTabMuted))
            Spacer(Modifier.height(canvasPx(18f)))
            Row(Modifier.fillMaxWidth()) {
                Text(entry.console.uppercase(), style = redesignMono(20f, 500, accent))
                Spacer(Modifier.weight(1f))
                Text(if (patch) "GAME PATCH" else "RECOMP", style = redesignMono(20f, 500, GamesTabMuted))
            }
            Spacer(Modifier.height(canvasPx(18f)))
            Box(Modifier.fillMaxWidth().height(canvasPx(514f)), contentAlignment = Alignment.BottomCenter) {
                val ratio = entry.boxAspect.coerceAtLeast(0.2f)
                val h = 514f
                val w = (h * ratio).coerceAtMost(404f)
                Box(
                    Modifier
                        .width(canvasPx(w))
                        .height(canvasPx(h.coerceAtMost(w / ratio)))
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            endRect = floatArrayOf(b.left, b.top, b.width, b.height)
                        }
                        .graphicsLayer {
                            val u = if (reduce) 1f else flight()
                            val from = startRect
                            val to = endRect
                            transformOrigin = TransformOrigin(0f, 0f)
                            if (from != null && to != null && to[2] > 1f) {
                                translationX = (1f - u) * (from[0] - to[0])
                                translationY = (1f - u) * (from[1] - to[1])
                                scaleX = (from[2] / to[2]) + (1f - from[2] / to[2]) * u
                                scaleY = (from[3] / to[3].coerceAtLeast(1f)) + (1f - from[3] / to[3].coerceAtLeast(1f)) * u
                            } else {
                                translationY = (1f - u) * 180f
                                val s = 0.55f + 0.45f * u
                                scaleX = s
                                scaleY = s
                            }
                        },
                ) { ReforgeCover(entry) }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(1f))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent))),
            )
            Spacer(Modifier.height(canvasPx(28f)))
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(36f))) {
                ReforgeStatBlock("STATUS", status, if (installed) GamesTabOk else GamesTabText)
                ReforgeStatBlock("VERSION", entry.version, accent)
                ReforgeStatBlock("PACKAGING", reforgePackaging(entry.console), GamesTabText)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = canvasPx(36f))
                .verticalScroll(rememberScrollState()),
        ) {
            val blockScale = canvasScale()
            val blockDensity = LocalDensity.current.density
            fun block(index: Int) = Modifier.graphicsLayer {
                val ms = flightMs()
                val shown = if (closing) 1f else GamesTabEase.transform(((ms - (140f + index * 45f)) / 420f).coerceIn(0f, 1f))
                alpha = shown
                translationX = (1f - shown) * 28f * blockScale * blockDensity
            }
            Text("${entry.console.uppercase()}  ·  ${entry.version}", style = redesignMono(20f, 500, accent), modifier = block(0))
            Text(entry.title, style = redesignTitle(54f, 700, GamesTabText), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = block(1))
            Text(reforgeClean(entry.notes), style = redesignBody(26f, 500, GamesTabMuted), maxLines = 2, modifier = block(2))
            if (owned) Text("You have this", style = redesignBody(26f, 600, GamesTabOk), modifier = block(3))
            Spacer(Modifier.height(canvasPx(12f)))
            ReforgeInfoRow("YOU BRING", reforgeClean(entry.ownCopySource.ifBlank { "Your own copy" }), block(4))
            ReforgeInfoRow("PROJECT", entry.project, block(5))
            ReforgeInfoRow("DOWNLOAD SIZE", reforgeSizeLabel(entry.sizeBytes), block(6))
            ReforgeInfoRow("UPDATED", reforgeDate(entry.updated), block(7))
            ReforgeInfoRow("REQUIRED VERSION", reforgeClean(entry.guideVersion.ifBlank { "See project README" }), block(8))
            ReforgeInfoRow("OVERCLOCKED HQ COMPATIBILITY", reforgeCompatLine(entry), block(9))
            Spacer(Modifier.height(canvasPx(8f)))
            Text("SETUP", style = redesignMono(20f, 500, GamesTabMuted), modifier = block(10))
            entry.setupSteps.filter { it.isNotBlank() }.take(5).forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(6f))) {
                    Text("%02d".format(index + 1), style = redesignMono(20f, 500, accent), modifier = Modifier.width(canvasPx(42f)))
                    Text(reforgeClean(step), style = redesignBody(26f, 500, GamesTabText))
                }
            }
            Spacer(Modifier.height(canvasPx(16f)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(18f))) {
                Box(
                    Modifier
                        .height(canvasPx(72f))
                        .width(canvasPx(if (patch && !installed) 420f else 380f))
                        .graphicsLayer {
                            val s = reforgePopScale(popMs.value)
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(canvasPx(4f)))
                        .background(accent.copy(alpha = if (downloading) 0.55f else 1f))
                        .clickable {
                            when {
                                downloading -> Unit
                                installed -> onPlay()
                                else -> onDownload()
                            }
                        },
                    contentAlignment = if (installed && !downloading) Alignment.CenterStart else Alignment.Center,
                ) {
                    if (downloading) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = (progress ?: 0f).coerceIn(0f, 1f)
                                }
                                .background(Color(0xFF8E3030)),
                        )
                    }
                    Row(
                        Modifier
                            .padding(start = if (installed && !downloading) canvasPx(34f) else canvasPx(0f))
                            .graphicsLayer {
                                if (installed && !downloading) {
                                    val u = GamesTabEase.transform((labelMs.value / 320f).coerceIn(0f, 1f))
                                    alpha = u
                                    translationY = (1f - u) * 8f * motionScale * motionDensity
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(14f)),
                    ) {
                        if (installed && !downloading) {
                            androidx.compose.foundation.Canvas(Modifier.size(canvasPx(22f), canvasPx(24f))) {
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(size.width * 0.14f, size.height * 0.08f)
                                    lineTo(size.width * 0.92f, size.height * 0.5f)
                                    lineTo(size.width * 0.14f, size.height * 0.92f)
                                    close()
                                }
                                drawPath(path, Color(0xFF171116))
                            }
                        }
                        Text(
                            if (downloading) "Downloading   ${((progress ?: 0f) * 100).roundToInt()}%" else action,
                            style = redesignTitle(28f, 700, Color(0xFF161016)),
                        )
                    }
                }
                if (downloading) {
                    Text("Cancel download", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onCancel))
                    val got = ((progress ?: 0f) * entry.sizeBytes).toLong()
                    Text(
                        "Downloading · ${reforgeSizeLabel(got)} of ${reforgeSizeLabel(entry.sizeBytes)}",
                        style = redesignBody(26f, 500, GamesTabMuted),
                    )
                } else {
                    Text("Source", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onSource))
                    Text(
                        "Coverage",
                        style = redesignBody(26f, 600, if (entry.article.isBlank()) GamesTabMuted else GamesTabText),
                        modifier = Modifier.clickable(onClick = onCoverage),
                    )
                    Text("Close", style = redesignBody(26f, 600, GamesTabText), modifier = Modifier.clickable(onClick = onClose))
                }
                if (installed && !downloading) {
                    Text("Installed. Set up your game files on first launch.", style = redesignBody(26f, 500, GamesTabOk))
                }
            }
        }
    }
}

@Composable
private fun ReforgeStatBlock(label: String, value: String, color: Color) {
    Column {
        Text(label, style = redesignMono(20f, 500, GamesTabMuted))
        Text(value, style = redesignBody(26f, 600, color), maxLines = 1)
    }
}

@Composable
private fun ReforgeInfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(canvasPx(42f))
            .drawBehind { drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = redesignMono(20f, 500, GamesTabMuted))
        Spacer(Modifier.weight(1f))
        Text(value, style = redesignBody(26f, 500, GamesTabText), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun reforgeCompatLine(entry: ReforgeEntry): String {
    val summary = HqCompat.forGame(
        com.overclocked.launcher.data.GameEntry(entry.id, entry.title, com.overclocked.launcher.data.GameSystem.PC, emptyList()),
    )
    return if (summary == null) "No community reports yet" else "${summary.rating.label} · ${summary.reportCount}"
}

private suspend fun reforgeDownload(context: Context, entry: ReforgeEntry, onProgress: (Float) -> Unit): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(entry.downloadUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
            }
            conn.connect()
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: entry.sizeBytes
            val dest = File(context.cacheDir, "reforge-dl").apply { mkdirs() }
            val file = File(dest, entry.id + "-" + entry.downloadUrl.substringAfterLast('/').ifBlank { "pkg" })
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buf = ByteArray(32 * 1024)
                    var read = 0L
                    while (isActive) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress((read.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            if (entry.downloadKind.equals("apk", true) || file.extension.equals("apk", true)) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
            }
            file.exists() && file.length() > 0
        }.getOrDefault(false)
    }
