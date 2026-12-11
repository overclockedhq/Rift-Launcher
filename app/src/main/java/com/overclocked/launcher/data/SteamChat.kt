package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Dedup key for a chat message: two messages in the same second
 * share a timestamp, so the (timestamp, ordinal) pair is the key. */
internal fun steamChatMessageId(timestampSec: Int, ordinal: Int): String =
    "$timestampSec:$ordinal"

/**
 * Strips Steam chat markup for display: BBCode tags (`[b]…[/b]`,
 * `[url=…]…[/url]`, …) are removed, the text inside stays.
 * Emoticons (`:smile:`) and URLs are left as plain text for v1.
 */
internal fun stripSteamMarkup(text: String): String =
    text.replace(Regex("\\[/?[a-zA-Z]+(?:=[^\\]]*)?\\]"), "")

/**
 * Steam chat state, mirroring [DiscordSocial]'s DM pattern: one open
 * thread at a time, history + live incoming on flows, send with a
 * local append, dedup by (timestamp, ordinal).
 *
 * Transport is the hybrid: the CM WebSocket ([SteamCmClient]) opens
 * only while a thread is open and closes with it; the friends list
 * itself still comes over HTTPS ([SteamApi]) and is untouched. The
 * home-tier unread counts come from HTTPS
 * `GetActiveMessageSessions` (best-effort — a failure just means no
 * badges, never an error state).
 *
 * No persona state is ever set on the CM session, and no tokens are
 * cleared here: a CM logon failure never invalidates the HTTPS
 * session — the friends tab stays the source of truth for that.
 */
object SteamChat {
    private const val TAG = "SteamChat"
    private const val MAX_MESSAGE_CHARS = 2_000
    private const val HISTORY_COUNT = 50

