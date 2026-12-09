package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Steam QR token login (B47-B50, "Cocoon-style"). No Steam Web API key.
 *
 * Hand-rolled protobuf over Steam's mobile-auth endpoints
 * (IAuthenticationService): BeginAuthSessionViaQR, then
 * PollAuthSessionStatus at Steam's interval, then
 * GenerateAccessTokenForApp to refresh. The SteamID64 comes from the
 * refresh-token JWT "sub" claim. Tokens live encrypted on-device in
 * EncryptedSharedPreferences ("steam_tokens"); if the keystore is
 * unavailable they are kept in memory only for this run.
 */
object SteamAuth {
    private const val TAG = "SteamAuth"
    private const val AUTH_BASE = "https://api.steampowered.com/IAuthenticationService/"
    private const val MOBILE_UA = "okhttp/4.9.2"
    private const val MOBILE_COOKIE = "mobileClient=android; mobileClientVersion=777777 3.10.3"
    private const val PLATFORM_MOBILE_APP = 3L
    private const val OS_ANDROID_UNKNOWN = -500L
    private const val GAMING_DEVICE_TYPE = 528L

    private const val PREFS = "steam_tokens"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_STEAM_ID = "steam_id"
    private const val KEY_ACCOUNT = "account_name"

    data class SteamTokens(
        val refreshToken: String,
        val accessToken: String,
        val steamId: String,
        val accountName: String?,
    )

    class QrSession(
        val clientId: Long,
        val requestId: ByteArray,
        val challengeUrl: String,
        val intervalSeconds: Float,
    ) {
        fun copy(clientId: Long = this.clientId, challengeUrl: String = this.challengeUrl) =
            QrSession(clientId, requestId, challengeUrl, intervalSeconds)
    }

    sealed interface QrStart {
        data class Ok(val session: QrSession) : QrStart
        data object Failed : QrStart
    }

    sealed interface PollOutcome {
        data class Waiting(val session: QrSession) : PollOutcome
        data class Authenticated(val tokens: SteamTokens) : PollOutcome
        data object Expired : PollOutcome
        data object NetworkError : PollOutcome
        data class HttpError(val code: Int) : PollOutcome
    }

    private sealed interface PostResult {
        class Ok(val bytes: ByteArray) : PostResult
        data object NetworkError : PostResult
        data class HttpError(val code: Int) : PostResult
        data class EresultError(val code: Int) : PostResult
    }

    // ---- Token store ----

    private val _tokens = MutableStateFlow<SteamTokens?>(null)
    /** Current tokens (null = signed out). Call [init] once to load them. */
    val tokens: StateFlow<SteamTokens?> = _tokens.asStateFlow()
    @Volatile private var memoryTokens: SteamTokens? = null
    @Volatile private var loaded = false

    private fun encryptedPrefs(context: Context): SharedPreferences? = runCatching {
        val key = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext, PREFS, key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.onFailure { Log.w(TAG, "encrypted token store unavailable: ${it.javaClass.simpleName}") }.getOrNull()

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        _tokens.value = loadTokens(context)
    }

    fun loadTokens(context: Context): SteamTokens? {
        memoryTokens?.let { return it }
        val p = encryptedPrefs(context) ?: return null
        val refresh = p.getString(KEY_REFRESH, null) ?: return null
        val access = p.getString(KEY_ACCESS, null) ?: return null
        val id = p.getString(KEY_STEAM_ID, null) ?: return null
        return SteamTokens(refresh, access, id, p.getString(KEY_ACCOUNT, null))
    }

    fun saveTokens(context: Context, t: SteamTokens) {
        _tokens.value = t
        val p = encryptedPrefs(context)
        if (p == null) {
            memoryTokens = t
            return
        }
        runCatching {
            p.edit()
                .putString(KEY_REFRESH, t.refreshToken)
                .putString(KEY_ACCESS, t.accessToken)
                .putString(KEY_STEAM_ID, t.steamId)
                .putString(KEY_ACCOUNT, t.accountName)
                .apply()
        }.onFailure {
            memoryTokens = t
            Log.w(TAG, "could not save tokens: ${it.javaClass.simpleName}")
        }
    }

