package com.overclocked.launcher.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plain Battery widget removal safety (Dec 19, 2026): a stored
 * layout with STAT/battery widgets must decode with every other
 * widget intact, the production decoder must hide the battery
 * stat, and the migration conversion must turn it into Battery
 * Forecast at the same size/cell/page — dropping (with the gap
 * closed) only when the page already carries a Forecast.
 */
class BatteryStatRemovalTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val homeJson = """
        [
          {"id":"battery-stat","type":"STAT","label":"Battery","target":"battery","position":0,"size":{"widthFraction":0.33333334,"heightDp":192.0},"gridCol":0,"gridRow":0,"page":0},
          {"id":"clock","type":"CLOCK","label":"Clock","target":"","position":1,"size":{"widthFraction":0.6666667,"heightDp":192.0},"gridCol":2,"gridRow":0,"page":0},
          {"id":"jump-back-in","type":"JUMP_BACK_IN","label":"Jump back in","target":"","position":2,"size":{"widthFraction":0.6666667,"heightDp":192.0},"gridCol":0,"gridRow":2,"page":0}
        ]
    """.trimIndent()

    @Test fun decoderFiltersBatteryStat() {
        val unfiltered = decodeHomeWidgetsJsonUnfiltered(homeJson, json)
        assertEquals(listOf("battery-stat", "clock", "jump-back-in"), unfiltered.map { it.id })
        val filtered = decodeHomeWidgetsJson(homeJson, json)
        assertEquals(listOf("clock", "jump-back-in"), filtered.map { it.id })
        assertTrue(filtered.none { it.type == HomeWidgetType.STAT && it.target == "battery" })
    }

    @Test fun convertsInPlaceSameCellAndSize() {
        val widgets = decodeHomeWidgetsJsonUnfiltered(homeJson, json)
        val (converted, _) = convertBatteryStatWidgets(widgets, emptyList())
        val forecast = converted.first { it.id == "battery-stat" }
        assertEquals(HomeWidgetType.BATTERY_FORECAST, forecast.type)
        assertEquals("Battery forecast", forecast.label)
        assertEquals("", forecast.target)
        assertEquals(0, forecast.gridCol)
        assertEquals(0, forecast.gridRow)
        assertEquals(0, forecast.page)
        assertEquals(TileSize(1f / 3f, 192f), forecast.size)
        // Nothing else moved; positions renumbered in reading order.
        assertEquals(2, converted.first { it.id == "clock" }.gridCol)
        assertEquals(2, converted.first { it.id == "jump-back-in" }.gridRow)
        assertEquals(listOf(0, 1, 2), converted.map { it.position })
    }

    @Test fun dropsDuplicateWhenPageHasForecastAndClosesGap() {
        val widgets = listOf(
            HomeWidget("forecast", HomeWidgetType.BATTERY_FORECAST, "Battery forecast", "", 0, TileSize(2f / 6f, 192f), gridCol = 0, gridRow = 0, page = 0),
            HomeWidget("battery-stat", HomeWidgetType.STAT, "Battery", "battery", 1, TileSize(2f / 6f, 192f), gridCol = 2, gridRow = 0, page = 0),
            HomeWidget("clock", HomeWidgetType.CLOCK, "Clock", "", 2, TileSize(4f / 6f, 192f), gridCol = 0, gridRow = 2, page = 0),
            HomeWidget("battery-p1", HomeWidgetType.STAT, "Battery", "battery", 3, TileSize(2f / 6f, 192f), gridCol = 0, gridRow = 0, page = 1)
        )
        val pinned = listOf(
            PinnedItem("pkg.eden", "Eden", 0, TileSize(1f / 6f, 96f), gridCol = 0, gridRow = 3, page = 0)
        )
        val (converted, keptPinned) = convertBatteryStatWidgets(widgets, pinned)
        // Page 0 already has a Forecast: its battery stat drops
        // and the gap closes (clock 2→0, pin 3→1). Page 1 has
        // no Forecast: its battery stat converts in place.
        assertTrue(converted.none { it.id == "battery-stat" })
        assertEquals(0, converted.first { it.id == "clock" }.gridRow)
        assertEquals(1, keptPinned.single().gridRow)
        val page1 = converted.first { it.id == "battery-p1" }
        assertEquals(HomeWidgetType.BATTERY_FORECAST, page1.type)
        assertEquals(1, page1.page)
        assertEquals(0, page1.gridRow)
    }

    @Test fun secondBatteryStatOnPageDrops() {
        val widgets = listOf(
            HomeWidget("battery-a", HomeWidgetType.STAT, "Battery", "battery", 0, TileSize(2f / 6f, 96f), gridCol = 0, gridRow = 0, page = 0),
            HomeWidget("battery-b", HomeWidgetType.STAT, "Battery", "battery", 1, TileSize(2f / 6f, 96f), gridCol = 2, gridRow = 0, page = 0)
        )
        val (converted, _) = convertBatteryStatWidgets(widgets, emptyList())
        assertEquals(listOf("battery-a"), converted.map { it.id })
        assertEquals(HomeWidgetType.BATTERY_FORECAST, converted.single().type)
    }

    @Test fun lockListConvertsWithoutGrid() {
        val lock = listOf(
            HomeWidget("lock-hero", HomeWidgetType.HERO, "Now Playing", "", 0),
            HomeWidget("lock-battery", HomeWidgetType.STAT, "Battery", "battery", 1)
        )
        val (converted, _) = convertBatteryStatWidgets(lock, emptyList())
        assertEquals(listOf("lock-hero", "lock-battery"), converted.map { it.id })
        assertEquals(
            HomeWidgetType.BATTERY_FORECAST,
            converted.first { it.id == "lock-battery" }.type
        )
        assertEquals(listOf(0, 1), converted.map { it.position })
    }

    @Test fun withoutBatteryStatIsIdentity() {
        val widgets = listOf(
            HomeWidget("clock", HomeWidgetType.CLOCK, "Clock", "", 0, TileSize(1f, 96f), gridCol = 0, gridRow = 0),
            HomeWidget("storage-stat", HomeWidgetType.STAT, "Storage", "storage", 1, TileSize(2f / 6f, 96f), gridCol = 0, gridRow = 1)
        )
        val pinned = listOf(PinnedItem("pkg.eden", "Eden", 0, TileSize(1f / 6f, 96f), gridCol = 0, gridRow = 2))
        val (converted, keptPinned) = convertBatteryStatWidgets(widgets, pinned)
        assertSame(widgets, converted)
        assertSame(pinned, keptPinned)
    }
}
