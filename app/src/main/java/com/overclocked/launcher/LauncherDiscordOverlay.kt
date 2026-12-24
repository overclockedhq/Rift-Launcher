package com.overclocked.launcher

import android.content.Context
import com.overclocked.launcher.controlcenter.DiscordAppCallMonitor
import com.overclocked.launcher.controlcenter.DiscordCallOverlayService
import com.overclocked.launcher.controlcenter.DiscordOverlayFriend
import com.overclocked.launcher.controlcenter.DiscordOverlayKind
import com.overclocked.launcher.controlcenter.DiscordOverlayPerson
import com.overclocked.launcher.controlcenter.DiscordOverlayState
import com.overclocked.launcher.data.DiscordAppLinks
import com.overclocked.launcher.data.DiscordCallPhase
import com.overclocked.launcher.data.DiscordCalls
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.services.LauncherNotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Builds the in-game Discord overlay snapshot for the launcher. */
class LauncherDiscordOverlay(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val state: StateFlow<DiscordOverlayState> = combine(
        DiscordCalls.state,
        DiscordSocial.friends,
        DiscordSocial.linkState,
        DiscordAppCallMonitor.state,
    ) { call, friends, link, appCall ->
        snapshot(call, friends, link, appCall)
    }.stateIn(scope, SharingStarted.Eagerly, DiscordOverlayState())

    init {
        DiscordCalls.init(app)
        DiscordCalls.keepCallPollAlive()
        scope.launch {
            state.collect { DiscordCallOverlayService.sync(app) }
        }
    }

    fun toggleMute() {
        if (DiscordCalls.state.value.phase == DiscordCallPhase.CONNECTED ||
            DiscordCalls.state.value.phase == DiscordCallPhase.CONNECTING
        ) {
            DiscordCalls.toggleMute()
        } else {
            DiscordAppCallMonitor.mute()
        }
    }

    fun toggleDeafen() {
        if (DiscordCalls.state.value.phase == DiscordCallPhase.CONNECTED ||
            DiscordCalls.state.value.phase == DiscordCallPhase.CONNECTING
        ) {
            DiscordCalls.toggleDeafen()
        } else {
            DiscordAppCallMonitor.deafen()
        }
    }

    fun leave() {
        val phase = DiscordCalls.state.value.phase
        if (phase != DiscordCallPhase.IDLE && phase != DiscordCallPhase.ENDED) {
            DiscordCalls.hangUp()
        } else {
            DiscordAppCallMonitor.leave()
        }
    }

    fun answer() {
        DiscordCalls.answer(app)
    }

    fun decline() {
        DiscordCalls.decline()
    }

    fun callOnRift(userId: String) {
        val friend = DiscordSocial.friendById(userId) ?: return
        DiscordCalls.startCall(app, friend)
    }

    fun callInDiscord(userId: String) {
        DiscordAppLinks.openFriend(app, userId)
    }

    private fun snapshot(
        call: com.overclocked.launcher.data.DiscordCallState,
        friends: List<com.overclocked.launcher.data.DiscordFriend>,
        link: DiscordLinkState,
        appCall: DiscordAppCallMonitor.Snapshot,
    ): DiscordOverlayState {
        val onlineFriends = friends.filter { it.status.isOnline }.take(4).map { friend ->
            DiscordOverlayFriend(
                id = friend.userId,
                name = friend.username,
                subtitle = friend.activityName?.let { "Playing $it" } ?: friend.status.label,
            )
        }
        val riftActive = call.phase == DiscordCallPhase.RINGING_OUT ||
            call.phase == DiscordCallPhase.RINGING_IN ||
            call.phase == DiscordCallPhase.CONNECTING ||
            call.phase == DiscordCallPhase.CONNECTED
        if (riftActive) {
            val selfName = (link as? DiscordLinkState.Linked)?.username ?: "You"
            val people = buildList {
                add(
                    DiscordOverlayPerson(
                        id = call.selfId ?: "self",
                        name = "You",
                        subtitle = when {
                            call.muted || call.deafened -> "Muted"
                            call.speaking -> "Speaking"
                            call.phase == DiscordCallPhase.CONNECTED -> "Silent"
                            else -> call.message ?: "Connecting"
                        },
                        speaking = call.speaking && !call.muted && !call.deafened,
                    ),
                )
                call.participants.filter { it.userId != call.selfId }.forEach { person ->
                    val friend = DiscordSocial.friendById(person.userId)
                    add(
                        DiscordOverlayPerson(
                            id = person.userId,
                            name = person.name.ifBlank { friend?.username ?: "Friend" },
                            subtitle = if (person.speaking) "Speaking" else "In call",
                            speaking = person.speaking,
                        ),
                    )
                }
                if (size == 1 && !call.friendName.isNullOrBlank()) {
                    add(
                        DiscordOverlayPerson(
                            id = call.friendId ?: call.friendName,
                            name = call.friendName,
                            subtitle = if (call.phase == DiscordCallPhase.CONNECTED) "In call" else (call.message ?: "Calling"),
                        ),
                    )
                }
            }
            val others = people.drop(1).joinToString(" and ") { it.name }
            return DiscordOverlayState(
                visible = true,
                kind = DiscordOverlayKind.RIFT_LOBBY,
                title = "Discord call",
                subtitle = others.ifBlank { call.friendName ?: selfName },
                connectedAtMs = call.connectedAtMs,
                speakingKnown = call.phase == DiscordCallPhase.CONNECTED,
                selfSpeaking = call.speaking,
                muted = call.muted,
                deafened = call.deafened,
                canMute = call.phase == DiscordCallPhase.CONNECTED || call.phase == DiscordCallPhase.CONNECTING,
                canDeafen = call.phase == DiscordCallPhase.CONNECTED || call.phase == DiscordCallPhase.CONNECTING,
                canLeave = true,
                ringingIn = call.phase == DiscordCallPhase.RINGING_IN,
                people = people,
                friends = onlineFriends,
                note = null,
            )
        }
        if (appCall.active) {
            val notificationAccess = LauncherNotificationListener.isEnabled(app)
            return DiscordOverlayState(
                visible = true,
                kind = DiscordOverlayKind.DISCORD_APP,
                title = "Discord call",
                subtitle = appCall.title.ifBlank { appCall.text }.ifBlank { "Call in the Discord app" },
                connectedAtMs = appCall.connectedAtMs,
                speakingKnown = false,
                selfSpeaking = false,
                muted = appCall.muted,
                deafened = appCall.deafened,
                canMute = appCall.canMute,
                canDeafen = appCall.canDeafen,
                canLeave = appCall.canLeave,
                people = emptyList(),
                friends = onlineFriends,
                note = buildString {
                    append("This call is running in the Discord app. Mute, deafen, and leave use Discord's own call controls.")
                    if (!notificationAccess) {
                        append(" Notification access is needed to see the call.")
                    }
                    if (!appCall.canMute && !appCall.canLeave) {
                        append(" If a control is missing, open Discord to use it.")
                    }
                },
            )
        }
        return DiscordOverlayState(friends = onlineFriends)
    }
}
