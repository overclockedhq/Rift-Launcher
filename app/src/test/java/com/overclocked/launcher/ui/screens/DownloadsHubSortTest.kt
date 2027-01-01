package com.overclocked.launcher.ui.screens

import com.overclocked.launcher.data.ApkPick
import com.overclocked.launcher.data.EmulatorEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsHubSortTest {
    @Test
    fun emulatorNamesSortCaseInsensitiveAz() {
        val entries = listOf(
            emu("zeta", "zeta"),
            emu("Eden", "Eden"),
            emu("armsx2", "ARMSX2"),
        )
        assertEquals(
            listOf("ARMSX2", "Eden", "zeta"),
            sortEmulatorsAz(entries).map { it.name },
        )
    }

    private fun emu(id: String, name: String) = EmulatorEntry(
        id = id,
        name = name,
        systems = "Multi-system",
        githubRepo = null,
        apkPick = ApkPick.SINGLE,
        fallbackUrl = "https://example.com",
        pcOnly = false,
    )
}
