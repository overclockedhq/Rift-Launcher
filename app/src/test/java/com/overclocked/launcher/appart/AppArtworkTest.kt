package com.overclocked.launcher.appart

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import com.overclocked.launcher.appLookMenuRows
import com.overclocked.launcher.data.ArtworkSlot
import com.overclocked.launcher.data.GameHomeLook
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.components.GameLookConfig
import com.overclocked.launcher.ui.components.LocalGameLook
import com.overclocked.launcher.ui.components.PinnedAppTile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Build 36: Android app art (icon = box cover, hero, logo, plus the home look) is stored per
 * package, survives a reload from storage, and X on a pinned app opens the look menu.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppArtworkTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var app: Application
    private val pkg = "com.example.player"
    private val other = "com.example.other"

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        // The DataStore is shared across tests in this JVM: clear what these tests touch.
        runBlocking {
            val repo = LauncherRepository(app)
            for (p in listOf(pkg, other)) {
                for (slot in ArtworkSlot.entries) repo.setAppArtworkSlot(p, slot, null)
                // AUTO is the stored-as-null default (Note 9): clears any explicit pick.
                repo.setAppHomeLook(p, GameHomeLook.AUTO)
            }
        }
    }

    @Test fun appArtSavesAndReloadsPerPackage() = runBlocking {
        LauncherRepository(app).apply {
            setAppArtworkSlot(pkg, ArtworkSlot.ICON, "/data/art/app-$pkg.jpg")
            setAppArtworkSlot(pkg, ArtworkSlot.HERO, "content://tree/app-$pkg-hero.jpg")
            setAppArtworkSlot(pkg, ArtworkSlot.LOGO, "/data/art/app-$pkg-logo.jpg")
            setAppHomeLook(pkg, GameHomeLook.LOGO)
            setAppArtworkSlot(other, ArtworkSlot.ICON, "/data/art/other.jpg")
        }
        // A brand-new repository instance reads the same store: this is what a launcher restart does.
        val reloaded = LauncherRepository(app)
        assertEquals("/data/art/app-$pkg.jpg", reloaded.appArtwork.first()[pkg])
        assertEquals("content://tree/app-$pkg-hero.jpg", reloaded.appHeroArtwork.first()[pkg])
        assertEquals("/data/art/app-$pkg-logo.jpg", reloaded.appLogoArtwork.first()[pkg])
        assertEquals(GameHomeLook.LOGO, GameHomeLook.of(reloaded.appHomeLook.first()[pkg]))
        // Keyed per package: the other app has its own icon and nothing else.
        assertEquals("/data/art/other.jpg", reloaded.appArtwork.first()[other])
        assertNull(reloaded.appHeroArtwork.first()[other])
        assertNull(reloaded.appHomeLook.first()[other])
    }

    @Test fun resetClearsOnlyThatArtType() = runBlocking {
        val repo = LauncherRepository(app)
        for (slot in ArtworkSlot.entries) repo.setAppArtworkSlot(pkg, slot, "/a/${slot.name}.jpg")
        repo.setAppArtworkSlot(pkg, ArtworkSlot.HERO, null)
        val reloaded = LauncherRepository(app)
        assertEquals("/a/ICON.jpg", reloaded.appArtwork.first()[pkg])
        assertNull(reloaded.appHeroArtwork.first()[pkg])
        assertEquals("/a/LOGO.jpg", reloaded.appLogoArtwork.first()[pkg])
        repo.setAppArtworkSlot(pkg, ArtworkSlot.ICON, null)
        assertNull(LauncherRepository(app).appArtwork.first()[pkg])
    }

    @Test fun lookMenuRowsListLooksChangeIconAndResetsForSetArtOnly() {
        val resets = mutableListOf<ArtworkSlot>()
        var looked: GameHomeLook? = null
        var changed = false
        val rows = appLookMenuRows(
            current = GameHomeLook.HERO,
            slotPaths = mapOf(ArtworkSlot.ICON to "/a.jpg", ArtworkSlot.HERO to "/h.jpg", ArtworkSlot.LOGO to null),
            onLook = { looked = it }, onChangeArt = { changed = true }, onReset = { resets += it },
        )
        val labels = rows.map { it.label }
        assertEquals(listOf("Auto", "Box cover", "Hero image", "Logo (no art yet)"), labels.take(4))
        assertEquals("On", rows[2].badge)
        assertTrue("Change icon kept", "Change icon (SteamGridDB)" in labels)
        assertTrue(labels.any { it.startsWith("Reset icon") })
        assertTrue(labels.any { it == "Reset hero image" })
        assertFalse("no logo reset when no logo art", labels.any { it == "Reset logo" })
        rows[3].onClick(); assertEquals(GameHomeLook.LOGO, looked)
        rows.first { it.label.startsWith("Change icon") }.onClick(); assertTrue(changed)
        rows.first { it.label == "Reset hero image" }.onClick()
        rows.first { it.label.startsWith("Reset icon") }.onClick()
        assertEquals(listOf(ArtworkSlot.HERO, ArtworkSlot.ICON), resets)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun xOnPinnedAppOpensLookMenu() {
        val opened = mutableListOf<Pair<String, String>>()
        val widget = HomeWidget("app-$pkg", HomeWidgetType.APP, "Player", pkg, 0, TileSize(1f / 6f, 96f), 0, 0)
        compose.setContent {
            CompositionLocalProvider(LocalGameLook provides GameLookConfig(onStyleApp = { l, p -> opened += l to p })) {
                PinnedAppTile(widget, icon = null, heightDp = 96f, editing = false, onLaunchApp = {}, onPickUp = {}, onFocusedItem = {})
            }
        }
        compose.onNodeWithTag("pinned-app-$pkg").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("pinned-app-$pkg").performKeyInput { keyDown(Key.ButtonX) }
        compose.waitForIdle()
        assertEquals(listOf("Player" to pkg), opened)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun xWhileEditingDoesNotOpenLookMenu() {
        var opened = false
        val widget = HomeWidget("app-$pkg", HomeWidgetType.APP, "Player", pkg, 0, TileSize(1f / 6f, 96f), 0, 0)
        compose.setContent {
            CompositionLocalProvider(LocalGameLook provides GameLookConfig(onStyleApp = { _, _ -> opened = true })) {
                PinnedAppTile(widget, icon = null, heightDp = 96f, editing = true, onLaunchApp = {}, onPickUp = {}, onFocusedItem = {})
            }
        }
        compose.onNodeWithTag("pinned-app-$pkg").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("pinned-app-$pkg").performKeyInput { keyDown(Key.ButtonX) }
        compose.waitForIdle()
        assertFalse(opened)
    }
}
