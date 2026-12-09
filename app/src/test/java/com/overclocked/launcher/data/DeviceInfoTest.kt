package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceInfoTest {
    @Test fun odin3FromModel() {
        assertEquals("AYN Odin 3", friendlyDeviceName("AYN", "Odin3", "odin3"))
        assertEquals("AYN Odin 3", friendlyDeviceName("ayn", "ODIN 3 Pro", "dinorog"))
        assertEquals("AYN Odin 3 Portal", friendlyDeviceName("AYN", "Odin3Portal", ""))
        assertEquals("AYN Odin 2", friendlyDeviceName("AYN", "Odin2", "odin2"))
    }

    @Test fun retroidPocket6() {
        assertEquals("Retroid Pocket 6", friendlyDeviceName("Retroid", "Pocket 6", "rp6"))
        assertEquals("Retroid Pocket 5", friendlyDeviceName("Retroid", "retroidpocket5", ""))
    }

    @Test fun unknownFallsBackToManufacturerModel() {
        assertEquals("Acme Handheld X", friendlyDeviceName("Acme", "Handheld X", "foo"))
    }

    @Test fun snapdragon8Elite() {
        assertEquals("Snapdragon 8 Elite", friendlyChipName("SM8750"))
        assertEquals("Snapdragon 8 Elite", friendlyChipName("sm8750-ab"))
        assertEquals("Snapdragon 8 Gen 2", friendlyChipName("SM8550"))
    }

    @Test fun chipFallback() {
        assertEquals("SM9999", friendlyChipName("SM9999"))
        assertEquals("qcom", friendlyChipName(null, "qcom"))
        assertEquals("Unknown", friendlyChipName(null, null))
        assertEquals("Unknown", friendlyChipName("  ", "  "))
    }
}
