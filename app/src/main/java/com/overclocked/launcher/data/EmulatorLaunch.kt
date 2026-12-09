package com.overclocked.launcher.data

/**
 * v0.4.0: start a game straight inside its emulator.
 *
 * Pure (no Android types) so it is unit tested. Each emulator has one or
 * more [Variant]s (package ids plus the activity and intent shape that app
 * accepts). [EmulatorLaunch.build] turns a variant and a ROM into ordered
 * [LaunchSpec]s; MainActivity tries them in order (resolve first, then
 * start) and falls back to just opening the emulator app when none works.
 *
 * Recipes follow the ES-DE Android es_find_rules / es_systems and Daijisho
 * start arguments for each emulator.
 */
object EmulatorLaunch {
    const val VIEW = "android.intent.action.VIEW"
    const val MAIN = "android.intent.action.MAIN"
    const val NFC_TECH = "android.nfc.action.TECH_DISCOVERED"

    /** How the ROM is handed over. */
    enum class Arg { CONTENT, PATH }

    enum class Kind {
        /** Fixed recipe: [Variant.activities] with data and/or extras. */
        ROM,
        /** RetroArch: ROM path + per-system core + config file. */
        RETROARCH,
        /** Unknown launch API: ask the package for a VIEW handler, else open the app. */
        GENERIC_VIEW,
        /** v0.4.0 (31): XenDroid+ / XenDroid, per the Xendroid+ frontend docs. */
        XENDROID,
        /** v0.4.0 (31): ARMSX3, per the ES-DE custom systems v1.69 rules. */
        ARMSX3,
    }

    data class Variant(
        val packages: List<String>,
        val activities: List<String> = emptyList(),
        val action: String = VIEW,
        val dataArg: Arg? = null,
        val extraKey: String? = null,
        val extraArg: Arg? = null,
        val fixedExtras: Map<String, Any> = emptyMap(),
        val mime: String? = null,
        val clearTask: Boolean = true,
        val clearTop: Boolean = false,
        val kind: Kind = Kind.ROM,
    )

    /** A ready-to-start intent description. [className] null = let the package resolve it. */
    data class LaunchSpec(
        val packageName: String,
        val className: String?,
        val action: String,
        val data: String? = null,
        val mime: String? = null,
        val extras: Map<String, Any> = emptyMap(),
        val clearTask: Boolean = true,
        val clearTop: Boolean = false,
        /** Content URI the receiver needs read access to (data or extra). */
        val grantUri: String? = null,
    )

