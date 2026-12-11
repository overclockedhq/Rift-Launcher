package com.overclocked.launcher.data

import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.random.Random

/**
 * Pure, Android-free Steam CM wire protocol: protobuf helpers, CM
 * message framing, and WebSocket framing.
 *
 * Verified against SteamKit2 (master, Dec 2026) and node-steam-user
 * (master): the CM WebSocket is `wss://<host>:<port>/cmsocket/` with
 * one binary frame per raw CM message (no length prefix, no magic,
 * no channel-encrypt handshake — that handshake is TCP-only). Every
 * CM message is `[int32 LE EMsg | 0x80000000][int32 LE header len]
 * [CMsgProtoBufHeader][protobuf body]`.
 *
 * No logging and no Android imports here on purpose: the unit test
 * ([SteamCmClientTest]) runs this on the plain JVM.
 */
object SteamCmProtocol {
    const val PROTO_MASK = 0x80000000.toInt()
    const val EMSG_MULTI = 1
    const val EMSG_SERVICE_METHOD_CALL_FROM_CLIENT = 151
    /** Server→client notifications only (e.g. IncomingMessage). */
    const val EMSG_SERVICE_METHOD = 146
    /**
     * Responses to our service calls. Real responses arrive as 147
     * with target_job_name WITHOUT a "_Response" suffix — that
     * suffix is appended locally by node-steam-user, never sent by
     * the CM. Matching on 146 + "_Response" silently dropped every
     * response (history/send/token-refresh all timed out).
     */
    const val EMSG_SERVICE_METHOD_RESPONSE = 147
    const val EMSG_CLIENT_HEARTBEAT = 703
    const val EMSG_CLIENT_LOGOFF = 706
    const val EMSG_CLIENT_LOGON_RESPONSE = 751
    const val EMSG_CLIENT_LOGON = 5514
    const val EMSG_CLIENT_HELLO = 9805

    /** 0xFFFFFFFFFFFFFFFF as a signed long — "no job" in proto headers. */
    const val JOBID_NONE = -1L

    /** SteamKit2's MsgClientLogon.CurrentProtocol (node-steam-user uses 65580). */
    const val PROTOCOL_VERSION = 65581

    /** SteamKit2's client_package_version for CM logon. */
    const val CLIENT_PACKAGE_VERSION = 1771

    /** New Steam chat (unified FriendMessages service). */
    const val CHAT_MODE_NEW = 2

    const val CHAT_ENTRY_CHAT_MSG = 1
    const val CHAT_ENTRY_TYPING = 2

    const val ERESULT_OK = 1
    const val ERESULT_TRY_ANOTHER_CM = 48
    const val ERESULT_SERVICE_UNAVAILABLE = 20

    // ---- minimal protobuf wire helpers (same shape as SteamAuth's) ----

    /** Write-only protobuf encoder: tags + varints + fixed + bytes. */
    class ProtoWriter {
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

        fun fixed32Field(field: Int, value: Int): ProtoWriter {
            tag(field, 5)
            for (i in 0 until 4) out.write((value ushr (i * 8)) and 0xFF)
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
    class ProtoReader(private val bytes: ByteArray) {
        sealed interface Value {
            data class Varint(val v: Long) : Value
            data class Fixed64(val v: Long) : Value
            data class Bytes(val v: ByteArray) : Value
            data class Fixed32(val v: Int) : Value
        }

        class Fields(private val map: Map<Int, List<Value>>) {
            fun varint(field: Int): Long? =
                map[field]?.firstOrNull()?.let { (it as? Value.Varint)?.v }

            fun fixed32(field: Int): Int? =
                map[field]?.firstOrNull()?.let { (it as? Value.Fixed32)?.v }

            fun fixed64(field: Int): Long? =
                map[field]?.firstOrNull()?.let { (it as? Value.Fixed64)?.v }

            fun string(field: Int): String? =
                bytes(field)?.let { String(it, Charsets.UTF_8) }

            fun bytes(field: Int): ByteArray? =
                map[field]?.firstOrNull()?.let { (it as? Value.Bytes)?.v }

            /** Every value for a (possibly repeated) field, in order. */
            fun all(field: Int): List<Value> = map[field] ?: emptyList()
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

    // ---- CM message framing ----

    /** CMsgProtoBufHeader, only the fields Rift sets or reads. */
    data class CmHeader(
        val steamId: Long = 0L,
        val sessionId: Int = 0,
        val jobSource: Long = JOBID_NONE,
        val jobTarget: Long = JOBID_NONE,
        val targetJobName: String? = null,
        val eresult: Int? = null,
    )

    data class CmMessage(val emsg: Int, val header: CmHeader, val body: ByteArray) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is CmMessage) return false
            return emsg == other.emsg && header == other.header && body.contentEquals(other.body)
        }

        override fun hashCode(): Int {
            var result = emsg
            result = 31 * result + header.hashCode()
            result = 31 * result + body.contentHashCode()
            return result
        }
    }

    fun buildCmMessage(emsg: Int, header: CmHeader, body: ByteArray): ByteArray {
        val headerBytes = ProtoWriter().apply {
            if (header.steamId != 0L) fixed64Field(1, header.steamId)
            if (header.sessionId != 0) varintField(2, header.sessionId.toLong())
            if (header.jobSource != JOBID_NONE) fixed64Field(10, header.jobSource)
            if (header.jobTarget != JOBID_NONE) fixed64Field(11, header.jobTarget)
            header.targetJobName?.let { stringField(12, it) }
            header.eresult?.let { varintField(13, it.toLong()) }
        }.toByteArray()
        val out = ByteArrayOutputStream()
        writeInt32LE(out, emsg or PROTO_MASK)
        writeInt32LE(out, headerBytes.size)
        out.write(headerBytes)
        out.write(body)
        return out.toByteArray()
    }

