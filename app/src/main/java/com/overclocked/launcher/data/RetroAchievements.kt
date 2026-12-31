package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.github.luben.zstd.Zstd
import java.io.Closeable
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * RetroAchievements — first slice (v0.4.5/B62, pulled forward from the
 * planned 0.4.4 / Wave 2 work). What this slice does:
 *
 * - Account login: the user's RetroAchievements username + web API key
 *   (from retroachievements.org → Settings → Keys), validated against
 *   the Web API and stored encrypted on-device — never in plaintext,
 *   never in a public repo, never logged.
 * - Per-game achievement sets: a ROM file is identified by its MD5
 *   hash (the RetroAchievements hash — see [md5ForGame] for the
 *   per-system normalization), matched against the console's game
 *   list, and the set loads with locked/unlocked state for the
 *   signed-in user.
 *
 * Research (docs.retroachievements.org + the official client
 * libraries, Dec 8, 2026): the Web API is plain HTTPS GETs on
 * https://retroachievements.org/API/ — every call carries the web API
 * key as the `y` query param. Endpoints used here:
 * - API_GetUserSummary.php?z={user}&y={key}&u={user} — validates a
 *   login (200 + a "User" field means the key works for that user).
 * - API_GetGameList.php?y={key}&i={consoleId}&f=1&h=1 — every game
 *   for a console that has achievements, WITH its supported hashes
 *   (f=1 achievements only, h=1 include hashes). The docs warn to
 *   cache this aggressively — responses can be huge — so each console
 *   list is fetched once per process and kept in memory.
 * - API_GetGameInfoAndUserProgress.php?y={key}&u={user}&g={gameId} —
 *   the game's achievements plus this user's progress (DateEarned
 *   set = unlocked, null = locked).
 *
 * Out of scope for this slice (later builds): live unlock detection
 * / dual-toast when an emulator unlocks an achievement, hardcore /
 * softcore tracking, and anything that needs emulator-side hooks
 * (those go through the private Connect API, not this Web API).
 * Rift-native Milestones tracking stays as-is — RA is additive, not
 * a replacement. Switch / PS4 / PS5 / Xbox / non-Steam PC have no RA
 * sets and never appear here.
 *
 * Disc systems (v0.4.5/B65): PS1, PS2, PSP, GameCube, Wii,
 * Dreamcast, Saturn and Sega CD now resolve through disc-image
 * hashing — see the disc-hashing section at the bottom of this file
 * for the per-system methods and which containers each one reads
 * (plain ISO, raw BIN/IMG/MDF, BIN/CUE, Dreamcast .gdi, PSP .cso,
 * GameCube/Wii .ciso and GameCube .rvz; a .pbp hashes whole-file).
 * Still out: CHD (needs a CHD decoder), Wii RVZ and WBFS (own
 * container readers), Dreamcast .cdi, and anything needing
 * decryption keys — those files report HashFailed, and DS / 3DS
 * stay NotSupportedSystem.
 *
 * Native hashing (v0.4.5): [md5ForGame] now hashes through the
 * official rcheevos module ([RaHashNative], JNI) instead of the
 * hand-rolled hashers below — the hand-rolled code diverged from
 * rcheevos on PC Engine headers, the SNES strip rule, NES FDS
 * headers and PS1 .pbp, so those games computed hashes RA had
 * never seen and reported "no set for this ROM". The manual code
 * stays as the fallback when the native library is unavailable,
 * and for .cso/.ciso (rcheevos cannot open compressed ISOs).
 * .chd still cannot hash anywhere (no CHD decoder in rcheevos);
 * PS1 .pbp now honestly reports HashFailed instead of a wrong
 * "no set" — PS1 needs cue/bin.
 *
 * Safety properties, by design: nothing here is ever invented. A
 * hash that matches nothing reports "no set" — it never guesses a
 * game. The console ID only scopes WHICH game list is downloaded,
 * so a wrong console ID can only cause a miss, never a false
 * positive: the match itself is always the ROM's MD5.
 */
object RetroAchievements {
    private const val TAG = "RetroAchievements"

    /** Exit-refresh decision log (0.5.6 follow-up): one tag for the whole unlock-surfacing path. */
    private const val RA_REFRESH_TAG = "RiftRaRefresh"
    private const val BASE = "https://retroachievements.org/API"

    // ---- console IDs (RetroAchievements numbering) ----
    //
    // Genesis = 1, Game Boy = 4 and 32X = 10 are confirmed in the
    // official docs / client-library examples; the rest follow the
    // same published numbering (rcheevos `include/rc_consoles.h`).
    // Cartridge systems hash the ROM file directly; the disc systems
    // below hash per the disc methods in [md5ForGame] — see the
    // disc-hashing section at the bottom of this file for which
    // containers each one reads. The Milestones-only systems
    // (Switch, PS4/PS5, Xbox, PC) have no RA sets at all. See the
    // safety note above: a wrong ID here can only miss, never
    // misidentify a game.
    val RA_CONSOLE_IDS: Map<GameSystem, Int> = mapOf(
        GameSystem.GENESIS to 1,
        GameSystem.N64 to 2,
        GameSystem.SNES to 3,
        GameSystem.GB to 4,
        GameSystem.GBA to 5,
        GameSystem.GBC to 6,
        GameSystem.NES to 7,
        GameSystem.PCENGINE to 8,
        GameSystem.MASTER_SYSTEM to 11,
        GameSystem.NGPC to 14,
        GameSystem.GAME_GEAR to 15,
        GameSystem.SEGA32X to 10,
        // Disc systems (v0.4.5/B65) — IDs confirmed against rcheevos
        // `include/rc_consoles.h` (master). Two of these contradict
        // the numbers first guessed for this slice: Dreamcast is 40,
        // not 23 (23 is Magnavox Odyssey 2), and Wii is 19, not 18
        // (18 is Nintendo DS).
        GameSystem.SEGACD to 9,
        GameSystem.PS1 to 12,
        GameSystem.GAMECUBE to 16,
        GameSystem.WII to 19,
        GameSystem.PS2 to 21,
        GameSystem.SATURN to 39,
        GameSystem.DREAMCAST to 40,
        GameSystem.PSP to 41,
        GameSystem.ATARI_LYNX to 13,
        GameSystem.ATARI_JAGUAR to 17,
        GameSystem.POKEMON_MINI to 24,
        GameSystem.DOS to 26,
        GameSystem.VIRTUAL_BOY to 28,
        GameSystem.THREEDO to 43,
        GameSystem.ATARI7800 to 51,
        GameSystem.NEOGEO_CD to 56,
    )

    // ---- credentials (encrypted, never plain) ----

    private const val PREFS_NAME = "retro_achievements"
    private const val KEY_USERNAME = "username"
    private const val KEY_API_KEY = "api_key"

    /** The signed-in RA username, or null. Drives the Settings row
     * and the Achievements tab; loaded by [init] at startup. */
    private val _username = MutableStateFlow<String?>(null)
    val username: StateFlow<String?> = _username.asStateFlow()

    @Volatile
    private var initialized = false

    private fun encryptedPrefs(context: Context): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.onFailure {
        Log.w(TAG, "encrypted RA store unavailable: ${it.message}")
    }.getOrNull()

