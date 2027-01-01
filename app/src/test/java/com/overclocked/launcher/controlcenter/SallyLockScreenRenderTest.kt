package com.overclocked.launcher.controlcenter

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density as AndroidDensity
import com.android.resources.ScreenOrientation
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.ui.components.LocalCanvasScale
import com.overclocked.launcher.ui.screens.LockFocus
import com.overclocked.launcher.ui.screens.LockFocusKind
import com.overclocked.launcher.ui.screens.LockNexusGlance
import com.overclocked.launcher.ui.screens.LockNowPlaying
import com.overclocked.launcher.ui.screens.LockScreenBody
import com.overclocked.launcher.ui.theme.LocalAccentColor
import java.time.LocalDateTime
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Odin 3 canvas: 832 x 468 dp, glass theme forced. */
class SallyLockScreenRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 832,
            screenHeight = 468,
            xdpi = 160,
            ydpi = 160,
            density = AndroidDensity.MEDIUM,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    @Before
    fun glass() {
        RiftThemeLive.pack = BuiltInThemes.glass
        CcRefreshFlags.glass = true
        CcRefreshFlags.reduceMotion = true
    }

    private val now = LocalDateTime.of(2026, 12, 31, 15, 51)
    private val notes = listOf(
        PostedNotification("com.overclocked.launcher", "Control center edge handle", "Swipe in from the edge over any app.", nowMs(1), "r1"),
        PostedNotification("com.overclocked.launcher", "Rift lock screen is on", "Shows over the system lock screen when the display wakes", nowMs(1), "r2"),
        PostedNotification("com.discord", "DroidDeck #announcements", "The new update is ready. Check what's changed.", nowMs(3), "d1"),
        PostedNotification("com.discord", "DroidDeck #handhelds", "Anyone up for a co-op session tonight?", nowMs(8), "d2"),
        PostedNotification("com.discord", "DroidDeck #general", "Your message received a reply.", nowMs(12), "d3"),
        PostedNotification("com.ochq.nexus", "You're still #1 on Nexus", "Two friends are online and ready to play.", nowMs(15), "n1"),
        PostedNotification("com.android.documentsui", "Download finished", "Your files are ready in Downloads.", nowMs(22), "f1"),
        PostedNotification("android", "Savepoint SSD connected", "External storage is ready to use.", nowMs(35), "s1"),
    )
    private val nexus = LockNexusGlance(true, "TournamentChris", true, 4, 1785, 2, null, 1)
    private val game = GameEntry("proto", "Prototype", GameSystem.XBOX360, listOf("Xendroid+"))

    private fun nowMs(minAgo: Long) =
        now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - minAgo * 60_000L

    private fun shoot(
        name: String,
        privacy: Boolean = false,
        empty: Boolean = false,
        signedIn: Boolean = true,
        expanded: String? = null,
        focus: LockFocus = LockFocus(LockFocusKind.UNLOCK),
        unlock: Float = 0f,
        access: Boolean = true,
        previewUnlockMs: Float = -1f,
        previewElapsedMs: Float = -1f,
        previewTickMs: Float = -1f,
        motion: Boolean = false,
    ) {
        paparazzi.snapshot(name) {
            val loader = SallyLockScreenRenderTest::class.java.classLoader
            val wall = loader?.getResourceAsStream("lock_wallpaper.jpg")?.use { BitmapFactory.decodeStream(it) }
            val home = loader?.getResourceAsStream("lock_home.jpg")?.use { BitmapFactory.decodeStream(it) }
            CompositionLocalProvider(
                LocalDensity provides Density(1f, 1f),
                LocalAccentColor provides Color(0xFFE05C5C),
                LocalCanvasScale provides (832f / 1920f),
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
                    if (wall != null) {
                        Image(wall.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    LockScreenBody(
                        homeBackground = HomeBackground(),
                        now = now,
                        clock24Hour = false,
                        batteryLevel = 77,
                        batteryCharging = false,
                        notificationsOn = access,
                        notifications = if (empty || !access) emptyList() else notes,
                        lockWidgets = emptyList(),
                        games = listOf(game),
                        playtime = emptyMap(),
                        gameArtwork = emptyMap(),
                        installedApps = emptyList(),
                        batterySamples = emptyList(),
                        recentGame = game,
                        dragOffset = { 0f },
                        onLongPress = {},
                        onOpenNotification = {},
                        onLaunchGame = {},
                        onDismiss = {},
                        wifiLabel = "Wi-Fi",
                        privacy = privacy,
                        nowPlaying = LockNowPlaying("Rift Radio", true),
                        nexus = nexus.copy(signedIn = signedIn),
                        appMeta = mapOf(
                            "com.overclocked.launcher" to com.overclocked.launcher.ui.screens.LockAppMeta("Rift", null),
                            "com.discord" to com.overclocked.launcher.ui.screens.LockAppMeta("Discord", null),
                            "com.ochq.nexus" to com.overclocked.launcher.ui.screens.LockAppMeta("Nexus", null),
                            "com.android.documentsui" to com.overclocked.launcher.ui.screens.LockAppMeta("Files", null),
                            "android" to com.overclocked.launcher.ui.screens.LockAppMeta("Android System", null),
                        ),
                        previewBackground = wall?.let { BitmapPainter(it.asImageBitmap()) },
                        previewHome = if (unlock > 0f) home?.let { BitmapPainter(it.asImageBitmap()) } else null,
                        unlocking = unlock > 0f,
                        reducedMotion = !motion,
                        settled = !motion && previewElapsedMs < 0f,
                        focus = focus,
                        expandedPackage = expanded,
                        unlockProgress = unlock,
                        previewUnlockMs = previewUnlockMs,
                        previewElapsedMs = previewElapsedMs,
                        previewTickMs = previewTickMs,
                    )
                }
            }
        }
    }

    @Test fun defaultState() = shoot("lock-01-default-832")
    @Test fun expanded() = shoot(
        "lock-02-expanded-832",
        expanded = "com.discord",
        focus = LockFocus(LockFocusKind.NOTE, noteKey = "d1"),
    )
    @Test fun privacy() = shoot("lock-03-privacy-832", privacy = true)
    @Test fun empty() = shoot("lock-04-empty-832", empty = true)
    @Test fun midUnlock() = shoot("lock-05-mid-unlock-832", unlock = 0.55f)
    @Test fun signedOut() = shoot("lock-06-signed-out-832", signedIn = false)

    @Test fun wake0200() = shoot("lock-wake-0200", motion = true, previewElapsedMs = 200f)
    @Test fun wake0400() = shoot("lock-wake-0400", motion = true, previewElapsedMs = 400f)
    @Test fun wake0700() = shoot("lock-wake-0700", motion = true, previewElapsedMs = 700f)
    @Test fun wake1000() = shoot("lock-wake-1000", motion = true, previewElapsedMs = 1000f)
    @Test fun unlock0250() = shoot("lock-unlock-0250", motion = true, previewElapsedMs = 2000f, previewUnlockMs = 250f, unlock = 1f)
    @Test fun tick0210() = shoot("lock-tick-0210", motion = true, previewElapsedMs = 2000f, previewTickMs = 210f)
}
