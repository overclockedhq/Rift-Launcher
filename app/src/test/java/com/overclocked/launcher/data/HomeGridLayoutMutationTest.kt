package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridLayoutMutationTest {

    private fun widget(
        id: String,
        col: Int,
        row: Int,
        spanCols: Int,
        spanRows: Int,
        type: HomeWidgetType = HomeWidgetType.CLOCK,
        position: Int = 0,
        page: Int = 0
    ) = HomeWidget(
        id = id,
        type = type,
        label = id,
        target = "",
        position = position,
        size = tileSizeForCells(spanCols, spanRows),
        gridCol = col,
        gridRow = row,
        page = page
    )

    private fun pinned(
        pkg: String,
        col: Int,
        row: Int,
        spanCols: Int = 2,
        spanRows: Int = 2,
        position: Int = 0,
        page: Int = 0
    ) = PinnedItem(
        packageName = pkg,
        label = pkg,
        position = position,
        size = tileSizeForCells(spanCols, spanRows),
        gridCol = col,
        gridRow = row,
        page = page
    )

    private fun assertNoOverlap(widgets: List<HomeWidget>, pinned: List<PinnedItem>, page: Int = 0) {
        val occupied = mutableSetOf<Pair<Int, Int>>()
        widgets.filter { it.page == page && it.gridCol >= 0 && it.gridRow >= 0 }.forEach { w ->
            val span = w.size.spanCols()
            val rows = w.size.gridRows()
            assertTrue("Widget ${w.id} exceeds grid right edge", w.gridCol + span <= HOME_GRID_COLUMNS)
            for (c in w.gridCol until w.gridCol + span) {
                for (r in w.gridRow until w.gridRow + rows) {
                    assertTrue("Cell ($c,$r) occupied twice by ${w.id}", occupied.add(c to r))
                }
            }
        }
        pinned.filter { it.page == page && it.gridCol >= 0 && it.gridRow >= 0 }.forEach { p ->
            val span = p.size.spanCols()
            val rows = p.size.gridRows()
            assertTrue("Pinned ${p.packageName} exceeds grid right edge", p.gridCol + span <= HOME_GRID_COLUMNS)
            for (c in p.gridCol until p.gridCol + span) {
                for (r in p.gridRow until p.gridRow + rows) {
                    assertTrue("Cell ($c,$r) occupied twice by ${p.packageName}", occupied.add(c to r))
                }
            }
        }
    }

    @Test
    fun resizeWidget_clampsRightEdgeAndPushesCollidingPinnedDown() {
        val widgets = listOf(widget("clock", col = 8, row = 0, spanCols = 4, spanRows = 2))
        val pinned = listOf(pinned("com.example.app", col = 6, row = 0, spanCols = 2, spanRows = 2))

        // Widen clock to 6 cols: col 8 + 6 > 12, so it clamps to col 6 and pushes pinned app down to row 2.
        val (nextWidgets, nextPinned) = resizeHomeWidgetInLayout(
            widgets = widgets,
            pinned = pinned,
            pageCount = 1,
            id = "clock",
            size = tileSizeForCells(6, 2)
        )

        val resized = nextWidgets.first { it.id == "clock" }
        val pushedPin = nextPinned.first { it.packageName == "com.example.app" }
        assertEquals(6, resized.gridCol)
        assertEquals(0, resized.gridRow)
        assertEquals(6, resized.size.spanCols())
        assertEquals(6, pushedPin.gridCol)
        assertEquals(2, pushedPin.gridRow)
        assertNoOverlap(nextWidgets, nextPinned)
    }

    @Test
    fun resizePinned_keepsPriorityAndPushesCollidingWidgetDown() {
        val widgets = listOf(widget("clock", col = 4, row = 0, spanCols = 4, spanRows = 2))
        val pinned = listOf(pinned("com.example.app", col = 0, row = 0, spanCols = 2, spanRows = 2))

        val (nextWidgets, nextPinned) = resizePinnedItemInLayout(
            widgets = widgets,
            pinned = pinned,
            pageCount = 1,
            packageName = "com.example.app",
            size = tileSizeForCells(6, 2)
        )

        val resizedPin = nextPinned.first { it.packageName == "com.example.app" }
        val pushedClock = nextWidgets.first { it.id == "clock" }
        assertEquals(0, resizedPin.gridCol)
        assertEquals(0, resizedPin.gridRow)
        assertEquals(6, resizedPin.size.spanCols())
        assertEquals(2, pushedClock.gridRow)
        assertNoOverlap(nextWidgets, nextPinned)
    }

    @Test
    fun resizeDriveModes_capsAt8x3() {
        val widgets = listOf(
            widget("drive", col = 0, row = 0, spanCols = 8, spanRows = 3, type = HomeWidgetType.DRIVE_MODES)
        )
        val (nextWidgets, _) = resizeHomeWidgetInLayout(
            widgets = widgets,
            pinned = emptyList(),
            pageCount = 1,
            id = "drive",
            size = tileSizeForCells(10, 5)
        )
        val resized = nextWidgets.first()
        assertEquals(8, resized.size.spanCols())
        assertEquals(3, resized.size.gridRows())
    }

    @Test
    fun movePinnedOntoWidget_swapsAcrossListsWithoutOverlap() {
        val widgets = listOf(widget("clock", col = 4, row = 0, spanCols = 2, spanRows = 2))
        val pinned = listOf(pinned("com.example.app", col = 0, row = 0, spanCols = 2, spanRows = 2))

        val (nextWidgets, nextPinned) = movePinnedItemInLayout(
            widgets = widgets,
            pinned = pinned,
            pageCount = 1,
            packageName = "com.example.app",
            newCol = 4,
            newRow = 0
        )

        val movedPin = nextPinned.first()
        val swappedWidget = nextWidgets.first()
        assertEquals(4, movedPin.gridCol)
        assertEquals(0, movedPin.gridRow)
        assertEquals(0, swappedWidget.gridCol)
        assertEquals(0, swappedWidget.gridRow)
        assertNoOverlap(nextWidgets, nextPinned)
    }

    @Test
    fun moveWidgetOntoPinnedAndSecondWidget_swapsLargestAndDeOverlapsAll() {
        val widgets = listOf(
            widget("big", col = 0, row = 2, spanCols = 6, spanRows = 2, position = 0),
            widget("small", col = 4, row = 0, spanCols = 2, spanRows = 2, position = 1)
        )
        val pinned = listOf(
            pinned("com.example.app", col = 0, row = 0, spanCols = 4, spanRows = 2, position = 0)
        )

        // Move big (6x2) to (0,0): overlaps pinned (4x2, area 8) and small (2x2, area 4).
        val (nextWidgets, nextPinned) = moveHomeWidgetInLayout(
            widgets = widgets,
            pinned = pinned,
            pageCount = 1,
            id = "big",
            newCol = 0,
            newRow = 0
        )

        val movedBig = nextWidgets.first { it.id == "big" }
        val swappedPin = nextPinned.first { it.packageName == "com.example.app" }
        assertEquals(0, movedBig.gridCol)
        assertEquals(0, movedBig.gridRow)
        assertEquals(0, swappedPin.gridCol)
        assertEquals(2, swappedPin.gridRow)
        assertNoOverlap(nextWidgets, nextPinned)
    }
}
