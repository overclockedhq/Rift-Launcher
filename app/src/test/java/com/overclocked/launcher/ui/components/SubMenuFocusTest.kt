package com.overclocked.launcher.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.screens.ArtworkBrowserScreen
import com.overclocked.launcher.ui.screens.EmulatorPickerContent
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies D-pad focus entry, traversal, and selection inside launcher
 * sub-menus: Shelf Shift game details + Y Options, Console Options,
 * Cover Flow detail + Y Menu, and OptionsMenuContent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land")
class SubMenuFocusTest {
    @get:Rule val compose = createComposeRule()

    private fun sampleGame() = GameEntry(
        id = "g1",
        title = "Super Metroid",
        system = GameSystem.SNES,
        emulatorOptions = listOf("RetroArch", "Snes9x EX+")
    )

    private fun sampleMetadata() = GameMetadata(
        description = "A classic sci-fi action-adventure game.",
        releaseYear = 1994,
        developer = "Nintendo R&D1",
        genres = listOf("Action", "Adventure")
    )

    private fun pressKey(keyCode: Int) {
        val down = AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, keyCode)
        val up = AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, keyCode)
        compose.onAllNodes(isRoot()).onLast().performKeyPress(KeyEvent(down))
        compose.onAllNodes(isRoot()).onLast().performKeyPress(KeyEvent(up))
        compose.waitForIdle()
    }

    @Test
    fun shelfShiftDetail_dpadNavigationAndYOptionsFlow() {
        var fullDetailsOpened = false
        var driveModeSelected: ClusterTune.DriveMode? = null

        compose.setContent {
            Box(Modifier.size(960.dp, 540.dp)) {
                ShelfShiftDetail(
                    game = sampleGame(),
                    metadata = sampleMetadata(),
                    emulatorLabel = "RetroArch",
                    playtime = null,
                    gameDriveMode = null,
                    gameFanMode = null,
                    beaten = false,
                    playlists = emptyList(),
                    artworkPath = null,
                    spineArtworkPath = null,
                    contextLabel = "SNES · RETROARCH",
                    progress = 1f,
                    onPlay = {},
                    onOpenFullDetails = { fullDetailsOpened = true },
                    onChangeEmulator = {},
                    onPinGame = {},
                    onHideGame = {},
                    onDriveModeSelected = { driveModeSelected = it },
                    onCloseRequest = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        // Entry lands on Play.
        compose.onNodeWithText("Play").assertIsFocused()

        // D-pad Right moves to Mark as beaten.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Mark as beaten").assertIsFocused()

        // Pressing Y opens ShelfOptions and lands focus on Drive mode's Default chip.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_Y)
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        compose.onNodeWithText("Default").assertIsFocused()

        // D-pad Right moves across Drive mode chips, Center selects.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected Drive mode chip selection via D-pad", driveModeSelected != null)

        // D-pad Down reaches Fan mode and then MANAGE rows; Left moves to column 0 ("Full details").
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Full details").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected Full details row activation via D-pad", fullDetailsOpened)
    }

    @Test
    fun consoleShelfOptions_entryFocusAndDpadMovement() {
        var pickedEmulator: String? = null

        compose.setContent {
            Box(Modifier.size(960.dp, 540.dp)) {
                ConsoleShelfDetail(
                    system = GameSystem.SNES,
                    games = listOf(sampleGame()),
                    playtime = emptyMap(),
                    gameArtwork = emptyMap(),
                    gameHeroArtwork = emptyMap(),
                    gameFirstSeen = emptyMap(),
                    beatenGameIds = emptySet(),
                    emulatorLabel = "RetroArch",
                    folders = emptyList(),
                    driveMode = null,
                    tileSpan = 1,
                    artworkPath = null,
                    artworkFit = ArtworkFit.DEFAULT,
                    droidDeckFolderLinked = false,
                    initialOptions = true,
                    suspended = false,
                    libraryCoverFlow = false,
                    onLaunchGame = {},
                    onYPressGame = {},
                    onLongPressGame = {},
                    onEmulatorSelected = { pickedEmulator = it },
                    onDriveModeSelected = {},
                    onTileSpanSelected = {},
                    onPickFolder = {},
                    onUnlinkFolder = {},
                    onAddPcGame = {},
                    onPickDroidDeckFolder = {},
                    onChangeArtwork = {},
                    onScrapeArtwork = {},
                    onBrowseArtwork = {},
                    onArtworkFit = {},
                    onRemoveArtwork = {},
                    onClose = {},
                    initiallyOpen = true,
                    libraryBody = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        // First chip ("Default") in Drive mode/Performance profile owns entry focus.
        compose.onNodeWithText("Default").assertIsFocused()

        // D-pad Down moves into Default emulator row; Right + Center switches emulator.
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected emulator selection via D-pad in Console Options", pickedEmulator != null)
    }

    @Test
    fun coverFlowDetail_dpadNavigationAndYMenuFlow() {
        var changedEmulator = false

        compose.setContent {
            var menuOpen by remember { mutableStateOf(false) }
            var gameMenu by remember { mutableStateOf(false) }
            Box(Modifier.size(960.dp, 540.dp)) {
                CoverFlowDetailPanel(
                    game = sampleGame(),
                    metadata = sampleMetadata(),
                    emulatorLabel = "RetroArch",
                    favorite = false,
                    menuOpen = menuOpen,
                    menuProgress = if (menuOpen) 1f else 0f,
                    onMenuOpenChange = { menuOpen = it },
                    onOpenGameMenu = { gameMenu = true },
                    gameMenuOpen = gameMenu,
                    onLaunch = {},
                    onToggleFavorite = {},
                    onChangeEmulator = { changedEmulator = true },
                    onFetchMetadata = {},
                    onBack = {}
                )
                if (gameMenu) {
                    OptionsMenuContent(
                        title = sampleGame().title,
                        subtitle = null,
                        options = listOf(
                            MenuOption("Play") {},
                            MenuOption("Change emulator") { changedEmulator = true },
                        ),
                        onDismiss = { gameMenu = false },
                    )
                }
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        compose.onNodeWithText("Launch").assertIsFocused()

        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Favorite").assertIsFocused()

        // Press Y to morph into DetailYMenu.
        pressKey(AndroidKeyEvent.KEYCODE_BUTTON_Y)
        compose.mainClock.advanceTimeBy(2000)
        compose.waitForIdle()

        compose.onNodeWithText("Play").assertIsFocused()

        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Change emulator").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected Change emulator selection via D-pad", changedEmulator)
    }

    @Test
    fun optionsMenuContent_initialFocusAndDpadNavigation() {
        var detailsClicked = false

        compose.setContent {
            Box(Modifier.size(960.dp, 540.dp)) {
                OptionsMenuContent(
                    title = "Super Metroid",
                    subtitle = "SNES · RetroArch",
                    options = listOf(
                        MenuOption("Play") {},
                        MenuOption("Game details") { detailsClicked = true },
                        MenuOption("Change emulator") {}
                    ),
                    onDismiss = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        compose.onAllNodesWithText("Play").onFirst().assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Game details").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected Game details activation via D-pad", detailsClicked)
    }

    @Test
    fun emulatorPickerContent_initialFocusAndDpadSelection() {
        var chosen: String? = null

        compose.setContent {
            Box(Modifier.size(960.dp, 540.dp)) {
                EmulatorPickerContent(
                    game = sampleGame(),
                    rememberedEmulator = null,
                    consoleDefaultEmulator = "RetroArch",
                    gameDriveMode = null,
                    onEmulatorChosen = { chosen = it },
                    onUseConsoleDefault = {},
                    onDriveModeChosen = {},
                    metadata = sampleMetadata(),
                    onFetchMetadata = {},
                    onDismiss = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        // GameSystem.SNES.defaultEmulator is "Snes9x EX+" (index 0), with "RetroArch" as alternate (index 1).
        compose.onNodeWithText("Snes9x EX+").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("RetroArch").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("Expected emulator pick via D-pad", chosen == "RetroArch")
    }

    @Test
    fun artworkBrowserScreen_initialFocusOnRailAndDpadTraversal() {
        compose.setContent {
            Box(Modifier.size(960.dp, 540.dp)) {
                ArtworkBrowserScreen(
                    title = "Super Metroid",
                    initialQuery = "Super Metroid",
                    targetKey = "g1",
                    apiKey = "",
                    region = SteamGridDb.ArtworkRegion.entries.first(),
                    dataFolderUri = null,
                    onArtworkChosen = {},
                    onOpenSettings = {},
                    onClose = {}
                )
            }
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        // Default source SteamGridDB in the left rail receives entry focus (not parked on modalOverlay).
        compose.onNodeWithText("SteamGridDB").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("ScreenScraper").assertIsFocused()
    }

    @Test
    fun gameDetailScreen_initialFocusAndDpadBetweenActions() {
        compose.setContent {
            GameDetailScreen(
                game = sampleGame(),
                metadata = sampleMetadata(),
                emulatorLabel = "RetroArch",
                playtime = null,
                onPlay = {},
                onDismiss = {}
            )
        }

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        compose.onNodeWithText("Play").assertIsFocused()
        pressKey(AndroidKeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Edit metadata").assertIsFocused()
    }
}