    /** Parses one raw CM message. Null when the bytes are too short
     * or the header length is out of range. Non-protobuf messages
     * (proto bit clear) come back with an empty header and the rest
     * of the bytes as the body — the caller ignores them. */
    fun parseCmMessage(bytes: ByteArray): CmMessage? {
        if (bytes.size < 8) return null
        val emsgRaw = readInt32LE(bytes, 0)
        val isProto = (emsgRaw and PROTO_MASK) != 0
        val emsg = emsgRaw and PROTO_MASK.inv()
        if (!isProto) {
            return CmMessage(emsg, CmHeader(), bytes.copyOfRange(4, bytes.size))
        }
        val headerLen = readInt32LE(bytes, 4)
        if (headerLen < 0 || 8 + headerLen > bytes.size) return null
        val hf = ProtoReader(bytes.copyOfRange(8, 8 + headerLen)).fields()
        val header = CmHeader(
            steamId = hf.fixed64(1) ?: 0L,
            sessionId = hf.varint(2)?.toInt() ?: 0,
            jobSource = hf.fixed64(10) ?: JOBID_NONE,
            jobTarget = hf.fixed64(11) ?: JOBID_NONE,
            targetJobName = hf.string(12),
            eresult = hf.varint(13)?.toInt(),
        )
        return CmMessage(emsg, header, bytes.copyOfRange(8 + headerLen, bytes.size))
    }

    /** Where an inbound CM message goes. Pure routing, split out of
     * the client's reader so the dispatch rules are JVM-testable —
     * the 146/"_Response" mix-up that dropped every service
     * response lived exactly here. */
    sealed interface InboundRoute {
        data object LogonResponse : InboundRoute

        /** Complete the pending job with this id, unconditionally:
         * a 147 is by definition the answer to that job. */
        data class ServiceResponse(val job: Long) : InboundRoute

        data object IncomingMessage : InboundRoute
        data object Ignore : InboundRoute
    }

    fun routeInbound(msg: CmMessage): InboundRoute = when (msg.emsg) {
        EMSG_CLIENT_LOGON_RESPONSE -> InboundRoute.LogonResponse
        EMSG_SERVICE_METHOD_RESPONSE ->
            InboundRoute.ServiceResponse(msg.header.jobTarget)
        EMSG_SERVICE_METHOD ->
            if (msg.header.targetJobName == "FriendMessagesClient.IncomingMessage#1") {
                InboundRoute.IncomingMessage
            } else {
                // Other notifications (e.g. NotifyAckMessageEcho).
                InboundRoute.Ignore
            }
        // ClientFriendMsgIncoming (5427) has no handler in modern
        // clients — all live friend chat arrives via the unified
        // notification above. Anything else is ignored.
        else -> InboundRoute.Ignore
    }

    /** Unpacks a CMsgMulti body into its sub-messages (gunzipping
     * first when size_unzipped is set). Empty on any parse failure. */
    fun unpackMulti(body: ByteArray): List<ByteArray> {
        val f = ProtoReader(body).fields()
        val sizeUnzipped = f.varint(1)?.toInt() ?: 0
        var payload = f.bytes(2) ?: return emptyList()
        if (sizeUnzipped != 0) {
            payload = runCatching {
                GZIPInputStream(ByteArrayInputStream(payload)).readBytes()
            }.getOrNull() ?: return emptyList()
        }
        val out = mutableListOf<ByteArray>()
        var pos = 0
        while (pos + 4 <= payload.size) {
            val len = readInt32LE(payload, pos)
            pos += 4
            if (len < 0 || pos + len > payload.size) break
            out += payload.copyOfRange(pos, pos + len)
            pos += len
        }
        return out
    }

    fun readInt32LE(bytes: ByteArray, offset: Int): Int {
        var v = 0
        for (i in 0 until 4) v = v or ((bytes[offset + i].toInt() and 0xFF) shl (i * 8))
        return v
    }

    fun writeInt32LE(out: OutputStream, value: Int) {
        for (i in 0 until 4) out.write((value ushr (i * 8)) and 0xFF)
    }

    // ---- WebSocket framing (RFC 6455) ----

    sealed interface WsFrame {
        data class Binary(val payload: ByteArray) : WsFrame
        data class Ping(val payload: ByteArray) : WsFrame
        data class Pong(val payload: ByteArray) : WsFrame
        data class Close(val payload: ByteArray) : WsFrame
    }

    /** Client-to-server binary frame: FIN set, opcode 2, always
     * masked with a fresh random key (the RFC requires masking). */
    fun encodeWsBinaryFrame(payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x82) // FIN + opcode 2 (binary)
        val mask = ByteArray(4).also { Random.nextBytes(it) }
        writeWsLength(out, payload.size, masked = true)
        out.write(mask)
        for (i in payload.indices) {
            out.write(payload[i].toInt() xor mask[i % 4].toInt())
        }
        return out.toByteArray()
    }

