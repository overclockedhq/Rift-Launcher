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
         * One directional step from [selection]. The step
         * scans the adjacent band (the column/row just past
         * the selection's span) in origin-first order and
         * lands on the first occupied cell's primary or the
         * first empty cell in that band.
         */
        fun step(selection: Selection, direction: FocusDirection): Target {
            val (col, row, spanCols, spanRows) = when (selection) {
                is Selection.TileSel -> {
                    val tile = byId[selection.tileId] ?: return Target.Edge
                    intArrayOf(tile.col, tile.row, tile.spanCols, tile.spanRows)
                }
                is Selection.CellSel -> intArrayOf(selection.col, selection.row, 1, 1)
            }
            return when (direction) {
                FocusDirection.Left -> bandTarget(col - 1, row, spanRows, vertical = true)
                FocusDirection.Right -> bandTarget(col + spanCols, row, spanRows, vertical = true)
                FocusDirection.Up -> bandTarget(row - 1, col, spanCols, vertical = false)
                FocusDirection.Down -> bandTarget(row + spanRows, col, spanCols, vertical = false)
                else -> Target.Edge
            }
        }

        /**
         * Scan one adjacent band. For Left/Right the band is
         * a column ([fixed] = column, scan rows
         * [start] until [start]+[length]); for Up/Down it is
         * a row. Occupied cells win over empty cells at the
         * same scan position only by position: the first
         * cell in scan order decides — an occupied cell
         * yields its primary, an empty in-field cell yields
         * the empty-cell stop.
         */
        private fun bandTarget(fixed: Int, start: Int, length: Int, vertical: Boolean): Target {
            if (vertical) {
                if (fixed !in 0 until columns) return Target.Edge
                for (row in start until start + length) {
                    if (row < 0) continue
                    ownerAt(fixed, row)?.let { return Target.Primary(it.id) }
                    if (row < emptyRowCount) return Target.EmptyCell(fixed, row)
                }
                return Target.Edge
            }
            if (fixed < 0) return Target.Edge
            for (col in start until start + length) {
                if (col !in 0 until columns) continue
                ownerAt(col, fixed)?.let { return Target.Primary(it.id) }
                if (fixed < emptyRowCount) return Target.EmptyCell(col, fixed)
            }
            return Target.Edge
        }
    }
}
