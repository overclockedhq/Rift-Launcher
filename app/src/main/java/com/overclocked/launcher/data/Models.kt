package com.overclocked.launcher.data

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** Languages the launcher ships with (v0.1.8): English only for
 * now — the setup wizard's language step lists what actually exists,
 * and the choice is stored so it applies when translations land. */
object AppLanguages {
    const val ENGLISH = "en"
    val ALL: List<Pair<String, String>> = listOf(ENGLISH to "English")
}

/**
 * Focus-outline style (v0.1.8, item 2): how the stick-focus indicator
 * draws around the focused item — a full outline, corner brackets
 * only, or a lighter partial (top + bottom edges only).
 */
enum class FocusOutlineStyle(val label: String) {
    FULL("Full outline"),
    CORNERS("Corners only"),
    PARTIAL("Partial"),
    // Dec 16 settings redo (approved mockup): a single bar under the
    // focused item. PARTIAL (top + bottom edges) stays for anyone who
    // already picked it; the settings pills offer all four.
    UNDERLINE("Underline")
}

/**
 * How one artwork image fits its tile (v0.1.8, item 12b): FILL crops
 * the picture to cover the tile; FIT shows the whole picture
 * letterboxed; [zoom] scales the picture bigger (1.0 = as fitted).
 */
@Serializable
enum class ArtworkFitMode { FILL, FIT }

@Serializable
data class ArtworkFit(
    val mode: ArtworkFitMode = ArtworkFitMode.FILL,
    val zoom: Float = 1f
) {
    companion object {
        val DEFAULT = ArtworkFit()
    }
}

/**
 * The smallest grid size any tile can shrink to (v0.1.8, items 10 &
 * 13): one grid box wide and one grid row tall. This is the ONLY
 * floor — no tile enforces a content-based minimum any more, so a
 * tile shrunk past its text just clips it instead of fighting the
 * drag.
 *
 * 0.5.9 system PR (Chris, Dec 19, 2026 — Note 16, 12 columns
 * LOCKED): the home placement grid is [HOME_GRID_COLUMNS] columns
 * of TRUE SQUARE cells. The cell size is derived from the screen:
 * cell = available width / 12 ([homeCellDp]), and a row is exactly
 * one cell tall ([homeGridRowDp]), so a 4x4 tile is a real square
 * and the smallest tile is a square too. This replaces the v0.2.0
 * 6-column grid whose 96dp rows made every cell a wide rectangle
 * (even a "4x4" rendered as a big rectangle, and nothing could be
 * a true square).
 *
 * Storage encoding (unchanged shape, new meaning):
 * [TileSize.widthFraction] is spanCols / 12 and [TileSize.heightDp]
 * is spanRows x [HOME_GRID_LEGACY_ROW_DP] — an abstract row unit,
 * NOT rendered dp. Render code must convert through the live cell
 * size: rendered height = [TileSize.gridRows] x cellDp
 * ([TileSize.renderedHeightDp] / [TileSize.effectiveForCell]).
 * The one-time [com.overclocked.launcher.data.LauncherRepository.migrateSquareGrid]
 * maps stored 6-column layouts onto the square grid.
 *
 * Every home tile (widgets, pinned apps, stats) lives on whole
 * boxes only ([gridCol], [gridRow] on [PinnedItem] / [HomeWidget]):
 * a tile's edges always align to box boundaries, there are no
 * in-between positions and no overlapping ever. Resizing snaps to
 * whole boxes too ([ResizableTile]), so a stretched tile always
 * lands on exact box boundaries and never cuts content off. A
 * dropped tile always snaps to a cell, so the layout stays even —
 * but ANY cell is a valid drop target, including empty ones, and
 * nothing ever packs or compacts tiles into gaps: an empty cell
 * just stays empty.
 * [TileSize.spanCols] / [TileSize.gridRows] are a tile's footprint
 * on that grid, and [TileSize.boxQuantized] snaps a size to whole
 * boxes (sizes are quantized at every write plus the one-time
 * migrations, so placement math can read spans directly).
 * A stored coordinate of -1 means "never placed" (pre-0.1.10 data) —
 * renderers derive it from the old [PinnedItem.position] /
 * [HomeWidget.position] order, and the one-time
 * [com.overclocked.launcher.data.LauncherRepository.migrateFreePlacement]
 * persists it.
 */
val MIN_GRID_TILE_SIZE = TileSize(1f / 12f, 96f)
const val HOME_GRID_COLUMNS = 12

/** The pre-0.5.9 grid: 6 columns, 96dp rows. Kept for the
 * square-grid migration's source math and the legacy migrations. */
const val HOME_GRID_LEGACY_COLUMNS = 6
const val HOME_GRID_LEGACY_ROW_DP = 96f

/** Home content top padding (Note 6, Dec 19): trimmed from 48dp
 * so the first row rests higher — in the pinned top bar's scrim
 * fade, the position Chris picked from his scrolled-up
 * screenshot — gaining vertical room in scroll and page modes
 * alike. On-device proof: top-row focus ring and greeting text
 * must stay clear of each other. */
// Dec 20 retest (Bug 12): the raised top limit. Content rests
// close under the greeting/status zone with a small clean gap
// (Chris's target shot), permanently — the old 40dp left Pages
// mode a row short. Every mode uses this top limit.
// R2 Bug 7 (Dec 20): 14dp overshot — the top row's card edge
// and focus ring rode over the greeting subline and the
// status pill (Chris's 12:59 PM shot vs his 11:41 AM target,
// where the card rests just below the header with a small
// clean gap). 26dp restores that gap; the fixed-height
// metrics derive the cell from the remaining height, so the
// 12×6 still fits by construction.
const val HOME_TOP_PADDING_DP = 26f

/** Fixed-height home pages hold this many square rows (12×6 lock). */
const val HOME_GRID_ROWS = 6

/** The square cell size for [availableWidthDp] of grid width. */
fun homeCellDp(availableWidthDp: Float): Float =
    (availableWidthDp / HOME_GRID_COLUMNS).coerceAtLeast(1f)

/** Row height on the square grid: exactly one cell. */
fun homeGridRowDp(availableWidthDp: Float): Float = homeCellDp(availableWidthDp)

/** A [TileSize] spanning [spanCols] x [spanRows] square cells. */
fun tileSizeForCells(spanCols: Int, spanRows: Int): TileSize =
    TileSize(
        widthFraction = spanCols.coerceIn(1, HOME_GRID_COLUMNS) / HOME_GRID_COLUMNS.toFloat(),
        heightDp = spanRows.coerceAtLeast(1) * HOME_GRID_LEGACY_ROW_DP
    )

/** How many grid boxes this tile's width spans (min 1, max 12). */
fun TileSize.spanCols(): Int =
    (widthFraction * HOME_GRID_COLUMNS).roundToInt().coerceIn(1, HOME_GRID_COLUMNS)

/** How many grid rows this tile's height spans (min 1). */
fun TileSize.gridRows(): Int =
    (heightDp / HOME_GRID_LEGACY_ROW_DP).roundToInt().coerceAtLeast(1)

/** This tile's rendered height in dp on a grid whose square cell
 * is [cellDp] dp: rows x cell, so the tile is a true rectangle of
 * square cells. */
fun TileSize.renderedHeightDp(cellDp: Float): Float = gridRows() * cellDp

/**
 * This size with its height expressed in rendered dp for a grid
 * whose square cell is [cellDp] dp. Widget content receives this
 * so its height thresholds and .height() calls measure the real
 * on-screen tile, while storage keeps the row encoding.
 */
