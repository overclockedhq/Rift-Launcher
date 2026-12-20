package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * R2 Bug 17 (Dec 20, 2026): Switch DLC/update packages
 * folded into the base game at scan time. Astral Chain
 * listed twice on Chris's Odin because its DLC package
 * scanned in as its own game. These tests pin the
 * title-id classification (base low-13-bits zero, update
 * bit 11, add-on bit 12 + index), the shared base key
 * that groups a game's packages, the tag fallback, and
 * the DLC display naming.
 */
class RomScannerDlcFoldTest {

    @Test
    fun `astral chain base dlc and update share one base key`() {
        // Astral Chain: base 010073F004222000,
        // DLC 010073F004223001, update 010073F004223800.
        val base = RomScanner.classifySwitchPackage("astral chain [010073f004222000][v0]")
        val dlc = RomScanner.classifySwitchPackage("astral chain [010073f004223001][v0]")
        val upd = RomScanner.classifySwitchPackage("astral chain [010073f004223800][v65536]")
        assertEquals(RomScanner.PackageKind.BASE, base.first)
        assertEquals(RomScanner.PackageKind.DLC, dlc.first)
        assertEquals(RomScanner.PackageKind.UPDATE, upd.first)
        assertNotNull(base.second)
        assertEquals(base.second, dlc.second)
        assertEquals(base.second, upd.second)
    }

    @Test
    fun `botw update with bit 12 and 800 classifies as update`() {
        // BOTW: base 01007EF00011E000, update 01007EF00011F800,
        // DLC 01007EF00011F001 / 01007EF00011F002.
        val base = RomScanner.classifySwitchPackage("zelda botw [01007ef00011e000]")
        val upd = RomScanner.classifySwitchPackage("zelda botw [01007ef00011f800]")
        val dlc1 = RomScanner.classifySwitchPackage("zelda botw [01007ef00011f001]")
        val dlc2 = RomScanner.classifySwitchPackage("zelda botw [01007ef00011f002]")
        assertEquals(RomScanner.PackageKind.BASE, base.first)
        assertEquals(RomScanner.PackageKind.UPDATE, upd.first)
        assertEquals(RomScanner.PackageKind.DLC, dlc1.first)
        assertEquals(RomScanner.PackageKind.DLC, dlc2.first)
        assertEquals(base.second, upd.second)
        assertEquals(base.second, dlc1.second)
        assertEquals(base.second, dlc2.second)
    }

    @Test
    fun `tag fallback classifies dlc and update words`() {
        assertEquals(
            RomScanner.PackageKind.DLC,
            RomScanner.classifySwitchPackage("astral chain dlc").first
        )
        assertEquals(
            RomScanner.PackageKind.DLC,
            RomScanner.classifySwitchPackage("astral chain [dlc]").first
        )
        assertEquals(
            RomScanner.PackageKind.UPDATE,
            RomScanner.classifySwitchPackage("astral chain update v1.1.0").first
        )
        assertEquals(
            RomScanner.PackageKind.BASE,
            RomScanner.classifySwitchPackage("astral chain").first
        )
    }

    @Test
    fun `title key strips package words and versions for matching`() {
        assertEquals(
            RomScanner.packageTitleKey("Astral Chain"),
            RomScanner.packageTitleKey("Astral Chain DLC")
        )
        assertEquals(
            RomScanner.packageTitleKey("Astral Chain"),
            RomScanner.packageTitleKey("Astral Chain Update v1.1.0")
        )
    }

    @Test
    fun `dlc display title drops base name and dlc word`() {
        assertEquals(
            "The Ancient Treasure",
            RomScanner.dlcDisplayTitle("Astral Chain The Ancient Treasure DLC", "Astral Chain", 0)
        )
        assertEquals(
            "DLC 1",
            RomScanner.dlcDisplayTitle("Astral Chain DLC", "Astral Chain", 0)
        )
    }
}
