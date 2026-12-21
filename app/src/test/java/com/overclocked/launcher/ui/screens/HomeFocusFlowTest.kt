package com.overclocked.launcher.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.components.DriveModeUi
import com.overclocked.launcher.ui.components.FOCUS_LOST_PREFIX
import com.overclocked.launcher.ui.components.FocusedHomeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies D-pad focus movement on the main Home screen does not trap
 * focus on the top widget wrapper or page container across SCROLL_DOWN
 * and PAGES modes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land")
class HomeFocusFlowTest {
    @get:Rule val compose = createComposeRule()

    private fun sampleGames() = listOf(
        GameEntry(
            id = "g1",
            title = "Chrono Trigger",
            system = GameSystem.SNES,
            emulatorOptions = listOf("RetroArch")
        ),
        GameEntry(
            id = "g2",
            title = "Super Metroid",
            system = GameSystem.SNES,
            emulatorOptions = listOf("RetroArch")
        )
    )

    private fun sampleDriveModeUi() = DriveModeUi(
        status = ClusterTune.Status.NotInstalled,
        currentMode = null,
        applying = false,
        note = null,
        showInstallAction = false,
        showOpenAction = false,
        onApply = {},
        onOpenClusterTune = {},
        onInstallClusterTune = {}
    )

    private fun sampleWidgets() = listOf(
        HomeWidget(
            id = "jbi",
            type = HomeWidgetType.JUMP_BACK_IN,
            label = "Jump back in",
            target = "",
            position = 0,
            size = TileSize(1f, 384f),
            gridCol = 0,
            gridRow = 0
        ),
        HomeWidget(
            id = "clock",
            type = HomeWidgetType.CLOCK,
            label = "Clock",
            target = "",
            position = 1,
            size = TileSize(0.31f, 110f),
            gridCol = 0,
            gridRow = 4
        )
    )