fun TileSize.effectiveForCell(cellDp: Float): TileSize =
    TileSize(widthFraction = widthFraction, heightDp = renderedHeightDp(cellDp))

/**
 * This size snapped to whole boxes: width to the nearest box
 * count, height to the nearest whole row (in the row encoding).
 * Idempotent, so it is safe to apply at every write (resize, add,
 * migration) as well as at read.
 */
fun TileSize.boxQuantized(): TileSize =
    tileSizeForCells(spanCols(), gridRows())

/**
 * One tile's cell rectangle on the home grid, the unit the
 * square-grid migration maps and de-collides. A col/row of -1
 * means "never placed" and passes through untouched.
 */
data class SquareGridRect(
    val key: String,
    val page: Int,
    val col: Int,
    val row: Int,
    val spanCols: Int,
    val spanRows: Int
)

/**
 * Map one stored 6-column / 96dp-row rectangle onto the 12-column
 * square grid whose cell is [cellDp] dp (Note 16 migration spec):
 * columns scale x2 exactly (12 = 2 x 6); rows scale by
 * 96 / cellDp through the tile's EDGES — the top and bottom
 * edges scale and round independently, and the span is their
 * difference — so tiles that tiled edge-to-edge on the old grid
 * stay edge-to-edge instead of gaining rounding gaps or
 * overlaps. Minimum sizes are enforced (at least 1x1) and the
 * column is clamped so the tile fits the page.
 */
fun migrateRectToSquareGrid(rect: SquareGridRect, cellDp: Float): SquareGridRect {
    val cell = cellDp.coerceAtLeast(1f)
    val rowScale = HOME_GRID_LEGACY_ROW_DP / cell
    val newSpanCols = (rect.spanCols.coerceAtLeast(1) * 2).coerceIn(1, HOME_GRID_COLUMNS)
    val oldRow = rect.row.coerceAtLeast(0)
    val oldSpanRows = rect.spanRows.coerceAtLeast(1)
    val newRow = if (rect.row < 0) rect.row
        else (oldRow * rowScale).roundToInt().coerceAtLeast(0)
    val newBottom = ((oldRow + oldSpanRows) * rowScale).roundToInt()
    val newSpanRows = if (rect.row < 0) {
        (oldSpanRows * rowScale).roundToInt().coerceAtLeast(1)
    } else {
        (newBottom - newRow).coerceAtLeast(1)
    }
    val newCol = if (rect.col < 0) rect.col
        else clampGridCol(rect.col * 2, newSpanCols)
    return rect.copy(col = newCol, row = newRow, spanCols = newSpanCols, spanRows = newSpanRows)
}

/**
 * Map a stored 6-column-era [TileSize] onto the square grid: the
 * old span is read against the legacy 6 columns / 96dp rows, then
 * scaled exactly like [migrateRectToSquareGrid].
 */
fun TileSize.migratedToSquareGrid(cellDp: Float): TileSize {
    val oldSpanCols = (widthFraction * HOME_GRID_LEGACY_COLUMNS).roundToInt()
        .coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
    val oldSpanRows = (heightDp / HOME_GRID_LEGACY_ROW_DP).roundToInt().coerceAtLeast(1)
    val mapped = migrateRectToSquareGrid(
        SquareGridRect(key = "", page = 0, col = 0, row = 0, spanCols = oldSpanCols, spanRows = oldSpanRows),
        cellDp
    )
    return tileSizeForCells(mapped.spanCols, mapped.spanRows)
}

/**
 * How many square cells tall this tile is, for a size whose
 * heightDp is the RENDERED height (see [effectiveForCell]).
 * Widget content receives rendered sizes, so [gridRows] there
 * would count legacy 96dp rows; size classes inside content
 * must count cells through this instead.
 */
fun TileSize.cellRows(cellDp: Float): Int =
    if (cellDp > 0f) (heightDp / cellDp).roundToInt().coerceAtLeast(1) else gridRows()

/**
 * The S/M/L placement presets, re-derived for the square grid
 * (Dec 20, 2026 rebase): each preset is the pre-0.5.9 physical
 * footprint mapped through the same edge scaling the migration
 * applies to stored tiles, so a newly placed Large is the same
 * physical size as a migrated Large on any screen width. Wide
 * old footprints were 2x2 / 4x2 / 4x3 (6-col x 96dp rows); stat
 * were 1x1 / 2x1 / 2x2. Square presets are true squares.
 */
fun widePresetSize(index: Int, cellDp: Float): TileSize = when (index) {
    0 -> TileSize(2f / 6f, 192f).migratedToSquareGrid(cellDp)
    2 -> TileSize(4f / 6f, 288f).migratedToSquareGrid(cellDp)
    else -> TileSize(4f / 6f, 192f).migratedToSquareGrid(cellDp)
}

fun statPresetSize(index: Int, cellDp: Float): TileSize = when (index) {
    0 -> TileSize(1f / 6f, 96f).migratedToSquareGrid(cellDp)
    2 -> TileSize(2f / 6f, 192f).migratedToSquareGrid(cellDp)
    else -> TileSize(2f / 6f, 96f).migratedToSquareGrid(cellDp)
}

fun squarePresetSize(index: Int): TileSize = when (index) {
    0 -> tileSizeForCells(2, 2)
    2 -> tileSizeForCells(6, 6)
    else -> tileSizeForCells(4, 4)
}

/**
 * Resolve overlaps after the square-grid mapping, in reading
 * order (page, then row, then column, stable for ties): a tile
 * keeps its mapped cell when its footprint is free there, and
 * otherwise pushes DOWN in its own column to the first free slot.
 * Overflow simply extends the page's rows (scroll grows / pages
 * keep every tile reachable through the row-capacity sanitize).
 * Unplaced rects (col or row -1) pass through and occupy nothing.
 */
fun resolveSquareGridCollisions(rects: List<SquareGridRect>): List<SquareGridRect> {
    val occupiedByPage = mutableMapOf<Int, MutableSet<Pair<Int, Int>>>()
    fun footprintFree(page: Int, col: Int, row: Int, spanCols: Int, spanRows: Int): Boolean {
        if (col < 0 || row < 0 || col + spanCols > HOME_GRID_COLUMNS) return false
        val occupied = occupiedByPage[page] ?: return true
        for (c in col until col + spanCols) {
            for (r in row until row + spanRows) {
                if ((c to r) in occupied) return false
            }
        }
        return true
    }
    fun occupy(page: Int, col: Int, row: Int, spanCols: Int, spanRows: Int) {
        val occupied = occupiedByPage.getOrPut(page) { mutableSetOf() }
        for (c in col until col + spanCols) {
            for (r in row until row + spanRows) occupied += (c to r)
        }
    }
    val ordered = rects.withIndex()
        .sortedWith(compareBy({ it.value.page }, { it.value.row }, { it.value.col }, { it.index }))
    val resolved = HashMap<Int, SquareGridRect>()
    for ((index, rect) in ordered) {
        if (rect.col < 0 || rect.row < 0) {
            resolved[index] = rect
            continue
        }
        val spanCols = rect.spanCols.coerceIn(1, HOME_GRID_COLUMNS)
        val spanRows = rect.spanRows.coerceAtLeast(1)
        val col = clampGridCol(rect.col, spanCols)
        var row = rect.row.coerceAtLeast(0)
        while (!footprintFree(rect.page, col, row, spanCols, spanRows)) row++
        occupy(rect.page, col, row, spanCols, spanRows)
        resolved[index] = rect.copy(col = col, row = row, spanCols = spanCols, spanRows = spanRows)
    }
    return rects.indices.map { resolved.getValue(it) }
}

