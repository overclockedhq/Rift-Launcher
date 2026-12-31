package com.overclocked.launcher.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.overclocked.launcher.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * B65: the Downloads hub — direct emulator APK downloads, live version
 * fetching, GPU filtering, and the driver versions view.
 *
 * Sources (all verified Dec 8, 2026):
 * - The 30-emulator catalogue mirrors the B64 table in
 *   [com.overclocked.launcher.ui.components.EmulatorDownloads] — same
 *   names, same alphabetical order, same fallback URLs verbatim.
 * - Direct-download repos and their asset-pick rules were verified
 *   Dec 8, 2026 (9 entries) and re-audited Dec 11, 2026: 15 entries
 *   now download straight from the project's own releases (14 GitHub
 *   + Eden via its Forgejo). The rest have no official release APK
 *   (Play-only, paid, ZIP-wrapped nightlies, or desktop-only
 *   releases) and stay approved link-outs — see per-entry notes.
 * - Drivers mirror https://overclockedhq.com/drivers.json exactly
 *   (fetched live Dec 8, 2026 into ~/workspace/drivers.json): one
 *   request returns all 20 drivers with their back-catalogues, so
 *   Rift never needs ~20 GitHub API calls and never re-hosts a
 *   proprietary Qualcomm zip. The URL always comes from drivers.json
 *   — the maintainer's own release asset.
 *
 * Rules that must not drift (Chris, Dec 8):
 * - Official links only. Never link a third-party mirror or patched
 *   build. Eden has no GitHub (its releases page was blocked after a
 *   Nintendo takedown, Feb 2026) — direct download comes from its
 *   own Forgejo releases API instead. GameHub has no official GitHub
 *   repo; GitHub results for it are third-party patched builds and
 *   must NOT be linked. hakuX and the Cemu Android port are
 *   GitHub-releases-only — any store/paid copy is a scam.
 * - Never invent a driver recommendation: [DownloadsHub.recommendedDrivers]
 *   only returns picks where a real recommendation was found, and
 *   every pick records its source string.
 * - Stale versions are never presented as fresh: a failed refresh
 *   keeps the cached state, sets the error flag, and does NOT advance
 *   the fetch clock, so the next refresh retries.
 * - Unauthenticated GitHub API calls are capped at 60/hour/IP, so
 *   live fetching is cached aggressively (24h) and [refreshAll] with
 *   force=false is a no-op while the cache is fresh.
 */
private const val TAG = "DownloadsHub"

/** Dedicated DataStore file for everything in this hub. */
val Context.downloadsDataStore: DataStore<Preferences> by preferencesDataStore(name = "downloads")

private val EMULATOR_STATES_KEY = stringPreferencesKey("emulator_states_json")
private val EMULATOR_FETCHED_AT_KEY = longPreferencesKey("emulator_fetched_at")
private val DRIVERS_JSON_KEY = stringPreferencesKey("drivers_json")
private val EMULATOR_CATALOG_JSON_KEY = stringPreferencesKey("emulator_catalog_json")
private val EMULATOR_CATALOG_FETCHED_AT_KEY = longPreferencesKey("emulator_catalog_fetched_at")
private val EMULATOR_CATALOG_ERROR_KEY = booleanPreferencesKey("emulator_catalog_error")
/** Live per-stream driver heads from the direct-GitHub poll (written by UpdateAlerts, read by the drivers merge below). */
internal val LIVE_DRIVERS_KEY = stringPreferencesKey("update_alerts_live_drivers")
private val DRIVERS_FETCHED_AT_KEY = longPreferencesKey("drivers_fetched_at")
private val DRIVERS_ERROR_KEY = booleanPreferencesKey("drivers_error")
private val GPU_FILTER_KEY = stringPreferencesKey("gpu_filter")

private val json = Json {
    ignoreUnknownKeys = true
    // drivers.json omits some keys (gpus, socs) and the size key on
    // some zip assets; a future fetch may also send explicit nulls.
    // Treat a null exactly like an absent key so defaults apply.
    explicitNulls = false
}

/**
 * How to pick the APK out of a release's asset list. The pick runs
 * against the LIVE release at fetch time, so a later release that
 * adds (or renames) an APK becomes direct-download automatically.
 */
enum class ApkPick {
    /** Exactly one APK per release; take it. */
    SINGLE,

    /**
     * ARMSX2/ARMSX3 ship 4 APKs per release (sdk30/sdk33/sdk35 plus a
     * legacy-armv8.1-sdk30 build). Pick by SDK number, see
     * [DownloadsHub.pickSdkAsset].
     */
    SDK_PICK,

    /** Azahar ships googleplay + vanilla APKs; prefer vanilla. */
    VANILLA,

    /**
     * Plain build only. DroidDeck also ships antutu/ludashi/pubg
     * benchmark-spoof variants and GameNative a legacy-xr variant —
     * never pick those.
     */
    PLAIN,

    /** Eden ships standard/optimized/legacy/chromeos APKs; take standard. */
    STANDARD
}

/**
 * One row of the Downloads catalogue. [fallbackUrl] is the B64 URL
 * verbatim (Play Store / official site / GitHub releases page) and is
 * what the UI opens when there is no direct download — either because
 * [githubRepo] is null or because the latest release has no usable
 * APK. [apkPick] is only consulted when [githubRepo] is non-null.
 */
data class EmulatorEntry(
    val id: String,
    val name: String,
    val systems: String,
    val githubRepo: String?,
    val apkPick: ApkPick,
    val fallbackUrl: String,
    val pcOnly: Boolean,
    val note: String? = null,
    /** B67: bundled official logo drawable (res/drawable/emu_<id>.png), or null when none was found. */
    val logoRes: Int? = null,
    /** Hub logo URL resolved against https://overclockedhq.com, or null when the hub has none. */
    val logoUrl: String? = null,
    /** B67: Android package name for the installed check, or null when the emulator has no Android app. */
    val packageName: String? = null,
    /** B67: second known package for the same emulator (e.g. Play
     * Store flavour vs the GitHub APK's applicationId) — also counts
     * as installed. */
    val altPackageName: String? = null,
    /** Forgejo repo ("owner/name") for projects whose releases live
     *  off GitHub; same release-JSON shape. */
    val forgejoRepo: String? = null,
    /** Forgejo host for [forgejoRepo]. Eden and Banana Native use
     *  git.eden-emu.dev; Peanuts Native uses git.peanuts-native.dev. */
    val forgejoHost: String? = null,
    /** Optional APK filename pattern (`Machlator-<version>.apk`,
     *  `EdenDuo-*.apk`). When set, only matching assets are picked. */
    val apkPattern: String? = null,
    val requirements: String? = null,
    val warning: String? = null,
    val caveat: String? = null,
    val description: String? = null,
    val order: Int = 0,
    val hidden: Boolean = false,
    /** When true, the live checker may take a prerelease if no
     *  stable release in the window has a usable APK. */
    val includePrerelease: Boolean = false,
    /** All known Android package ids, including hub `android.packages`. */
    val packages: List<String> = emptyList(),
    /** Hub `android.launch`, used before the built-in launch table. */
    val androidLaunch: HubLaunchSpec? = null,
) {
    /** True when Rift can download the APK straight from the project. */
    val hasDirectDownload: Boolean get() = githubRepo != null || forgejoRepo != null
}

/**
 * The bundled Downloads catalogue: the original B64 table plus
 * hakuX, Winlator, and the Dec 31, 2026 additions. Alphabetical.
 * Direct-download rows come from the project's own releases; the
 * rest stay approved link-outs. [entries] is the live list: a
 * validated remote catalog when one has landed, otherwise this
 * bundled copy.
 */
