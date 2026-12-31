package com.overclocked.launcher.data

/**
 * Default-emulator choices for a console: hub catalog rows for that
 * system, kept only when a mapped package is installed.
 */
data class DefaultEmulatorChoice(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val logoRes: Int? = null,
    val packages: List<String> = emptyList(),
    val opensGame: Boolean = true,
)

object DefaultEmulators {
    fun hubSystems(system: GameSystem): List<String> = when (system) {
        GameSystem.SWITCH -> listOf("Switch")
        GameSystem.PS1 -> listOf("PS1")
        GameSystem.PS2 -> listOf("PS2")
        GameSystem.PS3 -> listOf("PS3")
        GameSystem.PSP -> listOf("PSP")
        GameSystem.PSVITA -> listOf("PS Vita")
        GameSystem.GAMECUBE -> listOf("GameCube")
        GameSystem.WII -> listOf("Wii")
        GameSystem.WIIU -> listOf("Wii U")
        GameSystem.N3DS -> listOf("3DS")
        GameSystem.DS -> listOf("DS")
        GameSystem.GBA -> listOf("GBA")
        GameSystem.GB, GameSystem.GBC -> listOf("Game Boy")
        GameSystem.N64 -> listOf("N64")
        GameSystem.DREAMCAST -> listOf("Dreamcast")
        GameSystem.XBOX360 -> listOf("Xbox 360")
        GameSystem.XBOX -> listOf("Xbox")
        GameSystem.PC -> listOf("PC/x86")
        GameSystem.PS4 -> listOf("PS4")
        GameSystem.PS5 -> listOf("PS5")
        GameSystem.MAC -> listOf("macOS")
        else -> emptyList()
    }

    fun lemuroidSupports(system: GameSystem): Boolean = system in LEMUROID_SYSTEMS

    fun retroArchSupports(system: GameSystem): Boolean =
        EmulatorLaunch.retroArchCore(system) != null

    fun catalogForSystem(
        system: GameSystem,
        catalog: List<EmulatorEntry>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
    ): List<EmulatorEntry> {
        val merged = LinkedHashMap<String, EmulatorEntry>()
        (catalog + bundled).forEach { entry ->
            if (entry.hidden) return@forEach
            val matches = supports(system, entry) ||
                (system == GameSystem.SWITCH && supportsHubLabel(entry, "Switch 2"))
            if (matches) merged.putIfAbsent(entry.id, entry)
        }
        return merged.values.toList()
    }

    fun catalogForHubLabel(
        label: String,
        catalog: List<EmulatorEntry>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
    ): List<EmulatorEntry> {
        val merged = LinkedHashMap<String, EmulatorEntry>()
        (catalog + bundled).forEach { entry ->
            if (entry.hidden) return@forEach
            if (supportsHubLabel(entry, label)) merged.putIfAbsent(entry.id, entry)
        }
        return merged.values.toList()
    }

    fun installedChoices(
        system: GameSystem,
        catalog: List<EmulatorEntry>,
        installedPackages: Set<String>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
        hubLabel: String? = null,
    ): List<DefaultEmulatorChoice> {
        val entries = if (hubLabel != null) {
            catalogForHubLabel(hubLabel, catalog, bundled)
        } else if (system == GameSystem.SWITCH) {
            catalogForHubLabel("Switch", catalog, bundled)
        } else {
            catalogForSystem(system, catalog, bundled)
        }
        return entries.mapNotNull { entry ->
            val pkgs = entry.knownPackages()
            if (pkgs.none { it in installedPackages }) return@mapNotNull null
            DefaultEmulatorChoice(
                id = entry.id,
                name = entry.name,
                logoUrl = entry.logoUrl,
                logoRes = entry.logoRes,
                packages = pkgs,
                opensGame = canStartGame(entry, system),
            )
        }
    }

    fun installedSwitch2Choices(
        catalog: List<EmulatorEntry>,
        installedPackages: Set<String>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
    ): List<DefaultEmulatorChoice> =
        installedChoices(GameSystem.SWITCH, catalog, installedPackages, bundled, hubLabel = "Switch 2")