/** Clamp a grid column so a tile of [spanCols] columns fits on the grid. */
fun clampGridCol(col: Int, spanCols: Int): Int =
    col.coerceIn(0, (HOME_GRID_COLUMNS - spanCols).coerceAtLeast(0))

/**
 * How many whole grid rows fit on one fixed-height home page
 * (Pages / Scroll right): screen height minus the home column's
 * real chrome — [HOME_TOP_PADDING_DP] top padding, the stats
 * strip zone (88dp incl. its gaps) when visible, the drive-mode
 * card zone (96dp) when visible, the 16dp spacer above the
 * widgets flow, 20dp bottom padding and the floating dock
 * clearance — divided by the square cell ([cellDp], one row).
 * Placement in the fixed modes is bounded by this: a tile may
 * never be pushed below it, because the page cannot scroll down
 * to reveal it. The add-widget preview uses the same numbers,
 * scaled, so what fits in the preview is exactly what fits on
 * the page.
 */
fun homePageRowCapacity(
    screenHeightDp: Float,
    statsStripVisible: Boolean,
    driveModeVisible: Boolean,
    bottomClearanceDp: Float,
    cellDp: Float
): Int {
    val chrome = HOME_TOP_PADDING_DP +
        (if (statsStripVisible) 88f else 0f) +
        (if (driveModeVisible) 96f else 0f) +
        8f + 20f + bottomClearanceDp
    return ((screenHeightDp - chrome) / cellDp.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
}

/**
 * The real home grid geometry, in the launcher's current layout dp
 * (the scaled-density dp the home column is actually measured in —
 * NOT LocalConfiguration screen dp, which uses the system density
 * and made the add-widget preview think the page was smaller than
 * the real home whenever the UI scale was not 100%).
 *
 * The home screen and the add-widget placement preview both read
 * this: same columns, same square cell (row height = cell width),
 * same widgets-top offset, same row capacity. The preview may
 * scale the rendering to fit its pane, but it never recomputes
 * the grid from pane bounds.
 */
data class HomeGridMetrics(
    val viewportWidthDp: Float,
    val viewportHeightDp: Float,
    val cellWidthDp: Float,
    val rowHeightDp: Float,
    val widgetsTopDp: Float,
    val bottomReserveDp: Float,
    val rowCapacity: Int,
    val topPaddingDp: Float = HOME_TOP_PADDING_DP,
    val horizontalPaddingDp: Float = 40f,
    val stripHeightDp: Float = 0f,
    val driveHeightDp: Float = 0f,
    val driveAtTop: Boolean = false,
    val arrangementGapDp: Float = 8f
)

fun homeGridMetrics(
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    statsStripVisible: Boolean,
    statSizes: Map<String, TileSize> = emptyMap(),
    hiddenStats: Set<String> = emptySet(),
    statOrder: List<String> = listOf("storage", "games"),
    driveModeVisible: Boolean,
    driveModeAtTop: Boolean = false,
    driveModeSize: TileSize = TileSize(1f, 64f),
    bottomClearanceDp: Float,
    dockHidden: Boolean = false,
    // Dec 20 retest (Bug 12): fixed-height modes (Pages / Scroll
    // right) must fit the full 12×6. The width-derived square
    // cell is a few dp too tall for six rows once the top chrome
    // and dock reserve are paid, so the cell derives from BOTH
    // constraints and the grid centers horizontally — squares
    // stay square, all six rows fit by construction.
    fixedHeight: Boolean = false
): HomeGridMetrics {
    val gap = 8f + if (dockHidden) 8f else 0f
    val visibleStats = if (statsStripVisible) statOrder.filter { it !in hiddenStats } else emptyList()
    val stripHeight = visibleStats.maxOfOrNull {
        (statSizes[it] ?: TileSize(0.31f, 110f)).heightDp
    } ?: 0f
    val driveHeight = if (driveModeVisible) driveModeSize.heightDp else 0f
    val driveTop = driveModeVisible && driveModeAtTop
    val driveBottom = driveModeVisible && !driveModeAtTop

    // Mirror UnifiedHomeScreen's column exactly: HOME_TOP_PADDING_DP
    // top padding, arrangement gaps between children, the stats
    // strip, the drive-mode card (top or bottom), and the 16dp
    // spacer above the widgets flow.
    val preceding = mutableListOf<Float>()
    if (stripHeight > 0f) {
        preceding += stripHeight
        if (driveTop) preceding += 16f
    }
    if (driveTop) {
        preceding += 16f
        preceding += driveHeight
    }
    // Bug 12: the spacer above the widgets flow is 8dp (was 16) —
    // part of raising the top limit so six rows fit.
    preceding += 8f
    val widgetsTop = HOME_TOP_PADDING_DP + preceding.sum() + gap * preceding.size

    // Tiles must end above the floating dock (bottomClearance is
    // dock height + 10dp offset + 24dp gap, so the dock top sits
    // bottomClearance - 24 above the bottom edge), and above the
    // drive-mode card when it lives under the widgets flow. In
    // fixed-height modes the reserve is the full clearance, so
    // the sixth row ends at the clearance line instead of
    // tucking behind the dock pill.
    val dockReserve = if (fixedHeight) {
        bottomClearanceDp.coerceAtLeast(20f)
    } else {
        (bottomClearanceDp - 24f).coerceAtLeast(20f)
    }
    val driveBottomZone = if (driveBottom) 16f + driveHeight + gap * 2f else 0f
    val bottomReserve = dockReserve + driveBottomZone

    // Square cells (Note 16): the row height IS the cell width,
    // derived from the viewport width the grid actually gets
    // (viewport minus the column's 20dp side padding each side).
    // Fixed-height modes (Bug 12) take the smaller of the width
    // cell and the height cell that fits HOME_GRID_ROWS rows in
    // the available height, so 12×6 fits by construction; the
    // grid centers horizontally in the reclaimed margin.
    val widthCellDp = homeCellDp((viewportWidthDp - 40f).coerceAtLeast(0f))
    val availableHeightDp = (viewportHeightDp - widgetsTop - bottomReserve).coerceAtLeast(0f)
    val cellDp = if (fixedHeight) {
        minOf(widthCellDp, availableHeightDp / HOME_GRID_ROWS).coerceAtLeast(1f)
    } else {
        widthCellDp
    }
    val rowCapacity = (availableHeightDp / cellDp).toInt().coerceAtLeast(1)
    return HomeGridMetrics(
        viewportWidthDp = viewportWidthDp,
        viewportHeightDp = viewportHeightDp,
        cellWidthDp = cellDp,
        rowHeightDp = cellDp,
        widgetsTopDp = widgetsTop,
        bottomReserveDp = bottomReserve,
        rowCapacity = rowCapacity,
        stripHeightDp = stripHeight,
        driveHeightDp = driveHeight,
        driveAtTop = driveTop,
        arrangementGapDp = gap
    )
}
/**
 * Home styles (v0.1.0–v0.1.11) — RETIRED in v0.1.12. The three styles
 * are no longer a setting: their signature elements live on as
 * addable widgets on the one unified home (JUMP_BACK_IN for
 * Showroom, HERO for Now Playing, CLOCK + pinned
 * tiles for Essential). The enum is kept only so a stored value
 * still decodes — the one-time
 * [com.overclocked.launcher.data.LauncherRepository.migrateHomeStylesToWidgets]
 * reads it and pre-places the matching widgets. Nothing in the UI
 * offers a style choice any more.
 */
enum class HomeStyle(val label: String, val description: String) {
    SHOWROOM("Showroom", "Jump back in, front and center"),
    NOW_PLAYING("Now Playing", "Big hero game, your widgets, performance"),
    ESSENTIAL("Essential", "Clock, battery, four big tiles")
}

/**
 * Bottom dock size. Standard is the default (v0.1.2) — a slim floating
 * bar with labels. Compact is slimmer still (no labels); Large grows the
 * bar for users who want a bigger touch target.
 */
enum class DockSize(val label: String, val barHeight: Dp, val iconSize: Dp, val showLabels: Boolean) {
    COMPACT("Compact", 44.dp, 20.dp, false),
    STANDARD("Standard", 60.dp, 24.dp, true),
    LARGE("Large", 76.dp, 28.dp, true)
}

/** Bottom dock horizontal position — thumb-side placement. Default centered. */
enum class DockPosition(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

/**
 * Bottom dock auto-hide (v0.1.5): when set, the dock hides after that
 * long with no interaction and comes back on the next touch or tab
 * change. OFF (0) keeps the dock always visible (the default).
 */
enum class DockAutoHide(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SECONDS_15(15, "15 seconds"),
    SECONDS_30(30, "30 seconds"),
    SECONDS_45(45, "45 seconds"),
    MINUTE_60(60, "1 minute")
}

/**
 * How the battery shows in the status bar (v0.2.0, item 8): just the
 * percentage, the icon plus the percentage (the default), just the
 * icon with no number, or the percentage drawn inside the icon.
 */
enum class BatteryDisplayMode(val label: String) {
    PERCENT_ONLY("Percentage only"),
    ICON_AND_PERCENT("Icon + percentage"),
    ICON_ONLY("Icon only"),
    INSIDE_PERCENT("Percentage inside")
}

/**
 * App drawer layout (v0.1.3): List is the original rows (icon, label,
 * package, PIN); Grid is square tiles like the Games tab; Compact is
 * denser list rows (smaller icon, label only) for fitting more apps on
 * a landscape screen.
 */
enum class DrawerLayout(val label: String) {
    LIST("List"),
    GRID("Grid"),
    COMPACT("Compact")
}

/**
 * Where a console tile's label sits in the Games tab (v0.1.9,
 * item 5): underneath the tile box (the default — the name no longer
 * hovers centred over the middle of the box), or in a corner of the
 * box. One setting for all console tiles, chosen in Settings.
 */
enum class ConsoleLabelPosition(val label: String) {
    UNDERNEATH("Underneath the box"),
    CORNER("In a corner of the box")
}

/**
 * Controller style (v0.1.3, item 16): which controller the user is
 * holding. The physical buttons are the same Android keycodes either
 * way — only the NAMES change, so every button prompt in the launcher
 * (add-widgets, tab cycling) uses this layout's naming:
 *
 * - Xbox 360: A bottom, B right, X left, Y top; LB / RB bumpers.
 * - PlayStation: Cross bottom, Circle right, Square left, Triangle top;
 *   L1 / R1 bumpers.
 * - Nintendo: B bottom, A right, Y left, X top; L / R bumpers.
 */
enum class ControllerType(val label: String) {
    XBOX_360("Xbox 360"),
    PLAYSTATION("PlayStation"),
    NINTENDO("Nintendo");

    /** Bottom face button: A / Cross / B. */
    val bottomButton: String get() = when (this) {
        XBOX_360 -> "A"
        PLAYSTATION -> "Cross"
        NINTENDO -> "B"
    }

    /** Right face button: B / Circle / A. */
    val rightButton: String get() = when (this) {
        XBOX_360 -> "B"
        PLAYSTATION -> "Circle"
        NINTENDO -> "A"
    }

    /** Left face button: X / Square / Y. */
    val leftButton: String get() = when (this) {
        XBOX_360 -> "X"
        PLAYSTATION -> "Square"
        NINTENDO -> "Y"
    }

    /** Top face button: Y / Triangle / X — the add-widgets button. */
    val topButton: String get() = when (this) {
        XBOX_360 -> "Y"
        PLAYSTATION -> "Triangle"
        NINTENDO -> "X"
    }

    /** Left bumper: LB / L1 / L — previous tab. */
    val leftBumper: String get() = when (this) {
        XBOX_360 -> "LB"
        PLAYSTATION -> "L1"
        NINTENDO -> "L"
    }

    /** Right bumper: RB / R1 / R — next tab. */
    val rightBumper: String get() = when (this) {
        XBOX_360 -> "RB"
        PLAYSTATION -> "R1"
        NINTENDO -> "R"
    }
}

/**
 * Home background (v0.1.2): a built-in dark color, or a custom image from
 * the device. The choice applies across all home styles and persists.
 * When [customImageUri] is set (an SAF document URI string with a
 * persisted permission), the image is shown; otherwise the built-in
 * color is. [builtIn] is the fallback underneath the image too, so a
 * photo that can no longer be read degrades to a plain background.
 */
@Serializable
enum class BuiltInBackground(val label: String, val argb: Int) {
    DEFAULT("Default dark", 0xFF121116.toInt()),
    MIDNIGHT("Midnight", 0xFF0B0F1A.toInt()),
    FOREST("Forest", 0xFF0E1A14.toInt()),
    BURGUNDY("Burgundy", 0xFF1C1016.toInt()),
    CHARCOAL("Charcoal", 0xFF17181C.toInt())
}

@Serializable
data class HomeBackground(
    val builtIn: BuiltInBackground = BuiltInBackground.DEFAULT,
    val customImageUri: String? = null,
    /**
     * Animated GIF background (v0.1.5): an SAF document URI for a GIF,
     * animated on the home screen. Takes priority over
     * [customImageUri] when set; both fall back to [builtIn].
     * B69: a bundled stock live wallpaper is stored here too, as an
     * `asset://` URI (see StockWallpaper.assetUri) decoded from the
     * APK's assets instead of the content resolver.
     */
    val gifUri: String? = null
)

/**
 * Where a wallpaper applies (B70): the home screen, the lock
 * screen, or both. The lock screen is Rift's own UI
 * ([LockScreenActivity]) — it renders a background from the same
 * [HomeBackground] model, so "lock" here never means the system
 * lock screen or WallpaperManager.
 */
@Serializable
enum class BackgroundTarget(val label: String) {
    BOTH("Both"),
    HOME_ONLY("Home only"),
    LOCK_ONLY("Lock only")
}

/**
 * The size of a home-screen tile (v0.1.4): a continuous, freely
 * draggable size — NOT the old stepped S / M / L presets.
 *
 * - [widthFraction] is the tile's width as a fraction of the width
 *   available to it (the home column, the stats row, or the pinned
 *   row's viewport): 1.0 = full width.
 * - [heightDp] is the tile's height in dp.
 *
 * The size is set by dragging the tile's corner handle on the home
 * screen (see [com.overclocked.launcher.ui.components.ResizeHandle])
 * and persists in DataStore alongside the item itself. The drag
 * clamps only to the grid floor ([MIN_GRID_TILE_SIZE]) and the tile's
 * own max — no content-based minimum: a tile shrunk past its text
 * just clips it (v0.1.8, items 10 & 13).
 */
@Serializable
data class TileSize(
    val widthFraction: Float = 1f,
    val heightDp: Float = 120f
)

/**
 * The pre-v0.1.4 stepped size (S / M / L). Only kept so old persisted
 * sizes still decode: a stored `"size":"M"` maps to a continuous size
 * per tile kind (see the `to*Size` helpers below) instead of dropping
 * the user's whole pinned/widget list on upgrade.
 */
@Serializable
enum class LegacyTileSize { S, M, L }

/** Pinned-item shape as stored before v0.1.4 (stepped size). */
@Serializable
data class PinnedItemLegacy(
    val packageName: String,
    val label: String,
    val position: Int,
    val size: LegacyTileSize = LegacyTileSize.M
)

/** Home-widget shape as stored before v0.1.4 (stepped size). */
@Serializable
data class HomeWidgetLegacy(
    val id: String,
    val type: HomeWidgetType,
    val label: String,
    val target: String,
    val position: Int,
    val size: LegacyTileSize = LegacyTileSize.M
)

/** A pinned item's old stepped size → its continuous equivalent. */
fun LegacyTileSize.toPinnedSize(): TileSize = when (this) {
    // Old Showroom row was a fixed 72dp tall; old Essential heights
    // were 80 / 120 / 160 — the mapping keeps the Essential look.
    LegacyTileSize.S -> TileSize(0.10f, 80f)
    LegacyTileSize.M -> TileSize(0.15f, 120f)
    LegacyTileSize.L -> TileSize(0.21f, 160f)
}

/** A home widget's old stepped size → its continuous equivalent. */
fun LegacyTileSize.toWidgetSize(): TileSize = when (this) {
    // Widgets were always full-width; only the height stepped.
    LegacyTileSize.S -> TileSize(1f, 72f)
    LegacyTileSize.M -> TileSize(1f, 120f)
    LegacyTileSize.L -> TileSize(1f, 180f)
}

/** A stat tile's old stepped size → its continuous equivalent. */
fun LegacyTileSize.toStatSize(): TileSize = when (this) {
    // Old weights were 0.7 / 1 / 1.5 across three stats; normalised
    // to fractions of the row, with the old content height.
    LegacyTileSize.S -> TileSize(0.22f, 110f)
    LegacyTileSize.M -> TileSize(0.31f, 110f)
    LegacyTileSize.L -> TileSize(0.47f, 110f)
}

/**
 * One recorded battery level (v0.1.4): the launcher samples the battery
 * while it runs so the battery detail popup can draw a simple drain
 * graph. Kept small — one sample per ~15 minutes, last 24 hours max.
 */
@Serializable
data class BatterySample(
    val epochMs: Long,
    val level: Int
)

/**
 * One finished play session kept for the battery chart's session
 * lane. Stored for the last 24 hours; exact start and end times,
 * never reconstructed from aggregate playtime.
 */
@Serializable
data class FinishedPlaySession(
    val targetKey: String,
    val title: String,
    val startedEpochMs: Long,
    val endedEpochMs: Long,
)

/**
 * One pinned item on the customizable home screen.
 * [packageName] is the app to launch; [position] is its order on the grid.
 *
 * v0.1.10, item 4 (free placement): [gridCol] / [gridRow] are the
 * tile's cell on the invisible home grid ([HOME_GRID_COLUMNS] columns;
 * rows are square cells, one [homeCellDp] tall). -1 = never placed (pre-0.1.10 data)
 * — renderers derive it from [position] order, and the one-time
 * migration persists it.
 *
 * v0.2.2, item 26: there is no pinned row any more — pinned apps
 * render as APP widgets in the same unified flow as every other
 * home tile (see UnifiedHomeScreen.mergePinnedIntoFlow), so
 * [gridCol] / [gridRow] are cells in that one shared grid, and a
 * pinned app can sit at any cell including row 0. The stored list
 * stays separate (the repository still keeps pinned apps apart
 * from widgets); only the rendering — and the drag/drop that acts
 * on it — is unified.
 */
@Serializable
data class PinnedItem(
    val packageName: String,
    val label: String,
    val position: Int,
    val size: TileSize = tileSizeForCells(2, 2),
    val gridCol: Int = -1,
    val gridRow: Int = -1,
    /** 0.5.5 home pages: which home page this tile lives on (0 = the
     *  original home screen; pre-pages data decodes as page 0). */
    val page: Int = 0
)

/**
 * A user-added widget / pin on the home screen (v0.1.2 — the "Up Next"
 * list was removed and this replaces it: the user puts their own main
 * things on the home screen instead of a suggested-games list).
 *
 * - CLOCK: a live-ticking clock widget. [target] is unused (one clock max).
 * - PHOTO: a picture from the user's storage. [target] is the persisted
 *   SAF document URI string of the image (OpenDocument + persistable
 *   permission, so it survives restarts).
 * - GAME: a specific game pinned to the home screen. [target] is the
 *   game id (`SYSTEM:documentId`); tapping it launches the game
 *   immediately in its default emulator (v0.1.4, one-tap launch).
 * - APP: a specific app pinned as a widget card. [target] is the package
 *   name; tapping it launches the app. (Apps can also be pinned the old
 *   way from the drawer — that makes a [PinnedItem] instead.)
 * - PLAYTIME: the most-played games/apps by accumulated playtime.
 *   [target] is unused (one playtime widget max, like the clock).
 * - QUICK_SETTINGS (v0.1.5): inline quick toggles — Wi-Fi,
 *   Bluetooth, airplane mode — with a tap opening the full
 *   quick-settings panel (brightness, notifications).
 *   [target] is unused (one max).
 * - HERO (v0.1.8): a Now Playing hero card for one game — its
 *   artwork as the background, tap to launch. [target] is the game
 *   id; the game can be swapped from the card in edit mode. Addable
 *   on ANY home style, not just Now Playing.
 * - STAT (v0.1.7): one stat tile (storage / games) that
 *   was dragged out of the stats strip into the widgets flow.
 *   [target] is the stat key; tapping it opens that stat's detail
 *   sheet, exactly like tapping it in the strip. Dragging it back
 *   up out of the widgets section returns it to the strip. The
 *   plain Battery stat widget was removed Dec 19, 2026 —
 *   BATTERY_FORECAST is the only battery widget, stored
 *   STAT/battery entries migrate to it in place, and the strip's
 *   battery readout stays as home chrome.
 * - DEVICE_VISUAL (v0.1.12, REMOVED): the old Showroom device
 *   visual widget. The value is a decode tombstone only — kept so
 *   stored layouts still decode, filtered out on load by
 *   decodeHomeWidgets and removed by migrateRemoveDeviceVisual.
 *   Never addable or rendered again; do not reuse the name.
 * - JUMP_BACK_IN (v0.1.12): the old Showroom "Jump back in" card —
 *   the most recently played game (falling back to the first game
 *   in the library), one tap to launch. [target] is unused (one
 *   max); the game is resolved at render time, so it always points
 *   at what was played last.
 * - STORAGE (0.5.6): internal + SD card space with a near-full
 *   warning. [target] is unused (one max per page); tap opens the
 *   storage detail sheet.
 * - UPDATES (0.5.6): Rift + emulator update status. [target] is
 *   unused (one max per page); tap checks / opens the update prompt.
 * - BATTERY_FORECAST (0.5.6): charge level with a time-left (or
 *   time-to-full) estimate from the recorded battery samples.
 *   [target] is unused (one max per page); tap opens the battery
 *   detail sheet.
 * - TODAY_SESSION (0.5.6): today's playtime against a daily goal.
 *   [target] is the goal in whole minutes ("150" by default),
 *   cycled from the Y menu (one max per page).
 *
 * [position] is the order in the widgets section; [size] is a
 * continuous width fraction + height (v0.1.4, corner-drag resize).
 *
 * v0.1.10, item 4 (free placement): [gridCol] / [gridRow] are the
 * widget's cell on the invisible home grid ([HOME_GRID_COLUMNS]
 * columns; rows are square cells, one [homeCellDp] tall). -1 = never placed
 * (pre-0.1.10 data) — renderers derive it from [position] order,
 * and the one-time migration persists it.
 */
@Serializable
/** v0.3.3: how the home Games widget shows the library (Steam Deck library feel). */
enum class GamesWidgetStyle(val label: String) {
    BOX_ART("Box art"),
    HERO("Hero"),
    COLLAGE("Collage"),
    OFF("Off")
}

// DEVICE_VISUAL is a tombstone: the Device widget was removed, but
// the value stays so stored widget JSON still decodes (an unknown
// enum name would fail the whole list decode and wipe every
// widget). decodeHomeWidgets filters it out on load — do not
// reuse the name for a new widget.
enum class HomeWidgetType { CLOCK, PHOTO, GAME, APP, PLAYTIME, QUICK_SETTINGS, STAT, HERO, DEVICE_VISUAL, JUMP_BACK_IN, DRIVE_MODES, FAVORITES, ACHIEVEMENT_GAME, ACHIEVEMENT_POINTS, STORAGE, UPDATES, BATTERY_FORECAST, TODAY_SESSION, THERMALS, QUICK_TOGGLES, RECENT_CAPTURES, RA_NEXT_UNLOCK, UP_NEXT, PICK_FOR_ME, FREE_THIS_WEEK }

@Serializable
data class HomeWidget(
    val id: String,
    val type: HomeWidgetType,
    val label: String,
    val target: String,
    val position: Int,
    val size: TileSize = tileSizeForCells(12, 1),
    val gridCol: Int = -1,
    val gridRow: Int = -1,
    /** 0.5.5 home pages: which home page this tile lives on (0 = the
     *  original home screen; pre-pages data decodes as page 0). */
    val page: Int = 0
)

/**
 * 0.5.5: how the home screen is laid out. SCROLL_DOWN is the
 * original (and default) home — one screen that scrolls down.
 * SCROLL_RIGHT lays the same pages out as one continuous canvas
 * scrolling right. PAGES flips between full-screen pages.
 * Nothing is forced: extra pages only exist if the user adds them.
 */
enum class HomeLayoutMode(val label: String) {
    SCROLL_DOWN("Scroll down"),
    SCROLL_RIGHT("Scroll right"),
    PAGES("Pages")
}

/** What an added home page starts as — a template, never a fixed tab. */
enum class HomePageKind { HOME, ACHIEVEMENTS, WIDGETS, BLANK }

/**
 * One home page (0.5.5). Page 0 is always the original Home screen;
 * added pages are templates whose contents land as ordinary,
 * individually removable widgets (see HomeWidget.page).
 */
@Serializable
data class HomePage(
    val id: String,
    val name: String,
    val kind: HomePageKind = HomePageKind.BLANK
)

/**
 * Box-art size in the console games menu's Grid view (v0.1.10,
 * item 2): Small / Medium / Large, as grid columns — Large is the
 * current 3-across size, so more tiles fit per row as the art gets
 * smaller. List view is unaffected. Persisted in DataStore.
 */
enum class ConsoleGridArtSize(val label: String, val columns: Int) {
    SMALL("Small", 5),
    MEDIUM("Medium", 4),
    LARGE("Large", 3)
}

/**
 * How the games inside a console folder / collection show (B72,
 * Wave 2): Grid is the original squares (tap launches straight
 * into the emulator — that fast path is sacred and unchanged);
 * List is the rows; Cover Flow is the old iTunes-style carousel —
 * horizontal box art with the centre game enlarged, and selecting
 * a game opens its detail screen instead of launching it.
 * Persisted in DataStore under the old `console_games_layout` key
 * (GRID / LIST read back from the pre-B72 DrawerLayout values).
 * B73: Cover Flow is session-only on the console page — it is
 * never persisted (a stored COVER_FLOW reads back as GRID); the
 * menu always opens in Grid/List and the pill switches the open
 * page into Cover Flow for that viewing session.
 */
enum class GamesViewMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
    COVER_FLOW("Cover Flow")
}

/**
 * Accumulated playtime for one game or app (v0.1.2).
 * Map key: `"game:<gameId>"` for a game, `"app:<packageName>"` for an app.
 * [totalMinutes] accumulates across sessions; [lastPlayedEpochMs] is the
 * end of the most recent session (epoch millis), for "recently played".
 */
@Serializable
data class PlaytimeEntry(
    val totalMinutes: Int = 0,
    val lastPlayedEpochMs: Long = 0,
    /** v0.3.4: leftover seconds under a minute, carried to the next session. */
    val carrySeconds: Int = 0,
    /** v0.4.5 (wave 1): finished sessions for this target — one per launch that ended. */
    val sessions: Int = 0,
    /** v0.4.5 (wave 1): epoch-day numbers (epochMs / 86400000) this target was played on, last 90 days. */
    val playedDays: List<Long> = emptyList(),
    /** v0.4.5 (wave 1): longest single session in whole minutes. */
    val longestSessionMinutes: Int = 0,
    /** 0.5.6: minutes played on [dayEpochDay] (the Today widget's
     *  daily bucket — per-day minutes were never stored before). */
    val dayMinutes: Int = 0,
    /** 0.5.6: longest single session on [dayEpochDay], whole minutes. */
    val dayLongestMinutes: Int = 0,
    /** 0.5.6: epoch-day number (epochMs / 86400000, the same day
     *  numbering as [playedDays]) the day bucket belongs to. */
    val dayEpochDay: Long = 0
)

/**
 * v0.4.5 (wave 1): per-game fan mode, applied when that game launches
 * and restored when the launcher returns — the fan half of a game's
 * performance profile. Values are the AYN fan_mode ints (see
 * ControlCenterPanel.FAN_LABELS): Off 0, Quiet 1, Smart 4, Sport 5.
 * Absent (null in the stored map) = follow the current/global fan mode.
 */
enum class GameFanMode(val label: String, val value: Int) {
    OFF("Off", 0),
    QUIET("Quiet", 1),
    SMART("Smart", 4),
    SPORT("Sport", 5);

    companion object {
        fun ofValue(value: Int?): GameFanMode? = entries.firstOrNull { it.value == value }
        fun ofName(name: String?): GameFanMode? = entries.firstOrNull { it.name == name }
    }
}

/**
 * v0.4.5 (wave 1): a user-created playlist — a named group of games
 * across systems. [gameIds] are stable game ids (`SYSTEM:documentId`).
 * Auto-collections (Continue Playing, Most Played, Recently Added,
 * Surprise me) are computed live from playtime data, not stored.
 */
@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val gameIds: List<String> = emptyList(),
    val createdEpochMs: Long = 0
)