object EmulatorCatalog {
    val bundled: List<EmulatorEntry> = listOf(
        EmulatorEntry(
            id = "armsx2", name = "ARMSX2", systems = "PS2",
            githubRepo = "ARMSX2/ARMSX2", apkPick = ApkPick.SDK_PICK,
            fallbackUrl = "https://play.google.com/store/apps/details?id=come.nanodata.armsx2",
            pcOnly = false,
            logoRes = R.drawable.emu_armsx2,
            packageName = "com.armsx2",
            altPackageName = "come.nanodata.armsx2"
        ),
        EmulatorEntry(
            id = "armsx3", name = "ARMSX3", systems = "PS3",
            githubRepo = "ARMSX2/ARMSX3", apkPick = ApkPick.SDK_PICK,
            fallbackUrl = "https://github.com/ARMSX2/ARMSX3/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_armsx3,
            packageName = "com.armsx3",
            altPackageName = "com.armsx3.play"
        ),
        EmulatorEntry(
            id = "asterwake", name = "Asterwake", systems = "Switch & Switch 2",
            githubRepo = "Link-248/asterwake", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/Link-248/asterwake/releases",
            pcOnly = false,
            apkPattern = "asterwake-<version>.apk",
            requirements = "Android 13+, Vulkan 1.3. No fixed RAM minimum; 8 GB devices get memory-saving options.",
            caveat = "No games, firmware or keys included; encrypted files need your own console keys and dump.",
            description = "Switch 1 and Switch 2 native layer for Android. Prepares your own dumps itself.",
            packageName = "dev.asterwake.android"
        ),
        EmulatorEntry(
            id = "azahar", name = "Azahar", systems = "Nintendo 3DS",
            githubRepo = "azahar-emu/azahar", apkPick = ApkPick.VANILLA,
            fallbackUrl = "https://github.com/azahar-emu/azahar/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_azahar,
            packageName = "org.azahar_emu.azahar"
        ),
        EmulatorEntry(
            id = "banana-native", name = "Banana Native", systems = "Switch & Switch 2",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://git.eden-emu.dev/Wick3dPhant0m/BananaNative/releases",
            pcOnly = false,
            forgejoRepo = "Wick3dPhant0m/BananaNative",
            forgejoHost = "git.eden-emu.dev",
            apkPattern = "banana-native-*.apk",
            requirements = "Android 13+, Snapdragon, 12 GB RAM (16 GB for Mario Kart World).",
            warning = "0.4.0 Preview uses a new signing key and installs alongside the old app. Back up saves, move them manually, and keep the old app until the latest save loads.",
            caveat = "No games, keys or firmware included; bring your own dumps.",
            description = "Switch and Switch 2 native layer for Android. Own dumps run through per-game profiles.",
            packageName = "dev.bananative.app",
            altPackageName = "dev.bananative.android",
            includePrerelease = true
        ),
        // Unofficial Android port (SapphireRhodonite, on SSimco's
        // port); the official Cemu team does not endorse it and warns
        // app-store "Cemu" APKs are scams. GitHub releases only.
        EmulatorEntry(
            id = "cemu", name = "Cemu", systems = "Wii U",
            githubRepo = "SapphireRhodonite/Cemu", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/SapphireRhodonite/Cemu/releases",
            pcOnly = false,
            note = "Unofficial Android port — store copies are scams",
            logoRes = R.drawable.emu_cemu,
            packageName = "info.cemu.cemu",
            altPackageName = "info.cemu.Cemu"
        ),
        EmulatorEntry(
            id = "dolphin", name = "Dolphin", systems = "GameCube & Wii",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=org.dolphinemu.dolphinemu",
            pcOnly = false,
            logoRes = R.drawable.emu_dolphin,
            packageName = "org.dolphinemu.dolphinemu"
        ),
        EmulatorEntry(
            id = "droiddeck", name = "DroidDeck", systems = "Steam / PC",
            githubRepo = "Droid-Deck/DroidDeck", apkPick = ApkPick.PLAIN,
            fallbackUrl = "https://github.com/Droid-Deck/DroidDeck/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_droiddeck,
            packageName = "com.droiddeck.launcher"
        ),
        EmulatorEntry(
            id = "duckstation", name = "DuckStation", systems = "PS1",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=com.github.stenzek.duckstation",
            pcOnly = false,
            logoRes = R.drawable.emu_duckstation,
            packageName = "com.github.stenzek.duckstation"
        ),
        // No GitHub: Eden's GitHub releases page was blocked after a
        // Nintendo takedown (Feb 2026); it distributes from its own
        // Forgejo (git.eden-emu.dev), whose releases API is
        // GitHub-shaped — direct download from there, never a mirror.
        // Standard build only (optimized spoofs another package id,
        // legacy uses dev.legacy.eden_emulator).
        EmulatorEntry(
            id = "eden", name = "Eden", systems = "Switch",
            githubRepo = null, apkPick = ApkPick.STANDARD,
            fallbackUrl = "https://eden-emu.dev/",
            pcOnly = false,
            logoRes = R.drawable.emu_eden,
            packageName = "dev.eden.eden_emulator",
            altPackageName = "dev.legacy.eden_emulator",
            forgejoRepo = "eden-emu/eden",
            forgejoHost = "git.eden-emu.dev"
        ),
        EmulatorEntry(
            id = "eden-duo", name = "Eden Duo", systems = "Switch",
            githubRepo = "igawa6/eden-duo", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/igawa6/eden-duo/releases",
            pcOnly = false,
            apkPattern = "EdenDuo-*.apk",
            requirements = "Android 13+ arm64.",
            caveat = "Your own legally obtained game dump, matching update, and your console's keys and firmware are required. None are included.",
            description = "Eden fork for dual-screen handhelds. Game on the top screen, companion view on the second screen.",
            packageName = "dev.igawa6.edenduo"
        ),
        EmulatorEntry(
            id = "flycast", name = "Flycast", systems = "Dreamcast",
            githubRepo = "flyinghead/flycast", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/flyinghead/flycast/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_flycast,
            packageName = "com.flycast.emulator"
        ),
        // No official GitHub repo. GitHub results for GameHub are
        // third-party patched builds; never link those. The official
        // site build imports local Windows games; the Play build is
        // store-policy limited — link the site.
        EmulatorEntry(
            id = "gamehub", name = "GameHub", systems = "Steam / PC",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://gamehub.xiaoji.com/",
            pcOnly = false,
            logoRes = R.drawable.emu_gamehub,
            packageName = "com.xiaoji.egggame"
        ),
        EmulatorEntry(
            id = "gamenative", name = "GameNative", systems = "Steam / PC",
            githubRepo = "utkarshdalal/GameNative", apkPick = ApkPick.PLAIN,
            fallbackUrl = "https://github.com/utkarshdalal/GameNative/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_gamenative,
            packageName = "app.gamenative"
        ),
        // Free/GPL; GitHub releases are the ONLY official download —
        // the README warns any paid/store copy is a scam.
        EmulatorEntry(
            id = "hakux", name = "hakuX", systems = "Xbox",
            githubRepo = "rfandango/hakuX", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/rfandango/hakuX/releases",
            pcOnly = false,
            note = "Free — GitHub is the only official download; paid copies are scams",
            packageName = "com.rfandango.haku_x"
        ),
        EmulatorEntry(
            id = "mame", name = "MAME", systems = "Arcade & Neo Geo · PC only",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://www.mamedev.org/",
            pcOnly = true,
            logoRes = R.drawable.emu_mame
        ),
        // MAME4droid Current (MAME 0.289 romset) — bare APK on GitHub
        // releases, same package as its Play build. The legacy
        // 0.139u1 app (com.seleuco.mame4droid) is a different romset;
        // it still counts as installed.
        EmulatorEntry(
            id = "mame4droid", name = "MAME4droid", systems = "Arcade",
            githubRepo = "seleuco/MAME4droid-Current", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=com.seleuco.mame4d2024",
            pcOnly = false,
            note = "Current build · MAME 0.289 romset",
            logoRes = R.drawable.emu_mame4droid,
            packageName = "com.seleuco.mame4d2024",
            altPackageName = "com.seleuco.mame4droid"
        ),
        EmulatorEntry(
            id = "bachata", name = "Bachata S4", systems = "PS4",
            githubRepo = "JICA98/Bachata-S4", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=com.bachatas4.android",
            pcOnly = false,
            description = "Experimental PS4 emulation for ARM64 Android.",
            packageName = "com.bachatas4.android",
            altPackageName = "com.bachatas4.android.github"
        ),
        EmulatorEntry(
            id = "capyps5", name = "CapyPS5", systems = "PS5",
            githubRepo = "Ghael-V/CapyPS5", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/Ghael-V/CapyPS5/releases",
            pcOnly = false,
            description = "PS5 emulator for Android. Opens without starting the game from Rift.",
            packageName = "org.capyps5.emulator",
            altPackageName = "org.capyps5.emulator.debug"
        ),
        EmulatorEntry(
            id = "magic-dosbox", name = "Magic DOSBox", systems = "DOS",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=bruenor.magicbox",
            pcOnly = false,
            description = "DOSBox for Android. Starts games already in its own collection.",
            packageName = "bruenor.magicbox"
        ),
        EmulatorEntry(
            id = "magic-dosbox-lite", name = "Magic DOSBox Lite", systems = "DOS",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=bruenor.magicbox.free",
            pcOnly = false,
            description = "Free Magic DOSBox build. Starts games already in its own collection.",
            packageName = "bruenor.magicbox.free"
        ),
        EmulatorEntry(
            id = "machlator", name = "Machlator", systems = "Mac games",
            githubRepo = "K1rAQu/Machlator", apkPick = ApkPick.PLAIN,
            fallbackUrl = "https://github.com/K1rAQu/Machlator/releases",
            pcOnly = false,
            apkPattern = "Machlator-<version>.apk",
            requirements = "Android 12+, Adreno 7xx/8xx, Vulkan 1.3, 12 GB RAM recommended.",
            caveat = "You need your own Mac copy of each game; Machlator contains no game files.",
            description = "Native layer that runs macOS Apple silicon games on Android. Intel Mac games are experimental.",
            packageName = "com.K1rAQu.Machlator",
            includePrerelease = true
        ),
        EmulatorEntry(
            id = "malibridge", name = "MaliBridge", systems = "Steam / PC",
            githubRepo = "ASEbrahim/MaliBridge", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/ASEbrahim/MaliBridge/releases",
            pcOnly = false,
            apkPattern = "DroidDeck-MaliBridge-v<version>.apk",
            requirements = "Arm Mali GPU. Android 8+, 8 GB RAM, 12 GB for big games.",
            description = "DroidDeck build for Mali GPUs. PC and Steam games on the stock Mali driver.",
            packageName = "com.droiddeck.launcher.mali"
        ),
        EmulatorEntry(
            id = "md-emu", name = "MD.emu", systems = "Genesis, Master System, Sega CD",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu",
            pcOnly = false,
            logoRes = R.drawable.emu_md_emu,
            packageName = "com.explusalpha.MdEmu"
        ),
        // The Android app is the rafaelvcaetano port (upstream
        // melonDS is desktop-only); same package on GitHub and Play.
        EmulatorEntry(
            id = "melonds", name = "MelonDS", systems = "Nintendo DS",
            githubRepo = "rafaelvcaetano/melonDS-android", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/rafaelvcaetano/melonDS-android/releases",
            pcOnly = false,
            note = "Unofficial Android port",
            logoRes = R.drawable.emu_melonds,
            packageName = "me.magnum.melonds",
            altPackageName = "me.magnum.melonds.nightly"
        ),
        // No official mGBA Android app exists (mgba.io FAQ) — the
        // project points Android users at the RetroArch core, which
        // is Rift's GBA default. Row stays for the official site.
        EmulatorEntry(
            id = "mgba", name = "mGBA", systems = "GBA, GB & GBC",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://mgba.io/downloads.html",
            pcOnly = false,
            note = "No Android app — use RetroArch's mGBA core",
            logoRes = R.drawable.emu_mgba
        ),
        // Its GitHub repo is the source repo, not a releases page with
        // an APK — no direct download (verified Dec 8, 2026).
        EmulatorEntry(
            id = "mupen64plus-ae", name = "Mupen64Plus AE", systems = "N64",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/mupen64plus-ae/mupen64plus-ae",
            pcOnly = false,
            logoRes = R.drawable.emu_mupen64plus_ae,
            packageName = "org.mupen64plusae.v3.alpha"
        ),
        EmulatorEntry(
            id = "mupen64plus-fz", name = "Mupen64Plus FZ", systems = "N64",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita",
            pcOnly = false,
            logoRes = R.drawable.emu_mupen64plus_fz,
            packageName = "org.mupen64plusae.v3.fzurita"
        ),
        EmulatorEntry(
            id = "nethersx2", name = "NetherSX2", systems = "PS2",
            githubRepo = "Trixarian/NetherSX2-patch", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/Trixarian/NetherSX2-patch/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_nethersx2,
            packageName = "xyz.aethersx2.android"
        ),
        EmulatorEntry(
            id = "peanuts-native", name = "Peanuts Native", systems = "Switch",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://git.peanuts-native.dev/igawa6/peanuts-native/releases",
            pcOnly = false,
            forgejoRepo = "igawa6/peanuts-native",
            forgejoHost = "git.peanuts-native.dev",
            apkPattern = "PeanutsNative-*.apk",
            requirements = "Android 13+, Snapdragon, Vulkan 1.3, 12 GB RAM recommended.",
            warning = "Install updates over the app. Uninstalling deletes saves and built games.",
            caveat = "Your own prod.keys, firmware and game dump are required; ships no Nintendo code, firmware or keys.",
            description = "Switch 1 native layer for Android. Switch 1 games only.",
            packageName = "dev.nxnative.android.peanuts",
            includePrerelease = true
        ),
        EmulatorEntry(
            id = "ppsspp", name = "PPSSPP", systems = "PSP",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=org.ppsspp.ppsspp",
            pcOnly = false,
            logoRes = R.drawable.emu_ppsspp,
            packageName = "org.ppsspp.ppsspp",
            altPackageName = "org.ppsspp.ppssppgold"
        ),
        // GitHub releases are source-only; APKs live on
        // retroarch.com/buildbot. Libretro recommends the site build
        // over Play (Play builds cap the core downloader).
        EmulatorEntry(
            id = "retroarch", name = "RetroArch", systems = "Multi-system · most retro consoles",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://www.retroarch.com/",
            pcOnly = false,
            logoRes = R.drawable.emu_retroarch,
            packageName = "com.retroarch.aarch64",
            altPackageName = "com.retroarch"
        ),
        EmulatorEntry(
            id = "rpcs3", name = "RPCS3", systems = "PS3 · PC only",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://rpcs3.net/",
            pcOnly = true,
            logoRes = R.drawable.emu_rpcs3
        ),
        EmulatorEntry(
            id = "snes9x-ex-plus", name = "Snes9x EX+", systems = "SNES",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.Snes9xPlus",
            pcOnly = false,
            logoRes = R.drawable.emu_snes9x_ex_plus,
            packageName = "com.explusalpha.Snes9xPlus"
        ),
        EmulatorEntry(
            id = "vita3k", name = "Vita3K", systems = "PS Vita",
            githubRepo = "Vita3K/Vita3K-Android", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://vita3k.org/",
            pcOnly = false,
            logoRes = R.drawable.emu_vita3k,
            packageName = "org.vita3k.emulator"
        ),
        EmulatorEntry(
            id = "watermelonds", name = "WatermelonDS", systems = "Nintendo DS",
            githubRepo = "SapphireRhodonite/WatermelonDS", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/SapphireRhodonite/WatermelonDS/releases",
            pcOnly = false,
            apkPattern = "WatermelonDS-<version>.apk",
            caveat = "Bring your own games; Download Play guests and PictoChat need your own DS BIOS and firmware.",
            description = "melonDS fork for dual-screen handhelds and foldables, with Vulkan and local multiplayer.",
            packageName = "me.magnum.melondualds"
        ),
        EmulatorEntry(
            id = "winlator", name = "Winlator", systems = "Steam / PC",
            githubRepo = "brunodev85/winlator", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/brunodev85/winlator/releases",
            pcOnly = false,
            packageName = "com.winlator"
        ),
        EmulatorEntry(
            id = "x360-mobile", name = "X360 Mobile", systems = "Xbox 360",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://x360mobile.com/",
            pcOnly = false,
            note = "Closed-source — security questions raised (Android Authority, Jun 2026)",
            logoRes = R.drawable.emu_x360_mobile,
            packageName = "emu.x360mobile.com",
            altPackageName = "emu.x360.mobile"
        ),
        EmulatorEntry(
            id = "xbased", name = "xbased", systems = "Xbox",
            githubRepo = "crazyriddler/xbased", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/crazyriddler/xbased/releases/latest",
            pcOnly = false,
            apkPattern = "xbased-*-android-arm64.apk",
            caveat = "No BIOS needed. Just your own game dumps (ISO/XISO/CHD/CCI).",
            description = "Original Xbox and Chihiro emulator. Android ARM64 builds are experimental.",
            packageName = "com.crazyriddler.xbased"
        ),
        EmulatorEntry(
            id = "xemu", name = "Xemu", systems = "Xbox · PC only",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://xemu.app/",
            pcOnly = true,
            logoRes = R.drawable.emu_xemu
        ),
        EmulatorEntry(
            id = "xendroid-plus", name = "Xendroid+", systems = "Xbox 360",
            githubRepo = "phforner0/Xendroid-Plus", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/phforner0/Xendroid-Plus/releases",
            pcOnly = false,
            logoRes = R.drawable.emu_xendroid_plus,
            packageName = "xendroid.compose.fork"
        ),
        EmulatorEntry(
            id = "yaba-sanshiro", name = "Yaba Sanshiro", systems = "Saturn",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://play.google.com/store/apps/details?id=org.devmiyax.yabasanshioro2",
            pcOnly = false,
            logoRes = R.drawable.emu_yaba_sanshiro,
            packageName = "org.devmiyax.yabasanshioro2",
            altPackageName = "org.devmiyax.yabasanshioro2.pro"
        ),
    )

