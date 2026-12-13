package com.overclocked.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** 0.5.6: Quick toggles brightness chip steps. */
class QuickTogglesTest {

    @Test fun cyclesThroughStepsAndWraps() {
        assertEquals(25, nextBrightnessStep(10))
        assertEquals(50, nextBrightnessStep(25))
        assertEquals(75, nextBrightnessStep(50))
        assertEquals(100, nextBrightnessStep(75))
        assertEquals(25, nextBrightnessStep(100))
    }

    @Test fun betweenStepsMovesToNextStepAbove() {
        assertEquals(75, nextBrightnessStep(60))
        assertEquals(75, nextBrightnessStep(74))
        assertEquals(100, nextBrightnessStep(90))
    }

    @Test fun nearTopWrapsInsteadOfSticking() {
        assertEquals(25, nextBrightnessStep(99))
    }
}