    private fun updateAccessToken(context: Context, access: String) {
        val cur = _tokens.value ?: return
        saveTokens(context, cur.copy(accessToken = access))
    }

    fun clearTokens(context: Context) {
        memoryTokens = null
        _tokens.value = null
        runCatching { encryptedPrefs(context)?.edit()?.clear()?.apply() }
            .onFailure { Log.w(TAG, "could not clear tokens: ${it.javaClass.simpleName}") }
    }

    // ---- Auth flow ----

    private fun deviceFriendlyName(): String = "Rift on " + (Build.MODEL ?: "Android")

    suspend fun beginQrSession(): QrStart = withContext(Dispatchers.IO) {
        val deviceDetails = ProtoWriter()
            .stringField(1, deviceFriendlyName())
            .varintField(2, PLATFORM_MOBILE_APP)
            .varintField(3, OS_ANDROID_UNKNOWN)
            .varintField(4, GAMING_DEVICE_TYPE)
            .toByteArray()
        val body = ProtoWriter().messageField(3, deviceDetails).toByteArray()
        when (val post = postProtobuf("BeginAuthSessionViaQR", body)) {
            is PostResult.Ok -> {
                val f = ProtoReader(post.bytes).fields()
                val clientId = f.varint(1)
                val url = f.string(2)
                val requestId = f.bytes(3)
                val interval = f.float(4) ?: 5f
                if (clientId == null || url.isNullOrBlank() || requestId == null) {
                    Log.w(TAG, "BeginAuthSessionViaQR: incomplete response")
                    QrStart.Failed
                } else QrStart.Ok(QrSession(clientId, requestId, url, interval))
            }
            is PostResult.EresultError -> {
                Log.w(TAG, "BeginAuthSessionViaQR: eresult ${post.code}"); QrStart.Failed
            }
            else -> QrStart.Failed
        }
    }

    suspend fun poll(session: QrSession): PollOutcome = withContext(Dispatchers.IO) {
        val body = ProtoWriter().varintField(1, session.clientId).bytesField(2, session.requestId).toByteArray()
        when (val post = postProtobuf("PollAuthSessionStatus", body)) {
            is PostResult.Ok -> {
                val f = ProtoReader(post.bytes).fields()
                val refresh = f.string(3)
                val access = f.string(4)
                if (!refresh.isNullOrBlank() && !access.isNullOrBlank()) {
                    val steamId = steamIdFromJwt(refresh)
                    if (steamId == null) {
                        Log.w(TAG, "poll: tokens arrived but no steamid in JWT")
                        PollOutcome.Expired
                    } else PollOutcome.Authenticated(SteamTokens(refresh, access, steamId, f.string(6)))
                } else {
                    val newClient = f.varint(1)
                    val newUrl = f.string(2)?.takeIf { it.isNotBlank() }
                    PollOutcome.Waiting(session.copy(clientId = newClient ?: session.clientId, challengeUrl = newUrl ?: session.challengeUrl))
                }
            }
            PostResult.NetworkError -> PollOutcome.NetworkError
            is PostResult.HttpError -> PollOutcome.HttpError(post.code)
            is PostResult.EresultError -> {
                Log.i(TAG, "poll: eresult ${post.code} (session dead)"); PollOutcome.Expired
            }
        }
    }

