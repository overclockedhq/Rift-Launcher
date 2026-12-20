package com.overclocked.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Battery small-form status (Chris, Dec 20, 2026,
 * Bug 11): small footprints show percent plus a
 * condensed forecast line — time left, time to full,
 * watts when known, or the honest still-learning
 * state — never just "39%".
 */
class BatteryCondensedStatusTest {

    @Test fun dischargingShowsTimeLeft() {
        assertEquals("~3h 12m left", batteryCondensedStatus(false, 192, null, null))
        assertEquals("~45m left", batteryCondensedStatus(false, 45, null, null))
    }

    @Test fun learningShowsCondensedLearningState() {
        assertEquals("Learning drain", batteryCondensedStatus(false, null, null, null))
    }

    @Test fun chargingShowsTimeToFullAndWatts() {
        assertEquals(
            "Full in ~1h 5m · 12.5W",
            batteryCondensedStatus(true, null, 65, 12.5f)
        )
        assertEquals("Full in ~30m", batteryCondensedStatus(true, null, 30, null))
    }

    @Test fun chargingWithoutEstimateStillSaysCharging() {
        assertEquals("Charging · 9.0W in", batteryCondensedStatus(true, null, null, 9f))
        assertEquals("Charging", batteryCondensedStatus(true, null, null, null))
    }
}
