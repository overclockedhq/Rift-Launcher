package com.overclocked.launcher.controlcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real-FPS / RAM parser checks (pure JVM, no Robolectric needed). */
class SfFrameStatsTest {

    private fun latencyDump(fps: Double, frames: Int, lastNs: Long): String {
        val step = (1_000_000_000.0 / fps).toLong()
        val sb = StringBuilder("8333333\n")
        for (i in frames - 1 downTo 0) {
            val actual = lastNs - i * step
            sb.append("${actual - step / 2}\t$actual\t${actual - step / 4}\n")
        }
        return sb.toString()
    }

    @Test fun fpsFromLatencyCountsPresentedFrames() {
        val now = 100_000_000_000L
        // ~43 fps game on a 120 Hz panel: the dump's refresh line says
        // 120 Hz, but the presented frames say 43 — 43 must win.
        assertEquals(43, SfFrameStats.fpsFromLatency(latencyDump(43.0, 60, now), now))
        assertEquals(120, SfFrameStats.fpsFromLatency(latencyDump(120.0, 130, now), now))
        assertEquals(60, SfFrameStats.fpsFromLatency(latencyDump(60.0, 70, now), now))
    }

    @Test fun fpsFromLatencyRejectsStaleAndPendingFrames() {
        val now = 100_000_000_000L
        // Newest frame 10 s old → stale layer, no number.
        assertNull(SfFrameStats.fpsFromLatency(latencyDump(60.0, 60, now - 10_000_000_000L), now))
        // Pending rows (0 / Long.MAX_VALUE) are skipped, not counted.
        val dump = "8333333\n0\t0\t0\n1\t${Long.MAX_VALUE}\t1\n" + latencyDump(30.0, 40, now).substringAfter("\n")
        assertEquals(30, SfFrameStats.fpsFromLatency(dump, now))
        assertNull(SfFrameStats.fpsFromLatency("8333333\n", now))
    }

    @Test fun focusedPackageAndLayerChoice() {
        val windowDump = """
            mCurrentFocus=Window{9f3a1b2 u0 com.droiddeck.app/com.droiddeck.app.MainActivity}
        """.trimIndent()
        assertEquals("com.droiddeck.app", SfFrameStats.parseFocusedPackage(windowDump))

        val layers = SfFrameStats.parseLayerList(
            """
            StatusBar#12
            com.droiddeck.app/com.droiddeck.app.MainActivity#34
            SurfaceView[com.droiddeck.app/com.droiddeck.app.MainActivity]#35
            com.overclocked.launcher/com.overclocked.launcher.MainActivity#36
            """.trimIndent(),
        )
        // The game's SurfaceView wins over its window layer; Rift's own
        // layer is never picked while another app is focused.
        assertEquals(
            "SurfaceView[com.droiddeck.app/com.droiddeck.app.MainActivity]#35",
            SfFrameStats.chooseLayer(layers, "com.droiddeck.app", "com.overclocked.launcher"),
        )
        assertEquals(
            "com.overclocked.launcher/com.overclocked.launcher.MainActivity#36",
            SfFrameStats.chooseLayer(layers, "com.overclocked.launcher", "com.overclocked.launcher"),
        )
    }