    private val PPSSPP = listOf(
        Variant(listOf("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp"), listOf("org.ppsspp.ppsspp.PpssppActivity"), VIEW, dataArg = Arg.CONTENT)
    )
    private val DOLPHIN = listOf(
        Variant(listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.debug"), listOf("org.dolphinemu.dolphinemu.ui.main.MainActivity"), MAIN, extraKey = "AutoStartFile", extraArg = Arg.CONTENT),
        // MMJR forks want a real file path.
        Variant(listOf("org.mm.jr", "org.dolphinemu.mmjr", "org.mm.j"), listOf("org.dolphinemu.dolphinemu.ui.main.MainActivity"), MAIN, extraKey = "AutoStartFile", extraArg = Arg.PATH),
    )
    private val AETHER = listOf(
        Variant(listOf("xyz.aethersx2.android", "xyz.aethersx2.custom"), listOf("xyz.aethersx2.android.EmulationActivity"), MAIN, extraKey = "bootPath", extraArg = Arg.CONTENT)
    )
    private val DUCKSTATION = listOf(
        Variant(listOf("com.github.stenzek.duckstation"), listOf("com.github.stenzek.duckstation.EmulationActivity"), MAIN, extraKey = "bootPath", extraArg = Arg.CONTENT, fixedExtras = mapOf("resumeState" to false))
    )
    private val EDEN = listOf(
        Variant(listOf("dev.eden.eden_emulator", "dev.legacy.eden_emulator"), listOf("org.yuzu.yuzu_emu.activities.EmulationActivity"), NFC_TECH, dataArg = Arg.CONTENT)
    )
    private val SUDACHI = listOf(
        Variant(listOf("org.sudachi.sudachi_emu", "org.sudachi.sudachi_emu.ea"), listOf("org.sudachi.sudachi_emu.activities.EmulationActivity"), NFC_TECH, dataArg = Arg.CONTENT)
    )
    private val CITRA_FAMILY = listOf(
        Variant(
            listOf("org.azahar_emu.azahar", "io.github.lime3ds.android", "org.citra.citra_emu", "org.citra.citra_emu.canary"),
            listOf("org.citra.citra_emu.activities.EmulationActivity"), VIEW, dataArg = Arg.CONTENT
        ),
        Variant(listOf("org.citra.emu"), emptyList(), VIEW, dataArg = Arg.CONTENT, kind = Kind.GENERIC_VIEW),
    )
    private val MELONDS = listOf(
        Variant(listOf("me.magnum.melonds", "me.magnum.melonds.nightly"), listOf("me.magnum.melonds.ui.emulator.EmulatorActivity"), "me.magnum.melonds.LAUNCH_ROM", extraKey = "uri", extraArg = Arg.CONTENT)
    )
    private val DRASTIC = listOf(
        Variant(listOf("com.dsemu.drastic"), listOf("com.dsemu.drastic.DraSticActivity"), MAIN, extraKey = "GAMEPATH", extraArg = Arg.PATH)
    )
    private val FLYCAST = listOf(
        Variant(listOf("com.flycast.emulator"), listOf("com.flycast.emulator.MainActivity"), VIEW, dataArg = Arg.CONTENT)
    )
    private val MUPEN = listOf(
        Variant(
            listOf("org.mupen64plusae.v3.fzurita.pro", "org.mupen64plusae.v3.fzurita", "org.mupen64plusae.v3.alpha"),
            listOf("org.mupen64plusae.v3.SplashActivity"), VIEW, dataArg = Arg.CONTENT
        )
    )
    private val SNES9X = listOf(Variant(listOf("com.explusalpha.Snes9xPlus"), listOf("com.imagine.BaseActivity"), VIEW, dataArg = Arg.CONTENT))
    private val MDEMU = listOf(Variant(listOf("com.explusalpha.MdEmu"), listOf("com.imagine.BaseActivity"), VIEW, dataArg = Arg.CONTENT))
    private val CEMU = listOf(Variant(listOf("info.cemu.cemu"), listOf("info.cemu.cemu.emulation.EmulationActivity"), VIEW, dataArg = Arg.CONTENT))
    private val RETROARCH = listOf(
        Variant(
            listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32"),
            listOf("com.retroarch.browser.retroactivity.RetroActivityFuture"), MAIN,
            clearTask = true, clearTop = true, kind = Kind.RETROARCH
        )
    )
    /**
     * XenDroid+ (published package xendroid.compose.fork) and the original
     * XenDroid (xendroid.compose): EmulatorHostActivity, action
     * xendroid.intent.action.xendroid (VIEW also accepted). The game goes in
     * the game_uri string extra (absolute path is the safest), then
     * AutoStartFile, then the data URI. Source: Xendroid+ docs "External
     * frontends" and the ES-DE custom systems find rules (v1.66+).
     */
    const val XENDROID_ACTION = "xendroid.intent.action.xendroid"
    private val XENDROID = listOf(
        Variant(listOf("xendroid.compose.fork", "xendroid.compose"), listOf("xendroid.compose.EmulatorHostActivity"), XENDROID_ACTION, kind = Kind.XENDROID)
    )
    /**
     * ARMSX3 (com.armsx3, Play build com.armsx3.play): com.armsx2.MainActivity
     * with the absolute ROM path in the "path" extra (ES-DE custom systems
     * v1.69), plus VIEW with the raw path as data (the earlier community
     * rule). A .ps3 marker holding a title id maps to the installed game under
     * Android/data/<pkg>/files/config/dev_hdd0/game/<TITLE_ID>.
     */
    private val ARMSX3 = listOf(
        Variant(listOf("com.armsx3", "com.armsx3.play"), listOf("com.armsx2.MainActivity"), VIEW, kind = Kind.ARMSX3)
    )

    /** Emulators that only ever open the app (parked for direct launch). */
    val PARKED = setOf("vita3k", "mame4droid", "mame", "winlator")

    /** Variants for an emulator display name, or null = open the app only. */
    fun variantsFor(emulatorName: String): List<Variant>? {
        val n = emulatorName.lowercase().replace(" ", "").replace("-", "")
        if (PARKED.any { n.startsWith(it) }) return null
        return when {
            n.startsWith("ppsspp") -> PPSSPP
            n.startsWith("dolphin") -> DOLPHIN
            n == "aethersx2" || n == "nethersx2" -> AETHER
            n.startsWith("duckstation") -> DUCKSTATION
            n == "eden" || n == "yuzu" -> EDEN
            n.startsWith("sudachi") -> SUDACHI
            n == "azahar" || n == "lime3ds" || n.startsWith("citra") -> CITRA_FAMILY
            n == "melonds" -> MELONDS
            n == "drastic" -> DRASTIC
            n == "flycast" -> FLYCAST
            n.startsWith("mupen64plus") -> MUPEN
            n.startsWith("snes9x") -> SNES9X
            n == "md.emu" || n == "mdemu" -> MDEMU
            n == "cemu" -> CEMU
            n == "retroarch" -> RETROARCH
            n.startsWith("xendroid") -> XENDROID
            n == "armsx3" -> ARMSX3
            else -> null
        }
    }

    /** Package ids an emulator is known by (for finding the installed app). */
    fun knownPackages(emulatorName: String): List<String> =
        variantsFor(emulatorName)?.flatMap { it.packages }.orEmpty()

    /** RetroArch core per system (null = no reliable core: open RetroArch). */
    fun retroArchCore(system: GameSystem): String? = when (system) {
        GameSystem.NES -> "fceumm"
        GameSystem.SNES -> "snes9x"
        GameSystem.GB, GameSystem.GBC -> "gambatte"
        GameSystem.GBA -> "mgba"
        GameSystem.GENESIS, GameSystem.MASTER_SYSTEM, GameSystem.GAME_GEAR, GameSystem.SEGACD -> "genesis_plus_gx"
        GameSystem.SEGA32X -> "picodrive"
        GameSystem.N64 -> "mupen64plus_next_gles3"
        GameSystem.PS1 -> "swanstation"
        GameSystem.PSP -> "ppsspp"
        GameSystem.DS -> "melonds"
        GameSystem.GAMECUBE, GameSystem.WII -> "dolphin"
        GameSystem.SATURN -> "yabasanshiro"
        GameSystem.DREAMCAST -> "flycast"
        GameSystem.N3DS -> "citra"
        GameSystem.ATARI2600 -> "stella"
        GameSystem.PCENGINE -> "mednafen_pce_fast"
        GameSystem.NGPC -> "mednafen_ngp"
        GameSystem.WONDERSWAN -> "mednafen_wswan"
        GameSystem.NEOGEO, GameSystem.ARCADE -> "fbneo"
        GameSystem.C64 -> "vice_x64"
        GameSystem.MSX -> "bluemsx"
        else -> null
    }

    /** PS3 title id ("BLUS30001") from a file or folder name, when present. */
    fun ps3TitleId(name: String): String? =
        Regex("\\b([A-Z]{4})[-_]?(\\d{5})\\b").find(name.uppercase())?.let { it.groupValues[1] + it.groupValues[2] }

    /**
     * Ordered launch attempts for [variant] in installed package [pkg].
     * Empty = no direct launch possible (caller opens the app).
     */
    fun build(variant: Variant, pkg: String, romUri: String?, system: GameSystem, romName: String = "", markerContent: String? = null): List<LaunchSpec> {
        val content = romUri?.takeIf { it.startsWith("content://") }
        val path = romUri?.let { safToPath(it) }
        fun arg(a: Arg?): String? = when (a) { Arg.CONTENT -> content; Arg.PATH -> path; null -> null }
        val grant = content
        return when (variant.kind) {
            Kind.RETROARCH -> {
                val core = retroArchCore(system) ?: return emptyList()
                val romPath = path ?: return emptyList()
                variant.activities.map { cls ->
                    LaunchSpec(
                        pkg, cls, variant.action,
                        extras = mapOf(
                            "ROM" to romPath,
                            "LIBRETRO" to "/data/data/$pkg/cores/${core}_libretro_android.so",
                            "CONFIGFILE" to "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg",
                            "QUITFOCUS" to "",
                        ),
                        clearTask = true, clearTop = true,
                    )
                }
            }
            Kind.XENDROID -> {
                val game = path ?: content ?: return emptyList()
                val extras = mapOf("game_uri" to game, "AutoStartFile" to game)
                variant.activities.flatMap { cls ->
                    listOf(variant.action, VIEW).map { act ->
                        LaunchSpec(pkg, cls, act, data = content, extras = extras, clearTask = true, grantUri = content)
                    }
                }
            }
            Kind.ARMSX3 -> {
                // A .ps3 marker file whose contents are a title id: the installed PKG game.
                val marker = markerContent?.trim()?.uppercase()?.takeIf { Regex("^[A-Z]{4}[0-9]{5}$").matches(it) }
                val target = if (marker != null && (romName.endsWith(".ps3", true) || romUri?.endsWith(".ps3", true) == true))
                    "/storage/emulated/0/Android/data/$pkg/files/config/dev_hdd0/game/$marker"
                else path ?: return emptyList()
                variant.activities.map { cls ->
                    LaunchSpec(pkg, cls, VIEW, data = target, extras = mapOf("path" to target), clearTask = true)
                }
            }
            Kind.GENERIC_VIEW -> {
                val data = content ?: return emptyList()
                val extras = buildMap<String, Any> {
                    path?.let { put("path", it) }
                    if (system == GameSystem.PS3) ps3TitleId(romName.ifBlank { path ?: "" })?.let { put("title_id", it) }
                }
                listOf(LaunchSpec(pkg, null, VIEW, data = data, mime = variant.mime, extras = extras, clearTask = variant.clearTask, grantUri = grant))
            }
            Kind.ROM -> {
                val data = variant.dataArg?.let { arg(it) ?: return emptyList() }
                val extra = variant.extraKey?.let { k -> (arg(variant.extraArg) ?: return emptyList()).let { k to it } }
                val extras = variant.fixedExtras + listOfNotNull(extra).toMap()
                variant.activities.map { cls ->
                    LaunchSpec(
                        pkg, cls, variant.action, data = data, mime = variant.mime, extras = extras,
                        clearTask = variant.clearTask, clearTop = variant.clearTop,
                        grantUri = if (data != null || variant.extraArg == Arg.CONTENT) grant else null,
                    )
                }
            }
        }
    }

    /**
     * Storage Access Framework document URI to a real filesystem path, for
     * emulators that need one. Only the external storage provider maps
     * (internal storage "primary:" and SD cards "XXXX-XXXX:"); cloud and
     * USB providers return null. Plain paths and file:// pass through.
     */
    fun safToPath(uri: String): String? {
        if (uri.startsWith("/")) return uri
        if (uri.startsWith("file://")) return decode(uri.removePrefix("file://"))
        if (!uri.startsWith("content://com.android.externalstorage.documents/")) return null
        val docId = uri.substringAfter("/document/", "").ifEmpty { uri.substringAfter("/tree/", "") }
        if (docId.isEmpty()) return null
        val id = decode(docId.substringBefore('?'))
        val volume = id.substringBefore(':', "")
        if (volume.isEmpty()) return null
        val rel = id.substringAfter(':', "")
        val root = when {
            volume.equals("primary", true) -> "/storage/emulated/0"
            volume.equals("home", true) -> "/storage/emulated/0/Documents"
            Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}").matches(volume) -> "/storage/$volume"
            else -> return null
        }
        return if (rel.isEmpty()) root else "$root/$rel"
    }

    private fun decode(s: String): String =
        java.net.URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
}
