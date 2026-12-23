package com.overclocked.launcher.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Discord voice for the social tab. Calls use a Social SDK lobby plus
 * StartCall. A DM with the [CALL_PREFIX] tells the other Rift client to
 * ring. Discord's Comms Access approval is still required for production
 * voice; a rejection is surfaced as [DiscordCallState.message].
 */
enum class DiscordCallPhase {
    IDLE, RINGING_OUT, RINGING_IN, CONNECTING, CONNECTED, ENDED, FAILED
}

data class DiscordCallState(
    val phase: DiscordCallPhase = DiscordCallPhase.IDLE,
    val friendId: String? = null,
    val friendName: String? = null,
    val muted: Boolean = false,
    val sdkStatus: String = "Disconnected",
    val message: String? = null,
)

object DiscordCalls {
    const val CALL_PREFIX = "RIFT_CALL:"
    private const val COMMS_HINT =
        "Discord did not allow voice for this app. Friends and chat still work. Asking Discord for Comms Access is what unlocks calling for everyone."

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(DiscordCallState())
    val state: StateFlow<DiscordCallState> = _state.asStateFlow()

    @Volatile private var pollStarted = false
    @Volatile private var pendingSecret: String? = null

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startCall(context: Context, friend: DiscordFriend) {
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
        val current = _state.value
        if (current.phase != DiscordCallPhase.RINGING_IN) return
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
        pendingSecret = null
        _state.value = DiscordCallState(phase = DiscordCallPhase.IDLE)
    }

    fun hangUp() {
        scope.launch {
            withContext(Dispatchers.IO) { DiscordSocial.endCall() }
            pendingSecret = null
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
            _state.value = _state.value.copy(muted = muted)
        }
    }

    /** True when this DM is a Rift call invite and should not appear as chat. */
    fun consumeIncomingCallDm(authorId: String, content: String): Boolean {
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
        _state.value = DiscordCallState(
            phase = DiscordCallPhase.RINGING_IN,
            friendId = authorId,
            friendName = friend?.username ?: "Friend",
            message = "Incoming call",
        )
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
                val phase = _state.value.phase
                if (phase == DiscordCallPhase.IDLE || phase == DiscordCallPhase.RINGING_IN ||
                    phase == DiscordCallPhase.ENDED || phase == DiscordCallPhase.FAILED
                ) {
                    continue
                }
                val next = when (status) {
                    "Connected" -> DiscordCallPhase.CONNECTED
                    "Disconnected" -> if (phase == DiscordCallPhase.CONNECTED) DiscordCallPhase.ENDED else phase
                    else -> DiscordCallPhase.CONNECTING
                }
                _state.value = _state.value.copy(
                    phase = next,
                    muted = muted,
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

    private fun fail(message: String) {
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