/** Result of creating a playlist that should also receive a game. */
sealed class CreatePlaylistOutcome {
    data class Created(val playlist: Playlist) : CreatePlaylistOutcome()
    data class Duplicate(val playlist: Playlist) : CreatePlaylistOutcome()
    data object Failed : CreatePlaylistOutcome()
}

/**
 * The play session in progress, if any: what was launched from the
 * launcher and when. Written when a game/app launches, read and cleared
 * when the launcher comes back to the foreground — the elapsed time is
 * then added to that target's [PlaytimeEntry]. Persisted so a session
 * survives the launcher process being killed while a game is open.
 */
@Serializable
data class PlaySession(
    val targetKey: String,
    val startedEpochMs: Long,
    /** v0.3.4: the package that was launched (emulator / front-end / game app). */
    val packageName: String? = null,
    /**
     * Rift Resume: the activity class the game itself runs in,
     * resolved from UsageStats after launch (null until resolved).
     * Compared against [frontendClass] to tell a true resume from
     * an emulator cold start.
     */
    val gameActivityClass: String? = null,
    /** Rift Resume: the package's launcher (frontend) activity class. */
    val frontendClass: String? = null,
    /**
     * Rift Resume: when the user returned to Rift with the game
     * still running in the background (0 = in the game now). The
     * session stays open across suspends so a resumed game keeps
     * counting as one session; it folds only when the task dies
     * or another launch replaces it.
     */
    val suspendedAtEpochMs: Long = 0,
    /** Rift Resume: accumulated suspended time, excluded from playtime. */
    val suspendedTotalMs: Long = 0,
    /** Rift Resume: how many times this session has been resumed. */
    val resumeCount: Int = 0,
    /** Rift Resume: last resume-attempt time (cold-start checks anchor here). */
    val lastResumedEpochMs: Long = 0,
    /**
     * Rift Resume Tier 1 (enhanced access): the Android task
     * hosting this session, bound from the root helper's task
     * snapshot (-1 until bound). Tier 2 never reads this.
     */
    val taskId: Int = -1,
    /** Rift Resume Tier 1: top activity class of [taskId] at bind time. */
    val taskTopClass: String? = null,
    /**
     * Rift Resume: this target's [PlaytimeEntry.lastPlayedEpochMs]
     * as it stood BEFORE this session stamped recency at launch
     * (0 = never played, or a session recorded before this field
     * existed). The fold hands it back to milestone gap
     * detection (Comeback Kid, Long Return), which must measure
     * from the previous session's end, not from this session's
     * launch stamp.
     */
    val prevLastPlayedEpochMs: Long = 0
)

