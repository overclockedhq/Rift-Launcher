package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultEmulatorsTest {
    private val eden = EmulatorEntry(
        id = "eden", name = "Eden", systems = "Switch",
        githubRepo = null, apkPick = ApkPick.STANDARD,
        fallbackUrl = "https://eden-emu.dev/", pcOnly = false,
        packageName = "dev.eden.eden_emulator",
    )
    private val banana = EmulatorEntry(
        id = "banana-native", name = "Banana Native", systems = "Switch & Switch 2",
        githubRepo = null, apkPick = ApkPick.SINGLE,
        fallbackUrl = "https://example.com", pcOnly = false,
        packageName = "dev.bananative.app",
    )
    private val asterwake = EmulatorEntry(
        id = "asterwake", name = "Asterwake", systems = "Switch & Switch 2",
        githubRepo = null, apkPick = ApkPick.SINGLE,
        fallbackUrl = "https://example.com", pcOnly = false,
        packageName = "dev.asterwake.android",
    )
    private val catalog = listOf(eden, banana, asterwake)

    @Test fun switchPickerListsSwitchSystemsOnly() {
        val names = DefaultEmulators.catalogForHubLabel("Switch", catalog, emptyList()).map { it.name }
        assertTrue(names.contains("Eden"))
        assertTrue(names.contains("Banana Native"))
        assertFalse(DefaultEmulators.supportsHubLabel(eden, "Switch 2"))
        assertTrue(DefaultEmulators.supportsHubLabel(banana, "Switch"))
        assertTrue(DefaultEmulators.supportsHubLabel(banana, "Switch 2"))
    }

    @Test fun switch2PickerListsSwitch2SystemsOnly() {
        val names = DefaultEmulators.catalogForHubLabel("Switch 2", catalog, emptyList()).map { it.name }
        assertEquals(listOf("Banana Native", "Asterwake"), names)
        assertFalse(names.contains("Eden"))
    }

    @Test fun installedFilterKeepsMappedPackages() {
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val switch = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList())
        assertEquals(listOf("Eden", "Banana Native"), switch.map { it.name })
        val switch2 = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList())
        assertEquals(listOf("Banana Native"), switch2.map { it.name })
    }

    @Test fun uninstalledSavedDefaultFallsBack() {
        val installed = DefaultEmulators.installedChoices(
            GameSystem.SWITCH, catalog, setOf("dev.bananative.app"), emptyList(),
        )
        assertEquals("Banana Native", DefaultEmulators.resolveSaved("Eden", installed, "Eden"))
        assertEquals("Banana Native", DefaultEmulators.resolveSaved(null, installed, "Eden"))
    }

    @Test fun switch2GameUsesSwitch2Default() {
        val game = GameEntry(
            id = "SWITCH:1", title = "Kart", system = GameSystem.SWITCH,
            emulatorOptions = emptyList(),
            fileUri = "content://com.android.externalstorage.documents/document/primary%3AROMs%2Fswitch2%2FKart.nsp",
            switch2 = true,
        )
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val chosen = DefaultEmulators.resolveForGame(
            game = game,
            savedGame = null,
            consoleDefaults = mapOf("SWITCH" to "Eden", "SWITCH2" to "Banana Native"),
            installedSwitch = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList()),
            installedSwitch2 = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList()),
        )
        assertEquals("Banana Native", chosen)
    }

    @Test fun undetectedSwitchGameKeepsSwitchDefault() {
        val game = GameEntry(
            id = "SWITCH:2", title = "Odyssey", system = GameSystem.SWITCH,
            emulatorOptions = emptyList(),
            fileUri = "content://com.android.externalstorage.documents/document/primary%3AROMs%2Fswitch%2FOdyssey.nsp",
        )
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val chosen = DefaultEmulators.resolveForGame(
            game = game,
            savedGame = null,
            consoleDefaults = mapOf("SWITCH" to "Eden", "SWITCH2" to "Banana Native"),
            installedSwitch = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList()),
            installedSwitch2 = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList()),
        )
        assertEquals("Eden", chosen)
    }

    @Test fun perGameOverrideWins() {
        val game = GameEntry(
            id = "SWITCH:3", title = "Kart", system = GameSystem.SWITCH,
            emulatorOptions = emptyList(), switch2 = true,
        )
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val chosen = DefaultEmulators.resolveForGame(
            game = game,
            savedGame = "Eden",
            consoleDefaults = mapOf("SWITCH" to "Eden", "SWITCH2" to "Banana Native"),
            installedSwitch = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList()),
            installedSwitch2 = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList()),
        )
        assertEquals("Eden", chosen)
    }

    @Test fun bothSystemsPickerListsOnlyDualSupport() {
        val names = DefaultEmulators.catalogForBothSwitchSystems(catalog, emptyList()).map { it.name }
        assertEquals(listOf("Banana Native", "Asterwake"), names)
        assertFalse(names.contains("Eden"))
    }

    @Test fun sharedDefaultLaunchesEverySwitchGame() {
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val switchChoices = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList())
        val switch2Choices = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList())
        val defaults = mapOf("SWITCH" to "Eden", "SWITCH2" to "Banana Native", "SWITCH_BOTH" to "Banana Native")
        val switchGame = GameEntry("SWITCH:5", "Odyssey", GameSystem.SWITCH, emptyList())
        val switch2Game = GameEntry("SWITCH:6", "Kart", GameSystem.SWITCH, emptyList(), switch2 = true)
        assertEquals(
            "Banana Native",
            DefaultEmulators.resolveForGame(switchGame, null, defaults, switchChoices, switch2Choices),
        )
        assertEquals(
            "Banana Native",
            DefaultEmulators.resolveForGame(switch2Game, null, defaults, switchChoices, switch2Choices),
        )
    }

    @Test fun clearingSharedDefaultRestoresSeparateDefaults() {
        val installed = setOf("dev.eden.eden_emulator", "dev.bananative.app")
        val switchChoices = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList())
        val switch2Choices = DefaultEmulators.installedSwitch2Choices(catalog, installed, emptyList())
        val defaults = mapOf("SWITCH" to "Eden", "SWITCH2" to "Banana Native")
        val switchGame = GameEntry("SWITCH:7", "Odyssey", GameSystem.SWITCH, emptyList())
        val switch2Game = GameEntry("SWITCH:8", "Kart", GameSystem.SWITCH, emptyList(), switch2 = true)
        assertEquals("Eden", DefaultEmulators.resolveForGame(switchGame, null, defaults, switchChoices, switch2Choices))
        assertEquals("Banana Native", DefaultEmulators.resolveForGame(switch2Game, null, defaults, switchChoices, switch2Choices))
    }

    @Test fun existingSwitchDefaultKeyStillReads() {
        val installed = setOf("dev.eden.eden_emulator")
        val chosen = DefaultEmulators.resolveForGame(
            game = GameEntry("SWITCH:4", "Odyssey", GameSystem.SWITCH, emptyList()),
            savedGame = null,
            consoleDefaults = mapOf("SWITCH" to "Eden"),
            installedSwitch = DefaultEmulators.installedChoices(GameSystem.SWITCH, catalog, installed, emptyList()),
            installedSwitch2 = emptyList(),
        )
        assertEquals("Eden", chosen)
    }
}
