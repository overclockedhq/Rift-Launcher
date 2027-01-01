@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.overclocked.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.controlcenter.sans
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Stat detail popups (v0.1.4): tapping a home-screen stat tile (tap,
 * not long-press — long-press stays for move/resize/remove) opens a
 * detail sheet in the same overlay style as the app drawer and the
 * console pop-ups: dimmed scrim, floating sheet, X to close, tap
 * outside to close.
 *
 * - Battery: live level + charging state, a low-power-mode switch,
 *   a simple drain graph from the levels the launcher recorded while
 *   it ran, and a button to the device's Battery settings.
 * - Storage: used / free totals with a usage bar, and a button to the
 *   device's Storage settings (which holds the per-category breakdown
 *   — Android does not hand that to a launcher without extra access).
 * - Games: every game from every linked console in one flat list,
 *   each tappable to launch immediately (one-tap launch).
 */

/** The sheet header: title + subtitle on the left, round X on the right. */
@Composable
private fun SheetHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = OverclockedTypography.titleLarge.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = OverclockedColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = OverclockedTypography.bodyMedium.copy(fontSize = 11.sp),
                color = OverclockedColors.TextMuted
            )
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(OverclockedColors.Card)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(19.dp))
                .focusOutline(19.dp)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Close",
                tint = OverclockedColors.TextPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun BatteryDetailSheet(
    samples: List<BatterySample>,
    onClose: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenBatterySaverSettings: () -> Unit,
    sessions: List<com.overclocked.launcher.data.FinishedPlaySession> = emptyList(),
    previewSettled: Boolean = false,
) {
    BatteryFullView(
        samples = samples,
        sessions = sessions,
        onClose = onClose,
        onOpenBatterySettings = onOpenBatterySettings,
        onOpenBatterySaverSettings = onOpenBatterySaverSettings,
        previewSettled = previewSettled,
    )
}

/**
 * One mounted storage volume (v0.1.5, item 14): internal storage, an
 * SD card, or an external SSD / other connected volume — only volumes
 * actually present are listed.
 */
// 0.5.6: shared with the home Storage widget (same package) —
// [removable] marks the SD card / external volume, [primary] the
// internal storage, so the widget can label and order its rows.
data class VolumeStats(
    val label: String,
    val total: Long,
    val free: Long,
    val used: Long,
    val removable: Boolean = false,
    val primary: Boolean = false
)

fun storageVolumes(context: Context): List<VolumeStats> {
    val manager = context.getSystemService(Context.STORAGE_SERVICE)
        as android.os.storage.StorageManager
    val volumes = runCatching {
        manager.storageVolumes
            .filter { it.state == android.os.Environment.MEDIA_MOUNTED }
            .mapNotNull { volume ->
                val dir = volume.directory ?: return@mapNotNull null
                val stat = android.os.StatFs(dir.path)
                val total = stat.totalBytes
                val free = stat.availableBytes
                VolumeStats(
                    label = runCatching { volume.getDescription(context) }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: if (volume.isPrimary) "Internal storage" else "External volume",
                    total = total,
                    free = free,
                    used = (total - free).coerceAtLeast(0L),
                    removable = volume.isRemovable,
                    primary = volume.isPrimary
                )
            }
    }.getOrNull().orEmpty()
    if (volumes.isNotEmpty()) return volumes
    // Fallback: the internal data partition, the same numbers the
    // old sheet showed.
    val (total, free, used) = storageStats()
    return listOf(VolumeStats("Internal storage", total, free, used, primary = true))
}

