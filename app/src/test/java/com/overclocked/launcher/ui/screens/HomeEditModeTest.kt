package com.overclocked.launcher.ui.screens

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.PinnedItem
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.homeGridMetrics
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.ui.components.DriveModeUi
import com.overclocked.launcher.ui.components.FOCUS_LOST_PREFIX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies Home edit mode D-pad navigation (especially moving Down off
 * Jump Back In and other widgets/apps), controller pickup/move/drop, and
 * controller resize (both horizontal and vertical) without focus trapping.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land")
class HomeEditModeTest {
    @get:Rule val compose = createComposeRule()

    private fun sampleGames() = listOf(
        GameEntry(
            id = "g1",
            title = "Chrono Trigger",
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
            size = tileSizeForCells(12, 3),
            gridCol = 0,
            gridRow = 0
        ),
        HomeWidget(
            id = "clock",
            type = HomeWidgetType.CLOCK,
            label = "Clock",
            target = "",
            position = 1,
            size = tileSizeForCells(4, 2),
            gridCol = 0,
            gridRow = 3
        )
    )

    private fun samplePinned() = listOf(
        PinnedItem(
            packageName = "com.example.retroarch",
            label = "RetroArch",
            position = 0,
            size = tileSizeForCells(2, 2),
            gridCol = 4,
            gridRow = 3
        )
    )

