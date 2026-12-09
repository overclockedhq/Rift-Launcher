package com.overclocked.launcher.perf

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.overclocked.launcher.clustertune.ClusterTune.DriveMode
import com.overclocked.launcher.clustertune.DriveModeRestore
import com.overclocked.launcher.data.GameHomeLook
import com.overclocked.launcher.ui.components.ArtworkCache
import com.overclocked.launcher.ui.components.LookArt
import com.overclocked.launcher.ui.components.millisToNextMinute
import com.overclocked.launcher.ui.components.rememberLookArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

/** Build 37: drive mode restore, refresh rate pick, artwork cache and layered look loading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerfTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var app: Application
    private lateinit var dir: File

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("rift_drive_restore", 0).edit().clear().commit()
        ArtworkCache.clear()
        dir = File(app.cacheDir, "perf-art").apply { deleteRecursively(); mkdirs() }
    }

    private fun png(name: String, color: Int): String {
        val f = File(dir, name)
        FileOutputStream(f).use { Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f.absolutePath
    }

    // ---- Section 3: cache ----
    @Test fun cacheKeysBySizeAndEvictsEverySizeOfAPath() {
        val b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        ArtworkCache.put("/a.jpg", 1600, b); ArtworkCache.put("/a.jpg", 384, b); ArtworkCache.put("/b.jpg", 384, b)
        assertNotNull(ArtworkCache.get("/a.jpg", 384))
        ArtworkCache.evict("/a.jpg")
        assertNull(ArtworkCache.get("/a.jpg", 384)); assertNull(ArtworkCache.get("/a.jpg", 1600))
        assertNotNull(ArtworkCache.get("/b.jpg", 384))
    }

    // ---- Logo look: hero stays under the logo; box cover never flashes ----
    private fun collect(look: GameHomeLook, cover: String?, hero: String?, logo: String?, seen: MutableList<LookArt>) {
        compose.setContent {
            val ctx = LocalContext.current
            val la = rememberLookArt(ctx, look, cover, hero, logo)
            SideEffect { seen += la }
        }
    }

    @Test fun logoLookLoadsHeroAndLogoTogetherAndNeverShowsTheCoverFirst() {
        val cover = png("cover.png", Color.GREEN); val hero = png("hero.png", Color.BLUE); val logo = png("logo.png", Color.WHITE)
        val seen = mutableListOf<LookArt>()
        collect(GameHomeLook.LOGO, cover, hero, logo, seen)
        compose.waitUntil(10_000) { seen.any { it.art != null && it.logo != null } }
        compose.waitForIdle()
        // Never a frame with art but no logo (that would be the cover, or a hero that popped in first).
        assertTrue("no partial frames", seen.none { (it.art != null) != (it.logo != null) })
        // Hero and logo arrive in the same state change; before that the tile is held blank.
        val firstShown = seen.indexOfFirst { !it.hold }
        assertTrue(seen.take(firstShown).all { it.hold && it.art == null && it.logo == null })
        assertNotNull(seen[firstShown].art); assertNotNull(seen[firstShown].logo)
        // The cover was never decoded into the cache: it is not loaded under hero + logo.
        assertNull(ArtworkCache.get(cover, 1600))
        assertNotNull(ArtworkCache.get(hero, 1600)); assertNotNull(ArtworkCache.get(logo, 1600))
    }

    @Test fun returningToAPageShowsHeroAndLogoOnTheFirstFrame() {
        val hero = png("hero2.png", Color.BLUE); val logo = png("logo2.png", Color.WHITE)
        val show = androidx.compose.runtime.mutableStateOf(true)
        val seen = mutableListOf<Pair<Int, LookArt>>()
        compose.setContent {
            val ctx = LocalContext.current
            if (show.value) {
                // Each time the tile enters composition (leaving a page and coming back) it gets a new id.
                val id = androidx.compose.runtime.remember { seen.size + 1000 }
                val la = rememberLookArt(ctx, GameHomeLook.LOGO, null, hero, logo)
                SideEffect { seen += id to la }
            }
        }
        compose.waitUntil(10_000) { seen.any { !it.second.hold } }
        compose.runOnIdle { show.value = false }
        compose.waitForIdle()
        val before = seen.size
        compose.runOnIdle { show.value = true }
        compose.waitForIdle()
        val second = seen.drop(before)
        assertTrue(second.isNotEmpty())
        // Cache hit: the very first state of the returning tile already has hero and logo.
        assertTrue(second.first().second.let { !it.hold && it.art != null && it.logo != null })
    }

    @Test fun logoLookFallsBackToTheCoverOnlyWhenThereIsNoLogo() {
        val cover = png("cover3.png", Color.GREEN)
        val seen = mutableListOf<LookArt>()
        collect(GameHomeLook.LOGO, cover, null, null, seen)
        compose.waitUntil(10_000) { seen.any { it.art != null } }
        assertNull(seen.last().logo)
        assertFalse(seen.last().hold)
    }

    @Test fun heroLookHoldsUntilTheHeroIsReadyThenFallsBackToCover() {
        val cover = png("cover4.png", Color.GREEN)
        val seen = mutableListOf<LookArt>()
        collect(GameHomeLook.HERO, cover, "/does/not/exist.png", null, seen)
        compose.waitUntil(10_000) { seen.any { !it.hold && it.art != null } }
        assertTrue("never shows the cover before the hero has failed", seen.takeWhile { it.hold }.all { it.art == null })
    }
}