    private fun pressDpad(keyCode: Int) {
        val down = AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, keyCode)
        val up = AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, keyCode)
        compose.onRoot().performKeyPress(androidx.compose.ui.input.key.KeyEvent(down))
        compose.onRoot().performKeyPress(androidx.compose.ui.input.key.KeyEvent(up))
        compose.waitForIdle()
    }

    @Test
    fun scrollDown_statsStripDownLandsOnPlayPillAndLeavesTopWidget() {
        var focusedWidgetId: String? = null
        val entryClaims = mutableMapOf<Int, () -> Boolean>()
        val dirHandlers = mutableMapOf<Int, (FocusDirection) -> Boolean>()

        compose.setContent {
            val focusManager = LocalFocusManager.current
            Box(
                modifier = Modifier
                    .size(960.dp, 540.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val dir = when (event.nativeKeyEvent.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> FocusDirection.Down
                            AndroidKeyEvent.KEYCODE_DPAD_UP -> FocusDirection.Up
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> FocusDirection.Left
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> FocusDirection.Right
                            else -> return@onPreviewKeyEvent false
                        }
                        if (dirHandlers[0]?.invoke(dir) == true) return@onPreviewKeyEvent true
                        focusManager.moveFocus(dir)
                    }
            ) {
                UnifiedHomeScreen(
                    games = sampleGames(),
                    pinnedItems = emptyList(),
                    widgets = sampleWidgets(),
                    apps = emptyList(),
                    playtime = emptyMap(),
                    jumpBackInGame = sampleGames().first(),
                    jumpBackInRanked = sampleGames(),
                    driveModeUi = sampleDriveModeUi(),
                    statsStripVisible = true,
                    driveModeVisible = false,
                    onLaunchApp = {},
                    onOpenLibrary = {},
                    onLaunchGame = {},
                    onFocusedItem = { item ->
                        val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                            ?.removePrefix(FOCUS_LOST_PREFIX)
                        if (lost != null) {
                            if (focusedWidgetId == lost) focusedWidgetId = null
                        } else {
                            focusedWidgetId = item?.widgetId
                        }
                    },
                    onRegisterEntryClaim = { claim ->
                        if (claim == null) entryClaims.remove(0) else entryClaims[0] = claim
                    },
                    onRegisterDirectionHandler = { handler ->
                        if (handler == null) dirHandlers.remove(0) else dirHandlers[0] = handler
                    }
                )
            }
        }

        compose.waitForIdle()
        assertTrue("Entry claim should succeed", entryClaims[0]?.invoke() == true)
        compose.waitForIdle()
        assertEquals("jbi", focusedWidgetId)
        compose.onNodeWithText("Play").assertIsFocused()

        // Navigate up onto StatsStrip, then back down into Jump Back In.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertTrue(
            "Expected focus on stats strip, got $focusedWidgetId",
            focusedWidgetId?.startsWith("stat:") == true
        )

        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(
            "Pressing Down from StatsStrip must land inside Jump Back In, not stay stuck on wrapper",
            "jbi",
            focusedWidgetId
        )

        // Pressing Right moves across inner controls inside Jump Back In.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("jbi", focusedWidgetId)
        compose.onNodeWithText("Game details").assertIsFocused()

        // Pressing Down exits the top widget to the Clock widget below.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(
            "Pressing Down must leave top widget and reach Clock below",
            "clock",
            focusedWidgetId
        )

        // Pressing Up returns from Clock to Jump Back In.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertEquals("jbi", focusedWidgetId)
    }

    @Test
    fun pagesMode_doesNotTrapFocusOnPageBoxAndNavigatesOffTopWidget() {
        var focusedWidgetId: String? = null
        var currentPage by mutableIntStateOf(0)
        val entryClaims = mutableMapOf<Int, () -> Boolean>()
        val dirHandlers = mutableMapOf<Int, (FocusDirection) -> Boolean>()
        val pages = listOf(
            HomePage("p0", "Main"),
            HomePage("p1", "Second")
        )
        val page0Widgets = sampleWidgets()
        val page1Widgets = listOf(
            HomeWidget(
                id = "p1_clock",
                type = HomeWidgetType.CLOCK,
                label = "Clock 2",
                target = "",
                position = 0,
                size = TileSize(0.31f, 110f),
                gridCol = 0,
                gridRow = 0,
                page = 1
            )
        )

        compose.setContent {
            val focusManager = LocalFocusManager.current
            Box(
                modifier = Modifier
                    .size(960.dp, 540.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val dir = when (event.nativeKeyEvent.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> FocusDirection.Down
                            AndroidKeyEvent.KEYCODE_DPAD_UP -> FocusDirection.Up
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> FocusDirection.Left
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> FocusDirection.Right
                            else -> return@onPreviewKeyEvent false
                        }
                        if (dirHandlers[currentPage]?.invoke(dir) == true) return@onPreviewKeyEvent true
                        focusManager.moveFocus(dir)
                    }
            ) {
                HomePagesHost(
                    mode = HomeLayoutMode.PAGES,
                    pages = pages,
                    currentPage = currentPage,
                    onPageChange = { currentPage = it },
                    editing = false,
                    pageDirectionHandler = { page, dir ->
                        dirHandlers[page]?.invoke(dir) == true
                    },
                    onAddPage = {},
                    onDeletePage = {},
                    pageContent = { page ->
                        val pageWidgets = if (page == 0) page0Widgets else page1Widgets
                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = emptyList(),
                            widgets = pageWidgets,
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = true,
                            driveModeVisible = false,
                            verticalScrollEnabled = false,
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {},
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onRegisterEntryClaim = { claim ->
                                if (claim == null) entryClaims.remove(page) else entryClaims[page] = claim
                            },
                            onRegisterDirectionHandler = { handler ->
                                if (handler == null) dirHandlers.remove(page) else dirHandlers[page] = handler
                            }
                        )
                    }
                )
            }
        }

        compose.waitForIdle()
        assertTrue("Page 0 entry claim should succeed", entryClaims[0]?.invoke() == true)
        compose.waitForIdle()
        assertEquals("jbi", focusedWidgetId)
        compose.onNodeWithText("Play").assertIsFocused()

        // Move Down to Clock on Page 0 (must not trap on pageBox or contentFocus).
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("clock", focusedWidgetId)

        // Move Up back to top widget, then Up to StatsStrip, then Down back to top widget.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertEquals("jbi", focusedWidgetId)
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertTrue(focusedWidgetId?.startsWith("stat:") == true)
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertNotNull(focusedWidgetId)
        assertEquals("jbi", focusedWidgetId)
    }

    @Test
    fun pagesMode_singleControlTopWidgetMovesAcrossGridAndStatsStrip() {
        var focusedWidgetId: String? = null
        var currentPage by mutableIntStateOf(0)
        val entryClaims = mutableMapOf<Int, () -> Boolean>()
        val dirHandlers = mutableMapOf<Int, (FocusDirection) -> Boolean>()
        val pages = listOf(HomePage("p0", "Main"))
        val page0Widgets = listOf(
            HomeWidget(
                id = "top_clock",
                type = HomeWidgetType.CLOCK,
                label = "Clock",
                target = "",
                position = 0,
                size = TileSize(4f / 12f, 96f),
                gridCol = 0,
                gridRow = 0
            ),
            HomeWidget(
                id = "right_playtime",
                type = HomeWidgetType.PLAYTIME,
                label = "Playtime",
                target = "",
                position = 1,
                size = TileSize(4f / 12f, 96f),
                gridCol = 4,
                gridRow = 0
            ),
            HomeWidget(
                id = "bottom_clock_two",
                type = HomeWidgetType.CLOCK,
                label = "Clock 2",
                target = "",
                position = 2,
                size = TileSize(4f / 12f, 96f),
                gridCol = 0,
                gridRow = 1
            )
        )

        compose.setContent {
            val focusManager = LocalFocusManager.current
            Box(
                modifier = Modifier
                    .size(960.dp, 540.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val dir = when (event.nativeKeyEvent.keyCode) {
                            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> FocusDirection.Down
                            AndroidKeyEvent.KEYCODE_DPAD_UP -> FocusDirection.Up
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> FocusDirection.Left
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> FocusDirection.Right
                            else -> return@onPreviewKeyEvent false
                        }
                        if (dirHandlers[currentPage]?.invoke(dir) == true) return@onPreviewKeyEvent true
                        focusManager.moveFocus(dir)
                    }
            ) {
                HomePagesHost(
                    mode = HomeLayoutMode.PAGES,
                    pages = pages,
                    currentPage = currentPage,
                    onPageChange = { currentPage = it },
                    editing = false,
                    pageDirectionHandler = { page, dir ->
                        dirHandlers[page]?.invoke(dir) == true
                    },
                    onAddPage = {},
                    onDeletePage = {},
                    pageContent = { page ->
                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = emptyList(),
                            widgets = if (page == 0) page0Widgets else emptyList(),
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = true,
                            driveModeVisible = false,
                            verticalScrollEnabled = false,
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {},
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onRegisterEntryClaim = { claim ->
                                if (claim == null) entryClaims.remove(page) else entryClaims[page] = claim
                            },
                            onRegisterDirectionHandler = { handler ->
                                if (handler == null) dirHandlers.remove(page) else dirHandlers[page] = handler
                            }
                        )
                    }
                )
            }
        }

        compose.waitForIdle()
        assertTrue("Page 0 entry claim should succeed", entryClaims[0]?.invoke() == true)
        compose.waitForIdle()
        assertEquals("top_clock", focusedWidgetId)

        // Single-control top widget must move horizontally and vertically across grid neighbors.
        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("right_playtime", focusedWidgetId)

        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("top_clock", focusedWidgetId)

        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("bottom_clock_two", focusedWidgetId)

        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertEquals("top_clock", focusedWidgetId)

        pressDpad(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertTrue(focusedWidgetId?.startsWith("stat:") == true)
    }
}