    /** Call once at app start (e.g. from MainActivity) with the
     * application context. Loads the stored username into [username];
     * safe to call repeatedly — later calls are no-ops. Never touches
     * the network. */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = encryptedPrefs(context.applicationContext) ?: return
        _username.value = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() }
    }

    private fun loadCredentials(context: Context): Pair<String, String>? {
        val prefs = encryptedPrefs(context.applicationContext) ?: return null
        val user = prefs.getString(KEY_USERNAME, null).orEmpty()
        val key = prefs.getString(KEY_API_KEY, null).orEmpty()
        if (user.isBlank() || key.isBlank()) return null
        return user to key
    }

    /** The stored credentials, if the user is signed in. */
    fun isSignedIn(context: Context): Boolean = loadCredentials(context) != null

    sealed interface SignInResult {
        data object Ok : SignInResult
        /** Wrong username / key (or the key has no access). */
        data object Invalid : SignInResult
        /** The request never reached retroachievements.org. */
        data object NetworkError : SignInResult
    }

    /**
     * Validates a username + web API key against the Web API and, on
     * success, stores them encrypted. The key is the one from the
     * user's control panel (retroachievements.org → Settings → Keys).
     * Never logs the key — it travels in the query string.
     */
    suspend fun signIn(context: Context, username: String, apiKey: String): SignInResult =
        withContext(Dispatchers.IO) {
            val user = username.trim()
            val key = apiKey.trim()
            if (user.isBlank() || key.isBlank()) return@withContext SignInResult.Invalid
            when (val result = get("$BASE/API_GetUserSummary.php?z=${encode(user)}&y=${encode(key)}&u=${encode(user)}")) {
                is GetResult.Ok -> {
                    // A valid login answers 200 with the user echoed
                    // back ("User": "<name>"). Anything else — an
                    // error object, an empty body — is not a login.
                    val ok = runCatching {
                        JSONObject(result.body).optString("User").equals(user, ignoreCase = true)
                    }.getOrDefault(false)
                    if (!ok) return@withContext SignInResult.Invalid
                    runCatching {
                        encryptedPrefs(context.applicationContext)?.edit()
                            ?.putString(KEY_USERNAME, user)
                            ?.putString(KEY_API_KEY, key)
                            ?.apply()
                    }.onFailure { Log.w(TAG, "could not save RA credentials: ${it.message}") }
                    _username.value = user
                    SignInResult.Ok
                }
                is GetResult.AuthFailed -> SignInResult.Invalid
                is GetResult.NetworkError -> SignInResult.NetworkError
                is GetResult.HttpError -> SignInResult.Invalid
            }
        }

    /** Clears the stored RA login (username + key). Does not change
     * the RetroAchievements account itself. */
    fun signOut(context: Context) {
        runCatching { encryptedPrefs(context.applicationContext)?.edit()?.clear()?.apply() }
        _username.value = null
        summaryCache = null
        summaryCacheAtMs = 0L
        progressCache.clear()
        _progressVersion.value += 1
        gameListCache.clear()
        md5Cache.clear()
    }

    // ---- HTTP (plain HttpURLConnection, same shape as SteamApi) ----

    private sealed interface GetResult {
        data class Ok(val body: String) : GetResult
        data object AuthFailed : GetResult
        data object NetworkError : GetResult
        data class HttpError(val code: Int) : GetResult
    }

    private fun get(url: String, readTimeoutMs: Int = 30_000): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = readTimeoutMs
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    GetResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                    // Never log the URL: the key travels in the query string.
                    Log.w(TAG, "RA $code (auth rejected)")
                    GetResult.AuthFailed
                }
                else -> {
                    Log.w(TAG, "RA $code")
                    GetResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "RA request failed: ${e.message}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    // ---- achievement data ----

    /** One achievement in a set, with this user's state on it. */
    data class RaAchievement(
        val id: Int,
        val title: String,
        val description: String,
        val points: Int,
        val unlocked: Boolean,
        /** Date earned ("2024-01-02T…"), or null while locked. */
        val earnedDate: String? = null,
        /** Badge image name; the art lives at media.retroachievements.org/Badge/<name>.png (locked: <name>_lock.png). */
        val badgeName: String? = null,
        /** How many players have earned this (rarity numerator). */
        val numAwarded: Int = 0,
        /** The site's display order for the set. */
        val displayOrder: Int = 0,
    )

    /** A game's set, with the signed-in user's progress on it. */
    data class RaGameProgress(
        val gameId: Int,
        val title: String,
        val achievements: List<RaAchievement>,
        /** Distinct players of the game (rarity denominator); 0 when RA did not say. */
        val numDistinctPlayers: Int = 0,
    ) {
        val unlockedCount: Int get() = achievements.count { it.unlocked }
        val totalPoints: Int get() = achievements.sumOf { it.points }
        val earnedPoints: Int get() = achievements.filter { it.unlocked }.sumOf { it.points }
    }

    /** What resolving one game can come back with. */
    sealed interface ResolveResult {
        /** A real set, loaded from RA with this user's progress. */
        data class Ok(val progress: RaGameProgress) : ResolveResult
        /** Still resolving (hashing / downloading). */
        data object Loading : ResolveResult
        /** This system has no RA support here — no RA sets exist
         * for it at all (Switch, PS4/PS5, Xbox, PC, DS/3DS), or its
         * disc format cannot be hashed (CHD, Wii RVZ/WBFS, .cdi). */
        data object NotSupportedSystem : ResolveResult
        /** The game has no ROM file to hash (e.g. a manual PC entry). */
        data object NoFile : ResolveResult
        /** The ROM file could not be read for hashing. */
        data object HashFailed : ResolveResult
        /** The ROM hashed fine, but no RA game carries that hash and
         * no single game in the console's list matches its title
         * either (the title fallback was tried) — homebrew, a hack,
         * a bad dump, or a set that does not exist yet. Not an error,
         * and never a guessed game. */
        data object NoSet : ResolveResult
        /** retroachievements.org could not be reached. */
        data object NetworkError : ResolveResult
        /** No RA login stored — the tab guards on this, so this
         * should not normally surface. */
        data object NotSignedIn : ResolveResult
    }

    // In-memory caches, per process: the console game lists (the
    // docs warn to cache these aggressively), resolved sets, and ROM
    // hashes (so re-entering the tab does not re-hash every ROM).
    private val gameListCache = mutableMapOf<Int, Map<String, Int>>()
    private val titleListCache = mutableMapOf<Int, RaTitles>()
    private val titlesFetchFailed = mutableSetOf<Int>()
    private val progressCache = mutableMapOf<Int, RaGameProgress>()
    private val md5Cache = mutableMapOf<String, String>()

    /**
     * Bumped on every [progressCache] write (resolve fetch or
     * exit-refresh pull). The Achievements tab keys its resolve
     * pass on this, so a pull that lands after the tab composed
     * still refreshes what the tab shows instead of leaving it
     * on the pre-pull snapshot (Chris, Dec 13: NFS Underground
     * unlock verified on the RA site, tab showed nothing).
     * Cache-hit resolves do not bump it, so the tab's re-resolve
     * cannot loop.
     */
    private val _progressVersion = MutableStateFlow(0)
    val progressVersion: StateFlow<Int> = _progressVersion.asStateFlow()

    private fun cacheProgress(progress: RaGameProgress) {
        progressCache[progress.gameId] = progress
        _progressVersion.value += 1
    }

    /** The RA game id + credentials for [game], or the failure that stopped the lookup. */
    private sealed interface IdLookup {
        data class Found(val gameId: Int, val user: String, val key: String) : IdLookup
        data class Failed(val result: ResolveResult) : IdLookup
    }

    /**
     * Hash -> game-list -> title-fallback: everything [resolveGame]
     * did before the progress fetch, shared with [refreshProgress]
     * so an exit-refresh re-pulls progress for the same game id the
     * tab resolved (never a second matching path).
     */
    private suspend fun lookupGameId(context: Context, game: GameEntry): IdLookup {
        val creds = loadCredentials(context) ?: return IdLookup.Failed(ResolveResult.NotSignedIn)
        val (user, key) = creds
        val consoleId = RA_CONSOLE_IDS[game.system]
            ?: return IdLookup.Failed(ResolveResult.NotSupportedSystem)
        val uriString = game.fileUri ?: return IdLookup.Failed(ResolveResult.NoFile)
        // 0.5.0: memory first, then Rift Launcher/RetroAchievements on disk, then the work itself.
        val md5 = md5Cache[game.id]
            ?: RaDiskCache.romHash(context, game.id, uriString)?.also { md5Cache[game.id] = it }
            ?: md5ForGame(context, game)
                ?.also { md5Cache[game.id] = it; RaDiskCache.putRomHash(context, game.id, uriString, it) }
        if (md5 == null) {
            Log.i(TAG, "RA resolve ${game.title} [${game.system} console=$consoleId] uri=$uriString md5=<hash failed>")
            return IdLookup.Failed(ResolveResult.HashFailed)
        }
        Log.i(TAG, "RA resolve ${game.title} [${game.system} console=$consoleId] uri=$uriString md5=$md5")
        val byHash = gameListCache[consoleId]
            ?: RaDiskCache.gameList(context, consoleId)?.also { gameListCache[consoleId] = it }
            ?: fetchGameList(key, consoleId)?.takeIf { it.byHash.isNotEmpty() }
                ?.also { gameListCache[consoleId] = it.byHash; titleListCache[consoleId] = it.titles; RaDiskCache.putGameList(context, consoleId, it.byHash); RaDiskCache.putGameTitles(context, consoleId, it.titles) }
                ?.byHash
        if (byHash == null) {
            Log.i(TAG, "RA lookup ${game.title} [${game.system} console=$consoleId] md5=$md5 outcome=NetworkError")
            return IdLookup.Failed(ResolveResult.NetworkError)
        }
        // Hash first — it always wins. Only when it misses do we fall
        // back to matching by title (Cocoon-style): a different
        // revision or dump hashes differently, but the title still
        // names the same game. The fallback only ever applies on a
        // unique match — zero or several candidates means NoSet.
        val hashGameId = byHash[md5.lowercase()]
        if (hashGameId != null) {
            Log.i(TAG, "RA lookup ${game.title} [${game.system} console=$consoleId] md5=$md5 outcome=Ok gameId=$hashGameId")
            return IdLookup.Found(hashGameId, user, key)
        }
        val titleGameId = loadTitles(context, key, consoleId)
            ?.let { matchTitleByFallback(game.title, it) }
        if (titleGameId == null) {
            Log.i(TAG, "RA lookup ${game.title} [${game.system} console=$consoleId] md5=$md5 outcome=NoSet")
            return IdLookup.Failed(ResolveResult.NoSet)
        }
        Log.i(TAG, "RA title fallback ${game.title} [${game.system} console=$consoleId] md5=$md5 outcome=Ok gameId=$titleGameId")
        return IdLookup.Found(titleGameId, user, key)
    }

    /**
     * Resolves one game to its RA set: hash the ROM, match the hash
     * against the console's game list, load the set with the user's
     * progress. Runs on IO; safe to call from a LaunchedEffect.
     */
    suspend fun resolveGame(context: Context, game: GameEntry): ResolveResult =
        withContext(Dispatchers.IO) {
            val lookup = lookupGameId(context, game)
            if (lookup is IdLookup.Failed) return@withContext lookup.result
            val found = lookup as IdLookup.Found
            progressCache[found.gameId]?.let { return@withContext ResolveResult.Ok(it) }
            val progress = fetchGameProgress(found.key, found.user, found.gameId)
                ?: return@withContext ResolveResult.NetworkError
            cacheProgress(progress)
            synchronized(this@RetroAchievements) {
                lastPullAtMsByGame[found.gameId] = System.currentTimeMillis()
            }
            ResolveResult.Ok(progress)
        }

    // ---- 0.5.6 item 4: exit-refresh ----

    /**
     * Minimum gap between RA progress pulls (Chris's buffer): an
     * emulator exit asks for a re-pull, but exits inside this window
     * coalesce into at most ONE pull, so close -> reopen -> close
     * can never double-call the RA API. 45 s sits inside his
     * 30-60 s window. The manual refresh button bypasses the gap
     * (it is the fallback), never the in-flight coalesce.
     */
    const val MIN_PULL_GAP_MS: Long = 45_000L

    /**
     * Last progress pull per RA game id (guarded by
     * synchronized(this)). Per-game, not global: the buffer exists
     * so close -> reopen -> close of the SAME game costs one pull,
     * but a resolve fetch for some other game (a home widget
     * resolving on the exit composition) must not swallow the
     * exit pull for the game that just closed (Dec 13: NFS
     * Underground exit produced no pull, no toast).
     */
    private val lastPullAtMsByGame = mutableMapOf<Int, Long>()

    @Volatile
    private var pullInFlight: Boolean = false

    /**
     * The outcome of one [refreshProgress] call. [pulled] is false
     * when the buffer coalesced the request (a pull already ran
     * inside [MIN_PULL_GAP_MS] or is in flight) — [progress] then
     * carries the cached copy when there is one. [newlyUnlocked]
     * is what this pull found that RiftPoints had not already
     * awarded; [pointsAwarded] is what it paid for them.
     */
    data class RaRefreshResult(
        val progress: RaGameProgress?,
        val newlyUnlocked: List<RaAchievement>,
        val pointsAwarded: Int,
        val pulled: Boolean,
    )

    /**
     * Re-pull [game]'s RA progress NOW, bypassing the progress
     * cache — the fix for unlocks only appearing after a
     * logout/login (the cache was only ever filled on resolve and
     * never re-pulled). Called when an emulator session ends (the
     * emulator is what talks to RA, so exit is when a fresh unlock
     * exists server-side) and by the Achievements tab's manual
     * refresh button ([force] = true).
     *
     * Buffer semantics: exit-triggered calls ([force] = false)
     * coalesce per game — if a pull is in flight or this game's
     * last pull landed inside [MIN_PULL_GAP_MS], no API call is
     * made. A coalesced call still diffs the cached progress
     * against the awarded set and pays/toasts anything new in
     * it: when a resolve fetch landed seconds earlier (home
     * widgets resolve on the exit composition), the cache is
     * already fresh, and returning an empty diff would silently
     * eat the unlock's toast (Dec 13 NFS Underground). Newly
     * found unlocks are paid Rift points exactly once via
     * [RiftPoints.award] (persisted ID set; repeat pulls pay 0,
     * and toast dedupe keys stop a second celebration). Returns
     * null when the game cannot resolve (signed out,
     * unsupported, no set) or the pull itself failed.
     *
     * Every decision lands in logcat under RiftRaRefresh so a
     * retest names the exact step that failed.
     */
    suspend fun refreshProgress(
        context: Context,
        game: GameEntry,
        force: Boolean = false,
    ): RaRefreshResult? = withContext(Dispatchers.IO) {
        val lookup = lookupGameId(context, game)
        if (lookup is IdLookup.Failed) {
            Log.i(RA_REFRESH_TAG, "refresh ${game.title} lookup failed: ${lookup.result}")
            return@withContext null
        }
        val found = lookup as IdLookup.Found
        val coalesceReason: String? = synchronized(this@RetroAchievements) {
            when {
                pullInFlight -> "pull in flight"
                !force -> {
                    val sinceLast = System.currentTimeMillis() -
                        (lastPullAtMsByGame[found.gameId] ?: 0L)
                    if (sinceLast < MIN_PULL_GAP_MS) {
                        "gap ${MIN_PULL_GAP_MS - sinceLast}ms remaining"
                    } else {
                        pullInFlight = true
                        null
                    }
                }
                else -> {
                    pullInFlight = true
                    null
                }
            }
        }
        if (coalesceReason != null) {
            val cached = progressCache[found.gameId]
            if (cached == null) {
                Log.i(RA_REFRESH_TAG, "refresh ${game.title} gameId=${found.gameId} coalesced ($coalesceReason), no cache to diff")
                return@withContext RaRefreshResult(null, emptyList(), 0, pulled = false)
            }
            val awardedBefore = RiftPoints.awardedIds(context, found.user)
            val newly = cached.achievements.filter { it.unlocked && it.id !in awardedBefore }
            val points = if (newly.isEmpty()) 0 else RiftPoints.award(context, found.user, cached)
            Log.i(RA_REFRESH_TAG, "refresh ${game.title} gameId=${found.gameId} coalesced ($coalesceReason), cache diff newly=${newly.size} points=$points")
            return@withContext RaRefreshResult(cached, newly, points, pulled = false)
        }
        try {
            Log.i(RA_REFRESH_TAG, "refresh ${game.title} gameId=${found.gameId} pull fired force=$force")
            val awardedBefore = RiftPoints.awardedIds(context, found.user)
            val fresh = fetchGameProgress(found.key, found.user, found.gameId)
            if (fresh == null) {
                Log.i(RA_REFRESH_TAG, "refresh ${game.title} gameId=${found.gameId} pull failed (network/parse)")
                return@withContext null
            }
            synchronized(this@RetroAchievements) {
                lastPullAtMsByGame[found.gameId] = System.currentTimeMillis()
            }
            cacheProgress(fresh)
            val newly = fresh.achievements.filter { it.unlocked && it.id !in awardedBefore }
            val points = RiftPoints.award(context, found.user, fresh)
            Log.i(TAG, "RA refresh ${game.title} gameId=${found.gameId} newly=${newly.size} points=$points")
            Log.i(RA_REFRESH_TAG, "refresh ${game.title} gameId=${found.gameId} pull ok newly=${newly.size} points=$points")
            RaRefreshResult(fresh, newly, points, pulled = true)
        } finally {
            synchronized(this@RetroAchievements) { pullInFlight = false }
        }
    }

    /**
     * True when [earnedDate] (RA's "yyyy-MM-dd HH:mm:ss" shape)
     * falls inside the last [windowMs] — the exit-refresh toast
     * only celebrates unlocks earned in this session's window, so
     * the one-time retroactive award of a long history never
     * fires a toast storm. Unparseable dates count as not recent.
     *
     * RA timestamps are UTC. The first version of this gate
     * parsed them as device-local time, which put a just-earned
     * unlock hours in the future on any negative-offset timezone
     * (Chris's Odin: UTC-8) and silently suppressed every
     * same-day toast. Parse as UTC, with a 10-minute tolerance
     * for clock skew between the device and RA's servers.
     */
    fun earnedRecently(earnedDate: String?, windowMs: Long = 48L * 60 * 60 * 1000): Boolean {
        val date = earnedDate?.takeIf { it.isNotBlank() } ?: return false
        val parsed = runCatching {
            // RA sends both "2026-12-09 21:04:00" and ISO "T"
            // shapes depending on endpoint; normalize to ISO.
            java.time.LocalDateTime.parse(date.take(19).replace(' ', 'T'))
                .toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
        }.getOrNull() ?: return false
        return System.currentTimeMillis() - parsed in -600_000L..windowMs
    }

    // ---- 0.5.6: next-unlock widget support ----

    /** Account totals from API_GetUserSummary (the sign-in call). */
    data class RaUserSummary(
        val totalPoints: Int? = null,
        val rank: Int? = null
    )

    @Volatile
    private var summaryCache: RaUserSummary? = null

    @Volatile
    private var summaryCacheAtMs: Long = 0L

    /**
     * The signed-in user's TotalPoints / Rank from
     * API_GetUserSummary — the same endpoint [signIn] validates
     * against, parsed for the two fields the next-unlock widget
     * shows. Cached in memory for 30 minutes so the widget never
     * hammers the RA API; returns the stale copy (or null) when a
     * refresh fails. Rank arrives as a number or a numeric string
     * depending on the account, so both shapes parse.
     */
    suspend fun userSummary(context: Context): RaUserSummary? =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            summaryCache?.let {
                if (now - summaryCacheAtMs < 30 * 60_000L) return@withContext it
            }
            val creds = loadCredentials(context) ?: return@withContext null
            val (user, key) = creds
            val result = get(
                "$BASE/API_GetUserSummary.php?z=${encode(user)}&y=${encode(key)}&u=${encode(user)}"
            )
            val body = (result as? GetResult.Ok)?.body ?: return@withContext summaryCache
            val parsed = runCatching {
                val obj = JSONObject(body)
                val points = obj.optInt("TotalPoints", -1).takeIf { it >= 0 }
                val rank = obj.optInt("Rank", -1).takeIf { it > 0 }
                    ?: obj.optString("Rank").toIntOrNull()?.takeIf { it > 0 }
                RaUserSummary(totalPoints = points, rank = rank)
            }.getOrNull() ?: return@withContext summaryCache
            summaryCache = parsed
            summaryCacheAtMs = now
            parsed
        }

    /**
     * Resolves every RA-capable game in [games] in order, reporting
     * each result as it lands — Loading first, then the real
     * result. This is the Achievements tab's own loop, shared so
     * the tab, the points widget and the next-unlock widget all
     * read through the one [resolveGame] path (and its caches)
     * instead of growing a second fetch cadence.
     */
    suspend fun resolveMatched(
        context: Context,
        games: List<GameEntry>,
        onEach: (GameEntry, ResolveResult) -> Unit
    ) {
        val raGames = games.filter {
            RA_CONSOLE_IDS.containsKey(it.system) && it.fileUri != null
        }
        for (game in raGames) {
            onEach(game, ResolveResult.Loading)
            onEach(game, resolveGame(context, game))
        }
    }

    /** Matched (game, progress) pairs only, via [resolveMatched]. */
    suspend fun matchedProgress(
        context: Context,
        games: List<GameEntry>
    ): List<Pair<GameEntry, RaGameProgress>> {
        val matched = mutableListOf<Pair<GameEntry, RaGameProgress>>()
        resolveMatched(context, games) { game, result ->
            if (result is ResolveResult.Ok) matched += game to result.progress
        }
        return matched
    }

    /** One game's closest unearned achievement (see [closestUnlock]). */
    data class RaNextUnlock(
        val game: GameEntry,
        val progress: RaGameProgress,
        val achievement: RaAchievement
    )

    /**
     * The next unlock to chase. Heuristic: among matched games
     * that still have an unearned achievement, take the game with
     * the highest completion fraction (unlocked / set size; ties
     * go to the most recently played), then that game's unearned
     * achievement with the lowest display order — the next one in
     * the set's own order — breaking ties toward the higher
     * NumAwarded (more players have it, so it is the easier get).
     * Null when every matched set is complete (or none matched).
     */
    fun closestUnlock(
        matched: List<Pair<GameEntry, RaGameProgress>>,
        lastPlayedMs: (String) -> Long
    ): RaNextUnlock? = closestUnlocks(matched, lastPlayedMs, limit = 1).firstOrNull()

    /**
     * The ranked next-unlock list (home refresh, Dec 19, 2026):
     * the [closestUnlock] ranking extended across games — games
     * ordered closest-first (highest completion fraction, ties
     * to the most recently played), each contributing its next
     * unearned achievement (lowest display order, ties to the
     * higher NumAwarded). The first entry is exactly
     * [closestUnlock]. One entry per game, at most [limit].
     */
    fun closestUnlocks(
        matched: List<Pair<GameEntry, RaGameProgress>>,
        lastPlayedMs: (String) -> Long,
        limit: Int
    ): List<RaNextUnlock> {
        if (limit <= 0) return emptyList()
        val candidates = matched.filter { (_, progress) ->
            progress.achievements.isNotEmpty() &&
                progress.achievements.any { !it.unlocked }
        }
        if (candidates.isEmpty()) return emptyList()
        val rankedGames = candidates.sortedWith(
            compareByDescending<Pair<GameEntry, RaGameProgress>> { pair ->
                pair.second.unlockedCount.toFloat() /
                    pair.second.achievements.size.toFloat()
            }.thenByDescending { pair -> lastPlayedMs(pair.first.id) }
        )
        return rankedGames.mapNotNull { (game, progress) ->
            val next = progress.achievements
                .filter { !it.unlocked }
                .sortedWith(
                    compareBy<RaAchievement> { it.displayOrder }
                        .thenByDescending { it.numAwarded }
                        .thenBy { it.id }
                )
                .firstOrNull() ?: return@mapNotNull null
            RaNextUnlock(game, progress, next)
        }.take(limit)
    }

    /** Earned dates as calendar days (the date part of DateEarned). */
    fun earnedDays(progress: List<RaGameProgress>): Set<java.time.LocalDate> =
        progress.flatMap { it.achievements }
            .filter { it.unlocked }
            .mapNotNull { ach ->
                ach.earnedDate?.take(10)?.let { raw ->
                    runCatching { java.time.LocalDate.parse(raw) }.getOrNull()
                }
            }
            .toSet()

    /**
     * Consecutive days with at least one unlock, ending today —
     * or yesterday, so a streak is not called broken before the
     * day is over. 0 when neither today nor yesterday has one.
     */
    fun unlockStreakDays(
        days: Set<java.time.LocalDate>,
        today: java.time.LocalDate = java.time.LocalDate.now()
    ): Int {
        var cursor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * "2h ago" / "3d ago" for the most recent unlock across
     * [progress], or null when nothing is unlocked yet. DateEarned
     * is an ISO-ish timestamp; when only the date parses, the
     * label falls back to whole days ("today", "yesterday").
     */
    fun lastUnlockAgoLabel(
        progress: List<RaGameProgress>,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        val stamps = progress.flatMap { it.achievements }
            .filter { it.unlocked }
            .mapNotNull { it.earnedDate?.takeIf { raw -> raw.isNotBlank() } }
        if (stamps.isEmpty()) return null
        val latestMs = stamps.mapNotNull { raw ->
            runCatching {
                val cleaned = raw.trim().replace(' ', 'T').take(19)
                java.time.LocalDateTime.parse(cleaned)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli()
            }.getOrNull()
        }.maxOrNull()
        if (latestMs != null) {
            val mins = (nowMs - latestMs) / 60_000L
            return when {
                mins < 1 -> "just now"
                mins < 60 -> "${mins}m ago"
                mins < 60 * 24 -> "${mins / 60}h ago"
                else -> "${mins / (60 * 24)}d ago"
            }
        }
        val latestDay = stamps.mapNotNull { raw ->
            runCatching { java.time.LocalDate.parse(raw.take(10)) }.getOrNull()
        }.maxOrNull() ?: return null
        val days = java.time.temporal.ChronoUnit.DAYS.between(
            latestDay, java.time.LocalDate.now()
        )
        return when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            else -> "${days}d ago"
        }
    }

    /** Badge art URL — the same media path the Achievements tab loads. */
    fun badgeUrl(badgeName: String?, unlocked: Boolean): String? {
        val name = badgeName?.takeIf { it.isNotBlank() } ?: return null
        val key = if (unlocked) name else name + "_lock"
        return "https://media.retroachievements.org/Badge/$key.png"
    }

    /**
     * One console's game list: hash → RA game ID plus the title
     * index the name-match fallback uses. Titles come from the same
     * API_GetGameList response (each game carries "Title") — no
     * extra request.
     */
    private data class RaGameList(
        val byHash: Map<String, Int>,
        val titles: RaTitles,
    )

    /**
     * The console's game list as hash → RA game ID. Fetched once per
     * process per console (the docs warn these responses can be huge,
     * so they are never re-fetched in a session). Returns null when
     * the list could not be loaded at all.
     */
    private fun fetchGameList(apiKey: String, consoleId: Int): RaGameList? {
        val result = get(
            "$BASE/API_GetGameList.php?y=${encode(apiKey)}&i=$consoleId&f=1&h=1",
            readTimeoutMs = 60_000,
        )
        val body = (result as? GetResult.Ok)?.body ?: return null
        return runCatching {
            val byHash = mutableMapOf<String, Int>()
            val rawTitles = mutableListOf<Pair<String, Int>>()
            // RAWeb answers a JSON array of games; tolerate an object
            // keyed by game ID too (same fields either way).
            val games: List<JSONObject> = if (body.trimStart().startsWith("[")) {
                val arr = JSONArray(body)
                List(arr.length()) { arr.optJSONObject(it) }.filterNotNull()
            } else {
                val obj = JSONObject(body)
                obj.keys().asSequence().mapNotNull { obj.optJSONObject(it) }.toList()
            }
            for (game in games) {
                val id = game.optInt("ID", -1)
                if (id < 0) continue
                val title = game.optString("Title")
                // Subsets ("Game [Subset - X]") are extra achievement
                // packs for the same ROM: they share the base game's
                // hashes, and the list arrives title-sorted (base
                // first), so a plain assignment would let the subset
                // overwrite the base game's hash mapping and the
                // Achievements tab would show the subset's set. A
                // base game always wins its hashes; a subset only
                // fills a hash no base game claimed.
                val isSubset = title.contains("[Subset", ignoreCase = true)
                if (title.isNotBlank()) rawTitles += title to id
                val hashes = game.optJSONArray("Hashes") ?: continue
                for (i in 0 until hashes.length()) {
                    // The API returns Hashes as plain MD5 strings, not
                    // objects — accept both shapes (objects defensively).
                    val md5 = when (val h = hashes.opt(i)) {
                        is String -> h
                        is JSONObject -> h.optString("MD5")
                        else -> ""
                    }.trim()
                    if (md5.isNotBlank()) {
                        val key = md5.lowercase()
                        if (!isSubset) byHash[key] = id
                        else byHash.putIfAbsent(key, id)
                    }
                }
            }
            if (byHash.isEmpty()) {
                Log.w(TAG, "RA game list for console $consoleId came back empty")
            }
            Log.i(TAG, "RA game list for console $consoleId: ${byHash.size} hashes, ${rawTitles.size} titles")
            RaGameList(byHash, buildRaTitles(rawTitles))
        }.onFailure { Log.w(TAG, "could not parse RA game list: ${it.message}") }.getOrNull()
    }

    // ---- title fallback (Cocoon-style name match) ----

    /**
     * Builds the title index from the raw (title, id) pairs of one
     * console's game list. Subset entries ("Game [Subset - X]")
     * are skipped first — they share the base game's normalized
     * title (their "[...]" tag strips away) and used to mark it
     * ambiguous, so the base game could never match. A normalized
     * title claimed by two different remaining games is still
     * ambiguous and is never matched — the fallback only ever
     * applies on a unique match.
     */
    private fun buildRaTitles(rawTitles: List<Pair<String, Int>>): RaTitles {
        val byTitle = mutableMapOf<String, Int>()
        val ambiguous = mutableSetOf<String>()
        val byBase = mutableMapOf<String, Int>()
        val ambiguousBase = mutableSetOf<String>()
        for ((raw, id) in rawTitles) {
            // Subsets are extra achievement packs for the same ROM,
            // not separate games — the fallback only ever matches
            // base games (see above).
            if (raw.contains("[Subset", ignoreCase = true)) continue
            val norm = normalizeRaTitle(raw)
            if (norm.isBlank()) continue
            if (norm !in ambiguous) {
                val prev = byTitle[norm]
                if (prev == null) byTitle[norm] = id
                else if (prev != id) { byTitle.remove(norm); ambiguous += norm }
            }
            val base = normalizeRaTitle(raw.substringBefore(':'))
            if (base != norm && base.isNotBlank() && base !in ambiguousBase) {
                val prevBase = byBase[base]
                if (prevBase == null) byBase[base] = id
                else if (prevBase != id) { byBase.remove(base); ambiguousBase += base }
            }
        }
        return RaTitles(byTitle, ambiguous, byBase, ambiguousBase)
    }

    /**
     * Normalizes a title for comparison, the same way on both sides:
     * a trailing file extension goes (a display title can still
     * carry one), region/language/version tags in parens and ID tags
     * in brackets go, "&" reads as "and", and all other punctuation
     * (including ":" and trademark marks) becomes a space, so
     * "Midnight Club 3: DUB Edition" and "Midnight Club 3 DUB
     * Edition" compare equal. A leading "The" is noise for matching.
     */
    private fun normalizeRaTitle(raw: String): String {
        var s = raw.trim()
        s = s.replace(
            Regex("(?i)\\.(iso|ciso|cso|rvz|wbfs|wia|chd|bin|cue|gdi|mds|mdf|pbp|zip|7z|rar|nds|3ds|cia|gba|gb|gbc|nes|sfc|smc|snes|n64|z64|v64|md|gen|sms|gg|pce|tg16|ngp|ngc|ws|wsc|a78|fds)$"),
            "",
        )
        s = s.replace(Regex("\\([^)]*\\)"), " ")
        s = s.replace(Regex("\\[[^]]*\\]"), " ")
        s = s.lowercase()
        s = s.replace("&", " and ")
        s = s.replace(Regex("[^a-z0-9 ]"), " ")
        s = s.trim().replace(Regex("\\s+"), " ")
        if (s.startsWith("the ")) s = s.removePrefix("the ")
        return s
    }

    /**
     * Trailing edition/repack phrases that name the same game, not a
     * different one — stripped from the ROM side only when the
     * remainder then matches exactly. Longest first, so "game of
     * the year edition" wins over "edition".
     */
    private val EDITION_SUFFIXES = listOf(
        "game of the year edition", "goty edition", "complete edition",
        "definitive edition", "deluxe edition", "special edition",
        "limited edition", "ultimate edition", "gold edition",
        "platinum edition", "collectors edition", "black edition",
        "platinum hits", "greatest hits", "players choice",
        "game of the year", "edition",
    )

    private fun stripEditionSuffix(normalized: String): String {
        for (suffix in EDITION_SUFFIXES) {
            if (normalized.endsWith(" $suffix")) return normalized.removeSuffix(" $suffix")
        }
        return normalized
    }

    /**
     * The console's title index (memory → disk → network). Null when
     * the titles could not be loaded — the hash path still works, the
     * title fallback just doesn't run this time. A failed network
     * fetch is remembered for the process so an offline device
     * doesn't pay a 60s timeout on every hash-miss game.
     */
    private fun loadTitles(context: Context, apiKey: String, consoleId: Int): RaTitles? {
        titleListCache[consoleId]?.let { return it }
        RaDiskCache.gameTitles(context, consoleId)?.also { titleListCache[consoleId] = it }?.let { return it }
        if (consoleId in titlesFetchFailed) return null
        val fetched = fetchGameList(apiKey, consoleId)?.takeIf { it.byHash.isNotEmpty() }
        if (fetched == null) { titlesFetchFailed += consoleId; return null }
        gameListCache[consoleId] = fetched.byHash
        titleListCache[consoleId] = fetched.titles
        RaDiskCache.putGameList(context, consoleId, fetched.byHash)
        RaDiskCache.putGameTitles(context, consoleId, fetched.titles)
        return fetched.titles
    }

    /**
     * Cocoon-style name match, run only after the hash lookup
     * missed. In order: (1) exact normalized-title match;
     * (2) conservative fuzzy — the ROM title without its subtitle,
     * the RA title without its subtitle, or the ROM title without a
     * trailing edition suffix — each requiring an exact match on the
     * remainder. Returns the game ID only when exactly one distinct
     * game matches across all rules; zero or several candidates
     * means no match (never a guess).
     */
    private fun matchTitleByFallback(romTitle: String, titles: RaTitles): Int? {
        val full = normalizeRaTitle(romTitle)
        if (full.isBlank()) return null
        if (full !in titles.ambiguous) {
            titles.byTitle[full]?.let { return it }
        }
        val candidates = mutableSetOf<Int>()
        val romBase = normalizeRaTitle(romTitle.substringBefore(':'))
        if (romBase != full && romBase.isNotBlank() && romBase !in titles.ambiguous) {
            titles.byTitle[romBase]?.let { candidates += it }
        }
        if (full !in titles.ambiguousBase) {
            titles.byBaseTitle[full]?.let { candidates += it }
        }
        val romEditionless = stripEditionSuffix(full)
        if (romEditionless != full && romEditionless.isNotBlank() && romEditionless !in titles.ambiguous) {
            titles.byTitle[romEditionless]?.let { candidates += it }
        }
        return candidates.singleOrNull()
    }

    /** One game's set + the signed-in user's progress on it. */
    private fun fetchGameProgress(apiKey: String, user: String, gameId: Int): RaGameProgress? {
        val result = get("$BASE/API_GetGameInfoAndUserProgress.php?y=${encode(apiKey)}&u=${encode(user)}&g=$gameId")
        val body = (result as? GetResult.Ok)?.body ?: return null
        return runCatching {
            val obj = JSONObject(body)
            val title = obj.optString("Title")
            val achievementsObj = obj.optJSONObject("Achievements")
            val list = mutableListOf<RaAchievement>()
            if (achievementsObj != null) {
                val keys = achievementsObj.keys().asSequence().toList()
                for (key in keys) {
                    val a = achievementsObj.optJSONObject(key) ?: continue
                    val earned = a.optString("DateEarned").takeIf { a.has("DateEarned") && !a.isNull("DateEarned") }
                    list += RaAchievement(
                        id = a.optInt("ID", key.toIntOrNull() ?: 0),
                        title = a.optString("Title"),
                        description = a.optString("Description"),
                        points = a.optInt("Points", 0),
                        unlocked = !earned.isNullOrBlank(),
                        earnedDate = earned?.takeIf { it.isNotBlank() },
                        badgeName = a.optString("BadgeName").takeIf { it.isNotBlank() },
                        numAwarded = a.optInt("NumAwarded", 0),
                        displayOrder = a.optInt("DisplayOrder", 0),
                    )
                }
            }
            // DisplayOrder is the site's order; fall back to ID.
            // (DateEarned is a plain string here — no parsing needed.)
            RaGameProgress(
                gameId = gameId,
                title = title,
                achievements = list.sortedWith(compareBy({ it.displayOrder }, { it.id })),
                numDistinctPlayers = obj.optInt("NumDistinctPlayers", 0),
            )
        }.onFailure { Log.w(TAG, "could not parse RA game progress: ${it.message}") }.getOrNull()
    }

    // ---- ROM hashing (the RetroAchievements hash) ----

    /**
     * The MD5 RetroAchievements files a ROM under — computed by the
     * official rcheevos hash module ([RaHashNative]) whenever it is
     * available. A hash that matches nothing is a miss, never a
     * wrong game — so an unhandled format simply reports "no set".
     *
     * Two cases stay on the manual path ([md5ForGameLegacy]):
     * - .cso / .ciso images: rcheevos cannot open compressed ISOs;
     *   the manual path decompresses them to exactly the bytes an
     *   ISO would hash, so its result is correct. The same applies
     *   to any file whose CONTENT is a CISO container, whatever its
     *   extension says — renaming a .ciso to .iso does not
     *   decompress it (see [hasCisoMagic]). Note the two CISO
     *   flavors share only the magic: PSP CSO is deflate-compressed,
     *   Dolphin CISO (GameCube/Wii) only drops unused blocks — see
     *   [DolphinCisoAccess].
     * - .rvz images (GameCube): rcheevos has no RVZ reader by
     *   design — the maintainers declined it
     *   (RetroAchievements/rcheevos#356: ".rvz is like .chd, in
     *   which the client is expected to add in custom file
     *   readers"), and no rcheevos version ships one, so updating
     *   the vendored copy cannot fix this. The manual path reads
     *   through [RvzAccess] instead (GameCube only; Wii RVZ is
     *   refused there). The same content rule applies: any file
     *   whose content is an RVZ container takes the manual path,
     *   whatever its extension says (see [hasRvzMagic]).
     * - The native library failed to load: the manual hashers are
     *   the fallback (with their known divergences — see
     *   [md5ForGameLegacy]).
     *
     * Deliberate: when the native module was tried and returned
     * null, there is NO fall-through to the manual path. A null from
     * rcheevos means the file is not hashable by RA's rules (not a
     * disc of this system, a container it cannot open, a missing
     * sibling); a manual hash in that case could only produce a hash
     * RA has never seen — the misleading "no set for this ROM" this
     * change fixes. Such files report HashFailed ("Couldn't read
     * ROM") instead. That covers PS1 .pbp (rcheevos has no PBP path
     * for PS1 — PS1 needs cue/bin) and .chd (no CHD decoder in
     * rcheevos; needs libchdr, a separate job).
     */
    fun md5ForGame(context: Context, game: GameEntry): String? {
        val uriString = game.fileUri ?: return null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val consoleId = RA_CONSOLE_IDS[game.system] ?: return null
        if (RaHashNative.isAvailable) {
            val displayName = queryDisplayName(context, uri)
                ?: runCatching { Uri.decode(uri.lastPathSegment ?: "") }.getOrNull()
                    ?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            val ext = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            // .cso/.ciso/.rvz bypass the native module (see doc above) — and
            // so does any file whose content is a CISO or RVZ container,
            // whatever its extension says. Renaming a .ciso to .iso does
            // not decompress it; rcheevos would read the container's
            // index bytes where it expects the disc magic and fail —
            // and rcheevos has no RVZ reader at all (see [RvzAccess]).
            val isContainer = ext == "cso" || ext == "ciso" || ext == "rvz" ||
                hasCisoMagic(context, uri) || hasRvzMagic(context, uri)
            if (!isContainer) {
                val displayPath = displayPathForNative(uriString, displayName, ext)
                if (displayPath != null) {
                    val nativeHash = runCatching {
                        RaHashNative.generateHash(context, uri, consoleId, displayPath)
                    }.onFailure {
                        Log.w(TAG, "native RA hash failed for ${game.title}: ${it.message}")
                    }.getOrNull()
                    if (nativeHash != null) return nativeHash
                    // Native tried and said no — do not guess with
                    // the manual path (see doc above).
                    Log.i(TAG, "native RA hash returned no hash for ${game.title} (${game.system})")
                    return null
                }
            }
        }
        return md5ForGameLegacy(context, game)
    }

    /**
     * The display path rcheevos sees: the game's document URI,
     * guaranteed to end with the game's real extension. rcheevos
     * checks extensions for disc images and builds sibling paths
     * from this string's directory, so the extension must be
     * visible. SAF tree URIs usually end with the percent-encoded
     * file name (…%2Fgame.cue); when the URI ends in an opaque
     * document id instead, the display name is appended as an extra
     * segment — sibling paths are resolved by file name, so the
     * extra segment is harmless.
     */
    private fun displayPathForNative(uriString: String, displayName: String?, ext: String): String? {
        if (displayName.isNullOrBlank() || ext.isEmpty()) return null
        return if (uriString.endsWith(".$ext", ignoreCase = true)) uriString
        else "$uriString/$displayName"
    }

    /**
     * True when the file starts with the CISO magic — a compressed-ISO
     * container (PSP CSO or Dolphin CISO) that rcheevos cannot open,
     * whatever the file's extension says. Renaming a .ciso to .iso
     * does not decompress it, so the extension alone cannot be
     * trusted to pick the hash path.
     */
    private fun hasCisoMagic(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val head = ByteArray(4)
            var read = 0
            while (read < 4) {
                val n = input.read(head, read, 4 - read)
                if (n < 0) break
                read += n
            }
            read == 4 && head[0] == 'C'.code.toByte() && head[1] == 'I'.code.toByte() &&
                head[2] == 'S'.code.toByte() && head[3] == 'O'.code.toByte()
        } ?: false
    }.getOrDefault(false)

    /**
     * Legacy hand-rolled hashing (B62 cartridge hashers, B65 disc
     * hashers). Kept ONLY as the fallback when the native rcheevos
     * library is unavailable, and for .cso/.ciso images (see
     * [md5ForGame]). Known divergences from the official module —
     * the reason the native path exists:
     * - PC Engine: hashes raw; rcheevos strips a 512-byte header
     *   when size & 512, so headered .pce ROMs hash wrong.
     * - SNES: strips on size % 1024 == 512; rcheevos strips on
     *   size % 8192 == 512, so some headerless ROMs are stripped
     *   wrongly here.
     * - NES: strips only the iNES header, not the 16-byte FDS
     *   header rcheevos also strips.
     * - PS1 .pbp: hashes the whole file; rcheevos has no PBP path
     *   for PS1, so that hash can never match a set.
     * Disc systems do not hash the file at all — they delegate to
     * [md5ForDiscGame], which hashes the identifying parts of the
     * disc image per rcheevos (see the disc-hashing section below).
     */
    private fun md5ForGameLegacy(context: Context, game: GameEntry): String? {
        val uriString = game.fileUri ?: return null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (game.system in DISC_SYSTEMS) {
            return runCatching { md5ForDiscGame(context, uri, game.system) }
                .onFailure { Log.w(TAG, "could not hash ${game.system} disc ${game.title}: ${it.message}") }
                .getOrNull()
        }
        val size = querySize(context, uri)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val digest = MessageDigest.getInstance("MD5")
                when (game.system) {
                    GameSystem.NES -> digestNes(input, digest)
                    GameSystem.SNES -> digestSnes(input, digest, size)
                    GameSystem.N64 -> digestN64(input, digest)
                    else -> digestRaw(input, digest)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        }.onFailure { Log.w(TAG, "could not hash ROM ${game.title}: ${it.message}") }.getOrNull()
    }

    private fun querySize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it >= 0 } else null
        }
    }.getOrNull()

    private fun digestRaw(input: InputStream, digest: MessageDigest) {
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    }

    /** NES: skip the 16-byte iNES header when the file has one. */
    private fun digestNes(input: InputStream, digest: MessageDigest) {
        val head = ByteArray(4)
        val read = input.read(head)
        if (read == 4 && head[0] == 'N'.code.toByte() && head[1] == 'E'.code.toByte() &&
            head[2] == 'S'.code.toByte() && head[3] == 0x1A.toByte()
        ) {
            // iNES header: 16 bytes total, 4 already read.
            var skipped = 0L
            while (skipped < 12) {
                val n = input.skip(12 - skipped)
                if (n <= 0) break
                skipped += n
            }
        } else if (read > 0) {
            digest.update(head, 0, read)
        }
        digestRaw(input, digest)
    }

    /** SNES: skip a 512-byte copier header when size % 1024 == 512. */
    private fun digestSnes(input: InputStream, digest: MessageDigest, size: Long?) {
        if (size != null && size % 1024L == 512L) {
            var skipped = 0L
            while (skipped < 512) {
                val n = input.skip(512 - skipped)
                if (n <= 0) break
                skipped += n
            }
        }
        digestRaw(input, digest)
    }

    /**
     * N64: convert to big-endian. The first 4 bytes say the layout:
     * 80 37 12 40 is .z64 (already big-endian), 37 80 40 12 is .v64
     * (swap each 16-bit pair), 40 12 37 80 is .n64 (reverse each
     * 4-byte word). The transform streams in 4-byte units so large
     * ROMs never sit in memory whole.
     */
    private fun digestN64(input: InputStream, digest: MessageDigest) {
        val head = ByteArray(4)
        val read = input.read(head)
        if (read < 4) {
            if (read > 0) digest.update(head, 0, read)
            return
        }
        val mode = when {
            head[0] == 0x80.toByte() && head[1] == 0x37.toByte() -> 0 // .z64, as-is
            head[0] == 0x37.toByte() && head[1] == 0x80.toByte() -> 1 // .v64, swap pairs
            head[0] == 0x40.toByte() && head[1] == 0x12.toByte() -> 2 // .n64, reverse words
            else -> 0
        }
        val out = ByteArray(4)
        fun emit(b0: Byte, b1: Byte, b2: Byte, b3: Byte) {
            when (mode) {
                0 -> { out[0] = b0; out[1] = b1; out[2] = b2; out[3] = b3 }
                1 -> { out[0] = b1; out[1] = b0; out[2] = b3; out[3] = b2 }
                else -> { out[0] = b3; out[1] = b2; out[2] = b1; out[3] = b0 }
            }
            digest.update(out)
        }
        emit(head[0], head[1], head[2], head[3])
        val buf = ByteArray(8192)
        var carry = ByteArray(0)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            val combined = carry + buf.copyOf(n)
            val whole = (combined.size / 4) * 4
            var i = 0
            while (i < whole) {
                emit(combined[i], combined[i + 1], combined[i + 2], combined[i + 3])
                i += 4
            }
            carry = if (whole < combined.size) combined.copyOfRange(whole, combined.size) else ByteArray(0)
        }
        // A trailing partial word (should not happen for a valid N64
        // ROM) hashes as-is rather than being dropped.
        if (carry.isNotEmpty()) digest.update(carry)
    }

    // ---- disc-image hashing (v0.4.5/B65) ----
    //
    // RetroAchievements identifies disc games by hashing the parts of
    // the disc that identify the game — never the whole image
    // (rcheevos `src/rhash/hash_disc.c`: `rc_hash_psx`, `rc_hash_ps2`,
    // `rc_hash_psp`, `rc_hash_gamecube`, `rc_hash_wii`,
    // `rc_hash_dreamcast`, `rc_hash_sega_cd`; the default CD reader
    // `src/rhash/cdreader.c`; method summaries also on
    // docs.retroachievements.org/developer-docs/game-identification.html).
    //
    // How each system hashes (all MD5, all streamed — a disc image
    // can be gigabytes, so nothing here ever holds more than a few
    // kilobytes plus one decompressed CSO block):
    // - PS1 / PS2: the boot executable named by BOOT= / BOOT2= in
    //   SYSTEM.CNF, with the executable name hashed first (PS1 falls
    //   back to PSX.EXE; a PS-X EXE's size comes from its header).
    // - PSP: PSP_GAME/PARAM.SFO + PSP_GAME/SYSDIR/EBOOT.BIN from the
    //   ISO9660 filesystem; a .pbp hashes whole-file (first 64 MiB).
    // - GameCube / Wii: the disc header + apploader + the 18 main.dol
    //   segments (Wii: per game partition, TMD + encrypted clusters
    //   or the decrypted partition's DOL segments; Update partitions
    //   are skipped).
    // - Dreamcast: the 256-byte IP.BIN header + the boot executable
    //   it names (track 3 of a .gdi, first data track as fallback).
    // - Saturn / Sega CD: the first 512 bytes of sector 0
    //   (magic-checked for "SEGADISCSYSTEM  " / "SEGA SEGASATURN ").
    //
    // Containers: plain ISO (2048-byte sectors) and raw BIN/IMG/MDF
    // (2352/2336/2048-byte sectors, layout probed the way rcheevos
    // probes it) work, as do BIN/CUE (the .cue names the .bin; the
    // scanner lists the .cue as the game) and Dreamcast .gdi (track
    // .bins are siblings). PSP .cso decompresses block-by-block with
    // java.util.zip.Inflater — a CSO is a lossless packing of the ISO,
    // so it hashes exactly like the ISO. GameCube/Wii .ciso is a
    // DIFFERENT format that only shares the "CISO" magic (Dolphin
    // CISO: block size at offset 4, a used-block map, data at 0x8000,
    // nothing compressed — see [DolphinCisoAccess]); the two are told
    // apart by what follows the magic, never by the extension alone.
    // GameCube RVZ decompresses group-by-group through [RvzAccess]
    // (zstd via zstd-jni, plus the RVZ packer's Lagged Fibonacci
    // PRNG) — an RVZ is a lossless packing of the ISO too, so it
    // hashes exactly like the ISO. CHD needs a CHD decoder
    // (Huffman/LZMA/zlib/FLAC) that cannot live in this codebase,
    // Wii RVZ and WBFS need their own container readers, Wii
    // partitions are AES-encrypted (only the ciphertext is hashed —
    // no keys are ever handled), and Dreamcast .cdi is not a format
    // rcheevos reads: all of those come back HashFailed, never a
    // guessed hash. A hash that matches nothing is still
    // NoSet, never a wrong game.
    //
    // Random access goes through openFileDescriptor + FileChannel
    // (SAF document URIs have no usable file path). Sibling files
    // (.bin next to a .cue, track .bins next to a .gdi) are resolved
    // by listing the parent folder through DocumentsContract and
    // matching the display name — never by guessing a path.

    /** rcheevos MAX_BUFFER_SIZE: no single hashed file contributes more than 64 MiB. */
    private const val MAX_HASH_BYTES = 64L * 1024 * 1024

    /** The disc systems this slice hashes. */
    private val DISC_SYSTEMS = setOf(
        GameSystem.PS1, GameSystem.PS2, GameSystem.PSP,
        GameSystem.GAMECUBE, GameSystem.WII, GameSystem.DREAMCAST,
        GameSystem.SATURN, GameSystem.SEGACD,
    )

    /**
     * The RA hash of a disc game, or null when it cannot be hashed
     * (unsupported container, unreadable file, not a disc of this
     * system). Every failure here is a miss, never a guessed game.
     */
    private fun md5ForDiscGame(context: Context, uri: Uri, system: GameSystem): String? {
        val displayName = queryDisplayName(context, uri)
            ?: runCatching { Uri.decode(uri.lastPathSegment ?: "") }.getOrNull()
                ?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: return null
        val ext = displayName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return null
        val digest = MessageDigest.getInstance("MD5")
        val ok = runCatching {
            when (system) {
                GameSystem.PS1 -> digestPsxDisc(context, uri, ext, digest)
                GameSystem.PS2 -> digestPs2Disc(context, uri, ext, digest)
                GameSystem.PSP -> digestPspDisc(context, uri, ext, digest)
                GameSystem.GAMECUBE -> digestGamecubeDisc(context, uri, ext, digest)
                GameSystem.WII -> digestWiiDisc(context, uri, ext, digest)
                GameSystem.DREAMCAST -> digestDreamcastDisc(context, uri, ext, digest)
                GameSystem.SATURN, GameSystem.SEGACD -> digestSegaCdDisc(context, uri, ext, digest)
                else -> false
            }
        }.onFailure { Log.w(TAG, "could not hash $system disc ($ext): ${it.message}") }.getOrDefault(false)
        if (!ok) return null
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    /**
     * Minimal random-access view over a file: read [len] bytes at
     * absolute offset [offset]. Returns bytes read, or -1 at EOF.
     */
    private interface RandomAccess : Closeable {
        val size: Long
        fun readAt(offset: Long, dst: ByteArray, dstOff: Int, len: Int): Int
    }

    /** A [RandomAccess] over a seekable FileChannel. */
    private class ChannelAccess(pfd: ParcelFileDescriptor) : RandomAccess {
        private val pfd = pfd
        private val channel = FileInputStream(pfd.fileDescriptor).channel

        override val size: Long
            get() = runCatching { channel.size() }.getOrDefault(-1L)

        override fun readAt(offset: Long, dst: ByteArray, dstOff: Int, len: Int): Int {
            if (offset < 0 || len <= 0) return -1
            val buf = ByteBuffer.wrap(dst, dstOff, len)
            var total = 0
            var pos = offset
            while (buf.hasRemaining()) {
                val n = runCatching { channel.read(buf, pos) }.getOrNull() ?: break
                if (n <= 0) break
                total += n
                pos += n
            }
            return if (total == 0) -1 else total
        }

        override fun close() {
            runCatching { channel.close() }
            runCatching { pfd.close() }
        }
    }

    /**
     * Random-access view over a CISO/CSO file (PPSSPP's
     * `CISOFileBlockDevice`: 0x18-byte little-endian header, a u32
     * index table, raw-deflate blocks of 2048 bytes). Decompressing
     * reproduces the plain ISO byte-for-byte, so a hash computed
     * through this view is the same as for the uncompressed image.
     * ZSO ("ZISO", LZ4 blocks) is not supported. Blocks decompress
     * on demand with a one-block cache and the index is read on
     * demand too, so a multi-gigabyte image never sits in memory.
     */
    private class CsoAccess(private val inner: RandomAccess) : RandomAccess {
        private var blockSize = 0L
        private var totalBytes = 0L
        private var indexShift = 0
        private var numBlocks = 0L
        private var opened = false

        private var cachedBlock = -1L
        private var cachedData: ByteArray? = null

        override val size: Long get() = totalBytes

        /** Parses the CISO header; false when this is not a CSO this reader handles. */
        fun open(): Boolean {
            val hdr = ByteArray(0x18)
            if (!readFully(inner, 0, hdr)) return false
            if (!isCisoMagic(hdr)) return false
            if ((hdr[0x14].toInt() and 0xFF) > 1) return false // PPSSPP refuses version > 1
            val bs = le32(hdr, 0x10)
            if (bs != 2048L) return false // PPSSPP requires 0x800 blocks
            val total = le64(hdr, 0x08)
            if (total <= 0) return false
            blockSize = bs
            totalBytes = total
            indexShift = hdr[0x15].toInt() and 0xFF
            numBlocks = (total + bs - 1) / bs
            opened = true
            return true
        }

        override fun readAt(offset: Long, dst: ByteArray, dstOff: Int, len: Int): Int {
            if (!opened || offset < 0 || len <= 0 || offset >= totalBytes) return -1
            var total = 0
            var pos = offset
            var out = dstOff
            var remaining = min(len.toLong(), totalBytes - offset).toInt()
            while (remaining > 0) {
                val block = pos / blockSize
                val blockOff = (pos % blockSize).toInt()
                val data = readBlock(block) ?: break
                val avail = data.size - blockOff
                if (avail <= 0) break
                val take = min(remaining, avail)
                data.copyInto(dst, out, blockOff, blockOff + take)
                total += take
                pos += take
                out += take
                remaining -= take
            }
            return if (total == 0) -1 else total
        }

        override fun close() = inner.close()

        private fun readBlock(block: Long): ByteArray? {
            if (block == cachedBlock) return cachedData
            if (block < 0 || block >= numBlocks) return null
            val idx = ByteArray(8)
            if (!readFully(inner, 0x18 + block * 4, idx)) return null
            val raw0 = le32(idx, 0)
            val raw1 = le32(idx, 4)
            val plain = (raw0 and 0x80000000L) != 0L
            val start = (raw0 and 0x7FFFFFFFL) shl indexShift
            val end = (raw1 and 0x7FFFFFFFL) shl indexShift
            if (end < start) return null
            val out = ByteArray(blockSize.toInt())
            if (plain) {
                val want = min((end - start).toInt(), blockSize.toInt())
                if (want <= 0) return null
                if (!readFully(inner, start, out, want)) return null
            } else {
                val compLen = (end - start).toInt()
                if (compLen <= 0) return null
                val comp = ByteArray(compLen)
                if (!readFully(inner, start, comp)) return null
                // CSO blocks are raw deflate (no zlib header).
                val inflater = Inflater(true)
                try {
                    inflater.setInput(comp)
                    var filled = 0
                    while (filled < out.size && !inflater.finished()) {
                        val n = inflater.inflate(out, filled, out.size - filled)
                        if (n <= 0) break
                        filled += n
                    }
                    if (filled == 0) return null
                } catch (e: DataFormatException) {
                    Log.w(TAG, "CSO block failed to inflate: ${e.message}")
                    return null
                } finally {
                    inflater.end()
                }
            }
            cachedBlock = block
            cachedData = out
            return out
        }

        private fun readFully(access: RandomAccess, offset: Long, dst: ByteArray): Boolean =
            readFully(access, offset, dst, dst.size)

        private fun readFully(access: RandomAccess, offset: Long, dst: ByteArray, len: Int): Boolean {
            var total = 0
            while (total < len) {
                val n = access.readAt(offset + total, dst, total, len - total)
                if (n <= 0) return false
                total += n
            }
            return true
        }

        private fun le32(b: ByteArray, off: Int): Long =
            (b[off].toInt() and 0xFF).toLong() or
                ((b[off + 1].toInt() and 0xFF).toLong() shl 8) or
                ((b[off + 2].toInt() and 0xFF).toLong() shl 16) or
                ((b[off + 3].toInt() and 0xFF).toLong() shl 24)

        private fun le64(b: ByteArray, off: Int): Long = le32(b, off) or (le32(b, off + 4) shl 32)

        private fun isCisoMagic(hdr: ByteArray): Boolean =
            hdr[0] == 'C'.code.toByte() && hdr[1] == 'I'.code.toByte() &&
                hdr[2] == 'S'.code.toByte() && hdr[3] == 'O'.code.toByte()
    }

    /**
     * Random-access view over a Dolphin CISO file (GameCube/Wii .ciso
     * as Dolphin writes/reads it). NOT the PSP CSO format — the two
     * share the "CISO" magic and nothing else. Dolphin's layout
     * (dolphin-emu CISOBlob.h/.cpp): a 0x8000-byte header — magic
     * "CISO", a u32 little-endian block size at offset 4, then a
     * 0x7FF8-byte map at offset 8 where map[i] is 1 when block i of
     * the disc is present. Present blocks follow back to back from
     * 0x8000, in map order; absent blocks read as zeros. Nothing is
     * compressed — the format only drops unused blocks. The reported
     * size is 0x7FF8 * block_size (an upper bound; reads past the
     * last present block are zeros).
     */
    private class DolphinCisoAccess(private val inner: RandomAccess) : RandomAccess {
        private var blockSize = 0L
        private var totalBytes = 0L
        private var opened = false
        /** blockOrdinal[i] >= 0: file ordinal of present block i; -1 when absent. */
        private var blockOrdinal = IntArray(0)

        override val size: Long get() = totalBytes

        /** Parses the Dolphin CISO header; false when this is not one. */
        fun open(): Boolean {
            val hdr = ByteArray(0x8000)
            if (!readExact(inner, 0, 0x8000, hdr)) return false
            if (!(hdr[0] == 'C'.code.toByte() && hdr[1] == 'I'.code.toByte() &&
                    hdr[2] == 'S'.code.toByte() && hdr[3] == 'O'.code.toByte())) return false
            val bs = u32le(hdr, 4)
            // A block size is a power of two, at least one sector.
            if (bs < 2048L || bs > (1L shl 26) || bs and (bs - 1) != 0L) return false
            blockSize = bs
            totalBytes = 0x7FF8L * bs
            val ordinal = IntArray(0x7FF8) { -1 }
            var next = 0
            for (i in 0 until 0x7FF8) {
                if (hdr[8 + i].toInt() and 0xFF == 1) {
                    ordinal[i] = next++
                }
            }
            blockOrdinal = ordinal
            opened = true
            return true
        }

        override fun readAt(offset: Long, dst: ByteArray, dstOff: Int, len: Int): Int {
            if (!opened || offset < 0 || len <= 0 || offset >= totalBytes) return -1
            var total = 0
            var pos = offset
            var out = dstOff
            var remaining = min(len.toLong(), totalBytes - offset).toInt()
            while (remaining > 0) {
                val block = pos / blockSize
                val blockOff = (pos % blockSize).toInt()
                val take = min(remaining, (blockSize - blockOff).toInt())
                var got: Int
                if (block >= 0x7FF8L || blockOrdinal[block.toInt()] < 0) {
                    // Absent block (or past the map): zeros.
                    dst.fill(0, out, out + take)
                    got = take
                } else {
                    val fileOff = 0x8000L + blockOrdinal[block.toInt()] * blockSize + blockOff
                    val n = inner.readAt(fileOff, dst, out, take)
                    if (n <= 0) break
                    got = n
                }
                total += got
                pos += got
                out += got
                remaining -= got
            }
            return if (total == 0) -1 else total
        }

        override fun close() = inner.close()
    }

    // ---- RVZ (Dolphin compressed GameCube/Wii discs) ----

    /** True when the file at [uri] starts with the RVZ magic "RVZ\x01". */
    private fun hasRvzMagic(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val head = ByteArray(4)
                var filled = 0
                while (filled < head.size) {
                    val n = stream.read(head, filled, head.size - filled)
                    if (n <= 0) break
                    filled += n
                }
                filled == 4 && head[0] == 'R'.code.toByte() && head[1] == 'V'.code.toByte() &&
                    head[2] == 'Z'.code.toByte() && head[3] == 0x01.toByte()
            } ?: false
        }.getOrDefault(false)
    }

    /** True when an open [RandomAccess] starts with the RVZ magic. */
    private fun startsWithRvzMagic(access: RandomAccess): Boolean {
        val head = ByteArray(4)
        return readExact(access, 0, 4, head) &&
            head[0] == 'R'.code.toByte() && head[1] == 'V'.code.toByte() &&
            head[2] == 'Z'.code.toByte() && head[3] == 0x01.toByte()
    }

    private class RvzAccess(private val inner: RandomAccess) : RandomAccess {
        private var compression = -1 // 0 = None, 5 = Zstd
        private var chunkSize = 0L
        private var isoSize = 0L
        private var discHeader = ByteArray(0x80)
        private var rawEntries = listOf<RvzRawEntry>()
        private var groupEntries = listOf<RvzGroupEntry>()
        private var opened = false

        private var cachedGroup = -1L
        private var cachedData: ByteArray? = null

        override val size: Long get() = isoSize

        private data class RvzRawEntry(
            val dataOffset: Long,
            val dataSize: Long,
            val groupIndex: Long,
            val groupCount: Long,
        )

        private data class RvzGroupEntry(
            /** File offset of the stored group data. */
            val fileOffset: Long,
            /** True when the group is stored with the file's compression method. */
            val compressed: Boolean,
            /** Stored size in the file (0 = the whole group is zeros). */
            val storedSize: Int,
            /** Size after decompression but before RVZ unpacking (0 = no packing). */
            val packedSize: Long,
        )

        companion object {
            private const val SECTOR_SIZE = 0x8000L
            private const val HEADER_1_SIZE = 0x48
            private const val HEADER_2_MIN_SIZE = 0xDC - 7
            private const val HEADER_2_MAX_SIZE = 0xDC
            private const val RVZ_VERSION = 0x01000000L
            private const val RVZ_VERSION_READ_COMPATIBLE = 0x00030000L
            private const val MAX_CHUNK_SIZE = 16L * 1024 * 1024
            private const val MAX_TABLE_SIZE = 64L * 1024 * 1024
            private const val MAX_ENTRIES = 1_000_000
        }

        /**
         * Parses the RVZ headers and entry tables; false when the
         * file is not a supported RVZ. Takes no ownership of
         * [inner] on failure — the caller closes it.
         */
        fun open(): Boolean {
            if (opened) return true
            // Header 1.
            val h1 = ByteArray(HEADER_1_SIZE)
            if (!readFully(inner, 0, h1)) return false
            if (h1[0] != 'R'.code.toByte() || h1[1] != 'V'.code.toByte() ||
                h1[2] != 'Z'.code.toByte() || h1[3] != 0x01.toByte()
            ) {
                return false
            }
            val version = u32be(h1, 4)
            val versionCompatible = u32be(h1, 8)
            if (versionCompatible > RVZ_VERSION || version < RVZ_VERSION_READ_COMPATIBLE) {
                Log.w(TAG, "RVZ version $version (compatible $versionCompatible) not supported")
                return false
            }
            val h2Size = u32be(h1, 12).toInt()
            if (h2Size < HEADER_2_MIN_SIZE || h2Size > HEADER_2_MAX_SIZE) {
                Log.w(TAG, "RVZ header 2 size $h2Size is implausible")
                return false
            }
            val isoFileSize = u64be(h1, 36)
            val wiaFileSize = u64be(h1, 44)
            if (isoFileSize <= 0 || wiaFileSize != inner.size) {
                Log.w(TAG, "RVZ size mismatch: iso=$isoFileSize file=${inner.size} (header claims $wiaFileSize)")
                return false
            }
            // Header 2.
            val h2 = ByteArray(h2Size)
            if (!readFully(inner, HEADER_1_SIZE.toLong(), h2)) return false
            val discType = u32be(h2, 0)
            if (discType == 2L) {
                // Wii RVZ: partition data is stored decrypted without
                // hashes; the RA Wii hash needs the ciphertext.
                Log.i(TAG, "Wii RVZ is not supported (partition data stored decrypted)")
                return false
            }
            if (discType != 1L) {
                Log.w(TAG, "RVZ disc type $discType is not GameCube")
                return false
            }
            val comp = u32be(h2, 4).toInt()
            if (comp != 0 && comp != 5) {
                Log.w(TAG, "RVZ compression type $comp is not supported (only None and Zstd)")
                return false
            }
            val chunk = u32be(h2, 12)
            val chunkOk = (chunk >= SECTOR_SIZE && (chunk and (chunk - 1)) == 0L) ||
                chunk % 0x200000L == 0L
            if (!chunkOk || chunk <= 0 || chunk > MAX_CHUNK_SIZE) {
                Log.w(TAG, "RVZ chunk size $chunk is invalid")
                return false
            }
            discHeader = h2.copyOfRange(16, 16 + 0x80)
            val partitionCount = u32be(h2, 144)
            if (partitionCount != 0L) {
                Log.w(TAG, "RVZ has $partitionCount partition entries; only GameCube (none) is supported")
                return false
            }
            val rawCount = u32be(h2, 180)
            val rawOffset = u64be(h2, 184)
            val rawSize = u32be(h2, 192)
            val groupCount = u32be(h2, 196)
            val groupOffset = u64be(h2, 200)
            val groupSize = u32be(h2, 208)
            if (rawCount <= 0 || rawCount > MAX_ENTRIES || groupCount <= 0 || groupCount > MAX_ENTRIES ||
                rawSize < 0 || rawSize > MAX_TABLE_SIZE || groupSize < 0 || groupSize > MAX_TABLE_SIZE
            ) {
                Log.w(TAG, "RVZ entry tables implausible: raw=$rawCount/$rawSize groups=$groupCount/$groupSize")
                return false
            }
            val rawTable = decompressTable(rawOffset, rawSize, rawCount * 0x18L, comp) ?: return false
            val groupTable = decompressTable(groupOffset, groupSize, groupCount * 0x0CL, comp) ?: return false
            val rawList = ArrayList<RvzRawEntry>(rawCount.toInt())
            for (i in 0 until rawCount.toInt()) {
                val off = i * 0x18
                rawList += RvzRawEntry(
                    dataOffset = u64be(rawTable, off),
                    dataSize = u64be(rawTable, off + 8),
                    groupIndex = u32be(rawTable, off + 16),
                    groupCount = u32be(rawTable, off + 20),
                )
            }
            val groupList = ArrayList<RvzGroupEntry>(groupCount.toInt())
            for (i in 0 until groupCount.toInt()) {
                val off = i * 0x0C
                val dataSize = u32be(groupTable, off + 4)
                groupList += RvzGroupEntry(
                    fileOffset = u32be(groupTable, off).toLong() shl 2,
                    compressed = (dataSize and 0x80000000L) != 0L,
                    storedSize = (dataSize and 0x7FFFFFFFL).toInt(),
                    packedSize = u32be(groupTable, off + 8),
                )
            }
            compression = comp
            chunkSize = chunk
            isoSize = isoFileSize
            rawEntries = rawList
            groupEntries = groupList
            opened = true
            return true
        }

        override fun readAt(offset: Long, dst: ByteArray, dstOff: Int, len: Int): Int {
            if (!opened || offset < 0 || len <= 0 || offset >= isoSize) return -1
            var total = 0
            var pos = offset
            var out = dstOff
            var remaining = min(len.toLong(), isoSize - offset).toInt()
            while (remaining > 0) {
                // Bytes below 0x80 come from the disc header stored in header 2.
                if (pos < 0x80) {
                    val take = min(remaining, (0x80 - pos).toInt())
                    discHeader.copyInto(dst, out, pos.toInt(), pos.toInt() + take)
                    total += take
                    pos += take
                    out += take
                    remaining -= take
                    continue
                }
                // Find the raw data entry covering pos.
                val entry = rawEntries.firstOrNull { e ->
                    pos >= e.dataOffset && pos < e.dataOffset + e.dataSize
                } ?: break
                // Dolphin rounds the entry start down to the sector
                // (0x8000) boundary and extends the size by the same
                // amount — the first entry's data_offset is 0x80 (the
                // header bytes live in header 2), but its groups cover
                // from 0x0.
                val skipped = entry.dataOffset % SECTOR_SIZE
                val adjOffset = entry.dataOffset - skipped
                val adjSize = entry.dataSize + skipped
                val relPos = pos - adjOffset
                val groupInEntry = relPos / chunkSize
                if (groupInEntry >= entry.groupCount) break
                val groupIndex = entry.groupIndex + groupInEntry
                val groupOffsetInData = groupInEntry * chunkSize
                val chunkDecompSize = min(chunkSize, adjSize - groupOffsetInData)
                val inGroup = (pos - adjOffset - groupOffsetInData).toInt()
                val group = readGroup(groupIndex, chunkDecompSize.toInt(), groupOffsetInData) ?: break
                val avail = group.size - inGroup
                if (avail <= 0) break
                val take = min(remaining, avail)
                group.copyInto(dst, out, inGroup, inGroup + take)
                total += take
                pos += take
                out += take
                remaining -= take
            }
            return if (total == 0) -1 else total
        }

        override fun close() = inner.close()

        /**
         * Decompresses group [groupIndex] (and unpacks it when the
         * group is RVZ-packed) into [decompressedSize] bytes.
         * [groupOffsetInData] is the group's offset within its data
         * entry — the RVZ packer seeds its PRNG relative to it.
         */
        private fun readGroup(groupIndex: Long, decompressedSize: Int, groupOffsetInData: Long): ByteArray? {
            if (groupIndex == cachedGroup) return cachedData
            if (groupIndex < 0 || groupIndex >= groupEntries.size) return null
            val entry = groupEntries[groupIndex.toInt()]
            if (entry.storedSize < 0 || entry.storedSize.toLong() > inner.size) return null
            if (entry.packedSize < 0 || entry.packedSize > 2L * decompressedSize + 1024L * 1024) return null
            val out = ByteArray(decompressedSize)
            if (entry.storedSize != 0) {
                val comp = ByteArray(entry.storedSize)
                if (!readFully(inner, entry.fileOffset, comp)) return null
                val packed: ByteArray = if (entry.compressed) {
                    val packedSize = if (entry.packedSize != 0L) entry.packedSize.toInt() else decompressedSize
                    val buf = ByteArray(packedSize)
                    if (!decompressStored(comp, compression, buf)) return null
                    buf
                } else {
                    comp
                }
                if (entry.packedSize != 0L) {
                    if (!unpackRvz(packed, out, groupOffsetInData)) return null
                } else {
                    if (packed.size != decompressedSize) return null
                    packed.copyInto(out)
                }
            }
            // storedSize == 0: the whole group is zeros (out is already zero-filled).
            cachedGroup = groupIndex
            cachedData = out
            return out
        }

        /** Reads a compressed entry table and decompresses it; null on any failure. */
        private fun decompressTable(offset: Long, size: Long, expected: Long, method: Int): ByteArray? {
            if (offset < 0 || size < 0 || size > MAX_TABLE_SIZE || expected < 0 || expected > MAX_TABLE_SIZE) return null
            val comp = ByteArray(size.toInt())
            if (!readFully(inner, offset, comp)) return null
            val out = ByteArray(expected.toInt())
            if (!decompressStored(comp, method, out)) return null
            return out
        }

        /**
         * Decompresses one stored blob: [method] 0 = raw copy, 5 =
         * one zstd frame (zstd-jni). False on any failure —
         * including a missing native zstd library, which must never
         * crash the hash path.
         */
        private fun decompressStored(comp: ByteArray, method: Int, dst: ByteArray): Boolean {
            return when (method) {
                0 -> {
                    if (comp.size != dst.size) {
                        Log.w(TAG, "RVZ uncompressed blob size ${comp.size} != expected ${dst.size}")
                        false
                    } else {
                        comp.copyInto(dst)
                        true
                    }
                }
                5 -> runCatching {
                    Zstd.decompress(dst, comp) == dst.size.toLong()
                }.onFailure {
                    Log.w(TAG, "RVZ zstd decompress failed: ${it.message}")
                }.getOrDefault(false)
                else -> false
            }
        }

        /**
         * Unpacks an RVZ-packed stream (Dolphin docs/WiaAndRvz.md
         * "RVZ packing") into [out]. Each segment starts with a
         * 4-byte big-endian size; the high bit marks a pseudorandom
         * segment (the next 68 bytes are a PRNG seed), otherwise the
         * bytes are literal. False when the stream is truncated or
         * would overflow [out].
         */
        private fun unpackRvz(packed: ByteArray, out: ByteArray, dataOffset: Long): Boolean {
            var inPos = 0
            var outPos = 0
            val prng = RvzPrng()
            while (outPos < out.size) {
                if (inPos + 4 > packed.size) return false
                val sizeRaw = u32be(packed, inPos)
                inPos += 4
                val isJunk = (sizeRaw and 0x80000000L) != 0L
                val size = (sizeRaw and 0x7FFFFFFFL).toInt()
                if (size.toLong() > (out.size - outPos).toLong()) return false
                if (isJunk) {
                    if (inPos + 68 > packed.size) return false
                    val seedWords = IntArray(17) { i -> u32be(packed, inPos + i * 4).toInt() }
                    prng.setSeed(seedWords)
                    inPos += 68
                    prng.forward(dataOffset % SECTOR_SIZE)
                    prng.getBytes(size, out, outPos)
                } else {
                    if (size > packed.size - inPos) return false
                    packed.copyInto(out, outPos, inPos, inPos + size)
                    inPos += size
                }
                outPos += size
            }
            return outPos == out.size
        }

        private fun readFully(access: RandomAccess, offset: Long, dst: ByteArray): Boolean {
            var total = 0
            while (total < dst.size) {
                val n = access.readAt(offset + total, dst, total, dst.size - total)
                if (n <= 0) return false
                total += n
            }
            return true
        }

        private fun u32be(b: ByteArray, off: Int): Long =
            ((b[off].toInt() and 0xFF).toLong() shl 24) or
                ((b[off + 1].toInt() and 0xFF).toLong() shl 16) or
                ((b[off + 2].toInt() and 0xFF).toLong() shl 8) or
                (b[off + 3].toInt() and 0xFF).toLong()

        private fun u64be(b: ByteArray, off: Int): Long =
            (u32be(b, off) shl 32) or u32be(b, off + 4)

        /**
         * Lagged Fibonacci PRNG (Dolphin
         * DiscIO/LaggedFibonacciGenerator): xor, j=32, k=521. The
         * seed is 17 big-endian u32 words; the buffer is filled with
         *   buf[i] = (buf[i-17] << 23) ^ (buf[i-16] >> 9) ^ buf[i-1],
         * then every word is passed through the "shift by 18" fixup
         * and byte-swapped (so output is a plain little-endian
         * memcpy of the buffer), Forward() runs four times, and each
         * Forward() step xors the first 32 words with the words 489
         * ahead and the rest with the words 32 behind — in place,
         * in order, exactly like the C++.
         */
        private class RvzPrng {
            private val buffer = IntArray(521)
            private var position = 0 // byte position within the 521*4-byte cycle

            fun setSeed(seedWords: IntArray) {
                require(seedWords.size == 17)
                for (i in 0 until 17) buffer[i] = seedWords[i]
                for (i in 17 until 521) {
                    buffer[i] = (buffer[i - 17] shl 23) xor (buffer[i - 16] ushr 9) xor buffer[i - 1]
                }
                for (i in 0 until 521) {
                    val x = buffer[i]
                    buffer[i] = swap32((x and 0xFF00FFFF.toInt()) or ((x ushr 2) and 0x00FF0000))
                }
                repeat(4) { forwardStep() }
                position = 0
            }

            /** Advances the state by [bytes] bytes (wraps the 521-word cycle). */
            fun forward(bytes: Long) {
                var p = position.toLong() + bytes
                while (p >= 2084L) {
                    forwardStep()
                    p -= 2084L
                }
                position = p.toInt()
            }

            /** Copies [count] bytes from the generator into [out] at [outOff]. */
            fun getBytes(count: Int, out: ByteArray, outOff: Int) {
                var remaining = count
                var o = outOff
                while (remaining > 0) {
                    val take = min(remaining, 2084 - position)
                    var p = position
                    var n = take
                    while (n > 0) {
                        val word = buffer[p / 4]
                        out[o++] = (word ushr ((p % 4) * 8)).toByte()
                        p++
                        n--
                    }
                    position += take
                    remaining -= take
                    if (position == 2084) {
                        forwardStep()
                        position = 0
                    }
                }
            }

            private fun forwardStep() {
                for (i in 0 until 32) buffer[i] = buffer[i] xor buffer[i + 489]
                for (i in 32 until 521) buffer[i] = buffer[i] xor buffer[i - 32]
            }

            private fun swap32(x: Int): Int =
                ((x and 0xFF) shl 24) or ((x and 0xFF00) shl 8) or
                    ((x ushr 8) and 0xFF00) or ((x ushr 24) and 0xFF)
        }
    }

    /** Fills [dst] with [len] bytes at [offset]; false when the file is short. */
    private fun readExact(access: RandomAccess, offset: Long, len: Int, dst: ByteArray): Boolean {
        var total = 0
        while (total < len) {
            val n = access.readAt(offset + total, dst, total, len - total)
            if (n <= 0) return false
            total += n
        }
        return true
    }

    /**
     * Streams [length] bytes starting at [offset] into [digest] in
     * 8 KiB chunks. A short read (truncated file) hashes what is
     * there and stops — callers that need an exact length check it
     * themselves. Returns the bytes hashed.
     */
    private fun streamRange(access: RandomAccess, offset: Long, length: Long, digest: MessageDigest): Long {
        val buf = ByteArray(8192)
        var remaining = length
        var pos = offset
        var hashed = 0L
        while (remaining > 0) {
            val want = min(remaining, buf.size.toLong()).toInt()
            val n = access.readAt(pos, buf, 0, want)
            if (n <= 0) break
            digest.update(buf, 0, n)
            hashed += n
            pos += n
            remaining -= n
        }
        return hashed
    }

    private fun u16le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u24le(b: ByteArray, off: Int): Long =
        (b[off].toInt() and 0xFF).toLong() or
            ((b[off + 1].toInt() and 0xFF).toLong() shl 8) or
            ((b[off + 2].toInt() and 0xFF).toLong() shl 16)

    private fun u32le(b: ByteArray, off: Int): Long =
        (b[off].toInt() and 0xFF).toLong() or
            ((b[off + 1].toInt() and 0xFF).toLong() shl 8) or
            ((b[off + 2].toInt() and 0xFF).toLong() shl 16) or
            ((b[off + 3].toInt() and 0xFF).toLong() shl 24)

    private fun u32be(b: ByteArray, off: Int): Long =
        ((b[off].toInt() and 0xFF).toLong() shl 24) or
            ((b[off + 1].toInt() and 0xFF).toLong() shl 16) or
            ((b[off + 2].toInt() and 0xFF).toLong() shl 8) or
            (b[off + 3].toInt() and 0xFF).toLong()

    private fun u64be(b: ByteArray, off: Int): Long =
        (u32be(b, off) shl 32) or u32be(b, off + 4)

    private fun u64le(b: ByteArray, off: Int): Long =
        u32le(b, off) or (u32le(b, off + 4) shl 32)

    private fun ByteArray.startsWithAscii(text: String): Boolean {
        if (size < text.length) return false
        for (i in text.indices) if (this[i] != text[i].code.toByte()) return false
        return true
    }

    /**
     * One data track of a CD image, as rcheevos's default CD reader
     * (`cdreader.c`) sees it: logical sectors of 2048 payload bytes,
     * read out of raw [sectorSize]-byte sectors whose payload starts
     * [headerSize] bytes in. [trackFirstSector] is the reader's
     * correction for the track's pregap / MSF addressing — logical
     * sector N lives at file offset
     * `(N - trackFirstSector) * sectorSize + headerSize +
     * fileTrackOffset`. Mirrors `cdreader_read_sector`.
     */
    private class DiscImage(
        private val access: RandomAccess,
        private val sectorSize: Int,
        private val headerSize: Int,
        private val trackFirstSector: Long,
        private val fileTrackOffset: Long,
        private val pregapSectors: Long,
    ) : Closeable {
        /** Logical sector of the track's first data sector (LBA 0). */
        fun firstSector(): Long = trackFirstSector + pregapSectors

        /** Reads up to [len] payload bytes of logical sector [lba]. Returns bytes read (0 on a miss). */
        fun readSector(lba: Long, dst: ByteArray, len: Int): Int {
            val want = min(len, 2048)
            if (want <= 0) return 0
            val fileOff = (lba - trackFirstSector) * sectorSize + headerSize + fileTrackOffset
            if (fileOff < 0) return 0
            return access.readAt(fileOff, dst, 0, want).takeIf { it > 0 } ?: 0
        }

        override fun close() = access.close()
    }

    private data class SectorLayout(
        val sectorSize: Int,
        val headerSize: Int,
        /** MSF-derived first-sector correction, or null to keep the .cue's value. */
        val trackFirstSector: Long?,
    )

    private val SYNC_PATTERN = byteArrayOf(
        0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00,
    )

    private fun isSyncPattern(header: ByteArray): Boolean {
        if (header.size < 12) return false
        for (i in 0 until 12) if (header[i] != SYNC_PATTERN[i]) return false
        return true
    }

    private fun headerHasCd001At(header: ByteArray, off: Int): Boolean {
        if (header.size < off + 5) return false
        return header[off] == 'C'.code.toByte() && header[off + 1] == 'D'.code.toByte() &&
            header[off + 2] == '0'.code.toByte() && header[off + 3] == '0'.code.toByte() &&
            header[off + 4] == '1'.code.toByte()
    }

    /** MSF address (BCD) in a sector header → LBA, per ISO/IEC 10149 (LBA 0 = 00:02:00). */
    private fun msfToLba(header: ByteArray): Long {
        fun bcd(b: Byte): Int {
            val v = b.toInt() and 0xFF
            return (v shr 4) * 10 + (v and 0x0F)
        }
        return ((bcd(header[12]) * 60) + bcd(header[13])) * 75L + bcd(header[14]) - 150
    }

    /**
     * Works out a raw track's sector layout the way
     * `cdreader_determine_sector_size` does: look for the sync pattern
     * + "CD001" at sector 16, trying 2352-, then 2336-, then
     * 2048-byte sectors. [pregapSectors] and [fileTrackOffset] come
     * from the .cue (0 when there is none). Returns null when the
     * layout cannot be determined from the disc itself.
     */
    private fun probeSectorLayout(access: RandomAccess, fileTrackOffset: Long, pregapSectors: Long): SectorLayout? {
        val tocSector = 16 + pregapSectors
        val header = ByteArray(32)
        // 2352-byte sectors (MODE1/2352: 16-byte header, MODE2/2352: 24-byte header)
        if (readExact(access, tocSector * 2352 + fileTrackOffset, 32, header) && isSyncPattern(header)) {
            val headerSize = if (headerHasCd001At(header, 25)) 24 else 16
            return SectorLayout(2352, headerSize, msfToLba(header) - tocSector)
        }
        // 2336-byte sectors (MODE2/2336, no sync block)
        if (readExact(access, tocSector * 2336 + fileTrackOffset, 32, header) && isSyncPattern(header)) {
            val headerSize = if (headerHasCd001At(header, 25)) 24 else 16
            return SectorLayout(2336, headerSize, msfToLba(header) - tocSector)
        }
        // 2048-byte sectors (cooked ISO)
        if (readExact(access, tocSector * 2048 + fileTrackOffset, 32, header) &&
            headerHasCd001At(header, 1)
        ) {
            return SectorLayout(2048, 0, null)
        }
        return null
    }

    /**
     * The layout fallbacks from `cdreader_open_bin` (cue mode) and
     * `cdreader_open_bin_track` (file size): used only when the
     * sector-16 probe finds no sync pattern and no CD001.
     */
    private fun fallbackSectorLayout(access: RandomAccess, mode: String?): SectorLayout? {
        if (mode != null) {
            when (mode) {
                "MODE2/2352" -> return SectorLayout(2352, 24, null)
                "MODE1/2048" -> return SectorLayout(2048, 0, null)
                "MODE2/2336" -> return SectorLayout(2336, 8, null)
                "MODE1/2352" -> return SectorLayout(2352, 16, null)
                // AUDIO tracks carry no filesystem; not a game disc.
            }
        }
        val size = access.size
        if (size < 0) return null
        return when {
            size % 2352 == 0L -> SectorLayout(2352, 24, null)
            size % 2048 == 0L -> SectorLayout(2048, 0, null)
            size % 2336 == 0L -> SectorLayout(2336, 8, null)
            else -> null
        }
    }

    /**
     * Opens [access] as one data track: probes the sector layout,
     * falling back to the .cue's declared mode and then to the file
     * size, exactly like `cdreader_open_bin` / `cdreader_open_bin_track`.
     * [baseFirstSector] is the .cue's track-1 first-sector value (0
     * without a cue); [forceFirstSector] overrides the probed
     * correction (a .gdi's track LBA). Takes ownership of [access]
     * and closes it when the image cannot be opened.
     */
    private fun openDiscImage(
        access: RandomAccess,
        fileTrackOffset: Long,
        pregapSectors: Long,
        baseFirstSector: Long,
        mode: String?,
        forceFirstSector: Long? = null,
    ): DiscImage? {
        val layout = probeSectorLayout(access, fileTrackOffset, pregapSectors)
            ?: fallbackSectorLayout(access, mode)
            ?: run { access.close(); return null }
        val firstSector = forceFirstSector ?: layout.trackFirstSector ?: baseFirstSector
        return DiscImage(access, layout.sectorSize, layout.headerSize, firstSector, fileTrackOffset, pregapSectors)
    }

    private fun openRandomAccess(context: Context, uri: Uri): RandomAccess? {
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return null
        return runCatching { ChannelAccess(pfd) }.onFailure { runCatching { pfd.close() } }.getOrNull()
    }

    /** Reads a small text file (a .cue or .gdi sheet) fully; null when unreadable or over 1 MiB. */
    private fun readTextFile(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(1024 * 1024 + 1)
                var total = 0
                while (total <= 1024 * 1024) {
                    val n = input.read(buf, total, buf.size - total)
                    if (n < 0) break
                    total += n
                }
                if (total > 1024 * 1024) null else String(buf, 0, total, Charsets.UTF_8)
            }
        }.getOrNull()
    }

    /**
     * Finds a file sitting next to [gameUri] in the same SAF folder,
     * matched by display name. The game URI is a tree document URI
     * (see RomScanner), so the parent folder is listed through
     * DocumentsContract and the sibling is matched by name — no path
     * is ever guessed from the document id.
     */
    private fun findSiblingUri(context: Context, gameUri: Uri, fileName: String): Uri? {
        val docId = runCatching { DocumentsContract.getDocumentId(gameUri) }.getOrNull() ?: return null
        val parentId = docId.substringBeforeLast('/', "").ifEmpty { return null }
        val authority = gameUri.authority ?: return null
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(gameUri) }.getOrNull() ?: return null
        val treeUri = DocumentsContract.buildTreeDocumentUri(authority, treeDocId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cursor = runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null, null, null,
            )
        }.getOrNull() ?: return null
        cursor.use {
            val idIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (it.moveToNext()) {
                val name = it.getString(nameIdx) ?: continue
                if (!name.equals(fileName, ignoreCase = true)) continue
                val siblingDocId = it.getString(idIdx) ?: continue
                return DocumentsContract.buildDocumentUriUsingTree(treeUri, siblingDocId)
            }
        }
        return null
    }

    /**
     * Opens a file sitting next to [gameUri] in the same SAF folder,
     * matched by display name — see [findSiblingUri].
     */
    private fun openSibling(context: Context, gameUri: Uri, fileName: String): RandomAccess? {
        val siblingUri = findSiblingUri(context, gameUri, fileName) ?: return null
        return openRandomAccess(context, siblingUri)
    }

    /**
     * Opens a sibling file and returns its raw fd (the caller owns
     * and closes it), or -1. Same lookup as [openSibling]; used by
     * the native rcheevos hasher ([RaHashNative]), which needs fds
     * rather than streams.
     */
    internal fun openSiblingFd(context: Context, gameUri: Uri, fileName: String): Int {
        val siblingUri = findSiblingUri(context, gameUri, fileName) ?: return -1
        val pfd = runCatching { context.contentResolver.openFileDescriptor(siblingUri, "r") }
            .getOrNull() ?: return -1
        // detachFd: the raw fd leaves the ParcelFileDescriptor's
        // ownership — the caller closes it.
        val fd = pfd.detachFd()
        pfd.close()
        return fd
    }

    private data class CueTrack1(
        val binFileName: String,
        /** First INDEX position of track 1, in frames (INDEX 00 when present, else INDEX 01). */
        val firstSector: Long,
        /** INDEX 01 minus first INDEX, in frames (the track's pregap). */
        val pregapSectors: Long,
        val mode: String,
    )

    /**
     * The track-1 entry of a .cue sheet (rcheevos opens track 1 for
     * PS1/PS2/Saturn/Sega CD). Only FILE / TRACK / INDEX lines matter;
     * everything else (REM, PREGAP, FLAGS, …) is ignored.
     */
    private fun parseCueTrack1(cueText: String): CueTrack1? {
        var currentFile: String? = null
        var currentTrack = -1
        var currentMode: String? = null
        var track1File: String? = null
        var track1Mode: String? = null
        var firstIndex: Long? = null
        var index01: Long? = null
        for (rawLine in cueText.lineSequence()) {
            val line = rawLine.trim()
            when {
                line.startsWith("FILE", ignoreCase = true) -> {
                    val rest = line.substring(4).trim()
                    currentFile = parseCueQuotedName(rest)
                        ?: rest.substringBefore(' ').takeIf { it.isNotEmpty() }
                    currentTrack = -1
                }
                line.startsWith("TRACK", ignoreCase = true) -> {
                    val rest = line.substring(5).trim()
                    currentTrack = rest.substringBefore(' ').toIntOrNull() ?: -1
                    currentMode = rest.substringAfter(' ', "").trim().substringBefore(' ').takeIf { it.isNotEmpty() }
                    if (currentTrack == 1) {
                        track1File = currentFile
                        track1Mode = currentMode
                    }
                }
                line.startsWith("INDEX", ignoreCase = true) && currentTrack == 1 -> {
                    val rest = line.substring(5).trim()
                    val number = rest.substringBefore(' ').toIntOrNull() ?: continue
                    val frames = parseMsf(rest.substringAfter(' ', "").trim()) ?: continue
                    if (firstIndex == null) firstIndex = frames
                    if (number == 1) index01 = frames
                }
            }
        }
        val file = track1File ?: return null
        val mode = track1Mode ?: return null
        val first = firstIndex ?: return null
        val idx01 = index01 ?: return null
        return CueTrack1(file, first, idx01 - first, mode)
    }

    private fun parseCueQuotedName(rest: String): String? {
        if (!rest.startsWith('"')) return null
        val end = rest.indexOf('"', 1)
        if (end < 0) return null
        return rest.substring(1, end).takeIf { it.isNotEmpty() }
    }

    /** "mm:ss:ff" → frames, or null. */
    private fun parseMsf(msf: String): Long? {
        val parts = msf.split(':')
        if (parts.size != 3) return null
        val m = parts[0].toIntOrNull() ?: return null
        val s = parts[1].toIntOrNull() ?: return null
        val f = parts[2].toIntOrNull() ?: return null
        if (m < 0 || s < 0 || s >= 60 || f < 0 || f >= 75) return null
        return ((m * 60) + s) * 75L + f
    }

    private data class GdiTrack(val number: Int, val lba: Long, val type: Int, val sectorSize: Int, val fileName: String)

    /**
     * A .gdi sheet: first line is the track count, then one line per
     * track — `number lba type sectorsize "file" [offset]`.
     * Type 4 is a data track.
     */
    private fun parseGdi(gdiText: String): List<GdiTrack> {
        val tracks = mutableListOf<GdiTrack>()
        var firstLine = true
        for (rawLine in gdiText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (firstLine) {
                firstLine = false
                continue
            } // track count
            val parts = splitGdiLine(line) ?: continue
            if (parts.size < 5) continue
            val number = parts[0].toIntOrNull() ?: continue
            val lba = parts[1].toLongOrNull() ?: continue
            val type = parts[2].toIntOrNull() ?: continue
            val sectorSize = parts[3].toIntOrNull() ?: continue
            tracks += GdiTrack(number, lba, type, sectorSize, parts[4])
        }
        return tracks
    }

    /** Splits a .gdi track line on whitespace, keeping a quoted filename whole. */
    private fun splitGdiLine(line: String): List<String>? {
        val out = mutableListOf<String>()
        var i = 0
        while (i < line.length) {
            while (i < line.length && line[i].isWhitespace()) i++
            if (i >= line.length) break
            if (line[i] == '"') {
                val end = line.indexOf('"', i + 1)
                if (end < 0) return null
                out += line.substring(i + 1, end)
                i = end + 1
            } else {
                var j = i
                while (j < line.length && !line[j].isWhitespace()) j++
                out += line.substring(i, j)
                i = j
            }
        }
        return out
    }

    /** One file in an ISO9660 filesystem: its first sector and byte size. */
    private data class IsoFile(val sector: Long, val size: Long)

    /**
     * Finds [path] ("SYSTEM.CNF", "PSP_GAME\\SYSDIR\\EBOOT.BIN") in
     * the ISO9660 filesystem of [disc] — the `rc_cd_find_file_sector`
     * walk: the primary volume descriptor at sector 16 gives the root
     * directory; each path component is matched case-insensitively
     * against directory records ("NAME;1" version suffixes ignored);
     * subdirectories are scanned as a single sector, exactly like
     * rcheevos. Returns null when the file is not there.
     */
    private fun findIsoFile(disc: DiscImage, path: String): IsoFile? {
        val slash = path.lastIndexOf('\\')
        if (slash >= 0) {
            val dir = findIsoFile(disc, path.substring(0, slash)) ?: return null
            return findInDirectory(disc, dir.sector, 1, path.substring(slash + 1))
        }
        val pvd = ByteArray(256)
        if (disc.readSector(disc.firstSector() + 16, pvd, 256) < 256) return null
        val rootSector = u24le(pvd, 156 + 2)
        val rootLength = u32le(pvd, 156 + 10)
        val blockSize = u16le(pvd, 128)
        val numSectors = if (blockSize == 0) 1L else rootLength / blockSize
        return findInDirectory(disc, rootSector, numSectors, path)
    }

    private fun findInDirectory(disc: DiscImage, sector: Long, numSectors: Long, name: String): IsoFile? {
        val buf = ByteArray(2048)
        var remaining = numSectors
        var cur = sector
        while (true) {
            if (disc.readSector(cur, buf, 2048) < 2048) return null
            var off = 0
            while (off + 33 <= 2048) {
                val recLen = buf[off].toInt() and 0xFF
                if (recLen == 0) break
                val nameLen = buf[off + 32].toInt() and 0xFF
                val versionAt = off + 33 + name.length
                val matches = (nameLen == name.length ||
                    (versionAt < 2048 && buf[versionAt] == ';'.code.toByte())) &&
                    isoNameEquals(buf, off + 33, name)
                if (matches) return IsoFile(u24le(buf, off + 2), u32le(buf, off + 10))
                off += recLen
            }
            if (remaining > 1) {
                remaining--
                cur++
                continue
            }
            return null
        }
    }

    /** Case-insensitive compare of [name] against bytes at [off] (ISO9660 names are ASCII). */
    private fun isoNameEquals(buf: ByteArray, off: Int, name: String): Boolean {
        if (off + name.length > buf.size) return false
        for (i in name.indices) {
            val a = buf[off + i].toInt() and 0xFF
            val b = name[i].code and 0xFF
            if (a == b) continue
            // ASCII case fold only (rcheevos uses strncasecmp).
            if (a in 0x41..0x5A && a + 0x20 == b) continue
            if (b in 0x41..0x5A && b + 0x20 == a) continue
            return false
        }
        return true
    }

    /**
     * Hashes a file out of a disc track into [digest], starting at
     * [sector] for [size] bytes — `rc_hash_cd_file`: the first sector
     * must read in full (a short first read fails the hash), the size
     * caps at 64 MiB, and a truncated tail just ends the hash.
     */
    private fun hashCdFile(digest: MessageDigest, disc: DiscImage, sector: Long, size: Long): Boolean {
        var remaining = min(size, MAX_HASH_BYTES)
        if (remaining <= 0) return false
        val buf = ByteArray(2048)
        var cur = sector
        var numRead = disc.readSector(cur, buf, 2048)
        if (numRead < 2048) return false
        while (true) {
            val take = min(remaining, numRead.toLong()).toInt()
            digest.update(buf, 0, take)
            remaining -= take
            if (remaining <= 0) break
            cur++
            numRead = disc.readSector(cur, buf, if (remaining >= 2048) 2048 else remaining.toInt())
            if (numRead <= 0) break
        }
        return true
    }

    /**
     * The boot executable named by [bootKey] ("BOOT" / "BOOT2") in
     * SYSTEM.CNF — `rc_hash_find_playstation_executable`: scan line
     * starts for the key, skip spaces, expect '=', strip the
     * "cdrom:" / "cdrom0:" prefix and backslashes, take the name up
     * to whitespace or ';'. Returns the name with its ISO9660 file.
     * Only the first BOOT line is ever tried.
     */
    private fun findPlaystationExe(disc: DiscImage, bootKey: String, cdromPrefix: String): Pair<String, IsoFile>? {
        val cnf = findIsoFile(disc, "SYSTEM.CNF") ?: return null
        val buf = ByteArray(2048)
        val n = disc.readSector(cnf.sector, buf, 2048)
        if (n <= 0) return null
        val text = String(buf, 0, min(n, 2047), Charsets.US_ASCII)
        var i = 0
        while (i < text.length) {
            if (text.startsWith(bootKey, i)) {
                var p = i + bootKey.length
                while (p < text.length && text[p].isWhitespace()) p++
                if (p < text.length && text[p] == '=') {
                    p++
                    while (p < text.length && text[p].isWhitespace()) p++
                    if (text.startsWith(cdromPrefix, p)) p += cdromPrefix.length
                    while (p < text.length && text[p] == '\\') p++
                    val start = p
                    while (p < text.length && !text[p].isWhitespace() && text[p] != ';') p++
                    val exeName = text.substring(start, p).take(63)
                    if (exeName.isEmpty()) return null
                    val file = findIsoFile(disc, exeName) ?: return null
                    return exeName to file
                }
            }
            while (i < text.length && text[i] != '\n') i++
            if (i < text.length) i++
        }
        return null
    }

    /**
     * The first data track of a CD image for PS1/PS2/PSP/Saturn/Sega
     * CD: a plain .iso/.bin/.img/.mdf opens directly; a .cue opens
     * the .bin its track 1 names; anything else (CHD, PBP for PS1,
     * .mds, .cdi) has no reader here and returns null.
     */
    private fun openCdTrack(context: Context, uri: Uri, ext: String): DiscImage? {
        // Content wins over extension: a CSO renamed to .iso is still
        // a CSO, and the plain-ISO probe below cannot read it.
        if (ext == "cso" || hasCisoMagic(context, uri)) return openCsoCdTrack(context, uri)
        return when (ext) {
            "cue" -> {
                val cueText = readTextFile(context, uri) ?: return null
                val track1 = parseCueTrack1(cueText) ?: return null
                val bin = openSibling(context, uri, track1.binFileName) ?: return null
                openDiscImage(bin, 0, track1.pregapSectors, track1.firstSector, track1.mode)
            }
            "iso", "bin", "img", "mdf" -> {
                val access = openRandomAccess(context, uri) ?: return null
                openDiscImage(access, 0, 0, 0, null)
            }
            else -> null
        }
    }

    /** A CSO as a CD track: decompressing view, then the usual ISO probe. */
    private fun openCsoCdTrack(context: Context, uri: Uri): DiscImage? {
        val raw = openRandomAccess(context, uri) ?: return null
        val cso = CsoAccess(raw)
        if (!cso.open()) {
            cso.close()
            return null
        }
        return openDiscImage(cso, 0, 0, 0, null)
    }

    /** MD5 of the first 64 MiB of a file (`rc_hash_whole_file`). */
    private fun digestWholeFileCapped(context: Context, uri: Uri, digest: MessageDigest): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(8192)
                var remaining = MAX_HASH_BYTES
                while (remaining > 0) {
                    val want = min(remaining, buf.size.toLong()).toInt()
                    val n = input.read(buf, 0, want)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                    remaining -= n
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * PS1 (`rc_hash_psx`): MD5(exe name + exe bytes). The name comes
     * from BOOT= in SYSTEM.CNF (PSX.EXE fallback); when the exe
     * starts with "PS-X EXE", its size is the header's size field +
     * 2048 (header included in the hash).
     */
    private fun digestPsxDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        val disc = openCdTrack(context, uri, ext) ?: return false
        return disc.use {
            val (exeName, file) = findPlaystationExe(it, "BOOT", "cdrom:")
                ?: run {
                    val fallback = findIsoFile(it, "PSX.EXE") ?: return@use false
                    "PSX.EXE" to fallback
                }
            val head = ByteArray(32)
            if (it.readSector(file.sector, head, 32) < 32) return@use false
            var size = file.size
            if (head.startsWithAscii("PS-X EXE")) {
                size = u32le(head, 28) + 2048
            }
            digest.update(exeName.toByteArray(Charsets.US_ASCII))
            hashCdFile(digest, it, file.sector, size)
        }
    }

    /**
     * PS2 (`rc_hash_ps2`): MD5(exe name + ELF bytes), the ELF named
     * by BOOT2= in SYSTEM.CNF. (The ELF magic is only a log line in
     * rcheevos — it hashes whatever the file holds.)
     */
    private fun digestPs2Disc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        val disc = openCdTrack(context, uri, ext) ?: return false
        return disc.use {
            val (exeName, file) = findPlaystationExe(it, "BOOT2", "cdrom0:") ?: return@use false
            digest.update(exeName.toByteArray(Charsets.US_ASCII))
            hashCdFile(digest, it, file.sector, file.size)
        }
    }

    /**
     * PSP (`rc_hash_psp`): MD5(PSP_GAME/PARAM.SFO +
     * PSP_GAME/SYSDIR/EBOOT.BIN) for .iso/.cso; a .pbp hashes
     * whole-file (first 64 MiB).
     */
    private fun digestPspDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        if (ext == "pbp") return digestWholeFileCapped(context, uri, digest)
        val disc = when (ext) {
            "iso" -> openCdTrack(context, uri, ext)
            "cso" -> openCsoCdTrack(context, uri)
            else -> null
        } ?: return false
        return disc.use {
            val sfo = findIsoFile(it, "PSP_GAME\\PARAM.SFO") ?: return@use false
            if (!hashCdFile(digest, it, sfo.sector, sfo.size)) return@use false
            val eboot = findIsoFile(it, "PSP_GAME\\SYSDIR\\EBOOT.BIN") ?: return@use false
            hashCdFile(digest, it, eboot.sector, eboot.size)
        }
    }

    /**
     * Saturn / Sega CD (`rc_hash_sega_cd`, shared by both consoles):
     * MD5 of the first 512 bytes of sector 0, magic-checked for
     * "SEGADISCSYSTEM  " (Sega CD) or "SEGA SEGASATURN " (Saturn).
     */
    private fun digestSegaCdDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        val disc = openCdTrack(context, uri, ext) ?: return false
        return disc.use {
            val buf = ByteArray(512)
            if (it.readSector(0, buf, 512) < 512) return@use false
            if (!buf.startsWithAscii("SEGADISCSYSTEM  ") && !buf.startsWithAscii("SEGA SEGASATURN ")) return@use false
            digest.update(buf, 0, 512)
            true
        }
    }

    /**
     * Dreamcast (`rc_hash_dreamcast`): MD5(256-byte IP.BIN + boot
     * executable). The .gdi names the track .bins; track 3 holds the
     * GD-ROM data track (first data track as the MIL-CD fallback).
     */
    private fun digestDreamcastDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        if (ext != "gdi") return false // .cdi / .chd have no reader here
        val gdiText = readTextFile(context, uri) ?: return false
        val tracks = parseGdi(gdiText)
        if (tracks.isEmpty()) return false
        val primary = tracks.find { it.number == 3 } ?: tracks.firstOrNull { it.type == 4 } ?: return false
        var disc = openGdiTrack(context, uri, primary)
        var track = primary
        if (disc == null) {
            // Track 3's .bin is unreadable — try the first data track instead (MIL-CD layout).
            val firstData = tracks.firstOrNull { t -> t.type == 4 && t != primary } ?: return false
            disc = openGdiTrack(context, uri, firstData) ?: return false
            track = firstData
        }
        val ipbin = ByteArray(256)
        if (!readIpBin(disc, ipbin)) {
            disc.close()
            val firstData = tracks.firstOrNull { t -> t.type == 4 && t != primary } ?: return false
            disc = openGdiTrack(context, uri, firstData) ?: return false
            track = firstData
            if (!readIpBin(disc, ipbin)) {
                disc.close()
                return false
            }
        }
        return disc.use { finishDreamcastHash(context, uri, tracks, track, it, ipbin, digest) }
    }

    /** One .gdi track as a disc image: the track's .bin sibling, with the .gdi's LBA as its first sector. */
    private fun openGdiTrack(context: Context, uri: Uri, track: GdiTrack): DiscImage? {
        val bin = openSibling(context, uri, track.fileName) ?: return null
        val mode = "MODE1/${track.sectorSize}"
        return openDiscImage(bin, 0, 0, track.lba, mode, forceFirstSector = track.lba)
    }

    /** Reads a track's first sector and checks the "SEGA SEGAKATANA " IP.BIN marker. */
    private fun readIpBin(disc: DiscImage, ipbin: ByteArray): Boolean {
        return disc.readSector(disc.firstSector(), ipbin, 256) == 256 &&
            ipbin.startsWithAscii("SEGA SEGAKATANA ")
    }

    /**
     * The second half of `rc_hash_dreamcast`: the 256 IP.BIN bytes
     * go in first, then the boot executable named at IP.BIN+96
     * (whitespace-terminated, 16 chars max) from this track's
     * ISO9660 filesystem — or from the last track when its first
     * sector does not read there.
     */
    private fun finishDreamcastHash(
        context: Context,
        uri: Uri,
        tracks: List<GdiTrack>,
        track: GdiTrack,
        disc: DiscImage,
        ipbin: ByteArray,
        digest: MessageDigest,
    ): Boolean {
        digest.update(ipbin, 0, 256)
        var end = 96
        while (end < 112 && !isSpaceByte(ipbin[end])) end++
        val nameLen = end - 96
        if (nameLen == 0) return false
        val exeName = String(ipbin, 96, nameLen, Charsets.US_ASCII)
        val exe = findIsoFile(disc, exeName) ?: return false
        // The executable is normally in this track; when its first
        // sector does not read, rcheevos retries the last track.
        if (disc.readSector(exe.sector, ByteArray(1), 1) < 1) {
            val last = tracks.maxByOrNull { it.number } ?: return false
            if (last == track) return false
            val lastDisc = openGdiTrack(context, uri, last) ?: return false
            return lastDisc.use { hashCdFile(digest, it, exe.sector, exe.size) }
        }
        return hashCdFile(digest, disc, exe.sector, exe.size)
    }

    private fun isSpaceByte(b: Byte): Boolean {
        return b == ' '.code.toByte() || b == '\t'.code.toByte() || b == '\n'.code.toByte() ||
            b == 0x0B.toByte() || b == 0x0C.toByte() || b == '\r'.code.toByte()
    }

    /** True when the open file starts with the CISO magic (either flavor). */
    private fun startsWithCisoMagic(access: RandomAccess): Boolean {
        val head = ByteArray(4)
        if (!readExact(access, 0, 4, head)) return false
        return head[0] == 'C'.code.toByte() && head[1] == 'I'.code.toByte() &&
            head[2] == 'S'.code.toByte() && head[3] == 'O'.code.toByte()
    }

    /**
     * Opens a CISO container as its decompressed view. PSP CSO and
     * Dolphin CISO share the "CISO" magic but are different formats:
     * PSP CSO has a 0x18-byte header (header_size 0x18 at offset 4,
     * an index table, raw-deflate blocks); Dolphin CISO has its block
     * size at offset 4 and a 0x7FF8-byte used-block map from offset 8,
     * data at 0x8000, nothing compressed. Told apart by what follows
     * the magic — header_size 0x18 at offset 4 means PSP CSO, a
     * power-of-two block size there means Dolphin CISO. A failed open
     * falls through to the other flavor, since exactly one of them
     * can parse a given file. The returned view owns [raw]; the
     * failed attempts do NOT close it (shared with the caller).
     */
    private fun openCisoView(raw: RandomAccess): RandomAccess? {
        val hdr = ByteArray(0x18)
        if (!readExact(raw, 0, 0x18, hdr)) return null
        if (!(hdr[0] == 'C'.code.toByte() && hdr[1] == 'I'.code.toByte() &&
                hdr[2] == 'S'.code.toByte() && hdr[3] == 'O'.code.toByte())) return null
        // PSP CSO first when the header says so; otherwise Dolphin CISO.
        val pspFirst = u32le(hdr, 4) == 0x18L
        val first = if (pspFirst) tryOpenCso(raw) else tryOpenDolphinCiso(raw)
        if (first != null) return first
        return if (pspFirst) tryOpenDolphinCiso(raw) else tryOpenCso(raw)
    }

    /** Tries the PSP CSO view; null on failure (does NOT close [raw]). */
    private fun tryOpenCso(raw: RandomAccess): RandomAccess? {
        val cso = CsoAccess(raw)
        return if (cso.open()) cso else null
    }

    /** Tries the Dolphin CISO view; null on failure (does NOT close [raw]). */
    private fun tryOpenDolphinCiso(raw: RandomAccess): RandomAccess? {
        val dol = DolphinCisoAccess(raw)
        return if (dol.open()) dol else null
    }

    /**
     * A GameCube .iso/.gcm, a .ciso as its decompressed view, or a .rvz
     * as its decompressed view. Content wins over extension: a CISO
     * renamed to .iso is still a CISO (renaming does not decompress
     * it), an RVZ renamed to .iso is still an RVZ, and Dolphin's CISO
     * is a different format from PSP CSO despite the shared magic —
     * see [openCisoView], which sniffs the flavor from the content.
     */
    private fun openNintendoDisc(context: Context, uri: Uri, ext: String): RandomAccess? {
        val raw = openRandomAccess(context, uri) ?: return null
        // Content wins over extension: an RVZ renamed to .iso is still
        // an RVZ (renaming does not decompress it), and rcheevos
        // cannot open one — see [RvzAccess].
        if (ext == "rvz" || startsWithRvzMagic(raw)) {
            val rvz = RvzAccess(raw)
            if (rvz.open()) return rvz
            rvz.close()
            return null
        }
        if (ext == "ciso" || startsWithCisoMagic(raw)) {
            return openCisoView(raw) ?: run { raw.close(); null }
        }
        return when (ext) {
            "iso", "gcm" -> raw
            else -> { raw.close(); null } // .wbfs a WBFS reader; not here
        }
    }

    /**
     * GameCube (`rc_hash_gamecube` + `rc_hash_nintendo_disc_partition`):
     * MD5(disc header + apploader + the 18 main.dol segments). The
     * header is 0x2440 + apploader sizes, capped at 1 MiB; the DOL
     * offset lives at 0x420 in it. The 0xC2339F3D magic at 0x1C
     * confirms the file is a GameCube disc.
     */
    private fun digestGamecubeDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        val access = openNintendoDisc(context, uri, ext) ?: return false
        return access.use {
            val magic = ByteArray(4)
            if (it.readAt(0x1C, magic, 0, 4) < 4) return@use false
            if (!(magic[0] == 0xC2.toByte() && magic[1] == 0x33.toByte() &&
                    magic[2] == 0x9F.toByte() && magic[3] == 0x3D.toByte())
            ) return@use false
            hashNintendoPartition(digest, it, 0, 0)
        }
    }

    /**
     * One GameCube / Wii disc partition (`rc_hash_nintendo_disc_partition`):
     * the partition header (base 0x2440 + apploader header/body/trailer,
     * capped at 1 MiB) followed by the 18 main.dol segments (7 code + 11
     * data) the DOL header at 0x420 points at. [wiiShift] is 0 for
     * GameCube, 2 for Wii (Wii DOL offsets are word-addressed).
     */
    private fun hashNintendoPartition(digest: MessageDigest, access: RandomAccess, partOffset: Long, wiiShift: Int): Boolean {
        val baseHeaderSize = 0x2440L
        val maxHeaderSize = 1024L * 1024L
        val quad = ByteArray(8)
        if (!readExact(access, partOffset + baseHeaderSize + 0x14, 8, quad)) return false
        val bodySize = u32be(quad, 0)
        val trailerSize = u32be(quad, 4)
        var headerSize = baseHeaderSize + 0x20 + bodySize + trailerSize
        if (headerSize > maxHeaderSize) headerSize = maxHeaderSize
        // Stream the header; the DOL offset at 0x420 is inside the first chunk.
        val first = ByteArray(8192)
        val firstRead = access.readAt(partOffset, first, 0, min(headerSize, 8192L).toInt())
        if (firstRead < 0x424) return false
        val dolOffset = u32be(first, 0x420) shl wiiShift
        digest.update(first, 0, firstRead)
        var hashed = firstRead.toLong()
        while (hashed < headerSize) {
            val want = min(headerSize - hashed, 8192L).toInt()
            val n = access.readAt(partOffset + hashed, first, 0, want)
            if (n <= 0) return false
            digest.update(first, 0, n)
            hashed += n
        }
        // The 18 DOL segment offsets/sizes (0xD8 header at the DOL offset).
        val dolHeader = ByteArray(0xD8)
        if (!readExact(access, partOffset + dolOffset, 0xD8, dolHeader)) return false
        for (ix in 0 until 18) {
            val segOffset = u32be(dolHeader, ix * 4) shl wiiShift
            val segSize = u32be(dolHeader, 0x90 + ix * 4) shl wiiShift
            if (segSize == 0L) continue
            if (streamRange(access, partOffset + segOffset, segSize, digest) < segSize) return false
        }
        return true
    }

    /**
     * Wii (`rc_hash_wii`): the 0x80-byte main header + the 4-byte
     * region code + every game partition except Update partitions.
     * Encrypted partitions (byte 0x61 == 0) contribute their first
     * 1024 clusters' 0x7C00-byte data areas — the ciphertext, so no
     * keys are involved; decrypted partitions hash like a GameCube
     * partition with word-shifted DOL offsets. WiiWare (.wad) is not
     * a scanned format and is not handled.
     */
    private fun digestWiiDisc(context: Context, uri: Uri, ext: String, digest: MessageDigest): Boolean {
        val access = openNintendoDisc(context, uri, ext) ?: return false
        return access.use {
            val magic = ByteArray(4)
            if (it.readAt(0x18, magic, 0, 4) < 4) return@use false
            if (!(magic[0] == 0x5D.toByte() && magic[1] == 0x1C.toByte() &&
                    magic[2] == 0x9E.toByte() && magic[3] == 0xA3.toByte())
            ) return@use false
            hashWiiDisc(digest, it)
        }
    }

    private fun hashWiiDisc(digest: MessageDigest, access: RandomAccess): Boolean {
        val one = ByteArray(1)
        if (access.readAt(0x61, one, 0, 1) < 1) return false
        val encrypted = one[0] == 0.toByte()
        if (streamRange(access, 0, 0x80, digest) < 0x80) return false
        if (streamRange(access, 0x4E000, 4, digest) < 4) return false
        val info = ByteArray(32)
        if (!readExact(access, 0x40000, 32, info)) return false
        val counts = LongArray(4)
        val offsets = LongArray(4)
        var total = 0L
        for (i in 0 until 4) {
            counts[i] = u32be(info, i * 8)
            offsets[i] = u32be(info, i * 8 + 4)
            total += counts[i]
        }
        if (total == 0L) return false
        // The partition table: (offset, type) pairs.
        val table = ArrayList<Pair<Long, Long>>()
        for (j in 0 until 4) {
            val base = offsets[j] shl 2
            for (ix in 0 until counts[j]) {
                val pair = ByteArray(8)
                if (!readExact(access, base + ix * 8, 8, pair)) return false
                table += u32be(pair, 0) to u32be(pair, 4)
            }
        }
        for ((partOffsetWords, partType) in table) {
            if (partType == 1L) continue // Update partition
            val partBase = partOffsetWords shl 2
            val header = ByteArray(16)
            if (!readExact(access, partBase + 0x2A4, 16, header)) return false
            val tmdSize = u32be(header, 0)
            val tmdOffset = u32be(header, 4) shl 2
            if (!readExact(access, partBase + 0x2B8, 16, header)) return false
            val partOffset = u32be(header, 0) shl 2
            val partSize = u32be(header, 4) shl 2
            val cappedTmd = min(tmdSize, 0x7C00L)
            if (streamRange(access, partBase + tmdOffset, cappedTmd, digest) < cappedTmd) return false
            if (encrypted) {
                val clusterCount = min(partSize / 0x8000, 1024L)
                for (ix in 0 until clusterCount) {
                    if (streamRange(access, partOffset + ix * 0x8000 + 0x400, 0x7C00, digest) < 0x7C00) return false
                }
            } else {
                // rcheevos truncates the partition offset to 32 bits here.
                if (!hashNintendoPartition(digest, access, partOffset and 0xFFFFFFFFL, 2)) return false
            }
        }
        return true
    }
}

