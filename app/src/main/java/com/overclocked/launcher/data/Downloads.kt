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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/*
 * Downloads hub (B64-B68): emulators and GPU drivers, side by side.
 *
 * Emulators: 28 rows, official sources only. Rows with a GitHub repo
 * download their APK straight from the latest GitHub release (the system
 * installer opens when it finishes); the rest open the Play Store or the
 * official site.
 *
 * Drivers: the curated list comes from overclockedhq.com/drivers.json
 * (about ten versions back per driver, with each version's zips). If the
 * site can't be reached and nothing is cached yet, Rift falls back to the
 * GitHub Releases API for the recommended drivers' repos. Driver zips
 * download to Downloads/Rift; the user imports them in the emulator.
 */

private const val TAG = "DownloadsHub"

private val Context.downloadsDataStore: DataStore<Preferences> by preferencesDataStore(name = "downloads")
private val EMULATOR_STATES_KEY = stringPreferencesKey("emulator_states_json")
private val EMULATOR_FETCHED_AT_KEY = longPreferencesKey("emulator_fetched_at")
private val DRIVERS_JSON_KEY = stringPreferencesKey("drivers_json")
private val DRIVERS_FETCHED_AT_KEY = longPreferencesKey("drivers_fetched_at")
private val DRIVERS_ERROR_KEY = booleanPreferencesKey("drivers_error")
private val GPU_FILTER_KEY = stringPreferencesKey("gpu_filter")

private val downloadsJson = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }

/** How the right APK is picked from a GitHub release's assets. */
enum class ApkPick {
    /** The first APK. */
    SINGLE,
    /** The APK built for the highest SDK level this device supports. */
    SDK_PICK,
    /** Prefer the "vanilla" build, else the first. */
    VANILLA,
    /** The first APK that is not a benchmark/vendor flavour. */
    PLAIN,
}

data class EmulatorEntry(
    val id: String,
    val name: String,
    val systems: String,
    val githubRepo: String?,
    val apkPick: ApkPick,
    val fallbackUrl: String,
    val pcOnly: Boolean,
    val note: String? = null,
    val logoRes: Int?,
    val packageName: String? = null,
    val altPackageName: String? = null,
) {
    /** True when the row's own link is a Play Store page. */
    val isPlayStore: Boolean get() = fallbackUrl.contains("play.google.com")
}

/** Latest GitHub release state of an emulator (cached in DataStore). */
@Serializable
data class EmulatorLiveState(
    val tag: String = "",
    val apkUrl: String = "",
    val apkName: String = "",
    val apkSize: Long = 0,
    val fetchedAt: Long = 0,
    val error: Boolean = false,
)

@Serializable
data class DriverAsset(val name: String = "", val url: String = "", val size: Long? = null)

@Serializable
data class DriverRelease(
    val tag: String = "",
    val name: String = "",
    val date: String = "",
    val url: String = "",
    val zips: List<DriverAsset> = emptyList(),
)

@Serializable
data class DriverEntry(
    val id: String = "",
    val name: String = "",
    val repo: String? = null,
    val maintainer: String? = null,
    val type: String? = null,
    val gens: List<String> = emptyList(),
    val gpus: List<String> = emptyList(),
    val apps: List<String> = emptyList(),
    val notes: String? = null,
    val url: String? = null,
    val latest: List<DriverRelease> = emptyList(),
    val releases: List<DriverRelease> = emptyList(),
) {
    /** Version history, newest first (falls back to the latest list). */
    val versions: List<DriverRelease> get() = releases.ifEmpty { latest }
}

@Serializable
data class DriversFile(val checked: String? = null, val drivers: List<DriverEntry> = emptyList())

/** The cached driver list plus where it came from. */
data class DriversCache(
    /** Null until a list has been fetched once (Settings shows "loading" / the error). */
    val drivers: List<DriverEntry>?,
    val checked: String?,
    val fetchedAt: Long,
    val error: Boolean,
) {
    /** True when the list came from the GitHub fallback, not the site. */
    val fromGitHub: Boolean get() = checked == "github"
}

/** A per-console driver pick (one or two per console; never invented). */
data class RecommendedDriver(
    val driverId: String,
    val shortName: String,
    /** Where the pick comes from (research note, not shown in the UI). */
    val source: String,
    val preferredTag: String? = null,
)

