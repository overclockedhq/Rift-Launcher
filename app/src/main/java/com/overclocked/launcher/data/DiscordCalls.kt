package com.overclocked.launcher.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Discord voice for the social tab. Calls use a Social SDK lobby plus
 * StartCall. A DM with the [CALL_PREFIX] tells the other Rift client to
 * ring. A DM with the [CALL_CANCEL_PREFIX] stops that ring when the
 * caller hangs up. Discord's Comms Access approval is still required
 * for production voice; a rejection is surfaced as [DiscordCallState.message].
 */
enum class DiscordCallPhase {
    IDLE, RINGING_OUT, RINGING_IN, CONNECTING, CONNECTED, ENDED, FAILED
}

data class DiscordCallParticipant(
    val userId: String,
    val name: String,
    val speaking: Boolean,
)

data class DiscordCallState(
    val phase: DiscordCallPhase = DiscordCallPhase.IDLE,
    val friendId: String? = null,
    val friendName: String? = null,
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val speaking: Boolean = false,
    val selfId: String? = null,
    val connectedAtMs: Long? = null,
    val participants: List<DiscordCallParticipant> = emptyList(),
    val sdkStatus: String = "Disconnected",
    val message: String? = null,
)

object DiscordCalls {
    const val CALL_PREFIX = "RIFT_CALL:"
    const val CALL_CANCEL_PREFIX = "RIFT_CALL_CANCEL:"
    private const val RING_TIMEOUT_MS = 45_000L
    private const val COMMS_HINT =
        "Discord did not allow voice for this app. Friends and chat still work. Asking Discord for Comms Access is what unlocks calling for everyone."

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(DiscordCallState())
    val state: StateFlow<DiscordCallState> = _state.asStateFlow()

