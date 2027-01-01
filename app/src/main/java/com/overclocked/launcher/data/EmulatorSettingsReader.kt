package com.overclocked.launcher.data

import android.content.Context

/**
 * Reads known emulator settings on device. Failures return fewer fields.
 */
object EmulatorSettingsReader {
    data class Result(
        val siteEmulator: String,
        val version: String,
        val settings: Map<String, String>,
        val driverHint: String?,
        val needsFolder: String? = null,
        /** pulled_per_game | pulled_global | unknown */
        val source: String = "unknown",
    )

    fun siteName(emulatorLabel: String, packageName: String?): String {
        val n = emulatorLabel.lowercase()
        val pkg = packageName.orEmpty().lowercase()
        return when {
            "eden" in n || "eden" in pkg -> if ("nightly" in n || "legacy" in pkg) "Eden Nightly" else "Eden (stable)"
            "xendroid" in n || "xendroid" in pkg -> "XenDroid"
            "dolphin" in n || "dolphin" in pkg -> "Dolphin"
            "azahar" in n || "azahar" in pkg -> "Azahar"
            "ppsspp" in n || "ppsspp" in pkg -> "PPSSPP"
            "retroarch" in n || "retroarch" in pkg -> "RetroArch"
            "nethersx2" in n || "aethersx2" in pkg -> "NetherSX2"
            "armsx2" in n || "armsx2" in pkg -> "ARMSX2"
            "droiddeck" in n || "droiddeck" in pkg -> "DroidDeck"
            "eden duo" in n -> "Eden Duo"
            "banana" in n -> "Banana Native"
            "peanuts" in n -> "Peanuts Native"
            "asterwake" in n -> "Asterwake"
            "lemon" in n -> "Lemon"
            "armsx3" in n || "armsx3" in pkg -> "ARMSX3"
            "cemu" in n || "watermelonu" in n -> "Cemu"
            "duckstation" in n || "duckstation" in pkg -> "DuckStation"
            "vita3k" in n || "vita3k" in pkg -> "Vita3K"
            "flycast" in n || "flycast" in pkg -> "Flycast"
            "watermelonds" in n -> "WatermelonDS"
            "melonds" in n || "melonds" in pkg -> "MelonDS"
            "mupen" in n || "mupen" in pkg -> "Mupen64Plus FZ"
            "yaba" in n || "yaba" in pkg -> "Yaba Sanshiro"
            "gamenative" in n || "gamenative" in pkg -> "GameNative"
            "gamehub" in n || "gamehub" in pkg -> "GameHub"
            "winlator" in n || "winlator" in pkg -> "Winlator"
            "malibridge" in n || "malibridge" in pkg -> "MaliBridge"
            "machlator" in n || "machlator" in pkg -> "Machlator"
            "hakux" in n -> "hakuX"
            "xbased" in n -> "xbased"
            "x360" in n -> "X360 Mobile"
            "bachata" in n -> "Bachata S4"
            "capyps5" in n || "capy" in n -> "CapyPS5"
            "mame4droid" in n -> "MAME4droid"
            "dosbox" in n -> "Magic DOSBox"
            "mgba" in n -> "mGBA"
            "snes9x" in n -> "Snes9x EX+"
            "md.emu" in n || "mdemu" in n -> "MD.emu"
            else -> emulatorLabel.ifBlank { "Other" }
        }
    }

    fun read(
        context: Context,
        emulatorLabel: String,
        packageName: String?,
        gameFileUri: String?,
        deviceAccess: Boolean,
        platform: String = "",
    ): Result {
        val site = siteName(emulatorLabel, packageName)
        val version = packageVersion(context, packageName)
        return try {
            when (site) {
                "Eden (stable)", "Eden Nightly" -> readEden(packageName, gameFileUri, deviceAccess, site, version)
                "XenDroid" -> readXendroid(packageName, gameFileUri, deviceAccess, site, version)
                "Dolphin" -> readDolphin(packageName, gameFileUri, deviceAccess, site, version)
                "Azahar" -> readAzahar(context, gameFileUri, site, version)
                "PPSSPP" -> readPpsspp(context, packageName, gameFileUri, deviceAccess, site, version)
                "RetroArch" -> readRetroarch(packageName, deviceAccess, site, version, platform)
                "NetherSX2", "ARMSX2" -> readPs2(site, packageName, gameFileUri, deviceAccess, version)
                "DuckStation" -> readDuckstation(packageName, gameFileUri, deviceAccess, site, version)
                else -> Result(site, version, emptyMap(), null)
            }
        } catch (_: Throwable) {
            Result(site, version, emptyMap(), null)
        }
    }

