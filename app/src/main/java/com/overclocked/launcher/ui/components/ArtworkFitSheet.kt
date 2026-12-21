package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.overclocked.launcher.ui.components.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.ArtworkFitMode
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Per-tile artwork fit editor (v0.1.8, item 12b): Fill / Fit plus a
 * zoom slider, with a live preview of the tile's current art. Opened
 * from a game's long-press menu ("Artwork fit…"), a console's
 * settings, or the Artwork screen. The fit is per tile — changing one
 * tile never touches another.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtworkFitSheet(
    title: String,
    artPath: String?,
    currentFit: ArtworkFit,
    onSave: (ArtworkFit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val art = rememberArtworkBitmap(context, artPath)
    var draft by remember(currentFit) { mutableStateOf(currentFit) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // v0.3.0: glass sheet with an accent hairline, like the control center.
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        scrimColor = com.overclocked.launcher.ui.components.ModalVeil,
        sheetMaxWidth = 760.dp,
        modifier = Modifier.then(com.overclocked.launcher.ui.components.sheetEdge())
    ) {
        // v0.1.10, item 5/7B: the sheet scrolls — preview + fit +
        // zoom + buttons is taller than a landscape sheet, and the
        // old plain Column clipped the Save button with no way to
        // reach it.
        val firstFocus = remember { FocusRequester() }
        var sheetHasFocus by remember { mutableStateOf(false) }
        val sheetHasFocusState = rememberUpdatedState(sheetHasFocus)
        val sheetView = LocalView.current
        LaunchedEffect(Unit) {
            repeat(20) {
                if (sheetHasFocusState.value) return@LaunchedEffect
                runCatching {
                    if (sheetView.isInTouchMode) sheetView.requestFocusFromTouch()
                    firstFocus.requestFocus()
                }
                kotlinx.coroutines.delay(60L)
            }
        }
        Column(
            modifier = Modifier
                .onFocusChanged { sheetHasFocus = it.hasFocus }
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Kicker("Artwork fit")
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = OverclockedTypography.titleLarge, color = OverclockedColors.TextPrimary)
            Spacer(modifier = Modifier.height(12.dp))
            if (art != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OverclockedColors.CardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    ArtworkImage(bitmap = art, fit = draft, modifier = Modifier.fillMaxSize())
                }
            } else {
                Text(
                    "No artwork set for this tile yet. Pick, scrape, or browse for one first.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Kicker("Fit")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FitChip(
                    label = "Fill",
                    selected = draft.mode == ArtworkFitMode.FILL,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = { draft = draft.copy(mode = ArtworkFitMode.FILL) }
                )
                FitChip(
                    label = "Fit",
                    selected = draft.mode == ArtworkFitMode.FIT,
                    onClick = { draft = draft.copy(mode = ArtworkFitMode.FIT) }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Fill crops the picture to cover the tile; Fit shows the whole picture.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
            Kicker("Zoom: ${(draft.zoom * 100).toInt()}%")
            Spacer(modifier = Modifier.height(8.dp))
            Slider(
                value = draft.zoom,
                onValueChange = { draft = draft.copy(zoom = it) },
                valueRange = 1f..2.5f,
                steps = 14,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )
            Text(
                "Zoom in to show less of the picture, bigger.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSave(draft); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Save fit", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                }
                TextButton(onClick = { draft = ArtworkFit.DEFAULT }) {
                    Text("Reset", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FitChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .focusOutline()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent else Color(0xB324232B)
        ),
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = OverclockedTypography.labelMedium,
            color = if (selected) accent.readableOn() else OverclockedColors.TextPrimary
        )
    }
}
