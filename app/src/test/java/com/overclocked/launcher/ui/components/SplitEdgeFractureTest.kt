package com.overclocked.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitEdgeFractureTest {
    @Test
    fun moonlightHeroMatchesPrototypeFingerprint() {
        val rand = SplitEdgeFracture.rng("Moonlight")
        assertEquals(0.91512381f, rand(), 0.000001f)
        assertEquals(0.53684950f, rand(), 0.000001f)
        assertEquals(0.82034893f, rand(), 0.000001f)
        assertEquals(0.66412313f, rand(), 0.000001f)
        val tier = SplitEdgeFracture.tier(SplitEdgeFracture.TierName.HERO, 1f)
        val geo = SplitEdgeFracture.generate(1744f, 408f, 12f, tier, "Moonlight", 1f)
        assertEquals(34, geo.lines.size)
        assertEquals(10, geo.shards.size)
        assertEquals(4283.398f, geo.perimeter.total, 0.05f)
        assertEquals(13, geo.lines[0].points.size)
        assertEquals(4.7048f, geo.lines[0].widths[1], 0.01f)
        assertEquals(0.0300f, geo.lines[0].start, 0.0002f)
        assertEquals(3.515f, geo.lines[0].points[0].x, 0.01f)
        assertEquals(3.515f, geo.lines[0].points[0].y, 0.01f)
        assertEquals(-11.540f, geo.shards[0].pts[0].x, 0.02f)
        assertEquals(-16.225f, geo.shards[0].pts[0].y, 0.02f)
    }
}