    @Volatile
    private var resolved: List<EmulatorEntry> = bundled

    /** Visible live rows: remote/cached catalog when loaded, else [bundled]. */
    val entries: List<EmulatorEntry>
        get() = visibleCatalogEntries(resolved)

    fun installResolved(list: List<EmulatorEntry>) {
        resolved = if (list.isEmpty()) bundled else list
    }

    fun byId(id: String): EmulatorEntry? =
        entries.firstOrNull { it.id == id } ?: bundled.firstOrNull { it.id == id }
}

/**
 * The live state of one GitHub-backed emulator: the latest release's
 * tag and its picked APK asset. Stored as one JSON map in DataStore.
 * [error] means the last refresh failed for this entry — the tag/URL
 * are the last-known-good values (or blank if it was never fetched),
 * and [fetchedAt] is deliberately NOT advanced on failure, so the UI
 * can tell stale from fresh and the next refresh retries.
 */
@Serializable
data class EmulatorLiveState(
    val tag: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val fetchedAt: Long,
    val error: Boolean = false,
    /** ISO-8601 publish time of [tag] (GhRelease.published_at); "" = unknown (pre-0.6.0 cache). */
    val publishedAt: String = "",
    /**
     * GitHub release title (GhRelease.name). Xendroid+ tags are
     * build stamps (`XenDroid-v261-6e5400e6`); the SemVer lives
     * here (`Xendroid+ 0.5.6`). "" = unknown (older cache).
     */
    val releaseName: String = ""
)

/** Publish time of an emulator release as epoch ms; 0 = unknown. */
fun emulatorPublishedAtMs(state: EmulatorLiveState?): Long {
    val raw = state?.publishedAt?.takeIf { it.isNotBlank() } ?: return 0L
    return runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
}

/**
 * Compare two version strings numerically, component by
 * component ("v1.2" == "1.2.0", "1.9" < "1.10"). Returns null
 * when either side has no numeric components to compare —
 * callers fall back to date/alert evidence instead of claiming
 * an update from raw string inequality.
 */
fun compareVersions(a: String?, b: String?): Int? {
    fun parts(v: String?): List<Int>? {
        val cleaned = v?.trim()?.removePrefix("v")?.removePrefix("V") ?: return null
        val nums = cleaned.split('.', '-', '_').mapNotNull { seg ->
            seg.takeWhile { it.isDigit() }.toIntOrNull()
        }
        return nums.ifEmpty { null }
    }
    val pa = parts(a) ?: return null
    val pb = parts(b) ?: return null
    val n = maxOf(pa.size, pb.size)
    for (i in 0 until n) {
        val x = pa.getOrElse(i) { 0 }
        val y = pb.getOrElse(i) { 0 }
        if (x != y) return x.compareTo(y)
    }
    return 0
}

/** Installed emulator identity used by the Downloads update check. */
data class InstalledEmulatorVersion(
    val versionName: String?,
    val versionCode: Long,
    val lastUpdateTime: Long,
)

/**
 * True when [raw] is itself an app version (`v1.2.3`, `2128.0`,
 * `v12`, `0.5.6`) rather than a build stamp or commit hash.
 */
fun looksLikeAppVersion(raw: String?): Boolean {
    val cleaned = raw?.trim()?.removePrefix("v")?.removePrefix("V") ?: return false
    if (cleaned.isEmpty() || !cleaned.first().isDigit()) return false
    if (cleaned.all { it.isDigit() }) return true
    return cleaned.any { it == '.' }
}

private val DOTTED_VERSION = Regex("""(?:^|[^0-9A-Za-z])v?(\d+(?:\.\d+)+)""")
private val BUILD_STAMP_CODE = Regex("""(?i)(?:^|[^A-Za-z0-9])v(\d+)(?:-|$)""")

/** First dotted version inside [raw] (`Xendroid+ 0.5.6` -> `0.5.6`). */
fun dottedVersionIn(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    return DOTTED_VERSION.find(text)?.groupValues?.getOrNull(1)
}

/**
 * Latest version string comparable to an installed versionName.
 * Most GitHub tags already are the version. Xendroid+ tags are
 * build stamps (`XenDroid-v261-6e5400e6`); the SemVer lives in
 * the release title (`Xendroid+ 0.5.6`).
 */
fun latestComparableVersion(tag: String, releaseName: String = ""): String? {
    if (looksLikeAppVersion(tag)) return tag.trim()
    dottedVersionIn(releaseName)?.let { return it }
    dottedVersionIn(tag)?.let { return it }
    return null
}

/**
 * Build number encoded in a stamp tag (`XenDroid-v261-sha` -> 261).
 * Null when [tag] is already an app version.
 */
fun releaseBuildNumber(tag: String): Long? {
    if (looksLikeAppVersion(tag)) return null
    return BUILD_STAMP_CODE.find(tag.trim())?.groupValues?.getOrNull(1)?.toLongOrNull()
}