    @Volatile private var pollStarted = false
    @Volatile private var pendingSecret: String? = null
    @Volatile private var activeSecret: String? = null
    @Volatile private var appContext: Context? = null
    private var ringTimeoutJob: Job? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        CallSound.init(context)
    }

    fun keepCallPollAlive() {
        ensurePoll()
    }

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startCall(context: Context, friend: DiscordFriend) {
        init(context)
        ensurePoll()
        if (!DiscordSocial.isCommsReady) {
            fail("Calling needs a Discord link with communication access. Re-link Discord, then try again.")
            return
        }
        if (!hasMicPermission(context)) {
            fail("Microphone permission is needed to start a call.")
            return
        }
        val selfId = (DiscordSocial.linkState.value as? DiscordLinkState.Linked)?.userId ?: return
        val secret = lobbySecret(selfId, friend.userId)
        activeSecret = secret
        _state.value = DiscordCallState(
            phase = DiscordCallPhase.RINGING_OUT,
            friendId = friend.userId,
            friendName = friend.username,
            message = "Calling ${friend.username}",
        )
        scope.launch {
            val lobby = withContext(Dispatchers.IO) { DiscordSocial.createOrJoinLobby(secret) }
            val lobbyObj = parse(lobby)
            if (lobbyObj?.get("ok")?.jsonPrimitive?.content != "true") {
                fail(commsMessage(lobbyObj?.get("error")?.jsonPrimitive?.content))
                return@launch
            }
            val lobbyId = lobbyObj["lobbyId"]?.jsonPrimitive?.content.orEmpty()
            val started = withContext(Dispatchers.IO) { DiscordSocial.startCall(lobbyId) }
            val startObj = parse(started)
            if (startObj?.get("ok")?.jsonPrimitive?.content != "true") {
                fail(commsMessage(startObj?.get("error")?.jsonPrimitive?.content))
                return@launch
            }
            withContext(Dispatchers.IO) {
                DiscordSocial.sendRawDm(friend.userId, CALL_PREFIX + secret)
            }
            _state.value = _state.value.copy(
                phase = DiscordCallPhase.CONNECTING,
                sdkStatus = startObj["status"]?.jsonPrimitive?.content ?: "Connecting",
                message = "Calling ${friend.username}",
            )
        }
    }

    fun answer(context: Context) {
        init(context)
        val current = _state.value
        if (current.phase != DiscordCallPhase.RINGING_IN) return
        stopIncomingRing()
        if (!hasMicPermission(context)) {
            fail("Microphone permission is needed to answer a call.")
            return
        }
        val secret = pendingSecret ?: return
        _state.value = current.copy(phase = DiscordCallPhase.CONNECTING, message = "Joining call")
        scope.launch {
            val lobby = withContext(Dispatchers.IO) { DiscordSocial.createOrJoinLobby(secret) }
            val lobbyObj = parse(lobby)
            if (lobbyObj?.get("ok")?.jsonPrimitive?.content != "true") {
                fail(commsMessage(lobbyObj?.get("error")?.jsonPrimitive?.content))
                return@launch
            }
            val lobbyId = lobbyObj["lobbyId"]?.jsonPrimitive?.content.orEmpty()
            val started = withContext(Dispatchers.IO) { DiscordSocial.startCall(lobbyId) }
            val startObj = parse(started)
            if (startObj?.get("ok")?.jsonPrimitive?.content != "true") {
                fail(commsMessage(startObj?.get("error")?.jsonPrimitive?.content))
                return@launch
            }
            pendingSecret = null
        }
    }

    fun decline() {
        stopIncomingRing()
        pendingSecret = null
        activeSecret = null
        _state.value = DiscordCallState(phase = DiscordCallPhase.IDLE)
    }

    fun hangUp() {
        val current = _state.value
        val friendId = current.friendId
        val secret = activeSecret
        val notifyCancel = current.phase == DiscordCallPhase.RINGING_OUT ||
            current.phase == DiscordCallPhase.CONNECTING
        stopIncomingRing()
        scope.launch {
            if (notifyCancel && friendId != null && !secret.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    DiscordSocial.sendRawDm(friendId, CALL_CANCEL_PREFIX + secret)
                }
            }
            withContext(Dispatchers.IO) { DiscordSocial.endCall() }
            pendingSecret = null
            activeSecret = null
            _state.value = DiscordCallState(phase = DiscordCallPhase.ENDED, message = "Call ended")
            delay(1200)
            if (_state.value.phase == DiscordCallPhase.ENDED) {
                _state.value = DiscordCallState()
            }
        }
    }

    fun toggleMute() {
        val muted = !_state.value.muted
        if (DiscordSocial.setCallMuted(muted)) {
            _state.value = _state.value.copy(muted = muted, speaking = if (muted) false else _state.value.speaking)
        }
    }

    fun toggleDeafen() {
        val deafened = !_state.value.deafened
        if (DiscordSocial.setCallDeafened(deafened)) {
            _state.value = _state.value.copy(
                deafened = deafened,
                muted = if (deafened) true else _state.value.muted,
                speaking = if (deafened) false else _state.value.speaking,
            )
        }
    }

    /** True when this DM is a Rift call invite and should not appear as chat. */
    fun consumeIncomingCallDm(authorId: String, content: String): Boolean {
        if (content.startsWith(CALL_CANCEL_PREFIX)) {
            val secret = content.removePrefix(CALL_CANCEL_PREFIX).trim()
            val ringing = _state.value.phase == DiscordCallPhase.RINGING_IN
            val sameCaller = _state.value.friendId == null || _state.value.friendId == authorId
            val sameSecret = secret.isBlank() || pendingSecret == null || pendingSecret == secret
            if (ringing && sameCaller && sameSecret) {
                stopIncomingRing()
                pendingSecret = null
                activeSecret = null
                _state.value = DiscordCallState(phase = DiscordCallPhase.IDLE)
            }
            return true
        }
        if (!content.startsWith(CALL_PREFIX)) return false
        val secret = content.removePrefix(CALL_PREFIX).trim()
        if (secret.isBlank()) return true
        if (_state.value.phase == DiscordCallPhase.CONNECTED ||
            _state.value.phase == DiscordCallPhase.CONNECTING ||
            _state.value.phase == DiscordCallPhase.RINGING_OUT
        ) {
            return true
        }
        val friend = DiscordSocial.friendById(authorId)
        pendingSecret = secret
        activeSecret = secret
        _state.value = DiscordCallState(
            phase = DiscordCallPhase.RINGING_IN,
            friendId = authorId,
            friendName = friend?.username ?: "Friend",
            message = "Incoming call",
        )
        startIncomingRing()
        ensurePoll()
        return true
    }

    private fun ensurePoll() {
        if (pollStarted) return
        pollStarted = true
        scope.launch {
            while (true) {
                delay(500)
                val raw = DiscordSocial.pollCallState() ?: continue
                val obj = parse(raw) ?: continue
                val status = obj["status"]?.jsonPrimitive?.content ?: continue
                val muted = obj["muted"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                val deafened = obj["deafened"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                val speaking = obj["speaking"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                val selfId = obj["selfId"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "0" }
                val connectedAtMs = obj["connectedAtMs"]?.jsonPrimitive?.content?.toLongOrNull()?.takeIf { it > 0L }
                val participants = obj["participants"]?.jsonArray?.mapNotNull { element ->
                    val person = element.jsonObject
                    val id = person["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    DiscordCallParticipant(
                        userId = id,
                        name = person["name"]?.jsonPrimitive?.content.orEmpty(),
                        speaking = person["speaking"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false,
                    )
                }.orEmpty()
                val phase = _state.value.phase
                if (phase == DiscordCallPhase.IDLE || phase == DiscordCallPhase.RINGING_IN ||
                    phase == DiscordCallPhase.ENDED || phase == DiscordCallPhase.FAILED
                ) {
                    continue
                }
                val next = when (status) {
                    "Connected" -> DiscordCallPhase.CONNECTED
                    "Disconnected" -> if (phase == DiscordCallPhase.CONNECTED ||
                        phase == DiscordCallPhase.CONNECTING ||
                        phase == DiscordCallPhase.RINGING_OUT
                    ) DiscordCallPhase.ENDED else phase
                    else -> DiscordCallPhase.CONNECTING
                }
                if (next == DiscordCallPhase.ENDED) {
                    stopIncomingRing()
                    pendingSecret = null
                    activeSecret = null
                }
                _state.value = _state.value.copy(
                    phase = next,
                    muted = muted,
                    deafened = deafened,
                    speaking = speaking && !muted && !deafened,
                    selfId = selfId ?: _state.value.selfId,
                    connectedAtMs = if (next == DiscordCallPhase.CONNECTED) {
                        connectedAtMs ?: _state.value.connectedAtMs ?: System.currentTimeMillis()
                    } else {
                        _state.value.connectedAtMs
                    },
                    participants = participants,
                    sdkStatus = status,
                    message = when (next) {
                        DiscordCallPhase.CONNECTED -> "In call"
                        DiscordCallPhase.CONNECTING -> "Connecting"
                        else -> _state.value.message
                    },
                )
            }
        }
    }

    private fun startIncomingRing() {
        stopIncomingRing()
        CallSound.startIncoming(appContext)
        ringTimeoutJob = scope.launch {
            delay(RING_TIMEOUT_MS)
            if (_state.value.phase == DiscordCallPhase.RINGING_IN) {
                decline()
            }
        }
    }

    private fun stopIncomingRing() {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = null
        CallSound.stop()
    }

    private fun fail(message: String) {
        stopIncomingRing()
        pendingSecret = null
        activeSecret = null
        _state.value = _state.value.copy(phase = DiscordCallPhase.FAILED, message = message)
    }

    private fun commsMessage(raw: String?): String {
        val text = raw.orEmpty()
        val lower = text.lowercase()
        return if (text.isBlank() ||
            "rate" in lower || "limit" in lower || "forbidden" in lower ||
            "not authorized" in lower || "comms" in lower || "scope" in lower ||
            "access" in lower
        ) {
            COMMS_HINT
        } else {
            text
        }
    }

    private fun lobbySecret(a: String, b: String): String {
        val pair = listOf(a, b).sorted().joinToString("-")
        return "rift-call-$pair".take(128)
    }

    private fun parse(raw: String?) = runCatching {
        raw?.let { json.parseToJsonElement(it).jsonObject }
    }.getOrNull()
}