/**
 * A game system the launcher knows how to read.
 *
 * ROM systems are scanned from user-linked folders (see
 * [com.overclocked.launcher.data.RomScanner]): [extensions] is the file
 * list a folder scan matches, [defaultEmulator] is the first launch
 * choice and [alternates] are the other emulators offered per game.
 * PC is not a ROM system — PC games launch through DroidDeck and are
 * out of scope for folder scanning.
 *
 * v0.1.5: the full ES-DE sub-ROM-folder set (the Overclocked guides
 * don't publish one explicit folder list, so this follows the
 * standard ES-DE system folders — ps3, xbox360, wiiu, xbox, psvita,
 * nes, snes, gb, gbc, genesis, mastersystem, gamegear, atari2600,
 * neogeo, arcade, pcengine, segacd, 32x, ngpc, wonderswan, c64, msx —
 * on top of the original 12). Only systems whose folders actually
 * contain game files are shown in the Games tab.
 */
@Serializable
enum class GameSystem(
    val label: String,
    val defaultEmulator: String,
    val alternates: List<String> = emptyList(),
    val extensions: List<String> = emptyList(),
    val isRomSystem: Boolean = true
) {
    SWITCH("Switch", "Eden", listOf("Sudachi"), listOf("nsp", "xci", "nsz", "xcz", "nup", "nx")),
    PS2("PS2", "ARMSX2", listOf("NetherSX2", "AetherSX2", "RetroArch"), listOf("iso", "bin", "chd")),
    PSP("PSP", "PPSSPP", listOf("RetroArch"), listOf("iso", "cso", "chd", "pbp")),
    GAMECUBE("GameCube", "Dolphin", listOf("RetroArch"), listOf("iso", "gcm", "rvz", "ciso")),
    WII("Wii", "Dolphin", listOf("RetroArch"), listOf("iso", "wbfs", "rvz", "ciso")),
    PS1("PS1", "DuckStation", listOf("RetroArch"), listOf("bin", "cue", "iso", "chd", "pbp", "img", "mdf")),
    N64("N64", "Mupen64Plus FZ", listOf("Mupen64Plus AE", "RetroArch"), listOf("n64", "z64", "v64")),
    GBA("GBA", "RetroArch", listOf("mGBA"), listOf("gba")),
    DS("DS", "MelonDS", listOf("DraStic", "RetroArch"), listOf("nds")),
    N3DS("3DS", "Azahar", listOf("Lime3DS", "Citra", "RetroArch"), listOf("3ds", "cia", "cci")),
    DREAMCAST("Dreamcast", "Flycast", listOf("RetroArch"), listOf("cdi", "gdi", "chd")),
    SATURN("Saturn", "Yaba Sanshiro", listOf("RetroArch"), listOf("iso", "bin", "cue", "chd", "mds")),
    PS3("PS3", "ARMSX3", listOf("RPCS3"), listOf("iso", "pkg", "bin", "cue", "chd", "ps3")),
    XBOX360("Xbox 360", "Xendroid+", listOf("X360 Mobile"), listOf("iso", "xex")),
    WIIU("Wii U", "Cemu", listOf("RetroArch"), listOf("wua", "wud", "wux", "rpx", "rpl")),
    XBOX("Xbox", "hakuX", listOf("Xemu"), listOf("iso", "xiso")),
    PSVITA("PS Vita", "Vita3K", emptyList(), listOf("vpk", "psvita")),
    NES("NES", "RetroArch", listOf("Nestopia"), listOf("nes")),
    SNES("SNES", "Snes9x EX+", listOf("RetroArch"), listOf("sfc", "smc")),
    GB("Game Boy", "RetroArch", listOf("mGBA"), listOf("gb")),
    GBC("Game Boy Color", "RetroArch", listOf("mGBA"), listOf("gbc")),
    GENESIS("Genesis", "RetroArch", listOf("MD.emu"), listOf("md", "bin", "smd", "gen")),
    MASTER_SYSTEM("Master System", "RetroArch", listOf("MD.emu"), listOf("sms")),
    GAME_GEAR("Game Gear", "RetroArch", listOf("MD.emu"), listOf("gg")),
    ATARI2600("Atari 2600", "RetroArch", listOf("Stella"), listOf("a26", "bin")),
    NEOGEO("Neo Geo", "RetroArch", listOf("MAME"), listOf("zip", "neo")),
    ARCADE("Arcade", "MAME4droid", listOf("RetroArch"), listOf("zip")),
    PCENGINE("PC Engine", "RetroArch", emptyList(), listOf("pce", "sgx")),
    SEGACD("Sega CD", "RetroArch", listOf("MD.emu"), listOf("iso", "bin", "cue", "chd")),
    SEGA32X("32X", "RetroArch", emptyList(), listOf("32x", "bin")),
    NGPC("Neo Geo Pocket", "RetroArch", emptyList(), listOf("ngp", "ngc")),
    WONDERSWAN("WonderSwan", "RetroArch", emptyList(), listOf("ws", "wsc")),
    C64("Commodore 64", "RetroArch", emptyList(), listOf("d64", "t64", "crt", "prg")),
    MSX("MSX", "RetroArch", emptyList(), listOf("mx1", "mx2", "rom")),
    // v0.3.4: the Steam / PC folder. Its "emulators" are the PC front-ends;
    // GameNative moved here from Xbox 360 (it runs PC games).
    PC("Steam / PC", "GameNative", listOf("GameHub", "DroidDeck", "Winlator"), emptyList(), isRomSystem = false),
    // Added at the end so saved console order and enum names stay stable.
    PS4("PS4", "Bachata S4", emptyList(), listOf("pkg", "zar", "iso")),
    PS5("PS5", "CapyPS5", emptyList(), listOf("pkg", "zar")),
    ATARI7800("Atari 7800", "RetroArch", emptyList(), listOf("a78", "bin")),
    ATARI_LYNX("Atari Lynx", "RetroArch", emptyList(), listOf("lnx", "lyx", "o")),
    ATARI_JAGUAR("Atari Jaguar", "RetroArch", emptyList(), listOf("j64", "jag", "rom", "abs", "cof", "bin")),
    VIRTUAL_BOY("Virtual Boy", "RetroArch", emptyList(), listOf("vb", "vboy")),
    POKEMON_MINI("Pokemon Mini", "RetroArch", emptyList(), listOf("min")),
    THREEDO("3DO", "RetroArch", emptyList(), listOf("iso", "cue", "chd", "bin")),
    NEOGEO_CD("Neo Geo CD", "RetroArch", emptyList(), listOf("cue", "chd", "iso", "bin")),
    DOS("DOS", "RetroArch", listOf("Magic DOSBox"), listOf("zip", "dosz", "exe", "bat", "conf", "com", "iso", "cue", "img", "ima", "m3u")),
    // Mac games stay inside Machlator. Not a ROM folder system.
    MAC("Mac", "Machlator", emptyList(), emptyList(), isRomSystem = false);

    companion object {
        /** The systems folder scanning covers, in library order. */
        val romSystems: List<GameSystem> = entries.filter { it.isRomSystem }
        /** Steam / PC and Mac shelves, which are not ROM folders. */
        val shelfSystems: List<GameSystem> = romSystems + entries.filter { !it.isRomSystem }
    }
}

