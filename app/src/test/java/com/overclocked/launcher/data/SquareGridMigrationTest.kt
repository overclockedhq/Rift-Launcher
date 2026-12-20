package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Square-grid migration (Note 16, Dec 19, 2026): the 6-column /
 * 96dp-row placement grid becomes 12 columns of true square
 * cells. Columns scale x2 exactly; rows scale by 96 / cellDp
 * through each tile's edges so physical heights and edge-to-edge
 * tiling survive as closely as whole square rows allow;
 * collisions push down in reading order. The reference
 * cell here is 86dp (Odin landscape at the default 90% UI
 * scale: (1067 - 40) / 12).
 */
class SquareGridMigrationTest {

    private val cell = 86f

    private fun rect(
        key: String = "t", page: Int = 0, col: Int, row: Int, spanCols: Int, spanRows: Int
    ) = SquareGridRect(key, page, col, row, spanCols, spanRows)

    @Test fun columnsDoubleExactly() {
        val mapped = migrateRectToSquareGrid(rect(col = 3, row = 0, spanCols = 2, spanRows = 1), cell)
        assertEquals(6, mapped.col)
        assertEquals(4, mapped.spanCols)
    }

    @Test fun fullWidthStaysFullWidth() {
        val mapped = migrateRectToSquareGrid(rect(col = 0, row = 0, spanCols = 6, spanRows = 3), cell)
        assertEquals(0, mapped.col)
        assertEquals(HOME_GRID_COLUMNS, mapped.spanCols)
    }

    @Test fun rowsScaleByLegacyRowOverCell() {
        // Rows scale through the tile's edges (top and bottom
        // scale by 96/cell and round independently; the span is
        // their difference), so edge-to-edge tiling survives.
        // At an 86dp cell: top round(4*96/86) = 4, bottom
        // round(7*96/86) = 8, span 4.
        val mapped = migrateRectToSquareGrid(rect(col = 0, row = 4, spanCols = 1, spanRows = 3), cell)
        assertEquals(4, mapped.row)
        assertEquals(4, mapped.spanRows)
        // At a 64dp cell the same tile needs more rows to keep
        // its physical height: top round(4*96/64) = 6, bottom
        // round(7*96/64) = 11 (10.5 rounds up), span 5.
        val small = migrateRectToSquareGrid(rect(col = 0, row = 4, spanCols = 1, spanRows = 3), 64f)
        assertEquals(6, small.row)
        assertEquals(5, small.spanRows)
    }

    @Test fun stackedTilesStayEdgeToEdge() {
        // Four 1-row tiles stacked at rows 0-3 on the old grid.
        // Edge scaling keeps them adjacent (no gaps, no
        // overlaps) even where the scale is not integral.
        val stacked = (0 until 4).map { r ->
            migrateRectToSquareGrid(rect("s$r", col = 0, row = r, spanCols = 6, spanRows = 1), 64f)
        }
        // Scale 96/64 = 1.5: edges land at 0, 2, 3, 5, 6.
        assertEquals(listOf(0, 2, 3, 5), stacked.map { it.row })
        assertEquals(listOf(2, 1, 2, 1), stacked.map { it.spanRows })
        stacked.zipWithNext().forEach { (a, b) ->
            assertEquals(a.row + a.spanRows, b.row)
        }
    }

    @Test fun minimumSizesAreEnforced() {
        val mapped = migrateRectToSquareGrid(rect(col = 0, row = 0, spanCols = 1, spanRows = 1), 200f)
        assertEquals(2, mapped.spanCols)
        // round(96/200) = 0, clamped to one row.
        assertEquals(1, mapped.spanRows)
    }

    @Test fun columnClampsSoTileFitsThePage() {
        // A 6-wide tile stored at col 3 (already off-grid in the
        // old data) clamps to col 0 at full width.
        val mapped = migrateRectToSquareGrid(rect(col = 3, row = 0, spanCols = 6, spanRows = 1), cell)
        assertEquals(0, mapped.col)
        // A 2-wide tile at old col 5 maps to col 10, span 4:
        // 10 + 4 > 12, so it clamps back to 8.
        val edge = migrateRectToSquareGrid(rect(col = 5, row = 0, spanCols = 2, spanRows = 1), cell)
        assertEquals(8, edge.col)
        assertEquals(4, edge.spanCols)
    }

    @Test fun unplacedRectsPassThrough() {
        val mapped = migrateRectToSquareGrid(rect(col = -1, row = -1, spanCols = 2, spanRows = 2), cell)
        assertEquals(-1, mapped.col)
        assertEquals(-1, mapped.row)
    }

