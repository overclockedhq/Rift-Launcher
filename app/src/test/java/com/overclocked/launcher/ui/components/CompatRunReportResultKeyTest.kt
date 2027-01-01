package com.overclocked.launcher.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.CompatReports
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w832dp-h468dp-land")
class CompatRunReportResultKeyTest {
    @get:Rule val compose = createComposeRule()

    private val prepared = CompatReports.Prepared(
        draft = CompatReports.Draft("hades", "Hades", "Switch", "Eden", "dev.eden.eden_emulator", null, 0, null, false),
        siteEmulator = "Eden (stable)",
        version = "",
        device = "AYN Odin 3",
        soc = "CQ8725S",
        ram = "15 GB",
        gpu = "Adreno (TM) 830",
        os = "Android 15",
        driver = "Stock",
        driverChoices = listOf("Stock"),
        settings = emptyMap(),
        needsFolder = null,
        fpsAvg = 60.0,
        fpsPeak = 60.0,
        fpsLow = 60.0,
    )

    @Before
    fun glass() {
        applyLiveTokens(BuiltInThemes.glass)
        RiftThemeLive.pack = BuiltInThemes.glass
        setPrompt(CompatReports.Prompt.Hidden)
    }

    @Test
    fun sentResultBDismisses() {
        val status = CompatReports.Prompt.Status(
            message = "Report sent",
            kind = CompatReports.StatusKind.SENT,
            game = "Hades",
            rating = "Perfect",
            prepared = prepared,
            driver = "Stock",
        )
        setPrompt(status)
        show(status)
        press(AndroidKeyEvent.KEYCODE_BUTTON_B)
        press(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals(CompatReports.Prompt.Hidden, CompatReports.prompt.value)
    }

    @Test
    fun invalidResultDpadAndASelectActions() {
        val status = CompatReports.Prompt.Status(
            message = "Could not send that report",
            kind = CompatReports.StatusKind.INVALID,
            game = "Hades",
            rating = "Perfect",
            notes = "hiccup",
            prepared = prepared,
            driver = "Stock",
        )
        setPrompt(status)
        show(status)
        press(AndroidKeyEvent.KEYCODE_DPAD_LEFT)
        press(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        press(AndroidKeyEvent.KEYCODE_BUTTON_A)
        val prompt = CompatReports.prompt.value
        assertTrue(prompt is CompatReports.Prompt.Ask)
        val ask = prompt as CompatReports.Prompt.Ask
        assertEquals("Perfect", ask.restoreRating)
        assertEquals("hiccup", ask.restoreNotes)
    }

    @Test
    fun invalidResultNotNowDismisses() {
        val status = CompatReports.Prompt.Status(
            message = "Could not send that report",
            kind = CompatReports.StatusKind.INVALID,
            game = "Hades",
            rating = "Playable",
            prepared = prepared,
            driver = "Stock",
        )
        setPrompt(status)
        show(status)
        press(AndroidKeyEvent.KEYCODE_DPAD_LEFT)
        press(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals(CompatReports.Prompt.Hidden, CompatReports.prompt.value)
    }

    private fun show(status: CompatReports.Prompt.Status) {
        compose.setContent {
            CompositionLocalProvider(LocalAccentColor provides Color(0xFFE05C5C)) {
                CompatRunReportAsk(
                    prepared = prepared,
                    onPickDriverFolder = {},
                    onPickConfigFolder = {},
                    result = status,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun press(keyCode: Int) {
        val down = AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, keyCode)
        val up = AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, keyCode)
        compose.onRoot().performKeyPress(KeyEvent(down))
        compose.onRoot().performKeyPress(KeyEvent(up))
        compose.waitForIdle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun setPrompt(prompt: CompatReports.Prompt) {
        val field = CompatReports::class.java.getDeclaredField("_prompt")
        field.isAccessible = true
        (field.get(CompatReports) as MutableStateFlow<CompatReports.Prompt>).value = prompt
    }
}
