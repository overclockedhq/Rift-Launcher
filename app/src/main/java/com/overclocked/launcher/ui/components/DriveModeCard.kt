package com.overclocked.launcher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable as foundationCombinedClickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.HomeGlassBorder
import com.overclocked.launcher.ui.theme.homeGlassBackground
import androidx.compose.ui.focus.focusProperties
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
    // Fix round (Notes 12/22): the section card reports focus
    // like every other tile, so X opens its options panel.
    onFocusedItem: (FocusedHomeItem?) -> Unit = {},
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
    var pendingSize by remember { mutableStateOf<TileSize?>(null) }
    var resizeTouchGrabbed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(size, pendingSize) {
        val pending = pendingSize ?: return@LaunchedEffect
        if (size == pending) {
            pendingSize = null
        } else {
            kotlinx.coroutines.delay(450)
            pendingSize = null
        }
    }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val effectiveSize = dragSize ?: pendingSize ?: size
    // v0.1.8, item 13: buttons scale down with the tile — at the
    // smallest sizes the label hides and the buttons get tighter.
    // Bug 7 (Dec 20): thresholds re-derived for square-grid
    // rows (~77-86dp per row) — the old 56/64dp cutoffs were
    // tuned to the pre-grid row height and missed 1-row
    // tiles, which then rendered the full layout and clipped.
    val small = effectiveSize.heightDp < 120f
    // v0.1.11: the kicker hides at one row too — a 1-row card
    // holds padding + slim pills only, and the kicker would
    // clip them.
    val tiny = effectiveSize.heightDp <= 90f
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
                        isBlocked = { resizeTouchGrabbed },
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
                    onFocused = { onFocusedItem(FocusedHomeItem(widgetId = "drive-mode")) },
                    onFocusLost = { onFocusedItem(focusLostItem("drive-mode")) },
                    focusRequester = driveFocus,
                    onFocusChanged = { driveFocused = it },
                    editing = editing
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
                            if (it != size) pendingSize = it
                            onResize(it)
                        },
                        onTouchGrabChanged = { resizeTouchGrabbed = it },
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
                            .focusOutline(12.dp)
                            .clickable(onClick = onToggleCompact)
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
 *
 * Mockup conformance (Dec 19, 2026): the slim strip —
 * "Performance" eyebrow with the live status on the right,
 * then four equal mode tiles (Chill / Balanced / Sport /
 * Beast) in one tight row; the active tile glows accent.
 * D-pad left/right maps 1:1 across the four focusable
 * tiles. Cluster Tune is S/M only: a legacy Large
 * placement renders this same M-density strip (the picker
 * clamp migrates it down; until then the strip centers in
 * the taller frame with the status detail under it). The
 * mockup's status carries temp and draw inline; DriveModeUi
 * has no temp/watts source, so the status names the active
 * mode (or the honest ClusterTune state) only.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriveModeCardBody(
    ui: DriveModeUi,
    compact: Boolean,
    effectiveSize: TileSize,
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {},
    onFocusLost: () -> Unit = {},
    // Note 3: set only by the legacy section card so a pickup
    // can claim focus; the widget body leaves this null and
    // its frame owns focus in edit mode.
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    editing: Boolean = false
) {
    val accent = LocalAccentColor.current
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    val innerControlsReporter = LocalTileInnerControlsReporter.current
    val homeEditing = editing || LocalHomeEditing.current
    // Bug 7: square-grid row thresholds (see DriveModeCard).
    val small = effectiveSize.heightDp < 120f
    val tiny = effectiveSize.heightDp <= 90f
    val ready = ui.status is ClusterTune.Status.Ready
    val hasInnerButtons = ready || ui.showInstallAction || ui.showOpenAction
    val cardIsPrimary = !hasInnerButtons
    androidx.compose.runtime.SideEffect {
        if (focusRequester == null) {
            innerControlsReporter(hasInnerButtons && (ready || (ui.showInstallAction && ui.showOpenAction)))
        }
    }
    val cardRequester = focusRequester ?: if (cardIsPrimary) primaryFocusRequester else null
    val statusText = when {
        ui.applying -> "Applying…"
        ui.status is ClusterTune.Status.Ready ->
            ui.currentMode?.let { "${it.label} active" } ?: "Custom tuning"
        ui.status is ClusterTune.Status.NotInstalled -> "Not installed"
        ui.status is ClusterTune.Status.AccessPending -> "Waiting for approval"
        ui.status is ClusterTune.Status.AccessDenied -> "Access denied"
        else -> "Unavailable"
    }
    val attention = ui.note
        ?: if (!ready) {
            when (val s = ui.status) {
                ClusterTune.Status.NotInstalled ->
                    "Device not supported. ClusterTune is not installed. Install it to enable drive modes."
                ClusterTune.Status.AccessPending ->
                    "Waiting for ClusterTune approval. Answer its notification or dialog."
                ClusterTune.Status.AccessDenied ->
                    "ClusterTune access was denied. Re-allow this launcher in ClusterTune Settings → App access."
                is ClusterTune.Status.Unavailable ->
                    "ClusterTune can't tune this device right now" +
                        (s.reason?.let { ": $it" } ?: ".") +
                        if (!compact) " Open ClusterTune to check its setup." else ""
                is ClusterTune.Status.Ready -> null
            }
        } else if (!compact) {
            // Expanded (legacy card): the Ready detail line.
            "Ready" + ((ui.status as? ClusterTune.Status.Ready)?.executionMethod?.let { " · $it" } ?: "") +
                (ui.currentMode?.let { " · ${it.label} active" } ?: "")
        } else {
            null
        }
    if (com.overclocked.launcher.ui.theme.isGlassTheme()) {
        var driveFocused by remember { mutableStateOf(false) }
        val driveLiftPx = with(LocalDensity.current) { 2.dp.toPx() }
        val driveLifted = driveFocused && !homeEditing
        Box(
            Modifier
                .fillMaxWidth()
                .height(effectiveSize.heightDp.dp)
                .graphicsLayer { clip = false },
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = HomeGlassBorder,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (driveLifted) -driveLiftPx else 0f
                        clip = false
                    }
                    .focusProperties { canFocus = cardIsPrimary && !homeEditing }
                    .then(if (cardRequester != null) Modifier.focusRequester(cardRequester) else Modifier)
                    .onFocusChanged {
                        driveFocused = it.isFocused || it.hasFocus
                        if (cardIsPrimary) {
                            onFocusChanged(it.isFocused)
                            if (focusRequester == null) primaryFocusReporter(it.isFocused)
                        }
                        if (it.isFocused) onFocused()
                        if (!it.hasFocus) onFocusLost()
                    }
                    .then(Modifier.foundationCombinedClickable(onClick = {}, onLongClick = onLongPress)),
            ) {
                Box(Modifier.fillMaxSize().homeKitSurface()) {
                    GlassDriveModeControls(
                        ui = ui,
                        compact = compact || small,
                        ready = ready,
                        homeEditing = homeEditing,
                        focusRequester = focusRequester,
                        primaryFocusRequester = primaryFocusRequester,
                        primaryFocusReporter = primaryFocusReporter,
                        onFocused = onFocused,
                    )
                }
            }
            if (!homeEditing) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = if (driveLifted) -driveLiftPx else 0f
                            clip = false
                        }
                        .focusOutline(12.dp, focused = driveLifted),
                )
            }
        }
        return
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = HomeGlassBorder,
        shape = com.overclocked.launcher.ui.theme.ClusterTuneCardShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(effectiveSize.heightDp.dp)
            .clip(com.overclocked.launcher.ui.theme.ClusterTuneCardShape)
            .focusProperties { canFocus = cardIsPrimary && !homeEditing }
            .then(
                if (cardRequester != null) {
                    Modifier.focusRequester(cardRequester)
                } else Modifier
            )
            .onFocusChanged {
                if (cardIsPrimary) {
                    onFocusChanged(it.isFocused)
                    if (focusRequester == null) primaryFocusReporter(it.isFocused)
                } else {
                    onFocusChanged(it.hasFocus)
                }
                if (it.hasFocus) onFocused() else onFocusLost()
            }
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
    ) {
        Box(Modifier.fillMaxSize().homeGlassBackground()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = if (small) 8.dp else 13.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (!tiny) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PERFORMANCE",
                            style = mono(10f, 700, Color(0xFFB9B4C2), 0.2f),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            statusText,
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(if (small) 6.dp else 9.dp))
                }
                // Four equal mode tiles — only tappable when
                // ClusterTune is actually ready; on a device
                // without it they stay inert and the status
                // line explains why.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ClusterTune.DriveMode.entries.forEachIndexed { index, mode ->
                        val selected = mode == ui.currentMode
                        val tileShape = com.overclocked.launcher.ui.theme.ClusterTuneChipShape
                        val isPrimaryStop = ready && index == 0 && focusRequester == null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (small) 34.dp else 44.dp)
                                .then(
                                    if (selected) {
                                        Modifier.glow(accent.copy(alpha = 0.42f), 12.dp, tileShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(tileShape)
                                .background(
                                    if (selected) accent.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.07f),
                                    tileShape
                                )
                                .border(
                                    1.dp,
                                    if (selected) accent.copy(alpha = 0.65f)
                                    else Color.White.copy(alpha = 0.10f),
                                    tileShape
                                )
                                .focusProperties { canFocus = ready && !homeEditing }
                                .then(
                                    if (isPrimaryStop && primaryFocusRequester != null) {
                                        Modifier.focusRequester(primaryFocusRequester)
                                    } else Modifier
                                )
                                .onFocusChanged {
                                    if (isPrimaryStop) primaryFocusReporter(it.isFocused)
                                    if (it.isFocused) onFocused()
                                }
                                .clickable(enabled = ready && !homeEditing) {
                                    if (!ui.applying) ui.onApply(mode)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = sans(
                                    if (small) 12f else 13f, 700,
                                    if (selected) {
                                        androidx.compose.ui.graphics.lerp(accent, Color.White, 0.7f)
                                    } else {
                                        OverclockedColors.TextPrimary
                                    }
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
                if (attention != null) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        attention,
                        style = OverclockedTypography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                        color = OverclockedColors.TextMuted,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (ui.showInstallAction || ui.showOpenAction) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ui.showInstallAction) {
                            val isPrimaryAction = !ready && focusRequester == null
                            TextButton(
                                onClick = ui.onInstallClusterTune,
                                enabled = !homeEditing,
                                modifier = Modifier
                                    .focusProperties { canFocus = !homeEditing }
                                    .then(
                                        if (isPrimaryAction && primaryFocusRequester != null) {
                                            Modifier.focusRequester(primaryFocusRequester)
                                        } else Modifier
                                    )
                                    .onFocusChanged {
                                        if (isPrimaryAction) primaryFocusReporter(it.isFocused)
                                        if (it.isFocused) onFocused()
                                    }
                                    .focusOutline()
                            ) {
                                Text("Install ClusterTune", color = accent)
                            }
                        }
                        if (ui.showOpenAction) {
                            val isPrimaryAction = !ready && !ui.showInstallAction && focusRequester == null
                            TextButton(
                                onClick = ui.onOpenClusterTune,
                                enabled = !homeEditing,
                                modifier = Modifier
                                    .focusProperties { canFocus = !homeEditing }
                                    .then(
                                        if (isPrimaryAction && primaryFocusRequester != null) {
                                            Modifier.focusRequester(primaryFocusRequester)
                                        } else Modifier
                                    )
                                    .onFocusChanged {
                                        if (isPrimaryAction) primaryFocusReporter(it.isFocused)
                                        if (it.isFocused) onFocused()
                                    }
                                    .focusOutline()
                            ) {
                                Text("Open ClusterTune", color = accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassDriveModeControls(
    ui: DriveModeUi,
    compact: Boolean,
    ready: Boolean,
    homeEditing: Boolean,
    focusRequester: androidx.compose.ui.focus.FocusRequester?,
    primaryFocusRequester: androidx.compose.ui.focus.FocusRequester?,
    primaryFocusReporter: (Boolean) -> Unit,
    onFocused: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (!compact) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("CLUSTER TUNE", style = kitSans(13f, 600, HomeKit.MutedLabel), modifier = Modifier.weight(1f), maxLines = 1)
                Text(
                    ui.currentMode?.let { "${it.label} active" } ?: if (ready) "Custom tuning" else "Unavailable",
                    style = kitSans(14f, 600, if (ready) accent else HomeKit.Muted),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClusterTune.DriveMode.entries.forEachIndexed { index, mode ->
                val selected = mode == ui.currentMode
                val isPrimaryStop = ready && index == 0 && focusRequester == null
                var focused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 36.dp else 44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
                        .border(
                            1.5.dp,
                            if (selected) accent else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(999.dp),
                        )
                        .focusProperties { canFocus = ready && !homeEditing }
                        .then(
                            if (isPrimaryStop && primaryFocusRequester != null) {
                                Modifier.focusRequester(primaryFocusRequester)
                            } else Modifier
                        )
                        .onFocusChanged {
                            focused = it.isFocused
                            if (isPrimaryStop) primaryFocusReporter(it.isFocused)
                            if (it.isFocused) onFocused()
                        }
                        .focusOutline(999.dp, focused = focused)
                        .clickable(enabled = ready && !homeEditing) {
                            if (!ui.applying) ui.onApply(mode)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        mode.label,
                        style = sans(if (compact) 15f else 18f, 700, if (selected) Color.White else Color(0xFFD1CFD7)),
                        maxLines = 1,
                    )
                }
            }
        }
        if (!ready && (ui.showInstallAction || ui.showOpenAction)) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ui.showInstallAction) {
                    val isPrimaryAction = focusRequester == null
                    Text(
                        "Install ClusterTune",
                        style = sans(14f, 700, accent),
                        modifier = Modifier
                            .focusProperties { canFocus = !homeEditing }
                            .then(if (isPrimaryAction && primaryFocusRequester != null) Modifier.focusRequester(primaryFocusRequester) else Modifier)
                            .onFocusChanged {
                                if (isPrimaryAction) primaryFocusReporter(it.isFocused)
                                if (it.isFocused) onFocused()
                            }
                            .focusOutline()
                            .clickable(enabled = !homeEditing) { ui.onInstallClusterTune() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                if (ui.showOpenAction) {
                    val isPrimaryAction = !ui.showInstallAction && focusRequester == null
                    Text(
                        "Open ClusterTune",
                        style = sans(14f, 700, accent),
                        modifier = Modifier
                            .focusProperties { canFocus = !homeEditing }
                            .then(if (isPrimaryAction && primaryFocusRequester != null) Modifier.focusRequester(primaryFocusRequester) else Modifier)
                            .onFocusChanged {
                                if (isPrimaryAction) primaryFocusReporter(it.isFocused)
                                if (it.isFocused) onFocused()
                            }
                            .focusOutline()
                            .clickable(enabled = !homeEditing) { ui.onOpenClusterTune() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * The honest placeholder frame for a DRIVE_MODES widget
 * whose [DriveModeUi] has not arrived yet (fix round,
 * Dec 19, 2026): the old dispatch rendered nothing at
 * all — not even an edit frame — when the UI state was
 * null, so the tile vanished from the home. This renders
 * the strip's frame with inert tiles and the true state
 * until the real UI lands.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriveModePlaceholderCard(
    effectiveSize: TileSize,
    onLongPress: () -> Unit = {},
    onFocused: () -> Unit = {},
    editing: Boolean = false
) {
    // Bug 7: square-grid row thresholds (see DriveModeCard).
    val tiny = effectiveSize.heightDp <= 90f
    val primaryFocusRequester = LocalTilePrimaryFocusRequester.current
    val primaryFocusReporter = LocalTilePrimaryFocusReporter.current
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = HomeGlassBorder,
        shape = com.overclocked.launcher.ui.theme.ClusterTuneCardShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(effectiveSize.heightDp.dp)
            .clip(com.overclocked.launcher.ui.theme.ClusterTuneCardShape)
            .focusProperties { canFocus = !editing }
            .then(
                if (primaryFocusRequester != null) {
                    Modifier.focusRequester(primaryFocusRequester)
                } else Modifier
            )
            .onFocusChanged {
                primaryFocusReporter(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
    ) {
        Box(Modifier.fillMaxSize().homeGlassBackground()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (!tiny) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PERFORMANCE",
                            style = mono(10f, 700, Color(0xFFB9B4C2), 0.2f),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "ClusterTune unavailable",
                            style = sans(11.5f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ClusterTune.DriveMode.entries.forEach { mode ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(com.overclocked.launcher.ui.theme.ClusterTuneChipShape)
                                .background(Color.White.copy(alpha = 0.04f), com.overclocked.launcher.ui.theme.ClusterTuneChipShape)
                                .border(1.dp, Color.White.copy(alpha = 0.08f), com.overclocked.launcher.ui.theme.ClusterTuneChipShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = sans(13f, 700, OverclockedColors.TextMuted),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