    @Test fun sizeMappingReadsLegacySpans() {
        // Old Large wide preset: 4/6 wide, 288dp tall.
        val mapped = TileSize(4f / 6f, 288f).migratedToSquareGrid(cell)
        assertEquals(8, mapped.spanCols())
        assertEquals(3, mapped.gridRows())
        // Old 1x1 pin: 1/6 wide, 96dp tall -> 2x1 square cells.
        val pin = TileSize(1f / 6f, 96f).migratedToSquareGrid(cell)
        assertEquals(2, pin.spanCols())
        assertEquals(1, pin.gridRows())
        // The mapped size is already box-quantized.
        assertEquals(mapped, mapped.boxQuantized())
    }

    @Test fun collisionPushesDownInSameColumn() {
        val a = rect("a", col = 0, row = 0, spanCols = 4, spanRows = 2)
        val b = rect("b", col = 0, row = 1, spanCols = 4, spanRows = 2)
        val resolved = resolveSquareGridCollisions(listOf(a, b)).associateBy { it.key }
        assertEquals(0, resolved.getValue("a").row)
        // b overlapped a's rows 0-1; it pushes to the first free
        // slot below, keeping its column.
        assertEquals(2, resolved.getValue("b").row)
        assertEquals(0, resolved.getValue("b").col)
    }

    @Test fun readingOrderDecidesWhoKeepsTheCell() {
        // b is listed first but reads after a (row 1 > row 0), so
        // a keeps the contested cell and b moves — list order
        // must not decide placement.
        val b = rect("b", col = 0, row = 1, spanCols = 4, spanRows = 2)
        val a = rect("a", col = 0, row = 0, spanCols = 4, spanRows = 2)
        val resolved = resolveSquareGridCollisions(listOf(b, a)).associateBy { it.key }
        assertEquals(0, resolved.getValue("a").row)
        assertEquals(2, resolved.getValue("b").row)
    }

    @Test fun gapsArePreservedWhenNothingCollides() {
        val a = rect("a", col = 0, row = 0, spanCols = 4, spanRows = 2)
        val b = rect("b", col = 8, row = 5, spanCols = 2, spanRows = 2)
        val resolved = resolveSquareGridCollisions(listOf(a, b)).associateBy { it.key }
        assertEquals(5, resolved.getValue("b").row)
        assertEquals(8, resolved.getValue("b").col)
    }

    @Test fun pagesResolveIndependently() {
        val a = rect("a", page = 0, col = 0, row = 0, spanCols = 12, spanRows = 3)
        val b = rect("b", page = 1, col = 0, row = 0, spanCols = 12, spanRows = 3)
        val resolved = resolveSquareGridCollisions(listOf(a, b)).associateBy { it.key }
        assertEquals(0, resolved.getValue("b").row)
    }

    @Test fun overflowExtendsRowsInsteadOfDropping() {
        val tiles = (0 until 6).map { i ->
            rect("t$i", col = 0, row = 0, spanCols = 12, spanRows = 2)
        }
        val resolved = resolveSquareGridCollisions(tiles)
        assertEquals(listOf(0, 2, 4, 6, 8, 10), resolved.map { it.row })
    }

    @Test fun resolvedLayoutHasNoOverlaps() {
        val tiles = listOf(
            rect("a", col = 0, row = 0, spanCols = 6, spanRows = 2),
            rect("b", col = 4, row = 0, spanCols = 6, spanRows = 2),
            rect("c", col = 2, row = 1, spanCols = 8, spanRows = 3),
            rect("d", col = 10, row = 0, spanCols = 2, spanRows = 5)
        )
        val resolved = resolveSquareGridCollisions(tiles)
        val cells = mutableSetOf<Pair<Int, Int>>()
        for (r in resolved) {
            assertTrue(r.col + r.spanCols <= HOME_GRID_COLUMNS)
            for (c in r.col until r.col + r.spanCols) {
                for (row in r.row until r.row + r.spanRows) {
                    assertTrue("overlap at $c,$row", cells.add(c to row))
                }
            }
        }
    }

    @Test fun cellGeometryIsSquare() {
        assertEquals(12, HOME_GRID_COLUMNS)
        assertEquals(86f, homeCellDp(1032f), 0.001f)
        assertEquals(homeCellDp(1032f), homeGridRowDp(1032f), 0.001f)
        // A 4x4 tile renders 4 cells wide and 4 cells tall.
        val size = tileSizeForCells(4, 4)
        assertEquals(4 * 86f, size.renderedHeightDp(86f), 0.001f)
        assertEquals(4, size.spanCols())
        assertEquals(4, size.gridRows())
    }
}