    fun catalogForBothSwitchSystems(
        catalog: List<EmulatorEntry>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
    ): List<EmulatorEntry> {
        val merged = LinkedHashMap<String, EmulatorEntry>()
        (catalog + bundled).forEach { entry ->
            if (entry.hidden) return@forEach
            if (supportsHubLabel(entry, "Switch") && supportsHubLabel(entry, "Switch 2")) {
                merged.putIfAbsent(entry.id, entry)
            }
        }
        return merged.values.toList()
    }

    fun installedBothSwitchChoices(
        catalog: List<EmulatorEntry>,
        installedPackages: Set<String>,
        bundled: List<EmulatorEntry> = EmulatorCatalog.bundled,
    ): List<DefaultEmulatorChoice> =
        catalogForBothSwitchSystems(catalog, bundled).mapNotNull { entry ->
            val pkgs = entry.knownPackages()
            if (pkgs.none { it in installedPackages }) return@mapNotNull null
            DefaultEmulatorChoice(
                id = entry.id,
                name = entry.name,
                logoUrl = entry.logoUrl,
                logoRes = entry.logoRes,
                packages = pkgs,
                opensGame = canStartGame(entry, GameSystem.SWITCH),
            )
        }

    fun sharedSwitchDefault(consoleDefaults: Map<String, String>): String? =
        consoleDefaults[Switch2Support.BOTH_KEY]?.takeIf { it.isNotBlank() }

    fun resolveSaved(
        saved: String?,
        installed: List<DefaultEmulatorChoice>,
        builtInDefault: String,
    ): String? {
        if (installed.isEmpty()) return null
        installed.firstOrNull { it.name.equals(saved, ignoreCase = true) }?.let { return it.name }
        installed.firstOrNull { it.name.equals(builtInDefault, ignoreCase = true) }?.let { return it.name }
        return installed.first().name
    }

    fun resolveForGame(
        game: GameEntry,
        savedGame: String?,
        consoleDefaults: Map<String, String>,
        installedSwitch: List<DefaultEmulatorChoice>,
        installedSwitch2: List<DefaultEmulatorChoice>,
        metadata: GameMetadata? = null,
    ): String {
        if (!savedGame.isNullOrBlank()) {
            val pool = if (game.isSwitch2Game(metadata)) installedSwitch2 + installedSwitch else installedSwitch
            pool.firstOrNull { it.name.equals(savedGame, ignoreCase = true) }?.let { return it.name }
            return savedGame
        }
        if (game.system == GameSystem.SWITCH) {
            val shared = sharedSwitchDefault(consoleDefaults)
            if (!shared.isNullOrBlank()) {
                val both = installedSwitch.filter { switchChoice ->
                    installedSwitch2.any { it.id == switchChoice.id }
                }
                resolveSaved(shared, both, shared)?.let { return it }
            }
        }
        if (game.system == GameSystem.SWITCH && game.isSwitch2Game(metadata)) {
            resolveSaved(
                consoleDefaults[Switch2Support.DEFAULT_KEY],
                installedSwitch2,
                Switch2Support.BUILT_IN_DEFAULT,
            )?.let { return it }
        }
        return resolveSaved(
            consoleDefaults[game.system.name],
            installedSwitch,
            game.system.defaultEmulator,
        ) ?: consoleDefaults[game.system.name]
            ?: game.system.defaultEmulator
    }

    fun choiceNamed(name: String?, choices: List<DefaultEmulatorChoice>): DefaultEmulatorChoice? =
        choices.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun entryNamed(name: String, catalog: List<EmulatorEntry>): EmulatorEntry? =
        catalog.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: EmulatorCatalog.bundled.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun supportsHubLabel(entry: EmulatorEntry, label: String): Boolean {
        val tokens = systemTokens(entry.systems)
        if (tokens.any { it.equals(label, ignoreCase = true) }) return true
        return false
    }