    private fun pressKey(keyCode: Int) {
        val down = AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, keyCode)
        val up = AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, keyCode)
        compose.onRoot().performKeyPress(androidx.compose.ui.input.key.KeyEvent(down))
        compose.onRoot().performKeyPress(androidx.compose.ui.input.key.KeyEvent(up))
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
    }

    @Test
    fun editMode_dpadDownMovesOffJumpBackInAndBetweenWidgetsAndChrome() {
        var focusedWidgetId: String? = null
        var chromeFocused = false
        var editing by mutableStateOf(false)
        val entryClaims = mutableMapOf<Int, () -> Boolean>()
        val dirHandlers = mutableMapOf<Int, (FocusDirection) -> Boolean>()

        compose.setContent {
            val focusManager = LocalFocusManager.current
            val chromeFocus = remember { FocusRequester() }
            var lastFrameRequester by remember { mutableStateOf<FocusRequester?>(null) }
            var editFallback by remember { mutableStateOf<(() -> Boolean)?>(null) }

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
                        if (chromeFocused && dir == FocusDirection.Up) {
                            val ok = lastFrameRequester?.let { runCatching { it.requestFocus() }.isSuccess } == true
                            if (!ok) editFallback?.invoke()
                            return@onPreviewKeyEvent true
                        }
                        if (editing) return@onPreviewKeyEvent false
                        if (dirHandlers[0]?.invoke(dir) == true) return@onPreviewKeyEvent true
                        focusManager.moveFocus(dir)
                    }
            ) {
                UnifiedHomeScreen(
                    games = sampleGames(),
                    pinnedItems = samplePinned(),
                    widgets = sampleWidgets(),
                    apps = emptyList(),
                    playtime = emptyMap(),
                    jumpBackInGame = sampleGames().first(),
                    jumpBackInRanked = sampleGames(),
                    driveModeUi = sampleDriveModeUi(),
                    statsStripVisible = false,
                    driveModeVisible = false,
                    editing = editing,
                    editChromeFocusRequester = chromeFocus,
                    onEditFrameFocused = { lastFrameRequester = it },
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
                    },
                    onRegisterEditFallback = { fallback -> editFallback = fallback }
                )

                // Simulate edit bar chrome at bottom of screen.
                if (editing) {
                    Box(
                        modifier = Modifier
                            .size(120.dp, 32.dp)
                            .onFocusChanged { chromeFocused = it.isFocused }
                            .focusRequester(chromeFocus)
                            .focusable()
                    )
                }
            }
        }

        compose.waitForIdle()
        assertTrue(entryClaims[0]?.invoke() == true)
        compose.waitForIdle()
        assertEquals("jbi", focusedWidgetId)

        // Enter edit mode while standing on Jump Back In.
        editing = true
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("jbi", focusedWidgetId)

        // Down from Jump Back In must move off JBI to row 3 (pinned app at col 4 is closest to center 6.0).
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        // Left moves to Clock on row 3, Right returns to pinned app.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("clock", focusedWidgetId)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        // Down from bottom row reaches edit chrome, and Up returns to a widget frame.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue("Expected edit chrome to gain focus from bottom row", chromeFocused)

        pressKey(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertTrue("Expected Up from edit chrome to return to a widget frame", !chromeFocused)
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        // Up returns to Jump Back In.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_UP)
        assertEquals("jbi", focusedWidgetId)
    }

    @Test
    fun editMode_controllerMoveAndResize_persistAndCancelCleanly() {
        var movedWidget: Triple<String, Int, Int>? = null
        var resizedWidget: Pair<String, TileSize>? = null
        var pickedUpId by mutableStateOf<String?>(null)
        var focusedWidgetId: String? = null
        val widgetsState = mutableStateOf(sampleWidgets())

        compose.setContent {
            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                UnifiedHomeScreen(
                    games = sampleGames(),
                    pinnedItems = emptyList(),
                    widgets = widgetsState.value,
                    apps = emptyList(),
                    playtime = emptyMap(),
                    jumpBackInGame = sampleGames().first(),
                    jumpBackInRanked = sampleGames(),
                    driveModeUi = sampleDriveModeUi(),
                    statsStripVisible = false,
                    driveModeVisible = false,
                    editing = true,
                    pickedUpWidgetId = pickedUpId,
                    onPickUpWidget = { pickedUpId = it.id },
                    onDrop = { pickedUpId = null },
                    onMoveWidget = { widget, col, row ->
                        movedWidget = Triple(widget.id, col, row)
                        widgetsState.value = widgetsState.value.map {
                            if (it.id == widget.id) it.copy(gridCol = col, gridRow = row) else it
                        }
                    },
                    onResizeWidget = { widget, size ->
                        resizedWidget = widget.id to size
                        widgetsState.value = widgetsState.value.map {
                            if (it.id == widget.id) it.copy(size = size) else it
                        }
                    },
                    onFocusedItem = { item ->
                        val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                            ?.removePrefix(FOCUS_LOST_PREFIX)
                        if (lost != null) {
                            if (focusedWidgetId == lost) focusedWidgetId = null
                        } else {
                            focusedWidgetId = item?.widgetId
                        }
                    },
                    onLaunchApp = {},
                    onOpenLibrary = {},
                    onLaunchGame = {}
                )
            }
        }

        // autoFocusOnEdit claims the first frame ("jbi").
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("jbi", focusedWidgetId)

        // Move Down to Clock (col=0, row=3, size=4x2).
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("clock", focusedWidgetId)

        // Press A to pick up, step Right and Down, then B to cancel -> must NOT call onMoveWidget.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_B)
        assertNull("Cancel move with B must clear pickup without persisting", pickedUpId)
        assertNull("Cancel move with B must not call onMoveWidget", movedWidget)

        // Pick up with A, step Right twice and Down once, then drop with A -> persists (2, 4).
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertNull(pickedUpId)
        assertEquals(Triple("clock", 2, 4), movedWidget)
        assertEquals("clock", focusedWidgetId)

        // Press X to resize, step Right and Down, then B to cancel -> must NOT call onResizeWidget.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_X)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_B)
        assertNull("Cancel resize with B must not call onResizeWidget", resizedWidget)
        assertEquals("clock", focusedWidgetId)

        // Press X to resize, step Right (+1 col => 5) and Down (+1 row => 3), press A to commit.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_X)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        val committed = resizedWidget
        assertTrue("Expected resize commit callback for clock", committed?.first == "clock")
        assertEquals(5, committed!!.second.spanCols())
        assertEquals(3, committed.second.gridRows())
        assertEquals("clock", focusedWidgetId)
    }

    @Test
    fun scrollDown_movingPickedUpWidgetDownScrollsViewportAndReturnsUp() {
        var movedWidget: Triple<String, Int, Int>? = null
        var pickedUpId by mutableStateOf<String?>(null)
        var focusedWidgetId: String? = null
        val widgetsState = mutableStateOf(
            listOf(
                HomeWidget(
                    id = "clock",
                    type = HomeWidgetType.CLOCK,
                    label = "Clock",
                    target = "",
                    position = 0,
                    size = tileSizeForCells(4, 2),
                    gridCol = 0,
                    gridRow = 3
                )
            )
        )
        lateinit var verticalScroll: androidx.compose.foundation.ScrollState

        compose.setContent {
            verticalScroll = rememberScrollState()
            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                UnifiedHomeScreen(
                    games = sampleGames(),
                    pinnedItems = emptyList(),
                    widgets = widgetsState.value,
                    apps = emptyList(),
                    playtime = emptyMap(),
                    jumpBackInGame = sampleGames().first(),
                    jumpBackInRanked = sampleGames(),
                    driveModeUi = sampleDriveModeUi(),
                    statsStripVisible = false,
                    driveModeVisible = false,
                    verticalScrollEnabled = true,
                    externalVerticalScrollState = verticalScroll,
                    editing = true,
                    pickedUpWidgetId = pickedUpId,
                    onPickUpWidget = { pickedUpId = it.id },
                    onDrop = { pickedUpId = null },
                    onMoveWidget = { widget, col, row ->
                        movedWidget = Triple(widget.id, col, row)
                        widgetsState.value = widgetsState.value.map {
                            if (it.id == widget.id) it.copy(gridCol = col, gridRow = row) else it
                        }
                    },
                    onFocusedItem = { item ->
                        val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                            ?.removePrefix(FOCUS_LOST_PREFIX)
                        if (lost != null) {
                            if (focusedWidgetId == lost) focusedWidgetId = null
                        } else {
                            focusedWidgetId = item?.widgetId
                        }
                    },
                    onLaunchApp = {},
                    onOpenLibrary = {},
                    onLaunchGame = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("clock", focusedWidgetId)
        assertEquals(0, verticalScroll.value)

        // Pick up Clock and move it down past the bottom of the 540dp viewport (row 3 -> row 8).
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        repeat(5) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()

        val scrolledDown = verticalScroll.value
        assertTrue(
            "Expected vertical scroll to keep moved widget inside visible viewport (was $scrolledDown)",
            scrolledDown >= 250
        )

        // Move back up toward row 2 -> viewport scrolls back up with the widget.
        repeat(6) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_UP) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        assertTrue(
            "Expected vertical scroll to return near top (down=$scrolledDown, now=${verticalScroll.value})",
            verticalScroll.value < scrolledDown && verticalScroll.value <= 20
        )

        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertNull(pickedUpId)
        assertEquals(Triple("clock", 0, 2), movedWidget)
    }

    @Test
    fun scrollDown_homePagesHostDpadMovesFollowThePageScrollState() {
        var pickedUpId by mutableStateOf<String?>(null)
        var focusedWidgetId: String? = null
        val widgetsState = mutableStateOf(
            listOf(
                HomeWidget(
                    id = "clock",
                    type = HomeWidgetType.CLOCK,
                    label = "Clock",
                    target = "",
                    position = 0,
                    size = tileSizeForCells(4, 2),
                    gridCol = 0,
                    gridRow = 3
                )
            )
        )
        lateinit var verticalScroll: androidx.compose.foundation.ScrollState

        compose.setContent {
            verticalScroll = rememberScrollState()
            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                HomePagesHost(
                    mode = HomeLayoutMode.SCROLL_DOWN,
                    pages = listOf(HomePage("p0", "Main")),
                    currentPage = 0,
                    onPageChange = {},
                    editing = true,
                    onAddPage = {},
                    onDeletePage = {},
                    isPickupActive = pickedUpId != null,
                    modifier = Modifier.size(960.dp, 540.dp),
                    pageContent = {
                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = emptyList(),
                            widgets = widgetsState.value,
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = true,
                            driveModeVisible = true,
                            verticalScrollEnabled = true,
                            externalVerticalScrollState = verticalScroll,
                            editing = true,
                            pickedUpWidgetId = pickedUpId,
                            onPickUpWidget = { pickedUpId = it.id },
                            onDrop = { pickedUpId = null },
                            onMoveWidget = { widget, col, row ->
                                widgetsState.value = widgetsState.value.map {
                                    if (it.id == widget.id) it.copy(gridCol = col, gridRow = row) else it
                                }
                            },
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {},
                            modifier = Modifier.size(960.dp, 540.dp)
                        )
                    }
                )
            }
        }

        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("clock", focusedWidgetId)
        val startScroll = verticalScroll.value

        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        repeat(5) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()

        val scrolledDown = verticalScroll.value
        assertTrue(
            "HomePagesHost scroll-down must follow a D-pad picked-up widget (start=$startScroll, was $scrolledDown, max=${verticalScroll.maxValue})",
            scrolledDown >= 250
        )

        repeat(6) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_UP) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        assertTrue(
            "HomePagesHost scroll-down must follow the widget back up (down=$scrolledDown, now=${verticalScroll.value})",
            verticalScroll.value < scrolledDown
        )
    }

    @Test
    fun pagesMode_homePagesHostDpadMoveDoesNotUseADifferentHiddenScrollState() {
        var pickedUpId by mutableStateOf<String?>(null)
        var focusedWidgetId: String? = null
        val widgetsState = mutableStateOf(
            listOf(
                HomeWidget(
                    id = "clock",
                    type = HomeWidgetType.CLOCK,
                    label = "Clock",
                    target = "",
                    position = 0,
                    size = tileSizeForCells(4, 2),
                    gridCol = 0,
                    gridRow = 1
                )
            )
        )
        lateinit var verticalScroll: androidx.compose.foundation.ScrollState

        compose.setContent {
            verticalScroll = rememberScrollState()
            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                HomePagesHost(
                    mode = HomeLayoutMode.PAGES,
                    pages = listOf(HomePage("p0", "Main")),
                    currentPage = 0,
                    onPageChange = {},
                    editing = true,
                    onAddPage = {},
                    onDeletePage = {},
                    isPickupActive = pickedUpId != null,
                    modifier = Modifier.size(960.dp, 540.dp),
                    pageContent = {
                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = emptyList(),
                            widgets = widgetsState.value,
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = false,
                            driveModeVisible = false,
                            verticalScrollEnabled = false,
                            externalVerticalScrollState = verticalScroll,
                            editing = true,
                            pickedUpWidgetId = pickedUpId,
                            onPickUpWidget = { pickedUpId = it.id },
                            onDrop = { pickedUpId = null },
                            onMoveWidget = { widget, col, row ->
                                widgetsState.value = widgetsState.value.map {
                                    if (it.id == widget.id) it.copy(gridCol = col, gridRow = row) else it
                                }
                            },
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {},
                            modifier = Modifier.size(960.dp, 540.dp)
                        )
                    }
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        assertEquals("clock", pickedUpId)
        assertEquals(0, verticalScroll.value)
    }

    @Test
    fun scrollRight_movingPickedUpWidgetRightAcrossSeamScrollsCanvasAndBackLeft() {
        var movedWidget: Triple<String, Int, Int>? = null
        var pickedUpId by mutableStateOf<String?>(null)
        var focusedWidgetId: String? = null
        var currentPage by mutableIntStateOf(0)
        val pages = listOf(HomePage("p0", "Main"), HomePage("p1", "Page 2"))
        val widgetsState = mutableStateOf(
            listOf(
                HomeWidget(
                    id = "clock",
                    type = HomeWidgetType.CLOCK,
                    label = "Clock",
                    target = "",
                    position = 0,
                    size = tileSizeForCells(4, 2),
                    gridCol = 4,
                    gridRow = 0
                )
            )
        )
        lateinit var horizontalScroll: androidx.compose.foundation.ScrollState

        compose.setContent {
            horizontalScroll = rememberScrollState()
            var horizontalTarget by remember { mutableStateOf<Triple<Float, Float, Int>?>(null) }
            val metrics = homeGridMetrics(
                viewportWidthDp = 960f,
                viewportHeightDp = 540f,
                statsStripVisible = false,
                driveModeVisible = false,
                bottomClearanceDp = 0f,
                fixedHeight = true
            )
            val canvasCols = HOME_GRID_COLUMNS * (pages.size + 1)
            val canvasWidthDp = (metrics.horizontalPaddingDp + canvasCols * metrics.cellWidthDp).dp

            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                HomePagesHost(
                    mode = HomeLayoutMode.SCROLL_RIGHT,
                    pages = pages,
                    currentPage = currentPage,
                    onPageChange = { currentPage = it },
                    editing = true,
                    onAddPage = {},
                    onDeletePage = {},
                    horizontalMoveTarget = horizontalTarget,
                    isPickupActive = pickedUpId != null,
                    externalHorizontalScrollState = horizontalScroll,
                    modifier = Modifier.size(960.dp, 540.dp),
                    pageContent = {},
                    continuousContent = {
                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = emptyList(),
                            widgets = widgetsState.value,
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = false,
                            driveModeVisible = false,
                            verticalScrollEnabled = false,
                            gridColumns = canvasCols,
                            canvasWidth = canvasWidthDp,
                            editing = true,
                            pickedUpWidgetId = pickedUpId,
                            onPickUpWidget = { pickedUpId = it.id },
                            onDrop = {
                                pickedUpId = null
                                horizontalTarget = null
                            },
                            onMoveWidget = { widget, col, row ->
                                movedWidget = Triple(widget.id, col, row)
                                widgetsState.value = widgetsState.value.map {
                                    if (it.id == widget.id) it.copy(gridCol = col, gridRow = row) else it
                                }
                            },
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onHorizontalMoveTarget = { leftPx, rightPx, seq ->
                                horizontalTarget = Triple(leftPx, rightPx, seq)
                            },
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {}
                        )
                    }
                )
            }
        }

        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("clock", focusedWidgetId)
        assertEquals(0, horizontalScroll.value)

        // Pick up 4-wide Clock at col 4, step Right: 4->5->6->7->8, then 1 press jumps seam 8->12, then 13->14.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("clock", pickedUpId)
        repeat(7) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()

        val scrolledRight = horizontalScroll.value
        assertTrue("Expected horizontal scroll to follow picked-up widget rightward (was $scrolledRight)", scrolledRight > 0)

        // Step Left across seam back to col 0 (14->13->12->8->7->6->5->4->3->2->1->0 = 11 presses).
        repeat(11) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_LEFT) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        assertTrue(
            "Expected horizontal scroll to return leftward (right=$scrolledRight, now=${horizontalScroll.value})",
            horizontalScroll.value < scrolledRight
        )

        // Step Right across seam (0..8 + 1 seam hop = col 12) and drop with A.
        repeat(9) { pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT) }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertNull(pickedUpId)
        assertEquals(Triple("clock", 12, 0), movedWidget)
    }

    @Test
    fun pagesMode_carryingPickedUpAppAcrossPageEdgeCommitsAndCancels() {
        data class TestCarry(
            val pkg: String,
            val originPage: Int,
            val page: Int,
            val col: Int,
            val row: Int,
            val autoCreated: Boolean,
            val committed: Boolean = false
        )

        var pages by mutableStateOf(listOf(HomePage("p0", "Main")))
        var currentPage by mutableIntStateOf(0)
        var pickedUpPinned by mutableStateOf<String?>(null)
        var carry by mutableStateOf<TestCarry?>(null)
        var committedMove: Triple<String, Int, Int>? = null
        var committedPage: Int? = null
        var focusedWidgetId: String? = null
        val pinnedState = mutableStateOf(
            listOf(
                PinnedItem(
                    packageName = "com.example.retroarch",
                    label = "RetroArch",
                    position = 0,
                    page = 0,
                    size = tileSizeForCells(2, 2),
                    gridCol = 10,
                    gridRow = 0
                )
            )
        )

        fun cancelCarry() {
            val active = carry ?: return
            if (!active.committed) {
                carry = null
                currentPage = active.originPage
                if (active.autoCreated && pages.size > 1) {
                    pages = pages.dropLast(1)
                }
            }
        }

        compose.setContent {
            Box(modifier = Modifier.size(960.dp, 540.dp)) {
                HomePagesHost(
                    mode = HomeLayoutMode.PAGES,
                    pages = pages,
                    currentPage = currentPage,
                    onPageChange = { currentPage = it },
                    editing = true,
                    onAddPage = {},
                    onDeletePage = {},
                    modifier = Modifier.size(960.dp, 540.dp),
                    pageContent = { rawPage ->
                        val page = rawPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                        val activeCarry = carry
                        val basePinned = pinnedState.value.filter {
                            it.page == page && it.packageName != activeCarry?.pkg
                        }
                        val carriedItem = activeCarry
                            ?.takeIf { it.page == page }
                            ?.let { c -> pinnedState.value.firstOrNull { it.packageName == c.pkg } }
                            ?.copy(page = page, gridCol = activeCarry.col, gridRow = activeCarry.row)
                        val pagePinned = if (carriedItem != null) basePinned + carriedItem else basePinned
                        val carriedIds = activeCarry
                            ?.takeIf { it.page != it.originPage }
                            ?.let { setOf("pinned:${it.pkg}") }
                            ?: emptySet()

                        UnifiedHomeScreen(
                            games = sampleGames(),
                            pinnedItems = pagePinned,
                            widgets = emptyList(),
                            apps = emptyList(),
                            playtime = emptyMap(),
                            jumpBackInGame = sampleGames().first(),
                            jumpBackInRanked = sampleGames(),
                            driveModeUi = sampleDriveModeUi(),
                            statsStripVisible = false,
                            driveModeVisible = false,
                            verticalScrollEnabled = false,
                            editing = true,
                            pickedUpPinned = pickedUpPinned,
                            carriedTileIds = carriedIds,
                            onPickUpPinned = { pickedUpPinned = it.packageName },
                            onDrop = {
                                cancelCarry()
                                pickedUpPinned = null
                            },
                            onMovePinned = { item, col, row ->
                                val active = carry?.takeIf { it.pkg == item.packageName && !it.committed }
                                if (active != null) carry = active.copy(col = col, row = row, committed = true)
                                committedMove = Triple(item.packageName, col, row)
                                committedPage = page
                                pinnedState.value = pinnedState.value.map {
                                    if (it.packageName == item.packageName) {
                                        it.copy(page = page, gridCol = col, gridRow = row)
                                    } else it
                                }
                                carry = null
                            },
                            onStepPage = { step, row, spanCols, spanRows, maxRow ->
                                val pkg = pickedUpPinned ?: return@UnifiedHomeScreen
                                val logicalPage = carry?.page ?: page
                                val nextPage = logicalPage + step
                                if (nextPage >= 0) {
                                    val originPage = carry?.originPage ?: page
                                    val targetCol = if (step > 0) 0 else (HOME_GRID_COLUMNS - spanCols).coerceAtLeast(0)
                                    val targetRow = row.coerceIn(0, (maxRow - spanRows).coerceAtLeast(0))
                                    val created = if (nextPage >= pages.size) {
                                        pages = pages + HomePage("p$nextPage", "Page ${nextPage + 1}")
                                        true
                                    } else carry?.autoCreated == true
                                    carry = TestCarry(pkg, originPage, nextPage, targetCol, targetRow, created)
                                    currentPage = nextPage
                                }
                            },
                            onFocusedItem = { item ->
                                val lost = item?.widgetId?.takeIf { it.startsWith(FOCUS_LOST_PREFIX) }
                                    ?.removePrefix(FOCUS_LOST_PREFIX)
                                if (lost != null) {
                                    if (focusedWidgetId == lost) focusedWidgetId = null
                                } else {
                                    focusedWidgetId = item?.widgetId
                                }
                            },
                            onLaunchApp = {},
                            onOpenLibrary = {},
                            onLaunchGame = {}
                        )
                    }
                )
            }
        }

        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        // Pick up app at right edge (col 10, span 2) and press Right -> carries to auto-created Page 1 at col 0.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertEquals("com.example.retroarch", pickedUpPinned)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        assertEquals(1, currentPage)
        assertEquals(2, pages.size)
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        // Press B on Page 1 -> cancels carry cleanly back to Page 0 without persisting or keeping blank page.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_B)
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        assertNull(pickedUpPinned)
        assertNull(committedMove)
        assertEquals(0, currentPage)
        assertEquals(1, pages.size)

        // Pick up again, carry Right onto Page 1, settle, and press A immediately -> commits on Page 1!
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        assertEquals(1, currentPage)
        assertEquals("pinned:com.example.retroarch", focusedWidgetId)

        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_A)
        assertNull(pickedUpPinned)
        assertEquals(Triple("com.example.retroarch", 0, 0), committedMove)
        assertEquals(1, committedPage)
        assertEquals(2, pages.size)
    }
}