/**
 * Whether Downloads should mark an installed emulator as needing
 * an update. Version-name comparison is preferred; Xendroid+
 * falls back to the build number in its tag versus versionCode
 * so a freshly installed 0.5.6 (versionCode 261) is not left
 * stuck on UPDATE. Date and alert evidence are last resorts.
 */
fun emulatorHasUpdate(
    installed: InstalledEmulatorVersion,
    state: EmulatorLiveState,
    alertTag: String? = null,
): Boolean {
    if (state.error || state.tag.isBlank()) return false
    val latest = latestComparableVersion(state.tag, state.releaseName)
    if (looksLikeAppVersion(installed.versionName) && latest != null) {
        val cmp = compareVersions(installed.versionName, latest)
        if (cmp != null) return cmp < 0
    }
    val build = releaseBuildNumber(state.tag)
    if (build != null && installed.versionCode > 0L) {
        return installed.versionCode < build
    }
    val published = emulatorPublishedAtMs(state)
    if (published > 0L) return published > installed.lastUpdateTime
    return alertTag == state.tag
}

/**
 * One driver zip asset from drivers.json. [size] is nullable: the
 * site omits it on some assets (e.g. several stevenmxz v886.6 zips,
 * Dec 8, 2026 dump).
 */
@Serializable
data class DriverAsset(
    val name: String = "",
    val url: String = "",
    val size: Long? = null
)

/** One driver release (a tag + its zip assets) from drivers.json. */
@Serializable
data class DriverRelease(
    val tag: String = "",
    val name: String = "",
    val date: String = "",
    val url: String = "",
    val zips: List<DriverAsset> = emptyList()
)

/**
 * The newest live GitHub release of one driver stream, captured by
 * the direct-GitHub poll (UpdateAlerts). When its tag is unknown
 * to the drivers.json snapshot, the catalog is stale for that
 * stream and this release is what Downloads shows (see
 * [DownloadsHub.mergeLiveHeads]).
 */
@Serializable
data class LiveDriverRelease(
    val stream: String = "",
    val release: DriverRelease = DriverRelease()
)

/**
 * One driver from drivers.json. Fields the site also carries but
 * Rift does not need (socs, stars, pushed) are dropped by
 * ignoreUnknownKeys. [latest] is the site's recommended-build list
 * ([latest][0] is the recommended build); [releases] is the
 * back-catalogue, up to 10, newest first.
 */
@Serializable
data class DriverEntry(
    val id: String = "",
    val name: String = "",
    val repo: String = "",
    val maintainer: String = "",
    val type: String = "",
    val gens: List<String> = emptyList(),
    val gpus: List<String> = emptyList(),
    val apps: List<String> = emptyList(),
    val notes: String = "",
    val url: String = "",
    val latest: List<DriverRelease> = emptyList(),
    val releases: List<DriverRelease> = emptyList()
)

/** The whole drivers.json file: the site's check date + its drivers. */
@Serializable
data class DriversFile(
    val checked: String = "",
    val drivers: List<DriverEntry> = emptyList()
)

/**
 * What the drivers UI reads. [drivers] is null when nothing has ever
 * been fetched (or the cached copy is unparsable); [error] means the
 * last refresh failed and the list, if any, is stale — never present
 * it as fresh.
 */
data class DriversCache(
    val drivers: List<DriverEntry>?,
    val checked: String?,
    val fetchedAt: Long,
    val error: Boolean,
    /** Driver id -> live GitHub tags merged in ahead of the catalog snapshot (shown as "New on GitHub"). */
    val liveTags: Map<String, Set<String>> = emptyMap()
)

/**
 * The GPU filter chips. [gen] is the drivers.json generation key
 * this chip matches against ([DriverEntry.gens]); null means the chip
 * does not filter by generation (All / This device — the latter is
 * resolved to a real gen by [GpuDetect] at use time).
 */
enum class GpuChip(val key: String, val label: String, val gen: String?) {
    ALL("all", "All", null),
    THIS_DEVICE("this", "This device", null),
    ADRENO_830("830", "Adreno 830 · 8 Elite", "8xx"),
    ADRENO_750("750", "Adreno 750 · 8 Gen 3", "8xx"),
    ADRENO_740("740", "Adreno 740 · 8 Gen 2", "7xx"),
    MALI("mali", "Mali · G-series", "mali"),
}

/** The result of [GpuDetect.detect]: a display label + a gen key, or null gen when unknown (behaves as "All"). */
data class DetectedGpu(val label: String, val gen: String?)

/**
 * Best-effort GPU detection. Runs off the main thread; every step is
 * wrapped in runCatching with a safe fallback, so detection never
 * throws — worst case it returns DetectedGpu("Unknown", null), which
 * behaves as "All".
 *
 * Order: EGL renderer string first (via [DeviceInfo.gpuRenderer],
 * the same throwaway-pbuffer probe the About page already uses —
 * e.g. "Adreno (TM) 830" on the Odin 3), then [Build.SOC_MODEL]
 * fallbacks. 6xx and Xclipse have no chip in [GpuChip] and stay
 * under "All".
 */
object GpuDetect {
    suspend fun detect(): DetectedGpu = withContext(Dispatchers.IO) {
        runCatching { detectUncaught() }.getOrElse {
            Log.w(TAG, "GPU detection failed: ${it.message}")
            DetectedGpu("Unknown", null)
        }
    }

    private fun detectUncaught(): DetectedGpu {
        val renderer = DeviceInfo.gpuRenderer()?.trim().orEmpty()
        parseRenderer(renderer)?.let { return it }
        val soc = runCatching {
            if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null
        }.getOrNull()
        parseSoc(soc)?.let { return it }
        // Recognised neither way: keep whatever string we have as the
        // label and filter nothing (gen null = "All").
        val label = renderer.ifBlank { soc?.trim().orEmpty() }.ifBlank { "Unknown" }
        return DetectedGpu(label, null)
    }

    private val ADRENO_NUMBER = Regex("adreno[^0-9]*?(\\d{3})", RegexOption.IGNORE_CASE)

    private fun parseRenderer(renderer: String): DetectedGpu? {
        if (renderer.isBlank()) return null
        val lower = renderer.lowercase()
        return when {
            "adreno" in lower -> {
                val num = ADRENO_NUMBER.find(renderer)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
                val gen = when (num) {
                    in 810..850 -> "8xx"
                    in 710..750 -> "7xx"
                    in 600..699 -> "6xx"
                    else -> return null
                }
                DetectedGpu("Adreno $num", gen)
            }
            "mali" in lower -> DetectedGpu(renderer, "mali")
            "xclipse" in lower -> DetectedGpu(renderer, "xclipse")
            else -> null
        }
    }

    private fun parseSoc(soc: String?): DetectedGpu? {
        if (soc.isNullOrBlank()) return null
        val lower = soc.lowercase()
        return when {
            "snapdragon 8 elite" in lower -> DetectedGpu("Adreno 830", "8xx")
            "8 gen 3" in lower -> DetectedGpu("Adreno 750", "8xx")
            "8 gen 2" in lower || "8 gen 1" in lower -> DetectedGpu("Adreno 740", "7xx")
            "dimensity" in lower || "tensor" in lower -> DetectedGpu("Mali", "mali")
            "exynos" in lower -> DetectedGpu("Xclipse", "xclipse")
            else -> null
        }
    }
}

/**
 * One per-console driver recommendation: which driver, its
 * version-less base display name, and the exact source it
 * came from. Bug 15 (Dec 20): [shortName] never carries a
 * version — the displayed version is derived live from the
 * resolved release by [DownloadsHub.recommendedDisplayName],
 * so a label can never sit stale (T30) over a newer
 * download (T31v2).
 */
data class RecommendedDriver(
    val driverId: String,
    val shortName: String,
    val source: String
)

/**
 * The Downloads hub: live emulator versions, the drivers mirror,
 * GPU filtering, APK/driver downloads, and per-console recommended
 * drivers. Network code copies the proven pattern from [AppUpdate]:
 * HttpURLConnection, `User-Agent: Rift-Launcher`, 15s connect /
 * 30s read (60s read for downloads), no API key, unauthenticated.
 */
object DownloadsHub {
    /** A cached fetch younger than this is fresh; older is stale. */
    val STALE_MS: Long = 24L * 60L * 60L * 1000L

    private const val DRIVERS_URL = "https://overclockedhq.com/drivers.json"
    private const val EMULATOR_DIR = "emulators"

    // Concurrent downloads (DownloadManager) can hit the cache-miss
    // path for two emulators at once; serialize the states
    // read-modify-write so neither fetch clobbers the other's entry.
    private val emulatorStatesWriteMutex = Mutex()

    // ---- GitHub API models (shared with UpdateAlerts' poll since
    // 0.5.7: one fetch per repo feeds both the alert diff and the
    // Downloads live state) ----

    @Serializable
    internal data class GhAsset(
        val name: String = "",
        val browser_download_url: String = "",
        val size: Long = 0
    )

    @Serializable
    internal data class GhRelease(
        val tag_name: String = "",
        val name: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val published_at: String = "",
        val html_url: String = "",
        val assets: List<GhAsset> = emptyList()
    )

    // ---- Cached state (DataStore) ----