    private fun readEden(pkg: String?, uri: String?, root: Boolean, site: String, version: String): Result {
        val packages = listOfNotNull(pkg, "dev.eden.eden_emulator", "dev.legacy.eden_emulator").distinct()
        for (p in packages) {
            val global = readData(p, "config/config.ini", root) ?: continue
            val title = titleId16(uri)
            val per = title?.let { readData(p, "config/custom/$it.ini", root) }
            val parsed = EmulatorSettingsParse.eden(global, per)
            return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
        }
        return Result(site, version, emptyMap(), null)
    }

    private fun readXendroid(pkg: String?, uri: String?, root: Boolean, site: String, version: String): Result {
        val packages = listOfNotNull(pkg, "xendroid.compose.fork", "xendroid.compose").distinct()
        for (p in packages) {
            val global = readData(p, "compose/xenia-canary.config.toml", root) ?: continue
            val title = titleId8(uri)
            val per = title?.let { readData(p, "compose/config/$it.config.toml", root) }
            val parsed = EmulatorSettingsParse.xendroid(global, per)
            return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
        }
        return Result(site, version, emptyMap(), null)
    }

    private fun readDolphin(pkg: String?, uri: String?, root: Boolean, site: String, version: String): Result {
        val packages = listOfNotNull(pkg, "org.dolphinemu.dolphinemu").distinct()
        for (p in packages) {
            val gfx = readData(p, "Config/GFX.ini", root) ?: continue
            val dolphin = readData(p, "Config/Dolphin.ini", root)
            val gid = gamecubeId(uri)
            val per = gid?.let { readData(p, "GameSettings/$it.ini", root) }
            val parsed = EmulatorSettingsParse.dolphin(gfx, dolphin, per)
            return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
        }
        return Result(site, version, emptyMap(), null)
    }

    private fun readAzahar(context: Context, uri: String?, site: String, version: String): Result {
        val tree = CompatReportStore.azaharTree(context)
        val global = tree?.let { CompatConfigAccess.readTreeFile(context, it, "config/config.ini") }
            ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/Azahar/config/config.ini")
        if (global == null) return Result(site, version, emptyMap(), null, needsFolder = "azahar")
        val title = titleId16(uri)
        val per = title?.let { id ->
            tree?.let { CompatConfigAccess.readTreeFile(context, it, "config/custom/$id.ini") }
        }
        val parsed = EmulatorSettingsParse.azahar(global, per)
        return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
    }

    private fun readPpsspp(context: Context, pkg: String?, uri: String?, root: Boolean, site: String, version: String): Result {
        val tree = CompatReportStore.ppssppTree(context)
        val fromGrant = tree?.let {
            CompatConfigAccess.readTreeFile(context, it, "PSP/SYSTEM/ppsspp.ini")
                ?: CompatConfigAccess.readTreeFile(context, it, "SYSTEM/ppsspp.ini")
        }
        val shared = fromGrant
            ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/PSP/SYSTEM/ppsspp.ini")
            ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/PPSSPP/PSP/SYSTEM/ppsspp.ini")
        val data = shared ?: listOfNotNull(pkg, "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold").firstNotNullOfOrNull {
            readData(it, "PSP/SYSTEM/ppsspp.ini", root)
        }
        if (data == null) return Result(site, version, emptyMap(), null, needsFolder = if (tree == null) "ppsspp" else null)
        // P1: PPSSPP per-game ini PSP/SYSTEM/<DISC_ID>.ini was
        // ignored (global silently won). Disc id from the ROM
        // name/URI when present; absent id stays honestly global.
        val disc = discId(uri)
        val per = disc?.let { id ->
            tree?.let {
                CompatConfigAccess.readTreeFile(context, it, "PSP/SYSTEM/$id.ini")
                    ?: CompatConfigAccess.readTreeFile(context, it, "SYSTEM/$id.ini")
            } ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/PSP/SYSTEM/$id.ini")
                ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/PPSSPP/PSP/SYSTEM/$id.ini")
                ?: listOfNotNull(pkg, "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")
                    .firstNotNullOfOrNull { readData(it, "PSP/SYSTEM/$id.ini", root) }
        }
        val parsed = EmulatorSettingsParse.ppsspp(data, per)
        return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
    }

