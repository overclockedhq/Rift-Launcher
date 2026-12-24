package com.overclocked.launcher.controlcenter

/** Where the in-game Discord overlay is getting call state from. */
enum class DiscordOverlayKind {
    NONE,
    /** Social SDK lobby call owned by Rift. Speaking and controls are real. */
    RIFT_LOBBY,
    /** A voice call running in the regular Discord Android app. */
    DISCORD_APP,
}

data class DiscordOverlayPerson(
    val id: String,
    val name: String,
    val subtitle: String,
    val speaking: Boolean = false,
    val initial: String = name.take(1).uppercase().ifBlank { "?" },
)

data class DiscordOverlayFriend(
    val id: String,
    val name: String,
    val subtitle: String,
    val initial: String = name.take(1).uppercase().ifBlank { "?" },
)

/**
 * Snapshot the Discord overlay draws. Speaking is only set when a real
 * source reported it. Discord app calls leave [speakingKnown] false so
 * the bubble never pretends the mic is live.
 */
data class DiscordOverlayState(
    val visible: Boolean = false,
    val kind: DiscordOverlayKind = DiscordOverlayKind.NONE,
    val title: String = "Discord call",
    val subtitle: String = "",
    val connectedAtMs: Long? = null,
    val speakingKnown: Boolean = false,
    val selfSpeaking: Boolean = false,
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val canMute: Boolean = false,
    val canDeafen: Boolean = false,
    val canLeave: Boolean = false,
    val ringingIn: Boolean = false,
    val people: List<DiscordOverlayPerson> = emptyList(),
    val friends: List<DiscordOverlayFriend> = emptyList(),
    val note: String? = null,
)
