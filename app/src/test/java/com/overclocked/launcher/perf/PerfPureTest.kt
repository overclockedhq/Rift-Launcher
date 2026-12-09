package com.overclocked.launcher.perf

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.overclocked.launcher.clustertune.ClusterTune.DriveMode
import com.overclocked.launcher.clustertune.DriveModeRestore
import com.overclocked.launcher.ui.components.millisToNextMinute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Build 37: drive mode restore, refresh rate pick and clock tick math (no Compose rule needed). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerfPureTest {
    private lateinit var app: Application
    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("rift_drive_restore", 0).edit().clear().commit()
    }

    // ---- Section 1: drive mode restore ----
    @Test fun gameLaunchModeIsRestoredWhenTheLauncherReturns() {
        val r = DriveModeRestore(app)
        r.arm(before = DriveMode.BEAST, applied = DriveMode.CHILL)
        assertTrue(r.pending)
        assertEquals(DriveMode.BEAST, r.consume(live = DriveMode.CHILL))
        assertFalse(r.pending)
        assertNull("only restores once", r.consume(DriveMode.CHILL))
    }

    @Test fun restoreLeavesAModeTheUserChangedAlone() {
        val r = DriveModeRestore(app)
        r.arm(DriveMode.BEAST, DriveMode.CHILL)
        assertNull("user moved it to Sport meanwhile", r.consume(DriveMode.SPORT))
        r.arm(DriveMode.BEAST, DriveMode.CHILL)
        assertNull("custom or unknown live mode", r.consume(null))
    }

    @Test fun unknownPreviousModeFallsBackToStockAndEarliestBeforeWins() {
        val r = DriveModeRestore(app)
        r.arm(null, DriveMode.CHILL)
        assertEquals(DriveMode.BEAST, r.consume(DriveMode.CHILL))
        r.arm(DriveMode.BALANCED, DriveMode.CHILL)
        r.arm(DriveMode.CHILL, DriveMode.SPORT) // second game launched before returning
        assertEquals(DriveMode.BALANCED, r.consume(DriveMode.SPORT))
    }

    @Test fun nothingPendingMeansNothingToRestore() {
        val r = DriveModeRestore(app)
        assertFalse(r.pending)
        assertNull(r.consume(DriveMode.CHILL))
        r.arm(DriveMode.CHILL, DriveMode.CHILL)
        assertNull("same mode, nothing to put back", r.consume(DriveMode.CHILL))
    }

    // ---- Section 2: refresh rate ----
    @Test fun picksTheFastestModeAtTheCurrentResolution() {
        val cur = RefreshRate.Mode(1, 1920, 1080, 60f)
        val modes = listOf(cur, RefreshRate.Mode(2, 1920, 1080, 120f), RefreshRate.Mode(3, 1280, 720, 144f), RefreshRate.Mode(4, 1920, 1080, 90f))
        assertEquals(2, RefreshRate.pickBest(cur, modes)?.id)
        assertEquals("keeps the current mode when it is already the fastest", 1, RefreshRate.pickBest(cur, listOf(cur))?.id)
        assertNull(RefreshRate.pickBest(cur, listOf(RefreshRate.Mode(9, 800, 600, 120f))))
    }

    // ---- Section 4: clock wakes once a minute ----
    @Test fun clockTicksOnMinuteBoundaries() {
        assertEquals(60_000L, millisToNextMinute(0))
        assertEquals(1L, millisToNextMinute(59_999))
        assertEquals(30_000L, millisToNextMinute(90_000))
    }

}
