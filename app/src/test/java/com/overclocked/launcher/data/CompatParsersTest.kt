package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatParsersTest {
    @Test fun edenMapsKnownKeysAndPrefersPerGame() {
        val global = """
            [Renderer]
            resolution_setup=2
            gpu_accuracy=0
            use_vsync=2
            shader_backend=2
            use_docked_mode=0
            [GpuDriver]
            driver_path=/storage/emulated/0/Download/Turnip_v26.0.0_R8.zip
        """.trimIndent()
        val perGame = """
            [Renderer]
            resolution_setup=4
            use_docked_mode=1
        """.trimIndent()
        val parsed = EmulatorSettingsParse.eden(global, perGame)
        assertEquals("2x", parsed.settings["res_scale"])
        assertEquals("Docked", parsed.settings["mode"])
        assertEquals("Normal", parsed.settings["accuracy"])
        assertEquals("FIFO (on)", parsed.settings["vsync"])
        assertEquals("SPIR-V", parsed.settings["shader_backend"])
        assertEquals("Turnip_v26.0.0_R8.zip", parsed.driverHint)
        assertEquals("Turnip (Mesa)", parsed.settings["gpu_driver"])
    }

    @Test fun ppssppAndDolphinAndPcsx2() {
        val psp = EmulatorSettingsParse.ppsspp(
            """
            [Graphics]
            GraphicsBackend=3
            InternalResolution=2
            FrameSkip=0
            AutoFrameSkip=False
            InflightFrames=1
            TextureFiltering=3
            CustomDriver=Turnip_v25.zip
            """.trimIndent(),
            null,
        )
        assertEquals("Vulkan", psp.settings["backend"])
        assertEquals("2x", psp.settings["res"])
        assertEquals("Off", psp.settings["frameskip"])
        assertEquals("Up to 1", psp.settings["buffer"])
        assertEquals("Linear", psp.settings["tex_filter"])

        val dolphin = EmulatorSettingsParse.dolphin(
            "[Settings]\nInternalResolution=3\nShaderCompilationMode=0\nWaitForShadersBeforeStarting=True\n[Hacks]\nEFBAccessEnable=False\n",
            "[Core]\nGFXBackend=Vulkan\nCPUThread=True\n",
            "[Core]\nGFXBackend=OGL\n",
        )
        assertEquals("OpenGL", dolphin.settings["backend"])
        assertEquals("3x", dolphin.settings["ir"])
        assertEquals("On", dolphin.settings["skip_efb"])
        assertEquals("On", dolphin.settings["dual_core"])

        val ps2 = EmulatorSettingsParse.pcsx2(
            "[EmuCore/GS]\nRenderer=14\nupscale_multiplier=2\naccurate_blending_unit=1\n[EmuCore/Speedhacks]\nEECycleRate=0\nEECycleSkip=0\nvuThread=true\n",
            null,
        )
        assertEquals("Vulkan", ps2.settings["renderer"])
        assertEquals("2x", ps2.settings["upscale"])
        assertEquals("0 (default)", ps2.settings["ee_rate"])
        assertTrue(ps2.settings["speedhacks"]!!.contains("MTVU"))
    }

    @Test fun driverMetaAndFpsSummary() {
        val meta = DriverLibrary.parseMetaJson(
            """{"name":"Turnip v27.0.0-R3","driverVersion":"Vulkan 1.4.335","packageVersion":"R2"}""",
            "fallback.zip",
        )
        assertEquals("Turnip v27.0.0-R3", meta.first)
        assertEquals("Vulkan 1.4.335", meta.second)
        val fallback = DriverLibrary.parseMetaJson("not json", "MyDriver.zip")
        assertEquals("MyDriver.zip", fallback.first)

        val start = 0L
        val samples = (0 until 20).map { i ->
            SessionFpsMath.Sample(25_000L + i * 2_000L, if (i == 3) 180 else 58)
        } + SessionFpsMath.Sample(5_000L, 12)
        val summary = SessionFpsMath.summarize(samples, start)!!
        assertTrue(summary.avg in 50.0..65.0)
        assertTrue(summary.peak <= 70.0)
        assertNull(SessionFpsMath.summarize(listOf(SessionFpsMath.Sample(1_000L, 60)), start))
    }

    @Test fun allowlistRejectsTraversal() {
        assertTrue(CompatConfigAccess.isAllowlistedAndroidData("/storage/emulated/0/Android/data/dev.eden.eden_emulator/files/config/config.ini"))
        assertTrue(!CompatConfigAccess.isAllowlistedAndroidData("/storage/emulated/0/Android/data/dev.eden.eden_emulator/files/../secret"))
        assertTrue(!CompatConfigAccess.isAllowlistedAndroidData("/data/data/dev.eden.eden_emulator/files/config/config.ini"))
    }
}
