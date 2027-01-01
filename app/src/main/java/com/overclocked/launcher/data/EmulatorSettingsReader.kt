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
            else -> emulatorLabel.ifBlank { "Other" }
        }
    }

    fun read(
        context: Context,
        emulatorLabel: String,
        packageName: String?,
        gameFileUri: String?,
        deviceAccess: Boolean,
    ): Result {
        val site = siteName(emulatorLabel, packageName)
        val version = packageVersion(context, packageName)
        return try {
            when (site) {
                "Eden (stable)", "Eden Nightly" -> readEden(packageName, gameFileUri, deviceAccess, site, version)
                "XenDroid" -> readXendroid(packageName, gameFileUri, deviceAccess, site, version)
                "Dolphin" -> readDolphin(packageName, gameFileUri, deviceAccess, site, version)
                "Azahar" -> readAzahar(context, gameFileUri, site, version)
                "PPSSPP" -> readPpsspp(context, packageName, deviceAccess, site, version)
                "RetroArch" -> readRetroarch(packageName, deviceAccess, site, version)
                "NetherSX2", "ARMSX2" -> readPs2(site, packageName, gameFileUri, deviceAccess, version)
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
            return Result(site, version, parsed.settings, parsed.driverHint)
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
            return Result(site, version, parsed.settings, parsed.driverHint)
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
            return Result(site, version, parsed.settings, parsed.driverHint)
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
        return Result(site, version, parsed.settings, parsed.driverHint)
    }

    private fun readPpsspp(context: Context, pkg: String?, root: Boolean, site: String, version: String): Result {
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
        val parsed = EmulatorSettingsParse.ppsspp(data, null)
        return Result(site, version, parsed.settings, parsed.driverHint)
    }

    private fun readRetroarch(pkg: String?, root: Boolean, site: String, version: String): Result {
        val packages = listOfNotNull(pkg, "com.retroarch.aarch64", "com.retroarch").distinct()
        for (p in packages) {
            val cfg = readData(p, "retroarch.cfg", root)
                ?: CompatConfigAccess.readSharedFile("/storage/emulated/0/RetroArch/retroarch.cfg")
                ?: continue
            val parsed = EmulatorSettingsParse.retroarch(cfg, null)
            return Result(site, version, parsed.settings, parsed.driverHint)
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
            return Result(site, version, parsed.settings, parsed.driverHint)
        }
        return Result(site, version, emptyMap(), null)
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

    fun ps2Serial(uri: String?): String? {
        val name = uri?.let { android.net.Uri.parse(it).lastPathSegment } ?: uri ?: return null
        return Regex("(?i)[A-Z]{4}[-_]?[0-9]{5}").find(name)?.value?.uppercase()?.replace('_', '-')
    }
}
