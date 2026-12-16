package com.overclocked.launcher.data

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.security.MessageDigest
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Rift Radio (0.6.0 track): home-screen music from Chris's own
 * productions. The status pill grows a radio segment (equalizer +
 * scrolling "Rift Radio · <Title> — <Artist>") while the radio is
 * on; controls live in the radio sheet and Settings, never in the
 * pill.
 *
 * Tracks download on first use from the Rift-Launcher GitHub
 * release `rift-radio-pack-v1` (per-track OGG assets: `<slug>.ogg`
 * full mix, `<slug>-bed.ogg` radio bed, plus `manifest.json`) and
 * land in the visible "Rift Launcher/Radio" folder ([RiftStorage])
 * so users can find and delete them. Every file's SHA-256 is
 * verified against the manifest before it is committed.
 *
 * Playback is a plain [MediaPlayer] over the stored files. Shuffle
 * is tier-weighted (calmest tiers first, shuffled within a tier).
 * Leaving Rift (game launch) fades the music out; returning
 * resumes it if it was playing.
 *
 * 0.5.8 polish: playback memory (the last track + position are
 * persisted and restored on start instead of always restarting at
 * the first track), sticky user pause (a pause the user asked for
 * survives lock/unlock, page changes and app restarts; only
 * duck/background pauses auto-resume — see [RadioPauseReason]),
 * and a Lo-fi control that shapes the sound toward a muffled
 * radio character in real time (see [RadioLoFi] for the honest
 * limits of the Equalizer-based approximation).
 */

// ---- Manifest model (mirrors rift-radio-pack-v1/manifest.json) ----

@Serializable
data class RadioManifest(
    val pack: String = "",
    val version: Int = 0,
    val tracks: List<RadioTrack> = emptyList(),
)

@Serializable
data class RadioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Int? = null,
    val key: String? = null,
    /** Home-screen suitability, 5 = calmest. Drives shuffle order. */
    val tier: Int = 3,
    val full: RadioFile,
    val bed: RadioFile,
)

@Serializable
data class RadioFile(
    val file: String,
    val bytes: Long,
    val sha256: String,
)

enum class RadioMix { BED, FULL }

/** Release-asset file name for [track] in [mix] (bed assets carry a `-bed` suffix). */
fun radioAssetName(track: RadioTrack, mix: RadioMix): String = when (mix) {
    RadioMix.FULL -> track.full.file
    RadioMix.BED -> track.bed.file
}

/** Local file name in the Radio folder — matches the asset name so the folder reads clearly. */
fun radioLocalName(track: RadioTrack, mix: RadioMix): String = radioAssetName(track, mix)

fun radioFileFor(track: RadioTrack, mix: RadioMix): RadioFile = when (mix) {
    RadioMix.FULL -> track.full
    RadioMix.BED -> track.bed
}

/** SHA-256 hex of [bytes] — the verification primitive the downloader checks against the manifest. */
fun radioSha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/** True when [actualSha256] matches the manifest entry (case-insensitive, trimmed). */
fun radioChecksumMatches(expected: String, actualSha256: String): Boolean =
    expected.trim().equals(actualSha256.trim(), ignoreCase = true)

// ---- Queue ordering (pure; unit-tested) ----

object RadioQueue {
    /**
     * Play order for [tracks]. Shuffle off: manifest order.
     * Shuffle on: tiers descending (calmest first), shuffled within
     * each tier with [random]. [avoidFirstId] (the track that just
     * finished) is never placed first when another track exists.
     */
    fun order(tracks: List<RadioTrack>, shuffle: Boolean, random: Random, avoidFirstId: String? = null): List<RadioTrack> {
        if (tracks.isEmpty()) return emptyList()
        val ordered = if (!shuffle) tracks
        else tracks.groupBy { it.tier }
            .entries.sortedByDescending { it.key }
            .flatMap { (_, tierTracks) -> tierTracks.shuffled(random) }
        if (avoidFirstId != null && ordered.size > 1 && ordered.first().id == avoidFirstId) {
            return ordered.drop(1) + ordered.first()
        }
        return ordered
    }

    /** The track after [currentId] in [order], wrapping; null when the order is empty. */
    fun next(order: List<RadioTrack>, currentId: String?): RadioTrack? {
        if (order.isEmpty()) return null
        val index = order.indexOfFirst { it.id == currentId }
        return if (index < 0) order.first() else order[(index + 1) % order.size]
    }
}

// ---- Pause reasons, playback memory, Lo-fi shaping (pure; unit-tested) ----

/**
 * Why the radio is paused. The distinction is what makes a user
 * pause sticky: lock/unlock, page changes and foreground returns
 * may only undo pauses the system caused ([DUCK], [BACKGROUND]),
 * never one the user asked for ([USER]). [NONE] means "playing,
 * or paused with nothing to auto-resume" (e.g. a permanent audio
 * focus loss, which — as before — waits for the user).
 */
enum class RadioPauseReason { NONE, USER, DUCK, BACKGROUND }

object RadioMemoryLogic {
    /** True when an automatic trigger (foreground return, focus regain) may resume playback. */
    fun shouldAutoResume(reason: RadioPauseReason): Boolean =
        reason == RadioPauseReason.DUCK || reason == RadioPauseReason.BACKGROUND

    /**
     * Pause reason after an automatic pause trigger ([auto] is
     * [RadioPauseReason.DUCK], [RadioPauseReason.BACKGROUND], or
     * [RadioPauseReason.NONE] for a permanent focus loss). A user
     * pause is never overwritten, and a trigger that arrives while
     * nothing is playing changes nothing — both rules together are
     * what keep "paused → lock → unlock" paused.
     */
    fun reasonAfterAutoPause(
        current: RadioPauseReason,
        wasPlaying: Boolean,
        auto: RadioPauseReason,
    ): RadioPauseReason = when {
        !wasPlaying || current == RadioPauseReason.USER -> current
        // A permanent focus loss (auto == NONE) must not downgrade
        // an existing duck/background pause: on screen lock the
        // focus loss can arrive after ON_STOP tagged the pause
        // BACKGROUND, and overwriting it with NONE would erase
        // the pending unlock resume (Chris's 0.5.8 test:
        // playing -> lock -> unlock stayed paused).
        auto == RadioPauseReason.NONE &&
            (current == RadioPauseReason.DUCK || current == RadioPauseReason.BACKGROUND) -> current
        else -> auto
    }

    /** What an automatic-resume trigger should do right now. */
    enum class AutoResumeDecision { RESUME, SKIP, DEFER_KEYGUARD }

    /**
     * Decide an auto-resume trigger (foreground return, window
     * focus regain, keyguard dismissal, audio-focus gain).
     * Only duck/background pauses may resume; while the
     * keyguard is still up the attempt is deferred (and
     * retried), never consumed — an ON_RESUME behind the
     * keyguard must not spend the one resume the unlock
     * should get.
     */
    fun autoResumeDecision(
        reason: RadioPauseReason,
        keyguardLocked: Boolean,
    ): AutoResumeDecision = when {
        !shouldAutoResume(reason) -> AutoResumeDecision.SKIP
        keyguardLocked -> AutoResumeDecision.DEFER_KEYGUARD
        else -> AutoResumeDecision.RESUME
    }

