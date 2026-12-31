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
        assertEquals(GameSystem.PS3, RomScanner.matchSystem("ps3"))
        assertEquals(GameSystem.ATARI7800, RomScanner.matchSystem("atari7800"))
        assertEquals(GameSystem.ATARI7800, RomScanner.matchSystem("Atari 7800"))
        assertEquals(GameSystem.ATARI_LYNX, RomScanner.matchSystem("atarilynx"))
        assertEquals(GameSystem.ATARI_LYNX, RomScanner.matchSystem("Lynx"))
        assertEquals(GameSystem.ATARI_JAGUAR, RomScanner.matchSystem("jaguar"))
        assertEquals(GameSystem.ATARI2600, RomScanner.matchSystem("atari"))
        assertEquals(GameSystem.VIRTUAL_BOY, RomScanner.matchSystem("virtualboy"))
        assertEquals(GameSystem.POKEMON_MINI, RomScanner.matchSystem("pokemini"))
        assertEquals(GameSystem.THREEDO, RomScanner.matchSystem("3do"))
        assertEquals(GameSystem.NEOGEO_CD, RomScanner.matchSystem("neocd"))
        assertEquals(GameSystem.NEOGEO_CD, RomScanner.matchSystem("Neo Geo CD"))
        assertEquals(GameSystem.NEOGEO, RomScanner.matchSystem("neogeo"))
        assertEquals(GameSystem.DOS, RomScanner.matchSystem("dos"))
        assertNull(RomScanner.matchSystem("mac"))
    }

    @Test fun extensionsCoverCommonDumps() {
        assertTrue("pkg" in GameSystem.PS4.extensions)
        assertTrue("ps4" in GameSystem.PS4.extensions)
        assertTrue("pkg" in GameSystem.PS5.extensions)
        assertTrue("a78" in GameSystem.ATARI7800.extensions)
        assertTrue("lnx" in GameSystem.ATARI_LYNX.extensions)
        assertTrue("j64" in GameSystem.ATARI_JAGUAR.extensions)
        assertTrue("vb" in GameSystem.VIRTUAL_BOY.extensions)
        assertTrue("min" in GameSystem.POKEMON_MINI.extensions)
        assertTrue("cue" in GameSystem.THREEDO.extensions)
        assertTrue("chd" in GameSystem.NEOGEO_CD.extensions)
        assertTrue("zip" in GameSystem.DOS.extensions)
        assertTrue("exe" in GameSystem.DOS.extensions)
        assertFalse(GameSystem.MAC.isRomSystem)
        assertFalse(GameSystem.PC.isRomSystem)
        assertEquals("Mac", GameSystem.MAC.label)
    }

    @Test fun hubSystemsMapPs4Ps5AndMac() {
        assertEquals(listOf("PS4"), DefaultEmulators.hubSystems(GameSystem.PS4))
        assertEquals(listOf("PS5"), DefaultEmulators.hubSystems(GameSystem.PS5))
        assertEquals(listOf("macOS"), DefaultEmulators.hubSystems(GameSystem.MAC))
        assertEquals(listOf("PC/x86"), DefaultEmulators.hubSystems(GameSystem.PC))
        val bachata = EmulatorEntry("bachata", "Bachata S4", "PS4", null, ApkPick.SINGLE, "https://example.com", false)
        val capy = EmulatorEntry("capyps5", "CapyPS5", "PS5", null, ApkPick.SINGLE, "https://example.com", false)
        val mach = EmulatorEntry("machlator", "Machlator", "macOS", null, ApkPick.PLAIN, "https://example.com", false)
        val retro = EmulatorEntry("retroarch", "RetroArch", "Multi-system", null, ApkPick.SINGLE, "https://example.com", false)
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.PS4, listOf(bachata, capy), emptyList()).any { it.id == "bachata" })
        assertFalse(DefaultEmulators.catalogForSystem(GameSystem.PS4, listOf(capy), emptyList()).any { it.id == "capyps5" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.PS5, listOf(capy), emptyList()).any { it.id == "capyps5" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.MAC, listOf(mach), emptyList()).any { it.id == "machlator" })
        assertFalse(DefaultEmulators.catalogForSystem(GameSystem.PC, listOf(mach), emptyList()).any { it.id == "machlator" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.ATARI7800, listOf(retro), emptyList()).any { it.id == "retroarch" })
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.DOS, listOf(retro), emptyList()).any { it.id == "retroarch" })
    }

    @Test fun retroArchCoresAndOpenOnlyEmulators() {
        assertEquals("prosystem", EmulatorLaunch.retroArchCore(GameSystem.ATARI7800))
        assertEquals("handy", EmulatorLaunch.retroArchCore(GameSystem.ATARI_LYNX))
        assertEquals("virtualjaguar", EmulatorLaunch.retroArchCore(GameSystem.ATARI_JAGUAR))
        assertEquals("mednafen_vb", EmulatorLaunch.retroArchCore(GameSystem.VIRTUAL_BOY))
        assertEquals("pokemini", EmulatorLaunch.retroArchCore(GameSystem.POKEMON_MINI))
        assertEquals("opera", EmulatorLaunch.retroArchCore(GameSystem.THREEDO))
        assertEquals("neocd", EmulatorLaunch.retroArchCore(GameSystem.NEOGEO_CD))
        assertEquals("dosbox_pure", EmulatorLaunch.retroArchCore(GameSystem.DOS))
        assertNull(EmulatorLaunch.variantsFor("CapyPS5"))
        assertNull(EmulatorLaunch.variantsFor("Machlator"))
        assertNull(EmulatorLaunch.variantsFor("Magic DosBox"))
        assertNull(EmulatorLaunch.variantsFor("Lemuroid"))
        val lynx = EmulatorLaunch.build(
            EmulatorLaunch.variantsFor("Lynx.emu")!!.first(),
            "com.explusalpha.LynxEmu",
            "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Flynx%2FChip.lnx",
            GameSystem.ATARI_LYNX,
        ).single()
        assertEquals("com.imagine.BaseActivity", lynx.className)
    }

    @Test fun bachataLaunchUsesImportedTitleId() {
        val variant = EmulatorLaunch.variantsFor("Bachata S4")!!.first()
        val specs = EmulatorLaunch.build(
            variant, "com.bachatas4.android",
            "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fps4%2FBloodborne",
            GameSystem.PS4, "Bloodborne", "CUSA00900",
        )
        assertEquals("com.bachatas4.android.DirectLaunchActivity", specs.single().className)
        assertEquals("CUSA00900", specs.single().extras["game_id"])
        assertTrue(
            EmulatorLaunch.build(
                variant, "com.bachatas4.android.github",
                "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fps4%2FGame",
                GameSystem.PS4, "No Id Here",
            ).isEmpty()
        )
        assertTrue("com.bachatas4.android.github" in EmulatorLaunch.knownPackages("Bachata S4"))
    }

    @Test fun sfoTitleIdReadsParamBlob() {
        val sfo = fakeSfo("TITLE_ID", "CUSA03173")
        assertEquals("CUSA03173", EmulatorLaunch.titleIdFromSfo(sfo))
        assertNull(EmulatorLaunch.titleIdFromSfo(byteArrayOf(1, 2, 3)))
    }

    @Test fun artworkAndAchievementIds() {
        assertEquals(60, MetadataAggregator.ScreenScraper.systemId(GameSystem.PS4))
        assertEquals(284, MetadataAggregator.ScreenScraper.systemId(GameSystem.PS5))
        assertEquals(41, MetadataAggregator.ScreenScraper.systemId(GameSystem.ATARI7800))
        assertEquals(146, MetadataAggregator.ScreenScraper.systemId(GameSystem.MAC))
        assertEquals(51, RetroAchievements.RA_CONSOLE_IDS[GameSystem.ATARI7800])
        assertEquals(13, RetroAchievements.RA_CONSOLE_IDS[GameSystem.ATARI_LYNX])
        assertEquals(26, RetroAchievements.RA_CONSOLE_IDS[GameSystem.DOS])
        assertNull(RetroAchievements.RA_CONSOLE_IDS[GameSystem.PS4])
    }

    private fun fakeSfo(key: String, value: String): ByteArray {
        val keyBytes = key.toByteArray(Charsets.US_ASCII) + 0
        val dataBytes = value.toByteArray(Charsets.US_ASCII) + 0
        val keyTable = 20 + 16
        val dataTable = keyTable + keyBytes.size
        val out = ByteArray(dataTable + dataBytes.size)
        out[0] = 0
        out[1] = 'P'.code.toByte()
        out[2] = 'S'.code.toByte()
        out[3] = 'F'.code.toByte()
        fun put32(at: Int, v: Int) {
            out[at] = (v and 0xff).toByte()
            out[at + 1] = ((v shr 8) and 0xff).toByte()
            out[at + 2] = ((v shr 16) and 0xff).toByte()
            out[at + 3] = ((v shr 24) and 0xff).toByte()
        }
        fun put16(at: Int, v: Int) {
            out[at] = (v and 0xff).toByte()
            out[at + 1] = ((v shr 8) and 0xff).toByte()
        }
        put32(8, keyTable)
        put32(12, dataTable)
        put32(16, 1)
        put16(20, 0)
        put32(24, dataBytes.size)
        put32(32, 0)
        keyBytes.copyInto(out, keyTable)
        dataBytes.copyInto(out, dataTable)
        return out
    }
}