    data class SteamChatMessage(
        val id: String,
        val authorId: String,
        val content: String,
        val timestampMs: Long,
        val isOwn: Boolean,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _chatRecipient = MutableStateFlow<SteamApi.SteamFriend?>(null)
    val chatRecipient: StateFlow<SteamApi.SteamFriend?> = _chatRecipient.asStateFlow()

    /** Messages of the open thread, chronological (oldest first). */
    private val _chatMessages = MutableStateFlow<List<SteamChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<SteamChatMessage>> = _chatMessages.asStateFlow()

    /** True while the open thread's history is loading. */
    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _chatSending = MutableStateFlow(false)
    val chatSending: StateFlow<Boolean> = _chatSending.asStateFlow()

    /** True while the chat text field has focus (the panel uses it so
     * B dismisses the keyboard first instead of closing the thread). */
    private val _chatInputFocused = MutableStateFlow(false)
    val chatInputFocused: StateFlow<Boolean> = _chatInputFocused.asStateFlow()

    /** SteamID64 -> unread count, from the home-tier sessions check. */
    private val _unreadByFriend = MutableStateFlow<Map<String, Int>>(emptyMap())
    val unreadByFriend: StateFlow<Map<String, Int>> = _unreadByFriend.asStateFlow()

    private var collectJob: Job? = null
    private var selfSteamId: String? = null

    fun setChatInputFocused(focused: Boolean) {
        _chatInputFocused.value = focused
    }

    /**
     * Opens a thread with [friend]: connects the CM session if
     * needed, loads history, then collects live incoming messages.
     * A connect failure leaves the thread open with the error and a
     * retry — the user backs out and taps the friend again, or taps
     * Retry in the thread ([retryOpenChat]).
     */
    fun openChat(context: Context, friend: SteamApi.SteamFriend) {
        if (_chatRecipient.value?.steamId == friend.steamId) return
        _chatRecipient.value = friend
        _chatMessages.value = emptyList()
        _chatError.value = null
        _chatLoading.value = true
        val tokens = SteamAuth.loadTokens(context) ?: run {
            _chatLoading.value = false
            _chatError.value = "Not signed in to Steam."
            return
        }
        selfSteamId = tokens.steamId
        collectJob?.cancel()
        collectJob = scope.launch {
            when (val connected = SteamCmClient.connect(
                refreshToken = tokens.refreshToken,
                accountName = tokens.accountName,
                steamId = tokens.steamId,
            )) {
                is SteamCmClient.ConnectResult.Connected -> {
                    loadHistory(friend, tokens.steamId)
                    launch { collectIncoming(friend) }
                    launch {
                        SteamCmClient.connectionLost.collect {
                            if (_chatRecipient.value?.steamId == friend.steamId) {
                                _chatError.value =
                                    "Steam chat disconnected. Reopen the chat to try again."
                            }
                        }
                    }
                }
                is SteamCmClient.ConnectResult.LogonFailed -> {
                    _chatLoading.value = false
                    _chatError.value =
                        "Steam chat couldn't connect (code ${connected.eresult}). " +
                            "Your friends list still works — try again, or sign in again if it keeps failing."
                }
                SteamCmClient.ConnectResult.NetworkError -> {
                    _chatLoading.value = false
                    _chatError.value = "Couldn't reach Steam chat. Check the connection and try again."
                }
                SteamCmClient.ConnectResult.Timeout -> {
                    _chatLoading.value = false
                    _chatError.value = "Steam chat took too long to connect. Try again."
                }
            }
        }
    }

    /** Re-runs the open for the current recipient (thread Retry). */
    fun retryOpenChat(context: Context) {
        val friend = _chatRecipient.value ?: return
        _chatRecipient.value = null
        openChat(context, friend)
    }

    /** Closes the open thread: stops the collect, disconnects the
     * CM session, clears the thread. */
    fun closeChat() {
        collectJob?.cancel()
        collectJob = null
        _chatRecipient.value = null
        _chatMessages.value = emptyList()
        _chatError.value = null
        _chatLoading.value = false
        _chatSending.value = false
        _chatInputFocused.value = false
        SteamCmClient.disconnect()
    }

    private suspend fun loadHistory(friend: SteamApi.SteamFriend, selfId: String) {
        if (_chatRecipient.value?.steamId != friend.steamId) return
        when (val history = SteamCmClient.getRecentMessages(selfId, friend.steamId, HISTORY_COUNT)) {
            is SteamCmClient.HistoryResult.Ok -> {
                if (_chatRecipient.value?.steamId != friend.steamId) return
                val selfAccountId = (selfId.toLongOrNull() ?: 0L).toInt()
                val friendAccountId = (friend.steamId.toLongOrNull() ?: 0L).toInt()
                // Steam returns newest-first; the thread is chronological.
                _chatMessages.value = history.messages.reversed().mapNotNull { m ->
                    val isOwn = m.accountId == selfAccountId
                    if (!isOwn && m.accountId != friendAccountId) return@mapNotNull null
                    SteamChatMessage(
                        id = steamChatMessageId(m.timestampSec, m.ordinal),
                        authorId = if (isOwn) selfId else friend.steamId,
                        content = stripSteamMarkup(m.message),
                        timestampMs = m.timestampSec.toLong() * 1000L,
                        isOwn = isOwn,
                    )
                }
                _chatLoading.value = false
                val latest = history.messages.maxOfOrNull { it.timestampSec } ?: 0
                if (latest > 0) SteamCmClient.ackMessage(friend.steamId, latest)
            }
            is SteamCmClient.HistoryResult.Failed -> {
                _chatLoading.value = false
                _chatError.value = history.message
            }
            SteamCmClient.HistoryResult.NotConnected -> {
                _chatLoading.value = false
                _chatError.value = "Steam chat disconnected. Reopen the chat to try again."
            }
            SteamCmClient.HistoryResult.Timeout -> {
                _chatLoading.value = false
                _chatError.value = "Loading history took too long. Try again."
            }
        }
    }

    private suspend fun collectIncoming(friend: SteamApi.SteamFriend) {
        SteamCmClient.incoming.collect { incoming ->
            if (_chatRecipient.value?.steamId != friend.steamId) return@collect
            if (incoming.friendSteamId != friend.steamId) return@collect
            if (incoming.chatEntryType != SteamCmProtocol.CHAT_ENTRY_CHAT_MSG) return@collect
            appendMessage(
                SteamChatMessage(
                    id = steamChatMessageId(incoming.timestampSec, incoming.ordinal),
                    authorId = if (incoming.localEcho) (selfSteamId ?: "") else friend.steamId,
                    content = stripSteamMarkup(incoming.message),
                    timestampMs = incoming.timestampSec.toLong() * 1000L,
                    isOwn = incoming.localEcho,
                ),
            )
            if (!incoming.localEcho) {
                SteamCmClient.ackMessage(friend.steamId, incoming.timestampSec)
            }
        }
    }

    /**
     * Sends [content] to the open thread's friend. On success the
     * message is appended locally with the server timestamp +
     * ordinal from the response; the live echo (if any) dedups
     * against that id, so it never appears twice.
     */
    fun sendChatMessage(content: String) {
        val friend = _chatRecipient.value ?: return
        val text = content.trim()
        if (text.isEmpty() || _chatSending.value) return
        if (text.length > MAX_MESSAGE_CHARS) {
            _chatError.value = "Messages are limited to $MAX_MESSAGE_CHARS characters."
            return
        }
        _chatSending.value = true
        _chatError.value = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                SteamCmClient.sendMessage(friend.steamId, text)
            }
            _chatSending.value = false
            if (_chatRecipient.value?.steamId != friend.steamId) return@launch
            when (result) {
                is SteamCmClient.SendResult.Ok -> {
                    appendMessage(
                        SteamChatMessage(
                            id = steamChatMessageId(result.serverTimestamp, result.ordinal),
                            authorId = selfSteamId ?: "",
                            content = stripSteamMarkup(result.displayText),
                            timestampMs = result.serverTimestamp.toLong() * 1000L,
                            isOwn = true,
                        ),
                    )
                }
                is SteamCmClient.SendResult.Failed -> {
                    _chatError.value = result.message
                }
                SteamCmClient.SendResult.NotConnected -> {
                    _chatError.value = "Steam chat disconnected. Reopen the chat to try again."
                }
                SteamCmClient.SendResult.Timeout -> {
                    _chatError.value = "That message took too long to send. Try again."
                }
            }
        }
    }

    /** Appends a message unless its (timestamp, ordinal) id is
     * already in the thread. */
    private fun appendMessage(msg: SteamChatMessage) {
        val current = _chatMessages.value
        if (current.any { it.id == msg.id }) return
        _chatMessages.value = current + msg
    }

    /**
     * Home-tier unread check, run alongside the friends load.
     * Best-effort: any failure just leaves the previous counts (or
     * none) — no error is ever surfaced for this.
     */
    fun refreshUnread(context: Context) {
        val tokens = SteamAuth.loadTokens(context) ?: return
        scope.launch {
            val sessions = withContext(Dispatchers.IO) {
                SteamApi.getActiveMessageSessions(tokens.accessToken)
            } ?: return@launch
            _unreadByFriend.value = sessions
        }
    }

    /** Clears the unread count for a friend (called when its thread opens). */
    fun clearUnread(friendSteamId: String) {
        val current = _unreadByFriend.value
        if (!current.containsKey(friendSteamId)) return
        _unreadByFriend.value = current - friendSteamId
    }
}
