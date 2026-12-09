package com.overclocked.launcher.ui.screens

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * B72/B73 Cover Flow: a snap-scrolling row of box art, centre cover
 * enlarged (0.78 to 1.08 scale + fade), stick/D-pad left-right, caption
 * names the centred game. Tap/A opens the full detail screen; it never
 * launches. B73: box art (hero only as fallback), always FIT inside the
 * card, cover width sized from the row height (h / 1.10 - 30dp, x 0.67,
 * clamped 160-300dp) so the 1.08x centre fits.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CoverFlowGames(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    playtime: Map<String, PlaytimeEntry>,
    onOpenDetails: (GameEntry) -> Unit,
    onYPress: (GameEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    BoxWithConstraints(modifier) {
        val rowH = maxHeight - 40.dp
        val coverW = ((rowH / 1.10f - 30.dp) * 0.67f).coerceIn(160.dp, 300.dp)
        val coverH = coverW / 0.67f
        val sidePad = (maxWidth - coverW) / 2
        val centeredIndex by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: 0
            }
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(horizontal = sidePad.coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy((-18).dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(rowH)
            ) {
                itemsIndexed(games, key = { _, g -> g.id }) { index, game ->
                    val art = rememberArtworkBitmap(context, gameArtwork[game.id] ?: gameHeroArtwork[game.id], maxDim = 512)
                    val scope = rememberCoroutineScope()
                    val info = listState.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
                    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val dist = item?.let { abs(it.offset + it.size / 2f - center) } ?: Float.MAX_VALUE
                    val coverPx = with(density) { coverW.toPx() }
                    val t = (1f - (dist / (coverPx * 1.5f))).coerceIn(0f, 1f)
                    val scale = 0.78f + (1.08f - 0.78f) * t
                    Box(
                        Modifier
                            .width(coverW)
                            .height(coverH)
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                alpha = 0.45f + 0.55f * t
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(OverclockedColors.Card)
                            .border(TileBorder, RoundedCornerShape(14.dp))
                            .onFocusChanged { if (it.isFocused) scope.launch { listState.animateScrollToItem(index) } }
                            .combinedClickable(
                                onClick = { onOpenDetails(game) },
                                onLongClick = { onYPress(game) }
                            )
                            .focusOutline(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (art != null) {
                            Image(art, game.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                        } else {
                            Text(game.title, style = sans(15f, 800, OverclockedColors.TextMuted), modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
            games.getOrNull(centeredIndex)?.let { g ->
                val mins = playtime["game:${g.id}"]?.totalMinutes ?: 0
                Text(
                    g.title,
                    style = sans(16f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    (if (mins > 0) com.overclocked.launcher.ui.components.formatPlaytime(mins) + " played" else g.system.label) +
                        " · tap for details · Y for options",
                    style = sans(11.5f, 600, accent)
                )
            }
        }
    }
}

/**
 * B67/B68: small "Recommended drivers" chips for this console (one or two
 * picks, never invented). Each chip downloads the resolved zip for this
 * GPU to Downloads/Rift; a chip already downloaded shows a green check.
 */
@Composable
internal fun RecommendedDriverChips(system: GameSystem, modifier: Modifier = Modifier) {
    val picks = remember(system) { DownloadsHub.recommendedDrivers(system) }
    if (picks.isEmpty()) {
        Spacer(modifier)
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val menuDriversCache by DownloadsHub.drivers(context).collectAsState(initial = DriversCache(emptyList(), null, 0L, false))
    val menuGpu by produceState<DetectedGpu?>(null) { value = GpuDetect.detect() }
    LaunchedEffect(Unit) { DownloadsHub.refreshIfStale(context) }
    var downloadingDriverId by remember { mutableStateOf<String?>(null) }
    var driverDownloadProgress by remember { mutableStateOf(0f) }
    val resolved = remember(menuDriversCache, menuGpu, picks) {
        picks.associate { pick ->
            pick.driverId to DownloadsHub.driverById(menuDriversCache.drivers, pick.driverId)
                ?.let { DownloadsHub.resolveRecommendedAsset(it, menuGpu?.gen, pick.preferredTag) }
        }
    }
    val downloadedDriverIds = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(resolved) {
        resolved.forEach { (id, pair) ->
            if (pair != null) downloadedDriverIds[id] = DownloadsHub.isDriverAssetDownloaded(context, pair.second.name)
        }
    }
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Recommended drivers", style = sans(11f, 800, OverclockedColors.TextMuted))
        picks.forEach { pick ->
            val pair = resolved[pick.driverId]
            val done = downloadedDriverIds[pick.driverId] == true
            val label = if (downloadingDriverId == pick.driverId) "${pick.shortName} ${(driverDownloadProgress * 100).toInt()}%" else pick.shortName
            DriveModeChip(
                label = label,
                selected = false,
                leadingIcon = if (done) Icons.Filled.CheckCircle else Icons.Filled.KeyboardArrowDown,
                leadingIconTint = if (done) OverclockedColors.Ok else null,
                onClick = {
                    if (pair == null) {
                        com.overclocked.launcher.ui.components.openExternalUrl(context, com.overclocked.launcher.data.DRIVERS_PAGE_URL)
                        return@DriveModeChip
                    }
                    if (downloadingDriverId != null) return@DriveModeChip
                    scope.launch {
                        downloadingDriverId = pick.driverId
                        driverDownloadProgress = 0f
                        val ok = DownloadsHub.downloadDriverAsset(context, pair.second) { d, t ->
                            if (t > 0) driverDownloadProgress = (d.toFloat() / t).coerceIn(0f, 1f)
                        }
                        downloadingDriverId = null
                        if (ok) {
                            downloadedDriverIds[pick.driverId] = true
                            Toast.makeText(
                                context,
                                "Saved ${pair.second.name} to Downloads/Rift. Import it in ${system.defaultEmulator}'s driver manager",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(context, "Download failed. Check the connection and try again", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }
    }
}