/** GPU filter chips for the driver list. */
enum class GpuChip(val key: String, val label: String, val gen: String?) {
    ALL("all", "All", null),
    THIS_DEVICE("this", "This device", null),
    ADRENO_830("830", "Adreno 830 · 8 Elite", "8xx"),
    ADRENO_750("750", "Adreno 750 · 8 Gen 3", "8xx"),
    ADRENO_740("740", "Adreno 740 · 8 Gen 2", "7xx"),
    MALI("mali", "Mali · G-series", "mali");

    companion object {
        fun fromKey(key: String?): GpuChip = entries.firstOrNull { it.key == key } ?: THIS_DEVICE
    }
}

/** What GPU this device has: a display label and its driver family ("8xx", "7xx", "6xx", "mali", "xclipse"). */
data class DetectedGpu(val label: String, val gen: String?)

object GpuDetect {
    private val ADRENO_NUMBER = Regex("adreno[^0-9]*?(\\d{3})", RegexOption.IGNORE_CASE)

    suspend fun detect(): DetectedGpu = withContext(Dispatchers.IO) {
        runCatching { detectUncaught() }.getOrElse {
            Log.w(TAG, "GPU detection failed: ${it.message}")
            DetectedGpu("Unknown", null)
        }
    }

    private fun detectUncaught(): DetectedGpu {
        val renderer = DeviceInfo.gpuRenderer()?.trim().orEmpty()
        parseRenderer(renderer)?.let { return it }
        val soc = runCatching { Build.SOC_MODEL }.getOrNull()
        parseSoc(soc)?.let { return it }
        val label = renderer.ifBlank { soc?.trim().orEmpty() }.ifBlank { "Unknown" }
        return DetectedGpu(label, null)
    }

    internal fun parseRenderer(renderer: String): DetectedGpu? {
        if (renderer.isBlank()) return null
        val lower = renderer.lowercase(Locale.ROOT)
        if (!lower.contains("adreno")) {
            if (lower.contains("mali")) return DetectedGpu(renderer, "mali")
            if (lower.contains("xclipse")) return DetectedGpu(renderer, "xclipse")
            return null
        }
        val num = ADRENO_NUMBER.find(renderer)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
        val gen = when (num) {
            in 810..850 -> "8xx"
            in 710..750 -> "7xx"
            in 600..699 -> "6xx"
            else -> return null
        }
        return DetectedGpu("Adreno $num", gen)
    }