    @Test fun parseLayerListUnwrapsRequestedLayerState() {
        // Android 14+ --list wraps entries; the plain name (spaces
        // included) must come back out for --latency <layer>.
        val layers = SfFrameStats.parseLayerList(
            """
            RequestedLayerState{SurfaceView[com.xenia.app/.Main](BLAST)#12 parentId=3 zOrder=1}
            RequestedLayerState{Splash Screen com.xenia.app parentId=3}
            plain-layer#9
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                "SurfaceView[com.xenia.app/.Main](BLAST)#12",
                "Splash Screen com.xenia.app",
                "plain-layer#9",
            ),
            layers,
        )
        assertTrue(SfFrameStats.isSafeLayerName(layers[0]))
    }

    @Test fun layerNameSafety() {
        assertTrue(SfFrameStats.isSafeLayerName("SurfaceView[com.example/.Main]#1"))
        assertFalse(SfFrameStats.isSafeLayerName("x\"; rm -rf /"))
        assertFalse(SfFrameStats.isSafeLayerName(""))
    }

    @Test fun meminfoReconcilesWithCacheInclusiveReadouts() {
        // 16 GB device, game streaming assets: 8 GB held by apps,
        // ~4.8 GB reclaimable cache → Rift headline ~50%, DroidDeck-style
        // (cache counted as used) ~80%. Both must fall out of one parse.
        val meminfo = """
            MemTotal:       16384000 kB
            MemFree:         3276800 kB
            MemAvailable:    8192000 kB
            Buffers:          204800 kB
            Cached:          4710400 kB
        """.trimIndent()
        val ram = SfFrameStats.parseMeminfo(meminfo)!!
        assertEquals(15.625f, ram.totalGb, 0.01f)
        assertEquals(7.8125f, ram.usedGb, 0.01f)
        assertEquals(4.6875f, ram.cachedGb, 0.01f)
        val headlinePct = ram.usedGb / ram.totalGb * 100
        val withCachePct = (ram.usedGb + ram.cachedGb) / ram.totalGb * 100
        assertEquals(50f, headlinePct, 0.5f)
        assertEquals(80f, withCachePct, 0.5f)
        assertNull(SfFrameStats.parseMeminfo("MemFree: 1 kB"))
    }

    @Test fun fpsWindowIsAnchoredToNowNotNewestFrame() {
        val now = 100_000_000_000L
        // Newest frame 1.5 s old: nothing landed in the trailing second, so no number
        // (the old newest-anchored window still counted frames up to 3 s stale).
        assertNull(SfFrameStats.fpsFromLatency(latencyDump(60.0, 60, now - 1_500_000_000L), now))
        // Newest frame 0.5 s old: only the frames inside the trailing second count.
        val fps = SfFrameStats.fpsFromLatency(latencyDump(60.0, 60, now - 500_000_000L), now)!!
        assertTrue("got $fps", fps in 28..32)
    }

    @Test fun twoFrameBurstReadsAsLowFpsNotThirty() {
        val now = 100_000_000_000L
        // Two frames 33 ms apart (a sporadic UI layer): used to read ~30 FPS.
        val dump = "8333333\n" +
            "${now - 40_000_000L}\t${now - 33_000_000L}\t${now - 45_000_000L}\n" +
            "${now - 8_000_000L}\t${now}\t${now - 12_000_000L}\n"
        assertEquals(1, SfFrameStats.fpsFromLatency(dump, now))
        assertEquals(2, SfFrameStats.framesInLastSecond(dump, now))
    }

    @Test fun riftOverlayWindowsAreNeverCandidates() {
        val layers = SfFrameStats.parseLayerList(
            """
            RiftMetricsOverlay#40
            RiftControlCenter#41
            RiftToastOverlay#42
            com.droiddeck.app/com.droiddeck.app.MainActivity#34
            SurfaceView[com.droiddeck.app/com.droiddeck.app.MainActivity](BLAST)#35
            8a1b2c3 BLAST#50
            """.trimIndent(),
        )
        val candidates = SfFrameStats.candidateLayers(layers, "com.overclocked.launcher", "com.overclocked.launcher")
        assertTrue(candidates.none { it.startsWith("Rift") })
        // BLAST fallback layers that do not carry the focused package are still probed.
        assertTrue("8a1b2c3 BLAST#50" in SfFrameStats.candidateLayers(layers, "com.droiddeck.app", "com.overclocked.launcher"))
        val game = SfFrameStats.candidateLayers(layers, "com.droiddeck.app", "com.overclocked.launcher")
        assertEquals("SurfaceView[com.droiddeck.app/com.droiddeck.app.MainActivity](BLAST)#35", game.first())
    }

    @Test fun droidDeckWaylandGameLayerIsPrioritizedForDroidDeckOnly() {
        val layers = SfFrameStats.parseLayerList(
            """
            StatusBar#12
            com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity#8180
            Background for -SurfaceView[com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity]#8187
            3a8f479 SurfaceView[com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity](BLAST)#8188
            droiddeck_wayland_black#8195
            droiddeck_wayland_overlay#8196
            RequestedLayerState{droiddeck_wayland_game#8197 parentId=8195 z=1}
            SurfaceView[com.xenia.app/.Main](BLAST)#9001
            """.trimIndent(),
        )
        val ddCandidates = SfFrameStats.candidateLayers(layers, "com.droiddeck.launcher", "com.overclocked.launcher")
        assertEquals("droiddeck_wayland_game#8197", ddCandidates[0])
        assertEquals("3a8f479 SurfaceView[com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity](BLAST)#8188", ddCandidates[1])
        assertTrue(SfFrameStats.isSafeLayerName(ddCandidates[0]))
        assertTrue(SfFrameStats.isSafeLayerName(ddCandidates[1]))

        // Non-DroidDeck apps keep their exact existing candidate order and never pick droiddeck_wayland_game.
        val otherCandidates = SfFrameStats.candidateLayers(layers, "com.xenia.app", "com.overclocked.launcher")
        assertEquals("SurfaceView[com.xenia.app/.Main](BLAST)#9001", otherCandidates.first())
        assertFalse("droiddeck_wayland_game#8197" in otherCandidates)
    }

    @Test fun parseFocusedPackageFallsBackToFocusedAppOnNonPackageWindow() {
        val windowDump = """
            mCurrentFocus=Window{1234abcd u0 RiftControlCenter}
            mFocusedApp=ActivityRecord{5678efab u0 com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity t42}
        """.trimIndent()
        assertEquals("com.droiddeck.launcher", SfFrameStats.parseFocusedPackage(windowDump))
    }

    @Test fun parseLayerListUnwrapsZFieldMarker() {
        val layers = SfFrameStats.parseLayerList(
            "RequestedLayerState{droiddeck_wayland_game#8197 z=1 layerStack=0}",
        )
        assertEquals(listOf("droiddeck_wayland_game#8197"), layers)
    }

    @Test fun droidDeckGameLayerIsFirstWhenFocusIsUnknown() {
        // Odin 3 Pro: `dumpsys window windows` had no mCurrentFocus/mFocusedApp, so
        // focusedPkg was null and droiddeck_wayland_game#25915 fell past MAX_PROBE (10).
        val lines = mutableListOf(
            "RequestedLayerState{StatusBar#6252 parentId=25902}",
            "RequestedLayerState{NavigationBar0#6245 parentId=25901}",
        )
        for (i in 0 until 8) {
            lines += "RequestedLayerState{com.android.settings/.SubSettings#${25560 + i} parentId=25492 z=1}"
            lines += "RequestedLayerState{SurfaceView[com.android.settings/.SubSettings]#${25580 + i} parentId=25574}"
        }
        lines += "RequestedLayerState{SurfaceView[com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity](BLAST)#25905 parentId=25904}"
        lines += "RequestedLayerState{com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity#25900 parentId=25899}"
        lines += "RequestedLayerState{droiddeck_wayland_game#25915 parentId=25905 z=1}"
        val layers = SfFrameStats.parseLayerList(lines.joinToString("\n"))
        assertTrue(layers.size >= 15)
        assertTrue("droiddeck_wayland_game#25915" in layers)

        val unknownFocus = SfFrameStats.candidateLayers(layers, null, "com.overclocked.launcher")
        assertEquals("droiddeck_wayland_game#25915", unknownFocus[0])
        assertTrue(unknownFocus.indexOf("droiddeck_wayland_game#25915") < 10)
        assertTrue(SfFrameStats.isSafeLayerName(unknownFocus[0]))
    }

    @Test fun knownOtherFocusedAppDoesNotPickDroidDeckGameLayer() {
        val layers = SfFrameStats.parseLayerList(
            """
            RequestedLayerState{StatusBar#6252 parentId=25902}
            RequestedLayerState{SurfaceView[com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity](BLAST)#25905 parentId=25904}
            RequestedLayerState{droiddeck_wayland_game#25915 parentId=25905 z=1}
            RequestedLayerState{com.xenia.emulator/.MainActivity#9000 parentId=8999}
            RequestedLayerState{SurfaceView[com.xenia.emulator/.MainActivity](BLAST)#9001 parentId=9000}
            RequestedLayerState{dev.eden.eden_emulator/.EmulationActivity#9100 parentId=9099}
            RequestedLayerState{SurfaceView[dev.eden.eden_emulator/.EmulationActivity](BLAST)#9101 parentId=9100}
            """.trimIndent(),
        )
        val xenia = SfFrameStats.candidateLayers(layers, "com.xenia.emulator", "com.overclocked.launcher")
        assertEquals("SurfaceView[com.xenia.emulator/.MainActivity](BLAST)#9001", xenia.first())
        assertFalse("droiddeck_wayland_game#25915" in xenia)

        val eden = SfFrameStats.candidateLayers(layers, "dev.eden.eden_emulator", "com.overclocked.launcher")
        assertEquals("SurfaceView[dev.eden.eden_emulator/.EmulationActivity](BLAST)#9101", eden.first())
        assertFalse("droiddeck_wayland_game#25915" in eden)
    }

    @Test fun odinDroidDeckWaylandLatencyReadsAboutThirtyFps() {
        // Real `dumpsys SurfaceFlinger --latency droiddeck_wayland_game#25915` tail from the
        // Odin 3 Pro (Steam Big Picture, ~30 FPS). --latency keeps a 128-frame ring, so the
        // earlier rows are filled in at the same ~32.95 ms cadence as the captured rows.
        val captured = listOf(
            "98205302630666  98205306419357  98205302630666",
            "98205335585666  98205339374357  98205335585666",
            "98205368966207  98205372337429  98205368966207",
            "98205401503666  98205405295190  98205401503666",
            "98205434461666  9223372036854775807     98205434461666",
        )
        val step = 32_958_611L
        val first = 98_205_306_430_666L to 98_205_302_630_666L
        val earlier = (40 downTo 1).map { k ->
            "${first.second - k * step}  ${first.first - k * step}  ${first.second - k * step}"
        }
        val dump = (listOf("8333333") + earlier + captured).joinToString("\n")
        // Sample clock just after the pending row's desired present time.
        val now = 98_205_434_461_666L + 1_000_000L
        val fps = SfFrameStats.fpsFromLatency(dump, now)
        assertTrue("fps=$fps", fps != null && fps in 29..31)
    }

    @Test fun parseFocusedPackageReadsDisplaysDump() {
        val displaysDump = """
            Display: mDisplayId=0
              mCurrentFocus=Window{b6c4e14 u0 com.droiddeck.launcher/com.droiddeck.launcher.SessionActivity}
              mFocusedApp=ActivityRecord{e1818d0 u0 com.droiddeck.launcher/.SessionActivity t2458}
        """.trimIndent()
        assertEquals("com.droiddeck.launcher", SfFrameStats.parseFocusedPackage(displaysDump))
        assertNull(SfFrameStats.parseFocusedPackage("Display: mDisplayId=0\n"))
    }
}