    /**
     * Pause reason after a resume attempt: cleared only when
     * playback actually started. A failed attempt (audio focus
     * denied/delayed behind the keyguard, player not ready)
     * keeps the reason so the next trigger — or the bounded
     * retry — can still resume. Clearing first and failing
     * second is how the unlock resume was lost.
     */
    fun reasonAfterResumeAttempt(
        reason: RadioPauseReason,
        started: Boolean,
    ): RadioPauseReason = if (started) RadioPauseReason.NONE else reason

    /**
     * Pause reason when Rift backgrounds (screen lock, game
     * launch). Playing -> BACKGROUND. Already duck/background
     * -> kept. A user pause -> kept. The remaining case is a
     * ready player paused with reason NONE, which means an
     * audio-focus loss beat ON_STOP to the pause (it flips
     * playing=false first, so the wasPlaying rule above would
     * leave NONE and the return would never resume): a
     * mid-track player in that state is a background pause
     * and resumes on return, where the focus request is
     * re-checked before anything plays.
     */
    fun backgroundReason(
        current: RadioPauseReason,
        wasPlaying: Boolean,
        hasMidTrackPlayer: Boolean,
    ): RadioPauseReason = when {
        current == RadioPauseReason.USER -> current
        wasPlaying -> RadioPauseReason.BACKGROUND
        current == RadioPauseReason.DUCK || current == RadioPauseReason.BACKGROUND -> current
        hasMidTrackPlayer -> RadioPauseReason.BACKGROUND
        else -> current
    }

    /** Pause reason restored at startup from the persisted user-pause flag. */
    fun restoredReason(userPaused: Boolean): RadioPauseReason =
        if (userPaused) RadioPauseReason.USER else RadioPauseReason.NONE

    /** Where a radio start should begin: [track] at [startAtMs]; [restored] when it came from memory. */
    data class StartChoice(val track: RadioTrack, val startAtMs: Int, val restored: Boolean)

    /**
     * Pick the track a radio start begins with. A saved track that
     * is still downloaded is restored at its saved position.
     * Otherwise (first-ever start, or the saved track was deleted /
     * not downloaded) the pick is a tier-weighted shuffle via
     * [RadioQueue.order] with the saved id avoided first — never a
     * deterministic first-in-list restart. Null when nothing is
     * downloaded.
     */
    fun chooseStartTrack(
        tracks: List<RadioTrack>,
        downloadedIds: Set<String>,
        savedTrackId: String?,
        savedPositionMs: Int,
        random: Random,
    ): StartChoice? {
        val candidates = tracks.filter { it.id in downloadedIds }
        if (candidates.isEmpty()) return null
        val saved = candidates.firstOrNull { it.id == savedTrackId }
        if (saved != null) {
            return StartChoice(saved, savedPositionMs.coerceAtLeast(0), restored = true)
        }
        val pick = RadioQueue.order(candidates, shuffle = true, random, avoidFirstId = savedTrackId).first()
        return StartChoice(pick, startAtMs = 0, restored = false)
    }

    /**
     * Seek target for resuming [positionMs] into a track of
     * [durationMs]: the position itself, or -1 when the saved spot
     * is at/past the end (within the last 2 s) and playback should
     * move on to the next track instead. An unknown duration
     * (<= 0) keeps the position; the caller re-checks once the
     * player knows the real duration.
     */
    fun clampStartPosition(positionMs: Int, durationMs: Int): Int {
        if (positionMs <= 0) return 0
        if (durationMs <= 0) return positionMs
        return if (positionMs >= durationMs - 2_000) -1 else positionMs
    }
}

/**
 * Lo-fi band shaping. Stock Android has no public biquad low-pass
 * AudioEffect, so this maps the Lo-fi amount (0..1) onto
 * Equalizer band gains that approximate a low-pass sweep
 * (16 kHz → 800 Hz) plus a gentle low-cut (40 Hz → 300 Hz):
 * bands above the high cutoff are cut progressively over ~1.5
 * octaves, bands below the low cutoff more gently. It is a band
 * approximation of a radio character, not a true filter — the
 * exact result depends on the device's band layout, and the
 * engine treats a missing Equalizer as "play flat".
 */
object RadioLoFi {
    /**
     * Per-band gains in millibels for [centerFreqsHz], clamped to
     * [[minGainMb], [maxGainMb]] and never positive (Lo-fi only
     * cuts). loFi = 0 is flat (all zeros); the default 0.6 rolls
     * off above roughly 4.8 kHz with a mild low trim.
     */
    fun loFiBandGains(loFi: Float, centerFreqsHz: List<Int>, minGainMb: Int, maxGainMb: Int): List<Int> {
        val x = loFi.coerceIn(0f, 1f)
        if (x <= 0f) return centerFreqsHz.map { 0 }
        val maxCutMb = (-minGainMb).coerceAtLeast(0).toDouble()
        if (maxCutMb == 0.0) return centerFreqsHz.map { 0 }
        val depth = sqrt(x.toDouble())
        // Log sweeps; the 1.8 exponent puts the 0.6 default at ~4.8 kHz.
        val highCutoffHz = 16_000.0 * 0.05.pow(x.toDouble().pow(1.8))
        val lowCutoffHz = 40.0 * 7.5.pow(x.toDouble())
        return centerFreqsHz.map { freqHz ->
            val f = freqHz.coerceAtLeast(1).toDouble()
            var cutMb = 0.0
            if (f > highCutoffHz) cutMb += maxCutMb * smoothstep(log2(f / highCutoffHz) / 1.5)
            if (f < lowCutoffHz) cutMb += maxCutMb * 0.7 * smoothstep(log2(lowCutoffHz / f) / 1.5)
            minOf((-cutMb * depth).roundToInt(), 0).coerceIn(minGainMb, maxGainMb)
        }
    }

    private fun smoothstep(t: Double): Double {
        val c = t.coerceIn(0.0, 1.0)
        return c * c * (3.0 - 2.0 * c)
    }
}

// ---- Pill text (pure; unit-tested) ----

object RadioText {
    /** The scrolling pill line for the current radio state. */
    fun pillLine(state: RiftRadio.State): String = when (state) {
        is RiftRadio.State.Off -> ""
        is RiftRadio.State.Downloading -> "Rift Radio · Downloading… ${state.percent}%"
        is RiftRadio.State.Failed -> "Rift Radio · Download failed — tap to retry"
        is RiftRadio.State.Ready -> when {
            state.playing && state.current != null -> "Rift Radio · ${state.current.title} — ${state.current.artist}"
            state.current != null -> "Rift Radio · Paused"
            else -> "Rift Radio"
        }
    }
}

// ---- Download state machine (pure transitions; unit-tested) ----

