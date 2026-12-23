package com.overclocked.launcher.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class RiftJoinSecret(
    val v: Int = 1,
    val gameId: String,
    val title: String,
    val system: String,
    val emulator: String? = null,
    val launchSpec: String? = null,
    val droidAppId: String? = null,
    val joinable: Boolean = false,
    val joinNote: String,
)

data class DiscordInviteNotice(
    val senderId: String,
    val senderName: String,
    val title: String,
    val joinable: Boolean,
    val note: String,
    val secret: String,
)

/**
 * Discord game invites. Rich Presence carries a join secret. Accepting
 * lands the friend in Rift, which then launches the same game when that
 * is actually possible. Session join is only claimed when the target app
 * exposes a join path Rift can call.
 */
object DiscordInvites {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _playing = MutableStateFlow<GameEntry?>(null)
    val playing: StateFlow<GameEntry?> = _playing.asStateFlow()

    private val _incoming = MutableStateFlow<DiscordInviteNotice?>(null)
    val incoming: StateFlow<DiscordInviteNotice?> = _incoming.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    @Volatile private var pollStarted = false
    @Volatile var launchGame: ((String) -> Unit)? = null

    fun onGameLaunched(game: GameEntry, emulatorLabel: String?) {
        _playing.value = game
        publishPresence(game, emulatorLabel)
        ensurePoll()
    }

    fun onReturnedToLauncher() {
        _playing.value = null
    }

    fun inviteFriend(friend: DiscordFriend) {
        val game = _playing.value
        if (game == null) {
            _status.value = "Start a game first, then invite a friend."
            return
        }
        if (!DiscordSocial.isSdkLinked) {
            _status.value = "Invites need a Discord SDK link."
            return
        }
        publishPresence(game, null)
        scope.launch {
            delay(400)
            val support = joinSupport(game)
            val text = if (support.joinable) {
                "Join me in ${game.title}"
            } else {
                "I'm playing ${game.title}. ${support.joinNote}"
            }
            val result = withContext(Dispatchers.IO) {
                DiscordSocial.sendActivityInvite(friend.userId, text.take(1000))
            }
            val ok = runCatching {
                result?.let { json.parseToJsonElement(it).jsonObject["ok"]?.jsonPrimitive?.content }
            }.getOrNull() == "true"
            _status.value = if (ok) {
                if (support.joinable) "Invite sent to ${friend.username}."
                else "Invite sent. ${friend.username} will see what you are playing. ${support.joinNote}"
            } else {
                val err = runCatching {
                    result?.let { json.parseToJsonElement(it).jsonObject["error"]?.jsonPrimitive?.content }
                }.getOrNull()
                err ?: "Couldn't send that invite."
            }
        }
    }

    fun acceptIncoming(context: Context) {
        val notice = _incoming.value ?: return
        _incoming.value = null
        land(context, notice.secret)
    }

    fun dismissIncoming() {
        _incoming.value = null
    }

    fun land(context: Context, secret: String) {
        val parsed = decode(secret)
        if (parsed == null) {
            _status.value = "That invite did not include a Rift join secret."
            return
        }
        if (!parsed.joinable) {
            _status.value = "${parsed.title}: ${parsed.joinNote}"
            return
        }
        val launcher = launchGame
        if (launcher == null) {
            _status.value = "Open Rift and accept the invite again so the game can start."
            return
        }
        launcher(parsed.gameId)
        _status.value = if (parsed.joinNote.contains("cannot join") || parsed.joinNote.contains("does not expose") || parsed.joinNote.contains("no joinable")) {
            "Starting ${parsed.title}. ${parsed.joinNote}"
        } else {
            "Starting ${parsed.title}."
        }
    }

    fun joinSupport(game: GameEntry): RiftJoinSecret {
        val droidId = game.launchSpec?.removePrefix("droiddeck:")?.takeIf {
            game.launchSpec?.startsWith("droiddeck:") == true
        }
        return when {
            game.system == GameSystem.XBOX360 -> RiftJoinSecret(
                gameId = game.id,
                title = game.title,
                system = game.system.name,
                emulator = "Xendroid+",
                launchSpec = game.launchSpec,
                joinable = true,
                joinNote = "Joining the live Xendroid+ session is not supported from Rift. Accepting starts the same game if it is in the library.",
            )
            game.system == GameSystem.PC || droidId != null -> RiftJoinSecret(
                gameId = game.id,
                title = game.title,
                system = game.system.name,
                emulator = "DroidDeck",
                launchSpec = game.launchSpec,
                droidAppId = droidId,
                joinable = true,
                joinNote = "DroidDeck can start this game. It does not expose a lobby join to outside apps, so the friend starts the same title.",
            )
            else -> RiftJoinSecret(
                gameId = game.id,
                title = game.title,
                system = game.system.name,
                launchSpec = game.launchSpec,
                joinable = true,
                joinNote = "This game has no joinable lobby. Accepting starts the same game if it is in the library.",
            )
        }
    }

    private fun publishPresence(game: GameEntry, emulatorLabel: String?) {
        val support = joinSupport(game)
        val secret = encode(support)
        val state = emulatorLabel ?: game.system.label
        DiscordSocial.setJoinableActivity(
            details = game.title,
            state = state,
            partyId = "rift-${game.id}".take(128),
            joinSecret = secret,
            partySize = 1,
            partyMax = 2,
        )
    }

    private fun ensurePoll() {
        if (pollStarted) return
        pollStarted = true
        scope.launch {
            while (true) {
                delay(1500)
                DiscordSocial.pollJoinSecrets().forEach { secret ->
                    val parsed = decode(secret)
                    if (parsed != null) {
                        _incoming.value = DiscordInviteNotice(
                            senderId = "",
                            senderName = "Friend",
                            title = parsed.title,
                            joinable = parsed.joinable,
                            note = parsed.joinNote,
                            secret = secret,
                        )
                    }
                }
                DiscordSocial.pollInvites().forEach { raw ->
                    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return@forEach
                    val senderId = obj["senderId"]?.jsonPrimitive?.content.orEmpty()
                    val friend = DiscordSocial.friendById(senderId)
                    val playing = friend?.activityName ?: "a game"
                    _incoming.value = DiscordInviteNotice(
                        senderId = senderId,
                        senderName = friend?.username ?: "Friend",
                        title = playing,
                        joinable = false,
                        note = "Accept to open Rift. If the join secret is a Rift invite, Rift will say whether the session can be joined.",
                        secret = "",
                    )
                }
            }
        }
    }

    private fun encode(secret: RiftJoinSecret): String {
        // Discord join secrets must be 2 to 128 characters. Game ids fit.
        return ("riftid." + secret.gameId).take(128)
    }

    fun decode(secret: String): RiftJoinSecret? {
        if (secret.startsWith("riftid.")) {
            val id = secret.removePrefix("riftid.")
            if (id.isBlank()) return null
            return RiftJoinSecret(
                gameId = id,
                title = "Invited game",
                system = "",
                joinable = true,
                joinNote = "Joining a live session is not supported for this invite. Rift will start the same game if it is in the library.",
            )
        }
        if (secret.startsWith("rift1.")) {
            val b64 = secret.removePrefix("rift1.")
            val raw = runCatching {
                String(Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
            }.getOrNull() ?: return null
            return runCatching { json.decodeFromString<RiftJoinSecret>(raw) }.getOrNull()
        }
        return null
    }
}