    internal fun systemTokens(systems: String): List<String> =
        systems.split('&', ',', '·', '/', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private fun supports(system: GameSystem, entry: EmulatorEntry): Boolean {
        val systems = entry.systems
        if (systems.contains("Multi-system", ignoreCase = true) || entry.id == "retroarch" || entry.id == "lemuroid") {
            return when (entry.id) {
                "lemuroid" -> lemuroidSupports(system)
                else -> retroArchSupports(system)
            }
        }
        val wanted = hubSystems(system)
        if (wanted.any { label -> supportsHubLabel(entry, label) }) return true
        return bundledSystemMatch(system, systems)
    }

    private fun bundledSystemMatch(system: GameSystem, systems: String): Boolean {
        val hay = systems.lowercase()
        val needles = when (system) {
            GameSystem.N3DS -> listOf("3ds", "nintendo 3ds")
            GameSystem.DS -> listOf("nintendo ds", " ds")
            GameSystem.GB, GameSystem.GBC, GameSystem.GBA -> listOf("gba", "gb", "game boy")
            GameSystem.GENESIS, GameSystem.MASTER_SYSTEM, GameSystem.SEGACD ->
                listOf("genesis", "master system", "sega cd")
            GameSystem.SATURN -> listOf("saturn")
            GameSystem.SNES -> listOf("snes")
            GameSystem.NES -> listOf("nes")
            GameSystem.ARCADE -> listOf("arcade")
            GameSystem.PC -> listOf("steam", "pc")
            GameSystem.MAC -> listOf("mac")
            GameSystem.PS4 -> listOf("ps4")
            GameSystem.PS5 -> listOf("ps5")
            GameSystem.ATARI7800 -> listOf("atari 7800", "7800")
            GameSystem.ATARI_LYNX -> listOf("lynx")
            GameSystem.ATARI_JAGUAR -> listOf("jaguar")
            GameSystem.VIRTUAL_BOY -> listOf("virtual boy")
            GameSystem.POKEMON_MINI -> listOf("pokemon mini", "pokemini")
            GameSystem.THREEDO -> listOf("3do")
            GameSystem.NEOGEO_CD -> listOf("neo geo cd", "neogeo cd")
            GameSystem.DOS -> listOf("dos")
            GameSystem.SWITCH -> listOf("switch")
            else -> listOf(system.label.lowercase())
        }
        if (system == GameSystem.SWITCH) {
            return systemTokens(systems).any { it.equals("Switch", ignoreCase = true) } ||
                (hay.contains("switch") && !hay.contains("switch 2") && !hay.contains("switch2"))
        }
        return needles.any { it in hay }
    }

    private fun canStartGame(entry: EmulatorEntry, system: GameSystem): Boolean {
        if (entry.androidLaunch != null) return true
        if (system == GameSystem.PC) {
            return entry.id in setOf("gamenative", "gamehub", "droiddeck", "malibridge")
        }
        if (system == GameSystem.MAC) return false
        return EmulatorLaunch.variantsFor(entry.name) != null
    }

    private val LEMUROID_SYSTEMS = setOf(
        GameSystem.NES, GameSystem.SNES, GameSystem.GB, GameSystem.GBC, GameSystem.GBA,
        GameSystem.N64, GameSystem.GENESIS, GameSystem.MASTER_SYSTEM, GameSystem.GAME_GEAR,
        GameSystem.SEGACD, GameSystem.PS1, GameSystem.PSP, GameSystem.DS, GameSystem.N3DS,
        GameSystem.GAMECUBE, GameSystem.WII, GameSystem.ARCADE, GameSystem.NEOGEO,
        GameSystem.PCENGINE, GameSystem.NGPC, GameSystem.WONDERSWAN, GameSystem.ATARI2600,
        GameSystem.PS2, GameSystem.ATARI7800, GameSystem.ATARI_LYNX, GameSystem.DOS,
    )
}