/**
 * 0.5.0: RetroAchievements data on disk, in Rift Launcher/RetroAchievements:
 * - rom-hashes-v3.json: ROM hash (MD5, from the native rcheevos hasher) per
 *   game id + file URI, so a ROM is hashed once, not once per process.
 * - gamelist-v2-<consoleId>.json: the console's hash -> RA game id list
 *   (huge responses the RA docs say to cache), refreshed after 7 days.
 * - gametitles-v2-<consoleId>.json: the console's title index for the
 *   name-match fallback, refreshed after 7 days.
 * The RA login (user + web API key) is a credential and stays private.
 */
/**
 * Normalized-title → RA game ID for one console, plus the titles
 * that normalize to more than one game (ambiguous — never matched),
 * and the same index keyed by the title before its first ":" so a
 * ROM called "Game" can match "Game: Subtitle". Built by
 * [RetroAchievements] from the API game list and cached on disk by
 * [RaDiskCache].
 */
internal data class RaTitles(
    val byTitle: Map<String, Int>,
    val ambiguous: Set<String>,
    val byBaseTitle: Map<String, Int>,
    val ambiguousBase: Set<String>,
)

internal object RaDiskCache {
    // v3: the v2 file may hold hashes computed by the pre-#4/pre-#6
    // container code (CISO/RVZ) — never read again, so every ROM
    // re-hashes once with the fixed code.
    private const val HASHES = "rom-hashes-v3.json"
    // v2 lists: the v1 files were built before subsets were filtered
    // out — a v1 titles file can mark a base game ambiguous (its
    // subsets collided with it), and a v1 hash list can map a hash
    // to a subset instead of the base game. Never read again; both
    // refetch once with the fixed code.
    private const val GAME_LIST_FILE_PREFIX = "gamelist-v2-"
    private const val GAME_TITLES_FILE_PREFIX = "gametitles-v2-"
    private const val LIST_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    private val lock = Any()
    @Volatile private var hashes: MutableMap<String, String>? = null

