package com.overclocked.launcher.data

/**
 * Android package ids keyed by hub emulator id.
 *
 * Starts from the packages and launch configs Rift already ships.
 * Newly listed hub emulators are included only when the applicationId
 * was read from the official repo (build.gradle / AndroidManifest) or
 * from that project's own install notes that name the package.
 * Hub `android.packages` is merged on top so the site can add ids
 * without an app update.
 */
object EmulatorPackages {
    private val builtIn: Map<String, List<String>> = mapOf(
        "armsx2" to listOf("com.armsx2", "come.nanodata.armsx2", "come.nanodata.armsx2.debug"),
        "armsx3" to listOf("com.armsx3", "com.armsx3.play"),
        "asterwake" to listOf(
            "dev.asterwake.android",
            "dev.nxnative.android.play",
            "dev.nxnative.android",
        ),
        "azahar" to listOf("org.azahar_emu.azahar"),
        "banana-native" to listOf(
            "dev.bananative.app",
            "dev.nxnative.android.play",
            "dev.nxnative.android",
        ),
        "cemu" to listOf("info.cemu.cemu", "info.cemu.Cemu"),
        "dolphin" to listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.debug"),
        "droiddeck" to listOf("com.droiddeck.launcher", "com.droiddeck", "com.droiddeck.app"),
        "duckstation" to listOf("com.github.stenzek.duckstation"),
        "eden" to listOf(
            "dev.eden.eden_emulator",
            "dev.legacy.eden_emulator",
        ),
        "eden-nightly" to listOf(
            "dev.eden.eden_emulator.nightly",
            "dev.legacy.eden_emulator.nightly",
        ),
        "eden-duo" to listOf("dev.igawa6.edenduo", "dev.igawa6.edenduo.dev"),
        "flycast" to listOf("com.flycast.emulator"),
        "gamehub" to listOf(
            "com.xiaoji.egggame",
            "gamehub.lite",
            "com.xiaoji.egggame.realme",
            "com.xiaoji.egggame.redmagic",
        ),
        "gamenative" to listOf("app.gamenative"),
        "hakux" to listOf("com.rfandango.haku_x", "com.rfandango.haku_x.debug"),
        "bachata" to listOf("com.bachatas4.android", "com.bachatas4.android.github"),
        "magic-dosbox" to listOf("bruenor.magicbox"),
        "magic-dosbox-lite" to listOf("bruenor.magicbox.free"),
        "lemon" to listOf(
            "dev.lemon.lemon_emulator",
            "dev.lemon.lemon_emulator.nightly",
            "dev.lemon.lemon_emulator.lite",
            "dev.legacy.lemon_emulator",
        ),
        "lemuroid" to listOf("com.swordfish.lemuroid", "com.swordfish.lemuroid.debug"),
        "malibridge" to listOf("com.droiddeck.launcher.mali"),
        "machlator" to listOf("com.K1rAQu.Machlator"),
        "mame4droid" to listOf("com.seleuco.mame4d2024", "com.seleuco.mame4droid"),
        "md-emu" to listOf("com.explusalpha.MdEmu"),
        "melonds" to listOf("me.magnum.melonds", "me.magnum.melonds.nightly"),
        "mupen64plus-ae" to listOf("org.mupen64plusae.v3.alpha"),
        "mupen64plus-fz" to listOf("org.mupen64plusae.v3.fzurita", "org.mupen64plusae.v3.fzurita.pro"),
        "nethersx2" to listOf("xyz.aethersx2.android", "xyz.aethersx2.custom"),
        "peanuts-native" to listOf("dev.nxnative.android.peanuts", "dev.nxnative.android"),
        "ppsspp" to listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold"),
        "retroarch" to listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32"),
        "snes9x-ex-plus" to listOf("com.explusalpha.Snes9xPlus"),
        "vita3k" to listOf("org.vita3k.emulator"),
        "watermelonds" to listOf(
            "me.magnum.melondualds",
            "me.magnum.melondualds.playstore",
            "me.magnum.melondualds.nightly",
            "me.magnum.melondualds.playstore.nightly",
            "me.magnum.melondualds.dev",
        ),
        "winlator" to listOf("com.winlator"),
        "x360-mobile" to listOf("emu.x360mobile.com", "emu.x360.mobile"),
        "xbased" to listOf("com.crazyriddler.xbased", "com.crazyriddler.xbased.dev"),
        "xendroid" to listOf("xendroid.compose", "xendroid.compose.debug"),
        "xendroid-plus" to listOf("xendroid.compose.fork"),
        "yaba-sanshiro" to listOf("org.devmiyax.yabasanshioro2", "org.devmiyax.yabasanshioro2.pro"),
        "capyps5" to listOf("org.capyps5.emulator", "org.capyps5.emulator.debug"),
    )

    fun builtInPackages(id: String): List<String> = builtIn[id].orEmpty()

    fun packagesFor(id: String, hubPackages: List<String> = emptyList()): List<String> =
        (builtInPackages(id) + hubPackages.map { it.trim() }.filter { PACKAGE_OK.matches(it) })
            .filter { it !in IMPERSONATION_PACKAGES }
            .distinct()

    fun allKnownPackages(): List<String> =
        builtIn.values.flatten().distinct()

    private val PACKAGE_OK = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    /** Package ids that belong to other real apps. Never treat these as emulators. */
    private val IMPERSONATION_PACKAGES = setOf(
        "com.miHoYo.Yuanshen",
        "com.antutu.ABenchMark",
        "com.ludashi.benchmark",
        "com.tencent.ig",
    )
}

fun EmulatorEntry.knownPackages(): List<String> =
    (packages + listOfNotNull(packageName, altPackageName) + EmulatorPackages.packagesFor(id))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
