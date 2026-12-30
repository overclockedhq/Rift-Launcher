package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.HOME_GRID_LEGACY_ROW_DP
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.boxQuantized
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.homeCellDp
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import kotlin.math.roundToInt

/**
 * The corner-drag resize handle (v0.1.4): the Cocoon-style freeform
 * resize for every home-screen tile. It replaces the old button-based
 * S / M / L size cycling everywhere.
 *
 * The handle sits on the tile's bottom-right corner while the home
 * screen is in edit mode (long-press a tile to enter it, as before).
 * Grab it and drag: the tile resizes freely and continuously — drag
 * right / down to grow, left / up to shrink — clamped to [minSize]
 * and [maxSize] for that tile type.
 *
 * v0.1.5: the drag SNAPPED to a grid live — width to twelfths of the
 * available width and height to 8dp steps — which made resizing feel
 * stepped and sticky.
 *
 * v0.1.11 (15-box grid): the drag SNAPPED TO WHOLE BOXES LIVE — a
 * box was 1/15 of the available width wide and 56dp tall. The tile
 * grew / shrank a whole box at a time as the finger crossed box
 * boundaries, so a stretched tile always landed on exact box
 * boundaries and never cut content off. (The unsnapped finger
 * position is still accumulated internally, so sub-box movement is
 * not lost — the tile just only changes size when the finger crosses
 * a boundary.) The only minimum is the grid floor
 * ([MIN_GRID_TILE_SIZE]: one box wide, one row tall) — there is no
 * content minimum, so a tile shrunk small enough that its text
 * clips is allowed; the user asked for that size and the tile must
 * not fight them. Callers pass their own [minSize]/[maxSize], but
 * they must never be above the grid floor — [effectiveMin] enforces
 * that here so a one-way-only minimum cannot sneak back in (item 13).
 *
 * Touch resize now tracks the finger continuously and snaps to
 * whole boxes only on release. Drag deltas are measured in the
 * parent tile's coordinates, not the handle's local coordinates.
 * The handle sits on the moving corner, so local deltas reversed
 * every time the tile grew or shrank and the size bounced between
 * neighboring boxes.
 *
 * - [size] is the tile's current size; [availableWidth] is the width
 *   the tile's fraction is measured against (home column, stats row,
 *   or pinned-row viewport), so a horizontal drag maps to a width
 *   fraction.
 * - [onResizeLive] fires on every drag step so the tile resizes under
 *   the finger; [onResizeEnd] fires once when the drag finishes (or
 *   is cancelled) — that is when the new size is persisted. The two
 *   are split so a drag does not hammer DataStore on every pixel.
 *   Live sizes follow the finger; the size passed to [onResizeEnd]
 *   is box-snapped.
 *
 * The handle's own drag wins over the tile body's move-drag: it is
 * the innermost pointer handler on the corner, so a drag starting on
 * it resizes, while a drag starting anywhere else on the picked-up
 * tile moves it.
 */