/**
 * A game in the library.
 *
 * Scanned games carry [fileUri] — the Storage Access Framework document
 * URI of the ROM file, used to hand the game to its emulator at launch.
 * [id] is stable across rescans (`SYSTEM:documentId`), so remembered
 * per-game emulator choices and drive modes survive a rescan.
 * [lastPlayedMinutes] is 0 until playtime tracking exists.
 */
@Serializable
data class GameEntry(
    val id: String,
    val title: String,
    val system: GameSystem,
    val emulatorOptions: List<String>,
    val fileUri: String? = null,
    val lastPlayedMinutes: Int = 0,
    /**
     * v0.3.4, Steam / PC folder only: how to start the game.
     * "shortcut:<package>/<shortcutId>" (a pinned front-end shortcut),
     * "steam:<appId>" (manual entry, launched through the folder's front-end),
     * or null (opens the front-end itself).
     */
    val launchSpec: String? = null,
    /**
     * R2 Bug 17 (Dec 20, 2026): DLC/update packages found
     * beside this game at scan time, folded into this
     * entry instead of listing as separate games (Switch
     * title-id conventions — see RomScanner). [dlcCount]
     * counts folded DLC packages, [dlcTitles] carries
     * their cleaned names for the detail display, and
     * [hasUpdate] marks a folded update package.
     * Scan-derived only; never persisted.
     */
    val dlcCount: Int = 0,
    val hasUpdate: Boolean = false,
    val dlcTitles: List<String> = emptyList(),
    /** True when the scan found this Switch title in a Switch 2 folder or dump type. */
    val switch2: Boolean = false,
)

