package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * v0.4.5 (B48): Cocoon-style Steam login — the Steam mobile auth
 * flow, not OpenID and not the Steam Web API key.
 *
 * The app itself starts a QR session
 * (IAuthenticationService/BeginAuthSessionViaQR), renders the
 * returned challenge URL as a QR code, and the user scans it with
 * the Steam Mobile app and approves there. Polling
 * (PollAuthSessionStatus) then yields a refresh token + access
 * token. The access token unlocks Steam's token-based friends
 * endpoints (ISteamUserOAuth) directly — no Web API key, no Steam
 * profile/ID typing, and the friends list is the user's OWN list,
 * so it does not need a public profile.
 *
 * Wire format: these endpoints take protobuf (`input_protobuf_encoded`,
 * base64, multipart form) and answer protobuf bytes — the same
 * shape as the reference implementations (DoctorMcKay/node-steam-
 * session, Longi94/JavaSteam). The messages here are hand-encoded
 * with the tiny [ProtoWriter]/[ProtoReader] below, using the field
 * numbers from steammessages_auth.steamclient.proto:
 *
 * - CAuthentication_DeviceDetails: 1 device_friendly_name (string),
 *   2 platform_type (enum), 3 os_type (int32), 4 gaming_device_type
 *   (uint32). SteamClient platform = 1, AndroidUnknown os = -500.
 *   The platform decides the refresh token's JWT audience, and that
 *   decides what the token may do: MobileApp (3) mints aud
 *   [web, mobile], SteamClient (1) mints aud [web, client]. Steam
 *   chat logs on to a CM server with the refresh token, and CM
 *   logon requires the `client` audience — a MobileApp token is
 *   rejected there with EResult 5 (InvalidPassword), which is the
 *   "couldn't connect (code 5)" Chris hit on-device (Dec 10, 2026),
 *   fresh QR login included. So Rift signs in as SteamClient; the
 *   `web` audience still covers the HTTPS friends endpoints.
 * - BeginAuthSessionViaQR_Request: 3 device_details (message).
 *   Response: 1 client_id (uint64), 2 challenge_url (string),
 *   3 request_id (bytes), 4 interval (float), 5 allowed_confirmations.
 * - PollAuthSessionStatus_Request: 1 client_id (uint64),
 *   2 request_id (bytes). Response: 1 new_client_id (uint64),
 *   2 new_challenge_url (string), 3 refresh_token (string),
 *   4 access_token (string), 6 account_name (string).
 * - AccessToken_GenerateForApp_Request: 1 refresh_token (string),
 *   2 steamid (fixed64), 3 renewal_type (enum: None = 0).
 *   Response: 1 access_token (string), 2 refresh_token (string).
 *
 * The refresh token is a credential: it lives in
 * EncryptedSharedPreferences (AES256-GCM, Keystore-backed) plus an
 * in-memory copy, never in plain DataStore, and is never logged.
 * The SteamID comes from the refresh token's JWT `sub` claim.
 * Access tokens are short-lived; [refreshAccessToken] mints a new
 * one from the stored refresh token when a friends call 401s.
 *
 * Replaces the B45–B47 OpenID flow (SteamSignIn.kt, deleted):
 * OpenID only ever yielded the SteamID64, which is why the friends
 * list still demanded the API key. This flow yields the tokens
 * that actually unlock the friends list.
 */
object SteamAuth {
    private const val TAG = "SteamAuth"
    private const val AUTH_BASE = "https://api.steampowered.com/IAuthenticationService"
    private const val MOBILE_UA = "okhttp/4.9.2"
    private const val MOBILE_COOKIE = "mobileClient=android; mobileClientVersion=777777 3.10.3"
    private const val PLATFORM_STEAM_CLIENT = 1L
    private const val OS_ANDROID_UNKNOWN = -500L
    private const val GAMING_DEVICE_TYPE = 528L