    private fun readJson(context: Context, name: String): JSONObject? = runCatching {
        val loc = RiftStorage.find(context, RiftStorage.Folder.RETROACHIEVEMENTS, name) ?: return null
        RiftStorage.openInput(context, loc)?.bufferedReader()?.use { JSONObject(it.readText()) }
    }.getOrNull()

    private fun writeJson(context: Context, name: String, obj: JSONObject) {
        runCatching {
            val staged = RiftStorage.stagingFile(context, name)
            staged.writeText(obj.toString())
            RiftStorage.commit(context, RiftStorage.Folder.RETROACHIEVEMENTS, name, staged)
        }
    }

    private fun hashMap(context: Context): MutableMap<String, String> = synchronized(lock) {
        hashes ?: mutableMapOf<String, String>().also { map ->
            readJson(context, HASHES)?.let { o -> o.keys().forEach { k -> map[k] = o.optString(k) } }
            hashes = map
        }
    }

    fun romHash(context: Context, gameId: String, fileUri: String): String? =
        hashMap(context)["$gameId|$fileUri"]?.takeIf { it.isNotBlank() }

    fun putRomHash(context: Context, gameId: String, fileUri: String, md5: String) {
        val snapshot = synchronized(lock) {
            val map = hashMap(context)
            map["$gameId|$fileUri"] = md5
            JSONObject(map as Map<*, *>)
        }
        writeJson(context, HASHES, snapshot)
    }