/** v0.3.4: a PC game the user added by hand to the Steam / PC folder. */
@Serializable
data class ManualPcGame(
    val id: String,
    val title: String,
    val steamAppId: String? = null
)

/** The three separate SteamGridDB artwork slots per game/console (v0.2.3, bug 41). */
enum class ArtworkSlot(val label: String, val keySuffix: String) {
    /** Apps and consoles: their picture. Games: a separate icon slot (B76), never the box art. */
    ICON("Icon", ""),
    HERO("Hero", "-hero"),
    LOGO("Logo", "-logo"),
    /** B76, games only: the portrait cover (the legacy gameArtwork entry used by the grid and Cover Flow). */
    BOX("Box art", ""),
    /** B76, games only: the spine used by Cover Flow. */
    SPINE("Spine", "-spine")
}

/** Paths for one game's three artwork slots (v0.2.3, bug 41). Icon is the legacy gameArtwork entry. */
@kotlinx.serialization.Serializable
data class GameArtworkSlots(
    val icon: String? = null,
    val hero: String? = null,
    val logo: String? = null
)


/** v0.3.4: a saved emulator choice, or null when this console no longer offers it. */
fun GameSystem.offeredOrNull(choice: String?): String? =
    choice?.takeIf { it == defaultEmulator || it in alternates }


