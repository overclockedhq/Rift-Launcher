package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

/**
 * RetroAchievements (B62+): sign-in, ROM hash to RA game, and the
 * user's progress on that set. Read-only; no live unlock detection.
 *
 * - Credentials (username + web API key) live in EncryptedSharedPreferences
 *   "retro_achievements" (AES256-SIV keys, AES256-GCM values). Never
 *   plaintext, never logged. Sign-in validates against the user
 *   summary endpoint first and stores only on success.
 * - Matching is always by hash: the console ID only scopes which game
 *   list downloads, so a wrong ID can only miss, never mis-match.
 * - Hashing: libra_hash.so (rcheevos rc_hash) via [RaHashNative] for
 *   everything it can open; the Kotlin fallback below covers
 *   cartridge systems (iNES header strip, SNES copier header, N64
 *   byte order) when the native library is missing.
 * - Game lists, progress and hashes are cached in memory per run.
 */
object RetroAchievements {
    private const val TAG = "RetroAchievements"
    private const val BASE = "https://retroachievements.org/API"
    private const val PREFS_NAME = "retro_achievements"
    private const val KEY_USERNAME = "username"
    private const val KEY_API_KEY = "api_key"

    /** RA console IDs for systems Rift can match (RAWeb numbering). */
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
        GameSystem.SEGACD to 9,
        GameSystem.PS1 to 12,
        GameSystem.GAMECUBE to 16,
        GameSystem.WII to 19,
        GameSystem.PS2 to 21,
        GameSystem.SATURN to 39,
        GameSystem.DREAMCAST to 40,
        GameSystem.PSP to 41,
    )

    private val DISC_SYSTEMS = setOf(
        GameSystem.PS1, GameSystem.PS2, GameSystem.PSP, GameSystem.GAMECUBE,
        GameSystem.WII, GameSystem.DREAMCAST, GameSystem.SATURN, GameSystem.SEGACD,
    )

    private val _username = MutableStateFlow<String?>(null)
    /** Signed-in RA username, or null. */
    val username: StateFlow<String?> = _username.asStateFlow()

    private val gameListCache = mutableMapOf<Int, Map<String, Int>>()
    private val progressCache = mutableMapOf<Int, RaGameProgress>()
    private val md5Cache = mutableMapOf<String, String>()
    @Volatile private var initialized = false

    data class RaAchievement(
        val id: Int,
        val title: String,
        val description: String,
        val points: Int,
        val unlocked: Boolean,
        val earnedDate: String?,
    )

    data class RaGameProgress(
        val gameId: Int,
        val title: String,
        val achievements: List<RaAchievement>,
    ) {
        val earnedCount: Int get() = achievements.count { it.unlocked }
        val earnedPoints: Int get() = achievements.filter { it.unlocked }.sumOf { it.points }
        val totalPoints: Int get() = achievements.sumOf { it.points }
    }

    sealed interface SignInResult {
        data object Ok : SignInResult
        data object Invalid : SignInResult
        data object NetworkError : SignInResult
    }

    sealed interface ResolveResult {
        data object Loading : ResolveResult
        data class Ok(val progress: RaGameProgress) : ResolveResult
        data object NotSupportedSystem : ResolveResult
        data object NoFile : ResolveResult
        data object HashFailed : ResolveResult
        data object NoSet : ResolveResult
        data object NetworkError : ResolveResult
        data object NotSignedIn : ResolveResult
    }

    private sealed interface GetResult {
        data class Ok(val body: String) : GetResult
        data object AuthFailed : GetResult
        data object NetworkError : GetResult
        data class HttpError(val code: Int) : GetResult
    }

    // ---- Credentials ----

    private fun encryptedPrefs(context: Context): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.onFailure { Log.w(TAG, "encrypted RA store unavailable: ${it.javaClass.simpleName}") }.getOrNull()

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        _username.value = loadCredentials(context.applicationContext)?.first
    }

    fun loadCredentials(context: Context): Pair<String, String>? {
        val prefs = encryptedPrefs(context.applicationContext) ?: return null
        val user = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val key = prefs.getString(KEY_API_KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        return user to key
    }

    fun isSignedIn(context: Context): Boolean = loadCredentials(context) != null

    /** Validates [username]+[apiKey] with RA, then stores them (encrypted). */
    suspend fun signIn(context: Context, username: String, apiKey: String): SignInResult =
        withContext(Dispatchers.IO) {
            val user = username.trim()
            val key = apiKey.trim()
            if (user.isEmpty() || key.isEmpty()) return@withContext SignInResult.Invalid
            val result = get("$BASE/API_GetUserSummary.php?z=${encode(user)}&y=${encode(key)}&u=${encode(user)}")
            when (result) {
                is GetResult.Ok -> Unit
                GetResult.AuthFailed, is GetResult.HttpError -> return@withContext SignInResult.Invalid
                GetResult.NetworkError -> return@withContext SignInResult.NetworkError
            }
            val ok = runCatching { JSONObject(result.body).optString("User").equals(user, ignoreCase = true) }
                .getOrDefault(false)
            if (!ok) return@withContext SignInResult.Invalid
            runCatching {
                encryptedPrefs(context.applicationContext)?.edit()
                    ?.putString(KEY_USERNAME, user)
                    ?.putString(KEY_API_KEY, key)
                    ?.apply()
            }.onFailure { Log.w(TAG, "could not save RA credentials: ${it.javaClass.simpleName}") }
            progressCache.clear()
            _username.value = user
            SignInResult.Ok
        }

    fun signOut(context: Context) {
        runCatching { encryptedPrefs(context.applicationContext)?.edit()?.clear()?.apply() }
        progressCache.clear()
        _username.value = null
    }

    // ---- HTTP ----

    private fun get(url: String, readTimeoutMs: Int = 30_000): GetResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = readTimeoutMs
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> GetResult.Ok(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                    // Never log the URL: the key is in the query string.
                    Log.w(TAG, "RA API $code (auth rejected)")
                    GetResult.AuthFailed
                }
                else -> {
                    Log.w(TAG, "RA API $code"); GetResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "RA request failed: ${e.javaClass.simpleName}")
            GetResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    // ---- Resolve ----

    /** Credentials, console ID, hash, RA game, then the user's progress. */
    suspend fun resolveGame(context: Context, game: GameEntry): ResolveResult = withContext(Dispatchers.IO) {
        val (user, key) = loadCredentials(context) ?: return@withContext ResolveResult.NotSignedIn
        val consoleId = RA_CONSOLE_IDS[game.system] ?: return@withContext ResolveResult.NotSupportedSystem
        if (game.fileUri == null) return@withContext ResolveResult.NoFile
        val md5 = md5Cache[game.id] ?: md5ForGame(context, game)?.also { md5Cache[game.id] = it }
            ?: return@withContext ResolveResult.HashFailed
        val byHash = gameListCache[consoleId] ?: fetchGameList(key, consoleId)?.also { gameListCache[consoleId] = it }
            ?: return@withContext ResolveResult.NetworkError
        val gameId = byHash[md5.lowercase(Locale.ROOT)] ?: return@withContext ResolveResult.NoSet
        progressCache[gameId]?.let { return@withContext ResolveResult.Ok(it) }
        val progress = fetchGameProgress(key, user, gameId) ?: return@withContext ResolveResult.NetworkError
        progressCache[gameId] = progress
        ResolveResult.Ok(progress)
    }

    /** md5 (lowercase) to RA game ID for one console. */
    private fun fetchGameList(apiKey: String, consoleId: Int): Map<String, Int>? {
        val body = (get("$BASE/API_GetGameList.php?y=${encode(apiKey)}&i=$consoleId&f=1&h=1", 60_000) as? GetResult.Ok)?.body
            ?: return null
        return runCatching {
            val map = LinkedHashMap<String, Int>()
            val games: List<JSONObject> = if (body.trimStart().startsWith("[")) {
                val arr = JSONArray(body)
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            } else {
                val obj = JSONObject(body)
                obj.keys().asSequence().mapNotNull { obj.optJSONObject(it) }.toList()
            }
            for (g in games) {
                val id = g.optInt("ID", -1)
                val hashes = g.optJSONArray("Hashes") ?: continue
                if (id < 0) continue
                for (i in 0 until hashes.length()) {
                    val h = hashes.optJSONObject(i)?.optString("MD5").orEmpty()
                        .ifBlank { hashes.optString(i).orEmpty() }
                    if (h.isNotBlank()) map[h.lowercase(Locale.ROOT)] = id
                }
            }
            map as Map<String, Int>
        }.onFailure { Log.w(TAG, "could not parse RA game list: ${it.javaClass.simpleName}") }.getOrNull()
    }

    private fun fetchGameProgress(apiKey: String, user: String, gameId: Int): RaGameProgress? {
        val body = (get("$BASE/API_GetGameInfoAndUserProgress.php?y=${encode(apiKey)}&u=${encode(user)}&g=$gameId") as? GetResult.Ok)?.body
            ?: return null
        return runCatching {
            val root = JSONObject(body)
            val achievementsObj = root.optJSONObject("Achievements")
            val list = mutableListOf<RaAchievement>()
            achievementsObj?.keys()?.asSequence()?.toList()?.forEach { k ->
                val a = achievementsObj.optJSONObject(k) ?: return@forEach
                val earned = if (a.has("DateEarned") && !a.isNull("DateEarned")) a.optString("DateEarned").takeIf { it.isNotBlank() } else null
                list += RaAchievement(
                    id = a.optInt("ID", k.toIntOrNull() ?: 0),
                    title = a.optString("Title"),
                    description = a.optString("Description"),
                    points = a.optInt("Points", 0),
                    unlocked = earned != null,
                    earnedDate = earned,
                )
            }
            RaGameProgress(gameId, root.optString("Title"), list.sortedBy { it.id })
        }.onFailure { Log.w(TAG, "could not parse RA game progress: ${it.javaClass.simpleName}") }.getOrNull()
    }

    // ---- Hashing ----

    /** RA hash for [game]: native rc_hash first, else the Kotlin cartridge hash. */
    fun md5ForGame(context: Context, game: GameEntry): String? {
        val uriString = game.fileUri ?: return null
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val consoleId = RA_CONSOLE_IDS[game.system] ?: return null
        if (RaHashNative.isAvailable) {
            val displayName = queryDisplayName(context, uri)
                ?: runCatching { Uri.decode(uri.lastPathSegment.orEmpty()) }.getOrNull()
                    ?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            val ext = displayName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
            val displayPath = displayPathForNative(uriString, displayName, ext)
            // Compressed ISOs go to the Kotlin path; rc_hash can't read them via an fd.
            if (ext != "cso" && ext != "ciso" && displayPath != null) {
                val nativeHash = runCatching { RaHashNative.generateHash(context, uri, consoleId, displayPath) }
                    .onFailure { Log.w(TAG, "native RA hash failed for ${game.title}: ${it.javaClass.simpleName}") }
                    .getOrNull()
                if (nativeHash == null) Log.i(TAG, "native RA hash returned no hash for ${game.title} (${game.system})")
                return nativeHash
            }
        }
        return md5ForGameLegacy(context, game, uri)
    }

    /** rc_hash picks its reader by extension, so give it a path ending in the real file name. */
    private fun displayPathForNative(uriString: String, displayName: String?, ext: String): String? {
        if (displayName.isNullOrBlank() || ext.isEmpty()) return null
        return if (uriString.endsWith(".$ext", ignoreCase = true)) uriString else "$uriString/$displayName"
    }

    private fun md5ForGameLegacy(context: Context, game: GameEntry, uri: Uri): String? {
        if (game.system in DISC_SYSTEMS) {
            // The Kotlin disc readers (cue/gdi/iso/cso) were not carried
            // into this rebuild; discs hash through libra_hash.so only.
            Log.i(TAG, "no Kotlin disc hasher for ${game.system}; ${game.title} needs libra_hash.so")
            return null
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
        }.onFailure { Log.w(TAG, "could not hash ROM ${game.title}: ${it.javaClass.simpleName}") }.getOrNull()
    }

    private fun querySize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }.getOrNull()

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    internal fun digestRaw(input: InputStream, digest: MessageDigest) {
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return
            digest.update(buf, 0, n)
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var skipped = 0L
        while (skipped < count) {
            val n = input.skip(count - skipped)
            if (n <= 0) break
            skipped += n
        }
    }

    /** NES: drop the 16-byte iNES header when present. */
    internal fun digestNes(input: InputStream, digest: MessageDigest) {
        val head = ByteArray(4)
        val read = input.readNBytesCompat(head)
        if (read == 4 && head[0] == 'N'.code.toByte() && head[1] == 'E'.code.toByte() &&
            head[2] == 'S'.code.toByte() && head[3] == 0x1A.toByte()
        ) {
            skipFully(input, 12)
        } else if (read > 0) {
            digest.update(head, 0, read)
        }
        digestRaw(input, digest)
    }

    /** SNES: drop a 512-byte copier header when size % 1024 == 512. */
    internal fun digestSnes(input: InputStream, digest: MessageDigest, size: Long?) {
        if (size != null && size % 1024 == 512L) skipFully(input, 512)
        digestRaw(input, digest)
    }

    /** N64: hash in big-endian (.z64) order whatever the dump's byte order. */
    internal fun digestN64(input: InputStream, digest: MessageDigest) {
        val head = ByteArray(4)
        val read = input.readNBytesCompat(head)
        if (read < 4) {
            if (read > 0) digest.update(head, 0, read)
            return
        }
        val mode = when {
            head[0] == 0x80.toByte() && head[1] == 0x37.toByte() -> 0 // .z64
            head[0] == 0x37.toByte() && head[1] == 0x80.toByte() -> 1 // .v64 (byte-swapped)
            head[0] == 0x40.toByte() && head[1] == 0x12.toByte() -> 2 // .n64 (little-endian)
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
            val whole = combined.size / 4 * 4
            var i = 0
            while (i < whole) {
                emit(combined[i], combined[i + 1], combined[i + 2], combined[i + 3]); i += 4
            }
            carry = if (whole < combined.size) combined.copyOfRange(whole, combined.size) else ByteArray(0)
        }
        if (carry.isNotEmpty()) digest.update(carry)
    }

    private fun InputStream.readNBytesCompat(dst: ByteArray): Int {
        var total = 0
        while (total < dst.size) {
            val n = read(dst, total, dst.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    // ---- Sibling files (cue/bin, gdi tracks) for the native hasher ----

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
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null,
            )
        }.getOrNull() ?: return null
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (c.moveToNext()) {
                val name = c.getString(nameIdx) ?: continue
                if (name.equals(fileName, ignoreCase = true)) {
                    val id = c.getString(idIdx) ?: continue
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                }
            }
        }
        return null
    }

    /** A detached fd for [fileName] in the same folder as [gameUri], or -1. */
    fun openSiblingFd(context: Context, gameUri: Uri, fileName: String): Int {
        val uri = findSiblingUri(context, gameUri, fileName) ?: return -1
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return -1
        val fd = pfd.detachFd()
        pfd.close()
        return fd
    }
}
