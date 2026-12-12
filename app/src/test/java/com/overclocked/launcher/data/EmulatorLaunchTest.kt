package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorLaunchTest {
    private val primaryRom = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fpsp%2FGod%20of%20War.iso"
    private val sdRom = "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AROMs/document/1A2B-3C4D%3AROMs%2Fsnes%2FMario+World.sfc"

    @Test fun safPrimaryMapsToEmulatedStorage() {
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", EmulatorLaunch.safToPath(primaryRom))
    }

    @Test fun safSdCardMapsToVolumeAndKeepsPlus() {
        assertEquals("/storage/1A2B-3C4D/ROMs/snes/Mario+World.sfc", EmulatorLaunch.safToPath(sdRom))
    }

    @Test fun nonExternalProviderDoesNotMap() {
        assertNull(EmulatorLaunch.safToPath("content://com.google.android.apps.docs.storage/document/acc%3D1%3Bdoc%3D2"))
        assertNull(EmulatorLaunch.safToPath("content://com.android.providers.downloads.documents/document/42"))
        assertEquals("/sdcard/x.iso", EmulatorLaunch.safToPath("/sdcard/x.iso"))
    }

    @Test fun ppssppUsesViewWithContentAndGrant() {
        val v = EmulatorLaunch.variantsFor("PPSSPP")!!.first()
        val s = EmulatorLaunch.build(v, "org.ppsspp.ppssppgold", primaryRom, GameSystem.PSP).single()
        assertEquals(EmulatorLaunch.VIEW, s.action)
        assertEquals("org.ppsspp.ppsspp.PpssppActivity", s.className)
        assertEquals(primaryRom, s.data)
        assertEquals(primaryRom, s.grantUri)
        assertTrue(s.clearTask)
    }

    @Test fun dolphinAutoStartAndMmjrPath() {
        val vs = EmulatorLaunch.variantsFor("Dolphin")!!
        val official = EmulatorLaunch.build(vs[0], "org.dolphinemu.dolphinemu", primaryRom, GameSystem.GAMECUBE).single()
        assertEquals(primaryRom, official.extras["AutoStartFile"])
        val mmjr = EmulatorLaunch.build(vs.first { "org.mm.jr" in it.packages }, "org.mm.jr", primaryRom, GameSystem.GAMECUBE).single()
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", mmjr.extras["AutoStartFile"])
    }

    @Test fun duckstationBootPathNoResume() {
        val s = EmulatorLaunch.build(EmulatorLaunch.variantsFor("DuckStation")!!.first(), "com.github.stenzek.duckstation", primaryRom, GameSystem.PS1).single()
        assertEquals(primaryRom, s.extras["bootPath"])
        assertEquals(false, s.extras["resumeState"])
        assertEquals(primaryRom, s.grantUri)
    }

    @Test fun netherAndAetherShareRecipe() {
        val s = EmulatorLaunch.build(EmulatorLaunch.variantsFor("NetherSX2")!!.first(), "xyz.aethersx2.android", primaryRom, GameSystem.PS2).single()
        assertEquals("xyz.aethersx2.android.EmulationActivity", s.className)
        assertEquals(primaryRom, s.extras["bootPath"])
    }

    @Test fun edenAndSudachiUseTechDiscovered() {
        val e = EmulatorLaunch.build(EmulatorLaunch.variantsFor("Eden")!!.first(), "dev.eden.eden_emulator", primaryRom, GameSystem.SWITCH).single()
        assertEquals(EmulatorLaunch.NFC_TECH, e.action)
        assertEquals("org.yuzu.yuzu_emu.activities.EmulationActivity", e.className)
        assertEquals(primaryRom, e.data)
        val su = EmulatorLaunch.build(EmulatorLaunch.variantsFor("Sudachi")!!.first(), "org.sudachi.sudachi_emu", primaryRom, GameSystem.SWITCH).single()
        assertEquals("org.sudachi.sudachi_emu.activities.EmulationActivity", su.className)
    }

    @Test fun melonDsLaunchRomExtraUri() {
        val s = EmulatorLaunch.build(EmulatorLaunch.variantsFor("MelonDS")!!.first(), "me.magnum.melonds", primaryRom, GameSystem.DS).single()
        assertEquals("me.magnum.melonds.LAUNCH_ROM", s.action)
        assertEquals(primaryRom, s.extras["uri"])
        assertNull(s.data)
    }

    @Test fun drasticNeedsPathElseNothing() {
        val v = EmulatorLaunch.variantsFor("DraStic")!!.first()
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", EmulatorLaunch.build(v, "com.dsemu.drastic", primaryRom, GameSystem.DS).single().extras["GAMEPATH"])
        // Unmappable provider: no direct launch, caller opens the app.
        assertTrue(EmulatorLaunch.build(v, "com.dsemu.drastic", "content://com.android.providers.downloads.documents/document/42", GameSystem.DS).isEmpty())
    }

    @Test fun retroArchCorePathAndConfig() {
        val v = EmulatorLaunch.variantsFor("RetroArch")!!.first()
        val s = EmulatorLaunch.build(v, "com.retroarch.aarch64", sdRom, GameSystem.SNES).single()
        assertEquals("com.retroarch.browser.retroactivity.RetroActivityFuture", s.className)
        assertEquals("/storage/1A2B-3C4D/ROMs/snes/Mario+World.sfc", s.extras["ROM"])
        assertEquals("/data/data/com.retroarch.aarch64/cores/snes9x_libretro_android.so", s.extras["LIBRETRO"])
        assertEquals("/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg", s.extras["CONFIGFILE"])
        assertTrue(s.clearTop)
    }

    @Test fun retroArchFallsBackWithoutCoreOrPath() {
        val v = EmulatorLaunch.variantsFor("RetroArch")!!.first()
        assertTrue(EmulatorLaunch.build(v, "com.retroarch.aarch64", primaryRom, GameSystem.XBOX).isEmpty())
        assertTrue(EmulatorLaunch.build(v, "com.retroarch.aarch64", "content://com.android.providers.downloads.documents/document/42", GameSystem.SNES).isEmpty())
    }

    @Test fun xenDroidPlusUsesGameUriPathAndContentData() {
        val v = EmulatorLaunch.variantsFor("Xendroid+")!!.first()
        val specs = EmulatorLaunch.build(v, "xendroid.compose.fork", primaryRom, GameSystem.XBOX360)
        val s = specs.first()
        assertEquals("xendroid.compose.EmulatorHostActivity", s.className)
        assertEquals(EmulatorLaunch.XENDROID_ACTION, s.action)
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", s.extras["game_uri"])
        assertEquals(primaryRom, s.data)
        assertEquals(primaryRom, s.grantUri)
        assertEquals(EmulatorLaunch.VIEW, specs[1].action)
        assertTrue("xendroid.compose" in EmulatorLaunch.knownPackages("XenDroid"))
    }

    @Test fun armsx3PathExtraAndMarker() {
        val v = EmulatorLaunch.variantsFor("ARMSX3")!!.first()
        val s = EmulatorLaunch.build(v, "com.armsx3", primaryRom, GameSystem.PS3).single()
        assertEquals("com.armsx2.MainActivity", s.className)
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", s.extras["path"])
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", s.data)
        val marker = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fps3%2FDemons.ps3"
        val m = EmulatorLaunch.build(v, "com.armsx3", marker, GameSystem.PS3, "Demons", " blus30443\n").single()
        assertEquals("/storage/emulated/0/Android/data/com.armsx3/files/config/dev_hdd0/game/BLUS30443", m.extras["path"])
        assertTrue(EmulatorLaunch.build(v, "com.armsx3", "content://com.android.providers.downloads.documents/document/4", GameSystem.PS3).isEmpty())
    }

    @Test fun armsx2PathExtraAndPackages() {
        val v = EmulatorLaunch.variantsFor("ARMSX2")!!.first()
        val s = EmulatorLaunch.build(v, "com.armsx2", primaryRom, GameSystem.PS2).single()
        assertEquals("com.armsx2.Main", s.className)
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", s.extras["path"])
        assertEquals(primaryRom, s.data)
        assertTrue("come.nanodata.armsx2" in EmulatorLaunch.knownPackages("ARMSX2"))
    }

    @Test fun vita3kTitleIdFromStubAndName() {
        val v = EmulatorLaunch.variantsFor("Vita3K")!!.first()
        val stub = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fpsvita%2FGame.psvita"
        val s = EmulatorLaunch.build(v, "org.vita3k.emulator", stub, GameSystem.PSVITA, "Game", " pcse00546\n").single()
        assertEquals("org.vita3k.emulator.Emulator", s.className)
        assertEquals(listOf("-r", "PCSE00546"), s.extras["AppStartParameters"])
        val byName = EmulatorLaunch.build(v, "org.vita3k.emulator", stub, GameSystem.PSVITA, "Persona 4 Golden [PCSE00120]").single()
        assertEquals(listOf("-r", "PCSE00120"), byName.extras["AppStartParameters"])
        assertTrue(EmulatorLaunch.build(v, "org.vita3k.emulator", stub, GameSystem.PSVITA, "No Id Here").isEmpty())
    }

    @Test fun x360MobileDeepLinkAndLegacy() {
        val v = EmulatorLaunch.variantsFor("X360 Mobile")!!.first()
        val s = EmulatorLaunch.build(v, "emu.x360mobile.com", primaryRom, GameSystem.XBOX360).single()
        assertEquals("emu.x360mobile.com.MainActivity", s.className)
        assertTrue(s.data!!.startsWith("x360mobile://launch?uri=file%3A%2F%2F%2Fstorage%2Femulated%2F0%2F"))
        assertEquals(true, s.extras["x360mobile_frontend"])
        val legacy = EmulatorLaunch.build(v, "emu.x360.mobile", primaryRom, GameSystem.XBOX360).single()
        assertEquals("emu.x360.mobile.X360MobileGameLaunchActivity", legacy.className)
        assertEquals(primaryRom, legacy.data)
        assertEquals(primaryRom, legacy.grantUri)
    }

    @Test fun yabaAndHakuxRecipes() {
        val y = EmulatorLaunch.build(
            EmulatorLaunch.variantsFor("Yaba Sanshiro")!!.first(),
            "org.devmiyax.yabasanshioro2.pro", primaryRom, GameSystem.SATURN
        ).single()
        assertEquals("org.uoyabause.android.Yabause", y.className)
        assertEquals(primaryRom, y.extras["org.uoyabause.android.FileNameUri"])
        assertEquals(primaryRom, y.grantUri)
        val h = EmulatorLaunch.build(
            EmulatorLaunch.variantsFor("hakuX")!!.first(),
            "com.rfandango.haku_x", primaryRom, GameSystem.XBOX
        ).single()
        assertEquals("com.rfandango.haku_x.LauncherActivity", h.className)
        assertEquals(primaryRom, h.data)
        assertEquals("/storage/emulated/0/ROMs/psp/God of War.iso", h.extras["rom_path"])
    }

    @Test fun parkedAndUnknownOpenTheApp() {
        assertNull(EmulatorLaunch.variantsFor("MAME4droid"))
        assertNull(EmulatorLaunch.variantsFor("Winlator"))
        assertNull(EmulatorLaunch.variantsFor("Xemu"))
    }

    @Test fun everyOfferedEmulatorHasAnAnswer() {
        // Each choice either has a recipe or is a known open-the-app case; no crash.
        GameSystem.entries.flatMap { listOf(it.defaultEmulator) + it.alternates }.distinct().forEach { name ->
            EmulatorLaunch.variantsFor(name)?.forEach { v ->
                EmulatorLaunch.build(v, v.packages.firstOrNull() ?: "x.y", primaryRom, GameSystem.SNES)
            }
        }
    }
}