/** v0.4.0 (31): per-game presentation of a pinned home game tile (home only). */
enum class GameHomeLook(val label: String) {
    AUTO("Auto"), COVER("Box art"), HERO("Hero"), LOGO("Hero + Logo");
    companion object { fun of(name: String?) = entries.firstOrNull { it.name == name } ?: AUTO }
}

/** Widget-conformance fix round (Dec 19, 2026): the face Auto picks for a tile. */
enum class HomeArtFace { ICON, BOX, HERO, HERO_LOGO }

/**
 * Resolve a stored look to the face a tile of this measured size should draw.
 * Explicit picks stick across resizes; Auto follows the mockup ladder:
 * near-square small -> icon, box proportions -> box art, wide/very big -> hero+logo.
 * Thresholds are named here so Chris can tune them from one place.
 */
fun GameHomeLook.resolvedFace(widthDp: Float, heightDp: Float): HomeArtFace {
    when (this) {
        GameHomeLook.COVER -> return HomeArtFace.BOX
        GameHomeLook.HERO -> return HomeArtFace.HERO
        GameHomeLook.LOGO -> return HomeArtFace.HERO_LOGO
        GameHomeLook.AUTO -> Unit
    }
    if (widthDp <= 0f || heightDp <= 0f) return HomeArtFace.BOX
    val aspect = widthDp / heightDp
    val nearSquare = aspect in 0.8f..1.25f
    if (nearSquare && widthDp <= 170f && heightDp <= 170f) return HomeArtFace.ICON
    if (aspect >= 1.5f) return HomeArtFace.HERO_LOGO
    if (heightDp >= 280f && widthDp >= 360f) return HomeArtFace.HERO_LOGO
    if (heightDp < 110f && aspect >= 1.2f) return HomeArtFace.HERO_LOGO
    return HomeArtFace.BOX
}

/** The concrete look to feed the art loader once Auto has resolved. ICON loads via the icon slot. */
fun GameHomeLook.resolvedLook(widthDp: Float, heightDp: Float): GameHomeLook =
    when (resolvedFace(widthDp, heightDp)) {
        HomeArtFace.BOX -> GameHomeLook.COVER
        HomeArtFace.HERO -> GameHomeLook.HERO
        HomeArtFace.HERO_LOGO -> GameHomeLook.LOGO
        HomeArtFace.ICON -> GameHomeLook.COVER
    }