enum class RadioDownloadPhase { IDLE, FETCHING_MANIFEST, DOWNLOADING, VERIFYING, READY, FAILED }

object RadioDownloadMachine {
    /** Legal phase transitions. Retry re-enters at FETCHING_MANIFEST from FAILED or READY. */
    fun canTransition(from: RadioDownloadPhase, to: RadioDownloadPhase): Boolean = when (from) {
        RadioDownloadPhase.IDLE -> to == RadioDownloadPhase.FETCHING_MANIFEST || to == RadioDownloadPhase.READY
        RadioDownloadPhase.FETCHING_MANIFEST ->
            to == RadioDownloadPhase.DOWNLOADING || to == RadioDownloadPhase.FAILED
        RadioDownloadPhase.DOWNLOADING ->
            to == RadioDownloadPhase.VERIFYING || to == RadioDownloadPhase.FAILED || to == RadioDownloadPhase.IDLE
        RadioDownloadPhase.VERIFYING ->
            to == RadioDownloadPhase.READY || to == RadioDownloadPhase.FAILED
        RadioDownloadPhase.READY ->
            to == RadioDownloadPhase.FETCHING_MANIFEST || to == RadioDownloadPhase.IDLE
        RadioDownloadPhase.FAILED ->
            to == RadioDownloadPhase.FETCHING_MANIFEST || to == RadioDownloadPhase.IDLE
    }
}

// ---- Controller ----

object RiftRadio {
    private const val TAG = "RiftRadio"
    private const val RELEASE_BASE =
        "https://github.com/overclockedhq/Rift-Launcher/releases/download/rift-radio-pack-v1"
    private const val MANIFEST_URL = "$RELEASE_BASE/manifest.json"
    private const val MANIFEST_LOCAL = "manifest.json"

    private val ENABLED_KEY = booleanPreferencesKey("radio_enabled")
    private val MIX_KEY = stringPreferencesKey("radio_mix")
    private val VOLUME_KEY = floatPreferencesKey("radio_volume")
    private val SHUFFLE_KEY = booleanPreferencesKey("radio_shuffle")
    private val LOFI_KEY = floatPreferencesKey("radio_lofi")
    private val MANIFEST_CACHE_KEY = stringPreferencesKey("radio_manifest_cache")

    // Playback memory (0.5.8): where the radio left off, so a
    // restart resumes there instead of at the first track. The
    // order is the ordered track-id list (comma-joined; ids are
    // slugs) so a shuffled queue survives a restart intact.
    private val LAST_TRACK_KEY = stringPreferencesKey("radio_last_track_id")
    private val LAST_POSITION_KEY = intPreferencesKey("radio_last_position_ms")
    private val USER_PAUSED_KEY = booleanPreferencesKey("radio_user_paused")
    private val ORDER_KEY = stringPreferencesKey("radio_order_ids")

    const val DEFAULT_VOLUME = 0.35f
    const val DEFAULT_LOFI = 0.6f

    sealed interface State {
        data object Off : State
        data class Downloading(val percent: Int, val phase: RadioDownloadPhase) : State
        data class Failed(val reason: String) : State
        data class Ready(
            val current: RadioTrack?,
            val playing: Boolean,
            val downloadedIds: Set<String>,
        ) : State
    }

    private val _state = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = _state

    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var appContext: Context? = null
    private var manifest: RadioManifest? = null
    private var downloadedIds: Set<String> = emptySet()
    private var order: List<RadioTrack> = emptyList()
    private var current: RadioTrack? = null
    private var player: MediaPlayer? = null
    private var equalizer: Equalizer? = null

    /**
     * Why playback is paused (see [RadioPauseReason]). Invariant:
     * while playing this is [RadioPauseReason.NONE]. Replaces the
     * old wasPlayingBeforeBackground flag, which could not tell a
     * user pause from a system pause and so resumed both.
     */
    private var pauseReason: RadioPauseReason = RadioPauseReason.NONE

    /** Seek target for [current] when no player is prepared yet (paused restore / focus-denied start). */
    private var pendingStartMs: Int = 0

    private var focusRequest: AudioFocusRequest? = null
    private var downloadJob: Job? = null
    private var fadeJob: Job? = null
    private var memorySaverJob: Job? = null

    /** Bounded unlock-resume retry (keyguard up / focus not yet granted). */
    private var autoResumeRetryJob: Job? = null

    // ---- Prefs ----

    fun enabledFlow(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[ENABLED_KEY] ?: false }

    fun mixFlow(context: Context): Flow<RadioMix> =
        context.downloadsDataStore.data.map {
            if (it[MIX_KEY] == RadioMix.FULL.name) RadioMix.FULL else RadioMix.BED
        }

    fun volumeFlow(context: Context): Flow<Float> =
        context.downloadsDataStore.data.map { (it[VOLUME_KEY] ?: DEFAULT_VOLUME).coerceIn(0f, 1f) }

    fun shuffleFlow(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[SHUFFLE_KEY] ?: true }

    /** Lo-fi amount, 0f (flat) .. 1f (full radio character). See [RadioLoFi]. */
    fun loFiFlow(context: Context): Flow<Float> =
        context.downloadsDataStore.data.map { (it[LOFI_KEY] ?: DEFAULT_LOFI).coerceIn(0f, 1f) }