    /** New access token from the stored refresh token; null when the session is dead. */
    suspend fun refreshAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        val t = _tokens.value ?: return@withContext null
        val id = t.steamId.toULongOrNull()?.toLong() ?: return@withContext null
        val body = ProtoWriter().stringField(1, t.refreshToken).fixed64Field(2, id).varintField(3, 0L).toByteArray()
        when (val post = postProtobuf("GenerateAccessTokenForApp", body)) {
            is PostResult.Ok -> {
                val access = ProtoReader(post.bytes).fields().string(1)
                if (access.isNullOrBlank()) {
                    Log.w(TAG, "refresh: empty access token"); null
                } else {
                    updateAccessToken(context, access); access
                }
            }
            is PostResult.EresultError -> {
                Log.w(TAG, "refresh: eresult ${post.code}"); null
            }
            else -> null
        }
    }

    /** SteamID64 from a Steam JWT's "sub" claim. */
    fun steamIdFromJwt(jwt: String): String? = runCatching {
        val payload = jwt.split('.').getOrNull(1) ?: return null
        val decoded = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
        Json.parseToJsonElement(decoded).jsonObject["sub"]?.jsonPrimitive?.content
            ?.takeIf { it.length == 17 && it.all(Char::isDigit) }
    }.getOrNull()

    private fun postProtobuf(method: String, body: ByteArray): PostResult {
        val boundary = "----rift" + System.currentTimeMillis()
        val encoded = Base64.encodeToString(body, Base64.NO_WRAP)
        var c: HttpURLConnection? = null
        return try {
            c = (URL("$AUTH_BASE$method/v1/").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", MOBILE_UA)
                setRequestProperty("Cookie", MOBILE_COOKIE)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            c.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"input_protobuf_encoded\"\r\n\r\n".toByteArray())
                out.write(encoded.toByteArray())
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val code = c.responseCode
            if (code != 200) {
                Log.w(TAG, "IAuthenticationService/$method HTTP $code")
                return PostResult.HttpError(code)
            }
            val eresult = c.getHeaderField("x-eresult")?.toIntOrNull()
            if (eresult != null && eresult != 1) return PostResult.EresultError(eresult)
            PostResult.Ok(c.inputStream.use { it.readBytes() })
        } catch (e: Exception) {
            Log.w(TAG, "IAuthenticationService/$method failed: ${e.javaClass.simpleName}")
            PostResult.NetworkError
        } finally {
            c?.disconnect()
        }
    }

    // ---- Minimal protobuf ----

    class ProtoWriter {
        private val out = ByteArrayOutputStream()
        private fun writeVarint(value: Long) {
            var v = value
            while (v and 0x7FL.inv() != 0L) {
                out.write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
            out.write(v.toInt())
        }
        fun varintField(field: Int, value: Long) = apply { writeVarint((field.toLong() shl 3) or 0); writeVarint(value) }
        fun fixed64Field(field: Int, value: Long) = apply {
            writeVarint((field.toLong() shl 3) or 1)
            for (i in 0 until 8) out.write(((value ushr (8 * i)) and 0xFF).toInt())
        }
        fun stringField(field: Int, value: String) = bytesField(field, value.toByteArray(Charsets.UTF_8))
        fun bytesField(field: Int, value: ByteArray) = apply {
            writeVarint((field.toLong() shl 3) or 2); writeVarint(value.size.toLong()); out.write(value)
        }
        fun messageField(field: Int, value: ByteArray) = bytesField(field, value)
        fun toByteArray(): ByteArray = out.toByteArray()
    }

    class ProtoReader(private val buf: ByteArray) {
        private var pos = 0

        class Fields(private val map: Map<Int, Any>) {
            fun varint(f: Int): Long? = map[f] as? Long
            fun bytes(f: Int): ByteArray? = map[f] as? ByteArray
            fun string(f: Int): String? = bytes(f)?.toString(Charsets.UTF_8)
            fun float(f: Int): Float? = (map[f] as? Int)?.let { java.lang.Float.intBitsToFloat(it) }
        }

        private fun varint(): Long {
            var result = 0L
            var shift = 0
            while (pos < buf.size) {
                val b = buf[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) break
                shift += 7
            }
            return result
        }

        /** First occurrence of each field. Varint → Long, length-delimited → ByteArray, fixed32 → Int, fixed64 → Long. */
        fun fields(): Fields {
            val map = HashMap<Int, Any>()
            try { while (pos < buf.size) {
                val tag = varint()
                val field = (tag ushr 3).toInt()
                val value: Any = when ((tag and 7).toInt()) {
                    0 -> varint()
                    1 -> { var v = 0L; for (i in 0 until 8) v = v or ((buf[pos + i].toLong() and 0xFF) shl (8 * i)); pos += 8; v }
                    2 -> { val len = varint().toInt(); val b = buf.copyOfRange(pos, pos + len); pos += len; b }
                    5 -> { var v = 0; for (i in 0 until 4) v = v or ((buf[pos + i].toInt() and 0xFF) shl (8 * i)); pos += 4; v }
                    else -> break
                }
                map.putIfAbsent(field, value)
            } } catch (_: IndexOutOfBoundsException) {
                // Truncated message: keep what parsed.
            }
            return Fields(map)
        }
    }
}