    internal fun parseSoc(soc: String?): DetectedGpu? {
        if (soc.isNullOrBlank()) return null
        val lower = soc.lowercase(Locale.ROOT)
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

/** The 28 emulator rows, alphabetical, official sources only. */
object EmulatorCatalog {
    val entries: List<EmulatorEntry> = listOf(
        EmulatorEntry("armsx2", "ARMSX2", "PS2", "ARMSX2/ARMSX2", ApkPick.SDK_PICK, "https://play.google.com/store/apps/details?id=come.nanodata.armsx2", false, logoRes = R.drawable.emu_armsx2, packageName = "com.armsx2", altPackageName = "come.nanodata.armsx2"),
        EmulatorEntry("armsx3", "ARMSX3", "PS3", "ARMSX2/ARMSX3", ApkPick.SDK_PICK, "https://github.com/ARMSX2/ARMSX3/releases", false, logoRes = R.drawable.emu_armsx3, packageName = "com.armsx3", altPackageName = "com.armsx3.play"),
        EmulatorEntry("azahar", "Azahar", "Nintendo 3DS", "azahar-emu/azahar", ApkPick.VANILLA, "https://github.com/azahar-emu/azahar/releases", false, logoRes = R.drawable.emu_azahar, packageName = "org.azahar_emu.azahar"),
        EmulatorEntry("cemu", "Cemu", "Wii U · PC only", null, ApkPick.SINGLE, "https://cemu.info/", true, logoRes = R.drawable.emu_cemu),
        EmulatorEntry("dolphin", "Dolphin", "GameCube & Wii", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=org.dolphinemu.dolphinemu", false, logoRes = R.drawable.emu_dolphin, packageName = "org.dolphinemu.dolphinemu"),
        EmulatorEntry("droiddeck", "DroidDeck", "Steam / PC", "Droid-Deck/DroidDeck", ApkPick.PLAIN, "https://github.com/Droid-Deck/DroidDeck/releases", false, logoRes = R.drawable.emu_droiddeck, packageName = "com.droiddeck.launcher"),
        EmulatorEntry("duckstation", "DuckStation", "PS1", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.github.stenzek.duckstation", false, logoRes = R.drawable.emu_duckstation, packageName = "com.github.stenzek.duckstation"),
        EmulatorEntry("eden", "Eden", "Switch", null, ApkPick.SINGLE, "https://eden-emu.dev/", false, logoRes = R.drawable.emu_eden, packageName = "dev.eden.eden_emulator"),
        EmulatorEntry("flycast", "Flycast", "Dreamcast", "flyinghead/flycast", ApkPick.SINGLE, "https://github.com/flyinghead/flycast/releases", false, logoRes = R.drawable.emu_flycast, packageName = "com.flycast.emulator"),
        EmulatorEntry("gamehub", "GameHub", "Steam / PC", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.xiaoji.egggame", false, logoRes = R.drawable.emu_gamehub, packageName = "com.xiaoji.egggame"),
        EmulatorEntry("gamenative", "GameNative", "Steam / PC", "utkarshdalal/GameNative", ApkPick.PLAIN, "https://github.com/utkarshdalal/GameNative/releases", false, logoRes = R.drawable.emu_gamenative, packageName = PcFrontEnds.GAMENATIVE),
        EmulatorEntry("mame", "MAME", "Arcade & Neo Geo · PC only", null, ApkPick.SINGLE, "https://www.mamedev.org/", true, logoRes = R.drawable.emu_mame),
        EmulatorEntry("mame4droid", "MAME4droid", "Arcade", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.seleuco.mame4droid", false, logoRes = R.drawable.emu_mame4droid, packageName = "com.seleuco.mame4droid"),
        EmulatorEntry("md-emu", "MD.emu", "Genesis, Master System, Sega CD", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu", false, logoRes = R.drawable.emu_md_emu, packageName = "com.explusalpha.MdEmu"),
        EmulatorEntry("melonds", "MelonDS", "Nintendo DS", null, ApkPick.SINGLE, "https://melonds.kuribo64.net/", false, logoRes = R.drawable.emu_melonds, packageName = "me.magnum.melonds", altPackageName = "me.magnum.melonds.nightly"),
        EmulatorEntry("mgba", "mGBA", "GBA, GB & GBC", null, ApkPick.SINGLE, "https://mgba.io/downloads.html", false, logoRes = R.drawable.emu_mgba),
        EmulatorEntry("mupen64plus-ae", "Mupen64Plus AE", "N64", null, ApkPick.SINGLE, "https://github.com/mupen64plus-ae/mupen64plus-ae", false, logoRes = R.drawable.emu_mupen64plus_ae, packageName = "org.mupen64plusae.v3.alpha"),
        EmulatorEntry("mupen64plus-fz", "Mupen64Plus FZ", "N64", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita", false, logoRes = R.drawable.emu_mupen64plus_fz, packageName = "org.mupen64plusae.v3.fzurita"),
        EmulatorEntry("nethersx2", "NetherSX2", "PS2", "Trixarian/NetherSX2-patch", ApkPick.SINGLE, "https://github.com/Trixarian/NetherSX2-patch/releases", false, logoRes = R.drawable.emu_nethersx2, packageName = "xyz.aethersx2.android"),
        EmulatorEntry("ppsspp", "PPSSPP", "PSP", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=org.ppsspp.ppsspp", false, logoRes = R.drawable.emu_ppsspp, packageName = "org.ppsspp.ppsspp"),
        EmulatorEntry("retroarch", "RetroArch", "Multi-system · most retro consoles", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.retroarch.aarch64", false, logoRes = R.drawable.emu_retroarch, packageName = "com.retroarch.aarch64"),
        EmulatorEntry("rpcs3", "RPCS3", "PS3 · PC only", null, ApkPick.SINGLE, "https://rpcs3.net/", true, logoRes = R.drawable.emu_rpcs3),
        EmulatorEntry("snes9x-ex-plus", "Snes9x EX+", "SNES", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=com.explusalpha.Snes9xPlus", false, logoRes = R.drawable.emu_snes9x_ex_plus, packageName = "com.explusalpha.Snes9xPlus"),
        EmulatorEntry("vita3k", "Vita3K", "PS Vita", "Vita3K/Vita3K-Android", ApkPick.SINGLE, "https://vita3k.org/", false, logoRes = R.drawable.emu_vita3k, packageName = "org.vita3k.emulator"),
        EmulatorEntry("x360-mobile", "X360 Mobile", "Xbox 360", null, ApkPick.SINGLE, "https://x360mobile.com/", false, note = "Closed-source. Security questions raised (Android Authority, Jun 2026)", logoRes = R.drawable.emu_x360_mobile, packageName = "emu.x360mobile.com"),
        EmulatorEntry("xemu", "Xemu", "Xbox · PC only", null, ApkPick.SINGLE, "https://xemu.app/", true, logoRes = R.drawable.emu_xemu),
        EmulatorEntry("xendroid-plus", "Xendroid+", "Xbox 360", "phforner0/Xendroid-Plus", ApkPick.SINGLE, "https://github.com/phforner0/Xendroid-Plus/releases", false, logoRes = R.drawable.emu_xendroid_plus),
        EmulatorEntry("yaba-sanshiro", "Yaba Sanshiro", "Saturn", null, ApkPick.SINGLE, "https://play.google.com/store/apps/details?id=org.devmiyax.yabasanshioro2", false, logoRes = R.drawable.emu_yaba_sanshiro, packageName = "org.devmiyax.yabasanshioro2"),
    )

    fun byId(id: String): EmulatorEntry? = entries.firstOrNull { it.id == id }
}

/** Link to the curated driver page on the site. */
const val DRIVERS_PAGE_URL = "https://overclockedhq.com/drivers"

object DownloadsHub {
    private const val DRIVERS_URL = "https://overclockedhq.com/drivers.json"
    private const val GITHUB_API = "https://api.github.com/repos"
    private const val EMULATOR_DIR = "emulators"
    private const val STALE_MS = 24L * 60 * 60 * 1000
    private val SDK_IN_NAME = Regex("sdk(\\d+)", RegexOption.IGNORE_CASE)

    /** Repos used for the GitHub fallback when drivers.json is unreachable and nothing is cached. */
    private val FALLBACK_DRIVER_REPOS = listOf(
        Triple("balemuni", "Balemuni's Aurora (Apex Universal)", "Balemuni/Balemunis-Aurora"),
        Triple("purple", "purple-turnip", "MrPurple666/purple-turnip"),
        Triple("whitebelyash", "AdrenoToolsDrivers (Gen8 / mainline Turnip)", "whitebelyash/AdrenoToolsDrivers"),
        Triple("stevenmxz", "Adreno-Tools-Drivers", "StevenMXZ/Adreno-Tools-Drivers"),
        Triple("k11mch1", "AdrenoToolsDrivers", "K11MCH1/AdrenoToolsDrivers"),
        Triple("dd-turnip", "DD-Turnip (DroidDeck)", "Droid-Deck/Drivers"),
    )

    @Serializable
    private data class GhAsset(val name: String = "", val browser_download_url: String = "", val size: Long = 0)

    @Serializable
    private data class GhRelease(
        val tag_name: String = "",
        val name: String? = null,
        val published_at: String? = null,
        val html_url: String? = null,
        val assets: List<GhAsset> = emptyList(),
    )

    // ---- Cached state ----

    fun emulatorStates(context: Context): Flow<Map<String, EmulatorLiveState>> =
        context.downloadsDataStore.data.map { prefs ->
            prefs[EMULATOR_STATES_KEY]?.let {
                runCatching { downloadsJson.decodeFromString<Map<String, EmulatorLiveState>>(it) }
                    .onFailure { e -> Log.w(TAG, "Could not decode cached emulator states: ${e.message}") }
                    .getOrNull()
            } ?: emptyMap()
        }

    fun drivers(context: Context): Flow<DriversCache> = context.downloadsDataStore.data.map { prefs ->
        val raw = prefs[DRIVERS_JSON_KEY]
        val parsed = raw?.let {
            runCatching { downloadsJson.decodeFromString<DriversFile>(it) }
                .onFailure { e -> Log.w(TAG, "Could not decode cached drivers.json: ${e.message}") }
                .getOrNull()
        }
        DriversCache(
            drivers = parsed?.drivers,
            checked = parsed?.checked,
            fetchedAt = prefs[DRIVERS_FETCHED_AT_KEY] ?: 0L,
            error = prefs[DRIVERS_ERROR_KEY] ?: false,
        )
    }

    fun gpuFilter(context: Context): Flow<String> =
        context.downloadsDataStore.data.map { it[GPU_FILTER_KEY] ?: GpuChip.THIS_DEVICE.key }

    suspend fun setGpuFilter(context: Context, key: String) {
        if (GpuChip.entries.none { it.key == key }) {
            Log.w(TAG, "Ignoring unknown GPU filter key: $key")
            return
        }
        context.downloadsDataStore.edit { it[GPU_FILTER_KEY] = key }
    }

    // ---- Refresh ----

    /** Refreshes emulators and drivers when the 24-hour cache is stale (or [force]). */
    suspend fun refreshAll(context: Context, force: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val prefs = context.downloadsDataStore.data.first()
        val emuDue = force || now - (prefs[EMULATOR_FETCHED_AT_KEY] ?: 0L) > STALE_MS
        val driversDue = force || prefs[DRIVERS_JSON_KEY] == null ||
            now - (prefs[DRIVERS_FETCHED_AT_KEY] ?: 0L) > STALE_MS
        coroutineScope {
            val a = async { if (emuDue) refreshEmulators(context, now) }
            val b = async { if (driversDue) refreshDrivers(context, now) }
            awaitAll(a, b)
        }
    }

    suspend fun refreshIfStale(context: Context) = refreshAll(context, force = false)

    private suspend fun refreshEmulators(context: Context, now: Long) {
        val previous = emulatorStates(context).first()
        val results = coroutineScope {
            EmulatorCatalog.entries.filter { it.githubRepo != null }.map { entry ->
                async { entry.id to fetchEmulatorLive(entry, now) }
            }.awaitAll()
        }
        val merged = previous.toMutableMap()
        var allOk = true
        for ((id, state) in results) {
            if (state != null) merged[id] = state
            else {
                allOk = false
                merged[id] = (previous[id] ?: EmulatorLiveState()).copy(error = true)
            }
        }
        context.downloadsDataStore.edit { prefs ->
            prefs[EMULATOR_STATES_KEY] = downloadsJson.encodeToString(merged)
            // A partial failure leaves fetchedAt stale so the next visit retries.
            if (allOk) prefs[EMULATOR_FETCHED_AT_KEY] = now
        }
        if (!allOk) Log.w(TAG, "Emulator refresh partial failure; fetchedAt left stale so it retries")
    }

    private suspend fun refreshDrivers(context: Context, now: Long) {
        val body = fetchDriversJson()
        val parsed = body?.let { runCatching { downloadsJson.decodeFromString<DriversFile>(it) }.getOrNull() }
        if (parsed != null && parsed.drivers.isNotEmpty()) {
            context.downloadsDataStore.edit {
                it[DRIVERS_JSON_KEY] = body
                it[DRIVERS_FETCHED_AT_KEY] = now
                it[DRIVERS_ERROR_KEY] = false
            }
            return
        }
        Log.w(TAG, "drivers.json fetch failed or returned unparsable/empty data")
        val hasCache = context.downloadsDataStore.data.first()[DRIVERS_JSON_KEY] != null
        if (!hasCache) {
            // GitHub fallback: build a minimal list from the recommended drivers' repos.
            val fallback = fetchDriversFromGitHub()
            if (fallback.isNotEmpty()) {
                context.downloadsDataStore.edit {
                    it[DRIVERS_JSON_KEY] = downloadsJson.encodeToString(DriversFile(checked = "github", drivers = fallback))
                    // Left stale so the site is tried again on the next visit.
                    it[DRIVERS_FETCHED_AT_KEY] = 0L
                    it[DRIVERS_ERROR_KEY] = false
                }
                return
            }
        }
        context.downloadsDataStore.edit { it[DRIVERS_ERROR_KEY] = true }
        Log.w(TAG, "drivers.json fetch failed; keeping cached drivers")
    }

    private fun httpGet(url: String, accept: String? = null): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "Rift-Launcher")
                if (accept != null) setRequestProperty("Accept", accept)
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            if (connection.responseCode != 200) {
                Log.w(TAG, "HTTP ${connection.responseCode} for $url")
                null
            } else connection.inputStream.bufferedReader().use { it.readText() }.ifBlank { null }
        } catch (e: Exception) {
            Log.w(TAG, "GET failed for $url: ${e.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchDriversJson(): String? = httpGet(DRIVERS_URL)

    private fun fetchDriversFromGitHub(): List<DriverEntry> = FALLBACK_DRIVER_REPOS.mapNotNull { (id, name, repo) ->
        val body = httpGet("$GITHUB_API/$repo/releases?per_page=10", "application/vnd.github+json") ?: return@mapNotNull null
        val releases = runCatching { downloadsJson.decodeFromString<List<GhRelease>>(body) }.getOrNull() ?: return@mapNotNull null
        val mapped = releases.map { r ->
            DriverRelease(
                tag = r.tag_name,
                name = r.name?.ifBlank { null } ?: r.tag_name,
                date = r.published_at?.take(10).orEmpty(),
                url = r.html_url.orEmpty(),
                zips = r.assets.filter { it.name.endsWith(".zip", true) || it.name.endsWith(".adpkg", true) }
                    .map { DriverAsset(it.name, it.browser_download_url, it.size) },
            )
        }.filter { it.zips.isNotEmpty() }
        if (mapped.isEmpty()) null
        else DriverEntry(
            id = id, name = name, repo = repo, maintainer = repo.substringBefore('/'),
            gens = listOf("6xx", "7xx", "8xx"), url = "https://github.com/$repo/releases",
            latest = mapped.take(1), releases = mapped,
        )
    }

    private fun fetchEmulatorLive(entry: EmulatorEntry, now: Long): EmulatorLiveState? {
        val repo = entry.githubRepo ?: return null
        val body = httpGet("$GITHUB_API/$repo/releases/latest", "application/vnd.github+json") ?: return null
        return runCatching {
            val release = downloadsJson.decodeFromString<GhRelease>(body)
            val apk = pickApkAsset(entry.apkPick, release.assets)
            if (apk == null) {
                Log.w(TAG, "Latest ${entry.name} release ${release.tag_name} has no usable APK asset")
                null
            } else EmulatorLiveState(release.tag_name, apk.browser_download_url, apk.name, apk.size, now, false)
        }.getOrNull()
    }

    private fun pickApkAsset(pick: ApkPick, assets: List<GhAsset>): GhAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        return when (pick) {
            ApkPick.SINGLE -> apks.first()
            ApkPick.VANILLA -> apks.firstOrNull { "vanilla" in it.name.lowercase(Locale.ROOT) } ?: apks.first()
            ApkPick.PLAIN -> apks.firstOrNull { a ->
                val n = a.name.lowercase(Locale.ROOT)
                listOf("antutu", "ludashi", "-oneui", "-emu-").none { it in n }
            }
            ApkPick.SDK_PICK -> pickSdkAsset(apks)
        }
    }

    /** Picks the APK built for the highest SDK this device supports (non-legacy first). */
    private fun pickSdkAsset(apks: List<GhAsset>): GhAsset {
        val deviceSdk = Build.VERSION.SDK_INT
        val parsed = apks.mapNotNull { a ->
            SDK_IN_NAME.find(a.name)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { a to it }
        }
        if (parsed.isEmpty()) return apks.first()
        val isLegacy = { name: String -> "legacy" in name.lowercase(Locale.ROOT) }
        val fits = parsed.filter { it.second <= deviceSdk }
        return if (fits.isNotEmpty()) {
            fits.sortedWith(compareByDescending<Pair<GhAsset, Int>> { it.second }.thenBy { isLegacy(it.first.name) }).first().first
        } else {
            parsed.sortedWith(compareBy<Pair<GhAsset, Int>> { it.second }.thenBy { isLegacy(it.first.name) }).first().first
        }
    }

    // ---- Downloads ----

    private fun downloadToFile(url: String, file: File, onProgress: ((Long, Long) -> Unit)?): Boolean {
        file.parentFile?.mkdirs()
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "Rift-Launcher")
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            if (connection.responseCode != 200) return false
            val total = connection.contentLengthLong
            val tmp = File(file.parentFile, file.name + ".part")
            connection.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        onProgress?.invoke(done, total)
                    }
                }
            }
            tmp.renameTo(file)
        } catch (e: Exception) {
            Log.w(TAG, "Emulator APK download failed: ${e.message}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Downloads an emulator's latest GitHub APK into cacheDir/emulators and
     * returns the file, or null on failure. The caller then opens the
     * system installer (AppUpdate.installUpdate).
     */
    suspend fun downloadEmulatorApk(
        context: Context,
        entry: EmulatorEntry,
        onProgress: ((Long, Long) -> Unit)? = null,
    ): File? = withContext(Dispatchers.IO) {
        val state = emulatorStates(context).first()[entry.id]
            ?: fetchEmulatorLive(entry, System.currentTimeMillis())
        val url = state?.apkUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val name = state.apkName.ifBlank { "${entry.id}.apk" }
        val dir = File(context.cacheDir, EMULATOR_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, name)
        if (downloadToFile(url, file, onProgress)) file else null
    }

    /** Hands a downloaded emulator APK to the system installer. */
    fun installApk(context: Context, apk: File): AppUpdate.InstallResult =
        AppUpdate.installUpdate(context, apk)

    /** Downloads a driver zip to Downloads/Rift through MediaStore. */
    suspend fun downloadDriverAsset(
        context: Context,
        asset: DriverAsset,
        onProgress: ((Long, Long) -> Unit)? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val name = asset.name.let { if (it.endsWith(".zip", true)) it else "$it.zip" }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Rift")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull()
            ?: return@withContext false
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(asset.url).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "Rift-Launcher")
                connectTimeout = 15_000
                readTimeout = 60_000
            }
            if (connection.responseCode != 200) {
                Log.w(TAG, "Driver asset download HTTP ${connection.responseCode} for $name")
                resolver.delete(uri, null, null)
                return@withContext false
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: (asset.size ?: -1L)
            val out = resolver.openOutputStream(uri) ?: run {
                resolver.delete(uri, null, null); return@withContext false
            }
            out.use { o ->
                connection.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        onProgress?.invoke(done, total)
                    }
                }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Driver asset download failed for $name: ${e.message}")
            runCatching { resolver.delete(uri, null, null) }
            false
        } finally {
            connection?.disconnect()
        }
    }

    /** True when a zip with this name is already in Downloads/Rift. */
    fun isDriverAssetDownloaded(context: Context, assetName: String): Boolean = runCatching {
        val name = if (assetName.endsWith(".zip", true)) assetName else "$assetName.zip"
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf(name, "%Rift%"),
            null
        )?.use { it.count > 0 } ?: false
    }.getOrDefault(false)

    // ---- Recommendations and filtering ----

    /**
     * Per-console recommended drivers (researched Dec 8; one or two picks).
     * Consoles without a stated recommendation get none rather than an
     * invented one.
     */
    fun recommendedDrivers(system: GameSystem): List<RecommendedDriver> = when (system) {
        GameSystem.SWITCH -> listOf(
            RecommendedDriver("balemuni", "Apex", "Chris's Dec 8 seed + drivers.json: Apex and Mister Purple T30 both listed under Eden"),
            RecommendedDriver("purple", "Mister Purple T30", "Chris's Dec 8 seed"),
        )
        GameSystem.XBOX360 -> listOf(
            RecommendedDriver("whitebelyash", "Mainline Turnip v32", "Turnip guide: whitebelyash Mainline Turnip v32/v31 as 8xx options", "tu_v32"),
        )
        GameSystem.N3DS -> listOf(
            RecommendedDriver("purple", "Mister Purple T30", "purple-turnip site note: 3DS reports"),
            RecommendedDriver("stevenmxz", "Turnip Gen8 (latest)", "drivers.json Azahar apps"),
        )
        GameSystem.PSVITA -> listOf(
            RecommendedDriver("purple", "Mister Purple T30", "purple-turnip site note: Vita"),
            RecommendedDriver("stevenmxz", "Turnip Gen8 (latest)", "drivers.json Vita3K apps"),
        )
        GameSystem.PSP -> listOf(
            RecommendedDriver("k11mch1", "AdrenoToolsDrivers (latest)", "drivers.json PPSSPP apps: only k11mch1"),
        )
        GameSystem.GAMECUBE, GameSystem.WII -> listOf(
            RecommendedDriver("stevenmxz", "Turnip Gen8 (latest)", "drivers.json Dolphin apps: stevenmxz, k11mch1"),
            RecommendedDriver("k11mch1", "AdrenoToolsDrivers (latest)", "drivers.json Dolphin apps: stevenmxz, k11mch1"),
        )
        GameSystem.PC -> listOf(
            RecommendedDriver("dd-turnip", "DD-Turnip (latest)", "drivers.json DroidDeck apps: only dd-turnip"),
        )
        else -> emptyList()
    }

    fun driverById(drivers: List<DriverEntry>, id: String): DriverEntry? = drivers.firstOrNull { it.id == id }

    /**
     * Resolves a recommended driver to one release + one zip for this GPU.
     * Release rules per driver: stevenmxz prefers a "Turnip..." release,
     * whitebelyash prefers tag tu_v32 then tu_v31 then a "Mainline..." one,
     * k11mch1 prefers a Qualcomm (non-Turnip) release; others use the newest.
     */
    fun resolveRecommendedAsset(driver: DriverEntry, gpuGen: String?, preferredTag: String? = null): Pair<DriverRelease, DriverAsset>? {
        val releases = driver.versions
        if (releases.isEmpty()) return null
        val release = preferredTag?.let { t -> releases.firstOrNull { it.tag == t } } ?: when (driver.id) {
            "stevenmxz" -> releases.firstOrNull { it.name.startsWith("Turnip", true) }
            "whitebelyash" -> releases.firstOrNull { it.tag == "tu_v32" }
                ?: releases.firstOrNull { it.tag == "tu_v31" }
                ?: releases.firstOrNull { it.name.startsWith("Mainline", true) }
            "k11mch1" -> releases.firstOrNull { r ->
                !r.name.contains("Turnip", true) && r.zips.none { it.name.contains("turnip", true) }
            }
            else -> null
        } ?: releases.first()
        val asset = pickDriverAsset(driver.id, release, gpuGen) ?: return null
        return release to asset
    }

    private fun pickDriverAsset(driverId: String, release: DriverRelease, gpuGen: String?): DriverAsset? {
        val zips = release.zips
        if (zips.isEmpty()) return null
        fun has(name: String, needle: String) = name.contains(needle, ignoreCase = true)
        val genHints = when (gpuGen) {
            "8xx" -> listOf("gen8", "8elite", "a8", "8xx")
            "7xx" -> listOf("8g2", "gen2", "a7", "7xx")
            "6xx" -> listOf("a6", "6xx")
            else -> emptyList()
        }
        return when (driverId) {
            "balemuni" -> zips.firstOrNull { has(it.name, "universal") }
                ?: zips.firstOrNull { z -> genHints.any { has(z.name, it) } }
                ?: zips.first()
            "whitebelyash" -> zips.filterNot { has(it.name, "_gmem") || has(it.name, "_sysmem") }
                .let { list -> list.firstOrNull { z -> genHints.any { has(z.name, it) } } ?: list.firstOrNull() }
                ?: zips.first()
            else -> zips.firstOrNull { z -> genHints.any { has(z.name, it) } } ?: zips.first()
        }
    }

    private fun familyPrefix(gen: String): String? = when (gen) {
        "6xx" -> "adreno 6"
        "7xx" -> "adreno 7"
        "8xx" -> "adreno 8"
        "mali" -> "mali"
        "xclipse" -> "xclipse"
        else -> null
    }

    /** True when [driver] targets GPU family [gen] (null = no filter). */
    fun driverMatchesGpu(driver: DriverEntry, gen: String?): Boolean {
        if (gen == null || gen in driver.gens) return true
        val prefix = familyPrefix(gen) ?: return false
        return driver.gpus.any { prefix in it.lowercase(Locale.ROOT) }
    }

    /** PC-only emulators are hidden whenever a GPU filter is active. */
    fun emulatorVisibleForGpu(entry: EmulatorEntry, gen: String?): Boolean = gen == null || !entry.pcOnly
}