    suspend fun setEnabled(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[ENABLED_KEY] = on }
        // Toggling the radio on is a user play intent: it clears a
        // persisted user pause (an app relaunch does not — see init).
        if (on) enable(userInitiated = true) else disable()
    }

    suspend fun setMix(context: Context, mix: RadioMix) {
        context.downloadsDataStore.edit { it[MIX_KEY] = mix.name }
        // Swap the track to the other mix at the same spot. A
        // paused-but-prepared player is re-prepared too, so Play
        // after a mix change doesn't resume the old mix's file.
        val track = current ?: return
        val ready = _state.value as? State.Ready ?: return
        val position = runCatching { player?.currentPosition ?: pendingStartMs }.getOrDefault(pendingStartMs)
        when {
            ready.playing -> playTrack(track, mix, position)
            player != null -> prepareAndMaybePlay(track, mix, position, autoplay = false)
            else -> pendingStartMs = position
        }
    }

    /** Set the Lo-fi amount: clamps to 0..1, persists, and re-shapes the live player at once. */
    suspend fun setLoFi(context: Context, value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        context.downloadsDataStore.edit { it[LOFI_KEY] = clamped }
        applyLoFiLive(clamped)
    }

    suspend fun setVolume(context: Context, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        context.downloadsDataStore.edit { it[VOLUME_KEY] = clamped }
        runCatching { player?.setVolume(clamped, clamped) }
    }

    suspend fun setShuffle(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[SHUFFLE_KEY] = on }
        rebuildOrder(avoidFirstId = current?.id)
    }
    // ---- Lifecycle ----

    /** Call once from MainActivity (next to EnhancedAccess.init). */
    fun init(context: Context) {
        appContext = context.applicationContext
        scope.launch {
            val cached = context.downloadsDataStore.data.first()[MANIFEST_CACHE_KEY]
            if (cached != null) {
                manifest = runCatching { json.decodeFromString(RadioManifest.serializer(), cached) }.getOrNull()
            }
            refreshDownloaded()
            // A relaunch is not a user play intent: a persisted
            // user pause restores paused (see becomeReady).
            if (enabledFlow(context).first()) enable(userInitiated = false)
        }
    }

    /**
     * Rift went to background (game launched, screen locked):
     * fade out and remember the pause as system-caused. A user
     * pause is left exactly as it is — backgrounding never
     * rewrites [RadioPauseReason.USER].
     */
    fun onRiftBackgrounded() {
        val ready = _state.value as? State.Ready ?: return
        // No resume attempts while backgrounded/locked: the
        // unlock triggers (focus regain, USER_PRESENT) start
        // a fresh attempt then.
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        val before = pauseReason
        pauseReason = RadioMemoryLogic.backgroundReason(
            current = pauseReason,
            wasPlaying = ready.playing,
            hasMidTrackPlayer = hasMidTrackPlayer(),
        )
        Log.d(
            TAG,
            "backgrounded playing=${ready.playing} reason $before->$pauseReason track=${current?.id}",
        )
        if (!ready.playing) {
            saveMemory()
            return
        }
        fadeOutAndPause()
    }

    /**
     * True when a prepared player is paused mid-track: the
     * signature of an audio-focus loss that beat ON_STOP to
     * the pause (see [RadioMemoryLogic.backgroundReason]).
     */
    private fun hasMidTrackPlayer(): Boolean {
        val mp = player ?: return false
        return runCatching {
            val position = mp.currentPosition
            val duration = mp.duration
            position > 0 && (duration <= 0 || position < duration - 1_500)
        }.getOrDefault(false)
    }

    /**
     * Rift is foreground again. Safe from every call site
     * (ON_RESUME after unlock, return from a game, page/tab
     * changes that cycle the lifecycle): only duck/background
     * pauses resume, so a user pause survives all of them, and
     * playing playback (reason NONE) is left untouched.
     */
    fun onRiftForegrounded() {
        autoResume("foreground")
    }

    /**
     * The launcher window regained focus. Fingerprint unlock
     * can regain focus without an ON_RESUME (the activity was
     * already resumed behind the keyguard — the same ordering
     * the 0.5.8 immersive re-apply covers), so focus regain
     * is its own resume trigger, not just a bar re-hide.
     */
    fun onWindowFocusRegained() {
        autoResume("focus")
    }

    /** The keyguard was dismissed (ACTION_USER_PRESENT): the definitive unlock signal. */
    fun onUserPresent() {
        autoResume("user-present")
    }

    private fun isKeyguardLocked(): Boolean {
        val context = appContext ?: return false
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return false
        return runCatching { keyguard.isKeyguardLocked }.getOrDefault(false)
    }

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }

    /** The station's tracks in manifest order (empty until the manifest is known). */
    fun manifestTracks(): List<RadioTrack> = manifest?.tracks ?: emptyList()

    // ---- Enable / disable ----

    private fun enable(userInitiated: Boolean) {
        if (downloadJob?.isActive == true) return
        val ready = _state.value as? State.Ready
        if (ready != null) {
            // Already up: never restart the track from here. A
            // user-initiated enable of a paused radio is a play
            // press; anything else leaves playback untouched.
            if (userInitiated && !ready.playing) resume()
            return
        }
        scope.launch {
            if (userInitiated) {
                // The user turned the radio on: clear any persisted
                // user pause before becomeReady reads memory.
                pauseReason = RadioPauseReason.NONE
                val context = appContext
                if (context != null) {
                    context.downloadsDataStore.edit { it[USER_PAUSED_KEY] = false }
                }
            }
            val tracks = manifest?.tracks
            if (tracks == null || downloadedIds.size < tracks.size) {
                // First enable (or a partial pack): download what's
                // missing; completion starts playback.
                startDownload()
            } else {
                becomeReady(autoplay = true)
            }
        }
    }

    private fun disable() {
        downloadJob?.cancel()
        downloadJob = null
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        // stopPlayer persists track + position (and the user-pause
        // flag as it stands) before releasing, so turning the
        // radio back on resumes where it left off.
        stopPlayer()
        abandonFocus()
        pauseReason = RadioPauseReason.NONE
        _state.value = State.Off
    }

    private fun becomeReady(autoplay: Boolean) {
        scope.launch {
            val context = appContext ?: return@launch
            val memory = readMemory(context)
            restoreOrder(memory)
            pauseReason = RadioMemoryLogic.restoredReason(memory.userPaused)
            // Restore the saved track + position; a missing saved
            // track (or first-ever start) falls back to a shuffle
            // pick — never the deterministic first track.
            val choice = RadioMemoryLogic.chooseStartTrack(
                manifest?.tracks ?: emptyList(), downloadedIds,
                memory.trackId, memory.positionMs, Random.Default,
            )
            if (choice == null) {
                current = null
                pendingStartMs = 0
                _state.value = State.Ready(current = null, playing = false, downloadedIds = downloadedIds)
                return@launch
            }
            current = choice.track
            pendingStartMs = choice.startAtMs
            _state.value = State.Ready(current = choice.track, playing = false, downloadedIds = downloadedIds)
            if (autoplay && pauseReason != RadioPauseReason.USER) {
                playTrack(choice.track, currentMix(), choice.startAtMs)
                // A start that could not play yet (audio focus
                // denied behind the keyguard on a relaunch) is
                // a background pause, not a dead end: the
                // unlock triggers retry it.
                if ((_state.value as? State.Ready)?.playing != true) {
                    pauseReason = RadioPauseReason.BACKGROUND
                    Log.d(TAG, "startup autoplay deferred reason=BACKGROUND track=${choice.track.id}")
                    scheduleAutoResumeRetry("startup")
                }
            } else {
                // User-paused restore: prepare + seek now (no audio
                // focus yet) so pressing Play lands on the exact
                // saved spot. If preparing fails, resume() falls
                // back to pendingStartMs.
                prepareAndMaybePlay(choice.track, currentMix(), choice.startAtMs, autoplay = false)
            }
        }
    }

    // ---- Playback memory ----

    private data class MemorySnapshot(
        val trackId: String?,
        val positionMs: Int,
        val userPaused: Boolean,
        val orderIds: List<String>,
    )

    private suspend fun readMemory(context: Context): MemorySnapshot {
        val prefs = context.downloadsDataStore.data.first()
        return MemorySnapshot(
            trackId = prefs[LAST_TRACK_KEY],
            positionMs = prefs[LAST_POSITION_KEY] ?: 0,
            userPaused = prefs[USER_PAUSED_KEY] ?: false,
            orderIds = prefs[ORDER_KEY]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }

    /** Persist [trackId] at [positionMs] plus the current order and user-pause flag. */
    private suspend fun persistMemoryNow(trackId: String?, positionMs: Int) {
        val context = appContext ?: return
        val orderIds = order.joinToString(",") { it.id }
        val userPaused = pauseReason == RadioPauseReason.USER
        context.downloadsDataStore.edit {
            if (trackId != null) it[LAST_TRACK_KEY] = trackId else it.remove(LAST_TRACK_KEY)
            it[LAST_POSITION_KEY] = positionMs.coerceAtLeast(0)
            it[USER_PAUSED_KEY] = userPaused
            it[ORDER_KEY] = orderIds
        }
    }

    private fun persistMemory(trackId: String?, positionMs: Int) {
        // Capture the order + pause flag now, not when the launched
        // edit runs — callers (disable) may reset pauseReason
        // before the coroutine executes.
        val orderIds = order.joinToString(",") { it.id }
        val userPaused = pauseReason == RadioPauseReason.USER
        val context = appContext ?: return
        scope.launch {
            context.downloadsDataStore.edit {
                if (trackId != null) it[LAST_TRACK_KEY] = trackId else it.remove(LAST_TRACK_KEY)
                it[LAST_POSITION_KEY] = positionMs.coerceAtLeast(0)
                it[USER_PAUSED_KEY] = userPaused
                it[ORDER_KEY] = orderIds
            }
        }
    }

    /** Persist where playback stands right now (current track, live position). */
    private fun saveMemory() {
        val trackId = current?.id
        val position = runCatching { player?.currentPosition ?: pendingStartMs }.getOrDefault(pendingStartMs)
        persistMemory(trackId, position)
    }

    private fun persistUserPaused(userPaused: Boolean) {
        val context = appContext ?: return
        scope.launch { context.downloadsDataStore.edit { it[USER_PAUSED_KEY] = userPaused } }
    }

    /** Forget the saved track + position (its files were deleted). The order is kept. */
    private fun clearSavedTrack() {
        val context = appContext ?: return
        scope.launch {
            context.downloadsDataStore.edit {
                it.remove(LAST_TRACK_KEY)
                it[LAST_POSITION_KEY] = 0
            }
        }
    }

    /** Forget the saved track only when [trackId] is the saved one. */
    private fun clearSavedTrackIf(trackId: String) {
        val context = appContext ?: return
        scope.launch {
            if (context.downloadsDataStore.data.first()[LAST_TRACK_KEY] == trackId) {
                context.downloadsDataStore.edit {
                    it.remove(LAST_TRACK_KEY)
                    it[LAST_POSITION_KEY] = 0
                }
            }
        }
    }

    /**
     * Rebuild the play order at radio start: the persisted order
     * when shuffle is on (so a shuffled queue survives restarts),
     * with any tracks missing from it shuffled in at the end;
     * otherwise a fresh [RadioQueue.order].
     */
    private suspend fun restoreOrder(memory: MemorySnapshot) {
        val tracks = manifest?.tracks ?: return
        val context = appContext ?: return
        val shuffle = shuffleFlow(context).first()
        order = if (shuffle && memory.orderIds.isNotEmpty()) {
            val byId = tracks.associateBy { it.id }
            val savedIds = memory.orderIds.toSet()
            val restored = memory.orderIds.mapNotNull { byId[it] }
            val missing = tracks.filter { it.id !in savedIds }
            restored + RadioQueue.order(missing, shuffle = true, Random.Default)
        } else {
            RadioQueue.order(tracks, shuffle, Random.Default, avoidFirstId = null)
        }
    }

    /** While playing, persist the position every few seconds so a hard kill loses almost nothing. */
    private fun startMemorySaver() {
        memorySaverJob?.cancel()
        memorySaverJob = scope.launch {
            while (true) {
                delay(5_000)
                if ((_state.value as? State.Ready)?.playing == true) saveMemory()
            }
        }
    }

    // ---- Download ----

    /** Download (or finish downloading) the pack. Safe to call when already Ready. */
    fun startDownload() {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch { runDownload() }
    }

    fun retryDownload() = startDownload()

    private suspend fun runDownload() {
        val context = appContext ?: return
        var phase = RadioDownloadPhase.FETCHING_MANIFEST
        fun moveTo(next: RadioDownloadPhase): Boolean {
            if (!RadioDownloadMachine.canTransition(phase, next)) {
                Log.w(TAG, "Illegal download transition $phase -> $next")
                return false
            }
            phase = next
            return true
        }
        try {
            _state.value = State.Downloading(percent = 0, phase = phase)
            val fetched = withContext(Dispatchers.IO) { fetchManifest(context) }
                ?: run {
                    moveTo(RadioDownloadPhase.FAILED)
                    _state.value = State.Failed("Couldn't reach the radio pack. Check the connection and retry.")
                    return
                }
            manifest = fetched
            context.downloadsDataStore.edit {
                it[MANIFEST_CACHE_KEY] = json.encodeToString(RadioManifest.serializer(), fetched)
            }
            if (!moveTo(RadioDownloadPhase.DOWNLOADING)) return

            val files = fetched.tracks.flatMap { track ->
                listOf(track to RadioMix.BED, track to RadioMix.FULL)
            }
            val totalBytes = files.sumOf { (track, mix) -> radioFileFor(track, mix).bytes }
            var doneBytes = 0L

            for ((track, mix) in files) {
                val entry = radioFileFor(track, mix)
                val localName = radioLocalName(track, mix)
                val existingOk = withContext(Dispatchers.IO) {
                    val loc = RiftStorage.find(context, RiftStorage.Folder.RADIO, localName)
                    loc != null && verifyStored(context, loc, entry)
                }
                if (existingOk) {
                    doneBytes += entry.bytes
                    _state.value = State.Downloading(percentOf(doneBytes, totalBytes), phase)
                    continue
                }
                val ok = withContext(Dispatchers.IO) {
                    val staged = RiftStorage.stagingFile(context, localName)
                    val downloaded = RiftDownload.toFile("$RELEASE_BASE/${radioAssetName(track, mix)}", staged) { done, _ ->
                        val overall = doneBytes + done
                        scope.launch {
                            _state.value = State.Downloading(percentOf(overall, totalBytes), phase)
                        }
                    }
                    if (!downloaded) {
                        staged.delete()
                        return@withContext false
                    }
                    val sha = RiftStorage.sha256(staged)
                    if (!radioChecksumMatches(entry.sha256, sha)) {
                        Log.w(TAG, "Checksum mismatch for $localName")
                        staged.delete()
                        return@withContext false
                    }
                    RiftStorage.commit(context, RiftStorage.Folder.RADIO, localName, staged) != null
                }
                if (!ok) {
                    moveTo(RadioDownloadPhase.FAILED)
                    _state.value = State.Failed("Download failed on ${track.title}. Tap to retry.")
                    return
                }
                doneBytes += entry.bytes
                _state.value = State.Downloading(percentOf(doneBytes, totalBytes), phase)
            }

            if (!moveTo(RadioDownloadPhase.VERIFYING)) return
            _state.value = State.Downloading(percent = 100, phase = phase)
            refreshDownloaded()
            if (!moveTo(RadioDownloadPhase.READY)) return
            becomeReady(autoplay = true)
        } catch (e: Exception) {
            Log.w(TAG, "Radio download failed: ${e.message}")
            _state.value = State.Failed("Download failed. Tap to retry.")
        }
    }

    private fun percentOf(done: Long, total: Long): Int =
        if (total <= 0L) 0 else ((done * 100L) / total).toInt().coerceIn(0, 100)

    private fun fetchManifest(context: Context): RadioManifest? {
        val staged = RiftStorage.stagingFile(context, MANIFEST_LOCAL)
        if (!RiftDownload.toFile(MANIFEST_URL, staged)) {
            staged.delete()
            return null
        }
        val parsed = runCatching {
            json.decodeFromString(RadioManifest.serializer(), staged.readText())
        }.getOrNull()
        if (parsed != null) {
            // Keep a copy next to the tracks so the folder explains itself.
            RiftStorage.commit(context, RiftStorage.Folder.RADIO, MANIFEST_LOCAL, staged)
        } else {
            staged.delete()
        }
        return parsed
    }

    private fun verifyStored(context: Context, location: String, entry: RadioFile): Boolean {
        if (RiftStorage.size(context, location) != entry.bytes) return false
        val bytes = RiftStorage.openInput(context, location)?.use { it.readBytes() } ?: return false
        return radioChecksumMatches(entry.sha256, radioSha256(bytes))
    }

    private suspend fun refreshDownloaded() {
        val context = appContext ?: return
        val tracks = manifest?.tracks ?: return
        downloadedIds = withContext(Dispatchers.IO) {
            tracks.filter { track ->
                listOf(RadioMix.BED, RadioMix.FULL).all { mix ->
                    RiftStorage.exists(context, RiftStorage.Folder.RADIO, radioLocalName(track, mix))
                }
            }.map { it.id }.toSet()
        }
        val ready = _state.value as? State.Ready
        if (ready != null) _state.value = ready.copy(downloadedIds = downloadedIds)
    }

    // ---- Delete ----

    /** Remove one track's files (both mixes). It can be re-downloaded from Settings. */
    fun deleteTrack(trackId: String) {
        val context = appContext ?: return
        val track = manifest?.tracks?.firstOrNull { it.id == trackId } ?: return
        scope.launch {
            if (current?.id == trackId) {
                stopPlayer()
                current = null
                pendingStartMs = 0
            }
            // A deleted saved track must not be "restored" later;
            // the start-track fallback shuffle-picks instead.
            clearSavedTrackIf(trackId)
            withContext(Dispatchers.IO) {
                listOf(RadioMix.BED, RadioMix.FULL).forEach { mix ->
                    RiftStorage.delete(context, RiftStorage.Folder.RADIO, radioLocalName(track, mix))
                }
            }
            downloadedIds = downloadedIds - trackId
            val ready = _state.value as? State.Ready
            if (ready != null) {
                _state.value = ready.copy(
                    current = if (ready.current?.id == trackId) null else ready.current,
                    playing = if (ready.current?.id == trackId) false else ready.playing,
                    downloadedIds = downloadedIds,
                )
            }
        }
    }

    /** Remove every downloaded radio file. The manifest cache stays so tracks can re-download. */
    fun deleteAllDownloads() {
        val context = appContext ?: return
        scope.launch {
            stopPlayer()
            current = null
            pendingStartMs = 0
            clearSavedTrack()
            withContext(Dispatchers.IO) {
                RiftStorage.list(context, RiftStorage.Folder.RADIO).forEach { name ->
                    RiftStorage.delete(context, RiftStorage.Folder.RADIO, name)
                }
            }
            downloadedIds = emptySet()
            // Stay Off when the radio is off — deleting files must
            // not conjure the pill.
            if (_state.value is State.Ready) {
                _state.value = State.Ready(current = null, playing = false, downloadedIds = emptySet())
            }
        }
    }

    /** Re-download any missing tracks (Settings "Downloaded pack" row). */
    fun downloadMissing() {
        val context = appContext ?: return
        scope.launch {
            if (!enabledFlow(context).first()) {
                // Downloading implies the radio is on: enable first
                // so completion lands in playback, not a stray pill.
                setEnabled(context, true)
                return@launch
            }
            refreshDownloaded()
            startDownload()
        }
    }

    // ---- Playback ----

    fun togglePlayPause() {
        val ready = _state.value as? State.Ready ?: return
        if (ready.playing) pause() else resume()
    }

    fun next() {
        val nextTrack = RadioQueue.next(order, current?.id) ?: return
        // Skipping is a user play intent: it clears a user pause.
        pauseReason = RadioPauseReason.NONE
        persistUserPaused(false)
        scope.launch { playTrack(nextTrack, currentMix()) }
    }

    fun playTrackById(trackId: String) {
        val context = appContext ?: return
        val track = manifest?.tracks?.firstOrNull { it.id == trackId } ?: return
        scope.launch {
            if (track.id !in downloadedIds) {
                // Not on the device yet: turning the radio on
                // starts the download; the pill shows progress.
                if (!enabledFlow(context).first()) setEnabled(context, true) else startDownload()
                return@launch
            }
            // Picking a track is a user play intent.
            pauseReason = RadioPauseReason.NONE
            if (!enabledFlow(context).first()) {
                context.downloadsDataStore.edit {
                    it[ENABLED_KEY] = true
                    it[USER_PAUSED_KEY] = false
                }
                rebuildOrder(avoidFirstId = null)
            } else {
                persistUserPaused(false)
            }
            playTrack(track, currentMix())
        }
    }

    /** User pause (the play/pause button): sticky until the user presses play. */
    fun pause() = pauseWith(RadioPauseReason.USER)

    /**
     * Pause for [reason]. [RadioPauseReason.USER] always applies
     * and persists; automatic reasons go through
     * [RadioMemoryLogic.reasonAfterAutoPause], so they can never
     * overwrite a user pause.
     */
    private fun pauseWith(reason: RadioPauseReason) {
        fadeJob?.cancel()
        val wasPlaying = (_state.value as? State.Ready)?.playing == true
        val before = pauseReason
        pauseReason = if (reason == RadioPauseReason.USER) {
            // A user pause ends any pending unlock retry: it
            // must never be undone automatically.
            autoResumeRetryJob?.cancel()
            autoResumeRetryJob = null
            RadioPauseReason.USER
        } else {
            RadioMemoryLogic.reasonAfterAutoPause(pauseReason, wasPlaying, reason)
        }
        Log.d(TAG, "pauseWith requested=$reason wasPlaying=$wasPlaying reason $before->$pauseReason")
        runCatching { player?.pause() }
        memorySaverJob?.cancel()
        updateReady(playing = false)
        saveMemory()
    }

    /** User pressed play: clears any user pause and resumes at the saved spot. */
    fun resume() {
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        pauseReason = RadioPauseReason.NONE
        persistUserPaused(false)
        resumePlayback()
    }

    /**
     * Automatic resume (foreground return, window-focus
     * regain, keyguard dismissal, audio-focus gain): only
     * ever undoes a duck/background pause. This guard is what
     * makes every auto-resume call site safe for a user
     * pause, including lifecycle cycles from page/tab
     * changes.
     *
     * The reason is cleared only after playback actually
     * starts. While the keyguard is still up, or when audio
     * focus is denied/delayed (the behind-keyguard
     * ON_RESUME), the attempt defers to a bounded retry
     * instead of consuming the resume — the 0.5.8 unlock
     * failure was exactly that consumption: the first
     * attempt ran behind the keyguard, failed, cleared the
     * reason, and no unlock trigger ever fired again.
     */
    private fun autoResume(trigger: String) {
        val locked = isKeyguardLocked()
        val decision = RadioMemoryLogic.autoResumeDecision(pauseReason, locked)
        Log.d(
            TAG,
            "autoResume trigger=$trigger reason=$pauseReason keyguardLocked=$locked " +
                "decision=$decision state=${_state.value::class.simpleName} track=${current?.id}",
        )
        when (decision) {
            RadioMemoryLogic.AutoResumeDecision.SKIP -> Unit
            RadioMemoryLogic.AutoResumeDecision.DEFER_KEYGUARD ->
                scheduleAutoResumeRetry(trigger)
            RadioMemoryLogic.AutoResumeDecision.RESUME -> {
                if (_state.value !is State.Ready) {
                    scheduleAutoResumeRetry(trigger)
                    return
                }
                val started = resumePlayback()
                pauseReason = RadioMemoryLogic.reasonAfterResumeAttempt(pauseReason, started)
                Log.d(TAG, "autoResume attempt trigger=$trigger started=$started reason=$pauseReason")
                if (started) {
                    autoResumeRetryJob?.cancel()
                    autoResumeRetryJob = null
                } else {
                    scheduleAutoResumeRetry(trigger)
                }
            }
        }
    }

    /**
     * Bounded retry for a deferred auto-resume: re-checks
     * every 350 ms (keyguard state, then a fresh attempt)
     * for ~3.5 s. Exhaustion keeps the pause reason, so the
     * next natural trigger (focus regain, USER_PRESENT,
     * foreground return) can still resume. Stops the moment
     * playback is running or the reason stops being
     * auto-resumable (user pause, radio off).
     */
    private fun scheduleAutoResumeRetry(trigger: String) {
        if (autoResumeRetryJob?.isActive == true) return
        if (!RadioMemoryLogic.shouldAutoResume(pauseReason)) return
        autoResumeRetryJob = scope.launch {
            repeat(10) { attempt ->
                delay(350)
                if ((_state.value as? State.Ready)?.playing == true) {
                    pauseReason = RadioPauseReason.NONE
                    Log.d(TAG, "autoResume retry trigger=$trigger attempt=$attempt already-playing")
                    return@launch
                }
                if (!RadioMemoryLogic.shouldAutoResume(pauseReason)) {
                    Log.d(TAG, "autoResume retry trigger=$trigger attempt=$attempt stopped reason=$pauseReason")
                    return@launch
                }
                val locked = isKeyguardLocked()
                val decision = RadioMemoryLogic.autoResumeDecision(pauseReason, locked)
                Log.d(
                    TAG,
                    "autoResume retry trigger=$trigger attempt=$attempt keyguardLocked=$locked decision=$decision",
                )
                if (decision == RadioMemoryLogic.AutoResumeDecision.RESUME &&
                    _state.value is State.Ready
                ) {
                    val started = resumePlayback()
                    pauseReason = RadioMemoryLogic.reasonAfterResumeAttempt(pauseReason, started)
                    Log.d(TAG, "autoResume retry attempt trigger=$trigger started=$started reason=$pauseReason")
                    if (started) return@launch
                }
            }
            Log.d(TAG, "autoResume retry exhausted trigger=$trigger reason=$pauseReason (kept for next trigger)")
        }
    }

    /**
     * Start playback at the saved spot. Returns true only
     * when the player actually started; async starts (no
     * player prepared yet) return false and let the retry
     * loop confirm playback, so a failed async start keeps
     * its pause reason instead of losing the resume.
     */
    private fun resumePlayback(): Boolean {
        if (_state.value is State.Off) return false
        val track = current ?: run {
            // Nothing cued (e.g. the current track was deleted):
            // start from memory / shuffle pick, never index 0.
            scope.launch {
                val context = appContext ?: return@launch
                val memory = readMemory(context)
                val choice = RadioMemoryLogic.chooseStartTrack(
                    manifest?.tracks ?: emptyList(), downloadedIds,
                    memory.trackId, memory.positionMs, Random.Default,
                ) ?: return@launch
                playTrack(choice.track, currentMix(), choice.startAtMs)
            }
            return false
        }
        if (player == null) {
            scope.launch { playTrack(track, currentMix(), pendingStartMs) }
            return false
        }
        if (!requestFocus()) {
            Log.d(TAG, "resumePlayback focus denied/delayed track=${track.id}")
            return false
        }
        fadeJob?.cancel()
        val started = runCatching { player?.start() }.isSuccess
        if (!started) {
            Log.w(TAG, "resumePlayback player.start failed track=${track.id}")
            return false
        }
        startMemorySaver()
        fadeIn()
        updateReady(playing = true)
        return true
    }

    private suspend fun currentMix(): RadioMix {
        val context = appContext ?: return RadioMix.BED
        return mixFlow(context).first()
    }

    private suspend fun playTrack(track: RadioTrack, mix: RadioMix, startAtMs: Int = 0) {
        prepareAndMaybePlay(track, mix, startAtMs, autoplay = true)
    }

    /**
     * Prepare [track] at [startAtMs] (clamped against the real
     * duration; a saved spot at/past the end advances to the next
     * track). With [autoplay] the track starts playing; without
     * it the player is left prepared + seeked for a paused restore
     * (no audio focus requested until Play). The Lo-fi Equalizer
     * is (re)attached to the new player's audio session either
     * way, and the start is persisted as playback memory.
     */
    private suspend fun prepareAndMaybePlay(track: RadioTrack, mix: RadioMix, startAtMs: Int, autoplay: Boolean) {
        val context = appContext ?: return
        val location = withContext(Dispatchers.IO) {
            RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, mix))
                ?: RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.BED))
                ?: RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.FULL))
        }
        if (location == null) {
            Log.w(TAG, "Track ${track.id} is not downloaded")
            return
        }
        if (autoplay && !requestFocus()) return
        // The radio may have been turned off while the file was
        // being located; don't resurrect playback after Off.
        if (!enabledFlow(context).first()) return
        stopPlayer()
        val volume = volumeFlow(context).first()
        val mp = MediaPlayer()
        var seekMs = 0
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(context, RiftStorage.uriOf(location))
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener {
                scope.launch {
                    val nextTrack = RadioQueue.next(order, track.id)
                    if (nextTrack != null) playTrack(nextTrack, currentMix())
                    else {
                        memorySaverJob?.cancel()
                        updateReady(playing = false)
                        persistMemory(track.id, 0)
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                Log.w(TAG, "Playback error on ${track.id}")
                scope.launch {
                    val nextTrack = RadioQueue.next(order, track.id)
                    if (nextTrack != null && nextTrack.id != track.id) playTrack(nextTrack, currentMix())
                    else {
                        memorySaverJob?.cancel()
                        updateReady(playing = false)
                    }
                }
                true
            }
            mp.prepare()
            val durationMs = runCatching { mp.duration }.getOrDefault(0)
            seekMs = RadioMemoryLogic.clampStartPosition(startAtMs, durationMs)
            if (seekMs < 0) {
                // The saved spot is at/past the end: move on to
                // the next track (a one-track queue restarts it).
                runCatching { mp.release() }
                val nextTrack = RadioQueue.next(order, track.id)
                if (nextTrack != null && nextTrack.id != track.id) {
                    prepareAndMaybePlay(nextTrack, mix, startAtMs = 0, autoplay = autoplay)
                } else {
                    prepareAndMaybePlay(track, mix, startAtMs = 0, autoplay = autoplay)
                }
                return
            }
            if (seekMs > 0) mp.seekTo(seekMs)
            attachLoFi(mp, loFiFlow(context).first())
            if (autoplay) mp.start()
        } catch (e: Exception) {
            Log.w(TAG, "Could not play ${track.id}: ${e.message}")
            releaseLoFi()
            runCatching { mp.release() }
            return
        }
        player = mp
        current = track
        pendingStartMs = seekMs
        if (autoplay) {
            pauseReason = RadioPauseReason.NONE
            _state.value = State.Ready(current = track, playing = true, downloadedIds = downloadedIds)
            startMemorySaver()
        } else {
            _state.value = State.Ready(current = track, playing = false, downloadedIds = downloadedIds)
        }
        persistMemory(track.id, seekMs)
    }

    private fun stopPlayer() {
        // Persist where playback stands before the player goes
        // away (pause/stop/track-change all funnel through here
        // or saveMemory). The caller that starts a new track
        // overwrites this with the new track's memory right after.
        saveMemory()
        fadeJob?.cancel()
        memorySaverJob?.cancel()
        releaseLoFi()
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    // ---- Lo-fi DSP (Equalizer band shaping; see RadioLoFi) ----

    /**
     * Attach a fresh Equalizer to [mp]'s audio session shaped by
     * [loFi]. Guarded end to end: a device without an Equalizer
     * (or one that rejects the session) simply plays flat.
     */
    private fun attachLoFi(mp: MediaPlayer, loFi: Float) {
        releaseLoFi()
        if (loFi <= 0f) return
        runCatching {
            val eq = Equalizer(0, mp.audioSessionId)
            val range = eq.bandLevelRange
            val centerFreqsHz = (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()) / 1000 }
            val gains = RadioLoFi.loFiBandGains(loFi, centerFreqsHz, range[0].toInt(), range[1].toInt())
            gains.forEachIndexed { band, gainMb -> eq.setBandLevel(band.toShort(), gainMb.toShort()) }
            eq.enabled = true
            equalizer = eq
        }.onFailure {
            Log.w(TAG, "Lo-fi EQ unavailable, playing flat: ${it.message}")
            equalizer = null
        }
    }

    /** Re-shape the live player's Equalizer after a Lo-fi change (attaches one if needed). */
    private fun applyLoFiLive(loFi: Float) {
        val mp = player ?: return
        val eq = equalizer
        if (eq == null) {
            attachLoFi(mp, loFi)
            return
        }
        runCatching {
            if (loFi <= 0f) {
                eq.enabled = false
            } else {
                val range = eq.bandLevelRange
                val centerFreqsHz = (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()) / 1000 }
                val gains = RadioLoFi.loFiBandGains(loFi, centerFreqsHz, range[0].toInt(), range[1].toInt())
                gains.forEachIndexed { band, gainMb -> eq.setBandLevel(band.toShort(), gainMb.toShort()) }
                eq.enabled = true
            }
        }.onFailure {
            Log.w(TAG, "Lo-fi EQ update failed: ${it.message}")
        }
    }

    private fun releaseLoFi() {
        runCatching { equalizer?.release() }
        equalizer = null
    }

    private fun updateReady(playing: Boolean) {
        val ready = _state.value as? State.Ready ?: return
        _state.value = ready.copy(playing = playing, current = current ?: ready.current)
    }

    private fun fadeOutAndPause() {
        val mp = player ?: return
        val context = appContext ?: return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val startVolume = volumeFlow(context).first()
            val steps = 12
            for (i in steps downTo 0) {
                val v = startVolume * i / steps
                runCatching { mp.setVolume(v, v) }
                delay(50)
            }
            runCatching { mp.pause() }
            memorySaverJob?.cancel()
            updateReady(playing = false)
            // The player stays prepared at this spot; persisting
            // it too means even a process death while backgrounded
            // restores the same track at the same position.
            saveMemory()
        }
    }

    private fun fadeIn() {
        val mp = player ?: return
        val context = appContext ?: return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val target = volumeFlow(context).first()
            val steps = 12
            for (i in 0..steps) {
                val v = target * i / steps
                runCatching { mp.setVolume(v, v) }
                delay(50)
            }
        }
    }

    // ---- Audio focus ----

    private fun requestFocus(): Boolean {
        val context = appContext ?: return false
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return false
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    // Transient loss ducks (auto-resumes on regain);
                    // permanent loss pauses with no auto-resume, as
                    // before. pauseWith never overwrites a user
                    // pause, so focus events can't unpause either.
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseWith(RadioPauseReason.DUCK)
                    AudioManager.AUDIOFOCUS_LOSS -> pauseWith(RadioPauseReason.NONE)
                    AudioManager.AUDIOFOCUS_GAIN -> autoResume("focus-gain")
                }
            }
            .build()
        focusRequest = request
        val result = audioManager.requestAudioFocus(request)
        // DELAYED is not a grant: the caller treats it as a
        // failed attempt and the retry loop re-asks; a later
        // GAIN callback also re-enters autoResume.
        Log.d(TAG, "requestFocus result=$result")
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        val context = appContext ?: return
        val request = focusRequest ?: return
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return
        runCatching { audioManager.abandonAudioFocusRequest(request) }
        focusRequest = null
    }

    private suspend fun rebuildOrder(avoidFirstId: String?) {
        val tracks = manifest?.tracks ?: return
        val context = appContext ?: return
        val shuffle = shuffleFlow(context).first()
        order = RadioQueue.order(tracks, shuffle, Random.Default, avoidFirstId)
        // Persist the new order (with the current track/position)
        // so a restart restores this queue, not a reshuffle.
        val position = runCatching { player?.currentPosition ?: pendingStartMs }.getOrDefault(pendingStartMs)
        persistMemoryNow(current?.id, position)
    }
}
