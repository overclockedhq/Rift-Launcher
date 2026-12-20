package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.ExperimentalFoundationApi
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.HomeGlassBorder
import com.overclocked.launcher.ui.theme.homeGlassBackground
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Everything the drive-mode card needs, hoisted in MainActivity so all
 * three home styles share one live ClusterTune state — the control is
 * identical on Showroom, Now Playing and Essential, and it never silently
 * vanishes: it always renders with an honest status.
 */
data class DriveModeUi(
    val status: ClusterTune.Status,
    val currentMode: ClusterTune.DriveMode?,
    val applying: Boolean,
    val note: String?,
    val showInstallAction: Boolean,
    val showOpenAction: Boolean,
    val onApply: (ClusterTune.DriveMode) -> Unit,
    val onOpenClusterTune: () -> Unit,
    val onInstallClusterTune: () -> Unit
)

/**
 * Shared performance card: the four-tier drive-mode ladder
 * (Chill → Large Underclock, Balanced → Medium Underclock,
 * Sport → Small Underclock, Beast → Stock).
 *
 * The card is always rendered — Ready, waiting for approval, denied,
 * not installed, or unavailable — so a transient failure can never make
 * the control disappear the way it did in v0.1.0 (where it only existed
 * on the Now Playing style). There is deliberately NO fan slider here:
 * fan speed cannot be controlled through ClusterTune (no public API),
 * so the launcher does not show one at all.
 *
 * v0.1.3 (item 6): the card is a home item like any other — long-press
 * it to enter on-home edit mode, where the minus badge removes it (with
 * confirmation; it comes back from the add-widgets picker) and it can be
 * shrunk to [compact] mode: just the four drive-mode options (Chill /
 * Balanced / Sport / Beast) with no status text, for the big rectangle
 * with unusable space Chris flagged.
 *
 * v0.1.8 (item 13): the tile shrinks all the way down to the
 * grid floor like every other tile — its height is now an exact
 * height, not a minimum, so a small dragged size actually makes it
 * small (content clips rather than forcing it taller). When it
 * shrinks, the four drive-mode buttons scale down with it: tighter
 * padding, smaller text, and the label hides at the smallest sizes —
 * still tappable. No tile is grow-only any more.
 *
 * v0.1.5: the tile is labeled "Performance ClusterTune" (not just
 * "Performance") in both modes, and it defaults to EXPANDED again so
 * the active mode and status always show. Long-press still shrinks it
 * to modes-only.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriveModeCard(
    ui: DriveModeUi,
    compact: Boolean = true,
    size: TileSize = TileSize(1f, 64f),
    editing: Boolean = false,
    onLongPress: () -> Unit = {},
    onRemove: () -> Unit = {},
    onToggleCompact: () -> Unit = {},
    // Move between the top (under the stats strip) and the bottom of
    // the home screen (v0.1.8, item 13): the card can live up top.
    onResize: (TileSize) -> Unit = {},
    // v0.1.11: whether this card is the picked-up tile (passed in
    // from the home screens — it was never passed before, so the
    // card had no drag state at all), and the drop callback that
    // clears the pickup after a drag.
    pickedUp: Boolean = false,
    onDrop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    // Note 3 (Dec 19): a press-and-hold pickup claims this
    // card's focus deterministically (bounded retry, logged),
    // matching the widget frames — the outline lands on the
    // grabbed card once, immediately. Only the legacy section
    // card claims; the DRIVE_MODES widget body leaves focus to
    // its frame (focusRequester stays null there).
    val driveFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var driveFocused by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pickedUp) {
        if (pickedUp) {
            repeat(10) { attempt ->
                if (driveFocused) return@LaunchedEffect
                val ok = runCatching { driveFocus.requestFocus() }.getOrNull()
                RiftEditFocus.log(
                    "drive claim try $attempt req=$ok focused=$driveFocused"
                )
                kotlinx.coroutines.delay(100)
            }
            if (!driveFocused) RiftEditFocus.log("drive claim FAILED")
        }
    }
    var dragSize by remember { mutableStateOf<TileSize?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val effectiveSize = dragSize ?: size
    // v0.1.8, item 13: buttons scale down with the tile — at the
    // smallest sizes the label hides and the buttons get tighter.
    val small = effectiveSize.heightDp < 64f
    // v0.1.11: the kicker hides at one row (56dp) too — a 1-row
    // (56dp) card holds padding + buttons only, and the kicker
    // would clip the buttons.
    val tiny = effectiveSize.heightDp <= 56f
    BoxWithConstraints(modifier = modifier) {
        val availableWidth = maxWidth
        val width = (effectiveSize.widthFraction * availableWidth.value).dp
            .coerceIn(0.dp, availableWidth)
        Column(modifier = Modifier.width(width)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = dragOffsetX
                        translationY = dragOffsetY
                        if (pickedUp) {
                            scaleX = 1.03f
                            scaleY = 1.03f
                        }
                    }
                    // v0.1.11: the card had NO free drag at all — its
                    // only "move" was the top/bottom toggle button.
                    // The unified long-press drag (TileDrag) is
                    // always installed now (see StatTile). Release
                    // past ±90dp toggles the top/bottom slot, like
                    // the hero and the Essential clock.
                    .homeTileDrag(
                        tileKey = "drive-mode",
                        pickedUp = pickedUp,
                        onPickUp = onLongPress,
                        onDrag = { dragAmount ->
                            dragOffsetX += dragAmount.x
                            dragOffsetY += dragAmount.y
                        },
                        onDragEnd = {
                            // v0.2.3, bug 43: no ±90dp top/bottom slot
                            // flip any more — a drag just follows the
                            // finger.
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            onDrop()
                        },
                        onDragCancel = {
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            onDrop()
                        }
                    )
            ) {
                DriveModeCardBody(
                    ui, compact, effectiveSize, onLongPress,
                    focusRequester = driveFocus,
                    onFocusChanged = { driveFocused = it }
                )
                if (editing) {
                    RemoveBadge(
                        onClick = onRemove,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                    ResizeHandle(
                        size = effectiveSize,
                        minSize = MIN_GRID_TILE_SIZE,
                        maxSize = TileSize(1f, 320f),
                        availableWidth = availableWidth,
                        onResizeLive = { dragSize = it },
                        onResizeEnd = {
                            dragSize = null
                            onResize(it)
                        },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
            }
            // Edit controls under the card: shrink / grow it, and
            // move it between the top and the bottom (v0.1.8, item 13).
            if (editing) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleCompact)
                            .focusOutline()
                    ) {
                        Text(
                            text = if (compact) "Expand: show status" else "Shrink: modes only",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = OverclockedTypography.labelSmall,
                            color = OverclockedColors.TextPrimary
                        )
                    }
                    // v0.2.3, bug 43: "Move to top/bottom" button removed.
                }
            }
        }
    }
}

/**
 * The ClusterTune drive-mode card itself (v0.3.1: split out so the same card is
 * the body of the free-placement DRIVE_MODES home widget and of the legacy
 * full-width section).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriveModeCardBody(
    ui: DriveModeUi,
    compact: Boolean,
    effectiveSize: TileSize,
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {},
    // Note 3: set only by the legacy section card so a pickup
    // can claim focus; the widget body leaves this null and
    // its frame owns focus in edit mode.
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    val accent = LocalAccentColor.current
    val small = effectiveSize.heightDp < 64f
    val tiny = effectiveSize.heightDp <= 56f
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = HomeGlassBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(effectiveSize.heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .onFocusChanged {
                onFocusChanged(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .focusOutline()
    ) {
        Box(Modifier.fillMaxSize().homeGlassBackground()) {
        if (compact) {
            // Just the four mode options under a small
            // label — nothing else, unless ClusterTune
            // needs attention: then one short status line
            // (and its action) so the card stays honest
            // instead of going silent.
            // Home refresh (Dec 19, 2026): tighter whitespace
            // at every size — Cluster Tune is S/M only now.
            Column(modifier = Modifier.padding(if (small) 6.dp else 8.dp)) {
                if (!tiny) {
                    WidgetTitle("Performance ClusterTune")
                    Spacer(modifier = Modifier.height(if (small) 3.dp else 5.dp))
                }
                // v0.3.0: the redesign's segmented track. The mode pills
                // are only tappable when ClusterTune is actually ready —
                // on a device without it they are dead buttons, so they
                // stay inert and the status line below explains why.
                SegTrack(Modifier.fillMaxWidth()) {
                    ClusterTune.DriveMode.entries.forEach { mode ->
                        SegPill(
                            mode.label,
                            mode == ui.currentMode,
                            onClick = { if (!ui.applying && ui.status is ClusterTune.Status.Ready) ui.onApply(mode) },
                            modifier = Modifier.weight(1f),
                            small = small
                        )
                    }
                }
                val attention = ui.note
                    ?: if (ui.status !is ClusterTune.Status.Ready) {
                        when (val s = ui.status) {
                            ClusterTune.Status.NotInstalled ->
                                "Device not supported — ClusterTune is not installed. Install it to enable drive modes."
                            ClusterTune.Status.AccessPending ->
                                "Waiting for ClusterTune approval. Answer its notification or dialog."
                            ClusterTune.Status.AccessDenied ->
                                "ClusterTune access was denied. Re-allow this launcher in ClusterTune Settings → App access."
                            is ClusterTune.Status.Unavailable ->
                                "ClusterTune can't tune this device right now" +
                                    (s.reason?.let { ": $it" } ?: ".")
                            is ClusterTune.Status.Ready -> null
                        }
                    } else null
                if (attention != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(attention, style = OverclockedTypography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = OverclockedColors.TextMuted, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (ui.showInstallAction || ui.showOpenAction) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.showInstallAction) {
                            TextButton(onClick = ui.onInstallClusterTune, modifier = Modifier.focusOutline()) {
                                Text("Install ClusterTune", color = accent)
                            }
                        }
                        if (ui.showOpenAction) {
                            TextButton(onClick = ui.onOpenClusterTune, modifier = Modifier.focusOutline()) {
                                Text("Open ClusterTune", color = accent)
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(10.dp)) {
                WidgetTitle("Performance ClusterTune")
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = when (val s = ui.status) {
                        ClusterTune.Status.NotInstalled ->
                            "Device not supported — ClusterTune is not installed. Install it to enable drive modes."
                        ClusterTune.Status.AccessPending ->
                            "Waiting for ClusterTune approval. Answer its notification or dialog."
                        ClusterTune.Status.AccessDenied ->
                            "ClusterTune access was denied. Re-allow this launcher in ClusterTune Settings → App access."
                        is ClusterTune.Status.Unavailable ->
                            "ClusterTune can't tune this device right now" +
                                (s.reason?.let { ": $it" } ?: ".") +
                                " Open ClusterTune to check its setup."
                        is ClusterTune.Status.Ready ->
                            "Ready" + (s.executionMethod?.let { " · $it" } ?: "") +
                                (ui.currentMode?.let { " · ${it.label} active" } ?: "")
                    },
                    // v0.3.4: sized for the bigger home widget text; two lines max.
                    style = OverclockedTypography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    color = OverclockedColors.TextMuted,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClusterTune.DriveMode.entries.forEach { mode ->
                        val selected = mode == ui.currentMode
                        Card(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !ui.applying && ui.status is ClusterTune.Status.Ready) { ui.onApply(mode) }
                                .focusOutline(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) accent else Color(0xB324232B)
                            ),
                            shape = RoundedCornerShape(999.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                        ) {
                            Text(
                                text = mode.label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                style = OverclockedTypography.labelMedium,
                                color = if (selected) accent.readableOn() else OverclockedColors.TextPrimary
                            )
                        }
                    }
                }

                ui.note?.let {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(it, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                }
                if (ui.showInstallAction || ui.showOpenAction) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.showInstallAction) {
                            TextButton(onClick = ui.onInstallClusterTune, modifier = Modifier.focusOutline()) {
                                Text("Install ClusterTune", color = accent)
                            }
                        }
                        if (ui.showOpenAction) {
                            TextButton(onClick = ui.onOpenClusterTune, modifier = Modifier.focusOutline()) {
                                Text("Open ClusterTune", color = accent)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
