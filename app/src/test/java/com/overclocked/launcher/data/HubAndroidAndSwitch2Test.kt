package com.overclocked.launcher.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubAndroidAndSwitch2Test {
    @Test fun packageMapDropsImpersonationIds() {
        val spoof = listOf(
            "com.miHoYo.Yuanshen",
            "com.antutu.ABenchMark",
            "com.ludashi.benchmark",
            "com.tencent.ig",
        )
        spoof.forEach { id ->
            assertFalse(EmulatorPackages.allKnownPackages().contains(id))
        }
        assertEquals(
            listOf("dev.eden.eden_emulator", "dev.legacy.eden_emulator"),
            EmulatorPackages.packagesFor("eden", spoof),
        )
        assertEquals(listOf("com.K1rAQu.Machlator"), EmulatorPackages.packagesFor("machlator", spoof))
        assertFalse(EmulatorLaunch.knownPackages("Eden").any { it in spoof })
        assertFalse(EmulatorLaunch.knownPackages("Lemon").any { it in spoof })
    }

    @Test fun parsesValidAndroidBlock() {
        val obj = Json.parseToJsonElement(
            """{"packages":["dev.eden.eden_emulator"],"launch":{"component":"org.yuzu.yuzu_emu.activities.EmulationActivity","action":"android.intent.action.VIEW","data":"content","flags":["grant_read"]}}"""
        ) as JsonObject
        val parsed = parseHubAndroid(obj)
        assertEquals(listOf("dev.eden.eden_emulator"), parsed.packages)
        assertEquals("content", parsed.launch?.data)
        assertEquals("org.yuzu.yuzu_emu.activities.EmulationActivity", parsed.launch?.component)
    }

    @Test fun dropsBadLaunchData() {
        val obj = Json.parseToJsonElement(
            """{"launch":{"action":"android.intent.action.VIEW","data":"javascript"}}"""
        ) as JsonObject
        assertNull(parseHubAndroid(obj).launch)
    }

    @Test fun buildsHubLaunchSpec() {
        val spec = HubLaunchSpec(
            component = "org.yuzu.yuzu_emu.activities.EmulationActivity",
            data = "content",
            flags = listOf("grant_read"),
        )
        val rom = "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fswitch%2FGame.nsp"
        val built = buildHubLaunchSpecs(spec, "dev.eden.eden_emulator", rom, "Game", GameSystem.SWITCH).single()
        assertEquals(rom, built.data)
        assertEquals(rom, built.grantUri)
    }

    @Test fun switch2FoldersMapToSwitch() {
        assertEquals(GameSystem.SWITCH, RomScanner.matchSystem("switch2"))
        assertEquals(GameSystem.SWITCH, RomScanner.matchSystem("Switch 2"))
        assertEquals(GameSystem.SWITCH, RomScanner.matchSystem("nintendo switch"))
        assertEquals(GameSystem.SWITCH, RomScanner.matchSystem("switch"))
    }

    @Test fun detectsSwitch2FromFolderAndExtension() {
        assertTrue(Switch2Support.detect("content://x/document/primary%3AROMs%2Fswitch2%2FGame.nsp"))
        assertTrue(Switch2Support.detect("/storage/emulated/0/ROMs/Switch 2/Game.nsp"))
        assertTrue(Switch2Support.detect("/roms/switch/Game.nup"))
        assertFalse(Switch2Support.detect("/roms/switch/Game.nsp"))
        assertTrue(
            GameEntry("SWITCH:1", "Game", GameSystem.SWITCH, emptyList(), switch2 = true).isSwitch2Game()
        )
    }

    @Test fun hubSystemsKeepSwitchAndSwitch2Apart() {
        assertEquals(listOf("Switch"), DefaultEmulators.hubSystems(GameSystem.SWITCH))
        assertTrue(DefaultEmulators.catalogForSystem(GameSystem.SWITCH, listOf(
            EmulatorEntry("asterwake", "Asterwake", "Switch & Switch 2", null, ApkPick.SINGLE, "https://example.com", false)
        ), emptyList()).any { it.id == "asterwake" })
    }
}