    private fun readRetroarch(pkg: String?, root: Boolean, site: String, version: String, platform: String): Result {
        val packages = listOfNotNull(pkg, "com.retroarch.aarch64", "com.retroarch").distinct()
        for (p in packages) {
            val cfg = readData(p, "retroarch.cfg", root)
                ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/RetroArch/retroarch.cfg")
                ?: continue
            // P1: core name was never passed (null). Derive it
            // from the game's system via the launch table.
            val core = GameSystem.entries.firstOrNull { it.label.equals(platform, true) }
                ?.let { EmulatorLaunch.retroArchCore(it) }
            val parsed = EmulatorSettingsParse.retroarch(cfg, core)
            return Result(site, version, parsed.settings, parsed.driverHint, source = "pulled_global")
        }
        return Result(site, version, emptyMap(), null)
    }

    private fun readPs2(site: String, pkg: String?, uri: String?, root: Boolean, version: String): Result {
        val packages = if (site == "ARMSX2") {
            listOfNotNull(pkg, "com.armsx2", "come.nanodata.armsx2")
        } else {
            listOfNotNull(pkg, "xyz.aethersx2.android", "xyz.aethersx2.custom")
        }.distinct()
        for (p in packages) {
            val ini = readData(p, "PCSX2-Android.ini", root) ?: readData(p, "PCSX2.ini", root) ?: continue
            val serial = ps2Serial(uri)
            val per = serial?.let { readData(p, "gamesettings/$it.ini", root) }
            val parsed = EmulatorSettingsParse.pcsx2(ini, per)
            return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
        }
        return Result(site, version, emptyMap(), null)
    }

    /** P2 DuckStation: only the launched package's own
     *  files/settings.ini + gamesettings/<Serial>.ini, only
     *  when actually readable; otherwise schema fallback. */
    private fun readDuckstation(pkg: String?, uri: String?, root: Boolean, site: String, version: String): Result {
        if (pkg.isNullOrBlank()) return Result(site, version, emptyMap(), null)
        val ini = readData(pkg, "settings.ini", root) ?: return Result(site, version, emptyMap(), null)
        val serial = ps2Serial(uri) ?: discId(uri)
        val per = serial?.let { readData(pkg, "gamesettings/$it.ini", root) }
        val parsed = EmulatorSettingsParse.duckstation(ini, per)
        return Result(site, version, parsed.settings, parsed.driverHint, source = if (per != null) "pulled_per_game" else "pulled_global")
    }

    private fun readData(pkg: String, relative: String, root: Boolean): String? {
        val path = "/storage/emulated/0/Android/data/$pkg/files/$relative"
        CompatConfigAccess.readSharedFile(path)?.let { return it }
        return CompatConfigAccess.readAndroidData(path, root)
    }

    private fun packageVersion(context: Context, pkg: String?): String {
        if (pkg.isNullOrBlank()) return ""
        return runCatching {
            context.packageManager.getPackageInfo(pkg, 0).versionName.orEmpty()
        }.getOrDefault("")
    }

    fun titleId16(uri: String?): String? {
        // Jan 1 batch item 6 audit: per-game Eden config
        // (config/custom/<TITLEID>.ini) was only found when the
        // ROM *filename* carried the 16-hex title id; otherwise
        // the global config silently won (Hades showed global
        // 4x, Chris's per-game is 2x). Search the whole decoded
        // URI/path, not just the last segment. Settings are
        // also editable in the sheet now, so a miss is fixable
        // before sending instead of silently wrong.
        val decoded = uri?.let { android.net.Uri.decode(it) } ?: return null
        return Regex("(?<![0-9A-Fa-f])[0-9A-Fa-f]{16}(?![0-9A-Fa-f])").find(decoded)?.value?.uppercase()
    }

    fun titleId8(uri: String?): String? {
        val name = uri?.let { android.net.Uri.parse(it).lastPathSegment } ?: uri ?: return null
        return Regex("(?<![0-9A-Fa-f])[0-9A-Fa-f]{8}(?![0-9A-Fa-f])").find(name)?.value?.uppercase()
    }

    fun gamecubeId(uri: String?): String? {
        val name = uri?.let { android.net.Uri.parse(it).lastPathSegment } ?: uri ?: return null
        return Regex("[A-Z0-9]{6}").find(name.uppercase())?.value
    }

    fun discId(uri: String?): String? {
        val decoded = uri?.let { android.net.Uri.decode(it) } ?: return null
        return Regex("(?i)(?<![A-Z0-9])[A-Z]{4}[-_]?[0-9]{5}(?![0-9])").find(decoded)
            ?.value?.uppercase()?.replace("-", "")?.replace("_", "")
    }

    fun ps2Serial(uri: String?): String? {
        val name = uri?.let { android.net.Uri.parse(it).lastPathSegment } ?: uri ?: return null
        return Regex("(?i)[A-Z]{4}[-_]?[0-9]{5}").find(name)?.value?.uppercase()?.replace('_', '-')
    }
}
