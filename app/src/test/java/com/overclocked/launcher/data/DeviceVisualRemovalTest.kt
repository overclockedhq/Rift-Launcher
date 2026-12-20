package com.overclocked.launcher.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Device-widget removal safety: a stored layout that still
 * contains DEVICE_VISUAL must decode with every other widget
 * intact (the enum value is a tombstone — deleting it would
 * fail the whole list decode and wipe the layout), the decoder
 * must filter the removed type out, and the migration's
 * gap-close must shift the tiles below it up and renumber.
 */
class DeviceVisualRemovalTest {

    private val json = Json { ignoreUnknownKeys = true }

    // Modern stored shape (HomeWidget): the SHOWROOM seed layout
    // — Device 6x2 at row 0, Jump Back In below it at row 3.
    private val modernSeedJson = """
        [
          {"id":"device-visual","type":"DEVICE_VISUAL","label":"Device visual","target":"","position":0,"size":{"widthFraction":1.0,"heightDp":224.0},"gridCol":0,"gridRow":0,"page":0},
          {"id":"jump-back-in","type":"JUMP_BACK_IN","label":"Jump back in","target":"","position":1,"size":{"widthFraction":1.0,"heightDp":112.0},"gridCol":0,"gridRow":3,"page":0},
          {"id":"clock","type":"CLOCK","label":"Clock","target":"","position":2,"size":{"widthFraction":0.5,"heightDp":96.0},"gridCol":0,"gridRow":5,"page":0}
        ]
    """.trimIndent()

    // Pre-v0.1.4 stored shape (HomeWidgetLegacy, stepped sizes).
    private val legacyJson = """
        [
          {"id":"device-visual","type":"DEVICE_VISUAL","label":"Device visual","target":"","position":0,"size":"L"},
          {"id":"clock","type":"CLOCK","label":"Clock","target":"","position":1,"size":"M"}
        ]
    """.trimIndent()

    // Lock-screen stored shape: same model, same decoder.
    private val lockJson = """
        [
          {"id":"lock-hero","type":"HERO","label":"Now Playing","target":"","position":0,"size":{"widthFraction":1.0,"heightDp":120.0},"gridCol":-1,"gridRow":-1,"page":0},
          {"id":"lock-device","type":"DEVICE_VISUAL","label":"Device visual","target":"","position":1,"size":{"widthFraction":1.0,"heightDp":120.0},"gridCol":-1,"gridRow":-1,"page":0},
          {"id":"lock-battery","type":"STAT","label":"Battery","target":"battery","position":2,"size":{"widthFraction":1.0,"heightDp":120.0},"gridCol":-1,"gridRow":-1,"page":0}
        ]
    """.trimIndent()

    @Test fun tombstoneDecodesAndDecoderFiltersModern() {
        // The tombstone keeps the whole list decodable…
        val unfiltered = decodeHomeWidgetsJsonUnfiltered(modernSeedJson, json)
        assertEquals(listOf("device-visual", "jump-back-in", "clock"), unfiltered.map { it.id })
        // …and the production decoder drops only the Device widget.
        val filtered = decodeHomeWidgetsJson(modernSeedJson, json)
        assertEquals(listOf("jump-back-in", "clock"), filtered.map { it.id })
        assertTrue(filtered.none { it.type == HomeWidgetType.DEVICE_VISUAL })
    }

    @Test fun decoderFiltersLegacyShape() {
        val filtered = decodeHomeWidgetsJson(legacyJson, json)
        assertEquals(listOf("clock"), filtered.map { it.id })
        assertEquals(HomeWidgetType.CLOCK, filtered.single().type)
    }

    @Test fun decoderFiltersLockList() {
        val filtered = decodeHomeWidgetsJson(lockJson, json)
        // The plain Battery stat is filtered too since Dec 19,
        // 2026 (Battery Forecast is the only battery widget;
        // migrateRemoveBatteryStatWidget converts the stored
        // entry — see BatteryStatRemovalTest).
        assertEquals(listOf("lock-hero"), filtered.map { it.id })
    }

    @Test fun decoderToleratesNullAndCorrupt() {
        assertEquals(emptyList<HomeWidget>(), decodeHomeWidgetsJson(null, json))
        assertEquals(emptyList<HomeWidget>(), decodeHomeWidgetsJson("not json", json))
        assertEquals(emptyList<HomeWidget>(), decodeHomeWidgetsJsonUnfiltered(null, json))
    }

    @Test fun gapCloseShiftsSeedLayoutUp() {
        val widgets = decodeHomeWidgetsJsonUnfiltered(modernSeedJson, json)
        val pinned = listOf(
            PinnedItem("pkg.droiddeck", "DroidDeck", 0, TileSize(1f / 6f, 96f), gridCol = 0, gridRow = 4),
            PinnedItem("pkg.eden", "Eden", 1, TileSize(1f / 6f, 96f), gridCol = 1, gridRow = 4)
        )
        val (kept, keptPinned) = closeDeviceVisualGaps(widgets, pinned)
        // Device (rows 0-1) gone: everything at/below row 2 on the
        // page shifts up 2 rows — JBI 3→1, clock 5→3, pins 4→2.
        assertEquals(listOf("jump-back-in", "clock"), kept.map { it.id })
        assertEquals(1, kept.first { it.id == "jump-back-in" }.gridRow)
        assertEquals(3, kept.first { it.id == "clock" }.gridRow)
        assertTrue(keptPinned.all { it.gridRow == 2 })
        // Positions renumbered in reading order.
        assertEquals(listOf(0, 1), kept.map { it.position })
        assertEquals(listOf(0, 1), keptPinned.map { it.position })
    }

    @Test fun gapCloseIsPerPageAndSkipsUnplaced() {
        val widgets = listOf(
            HomeWidget("clock", HomeWidgetType.CLOCK, "Clock", "", 0, TileSize(1f, 96f), gridCol = 0, gridRow = 0, page = 0),
            HomeWidget("device-visual-p1", HomeWidgetType.DEVICE_VISUAL, "Device visual", "", 1, TileSize(1f, 192f), gridCol = 0, gridRow = 0, page = 1),
            HomeWidget("jump-back-in", HomeWidgetType.JUMP_BACK_IN, "Jump back in", "", 2, TileSize(1f, 96f), gridCol = 0, gridRow = 2, page = 1),
            HomeWidget("photo", HomeWidgetType.PHOTO, "Photo", "", 3, TileSize(1f, 96f), gridCol = -1, gridRow = -1, page = 1)
        )
        val (kept, _) = closeDeviceVisualGaps(widgets, emptyList())
        // Page 0 untouched; page 1 JBI shifts up 2 rows; the
        // unplaced photo never moves.
        assertEquals(0, kept.first { it.id == "clock" }.gridRow)
        assertEquals(0, kept.first { it.id == "jump-back-in" }.gridRow)
        assertEquals(-1, kept.first { it.id == "photo" }.gridRow)
        assertTrue(kept.none { it.type == HomeWidgetType.DEVICE_VISUAL })
    }

    @Test fun gapCloseWithoutDeviceIsIdentity() {
        val widgets = listOf(
            HomeWidget("clock", HomeWidgetType.CLOCK, "Clock", "", 0, TileSize(1f, 96f), gridCol = 0, gridRow = 0)
        )
        val pinned = listOf(PinnedItem("pkg.eden", "Eden", 0, TileSize(1f / 6f, 96f), gridCol = 0, gridRow = 1))
        val (kept, keptPinned) = closeDeviceVisualGaps(widgets, pinned)
        assertSame(widgets, kept)
        assertSame(pinned, keptPinned)
    }
}