    /** A signed-in Steam session: what the QR approval hands back. */
    data class SteamTokens(
        val refreshToken: String,
        val accessToken: String,
        val steamId: String,
        val accountName: String?,
    )

    /** A live QR challenge: render [challengeUrl] and poll. */
    data class QrSession(
        val clientId: Long,
        val requestId: ByteArray,
        val challengeUrl: String,
        /** Seconds between polls, as Steam asked. */
        val intervalSeconds: Float,
    )

    sealed interface QrStart {
        data class Started(val session: QrSession) : QrStart
        data object NetworkError : QrStart
        data class HttpError(val code: Int) : QrStart
        /** Steam refused the request (bad eresult) — retry later. */
        data object Failed : QrStart
    }

    sealed interface PollOutcome {
        /** Not approved yet; [session] carries any refreshed
         * challenge URL / client id Steam sent back. */
        data class Waiting(val session: QrSession) : PollOutcome
        data class Authenticated(val tokens: SteamTokens) : PollOutcome
        /** Steam says the session is dead (expired / not found) —
         * start a fresh QR session. */
        data object Expired : PollOutcome
        /** Network failure — keep the session and poll again. */
        data object NetworkError : PollOutcome
        data class HttpError(val code: Int) : PollOutcome
    }

    // ---- token storage (encrypted, never plain) ----

    private const val PREFS_NAME = "steam_tokens"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_STEAM_ID = "steam_id"
    private const val KEY_ACCOUNT = "account_name"
    /** Platform the stored refresh token was minted for. Absent on
     * tokens saved before the SteamClient switch (those are
     * MobileApp tokens and cannot log on to CM — see loadTokens). */
    private const val KEY_PLATFORM = "token_platform"

