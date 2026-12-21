package com.overclocked.launcher.ui.components

import androidx.compose.ui.focus.FocusDirection

/**
 * R3 hotfix (Dec 20, 2026): pure home-grid traversal model.
 *
 * Why this exists: PR #173 pointed Compose directional
 * overrides (focusProperties left/right/up/down) at each
 * tile's content *group* requester. Compose's moveFocus
 * consults the focused node's merged properties and, on a
 * non-Default override, requests focus on that requester —
 * and requesting focus on a focusGroup node whose enter is
 * Default grants focus to the group node itself (verified
 * against Compose 1.7 FocusTransactionsKt.grantFocus:
 * canFocus=false only excludes a node from spatial search
 * candidates, never from direct requests). D-pad therefore
 * walked invisible group nodes tile to tile: no card ever
 * took focus, no ring, A dead.
 *
 * The fix delivers traversal as explicit claims on each
 * tile's primary focusable (the card, or Jump Back In's
 * Play pill), computed by this pure model so the walk is
 * unit-testable without a device. The model only ever
 * returns primary targets or empty cells — never groups.
 */
object HomeGridNav {

    /** One placed tile: origin cell + span in cells. */
    data class Tile(
        val id: String,
        val col: Int,
        val row: Int,
        val spanCols: Int,
        val spanRows: Int
    ) {
        fun covers(col: Int, row: Int): Boolean =
            col in this.col until this.col + spanCols &&
                row in this.row until this.row + spanRows
    }

    /** Where a directional press lands. */
    sealed interface Target {
        /** Focus the tile's primary focusable. */
        data class Primary(val tileId: String) : Target

        /** Focus the empty-cell target at (col, row). */
        data class EmptyCell(val col: Int, val row: Int) : Target

        /**
         * No grid neighbor: the caller falls through to
         * spatial search (stats strip above, dock below,
         * pager edge-flip left/right in Pages mode).
         */
        data object Edge : Target
    }

    /** Current selection: a tile primary or an empty cell. */
    sealed interface Selection {
        data class TileSel(val tileId: String) : Selection
        data class CellSel(val col: Int, val row: Int) : Selection
    }

