package com.overclocked.launcher.ui.components

import androidx.compose.ui.focus.FocusDirection
import com.overclocked.launcher.ui.components.HomeGridNav.Selection
import com.overclocked.launcher.ui.components.HomeGridNav.Target
import com.overclocked.launcher.ui.components.HomeGridNav.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R3 hotfix (Dec 20, 2026): D-pad walks through the pure
 * home-grid traversal model.
 *
 * PR #173 delivered this arithmetic as Compose
 * directional overrides aimed at tile content-GROUP
 * requesters; a direct request on a group parks focus on
 * the group node itself, so Home focus walked invisible
 * containers and the D-pad read as dead on device. These
 * tests pin the replacement contract: every step lands
 * on a tile PRIMARY (the card / Jump Back In Play) or an
 * empty cell — never a container — and the walks below
 * (Pages flip landing, vertical Down/Up travel) move
 * selection cell-by-cell exactly as the device proof
 * sheet walks them.
 */
class HomeGridNavTest {

    private fun pagesGrid() = HomeGridNav.Grid(
        tiles = listOf(
            Tile("jbi", col = 0, row = 0, spanCols = 6, spanRows = 3),
            Tile("clock", col = 6, row = 0, spanCols = 3, spanRows = 2),
            Tile("photo", col = 9, row = 0, spanCols = 3, spanRows = 2),
            Tile("game", col = 6, row = 2, spanCols = 2, spanRows = 2),
            Tile("app", col = 0, row = 3, spanCols = 1, spanRows = 1)
        ),
        columns = 12,
        emptyRowCount = 6
    )

    /** Apply a D-pad sequence, converting each landing to the next selection. */
    private fun walk(
        grid: HomeGridNav.Grid,
        start: Selection,
        dirs: List<FocusDirection>
    ): List<Target> {
        var selection = start
        return dirs.map { dir ->
            val target = grid.step(selection, dir)
            selection = when (target) {
                is Target.Primary -> Selection.TileSel(target.tileId)
                is Target.EmptyCell -> Selection.CellSel(target.col, target.row)
                Target.Edge -> selection
            }
            target
        }
    }

    @Test fun entryLandsOnRestoredPrimary() {
        val grid = pagesGrid()
        assertEquals(Target.Primary("clock"), grid.entryTarget("clock"))
        assertEquals(Target.Primary("jbi"), grid.entryTarget(null))
        // A restored id that left the page falls back to
        // the topmost-leftmost primary, never nowhere.
        assertEquals(Target.Primary("jbi"), grid.entryTarget("gone"))
    }

    @Test fun pagesWalkMovesPrimaryToPrimaryThenFlipsAtEdge() {
        val grid = pagesGrid()
        val targets = walk(
            grid, Selection.TileSel("jbi"),
            listOf(
                FocusDirection.Right, FocusDirection.Right,
                FocusDirection.Right, FocusDirection.Left
            )
        )
        assertEquals(
            listOf(
                Target.Primary("clock"),
                Target.Primary("photo"),
                // Right edge: Edge is the pager's flip cue.
                Target.Edge,
                Target.Primary("clock")
            ),
            targets
        )
    }

    @Test fun pagesFlipLandingFocusesNewPageThenWalksCells() {
        // Sparse page 2: one tile mid-grid. The landing
        // claim must focus a cell of THIS page, and the
        // D-pad then moves cell-by-cell from there.
        val page2 = HomeGridNav.Grid(
            tiles = listOf(Tile("solo", col = 3, row = 2, spanCols = 2, spanRows = 2)),
            columns = 12,
            emptyRowCount = 6
        )
        assertEquals(Target.Primary("solo"), page2.entryTarget(null))
        val targets = walk(
            page2, Selection.TileSel("solo"),
            listOf(
                FocusDirection.Left, FocusDirection.Left,
                FocusDirection.Right, FocusDirection.Right,
                FocusDirection.Up
            )
        )
        assertEquals(
            listOf(
                Target.EmptyCell(2, 2),
                Target.EmptyCell(1, 2),
                Target.EmptyCell(2, 2),
                Target.Primary("solo"),
                Target.EmptyCell(3, 1)
            ),
            targets
        )
    }

    @Test fun verticalDownMovesSelectionRowByRowAndUpReturns() {
        val grid = pagesGrid()
        val down = walk(
            grid, Selection.TileSel("jbi"),
            listOf(
                FocusDirection.Down, FocusDirection.Down,
                FocusDirection.Down, FocusDirection.Down
            )
        )
        assertEquals(
            listOf(
                Target.Primary("app"),
                Target.EmptyCell(0, 4),
                Target.EmptyCell(0, 5),
                // Past the empty field: Edge hands off to
                // the dock rescue.
                Target.Edge
            ),
            down
        )
        val up = walk(
            grid, Selection.CellSel(0, 5),
            listOf(FocusDirection.Up, FocusDirection.Up, FocusDirection.Up)
        )
        assertEquals(
            listOf(
                Target.EmptyCell(0, 4),
                Target.Primary("app"),
                Target.Primary("jbi")
            ),
            up
        )
    }

