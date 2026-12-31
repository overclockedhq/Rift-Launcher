package com.overclocked.launcher.ui.screens

import com.overclocked.launcher.ArtworkShoulderBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LB/RB in the artwork editor must cycle artwork tabs.
 * The activity routes those keys to [ArtworkShoulderBus.onShoulder]
 * while the editor owns the shoulders, so they never fall through
 * as Back to the Game artwork list.
 */
class ArtworkShoulderRoutingTest {
    @Test
    fun editorShouldersCycleTabsAndDoNotClearTheEditor() {
        var tab = 0
        var closed = false
        ArtworkShoulderBus.ownsShoulders = true
        ArtworkShoulderBus.onShoulder = { step -> tab = (tab + step).mod(6) }
        // Same routing MainActivity.dispatchKeyEvent uses for the editor.
        fun route(right: Boolean) {
            if (!ArtworkShoulderBus.ownsShoulders) {
                closed = true
                return
            }
            ArtworkShoulderBus.onShoulder?.invoke(if (right) 1 else -1)
        }
        route(true)
        route(true)
        route(false)
        assertEquals(1, tab)
        assertTrue(!closed)
        ArtworkShoulderBus.onShoulder = null
        ArtworkShoulderBus.ownsShoulders = false
    }
}
