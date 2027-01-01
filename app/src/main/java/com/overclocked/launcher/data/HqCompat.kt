package com.overclocked.launcher.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Overclocked HQ compatibility data, pulled live into Rift
 * (Chris, Jan 1 2027: badges must actually pull from HQ).
 *
 * Source of truth: GET https://overclockedhq.com/api/reports
 * (public, no auth; verified Jan 1: 85 reports, ~55 KB).
 * When the website summary endpoint is deployed this prefers
 * ?summary=1 (normalized aggregates); until then — and on any
 * failure of it — it falls back to aggregating the raw list
 * client-side, so badges work before/without the site change.
 *
 * Cache: memory + filesDir/hq-compat-cache.json, 6 h TTL.
 * Offline with a cache -> stale badges; offline without ->
 * no badges. Never blocks or crashes the library.
 */
object HqCompat {
    const val REPORTS_URL = "https://overclockedhq.com/api/reports"
    const val SUMMARY_URL = "https://overclockedhq.com/api/reports?summary=1"
    const val COMPAT_PAGE = "https://overclockedhq.com/compat"
    private const val TTL_MS = 6L * 60 * 60 * 1000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    enum class Rating(val label: String, val rank: Int) {
        PERFECT("Perfect", 3), PLAYABLE("Playable", 2),
        INGAME("Ingame", 1), BROKEN("Broken", 0)
    }

    data class Summary(
        val game: String,
        val rating: Rating,
        val reportCount: Int,
        /** True when a member/Rift report backs this (not only imported). */
        val verified: Boolean,
        val emulator: String,
        val driver: String,
        val fps: String,
        val notes: String,
        val settings: Map<String, String>,
        val submittedBy: String,
    )

    private val _byKey = MutableStateFlow<Map<String, Summary>>(emptyMap())
    val byKey: StateFlow<Map<String, Summary>> = _byKey
    @Volatile private var lastFetchMs = 0L
    @Volatile private var fetching = false

    /** Call from library/detail composition; cheap when fresh. */
    fun ensureLoaded(context: Context) {
        val now = System.currentTimeMillis()
        if (fetching || (now - lastFetchMs < TTL_MS && _byKey.value.isNotEmpty())) return
        fetching = true
        val app = context.applicationContext
        scope.launch {
            try {
                val cached = readCache(app)
                if (cached != null && _byKey.value.isEmpty()) _byKey.value = cached
                val fresh = fetchSummary() ?: fetchRaw()
                if (fresh != null) {
                    _byKey.value = fresh
                    lastFetchMs = System.currentTimeMillis()
                    writeCache(app, fresh)
                } else if (cached != null) {
                    // Offline: keep stale, retry next entry.
                    lastFetchMs = now - TTL_MS + 5 * 60 * 1000
                }
            } finally { fetching = false }
        }
    }

    fun forGame(game: GameEntry): Summary? =
        _byKey.value[key(game.title, game.system)]
            ?: _byKey.value[normalizeTitle(game.title)]

    fun key(title: String, system: GameSystem): String =
        normalizeTitle(title) + "|" + system.name

    /** "Crackdown (Xbox 360)" / "Zelda: Breath of the Wild [v1]" -> base title. */
    fun normalizeTitle(raw: String): String = raw.lowercase()
        .replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ")
        .replace(Regex("""[^a-z0-9]+"""), " ")
        .replace(Regex("""\b(the|a|an)\b"""), " ")
        .trim().replace(Regex("""\s+"""), " ")

    fun normalizeRating(raw: String): Rating? = when (raw.trim().lowercase()) {
        "perfect", "perfecto" -> Rating.PERFECT
        "great", "playable", "minor artifacts (graphics)" -> Rating.PLAYABLE
        "ingame", "en el juego", "intro", "slight performance problems",
        "significant performance problems" -> Rating.INGAME
        "broken", "roto" -> Rating.BROKEN
        else -> null // empty / free-text statuses never badge
    }

    /** Emulator label (site) -> Rift system, for matching. */
    fun systemForEmulator(emulator: String, platform: String, game: String): GameSystem? {
        val p = platform.lowercase()
        GameSystem.entries.firstOrNull { it.label.lowercase() == p }?.let { return it }
        val paren = Regex("""\(([^)]+)\)\s*$""").find(game)?.groupValues?.get(1)?.lowercase()
        if (paren != null) GameSystem.entries.firstOrNull {
            it.label.lowercase() == paren
        }?.let { return it }
        val e = emulator.lowercase()
        return when {
            e.contains("eden") || e.contains("sudachi") || e.contains("ryujinx") ||
                e.contains("ryubing") -> GameSystem.SWITCH
            e.contains("xendroid") || e.contains("x360") -> GameSystem.XBOX360
            e.contains("dolphin") -> GameSystem.GAMECUBE
            e.contains("ppsspp") -> GameSystem.PSP
            e.contains("nethersx2") || e.contains("armsx2") || e.contains("aethersx2") -> GameSystem.PS2
            e.contains("armsx3") || e.contains("rpcs3") -> GameSystem.PS3
            e.contains("azahar") || e.contains("citra") || e.contains("lime3ds") -> GameSystem.N3DS
            e.contains("vita3k") -> GameSystem.PSVITA
            e.contains("cemu") -> GameSystem.WIIU
            e.contains("duckstation") -> GameSystem.PS1
            e.contains("flycast") -> GameSystem.DREAMCAST
            e.contains("bachata") || e.contains("shadps4") -> GameSystem.PS4
            e.contains("capyps5") -> GameSystem.PS5
            e.contains("winlator") || e.contains("gamenative") || e.contains("gamehub") ||
                e.contains("droiddeck") || e.contains("steam") -> GameSystem.PC
            e.contains("machlator") -> GameSystem.MAC
            e.contains("hakux") || e.contains("xemu") -> GameSystem.XBOX
            else -> null
        }
    }

