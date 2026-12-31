package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.overclocked.launcher.controlcenter.Fake
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GamesViewMode
import com.overclocked.launcher.data.applyLiveTokens
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opens the Y game menu from each Library view without crashing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w832dp-h468dp-land")
class LibraryYMenuCrashTest {
    @get:Rule val compose = createComposeRule()

    @Before
    fun glass() {
        applyLiveTokens(BuiltInThemes.glass)
    }

    private fun show(mode: GamesViewMode, yPress: () -> Int) {
        compose.setContent {
            CompositionLocalProvider(LocalRiftTheme provides BuiltInThemes.glass) {
                Box(Modifier.fillMaxSize()) {
                    LibraryScreen(
                        games = Fake.games,
                        romFolders = Fake.romFolders,
                        parentRomFolder = "/storage/emulated/0/ROMs",
                        emulatorChoices = emptyMap(),
                        gridColumns = 5,
                        playtime = Fake.playtime,
                        hiddenGames = emptyList(),
                        onPickFolder = {},
                        onUnlinkFolder = { _, _ -> },
                        onPickParentFolder = {},
                        onUnlinkParentFolder = {},
                        onLaunchGame = {},
                        onChangeEmulator = {},
                        onPinGame = {},
                        onHideGame = {},
                        onUnhideGame = {},
                        onOpenEmulatorInfo = {},
                        onOpenFileLocation = {},
                        onOpenSettings = {},
                        gameArtwork = Fake.art,
                        libraryViewMode = mode,
                        yPressRequests = yPress(),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertMenuOpen() {
        compose.waitForIdle()
        compose.onNodeWithText("Report how it ran").assertIsDisplayed()
        compose.onNodeWithText("Play").assertIsDisplayed()
    }

    @Test
    fun listViewYOpensGameMenu() {
        var y by mutableIntStateOf(0)
        show(GamesViewMode.LIST) { y }
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
        compose.onAllNodesWithText("Astro Chain").onFirst()
            .performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
        y = 1
        compose.waitForIdle()
        assertMenuOpen()
    }

    @Test
    fun coverFlowYOpensGameMenu() {
        var y by mutableIntStateOf(0)
        show(GamesViewMode.COVER_FLOW) { y }
        y = 1
        compose.waitForIdle()
        assertMenuOpen()
    }

    @Test
    fun consoleViewYOpensGameMenu() {
        var y by mutableIntStateOf(0)
        show(GamesViewMode.GRID) { y }
        compose.onNode(hasText("Switch") and hasText("GAMES") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Astro Chain").onFirst()
            .performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
        y = 1
        compose.waitForIdle()
        assertMenuOpen()
    }
}
