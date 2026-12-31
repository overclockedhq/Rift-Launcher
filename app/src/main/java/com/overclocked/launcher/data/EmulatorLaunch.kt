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
    enum class Arg { CONTENT, PATH, PATH_OR_CONTENT }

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
        /** Vita3K: installed title id in the AppStartParameters extra. */
        VITA3K,
        /** X360 Mobile: 0.6+ deep link vs legacy launch activity. */
        X360MOBILE,
        /** Bachata S4: DirectLaunchActivity starts an imported title by game_id. */
        BACHATA,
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
        /** Data/extra may be omitted when unmappable instead of failing the launch. */
        val dataOptional: Boolean = false,
        val extraOptional: Boolean = false,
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
    /** Eden stable, nightly, and Eden Duo share the yuzu EmulationActivity VIEW/NFC entry. */
    private val EDEN_FAMILY = listOf(
        Variant(
            listOf(
                "dev.eden.eden_emulator", "dev.legacy.eden_emulator",
                "dev.eden.eden_emulator.nightly", "dev.legacy.eden_emulator.nightly",
                "dev.igawa6.edenduo", "dev.igawa6.edenduo.dev",
            ),
            listOf("org.yuzu.yuzu_emu.activities.EmulationActivity"), NFC_TECH, dataArg = Arg.CONTENT,
        ),
        Variant(
            listOf(
                "dev.eden.eden_emulator", "dev.legacy.eden_emulator",
                "dev.eden.eden_emulator.nightly", "dev.legacy.eden_emulator.nightly",
                "dev.igawa6.edenduo", "dev.igawa6.edenduo.dev",
            ),
            listOf("org.yuzu.yuzu_emu.activities.EmulationActivity"), VIEW, dataArg = Arg.CONTENT,
        ),
    )
    /** Lemon: VIEW of a content URI on EmulationActivity, same yuzu-family handoff. */
    private val LEMON = listOf(
        Variant(
            listOf(
                "dev.lemon.lemon_emulator", "dev.lemon.lemon_emulator.nightly",
                "dev.lemon.lemon_emulator.lite", "dev.legacy.lemon_emulator",
            ),
            listOf("dev.lemon.lemon_emu.activities.EmulationActivity"), VIEW,
            dataArg = Arg.CONTENT, mime = "application/octet-stream",
        ),
    )
    private val WATERMELON = listOf(
        Variant(
            listOf(
                "me.magnum.melondualds", "me.magnum.melondualds.playstore",
                "me.magnum.melondualds.nightly", "me.magnum.melondualds.playstore.nightly",
                "me.magnum.melondualds.dev",
            ),
            listOf("me.magnum.melonds.ui.emulator.EmulatorActivity"),
            "me.magnum.melondualds.LAUNCH_ROM",
            extraKey = "uri", extraArg = Arg.CONTENT,
        ),
    )
    private val XBASED = listOf(
        Variant(
            listOf("com.crazyriddler.xbased", "com.crazyriddler.xbased.dev"),
            listOf("com.crazyriddler.xbased.XbasedSetup"), VIEW,
            dataArg = Arg.CONTENT, mime = "*/*",
        ),
    )
    private fun frontendLaunch(packages: List<String>): List<Variant> = packages.flatMap { pkg ->
        listOf(
            Variant(
                listOf(pkg), listOf("$pkg.Launch"), VIEW,
                extraKey = "game", extraArg = Arg.PATH,
            ),
            Variant(
                listOf(pkg), listOf("$pkg.Launch"), VIEW,
                dataArg = Arg.CONTENT,
            ),
        )
    }
    private val BANANA = frontendLaunch(listOf("dev.bananative.app", "dev.nxnative.android.play", "dev.nxnative.android"))
    private val ASTERWAKE = frontendLaunch(listOf("dev.asterwake.android", "dev.nxnative.android.play", "dev.nxnative.android"))
    private val PEANUTS = frontendLaunch(listOf("dev.nxnative.android.peanuts", "dev.nxnative.android"))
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
    /** Lynx.emu (Robert Broglia / ExPlusAlpha): same BaseActivity VIEW handoff as MD.emu. */
    private val LYNXEMU = listOf(Variant(listOf("com.explusalpha.LynxEmu"), listOf("com.imagine.BaseActivity"), VIEW, dataArg = Arg.CONTENT))
    /**
     * Bachata S4 official Android 0.2.8 APK: exported DirectLaunchActivity,
     * no intent filter, game_id extra matching AAAA00000. The title must
     * already be imported in Bachata. Play package com.bachatas4.android,
     * GitHub package com.bachatas4.android.github.
     */
    private val BACHATA = listOf(
        Variant(
            listOf("com.bachatas4.android", "com.bachatas4.android.github"),
            listOf("com.bachatas4.android.DirectLaunchActivity"),
            MAIN,
            extraKey = "game_id",
            kind = Kind.BACHATA,
        )
    )
    // Unofficial Android port (SSimco / SapphireRhodonite); VIEW +
    // content URI per ES-DE/Daijisho. Older builds used info.cemu.Cemu.
    private val CEMU = listOf(Variant(listOf("info.cemu.cemu", "info.cemu.Cemu"), listOf("info.cemu.cemu.emulation.EmulationActivity"), VIEW, dataArg = Arg.CONTENT))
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

    /**
     * ARMSX2 (GitHub build com.armsx2, Play build come.nanodata.armsx2):
     * com.armsx2.Main, VIEW, game in the "path" extra as a bare path or
     * content:// string (the project's own shortcut code does exactly
     * this; manifest VIEW filters accept the data URI too). Source:
     * ARMSX2/ARMSX2 HomeShortcuts.kt + AndroidManifest, verified Dec 11,
     * 2026. Play-build activity class is the same namespace class —
     * only the applicationId is overridden — but that is unverified
     * on-device.
     */
    private val ARMSX2 = listOf(
        Variant(
            listOf("com.armsx2", "come.nanodata.armsx2", "come.nanodata.armsx2.debug"),
            listOf("com.armsx2.Main"), VIEW,
            dataArg = Arg.CONTENT, dataOptional = true,
            extraKey = "path", extraArg = Arg.PATH_OR_CONTENT,
        )
    )
    /**
     * Vita3K: no VIEW/file interface — the exported Emulator activity
     * boots an INSTALLED title by id: AppStartParameters = ["-r", id]
     * (frontend-standard since 2023; newer builds also accept a
     * title_id extra). The id comes from a .psvita stub file's contents
     * (ES-DE convention) or the game file/folder name. Source:
     * Vita3K/Vita3K Emulator.java + manifest, verified Dec 11, 2026.
     */
    private val VITA3K = listOf(
        Variant(
            listOf("org.vita3k.emulator"),
            listOf("org.vita3k.emulator.Emulator"), MAIN,
            clearTask = false, clearTop = true, kind = Kind.VITA3K,
        )
    )
    /**
     * X360 Mobile (closed-source; no published intent spec — shapes
     * below are frontend-documented, Daijisho/Beacon, verified against
     * frontend configs Dec 11, 2026; on-device test required):
     * 0.6+ (emu.x360mobile.com) boots via the x360mobile://launch deep
     * link to MainActivity with a file:// uri parameter — a plain file
     * open only imports the game into its library. Legacy 0.5.x
     * (emu.x360.mobile) takes the game URI as data on
     * X360MobileGameLaunchActivity.
     */
    private val X360MOBILE = listOf(
        Variant(
            listOf("emu.x360mobile.com", "emu.x360.mobile"),
            emptyList(), VIEW, kind = Kind.X360MOBILE,
        )
    )
    /**
     * Yaba Sanshiro (Pro org.devmiyax.yabasanshioro2.pro, free
     * org.devmiyax.yabasanshioro2): explicit Yabause activity, game as
     * a SAF content URI string in the FileNameUri extra (ES-DE /
     * Daijisho definitions; activity reads the extra, ignores action).
     * ES-DE notes only Pro launches externally and .chd works while
     * .bin/.cue may not; the free build's Jan 2026 changelog says
     * frontend restrictions were relaxed — on-device test required.
     */
    private val YABA = listOf(
        Variant(
            listOf("org.devmiyax.yabasanshioro2.pro", "org.devmiyax.yabasanshioro2"),
            listOf("org.uoyabause.android.Yabause"), VIEW,
            extraKey = "org.uoyabause.android.FileNameUri", extraArg = Arg.CONTENT,
            clearTop = true,
        )
    )
    /**
     * hakuX (original Xbox, com.rfandango.haku_x): exported
     * LauncherActivity, "the entry for frontends' launches" per its
     * manifest — VIEW with file/content data URI (star-slash-star) plus a rom_path
     * extra carrying the absolute path. ISO/XISO only, no BIOS needed
     * since 1.0.0. Source: rfandango/hakuX manifest, verified
     * Dec 11, 2026.
     */
    private val HAKUX = listOf(
        Variant(
            listOf("com.rfandango.haku_x", "com.rfandango.haku_x.debug"),
            listOf("com.rfandango.haku_x.LauncherActivity"), VIEW,
            dataArg = Arg.CONTENT, mime = "*/*",
            extraKey = "rom_path", extraArg = Arg.PATH, extraOptional = true,
        )
    )

    /** Emulators that only ever open the app (parked for direct launch).
     *  Winlator mainline has no frontend launch interface (its game
     *  activity is not exported; verified Dec 11, 2026). */
    val PARKED = setOf("mame4droid", "mame", "winlator", "capyps5", "machlator", "magicdosbox", "lemuroid")

    /** Variants for an emulator display name, or null = open the app only. */
    fun variantsFor(emulatorName: String): List<Variant>? {
        val n = emulatorName.lowercase().replace(" ", "").replace("-", "")
        if (PARKED.any { n.startsWith(it) }) return null
        return when {
            n.startsWith("ppsspp") -> PPSSPP
            n.startsWith("dolphin") -> DOLPHIN
            n == "aethersx2" || n == "nethersx2" -> AETHER
            n.startsWith("duckstation") -> DUCKSTATION
            n == "eden" || n == "yuzu" || n == "edennightly" || n == "edenduo" -> EDEN_FAMILY
            n == "lemon" -> LEMON
            n.startsWith("sudachi") -> SUDACHI
            n == "azahar" || n == "lime3ds" || n.startsWith("citra") -> CITRA_FAMILY
            n == "melonds" -> MELONDS
            n == "watermelonds" -> WATERMELON
            n == "drastic" -> DRASTIC
            n == "flycast" -> FLYCAST
            n.startsWith("mupen64plus") -> MUPEN
            n.startsWith("snes9x") -> SNES9X
            n == "md.emu" || n == "mdemu" -> MDEMU
            n == "lynx.emu" || n == "lynxemu" -> LYNXEMU
            n == "bachatas4" || n == "bachata" -> BACHATA
            n == "cemu" -> CEMU
            n == "retroarch" -> RETROARCH
            n.startsWith("xendroid") -> XENDROID
            n == "armsx3" -> ARMSX3
            n == "armsx2" -> ARMSX2
            n == "vita3k" -> VITA3K
            n == "x360mobile" -> X360MOBILE
            n == "yabasanshiro" -> YABA
            n == "hakux" -> HAKUX
            n == "xbased" -> XBASED
            n == "banananative" -> BANANA
            n == "asterwake" -> ASTERWAKE
            n == "peanutsnative" -> PEANUTS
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
        GameSystem.ATARI7800 -> "prosystem"
        GameSystem.ATARI_LYNX -> "handy"
        GameSystem.ATARI_JAGUAR -> "virtualjaguar"
        GameSystem.VIRTUAL_BOY -> "mednafen_vb"
        GameSystem.POKEMON_MINI -> "pokemini"
        GameSystem.THREEDO -> "opera"
        GameSystem.NEOGEO_CD -> "neocd"
        GameSystem.DOS -> "dosbox_pure"
        else -> null
    }

    /** PS Vita title id ("PCSE00546") from stub contents or a name, when present. */
    fun vitaTitleId(markerContent: String?, name: String): String? {
        val marker = markerContent?.trim()?.uppercase()
            ?.takeIf { Regex("^[A-Z]{4}[0-9]{5}$").matches(it) }
        if (marker != null) return marker
        return Regex("\\b([A-Z]{4})[-_]?(\\d{5})\\b").find(name.uppercase())
            ?.let { it.groupValues[1] + it.groupValues[2] }
    }

    /** PS3 title id ("BLUS30001") from a file or folder name, when present. */
    fun ps3TitleId(name: String): String? =
        Regex("\\b([A-Z]{4})[-_]?(\\d{5})\\b").find(name.uppercase())?.let { it.groupValues[1] + it.groupValues[2] }

    /** PS4 / PS5 title id ("CUSA00900", "PPSA01341") from a name or marker. */
    fun playstationTitleId(markerContent: String?, name: String): String? {
        val marker = markerContent?.trim()?.uppercase()
            ?.takeIf { Regex("^[A-Z]{4}[0-9]{5}$").matches(it) }
        if (marker != null) return marker
        return Regex("\\b([A-Z]{4})[-_]?(\\d{5})\\b").find(name.uppercase())
            ?.let { it.groupValues[1] + it.groupValues[2] }
    }

    /**
     * TITLE_ID from a PARAM.SFO blob. Null when the file is not an SFO
     * or the key is missing.
     */
    fun titleIdFromSfo(bytes: ByteArray): String? {
        if (bytes.size < 20) return null
        if (bytes[0] != 0.toByte() || bytes[1] != 'P'.code.toByte() ||
            bytes[2] != 'S'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null
        fun u32(at: Int): Int {
            if (at + 4 > bytes.size) return -1
            return (bytes[at].toInt() and 0xff) or
                ((bytes[at + 1].toInt() and 0xff) shl 8) or
                ((bytes[at + 2].toInt() and 0xff) shl 16) or
                ((bytes[at + 3].toInt() and 0xff) shl 24)
        }
        fun u16(at: Int): Int {
            if (at + 2 > bytes.size) return -1
            return (bytes[at].toInt() and 0xff) or ((bytes[at + 1].toInt() and 0xff) shl 8)
        }
        val keyTable = u32(8)
        val dataTable = u32(12)
        val entries = u32(16)
        if (keyTable < 0 || dataTable < 0 || entries <= 0 || entries > 256) return null
        for (i in 0 until entries) {
            val index = 20 + i * 16
            if (index + 16 > bytes.size) return null
            val keyOff = u16(index)
            val dataLen = u32(index + 4)
            val dataOff = u32(index + 12)
            if (keyOff < 0 || dataOff < 0 || dataLen <= 0) continue
            val keyStart = keyTable + keyOff
            if (keyStart >= bytes.size) continue
            var keyEnd = keyStart
            while (keyEnd < bytes.size && bytes[keyEnd] != 0.toByte()) keyEnd++
            val key = String(bytes, keyStart, keyEnd - keyStart, Charsets.US_ASCII)
            if (key != "TITLE_ID") continue
            val start = dataTable + dataOff
            if (start < 0 || start >= bytes.size) return null
            val end = (start + dataLen).coerceAtMost(bytes.size)
            val raw = String(bytes, start, end - start, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
            return raw.uppercase().takeIf { Regex("^[A-Z]{4}[0-9]{5}$").matches(it) }
        }
        return null
    }

    /**
     * Ordered launch attempts for [variant] in installed package [pkg].
     * Empty = no direct launch possible (caller opens the app).
     */
    fun build(variant: Variant, pkg: String, romUri: String?, system: GameSystem, romName: String = "", markerContent: String? = null): List<LaunchSpec> {
        val content = romUri?.takeIf { it.startsWith("content://") }
        val path = romUri?.let { safToPath(it) }
        fun arg(a: Arg?): String? = when (a) {
            Arg.CONTENT -> content
            Arg.PATH -> path
            Arg.PATH_OR_CONTENT -> path ?: content
            null -> null
        }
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
            Kind.VITA3K -> {
                val titleId = vitaTitleId(markerContent, romName.ifBlank { path ?: "" })
                    ?: return emptyList()
                variant.activities.map { cls ->
                    LaunchSpec(
                        pkg, cls, variant.action,
                        extras = mapOf("AppStartParameters" to listOf("-r", titleId)),
                        clearTask = variant.clearTask, clearTop = variant.clearTop,
                    )
                }
            }
            Kind.BACHATA -> {
                val titleId = playstationTitleId(markerContent, romName.ifBlank { path ?: "" })
                    ?: return emptyList()
                variant.activities.map { cls ->
                    LaunchSpec(
                        pkg, cls, variant.action,
                        extras = mapOf("game_id" to titleId),
                        clearTask = variant.clearTask, clearTop = variant.clearTop,
                    )
                }
            }
            Kind.X360MOBILE -> {
                if (pkg == "emu.x360mobile.com") {
                    // Deep link needs a real file path; content:// is unevidenced.
                    val p = path ?: return emptyList()
                    val encoded = java.net.URLEncoder.encode("file://$p", "UTF-8")
                    listOf(
                        LaunchSpec(
                            pkg, "emu.x360mobile.com.MainActivity", VIEW,
                            data = "x360mobile://launch?uri=$encoded",
                            extras = mapOf("x360mobile_frontend" to true),
                            clearTask = true,
                        )
                    )
                } else {
                    val data = content ?: path?.let { "file://$it" } ?: return emptyList()
                    listOf(
                        LaunchSpec(
                            pkg, "emu.x360.mobile.X360MobileGameLaunchActivity", MAIN,
                            data = data, clearTask = true, grantUri = content,
                        )
                    )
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
                val data = variant.dataArg?.let {
                    arg(it) ?: if (variant.dataOptional) null else return emptyList()
                }
                val extra = variant.extraKey?.let { k ->
                    val v = arg(variant.extraArg)
                        ?: if (variant.extraOptional) null else return emptyList()
                    v?.let { k to it }
                }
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