    private suspend fun fetchSummary(): Map<String, Summary>? = withContext(Dispatchers.IO) {
        val body = httpGet(SUMMARY_URL) ?: return@withContext null
        runCatching {
            val root = JSONObject(body)
            val arr = root.optJSONArray("summaries") ?: return@runCatching null
            val out = mutableMapOf<String, Summary>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val rating = normalizeRating(o.optString("rating")) ?: continue
                val s = Summary(
                    game = o.optString("game"), rating = rating,
                    reportCount = o.optInt("report_count", 1),
                    verified = o.optBoolean("verified"),
                    emulator = o.optString("emulator"), driver = o.optString("driver"),
                    fps = o.optString("fps"), notes = o.optString("notes"),
                    settings = jsonSettings(o.optJSONObject("settings")),
                    submittedBy = o.optString("submitted_by"),
                )
                val system = GameSystem.entries.firstOrNull {
                    it.name == o.optString("system")
                } ?: systemForEmulator(s.emulator, o.optString("platform"), s.game)
                if (system != null) out[key(s.game, system)] = s
                out.putIfAbsent(normalizeTitle(s.game), s)
            }
            out.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private suspend fun fetchRaw(): Map<String, Summary>? = withContext(Dispatchers.IO) {
        val body = httpGet(REPORTS_URL) ?: return@withContext null
        runCatching {
            val arr = JSONArray(body)
            data class Acc(val reports: MutableList<JSONObject> = mutableListOf())
            val groups = mutableMapOf<String, Acc>()
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                if (normalizeRating(r.optString("rating")) == null) continue
                val system = systemForEmulator(
                    r.optString("emulator"), r.optString("platform"), r.optString("game")
                )
                val k = if (system != null) key(r.optString("game"), system)
                        else normalizeTitle(r.optString("game"))
                groups.getOrPut(k) { Acc() }.reports += r
            }
            val out = mutableMapOf<String, Summary>()
            for ((k, acc) in groups) {
                // Aggregate = median rating; display report = best
                // verified (member/Rift) report, else newest sourced.
                val ratings = acc.reports.mapNotNull {
                    normalizeRating(it.optString("rating"))
                }.sortedBy { it.rank }
                if (ratings.isEmpty()) continue
                val median = ratings[ratings.size / 2]
                val verifiedReports = acc.reports.filter {
                    it.optString("poster_kind") == "member" || it.optBoolean("rift_client")
                }
                val best = (verifiedReports.ifEmpty { acc.reports })
                    .maxWithOrNull(compareBy(
                        { normalizeRating(it.optString("rating"))?.rank ?: -1 },
                        { it.optString("source_date") },
                    )) ?: continue
                val s = Summary(
                    game = best.optString("game"), rating = median,
                    reportCount = acc.reports.size,
                    verified = verifiedReports.isNotEmpty(),
                    emulator = best.optString("emulator"),
                    driver = best.optString("driver"),
                    fps = best.optString("fps").ifBlank {
                        best.optDouble("fps_avg", 0.0).takeIf { it > 0 }
                            ?.let { "%.0f avg".format(it) } ?: ""
                    },
                    notes = best.optString("notes"),
                    settings = jsonSettings(best.optJSONObject("settings")),
                    submittedBy = best.optString("submitted_by"),
                )
                out[k] = s
                out.putIfAbsent(normalizeTitle(s.game), s)
            }
            out.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun jsonSettings(o: JSONObject?): Map<String, String> {
        if (o == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        o.keys().forEach { k ->
            val v = o.optString(k).trim()
            if (v.isNotEmpty()) out[k] = v
        }
        return out
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 12000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Rift-Launcher")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
    }.getOrNull()

    private fun cacheFile(context: Context) = File(context.filesDir, "hq-compat-cache.json")

    private fun readCache(context: Context): Map<String, Summary>? = runCatching {
        val f = cacheFile(context)
        if (!f.exists()) return null
        val root = JSONObject(f.readText())
        val arr = root.optJSONArray("summaries") ?: return null
        val out = mutableMapOf<String, Summary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val rating = normalizeRating(o.optString("rating")) ?: continue
            val s = Summary(
                o.optString("game"), rating, o.optInt("report_count", 1),
                o.optBoolean("verified"), o.optString("emulator"),
                o.optString("driver"), o.optString("fps"), o.optString("notes"),
                jsonSettings(o.optJSONObject("settings")), o.optString("submitted_by"),
            )
            val system = GameSystem.entries.firstOrNull { it.name == o.optString("system") }
            if (system != null) out[key(s.game, system)] = s
            out.putIfAbsent(normalizeTitle(s.game), s)
        }
        out.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun writeCache(context: Context, map: Map<String, Summary>) {
        runCatching {
            val seen = mutableSetOf<Summary>()
            val arr = JSONArray()
            for ((k, s) in map) {
                if (!seen.add(s)) continue
                arr.put(JSONObject()
                    .put("game", s.game).put("rating", s.rating.label)
                    .put("report_count", s.reportCount).put("verified", s.verified)
                    .put("emulator", s.emulator).put("driver", s.driver)
                    .put("fps", s.fps).put("notes", s.notes)
                    .put("submitted_by", s.submittedBy)
                    .put("system", k.substringAfter('|', ""))
                    .put("settings", JSONObject(s.settings)))
            }
            cacheFile(context).writeText(JSONObject().put("summaries", arr).toString())
        }
    }
}