    /** Any client control frame (pong / close): FIN set, masked. */
    fun encodeWsControlFrame(opcode: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x80 or opcode)
        val mask = ByteArray(4).also { Random.nextBytes(it) }
        writeWsLength(out, payload.size, masked = true)
        out.write(mask)
        for (i in payload.indices) {
            out.write(payload[i].toInt() xor mask[i % 4].toInt())
        }
        return out.toByteArray()
    }

    private fun writeWsLength(out: OutputStream, size: Int, masked: Boolean) {
        val maskBit = if (masked) 0x80 else 0x00
        when {
            size < 126 -> out.write(maskBit or size)
            size <= 0xFFFF -> {
                out.write(maskBit or 126)
                out.write((size ushr 8) and 0xFF)
                out.write(size and 0xFF)
            }
            else -> {
                out.write(maskBit or 127)
                // Long shift: an Int shift >= 32 wraps (ushr masks
                // by 0x1F), which would corrupt the high length bytes.
                val longSize = size.toLong()
                for (i in 7 downTo 0) out.write(((longSize ushr (i * 8)) and 0xFF).toInt())
            }
        }
    }

    /**
     * Streaming WebSocket frame reader. Returns null on clean EOF.
     * Throws [IOException] on a protocol error or an oversized
     * frame (cap 16 MiB). Fragmented data frames are reassembled;
     * control frames are returned as they arrive.
     */
    class WsFrameReader(private val input: InputStream) {
        companion object {
            const val MAX_FRAME_BYTES = 16 * 1024 * 1024
        }

        private fun readByteOrNull(): Int? {
            val b = input.read()
            return if (b == -1) null else b
        }

        private fun readFully(buf: ByteArray) {
            var off = 0
            while (off < buf.size) {
                val n = input.read(buf, off, buf.size - off)
                if (n == -1) throw IOException("websocket EOF mid-frame")
                off += n
            }
        }

        fun readFrame(): WsFrame? {
            var fragmentOpcode = -1
            val payload = ByteArrayOutputStream()
            while (true) {
                val b1 = readByteOrNull() ?: return null
                val b2 = readByteOrNull() ?: throw IOException("websocket EOF mid-header")
                val fin = (b1 and 0x80) != 0
                val opcode = b1 and 0x0F
                val masked = (b2 and 0x80) != 0
                var len = (b2 and 0x7F).toLong()
                if (len == 126L) {
                    val ext = ByteArray(2).also { readFully(it) }
                    len = ((ext[0].toInt() and 0xFF) shl 8 or (ext[1].toInt() and 0xFF)).toLong()
                } else if (len == 127L) {
                    val ext = ByteArray(8).also { readFully(it) }
                    var v = 0L
                    for (b in ext) v = (v shl 8) or (b.toInt() and 0xFF).toLong()
                    len = v
                }
                if (len < 0 || len > MAX_FRAME_BYTES) throw IOException("websocket frame too large: $len")
                val maskKey = if (masked) ByteArray(4).also { readFully(it) } else null
                val data = ByteArray(len.toInt()).also { readFully(it) }
                if (maskKey != null) {
                    for (i in data.indices) data[i] = (data[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
                when (opcode) {
                    0x0 -> { // continuation
                        payload.write(data)
                        if (fin) return WsFrame.Binary(payload.toByteArray())
                    }
                    0x2 -> { // binary
                        if (fin) return WsFrame.Binary(data)
                        fragmentOpcode = opcode
                        payload.write(data)
                    }
                    0x1 -> { // text — CM never sends it; treat like binary
                        if (fin) return WsFrame.Binary(data)
                        fragmentOpcode = opcode
                        payload.write(data)
                    }
                    0x8 -> return WsFrame.Close(data)
                    0x9 -> return WsFrame.Ping(data)
                    0xA -> return WsFrame.Pong(data)
                    else -> throw IOException("websocket unknown opcode $opcode")
                }
                // A fragmented frame keeps looping until FIN.
                if (fragmentOpcode != -1 && fin) return WsFrame.Binary(payload.toByteArray())
            }
        }
    }
}

/**
 * Steam CM (Connection Manager) client for chat: a short-lived
 * WebSocket session used only while a Steam chat thread is open.
 *
 * How it works (verified against SteamKit2 + node-steam-user, Dec 2026):
 * - CM discovery over HTTPS: `ISteamDirectory/GetCMListForConnect/v1`
 *   with `cmtype=websockets` (fallback: cmp1-sea1.steamserver.net:443).
 * - WebSocket to `wss://<host>:<port>/cmsocket/`, hand-rolled over
 *   SSLSocket (no OkHttp in the app's dependencies) with the
 *   hostname verified against the TLS session.
 * - First message is `CMsgClientHello`, then `CMsgClientLogon`.
 * - The logon uses the **refresh token** in `CMsgClientLogon.
 *   access_token` (field 108) — NOT the short-lived access token.
 *   Both SteamKit2's samples and node-steam-user do exactly this;
 *   no password and no new device fingerprint. The token must be a
 *   SteamClient-platform token (JWT aud [web, client]): CM logon
 *   checks the audience, and a MobileApp token (aud [web, mobile])
 *   is rejected with EResult 5 (InvalidPassword — not
 *   LoggedInElsewhere, which is 6; AccessDenied is 15). That was
 *   the Dec 10, 2026 on-device "couldn't connect (code 5)": Rift's
 *   QR login minted MobileApp tokens. SteamAuth now signs in as
 *   SteamClient. There is no platform_type field in the logon body
 *   itself — platform is a property of how the token was minted.
 * - Persona state is NEVER set on this session, so the desktop's
 *   presence is untouched. No machine_id is sent (steam.py proves
 *   it is optional).
 * - Sends go through the unified service (`FriendMessages.
 *   SendMessage#1` via `ServiceMethodCallFromClient`, job IDs for
 *   request/response matching); incoming messages arrive as
 *   `FriendMessagesClient.IncomingMessage#1` notifications. History
 *   is `FriendMessages.GetRecentMessages#1`. The legacy
 *   `ClientFriendMsg` path is deliberately not used — modern clients
 *   (node-steam-user, steam.py chat_mode=2) use the unified service.
 * - Heartbeat interval comes from the logon response; the session
 *   disconnects when the chat closes (hybrid design: the existing
 *   HTTPS friends path is untouched, the CM session is chat-only).
 *
 * Guard safety: this IS a second, persistent Steam session while a
 * chat is open. It authenticates with the existing refresh token,
 * so it should not trigger a Steam Guard email — but that can only
 * be proven by testing on Chris's account. The PR body carries the
 * Guard test plan. Never log tokens, URLs, or message content.
 */
object SteamCmClient {
    private const val TAG = "SteamCmClient"
    private const val DIRECTORY_URL =
        "https://api.steampowered.com/ISteamDirectory/GetCMListForConnect/v1/"
    private const val WS_FALLBACK_ENDPOINT = "cmp1-sea1.steamserver.net:443"
    private const val WS_PATH = "/cmsocket/"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val REQUEST_TIMEOUT_MS = 10_000L
    private const val LOGON_TIMEOUT_MS = 10_000L
    private const val MAX_CM_ENDPOINTS = 3
    private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

    /** OS type the QR login registered for this device (-500 = AndroidUnknown). */
    private const val OS_ANDROID_UNKNOWN = -500L

    /** Gaming device type the QR login registered (528, same as SteamAuth). */
    private const val GAMING_DEVICE_TYPE = 528L

    data class IncomingChatMessage(
        val friendSteamId: String,
        val message: String,
        val timestampSec: Int,
        val ordinal: Int,
        val localEcho: Boolean,
        val chatEntryType: Int,
    )

    sealed interface ConnectResult {
        data class Connected(val heartbeatSeconds: Int) : ConnectResult
        data class LogonFailed(val eresult: Int) : ConnectResult
        data object NetworkError : ConnectResult
        data object Timeout : ConnectResult
    }

    sealed interface SendResult {
        data class Ok(val serverTimestamp: Int, val ordinal: Int, val displayText: String) : SendResult
        data class Failed(val message: String) : SendResult
        data object NotConnected : SendResult
        data object Timeout : SendResult
    }

    data class HistoryMessage(
        val accountId: Int,
        val timestampSec: Int,
        val message: String,
        val ordinal: Int,
    )

    sealed interface HistoryResult {
        data class Ok(val messages: List<HistoryMessage>) : HistoryResult
        data class Failed(val message: String) : HistoryResult
        data object NotConnected : HistoryResult
        data object Timeout : HistoryResult
    }

    private val _incoming = MutableSharedFlow<IncomingChatMessage>(extraBufferCapacity = 64)
    val incoming: SharedFlow<IncomingChatMessage> = _incoming.asSharedFlow()

    private val _connectionLost = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val connectionLost: SharedFlow<Unit> = _connectionLost.asSharedFlow()

    @Volatile
    var isConnected: Boolean = false
        private set

    private val connectMutex = Mutex()
    private val writeLock = Any()
    private val clientScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private var socket: SSLSocket? = null
    private var wsOut: OutputStream? = null
    private var readerThread: Thread? = null
    private var heartbeatJob: Job? = null
    private var logonDeferred: CompletableDeferred<SteamCmProtocol.CmMessage>? = null
    private var ownSteamId: Long = 0L
    private var sessionId: Int = 0
    private var lastHeartbeatSeconds: Int = 30
    /**
     * Bumped on every socket close. The reader thread captures the
     * generation it started with; its exit only counts as an
     * unexpected disconnect when the generation still matches —
     * otherwise our own [disconnect] already closed the socket and
     * the EOF is expected (and must not emit a stale
     * [connectionLost] that the next chat open would pick up).
     */
    @Volatile
    private var sessionGeneration: Int = 0
    private val nextJobId = AtomicLong(0)
    private val pending =
        ConcurrentHashMap<Long, CompletableDeferred<SteamCmProtocol.CmMessage>>()

    private fun deviceFriendlyName(): String = "Rift on ${Build.MODEL ?: "Odin"}"

    // ---- connection ----

    /**
     * Connects and logs on with the stored refresh token. Returns
     * [ConnectResult.Connected] only after the CM answered the logon
     * with EResult.OK. Auth failures ([ConnectResult.LogonFailed])
     * are terminal for this attempt — other CMs would reject the same
     * token — while transport failures move on to the next endpoint.
     */
    suspend fun connect(
        refreshToken: String,
        accountName: String?,
        steamId: String,
    ): ConnectResult = withContext(Dispatchers.IO) {
        connectMutex.withLock {
            if (isConnected) return@withContext ConnectResult.Connected(lastHeartbeatSeconds)
            val endpoints = discoverCmEndpoints()
            var lastError: ConnectResult = ConnectResult.NetworkError
            for (endpoint in endpoints.take(MAX_CM_ENDPOINTS)) {
                when (val r = tryConnectOne(endpoint, refreshToken, accountName, steamId)) {
                    is ConnectResult.Connected -> return@withContext r
                    is ConnectResult.LogonFailed -> return@withContext r
                    else -> lastError = r
                }
            }
            lastError
        }
    }

    data class GeneratedTokens(val accessToken: String, val refreshToken: String?)

    /**
     * Mint a fresh access token over an authenticated CM session
     * (`Authentication.GenerateAccessTokenForApp#1`, renewal None).
     * Steam refuses this call over HTTPS for SteamClient tokens
     * (AccessDenied) and only honors it on a logged-on CM
     * connection, so [SteamAuth.refreshAccessToken] falls back to
     * here. Opens a short-lived session when chat is not already
     * connected, and leaves an existing chat session alone. Returns
     * the new access token plus a rotated refresh token when Steam
     * sent one (store it — the old one dies on rotation).
     */
    suspend fun generateAccessToken(
        refreshToken: String,
        accountName: String?,
        steamId: String,
    ): GeneratedTokens? {
        val id = steamId.toLongOrNull() ?: return null
        val wasConnected = isConnected
        if (connect(refreshToken, accountName, steamId) !is ConnectResult.Connected) {
            return null
        }
        try {
            val body = SteamCmProtocol.ProtoWriter()
                .stringField(1, refreshToken)
                .fixed64Field(2, id)
                .varintField(3, 0L) // renewal_type = None
                .toByteArray()
            val resp = withContext(Dispatchers.IO) {
                callService("Authentication.GenerateAccessTokenForApp#1", body)
            } ?: return null
            val eresult = resp.header.eresult ?: 2
            if (eresult != SteamCmProtocol.ERESULT_OK) {
                Log.w(TAG, "cm token refresh: eresult $eresult")
                return null
            }
            val fields = SteamCmProtocol.ProtoReader(resp.body).fields()
            val access = fields.string(1)
            if (access.isNullOrBlank()) return null
            return GeneratedTokens(
                access,
                fields.string(2)?.takeIf { it.isNotBlank() },
            )
        } finally {
            if (!wasConnected) disconnect()
        }
    }

    /** Closes the session: logoff, then the socket. Safe to call twice. */
    fun disconnect() {
        clientScope.launch {
            connectMutex.withLock {
                runCatching {
                    sendCmMessage(
                        SteamCmProtocol.EMSG_CLIENT_LOGOFF,
                        SteamCmProtocol.CmHeader(steamId = ownSteamId, sessionId = sessionId),
                        byteArrayOf(),
                    )
                }
                closeSocketLocked()
            }
        }
    }

    private fun closeSocketLocked() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        logonDeferred?.cancel()
        logonDeferred = null
        pending.values.forEach { it.cancel() }
        pending.clear()
        runCatching { socket?.close() }
        socket = null
        wsOut = null
        readerThread = null
        sessionId = 0
        isConnected = false
        sessionGeneration++
    }

    private fun onUnexpectedDisconnect(generation: Int = sessionGeneration) {
        clientScope.launch {
            connectMutex.withLock {
                if (generation != sessionGeneration || !isConnected) return@withLock
                Log.w(TAG, "cm connection lost")
                closeSocketLocked()
                _connectionLost.tryEmit(Unit)
            }
        }
    }

    private suspend fun tryConnectOne(
        endpoint: String,
        refreshToken: String,
        accountName: String?,
        steamId: String,
    ): ConnectResult {
        val host = endpoint.substringBefore(":")
        val port = endpoint.substringAfter(":", "443").toIntOrNull() ?: 443
        val sock = try {
            val factory = SSLSocketFactory.getDefault()
            val s = factory.createSocket() as SSLSocket
            s.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            s.soTimeout = 0
            s.startHandshake()
            val verifier = HttpsURLConnection.getDefaultHostnameVerifier()
            if (!verifier.verify(host, s.session)) {
                Log.w(TAG, "cm tls hostname mismatch for $host")
                runCatching { s.close() }
                return ConnectResult.NetworkError
            }
            s
        } catch (e: Exception) {
            Log.w(TAG, "cm connect to $host failed: ${e.message}")
            return ConnectResult.NetworkError
        }
        // HTTP Upgrade — read the response byte-by-byte so no bytes
        // past the headers are swallowed by a buffered reader.
        if (!doWsHandshake(host, port, sock)) {
            Log.w(TAG, "cm websocket handshake failed for $host")
            runCatching { sock.close() }
            return ConnectResult.NetworkError
        }
        socket = sock
        wsOut = sock.outputStream
        ownSteamId = steamId.toLongOrNull() ?: 0L
        startReaderThread()
        // Hello first (SteamKit2 CMClient.OnClientConnected), then logon.
        val helloBody = SteamCmProtocol.ProtoWriter()
            .varintField(1, SteamCmProtocol.PROTOCOL_VERSION.toLong())
            .toByteArray()
        try {
            sendCmMessage(
                SteamCmProtocol.EMSG_CLIENT_HELLO,
                SteamCmProtocol.CmHeader(steamId = ownSteamId),
                helloBody,
            )
        } catch (e: Exception) {
            Log.w(TAG, "cm hello failed: ${e.message}")
            closeSocketLocked()
            return ConnectResult.NetworkError
        }
        val logon = CompletableDeferred<SteamCmProtocol.CmMessage>()
        logonDeferred = logon
        try {
            sendCmMessage(
                SteamCmProtocol.EMSG_CLIENT_LOGON,
                SteamCmProtocol.CmHeader(steamId = ownSteamId),
                buildLogonBody(refreshToken, accountName),
            )
        } catch (e: Exception) {
            Log.w(TAG, "cm logon send failed: ${e.message}")
            closeSocketLocked()
            return ConnectResult.NetworkError
        }
        val response = try {
            withTimeoutOrNull(LOGON_TIMEOUT_MS) { logon.await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (response == null) {
            Log.w(TAG, "cm logon timed out")
            closeSocketLocked()
            return ConnectResult.Timeout
        }
        val fields = SteamCmProtocol.ProtoReader(response.body).fields()
        val eresult = fields.varint(1)?.toInt() ?: 2
        if (eresult != SteamCmProtocol.ERESULT_OK) {
            Log.w(TAG, "cm logon rejected: eresult $eresult")
            closeSocketLocked()
            return ConnectResult.LogonFailed(eresult)
        }
        sessionId = response.header.sessionId
        if (response.header.steamId != 0L) ownSteamId = response.header.steamId
        // SteamKit2 uses legacy_out_of_game_heartbeat_seconds (field 2);
        // node-steam-user uses heartbeat_seconds (field 3). Prefer 2,
        // fall back to 3, then 30s.
        val heartbeatSeconds = fields.varint(2)?.toInt()
            ?: fields.varint(3)?.toInt()
            ?: 30
        lastHeartbeatSeconds = heartbeatSeconds.coerceIn(5, 300)
        isConnected = true
        Log.i(TAG, "cm logged on, heartbeat ${lastHeartbeatSeconds}s")
        startHeartbeat(lastHeartbeatSeconds)
        return ConnectResult.Connected(lastHeartbeatSeconds)
    }

    /**
     * CMsgClientLogon for a refresh-token logon. The token goes in
     * `access_token` (field 108) — that field holds a refresh token
     * for CM logon (SteamKit2 samples + node-steam-user). No
     * password, no account-name requirement beyond the stored name,
     * no machine_id (steam.py proves it is optional), and no persona
     * state — the desktop's presence is left alone.
     */
    internal fun buildLogonBody(refreshToken: String, accountName: String?): ByteArray {
        // Obfuscated private IP: a random 32-bit login id XOR the
        // constant node-steam-user uses (0xBAADF00D).
        val loginId = Random.nextInt()
        val obfuscatedIp = SteamCmProtocol.ProtoWriter()
            .fixed32Field(1, loginId xor 0xBAADF00DL.toInt())
            .toByteArray()
        return SteamCmProtocol.ProtoWriter()
            .varintField(1, SteamCmProtocol.PROTOCOL_VERSION.toLong())
            .varintField(5, SteamCmProtocol.CLIENT_PACKAGE_VERSION.toLong())
            .stringField(6, "english")
            .varintField(7, OS_ANDROID_UNKNOWN)
            .varintField(8, 1) // should_remember_password
            .messageField(11, obfuscatedIp)
            .varintField(33, SteamCmProtocol.CHAT_MODE_NEW.toLong())
            .apply {
                if (!accountName.isNullOrBlank()) stringField(50, accountName)
            }
            .varintField(102, 1) // supports_rate_limit_response
            .stringField(108, refreshToken)
            .varintField(111, GAMING_DEVICE_TYPE)
            .stringField(96, deviceFriendlyName())
            .toByteArray()
    }

    private fun startHeartbeat(heartbeatSeconds: Int) {
        heartbeatJob?.cancel()
        heartbeatJob = clientScope.launch {
            while (isActive) {
                delay(heartbeatSeconds * 1000L)
                try {
                    sendCmMessage(
                        SteamCmProtocol.EMSG_CLIENT_HEARTBEAT,
                        SteamCmProtocol.CmHeader(steamId = ownSteamId, sessionId = sessionId),
                        byteArrayOf(),
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "cm heartbeat failed: ${e.message}")
                    onUnexpectedDisconnect()
                    break
                }
            }
        }
    }

    private fun startReaderThread() {
        val sock = socket ?: return
        val reader = SteamCmProtocol.WsFrameReader(sock.inputStream)
        val generation = sessionGeneration
        val thread = Thread({
            try {
                while (true) {
                    when (val frame = reader.readFrame()) {
                        null -> break // clean EOF
                        is SteamCmProtocol.WsFrame.Binary -> handleCmBytes(frame.payload)
                        is SteamCmProtocol.WsFrame.Ping -> {
                            runCatching {
                                sendWsFrame(
                                    SteamCmProtocol.encodeWsControlFrame(0xA, frame.payload),
                                )
                            }
                        }
                        is SteamCmProtocol.WsFrame.Pong -> Unit
                        is SteamCmProtocol.WsFrame.Close -> {
                            runCatching {
                                sendWsFrame(
                                    SteamCmProtocol.encodeWsControlFrame(0x8, byteArrayOf()),
                                )
                            }
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "cm reader ended: ${e.message}")
            } finally {
                onUnexpectedDisconnect(generation)
            }
        }, "steam-cm-reader").apply { isDaemon = true }
        readerThread = thread
        thread.start()
    }

    private fun handleCmBytes(bytes: ByteArray) {
        val msg = SteamCmProtocol.parseCmMessage(bytes) ?: return
        if (msg.emsg == SteamCmProtocol.EMSG_MULTI) {
            for (sub in SteamCmProtocol.unpackMulti(msg.body)) handleCmBytes(sub)
            return
        }
        when (val route = SteamCmProtocol.routeInbound(msg)) {
            SteamCmProtocol.InboundRoute.LogonResponse -> {
                logonDeferred?.complete(msg)
            }
            is SteamCmProtocol.InboundRoute.ServiceResponse -> {
                if (pending.remove(route.job)?.complete(msg) != true) {
                    // No pending job (already timed out, or a job we
                    // never sent). Log emsg/job/name only — never
                    // message content — so silent drops stay visible.
                    Log.d(
                        TAG,
                        "cm unmatched service response emsg=${msg.emsg} " +
                            "job=${route.job} name=${msg.header.targetJobName}",
                    )
                }
            }
            SteamCmProtocol.InboundRoute.IncomingMessage -> {
                parseIncomingMessage(msg.body)?.let { _incoming.tryEmit(it) }
            }
            SteamCmProtocol.InboundRoute.Ignore -> {
                if (msg.header.jobTarget != SteamCmProtocol.JOBID_NONE) {
                    // Looks like a response to something but routed
                    // nowhere — exactly the silent-drop shape that
                    // hid the 147 bug. Plain notifications (no job)
                    // stay unlogged to keep logcat quiet.
                    Log.d(
                        TAG,
                        "cm ignored response-like emsg=${msg.emsg} " +
                            "job=${msg.header.jobTarget} name=${msg.header.targetJobName}",
                    )
                }
            }
        }
    }

    private fun parseIncomingMessage(body: ByteArray): IncomingChatMessage? {
        val f = SteamCmProtocol.ProtoReader(body).fields()
        val friendId = f.fixed64(1) ?: return null
        val entryType = f.varint(2)?.toInt() ?: return null
        val text = f.string(4) ?: return null
        return IncomingChatMessage(
            friendSteamId = friendId.toString(),
            message = text,
            timestampSec = f.fixed32(5) ?: 0,
            ordinal = f.varint(6)?.toInt() ?: 0,
            localEcho = f.varint(7) == 1L,
            chatEntryType = entryType,
        )
    }

    // ---- unified service calls ----

    private suspend fun callService(
        targetJobName: String,
        body: ByteArray,
    ): SteamCmProtocol.CmMessage? {
        val jobId = nextJobId.incrementAndGet()
        val deferred = CompletableDeferred<SteamCmProtocol.CmMessage>()
        pending[jobId] = deferred
        try {
            val header = SteamCmProtocol.CmHeader(
                steamId = ownSteamId,
                sessionId = sessionId,
                jobSource = jobId,
                targetJobName = targetJobName,
            )
            sendCmMessage(
                SteamCmProtocol.EMSG_SERVICE_METHOD_CALL_FROM_CLIENT,
                header,
                body,
            )
            return try {
                withTimeoutOrNull(REQUEST_TIMEOUT_MS) { deferred.await() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        } finally {
            pending.remove(jobId)
        }
    }

    /** Sends one chat message. The response carries the server
     * timestamp + ordinal used for dedup (see [SteamChat]). */
    suspend fun sendMessage(friendSteamId: String, text: String): SendResult {
        if (!isConnected) return SendResult.NotConnected
        val friendId = friendSteamId.toLongOrNull() ?: return SendResult.Failed("bad friend id")
        val body = SteamCmProtocol.ProtoWriter()
            .fixed64Field(1, friendId)
            .varintField(2, SteamCmProtocol.CHAT_ENTRY_CHAT_MSG.toLong())
            .stringField(3, text)
            .varintField(4, 0) // contains_bbcode = false; raw text
            .stringField(8, java.util.UUID.randomUUID().toString())
            .toByteArray()
        val resp = withContext(Dispatchers.IO) {
            callService("FriendMessages.SendMessage#1", body)
        } ?: return SendResult.Timeout
        val eresult = resp.header.eresult ?: 2
        if (eresult != SteamCmProtocol.ERESULT_OK) {
            return SendResult.Failed("Steam refused the message (code $eresult)")
        }
        val f = SteamCmProtocol.ProtoReader(resp.body).fields()
        return SendResult.Ok(
            serverTimestamp = f.varint(2)?.toInt() ?: 0,
            ordinal = f.varint(3)?.toInt() ?: 0,
            displayText = f.string(4) ?: text,
        )
    }

    /** Recent history for a thread, newest-first as Steam returns it. */
    suspend fun getRecentMessages(
        selfSteamId: String,
        friendSteamId: String,
        count: Int = 50,
    ): HistoryResult {
        if (!isConnected) return HistoryResult.NotConnected
        val selfId = selfSteamId.toLongOrNull() ?: return HistoryResult.Failed("bad self id")
        val friendId = friendSteamId.toLongOrNull() ?: return HistoryResult.Failed("bad friend id")
        val body = SteamCmProtocol.ProtoWriter()
            .fixed64Field(1, selfId)
            .fixed64Field(2, friendId)
            .varintField(3, count.toLong())
            .varintField(6, 0) // bbcode_format = false
            .toByteArray()
        val resp = withContext(Dispatchers.IO) {
            callService("FriendMessages.GetRecentMessages#1", body)
        } ?: return HistoryResult.Timeout
        val eresult = resp.header.eresult ?: 2
        if (eresult != SteamCmProtocol.ERESULT_OK) {
            return HistoryResult.Failed("Steam refused history (code $eresult)")
        }
        val f = SteamCmProtocol.ProtoReader(resp.body).fields()
        val messages = f.all(1).mapNotNull { value ->
            val bytes = (value as? SteamCmProtocol.ProtoReader.Value.Bytes)?.v ?: return@mapNotNull null
            val mf = SteamCmProtocol.ProtoReader(bytes).fields()
            val accountId = mf.varint(1)?.toInt() ?: return@mapNotNull null
            val timestamp = mf.varint(2)?.toInt() ?: 0
            val text = mf.string(3) ?: return@mapNotNull null
            val ordinal = mf.varint(4)?.toInt() ?: 0
            HistoryMessage(accountId, timestamp, text, ordinal)
        }
        return HistoryResult.Ok(messages)
    }

    /** Best-effort read receipt for a thread (notification, no reply). */
    fun ackMessage(friendSteamId: String, timestampSec: Int) {
        val friendId = friendSteamId.toLongOrNull() ?: return
        clientScope.launch {
            if (!isConnected) return@launch
            val body = SteamCmProtocol.ProtoWriter()
                .fixed64Field(1, friendId)
                .varintField(2, timestampSec.toLong())
                .toByteArray()
            runCatching {
                sendCmMessage(
                    SteamCmProtocol.EMSG_SERVICE_METHOD_CALL_FROM_CLIENT,
                    SteamCmProtocol.CmHeader(
                        steamId = ownSteamId,
                        sessionId = sessionId,
                        targetJobName = "FriendMessages.AckMessage#1",
                    ),
                    body,
                )
            }
        }
    }

    // ---- raw send / discovery ----

    private fun sendCmMessage(emsg: Int, header: SteamCmProtocol.CmHeader, body: ByteArray) {
        val frame = SteamCmProtocol.encodeWsBinaryFrame(
            SteamCmProtocol.buildCmMessage(emsg, header, body),
        )
        sendWsFrame(frame)
    }

    private fun sendWsFrame(frame: ByteArray) {
        val out = wsOut ?: throw IOException("cm not connected")
        synchronized(writeLock) {
            out.write(frame)
            out.flush()
        }
    }

    private suspend fun discoverCmEndpoints(): List<String> = withContext(Dispatchers.IO) {
        var backoffMs = 250L
        repeat(3) { attempt ->
            try {
                val url = URL("$DIRECTORY_URL?cmtype=websockets")
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.setRequestProperty("User-Agent", "Valve/Steam HTTP Client 1.0")
                try {
                    if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                        val body = connection.inputStream.bufferedReader().readText()
                        val found = parseWebsocketEndpoints(body)
                        if (found.isNotEmpty()) return@withContext found
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                Log.w(TAG, "cm discovery failed: ${e.message}")
            }
            if (attempt < 2) {
                delay(backoffMs)
                backoffMs *= 2
            }
        }
        listOf(WS_FALLBACK_ENDPOINT)
    }

    /** Lenient parse: finds any "websockets" string array anywhere in
     * the directory JSON. Empty when the shape is unexpected. */
    internal fun parseWebsocketEndpoints(jsonText: String): List<String> {
        return runCatching {
            val root = json.parseToJsonElement(jsonText)
            fun find(node: JsonElement): List<String>? {
                return when (node) {
                    is JsonObject -> {
                        node["websockets"]?.let { w ->
                            val arr = (w as? JsonArray)
                                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                                ?.filter { it.contains(":") }
                            if (!arr.isNullOrEmpty()) return arr
                        }
                        for ((_, value) in node) {
                            find(value)?.let { return it }
                        }
                        null
                    }
                    is JsonArray -> {
                        for (value in node) {
                            find(value)?.let { return it }
                        }
                        null
                    }
                    else -> null
                }
            }
            find(root) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    /** HTTP Upgrade to a WebSocket. The response headers are read
     * byte-by-byte so no bytes past them are swallowed — a buffered
     * reader would eat the first CM frame. */
    private fun doWsHandshake(host: String, port: Int, sock: SSLSocket): Boolean {
        val key = Base64.getEncoder().encodeToString(Random.nextBytes(16))
        val out = sock.outputStream
        val request = "GET $WS_PATH HTTP/1.1\r\n" +
            "Host: $host:$port\r\n" +
            "Upgrade: websocket\r\n" +
            "Connection: Upgrade\r\n" +
            "Sec-WebSocket-Key: $key\r\n" +
            "Sec-WebSocket-Version: 13\r\n\r\n"
        return try {
            out.write(request.toByteArray(Charsets.US_ASCII))
            out.flush()
            val input = sock.inputStream
            val headerBytes = ByteArrayOutputStream()
            val window = ArrayDeque<Int>()
            while (true) {
                val b = input.read()
                if (b == -1) return false
                headerBytes.write(b)
                window.addLast(b)
                if (window.size > 4) window.removeFirst()
                if (window.size == 4 && window.toList() == listOf(13, 10, 13, 10)) break
                if (headerBytes.size() > 8192) return false
            }
            val headers = String(headerBytes.toByteArray(), Charsets.US_ASCII)
            val lines = headers.split("\r\n")
            if (lines.firstOrNull()?.contains("101") != true) return false
            var accept: String? = null
            for (line in lines) {
                if (line.startsWith("Sec-WebSocket-Accept:", ignoreCase = true)) {
                    accept = line.substringAfter(":").trim()
                }
            }
            val expected = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1")
                    .digest((key + WS_GUID).toByteArray(Charsets.US_ASCII)),
            )
            accept == expected
        } catch (e: Exception) {
            Log.w(TAG, "cm websocket handshake failed: ${e.message}")
            false
        }
    }
}