    private suspend fun readEmulatorStates(context: Context): Map<String, EmulatorLiveState> {
        val raw = context.downloadsDataStore.data.first()[EMULATOR_STATES_KEY] ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, EmulatorLiveState>>(raw) }.getOrElse {
            Log.w(TAG, "Could not decode cached emulator states: ${it.message}")
            emptyMap()
        }
    }

    private suspend fun writeEmulatorStates(context: Context, states: Map<String, EmulatorLiveState>) {
        context.downloadsDataStore.edit { prefs ->
            prefs[EMULATOR_STATES_KEY] = json.encodeToString(states)
        }
    }

    /**
     * Live emulator states from the cache. Empty until the first
     * successful [refreshAll]/[refreshIfStale] — the UI should call
     * [refreshIfStale] when the Downloads page opens. Entries whose
     * last refresh failed carry error=true (see [EmulatorLiveState]).
     */
    fun emulatorStates(context: Context): Flow<Map<String, EmulatorLiveState>> =
        context.downloadsDataStore.data.map { prefs ->
            val raw = prefs[EMULATOR_STATES_KEY] ?: return@map emptyMap()
            runCatching { json.decodeFromString<Map<String, EmulatorLiveState>>(raw) }.getOrElse {
                Log.w(TAG, "Could not decode cached emulator states: ${it.message}")
                emptyMap()
            }
        }

    /**
     * The cached drivers list. Null drivers means nothing has ever
     * been fetched successfully; [DriversCache.error] means the last
     * refresh failed and any list shown is stale.
     */
    fun drivers(context: Context): Flow<DriversCache> =
        context.downloadsDataStore.data.map { prefs ->
            val fetchedAt = prefs[DRIVERS_FETCHED_AT_KEY] ?: 0L
            val error = prefs[DRIVERS_ERROR_KEY] ?: false
            val raw = prefs[DRIVERS_JSON_KEY]
            if (raw.isNullOrBlank()) {
                DriversCache(drivers = null, checked = null, fetchedAt = fetchedAt, error = error)
            } else {
                runCatching { json.decodeFromString<DriversFile>(raw) }.fold(
                    onSuccess = { file ->
                        val live = runCatching {
                            json.decodeFromString<Map<String, List<LiveDriverRelease>>>(
                                prefs[LIVE_DRIVERS_KEY] ?: "{}"
                            )
                        }.getOrElse { emptyMap() }
                        val (merged, liveTags) = mergeLiveHeads(file.drivers, live)
                        DriversCache(
                            drivers = merged,
                            checked = file.checked.ifBlank { null },
                            fetchedAt = fetchedAt,
                            error = error,
                            liveTags = liveTags
                        )
                    },
                    onFailure = {
                        Log.w(TAG, "Could not decode cached drivers.json: ${it.message}")
                        DriversCache(drivers = null, checked = null, fetchedAt = fetchedAt, error = true)
                    }
                )
            }
        }

    /**
     * Folds live GitHub stream heads into the catalog snapshot.
     * drivers.json is a snapshot: when the direct-GitHub poll finds
     * a stream head whose tag the snapshot has never seen, the
     * snapshot is stale for that stream and the live release (with
     * its GitHub assets) is what Downloads shows. The catalog
     * remains the fallback whenever no live head qualifies
     * (offline, never polled, or a stream pattern the catalog
     * itself never exhibits — no guessing).
     *
     * Promotion is per stream, evidence-based:
     * - The head of the catalog's recommended stream (the stream
     *   of latest[0]) becomes the new latest + heads the versions
     *   list.
     * - Heads of other streams the catalog itself exhibits (e.g.
     *   StevenMXZ's Turnip line beside its Qualcomm recommended
     *   build, Vauzi's -exp builds) join the versions list only —
     *   they never shadow the recommended stream's latest.
     * - Heads of streams absent from the catalog are ignored.
     * - The EOL stream never surfaces.
     *
     * Returns the merged drivers plus, per driver, the live tags
     * merged in (for the "New on GitHub" label).
     */
    internal fun mergeLiveHeads(
        drivers: List<DriverEntry>,
        live: Map<String, List<LiveDriverRelease>>,
    ): Pair<List<DriverEntry>, Map<String, Set<String>>> {
        if (live.isEmpty()) return drivers to emptyMap()
        val liveTags = mutableMapOf<String, Set<String>>()
        val merged = drivers.map { driver ->
            val heads = live[driver.id].orEmpty().filter { it.stream != "eol" }
            if (heads.isEmpty()) return@map driver
            val catalogTags = (driver.latest + driver.releases).map { it.tag }.toSet()
            val catalogStreams = catalogTags.map { UpdateAlerts.streamKey(it) }.toSet()
            val recommendedStream = driver.latest.firstOrNull()?.let { UpdateAlerts.streamKey(it.tag) }
            val fresh = heads.filter { it.release.tag.isNotBlank() && it.release.tag !in catalogTags }
            val promoted = fresh.filter { it.stream == recommendedStream }
            val listed = fresh.filter { it.stream != recommendedStream && it.stream in catalogStreams }
            if (promoted.isEmpty() && listed.isEmpty()) return@map driver
            val newReleases = (promoted + listed)
                .sortedByDescending { it.release.date }
                .map { it.release }
            val mergedReleases = newReleases +
                driver.releases.filterNot { r -> newReleases.any { it.tag == r.tag } }
            val mergedLatest = if (promoted.isNotEmpty()) {
                promoted.map { it.release } +
                    driver.latest.filterNot { r -> promoted.any { it.release.tag == r.tag } }
            } else {
                driver.latest
            }
            liveTags[driver.id] = newReleases.map { it.tag }.toSet()
            driver.copy(latest = mergedLatest, releases = mergedReleases)
        }
        return merged to liveTags
    }

    /** The selected GPU filter chip key; default "this" (This device). Unknown stored keys fall back to "this". */
    fun gpuFilter(context: Context): Flow<String> =
        context.downloadsDataStore.data.map { prefs ->
            val key = prefs[GPU_FILTER_KEY] ?: GpuChip.THIS_DEVICE.key
            if (GpuChip.entries.any { it.key == key }) key else GpuChip.THIS_DEVICE.key
        }

    /** Persists the GPU filter chip key. Unknown keys are ignored, never stored. */
    suspend fun setGpuFilter(context: Context, key: String) {
        if (GpuChip.entries.none { it.key == key }) {
            Log.w(TAG, "Ignoring unknown GPU filter key: $key")
            return
        }
        context.downloadsDataStore.edit { prefs -> prefs[GPU_FILTER_KEY] = key }
    }

    // ---- Refresh ----

    /**
     * Refreshes emulator versions (one GitHub API call per
     * GitHub-backed repo) and drivers.json (one request), unless the
     * stored fetch is younger than [STALE_MS] — pass force=true for
     * the refresh button. Each source is gated on its own fetch clock,
     * so a fresh emulator cache does not block a stale drivers fetch
     * or vice versa. On any failure the cached state is kept, the
     * error flag is set, and the fetch clock is NOT advanced, so the
     * next refresh retries instead of sleeping 24h on a bad fetch.
     */
    suspend fun refreshAll(context: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        val prefs = context.downloadsDataStore.data.first()
        val now = System.currentTimeMillis()
        val emulatorsDue = force || now - (prefs[EMULATOR_FETCHED_AT_KEY] ?: 0L) >= STALE_MS
        val driversDue = force || now - (prefs[DRIVERS_FETCHED_AT_KEY] ?: 0L) >= STALE_MS
        val catalogDue = force || now - (prefs[EMULATOR_CATALOG_FETCHED_AT_KEY] ?: 0L) >= STALE_MS
        if (catalogDue) {
            runCatching { refreshEmulatorCatalog(context, now) }
                .onFailure { Log.w(TAG, "Emulator catalog refresh failed: ${it.message}") }
        } else {
            currentEmulatorCatalog(context)
        }
        runCatching {
            EmulatorLogos.sync(context, currentEmulatorCatalog(context), force = force)
        }.onFailure { Log.w(TAG, "Emulator logo refresh failed: ${it.message}") }
        if (emulatorsDue) {
            refreshForce = force
            runCatching { refreshEmulators(context, now) }
                .onFailure { Log.w(TAG, "Emulator refresh failed: ${it.message}") }
        }
        if (driversDue) {
            runCatching { refreshDrivers(context, now) }
                .onFailure { Log.w(TAG, "Driver refresh failed: ${it.message}") }
        }
    }

    /** [refreshAll] with force=false: a no-op while the cache is fresh. Call this when the Downloads page opens. */
    suspend fun refreshIfStale(context: Context) = refreshAll(context, force = false)

    /**
     * drivers.json only (0.5.7): the shared poll calls this when
     * the catalog has never landed — refreshAll would recurse
     * back into the poll through refreshEmulators.
     */
    internal suspend fun refreshDriversOnly(context: Context) = withContext(Dispatchers.IO) {
        runCatching { refreshDrivers(context, System.currentTimeMillis()) }
            .onFailure { Log.w(TAG, "Driver refresh failed: ${it.message}") }
    }

    private suspend fun refreshEmulators(context: Context, now: Long) {
        // 0.5.7: one shared poll (UpdateAlerts.pollAndApply) feeds
        // the alert diff, the live driver heads, AND these emulator
        // states — the old separate /releases/latest sweep cost 14
        // extra GitHub requests per Refresh on top of the poll's 35.
        // A forced Refresh (the button, the widget) is manual for
        // budget purposes; a stale-cache refresh is automatic.
        val forced = refreshForce
        UpdateAlerts.pollAndApply(context, force = forced, manual = forced)
    }

    /** Set by [refreshAll] so [refreshEmulators] knows a manual Refresh from a stale-cache one. */
    @Volatile
    private var refreshForce: Boolean = false

    /**
     * Applies one poll's emulator outcomes (0.5.7, called by
     * UpdateAlerts.pollAndApply): fresh states replace, failed
     * repos keep last-known-good flagged error, repos that
     * answered 304 keep their state verified-current. The fetch
     * clock advances only when nothing failed and every
     * direct-download entry has a usable state — a rate-limited
     * poll leaves states and clock untouched so the next refresh
     * retries after the reset.
     */
    internal suspend fun applyEmulatorOutcomes(
        context: Context,
        fresh: Map<String, EmulatorLiveState>,
        failed: Set<String>,
        answered: Set<String>,
        now: Long,
    ) {
        val directEntries = currentEmulatorCatalog(context).filter { it.hasDirectDownload }
        val previous = readEmulatorStates(context)
        val next = previous.toMutableMap()
        var allOk = failed.isEmpty()
        for (entry in directEntries) {
            val freshState = fresh[entry.id]
            when {
                freshState != null -> next[entry.id] = freshState
                entry.id in failed -> {
                    val old = previous[entry.id]
                    next[entry.id] = if (old != null) {
                        old.copy(error = true)
                    } else {
                        // Never fetched and the fetch failed: record
                        // the failure visibly (blank URL = no usable
                        // state) instead of leaving the entry absent.
                        EmulatorLiveState(
                            tag = "", apkUrl = "", apkName = "",
                            apkSize = 0L, fetchedAt = 0L, error = true
                        )
                    }
                }
                entry.id in answered -> {
                    // Answered 304 (unchanged): the stored state is
                    // verified current, so clear a stale error flag
                    // and refresh its clock. No usable stored state
                    // means never fetched.
                    val old = previous[entry.id]
                    if (old != null && old.apkUrl.isNotBlank()) {
                        next[entry.id] = old.copy(error = false, fetchedAt = now)
                    } else {
                        allOk = false
                        if (old == null) {
                            next[entry.id] = EmulatorLiveState(
                                tag = "", apkUrl = "", apkName = "",
                                apkSize = 0L, fetchedAt = 0L, error = true
                            )
                        }
                    }
                }
                else -> {
                    // Budget-blocked (GitHub rate limit): not a repo
                    // failure — leave the stored state exactly as it
                    // was and keep the fetch clock stale so the next
                    // refresh retries after the reset.
                    allOk = false
                }
            }
        }
        writeEmulatorStates(context, next)
        if (allOk) {
            context.downloadsDataStore.edit { prefs -> prefs[EMULATOR_FETCHED_AT_KEY] = now }
        } else {
            Log.w(TAG, "Emulator refresh incomplete; fetchedAt left stale so it retries")
        }
    }

    private suspend fun refreshDrivers(context: Context, now: Long) {
        val body = fetchDriversJson() ?: run {
            context.downloadsDataStore.edit { prefs -> prefs[DRIVERS_ERROR_KEY] = true }
            Log.w(TAG, "drivers.json fetch failed; keeping cached drivers")
            return
        }
        // Validate before overwriting the good cache: a truncated or
        // empty body must never replace a working drivers list.
        val parsed = runCatching { json.decodeFromString<DriversFile>(body) }.getOrNull()
        if (parsed == null || parsed.drivers.isEmpty()) {
            context.downloadsDataStore.edit { prefs -> prefs[DRIVERS_ERROR_KEY] = true }
            Log.w(TAG, "drivers.json fetch returned unparsable/empty data; keeping cached drivers")
            return
        }
        context.downloadsDataStore.edit { prefs ->
            prefs[DRIVERS_JSON_KEY] = body
            prefs[DRIVERS_FETCHED_AT_KEY] = now
            prefs[DRIVERS_ERROR_KEY] = false
        }
    }

    private suspend fun refreshEmulatorCatalog(context: Context, now: Long) {
        val cached = context.downloadsDataStore.data.first()[EMULATOR_CATALOG_JSON_KEY]
        val body = fetchSiteJson(EMULATOR_CATALOG_URL, "emulators-hub.json")
        val parsed = parseEmulatorCatalog(body)
        if (parsed == null) {
            context.downloadsDataStore.edit { prefs -> prefs[EMULATOR_CATALOG_ERROR_KEY] = true }
            val fallback = resolveEmulatorCatalog(null, cached, EmulatorCatalog.bundled)
            EmulatorCatalog.installResolved(fallback.entries)
            Log.w(TAG, "emulators-hub.json fetch failed or invalid; keeping ${fallback.source} catalog")
            runCatching { EmulatorLogos.sync(context, visibleCatalogEntries(fallback.entries), force = false) }
            return
        }
        context.downloadsDataStore.edit { prefs ->
            prefs[EMULATOR_CATALOG_JSON_KEY] = body!!
            prefs[EMULATOR_CATALOG_FETCHED_AT_KEY] = now
            prefs[EMULATOR_CATALOG_ERROR_KEY] = false
        }
        val entries = materializeCatalog(parsed.emulators, EmulatorCatalog.bundled)
        EmulatorCatalog.installResolved(entries)
        runCatching { EmulatorLogos.sync(context, visibleCatalogEntries(entries), force = true) }
            .onFailure { Log.w(TAG, "Emulator logo refresh failed: ${it.message}") }
    }

    // ---- Live fetching ----

    /**
     * Fetches one repo's latest release and picks its APK per the
     * entry's [ApkPick]. Returns null on any failure (non-200, 403
     * rate-limit, network error, or a release with no usable APK) —
     * callers keep the cached state and flag the error.
     */
    private suspend fun fetchEmulatorLive(context: Context, entry: EmulatorEntry, now: Long): EmulatorLiveState? {
        val repo = entry.githubRepo ?: entry.forgejoRepo ?: return null
        val url = entry.releasesApiUrl(latestOnly = true) ?: return null
        // 0.5.7: through the shared budget. This single-repo path
        // now serves only the on-demand download tap with no cached
        // state (a manual action); bulk refresh rides the shared
        // UpdateAlerts poll.
        return when (val result = GitHubBudget.get(context, url, manual = true)) {
            is GitHubBudget.GhResult.Ok -> {
                val release = if (entry.includePrerelease || entry.releasesApiUrl(latestOnly = true)?.contains("/releases?") == true) {
                    val list = runCatching { json.decodeFromString<List<GhRelease>>(result.body) }
                        .getOrElse {
                            Log.w(TAG, "Releases parse failed for $repo: ${it.message}")
                            return null
                        }
                    pickCatalogRelease(list, entry.includePrerelease) ?: return null
                } else {
                    runCatching { json.decodeFromString<GhRelease>(result.body) }
                        .getOrElse {
                            Log.w(TAG, "GitHub releases parse failed for $repo: ${it.message}")
                            return null
                        }
                }
                val apk = pickApkAsset(entry, release.assets) ?: run {
                    Log.w(TAG, "Latest ${entry.name} release ${release.tag_name} has no usable APK asset")
                    return null
                }
                EmulatorLiveState(
                    tag = release.tag_name,
                    apkUrl = apk.browser_download_url,
                    apkName = apk.name,
                    apkSize = apk.size,
                    fetchedAt = now,
                    error = false,
                    publishedAt = release.published_at,
                    releaseName = release.name
                )
            }
            else -> {
                Log.w(TAG, "GitHub releases check failed for $repo: $result")
                null
            }
        }
    }

    /** One request for the whole drivers file. Returns the raw text, or null on any failure. */
    private fun fetchDriversJson(): String? = fetchSiteJson(DRIVERS_URL, "drivers.json")

    /** One GET for a site JSON file (drivers.json, emulators-hub.json). */
    private fun fetchSiteJson(url: String, label: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "$label HTTP ${connection.responseCode}")
                return null
            }
            connection.inputStream.bufferedReader().use { it.readText() }.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "$label fetch failed: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    // ---- APK asset picking ----

    internal fun pickApkAsset(entry: EmulatorEntry, assets: List<GhAsset>): GhAsset? =
        pickApkAsset(entry.apkPick, assets, entry.apkPattern)

    internal fun pickApkAsset(pick: ApkPick, assets: List<GhAsset>, pattern: String? = null): GhAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
            .filter { asset ->
                val blocked = asset.name.lowercase().let { name ->
                    "ludashi" in name || "pubg" in name || "antutu" in name
                }
                !blocked && (pattern.isNullOrBlank() || apkPatternMatches(pattern, asset.name))
            }
        if (apks.isEmpty()) return null
        return when (pick) {
            ApkPick.SINGLE -> apks.first()
            ApkPick.VANILLA -> apks.firstOrNull { "vanilla" in it.name.lowercase() } ?: apks.first()
            ApkPick.PLAIN -> {
                // Never a benchmark-spoof or legacy-xr variant: if
                // only those exist, there is no direct download.
                apks.firstOrNull { asset ->
                    val name = asset.name.lowercase()
                    "antutu" !in name && "ludashi" !in name &&
                        "pubg" !in name && "legacy-xr" !in name
                }
            }
            ApkPick.SDK_PICK -> pickSdkAsset(apks)
            ApkPick.STANDARD -> apks.firstOrNull { "-standard" in it.name.lowercase() } ?: apks.first()
        }
    }

    /**
     * ARMSX2/ARMSX3 ship one APK per SDK (sdk30/sdk33/sdk35 plus a
     * legacy-armv8.1-sdk30 build). Pick the highest SDK that still
     * runs on this device; if none qualifies, the lowest-SDK one;
     * on an SDK tie prefer the non-legacy build. Assets with no
     * parseable SDK number fall back to the first APK.
     */
    private val SDK_IN_NAME = Regex("sdk(\\d+)", RegexOption.IGNORE_CASE)

    private fun pickSdkAsset(apks: List<GhAsset>): GhAsset? {
        val deviceSdk = Build.VERSION.SDK_INT
        val parsed = apks.mapNotNull { asset ->
            val sdk = SDK_IN_NAME.find(asset.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: return@mapNotNull null
            asset to sdk
        }
        if (parsed.isEmpty()) return apks.first()
        val isLegacy = { name: String -> "legacy" in name.lowercase() }
        val fits = parsed.filter { (_, sdk) -> sdk <= deviceSdk }
        return if (fits.isNotEmpty()) {
            fits.sortedWith(
                compareByDescending<Pair<GhAsset, Int>> { it.second }
                    .thenBy { isLegacy(it.first.name) }
            ).first().first
        } else {
            parsed.sortedWith(
                compareBy<Pair<GhAsset, Int>> { it.second }
                    .thenBy { isLegacy(it.first.name) }
            ).first().first
        }
    }

    // ---- Download + install ----

    private fun downloadToFile(
        url: String,
        file: File,
        expectedSize: Long = 0L,
        isActive: () -> Boolean = { true },
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            file.parentFile?.mkdirs()
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            val buffer = ByteArray(8192)
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output ->
                    while (true) {
                        // Per-download cancel (DownloadManager): stop
                        // between chunks; the caller deletes the
                        // partial staging file.
                        if (!isActive()) return false
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress?.invoke(downloaded, total)
                    }
                }
            }
            // 0.5.7: byte-count verification — a truncated download
            // must never reach the installer. The release asset's
            // size is authoritative when known; the response's own
            // Content-Length is the fallback check.
            val length = file.length()
            when {
                length <= 0 -> false
                expectedSize > 0 && length != expectedSize -> {
                    Log.w(TAG, "Emulator APK truncated: $length of $expectedSize bytes")
                    false
                }
                total > 0 && downloaded != total -> {
                    Log.w(TAG, "Emulator APK truncated: $downloaded of $total bytes")
                    false
                }
                else -> true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Emulator APK download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Downloads the entry's APK into Rift Launcher/Emulators as
     * <id>-<tag>.apk (0.5.0; was cacheDir/emulators). Staging file
     * first, then moved into the folder. Uses the cached live state
     * when one exists; fetches the latest release live only when there
     * is no cached state. An already-downloaded file is reused when
     * its size matches the known APK size. Returns the stored location
     * (content URI or path), or null on failure.
     */
    suspend fun downloadEmulatorApk(
        context: Context,
        entry: EmulatorEntry,
        onProgress: ((Long, Long) -> Unit)? = null
    ): String? = withContext(Dispatchers.IO) {
        if (!entry.hasDirectDownload) return@withContext null
        var state = readEmulatorStates(context)[entry.id]?.takeIf { it.apkUrl.isNotBlank() }
        if (state == null) {
            val now = System.currentTimeMillis()
            val fresh = fetchEmulatorLive(context, entry, now) ?: return@withContext null
            runCatching {
                emulatorStatesWriteMutex.withLock {
                    writeEmulatorStates(context, readEmulatorStates(context).toMutableMap().also { it[entry.id] = fresh })
                }
            }
            state = fresh
        }
        val safeTag = state.tag.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
        val name = "${entry.id}-$safeTag.apk"
        RiftStorage.find(context, RiftStorage.Folder.EMULATORS, name)?.let { existing ->
            if (state.apkSize > 0 && RiftStorage.size(context, existing) == state.apkSize) return@withContext existing
        }
        // Pre-0.5.0 copies in cacheDir/emulators are dropped (re-downloadable).
        runCatching { File(context.cacheDir, EMULATOR_DIR).deleteRecursively() }
        val staged = RiftStorage.stagingFile(context, name)
        val job = currentCoroutineContext()[Job]
        val ok = try {
            downloadToFile(state.apkUrl, staged, state.apkSize, isActive = { job?.isActive != false }, onProgress = onProgress)
        } catch (e: CancellationException) {
            runCatching { staged.delete() }
            throw e
        }
        if (!ok) {
            runCatching { staged.delete() }
            return@withContext null
        }
        val committed = RiftStorage.commit(context, RiftStorage.Folder.EMULATORS, name, staged)
        if (committed != null) {
            // Blade-first completion (Chris, Dec 16): the Blade
            // is the install prompt. A opens the system installer
            // for this APK; nothing auto-opens it, and the DONE
            // task keeps "Install" one tap away in Downloads if
            // the Blade is ignored.
            RiftToastBus.enqueue(
                kind = RiftToastKind.DOWNLOAD,
                kicker = "DOWNLOAD COMPLETE",
                title = entry.name,
                body = "Version ${state.tag} — Press A to install",
                target = RiftToastTarget.InstallApk(DownloadManager.emulatorTaskId(entry.id), committed),
                dedupeKey = "download:emu:${entry.id}:${state.tag}",
            )
        }
        committed
    }

    /**
     * Opens the system installer for a downloaded APK (a stored
     * location: content URI in the Rift Launcher folder, or a private
     * path). Android still makes the user confirm the install.
     */
    fun installApk(context: Context, location: String): AppUpdate.InstallResult =
        AppUpdate.installLocation(context, location)

    /**
     * Downloads a driver asset into Rift Launcher/Drivers (0.5.0; was
     * Download/Rift via MediaStore). The URL always comes from
     * drivers.json, the maintainer's own release asset; drivers are
     * NEVER rehosted. Staging file first, then moved into the folder.
     * Returns true only when bytes were actually written.
     */
    suspend fun downloadDriverAsset(
        context: Context,
        asset: DriverAsset,
        onProgress: ((Long, Long) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (asset.url.isBlank()) return@withContext false
        val fileName = asset.name.ifBlank { "driver.zip" }
        val staged = RiftStorage.stagingFile(context, fileName)
        val job = currentCoroutineContext()[Job]
        val ok = try {
            RiftDownload.toFile(asset.url, staged, isActive = { job?.isActive != false }) { done, total ->
                onProgress?.invoke(done, if (total > 0) total else asset.size?.takeIf { it > 0 } ?: -1L)
            }
        } catch (e: CancellationException) {
            runCatching { staged.delete() }
            throw e
        }
        if (!ok) {
            Log.w(TAG, "Driver asset download failed for $fileName")
            staged.delete()
            return@withContext false
        }
        val (saved, fellBack) = DriverFolders.commitDownload(context, staged, fileName)
        val committed = saved != null
        if (committed) {
            // Bug 14 lifecycle (debug only): the completion
            // moment. The Blade notice below fires here, at
            // commit; the console rail's Android toast is
            // gated to this same run by DownloadManager's
            // completion gate and must never replay on entry.
            if (com.overclocked.launcher.BuildConfig.DEBUG) {
                Log.d("RiftDl", "driver committed: $fileName (Blade notice enqueued)")
            }
            RiftToastBus.enqueue(
                kind = RiftToastKind.DOWNLOAD,
                kicker = "DOWNLOAD COMPLETE",
                title = fileName,
                body = if (fellBack) "Could not save to the linked folder. Saved to the default driver folder. Import it in your emulator's driver manager"
                else "Saved. Import it in your emulator's driver manager",
                target = RiftToastTarget.Downloads,
                dedupeKey = "download:drv:$fileName",
            )
        }
        committed
    }

    /**
     * B68: true when a driver zip with this file name already sits
     * in Downloads/Rift — i.e. this exact asset was downloaded by
     * [downloadDriverAsset] before. Scoped to the Rift folder so a
     * same-named file the user grabbed elsewhere doesn't count.
     * The recommended-driver chips use it for the green checkmark
     * (same pattern as the B67 emulator installed checkmarks).
     */
    fun isDriverAssetDownloaded(context: Context, assetName: String): Boolean {
        if (assetName.isBlank()) return false
        // 0.5.0: Rift Launcher/Drivers; pre-0.5.0 downloads in Download/Rift still count.
        if (RiftStorage.exists(context, RiftStorage.Folder.DRIVERS, assetName)) return true
        if (DriverFolders.downloadedInLinked(context, assetName)) return true
        return runCatching {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                arrayOf(assetName, "%Rift%"),
                null
            )?.use { it.count > 0 } ?: false
        }.getOrNull() ?: false
    }

    // ---- Per-console recommended drivers ----

    /**
     * The 1–2 recommended drivers for a console, each with the exact
     * source the pick came from. Researched Dec 8, 2026 — only
     * systems with a real recommendation are listed; every other
     * [GameSystem] returns emptyList(). Never invent a pick where
     * none was found (PS2, PS1, N64, GBA/GB/DS, Saturn, Dreamcast,
     * PS3, Wii U, Xbox, and the rest have none).
     */
    fun recommendedDrivers(system: GameSystem): List<RecommendedDriver> = when (system) {
        GameSystem.SWITCH -> listOf(
            RecommendedDriver(
                driverId = "balemuni",
                shortName = "Apex",
                source = "Chris's Dec 8 seed + drivers.json: Apex + Mister Purple both listed under Eden in apps"
            ),
            RecommendedDriver(
                driverId = "purple",
                shortName = "Mister Purple",
                source = "Chris's Dec 8 seed + drivers.json: Apex + Mister Purple both listed under Eden in apps"
            ),
        )
        GameSystem.XBOX360 -> listOf(
            RecommendedDriver(
                driverId = "whitebelyash",
                shortName = "Mainline Turnip",
                source = "Turnip guide overclockedhq.com/guides/gpu-drivers-turnip — whitebelyash Mainline Turnip as the 8xx option; Chris's Dec 8 seed"
            ),
        )
        GameSystem.N3DS -> listOf(
            RecommendedDriver(
                driverId = "purple",
                shortName = "Mister Purple",
                source = "purple-turnip site note — 3DS reports on Thor Max (8 Gen 2), Retroid Pocket 6 and Odin 3; drivers.json Azahar apps: stevenmxz, k11mch1, purple"
            ),
            RecommendedDriver(
                driverId = "stevenmxz",
                shortName = "Turnip Gen8",
                source = "purple-turnip site note — 3DS reports on Thor Max (8 Gen 2), Retroid Pocket 6 and Odin 3; drivers.json Azahar apps: stevenmxz, k11mch1, purple"
            ),
        )
        GameSystem.PSVITA -> listOf(
            RecommendedDriver(
                driverId = "purple",
                shortName = "Mister Purple",
                source = "purple-turnip site note — Vita; drivers.json Vita3K apps: stevenmxz, k11mch1, purple"
            ),
            RecommendedDriver(
                driverId = "stevenmxz",
                shortName = "Turnip Gen8",
                source = "purple-turnip site note — Vita; drivers.json Vita3K apps: stevenmxz, k11mch1, purple"
            ),
        )
        GameSystem.PSP -> listOf(
            RecommendedDriver(
                driverId = "k11mch1",
                shortName = "AdrenoToolsDrivers",
                source = "drivers.json PPSSPP apps: only k11mch1"
            ),
        )
        GameSystem.GAMECUBE -> listOf(
            RecommendedDriver(
                driverId = "stevenmxz",
                shortName = "Turnip Gen8",
                source = "drivers.json Dolphin apps: stevenmxz, k11mch1"
            ),
            RecommendedDriver(
                driverId = "k11mch1",
                shortName = "AdrenoToolsDrivers",
                source = "drivers.json Dolphin apps: stevenmxz, k11mch1"
            ),
        )
        GameSystem.WII -> listOf(
            RecommendedDriver(
                driverId = "stevenmxz",
                shortName = "Turnip Gen8",
                source = "drivers.json Dolphin apps: stevenmxz, k11mch1"
            ),
            RecommendedDriver(
                driverId = "k11mch1",
                shortName = "AdrenoToolsDrivers",
                source = "drivers.json Dolphin apps: stevenmxz, k11mch1"
            ),
        )
        GameSystem.PC -> listOf(
            RecommendedDriver(
                driverId = "dd-turnip",
                shortName = "DD-Turnip",
                source = "drivers.json DroidDeck apps: only dd-turnip; site DroidDeck driver-install guide"
            ),
        )
        else -> emptyList()
    }

    /**
     * Resolves a recommended driver to the concrete (release, asset)
     * to download. The release is picked first, then the variant
     * asset within it. Per-driver rules, all grounded in the Dec 8,
     * 2026 drivers.json dump:
     * - balemuni (Apex): latest release (tag V2); 7xx prefers the
     *   SD8Gen2 asset, otherwise prefer UNIVERSAL, else first.
     * - purple: latest release; its single asset.
     * - whitebelyash: the newest tu_vNN release (Bug 15: the
     *   Dec 8 tu_v32 pin is gone — the download tracks the
     *   live Mainline line), fallback tu_v32, tu_v31, else the
     *   newest release named "Mainline…"; asset prefers the
     *   baseline (no "-sync").
     * - stevenmxz (Turnip Gen8): first release whose name starts
     *   with "Turnip" — this skips the Qualcomm-driver releases and
     *   lands on v40 "Turnip v27.0.0-R3" (Nov 23, 2026); asset
     *   prefers a Gen8 build, skipping -Oneui/-Patched variants
     *   unless nothing else exists.
     * - k11mch1: first release whose name contains "Turnip" — the
     *   Dec 8 dump names that release "v26.0.0 - Revision 8 + super
     *   beta 8xx support" (tag v26.0.0-rc08) with no "Turnip" in the
     *   name, so the match also accepts a Turnip zip asset name,
     *   which is what lands on it; asset prefers a8xx on 8xx GPUs,
     *   else the plain baseline (no _Gmem/_Sysmem suffix).
     * - dd-turnip: latest release; asset prefers the "-Emu-"
     *   (emulator-import) package, else first.
     * - Any other driver: latest release, first asset.
     * Returns null when the driver has no releases or no assets.
     */
    fun resolveRecommendedAsset(driver: DriverEntry, gpuGen: String?): Pair<DriverRelease, DriverAsset>? {
        val releases = driver.releases.ifEmpty { driver.latest }
        if (releases.isEmpty()) return null
        val release: DriverRelease = when (driver.id) {
            "whitebelyash" -> releases
                .mapNotNull { r -> TU_VERSION.find(r.tag)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { r to it } }
                .maxByOrNull { it.second }?.first
                ?: releases.firstOrNull { it.tag == "tu_v32" }
                ?: releases.firstOrNull { it.tag == "tu_v31" }
                ?: releases.firstOrNull { it.name.startsWith("Mainline", ignoreCase = true) }
                ?: releases.first()
            "stevenmxz" -> releases.firstOrNull { it.name.startsWith("Turnip", ignoreCase = true) }
                ?: releases.first()
            "k11mch1" -> releases.firstOrNull { release ->
                release.name.contains("Turnip", ignoreCase = true) ||
                    release.zips.any { it.name.contains("turnip", ignoreCase = true) }
            } ?: releases.first()
            else -> releases.first()
        }
        val asset = pickDriverAsset(driver.id, release, gpuGen) ?: return null
        return release to asset
    }

    /** whitebelyash Mainline tags: tu_v32, tu_v33, … */
    private val TU_VERSION = Regex("""tu_v(\d+)""", RegexOption.IGNORE_CASE)

    /** A tag that is itself a version: v41, V2, v26.0.0-rc08, v1.2. */
    private val VERSION_TAG = Regex("""v\d+(\.\d+)*([-.][A-Za-z0-9.]+)?""", RegexOption.IGNORE_CASE)

    /**
     * Bug 15 (Dec 20): the recommended-driver label shown in
     * the console rail, derived from the same live-merged
     * catalog the download resolves against — base name plus
     * the resolved release's version token ("Mister Purple
     * T31v2"). When no driver/resolution/token exists (never
     * fetched, offline, unparseable tag) the label falls
     * back to the version-less catalog base name; a version
     * is never invented.
     */
    fun recommendedDisplayName(rec: RecommendedDriver, driver: DriverEntry?, gpuGen: String?): String {
        val resolved = driver?.let { resolveRecommendedAsset(it, gpuGen) } ?: return rec.shortName
        val token = driverVersionToken(rec.driverId, resolved.first, resolved.second)
            ?: return rec.shortName
        return "${rec.shortName} $token"
    }

    /**
     * The version token of a resolved (release, asset), in
     * the form each driver's own tags use. Pure: tag first,
     * then release name, then asset name. Null when nothing
     * parseable exists — the caller shows the base name.
     */
    internal fun driverVersionToken(driverId: String, release: DriverRelease, asset: DriverAsset): String? {
        val haystacks = listOf(release.tag, release.name, asset.name)
        fun firstMatch(regex: Regex): String? =
            haystacks.firstNotNullOfOrNull { regex.find(it)?.groupValues?.getOrNull(1) }
        return when (driverId) {
            // vturnip_mrpurple_T31v2-toasted.adpkg -> T31v2
            "purple" -> firstMatch(Regex("""mrpurple[_-](T\d+[A-Za-z0-9]*)""", RegexOption.IGNORE_CASE))
            // tu_v33 -> v33; "Mainline Turnip v33" -> v33
            "whitebelyash" -> firstMatch(TU_VERSION)?.let { "v$it" }
                ?: firstMatch(Regex("""turnip\s*(v\d+)""", RegexOption.IGNORE_CASE))
            // "Turnip v27.0.0-R4" -> v27.0.0-R4; bare tag v41 -> v41
            "stevenmxz" -> firstMatch(Regex("""turnip\s*(v\d+(?:\.\d+)*(?:-R\d+)?)""", RegexOption.IGNORE_CASE))
                ?: release.tag.takeIf { VERSION_TAG.matches(it) }
            // Tag v26.0.0-rc08 is the version; the name's
            // leading v26.0.0 is the fallback.
            "k11mch1" -> release.tag.takeIf { VERSION_TAG.matches(it) }
                ?: firstMatch(Regex("""^(v\d+(?:\.\d+)*)""", RegexOption.IGNORE_CASE))
            // balemuni (Apex V2), dd-turnip, any future pick:
            // the tag when it is a version, else a vNN token
            // from the name/asset.
            else -> release.tag.takeIf { VERSION_TAG.matches(it) && it.length <= 16 }
                ?: firstMatch(Regex("""\b(v\d+(?:\.\d+)*)\b""", RegexOption.IGNORE_CASE))
        }
    }

    private fun pickDriverAsset(driverId: String, release: DriverRelease, gpuGen: String?): DriverAsset? {
        val zips = release.zips
        if (zips.isEmpty()) return null
        fun contains(name: String, needle: String): Boolean = needle in name.lowercase()
        return when (driverId) {
            "balemuni" -> if (gpuGen == "7xx") {
                zips.firstOrNull { contains(it.name, "sd8gen2") }
                    ?: zips.firstOrNull { contains(it.name, "universal") }
                    ?: zips.first()
            } else {
                zips.firstOrNull { contains(it.name, "universal") } ?: zips.first()
            }
            "whitebelyash" -> zips.firstOrNull { !contains(it.name, "-sync") } ?: zips.first()
            "stevenmxz" -> zips.firstOrNull {
                contains(it.name, "gen8") &&
                    !contains(it.name, "-oneui") && !contains(it.name, "-patched")
            }
                ?: zips.firstOrNull { contains(it.name, "gen8") }
                ?: zips.firstOrNull {
                    !contains(it.name, "-oneui") && !contains(it.name, "-patched")
                }
                ?: zips.first()
            "k11mch1" -> {
                val baseline = zips.firstOrNull {
                    !contains(it.name, "_gmem") && !contains(it.name, "_sysmem")
                }
                if (gpuGen == "8xx") {
                    zips.firstOrNull { contains(it.name, "a8xx") } ?: baseline ?: zips.first()
                } else {
                    baseline ?: zips.first()
                }
            }
            "dd-turnip" -> zips.firstOrNull { contains(it.name, "-emu-") } ?: zips.first()
            else -> zips.first()
        }
    }

    // ---- Filtering ----

    /** Finds a driver by id in a fetched list, or null. */
    fun driverById(drivers: List<DriverEntry>, id: String): DriverEntry? =
        drivers.firstOrNull { it.id == id }

    /**
     * Whether a driver applies to a GPU generation. Null gen matches
     * everything (unknown GPU = "All"). Otherwise the driver's
     * [DriverEntry.gens] list decides first; as a secondary check,
     * the driver's [DriverEntry.gpus] list is matched on the family
     * prefix (e.g. gen 7xx matches "Adreno 740" and "Adreno 730" —
     * the same 7xx driver set).
     */
    fun driverMatchesGpu(driver: DriverEntry, gen: String?): Boolean {
        if (gen == null) return true
        if (gen in driver.gens) return true
        val prefix = familyPrefix(gen) ?: return false
        return driver.gpus.any { prefix in it.lowercase() }
    }

    private fun familyPrefix(gen: String): String? = when (gen) {
        "8xx" -> "adreno 8"
        "7xx" -> "adreno 7"
        "6xx" -> "adreno 6"
        "mali" -> "mali"
        "xclipse" -> "xclipse"
        else -> null
    }

    /**
     * Whether an emulator stays visible under a GPU filter. Null gen
     * shows everything. Otherwise only [EmulatorEntry.pcOnly] rows
     * are hidden — no Android build exists for them, so they fit no
     * mobile GPU. No honest GPU-based emulator distinction exists
     * beyond that, so everything else stays visible.
     */
    fun emulatorVisibleForGpu(entry: EmulatorEntry, gen: String?): Boolean {
        if (gen == null) return true
        return !entry.pcOnly
    }

    /**
     * Live emulator rows from the cached catalog JSON, falling back
     * to the bundled list. Hidden remote rows are omitted.
     */
    fun emulatorCatalog(context: Context): Flow<List<EmulatorEntry>> =
        context.downloadsDataStore.data.map { prefs ->
            val resolved = resolveEmulatorCatalog(
                remoteRaw = null,
                cachedRaw = prefs[EMULATOR_CATALOG_JSON_KEY],
                bundled = EmulatorCatalog.bundled,
            )
            EmulatorCatalog.installResolved(resolved.entries)
            visibleCatalogEntries(resolved.entries)
        }

    suspend fun currentEmulatorCatalog(context: Context): List<EmulatorEntry> {
        val prefs = context.downloadsDataStore.data.first()
        val resolved = resolveEmulatorCatalog(
            remoteRaw = null,
            cachedRaw = prefs[EMULATOR_CATALOG_JSON_KEY],
            bundled = EmulatorCatalog.bundled,
        )
        EmulatorCatalog.installResolved(resolved.entries)
        return visibleCatalogEntries(resolved.entries)
    }
}
