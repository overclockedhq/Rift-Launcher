package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline

/** "12.3 MB" / "380 KB". */
fun formatWallpaperSize(bytes: Long): String = when {
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes > 0 -> "${(bytes / 1000).coerceAtLeast(1)} KB"
    else -> ""
}

/**
 * 0.5.0: one stock wallpaper in the Home background dialog.
 *
 * - Not downloaded: the bundled still preview, label, size and a
 *   Download button (progress bar while it downloads). No check mark,
 *   no X.
 * - Downloaded: the live GIF, a small check mark badge on the tile, a
 *   "Set" button and a small X next to it that asks before deleting
 *   the local GIF.
 * Every control is a focus target, so the D-pad and the sticks reach
 * all of them.
 */
@Composable
fun StockWallpaperTile(
    wallpaper: StockWallpaper,
    downloaded: Boolean,
    /** 0..1 while downloading, null otherwise. */
    progress: Float?,
    isApplied: Boolean,
    isPreviewing: Boolean,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onSet: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    /** Shown downloaded file location, render tests only. */
    liveContent: (@Composable () -> Unit)? = null,
) {
    val accent = LocalAccentColor.current
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1C1B21))
                .then(
                    if (isApplied) Modifier.border(2.dp, Color.White, RoundedCornerShape(12.dp))
                    else if (isPreviewing) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp))
                    else Modifier
                )
                .then(tileModifier)
                .clickable(onClick = onPreview)
                .focusOutline()
        ) {
            if (downloaded && liveContent != null) liveContent()
            else StockWallpaperStill(wallpaper.id, Modifier.fillMaxSize())
            if (downloaded) {
                // Check mark badge: this wallpaper is on the device.
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(OverclockedColors.Ok),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", style = sans(11f, 800, Color.White))
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.15f),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(wallpaper.label, style = sans(12f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                Text(formatWallpaperSize(wallpaper.bytes), style = mono(10f, 500, OverclockedColors.TextMuted))
            }
            when {
                progress != null -> Text(
                    "${(progress * 100).toInt()}%",
                    style = mono(11f, 600, accent),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                !downloaded -> TileButton("Download", accent, filled = true, onClick = onDownload)
                else -> {
                    TileButton(if (isApplied) "In use" else "Set", accent, filled = !isApplied, onClick = onSet)
                    Spacer(Modifier.width(6.dp))
                    // Small X: delete the local GIF (asks first).
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onDelete)
                            .focusOutline(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", style = sans(12f, 800, OverclockedColors.TextMuted))
                    }
                }
            }
        }
    }
}

@Composable
private fun TileButton(label: String, accent: Color, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (filled) accent else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = sans(11.5f, 800, Color.White))
    }
}

/** 0.5.0: "Are you sure you want to delete this?" for a downloaded wallpaper. Controller-navigable. */
@Composable
fun DeleteWallpaperDialog(label: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(80)
        runCatching { cancelFocus.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1B21),
        title = { Text(label, style = riftTitle(16f, 800, OverclockedColors.TextPrimary)) },
        text = { Text("Are you sure you want to delete this?", style = sans(14f, 500, OverclockedColors.TextPrimary)) },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(cancelFocus).focusOutline()) {
                Text("Cancel", style = sans(14f, 700, OverclockedColors.TextMuted))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.focusOutline()) {
                Text("Delete", style = sans(14f, 800, OverclockedColors.Bad))
            }
        }
    )
}