    /** In-memory copy, so sign-in still works in this process if
     * the encrypted store is ever unavailable. */
    @Volatile
    private var memoryTokens: SteamTokens? = null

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
        Log.w(TAG, "encrypted token store unavailable: ${it.message}")
    }.getOrNull()

    fun loadTokens(context: Context): SteamTokens? {
        memoryTokens?.let { return it }
        val prefs = encryptedPrefs(context) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null).orEmpty()
        val access = prefs.getString(KEY_ACCESS, null).orEmpty()
        val steamId = prefs.getString(KEY_STEAM_ID, null).orEmpty()
        if (refresh.isBlank() || access.isBlank() || steamId.isBlank()) return null
        // Tokens minted before the SteamClient switch are MobileApp
        // tokens (aud [web, mobile]): fine for the friends list, but
        // CM chat logon rejects them with EResult 5 and there is no
        // way to convert one — only a fresh QR sign-in mints a
        // SteamClient token. Report signed-out so the friends tab
        // shows the QR sign-in once, instead of chat failing forever
        // with no sign-out path to fix it. The platform marker keeps
        // tokens minted by the current flow trusted even if Steam
        // ever changes the audience shape, so this cannot loop.
        if (prefs.getLong(KEY_PLATFORM, 0L) != PLATFORM_STEAM_CLIENT) {
            val audiences = tokenAudiences(refresh)
            if ("mobile" in audiences && "client" !in audiences) {
                Log.i(TAG, "stored token is MobileApp-platform; fresh QR sign-in needed for chat")
                return null
            }
        }
        return SteamTokens(
            refreshToken = refresh,
            accessToken = access,
            steamId = steamId,
            accountName = prefs.getString(KEY_ACCOUNT, null),
        ).also { memoryTokens = it }
    }

    fun saveTokens(context: Context, tokens: SteamTokens) {
        memoryTokens = tokens
        runCatching {
            encryptedPrefs(context)?.edit()
                ?.putString(KEY_REFRESH, tokens.refreshToken)
                ?.putString(KEY_ACCESS, tokens.accessToken)
                ?.putString(KEY_STEAM_ID, tokens.steamId)
                ?.putString(KEY_ACCOUNT, tokens.accountName)
                ?.putLong(KEY_PLATFORM, PLATFORM_STEAM_CLIENT)
                ?.apply()
        }.onFailure { Log.w(TAG, "could not save tokens: ${it.message}") }
    }

    /** Swap in a freshly minted access token (and a rotated refresh
     * token, when Steam sent one). */
    fun updateAccessToken(context: Context, accessToken: String, refreshToken: String? = null) {
        val current = loadTokens(context) ?: return
        saveTokens(
            context,
            current.copy(
                accessToken = accessToken,
                refreshToken = refreshToken?.takeIf { it.isNotBlank() } ?: current.refreshToken,
            ),
        )
    }

    fun clearTokens(context: Context) {
        memoryTokens = null
        runCatching { encryptedPrefs(context)?.edit()?.clear()?.apply() }
            .onFailure { Log.w(TAG, "could not clear tokens: ${it.message}") }
    }

    // ---- QR session ----

    /**
     * Start a QR login session. The caller renders
     * [QrSession.challengeUrl] as a QR code and polls with [poll].
     */
    suspend fun beginQrSession(): QrStart = withContext(Dispatchers.IO) {
        val deviceDetails = ProtoWriter()
            .stringField(1, deviceFriendlyName())
            .varintField(2, PLATFORM_STEAM_CLIENT)
            .varintField(3, OS_ANDROID_UNKNOWN)
            .varintField(4, GAMING_DEVICE_TYPE)
            .toByteArray()
        val body = ProtoWriter()
            .messageField(3, deviceDetails)
            .toByteArray()
        when (val post = postProtobuf("BeginAuthSessionViaQR", body)) {
            is PostResult.Ok -> {
                val fields = ProtoReader(post.bytes).fields()
                val challenge = fields.string(2)
                val requestId = fields.bytes(3)
                val clientId = fields.varint(1)
                val interval = fields.float(4)
                if (challenge.isNullOrBlank() || requestId == null || clientId == null) {
                    Log.w(TAG, "BeginAuthSessionViaQR: incomplete response")
                    QrStart.Failed
                } else {
                    QrStart.Started(
                        QrSession(
                            clientId = clientId,
                            requestId = requestId,
                            challengeUrl = challenge,
                            intervalSeconds = interval ?: 5f,
                        ),
                    )
                }
            }
            PostResult.NetworkError -> QrStart.NetworkError
            is PostResult.HttpError -> QrStart.HttpError(post.code)
            is PostResult.EresultError -> {
                Log.w(TAG, "BeginAuthSessionViaQR: eresult ${post.code}")
                QrStart.Failed
            }
        }
    }

    /** One poll. Call again after [QrSession.intervalSeconds] while
     * the outcome is [PollOutcome.Waiting]. */
    suspend fun poll(session: QrSession): PollOutcome = withContext(Dispatchers.IO) {
        val body = ProtoWriter()
            .varintField(1, session.clientId)
            .bytesField(2, session.requestId)
            .toByteArray()
        when (val post = postProtobuf("PollAuthSessionStatus", body)) {
            is PostResult.Ok -> {
                val fields = ProtoReader(post.bytes).fields()
                val refresh = fields.string(3).orEmpty()
                val access = fields.string(4).orEmpty()
                if (refresh.isNotBlank() && access.isNotBlank()) {
                    val steamId = steamIdFromJwt(refresh) ?: steamIdFromJwt(access)
                    if (steamId.isNullOrBlank()) {
                        Log.w(TAG, "poll: tokens arrived but no steamid in JWT")
                        PollOutcome.Expired
                    } else {
                        PollOutcome.Authenticated(
                            SteamTokens(
                                refreshToken = refresh,
                                accessToken = access,
                                steamId = steamId,
                                accountName = fields.string(6),
                            ),
                        )
                    }
                } else {
                    val newClientId = fields.varint(1) ?: session.clientId
                    val newUrl = fields.string(2)?.takeIf { it.isNotBlank() }
                    PollOutcome.Waiting(
                        session.copy(
                            clientId = newClientId,
                            challengeUrl = newUrl ?: session.challengeUrl,
                        ),
                    )
                }
            }
            PostResult.NetworkError -> PollOutcome.NetworkError
            is PostResult.HttpError -> PollOutcome.HttpError(post.code)
            is PostResult.EresultError -> {
                Log.i(TAG, "poll: eresult ${post.code} (session dead)")
                PollOutcome.Expired
            }
        }
    }

    /**
     * Mint a fresh access token from a stored refresh token
     * (renewal None). HTTPS first; when Steam refuses there, fall
     * back to the same call over an authenticated CM session —
     * since Apr 2025 Steam only honors GenerateAccessTokenForApp
     * over HTTPS for WebBrowser/MobileApp tokens, and answers
     * AccessDenied for SteamClient tokens unless the request rides
     * a logged-on CM connection (node-steam-session docs). Returns
     * the new access token, plus a rotated
     * refresh token when Steam sent one — Steam rotates the refresh
     * token when it mints a new access token, so the caller must
     * store the rotated one: the old refresh token is dead after
     * rotation, and reusing it fails the next refresh, drops the
     * session, and forces a brand-new QR sign-in — the "new device
     * login" Steam keeps flagging. Null when Steam refuses (revoked
     * / expired refresh token — the user must sign in again).
     */
    data class RefreshedTokens(val accessToken: String, val refreshToken: String?)

    suspend fun refreshAccessToken(tokens: SteamTokens): RefreshedTokens? {
        refreshAccessTokenHttps(tokens.refreshToken, tokens.steamId)?.let { return it }
        Log.i(TAG, "HTTPS refresh refused; trying over CM")
        val viaCm = SteamCmClient.generateAccessToken(
            refreshToken = tokens.refreshToken,
            accountName = tokens.accountName,
            steamId = tokens.steamId,
        ) ?: return null
        return RefreshedTokens(viaCm.accessToken, viaCm.refreshToken)
    }

    private suspend fun refreshAccessTokenHttps(
        refreshToken: String,
        steamId: String,
    ): RefreshedTokens? =
        withContext(Dispatchers.IO) {
            val id = steamId.toLongOrNull() ?: return@withContext null
            val body = ProtoWriter()
                .stringField(1, refreshToken)
                .fixed64Field(2, id)
                .varintField(3, 0L)
                .toByteArray()
            when (val post = postProtobuf("GenerateAccessTokenForApp", body)) {
                is PostResult.Ok -> {
                    val fields = ProtoReader(post.bytes).fields()
                    val access = fields.string(1)
                    if (access.isNullOrBlank()) {
                        Log.w(TAG, "refresh: empty access token")
                        null
                    } else {
                        // Field 2 is the rotated refresh token when
                        // Steam sent one — never reuse the old one.
                        RefreshedTokens(
                            access,
                            fields.string(2)?.takeIf { it.isNotBlank() },
                        )
                    }
                }
                is PostResult.EresultError -> {
                    Log.w(TAG, "refresh: eresult ${post.code}")
                    null
                }
                else -> null
            }
        }

    /** The SteamID64 in a Steam JWT's `sub` claim. */
    fun steamIdFromJwt(token: String): String? = runCatching {
        val parts = token.split(".")
        if (parts.size != 3) return null
        val payload = parts[1]
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        val json = String(Base64.decode(padded, Base64.URL_SAFE), Charsets.UTF_8)
        // optString's fallback is a plain String (no nullability
        // annotation), so use "" and let takeIf reject it — passing
        // a null literal compiles with a "Java type mismatch" warning.
        JSONObject(json).optString("sub", "").takeIf { it.length == 17 && it.all(Char::isDigit) }
    }.getOrNull()

    /** The JWT `aud` claim of a Steam token (e.g. [web, client]).
     * Audience names only — never the token itself — so callers may
     * log or branch on them safely. */
    fun tokenAudiences(token: String): Set<String> = runCatching {
        val parts = token.split(".")
        if (parts.size != 3) return emptySet()
        val payload = parts[1]
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        val json = String(Base64.decode(padded, Base64.URL_SAFE), Charsets.UTF_8)
        audiencesFromPayloadJson(json)
    }.getOrDefault(emptySet())

    /** Parse `aud` (array or single string) out of a JWT payload.
     * Pure string work so it unit-tests on the JVM. */
    internal fun audiencesFromPayloadJson(json: String): Set<String> {
        val array = Regex("\"aud\"\\s*:\\s*\\[([^\\]]*)\\]").find(json)
        if (array != null) {
            return Regex("\"([^\"]+)\"").findAll(array.groupValues[1])
                .map { it.groupValues[1] }.toSet()
        }
        val single = Regex("\"aud\"\\s*:\\s*\"([^\"]+)\"").find(json)
        return single?.let { setOf(it.groupValues[1]) } ?: emptySet()
    }

    /** What Steam shows this device as in its session list. */
    private fun deviceFriendlyName(): String = "Rift on ${Build.MODEL ?: "Odin"}"

    // ---- transport ----

    private sealed interface PostResult {
        data class Ok(val bytes: ByteArray) : PostResult
        data object NetworkError : PostResult
        data class HttpError(val code: Int) : PostResult
        /** Steam answered with a non-OK x-eresult. */
        data class EresultError(val code: Int) : PostResult
    }

    /**
     * POST a protobuf request as multipart `input_protobuf_encoded`
     * (the mobile app's shape) and return the raw protobuf response
     * bytes. The x-eresult header judges the call — 1 is OK.
     * Nothing secret is logged: no tokens, no challenge URL.
     *
     * A dropped connection retries with exponential backoff (up to
     * 3 attempts, ~1s then ~2s) instead of failing the sign-in at
     * once. Only transport failures retry — an HTTP status or a bad
     * eresult is Steam answering, not a drop, so those never retry.
     * (Runs on Dispatchers.IO, so the brief sleep is fine.)
     */
    private fun postProtobuf(method: String, body: ByteArray): PostResult {
        var backoffMs = 1_000L
        repeat(3) { attempt ->
            var connection: HttpURLConnection? = null
            try {
                val boundary = "----rift${System.currentTimeMillis()}"
                val encoded = Base64.encodeToString(body, Base64.NO_WRAP)
                connection = URL("$AUTH_BASE/$method/v1/").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", MOBILE_UA)
                connection.setRequestProperty("Cookie", MOBILE_COOKIE)
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                val head = ("--$boundary\r\nContent-Disposition: form-data; " +
                    "name=\"input_protobuf_encoded\"\r\n\r\n").toByteArray(Charsets.UTF_8)
                val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
                connection.outputStream.use { out ->
                    out.write(head)
                    out.write(encoded.toByteArray(Charsets.UTF_8))
                    out.write(tail)
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "IAuthenticationService/$method HTTP $code")
                    return PostResult.HttpError(code)
                }
                val eresult = connection.getHeaderField("x-eresult")?.toIntOrNull()
                if (eresult != null && eresult != 1) return PostResult.EresultError(eresult)
                val bytes = connection.inputStream.use { it.readBytes() }
                return PostResult.Ok(bytes)
            } catch (e: Exception) {
                Log.w(TAG, "IAuthenticationService/$method failed (attempt ${attempt + 1}): ${e.message}")
                if (attempt == 2) return PostResult.NetworkError
                Thread.sleep(backoffMs)
                backoffMs *= 2
            } finally {
                connection?.disconnect()
            }
        }
        return PostResult.NetworkError
    }

    // ---- minimal protobuf wire helpers ----

    /** Write-only protobuf encoder: tags + varints + fixed + bytes. */
    private class ProtoWriter {
        private val out = ByteArrayOutputStream()

        private fun tag(field: Int, wireType: Int) = writeVarint(((field shl 3) or wireType).toLong())

        private fun writeVarint(value: Long) {
            var v = value
            while (true) {
                if ((v and -0x80L) == 0L) {
                    out.write(v.toInt())
                    return
                }
                out.write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
        }

        fun varintField(field: Int, value: Long): ProtoWriter {
            tag(field, 0)
            writeVarint(value)
            return this
        }

        fun fixed64Field(field: Int, value: Long): ProtoWriter {
            tag(field, 1)
            for (i in 0 until 8) out.write(((value ushr (i * 8)) and 0xFF).toInt())
            return this
        }

        fun stringField(field: Int, value: String): ProtoWriter =
            bytesField(field, value.toByteArray(Charsets.UTF_8))

        fun bytesField(field: Int, value: ByteArray): ProtoWriter {
            tag(field, 2)
            writeVarint(value.size.toLong())
            out.write(value)
            return this
        }

        fun messageField(field: Int, value: ByteArray): ProtoWriter = bytesField(field, value)

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    /** Read-only protobuf decoder: field number -> values. Unknown
     * fields are skipped, so a newer response shape still parses. */
    private class ProtoReader(private val bytes: ByteArray) {
        sealed interface Value {
            data class Varint(val v: Long) : Value
            data class Fixed64(val v: Long) : Value
            data class Bytes(val v: ByteArray) : Value
            data class Fixed32(val v: Int) : Value
        }

        class Fields(private val map: Map<Int, List<Value>>) {
            fun varint(field: Int): Long? =
                map[field]?.firstOrNull()?.let { (it as? Value.Varint)?.v }

            fun string(field: Int): String? =
                bytes(field)?.let { String(it, Charsets.UTF_8) }

            fun bytes(field: Int): ByteArray? =
                map[field]?.firstOrNull()?.let { (it as? Value.Bytes)?.v }

            fun float(field: Int): Float? =
                map[field]?.firstOrNull()?.let { (it as? Value.Fixed32)?.let { f -> Float.fromBits(f.v) } }
        }

        fun fields(): Fields {
            val map = mutableMapOf<Int, MutableList<Value>>()
            var pos = 0
            fun readVarint(): Long {
                var result = 0L
                var shift = 0
                while (pos < bytes.size && shift < 70) {
                    val b = bytes[pos++].toInt() and 0xFF
                    result = result or ((b and 0x7F).toLong() shl shift)
                    if ((b and 0x80) == 0) return result
                    shift += 7
                }
                return result
            }
            while (pos < bytes.size) {
                val tag = readVarint()
                val field = (tag ushr 3).toInt()
                when ((tag and 0x7).toInt()) {
                    0 -> map.getOrPut(field) { mutableListOf() }.add(Value.Varint(readVarint()))
                    1 -> {
                        var v = 0L
                        for (i in 0 until 8) v = v or ((bytes[pos++].toLong() and 0xFF) shl (i * 8))
                        map.getOrPut(field) { mutableListOf() }.add(Value.Fixed64(v))
                    }
                    2 -> {
                        val len = readVarint().toInt().coerceIn(0, bytes.size - pos)
                        val v = bytes.copyOfRange(pos, pos + len)
                        pos += len
                        map.getOrPut(field) { mutableListOf() }.add(Value.Bytes(v))
                    }
                    5 -> {
                        var v = 0
                        for (i in 0 until 4) v = v or ((bytes[pos++].toInt() and 0xFF) shl (i * 8))
                        map.getOrPut(field) { mutableListOf() }.add(Value.Fixed32(v))
                    }
                    else -> return Fields(map)
                }
            }
            return Fields(map)
        }
    }
}