    fun gameList(context: Context, consoleId: Int): Map<String, Int>? {
        val o = readJson(context, "$GAME_LIST_FILE_PREFIX$consoleId.json") ?: return null
        if (System.currentTimeMillis() - o.optLong("fetched") > LIST_MAX_AGE_MS) return null
        val m = o.optJSONObject("map") ?: return null
        val result = buildMap { m.keys().forEach { k -> put(k, m.optInt(k)) } }
        // Poisoned-cache guard: an empty cached list means the old
        // parser dropped every hash — treat it as stale, refetch.
        if (result.isEmpty()) return null
        return result
    }

    fun putGameList(context: Context, consoleId: Int, map: Map<String, Int>) {
        // Never cache an empty list: an empty result is indistinguishable
        // from a failed parse, and caching it turns a transient bug
        // into a week-long one (7-day TTL).
        if (map.isEmpty()) return
        writeJson(context, "$GAME_LIST_FILE_PREFIX$consoleId.json", JSONObject().apply {
            put("fetched", System.currentTimeMillis())
            put("map", JSONObject(map as Map<*, *>))
        })
    }

    /**
     * The console's title index (see [RaTitles]), stored beside the
     * hash list with the same 7-day TTL so the two stay in step. A titles file written by an older build never
     * exists — this file is new — so a missing file just means the
     * titles have to be fetched once, and the hash path keeps working
     * from its own cache meanwhile.
     */
    fun gameTitles(context: Context, consoleId: Int): RaTitles? {
        val o = readJson(context, "$GAME_TITLES_FILE_PREFIX$consoleId.json") ?: return null
        if (System.currentTimeMillis() - o.optLong("fetched") > LIST_MAX_AGE_MS) return null
        val map = o.optJSONObject("map") ?: return null
        val byTitle = buildMap { map.keys().forEach { k -> put(k, map.optInt(k)) } }
        // Poisoned-cache guard, same as the hash list: an empty titles
        // file means the parse dropped everything — treat as stale.
        if (byTitle.isEmpty()) return null
        val ambiguous = o.optJSONArray("ambiguous")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        } ?: emptySet()
        val baseObj = o.optJSONObject("base")
        val byBase = if (baseObj == null) emptyMap() else buildMap {
            baseObj.keys().forEach { k -> put(k, baseObj.optInt(k)) }
        }
        val ambiguousBase = o.optJSONArray("ambiguousBase")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        } ?: emptySet()
        return RaTitles(byTitle, ambiguous, byBase, ambiguousBase)
    }

    fun putGameTitles(context: Context, consoleId: Int, titles: RaTitles) {
        if (titles.byTitle.isEmpty()) return
        writeJson(context, "$GAME_TITLES_FILE_PREFIX$consoleId.json", JSONObject().apply {
            put("fetched", System.currentTimeMillis())
            put("map", JSONObject(titles.byTitle as Map<*, *>))
            put("ambiguous", JSONArray(titles.ambiguous.toList()))
            put("base", JSONObject(titles.byBaseTitle as Map<*, *>))
            put("ambiguousBase", JSONArray(titles.ambiguousBase.toList()))
        })
    }
}
