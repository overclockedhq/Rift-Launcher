package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewConsolesTest {
    @Test fun folderAliasesMatchNewConsoles() {
        assertEquals(GameSystem.PS4, RomScanner.matchSystem("ps4"))
        assertEquals(GameSystem.PS4, RomScanner.matchSystem("PS4"))
        assertEquals(GameSystem.PS4, RomScanner.matchSystem("PlayStation 4"))
        assertEquals(GameSystem.PS5, RomScanner.matchSystem("ps5"))
        assertEquals(GameSystem.PS5, RomScanner.matchSystem("PS5"))
        assertEquals(GameSystem.ATARI7800, RomScanner.matchSystem("atari7800"))
        assertEquals(GameSystem.ATARI7800, RomScanner.matchSystem("Atari 7800"))
        assertEquals(GameSystem.ATARI_LYNX, RomScanner.matchSystem("lynx"))
        assertEquals(GameSystem.ATARI_JAGUAR, RomScanner.matchSystem("jaguar"))
        assertEquals(GameSystem.VIRTUAL_BOY, RomScanner.matchSystem("virtual boy"))
        assertEquals(GameSystem.POKEMON_MINI, RomScanner.matchSystem("pokemon mini"))
        assertEquals(GameSystem.THREEDO, RomScanner.matchSystem("3do"))
        assertEquals(GameSystem.NEOGEO_CD, RomScanner.matchSystem("neo geo cd"))
        assertEquals(GameSystem.NEOGEO, RomScanner.matchSystem("neogeo"))
        assertEquals(GameSystem.DOS, RomScanner.matchSystem("dos"))
        assertEquals(GameSystem.ATARI2600, RomScanner.matchSystem("atari"))
        assertEquals(GameSystem.PS3, RomScanner.matchSystem("ps3"))
    }

    @Test fun extensionsCoverCommonDumps() {
        assertTrue("pkg" in GameSystem.PS4.extensions)
        assertTrue("iso" in GameSystem.PS4.extensions)
        assertTrue("pkg" in GameSystem.PS5.extensions)
        assertTrue("zar" in GameSystem.PS5.extensions)
        assertTrue("a78" in GameSystem.ATARI7800.extensions)
        assertTrue("lnx" in GameSystem.ATARI_LYNX.extensions)
        assertTrue("j64" in GameSystem.ATARI_JAGUAR.extensions)
        assertTrue("vb" in GameSystem.VIRTUAL_BOY.extensions)
        assertTrue("min" in GameSystem.POKEMON_MINI.extensions)
        assertTrue("cue" in GameSystem.THREEDO.extensions)
        assertTrue("chd" in GameSystem.NEOGEO_CD.extensions)
        assertTrue("dosz" in GameSystem.DOS.extensions)
        assertTrue("zip" in GameSystem.DOS.extensions)
        assertFalse(GameSystem.MAC.isRomSystem)
        assertEquals("Mac", GameSystem.MAC.label)
    }

    @Test fun hubSystemsMapNewConsoles() {
        assertEquals(listOf("PS4"), DefaultEmulators.hubSystems(GameSystem.PS4))
        assertEquals(listOf("PS5"), DefaultEmulators.hubSystems(GameSystem.PS5))
        assertTrue(DefaultEmulators.hubSystems(GameSystem.MAC).any { it.equals("macOS", ignoreCase = true) })
        assertFalse(DefaultEmulators.hubSystems(GameSystem.PC).any { it.contains("mac", ignoreCase = true) })
        val bachata = EmulatorEntry("bachata", "Bachata S4", "PS4", null, ApkPick.SINGLE, "https://example.com", false)
        val capy = EmulatorEntry("capyps5", "CapyPS5", "PS5", null, ApkPick.SINGLE, "https://example.com", false)
        val mach = EmulatorEntry("machlator", "Machlator", "macOS", null, ApkPick.SINGLE, "https://example.com", false)
        val dos = EmulatorEntry("magic-dosbox", "Magic DOSBox", "DOS", null, ApkPick.SINGLE, "https://example.com", false)
        val retro = EmulatorEntry("retroarch", "RetroArch", "Multi-system", null, ApkPick.SINGLE, "https://example.com", false)
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.PS4, listOf(bachata), emptyList()).any { it.id == "bachata" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.PS5, listOf(capy), emptyList()).any { it.id == "capyps5" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.MAC, listOf(mach), emptyList()).any { it.id == "machlator" })
        assertFalse(DefaultEmulators.catalogForSystem(GameSystem.PC, listOf(mach), emptyList()).any { it.id == "machlator" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.DOS, listOf(dos, retro), emptyList()).map { it.id }.containsAll(listOf("magic-dosbox", "retroarch")))
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.ATARI7800, listOf(retro), emptyList()).any { it.id == "retroarch" })
    }

    @Test fun retroArchCoresForNewRetroSystems() {
        assertEquals("prosystem", EmulatorLaunch.retroArchCore(GameSystem.ATARI7800))
        assertEquals("handy", EmulatorLaunch.retroArchCore(GameSystem.ATARI_LYNX))
        assertEquals("virtualjaguar", EmulatorLaunch.retroArchCore(GameSystem.ATARI_JAGUAR))
        assertEquals("mednafen_vb", EmulatorLaunch.retroArchCore(GameSystem.VIRTUAL_BOY))
        assertEquals("pokemini", EmulatorLaunch.retroArchCore(GameSystem.POKEMON_MINI))
        assertEquals("opera", EmulatorLaunch.retroArchCore(GameSystem.THREEDO))
        assertEquals("neocd", EmulatorLaunch.retroArchCore(GameSystem.NEOGEO_CD))
        assertEquals("dosbox_pure", EmulatorLaunch.retroArchCore(GameSystem.DOS))
        assertNull(EmulatorLaunch.retroArchCore(GameSystem.PS4))
        assertNull(EmulatorLaunch.retroArchCore(GameSystem.PS5))
    }

    @Test fun bachataLaunchNeedsTitleIdAndOpenOnlyStayParked() {
        val variant = EmulatorLaunch.variantsFor("Bachata S4")!!.single()
        val rom = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fps4%2FBloodborne"
        assertTrue(EmulatorLaunch.build(variant, "com.bachatas4.android.github", rom, GameSystem.PS4, "Bloodborne").isEmpty())
        val spec = EmulatorLaunch.build(variant, "com.bachatas4.android", rom, GameSystem.PS4, "Bloodborne CUSA03173", "CUSA03173").single()
        assertEquals("com.bachatas4.android.DirectLaunchActivity", spec.className)
        assertEquals("CUSA03173", spec.extras["game_id"])
        assertNull(EmulatorLaunch.variantsFor("CapyPS5"))
        assertNull(EmulatorLaunch.variantsFor("Machlator"))
        assertNull(EmulatorLaunch.variantsFor("Magic DOSBox"))
        assertEquals(listOf("com.bachatas4.android", "com.bachatas4.android.github"), EmulatorPackages.packagesFor("bachata"))
        assertEquals(listOf("bruenor.magicbox"), EmulatorPackages.packagesFor("magic-dosbox"))
    }

    @Test fun retroAchievementsIdsForSupportedNewSystems() {
        assertEquals(51, RetroAchievements.RA_CONSOLE_IDS[GameSystem.ATARI7800])
        assertEquals(13, RetroAchievements.RA_CONSOLE_IDS[GameSystem.ATARI_LYNX])
        assertEquals(17, RetroAchievements.RA_CONSOLE_IDS[GameSystem.ATARI_JAGUAR])
        assertEquals(28, RetroAchievements.RA_CONSOLE_IDS[GameSystem.VIRTUAL_BOY])
        assertEquals(24, RetroAchievements.RA_CONSOLE_IDS[GameSystem.POKEMON_MINI])
        assertEquals(43, RetroAchievements.RA_CONSOLE_IDS[GameSystem.THREEDO])
        assertEquals(56, RetroAchievements.RA_CONSOLE_IDS[GameSystem.NEOGEO_CD])
        assertEquals(26, RetroAchievements.RA_CONSOLE_IDS[GameSystem.DOS])
        assertNull(RetroAchievements.RA_CONSOLE_IDS[GameSystem.PS4])
        assertNull(RetroAchievements.RA_CONSOLE_IDS[GameSystem.MAC])
    }
}