    /**
     * The grid: placed tiles plus the empty-cell field.
     * [emptyRowCount] is how many rows of empty-cell targets
     * exist (0 disables empty-cell stops, e.g. edit mode).
     */
    class Grid(
        tiles: List<Tile>,
        val columns: Int,
        val emptyRowCount: Int
    ) {
        private val byId: Map<String, Tile> = tiles.associateBy { it.id }
        private val tiles: List<Tile> = tiles

        fun tile(id: String): Tile? = byId[id]

        fun ownerAt(col: Int, row: Int): Tile? =
            tiles.firstOrNull { it.covers(col, row) }

        /**
         * Entry target for a page/section claim: the restored
         * tile's primary when it still exists on this grid,
         * else the topmost-leftmost tile primary, else the
         * first empty cell, else Edge (nothing to claim).
         */
        fun entryTarget(restoredTileId: String?): Target {
            if (restoredTileId != null && byId.containsKey(restoredTileId)) {
                return Target.Primary(restoredTileId)
            }
            val first = tiles.minWithOrNull(compareBy({ it.row }, { it.col }))
            if (first != null) return Target.Primary(first.id)
            if (emptyRowCount > 0 && columns > 0) return Target.EmptyCell(0, 0)
            return Target.Edge
        }

        /**
         * One directional step from [selection]: the first
         * of [candidates], or Edge when the walk leaves
         * the grid.
         */
        fun step(selection: Selection, direction: FocusDirection): Target =
            candidates(selection, direction).firstOrNull() ?: Target.Edge

        /**
         * Ordered landing candidates for one directional
         * press (round 4, Dec 20): the adjacent band's
         * stops in origin-first scan order, then each
         * further band in the same direction, so a claim
         * that fails on the first stop (requester not yet
         * attached, node not focusable) falls to the next
         * real stop instead of dying into spatial search.
         * Bands beyond the empty field still contribute
         * occupied primaries (scroll-down tiles below a
         * fully empty band stay reachable). Empty when
         * the press leaves the grid (Edge fall-through:
         * stats above, dock below, pager flip sideways).
         */
        fun candidates(selection: Selection, direction: FocusDirection): List<Target> {
            val (col, row, spanCols, spanRows) = when (selection) {
                is Selection.TileSel -> {
                    val tile = byId[selection.tileId] ?: return emptyList()
                    intArrayOf(tile.col, tile.row, tile.spanCols, tile.spanRows)
                }
                is Selection.CellSel -> intArrayOf(selection.col, selection.row, 1, 1)
            }
            val out = mutableListOf<Target>()
            val seenPrimaries = mutableSetOf<String>()
            fun addBand(fixed: Int, start: Int, length: Int, vertical: Boolean) {
                if (vertical) {
                    if (fixed !in 0 until columns) return
                    for (r in start until start + length) {
                        if (r < 0) continue
                        val owner = ownerAt(fixed, r)
                        if (owner != null) {
                            if (seenPrimaries.add(owner.id)) out += Target.Primary(owner.id)
                        } else if (r < emptyRowCount) {
                            out += Target.EmptyCell(fixed, r)
                        }
                    }
                } else {
                    if (fixed < 0) return
                    for (c in start until start + length) {
                        if (c !in 0 until columns) continue
                        val owner = ownerAt(c, fixed)
                        if (owner != null) {
                            if (seenPrimaries.add(owner.id)) out += Target.Primary(owner.id)
                        } else if (fixed < emptyRowCount) {
                            out += Target.EmptyCell(c, fixed)
                        }
                    }
                }
            }
            when (direction) {
                FocusDirection.Left -> for (c in col - 1 downTo 0) addBand(c, row, spanRows, vertical = true)
                FocusDirection.Right -> for (c in col + spanCols until columns) addBand(c, row, spanRows, vertical = true)
                FocusDirection.Up -> for (r in row - 1 downTo 0) addBand(r, col, spanCols, vertical = false)
                FocusDirection.Down -> {
                    // Down scans to the deepest occupied row
                    // (scroll-down grids are unbounded); the
                    // empty field caps empty stops only.
                    val maxRow = maxOf(
                        emptyRowCount - 1,
                        tiles.maxOfOrNull { it.row + it.spanRows - 1 } ?: -1
                    )
                    for (r in row + spanRows..maxRow) addBand(r, col, spanCols, vertical = false)
                }
                else -> Unit
            }
            return out
        }

        /**
         * Every stop in reading order (row-major): tile
         * primaries first by position, then empty cells.
         * Entry/landing fallback chain — a claim that
         * cannot land on its first choice lands on the
         * first claimable stop of THIS grid, never on
         * another page's tile.
         */
        fun readingOrderTargets(): List<Target> {
            val out = mutableListOf<Target>()
            tiles.sortedWith(compareBy({ it.row }, { it.col })).forEach {
                out += Target.Primary(it.id)
            }
            if (emptyRowCount > 0) {
                for (r in 0 until emptyRowCount) {
                    for (c in 0 until columns) {
                        if (ownerAt(c, r) == null) out += Target.EmptyCell(c, r)
                    }
                }
            }
            return out
        }

        /**
         * Where Up from the dock lands (round 4): the
         * bottom-most stop nearest [colHint] — the tile
         * with the greatest bottom edge (ties: nearest
         * center column), else the bottom row's empty
         * cell nearest the hint, else Edge. Never the
         * entry target: dock return must re-enter at the
         * bottom of the grid Chris came from.
         */
        fun dockReturnTarget(colHint: Int): Target {
            val bottomTile = tiles.maxWithOrNull(
                compareBy<Tile> { it.row + it.spanRows }
                    .thenBy { -kotlin.math.abs(it.col + it.spanCols / 2 - colHint) }
            )
            if (bottomTile != null) return Target.Primary(bottomTile.id)
            if (emptyRowCount > 0 && columns > 0) {
                return Target.EmptyCell(colHint.coerceIn(0, columns - 1), emptyRowCount - 1)
            }
            return Target.Edge
        }
    }

    /**
     * First candidate a claim can actually land on
     * (round 4): [isClaimable] reports whether the
     * target's requester exists and is attached to a
     * focusable node. A dead first candidate (the
     * round-4 confinement: one unattached primary
     * swallowed every Down press) falls to the next.
     */
    fun firstClaimable(
        candidates: List<Target>,
        isClaimable: (Target) -> Boolean
    ): Target? = candidates.firstOrNull(isClaimable)
}