    @Test fun multiSpanBandScansOriginFirst() {
        val grid = HomeGridNav.Grid(
            tiles = listOf(
                Tile("tall", col = 0, row = 0, spanCols = 1, spanRows = 3),
                Tile("low", col = 1, row = 2, spanCols = 1, spanRows = 1)
            ),
            columns = 12,
            emptyRowCount = 6
        )
        // Right from the tall tile: the band's first cell
        // is an empty stop (every cell is a stop), then
        // Down walks to the low tile.
        val targets = walk(
            grid, Selection.TileSel("tall"),
            listOf(FocusDirection.Right, FocusDirection.Down, FocusDirection.Down)
        )
        assertEquals(
            listOf(
                Target.EmptyCell(1, 0),
                Target.EmptyCell(1, 1),
                Target.Primary("low")
            ),
            targets
        )
    }

    @Test fun edgesFallThroughInsteadOfClampingOntoSelf() {
        val grid = pagesGrid()
        assertEquals(
            Target.Edge,
            grid.step(Selection.TileSel("jbi"), FocusDirection.Left)
        )
        assertEquals(
            Target.Edge,
            grid.step(Selection.TileSel("jbi"), FocusDirection.Up)
        )
        assertEquals(
            Target.Edge,
            grid.step(Selection.TileSel("missing"), FocusDirection.Down)
        )
    }

    @Test fun noEmptyFieldMeansNoEmptyStops() {
        val grid = HomeGridNav.Grid(
            tiles = listOf(Tile("only", col = 0, row = 0, spanCols = 2, spanRows = 1)),
            columns = 12,
            emptyRowCount = 0
        )
        assertEquals(
            Target.Edge,
            grid.step(Selection.TileSel("only"), FocusDirection.Down)
        )
        assertEquals(
            Target.Edge,
            grid.step(Selection.TileSel("only"), FocusDirection.Right)
        )
    }

    @Test fun emptyGridEntryClaimsFirstCellOrNothing() {
        val withField = HomeGridNav.Grid(emptyList(), columns = 12, emptyRowCount = 6)
        assertEquals(Target.EmptyCell(0, 0), withField.entryTarget(null))
        val bare = HomeGridNav.Grid(emptyList(), columns = 12, emptyRowCount = 0)
        assertEquals(Target.Edge, bare.entryTarget(null))
    }

    /**
     * Chris's page 1 shape (Dec 20 screenshots): Jump
     * Back In Large across the top, Battery + All Games +
     * Pick for me beneath, Thermals strip low. The R4
     * trap: Down from JBI never left the widget.
     */
    private fun chrisPage1() = HomeGridNav.Grid(
        tiles = listOf(
            Tile("jbi", col = 0, row = 0, spanCols = 12, spanRows = 3),
            Tile("battery", col = 0, row = 3, spanCols = 3, spanRows = 3),
            Tile("allgames", col = 3, row = 3, spanCols = 6, spanRows = 2),
            Tile("pickforme", col = 9, row = 3, spanCols = 3, spanRows = 2),
            Tile("thermals", col = 3, row = 5, spanCols = 6, spanRows = 1)
        ),
        columns = 12,
        emptyRowCount = 6
    )

    @Test fun downFromJumpBackInLandsOnTileBelow() {
        val grid = chrisPage1()
        // First Down candidate is the tile directly below
        // JBI's left edge; the walk then continues down
        // and back up through real stops.
        assertEquals(
            Target.Primary("battery"),
            grid.step(Selection.TileSel("jbi"), FocusDirection.Down)
        )
        val targets = walk(
            grid, Selection.TileSel("jbi"),
            listOf(
                FocusDirection.Down, FocusDirection.Right,
                FocusDirection.Up, FocusDirection.Up
            )
        )
        assertEquals(
            listOf(
                Target.Primary("battery"),
                Target.Primary("allgames"),
                Target.Primary("jbi"),
                // Top edge: Edge hands Up to the stats claim.
                Target.Edge
            ),
            targets
        )
    }

