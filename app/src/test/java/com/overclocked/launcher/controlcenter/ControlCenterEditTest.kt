package com.overclocked.launcher.controlcenter

import android.app.Application
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Build 35: edit mode runs on the controller's own cursor (an overlay window has no Compose
 * focus). Covers entering edit mode, moving a section and a tile, saving with A, and reloading
 * the saved order from storage.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ControlCenterEditTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var c: ControlCenterController

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        // The store is shared across tests in this JVM: start each one from the default layout.
        runBlocking { CcRepository(app).update { CcConfig() } }
        scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
        c = ControlCenterController(app, scope, {}) {}
        c.start()
        // start() loads the stored layout (tiles) on the DataStore thread; wait for it.
        val deadline = System.currentTimeMillis() + 10_000
        while (c.ui.tiles.isEmpty() && System.currentTimeMillis() < deadline) {
            shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20)
        }
        assertTrue("layout loaded", c.ui.tiles.isNotEmpty())
    }

    @After fun tearDown() { scope.cancel() }

    private fun key(code: Int, down: Boolean = true) = KeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code)
    private fun press(code: Int) { c.handleEditKey(key(code)); c.handleEditKey(key(code, false)) }

    private fun saved(until: (CcConfig) -> Boolean): CcConfig {
        val deadline = System.currentTimeMillis() + 10_000
        var cfg = CcConfig()
        while (System.currentTimeMillis() < deadline) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            // A fresh repository over the same store: what the next panel open would load.
            cfg = runBlocking { withTimeout(2_000) { CcRepository(app).config.first() } }
            if (until(cfg)) return cfg
            Thread.sleep(50)
        }
        return cfg
    }

    @Test fun yEntersEditModeWithTheCursorOnTheFirstBlock() {
        c.enterEdit()
        assertEquals(CcView.EDIT, c.ui.view)
        assertEquals("RAM", c.ui.editHighlight)
        // d-pad walks blocks, then tiles
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("BATTERY", c.ui.editHighlight)
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        assertEquals(CcConfig().tileIds.first().name, c.ui.editHighlight.takeIf { it in TileId.entries.map { t -> t.name } })
    }

    @Test fun holdingYMovesASectionAndASavesTheOrder() {
        c.enterEdit()
        repeat(2) { press(KeyEvent.KEYCODE_DPAD_DOWN) }       // RAM, BATTERY, PERF
        assertEquals("PERF", c.ui.editHighlight)
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y))        // hold
        assertEquals(CcSection.PERF, c.ui.pickedSection)
        press(KeyEvent.KEYCODE_DPAD_UP)                        // PERF moves above BATTERY
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y, false)) // release
        assertNull(c.ui.pickedSection)
        val expected = listOf(CcSection.RAM, CcSection.PERF, CcSection.BATTERY, CcSection.FAN, CcSection.CLUSTER)
        assertEquals(expected, c.ui.config.orderedSections)

        press(KeyEvent.KEYCODE_BUTTON_A)                       // A saves
        assertEquals(CcView.OPEN, c.ui.view)
        assertEquals(expected, saved { it.orderedSections == expected }.orderedSections)
    }

    @Test fun holdingYMovesATileAndTheTileOrderReloads() {
        c.enterEdit()
        repeat(5) { press(KeyEvent.KEYCODE_DPAD_DOWN) }        // first tile
        val first = c.ui.tiles.first().id
        val second = c.ui.tiles[1].id
        assertEquals(first.name, c.ui.editHighlight)
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y, false))
        assertEquals(second, c.ui.tiles.first().id)
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_START))    // Start saves too
        val cfg = saved { it.tiles.take(2) == listOf(second.name, first.name) }
        assertEquals(listOf(second.name, first.name), cfg.tiles.take(2))
    }

    @Test fun aWhilePickedDoesNotSaveAndBCancels() {
        c.enterEdit()
        val before = c.ui.config
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y))        // pick RAM
        assertNotNull("picked section", c.ui.pickedSection)
        press(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(CcView.EDIT, c.ui.view)                   // still editing while something is held
        c.handleEditKey(key(KeyEvent.KEYCODE_BUTTON_Y, false))
        press(KeyEvent.KEYCODE_DPAD_DOWN); press(KeyEvent.KEYCODE_BUTTON_X) // remove BATTERY
        assertTrue("hidden=${c.ui.config.hiddenSections} cursor=${c.ui.editHighlight}", CcSection.BATTERY.name in c.ui.config.hiddenSections)
        press(KeyEvent.KEYCODE_BUTTON_B)                       // B cancels the whole edit
        assertEquals(CcView.OPEN, c.ui.view)
        assertEquals(before.hiddenSections, c.ui.config.hiddenSections)
    }
}