@Composable
fun ResizeHandle(
    size: TileSize,
    minSize: TileSize,
    maxSize: TileSize,
    availableWidth: Dp,
    onResizeLive: (TileSize) -> Unit,
    onResizeEnd: (TileSize) -> Unit,
    modifier: Modifier = Modifier,
    // R2 Bug 12 (Dec 20): true while the controller
    // resize mode holds the handle grabbed — the grip
    // wears the same grabbed treatment as a touch grab.
    grabbed: Boolean = false,
    onTouchGrabChanged: (Boolean) -> Unit = {}
) {
    val density = LocalDensity.current
    val accent = LocalAccentColor.current
    val latestSize by rememberUpdatedState(size)
    val latestLive by rememberUpdatedState(onResizeLive)
    val latestEnd by rememberUpdatedState(onResizeEnd)
    val latestAvailableWidth by rememberUpdatedState(availableWidth)
    val latestTouchGrabChanged by rememberUpdatedState(onTouchGrabChanged)
    // Parent-tile coordinates stay put while the corner handle
    // moves with the live size. A holder avoids recomposing on
    // every layout pass.
    val handleCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // R2 Bug 12: instant grab feedback — the grip lights
    // accent the moment a finger lands (or the controller
    // grabs), with no touch-slop dead zone before the
    // tile starts answering.
    var touchGrabbed by remember { mutableStateOf(false) }
    val isGrabbed = grabbed || touchGrabbed
    // The grid floor is the only minimum (v0.1.8, items 10 & 13):
    // a caller's min can never be larger than it.
    val effectiveMin = TileSize(
        widthFraction = minOf(minSize.widthFraction, MIN_GRID_TILE_SIZE.widthFraction),
        heightDp = minOf(minSize.heightDp, MIN_GRID_TILE_SIZE.heightDp)
    )
    val latestMin by rememberUpdatedState(effectiveMin)
    val latestMax by rememberUpdatedState(maxSize)

    // R2 Bug 12: 56dp hit target (was 36dp — finicky on
    // the Odin's touchscreen); the visible grip stays
    // 36dp anchored to the corner, the extra ring is
    // invisible grab area.
    Box(
        modifier = modifier
            .size(56.dp)
            .onGloballyPositioned { handleCoordinates[0] = it }
            .pointerInput(Unit) {
                // Square grid (Note 16): boxes are 1/HOME_GRID_COLUMNS
                // of the available width in BOTH axes — the row
                // height is the cell width ([homeCellDp]), so the
                // vertical drag is measured in rendered dp.
                // `rawWidthPx` / `rawHeightDp` are the unsnapped
                // finger size. Live updates follow that size;
                // `current` is box-snapped only when the drag ends.
                var rawWidthPx = 0f
                var rawHeightDp = 0f
                var current = latestSize.boxQuantized()
                fun minCols() = latestMin.spanCols()
                fun minRows() = latestMin.gridRows()
                fun maxCols() = latestMax.boxQuantized().spanCols().coerceAtLeast(minCols())
                fun maxRows() = latestMax.boxQuantized().gridRows().coerceAtLeast(minRows())
                fun resetRaw() {
                    val availPx = with(density) { latestAvailableWidth.toPx() }
                        .coerceAtLeast(1f)
                    val cellDp = homeCellDp(latestAvailableWidth.value)
                    rawWidthPx = latestSize.spanCols() * (availPx / HOME_GRID_COLUMNS)
                    rawHeightDp = latestSize.gridRows() * cellDp
                    current = latestSize.boxQuantized()
                }
                fun dragPoint(local: Offset): Offset {
                    val handle = handleCoordinates[0]
                    if (handle == null || !handle.isAttached) return local
                    val parent = handle.parentLayoutCoordinates
                    return if (parent != null && parent.isAttached) {
                        parent.localPositionOf(handle, local)
                    } else {
                        handle.localToRoot(local)
                    }
                }
                fun liveSize(availPx: Float, cellDp: Float): TileSize {
                    val loCols = minCols()
                    val hiCols = maxCols()
                    val loRows = minRows()
                    val hiRows = maxRows()
                    val widthFraction = (rawWidthPx / availPx).coerceIn(
                        loCols / HOME_GRID_COLUMNS.toFloat(),
                        hiCols / HOME_GRID_COLUMNS.toFloat()
                    )
                    val rows = (rawHeightDp / cellDp).coerceIn(
                        loRows.toFloat(),
                        hiRows.toFloat()
                    )
                    return TileSize(
                        widthFraction = widthFraction,
                        heightDp = rows * HOME_GRID_LEGACY_ROW_DP
                    )
                }
                fun snappedSize(cellPx: Float, cellDp: Float): TileSize =
                    tileSizeForCells(
                        spanCols = (rawWidthPx / cellPx).roundToInt()
                            .coerceIn(minCols(), maxCols()),
                        spanRows = (rawHeightDp / cellDp).roundToInt()
                            .coerceIn(minRows(), maxRows())
                    )
                resetRaw()
                // R2 Bug 12: no touch slop. detectDragGestures
                // waited out the slop before the first drag
                // event — the dead zone Chris felt as
                // finicky. This loop answers from the down
                // event itself: grab feedback fires
                // immediately and every move accumulates
                // from the down point.
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent(
                            androidx.compose.ui.input.pointer.PointerEventPass.Main
                        ).changes.firstOrNull { it.changedToDown() } ?: continue
                        resetRaw()
                        touchGrabbed = true
                        latestTouchGrabChanged(true)
                        down.consume()
                        val startPoint = dragPoint(down.position)
                        val startWidthPx = rawWidthPx
                        val startHeightDp = rawHeightDp
                        try {
                            var released = false
                            while (!released) {
                                val ev = awaitPointerEvent(
                                    androidx.compose.ui.input.pointer.PointerEventPass.Main
                                )
                                val change = ev.changes.firstOrNull { it.id == down.id }
                                    ?: ev.changes.firstOrNull()
                                if (change == null) {
                                    released = true
                                    break
                                }
                                if (change.changedToUp() || !change.pressed) {
                                    change.consume()
                                    released = true
                                    break
                                }
                                val point = dragPoint(change.position)
                                val dx = point.x - startPoint.x
                                val dyDp = with(density) { (point.y - startPoint.y).toDp().value }
                                if (dx != 0f || dyDp != 0f) {
                                    change.consume()
                                    val availPx = with(density) { latestAvailableWidth.toPx() }
                                        .coerceAtLeast(1f)
                                    val cellPx = availPx / HOME_GRID_COLUMNS
                                    val cellDp = homeCellDp(latestAvailableWidth.value)
                                    val loCols = minCols()
                                    val hiCols = maxCols()
                                    val loRows = minRows()
                                    val hiRows = maxRows()
                                    // Size is start size plus total finger
                                    // travel in the parent tile, so a
                                    // moving corner cannot feed back into
                                    // the next delta.
                                    rawWidthPx = (startWidthPx + dx)
                                        .coerceIn(loCols * cellPx, hiCols * cellPx)
                                    rawHeightDp = (startHeightDp + dyDp)
                                        .coerceIn(loRows * cellDp, hiRows * cellDp)
                                    current = liveSize(availPx, cellDp)
                                    latestLive(current)
                                }
                            }
                            val availPx = with(density) { latestAvailableWidth.toPx() }
                                .coerceAtLeast(1f)
                            val cellPx = availPx / HOME_GRID_COLUMNS
                            val cellDp = homeCellDp(latestAvailableWidth.value)
                            current = snappedSize(cellPx, cellDp)
                            latestLive(current)
                            latestEnd(current)
                        } finally {
                            touchGrabbed = false
                            latestTouchGrabChanged(false)
                        }
                    }
                }
            },
        contentAlignment = androidx.compose.ui.Alignment.BottomEnd
    ) {
        // The visible grip: 36dp corner pill, accent-lit
        // while grabbed (R2 Bug 12 instant feedback).
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, bottomEnd = 12.dp))
                .background(
                    if (isGrabbed) accent
                    else OverclockedColors.CardElevated.copy(alpha = 0.85f)
                )
        ) {
            // Classic resize grip: three short diagonal
            // lines, bottom-right. (DrawScope.size — the
            // outer `size` param is a TileSize and shadows
            // it, so the receiver is named explicitly.)
            Canvas(modifier = Modifier.size(36.dp)) {
                val line = if (isGrabbed) Color.White else accent
                val step = this.size.minDimension / 4f
                val end = Offset(this.size.width - 6.dp.toPx(), this.size.height - 6.dp.toPx())
                for (i in 0..2) {
                    val offset = step * i
                    drawLine(
                        color = line,
                        start = Offset(end.x - offset, end.y),
                        end = Offset(end.x, end.y - offset),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