@Composable
fun StorageDetailSheet(
    onClose: () -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    // Switch between the volumes actually present (v0.1.5, item 14):
    // internal storage by default, then SD card / external SSD when
    // one is connected.
    val volumes = remember { storageVolumes(context) }
    var selectedIndex by remember { mutableStateOf(0) }
    val selected = volumes.getOrNull(selectedIndex) ?: volumes.firstOrNull()
    val total = selected?.total ?: 0L
    val free = selected?.free ?: 0L
    val used = selected?.used ?: 0L
    val usedFraction = if (total > 0) used.toFloat() / total.toFloat() else 0f

    OverlaySheet(
        onClose = onClose,
        header = {
            SheetHeader(
                title = "Storage",
                subtitle = selected?.let { "${formatGb(it.free)} free of ${formatGb(it.total)} · ${it.label}" }
                    ?: "No storage volume found",
                onClose = onClose
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Volume switcher — only shown when more than one volume
            // is actually present.
            if (volumes.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    volumes.forEachIndexed { index, volume ->
                        val isSelected = index == selectedIndex
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) accent else OverclockedColors.CardElevated
                            ),
                            modifier = Modifier.focusOutline().clickable { selectedIndex = index }
                        ) {
                            Text(
                                text = volume.label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = OverclockedTypography.labelMedium,
                                color = if (isSelected) accent.readableOn() else OverclockedColors.TextPrimary
                            )
                        }
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Used", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                        Text(formatGb(used), style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Free", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                        Text(formatGb(free), style = OverclockedTypography.bodyLarge, color = accent)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                        Text(formatGb(total), style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    // Usage bar: used vs free.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(OverclockedColors.CardElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(usedFraction.coerceIn(0f, 1f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(accent)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "${(usedFraction * 100).toInt()}% used",
                        style = OverclockedTypography.labelSmall,
                        color = OverclockedColors.TextMuted
                    )
                }
            }
            Text(
                "A breakdown by apps, photos, and files lives in Storage settings: Android does not hand that breakdown to a launcher without extra access.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Button(
                onClick = onOpenStorageSettings,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text(
                    "Open Storage settings",
                    style = OverclockedTypography.bodyLarge,
                    color = accent.readableOn()
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun GamesDetailSheet(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    onClose: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onChangeEmulator: (GameEntry) -> Unit,
    onPinGame: (GameEntry) -> Unit,
    onHideGame: (GameEntry) -> Unit,
    onOpenEmulatorInfo: (GameEntry) -> Unit,
    onOpenFileLocation: (GameEntry) -> Unit,
    onReportCompat: (GameEntry) -> Unit = {},
    gameArtwork: Map<String, String> = emptyMap(),
    onChangeGameArtwork: (GameEntry) -> Unit = {},
    onScrapeGameArtwork: (GameEntry) -> Unit = {},
    // Browse SteamGridDB and pick an image directly (v0.1.8, item 7).
    onBrowseGameArtwork: (GameEntry) -> Unit = {},
    // Per-tile artwork fit editor (v0.1.8, item 12b).
    onOpenGameArtworkFit: (GameEntry) -> Unit = {},
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    initialNav: LibraryNav = LibraryNav(),
    initialView: LibraryViewMode = LibraryViewMode.GRID,
    onViewChanged: (LibraryViewMode) -> Unit = {},
    onSaveGameArtworkFit: (GameEntry, com.overclocked.launcher.data.ArtworkFit) -> Unit = { _, _ -> },
    previewSettled: Boolean = false,
) {
    var menuGame by remember { mutableStateOf<GameEntry?>(null) }
    GamesLibraryScreen(
        games = games,
        playtime = playtime,
        emulatorLabelFor = emulatorLabelFor,
        gameArtwork = gameArtwork,
        gameHeroArtwork = gameHeroArtwork,
        initialNav = initialNav,
        initialView = initialView,
        onViewChanged = onViewChanged,
        onClose = onClose,
        onLaunchGame = onLaunchGame,
        onOpenOptions = { menuGame = it },
        previewSettled = previewSettled,
    )
    menuGame?.let { game ->
        val context = androidx.compose.ui.platform.LocalContext.current
        ConsoleGameOptionsPanel(
            game = game,
            emulatorLabel = emulatorLabelFor(game),
            boxArt = rememberArtworkBitmap(context, gameArtwork[game.id], 640),
            heroArt = rememberArtworkBitmap(context, gameHeroArtwork[game.id], 640),
            artworkFit = gameArtworkFit[game.id] ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
            playtime = playtime["game:${game.id}"] ?: playtime[game.id],
            onPlay = { menuGame = null; onLaunchGame(game) },
            onDetails = null,
            onPin = { menuGame = null; onPinGame(game) },
            onHide = { menuGame = null; onHideGame(game) },
            onReportCompat = { menuGame = null; onReportCompat(game) },
            onRemovePc = null,
            onChangeEmulator = { menuGame = null; onChangeEmulator(game) },
            onEmulatorInfo = { menuGame = null; onOpenEmulatorInfo(game) },
            onOpenFile = if (game.fileUri != null) {
                { menuGame = null; onOpenFileLocation(game) }
            } else null,
            onChangeArtwork = { menuGame = null; onChangeGameArtwork(game) },
            onScrapeArtwork = { menuGame = null; onScrapeGameArtwork(game) },
            onBrowseArtwork = { menuGame = null; onBrowseGameArtwork(game) },
            onArtworkFit = { menuGame = null; onOpenGameArtworkFit(game) },
            onSaveFit = { fit -> onSaveGameArtworkFit(game, fit) },
            onDismiss = { menuGame = null },
        )
    }
    return
    var unusedMenu by remember { mutableStateOf<GameEntry?>(null) }
    // One flat list: every game from every console together, A–Z.
    val allGames = games.sortedBy { it.title.lowercase() }
    // R2 Bug 15 (Dec 20): gaming-side menu language —
    // coral kicker + Rift title header, glass count chip,
    // Shelf Shift-era cover tiles (12dp corners, white
    // hairline, accent focus ring, title + console meta).
    // Grid layout unchanged. Entry focus lands on the
    // first game (verified claim); B closes through
    // MainActivity's BackHandler and the home group's
    // origin restore puts focus back on the widget.
    val accent = LocalAccentColor.current
    val firstCoverFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var firstCoverFocused by remember { mutableStateOf(false) }
    LaunchedEffect(allGames.size) {
        if (allGames.isEmpty()) return@LaunchedEffect
        for (attempt in 0 until 20) {
            if (firstCoverFocused) break
            runCatching { firstCoverFocus.requestFocus() }
            kotlinx.coroutines.delay(80)
        }
        RiftEditFocus.log("all-games entry claim landed=$firstCoverFocused")
    }

    OverlaySheet(
        onClose = onClose,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "LIBRARY",
                        style = com.overclocked.launcher.controlcenter.mono(10f, 800, accent, 0.22f),
                        maxLines = 1
                    )
                    Text(
                        "All games",
                        style = com.overclocked.launcher.controlcenter.riftTitle(24f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1
                    )
                    Text(
                        if (allGames.isEmpty()) "No games yet"
                        else "${allGames.size} games · every console",
                        style = sans(11.5f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
                if (allGames.isNotEmpty()) {
                    Row(
                        Modifier
                            .background(accent.copy(alpha = 0.17f), RoundedCornerShape(999.dp))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(Modifier.size(8.dp).background(accent, CircleShape))
                        Text(
                            "${allGames.size}",
                            style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1
                        )
                        Text(
                            "in library",
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) {
        if (allGames.isEmpty()) {
            Text(
                "No games yet. Link a ROM folder in the Game Library and they will show up here.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
        } else {
            // v0.4.0 (31): a selectable grid of box covers, the same size as the
            // covers in the games widget's scrolling row. A plays, long press
            // opens the game's options.
            val coverH = GAME_COVER_HEIGHT_DP.dp
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(coverH * 2f / 3f),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allGames.size, key = { allGames[it].id }) { i ->
                    val game = allGames[i]
                    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                    var tileFocused by remember(game.id) { mutableStateOf(false) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GameCoverArt(
                            game = game,
                            path = gameArtwork[game.id] ?: gameHeroArtwork[game.id],
                            modifier = Modifier
                                .height(coverH)
                                .aspectRatio(2f / 3f)
                                .clip(shape)
                                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f), shape)
                                .then(if (i == 0) Modifier.focusRequester(firstCoverFocus) else Modifier)
                                .combinedClickable(onClick = { onLaunchGame(game) }, onLongClick = { menuGame = game })
                                .onFocusChanged {
                                    tileFocused = it.isFocused
                                    if (i == 0 && it.isFocused) firstCoverFocused = true
                                }
                                .focusOutline(12.dp)
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            game.title,
                            style = sans(11.5f, 700, if (tileFocused) OverclockedColors.TextPrimary else OverclockedColors.TextMuted),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.width(coverH * 2f / 3f)
                        )
                        Text(
                            game.system.label.uppercase(),
                            style = com.overclocked.launcher.controlcenter.mono(8.5f, 700, if (tileFocused) accent else OverclockedColors.TextMuted, 0.1f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.width(coverH * 2f / 3f)
                        )
                    }
                }
            }
            ModalHints(
                hints = listOf(
                    ControllerHint("A", "Play", MenuSheetColors.Green),
                    ControllerHint("Hold A", "Options", androidx.compose.ui.graphics.Color(0xFFF2D38A)),
                    ControllerHint("B", "Back", OverclockedColors.Bad)
                )
            )
        }
    }

    // Long-press options menu for one game.
    menuGame?.let { game ->
        val context = androidx.compose.ui.platform.LocalContext.current
        ConsoleGameOptionsPanel(
            game = game,
            emulatorLabel = emulatorLabelFor(game),
            boxArt = rememberArtworkBitmap(context, gameArtwork[game.id], 640),
            heroArt = rememberArtworkBitmap(context, gameHeroArtwork[game.id], 640),
            artworkFit = gameArtworkFit[game.id] ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
            playtime = playtime["game:${game.id}"] ?: playtime[game.id],
            onPlay = { menuGame = null; onLaunchGame(game) },
            onDetails = null,
            onPin = { menuGame = null; onPinGame(game) },
            onHide = { menuGame = null; onHideGame(game) },
            onReportCompat = { menuGame = null; onReportCompat(game) },
            onRemovePc = null,
            onChangeEmulator = { menuGame = null; onChangeEmulator(game) },
            onEmulatorInfo = { menuGame = null; onOpenEmulatorInfo(game) },
            onOpenFile = if (game.fileUri != null) {
                { menuGame = null; onOpenFileLocation(game) }
            } else null,
            onChangeArtwork = { menuGame = null; onChangeGameArtwork(game) },
            onScrapeArtwork = { menuGame = null; onScrapeGameArtwork(game) },
            onBrowseArtwork = { menuGame = null; onBrowseGameArtwork(game) },
            onArtworkFit = { menuGame = null; onOpenGameArtworkFit(game) },
            onSaveFit = {},
            onDismiss = { menuGame = null },
        )
    }
}