    @Test fun deadFirstCandidateFallsToNextStop() {
        // The R4 confinement mechanism: the first Down
        // candidate's primary never attached (dead claim
        // target). The ordered candidate list + first
        // claimable selection must reach the next stop
        // instead of dying into spatial search.
        val grid = chrisPage1()
        val candidates = grid.candidates(Selection.TileSel("jbi"), FocusDirection.Down)
        assertEquals(Target.Primary("battery"), candidates.first())
        val attached = setOf("jbi", "allgames", "pickforme", "thermals") // battery dead
        val landed = HomeGridNav.firstClaimable(candidates) { target ->
            when (target) {
                is Target.Primary -> target.tileId in attached
                is Target.EmptyCell -> true
                Target.Edge -> false
            }
        }
        assertEquals(Target.Primary("allgames"), landed)
    }

    @Test fun dockReturnLandsOnBottomTileNotEntry() {
        val grid = chrisPage1()
        // Bottom-most tile wins (battery bottom edge row 6,
        // thermals row 6 — nearest center column breaks it).
        assertEquals(Target.Primary("battery"), grid.dockReturnTarget(0))
        assertEquals(Target.Primary("thermals"), grid.dockReturnTarget(6))
        // Sparse page: dock return lands on its only tile.
        val page2 = HomeGridNav.Grid(
            tiles = listOf(Tile("solo", col = 3, row = 2, spanCols = 2, spanRows = 2)),
            columns = 12,
            emptyRowCount = 6
        )
        assertEquals(Target.Primary("solo"), page2.dockReturnTarget(0))
        // Empty page: bottom empty cell, never Edge while
        // the field exists.
        val empty = HomeGridNav.Grid(emptyList(), columns = 12, emptyRowCount = 6)
        assertEquals(Target.EmptyCell(4, 5), empty.dockReturnTarget(4))
    }

    @Test fun pageTwoLandingStaysOnPageTwo() {
        // Sparse page 2: entry + reading-order fallback
        // chain contains only page-2 stops — a failed
        // first claim can never resolve to page 1's JBI.
        val page2 = HomeGridNav.Grid(
            tiles = listOf(Tile("solo", col = 3, row = 2, spanCols = 2, spanRows = 2)),
            columns = 12,
            emptyRowCount = 6
        )
        val chain = (listOf(page2.entryTarget(null)) + page2.readingOrderTargets()).distinct()
        assertEquals(Target.Primary("solo"), chain.first())
        assertTrue(chain.none { it == Target.Primary("jbi") })
        // Even with the solo primary dead, the chain
        // lands on a page-2 empty cell.
        val landed = HomeGridNav.firstClaimable(chain) { it is Target.EmptyCell }
        assertEquals(Target.EmptyCell(0, 0), landed)
    }

    @Test fun downScansPastEmptyBandToTileBelow() {
        // Scroll-down shape: a fully empty band between
        // the selection and a tile below (band rows past
        // the empty field contribute occupied stops).
        val grid = HomeGridNav.Grid(
            tiles = listOf(
                Tile("top", col = 0, row = 0, spanCols = 2, spanRows = 1),
                Tile("deep", col = 0, row = 5, spanCols = 2, spanRows = 1)
            ),
            columns = 12,
            emptyRowCount = 2
        )
        val candidates = grid.candidates(Selection.TileSel("top"), FocusDirection.Down)
        assertEquals(
            listOf(
                Target.EmptyCell(0, 1),
                Target.EmptyCell(1, 1),
                Target.Primary("deep")
            ),
            candidates
        )
    }

    @Test fun everyLandingIsAPrimaryOrEmptyCellNeverAContainer() {
        // The #173 regression in one assertion: traversal
        // targets are tile primaries / empty cells only.
        // A full sweep of the grid must never produce a
        // target that is not one of those two, and every
        // Primary must name a real tile.
        val grid = pagesGrid()
        val starts = listOf(
            Selection.TileSel("jbi"), Selection.TileSel("clock"),
            Selection.TileSel("photo"), Selection.TileSel("game"),
            Selection.TileSel("app"), Selection.CellSel(0, 5),
            Selection.CellSel(11, 0)
        )
        val dirs = listOf(
            FocusDirection.Left, FocusDirection.Right,
            FocusDirection.Up, FocusDirection.Down
        )
        for (start in starts) {
            for (dir in dirs) {
                when (val target = grid.step(start, dir)) {
                    is Target.Primary -> {
                        assertTrue(
                            "primary ${target.tileId} must be a real tile",
                            grid.tile(target.tileId) != null
                        )
                        assertTrue(
                            "a step never lands back on its own tile",
                            (start as? Selection.TileSel)?.tileId != target.tileId
                        )
                    }
                    is Target.EmptyCell -> {
                        assertTrue(target.col in 0 until 12)
                        assertTrue(target.row in 0 until 6)
                    }
                    Target.Edge -> Unit
                }
            }
        }
    }
}
